package com.example.monooffice.features.sheets

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoCodeFont
import com.example.monooffice.engines.monosheet.BorderStyle
import com.example.monooffice.engines.monosheet.CellStyle
import com.example.monooffice.engines.monosheet.FormulaAuditIssue
import com.example.monooffice.engines.monosheet.MonoWorkbook
import com.example.monooffice.engines.monosheet.MonoWorksheet
import com.example.monooffice.engines.monosheet.SheetChartType
import com.example.monooffice.engines.monosheet.SheetMacro
import com.example.monooffice.engines.monosheet.SheetProEngine
import com.example.monooffice.engines.monosheet.SheetScenario

@Composable
fun SheetFindReplaceDialog(
    onReplace: (query: String, replacement: String, replaceAll: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var find by remember { mutableStateOf("") }
    var replace by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Find & Replace") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = find, onValueChange = { find = it }, label = { Text("Find text / formula") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = replace, onValueChange = { replace = it }, label = { Text("Replace with") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = { onReplace(find, replace, false); onDismiss() }) { Text("Replace Next") }
                TextButton(onClick = { onReplace(find, replace, true); onDismiss() }) { Text("Replace All") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun SheetCellStyleAndDimsDialog(
    sheet: MonoWorksheet,
    selectedRow: Int,
    selectedCol: Int,
    currentStyle: CellStyle,
    onUpdateStyle: ((CellStyle) -> CellStyle) -> Unit,
    onSetColWidth: (Float) -> Unit,
    onSetRowHeight: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    var colWidthText by remember { mutableStateOf((sheet.columnWidthsDp[selectedCol] ?: 96f).toInt().toString()) }
    var rowHeightText by remember { mutableStateOf((sheet.rowHeightsDp[selectedRow] ?: 34f).toInt().toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cell Style & Dimensions") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Cell Style Presets", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Header", "Accent", "Total", "Good", "Warning", "Normal").forEach { preset ->
                        FilterChip(
                            selected = currentStyle.stylePresetName == preset,
                            onClick = { onUpdateStyle { SheetProEngine.presetStyle(preset) } },
                            label = { Text(preset) }
                        )
                    }
                }
                Text("Borders", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BorderStyle.entries.forEach { b ->
                        FilterChip(
                            selected = currentStyle.borderStyle == b,
                            onClick = { onUpdateStyle { it.copy(borderStyle = b) } },
                            label = { Text(b.label) }
                        )
                    }
                }
                Text("Cell Fill & Text Color", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(null to "Auto", "#FEF3C7" to "Cream", "#DBEAFE" to "Sky", "#DCFCE7" to "Mint", "#FCE7F3" to "Rose").forEach { (hex, label) ->
                        FilterChip(
                            selected = currentStyle.backgroundHex == hex,
                            onClick = { onUpdateStyle { it.copy(backgroundHex = hex) } },
                            label = { Text(label) }
                        )
                    }
                }
                Text("Text Rotation & Wrap", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = currentStyle.wrapText,
                        onClick = { onUpdateStyle { it.copy(wrapText = !it.wrapText) } },
                        label = { Text("Wrap Text") }
                    )
                    listOf(0, 45, 90, -45).forEach { deg ->
                        FilterChip(
                            selected = currentStyle.rotationDeg == deg,
                            onClick = { onUpdateStyle { it.copy(rotationDeg = deg) } },
                            label = { Text("${deg}°") }
                        )
                    }
                }
                HorizontalDivider()
                Text("Row & Column Size (dp)", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = colWidthText,
                        onValueChange = { colWidthText = it.filter(Char::isDigit) },
                        label = { Text("Col W (56-260)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = rowHeightText,
                        onValueChange = { rowHeightText = it.filter(Char::isDigit) },
                        label = { Text("Row H (26-140)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                colWidthText.toFloatOrNull()?.let(onSetColWidth)
                rowHeightText.toFloatOrNull()?.let(onSetRowHeight)
                onDismiss()
            }) { Text("Apply") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun NamedRangesAndFunctionsDialog(
    workbook: MonoWorkbook,
    onAddNamedRange: (String, String) -> Unit,
    onAddCustomFunction: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var rangeName by remember { mutableStateOf("") }
    var rangeTarget by remember { mutableStateOf("A1:A10") }
    var fnName by remember { mutableStateOf("") }
    var fnBody by remember { mutableStateOf("X*1.08") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Named Ranges & Custom Functions") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Add Named Range (use directly in formulas)", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = rangeName, onValueChange = { rangeName = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = rangeTarget, onValueChange = { rangeTarget = it }, label = { Text("Ref/Range") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                TextButton(onClick = { onAddNamedRange(rangeName, rangeTarget); rangeName = "" }) { Text("+ Save Named Range") }
                if (workbook.namedRanges.isNotEmpty()) {
                    workbook.namedRanges.forEach { (k, v) ->
                        Text("• $k = $v", style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoCodeFont))
                    }
                }
                HorizontalDivider()
                Text("Custom Function (use X or ARG1, e.g. TAX(A1))", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = fnName, onValueChange = { fnName = it }, label = { Text("Fn Name") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = fnBody, onValueChange = { fnBody = it }, label = { Text("Formula") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                TextButton(onClick = { onAddCustomFunction(fnName, fnBody); fnName = "" }) { Text("+ Save Function") }
                if (workbook.customFunctions.isNotEmpty()) {
                    workbook.customFunctions.forEach { (k, v) ->
                        Text("• =$k(X) => $v", style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoCodeFont))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}

@Composable
fun ScenariosAndDataTableDialog(
    workbook: MonoWorkbook,
    dataTablePreview: List<Pair<Double, Double?>>?,
    onSaveScenario: (String) -> Unit,
    onApplyScenario: (SheetScenario) -> Unit,
    onRunDataTable: (String, String, String) -> Unit,
    onDismissDataTable: () -> Unit,
    onDismiss: () -> Unit
) {
    var scenarioName by remember { mutableStateOf("") }
    var formulaRef by remember { mutableStateOf("B1") }
    var inputRef by remember { mutableStateOf("A1") }
    var valuesCsv by remember { mutableStateOf("10, 20, 30, 40, 50") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("What-If: Scenarios & Data Table") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Scenario Manager (captures selected cell)", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = scenarioName, onValueChange = { scenarioName = it }, label = { Text("Scenario name") }, singleLine = true, modifier = Modifier.weight(1f))
                    TextButton(onClick = { onSaveScenario(scenarioName); scenarioName = "" }) { Text("Save") }
                }
                workbook.scenarios.forEach { sc ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${sc.name} (${sc.cellOverrides.values.firstOrNull().orEmpty()})", style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = { onApplyScenario(sc) }) { Text("Apply") }
                    }
                }
                HorizontalDivider()
                Text("1-Variable Data Table", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = formulaRef, onValueChange = { formulaRef = it.uppercase() }, label = { Text("Formula Cell") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = inputRef, onValueChange = { inputRef = it.uppercase() }, label = { Text("Input Cell") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = valuesCsv, onValueChange = { valuesCsv = it }, label = { Text("Test values (CSV)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                TextButton(onClick = { onRunDataTable(formulaRef, inputRef, valuesCsv) }) { Text("Calculate Table") }
                if (!dataTablePreview.isNullOrEmpty()) {
                    dataTablePreview.forEach { (x, y) ->
                        Text("Input $x → Output ${y ?: "ERR"}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoCodeFont))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onDismissDataTable(); onDismiss() }) { Text("Close") } }
    )
}

@Composable
fun SheetSecurityAndReviewDialog(
    workbook: MonoWorkbook,
    sheet: MonoWorksheet,
    onSetWorkbookPassword: (String) -> Unit,
    onToggleSheetProtection: (String) -> Unit,
    onToggleTrackChanges: () -> Unit,
    onDismiss: () -> Unit
) {
    var pwd by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Workbook Security & Track Changes") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = pwd, onValueChange = { pwd = it }, label = { Text("Password / PIN (blank clears)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { onSetWorkbookPassword(pwd) }) {
                        Text(if (workbook.passwordHash == null) "Lock Workbook" else "Update / Clear Lock")
                    }
                    TextButton(onClick = { onToggleSheetProtection(pwd) }) {
                        Text(if (sheet.protectedLockHash == null) "Protect Sheet" else "Unprotect Sheet")
                    }
                }
                HorizontalDivider()
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Track Changes (${sheet.changeHistory.size} logged)", style = MaterialTheme.typography.labelMedium)
                    FilterChip(selected = sheet.trackChangesEnabled, onClick = onToggleTrackChanges, label = { Text(if (sheet.trackChangesEnabled) "ON" else "OFF") })
                }
                sheet.changeHistory.takeLast(12).reversed().forEach { rec ->
                    Text("${rec.cellRef}: '${rec.oldValue}' → '${rec.newValue}'", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoCodeFont))
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}

@Composable
fun SheetFormulaAuditDialog(
    issues: List<FormulaAuditIssue>,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Formula Audit Diagnostics") },
        text = {
            if (issues.isEmpty()) {
                Text("No formula errors (#DIV/0!, #CIRC!, #REF!, #NAME?, #VALUE!) detected on active sheet.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    issues.forEach { item ->
                        Text("${item.cellRef} (${item.formula}): ${item.issue}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoCodeFont), color = LocalMonoColors.current.danger)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun ImportFromMonoDataDialog(
    viewModel: SheetsViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val dbTables = remember { viewModel.listSqliteDatabasesAndTables(context) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import from MonoData (.db)") },
        text = {
            if (dbTables.isEmpty()) {
                Text("No SQLite tables found yet. Create a table in MonoData first.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState())) {
                    dbTables.forEach { (dbName, tables) ->
                        Text(dbName, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                        tables.forEach { tbl ->
                            TextButton(onClick = {
                                viewModel.importFromSqliteTable(context, dbName, tbl)
                                onDismiss()
                            }) { Text("Import table: $tbl") }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun SheetMacroDialog(
    macros: List<SheetMacro>,
    isRecording: Boolean,
    recordedCount: Int,
    onToggleRecord: () -> Unit,
    onSaveMacro: (String) -> Unit,
    onRunMacro: (SheetMacro) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Spreadsheet Macros") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = isRecording,
                    onClick = onToggleRecord,
                    label = { Text(if (isRecording) "Stop Recording ($recordedCount steps)" else "Start Macro Recording") }
                )
                if (isRecording || recordedCount > 0) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Macro Name") }, singleLine = true, modifier = Modifier.weight(1f))
                        TextButton(onClick = { onSaveMacro(name); name = "" }) { Text("Save") }
                    }
                }
                HorizontalDivider()
                if (macros.isEmpty()) Text("No saved macros yet.")
                else macros.forEach { m ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${m.name} (${m.actions.size} steps)", style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = { onRunMacro(m); onDismiss() }) { Text("Run") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun SheetCanvasChart(
    type: SheetChartType,
    points: List<Pair<String, Float>>,
    accent: Color,
    gridColor: Color
) {
    val palette = listOf(accent, Color(0xFF6B8AFF), Color(0xFFE39B4B), Color(0xFF9D85FF), Color(0xFFE06C75), Color(0xFF4EC2C2))
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp)
            .padding(8.dp)
    ) {
        val maxVal = (points.maxOfOrNull { it.second } ?: 1f).coerceAtLeast(1f)
        val minVal = (points.minOfOrNull { it.second } ?: 0f).coerceAtMost(0f)
        val span = (maxVal - minVal).coerceAtLeast(1f)

        when (type) {
            SheetChartType.COLUMN -> {
                drawLine(gridColor, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 2f)
                val slot = size.width / points.size
                val barW = slot * 0.6f
                points.forEachIndexed { idx, (_, v) ->
                    val h = ((v - minVal) / span) * (size.height - 16f)
                    val x = idx * slot + (slot - barW) / 2f
                    drawRect(palette[idx % palette.size], topLeft = Offset(x, size.height - h), size = Size(barW, h))
                }
            }
            SheetChartType.LINE -> {
                drawLine(gridColor, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 2f)
                val step = if (points.size > 1) size.width / (points.size - 1) else size.width
                val path = Path()
                points.forEachIndexed { idx, (_, v) ->
                    val x = idx * step
                    val y = size.height - ((v - minVal) / span) * (size.height - 20f) - 8f
                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    drawCircle(accent, radius = 6f, center = Offset(x, y))
                }
                drawPath(path, color = accent, style = Stroke(width = 4f))
            }
            SheetChartType.AREA -> {
                drawLine(gridColor, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 2f)
                val step = if (points.size > 1) size.width / (points.size - 1) else size.width
                val linePath = Path()
                val fillPath = Path()
                points.forEachIndexed { idx, (_, v) ->
                    val x = idx * step
                    val y = size.height - ((v - minVal) / span) * (size.height - 20f) - 8f
                    if (idx == 0) {
                        linePath.moveTo(x, y)
                        fillPath.moveTo(x, size.height)
                        fillPath.lineTo(x, y)
                    } else {
                        linePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                    if (idx == points.lastIndex) fillPath.lineTo(x, size.height)
                }
                fillPath.close()
                drawPath(fillPath, color = accent.copy(alpha = 0.25f))
                drawPath(linePath, color = accent, style = Stroke(width = 4f))
            }
            SheetChartType.SCATTER -> {
                drawLine(gridColor, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 2f)
                drawLine(gridColor, Offset(0f, 0f), Offset(0f, size.height), strokeWidth = 2f)
                val step = if (points.size > 1) size.width / (points.size - 1) else size.width
                points.forEachIndexed { idx, (_, v) ->
                    val x = (idx * step).coerceIn(10f, size.width - 10f)
                    val y = size.height - ((v - minVal) / span) * (size.height - 20f) - 8f
                    drawCircle(palette[idx % palette.size], radius = 8f, center = Offset(x, y))
                }
            }
            SheetChartType.COMBO -> {
                drawLine(gridColor, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 2f)
                val slot = size.width / points.size
                val barW = slot * 0.5f
                val linePath = Path()
                points.forEachIndexed { idx, (_, v) ->
                    val h = ((v - minVal) / span) * (size.height - 16f)
                    val x = idx * slot + (slot - barW) / 2f
                    drawRect(accent.copy(alpha = 0.45f), topLeft = Offset(x, size.height - h), size = Size(barW, h))
                    val cx = x + barW / 2f
                    val cy = size.height - h
                    if (idx == 0) linePath.moveTo(cx, cy) else linePath.lineTo(cx, cy)
                    drawCircle(Color(0xFFE39B4B), radius = 5f, center = Offset(cx, cy))
                }
                drawPath(linePath, color = Color(0xFFE39B4B), style = Stroke(width = 3.5f))
            }
            SheetChartType.PIE -> {
                val total = points.sumOf { it.second.coerceAtLeast(0f).toDouble() }.toFloat().coerceAtLeast(1f)
                val diameter = minOf(size.width, size.height) * 0.88f
                val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                var startAngle = -90f
                points.forEachIndexed { idx, (_, v) ->
                    val sweep = (v.coerceAtLeast(0f) / total) * 360f
                    drawArc(palette[idx % palette.size], startAngle, sweep, useCenter = true, topLeft = topLeft, size = Size(diameter, diameter))
                    startAngle += sweep
                }
            }
        }
    }
}
