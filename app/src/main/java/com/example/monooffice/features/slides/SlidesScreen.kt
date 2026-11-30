package com.example.monooffice.features.slides

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoCodeFont
import com.example.monooffice.core.designsystem.MonoCollapsibleRibbon
import com.example.monooffice.core.designsystem.MonoToolbarToggle
import com.example.monooffice.engines.monoslide.MonoSlide
import com.example.monooffice.engines.monoslide.SlideAnimationType
import com.example.monooffice.engines.monoslide.SlideDeckTheme
import com.example.monooffice.engines.monoslide.SlideElementKind
import com.example.monooffice.engines.monoslide.SlideElementModel
import com.example.monooffice.engines.monoslide.SlideLayoutPreset
import com.example.monooffice.engines.monoslide.SlideMasterConfig
import com.example.monooffice.engines.monoslide.SlideSizePreset
import com.example.monooffice.engines.monoslide.SlideTransitionType
import java.io.File
import java.util.UUID
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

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
    var showCustomShowDialog by remember { mutableStateOf(false) }
    var showReviewDialog by remember { mutableStateOf(false) }
    var showMacroDialog by remember { mutableStateOf(false) }
    var exportMenuOpen by remember { mutableStateOf(false) }
    var pendingExportFormat by remember { mutableStateOf("pdf") }
    var pendingCameraPath by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.insertMediaFromUri(context, uri, SlideElementKind.IMAGE)
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.insertMediaFromUri(context, uri, SlideElementKind.VIDEO)
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val p = pendingCameraPath
        if (ok && p != null) viewModel.insertMediaFile(p, SlideElementKind.IMAGE)
    }
    val micPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.toggleNarrationRecording(context)
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val file = File(File(context.filesDir, "mono_media").apply { mkdirs() }, "cam_${UUID.randomUUID()}.jpg")
            pendingCameraPath = file.absolutePath
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            cameraLauncher.launch(uri)
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        if (uri != null) viewModel.exportDeck(context, uri, pendingExportFormat, includeNotes = true)
    }

    if (state.isPasswordLocked && deck != null) {
        var pwd by remember { mutableStateOf("") }
        var err by remember { mutableStateOf(false) }
        Box(modifier = Modifier.fillMaxSize().background(colors.background), contentAlignment = Alignment.Center) {
            Surface(shape = RoundedCornerShape(12.dp), color = colors.surface, border = BorderStroke(1.dp, colors.border), modifier = Modifier.padding(24.dp).width(340.dp)) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.Lock, null, tint = colors.slidesAccent, modifier = Modifier.size(36.dp))
                    Text("Presentation Protected", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(value = pwd, onValueChange = { pwd = it; err = false }, label = { Text("Password") }, singleLine = true, isError = err, modifier = Modifier.fillMaxWidth())
                    if (err) Text("Incorrect password", color = colors.danger, style = MaterialTheme.typography.labelSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = onNavigateBack) { Text("Back") }
                        Button(onClick = { if (!viewModel.unlockDeck(pwd)) err = true }) { Text("Unlock") }
                    }
                }
            }
        }
        return
    }

    if (state.isPresenting && deck != null) {
        BackHandler { viewModel.stopPresentation() }
        PresenterModeView(
            deck = deck,
            slideIds = state.presenterSlideIds,
            slideIndex = state.presenterSlideIndex,
            onStep = { delta, sec -> viewModel.updateSlideDuration(state.presenterSlideIndex, sec); viewModel.stepPresenterSlide(delta) },
            onJumpSlideNumber = { viewModel.jumpPresenterToSlideNumber(it) },
            onExit = { sec -> viewModel.updateSlideDuration(state.presenterSlideIndex, sec); viewModel.stopPresentation() },
            slideRenderer = { slide, num, total, onElemTap ->
                SlideStageCanvas(
                    slide = slide, theme = deck.theme, master = deck.master, sizePreset = deck.slideSize,
                    slideNumber = num, totalSlides = total, selectedElementId = null, showGrid = false,
                    onSelectElement = onElemTap, onDragElement = { _, _ -> },
                    modifier = Modifier.fillMaxSize()
                )
            }
        )
        return
    }

    val handleExit: () -> Unit = { viewModel.saveNow(); onNavigateBack() }
    BackHandler(onBack = handleExit)

    val activeSlide = deck?.slides?.getOrNull(state.activeSlideIndex)
    val selectedElement = activeSlide?.elements?.firstOrNull { it.id == state.selectedElementId }

    Column(modifier = Modifier.fillMaxSize().background(colors.background).imePadding()) {
        // Top Toolbar
        Surface(color = colors.secondaryBackground, border = BorderStroke(1.dp, colors.border)) {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = handleExit, modifier = Modifier.testTag("slides_back_button")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = colors.primaryText)
                }
                Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    Text(deck?.title ?: "Loading...", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = colors.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(state.saveLabel, style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                }
                IconButton(onClick = { viewModel.undo() }, enabled = state.canUndo) {
                    Icon(Icons.AutoMirrored.Outlined.Undo, "Undo", tint = if (state.canUndo) colors.primaryText else colors.disabledText)
                }
                IconButton(onClick = { viewModel.redo() }, enabled = state.canRedo) {
                    Icon(Icons.AutoMirrored.Outlined.Redo, "Redo", tint = if (state.canRedo) colors.primaryText else colors.disabledText)
                }
                IconButton(onClick = { viewModel.printDeck(context) }) {
                    Icon(Icons.Outlined.Print, "Print", tint = colors.primaryText)
                }
                Box {
                    IconButton(onClick = { exportMenuOpen = true }) {
                        Icon(Icons.Outlined.FileDownload, "Export", tint = colors.primaryText)
                    }
                    DropdownMenu(expanded = exportMenuOpen, onDismissRequest = { exportMenuOpen = false }) {
                        val base = (deck?.title ?: "Deck").replace(Regex("[^a-zA-Z0-9_-]"), "_")
                        DropdownMenuItem(text = { Text("Export PDF (.pdf)") }, onClick = { exportMenuOpen = false; pendingExportFormat = "pdf"; exportLauncher.launch("$base.pdf") })
                        DropdownMenuItem(text = { Text("Export Slides PNG (.zip)") }, onClick = { exportMenuOpen = false; pendingExportFormat = "png"; exportLauncher.launch("${base}_slides.zip") })
                        DropdownMenuItem(text = { Text("Export Video (.mp4)") }, onClick = { exportMenuOpen = false; pendingExportFormat = "mp4"; exportLauncher.launch("$base.mp4") })
                    }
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
                    Icon(Icons.Outlined.Save, "Save", tint = colors.primaryText)
                }
            }
        }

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
                        FilterChip(selected = false, onClick = { viewModel.addSlide() }, leadingIcon = { Icon(Icons.Outlined.Add, null, modifier = Modifier.size(16.dp)) }, label = { Text("New Slide") }, modifier = Modifier.testTag("slides_add_slide"))
                        FilterChip(selected = false, onClick = { viewModel.duplicateActiveSlide() }, leadingIcon = { Icon(Icons.Outlined.ContentCopy, null, modifier = Modifier.size(16.dp)) }, label = { Text("Duplicate") })
                        FilterChip(selected = false, onClick = { viewModel.deleteActiveSlide() }, leadingIcon = { Icon(Icons.Outlined.Delete, null, modifier = Modifier.size(16.dp)) }, label = { Text("Delete") })
                        FilterChip(selected = false, onClick = { viewModel.alignSelectedElement("LEFT") }, label = { Text("Align L") })
                        FilterChip(selected = false, onClick = { viewModel.alignSelectedElement("CENTER") }, label = { Text("Center") })
                        FilterChip(selected = false, onClick = { viewModel.alignSelectedElement("RIGHT") }, label = { Text("Align R") })
                        FilterChip(selected = false, onClick = { viewModel.bringForwardOrBack(true) }, label = { Text("Front") })
                        FilterChip(selected = false, onClick = { viewModel.bringForwardOrBack(false) }, label = { Text("Back") })
                    }
                    SlidesRibbonTab.INSERT -> {
                        FilterChip(selected = false, onClick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, leadingIcon = { Icon(Icons.Outlined.Image, null, modifier = Modifier.size(16.dp)) }, label = { Text("Image") })
                        FilterChip(selected = false, onClick = {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                                val file = File(File(context.filesDir, "mono_media").apply { mkdirs() }, "cam_${UUID.randomUUID()}.jpg")
                                pendingCameraPath = file.absolutePath
                                cameraLauncher.launch(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file))
                            } else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }, leadingIcon = { Icon(Icons.Outlined.CameraAlt, null, modifier = Modifier.size(16.dp)) }, label = { Text("Camera") })
                        FilterChip(selected = false, onClick = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }, label = { Text("Video") })
                        listOf(
                            SlideElementKind.TEXT_BOX, SlideElementKind.WORDART, SlideElementKind.RECTANGLE,
                            SlideElementKind.CIRCLE, SlideElementKind.ARROW, SlideElementKind.STAR,
                            SlideElementKind.CALLOUT, SlideElementKind.LINE, SlideElementKind.ICON,
                            SlideElementKind.TABLE, SlideElementKind.CHART, SlideElementKind.SMARTART,
                            SlideElementKind.EQUATION, SlideElementKind.HYPERLINK, SlideElementKind.MODEL_3D
                        ).forEach { k ->
                            FilterChip(selected = false, onClick = { viewModel.addElement(k) }, label = { Text(k.label) })
                        }
                    }
                    SlidesRibbonTab.DESIGN -> {
                        FilterChip(selected = deck.master.headerBadge.isNotBlank() || deck.master.footerText.isNotBlank(), onClick = { showMasterDialog = true }, label = { Text("Slide Master") })
                        SlideSizePreset.entries.forEach { sz ->
                            FilterChip(selected = deck.slideSize == sz, onClick = { viewModel.setSlideSize(sz) }, label = { Text(sz.label) })
                        }
                        SlideDeckTheme.entries.forEach { t ->
                            FilterChip(selected = deck.theme == t, onClick = { viewModel.setTheme(t) }, label = { Text(t.label) })
                        }
                        FilterChip(selected = activeSlide.backgroundColorHex != null, onClick = {
                            val nextBg = if (activeSlide.backgroundColorHex == null) "#1E293B" else null
                            val nextGrad = if (nextBg != null) "#0F172A" else null
                            viewModel.setSlideBackground(nextBg, nextGrad)
                        }, label = { Text("Gradient Bg") })
                        SlideLayoutPreset.entries.forEach { l ->
                            FilterChip(selected = activeSlide.layout == l, onClick = { viewModel.setLayout(l) }, label = { Text(l.label) })
                        }
                    }
                    SlidesRibbonTab.TRANSITIONS -> {
                        SlideTransitionType.entries.forEach { tr ->
                            FilterChip(selected = activeSlide.transition == tr, onClick = { viewModel.setTransition(tr) }, label = { Text(tr.label) })
                        }
                        FilterChip(selected = activeSlide.transitionSound, onClick = { viewModel.setTransition(activeSlide.transition, sound = !activeSlide.transitionSound) }, label = { Text("Chime: ${if (activeSlide.transitionSound) "ON" else "OFF"}") })
                        FilterChip(selected = activeSlide.autoAdvanceSec > 0, onClick = {
                            val nextSec = if (activeSlide.autoAdvanceSec == 0) 5 else 0
                            viewModel.setTransition(activeSlide.transition, autoSec = nextSec)
                        }, label = { Text("Auto: ${activeSlide.autoAdvanceSec}s") })
                    }
                    SlidesRibbonTab.ANIMATIONS -> {
                        SlideAnimationType.entries.forEach { anim ->
                            FilterChip(selected = selectedElement?.animation == anim, onClick = { viewModel.setAnimation(anim) }, label = { Text(anim.label) })
                        }
                    }
                    SlidesRibbonTab.SLIDESHOW -> {
                        FilterChip(selected = false, onClick = { viewModel.startPresentation() }, label = { Text("From Current") })
                        FilterChip(selected = false, onClick = { showCustomShowDialog = true }, label = { Text("Custom Shows") })
                        FilterChip(selected = state.isRecordingNarration, onClick = {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                viewModel.toggleNarrationRecording(context)
                            } else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }, leadingIcon = { Icon(Icons.Outlined.Mic, null, modifier = Modifier.size(16.dp)) }, label = { Text(if (state.isRecordingNarration) "Stop Narration" else "Record Narration") })
                    }
                    SlidesRibbonTab.REVIEW -> {
                        FilterChip(selected = false, onClick = { viewModel.runProofing(); showReviewDialog = true }, label = { Text("Spellcheck") })
                        FilterChip(selected = false, onClick = { viewModel.runAccessibilityCheck(); showReviewDialog = true }, label = { Text("Accessibility") })
                        FilterChip(selected = false, onClick = { showReviewDialog = true }, label = { Text("Compare / Lock") })
                        FilterChip(selected = state.isRecordingMacro, onClick = { showMacroDialog = true }, label = { Text("Macros") })
                    }
                    SlidesRibbonTab.VIEW -> {
                        FilterChip(selected = false, onClick = { showSorterDialog = true }, leadingIcon = { Icon(Icons.Outlined.GridView, null, modifier = Modifier.size(16.dp)) }, label = { Text("Slide Sorter") })
                        FilterChip(selected = state.showNotes, onClick = { viewModel.toggleNotesPanel() }, label = { Text("Speaker Notes") })
                        FilterChip(selected = state.showGridGuides, onClick = { viewModel.toggleGridGuides() }, label = { Text("Grid Guides") })
                        FilterChip(selected = activeSlide.isHidden, onClick = { viewModel.toggleSlideHidden(state.activeSlideIndex) }, label = { Text(if (activeSlide.isHidden) "Hidden: ON" else "Hide Slide") })
                    }
                }
            }

            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val isWide = maxWidth >= 700.dp
                if (isWide) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(modifier = Modifier.width(170.dp).fillMaxHeight().background(colors.secondaryBackground).padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(deck.slides) { idx, slide ->
                                SlideThumbnailCard(idx, slide, deck.theme, deck.slideSize, idx == state.activeSlideIndex) { viewModel.selectSlide(idx) }
                            }
                        }
                        Column(modifier = Modifier.weight(1f).fillMaxHeight().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            SlideStageCanvas(
                                slide = activeSlide, theme = deck.theme, master = deck.master, sizePreset = deck.slideSize,
                                slideNumber = state.activeSlideIndex + 1, totalSlides = deck.slides.size,
                                selectedElementId = state.selectedElementId, showGrid = state.showGridGuides,
                                onSelectElement = { viewModel.selectElement(it) },
                                onDragElement = { dx, dy -> viewModel.moveSelectedElementByDelta(dx, dy) },
                                modifier = Modifier.fillMaxWidth().aspectRatio(deck.slideSize.aspectRatio)
                            )
                            if (state.showNotes) {
                                Spacer(Modifier.height(10.dp))
                                OutlinedTextField(value = activeSlide.speakerNotes, onValueChange = { viewModel.updateSpeakerNotes(it) }, label = { Text("Speaker Notes") }, modifier = Modifier.fillMaxWidth())
                            }
                        }
                        Surface(color = colors.surface, border = BorderStroke(1.dp, colors.border), modifier = Modifier.width(248.dp).fillMaxHeight()) {
                            ElementPropertiesEditor(selectedElement, { viewModel.updateSelectedElement(it) }, { viewModel.deleteSelectedElement() })
                        }
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(deck.slides) { idx, slide ->
                                Box(modifier = Modifier.width(120.dp)) {
                                    SlideThumbnailCard(idx, slide, deck.theme, deck.slideSize, idx == state.activeSlideIndex) { viewModel.selectSlide(idx) }
                                }
                            }
                        }
                        SlideStageCanvas(
                            slide = activeSlide, theme = deck.theme, master = deck.master, sizePreset = deck.slideSize,
                            slideNumber = state.activeSlideIndex + 1, totalSlides = deck.slides.size,
                            selectedElementId = state.selectedElementId, showGrid = state.showGridGuides,
                            onSelectElement = { viewModel.selectElement(it) },
                            onDragElement = { dx, dy -> viewModel.moveSelectedElementByDelta(dx, dy) },
                            modifier = Modifier.fillMaxWidth().aspectRatio(deck.slideSize.aspectRatio)
                        )
                        Surface(shape = RoundedCornerShape(8.dp), color = colors.surface, border = BorderStroke(1.dp, colors.border), modifier = Modifier.fillMaxWidth()) {
                            ElementPropertiesEditor(selectedElement, { viewModel.updateSelectedElement(it) }, { viewModel.deleteSelectedElement() })
                        }
                        if (state.showNotes) {
                            OutlinedTextField(value = activeSlide.speakerNotes, onValueChange = { viewModel.updateSpeakerNotes(it) }, label = { Text("Speaker Notes") }, modifier = Modifier.fillMaxWidth())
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
                    OutlinedTextField(value = headerBadge, onValueChange = { headerBadge = it }, label = { Text("Header / Brand Badge") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = footerText, onValueChange = { footerText = it }, label = { Text("Footer text across all slides") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = showNum, onCheckedChange = { showNum = it }); Text("Show slide numbers") }
                }
            },
            confirmButton = { TextButton(onClick = { viewModel.updateMaster(SlideMasterConfig(headerBadge, footerText, showNum)); showMasterDialog = false }) { Text("Apply Master") } },
            dismissButton = { TextButton(onClick = { showMasterDialog = false }) { Text("Cancel") } }
        )
    }

    if (showSorterDialog && deck != null) {
        AlertDialog(
            onDismissRequest = { showSorterDialog = false },
            title = { Text("Slide Sorter (${deck.slides.size} slides)") },
            text = {
                Column(modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    deck.slides.forEachIndexed { i, s ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (i == state.activeSlideIndex) colors.accentSubtle else colors.secondaryBackground,
                            border = BorderStroke(1.dp, colors.border),
                            modifier = Modifier.fillMaxWidth().clickable { viewModel.selectSlide(i); showSorterDialog = false }
                        ) {
                            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${i + 1}. ${s.elements.firstOrNull()?.text?.ifBlank { s.title } ?: s.title}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${if (s.isHidden) "Hidden" else "Visible"} • ${s.transition.label}", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                                }
                                IconButton(onClick = { viewModel.toggleSlideHidden(i) }, modifier = Modifier.size(30.dp)) {
                                    Icon(if (s.isHidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, "Toggle hide", modifier = Modifier.size(16.dp))
                                }
                                IconButton(onClick = { if (i > 0) viewModel.reorderSlide(i, i - 1) }, enabled = i > 0, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Outlined.ArrowUpward, "Move up", modifier = Modifier.size(16.dp))
                                }
                                IconButton(onClick = { if (i < deck.slides.lastIndex) viewModel.reorderSlide(i, i + 1) }, enabled = i < deck.slides.lastIndex, modifier = Modifier.size(30.dp)) {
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

    if (showCustomShowDialog && deck != null) {
        SlidesCustomShowDialog(deck, { n, ids -> viewModel.createCustomShow(n, ids) }, { viewModel.startPresentation(it) }, { showCustomShowDialog = false })
    }
    if (showReviewDialog && deck != null) {
        SlidesProofingAndReviewDialog(
            report = state.proofingReport, accessibilityIssues = state.accessibilityIssues,
            comparisonDiffs = state.deckComparison, otherDecks = state.otherDecks,
            onApplyFix = { w, r -> viewModel.applySpellingCorrection(w, r) },
            onCompareDeck = { viewModel.compareWithDeck(it) },
            onSetPassword = { viewModel.setDeckPassword(it) },
            onDismiss = { viewModel.clearProofing(); viewModel.dismissAccessibility(); viewModel.dismissComparison(); showReviewDialog = false }
        )
    }
    if (showMacroDialog && deck != null) {
        SlidesMacroDialog(deck.macros, state.isRecordingMacro, state.recordedActions.size, { viewModel.toggleMacroRecording() }, { viewModel.saveRecordedMacro(it) }, { viewModel.runMacro(it) }, { showMacroDialog = false })
    }
    state.statusMessage?.let { msg ->
        AlertDialog(onDismissRequest = { viewModel.dismissStatus() }, title = { Text("MonoSlides") }, text = { Text(msg) }, confirmButton = { TextButton(onClick = { viewModel.dismissStatus() }) { Text("OK") } })
    }
}

@Composable
private fun SlideThumbnailCard(index: Int, slide: MonoSlide, theme: SlideDeckTheme, sizePreset: SlideSizePreset, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalMonoColors.current
    val bg = parseSlideHex(slide.backgroundColorHex ?: theme.bgHex)
    val fg = parseSlideHex(theme.textHex)
    Surface(
        shape = RoundedCornerShape(6.dp), color = bg,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) colors.slidesAccent else colors.border),
        modifier = Modifier.fillMaxWidth().aspectRatio(sizePreset.aspectRatio).alpha(if (slide.isHidden) 0.55f else 1f).clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(8.dp)) {
            Text(slide.elements.firstOrNull()?.text?.ifBlank { "Slide ${index + 1}" } ?: "Slide ${index + 1}", style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(if (slide.isHidden) "${index + 1} (Hidden)" else "${index + 1}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoCodeFont), color = fg.copy(alpha = 0.6f), modifier = Modifier.align(Alignment.BottomEnd))
        }
    }
}

@Composable
private fun SlideStageCanvas(
    slide: MonoSlide,
    theme: SlideDeckTheme,
    master: SlideMasterConfig,
    sizePreset: SlideSizePreset,
    slideNumber: Int,
    totalSlides: Int,
    selectedElementId: String?,
    showGrid: Boolean,
    onSelectElement: (String?) -> Unit,
    onDragElement: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = parseSlideHex(slide.backgroundColorHex ?: theme.bgHex)
    val grad = slide.backgroundGradientHex?.let { parseSlideHex(it) }
    val fg = parseSlideHex(theme.textHex)
    val accent = parseSlideHex(theme.accentHex)

    Surface(shape = RoundedCornerShape(6.dp), color = bg, border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)), modifier = modifier.clickable { onSelectElement(null) }) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .then(if (grad != null) Modifier.background(Brush.linearGradient(listOf(bg, grad))) else Modifier)
        ) {
            val wPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val hPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
            val wDp = maxWidth; val hDp = maxHeight

            if (showGrid) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    for (i in 1..3) {
                        val x = size.width * (i / 4f); val y = size.height * (i / 4f)
                        drawLine(fg.copy(alpha = 0.14f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                        drawLine(fg.copy(alpha = 0.14f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                    }
                }
            }

            if (master.headerBadge.isNotBlank()) {
                Text(master.headerBadge, color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.TopStart).padding(horizontal = 10.dp, vertical = 6.dp))
            }

            slide.elements.sortedBy { it.zOrder }.forEach { elem ->
                val isSelected = elem.id == selectedElementId
                val elemFill = elem.fillColorHex?.let { parseSlideHex(it) } ?: Color.Transparent
                val elemFg = elem.textColorHex?.let { parseSlideHex(it) } ?: fg
                val scale = (wDp.value / 560f).coerceIn(0.45f, 1.4f)

                Box(
                    modifier = Modifier
                        .offset { IntOffset((elem.xRatio * wPx).roundToInt(), (elem.yRatio * hPx).roundToInt()) }
                        .width(wDp * elem.wRatio)
                        .height(hDp * elem.hRatio)
                        .rotate(elem.rotationDeg)
                        .alpha(elem.opacity)
                        .clip(if (elem.kind == SlideElementKind.CIRCLE) CircleShape else RoundedCornerShape(4.dp))
                        .background(if (elem.kind in listOf(SlideElementKind.STAR, SlideElementKind.ARROW, SlideElementKind.MODEL_3D, SlideElementKind.CHART)) Color.Transparent else elemFill)
                        .border(if (isSelected) 2.dp else 0.dp, if (isSelected) accent else Color.Transparent, if (elem.kind == SlideElementKind.CIRCLE) CircleShape else RoundedCornerShape(4.dp))
                        .clickable { onSelectElement(elem.id) }
                        .pointerInput(elem.id, isSelected) {
                            if (isSelected) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    onDragElement(dragAmount.x / wPx, dragAmount.y / hPx)
                                }
                            }
                        }
                        .padding(if (elem.kind == SlideElementKind.IMAGE) 0.dp else 6.dp),
                    contentAlignment = if (elem.kind == SlideElementKind.TEXT_BOX) Alignment.TopStart else Alignment.Center
                ) {
                    when (elem.kind) {
                        SlideElementKind.IMAGE -> {
                            val bmp = remember(elem.imagePath) { elem.imagePath?.let { File(it).takeIf { f -> f.exists() }?.let { f -> BitmapFactory.decodeFile(f.absolutePath) } } }
                            if (bmp != null) Image(bmp.asImageBitmap(), elem.text.ifBlank { "Slide image" }, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            else Text("Image", color = elemFg, fontSize = 11.sp)
                        }
                        SlideElementKind.STAR -> {
                            val starC = elem.fillColorHex?.let { parseSlideHex(it) } ?: accent
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val path = Path(); val cx = size.width / 2f; val cy = size.height / 2f
                                val outer = minOf(size.width, size.height) * 0.48f; val inner = outer * 0.42f
                                for (i in 0 until 10) {
                                    val r = if (i % 2 == 0) outer else inner
                                    val ang = Math.toRadians((i * 36.0) - 90.0)
                                    val px = cx + (r * cos(ang)).toFloat(); val py = cy + (r * sin(ang)).toFloat()
                                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                                }
                                path.close(); drawPath(path, color = starC)
                            }
                        }
                        SlideElementKind.ARROW -> {
                            val arrowC = elem.fillColorHex?.let { parseSlideHex(it) } ?: accent
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val p = Path().apply {
                                    moveTo(0f, size.height * 0.3f); lineTo(size.width * 0.65f, size.height * 0.3f); lineTo(size.width * 0.65f, 0f)
                                    lineTo(size.width, size.height * 0.5f); lineTo(size.width * 0.65f, size.height); lineTo(size.width * 0.65f, size.height * 0.7f)
                                    lineTo(0f, size.height * 0.7f); close()
                                }
                                drawPath(p, color = arrowC)
                            }
                        }
                        SlideElementKind.CHART -> {
                            val bars = elem.chartData.ifEmpty { listOf(35f, 62f, 48f, 88f, 95f) }
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val maxV = (bars.maxOrNull() ?: 100f).coerceAtLeast(1f)
                                val slot = size.width / bars.size
                                bars.forEachIndexed { idx, v ->
                                    val bh = (v / maxV) * size.height * 0.85f
                                    drawRect(accent, Offset(idx * slot + slot * 0.15f, size.height - bh), androidx.compose.ui.geometry.Size(slot * 0.7f, bh))
                                }
                            }
                        }
                        SlideElementKind.MODEL_3D -> {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val s = minOf(size.width, size.height) * 0.45f; val dx = s * 0.35f; val dy = s * 0.35f
                                val cx = size.width / 2f - s * 0.6f; val cy = size.height / 2f - s * 0.4f
                                drawRect(accent, Offset(cx, cy + dy), androidx.compose.ui.geometry.Size(s, s), style = Stroke(2.5f))
                                drawRect(accent, Offset(cx + dx, cy), androidx.compose.ui.geometry.Size(s, s), style = Stroke(2.5f))
                                drawLine(accent, Offset(cx, cy + dy), Offset(cx + dx, cy), strokeWidth = 2.5f)
                                drawLine(accent, Offset(cx + s, cy + dy), Offset(cx + dx + s, cy), strokeWidth = 2.5f)
                                drawLine(accent, Offset(cx, cy + dy + s), Offset(cx + dx, cy + s), strokeWidth = 2.5f)
                                drawLine(accent, Offset(cx + s, cy + dy + s), Offset(cx + dx + s, cy + s), strokeWidth = 2.5f)
                            }
                        }
                        SlideElementKind.TABLE -> {
                            val rows = elem.tableRows.ifEmpty { listOf(listOf("A", "B"), listOf("1", "2")) }
                            Column(modifier = Modifier.fillMaxSize().border(1.dp, fg.copy(alpha = 0.5f))) {
                                rows.forEach { row ->
                                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                        row.forEach { cell ->
                                            Box(modifier = Modifier.weight(1f).fillMaxHeight().border(0.5.dp, fg.copy(alpha = 0.3f)), contentAlignment = Alignment.Center) {
                                                Text(cell, color = elemFg, fontSize = (11f * scale).sp, maxLines = 1)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        else -> if (elem.kind != SlideElementKind.LINE && elem.text.isNotEmpty()) {
                            val txt = when (elem.kind) {
                                SlideElementKind.AUDIO -> "♪ ${elem.text}"
                                SlideElementKind.VIDEO -> "▶ ${elem.text}"
                                else -> elem.text
                            }
                            Text(
                                text = txt, color = elemFg, fontSize = (elem.fontSizeSp * scale).sp,
                                fontWeight = if (elem.bold || elem.kind == SlideElementKind.WORDART) FontWeight.Bold else FontWeight.Normal,
                                fontStyle = if (elem.italic) FontStyle.Italic else FontStyle.Normal,
                                lineHeight = (elem.fontSizeSp * 1.25f * scale).sp
                            )
                        }
                    }
                }
            }

            if (master.footerText.isNotBlank() || master.showSlideNumber) {
                Row(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(master.footerText, color = fg.copy(alpha = 0.65f), fontSize = 9.5.sp)
                    if (master.showSlideNumber) Text("$slideNumber / $totalSlides", color = fg.copy(alpha = 0.65f), fontSize = 9.5.sp)
                }
            }
        }
    }
}

@Composable
private fun ElementPropertiesEditor(element: SlideElementModel?, onUpdate: ((SlideElementModel) -> SlideElementModel) -> Unit, onDelete: () -> Unit) {
    val colors = LocalMonoColors.current
    Column(modifier = Modifier.padding(12.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("OBJECT INSPECTOR", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
        if (element == null) {
            Text("Tap an element to edit or drag it directly on the slide canvas.", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
            return
        }
        if (element.kind != SlideElementKind.LINE && element.kind != SlideElementKind.MODEL_3D) {
            OutlinedTextField(
                value = element.text, onValueChange = { txt -> onUpdate { it.copy(text = txt) } },
                label = { Text(if (element.kind == SlideElementKind.IMAGE) "Alt Text / Caption" else "Content") },
                modifier = Modifier.fillMaxWidth().testTag("slides_element_text_input")
            )
        }
        if (element.kind == SlideElementKind.HYPERLINK) {
            OutlinedTextField(value = element.hyperlinkTarget.orEmpty(), onValueChange = { t -> onUpdate { it.copy(hyperlinkTarget = t) } }, label = { Text("Target Slide #") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            MonoToolbarToggle(Icons.Outlined.FormatBold, "Bold", element.bold, onClick = { onUpdate { it.copy(bold = !it.bold) } })
            FilterChip(selected = false, onClick = { onUpdate { it.copy(fontSizeSp = (it.fontSizeSp - 2f).coerceAtLeast(10f)) } }, label = { Text("A-") })
            FilterChip(selected = false, onClick = { onUpdate { it.copy(fontSizeSp = (it.fontSizeSp + 2f).coerceAtMost(48f)) } }, label = { Text("A+") })
            FilterChip(selected = false, onClick = { onUpdate { it.copy(rotationDeg = (it.rotationDeg + 15f) % 360f) } }, label = { Text("↻ ${element.rotationDeg.toInt()}°") })
            FilterChip(selected = false, onClick = { onUpdate { it.copy(opacity = if (it.opacity <= 0.4f) 1f else it.opacity - 0.3f) } }, label = { Text("α ${(element.opacity * 100).toInt()}%") })
        }
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = false, onClick = { onUpdate { it.copy(wRatio = (it.wRatio + 0.06f).coerceAtMost(0.95f)) } }, label = { Text("W+") })
            FilterChip(selected = false, onClick = { onUpdate { it.copy(wRatio = (it.wRatio - 0.06f).coerceAtLeast(0.10f)) } }, label = { Text("W-") })
            FilterChip(selected = false, onClick = { onUpdate { it.copy(hRatio = (it.hRatio + 0.06f).coerceAtMost(0.90f)) } }, label = { Text("H+") })
            FilterChip(selected = false, onClick = { onUpdate { it.copy(hRatio = (it.hRatio - 0.06f).coerceAtLeast(0.05f)) } }, label = { Text("H-") })
            FilterChip(selected = false, onClick = onDelete, leadingIcon = { Icon(Icons.Outlined.Delete, null, modifier = Modifier.size(16.dp)) }, label = { Text("Remove") })
        }
    }
}

private fun parseSlideHex(hex: String): Color = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color.Gray)
