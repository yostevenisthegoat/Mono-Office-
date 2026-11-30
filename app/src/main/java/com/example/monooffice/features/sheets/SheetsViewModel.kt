package com.example.monooffice.features.sheets

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.monooffice.core.database.MonoRepository
import com.example.monooffice.core.model.MonoDocumentType
import com.example.monooffice.engines.monosheet.CellAlignment
import com.example.monooffice.engines.monosheet.CellEntry
import com.example.monooffice.engines.monosheet.CellStyle
import com.example.monooffice.engines.monosheet.FormulaEngine
import com.example.monooffice.engines.monosheet.MonoWorkbook
import com.example.monooffice.engines.monosheet.MonoWorksheet
import com.example.monooffice.engines.monosheet.NumberFormatType
import com.example.monooffice.engines.monosheet.SheetChartType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class SheetsRibbonTab(val label: String) {
    HOME("Home"),
    INSERT("Insert"),
    FORMULAS("Formulas"),
    DATA("Data"),
    VIEW("View")
}

data class SheetsUiState(
    val workbook: MonoWorkbook? = null,
    val selectedRow: Int = 0,
    val selectedCol: Int = 0,
    val formulaDraft: String = "",
    val activeTab: SheetsRibbonTab = SheetsRibbonTab.HOME,
    val zoom: Float = 1.0f,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val saveLabel: String = "Saved locally",
    val chartType: SheetChartType? = null,
    val statusMessage: String? = null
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
            if (loaded != null) {
                val activeSheet = loaded.sheets.getOrNull(loaded.activeSheetIndex)
                val initialCell = activeSheet?.cells?.firstOrNull { it.row == 0 && it.col == 0 }
                _uiState.update {
                    it.copy(
                        workbook = loaded,
                        formulaDraft = initialCell?.rawInput ?: ""
                    )
                }
            }
        }
    }

    fun selectTab(tab: SheetsRibbonTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun selectCell(row: Int, col: Int) {
        val wb = _uiState.value.workbook ?: return
        val sheet = wb.sheets.getOrNull(wb.activeSheetIndex) ?: return
        val entry = sheet.cells.firstOrNull { it.row == row && it.col == col }
        _uiState.update {
            it.copy(
                selectedRow = row,
                selectedCol = col,
                formulaDraft = entry?.rawInput ?: ""
            )
        }
    }

    fun updateFormulaDraft(text: String) {
        _uiState.update { it.copy(formulaDraft = text) }
    }

    fun commitFormulaDraft() {
        val state = _uiState.value
        setCellInput(state.selectedRow, state.selectedCol, state.formulaDraft)
    }

    fun insertFormulaTemplate(fnName: String) {
        val current = _uiState.value.formulaDraft
        val next = if (current.startsWith("=")) "$current$fnName(" else "=$fnName("
        _uiState.update { it.copy(formulaDraft = next) }
    }

    fun setCellInput(row: Int, col: Int, rawInput: String) {
        val wb = _uiState.value.workbook ?: return
        val sheetIdx = wb.activeSheetIndex
        val sheet = wb.sheets.getOrNull(sheetIdx) ?: return
        pushUndo(wb)

        val mutableCells = sheet.cells.toMutableList()
        val existingIdx = mutableCells.indexOfFirst { it.row == row && it.col == col }
        if (rawInput.isEmpty()) {
            if (existingIdx >= 0) {
                val style = mutableCells[existingIdx].style
                if (style == CellStyle()) mutableCells.removeAt(existingIdx)
                else mutableCells[existingIdx] = mutableCells[existingIdx].copy(rawInput = "", cachedDisplay = "", errorCode = null)
            }
        } else {
            if (existingIdx >= 0) {
                mutableCells[existingIdx] = mutableCells[existingIdx].copy(rawInput = rawInput)
            } else {
                mutableCells.add(CellEntry(row = row, col = col, rawInput = rawInput))
            }
        }
        val updatedSheets = wb.sheets.toMutableList().apply {
            set(sheetIdx, sheet.copy(cells = mutableCells))
        }
        val recalced = engine.recalculate(wb.copy(sheets = updatedSheets))
        applyWorkbookUpdate(recalced, formulaText = rawInput)
    }

    fun updateSelectedCellStyle(transform: (CellStyle) -> CellStyle) {
        val state = _uiState.value
        val wb = state.workbook ?: return
        val sheetIdx = wb.activeSheetIndex
        val sheet = wb.sheets.getOrNull(sheetIdx) ?: return
        pushUndo(wb)

        val mutableCells = sheet.cells.toMutableList()
        val idx = mutableCells.indexOfFirst { it.row == state.selectedRow && it.col == state.selectedCol }
        if (idx >= 0) {
            mutableCells[idx] = mutableCells[idx].copy(style = transform(mutableCells[idx].style))
        } else {
            mutableCells.add(
                CellEntry(
                    row = state.selectedRow,
                    col = state.selectedCol,
                    style = transform(CellStyle())
                )
            )
        }
        val updatedSheets = wb.sheets.toMutableList().apply { set(sheetIdx, sheet.copy(cells = mutableCells)) }
        applyWorkbookUpdate(engine.recalculate(wb.copy(sheets = updatedSheets)))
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
                formulaDraft = entry?.rawInput ?: ""
            )
        }
    }

    fun addSheet() {
        val wb = _uiState.value.workbook ?: return
        pushUndo(wb)
        val newSheet = MonoWorksheet(name = "Sheet${wb.sheets.size + 1}")
        val updated = wb.copy(sheets = wb.sheets + newSheet, activeSheetIndex = wb.sheets.size)
        applyWorkbookUpdate(updated, formulaText = "")
    }

    fun sortActiveColumn(ascending: Boolean) {
        val state = _uiState.value
        val wb = state.workbook ?: return
        val sheetIdx = wb.activeSheetIndex
        val sheet = wb.sheets.getOrNull(sheetIdx) ?: return
        val col = state.selectedCol
        val populatedRows = sheet.cells.map { it.row }.distinct().sorted()
        if (populatedRows.size <= 1) return

        pushUndo(wb)
        val byRow = sheet.cells.groupBy { it.row }
        val sortedRows = populatedRows.sortedWith { r1, r2 ->
            val v1 = byRow[r1]?.firstOrNull { it.col == col }?.cachedDisplay ?: ""
            val v2 = byRow[r2]?.firstOrNull { it.col == col }?.cachedDisplay ?: ""
            val n1 = v1.toDoubleOrNull()
            val n2 = v2.toDoubleOrNull()
            val cmp = if (n1 != null && n2 != null) n1.compareTo(n2) else v1.compareTo(v2, ignoreCase = true)
            if (ascending) cmp else -cmp
        }
        val remapped = mutableListOf<CellEntry>()
        sortedRows.forEachIndexed { newIdx, oldRow ->
            val targetRow = populatedRows[newIdx]
            byRow[oldRow]?.forEach { cell ->
                remapped.add(cell.copy(row = targetRow))
            }
        }
        val updatedSheets = wb.sheets.toMutableList().apply { set(sheetIdx, sheet.copy(cells = remapped)) }
        applyWorkbookUpdate(engine.recalculate(wb.copy(sheets = updatedSheets)))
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

    fun setZoom(zoom: Float) {
        _uiState.update { it.copy(zoom = zoom.coerceIn(0.75f, 1.5f)) }
    }

    fun showChart(type: SheetChartType?) {
        _uiState.update { it.copy(chartType = type) }
    }

    fun dismissStatus() {
        _uiState.update { it.copy(statusMessage = null) }
    }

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

    fun exportToUri(context: Context, uri: Uri, format: String) {
        val wb = _uiState.value.workbook ?: return
        val sheet = wb.sheets.getOrNull(wb.activeSheetIndex) ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    when (format) {
                        "csv" -> out.write(engine.exportCsv(sheet, ',').toByteArray(Charsets.UTF_8))
                        "tsv" -> out.write(engine.exportCsv(sheet, '\t').toByteArray(Charsets.UTF_8))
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
