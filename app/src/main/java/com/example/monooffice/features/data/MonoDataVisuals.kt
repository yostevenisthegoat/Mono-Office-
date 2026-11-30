package com.example.monooffice.features.data

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoCodeFont
import com.example.monooffice.core.designsystem.MonoSurfaceCard
import com.example.monooffice.core.designsystem.MonoTagChip
import java.io.File
import kotlin.math.roundToInt

@Composable
fun RelationshipsDiagramPane(
    dbFile: File,
    tables: List<String>,
    metadata: MonoDataMetadata,
    canEdit: Boolean,
    onUpdateMetadata: (MonoDataMetadata) -> Unit
) {
    val colors = LocalMonoColors.current
    var showAddRel by remember { mutableStateOf(false) }
    val nodePositions = remember(tables, metadata.relationships) {
        mutableStateMapOf<String, Pair<Float, Float>>().apply {
            tables.forEachIndexed { idx, t ->
                val relPos = metadata.relationships.firstOrNull { it.fromTable == t }?.let { it.fromXRatio to it.fromYRatio }
                    ?: metadata.relationships.firstOrNull { it.toTable == t }?.let { it.toXRatio to it.toYRatio }
                this[t] = relPos ?: Pair(0.06f + (idx % 2) * 0.46f, 0.08f + (idx / 2) * 0.30f)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("ER Diagram (${metadata.relationships.size} relationship(s))", style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
            if (canEdit && tables.size >= 2) {
                Button(onClick = { showAddRel = true }, colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)) {
                    Icon(Icons.Outlined.Add, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Link")
                }
            }
        }

        if (tables.isEmpty()) {
            Text("Create at least two tables to design relationships.", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
            return
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(colors.secondaryBackground, RoundedCornerShape(10.dp))
                .border(1.dp, colors.border, RoundedCornerShape(10.dp))
        ) {
            val boxWpx = with(LocalDensity.current) { maxWidth.toPx() }
            val boxHpx = with(LocalDensity.current) { maxHeight.toPx() }

            Canvas(modifier = Modifier.fillMaxSize()) {
                metadata.relationships.forEach { rel ->
                    val fromPos = nodePositions[rel.fromTable] ?: return@forEach
                    val toPos = nodePositions[rel.toTable] ?: return@forEach
                    val start = Offset(fromPos.first * size.width + 110f, fromPos.second * size.height + 48f)
                    val end = Offset(toPos.first * size.width + 110f, toPos.second * size.height + 48f)
                    drawLine(color = colors.accent, start = start, end = end, strokeWidth = 3f)
                    drawCircle(color = colors.accent, radius = 6f, center = start)
                    drawCircle(color = colors.success, radius = 6f, center = end)
                }
            }

            tables.forEach { t ->
                val pos = nodePositions[t] ?: (0.08f to 0.08f)
                val cols = remember(t, dbFile) { MonoDataEngine.getTableColumns(dbFile, t) }
                var dx by remember(t, pos) { mutableFloatStateOf(pos.first * boxWpx) }
                var dy by remember(t, pos) { mutableFloatStateOf(pos.second * boxHpx) }

                MonoSurfaceCard(
                    elevated = true,
                    modifier = Modifier
                        .offset { IntOffset(dx.roundToInt(), dy.roundToInt()) }
                        .width(155.dp)
                        .pointerInput(t, boxWpx, boxHpx) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                dx = (dx + dragAmount.x).coerceIn(0f, (boxWpx - 160f).coerceAtLeast(0f))
                                dy = (dy + dragAmount.y).coerceIn(0f, (boxHpx - 120f).coerceAtLeast(0f))
                                nodePositions[t] = (dx / boxWpx) to (dy / boxHpx)
                            }
                        }
                ) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(t, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = colors.accent)
                        HorizontalDivider()
                        cols.take(5).forEach { col ->
                            Text(
                                text = (if (col.isPrimaryKey) "PK " else "") + "${col.name} (${col.type.sqlAffinity.substringBefore(' ')})",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoCodeFont),
                                color = if (col.isPrimaryKey) colors.primaryText else colors.secondaryText,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        if (metadata.relationships.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                metadata.relationships.forEach { rel ->
                    Row(
                        modifier = Modifier.fillMaxWidth().background(colors.surface, RoundedCornerShape(6.dp)).padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${rel.fromTable}.${rel.fromColumn} → ${rel.toTable}.${rel.toColumn} (${rel.cardinality} • ON DELETE ${rel.onDelete})",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoCodeFont),
                            color = colors.primaryText,
                            modifier = Modifier.weight(1f)
                        )
                        if (canEdit) {
                            IconButton(
                                onClick = {
                                    onUpdateMetadata(metadata.copy(relationships = metadata.relationships.filterNot { it.id == rel.id }))
                                },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete link", tint = colors.danger, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddRel) {
        var fromTable by remember { mutableStateOf(tables.first()) }
        var toTable by remember { mutableStateOf(tables.last()) }
        var fromCol by remember { mutableStateOf("") }
        var toCol by remember { mutableStateOf("id") }
        var cardinality by remember { mutableStateOf("1:N") }
        var onDelete by remember { mutableStateOf("CASCADE") }

        val fromCols = remember(fromTable) { MonoDataEngine.getTableColumns(dbFile, fromTable).map { it.name } }
        val toCols = remember(toTable) { MonoDataEngine.getTableColumns(dbFile, toTable).map { it.name } }
        LaunchedEffect(fromCols) { if (fromCol !in fromCols) fromCol = fromCols.lastOrNull().orEmpty() }
        LaunchedEffect(toCols) { if (toCol !in toCols) toCol = toCols.firstOrNull().orEmpty() }

        AlertDialog(
            onDismissRequest = { showAddRel = false },
            title = { Text("Create Relationship") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()).imePadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Child / Foreign Table", style = MaterialTheme.typography.labelSmall)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        tables.forEach { t -> FilterChip(selected = fromTable == t, onClick = { fromTable = t }, label = { Text(t) }) }
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        fromCols.forEach { c -> FilterChip(selected = fromCol == c, onClick = { fromCol = c }, label = { Text(c) }) }
                    }
                    Text("Parent / Primary Table", style = MaterialTheme.typography.labelSmall)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        tables.forEach { t -> FilterChip(selected = toTable == t, onClick = { toTable = t }, label = { Text(t) }) }
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        toCols.forEach { c -> FilterChip(selected = toCol == c, onClick = { toCol = c }, label = { Text(c) }) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("1:1", "1:N", "M:N").forEach { card ->
                            FilterChip(selected = cardinality == card, onClick = { cardinality = card }, label = { Text(card) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("CASCADE", "RESTRICT").forEach { rule ->
                            FilterChip(selected = onDelete == rule, onClick = { onDelete = rule }, label = { Text("DELETE $rule") })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = fromCol.isNotBlank() && toCol.isNotBlank(),
                    onClick = {
                        val rel = RelationshipDef(
                            fromTable = fromTable,
                            fromColumn = fromCol,
                            toTable = toTable,
                            toColumn = toCol,
                            cardinality = cardinality,
                            onDelete = onDelete
                        )
                        onUpdateMetadata(metadata.copy(relationships = metadata.relationships + rel))
                        showAddRel = false
                    }
                ) { Text("Link") }
            },
            dismissButton = { TextButton(onClick = { showAddRel = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun FormsDesignerAndRunnerPane(
    dbFile: File,
    tables: List<String>,
    metadata: MonoDataMetadata,
    canEdit: Boolean,
    onUpdateMetadata: (MonoDataMetadata) -> Unit,
    onStatus: (String) -> Unit
) {
    val colors = LocalMonoColors.current
    var selectedFormId by remember(metadata.forms) { mutableStateOf(metadata.forms.firstOrNull()?.id) }
    var showCreateForm by remember { mutableStateOf(false) }
    var recordIdx by remember { mutableIntStateOf(0) }
    var formRecords by remember { mutableStateOf<SqlResult?>(null) }
    var subformRecords by remember { mutableStateOf<SqlResult?>(null) }
    val fieldInputs = remember { mutableStateMapOf<String, String>() }

    val activeForm = metadata.forms.find { it.id == selectedFormId } ?: metadata.forms.firstOrNull()

    fun reloadFormRows() {
        val f = activeForm ?: return
        val res = MonoDataEngine.executeSql(dbFile, "SELECT * FROM \"${f.tableName}\" ORDER BY 1 ASC LIMIT 200").getOrNull()
        formRecords = res
        val rows = res?.rows.orEmpty()
        if (recordIdx >= rows.size) recordIdx = (rows.size - 1).coerceAtLeast(0)
        fieldInputs.clear()
        val currentRow = rows.getOrNull(recordIdx)
        if (currentRow != null && res != null) {
            res.columns.forEachIndexed { idx, col -> fieldInputs[col] = currentRow.getOrElse(idx) { "" } }
        }
        val sfTable = f.subformTable
        val sfFk = f.subformFkColumn
        val pkVal = currentRow?.firstOrNull()
        if (!sfTable.isNullOrBlank() && !sfFk.isNullOrBlank() && !pkVal.isNullOrBlank()) {
            subformRecords = MonoDataEngine.executeSql(
                dbFile,
                "SELECT * FROM \"$sfTable\" WHERE \"$sfFk\" = :pk LIMIT 50",
                mapOf("pk" to pkVal)
            ).getOrNull()
        } else {
            subformRecords = null
        }
    }

    LaunchedEffect(activeForm?.id, recordIdx) { reloadFormRows() }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (canEdit && tables.isNotEmpty()) {
                OutlinedButton(onClick = { showCreateForm = true }) { Text("+ Design Form") }
            }
            metadata.forms.forEach { f ->
                FilterChip(
                    selected = activeForm?.id == f.id,
                    onClick = { selectedFormId = f.id; recordIdx = 0 },
                    label = { Text(f.name) }
                )
            }
        }

        if (activeForm == null) {
            Text("No forms yet. Design a form or apply a database template.", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
            return
        }

        val cols = remember(activeForm.tableName) { MonoDataEngine.getTableColumns(dbFile, activeForm.tableName) }
        val metaFields = metadata.tablesMeta.find { it.tableName == activeForm.tableName }?.fields ?: cols
        val rows = formRecords?.rows.orEmpty()
        val isNewRecord = rows.isEmpty() || recordIdx >= rows.size

        // Navigation bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Record ${if (rows.isEmpty()) 0 else recordIdx + 1} / ${rows.size}", style = MaterialTheme.typography.labelMedium, color = colors.accent)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(enabled = recordIdx > 0, onClick = { recordIdx-- }) { Text("Prev") }
                OutlinedButton(enabled = recordIdx < rows.lastIndex, onClick = { recordIdx++ }) { Text("Next") }
                if (canEdit) {
                    OutlinedButton(onClick = {
                        recordIdx = rows.size
                        fieldInputs.clear()
                    }) { Text("+ New") }
                }
            }
        }

        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val editableFields = metaFields.filter { !it.isPrimaryKey && it.type != DataFieldType.AUTOINCREMENT_PK }
            items(editableFields) { f ->
                OutlinedTextField(
                    value = fieldInputs[f.name].orEmpty(),
                    onValueChange = { if (canEdit && f.type != DataFieldType.CALCULATED) fieldInputs[f.name] = it },
                    readOnly = !canEdit || f.type == DataFieldType.CALCULATED,
                    label = { Text("${f.name} (${f.type.label})") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (canEdit) {
                item {
                    Button(
                        onClick = {
                            MonoDataEngine.validateAndComputeFields(metaFields, fieldInputs.toMap())
                                .onSuccess { cleanMap ->
                                    val colsToSave = editableFields.map { it.name }
                                    if (isNewRecord) {
                                        val cSql = colsToSave.joinToString(", ") { "\"$it\"" }
                                        val vSql = colsToSave.joinToString(", ") { "'${cleanMap[it].orEmpty().replace("'", "''")}'" }
                                        MonoDataEngine.executeSql(dbFile, "INSERT INTO \"${activeForm.tableName}\" ($cSql) VALUES ($vSql);")
                                            .onSuccess { onStatus("Inserted new record via form."); reloadFormRows() }
                                            .onFailure { onStatus(it.message ?: "Save failed") }
                                    } else {
                                        val pkCol = metaFields.firstOrNull { it.isPrimaryKey }?.name ?: formRecords?.columns?.firstOrNull() ?: "id"
                                        val pkVal = fieldInputs[pkCol].orEmpty()
                                        val setSql = colsToSave.joinToString(", ") { "\"$it\" = '${cleanMap[it].orEmpty().replace("'", "''")}'" }
                                        MonoDataEngine.executeSql(dbFile, "UPDATE \"${activeForm.tableName}\" SET $setSql WHERE \"$pkCol\" = '$pkVal';")
                                            .onSuccess { onStatus("Updated record via form."); reloadFormRows() }
                                            .onFailure { onStatus(it.message ?: "Update failed") }
                                    }
                                }
                                .onFailure { onStatus(it.message ?: "Validation failed") }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (isNewRecord) "Insert Record" else "Save Changes") }
                }
            }

            if (activeForm.subformTable != null && subformRecords != null) {
                item {
                    MonoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Subform: ${activeForm.subformTable} (${subformRecords!!.rows.size} linked)", style = MaterialTheme.typography.titleSmall, color = colors.accent)
                            if (subformRecords!!.rows.isEmpty()) {
                                Text("No related child records.", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                            } else {
                                Text(subformRecords!!.columns.joinToString(" | "), style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoCodeFont), color = colors.primaryText)
                                subformRecords!!.rows.take(8).forEach { r ->
                                    Text(r.joinToString(" | "), style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoCodeFont), color = colors.secondaryText)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateForm) {
        var name by remember { mutableStateOf("") }
        var table by remember { mutableStateOf(tables.first()) }
        var subTable by remember { mutableStateOf("") }
        var subFk by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateForm = false },
            title = { Text("Design Data Form") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()).imePadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Form Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("Primary Table", style = MaterialTheme.typography.labelSmall)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        tables.forEach { t -> FilterChip(selected = table == t, onClick = { table = t }, label = { Text(t) }) }
                    }
                    OutlinedTextField(value = subTable, onValueChange = { subTable = it }, label = { Text("Optional Subform Table") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = subFk, onValueChange = { subFk = it }, label = { Text("Subform FK Column") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    val f = FormDef(
                        name = name.trim().ifEmpty { "${table}_form" },
                        tableName = table,
                        subformTable = subTable.trim().ifBlank { null },
                        subformFkColumn = subFk.trim().ifBlank { null }
                    )
                    onUpdateMetadata(metadata.copy(forms = metadata.forms + f))
                    selectedFormId = f.id
                    showCreateForm = false
                }) { Text("Create Form") }
            },
            dismissButton = { TextButton(onClick = { showCreateForm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun ReportsDesignerAndPreviewPane(
    dbFile: File,
    tables: List<String>,
    metadata: MonoDataMetadata,
    canEdit: Boolean,
    onUpdateMetadata: (MonoDataMetadata) -> Unit,
    onExportPdf: (ReportDef, SqlResult) -> Unit,
    onPrint: (ReportDef, SqlResult) -> Unit
) {
    val colors = LocalMonoColors.current
    var selectedReportId by remember(metadata.reports) { mutableStateOf(metadata.reports.firstOrNull()?.id) }
    var showCreateReport by remember { mutableStateOf(false) }

    val activeReport = metadata.reports.find { it.id == selectedReportId } ?: metadata.reports.firstOrNull()
    val sqlResult = remember(activeReport, dbFile) {
        activeReport?.let { MonoDataEngine.executeSql(dbFile, "SELECT * FROM \"${it.tableName}\" LIMIT 250").getOrNull() }
    }
    val groups = remember(activeReport, sqlResult) {
        if (activeReport != null && sqlResult != null) MonoDataEngine.computeGroupedReport(activeReport, sqlResult) else emptyList()
    }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (canEdit && tables.isNotEmpty()) {
                OutlinedButton(onClick = { showCreateReport = true }) { Text("+ New Report") }
            }
            metadata.reports.forEach { rep ->
                FilterChip(selected = activeReport?.id == rep.id, onClick = { selectedReportId = rep.id }, label = { Text(rep.name) })
            }
        }

        if (activeReport == null || sqlResult == null) {
            Text("Create a report or apply a database template to preview grouped summaries.", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
            return
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { onExportPdf(activeReport, sqlResult) },
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Outlined.Download, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Export Report PDF")
            }
            OutlinedButton(onClick = { onPrint(activeReport, sqlResult) }) {
                Icon(Icons.Outlined.Print, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Print")
            }
        }

        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(groups) { grp ->
                MonoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${activeReport.groupByColumn.ifBlank { "All" }}: ${grp.groupValue}", style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                            MonoTagChip(label = grp.summaryLabel, accent = colors.accent)
                        }
                        HorizontalDivider()
                        grp.rows.take(10).forEach { r ->
                            Text(r.joinToString(" • "), style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoCodeFont), color = colors.secondaryText)
                        }
                    }
                }
            }
        }
    }

    if (showCreateReport) {
        var name by remember { mutableStateOf("") }
        var table by remember { mutableStateOf(tables.first()) }
        var groupBy by remember { mutableStateOf("") }
        var sumCol by remember { mutableStateOf("") }
        var agg by remember { mutableStateOf("SUM") }

        AlertDialog(
            onDismissRequest = { showCreateReport = false },
            title = { Text("Create Grouped Report") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()).imePadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Report Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        tables.forEach { t -> FilterChip(selected = table == t, onClick = { table = t }, label = { Text(t) }) }
                    }
                    OutlinedTextField(value = groupBy, onValueChange = { groupBy = it }, label = { Text("Group By Column (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = sumCol, onValueChange = { sumCol = it }, label = { Text("Summary Column") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("SUM", "COUNT", "AVG").forEach { a ->
                            FilterChip(selected = agg == a, onClick = { agg = a }, label = { Text(a) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val rep = ReportDef(
                        name = name.trim().ifEmpty { "${table}_report" },
                        tableName = table,
                        groupByColumn = groupBy.trim(),
                        summaryColumn = sumCol.trim(),
                        summaryAgg = agg
                    )
                    onUpdateMetadata(metadata.copy(reports = metadata.reports + rep))
                    selectedReportId = rep.id
                    showCreateReport = false
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateReport = false }) { Text("Cancel") } }
        )
    }
}
