package com.example.monooffice.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    DARK("Mono Dark"),
    LIGHT("Mono Light")
}

enum class AccentOption(
    val label: String,
    val primaryDark: Color,
    val primaryLight: Color,
    val subtleDark: Color,
    val subtleLight: Color
) {
    SLATE(
        label = "Graphite Slate",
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
    val pdfAccent: Color,
    val tasksAccent: Color,
    val mathAccent: Color,
    val filesAccent: Color,
    val danger: Color,
    val warning: Color,
    val success: Color
)

fun buildMonoColors(dark: Boolean, accentOption: AccentOption): MonoColors {
    return if (dark) {
        MonoColors(
            isDark = true,
            background = Color(0xFF101010),
            secondaryBackground = Color(0xFF161616),
            surface = Color(0xFF1A1A1A),
            elevatedSurface = Color(0xFF242424),
            border = Color(0xFF383838),
            borderStrong = Color(0xFF525252),
            primaryText = Color(0xFFF5F5F5),
            secondaryText = Color(0xFFA0A0A0),
            disabledText = Color(0xFF666666),
            accent = accentOption.primaryDark,
            accentSubtle = accentOption.subtleDark,
            onAccent = Color(0xFF101010),
            writerAccent = Color(0xFF6B8AFF),
            sheetsAccent = Color(0xFF45B884),
            slidesAccent = Color(0xFFE39B4B),
            notebookAccent = Color(0xFF9D85FF),
            pdfAccent = Color(0xFFE06C75),
            tasksAccent = Color(0xFF4EC2C2),
            mathAccent = Color(0xFF94A3B8),
            filesAccent = Color(0xFFB4B4B4),
            danger = Color(0xFFE06C75),
            warning = Color(0xFFE39B4B),
            success = Color(0xFF45B884)
        )
    } else {
        MonoColors(
            isDark = false,
            background = Color(0xFFF7F7F7),
            secondaryBackground = Color(0xFFEEEEEE),
            surface = Color(0xFFFFFFFF),
            elevatedSurface = Color(0xFFFFFFFF),
            border = Color(0xFFDDDDDD),
            borderStrong = Color(0xFFBDBDBD),
            primaryText = Color(0xFF171717),
            secondaryText = Color(0xFF666666),
            disabledText = Color(0xFFAAAAAA),
            accent = accentOption.primaryLight,
            accentSubtle = accentOption.subtleLight,
            onAccent = Color(0xFFFFFFFF),
            writerAccent = Color(0xFF2D55E5),
            sheetsAccent = Color(0xFF1E8458),
            slidesAccent = Color(0xFFB36816),
            notebookAccent = Color(0xFF5D42D6),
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

val LocalReducedMotion = staticCompositionLocalOf { false }
