package com.example.playback

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.view.KeyEvent
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.MediaStyleNotificationHelper
import com.example.MainActivity
import com.example.R
import com.example.ResonanciaApp
import com.example.data.SleepTimerOption
import com.example.data.TrackEntity
import com.example.widget.ResonanciaWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

/**
 * Process-wide bridge exposing ExoPlayer state, queue, sleep timer, and audio session ID
 * cleanly to PlaybackService, Widget, and the Compose UI layer.
 */
object PlaybackBridge {
    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentTrack = MutableStateFlow<TrackEntity?>(null)
    val currentTrack: StateFlow<TrackEntity?> = _currentTrack.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _audioSessionId = MutableStateFlow(-1)
    val audioSessionId: StateFlow<Int> = _audioSessionId.asStateFlow()

    private val _sleepOption = MutableStateFlow(SleepTimerOption.OFF)
    val sleepOption: StateFlow<SleepTimerOption> = _sleepOption.asStateFlow()

    private val _sleepRemainingSec = MutableStateFlow(0L)
    val sleepRemainingSec: StateFlow<Long> = _sleepRemainingSec.asStateFlow()

    private val _playbackError = MutableStateFlow<String?>(null)
    val playbackError: StateFlow<String?> = _playbackError.asStateFlow()

    private val _queueTrackIds = MutableStateFlow<List<Long>>(emptyList())
    val queueTrackIds: StateFlow<List<Long>> = _queueTrackIds.asStateFlow()

    private val _currentIndex = MutableStateFlow(0)
    val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()

    internal var serviceRef: PlaybackService? = null
    internal var pendingTrack: TrackEntity? = null
    internal var pendingStartMs: Long = 0L
    internal var pendingAutoPlay: Boolean = false

    fun setPlaying(v: Boolean) { _isPlaying.value = v }
    fun setCurrentTrack(t: TrackEntity?) { _currentTrack.value = t }
    fun setPosition(ms: Long) { _positionMs.value = ms.coerceAtLeast(0L) }
    fun setDuration(ms: Long) { _durationMs.value = ms.coerceAtLeast(0L) }
    fun setAudioSessionId(id: Int) { _audioSessionId.value = id }
    fun setQueueState(ids: List<Long>, index: Int) {
        _queueTrackIds.value = ids
        _currentIndex.value = index.coerceAtLeast(0)
    }
    fun setSleepState(opt: SleepTimerOption, remSec: Long) {
        _sleepOption.value = opt
        _sleepRemainingSec.value = remSec.coerceAtLeast(0L)
    }
    fun postError(msg: String?) { _playbackError.value = msg }

    fun togglePlayPause() = serviceRef?.togglePlayPause()
    fun playNext() = serviceRef?.skipToNextInternal(manual = true)
    fun playPrevious() = serviceRef?.skipToPreviousInternal()
}

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null
    private lateinit var player: ExoPlayer
    private lateinit var forwardingPlayer: ForwardingPlayer
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var sleepJob: Job? = null
    private var isForegroundStarted = false
    private var lastMediaButtonEventMs = 0L

    var onTrackChangedCallback: ((TrackEntity, Int) -> Unit)? = null
    var onPlaybackErrorCallback: ((String, String, String) -> Unit)? = null

    override fun onCreate() {
        super.onCreate()

        // Priority media playback: do NOT let transient focus loss (Uber, GPS prompts,
        // WhatsApp notification chimes) auto-pause the user's music.
        val attrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        player = ExoPlayer.Builder(this)
            .setAudioAttributes(attrs, /* handleAudioFocus = */ false)
            .setHandleAudioBecomingNoisy(false)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        // ForwardingPlayer advertises Next/Previous/Play-Pause/Seek as ALWAYS available so
        // Bluetooth headsets, helmet intercoms, lock screen, and notification buttons work 100%.
        forwardingPlayer = object : ForwardingPlayer(player) {
            override fun getAvailableCommands(): Player.Commands {
                return super.getAvailableCommands().buildUpon()
                    .add(Player.COMMAND_PLAY_PAUSE)
                    .add(Player.COMMAND_SEEK_TO_NEXT)
                    .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                    .add(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)
                    .add(Player.COMMAND_STOP)
                    .build()
            }

            override fun isCommandAvailable(command: Int): Boolean {
                return when (command) {
                    Player.COMMAND_PLAY_PAUSE,
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                    Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
                    Player.COMMAND_STOP -> true
                    else -> super.isCommandAvailable(command)
                }
            }

            override fun hasNextMediaItem(): Boolean = true
            override fun hasPreviousMediaItem(): Boolean = true

            override fun seekToNext() {
                skipToNextInternal(manual = true)
            }

            override fun seekToNextMediaItem() {
                skipToNextInternal(manual = true)
            }

            override fun seekToPrevious() {
                skipToPreviousInternal()
            }

            override fun seekToPreviousMediaItem() {
                skipToPreviousInternal()
            }

            override fun pause() {
                super.pause()
                updateMediaNotification()
            }

            override fun play() {
                super.play()
                ensureForeground()
                updateMediaNotification()
            }
        }

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val sessionActivityPending = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val callback = object : MediaSession.Callback {
            override fun onMediaButtonEvent(
                session: MediaSession,
                controllerInfo: MediaSession.ControllerInfo,
                intent: Intent
            ): Boolean {
                val keyEvent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)
                } ?: return super.onMediaButtonEvent(session, controllerInfo, intent)

                if (keyEvent.action == KeyEvent.ACTION_DOWN) {
                    val now = System.currentTimeMillis()
                    if (now - lastMediaButtonEventMs < 180L && keyEvent.repeatCount == 0) {
                        return true
                    }
                    lastMediaButtonEventMs = now
                    when (keyEvent.keyCode) {
                        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                        KeyEvent.KEYCODE_HEADSETHOOK -> {
                            togglePlayPause()
                            return true
                        }
                        KeyEvent.KEYCODE_MEDIA_PLAY -> {
                            if (!player.isPlaying) togglePlayPause()
                            return true
                        }
                        KeyEvent.KEYCODE_MEDIA_PAUSE,
                        KeyEvent.KEYCODE_MEDIA_STOP -> {
                            if (player.isPlaying) togglePlayPause()
                            return true
                        }
                        KeyEvent.KEYCODE_MEDIA_NEXT -> {
                            skipToNextInternal(manual = true)
                            return true
                        }
                        KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                            skipToPreviousInternal()
                            return true
                        }
                    }
                }
                return super.onMediaButtonEvent(session, controllerInfo, intent)
            }
        }

        mediaSession = MediaSession.Builder(this, forwardingPlayer)
            .setSessionActivity(sessionActivityPending)
            .setCallback(callback)
            .build()

        // Configure Media3's notification provider to use our persistent channel & icon
        val provider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(ResonanciaApp.CHANNEL_PLAYBACK)
            .setNotificationId(NOTIFICATION_ID)
            .build()
        provider.setSmallIcon(R.drawable.ic_widget_disc)
        setMediaNotificationProvider(provider)

        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                PlaybackBridge.setPlaying(isPlaying)
                PlaybackBridge.setAudioSessionId(player.audioSessionId)
                if (isPlaying) ensureForeground()
                updateMediaNotification()
                ResonanciaWidgetProvider.requestUpdate(this@PlaybackService)
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                PlaybackBridge.setAudioSessionId(audioSessionId)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    PlaybackBridge.setDuration(player.duration.coerceAtLeast(0L))
                    PlaybackBridge.setAudioSessionId(player.audioSessionId)
                    updateMediaNotification()
                }
                if (playbackState == Player.STATE_ENDED) {
                    if (PlaybackBridge.sleepOption.value == SleepTimerOption.END_OF_TRACK) {
                        player.pause()
                        cancelSleepTimer()
                        updateMediaNotification()
                    } else {
                        serviceScope.launch { handleTrackEndedInService() }
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val track = PlaybackBridge.currentTrack.value
                val title = track?.title ?: "Pista desconocida"
                val uri = track?.uriString ?: ""
                val msg = error.localizedMessage ?: "Error al decodificar el archivo"
                PlaybackBridge.postError("No se pudo reproducir «$title»: $msg")
                onPlaybackErrorCallback?.invoke(title, uri, msg)
                serviceScope.launch {
                    runCatching { ResonanciaApp.instance.repository.logError(title, uri, msg) }
                    delay(800)
                    skipToNextInternal(manual = false)
                }
            }
        })

        PlaybackBridge.serviceRef = this
        PlaybackBridge.setAudioSessionId(player.audioSessionId)

        // CRITICAL: promote to foreground immediately so Android NEVER throws
        // ForegroundServiceDidNotStartInTimeException after 5 seconds!
        ensureForeground()

        // If a track was queued while the service was starting up, begin playback immediately.
        PlaybackBridge.pendingTrack?.let { pending ->
            val startPos = PlaybackBridge.pendingStartMs
            val autoPlay = PlaybackBridge.pendingAutoPlay
            PlaybackBridge.pendingTrack = null
            playTrack(pending, startPos, autoPlay)
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Always satisfy startForegroundService() contract immediately
        ensureForeground()
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> togglePlayPause()
            ACTION_NEXT -> skipToNextInternal(manual = true)
            ACTION_PREV -> skipToPreviousInternal()
            ACTION_STOP_SERVICE -> {
                player.pause()
                stopForeground(STOP_FOREGROUND_REMOVE)
                isForegroundStarted = false
                stopSelf()
                return START_NOT_STICKY
            }
        }
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Do NOT stop music when the user closes/swipes away the app window!
        // Keep playing in background until user explicitly pauses or stops it.
        if (player.isPlaying || player.playWhenReady) {
            ensureForeground()
            updateMediaNotification()
            return
        }
        super.onTaskRemoved(rootIntent)
    }

    private fun ensureForeground() {
        val notification = buildMediaNotification()
        runCatching {
            if (!isForegroundStarted) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
                isForegroundStarted = true
            } else {
                val nm = getSystemService(NotificationManager::class.java)
                nm?.notify(NOTIFICATION_ID, notification)
            }
        }
    }

    private fun updateMediaNotification() {
        runCatching {
            val nm = getSystemService(NotificationManager::class.java)
            nm?.notify(NOTIFICATION_ID, buildMediaNotification())
        }
    }

    private fun buildMediaNotification(): Notification {
        val track = PlaybackBridge.currentTrack.value
        val playing = runCatching { player.isPlaying }.getOrDefault(false)

        val openAppIntent = PendingIntent.getActivity(
            this,
            100,
            Intent(this, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val prevIntent = PendingIntent.getService(
            this,
            101,
            Intent(this, PlaybackService::class.java).setAction(ACTION_PREV),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val playPauseIntent = PendingIntent.getService(
            this,
            102,
            Intent(this, PlaybackService::class.java).setAction(ACTION_PLAY_PAUSE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val nextIntent = PendingIntent.getService(
            this,
            103,
            Intent(this, PlaybackService::class.java).setAction(ACTION_NEXT),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val largeIcon = runCatching {
            track?.displayCoverPath?.let { path ->
                val f = File(path)
                if (f.exists()) BitmapFactory.decodeFile(path) else null
            }
        }.getOrNull()

        val builder = NotificationCompat.Builder(this, ResonanciaApp.CHANNEL_PLAYBACK)
            .setSmallIcon(R.drawable.ic_widget_disc)
            .setContentTitle(track?.title ?: getString(R.string.app_name))
            .setContentText(track?.artist ?: getString(R.string.no_track_playing))
            .setSubText("Resonancia")
            .setContentIntent(openAppIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(playing)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .addAction(R.drawable.ic_widget_prev, getString(R.string.cd_previous), prevIntent)
            .addAction(
                if (playing) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
                if (playing) getString(R.string.cd_pause) else getString(R.string.cd_play),
                playPauseIntent
            )
            .addAction(R.drawable.ic_widget_next, getString(R.string.cd_next), nextIntent)

        if (largeIcon != null) {
            builder.setLargeIcon(largeIcon)
        }

        mediaSession?.let { session ->
            builder.setStyle(
                MediaStyleNotificationHelper.MediaStyle(session)
                    .setShowActionsInCompactView(0, 1, 2)
            )
        }

        return builder.build()
    }

    fun playTrack(track: TrackEntity, startPositionMs: Long = 0L, autoPlay: Boolean = true) {
        ensureForeground()
        PlaybackBridge.setCurrentTrack(track)
        val metadataBuilder = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
        runCatching {
            track.displayCoverPath?.let { path ->
                val f = File(path)
                if (f.exists()) metadataBuilder.setArtworkUri(Uri.fromFile(f))
            }
        }
        val item = MediaItem.Builder()
            .setUri(Uri.parse(track.uriString))
            .setMediaId(track.id.toString())
            .setMediaMetadata(metadataBuilder.build())
            .build()
        runCatching {
            player.setMediaItem(item, startPositionMs.coerceAtLeast(0L))
            player.prepare()
            player.playWhenReady = autoPlay
        }.onFailure { err ->
            val msg = err.localizedMessage ?: "Error al iniciar la pista"
            PlaybackBridge.postError("No se pudo abrir «${track.title}»: $msg")
            onPlaybackErrorCallback?.invoke(track.title, track.uriString, msg)
        }
        PlaybackBridge.setDuration(track.durationMs)
        PlaybackBridge.setPosition(startPositionMs)
        PlaybackBridge.setAudioSessionId(player.audioSessionId)
        updateMediaNotification()
        ResonanciaWidgetProvider.requestUpdate(this)
    }

    /** Self-contained queue advance so background & helmet intercom work even if UI is closed! */
    internal fun skipToNextInternal(manual: Boolean = true) {
        serviceScope.launch {
            val app = ResonanciaApp.instance
            val prefs = runCatching { app.settingsStore.getSnapshot() }.getOrNull()
            var q = PlaybackBridge.queueTrackIds.value.ifEmpty { prefs?.queueTrackIds.orEmpty() }
            if (q.isEmpty()) {
                val allIds = runCatching {
                    app.repository.getAllTracksOnce().filter { !it.isHidden }.map { it.id }
                }.getOrDefault(emptyList())
                q = allIds
            }
            if (q.isEmpty()) return@launch

            var nextIdx = PlaybackBridge.currentIndex.value + 1
            if (nextIdx >= q.size) {
                if (prefs?.shuffleEnabled == true) {
                    val curId = q.getOrNull(PlaybackBridge.currentIndex.value)
                    val reshuffled = q.filter { it != curId }.shuffled() + listOfNotNull(curId)
                    q = reshuffled
                    nextIdx = 0
                } else if (prefs?.repeatAllEnabled == true || manual) {
                    nextIdx = 0
                } else {
                    player.pause()
                    updateMediaNotification()
                    return@launch
                }
            }
            PlaybackBridge.setQueueState(q, nextIdx)
            val nextTrack = runCatching { app.repository.getTrackById(q[nextIdx]) }.getOrNull() ?: return@launch
            val startPos = if (nextTrack.durationMs >= TEN_MINUTES_MS && nextTrack.savedPositionMs in 5000L..(nextTrack.durationMs - 10_000L)) {
                nextTrack.savedPositionMs
            } else 0L
            playTrack(nextTrack, startPos, autoPlay = true)
            runCatching {
                app.repository.recordPlay(nextTrack.id)
                app.settingsStore.saveSession(q, nextTrack.id, nextIdx, startPos)
            }
            onTrackChangedCallback?.invoke(nextTrack, nextIdx)
        }
    }

    internal fun skipToPreviousInternal() {
        val pos = runCatching { player.currentPosition }.getOrDefault(0L)
        if (pos > 4000L) {
            seekTo(0L)
            return
        }
        serviceScope.launch {
            val app = ResonanciaApp.instance
            val prefs = runCatching { app.settingsStore.getSnapshot() }.getOrNull()
            val q = PlaybackBridge.queueTrackIds.value.ifEmpty { prefs?.queueTrackIds.orEmpty() }
            if (q.isEmpty()) return@launch
            val prevIdx = if (PlaybackBridge.currentIndex.value - 1 < 0) q.lastIndex else PlaybackBridge.currentIndex.value - 1
            PlaybackBridge.setQueueState(q, prevIdx)
            val prevTrack = runCatching { app.repository.getTrackById(q[prevIdx]) }.getOrNull() ?: return@launch
            playTrack(prevTrack, 0L, autoPlay = true)
            runCatching {
                app.repository.recordPlay(prevTrack.id)
                app.settingsStore.saveSession(q, prevTrack.id, prevIdx, 0L)
            }
            onTrackChangedCallback?.invoke(prevTrack, prevIdx)
        }
    }

    private suspend fun handleTrackEndedInService() {
        val ended = PlaybackBridge.currentTrack.value
        if (ended != null && ended.durationMs >= TEN_MINUTES_MS) {
            runCatching { ResonanciaApp.instance.repository.updateSavedPosition(ended.id, 0L) }
        }
        skipToNextInternal(manual = false)
    }

    fun togglePlayPause() {
        ensureForeground()
        if (player.isPlaying) {
            player.pause()
        } else {
            val track = PlaybackBridge.currentTrack.value
            if (player.mediaItemCount == 0 && track != null) {
                playTrack(track, PlaybackBridge.positionMs.value, autoPlay = true)
            } else {
                player.play()
            }
        }
        updateMediaNotification()
        ResonanciaWidgetProvider.requestUpdate(this)
    }

    fun pause() {
        player.pause()
        updateMediaNotification()
        ResonanciaWidgetProvider.requestUpdate(this)
    }

    fun seekTo(ms: Long) {
        val clamped = ms.coerceAtLeast(0L)
        player.seekTo(clamped)
        PlaybackBridge.setPosition(clamped)
    }

    fun setVolumeScale(volume: Float) {
        player.volume = volume.coerceIn(0.15f, 1.0f)
    }

    fun currentPositionMs(): Long = runCatching { player.currentPosition.coerceAtLeast(0L) }.getOrDefault(0L)
    fun currentDurationMs(): Long = runCatching { player.duration.coerceAtLeast(0L) }.getOrDefault(0L)
    fun isCurrentlyPlaying(): Boolean = runCatching { player.isPlaying }.getOrDefault(false)
    fun getAudioSessionId(): Int = runCatching { player.audioSessionId }.getOrDefault(-1)

    fun setSleepTimer(option: SleepTimerOption) {
        sleepJob?.cancel()
        if (option == SleepTimerOption.OFF) {
            PlaybackBridge.setSleepState(SleepTimerOption.OFF, 0L)
            return
        }
        if (option == SleepTimerOption.END_OF_TRACK) {
            PlaybackBridge.setSleepState(SleepTimerOption.END_OF_TRACK, 0L)
            return
        }
        val totalSec = (option.minutes ?: 0) * 60L
        PlaybackBridge.setSleepState(option, totalSec)
        sleepJob = serviceScope.launch {
            var rem = totalSec
            while (rem > 0) {
                delay(1000L)
                rem--
                PlaybackBridge.setSleepState(option, rem)
            }
            pause()
            PlaybackBridge.setSleepState(SleepTimerOption.OFF, 0L)
        }
    }

    fun cancelSleepTimer() {
        sleepJob?.cancel()
        PlaybackBridge.setSleepState(SleepTimerOption.OFF, 0L)
    }

    override fun onDestroy() {
        sleepJob?.cancel()
        serviceScope.cancel()
        if (PlaybackBridge.serviceRef === this) PlaybackBridge.serviceRef = null
        isForegroundStarted = false
        runCatching { mediaSession?.release() }
        runCatching { player.release() }
        super.onDestroy()
    }

    companion object {
        const val NOTIFICATION_ID = 4107
        const val TEN_MINUTES_MS = 10 * 60 * 1000L
        const val ACTION_PLAY_PAUSE = "com.example.resonancia.ACTION_PLAY_PAUSE"
        const val ACTION_NEXT = "com.example.resonancia.ACTION_NEXT"
        const val ACTION_PREV = "com.example.resonancia.ACTION_PREV"
        const val ACTION_UPDATE_WIDGET = "com.example.resonancia.ACTION_UPDATE_WIDGET"
        const val ACTION_STOP_SERVICE = "com.example.resonancia.ACTION_STOP_SERVICE"
    }
}
