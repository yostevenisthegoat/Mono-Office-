package com.example.monooffice.features.suite

import android.graphics.Paint
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.OpenWith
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.monooffice.core.database.StickyNoteItem
import com.example.monooffice.core.database.SuiteRepository
import com.example.monooffice.core.database.SuiteWorkspaceEntity
import com.example.monooffice.core.database.WhiteboardData
import com.example.monooffice.core.database.WhiteboardStroke
import com.example.monooffice.core.designsystem.LocalMonoColors
import kotlinx.coroutines.launch
import java.util.UUID

private val NOTE_COLORS = listOf("#FACC15", "#60A5FA", "#4ADE80", "#F472B6", "#C084FC")
private val INK_COLORS = listOf("#6B8AFF", "#45B884", "#E39B4B", "#E06C75", "#F5F5F5")

@Composable
fun WhiteboardScreen(
    suiteRepository: SuiteRepository,
    onNavigateBack: () -> Unit
) {
    val colors = LocalMonoColors.current
    val scope = rememberCoroutineScope()
    val adapter = remember { suiteRepository.moshi.adapter(WhiteboardData::class.java) }
    val workspaces by suiteRepository.observeWorkspaces("WHITEBOARD").collectAsStateWithLifecycle(initialValue = emptyList())

    BackHandler(onBack = onNavigateBack)

    var selectedWsId by remember { mutableStateOf<String?>(null) }
    var inkMode by remember { mutableStateOf(false) }
    var activeInkHex by remember { mutableStateOf(INK_COLORS.first()) }
    var editingNote by remember { mutableStateOf<StickyNoteItem?>(null) }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }
    val activeStrokePoints = remember { mutableStateListOf<List<Float>>() }

    LaunchedEffect(workspaces) {
        if (workspaces.isEmpty()) {
            val initial = WhiteboardData(
                notes = listOf(StickyNoteItem(text = "Brainstorm Idea\nTap to edit or drag", xRatio = 0.2f, yRatio = 0.25f))
            )
            suiteRepository.upsertWorkspace(
                SuiteWorkspaceEntity(
                    id = UUID.randomUUID().toString(),
                    appType = "WHITEBOARD",
                    title = "Main Board",
                    updatedAt = System.currentTimeMillis(),
                    payloadJson = adapter.toJson(initial)
                )
            )
        } else if (selectedWsId == null || workspaces.none { it.id == selectedWsId }) {
            selectedWsId = workspaces.first().id
        }
    }

    val currentWs = workspaces.find { it.id == selectedWsId }
    val board = remember(currentWs) {
        currentWs?.let { runCatching { adapter.fromJson(it.payloadJson) }.getOrNull() } ?: WhiteboardData()
    }

    fun saveBoard(newData: WhiteboardData) {
        val ws = currentWs ?: return
        scope.launch {
            suiteRepository.upsertWorkspace(ws.copy(updatedAt = System.currentTimeMillis(), payloadJson = adapter.toJson(newData)))
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(colors.background)) {
        SuiteTopBar(
            title = "Mono Whiteboard",
            subtitle = "${board.notes.size} note(s) • ${board.strokes.size} ink stroke(s)",
            onNavigateBack = onNavigateBack,
            backTestTag = "whiteboard_back_button"
        ) {
            IconButton(
                enabled = board.strokes.isNotEmpty(),
                onClick = { saveBoard(board.copy(strokes = board.strokes.dropLast(1))) }
            ) {
                Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo ink", tint = colors.primaryText)
            }
            IconButton(
                enabled = board.strokes.isNotEmpty(),
                onClick = { saveBoard(board.copy(strokes = emptyList())) }
            ) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Clear ink", tint = colors.danger)
            }
        }

        WorkspaceSelectorStrip(
            workspaces = workspaces,
            selectedId = currentWs?.id,
            newLabel = "New Board",
            onSelect = { selectedWsId = it.id },
            onCreate = { name ->
                val id = UUID.randomUUID().toString()
                scope.launch {
                    suiteRepository.upsertWorkspace(
                        SuiteWorkspaceEntity(id, "WHITEBOARD", name, System.currentTimeMillis(), adapter.toJson(WhiteboardData()))
                    )
                    selectedWsId = id
                }
            },
            onDeleteCurrent = { ws -> scope.launch { suiteRepository.deleteWorkspace(ws.id) } }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = {
                    val note = StickyNoteItem(
                        text = "New Note",
                        xRatio = (0.15f + (board.notes.size % 3) * 0.25f).coerceIn(0.1f, 0.7f),
                        yRatio = (0.15f + ((board.notes.size / 3) % 3) * 0.25f).coerceIn(0.1f, 0.7f),
                        colorHex = NOTE_COLORS[board.notes.size % NOTE_COLORS.size]
                    )
                    saveBoard(board.copy(notes = board.notes + note))
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
            ) {
                Icon(Icons.Outlined.Add, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Sticky Note")
            }
            FilterChip(
                selected = !inkMode,
                onClick = { inkMode = false },
                leadingIcon = { Icon(Icons.Outlined.OpenWith, null, modifier = Modifier.size(16.dp)) },
                label = { Text("Move Notes") }
            )
            FilterChip(
                selected = inkMode,
                onClick = { inkMode = true },
                leadingIcon = { Icon(Icons.Outlined.Brush, null, modifier = Modifier.size(16.dp)) },
                label = { Text("Ink Pen") }
            )
            if (inkMode) {
                INK_COLORS.forEach { hex ->
                    Surface(
                        onClick = { activeInkHex = hex },
                        shape = CircleShape,
                        color = parseHexColorSafe(hex, colors.accent),
                        border = if (activeInkHex == hex) BorderStroke(2.dp, colors.primaryText) else null,
                        modifier = Modifier.size(26.dp)
                    ) {}
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(14.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface)
                .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                .onSizeChanged { canvasSize = it }
                .pointerInput(board.notes, inkMode, canvasSize) {
                    if (!inkMode) {
                        detectTapGestures { tap ->
                            val w = canvasSize.width.toFloat().coerceAtLeast(1f)
                            val h = canvasSize.height.toFloat().coerceAtLeast(1f)
                            val hit = board.notes.lastOrNull { n ->
                                val x = n.xRatio * w
                                val y = n.yRatio * h
                                tap.x in x..(x + 220f) && tap.y in y..(y + 150f)
                            }
                            if (hit != null) editingNote = hit
                        }
                    }
                }
                .pointerInput(board, inkMode, activeInkHex, canvasSize) {
                    var dragNoteId: String? = null
                    var liveNotes = board.notes
                    detectDragGestures(
                        onDragStart = { start ->
                            val w = canvasSize.width.toFloat().coerceAtLeast(1f)
                            val h = canvasSize.height.toFloat().coerceAtLeast(1f)
                            if (inkMode) {
                                activeStrokePoints.clear()
                                activeStrokePoints.add(listOf(start.x / w, start.y / h))
                            } else {
                                liveNotes = board.notes
                                dragNoteId = liveNotes.lastOrNull { n ->
                                    val x = n.xRatio * w
                                    val y = n.yRatio * h
                                    start.x in x..(x + 220f) && start.y in y..(y + 150f)
                                }?.id
                            }
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val w = canvasSize.width.toFloat().coerceAtLeast(1f)
                            val h = canvasSize.height.toFloat().coerceAtLeast(1f)
                            if (inkMode) {
                                val last = activeStrokePoints.lastOrNull() ?: listOf(0.5f, 0.5f)
                                activeStrokePoints.add(
                                    listOf(
                                        (last[0] + dragAmount.x / w).coerceIn(0f, 1f),
                                        (last[1] + dragAmount.y / h).coerceIn(0f, 1f)
                                    )
                                )
                            } else {
                                val id = dragNoteId ?: return@detectDragGestures
                                liveNotes = liveNotes.map { n ->
                                    if (n.id == id) {
                                        n.copy(
                                            xRatio = (n.xRatio + dragAmount.x / w).coerceIn(0.02f, 0.78f),
                                            yRatio = (n.yRatio + dragAmount.y / h).coerceIn(0.02f, 0.78f)
                                        )
                                    } else n
                                }
                                saveBoard(board.copy(notes = liveNotes))
                            }
                        },
                        onDragEnd = {
                            if (inkMode && activeStrokePoints.size >= 2) {
                                val stroke = WhiteboardStroke(colorHex = activeInkHex, points = activeStrokePoints.toList())
                                saveBoard(board.copy(strokes = board.strokes + stroke))
                                activeStrokePoints.clear()
                            }
                        }
                    )
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                // Sticky Notes
                board.notes.forEach { n ->
                    val x = n.xRatio * w
                    val y = n.yRatio * h
                    val bg = parseHexColorSafe(n.colorHex, Color(0xFFFACC15))
                    drawRoundRect(
                        color = bg.copy(alpha = 0.92f),
                        topLeft = Offset(x, y),
                        size = Size(220f, 150f),
                        cornerRadius = CornerRadius(12f, 12f)
                    )
                    val lines = n.text.split('\n').take(4)
                    val paint = Paint().apply {
                        color = android.graphics.Color.parseColor("#171717")
                        textSize = 26f
                        isAntiAlias = true
                    }
                    lines.forEachIndexed { idx, line ->
                        drawContext.canvas.nativeCanvas.drawText(line.take(16), x + 16f, y + 36f + idx * 30f, paint)
                    }
                }

                // Saved strokes + live stroke
                val allStrokes = board.strokes + if (activeStrokePoints.size >= 2) {
                    listOf(WhiteboardStroke(activeInkHex, activeStrokePoints.toList()))
                } else emptyList()

                allStrokes.forEach { st ->
                    if (st.points.size >= 2) {
                        val path = Path().apply {
                            moveTo(st.points.first()[0] * w, st.points.first()[1] * h)
                            st.points.drop(1).forEach { pt ->
                                lineTo(pt[0] * w, pt[1] * h)
                            }
                        }
                        drawPath(
                            path = path,
                            color = parseHexColorSafe(st.colorHex, colors.accent),
                            style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                }
            }
        }
    }

    editingNote?.let { note ->
        var text by remember(note.id) { mutableStateOf(note.text) }
        var colorHex by remember(note.id) { mutableStateOf(note.colorHex) }
        AlertDialog(
            onDismissRequest = { editingNote = null },
            title = { Text("Edit Sticky Note") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("Note content") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NOTE_COLORS.forEach { hex ->
                            Surface(
                                onClick = { colorHex = hex },
                                shape = CircleShape,
                                color = parseHexColorSafe(hex, Color.Yellow),
                                border = if (colorHex == hex) BorderStroke(2.dp, colors.primaryText) else null,
                                modifier = Modifier.size(28.dp)
                            ) {}
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val updated = board.notes.map {
                        if (it.id == note.id) it.copy(text = text, colorHex = colorHex) else it
                    }
                    saveBoard(board.copy(notes = updated))
                    editingNote = null
                }) { Text("Save") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        saveBoard(board.copy(notes = board.notes.filterNot { it.id == note.id }))
                        editingNote = null
                    }) { Text("Delete", color = colors.danger) }
                    TextButton(onClick = { editingNote = null }) { Text("Cancel") }
                }
            }
        )
    }
}
