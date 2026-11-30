package com.example.monooffice.features.writer

import android.content.Context
import android.net.Uri
import androidx.compose.ui.text.TextRange
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.monooffice.core.database.MonoRepository
import com.example.monooffice.core.database.SuiteRepository
import com.example.monooffice.core.model.DocumentMetadata
import com.example.monooffice.core.model.MonoDocumentType
import com.example.monooffice.core.model.VersionRecord
import com.example.monooffice.engines.monodoc.ActiveFormatState
import com.example.monooffice.engines.monodoc.DocAlignment
import com.example.monooffice.engines.monodoc.DocBlock
import com.example.monooffice.engines.monodoc.DocBlockKind
import com.example.monooffice.engines.monodoc.DocComment
import com.example.monooffice.engines.monodoc.DocFontFamily
import com.example.monooffice.engines.monodoc.DocFootnote
import com.example.monooffice.engines.monodoc.DocStats
import com.example.monooffice.engines.monodoc.FindResult
import com.example.monooffice.engines.monodoc.ListStyleType
import com.example.monooffice.engines.monodoc.MailMergeEngine
import com.example.monooffice.engines.monodoc.MonoDocDocument
import com.example.monooffice.engines.monodoc.MonoDocEngine
import com.example.monooffice.engines.monodoc.PageMargins
import com.example.monooffice.engines.monodoc.PageOrientation
import com.example.monooffice.engines.monodoc.PageSizePreset
import com.example.monooffice.engines.monodoc.ParagraphStyleType
import com.example.monooffice.engines.monodoc.TextSpanRun
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

enum class WriterRibbonTab(val label: String) {
    HOME("Home"),
    INSERT("Insert"),
    LAYOUT("Layout"),
    REVIEW("Review"),
    VIEW("View")
}

enum class WriterSaveStatus(val label: String) {
    LOADING("Loading..."),
    SAVED("Saved locally"),
    UNSAVED("Modified"),
    SAVING("Saving..."),
    RECOVERED("Recovered")
}

data class WriterUiState(
    val doc: MonoDocDocument? = null,
    val activeBlockId: String? = null,
    val selections: Map<String, TextRange> = emptyMap(),
    val activeFormat: ActiveFormatState = ActiveFormatState(),
    val saveStatus: WriterSaveStatus = WriterSaveStatus.LOADING,
    val stats: DocStats = DocStats(0, 0, 0, 1),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val activeTab: WriterRibbonTab = WriterRibbonTab.HOME,
    val ribbonExpanded: Boolean = true,
    val focusMode: Boolean = false,
    val printLayout: Boolean = true,
    val zoom: Float = 1.0f,
    val showFindBar: Boolean = false,
    val findQuery: String = "",
    val replaceQuery: String = "",
    val useRegex: Boolean = false,
    val findMatches: List<FindResult> = emptyList(),
    val bannerMessage: String? = null
)

class WriterViewModel(
    private val docId: String,
    private val repository: MonoRepository,
    private val suiteRepository: SuiteRepository? = null
) : ViewModel() {

    private val engine: MonoDocEngine = repository.docEngine
    private val _uiState = MutableStateFlow(WriterUiState())
    val uiState: StateFlow<WriterUiState> = _uiState.asStateFlow()

    val versions: StateFlow<List<VersionRecord>> = repository.observeVersions(docId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sheetDocuments: StateFlow<List<DocumentMetadata>> = repository.activeDocuments
        .map { docs -> docs.filter { it.type == MonoDocumentType.SHEETS } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var autosaveJob: Job? = null

    init {
        loadDocument()
    }

    private fun loadDocument() {
        viewModelScope.launch {
            engine.resetHistory()
            val result = repository.loadWriterDocument(docId)
            if (result != null) {
                val (doc, recovered) = result
                _uiState.update {
                    it.copy(
                        doc = doc,
                        activeBlockId = doc.blocks.firstOrNull()?.id,
                        saveStatus = if (recovered) WriterSaveStatus.RECOVERED else WriterSaveStatus.SAVED,
                        stats = engine.computeStats(doc),
                        bannerMessage = doc.importWarnings.takeIf { w -> w.isNotEmpty() }?.joinToString("\n")
                    )
                }
                if (recovered) {
                    scheduleAutosave()
                }
            }
        }
    }

    fun selectTab(tab: WriterRibbonTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun toggleRibbonExpanded() {
        _uiState.update { it.copy(ribbonExpanded = !it.ribbonExpanded) }
    }

    fun setFocusMode(enabled: Boolean) {
        _uiState.update { it.copy(focusMode = enabled) }
    }

    fun setPrintLayout(enabled: Boolean) {
        _uiState.update { it.copy(printLayout = enabled) }
    }

    fun setZoom(zoom: Float) {
        _uiState.update { it.copy(zoom = zoom.coerceIn(0.65f, 1.6f)) }
    }

    fun toggleFindBar() {
        _uiState.update { it.copy(showFindBar = !it.showFindBar) }
    }

    fun updateFindQuery(q: String) {
        _uiState.update { state ->
            val matches = state.doc?.let { engine.findMatches(it, q, state.useRegex) } ?: emptyList()
            state.copy(findQuery = q, findMatches = matches)
        }
    }

    fun updateReplaceQuery(r: String) {
        _uiState.update { it.copy(replaceQuery = r) }
    }

    fun toggleRegex() {
        _uiState.update { state ->
            val nextRegex = !state.useRegex
            val matches = state.doc?.let { engine.findMatches(it, state.findQuery, nextRegex) } ?: emptyList()
            state.copy(useRegex = nextRegex, findMatches = matches)
        }
    }

    fun replaceAllMatches() {
        val current = _uiState.value.doc ?: return
        if (current.readOnly) return
        engine.recordUndo(current)
        val (updated, count) = engine.replaceAll(
            current,
            _uiState.value.findQuery,
            _uiState.value.replaceQuery,
            _uiState.value.useRegex
        )
        applyDocumentMutation(updated, banner = "Replaced $count occurrence(s)")
    }

    fun dismissBanner() {
        _uiState.update { it.copy(bannerMessage = null) }
    }

    fun setFocusedBlock(blockId: String, selection: TextRange) {
        _uiState.update { state ->
            val nextSelections = state.selections.toMutableMap().apply { put(blockId, selection) }
            val block = state.doc?.blocks?.firstOrNull { it.id == blockId }
            val cursorPos = selection.start
            val activeRun = block?.runs?.firstOrNull { cursorPos in it.start..it.end }
            val fmt = if (activeRun != null) {
                ActiveFormatState(
                    bold = activeRun.bold,
                    italic = activeRun.italic,
                    underline = activeRun.underline,
                    strikethrough = activeRun.strikethrough,
                    superscript = activeRun.superscript,
                    subscript = activeRun.subscript,
                    fontFamily = activeRun.fontFamily,
                    fontSizeSp = activeRun.fontSizeSp,
                    textColorHex = activeRun.textColorHex,
                    highlightHex = activeRun.highlightHex
                )
            } else {
                state.activeFormat
            }
            state.copy(activeBlockId = blockId, selections = nextSelections, activeFormat = fmt)
        }
    }

    fun onParagraphTextChanged(blockId: String, newText: String, newSelection: TextRange) {
        val current = _uiState.value.doc ?: return
        if (current.readOnly) return
        val idx = current.blocks.indexOfFirst { it.id == blockId }
        if (idx < 0) return
        val oldBlock = current.blocks[idx]
        if (oldBlock.text == newText) {
            setFocusedBlock(blockId, newSelection)
            return
        }
        engine.recordUndo(current)
        val newRuns = engine.adjustRunsOnTextChange(
            oldText = oldBlock.text,
            newText = newText,
            oldRuns = oldBlock.runs,
            activeFormat = _uiState.value.activeFormat
        )
        val updatedBlocks = current.blocks.toMutableList()
        updatedBlocks[idx] = oldBlock.copy(text = newText, runs = newRuns)
        var updatedDoc = current.copy(blocks = updatedBlocks)
        if (updatedDoc.trackChangesEnabled) {
            updatedDoc = engine.recordRevision(updatedDoc, blockId, oldBlock.text, newText)
        }
        _uiState.update { state ->
            val nextSelections = state.selections.toMutableMap().apply { put(blockId, newSelection) }
            state.copy(
                doc = updatedDoc,
                activeBlockId = blockId,
                selections = nextSelections,
                saveStatus = WriterSaveStatus.UNSAVED,
                stats = engine.computeStats(updatedDoc),
                canUndo = engine.canUndo(),
                canRedo = engine.canRedo()
            )
        }
        viewModelScope.launch { repository.saveWriterRecovery(updatedDoc) }
        scheduleAutosave()
    }

    fun toggleInlineFormat(transform: (TextSpanRun) -> TextSpanRun, toggleActive: (ActiveFormatState) -> ActiveFormatState) {
        val state = _uiState.value
        val doc = state.doc ?: return
        if (doc.readOnly) return
        val nextActive = toggleActive(state.activeFormat)
        val blockId = state.activeBlockId ?: doc.blocks.firstOrNull { it.kind == DocBlockKind.PARAGRAPH }?.id
        val idx = doc.blocks.indexOfFirst { it.id == blockId }
        if (idx < 0) {
            _uiState.update { it.copy(activeFormat = nextActive) }
            return
        }
        val block = doc.blocks[idx]
        val sel = state.selections[block.id] ?: TextRange(0, 0)
        if (sel.collapsed && block.text.isNotEmpty()) {
            // Only update active typing format when cursor is collapsed unless user selected text
            _uiState.update { it.copy(activeFormat = nextActive) }
            return
        }
        engine.recordUndo(doc)
        val formatted = engine.applyFormattingToSelection(block, sel.start, sel.end, transform)
        val blocks = doc.blocks.toMutableList().apply { set(idx, formatted) }
        _uiState.update { it.copy(activeFormat = nextActive) }
        applyDocumentMutation(doc.copy(blocks = blocks))
    }

    fun clearFormatting() {
        val state = _uiState.value
        val doc = state.doc ?: return
        if (doc.readOnly) return
        val blockId = state.activeBlockId ?: return
        val idx = doc.blocks.indexOfFirst { it.id == blockId }
        if (idx < 0) return
        engine.recordUndo(doc)
        val blocks = doc.blocks.toMutableList()
        blocks[idx] = blocks[idx].copy(
            styleType = ParagraphStyleType.BODY,
            alignment = DocAlignment.LEFT,
            lineSpacing = 1.35f,
            indentLevel = 0,
            listStyle = ListStyleType.NONE,
            runs = emptyList()
        )
        _uiState.update { it.copy(activeFormat = ActiveFormatState()) }
        applyDocumentMutation(doc.copy(blocks = blocks))
    }

    fun updateActiveParagraph(transform: (DocBlock) -> DocBlock) {
        val state = _uiState.value
        val doc = state.doc ?: return
        if (doc.readOnly) return
        val blockId = state.activeBlockId ?: doc.blocks.firstOrNull { it.kind == DocBlockKind.PARAGRAPH }?.id ?: return
        val idx = doc.blocks.indexOfFirst { it.id == blockId }
        if (idx < 0) return
        engine.recordUndo(doc)
        val blocks = doc.blocks.toMutableList()
        blocks[idx] = transform(blocks[idx])
        applyDocumentMutation(doc.copy(blocks = blocks))
    }

    fun insertBlockAfterCurrent(newBlock: DocBlock) {
        val state = _uiState.value
        val doc = state.doc ?: return
        if (doc.readOnly) return
        engine.recordUndo(doc)
        val currentIdx = doc.blocks.indexOfFirst { it.id == state.activeBlockId }
        val insertAt = if (currentIdx >= 0) currentIdx + 1 else doc.blocks.size
        val blocks = doc.blocks.toMutableList().apply {
            add(insertAt, newBlock)
            if (newBlock.kind != DocBlockKind.PARAGRAPH) {
                add(insertAt + 1, DocBlock())
            }
        }
        _uiState.update { it.copy(activeBlockId = newBlock.id) }
        applyDocumentMutation(doc.copy(blocks = blocks))
    }

    fun updateTableCell(blockId: String, row: Int, col: Int, value: String) {
        val doc = _uiState.value.doc ?: return
        if (doc.readOnly) return
        val idx = doc.blocks.indexOfFirst { it.id == blockId }
        if (idx < 0) return
        engine.recordUndo(doc)
        val block = doc.blocks[idx]
        val updatedRows = block.tableRows.mapIndexed { r, rowList ->
            if (r == row) rowList.mapIndexed { c, cell -> if (c == col) value else cell }
            else rowList
        }
        val blocks = doc.blocks.toMutableList().apply { set(idx, block.copy(tableRows = updatedRows)) }
        applyDocumentMutation(doc.copy(blocks = blocks))
    }

    fun deleteBlock(blockId: String) {
        val doc = _uiState.value.doc ?: return
        if (doc.readOnly || doc.blocks.size <= 1) return
        engine.recordUndo(doc)
        val remaining = doc.blocks.filterNot { it.id == blockId }.ifEmpty { listOf(DocBlock()) }
        _uiState.update { it.copy(activeBlockId = remaining.first().id) }
        applyDocumentMutation(doc.copy(blocks = remaining))
    }

    fun updateTitle(title: String) {
        val doc = _uiState.value.doc ?: return
        val clean = title.ifBlank { "Untitled Document" }
        applyDocumentMutation(doc.copy(title = clean))
    }

    fun updatePageSize(size: PageSizePreset) {
        val doc = _uiState.value.doc ?: return
        engine.recordUndo(doc)
        applyDocumentMutation(doc.copy(pageSettings = doc.pageSettings.copy(size = size)))
    }

    fun updateOrientation(orientation: PageOrientation) {
        val doc = _uiState.value.doc ?: return
        engine.recordUndo(doc)
        applyDocumentMutation(doc.copy(pageSettings = doc.pageSettings.copy(orientation = orientation)))
    }

    fun updateMargins(margins: PageMargins) {
        val doc = _uiState.value.doc ?: return
        engine.recordUndo(doc)
        applyDocumentMutation(doc.copy(pageSettings = doc.pageSettings.copy(margins = margins)))
    }

    fun updatePageColor(hex: String) {
        val doc = _uiState.value.doc ?: return
        engine.recordUndo(doc)
        applyDocumentMutation(doc.copy(pageSettings = doc.pageSettings.copy(pageColorHex = hex)))
    }

    fun updateHeaderFooter(header: String, footer: String, showNumbers: Boolean) {
        val doc = _uiState.value.doc ?: return
        engine.recordUndo(doc)
        applyDocumentMutation(doc.copy(headerText = header, footerText = footer, showPageNumbers = showNumbers))
    }

    fun toggleReadOnly() {
        val doc = _uiState.value.doc ?: return
        applyDocumentMutation(doc.copy(readOnly = !doc.readOnly))
    }

    fun addComment(text: String) {
        val state = _uiState.value
        val doc = state.doc ?: return
        val targetBlockId = state.activeBlockId ?: doc.blocks.first().id
        if (text.isBlank()) return
        val comment = DocComment(blockId = targetBlockId, text = text.trim())
        applyDocumentMutation(doc.copy(comments = doc.comments + comment), banner = "Comment added")
    }

    fun resolveComment(commentId: String) {
        val doc = _uiState.value.doc ?: return
        val updated = doc.comments.map { if (it.id == commentId) it.copy(resolved = !it.resolved) else it }
        applyDocumentMutation(doc.copy(comments = updated))
    }

    fun toggleTrackChanges() {
        val doc = _uiState.value.doc ?: return
        val next = !doc.trackChangesEnabled
        applyDocumentMutation(
            doc.copy(trackChangesEnabled = next),
            banner = if (next) "Track Changes enabled" else "Track Changes paused"
        )
    }

    fun acceptRevision(revId: String) {
        val doc = _uiState.value.doc ?: return
        engine.recordUndo(doc)
        applyDocumentMutation(engine.acceptRevision(doc, revId), banner = "Revision accepted")
    }

    fun rejectRevision(revId: String) {
        val doc = _uiState.value.doc ?: return
        engine.recordUndo(doc)
        applyDocumentMutation(engine.rejectRevision(doc, revId), banner = "Revision rejected & reverted")
    }

    fun acceptAllRevisions() {
        val doc = _uiState.value.doc ?: return
        engine.recordUndo(doc)
        applyDocumentMutation(engine.acceptAllRevisions(doc), banner = "Accepted all pending changes")
    }

    fun rejectAllRevisions() {
        val doc = _uiState.value.doc ?: return
        engine.recordUndo(doc)
        applyDocumentMutation(engine.rejectAllRevisions(doc), banner = "Rejected all pending changes")
    }

    fun updateWatermark(watermark: String) {
        val doc = _uiState.value.doc ?: return
        engine.recordUndo(doc)
        applyDocumentMutation(doc.copy(watermarkText = watermark.trim()), banner = "Watermark updated")
    }

    fun addFootnote(text: String, isEndnote: Boolean) {
        val doc = _uiState.value.doc ?: return
        if (text.isBlank()) return
        val blockId = _uiState.value.activeBlockId ?: doc.blocks.first().id
        engine.recordUndo(doc)
        val nextNum = (doc.footnotes.maxOfOrNull { it.number } ?: 0) + 1
        val note = DocFootnote(
            number = nextNum,
            blockId = blockId,
            text = text.trim(),
            isEndnote = isEndnote
        )
        applyDocumentMutation(
            doc.copy(footnotes = doc.footnotes + note),
            banner = if (isEndnote) "Endnote [$nextNum] added" else "Footnote [$nextNum] added"
        )
    }

    fun deleteFootnote(noteId: String) {
        val doc = _uiState.value.doc ?: return
        engine.recordUndo(doc)
        val remaining = doc.footnotes.filterNot { it.id == noteId }
            .mapIndexed { i, fn -> fn.copy(number = i + 1) }
        applyDocumentMutation(doc.copy(footnotes = remaining))
    }

    fun insertTableOfContents() {
        val doc = _uiState.value.doc ?: return
        engine.recordUndo(doc)
        val tocBlocks = engine.generateTocBlocks(doc)
        val updated = doc.copy(blocks = tocBlocks + doc.blocks)
        applyDocumentMutation(updated, banner = "Table of Contents inserted at top")
    }

    fun insertImageFromUri(context: Context, uri: Uri, caption: String = "") {
        val doc = _uiState.value.doc ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val mediaDir = File(context.filesDir, "mono_media").apply { mkdirs() }
                val outFile = File(mediaDir, "doc_${UUID.randomUUID()}.jpg")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(outFile).use { output -> input.copyTo(output) }
                } ?: error("Unable to read image")
                outFile.absolutePath
            }.onSuccess { path ->
                withContext(Dispatchers.Main) {
                    insertBlockAfterCurrent(
                        DocBlock(
                            kind = DocBlockKind.IMAGE,
                            imagePath = path,
                            imageCaption = caption
                        )
                    )
                    _uiState.update { it.copy(bannerMessage = "Image embedded in document") }
                }
            }.onFailure { err ->
                withContext(Dispatchers.Main) {
                    _uiState.update { it.copy(bannerMessage = "Image import failed: ${err.message}") }
                }
            }
        }
    }

    fun updateImageBlock(blockId: String, caption: String, widthPercent: Float) {
        val doc = _uiState.value.doc ?: return
        if (doc.readOnly) return
        engine.recordUndo(doc)
        val updated = doc.blocks.map {
            if (it.id == blockId) it.copy(imageCaption = caption, imageWidthPercent = widthPercent.coerceIn(0.3f, 1.0f))
            else it
        }
        applyDocumentMutation(doc.copy(blocks = updated))
    }

    suspend fun loadSheetMergeRows(sheetDocId: String): List<Map<String, String>> = withContext(Dispatchers.IO) {
        val wb = repository.loadWorkbook(sheetDocId) ?: return@withContext emptyList()
        val sheet = wb.sheets.firstOrNull() ?: return@withContext emptyList()
        MailMergeEngine.rowsFromWorksheet(sheet)
    }

    suspend fun loadContactMergeRows(): List<Map<String, String>> = withContext(Dispatchers.IO) {
        val contacts = suiteRepository?.allContacts?.firstOrNull().orEmpty()
        MailMergeEngine.rowsFromContacts(contacts)
    }

    fun exportMailMergePdf(context: Context, uri: Uri, rows: List<Map<String, String>>) {
        val doc = _uiState.value.doc ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    MailMergeEngine.mergeToPdf(doc, rows, out, engine)
                } ?: error("Cannot open output PDF")
            }.onSuccess {
                withContext(Dispatchers.Main) {
                    _uiState.update {
                        it.copy(bannerMessage = "Mail Merge PDF exported (${rows.size} record(s))")
                    }
                }
            }.onFailure { err ->
                withContext(Dispatchers.Main) {
                    _uiState.update { it.copy(bannerMessage = "Mail Merge failed: ${err.message}") }
                }
            }
        }
    }

    fun undo() {
        val current = _uiState.value.doc ?: return
        val prev = engine.undo(current) ?: return
        applyDocumentMutation(prev)
    }

    fun redo() {
        val current = _uiState.value.doc ?: return
        val next = engine.redo(current) ?: return
        applyDocumentMutation(next)
    }

    private fun applyDocumentMutation(updated: MonoDocDocument, banner: String? = null) {
        _uiState.update { state ->
            state.copy(
                doc = updated,
                saveStatus = WriterSaveStatus.UNSAVED,
                stats = engine.computeStats(updated),
                canUndo = engine.canUndo(),
                canRedo = engine.canRedo(),
                bannerMessage = banner ?: state.bannerMessage
            )
        }
        viewModelScope.launch { repository.saveWriterRecovery(updated) }
        scheduleAutosave()
    }

    private fun scheduleAutosave() {
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch {
            delay(1800)
            saveNow()
        }
    }

    fun saveNow(versionLabel: String? = null) {
        val doc = _uiState.value.doc ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(saveStatus = WriterSaveStatus.SAVING) }
            repository.saveWriterDocument(doc, createVersionLabel = versionLabel)
            _uiState.update {
                it.copy(
                    saveStatus = WriterSaveStatus.SAVED,
                    bannerMessage = if (versionLabel != null) "Saved version \"$versionLabel\"" else it.bannerMessage
                )
            }
        }
    }

    fun restoreVersion(version: VersionRecord) {
        viewModelScope.launch {
            if (repository.restoreVersion(version)) {
                loadDocument()
                _uiState.update { it.copy(bannerMessage = "Restored version \"${version.label}\"") }
            }
        }
    }

    fun exportToUri(context: Context, uri: Uri, format: String) {
        val doc = _uiState.value.doc ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    when (format) {
                        "pdf" -> engine.exportToPdf(doc, out)
                        "odt" -> engine.exportToOdt(doc, out)
                        "md" -> out.write(engine.exportToMarkdown(doc).toByteArray(Charsets.UTF_8))
                        "txt" -> out.write(engine.extractPlainText(doc).toByteArray(Charsets.UTF_8))
                        "modoc" -> {
                            val file = repository.storage.documentFile(doc.id, com.example.monooffice.core.model.MonoDocumentType.WRITER)
                            if (file.exists()) file.inputStream().use { it.copyTo(out) }
                        }
                    }
                } ?: error("Cannot open output destination")
            }.onSuccess {
                withContext(Dispatchers.Main) {
                    _uiState.update { it.copy(bannerMessage = "Exported as .${format.uppercase()}") }
                }
            }.onFailure { err ->
                withContext(Dispatchers.Main) {
                    _uiState.update { it.copy(bannerMessage = "Export failed: ${err.message}") }
                }
            }
        }
    }

    fun prepareSharePdfFile(): File? {
        val doc = _uiState.value.doc ?: return null
        val outFile = File(repository.storage.exportsDir, "${doc.title.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.pdf")
        FileOutputStream(outFile).use { engine.exportToPdf(doc, it) }
        return outFile
    }

    override fun onCleared() {
        autosaveJob?.cancel()
        super.onCleared()
    }

    class Factory(
        private val docId: String,
        private val repository: MonoRepository,
        private val suiteRepository: SuiteRepository? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WriterViewModel(docId, repository, suiteRepository) as T
        }
    }
}
