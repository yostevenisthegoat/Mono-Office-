package com.example.monooffice.features.slides

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.engines.monoslide.MonoPresentation
import com.example.monooffice.engines.monoslide.MonoSlide
import com.example.monooffice.engines.monoslide.SlideAnimationType
import com.example.monooffice.engines.monoslide.SlideDeckTheme
import com.example.monooffice.engines.monoslide.SlideElementKind
import com.example.monooffice.engines.monoslide.SlideLayoutPreset
import com.example.monooffice.engines.monoslide.SlideMasterConfig
import com.example.monooffice.engines.monoslide.SlideSizePreset
import com.example.monooffice.engines.monoslide.SlideTransitionType
import java.io.File
import java.util.UUID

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
    var overflowMenuOpen by remember { mutableStateOf(false) }
    var pendingExportFormat by remember { mutableStateOf("pdf") }
    var pendingCameraPath by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.insertMediaFromUri(context, uri, SlideElementKind.IMAGE)
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.insertMediaFromUri(context, uri, SlideElementKind.VIDEO)
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.insertMediaFromUri(context, uri, SlideElementKind.AUDIO)
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val p = pendingCameraPath
        if (ok && p != null) viewModel.insertMediaFile(p, SlideElementKind.IMAGE)
    }
    val launchCameraCapture = {
        runCatching {
            val file = File(File(context.filesDir, "mono_media").apply { mkdirs() }, "cam_${UUID.randomUUID()}.jpg")
            pendingCameraPath = file.absolutePath
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            cameraLauncher.launch(uri)
        }.onFailure { err ->
            viewModel.reportStatus("Camera launch failed: ${err.message ?: "unavailable"}")
        }
    }
    val micPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.toggleNarrationRecording(context)
        else viewModel.reportStatus("Microphone permission is needed for slide narration.")
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launchCameraCapture()
        else viewModel.reportStatus("Camera permission is needed to take slide photos.")
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        if (uri != null) viewModel.exportDeck(context, uri, pendingExportFormat, includeNotes = true)
    }

    val handleExit: () -> Unit = {
        viewModel.saveOnExit()
        onNavigateBack()
    }

    if (state.isPasswordLocked && deck != null) {
        BackHandler(onBack = onNavigateBack)
        SlidesPasswordPrompt(
            onUnlock = { viewModel.unlockDeck(it) },
            onBack = onNavigateBack
        )
        return
    }

    if (state.isPresenting && deck != null) {
        BackHandler { viewModel.stopPresentation() }
        PresenterModeView(
            deck = deck,
            slideIds = state.presenterSlideIds,
            slideIndex = state.presenterSlideIndex,
            onStep = { delta, sec ->
                viewModel.updateSlideDuration(state.presenterSlideIndex, sec)
                viewModel.stepPresenterSlide(delta)
            },
            onJumpSlideNumber = { viewModel.jumpPresenterToSlideNumber(it) },
            onExit = { sec ->
                viewModel.updateSlideDuration(state.presenterSlideIndex, sec)
                viewModel.stopPresentation()
            },
            slideRenderer = { slide, num, total, onElemTap ->
                SlideStageCanvas(
                    slide = slide,
                    theme = deck.theme,
                    master = deck.master,
                    slideNumber = num,
                    totalSlides = total,
                    selectedElementId = null,
                    showGrid = false,
                    onSelectElement = onElemTap,
                    onDragElement = { _, _ -> },
                    modifier = Modifier.fillMaxSize()
                )
            }
        )
        return
    }

    BackHandler(onBack = handleExit)

    val safeSlideIdx = if (deck != null && deck.slides.isNotEmpty()) {
        state.activeSlideIndex.coerceIn(0, deck.slides.lastIndex)
    } else 0
    val activeSlide = deck?.slides?.getOrNull(safeSlideIdx)
    val selectedElement = activeSlide?.elements?.firstOrNull { it.id == state.selectedElementId }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .imePadding()
    ) {
        // Top Toolbar
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isCompactToolbar = maxWidth < 600.dp
            Surface(color = colors.secondaryBackground, border = BorderStroke(1.dp, colors.border)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = handleExit,
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("slides_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = colors.primaryText)
                    }
                    Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                        Text(
                            text = deck?.title ?: "MonoSlides",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val slideCount = deck?.slides?.size ?: 0
                        Text(
                            text = if (slideCount > 0) "Slide ${safeSlideIdx + 1}/$slideCount • ${state.saveLabel}" else state.saveLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.secondaryText,
                            maxLines = 1
                        )
                    }
                    IconButton(
                        onClick = { viewModel.undo() },
                        enabled = state.canUndo,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.Undo,
                            "Undo",
                            tint = if (state.canUndo) colors.primaryText else colors.disabledText
                        )
                    }
                    IconButton(
                        onClick = { viewModel.redo() },
                        enabled = state.canRedo,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.Redo,
                            "Redo",
                            tint = if (state.canRedo) colors.primaryText else colors.disabledText
                        )
                    }

                    if (!isCompactToolbar) {
                        IconButton(
                            onClick = { viewModel.printDeck(context) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Outlined.Print, "Print", tint = colors.primaryText)
                        }
                        Box {
                            IconButton(
                                onClick = { exportMenuOpen = true },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Outlined.FileDownload, "Export", tint = colors.primaryText)
                            }
                            DropdownMenu(expanded = exportMenuOpen, onDismissRequest = { exportMenuOpen = false }) {
                                val base = (deck?.title ?: "Deck").replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "Deck" }
                                DropdownMenuItem(text = { Text("Export PDF (.pdf)") }, onClick = { exportMenuOpen = false; pendingExportFormat = "pdf"; exportLauncher.launch("$base.pdf") })
                                DropdownMenuItem(text = { Text("Export Slides PNG (.zip)") }, onClick = { exportMenuOpen = false; pendingExportFormat = "png"; exportLauncher.launch("${base}_slides.zip") })
                                DropdownMenuItem(text = { Text("Export Video (.mp4)") }, onClick = { exportMenuOpen = false; pendingExportFormat = "mp4"; exportLauncher.launch("$base.mp4") })
                            }
                        }
                    }

                    Button(
                        onClick = { viewModel.startPresentation() },
                        enabled = deck != null,
                        shape = RoundedCornerShape(6.dp),
                        contentPadding = PaddingValues(horizontal = if (isCompactToolbar) 10.dp else 14.dp, vertical = 6.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.slidesAccent, contentColor = Color.White),
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("slides_present_button")
                    ) {
                        Icon(Icons.Outlined.PlayArrow, null, modifier = Modifier.size(18.dp))
                        if (!isCompactToolbar) {
                            Spacer(Modifier.width(4.dp))
                            Text("Present")
                        }
                    }

                    if (isCompactToolbar) {
                        Box {
                            IconButton(
                                onClick = { overflowMenuOpen = true },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Outlined.MoreVert, "More actions", tint = colors.primaryText)
                            }
                            DropdownMenu(expanded = overflowMenuOpen, onDismissRequest = { overflowMenuOpen = false }) {
                                val base = (deck?.title ?: "Deck").replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "Deck" }
                                DropdownMenuItem(text = { Text("Save Now") }, leadingIcon = { Icon(Icons.Outlined.Save, null) }, onClick = { overflowMenuOpen = false; viewModel.saveNow() })
                                DropdownMenuItem(text = { Text("Print Deck") }, leadingIcon = { Icon(Icons.Outlined.Print, null) }, onClick = { overflowMenuOpen = false; viewModel.printDeck(context) })
                                DropdownMenuItem(text = { Text("Export PDF (.pdf)") }, leadingIcon = { Icon(Icons.Outlined.FileDownload, null) }, onClick = { overflowMenuOpen = false; pendingExportFormat = "pdf"; exportLauncher.launch("$base.pdf") })
                                DropdownMenuItem(text = { Text("Export Slides PNG (.zip)") }, onClick = { overflowMenuOpen = false; pendingExportFormat = "png"; exportLauncher.launch("${base}_slides.zip") })
                                DropdownMenuItem(text = { Text("Export Video (.mp4)") }, onClick = { overflowMenuOpen = false; pendingExportFormat = "mp4"; exportLauncher.launch("$base.mp4") })
                            }
                        }
                    } else {
                        IconButton(
                            onClick = { viewModel.saveNow() },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Outlined.Save, "Save", tint = colors.primaryText)
                        }
                    }
                }
            }
        }

        if (deck == null || activeSlide == null) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.slidesAccent)
            }
        } else {
            val dockPanelContent: @Composable () -> Unit = {
                when (state.activeDockTab) {
                    SlidesDockTab.EDIT -> SlidesEditInspectorPanel(
                        element = selectedElement,
                        speakerNotes = activeSlide.speakerNotes,
                        showNotes = state.showNotes,
                        onUpdateElement = { key, transform -> viewModel.updateSelectedElement(key, transform) },
                        onNudge = { dx, dy -> viewModel.moveSelectedElementByDelta(dx, dy) },
                        onAlign = { viewModel.alignSelectedElement(it) },
                        onLayerOrder = { viewModel.bringForwardOrBack(it) },
                        onDeleteElement = { viewModel.deleteSelectedElement() },
                        onUpdateNotes = { viewModel.updateSpeakerNotes(it) }
                    )
                    SlidesDockTab.INSERT -> SlidesInsertPanel(
                        isRecordingNarration = state.isRecordingNarration,
                        onPickImage = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        onCamera = {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                                launchCameraCapture()
                            } else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        },
                        onPickVideo = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                        onPickAudio = { audioPicker.launch(arrayOf("audio/*")) },
                        onToggleNarration = {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                viewModel.toggleNarrationRecording(context)
                            } else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        onInsertElement = { viewModel.addElement(it) }
                    )
                    SlidesDockTab.DESIGN -> SlidesDesignPanel(
                        deck = deck,
                        activeSlide = activeSlide,
                        onAddSlide = { viewModel.addSlide() },
                        onDuplicateSlide = { viewModel.duplicateActiveSlide() },
                        onDeleteSlide = { viewModel.deleteActiveSlide() },
                        onOpenSorter = { showSorterDialog = true },
                        onToggleHidden = { viewModel.toggleSlideHidden(safeSlideIdx) },
                        onOpenMaster = { showMasterDialog = true },
                        onSelectSize = { viewModel.setSlideSize(it) },
                        onSelectTheme = { viewModel.setTheme(it) },
                        onToggleGradient = {
                            val nextBg = if (activeSlide.backgroundColorHex == null) "#1E293B" else null
                            val nextGrad = if (nextBg != null) "#0F172A" else null
                            viewModel.setSlideBackground(nextBg, nextGrad)
                        },
                        onSelectLayout = { viewModel.setLayout(it) }
                    )
                    SlidesDockTab.PRO_FX -> SlidesProFxPanel(
                        activeSlide = activeSlide,
                        selectedElement = selectedElement,
                        showNotes = state.showNotes,
                        showGrid = state.showGridGuides,
                        isRecordingMacro = state.isRecordingMacro,
                        onSelectTransition = { viewModel.setTransition(it) },
                        onToggleChime = { viewModel.setTransition(activeSlide.transition, sound = !activeSlide.transitionSound) },
                        onToggleAutoAdvance = {
                            val nextSec = if (activeSlide.autoAdvanceSec == 0) 5 else 0
                            viewModel.setTransition(activeSlide.transition, autoSec = nextSec)
                        },
                        onSelectAnimation = { viewModel.setAnimation(it) },
                        onToggleNotes = { viewModel.toggleNotesPanel() },
                        onToggleGrid = { viewModel.toggleGridGuides() },
                        onSpellcheck = { viewModel.runProofing(); showReviewDialog = true },
                        onAccessibility = { viewModel.runAccessibilityCheck(); showReviewDialog = true },
                        onReviewSecurity = { showReviewDialog = true },
                        onCustomShows = { showCustomShowDialog = true },
                        onMacros = { showMacroDialog = true }
                    )
                }
            }

            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val isTabletWide = maxWidth >= 840.dp
                val ratio = deck.slideSize.aspectRatio.coerceIn(0.45f, 2.4f)

                if (isTabletWide) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .width(176.dp)
                                .fillMaxHeight()
                                .background(colors.secondaryBackground)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("SLIDES", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                                IconButton(
                                    onClick = { viewModel.addSlide() },
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("slides_add_slide")
                                ) {
                                    Icon(Icons.Outlined.Add, "New Slide", tint = colors.slidesAccent)
                                }
                            }
                            LazyColumn(
                                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(bottom = 12.dp)
                            ) {
                                itemsIndexed(deck.slides, key = { _, s -> s.id }) { idx, slide ->
                                    SlideThumbnailCard(
                                        index = idx,
                                        slide = slide,
                                        theme = deck.theme,
                                        sizePreset = deck.slideSize,
                                        selected = idx == safeSlideIdx,
                                        onClick = { viewModel.selectSlide(idx) }
                                    )
                                }
                            }
                        }

                        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxHeight().padding(16.dp)) {
                            val notesReserve = if (state.showNotes) 92.dp else 0.dp
                            val stageMaxW = maxWidth
                            val stageMaxH = (maxHeight - notesReserve).coerceAtLeast(120.dp)
                            val (stageW, stageH) = if (stageMaxW / stageMaxH > ratio) {
                                (stageMaxH * ratio) to stageMaxH
                            } else {
                                stageMaxW to (stageMaxW / ratio)
                            }
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                SlideStageCanvas(
                                    slide = activeSlide,
                                    theme = deck.theme,
                                    master = deck.master,
                                    slideNumber = safeSlideIdx + 1,
                                    totalSlides = deck.slides.size,
                                    selectedElementId = state.selectedElementId,
                                    showGrid = state.showGridGuides,
                                    onSelectElement = { viewModel.selectElement(it) },
                                    onDragElement = { dx, dy -> viewModel.moveSelectedElementByDelta(dx, dy, fromDrag = true) },
                                    modifier = Modifier.width(stageW).height(stageH)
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
                        }

                        Surface(
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.border),
                            modifier = Modifier.width(300.dp).fillMaxHeight()
                        ) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().background(colors.secondaryBackground).padding(4.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    SlidesDockTab.entries.forEach { tab ->
                                        FilterChip(
                                            selected = state.activeDockTab == tab,
                                            onClick = { viewModel.selectDockTab(tab) },
                                            label = { Text(tab.label, maxLines = 1) },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        )
                                    }
                                }
                                HorizontalDivider(color = colors.border)
                                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                    dockPanelContent()
                                }
                            }
                        }
                    }
                } else {
                    // Unified Mobile Layout: single stable hierarchy so IME keyboard never destroys/swaps focused text fields
                    val stageCapH = (maxHeight * 0.34f).coerceIn(132.dp, 250.dp)
                    val availStageW = (maxWidth - 24.dp).coerceAtLeast(160.dp)
                    val (stageW, stageH) = if (availStageW / stageCapH > ratio) {
                        (stageCapH * ratio) to stageCapH
                    } else {
                        availStageW to (availStageW / ratio)
                    }

                    Column(modifier = Modifier.fillMaxSize()) {
                        // Compact Slide Filmstrip + Quick Add
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.secondaryBackground)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = colors.slidesAccent.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, colors.slidesAccent.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { viewModel.addSlide() }
                                    .testTag("slides_add_slide")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Outlined.Add, "New Slide", tint = colors.slidesAccent, modifier = Modifier.size(18.dp))
                                    Text("Slide", style = MaterialTheme.typography.labelMedium, color = colors.slidesAccent)
                                }
                            }

                            LazyRow(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                itemsIndexed(deck.slides, key = { _, s -> s.id }) { idx, slide ->
                                    Box(modifier = Modifier.width(86.dp)) {
                                        SlideThumbnailCard(
                                            index = idx,
                                            slide = slide,
                                            theme = deck.theme,
                                            sizePreset = deck.slideSize,
                                            selected = idx == safeSlideIdx,
                                            onClick = { viewModel.selectSlide(idx) }
                                        )
                                    }
                                }
                            }
                        }

                        // Slide Stage
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            SlideStageCanvas(
                                slide = activeSlide,
                                theme = deck.theme,
                                master = deck.master,
                                slideNumber = safeSlideIdx + 1,
                                totalSlides = deck.slides.size,
                                selectedElementId = state.selectedElementId,
                                showGrid = state.showGridGuides,
                                onSelectElement = { viewModel.selectElement(it) },
                                onDragElement = { dx, dy -> viewModel.moveSelectedElementByDelta(dx, dy, fromDrag = true) },
                                modifier = Modifier.width(stageW).height(stageH)
                            )
                        }

                        // Active Dock Drawer
                        Surface(
                            shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.border),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp)
                        ) {
                            dockPanelContent()
                        }

                        // Mobile 4-Tab Dock Bar (48dp+ interactive items)
                        NavigationBar(
                            containerColor = colors.secondaryBackground,
                            contentColor = colors.primaryText
                        ) {
                            SlidesDockTab.entries.forEach { tab ->
                                NavigationBarItem(
                                    selected = state.activeDockTab == tab,
                                    onClick = { viewModel.selectDockTab(tab) },
                                    icon = { Icon(dockTabIcon(tab), contentDescription = tab.label) },
                                    label = { Text(tab.label, maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = colors.slidesAccent,
                                        selectedTextColor = colors.slidesAccent,
                                        indicatorColor = colors.slidesAccent.copy(alpha = 0.16f),
                                        unselectedIconColor = colors.secondaryText,
                                        unselectedTextColor = colors.secondaryText
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMasterDialog && deck != null) {
        var headerBadge by remember(deck.master) { mutableStateOf(deck.master.headerBadge) }
        var footerText by remember(deck.master) { mutableStateOf(deck.master.footerText) }
        var showNum by remember(deck.master) { mutableStateOf(deck.master.showSlideNumber) }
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
                            color = if (i == safeSlideIdx) colors.accentSubtle else colors.secondaryBackground,
                            border = BorderStroke(1.dp, colors.border),
                            modifier = Modifier.fillMaxWidth().clickable { viewModel.selectSlide(i); showSorterDialog = false }
                        ) {
                            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${i + 1}. ${s.elements.firstOrNull()?.text?.ifBlank { s.title } ?: s.title}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${if (s.isHidden) "Hidden" else "Visible"} • ${s.transition.label}", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                                }
                                IconButton(onClick = { viewModel.toggleSlideHidden(i) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                    Icon(if (s.isHidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, "Toggle hide", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { if (i > 0) viewModel.reorderSlide(i, i - 1) }, enabled = i > 0, modifier = Modifier.minimumInteractiveComponentSize()) {
                                    Icon(Icons.Outlined.ArrowUpward, "Move up", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { if (i < deck.slides.lastIndex) viewModel.reorderSlide(i, i + 1) }, enabled = i < deck.slides.lastIndex, modifier = Modifier.minimumInteractiveComponentSize()) {
                                    Icon(Icons.Outlined.ArrowDownward, "Move down", modifier = Modifier.size(18.dp))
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
            report = state.proofingReport,
            accessibilityIssues = state.accessibilityIssues,
            comparisonDiffs = state.deckComparison,
            otherDecks = state.otherDecks,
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
        AlertDialog(
            onDismissRequest = { viewModel.dismissStatus() },
            title = { Text("MonoSlides") },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = { viewModel.dismissStatus() }) { Text("OK") } }
        )
    }
}

private fun dockTabIcon(tab: SlidesDockTab): ImageVector = when (tab) {
    SlidesDockTab.EDIT -> Icons.Outlined.Edit
    SlidesDockTab.INSERT -> Icons.Outlined.AddBox
    SlidesDockTab.DESIGN -> Icons.Outlined.Palette
    SlidesDockTab.PRO_FX -> Icons.Outlined.AutoAwesome
}

@Composable
private fun SlidesPasswordPrompt(
    onUnlock: (String) -> Boolean,
    onBack: () -> Unit
) {
    val colors = LocalMonoColors.current
    var pwd by remember { mutableStateOf("") }
    var err by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxSize().background(colors.background), contentAlignment = Alignment.Center) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.border),
            modifier = Modifier.padding(24.dp).width(340.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Outlined.Lock, null, tint = colors.slidesAccent, modifier = Modifier.size(36.dp))
                Text("Presentation Protected", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = pwd,
                    onValueChange = { pwd = it; err = false },
                    label = { Text("Password") },
                    singleLine = true,
                    isError = err,
                    modifier = Modifier.fillMaxWidth()
                )
                if (err) Text("Incorrect password", color = colors.danger, style = MaterialTheme.typography.labelSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) { Text("Back") }
                    Button(onClick = { if (!onUnlock(pwd)) err = true }, modifier = Modifier.minimumInteractiveComponentSize()) { Text("Unlock") }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SlidesInsertPanel(
    isRecordingNarration: Boolean,
    onPickImage: () -> Unit,
    onCamera: () -> Unit,
    onPickVideo: () -> Unit,
    onPickAudio: () -> Unit,
    onToggleNarration: () -> Unit,
    onInsertElement: (SlideElementKind) -> Unit
) {
    val colors = LocalMonoColors.current
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("MEDIA & RECORDING", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = false, onClick = onPickImage, leadingIcon = { Icon(Icons.Outlined.Image, null, Modifier.size(16.dp)) }, label = { Text("Image") }, modifier = Modifier.minimumInteractiveComponentSize())
            FilterChip(selected = false, onClick = onCamera, leadingIcon = { Icon(Icons.Outlined.CameraAlt, null, Modifier.size(16.dp)) }, label = { Text("Camera") }, modifier = Modifier.minimumInteractiveComponentSize())
            FilterChip(selected = false, onClick = onPickVideo, label = { Text("Video") }, modifier = Modifier.minimumInteractiveComponentSize())
            FilterChip(selected = false, onClick = onPickAudio, label = { Text("Audio File") }, modifier = Modifier.minimumInteractiveComponentSize())
            FilterChip(
                selected = isRecordingNarration,
                onClick = onToggleNarration,
                leadingIcon = { Icon(Icons.Outlined.Mic, null, Modifier.size(16.dp)) },
                label = { Text(if (isRecordingNarration) "Stop Narration" else "Record Voice") },
                modifier = Modifier.minimumInteractiveComponentSize()
            )
        }

        Text("OBJECTS, SHAPES & CHARTS", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                SlideElementKind.TEXT_BOX, SlideElementKind.WORDART, SlideElementKind.CALLOUT,
                SlideElementKind.RECTANGLE, SlideElementKind.CIRCLE, SlideElementKind.ARROW,
                SlideElementKind.STAR, SlideElementKind.LINE, SlideElementKind.ICON,
                SlideElementKind.TABLE, SlideElementKind.CHART, SlideElementKind.SMARTART,
                SlideElementKind.EQUATION, SlideElementKind.HYPERLINK, SlideElementKind.MODEL_3D
            ).forEach { kind ->
                FilterChip(
                    selected = false,
                    onClick = { onInsertElement(kind) },
                    label = { Text(kind.label) },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SlidesDesignPanel(
    deck: MonoPresentation,
    activeSlide: MonoSlide,
    onAddSlide: () -> Unit,
    onDuplicateSlide: () -> Unit,
    onDeleteSlide: () -> Unit,
    onOpenSorter: () -> Unit,
    onToggleHidden: () -> Unit,
    onOpenMaster: () -> Unit,
    onSelectSize: (SlideSizePreset) -> Unit,
    onSelectTheme: (SlideDeckTheme) -> Unit,
    onToggleGradient: () -> Unit,
    onSelectLayout: (SlideLayoutPreset) -> Unit
) {
    val colors = LocalMonoColors.current
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("SLIDE ACTIONS", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = false, onClick = onAddSlide, leadingIcon = { Icon(Icons.Outlined.Add, null, Modifier.size(16.dp)) }, label = { Text("New Slide") }, modifier = Modifier.minimumInteractiveComponentSize())
            FilterChip(selected = false, onClick = onDuplicateSlide, leadingIcon = { Icon(Icons.Outlined.ContentCopy, null, Modifier.size(16.dp)) }, label = { Text("Duplicate") }, modifier = Modifier.minimumInteractiveComponentSize())
            FilterChip(selected = false, onClick = onDeleteSlide, leadingIcon = { Icon(Icons.Outlined.Delete, null, Modifier.size(16.dp)) }, label = { Text("Delete") }, modifier = Modifier.minimumInteractiveComponentSize())
            FilterChip(selected = false, onClick = onOpenSorter, leadingIcon = { Icon(Icons.Outlined.GridView, null, Modifier.size(16.dp)) }, label = { Text("Sorter") }, modifier = Modifier.minimumInteractiveComponentSize())
            FilterChip(selected = activeSlide.isHidden, onClick = onToggleHidden, label = { Text(if (activeSlide.isHidden) "Hidden: ON" else "Hide Slide") }, modifier = Modifier.minimumInteractiveComponentSize())
            FilterChip(selected = deck.master.headerBadge.isNotBlank() || deck.master.footerText.isNotBlank(), onClick = onOpenMaster, label = { Text("Slide Master") }, modifier = Modifier.minimumInteractiveComponentSize())
        }

        Text("THEMES & BACKGROUND", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SlideDeckTheme.entries.forEach { theme ->
                FilterChip(selected = deck.theme == theme, onClick = { onSelectTheme(theme) }, label = { Text(theme.label) }, modifier = Modifier.minimumInteractiveComponentSize())
            }
            FilterChip(selected = activeSlide.backgroundColorHex != null, onClick = onToggleGradient, label = { Text("Gradient Bg") }, modifier = Modifier.minimumInteractiveComponentSize())
        }

        Text("SLIDE SIZE & LAYOUT", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SlideSizePreset.entries.forEach { sz ->
                FilterChip(selected = deck.slideSize == sz, onClick = { onSelectSize(sz) }, label = { Text(sz.label) }, modifier = Modifier.minimumInteractiveComponentSize())
            }
            SlideLayoutPreset.entries.forEach { layout ->
                FilterChip(selected = activeSlide.layout == layout, onClick = { onSelectLayout(layout) }, label = { Text(layout.label) }, modifier = Modifier.minimumInteractiveComponentSize())
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SlidesProFxPanel(
    activeSlide: MonoSlide,
    selectedElement: com.example.monooffice.engines.monoslide.SlideElementModel?,
    showNotes: Boolean,
    showGrid: Boolean,
    isRecordingMacro: Boolean,
    onSelectTransition: (SlideTransitionType) -> Unit,
    onToggleChime: () -> Unit,
    onToggleAutoAdvance: () -> Unit,
    onSelectAnimation: (SlideAnimationType) -> Unit,
    onToggleNotes: () -> Unit,
    onToggleGrid: () -> Unit,
    onSpellcheck: () -> Unit,
    onAccessibility: () -> Unit,
    onReviewSecurity: () -> Unit,
    onCustomShows: () -> Unit,
    onMacros: () -> Unit
) {
    val colors = LocalMonoColors.current
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("SLIDE TRANSITIONS", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SlideTransitionType.entries.forEach { tr ->
                FilterChip(selected = activeSlide.transition == tr, onClick = { onSelectTransition(tr) }, label = { Text(tr.label) }, modifier = Modifier.minimumInteractiveComponentSize())
            }
            FilterChip(selected = activeSlide.transitionSound, onClick = onToggleChime, label = { Text("Chime: ${if (activeSlide.transitionSound) "ON" else "OFF"}") }, modifier = Modifier.minimumInteractiveComponentSize())
            FilterChip(selected = activeSlide.autoAdvanceSec > 0, onClick = onToggleAutoAdvance, label = { Text("Auto: ${activeSlide.autoAdvanceSec}s") }, modifier = Modifier.minimumInteractiveComponentSize())
        }

        Text("OBJECT ANIMATION", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SlideAnimationType.entries.forEach { anim ->
                FilterChip(selected = selectedElement?.animation == anim, onClick = { onSelectAnimation(anim) }, label = { Text(anim.label) }, modifier = Modifier.minimumInteractiveComponentSize())
            }
        }

        Text("VIEW, REVIEW & TOOLS", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = showNotes, onClick = onToggleNotes, label = { Text("Speaker Notes") }, modifier = Modifier.minimumInteractiveComponentSize())
            FilterChip(selected = showGrid, onClick = onToggleGrid, label = { Text("Grid Guides") }, modifier = Modifier.minimumInteractiveComponentSize())
            FilterChip(selected = false, onClick = onCustomShows, label = { Text("Custom Shows") }, modifier = Modifier.minimumInteractiveComponentSize())
            FilterChip(selected = false, onClick = onSpellcheck, label = { Text("Spellcheck") }, modifier = Modifier.minimumInteractiveComponentSize())
            FilterChip(selected = false, onClick = onAccessibility, label = { Text("Accessibility") }, modifier = Modifier.minimumInteractiveComponentSize())
            FilterChip(selected = false, onClick = onReviewSecurity, label = { Text("Compare / Lock") }, modifier = Modifier.minimumInteractiveComponentSize())
            FilterChip(selected = isRecordingMacro, onClick = onMacros, label = { Text("Macros") }, modifier = Modifier.minimumInteractiveComponentSize())
        }
    }
}
