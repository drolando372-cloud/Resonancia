package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.PlaylistRemove
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.PlaylistEntity
import com.example.data.SortOrder
import com.example.data.TrackEntity
import com.example.ui.LibraryFilter
import com.example.ui.components.AlbumArtwork
import com.example.ui.components.GlowCard
import com.example.ui.components.PressablePill
import com.example.ui.components.formatDateTime
import com.example.ui.components.formatDuration
import com.example.ui.theme.LocalResonanciaTheme

@Composable
fun LibraryScreen(
    tracks: List<TrackEntity>,
    totalLibraryCount: Int,
    playlists: List<PlaylistEntity>,
    currentTrack: TrackEntity?,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    searchQuery: String,
    sortOrder: SortOrder,
    activeFilter: LibraryFilter,
    isScanning: Boolean,
    lastScanTime: Long,
    multiSelectActive: Boolean,
    selectedIds: Set<Long>,
    onSearchChange: (String) -> Unit,
    onSortChange: (SortOrder) -> Unit,
    onFilterChange: (LibraryFilter) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (PlaylistEntity) -> Unit,
    onScanClick: () -> Unit,
    onImportClick: () -> Unit,
    onShuffleAll: () -> Unit,
    onOpenThemePicker: () -> Unit,
    onOpenLab: () -> Unit,
    onOpenRestore: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPlayer: () -> Unit,
    onPlayTrack: (TrackEntity) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onOpenTrackMenu: (TrackEntity) -> Unit,
    onToggleSelection: (Long) -> Unit,
    onSelectAllVisible: () -> Unit,
    onClearSelection: () -> Unit,
    onMultiAddToPlaylist: () -> Unit,
    onMultiRemoveFromPlaylist: () -> Unit,
    onMultiRemoveFromApp: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit
) {
    val theme = LocalResonanciaTheme.current
    var showSortMenu by remember { mutableStateOf(false) }
    var showNewPlaylistDialog by remember { mutableStateOf(false) }
    var playlistToDelete by remember { mutableStateOf<PlaylistEntity?>(null) }

    val totalDurationMs = remember(tracks) { tracks.sumOf { it.durationMs } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top branded header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(theme.primary.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = theme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = "RESONANCIA",
                            style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 1.6.sp),
                            color = theme.onBg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${theme.displayName}  ·  ${theme.codeTag}",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.primary,
                        modifier = Modifier.padding(start = 38.dp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenThemePicker,
                        modifier = Modifier.testTag("btn_open_themes")
                    ) {
                        Icon(Icons.Rounded.Palette, contentDescription = "Cambiar tema", tint = theme.primary)
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("btn_open_settings")
                    ) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Ajustes", tint = theme.onBg)
                    }
                }
            }

            // Multi-select action bar
            AnimatedVisibility(visible = multiSelectActive, enter = fadeIn(), exit = fadeOut()) {
                Surface(
                    color = theme.surfaceElevated,
                    border = BorderStroke(1.dp, theme.primary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onClearSelection) {
                            Icon(Icons.Outlined.Close, contentDescription = "Cancelar selección", tint = theme.onBg)
                        }
                        Text(
                            "${selectedIds.size} selec.",
                            style = MaterialTheme.typography.labelLarge,
                            color = theme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onSelectAllVisible) {
                            Icon(Icons.Outlined.SelectAll, contentDescription = "Seleccionar todas", tint = theme.onBg)
                        }
                        IconButton(onClick = onMultiAddToPlaylist, enabled = selectedIds.isNotEmpty()) {
                            Icon(Icons.Outlined.PlaylistAdd, contentDescription = "Añadir a lista", tint = theme.primary)
                        }
                        if (activeFilter is LibraryFilter.Playlist) {
                            IconButton(onClick = onMultiRemoveFromPlaylist, enabled = selectedIds.isNotEmpty()) {
                                Icon(Icons.Outlined.PlaylistRemove, contentDescription = "Sacar de lista", tint = theme.secondary)
                            }
                        }
                        IconButton(onClick = onMultiRemoveFromApp, enabled = selectedIds.isNotEmpty()) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Quitar de Resonancia", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Buscar canción o artista…", color = theme.onMuted) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = theme.primary) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.cd_clear_search), tint = theme.onMuted)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(theme.cornerRadiusDp.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = theme.primary,
                    unfocusedBorderColor = theme.borderColor,
                    focusedContainerColor = theme.surface,
                    unfocusedContainerColor = theme.surface,
                    focusedTextColor = theme.onBg,
                    unfocusedTextColor = theme.onBg
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("search_input")
            )

            // Module shortcuts strip (Lab, Audio Restore, Import, Scan)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PressablePill("Aleatoria", false, onShuffleAll, Modifier.testTag("btn_shuffle_all"), Icons.Rounded.Shuffle)
                PressablePill("Importar", false, onImportClick, Modifier.testTag("btn_import_audio"), Icons.Outlined.UploadFile)
                PressablePill(
                    if (isScanning) "Buscando…" else "Escanear",
                    isScanning,
                    onScanClick,
                    Modifier.testTag("btn_scan_audio"),
                    Icons.Outlined.Refresh
                )
                PressablePill("Laboratorio", false, onOpenLab, Modifier.testTag("btn_open_lab"), Icons.Outlined.Equalizer)
                PressablePill("Audio Restore", false, onOpenRestore, Modifier.testTag("btn_open_restore"), Icons.Outlined.AutoFixHigh)
            }

            // Library filter pills (Todas, Favoritas, custom playlists, +Nueva)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PressablePill(
                    label = "Todas",
                    selected = activeFilter is LibraryFilter.All,
                    onClick = { onFilterChange(LibraryFilter.All) }
                )
                PressablePill(
                    label = "Favoritas",
                    selected = activeFilter is LibraryFilter.Favorites,
                    onClick = { onFilterChange(LibraryFilter.Favorites) },
                    icon = Icons.Rounded.Favorite
                )
                playlists.forEach { pl ->
                    val isSelected = activeFilter is LibraryFilter.Playlist && activeFilter.id == pl.id
                    PressablePill(
                        label = pl.name,
                        selected = isSelected,
                        onClick = { onFilterChange(LibraryFilter.Playlist(pl.id, pl.name)) },
                        icon = Icons.Rounded.QueueMusic
                    )
                }
                PressablePill(
                    label = "+ Lista",
                    selected = false,
                    onClick = { showNewPlaylistDialog = true },
                    modifier = Modifier.testTag("btn_new_playlist")
                )
            }

            // Count, total duration, last scan & sort selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${tracks.size} canciones · ${formatDuration(totalDurationMs)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = theme.onBg
                    )
                    Text(
                        text = "Último escaneo: ${formatDateTime(lastScanTime)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.onMuted
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (activeFilter is LibraryFilter.Playlist) {
                        val activePl = playlists.find { it.id == activeFilter.id }
                        if (activePl != null) {
                            IconButton(onClick = { playlistToDelete = activePl }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Eliminar lista", tint = theme.onMuted)
                            }
                        }
                    }
                    Box {
                        TextButton(
                            onClick = { showSortMenu = true },
                            modifier = Modifier.testTag("btn_sort_menu")
                        ) {
                            Icon(Icons.Rounded.Sort, contentDescription = null, tint = theme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(sortOrder.label, style = MaterialTheme.typography.labelLarge, color = theme.primary)
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false },
                            containerColor = theme.bgSecondary
                        ) {
                            SortOrder.entries.forEach { order ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            order.label,
                                            color = if (order == sortOrder) theme.primary else theme.onBg,
                                            fontWeight = if (order == sortOrder) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        onSortChange(order)
                                        showSortMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Track list or empty state
            if (isScanning && totalLibraryCount == 0) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(color = theme.primary)
                        Text("Analizando almacenamiento local…", style = MaterialTheme.typography.bodyLarge, color = theme.onBg)
                    }
                }
            } else if (tracks.isEmpty()) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    GlowCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                Icons.Outlined.LibraryMusic,
                                contentDescription = null,
                                tint = theme.primary,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = if (totalLibraryCount == 0) "Tu biblioteca está vacía"
                                else "Sin coincidencias",
                                style = MaterialTheme.typography.titleLarge,
                                color = theme.onBg
                            )
                            Text(
                                text = if (totalLibraryCount == 0)
                                    "Escanea tu dispositivo o importa archivos de audio locales. Resonancia funciona 100% sin Internet y nunca sube tus canciones."
                                else
                                    "Prueba otra búsqueda o cambia el filtro activo.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = theme.onMuted
                            )
                            if (totalLibraryCount == 0) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = onScanClick,
                                        colors = ButtonDefaults.buttonColors(containerColor = theme.primary),
                                        modifier = Modifier.testTag("empty_scan_button")
                                    ) {
                                        Text("Escanear", color = MaterialTheme.colorScheme.onPrimary)
                                    }
                                    OutlinedButton(
                                        onClick = onImportClick,
                                        border = BorderStroke(1.dp, theme.primary),
                                        modifier = Modifier.testTag("empty_import_button")
                                    ) {
                                        Text("Importar", color = theme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = if (currentTrack != null) 12.dp else 28.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(tracks, key = { it.id }) { track ->
                        val isCurrent = currentTrack?.id == track.id
                        val isSelected = track.id in selectedIds
                        TrackRowCard(
                            track = track,
                            isCurrent = isCurrent,
                            isPlaying = isCurrent && isPlaying,
                            multiSelectActive = multiSelectActive,
                            isSelected = isSelected,
                            onClick = {
                                if (multiSelectActive) onToggleSelection(track.id)
                                else onPlayTrack(track)
                            },
                            onToggleFavorite = { onToggleFavorite(track) },
                            onMoreClick = { onOpenTrackMenu(track) }
                        )
                    }
                }
            }

            // Mini player bar anchored safely above system nav bar
            if (currentTrack != null) {
                MiniPlayerBar(
                    track = currentTrack,
                    isPlaying = isPlaying,
                    positionMs = positionMs,
                    durationMs = durationMs.takeIf { it > 0 } ?: currentTrack.durationMs,
                    onClick = onOpenPlayer,
                    onPrevious = onPrevious,
                    onTogglePlay = onTogglePlayPause,
                    onNext = onNext,
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            } else {
                Spacer(Modifier.windowInsetsPadding(WindowInsets.navigationBars))
            }
        }
    }

    if (showNewPlaylistDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewPlaylistDialog = false },
            containerColor = theme.bgSecondary,
            title = { Text("Nueva lista", color = theme.onBg) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre de la lista") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        onCreatePlaylist(name)
                        showNewPlaylistDialog = false
                    }
                ) { Text("Crear", color = theme.primary) }
            },
            dismissButton = {
                TextButton(onClick = { showNewPlaylistDialog = false }) { Text("Cancelar", color = theme.onMuted) }
            }
        )
    }

    playlistToDelete?.let { pl ->
        AlertDialog(
            onDismissRequest = { playlistToDelete = null },
            containerColor = theme.bgSecondary,
            title = { Text("Eliminar lista", color = theme.onBg) },
            text = {
                Text(
                    "Se eliminará la lista «${pl.name}». Tus archivos de audio no se borrarán.",
                    color = theme.onMuted
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeletePlaylist(pl)
                    playlistToDelete = null
                }) { Text("Eliminar", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { playlistToDelete = null }) { Text("Cancelar", color = theme.onMuted) }
            }
        )
    }
}

@Composable
private fun TrackRowCard(
    track: TrackEntity,
    isCurrent: Boolean,
    isPlaying: Boolean,
    multiSelectActive: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMoreClick: () -> Unit
) {
    val theme = LocalResonanciaTheme.current
    GlowCard(
        borderColor = when {
            isSelected -> theme.primary
            isCurrent -> theme.primary
            else -> theme.borderColor.copy(alpha = 0.55f)
        },
        containerColor = if (isCurrent) theme.surfaceElevated else theme.surface,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().testTag("track_card_${track.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (multiSelectActive) {
                Icon(
                    imageVector = if (isSelected) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                    contentDescription = null,
                    tint = if (isSelected) theme.primary else theme.onMuted,
                    modifier = Modifier.padding(end = 8.dp).size(24.dp)
                )
            }
            AlbumArtwork(
                coverPath = track.displayCoverPath,
                contentDescription = track.title,
                size = 48.dp,
                cornerRadius = 8.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isCurrent) theme.primary else theme.onBg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = theme.onMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text(
                        text = "· ${formatDuration(track.durationMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.onMuted
                    )
                    if (isPlaying) {
                        Icon(
                            Icons.Rounded.GraphicEq,
                            contentDescription = "Reproduciendo",
                            tint = theme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (track.isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = stringResource(R.string.cd_favorite),
                    tint = if (track.isFavorite) theme.primary else theme.onMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = onMoreClick) {
                Icon(
                    imageVector = Icons.Outlined.MoreVert,
                    contentDescription = stringResource(R.string.cd_more_options),
                    tint = theme.onMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun MiniPlayerBar(
    track: TrackEntity,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    onClick: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalResonanciaTheme.current
    val progress = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("mini_player"),
        shape = RoundedCornerShape(theme.cornerRadiusDp.dp + 4.dp),
        color = theme.surfaceElevated,
        border = BorderStroke(1.2.dp, theme.primary.copy(alpha = 0.75f))
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AlbumArtwork(
                    coverPath = track.displayCoverPath,
                    contentDescription = track.title,
                    size = 44.dp,
                    cornerRadius = 8.dp
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        track.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = theme.onBg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        track.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = theme.onMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onPrevious, modifier = Modifier.testTag("mini_prev")) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = stringResource(R.string.cd_previous), tint = theme.onBg)
                }
                IconButton(onClick = onTogglePlay, modifier = Modifier.testTag("mini_play_pause")) {
                    Icon(
                        if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) stringResource(R.string.cd_pause) else stringResource(R.string.cd_play),
                        tint = theme.primary,
                        modifier = Modifier.size(30.dp)
                    )
                }
                IconButton(onClick = onNext, modifier = Modifier.testTag("mini_next")) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = stringResource(R.string.cd_next), tint = theme.onBg)
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                color = theme.primary,
                trackColor = theme.borderColor.copy(alpha = 0.25f),
                modifier = Modifier.fillMaxWidth().height(3.dp)
            )
        }
    }
}
