package com.example.monooffice.features.sheets

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.monooffice.core.database.MonoRepository
import com.example.monooffice.core.model.MonoDocumentType
import com.example.monooffice.core.printing.MonoPrintHelper
import com.example.monooffice.core.security.MonoSecurityHelper
import com.example.monooffice.engines.monosheet.CellEntry
import com.example.monooffice.engines.monosheet.CellStyle
import com.example.monooffice.engines.monosheet.ConditionalCondition
import com.example.monooffice.engines.monosheet.ConditionalFormatRule
import com.example.monooffice.engines.monosheet.DataValidationRule
import com.example.monooffice.engines.monosheet.FormulaAuditIssue
import com.example.monooffice.engines.monosheet.FormulaEngine
import com.example.monooffice.engines.monosheet.MergedRange
import com.example.monooffice.engines.monosheet.MonoWorkbook
import com.example.monooffice.engines.monosheet.MonoWorksheet
import com.example.monooffice.engines.monosheet.PivotAggregation
import com.example.monooffice.engines.monosheet.RowOutlineGroup
import com.example.monooffice.engines.monosheet.SheetChangeRecord
import com.example.monooffice.engines.monosheet.SheetChartType
import com.example.monooffice.engines.monosheet.SheetMacro
import com.example.monooffice.engines.monosheet.SheetProEngine
import com.example.monooffice.engines.monosheet.SheetScenario
import com.example.monooffice.engines.monosheet.SparklineConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

enum class SheetsRibbonTab(val label: String) {
    HOME("Home"),
    INSERT("Insert"),
    FORMULAS("Formulas"),
    DATA("Data"),
    REVIEW("Review"),
    VIEW("View")
}

data class SheetsUiState(
    val workbook: MonoWorkbook? = null,
    val selectedRow: Int = 0,
    val selectedCol: Int = 0,
    val selectionEndRow: Int = 0,
    val selectionEndCol: Int = 0,
    val formulaDraft: String = "",
    val activeTab: SheetsRibbonTab = SheetsRibbonTab.HOME,
    val ribbonExpanded: Boolean = true,
    val zoom: Float = 1.0f,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val saveLabel: String = "Saved locally",
    val chartType: SheetChartType? = null,
    val statusMessage: String? = null,
    val splitPaneEnabled: Boolean = false,
    val slicerCol: Int? = null,
    val isPasswordLocked: Boolean = false,
    val formatPainterStyle: CellStyle? = null,
    val clipboardRaw: String? = null,
    val clipboardStyle: CellStyle? = null,
    val isRecordingMacro: Boolean = false,
    val recordedActions: List<String> = emptyList(),
    val auditIssues: List<FormulaAuditIssue>? = null,
    val dataTablePreview: List<Pair<Double, Double?>>? = null
)

class SheetsViewModel(
    private val docId: String,
    private val repository: MonoRepository
) : ViewModel() {

    val engine: FormulaEngine = repository.formulaEngine
    private val _uiState = MutableStateFlow(SheetsUiState())
    val uiState: StateFlow<SheetsUiState> = _uiState.asStateFlow()

    private val undoStack = ArrayDeque<MonoWorkbook>()
    private val redoStack = ArrayDeque<MonoWorkbook>()
    private var autosaveJob: Job? = null

    init {
        viewModelScope.launch {
            val loaded = repository.loadWorkbook(docId)
            val wb = loaded ?: MonoWorkbook(id = docId, title = "Workbook", sheets = listOf(MonoWorksheet(name = "Sheet1")))
            val safeWb = if (wb.sheets.isEmpty()) wb.copy(sheets = listOf(MonoWorksheet(name = "Sheet1")), activeSheetIndex = 0) else wb
            val activeSheet = safeWb.sheets.getOrNull(safeWb.activeSheetIndex.coerceIn(0, safeWb.sheets.lastIndex))
            val initialCell = activeSheet?.cells?.firstOrNull { it.row == 0 && it.col == 0 }
            _uiState.update {
                it.copy(
                    workbook = safeWb,
                    formulaDraft = initialCell?.rawInput ?: "",
                    isPasswordLocked = safeWb.passwordHash != null
                )
            }
            if (loaded == null) scheduleAutosave()
        }
    }

    fun unlockWorkbook(password: String): Boolean {
        val hash = _uiState.value.workbook?.passwordHash ?: return true
        val ok = MonoSecurityHelper.verifyPassword(password, hash)
        if (ok) _uiState.update { it.copy(isPasswordLocked = false, statusMessage = "Workbook unlocked") }
        return ok
    }

    fun setWorkbookPassword(password: String) {
        val wb = _uiState.value.workbook ?: return
        val nextHash = if (password.isBlank()) null else MonoSecurityHelper.hashPassword(password)
        applyWorkbookUpdate(wb.copy(passwordHash = nextHash))
        _uiState.update {
            it.copy(
                isPasswordLocked = false,
                statusMessage = if (nextHash == null) "Workbook password removed" else "Workbook password protection enabled"
            )
        }
    }

    fun selectTab(tab: SheetsRibbonTab) = _uiState.update { it.copy(activeTab = tab) }
    fun toggleRibbonExpanded() = _uiState.update { it.copy(ribbonExpanded = !it.ribbonExpanded) }

    fun selectCell(row: Int, col: Int, extendRange: Boolean = false) {
        val wb = _uiState.value.workbook ?: return
        val sheet = wb.sheets.getOrNull(wb.activeSheetIndex) ?: return
        val painter = _uiState.value.formatPainterStyle
        if (painter != null && !extendRange) {
            _uiState.update { it.copy(selectedRow = row, selectedCol = col, selectionEndRow = row, selectionEndCol = col, formatPainterStyle = null) }
            updateSelectedCellStyle { painter }
            return
        }
        val entry = sheet.cells.firstOrNull { it.row == row && it.col == col }
        _uiState.update {
            if (extendRange) {
                it.copy(selectionEndRow = row, selectionEndCol = col)
            } else {
                it.copy(
                    selectedRow = row,
                    selectedCol = col,
                    selectionEndRow = row,
                    selectionEndCol = col,
                    formulaDraft = entry?.rawInput ?: ""
                )
            }
        }
    }

    fun jumpToRef(refText: String): Boolean {
        val coord = engine.parseCellRef(refText) ?: return false
        selectCell(coord.first, coord.second)
        return true
    }

    fun updateFormulaDraft(text: String) = _uiState.update { it.copy(formulaDraft = text) }

    fun commitFormulaDraft() {
        val state = _uiState.value
        setCellInput(state.selectedRow, state.selectedCol, state.formulaDraft)
    }

    fun insertFormulaTemplate(fnName: String) {
        val current = _uiState.value.formulaDraft
        val next = if (current.startsWith("=")) "$current$fnName(" else "=$fnName("
        _uiState.update { it.copy(formulaDraft = next) }
    }

    private fun isSheetLocked(sheet: MonoWorksheet): Boolean {
        if (sheet.protectedLockHash != null) {
            _uiState.update { it.copy(statusMessage = "Sheet \"${sheet.name}\" is protected. Unprotect it in Review tab to edit.") }
            return true
        }
        return false
    }

    fun toggleSheetProtection(pinOrBlank: String) {
        val wb = _uiState.value.workbook ?: return
        val idx = wb.activeSheetIndex
        val sheet = wb.sheets.getOrNull(idx) ?: return
        val nextHash = if (sheet.protectedLockHash == null) MonoSecurityHelper.hashPassword(pinOrBlank.ifBlank { "mono" }) else null
        val sheets = wb.sheets.toMutableList().apply { set(idx, sheet.copy(protectedLockHash = nextHash)) }
        applyWorkbookUpdate(wb.copy(sheets = sheets))
        _uiState.update { it.copy(statusMessage = if (nextHash != null) "Sheet protected" else "Sheet protection removed") }
    }

    fun setCellInput(row: Int, col: Int, rawInput: String) {
        val wb = _uiState.value.workbook ?: return
        val sheetIdx = wb.activeSheetIndex
        val sheet = wb.sheets.getOrNull(sheetIdx) ?: return
        if (isSheetLocked(sheet)) return
        pushUndo(wb)

        val mutableCells = sheet.cells.toMutableList()
        val existingIdx = mutableCells.indexOfFirst { it.row == row && it.col == col }
        val prevRaw = if (existingIdx >= 0) mutableCells[existingIdx].rawInput else ""
        if (rawInput.isEmpty()) {
            if (existingIdx >= 0) {
                val style = mutableCells[existingIdx].style
                if (style == CellStyle()) mutableCells.removeAt(existingIdx)
                else mutableCells[existingIdx] = mutableCells[existingIdx].copy(rawInput = "", cachedDisplay = "", errorCode = null)
            }
        } else {
            if (existingIdx >= 0) mutableCells[existingIdx] = mutableCells[existingIdx].copy(rawInput = rawInput)
            else mutableCells.add(CellEntry(row = row, col = col, rawInput = rawInput))
        }

        val nextHistory = if (sheet.trackChangesEnabled && prevRaw != rawInput) {
            sheet.changeHistory + SheetChangeRecord(
                cellRef = engine.cellRefLabel(row, col),
                oldValue = prevRaw,
                newValue = rawInput
            )
        } else sheet.changeHistory

        val updatedSheets = wb.sheets.toMutableList().apply {
            set(sheetIdx, sheet.copy(cells = mutableCells, changeHistory = nextHistory))
        }
        val recalced = engine.recalculate(wb.copy(sheets = updatedSheets))
        recordMacroStep("SET:$rawInput")
        applyWorkbookUpdate(recalced, formulaText = rawInput)
    }

    fun updateSelectedCellStyle(transform: (CellStyle) -> CellStyle) {
        val state = _uiState.value
        val wb = state.workbook ?: return
        val sheetIdx = wb.activeSheetIndex
        val sheet = wb.sheets.getOrNull(sheetIdx) ?: return
        if (isSheetLocked(sheet)) return
        pushUndo(wb)

        val r1 = minOf(state.selectedRow, state.selectionEndRow)
        val r2 = maxOf(state.selectedRow, state.selectionEndRow)
        val c1 = minOf(state.selectedCol, state.selectionEndCol)
        val c2 = maxOf(state.selectedCol, state.selectionEndCol)

        val map = sheet.cells.associateBy { it.row to it.col }.toMutableMap()
        for (r in r1..r2) {
            for (c in c1..c2) {
                val existing = map[r to c] ?: CellEntry(r, c)
                map[r to c] = existing.copy(style = transform(existing.style))
            }
        }
        val updatedSheets = wb.sheets.toMutableList().apply { set(sheetIdx, sheet.copy(cells = map.values.toList())) }
        recordMacroStep("STYLE")
        applyWorkbookUpdate(engine.recalculate(wb.copy(sheets = updatedSheets)))
    }

    fun copySelectedCell() {
        val s = _uiState.value
        val sheet = s.workbook?.sheets?.getOrNull(s.workbook.activeSheetIndex) ?: return
        val cell = sheet.cells.firstOrNull { it.row == s.selectedRow && it.col == s.selectedCol }
        _uiState.update { it.copy(clipboardRaw = cell?.rawInput ?: "", clipboardStyle = cell?.style, statusMessage = "Copied ${engine.cellRefLabel(s.selectedRow, s.selectedCol)}") }
    }

    fun cutSelectedCell() {
        val s = _uiState.value
        copySelectedCell()
        setCellInput(s.selectedRow, s.selectedCol, "")
    }

    fun pasteToSelectedCell() {
        val s = _uiState.value
        val raw = s.clipboardRaw ?: return
        setCellInput(s.selectedRow, s.selectedCol, raw)
        s.clipboardStyle?.let { st -> updateSelectedCellStyle { st } }
    }

    fun toggleFormatPainter() {
        val s = _uiState.value
        if (s.formatPainterStyle != null) {
            _uiState.update { it.copy(formatPainterStyle = null) }
            return
        }
        val sheet = s.workbook?.sheets?.getOrNull(s.workbook.activeSheetIndex) ?: return
        val style = sheet.cells.firstOrNull { it.row == s.selectedRow && it.col == s.selectedCol }?.style ?: CellStyle()
        _uiState.update { it.copy(formatPainterStyle = style, statusMessage = "Format Painter active: tap destination cell") }
    }

    fun mergeOrUnmergeSelection() {
        val s = _uiState.value
        val wb = s.workbook ?: return
        val idx = wb.activeSheetIndex
        val sheet = wb.sheets.getOrNull(idx) ?: return
        if (isSheetLocked(sheet)) return
        val r1 = minOf(s.selectedRow, s.selectionEndRow)
        val r2 = maxOf(s.selectedRow, s.selectionEndRow)
        val c1 = minOf(s.selectedCol, s.selectionEndCol)
        val c2 = maxOf(s.selectedCol, s.selectionEndCol)
        val existing = sheet.mergedRanges.firstOrNull { it.startRow <= s.selectedRow && s.selectedRow <= it.endRow && it.startCol <= s.selectedCol && s.selectedCol <= it.endCol }
        pushUndo(wb)
        val nextMerged = if (existing != null) {
            sheet.mergedRanges - existing
        } else {
            val endR = if (r1 == r2 && c1 == c2) r1 else r2
            val endC = if (r1 == r2 && c1 == c2) (c1 + 1).coerceAtMost(sheet.colCount - 1) else c2
            sheet.mergedRanges + MergedRange(r1, c1, endR, endC)
        }
        val sheets = wb.sheets.toMutableList().apply { set(idx, sheet.copy(mergedRanges = nextMerged)) }
        applyWorkbookUpdate(wb.copy(sheets = sheets))
    }

    fun runFillSeriesDown(rowsCount: Int = 5) {
        val s = _uiState.value
        val wb = s.workbook ?: return
        val idx = wb.activeSheetIndex
        val sheet = wb.sheets.getOrNull(idx) ?: return
        if (isSheetLocked(sheet)) return
        pushUndo(wb)
        val endR = maxOf(s.selectionEndRow, s.selectedRow + rowsCount).coerceAtMost(sheet.rowCount - 1)
        val filled = SheetProEngine.fillSeries(sheet, s.selectedRow, s.selectedCol, endR, s.selectionEndCol, engine)
        val sheets = wb.sheets.toMutableList().apply { set(idx, filled) }
        applyWorkbookUpdate(engine.recalculate(wb.copy(sheets = sheets)))
        _uiState.update { it.copy(statusMessage = "Filled series down to Row ${endR + 1}") }
    }

    fun runFlashFill() {
        val s = _uiState.value
        val wb = s.workbook ?: return
        val idx = wb.activeSheetIndex
        val sheet = wb.sheets.getOrNull(idx) ?: return
        if (isSheetLocked(sheet)) return
        pushUndo(wb)
        val filled = SheetProEngine.flashFillColumn(sheet, s.selectedRow, s.selectedCol)
        val sheets = wb.sheets.toMutableList().apply { set(idx, filled) }
        applyWorkbookUpdate(engine.recalculate(wb.copy(sheets = sheets)))
        _uiState.update { it.copy(statusMessage = "Flash Fill applied to Column ${engine.colIndexToLetter(s.selectedCol)}") }
    }

    fun runTextToColumns(delimiter: String) {
        val s = _uiState.value
        val wb = s.workbook ?: return
        val idx = wb.activeSheetIndex
        val sheet = wb.sheets.getOrNull(idx) ?: return
        if (isSheetLocked(sheet)) return
        pushUndo(wb)
        val next = SheetProEngine.textToColumns(sheet, s.selectedCol, delimiter)
        val sheets = wb.sheets.toMutableList().apply { set(idx, next) }
        applyWorkbookUpdate(engine.recalculate(wb.copy(sheets = sheets)))
        _uiState.update { it.copy(statusMessage = "Text to Columns completed") }
    }

    fun runRemoveDuplicates() {
        val s = _uiState.value
        val wb = s.workbook ?: return
        val idx = wb.activeSheetIndex
        val sheet = wb.sheets.getOrNull(idx) ?: return
        if (isSheetLocked(sheet)) return
        pushUndo(wb)
        val (next, removed) = SheetProEngine.removeDuplicates(sheet, s.selectedCol)
        val sheets = wb.sheets.toMutableList().apply { set(idx, next) }
        applyWorkbookUpdate(engine.recalculate(wb.copy(sheets = sheets)))
        _uiState.update { it.copy(statusMessage = "Removed $removed duplicate row(s)") }
    }

    fun runSubtotals(groupCol: Int, sumCol: Int) {
        val wb = _uiState.value.workbook ?: return
        val idx = wb.activeSheetIndex
        val sheet = wb.sheets.getOrNull(idx) ?: return
        if (isSheetLocked(sheet)) return
        pushUndo(wb)
        val next = SheetProEngine.insertSubtotalRows(sheet, groupCol, sumCol)
        val sheets = wb.sheets.toMutableList().apply { set(idx, next) }
        applyWorkbookUpdate(engine.recalculate(wb.copy(sheets = sheets)))
        _uiState.update { it.copy(statusMessage = "Inserted group subtotals") }
    }

    fun addOutlineGroup(startRow: Int, endRow: Int) {
        val wb = _uiState.value.workbook ?: return
        val idx = wb.activeSheetIndex
        val sheet = wb.sheets.getOrNull(idx) ?: return
        pushUndo(wb)
        val group = RowOutlineGroup(startRow = minOf(startRow, endRow), endRow = maxOf(startRow, endRow))
        val sheets = wb.sheets.toMutableList().apply { set(idx, sheet.copy(outlineGroups = sheet.outlineGroups + group)) }
        applyWorkbookUpdate(wb.copy(sheets = sheets))
    }

    fun toggleOutlineGroup(groupId: String) {
        val wb = _uiState.value.workbook ?: return
        val idx = wb.activeSheetIndex
        val sheet = wb.sheets.getOrNull(idx) ?: return
        val group = sheet.outlineGroups.firstOrNull { it.id == groupId } ?: return
        val nextCollapsed = !group.collapsed
        val nextGroups = sheet.outlineGroups.map { if (it.id == groupId) it.copy(collapsed = nextCollapsed) else it }
        val hidden = sheet.hiddenRows.toMutableSet()
        for (r in group.startRow..group.endRow) {
            if (nextCollapsed) hidden.add(r) else hidden.remove(r)
        }
        val sheets = wb.sheets.toMutableList().apply {
            set(idx, sheet.copy(outlineGroups = nextGroups, hiddenRows = hidden.toList()))
        }
        applyWorkbookUpdate(wb.copy(sheets = sheets))
    }

    fun insertRowAbove() {
        val s = _uiState.value
        val wb = s.workbook ?: return
        val idx = wb.activeSheetIndex
        val sheet = wb.sheets.getOrNull(idx) ?: return
        if (isSheetLocked(sheet)) return
        pushUndo(wb)
        val sheets = wb.sheets.toMutableList().apply { set(idx, SheetProEngine.shiftRowInsert(sheet, s.selectedRow)) }
        applyWorkbookUpdate(engine.recalculate(wb.copy(sheets = sheets)))
    }

    fun deleteSelectedRow() {
        val s = _uiState.value
        val wb = s.workbook ?: return
        val idx = wb.activeSheetIndex
        val sheet = wb.sheets.getOrNull(idx) ?: return
        if (isSheetLocked(sheet)) return
        pushUndo(wb)
        val sheets = wb.sheets.toMutableList().apply { set(idx, SheetProEngine.shiftRowDelete(sheet, s.selectedRow)) }
        applyWorkbookUpdate(engine.recalculate(wb.copy(sheets = sheets)))
    }

    fun insertColLeft() {
        val s = _uiState.value
        val wb = s.workbook ?: return
        val idx = wb.activeSheetIndex
        val sheet = wb.sheets.getOrNull(idx) ?: return
        if (isSheetLocked(sheet)) return
        pushUndo(wb)
        val sheets = wb.sheets.toMutableList().apply { set(idx, SheetProEngine.shiftColInsert(sheet, s.selectedCol)) }
        applyWorkbookUpdate(engine.recalculate(wb.copy(sheets = sheets)))
    }

    fun deleteSelectedCol() {
        val s = _uiState.value
        val wb = s.workbook ?: return
        val idx = wb.activeSheetIndex
        val sheet = wb.sheets.getOrNull(idx) ?: return
        if (isSheetLocked(sheet)) return
        pushUndo(wb)
        val sheets = wb.sheets.toMutableList().apply { set(idx, SheetProEngine.shiftColDelete(sheet, s.selectedCol)) }
        applyWorkbookUpdate(engine.recalculate(wb.copy(sheets = sheets)))
    }

    fun toggleHideSelectedRow() {
        val s = _uiState.value
        val wb = s.workbook ?: return
        val idx = wb.activeSheetIndex
        val sheet = wb.sheets.getOrNull(idx) ?: return
        val hidden = sheet.hiddenRows.toMutableSet()
        if (!hidden.add(s.selectedRow)) hidden.remove(s.selectedRow)
        val sheets = wb.sheets.toMutableList().apply { set(idx, sheet.copy(hiddenRows = hidden.toList())) }
        applyWorkbookUpdate(wb.copy(sheets = sheets))
    }

    fun toggleHideSelectedCol() {
        val s = _uiState.value
        val wb = s.workbook ?: return
        val idx = wb.activeSheetIndex
        val sheet = wb.sheets.getOrNull(idx) ?: return
        val hidden = sheet.hiddenCols.toMutableSet()
        if (!hidden.add(s.selectedCol)) hidden.remove(s.selectedCol)
        val sheets = wb.sheets.toMutableList().apply { set(idx, sheet.copy(hiddenCols = hidden.toList())) }
        applyWorkbookUpdate(wb.copy(sheets = sheets))
    }

    fun unhideAllRowsAndCols() {
        val wb = _uiState.value.workbook ?: return
        val idx = wb.activeSheetIndex
        val sheet = wb.sheets.getOrNull(idx) ?: return
        val sheets = wb.sheets.toMutableList().apply { set(idx, sheet.copy(hiddenRows = emptyList(), hiddenCols = emptyList())) }
        applyWorkbookUpdate(wb.copy(sheets = sheets))
    }

    fun setColumnWidth(col: Int, widthDp: Float) {
        val wb = _uiState.value.workbook ?: return
        val idx = wb.activeSheetIndex
        val sheet = wb.sheets.getOrNull(idx) ?: return
        val next = sheet.columnWidthsDp.toMutableMap().apply { put(col, widthDp.coerceIn(56f, 260f)) }
        val sheets = wb.sheets.toMutableList().apply { set(idx, sheet.copy(columnWidthsDp = next)) }
        applyWorkbookUpdate(wb.copy(sheets = sheets))
    }

    fun setRowHeight(row: Int, heightDp: Float) {
        val wb = _uiState.value.workbook ?: return
        val idx = wb.activeSheetIndex
        val sheet = wb.sheets.getOrNull(idx) ?: return
        val next = sheet.rowHeightsDp.toMutableMap().apply { put(row, heightDp.coerceIn(26f, 140f)) }
        val sheets = wb.sheets.toMutableList().apply { set(idx, sheet.copy(rowHeightsDp = next)) }
        applyWorkbookUpdate(wb.copy(sheets = sheets))
    }

    fun switchSheet(index: Int) {
        val wb = _uiState.value.workbook ?: return
        if (index !in wb.sheets.indices) return
        val sheet = wb.sheets[index]
        val entry = sheet.cells.firstOrNull { it.row == 0 && it.col == 0 }
        _uiState.update {
            it.copy(
                workbook = wb.copy(activeSheetIndex = index),
                selectedRow = 0,
                selectedCol = 0,
                selectionEndRow = 0,
                selectionEndCol = 0,
                formulaDraft = entry?.rawInput ?: ""
            )
        }
    }

    fun addSheet() {
        val wb = _uiState.value.workbook ?: return
        pushUndo(wb)
        val newSheet = MonoWorksheet(name = "Sheet${wb.sheets.size + 1}")
        applyWorkbookUpdate(wb.copy(sheets = wb.sheets + newSheet, activeSheetIndex = wb.sheets.size), formulaText = "")
    }

    fun renameActiveSheet(name: String) {
        val wb = _uiState.value.workbook ?: return
        val idx = wb.activeSheetIndex
        val clean = name.trim().take(24).ifBlank { return }
        val sheets = wb.sheets.toMutableList().apply { set(idx, this[idx].copy(name = clean)) }
        applyWorkbookUpdate(engine.recalculate(wb.copy(sheets = sheets)))
    }

    fun deleteActiveSheet() {
        val wb = _uiState.value.workbook ?: return
        if (wb.sheets.size <= 1) return
        pushUndo(wb)
        val idx = wb.activeSheetIndex
        val nextSheets = wb.sheets.toMutableList().apply { removeAt(idx) }
        val nextIdx = idx.coerceAtMost(nextSheets.lastIndex)
        applyWorkbookUpdate(engine.recalculate(wb.copy(sheets = nextSheets, activeSheetIndex = nextIdx)))
    }

    fun sortActiveColumn(ascending: Boolean, multiColSecondary: Int? = null) {
        val state = _uiState.value
        val wb = state.workbook ?: return
        val sheetIdx = wb.activeSheetIndex
        val sheet = wb.sheets.getOrNull(sheetIdx) ?: return
        if (isSheetLocked(sheet)) return
        val col = state.selectedCol
        val populatedRows = sheet.cells.map { it.row }.distinct().sorted()
        if (populatedRows.size <= 1) return

        pushUndo(wb)
        val headerRow = populatedRows.first()
        val dataRows = populatedRows.drop(1)
        val byRow = sheet.cells.groupBy { it.row }
        val sortedData = dataRows.sortedWith { r1, r2 ->
            fun cmpCol(c: Int): Int {
                val v1 = byRow[r1]?.firstOrNull { it.col == c }?.cachedDisplay ?: ""
                val v2 = byRow[r2]?.firstOrNull { it.col == c }?.cachedDisplay ?: ""
                val n1 = SheetProEngine.parseNumericValue(v1)
                val n2 = SheetProEngine.parseNumericValue(v2)
                return if (n1 != null && n2 != null) n1.compareTo(n2) else v1.compareTo(v2, ignoreCase = true)
            }
            val primary = cmpCol(col)
            val res = if (primary != 0 || multiColSecondary == null) primary else cmpCol(multiColSecondary)
            if (ascending) res else -res
        }
        val remapped = mutableListOf<CellEntry>()
        byRow[headerRow]?.let { remapped.addAll(it) }
        sortedData.forEachIndexed { idx, oldRow ->
            val targetRow = dataRows[idx]
            byRow[oldRow]?.forEach { cell -> remapped.add(cell.copy(row = targetRow)) }
        }
        val updatedSheets = wb.sheets.toMutableList().apply { set(sheetIdx, sheet.copy(cells = remapped)) }
        applyWorkbookUpdate(engine.recalculate(wb.copy(sheets = updatedSheets)))
    }

    fun findAndReplace(query: String, replacement: String, replaceAll: Boolean) {
        val wb = _uiState.value.workbook ?: return
        val idx = wb.activeSheetIndex
        val sheet = wb.sheets.getOrNull(idx) ?: return
        pushUndo(wb)
        val (nextSheet, count) = SheetProEngine.findAndReplace(sheet, query, replacement, replaceAll)
        val sheets = wb.sheets.toMutableList().apply { set(idx, nextSheet) }
        applyWorkbookUpdate(engine.recalculate(wb.copy(sheets = sheets)))
        _uiState.update { it.copy(statusMessage = "Replaced $count cell(s)") }
    }

    fun addNamedRange(name: String, refOrRange: String) {
        val wb = _uiState.value.workbook ?: return
        if (name.isBlank() || refOrRange.isBlank()) return
        val next = wb.namedRanges.toMutableMap().apply { put(name.trim(), refOrRange.trim().uppercase()) }
        applyWorkbookUpdate(engine.recalculate(wb.copy(namedRanges = next)))
        _uiState.update { it.copy(statusMessage = "Named range \"$name\" saved") }
    }

    fun addCustomFunction(name: String, expression: String) {
        val wb = _uiState.value.workbook ?: return
        if (name.isBlank() || expression.isBlank()) return
        val next = wb.customFunctions.toMutableMap().apply { put(name.trim().uppercase(), expression.trim()) }
        applyWorkbookUpdate(engine.recalculate(wb.copy(customFunctions = next)))
        _uiState.update { it.copy(statusMessage = "Custom function ${name.uppercase()}() saved") }
    }

    fun runFormulaAudit() {
        val sheet = _uiState.value.workbook?.let { it.sheets.getOrNull(it.activeSheetIndex) } ?: return
        _uiState.update { it.copy(auditIssues = engine.auditFormulas(sheet)) }
    }

    fun dismissAudit() = _uiState.update { it.copy(auditIssues = null) }

    fun saveScenario(name: String) {
        val s = _uiState.value
        val wb = s.workbook ?: return
        val sheet = wb.sheets.getOrNull(wb.activeSheetIndex) ?: return
        val key = "${s.selectedRow}:${s.selectedCol}"
        val valStr = sheet.cells.firstOrNull { it.row == s.selectedRow && it.col == s.selectedCol }?.rawInput ?: ""
        val scenario = SheetScenario(name = name.ifBlank { "Scenario ${wb.scenarios.size + 1}" }, cellOverrides = mapOf(key to valStr))
        applyWorkbookUpdate(wb.copy(scenarios = wb.scenarios + scenario))
        _uiState.update { it.copy(statusMessage = "Saved scenario \"${scenario.name}\"") }
    }

    fun applyScenario(scenario: SheetScenario) {
        scenario.cellOverrides.forEach { (key, valStr) ->
            val parts = key.split(':')
            val r = parts.getOrNull(0)?.toIntOrNull() ?: return@forEach
            val c = parts.getOrNull(1)?.toIntOrNull() ?: return@forEach
            setCellInput(r, c, valStr)
        }
        _uiState.update { it.copy(statusMessage = "Applied scenario \"${scenario.name}\"") }
    }

    fun runOneVarDataTable(formulaRef: String, inputRef: String, valuesCsv: String) {
        val wb = _uiState.value.workbook ?: return
        val fCoord = engine.parseCellRef(formulaRef) ?: return
        val iCoord = engine.parseCellRef(inputRef) ?: return
        val vals = valuesCsv.split(',').mapNotNull { it.trim().toDoubleOrNull() }
        if (vals.isEmpty()) return
        val table = SheetProEngine.oneVariableDataTable(wb, engine, fCoord.first, fCoord.second, iCoord.first, iCoord.second, vals)
        _uiState.update { it.copy(dataTablePreview = table) }
    }

    fun dismissDataTable() = _uiState.update { it.copy(dataTablePreview = null) }

    fun toggleTrackChanges() {
        val wb = _uiState.value.workbook ?: return
        val idx = wb.activeSheetIndex
        val sheet = wb.sheets[idx]
        val sheets = wb.sheets.toMutableList().apply { set(idx, sheet.copy(trackChangesEnabled = !sheet.trackChangesEnabled)) }
        applyWorkbookUpdate(wb.copy(sheets = sheets))
    }

    fun toggleGridlines() {
        val wb = _uiState.value.workbook ?: return
        val idx = wb.activeSheetIndex
        val sheet = wb.sheets[idx]
        val sheets = wb.sheets.toMutableList().apply { set(idx, sheet.copy(showGridlines = !sheet.showGridlines)) }
        applyWorkbookUpdate(wb.copy(sheets = sheets))
    }

    fun toggleFreezeHeader() {
        val wb = _uiState.value.workbook ?: return
        val idx = wb.activeSheetIndex
        val sheet = wb.sheets[idx]
        val nextFrozen = if (sheet.frozenRows > 0) 0 else 1
        val sheets = wb.sheets.toMutableList().apply { set(idx, sheet.copy(frozenRows = nextFrozen)) }
        applyWorkbookUpdate(wb.copy(sheets = sheets))
    }

    fun toggleFreezeCols() {
        val wb = _uiState.value.workbook ?: return
        val idx = wb.activeSheetIndex
        val sheet = wb.sheets[idx]
        val nextFrozen = if (sheet.frozenCols > 0) 0 else (_uiState.value.selectedCol + 1).coerceAtMost(3)
        val sheets = wb.sheets.toMutableList().apply { set(idx, sheet.copy(frozenCols = nextFrozen)) }
        applyWorkbookUpdate(wb.copy(sheets = sheets))
    }

    fun toggleSplitPane() = _uiState.update { it.copy(splitPaneEnabled = !it.splitPaneEnabled) }

    fun toggleSlicerForSelectedCol() {
        val col = _uiState.value.selectedCol
        _uiState.update { it.copy(slicerCol = if (it.slicerCol == col) null else col) }
    }

    fun addConditionalRule(col: Int, condition: ConditionalCondition, threshold: String, bgHex: String, textHex: String) {
        val wb = _uiState.value.workbook ?: return
        val idx = wb.activeSheetIndex
        val sheet = wb.sheets[idx]
        pushUndo(wb)
        val rule = ConditionalFormatRule(col = col, condition = condition, threshold = threshold.trim(), backgroundHex = bgHex, textHex = textHex)
        val sheets = wb.sheets.toMutableList().apply { set(idx, sheet.copy(conditionalRules = sheet.conditionalRules + rule)) }
        applyWorkbookUpdate(wb.copy(sheets = sheets))
    }

    fun removeConditionalRule(ruleId: String) {
        val wb = _uiState.value.workbook ?: return
        val idx = wb.activeSheetIndex
        val sheet = wb.sheets[idx]
        pushUndo(wb)
        val sheets = wb.sheets.toMutableList().apply { set(idx, sheet.copy(conditionalRules = sheet.conditionalRules.filterNot { it.id == ruleId })) }
        applyWorkbookUpdate(wb.copy(sheets = sheets))
    }

    fun setColumnValidation(col: Int, values: List<String>) {
        val wb = _uiState.value.workbook ?: return
        val idx = wb.activeSheetIndex
        val sheet = wb.sheets[idx]
        pushUndo(wb)
        val clean = values.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val updated = sheet.validations.filterNot { it.col == col } +
            if (clean.isNotEmpty()) listOf(DataValidationRule(col, clean)) else emptyList()
        val sheets = wb.sheets.toMutableList().apply { set(idx, sheet.copy(validations = updated)) }
        applyWorkbookUpdate(wb.copy(sheets = sheets))
    }

    fun setColumnFilter(col: Int, query: String) {
        val wb = _uiState.value.workbook ?: return
        val idx = wb.activeSheetIndex
        val sheet = wb.sheets[idx]
        val nextFilters = sheet.activeFilters.toMutableMap()
        if (query.isBlank()) nextFilters.remove(col) else nextFilters[col] = query.trim()
        val sheets = wb.sheets.toMutableList().apply { set(idx, sheet.copy(activeFilters = nextFilters)) }
        applyWorkbookUpdate(wb.copy(sheets = sheets))
    }

    fun clearAllFilters() {
        val wb = _uiState.value.workbook ?: return
        val idx = wb.activeSheetIndex
        val sheet = wb.sheets[idx]
        val sheets = wb.sheets.toMutableList().apply { set(idx, sheet.copy(activeFilters = emptyMap())) }
        applyWorkbookUpdate(wb.copy(sheets = sheets))
    }

    fun createPivotTable(rowGroupCol: Int, valueCol: Int, agg: PivotAggregation) {
        val wb = _uiState.value.workbook ?: return
        val source = wb.sheets.getOrNull(wb.activeSheetIndex) ?: return
        pushUndo(wb)
        val pivotNum = wb.sheets.count { it.name.startsWith("Pivot") } + 1
        val pivotSheet = SheetProEngine.generatePivotSheet(source, rowGroupCol, valueCol, agg, "Pivot$pivotNum")
        applyWorkbookUpdate(wb.copy(sheets = wb.sheets + pivotSheet, activeSheetIndex = wb.sheets.size), formulaText = "")
        _uiState.update { it.copy(statusMessage = "Generated ${pivotSheet.name} (${agg.label})") }
    }

    fun runGoalSeek(targetRow: Int, targetCol: Int, targetValue: Double, changingRow: Int, changingCol: Int) {
        val wb = _uiState.value.workbook ?: return
        val solved = SheetProEngine.goalSeek(wb, engine, targetRow, targetCol, targetValue, changingRow, changingCol)
        if (solved == null) {
            _uiState.update { it.copy(statusMessage = "Goal Seek could not converge.") }
            return
        }
        val rounded = String.format("%.4f", solved).trimEnd('0').trimEnd('.')
        setCellInput(changingRow, changingCol, rounded)
        _uiState.update {
            it.copy(
                selectedRow = changingRow,
                selectedCol = changingCol,
                formulaDraft = rounded,
                statusMessage = "Goal Seek solved ${engine.cellRefLabel(changingRow, changingCol)} = $rounded"
            )
        }
    }

    fun setCellComment(row: Int, col: Int, comment: String) {
        val wb = _uiState.value.workbook ?: return
        val idx = wb.activeSheetIndex
        val sheet = wb.sheets[idx]
        pushUndo(wb)
        val cells = sheet.cells.toMutableList()
        val existingIdx = cells.indexOfFirst { it.row == row && it.col == col }
        if (existingIdx >= 0) cells[existingIdx] = cells[existingIdx].copy(comment = comment.trim())
        else if (comment.isNotBlank()) cells.add(CellEntry(row = row, col = col, comment = comment.trim()))
        val sheets = wb.sheets.toMutableList().apply { set(idx, sheet.copy(cells = cells)) }
        applyWorkbookUpdate(wb.copy(sheets = sheets))
    }

    fun addSparkline(label: String, row: Int, startCol: Int, endCol: Int) {
        val wb = _uiState.value.workbook ?: return
        val idx = wb.activeSheetIndex
        val sheet = wb.sheets[idx]
        pushUndo(wb)
        val s = SparklineConfig(label = label.ifBlank { "Row ${row + 1}" }, row = row, startCol = minOf(startCol, endCol), endCol = maxOf(startCol, endCol))
        val sheets = wb.sheets.toMutableList().apply { set(idx, sheet.copy(sparklines = sheet.sparklines + s)) }
        applyWorkbookUpdate(wb.copy(sheets = sheets))
    }

    fun removeSparkline(id: String) {
        val wb = _uiState.value.workbook ?: return
        val idx = wb.activeSheetIndex
        val sheet = wb.sheets[idx]
        val sheets = wb.sheets.toMutableList().apply { set(idx, sheet.copy(sparklines = sheet.sparklines.filterNot { it.id == id })) }
        applyWorkbookUpdate(wb.copy(sheets = sheets))
    }

    fun importFromSqliteTable(context: Context, dbFileName: String, tableName: String) {
        val wb = _uiState.value.workbook ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val dbFile = if (dbFileName == "Workspace.db") {
                    context.getDatabasePath("mono_user_sandbox.db")
                } else {
                    File(File(context.filesDir, "mono_databases"), dbFileName)
                }
                val rows = mutableListOf<List<String>>()
                SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                    db.rawQuery("SELECT * FROM \"$tableName\" LIMIT 200", null).use { cursor ->
                        rows.add(cursor.columnNames.toList())
                        while (cursor.moveToNext()) {
                            rows.add((0 until cursor.columnCount).map { i -> cursor.getString(i) ?: "" })
                        }
                    }
                }
                SheetProEngine.sheetFromSqliteRows(tableName, rows)
            }.onSuccess { importedSheet ->
                withContext(Dispatchers.Main) {
                    pushUndo(wb)
                    applyWorkbookUpdate(engine.recalculate(wb.copy(sheets = wb.sheets + importedSheet, activeSheetIndex = wb.sheets.size)))
                    _uiState.update { it.copy(statusMessage = "Imported table \"$tableName\" from MonoData") }
                }
            }.onFailure { err ->
                withContext(Dispatchers.Main) {
                    _uiState.update { it.copy(statusMessage = "SQLite import failed: ${err.message}") }
                }
            }
        }
    }

    fun listSqliteDatabasesAndTables(context: Context): List<Pair<String, List<String>>> {
        val result = mutableListOf<Pair<String, List<String>>>()
        val files = mutableListOf<Pair<String, File>>()
        val sandbox = context.getDatabasePath("mono_user_sandbox.db")
        if (sandbox.exists()) files.add("Workspace.db" to sandbox)
        val extraDir = File(context.filesDir, "mono_databases")
        if (extraDir.exists()) {
            extraDir.listFiles()?.filter { it.extension == "db" }?.forEach { files.add(it.name to it) }
        }
        files.forEach { (label, file) ->
            runCatching {
                SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                    val tables = mutableListOf<String>()
                    db.rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name NOT LIKE 'android_%'", null).use { c ->
                        while (c.moveToNext()) tables.add(c.getString(0))
                    }
                    if (tables.isNotEmpty()) result.add(label to tables)
                }
            }
        }
        return result
    }

    fun toggleMacroRecording() {
        _uiState.update { s ->
            if (!s.isRecordingMacro) s.copy(isRecordingMacro = true, recordedActions = emptyList(), statusMessage = "Macro recording started")
            else s.copy(isRecordingMacro = false)
        }
    }

    fun saveRecordedMacro(name: String) {
        val wb = _uiState.value.workbook ?: return
        val actions = _uiState.value.recordedActions
        val macro = SheetMacro(name = name.ifBlank { "Macro ${wb.macros.size + 1}" }, actions = actions)
        _uiState.update { it.copy(isRecordingMacro = false, recordedActions = emptyList()) }
        applyWorkbookUpdate(wb.copy(macros = wb.macros + macro))
        _uiState.update { it.copy(statusMessage = "Saved macro \"${macro.name}\"") }
    }

    fun runMacro(macro: SheetMacro) {
        macro.actions.forEach { step ->
            when {
                step.startsWith("SET:") -> setCellInput(_uiState.value.selectedRow, _uiState.value.selectedCol, step.removePrefix("SET:"))
                step == "STYLE" -> updateSelectedCellStyle { it.copy(bold = true) }
            }
        }
        _uiState.update { it.copy(statusMessage = "Ran macro \"${macro.name}\"") }
    }

    private fun recordMacroStep(step: String) {
        if (_uiState.value.isRecordingMacro) {
            _uiState.update { it.copy(recordedActions = it.recordedActions + step) }
        }
    }

    fun printWorkbook(context: Context) {
        val wb = _uiState.value.workbook ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val pdfFile = runCatching {
                val dir = repository.storage.exportsDir.apply { mkdirs() }
                val safeName = wb.title.ifBlank { "Workbook" }.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "Workbook" }
                val file = File(dir, "$safeName.pdf")
                FileOutputStream(file).use { engine.exportToPdf(wb, it) }
                file
            }.getOrNull()
            withContext(Dispatchers.Main) {
                if (pdfFile == null) {
                    _uiState.update { it.copy(statusMessage = "Unable to generate print PDF") }
                } else if (!MonoPrintHelper.printPdfFile(context, wb.title.ifBlank { "MonoSheet" }, pdfFile)) {
                    _uiState.update { it.copy(statusMessage = "Android Print service unavailable") }
                }
            }
        }
    }

    fun setZoom(zoom: Float) = _uiState.update { it.copy(zoom = zoom.coerceIn(0.75f, 1.5f)) }
    fun showChart(type: SheetChartType?) = _uiState.update { it.copy(chartType = type) }
    fun dismissStatus() = _uiState.update { it.copy(statusMessage = null) }

    fun undo() {
        val current = _uiState.value.workbook ?: return
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(current)
        _uiState.update {
            val s = prev.sheets.getOrNull(prev.activeSheetIndex)
            val draft = s?.cells?.firstOrNull { c -> c.row == it.selectedRow && c.col == it.selectedCol }?.rawInput ?: ""
            it.copy(workbook = prev, formulaDraft = draft, canUndo = undoStack.isNotEmpty(), canRedo = redoStack.isNotEmpty())
        }
        scheduleAutosave()
    }

    fun redo() {
        val current = _uiState.value.workbook ?: return
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(current)
        _uiState.update {
            val s = next.sheets.getOrNull(next.activeSheetIndex)
            val draft = s?.cells?.firstOrNull { c -> c.row == it.selectedRow && c.col == it.selectedCol }?.rawInput ?: ""
            it.copy(workbook = next, formulaDraft = draft, canUndo = undoStack.isNotEmpty(), canRedo = redoStack.isNotEmpty())
        }
        scheduleAutosave()
    }

    private fun pushUndo(wb: MonoWorkbook) {
        if (undoStack.size >= 60) undoStack.removeFirst()
        undoStack.addLast(wb)
        redoStack.clear()
    }

    private fun applyWorkbookUpdate(wb: MonoWorkbook, formulaText: String? = null) {
        _uiState.update { state ->
            state.copy(
                workbook = wb,
                formulaDraft = formulaText ?: state.formulaDraft,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                saveLabel = "Modified"
            )
        }
        viewModelScope.launch { repository.saveWorkbookRecovery(wb) }
        scheduleAutosave()
    }

    private fun scheduleAutosave() {
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch {
            delay(1500)
            saveNow()
        }
    }

    fun saveNow() {
        val wb = _uiState.value.workbook ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(saveLabel = "Saving...") }
            repository.saveWorkbook(wb)
            _uiState.update { it.copy(saveLabel = "Saved locally") }
        }
    }

    fun saveOnExit() {
        autosaveJob?.cancel()
        val wb = _uiState.value.workbook ?: return
        repository.saveWorkbookAsync(wb)
    }

    fun exportToUri(context: Context, uri: Uri, format: String) {
        val wb = _uiState.value.workbook ?: return
        val sheet = wb.sheets.getOrNull(wb.activeSheetIndex) ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    when (format) {
                        "csv" -> out.write(engine.exportCsv(sheet, ',').toByteArray(Charsets.UTF_8))
                        "tsv" -> out.write(engine.exportCsv(sheet, '\t').toByteArray(Charsets.UTF_8))
                        "pdf" -> engine.exportToPdf(wb, out)
                        "mosheet" -> {
                            val f = repository.storage.documentFile(wb.id, MonoDocumentType.SHEETS)
                            if (f.exists()) f.inputStream().use { it.copyTo(out) }
                        }
                    }
                } ?: error("Cannot open output destination")
            }.onSuccess {
                withContext(Dispatchers.Main) {
                    _uiState.update { it.copy(statusMessage = "Exported .${format.uppercase()}") }
                }
            }.onFailure { err ->
                withContext(Dispatchers.Main) {
                    _uiState.update { it.copy(statusMessage = "Export failed: ${err.message}") }
                }
            }
        }
    }

    override fun onCleared() {
        autosaveJob?.cancel()
        super.onCleared()
    }

    class Factory(
        private val docId: String,
        private val repository: MonoRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SheetsViewModel(docId, repository) as T
        }
    }
}
