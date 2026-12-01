package com.example.monooffice.features.writer

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoCodeFont
import com.example.monooffice.core.designsystem.MonoSurfaceCard
import com.example.monooffice.core.designsystem.MonoTagChip
import com.example.monooffice.engines.monodoc.DocBlock
import com.example.monooffice.engines.monodoc.DocBlockKind
import com.example.monooffice.engines.monodoc.ListStyleType
import com.example.monooffice.engines.monodoc.PageOrientation
import com.example.monooffice.engines.monodoc.ParagraphStyleType
import com.example.monooffice.engines.monodoc.WriterViewMode
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun WriterScreen(
    viewModel: WriterViewModel,
    onNavigateBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val versions by viewModel.versions.collectAsStateWithLifecycle()
    val sheetDocuments by viewModel.sheetDocuments.collectAsStateWithLifecycle()
    val writerDocuments by viewModel.writerDocuments.collectAsStateWithLifecycle()
    val colors = LocalMonoColors.current
    val context = LocalContext.current

    var exportMenuOpen by remember { mutableStateOf(false) }
    var moreMenuOpen by remember { mutableStateOf(false) }
    var showVersionDialog by remember { mutableStateOf(false) }
    var showHeaderFooterDialog by remember { mutableStateOf(false) }
    var showCommentDialog by remember { mutableStateOf(false) }
    var showCommentsSheet by remember { mutableStateOf(false) }
    var showTitleDialog by remember { mutableStateOf(false) }
    var showWatermarkDialog by remember { mutableStateOf(false) }
    var showFootnoteDialog by remember { mutableStateOf(false) }
    var showRevisionsDialog by remember { mutableStateOf(false) }
    var showMailMergeDialog by remember { mutableStateOf(false) }
    var showSpecialInsertDialog by remember { mutableStateOf(false) }
    var showCitationsDialog by remember { mutableStateOf(false) }
    var showSecurityPropsDialog by remember { mutableStateOf(false) }
    var showTemplatesCompareDialog by remember { mutableStateOf(false) }
    var pendingMergeRows by remember { mutableStateOf<List<Map<String, String>>>(emptyList()) }
    var pendingExportFormat by remember { mutableStateOf("pdf") }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        if (uri != null) viewModel.exportToUri(context, uri, pendingExportFormat)
    }

    val mergePdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null && pendingMergeRows.isNotEmpty()) viewModel.exportMailMergePdf(context, uri, pendingMergeRows)
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.insertImageFromUri(context, uri)
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingCameraUri
        if (ok && uri != null) viewModel.insertImageFromUri(context, uri, "Captured Snapshot")
    }

    val launchCameraCapture = {
        runCatching {
            val mediaDir = File(context.filesDir, "mono_media").apply { mkdirs() }
            val photoFile = File(mediaDir, "cam_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        }.onFailure { err ->
            viewModel.reportBanner("Camera unavailable: ${err.message ?: "error"}")
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            viewModel.reportBanner("Camera permission is required to capture snapshots.")
        }
    }

    val handleExit: () -> Unit = {
        viewModel.saveOnExit()
        onNavigateBack()
    }
    BackHandler(onBack = handleExit)

    val doc = state.doc

    if (doc != null && !state.isPasswordUnlocked) {
        var passAttempt by remember { mutableStateOf("") }
        var passError by remember { mutableStateOf(false) }
        Box(modifier = Modifier.fillMaxSize().background(colors.background), contentAlignment = Alignment.Center) {
            MonoSurfaceCard(modifier = Modifier.widthIn(max = 380.dp).padding(20.dp)) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, tint = colors.accent)
                        Text("Protected Document", style = MaterialTheme.typography.titleMedium, color = colors.primaryText)
                    }
                    Text("Enter the local password to unlock \"${doc.title}\".", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                    OutlinedTextField(
                        value = passAttempt,
                        onValueChange = { passAttempt = it; passError = false },
                        label = { Text("Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        isError = passError,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (passError) Text("Incorrect password", style = MaterialTheme.typography.labelSmall, color = colors.danger)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = onNavigateBack) { Text("Back") }
                        Button(onClick = { passError = !viewModel.unlockWithPassword(passAttempt) }) { Text("Unlock") }
                    }
                }
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .imePadding()
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.isCtrlPressed) {
                    when (event.key) {
                        Key.B -> { val t = !state.activeFormat.bold; viewModel.toggleInlineFormat({ it.copy(bold = t) }, { it.copy(bold = t) }); true }
                        Key.I -> { val t = !state.activeFormat.italic; viewModel.toggleInlineFormat({ it.copy(italic = t) }, { it.copy(italic = t) }); true }
                        Key.U -> { val t = !state.activeFormat.underline; viewModel.toggleInlineFormat({ it.copy(underline = t) }, { it.copy(underline = t) }); true }
                        Key.Z -> { viewModel.undo(); true }
                        Key.Y -> { viewModel.redo(); true }
                        Key.F -> { viewModel.toggleFindBar(); true }
                        Key.S -> { viewModel.saveNow(); true }
                        Key.C -> { viewModel.copyActiveBlock(false); true }
                        Key.X -> { viewModel.copyActiveBlock(true); true }
                        Key.V -> { viewModel.pasteIntoActiveBlock(); true }
                        else -> false
                    }
                } else false
            }
    ) {
        // Top Toolbar (Mobile-Responsive)
        Surface(color = colors.secondaryBackground, border = BorderStroke(1.dp, colors.border)) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isCompactToolbar = maxWidth < 600.dp
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = handleExit, modifier = Modifier.minimumInteractiveComponentSize().testTag("writer_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = colors.primaryText)
                    }
                    Column(modifier = Modifier.weight(1f).clickable { showTitleDialog = true }.padding(horizontal = 4.dp)) {
                        Text(doc?.title ?: "Loading...", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = colors.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(state.saveStatus.label, style = MaterialTheme.typography.labelSmall, color = if (state.saveStatus == WriterSaveStatus.RECOVERED) colors.warning else colors.secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { viewModel.undo() }, enabled = state.canUndo, modifier = Modifier.minimumInteractiveComponentSize().testTag("writer_undo_button")) {
                        Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo", tint = if (state.canUndo) colors.primaryText else colors.disabledText)
                    }
                    IconButton(onClick = { viewModel.redo() }, enabled = state.canRedo, modifier = Modifier.minimumInteractiveComponentSize().testTag("writer_redo_button")) {
                        Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = "Redo", tint = if (state.canRedo) colors.primaryText else colors.disabledText)
                    }
                    if (!isCompactToolbar) {
                        IconButton(onClick = { viewModel.toggleFindBar() }, modifier = Modifier.minimumInteractiveComponentSize().testTag("writer_find_button")) {
                            Icon(Icons.Outlined.Search, contentDescription = "Find & Replace", tint = colors.primaryText)
                        }
                    }
                    IconButton(onClick = { viewModel.saveNow() }, modifier = Modifier.minimumInteractiveComponentSize().testTag("writer_save_button")) {
                        Icon(Icons.Outlined.Save, contentDescription = "Save now", tint = colors.accent)
                    }

                    Box {
                        if (!isCompactToolbar) {
                            IconButton(onClick = { exportMenuOpen = true }, modifier = Modifier.minimumInteractiveComponentSize().testTag("writer_export_button")) {
                                Icon(Icons.Outlined.FileDownload, contentDescription = "Export & Print", tint = colors.primaryText)
                            }
                        }
                        DropdownMenu(expanded = exportMenuOpen, onDismissRequest = { exportMenuOpen = false }) {
                            val titleBase = (doc?.title ?: "Document").ifBlank { "Document" }.replace(Regex("[^a-zA-Z0-9_-]"), "_")
                            listOf(
                                "pdf" to "Export PDF (.pdf)",
                                "docx" to "Export Word (.docx)",
                                "odt" to "Export OpenDocument (.odt)",
                                "rtf" to "Export Rich Text (.rtf)",
                                "md" to "Export Markdown (.md)",
                                "txt" to "Export Plain Text (.txt)",
                                "modoc" to "Export Native (.modoc)"
                            ).forEach { (fmt, label) ->
                                DropdownMenuItem(text = { Text(label) }, onClick = {
                                    exportMenuOpen = false
                                    pendingExportFormat = fmt
                                    exportLauncher.launch("$titleBase.$fmt")
                                })
                            }
                            DropdownMenuItem(
                                text = { Text("Print Document") },
                                leadingIcon = { Icon(Icons.Outlined.Print, null) },
                                onClick = { exportMenuOpen = false; viewModel.printDocument(context) }
                            )
                            DropdownMenuItem(
                                text = { Text("Share PDF Locally") },
                                leadingIcon = { Icon(Icons.Outlined.Share, null) },
                                onClick = {
                                    exportMenuOpen = false
                                    viewModel.sharePdfDocument(context)
                                }
                            )
                        }
                    }

                    Box {
                        IconButton(onClick = { moreMenuOpen = true }, modifier = Modifier.minimumInteractiveComponentSize().testTag("writer_more_button")) {
                            Icon(Icons.Outlined.MoreVert, contentDescription = "More options", tint = colors.primaryText)
                        }
                        DropdownMenu(expanded = moreMenuOpen, onDismissRequest = { moreMenuOpen = false }) {
                            if (isCompactToolbar) {
                                DropdownMenuItem(
                                    text = { Text("Find & Replace") },
                                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                                    onClick = { moreMenuOpen = false; viewModel.toggleFindBar() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Export & Print...") },
                                    leadingIcon = { Icon(Icons.Outlined.FileDownload, null) },
                                    onClick = { moreMenuOpen = false; exportMenuOpen = true }
                                )
                                HorizontalDivider()
                            }
                            DropdownMenuItem(
                                text = { Text("Save Version Snapshot") },
                                leadingIcon = { Icon(Icons.Outlined.History, null) },
                                onClick = {
                                    moreMenuOpen = false
                                    val stamp = SimpleDateFormat("MMM d HH:mm", Locale.getDefault()).format(Date())
                                    viewModel.saveNow(versionLabel = "Snapshot $stamp")
                                }
                            )
                            DropdownMenuItem(text = { Text("Version History (${versions.size})") }, onClick = { moreMenuOpen = false; showVersionDialog = true })
                            DropdownMenuItem(
                                text = { Text(if (doc?.readOnly == true) "Disable Read-Only" else "Enable Read-Only") },
                                leadingIcon = { Icon(if (doc?.readOnly == true) Icons.Outlined.LockOpen else Icons.Outlined.Lock, null) },
                                onClick = { moreMenuOpen = false; viewModel.toggleReadOnly() }
                            )
                            DropdownMenuItem(text = { Text("Properties, Password & Sign") }, onClick = { moreMenuOpen = false; showSecurityPropsDialog = true })
                            DropdownMenuItem(text = { Text("Rename Document") }, onClick = { moreMenuOpen = false; showTitleDialog = true })
                        }
                    }
                }
            }
        }

        if (state.bannerMessage != null) {
            MonoSurfaceCard(elevated = true, borderColor = colors.accent.copy(alpha = 0.45f), modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(state.bannerMessage!!, style = MaterialTheme.typography.bodySmall, color = colors.primaryText, modifier = Modifier.weight(1f))
                    IconButton(onClick = { viewModel.dismissBanner() }, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Outlined.Close, contentDescription = "Dismiss", tint = colors.secondaryText, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        if (state.showFindBar) {
            Surface(color = colors.elevatedSurface, border = BorderStroke(1.dp, colors.border), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = state.findQuery, onValueChange = { viewModel.updateFindQuery(it) }, placeholder = { Text("Find...") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = state.replaceQuery, onValueChange = { viewModel.updateReplaceQuery(it) }, placeholder = { Text("Replace...") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = state.useRegex, onCheckedChange = { viewModel.toggleRegex() })
                            Text("Regex", style = MaterialTheme.typography.labelMedium, color = colors.primaryText)
                            Spacer(Modifier.width(12.dp))
                            Text("${state.findMatches.size} match(es)", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                        }
                        Row {
                            TextButton(onClick = { viewModel.replaceAllMatches() }) { Text("Replace All") }
                            TextButton(onClick = { viewModel.toggleFindBar() }) { Text("Close") }
                        }
                    }
                }
            }
        }

        if (!state.focusMode && state.viewMode != WriterViewMode.READ && doc != null) {
            WriterRibbon(
                state = state,
                viewModel = viewModel,
                onOpenHeaderFooter = { showHeaderFooterDialog = true },
                onInsertImage = { imagePickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                onInsertScreenshot = {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                        launchCameraCapture()
                    } else {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                },
                onOpenSpecialInsert = { showSpecialInsertDialog = true },
                onOpenFootnotes = { showFootnoteDialog = true },
                onOpenWatermark = { showWatermarkDialog = true },
                onOpenMailMerge = { showMailMergeDialog = true },
                onOpenCitations = { showCitationsDialog = true },
                onOpenTemplatesCompare = { showTemplatesCompareDialog = true },
                onOpenRevisions = { showRevisionsDialog = true },
                onAddComment = { showCommentDialog = true },
                onViewComments = { showCommentsSheet = true },
                onOpenSecurityProps = { showSecurityPropsDialog = true }
            )
        }

        if (doc != null) {
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (state.showNavigationPane) {
                    val headings = doc.blocks.filter {
                        it.kind == DocBlockKind.PARAGRAPH &&
                            (it.styleType == ParagraphStyleType.HEADING_1 || it.styleType == ParagraphStyleType.HEADING_2 || it.styleType == ParagraphStyleType.HEADING_3)
                    }
                    Surface(color = colors.secondaryBackground, border = BorderStroke(1.dp, colors.border), modifier = Modifier.width(180.dp).fillMaxHeight()) {
                        Column(modifier = Modifier.padding(10.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("NAVIGATION", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                            if (headings.isEmpty()) {
                                Text("Add Heading 1-3 styles to navigate.", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                            } else {
                                headings.forEach { h ->
                                    Text(
                                        text = h.text.ifBlank { "(Untitled heading)" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (state.activeBlockId == h.id) colors.accent else colors.primaryText,
                                        modifier = Modifier.fillMaxWidth().clickable { viewModel.jumpToBlock(h.id) }.padding(vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                val isDarkPaper = doc.pageSettings.pageColorHex.equals("#1A1A1A", ignoreCase = true)
                val paperBg = when (doc.pageSettings.pageColorHex.uppercase()) {
                    "#FDF8EE" -> Color(0xFFFDF8EE)
                    "#1A1A1A" -> Color(0xFF1A1A1A)
                    else -> Color(0xFFFFFFFF)
                }
                val paperFg = if (isDarkPaper) Color(0xFFF5F5F5) else Color(0xFF171717)
                val paperSubtle = if (isDarkPaper) Color(0xFFA0A0A0) else Color(0xFF666666)
                val maxPageWidthDp = when {
                    state.viewMode == WriterViewMode.WEB -> 900.dp
                    doc.pageSettings.orientation == PageOrientation.LANDSCAPE -> 840.dp
                    else -> 640.dp
                } * state.zoom
                val marginDp = (doc.pageSettings.margins.marginPt * 0.48f).dp

                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight().background(colors.background).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 16.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Surface(
                        modifier = Modifier.widthIn(max = maxPageWidthDp).fillMaxWidth(),
                        shape = RoundedCornerShape(if (state.viewMode == WriterViewMode.PRINT) 4.dp else 8.dp),
                        color = paperBg,
                        border = BorderStroke(if (doc.pageBorderEnabled) 2.dp else 1.dp, if (doc.pageBorderEnabled) paperFg.copy(alpha = 0.65f) else colors.border)
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            if (state.showGridlines) {
                                Canvas(modifier = Modifier.matchParentSize()) {
                                    val step = 28.dp.toPx()
                                    var gx = 0f
                                    while (gx < size.width) {
                                        drawLine(paperSubtle.copy(alpha = 0.12f), Offset(gx, 0f), Offset(gx, size.height), 1f)
                                        gx += step
                                    }
                                    var gy = 0f
                                    while (gy < size.height) {
                                        drawLine(paperSubtle.copy(alpha = 0.12f), Offset(0f, gy), Offset(size.width, gy), 1f)
                                        gy += step
                                    }
                                }
                            }
                            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = marginDp, vertical = marginDp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (state.showRuler && state.viewMode != WriterViewMode.READ) {
                                    WriterHorizontalRuler(paperSubtle = paperSubtle)
                                }
                                if (doc.watermarkText.isNotBlank()) {
                                    Text("WATERMARK: ${doc.watermarkText.uppercase()}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = paperSubtle.copy(alpha = 0.55f), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                                }
                                if (doc.headerText.isNotBlank() && state.viewMode == WriterViewMode.PRINT) {
                                    Text(doc.headerText, style = MaterialTheme.typography.labelSmall, color = paperSubtle, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.End)
                                    HorizontalDivider(color = paperSubtle.copy(alpha = 0.2f))
                                }

                                var numCounter = 1
                                doc.blocks.forEach { block ->
                                    val listIndex = if ((block.kind == DocBlockKind.PARAGRAPH || block.kind == DocBlockKind.DROP_CAP) && (block.listStyle == ListStyleType.NUMBERED || block.listStyle == ListStyleType.MULTILEVEL)) {
                                        numCounter++
                                    } else {
                                        if (block.kind == DocBlockKind.PARAGRAPH && block.listStyle == ListStyleType.NONE) numCounter = 1
                                        0
                                    }
                                    val effectiveReadOnly = doc.readOnly || state.viewMode == WriterViewMode.READ
                                    when (block.kind) {
                                        DocBlockKind.PARAGRAPH, DocBlockKind.DROP_CAP -> {
                                            EditableParagraphBlock(
                                                block = block, listNumber = listIndex, isFocused = state.activeBlockId == block.id,
                                                readOnly = effectiveReadOnly, paperFg = paperFg, paperSubtle = paperSubtle,
                                                accentColor = colors.accent, zoom = state.zoom,
                                                onFocus = { sel -> viewModel.setFocusedBlock(block.id, sel) },
                                                onChange = { text, sel -> viewModel.onParagraphTextChanged(block.id, text, sel) },
                                                onInsertNext = { viewModel.insertBlockAfterCurrent(DocBlock(listStyle = block.listStyle)) }
                                            )
                                        }
                                        DocBlockKind.TABLE -> {
                                            EditableTableBlock(
                                                block = block, readOnly = effectiveReadOnly, paperFg = paperFg,
                                                borderColor = paperSubtle.copy(alpha = 0.4f), accentColor = colors.accent,
                                                onCellEdit = { r, c, v -> viewModel.updateTableCell(block.id, r, c, v) },
                                                onDelete = { viewModel.deleteBlock(block.id) }
                                            )
                                        }
                                        DocBlockKind.IMAGE -> {
                                            WriterImageBlock(
                                                block = block, readOnly = effectiveReadOnly, paperSubtle = paperSubtle,
                                                onUpdateImage = { cap, w -> viewModel.updateImageBlock(block.id, cap, w) },
                                                onDelete = { viewModel.deleteBlock(block.id) }
                                            )
                                        }
                                        DocBlockKind.DIVIDER -> {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                HorizontalDivider(modifier = Modifier.weight(1f).padding(vertical = 8.dp), color = paperSubtle.copy(alpha = 0.45f))
                                                if (!effectiveReadOnly) {
                                                    IconButton(onClick = { viewModel.deleteBlock(block.id) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                                        Icon(Icons.Outlined.Delete, contentDescription = "Remove divider", tint = paperSubtle, modifier = Modifier.size(16.dp))
                                                    }
                                                }
                                            }
                                        }
                                        DocBlockKind.PAGE_BREAK, DocBlockKind.SECTION_BREAK -> {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).border(1.dp, paperSubtle.copy(alpha = 0.35f), RoundedCornerShape(4.dp)).padding(horizontal = 10.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(if (block.kind == DocBlockKind.SECTION_BREAK) "SECTION BREAK" else "PAGE BREAK", style = MaterialTheme.typography.labelSmall, color = paperSubtle)
                                                if (!effectiveReadOnly) {
                                                    IconButton(onClick = { viewModel.deleteBlock(block.id) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                                        Icon(Icons.Outlined.Close, contentDescription = "Remove break", tint = paperSubtle, modifier = Modifier.size(16.dp))
                                                    }
                                                }
                                            }
                                        }
                                        else -> {
                                            WriterSpecialBlockCard(
                                                block = block, readOnly = effectiveReadOnly, paperFg = paperFg, paperSubtle = paperSubtle,
                                                accentColor = colors.accent,
                                                onUpdateControlValue = { v -> viewModel.updateBlock(block.id) { it.copy(controlValue = v) } },
                                                onDelete = { viewModel.deleteBlock(block.id) }
                                            )
                                        }
                                    }
                                }

                                if (!doc.readOnly && state.viewMode != WriterViewMode.READ) {
                                    TextButton(onClick = { viewModel.insertBlockAfterCurrent(DocBlock()) }, modifier = Modifier.testTag("writer_add_paragraph")) {
                                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Add Paragraph", color = colors.accent)
                                    }
                                }

                                if (doc.footnotes.isNotEmpty()) {
                                    Spacer(Modifier.height(8.dp))
                                    HorizontalDivider(color = paperSubtle.copy(alpha = 0.25f))
                                    doc.footnotes.sortedBy { it.number }.forEach { fn ->
                                        Text("[${fn.number}] ${if (fn.isEndnote) "(Endnote) " else ""}${fn.text}", style = MaterialTheme.typography.labelSmall, color = paperSubtle)
                                    }
                                }

                                if (state.viewMode == WriterViewMode.PRINT && (doc.footerText.isNotBlank() || doc.showPageNumbers)) {
                                    Spacer(Modifier.height(14.dp))
                                    HorizontalDivider(color = paperSubtle.copy(alpha = 0.2f))
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(doc.footerText, style = MaterialTheme.typography.labelSmall, color = paperSubtle)
                                        if (doc.showPageNumbers) Text("Page 1 of ${state.stats.estimatedPages}", style = MaterialTheme.typography.labelSmall, color = paperSubtle)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Surface(color = colors.secondaryBackground, border = BorderStroke(1.dp, colors.border)) {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${state.stats.words} words • ${state.stats.characters} chars • ${state.stats.estimatedPages} pg • ${doc?.pageSettings?.columns ?: 1} col", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoCodeFont), color = colors.secondaryText)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (doc?.digitalSignatureSeal != null) MonoTagChip(label = "SIGNED", accent = colors.success)
                    if (doc?.readOnly == true) MonoTagChip(label = "READ ONLY", accent = colors.warning)
                    Text(
                        text = if (state.focusMode) "Exit Focus" else if (state.viewMode == WriterViewMode.READ) "Exit Read" else "${(state.zoom * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.accent,
                        modifier = Modifier.clickable {
                            if (state.focusMode) viewModel.setFocusMode(false)
                            else if (state.viewMode == WriterViewMode.READ) viewModel.setViewMode(WriterViewMode.PRINT)
                        }
                    )
                }
            }
        }
    }

    if (showTitleDialog && doc != null) {
        var newTitle by remember { mutableStateOf(doc.title) }
        AlertDialog(
            onDismissRequest = { showTitleDialog = false },
            title = { Text("Document Title") },
            text = { OutlinedTextField(value = newTitle, onValueChange = { newTitle = it }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            confirmButton = { TextButton(onClick = { viewModel.updateTitle(newTitle); showTitleDialog = false }) { Text("Apply") } },
            dismissButton = { TextButton(onClick = { showTitleDialog = false }) { Text("Cancel") } }
        )
    }
    if (showVersionDialog) {
        AlertDialog(
            onDismissRequest = { showVersionDialog = false },
            title = { Text("Local Version History") },
            text = {
                if (versions.isEmpty()) Text("No saved snapshots yet.")
                else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    versions.forEach { v ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(v.label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            TextButton(onClick = { showVersionDialog = false; viewModel.restoreVersion(v) }) { Text("Restore") }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showVersionDialog = false }) { Text("Close") } }
        )
    }
    if (showHeaderFooterDialog && doc != null) {
        var hText by remember { mutableStateOf(doc.headerText) }
        var fText by remember { mutableStateOf(doc.footerText) }
        var showNums by remember { mutableStateOf(doc.showPageNumbers) }
        AlertDialog(
            onDismissRequest = { showHeaderFooterDialog = false },
            title = { Text("Header & Footer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = hText, onValueChange = { hText = it }, label = { Text("Header text") })
                    OutlinedTextField(value = fText, onValueChange = { fText = it }, label = { Text("Footer text") })
                    Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = showNums, onCheckedChange = { showNums = it }); Text("Show page numbers") }
                }
            },
            confirmButton = { TextButton(onClick = { viewModel.updateHeaderFooter(hText, fText, showNums); showHeaderFooterDialog = false }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { showHeaderFooterDialog = false }) { Text("Cancel") } }
        )
    }
    if (showCommentDialog) {
        var commentText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCommentDialog = false },
            title = { Text("Add Review Comment") },
            text = { OutlinedTextField(value = commentText, onValueChange = { commentText = it }, label = { Text("Comment") }, modifier = Modifier.fillMaxWidth()) },
            confirmButton = { TextButton(onClick = { viewModel.addComment(commentText); showCommentDialog = false }) { Text("Add") } },
            dismissButton = { TextButton(onClick = { showCommentDialog = false }) { Text("Cancel") } }
        )
    }
    if (showCommentsSheet && doc != null) {
        AlertDialog(
            onDismissRequest = { showCommentsSheet = false },
            title = { Text("Comments (${doc.comments.size})") },
            text = {
                if (doc.comments.isEmpty()) Text("No comments yet.")
                else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    doc.comments.forEach { c ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(c.text, style = MaterialTheme.typography.bodySmall)
                                Text(if (c.resolved) "Resolved" else "Open", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                            }
                            TextButton(onClick = { viewModel.resolveComment(c.id) }) { Text(if (c.resolved) "Reopen" else "Resolve") }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCommentsSheet = false }) { Text("Close") } }
        )
    }
    if (showWatermarkDialog && doc != null) WriterWatermarkDialog(doc.watermarkText, { viewModel.updateWatermark(it) }, { showWatermarkDialog = false })
    if (showFootnoteDialog && doc != null) WriterFootnoteDialog(doc, { t, e -> viewModel.addFootnote(t, e) }, { viewModel.deleteFootnote(it) }, { showFootnoteDialog = false })
    if (showRevisionsDialog && doc != null) WriterRevisionsDialog(doc, { viewModel.acceptRevision(it) }, { viewModel.rejectRevision(it) }, { viewModel.acceptAllRevisions() }, { viewModel.rejectAllRevisions() }, { showRevisionsDialog = false })
    if (showMailMergeDialog && doc != null) {
        WriterMailMergeDialog(
            doc = doc,
            sheetDocuments = sheetDocuments,
            viewModel = viewModel,
            onExportMergedPdf = { rows ->
                pendingMergeRows = rows
                val cleanTitle = doc.title.replace(Regex("[^a-zA-Z0-9_-]"), "_")
                mergePdfLauncher.launch("${cleanTitle}_MailMerge.pdf")
            },
            onDismiss = { showMailMergeDialog = false }
        )
    }
    if (showSpecialInsertDialog) WriterInsertSpecialDialog({ viewModel.insertBlockAfterCurrent(it) }, { showSpecialInsertDialog = false })
    if (showCitationsDialog && doc != null) WriterCitationDialog(doc, { a, t, y, p, s -> viewModel.addCitation(a, t, y, p, s) }, { viewModel.insertBibliography() }, { showCitationsDialog = false })
    if (showSecurityPropsDialog && doc != null) WriterPropertiesSecurityDialog(doc, { viewModel.updateProperties(it) }, { viewModel.setPassword(it) }, { viewModel.signDocument(it) }, { showSecurityPropsDialog = false })
    if (showTemplatesCompareDialog) {
        WriterCompareAndTemplatesDialog(
            otherDocs = writerDocuments,
            diffs = state.compareDiff,
            onCompareWith = { viewModel.compareWithDocument(it) },
            onApplyTemplate = { viewModel.applyTemplate(it) },
            onInsertEnvelope = { m, r, s -> viewModel.insertLabelsOrEnvelope(m, r, s) },
            onDismiss = { viewModel.clearComparison(); showTemplatesCompareDialog = false }
        )
    }
    state.proofingReport?.let { report ->
        WriterProofingDialog(
            report = report,
            onApplyFix = { wrong, sug -> viewModel.applySpellingCorrection(wrong, sug) },
            onAddDictionary = { word -> viewModel.addWordToCustomDictionary(word) },
            onDismiss = { viewModel.clearProofingReport() }
        )
    }
}
