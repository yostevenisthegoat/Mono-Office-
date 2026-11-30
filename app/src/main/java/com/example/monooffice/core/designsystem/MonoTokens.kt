package com.example.monooffice.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    DARK("Mono Dark"),
    LIGHT("Mono Light")
}

enum class ThemeSurfaceStyle(val label: String) {
    CLASSIC("Classic Mono"),
    OLED_BLACK("OLED Black"),
    WARM_PAPER("Warm Paper"),
    HIGH_CONTRAST("High Contrast")
}

enum class CornerStyle(val label: String, val cardRadiusDp: Float, val buttonRadiusDp: Float) {
    SHARP("Sharp", 4f, 4f),
    BALANCED("Balanced", 14f, 10f),
    SOFT("Soft", 20f, 14f)
}

enum class UiDensity(val label: String, val paddingMultiplier: Float) {
    COMPACT("Compact", 0.8f),
    STANDARD("Standard", 1.0f),
    COMFORTABLE("Touch+", 1.2f)
}

enum class AccentOption(
    val label: String,
    val primaryDark: Color,
    val primaryLight: Color,
    val subtleDark: Color,
    val subtleLight: Color
) {
    SLATE(
        label = "Graphite",
        primaryDark = Color(0xFF94A3B8),
        primaryLight = Color(0xFF475569),
        subtleDark = Color(0xFF252A32),
        subtleLight = Color(0xFFE2E8F0)
    ),
    BLUE(
        label = "Cobalt",
        primaryDark = Color(0xFF6B8AFF),
        primaryLight = Color(0xFF2D55E5),
        subtleDark = Color(0xFF1E263D),
        subtleLight = Color(0xFFE6ECFF)
    ),
    EMERALD(
        label = "Emerald",
        primaryDark = Color(0xFF45B884),
        primaryLight = Color(0xFF1E8458),
        subtleDark = Color(0xFF192B23),
        subtleLight = Color(0xFFE2F4EB)
    ),
    AMBER(
        label = "Amber",
        primaryDark = Color(0xFFE39B4B),
        primaryLight = Color(0xFFB36816),
        subtleDark = Color(0xFF2D2419),
        subtleLight = Color(0xFFFAEEE0)
    ),
    CRIMSON(
        label = "Crimson",
        primaryDark = Color(0xFFE06C75),
        primaryLight = Color(0xFFB83A44),
        subtleDark = Color(0xFF2E1D20),
        subtleLight = Color(0xFFFBE6E8)
    ),
    VIOLET(
        label = "Iris",
        primaryDark = Color(0xFF9D85FF),
        primaryLight = Color(0xFF5D42D6),
        subtleDark = Color(0xFF242038),
        subtleLight = Color(0xFFEDE9FE)
    ),
    TEAL(
        label = "Teal",
        primaryDark = Color(0xFF38BDF8),
        primaryLight = Color(0xFF0284C7),
        subtleDark = Color(0xFF172834),
        subtleLight = Color(0xFFE0F2FE)
    ),
    CUSTOM(
        label = "Custom",
        primaryDark = Color(0xFF6B8AFF),
        primaryLight = Color(0xFF2D55E5),
        subtleDark = Color(0xFF1E263D),
        subtleLight = Color(0xFFE6ECFF)
    )
}

@Immutable
data class MonoColors(
    val isDark: Boolean,
    val background: Color,
    val secondaryBackground: Color,
    val surface: Color,
    val elevatedSurface: Color,
    val border: Color,
    val borderStrong: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val disabledText: Color,
    val accent: Color,
    val accentSubtle: Color,
    val onAccent: Color,
    val writerAccent: Color,
    val sheetsAccent: Color,
    val slidesAccent: Color,
    val notebookAccent: Color,
    val publishAccent: Color,
    val dataAccent: Color,
    val pdfAccent: Color,
    val tasksAccent: Color,
    val mathAccent: Color,
    val filesAccent: Color,
    val danger: Color,
    val warning: Color,
    val success: Color
)

@Immutable
data class MonoStyleSpec(
    val cardRadius: Dp = 14.dp,
    val buttonRadius: Dp = 10.dp,
    val densityMultiplier: Float = 1.0f
)

fun parseCustomAccentOrNull(hex: String?): Color? {
    if (hex.isNullOrBlank()) return null
    val normalized = if (hex.startsWith("#")) hex else "#$hex"
    return runCatching { Color(android.graphics.Color.parseColor(normalized)) }.getOrNull()
}

fun buildMonoColors(
    dark: Boolean,
    accentOption: AccentOption,
    surfaceStyle: ThemeSurfaceStyle = ThemeSurfaceStyle.CLASSIC,
    customAccentHex: String? = null
): MonoColors {
    val customColor = if (accentOption == AccentOption.CUSTOM) parseCustomAccentOrNull(customAccentHex) else null
    val resolvedAccent = customColor ?: if (dark) accentOption.primaryDark else accentOption.primaryLight
    val resolvedSubtle = customColor?.copy(alpha = 0.18f)
        ?: if (dark) accentOption.subtleDark else accentOption.subtleLight
    val onAccent = if (resolvedAccent.luminance() > 0.45f) Color(0xFF101010) else Color(0xFFFFFFFF)

    return if (dark) {
        val isOled = surfaceStyle == ThemeSurfaceStyle.OLED_BLACK
        val isHc = surfaceStyle == ThemeSurfaceStyle.HIGH_CONTRAST
        MonoColors(
            isDark = true,
            background = if (isOled || isHc) Color(0xFF000000) else Color(0xFF111216),
            secondaryBackground = if (isOled) Color(0xFF0A0A0A) else Color(0xFF171920),
            surface = if (isOled) Color(0xFF121212) else Color(0xFF1B1D24),
            elevatedSurface = if (isOled) Color(0xFF1C1C1C) else Color(0xFF232630),
            border = if (isHc) Color(0xFF707070) else Color(0xFF2E323E),
            borderStrong = if (isHc) Color(0xFFA0A0A0) else Color(0xFF474D5F),
            primaryText = Color(0xFFF5F5F5),
            secondaryText = if (isHc) Color(0xFFD0D0D0) else Color(0xFFA0A0A0),
            disabledText = Color(0xFF666666),
            accent = resolvedAccent,
            accentSubtle = resolvedSubtle,
            onAccent = onAccent,
            writerAccent = Color(0xFF6B8AFF),
            sheetsAccent = Color(0xFF45B884),
            slidesAccent = Color(0xFFE39B4B),
            notebookAccent = Color(0xFF9D85FF),
            publishAccent = Color(0xFF38BDF8),
            dataAccent = Color(0xFFE06C75),
            pdfAccent = Color(0xFFE06C75),
            tasksAccent = Color(0xFF4EC2C2),
            mathAccent = Color(0xFF94A3B8),
            filesAccent = Color(0xFFB4B4B4),
            danger = Color(0xFFE06C75),
            warning = Color(0xFFE39B4B),
            success = Color(0xFF45B884)
        )
    } else {
        val isWarm = surfaceStyle == ThemeSurfaceStyle.WARM_PAPER
        val isHc = surfaceStyle == ThemeSurfaceStyle.HIGH_CONTRAST
        MonoColors(
            isDark = false,
            background = when {
                isWarm -> Color(0xFFF4EFE6)
                isHc -> Color(0xFFFFFFFF)
                else -> Color(0xFFF7F7F7)
            },
            secondaryBackground = when {
                isWarm -> Color(0xFFEAE3D5)
                isHc -> Color(0xFFF0F0F0)
                else -> Color(0xFFEEEEEE)
            },
            surface = if (isWarm) Color(0xFFFAF7F2) else Color(0xFFFFFFFF),
            elevatedSurface = if (isWarm) Color(0xFFFFFFFF) else Color(0xFFFFFFFF),
            border = if (isHc) Color(0xFF555555) else Color(0xFFDDDDDD),
            borderStrong = if (isHc) Color(0xFF171717) else Color(0xFFBDBDBD),
            primaryText = Color(0xFF171717),
            secondaryText = if (isHc) Color(0xFF333333) else Color(0xFF666666),
            disabledText = Color(0xFFAAAAAA),
            accent = resolvedAccent,
            accentSubtle = resolvedSubtle,
            onAccent = onAccent,
            writerAccent = Color(0xFF2D55E5),
            sheetsAccent = Color(0xFF1E8458),
            slidesAccent = Color(0xFFB36816),
            notebookAccent = Color(0xFF5D42D6),
            publishAccent = Color(0xFF0284C7),
            dataAccent = Color(0xFFB83A44),
            pdfAccent = Color(0xFFB83A44),
            tasksAccent = Color(0xFF198080),
            mathAccent = Color(0xFF475569),
            filesAccent = Color(0xFF404040),
            danger = Color(0xFFB83A44),
            warning = Color(0xFFB36816),
            success = Color(0xFF1E8458)
        )
    }
}

val LocalMonoColors = staticCompositionLocalOf {
    buildMonoColors(dark = true, accentOption = AccentOption.BLUE)
}

val LocalMonoStyle = staticCompositionLocalOf { MonoStyleSpec() }

val LocalReducedMotion = staticCompositionLocalOf { false }
