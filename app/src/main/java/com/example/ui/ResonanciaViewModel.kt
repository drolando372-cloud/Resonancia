package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ResonanciaApp
import com.example.audio.AudioDiagnosticReport
import com.example.audio.AudioRestoreEngine
import com.example.audio.EqPreset
import com.example.audio.EqPresets
import com.example.audio.EqualizerEngine
import com.example.audio.EqualizerState
import com.example.audio.LyricLine
import com.example.audio.LyricsParser
import com.example.audio.MediaScanner
import com.example.audio.RestoreExportResult
import com.example.audio.RestoreParameters
import com.example.audio.TechnicalAudioInfo
import com.example.audio.VisualizerEngine
import com.example.audio.VisualizerSnapshot
import com.example.audio.VolumeNormalizer
import com.example.data.AppPreferences
import com.example.data.EqProfileEntity
import com.example.data.ErrorLogEntity
import com.example.data.NormalizationEntity
import com.example.data.PlaylistEntity
import com.example.data.PlaylistTrackCrossRef
import com.example.data.ScanScope
import com.example.data.SleepTimerOption
import com.example.data.SongEqEntity
import com.example.data.SortOrder
import com.example.data.TrackEntity
import com.example.playback.PlaybackBridge
import com.example.playback.PlaybackService
import com.example.ui.theme.ResonanciaThemeId
import com.example.widget.ResonanciaWidgetProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.pow

enum class AppDestination {
    LIBRARY,
    PLAYER,
    LAB,
    RESTORE,
    SETTINGS
}

enum class PlayerTab(val label: String) {
    DISC("Disco"),
    LYRICS("Letra"),
    LAB("Lab")
}

sealed class LibraryFilter {
    data object All : LibraryFilter()
    data object Favorites : LibraryFilter()
    data class Playlist(val id: Long, val name: String) : LibraryFilter()
}

data class RestoreUiState(
    val selectedTrackId: Long? = null,
    val isDiagnosing: Boolean = false,
    val report: AudioDiagnosticReport? = null,
    val params: RestoreParameters = RestoreParameters(),
    val isExporting: Boolean = false,
    val exportProgress: Float = 0f,
    val exportStatus: String = "",
    val lastResult: RestoreExportResult? = null,
    val errorMessage: String? = null
)

class ResonanciaViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as ResonanciaApp
    private val repository = app.repository
    private val settingsStore = app.settingsStore
    private val scanner = MediaScanner(application, repository)
    val equalizerEngine = EqualizerEngine()
    val visualizerEngine = VisualizerEngine()

    private val _prefs = MutableStateFlow(AppPreferences())
    val prefs: StateFlow<AppPreferences> = _prefs.asStateFlow()

    val allTracks: StateFlow<List<TrackEntity>> = repository.visibleTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val hiddenTracks: StateFlow<List<TrackEntity>> = repository.hiddenTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val playlists: StateFlow<List<PlaylistEntity>> = repository.playlists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val playlistRefs: StateFlow<List<PlaylistTrackCrossRef>> = repository.playlistRefs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val eqProfiles: StateFlow<List<EqProfileEntity>> = repository.eqProfiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val songEqs: StateFlow<List<SongEqEntity>> = repository.songEqs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val normalizations: StateFlow<List<NormalizationEntity>> = repository.normalizations
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val errorLogs: StateFlow<List<ErrorLogEntity>> = repository.errorLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val eqState: StateFlow<EqualizerState> = equalizerEngine.state
    val visualizerState: StateFlow<VisualizerSnapshot> = visualizerEngine.snapshot

    val isPlaying: StateFlow<Boolean> = PlaybackBridge.isPlaying
    val currentTrack: StateFlow<TrackEntity?> = PlaybackBridge.currentTrack
    val positionMs: StateFlow<Long> = PlaybackBridge.positionMs
    val durationMs: StateFlow<Long> = PlaybackBridge.durationMs
    val sleepOption: StateFlow<SleepTimerOption> = PlaybackBridge.sleepOption
    val sleepRemainingSec: StateFlow<Long> = PlaybackBridge.sleepRemainingSec

    // Navigation & UI state
    private val _destination = MutableStateFlow(AppDestination.LIBRARY)
    val destination: StateFlow<AppDestination> = _destination.asStateFlow()

    private val _playerTab = MutableStateFlow(PlayerTab.DISC)
    val playerTab: StateFlow<PlayerTab> = _playerTab.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _sortOrder = MutableStateFlow(SortOrder.NAME)
    val sortOrder: StateFlow<SortOrder> = _sortOrder.asStateFlow()

    private val _activeFilter = MutableStateFlow<LibraryFilter>(LibraryFilter.All)
    val activeFilter: StateFlow<LibraryFilter> = _activeFilter.asStateFlow()

    private val _multiSelectActive = MutableStateFlow(false)
    val multiSelectActive: StateFlow<Boolean> = _multiSelectActive.asStateFlow()

    private val _selectedTrackIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedTrackIds: StateFlow<Set<Long>> = _selectedTrackIds.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _queueIds = MutableStateFlow<List<Long>>(emptyList())
    val queueIds: StateFlow<List<Long>> = _queueIds.asStateFlow()

    private val _currentIndex = MutableStateFlow(0)
    val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()

    private val _perSongEqEnabled = MutableStateFlow(false)
    val perSongEqEnabled: StateFlow<Boolean> = _perSongEqEnabled.asStateFlow()

    private val _techInfo = MutableStateFlow<TechnicalAudioInfo?>(null)
    val techInfo: StateFlow<TechnicalAudioInfo?> = _techInfo.asStateFlow()

    private val _isAnalyzingNorm = MutableStateFlow(false)
    val isAnalyzingNorm: StateFlow<Boolean> = _isAnalyzingNorm.asStateFlow()

    private val _restoreState = MutableStateFlow(RestoreUiState())
    val restoreState: StateFlow<RestoreUiState> = _restoreState.asStateFlow()

    private val _currentLyricsRaw = MutableStateFlow("")
    val currentLyricsRaw: StateFlow<String> = _currentLyricsRaw.asStateFlow()

    private val _currentLyricLines = MutableStateFlow<List<LyricLine>>(emptyList())
    val currentLyricLines: StateFlow<List<LyricLine>> = _currentLyricLines.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private var restoreJob: Job? = null
    private var positionTickerJob: Job? = null
    private var hasRecordAudioPermission: Boolean = false
    private var sessionRestored = false
    private var lastSavedLongTrackPos = 0L

    val filteredTracks: StateFlow<List<TrackEntity>> = combine(
        allTracks,
        playlistRefs,
        _searchQuery,
        _sortOrder,
        _activeFilter
    ) { tracks, refs, query, sort, filter ->
        val filteredByScope = when (filter) {
            is LibraryFilter.All -> tracks
            is LibraryFilter.Favorites -> tracks.filter { it.isFavorite }
            is LibraryFilter.Playlist -> {
                val allowed = refs.filter { it.playlistId == filter.id }.map { it.trackId }.toSet()
                tracks.filter { it.id in allowed }
            }
        }
        val q = query.trim().lowercase()
        val searched = if (q.isEmpty()) filteredByScope else filteredByScope.filter {
            it.title.lowercase().contains(q) || it.artist.lowercase().contains(q)
        }
        when (sort) {
            SortOrder.NAME -> searched.sortedBy { it.title.lowercase() }
            SortOrder.ARTIST -> searched.sortedWith(compareBy({ it.artist.lowercase() }, { it.title.lowercase() }))
            SortOrder.DURATION -> searched.sortedByDescending { it.durationMs }
            SortOrder.MOST_PLAYED -> searched.sortedWith(compareByDescending<TrackEntity> { it.playCount }.thenBy { it.title.lowercase() })
            SortOrder.RECENT -> searched.sortedByDescending { it.addedAt }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            settingsStore.preferencesFlow.collect { pref ->
                _prefs.value = pref
                if (!sessionRestored) {
                    sessionRestored = true
                    equalizerEngine.setEnabled(pref.eqEnabled)
                    if (pref.globalEqLevels.isNotEmpty()) {
                        equalizerEngine.applyLevels(pref.globalEqLevels, pref.globalBassBoost, pref.activeEqPreset)
                    }
                    restoreSavedSession(pref)
                }
            }
        }

        viewModelScope.launch {
            PlaybackBridge.audioSessionId.collect { sid ->
                if (sid > 0) {
                    equalizerEngine.attach(sid)
                    if (hasRecordAudioPermission && _destination.value == AppDestination.PLAYER) {
                        visualizerEngine.attach(sid, true)
                    }
                }
            }
        }

        viewModelScope.launch {
            PlaybackBridge.playbackError.collect { err ->
                if (err != null) {
                    _toastMessage.tryEmit(err)
                    PlaybackBridge.postError(null)
                }
            }
        }

        startPlaybackServiceCallbacks()
        startPositionTicker()
    }

    private fun startPlaybackServiceCallbacks() {
        viewModelScope.launch {
            while (true) {
                PlaybackBridge.serviceRef?.let { svc ->
                    svc.onTrackChangedCallback = { track, idx ->
                        _currentIndex.value = idx
                        viewModelScope.launch {
                            loadTrackDetails(track)
                            runCatching { applyNormalizationForTrack(track) }
                            runCatching { applyEqForTrack(track.id) }
                        }
                    }
                    svc.onPlaybackErrorCallback = { title, uri, msg ->
                        viewModelScope.launch {
                            runCatching { repository.logError(title, uri, msg) }
                        }
                    }
                }
                delay(400)
            }
        }
    }

    private fun startPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = viewModelScope.launch {
            var ticks = 0
            while (true) {
                val svc = PlaybackBridge.serviceRef
                if (svc != null) {
                    val pos = svc.currentPositionMs()
                    val dur = svc.currentDurationMs()
                    PlaybackBridge.setPosition(pos)
                    if (dur > 0) PlaybackBridge.setDuration(dur)

                    if (svc.isCurrentlyPlaying()) {
                        ticks++
                        val track = PlaybackBridge.currentTrack.value
                        if (ticks % 10 == 0 && track != null) {
                            settingsStore.savePositionOnly(pos)
                            // Save long-track memory (>= 10 min)
                            if (track.durationMs >= TEN_MINUTES_MS && kotlin.math.abs(pos - lastSavedLongTrackPos) >= 4000L) {
                                lastSavedLongTrackPos = pos
                                repository.updateSavedPosition(track.id, pos)
                            }
                        }
                    }
                }
                delay(250L)
            }
        }
    }

    private suspend fun restoreSavedSession(pref: AppPreferences) {
        val tracks = repository.getAllTracksOnce().filter { !it.isHidden }
        if (tracks.isEmpty()) return
        val byId = tracks.associateBy { it.id }
        val restoredQueue = pref.queueTrackIds.mapNotNull { id -> if (byId.containsKey(id)) id else null }.distinct()
        if (restoredQueue.isEmpty()) return
        _queueIds.value = restoredQueue
        val idx = pref.currentIndex.coerceIn(0, restoredQueue.lastIndex)
        _currentIndex.value = idx
        PlaybackBridge.setQueueState(restoredQueue, idx)
        val target = byId[restoredQueue[idx]] ?: return
        PlaybackBridge.setCurrentTrack(target)
        PlaybackBridge.setDuration(target.durationMs)
        PlaybackBridge.setPosition(pref.lastPositionMs.coerceIn(0L, target.durationMs.coerceAtLeast(0L)))
        loadTrackDetails(target)
    }

    fun navigateTo(dest: AppDestination) {
        _destination.value = dest
        val sid = PlaybackBridge.audioSessionId.value
        if (dest == AppDestination.PLAYER && hasRecordAudioPermission && sid > 0) {
            visualizerEngine.attach(sid, true)
        } else {
            visualizerEngine.release()
        }
        if (dest == AppDestination.LAB || dest == AppDestination.PLAYER) {
            currentTrack.value?.let { refreshTechnicalInfo(it) }
        }
        if (dest == AppDestination.RESTORE && _restoreState.value.selectedTrackId == null) {
            currentTrack.value?.let { selectRestoreTrack(it.id) }
        }
    }

    fun setPlayerTab(tab: PlayerTab) {
        _playerTab.value = tab
        if (tab == PlayerTab.LAB) {
            currentTrack.value?.let { refreshTechnicalInfo(it) }
        }
    }

    fun updateVisualizerPermission(granted: Boolean) {
        hasRecordAudioPermission = granted
        val sid = PlaybackBridge.audioSessionId.value
        if (granted && _destination.value == AppDestination.PLAYER && sid > 0) {
            visualizerEngine.attach(sid, true)
        } else if (!granted) {
            visualizerEngine.release()
        }
    }

    fun pauseVisualizer() {
        visualizerEngine.release()
    }

    fun resumeVisualizerIfNeeded() {
        val sid = PlaybackBridge.audioSessionId.value
        if (hasRecordAudioPermission && _destination.value == AppDestination.PLAYER && sid > 0) {
            visualizerEngine.attach(sid, true)
        }
    }

    // --- Library & Scanner ---
    fun setSearchQuery(q: String) { _searchQuery.value = q }
    fun setSortOrder(order: SortOrder) { _sortOrder.value = order }
    fun setFilter(filter: LibraryFilter) { _activeFilter.value = filter }

    fun scanLibrary(manual: Boolean = true) {
        if (_isScanning.value) return
        viewModelScope.launch {
            _isScanning.value = true
            val scope = _prefs.value.scanScope
            val result = scanner.scanDeviceLibrary(scope)
            settingsStore.setLastScanTime(System.currentTimeMillis())
            _isScanning.value = false
            if (manual) {
                val msg = buildString {
                    append("Búsqueda completada: ${result.addedCount} nuevas")
                    if (result.removedCount > 0) append(", ${result.removedCount} retiradas")
                }
                _toastMessage.tryEmit(msg)
            }
        }
    }

    fun importAudioFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val count = scanner.importDocumentUris(uris)
            _toastMessage.tryEmit(
                if (count > 0) "Se importaron $count archivo(s) a Resonancia."
                else "Las canciones seleccionadas ya están en tu biblioteca."
            )
        }
    }

    fun importCustomCover(trackId: Long, imageUri: Uri) {
        viewModelScope.launch {
            val path = scanner.importCustomCover(trackId, imageUri)
            if (path != null) {
                if (currentTrack.value?.id == trackId) {
                    repository.getTrackById(trackId)?.let { updated ->
                        PlaybackBridge.setCurrentTrack(updated)
                    }
                }
                ResonanciaWidgetProvider.requestUpdate(app)
                _toastMessage.tryEmit("Carátula personalizada actualizada.")
            } else {
                _toastMessage.tryEmit("No se pudo cargar la imagen.")
            }
        }
    }

    fun toggleFavorite(track: TrackEntity) {
        viewModelScope.launch {
            val newFav = !track.isFavorite
            repository.setFavorite(track.id, newFav)
            if (currentTrack.value?.id == track.id) {
                PlaybackBridge.setCurrentTrack(track.copy(isFavorite = newFav))
            }
        }
    }

    fun editTrackMetadata(trackId: Long, title: String, artist: String) {
        val cleanTitle = title.trim()
        val cleanArtist = artist.trim().ifEmpty { "Artista desconocido" }
        if (cleanTitle.isEmpty()) return
        viewModelScope.launch {
            repository.updateMetadata(trackId, cleanTitle, cleanArtist)
            currentTrack.value?.let {
                if (it.id == trackId) {
                    PlaybackBridge.setCurrentTrack(it.copy(title = cleanTitle, artist = cleanArtist))
                    ResonanciaWidgetProvider.requestUpdate(app)
                }
            }
            _toastMessage.tryEmit("Metadatos actualizados.")
        }
    }

    fun removeTracksFromApp(ids: List<Long>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.hideTracks(ids)
            _queueIds.value = _queueIds.value.filterNot { it in ids }
            clearSelection()
            _toastMessage.tryEmit("Quitada(s) de Resonancia. El archivo original permanece intacto.")
        }
    }

    fun restoreHiddenTracks() {
        viewModelScope.launch {
            repository.restoreAllHidden()
            _toastMessage.tryEmit("Canciones ocultas restauradas a la biblioteca.")
        }
    }

    fun createPlaylist(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            repository.createPlaylist(clean)
            _toastMessage.tryEmit("Lista «$clean» creada.")
        }
    }

    fun deletePlaylist(playlist: PlaylistEntity) {
        viewModelScope.launch {
            repository.deletePlaylist(playlist.id)
            if ((_activeFilter.value as? LibraryFilter.Playlist)?.id == playlist.id) {
                _activeFilter.value = LibraryFilter.All
            }
            _toastMessage.tryEmit("Lista «${playlist.name}» eliminada.")
        }
    }

    fun addTracksToPlaylist(playlistId: Long, trackIds: List<Long>) {
        viewModelScope.launch {
            repository.addTracksToPlaylist(playlistId, trackIds)
            _toastMessage.tryEmit("${trackIds.size} canción(es) añadida(s) a la lista.")
        }
    }

    fun removeTracksFromPlaylist(playlistId: Long, trackIds: List<Long>) {
        viewModelScope.launch {
            repository.removeTracksFromPlaylist(playlistId, trackIds)
            _toastMessage.tryEmit("Canción(es) quitada(s) de la lista.")
        }
    }

    // --- Multi-selection ---
    fun startMultiSelect(initialTrackId: Long? = null) {
        _multiSelectActive.value = true
        _selectedTrackIds.value = if (initialTrackId != null) setOf(initialTrackId) else emptySet()
    }

    fun toggleTrackSelection(trackId: Long) {
        val set = _selectedTrackIds.value.toMutableSet()
        if (!set.add(trackId)) set.remove(trackId)
        _selectedTrackIds.value = set
    }

    fun selectAllVisible() {
        _selectedTrackIds.value = filteredTracks.value.map { it.id }.toSet()
    }

    fun clearSelection() {
        _multiSelectActive.value = false
        _selectedTrackIds.value = emptySet()
    }

    // --- Playback & Queue ---
    fun playTrackFromLibrary(track: TrackEntity, openPlayer: Boolean = false) {
        val visibleIds = filteredTracks.value.map { it.id }.distinct()
        val baseQueue = if (track.id in visibleIds) visibleIds else listOf(track.id) + visibleIds
        val newQueue = if (_prefs.value.shuffleEnabled) {
            listOf(track.id) + baseQueue.filter { it != track.id }.shuffled()
        } else {
            baseQueue
        }
        _queueIds.value = newQueue
        val idx = newQueue.indexOf(track.id).coerceAtLeast(0)
        _currentIndex.value = idx
        startPlayingTrack(track, useSavedPosition = track.durationMs >= TEN_MINUTES_MS)
        if (openPlayer) navigateTo(AppDestination.PLAYER)
    }

    fun shufflePlayAll() {
        val tracks = filteredTracks.value
        if (tracks.isEmpty()) return
        val shuffled = tracks.map { it.id }.distinct().shuffled()
        _queueIds.value = shuffled
        _currentIndex.value = 0
        viewModelScope.launch {
            settingsStore.setPlaybackModes(shuffle = true, repeatAll = _prefs.value.repeatAllEnabled)
        }
        val first = tracks.firstOrNull { it.id == shuffled.first() } ?: return
        startPlayingTrack(first, useSavedPosition = false)
        navigateTo(AppDestination.PLAYER)
    }

    fun playNextInQueue(track: TrackEntity) {
        val current = _queueIds.value.toMutableList()
        val existingIdx = current.indexOf(track.id)
        if (existingIdx >= 0 && existingIdx != _currentIndex.value) {
            current.removeAt(existingIdx)
            if (existingIdx < _currentIndex.value) _currentIndex.value = (_currentIndex.value - 1).coerceAtLeast(0)
        }
        if (track.id !in current) {
            val insertAt = (_currentIndex.value + 1).coerceAtMost(current.size)
            current.add(insertAt, track.id)
        }
        _queueIds.value = current
        PlaybackBridge.setQueueState(current, _currentIndex.value)
        persistSession()
        _toastMessage.tryEmit("«${track.title}» se reproducirá a continuación.")
    }

    fun addToEndOfQueue(track: TrackEntity) {
        val current = _queueIds.value.toMutableList()
        if (track.id in current) {
            _toastMessage.tryEmit("«${track.title}» ya está en la cola.")
            return
        }
        current.add(track.id)
        _queueIds.value = current
        PlaybackBridge.setQueueState(current, _currentIndex.value)
        persistSession()
        _toastMessage.tryEmit("«${track.title}» añadida al final de la cola.")
    }

    fun togglePlayPause() {
        val svc = PlaybackBridge.serviceRef
        val track = currentTrack.value
        if (svc == null) {
            if (track != null) {
                PlaybackBridge.setQueueState(_queueIds.value, _currentIndex.value)
                PlaybackBridge.pendingTrack = track
                PlaybackBridge.pendingStartMs = positionMs.value
                PlaybackBridge.pendingAutoPlay = true
            }
            ensureServiceStarted()
            return
        }
        if (track != null && svc.getAudioSessionId() > 0 && svc.currentDurationMs() <= 0L && !svc.isCurrentlyPlaying()) {
            startPlayingTrack(track, useSavedPosition = false, overrideStartMs = positionMs.value)
        } else {
            svc.togglePlayPause()
        }
    }

    fun seekTo(ms: Long) {
        PlaybackBridge.serviceRef?.seekTo(ms)
        PlaybackBridge.setPosition(ms)
    }

    fun playNext(manual: Boolean = true) {
        val q = _queueIds.value
        if (q.isEmpty()) return
        var nextIdx = _currentIndex.value + 1
        if (nextIdx >= q.size) {
            if (_prefs.value.shuffleEnabled) {
                // Generate fresh shuffle mix when queue completes
                val currentId = q.getOrNull(_currentIndex.value)
                val pool = allTracks.value.map { it.id }.distinct().filter { it != currentId }.shuffled()
                val reshuffled = if (currentId != null && allTracks.value.any { it.id == currentId }) {
                    pool + currentId
                } else pool
                if (reshuffled.isEmpty()) return
                _queueIds.value = reshuffled
                nextIdx = 0
            } else if (_prefs.value.repeatAllEnabled || manual) {
                nextIdx = 0
            } else {
                PlaybackBridge.serviceRef?.pause()
                return
            }
        }
        _currentIndex.value = nextIdx
        viewModelScope.launch {
            val t = repository.getTrackById(_queueIds.value[nextIdx]) ?: return@launch
            startPlayingTrack(t, useSavedPosition = t.durationMs >= TEN_MINUTES_MS)
        }
    }

    fun playPrevious() {
        val pos = PlaybackBridge.serviceRef?.currentPositionMs() ?: positionMs.value
        if (pos > 4000L) {
            seekTo(0L)
            return
        }
        val q = _queueIds.value
        if (q.isEmpty()) return
        val prevIdx = if (_currentIndex.value - 1 < 0) q.lastIndex else _currentIndex.value - 1
        _currentIndex.value = prevIdx
        viewModelScope.launch {
            val t = repository.getTrackById(q[prevIdx]) ?: return@launch
            startPlayingTrack(t, useSavedPosition = false)
        }
    }

    private fun handleTrackEndedNaturally() {
        val ended = currentTrack.value
        if (ended != null && ended.durationMs >= TEN_MINUTES_MS) {
            viewModelScope.launch { repository.updateSavedPosition(ended.id, 0L) }
        }
        playNext(manual = false)
    }

    fun toggleShuffle() {
        val newShuffle = !_prefs.value.shuffleEnabled
        viewModelScope.launch {
            settingsStore.setPlaybackModes(newShuffle, _prefs.value.repeatAllEnabled)
            val currentId = currentTrack.value?.id
            val base = allTracks.value.map { it.id }.distinct()
            if (newShuffle && currentId != null) {
                _queueIds.value = listOf(currentId) + base.filter { it != currentId }.shuffled()
                _currentIndex.value = 0
            } else if (!newShuffle && currentId != null) {
                val ordered = filteredTracks.value.map { it.id }.distinct().ifEmpty { base }
                _queueIds.value = ordered
                _currentIndex.value = ordered.indexOf(currentId).coerceAtLeast(0)
            }
            persistSession()
        }
    }

    fun toggleRepeatAll() {
        val newRepeat = !_prefs.value.repeatAllEnabled
        viewModelScope.launch {
            settingsStore.setPlaybackModes(_prefs.value.shuffleEnabled, newRepeat)
        }
    }

    private fun startPlayingTrack(
        track: TrackEntity,
        useSavedPosition: Boolean,
        overrideStartMs: Long? = null
    ) {
        val startMs = overrideStartMs ?: if (useSavedPosition && track.savedPositionMs in 5000L..(track.durationMs - 10_000L)) {
            track.savedPositionMs
        } else 0L
        lastSavedLongTrackPos = startMs

        PlaybackBridge.setQueueState(_queueIds.value, _currentIndex.value)
        PlaybackBridge.setCurrentTrack(track)

        val svc = PlaybackBridge.serviceRef
        if (svc != null) {
            ensureServiceStarted()
            svc.playTrack(track, startMs, autoPlay = true)
        } else {
            PlaybackBridge.pendingTrack = track
            PlaybackBridge.pendingStartMs = startMs
            PlaybackBridge.pendingAutoPlay = true
            ensureServiceStarted()
        }

        viewModelScope.launch {
            runCatching { repository.recordPlay(track.id) }
            persistSession()
            loadTrackDetails(track)
            // Delay heavy codec analysis slightly so playback starts instantaneously & never stalls UI
            delay(600L)
            runCatching { applyEqForTrack(track.id) }
            runCatching { applyNormalizationForTrack(track) }
        }
    }

    private fun ensureServiceStarted() {
        val intent = Intent(app, PlaybackService::class.java)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                app.startForegroundService(intent)
            } else {
                app.startService(intent)
            }
        }
    }

    private fun persistSession() {
        viewModelScope.launch {
            settingsStore.saveSession(
                queueIds = _queueIds.value,
                currentTrackId = currentTrack.value?.id ?: -1L,
                currentIndex = _currentIndex.value,
                positionMs = positionMs.value
            )
        }
    }

    private fun loadTrackDetails(track: TrackEntity) {
        viewModelScope.launch {
            val lyr = repository.getLyrics(track.id)
            val raw = lyr?.rawText.orEmpty()
            _currentLyricsRaw.value = raw
            _currentLyricLines.value = LyricsParser.parse(raw)
        }
        refreshTechnicalInfo(track)
    }

    private fun refreshTechnicalInfo(track: TrackEntity) {
        viewModelScope.launch {
            val info = VolumeNormalizer.extractTechnicalInfo(
                app, Uri.parse(track.uriString), track.sizeBytes, track.durationMs
            )
            _techInfo.value = info
        }
    }

    // --- Equalizer & Normalization ---
    private suspend fun applyEqForTrack(trackId: Long) {
        val perSong = repository.getSongEq(trackId)
        if (perSong != null && perSong.enabled) {
            _perSongEqEnabled.value = true
            val levels = perSong.bandLevelsJson.split(",").mapNotNull { it.trim().toIntOrNull() }
            equalizerEngine.setEnabled(true)
            equalizerEngine.applyLevels(levels, perSong.bassBoostStrength, "Solo esta canción")
        } else {
            _perSongEqEnabled.value = false
            val p = _prefs.value
            equalizerEngine.setEnabled(p.eqEnabled)
            if (p.globalEqLevels.isNotEmpty()) {
                equalizerEngine.applyLevels(p.globalEqLevels, p.globalBassBoost, p.activeEqPreset)
            }
        }
    }

    fun setEqEnabled(enabled: Boolean) {
        equalizerEngine.setEnabled(enabled)
        viewModelScope.launch {
            val p = _prefs.value
            settingsStore.setEqState(
                enabled = enabled,
                preset = equalizerEngine.state.value.activePresetName,
                levels = equalizerEngine.currentLevelsMb(),
                bassBoost = equalizerEngine.state.value.bassBoostStrength
            )
        }
    }

    fun setEqBandLevel(index: Int, mb: Int) {
        equalizerEngine.setBandLevel(index, mb)
        saveCurrentEqTarget()
    }

    fun setBassBoost(strength: Int) {
        equalizerEngine.setBassBoost(strength)
        saveCurrentEqTarget()
    }

    fun applyEqPreset(preset: EqPreset) {
        equalizerEngine.applyPreset(preset)
        saveCurrentEqTarget(preset.name)
    }

    fun applyCustomEqProfile(profile: EqProfileEntity) {
        val levels = profile.bandLevelsJson.split(",").mapNotNull { it.trim().toIntOrNull() }
        equalizerEngine.applyLevels(levels, profile.bassBoostStrength, profile.name)
        saveCurrentEqTarget(profile.name)
    }

    fun saveCustomEqProfile(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            repository.saveEqProfile(
                name = clean,
                levels = equalizerEngine.currentLevelsMb(),
                bassBoost = equalizerEngine.state.value.bassBoostStrength
            )
            _toastMessage.tryEmit("Perfil «$clean» guardado.")
        }
    }

    fun deleteCustomEqProfile(id: Long) {
        viewModelScope.launch {
            repository.deleteEqProfile(id)
        }
    }

    fun togglePerSongEq(enabled: Boolean) {
        val track = currentTrack.value ?: return
        _perSongEqEnabled.value = enabled
        viewModelScope.launch {
            if (enabled) {
                repository.saveSongEq(
                    trackId = track.id,
                    enabled = true,
                    levels = equalizerEngine.currentLevelsMb(),
                    bassBoost = equalizerEngine.state.value.bassBoostStrength
                )
                _toastMessage.tryEmit("Ecualización exclusiva activada para «${track.title}».")
            } else {
                repository.removeSongEq(track.id)
                val p = _prefs.value
                equalizerEngine.applyLevels(p.globalEqLevels, p.globalBassBoost, p.activeEqPreset)
                _toastMessage.tryEmit("Usando ecualizador general.")
            }
        }
    }

    private fun saveCurrentEqTarget(presetOverride: String? = null) {
        val levels = equalizerEngine.currentLevelsMb()
        val bb = equalizerEngine.state.value.bassBoostStrength
        val presetName = presetOverride ?: equalizerEngine.state.value.activePresetName
        viewModelScope.launch {
            val track = currentTrack.value
            if (_perSongEqEnabled.value && track != null) {
                repository.saveSongEq(track.id, true, levels, bb)
            } else {
                settingsStore.setEqState(equalizerEngine.state.value.enabled, presetName, levels, bb)
            }
        }
    }

    fun toggleNormalization(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setNormalizationEnabled(enabled)
            val track = currentTrack.value
            if (enabled && track != null) {
                applyNormalizationForTrack(track)
            } else {
                PlaybackBridge.serviceRef?.setVolumeScale(1.0f)
            }
        }
    }

    fun analyzeCurrentTrackNormalization() {
        val track = currentTrack.value ?: return
        viewModelScope.launch {
            _isAnalyzingNorm.value = true
            val res = runCatching {
                VolumeNormalizer.analyzeTrack(app, track.id, Uri.parse(track.uriString))
            }.getOrNull()
            _isAnalyzingNorm.value = false
            if (res != null) {
                runCatching { repository.saveNormalization(res) }
                if (_prefs.value.normalizationEnabled) {
                    val vol = gainDbToVolume(res.gainDb)
                    PlaybackBridge.serviceRef?.setVolumeScale(vol)
                }
                _toastMessage.tryEmit("Análisis RMS completado: ${"%.1f".format(res.gainDb)} dB.")
            } else {
                _toastMessage.tryEmit("No se pudo analizar este archivo.")
            }
        }
    }

    private suspend fun applyNormalizationForTrack(track: TrackEntity) {
        if (!_prefs.value.normalizationEnabled) {
            PlaybackBridge.serviceRef?.setVolumeScale(1.0f)
            return
        }
        val cached = runCatching { repository.getNormalization(track.id) }.getOrNull()
        // Only apply cached result automatically during playback to prevent MediaCodec crashes
        // on exotic codecs; user can trigger deep 5-segment analysis inside Audio Lab anytime!
        if (cached != null) {
            PlaybackBridge.serviceRef?.setVolumeScale(gainDbToVolume(cached.gainDb))
        } else {
            PlaybackBridge.serviceRef?.setVolumeScale(1.0f)
        }
    }

    private fun gainDbToVolume(gainDb: Float): Float {
        // ExoPlayer volume clamps at 1.0f; boost <= 0 dB reductions smoothly
        return 10.0.pow(gainDb.coerceAtMost(0f) / 20.0).toFloat().coerceIn(0.20f, 1.0f)
    }

    // --- Audio Restore ---
    fun selectRestoreTrack(trackId: Long) {
        _restoreState.value = _restoreState.value.copy(
            selectedTrackId = trackId,
            report = null,
            lastResult = null,
            errorMessage = null
        )
        runRestoreDiagnosis(trackId)
    }

    fun runRestoreDiagnosis(trackId: Long) {
        val track = allTracks.value.find { it.id == trackId } ?: return
        viewModelScope.launch {
            _restoreState.value = _restoreState.value.copy(isDiagnosing = true, errorMessage = null)
            val report = AudioRestoreEngine.diagnoseTrack(
                context = app,
                trackId = track.id,
                title = track.title,
                uri = Uri.parse(track.uriString),
                fallbackSize = track.sizeBytes,
                fallbackDuration = track.durationMs
            )
            _restoreState.value = _restoreState.value.copy(isDiagnosing = false, report = report)
        }
    }

    fun updateRestoreParams(transform: (RestoreParameters) -> RestoreParameters) {
        _restoreState.value = _restoreState.value.copy(params = transform(_restoreState.value.params))
    }

    fun startRestoreExport() {
        val trackId = _restoreState.value.selectedTrackId ?: return
        val track = allTracks.value.find { it.id == trackId } ?: return
        val params = _restoreState.value.params

        restoreJob?.cancel()
        restoreJob = viewModelScope.launch {
            _restoreState.value = _restoreState.value.copy(
                isExporting = true,
                exportProgress = 0.02f,
                exportStatus = "Preparando motor de audio…",
                lastResult = null,
                errorMessage = null
            )
            try {
                val result = AudioRestoreEngine.processAndExport(
                    context = app,
                    sourceUri = Uri.parse(track.uriString),
                    originalTitle = track.title,
                    params = params
                ) { prog, msg ->
                    _restoreState.value = _restoreState.value.copy(
                        exportProgress = prog,
                        exportStatus = msg
                    )
                }

                // Auto-import exported copy into library keeping cover art intact
                val copiedCover = scanner.copyCoverForTrack(
                    track.displayCoverPath,
                    "restore_${System.currentTimeMillis()}"
                )
                repository.insertTrackIgnore(
                    TrackEntity(
                        uriString = result.outputUri.toString(),
                        title = "${track.title} (Restaurada)",
                        artist = track.artist,
                        durationMs = result.durationMs,
                        sizeBytes = result.sizeBytes,
                        mimeType = params.format.mimeType,
                        embeddedCoverPath = copiedCover,
                        isManualImport = true,
                        sourcePath = result.displayLocation
                    )
                )

                _restoreState.value = _restoreState.value.copy(
                    isExporting = false,
                    exportProgress = 1f,
                    exportStatus = "Completado",
                    lastResult = result
                )
                _toastMessage.tryEmit("Copia guardada en ${result.displayLocation}.")
            } catch (_: CancellationException) {
                _restoreState.value = _restoreState.value.copy(
                    isExporting = false,
                    exportProgress = 0f,
                    exportStatus = "Procesamiento cancelado."
                )
                _toastMessage.tryEmit("Exportación cancelada.")
            } catch (e: Exception) {
                _restoreState.value = _restoreState.value.copy(
                    isExporting = false,
                    errorMessage = e.localizedMessage ?: "No se pudo procesar el archivo."
                )
            }
        }
    }

    fun cancelRestoreExport() {
        restoreJob?.cancel()
    }

    // --- Lyrics ---
    fun saveLyrics(rawText: String) {
        val track = currentTrack.value ?: return
        _currentLyricsRaw.value = rawText
        _currentLyricLines.value = LyricsParser.parse(rawText)
        viewModelScope.launch {
            repository.saveLyrics(track.id, rawText)
            _toastMessage.tryEmit("Letra guardada en el dispositivo.")
        }
    }

    fun importLrcFile(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                app.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.onSuccess { text ->
                if (!text.isNullOrBlank()) {
                    saveLyrics(text)
                    _toastMessage.tryEmit("Archivo .lrc cargado correctamente.")
                }
            }.onFailure {
                _toastMessage.tryEmit("No se pudo leer el archivo .lrc.")
            }
        }
    }

    // --- Theme, Settings & Sleep Timer ---
    fun setTheme(themeId: ResonanciaThemeId) {
        viewModelScope.launch {
            settingsStore.setTheme(themeId)
            ResonanciaWidgetProvider.requestUpdate(app)
        }
    }

    fun setAutoScan(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setAutoScan(enabled) }
    }

    fun setScanScope(scope: ScanScope) {
        viewModelScope.launch { settingsStore.setScanScope(scope) }
    }

    fun setSleepTimer(option: SleepTimerOption) {
        ensureServiceStarted()
        PlaybackBridge.serviceRef?.setSleepTimer(option) ?: PlaybackBridge.setSleepState(
            option, (option.minutes ?: 0) * 60L
        )
        _toastMessage.tryEmit(
            if (option == SleepTimerOption.OFF) "Temporizador desactivado."
            else "Temporizador: ${option.label}."
        )
    }

    fun clearErrorLogs() {
        viewModelScope.launch {
            repository.clearErrorLogs()
            _toastMessage.tryEmit("Registro de errores limpio.")
        }
    }

    fun buildShareIntent(track: TrackEntity): Intent {
        val uri = Uri.parse(track.uriString)
        return Intent(Intent.ACTION_SEND).apply {
            type = track.mimeType.ifBlank { "audio/*" }
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "${track.title} - ${track.artist}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    companion object {
        const val TEN_MINUTES_MS = 10 * 60 * 1000L
    }
}
