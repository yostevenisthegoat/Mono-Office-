package com.example.monooffice.features.slides

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CropSquare
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.HorizontalRule
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import com.example.monooffice.core.designsystem.MonoCollapsibleRibbon
import com.example.monooffice.core.designsystem.MonoToolbarToggle
import com.example.monooffice.engines.monoslide.MonoPresentation
import com.example.monooffice.engines.monoslide.MonoSlide
import com.example.monooffice.engines.monoslide.SlideDeckTheme
import com.example.monooffice.engines.monoslide.SlideElementKind
import com.example.monooffice.engines.monoslide.SlideElementModel
import com.example.monooffice.engines.monoslide.SlideLayoutPreset
import com.example.monooffice.engines.monoslide.SlideMasterConfig
import com.example.monooffice.engines.monoslide.SlideTransitionType
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.roundToInt

@Composable
fun SlidesScreen(
    viewModel: SlidesViewModel,
    onNavigateBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = LocalMonoColors.current
    val context = LocalContext.current
    val deck = state.deck

    var showMasterDialog by remember { mutableStateOf(false) }
    var showSorterDialog by remember { mutableStateOf(false) }
    var showPdfExportDialog by remember { mutableStateOf(false) }
    var includeNotesInPdf by remember { mutableStateOf(true) }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.insertImageFromUri(context, uri)
    }

    val pdfExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) viewModel.exportDeckToPdf(context, uri, includeNotesInPdf)
    }

    if (state.isPresenting && deck != null) {
        BackHandler { viewModel.stopPresentation() }
        PresenterModeScreen(
            deck = deck,
            slideIndex = state.presenterSlideIndex,
            onStep = { delta, slideSec ->
                viewModel.updateSlideDuration(state.presenterSlideIndex, slideSec)
                viewModel.stepPresenterSlide(delta)
            },
            onExit = { slideSec ->
                viewModel.updateSlideDuration(state.presenterSlideIndex, slideSec)
                viewModel.stopPresentation()
            }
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
                IconButton(onClick = { showPdfExportDialog = true }) {
                    Icon(Icons.Outlined.FileDownload, contentDescription = "Export PDF", tint = colors.primaryText)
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

        // Collapsible Ribbon Tabs
        if (deck != null && activeSlide != null) {
            MonoCollapsibleRibbon(
                tabs = SlidesRibbonTab.entries,
                activeTab = state.activeTab,
                tabLabel = { it.label },
                accentColor = colors.slidesAccent,
                expanded = state.ribbonExpanded,
                onToggleExpanded = { viewModel.toggleRibbonExpanded() },
                onSelectTab = { viewModel.selectTab(it) }
            ) { tab ->
                when (tab) {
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
                            onClick = {
                                imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            leadingIcon = { Icon(Icons.Outlined.Image, null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Image") }
                        )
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
                        FilterChip(
                            selected = deck.master.headerBadge.isNotBlank() || deck.master.footerText.isNotBlank(),
                            onClick = { showMasterDialog = true },
                            label = { Text("Slide Master") }
                        )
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
                            selected = false,
                            onClick = { showSorterDialog = true },
                            leadingIcon = { Icon(Icons.Outlined.GridView, null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Slide Sorter") }
                        )
                        FilterChip(
                            selected = state.showNotes,
                            onClick = { viewModel.toggleNotesPanel() },
                            label = { Text("Speaker Notes") }
                        )
                        FilterChip(
                            selected = activeSlide.isHidden,
                            onClick = { viewModel.toggleSlideHidden(state.activeSlideIndex) },
                            label = { Text(if (activeSlide.isHidden) "Hidden: ON" else "Hide Slide") }
                        )
                    }
                }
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
                                master = deck.master,
                                slideNumber = state.activeSlideIndex + 1,
                                totalSlides = deck.slides.size,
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
                            master = deck.master,
                            slideNumber = state.activeSlideIndex + 1,
                            totalSlides = deck.slides.size,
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

    if (showMasterDialog && deck != null) {
        var headerBadge by remember { mutableStateOf(deck.master.headerBadge) }
        var footerText by remember { mutableStateOf(deck.master.footerText) }
        var showNum by remember { mutableStateOf(deck.master.showSlideNumber) }
        AlertDialog(
            onDismissRequest = { showMasterDialog = false },
            title = { Text("Slide Master Settings") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = headerBadge,
                        onValueChange = { headerBadge = it },
                        label = { Text("Header / Brand Badge") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = footerText,
                        onValueChange = { footerText = it },
                        label = { Text("Footer text across all slides") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = showNum, onCheckedChange = { showNum = it })
                        Text("Show slide numbers")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.updateMaster(SlideMasterConfig(headerBadge, footerText, showNum))
                    showMasterDialog = false
                }) { Text("Apply Master") }
            },
            dismissButton = { TextButton(onClick = { showMasterDialog = false }) { Text("Cancel") } }
        )
    }

    if (showSorterDialog && deck != null) {
        AlertDialog(
            onDismissRequest = { showSorterDialog = false },
            title = { Text("Slide Sorter (${deck.slides.size} slides)") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    deck.slides.forEachIndexed { i, s ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (i == state.activeSlideIndex) colors.accentSubtle else colors.secondaryBackground,
                            border = BorderStroke(1.dp, colors.border),
                            modifier = Modifier.fillMaxWidth().clickable {
                                viewModel.selectSlide(i)
                                showSorterDialog = false
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "${i + 1}. ${s.elements.firstOrNull()?.text?.ifBlank { s.title } ?: s.title}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        buildString {
                                            append(if (s.isHidden) "Hidden" else "Visible")
                                            if (s.durationSeconds > 0) append(" • ${s.durationSeconds}s timed")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.secondaryText
                                    )
                                }
                                IconButton(onClick = { viewModel.toggleSlideHidden(i) }, modifier = Modifier.size(30.dp)) {
                                    Icon(
                                        if (s.isHidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = "Toggle hide",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { if (i > 0) viewModel.reorderSlide(i, i - 1) },
                                    enabled = i > 0,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Outlined.ArrowUpward, "Move up", modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = { if (i < deck.slides.lastIndex) viewModel.reorderSlide(i, i + 1) },
                                    enabled = i < deck.slides.lastIndex,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Outlined.ArrowDownward, "Move down", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSorterDialog = false }) { Text("Done") } }
        )
    }

    if (showPdfExportDialog && deck != null) {
        AlertDialog(
            onDismissRequest = { showPdfExportDialog = false },
            title = { Text("Export Deck to PDF") },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = includeNotesInPdf, onCheckedChange = { includeNotesInPdf = it })
                    Text("Include Speaker Notes handout band")
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showPdfExportDialog = false
                    val base = deck.title.replace(Regex("[^a-zA-Z0-9_-]"), "_")
                    pdfExportLauncher.launch("$base.pdf")
                }) { Text("Export PDF") }
            },
            dismissButton = { TextButton(onClick = { showPdfExportDialog = false }) { Text("Cancel") } }
        )
    }

    state.statusMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissStatus() },
            title = { Text("Mono Slides") },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = { viewModel.dismissStatus() }) { Text("OK") } }
        )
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
            .alpha(if (slide.isHidden) 0.55f else 1f)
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
                text = if (slide.isHidden) "${index + 1} (Hidden)" else "${index + 1}",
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
    master: SlideMasterConfig = SlideMasterConfig(),
    slideNumber: Int = 1,
    totalSlides: Int = 1,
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

            if (master.headerBadge.isNotBlank()) {
                Text(
                    text = master.headerBadge,
                    color = accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.TopStart).padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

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
                        .padding(if (elem.kind == SlideElementKind.IMAGE) 0.dp else 6.dp),
                    contentAlignment = if (elem.kind == SlideElementKind.TEXT_BOX) Alignment.TopStart else Alignment.Center
                ) {
                    if (elem.kind == SlideElementKind.IMAGE) {
                        val bmp = remember(elem.imagePath) {
                            elem.imagePath?.let { p ->
                                val f = File(p)
                                if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
                            }
                        }
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Slide image",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text("Image", color = elemFg, fontSize = 11.sp)
                        }
                    } else if (elem.kind != SlideElementKind.LINE && elem.text.isNotEmpty()) {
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

            if (master.footerText.isNotBlank() || master.showSlideNumber) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(master.footerText, color = fg.copy(alpha = 0.65f), fontSize = 9.5.sp)
                    if (master.showSlideNumber) {
                        Text("$slideNumber / $totalSlides", color = fg.copy(alpha = 0.65f), fontSize = 9.5.sp)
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

        if (element.kind != SlideElementKind.LINE && element.kind != SlideElementKind.IMAGE) {
            OutlinedTextField(
                value = element.text,
                onValueChange = { txt -> onUpdate { it.copy(text = txt) } },
                label = { Text("Content") },
                modifier = Modifier.fillMaxWidth().testTag("slides_element_text_input")
            )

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
    onStep: (Int, Int) -> Unit,
    onExit: (Int) -> Unit
) {
    var elapsedSec by remember { mutableIntStateOf(0) }
    var slideSec by remember(slideIndex) { mutableIntStateOf(0) }
    var laserEnabled by remember { mutableStateOf(false) }
    var laserX by remember { mutableFloatStateOf(0.5f) }
    var laserY by remember { mutableFloatStateOf(0.5f) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            elapsedSec++
            slideSec++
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
                text = "Slide ${slideIndex + 1} / ${deck.slides.size}   •   %02d:%02d (${slideSec}s)".format(mins, secs),
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoCodeFont),
                color = Color(0xFFA0A0A0)
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = laserEnabled,
                    onClick = { laserEnabled = !laserEnabled },
                    label = { Text(if (laserEnabled) "Laser: ON" else "Laser") }
                )
                IconButton(onClick = { onExit(slideSec) }) {
                    Icon(Icons.Outlined.Close, contentDescription = "Exit Presenter Mode", tint = Color(0xFFF5F5F5))
                }
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(laserEnabled) {
                    if (laserEnabled) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            if (size.width > 0 && size.height > 0) {
                                laserX = (change.position.x / size.width).coerceIn(0f, 1f)
                                laserY = (change.position.y / size.height).coerceIn(0f, 1f)
                            }
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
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
                    master = deck.master,
                    slideNumber = idx + 1,
                    totalSlides = deck.slides.size,
                    selectedElementId = null,
                    onSelectElement = {},
                    modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                )
            }
            if (laserEnabled) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset {
                            IntOffset(
                                (laserX * constraints.maxWidth - 10).roundToInt(),
                                (laserY * constraints.maxHeight - 10).roundToInt()
                            )
                        }
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFE11D48).copy(alpha = 0.85f))
                        .border(2.dp, Color.White, CircleShape)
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
                onClick = { onStep(-1, slideSec) },
                enabled = slideIndex > 0,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF242424), contentColor = Color.White)
            ) {
                Icon(Icons.Outlined.ChevronLeft, null)
                Text("Previous")
            }
            Button(
                onClick = { onStep(1, slideSec) },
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
