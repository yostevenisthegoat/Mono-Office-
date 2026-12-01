package com.example.monooffice.features.settings

import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.monooffice.core.designsystem.AccentOption
import com.example.monooffice.core.designsystem.CornerStyle
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoCodeFont
import com.example.monooffice.core.designsystem.MonoSurfaceCard
import com.example.monooffice.core.designsystem.ThemeMode
import com.example.monooffice.core.designsystem.ThemeSurfaceStyle
import com.example.monooffice.core.designsystem.UiDensity
import com.example.monooffice.core.designsystem.parseCustomAccentOrNull
import com.example.monooffice.core.preferences.MonoPreferencesManager
import com.example.monooffice.core.preferences.MonoUserPreferences
import com.example.monooffice.engines.monodoc.PageSizePreset
import com.example.monooffice.features.home.DashboardUiState
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    prefs: MonoUserPreferences,
    prefsManager: MonoPreferencesManager,
    dashboardState: DashboardUiState,
    onCreateLocalBackup: () -> Unit,
    onExportBackupUri: (android.net.Uri) -> Unit,
    onRestoreBackupUri: (android.net.Uri) -> Unit
) {
    val colors = LocalMonoColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val systemDark = isSystemInDarkTheme()
    val isDarkResolved = when (prefs.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    var customHexInput by remember(prefs.customAccentHex) { mutableStateOf(prefs.customAccentHex) }
    val parsedCustomColor = remember(customHexInput) { parseCustomAccentOrNull(customHexInput) }

    val createBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) onExportBackupUri(uri)
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onRestoreBackupUri(uri)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column {
                Text("Settings & Backups", style = MaterialTheme.typography.headlineMedium, color = colors.primaryText)
                Text("Customize theme, surface palette, shape density, and local backups.", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
            }
        }

        // Theme Mode & Surface Customization
        item {
            MonoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("THEME MODE", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = prefs.themeMode == mode,
                                onClick = { scope.launch { prefsManager.setThemeMode(mode) } },
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("settings_theme_${mode.name.lowercase()}")
                            )
                        }
                    }

                    Text("SURFACE STYLE", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ThemeSurfaceStyle.entries.forEach { style ->
                            FilterChip(
                                selected = prefs.surfaceStyle == style,
                                onClick = { scope.launch { prefsManager.setSurfaceStyle(style) } },
                                label = { Text(style.label) },
                                modifier = Modifier.testTag("settings_surface_${style.name.lowercase()}")
                            )
                        }
                    }

                    Text("ACCENT COLOR", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AccentOption.entries) { opt ->
                            val swatch = if (opt == AccentOption.CUSTOM) {
                                parseCustomAccentOrNull(prefs.customAccentHex) ?: colors.accent
                            } else {
                                if (isDarkResolved) opt.primaryDark else opt.primaryLight
                            }
                            FilterChip(
                                selected = prefs.accentOption == opt,
                                onClick = { scope.launch { prefsManager.setAccentOption(opt) } },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(swatch)
                                            .border(1.dp, colors.borderStrong, CircleShape)
                                    )
                                },
                                label = { Text(opt.label) }
                            )
                        }
                    }

                    // Custom Hex Accent Picker
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(parsedCustomColor ?: colors.accent)
                                .border(1.dp, colors.borderStrong, CircleShape)
                        )
                        OutlinedTextField(
                            value = customHexInput,
                            onValueChange = { customHexInput = it.take(9) },
                            label = { Text("Custom Hex (#RRGGBB)") },
                            singleLine = true,
                            isError = customHexInput.isNotBlank() && parsedCustomColor == null,
                            modifier = Modifier.weight(1f).testTag("settings_custom_hex_input")
                        )
                        Button(
                            enabled = parsedCustomColor != null,
                            onClick = {
                                val normalized = if (customHexInput.startsWith("#")) customHexInput else "#$customHexInput"
                                scope.launch { prefsManager.setCustomAccentHex(normalized.uppercase()) }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                            modifier = Modifier.testTag("settings_apply_hex_button")
                        ) {
                            Text("Apply")
                        }
                    }

                    Text("CORNER GEOMETRY", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        CornerStyle.entries.forEach { corner ->
                            FilterChip(
                                selected = prefs.cornerStyle == corner,
                                onClick = { scope.launch { prefsManager.setCornerStyle(corner) } },
                                label = { Text(corner.label) },
                                modifier = Modifier.testTag("settings_corner_${corner.name.lowercase()}")
                            )
                        }
                    }

                    Text("UI DENSITY", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        UiDensity.entries.forEach { density ->
                            FilterChip(
                                selected = prefs.uiDensity == density,
                                onClick = { scope.launch { prefsManager.setUiDensity(density) } },
                                label = { Text(density.label) },
                                modifier = Modifier.testTag("settings_density_${density.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }

        // Accessibility & Editor Defaults
        item {
            MonoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("ACCESSIBILITY & EDITOR", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Font Scale", style = MaterialTheme.typography.bodyMedium, color = colors.primaryText)
                        Text("${(prefs.fontScale * 100).toInt()}%", style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoCodeFont), color = colors.accent)
                    }
                    Slider(
                        value = prefs.fontScale,
                        onValueChange = { s -> scope.launch { prefsManager.setFontScale(s) } },
                        valueRange = 0.85f..1.30f
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Reduced Motion", style = MaterialTheme.typography.bodyMedium, color = colors.primaryText)
                            Text("Minimize transitions and motion effects", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                        }
                        Switch(
                            checked = prefs.reducedMotion,
                            onCheckedChange = { scope.launch { prefsManager.setReducedMotion(it) } }
                        )
                    }

                    Text("DEFAULT PAGE SIZE", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PageSizePreset.entries.forEach { preset ->
                            FilterChip(
                                selected = prefs.defaultPageSize == preset,
                                onClick = { scope.launch { prefsManager.setDefaultPageSize(preset) } },
                                label = { Text(preset.name) }
                            )
                        }
                    }
                }
            }
        }

        // Local Backup & Restore
        item {
            MonoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("LOCAL BACKUP & RESTORE", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                    Text(
                        text = "Export all local documents and metadata into a verified .mobackup.zip archive on your device or external storage.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onCreateLocalBackup,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                            modifier = Modifier.testTag("settings_local_backup_button")
                        ) {
                            Icon(Icons.Outlined.Backup, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Quick Backup")
                        }
                        OutlinedButton(
                            onClick = {
                                createBackupLauncher.launch("MonoOffice_Backup_${System.currentTimeMillis()}.mobackup.zip")
                            }
                        ) {
                            Text("Save to Folder...")
                        }
                    }
                    OutlinedButton(
                        onClick = { restoreBackupLauncher.launch(arrayOf("application/zip", "*/*")) },
                        modifier = Modifier.testTag("settings_restore_backup_button")
                    ) {
                        Icon(Icons.Outlined.Restore, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Restore from Backup Archive")
                    }

                    if (dashboardState.backups.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text("RECENT BACKUPS", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                        dashboardState.backups.take(5).forEach { b ->
                            Text(
                                text = "• ${b.destinationLabel} (${b.documentCount} docs, ${Formatter.formatShortFileSize(context, b.totalBytes)})",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.primaryText
                            )
                        }
                    }
                }
            }
        }

        // Privacy & Philosophy Verification
        item {
            MonoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Lock, null, tint = colors.success)
                        Text("Privacy & Open-Source Guarantee", style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                    }
                    Text(
                        text = "• Mono Office V1.0 (build #1) (Apache License 2.0)\n" +
                            "• 6 Core Apps: MonoDocs, MonoSheet, MonoSlides, MonoNotes, MonoPublish, MonoData\n" +
                            "• Zero INTERNET permission in AndroidManifest.xml\n" +
                            "• Zero ads, zero subscriptions, zero telemetry\n" +
                            "• Documents stored locally as SHA-256 verified packages (.modoc, .mosheet, .moslide, .monote, .mopub.zip, .db)",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                }
            }
        }
    }
}
