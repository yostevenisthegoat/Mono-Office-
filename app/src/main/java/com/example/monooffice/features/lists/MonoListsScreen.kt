package com.example.monooffice.features.lists

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TableRows
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.monooffice.core.database.MonoListEntity
import com.example.monooffice.core.database.MonoListRowEntity
import com.example.monooffice.core.database.SuiteRepository
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoCodeFont
import com.example.monooffice.core.designsystem.MonoEmptyState
import com.example.monooffice.core.designsystem.MonoSurfaceCard
import com.example.monooffice.core.designsystem.MonoTagChip
import com.example.monooffice.features.suite.SuiteTopBar
import com.example.monooffice.features.suite.writeTextToUri
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.util.UUID

private enum class ListViewMode(val label: String) {
    GRID("Grid"),
    BOARD("Board"),
    GALLERY("Gallery")
}

@Composable
fun MonoListsScreen(
    suiteRepository: SuiteRepository,
    onNavigateBack: () -> Unit
) {
    val colors = LocalMonoColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lists by suiteRepository.allMonoLists.collectAsStateWithLifecycle(initialValue = emptyList())

    BackHandler(onBack = onNavigateBack)

    var selectedListId by remember { mutableStateOf<String?>(null) }
    var viewMode by remember { mutableStateOf(ListViewMode.GRID) }
    var searchQuery by remember { mutableStateOf("") }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    var showNewListDialog by remember { mutableStateOf(false) }
    var showAddColDialog by remember { mutableStateOf(false) }
    var editingRow by remember { mutableStateOf<MonoListRowEntity?>(null) }
    var showRowDialog by remember { mutableStateOf(false) }

    LaunchedEffect(lists) {
        if (lists.isEmpty()) {
            val (starter, _) = MonoListsCodec.buildTemplateList(suiteRepository.moshi, ListTemplatePreset.ISSUE_TRACKER, "Team Issue Tracker")
            suiteRepository.upsertMonoList(starter)
            selectedListId = starter.id
        } else if (selectedListId == null || lists.none { it.id == selectedListId }) {
            selectedListId = lists.first().id
        }
    }

    val currentList: MonoListEntity? = lists.find { it.id == selectedListId }
    val columns = remember(currentList) {
        currentList?.let { MonoListsCodec.decodeColumns(suiteRepository.moshi, it.columnsJson) }.orEmpty()
    }
    val rawRows by (currentList?.let { suiteRepository.observeListRows(it.id) } ?: flowOf(emptyList()))
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val decodedRows = remember(rawRows) {
        rawRows.map { it to MonoListsCodec.decodeCells(suiteRepository.moshi, it.cellsJson) }
    }
    val filteredRows = remember(decodedRows, searchQuery) {
        if (searchQuery.isBlank()) decodedRows
        else decodedRows.filter { (_, cells) ->
            cells.values.any { v -> v.contains(searchQuery, ignoreCase = true) }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null && currentList != null) {
            val csv = MonoListsCodec.exportListToCsv(columns, filteredRows.map { it.second })
            statusNotice = if (writeTextToUri(context, uri, csv)) "Exported ${filteredRows.size} row(s) to CSV." else "CSV export failed."
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            SuiteTopBar(
                title = "Mono Lists",
                subtitle = "${currentList?.name ?: "Lists"} • ${filteredRows.size} item(s)",
                onNavigateBack = onNavigateBack,
                backTestTag = "lists_back_button"
            ) {
                IconButton(onClick = { showAddColDialog = true }, enabled = currentList != null) {
                    Icon(Icons.Outlined.ViewColumn, "Add Column", tint = colors.primaryText)
                }
                IconButton(
                    onClick = { exportCsvLauncher.launch("${currentList?.name ?: "MonoList"}.csv") },
                    enabled = currentList != null
                ) {
                    Icon(Icons.Outlined.Download, "Export CSV", tint = colors.primaryText)
                }
            }

            // Lists selector bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = false,
                    onClick = { showNewListDialog = true },
                    leadingIcon = { Icon(Icons.Outlined.Add, null, modifier = Modifier.size(16.dp)) },
                    label = { Text("New List") }
                )
                lists.forEach { l ->
                    FilterChip(
                        selected = l.id == currentList?.id,
                        onClick = { selectedListId = l.id },
                        label = { Text(l.name) },
                        trailingIcon = if (l.id == currentList?.id && lists.size > 1) {
                            {
                                IconButton(
                                    onClick = { scope.launch { suiteRepository.deleteMonoList(l.id) } },
                                    modifier = Modifier.size(20.dp)
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, "Delete list", modifier = Modifier.size(15.dp))
                                }
                            }
                        } else null
                    )
                }
            }

            // View switcher + Search
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ListViewMode.entries.forEach { mode ->
                    FilterChip(
                        selected = viewMode == mode,
                        onClick = { viewMode = mode },
                        label = { Text(mode.label) }
                    )
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Filter list rows...") },
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)
            )

            statusNotice?.let { msg ->
                Text(msg, style = MaterialTheme.typography.labelSmall, color = colors.accent, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
            }

            if (filteredRows.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    MonoEmptyState(
                        icon = Icons.Outlined.TableRows,
                        title = "No list items yet",
                        subtitle = "Track issues, inventory, expenses, or structured workflows locally in Grid, Board, or Gallery view.",
                        actionLabel = "Add Item",
                        onAction = { editingRow = null; showRowDialog = true },
                        actionTestTag = "lists_empty_add_button"
                    )
                }
            } else {
                when (viewMode) {
                    ListViewMode.GRID -> {
                        LazyColumn(
                            modifier = Modifier.weight(1f).padding(horizontal = 14.dp),
                            contentPadding = PaddingValues(top = 6.dp, bottom = 84.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .background(colors.secondaryBackground, RoundedCornerShape(6.dp))
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    columns.forEach { col ->
                                        Text(
                                            col.name.uppercase(),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = colors.secondaryText,
                                            modifier = Modifier.width(120.dp)
                                        )
                                    }
                                }
                            }
                            items(filteredRows, key = { it.first.id }) { (rowEntity, cells) ->
                                MonoSurfaceCard(
                                    onClick = { editingRow = rowEntity; showRowDialog = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState())
                                            .padding(horizontal = 10.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        columns.forEach { col ->
                                            val value = cells[col.id].orEmpty().ifBlank { "—" }
                                            Text(
                                                text = if (col.type == ListColumnType.CURRENCY && value != "—" && !value.startsWith("$")) "$$value" else value,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontFamily = if (col.type == ListColumnType.CURRENCY || col.type == ListColumnType.DATE) MonoCodeFont else MaterialTheme.typography.bodySmall.fontFamily
                                                ),
                                                color = colors.primaryText,
                                                modifier = Modifier.width(120.dp)
                                            )
                                        }
                                        IconButton(onClick = { scope.launch { suiteRepository.deleteMonoListRow(rowEntity.id) } }) {
                                            Icon(Icons.Outlined.DeleteOutline, "Delete row", tint = colors.danger, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    ListViewMode.BOARD -> {
                        val groupCol = columns.firstOrNull { it.type == ListColumnType.STATUS || it.type == ListColumnType.CHOICE }
                            ?: columns.firstOrNull()
                        val buckets = if (groupCol != null) {
                            filteredRows.groupBy { (_, cells) -> cells[groupCol.id].orEmpty().ifBlank { "Unassigned" } }
                        } else emptyMap()

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            buckets.forEach { (bucketName, bucketRows) ->
                                MonoSurfaceCard(modifier = Modifier.width(250.dp)) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(bucketName, style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                                            MonoTagChip(label = "${bucketRows.size}", accent = colors.accent)
                                        }
                                        bucketRows.forEach { (rowEntity, cells) ->
                                            Surface(
                                                color = colors.secondaryBackground,
                                                shape = RoundedCornerShape(8.dp),
                                                border = BorderStroke(1.dp, colors.border),
                                                modifier = Modifier.fillMaxWidth().clickable {
                                                    editingRow = rowEntity
                                                    showRowDialog = true
                                                }
                                            ) {
                                                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                    val primaryVal = columns.firstOrNull()?.let { cells[it.id] }.orEmpty().ifBlank { "Untitled" }
                                                    Text(primaryVal, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = colors.primaryText)
                                                    columns.drop(1).filter { it.id != groupCol?.id }.take(2).forEach { c ->
                                                        val v = cells[c.id].orEmpty()
                                                        if (v.isNotBlank()) {
                                                            Text("${c.name}: $v", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    ListViewMode.GALLERY -> {
                        LazyColumn(
                            modifier = Modifier.weight(1f).padding(horizontal = 14.dp),
                            contentPadding = PaddingValues(top = 6.dp, bottom = 84.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filteredRows, key = { it.first.id }) { (rowEntity, cells) ->
                                MonoSurfaceCard(
                                    onClick = { editingRow = rowEntity; showRowDialog = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        val titleVal = columns.firstOrNull()?.let { cells[it.id] }.orEmpty().ifBlank { "Untitled" }
                                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Text(titleVal, style = MaterialTheme.typography.titleSmall, color = colors.primaryText, modifier = Modifier.weight(1f))
                                            IconButton(onClick = { scope.launch { suiteRepository.deleteMonoListRow(rowEntity.id) } }) {
                                                Icon(Icons.Outlined.DeleteOutline, "Delete", tint = colors.danger, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            columns.drop(1).forEach { c ->
                                                val v = cells[c.id].orEmpty()
                                                if (v.isNotBlank()) {
                                                    MonoTagChip(label = "${c.name}: $v", accent = colors.accent)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (currentList != null) {
            FloatingActionButton(
                onClick = { editingRow = null; showRowDialog = true },
                containerColor = colors.accent,
                contentColor = colors.onAccent,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp)
                    .testTag("lists_add_row_fab")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Add List Item")
            }
        }
    }

    if (showNewListDialog) {
        var name by remember { mutableStateOf("") }
        var preset by remember { mutableStateOf(ListTemplatePreset.ISSUE_TRACKER) }
        AlertDialog(
            onDismissRequest = { showNewListDialog = false },
            title = { Text("Create New List") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("List Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("TEMPLATE", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                    ListTemplatePreset.entries.forEach { p ->
                        FilterChip(selected = preset == p, onClick = { preset = p }, label = { Text(p.label) })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val (entity, _) = MonoListsCodec.buildTemplateList(suiteRepository.moshi, preset, name.trim())
                        scope.launch {
                            suiteRepository.upsertMonoList(entity)
                            selectedListId = entity.id
                        }
                        showNewListDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showNewListDialog = false }) { Text("Cancel") } }
        )
    }

    if (showAddColDialog && currentList != null) {
        var colName by remember { mutableStateOf("") }
        var colType by remember { mutableStateOf(ListColumnType.TEXT) }
        var optionsStr by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddColDialog = false },
            title = { Text("Add Typed Column") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = colName, onValueChange = { colName = it }, label = { Text("Column Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ListColumnType.entries.forEach { t ->
                            FilterChip(selected = colType == t, onClick = { colType = t }, label = { Text(t.label) })
                        }
                    }
                    if (colType == ListColumnType.CHOICE || colType == ListColumnType.STATUS) {
                        OutlinedTextField(
                            value = optionsStr,
                            onValueChange = { optionsStr = it },
                            label = { Text("Options (comma separated)") },
                            placeholder = { Text("Open, Active, Closed") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = colName.isNotBlank(),
                    onClick = {
                        val newCol = MonoListColumn(
                            name = colName.trim(),
                            type = colType,
                            options = optionsStr.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                        )
                        val updatedCols = columns + newCol
                        scope.launch {
                            suiteRepository.upsertMonoList(
                                currentList.copy(
                                    columnsJson = MonoListsCodec.encodeColumns(suiteRepository.moshi, updatedCols),
                                    updatedAt = System.currentTimeMillis()
                                )
                            )
                        }
                        showAddColDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) { Text("Add Column") }
            },
            dismissButton = { TextButton(onClick = { showAddColDialog = false }) { Text("Cancel") } }
        )
    }

    if (showRowDialog && currentList != null) {
        val initialCells = remember(editingRow) {
            editingRow?.let { MonoListsCodec.decodeCells(suiteRepository.moshi, it.cellsJson) } ?: emptyMap()
        }
        var cellValues by remember(editingRow) { mutableStateOf(initialCells) }

        AlertDialog(
            onDismissRequest = { showRowDialog = false },
            title = { Text(if (editingRow == null) "New List Item" else "Edit List Item") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()).imePadding(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    columns.forEach { col ->
                        val v = cellValues[col.id].orEmpty()
                        if ((col.type == ListColumnType.CHOICE || col.type == ListColumnType.STATUS) && col.options.isNotEmpty()) {
                            Text(col.name.uppercase(), style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                col.options.forEach { opt ->
                                    FilterChip(
                                        selected = v == opt,
                                        onClick = { cellValues = cellValues.toMutableMap().apply { put(col.id, opt) } },
                                        label = { Text(opt) }
                                    )
                                }
                            }
                        } else {
                            OutlinedTextField(
                                value = v,
                                onValueChange = { next -> cellValues = cellValues.toMutableMap().apply { put(col.id, next) } },
                                label = { Text("${col.name} (${col.type.label})") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val row = MonoListRowEntity(
                            id = editingRow?.id ?: UUID.randomUUID().toString(),
                            listId = currentList.id,
                            cellsJson = MonoListsCodec.encodeCells(suiteRepository.moshi, cellValues),
                            createdAt = editingRow?.createdAt ?: System.currentTimeMillis(),
                            updatedAt = System.currentTimeMillis()
                        )
                        scope.launch { suiteRepository.upsertMonoListRow(row) }
                        showRowDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) { Text("Save Item") }
            },
            dismissButton = { TextButton(onClick = { showRowDialog = false }) { Text("Cancel") } }
        )
    }
}
