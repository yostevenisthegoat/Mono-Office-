package com.example.monooffice.features.settings

import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.monooffice.core.designsystem.AccentOption
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoCodeFont
import com.example.monooffice.core.designsystem.MonoSurfaceCard
import com.example.monooffice.core.designsystem.ThemeMode
import com.example.monooffice.core.preferences.MonoPreferencesManager
import com.example.monooffice.core.preferences.MonoUserPreferences
import com.example.monooffice.engines.monodoc.PageSizePreset
import com.example.monooffice.features.home.DashboardUiState
import kotlinx.coroutines.launch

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
                Text("Customize theme, accessibility, autosave, and local backups.", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
            }
        }

        // Theme Mode
        item {
            MonoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("APPEARANCE", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = prefs.themeMode == mode,
                                onClick = { scope.launch { prefsManager.setThemeMode(mode) } },
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("settings_theme_${mode.name.lowercase()}")
                            )
                        }
                    }

                    Text("ACCENT COLOR", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AccentOption.entries) { opt ->
                            FilterChip(
                                selected = prefs.accentOption == opt,
                                onClick = { scope.launch { prefsManager.setAccentOption(opt) } },
                                label = { Text(opt.label) }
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        text = "• MonoOffice v0.1.0 (Apache License 2.0)\n" +
                            "• Zero INTERNET permission in AndroidManifest.xml\n" +
                            "• Zero ads, zero subscriptions, zero telemetry\n" +
                            "• Documents stored locally as SHA-256 verified ZIP packages (.modoc, .mosheet, .moslide, .monote)",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                }
            }
        }
    }
}
