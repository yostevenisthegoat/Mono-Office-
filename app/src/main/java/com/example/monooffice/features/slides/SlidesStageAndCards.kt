package com.example.monooffice.features.slides

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoCodeFont
import com.example.monooffice.core.designsystem.MonoToolbarToggle
import com.example.monooffice.core.media.MonoBitmapUtils
import com.example.monooffice.engines.monoslide.MonoSlide
import com.example.monooffice.engines.monoslide.SlideDeckTheme
import com.example.monooffice.engines.monoslide.SlideElementKind
import com.example.monooffice.engines.monoslide.SlideElementModel
import com.example.monooffice.engines.monoslide.SlideMasterConfig
import com.example.monooffice.engines.monoslide.SlideSizePreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun SlideThumbnailCard(
    index: Int,
    slide: MonoSlide,
    theme: SlideDeckTheme,
    sizePreset: SlideSizePreset,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMonoColors.current
    val bg = parseSlideHex(slide.backgroundColorHex ?: theme.bgHex)
    val fg = parseSlideHex(theme.textHex)
    val previewTitle = slide.elements.firstOrNull { it.text.isNotBlank() }?.text
        ?: slide.title.ifBlank { "Slide ${index + 1}" }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bg,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) colors.slidesAccent else colors.border
        ),
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(sizePreset.aspectRatio.coerceIn(0.5f, 2.2f))
            .alpha(if (slide.isHidden) 0.52f else 1f)
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(7.dp)) {
            Text(
                text = previewTitle,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (slide.isHidden) "${index + 1} • Hidden" else "${index + 1}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoCodeFont, fontSize = 10.sp),
                color = fg.copy(alpha = 0.65f),
                modifier = Modifier.align(Alignment.BottomEnd)
            )
        }
    }
}

@Composable
fun SlideStageCanvas(
    slide: MonoSlide,
    theme: SlideDeckTheme,
    master: SlideMasterConfig,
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

    val bgBitmap by produceState<Bitmap?>(initialValue = null, slide.backgroundImagePath) {
        value = withContext(Dispatchers.IO) {
            MonoBitmapUtils.decodeSampledBitmap(slide.backgroundImagePath, 1024, 1024)
        }
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
        tonalElevation = 2.dp,
        modifier = modifier.clickable { onSelectElement(null) }
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (grad != null) Modifier.background(Brush.linearGradient(listOf(bg, grad)))
                    else Modifier
                )
        ) {
            val wPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val hPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
            val wDp = maxWidth
            val hDp = maxHeight

            val currentWPx by rememberUpdatedState(wPx)
            val currentHPx by rememberUpdatedState(hPx)
            val currentOnDrag by rememberUpdatedState(onDragElement)

            val loadedBgBitmap = bgBitmap
            if (loadedBgBitmap != null) {
                Image(
                    bitmap = loadedBgBitmap.asImageBitmap(),
                    contentDescription = "Slide background",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().alpha(0.45f)
                )
            }

            if (showGrid) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (size.width > 1f && size.height > 1f) {
                        for (i in 1..3) {
                            val x = size.width * (i / 4f)
                            val y = size.height * (i / 4f)
                            drawLine(fg.copy(alpha = 0.14f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                            drawLine(fg.copy(alpha = 0.14f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                        }
                    }
                }
            }

            if (master.headerBadge.isNotBlank()) {
                Text(
                    text = master.headerBadge,
                    color = accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            slide.elements.sortedBy { it.zOrder }.forEach { elem ->
                key(elem.id) {
                    val isSelected = elem.id == selectedElementId
                    val elemFill = elem.fillColorHex?.let { parseSlideHex(it) } ?: Color.Transparent
                    val elemFg = elem.textColorHex?.let { parseSlideHex(it) } ?: fg
                    val scale = (wDp.value / 560f).coerceIn(0.45f, 1.4f)
                    val xr = if (elem.xRatio.isFinite()) elem.xRatio.coerceIn(0f, 0.95f) else 0.08f
                    val yr = if (elem.yRatio.isFinite()) elem.yRatio.coerceIn(0f, 0.95f) else 0.12f
                    val wr = if (elem.wRatio.isFinite()) elem.wRatio.coerceIn(0.05f, 1f) else 0.4f
                    val hr = if (elem.hRatio.isFinite()) elem.hRatio.coerceIn(0.03f, 1f) else 0.2f
                    val safeFontSp = (if (elem.fontSizeSp.isFinite()) elem.fontSizeSp else 18f).coerceIn(8f, 72f)
                    val safeAlpha = (if (elem.opacity.isFinite()) elem.opacity else 1f).coerceIn(0.1f, 1f)
                    val safeRot = if (elem.rotationDeg.isFinite()) elem.rotationDeg else 0f

                    val shape = if (elem.kind == SlideElementKind.CIRCLE) CircleShape else RoundedCornerShape(4.dp)
                    val transparentBgKind = elem.kind in listOf(
                        SlideElementKind.STAR,
                        SlideElementKind.ARROW,
                        SlideElementKind.MODEL_3D,
                        SlideElementKind.CHART
                    )

                    Box(
                        modifier = Modifier
                            .offset { IntOffset((xr * wPx).roundToInt(), (yr * hPx).roundToInt()) }
                            .width((wDp * wr).coerceAtLeast(16.dp))
                            .height((hDp * hr).coerceAtLeast(10.dp))
                            .rotate(safeRot)
                            .alpha(safeAlpha)
                            .clip(shape)
                            .background(if (transparentBgKind) Color.Transparent else elemFill)
                            .border(
                                width = if (isSelected) 2.dp else 0.dp,
                                color = if (isSelected) accent else Color.Transparent,
                                shape = shape
                            )
                            .clickable { onSelectElement(elem.id) }
                            .pointerInput(elem.id, isSelected) {
                                if (isSelected) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        if (dragAmount.x.isFinite() && dragAmount.y.isFinite()) {
                                            currentOnDrag(dragAmount.x / currentWPx, dragAmount.y / currentHPx)
                                        }
                                    }
                                }
                            }
                            .padding(if (elem.kind == SlideElementKind.IMAGE) 0.dp else 5.dp),
                        contentAlignment = if (elem.kind == SlideElementKind.TEXT_BOX) Alignment.TopStart else Alignment.Center
                    ) {
                        SlideElementContent(
                            elem = elem,
                            elemFg = elemFg,
                            fg = fg,
                            accent = accent,
                            scale = scale,
                            safeFontSp = safeFontSp
                        )
                    }
                }
            }

            if (master.footerText.isNotBlank() || master.showSlideNumber) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = master.footerText,
                        color = fg.copy(alpha = 0.65f),
                        fontSize = 9.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (master.showSlideNumber) {
                        Text(
                            text = "$slideNumber / $totalSlides",
                            color = fg.copy(alpha = 0.65f),
                            fontSize = 9.5.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SlideElementContent(
    elem: SlideElementModel,
    elemFg: Color,
    fg: Color,
    accent: Color,
    scale: Float,
    safeFontSp: Float
) {
    when (elem.kind) {
        SlideElementKind.IMAGE -> {
            val bmp by produceState<Bitmap?>(initialValue = null, elem.imagePath) {
                value = withContext(Dispatchers.IO) {
                    MonoBitmapUtils.decodeSampledBitmap(elem.imagePath, 1024, 1024)
                }
            }
            val loadedBmp = bmp
            if (loadedBmp != null) {
                Image(
                    bitmap = loadedBmp.asImageBitmap(),
                    contentDescription = elem.text.ifBlank { "Slide image" },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text("Image", color = elemFg, fontSize = 11.sp)
            }
        }
        SlideElementKind.STAR -> {
            val starC = elem.fillColorHex?.let { parseSlideHex(it) } ?: accent
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (size.width <= 2f || size.height <= 2f) return@Canvas
                val path = Path()
                val cx = size.width / 2f
                val cy = size.height / 2f
                val outer = (minOf(size.width, size.height) * 0.48f).coerceAtLeast(2f)
                val inner = outer * 0.42f
                for (i in 0 until 10) {
                    val r = if (i % 2 == 0) outer else inner
                    val ang = Math.toRadians((i * 36.0) - 90.0)
                    val px = cx + (r * cos(ang)).toFloat()
                    val py = cy + (r * sin(ang)).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                drawPath(path, color = starC)
            }
        }
        SlideElementKind.ARROW -> {
            val arrowC = elem.fillColorHex?.let { parseSlideHex(it) } ?: accent
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (size.width <= 2f || size.height <= 2f) return@Canvas
                val p = Path().apply {
                    moveTo(0f, size.height * 0.3f)
                    lineTo(size.width * 0.65f, size.height * 0.3f)
                    lineTo(size.width * 0.65f, 0f)
                    lineTo(size.width, size.height * 0.5f)
                    lineTo(size.width * 0.65f, size.height)
                    lineTo(size.width * 0.65f, size.height * 0.7f)
                    lineTo(0f, size.height * 0.7f)
                    close()
                }
                drawPath(p, color = arrowC)
            }
        }
        SlideElementKind.CHART -> {
            val bars = elem.chartData
                .map { if (it.isFinite()) it.coerceAtLeast(0f) else 0f }
                .ifEmpty { listOf(35f, 62f, 48f, 88f, 95f) }
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (size.width <= 2f || size.height <= 2f) return@Canvas
                val maxV = (bars.maxOrNull() ?: 100f).coerceAtLeast(1f)
                val slot = (size.width / bars.size).coerceAtLeast(1f)
                bars.forEachIndexed { idx, v ->
                    val bh = ((v / maxV) * size.height * 0.85f).coerceIn(0f, size.height)
                    drawRect(
                        color = accent,
                        topLeft = Offset(idx * slot + slot * 0.15f, size.height - bh),
                        size = Size((slot * 0.7f).coerceAtLeast(1f), bh)
                    )
                }
            }
        }
        SlideElementKind.MODEL_3D -> {
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (size.width <= 4f || size.height <= 4f) return@Canvas
                val s = (minOf(size.width, size.height) * 0.45f).coerceAtLeast(2f)
                val dx = s * 0.35f
                val dy = s * 0.35f
                val cx = size.width / 2f - s * 0.6f
                val cy = size.height / 2f - s * 0.4f
                drawRect(accent, Offset(cx, cy + dy), Size(s, s), style = Stroke(2.5f))
                drawRect(accent, Offset(cx + dx, cy), Size(s, s), style = Stroke(2.5f))
                drawLine(accent, Offset(cx, cy + dy), Offset(cx + dx, cy), strokeWidth = 2.5f)
                drawLine(accent, Offset(cx + s, cy + dy), Offset(cx + dx + s, cy), strokeWidth = 2.5f)
                drawLine(accent, Offset(cx, cy + dy + s), Offset(cx + dx, cy + s), strokeWidth = 2.5f)
                drawLine(accent, Offset(cx + s, cy + dy + s), Offset(cx + dx + s, cy + s), strokeWidth = 2.5f)
            }
        }
        SlideElementKind.TABLE -> {
            val rows = elem.tableRows.filter { it.isNotEmpty() }.ifEmpty { listOf(listOf("A", "B"), listOf("1", "2")) }
            Column(modifier = Modifier.fillMaxSize().border(1.dp, fg.copy(alpha = 0.5f))) {
                rows.forEach { row ->
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        row.forEach { cell ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .border(0.5.dp, fg.copy(alpha = 0.3f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = cell,
                                    color = elemFg,
                                    fontSize = (10.5f * scale).sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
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
                text = txt,
                color = elemFg,
                fontSize = (safeFontSp * scale).sp,
                fontWeight = if (elem.bold || elem.kind == SlideElementKind.WORDART) FontWeight.Bold else FontWeight.Normal,
                fontStyle = if (elem.italic) FontStyle.Italic else FontStyle.Normal,
                lineHeight = (safeFontSp * 1.25f * scale).sp,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SlidesEditInspectorPanel(
    element: SlideElementModel?,
    speakerNotes: String,
    showNotes: Boolean,
    onUpdateElement: (String?, (SlideElementModel) -> SlideElementModel) -> Unit,
    onNudge: (Float, Float) -> Unit,
    onAlign: (String) -> Unit,
    onLayerOrder: (Boolean) -> Unit,
    onDeleteElement: () -> Unit,
    onUpdateNotes: (String) -> Unit
) {
    val colors = LocalMonoColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("OBJECT INSPECTOR", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)

        if (element == null) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = colors.secondaryBackground,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Tap any object on the slide above to edit text, drag it, or use the D-pad controls. Use Insert to add elements.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                    modifier = Modifier.padding(12.dp)
                )
            }
        } else {
            if (element.kind != SlideElementKind.LINE && element.kind != SlideElementKind.MODEL_3D) {
                OutlinedTextField(
                    value = element.text,
                    onValueChange = { txt -> onUpdateElement("text_${element.id}") { it.copy(text = txt) } },
                    label = { Text(if (element.kind == SlideElementKind.IMAGE) "Alt Text / Caption" else "Element Content") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("slides_element_text_input")
                )
            }

            if (element.kind == SlideElementKind.HYPERLINK) {
                OutlinedTextField(
                    value = element.hyperlinkTarget.orEmpty(),
                    onValueChange = { t -> onUpdateElement("link_${element.id}") { it.copy(hyperlinkTarget = t) } },
                    label = { Text("Target Slide #") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MonoToolbarToggle(
                    icon = Icons.Outlined.FormatBold,
                    label = "Bold",
                    selected = element.bold,
                    onClick = { onUpdateElement(null) { it.copy(bold = !it.bold) } }
                )
                MonoToolbarToggle(
                    icon = Icons.Outlined.FormatItalic,
                    label = "Italic",
                    selected = element.italic,
                    onClick = { onUpdateElement(null) { it.copy(italic = !it.italic) } }
                )
                FilterChip(
                    selected = false,
                    onClick = { onUpdateElement(null) { it.copy(fontSizeSp = (it.fontSizeSp - 2f).coerceAtLeast(10f)) } },
                    label = { Text("A-") },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
                FilterChip(
                    selected = false,
                    onClick = { onUpdateElement(null) { it.copy(fontSizeSp = (it.fontSizeSp + 2f).coerceAtMost(48f)) } },
                    label = { Text("A+") },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
                FilterChip(
                    selected = false,
                    onClick = { onUpdateElement(null) { it.copy(rotationDeg = (it.rotationDeg + 15f) % 360f) } },
                    label = { Text("↻ ${element.rotationDeg.toInt()}°") },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
                FilterChip(
                    selected = false,
                    onClick = { onUpdateElement(null) { it.copy(opacity = if (it.opacity <= 0.4f) 1f else it.opacity - 0.3f) } },
                    label = { Text("α ${(element.opacity * 100).toInt()}%") },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
            }

            Text("POSITION & SIZE", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = false,
                    onClick = { onNudge(-0.04f, 0f) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Outlined.ArrowBack, null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Left") },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
                FilterChip(
                    selected = false,
                    onClick = { onNudge(0f, -0.04f) },
                    leadingIcon = { Icon(Icons.Outlined.ArrowUpward, null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Up") },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
                FilterChip(
                    selected = false,
                    onClick = { onNudge(0f, 0.04f) },
                    leadingIcon = { Icon(Icons.Outlined.ArrowDownward, null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Down") },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
                FilterChip(
                    selected = false,
                    onClick = { onNudge(0.04f, 0f) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Right") },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
                FilterChip(
                    selected = false,
                    onClick = { onUpdateElement(null) { it.copy(wRatio = (it.wRatio + 0.06f).coerceAtMost(0.95f)) } },
                    label = { Text("W+") },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
                FilterChip(
                    selected = false,
                    onClick = { onUpdateElement(null) { it.copy(wRatio = (it.wRatio - 0.06f).coerceAtLeast(0.10f)) } },
                    label = { Text("W-") },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
                FilterChip(
                    selected = false,
                    onClick = { onUpdateElement(null) { it.copy(hRatio = (it.hRatio + 0.06f).coerceAtMost(0.90f)) } },
                    label = { Text("H+") },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
                FilterChip(
                    selected = false,
                    onClick = { onUpdateElement(null) { it.copy(hRatio = (it.hRatio - 0.06f).coerceAtLeast(0.05f)) } },
                    label = { Text("H-") },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(selected = false, onClick = { onAlign("LEFT") }, label = { Text("Align L") }, modifier = Modifier.minimumInteractiveComponentSize())
                FilterChip(selected = false, onClick = { onAlign("CENTER") }, label = { Text("Center") }, modifier = Modifier.minimumInteractiveComponentSize())
                FilterChip(selected = false, onClick = { onAlign("RIGHT") }, label = { Text("Align R") }, modifier = Modifier.minimumInteractiveComponentSize())
                FilterChip(selected = false, onClick = { onLayerOrder(true) }, label = { Text("Front") }, modifier = Modifier.minimumInteractiveComponentSize())
                FilterChip(selected = false, onClick = { onLayerOrder(false) }, label = { Text("Back") }, modifier = Modifier.minimumInteractiveComponentSize())
                FilterChip(
                    selected = false,
                    onClick = onDeleteElement,
                    leadingIcon = { Icon(Icons.Outlined.Delete, null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Remove") },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
            }
        }

        if (showNotes) {
            HorizontalDivider(color = colors.border)
            OutlinedTextField(
                value = speakerNotes,
                onValueChange = onUpdateNotes,
                label = { Text("Speaker Notes") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private fun parseSlideHex(hex: String): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color.Gray)
