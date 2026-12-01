package com.example.monooffice.features.slides

import android.content.Context
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.monooffice.core.database.MonoRepository
import com.example.monooffice.core.model.DocumentMetadata
import com.example.monooffice.core.model.MonoDocumentType
import com.example.monooffice.core.printing.MonoPrintHelper
import com.example.monooffice.core.proof.MonoProofingEngine
import com.example.monooffice.core.proof.ProofingReport
import com.example.monooffice.core.security.MonoSecurityHelper
import com.example.monooffice.engines.monoslide.CustomSlideShow
import com.example.monooffice.engines.monoslide.MonoPresentation
import com.example.monooffice.engines.monoslide.MonoSlide
import com.example.monooffice.engines.monoslide.SlideAnimationType
import com.example.monooffice.engines.monoslide.SlideDeckTheme
import com.example.monooffice.engines.monoslide.SlideElementKind
import com.example.monooffice.engines.monoslide.SlideElementModel
import com.example.monooffice.engines.monoslide.SlideLayoutPreset
import com.example.monooffice.engines.monoslide.SlideMacro
import com.example.monooffice.engines.monoslide.SlideMasterConfig
import com.example.monooffice.engines.monoslide.SlidePdfExporter
import com.example.monooffice.engines.monoslide.SlideSizePreset
import com.example.monooffice.engines.monoslide.SlideTransitionType
import com.example.monooffice.engines.monoslide.SlideVideoExporter
import com.example.monooffice.engines.monoslide.defaultElementsForLayout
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
import java.util.UUID

enum class SlidesDockTab(val label: String) {
    EDIT("Edit"),
    INSERT("Insert"),
    DESIGN("Design"),
    PRO_FX("FX & Pro")
}

data class SlidesUiState(
    val deck: MonoPresentation? = null,
    val activeSlideIndex: Int = 0,
    val selectedElementId: String? = null,
    val activeDockTab: SlidesDockTab = SlidesDockTab.EDIT,
    val isPresenting: Boolean = false,
    val presenterSlideIds: List<String> = emptyList(),
    val presenterSlideIndex: Int = 0,
    val showNotes: Boolean = false,
    val showGridGuides: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val saveLabel: String = "Saved locally",
    val statusMessage: String? = null,
    val isPasswordLocked: Boolean = false,
    val isRecordingNarration: Boolean = false,
    val isRecordingMacro: Boolean = false,
    val recordedActions: List<String> = emptyList(),
    val proofingReport: ProofingReport? = null,
    val accessibilityIssues: List<String>? = null,
    val deckComparison: List<String>? = null,
    val otherDecks: List<DocumentMetadata> = emptyList()
)

class SlidesViewModel(
    private val docId: String,
    private val repository: MonoRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SlidesUiState())
    val uiState: StateFlow<SlidesUiState> = _uiState.asStateFlow()

    private val undoStack = ArrayDeque<MonoPresentation>()
    private val redoStack = ArrayDeque<MonoPresentation>()
    private var autosaveJob: Job? = null
    private var recoveryJob: Job? = null
    private var lastUndoTimestampMs: Long = 0L
    private var lastUndoCoalesceKey: String? = null
    private var mediaRecorder: MediaRecorder? = null
    private var narrationTempPath: String? = null

    init {
        viewModelScope.launch {
            val loaded = repository.loadPresentation(docId)
                ?: repository.sanitizePresentation(MonoPresentation(id = docId, title = "Presentation"))
            _uiState.update {
                it.copy(
                    deck = loaded,
                    activeSlideIndex = 0,
                    selectedElementId = loaded.slides.firstOrNull()?.elements?.firstOrNull()?.id,
                    isPasswordLocked = loaded.passwordHash != null
                )
            }
            repository.activeDocuments.collect { list ->
                _uiState.update {
                    it.copy(otherDecks = list.filter { m -> m.type == MonoDocumentType.SLIDES && m.id != docId })
                }
            }
        }
    }

    fun unlockDeck(password: String): Boolean {
        val hash = _uiState.value.deck?.passwordHash ?: return true
        val ok = MonoSecurityHelper.verifyPassword(password, hash)
        if (ok) _uiState.update { it.copy(isPasswordLocked = false, statusMessage = "Presentation unlocked") }
        return ok
    }

    fun setDeckPassword(password: String) {
        val deck = _uiState.value.deck ?: return
        val nextHash = if (password.isBlank()) null else MonoSecurityHelper.hashPassword(password)
        updateDeck(deck.copy(passwordHash = nextHash))
        _uiState.update {
            it.copy(statusMessage = if (nextHash == null) "Password removed" else "Presentation password set")
        }
    }

    fun selectDockTab(tab: SlidesDockTab) = _uiState.update { it.copy(activeDockTab = tab) }
    fun toggleGridGuides() = _uiState.update { it.copy(showGridGuides = !it.showGridGuides) }
    fun toggleNotesPanel() = _uiState.update { it.copy(showNotes = !it.showNotes) }
    fun dismissStatus() = _uiState.update { it.copy(statusMessage = null) }
    fun reportStatus(message: String) = _uiState.update { it.copy(statusMessage = message) }

    fun selectSlide(index: Int) {
        val deck = _uiState.value.deck ?: return
        if (index !in deck.slides.indices) return
        _uiState.update {
            it.copy(
                activeSlideIndex = index,
                selectedElementId = deck.slides[index].elements.firstOrNull()?.id
            )
        }
    }

    fun selectElement(elementId: String?) = _uiState.update { it.copy(selectedElementId = elementId) }

    fun addSlide(layout: SlideLayoutPreset = SlideLayoutPreset.TITLE_CONTENT) {
        val deck = _uiState.value.deck ?: return
        val newSlide = MonoSlide(
            title = "Slide ${deck.slides.size + 1}",
            layout = layout,
            elements = defaultElementsForLayout(layout)
        )
        val insertIdx = (_uiState.value.activeSlideIndex + 1).coerceIn(0, deck.slides.size)
        val slides = deck.slides.toMutableList().apply { add(insertIdx, newSlide) }
        recordMacroStep("ADD_SLIDE")
        updateDeck(
            deck = deck.copy(slides = slides),
            activeIndex = insertIdx,
            selectedElemId = newSlide.elements.firstOrNull()?.id
        )
    }

    fun duplicateActiveSlide() {
        val state = _uiState.value
        val deck = state.deck ?: return
        val current = deck.slides.getOrNull(state.activeSlideIndex) ?: return
        val copy = current.copy(
            id = UUID.randomUUID().toString(),
            elements = current.elements.map { it.copy(id = UUID.randomUUID().toString()) }
        )
        val insertIdx = (state.activeSlideIndex + 1).coerceIn(0, deck.slides.size)
        val slides = deck.slides.toMutableList().apply { add(insertIdx, copy) }
        updateDeck(
            deck = deck.copy(slides = slides),
            activeIndex = insertIdx,
            selectedElemId = copy.elements.firstOrNull()?.id
        )
    }

    fun deleteActiveSlide() {
        val state = _uiState.value
        val deck = state.deck ?: return
        if (deck.slides.size <= 1) {
            reportStatus("A presentation must keep at least 1 slide.")
            return
        }
        val slides = deck.slides.toMutableList().apply { removeAt(state.activeSlideIndex) }
        val nextIdx = state.activeSlideIndex.coerceIn(0, slides.lastIndex)
        updateDeck(
            deck = deck.copy(slides = slides),
            activeIndex = nextIdx,
            selectedElemId = slides[nextIdx].elements.firstOrNull()?.id
        )
    }

    fun addElement(kind: SlideElementKind) {
        val state = _uiState.value
        val deck = state.deck ?: return
        val idx = state.activeSlideIndex.coerceIn(0, deck.slides.lastIndex)
        val slide = deck.slides.getOrNull(idx) ?: return
        val nextZ = (slide.elements.maxOfOrNull { it.zOrder } ?: 0) + 1
        val element = when (kind) {
            SlideElementKind.TEXT_BOX -> SlideElementModel(kind = kind, xRatio = 0.12f, yRatio = 0.40f, wRatio = 0.76f, hRatio = 0.20f, text = "New Text Block", fontSizeSp = 18f, zOrder = nextZ)
            SlideElementKind.WORDART -> SlideElementModel(kind = kind, xRatio = 0.15f, yRatio = 0.30f, wRatio = 0.70f, hRatio = 0.22f, text = "MONO WORDART", fontSizeSp = 28f, bold = true, textColorHex = deck.theme.accentHex, zOrder = nextZ)
            SlideElementKind.RECTANGLE -> SlideElementModel(kind = kind, xRatio = 0.25f, yRatio = 0.35f, wRatio = 0.25f, hRatio = 0.25f, text = "Shape", fontSizeSp = 14f, fillColorHex = deck.theme.accentHex, zOrder = nextZ)
            SlideElementKind.CIRCLE -> SlideElementModel(kind = kind, xRatio = 0.55f, yRatio = 0.35f, wRatio = 0.20f, hRatio = 0.32f, fillColorHex = deck.theme.accentHex, zOrder = nextZ)
            SlideElementKind.ARROW -> SlideElementModel(kind = kind, xRatio = 0.30f, yRatio = 0.42f, wRatio = 0.30f, hRatio = 0.16f, fillColorHex = deck.theme.accentHex, zOrder = nextZ)
            SlideElementKind.STAR -> SlideElementModel(kind = kind, xRatio = 0.40f, yRatio = 0.35f, wRatio = 0.20f, hRatio = 0.32f, fillColorHex = "#EAB308", zOrder = nextZ)
            SlideElementKind.CALLOUT -> SlideElementModel(kind = kind, xRatio = 0.20f, yRatio = 0.28f, wRatio = 0.40f, hRatio = 0.22f, text = "Key Callout Note", fontSizeSp = 14f, fillColorHex = deck.theme.surfaceHex, zOrder = nextZ)
            SlideElementKind.LINE -> SlideElementModel(kind = kind, xRatio = 0.10f, yRatio = 0.50f, wRatio = 0.80f, hRatio = 0.04f, fillColorHex = deck.theme.accentHex, zOrder = nextZ)
            SlideElementKind.ICON -> SlideElementModel(kind = kind, xRatio = 0.42f, yRatio = 0.38f, wRatio = 0.16f, hRatio = 0.22f, text = "★", fontSizeSp = 28f, fillColorHex = deck.theme.surfaceHex, zOrder = nextZ)
            SlideElementKind.TABLE -> SlideElementModel(kind = kind, xRatio = 0.12f, yRatio = 0.32f, wRatio = 0.76f, hRatio = 0.38f, tableRows = listOf(listOf("Metric", "Q1", "Q2"), listOf("Users", "1.2K", "2.4K"), listOf("Growth", "18%", "34%")), zOrder = nextZ)
            SlideElementKind.CHART -> SlideElementModel(kind = kind, xRatio = 0.15f, yRatio = 0.28f, wRatio = 0.70f, hRatio = 0.45f, chartData = listOf(35f, 62f, 48f, 88f, 95f), zOrder = nextZ)
            SlideElementKind.SMARTART -> SlideElementModel(kind = kind, xRatio = 0.10f, yRatio = 0.35f, wRatio = 0.80f, hRatio = 0.28f, text = "Plan → Build → Ship", fontSizeSp = 16f, bold = true, fillColorHex = deck.theme.surfaceHex, zOrder = nextZ)
            SlideElementKind.EQUATION -> SlideElementModel(kind = kind, xRatio = 0.22f, yRatio = 0.38f, wRatio = 0.56f, hRatio = 0.18f, text = "∑ (xᵢ - μ)² / N", fontSizeSp = 20f, italic = true, fillColorHex = deck.theme.surfaceHex, zOrder = nextZ)
            SlideElementKind.HYPERLINK -> SlideElementModel(kind = kind, xRatio = 0.15f, yRatio = 0.75f, wRatio = 0.50f, hRatio = 0.12f, text = "Jump to Slide 1", fontSizeSp = 14f, textColorHex = deck.theme.accentHex, hyperlinkTarget = "1", zOrder = nextZ)
            SlideElementKind.MODEL_3D -> SlideElementModel(kind = kind, xRatio = 0.35f, yRatio = 0.28f, wRatio = 0.30f, hRatio = 0.44f, text = "3D Wireframe Cube", zOrder = nextZ)
            else -> SlideElementModel(kind = kind, xRatio = 0.25f, yRatio = 0.30f, wRatio = 0.48f, hRatio = 0.36f, text = kind.label, zOrder = nextZ)
        }
        val slides = deck.slides.toMutableList().apply { set(idx, slide.copy(elements = slide.elements + element)) }
        recordMacroStep("INSERT:${kind.name}")
        updateDeck(deck.copy(slides = slides), selectedElemId = element.id)
        _uiState.update { it.copy(activeDockTab = SlidesDockTab.EDIT) }
    }

    fun insertMediaFromUri(context: Context, uri: Uri, kind: SlideElementKind = SlideElementKind.IMAGE) {
        val state = _uiState.value
        val deck = state.deck ?: return
        val idx = state.activeSlideIndex.coerceIn(0, deck.slides.lastIndex)
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val dir = File(context.filesDir, "mono_media").apply { mkdirs() }
                val ext = when (kind) {
                    SlideElementKind.VIDEO -> "mp4"
                    SlideElementKind.AUDIO -> "m4a"
                    else -> "jpg"
                }
                val out = File(dir, "slide_${UUID.randomUUID()}.$ext")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(out).use { fos -> input.copyTo(fos) }
                } ?: error("Cannot read selected media")
                out.absolutePath
            }.onSuccess { path ->
                withContext(Dispatchers.Main) {
                    val latestDeck = _uiState.value.deck ?: deck
                    val safeIdx = idx.coerceIn(0, latestDeck.slides.lastIndex)
                    val slide = latestDeck.slides[safeIdx]
                    val elem = SlideElementModel(
                        kind = kind,
                        xRatio = 0.22f,
                        yRatio = 0.24f,
                        wRatio = 0.56f,
                        hRatio = 0.50f,
                        text = if (kind == SlideElementKind.IMAGE) "" else File(path).name,
                        imagePath = if (kind == SlideElementKind.IMAGE) path else null,
                        mediaPath = if (kind != SlideElementKind.IMAGE) path else null
                    )
                    val slides = latestDeck.slides.toMutableList().apply {
                        set(safeIdx, slide.copy(elements = slide.elements + elem))
                    }
                    updateDeck(latestDeck.copy(slides = slides), selectedElemId = elem.id)
                    _uiState.update { it.copy(activeDockTab = SlidesDockTab.EDIT) }
                }
            }.onFailure { err ->
                withContext(Dispatchers.Main) {
                    _uiState.update { it.copy(statusMessage = "Media import failed: ${err.message ?: "unavailable"}") }
                }
            }
        }
    }

    fun insertMediaFile(path: String, kind: SlideElementKind = SlideElementKind.IMAGE) {
        val state = _uiState.value
        val deck = state.deck ?: return
        val idx = state.activeSlideIndex.coerceIn(0, deck.slides.lastIndex)
        val slide = deck.slides[idx]
        val elem = SlideElementModel(
            kind = kind,
            xRatio = 0.22f,
            yRatio = 0.24f,
            wRatio = 0.56f,
            hRatio = 0.50f,
            imagePath = if (kind == SlideElementKind.IMAGE) path else null,
            mediaPath = if (kind != SlideElementKind.IMAGE) path else null
        )
        val slides = deck.slides.toMutableList().apply { set(idx, slide.copy(elements = slide.elements + elem)) }
        updateDeck(deck.copy(slides = slides), selectedElemId = elem.id)
        _uiState.update { it.copy(activeDockTab = SlidesDockTab.EDIT) }
    }

    fun updateSelectedElement(
        coalesceKey: String? = null,
        transform: (SlideElementModel) -> SlideElementModel
    ) {
        val state = _uiState.value
        val deck = state.deck ?: return
        val elemId = state.selectedElementId ?: return
        val idx = state.activeSlideIndex.coerceIn(0, deck.slides.lastIndex)
        val slide = deck.slides.getOrNull(idx) ?: return
        val updatedElements = slide.elements.map { if (it.id == elemId) transform(it) else it }
        val slides = deck.slides.toMutableList().apply { set(idx, slide.copy(elements = updatedElements)) }
        updateDeck(deck.copy(slides = slides), coalesceKey = coalesceKey)
    }

    fun moveSelectedElementByDelta(dxRatio: Float, dyRatio: Float, fromDrag: Boolean = false) {
        if (!dxRatio.isFinite() || !dyRatio.isFinite()) return
        val key = if (fromDrag) "drag_${_uiState.value.selectedElementId}" else null
        updateSelectedElement(coalesceKey = key) {
            it.copy(
                xRatio = (it.xRatio + dxRatio).coerceIn(0f, (1f - it.wRatio).coerceAtLeast(0.05f)),
                yRatio = (it.yRatio + dyRatio).coerceIn(0f, (1f - it.hRatio).coerceAtLeast(0.05f))
            )
        }
    }

    fun alignSelectedElement(mode: String) {
        updateSelectedElement { e ->
            when (mode) {
                "LEFT" -> e.copy(xRatio = 0.05f)
                "CENTER" -> e.copy(xRatio = ((1f - e.wRatio) / 2f).coerceIn(0f, 0.9f))
                "RIGHT" -> e.copy(xRatio = (0.95f - e.wRatio).coerceAtLeast(0f))
                "MIDDLE" -> e.copy(yRatio = ((1f - e.hRatio) / 2f).coerceIn(0f, 0.9f))
                else -> e
            }
        }
    }

    fun bringForwardOrBack(forward: Boolean) {
        val s = _uiState.value
        val deck = s.deck ?: return
        val slide = deck.slides.getOrNull(s.activeSlideIndex) ?: return
        val maxZ = slide.elements.maxOfOrNull { it.zOrder } ?: 0
        val minZ = slide.elements.minOfOrNull { it.zOrder } ?: 0
        updateSelectedElement { it.copy(zOrder = if (forward) maxZ + 1 else minZ - 1) }
    }

    fun deleteSelectedElement() {
        val state = _uiState.value
        val deck = state.deck ?: return
        val elemId = state.selectedElementId ?: return
        val idx = state.activeSlideIndex.coerceIn(0, deck.slides.lastIndex)
        val slide = deck.slides.getOrNull(idx) ?: return
        val remaining = slide.elements.filterNot { it.id == elemId }
        val slides = deck.slides.toMutableList().apply { set(idx, slide.copy(elements = remaining)) }
        updateDeck(deck.copy(slides = slides), selectedElemId = remaining.firstOrNull()?.id)
    }

    fun setTheme(theme: SlideDeckTheme) {
        val deck = _uiState.value.deck ?: return
        recordMacroStep("THEME:${theme.name}")
        updateDeck(deck.copy(theme = theme))
    }

    fun setSlideSize(size: SlideSizePreset) {
        val deck = _uiState.value.deck ?: return
        updateDeck(deck.copy(slideSize = size))
    }

    fun setSlideBackground(bgHex: String?, gradHex: String?) {
        val state = _uiState.value
        val deck = state.deck ?: return
        val idx = state.activeSlideIndex.coerceIn(0, deck.slides.lastIndex)
        val slide = deck.slides.getOrNull(idx) ?: return
        val slides = deck.slides.toMutableList().apply {
            set(idx, slide.copy(backgroundColorHex = bgHex, backgroundGradientHex = gradHex))
        }
        updateDeck(deck.copy(slides = slides))
    }

    fun setLayout(layout: SlideLayoutPreset) {
        val state = _uiState.value
        val deck = state.deck ?: return
        val idx = state.activeSlideIndex.coerceIn(0, deck.slides.lastIndex)
        val slide = deck.slides.getOrNull(idx) ?: return
        val updated = slide.copy(layout = layout, elements = defaultElementsForLayout(layout))
        val slides = deck.slides.toMutableList().apply { set(idx, updated) }
        updateDeck(deck.copy(slides = slides), selectedElemId = updated.elements.firstOrNull()?.id)
    }

    fun setTransition(transition: SlideTransitionType, durationMs: Int? = null, sound: Boolean? = null, autoSec: Int? = null) {
        val state = _uiState.value
        val deck = state.deck ?: return
        val idx = state.activeSlideIndex.coerceIn(0, deck.slides.lastIndex)
        val slide = deck.slides.getOrNull(idx) ?: return
        val updated = slide.copy(
            transition = transition,
            transitionDurationMs = durationMs ?: slide.transitionDurationMs,
            transitionSound = sound ?: slide.transitionSound,
            autoAdvanceSec = autoSec ?: slide.autoAdvanceSec
        )
        val slides = deck.slides.toMutableList().apply { set(idx, updated) }
        updateDeck(deck.copy(slides = slides))
    }

    fun setAnimation(anim: SlideAnimationType, durationMs: Int = 450, delayMs: Int = 0) {
        updateSelectedElement { it.copy(animation = anim, animDurationMs = durationMs, animDelayMs = delayMs) }
    }

    fun updateSpeakerNotes(notes: String) {
        val state = _uiState.value
        val deck = state.deck ?: return
        val idx = state.activeSlideIndex.coerceIn(0, deck.slides.lastIndex)
        val slide = deck.slides.getOrNull(idx) ?: return
        val slides = deck.slides.toMutableList().apply { set(idx, slide.copy(speakerNotes = notes)) }
        updateDeck(deck.copy(slides = slides), coalesceKey = "notes_$idx")
    }

    fun updateMaster(master: SlideMasterConfig) {
        val deck = _uiState.value.deck ?: return
        updateDeck(deck.copy(master = master))
    }

    fun toggleSlideHidden(index: Int) {
        val deck = _uiState.value.deck ?: return
        val slide = deck.slides.getOrNull(index) ?: return
        val slides = deck.slides.toMutableList().apply { set(index, slide.copy(isHidden = !slide.isHidden)) }
        updateDeck(deck.copy(slides = slides))
    }

    fun reorderSlide(fromIndex: Int, toIndex: Int) {
        val deck = _uiState.value.deck ?: return
        if (fromIndex !in deck.slides.indices || toIndex !in deck.slides.indices || fromIndex == toIndex) return
        val slides = deck.slides.toMutableList()
        val moved = slides.removeAt(fromIndex)
        slides.add(toIndex, moved)
        updateDeck(deck.copy(slides = slides), activeIndex = toIndex)
    }

    fun updateSlideDuration(index: Int, durationSeconds: Int) {
        val deck = _uiState.value.deck ?: return
        val slide = deck.slides.getOrNull(index) ?: return
        val slides = deck.slides.toMutableList().apply {
            set(index, slide.copy(durationSeconds = durationSeconds.coerceAtLeast(0)))
        }
        updateDeck(deck.copy(slides = slides))
    }

    fun createCustomShow(name: String, slideIds: List<String>) {
        val deck = _uiState.value.deck ?: return
        if (slideIds.isEmpty()) return
        val show = CustomSlideShow(name = name.ifBlank { "Show ${deck.customShows.size + 1}" }, slideIds = slideIds)
        updateDeck(deck.copy(customShows = deck.customShows + show))
        _uiState.update { it.copy(statusMessage = "Saved custom show \"${show.name}\"") }
    }

    fun startPresentation(customShow: CustomSlideShow? = null) {
        val deck = _uiState.value.deck ?: return
        val ids = customShow?.slideIds?.filter { id -> deck.slides.any { it.id == id } }
            ?.ifEmpty { null }
            ?: deck.slides.filter { !it.isHidden }.map { it.id }.ifEmpty { deck.slides.map { it.id } }
        val startIdx = if (customShow == null) {
            val activeId = deck.slides.getOrNull(_uiState.value.activeSlideIndex)?.id
            ids.indexOf(activeId).coerceAtLeast(0)
        } else 0
        _uiState.update { it.copy(isPresenting = true, presenterSlideIds = ids, presenterSlideIndex = startIdx) }
    }

    fun stopPresentation() = _uiState.update { it.copy(isPresenting = false) }

    fun stepPresenterSlide(delta: Int) {
        val ids = _uiState.value.presenterSlideIds
        if (ids.isEmpty()) return
        val next = (_uiState.value.presenterSlideIndex + delta).coerceIn(0, ids.lastIndex)
        _uiState.update { it.copy(presenterSlideIndex = next) }
    }

    fun jumpPresenterToSlideNumber(slideNum1Based: Int) {
        val deck = _uiState.value.deck ?: return
        val targetId = deck.slides.getOrNull(slideNum1Based - 1)?.id ?: return
        val idx = _uiState.value.presenterSlideIds.indexOf(targetId)
        if (idx >= 0) _uiState.update { it.copy(presenterSlideIndex = idx) }
    }

    fun toggleNarrationRecording(context: Context) {
        val deck = _uiState.value.deck ?: return
        val idx = _uiState.value.activeSlideIndex.coerceIn(0, deck.slides.lastIndex)
        if (_uiState.value.isRecordingNarration) {
            runCatching {
                mediaRecorder?.stop()
                mediaRecorder?.release()
            }
            mediaRecorder = null
            val path = narrationTempPath
            narrationTempPath = null
            _uiState.update { it.copy(isRecordingNarration = false) }
            if (path != null) {
                val slide = deck.slides.getOrNull(idx) ?: return
                val slides = deck.slides.toMutableList().apply { set(idx, slide.copy(narrationAudioPath = path)) }
                updateDeck(deck.copy(slides = slides))
                _uiState.update { it.copy(statusMessage = "Recorded narration for Slide ${idx + 1}") }
            }
        } else {
            runCatching {
                val dir = File(context.filesDir, "mono_media").apply { mkdirs() }
                val out = File(dir, "narration_${UUID.randomUUID()}.m4a")
                val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
                rec.apply {
                    setAudioSource(MediaRecorder.AudioSource.MIC)
                    setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                    setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                    setOutputFile(out.absolutePath)
                    prepare()
                    start()
                }
                mediaRecorder = rec
                narrationTempPath = out.absolutePath
                _uiState.update { it.copy(isRecordingNarration = true, statusMessage = "Recording slide narration...") }
            }.onFailure { err ->
                runCatching { mediaRecorder?.release() }
                mediaRecorder = null
                narrationTempPath = null
                _uiState.update { it.copy(isRecordingNarration = false, statusMessage = "Narration unavailable: ${err.message ?: "no microphone"}") }
            }
        }
    }

    fun runProofing() {
        val deck = _uiState.value.deck ?: return
        val allText = deck.slides.flatMap { s -> s.elements.map { it.text } + s.speakerNotes }.joinToString("\n")
        _uiState.update { it.copy(proofingReport = MonoProofingEngine.checkText(allText)) }
    }

    fun clearProofing() = _uiState.update { it.copy(proofingReport = null) }

    fun applySpellingCorrection(wrong: String, replacement: String) {
        val deck = _uiState.value.deck ?: return
        val regex = Regex("\\b${Regex.escape(wrong)}\\b")
        val updatedSlides = deck.slides.map { s ->
            s.copy(
                elements = s.elements.map { e -> e.copy(text = e.text.replace(regex, replacement)) },
                speakerNotes = s.speakerNotes.replace(regex, replacement)
            )
        }
        updateDeck(deck.copy(slides = updatedSlides))
        runProofing()
    }

    fun runAccessibilityCheck() {
        val deck = _uiState.value.deck ?: return
        val issues = mutableListOf<String>()
        deck.slides.forEachIndexed { idx, s ->
            if (s.elements.isEmpty()) issues.add("Slide ${idx + 1}: Empty slide has no objects.")
            if (s.elements.none { it.text.isNotBlank() }) issues.add("Slide ${idx + 1}: Missing descriptive text or title.")
            s.elements.filter { it.kind == SlideElementKind.IMAGE && it.text.isBlank() }.forEach {
                issues.add("Slide ${idx + 1}: Image is missing Alt Text / caption.")
            }
        }
        _uiState.update { it.copy(accessibilityIssues = issues) }
    }

    fun dismissAccessibility() = _uiState.update { it.copy(accessibilityIssues = null) }

    fun compareWithDeck(otherDocId: String) {
        val deck = _uiState.value.deck ?: return
        viewModelScope.launch {
            val other = repository.loadPresentation(otherDocId) ?: return@launch
            val diffs = mutableListOf<String>()
            val maxSlides = maxOf(deck.slides.size, other.slides.size)
            for (i in 0 until maxSlides) {
                val a = deck.slides.getOrNull(i)
                val b = other.slides.getOrNull(i)
                when {
                    a == null -> diffs.add("Slide ${i + 1}: Only in '${other.title}'")
                    b == null -> diffs.add("Slide ${i + 1}: Added in current deck")
                    a.elements.joinToString { it.text } != b.elements.joinToString { it.text } ->
                        diffs.add("Slide ${i + 1}: Text/elements differ")
                }
            }
            if (diffs.isEmpty()) diffs.add("Decks match across all ${deck.slides.size} slides.")
            _uiState.update { it.copy(deckComparison = diffs) }
        }
    }

    fun dismissComparison() = _uiState.update { it.copy(deckComparison = null) }

    fun toggleMacroRecording() {
        _uiState.update { s ->
            if (!s.isRecordingMacro) s.copy(isRecordingMacro = true, recordedActions = emptyList(), statusMessage = "Macro recording started")
            else s.copy(isRecordingMacro = false)
        }
    }

    fun saveRecordedMacro(name: String) {
        val deck = _uiState.value.deck ?: return
        val macro = SlideMacro(name = name.ifBlank { "SlideMacro ${deck.macros.size + 1}" }, actions = _uiState.value.recordedActions)
        _uiState.update { it.copy(isRecordingMacro = false, recordedActions = emptyList()) }
        updateDeck(deck.copy(macros = deck.macros + macro))
    }

    fun runMacro(macro: SlideMacro) {
        macro.actions.forEach { step ->
            when {
                step == "ADD_SLIDE" -> addSlide()
                step.startsWith("INSERT:") -> runCatching { SlideElementKind.valueOf(step.removePrefix("INSERT:")) }.getOrNull()?.let { addElement(it) }
                step.startsWith("THEME:") -> runCatching { SlideDeckTheme.valueOf(step.removePrefix("THEME:")) }.getOrNull()?.let { setTheme(it) }
            }
        }
        _uiState.update { it.copy(statusMessage = "Executed macro \"${macro.name}\"") }
    }

    private fun recordMacroStep(step: String) {
        if (_uiState.value.isRecordingMacro) {
            _uiState.update { it.copy(recordedActions = it.recordedActions + step) }
        }
    }

    fun printDeck(context: Context) {
        val deck = _uiState.value.deck ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching {
                val safeName = deck.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "Presentation" }
                repository.storage.exportsDir.mkdirs()
                val pdfFile = File(repository.storage.exportsDir, "$safeName.pdf")
                FileOutputStream(pdfFile).use { SlidePdfExporter.exportDeckToPdf(deck, it, includeNotes = true) }
                pdfFile
            }
            withContext(Dispatchers.Main) {
                result.onSuccess { pdfFile ->
                    if (!MonoPrintHelper.printPdfFile(context, deck.title.ifBlank { "MonoSlides" }, pdfFile)) {
                        _uiState.update { it.copy(statusMessage = "Android Print service unavailable") }
                    }
                }.onFailure { err ->
                    _uiState.update { it.copy(statusMessage = "Print failed: ${err.message ?: "error"}") }
                }
            }
        }
    }

    fun exportDeck(context: Context, uri: Uri, format: String, includeNotes: Boolean = true) {
        val deck = _uiState.value.deck ?: return
        _uiState.update { it.copy(statusMessage = "Exporting .${format.uppercase()}...") }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                when (format) {
                    "pdf" -> context.contentResolver.openOutputStream(uri)?.use { out ->
                        SlidePdfExporter.exportDeckToPdf(deck, out, includeNotes = includeNotes)
                    } ?: error("Cannot open output PDF")
                    "png" -> context.contentResolver.openOutputStream(uri)?.use { out ->
                        SlideVideoExporter.exportDeckPngZip(deck, out)
                    } ?: error("Cannot open output ZIP")
                    "mp4" -> {
                        val tmp = File(context.cacheDir, "export_${UUID.randomUUID()}.mp4")
                        try {
                            SlideVideoExporter.exportDeckToMp4(deck, tmp)
                            context.contentResolver.openOutputStream(uri)?.use { out ->
                                tmp.inputStream().use { it.copyTo(out) }
                            } ?: error("Cannot open output MP4")
                        } finally {
                            runCatching { tmp.delete() }
                        }
                    }
                }
            }.onSuccess {
                withContext(Dispatchers.Main) { _uiState.update { it.copy(statusMessage = "Exported .${format.uppercase()}") } }
            }.onFailure { err ->
                withContext(Dispatchers.Main) { _uiState.update { it.copy(statusMessage = "Export failed: ${err.message ?: "unsupported on device"}") } }
            }
        }
    }

    fun undo() {
        val current = _uiState.value.deck ?: return
        val prev = repository.sanitizePresentation(undoStack.removeLastOrNull() ?: return)
        redoStack.addLast(current)
        lastUndoCoalesceKey = null
        _uiState.update { state ->
            val nextSlideIdx = state.activeSlideIndex.coerceIn(0, prev.slides.lastIndex)
            state.copy(
                deck = prev,
                activeSlideIndex = nextSlideIdx,
                selectedElementId = prev.slides[nextSlideIdx].elements.firstOrNull()?.id,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun redo() {
        val current = _uiState.value.deck ?: return
        val next = repository.sanitizePresentation(redoStack.removeLastOrNull() ?: return)
        undoStack.addLast(current)
        lastUndoCoalesceKey = null
        _uiState.update { state ->
            val nextSlideIdx = state.activeSlideIndex.coerceIn(0, next.slides.lastIndex)
            state.copy(
                deck = next,
                activeSlideIndex = nextSlideIdx,
                selectedElementId = next.slides[nextSlideIdx].elements.firstOrNull()?.id,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    private fun updateDeck(
        deck: MonoPresentation,
        activeIndex: Int = _uiState.value.activeSlideIndex,
        selectedElemId: String? = _uiState.value.selectedElementId,
        coalesceKey: String? = null
    ) {
        val safeDeck = repository.sanitizePresentation(deck)
        val nowMs = System.currentTimeMillis()
        val shouldCoalesce = coalesceKey != null &&
            coalesceKey == lastUndoCoalesceKey &&
            (nowMs - lastUndoTimestampMs) < 900L &&
            undoStack.isNotEmpty()

        if (!shouldCoalesce) {
            _uiState.value.deck?.let { prev ->
                if (undoStack.size >= 40) undoStack.removeFirst()
                undoStack.addLast(prev)
                redoStack.clear()
            }
        }
        lastUndoTimestampMs = nowMs
        lastUndoCoalesceKey = coalesceKey

        val clampedIdx = activeIndex.coerceIn(0, safeDeck.slides.lastIndex)
        _uiState.update {
            it.copy(
                deck = safeDeck,
                activeSlideIndex = clampedIdx,
                selectedElementId = selectedElemId,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                saveLabel = "Modified"
            )
        }

        recoveryJob?.cancel()
        recoveryJob = viewModelScope.launch {
            delay(350)
            runCatching { repository.savePresentationRecovery(safeDeck) }
        }

        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch {
            delay(1500)
            saveNow()
        }
    }

    fun saveNow() {
        val deck = _uiState.value.deck ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(saveLabel = "Saving...") }
            runCatching { repository.savePresentation(deck) }
            _uiState.update { it.copy(saveLabel = "Saved locally") }
        }
    }

    fun saveOnExit() {
        val deck = _uiState.value.deck ?: return
        recoveryJob?.cancel()
        autosaveJob?.cancel()
        repository.savePresentationAsync(deck)
    }

    override fun onCleared() {
        recoveryJob?.cancel()
        autosaveJob?.cancel()
        runCatching { mediaRecorder?.release() }
        super.onCleared()
    }

    class Factory(
        private val docId: String,
        private val repository: MonoRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SlidesViewModel(docId, repository) as T
        }
    }
}
