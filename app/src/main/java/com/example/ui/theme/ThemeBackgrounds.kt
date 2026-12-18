package com.example.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun ThemeAnimatedBackground(
    themeId: ResonanciaThemeId,
    audioEnergy: Float = 0f,
    isPlaying: Boolean = false,
    spectrumBands: FloatArray = FloatArray(0),
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "theme_bg")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 10000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )
    val fastPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "fastPhase"
    )

    val matrixSeeds = remember {
        val rng = Random(42)
        FloatArray(36) { rng.nextFloat() }
    }
    val matrixSpeeds = remember {
        val rng = Random(1337)
        FloatArray(36) { 0.45f + rng.nextFloat() * 1.15f }
    }
    val pixelSeeds = remember {
        val rng = Random(2026)
        List(28) { Offset(rng.nextFloat(), rng.nextFloat()) }
    }

    val boost = if (isPlaying) 0.35f + audioEnergy.coerceIn(0f, 1f) * 0.65f else 0.15f

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(themeId.bgPrimary, themeId.bgSecondary, themeId.bgPrimary)
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            when (themeId) {
                ResonanciaThemeId.TERMINAL_SOVIETICA -> drawSovietTerminal(phase, boost, themeId)
                ResonanciaThemeId.MATRIX_DIGITAL -> drawMatrixRain(phase, boost, themeId, matrixSeeds, matrixSpeeds)
                ResonanciaThemeId.RADAR_NAVAL -> drawNavalRadar(phase, fastPhase, boost, themeId)
                ResonanciaThemeId.INDUSTRIAL_CRT -> drawIndustrialCrt(phase, boost, themeId, pixelSeeds)
                ResonanciaThemeId.COMANDO_AMBAR -> drawAmberCommand(phase, boost, themeId)
                ResonanciaThemeId.ANALOGICO_VINTAGE -> drawVintageCassette(phase, isPlaying, boost, themeId)
                ResonanciaThemeId.AURORA_BOREAL -> drawAuroraBorealis(phase, boost, themeId)
                ResonanciaThemeId.SINTETIZADOR_80S -> drawSynthwave80s(phase, fastPhase, boost, themeId)
                ResonanciaThemeId.ESPECTRO_MONO -> drawMonoSpectrum(phase, boost, themeId, spectrumBands)
            }

            // Ambient radial glow at top
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        themeId.glowColor.copy(alpha = themeId.glowColor.alpha * (0.65f + boost * 0.45f)),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.28f),
                    radius = size.minDimension * 0.78f
                ),
                radius = size.minDimension * 0.78f,
                center = Offset(size.width * 0.5f, size.height * 0.28f)
            )

            // CRT scanlines overlay
            if (themeId.crtAlpha > 0f) {
                val step = 10f
                var y = 0f
                val scanColor = Color.Black.copy(alpha = themeId.crtAlpha)
                while (y < size.height) {
                    drawLine(
                        color = scanColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 2f
                    )
                    y += step
                }
            }
        }
    }
}

private fun DrawScope.drawSovietTerminal(phase: Float, boost: Float, t: ResonanciaThemeId) {
    val gridColor = t.primary.copy(alpha = 0.06f)
    val step = size.width / 8f
    for (i in 0..8) {
        drawLine(gridColor, Offset(i * step, 0f), Offset(i * step, size.height), 1f)
    }
    var y = 0f
    while (y < size.height) {
        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), 1f)
        y += step
    }

    // Broadcast antenna tower on lower right
    val tx = size.width * 0.80f
    val topY = size.height * 0.20f
    val baseY = size.height * 0.86f
    val towerColor = t.primary.copy(alpha = 0.26f)
    drawLine(towerColor, Offset(tx, topY), Offset(tx - 54f, baseY), 3f)
    drawLine(towerColor, Offset(tx, topY), Offset(tx + 54f, baseY), 3f)
    drawLine(towerColor, Offset(tx, topY), Offset(tx, baseY), 2f)
    for (k in 1..6) {
        val f = k / 7f
        val cy = topY + (baseY - topY) * f
        val hw = 54f * f
        drawLine(towerColor, Offset(tx - hw, cy), Offset(tx + hw, cy), 1.5f)
    }

    // Pulsing concentric radio waves
    for (ring in 0..4) {
        val p = (phase + ring * 0.2f) % 1f
        val radius = 20f + p * size.width * 0.65f
        val alpha = (1f - p) * (0.28f + boost * 0.2f)
        drawCircle(
            color = t.primary.copy(alpha = alpha),
            radius = radius,
            center = Offset(tx, topY),
            style = Stroke(width = 2.5f)
        )
    }
    drawCircle(
        color = t.primary.copy(alpha = 0.65f + boost * 0.35f),
        radius = 8f + boost * 6f,
        center = Offset(tx, topY)
    )
}

private fun DrawScope.drawMatrixRain(
    phase: Float,
    boost: Float,
    t: ResonanciaThemeId,
    seeds: FloatArray,
    speeds: FloatArray
) {
    val cols = seeds.size
    val colW = size.width / cols
    for (i in 0 until cols) {
        val x = i * colW + colW * 0.5f
        val headY = ((seeds[i] + phase * speeds[i]) % 1.25f) * size.height
        val trailLen = size.height * (0.14f + (i % 4) * 0.06f)
        val segs = 12
        for (s in 0 until segs) {
            val y = headY - s * (trailLen / segs)
            if (y < 0f || y > size.height) continue
            val ratio = 1f - s.toFloat() / segs
            val alpha = ratio * (if (s == 0) 0.55f + boost * 0.3f else 0.18f + boost * 0.15f)
            val color = if (s == 0) t.secondary.copy(alpha = alpha) else t.primary.copy(alpha = alpha)
            drawRect(
                color = color,
                topLeft = Offset(x - 3f, y),
                size = Size(6f, 10f)
            )
        }
    }
}

private fun DrawScope.drawNavalRadar(
    phase: Float,
    fastPhase: Float,
    boost: Float,
    t: ResonanciaThemeId
) {
    val center = Offset(size.width * 0.5f, size.height * 0.36f)
    val maxR = size.minDimension * 0.56f
    val ringColor = t.primary.copy(alpha = 0.16f)

    for (i in 1..4) {
        drawCircle(ringColor, maxR * (i / 4f), center, style = Stroke(1.5f))
    }
    drawLine(ringColor, Offset(center.x - maxR, center.y), Offset(center.x + maxR, center.y), 1.5f)
    drawLine(ringColor, Offset(center.x, center.y - maxR), Offset(center.x, center.y + maxR), 1.5f)

    // Sweeping radar cone
    rotate(degrees = phase * 360f, pivot = center) {
        drawArc(
            brush = Brush.sweepGradient(
                0f to Color.Transparent,
                0.78f to Color.Transparent,
                1f to t.primary.copy(alpha = 0.32f + boost * 0.15f),
                center = center
            ),
            startAngle = -60f,
            sweepAngle = 60f,
            useCenter = true,
            topLeft = Offset(center.x - maxR, center.y - maxR),
            size = Size(maxR * 2, maxR * 2)
        )
        drawLine(
            color = t.primary.copy(alpha = 0.65f),
            start = center,
            end = Offset(center.x + maxR, center.y),
            strokeWidth = 2.5f
        )
    }

    // Sonar echo pulse
    val p = fastPhase
    drawCircle(
        color = t.primary.copy(alpha = (1f - p) * 0.25f),
        radius = p * maxR,
        center = center,
        style = Stroke(2f)
    )
}

private fun DrawScope.drawIndustrialCrt(
    phase: Float,
    boost: Float,
    t: ResonanciaThemeId,
    pixels: List<Offset>
) {
    // Digital mountain silhouette layers
    val horizonY = size.height * 0.72f
    val path1 = Path().apply {
        moveTo(0f, size.height)
        lineTo(0f, horizonY)
        val steps = 10
        for (i in 1..steps) {
            val x = size.width * (i.toFloat() / steps)
            val h = sin(i * 1.15f + phase * 2 * PI.toFloat()).toFloat() * 48f
            val peak = if (i % 2 == 0) -90f else -28f
            lineTo(x, horizonY + peak + h * 0.25f)
        }
        lineTo(size.width, size.height)
        close()
    }
    drawPath(path1, t.primary.copy(alpha = 0.10f))
    drawPath(path1, t.primary.copy(alpha = 0.36f), style = Stroke(2f))

    // Lower wireframe grid
    val lineColor = t.primary.copy(alpha = 0.12f)
    for (k in 0..7) {
        val y = horizonY + (size.height - horizonY) * (k / 7f)
        drawLine(lineColor, Offset(0f, y), Offset(size.width, y), 1.2f)
    }

    // Drifting blue phosphor pixels
    pixels.forEachIndexed { idx, offset ->
        val x = offset.x * size.width
        val y = ((offset.y - phase * (0.2f + (idx % 3) * 0.1f)) % 1f).let {
            if (it < 0f) it + 1f else it
        } * horizonY
        val sz = if (idx % 3 == 0) 6f else 4f
        drawRect(
            color = t.secondary.copy(alpha = 0.18f + boost * 0.22f),
            topLeft = Offset(x, y),
            size = Size(sz, sz)
        )
    }
}

private fun DrawScope.drawAmberCommand(phase: Float, boost: Float, t: ResonanciaThemeId) {
    val planetCenter = Offset(size.width * 0.5f, size.height * 0.78f)
    val planetR = size.minDimension * 0.42f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(t.primary.copy(alpha = 0.14f), Color.Transparent),
            center = planetCenter,
            radius = planetR * 1.4f
        ),
        radius = planetR * 1.4f,
        center = planetCenter
    )
    drawCircle(
        color = t.primary.copy(alpha = 0.22f),
        radius = planetR,
        center = planetCenter,
        style = Stroke(2f)
    )
    // Latitude arcs
    for (i in 1..3) {
        drawOval(
            color = t.primary.copy(alpha = 0.11f),
            topLeft = Offset(planetCenter.x - planetR, planetCenter.y - planetR * (0.25f * i)),
            size = Size(planetR * 2, planetR * (0.5f * i)),
            style = Stroke(1.2f)
        )
    }
    // Orbit ring & satellite
    val orbitR = planetR * 1.28f
    drawOval(
        color = t.secondary.copy(alpha = 0.24f),
        topLeft = Offset(planetCenter.x - orbitR, planetCenter.y - orbitR * 0.36f),
        size = Size(orbitR * 2, orbitR * 0.72f),
        style = Stroke(1.5f)
    )
    val angle = phase * 2f * PI.toFloat()
    val satX = planetCenter.x + cos(angle) * orbitR
    val satY = planetCenter.y + sin(angle) * orbitR * 0.36f
    drawCircle(t.secondary.copy(alpha = 0.85f), 6f + boost * 3f, Offset(satX, satY))
    drawCircle(t.primary.copy(alpha = 0.28f), 16f + boost * 8f, Offset(satX, satY), style = Stroke(1.5f))

    // Telemetry ticks along top left
    for (i in 0..10) {
        val len = if (i % 5 == 0) 24f else 12f
        val y = size.height * 0.18f + i * 28f
        drawLine(t.primary.copy(alpha = 0.16f), Offset(18f, y), Offset(18f + len, y), 2f)
    }
}

private fun DrawScope.drawVintageCassette(
    phase: Float,
    isPlaying: Boolean,
    boost: Float,
    t: ResonanciaThemeId
) {
    // Subtle warm paper horizontal ruling
    val ruleColor = t.secondary.copy(alpha = 0.06f)
    var y = 24f
    while (y < size.height) {
        drawLine(ruleColor, Offset(0f, y), Offset(size.width, y), 1f)
        y += 32f
    }

    // Two subtle spinning cassette reels behind the deck
    val reelY = size.height * 0.78f
    val leftReel = Offset(size.width * 0.28f, reelY)
    val rightReel = Offset(size.width * 0.72f, reelY)
    val reelR = size.minDimension * 0.16f
    val angle = if (isPlaying) phase * 360f else 18f

    listOf(leftReel, rightReel).forEach { c ->
        drawCircle(t.secondary.copy(alpha = 0.10f), reelR, c, style = Stroke(3f))
        drawCircle(t.primary.copy(alpha = 0.12f), reelR * 0.62f, c, style = Stroke(2f))
        rotate(angle, c) {
            for (k in 0 until 6) {
                val a = k * (PI.toFloat() / 3f)
                val p1 = Offset(c.x + cos(a) * reelR * 0.25f, c.y + sin(a) * reelR * 0.25f)
                val p2 = Offset(c.x + cos(a) * reelR * 0.56f, c.y + sin(a) * reelR * 0.56f)
                drawLine(t.secondary.copy(alpha = 0.18f), p1, p2, 3f, cap = StrokeCap.Round)
            }
        }
    }
    // Tape bridge
    drawLine(
        t.secondary.copy(alpha = 0.10f + boost * 0.05f),
        Offset(leftReel.x, reelY + reelR),
        Offset(rightReel.x, reelY + reelR),
        2.5f
    )
}

private fun DrawScope.drawAuroraBorealis(phase: Float, boost: Float, t: ResonanciaThemeId) {
    val bands = 4
    for (b in 0 until bands) {
        val baseY = size.height * (0.18f + b * 0.13f)
        val path = Path().apply {
            moveTo(0f, baseY)
            val steps = 28
            for (i in 0..steps) {
                val x = size.width * (i.toFloat() / steps)
                val wave = sin(i * 0.35f + phase * 2f * PI.toFloat() + b * 1.1f).toFloat()
                val y = baseY + wave * (34f + b * 10f) * (0.7f + boost * 0.5f)
                lineTo(x, y)
            }
        }
        val color = if (b % 2 == 0) t.primary else t.secondary
        drawPath(
            path = path,
            color = color.copy(alpha = 0.16f + boost * 0.10f),
            style = Stroke(width = 48f - b * 6f, cap = StrokeCap.Round)
        )
        drawPath(
            path = path,
            color = color.copy(alpha = 0.30f + boost * 0.15f),
            style = Stroke(width = 3f)
        )
    }
}

private fun DrawScope.drawSynthwave80s(
    phase: Float,
    fastPhase: Float,
    boost: Float,
    t: ResonanciaThemeId
) {
    val horizonY = size.height * 0.56f
    val sunCenter = Offset(size.width * 0.5f, horizonY - 26f)
    val sunR = size.minDimension * 0.25f

    // Retro sliced sun
    drawCircle(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFFFD166), t.secondary, t.primary),
            startY = sunCenter.y - sunR,
            endY = sunCenter.y + sunR
        ),
        radius = sunR,
        center = sunCenter,
        alpha = 0.42f + boost * 0.18f
    )
    // Horizontal sun cuts
    for (k in 0..4) {
        val sy = sunCenter.y + k * (sunR * 0.19f)
        val cutH = 3f + k * 2.2f
        drawRect(t.bgPrimary, Offset(sunCenter.x - sunR, sy), Size(sunR * 2, cutH))
    }

    // Horizon line
    drawLine(t.primary.copy(alpha = 0.7f), Offset(0f, horizonY), Offset(size.width, horizonY), 3f)

    // Scrolling perspective grid
    val gridColor = t.primary.copy(alpha = 0.26f)
    val vanishX = size.width * 0.5f
    for (i in -6..6) {
        drawLine(
            gridColor,
            Offset(vanishX + i * 26f, horizonY),
            Offset(vanishX + i * 160f, size.height),
            1.8f
        )
    }
    val rows = 10
    for (r in 0 until rows) {
        val p = (r.toFloat() / rows + fastPhase / rows) % 1f
        val y = horizonY + (p * p) * (size.height - horizonY)
        drawLine(gridColor.copy(alpha = 0.12f + p * 0.28f), Offset(0f, y), Offset(size.width, y), 1.6f)
    }
}

private fun DrawScope.drawMonoSpectrum(
    phase: Float,
    boost: Float,
    t: ResonanciaThemeId,
    spectrumBands: FloatArray
) {
    val barCount = 24
    val gap = 6f
    val barW = (size.width - gap * (barCount + 1)) / barCount
    val centerY = size.height * 0.80f
    val maxH = size.height * 0.20f

    for (i in 0 until barCount) {
        val bandVal = if (spectrumBands.isNotEmpty()) {
            val idx = (i * spectrumBands.size / barCount).coerceIn(0, spectrumBands.lastIndex)
            spectrumBands[idx].coerceIn(0.04f, 1f)
        } else {
            val wave = sin(i * 0.5f + phase * 2f * PI.toFloat()).toFloat() * 0.5f + 0.5f
            (0.08f + wave * boost * 0.55f)
        }
        val h = maxH * bandVal
        val x = gap + i * (barW + gap)
        drawRect(
            color = t.primary.copy(alpha = 0.11f),
            topLeft = Offset(x, centerY - h),
            size = Size(barW, h)
        )
        drawRect(
            color = t.secondary.copy(alpha = 0.06f),
            topLeft = Offset(x, centerY + 3f),
            size = Size(barW, h * 0.65f)
        )
    }
}
