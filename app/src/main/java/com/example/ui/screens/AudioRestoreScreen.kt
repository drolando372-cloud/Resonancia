package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.RestoreExportFormat
import com.example.audio.RestoreParameters
import com.example.data.TrackEntity
import com.example.ui.RestoreUiState
import com.example.ui.components.GlowCard
import com.example.ui.components.PressablePill
import com.example.ui.components.formatBytes
import com.example.ui.components.formatDuration
import com.example.ui.theme.LocalResonanciaTheme

@Composable
fun AudioRestoreScreen(
    tracks: List<TrackEntity>,
    state: RestoreUiState,
    onBack: () -> Unit,
    onSelectTrack: (Long) -> Unit,
    onUpdateParams: ((RestoreParameters) -> RestoreParameters) -> Unit,
    onStartExport: () -> Unit,
    onCancelExport: () -> Unit
) {
    BackHandler(onBack = onBack)
    val theme = LocalResonanciaTheme.current
    var showSelector by remember { mutableStateOf(false) }
    val selectedTrack = tracks.find { it.id == state.selectedTrackId }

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
            IconButton(onClick = onBack, modifier = Modifier.testTag("restore_back")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = theme.onBg)
            }
            Column {
                Text("Audio Restore", style = MaterialTheme.typography.headlineMedium, color = theme.onBg)
                Text("Diagnóstico FFT y exportación DSP sin tocar el original", style = MaterialTheme.typography.labelSmall, color = theme.primary)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Song selector card
            GlowCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Archivo a analizar", style = MaterialTheme.typography.labelLarge, color = theme.primary)
                    Box {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = theme.bgPrimary.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, theme.borderColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = tracks.isNotEmpty() && !state.isExporting) { showSelector = true }
                                .testTag("restore_track_picker")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = selectedTrack?.let { "${it.title} — ${it.artist}" }
                                        ?: if (tracks.isEmpty()) "No hay canciones en tu biblioteca" else "Seleccionar canción…",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = theme.onBg,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, tint = theme.primary)
                            }
                        }
                        DropdownMenu(
                            expanded = showSelector,
                            onDismissRequest = { showSelector = false },
                            containerColor = theme.bgSecondary
                        ) {
                            tracks.forEach { tr ->
                                DropdownMenuItem(
                                    text = { Text("${tr.title} — ${tr.artist}", color = theme.onBg, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    onClick = {
                                        onSelectTrack(tr.id)
                                        showSelector = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Diagnostic progress or report
            if (state.isDiagnosing) {
                GlowCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = theme.primary, modifier = Modifier.size(28.dp))
                        Text("Calculando espectro FFT y métricas técnicas…", style = MaterialTheme.typography.bodyLarge, color = theme.onBg)
                    }
                }
            } else state.report?.let { report ->
                GlowCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Puntuación técnica estimada", style = MaterialTheme.typography.labelLarge, color = theme.onMuted)
                                Text(report.classification, style = MaterialTheme.typography.titleLarge, color = theme.primary)
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = theme.primary.copy(alpha = 0.16f),
                                border = BorderStroke(1.5.dp, theme.primary)
                            ) {
                                Text(
                                    "${report.qualityScore}/100",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = theme.primary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }

                        // Real FFT Spectrum Chart
                        Text("Espectro de frecuencias (FFT)", style = MaterialTheme.typography.labelLarge, color = theme.onBg)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = theme.bgPrimary.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, theme.borderColor.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth().height(130.dp)
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                                val bars = report.spectrumMagnitudes
                                if (bars.isNotEmpty()) {
                                    val gap = 3f
                                    val barW = (size.width - gap * (bars.size - 1)) / bars.size
                                    bars.forEachIndexed { idx, mag ->
                                        val h = (size.height * mag.coerceIn(0.04f, 1f))
                                        val x = idx * (barW + gap)
                                        drawRect(
                                            brush = Brush.verticalGradient(
                                                colors = listOf(theme.primary, theme.secondary.copy(alpha = 0.45f)),
                                                startY = size.height - h,
                                                endY = size.height
                                            ),
                                            topLeft = Offset(x, size.height - h),
                                            size = Size(barW, h)
                                        )
                                    }
                                    // High-frequency cutoff line
                                    val nyquist = (report.techInfo.sampleRateHz / 2).coerceAtLeast(1)
                                    if (report.estimatedCutoffHz > 0) {
                                        val frac = (report.estimatedCutoffHz.toFloat() / nyquist).coerceIn(0f, 1f)
                                        val cx = frac * size.width
                                        drawLine(
                                            color = theme.secondary,
                                            start = Offset(cx, 0f),
                                            end = Offset(cx, size.height),
                                            strokeWidth = 3f
                                        )
                                    }
                                }
                            }
                        }
                        if (report.estimatedCutoffHz > 0) {
                            Text(
                                "Corte estimado de agudos: ~${"%.1f".format(report.estimatedCutoffHz / 1000f)} kHz",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.secondary
                            )
                        }

                        // Metadata grid
                        TechRow("Formato", "${report.techInfo.formatLabel} · ${if (report.techInfo.isLossless) "Sin pérdida" else "Con pérdida"}")
                        TechRow("Frecuencia", "${report.techInfo.sampleRateHz} Hz")
                        TechRow("Canales", if (report.techInfo.channels == 1) "Mono" else "Estéreo (${report.techInfo.channels})")
                        TechRow("Bitrate est.", "${report.techInfo.bitrateKbps} kbps")
                        TechRow("Tamaño / Duración", "${formatBytes(report.techInfo.sizeBytes)} · ${formatDuration(report.techInfo.durationMs)}")

                        Text("Hallazgos técnicos", style = MaterialTheme.typography.labelLarge, color = theme.primary)
                        report.findings.forEach { f ->
                            Text("• $f", style = MaterialTheme.typography.bodyMedium, color = theme.onBg)
                        }
                        Text("Recomendaciones", style = MaterialTheme.typography.labelLarge, color = theme.secondary)
                        report.recommendations.forEach { r ->
                            Text("• $r", style = MaterialTheme.typography.bodyMedium, color = theme.onMuted)
                        }
                    }
                }
            }

            // Processing parameters card
            GlowCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.AutoFixHigh, contentDescription = null, tint = theme.primary)
                        Text("Procesamiento DSP", style = MaterialTheme.typography.titleLarge, color = theme.onBg)
                    }

                    ToggleParamRow(
                        title = "Normalizar a -16 dBFS",
                        subtitle = "Iguala el volumen sin recortar picos.",
                        checked = state.params.normalizeToMinus16Dbfs,
                        onCheckedChange = { v -> onUpdateParams { it.copy(normalizeToMinus16Dbfs = v) } }
                    )
                    ToggleParamRow(
                        title = "Filtro subsónico (20 Hz)",
                        subtitle = "Filtro pasa-altos biquad para eliminar subgraves inaudibles.",
                        checked = state.params.subsonicFilter20Hz,
                        onCheckedChange = { v -> onUpdateParams { it.copy(subsonicFilter20Hz = v) } }
                    )
                    ToggleParamRow(
                        title = "Recortar silencio inicial/final",
                        subtitle = "Elimina pausas muertas al comienzo y al final.",
                        checked = state.params.trimSilence,
                        onCheckedChange = { v -> onUpdateParams { it.copy(trimSilence = v) } }
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Calidez", style = MaterialTheme.typography.labelLarge, color = theme.onBg, modifier = Modifier.width(72.dp))
                        Slider(
                            value = state.params.warmthDb,
                            onValueChange = { v -> onUpdateParams { it.copy(warmthDb = v) } },
                            valueRange = 0f..4f,
                            colors = SliderDefaults.colors(thumbColor = theme.primary, activeTrackColor = theme.primary),
                            modifier = Modifier.weight(1f)
                        )
                        Text("+${"%.1f".format(state.params.warmthDb)} dB", style = MaterialTheme.typography.labelSmall, color = theme.primary, modifier = Modifier.width(56.dp))
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Claridad", style = MaterialTheme.typography.labelLarge, color = theme.onBg, modifier = Modifier.width(72.dp))
                        Slider(
                            value = state.params.clarityDb,
                            onValueChange = { v -> onUpdateParams { it.copy(clarityDb = v) } },
                            valueRange = 0f..4f,
                            colors = SliderDefaults.colors(thumbColor = theme.secondary, activeTrackColor = theme.secondary),
                            modifier = Modifier.weight(1f)
                        )
                        Text("+${"%.1f".format(state.params.clarityDb)} dB", style = MaterialTheme.typography.labelSmall, color = theme.secondary, modifier = Modifier.width(56.dp))
                    }

                    Text("Formato de exportación", style = MaterialTheme.typography.labelLarge, color = theme.onMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RestoreExportFormat.entries.forEach { fmt ->
                            PressablePill(
                                label = fmt.extension.uppercase(),
                                selected = state.params.format == fmt,
                                onClick = { onUpdateParams { it.copy(format = fmt) } },
                                icon = Icons.Outlined.GraphicEq
                            )
                        }
                    }
                    Text(
                        "Destino: Música/Resonancia · El archivo original permanece intacto.",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.onMuted
                    )

                    if (state.isExporting) {
                        LinearProgressIndicator(
                            progress = { state.exportProgress.coerceIn(0f, 1f) },
                            color = theme.primary,
                            trackColor = theme.borderColor.copy(alpha = 0.3f),
                            modifier = Modifier.fillMaxWidth().height(8.dp)
                        )
                        Text(state.exportStatus, style = MaterialTheme.typography.bodyMedium, color = theme.primary)
                        OutlinedButton(
                            onClick = onCancelExport,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth().testTag("btn_cancel_restore")
                        ) {
                            Text("Cancelar procesamiento", color = MaterialTheme.colorScheme.error)
                        }
                    } else {
                        Button(
                            onClick = onStartExport,
                            enabled = selectedTrack != null,
                            colors = ButtonDefaults.buttonColors(containerColor = theme.primary),
                            modifier = Modifier.fillMaxWidth().testTag("btn_export_restore")
                        ) {
                            Text("Procesar y exportar copia", color = MaterialTheme.colorScheme.onPrimary)
                        }
                    }

                    state.errorMessage?.let { err ->
                        Text(err, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                    }

                    state.lastResult?.let { res ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = theme.primary.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, theme.primary)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = theme.primary)
                                Column {
                                    Text("Copia añadida a tu biblioteca", style = MaterialTheme.typography.titleMedium, color = theme.onBg)
                                    Text(res.displayLocation, style = MaterialTheme.typography.labelSmall, color = theme.primary)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ToggleParamRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val theme = LocalResonanciaTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = theme.onBg)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = theme.onMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = theme.primary)
        )
    }
}
