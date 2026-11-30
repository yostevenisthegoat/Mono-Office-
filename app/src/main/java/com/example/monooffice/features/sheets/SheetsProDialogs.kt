package com.example.monooffice.features.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoCodeFont
import com.example.monooffice.engines.monosheet.CellEntry
import com.example.monooffice.engines.monosheet.ConditionalCondition
import com.example.monooffice.engines.monosheet.FormulaEngine
import com.example.monooffice.engines.monosheet.MonoWorksheet
import com.example.monooffice.engines.monosheet.PivotAggregation
import com.example.monooffice.engines.monosheet.SheetProEngine

@Composable
fun PivotTableDialog(
    sheet: MonoWorksheet,
    engine: FormulaEngine,
    onCreatePivot: (rowGroupCol: Int, valueCol: Int, agg: PivotAggregation) -> Unit,
    onDismiss: () -> Unit
) {
    var groupCol by remember { mutableIntStateOf(0) }
    var valueCol by remember { mutableIntStateOf(1) }
    var agg by remember { mutableStateOf(PivotAggregation.SUM) }
    val maxCols = (sheet.cells.maxOfOrNull { it.col } ?: 3).coerceIn(2, 10)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Pivot Table") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Row Group Column", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (c in 0..maxCols) {
                        FilterChip(
                            selected = groupCol == c,
                            onClick = { groupCol = c },
                            label = { Text(engine.colIndexToLetter(c)) }
                        )
                    }
                }
                Text("Value Column", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (c in 0..maxCols) {
                        FilterChip(
                            selected = valueCol == c,
                            onClick = { valueCol = c },
                            label = { Text(engine.colIndexToLetter(c)) }
                        )
                    }
                }
                Text("Aggregation", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PivotAggregation.entries.forEach { mode ->
                        FilterChip(
                            selected = agg == mode,
                            onClick = { agg = mode },
                            label = { Text(mode.label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onCreatePivot(groupCol, valueCol, agg)
                onDismiss()
            }) { Text("Generate Pivot") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ConditionalFormatDialog(
    sheet: MonoWorksheet,
    selectedCol: Int,
    engine: FormulaEngine,
    onAddRule: (Int, ConditionalCondition, String, String, String) -> Unit,
    onDeleteRule: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalMonoColors.current
    var condition by remember { mutableStateOf(ConditionalCondition.GREATER_THAN) }
    var threshold by remember { mutableStateOf("0") }
    var toneIndex by remember { mutableIntStateOf(0) }
    val tones = listOf(
        Triple("Green", "#2B45B884", "#15803D"),
        Triple("Amber", "#2BEAB308", "#A16207"),
        Triple("Red", "#2BEF4444", "#B91C1C"),
        Triple("Blue", "#2B3B82F6", "#1D4ED8")
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Conditional Formatting (Col ${engine.colIndexToLetter(selectedCol)})") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ConditionalCondition.entries.forEach { cond ->
                        FilterChip(
                            selected = condition == cond,
                            onClick = { condition = cond },
                            label = { Text(cond.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = threshold,
                    onValueChange = { threshold = it },
                    label = { Text("Value / Text") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    tones.forEachIndexed { i, (label, _, _) ->
                        FilterChip(
                            selected = toneIndex == i,
                            onClick = { toneIndex = i },
                            label = { Text(label) }
                        )
                    }
                }
                if (sheet.conditionalRules.isNotEmpty()) {
                    HorizontalDivider()
                    sheet.conditionalRules.forEach { rule ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Col ${engine.colIndexToLetter(rule.col)} ${rule.condition.label} ${rule.threshold}",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onDeleteRule(rule.id) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Outlined.Delete, "Remove rule", tint = colors.danger, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val (_, bg, fg) = tones[toneIndex]
                onAddRule(selectedCol, condition, threshold, bg, fg)
            }) { Text("Add Rule") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun DataValidationDialog(
    colLabel: String,
    existingValues: List<String>,
    onSave: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var csvValues by remember { mutableStateOf(existingValues.joinToString(", ")) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Dropdown List Validation (Col $colLabel)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Comma-separated allowed options shown when editing any cell in column $colLabel. Clear to remove.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = csvValues,
                    onValueChange = { csvValues = it },
                    label = { Text("Allowed values") },
                    placeholder = { Text("Open, In Progress, Done") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(csvValues.split(',').map { it.trim() }.filter { it.isNotEmpty() })
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ColumnFilterDialog(
    colLabel: String,
    currentFilter: String,
    onApply: (String) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf(currentFilter) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("AutoFilter Column $colLabel") },
        text = {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Show rows containing (blank = clear)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = {
                onApply(query)
                onDismiss()
            }) { Text("Apply Filter") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = {
                    onClearAll()
                    onDismiss()
                }) { Text("Clear All") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
fun GoalSeekDialog(
    initialTargetRef: String,
    engine: FormulaEngine,
    onRun: (targetRow: Int, targetCol: Int, targetValue: Double, changingRow: Int, changingCol: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var targetRef by remember { mutableStateOf(initialTargetRef) }
    var targetVal by remember { mutableStateOf("100") }
    var changingRef by remember { mutableStateOf("A1") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Goal Seek") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = targetRef,
                    onValueChange = { targetRef = it.uppercase() },
                    label = { Text("Set formula cell (e.g. C5)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = targetVal,
                    onValueChange = { targetVal = it },
                    label = { Text("To target value") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = changingRef,
                    onValueChange = { changingRef = it.uppercase() },
                    label = { Text("By changing input cell (e.g. B2)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorText != null) {
                    Text(errorText!!, style = MaterialTheme.typography.labelSmall, color = LocalMonoColors.current.danger)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val tCoord = engine.parseCellRef(targetRef.trim())
                val cCoord = engine.parseCellRef(changingRef.trim())
                val v = targetVal.toDoubleOrNull()
                if (tCoord == null || cCoord == null || v == null) {
                    errorText = "Enter valid cell references (e.g. C5, B2) and numeric value."
                } else {
                    onRun(tCoord.first, tCoord.second, v, cCoord.first, cCoord.second)
                    onDismiss()
                }
            }) { Text("Solve") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun CellCommentDialog(
    cellRef: String,
    existingComment: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(existingComment) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cell Note ($cellRef)") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Comment / Audit note") },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(text)
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun SparklineDialog(
    selectedRow: Int,
    onAdd: (label: String, row: Int, startCol: Int, endCol: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var label by remember { mutableStateOf("Trend Row ${selectedRow + 1}") }
    var startCol by remember { mutableStateOf("0") }
    var endCol by remember { mutableStateOf("5") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Row Sparkline (Row ${selectedRow + 1})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Label") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startCol,
                        onValueChange = { startCol = it.filter(Char::isDigit) },
                        label = { Text("Start Col # (0=A)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endCol,
                        onValueChange = { endCol = it.filter(Char::isDigit) },
                        label = { Text("End Col #") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val s = startCol.toIntOrNull() ?: 0
                val e = endCol.toIntOrNull() ?: 5
                onAdd(label, selectedRow, s, e)
                onDismiss()
            }) { Text("Add Sparkline") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun SparklineStrip(
    sheet: MonoWorksheet,
    cellMap: Map<Pair<Int, Int>, CellEntry>,
    onRemove: (String) -> Unit
) {
    val colors = LocalMonoColors.current
    if (sheet.sparklines.isEmpty()) return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        sheet.sparklines.forEach { sp ->
            val values = (sp.startCol..sp.endCol).mapNotNull { col ->
                cellMap[sp.row to col]?.let { SheetProEngine.parseNumericValue(it.cachedDisplay)?.toFloat() }
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = colors.elevatedSurface,
                border = BorderStroke(1.dp, colors.border)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(sp.label, style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoCodeFont, fontWeight = FontWeight.SemiBold))
                    Canvas(modifier = Modifier.width(64.dp).height(22.dp)) {
                        if (values.size >= 2) {
                            val minV = values.minOrNull() ?: 0f
                            val maxV = values.maxOrNull() ?: 1f
                            val span = (maxV - minV).coerceAtLeast(1f)
                            val path = Path()
                            values.forEachIndexed { i, v ->
                                val x = i * (size.width / (values.size - 1))
                                val y = size.height - ((v - minV) / span) * (size.height - 4f) - 2f
                                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                drawCircle(colors.sheetsAccent, radius = 2.5f, center = Offset(x, y))
                            }
                            drawPath(path, color = colors.sheetsAccent, style = Stroke(width = 2.5f))
                        }
                    }
                    IconButton(onClick = { onRemove(sp.id) }, modifier = Modifier.size(20.dp)) {
                        Icon(Icons.Outlined.Close, "Remove sparkline", tint = colors.secondaryText, modifier = Modifier.size(13.dp))
                    }
                }
            }
        }
    }
}
