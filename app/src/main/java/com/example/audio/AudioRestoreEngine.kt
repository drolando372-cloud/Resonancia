package com.example.audio

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class RestoreExportFormat(val label: String, val extension: String, val mimeType: String) {
    M4A_AAC("M4A (AAC 256 kbps)", "m4a", "audio/mp4"),
    WAV_PCM("WAV (PCM sin compresión)", "wav", "audio/wav")
}

data class RestoreParameters(
    val normalizeToMinus16Dbfs: Boolean = true,
    val subsonicFilter20Hz: Boolean = true,
    val trimSilence: Boolean = true,
    val warmthDb: Float = 0f,   // 0..+4 dB low-shelf
    val clarityDb: Float = 0f,  // 0..+4 dB high-shelf
    val format: RestoreExportFormat = RestoreExportFormat.M4A_AAC
)

data class AudioDiagnosticReport(
    val trackId: Long,
    val title: String,
    val qualityScore: Int,
    val classification: String,
    val techInfo: TechnicalAudioInfo,
    val spectrumMagnitudes: List<Float>, // 48 bins from 0 Hz to Nyquist
    val estimatedCutoffHz: Int,
    val findings: List<String>,
    val recommendations: List<String>
)

data class RestoreExportResult(
    val outputUri: Uri,
    val outputFileName: String,
    val displayLocation: String,
    val sizeBytes: Long,
    val durationMs: Long
)

object AudioRestoreEngine {

    /**
     * Real FFT-based spectral diagnostic. Evaluates bitrate, sample rate, lossless status,
     * channels, and high-frequency roll-off cutoff from decoded audio samples.
     */
    suspend fun diagnoseTrack(
        context: Context,
        trackId: Long,
        title: String,
        uri: Uri,
        fallbackSize: Long,
        fallbackDuration: Long
    ): AudioDiagnosticReport = withContext(Dispatchers.IO) {
        val tech = VolumeNormalizer.extractTechnicalInfo(context, uri, fallbackSize, fallbackDuration)
        val sr = tech.sampleRateHz.takeIf { it > 0 } ?: 44100
        val fftSize = 1024
        val accumBins = FloatArray(fftSize / 2)
        var frameCount = 0

        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            val idx = VolumeNormalizer.findAudioTrack(extractor)
            if (idx >= 0) {
                extractor.selectTrack(idx)
                val fmt = extractor.getTrackFormat(idx)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: "audio/mpeg"
                val durationUs = if (fmt.containsKey(MediaFormat.KEY_DURATION)) fmt.getLong(MediaFormat.KEY_DURATION) else 0L
                val ch = if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 2
                codec = MediaCodec.createDecoderByType(mime)
                codec.configure(fmt, null, null, 0)
                codec.start()

                val info = MediaCodec.BufferInfo()
                val fracs = listOf(0.20, 0.45, 0.70)
                val real = DoubleArray(fftSize)
                val imag = DoubleArray(fftSize)
                val monoBuf = DoubleArray(fftSize)

                for (frac in fracs) {
                    if (durationUs > 0) {
                        extractor.seekTo((durationUs * frac).toLong(), MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                        codec.flush()
                    }
                    var filled = 0
                    var iter = 0
                    while (filled < fftSize && iter < 80) {
                        iter++
                        val inIdx = codec.dequeueInputBuffer(5_000)
                        if (inIdx >= 0) {
                            val buf = codec.getInputBuffer(inIdx)
                            val read = if (buf != null) extractor.readSampleData(buf, 0) else -1
                            if (read < 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            } else {
                                codec.queueInputBuffer(inIdx, 0, read, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                        val outIdx = codec.dequeueOutputBuffer(info, 5_000)
                        if (outIdx >= 0) {
                            val outBuf = codec.getOutputBuffer(outIdx)
                            if (outBuf != null && info.size > 0) {
                                outBuf.order(ByteOrder.LITTLE_ENDIAN)
                                outBuf.position(info.offset)
                                outBuf.limit(info.offset + info.size)
                                val sb = outBuf.asShortBuffer()
                                while (sb.remaining() >= ch && filled < fftSize) {
                                    var sum = 0.0
                                    for (c in 0 until ch) sum += sb.get() / 32768.0
                                    monoBuf[filled++] = sum / ch
                                }
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                        }
                    }

                    if (filled >= fftSize) {
                        for (i in 0 until fftSize) {
                            // Hann window
                            val win = 0.5 * (1.0 - cos(2.0 * PI * i / (fftSize - 1)))
                            real[i] = monoBuf[i] * win
                            imag[i] = 0.0
                        }
                        fftRadix2(real, imag)
                        for (k in 0 until fftSize / 2) {
                            val mag = sqrt(real[k] * real[k] + imag[k] * imag[k]).toFloat()
                            accumBins[k] += mag
                        }
                        frameCount++
                    }
                    if (durationUs <= 0) break
                }
            }
        } catch (_: Exception) {
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }

        // Convert FFT bins into 48 display bands in normalized dB scale (0..1)
        val displayBands = 48
        val spectrum = MutableList(displayBands) { 0.0f }
        var cutoffHz = sr / 2
        if (frameCount > 0) {
            val groupSize = (fftSize / 2) / displayBands
            val rawDb = FloatArray(displayBands)
            var maxDb = -90f
            for (b in 0 until displayBands) {
                var sum = 0f
                for (k in 0 until groupSize) {
                    sum += accumBins[b * groupSize + k] / frameCount
                }
                val avg = sum / groupSize
                val db = (20f * log10(max(avg, 1e-5f)))
                rawDb[b] = db
                if (db > maxDb) maxDb = db
            }
            for (b in 0 until displayBands) {
                spectrum[b] = ((rawDb[b] - (maxDb - 65f)) / 65f).coerceIn(0.02f, 1f)
            }
            // Approximate high-frequency cutoff where energy drops below 12% of peak reference
            var lastActive = displayBands - 1
            while (lastActive > 8 && spectrum[lastActive] < 0.14f) {
                lastActive--
            }
            cutoffHz = ((lastActive + 1) * (sr / 2)) / displayBands
        } else {
            // If file decoder couldn't supply PCM, keep flat empty spectrum so UI communicates honestly
            for (b in 0 until displayBands) spectrum[b] = 0.08f
            cutoffHz = 0
        }

        // Compute honest technical quality score (0..100)
        var score = 40
        if (tech.isLossless) score += 35 else when {
            tech.bitrateKbps >= 300 -> score += 28
            tech.bitrateKbps >= 220 -> score += 22
            tech.bitrateKbps >= 160 -> score += 14
            tech.bitrateKbps >= 110 -> score += 6
            tech.bitrateKbps > 0 -> score -= 8
        }
        when {
            sr >= 48000 -> score += 12
            sr >= 44100 -> score += 10
            sr >= 32000 -> score += 4
            sr > 0 -> score -= 10
        }
        if (tech.channels >= 2) score += 8 else if (tech.channels == 1) score -= 5
        if (cutoffHz >= 18000) score += 5 else if (cutoffHz in 1..13000) score -= 8
        score = score.coerceIn(5, 100)

        val classification = when {
            score >= 88 -> "Excelente (Referencia)"
            score >= 74 -> "Alta calidad"
            score >= 58 -> "Buena calidad"
            score >= 42 -> "Calidad estándar"
            else -> "Calidad limitada"
        }

        val findings = buildList {
            if (tech.isLossless) add("Formato sin pérdida (${tech.formatLabel}): conserva el contenido original.")
            else add("Compresión con pérdida (${tech.formatLabel}, ~${tech.bitrateKbps} kbps).")
            if (tech.sampleRateHz > 0) add("Frecuencia de muestreo: ${tech.sampleRateHz} Hz.")
            if (tech.channels == 1) add("Pista en mono (1 canal).")
            else if (tech.channels >= 2) add("Pista en estéreo (${tech.channels} canales).")
            if (cutoffHz > 0) add("Corte aproximado en frecuencias altas: ~${"%.1f".format(cutoffHz / 1000f)} kHz.")
            add("Nota: esta evaluación es técnica y estimada; no certifica calidad artística ni recupera información eliminada por compresión.")
        }

        val recommendations = buildList {
            add("Aplicar normalización a -16 dBFS para igualar volumen con tu biblioteca.")
            add("Activar filtro subsónico de 20 Hz para limpiar energía inaudible.")
            if (!tech.isLossless && cutoffHz in 1..15500) {
                add("Un realce suave de claridad (+1.5 a +2.5 dB) puede dar mayor presencia, sin reconstruir armónicos perdidos.")
            }
            if (tech.isLossless) {
                add("Para conservar calidad sin recompresión, exporta en WAV sin compresión.")
            } else {
                add("Exportar a M4A (AAC 256 kbps) ofrece un buen equilibrio entre peso y compatibilidad.")
            }
        }

        AudioDiagnosticReport(
            trackId = trackId,
            title = title,
            qualityScore = score,
            classification = classification,
            techInfo = tech,
            spectrumMagnitudes = spectrum,
            estimatedCutoffHz = cutoffHz,
            findings = findings,
            recommendations = recommendations
        )
    }

    /**
     * Real DSP export pipeline: decodes audio via MediaCodec, applies biquad filters
     * (20 Hz high-pass, warmth low-shelf, clarity high-shelf), trims leading/trailing silence,
     * normalizes to -16 dBFS, and writes WAV or M4A (AAC 256 kbps) into Music/Resonancia.
     */
    suspend fun processAndExport(
        context: Context,
        sourceUri: Uri,
        originalTitle: String,
        params: RestoreParameters,
        onProgress: (Float, String) -> Unit
    ): RestoreExportResult = withContext(Dispatchers.IO) {
        onProgress(0.05f, "Decodificando archivo original…")
        val pcmSamples = mutableListOf<Short>()
        var sampleRate = 44100
        var channels = 2

        val tempPcm = File.createTempFile("resonancia_pcm_", ".raw", context.cacheDir)
        try {
            val extractor = MediaExtractor()
            var codec: MediaCodec? = null
            var totalReadBytes = 0L
            try {
                extractor.setDataSource(context, sourceUri, null)
                val idx = VolumeNormalizer.findAudioTrack(extractor)
                require(idx >= 0) { "No se encontró pista de audio válida." }
                extractor.selectTrack(idx)
                val fmt = extractor.getTrackFormat(idx)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: throw IllegalStateException("MIME no soportado")
                val durationUs = if (fmt.containsKey(MediaFormat.KEY_DURATION)) fmt.getLong(MediaFormat.KEY_DURATION) else 0L
                sampleRate = if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE) else 44100
                channels = (if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 2).coerceIn(1, 2)

                codec = MediaCodec.createDecoderByType(mime)
                codec.configure(fmt, null, null, 0)
                codec.start()

                val info = MediaCodec.BufferInfo()
                var inputDone = false
                var outputDone = false
                val byteArray = ByteArray(16384)

                FileOutputStream(tempPcm).use { fos ->
                    while (!outputDone) {
                        coroutineContext.ensureActive()
                        if (!inputDone) {
                            val inIdx = codec.dequeueInputBuffer(10_000)
                            if (inIdx >= 0) {
                                val inBuf = codec.getInputBuffer(inIdx)
                                val read = if (inBuf != null) extractor.readSampleData(inBuf, 0) else -1
                                if (read < 0) {
                                    codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                    inputDone = true
                                } else {
                                    val st = extractor.sampleTime
                                    codec.queueInputBuffer(inIdx, 0, read, st, 0)
                                    extractor.advance()
                                    if (durationUs > 0) {
                                        val p = (st.toFloat() / durationUs).coerceIn(0f, 1f)
                                        onProgress(0.05f + p * 0.40f, "Decodificando audio (${(p * 100).toInt()}%)…")
                                    }
                                }
                            }
                        }
                        val outIdx = codec.dequeueOutputBuffer(info, 10_000)
                        if (outIdx >= 0) {
                            val outBuf = codec.getOutputBuffer(outIdx)
                            if (outBuf != null && info.size > 0) {
                                outBuf.position(info.offset)
                                outBuf.limit(info.offset + info.size)
                                var remaining = info.size
                                while (remaining > 0) {
                                    val chunk = remaining.coerceAtMost(byteArray.size)
                                    outBuf.get(byteArray, 0, chunk)
                                    fos.write(byteArray, 0, chunk)
                                    totalReadBytes += chunk
                                    remaining -= chunk
                                }
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                                outputDone = true
                            }
                        }
                    }
                }
            } finally {
                runCatching { codec?.stop() }
                runCatching { codec?.release() }
                runCatching { extractor.release() }
            }

            coroutineContext.ensureActive()
            onProgress(0.48f, "Aplicando filtros digitales biquad…")

            // Load PCM into FloatArray in chunks for DSP
            val frameCountTotal = (totalReadBytes / (2L * channels)).toInt()
            require(frameCountTotal > 0) { "El archivo decodificado no contiene muestras de audio." }

            // Create per-channel biquad filter chains
            val hpFilters = Array(channels) { BiquadFilter.highPass(sampleRate.toDouble(), 20.0, 0.707) }
            val lowShelves = Array(channels) { BiquadFilter.lowShelf(sampleRate.toDouble(), 180.0, params.warmthDb.toDouble()) }
            val highShelves = Array(channels) { BiquadFilter.highShelf(sampleRate.toDouble(), 4200.0, params.clarityDb.toDouble()) }

            val processedPcm = File.createTempFile("resonancia_dsp_", ".raw", context.cacheDir)
            try {
                var sumSq = 0.0
                var maxAbs = 0.0
                var totalSamples = 0L
                val silenceThresh = 0.0025 // ~ -52 dBFS
                var firstActiveFrame = -1
                var lastActiveFrame = 0
                var currentFrame = 0

                // Pass 1: DSP filtering + RMS/Peak measurement + silence bounds
                RandomAccessFile(tempPcm, "r").use { raf ->
                    FileOutputStream(processedPcm).use { outFos ->
                        val inBytes = ByteArray(16384 * channels)
                        val outBytes = ByteArray(16384 * channels)
                        val outBB = ByteBuffer.wrap(outBytes).order(ByteOrder.LITTLE_ENDIAN)
                        while (true) {
                            coroutineContext.ensureActive()
                            val n = raf.read(inBytes)
                            if (n <= 0) break
                            val usable = (n / (2 * channels)) * (2 * channels)
                            val inBB = ByteBuffer.wrap(inBytes, 0, usable).order(ByteOrder.LITTLE_ENDIAN)
                            outBB.clear()
                            val framesInChunk = usable / (2 * channels)
                            for (f in 0 until framesInChunk) {
                                var frameEnergy = 0.0
                                for (c in 0 until channels) {
                                    var x = inBB.short / 32768.0
                                    if (params.subsonicFilter20Hz) x = hpFilters[c].process(x)
                                    if (params.warmthDb > 0.05f) x = lowShelves[c].process(x)
                                    if (params.clarityDb > 0.05f) x = highShelves[c].process(x)
                                    val clamped = x.coerceIn(-1.0, 1.0)
                                    sumSq += clamped * clamped
                                    val av = abs(clamped)
                                    if (av > maxAbs) maxAbs = av
                                    if (av > frameEnergy) frameEnergy = av
                                    totalSamples++
                                    outBB.putShort((clamped * 32767.0).toInt().toShort())
                                }
                                if (frameEnergy > silenceThresh) {
                                    if (firstActiveFrame < 0) firstActiveFrame = currentFrame
                                    lastActiveFrame = currentFrame
                                }
                                currentFrame++
                            }
                            outFos.write(outBytes, 0, usable)
                        }
                    }
                }

                val trimStart = if (params.trimSilence && firstActiveFrame > 0) {
                    (firstActiveFrame - sampleRate / 10).coerceAtLeast(0)
                } else 0
                val trimEnd = if (params.trimSilence && lastActiveFrame > trimStart) {
                    (lastActiveFrame + sampleRate / 10).coerceAtMost(currentFrame - 1)
                } else currentFrame - 1
                val finalFrames = (trimEnd - trimStart + 1).coerceAtLeast(1)

                val linearGain = if (params.normalizeToMinus16Dbfs && totalSamples > 0L && maxAbs > 1e-6) {
                    val rms = sqrt(sumSq / totalSamples)
                    val rmsDb = 20.0 * log10(max(rms, 1e-6))
                    val peakDb = 20.0 * log10(max(maxAbs, 1e-6))
                    val gainDb = (-16.0 - rmsDb).coerceAtMost(-0.5 - peakDb).coerceIn(-12.0, 12.0)
                    10.0.pow(gainDb / 20.0)
                } else 1.0

                val safeTitle = originalTitle.replace(Regex("[^a-zA-Z0-9áéíóúÁÉÍÓÚñÑ_\\- ]"), "_").trim().ifEmpty { "Pista" }
                val fileName = "${safeTitle}_Resonancia.${params.format.extension}"

                coroutineContext.ensureActive()
                val outFile = File(context.cacheDir, fileName)
                if (outFile.exists()) outFile.delete()

                if (params.format == RestoreExportFormat.WAV_PCM) {
                    onProgress(0.68f, "Escribiendo WAV sin compresión…")
                    writeWavFile(processedPcm, outFile, sampleRate, channels, trimStart, finalFrames, linearGain) { p ->
                        onProgress(0.68f + p * 0.24f, "Exportando WAV (${(p * 100).toInt()}%)…")
                    }
                } else {
                    onProgress(0.68f, "Codificando M4A (AAC 256 kbps)…")
                    encodeAacM4a(processedPcm, outFile, sampleRate, channels, trimStart, finalFrames, linearGain) { p ->
                        onProgress(0.68f + p * 0.24f, "Codificando AAC (${(p * 100).toInt()}%)…")
                    }
                }

                onProgress(0.95f, "Guardando en Música/Resonancia…")
                val savedUri = saveToMusicResonancia(context, outFile, fileName, params.format.mimeType)
                val sizeBytes = outFile.length()
                val durationMs = (finalFrames * 1000L) / sampleRate
                runCatching { outFile.delete() }

                onProgress(1f, "Exportación completada")
                RestoreExportResult(
                    outputUri = savedUri,
                    outputFileName = fileName,
                    displayLocation = "Música/Resonancia/$fileName",
                    sizeBytes = sizeBytes,
                    durationMs = durationMs
                )
            } finally {
                runCatching { processedPcm.delete() }
            }
        } finally {
            runCatching { tempPcm.delete() }
            pcmSamples.clear()
        }
    }

    private suspend fun writeWavFile(
        srcPcm: File,
        destWav: File,
        sampleRate: Int,
        channels: Int,
        trimStartFrame: Int,
        frameCount: Int,
        gain: Double,
        onProgress: (Float) -> Unit
    ) {
        val bytesPerFrame = channels * 2
        val dataSize = frameCount.toLong() * bytesPerFrame
        RandomAccessFile(srcPcm, "r").use { raf ->
            FileOutputStream(destWav).use { fos ->
                // RIFF WAV 44-byte header
                val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
                header.put("RIFF".toByteArray(Charsets.US_ASCII))
                header.putInt((36L + dataSize).toInt())
                header.put("WAVE".toByteArray(Charsets.US_ASCII))
                header.put("fmt ".toByteArray(Charsets.US_ASCII))
                header.putInt(16) // PCM chunk size
                header.putShort(1) // PCM format
                header.putShort(channels.toShort())
                header.putInt(sampleRate)
                header.putInt(sampleRate * bytesPerFrame)
                header.putShort(bytesPerFrame.toShort())
                header.putShort(16) // bits per sample
                header.put("data".toByteArray(Charsets.US_ASCII))
                header.putInt(dataSize.toInt())
                fos.write(header.array())

                raf.seek(trimStartFrame.toLong() * bytesPerFrame)
                var remainingFrames = frameCount
                val buf = ByteArray(16384 * channels)
                val outBuf = ByteArray(16384 * channels)
                while (remainingFrames > 0) {
                    coroutineContext.ensureActive()
                    val wantBytes = (remainingFrames * bytesPerFrame).coerceAtMost(buf.size)
                    val read = raf.read(buf, 0, wantBytes)
                    if (read <= 0) break
                    val usable = (read / bytesPerFrame) * bytesPerFrame
                    val inBB = ByteBuffer.wrap(buf, 0, usable).order(ByteOrder.LITTLE_ENDIAN)
                    val outBB = ByteBuffer.wrap(outBuf, 0, usable).order(ByteOrder.LITTLE_ENDIAN)
                    while (inBB.hasRemaining()) {
                        val s = (inBB.short * gain).coerceIn(-32768.0, 32767.0).toInt().toShort()
                        outBB.putShort(s)
                    }
                    fos.write(outBuf, 0, usable)
                    remainingFrames -= usable / bytesPerFrame
                    onProgress(1f - remainingFrames.toFloat() / frameCount)
                }
            }
        }
    }

    private suspend fun encodeAacM4a(
        srcPcm: File,
        destM4a: File,
        sampleRate: Int,
        channels: Int,
        trimStartFrame: Int,
        frameCount: Int,
        gain: Double,
        onProgress: (Float) -> Unit
    ) {
        val bytesPerFrame = channels * 2
        val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, channels).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 256_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 32768)
        }
        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        encoder.start()
        val muxer = MediaMuxer(destM4a.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var muxerTrack = -1
        var muxerStarted = false

        try {
            RandomAccessFile(srcPcm, "r").use { raf ->
                raf.seek(trimStartFrame.toLong() * bytesPerFrame)
                var remainingFrames = frameCount
                var framesFed = 0L
                var inputDone = false
                var outputDone = false
                val info = MediaCodec.BufferInfo()
                val tmpBytes = ByteArray(8192)

                while (!outputDone) {
                    coroutineContext.ensureActive()
                    if (!inputDone) {
                        val inIdx = encoder.dequeueInputBuffer(10_000)
                        if (inIdx >= 0) {
                            val inBuf = encoder.getInputBuffer(inIdx)!!
                            inBuf.clear()
                            if (remainingFrames <= 0) {
                                encoder.queueInputBuffer(inIdx, 0, 0, (framesFed * 1_000_000L) / sampleRate, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                val maxBytes = minOf(inBuf.capacity(), tmpBytes.size, remainingFrames * bytesPerFrame)
                                val usableWant = (maxBytes / bytesPerFrame) * bytesPerFrame
                                val read = raf.read(tmpBytes, 0, usableWant)
                                if (read <= 0) {
                                    encoder.queueInputBuffer(inIdx, 0, 0, (framesFed * 1_000_000L) / sampleRate, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                    inputDone = true
                                } else {
                                    val usable = (read / bytesPerFrame) * bytesPerFrame
                                    val inBB = ByteBuffer.wrap(tmpBytes, 0, usable).order(ByteOrder.LITTLE_ENDIAN)
                                    inBuf.order(ByteOrder.LITTLE_ENDIAN)
                                    while (inBB.hasRemaining()) {
                                        val s = (inBB.short * gain).coerceIn(-32768.0, 32767.0).toInt().toShort()
                                        inBuf.putShort(s)
                                    }
                                    val ptsUs = (framesFed * 1_000_000L) / sampleRate
                                    val fedNow = usable / bytesPerFrame
                                    framesFed += fedNow
                                    remainingFrames -= fedNow
                                    encoder.queueInputBuffer(inIdx, 0, usable, ptsUs, 0)
                                    onProgress(framesFed.toFloat() / frameCount)
                                }
                            }
                        }
                    }

                    val outIdx = encoder.dequeueOutputBuffer(info, 10_000)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            muxerTrack = muxer.addTrack(encoder.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                        outIdx >= 0 -> {
                            val outBuf = encoder.getOutputBuffer(outIdx)
                            if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) info.size = 0
                            if (info.size > 0 && muxerStarted && outBuf != null) {
                                outBuf.position(info.offset)
                                outBuf.limit(info.offset + info.size)
                                muxer.writeSampleData(muxerTrack, outBuf, info)
                            }
                            encoder.releaseOutputBuffer(outIdx, false)
                            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                        }
                    }
                }
            }
        } finally {
            runCatching { encoder.stop() }
            runCatching { encoder.release() }
            if (muxerStarted) runCatching { muxer.stop() }
            runCatching { muxer.release() }
        }
    }

    private fun saveToMusicResonancia(
        context: Context,
        srcFile: File,
        fileName: String,
        mimeType: String
    ): Uri {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Audio.Media.MIME_TYPE, mimeType)
                put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/Resonancia")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("No se pudo crear el archivo en Música/Resonancia")
            resolver.openOutputStream(uri)?.use { os ->
                srcFile.inputStream().use { it.copyTo(os) }
            }
            values.clear()
            values.put(MediaStore.Audio.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        } else {
            @Suppress("DEPRECATION")
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
                "Resonancia"
            ).apply { if (!exists()) mkdirs() }
            val dest = File(dir, fileName)
            srcFile.copyTo(dest, overwrite = true)
            Uri.fromFile(dest)
        }
    }

    /** Iterative in-place Radix-2 Cooley-Tukey FFT. */
    private fun fftRadix2(real: DoubleArray, imag: DoubleArray) {
        val n = real.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]; real[i] = real[j]; real[j] = tr
                val ti = imag[i]; imag[i] = imag[j]; imag[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val ang = -2.0 * PI / len
            val wLenR = cos(ang)
            val wLenI = sin(ang)
            var i = 0
            while (i < n) {
                var wR = 1.0
                var wI = 0.0
                for (k in 0 until len / 2) {
                    val uR = real[i + k]
                    val uI = imag[i + k]
                    val vR = real[i + k + len / 2] * wR - imag[i + k + len / 2] * wI
                    val vI = real[i + k + len / 2] * wI + imag[i + k + len / 2] * wR
                    real[i + k] = uR + vR
                    imag[i + k] = uI + vI
                    real[i + k + len / 2] = uR - vR
                    imag[i + k + len / 2] = uI - vI
                    val nextWR = wR * wLenR - wI * wLenI
                    wI = wR * wLenI + wI * wLenR
                    wR = nextWR
                }
                i += len
            }
            len = len shl 1
        }
    }
}

private class BiquadFilter(
    private val b0: Double,
    private val b1: Double,
    private val b2: Double,
    private val a1: Double,
    private val a2: Double
) {
    private var z1 = 0.0
    private var z2 = 0.0

    fun process(x: Double): Double {
        val y = b0 * x + z1
        z1 = b1 * x - a1 * y + z2
        z2 = b2 * x - a2 * y
        return y
    }

    companion object {
        fun highPass(sampleRate: Double, freqHz: Double, q: Double): BiquadFilter {
            val w0 = 2.0 * PI * freqHz / sampleRate
            val alpha = sin(w0) / (2.0 * q)
            val cosW0 = cos(w0)
            val a0 = 1.0 + alpha
            return BiquadFilter(
                b0 = ((1.0 + cosW0) / 2.0) / a0,
                b1 = (-(1.0 + cosW0)) / a0,
                b2 = ((1.0 + cosW0) / 2.0) / a0,
                a1 = (-2.0 * cosW0) / a0,
                a2 = (1.0 - alpha) / a0
            )
        }

        fun lowShelf(sampleRate: Double, freqHz: Double, gainDb: Double): BiquadFilter {
            val a = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * freqHz / sampleRate
            val cosW0 = cos(w0)
            val alpha = sin(w0) / 2.0 * sqrt(2.0)
            val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
            val a0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha
            return BiquadFilter(
                b0 = (a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha)) / a0,
                b1 = (2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)) / a0,
                b2 = (a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha)) / a0,
                a1 = (-2.0 * ((a - 1.0) + (a + 1.0) * cosW0)) / a0,
                a2 = ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha) / a0
            )
        }

        fun highShelf(sampleRate: Double, freqHz: Double, gainDb: Double): BiquadFilter {
            val a = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * freqHz / sampleRate
            val cosW0 = cos(w0)
            val alpha = sin(w0) / 2.0 * sqrt(2.0)
            val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
            val a0 = (a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha
            return BiquadFilter(
                b0 = (a * ((a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha)) / a0,
                b1 = (-2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)) / a0,
                b2 = (a * ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha)) / a0,
                a1 = (2.0 * ((a - 1.0) - (a + 1.0) * cosW0)) / a0,
                a2 = ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha) / a0
            )
        }
    }
}
