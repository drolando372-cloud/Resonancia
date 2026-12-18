package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.EqPreset
import com.example.audio.EqPresets
import com.example.audio.EqualizerState
import com.example.audio.TechnicalAudioInfo
import com.example.data.EqProfileEntity
import com.example.data.NormalizationEntity
import com.example.ui.components.GlowCard
import com.example.ui.components.PressablePill
import com.example.ui.components.formatBytes
import com.example.ui.components.formatDuration
import com.example.ui.theme.LocalResonanciaTheme

@Composable
fun AudioLabScreen(
    eqState: EqualizerState,
    customProfiles: List<EqProfileEntity>,
    perSongEqEnabled: Boolean,
    hasActiveTrack: Boolean,
    activeTrackTitle: String?,
    normalizationEnabled: Boolean,
    currentNormalization: NormalizationEntity?,
    isAnalyzingNorm: Boolean,
    techInfo: TechnicalAudioInfo?,
    onBack: () -> Unit,
    onToggleEq: (Boolean) -> Unit,
    onBandChange: (Int, Int) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onApplyPreset: (EqPreset) -> Unit,
    onApplyProfile: (EqProfileEntity) -> Unit,
    onSaveProfile: (String) -> Unit,
    onDeleteProfile: (Long) -> Unit,
    onTogglePerSongEq: (Boolean) -> Unit,
    onToggleNormalization: (Boolean) -> Unit,
    onAnalyzeNormalization: () -> Unit
) {
    BackHandler(onBack = onBack)
    val theme = LocalResonanciaTheme.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("lab_back")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = theme.onBg)
            }
            Column {
                Text("Laboratorio de Audio", style = MaterialTheme.typography.headlineMedium, color = theme.onBg)
                Text(
                    activeTrackTitle ?: "Ajustes globales de sonido",
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.primary
                )
            }
        }
        AudioLabContent(
            eqState = eqState,
            customProfiles = customProfiles,
            perSongEqEnabled = perSongEqEnabled,
            hasActiveTrack = hasActiveTrack,
            normalizationEnabled = normalizationEnabled,
            currentNormalization = currentNormalization,
            isAnalyzingNorm = isAnalyzingNorm,
            techInfo = techInfo,
            onToggleEq = onToggleEq,
            onBandChange = onBandChange,
            onBassBoostChange = onBassBoostChange,
            onApplyPreset = onApplyPreset,
            onApplyProfile = onApplyProfile,
            onSaveProfile = onSaveProfile,
            onDeleteProfile = onDeleteProfile,
            onTogglePerSongEq = onTogglePerSongEq,
            onToggleNormalization = onToggleNormalization,
            onAnalyzeNormalization = onAnalyzeNormalization
        )
    }
}

@Composable
fun AudioLabContent(
    eqState: EqualizerState,
    customProfiles: List<EqProfileEntity>,
    perSongEqEnabled: Boolean,
    hasActiveTrack: Boolean,
    normalizationEnabled: Boolean,
    currentNormalization: NormalizationEntity?,
    isAnalyzingNorm: Boolean,
    techInfo: TechnicalAudioInfo?,
    onToggleEq: (Boolean) -> Unit,
    onBandChange: (Int, Int) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onApplyPreset: (EqPreset) -> Unit,
    onApplyProfile: (EqProfileEntity) -> Unit,
    onSaveProfile: (String) -> Unit,
    onDeleteProfile: (Long) -> Unit,
    onTogglePerSongEq: (Boolean) -> Unit,
    onToggleNormalization: (Boolean) -> Unit,
    onAnalyzeNormalization: () -> Unit
) {
    val theme = LocalResonanciaTheme.current
    var showSaveProfileDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Equalizer card
        GlowCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Equalizer, contentDescription = null, tint = theme.primary)
                        Column {
                            Text("Ecualizador", style = MaterialTheme.typography.titleLarge, color = theme.onBg)
                            Text(
                                if (eqState.supported) "Motor Android activo · ${eqState.bands.size} bandas"
                                else "Se activará al reproducir audio",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.onMuted
                            )
                        }
                    }
                    Switch(
                        checked = eqState.enabled,
                        onCheckedChange = onToggleEq,
                        colors = SwitchDefaults.colors(checkedTrackColor = theme.primary),
                        modifier = Modifier.testTag("eq_toggle")
                    )
                }

                // Per-song toggle
                if (hasActiveTrack) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = theme.bgPrimary.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, if (perSongEqEnabled) theme.primary else theme.borderColor.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Solo para esta canción", style = MaterialTheme.typography.titleMedium, color = theme.onBg)
                                Text(
                                    "Guarda una curva exclusiva sin alterar el ecualizador general.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = theme.onMuted
                                )
                            }
                            Switch(
                                checked = perSongEqEnabled,
                                onCheckedChange = onTogglePerSongEq,
                                colors = SwitchDefaults.colors(checkedTrackColor = theme.primary),
                                modifier = Modifier.testTag("per_song_eq_toggle")
                            )
                        }
                    }
                }

                // 10 default presets
                Text("Perfiles predeterminados", style = MaterialTheme.typography.labelLarge, color = theme.onMuted)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EqPresets.defaults.forEach { preset ->
                        PressablePill(
                            label = preset.name,
                            selected = eqState.activePresetName == preset.name,
                            onClick = { onApplyPreset(preset) }
                        )
                    }
                }

                // Frequency bands sliders
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    eqState.bands.forEachIndexed { idx, band ->
                        val dbVal = band.levelMb / 100f
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                band.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = theme.onBg,
                                modifier = Modifier.width(68.dp)
                            )
                            Slider(
                                value = band.levelMb.toFloat(),
                                onValueChange = { onBandChange(idx, it.toInt()) },
                                valueRange = eqState.minBandMb.toFloat()..eqState.maxBandMb.toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = theme.primary,
                                    activeTrackColor = theme.primary,
                                    inactiveTrackColor = theme.borderColor.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "%+.1f dB".format(dbVal),
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.primary,
                                modifier = Modifier.width(56.dp)
                            )
                        }
                    }
                }

                // Bass boost slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Bajos +", style = MaterialTheme.typography.labelLarge, color = theme.secondary, modifier = Modifier.width(68.dp))
                    Slider(
                        value = eqState.bassBoostStrength.toFloat(),
                        onValueChange = { onBassBoostChange(it.toInt()) },
                        valueRange = 0f..1000f,
                        colors = SliderDefaults.colors(
                            thumbColor = theme.secondary,
                            activeTrackColor = theme.secondary,
                            inactiveTrackColor = theme.borderColor.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "${eqState.bassBoostStrength / 10}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.secondary,
                        modifier = Modifier.width(56.dp)
                    )
                }

                // Custom profiles header & save button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Perfiles personalizados", style = MaterialTheme.typography.labelLarge, color = theme.onMuted)
                    TextButton(
                        onClick = { showSaveProfileDialog = true },
                        modifier = Modifier.testTag("btn_save_eq_profile")
                    ) {
                        Icon(Icons.Outlined.Save, contentDescription = null, tint = theme.primary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Guardar actual", color = theme.primary, style = MaterialTheme.typography.labelLarge)
                    }
                }

                if (customProfiles.isEmpty()) {
                    Text(
                        "Ajusta las bandas y guarda tu propio perfil.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = theme.onMuted
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        customProfiles.forEach { prof ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = theme.bgPrimary.copy(alpha = 0.5f),
                                border = BorderStroke(
                                    1.dp,
                                    if (eqState.activePresetName == prof.name) theme.primary else theme.borderColor.copy(alpha = 0.4f)
                                ),
                                modifier = Modifier.fillMaxWidth().clickable { onApplyProfile(prof) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(prof.name, style = MaterialTheme.typography.bodyLarge, color = theme.onBg, modifier = Modifier.weight(1f))
                                    IconButton(onClick = { onDeleteProfile(prof.id) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Eliminar perfil", tint = theme.onMuted)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Volume Normalization (-16 dBFS)
        GlowCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.GraphicEq, contentDescription = null, tint = theme.primary)
                        Column {
                            Text("Normalización (-16 dBFS)", style = MaterialTheme.typography.titleLarge, color = theme.onBg)
                            Text("Reduce saltos de volumen entre canciones.", style = MaterialTheme.typography.labelSmall, color = theme.onMuted)
                        }
                    }
                    Switch(
                        checked = normalizationEnabled,
                        onCheckedChange = onToggleNormalization,
                        colors = SwitchDefaults.colors(checkedTrackColor = theme.primary),
                        modifier = Modifier.testTag("norm_toggle")
                    )
                }

                if (currentNormalization != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        StatBadge("RMS", "${"%.1f".format(currentNormalization.rmsDbfs)} dBFS")
                        StatBadge("Pico", "${"%.1f".format(currentNormalization.peakDbfs)} dBFS")
                        StatBadge("Ganancia", "%+.1f dB".format(currentNormalization.gainDb))
                    }
                }

                Button(
                    onClick = onAnalyzeNormalization,
                    enabled = hasActiveTrack && !isAnalyzingNorm,
                    colors = ButtonDefaults.buttonColors(containerColor = theme.primary),
                    modifier = Modifier.fillMaxWidth().testTag("btn_analyze_norm")
                ) {
                    if (isAnalyzingNorm) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Analizando 5 fragmentos…", color = MaterialTheme.colorScheme.onPrimary)
                    } else {
                        Text("Analizar canción actual", color = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            }
        }

        // 3. Technical File Information
        GlowCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Info, contentDescription = null, tint = theme.primary)
                    Text("Información técnica", style = MaterialTheme.typography.titleLarge, color = theme.onBg)
                }
                if (techInfo == null) {
                    Text(
                        "Selecciona o reproduce una canción para ver sus metadatos técnicos.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = theme.onMuted
                    )
                } else {
                    TechRow("Archivo", techInfo.fileName)
                    TechRow("Formato", "${techInfo.formatLabel} (${if (techInfo.isLossless) "Sin pérdida" else "Con pérdida"})")
                    TechRow("Tamaño", formatBytes(techInfo.sizeBytes))
                    TechRow("Frecuencia", if (techInfo.sampleRateHz > 0) "${techInfo.sampleRateHz} Hz" else "—")
                    TechRow("Canales", when (techInfo.channels) { 1 -> "Mono (1)"; 2 -> "Estéreo (2)"; else -> "${techInfo.channels}" })
                    TechRow("Bitrate", if (techInfo.bitrateKbps > 0) "${techInfo.bitrateKbps} kbps" else "—")
                    TechRow("Duración", formatDuration(techInfo.durationMs))
                    TechRow("Códec", techInfo.codecInfo)
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }

    if (showSaveProfileDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveProfileDialog = false },
            containerColor = theme.bgSecondary,
            title = { Text("Guardar perfil EQ", color = theme.onBg) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre del perfil") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        onSaveProfile(name)
                        showSaveProfileDialog = false
                    }
                ) { Text("Guardar", color = theme.primary) }
            },
            dismissButton = {
                TextButton(onClick = { showSaveProfileDialog = false }) { Text("Cancelar", color = theme.onMuted) }
            }
        )
    }
}

@Composable
private fun StatBadge(label: String, value: String) {
    val theme = LocalResonanciaTheme.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = theme.onMuted)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = theme.primary)
    }
}

@Composable
fun TechRow(label: String, value: String) {
    val theme = LocalResonanciaTheme.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = theme.onMuted)
        Text(value, style = MaterialTheme.typography.labelLarge, color = theme.onBg)
    }
}
