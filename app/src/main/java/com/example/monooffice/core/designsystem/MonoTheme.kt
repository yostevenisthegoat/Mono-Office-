package com.example.monooffice.core.designsystem

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

val MonoShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(10.dp),
    extraLarge = RoundedCornerShape(12.dp)
)

@Composable
fun MonoOfficeTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    accentOption: AccentOption = AccentOption.BLUE,
    fontScale: Float = 1.0f,
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val monoColors = buildMonoColors(dark = isDark, accentOption = accentOption)
    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = monoColors.accent,
            onPrimary = monoColors.onAccent,
            primaryContainer = monoColors.accentSubtle,
            onPrimaryContainer = monoColors.primaryText,
            secondary = monoColors.secondaryText,
            onSecondary = monoColors.background,
            secondaryContainer = monoColors.elevatedSurface,
            onSecondaryContainer = monoColors.primaryText,
            background = monoColors.background,
            onBackground = monoColors.primaryText,
            surface = monoColors.surface,
            onSurface = monoColors.primaryText,
            surfaceVariant = monoColors.elevatedSurface,
            onSurfaceVariant = monoColors.secondaryText,
            outline = monoColors.border,
            outlineVariant = monoColors.borderStrong,
            error = monoColors.danger
        )
    } else {
        lightColorScheme(
            primary = monoColors.accent,
            onPrimary = monoColors.onAccent,
            primaryContainer = monoColors.accentSubtle,
            onPrimaryContainer = monoColors.primaryText,
            secondary = monoColors.secondaryText,
            onSecondary = monoColors.surface,
            secondaryContainer = monoColors.secondaryBackground,
            onSecondaryContainer = monoColors.primaryText,
            background = monoColors.background,
            onBackground = monoColors.primaryText,
            surface = monoColors.surface,
            onSurface = monoColors.primaryText,
            surfaceVariant = monoColors.secondaryBackground,
            onSurfaceVariant = monoColors.secondaryText,
            outline = monoColors.border,
            outlineVariant = monoColors.borderStrong,
            error = monoColors.danger
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !isDark
                    isAppearanceLightNavigationBars = !isDark
                }
            }
        }
    }

    CompositionLocalProvider(
        LocalMonoColors provides monoColors,
        LocalReducedMotion provides reducedMotion
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildMonoTypography(fontScale),
            shapes = MonoShapes,
            content = content
        )
    }
}
