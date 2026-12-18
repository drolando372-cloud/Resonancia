package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppPreferences
import com.example.data.ErrorLogEntity
import com.example.data.ScanScope
import com.example.data.SleepTimerOption
import com.example.ui.components.GlowCard
import com.example.ui.components.formatDateTime
import com.example.ui.theme.LocalResonanciaTheme

@Composable
fun SettingsScreen(
    prefs: AppPreferences,
    hiddenCount: Int,
    sleepOption: SleepTimerOption,
    errorLogs: List<ErrorLogEntity>,
    onBack: () -> Unit,
    onToggleAutoScan: (Boolean) -> Unit,
    onSelectScanScope: (ScanScope) -> Unit,
    onScanNow: () -> Unit,
    onRestoreHidden: () -> Unit,
    onOpenThemePicker: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenLab: () -> Unit,
    onOpenRestore: () -> Unit,
    onClearErrors: () -> Unit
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
            IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = theme.onBg)
            }
            Text("Ajustes", style = MaterialTheme.typography.headlineMedium, color = theme.onBg)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Library scanning section
            GlowCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.FolderOpen, contentDescription = null, tint = theme.primary)
                        Text("Biblioteca automática", style = MaterialTheme.typography.titleLarge, color = theme.onBg)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Detección automática", style = MaterialTheme.typography.bodyLarge, color = theme.onBg)
                            Text("Última búsqueda: ${formatDateTime(prefs.lastScanTime)}", style = MaterialTheme.typography.labelSmall, color = theme.onMuted)
                        }
                        Switch(
                            checked = prefs.autoScanEnabled,
                            onCheckedChange = onToggleAutoScan,
                            colors = SwitchDefaults.colors(checkedTrackColor = theme.primary)
                        )
                    }

                    Text("Zona de búsqueda", style = MaterialTheme.typography.labelLarge, color = theme.onMuted)
                    ScanScope.entries.forEach { scope ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (prefs.scanScope == scope) theme.primary.copy(alpha = 0.14f) else theme.bgPrimary.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, if (prefs.scanScope == scope) theme.primary else theme.borderColor.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth().clickable { onSelectScanScope(scope) }
                        ) {
                            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = prefs.scanScope == scope,
                                    onClick = { onSelectScanScope(scope) },
                                    colors = RadioButtonDefaults.colors(selectedColor = theme.primary)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(scope.label, style = MaterialTheme.typography.titleMedium, color = theme.onBg)
                                    Text(scope.description, style = MaterialTheme.typography.labelSmall, color = theme.onMuted)
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = onScanNow,
                            colors = ButtonDefaults.buttonColors(containerColor = theme.primary),
                            modifier = Modifier.weight(1f).testTag("settings_scan_now")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(6.dp))
                            Text("Buscar ahora", color = MaterialTheme.colorScheme.onPrimary)
                        }
                        if (hiddenCount > 0) {
                            OutlinedButton(
                                onClick = onRestoreHidden,
                                border = BorderStroke(1.dp, theme.secondary),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.RestoreFromTrash, contentDescription = null, tint = theme.secondary)
                                Spacer(Modifier.width(4.dp))
                                Text("Restaurar ($hiddenCount)", color = theme.secondary)
                            }
                        }
                    }
                }
            }

            // Appearance & quick modules
            GlowCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SettingsActionRow(Icons.Outlined.Palette, "Apariencia y temas", "${theme.displayName} (${theme.codeTag})", onOpenThemePicker)
                    SettingsActionRow(Icons.Rounded.Bedtime, "Temporizador para dormir", sleepOption.label, onOpenSleepTimer)
                    SettingsActionRow(Icons.Outlined.Equalizer, "Laboratorio de Audio", "Ecualizador, perfiles y normalización", onOpenLab)
                    SettingsActionRow(Icons.Outlined.AutoFixHigh, "Audio Restore", "Diagnóstico FFT y exportación WAV/M4A", onOpenRestore)
                }
            }

            // Privacy & version
            GlowCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Shield, contentDescription = null, tint = theme.primary)
                        Text("Privacidad y versión", style = MaterialTheme.typography.titleLarge, color = theme.onBg)
                    }
                    Text(
                        "Resonancia v1.0 · 100% local y sin Internet. Sin publicidad, sin cuentas de usuario, sin servidores externos. Tus archivos originales nunca se modifican.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = theme.onMuted
                    )
                }
            }

            // Error diagnostics log
            GlowCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.BugReport, contentDescription = null, tint = theme.secondary)
                            Text("Registro de errores (${errorLogs.size})", style = MaterialTheme.typography.titleMedium, color = theme.onBg)
                        }
                        if (errorLogs.isNotEmpty()) {
                            TextButton(onClick = onClearErrors) { Text("Limpiar", color = theme.primary) }
                        }
                    }
                    if (errorLogs.isEmpty()) {
                        Text("No se han registrado errores de reproducción.", style = MaterialTheme.typography.bodyMedium, color = theme.onMuted)
                    } else {
                        errorLogs.take(15).forEach { log ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = theme.bgPrimary.copy(alpha = 0.5f),
                                border = BorderStroke(1.dp, theme.borderColor.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("${log.trackTitle} · ${formatDateTime(log.timestamp)}", style = MaterialTheme.typography.labelLarge, color = theme.secondary)
                                    Text(log.message, style = MaterialTheme.typography.bodyMedium, color = theme.onMuted)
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
private fun SettingsActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val theme = LocalResonanciaTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(icon, contentDescription = null, tint = theme.primary)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = theme.onBg)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = theme.onMuted)
        }
    }
}
