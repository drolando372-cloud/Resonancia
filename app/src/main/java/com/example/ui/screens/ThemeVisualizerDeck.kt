package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.VisualizerSnapshot
import com.example.data.TrackEntity
import com.example.ui.components.AlbumArtwork
import com.example.ui.theme.LocalResonanciaTheme
import com.example.ui.theme.ResonanciaThemeId
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders 9 completely distinct, audio-reactive soundwave/hardware animations—one bespoke
 * visual identity for each Resonancia theme instead of a single generic spinning disc.
 */
@Composable
fun ThemeVisualizerDeck(
    track: TrackEntity?,
    isPlaying: Boolean,
    visualizer: VisualizerSnapshot,
    modifier: Modifier = Modifier
) {
    val theme = LocalResonanciaTheme.current
    val infinite = rememberInfiniteTransition(label = "theme_deck_anim")
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "deck_spin"
    )
    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "deck_wave"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart),
        label = "deck_pulse"
    )

    val energy = if (visualizer.isLiveCapture) {
        visualizer.rms.coerceIn(0.08f, 1f)
    } else if (isPlaying) {
        (0.32f + 0.40f * (sin(wavePhase) * 0.5f + 0.5f))
    } else 0.08f

    fun bandAt(i: Int, total: Int): Float {
        return if (visualizer.isLiveCapture && visualizer.bands.isNotEmpty()) {
            val idx = (i * visualizer.bands.size / total).coerceIn(0, visualizer.bands.lastIndex)
            visualizer.bands[idx].coerceIn(0.06f, 1f)
        } else if (isPlaying) {
            val w1 = sin(i * 0.65f + wavePhase * 1.4f) * 0.5f + 0.5f
            val w2 = sin(i * 1.25f - wavePhase * 2.1f) * 0.5f + 0.5f
            (0.14f + (w1 * 0.6f + w2 * 0.4f) * 0.72f)
        } else 0.07f
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .aspectRatio(1.04f),
        contentAlignment = Alignment.Center
    ) {
        val coverSize = maxWidth * 0.30f

        when (theme) {
            ResonanciaThemeId.TERMINAL_SOVIETICA -> {
                // Red RF radio antenna tower emitting concentric pulses + oscilloscope wave + signal bars
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawSovietDeck(wavePhase, pulse, energy, isPlaying, theme) { i, n -> bandAt(i, n) }
                }
                Box(
                    modifier = Modifier.align(Alignment.TopStart).padding(12.dp)
                ) {
                    AlbumArtwork(track?.displayCoverPath, stringResource(R.string.cd_vinyl_disc), 58.dp, cornerRadius = 6.dp)
                }
            }

            ResonanciaThemeId.MATRIX_DIGITAL -> {
                // Concentric digital rings + glowing segmented green waterfall spectrum
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawMatrixDeck(spin, wavePhase, energy, isPlaying, theme) { i, n -> bandAt(i, n) }
                }
                Box(
                    modifier = Modifier
                        .size(coverSize)
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.5.dp, theme.primary, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    AlbumArtwork(track?.displayCoverPath, stringResource(R.string.cd_vinyl_disc), coverSize, cornerRadius = 8.dp)
                }
            }

            ResonanciaThemeId.RADAR_NAVAL -> {
                // Rotating naval radar sweep + concentric sonar rings + pulsing echoes
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawNavalRadarDeck(spin, pulse, energy, isPlaying, theme) { i, n -> bandAt(i, n) }
                }
                Box(
                    modifier = Modifier
                        .size(coverSize * 0.85f)
                        .clip(CircleShape)
                        .border(2.dp, theme.primary.copy(alpha = 0.85f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    AlbumArtwork(track?.displayCoverPath, stringResource(R.string.cd_vinyl_disc), coverSize * 0.85f, cornerRadius = 200.dp)
                }
            }

            ResonanciaThemeId.INDUSTRIAL_CRT -> {
                // Retro blue CRT oscilloscope screen with wireframe peaks + live waveform + LED meters
                Surface(
                    modifier = Modifier.fillMaxSize().padding(4.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = theme.bgPrimary.copy(alpha = 0.88f),
                    border = BorderStroke(2.dp, theme.primary.copy(alpha = 0.8f))
                ) {
                    Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AlbumArtwork(track?.displayCoverPath, stringResource(R.string.cd_vinyl_disc), 54.dp, cornerRadius = 6.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("OSC-CRT // CH-01", style = MaterialTheme.typography.labelSmall, color = theme.primary)
                                Text(
                                    track?.title ?: "SIN SEÑAL",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = theme.onBg,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Canvas(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            drawIndustrialCrtDeck(wavePhase, energy, isPlaying, theme) { i, n -> bandAt(i, n) }
                        }
                    }
                }
            }

            ResonanciaThemeId.COMANDO_AMBAR -> {
                // Orbital amber planet with satellite sweeping around + telemetry wave arc
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawAmberCommandDeck(spin, wavePhase, energy, isPlaying, theme) { i, n -> bandAt(i, n) }
                }
                Box(
                    modifier = Modifier
                        .size(coverSize * 0.92f)
                        .clip(CircleShape)
                        .border(2.dp, theme.primary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    AlbumArtwork(track?.displayCoverPath, stringResource(R.string.cd_vinyl_disc), coverSize * 0.92f, cornerRadius = 200.dp)
                }
            }

            ResonanciaThemeId.ANALOGICO_VINTAGE -> {
                // Authentic Hi-Fi cassette deck with twin spinning reels, label, and dual VU needles!
                Surface(
                    modifier = Modifier.fillMaxSize().padding(vertical = 10.dp, horizontal = 4.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = theme.surfaceElevated,
                    border = BorderStroke(2.dp, theme.secondary.copy(alpha = 0.7f))
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(14.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Cassette top paper label
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = theme.primary.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, theme.primary.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AlbumArtwork(track?.displayCoverPath, stringResource(R.string.cd_vinyl_disc), 44.dp, cornerRadius = 6.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("CASSETTE TYPE II · CrO2", style = MaterialTheme.typography.labelSmall, color = theme.primary)
                                    Text(
                                        track?.title ?: "Lado A",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = theme.onBg,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // Twin spinning tape reels
                        Canvas(modifier = Modifier.fillMaxWidth().height(106.dp)) {
                            drawVintageReels(spin, isPlaying, energy, theme)
                        }

                        // Dual analog VU meters with bouncing needles
                        Canvas(modifier = Modifier.fillMaxWidth().height(64.dp)) {
                            val leftLevel = if (visualizer.isLiveCapture) visualizer.bass.coerceIn(0.08f, 1f) else energy
                            val rightLevel = if (visualizer.isLiveCapture) visualizer.mid.coerceIn(0.08f, 1f) else (energy * 0.92f).coerceIn(0.06f, 1f)
                            drawAnalogVuMeters(leftLevel, rightLevel, theme)
                        }
                    }
                }
            }

            ResonanciaThemeId.AURORA_BOREAL -> {
                // Flowing luminous turquoise & violet aurora ribbons orbiting the glowing cover
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawAuroraDeck(wavePhase, energy, isPlaying, theme) { i, n -> bandAt(i, n) }
                }
                Box(
                    modifier = Modifier
                        .size(coverSize * 1.15f)
                        .clip(CircleShape)
                        .border(2.dp, theme.primary.copy(alpha = 0.8f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    AlbumArtwork(track?.displayCoverPath, stringResource(R.string.cd_vinyl_disc), coverSize * 1.15f, cornerRadius = 200.dp)
                }
            }

            ResonanciaThemeId.SINTETIZADOR_80S -> {
                // Retro sliced synthwave sun + horizon + scrolling neon grid + mirrored bars
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawSynthwaveDeck(wavePhase, pulse, energy, isPlaying, theme) { i, n -> bandAt(i, n) }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 18.dp)
                        .size(coverSize * 0.92f)
                        .clip(CircleShape)
                        .border(2.dp, theme.primary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    AlbumArtwork(track?.displayCoverPath, stringResource(R.string.cd_vinyl_disc), coverSize * 0.92f, cornerRadius = 200.dp)
                }
            }

            ResonanciaThemeId.ESPECTRO_MONO -> {
                // Stark minimalist mirrored spectrum bars above & below a crisp hairline
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    AlbumArtwork(
                        track?.displayCoverPath,
                        stringResource(R.string.cd_vinyl_disc),
                        coverSize * 1.15f,
                        cornerRadius = 12.dp
                    )
                    Spacer(Modifier.height(14.dp))
                    Canvas(modifier = Modifier.fillMaxWidth().height(120.dp)) {
                        drawMonoMirrorDeck(energy, theme) { i, n -> bandAt(i, n) }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawSovietDeck(
    phase: Float,
    pulse: Float,
    energy: Float,
    isPlaying: Boolean,
    t: ResonanciaThemeId,
    bandAt: (Int, Int) -> Float
) {
    val cx = size.width * 0.52f
    val tx = cx
    val tipY = size.height * 0.16f
    val baseY = size.height * 0.62f

    // Concentric red RF broadcast pulses radiating from antenna tip
    for (r in 0..4) {
        val p = (pulse + r * 0.2f) % 1f
        val rad = 18f + p * (size.minDimension * 0.44f) * (0.7f + energy * 0.4f)
        drawCircle(
            color = t.primary.copy(alpha = (1f - p) * (if (isPlaying) 0.65f else 0.25f)),
            radius = rad,
            center = Offset(tx, tipY),
            style = Stroke(width = 3.dp.toPx())
        )
    }

    // Antenna lattice tower
    val towerColor = t.primary.copy(alpha = 0.85f)
    drawLine(towerColor, Offset(tx, tipY), Offset(tx - 46.dp.toPx(), baseY), 3.dp.toPx())
    drawLine(towerColor, Offset(tx, tipY), Offset(tx + 46.dp.toPx(), baseY), 3.dp.toPx())
    drawLine(t.secondary, Offset(tx, tipY), Offset(tx, baseY), 2.dp.toPx())
    for (k in 1..5) {
        val f = k / 6f
        val y = tipY + (baseY - tipY) * f
        val hw = 46.dp.toPx() * f
        drawLine(towerColor.copy(alpha = 0.65f), Offset(tx - hw, y), Offset(tx + hw, y), 1.5.dp.toPx())
    }
    drawCircle(t.primary, radius = 9.dp.toPx() * (0.85f + energy * 0.4f), center = Offset(tx, tipY))

    // Live RF oscilloscope wave across lower third
    val waveY = size.height * 0.72f
    val path = Path()
    val pts = 56
    for (i in 0..pts) {
        val x = size.width * (i.toFloat() / pts)
        val amp = bandAt(i, pts) * 28.dp.toPx()
        val y = waveY + sin(i * 0.45f + phase * 2f) * amp
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(path, t.primary, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))

    // Industrial block signal meters at bottom
    val bars = 20
    val gap = 4.dp.toPx()
    val bw = (size.width - gap * (bars + 1)) / bars
    val floorY = size.height * 0.96f
    for (i in 0 until bars) {
        val h = bandAt(i, bars) * size.height * 0.14f
        drawRect(
            color = if (i % 4 == 0) t.secondary else t.primary,
            topLeft = Offset(gap + i * (bw + gap), floorY - h),
            size = Size(bw, h)
        )
    }
}

private fun DrawScope.drawMatrixDeck(
    spin: Float,
    phase: Float,
    energy: Float,
    isPlaying: Boolean,
    t: ResonanciaThemeId,
    bandAt: (Int, Int) -> Float
) {
    val c = Offset(size.width / 2f, size.height / 2f)
    val maxR = size.minDimension * 0.47f

    // Rotating segmented digital data rings
    for (ring in 0..2) {
        val r = maxR * (0.58f + ring * 0.18f)
        val segs = 16 + ring * 8
        val dir = if (ring % 2 == 0) 1f else -1f
        rotate(degrees = if (isPlaying) spin * dir * (0.4f + ring * 0.25f) else 0f, pivot = c) {
            for (s in 0 until segs) {
                val amp = bandAt(s, segs)
                if (amp > 0.22f || s % 3 == 0) {
                    val startA = s * (360f / segs)
                    val sweepA = (360f / segs) * 0.62f
                    drawArc(
                        color = if (s % 4 == 0) t.secondary.copy(alpha = 0.75f) else t.primary.copy(alpha = 0.35f + amp * 0.5f),
                        startAngle = startA,
                        sweepAngle = sweepA,
                        useCenter = false,
                        topLeft = Offset(c.x - r, c.y - r),
                        size = Size(r * 2, r * 2),
                        style = Stroke(width = (3f + amp * 6f).dp.toPx() * 0.65f, cap = StrokeCap.Butt)
                    )
                }
            }
        }
    }

    // Bottom mirrored digital bar matrix
    val cols = 22
    val gap = 4.dp.toPx()
    val colW = (size.width - gap * (cols + 1)) / cols
    for (i in 0 until cols) {
        val steps = (bandAt(i, cols) * 8).toInt().coerceAtLeast(1)
        for (k in 0 until steps) {
            val y = size.height - 6.dp.toPx() - k * 8.dp.toPx()
            drawRect(
                color = if (k == steps - 1) t.secondary else t.primary.copy(alpha = 0.3f + k * 0.08f),
                topLeft = Offset(gap + i * (colW + gap), y - 5.dp.toPx()),
                size = Size(colW, 5.dp.toPx())
            )
        }
    }
}

private fun DrawScope.drawNavalRadarDeck(
    spin: Float,
    pulse: Float,
    energy: Float,
    isPlaying: Boolean,
    t: ResonanciaThemeId,
    bandAt: (Int, Int) -> Float
) {
    val c = Offset(size.width / 2f, size.height / 2f)
    val maxR = size.minDimension * 0.46f

    // Range rings & crosshairs
    for (i in 1..4) {
        drawCircle(t.primary.copy(alpha = 0.24f), maxR * (i / 4f), c, style = Stroke(1.5.dp.toPx()))
    }
    drawLine(t.primary.copy(alpha = 0.22f), Offset(c.x - maxR, c.y), Offset(c.x + maxR, c.y), 1.dp.toPx())
    drawLine(t.primary.copy(alpha = 0.22f), Offset(c.x, c.y - maxR), Offset(c.x, c.y + maxR), 1.dp.toPx())

    // Sweeping radar beam
    rotate(degrees = if (isPlaying) spin else 25f, pivot = c) {
        drawArc(
            brush = Brush.sweepGradient(
                0f to Color.Transparent,
                0.76f to Color.Transparent,
                1f to t.primary.copy(alpha = 0.48f + energy * 0.25f),
                center = c
            ),
            startAngle = -68f,
            sweepAngle = 68f,
            useCenter = true,
            topLeft = Offset(c.x - maxR, c.y - maxR),
            size = Size(maxR * 2, maxR * 2)
        )
        drawLine(t.primary, c, Offset(c.x + maxR, c.y), 2.5.dp.toPx(), cap = StrokeCap.Round)
    }

    // Sonar echo pulse ring
    drawCircle(
        color = t.secondary.copy(alpha = (1f - pulse) * (0.45f + energy * 0.3f)),
        radius = pulse * maxR,
        center = c,
        style = Stroke(2.dp.toPx())
    )

    // Audio-reactive sonar blips around perimeter
    val blips = 16
    for (i in 0 until blips) {
        val a = (i * 2f * PI / blips).toFloat()
        val amp = bandAt(i, blips)
        val br = maxR * (0.42f + amp * 0.54f)
        val pt = Offset(c.x + cos(a) * br, c.y + sin(a) * br)
        drawCircle(t.primary.copy(alpha = 0.45f + amp * 0.55f), radius = (3f + amp * 4f).dp.toPx(), center = pt)
    }
}

private fun DrawScope.drawIndustrialCrtDeck(
    phase: Float,
    energy: Float,
    isPlaying: Boolean,
    t: ResonanciaThemeId,
    bandAt: (Int, Int) -> Float
) {
    val gridColor = t.primary.copy(alpha = 0.14f)
    for (i in 0..8) {
        val x = size.width * (i / 8f)
        drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), 1f)
    }
    for (j in 0..5) {
        val y = size.height * (j / 5f)
        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), 1f)
    }

    // Wireframe digital mountain waveform
    val midY = size.height * 0.44f
    val path = Path()
    val pts = 40
    for (i in 0..pts) {
        val x = size.width * (i.toFloat() / pts)
        val amp = bandAt(i, pts) * size.height * 0.32f
        val y = midY - amp * (0.7f + 0.3f * sin(i * 0.4f + phase))
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(path, t.primary, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))

    // Secondary phosphor waveform trace
    val trace2 = Path()
    for (i in 0..pts) {
        val x = size.width * (i.toFloat() / pts)
        val amp = if (isPlaying) bandAt(pts - i, pts) * 26.dp.toPx() else 2.dp.toPx()
        val y = midY + sin(i * 0.55f - phase * 1.8f) * amp
        if (i == 0) trace2.moveTo(x, y) else trace2.lineTo(x, y)
    }
    drawPath(trace2, t.secondary.copy(alpha = 0.78f), style = Stroke(2.dp.toPx()))

    // Segmented LED spectrum blocks at bottom
    val cols = 18
    val gap = 4.dp.toPx()
    val bw = (size.width - gap * (cols + 1)) / cols
    for (i in 0 until cols) {
        val h = bandAt(i, cols) * size.height * 0.36f
        drawRoundRect(
            color = t.primary.copy(alpha = 0.85f),
            topLeft = Offset(gap + i * (bw + gap), size.height - h),
            size = Size(bw, h),
            cornerRadius = CornerRadius(3f, 3f)
        )
    }
}

private fun DrawScope.drawAmberCommandDeck(
    spin: Float,
    phase: Float,
    energy: Float,
    isPlaying: Boolean,
    t: ResonanciaThemeId,
    bandAt: (Int, Int) -> Float
) {
    val c = Offset(size.width / 2f, size.height / 2f)
    val planetR = size.minDimension * 0.32f

    // Wireframe telemetry planet
    drawCircle(t.primary.copy(alpha = 0.28f), planetR, c, style = Stroke(2.dp.toPx()))
    for (k in 1..2) {
        drawOval(
            color = t.primary.copy(alpha = 0.16f),
            topLeft = Offset(c.x - planetR, c.y - planetR * 0.35f * k),
            size = Size(planetR * 2, planetR * 0.7f * k),
            style = Stroke(1.2.dp.toPx())
        )
    }

    // Orbit ring & moving satellite
    val orbitW = size.minDimension * 0.90f
    val orbitH = size.minDimension * 0.34f
    rotate(degrees = -18f, pivot = c) {
        drawOval(
            color = t.secondary.copy(alpha = 0.5f),
            topLeft = Offset(c.x - orbitW / 2f, c.y - orbitH / 2f),
            size = Size(orbitW, orbitH),
            style = Stroke(1.8.dp.toPx())
        )
        val a = (if (isPlaying) spin else 40f) * PI.toFloat() / 180f
        val sx = c.x + cos(a) * (orbitW / 2f)
        val sy = c.y + sin(a) * (orbitH / 2f)
        drawCircle(t.secondary, 7.dp.toPx() + energy * 4.dp.toPx(), Offset(sx, sy))
        drawCircle(t.primary.copy(alpha = 0.45f), 16.dp.toPx(), Offset(sx, sy), style = Stroke(1.5.dp.toPx()))
    }

    // Telemetry equalizer arc across bottom
    val bars = 24
    val startAngle = 25f
    val sweep = 130f
    val arcR = size.minDimension * 0.41f
    for (i in 0 until bars) {
        val aDeg = startAngle + i * (sweep / bars)
        val aRad = aDeg * PI.toFloat() / 180f
        val len = bandAt(i, bars) * 26.dp.toPx()
        val p1 = Offset(c.x + cos(aRad) * arcR, c.y + sin(aRad) * arcR)
        val p2 = Offset(c.x + cos(aRad) * (arcR + len), c.y + sin(aRad) * (arcR + len))
        drawLine(t.primary, p1, p2, 4.dp.toPx(), cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawVintageReels(
    spin: Float,
    isPlaying: Boolean,
    energy: Float,
    t: ResonanciaThemeId
) {
    val windowColor = Color(0xFF261A13)
    drawRoundRect(
        color = windowColor,
        topLeft = Offset(0f, 0f),
        size = size,
        cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
    )
    drawRoundRect(
        color = t.secondary.copy(alpha = 0.65f),
        topLeft = Offset(0f, 0f),
        size = size,
        cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
        style = Stroke(2.dp.toPx())
    )

    val left = Offset(size.width * 0.27f, size.height * 0.5f)
    val right = Offset(size.width * 0.73f, size.height * 0.5f)
    val reelR = size.minDimension * 0.36f

    // Tape strip connecting both reels
    drawLine(
        color = Color(0xFF5A3724),
        start = Offset(left.x, left.y + reelR * 0.72f),
        end = Offset(right.x, right.y + reelR * 0.72f),
        strokeWidth = 5.dp.toPx()
    )

    // Magnetic spool + spinning teeth
    listOf(left, right).forEach { center ->
        drawCircle(Color(0xFF42281A), reelR * 1.15f, center)
        drawCircle(t.bgPrimary, reelR * 0.66f, center)
        rotate(degrees = if (isPlaying) spin else 12f, pivot = center) {
            for (k in 0 until 6) {
                val a = k * (PI.toFloat() / 3f)
                val p1 = Offset(center.x + cos(a) * reelR * 0.24f, center.y + sin(a) * reelR * 0.24f)
                val p2 = Offset(center.x + cos(a) * reelR * 0.58f, center.y + sin(a) * reelR * 0.58f)
                drawLine(Color(0xFF2B1D14), p1, p2, 3.5.dp.toPx(), cap = StrokeCap.Round)
            }
        }
        drawCircle(t.primary, reelR * 0.18f, center)
    }

    // Center subtle tape progress window glow
    val midRectW = size.width * 0.22f
    drawRoundRect(
        color = t.primary.copy(alpha = 0.22f + energy * 0.22f),
        topLeft = Offset(size.width / 2f - midRectW / 2f, size.height * 0.34f),
        size = Size(midRectW, size.height * 0.32f),
        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
    )
}

private fun DrawScope.drawAnalogVuMeters(leftLevel: Float, rightLevel: Float, t: ResonanciaThemeId) {
    val gap = 12.dp.toPx()
    val w = (size.width - gap) / 2f
    listOf(0f to leftLevel, (w + gap) to rightLevel).forEach { (startX, lvl) ->
        drawRoundRect(
            color = Color(0xFFFFF8EC),
            topLeft = Offset(startX, 0f),
            size = Size(w, size.height),
            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
        )
        drawRoundRect(
            color = t.secondary.copy(alpha = 0.55f),
            topLeft = Offset(startX, 0f),
            size = Size(w, size.height),
            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
            style = Stroke(1.5.dp.toPx())
        )
        // Scale arc
        val pivot = Offset(startX + w / 2f, size.height * 0.90f)
        val r = size.height * 0.68f
        drawArc(
            color = t.secondary.copy(alpha = 0.45f),
            startAngle = 205f,
            sweepAngle = 95f,
            useCenter = false,
            topLeft = Offset(pivot.x - r, pivot.y - r),
            size = Size(r * 2, r * 2),
            style = Stroke(2.dp.toPx())
        )
        drawArc(
            color = t.primary,
            startAngle = 300f,
            sweepAngle = 35f,
            useCenter = false,
            topLeft = Offset(pivot.x - r, pivot.y - r),
            size = Size(r * 2, r * 2),
            style = Stroke(2.5.dp.toPx())
        )
        // Needle angle based on real level
        val angleDeg = 205f + lvl.coerceIn(0f, 1f) * 128f
        val angleRad = angleDeg * PI.toFloat() / 180f
        drawLine(
            color = t.primary,
            start = pivot,
            end = Offset(pivot.x + cos(angleRad) * r, pivot.y + sin(angleRad) * r),
            strokeWidth = 2.5.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawCircle(t.secondary, 4.dp.toPx(), pivot)
    }
}

private fun DrawScope.drawAuroraDeck(
    phase: Float,
    energy: Float,
    isPlaying: Boolean,
    t: ResonanciaThemeId,
    bandAt: (Int, Int) -> Float
) {
    val c = Offset(size.width / 2f, size.height / 2f)
    val baseR = size.minDimension * 0.30f

    // Organic flowing luminous aurora wave rings around center cover
    for (layer in 0..3) {
        val path = Path()
        val steps = 64
        for (i in 0..steps) {
            val theta = i * (2f * PI / steps).toFloat()
            val band = bandAt(i, steps)
            val ripple = sin(theta * (3f + layer) + phase * (if (layer % 2 == 0) 1f else -1f)) *
                (8f + layer * 4f + band * 24f).dp.toPx() * (if (isPlaying) 1f else 0.3f)
            val r = baseR + (layer * 11f).dp.toPx() + ripple
            val x = c.x + cos(theta) * r
            val y = c.y + sin(theta) * r
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        val col = if (layer % 2 == 0) t.primary else t.secondary
        drawPath(path, col.copy(alpha = 0.22f + energy * 0.14f), style = Stroke(8.dp.toPx()))
        drawPath(path, col.copy(alpha = 0.72f), style = Stroke(2.dp.toPx()))
    }
}

private fun DrawScope.drawSynthwaveDeck(
    phase: Float,
    pulse: Float,
    energy: Float,
    isPlaying: Boolean,
    t: ResonanciaThemeId,
    bandAt: (Int, Int) -> Float
) {
    val horizonY = size.height * 0.62f
    val sunCenter = Offset(size.width / 2f, horizonY - 24.dp.toPx())
    val sunR = size.minDimension * 0.32f * (0.95f + energy * 0.08f)

    // Giant sliced synthwave sunset sun
    drawCircle(
        brush = Brush.verticalGradient(
            listOf(Color(0xFFFFD166), t.secondary, t.primary),
            startY = sunCenter.y - sunR,
            endY = sunCenter.y + sunR
        ),
        radius = sunR,
        center = sunCenter
    )
    for (k in 0..4) {
        val sy = sunCenter.y + k * (sunR * 0.18f)
        drawRect(t.bgPrimary, Offset(sunCenter.x - sunR, sy), Size(sunR * 2, (3f + k * 2.5f)))
    }

    // Horizon laser line
    drawLine(t.primary, Offset(0f, horizonY), Offset(size.width, horizonY), 3.dp.toPx())

    // Perspective moving grid
    val vanish = Offset(size.width / 2f, horizonY)
    for (i in -5..5) {
        drawLine(t.primary.copy(alpha = 0.42f), Offset(vanish.x + i * 20f, horizonY), Offset(vanish.x + i * 110f, size.height), 1.5.dp.toPx())
    }
    for (r in 0..6) {
        val p = ((r / 7f) + (if (isPlaying) pulse / 7f else 0f)) % 1f
        val y = horizonY + p * p * (size.height - horizonY)
        drawLine(t.primary.copy(alpha = 0.18f + p * 0.55f), Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx())
    }

    // Neon equalizer horizon bars
    val bars = 26
    val gap = 3.dp.toPx()
    val bw = (size.width - gap * (bars + 1)) / bars
    for (i in 0 until bars) {
        val h = bandAt(i, bars) * size.height * 0.22f
        drawRect(
            brush = Brush.verticalGradient(listOf(Color(0xFFFFD166), t.primary), horizonY - h, horizonY),
            topLeft = Offset(gap + i * (bw + gap), horizonY - h),
            size = Size(bw, h)
        )
    }
}

private fun DrawScope.drawMonoMirrorDeck(
    energy: Float,
    t: ResonanciaThemeId,
    bandAt: (Int, Int) -> Float
) {
    val cy = size.height / 2f
    val bars = 28
    val gap = 4.dp.toPx()
    val bw = (size.width - gap * (bars + 1)) / bars
    val maxH = size.height * 0.46f

    drawLine(t.primary.copy(alpha = 0.35f), Offset(0f, cy), Offset(size.width, cy), 1.5.dp.toPx())
    for (i in 0 until bars) {
        val h = (bandAt(i, bars) * maxH).coerceAtLeast(3.dp.toPx())
        val x = gap + i * (bw + gap)
        drawRect(t.primary, Offset(x, cy - h), Size(bw, h))
        drawRect(t.secondary.copy(alpha = 0.55f), Offset(x, cy + 2.dp.toPx()), Size(bw, h * 0.78f))
    }
}
