package com.example.monooffice.features.sheets

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FindReplace
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatPaint
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoCodeFont
import com.example.monooffice.core.designsystem.MonoCollapsibleRibbon
import com.example.monooffice.core.designsystem.MonoToolbarToggle
import com.example.monooffice.engines.monosheet.BorderStyle
import com.example.monooffice.engines.monosheet.CellAlignment
import com.example.monooffice.engines.monosheet.MonoWorksheet
import com.example.monooffice.engines.monosheet.NumberFormatType
import com.example.monooffice.engines.monosheet.SheetChartType
import com.example.monooffice.engines.monosheet.SheetProEngine
import com.example.monooffice.engines.monosheet.formatRawNumber

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun SheetsScreen(
    viewModel: SheetsViewModel,
    onNavigateBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = LocalMonoColors.current
    val context = LocalContext.current

    var exportMenuOpen by remember { mutableStateOf(false) }
    var moreMenuOpen by remember { mutableStateOf(false) }
    var pendingFormat by remember { mutableStateOf("csv") }
    var showPivotDialog by remember { mutableStateOf(false) }
    var showConditionalDialog by remember { mutableStateOf(false) }
    var showValidationDialog by remember { mutableStateOf(false) }
    var showFilterDialog by remember { mutableStateOf(false) }
    var showGoalSeekDialog by remember { mutableStateOf(false) }
    var showCommentDialog by remember { mutableStateOf(false) }
    var showSparklineDialog by remember { mutableStateOf(false) }
    var showFindReplaceDialog by remember { mutableStateOf(false) }
    var showStyleDimsDialog by remember { mutableStateOf(false) }
    var showNamedFnDialog by remember { mutableStateOf(false) }
    var showScenariosDialog by remember { mutableStateOf(false) }
    var showSecurityReviewDialog by remember { mutableStateOf(false) }
    var showImportDbDialog by remember { mutableStateOf(false) }
    var showMacroDialog by remember { mutableStateOf(false) }
    var showJumpDialog by remember { mutableStateOf(false) }
    var showRenameSheetDialog by remember { mutableStateOf(false) }
    var showTextToColsDialog by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        if (uri != null) viewModel.exportToUri(context, uri, pendingFormat)
    }

    val handleExit: () -> Unit = {
        viewModel.saveOnExit()
        onNavigateBack()
    }
    BackHandler(onBack = handleExit)

    val workbook = state.workbook
    if (state.isPasswordLocked && workbook != null) {
        var pwd by remember { mutableStateOf("") }
        var err by remember { mutableStateOf(false) }
        Box(modifier = Modifier.fillMaxSize().background(colors.background), contentAlignment = Alignment.Center) {
            Surface(shape = RoundedCornerShape(12.dp), color = colors.surface, border = BorderStroke(1.dp, colors.border), modifier = Modifier.padding(24.dp).width(340.dp)) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.Lock, contentDescription = null, tint = colors.sheetsAccent, modifier = Modifier.size(36.dp))
                    Text("Workbook Protected", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(value = pwd, onValueChange = { pwd = it; err = false }, label = { Text("Password") }, singleLine = true, isError = err, modifier = Modifier.fillMaxWidth())
                    if (err) Text("Incorrect password", color = colors.danger, style = MaterialTheme.typography.labelSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = onNavigateBack) { Text("Back") }
                        Button(onClick = { if (!viewModel.unlockWorkbook(pwd)) err = true }) { Text("Unlock") }
                    }
                }
            }
        }
        return
    }

    val activeSheet = workbook?.sheets?.getOrNull(workbook.activeSheetIndex)
    val cellMap = remember(activeSheet?.cells) {
        activeSheet?.cells?.associateBy { it.row to it.col } ?: emptyMap()
    }
    val selectedCell = cellMap[state.selectedRow to state.selectedCol]

    val horizontalGridScroll = rememberScrollState()
    val rowHeaderWidth = 44.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .imePadding()
    ) {
        // Top Toolbar (Mobile-Responsive)
        Surface(color = colors.secondaryBackground, border = BorderStroke(1.dp, colors.border)) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isCompactToolbar = maxWidth < 600.dp
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = handleExit, modifier = Modifier.minimumInteractiveComponentSize().testTag("sheets_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = colors.primaryText)
                    }
                    Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                        Text(
                            text = workbook?.title ?: "Loading...",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = state.saveLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!isCompactToolbar) {
                        IconButton(onClick = { showFindReplaceDialog = true }, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(Icons.Outlined.FindReplace, "Find and Replace", tint = colors.primaryText)
                        }
                        IconButton(onClick = { viewModel.printWorkbook(context) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(Icons.Outlined.Print, "Print", tint = colors.primaryText)
                        }
                    }
                    IconButton(onClick = { viewModel.undo() }, enabled = state.canUndo, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.AutoMirrored.Outlined.Undo, "Undo", tint = if (state.canUndo) colors.primaryText else colors.disabledText)
                    }
                    IconButton(onClick = { viewModel.redo() }, enabled = state.canRedo, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.AutoMirrored.Outlined.Redo, "Redo", tint = if (state.canRedo) colors.primaryText else colors.disabledText)
                    }
                    IconButton(onClick = { viewModel.saveNow() }, modifier = Modifier.minimumInteractiveComponentSize().testTag("sheets_save_button")) {
                        Icon(Icons.Outlined.Save, "Save", tint = colors.sheetsAccent)
                    }
                    Box {
                        if (!isCompactToolbar) {
                            IconButton(onClick = { exportMenuOpen = true }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                Icon(Icons.Outlined.FileDownload, "Export", tint = colors.primaryText)
                            }
                        }
                        DropdownMenu(expanded = exportMenuOpen, onDismissRequest = { exportMenuOpen = false }) {
                            val base = (workbook?.title ?: "Sheet").ifBlank { "Sheet" }.replace(Regex("[^a-zA-Z0-9_-]"), "_")
                            DropdownMenuItem(text = { Text("Export PDF (.pdf)") }, onClick = {
                                exportMenuOpen = false; pendingFormat = "pdf"; exportLauncher.launch("$base.pdf")
                            })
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
                    if (isCompactToolbar) {
                        Box {
                            IconButton(onClick = { moreMenuOpen = true }, modifier = Modifier.minimumInteractiveComponentSize().testTag("sheets_more_button")) {
                                Icon(Icons.Outlined.MoreVert, "More actions", tint = colors.primaryText)
                            }
                            DropdownMenu(expanded = moreMenuOpen, onDismissRequest = { moreMenuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text("Find & Replace") },
                                    leadingIcon = { Icon(Icons.Outlined.FindReplace, null) },
                                    onClick = { moreMenuOpen = false; showFindReplaceDialog = true }
                                )
                                DropdownMenuItem(
                                    text = { Text("Print Workbook") },
                                    leadingIcon = { Icon(Icons.Outlined.Print, null) },
                                    onClick = { moreMenuOpen = false; viewModel.printWorkbook(context) }
                                )
                                DropdownMenuItem(
                                    text = { Text("Export...") },
                                    leadingIcon = { Icon(Icons.Outlined.FileDownload, null) },
                                    onClick = { moreMenuOpen = false; exportMenuOpen = true }
                                )
                            }
                        }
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
                    MonoToolbarToggle(icon = Icons.Outlined.ContentCopy, label = "Copy", selected = false, onClick = { viewModel.copySelectedCell() })
                    MonoToolbarToggle(icon = Icons.Outlined.ContentCut, label = "Cut", selected = false, onClick = { viewModel.cutSelectedCell() })
                    MonoToolbarToggle(icon = Icons.Outlined.ContentPaste, label = "Paste", selected = false, onClick = { viewModel.pasteToSelectedCell() })
                    MonoToolbarToggle(icon = Icons.Outlined.FormatPaint, label = "Painter", selected = state.formatPainterStyle != null, onClick = { viewModel.toggleFormatPainter() })
                    MonoToolbarToggle(icon = Icons.Outlined.FormatBold, label = "Bold", selected = st?.bold == true, onClick = { viewModel.updateSelectedCellStyle { it.copy(bold = !it.bold) } })
                    MonoToolbarToggle(icon = Icons.Outlined.FormatItalic, label = "Italic", selected = st?.italic == true, onClick = { viewModel.updateSelectedCellStyle { it.copy(italic = !it.italic) } })
                    MonoToolbarToggle(icon = Icons.Outlined.FormatUnderlined, label = "Underline", selected = st?.underline == true, onClick = { viewModel.updateSelectedCellStyle { it.copy(underline = !it.underline) } })
                    MonoToolbarToggle(icon = Icons.Outlined.FormatStrikethrough, label = "Strike", selected = st?.strikethrough == true, onClick = { viewModel.updateSelectedCellStyle { it.copy(strikethrough = !it.strikethrough) } })
                    MonoToolbarToggle(icon = Icons.AutoMirrored.Outlined.FormatAlignLeft, label = "Left", selected = st?.alignment == CellAlignment.LEFT, onClick = { viewModel.updateSelectedCellStyle { it.copy(alignment = CellAlignment.LEFT) } })
                    MonoToolbarToggle(icon = Icons.Outlined.FormatAlignCenter, label = "Center", selected = st?.alignment == CellAlignment.CENTER, onClick = { viewModel.updateSelectedCellStyle { it.copy(alignment = CellAlignment.CENTER) } })
                    MonoToolbarToggle(icon = Icons.AutoMirrored.Outlined.FormatAlignRight, label = "Right", selected = st?.alignment == CellAlignment.RIGHT, onClick = { viewModel.updateSelectedCellStyle { it.copy(alignment = CellAlignment.RIGHT) } })
                    FilterChip(
                        selected = st?.numberFormat != null && st.numberFormat != NumberFormatType.GENERAL,
                        onClick = {
                            val list = NumberFormatType.entries
                            val cur = st?.numberFormat ?: NumberFormatType.GENERAL
                            viewModel.updateSelectedCellStyle { it.copy(numberFormat = list[(list.indexOf(cur) + 1) % list.size]) }
                        },
                        label = { Text("Fmt: ${st?.numberFormat?.label ?: "General"}") }
                    )
                    FilterChip(selected = false, onClick = {
                        viewModel.updateSelectedCellStyle { it.copy(decimalPlaces = ((it.decimalPlaces ?: 2) + 1).coerceAtMost(6)) }
                    }, label = { Text(".0+") })
                    FilterChip(selected = false, onClick = {
                        viewModel.updateSelectedCellStyle { it.copy(decimalPlaces = ((it.decimalPlaces ?: 2) - 1).coerceAtLeast(0)) }
                    }, label = { Text(".0-") })
                    FilterChip(selected = false, onClick = { viewModel.mergeOrUnmergeSelection() }, label = { Text("Merge") })
                    FilterChip(selected = false, onClick = { showStyleDimsDialog = true }, label = { Text("Styles & Size") })
                    FilterChip(selected = (activeSheet?.conditionalRules?.isNotEmpty() == true), onClick = { showConditionalDialog = true }, label = { Text("Cond. Rules") })
                    FilterChip(selected = false, onClick = { viewModel.runFillSeriesDown() }, label = { Text("Fill Down") })
                }
                SheetsRibbonTab.INSERT -> {
                    FilterChip(selected = false, onClick = { viewModel.addSheet() }, label = { Text("+ Sheet") })
                    FilterChip(selected = false, onClick = { showPivotDialog = true }, label = { Text("Pivot Table") })
                    FilterChip(selected = false, onClick = { showSparklineDialog = true }, label = { Text("Sparkline") })
                    SheetChartType.entries.forEach { ct ->
                        FilterChip(
                            selected = state.chartType == ct,
                            onClick = { viewModel.showChart(ct) },
                            leadingIcon = if (ct == SheetChartType.COLUMN) {{ Icon(Icons.Outlined.BarChart, null, modifier = Modifier.size(16.dp)) }} else null,
                            label = { Text(ct.label) }
                        )
                    }
                    FilterChip(selected = false, onClick = { viewModel.insertRowAbove() }, label = { Text("+ Row") })
                    FilterChip(selected = false, onClick = { viewModel.insertColLeft() }, label = { Text("+ Col") })
                    FilterChip(selected = false, onClick = { showCommentDialog = true }, label = { Text("+ Note") })
                }
                SheetsRibbonTab.FORMULAS -> {
                    FilterChip(selected = false, onClick = { showNamedFnDialog = true }, label = { Text("Names & Custom Fn") })
                    FilterChip(selected = false, onClick = { viewModel.runFormulaAudit() }, label = { Text("Audit Errors") })
                    FilterChip(selected = false, onClick = { showGoalSeekDialog = true }, label = { Text("Goal Seek") })
                    listOf("SUM", "AVERAGE", "SUMIF", "SUMIFS", "COUNTIF", "IFS", "XLOOKUP", "VLOOKUP", "INDEX", "MATCH", "TEXTJOIN", "DATEDIF", "STDEV", "PMT", "NPV", "FV").forEach { fn ->
                        FilterChip(
                            selected = false,
                            onClick = { viewModel.insertFormulaTemplate(fn) },
                            label = { Text("=$fn()", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoCodeFont)) }
                        )
                    }
                }
                SheetsRibbonTab.DATA -> {
                    FilterChip(selected = false, onClick = { viewModel.sortActiveColumn(true) }, label = { Text("Sort A→Z") })
                    FilterChip(selected = false, onClick = { viewModel.sortActiveColumn(false) }, label = { Text("Sort Z→A") })
                    FilterChip(selected = activeSheet?.activeFilters?.isNotEmpty() == true, onClick = { showFilterDialog = true }, label = { Text("Filter (${activeSheet?.activeFilters?.size ?: 0})") })
                    FilterChip(selected = state.slicerCol == state.selectedCol, onClick = { viewModel.toggleSlicerForSelectedCol() }, label = { Text("Slicer") })
                    FilterChip(selected = activeSheet?.validations?.any { it.col == state.selectedCol } == true, onClick = { showValidationDialog = true }, label = { Text("Validation") })
                    FilterChip(selected = false, onClick = { viewModel.runFlashFill() }, label = { Text("Flash Fill") })
                    FilterChip(selected = false, onClick = { showTextToColsDialog = true }, label = { Text("Text→Cols") })
                    FilterChip(selected = false, onClick = { viewModel.runRemoveDuplicates() }, label = { Text("Deduplicate") })
                    FilterChip(selected = false, onClick = { viewModel.runSubtotals(0, state.selectedCol) }, label = { Text("Subtotals") })
                    FilterChip(selected = false, onClick = { showScenariosDialog = true }, label = { Text("What-If / Table") })
                    FilterChip(selected = false, onClick = { showImportDbDialog = true }, label = { Text("Import MonoData") })
                    FilterChip(selected = false, onClick = { viewModel.deleteSelectedRow() }, label = { Text("- Row") })
                    FilterChip(selected = false, onClick = { viewModel.deleteSelectedCol() }, label = { Text("- Col") })
                }
                SheetsRibbonTab.REVIEW -> {
                    FilterChip(selected = selectedCell?.comment?.isNotBlank() == true, onClick = { showCommentDialog = true }, label = { Text("Cell Note") })
                    FilterChip(selected = activeSheet?.trackChangesEnabled == true, onClick = { showSecurityReviewDialog = true }, label = { Text("Protect & Audit") })
                    FilterChip(selected = state.isRecordingMacro, onClick = { showMacroDialog = true }, label = { Text(if (state.isRecordingMacro) "Macros (REC)" else "Macros") })
                    FilterChip(selected = false, onClick = { viewModel.addOutlineGroup(state.selectedRow, (state.selectedRow + 3).coerceAtMost(100)) }, label = { Text("Group Rows") })
                }
                SheetsRibbonTab.VIEW -> {
                    FilterChip(selected = activeSheet?.showGridlines == true, onClick = { viewModel.toggleGridlines() }, label = { Text("Gridlines") })
                    FilterChip(selected = (activeSheet?.frozenRows ?: 0) > 0, onClick = { viewModel.toggleFreezeHeader() }, label = { Text("Freeze Row 1") })
                    FilterChip(selected = (activeSheet?.frozenCols ?: 0) > 0, onClick = { viewModel.toggleFreezeCols() }, label = { Text("Freeze Cols") })
                    FilterChip(selected = state.splitPaneEnabled, onClick = { viewModel.toggleSplitPane() }, label = { Text("Split View") })
                    FilterChip(selected = false, onClick = { viewModel.toggleHideSelectedRow() }, label = { Text("Hide Row") })
                    FilterChip(selected = false, onClick = { viewModel.toggleHideSelectedCol() }, label = { Text("Hide Col") })
                    FilterChip(selected = false, onClick = { viewModel.unhideAllRowsAndCols() }, label = { Text("Unhide All") })
                    FilterChip(selected = false, onClick = { viewModel.setZoom(state.zoom - 0.1f) }, label = { Text("Zoom -") })
                    FilterChip(selected = false, onClick = { viewModel.setZoom(state.zoom + 0.1f) }, label = { Text("Zoom +") })
                }
            }
        }

        // Name Box + Formula Bar
        val rangeLabel = if (state.selectedRow == state.selectionEndRow && state.selectedCol == state.selectionEndCol) {
            viewModel.engine.cellRefLabel(state.selectedRow, state.selectedCol)
        } else {
            "${viewModel.engine.cellRefLabel(state.selectedRow, state.selectedCol)}:${viewModel.engine.cellRefLabel(state.selectionEndRow, state.selectionEndCol)}"
        }
        Surface(color = colors.elevatedSurface, border = BorderStroke(1.dp, colors.border)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(68.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.border, RoundedCornerShape(4.dp))
                        .clickable { showJumpDialog = true }
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = rangeLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoCodeFont, fontWeight = FontWeight.SemiBold),
                        color = colors.sheetsAccent,
                        maxLines = 1,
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
                        textStyle = TextStyle(fontFamily = MonoCodeFont, fontSize = 13.5.sp, color = colors.primaryText),
                        cursorBrush = SolidColor(colors.sheetsAccent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { viewModel.commitFormulaDraft() }),
                        modifier = Modifier.fillMaxWidth().testTag("sheets_formula_bar")
                    )
                }

                IconButton(
                    onClick = { viewModel.commitFormulaDraft() },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("sheets_apply_formula")
                ) {
                    Icon(Icons.Outlined.Check, contentDescription = "Apply cell value", tint = colors.sheetsAccent)
                }
            }
        }

        // Validation / Slicer / Outline / Sparklines strips
        if (activeSheet != null) {
            val colRule = activeSheet.validations.firstOrNull { it.col == state.selectedCol }
            if (colRule != null && colRule.allowedValues.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Pick:", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                    colRule.allowedValues.forEach { option ->
                        FilterChip(
                            selected = selectedCell?.cachedDisplay == option,
                            onClick = { viewModel.updateFormulaDraft(option); viewModel.setCellInput(state.selectedRow, state.selectedCol, option) },
                            label = { Text(option) }
                        )
                    }
                }
            }
            val sCol = state.slicerCol
            if (sCol != null) {
                val distinctVals = remember(activeSheet.cells, sCol) {
                    activeSheet.cells.filter { it.col == sCol && it.row > 0 && it.cachedDisplay.isNotBlank() }.map { it.cachedDisplay }.distinct().take(15)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Slicer (${viewModel.engine.colIndexToLetter(sCol)}):", style = MaterialTheme.typography.labelSmall, color = colors.sheetsAccent)
                    FilterChip(selected = activeSheet.activeFilters[sCol] == null, onClick = { viewModel.setColumnFilter(sCol, "") }, label = { Text("All") })
                    distinctVals.forEach { v ->
                        FilterChip(
                            selected = activeSheet.activeFilters[sCol].equals(v, true),
                            onClick = { viewModel.setColumnFilter(sCol, v) },
                            label = { Text(v) }
                        )
                    }
                }
            }
            if (activeSheet.outlineGroups.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Outlines:", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                    activeSheet.outlineGroups.forEach { grp ->
                        FilterChip(
                            selected = grp.collapsed,
                            onClick = { viewModel.toggleOutlineGroup(grp.id) },
                            label = { Text("Rows ${grp.startRow + 1}-${grp.endRow + 1} (${if (grp.collapsed) "+" else "-"})") }
                        )
                    }
                }
            }
            SparklineStrip(sheet = activeSheet, cellMap = cellMap, onRemove = { viewModel.removeSparkline(it) })
        }

        // Virtualized Spreadsheet Grid (+ Optional Split Top Frozen Pane)
        if (activeSheet != null) {
            val visibleCols = remember(activeSheet.colCount, activeSheet.hiddenCols) {
                (0 until activeSheet.colCount).filterNot { it in activeSheet.hiddenCols }
            }
            val visibleRows = remember(activeSheet.rowCount, activeSheet.activeFilters, activeSheet.hiddenRows, cellMap) {
                (0 until activeSheet.rowCount).filter { r ->
                    if (r in activeSheet.hiddenRows) false
                    else if (activeSheet.activeFilters.isEmpty() || r == 0) true
                    else activeSheet.activeFilters.all { (fCol, query) ->
                        cellMap[r to fCol]?.cachedDisplay.orEmpty().contains(query, ignoreCase = true)
                    }
                }
            }

            // Column Header Row
            Row(modifier = Modifier.fillMaxWidth().background(colors.secondaryBackground)) {
                Box(
                    modifier = Modifier.width(rowHeaderWidth).height(30.dp).border(0.5.dp, colors.border),
                    contentAlignment = Alignment.Center
                ) { Text("", style = MaterialTheme.typography.labelSmall) }
                Row(modifier = Modifier.horizontalScroll(horizontalGridScroll)) {
                    visibleCols.forEach { c ->
                        val colW = ((activeSheet.columnWidthsDp[c] ?: 96f) * state.zoom).dp
                        val isColSelected = c in minOf(state.selectedCol, state.selectionEndCol)..maxOf(state.selectedCol, state.selectionEndCol)
                        val hasFilter = activeSheet.activeFilters.containsKey(c)
                        val isFrozenCol = c < activeSheet.frozenCols
                        Box(
                            modifier = Modifier
                                .width(colW)
                                .height(30.dp)
                                .background(
                                    when {
                                        isColSelected -> colors.sheetsAccent.copy(alpha = 0.18f)
                                        isFrozenCol -> colors.accentSubtle.copy(alpha = 0.45f)
                                        else -> colors.secondaryBackground
                                    }
                                )
                                .border(0.5.dp, colors.border)
                                .clickable { viewModel.selectCell(state.selectedRow, c) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = viewModel.engine.colIndexToLetter(c) + if (hasFilter) " ▾" else "",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoCodeFont, fontWeight = if (isColSelected || isFrozenCol) FontWeight.Bold else FontWeight.Medium),
                                color = if (isColSelected || hasFilter) colors.sheetsAccent else colors.secondaryText
                            )
                        }
                    }
                }
            }

            // Split-Pane Header Rows (shows top 3 frozen/summary rows pinned if splitPaneEnabled)
            if (state.splitPaneEnabled) {
                Column(modifier = Modifier.fillMaxWidth().border(1.dp, colors.sheetsAccent)) {
                    (0..minOf(2, activeSheet.rowCount - 1)).forEach { r ->
                        SheetGridRow(
                            r = r,
                            sheet = activeSheet,
                            visibleCols = visibleCols,
                            cellMap = cellMap,
                            selectedRow = state.selectedRow,
                            selectedCol = state.selectedCol,
                            selectionEndRow = state.selectionEndRow,
                            selectionEndCol = state.selectionEndCol,
                            zoom = state.zoom,
                            rowHeaderWidth = rowHeaderWidth,
                            horizontalScroll = horizontalGridScroll,
                            onSelect = { row, col, ext -> viewModel.selectCell(row, col, ext) }
                        )
                    }
                }
            }

            // Main Virtualized Rows
            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                items(visibleRows.size, key = { visibleRows[it] }) { idx ->
                    val r = visibleRows[idx]
                    SheetGridRow(
                        r = r,
                        sheet = activeSheet,
                        visibleCols = visibleCols,
                        cellMap = cellMap,
                        selectedRow = state.selectedRow,
                        selectedCol = state.selectedCol,
                        selectionEndRow = state.selectionEndRow,
                        selectionEndCol = state.selectionEndCol,
                        zoom = state.zoom,
                        rowHeaderWidth = rowHeaderWidth,
                        horizontalScroll = horizontalGridScroll,
                        onSelect = { row, col, ext -> viewModel.selectCell(row, col, ext) }
                    )
                }
            }
        }

        // Bottom Sheet Tabs + Status Bar (Selection Sum / Avg / Count)
        if (workbook != null) {
            val r1 = minOf(state.selectedRow, state.selectionEndRow)
            val r2 = maxOf(state.selectedRow, state.selectionEndRow)
            val c1 = minOf(state.selectedCol, state.selectionEndCol)
            val c2 = maxOf(state.selectedCol, state.selectionEndCol)
            val selNums = remember(r1, r2, c1, c2, cellMap) {
                val list = mutableListOf<Double>()
                for (r in r1..r2) for (c in c1..c2) {
                    cellMap[r to c]?.cachedDisplay?.let { SheetProEngine.parseNumericValue(it) }?.let(list::add)
                }
                list
            }
            Surface(color = colors.secondaryBackground, border = BorderStroke(1.dp, colors.border)) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        workbook.sheets.forEachIndexed { idx, sheet ->
                            val active = idx == workbook.activeSheetIndex
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (active) colors.surface else Color.Transparent,
                                border = BorderStroke(1.dp, if (active) colors.sheetsAccent else Color.Transparent),
                                modifier = Modifier.combinedClickable(
                                    onClick = { viewModel.switchSheet(idx) },
                                    onLongClick = { if (active) showRenameSheetDialog = true }
                                )
                            ) {
                                Text(
                                    text = sheet.name + if (sheet.protectedLockHash != null) " 🔒" else "",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) colors.sheetsAccent else colors.secondaryText,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                        IconButton(onClick = { viewModel.addSheet() }, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(Icons.Outlined.Add, contentDescription = "Add sheet", tint = colors.primaryText, modifier = Modifier.size(18.dp))
                        }
                        TextButton(onClick = { showRenameSheetDialog = true }) { Text("Rename Sheet") }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (selNums.isEmpty()) "Ready • Long-press cell to extend range"
                            else "Count: ${selNums.size} • Sum: ${formatRawNumber(selNums.sum())} • Avg: ${formatRawNumber(selNums.average())}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoCodeFont),
                            color = colors.secondaryText
                        )
                        Text("${(state.zoom * 100).toInt()}%", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoCodeFont), color = colors.sheetsAccent)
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
                    SheetProEngine.parseNumericValue(c.cachedDisplay)?.let { viewModel.engine.cellRefLabel(c.row, c.col) to it.toFloat() }
                }
                .take(14)
        }
        AlertDialog(
            onDismissRequest = { viewModel.showChart(null) },
            title = { Text("${chartType.label} Chart (${activeSheet.name})") },
            text = {
                if (numericPoints.isEmpty()) Text("Enter numeric values in cells to visualize a chart.")
                else Column {
                    SheetCanvasChart(type = chartType, points = numericPoints, accent = colors.sheetsAccent, gridColor = colors.border)
                    Spacer(Modifier.height(8.dp))
                    Text(numericPoints.joinToString(" • ") { "${it.first}: ${it.second.toInt()}" }, style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoCodeFont), color = colors.secondaryText)
                }
            },
            confirmButton = { TextButton(onClick = { viewModel.showChart(null) }) { Text("Close") } }
        )
    }

    state.statusMessage?.let { msg ->
        AlertDialog(onDismissRequest = { viewModel.dismissStatus() }, title = { Text("MonoSheet") }, text = { Text(msg) }, confirmButton = { TextButton(onClick = { viewModel.dismissStatus() }) { Text("OK") } })
    }

    state.auditIssues?.let { issues ->
        SheetFormulaAuditDialog(issues = issues, onDismiss = { viewModel.dismissAudit() })
    }

    if (showPivotDialog && activeSheet != null) PivotTableDialog(activeSheet, viewModel.engine, { g, v, a -> viewModel.createPivotTable(g, v, a) }, { showPivotDialog = false })
    if (showConditionalDialog && activeSheet != null) ConditionalFormatDialog(activeSheet, state.selectedCol, viewModel.engine, { c, cond, th, bg, fg -> viewModel.addConditionalRule(c, cond, th, bg, fg) }, { viewModel.removeConditionalRule(it) }, { showConditionalDialog = false })
    if (showValidationDialog && activeSheet != null) DataValidationDialog(viewModel.engine.colIndexToLetter(state.selectedCol), activeSheet.validations.firstOrNull { it.col == state.selectedCol }?.allowedValues.orEmpty(), { viewModel.setColumnValidation(state.selectedCol, it) }, { showValidationDialog = false })
    if (showFilterDialog && activeSheet != null) ColumnFilterDialog(viewModel.engine.colIndexToLetter(state.selectedCol), activeSheet.activeFilters[state.selectedCol].orEmpty(), { viewModel.setColumnFilter(state.selectedCol, it) }, { viewModel.clearAllFilters() }, { showFilterDialog = false })
    if (showGoalSeekDialog) GoalSeekDialog(viewModel.engine.cellRefLabel(state.selectedRow, state.selectedCol), viewModel.engine, { tr, tc, tv, cr, cc -> viewModel.runGoalSeek(tr, tc, tv, cr, cc) }, { showGoalSeekDialog = false })
    if (showCommentDialog) CellCommentDialog(viewModel.engine.cellRefLabel(state.selectedRow, state.selectedCol), selectedCell?.comment.orEmpty(), { viewModel.setCellComment(state.selectedRow, state.selectedCol, it) }, { showCommentDialog = false })
    if (showSparklineDialog) SparklineDialog(state.selectedRow, { l, r, sc, ec -> viewModel.addSparkline(l, r, sc, ec) }, { showSparklineDialog = false })
    if (showFindReplaceDialog) SheetFindReplaceDialog({ q, r, all -> viewModel.findAndReplace(q, r, all) }, { showFindReplaceDialog = false })
    if (showStyleDimsDialog && activeSheet != null) SheetCellStyleAndDimsDialog(activeSheet, state.selectedRow, state.selectedCol, selectedCell?.style ?: com.example.monooffice.engines.monosheet.CellStyle(), { viewModel.updateSelectedCellStyle(it) }, { viewModel.setColumnWidth(state.selectedCol, it) }, { viewModel.setRowHeight(state.selectedRow, it) }, { showStyleDimsDialog = false })
    if (showNamedFnDialog && workbook != null) NamedRangesAndFunctionsDialog(workbook, { n, r -> viewModel.addNamedRange(n, r) }, { n, e -> viewModel.addCustomFunction(n, e) }, { showNamedFnDialog = false })
    if (showScenariosDialog && workbook != null) ScenariosAndDataTableDialog(workbook, state.dataTablePreview, { viewModel.saveScenario(it) }, { viewModel.applyScenario(it) }, { f, i, v -> viewModel.runOneVarDataTable(f, i, v) }, { viewModel.dismissDataTable() }, { showScenariosDialog = false })
    if (showSecurityReviewDialog && workbook != null && activeSheet != null) SheetSecurityAndReviewDialog(workbook, activeSheet, { viewModel.setWorkbookPassword(it) }, { viewModel.toggleSheetProtection(it) }, { viewModel.toggleTrackChanges() }, { showSecurityReviewDialog = false })
    if (showImportDbDialog) ImportFromMonoDataDialog(viewModel, { showImportDbDialog = false })
    if (showMacroDialog && workbook != null) SheetMacroDialog(workbook.macros, state.isRecordingMacro, state.recordedActions.size, { viewModel.toggleMacroRecording() }, { viewModel.saveRecordedMacro(it) }, { viewModel.runMacro(it) }, { showMacroDialog = false })

    if (showJumpDialog) {
        var ref by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showJumpDialog = false },
            title = { Text("Go To Cell Reference") },
            text = { OutlinedTextField(value = ref, onValueChange = { ref = it.uppercase() }, label = { Text("Cell Ref (e.g. C12)") }, singleLine = true) },
            confirmButton = { TextButton(onClick = { viewModel.jumpToRef(ref); showJumpDialog = false }) { Text("Go") } },
            dismissButton = { TextButton(onClick = { showJumpDialog = false }) { Text("Cancel") } }
        )
    }
    if (showRenameSheetDialog && activeSheet != null) {
        var name by remember { mutableStateOf(activeSheet.name) }
        AlertDialog(
            onDismissRequest = { showRenameSheetDialog = false },
            title = { Text("Manage Active Sheet") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Sheet Name") }, singleLine = true) },
            confirmButton = { TextButton(onClick = { viewModel.renameActiveSheet(name); showRenameSheetDialog = false }) { Text("Rename") } },
            dismissButton = {
                Row {
                    if ((workbook?.sheets?.size ?: 1) > 1) {
                        TextButton(onClick = { viewModel.deleteActiveSheet(); showRenameSheetDialog = false }) { Text("Delete", color = colors.danger) }
                    }
                    TextButton(onClick = { showRenameSheetDialog = false }) { Text("Cancel") }
                }
            }
        )
    }
    if (showTextToColsDialog) {
        var delim by remember { mutableStateOf(",") }
        AlertDialog(
            onDismissRequest = { showTextToColsDialog = false },
            title = { Text("Text to Columns") },
            text = { OutlinedTextField(value = delim, onValueChange = { delim = it }, label = { Text("Delimiter (e.g. , ; | or space)") }, singleLine = true) },
            confirmButton = { TextButton(onClick = { viewModel.runTextToColumns(delim); showTextToColsDialog = false }) { Text("Split") } },
            dismissButton = { TextButton(onClick = { showTextToColsDialog = false }) { Text("Cancel") } }
        )
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun SheetGridRow(
    r: Int,
    sheet: MonoWorksheet,
    visibleCols: List<Int>,
    cellMap: Map<Pair<Int, Int>, com.example.monooffice.engines.monosheet.CellEntry>,
    selectedRow: Int,
    selectedCol: Int,
    selectionEndRow: Int,
    selectionEndCol: Int,
    zoom: Float,
    rowHeaderWidth: androidx.compose.ui.unit.Dp,
    horizontalScroll: androidx.compose.foundation.ScrollState,
    onSelect: (Int, Int, Boolean) -> Unit
) {
    val colors = LocalMonoColors.current
    val gridBorderColor = if (sheet.showGridlines) colors.border else Color.Transparent
    val rowH = ((sheet.rowHeightsDp[r] ?: 34f) * zoom).dp
    val r1 = minOf(selectedRow, selectionEndRow)
    val r2 = maxOf(selectedRow, selectionEndRow)
    val c1 = minOf(selectedCol, selectionEndCol)
    val c2 = maxOf(selectedCol, selectionEndCol)
    val isRowInRange = r in r1..r2

    Row(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .width(rowHeaderWidth)
                .height(rowH)
                .background(if (isRowInRange) colors.sheetsAccent.copy(alpha = 0.16f) else colors.secondaryBackground)
                .border(0.5.dp, colors.border)
                .clickable { onSelect(r, selectedCol, false) },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "${r + 1}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoCodeFont),
                color = if (isRowInRange) colors.sheetsAccent else colors.secondaryText
            )
        }

        Row(modifier = Modifier.horizontalScroll(horizontalScroll)) {
            visibleCols.forEach { c ->
                val colW = ((sheet.columnWidthsDp[c] ?: 96f) * zoom).dp
                val cell = cellMap[r to c]
                val isPrimary = r == selectedRow && c == selectedCol
                val isInRange = r in r1..r2 && c in c1..c2
                val merged = sheet.mergedRanges.firstOrNull { r in it.startRow..it.endRow && c in it.startCol..it.endCol }
                val display = if (merged != null && (r != merged.startRow || c != merged.startCol)) "" else (cell?.cachedDisplay ?: "")
                val condRule = if (cell != null && sheet.conditionalRules.isNotEmpty()) SheetProEngine.evaluateConditionalRule(cell, sheet.conditionalRules) else null
                val condBg = condRule?.let { runCatching { Color(android.graphics.Color.parseColor(it.backgroundHex)) }.getOrNull() }
                val condFg = condRule?.let { runCatching { Color(android.graphics.Color.parseColor(it.textHex)) }.getOrNull() }
                val customBg = cell?.style?.backgroundHex?.let { runCatching { Color(android.graphics.Color.parseColor(it)) }.getOrNull() }
                val customFg = cell?.style?.textColorHex?.let { runCatching { Color(android.graphics.Color.parseColor(it)) }.getOrNull() }

                val isNum = display.removePrefix("$").removePrefix("€").removeSuffix("%").replace(",", "").toDoubleOrNull() != null
                val align = when (cell?.style?.alignment) {
                    CellAlignment.LEFT -> TextAlign.Start
                    CellAlignment.CENTER -> TextAlign.Center
                    CellAlignment.RIGHT -> TextAlign.End
                    else -> if (isNum) TextAlign.End else TextAlign.Start
                }
                val cellBg = when {
                    isPrimary -> colors.sheetsAccent.copy(alpha = 0.16f)
                    isInRange -> colors.sheetsAccent.copy(alpha = 0.08f)
                    condBg != null -> condBg
                    customBg != null -> customBg
                    c < sheet.frozenCols -> colors.secondaryBackground.copy(alpha = 0.4f)
                    else -> colors.surface
                }
                val deco = when {
                    cell?.style?.underline == true && cell.style.strikethrough -> TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough))
                    cell?.style?.underline == true -> TextDecoration.Underline
                    cell?.style?.strikethrough == true -> TextDecoration.LineThrough
                    else -> TextDecoration.None
                }
                val borderW = when {
                    isPrimary -> 1.8.dp
                    cell?.style?.borderStyle == BorderStyle.MEDIUM || cell?.style?.borderStyle == BorderStyle.DOUBLE -> 1.4.dp
                    else -> 0.5.dp
                }
                val borderC = when {
                    isPrimary -> colors.sheetsAccent
                    merged != null -> colors.sheetsAccent.copy(alpha = 0.4f)
                    cell?.style?.borderStyle != null && cell.style.borderStyle != BorderStyle.NONE -> colors.primaryText.copy(alpha = 0.65f)
                    else -> gridBorderColor
                }

                Box(
                    modifier = Modifier
                        .width(colW)
                        .height(rowH)
                        .background(cellBg)
                        .border(width = borderW, color = borderC)
                        .combinedClickable(
                            onClick = { onSelect(r, c, false) },
                            onLongClick = { onSelect(r, c, true) }
                        )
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
                            textDecoration = deco,
                            fontSize = ((cell?.style?.fontSizeSp ?: 12.5f) * zoom).sp
                        ),
                        color = when {
                            cell?.errorCode != null -> colors.danger
                            condFg != null -> condFg
                            customFg != null -> customFg
                            else -> colors.primaryText
                        },
                        maxLines = if (cell?.style?.wrapText == true) 3 else 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = align,
                        modifier = if ((cell?.style?.rotationDeg ?: 0) != 0) Modifier.rotate(cell!!.style.rotationDeg.toFloat()) else Modifier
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
