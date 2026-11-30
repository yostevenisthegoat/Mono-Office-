package com.example.monooffice.features.notebook

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Stop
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.monooffice.core.database.MonoRepository
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.engines.mononote.InkPoint
import com.example.monooffice.engines.mononote.InkStroke
import com.example.monooffice.engines.mononote.MonoNotePage
import com.example.monooffice.engines.mononote.MonoNoteSection
import com.example.monooffice.engines.mononote.MonoNotebook
import com.example.monooffice.engines.mononote.NoteAudioMemo
import com.example.monooffice.engines.mononote.NoteChecklistItem
import com.example.monooffice.engines.mononote.NotePageBackground
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun NotebookScreen(
    docId: String,
    repository: MonoRepository,
    onNavigateBack: () -> Unit
) {
    val colors = LocalMonoColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var notebook by remember { mutableStateOf<MonoNotebook?>(null) }
    var sectionIdx by remember { mutableIntStateOf(0) }
    var pageIdx by remember { mutableIntStateOf(0) }
    var inkMode by remember { mutableStateOf(false) }
    var highlighter by remember { mutableStateOf(false) }
    var penHex by remember { mutableStateOf("#6B8AFF") }
    var saveStatus by remember { mutableStateOf("Saved locally") }
    var newCheckText by remember { mutableStateOf("") }

    var showSearchDialog by remember { mutableStateOf(false) }
    var showTagDialog by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    // Voice Memo Recorder & Player state
    var isRecording by remember { mutableStateOf(false) }
    var activeRecorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recordingFile by remember { mutableStateOf<File?>(null) }
    var recordStartMs by remember { mutableLongStateOf(0L) }
    var playingMemoId by remember { mutableStateOf<String?>(null) }
    var activePlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    val activePoints = remember { mutableStateListOf<InkPoint>() }

    LaunchedEffect(docId) {
        notebook = repository.loadNotebook(docId)
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { activeRecorder?.stop() }
            runCatching { activeRecorder?.release() }
            runCatching { activePlayer?.stop() }
            runCatching { activePlayer?.release() }
        }
    }

    fun saveNotebook(nb: MonoNotebook) {
        notebook = nb
        saveStatus = "Saving..."
        scope.launch {
            repository.saveNotebook(nb)
            saveStatus = "Saved locally"
        }
    }

    val handleExit: () -> Unit = {
        notebook?.let { nb ->
            scope.launch {
                repository.saveNotebook(nb)
                onNavigateBack()
            }
        } ?: onNavigateBack()
    }
    BackHandler(onBack = handleExit)

    val nb = notebook
    val section = nb?.sections?.getOrNull(sectionIdx)
    val page = section?.pages?.getOrNull(pageIdx)

    fun updateActivePage(transform: (MonoNotePage) -> MonoNotePage) {
        val current = notebook ?: return
        val sec = current.sections.getOrNull(sectionIdx) ?: return
        val pg = sec.pages.getOrNull(pageIdx) ?: return
        val updatedPages = sec.pages.toMutableList().apply { set(pageIdx, transform(pg).copy(updatedAt = System.currentTimeMillis())) }
        val updatedSections = current.sections.toMutableList().apply { set(sectionIdx, sec.copy(pages = updatedPages)) }
        saveNotebook(current.copy(sections = updatedSections))
    }

    fun beginRecording() {
        runCatching {
            val (rec, file) = NotebookProHelper.startAudioRecording(context)
            activeRecorder = rec
            recordingFile = file
            recordStartMs = System.currentTimeMillis()
            isRecording = true
            statusNotice = "Recording voice memo locally..."
        }.onFailure { err ->
            statusNotice = "Microphone unavailable: ${err.message}"
        }
    }

    fun stopAndSaveRecording() {
        val rec = activeRecorder
        val file = recordingFile
        isRecording = false
        activeRecorder = null
        recordingFile = null
        runCatching { rec?.stop() }
        runCatching { rec?.release() }
        if (file != null && file.exists()) {
            val dur = (System.currentTimeMillis() - recordStartMs).coerceAtLeast(500L)
            val memoNum = (page?.audioMemos?.size ?: 0) + 1
            val memo = NoteAudioMemo(
                label = "Voice Memo #$memoNum",
                filePath = file.absolutePath,
                durationMs = dur
            )
            updateActivePage { it.copy(audioMemos = it.audioMemos + memo) }
            statusNotice = "Saved voice memo (${dur / 1000}s)"
        }
    }

    val recordPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            beginRecording()
        } else {
            statusNotice = "Microphone permission is required to record voice memos."
        }
    }

    val exportMarkdownLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        val pg = page ?: return@rememberLauncherForActivityResult
        val secName = section?.name ?: "Section"
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            withContext(Dispatchers.IO) {
                context.contentResolver.openOutputStream(uri)?.use { os ->
                    os.write(NotebookProHelper.exportPageToMarkdown(secName, pg).toByteArray())
                }
            }
            statusNotice = "Exported page to Markdown"
        }
    }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val pg = page ?: return@rememberLauncherForActivityResult
        val secName = section?.name ?: "Section"
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                context.contentResolver.openOutputStream(uri)?.use { os ->
                    NotebookProHelper.exportPageToPdf(secName, pg, os)
                } ?: Result.failure(IllegalStateException("Unable to write PDF"))
            }
            statusNotice = res.fold(
                onSuccess = { "Exported notebook page to PDF" },
                onFailure = { "PDF export failed: ${it.message}" }
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .imePadding()
    ) {
        // Toolbar
        Surface(color = colors.secondaryBackground, border = BorderStroke(1.dp, colors.border)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = handleExit, modifier = Modifier.testTag("notebook_back_button")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = colors.primaryText)
                }
                Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    Text(nb?.title ?: "Loading...", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = colors.primaryText, maxLines = 1)
                    Text(saveStatus, style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                }
                if (nb != null) {
                    IconButton(onClick = { showSearchDialog = true }, modifier = Modifier.testTag("notebook_search_button")) {
                        Icon(Icons.Outlined.Search, "Search Notebook", tint = colors.primaryText)
                    }
                    IconButton(onClick = {
                        if (isRecording) {
                            stopAndSaveRecording()
                        } else {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                            if (granted) beginRecording() else recordPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }, modifier = Modifier.testTag("notebook_record_button")) {
                        Icon(
                            if (isRecording) Icons.Outlined.Stop else Icons.Outlined.Mic,
                            if (isRecording) "Stop Recording" else "Record Voice Memo",
                            tint = if (isRecording) colors.danger else colors.primaryText
                        )
                    }
                }
                IconButton(onClick = { inkMode = !inkMode }) {
                    Icon(if (inkMode) Icons.Outlined.Edit else Icons.Outlined.Brush, "Toggle Ink Mode", tint = if (inkMode) colors.notebookAccent else colors.primaryText)
                }
                IconButton(onClick = { nb?.let { saveNotebook(it) } }) {
                    Icon(Icons.Outlined.Save, "Save", tint = colors.notebookAccent)
                }
            }
        }

        statusNotice?.let { notice ->
            Surface(color = colors.notebookAccent.copy(alpha = 0.14f), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(notice, style = MaterialTheme.typography.labelSmall, color = colors.primaryText, modifier = Modifier.weight(1f))
                    Text(
                        "Dismiss",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.notebookAccent,
                        modifier = Modifier.clickable { statusNotice = null }
                    )
                }
            }
        }

        if (nb != null && section != null && page != null) {
            // Section & Page Selector Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .background(colors.surface)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                nb.sections.forEachIndexed { idx, s ->
                    FilterChip(
                        selected = idx == sectionIdx,
                        onClick = { sectionIdx = idx; pageIdx = 0 },
                        label = { Text(s.name) }
                    )
                }
                TextButton(onClick = {
                    val newSec = MonoNoteSection(name = "Section ${nb.sections.size + 1}")
                    saveNotebook(nb.copy(sections = nb.sections + newSec))
                    sectionIdx = nb.sections.size
                    pageIdx = 0
                }) { Text("+ Section") }

                Spacer(Modifier.width(12.dp))

                section.pages.forEachIndexed { idx, p ->
                    FilterChip(
                        selected = idx == pageIdx,
                        onClick = { pageIdx = idx },
                        label = { Text(p.title.ifBlank { "Page ${idx + 1}" }) }
                    )
                }
                TextButton(onClick = {
                    val newPg = MonoNotePage(title = "Page ${section.pages.size + 1}")
                    val secs = nb.sections.toMutableList().apply { set(sectionIdx, section.copy(pages = section.pages + newPg)) }
                    saveNotebook(nb.copy(sections = secs))
                    pageIdx = section.pages.size
                }) { Text("+ Page") }
            }
            HorizontalDivider(color = colors.border)

            // Drawing, Tags, Export & Background Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .background(colors.surface)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = !inkMode,
                    onClick = { inkMode = false },
                    label = { Text("Text & Audio") }
                )
                FilterChip(
                    selected = inkMode,
                    onClick = { inkMode = true },
                    label = { Text("Ink Canvas") }
                )
                FilterChip(
                    selected = page.tags.isNotEmpty(),
                    onClick = { showTagDialog = true },
                    leadingIcon = { Icon(Icons.Outlined.Label, null, modifier = Modifier.size(15.dp)) },
                    label = { Text(if (page.tags.isEmpty()) "Tags" else "Tags (${page.tags.size})") }
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        val safeName = page.title.ifBlank { "NotePage" }.replace(Regex("[^a-zA-Z0-9_-]"), "_")
                        exportMarkdownLauncher.launch("$safeName.md")
                    },
                    leadingIcon = { Icon(Icons.Outlined.Description, null, modifier = Modifier.size(15.dp)) },
                    label = { Text("Export MD") }
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        val safeName = page.title.ifBlank { "NotePage" }.replace(Regex("[^a-zA-Z0-9_-]"), "_")
                        exportPdfLauncher.launch("$safeName.pdf")
                    },
                    leadingIcon = { Icon(Icons.Outlined.PictureAsPdf, null, modifier = Modifier.size(15.dp)) },
                    label = { Text("Export PDF") }
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        val bgs = NotePageBackground.entries
                        val next = bgs[(bgs.indexOf(page.background) + 1) % bgs.size]
                        updateActivePage { it.copy(background = next) }
                    },
                    label = { Text("Bg: ${page.background.label}") }
                )
                if (inkMode) {
                    FilterChip(selected = !highlighter, onClick = { highlighter = false }, label = { Text("Pen") })
                    FilterChip(selected = highlighter, onClick = { highlighter = true }, label = { Text("Highlighter") })
                    listOf("#6B8AFF", "#45B884", "#E39B4B", "#E06C75", "#F5F5F5").forEach { hex ->
                        FilterChip(
                            selected = penHex == hex,
                            onClick = { penHex = hex },
                            label = {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .background(Color(android.graphics.Color.parseColor(hex)), RoundedCornerShape(3.dp))
                                )
                            }
                        )
                    }
                    IconButton(onClick = {
                        if (page.strokes.isNotEmpty()) {
                            updateActivePage { it.copy(strokes = it.strokes.dropLast(1)) }
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Outlined.Undo, "Undo Stroke", tint = colors.primaryText)
                    }
                }
            }
            HorizontalDivider(color = colors.border)

            if (inkMode) {
                // Freehand Ink Canvas
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(12.dp)
                        .background(colors.surface, RoundedCornerShape(8.dp))
                        .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(page.id, penHex, highlighter) {
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        activePoints.clear()
                                        activePoints.add(
                                            InkPoint(
                                                (offset.x / size.width).coerceIn(0f, 1f),
                                                (offset.y / size.height).coerceIn(0f, 1f)
                                            )
                                        )
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val p = change.position
                                        activePoints.add(
                                            InkPoint(
                                                (p.x / size.width).coerceIn(0f, 1f),
                                                (p.y / size.height).coerceIn(0f, 1f),
                                                pressure = change.pressure
                                            )
                                        )
                                    },
                                    onDragEnd = {
                                        if (activePoints.size >= 2) {
                                            val stroke = InkStroke(
                                                colorHex = penHex,
                                                strokeWidthDp = if (highlighter) 14f else 3.2f,
                                                isHighlighter = highlighter,
                                                points = activePoints.toList()
                                            )
                                            updateActivePage { it.copy(strokes = it.strokes + stroke) }
                                        }
                                        activePoints.clear()
                                    }
                                )
                            }
                    ) {
                        val lineColor = colors.border.copy(alpha = 0.4f)
                        when (page.background) {
                            NotePageBackground.RULED -> {
                                var y = 48f
                                while (y < size.height) {
                                    drawLine(lineColor, Offset(0f, y), Offset(size.width, y), 1.5f)
                                    y += 48f
                                }
                            }
                            NotePageBackground.GRID -> {
                                var y = 48f
                                while (y < size.height) {
                                    drawLine(lineColor, Offset(0f, y), Offset(size.width, y), 1f)
                                    y += 48f
                                }
                                var x = 48f
                                while (x < size.width) {
                                    drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), 1f)
                                    x += 48f
                                }
                            }
                            NotePageBackground.DOTS -> {
                                var y = 36f
                                while (y < size.height) {
                                    var x = 36f
                                    while (x < size.width) {
                                        drawCircle(lineColor, radius = 2.2f, center = Offset(x, y))
                                        x += 36f
                                    }
                                    y += 36f
                                }
                            }
                            NotePageBackground.BLANK -> Unit
                        }

                        fun drawStroke(pts: List<InkPoint>, hex: String, widthDp: Float, isHl: Boolean) {
                            if (pts.size < 2) return
                            val path = Path().apply {
                                moveTo(pts[0].xRatio * size.width, pts[0].yRatio * size.height)
                                for (i in 1 until pts.size) {
                                    lineTo(pts[i].xRatio * size.width, pts[i].yRatio * size.height)
                                }
                            }
                            val col = Color(android.graphics.Color.parseColor(hex)).copy(alpha = if (isHl) 0.35f else 1f)
                            drawPath(
                                path = path,
                                color = col,
                                style = Stroke(
                                    width = widthDp.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }

                        page.strokes.forEach { s ->
                            drawStroke(s.points, s.colorHex, s.strokeWidthDp, s.isHighlighter)
                        }
                        if (activePoints.size >= 2) {
                            drawStroke(activePoints, penHex, if (highlighter) 14f else 3.2f, highlighter)
                        }
                    }
                }
            } else {
                // Text, Tags, Audio Memos & Checklist Editor
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = page.title,
                        onValueChange = { t -> updateActivePage { it.copy(title = t) } },
                        label = { Text("Page Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (page.tags.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            page.tags.forEach { tag ->
                                FilterChip(
                                    selected = true,
                                    onClick = { showTagDialog = true },
                                    leadingIcon = { Icon(Icons.Outlined.Label, null, modifier = Modifier.size(14.dp)) },
                                    label = { Text(tag) }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = page.bodyText,
                        onValueChange = { body -> updateActivePage { it.copy(bodyText = body) } },
                        label = { Text("Notes") },
                        minLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (page.audioMemos.isNotEmpty()) {
                        Text("VOICE MEMOS", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                        page.audioMemos.forEach { memo ->
                            val isPlayingThis = playingMemoId == memo.id
                            Surface(
                                color = colors.secondaryBackground,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, colors.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(onClick = {
                                        if (isPlayingThis) {
                                            runCatching { activePlayer?.stop() }
                                            runCatching { activePlayer?.release() }
                                            activePlayer = null
                                            playingMemoId = null
                                        } else {
                                            runCatching { activePlayer?.stop() }
                                            runCatching { activePlayer?.release() }
                                            playingMemoId = memo.id
                                            activePlayer = NotebookProHelper.playAudioFile(memo.filePath) {
                                                playingMemoId = null
                                            }
                                            if (activePlayer == null) {
                                                playingMemoId = null
                                                statusNotice = "Audio file missing on device."
                                            }
                                        }
                                    }) {
                                        Icon(
                                            if (isPlayingThis) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                                            if (isPlayingThis) "Stop" else "Play",
                                            tint = colors.notebookAccent
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(memo.label, style = MaterialTheme.typography.bodyMedium, color = colors.primaryText)
                                        Text("${(memo.durationMs / 1000).coerceAtLeast(1)}s local AAC", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                                    }
                                    IconButton(onClick = {
                                        if (isPlayingThis) {
                                            runCatching { activePlayer?.stop() }
                                            runCatching { activePlayer?.release() }
                                            activePlayer = null
                                            playingMemoId = null
                                        }
                                        runCatching { File(memo.filePath).delete() }
                                        updateActivePage { pg -> pg.copy(audioMemos = pg.audioMemos.filterNot { it.id == memo.id }) }
                                    }) {
                                        Icon(Icons.Outlined.Delete, "Delete memo", tint = colors.danger, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }

                    Text("CHECKLIST", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                    page.checklist.forEach { item ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Checkbox(
                                checked = item.checked,
                                onCheckedChange = { checked ->
                                    updateActivePage { pg ->
                                        pg.copy(checklist = pg.checklist.map { if (it.id == item.id) it.copy(checked = checked) else it })
                                    }
                                }
                            )
                            Text(item.text, style = MaterialTheme.typography.bodyMedium, color = colors.primaryText, modifier = Modifier.weight(1f))
                            IconButton(onClick = {
                                updateActivePage { pg -> pg.copy(checklist = pg.checklist.filterNot { it.id == item.id }) }
                            }) {
                                Icon(Icons.Outlined.Delete, "Remove item", tint = colors.secondaryText, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newCheckText,
                            onValueChange = { newCheckText = it },
                            placeholder = { Text("Add checklist item...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            if (newCheckText.isNotBlank()) {
                                val item = NoteChecklistItem(text = newCheckText.trim())
                                updateActivePage { it.copy(checklist = it.checklist + item) }
                                newCheckText = ""
                            }
                        }) {
                            Icon(Icons.Outlined.CheckBox, "Add checklist item", tint = colors.notebookAccent)
                        }
                    }
                }
            }
        }
    }

    if (showSearchDialog && nb != null) {
        NotebookSearchDialog(
            notebook = nb,
            onJumpToHit = { sIdx, pIdx ->
                sectionIdx = sIdx
                pageIdx = pIdx
            },
            onDismiss = { showSearchDialog = false }
        )
    }

    if (showTagDialog && page != null) {
        NotebookTagDialog(
            currentTags = page.tags,
            onToggleTag = { tag ->
                updateActivePage { pg ->
                    val nextTags = if (tag in pg.tags) pg.tags - tag else pg.tags + tag
                    pg.copy(tags = nextTags)
                }
            },
            onDismiss = { showTagDialog = false }
        )
    }
}
