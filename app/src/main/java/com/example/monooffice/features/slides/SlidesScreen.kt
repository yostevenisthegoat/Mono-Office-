package com.example.monooffice.features.slides

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CropSquare
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.HorizontalRule
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoCodeFont
import com.example.monooffice.core.designsystem.MonoToolbarToggle
import com.example.monooffice.engines.monoslide.MonoPresentation
import com.example.monooffice.engines.monoslide.MonoSlide
import com.example.monooffice.engines.monoslide.SlideDeckTheme
import com.example.monooffice.engines.monoslide.SlideElementKind
import com.example.monooffice.engines.monoslide.SlideElementModel
import com.example.monooffice.engines.monoslide.SlideLayoutPreset
import com.example.monooffice.engines.monoslide.SlideTransitionType
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun SlidesScreen(
    viewModel: SlidesViewModel,
    onNavigateBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = LocalMonoColors.current
    val deck = state.deck

    if (state.isPresenting && deck != null) {
        BackHandler { viewModel.stopPresentation() }
        PresenterModeScreen(
            deck = deck,
            slideIndex = state.presenterSlideIndex,
            onStep = { viewModel.stepPresenterSlide(it) },
            onExit = { viewModel.stopPresentation() }
        )
        return
    }

    val handleExit: () -> Unit = {
        viewModel.saveNow()
        onNavigateBack()
    }
    BackHandler(onBack = handleExit)

    val activeSlide = deck?.slides?.getOrNull(state.activeSlideIndex)
    val selectedElement = activeSlide?.elements?.firstOrNull { it.id == state.selectedElementId }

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
                IconButton(onClick = handleExit, modifier = Modifier.testTag("slides_back_button")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = colors.primaryText)
                }
                Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    Text(
                        text = deck?.title ?: "Loading...",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.primaryText,
                        maxLines = 1
                    )
                    Text(text = state.saveLabel, style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                }
                Button(
                    onClick = { viewModel.startPresentation() },
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.slidesAccent, contentColor = Color.White),
                    modifier = Modifier.testTag("slides_present_button")
                ) {
                    Icon(Icons.Outlined.PlayArrow, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Present")
                }
                IconButton(onClick = { viewModel.saveNow() }) {
                    Icon(Icons.Outlined.Save, contentDescription = "Save", tint = colors.primaryText)
                }
            }
        }

        // Ribbon Tabs
        if (deck != null && activeSlide != null) {
            Column(modifier = Modifier.fillMaxWidth().background(colors.surface)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SlidesRibbonTab.entries.forEach { tab ->
                        val selected = state.activeTab == tab
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) colors.slidesAccent else colors.secondaryText,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (selected) colors.slidesAccent.copy(alpha = 0.14f) else Color.Transparent)
                                .clickable { viewModel.selectTab(tab) }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
                HorizontalDivider(color = colors.border)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    when (state.activeTab) {
                        SlidesRibbonTab.HOME -> {
                            FilterChip(
                                selected = false,
                                onClick = { viewModel.addSlide() },
                                leadingIcon = { Icon(Icons.Outlined.Add, null, modifier = Modifier.size(16.dp)) },
                                label = { Text("New Slide") },
                                modifier = Modifier.testTag("slides_add_slide")
                            )
                            FilterChip(
                                selected = false,
                                onClick = { viewModel.duplicateActiveSlide() },
                                leadingIcon = { Icon(Icons.Outlined.ContentCopy, null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Duplicate") }
                            )
                            FilterChip(
                                selected = false,
                                onClick = { viewModel.deleteActiveSlide() },
                                leadingIcon = { Icon(Icons.Outlined.Delete, null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Delete") }
                            )
                            FilterChip(selected = false, onClick = { viewModel.moveSlide(-1) }, label = { Text("Move Up") })
                            FilterChip(selected = false, onClick = { viewModel.moveSlide(1) }, label = { Text("Move Down") })
                        }
                        SlidesRibbonTab.INSERT -> {
                            FilterChip(
                                selected = false,
                                onClick = { viewModel.addElement(SlideElementKind.TEXT_BOX) },
                                leadingIcon = { Icon(Icons.Outlined.TextFields, null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Text Box") }
                            )
                            FilterChip(
                                selected = false,
                                onClick = { viewModel.addElement(SlideElementKind.RECTANGLE) },
                                leadingIcon = { Icon(Icons.Outlined.CropSquare, null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Rectangle") }
                            )
                            FilterChip(
                                selected = false,
                                onClick = { viewModel.addElement(SlideElementKind.CIRCLE) },
                                leadingIcon = { Icon(Icons.Outlined.Circle, null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Circle") }
                            )
                            FilterChip(
                                selected = false,
                                onClick = { viewModel.addElement(SlideElementKind.LINE) },
                                leadingIcon = { Icon(Icons.Outlined.HorizontalRule, null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Line") }
                            )
                        }
                        SlidesRibbonTab.DESIGN -> {
                            SlideDeckTheme.entries.forEach { t ->
                                FilterChip(
                                    selected = deck.theme == t,
                                    onClick = { viewModel.setTheme(t) },
                                    label = { Text(t.label) }
                                )
                            }
                            SlideLayoutPreset.entries.forEach { l ->
                                FilterChip(
                                    selected = activeSlide.layout == l,
                                    onClick = { viewModel.setLayout(l) },
                                    label = { Text(l.label) }
                                )
                            }
                        }
                        SlidesRibbonTab.TRANSITIONS -> {
                            SlideTransitionType.entries.forEach { tr ->
                                FilterChip(
                                    selected = activeSlide.transition == tr,
                                    onClick = { viewModel.setTransition(tr) },
                                    label = { Text(tr.label) }
                                )
                            }
                        }
                        SlidesRibbonTab.VIEW -> {
                            FilterChip(
                                selected = state.showNotes,
                                onClick = { viewModel.toggleNotesPanel() },
                                label = { Text("Speaker Notes") }
                            )
                        }
                    }
                }
                HorizontalDivider(color = colors.border)
            }

            // Adaptive Workspace: Tablet Multi-Pane vs Phone Stacked
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val isWide = maxWidth >= 700.dp
                if (isWide) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        // Left Slide Thumbnails
                        LazyColumn(
                            modifier = Modifier
                                .width(170.dp)
                                .fillMaxHeight()
                                .background(colors.secondaryBackground)
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(deck.slides) { idx, slide ->
                                SlideThumbnailCard(
                                    index = idx,
                                    slide = slide,
                                    theme = deck.theme,
                                    selected = idx == state.activeSlideIndex,
                                    onClick = { viewModel.selectSlide(idx) }
                                )
                            }
                        }

                        // Central Slide Canvas
                        Column(
                            modifier = Modifier.weight(1f).fillMaxHeight().padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            SlideStageCanvas(
                                slide = activeSlide,
                                theme = deck.theme,
                                selectedElementId = state.selectedElementId,
                                onSelectElement = { viewModel.selectElement(it) },
                                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                            )
                            if (state.showNotes) {
                                Spacer(Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = activeSlide.speakerNotes,
                                    onValueChange = { viewModel.updateSpeakerNotes(it) },
                                    label = { Text("Speaker Notes") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        // Right Properties Panel
                        Surface(
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.border),
                            modifier = Modifier.width(240.dp).fillMaxHeight()
                        ) {
                            ElementPropertiesEditor(
                                element = selectedElement,
                                onUpdate = { viewModel.updateSelectedElement(it) },
                                onDelete = { viewModel.deleteSelectedElement() }
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(deck.slides) { idx, slide ->
                                Box(modifier = Modifier.width(120.dp)) {
                                    SlideThumbnailCard(
                                        index = idx,
                                        slide = slide,
                                        theme = deck.theme,
                                        selected = idx == state.activeSlideIndex,
                                        onClick = { viewModel.selectSlide(idx) }
                                    )
                                }
                            }
                        }

                        SlideStageCanvas(
                            slide = activeSlide,
                            theme = deck.theme,
                            selectedElementId = state.selectedElementId,
                            onSelectElement = { viewModel.selectElement(it) },
                            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                        )

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            ElementPropertiesEditor(
                                element = selectedElement,
                                onUpdate = { viewModel.updateSelectedElement(it) },
                                onDelete = { viewModel.deleteSelectedElement() }
                            )
                        }

                        if (state.showNotes) {
                            OutlinedTextField(
                                value = activeSlide.speakerNotes,
                                onValueChange = { viewModel.updateSpeakerNotes(it) },
                                label = { Text("Speaker Notes") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SlideThumbnailCard(
    index: Int,
    slide: MonoSlide,
    theme: SlideDeckTheme,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalMonoColors.current
    val bg = parseSlideHex(theme.bgHex)
    val fg = parseSlideHex(theme.textHex)

    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bg,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) colors.slidesAccent else colors.border),
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(8.dp)) {
            Text(
                text = slide.elements.firstOrNull()?.text?.ifBlank { "Slide ${index + 1}" } ?: "Slide ${index + 1}",
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${index + 1}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoCodeFont),
                color = fg.copy(alpha = 0.6f),
                modifier = Modifier.align(Alignment.BottomEnd)
            )
        }
    }
}

@Composable
private fun SlideStageCanvas(
    slide: MonoSlide,
    theme: SlideDeckTheme,
    selectedElementId: String?,
    onSelectElement: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = parseSlideHex(theme.bgHex)
    val fg = parseSlideHex(theme.textHex)
    val accent = parseSlideHex(theme.accentHex)

    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier.clickable { onSelectElement(null) }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val wPx = constraints.maxWidth.toFloat()
            val hPx = constraints.maxHeight.toFloat()
            val wDp = maxWidth
            val hDp = maxHeight

            slide.elements.forEach { elem ->
                val isSelected = elem.id == selectedElementId
                val elemFill = elem.fillColorHex?.let { parseSlideHex(it) } ?: Color.Transparent
                val elemFg = elem.textColorHex?.let { parseSlideHex(it) } ?: fg
                val scale = (wDp.value / 560f).coerceIn(0.45f, 1.4f)

                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset((elem.xRatio * wPx).roundToInt(), (elem.yRatio * hPx).roundToInt())
                        }
                        .width(wDp * elem.wRatio)
                        .height(hDp * elem.hRatio)
                        .clip(if (elem.kind == SlideElementKind.CIRCLE) CircleShape else RoundedCornerShape(4.dp))
                        .background(elemFill)
                        .border(
                            width = if (isSelected) 2.dp else 0.dp,
                            color = if (isSelected) accent else Color.Transparent,
                            shape = if (elem.kind == SlideElementKind.CIRCLE) CircleShape else RoundedCornerShape(4.dp)
                        )
                        .clickable { onSelectElement(elem.id) }
                        .padding(6.dp),
                    contentAlignment = if (elem.kind == SlideElementKind.TEXT_BOX) Alignment.TopStart else Alignment.Center
                ) {
                    if (elem.kind != SlideElementKind.LINE && elem.text.isNotEmpty()) {
                        Text(
                            text = elem.text,
                            color = elemFg,
                            fontSize = (elem.fontSizeSp * scale).sp,
                            fontWeight = if (elem.bold) FontWeight.Bold else FontWeight.Normal,
                            fontStyle = if (elem.italic) FontStyle.Italic else FontStyle.Normal,
                            lineHeight = (elem.fontSizeSp * 1.25f * scale).sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ElementPropertiesEditor(
    element: SlideElementModel?,
    onUpdate: ((SlideElementModel) -> SlideElementModel) -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalMonoColors.current
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("PROPERTIES", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
        if (element == null) {
            Text(
                text = "Tap an element on the slide canvas to edit text, size, position, or styling.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText
            )
            return
        }

        if (element.kind != SlideElementKind.LINE) {
            OutlinedTextField(
                value = element.text,
                onValueChange = { txt -> onUpdate { it.copy(text = txt) } },
                label = { Text("Content") },
                modifier = Modifier.fillMaxWidth().testTag("slides_element_text_input")
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            MonoToolbarToggle(
                icon = Icons.Outlined.FormatBold,
                label = "Bold",
                selected = element.bold,
                onClick = { onUpdate { it.copy(bold = !it.bold) } }
            )
            FilterChip(
                selected = false,
                onClick = { onUpdate { it.copy(fontSizeSp = (it.fontSizeSp - 2f).coerceAtLeast(10f)) } },
                label = { Text("A-") }
            )
            FilterChip(
                selected = false,
                onClick = { onUpdate { it.copy(fontSizeSp = (it.fontSizeSp + 2f).coerceAtMost(48f)) } },
                label = { Text("A+") }
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
                selected = false,
                onClick = { onUpdate { it.copy(yRatio = (it.yRatio - 0.05f).coerceAtLeast(0f)) } },
                label = { Text("↑ Up") }
            )
            FilterChip(
                selected = false,
                onClick = { onUpdate { it.copy(yRatio = (it.yRatio + 0.05f).coerceAtMost(0.9f)) } },
                label = { Text("↓ Down") }
            )
            FilterChip(
                selected = false,
                onClick = onDelete,
                leadingIcon = { Icon(Icons.Outlined.Delete, null, modifier = Modifier.size(16.dp)) },
                label = { Text("Remove") }
            )
        }
    }
}

@Composable
private fun PresenterModeScreen(
    deck: MonoPresentation,
    slideIndex: Int,
    onStep: (Int) -> Unit,
    onExit: () -> Unit
) {
    var elapsedSec by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            elapsedSec++
        }
    }
    val slide = deck.slides.getOrElse(slideIndex) { deck.slides.first() }
    val mins = elapsedSec / 60
    val secs = elapsedSec % 60

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0A))
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Slide ${slideIndex + 1} / ${deck.slides.size}   •   %02d:%02d".format(mins, secs),
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoCodeFont),
                color = Color(0xFFA0A0A0)
            )
            IconButton(onClick = onExit) {
                Icon(Icons.Outlined.Close, contentDescription = "Exit Presenter Mode", tint = Color(0xFFF5F5F5))
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            AnimatedContent(
                targetState = slideIndex,
                transitionSpec = {
                    when (slide.transition) {
                        SlideTransitionType.NONE -> fadeIn() togetherWith fadeOut()
                        SlideTransitionType.FADE -> fadeIn() togetherWith fadeOut()
                        SlideTransitionType.PUSH -> slideInHorizontally { it / 2 } + fadeIn() togetherWith
                            slideOutHorizontally { -it / 2 } + fadeOut()
                    }
                },
                label = "presenter_transition"
            ) { idx ->
                val current = deck.slides[idx]
                SlideStageCanvas(
                    slide = current,
                    theme = deck.theme,
                    selectedElementId = null,
                    onSelectElement = {},
                    modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                )
            }
        }

        if (slide.speakerNotes.isNotBlank()) {
            Text(
                text = "Notes: ${slide.speakerNotes}",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFA0A0A0),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(vertical = 6.dp)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { onStep(-1) },
                enabled = slideIndex > 0,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF242424), contentColor = Color.White)
            ) {
                Icon(Icons.Outlined.ChevronLeft, null)
                Text("Previous")
            }
            Button(
                onClick = { onStep(1) },
                enabled = slideIndex < deck.slides.lastIndex,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF242424), contentColor = Color.White)
            ) {
                Text("Next")
                Icon(Icons.Outlined.ChevronRight, null)
            }
        }
    }
}

private fun parseSlideHex(hex: String): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color.White)
