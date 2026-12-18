package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val LocalResonanciaTheme = staticCompositionLocalOf { ResonanciaThemeId.TERMINAL_SOVIETICA }

@Composable
fun ResonanciaTheme(
    themeId: ResonanciaThemeId = ResonanciaThemeId.TERMINAL_SOVIETICA,
    content: @Composable () -> Unit
) {
    val bg by animateColorAsState(themeId.bgPrimary, tween(320), label = "bg")
    val surface by animateColorAsState(themeId.surface, tween(320), label = "surface")
    val surfaceVariant by animateColorAsState(themeId.surfaceElevated, tween(320), label = "surfaceVariant")
    val primary by animateColorAsState(themeId.primary, tween(320), label = "primary")
    val secondary by animateColorAsState(themeId.secondary, tween(320), label = "secondary")
    val onBg by animateColorAsState(themeId.onBg, tween(320), label = "onBg")
    val onMuted by animateColorAsState(themeId.onMuted, tween(320), label = "onMuted")
    val outline by animateColorAsState(themeId.borderColor, tween(320), label = "outline")

    val onPrimary = if (
        themeId == ResonanciaThemeId.MATRIX_DIGITAL ||
        themeId == ResonanciaThemeId.RADAR_NAVAL ||
        themeId == ResonanciaThemeId.COMANDO_AMBAR ||
        themeId == ResonanciaThemeId.AURORA_BOREAL ||
        themeId == ResonanciaThemeId.ESPECTRO_MONO
    ) Color(0xFF06090B) else Color(0xFFFFFFFF)

    val colorScheme = if (themeId.isLight) {
        lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            secondary = secondary,
            onSecondary = Color(0xFFFFFFFF),
            background = bg,
            onBackground = onBg,
            surface = surface,
            onSurface = onBg,
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = onMuted,
            outline = outline,
            error = Color(0xFFBA1A1A),
            onError = Color.White
        )
    } else {
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            secondary = secondary,
            onSecondary = Color(0xFF08080A),
            background = bg,
            onBackground = onBg,
            surface = surface,
            onSurface = onBg,
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = onMuted,
            outline = outline,
            error = Color(0xFFFF5449),
            onError = Color(0xFF1A0403)
        )
    }

    val typography = Typography(
        displayLarge = TextStyle(
            fontFamily = themeId.displayFont,
            fontWeight = FontWeight.Bold,
            fontSize = 32.sp,
            lineHeight = 38.sp,
            letterSpacing = 0.5.sp
        ),
        headlineMedium = TextStyle(
            fontFamily = themeId.displayFont,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            lineHeight = 28.sp,
            letterSpacing = 0.3.sp
        ),
        titleLarge = TextStyle(
            fontFamily = themeId.displayFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 18.sp,
            lineHeight = 24.sp
        ),
        titleMedium = TextStyle(
            fontFamily = themeId.bodyFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            lineHeight = 20.sp
        ),
        bodyLarge = TextStyle(
            fontFamily = themeId.bodyFont,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 20.sp
        ),
        bodyMedium = TextStyle(
            fontFamily = themeId.bodyFont,
            fontWeight = FontWeight.Normal,
            fontSize = 13.sp,
            lineHeight = 18.sp
        ),
        labelLarge = TextStyle(
            fontFamily = themeId.monoFont,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.4.sp
        ),
        labelSmall = TextStyle(
            fontFamily = themeId.monoFont,
            fontWeight = FontWeight.Normal,
            fontSize = 10.sp,
            lineHeight = 14.sp,
            letterSpacing = 0.6.sp
        )
    )

    val r = themeId.cornerRadiusDp.dp
    val shapes = Shapes(
        small = RoundedCornerShape((r * 0.6f).coerceAtLeast(4.dp)),
        medium = RoundedCornerShape(r),
        large = RoundedCornerShape((r * 1.4f).coerceAtLeast(8.dp))
    )

    CompositionLocalProvider(LocalResonanciaTheme provides themeId) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = shapes,
            content = content
        )
    }
}
