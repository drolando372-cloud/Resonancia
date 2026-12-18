package com.example.playback

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.MainActivity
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

/**
 * Process-wide bridge exposing ExoPlayer state, sleep timer, and audio session ID
 * cleanly to both PlaybackService and the Compose UI layer.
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

    internal var serviceRef: PlaybackService? = null

    fun setPlaying(v: Boolean) { _isPlaying.value = v }
    fun setCurrentTrack(t: TrackEntity?) { _currentTrack.value = t }
    fun setPosition(ms: Long) { _positionMs.value = ms.coerceAtLeast(0L) }
    fun setDuration(ms: Long) { _durationMs.value = ms.coerceAtLeast(0L) }
    fun setAudioSessionId(id: Int) { _audioSessionId.value = id }
    fun setSleepState(opt: SleepTimerOption, remSec: Long) {
        _sleepOption.value = opt
        _sleepRemainingSec.value = remSec.coerceAtLeast(0L)
    }
    fun postError(msg: String?) { _playbackError.value = msg }

    fun togglePlayPause() = serviceRef?.togglePlayPause()
    fun playNext() = serviceRef?.onRequestNext?.invoke()
    fun playPrevious() = serviceRef?.onRequestPrevious?.invoke()
}

class PlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null
    private lateinit var player: ExoPlayer
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var sleepJob: Job? = null

    var onRequestNext: (() -> Unit)? = null
    var onRequestPrevious: (() -> Unit)? = null
    var onTrackEnded: (() -> Unit)? = null
    var onPlaybackErrorCallback: ((String, String, String) -> Unit)? = null

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val attrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        player = ExoPlayer.Builder(this)
            .setAudioAttributes(attrs, true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(pendingIntent)
            .build()

        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                PlaybackBridge.setPlaying(isPlaying)
                PlaybackBridge.setAudioSessionId(player.audioSessionId)
                ResonanciaWidgetProvider.requestUpdate(this@PlaybackService)
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                PlaybackBridge.setAudioSessionId(audioSessionId)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    PlaybackBridge.setDuration(player.duration.coerceAtLeast(0L))
                    PlaybackBridge.setAudioSessionId(player.audioSessionId)
                }
                if (playbackState == Player.STATE_ENDED) {
                    if (PlaybackBridge.sleepOption.value == SleepTimerOption.END_OF_TRACK) {
                        player.pause()
                        cancelSleepTimer()
                    } else {
                        onTrackEnded?.invoke()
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
                    delay(800)
                    onRequestNext?.invoke()
                }
            }
        })

        PlaybackBridge.serviceRef = this
        PlaybackBridge.setAudioSessionId(player.audioSessionId)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> togglePlayPause()
            ACTION_NEXT -> onRequestNext?.invoke()
            ACTION_PREV -> onRequestPrevious?.invoke()
        }
        return super.onStartCommand(intent, flags, startId)
    }

    fun playTrack(track: TrackEntity, startPositionMs: Long = 0L, autoPlay: Boolean = true) {
        PlaybackBridge.setCurrentTrack(track)
        val metadataBuilder = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
        track.displayCoverPath?.let { path ->
            metadataBuilder.setArtworkUri(Uri.fromFile(java.io.File(path)))
        }
        val item = MediaItem.Builder()
            .setUri(Uri.parse(track.uriString))
            .setMediaId(track.id.toString())
            .setMediaMetadata(metadataBuilder.build())
            .build()
        player.setMediaItem(item, startPositionMs.coerceAtLeast(0L))
        player.prepare()
        player.playWhenReady = autoPlay
        PlaybackBridge.setDuration(track.durationMs)
        PlaybackBridge.setPosition(startPositionMs)
        PlaybackBridge.setAudioSessionId(player.audioSessionId)
        ResonanciaWidgetProvider.requestUpdate(this)
    }

    fun togglePlayPause() {
        if (player.isPlaying) player.pause() else player.play()
        ResonanciaWidgetProvider.requestUpdate(this)
    }

    fun pause() {
        player.pause()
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

    fun currentPositionMs(): Long = player.currentPosition.coerceAtLeast(0L)
    fun currentDurationMs(): Long = player.duration.coerceAtLeast(0L)
    fun isCurrentlyPlaying(): Boolean = player.isPlaying
    fun getAudioSessionId(): Int = player.audioSessionId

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
        mediaSession?.release()
        player.release()
        super.onDestroy()
    }

    companion object {
        const val ACTION_PLAY_PAUSE = "com.example.resonancia.ACTION_PLAY_PAUSE"
        const val ACTION_NEXT = "com.example.resonancia.ACTION_NEXT"
        const val ACTION_PREV = "com.example.resonancia.ACTION_PREV"
        const val ACTION_UPDATE_WIDGET = "com.example.resonancia.ACTION_UPDATE_WIDGET"
    }
}
