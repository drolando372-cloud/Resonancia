package com.example.audio

import android.media.audiofx.Visualizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sqrt

data class VisualizerSnapshot(
    val bands: FloatArray = FloatArray(32),
    val waveform: FloatArray = FloatArray(48),
    val bass: Float = 0f,
    val mid: Float = 0f,
    val treble: Float = 0f,
    val rms: Float = 0f,
    val isLiveCapture: Boolean = false
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is VisualizerSnapshot) return false
        return rms == other.rms && bass == other.bass && mid == other.mid &&
            treble == other.treble && isLiveCapture == other.isLiveCapture &&
            bands.contentEquals(other.bands) && waveform.contentEquals(other.waveform)
    }

    override fun hashCode(): Int {
        var result = bands.contentHashCode()
        result = 31 * result + waveform.contentHashCode()
        result = 31 * result + rms.hashCode()
        result = 31 * result + isLiveCapture.hashCode()
        return result
    }
}

class VisualizerEngine {
    private var visualizer: Visualizer? = null
    private var attachedSessionId: Int = -1
    private val _snapshot = MutableStateFlow(VisualizerSnapshot())
    val snapshot: StateFlow<VisualizerSnapshot> = _snapshot.asStateFlow()

    private val smoothBands = FloatArray(32)

    fun attach(audioSessionId: Int, hasRecordPermission: Boolean) {
        if (!hasRecordPermission || audioSessionId <= 0) {
            release()
            return
        }
        if (attachedSessionId == audioSessionId && visualizer != null) return
        release()
        runCatching {
            val maxSize = Visualizer.getCaptureSizeRange()[1].coerceAtMost(1024)
            val vis = Visualizer(audioSessionId).apply {
                captureSize = maxSize
                setDataCaptureListener(
                    object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(
                            v: Visualizer?,
                            waveform: ByteArray?,
                            samplingRate: Int
                        ) {
                            if (waveform == null || waveform.isEmpty()) return
                            var sumSq = 0.0
                            val waveOut = FloatArray(48)
                            val step = max(1, waveform.size / waveOut.size)
                            for (i in waveform.indices) {
                                val s = ((waveform[i].toInt() and 0xFF) - 128) / 128f
                                sumSq += s * s
                            }
                            for (i in waveOut.indices) {
                                val idx = (i * step).coerceAtMost(waveform.lastIndex)
                                waveOut[i] = ((waveform[idx].toInt() and 0xFF) - 128) / 128f
                            }
                            val rms = sqrt(sumSq / waveform.size).toFloat().coerceIn(0f, 1f)
                            _snapshot.value = _snapshot.value.copy(
                                waveform = waveOut,
                                rms = rms,
                                isLiveCapture = true
                            )
                        }

                        override fun onFftDataCapture(
                            v: Visualizer?,
                            fft: ByteArray?,
                            samplingRate: Int
                        ) {
                            if (fft == null || fft.size < 4) return
                            val bins = fft.size / 2
                            val raw = FloatArray(32)
                            var bassSum = 0f
                            var midSum = 0f
                            var trebleSum = 0f
                            for (b in 0 until 32) {
                                // Logarithmic bin grouping for natural musical spectrum
                                val startBin = (1 + (b * b * (bins - 2) / 1024)).coerceIn(1, bins - 1)
                                val endBin = (1 + ((b + 1) * (b + 1) * (bins - 2) / 1024)).coerceIn(startBin, bins - 1)
                                var peak = 0f
                                for (k in startBin..endBin) {
                                    val re = fft[2 * k].toFloat()
                                    val im = fft[2 * k + 1].toFloat()
                                    val mag = hypot(re, im)
                                    if (mag > peak) peak = mag
                                }
                                val norm = (ln(1f + peak) / 5.2f).coerceIn(0f, 1f)
                                smoothBands[b] = smoothBands[b] * 0.6f + norm * 0.4f
                                raw[b] = smoothBands[b]
                                when {
                                    b < 8 -> bassSum += smoothBands[b]
                                    b < 20 -> midSum += smoothBands[b]
                                    else -> trebleSum += smoothBands[b]
                                }
                            }
                            _snapshot.value = _snapshot.value.copy(
                                bands = raw,
                                bass = (bassSum / 8f).coerceIn(0f, 1f),
                                mid = (midSum / 12f).coerceIn(0f, 1f),
                                treble = (trebleSum / 12f).coerceIn(0f, 1f),
                                isLiveCapture = true
                            )
                        }
                    },
                    Visualizer.getMaxCaptureRate() / 2,
                    true,
                    true
                )
                enabled = true
            }
            visualizer = vis
            attachedSessionId = audioSessionId
        }.onFailure {
            release()
        }
    }

    fun release() {
        runCatching {
            visualizer?.enabled = false
            visualizer?.release()
        }
        visualizer = null
        attachedSessionId = -1
        _snapshot.value = _snapshot.value.copy(isLiveCapture = false)
    }
}
