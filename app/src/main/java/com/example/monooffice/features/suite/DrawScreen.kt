package com.example.monooffice.features.suite

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.ViewStream
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.monooffice.core.database.DrawConnector
import com.example.monooffice.core.database.DrawDiagramData
import com.example.monooffice.core.database.DrawNode
import com.example.monooffice.core.database.SuiteRepository
import com.example.monooffice.core.database.SuiteWorkspaceEntity
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoSurfaceCard
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.hypot

private val DIAGRAM_TYPES = listOf("Flowchart", "Org Chart", "Mind Map", "UML")
private val NODE_SHAPES = listOf("RECT", "DIAMOND", "CIRCLE", "PILL")
private val NODE_COLORS = listOf("#6B8AFF", "#45B884", "#E39B4B", "#E06C75", "#9D85FF")

@Composable
fun DrawScreen(
    suiteRepository: SuiteRepository,
    onNavigateBack: () -> Unit
) {
    val colors = LocalMonoColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val adapter = remember { suiteRepository.moshi.adapter(DrawDiagramData::class.java) }
    val workspaces by suiteRepository.observeWorkspaces("DRAW").collectAsStateWithLifecycle(initialValue = emptyList())

    BackHandler(onBack = onNavigateBack)

    var selectedWsId by remember { mutableStateOf<String?>(null) }
    var selectedNodeId by remember { mutableStateOf<String?>(null) }
    var connectMode by remember { mutableStateOf(false) }
    var showEditNode by remember { mutableStateOf(false) }
    var showLayersDialog by remember { mutableStateOf(false) }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(workspaces) {
        if (workspaces.isEmpty()) {
            val start = DrawNode(label = "Start", shape = "PILL", xRatio = 0.25f, yRatio = 0.2f)
            val step = DrawNode(label = "Process", shape = "RECT", xRatio = 0.25f, yRatio = 0.5f, colorHex = "#45B884")
            val initial = DrawDiagramData(
                diagramType = "Flowchart",
                nodes = listOf(start, step),
                connectors = listOf(DrawConnector(fromNodeId = start.id, toNodeId = step.id))
            )
            suiteRepository.upsertWorkspace(
                SuiteWorkspaceEntity(
                    id = UUID.randomUUID().toString(),
                    appType = "DRAW",
                    title = "Flow Diagram",
                    updatedAt = System.currentTimeMillis(),
                    payloadJson = adapter.toJson(initial)
                )
            )
        } else if (selectedWsId == null || workspaces.none { it.id == selectedWsId }) {
            selectedWsId = workspaces.first().id
        }
    }

    val currentWs = workspaces.find { it.id == selectedWsId }
    val diagram = remember(currentWs) {
        currentWs?.let { runCatching { adapter.fromJson(it.payloadJson) }.getOrNull() } ?: DrawDiagramData()
    }
    val visibleNodes = remember(diagram) {
        diagram.nodes.filter { it.layer !in diagram.hiddenLayers }
    }

    fun saveDiagram(newData: DrawDiagramData) {
        val ws = currentWs ?: return
        scope.launch {
            suiteRepository.upsertWorkspace(ws.copy(updatedAt = System.currentTimeMillis(), payloadJson = adapter.toJson(newData)))
        }
    }

    val exportSvgLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/svg+xml")
    ) { uri ->
        if (uri != null) {
            val svg = exportDiagramToSvg(diagram)
            statusNotice = if (writeTextToUri(context, uri, svg)) "Exported vector .svg diagram." else "SVG export failed."
        }
    }

    val exportPngLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        if (uri != null) {
            val ok = runCatching {
                val bmp = renderDiagramBitmap(diagram)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                } ?: false
            }.getOrDefault(false)
            statusNotice = if (ok) "Exported .png diagram." else "PNG export failed."
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(colors.background)) {
        SuiteTopBar(
            title = "Mono Draw",
            subtitle = "${diagram.diagramType} • ${diagram.nodes.size} node(s)",
            onNavigateBack = onNavigateBack,
            backTestTag = "draw_back_button"
        ) {
            TextButton(onClick = { exportSvgLauncher.launch("${currentWs?.title ?: "Diagram"}.svg") }) { Text("SVG") }
            IconButton(onClick = { exportPngLauncher.launch("${currentWs?.title ?: "Diagram"}.png") }) {
                Icon(Icons.Outlined.Download, contentDescription = "Export PNG", tint = colors.primaryText)
            }
        }

        WorkspaceSelectorStrip(
            workspaces = workspaces,
            selectedId = currentWs?.id,
            newLabel = "New Diagram",
            onSelect = { selectedWsId = it.id; selectedNodeId = null },
            onCreate = { name ->
                val id = UUID.randomUUID().toString()
                scope.launch {
                    suiteRepository.upsertWorkspace(
                        SuiteWorkspaceEntity(id, "DRAW", name, System.currentTimeMillis(), adapter.toJson(DrawDiagramData()))
                    )
                    selectedWsId = id
                }
            },
            onDeleteCurrent = { ws -> scope.launch { suiteRepository.deleteWorkspace(ws.id) } }
        )

        // Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = {
                    val count = diagram.nodes.size
                    val node = DrawNode(
                        label = "Node ${count + 1}",
                        xRatio = (0.2f + (count % 3) * 0.25f).coerceIn(0.1f, 0.8f),
                        yRatio = (0.2f + ((count / 3) % 3) * 0.25f).coerceIn(0.1f, 0.8f)
                    )
                    saveDiagram(diagram.copy(nodes = diagram.nodes + node))
                    selectedNodeId = node.id
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
            ) {
                Icon(Icons.Outlined.Add, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Node")
            }
            FilterChip(
                selected = connectMode,
                onClick = { connectMode = !connectMode },
                leadingIcon = { Icon(Icons.Outlined.Link, null, modifier = Modifier.size(16.dp)) },
                label = { Text(if (connectMode) "Tap Target..." else "Connect") }
            )
            FilterChip(
                selected = diagram.snapToGrid,
                onClick = { saveDiagram(diagram.copy(snapToGrid = !diagram.snapToGrid)) },
                leadingIcon = { Icon(Icons.Outlined.GridOn, null, modifier = Modifier.size(16.dp)) },
                label = { Text("Snap") }
            )
            FilterChip(
                selected = diagram.showSwimlanes,
                onClick = { saveDiagram(diagram.copy(showSwimlanes = !diagram.showSwimlanes)) },
                leadingIcon = { Icon(Icons.Outlined.ViewStream, null, modifier = Modifier.size(16.dp)) },
                label = { Text("Swimlanes") }
            )
            FilterChip(
                selected = diagram.hiddenLayers.isNotEmpty(),
                onClick = { showLayersDialog = true },
                leadingIcon = { Icon(Icons.Outlined.Layers, null, modifier = Modifier.size(16.dp)) },
                label = { Text("Layers") }
            )
            if (selectedNodeId != null) {
                OutlinedButton(onClick = { showEditNode = true }) {
                    Icon(Icons.Outlined.Edit, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Edit")
                }
                OutlinedButton(onClick = {
                    val id = selectedNodeId
                    saveDiagram(
                        diagram.copy(
                            nodes = diagram.nodes.filterNot { it.id == id },
                            connectors = diagram.connectors.filterNot { it.fromNodeId == id || it.toNodeId == id }
                        )
                    )
                    selectedNodeId = null
                }) {
                    Icon(Icons.Outlined.DeleteOutline, null, tint = colors.danger, modifier = Modifier.size(16.dp))
                }
            }
            DIAGRAM_TYPES.forEach { t ->
                FilterChip(
                    selected = diagram.diagramType == t,
                    onClick = { saveDiagram(diagram.copy(diagramType = t)) },
                    label = { Text(t) }
                )
            }
        }

        if (statusNotice != null) {
            Text(statusNotice!!, style = MaterialTheme.typography.labelSmall, color = colors.accent, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
        }

        // Interactive Diagram Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(14.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface)
                .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                .onSizeChanged { canvasSize = it }
                .pointerInput(diagram, visibleNodes, selectedNodeId, connectMode, canvasSize) {
                    detectTapGestures { tap ->
                        val w = canvasSize.width.toFloat().coerceAtLeast(1f)
                        val h = canvasSize.height.toFloat().coerceAtLeast(1f)
                        val hit = visibleNodes.lastOrNull { n ->
                            hypot(tap.x - n.xRatio * w, tap.y - n.yRatio * h) <= 105f
                        }
                        if (hit != null) {
                            if (connectMode && selectedNodeId != null && selectedNodeId != hit.id) {
                                val conn = DrawConnector(fromNodeId = selectedNodeId!!, toNodeId = hit.id)
                                saveDiagram(diagram.copy(connectors = diagram.connectors + conn))
                                connectMode = false
                            }
                            selectedNodeId = hit.id
                        } else {
                            selectedNodeId = null
                            connectMode = false
                        }
                    }
                }
                .pointerInput(diagram.nodes, diagram.snapToGrid, diagram.hiddenLayers, canvasSize) {
                    var draggingId: String? = null
                    var liveNodes = diagram.nodes
                    detectDragGestures(
                        onDragStart = { start ->
                            val w = canvasSize.width.toFloat().coerceAtLeast(1f)
                            val h = canvasSize.height.toFloat().coerceAtLeast(1f)
                            liveNodes = diagram.nodes
                            draggingId = visibleNodes.lastOrNull { n ->
                                hypot(start.x - n.xRatio * w, start.y - n.yRatio * h) <= 115f
                            }?.id
                            if (draggingId != null) selectedNodeId = draggingId
                        },
                        onDrag = { change, dragAmount ->
                            val id = draggingId ?: return@detectDragGestures
                            change.consume()
                            val w = canvasSize.width.toFloat().coerceAtLeast(1f)
                            val h = canvasSize.height.toFloat().coerceAtLeast(1f)
                            liveNodes = liveNodes.map { n ->
                                if (n.id == id) {
                                    val rawX = (n.xRatio + dragAmount.x / w).coerceIn(0.08f, 0.92f)
                                    val rawY = (n.yRatio + dragAmount.y / h).coerceIn(0.08f, 0.92f)
                                    val snappedX = if (diagram.snapToGrid) (kotlin.math.round(rawX / 0.025f) * 0.025f) else rawX
                                    val snappedY = if (diagram.snapToGrid) (kotlin.math.round(rawY / 0.025f) * 0.025f) else rawY
                                    n.copy(xRatio = snappedX, yRatio = snappedY)
                                } else n
                            }
                            saveDiagram(diagram.copy(nodes = liveNodes))
                        }
                    )
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                // Grid dots
                val step = 48f
                var gx = step
                while (gx < w) {
                    var gy = step
                    while (gy < h) {
                        drawCircle(colors.border, radius = 2f, center = Offset(gx, gy))
                        gy += step
                    }
                    gx += step
                }

                // Swimlanes
                if (diagram.showSwimlanes && diagram.swimlanes.isNotEmpty()) {
                    val laneH = h / diagram.swimlanes.size
                    diagram.swimlanes.forEachIndexed { idx, laneTitle ->
                        val topY = idx * laneH
                        if (idx > 0) {
                            drawLine(colors.borderStrong, Offset(0f, topY), Offset(w, topY), strokeWidth = 2f)
                        }
                        drawContext.canvas.nativeCanvas.drawText(
                            laneTitle.uppercase(),
                            18f,
                            topY + 28f,
                            Paint().apply {
                                color = colors.secondaryText.toArgb()
                                textSize = 24f
                                isAntiAlias = true
                            }
                        )
                    }
                }

                // Connectors
                diagram.connectors.forEach { conn ->
                    val from = visibleNodes.find { it.id == conn.fromNodeId }
                    val to = visibleNodes.find { it.id == conn.toNodeId }
                    if (from != null && to != null) {
                        val p1 = Offset(from.xRatio * w, from.yRatio * h)
                        val p2 = Offset(to.xRatio * w, to.yRatio * h)
                        drawLine(colors.secondaryText, p1, p2, strokeWidth = 3f)
                        drawCircle(colors.accent, radius = 6f, center = p2)
                    }
                }

                // Nodes
                visibleNodes.forEach { node ->
                    val cx = node.xRatio * w
                    val cy = node.yRatio * h
                    val nodeColor = parseHexColorSafe(node.colorHex, colors.accent)
                    val isSel = node.id == selectedNodeId
                    val boxW = 180f
                    val boxH = 84f
                    when (node.shape) {
                        "CIRCLE" -> {
                            drawCircle(nodeColor.copy(alpha = 0.22f), radius = 58f, center = Offset(cx, cy))
                            drawCircle(if (isSel) colors.primaryText else nodeColor, radius = 58f, center = Offset(cx, cy), style = Stroke(width = if (isSel) 5f else 3f))
                        }
                        "DIAMOND" -> {
                            val path = Path().apply {
                                moveTo(cx, cy - 58f)
                                lineTo(cx + 90f, cy)
                                lineTo(cx, cy + 58f)
                                lineTo(cx - 90f, cy)
                                close()
                            }
                            drawPath(path, nodeColor.copy(alpha = 0.22f))
                            drawPath(path, if (isSel) colors.primaryText else nodeColor, style = Stroke(width = if (isSel) 5f else 3f))
                        }
                        else -> {
                            val r = if (node.shape == "PILL") 42f else 12f
                            drawRoundRect(
                                color = nodeColor.copy(alpha = 0.22f),
                                topLeft = Offset(cx - boxW / 2f, cy - boxH / 2f),
                                size = Size(boxW, boxH),
                                cornerRadius = CornerRadius(r, r)
                            )
                            drawRoundRect(
                                color = if (isSel) colors.primaryText else nodeColor,
                                topLeft = Offset(cx - boxW / 2f, cy - boxH / 2f),
                                size = Size(boxW, boxH),
                                cornerRadius = CornerRadius(r, r),
                                style = Stroke(width = if (isSel) 5f else 3f)
                            )
                        }
                    }

                    drawContext.canvas.nativeCanvas.drawText(
                        node.label.take(16),
                        cx,
                        cy + 10f,
                        Paint().apply {
                            color = colors.primaryText.toArgb()
                            textAlign = Paint.Align.CENTER
                            textSize = 30f
                            isAntiAlias = true
                        }
                    )
                }
            }
        }
    }

    val selNode = diagram.nodes.find { it.id == selectedNodeId }
    if (showEditNode && selNode != null) {
        var label by remember(selNode.id) { mutableStateOf(selNode.label) }
        var shape by remember(selNode.id) { mutableStateOf(selNode.shape) }
        var colorHex by remember(selNode.id) { mutableStateOf(selNode.colorHex) }
        var layer by remember(selNode.id) { mutableStateOf(selNode.layer) }

        AlertDialog(
            onDismissRequest = { showEditNode = false },
            title = { Text("Edit Node") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = layer, onValueChange = { layer = it }, label = { Text("Layer") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("SHAPE", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NODE_SHAPES.forEach { s ->
                            FilterChip(selected = shape == s, onClick = { shape = s }, label = { Text(s) })
                        }
                    }
                    Text("COLOR", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NODE_COLORS.forEach { hex ->
                            androidx.compose.material3.Surface(
                                onClick = { colorHex = hex },
                                shape = RoundedCornerShape(14.dp),
                                color = parseHexColorSafe(hex, colors.accent),
                                border = if (colorHex == hex) BorderStroke(2.dp, colors.primaryText) else null,
                                modifier = Modifier.size(28.dp)
                            ) {}
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val updated = diagram.nodes.map {
                        if (it.id == selNode.id) it.copy(label = label.trim().ifEmpty { "Node" }, shape = shape, colorHex = colorHex, layer = layer.trim().ifEmpty { "Default" }) else it
                    }
                    saveDiagram(diagram.copy(nodes = updated))
                    showEditNode = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showEditNode = false }) { Text("Cancel") } }
        )
    }

    if (showLayersDialog) {
        val allLayers = remember(diagram.nodes) {
            (listOf("Default", "Architecture", "Annotations") + diagram.nodes.map { it.layer }).distinct()
        }
        AlertDialog(
            onDismissRequest = { showLayersDialog = false },
            title = { Text("Diagram Layers") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    allLayers.forEach { l ->
                        val visible = l !in diagram.hiddenLayers
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = visible,
                                onCheckedChange = { show ->
                                    val nextHidden = if (show) diagram.hiddenLayers - l else (diagram.hiddenLayers + l).distinct()
                                    saveDiagram(diagram.copy(hiddenLayers = nextHidden))
                                }
                            )
                            Text("$l (${diagram.nodes.count { it.layer == l }} nodes)")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLayersDialog = false }) { Text("Done") }
            }
        )
    }
}

private fun exportDiagramToSvg(diagram: DrawDiagramData): String {
    val w = 1000
    val h = 700
    val sb = StringBuilder()
    sb.appendLine("""<svg xmlns="http://www.w3.org/2000/svg" width="$w" height="$h" viewBox="0 0 $w $h">""")
    sb.appendLine("""<rect width="100%" height="100%" fill="#161616"/>""")
    diagram.connectors.forEach { c ->
        val f = diagram.nodes.find { it.id == c.fromNodeId }
        val t = diagram.nodes.find { it.id == c.toNodeId }
        if (f != null && t != null) {
            sb.appendLine("""<line x1="${f.xRatio * w}" y1="${f.yRatio * h}" x2="${t.xRatio * w}" y2="${t.yRatio * h}" stroke="#A0A0A0" stroke-width="2"/>""")
        }
    }
    diagram.nodes.forEach { n ->
        val cx = n.xRatio * w
        val cy = n.yRatio * h
        val esc = n.label.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        sb.appendLine("""<rect x="${cx - 75}" y="${cy - 30}" width="150" height="60" rx="10" fill="${n.colorHex}" fill-opacity="0.22" stroke="${n.colorHex}" stroke-width="2"/>""")
        sb.appendLine("""<text x="$cx" y="${cy + 6}" fill="#F5F5F5" font-size="16" font-family="sans-serif" text-anchor="middle">$esc</text>""")
    }
    sb.appendLine("</svg>")
    return sb.toString()
}

private fun renderDiagramBitmap(diagram: DrawDiagramData): Bitmap {
    val w = 1200
    val h = 800
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    c.drawColor(android.graphics.Color.parseColor("#161616"))
    val linePaint = Paint().apply { color = android.graphics.Color.LTGRAY; strokeWidth = 4f; isAntiAlias = true }
    val fillPaint = Paint().apply { style = Paint.Style.FILL; isAntiAlias = true }
    val strokePaint = Paint().apply { style = Paint.Style.STROKE; strokeWidth = 4f; isAntiAlias = true }
    val textPaint = Paint().apply { color = android.graphics.Color.WHITE; textSize = 28f; textAlign = Paint.Align.CENTER; isAntiAlias = true }

    diagram.connectors.forEach { conn ->
        val f = diagram.nodes.find { it.id == conn.fromNodeId }
        val t = diagram.nodes.find { it.id == conn.toNodeId }
        if (f != null && t != null) c.drawLine(f.xRatio * w, f.yRatio * h, t.xRatio * w, t.yRatio * h, linePaint)
    }
    diagram.nodes.forEach { n ->
        val cx = n.xRatio * w
        val cy = n.yRatio * h
        val parsed = runCatching { android.graphics.Color.parseColor(n.colorHex) }.getOrDefault(android.graphics.Color.CYAN)
        fillPaint.color = android.graphics.Color.argb(60, android.graphics.Color.red(parsed), android.graphics.Color.green(parsed), android.graphics.Color.blue(parsed))
        strokePaint.color = parsed
        val rect = RectF(cx - 90f, cy - 42f, cx + 90f, cy + 42f)
        c.drawRoundRect(rect, 14f, 14f, fillPaint)
        c.drawRoundRect(rect, 14f, 14f, strokePaint)
        c.drawText(n.label.take(18), cx, cy + 10f, textPaint)
    }
    return bmp
}
