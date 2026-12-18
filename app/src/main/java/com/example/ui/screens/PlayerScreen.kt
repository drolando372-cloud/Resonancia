package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.EqualizerState
import com.example.audio.LyricLine
import com.example.audio.TechnicalAudioInfo
import com.example.audio.VisualizerSnapshot
import com.example.data.EqProfileEntity
import com.example.data.NormalizationEntity
import com.example.data.SleepTimerOption
import com.example.data.TrackEntity
import com.example.ui.PlayerTab
import com.example.ui.components.AlbumArtwork
import com.example.ui.components.formatDuration
import com.example.ui.theme.LocalResonanciaTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun PlayerScreen(
    track: TrackEntity?,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    shuffleEnabled: Boolean,
    repeatAllEnabled: Boolean,
    sleepOption: SleepTimerOption,
    sleepRemainingSec: Long,
    activeTab: PlayerTab,
    visualizer: VisualizerSnapshot,
    lyricLines: List<LyricLine>,
    rawLyrics: String,
    eqState: EqualizerState,
    customProfiles: List<EqProfileEntity>,
    perSongEqEnabled: Boolean,
    normalizationEnabled: Boolean,
    currentNormalization: NormalizationEntity?,
    isAnalyzingNorm: Boolean,
    techInfo: TechnicalAudioInfo?,
    onBack: () -> Unit,
    onSelectTab: (PlayerTab) -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenTrackMenu: () -> Unit,
    onRequestVisualizerPermission: () -> Unit,
    onSaveLyrics: (String) -> Unit,
    onImportLrc: () -> Unit,
    onToggleEq: (Boolean) -> Unit,
    onBandChange: (Int, Int) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onApplyPreset: (com.example.audio.EqPreset) -> Unit,
    onApplyProfile: (EqProfileEntity) -> Unit,
    onSaveProfile: (String) -> Unit,
    onDeleteProfile: (Long) -> Unit,
    onTogglePerSongEq: (Boolean) -> Unit,
    onToggleNormalization: (Boolean) -> Unit,
    onAnalyzeNormalization: () -> Unit
) {
    BackHandler(onBack = onBack)
    val theme = LocalResonanciaTheme.current
    val resolvedDuration = durationMs.takeIf { it > 0L } ?: (track?.durationMs ?: 1L)
    var draggingSeek by remember { mutableStateOf(false) }
    var dragPosition by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        // Top header: back, 3 tabs (Disco / Letra / Lab), timer & options
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("player_back")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = theme.onBg)
            }

            // Segmented tab switcher: Disco / Letra / Lab
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = theme.surface,
                border = BorderStroke(1.dp, theme.borderColor)
            ) {
                Row(modifier = Modifier.padding(3.dp)) {
                    PlayerTab.entries.forEach { tab ->
                        val selected = tab == activeTab
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (selected) theme.primary else Color.Transparent)
                                .clickable { onSelectTab(tab) }
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .testTag("player_tab_${tab.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else theme.onBg,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onOpenSleepTimer, modifier = Modifier.testTag("player_sleep_btn")) {
                    Icon(
                        Icons.Rounded.Bedtime,
                        contentDescription = stringResource(R.string.cd_sleep_timer),
                        tint = if (sleepOption != SleepTimerOption.OFF) theme.primary else theme.onMuted
                    )
                }
                if (track != null) {
                    IconButton(onClick = onOpenTrackMenu) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.cd_more_options), tint = theme.onBg)
                    }
                }
            }
        }

        // Sleep timer chip indicator
        if (sleepOption != SleepTimerOption.OFF) {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = theme.primary.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, theme.primary.copy(alpha = 0.5f))
                ) {
                    val label = if (sleepOption == SleepTimerOption.END_OF_TRACK) {
                        "Pausa al terminar la canción"
                    } else {
                        "Temporizador: ${formatDuration(sleepRemainingSec * 1000L)}"
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Main content switching cleanly between Disco, Letra, and Lab
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AnimatedContent(
                targetState = activeTab,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                label = "player_tab_switch"
            ) { tab ->
                when (tab) {
                    PlayerTab.DISC -> VinylDiscView(
                        track = track,
                        isPlaying = isPlaying,
                        visualizer = visualizer,
                        onSwipeLeft = onNext,
                        onSwipeRight = onPrevious,
                        onRequestVisualizerPermission = onRequestVisualizerPermission
                    )
                    PlayerTab.LYRICS -> LyricsView(
                        trackTitle = track?.title ?: "",
                        lines = lyricLines,
                        rawText = rawLyrics,
                        positionMs = positionMs,
                        onSeek = onSeek,
                        onSaveLyrics = onSaveLyrics,
                        onImportLrc = onImportLrc
                    )
                    PlayerTab.LAB -> AudioLabContent(
                        eqState = eqState,
                        customProfiles = customProfiles,
                        perSongEqEnabled = perSongEqEnabled,
                        hasActiveTrack = track != null,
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
        }

        // Track title, artist, favorite & transport controls
        if (activeTab == PlayerTab.DISC || activeTab == PlayerTab.LYRICS) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track?.title ?: stringResource(R.string.no_track_playing),
                            style = MaterialTheme.typography.headlineMedium,
                            color = theme.onBg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track?.artist ?: theme.displayName,
                            style = MaterialTheme.typography.bodyLarge,
                            color = theme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (track != null) {
                        IconButton(onClick = onToggleFavorite, modifier = Modifier.testTag("player_fav_btn")) {
                            Icon(
                                if (track.isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = stringResource(R.string.cd_favorite),
                                tint = if (track.isFavorite) theme.primary else theme.onMuted
                            )
                        }
                    }
                }

                // Seek slider
                val displayPos = if (draggingSeek) dragPosition else positionMs.toFloat().coerceIn(0f, resolvedDuration.toFloat())
                Slider(
                    value = displayPos,
                    onValueChange = {
                        draggingSeek = true
                        dragPosition = it
                    },
                    onValueChangeFinished = {
                        onSeek(dragPosition.toLong())
                        draggingSeek = false
                    },
                    valueRange = 0f..resolvedDuration.toFloat().coerceAtLeast(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = theme.primary,
                        activeTrackColor = theme.primary,
                        inactiveTrackColor = theme.borderColor.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("player_seek_slider")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(formatDuration(displayPos.toLong()), style = MaterialTheme.typography.labelSmall, color = theme.onMuted)
                    Text(formatDuration(resolvedDuration), style = MaterialTheme.typography.labelSmall, color = theme.onMuted)
                }

                Spacer(Modifier.height(6.dp))

                // Main transport row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    IconButton(onClick = onToggleShuffle, modifier = Modifier.testTag("player_shuffle")) {
                        Icon(
                            Icons.Rounded.Shuffle,
                            contentDescription = stringResource(R.string.cd_shuffle),
                            tint = if (shuffleEnabled) theme.primary else theme.onMuted
                        )
                    }
                    IconButton(onClick = onPrevious, modifier = Modifier.size(52.dp).testTag("player_prev")) {
                        Icon(
                            Icons.Rounded.SkipPrevious,
                            contentDescription = stringResource(R.string.cd_previous),
                            tint = theme.onBg,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = theme.primary,
                        border = BorderStroke(2.dp, theme.secondary.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .size(68.dp)
                            .clickable(onClick = onTogglePlayPause)
                            .testTag("player_play_pause")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) stringResource(R.string.cd_pause) else stringResource(R.string.cd_play),
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }
                    IconButton(onClick = onNext, modifier = Modifier.size(52.dp).testTag("player_next")) {
                        Icon(
                            Icons.Rounded.SkipNext,
                            contentDescription = stringResource(R.string.cd_next),
                            tint = theme.onBg,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    IconButton(onClick = onToggleRepeat, modifier = Modifier.testTag("player_repeat")) {
                        Icon(
                            Icons.Rounded.Repeat,
                            contentDescription = stringResource(R.string.cd_repeat),
                            tint = if (repeatAllEnabled) theme.primary else theme.onMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VinylDiscView(
    track: TrackEntity?,
    isPlaying: Boolean,
    visualizer: VisualizerSnapshot,
    onSwipeLeft: () -> Unit,
    onSwipeRight: () -> Unit,
    onRequestVisualizerPermission: () -> Unit
) {
    val theme = LocalResonanciaTheme.current
    val infinite = rememberInfiniteTransition(label = "vinyl_spin")
    val spinAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "disc_rotation"
    )
    val ambientWave by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ambient_wave"
    )
    val armAngle by animateFloatAsState(
        targetValue = if (isPlaying) 22f else 0f,
        animationSpec = spring(stiffness = 120f),
        label = "tonearm_angle"
    )
    var accumulatedDrag by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { accumulatedDrag = 0f },
                    onDragEnd = {
                        if (accumulatedDrag < -90f) onSwipeLeft()
                        else if (accumulatedDrag > 90f) onSwipeRight()
                        accumulatedDrag = 0f
                    },
                    onHorizontalDrag = { _, dragAmount -> accumulatedDrag += dragAmount }
                )
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        ThemeVisualizerDeck(
            track = track,
            isPlaying = isPlaying,
            visualizer = visualizer
        )

        Spacer(Modifier.height(10.dp))

        // Live FFT status / permission prompt pill
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = theme.surface,
            border = BorderStroke(1.dp, if (visualizer.isLiveCapture) theme.primary else theme.borderColor),
            modifier = Modifier
                .clickable(onClick = onRequestVisualizerPermission)
                .testTag("visualizer_status_chip")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    Icons.Outlined.GraphicEq,
                    contentDescription = null,
                    tint = if (visualizer.isLiveCapture) theme.primary else theme.onMuted,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = if (visualizer.isLiveCapture) {
                        "FFT activo · G ${(visualizer.bass * 100).toInt()}  M ${(visualizer.mid * 100).toInt()}  A ${(visualizer.treble * 100).toInt()}"
                    } else {
                        "Pulsa para activar onda sonora FFT real"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (visualizer.isLiveCapture) theme.primary else theme.onMuted,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
