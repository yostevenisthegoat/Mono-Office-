package com.example.monooffice.features.suite

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.monooffice.core.database.SuiteRepository
import com.example.monooffice.core.database.UserSqlSandbox
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoCodeFont
import com.example.monooffice.core.designsystem.MonoEmptyState
import com.example.monooffice.core.designsystem.MonoSurfaceCard

@Composable
fun DatabaseScreen(
    suiteRepository: SuiteRepository,
    onNavigateBack: () -> Unit
) {
    val colors = LocalMonoColors.current
    val context = LocalContext.current
    val sandbox = remember { suiteRepository.getUserSandboxDb() }

    BackHandler(onBack = onNavigateBack)

    var activeTab by remember { mutableIntStateOf(0) } // 0=Tables, 1=SQL, 2=New Table
    var tables by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedTable by remember { mutableStateOf<String?>(null) }
    var sqlText by remember { mutableStateOf("SELECT name FROM sqlite_master WHERE type='table';") }
    var queryResult by remember { mutableStateOf<UserSqlSandbox.SqlQueryResult?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showInsertDialog by remember { mutableStateOf(false) }

    fun refreshTables(selectName: String? = selectedTable) {
        val list = sandbox.listTables()
        tables = list
        val target = if (selectName != null && selectName in list) selectName else list.firstOrNull()
        selectedTable = target
        if (target != null && activeTab == 0) {
            sandbox.executeSql("SELECT * FROM \"$target\" LIMIT 100")
                .onSuccess { queryResult = it; errorMsg = null }
                .onFailure { errorMsg = it.message }
        }
    }

    LaunchedEffect(Unit) { refreshTables() }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val res = queryResult
        if (uri != null && res != null && res.columns.isNotEmpty()) {
            val csv = buildString {
                appendLine(res.columns.joinToString(",") { escapeCsvCell(it) })
                res.rows.forEach { r -> appendLine(r.joinToString(",") { escapeCsvCell(it) }) }
            }
            errorMsg = if (writeTextToUri(context, uri, csv)) "Exported ${res.rows.size} row(s) to CSV." else "CSV export failed."
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(colors.background)) {
        SuiteTopBar(
            title = "Mono Database",
            subtitle = "Isolated SQLite • ${tables.size} table(s)",
            onNavigateBack = onNavigateBack,
            backTestTag = "database_back_button"
        ) {
            IconButton(
                enabled = queryResult?.columns?.isNotEmpty() == true,
                onClick = { exportCsvLauncher.launch("${selectedTable ?: "query_result"}.csv") }
            ) {
                Icon(Icons.Outlined.Download, contentDescription = "Export CSV", tint = colors.primaryText)
            }
        }

        TabRow(selectedTabIndex = activeTab, containerColor = colors.secondaryBackground, contentColor = colors.accent) {
            Tab(selected = activeTab == 0, onClick = { activeTab = 0; refreshTables() }, text = { Text("Tables (${tables.size})") })
            Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("SQL Editor") })
            Tab(selected = activeTab == 2, onClick = { activeTab = 2 }, text = { Text("New Table") })
        }

        when (activeTab) {
            0 -> {
                if (tables.isEmpty()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        MonoEmptyState(
                            icon = Icons.Outlined.Storage,
                            title = "No user tables yet",
                            subtitle = "Create a local SQLite table in the sandbox or run a CREATE TABLE statement.",
                            actionLabel = "Create Table",
                            onAction = { activeTab = 2 }
                        )
                    }
                } else {
                    Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            tables.forEach { t ->
                                FilterChip(
                                    selected = selectedTable == t,
                                    onClick = {
                                        selectedTable = t
                                        sandbox.executeSql("SELECT * FROM \"$t\" LIMIT 100")
                                            .onSuccess { queryResult = it; errorMsg = null }
                                            .onFailure { errorMsg = it.message }
                                    },
                                    label = { Text(t) }
                                )
                            }
                            if (selectedTable != null) {
                                OutlinedButton(onClick = { showInsertDialog = true }) {
                                    Icon(Icons.Outlined.Add, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Insert Row")
                                }
                            }
                        }
                        SqlResultTableView(result = queryResult, error = errorMsg, modifier = Modifier.weight(1f).padding(horizontal = 14.dp))
                    }
                }
            }
            1 -> {
                Column(
                    modifier = Modifier.weight(1f).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = sqlText,
                        onValueChange = { sqlText = it },
                        label = { Text("SQL Statement") },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoCodeFont),
                        minLines = 4,
                        modifier = Modifier.fillMaxWidth().testTag("database_sql_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                sandbox.executeSql(sqlText)
                                    .onSuccess { res ->
                                        queryResult = res
                                        errorMsg = null
                                        tables = sandbox.listTables()
                                    }
                                    .onFailure { errorMsg = it.message }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                            modifier = Modifier.testTag("database_run_sql_button")
                        ) {
                            Icon(Icons.Outlined.PlayArrow, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Execute")
                        }
                        OutlinedButton(onClick = {
                            sqlText = "CREATE TABLE notes_db (id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT, tag TEXT);"
                        }) { Text("Sample CREATE") }
                        OutlinedButton(onClick = {
                            val t = selectedTable ?: "notes_db"
                            sqlText = "SELECT * FROM \"$t\" LIMIT 50;"
                        }) { Text("Sample SELECT") }
                    }
                    SqlResultTableView(result = queryResult, error = errorMsg, modifier = Modifier.weight(1f))
                }
            }
            2 -> {
                var tableName by remember { mutableStateOf("") }
                val columns = remember { mutableStateListOf("name" to "TEXT", "value" to "TEXT") }

                LazyColumn(
                    modifier = Modifier.weight(1f).padding(14.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        OutlinedTextField(
                            value = tableName,
                            onValueChange = { tableName = it.filter { ch -> ch.isLetterOrDigit() || ch == '_' } },
                            label = { Text("Table Name (alphanumeric)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    items(columns.size) { idx ->
                        val (colName, colType) = columns[idx]
                        MonoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(
                                    value = colName,
                                    onValueChange = { newN -> columns[idx] = newN.filter { c -> c.isLetterOrDigit() || c == '_' } to colType },
                                    label = { Text("Column ${idx + 1} Name") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("TEXT", "INTEGER", "REAL").forEach { t ->
                                        FilterChip(
                                            selected = colType == t,
                                            onClick = { columns[idx] = colName to t },
                                            label = { Text(t) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { columns.add("col_${columns.size + 1}" to "TEXT") }) {
                                Text("+ Column")
                            }
                            Button(
                                onClick = {
                                    val cleanTable = tableName.trim()
                                    val validCols = columns.filter { it.first.isNotBlank() }
                                    if (cleanTable.isNotEmpty() && validCols.isNotEmpty()) {
                                        val defs = listOf("id INTEGER PRIMARY KEY AUTOINCREMENT") + validCols.map { "\"${it.first}\" ${it.second}" }
                                        val ddl = "CREATE TABLE \"$cleanTable\" (${defs.joinToString(", ")});"
                                        sandbox.executeSql(ddl)
                                            .onSuccess {
                                                errorMsg = null
                                                activeTab = 0
                                                refreshTables(cleanTable)
                                            }
                                            .onFailure { errorMsg = it.message }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                            ) { Text("Create Table") }
                        }
                        if (errorMsg != null) {
                            Spacer(Modifier.height(6.dp))
                            Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = colors.danger)
                        }
                    }
                }
            }
        }
    }

    if (showInsertDialog && selectedTable != null) {
        val targetTable = selectedTable!!
        val schemaCols = remember(targetTable) {
            val res = sandbox.executeSql("PRAGMA table_info(\"$targetTable\")").getOrNull()
            res?.rows?.mapNotNull { row ->
                val name = row.getOrNull(1) ?: return@mapNotNull null
                val isPk = row.getOrNull(5) == "1"
                if (isPk && name.equals("id", ignoreCase = true)) null else name
            }.orEmpty()
        }
        val values = remember(targetTable) { mutableStateMapOf<String, String>() }

        AlertDialog(
            onDismissRequest = { showInsertDialog = false },
            title = { Text("Insert into $targetTable") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()).imePadding(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    schemaCols.forEach { col ->
                        OutlinedTextField(
                            value = values[col].orEmpty(),
                            onValueChange = { values[col] = it },
                            label = { Text(col) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (schemaCols.isNotEmpty()) {
                        val colsSql = schemaCols.joinToString(", ") { "\"$it\"" }
                        val valsSql = schemaCols.joinToString(", ") { c ->
                            "'${values[c].orEmpty().replace("'", "''")}'"
                        }
                        sandbox.executeSql("INSERT INTO \"$targetTable\" ($colsSql) VALUES ($valsSql);")
                            .onSuccess {
                                showInsertDialog = false
                                refreshTables(targetTable)
                            }
                            .onFailure { errorMsg = it.message }
                    }
                }) { Text("Insert") }
            },
            dismissButton = { TextButton(onClick = { showInsertDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SqlResultTableView(
    result: UserSqlSandbox.SqlQueryResult?,
    error: String?,
    modifier: Modifier = Modifier
) {
    val colors = LocalMonoColors.current
    MonoSurfaceCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (error != null) {
                Text("Error: $error", style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoCodeFont), color = colors.danger)
            }
            if (result != null) {
                Text(result.message, style = MaterialTheme.typography.labelSmall, color = colors.accent)
                if (result.columns.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState())
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            result.columns.forEach { col ->
                                Surface(
                                    color = colors.elevatedSurface,
                                    border = BorderStroke(1.dp, colors.border),
                                    modifier = Modifier.width(120.dp)
                                ) {
                                    Text(
                                        text = col,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontFamily = MonoCodeFont),
                                        color = colors.primaryText,
                                        modifier = Modifier.padding(6.dp)
                                    )
                                }
                            }
                        }
                        result.rows.forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                row.forEach { cell ->
                                    Surface(
                                        color = colors.surface,
                                        border = BorderStroke(1.dp, colors.border),
                                        modifier = Modifier.width(120.dp)
                                    ) {
                                        Text(
                                            text = cell,
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoCodeFont),
                                            color = colors.secondaryText,
                                            modifier = Modifier.padding(6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (error == null) {
                Text("Run a query or select a table to inspect rows.", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
            }
        }
    }
}
