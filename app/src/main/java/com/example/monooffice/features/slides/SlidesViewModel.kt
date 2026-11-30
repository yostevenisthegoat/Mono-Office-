package com.example.monooffice.features.slides

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.monooffice.core.database.MonoRepository
import com.example.monooffice.engines.monoslide.MonoPresentation
import com.example.monooffice.engines.monoslide.MonoSlide
import com.example.monooffice.engines.monoslide.SlideDeckTheme
import com.example.monooffice.engines.monoslide.SlideElementKind
import com.example.monooffice.engines.monoslide.SlideElementModel
import com.example.monooffice.engines.monoslide.SlideLayoutPreset
import com.example.monooffice.engines.monoslide.SlideTransitionType
import com.example.monooffice.engines.monoslide.defaultElementsForLayout
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SlidesRibbonTab(val label: String) {
    HOME("Home"),
    INSERT("Insert"),
    DESIGN("Design"),
    TRANSITIONS("Transitions"),
    VIEW("View")
}

data class SlidesUiState(
    val deck: MonoPresentation? = null,
    val activeSlideIndex: Int = 0,
    val selectedElementId: String? = null,
    val activeTab: SlidesRibbonTab = SlidesRibbonTab.HOME,
    val isPresenting: Boolean = false,
    val presenterSlideIndex: Int = 0,
    val showNotes: Boolean = false,
    val saveLabel: String = "Saved locally"
)

class SlidesViewModel(
    private val docId: String,
    private val repository: MonoRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SlidesUiState())
    val uiState: StateFlow<SlidesUiState> = _uiState.asStateFlow()

    private var autosaveJob: Job? = null

    init {
        viewModelScope.launch {
            val loaded = repository.loadPresentation(docId)
            if (loaded != null) {
                _uiState.update {
                    it.copy(
                        deck = loaded,
                        selectedElementId = loaded.slides.firstOrNull()?.elements?.firstOrNull()?.id
                    )
                }
            }
        }
    }

    fun selectTab(tab: SlidesRibbonTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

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

    fun selectElement(elementId: String?) {
        _uiState.update { it.copy(selectedElementId = elementId) }
    }

    fun addSlide(layout: SlideLayoutPreset = SlideLayoutPreset.TITLE_CONTENT) {
        val deck = _uiState.value.deck ?: return
        val newSlide = MonoSlide(
            title = "Slide ${deck.slides.size + 1}",
            layout = layout,
            elements = defaultElementsForLayout(layout)
        )
        val insertIdx = (_uiState.value.activeSlideIndex + 1).coerceIn(0, deck.slides.size)
        val slides = deck.slides.toMutableList().apply { add(insertIdx, newSlide) }
        updateDeck(deck.copy(slides = slides), activeIndex = insertIdx)
    }

    fun duplicateActiveSlide() {
        val state = _uiState.value
        val deck = state.deck ?: return
        val current = deck.slides.getOrNull(state.activeSlideIndex) ?: return
        val copy = current.copy(
            id = java.util.UUID.randomUUID().toString(),
            elements = current.elements.map { it.copy(id = java.util.UUID.randomUUID().toString()) }
        )
        val slides = deck.slides.toMutableList().apply { add(state.activeSlideIndex + 1, copy) }
        updateDeck(deck.copy(slides = slides), activeIndex = state.activeSlideIndex + 1)
    }

    fun deleteActiveSlide() {
        val state = _uiState.value
        val deck = state.deck ?: return
        if (deck.slides.size <= 1) return
        val slides = deck.slides.toMutableList().apply { removeAt(state.activeSlideIndex) }
        val nextIdx = state.activeSlideIndex.coerceIn(0, slides.lastIndex)
        updateDeck(deck.copy(slides = slides), activeIndex = nextIdx)
    }

    fun moveSlide(delta: Int) {
        val state = _uiState.value
        val deck = state.deck ?: return
        val from = state.activeSlideIndex
        val to = from + delta
        if (to !in deck.slides.indices) return
        val slides = deck.slides.toMutableList()
        val item = slides.removeAt(from)
        slides.add(to, item)
        updateDeck(deck.copy(slides = slides), activeIndex = to)
    }

    fun addElement(kind: SlideElementKind) {
        val state = _uiState.value
        val deck = state.deck ?: return
        val idx = state.activeSlideIndex
        val slide = deck.slides.getOrNull(idx) ?: return
        val element = when (kind) {
            SlideElementKind.TEXT_BOX -> SlideElementModel(
                kind = SlideElementKind.TEXT_BOX,
                xRatio = 0.12f, yRatio = 0.40f, wRatio = 0.76f, hRatio = 0.20f,
                text = "New Text Block", fontSizeSp = 18f
            )
            SlideElementKind.RECTANGLE -> SlideElementModel(
                kind = SlideElementKind.RECTANGLE,
                xRatio = 0.25f, yRatio = 0.35f, wRatio = 0.25f, hRatio = 0.25f,
                text = "Box", fontSizeSp = 14f, fillColorHex = deck.theme.accentHex
            )
            SlideElementKind.CIRCLE -> SlideElementModel(
                kind = SlideElementKind.CIRCLE,
                xRatio = 0.55f, yRatio = 0.35f, wRatio = 0.20f, hRatio = 0.32f,
                text = "", fillColorHex = deck.theme.accentHex
            )
            SlideElementKind.LINE -> SlideElementModel(
                kind = SlideElementKind.LINE,
                xRatio = 0.10f, yRatio = 0.50f, wRatio = 0.80f, hRatio = 0.04f,
                fillColorHex = deck.theme.accentHex
            )
        }
        val slides = deck.slides.toMutableList().apply {
            set(idx, slide.copy(elements = slide.elements + element))
        }
        updateDeck(deck.copy(slides = slides), selectedElemId = element.id)
    }

    fun updateSelectedElement(transform: (SlideElementModel) -> SlideElementModel) {
        val state = _uiState.value
        val deck = state.deck ?: return
        val elemId = state.selectedElementId ?: return
        val idx = state.activeSlideIndex
        val slide = deck.slides.getOrNull(idx) ?: return
        val updatedElements = slide.elements.map { if (it.id == elemId) transform(it) else it }
        val slides = deck.slides.toMutableList().apply { set(idx, slide.copy(elements = updatedElements)) }
        updateDeck(deck.copy(slides = slides))
    }

    fun deleteSelectedElement() {
        val state = _uiState.value
        val deck = state.deck ?: return
        val elemId = state.selectedElementId ?: return
        val idx = state.activeSlideIndex
        val slide = deck.slides.getOrNull(idx) ?: return
        val remaining = slide.elements.filterNot { it.id == elemId }
        val slides = deck.slides.toMutableList().apply { set(idx, slide.copy(elements = remaining)) }
        updateDeck(deck.copy(slides = slides), selectedElemId = remaining.firstOrNull()?.id)
    }

    fun setTheme(theme: SlideDeckTheme) {
        val deck = _uiState.value.deck ?: return
        updateDeck(deck.copy(theme = theme))
    }

    fun setLayout(layout: SlideLayoutPreset) {
        val state = _uiState.value
        val deck = state.deck ?: return
        val idx = state.activeSlideIndex
        val slide = deck.slides.getOrNull(idx) ?: return
        val updated = slide.copy(layout = layout, elements = defaultElementsForLayout(layout))
        val slides = deck.slides.toMutableList().apply { set(idx, updated) }
        updateDeck(deck.copy(slides = slides), selectedElemId = updated.elements.firstOrNull()?.id)
    }

    fun setTransition(transition: SlideTransitionType) {
        val state = _uiState.value
        val deck = state.deck ?: return
        val idx = state.activeSlideIndex
        val slide = deck.slides.getOrNull(idx) ?: return
        val slides = deck.slides.toMutableList().apply { set(idx, slide.copy(transition = transition)) }
        updateDeck(deck.copy(slides = slides))
    }

    fun updateSpeakerNotes(notes: String) {
        val state = _uiState.value
        val deck = state.deck ?: return
        val idx = state.activeSlideIndex
        val slide = deck.slides.getOrNull(idx) ?: return
        val slides = deck.slides.toMutableList().apply { set(idx, slide.copy(speakerNotes = notes)) }
        updateDeck(deck.copy(slides = slides))
    }

    fun toggleNotesPanel() {
        _uiState.update { it.copy(showNotes = !it.showNotes) }
    }

    fun startPresentation() {
        _uiState.update { it.copy(isPresenting = true, presenterSlideIndex = it.activeSlideIndex) }
    }

    fun stopPresentation() {
        _uiState.update { it.copy(isPresenting = false) }
    }

    fun stepPresenterSlide(delta: Int) {
        val deck = _uiState.value.deck ?: return
        val next = (_uiState.value.presenterSlideIndex + delta).coerceIn(0, deck.slides.lastIndex)
        _uiState.update { it.copy(presenterSlideIndex = next) }
    }

    private fun updateDeck(
        deck: MonoPresentation,
        activeIndex: Int = _uiState.value.activeSlideIndex,
        selectedElemId: String? = _uiState.value.selectedElementId
    ) {
        _uiState.update {
            it.copy(
                deck = deck,
                activeSlideIndex = activeIndex.coerceIn(0, deck.slides.lastIndex),
                selectedElementId = selectedElemId,
                saveLabel = "Modified"
            )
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
            repository.savePresentation(deck)
            _uiState.update { it.copy(saveLabel = "Saved locally") }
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
            return SlidesViewModel(docId, repository) as T
        }
    }
}
