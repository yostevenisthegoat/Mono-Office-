package com.example.monooffice.features.data

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.monooffice.core.database.MonoRepository
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoCodeFont
import com.example.monooffice.core.designsystem.MonoEmptyState
import com.example.monooffice.core.designsystem.MonoSurfaceCard
import com.example.monooffice.core.designsystem.MonoTagChip
import com.example.monooffice.core.model.DocumentMetadata
import com.example.monooffice.core.model.MonoDocumentType
import com.example.monooffice.core.printing.MonoPrintHelper
import com.example.monooffice.core.security.MonoSecurityHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

private enum class DataWorkbenchTab(val label: String) {
    DATASHEET("Datasheet"),
    DESIGN("Table Design"),
    RELATIONSHIPS("Relationships"),
    QUERY("Query & SQL"),
    FORMS("Forms"),
    REPORTS("Reports"),
    MACROS_ADMIN("Macros & Admin")
}

@Composable
fun MonoDataScreen(
    monoRepository: MonoRepository,
    onNavigateBack: () -> Unit
) {
    val colors = LocalMonoColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    BackHandler(onBack = onNavigateBack)

    var dbNames by remember { mutableStateOf(MonoDataEngine.listDatabaseNames(context)) }
    var currentDbName by remember { mutableStateOf(MonoDataEngine.DEFAULT_DB_NAME) }
    var currentDbFile by remember(currentDbName) { mutableStateOf(MonoDataEngine.resolveDbFile(context, currentDbName)) }
    var metadata by remember(currentDbName) { mutableStateOf(MonoDataEngine.loadMetadata(context, currentDbName)) }
    var unlockedDbs by remember { mutableStateOf<Set<String>>(emptySet()) }

    var activeTab by remember { mutableStateOf(DataWorkbenchTab.DATASHEET) }
    var showNavPane by remember { mutableStateOf(false) }
    var tables by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedTable by remember { mutableStateOf<String?>(null) }
    var searchFilter by remember { mutableStateOf("") }
    var sortCol by remember { mutableStateOf("") }
    var sortDesc by remember { mutableStateOf(false) }
    var datasheetResult by remember { mutableStateOf<SqlResult?>(null) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    // Dialog states
    var showTemplatesDialog by remember { mutableStateOf(false) }
    var showNewDbDialog by remember { mutableStateOf(false) }
    var showRowDialog by remember { mutableStateOf(false) }
    var editingRowValues by remember { mutableStateOf<Map<String, String>?>(null) }
    var showImportSheetDialog by remember { mutableStateOf(false) }
    var pendingReportExport by remember { mutableStateOf<Pair<ReportDef, SqlResult>?>(null) }
    var attachmentTargetField by remember { mutableStateOf<String?>(null) }
    val rowFormValues = remember { mutableStateMapOf<String, String>() }

    val canEdit = metadata.role != DataUserRole.VIEWER
    val isAdmin = metadata.role == DataUserRole.ADMIN

    fun persistMeta(updated: MonoDataMetadata) {
        metadata = updated
        MonoDataEngine.saveMetadata(context, updated)
    }

    fun refreshDb(selectTableName: String? = selectedTable) {
        dbNames = MonoDataEngine.listDatabaseNames(context)
        currentDbFile = MonoDataEngine.resolveDbFile(context, currentDbName)
        val tbls = MonoDataEngine.listTables(currentDbFile)
        tables = tbls
        val target = if (selectTableName != null && selectTableName in tbls) selectTableName else tbls.firstOrNull()
        selectedTable = target
        if (target != null) {
            val orderClause = if (sortCol.isNotBlank()) " ORDER BY \"$sortCol\" ${if (sortDesc) "DESC" else "ASC"}" else ""
            MonoDataEngine.executeSql(currentDbFile, "SELECT * FROM \"$target\"$orderClause LIMIT 250;")
                .onSuccess { res ->
                    val filteredRows = if (searchFilter.isBlank()) res.rows else {
                        res.rows.filter { row -> row.any { it.contains(searchFilter, ignoreCase = true) } }
                    }
                    datasheetResult = res.copy(rows = filteredRows, message = "${filteredRows.size} row(s) shown")
                    errorMsg = null
                }
                .onFailure { errorMsg = it.message }
        } else {
            datasheetResult = null
        }
    }

    LaunchedEffect(currentDbName, searchFilter, sortCol, sortDesc) {
        refreshDb()
    }

    // SAF Launchers (offloaded to Dispatchers.IO)
    val exportCsvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        val res = datasheetResult
        if (uri != null && res != null && res.columns.isNotEmpty()) {
            scope.launch(Dispatchers.IO) {
                val ok = runCatching {
                    val csv = buildString {
                        appendLine(res.columns.joinToString(",") { MonoDataEngine.escapeCsv(it) })
                        res.rows.forEach { r -> appendLine(r.joinToString(",") { MonoDataEngine.escapeCsv(it) }) }
                    }
                    context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray(Charsets.UTF_8)); true } ?: false
                }.getOrDefault(false)
                withContext(Dispatchers.Main) {
                    statusMsg = if (ok) "Exported ${res.rows.size} row(s) to CSV." else "CSV export failed."
                }
            }
        }
    }

    val importCsvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && canEdit) {
            scope.launch(Dispatchers.IO) {
                val res = runCatching {
                    val text = context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                        ?: error("Unable to read CSV file")
                    val targetName = "imported_${System.currentTimeMillis() % 1000}"
                    targetName to MonoDataEngine.importCsvIntoTable(currentDbFile, targetName, text)
                }
                withContext(Dispatchers.Main) {
                    res.onSuccess { (targetName, importResult) ->
                        importResult
                            .onSuccess { count -> statusMsg = "Imported $count rows into $targetName."; refreshDb(targetName) }
                            .onFailure { errorMsg = it.message }
                    }.onFailure { errorMsg = it.message }
                }
            }
        }
    }

    val exportReportPdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val pair = pendingReportExport
        if (uri != null && pair != null) {
            scope.launch(Dispatchers.IO) {
                val ok = runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        MonoDataEngine.exportReportPdf(pair.first, pair.second, out)
                    } ?: false
                }.getOrDefault(false)
                withContext(Dispatchers.Main) {
                    statusMsg = if (ok) "Exported grouped PDF report." else "PDF export failed."
                }
            }
        }
    }

    val backupDbLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val ok = runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { MonoDataEngine.exportRawDb(currentDbFile, it) } ?: false
                }.getOrDefault(false)
                withContext(Dispatchers.Main) {
                    statusMsg = if (ok) "Database backed up (.db)." else "Backup failed."
                }
            }
        }
    }

    val restoreDbLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && isAdmin) {
            scope.launch(Dispatchers.IO) {
                val ok = runCatching {
                    context.contentResolver.openInputStream(uri)?.use { MonoDataEngine.restoreRawDb(currentDbFile, it) } ?: false
                }.getOrDefault(false)
                withContext(Dispatchers.Main) {
                    if (ok) {
                        refreshDb()
                        statusMsg = "Restored SQLite database."
                    } else {
                        errorMsg = "Invalid SQLite database file."
                    }
                }
            }
        }
    }

    val exportSplitLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null && isAdmin) {
            scope.launch(Dispatchers.IO) {
                val ok = runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { MonoDataEngine.exportSplitZip(context, currentDbName, it) } ?: false
                }.getOrDefault(false)
                withContext(Dispatchers.Main) {
                    statusMsg = if (ok) "Exported Front-End UI + Back-End DB (.zip)." else "Split export failed."
                }
            }
        }
    }

    val attachPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val field = attachmentTargetField
        if (uri != null && field != null) {
            scope.launch(Dispatchers.IO) {
                val destPath = runCatching {
                    val dir = File(context.filesDir, "monodata_attachments").apply { mkdirs() }
                    val dest = File(dir, "${UUID.randomUUID()}.jpg")
                    context.contentResolver.openInputStream(uri)?.use { input -> dest.outputStream().use { input.copyTo(it) } }
                        ?: error("Unable to read image")
                    dest.absolutePath
                }.getOrNull()
                withContext(Dispatchers.Main) {
                    if (destPath != null) rowFormValues[field] = destPath
                    else errorMsg = "Attachment import failed."
                }
            }
        }
    }

    // Password Protection Check
    val isLocked = metadata.passwordHash != null && currentDbName !in unlockedDbs
    if (isLocked) {
        var pwInput by remember { mutableStateOf("") }
        var pwErr by remember { mutableStateOf<String?>(null) }
        Column(
            modifier = Modifier.fillMaxSize().background(colors.background).padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Outlined.Lock, contentDescription = null, tint = colors.accent, modifier = Modifier.size(48.dp))
            Spacer(Modifier.height(12.dp))
            Text("Protected Database", style = MaterialTheme.typography.titleLarge, color = colors.primaryText)
            Text(currentDbName, style = MaterialTheme.typography.bodyMedium, color = colors.secondaryText)
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(value = pwInput, onValueChange = { pwInput = it; pwErr = null }, label = { Text("Password") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            if (pwErr != null) Text(pwErr!!, color = colors.danger, style = MaterialTheme.typography.labelSmall)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onNavigateBack) { Text("Back") }
                Button(
                    onClick = {
                        if (MonoSecurityHelper.verifyPassword(pwInput, metadata.passwordHash!!)) {
                            unlockedDbs = unlockedDbs + currentDbName
                        } else pwErr = "Incorrect password"
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) { Text("Unlock") }
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize().background(colors.background)) {
        // Top Header Bar
        Surface(color = colors.secondaryBackground, border = BorderStroke(1.dp, colors.border)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("database_back_button")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = colors.primaryText)
                }
                IconButton(onClick = { showNavPane = !showNavPane }) {
                    Icon(Icons.Outlined.Menu, contentDescription = "Toggle Navigation Pane", tint = colors.primaryText)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "MonoData • $currentDbName",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${tables.size} tables • ${metadata.role.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.secondaryText
                    )
                }
                IconButton(onClick = { showTemplatesDialog = true }) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = "Database Templates", tint = colors.accent)
                }
                IconButton(
                    enabled = datasheetResult?.columns?.isNotEmpty() == true,
                    onClick = { exportCsvLauncher.launch("${selectedTable ?: "data"}.csv") }
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = "Export CSV", tint = colors.primaryText)
                }
            }
        }

        // Database Switcher Bar
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = false,
                onClick = { showNewDbDialog = true },
                leadingIcon = { Icon(Icons.Outlined.Add, null, modifier = Modifier.size(16.dp)) },
                label = { Text("New .db") }
            )
            dbNames.forEach { dbName ->
                FilterChip(
                    selected = dbName == currentDbName,
                    onClick = { currentDbName = dbName; sortCol = ""; searchFilter = "" },
                    label = { Text(dbName) }
                )
            }
        }

        ScrollableTabRow(
            selectedTabIndex = activeTab.ordinal,
            containerColor = colors.secondaryBackground,
            contentColor = colors.accent,
            edgePadding = 8.dp
        ) {
            DataWorkbenchTab.entries.forEach { tab ->
                Tab(
                    selected = activeTab == tab,
                    onClick = { activeTab = tab },
                    text = { Text(tab.label, maxLines = 1) }
                )
            }
        }

        if (statusMsg != null) {
            Text(statusMsg!!, style = MaterialTheme.typography.labelSmall, color = colors.accent, modifier = Modifier.padding(horizontal = 14.dp, vertical = 3.dp))
        }
        if (errorMsg != null) {
            Text(errorMsg!!, style = MaterialTheme.typography.labelSmall, color = colors.danger, modifier = Modifier.padding(horizontal = 14.dp, vertical = 3.dp))
        }

        // Adaptive Main Body with optional Navigation Pane
        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isWide = maxWidth >= 700.dp
            Row(modifier = Modifier.fillMaxSize()) {
                if (showNavPane || isWide) {
                    NavigationPaneSidebar(
                        tables = tables,
                        queries = metadata.savedQueries,
                        forms = metadata.forms,
                        reports = metadata.reports,
                        macros = metadata.macros,
                        selectedTable = selectedTable,
                        onSelectTable = { t ->
                            selectedTable = t
                            activeTab = DataWorkbenchTab.DATASHEET
                            refreshDb(t)
                            if (!isWide) showNavPane = false
                        },
                        onJumpTab = { t ->
                            activeTab = t
                            if (!isWide) showNavPane = false
                        },
                        modifier = Modifier.width(if (isWide) 210.dp else 185.dp).fillMaxHeight()
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (activeTab) {
                        DataWorkbenchTab.DATASHEET -> {
                            DatasheetPane(
                                tables = tables,
                                selectedTable = selectedTable,
                                searchFilter = searchFilter,
                                sortCol = sortCol,
                                sortDesc = sortDesc,
                                result = datasheetResult,
                                canEdit = canEdit,
                                onSelectTable = { t -> sortCol = ""; refreshDb(t) },
                                onSearchChange = { searchFilter = it },
                                onSortColumn = { col ->
                                    if (sortCol == col) sortDesc = !sortDesc else { sortCol = col; sortDesc = false }
                                },
                                onNewTable = { activeTab = DataWorkbenchTab.DESIGN },
                                onOpenTemplates = { showTemplatesDialog = true },
                                onInsertRow = {
                                    editingRowValues = null
                                    rowFormValues.clear()
                                    showRowDialog = true
                                },
                                onEditRow = { row ->
                                    val cols = datasheetResult?.columns.orEmpty()
                                    val map = cols.mapIndexed { idx, c -> c to row.getOrElse(idx) { "" } }.toMap()
                                    editingRowValues = map
                                    rowFormValues.clear()
                                    rowFormValues.putAll(map)
                                    showRowDialog = true
                                },
                                onDeleteRow = { row ->
                                    val tbl = selectedTable ?: return@DatasheetPane
                                    val cols = datasheetResult?.columns.orEmpty()
                                    val pkCol = cols.firstOrNull() ?: return@DatasheetPane
                                    val pkVal = row.firstOrNull() ?: return@DatasheetPane
                                    val safePk = pkVal.replace("'", "''")
                                    MonoDataEngine.executeSql(currentDbFile, "DELETE FROM \"$tbl\" WHERE \"$pkCol\" = '$safePk';")
                                        .onSuccess { statusMsg = "Deleted record."; refreshDb(tbl) }
                                        .onFailure { errorMsg = it.message }
                                },
                                onImportCsv = { importCsvLauncher.launch(arrayOf("text/csv", "text/plain", "*/*")) },
                                onImportSheet = { showImportSheetDialog = true }
                            )
                        }
                        DataWorkbenchTab.DESIGN -> {
                            TableDesignerPane(
                                dbFile = currentDbFile,
                                existingTables = tables,
                                canEdit = canEdit,
                                onTableCreated = { newName, fields ->
                                    val updatedMeta = metadata.copy(
                                        tablesMeta = metadata.tablesMeta.filterNot { it.tableName == newName } + DataTableMeta(newName, fields)
                                    )
                                    persistMeta(updatedMeta)
                                    statusMsg = "Created table \"$newName\"."
                                    activeTab = DataWorkbenchTab.DATASHEET
                                    refreshDb(newName)
                                },
                                onError = { errorMsg = it }
                            )
                        }
                        DataWorkbenchTab.RELATIONSHIPS -> {
                            RelationshipsDiagramPane(
                                dbFile = currentDbFile,
                                tables = tables,
                                metadata = metadata,
                                canEdit = canEdit,
                                onUpdateMetadata = { persistMeta(it) }
                            )
                        }
                        DataWorkbenchTab.QUERY -> {
                            QueryBuilderAndSqlPane(
                                dbFile = currentDbFile,
                                tables = tables,
                                metadata = metadata,
                                canEdit = canEdit,
                                onUpdateMetadata = { persistMeta(it) },
                                onRefreshTables = { refreshDb() }
                            )
                        }
                        DataWorkbenchTab.FORMS -> {
                            FormsDesignerAndRunnerPane(
                                dbFile = currentDbFile,
                                tables = tables,
                                metadata = metadata,
                                canEdit = canEdit,
                                onUpdateMetadata = { persistMeta(it) },
                                onStatus = { statusMsg = it; refreshDb() }
                            )
                        }
                        DataWorkbenchTab.REPORTS -> {
                            ReportsDesignerAndPreviewPane(
                                dbFile = currentDbFile,
                                tables = tables,
                                metadata = metadata,
                                canEdit = canEdit,
                                onUpdateMetadata = { persistMeta(it) },
                                onExportPdf = { rep, res ->
                                    pendingReportExport = rep to res
                                    exportReportPdfLauncher.launch("${rep.name}.pdf")
                                },
                                onPrint = { rep, res ->
                                    val baos = ByteArrayOutputStream()
                                    if (MonoDataEngine.exportReportPdf(rep, res, baos)) {
                                        MonoPrintHelper.printPdfBytes(context, rep.name, "report.pdf", baos.toByteArray())
                                    }
                                }
                            )
                        }
                        DataWorkbenchTab.MACROS_ADMIN -> {
                            MacrosAndAdminPane(
                                dbName = currentDbName,
                                dbFile = currentDbFile,
                                metadata = metadata,
                                isAdmin = isAdmin,
                                onUpdateMetadata = { persistMeta(it) },
                                onCompactRepair = {
                                    statusMsg = MonoDataEngine.compactAndRepair(currentDbFile)
                                    refreshDb()
                                },
                                onBackupDb = { backupDbLauncher.launch(currentDbName) },
                                onRestoreDb = { restoreDbLauncher.launch(arrayOf("*/*")) },
                                onExportSplit = { exportSplitLauncher.launch("${currentDbName.removeSuffix(".db")}_split.zip") },
                                onStatus = { statusMsg = it; refreshDb() },
                                onDeleteDb = if (currentDbName != MonoDataEngine.DEFAULT_DB_NAME && isAdmin) {
                                    {
                                        MonoDataEngine.deleteDatabase(context, currentDbName)
                                        currentDbName = MonoDataEngine.DEFAULT_DB_NAME
                                        statusMsg = "Deleted custom database."
                                    }
                                } else null
                            )
                        }
                    }
                }
            }
        }
    }

    // Templates Dialog
    if (showTemplatesDialog) {
        AlertDialog(
            onDismissRequest = { showTemplatesDialog = false },
            title = { Text("5 Database App Templates") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DbTemplateKind.entries.forEach { tpl ->
                        MonoSurfaceCard(
                            onClick = {
                                if (canEdit) {
                                    metadata = MonoDataEngine.applyDatabaseTemplate(context, currentDbName, tpl)
                                    statusMsg = "Created \"${tpl.label}\" schema, forms & reports."
                                    refreshDb()
                                    showTemplatesDialog = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(tpl.label, style = MaterialTheme.typography.titleSmall, color = colors.accent)
                                Text(tpl.description, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showTemplatesDialog = false }) { Text("Close") } }
        )
    }

    // New DB Dialog
    if (showNewDbDialog) {
        var newDb by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewDbDialog = false },
            title = { Text("New Local SQLite Database") },
            text = { OutlinedTextField(value = newDb, onValueChange = { newDb = it }, label = { Text("Database Name") }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                Button(onClick = {
                    val created = MonoDataEngine.createNewDatabase(context, newDb)
                    dbNames = MonoDataEngine.listDatabaseNames(context)
                    currentDbName = created
                    showNewDbDialog = false
                }) { Text("Create .db") }
            },
            dismissButton = { TextButton(onClick = { showNewDbDialog = false }) { Text("Cancel") } }
        )
    }

    // Import from MonoSheet Dialog
    if (showImportSheetDialog) {
        var sheetDocs by remember { mutableStateOf<List<DocumentMetadata>>(emptyList()) }
        LaunchedEffect(Unit) {
            sheetDocs = monoRepository.activeDocuments.first().filter { it.type == MonoDocumentType.SHEETS }
        }
        AlertDialog(
            onDismissRequest = { showImportSheetDialog = false },
            title = { Text("Import from MonoSheet") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (sheetDocs.isEmpty()) {
                        Text("No MonoSheet workbooks found.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        sheetDocs.forEach { doc ->
                            MonoSurfaceCard(
                                onClick = {
                                    scope.launch {
                                        val wb = monoRepository.loadWorkbook(doc.id)
                                        if (wb != null) {
                                            val tName = MonoDataEngine.sanitizeIdentifier(doc.title).ifBlank { "sheet_import" }
                                            MonoDataEngine.importWorkbookIntoTable(currentDbFile, tName, wb)
                                                .onSuccess { count -> statusMsg = "Imported $count rows into $tName."; refreshDb(tName) }
                                                .onFailure { errorMsg = it.message }
                                        }
                                        showImportSheetDialog = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(doc.title, style = MaterialTheme.typography.titleSmall)
                                    Text(doc.previewSnippet, style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showImportSheetDialog = false }) { Text("Close") } }
        )
    }

    // Insert / Edit Row Dialog with Validation, Calculated Fields & Attachments
    if (showRowDialog && selectedTable != null) {
        val targetTable = selectedTable!!
        val schemaFields = remember(targetTable, metadata.tablesMeta) {
            val physical = MonoDataEngine.getTableColumns(currentDbFile, targetTable)
            val metaList = metadata.tablesMeta.find { it.tableName == targetTable }?.fields.orEmpty()
            physical.map { p -> metaList.find { it.name == p.name } ?: p }
        }
        val editable = schemaFields.filter { !it.isPrimaryKey && it.type != DataFieldType.AUTOINCREMENT_PK }

        AlertDialog(
            onDismissRequest = { showRowDialog = false },
            title = { Text(if (editingRowValues == null) "Insert into $targetTable" else "Edit Row in $targetTable") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()).imePadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    editable.forEach { f ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = rowFormValues[f.name] ?: if (editingRowValues == null) f.defaultValue else "",
                                onValueChange = { rowFormValues[f.name] = it },
                                readOnly = f.type == DataFieldType.CALCULATED,
                                label = {
                                    Text(
                                        buildString {
                                            append(f.name)
                                            append(" (${f.type.label})")
                                            if (f.isRequired) append(" *")
                                            if (f.validationRule.isNotBlank()) append(" [${f.validationRule}]")
                                        }
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            if (f.type == DataFieldType.ATTACHMENT) {
                                IconButton(onClick = {
                                    attachmentTargetField = f.name
                                    attachPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }) {
                                    Icon(Icons.Outlined.AttachFile, contentDescription = "Pick Attachment")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val mapInput = editable.associate { f ->
                        f.name to (rowFormValues[f.name] ?: if (editingRowValues == null) f.defaultValue else "")
                    }
                    MonoDataEngine.validateAndComputeFields(schemaFields, mapInput)
                        .onSuccess { validated ->
                            val colsSql = editable.joinToString(", ") { "\"${it.name}\"" }
                            if (editingRowValues == null) {
                                val valsSql = editable.joinToString(", ") { "'${validated[it.name].orEmpty().replace("'", "''")}'" }
                                MonoDataEngine.executeSql(currentDbFile, "INSERT INTO \"$targetTable\" ($colsSql) VALUES ($valsSql);")
                                    .onSuccess { showRowDialog = false; errorMsg = null; refreshDb(targetTable) }
                                    .onFailure { errorMsg = it.message }
                            } else {
                                val pkCol = schemaFields.firstOrNull { it.isPrimaryKey }?.name ?: datasheetResult?.columns?.firstOrNull() ?: "id"
                                val safePk = editingRowValues?.get(pkCol).orEmpty().replace("'", "''")
                                val setSql = editable.joinToString(", ") { "\"${it.name}\" = '${validated[it.name].orEmpty().replace("'", "''")}'" }
                                MonoDataEngine.executeSql(currentDbFile, "UPDATE \"$targetTable\" SET $setSql WHERE \"$pkCol\" = '$safePk';")
                                    .onSuccess { showRowDialog = false; errorMsg = null; refreshDb(targetTable) }
                                    .onFailure { errorMsg = it.message }
                            }
                        }
                        .onFailure { errorMsg = it.message }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showRowDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun NavigationPaneSidebar(
    tables: List<String>,
    queries: List<SavedQueryDef>,
    forms: List<FormDef>,
    reports: List<ReportDef>,
    macros: List<DataMacroDef>,
    selectedTable: String?,
    onSelectTable: (String) -> Unit,
    onJumpTab: (DataWorkbenchTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMonoColors.current
    Surface(
        color = colors.secondaryBackground,
        border = BorderStroke(1.dp, colors.border),
        modifier = modifier
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item { Text("NAVIGATION PANE", style = MaterialTheme.typography.labelSmall, color = colors.accent) }
            item { Text("Tables (${tables.size})", style = MaterialTheme.typography.labelMedium, color = colors.primaryText) }
            items(tables) { t ->
                Surface(
                    color = if (t == selectedTable) colors.accentSubtle else colors.surface,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth().clickable { onSelectTable(t) }
                ) {
                    Text(t, style = MaterialTheme.typography.bodySmall, color = if (t == selectedTable) colors.accent else colors.primaryText, modifier = Modifier.padding(8.dp), maxLines = 1)
                }
            }
            item { Spacer(Modifier.height(4.dp)); Text("Queries (${queries.size})", style = MaterialTheme.typography.labelMedium, color = colors.primaryText, modifier = Modifier.clickable { onJumpTab(DataWorkbenchTab.QUERY) }) }
            items(queries) { q ->
                Text("• ${q.name}", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText, modifier = Modifier.clickable { onJumpTab(DataWorkbenchTab.QUERY) }.padding(horizontal = 6.dp))
            }
            item { Spacer(Modifier.height(4.dp)); Text("Forms (${forms.size})", style = MaterialTheme.typography.labelMedium, color = colors.primaryText, modifier = Modifier.clickable { onJumpTab(DataWorkbenchTab.FORMS) }) }
            items(forms) { f ->
                Text("• ${f.name}", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText, modifier = Modifier.clickable { onJumpTab(DataWorkbenchTab.FORMS) }.padding(horizontal = 6.dp))
            }
            item { Spacer(Modifier.height(4.dp)); Text("Reports (${reports.size})", style = MaterialTheme.typography.labelMedium, color = colors.primaryText, modifier = Modifier.clickable { onJumpTab(DataWorkbenchTab.REPORTS) }) }
            items(reports) { r ->
                Text("• ${r.name}", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText, modifier = Modifier.clickable { onJumpTab(DataWorkbenchTab.REPORTS) }.padding(horizontal = 6.dp))
            }
            item { Spacer(Modifier.height(4.dp)); Text("Macros (${macros.size})", style = MaterialTheme.typography.labelMedium, color = colors.primaryText, modifier = Modifier.clickable { onJumpTab(DataWorkbenchTab.MACROS_ADMIN) }) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DatasheetPane(
    tables: List<String>,
    selectedTable: String?,
    searchFilter: String,
    sortCol: String,
    sortDesc: Boolean,
    result: SqlResult?,
    canEdit: Boolean,
    onSelectTable: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onSortColumn: (String) -> Unit,
    onNewTable: () -> Unit,
    onOpenTemplates: () -> Unit,
    onInsertRow: () -> Unit,
    onEditRow: (List<String>) -> Unit,
    onDeleteRow: (List<String>) -> Unit,
    onImportCsv: () -> Unit,
    onImportSheet: () -> Unit
) {
    val colors = LocalMonoColors.current
    if (tables.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MonoEmptyState(
                    icon = Icons.Outlined.Storage,
                    title = "Empty Local Database",
                    subtitle = "Apply one of the 5 relational templates, design a custom table, or import CSV / MonoSheet data.",
                    actionLabel = "5 Database Templates",
                    onAction = onOpenTemplates
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = onNewTable) { Text("Design Table") }
                    OutlinedButton(onClick = onImportCsv) { Text("Import CSV") }
                    OutlinedButton(onClick = onImportSheet) { Text("Import MonoSheet") }
                }
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            tables.forEach { t ->
                FilterChip(selected = selectedTable == t, onClick = { onSelectTable(t) }, label = { Text(t) })
            }
            if (canEdit) {
                OutlinedButton(onClick = onInsertRow) { Text("+ Row") }
                OutlinedButton(onClick = onImportCsv) { Text("CSV In") }
                OutlinedButton(onClick = onImportSheet) { Text("Sheet In") }
            }
        }

        OutlinedTextField(
            value = searchFilter,
            onValueChange = onSearchChange,
            label = { Text("Filter records...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        val res = result
        if (res != null) {
            Text(res.message, style = MaterialTheme.typography.labelSmall, color = colors.accent)
            Column(
                modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    res.columns.forEach { col ->
                        val arrow = if (sortCol == col) (if (sortDesc) " ▼" else " ▲") else ""
                        Surface(
                            color = colors.elevatedSurface,
                            border = BorderStroke(1.dp, colors.borderStrong),
                            modifier = Modifier.width(120.dp).clickable { onSortColumn(col) }
                        ) {
                            Text("$col$arrow", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontFamily = MonoCodeFont), color = colors.primaryText, modifier = Modifier.padding(6.dp), maxLines = 1)
                        }
                    }
                    if (canEdit) {
                        Surface(color = colors.elevatedSurface, border = BorderStroke(1.dp, colors.borderStrong), modifier = Modifier.width(108.dp)) {
                            Text("Actions", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.padding(6.dp))
                        }
                    }
                }
                res.rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        row.forEach { cell ->
                            Surface(color = colors.surface, border = BorderStroke(1.dp, colors.border), modifier = Modifier.width(120.dp)) {
                                Text(cell, style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoCodeFont), color = colors.secondaryText, modifier = Modifier.padding(6.dp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (canEdit) {
                            Row(modifier = Modifier.width(108.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { onEditRow(row) }) { Text("Edit", style = MaterialTheme.typography.labelSmall) }
                                IconButton(onClick = { onDeleteRow(row) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete row", tint = colors.danger, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TableDesignerPane(
    dbFile: File,
    existingTables: List<String>,
    canEdit: Boolean,
    onTableCreated: (String, List<DataFieldDef>) -> Unit,
    onError: (String) -> Unit
) {
    val colors = LocalMonoColors.current
    var tableName by remember { mutableStateOf("") }
    val fields = remember {
        mutableStateListOf(
            DataFieldDef("id", DataFieldType.AUTOINCREMENT_PK, isPrimaryKey = true),
            DataFieldDef("name", DataFieldType.TEXT, isRequired = true),
            DataFieldDef("amount", DataFieldType.CURRENCY, defaultValue = "0", validationRule = ">=0")
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(12.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            OutlinedTextField(
                value = tableName,
                onValueChange = { tableName = it.filter { c -> c.isLetterOrDigit() || c == '_' } },
                label = { Text("New Table Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (existingTables.isNotEmpty()) {
                Text("Existing tables: ${existingTables.joinToString(", ")}", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
            }
        }
        items(fields.size) { idx ->
            val f = fields[idx]
            MonoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = f.name,
                            onValueChange = { n -> fields[idx] = f.copy(name = n.filter { c -> c.isLetterOrDigit() || c == '_' }) },
                            label = { Text("Field ${idx + 1}") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        if (fields.size > 1) {
                            IconButton(onClick = { fields.removeAt(idx) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove field", tint = colors.danger)
                            }
                        }
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DataFieldType.entries.forEach { t ->
                            FilterChip(
                                selected = f.type == t,
                                onClick = { fields[idx] = f.copy(type = t, isPrimaryKey = t == DataFieldType.AUTOINCREMENT_PK) },
                                label = { Text(t.label) }
                            )
                        }
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = f.isRequired, onCheckedChange = { fields[idx] = f.copy(isRequired = it) })
                            Text("Required", style = MaterialTheme.typography.labelSmall)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = f.isUnique, onCheckedChange = { fields[idx] = f.copy(isUnique = it) })
                            Text("Unique", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = f.defaultValue, onValueChange = { fields[idx] = f.copy(defaultValue = it) }, label = { Text("Default") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = f.validationRule, onValueChange = { fields[idx] = f.copy(validationRule = it) }, label = { Text("Rule (>0)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    if (f.type == DataFieldType.CALCULATED) {
                        OutlinedTextField(value = f.calculatedExpr, onValueChange = { fields[idx] = f.copy(calculatedExpr = it) }, label = { Text("Formula (e.g. qty * price)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(enabled = canEdit, onClick = { fields.add(DataFieldDef("col_${fields.size + 1}")) }) { Text("+ Field") }
                Button(
                    enabled = canEdit && tableName.isNotBlank(),
                    onClick = {
                        val clean = tableName.trim()
                        MonoDataEngine.createTable(dbFile, clean, fields.toList())
                            .onSuccess { onTableCreated(clean, fields.toList()) }
                            .onFailure { onError(it.message ?: "Create table failed") }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) { Text("Create Table") }
            }
        }
    }
}

@Composable
private fun QueryBuilderAndSqlPane(
    dbFile: File,
    tables: List<String>,
    metadata: MonoDataMetadata,
    canEdit: Boolean,
    onUpdateMetadata: (MonoDataMetadata) -> Unit,
    onRefreshTables: () -> Unit
) {
    val colors = LocalMonoColors.current
    var qMode by remember { mutableStateOf(QueryMode.SELECT) }
    var qTable by remember(tables) { mutableStateOf(tables.firstOrNull().orEmpty()) }
    var qCols by remember { mutableStateOf("*") }
    var qWhere by remember { mutableStateOf("") }
    var qSort by remember { mutableStateOf("") }
    var qSet by remember { mutableStateOf("") }
    var qTarget by remember { mutableStateOf("") }
    var qParamText by remember { mutableStateOf("") } // key=value
    var sqlText by remember { mutableStateOf("SELECT name FROM sqlite_master WHERE type='table';") }
    var result by remember { mutableStateOf<SqlResult?>(null) }
    var err by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Visual Query Designer", style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            QueryMode.entries.forEach { m ->
                FilterChip(selected = qMode == m, onClick = { qMode = m }, label = { Text(m.label) })
            }
        }
        if (tables.isNotEmpty()) {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                tables.forEach { t -> FilterChip(selected = qTable == t, onClick = { qTable = t }, label = { Text(t) }) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(value = qCols, onValueChange = { qCols = it }, label = { Text("Columns") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = qSort, onValueChange = { qSort = it }, label = { Text("Sort Col") }, singleLine = true, modifier = Modifier.weight(1f))
        }
        OutlinedTextField(value = qWhere, onValueChange = { qWhere = it }, label = { Text("WHERE Criteria (supports :param)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if (qMode == QueryMode.UPDATE) {
            OutlinedTextField(value = qSet, onValueChange = { qSet = it }, label = { Text("SET clause (e.g. qty = qty + 1)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        if (qMode == QueryMode.APPEND || qMode == QueryMode.MAKE_TABLE) {
            OutlinedTextField(value = qTarget, onValueChange = { qTarget = it }, label = { Text("Target Table") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                if (qTable.isNotBlank()) {
                    val q = SavedQueryDef(name = "Preview", mode = qMode, tableName = qTable, columnsCsv = qCols, whereClause = qWhere, sortColumn = qSort, updateSetClause = qSet, targetTable = qTarget)
                    sqlText = MonoDataEngine.buildSqlFromQuery(q)
                }
            }) { Text("Build SQL") }
            if (canEdit && qTable.isNotBlank()) {
                OutlinedButton(onClick = {
                    val q = SavedQueryDef(name = "${qMode.label}_$qTable", mode = qMode, tableName = qTable, columnsCsv = qCols, whereClause = qWhere, sortColumn = qSort, updateSetClause = qSet, targetTable = qTarget, customSql = sqlText)
                    onUpdateMetadata(metadata.copy(savedQueries = metadata.savedQueries + q))
                }) { Text("Save Query") }
            }
        }

        if (metadata.savedQueries.isNotEmpty()) {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                metadata.savedQueries.forEach { sq ->
                    FilterChip(
                        selected = false,
                        onClick = { sqlText = MonoDataEngine.buildSqlFromQuery(sq) },
                        label = { Text(sq.name) }
                    )
                }
            }
        }

        OutlinedTextField(
            value = sqlText,
            onValueChange = { sqlText = it },
            label = { Text("SQL Statement") },
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoCodeFont),
            minLines = 3,
            modifier = Modifier.fillMaxWidth().testTag("database_sql_input")
        )
        OutlinedTextField(
            value = qParamText,
            onValueChange = { qParamText = it },
            label = { Text("Parameters (key=val, comma-separated)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = {
                val upper = sqlText.trim().uppercase()
                val isWrite = !upper.startsWith("SELECT") && !upper.startsWith("PRAGMA")
                if (isWrite && !canEdit) {
                    err = "Viewer role is read-only."
                } else {
                    val paramMap = qParamText.split(",").mapNotNull {
                        val p = it.split("=", limit = 2)
                        if (p.size == 2) p[0].trim() to p[1].trim() else null
                    }.toMap()
                    MonoDataEngine.executeSql(dbFile, sqlText, paramMap)
                        .onSuccess { res -> result = res; err = null; onRefreshTables() }
                        .onFailure { err = it.message }
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
            modifier = Modifier.testTag("database_run_sql_button")
        ) {
            Icon(Icons.Outlined.PlayArrow, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Run SQL")
        }

        if (err != null) Text(err!!, style = MaterialTheme.typography.bodySmall, color = colors.danger)
        result?.let { r ->
            MonoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(r.message, style = MaterialTheme.typography.labelSmall, color = colors.accent)
                    if (r.columns.isNotEmpty()) {
                        Text(r.columns.joinToString(" | "), style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoCodeFont, fontWeight = FontWeight.Bold))
                        r.rows.take(50).forEach { row ->
                            Text(row.joinToString(" | "), style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoCodeFont), color = colors.secondaryText)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MacrosAndAdminPane(
    dbName: String,
    dbFile: File,
    metadata: MonoDataMetadata,
    isAdmin: Boolean,
    onUpdateMetadata: (MonoDataMetadata) -> Unit,
    onCompactRepair: () -> Unit,
    onBackupDb: () -> Unit,
    onRestoreDb: () -> Unit,
    onExportSplit: () -> Unit,
    onStatus: (String) -> Unit,
    onDeleteDb: (() -> Unit)?
) {
    val colors = LocalMonoColors.current
    var newMacroName by remember { mutableStateOf("") }
    var newMacroSql by remember { mutableStateOf("PRAGMA integrity_check;") }
    var pwInput by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Database Macros", style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(value = newMacroName, onValueChange = { newMacroName = it }, label = { Text("Macro Name") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = newMacroSql, onValueChange = { newMacroSql = it }, label = { Text("SQL Action") }, singleLine = true, modifier = Modifier.weight(1.4f))
        }
        OutlinedButton(
            enabled = isAdmin && newMacroName.isNotBlank() && newMacroSql.isNotBlank(),
            onClick = {
                val m = DataMacroDef(name = newMacroName.trim(), steps = listOf(newMacroSql.trim()))
                onUpdateMetadata(metadata.copy(macros = metadata.macros + m))
                newMacroName = ""
            }
        ) { Text("+ Save Macro") }

        metadata.macros.forEach { macro ->
            MonoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(macro.name, style = MaterialTheme.typography.titleSmall)
                        Text(macro.steps.joinToString(" ; "), style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoCodeFont), color = colors.secondaryText)
                        Text(macro.lastRunSummary, style = MaterialTheme.typography.labelSmall, color = colors.accent)
                    }
                    Button(onClick = {
                        val outputs = macro.steps.map { step ->
                            MonoDataEngine.executeSql(dbFile, step).fold(
                                onSuccess = { it.message },
                                onFailure = { "ERR: ${it.message}" }
                            )
                        }
                        val summary = outputs.joinToString(" • ")
                        onUpdateMetadata(metadata.copy(macros = metadata.macros.map { if (it.id == macro.id) it.copy(lastRunSummary = summary) else it }))
                        onStatus("Macro \"${macro.name}\": $summary")
                    }) { Text("Run") }
                }
            }
        }

        HorizontalDivider()
        Text("User Roles & Access Control", style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DataUserRole.entries.forEach { role ->
                FilterChip(
                    selected = metadata.role == role,
                    onClick = { onUpdateMetadata(metadata.copy(role = role)) },
                    label = { Text(role.label) }
                )
            }
        }

        HorizontalDivider()
        Text("Password Protection & Maintenance", style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
        OutlinedTextField(value = pwInput, onValueChange = { pwInput = it }, label = { Text("Set Database Password") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = isAdmin && pwInput.isNotBlank(), onClick = {
                onUpdateMetadata(metadata.copy(passwordHash = MonoSecurityHelper.hashPassword(pwInput)))
                pwInput = ""
                onStatus("Password lock enabled for $dbName.")
            }) { Text("Lock DB") }
            if (metadata.passwordHash != null && isAdmin) {
                OutlinedButton(onClick = {
                    onUpdateMetadata(metadata.copy(passwordHash = null))
                    onStatus("Password lock removed.")
                }) { Text("Remove Lock") }
            }
        }

        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onCompactRepair) {
                Icon(Icons.Outlined.Build, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Compact & Repair")
            }
            OutlinedButton(onClick = onBackupDb) { Text("Backup .db") }
            if (isAdmin) {
                OutlinedButton(onClick = onRestoreDb) { Text("Restore .db") }
                OutlinedButton(onClick = onExportSplit) { Text("Split FE/BE .zip") }
            }
            if (onDeleteDb != null) {
                OutlinedButton(onClick = onDeleteDb) { Text("Delete DB", color = colors.danger) }
            }
        }
    }
}
