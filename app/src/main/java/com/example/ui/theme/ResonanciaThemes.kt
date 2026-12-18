package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.example.R

val JetBrainsMonoFamily = FontFamily(Font(R.font.jetbrains_mono, FontWeight.Normal))
val SpaceGroteskFamily = FontFamily(Font(R.font.space_grotesk, FontWeight.Normal))
val OutfitFamily = FontFamily(Font(R.font.outfit, FontWeight.Normal))
val PlayfairDisplayFamily = FontFamily(Font(R.font.playfair_display, FontWeight.Normal))
val OrbitronFamily = FontFamily(Font(R.font.orbitron, FontWeight.Normal))
val PlusJakartaSansFamily = FontFamily(Font(R.font.plus_jakarta_sans, FontWeight.Normal))

enum class ResonanciaThemeId(
    val displayName: String,
    val codeTag: String,
    val subtitle: String,
    val isLight: Boolean,
    val bgPrimary: Color,
    val bgSecondary: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val primary: Color,
    val secondary: Color,
    val onBg: Color,
    val onMuted: Color,
    val borderColor: Color,
    val glowColor: Color,
    val crtAlpha: Float,
    val cornerRadiusDp: Float,
    val widgetBgColor: Int,
    val widgetBorderColor: Int,
    val widgetTextColor: Int,
    val widgetMutedColor: Int,
    val widgetAccentColor: Int
) {
    TERMINAL_SOVIETICA(
        displayName = "Terminal soviética",
        codeTag = "TS-01 // RF",
        subtitle = "Rojo industrial y antena emisora",
        isLight = false,
        bgPrimary = Color(0xFF0A0404),
        bgSecondary = Color(0xFF170808),
        surface = Color(0xCC180A0A),
        surfaceElevated = Color(0xE6240D0E),
        primary = Color(0xFFFF3B30),
        secondary = Color(0xFFFF7A59),
        onBg = Color(0xFFFBEAEA),
        onMuted = Color(0xB3E2B4B4),
        borderColor = Color(0x66FF3B30),
        glowColor = Color(0x55FF3B30),
        crtAlpha = 0.08f,
        cornerRadiusDp = 6f,
        widgetBgColor = 0xFF140708.toInt(),
        widgetBorderColor = 0xFFFF3B30.toInt(),
        widgetTextColor = 0xFFFBEAEA.toInt(),
        widgetMutedColor = 0xB3E2B4B4.toInt(),
        widgetAccentColor = 0xFFFF3B30.toInt()
    ),
    MATRIX_DIGITAL(
        displayName = "Matrix digital",
        codeTag = "MX-02 // TTY",
        subtitle = "Verde fluorescente y lluvia digital",
        isLight = false,
        bgPrimary = Color(0xFF030A05),
        bgSecondary = Color(0xFF07160B),
        surface = Color(0xCC06140A),
        surfaceElevated = Color(0xE60A2111),
        primary = Color(0xFF00FF66),
        secondary = Color(0xFF7BFFB2),
        onBg = Color(0xFFE6FFF0),
        onMuted = Color(0xAD9AD8B4),
        borderColor = Color(0x5900FF66),
        glowColor = Color(0x4D00FF66),
        crtAlpha = 0.09f,
        cornerRadiusDp = 4f,
        widgetBgColor = 0xFF041208.toInt(),
        widgetBorderColor = 0xFF00FF66.toInt(),
        widgetTextColor = 0xFFE6FFF0.toInt(),
        widgetMutedColor = 0xB39AD8B4.toInt(),
        widgetAccentColor = 0xFF00FF66.toInt()
    ),
    RADAR_NAVAL(
        displayName = "Radar naval",
        codeTag = "RN-03 // SNR",
        subtitle = "Cian abisal y barrido sonar",
        isLight = false,
        bgPrimary = Color(0xFF020B12),
        bgSecondary = Color(0xFF061B29),
        surface = Color(0xCC051724),
        surfaceElevated = Color(0xE6092638),
        primary = Color(0xFF00E5FF),
        secondary = Color(0xFF38BDF8),
        onBg = Color(0xFFE6FAFF),
        onMuted = Color(0xAD9BCDE0),
        borderColor = Color(0x6600E5FF),
        glowColor = Color(0x4D00E5FF),
        crtAlpha = 0.06f,
        cornerRadiusDp = 12f,
        widgetBgColor = 0xFF041522.toInt(),
        widgetBorderColor = 0xFF00E5FF.toInt(),
        widgetTextColor = 0xFFE6FAFF.toInt(),
        widgetMutedColor = 0xB39BCDE0.toInt(),
        widgetAccentColor = 0xFF00E5FF.toInt()
    ),
    INDUSTRIAL_CRT(
        displayName = "Industrial CRT",
        codeTag = "IC-04 // VGA",
        subtitle = "Azul eléctrico y relieve digital",
        isLight = false,
        bgPrimary = Color(0xFF040814),
        bgSecondary = Color(0xFF0B1430),
        surface = Color(0xCC0A132B),
        surfaceElevated = Color(0xE6112047),
        primary = Color(0xFF4F9CFF),
        secondary = Color(0xFF93C5FD),
        onBg = Color(0xFFEDF4FF),
        onMuted = Color(0xB3A5BEE6),
        borderColor = Color(0x664F9CFF),
        glowColor = Color(0x554F9CFF),
        crtAlpha = 0.10f,
        cornerRadiusDp = 8f,
        widgetBgColor = 0xFF09122B.toInt(),
        widgetBorderColor = 0xFF4F9CFF.toInt(),
        widgetTextColor = 0xFFEDF4FF.toInt(),
        widgetMutedColor = 0xB3A5BEE6.toInt(),
        widgetAccentColor = 0xFF4F9CFF.toInt()
    ),
    COMANDO_AMBAR(
        displayName = "Comando ámbar",
        codeTag = "CA-05 // SAT",
        subtitle = "Ámbar orbital y telemetría",
        isLight = false,
        bgPrimary = Color(0xFF0D0802),
        bgSecondary = Color(0xFF1E1305),
        surface = Color(0xCC1B1105),
        surfaceElevated = Color(0xE6291A08),
        primary = Color(0xFFFFA51F),
        secondary = Color(0xFFFFD07B),
        onBg = Color(0xFFFFF5E6),
        onMuted = Color(0xB3E2C49A),
        borderColor = Color(0x66FFA51F),
        glowColor = Color(0x4DFFA51F),
        crtAlpha = 0.08f,
        cornerRadiusDp = 8f,
        widgetBgColor = 0xFF1A1004.toInt(),
        widgetBorderColor = 0xFFFFA51F.toInt(),
        widgetTextColor = 0xFFFFF5E6.toInt(),
        widgetMutedColor = 0xB3E2C49A.toInt(),
        widgetAccentColor = 0xFFFFA51F.toInt()
    ),
    ANALOGICO_VINTAGE(
        displayName = "Analógico vintage",
        codeTag = "AV-06 // TAPE",
        subtitle = "Crema, marrón y casete Hi-Fi",
        isLight = true,
        bgPrimary = Color(0xFFF3EBDD),
        bgSecondary = Color(0xFFE7DAC6),
        surface = Color(0xE6FBF6EE),
        surfaceElevated = Color(0xF5FFFBF5),
        primary = Color(0xFFB3532F),
        secondary = Color(0xFF6B442A),
        onBg = Color(0xFF2B1D14),
        onMuted = Color(0xB36B503E),
        borderColor = Color(0x66805538),
        glowColor = Color(0x33B3532F),
        crtAlpha = 0.0f,
        cornerRadiusDp = 14f,
        widgetBgColor = 0xFFF3EBDD.toInt(),
        widgetBorderColor = 0xFFB3532F.toInt(),
        widgetTextColor = 0xFF2B1D14.toInt(),
        widgetMutedColor = 0xFF6B503E.toInt(),
        widgetAccentColor = 0xFFB3532F.toInt()
    ),
    AURORA_BOREAL(
        displayName = "Aurora boreal",
        codeTag = "AB-07 // ARC",
        subtitle = "Turquesa y violeta luminoso",
        isLight = false,
        bgPrimary = Color(0xFF050A14),
        bgSecondary = Color(0xFF0E132B),
        surface = Color(0xCC0D1426),
        surfaceElevated = Color(0xE6151F3A),
        primary = Color(0xFF2DD4BF),
        secondary = Color(0xFFA78BFA),
        onBg = Color(0xFFECFDFB),
        onMuted = Color(0xB3A5CED0),
        borderColor = Color(0x662DD4BF),
        glowColor = Color(0x4D8B5CF6),
        crtAlpha = 0.02f,
        cornerRadiusDp = 18f,
        widgetBgColor = 0xFF0B1326.toInt(),
        widgetBorderColor = 0xFF2DD4BF.toInt(),
        widgetTextColor = 0xFFECFDFB.toInt(),
        widgetMutedColor = 0xB3A5CED0.toInt(),
        widgetAccentColor = 0xFF2DD4BF.toInt()
    ),
    SINTETIZADOR_80S(
        displayName = "Sintetizador 80s",
        codeTag = "S8-08 // SYN",
        subtitle = "Neón rosa, sol retro y horizonte",
        isLight = false,
        bgPrimary = Color(0xFF0F031C),
        bgSecondary = Color(0xFF240736),
        surface = Color(0xCC1B062B),
        surfaceElevated = Color(0xE62A0A40),
        primary = Color(0xFFFF2E93),
        secondary = Color(0xFFFF922B),
        onBg = Color(0xFFFFF0F7),
        onMuted = Color(0xB3E4B3D1),
        borderColor = Color(0x66FF2E93),
        glowColor = Color(0x55FF2E93),
        crtAlpha = 0.05f,
        cornerRadiusDp = 10f,
        widgetBgColor = 0xFF1A052B.toInt(),
        widgetBorderColor = 0xFFFF2E93.toInt(),
        widgetTextColor = 0xFFFFF0F7.toInt(),
        widgetMutedColor = 0xB3E4B3D1.toInt(),
        widgetAccentColor = 0xFFFF922B.toInt()
    ),
    ESPECTRO_MONO(
        displayName = "Espectro mono",
        codeTag = "EM-09 // MONO",
        subtitle = "Minimalismo puro blanco y negro",
        isLight = false,
        bgPrimary = Color(0xFF070707),
        bgSecondary = Color(0xFF141414),
        surface = Color(0xCC121212),
        surfaceElevated = Color(0xE61F1F1F),
        primary = Color(0xFFF5F5F5),
        secondary = Color(0xFF9E9E9E),
        onBg = Color(0xFFFFFFFF),
        onMuted = Color(0xA6C4C4C4),
        borderColor = Color(0x4DFFFFFF),
        glowColor = Color(0x33FFFFFF),
        crtAlpha = 0.0f,
        cornerRadiusDp = 16f,
        widgetBgColor = 0xFF0D0D0D.toInt(),
        widgetBorderColor = 0xFFE5E5E5.toInt(),
        widgetTextColor = 0xFFFFFFFF.toInt(),
        widgetMutedColor = 0xFFB0B0B0.toInt(),
        widgetAccentColor = 0xFFFFFFFF.toInt()
    );

    val displayFont: FontFamily
        get() = when (this) {
            TERMINAL_SOVIETICA, MATRIX_DIGITAL -> JetBrainsMonoFamily
            RADAR_NAVAL, INDUSTRIAL_CRT, COMANDO_AMBAR -> SpaceGroteskFamily
            ANALOGICO_VINTAGE -> PlayfairDisplayFamily
            AURORA_BOREAL, ESPECTRO_MONO -> OutfitFamily
            SINTETIZADOR_80S -> OrbitronFamily
        }

    val bodyFont: FontFamily
        get() = when (this) {
            TERMINAL_SOVIETICA, MATRIX_DIGITAL -> JetBrainsMonoFamily
            ANALOGICO_VINTAGE, AURORA_BOREAL, SINTETIZADOR_80S -> PlusJakartaSansFamily
            RADAR_NAVAL, INDUSTRIAL_CRT, COMANDO_AMBAR, ESPECTRO_MONO -> OutfitFamily
        }

    val monoFont: FontFamily
        get() = JetBrainsMonoFamily
}
