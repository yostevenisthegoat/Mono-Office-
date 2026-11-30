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
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.RotateRight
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoCodeFont
import com.example.monooffice.core.designsystem.MonoEmptyState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun PdfViewerScreen(
    initialUri: Uri?,
    onNavigateBack: () -> Unit
) {
    val colors = LocalMonoColors.current
    val context = LocalContext.current

    BackHandler(onBack = onNavigateBack)

    var pdfUri by remember { mutableStateOf(initialUri) }
    var pageCount by remember { mutableIntStateOf(0) }
    var currentPage by remember { mutableIntStateOf(0) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var rotationDeg by remember { mutableFloatStateOf(0f) }
    var annotateMode by remember { mutableStateOf(false) }
    var renderedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val pageAnnotations = remember { mutableStateMapOf<Int, MutableList<List<Offset>>>() }
    val activeStroke = remember { mutableStateListOf<Offset>() }

    val openPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pdfUri = uri
            currentPage = 0
            pageAnnotations.clear()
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
                pageCount = r.pageCount
                errorMsg = null
            }.onFailure { err ->
                errorMsg = err.message ?: "Unable to open PDF"
                pageCount = 0
            }
        }
        onDispose {
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
            renderer = null
            pfd = null
        }
    }

    LaunchedEffect(renderer, currentPage) {
        val r = renderer ?: return@LaunchedEffect
        if (currentPage !in 0 until r.pageCount) return@LaunchedEffect
        renderedBitmap = withContext(Dispatchers.IO) {
            r.openPage(currentPage).use { page ->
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
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("pdf_back_button")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = colors.primaryText)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Mono PDF", style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                    if (pageCount > 0) {
                        Text(
                            text = "Page ${currentPage + 1} of $pageCount",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoCodeFont),
                            color = colors.secondaryText
                        )
                    }
                }
                IconButton(onClick = { openPdfLauncher.launch(arrayOf("application/pdf")) }, modifier = Modifier.testTag("pdf_open_button")) {
                    Icon(Icons.Outlined.FileOpen, "Open PDF", tint = colors.pdfAccent)
                }
                if (pageCount > 0) {
                    IconButton(onClick = { zoom = (zoom - 0.2f).coerceAtLeast(0.75f) }) {
                        Icon(Icons.Outlined.ZoomOut, "Zoom out", tint = colors.primaryText)
                    }
                    IconButton(onClick = { zoom = (zoom + 0.2f).coerceAtMost(2.5f) }) {
                        Icon(Icons.Outlined.ZoomIn, "Zoom in", tint = colors.primaryText)
                    }
                    IconButton(onClick = { rotationDeg = (rotationDeg + 90f) % 360f }) {
                        Icon(Icons.Outlined.RotateRight, "Rotate page", tint = colors.primaryText)
                    }
                }
            }
        }

        if (pageCount > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = annotateMode,
                    onClick = { annotateMode = !annotateMode },
                    leadingIcon = { Icon(Icons.Outlined.Brush, null, modifier = Modifier.size(16.dp)) },
                    label = { Text(if (annotateMode) "Annotating" else "Highlight Ink") }
                )
                if (annotateMode) {
                    IconButton(onClick = {
                        val list = pageAnnotations[currentPage]
                        if (!list.isNullOrEmpty()) {
                            list.removeAt(list.lastIndex)
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Outlined.Undo, "Undo highlight", tint = colors.primaryText)
                    }
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { if (currentPage > 0) currentPage-- }, enabled = currentPage > 0) {
                    Icon(Icons.Outlined.ChevronLeft, "Previous page", tint = if (currentPage > 0) colors.primaryText else colors.disabledText)
                }
                IconButton(onClick = { if (currentPage < pageCount - 1) currentPage++ }, enabled = currentPage < pageCount - 1) {
                    Icon(Icons.Outlined.ChevronRight, "Next page", tint = if (currentPage < pageCount - 1) colors.primaryText else colors.disabledText)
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
                    title = "Local PDF Workspace",
                    subtitle = "Open any PDF stored on your device via Android Storage Access Framework. Zero cloud uploads.",
                    actionLabel = "Open Local PDF",
                    onAction = { openPdfLauncher.launch(arrayOf("application/pdf")) },
                    actionTestTag = "pdf_empty_open_button"
                )
            } else {
                val aspect = bmp.width.toFloat() / bmp.height.coerceAtLeast(1)
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction = zoom.coerceAtMost(1f))
                        .aspectRatio(aspect)
                        .graphicsLayer {
                            scaleX = if (zoom > 1f) zoom else 1f
                            scaleY = if (zoom > 1f) zoom else 1f
                            rotationZ = rotationDeg
                        }
                        .border(1.dp, colors.border, RoundedCornerShape(4.dp))
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "PDF Page ${currentPage + 1}",
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize()
                    )
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (annotateMode) {
                                    Modifier.pointerInput(currentPage) {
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
                                                    val list = pageAnnotations.getOrPut(currentPage) { mutableListOf() }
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
                        pageAnnotations[currentPage]?.forEach { drawPoly(it) }
                        if (activeStroke.size >= 2) drawPoly(activeStroke)
                    }
                }
            }
        }
    }
}
