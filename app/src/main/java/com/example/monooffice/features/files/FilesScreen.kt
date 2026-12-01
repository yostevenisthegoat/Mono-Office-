package com.example.monooffice.features.files

import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoCodeFont
import com.example.monooffice.core.designsystem.MonoEmptyState
import com.example.monooffice.core.designsystem.MonoSurfaceCard
import com.example.monooffice.core.model.DocumentMetadata
import com.example.monooffice.core.model.MonoDocumentType
import com.example.monooffice.features.home.DashboardUiState
import com.example.monooffice.features.home.DocumentListRow

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilesScreen(
    state: DashboardUiState,
    onSelectFolder: (String?) -> Unit,
    onSelectTypeFilter: (MonoDocumentType?) -> Unit,
    onCreateFolder: (String) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onImportViaSaf: () -> Unit,
    onOpenDocument: (DocumentMetadata) -> Unit,
    onToggleStar: (DocumentMetadata) -> Unit,
    onRename: (String, String) -> Unit,
    onDuplicate: (String) -> Unit,
    onMoveToFolder: (String, String?) -> Unit,
    onMoveToTrash: (String) -> Unit
) {
    val colors = LocalMonoColors.current
    val context = LocalContext.current
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<DocumentMetadata?>(null) }
    var moveTarget by remember { mutableStateOf<DocumentMetadata?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column {
                Text("Mono Files", style = MaterialTheme.typography.headlineMedium, color = colors.primaryText)
                Text(
                    text = "Local app storage + Storage Access Framework",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { showNewFolderDialog = true },
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.testTag("new_folder_button")
                ) {
                    Icon(Icons.Outlined.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Folder")
                }
                Button(
                    onClick = onImportViaSaf,
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                    modifier = Modifier.testTag("files_import_button")
                ) {
                    Icon(Icons.Outlined.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import")
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Storage Overview Card
        MonoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StorageStat("Documents", Formatter.formatShortFileSize(context, state.storageOverview.documentsBytes))
                StorageStat("Versions", Formatter.formatShortFileSize(context, state.storageOverview.versionsBytes))
                StorageStat("Backups", Formatter.formatShortFileSize(context, state.storageOverview.backupsBytes))
                StorageStat("Files", state.storageOverview.documentCount.toString())
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Folder Bar
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = state.selectedFolderId == null,
                    onClick = { onSelectFolder(null) },
                    label = { Text("All Folders") }
                )
            }
            items(state.folders, key = { it.id }) { folder ->
                FilterChip(
                    selected = state.selectedFolderId == folder.id,
                    onClick = { onSelectFolder(folder.id) },
                    label = { Text(folder.name) },
                    leadingIcon = { Icon(Icons.Outlined.Folder, null, modifier = Modifier.size(16.dp)) },
                    trailingIcon = {
                        Box(
                            modifier = Modifier
                                .clickable { onDeleteFolder(folder.id) }
                                .padding(8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Outlined.Delete,
                                contentDescription = "Delete folder",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // File Type Filter
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = state.typeFilter == null,
                    onClick = { onSelectTypeFilter(null) },
                    label = { Text("All Types") }
                )
            }
            items(MonoDocumentType.entries) { type ->
                FilterChip(
                    selected = state.typeFilter == type,
                    onClick = { onSelectTypeFilter(if (state.typeFilter == type) null else type) },
                    label = { Text(".${type.extension}") }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (state.activeDocs.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                MonoEmptyState(
                    icon = Icons.Outlined.FolderOpen,
                    title = "Folder is empty",
                    subtitle = "Import .modoc, .mosheet, .moslide, .monote, .docx, .odt, .rtf, .txt, or .csv files via Storage Access Framework.",
                    actionLabel = "Import Local File",
                    onAction = onImportViaSaf
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.activeDocs, key = { it.id }) { doc ->
                    DocumentListRow(
                        doc = doc,
                        isTrash = false,
                        onOpen = { onOpenDocument(doc) },
                        onToggleStar = { onToggleStar(doc) },
                        onRename = { renameTarget = doc },
                        onDuplicate = { onDuplicate(doc.id) },
                        onMove = { moveTarget = doc },
                        onTrash = { onMoveToTrash(doc.id) },
                        onRestore = {},
                        onDeleteForever = {}
                    )
                }
            }
        }
    }

    if (showNewFolderDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text("Create Local Folder") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Folder name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) onCreateFolder(name.trim())
                    showNewFolderDialog = false
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancel") }
            }
        )
    }

    renameTarget?.let { doc ->
        var newTitle by remember(doc.id) { mutableStateOf(doc.title) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Document") },
            text = {
                OutlinedTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newTitle.isNotBlank()) onRename(doc.id, newTitle.trim())
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }

    moveTarget?.let { doc ->
        AlertDialog(
            onDismissRequest = { moveTarget = null },
            title = { Text("Move to Folder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = {
                        onMoveToFolder(doc.id, null)
                        moveTarget = null
                    }) {
                        Text(if (doc.folderId == null) "• Root Workspace (Current)" else "Root Workspace")
                    }
                    state.folders.forEach { f ->
                        TextButton(onClick = {
                            onMoveToFolder(doc.id, f.id)
                            moveTarget = null
                        }) {
                            Text(if (doc.folderId == f.id) "• ${f.name} (Current)" else f.name)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { moveTarget = null }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun StorageStat(label: String, value: String) {
    val colors = LocalMonoColors.current
    Column {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoCodeFont),
            color = colors.primaryText
        )
    }
}
