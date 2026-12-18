package com.example.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.NormalizationEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt

data class TechnicalAudioInfo(
    val fileName: String,
    val sizeBytes: Long,
    val formatLabel: String,
    val mimeType: String,
    val sampleRateHz: Int,
    val channels: Int,
    val bitrateKbps: Int,
    val durationMs: Long,
    val codecInfo: String,
    val isLossless: Boolean
)

object VolumeNormalizer {
    private const val TARGET_DBFS = -16.0
    private const val MAX_PEAK_CEILING_DBFS = -0.5

    /**
     * Analyzes 5 evenly distributed fragments of the audio file to compute
     * RMS dBFS, Peak dBFS, and safe normalization gain toward -16 dBFS.
     */
    suspend fun analyzeTrack(context: Context, trackId: Long, uri: Uri): NormalizationEntity =
        withContext(Dispatchers.IO) {
            var sumSq = 0.0
            var totalSamples = 0L
            var peak = 0.0

            val extractor = MediaExtractor()
            var codec: MediaCodec? = null
            try {
                extractor.setDataSource(context, uri, null)
                val audioTrackIndex = findAudioTrack(extractor)
                if (audioTrackIndex < 0) {
                    return@withContext NormalizationEntity(trackId, -16f, -1f, 0f)
                }
                extractor.selectTrack(audioTrackIndex)
                val format = extractor.getTrackFormat(audioTrackIndex)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: return@withContext NormalizationEntity(trackId, -16f, -1f, 0f)
                val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
                    format.getLong(MediaFormat.KEY_DURATION)
                } else 0L

                codec = MediaCodec.createDecoderByType(mime)
                codec.configure(format, null, null, 0)
                codec.start()

                val bufferInfo = MediaCodec.BufferInfo()
                val fractions = listOf(0.10, 0.30, 0.50, 0.70, 0.90)
                val segmentDurationUs = 1_500_000L // 1.5s per fragment

                for (frac in fractions) {
                    val startUs = if (durationUs > 0) (durationUs * frac).toLong() else 0L
                    if (durationUs > 0) {
                        extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                        codec.flush()
                    }

                    var segSamples = 0L
                    var sawInputEos = false
                    var iter = 0
                    val sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    } else 44100
                    val channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    } else 2
                    val maxSegSamples = (sampleRate * channels * (segmentDurationUs / 1_000_000.0)).toLong()

                    while (segSamples < maxSegSamples && iter < 180) {
                        iter++
                        if (!sawInputEos) {
                            val inIdx = codec.dequeueInputBuffer(5_000)
                            if (inIdx >= 0) {
                                val inBuf = codec.getInputBuffer(inIdx)
                                val read = if (inBuf != null) extractor.readSampleData(inBuf, 0) else -1
                                if (read < 0) {
                                    codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                    sawInputEos = true
                                } else {
                                    codec.queueInputBuffer(inIdx, 0, read, extractor.sampleTime, 0)
                                    extractor.advance()
                                }
                            }
                        }
                        val outIdx = codec.dequeueOutputBuffer(bufferInfo, 5_000)
                        if (outIdx >= 0) {
                            val outBuf = codec.getOutputBuffer(outIdx)
                            if (outBuf != null && bufferInfo.size > 0) {
                                outBuf.order(ByteOrder.LITTLE_ENDIAN)
                                outBuf.position(bufferInfo.offset)
                                outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                val shorts = outBuf.asShortBuffer()
                                while (shorts.hasRemaining()) {
                                    val v = shorts.get() / 32768.0
                                    sumSq += v * v
                                    val av = abs(v)
                                    if (av > peak) peak = av
                                    segSamples++
                                    totalSamples++
                                }
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                        }
                    }
                    if (durationUs <= 0) break
                }
            } catch (_: Exception) {
                // Return safe neutral values if decoding fails
            } finally {
                runCatching { codec?.stop() }
                runCatching { codec?.release() }
                runCatching { extractor.release() }
            }

            if (totalSamples == 0L || peak < 1e-6) {
                return@withContext NormalizationEntity(trackId, -16f, -1f, 0f)
            }

            val rms = sqrt(sumSq / totalSamples)
            val rmsDbfs = (20.0 * log10(max(rms, 1e-6))).coerceIn(-60.0, 0.0)
            val peakDbfs = (20.0 * log10(max(peak, 1e-6))).coerceIn(-60.0, 0.0)
            val neededGain = TARGET_DBFS - rmsDbfs
            val maxSafeGain = MAX_PEAK_CEILING_DBFS - peakDbfs
            val appliedGain = neededGain.coerceAtMost(maxSafeGain).coerceIn(-12.0, 12.0)

            NormalizationEntity(
                trackId = trackId,
                rmsDbfs = rmsDbfs.toFloat(),
                peakDbfs = peakDbfs.toFloat(),
                gainDb = appliedGain.toFloat(),
                analyzedAt = System.currentTimeMillis()
            )
        }

    suspend fun extractTechnicalInfo(context: Context, uri: Uri, fallbackSize: Long, fallbackDuration: Long): TechnicalAudioInfo =
        withContext(Dispatchers.IO) {
            var fileName = "audio"
            var sizeBytes = fallbackSize
            runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        c.getString(0)?.let { fileName = it }
                        val sz = c.getLong(1)
                        if (sz > 0L) sizeBytes = sz
                    }
                }
            }

            var mimeType = context.contentResolver.getType(uri) ?: "audio/*"
            var sampleRate = 0
            var channels = 0
            var bitrate = 0
            var durationMs = fallbackDuration
            var codecInfo = mimeType

            val extractor = MediaExtractor()
            try {
                extractor.setDataSource(context, uri, null)
                val idx = findAudioTrack(extractor)
                if (idx >= 0) {
                    val fmt = extractor.getTrackFormat(idx)
                    fmt.getString(MediaFormat.KEY_MIME)?.let {
                        codecInfo = it
                        if (mimeType == "audio/*") mimeType = it
                    }
                    if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) sampleRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) channels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    if (fmt.containsKey(MediaFormat.KEY_BIT_RATE)) bitrate = fmt.getInteger(MediaFormat.KEY_BIT_RATE) / 1000
                    if (fmt.containsKey(MediaFormat.KEY_DURATION)) durationMs = fmt.getLong(MediaFormat.KEY_DURATION) / 1000L
                }
            } catch (_: Exception) {
            } finally {
                runCatching { extractor.release() }
            }

            val mmr = MediaMetadataRetriever()
            try {
                mmr.setDataSource(context, uri)
                if (bitrate <= 0) {
                    mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull()?.let {
                        bitrate = it / 1000
                    }
                }
                if (durationMs <= 0) {
                    mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.let {
                        durationMs = it
                    }
                }
                if (sampleRate <= 0) {
                    mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull()?.let {
                        sampleRate = it
                    }
                }
            } catch (_: Exception) {
            } finally {
                runCatching { mmr.release() }
            }

            if (bitrate <= 0 && sizeBytes > 0 && durationMs > 0) {
                bitrate = ((sizeBytes * 8L) / (durationMs / 1000.0) / 1000.0).toInt()
            }

            val lowerName = fileName.lowercase()
            val lowerCodec = codecInfo.lowercase()
            val formatLabel = when {
                lowerName.endsWith(".flac") || lowerCodec.contains("flac") -> "FLAC"
                lowerName.endsWith(".wav") || lowerCodec.contains("raw") -> "WAV"
                lowerName.endsWith(".m4a") || lowerCodec.contains("mp4a") || lowerCodec.contains("aac") -> "M4A / AAC"
                lowerName.endsWith(".ogg") || lowerCodec.contains("vorbis") -> "OGG Vorbis"
                lowerName.endsWith(".opus") || lowerCodec.contains("opus") -> "Opus"
                lowerName.endsWith(".mp3") || lowerCodec.contains("mpeg") -> "MP3"
                else -> mimeType.substringAfter("/").uppercase()
            }
            val isLossless = formatLabel == "FLAC" || formatLabel == "WAV" || lowerCodec.contains("alac")

            TechnicalAudioInfo(
                fileName = fileName,
                sizeBytes = sizeBytes,
                formatLabel = formatLabel,
                mimeType = mimeType,
                sampleRateHz = sampleRate,
                channels = channels,
                bitrateKbps = bitrate,
                durationMs = durationMs,
                codecInfo = codecInfo,
                isLossless = isLossless
            )
        }

    internal fun findAudioTrack(extractor: MediaExtractor): Int {
        for (i in 0 until extractor.trackCount) {
            val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("audio/")) return i
        }
        return -1
    }
}
