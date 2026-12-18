package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.PlaylistRemove
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.PlaylistEntity
import com.example.data.SleepTimerOption
import com.example.data.TrackEntity
import com.example.ui.theme.LocalResonanciaTheme
import com.example.ui.theme.ResonanciaThemeId
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GlowCard(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.medium,
    borderColor: Color? = null,
    containerColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val theme = LocalResonanciaTheme.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.985f else 1f,
        animationSpec = spring(stiffness = 600f),
        label = "card_press"
    )
    Surface(
        modifier = modifier
            .scale(scale)
            .then(
                if (onClick != null) Modifier.clickable(interactionSource = interaction, indication = null, onClick = onClick)
                else Modifier
            ),
        shape = shape,
        color = containerColor ?: theme.surface,
        border = BorderStroke(1.dp, borderColor ?: theme.borderColor)
    ) {
        Column(content = content)
    }
}

@Composable
fun AlbumArtwork(
    coverPath: String?,
    contentDescription: String,
    size: Dp,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 10.dp
) {
    val theme = LocalResonanciaTheme.current
    val file = remember(coverPath) { coverPath?.let { File(it) }?.takeIf { it.exists() } }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.linearGradient(
                    listOf(theme.bgSecondary, theme.primary.copy(alpha = 0.25f))
                )
            )
            .border(1.dp, theme.borderColor.copy(alpha = 0.55f), RoundedCornerShape(cornerRadius)),
        contentAlignment = Alignment.Center
    ) {
        if (file != null) {
            AsyncImage(
                model = file,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.Album,
                contentDescription = contentDescription,
                tint = theme.primary.copy(alpha = 0.85f),
                modifier = Modifier.size(size * 0.5f)
            )
        }
    }
}

@Composable
fun PressablePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    val theme = LocalResonanciaTheme.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, spring(stiffness = 650f), label = "pill")

    Surface(
        modifier = modifier
            .scale(scale)
            .height(48.dp)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        shape = RoundedCornerShape(theme.cornerRadiusDp.dp),
        color = if (selected) theme.primary else theme.surface,
        border = BorderStroke(1.dp, if (selected) theme.primary else theme.borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = if (selected) MaterialTheme.colorScheme.onPrimary else theme.primary
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else theme.onBg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackContextMenuSheet(
    track: TrackEntity,
    isInsidePlaylist: Boolean,
    onDismiss: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueueEnd: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onRemoveFromPlaylist: () -> Unit,
    onEditMetadata: () -> Unit,
    onPickCustomCover: () -> Unit,
    onAnalyzeQuality: () -> Unit,
    onShare: () -> Unit,
    onMultiSelect: () -> Unit,
    onRemoveFromApp: () -> Unit
) {
    val theme = LocalResonanciaTheme.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = theme.bgSecondary,
        contentColor = theme.onBg
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
            ) {
                AlbumArtwork(track.displayCoverPath, track.title, 48.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(track.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(track.artist, style = MaterialTheme.typography.bodyMedium, color = theme.onMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            HorizontalDivider(color = theme.borderColor.copy(alpha = 0.4f))
            Spacer(Modifier.height(6.dp))
            ContextRow(Icons.Rounded.QueuePlayNext, "Reproducir a continuación") { onDismiss(); onPlayNext() }
            ContextRow(Icons.Outlined.QueueMusic, "Añadir al final de la cola") { onDismiss(); onAddToQueueEnd() }
            ContextRow(Icons.Outlined.PlaylistAdd, "Añadir a una lista") { onDismiss(); onAddToPlaylist() }
            if (isInsidePlaylist) {
                ContextRow(Icons.Outlined.PlaylistRemove, "Sacar de esta lista") { onDismiss(); onRemoveFromPlaylist() }
            }
            ContextRow(Icons.Outlined.Edit, "Editar nombre o artista") { onDismiss(); onEditMetadata() }
            ContextRow(Icons.Outlined.Image, "Elegir carátula personalizada") { onDismiss(); onPickCustomCover() }
            ContextRow(Icons.Outlined.GraphicEq, "Analizar calidad (Audio Restore)") { onDismiss(); onAnalyzeQuality() }
            ContextRow(Icons.Outlined.Share, "Compartir archivo") { onDismiss(); onShare() }
            ContextRow(Icons.Outlined.SelectAll, "Seleccionar varias") { onDismiss(); onMultiSelect() }
            ContextRow(Icons.Outlined.DeleteOutline, "Quitar de Resonancia", tint = MaterialTheme.colorScheme.error) {
                onDismiss(); onRemoveFromApp()
            }
        }
    }
}

@Composable
private fun ContextRow(
    icon: ImageVector,
    label: String,
    tint: Color? = null,
    onClick: () -> Unit
) {
    val theme = LocalResonanciaTheme.current
    val resolvedTint = tint ?: theme.onBg
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint ?: theme.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = resolvedTint)
    }
}

@Composable
fun MetadataEditDialog(
    track: TrackEntity,
    onDismiss: () -> Unit,
    onConfirm: (title: String, artist: String) -> Unit
) {
    var title by remember { mutableStateOf(track.title) }
    var artist by remember { mutableStateOf(track.artist) }
    val theme = LocalResonanciaTheme.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = theme.bgSecondary,
        titleContentColor = theme.onBg,
        textContentColor = theme.onBg,
        title = { Text("Editar información") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nombre de la canción") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_track_title")
                )
                OutlinedTextField(
                    value = artist,
                    onValueChange = { artist = it },
                    label = { Text("Artista") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_track_artist")
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(title, artist) }) { Text("Guardar", color = theme.primary) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = theme.onMuted) }
        }
    )
}

@Composable
fun PlaylistPickerDialog(
    playlists: List<PlaylistEntity>,
    onDismiss: () -> Unit,
    onPick: (PlaylistEntity) -> Unit,
    onCreateNew: (String) -> Unit
) {
    var newName by remember { mutableStateOf("") }
    val theme = LocalResonanciaTheme.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = theme.bgSecondary,
        title = { Text("Añadir a una lista", color = theme.onBg) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        placeholder = { Text("Nueva lista…") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        enabled = newName.isNotBlank(),
                        onClick = {
                            onCreateNew(newName)
                            newName = ""
                        }
                    ) { Text("Crear", color = theme.primary) }
                }
                if (playlists.isEmpty()) {
                    Text("No tienes listas aún. Crea una arriba.", color = theme.onMuted, style = MaterialTheme.typography.bodyMedium)
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth().height(180.dp)) {
                        items(playlists, key = { it.id }) { pl ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clickable { onPick(pl) }
                                    .padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = theme.primary)
                                Spacer(Modifier.width(10.dp))
                                Text(pl.name, color = theme.onBg, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar", color = theme.onMuted) }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepTimerSheet(
    activeOption: SleepTimerOption,
    remainingSec: Long,
    onDismiss: () -> Unit,
    onSelect: (SleepTimerOption) -> Unit
) {
    val theme = LocalResonanciaTheme.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = theme.bgSecondary,
        contentColor = theme.onBg
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = theme.primary)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("Temporizador para dormir", style = MaterialTheme.typography.titleLarge)
                    if (activeOption != SleepTimerOption.OFF && remainingSec > 0) {
                        Text(
                            "Restante: ${formatDuration(remainingSec * 1000L)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = theme.primary
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            SleepTimerOption.entries.forEach { option ->
                val selected = option == activeOption
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) theme.primary.copy(alpha = 0.16f) else Color.Transparent)
                        .clickable { onSelect(option); onDismiss() }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        option.label,
                        color = if (selected) theme.primary else theme.onBg,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                    )
                    if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = theme.primary)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemePickerSheet(
    currentTheme: ResonanciaThemeId,
    onDismiss: () -> Unit,
    onSelect: (ResonanciaThemeId) -> Unit
) {
    val theme = LocalResonanciaTheme.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = theme.bgSecondary,
        contentColor = theme.onBg
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 12.dp)) {
                Icon(Icons.Rounded.Palette, contentDescription = null, tint = theme.primary)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("Temas visuales", style = MaterialTheme.typography.titleLarge)
                    Text("9 identidades animadas que también actualizan el widget.", style = MaterialTheme.typography.bodyMedium, color = theme.onMuted)
                }
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ResonanciaThemeId.entries, key = { it.name }) { item ->
                    val active = item == currentTheme
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(item); onDismiss() },
                        shape = RoundedCornerShape(12.dp),
                        color = item.bgSecondary,
                        border = BorderStroke(if (active) 2.dp else 1.dp, if (active) item.primary else item.borderColor)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(item.primary, item.secondary)))
                                    .border(2.dp, item.bgPrimary, CircleShape)
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.displayName, style = MaterialTheme.typography.titleMedium, color = item.onBg)
                                Text(item.subtitle, style = MaterialTheme.typography.bodyMedium, color = item.onMuted)
                            }
                            Text(item.codeTag, style = MaterialTheme.typography.labelSmall, color = item.primary)
                            if (active) {
                                Spacer(Modifier.width(8.dp))
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = item.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

fun formatDuration(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L)) / 1000L
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "—"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) "%.1f MB".format(mb) else "${bytes / 1024L} KB"
}

fun formatDateTime(timestamp: Long): String {
    if (timestamp <= 0L) return "Nunca"
    val fmt = SimpleDateFormat("dd MMM · HH:mm", Locale.getDefault())
    return fmt.format(Date(timestamp))
}
