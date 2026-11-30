package com.example.monooffice.features.home

import android.text.format.Formatter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.LocalMonoStyle
import com.example.monooffice.core.designsystem.MonoCodeFont
import com.example.monooffice.core.designsystem.MonoEmptyState
import com.example.monooffice.core.designsystem.MonoOfflineBadge
import com.example.monooffice.core.designsystem.MonoSurfaceCard
import com.example.monooffice.core.designsystem.MonoTagChip
import com.example.monooffice.core.model.DocumentMetadata
import com.example.monooffice.core.model.FolderMetadata
import com.example.monooffice.core.model.MonoDocumentType
import com.example.monooffice.core.model.SortOrder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    state: DashboardUiState,
    isGridView: Boolean,
    activeFilter: DashboardFilter,
    onFilterChange: (DashboardFilter) -> Unit,
    onSearchChange: (String) -> Unit,
    onSortChange: (SortOrder) -> Unit,
    onToggleGridView: () -> Unit,
    onCreateNew: (MonoDocumentType, String) -> Unit,
    onOpenDocument: (DocumentMetadata) -> Unit,
    onOpenPdfPicker: () -> Unit,
    onImportFile: () -> Unit,
    onOpenTool: (String) -> Unit,
    onToggleStar: (DocumentMetadata) -> Unit,
    onRename: (String, String) -> Unit,
    onDuplicate: (String) -> Unit,
    onMoveToFolder: (String, String?) -> Unit,
    onMoveToTrash: (String) -> Unit,
    onRestoreFromTrash: (String) -> Unit,
    onDeletePermanently: (String) -> Unit,
    onDismissBanner: () -> Unit
) {
    val colors = LocalMonoColors.current
    val style = LocalMonoStyle.current
    val context = LocalContext.current

    var createDialogType by remember { mutableStateOf<MonoDocumentType?>(null) }
    var renameTarget by remember { mutableStateOf<DocumentMetadata?>(null) }
    var moveTarget by remember { mutableStateOf<DocumentMetadata?>(null) }
    var sortMenuOpen by remember { mutableStateOf(false) }

    val displayedDocs = when (activeFilter) {
        DashboardFilter.HOME, DashboardFilter.RECENT -> state.activeDocs
        DashboardFilter.STARRED -> state.starredDocs
        DashboardFilter.TRASH -> state.trashedDocs
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        // Top Welcome + Offline Status
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when (activeFilter) {
                        DashboardFilter.HOME -> "Workspace"
                        DashboardFilter.RECENT -> "Recent Documents"
                        DashboardFilter.STARRED -> "Starred Documents"
                        DashboardFilter.TRASH -> "Trash"
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.primaryText
                )
                Text(
                    text = "Your office. Your device. Your data.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText
                )
            }
            MonoOfflineBadge()
        }

        if (state.statusBanner != null) {
            Spacer(modifier = Modifier.height(10.dp))
            MonoSurfaceCard(
                elevated = true,
                borderColor = colors.accent.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = state.statusBanner,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.primaryText,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismissBanner, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Outlined.Close, contentDescription = "Dismiss", tint = colors.secondaryText, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Search + View/Sort Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                modifier = Modifier
                    .weight(1f)
                    .testTag("dashboard_search_input"),
                placeholder = { Text("Search local documents...", style = MaterialTheme.typography.bodyMedium) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = "Search", tint = colors.secondaryText) },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear search", tint = colors.secondaryText)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(style.buttonRadius)
            )

            Box {
                Surface(
                    shape = RoundedCornerShape(style.buttonRadius),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { sortMenuOpen = true }
                        .testTag("sort_button")
                ) {
                    Box(modifier = Modifier.padding(12.dp), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Sort, contentDescription = "Sort documents", tint = colors.primaryText, modifier = Modifier.size(20.dp))
                    }
                }
                DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                    SortOrder.entries.forEach { order ->
                        DropdownMenuItem(
                            text = { Text(order.label) },
                            onClick = {
                                onSortChange(order)
                                sortMenuOpen = false
                            }
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(style.buttonRadius),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onToggleGridView)
                    .testTag("toggle_view_button")
            ) {
                Box(modifier = Modifier.padding(12.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isGridView) Icons.AutoMirrored.Outlined.List else Icons.Outlined.GridView,
                        contentDescription = if (isGridView) "Switch to list view" else "Switch to grid view",
                        tint = colors.primaryText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Filter Chips (for compact switching between Home / Recent / Starred / Trash)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(DashboardFilter.entries) { filter ->
                FilterChip(
                    selected = activeFilter == filter,
                    onClick = { onFilterChange(filter) },
                    label = { Text(filter.label) },
                    modifier = Modifier.testTag("filter_${filter.name.lowercase()}")
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (activeFilter == DashboardFilter.HOME) {
            // Quick Create Strip
            Text(
                text = "QUICK CREATE",
                style = MaterialTheme.typography.labelSmall,
                color = colors.secondaryText
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    QuickCreateCard(
                        title = "Document",
                        subtitle = ".modoc",
                        icon = Icons.Outlined.Description,
                        accent = colors.writerAccent,
                        testTag = "quick_create_writer",
                        onClick = { createDialogType = MonoDocumentType.WRITER }
                    )
                }
                item {
                    QuickCreateCard(
                        title = "Spreadsheet",
                        subtitle = ".mosheet",
                        icon = Icons.Outlined.TableChart,
                        accent = colors.sheetsAccent,
                        testTag = "quick_create_sheets",
                        onClick = { createDialogType = MonoDocumentType.SHEETS }
                    )
                }
                item {
                    QuickCreateCard(
                        title = "Presentation",
                        subtitle = ".moslide",
                        icon = Icons.Outlined.Slideshow,
                        accent = colors.slidesAccent,
                        testTag = "quick_create_slides",
                        onClick = { createDialogType = MonoDocumentType.SLIDES }
                    )
                }
                item {
                    QuickCreateCard(
                        title = "Notebook",
                        subtitle = ".monote",
                        icon = Icons.Outlined.EditNote,
                        accent = colors.notebookAccent,
                        testTag = "quick_create_notebook",
                        onClick = { createDialogType = MonoDocumentType.NOTEBOOK }
                    )
                }
                item {
                    QuickCreateCard(
                        title = "Open PDF",
                        subtitle = "Viewer",
                        icon = Icons.Outlined.PictureAsPdf,
                        accent = colors.pdfAccent,
                        testTag = "quick_open_pdf",
                        onClick = onOpenPdfPicker
                    )
                }
                item {
                    QuickCreateCard(
                        title = "Import",
                        subtitle = "ODT/DOCX/CSV",
                        icon = Icons.Outlined.FileOpen,
                        accent = colors.accent,
                        testTag = "quick_import_file",
                        onClick = onImportFile
                    )
                }
                item {
                    QuickCreateCard(
                        title = "Mono Tasks",
                        subtitle = "Checklist",
                        icon = Icons.Outlined.CheckBox,
                        accent = colors.tasksAccent,
                        testTag = "quick_open_tasks",
                        onClick = { onOpenTool("tasks") }
                    )
                }
                item {
                    QuickCreateCard(
                        title = "Mono Math",
                        subtitle = "Calc & Graph",
                        icon = Icons.Outlined.Calculate,
                        accent = colors.mathAccent,
                        testTag = "quick_open_math",
                        onClick = { onOpenTool("math") }
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // Modern Visual Studio Banner + Storage Summary on Home
        if (activeFilter == DashboardFilter.HOME && state.searchQuery.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .clip(RoundedCornerShape(style.cardRadius))
                    .border(1.dp, colors.borderStrong, RoundedCornerShape(style.cardRadius))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_workspace_hero),
                    contentDescription = "MonoOffice Workspace Banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xE60E1015),
                                    Color(0x990E1015),
                                    Color(0x440E1015)
                                )
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "MonoOffice v1.1 Studio",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color(0xFFF5F7FA)
                        )
                        Text(
                            text = "${state.storageOverview.documentCount} local document(s) • 20 offline apps",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD0D5E0)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(style.buttonRadius),
                        color = Color(0xCC1B1E26),
                        border = BorderStroke(1.dp, Color(0x55FFFFFF))
                    ) {
                        Text(
                            text = Formatter.formatShortFileSize(context, state.storageOverview.totalBytes),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoCodeFont),
                            color = Color(0xFFF5F7FA),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Document List or Grid
        if (displayedDocs.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                MonoEmptyState(
                    icon = if (activeFilter == DashboardFilter.TRASH) Icons.Outlined.Delete else Icons.Outlined.Description,
                    title = when (activeFilter) {
                        DashboardFilter.STARRED -> "No starred documents"
                        DashboardFilter.TRASH -> "Trash is empty"
                        else -> if (state.searchQuery.isNotBlank()) "No matching documents" else "No local documents yet"
                    },
                    subtitle = when (activeFilter) {
                        DashboardFilter.STARRED -> "Star important files to keep them pinned here offline."
                        DashboardFilter.TRASH -> "Deleted documents stay here until permanently removed."
                        else -> "Create a Writer document, Sheet, Slide deck, or Notebook stored 100% on your device."
                    },
                    actionLabel = if (activeFilter == DashboardFilter.HOME || activeFilter == DashboardFilter.RECENT) "New Writer Document" else null,
                    onAction = if (activeFilter == DashboardFilter.HOME || activeFilter == DashboardFilter.RECENT) {
                        { createDialogType = MonoDocumentType.WRITER }
                    } else null,
                    actionTestTag = "empty_new_doc_button",
                    illustrationResId = if (activeFilter == DashboardFilter.HOME && state.searchQuery.isEmpty()) R.drawable.img_empty_workspace else null
                )
            }
        } else if (isGridView) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 164.dp),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(displayedDocs, key = { it.id }) { doc ->
                    DocumentGridCard(
                        doc = doc,
                        isTrash = activeFilter == DashboardFilter.TRASH,
                        onOpen = { onOpenDocument(doc) },
                        onToggleStar = { onToggleStar(doc) },
                        onRename = { renameTarget = doc },
                        onDuplicate = { onDuplicate(doc.id) },
                        onMove = { moveTarget = doc },
                        onTrash = { onMoveToTrash(doc.id) },
                        onRestore = { onRestoreFromTrash(doc.id) },
                        onDeleteForever = { onDeletePermanently(doc.id) }
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(displayedDocs, key = { it.id }) { doc ->
                    DocumentListRow(
                        doc = doc,
                        isTrash = activeFilter == DashboardFilter.TRASH,
                        onOpen = { onOpenDocument(doc) },
                        onToggleStar = { onToggleStar(doc) },
                        onRename = { renameTarget = doc },
                        onDuplicate = { onDuplicate(doc.id) },
                        onMove = { moveTarget = doc },
                        onTrash = { onMoveToTrash(doc.id) },
                        onRestore = { onRestoreFromTrash(doc.id) },
                        onDeleteForever = { onDeletePermanently(doc.id) }
                    )
                }
            }
        }
    }

    createDialogType?.let { type ->
        NewDocumentDialog(
            type = type,
            onDismiss = { createDialogType = null },
            onConfirm = { title ->
                createDialogType = null
                onCreateNew(type, title)
            }
        )
    }

    renameTarget?.let { doc ->
        RenameDialog(
            initialTitle = doc.title,
            onDismiss = { renameTarget = null },
            onConfirm = { newTitle ->
                renameTarget = null
                onRename(doc.id, newTitle)
            }
        )
    }

    moveTarget?.let { doc ->
        MoveFolderDialog(
            folders = state.folders,
            currentFolderId = doc.folderId,
            onDismiss = { moveTarget = null },
            onSelect = { folderId ->
                moveTarget = null
                onMoveToFolder(doc.id, folderId)
            }
        )
    }
}

@Composable
private fun QuickCreateCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val colors = LocalMonoColors.current
    MonoSurfaceCard(
        onClick = onClick,
        modifier = Modifier
            .width(126.dp)
            .testTag(testTag)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val style = LocalMonoStyle.current
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(style.buttonRadius))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                }
                Icon(Icons.Outlined.Add, contentDescription = null, tint = colors.secondaryText, modifier = Modifier.size(16.dp))
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoCodeFont),
                color = colors.secondaryText,
                maxLines = 1
            )
        }
    }
}

@Composable
fun DocumentListRow(
    doc: DocumentMetadata,
    isTrash: Boolean,
    onOpen: () -> Unit,
    onToggleStar: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onMove: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    val colors = LocalMonoColors.current
    val style = LocalMonoStyle.current
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }
    val accent = accentForType(doc.type)

    MonoSurfaceCard(
        onClick = { if (!isTrash) onOpen() },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("doc_row_${doc.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(style.buttonRadius))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(iconForType(doc.type), contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = doc.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    MonoTagChip(label = ".${doc.type.extension}", accent = accent)
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${formatTimestamp(doc.updatedAt)} • ${Formatter.formatShortFileSize(context, doc.sizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                    maxLines = 1
                )
            }
            if (!isTrash) {
                IconButton(onClick = onToggleStar, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(
                        imageVector = if (doc.isStarred) Icons.Filled.Star else Icons.Outlined.StarOutline,
                        contentDescription = if (doc.isStarred) "Unstar" else "Star",
                        tint = if (doc.isStarred) colors.warning else colors.secondaryText
                    )
                }
            }
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Outlined.MoreVert, contentDescription = "Document options", tint = colors.secondaryText)
                }
                DocumentContextMenu(
                    expanded = menuOpen,
                    isTrash = isTrash,
                    onDismiss = { menuOpen = false },
                    onOpen = onOpen,
                    onRename = onRename,
                    onDuplicate = onDuplicate,
                    onMove = onMove,
                    onTrash = onTrash,
                    onRestore = onRestore,
                    onDeleteForever = onDeleteForever
                )
            }
        }
    }
}

@Composable
fun DocumentGridCard(
    doc: DocumentMetadata,
    isTrash: Boolean,
    onOpen: () -> Unit,
    onToggleStar: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onMove: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    val colors = LocalMonoColors.current
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }
    val accent = accentForType(doc.type)

    MonoSurfaceCard(
        onClick = { if (!isTrash) onOpen() },
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MonoTagChip(label = doc.type.shortBadge, accent = accent)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!isTrash) {
                        IconButton(onClick = onToggleStar, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = if (doc.isStarred) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                contentDescription = "Star",
                                tint = if (doc.isStarred) colors.warning else colors.secondaryText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Outlined.MoreVert, contentDescription = "Options", tint = colors.secondaryText, modifier = Modifier.size(18.dp))
                        }
                        DocumentContextMenu(
                            expanded = menuOpen,
                            isTrash = isTrash,
                            onDismiss = { menuOpen = false },
                            onOpen = onOpen,
                            onRename = onRename,
                            onDuplicate = onDuplicate,
                            onMove = onMove,
                            onTrash = onTrash,
                            onRestore = onRestore,
                            onDeleteForever = onDeleteForever
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = doc.title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.primaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = doc.previewSnippet,
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "${formatTimestamp(doc.updatedAt)} • ${Formatter.formatShortFileSize(context, doc.sizeBytes)}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.disabledText,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun DocumentContextMenu(
    expanded: Boolean,
    isTrash: Boolean,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onMove: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (!isTrash) {
            DropdownMenuItem(
                text = { Text("Open") },
                leadingIcon = { Icon(Icons.Outlined.FileOpen, null) },
                onClick = { onDismiss(); onOpen() }
            )
            DropdownMenuItem(
                text = { Text("Rename") },
                leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, null) },
                onClick = { onDismiss(); onRename() }
            )
            DropdownMenuItem(
                text = { Text("Duplicate") },
                leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
                onClick = { onDismiss(); onDuplicate() }
            )
            DropdownMenuItem(
                text = { Text("Move to Folder") },
                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.DriveFileMove, null) },
                onClick = { onDismiss(); onMove() }
            )
            DropdownMenuItem(
                text = { Text("Move to Trash") },
                leadingIcon = { Icon(Icons.Outlined.Delete, null) },
                onClick = { onDismiss(); onTrash() }
            )
        } else {
            DropdownMenuItem(
                text = { Text("Restore") },
                leadingIcon = { Icon(Icons.Outlined.RestoreFromTrash, null) },
                onClick = { onDismiss(); onRestore() }
            )
            DropdownMenuItem(
                text = { Text("Delete Permanently") },
                leadingIcon = { Icon(Icons.Outlined.DeleteForever, null) },
                onClick = { onDismiss(); onDeleteForever() }
            )
        }
    }
}

@Composable
fun NewDocumentDialog(
    type: MonoDocumentType,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var title by remember { mutableStateOf("Untitled ${type.displayName.removePrefix("Mono ")}") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New ${type.displayName}") },
        text = {
            Column {
                Text(
                    text = "Saved locally in .${type.extension} package format.",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("new_doc_title_input")
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(title) },
                modifier = Modifier.testTag("confirm_create_doc")
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun RenameDialog(
    initialTitle: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var title by remember { mutableStateOf(initialTitle) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename Document") },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(title) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun MoveFolderDialog(
    folders: List<FolderMetadata>,
    currentFolderId: String?,
    onDismiss: () -> Unit,
    onSelect: (String?) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Move to Folder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = { onSelect(null) }) {
                    Text(if (currentFolderId == null) "• Root Workspace (Current)" else "Root Workspace")
                }
                folders.forEach { f ->
                    TextButton(onClick = { onSelect(f.id) }) {
                        Text(if (currentFolderId == f.id) "• ${f.name} (Current)" else f.name)
                    }
                }
                if (folders.isEmpty()) {
                    Text(
                        text = "Create folders in My Files to organize documents.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun accentForType(type: MonoDocumentType): Color {
    val colors = LocalMonoColors.current
    return when (type) {
        MonoDocumentType.WRITER -> colors.writerAccent
        MonoDocumentType.SHEETS -> colors.sheetsAccent
        MonoDocumentType.SLIDES -> colors.slidesAccent
        MonoDocumentType.NOTEBOOK -> colors.notebookAccent
    }
}

fun iconForType(type: MonoDocumentType): ImageVector = when (type) {
    MonoDocumentType.WRITER -> Icons.Outlined.Description
    MonoDocumentType.SHEETS -> Icons.Outlined.TableChart
    MonoDocumentType.SLIDES -> Icons.Outlined.Slideshow
    MonoDocumentType.NOTEBOOK -> Icons.Outlined.EditNote
}

private fun formatTimestamp(millis: Long): String {
    val sdf = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
    return sdf.format(Date(millis))
}
