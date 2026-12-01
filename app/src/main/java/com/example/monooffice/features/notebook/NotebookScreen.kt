package com.example.monooffice.features.notebook

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.monooffice.core.database.MonoRepository
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.media.MonoBitmapUtils
import com.example.monooffice.core.printing.MonoPrintHelper
import com.example.monooffice.core.security.MonoSecurityHelper
import com.example.monooffice.engines.mononote.InkPoint
import com.example.monooffice.engines.mononote.InkStroke
import com.example.monooffice.engines.mononote.MonoNotePage
import com.example.monooffice.engines.mononote.MonoNoteSection
import com.example.monooffice.engines.mononote.MonoNotebook
import com.example.monooffice.engines.mononote.NoteAttachment
import com.example.monooffice.engines.mononote.NoteAudioMemo
import com.example.monooffice.engines.mononote.NoteChecklistItem
import com.example.monooffice.engines.mononote.NoteInlineTable
import com.example.monooffice.engines.mononote.NotePageBackground
import com.example.monooffice.engines.mononote.NotePageVersion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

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
    var inkTool by remember { mutableStateOf("PEN") } // PEN, PENCIL, HIGHLIGHTER, ERASER
    var penHex by remember { mutableStateOf("#6B8AFF") }
    var strokeThickness by remember { mutableFloatStateOf(3.2f) }
    var immersiveReader by remember { mutableStateOf(false) }
    var saveStatus by remember { mutableStateOf("Saved locally") }
    var newCheckText by remember { mutableStateOf("") }

    var showSearchDialog by remember { mutableStateOf(false) }
    var showTagDialog by remember { mutableStateOf(false) }
    var showMathDialog by remember { mutableStateOf(false) }
    var showSectionDialog by remember { mutableStateOf(false) }
    var showPageToolsDialog by remember { mutableStateOf(false) }
    var showCommentsHistoryDialog by remember { mutableStateOf(false) }
    var unlockedSections by remember { mutableStateOf<Set<String>>(emptySet()) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    var isRecording by remember { mutableStateOf(false) }
    var activeRecorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recordingFile by remember { mutableStateOf<File?>(null) }
    var recordStartMs by remember { mutableLongStateOf(0L) }
    var playingMemoId by remember { mutableStateOf<String?>(null) }
    var activePlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var pendingScanPath by remember { mutableStateOf<String?>(null) }

    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    var isSpeaking by remember { mutableStateOf(false) }

    val activePoints = remember { mutableStateListOf<InkPoint>() }

    LaunchedEffect(docId) {
        val loaded = repository.loadNotebook(docId)
        val nbLoaded = loaded ?: MonoNotebook(id = docId, title = "Notebook")
        notebook = nbLoaded
        if (loaded == null) repository.saveNotebookAsync(nbLoaded)
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { activeRecorder?.stop() }
            runCatching { activeRecorder?.release() }
            runCatching { activePlayer?.stop() }
            runCatching { activePlayer?.release() }
            runCatching { tts?.stop(); tts?.shutdown() }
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
        notebook?.let { repository.saveNotebookAsync(it) }
        onNavigateBack()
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
            activeRecorder = rec; recordingFile = file; recordStartMs = System.currentTimeMillis(); isRecording = true
            statusNotice = "Recording voice memo locally..."
        }.onFailure { err -> statusNotice = "Microphone unavailable: ${err.message}" }
    }

    fun stopAndSaveRecording() {
        val rec = activeRecorder; val file = recordingFile
        isRecording = false; activeRecorder = null; recordingFile = null
        runCatching { rec?.stop() }; runCatching { rec?.release() }
        if (file != null && file.exists()) {
            val dur = (System.currentTimeMillis() - recordStartMs).coerceAtLeast(500L)
            val memo = NoteAudioMemo(label = "Voice Memo #${(page?.audioMemos?.size ?: 0) + 1}", filePath = file.absolutePath, durationMs = dur)
            updateActivePage { it.copy(audioMemos = it.audioMemos + memo) }
            statusNotice = "Saved voice memo (${dur / 1000}s)"
        }
    }

    val recordPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) beginRecording() else statusNotice = "Microphone permission required for voice memos."
    }

    val scanCameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val rawPath = pendingScanPath ?: return@rememberLauncherForActivityResult
        if (ok) {
            scope.launch(Dispatchers.IO) {
                val src = File(rawPath)
                val enhanced = File(src.parentFile, "scan_bw_${UUID.randomUUID()}.jpg")
                val usedFile = if (NotebookProHelper.enhanceScanBitmapFile(src, enhanced)) {
                    src.delete(); enhanced
                } else src
                withContext(Dispatchers.Main) {
                    updateActivePage { it.copy(attachments = it.attachments + NoteAttachment(name = "Scanned Document", filePath = usedFile.absolutePath, kind = "SCAN")) }
                    statusNotice = "Document scan enhanced & attached"
                }
            }
        }
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            runCatching {
                val f = File(File(context.filesDir, "mono_media").apply { mkdirs() }, "raw_scan_${UUID.randomUUID()}.jpg")
                pendingScanPath = f.absolutePath
                scanCameraLauncher.launch(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f))
            }.onFailure { err ->
                statusNotice = "Camera scan unavailable: ${err.message ?: "error"}"
            }
        } else {
            statusNotice = "Camera permission is required for document scanning."
        }
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val f = File(File(context.filesDir, "mono_media").apply { mkdirs() }, "note_img_${UUID.randomUUID()}.jpg")
                context.contentResolver.openInputStream(uri)?.use { inp -> FileOutputStream(f).use { out -> inp.copyTo(out) } }
                withContext(Dispatchers.Main) {
                    updateActivePage { it.copy(attachments = it.attachments + NoteAttachment(name = "Image", filePath = f.absolutePath, kind = "IMAGE")) }
                }
            }
        }
    }

    val pdfPrintoutPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val paths = NotebookProHelper.renderPdfPrintoutToImages(context, uri)
                withContext(Dispatchers.Main) {
                    val atts = paths.mapIndexed { i, p -> NoteAttachment(name = "PDF Page ${i + 1}", filePath = p, kind = "PDF_PRINTOUT") }
                    updateActivePage { it.copy(attachments = it.attachments + atts) }
                    statusNotice = "Inserted ${atts.size} PDF printout page(s)"
                }
            }
        }
    }

    val dictationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
            updateActivePage { pg -> pg.copy(bodyText = if (pg.bodyText.isBlank()) spoken else "${pg.bodyText}\n$spoken") }
        }
    }

    val exportMarkdownLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
        val pg = page ?: return@rememberLauncherForActivityResult
        if (uri != null) scope.launch(Dispatchers.IO) {
            context.contentResolver.openOutputStream(uri)?.use { it.write(NotebookProHelper.exportPageToMarkdown(section?.name ?: "Section", pg).toByteArray()) }
            withContext(Dispatchers.Main) { statusNotice = "Exported Markdown" }
        }
    }

    val exportPdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val pg = page ?: return@rememberLauncherForActivityResult
        if (uri != null) scope.launch(Dispatchers.IO) {
            context.contentResolver.openOutputStream(uri)?.use { NotebookProHelper.exportPageToPdf(section?.name ?: "Section", pg, it) }
            withContext(Dispatchers.Main) { statusNotice = "Exported PDF" }
        }
    }

    if (immersiveReader && page != null) {
        BackHandler { immersiveReader = false }
        Column(modifier = Modifier.fillMaxSize().background(Color(0xFFFAF6EE)).padding(24.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("IMMERSIVE READER", style = MaterialTheme.typography.labelSmall, color = Color(0xFF6B7280))
                TextButton(onClick = { immersiveReader = false }) { Text("Exit Reader") }
            }
            Text(page.title.ifBlank { "Untitled Page" }, style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = Color(0xFF1F2937))
            Text(page.bodyText, fontSize = 19.sp, lineHeight = 32.sp, color = Color(0xFF111827))
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize().background(colors.background).imePadding()) {
        // Toolbar (Mobile-Responsive)
        var moreMenuOpen by remember { mutableStateOf(false) }
        val toggleReadAloud = {
            val pg = page
            if (pg != null) {
                if (isSpeaking) {
                    tts?.stop(); isSpeaking = false
                } else {
                    val txt = "${pg.title}. ${pg.bodyText}"
                    isSpeaking = true
                    if (tts == null) {
                        tts = TextToSpeech(context.applicationContext) { st ->
                            if (st == TextToSpeech.SUCCESS) { tts?.language = Locale.getDefault(); tts?.speak(txt, TextToSpeech.QUEUE_FLUSH, null, "note_tts") }
                            else isSpeaking = false
                        }
                    } else tts?.speak(txt, TextToSpeech.QUEUE_FLUSH, null, "note_tts")
                }
            }
        }
        Surface(color = colors.secondaryBackground, border = BorderStroke(1.dp, colors.border)) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isCompactToolbar = maxWidth < 600.dp
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = handleExit, modifier = Modifier.minimumInteractiveComponentSize().testTag("notebook_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = colors.primaryText)
                    }
                    Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                        Text(nb?.title ?: "Loading...", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = colors.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(saveStatus, style = MaterialTheme.typography.labelSmall, color = colors.secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (nb != null) {
                        if (!isCompactToolbar) {
                            IconButton(onClick = { showSearchDialog = true }, modifier = Modifier.minimumInteractiveComponentSize().testTag("notebook_search_button")) {
                                Icon(Icons.Outlined.Search, "Search", tint = colors.primaryText)
                            }
                            IconButton(onClick = { showMathDialog = true }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                Icon(Icons.Outlined.Calculate, "Math Solver", tint = colors.primaryText)
                            }
                        }
                        IconButton(onClick = {
                            if (isRecording) stopAndSaveRecording()
                            else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) beginRecording()
                            else recordPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }, modifier = Modifier.minimumInteractiveComponentSize().testTag("notebook_record_button")) {
                            Icon(if (isRecording) Icons.Outlined.Stop else Icons.Outlined.Mic, "Voice Memo", tint = if (isRecording) colors.danger else colors.primaryText)
                        }
                        if (!isCompactToolbar) {
                            IconButton(onClick = toggleReadAloud, modifier = Modifier.minimumInteractiveComponentSize()) {
                                Icon(Icons.Outlined.VolumeUp, "Read Aloud", tint = if (isSpeaking) colors.notebookAccent else colors.primaryText)
                            }
                        }
                    }
                    IconButton(onClick = { inkMode = !inkMode }, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(if (inkMode) Icons.Outlined.Edit else Icons.Outlined.Brush, "Ink Mode", tint = if (inkMode) colors.notebookAccent else colors.primaryText)
                    }
                    IconButton(onClick = { nb?.let { saveNotebook(it) } }, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Outlined.Save, "Save", tint = colors.notebookAccent)
                    }
                    if (isCompactToolbar && nb != null) {
                        Box {
                            IconButton(onClick = { moreMenuOpen = true }, modifier = Modifier.minimumInteractiveComponentSize().testTag("notebook_more_button")) {
                                Icon(Icons.Outlined.MoreVert, "More actions", tint = colors.primaryText)
                            }
                            DropdownMenu(expanded = moreMenuOpen, onDismissRequest = { moreMenuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text("Search Notebook") },
                                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                                    onClick = { moreMenuOpen = false; showSearchDialog = true }
                                )
                                DropdownMenuItem(
                                    text = { Text("Math Solver") },
                                    leadingIcon = { Icon(Icons.Outlined.Calculate, null) },
                                    onClick = { moreMenuOpen = false; showMathDialog = true }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (isSpeaking) "Stop Read Aloud" else "Read Aloud") },
                                    leadingIcon = { Icon(Icons.Outlined.VolumeUp, null) },
                                    onClick = { moreMenuOpen = false; toggleReadAloud() }
                                )
                            }
                        }
                    }
                }
            }
        }

        statusNotice?.let { notice ->
            Surface(color = colors.notebookAccent.copy(alpha = 0.14f), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(notice, style = MaterialTheme.typography.labelSmall, color = colors.primaryText, modifier = Modifier.weight(1f))
                    Text("Dismiss", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = colors.notebookAccent, modifier = Modifier.clickable { statusNotice = null }.padding(horizontal = 8.dp, vertical = 6.dp))
                }
            }
        }

        if (nb != null && section != null) {
            // Section & Page Strip
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).background(colors.surface).padding(horizontal = 10.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                nb.sections.forEachIndexed { idx, s ->
                    val label = if (s.sectionGroup.isNotBlank()) "${s.sectionGroup} / ${s.name}" else s.name
                    FilterChip(selected = idx == sectionIdx, onClick = { sectionIdx = idx; pageIdx = 0 }, label = { Text(label + if (s.passwordHash != null) " 🔒" else "") })
                }
                TextButton(onClick = {
                    val newSec = MonoNoteSection(name = "Section ${nb.sections.size + 1}")
                    saveNotebook(nb.copy(sections = nb.sections + newSec)); sectionIdx = nb.sections.size; pageIdx = 0
                }) { Text("+ Section") }
                IconButton(onClick = { showSectionDialog = true }, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Outlined.Settings, "Section settings", modifier = Modifier.size(18.dp))
                }

                Spacer(Modifier.width(8.dp))
                section.pages.forEachIndexed { idx, p ->
                    FilterChip(
                        selected = idx == pageIdx,
                        onClick = { pageIdx = idx },
                        label = { Text((if (p.isSubpage) "↳ " else "") + p.title.ifBlank { "Page ${idx + 1}" }) }
                    )
                }
                TextButton(onClick = {
                    val newPg = MonoNotePage(title = "Page ${section.pages.size + 1}")
                    val secs = nb.sections.toMutableList().apply { set(sectionIdx, section.copy(pages = section.pages + newPg)) }
                    saveNotebook(nb.copy(sections = secs)); pageIdx = section.pages.size
                }) { Text("+ Page") }
            }
            HorizontalDivider(color = colors.border)

            if (section.passwordHash != null && section.id !in unlockedSections) {
                var secPwd by remember { mutableStateOf("") }
                var secErr by remember { mutableStateOf(false) }
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.width(300.dp)) {
                        Icon(Icons.Outlined.Lock, null, tint = colors.notebookAccent, modifier = Modifier.size(36.dp))
                        Text("Section \"${section.name}\" Locked", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(value = secPwd, onValueChange = { secPwd = it; secErr = false }, label = { Text("Section Password") }, singleLine = true, isError = secErr)
                        if (secErr) Text("Incorrect password", color = colors.danger, style = MaterialTheme.typography.labelSmall)
                        Button(onClick = {
                            if (MonoSecurityHelper.verifyPassword(secPwd, section.passwordHash)) unlockedSections = unlockedSections + section.id
                            else secErr = true
                        }) { Text("Unlock Section") }
                    }
                }
                return@Column
            }

            if (page != null) {
                // Action Ribbon
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).background(colors.surface).padding(horizontal = 10.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(selected = !inkMode, onClick = { inkMode = false }, label = { Text("Note Editor") })
                    FilterChip(selected = inkMode, onClick = { inkMode = true }, label = { Text("Ink & Draw") })
                    FilterChip(selected = page.tags.isNotEmpty(), onClick = { showTagDialog = true }, leadingIcon = { Icon(Icons.Outlined.Label, null, modifier = Modifier.size(15.dp)) }, label = { Text("Tags (${page.tags.size})") })
                    FilterChip(selected = false, onClick = { showPageToolsDialog = true }, label = { Text("Templates & Tools") })
                    FilterChip(selected = false, onClick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, leadingIcon = { Icon(Icons.Outlined.Image, null, modifier = Modifier.size(15.dp)) }, label = { Text("Image") })
                    FilterChip(selected = false, onClick = {
                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                            runCatching {
                                val f = File(File(context.filesDir, "mono_media").apply { mkdirs() }, "raw_scan_${UUID.randomUUID()}.jpg")
                                pendingScanPath = f.absolutePath
                                scanCameraLauncher.launch(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f))
                            }.onFailure { err -> statusNotice = "Camera scan unavailable: ${err.message ?: "error"}" }
                        } else cameraPermLauncher.launch(Manifest.permission.CAMERA)
                    }, leadingIcon = { Icon(Icons.Outlined.CameraAlt, null, modifier = Modifier.size(15.dp)) }, label = { Text("Scan Doc") })
                    FilterChip(selected = false, onClick = { pdfPrintoutPicker.launch(arrayOf("application/pdf")) }, label = { Text("PDF Printout") })
                    FilterChip(selected = false, onClick = {
                        runCatching {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            }
                            dictationLauncher.launch(intent)
                        }.onFailure { statusNotice = "Device speech recognizer unavailable" }
                    }, leadingIcon = { Icon(Icons.Outlined.RecordVoiceOver, null, modifier = Modifier.size(15.dp)) }, label = { Text("Dictate") })
                    FilterChip(selected = false, onClick = { immersiveReader = true }, label = { Text("Immersive") })
                    FilterChip(selected = page.isSubpage, onClick = { updateActivePage { it.copy(isSubpage = !it.isSubpage) } }, label = { Text("Subpage") })
                    FilterChip(selected = false, onClick = { showCommentsHistoryDialog = true }, label = { Text("Comments/History") })
                    FilterChip(selected = false, onClick = {
                        scope.launch {
                            val doc = NotebookProHelper.convertPageToMonoDoc(page, section.name)
                            val meta = repository.createDocument(com.example.monooffice.core.model.MonoDocumentType.WRITER, doc.title)
                            repository.saveWriterDocument(doc.copy(id = meta.id))
                            statusNotice = "Sent \"${doc.title}\" to MonoDocs"
                        }
                    }, leadingIcon = { Icon(Icons.Outlined.Description, null, modifier = Modifier.size(15.dp)) }, label = { Text("Send→MonoDocs") })
                    FilterChip(selected = false, onClick = { exportPdfLauncher.launch("${page.title.ifBlank { "Note" }.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.pdf") }, leadingIcon = { Icon(Icons.Outlined.PictureAsPdf, null, modifier = Modifier.size(15.dp)) }, label = { Text("PDF") })
                    FilterChip(selected = false, onClick = { exportMarkdownLauncher.launch("${page.title.ifBlank { "Note" }.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.md") }, label = { Text("MD") })
                    FilterChip(selected = false, onClick = {
                        val activeSecName = section.name
                        val activePg = page
                        scope.launch(Dispatchers.IO) {
                            val outFile = runCatching {
                                val dir = repository.storage.exportsDir.apply { mkdirs() }
                                File(dir, "note_${activePg.id}.pdf").also { f ->
                                    FileOutputStream(f).use { NotebookProHelper.exportPageToPdf(activeSecName, activePg, it) }
                                }
                            }.getOrNull()
                            withContext(Dispatchers.Main) {
                                if (outFile == null || !MonoPrintHelper.printPdfFile(context, activePg.title.ifBlank { "MonoNotes" }, outFile)) {
                                    statusNotice = "Print unavailable"
                                }
                            }
                        }
                    }, leadingIcon = { Icon(Icons.Outlined.Print, null, modifier = Modifier.size(15.dp)) }, label = { Text("Print") })
                    if (section.pages.size > 1) {
                        FilterChip(selected = false, onClick = {
                            val remaining = section.pages.toMutableList().apply { removeAt(pageIdx) }
                            val updatedSec = section.copy(pages = remaining, deletedPages = section.deletedPages + page)
                            val secs = nb.sections.toMutableList().apply { set(sectionIdx, updatedSec) }
                            saveNotebook(nb.copy(sections = secs))
                            pageIdx = pageIdx.coerceIn(0, remaining.lastIndex)
                            statusNotice = "Moved page to section Recycle Bin"
                        }, label = { Text("Trash Page") })
                    }
                }
                if (inkMode) {
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).background(colors.secondaryBackground).padding(horizontal = 10.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        listOf("PEN" to "Pen", "PENCIL" to "Pencil", "HIGHLIGHTER" to "Highlighter", "ERASER" to "Eraser").forEach { (id, lbl) ->
                            FilterChip(selected = inkTool == id, onClick = { inkTool = id }, label = { Text(lbl) })
                        }
                        FilterChip(selected = false, onClick = {
                            val bgs = NotePageBackground.entries
                            updateActivePage { it.copy(background = bgs[(bgs.indexOf(page.background) + 1) % bgs.size]) }
                        }, label = { Text("Bg: ${page.background.label}") })
                        listOf("#6B8AFF", "#45B884", "#E39B4B", "#E06C75", "#F5F5F5", "#111827").forEach { hex ->
                            val swatch = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(colors.notebookAccent)
                            FilterChip(selected = penHex == hex, onClick = { penHex = hex }, label = { Box(Modifier.size(14.dp).background(swatch, RoundedCornerShape(3.dp))) })
                        }
                        FilterChip(selected = false, onClick = { strokeThickness = if (strokeThickness >= 8f) 2.5f else strokeThickness + 2f }, label = { Text("Size ${strokeThickness.toInt()}") })
                        FilterChip(selected = false, onClick = {
                            val last = page.strokes.lastOrNull() ?: return@FilterChip
                            val snapped = NotebookProHelper.recognizeShapeFromStroke(last) ?: return@FilterChip
                            updateActivePage { it.copy(strokes = it.strokes.dropLast(1) + snapped) }
                            statusNotice = "Snapped last stroke to geometric shape"
                        }, label = { Text("Ink→Shape") })
                        IconButton(onClick = { if (page.strokes.isNotEmpty()) updateActivePage { it.copy(strokes = it.strokes.dropLast(1)) } }, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(Icons.AutoMirrored.Outlined.Undo, "Undo Stroke", tint = colors.primaryText)
                        }
                    }
                }
                HorizontalDivider(color = colors.border)

                if (inkMode) {
                    val canvasBg = page.pageColorHex?.let { runCatching { Color(android.graphics.Color.parseColor(it)) }.getOrNull() } ?: colors.surface
                    Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(12.dp).background(canvasBg, RoundedCornerShape(8.dp)).border(1.dp, colors.border, RoundedCornerShape(8.dp))) {
                        Canvas(
                            modifier = Modifier.fillMaxSize().pointerInput(page.id, penHex, inkTool, strokeThickness) {
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        val rx = (offset.x / size.width).coerceIn(0f, 1f); val ry = (offset.y / size.height).coerceIn(0f, 1f)
                                        if (inkTool == "ERASER") {
                                            updateActivePage { pg -> pg.copy(strokes = pg.strokes.filterNot { st -> st.points.any { kotlin.math.hypot(it.xRatio - rx, it.yRatio - ry) < 0.04f } }) }
                                        } else {
                                            activePoints.clear(); activePoints.add(InkPoint(rx, ry))
                                        }
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val p = change.position
                                        val rx = (p.x / size.width).coerceIn(0f, 1f); val ry = (p.y / size.height).coerceIn(0f, 1f)
                                        if (inkTool == "ERASER") {
                                            updateActivePage { pg -> pg.copy(strokes = pg.strokes.filterNot { st -> st.points.any { kotlin.math.hypot(it.xRatio - rx, it.yRatio - ry) < 0.04f } }) }
                                        } else {
                                            activePoints.add(InkPoint(rx, ry, pressure = change.pressure))
                                        }
                                    },
                                    onDragEnd = {
                                        if (inkTool != "ERASER" && activePoints.size >= 2) {
                                            val stroke = InkStroke(
                                                colorHex = penHex,
                                                strokeWidthDp = if (inkTool == "HIGHLIGHTER") 14f else strokeThickness,
                                                isHighlighter = inkTool == "HIGHLIGHTER",
                                                isPencil = inkTool == "PENCIL",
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
                                NotePageBackground.RULED -> { var y = 48f; while (y < size.height) { drawLine(lineColor, Offset(0f, y), Offset(size.width, y), 1.5f); y += 48f } }
                                NotePageBackground.GRID -> { var y = 48f; while (y < size.height) { drawLine(lineColor, Offset(0f, y), Offset(size.width, y), 1f); y += 48f }; var x = 48f; while (x < size.width) { drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), 1f); x += 48f } }
                                NotePageBackground.DOTS -> { var y = 36f; while (y < size.height) { var x = 36f; while (x < size.width) { drawCircle(lineColor, 2.2f, Offset(x, y)); x += 36f }; y += 36f } }
                                NotePageBackground.BLANK -> Unit
                            }
                            fun drawStroke(pts: List<InkPoint>, hex: String, widthDp: Float, isHl: Boolean, isPencil: Boolean) {
                                if (pts.size < 2) return
                                val path = Path().apply {
                                    moveTo(pts[0].xRatio * size.width, pts[0].yRatio * size.height)
                                    for (i in 1 until pts.size) lineTo(pts[i].xRatio * size.width, pts[i].yRatio * size.height)
                                }
                                val alpha = when { isHl -> 0.32f; isPencil -> 0.65f; else -> 1f }
                                val strokeColor = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(colors.notebookAccent)
                                drawPath(path, strokeColor.copy(alpha = alpha), style = Stroke(widthDp.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                            }
                            page.strokes.forEach { drawStroke(it.points, it.colorHex, it.strokeWidthDp, it.isHighlighter, it.isPencil) }
                            if (activePoints.size >= 2) drawStroke(activePoints, penHex, if (inkTool == "HIGHLIGHTER") 14f else strokeThickness, inkTool == "HIGHLIGHTER", inkTool == "PENCIL")
                        }
                    }
                } else {
                    val pageTint = page.pageColorHex?.let { runCatching { Color(android.graphics.Color.parseColor(it)) }.getOrNull() } ?: colors.background
                    Column(modifier = Modifier.weight(1f).fillMaxWidth().background(pageTint).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(value = page.title, onValueChange = { t -> updateActivePage { it.copy(title = t) } }, label = { Text("Page Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                        if (page.tags.isNotEmpty()) {
                            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                page.tags.forEach { tag -> FilterChip(selected = true, onClick = { showTagDialog = true }, leadingIcon = { Icon(Icons.Outlined.Label, null, Modifier.size(14.dp)) }, label = { Text(tag) }) }
                            }
                        }

                        val wikiLinks = remember(page.bodyText) { NotebookProHelper.extractWikiLinks(page.bodyText) }
                        if (wikiLinks.isNotEmpty()) {
                            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Links:", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                                wikiLinks.forEach { linkTitle ->
                                    FilterChip(selected = false, onClick = {
                                        val match = nb.sections.mapIndexedNotNull { sI, s ->
                                            val pI = s.pages.indexOfFirst { it.title.equals(linkTitle, true) }
                                            if (pI >= 0) sI to pI else null
                                        }.firstOrNull()
                                        if (match != null) { sectionIdx = match.first; pageIdx = match.second }
                                        else {
                                            val newPg = MonoNotePage(title = linkTitle)
                                            val secs = nb.sections.toMutableList().apply { set(sectionIdx, section.copy(pages = section.pages + newPg)) }
                                            saveNotebook(nb.copy(sections = secs)); pageIdx = section.pages.size
                                        }
                                    }, label = { Text("[[$linkTitle]]") })
                                }
                            }
                        }

                        OutlinedTextField(value = page.bodyText, onValueChange = { body -> updateActivePage { it.copy(bodyText = body) } }, label = { Text("Notes (use [[Page Name]] for Wiki-Links)") }, minLines = 6, modifier = Modifier.fillMaxWidth())

                        page.webClipSource?.takeIf { it.isNotBlank() }?.let { src ->
                            Surface(color = colors.secondaryBackground, shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, colors.border)) {
                                Text("Clipped Source: $src", style = MaterialTheme.typography.labelSmall, color = colors.notebookAccent, modifier = Modifier.fillMaxWidth().padding(10.dp))
                            }
                        }

                        page.tables.forEach { tbl ->
                            Surface(color = colors.surface, shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, colors.border), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(tbl.title, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                                    tbl.rows.forEachIndexed { r, row ->
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            row.forEachIndexed { c, cell ->
                                                OutlinedTextField(
                                                    value = cell,
                                                    onValueChange = { nextV ->
                                                        updateActivePage { pg ->
                                                            pg.copy(tables = pg.tables.map { t ->
                                                                if (t.id != tbl.id) t else t.copy(rows = t.rows.mapIndexed { ri, rr -> if (ri != r) rr else rr.mapIndexed { ci, cc -> if (ci == c) nextV else cc } })
                                                            })
                                                        }
                                                    },
                                                    singleLine = true,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        page.attachments.forEach { att ->
                            Surface(color = colors.secondaryBackground, shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, colors.border), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("${att.kind}: ${att.name}", style = MaterialTheme.typography.labelMedium, color = colors.primaryText)
                                        IconButton(onClick = { updateActivePage { pg -> pg.copy(attachments = pg.attachments.filterNot { it.id == att.id }) } }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                            Icon(Icons.Outlined.Delete, "Remove attachment", tint = colors.danger, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    val bmp by produceState<Bitmap?>(initialValue = null, att.filePath) {
                                        value = withContext(Dispatchers.IO) {
                                            MonoBitmapUtils.decodeSampledBitmap(att.filePath, 1024, 1024)
                                        }
                                    }
                                    if (bmp != null) {
                                        Image(bmp!!.asImageBitmap(), att.name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(6.dp)))
                                    }
                                }
                            }
                        }

                        if (page.audioMemos.isNotEmpty()) {
                            Text("VOICE MEMOS", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                            page.audioMemos.forEach { memo ->
                                val isPlayingThis = playingMemoId == memo.id
                                Surface(color = colors.secondaryBackground, shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, colors.border), modifier = Modifier.fillMaxWidth()) {
                                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = {
                                            if (isPlayingThis) {
                                                runCatching { activePlayer?.stop(); activePlayer?.release() }; activePlayer = null; playingMemoId = null
                                            } else {
                                                runCatching { activePlayer?.stop(); activePlayer?.release() }; playingMemoId = memo.id
                                                activePlayer = NotebookProHelper.playAudioFile(memo.filePath) { playingMemoId = null }
                                            }
                                        }) { Icon(if (isPlayingThis) Icons.Outlined.Stop else Icons.Outlined.PlayArrow, "Play/Stop", tint = colors.notebookAccent) }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(memo.label, style = MaterialTheme.typography.bodyMedium, color = colors.primaryText)
                                            Text("${(memo.durationMs / 1000).coerceAtLeast(1)}s local AAC", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                                        }
                                        IconButton(onClick = {
                                            runCatching { File(memo.filePath).delete() }
                                            updateActivePage { pg -> pg.copy(audioMemos = pg.audioMemos.filterNot { it.id == memo.id }) }
                                        }) { Icon(Icons.Outlined.Delete, "Delete memo", tint = colors.danger, modifier = Modifier.size(18.dp)) }
                                    }
                                }
                            }
                        }

                        Text("CHECKLIST", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                        page.checklist.forEach { item ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Checkbox(checked = item.checked, onCheckedChange = { checked -> updateActivePage { pg -> pg.copy(checklist = pg.checklist.map { if (it.id == item.id) it.copy(checked = checked) else it }) } })
                                Text(item.text, style = MaterialTheme.typography.bodyMedium, color = colors.primaryText, modifier = Modifier.weight(1f))
                                IconButton(onClick = { updateActivePage { pg -> pg.copy(checklist = pg.checklist.filterNot { it.id == item.id }) } }) { Icon(Icons.Outlined.Delete, "Remove", tint = colors.secondaryText, modifier = Modifier.size(18.dp)) }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = newCheckText, onValueChange = { newCheckText = it }, placeholder = { Text("Add checklist item...") }, singleLine = true, modifier = Modifier.weight(1f))
                            IconButton(onClick = {
                                if (newCheckText.isNotBlank()) { updateActivePage { it.copy(checklist = it.checklist + NoteChecklistItem(text = newCheckText.trim())) }; newCheckText = "" }
                            }) { Icon(Icons.Outlined.CheckBox, "Add checklist item", tint = colors.notebookAccent) }
                        }
                    }
                }
            }
        }
    }

    if (showSearchDialog && nb != null) NotebookSearchDialog(nb, { sI, pI -> sectionIdx = sI; pageIdx = pI }, { showSearchDialog = false })
    if (showTagDialog && page != null) NotebookTagDialog(page.tags, { tag -> updateActivePage { pg -> pg.copy(tags = if (tag in pg.tags) pg.tags - tag else pg.tags + tag) } }, { showTagDialog = false })
    if (showMathDialog) NotebookMathSolverDialog({ res -> updateActivePage { pg -> pg.copy(bodyText = if (pg.bodyText.isBlank()) res else "${pg.bodyText}\n$res") } }, { showMathDialog = false })
    if (showSectionDialog && nb != null && section != null) {
        NotebookSectionManageDialog(
            section = section,
            onUpdateSectionMeta = { n, g ->
                val secs = nb.sections.toMutableList().apply { set(sectionIdx, section.copy(name = n.ifBlank { section.name }, sectionGroup = g.trim())) }
                saveNotebook(nb.copy(sections = secs)); statusNotice = "Section updated"
            },
            onToggleSectionPassword = { pwd ->
                val nextHash = if (pwd.isBlank()) null else MonoSecurityHelper.hashPassword(pwd)
                val secs = nb.sections.toMutableList().apply { set(sectionIdx, section.copy(passwordHash = nextHash)) }
                saveNotebook(nb.copy(sections = secs)); statusNotice = if (nextHash == null) "Section lock removed" else "Section password set"
            },
            onRestoreDeletedPage = { dp ->
                val secs = nb.sections.toMutableList().apply { set(sectionIdx, section.copy(pages = section.pages + dp, deletedPages = section.deletedPages - dp)) }
                saveNotebook(nb.copy(sections = secs)); pageIdx = section.pages.size; statusNotice = "Restored \"${dp.title}\""
            },
            onDismiss = { showSectionDialog = false }
        )
    }
    if (showPageToolsDialog && page != null) {
        NotebookPageStyleAndToolsDialog(
            page = page,
            onApplyTemplate = { tmpl -> updateActivePage { NotebookProHelper.applyTemplate(tmpl, it) } },
            onSetPageColor = { hex -> updateActivePage { it.copy(pageColorHex = hex) } },
            onTranslateTerms = { lang -> updateActivePage { it.copy(bodyText = NotebookProHelper.translateGlossaryOffline(it.bodyText, lang)) } },
            onSaveWebClip = { clip -> updateActivePage { it.copy(webClipSource = clip.trim()) } },
            onAddTable = { updateActivePage { it.copy(tables = it.tables + NoteInlineTable()) } },
            onDismiss = { showPageToolsDialog = false }
        )
    }
    if (showCommentsHistoryDialog && page != null) {
        NotebookCommentsAndHistoryDialog(
            page = page,
            onAddComment = { c -> updateActivePage { it.copy(comments = it.comments + c) } },
            onSaveSnapshot = { lbl -> updateActivePage { it.copy(versions = it.versions + NotePageVersion(label = lbl, title = it.title, bodyText = it.bodyText)) } },
            onRestoreSnapshot = { v -> updateActivePage { it.copy(title = v.title, bodyText = v.bodyText) } },
            onDismiss = { showCommentsHistoryDialog = false }
        )
    }
}
