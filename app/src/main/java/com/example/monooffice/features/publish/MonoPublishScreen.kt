package com.example.monooffice.features.publish

import android.graphics.Bitmap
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FlipToBack
import androidx.compose.material.icons.outlined.FlipToFront
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MergeType
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.monooffice.core.database.MonoRepository
import com.example.monooffice.core.database.PublisherDocData
import com.example.monooffice.core.database.SuiteRepository
import com.example.monooffice.core.database.SuiteWorkspaceEntity
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoTagChip
import com.example.monooffice.core.media.MonoBitmapUtils
import com.example.monooffice.core.printing.MonoPrintHelper
import com.example.monooffice.core.security.MonoSecurityHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.math.roundToInt

@Composable
fun MonoPublishScreen(
    suiteRepository: SuiteRepository,
    monoRepository: MonoRepository,
    onNavigateBack: () -> Unit
) {
    val colors = LocalMonoColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    BackHandler(onBack = onNavigateBack)

    val pubAdapter = remember { suiteRepository.moshi.adapter(PublishDocument::class.java) }
    val legacyAdapter = remember { suiteRepository.moshi.adapter(PublisherDocData::class.java) }
    val workspaces by suiteRepository.observeWorkspaces("PUBLISHER").collectAsStateWithLifecycle(initialValue = emptyList())

    var selectedWsId by remember { mutableStateOf<String?>(null) }
    var activePageIndex by remember { mutableIntStateOf(0) }
    var selectedElementId by remember { mutableStateOf<String?>(null) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    val undoStack = remember { mutableStateListOf<PublishDocument>() }
    val redoStack = remember { mutableStateListOf<PublishDocument>() }
    var unlockedDocIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    // Dialog states
    var showCreateWsDialog by remember { mutableStateOf(false) }
    var showTemplatesDialog by remember { mutableStateOf(false) }
    var showPageSetupDialog by remember { mutableStateOf(false) }
    var showPreflightDialog by remember { mutableStateOf(false) }
    var showMailMergeDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var inspectingElement by remember { mutableStateOf<PublishElement?>(null) }
    var pendingPdfMarks by remember { mutableStateOf(true) }
    var pendingPngMarks by remember { mutableStateOf(true) }

    LaunchedEffect(workspaces) {
        if (workspaces.isEmpty()) {
            val starter = PublishTemplateCatalog.templates().first().builder("Monthly Newsletter")
            val id = UUID.randomUUID().toString()
            suiteRepository.upsertWorkspace(
                SuiteWorkspaceEntity(
                    id = id,
                    appType = "PUBLISHER",
                    title = "Monthly Newsletter",
                    updatedAt = System.currentTimeMillis(),
                    payloadJson = pubAdapter.toJson(starter)
                )
            )
            selectedWsId = id
        } else if (selectedWsId == null || workspaces.none { it.id == selectedWsId }) {
            selectedWsId = workspaces.first().id
            undoStack.clear()
            redoStack.clear()
        }
    }

    val currentWs = workspaces.find { it.id == selectedWsId }
    val pubDoc = remember(currentWs) {
        val raw = currentWs?.payloadJson ?: return@remember PublishTemplateCatalog.templates().first().builder("Publication")
        val modern = runCatching { pubAdapter.fromJson(raw) }.getOrNull()
        if (modern != null && modern.pages.isNotEmpty()) {
            modern
        } else {
            val legacy = runCatching { legacyAdapter.fromJson(raw) }.getOrNull()
            if (legacy != null) migrateLegacyPublisher(legacy) else PublishTemplateCatalog.templates().first().builder("Publication")
        }
    }

    fun persistDoc(updated: PublishDocument, pushUndo: Boolean = true) {
        val ws = currentWs ?: return
        if (pushUndo) {
            undoStack.add(pubDoc)
            if (undoStack.size > 25) undoStack.removeAt(0)
            redoStack.clear()
        }
        scope.launch {
            suiteRepository.upsertWorkspace(
                ws.copy(updatedAt = System.currentTimeMillis(), payloadJson = pubAdapter.toJson(updated))
            )
        }
    }

    val currentPage = pubDoc.pages.getOrElse(activePageIndex) { pubDoc.pages.first() }
    val preflightWarnings = remember(pubDoc) { MonoPublishRenderer.runPreflight(pubDoc) }
    val linkedFlow = remember(pubDoc) { MonoPublishRenderer.resolveLinkedTextFlow(pubDoc) }
    val selectedElement = pubDoc.elements.find { it.id == selectedElementId }

    // Launchers (offloaded to Dispatchers.IO)
    val pickPhotoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val targetId = selectedElementId
        if (uri != null && targetId != null) {
            scope.launch(Dispatchers.IO) {
                val destPath = runCatching {
                    val assetsDir = File(context.filesDir, "publish_media").apply { mkdirs() }
                    val dest = File(assetsDir, "${UUID.randomUUID()}.jpg")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        dest.outputStream().use { out -> input.copyTo(out) }
                    } ?: error("Cannot read selected image")
                    dest.absolutePath
                }.getOrNull()
                withContext(Dispatchers.Main) {
                    if (destPath != null) {
                        val updated = pubDoc.copy(
                            elements = pubDoc.elements.map { if (it.id == targetId) it.copy(imagePath = destPath) else it }
                        )
                        persistDoc(updated)
                        inspectingElement = updated.elements.find { it.id == targetId }
                        statusNotice = "Image embedded in frame."
                    } else {
                        statusNotice = "Image import failed."
                    }
                }
            }
        }
    }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            val docSnap = pubDoc
            val marks = pendingPdfMarks
            scope.launch(Dispatchers.IO) {
                val ok = runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        MonoPublishRenderer.exportToPdf(docSnap, out, marks)
                    } ?: false
                }.getOrDefault(false)
                withContext(Dispatchers.Main) {
                    statusNotice = if (ok) "Exported ${docSnap.pages.size}-page PDF." else "PDF export failed."
                }
            }
        }
    }

    val exportPngZipLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            val docSnap = pubDoc
            val marks = pendingPngMarks
            scope.launch(Dispatchers.IO) {
                val ok = runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        MonoPublishRenderer.exportToPngZip(docSnap, out, marks)
                    } ?: false
                }.getOrDefault(false)
                withContext(Dispatchers.Main) {
                    statusNotice = if (ok) "Exported PNG pages archive (.zip)." else "PNG archive export failed."
                }
            }
        }
    }

    val exportMopubLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        val ws = currentWs
        if (uri != null && ws != null) {
            val docSnap = pubDoc
            scope.launch(Dispatchers.IO) {
                val ok = runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        MonoPublishRenderer.exportToMopubZip(ws.title, docSnap, suiteRepository.moshi, out)
                    } ?: false
                }.getOrDefault(false)
                withContext(Dispatchers.Main) {
                    statusNotice = if (ok) "Saved .mopub.zip project package." else "Package save failed."
                }
            }
        }
    }

    val importMopubLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val imported = runCatching {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    bytes?.let {
                        MonoPublishRenderer.importFromMopubZip(
                            it,
                            File(context.filesDir, "publish_media"),
                            suiteRepository.moshi
                        )
                    }
                }.getOrNull()
                if (imported != null) {
                    val (title, importedDoc) = imported
                    val newId = UUID.randomUUID().toString()
                    suiteRepository.upsertWorkspace(
                        SuiteWorkspaceEntity(newId, "PUBLISHER", title, System.currentTimeMillis(), pubAdapter.toJson(importedDoc))
                    )
                    withContext(Dispatchers.Main) {
                        selectedWsId = newId
                        activePageIndex = 0
                        statusNotice = "Imported $title (.mopub.zip)."
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        statusNotice = "Invalid .mopub.zip archive."
                    }
                }
            }
        }
    }

    // Password Lock Check
    val isLocked = pubDoc.passwordHash != null && currentWs?.id !in unlockedDocIds
    if (isLocked && currentWs != null) {
        var pwAttempt by remember { mutableStateOf("") }
        var pwError by remember { mutableStateOf<String?>(null) }
        Column(
            modifier = Modifier.fillMaxSize().background(colors.background).padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Outlined.Lock, contentDescription = null, tint = colors.accent, modifier = Modifier.size(48.dp))
            Spacer(Modifier.height(12.dp))
            Text("Protected Publication", style = MaterialTheme.typography.titleLarge, color = colors.primaryText)
            Text(currentWs.title, style = MaterialTheme.typography.bodyMedium, color = colors.secondaryText)
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = pwAttempt,
                onValueChange = { pwAttempt = it; pwError = null },
                label = { Text("Enter password") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (pwError != null) Text(pwError!!, color = colors.danger, style = MaterialTheme.typography.labelSmall)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onNavigateBack) { Text("Back") }
                Button(
                    onClick = {
                        if (MonoSecurityHelper.verifyPassword(pwAttempt, pubDoc.passwordHash!!)) {
                            unlockedDocIds = unlockedDocIds + currentWs.id
                        } else {
                            pwError = "Incorrect password"
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) { Text("Unlock") }
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize().background(colors.background)) {
        // Top Header Bar
        Surface(color = colors.secondaryBackground, border = BorderStroke(1.dp, colors.border)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("publisher_back_button")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = colors.primaryText)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = currentWs?.title ?: "MonoPublish",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${pubDoc.templateName} • ${pubDoc.pageSize.label} • Pg ${activePageIndex + 1}/${pubDoc.pages.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(enabled = undoStack.isNotEmpty(), onClick = {
                    val prev = undoStack.removeAt(undoStack.lastIndex)
                    redoStack.add(pubDoc)
                    persistDoc(prev, pushUndo = false)
                }) {
                    Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo", tint = if (undoStack.isNotEmpty()) colors.primaryText else colors.disabledText)
                }
                IconButton(enabled = redoStack.isNotEmpty(), onClick = {
                    val next = redoStack.removeAt(redoStack.lastIndex)
                    undoStack.add(pubDoc)
                    persistDoc(next, pushUndo = false)
                }) {
                    Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = "Redo", tint = if (redoStack.isNotEmpty()) colors.primaryText else colors.disabledText)
                }
                IconButton(onClick = { showPreflightDialog = true }) {
                    Icon(
                        imageVector = if (preflightWarnings.isEmpty()) Icons.Outlined.CheckCircleOutline else Icons.Outlined.WarningAmber,
                        contentDescription = "Design Checker",
                        tint = if (preflightWarnings.isEmpty()) colors.success else colors.warning
                    )
                }
                IconButton(onClick = { showExportDialog = true }, modifier = Modifier.testTag("publisher_export_button")) {
                    Icon(Icons.Outlined.Download, contentDescription = "Publish & Print", tint = colors.primaryText)
                }
            }
        }

        // Workspace Strip
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = false,
                onClick = { showCreateWsDialog = true },
                leadingIcon = { Icon(Icons.Outlined.Add, null, modifier = Modifier.size(16.dp)) },
                label = { Text("New Pub") }
            )
            FilterChip(
                selected = false,
                onClick = { showTemplatesDialog = true },
                leadingIcon = { Icon(Icons.Outlined.AutoAwesome, null, modifier = Modifier.size(16.dp)) },
                label = { Text("19 Templates") }
            )
            workspaces.forEach { ws ->
                val isSel = ws.id == currentWs?.id
                FilterChip(
                    selected = isSel,
                    onClick = {
                        selectedWsId = ws.id
                        activePageIndex = 0
                        selectedElementId = null
                        undoStack.clear()
                        redoStack.clear()
                    },
                    label = { Text(ws.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    trailingIcon = if (isSel && workspaces.size > 1) {
                        {
                            IconButton(onClick = { scope.launch { suiteRepository.deleteWorkspace(ws.id) } }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete pub", modifier = Modifier.size(16.dp))
                            }
                        }
                    } else null
                )
            }
        }

        // Primary Ribbon: Insert Boxes + View + Mail Merge + Page Setup
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                PublishBoxKind.TEXT_BOX to "+ Text",
                PublishBoxKind.LINKED_TEXT_BOX to "+ Linked Box",
                PublishBoxKind.IMAGE to "+ Image",
                PublishBoxKind.WORDART to "+ WordArt",
                PublishBoxKind.SHAPE_RECT to "+ Rect",
                PublishBoxKind.SHAPE_CIRCLE to "+ Circle",
                PublishBoxKind.TABLE to "+ Table",
                PublishBoxKind.CHART to "+ Chart"
            ).forEach { (kind, label) ->
                OutlinedButton(
                    onClick = {
                        val scheme = PublishColorSchemes.find(pubDoc.colorSchemeId)
                        val newEl = PublishElement(
                            pageId = currentPage.id,
                            kind = kind,
                            title = kind.label,
                            text = when (kind) {
                                PublishBoxKind.WORDART -> "HEADLINE"
                                PublishBoxKind.IMAGE -> ""
                                PublishBoxKind.CHART -> "Sales Mix"
                                else -> "Tap Edit or drag to position"
                            },
                            xRatio = 0.12f,
                            yRatio = 0.18f,
                            wRatio = if (kind == PublishBoxKind.SHAPE_CIRCLE) 0.24f else 0.44f,
                            hRatio = if (kind == PublishBoxKind.TABLE || kind == PublishBoxKind.CHART) 0.26f else 0.18f,
                            fillHex = if (kind == PublishBoxKind.WORDART || kind == PublishBoxKind.SHAPE_CIRCLE) scheme.primaryHex else scheme.surfaceHex,
                            textColorHex = if (kind == PublishBoxKind.WORDART || kind == PublishBoxKind.SHAPE_CIRCLE) "#FFFFFF" else scheme.textHex,
                            accentHex = scheme.primaryHex,
                            fontFamily = pubDoc.fontScheme,
                            zOrder = (pubDoc.elements.maxOfOrNull { it.zOrder } ?: 0) + 1
                        )
                        persistDoc(pubDoc.copy(elements = pubDoc.elements + newEl))
                        selectedElementId = newEl.id
                        if (kind == PublishBoxKind.IMAGE) {
                            pickPhotoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    }
                ) { Text(label, style = MaterialTheme.typography.labelSmall) }
            }

            FilterChip(selected = false, onClick = { showPageSetupDialog = true }, leadingIcon = { Icon(Icons.Outlined.Settings, null, modifier = Modifier.size(14.dp)) }, label = { Text("Page Setup") })
            FilterChip(selected = false, onClick = { showMailMergeDialog = true }, leadingIcon = { Icon(Icons.Outlined.MergeType, null, modifier = Modifier.size(14.dp)) }, label = { Text("Mail Merge") })
            FilterChip(selected = pubDoc.showRulers, onClick = { persistDoc(pubDoc.copy(showRulers = !pubDoc.showRulers), pushUndo = false) }, leadingIcon = { Icon(Icons.Outlined.Straighten, null, modifier = Modifier.size(14.dp)) }, label = { Text("Rulers") })
            FilterChip(selected = pubDoc.showGridlines, onClick = { persistDoc(pubDoc.copy(showGridlines = !pubDoc.showGridlines), pushUndo = false) }, leadingIcon = { Icon(Icons.Outlined.GridOn, null, modifier = Modifier.size(14.dp)) }, label = { Text("Grid") })
            FilterChip(selected = pubDoc.cmykPreview, onClick = { persistDoc(pubDoc.copy(cmykPreview = !pubDoc.cmykPreview), pushUndo = false) }, label = { Text("CMYK Proof") })
            FilterChip(selected = zoomScale > 1.05f, onClick = { zoomScale = if (zoomScale < 1.15f) 1.25f else 1f }, leadingIcon = { Icon(Icons.Outlined.ZoomIn, null, modifier = Modifier.size(14.dp)) }, label = { Text("${(zoomScale * 100).roundToInt()}%") })
        }

        // Selected Element Context Strip
        if (selectedElement != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.elevatedSurface)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MonoTagChip(label = selectedElement.title, accent = colors.accent)
                OutlinedButton(onClick = { inspectingElement = selectedElement }) {
                    Icon(Icons.Outlined.Edit, null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Edit")
                }
                OutlinedButton(onClick = {
                    val maxZ = (pubDoc.elements.maxOfOrNull { it.zOrder } ?: 1) + 1
                    persistDoc(pubDoc.copy(elements = pubDoc.elements.map { if (it.id == selectedElement.id) it.copy(zOrder = maxZ) else it }))
                }) { Icon(Icons.Outlined.FlipToFront, null, modifier = Modifier.size(14.dp)); Spacer(Modifier.width(4.dp)); Text("Front") }
                OutlinedButton(onClick = {
                    val minZ = (pubDoc.elements.minOfOrNull { it.zOrder } ?: 1) - 1
                    persistDoc(pubDoc.copy(elements = pubDoc.elements.map { if (it.id == selectedElement.id) it.copy(zOrder = minZ) else it }))
                }) { Icon(Icons.Outlined.FlipToBack, null, modifier = Modifier.size(14.dp)); Spacer(Modifier.width(4.dp)); Text("Back") }
                OutlinedButton(onClick = {
                    // Align Center Horizontally
                    persistDoc(pubDoc.copy(elements = pubDoc.elements.map {
                        if (it.id == selectedElement.id) it.copy(xRatio = ((1f - it.wRatio) / 2f).coerceIn(0f, 0.9f)) else it
                    }))
                }) { Text("Center H") }
                OutlinedButton(onClick = {
                    persistDoc(pubDoc.copy(elements = pubDoc.elements.map {
                        if (it.id == selectedElement.id) it.copy(wRatio = (it.wRatio + 0.08f).coerceAtMost(0.95f)) else it
                    }))
                }) { Text("W+") }
                OutlinedButton(onClick = {
                    persistDoc(pubDoc.copy(elements = pubDoc.elements.map {
                        if (it.id == selectedElement.id) it.copy(hRatio = (it.hRatio + 0.06f).coerceAtMost(0.90f)) else it
                    }))
                }) { Text("H+") }
                OutlinedButton(onClick = {
                    val dup = selectedElement.copy(
                        id = UUID.randomUUID().toString(),
                        xRatio = (selectedElement.xRatio + 0.04f).coerceAtMost(0.85f),
                        yRatio = (selectedElement.yRatio + 0.04f).coerceAtMost(0.85f),
                        zOrder = (pubDoc.elements.maxOfOrNull { it.zOrder } ?: 1) + 1
                    )
                    persistDoc(pubDoc.copy(elements = pubDoc.elements + dup))
                    selectedElementId = dup.id
                }) { Icon(Icons.Outlined.ContentCopy, null, modifier = Modifier.size(14.dp)) }
                OutlinedButton(onClick = {
                    persistDoc(pubDoc.copy(elements = pubDoc.elements.filterNot { it.id == selectedElement.id }))
                    selectedElementId = null
                }) { Icon(Icons.Outlined.DeleteOutline, null, tint = colors.danger, modifier = Modifier.size(14.dp)) }
            }
        }

        if (statusNotice != null) {
            Text(statusNotice!!, style = MaterialTheme.typography.labelSmall, color = colors.accent, modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp))
        }

        // Interactive 2D Desktop Publishing Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .horizontalScroll(rememberScrollState())
                .padding(14.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            val pageW = pubDoc.resolvedWidthPt()
            val pageH = pubDoc.resolvedHeightPt()
            val aspect = (pageW / pageH).coerceIn(0.45f, 2.2f)
            val canvasWidthDp = (340f * zoomScale).dp
            val canvasHeightDp = (340f * zoomScale / aspect).dp
            val rulerThick = if (pubDoc.showRulers) 18.dp else 0.dp

            Column(horizontalAlignment = Alignment.Start) {
                if (pubDoc.showRulers) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(rulerThick).background(colors.secondaryBackground))
                        Surface(color = colors.secondaryBackground, modifier = Modifier.width(canvasWidthDp).height(rulerThick)) {
                            Row(modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                listOf("0\"", "2\"", "4\"", "6\"", "8\"").forEach { tick ->
                                    Text(tick, fontSize = 8.sp, color = colors.secondaryText)
                                }
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.Top) {
                    if (pubDoc.showRulers) {
                        Surface(color = colors.secondaryBackground, modifier = Modifier.width(rulerThick).height(canvasHeightDp)) {
                            Column(modifier = Modifier.fillMaxSize().padding(vertical = 4.dp), verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.CenterHorizontally) {
                                listOf("0", "3", "6", "9", "11").forEach { tick ->
                                    Text(tick, fontSize = 8.sp, color = colors.secondaryText)
                                }
                            }
                        }
                    }

                    // Page Paper Surface
                    BoxWithConstraints(
                        modifier = Modifier
                            .width(canvasWidthDp)
                            .height(canvasHeightDp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(MonoPublishRenderer.parseHexIntSafe(currentPage.backgroundHex, 0xFFFFFFFF.toInt())))
                            .border(1.dp, colors.borderStrong, RoundedCornerShape(4.dp))
                            .clickable { selectedElementId = null }
                    ) {
                        val boxWpx = with(LocalDensity.current) { maxWidth.toPx() }
                        val boxHpx = with(LocalDensity.current) { maxHeight.toPx() }
                        val pageElements = pubDoc.elements.filter { it.pageId == currentPage.id }.sortedBy { it.zOrder }

                        // Gridlines & Bleed/Margin Guides Overlay
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            if (pubDoc.showGuides) {
                                val mx = (pubDoc.marginPt / pageW) * size.width
                                val my = (pubDoc.marginPt / pageH) * size.height
                                drawRect(
                                    color = Color(0x5538BDF8),
                                    topLeft = Offset(mx, my),
                                    size = androidx.compose.ui.geometry.Size(size.width - mx * 2, size.height - my * 2),
                                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                                        width = 1f,
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                                    )
                                )
                            }
                            if (pubDoc.showGridlines) {
                                val steps = 10
                                for (i in 1 until steps) {
                                    val x = size.width * (i / steps.toFloat())
                                    val y = size.height * (i / steps.toFloat())
                                    drawLine(Color(0x2264748B), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                                    drawLine(Color(0x2264748B), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                                }
                            }
                        }

                        // Render Draggable Elements
                        pageElements.forEach { el ->
                            val isSelected = el.id == selectedElementId
                            val isOverflow = el.id in linkedFlow.overflowElementIds
                            val displayCopy = linkedFlow.assignedText[el.id] ?: el.text

                            val elWidthDp = maxWidth * el.wRatio
                            val elHeightDp = maxHeight * el.hRatio
                            val xPx = el.xRatio * boxWpx
                            val yPx = el.yRatio * boxHpx

                            var dragX by remember(el.id, el.xRatio) { mutableFloatStateOf(xPx) }
                            var dragY by remember(el.id, el.yRatio) { mutableFloatStateOf(yPx) }

                            val fillCol = Color(MonoPublishRenderer.parseHexIntSafe(el.fillHex, 0xFFF8FAFC.toInt()))
                            val textCol = Color(MonoPublishRenderer.parseHexIntSafe(el.textColorHex, 0xFF171717.toInt()))
                            val borderCol = if (isSelected) colors.accent else if (isOverflow) colors.danger else Color(MonoPublishRenderer.parseHexIntSafe(el.borderHex, 0xFFCBD5E1.toInt()))
                            val shape = if (el.kind == PublishBoxKind.SHAPE_CIRCLE) CircleShape else RoundedCornerShape(4.dp)

                            Surface(
                                color = fillCol,
                                shape = shape,
                                border = BorderStroke(if (isSelected) 2.dp else el.borderWidthPt.dp, borderCol),
                                modifier = Modifier
                                    .offset { IntOffset(dragX.roundToInt(), dragY.roundToInt()) }
                                    .size(elWidthDp, elHeightDp)
                                    .alpha(el.opacity.coerceIn(0.15f, 1f))
                                    .graphicsLayer { rotationZ = el.rotationDeg }
                                    .clickable {
                                        if (isSelected) inspectingElement = el else selectedElementId = el.id
                                    }
                                    .pointerInput(el.id, boxWpx, boxHpx, pubDoc.snapToGrid) {
                                        detectDragGestures(
                                            onDragStart = { selectedElementId = el.id },
                                            onDragEnd = {
                                                var newXr = (dragX / boxWpx).coerceIn(0f, (1f - el.wRatio).coerceAtLeast(0.05f))
                                                var newYr = (dragY / boxHpx).coerceIn(0f, (1f - el.hRatio).coerceAtLeast(0.05f))
                                                if (pubDoc.snapToGrid) {
                                                    newXr = (newXr * 40f).roundToInt() / 40f
                                                    newYr = (newYr * 40f).roundToInt() / 40f
                                                }
                                                persistDoc(pubDoc.copy(elements = pubDoc.elements.map {
                                                    if (it.id == el.id) it.copy(xRatio = newXr, yRatio = newYr) else it
                                                }))
                                            }
                                        ) { change, dragAmount ->
                                            change.consume()
                                            dragX = (dragX + dragAmount.x).coerceIn(0f, (boxWpx * (1f - el.wRatio)).coerceAtLeast(0f))
                                            dragY = (dragY + dragAmount.y).coerceIn(0f, (boxHpx * (1f - el.hRatio)).coerceAtLeast(0f))
                                        }
                                    }
                            ) {
                                Box(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                                    when (el.kind) {
                                        PublishBoxKind.IMAGE -> {
                                            val bmp by produceState<Bitmap?>(initialValue = null, el.imagePath) {
                                                value = withContext(Dispatchers.IO) {
                                                    el.imagePath?.let { MonoBitmapUtils.decodeSampledBitmap(it, 1024, 1024) }
                                                }
                                            }
                                            if (bmp != null) {
                                                Image(
                                                    bitmap = bmp!!.asImageBitmap(),
                                                    contentDescription = el.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize().graphicsLayer {
                                                        scaleX = el.cropZoom
                                                        scaleY = el.cropZoom
                                                    }
                                                )
                                            } else {
                                                Text("Tap to pick photo", fontSize = 10.sp, color = textCol, modifier = Modifier.align(Alignment.Center))
                                            }
                                        }
                                        PublishBoxKind.TABLE -> {
                                            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                el.tableRows.take(5).forEachIndexed { rIdx, row ->
                                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                        row.take(4).forEach { cell ->
                                                            Text(
                                                                text = cell,
                                                                fontSize = 8.sp,
                                                                fontWeight = if (rIdx == 0) FontWeight.Bold else FontWeight.Normal,
                                                                color = textCol,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                                modifier = Modifier.weight(1f)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        PublishBoxKind.CHART -> {
                                            val vals = el.chartValues.ifEmpty { listOf(30f, 65f, 90f) }
                                            val maxV = (vals.maxOrNull() ?: 100f).coerceAtLeast(1f)
                                            val accentCol = Color(MonoPublishRenderer.parseHexIntSafe(el.accentHex, 0xFF2D55E5.toInt()))
                                            Column(modifier = Modifier.fillMaxSize()) {
                                                Text(el.text.ifBlank { el.title }, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = textCol, maxLines = 1)
                                                Row(
                                                    modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 4.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalAlignment = Alignment.Bottom
                                                ) {
                                                    vals.forEach { v ->
                                                        Box(
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .fillMaxHeight((v / maxV).coerceIn(0.1f, 1f))
                                                                .background(accentCol, RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        else -> {
                                            val ff = when (el.fontFamily) {
                                                "Serif" -> FontFamily.Serif
                                                "Mono" -> FontFamily.Monospace
                                                else -> FontFamily.SansSerif
                                            }
                                            Text(
                                                text = displayCopy,
                                                fontSize = (el.fontSizePt * 0.72f * zoomScale).sp,
                                                fontFamily = ff,
                                                fontWeight = if (el.bold) FontWeight.Bold else FontWeight.Normal,
                                                fontStyle = if (el.italic) FontStyle.Italic else FontStyle.Normal,
                                                color = textCol,
                                                textAlign = if (el.kind == PublishBoxKind.WORDART || el.kind == PublishBoxKind.SHAPE_CIRCLE) TextAlign.Center else TextAlign.Start,
                                                modifier = if (el.kind == PublishBoxKind.WORDART || el.kind == PublishBoxKind.SHAPE_CIRCLE) {
                                                    Modifier.align(Alignment.Center)
                                                } else Modifier.fillMaxSize()
                                            )
                                        }
                                    }

                                    if (el.linkedNextId != null) {
                                        Icon(
                                            Icons.Outlined.Link,
                                            contentDescription = "Linked text flow",
                                            tint = colors.accent,
                                            modifier = Modifier.align(Alignment.BottomEnd).size(12.dp)
                                        )
                                    }
                                    if (isOverflow) {
                                        Text(
                                            "...",
                                            color = Color.White,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.align(Alignment.BottomEnd).background(colors.danger, RoundedCornerShape(3.dp)).padding(horizontal = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Page Navigator Strip
        Surface(color = colors.secondaryBackground, border = BorderStroke(1.dp, colors.border)) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                pubDoc.pages.forEachIndexed { idx, pg ->
                    FilterChip(
                        selected = activePageIndex == idx,
                        onClick = { activePageIndex = idx; selectedElementId = null },
                        label = { Text("Pg ${idx + 1}: ${pg.label}") }
                    )
                }
                OutlinedButton(onClick = {
                    val newPg = PublishPage(label = "Page ${pubDoc.pages.size + 1}")
                    persistDoc(pubDoc.copy(pages = pubDoc.pages + newPg))
                    activePageIndex = pubDoc.pages.size
                }) { Text("+ Page") }
                OutlinedButton(onClick = {
                    val dupPg = currentPage.copy(id = UUID.randomUUID().toString(), label = "${currentPage.label} Copy")
                    val dupEls = pubDoc.elements.filter { it.pageId == currentPage.id }.map {
                        it.copy(id = UUID.randomUUID().toString(), pageId = dupPg.id, linkedNextId = null)
                    }
                    persistDoc(pubDoc.copy(pages = pubDoc.pages + dupPg, elements = pubDoc.elements + dupEls))
                    activePageIndex = pubDoc.pages.size
                }) { Text("Duplicate") }
                if (pubDoc.pages.size > 1) {
                    OutlinedButton(onClick = {
                        val remainingPages = pubDoc.pages.filterNot { it.id == currentPage.id }
                        val remainingEls = pubDoc.elements.filterNot { it.pageId == currentPage.id }
                        persistDoc(pubDoc.copy(pages = remainingPages, elements = remainingEls))
                        activePageIndex = activePageIndex.coerceAtMost(remainingPages.lastIndex)
                        selectedElementId = null
                    }) { Text("Delete Pg") }
                }
            }
        }
    }

    // Dialogs
    if (showCreateWsDialog) {
        var newTitle by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateWsDialog = false },
            title = { Text("New Publication") },
            text = { OutlinedTextField(value = newTitle, onValueChange = { newTitle = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                Button(onClick = {
                    val clean = newTitle.trim().ifEmpty { "Publication ${workspaces.size + 1}" }
                    val id = UUID.randomUUID().toString()
                    val doc = PublishTemplateCatalog.templates().first().builder(clean)
                    scope.launch {
                        suiteRepository.upsertWorkspace(SuiteWorkspaceEntity(id, "PUBLISHER", clean, System.currentTimeMillis(), pubAdapter.toJson(doc)))
                        selectedWsId = id
                        activePageIndex = 0
                    }
                    showCreateWsDialog = false
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateWsDialog = false }) { Text("Cancel") } }
        )
    }

    if (showTemplatesDialog) {
        PublishTemplateGalleryDialog(
            currentTitle = currentWs?.title ?: "Publication",
            onDismiss = { showTemplatesDialog = false },
            onApplyTemplate = { doc, tplName ->
                persistDoc(doc)
                activePageIndex = 0
                selectedElementId = null
                statusNotice = "Applied \"$tplName\" template."
            }
        )
    }

    inspectingElement?.let { el ->
        val candidates = pubDoc.elements.filter {
            it.pageId == el.pageId && it.id != el.id && (it.kind == PublishBoxKind.TEXT_BOX || it.kind == PublishBoxKind.LINKED_TEXT_BOX)
        }
        PublishElementInspectorDialog(
            element = el,
            samePageLinkCandidates = candidates,
            onPickImage = {
                selectedElementId = el.id
                pickPhotoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onDismiss = { inspectingElement = null },
            onSave = { updatedEl ->
                persistDoc(pubDoc.copy(elements = pubDoc.elements.map { if (it.id == updatedEl.id) updatedEl else it }))
            }
        )
    }

    if (showPageSetupDialog) {
        PublishPageSetupDialog(
            doc = pubDoc,
            onDismiss = { showPageSetupDialog = false },
            onSave = { persistDoc(it) }
        )
    }

    if (showPreflightDialog) {
        PublishPreflightAndSpellDialog(
            doc = pubDoc,
            onSelectElement = { el ->
                val pIdx = pubDoc.pages.indexOfFirst { it.id == el.pageId }
                if (pIdx >= 0) activePageIndex = pIdx
                selectedElementId = el.id
                inspectingElement = el
            },
            onDismiss = { showPreflightDialog = false }
        )
    }

    if (showMailMergeDialog) {
        PublishMailMergeDialog(
            doc = pubDoc,
            monoRepository = monoRepository,
            suiteRepository = suiteRepository,
            onApplyMerged = { merged, count ->
                persistDoc(merged)
                activePageIndex = 0
                statusNotice = "Merged $count records across ${merged.pages.size} pages."
            },
            onDismiss = { showMailMergeDialog = false }
        )
    }

    if (showExportDialog) {
        PublishExportAndSecurityDialog(
            doc = pubDoc,
            onExportPdf = { marks ->
                pendingPdfMarks = marks
                exportPdfLauncher.launch("${currentWs?.title ?: "Publication"}.pdf")
            },
            onExportPngZip = { marks ->
                pendingPngMarks = marks
                exportPngZipLauncher.launch("${currentWs?.title ?: "Publication"}_pages.zip")
            },
            onExportMopub = {
                exportMopubLauncher.launch("${currentWs?.title ?: "Publication"}.mopub.zip")
            },
            onImportMopub = {
                importMopubLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
            },
            onPrint = { marks ->
                val baos = ByteArrayOutputStream()
                if (MonoPublishRenderer.exportToPdf(pubDoc, baos, marks)) {
                    MonoPrintHelper.printPdfBytes(context, currentWs?.title ?: "MonoPublish", "publication.pdf", baos.toByteArray())
                }
            },
            onUpdatePasswordHash = { hash ->
                persistDoc(pubDoc.copy(passwordHash = hash), pushUndo = false)
                currentWs?.let { if (hash != null) unlockedDocIds = unlockedDocIds + it.id }
                statusNotice = if (hash != null) "Publication password protected." else "Password protection removed."
            },
            onDismiss = { showExportDialog = false }
        )
    }
}

private fun migrateLegacyPublisher(legacy: PublisherDocData): PublishDocument {
    val pages = (1..legacy.pageCount.coerceAtLeast(1)).map { idx -> PublishPage(label = "Page $idx") }
    val pageByNum = pages.mapIndexed { idx, p -> (idx + 1) to p.id }.toMap()
    val elements = legacy.frames.mapIndexed { idx, f ->
        PublishElement(
            id = f.id,
            pageId = pageByNum[f.pageNumber] ?: pages.first().id,
            kind = PublishBoxKind.TEXT_BOX,
            title = f.heading,
            text = "${f.heading}\n${f.body}",
            xRatio = 0.08f,
            yRatio = (0.10f + (idx % 4) * 0.21f).coerceAtMost(0.75f),
            wRatio = if (f.spanFullWidth) 0.84f else 0.42f,
            hRatio = 0.18f,
            accentHex = f.accentHex,
            zOrder = idx + 1
        )
    }
    return PublishDocument(
        templateName = legacy.template,
        subtitle = legacy.subtitle,
        pages = pages,
        elements = elements
    )
}
