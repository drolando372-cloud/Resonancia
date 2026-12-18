package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.TrackEntity
import com.example.ui.AppDestination
import com.example.ui.LibraryFilter
import com.example.ui.ResonanciaViewModel
import com.example.ui.components.MetadataEditDialog
import com.example.ui.components.PlaylistPickerDialog
import com.example.ui.components.SleepTimerSheet
import com.example.ui.components.ThemePickerSheet
import com.example.ui.components.TrackContextMenuSheet
import com.example.ui.screens.AudioLabScreen
import com.example.ui.screens.AudioRestoreScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.ResonanciaTheme
import com.example.ui.theme.ThemeAnimatedBackground

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ResonanciaRootApp(
                onSystemBarThemeChange = { isLight ->
                    val style = if (isLight) {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    }
                    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                }
            )
        }
    }
}

@Composable
private fun ResonanciaRootApp(
    onSystemBarThemeChange: (Boolean) -> Unit,
    vm: ResonanciaViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val filteredTracks by vm.filteredTracks.collectAsStateWithLifecycle()
    val allTracks by vm.allTracks.collectAsStateWithLifecycle()
    val hiddenTracks by vm.hiddenTracks.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val eqProfiles by vm.eqProfiles.collectAsStateWithLifecycle()
    val normalizations by vm.normalizations.collectAsStateWithLifecycle()
    val errorLogs by vm.errorLogs.collectAsStateWithLifecycle()

    val currentTrack by vm.currentTrack.collectAsStateWithLifecycle()
    val isPlaying by vm.isPlaying.collectAsStateWithLifecycle()
    val positionMs by vm.positionMs.collectAsStateWithLifecycle()
    val durationMs by vm.durationMs.collectAsStateWithLifecycle()
    val sleepOption by vm.sleepOption.collectAsStateWithLifecycle()
    val sleepRemainingSec by vm.sleepRemainingSec.collectAsStateWithLifecycle()

    val destination by vm.destination.collectAsStateWithLifecycle()
    val playerTab by vm.playerTab.collectAsStateWithLifecycle()
    val searchQuery by vm.searchQuery.collectAsStateWithLifecycle()
    val sortOrder by vm.sortOrder.collectAsStateWithLifecycle()
    val activeFilter by vm.activeFilter.collectAsStateWithLifecycle()
    val isScanning by vm.isScanning.collectAsStateWithLifecycle()
    val multiSelectActive by vm.multiSelectActive.collectAsStateWithLifecycle()
    val selectedIds by vm.selectedTrackIds.collectAsStateWithLifecycle()

    val eqState by vm.eqState.collectAsStateWithLifecycle()
    val perSongEqEnabled by vm.perSongEqEnabled.collectAsStateWithLifecycle()
    val visualizer by vm.visualizerState.collectAsStateWithLifecycle()
    val techInfo by vm.techInfo.collectAsStateWithLifecycle()
    val isAnalyzingNorm by vm.isAnalyzingNorm.collectAsStateWithLifecycle()
    val restoreState by vm.restoreState.collectAsStateWithLifecycle()
    val rawLyrics by vm.currentLyricsRaw.collectAsStateWithLifecycle()
    val lyricLines by vm.currentLyricLines.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    var showThemeSheet by remember { mutableStateOf(false) }
    var showSleepSheet by remember { mutableStateOf(false) }
    var menuTrack by remember { mutableStateOf<TrackEntity?>(null) }
    var editMetaTrack by remember { mutableStateOf<TrackEntity?>(null) }
    var coverTargetTrackId by remember { mutableStateOf<Long?>(null) }
    var playlistPickerTrackIds by remember { mutableStateOf<List<Long>?>(null) }

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val audioPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result[audioPermission] == true) {
            vm.scanLibrary(manual = true)
        }
    }

    val recordPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        vm.updateVisualizerPermission(granted)
    }

    val importAudioLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) vm.importAudioFiles(uris)
    }

    val pickCoverLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val tid = coverTargetTrackId
        if (uri != null && tid != null) {
            vm.importCustomCover(tid, uri)
        }
        coverTargetTrackId = null
    }

    val importLrcLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.importLrcFile(uri)
    }

    fun requestScanWithPermission() {
        val hasAudio = ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        if (hasAudio) {
            vm.scanLibrary(manual = true)
        } else {
            val perms = buildList {
                add(audioPermission)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }.toTypedArray()
            audioPermLauncher.launch(perms)
        }
    }

    fun requestVisualizerPermission() {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            vm.updateVisualizerPermission(true)
        } else {
            recordPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Sync system bar icon contrast whenever theme changes
    SideEffect {
        onSystemBarThemeChange(prefs.themeId.isLight)
    }

    // Toast/Snackbar messages
    LaunchedEffect(Unit) {
        vm.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Notification bar will automatically show playback controls once granted */ }

    // Check visualizer & notification permissions + run auto-scan once if audio granted
    LaunchedEffect(Unit) {
        val hasRecord = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        vm.updateVisualizerPermission(hasRecord)
        val hasAudio = ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        if (hasAudio && prefs.autoScanEnabled) {
            vm.scanLibrary(manual = false)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasNotif = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (!hasNotif) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // Tie Visualizer capture strictly to visible lifecycle
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> vm.pauseVisualizer()
                Lifecycle.Event.ON_RESUME -> vm.resumeVisualizerIfNeeded()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            vm.pauseVisualizer()
        }
    }

    val currentNorm = currentTrack?.let { tr -> normalizations.find { it.trackId == tr.id } }

    ResonanciaTheme(themeId = prefs.themeId) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { _ ->
            Box(modifier = Modifier.fillMaxSize()) {
                // Live animated theme background across the entire app
                ThemeAnimatedBackground(
                    themeId = prefs.themeId,
                    audioEnergy = visualizer.rms,
                    isPlaying = isPlaying,
                    spectrumBands = visualizer.bands
                )

                AnimatedContent(
                    targetState = destination,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                    label = "screen_nav"
                ) { dest ->
                    when (dest) {
                        AppDestination.LIBRARY -> LibraryScreen(
                            tracks = filteredTracks,
                            totalLibraryCount = allTracks.size,
                            playlists = playlists,
                            currentTrack = currentTrack,
                            isPlaying = isPlaying,
                            positionMs = positionMs,
                            durationMs = durationMs,
                            searchQuery = searchQuery,
                            sortOrder = sortOrder,
                            activeFilter = activeFilter,
                            isScanning = isScanning,
                            lastScanTime = prefs.lastScanTime,
                            multiSelectActive = multiSelectActive,
                            selectedIds = selectedIds,
                            onSearchChange = vm::setSearchQuery,
                            onSortChange = vm::setSortOrder,
                            onFilterChange = vm::setFilter,
                            onCreatePlaylist = vm::createPlaylist,
                            onDeletePlaylist = vm::deletePlaylist,
                            onScanClick = { requestScanWithPermission() },
                            onImportClick = { importAudioLauncher.launch(arrayOf("audio/*")) },
                            onShuffleAll = vm::shufflePlayAll,
                            onOpenThemePicker = { showThemeSheet = true },
                            onOpenLab = { vm.navigateTo(AppDestination.LAB) },
                            onOpenRestore = { vm.navigateTo(AppDestination.RESTORE) },
                            onOpenSettings = { vm.navigateTo(AppDestination.SETTINGS) },
                            onOpenPlayer = { vm.navigateTo(AppDestination.PLAYER) },
                            onPlayTrack = { tr -> vm.playTrackFromLibrary(tr, openPlayer = false) },
                            onToggleFavorite = vm::toggleFavorite,
                            onOpenTrackMenu = { menuTrack = it },
                            onToggleSelection = vm::toggleTrackSelection,
                            onSelectAllVisible = vm::selectAllVisible,
                            onClearSelection = vm::clearSelection,
                            onMultiAddToPlaylist = {
                                if (selectedIds.isNotEmpty()) playlistPickerTrackIds = selectedIds.toList()
                            },
                            onMultiRemoveFromPlaylist = {
                                val pl = activeFilter as? LibraryFilter.Playlist
                                if (pl != null && selectedIds.isNotEmpty()) {
                                    vm.removeTracksFromPlaylist(pl.id, selectedIds.toList())
                                    vm.clearSelection()
                                }
                            },
                            onMultiRemoveFromApp = {
                                if (selectedIds.isNotEmpty()) vm.removeTracksFromApp(selectedIds.toList())
                            },
                            onTogglePlayPause = vm::togglePlayPause,
                            onPrevious = vm::playPrevious,
                            onNext = { vm.playNext(manual = true) }
                        )

                        AppDestination.PLAYER -> PlayerScreen(
                            track = currentTrack,
                            isPlaying = isPlaying,
                            positionMs = positionMs,
                            durationMs = durationMs,
                            shuffleEnabled = prefs.shuffleEnabled,
                            repeatAllEnabled = prefs.repeatAllEnabled,
                            sleepOption = sleepOption,
                            sleepRemainingSec = sleepRemainingSec,
                            activeTab = playerTab,
                            visualizer = visualizer,
                            lyricLines = lyricLines,
                            rawLyrics = rawLyrics,
                            eqState = eqState,
                            customProfiles = eqProfiles,
                            perSongEqEnabled = perSongEqEnabled,
                            normalizationEnabled = prefs.normalizationEnabled,
                            currentNormalization = currentNorm,
                            isAnalyzingNorm = isAnalyzingNorm,
                            techInfo = techInfo,
                            onBack = { vm.navigateTo(AppDestination.LIBRARY) },
                            onSelectTab = vm::setPlayerTab,
                            onTogglePlayPause = vm::togglePlayPause,
                            onPrevious = vm::playPrevious,
                            onNext = { vm.playNext(manual = true) },
                            onSeek = vm::seekTo,
                            onToggleShuffle = vm::toggleShuffle,
                            onToggleRepeat = vm::toggleRepeatAll,
                            onToggleFavorite = { currentTrack?.let(vm::toggleFavorite) },
                            onOpenSleepTimer = { showSleepSheet = true },
                            onOpenTrackMenu = { currentTrack?.let { menuTrack = it } },
                            onRequestVisualizerPermission = { requestVisualizerPermission() },
                            onSaveLyrics = vm::saveLyrics,
                            onImportLrc = { importLrcLauncher.launch(arrayOf("text/*", "application/octet-stream")) },
                            onToggleEq = vm::setEqEnabled,
                            onBandChange = vm::setEqBandLevel,
                            onBassBoostChange = vm::setBassBoost,
                            onApplyPreset = vm::applyEqPreset,
                            onApplyProfile = vm::applyCustomEqProfile,
                            onSaveProfile = vm::saveCustomEqProfile,
                            onDeleteProfile = vm::deleteCustomEqProfile,
                            onTogglePerSongEq = vm::togglePerSongEq,
                            onToggleNormalization = vm::toggleNormalization,
                            onAnalyzeNormalization = vm::analyzeCurrentTrackNormalization
                        )

                        AppDestination.LAB -> AudioLabScreen(
                            eqState = eqState,
                            customProfiles = eqProfiles,
                            perSongEqEnabled = perSongEqEnabled,
                            hasActiveTrack = currentTrack != null,
                            activeTrackTitle = currentTrack?.title,
                            normalizationEnabled = prefs.normalizationEnabled,
                            currentNormalization = currentNorm,
                            isAnalyzingNorm = isAnalyzingNorm,
                            techInfo = techInfo,
                            onBack = { vm.navigateTo(AppDestination.LIBRARY) },
                            onToggleEq = vm::setEqEnabled,
                            onBandChange = vm::setEqBandLevel,
                            onBassBoostChange = vm::setBassBoost,
                            onApplyPreset = vm::applyEqPreset,
                            onApplyProfile = vm::applyCustomEqProfile,
                            onSaveProfile = vm::saveCustomEqProfile,
                            onDeleteProfile = vm::deleteCustomEqProfile,
                            onTogglePerSongEq = vm::togglePerSongEq,
                            onToggleNormalization = vm::toggleNormalization,
                            onAnalyzeNormalization = vm::analyzeCurrentTrackNormalization
                        )

                        AppDestination.RESTORE -> AudioRestoreScreen(
                            tracks = allTracks,
                            state = restoreState,
                            onBack = { vm.navigateTo(AppDestination.LIBRARY) },
                            onSelectTrack = vm::selectRestoreTrack,
                            onUpdateParams = vm::updateRestoreParams,
                            onStartExport = vm::startRestoreExport,
                            onCancelExport = vm::cancelRestoreExport
                        )

                        AppDestination.SETTINGS -> SettingsScreen(
                            prefs = prefs,
                            hiddenCount = hiddenTracks.size,
                            sleepOption = sleepOption,
                            errorLogs = errorLogs,
                            onBack = { vm.navigateTo(AppDestination.LIBRARY) },
                            onToggleAutoScan = vm::setAutoScan,
                            onSelectScanScope = vm::setScanScope,
                            onScanNow = { requestScanWithPermission() },
                            onRestoreHidden = vm::restoreHiddenTracks,
                            onOpenThemePicker = { showThemeSheet = true },
                            onOpenSleepTimer = { showSleepSheet = true },
                            onOpenLab = { vm.navigateTo(AppDestination.LAB) },
                            onOpenRestore = { vm.navigateTo(AppDestination.RESTORE) },
                            onClearErrors = vm::clearErrorLogs
                        )
                    }
                }
            }
        }

        // Bottom sheets & dialogs
        if (showThemeSheet) {
            ThemePickerSheet(
                currentTheme = prefs.themeId,
                onDismiss = { showThemeSheet = false },
                onSelect = vm::setTheme
            )
        }

        if (showSleepSheet) {
            SleepTimerSheet(
                activeOption = sleepOption,
                remainingSec = sleepRemainingSec,
                onDismiss = { showSleepSheet = false },
                onSelect = vm::setSleepTimer
            )
        }

        menuTrack?.let { tr ->
            val insidePl = activeFilter is LibraryFilter.Playlist
            TrackContextMenuSheet(
                track = tr,
                isInsidePlaylist = insidePl,
                onDismiss = { menuTrack = null },
                onPlayNext = { vm.playNextInQueue(tr) },
                onAddToQueueEnd = { vm.addToEndOfQueue(tr) },
                onAddToPlaylist = { playlistPickerTrackIds = listOf(tr.id) },
                onRemoveFromPlaylist = {
                    val pl = activeFilter as? LibraryFilter.Playlist
                    if (pl != null) vm.removeTracksFromPlaylist(pl.id, listOf(tr.id))
                },
                onEditMetadata = { editMetaTrack = tr },
                onPickCustomCover = {
                    coverTargetTrackId = tr.id
                    pickCoverLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onAnalyzeQuality = {
                    vm.selectRestoreTrack(tr.id)
                    vm.navigateTo(AppDestination.RESTORE)
                },
                onShare = {
                    runCatching {
                        context.startActivity(Intent.createChooser(vm.buildShareIntent(tr), "Compartir audio"))
                    }
                },
                onMultiSelect = { vm.startMultiSelect(tr.id) },
                onRemoveFromApp = { vm.removeTracksFromApp(listOf(tr.id)) }
            )
        }

        editMetaTrack?.let { tr ->
            MetadataEditDialog(
                track = tr,
                onDismiss = { editMetaTrack = null },
                onConfirm = { title, artist ->
                    vm.editTrackMetadata(tr.id, title, artist)
                    editMetaTrack = null
                }
            )
        }

        playlistPickerTrackIds?.let { ids ->
            PlaylistPickerDialog(
                playlists = playlists,
                onDismiss = { playlistPickerTrackIds = null },
                onPick = { pl ->
                    vm.addTracksToPlaylist(pl.id, ids)
                    playlistPickerTrackIds = null
                    vm.clearSelection()
                },
                onCreateNew = { vm.createPlaylist(it) }
            )
        }
    }
}
