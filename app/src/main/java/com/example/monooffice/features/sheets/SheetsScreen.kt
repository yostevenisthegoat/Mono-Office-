package com.example.monooffice.features.sheets

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoCodeFont
import com.example.monooffice.core.designsystem.MonoCollapsibleRibbon
import com.example.monooffice.core.designsystem.MonoToolbarToggle
import com.example.monooffice.engines.monosheet.CellAlignment
import com.example.monooffice.engines.monosheet.NumberFormatType
import com.example.monooffice.engines.monosheet.SheetChartType
import com.example.monooffice.engines.monosheet.SheetProEngine

@Composable
fun SheetsScreen(
    viewModel: SheetsViewModel,
    onNavigateBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = LocalMonoColors.current
    val context = LocalContext.current

    var exportMenuOpen by remember { mutableStateOf(false) }
    var pendingFormat by remember { mutableStateOf("csv") }
    var showPivotDialog by remember { mutableStateOf(false) }
    var showConditionalDialog by remember { mutableStateOf(false) }
    var showValidationDialog by remember { mutableStateOf(false) }
    var showFilterDialog by remember { mutableStateOf(false) }
    var showGoalSeekDialog by remember { mutableStateOf(false) }
    var showCommentDialog by remember { mutableStateOf(false) }
    var showSparklineDialog by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        if (uri != null) viewModel.exportToUri(context, uri, pendingFormat)
    }

    val handleExit: () -> Unit = {
        viewModel.saveNow()
        onNavigateBack()
    }
    BackHandler(onBack = handleExit)

    val workbook = state.workbook
    val activeSheet = workbook?.sheets?.getOrNull(workbook.activeSheetIndex)
    val cellMap = remember(activeSheet?.cells) {
        activeSheet?.cells?.associateBy { it.row to it.col } ?: emptyMap()
    }
    val selectedCell = cellMap[state.selectedRow to state.selectedCol]

    val horizontalGridScroll = rememberScrollState()
    val cellWidth = (96 * state.zoom).dp
    val rowHeaderWidth = 44.dp
    val rowHeight = (34 * state.zoom).dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .imePadding()
    ) {
        // Top Toolbar
        Surface(color = colors.secondaryBackground, border = BorderStroke(1.dp, colors.border)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = handleExit, modifier = Modifier.testTag("sheets_back_button")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = colors.primaryText)
                }
                Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    Text(
                        text = workbook?.title ?: "Loading...",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.primaryText,
                        maxLines = 1
                    )
                    Text(
                        text = state.saveLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.secondaryText
                    )
                }
                IconButton(onClick = { viewModel.undo() }, enabled = state.canUndo) {
                    Icon(Icons.AutoMirrored.Outlined.Undo, "Undo", tint = if (state.canUndo) colors.primaryText else colors.disabledText)
                }
                IconButton(onClick = { viewModel.redo() }, enabled = state.canRedo) {
                    Icon(Icons.AutoMirrored.Outlined.Redo, "Redo", tint = if (state.canRedo) colors.primaryText else colors.disabledText)
                }
                IconButton(onClick = { viewModel.saveNow() }, modifier = Modifier.testTag("sheets_save_button")) {
                    Icon(Icons.Outlined.Save, "Save", tint = colors.sheetsAccent)
                }
                Box {
                    IconButton(onClick = { exportMenuOpen = true }) {
                        Icon(Icons.Outlined.FileDownload, "Export", tint = colors.primaryText)
                    }
                    DropdownMenu(expanded = exportMenuOpen, onDismissRequest = { exportMenuOpen = false }) {
                        val base = (workbook?.title ?: "Sheet").replace(Regex("[^a-zA-Z0-9_-]"), "_")
                        DropdownMenuItem(text = { Text("Export CSV (.csv)") }, onClick = {
                            exportMenuOpen = false; pendingFormat = "csv"; exportLauncher.launch("$base.csv")
                        })
                        DropdownMenuItem(text = { Text("Export TSV (.tsv)") }, onClick = {
                            exportMenuOpen = false; pendingFormat = "tsv"; exportLauncher.launch("$base.tsv")
                        })
                        DropdownMenuItem(text = { Text("Export Native (.mosheet)") }, onClick = {
                            exportMenuOpen = false; pendingFormat = "mosheet"; exportLauncher.launch("$base.mosheet")
                        })
                    }
                }
            }
        }

        // Collapsible Ribbon
        MonoCollapsibleRibbon(
            tabs = SheetsRibbonTab.entries,
            activeTab = state.activeTab,
            tabLabel = { it.label },
            accentColor = colors.sheetsAccent,
            expanded = state.ribbonExpanded,
            onToggleExpanded = { viewModel.toggleRibbonExpanded() },
            onSelectTab = { viewModel.selectTab(it) }
        ) { tab ->
            when (tab) {
                SheetsRibbonTab.HOME -> {
                    val st = selectedCell?.style
                    MonoToolbarToggle(
                        icon = Icons.Outlined.FormatBold,
                        label = "Bold",
                        selected = st?.bold == true,
                        onClick = { viewModel.updateSelectedCellStyle { it.copy(bold = !it.bold) } }
                    )
                    MonoToolbarToggle(
                        icon = Icons.Outlined.FormatItalic,
                        label = "Italic",
                        selected = st?.italic == true,
                        onClick = { viewModel.updateSelectedCellStyle { it.copy(italic = !it.italic) } }
                    )
                    MonoToolbarToggle(
                        icon = Icons.AutoMirrored.Outlined.FormatAlignLeft,
                        label = "Left",
                        selected = st?.alignment == CellAlignment.LEFT,
                        onClick = { viewModel.updateSelectedCellStyle { it.copy(alignment = CellAlignment.LEFT) } }
                    )
                    MonoToolbarToggle(
                        icon = Icons.Outlined.FormatAlignCenter,
                        label = "Center",
                        selected = st?.alignment == CellAlignment.CENTER,
                        onClick = { viewModel.updateSelectedCellStyle { it.copy(alignment = CellAlignment.CENTER) } }
                    )
                    MonoToolbarToggle(
                        icon = Icons.AutoMirrored.Outlined.FormatAlignRight,
                        label = "Right",
                        selected = st?.alignment == CellAlignment.RIGHT,
                        onClick = { viewModel.updateSelectedCellStyle { it.copy(alignment = CellAlignment.RIGHT) } }
                    )
                    FilterChip(
                        selected = st?.numberFormat != null && st.numberFormat != NumberFormatType.GENERAL,
                        onClick = {
                            val list = NumberFormatType.entries
                            val cur = st?.numberFormat ?: NumberFormatType.GENERAL
                            val next = list[(list.indexOf(cur) + 1) % list.size]
                            viewModel.updateSelectedCellStyle { it.copy(numberFormat = next) }
                        },
                        label = { Text("Format: ${st?.numberFormat?.label ?: "General"}") }
                    )
                    FilterChip(
                        selected = (activeSheet?.conditionalRules?.isNotEmpty() == true),
                        onClick = { showConditionalDialog = true },
                        label = { Text("Cond. Rules (${activeSheet?.conditionalRules?.size ?: 0})") }
                    )
                    FilterChip(
                        selected = selectedCell?.comment?.isNotBlank() == true,
                        onClick = { showCommentDialog = true },
                        label = { Text(if (selectedCell?.comment?.isNotBlank() == true) "Edit Note" else "+ Note") }
                    )
                }
                SheetsRibbonTab.INSERT -> {
                    FilterChip(selected = false, onClick = { viewModel.addSheet() }, label = { Text("+ Sheet") })
                    FilterChip(
                        selected = false,
                        onClick = { showPivotDialog = true },
                        label = { Text("Pivot Table") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { showSparklineDialog = true },
                        label = { Text("Sparkline") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.showChart(SheetChartType.COLUMN) },
                        leadingIcon = { Icon(Icons.Outlined.BarChart, null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Column Chart") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.showChart(SheetChartType.LINE) },
                        label = { Text("Line Chart") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.showChart(SheetChartType.PIE) },
                        label = { Text("Pie Chart") }
                    )
                }
                SheetsRibbonTab.FORMULAS -> {
                    FilterChip(
                        selected = false,
                        onClick = { showGoalSeekDialog = true },
                        label = { Text("Goal Seek") }
                    )
                    listOf("SUM", "AVERAGE", "MIN", "MAX", "COUNT", "IF", "ROUND", "PMT").forEach { fn ->
                        FilterChip(
                            selected = false,
                            onClick = { viewModel.insertFormulaTemplate(fn) },
                            label = { Text("=$fn()", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoCodeFont)) }
                        )
                    }
                }
                SheetsRibbonTab.DATA -> {
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.sortActiveColumn(true) },
                        label = { Text("Sort A→Z") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.sortActiveColumn(false) },
                        label = { Text("Sort Z→A") }
                    )
                    FilterChip(
                        selected = activeSheet?.activeFilters?.isNotEmpty() == true,
                        onClick = { showFilterDialog = true },
                        label = { Text("Filter (${activeSheet?.activeFilters?.size ?: 0})") }
                    )
                    FilterChip(
                        selected = activeSheet?.validations?.any { it.col == state.selectedCol } == true,
                        onClick = { showValidationDialog = true },
                        label = { Text("Validation") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            viewModel.updateFormulaDraft("")
                            viewModel.setCellInput(state.selectedRow, state.selectedCol, "")
                        },
                        label = { Text("Clear Cell") }
                    )
                }
                SheetsRibbonTab.VIEW -> {
                    FilterChip(
                        selected = activeSheet?.showGridlines == true,
                        onClick = { viewModel.toggleGridlines() },
                        label = { Text("Gridlines") }
                    )
                    FilterChip(
                        selected = (activeSheet?.frozenRows ?: 0) > 0,
                        onClick = { viewModel.toggleFreezeHeader() },
                        label = { Text("Freeze Row 1") }
                    )
                    FilterChip(
                        selected = (activeSheet?.frozenCols ?: 0) > 0,
                        onClick = { viewModel.toggleFreezeCols() },
                        label = { Text("Freeze Cols (${activeSheet?.frozenCols ?: 0})") }
                    )
                    FilterChip(selected = false, onClick = { viewModel.setZoom(state.zoom - 0.1f) }, label = { Text("Zoom -") })
                    FilterChip(selected = false, onClick = { viewModel.setZoom(state.zoom + 0.1f) }, label = { Text("Zoom +") })
                }
            }
        }

        // Name Box + Formula Bar
        Surface(color = colors.elevatedSurface, border = BorderStroke(1.dp, colors.border)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(56.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.border, RoundedCornerShape(4.dp))
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = viewModel.engine.cellRefLabel(state.selectedRow, state.selectedCol),
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoCodeFont, fontWeight = FontWeight.SemiBold),
                        color = colors.sheetsAccent,
                        modifier = Modifier.testTag("sheets_name_box")
                    )
                }

                Text("fx", style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoCodeFont, fontStyle = FontStyle.Italic), color = colors.secondaryText)

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(4.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.border, RoundedCornerShape(4.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    BasicTextField(
                        value = state.formulaDraft,
                        onValueChange = { viewModel.updateFormulaDraft(it) },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontFamily = MonoCodeFont,
                            fontSize = 13.5.sp,
                            color = colors.primaryText
                        ),
                        cursorBrush = SolidColor(colors.sheetsAccent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { viewModel.commitFormulaDraft() }),
                        modifier = Modifier.fillMaxWidth().testTag("sheets_formula_bar")
                    )
                }

                IconButton(
                    onClick = { viewModel.commitFormulaDraft() },
                    modifier = Modifier.size(36.dp).testTag("sheets_apply_formula")
                ) {
                    Icon(Icons.Outlined.Check, contentDescription = "Apply cell value", tint = colors.sheetsAccent)
                }
            }
        }

        // Validation quick-pick bar + Sparklines strip
        if (activeSheet != null) {
            val colRule = activeSheet.validations.firstOrNull { it.col == state.selectedCol }
            if (colRule != null && colRule.allowedValues.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Pick:", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                    colRule.allowedValues.forEach { option ->
                        FilterChip(
                            selected = selectedCell?.cachedDisplay == option,
                            onClick = {
                                viewModel.updateFormulaDraft(option)
                                viewModel.setCellInput(state.selectedRow, state.selectedCol, option)
                            },
                            label = { Text(option) }
                        )
                    }
                }
            }
            SparklineStrip(
                sheet = activeSheet,
                cellMap = cellMap,
                onRemove = { viewModel.removeSparkline(it) }
            )
        }

        // Virtualized Spreadsheet Grid
        if (activeSheet != null) {
            val gridBorderColor = if (activeSheet.showGridlines) colors.border else Color.Transparent
            val visibleRows = remember(activeSheet.rowCount, activeSheet.activeFilters, cellMap) {
                if (activeSheet.activeFilters.isEmpty()) {
                    (0 until activeSheet.rowCount).toList()
                } else {
                    (0 until activeSheet.rowCount).filter { r ->
                        if (r == 0) true
                        else activeSheet.activeFilters.all { (fCol, query) ->
                            val disp = cellMap[r to fCol]?.cachedDisplay.orEmpty()
                            disp.contains(query, ignoreCase = true)
                        }
                    }
                }
            }

            // Column Header Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.secondaryBackground)
            ) {
                Box(
                    modifier = Modifier
                        .width(rowHeaderWidth)
                        .height(30.dp)
                        .border(0.5.dp, colors.border),
                    contentAlignment = Alignment.Center
                ) {
                    Text("", style = MaterialTheme.typography.labelSmall)
                }
                Row(modifier = Modifier.horizontalScroll(horizontalGridScroll)) {
                    for (c in 0 until activeSheet.colCount) {
                        val selectedCol = c == state.selectedCol
                        val hasFilter = activeSheet.activeFilters.containsKey(c)
                        val isFrozenCol = c < activeSheet.frozenCols
                        Box(
                            modifier = Modifier
                                .width(cellWidth)
                                .height(30.dp)
                                .background(
                                    when {
                                        selectedCol -> colors.sheetsAccent.copy(alpha = 0.18f)
                                        isFrozenCol -> colors.accentSubtle.copy(alpha = 0.45f)
                                        else -> colors.secondaryBackground
                                    }
                                )
                                .border(0.5.dp, colors.border),
                            contentAlignment = Alignment.Center
                        ) {
                            val label = viewModel.engine.colIndexToLetter(c) + if (hasFilter) " ▾" else ""
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = MonoCodeFont,
                                    fontWeight = if (selectedCol || isFrozenCol) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selectedCol || hasFilter) colors.sheetsAccent else colors.secondaryText
                            )
                        }
                    }
                }
            }

            // Virtualized Rows
            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                items(visibleRows.size, key = { visibleRows[it] }) { idx ->
                    val r = visibleRows[idx]
                    val isSelectedRow = r == state.selectedRow
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .width(rowHeaderWidth)
                                .height(rowHeight)
                                .background(if (isSelectedRow) colors.sheetsAccent.copy(alpha = 0.16f) else colors.secondaryBackground)
                                .border(0.5.dp, colors.border),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${r + 1}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoCodeFont),
                                color = if (isSelectedRow) colors.sheetsAccent else colors.secondaryText
                            )
                        }

                        Row(modifier = Modifier.horizontalScroll(horizontalGridScroll)) {
                            for (c in 0 until activeSheet.colCount) {
                                val cell = cellMap[r to c]
                                val isSelected = r == state.selectedRow && c == state.selectedCol
                                val display = cell?.cachedDisplay ?: ""
                                val condRule = if (cell != null && activeSheet.conditionalRules.isNotEmpty()) {
                                    SheetProEngine.evaluateConditionalRule(cell, activeSheet.conditionalRules)
                                } else null
                                val condBg = condRule?.let { runCatching { Color(android.graphics.Color.parseColor(it.backgroundHex)) }.getOrNull() }
                                val condFg = condRule?.let { runCatching { Color(android.graphics.Color.parseColor(it.textHex)) }.getOrNull() }
                                val isNum = display.removePrefix("$").removeSuffix("%").replace(",", "").toDoubleOrNull() != null
                                val align = when (cell?.style?.alignment) {
                                    CellAlignment.LEFT -> TextAlign.Start
                                    CellAlignment.CENTER -> TextAlign.Center
                                    CellAlignment.RIGHT -> TextAlign.End
                                    else -> if (isNum) TextAlign.End else TextAlign.Start
                                }
                                val cellBg = when {
                                    isSelected -> colors.sheetsAccent.copy(alpha = 0.14f)
                                    condBg != null -> condBg
                                    c < activeSheet.frozenCols -> colors.secondaryBackground.copy(alpha = 0.4f)
                                    else -> colors.surface
                                }
                                Box(
                                    modifier = Modifier
                                        .width(cellWidth)
                                        .height(rowHeight)
                                        .background(cellBg)
                                        .border(
                                            width = if (isSelected) 1.5.dp else 0.5.dp,
                                            color = if (isSelected) colors.sheetsAccent else gridBorderColor
                                        )
                                        .clickable { viewModel.selectCell(r, c) }
                                        .padding(horizontal = 6.dp),
                                    contentAlignment = when (align) {
                                        TextAlign.End -> Alignment.CenterEnd
                                        TextAlign.Center -> Alignment.Center
                                        else -> Alignment.CenterStart
                                    }
                                ) {
                                    Text(
                                        text = display,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontWeight = if (cell?.style?.bold == true) FontWeight.Bold else FontWeight.Normal,
                                            fontStyle = if (cell?.style?.italic == true) FontStyle.Italic else FontStyle.Normal,
                                            fontSize = (12.5f * state.zoom).sp
                                        ),
                                        color = when {
                                            cell?.errorCode != null -> colors.danger
                                            condFg != null -> condFg
                                            else -> colors.primaryText
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = align
                                    )
                                    if (cell?.comment?.isNotBlank() == true) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(2.dp)
                                                .size(6.dp)
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(colors.warning)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Sheet Tabs Bar
        if (workbook != null) {
            Surface(color = colors.secondaryBackground, border = BorderStroke(1.dp, colors.border)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    workbook.sheets.forEachIndexed { idx, sheet ->
                        val active = idx == workbook.activeSheetIndex
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (active) colors.surface else Color.Transparent,
                            border = BorderStroke(1.dp, if (active) colors.sheetsAccent else Color.Transparent),
                            modifier = Modifier.clickable { viewModel.switchSheet(idx) }
                        ) {
                            Text(
                                text = sheet.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) colors.sheetsAccent else colors.secondaryText,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                    IconButton(onClick = { viewModel.addSheet() }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Outlined.Add, contentDescription = "Add sheet", tint = colors.primaryText, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }

    // Chart Modal rendered directly from populated numeric cells
    val chartType = state.chartType
    if (chartType != null && activeSheet != null) {
        val numericPoints = remember(activeSheet.cells) {
            activeSheet.cells
                .sortedWith(compareBy({ it.row }, { it.col }))
                .mapNotNull { c ->
                    val v = c.cachedDisplay.removePrefix("$").removeSuffix("%").replace(",", "").toDoubleOrNull()
                    if (v != null) {
                        viewModel.engine.cellRefLabel(c.row, c.col) to v.toFloat()
                    } else null
                }
                .take(12)
        }
        AlertDialog(
            onDismissRequest = { viewModel.showChart(null) },
            title = { Text("${chartType.label} Chart (${activeSheet.name})") },
            text = {
                if (numericPoints.isEmpty()) {
                    Text("Enter numeric values in cells to visualize a chart.")
                } else {
                    Column {
                        SheetCanvasChart(
                            type = chartType,
                            points = numericPoints,
                            accent = colors.sheetsAccent,
                            gridColor = colors.border,
                            textColor = colors.secondaryText
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = numericPoints.joinToString(" • ") { "${it.first}: ${it.second.toInt()}" },
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoCodeFont),
                            color = colors.secondaryText
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.showChart(null) }) { Text("Close") }
            }
        )
    }

    state.statusMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissStatus() },
            title = { Text("Mono Sheets") },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = { viewModel.dismissStatus() }) { Text("OK") } }
        )
    }

    if (showPivotDialog && activeSheet != null) {
        PivotTableDialog(
            sheet = activeSheet,
            engine = viewModel.engine,
            onCreatePivot = { gCol, vCol, agg -> viewModel.createPivotTable(gCol, vCol, agg) },
            onDismiss = { showPivotDialog = false }
        )
    }

    if (showConditionalDialog && activeSheet != null) {
        ConditionalFormatDialog(
            sheet = activeSheet,
            selectedCol = state.selectedCol,
            engine = viewModel.engine,
            onAddRule = { c, cond, th, bg, fg -> viewModel.addConditionalRule(c, cond, th, bg, fg) },
            onDeleteRule = { viewModel.removeConditionalRule(it) },
            onDismiss = { showConditionalDialog = false }
        )
    }

    if (showValidationDialog && activeSheet != null) {
        val colLabel = viewModel.engine.colIndexToLetter(state.selectedCol)
        val existing = activeSheet.validations.firstOrNull { it.col == state.selectedCol }?.allowedValues.orEmpty()
        DataValidationDialog(
            colLabel = colLabel,
            existingValues = existing,
            onSave = { vals -> viewModel.setColumnValidation(state.selectedCol, vals) },
            onDismiss = { showValidationDialog = false }
        )
    }

    if (showFilterDialog && activeSheet != null) {
        val colLabel = viewModel.engine.colIndexToLetter(state.selectedCol)
        val current = activeSheet.activeFilters[state.selectedCol].orEmpty()
        ColumnFilterDialog(
            colLabel = colLabel,
            currentFilter = current,
            onApply = { q -> viewModel.setColumnFilter(state.selectedCol, q) },
            onClearAll = { viewModel.clearAllFilters() },
            onDismiss = { showFilterDialog = false }
        )
    }

    if (showGoalSeekDialog) {
        GoalSeekDialog(
            initialTargetRef = viewModel.engine.cellRefLabel(state.selectedRow, state.selectedCol),
            engine = viewModel.engine,
            onRun = { tr, tc, tv, cr, cc -> viewModel.runGoalSeek(tr, tc, tv, cr, cc) },
            onDismiss = { showGoalSeekDialog = false }
        )
    }

    if (showCommentDialog) {
        CellCommentDialog(
            cellRef = viewModel.engine.cellRefLabel(state.selectedRow, state.selectedCol),
            existingComment = selectedCell?.comment.orEmpty(),
            onSave = { viewModel.setCellComment(state.selectedRow, state.selectedCol, it) },
            onDismiss = { showCommentDialog = false }
        )
    }

    if (showSparklineDialog) {
        SparklineDialog(
            selectedRow = state.selectedRow,
            onAdd = { label, r, sc, ec -> viewModel.addSparkline(label, r, sc, ec) },
            onDismiss = { showSparklineDialog = false }
        )
    }
}

@Composable
private fun SheetCanvasChart(
    type: SheetChartType,
    points: List<Pair<String, Float>>,
    accent: Color,
    gridColor: Color,
    textColor: Color
) {
    val palette = listOf(
        accent,
        Color(0xFF6B8AFF),
        Color(0xFFE39B4B),
        Color(0xFF9D85FF),
        Color(0xFFE06C75),
        Color(0xFF4EC2C2)
    )
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(190.dp)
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
                    drawRect(
                        color = palette[idx % palette.size],
                        topLeft = Offset(x, size.height - h),
                        size = Size(barW, h)
                    )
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
            SheetChartType.PIE -> {
                val total = points.sumOf { it.second.coerceAtLeast(0f).toDouble() }.toFloat().coerceAtLeast(1f)
                val diameter = minOf(size.width, size.height) * 0.88f
                val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                var startAngle = -90f
                points.forEachIndexed { idx, (_, v) ->
                    val sweep = (v.coerceAtLeast(0f) / total) * 360f
                    drawArc(
                        color = palette[idx % palette.size],
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = true,
                        topLeft = topLeft,
                        size = Size(diameter, diameter)
                    )
                    startAngle += sweep
                }
            }
        }
    }
}
