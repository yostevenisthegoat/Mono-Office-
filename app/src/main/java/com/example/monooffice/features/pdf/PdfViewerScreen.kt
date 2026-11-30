package com.example.monooffice.features.pdf

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.CallMerge
import androidx.compose.material.icons.outlined.CallSplit
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.monooffice.core.database.PdfSignatureEntity
import com.example.monooffice.core.database.SuiteRepository
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoCodeFont
import com.example.monooffice.core.designsystem.MonoCollapsibleRibbon
import com.example.monooffice.core.designsystem.MonoEmptyState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun PdfViewerScreen(
    initialUri: Uri?,
    suiteRepository: SuiteRepository? = null,
    onNavigateBack: () -> Unit
) {
    val colors = LocalMonoColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    BackHandler(onBack = onNavigateBack)

    var pdfUri by remember { mutableStateOf(initialUri) }
    var totalSourcePages by remember { mutableIntStateOf(0) }
    var pageOrder by remember { mutableStateOf<List<Int>>(emptyList()) }
    var currentSlot by remember { mutableIntStateOf(0) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var annotateMode by remember { mutableStateOf(false) }
    var ribbonExpanded by remember { mutableStateOf(true) }
    var ribbonTab by remember { mutableStateOf("Annotate") }
    var renderedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    var showSplitDialog by remember { mutableStateOf(false) }
    var showOrganizerDialog by remember { mutableStateOf(false) }
    var showSignatureDialog by remember { mutableStateOf(false) }
    var showFormTextDialog by remember { mutableStateOf(false) }

    var pendingMergeUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var pendingExtractRange by remember { mutableStateOf<IntRange?>(null) }

    val pageAnnotations = remember { mutableStateMapOf<Int, MutableList<List<Offset>>>() }
    val pageRotations = remember { mutableStateMapOf<Int, Float>() }
    val stampedSignatures = remember { mutableStateListOf<PdfStampedSignature>() }
    val formTextOverlays = remember { mutableStateListOf<PdfFormTextBox>() }
    val activeStroke = remember { mutableStateListOf<Offset>() }

    val savedSignatures by (suiteRepository?.allPdfSignatures ?: flowOf(emptyList()))
        .collectAsState(initial = emptyList())

    val activeSourcePage = pageOrder.getOrNull(currentSlot) ?: 0
    val activeRotation = pageRotations[activeSourcePage] ?: 0f

    val openPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pdfUri = uri
            currentSlot = 0
            pageAnnotations.clear()
            pageRotations.clear()
            stampedSignatures.clear()
            formTextOverlays.clear()
            statusBanner = null
        }
    }

    val saveFlattenedLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { outUri ->
        val src = pdfUri ?: return@rememberLauncherForActivityResult
        if (outUri == null) return@rememberLauncherForActivityResult
        scope.launch {
            statusBanner = "Exporting PDF..."
            val result = withContext(Dispatchers.IO) {
                context.contentResolver.openOutputStream(outUri)?.use { os ->
                    PdfProEngine.exportTransformedPdf(
                        context = context,
                        sourceUri = src,
                        pageOrder = pageOrder,
                        pageRotations = pageRotations.toMap(),
                        inkAnnotations = pageAnnotations.mapValues { it.value.toList() },
                        stampedSignatures = stampedSignatures.toList(),
                        formTextOverlays = formTextOverlays.toList(),
                        output = os
                    )
                } ?: Result.failure(IllegalStateException("Unable to open output stream"))
            }
            statusBanner = result.fold(
                onSuccess = { count -> "Saved flattened PDF ($count page${if (count == 1) "" else "s"})" },
                onFailure = { err -> "Export failed: ${err.message}" }
            )
        }
    }

    val saveExtractLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { outUri ->
        val src = pdfUri ?: return@rememberLauncherForActivityResult
        val range = pendingExtractRange ?: return@rememberLauncherForActivityResult
        pendingExtractRange = null
        if (outUri == null) return@rememberLauncherForActivityResult
        scope.launch {
            statusBanner = "Extracting pages..."
            val subsetOrder = range.map { it - 1 }
            val result = withContext(Dispatchers.IO) {
                context.contentResolver.openOutputStream(outUri)?.use { os ->
                    PdfProEngine.exportTransformedPdf(
                        context = context,
                        sourceUri = src,
                        pageOrder = subsetOrder,
                        pageRotations = pageRotations.toMap(),
                        inkAnnotations = pageAnnotations.mapValues { it.value.toList() },
                        stampedSignatures = stampedSignatures.toList(),
                        formTextOverlays = formTextOverlays.toList(),
                        output = os
                    )
                } ?: Result.failure(IllegalStateException("Unable to open output stream"))
            }
            statusBanner = result.fold(
                onSuccess = { count -> "Extracted $count page(s) to PDF" },
                onFailure = { err -> "Extract failed: ${err.message}" }
            )
        }
    }

    val saveMergeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { outUri ->
        val uris = pendingMergeUris
        pendingMergeUris = emptyList()
        if (outUri == null || uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            statusBanner = "Merging ${uris.size} PDFs..."
            val result = withContext(Dispatchers.IO) {
                context.contentResolver.openOutputStream(outUri)?.use { os ->
                    PdfProEngine.mergePdfs(context, uris, os)
                } ?: Result.failure(IllegalStateException("Unable to create merged PDF"))
            }
            result.onSuccess { count ->
                pdfUri = outUri
                currentSlot = 0
                pageAnnotations.clear()
                pageRotations.clear()
                stampedSignatures.clear()
                formTextOverlays.clear()
                statusBanner = "Merged ${uris.size} files ($count pages) and opened result"
            }.onFailure { err ->
                statusBanner = "Merge failed: ${err.message}"
            }
        }
    }

    val pickMergePdfsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            pendingMergeUris = uris
            saveMergeLauncher.launch("MonoOffice_Merged.pdf")
        }
    }

    var pfd by remember { mutableStateOf<ParcelFileDescriptor?>(null) }
    var renderer by remember { mutableStateOf<PdfRenderer?>(null) }

    DisposableEffect(pdfUri) {
        val uri = pdfUri
        if (uri != null) {
            runCatching {
                val fd = context.contentResolver.openFileDescriptor(uri, "r")
                    ?: error("Could not open PDF descriptor")
                val r = PdfRenderer(fd)
                pfd = fd
                renderer = r
                totalSourcePages = r.pageCount
                pageOrder = (0 until r.pageCount).toList()
                currentSlot = 0
                errorMsg = null
            }.onFailure { err ->
                errorMsg = err.message ?: "Unable to open PDF"
                totalSourcePages = 0
                pageOrder = emptyList()
            }
        }
        onDispose {
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
            renderer = null
            pfd = null
        }
    }

    LaunchedEffect(renderer, activeSourcePage, pageOrder.size) {
        val r = renderer ?: return@LaunchedEffect
        if (activeSourcePage !in 0 until r.pageCount) return@LaunchedEffect
        renderedBitmap = withContext(Dispatchers.IO) {
            r.openPage(activeSourcePage).use { page ->
                val scale = 2
                val bmp = Bitmap.createBitmap(page.width * scale, page.height * scale, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(android.graphics.Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bmp
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Surface(color = colors.secondaryBackground, border = BorderStroke(1.dp, colors.border)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("pdf_back_button")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = colors.primaryText)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Mono PDF Pro", style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                    if (pageOrder.isNotEmpty()) {
                        Text(
                            text = "Page ${currentSlot + 1} of ${pageOrder.size} (Src #${activeSourcePage + 1})",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoCodeFont),
                            color = colors.secondaryText
                        )
                    }
                }
                IconButton(
                    onClick = { pickMergePdfsLauncher.launch(arrayOf("application/pdf")) },
                    modifier = Modifier.testTag("pdf_merge_button")
                ) {
                    Icon(Icons.Outlined.CallMerge, "Merge PDFs", tint = colors.primaryText)
                }
                IconButton(
                    onClick = { openPdfLauncher.launch(arrayOf("application/pdf")) },
                    modifier = Modifier.testTag("pdf_open_button")
                ) {
                    Icon(Icons.Outlined.FileOpen, "Open PDF", tint = colors.pdfAccent)
                }
                if (pageOrder.isNotEmpty()) {
                    IconButton(
                        onClick = { saveFlattenedLauncher.launch("MonoPDF_Edited.pdf") },
                        modifier = Modifier.testTag("pdf_export_button")
                    ) {
                        Icon(Icons.Outlined.Download, "Save Flattened PDF", tint = colors.pdfAccent)
                    }
                }
            }
        }

        if (pageOrder.isNotEmpty()) {
            MonoCollapsibleRibbon(
                tabs = listOf("Annotate", "Pages"),
                activeTab = ribbonTab,
                tabLabel = { it },
                accentColor = colors.pdfAccent,
                expanded = ribbonExpanded,
                onToggleExpanded = { ribbonExpanded = !ribbonExpanded },
                onSelectTab = { ribbonTab = it }
            ) { tab ->
                when (tab) {
                    "Annotate" -> {
                        FilterChip(
                            selected = annotateMode,
                            onClick = { annotateMode = !annotateMode },
                            leadingIcon = { Icon(Icons.Outlined.Brush, null, modifier = Modifier.size(16.dp)) },
                            label = { Text(if (annotateMode) "Ink On" else "Ink") }
                        )
                        if (annotateMode) {
                            IconButton(onClick = {
                                val list = pageAnnotations[activeSourcePage]
                                if (!list.isNullOrEmpty()) list.removeAt(list.lastIndex)
                            }) {
                                Icon(Icons.AutoMirrored.Outlined.Undo, "Undo highlight", tint = colors.primaryText)
                            }
                        }
                        FilterChip(
                            selected = false,
                            onClick = { showSignatureDialog = true },
                            leadingIcon = { Icon(Icons.Outlined.Draw, null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Sign") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = { showFormTextDialog = true },
                            leadingIcon = { Icon(Icons.Outlined.TextFields, null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Fill Text") }
                        )
                    }
                    "Pages" -> {
                        FilterChip(
                            selected = false,
                            onClick = { showOrganizerDialog = true },
                            leadingIcon = { Icon(Icons.Outlined.Layers, null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Organize") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = { showSplitDialog = true },
                            leadingIcon = { Icon(Icons.Outlined.CallSplit, null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Split") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                val next = ((activeRotation + 90f) % 360f)
                                pageRotations[activeSourcePage] = next
                            },
                            leadingIcon = { Icon(Icons.Outlined.RotateRight, null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Rotate") }
                        )
                    }
                }
            }

            // Compact page pager + zoom strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { zoom = (zoom - 0.2f).coerceAtLeast(0.75f) }) {
                    Icon(Icons.Outlined.ZoomOut, "Zoom out", tint = colors.primaryText)
                }
                Text(
                    "${(zoom * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoCodeFont),
                    color = colors.secondaryText
                )
                IconButton(onClick = { zoom = (zoom + 0.2f).coerceAtMost(2.5f) }) {
                    Icon(Icons.Outlined.ZoomIn, "Zoom in", tint = colors.primaryText)
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { if (currentSlot > 0) currentSlot-- }, enabled = currentSlot > 0) {
                    Icon(Icons.Outlined.ChevronLeft, "Previous page", tint = if (currentSlot > 0) colors.primaryText else colors.disabledText)
                }
                IconButton(onClick = { if (currentSlot < pageOrder.lastIndex) currentSlot++ }, enabled = currentSlot < pageOrder.lastIndex) {
                    Icon(Icons.Outlined.ChevronRight, "Next page", tint = if (currentSlot < pageOrder.lastIndex) colors.primaryText else colors.disabledText)
                }
            }
        }

        statusBanner?.let { msg ->
            Surface(color = colors.pdfAccent.copy(alpha = 0.14f), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(msg, style = MaterialTheme.typography.labelSmall, color = colors.primaryText, modifier = Modifier.weight(1f))
                    Text(
                        "Dismiss",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.pdfAccent,
                        modifier = Modifier.clickable { statusBanner = null }
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            val bmp = renderedBitmap
            if (errorMsg != null) {
                MonoEmptyState(
                    icon = Icons.Outlined.PictureAsPdf,
                    title = "Could not open PDF",
                    subtitle = errorMsg!!,
                    actionLabel = "Select Another PDF",
                    onAction = { openPdfLauncher.launch(arrayOf("application/pdf")) }
                )
            } else if (bmp == null) {
                MonoEmptyState(
                    icon = Icons.Outlined.PictureAsPdf,
                    title = "Mono PDF Pro Workspace",
                    subtitle = "Open, sign, fill forms, split/extract, reorder, or merge multiple local PDFs directly on your device.",
                    actionLabel = "Open Local PDF",
                    onAction = { openPdfLauncher.launch(arrayOf("application/pdf")) },
                    actionTestTag = "pdf_empty_open_button"
                )
            } else {
                val aspect = bmp.width.toFloat() / bmp.height.coerceAtLeast(1)
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth(fraction = zoom.coerceAtMost(1f))
                        .aspectRatio(aspect)
                        .graphicsLayer {
                            scaleX = if (zoom > 1f) zoom else 1f
                            scaleY = if (zoom > 1f) zoom else 1f
                            rotationZ = activeRotation
                        }
                        .border(1.dp, colors.border, RoundedCornerShape(4.dp))
                ) {
                    val containerW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                    val containerH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "PDF Page ${currentSlot + 1}",
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Ink strokes canvas
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (annotateMode) {
                                    Modifier.pointerInput(activeSourcePage) {
                                        detectDragGestures(
                                            onDragStart = { off ->
                                                activeStroke.clear()
                                                activeStroke.add(Offset(off.x / size.width, off.y / size.height))
                                            },
                                            onDrag = { ch, _ ->
                                                ch.consume()
                                                activeStroke.add(Offset(ch.position.x / size.width, ch.position.y / size.height))
                                            },
                                            onDragEnd = {
                                                if (activeStroke.size >= 2) {
                                                    val list = pageAnnotations.getOrPut(activeSourcePage) { mutableListOf() }
                                                    list.add(activeStroke.toList())
                                                }
                                                activeStroke.clear()
                                            }
                                        )
                                    }
                                } else Modifier
                            )
                    ) {
                        val drawPoly: (List<Offset>) -> Unit = { pts ->
                            if (pts.size >= 2) {
                                val path = Path().apply {
                                    moveTo(pts[0].x * size.width, pts[0].y * size.height)
                                    for (i in 1 until pts.size) {
                                        lineTo(pts[i].x * size.width, pts[i].y * size.height)
                                    }
                                }
                                drawPath(
                                    path = path,
                                    color = Color(0x66FACC15),
                                    style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                        }
                        pageAnnotations[activeSourcePage]?.forEach { drawPoly(it) }
                        if (activeStroke.size >= 2) drawPoly(activeStroke)
                    }

                    // Draggable Stamped Signatures on active page
                    stampedSignatures.filter { it.pageIndex == activeSourcePage }.forEach { sig ->
                        val boxW = with(density) { (containerW * sig.widthRatio).toDp() }
                        val boxH = with(density) { (containerH * sig.heightRatio).toDp() }
                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset((sig.xRatio * containerW).roundToInt(), (sig.yRatio * containerH).roundToInt())
                                }
                                .size(boxW, boxH)
                                .border(1.dp, colors.pdfAccent.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                                .pointerInput(sig.id) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        val idx = stampedSignatures.indexOfFirst { it.id == sig.id }
                                        if (idx >= 0) {
                                            val cur = stampedSignatures[idx]
                                            stampedSignatures[idx] = cur.copy(
                                                xRatio = (cur.xRatio + dragAmount.x / containerW).coerceIn(0f, 1f - cur.widthRatio),
                                                yRatio = (cur.yRatio + dragAmount.y / containerH).coerceIn(0f, 1f - cur.heightRatio)
                                            )
                                        }
                                    }
                                }
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                sig.strokes.forEach { pts ->
                                    if (pts.size >= 2) {
                                        val p = Path().apply {
                                            moveTo(pts[0].x * size.width, pts[0].y * size.height)
                                            for (i in 1 until pts.size) lineTo(pts[i].x * size.width, pts[i].y * size.height)
                                        }
                                        drawPath(p, Color(0xFF12245C), style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                                    }
                                }
                            }
                            Icon(
                                Icons.Outlined.Close,
                                contentDescription = "Remove signature",
                                tint = colors.danger,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(16.dp)
                                    .clickable { stampedSignatures.removeAll { it.id == sig.id } }
                            )
                        }
                    }

                    // Draggable Form Text Boxes on active page
                    formTextOverlays.filter { it.pageIndex == activeSourcePage }.forEach { box ->
                        Surface(
                            color = Color.White.copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, colors.pdfAccent.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier
                                .offset {
                                    IntOffset((box.xRatio * containerW).roundToInt(), (box.yRatio * containerH).roundToInt())
                                }
                                .pointerInput(box.id) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        val idx = formTextOverlays.indexOfFirst { it.id == box.id }
                                        if (idx >= 0) {
                                            val cur = formTextOverlays[idx]
                                            formTextOverlays[idx] = cur.copy(
                                                xRatio = (cur.xRatio + dragAmount.x / containerW).coerceIn(0f, 0.88f),
                                                yRatio = (cur.yRatio + dragAmount.y / containerH).coerceIn(0f, 0.92f)
                                            )
                                        }
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(box.text, style = MaterialTheme.typography.bodySmall, color = Color(0xFF141826))
                                Icon(
                                    Icons.Outlined.Close,
                                    contentDescription = "Remove text",
                                    tint = colors.danger,
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clickable { formTextOverlays.removeAll { it.id == box.id } }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSplitDialog && totalSourcePages > 0) {
        PdfSplitExtractDialog(
            totalPages = totalSourcePages,
            onDismiss = { showSplitDialog = false },
            onExportRange = { s, e ->
                showSplitDialog = false
                pendingExtractRange = s..e
                saveExtractLauncher.launch("MonoPDF_Pages_${s}_to_${e}.pdf")
            }
        )
    }

    if (showOrganizerDialog && pageOrder.isNotEmpty()) {
        PdfPageOrganizerDialog(
            pageOrder = pageOrder,
            pageRotations = pageRotations.toMap(),
            onMoveUp = { slot ->
                if (slot > 0) {
                    val m = pageOrder.toMutableList()
                    val item = m.removeAt(slot)
                    m.add(slot - 1, item)
                    pageOrder = m
                    if (currentSlot == slot) currentSlot--
                }
            },
            onMoveDown = { slot ->
                if (slot < pageOrder.lastIndex) {
                    val m = pageOrder.toMutableList()
                    val item = m.removeAt(slot)
                    m.add(slot + 1, item)
                    pageOrder = m
                    if (currentSlot == slot) currentSlot++
                }
            },
            onRotatePage = { origIdx ->
                pageRotations[origIdx] = ((pageRotations[origIdx] ?: 0f) + 90f) % 360f
            },
            onDeletePage = { slot ->
                if (pageOrder.size > 1) {
                    val m = pageOrder.toMutableList()
                    m.removeAt(slot)
                    pageOrder = m
                    currentSlot = currentSlot.coerceIn(0, m.lastIndex)
                }
            },
            onJumpToSlot = { slot -> currentSlot = slot },
            onResetOrder = {
                pageOrder = (0 until totalSourcePages).toList()
                currentSlot = 0
            },
            onDismiss = { showOrganizerDialog = false }
        )
    }

    if (showSignatureDialog) {
        PdfSignaturePadDialog(
            savedSignatures = savedSignatures,
            onSaveSignature = { name, strokes ->
                val repo = suiteRepository
                if (repo != null) {
                    scope.launch {
                        repo.upsertPdfSignature(
                            PdfSignatureEntity(
                                id = java.util.UUID.randomUUID().toString(),
                                name = name,
                                strokesJson = PdfProEngine.encodeSignatureStrokes(strokes)
                            )
                        )
                    }
                }
            },
            onStampSignature = { name, strokes ->
                stampedSignatures.add(
                    PdfStampedSignature(
                        pageIndex = activeSourcePage,
                        name = name,
                        strokes = strokes
                    )
                )
                showSignatureDialog = false
                statusBanner = "Signature placed on page — drag to reposition"
            },
            onDeleteSavedSignature = { id ->
                suiteRepository?.let { repo ->
                    scope.launch { repo.deletePdfSignature(id) }
                }
            },
            onDismiss = { showSignatureDialog = false }
        )
    }

    if (showFormTextDialog) {
        PdfFormTextDialog(
            onAddText = { txt ->
                formTextOverlays.add(PdfFormTextBox(pageIndex = activeSourcePage, text = txt))
                showFormTextDialog = false
                statusBanner = "Form text placed — drag to position"
            },
            onDismiss = { showFormTextDialog = false }
        )
    }
}
