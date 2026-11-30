package com.example.monooffice.core.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.monooffice.core.designsystem.AccentOption
import com.example.monooffice.core.designsystem.CornerStyle
import com.example.monooffice.core.designsystem.ThemeMode
import com.example.monooffice.core.designsystem.ThemeSurfaceStyle
import com.example.monooffice.core.designsystem.UiDensity
import com.example.monooffice.engines.monodoc.PageSizePreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.monoDataStore by preferencesDataStore(name = "mono_office_prefs")

data class MonoUserPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentOption: AccentOption = AccentOption.BLUE,
    val surfaceStyle: ThemeSurfaceStyle = ThemeSurfaceStyle.CLASSIC,
    val cornerStyle: CornerStyle = CornerStyle.BALANCED,
    val uiDensity: UiDensity = UiDensity.STANDARD,
    val customAccentHex: String = "#6B8AFF",
    val fontScale: Float = 1.0f,
    val reducedMotion: Boolean = false,
    val autosaveEnabled: Boolean = true,
    val autosaveIntervalSeconds: Int = 10,
    val defaultPageSize: PageSizePreset = PageSizePreset.A4,
    val showGridView: Boolean = false
)

class MonoPreferencesManager(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT = stringPreferencesKey("accent_option")
        val SURFACE_STYLE = stringPreferencesKey("surface_style")
        val CORNER_STYLE = stringPreferencesKey("corner_style")
        val UI_DENSITY = stringPreferencesKey("ui_density")
        val CUSTOM_ACCENT_HEX = stringPreferencesKey("custom_accent_hex")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val AUTOSAVE_ENABLED = booleanPreferencesKey("autosave_enabled")
        val AUTOSAVE_INTERVAL = intPreferencesKey("autosave_interval_sec")
        val DEFAULT_PAGE_SIZE = stringPreferencesKey("default_page_size")
        val GRID_VIEW = booleanPreferencesKey("show_grid_view")
    }

    val preferences: Flow<MonoUserPreferences> = context.monoDataStore.data.map { prefs ->
        MonoUserPreferences(
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name)
            }.getOrDefault(ThemeMode.DARK),
            accentOption = runCatching {
                AccentOption.valueOf(prefs[Keys.ACCENT] ?: AccentOption.BLUE.name)
            }.getOrDefault(AccentOption.BLUE),
            surfaceStyle = runCatching {
                ThemeSurfaceStyle.valueOf(prefs[Keys.SURFACE_STYLE] ?: ThemeSurfaceStyle.CLASSIC.name)
            }.getOrDefault(ThemeSurfaceStyle.CLASSIC),
            cornerStyle = runCatching {
                CornerStyle.valueOf(prefs[Keys.CORNER_STYLE] ?: CornerStyle.BALANCED.name)
            }.getOrDefault(CornerStyle.BALANCED),
            uiDensity = runCatching {
                UiDensity.valueOf(prefs[Keys.UI_DENSITY] ?: UiDensity.STANDARD.name)
            }.getOrDefault(UiDensity.STANDARD),
            customAccentHex = prefs[Keys.CUSTOM_ACCENT_HEX] ?: "#6B8AFF",
            fontScale = (prefs[Keys.FONT_SCALE] ?: 1.0f).coerceIn(0.85f, 1.3f),
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
            autosaveEnabled = prefs[Keys.AUTOSAVE_ENABLED] ?: true,
            autosaveIntervalSeconds = (prefs[Keys.AUTOSAVE_INTERVAL] ?: 10).coerceIn(5, 120),
            defaultPageSize = runCatching {
                PageSizePreset.valueOf(prefs[Keys.DEFAULT_PAGE_SIZE] ?: PageSizePreset.A4.name)
            }.getOrDefault(PageSizePreset.A4),
            showGridView = prefs[Keys.GRID_VIEW] ?: false
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.monoDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccentOption(accent: AccentOption) {
        context.monoDataStore.edit { it[Keys.ACCENT] = accent.name }
    }

    suspend fun setSurfaceStyle(style: ThemeSurfaceStyle) {
        context.monoDataStore.edit { it[Keys.SURFACE_STYLE] = style.name }
    }

    suspend fun setCornerStyle(style: CornerStyle) {
        context.monoDataStore.edit { it[Keys.CORNER_STYLE] = style.name }
    }

    suspend fun setUiDensity(density: UiDensity) {
        context.monoDataStore.edit { it[Keys.UI_DENSITY] = density.name }
    }

    suspend fun setCustomAccentHex(hex: String) {
        context.monoDataStore.edit {
            it[Keys.CUSTOM_ACCENT_HEX] = hex
            it[Keys.ACCENT] = AccentOption.CUSTOM.name
        }
    }

    suspend fun setFontScale(scale: Float) {
        context.monoDataStore.edit { it[Keys.FONT_SCALE] = scale.coerceIn(0.85f, 1.3f) }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        context.monoDataStore.edit { it[Keys.REDUCED_MOTION] = enabled }
    }

    suspend fun setAutosaveEnabled(enabled: Boolean) {
        context.monoDataStore.edit { it[Keys.AUTOSAVE_ENABLED] = enabled }
    }

    suspend fun setAutosaveIntervalSeconds(seconds: Int) {
        context.monoDataStore.edit { it[Keys.AUTOSAVE_INTERVAL] = seconds.coerceIn(5, 120) }
    }

    suspend fun setDefaultPageSize(size: PageSizePreset) {
        context.monoDataStore.edit { it[Keys.DEFAULT_PAGE_SIZE] = size.name }
    }

    suspend fun setShowGridView(grid: Boolean) {
        context.monoDataStore.edit { it[Keys.GRID_VIEW] = grid }
    }
}
