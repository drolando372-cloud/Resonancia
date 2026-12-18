package com.example.audio

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class EqBandInfo(
    val index: Short,
    val centerFreqHz: Int,
    val label: String,
    val levelMb: Int
)

data class EqPreset(
    val name: String,
    /** Gains in dB for 5 reference bands: 60Hz, 230Hz, 910Hz, 3.6kHz, 14kHz */
    val dbCurve: List<Float>,
    val bassBoost: Int = 0
)

data class EqualizerState(
    val supported: Boolean = false,
    val enabled: Boolean = false,
    val minBandMb: Int = -1500,
    val maxBandMb: Int = 1500,
    val bands: List<EqBandInfo> = defaultFallbackBands(),
    val bassBoostSupported: Boolean = false,
    val bassBoostStrength: Int = 0,
    val activePresetName: String = "Plano"
)

fun defaultFallbackBands(): List<EqBandInfo> = listOf(
    EqBandInfo(0, 60, "60 Hz", 0),
    EqBandInfo(1, 230, "230 Hz", 0),
    EqBandInfo(2, 910, "910 Hz", 0),
    EqBandInfo(3, 3600, "3.6 kHz", 0),
    EqBandInfo(4, 14000, "14 kHz", 0)
)

object EqPresets {
    val defaults = listOf(
        EqPreset("Plano", listOf(0f, 0f, 0f, 0f, 0f), 0),
        EqPreset("Rock", listOf(4f, 2f, -1f, 3f, 4f), 250),
        EqPreset("Pop", listOf(-1f, 2f, 4f, 2f, -1f), 120),
        EqPreset("Voz", listOf(-2f, 1f, 5f, 3f, 0f), 0),
        EqPreset("Bajos", listOf(7f, 4f, 0f, -1f, -2f), 650),
        EqPreset("Agudos", listOf(-2f, -1f, 1f, 4f, 7f), 0),
        EqPreset("Clásica", listOf(3f, 2f, -1f, 2f, 4f), 80),
        EqPreset("Jazz", listOf(3f, 1f, -1f, 2f, 3f), 150),
        EqPreset("Metal", listOf(5f, 2f, -3f, 3f, 5f), 400),
        EqPreset("Podcast", listOf(-4f, 0f, 5f, 4f, -1f), 0)
    )
}

class EqualizerEngine {
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var sessionId: Int = -1

    private val _state = MutableStateFlow(EqualizerState())
    val state: StateFlow<EqualizerState> = _state.asStateFlow()

    fun attach(audioSessionId: Int) {
        if (audioSessionId <= 0) return
        if (sessionId == audioSessionId && equalizer != null) return
        release()

        val prev = _state.value
        val eq = runCatching { Equalizer(0, audioSessionId) }.getOrNull()
        val bb = runCatching { BassBoost(0, audioSessionId) }.getOrNull()
        sessionId = audioSessionId
        equalizer = eq
        bassBoost = bb

        if (eq != null) {
            val numBands = eq.numberOfBands
            val range = eq.bandLevelRange
            val minMb = range.getOrNull(0)?.toInt() ?: -1500
            val maxMb = range.getOrNull(1)?.toInt() ?: 1500
            val bands = (0 until numBands).map { i ->
                val idx = i.toShort()
                val hz = (eq.getCenterFreq(idx) / 1000)
                val label = if (hz >= 1000) "${"%.1f".format(hz / 1000f)} kHz" else "$hz Hz"
                val savedMb = prev.bands.getOrNull(i)?.levelMb?.coerceIn(minMb, maxMb) ?: 0
                runCatching { eq.setBandLevel(idx, savedMb.toShort()) }
                EqBandInfo(idx, hz, label, savedMb)
            }
            runCatching { eq.enabled = prev.enabled }
            runCatching {
                bb?.enabled = prev.enabled && prev.bassBoostStrength > 0
                bb?.setStrength(prev.bassBoostStrength.coerceIn(0, 1000).toShort())
            }
            _state.value = EqualizerState(
                supported = true,
                enabled = prev.enabled,
                minBandMb = minMb,
                maxBandMb = maxMb,
                bands = bands,
                bassBoostSupported = bb?.strengthSupported == true,
                bassBoostStrength = prev.bassBoostStrength,
                activePresetName = prev.activePresetName
            )
        } else {
            _state.value = prev.copy(supported = false, bassBoostSupported = false)
        }
    }

    fun setEnabled(enabled: Boolean) {
        runCatching { equalizer?.enabled = enabled }
        runCatching { bassBoost?.enabled = enabled && _state.value.bassBoostStrength > 0 }
        _state.value = _state.value.copy(enabled = enabled)
    }

    fun setBandLevel(bandIndex: Int, levelMb: Int) {
        val current = _state.value
        val clamped = levelMb.coerceIn(current.minBandMb, current.maxBandMb)
        runCatching { equalizer?.setBandLevel(bandIndex.toShort(), clamped.toShort()) }
        val updated = current.bands.mapIndexed { idx, b ->
            if (idx == bandIndex) b.copy(levelMb = clamped) else b
        }
        _state.value = current.copy(bands = updated, activePresetName = "Personalizado")
    }

    fun setBassBoost(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        runCatching {
            bassBoost?.enabled = _state.value.enabled && clamped > 0
            bassBoost?.setStrength(clamped.toShort())
        }
        _state.value = _state.value.copy(bassBoostStrength = clamped)
    }

    fun applyPreset(preset: EqPreset) {
        val current = _state.value
        val updated = current.bands.mapIndexed { idx, band ->
            val t = if (current.bands.size > 1) idx.toFloat() / (current.bands.size - 1) else 0.5f
            val db = interpolateCurve(preset.dbCurve, t)
            val mb = (db * 100f).toInt().coerceIn(current.minBandMb, current.maxBandMb)
            runCatching { equalizer?.setBandLevel(band.index, mb.toShort()) }
            band.copy(levelMb = mb)
        }
        val bbVal = preset.bassBoost.coerceIn(0, 1000)
        runCatching {
            bassBoost?.enabled = current.enabled && bbVal > 0
            bassBoost?.setStrength(bbVal.toShort())
        }
        _state.value = current.copy(
            bands = updated,
            bassBoostStrength = bbVal,
            activePresetName = preset.name
        )
    }

    fun applyLevels(levelsMb: List<Int>, bassBoostVal: Int, presetName: String) {
        val current = _state.value
        val updated = current.bands.mapIndexed { idx, band ->
            val mb = levelsMb.getOrNull(idx)?.coerceIn(current.minBandMb, current.maxBandMb) ?: 0
            runCatching { equalizer?.setBandLevel(band.index, mb.toShort()) }
            band.copy(levelMb = mb)
        }
        val bbClamped = bassBoostVal.coerceIn(0, 1000)
        runCatching {
            bassBoost?.enabled = current.enabled && bbClamped > 0
            bassBoost?.setStrength(bbClamped.toShort())
        }
        _state.value = current.copy(
            bands = updated,
            bassBoostStrength = bbClamped,
            activePresetName = presetName
        )
    }

    fun currentLevelsMb(): List<Int> = _state.value.bands.map { it.levelMb }

    private fun interpolateCurve(curve: List<Float>, t: Float): Float {
        if (curve.isEmpty()) return 0f
        if (curve.size == 1) return curve[0]
        val scaled = t.coerceIn(0f, 1f) * (curve.size - 1)
        val lo = scaled.toInt().coerceIn(0, curve.lastIndex)
        val hi = (lo + 1).coerceIn(0, curve.lastIndex)
        val frac = scaled - lo
        return curve[lo] + (curve[hi] - curve[lo]) * frac
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        equalizer = null
        bassBoost = null
        sessionId = -1
    }
}
