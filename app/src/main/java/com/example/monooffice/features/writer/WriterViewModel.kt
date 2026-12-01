package com.example.monooffice.features.writer

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.speech.tts.TextToSpeech
import androidx.compose.ui.text.TextRange
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.monooffice.core.database.MonoRepository
import com.example.monooffice.core.database.SuiteRepository
import com.example.monooffice.core.model.DocumentMetadata
import com.example.monooffice.core.model.MonoDocumentType
import com.example.monooffice.core.model.VersionRecord
import com.example.monooffice.core.printing.MonoPrintHelper
import com.example.monooffice.core.proof.MonoProofingEngine
import com.example.monooffice.core.proof.ProofingReport
import com.example.monooffice.core.security.MonoSecurityHelper
import com.example.monooffice.engines.monodoc.ActiveFormatState
import com.example.monooffice.engines.monodoc.ContentControlType
import com.example.monooffice.engines.monodoc.DocAlignment
import com.example.monooffice.engines.monodoc.DocBlock
import com.example.monooffice.engines.monodoc.DocBlockKind
import com.example.monooffice.engines.monodoc.DocCitation
import com.example.monooffice.engines.monodoc.DocComment
import com.example.monooffice.engines.monodoc.DocCustomStyle
import com.example.monooffice.engines.monodoc.DocFootnote
import com.example.monooffice.engines.monodoc.DocMacro
import com.example.monooffice.engines.monodoc.DocProperties
import com.example.monooffice.engines.monodoc.DocStats
import com.example.monooffice.engines.monodoc.DocumentDiffEntry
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
import com.example.monooffice.engines.monodoc.WriterViewMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class WriterRibbonTab(val label: String) {
    HOME("Home"),
    INSERT("Insert"),
    DESIGN("Design"),
    LAYOUT("Layout"),
    REFERENCES("Refs"),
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
    val copiedFormat: ActiveFormatState? = null,
    val clipboardText: String = "",
    val isPasswordUnlocked: Boolean = true,
    val saveStatus: WriterSaveStatus = WriterSaveStatus.LOADING,
    val stats: DocStats = DocStats(0, 0, 0, 1),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val activeTab: WriterRibbonTab = WriterRibbonTab.HOME,
    val ribbonExpanded: Boolean = true,
    val focusMode: Boolean = false,
    val viewMode: WriterViewMode = WriterViewMode.PRINT,
    val showNavigationPane: Boolean = false,
    val showRuler: Boolean = true,
    val showGridlines: Boolean = false,
    val zoom: Float = 1.0f,
    val showFindBar: Boolean = false,
    val findQuery: String = "",
    val replaceQuery: String = "",
    val useRegex: Boolean = false,
    val findMatches: List<FindResult> = emptyList(),
    val isRecordingMacro: Boolean = false,
    val recordedMacroActions: List<String> = emptyList(),
    val isSpeaking: Boolean = false,
    val proofingReport: ProofingReport? = null,
    val compareDiff: List<DocumentDiffEntry> = emptyList(),
    val bannerMessage: String? = null
)

class WriterViewModel(
    private val docId: String,
    private val repository: MonoRepository,
    @Suppress("unused") private val suiteRepository: SuiteRepository? = null
) : ViewModel() {

    private val engine: MonoDocEngine = repository.docEngine
    private val _uiState = MutableStateFlow(WriterUiState())
    val uiState: StateFlow<WriterUiState> = _uiState.asStateFlow()

    val versions: StateFlow<List<VersionRecord>> = repository.observeVersions(docId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sheetDocuments: StateFlow<List<DocumentMetadata>> = repository.activeDocuments
        .map { docs -> docs.filter { it.type == MonoDocumentType.SHEETS } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val writerDocuments: StateFlow<List<DocumentMetadata>> = repository.activeDocuments
        .map { docs -> docs.filter { it.type == MonoDocumentType.WRITER && it.id != docId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var autosaveJob: Job? = null
    private var tts: TextToSpeech? = null

    init {
        loadDocument()
    }

    private fun loadDocument() {
        viewModelScope.launch {
            engine.resetHistory()
            val result = repository.loadWriterDocument(docId)
            val (doc, recovered) = result ?: (MonoDocDocument(id = docId, title = "Document") to false)
            _uiState.update {
                it.copy(
                    doc = doc,
                    activeBlockId = doc.blocks.firstOrNull()?.id,
                    isPasswordUnlocked = doc.passwordHash == null,
                    saveStatus = if (recovered) WriterSaveStatus.RECOVERED else WriterSaveStatus.SAVED,
                    stats = engine.computeStats(doc),
                    bannerMessage = doc.importWarnings.takeIf { w -> w.isNotEmpty() }?.joinToString("\n")
                )
            }
            if (recovered || result == null) scheduleAutosave()
        }
    }

    fun unlockWithPassword(password: String): Boolean {
        val hash = _uiState.value.doc?.passwordHash ?: return true
        val ok = MonoSecurityHelper.verifyPassword(password, hash)
        if (ok) _uiState.update { it.copy(isPasswordUnlocked = true) }
        return ok
    }

    fun setPassword(password: String?) {
        val doc = _uiState.value.doc ?: return
        val newHash = password?.takeIf { it.isNotBlank() }?.let { MonoSecurityHelper.hashPassword(it) }
        applyDocumentMutation(
            doc.copy(passwordHash = newHash),
            banner = if (newHash != null) "Document password protection enabled" else "Password protection removed"
        )
    }

    fun signDocument(signerName: String) {
        val doc = _uiState.value.doc ?: return
        val name = signerName.trim().ifBlank { doc.properties.author }
        val seal = MonoSecurityHelper.createSignatureSeal(name, engine.extractPlainText(doc))
        applyDocumentMutation(doc.copy(digitalSignatureSeal = seal), banner = "Digital signature applied")
    }

    fun selectTab(tab: WriterRibbonTab) = _uiState.update { it.copy(activeTab = tab) }
    fun toggleRibbonExpanded() = _uiState.update { it.copy(ribbonExpanded = !it.ribbonExpanded) }
    fun setFocusMode(enabled: Boolean) = _uiState.update { it.copy(focusMode = enabled) }
    fun setViewMode(mode: WriterViewMode) = _uiState.update { it.copy(viewMode = mode) }
    fun toggleNavigationPane() = _uiState.update { it.copy(showNavigationPane = !it.showNavigationPane) }
    fun toggleRuler() = _uiState.update { it.copy(showRuler = !it.showRuler) }
    fun toggleGridlines() = _uiState.update { it.copy(showGridlines = !it.showGridlines) }
    fun setZoom(zoom: Float) = _uiState.update { it.copy(zoom = zoom.coerceIn(0.65f, 1.6f)) }
    fun toggleFindBar() = _uiState.update { it.copy(showFindBar = !it.showFindBar) }
    fun dismissBanner() = _uiState.update { it.copy(bannerMessage = null) }
    fun reportBanner(message: String) = _uiState.update { it.copy(bannerMessage = message) }

    fun jumpToBlock(blockId: String) {
        _uiState.update { it.copy(activeBlockId = blockId, bannerMessage = "Jumped to selected section") }
    }

    fun updateFindQuery(q: String) {
        _uiState.update { state ->
            val matches = state.doc?.let { engine.findMatches(it, q, state.useRegex) } ?: emptyList()
            state.copy(findQuery = q, findMatches = matches)
        }
    }

    fun updateReplaceQuery(r: String) = _uiState.update { it.copy(replaceQuery = r) }

    fun toggleRegex() {
        _uiState.update { state ->
            val next = !state.useRegex
            val matches = state.doc?.let { engine.findMatches(it, state.findQuery, next) } ?: emptyList()
            state.copy(useRegex = next, findMatches = matches)
        }
    }

    fun replaceAllMatches() {
        val current = _uiState.value.doc ?: return
        if (current.readOnly) return
        engine.recordUndo(current)
        val (updated, count) = engine.replaceAll(current, _uiState.value.findQuery, _uiState.value.replaceQuery, _uiState.value.useRegex)
        applyDocumentMutation(updated, banner = "Replaced $count occurrence(s)")
    }

    fun setFocusedBlock(blockId: String, selection: TextRange) {
        _uiState.update { state ->
            val nextSelections = state.selections.toMutableMap().apply { put(blockId, selection) }
            val block = state.doc?.blocks?.firstOrNull { it.id == blockId }
            val cursorPos = selection.start
            val activeRun = block?.runs?.firstOrNull { cursorPos in it.start..it.end }
            val fmt = if (activeRun != null) {
                ActiveFormatState(
                    bold = activeRun.bold, italic = activeRun.italic, underline = activeRun.underline,
                    strikethrough = activeRun.strikethrough, superscript = activeRun.superscript,
                    subscript = activeRun.subscript, fontFamily = activeRun.fontFamily,
                    fontSizeSp = activeRun.fontSizeSp, textColorHex = activeRun.textColorHex,
                    highlightHex = activeRun.highlightHex, letterSpacingSp = activeRun.letterSpacingSp,
                    effect = activeRun.effect
                )
            } else state.activeFormat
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
        val newRuns = engine.adjustRunsOnTextChange(oldBlock.text, newText, oldBlock.runs, _uiState.value.activeFormat)
        val updatedBlocks = current.blocks.toMutableList()
        updatedBlocks[idx] = oldBlock.copy(text = newText, runs = newRuns)
        var updatedDoc = current.copy(blocks = updatedBlocks)
        if (updatedDoc.trackChangesEnabled) {
            updatedDoc = engine.recordRevision(updatedDoc, blockId, oldBlock.text, newText)
        }
        _uiState.update { state ->
            val nextSelections = state.selections.toMutableMap().apply { put(blockId, newSelection) }
            state.copy(
                doc = updatedDoc, activeBlockId = blockId, selections = nextSelections,
                saveStatus = WriterSaveStatus.UNSAVED, stats = engine.computeStats(updatedDoc),
                canUndo = engine.canUndo(), canRedo = engine.canRedo()
            )
        }
        viewModelScope.launch { repository.saveWriterRecovery(updatedDoc) }
        scheduleAutosave()
    }

    fun copyActiveBlock(cut: Boolean = false) {
        val state = _uiState.value
        val doc = state.doc ?: return
        val block = doc.blocks.firstOrNull { it.id == state.activeBlockId } ?: return
        val sel = state.selections[block.id]
        val copied = if (sel != null && !sel.collapsed && sel.end <= block.text.length) {
            block.text.substring(minOf(sel.start, sel.end), maxOf(sel.start, sel.end))
        } else block.text
        _uiState.update { it.copy(clipboardText = copied, bannerMessage = if (cut) "Cut to clipboard" else "Copied to clipboard") }
        if (cut && !doc.readOnly) {
            if (sel != null && !sel.collapsed && sel.end <= block.text.length) {
                val s = minOf(sel.start, sel.end)
                val e = maxOf(sel.start, sel.end)
                onParagraphTextChanged(block.id, block.text.removeRange(s, e), TextRange(s))
            } else {
                updateActiveParagraph { it.copy(text = "", runs = emptyList()) }
            }
        }
    }

    fun pasteIntoActiveBlock() {
        val state = _uiState.value
        val doc = state.doc ?: return
        val clip = state.clipboardText
        if (doc.readOnly || clip.isEmpty()) return
        val block = doc.blocks.firstOrNull { it.id == state.activeBlockId } ?: return
        val pos = state.selections[block.id]?.start?.coerceIn(0, block.text.length) ?: block.text.length
        val updated = block.text.substring(0, pos) + clip + block.text.substring(pos)
        onParagraphTextChanged(block.id, updated, TextRange(pos + clip.length))
    }

    fun captureFormatPainter() {
        _uiState.update { it.copy(copiedFormat = it.activeFormat, bannerMessage = "Format copied — tap Paint Format on target text") }
    }

    fun applyFormatPainter() {
        val copied = _uiState.value.copiedFormat ?: return
        toggleInlineFormat(
            transform = {
                it.copy(
                    bold = copied.bold, italic = copied.italic, underline = copied.underline,
                    strikethrough = copied.strikethrough, fontFamily = copied.fontFamily,
                    fontSizeSp = copied.fontSizeSp, textColorHex = copied.textColorHex,
                    highlightHex = copied.highlightHex, letterSpacingSp = copied.letterSpacingSp,
                    effect = copied.effect
                )
            },
            toggleActive = { copied }
        )
        _uiState.update { it.copy(copiedFormat = null, bannerMessage = "Format painted") }
    }

    fun convertActiveCase(mode: String) {
        val state = _uiState.value
        val block = state.doc?.blocks?.firstOrNull { it.id == state.activeBlockId } ?: return
        val converted = engine.convertCase(block.text, mode)
        updateActiveParagraph { it.copy(text = converted) }
        recordMacroStep("CASE:$mode")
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
            _uiState.update { it.copy(activeFormat = nextActive) }
            return
        }
        engine.recordUndo(doc)
        val formatted = engine.applyFormattingToSelection(block, sel.start, sel.end, transform)
        val blocks = doc.blocks.toMutableList().apply { set(idx, formatted) }
        _uiState.update { it.copy(activeFormat = nextActive) }
        applyDocumentMutation(doc.copy(blocks = blocks))
        recordMacroStep("FORMAT")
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
            styleType = ParagraphStyleType.BODY, alignment = DocAlignment.LEFT,
            lineSpacing = 1.35f, spaceBeforePt = 0f, spaceAfterPt = 6f,
            indentLevel = 0, listStyle = ListStyleType.NONE,
            borderEnabled = false, shadingHex = null, runs = emptyList()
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
            if (newBlock.kind != DocBlockKind.PARAGRAPH) add(insertAt + 1, DocBlock())
        }
        _uiState.update { it.copy(activeBlockId = newBlock.id) }
        applyDocumentMutation(doc.copy(blocks = blocks))
        recordMacroStep("INSERT:${newBlock.kind.name}")
    }

    fun updateBlock(blockId: String, transform: (DocBlock) -> DocBlock) {
        val doc = _uiState.value.doc ?: return
        if (doc.readOnly) return
        engine.recordUndo(doc)
        applyDocumentMutation(doc.copy(blocks = doc.blocks.map { if (it.id == blockId) transform(it) else it }))
    }

    fun updateTableCell(blockId: String, row: Int, col: Int, value: String) {
        val doc = _uiState.value.doc ?: return
        if (doc.readOnly) return
        val idx = doc.blocks.indexOfFirst { it.id == blockId }
        if (idx < 0) return
        engine.recordUndo(doc)
        val block = doc.blocks[idx]
        val updatedRows = block.tableRows.mapIndexed { r, rowList ->
            if (r == row) rowList.mapIndexed { c, cell -> if (c == col) value else cell } else rowList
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
        applyDocumentMutation(doc.copy(title = title.ifBlank { "Untitled Document" }))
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

    fun updateColumns(cols: Int) {
        val doc = _uiState.value.doc ?: return
        engine.recordUndo(doc)
        applyDocumentMutation(doc.copy(pageSettings = doc.pageSettings.copy(columns = cols.coerceIn(1, 3))))
    }

    fun updatePageColor(hex: String) {
        val doc = _uiState.value.doc ?: return
        engine.recordUndo(doc)
        applyDocumentMutation(doc.copy(pageSettings = doc.pageSettings.copy(pageColorHex = hex)))
    }

    fun togglePageBorder() {
        val doc = _uiState.value.doc ?: return
        engine.recordUndo(doc)
        applyDocumentMutation(doc.copy(pageBorderEnabled = !doc.pageBorderEnabled))
    }

    fun applyDocumentTheme(themeName: String, primaryHex: String) {
        val doc = _uiState.value.doc ?: return
        engine.recordUndo(doc)
        applyDocumentMutation(
            doc.copy(documentThemeName = themeName, themePrimaryHex = primaryHex),
            banner = "Applied theme: $themeName"
        )
    }

    fun applyTemplate(templateName: String) {
        val doc = _uiState.value.doc ?: return
        engine.recordUndo(doc)
        applyDocumentMutation(engine.applyDocumentTemplate(doc, templateName), banner = "Template \"$templateName\" applied")
    }

    fun saveCustomStyle(style: DocCustomStyle) {
        val doc = _uiState.value.doc ?: return
        applyDocumentMutation(doc.copy(customStyles = doc.customStyles + style), banner = "Saved style \"${style.name}\"")
    }

    fun applyCustomStyle(style: DocCustomStyle) {
        toggleInlineFormat(
            transform = {
                it.copy(
                    fontFamily = style.fontFamily, fontSizeSp = style.fontSizeSp,
                    bold = style.bold, italic = style.italic, textColorHex = style.colorHex
                )
            },
            toggleActive = {
                it.copy(
                    fontFamily = style.fontFamily, fontSizeSp = style.fontSizeSp,
                    bold = style.bold, italic = style.italic, textColorHex = style.colorHex
                )
            }
        )
    }

    fun updateHeaderFooter(header: String, footer: String, showNumbers: Boolean) {
        val doc = _uiState.value.doc ?: return
        engine.recordUndo(doc)
        applyDocumentMutation(doc.copy(headerText = header, footerText = footer, showPageNumbers = showNumbers))
    }

    fun updateProperties(props: DocProperties) {
        val doc = _uiState.value.doc ?: return
        applyDocumentMutation(doc.copy(properties = props), banner = "Document properties saved")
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
        applyDocumentMutation(doc.copy(comments = doc.comments + DocComment(blockId = targetBlockId, text = text.trim())), banner = "Comment added")
    }

    fun resolveComment(commentId: String) {
        val doc = _uiState.value.doc ?: return
        applyDocumentMutation(doc.copy(comments = doc.comments.map { if (it.id == commentId) it.copy(resolved = !it.resolved) else it }))
    }

    fun toggleTrackChanges() {
        val doc = _uiState.value.doc ?: return
        val next = !doc.trackChangesEnabled
        applyDocumentMutation(doc.copy(trackChangesEnabled = next), banner = if (next) "Track Changes ON" else "Track Changes OFF")
    }

    fun acceptRevision(revId: String) {
        val doc = _uiState.value.doc ?: return
        engine.recordUndo(doc)
        applyDocumentMutation(engine.acceptRevision(doc, revId), banner = "Revision accepted")
    }

    fun rejectRevision(revId: String) {
        val doc = _uiState.value.doc ?: return
        engine.recordUndo(doc)
        applyDocumentMutation(engine.rejectRevision(doc, revId), banner = "Revision rejected")
    }

    fun acceptAllRevisions() {
        val doc = _uiState.value.doc ?: return
        engine.recordUndo(doc)
        applyDocumentMutation(engine.acceptAllRevisions(doc), banner = "Accepted all changes")
    }

    fun rejectAllRevisions() {
        val doc = _uiState.value.doc ?: return
        engine.recordUndo(doc)
        applyDocumentMutation(engine.rejectAllRevisions(doc), banner = "Rejected all changes")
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
        val note = DocFootnote(number = nextNum, blockId = blockId, text = text.trim(), isEndnote = isEndnote)
        applyDocumentMutation(doc.copy(footnotes = doc.footnotes + note), banner = "Note [$nextNum] added")
    }

    fun deleteFootnote(noteId: String) {
        val doc = _uiState.value.doc ?: return
        engine.recordUndo(doc)
        val remaining = doc.footnotes.filterNot { it.id == noteId }.mapIndexed { i, fn -> fn.copy(number = i + 1) }
        applyDocumentMutation(doc.copy(footnotes = remaining))
    }

    fun addCitation(author: String, title: String, year: String, publisher: String, style: String) {
        val doc = _uiState.value.doc ?: return
        if (title.isBlank()) return
        val key = "${author.substringBefore(' ').ifBlank { "Ref" }}$year"
        val citation = DocCitation(key = key, author = author, title = title, year = year, publisher = publisher, style = style)
        applyDocumentMutation(doc.copy(citations = doc.citations + citation), banner = "Citation [$key] added")
    }

    fun insertTableOfContents() {
        val doc = _uiState.value.doc ?: return
        engine.recordUndo(doc)
        applyDocumentMutation(doc.copy(blocks = engine.generateTocBlocks(doc) + doc.blocks), banner = "Table of Contents inserted")
    }

    fun insertBibliography() {
        val doc = _uiState.value.doc ?: return
        engine.recordUndo(doc)
        applyDocumentMutation(doc.copy(blocks = doc.blocks + engine.generateBibliographyBlocks(doc)), banner = "Bibliography inserted")
    }

    fun insertIndex() {
        val doc = _uiState.value.doc ?: return
        engine.recordUndo(doc)
        applyDocumentMutation(doc.copy(blocks = doc.blocks + engine.generateIndexBlocks(doc)), banner = "Index inserted")
    }

    fun insertLabelsOrEnvelope(mode: String, recipient: String, sender: String) {
        val doc = _uiState.value.doc ?: return
        engine.recordUndo(doc)
        val blocks = engine.generateLabelsOrEnvelopeBlocks(mode, recipient, sender)
        applyDocumentMutation(doc.copy(blocks = doc.blocks + blocks), banner = "$mode layout inserted")
    }

    fun insertDateTimeStamp() {
        val stamp = SimpleDateFormat("MMMM d, yyyy • HH:mm", Locale.getDefault()).format(Date())
        insertBlockAfterCurrent(DocBlock(text = stamp))
    }

    fun runProofing() {
        val doc = _uiState.value.doc ?: return
        val report = MonoProofingEngine.checkText(engine.extractPlainText(doc), doc.customDictionary.toSet())
        _uiState.update { it.copy(proofingReport = report) }
    }

    fun addWordToCustomDictionary(word: String) {
        val doc = _uiState.value.doc ?: return
        val updated = doc.copy(customDictionary = (doc.customDictionary + word.lowercase()).distinct())
        applyDocumentMutation(updated, banner = "Added \"$word\" to dictionary")
        _uiState.update { state ->
            state.copy(proofingReport = MonoProofingEngine.checkText(engine.extractPlainText(updated), updated.customDictionary.toSet()))
        }
    }

    fun applySpellingCorrection(wrong: String, replacement: String) {
        val doc = _uiState.value.doc ?: return
        engine.recordUndo(doc)
        val (updated, count) = engine.replaceAll(doc, "\\b${Regex.escape(wrong)}\\b", replacement, true)
        applyDocumentMutation(updated, banner = "Corrected $count occurrence(s) to \"$replacement\"")
        _uiState.update { state ->
            state.copy(proofingReport = MonoProofingEngine.checkText(engine.extractPlainText(updated), updated.customDictionary.toSet()))
        }
    }

    fun compareWithDocument(otherDocId: String) {
        val doc = _uiState.value.doc ?: return
        viewModelScope.launch {
            val other = repository.loadWriterDocument(otherDocId)?.first ?: return@launch
            val diffs = engine.compareDocuments(doc, other)
            _uiState.update { it.copy(compareDiff = diffs) }
        }
    }

    fun clearComparison() = _uiState.update { it.copy(compareDiff = emptyList()) }

    fun clearProofingReport() = _uiState.update { it.copy(proofingReport = null) }

    fun toggleMacroRecording() {
        _uiState.update { state ->
            if (!state.isRecordingMacro) {
                state.copy(isRecordingMacro = true, recordedMacroActions = emptyList(), bannerMessage = "Macro recording started")
            } else {
                state.copy(isRecordingMacro = false)
            }
        }
    }

    fun saveRecordedMacro(name: String) {
        val doc = _uiState.value.doc ?: return
        val actions = _uiState.value.recordedMacroActions
        val macro = DocMacro(name = name.ifBlank { "Macro ${doc.macros.size + 1}" }, actions = actions)
        _uiState.update { it.copy(isRecordingMacro = false, recordedMacroActions = emptyList()) }
        applyDocumentMutation(doc.copy(macros = doc.macros + macro), banner = "Saved macro \"${macro.name}\" (${actions.size} step(s))")
    }

    fun runMacro(macro: DocMacro) {
        macro.actions.forEach { step ->
            when {
                step.startsWith("CASE:") -> convertActiveCase(step.removePrefix("CASE:"))
                step == "FORMAT" -> toggleInlineFormat({ it.copy(bold = true) }, { it.copy(bold = true) })
                step.startsWith("INSERT:") -> {
                    val kind = runCatching { DocBlockKind.valueOf(step.removePrefix("INSERT:")) }.getOrDefault(DocBlockKind.DIVIDER)
                    insertBlockAfterCurrent(DocBlock(kind = kind, text = "Macro item"))
                }
            }
        }
        _uiState.update { it.copy(bannerMessage = "Executed macro \"${macro.name}\"") }
    }

    private fun recordMacroStep(step: String) {
        if (_uiState.value.isRecordingMacro) {
            _uiState.update { it.copy(recordedMacroActions = it.recordedMacroActions + step) }
        }
    }

    fun toggleReadAloud(context: Context) {
        val doc = _uiState.value.doc ?: return
        if (_uiState.value.isSpeaking) {
            tts?.stop()
            _uiState.update { it.copy(isSpeaking = false, bannerMessage = "Read Aloud stopped") }
            return
        }
        val textToSpeak = engine.extractPlainText(doc).ifBlank { doc.title }
        _uiState.update { it.copy(isSpeaking = true, bannerMessage = "Starting Read Aloud...") }
        if (tts == null) {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.language = Locale.getDefault()
                    tts?.speak(textToSpeak, TextToSpeech.QUEUE_FLUSH, null, "monodocs_read_aloud")
                } else {
                    _uiState.update { it.copy(isSpeaking = false, bannerMessage = "Text-to-Speech unavailable on device") }
                }
            }
        } else {
            tts?.speak(textToSpeak, TextToSpeech.QUEUE_FLUSH, null, "monodocs_read_aloud")
        }
    }

    fun printDocument(context: Context) {
        val doc = _uiState.value.doc ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val file = prepareSharePdfFile()
            withContext(Dispatchers.Main) {
                if (file == null) {
                    _uiState.update { it.copy(bannerMessage = "Unable to generate print PDF") }
                } else if (!MonoPrintHelper.printPdfFile(context, doc.title.ifBlank { "MonoDocs" }, file)) {
                    _uiState.update { it.copy(bannerMessage = "Android Print service unavailable") }
                }
            }
        }
    }

    fun sharePdfDocument(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            val file = prepareSharePdfFile()
            withContext(Dispatchers.Main) {
                if (file == null) {
                    _uiState.update { it.copy(bannerMessage = "Unable to prepare PDF for sharing") }
                    return@withContext
                }
                runCatching {
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, "Share PDF"))
                }.onFailure { err ->
                    _uiState.update { it.copy(bannerMessage = "Share failed: ${err.message}") }
                }
            }
        }
    }

    fun insertImageFromUri(context: Context, uri: Uri, caption: String = "") {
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
                    insertBlockAfterCurrent(DocBlock(kind = DocBlockKind.IMAGE, imagePath = path, imageCaption = caption))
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
        updateBlock(blockId) { it.copy(imageCaption = caption, imageWidthPercent = widthPercent.coerceIn(0.3f, 1.0f)) }
    }

    suspend fun loadSheetMergeRows(sheetDocId: String): List<Map<String, String>> = withContext(Dispatchers.IO) {
        val wb = repository.loadWorkbook(sheetDocId) ?: return@withContext emptyList()
        val sheet = wb.sheets.firstOrNull() ?: return@withContext emptyList()
        MailMergeEngine.rowsFromWorksheet(sheet)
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
                    _uiState.update { it.copy(bannerMessage = "Mail Merge PDF exported (${rows.size} record(s))") }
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
                doc = updated, saveStatus = WriterSaveStatus.UNSAVED,
                stats = engine.computeStats(updated), canUndo = engine.canUndo(),
                canRedo = engine.canRedo(), bannerMessage = banner ?: state.bannerMessage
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

    fun saveOnExit() {
        autosaveJob?.cancel()
        val doc = _uiState.value.doc ?: return
        repository.saveWriterDocumentAsync(doc)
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
                        "docx" -> engine.exportToDocx(doc, out)
                        "odt" -> engine.exportToOdt(doc, out)
                        "rtf" -> out.write(engine.exportToRtf(doc).toByteArray(Charsets.UTF_8))
                        "md" -> out.write(engine.exportToMarkdown(doc).toByteArray(Charsets.UTF_8))
                        "txt" -> out.write(engine.extractPlainText(doc).toByteArray(Charsets.UTF_8))
                        "modoc" -> {
                            val file = repository.storage.documentFile(doc.id, MonoDocumentType.WRITER)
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
        return runCatching {
            val dir = repository.storage.exportsDir.apply { mkdirs() }
            val safeName = doc.title.ifBlank { "Document" }.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "Document" }
            val outFile = File(dir, "$safeName.pdf")
            FileOutputStream(outFile).use { engine.exportToPdf(doc, it) }
            outFile
        }.getOrNull()
    }

    override fun onCleared() {
        autosaveJob?.cancel()
        tts?.stop()
        tts?.shutdown()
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
