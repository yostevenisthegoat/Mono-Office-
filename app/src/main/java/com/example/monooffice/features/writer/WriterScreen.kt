package com.example.monooffice.features.writer

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.automirrored.outlined.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.outlined.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Comment
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.FormatAlignJustify
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatClear
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.HorizontalRule
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertPageBreak
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoBodyFont
import com.example.monooffice.core.designsystem.MonoCodeFont
import com.example.monooffice.core.designsystem.MonoCollapsibleRibbon
import com.example.monooffice.core.designsystem.MonoDisplayFont
import com.example.monooffice.core.designsystem.MonoSerifFont
import com.example.monooffice.core.designsystem.MonoSurfaceCard
import com.example.monooffice.core.designsystem.MonoTagChip
import com.example.monooffice.core.designsystem.MonoToolbarToggle
import com.example.monooffice.engines.monodoc.DocAlignment
import com.example.monooffice.engines.monodoc.DocBlock
import com.example.monooffice.engines.monodoc.DocBlockKind
import com.example.monooffice.engines.monodoc.DocFontFamily
import com.example.monooffice.engines.monodoc.ListStyleType
import com.example.monooffice.engines.monodoc.PageMargins
import com.example.monooffice.engines.monodoc.PageOrientation
import com.example.monooffice.engines.monodoc.PageSizePreset
import com.example.monooffice.engines.monodoc.ParagraphStyleType
import com.example.monooffice.engines.monodoc.RevisionStatus
import com.example.monooffice.engines.monodoc.TextSpanRun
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
    var pendingMergeRows by remember { mutableStateOf<List<Map<String, String>>>(emptyList()) }
    var pendingExportFormat by remember { mutableStateOf("pdf") }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        if (uri != null) {
            viewModel.exportToUri(context, uri, pendingExportFormat)
        }
    }

    val mergePdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null && pendingMergeRows.isNotEmpty()) {
            viewModel.exportMailMergePdf(context, uri, pendingMergeRows)
        }
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.insertImageFromUri(context, uri)
        }
    }

    val handleExit: () -> Unit = {
        viewModel.saveNow()
        onNavigateBack()
    }
    BackHandler(onBack = handleExit)

    val doc = state.doc

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .imePadding()
    ) {
        // Top Toolbar
        Surface(
            color = colors.secondaryBackground,
            border = BorderStroke(1.dp, colors.border)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = handleExit, modifier = Modifier.testTag("writer_back_button")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = colors.primaryText)
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { showTitleDialog = true }
                        .padding(horizontal = 4.dp)
                ) {
                    Text(
                        text = doc?.title ?: "Loading...",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.primaryText,
                        maxLines = 1
                    )
                    Text(
                        text = state.saveStatus.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.saveStatus == WriterSaveStatus.RECOVERED) colors.warning else colors.secondaryText
                    )
                }

                IconButton(
                    onClick = { viewModel.undo() },
                    enabled = state.canUndo,
                    modifier = Modifier.testTag("writer_undo_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.Undo,
                        contentDescription = "Undo",
                        tint = if (state.canUndo) colors.primaryText else colors.disabledText
                    )
                }
                IconButton(
                    onClick = { viewModel.redo() },
                    enabled = state.canRedo,
                    modifier = Modifier.testTag("writer_redo_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.Redo,
                        contentDescription = "Redo",
                        tint = if (state.canRedo) colors.primaryText else colors.disabledText
                    )
                }
                IconButton(onClick = { viewModel.toggleFindBar() }, modifier = Modifier.testTag("writer_find_button")) {
                    Icon(Icons.Outlined.Search, contentDescription = "Find & Replace", tint = colors.primaryText)
                }
                IconButton(onClick = { viewModel.saveNow() }, modifier = Modifier.testTag("writer_save_button")) {
                    Icon(Icons.Outlined.Save, contentDescription = "Save now", tint = colors.accent)
                }

                Box {
                    IconButton(onClick = { exportMenuOpen = true }, modifier = Modifier.testTag("writer_export_button")) {
                        Icon(Icons.Outlined.FileDownload, contentDescription = "Export document", tint = colors.primaryText)
                    }
                    DropdownMenu(expanded = exportMenuOpen, onDismissRequest = { exportMenuOpen = false }) {
                        val titleBase = (doc?.title ?: "Document").replace(Regex("[^a-zA-Z0-9_-]"), "_")
                        DropdownMenuItem(
                            text = { Text("Export as PDF (.pdf)") },
                            onClick = {
                                exportMenuOpen = false
                                pendingExportFormat = "pdf"
                                exportLauncher.launch("$titleBase.pdf")
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Export as OpenDocument (.odt)") },
                            onClick = {
                                exportMenuOpen = false
                                pendingExportFormat = "odt"
                                exportLauncher.launch("$titleBase.odt")
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Export as Markdown (.md)") },
                            onClick = {
                                exportMenuOpen = false
                                pendingExportFormat = "md"
                                exportLauncher.launch("$titleBase.md")
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Export as Plain Text (.txt)") },
                            onClick = {
                                exportMenuOpen = false
                                pendingExportFormat = "txt"
                                exportLauncher.launch("$titleBase.txt")
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Export Native (.modoc)") },
                            onClick = {
                                exportMenuOpen = false
                                pendingExportFormat = "modoc"
                                exportLauncher.launch("$titleBase.modoc")
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Share PDF Locally") },
                            leadingIcon = { Icon(Icons.Outlined.Share, null) },
                            onClick = {
                                exportMenuOpen = false
                                val file = viewModel.prepareSharePdfFile()
                                if (file != null) {
                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/pdf"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Share PDF"))
                                }
                            }
                        )
                    }
                }

                Box {
                    IconButton(onClick = { moreMenuOpen = true }) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "More options", tint = colors.primaryText)
                    }
                    DropdownMenu(expanded = moreMenuOpen, onDismissRequest = { moreMenuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Save Version Snapshot") },
                            leadingIcon = { Icon(Icons.Outlined.History, null) },
                            onClick = {
                                moreMenuOpen = false
                                val stamp = SimpleDateFormat("MMM d HH:mm", Locale.getDefault()).format(Date())
                                viewModel.saveNow(versionLabel = "Snapshot $stamp")
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Version History (${versions.size})") },
                            onClick = {
                                moreMenuOpen = false
                                showVersionDialog = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (doc?.readOnly == true) "Disable Read-Only" else "Enable Read-Only") },
                            leadingIcon = { Icon(if (doc?.readOnly == true) Icons.Outlined.LockOpen else Icons.Outlined.Lock, null) },
                            onClick = {
                                moreMenuOpen = false
                                viewModel.toggleReadOnly()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Rename Document") },
                            onClick = {
                                moreMenuOpen = false
                                showTitleDialog = true
                            }
                        )
                    }
                }
            }
        }

        if (state.bannerMessage != null) {
            MonoSurfaceCard(
                elevated = true,
                borderColor = colors.accent.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(state.bannerMessage!!, style = MaterialTheme.typography.bodySmall, color = colors.primaryText, modifier = Modifier.weight(1f))
                    IconButton(onClick = { viewModel.dismissBanner() }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Outlined.Close, contentDescription = "Dismiss", tint = colors.secondaryText, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Find & Replace Bar
        if (state.showFindBar) {
            Surface(
                color = colors.elevatedSurface,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = state.findQuery,
                            onValueChange = { viewModel.updateFindQuery(it) },
                            placeholder = { Text("Find...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = state.replaceQuery,
                            onValueChange = { viewModel.updateReplaceQuery(it) },
                            placeholder = { Text("Replace...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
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

        // Formatting Ribbon (hidden in Focus Mode)
        if (!state.focusMode && doc != null) {
            WriterRibbon(
                state = state,
                viewModel = viewModel,
                onOpenHeaderFooter = { showHeaderFooterDialog = true },
                onInsertImage = {
                    imagePickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onOpenFootnotes = { showFootnoteDialog = true },
                onOpenWatermark = { showWatermarkDialog = true },
                onOpenMailMerge = { showMailMergeDialog = true },
                onOpenRevisions = { showRevisionsDialog = true },
                onAddComment = { showCommentDialog = true },
                onViewComments = { showCommentsSheet = true }
            )
        }

        // Document Canvas
        if (doc != null) {
            val isDarkPaper = doc.pageSettings.pageColorHex.equals("#1A1A1A", ignoreCase = true)
            val paperBg = when (doc.pageSettings.pageColorHex.uppercase()) {
                "#FDF8EE" -> Color(0xFFFDF8EE)
                "#1A1A1A" -> Color(0xFF1A1A1A)
                else -> Color(0xFFFFFFFF)
            }
            val paperFg = if (isDarkPaper) Color(0xFFF5F5F5) else Color(0xFF171717)
            val paperSubtle = if (isDarkPaper) Color(0xFFA0A0A0) else Color(0xFF666666)
            val maxPageWidthDp = when {
                !state.printLayout -> 820.dp
                doc.pageSettings.orientation == PageOrientation.LANDSCAPE -> 840.dp
                else -> 640.dp
            } * state.zoom

            val marginDp = (doc.pageSettings.margins.marginPt * 0.48f).dp

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(colors.background)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 16.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Surface(
                    modifier = Modifier
                        .widthIn(max = maxPageWidthDp)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(if (state.printLayout) 4.dp else 8.dp),
                    color = paperBg,
                    border = BorderStroke(1.dp, colors.border)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = marginDp, vertical = marginDp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (doc.watermarkText.isNotBlank()) {
                            Text(
                                text = "WATERMARK: ${doc.watermarkText.uppercase()}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = paperSubtle.copy(alpha = 0.55f),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (doc.headerText.isNotBlank() && state.printLayout) {
                            Text(
                                text = doc.headerText,
                                style = MaterialTheme.typography.labelSmall,
                                color = paperSubtle,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.End
                            )
                            HorizontalDivider(color = paperSubtle.copy(alpha = 0.2f))
                        }

                        var numCounter = 1
                        doc.blocks.forEach { block ->
                            val listIndex = if (block.kind == DocBlockKind.PARAGRAPH && block.listStyle == ListStyleType.NUMBERED) {
                                numCounter++
                            } else {
                                if (block.kind == DocBlockKind.PARAGRAPH && block.listStyle == ListStyleType.NONE) numCounter = 1
                                0
                            }
                            when (block.kind) {
                                DocBlockKind.PARAGRAPH -> {
                                    EditableParagraphBlock(
                                        block = block,
                                        listNumber = listIndex,
                                        isFocused = state.activeBlockId == block.id,
                                        readOnly = doc.readOnly,
                                        paperFg = paperFg,
                                        paperSubtle = paperSubtle,
                                        accentColor = colors.accent,
                                        zoom = state.zoom,
                                        onFocus = { sel -> viewModel.setFocusedBlock(block.id, sel) },
                                        onChange = { text, sel -> viewModel.onParagraphTextChanged(block.id, text, sel) },
                                        onInsertNext = { viewModel.insertBlockAfterCurrent(DocBlock(listStyle = block.listStyle)) }
                                    )
                                }
                                DocBlockKind.TABLE -> {
                                    EditableTableBlock(
                                        block = block,
                                        readOnly = doc.readOnly,
                                        paperFg = paperFg,
                                        borderColor = paperSubtle.copy(alpha = 0.4f),
                                        accentColor = colors.accent,
                                        onCellEdit = { r, c, v -> viewModel.updateTableCell(block.id, r, c, v) },
                                        onDelete = { viewModel.deleteBlock(block.id) }
                                    )
                                }
                                DocBlockKind.IMAGE -> {
                                    WriterImageBlock(
                                        block = block,
                                        readOnly = doc.readOnly,
                                        paperSubtle = paperSubtle,
                                        onUpdateImage = { cap, w -> viewModel.updateImageBlock(block.id, cap, w) },
                                        onDelete = { viewModel.deleteBlock(block.id) }
                                    )
                                }
                                DocBlockKind.DIVIDER -> {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        HorizontalDivider(
                                            modifier = Modifier.weight(1f).padding(vertical = 8.dp),
                                            color = paperSubtle.copy(alpha = 0.45f)
                                        )
                                        if (!doc.readOnly) {
                                            IconButton(onClick = { viewModel.deleteBlock(block.id) }, modifier = Modifier.size(24.dp)) {
                                                Icon(Icons.Outlined.Delete, contentDescription = "Remove divider", tint = paperSubtle, modifier = Modifier.size(14.dp))
                                            }
                                        }
                                    }
                                }
                                DocBlockKind.PAGE_BREAK -> {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 10.dp)
                                            .border(1.dp, paperSubtle.copy(alpha = 0.35f), RoundedCornerShape(4.dp))
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("PAGE BREAK", style = MaterialTheme.typography.labelSmall, color = paperSubtle)
                                        if (!doc.readOnly) {
                                            IconButton(onClick = { viewModel.deleteBlock(block.id) }, modifier = Modifier.size(22.dp)) {
                                                Icon(Icons.Outlined.Close, contentDescription = "Remove page break", tint = paperSubtle, modifier = Modifier.size(14.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (!doc.readOnly) {
                            TextButton(
                                onClick = { viewModel.insertBlockAfterCurrent(DocBlock()) },
                                modifier = Modifier.testTag("writer_add_paragraph")
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add Paragraph", color = colors.accent)
                            }
                        }

                        if (doc.footnotes.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            HorizontalDivider(color = paperSubtle.copy(alpha = 0.25f))
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                doc.footnotes.sortedBy { it.number }.forEach { fn ->
                                    Text(
                                        text = "[${fn.number}] ${if (fn.isEndnote) "(Endnote) " else ""}${fn.text}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = paperSubtle
                                    )
                                }
                            }
                        }

                        if (state.printLayout && (doc.footerText.isNotBlank() || doc.showPageNumbers)) {
                            Spacer(Modifier.height(16.dp))
                            HorizontalDivider(color = paperSubtle.copy(alpha = 0.2f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(doc.footerText, style = MaterialTheme.typography.labelSmall, color = paperSubtle)
                                if (doc.showPageNumbers) {
                                    Text("Page 1 of ${state.stats.estimatedPages}", style = MaterialTheme.typography.labelSmall, color = paperSubtle)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Status Bar
        Surface(
            color = colors.secondaryBackground,
            border = BorderStroke(1.dp, colors.border)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${state.stats.words} words • ${state.stats.characters} chars • ${state.stats.estimatedPages} pg",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoCodeFont),
                    color = colors.secondaryText
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (doc?.readOnly == true) {
                        MonoTagChip(label = "READ ONLY", accent = colors.warning)
                    }
                    Text(
                        text = if (state.focusMode) "Exit Focus" else "${(state.zoom * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.accent,
                        modifier = Modifier.clickable {
                            if (state.focusMode) viewModel.setFocusMode(false)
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
            text = {
                OutlinedTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.updateTitle(newTitle)
                    showTitleDialog = false
                }) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { showTitleDialog = false }) { Text("Cancel") } }
        )
    }

    if (showVersionDialog) {
        AlertDialog(
            onDismissRequest = { showVersionDialog = false },
            title = { Text("Local Version History") },
            text = {
                if (versions.isEmpty()) {
                    Text("No saved snapshots yet. Use More → Save Version Snapshot to create a local restore point.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        versions.forEach { v ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(v.label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                TextButton(onClick = {
                                    showVersionDialog = false
                                    viewModel.restoreVersion(v)
                                }) { Text("Restore") }
                            }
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = showNums, onCheckedChange = { showNums = it })
                        Text("Show page numbers")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.updateHeaderFooter(hText, fText, showNums)
                    showHeaderFooterDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showHeaderFooterDialog = false }) { Text("Cancel") } }
        )
    }

    if (showCommentDialog) {
        var commentText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCommentDialog = false },
            title = { Text("Add Review Comment") },
            text = {
                OutlinedTextField(
                    value = commentText,
                    onValueChange = { commentText = it },
                    label = { Text("Comment") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.addComment(commentText)
                    showCommentDialog = false
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showCommentDialog = false }) { Text("Cancel") } }
        )
    }

    if (showCommentsSheet && doc != null) {
        AlertDialog(
            onDismissRequest = { showCommentsSheet = false },
            title = { Text("Comments (${doc.comments.size})") },
            text = {
                if (doc.comments.isEmpty()) {
                    Text("No comments yet.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        doc.comments.forEach { c ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(c.text, style = MaterialTheme.typography.bodySmall)
                                    Text(if (c.resolved) "Resolved" else "Open", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                                }
                                TextButton(onClick = { viewModel.resolveComment(c.id) }) {
                                    Text(if (c.resolved) "Reopen" else "Resolve")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCommentsSheet = false }) { Text("Close") } }
        )
    }

    if (showWatermarkDialog && doc != null) {
        WriterWatermarkDialog(
            currentWatermark = doc.watermarkText,
            onApply = { viewModel.updateWatermark(it) },
            onDismiss = { showWatermarkDialog = false }
        )
    }

    if (showFootnoteDialog && doc != null) {
        WriterFootnoteDialog(
            doc = doc,
            onAdd = { text, endnote -> viewModel.addFootnote(text, endnote) },
            onDelete = { viewModel.deleteFootnote(it) },
            onDismiss = { showFootnoteDialog = false }
        )
    }

    if (showRevisionsDialog && doc != null) {
        WriterRevisionsDialog(
            doc = doc,
            onAccept = { viewModel.acceptRevision(it) },
            onReject = { viewModel.rejectRevision(it) },
            onAcceptAll = { viewModel.acceptAllRevisions() },
            onRejectAll = { viewModel.rejectAllRevisions() },
            onDismiss = { showRevisionsDialog = false }
        )
    }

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
}

@Composable
private fun WriterRibbon(
    state: WriterUiState,
    viewModel: WriterViewModel,
    onOpenHeaderFooter: () -> Unit,
    onInsertImage: () -> Unit,
    onOpenFootnotes: () -> Unit,
    onOpenWatermark: () -> Unit,
    onOpenMailMerge: () -> Unit,
    onOpenRevisions: () -> Unit,
    onAddComment: () -> Unit,
    onViewComments: () -> Unit
) {
    val colors = LocalMonoColors.current
    val doc = state.doc ?: return
    val activeBlock = doc.blocks.firstOrNull { it.id == state.activeBlockId }

    MonoCollapsibleRibbon(
        tabs = WriterRibbonTab.entries,
        activeTab = state.activeTab,
        tabLabel = { it.label },
        accentColor = colors.accent,
        expanded = state.ribbonExpanded,
        onToggleExpanded = { viewModel.toggleRibbonExpanded() },
        onSelectTab = { viewModel.selectTab(it) }
    ) { tab ->
        when (tab) {
                WriterRibbonTab.HOME -> {
                    MonoToolbarToggle(
                        icon = Icons.Outlined.FormatBold,
                        label = "Bold",
                        selected = state.activeFormat.bold,
                        testTag = "writer_bold_toggle",
                        onClick = {
                            val target = !state.activeFormat.bold
                            viewModel.toggleInlineFormat({ it.copy(bold = target) }, { it.copy(bold = target) })
                        }
                    )
                    MonoToolbarToggle(
                        icon = Icons.Outlined.FormatItalic,
                        label = "Italic",
                        selected = state.activeFormat.italic,
                        testTag = "writer_italic_toggle",
                        onClick = {
                            val target = !state.activeFormat.italic
                            viewModel.toggleInlineFormat({ it.copy(italic = target) }, { it.copy(italic = target) })
                        }
                    )
                    MonoToolbarToggle(
                        icon = Icons.Outlined.FormatUnderlined,
                        label = "Underline",
                        selected = state.activeFormat.underline,
                        onClick = {
                            val target = !state.activeFormat.underline
                            viewModel.toggleInlineFormat({ it.copy(underline = target) }, { it.copy(underline = target) })
                        }
                    )
                    MonoToolbarToggle(
                        icon = Icons.Outlined.FormatStrikethrough,
                        label = "Strikethrough",
                        selected = state.activeFormat.strikethrough,
                        onClick = {
                            val target = !state.activeFormat.strikethrough
                            viewModel.toggleInlineFormat({ it.copy(strikethrough = target) }, { it.copy(strikethrough = target) })
                        }
                    )

                    // Font selector cycle
                    FilterChip(
                        selected = false,
                        onClick = {
                            val list = DocFontFamily.entries
                            val next = list[(list.indexOf(state.activeFormat.fontFamily) + 1) % list.size]
                            viewModel.toggleInlineFormat({ it.copy(fontFamily = next) }, { it.copy(fontFamily = next) })
                        },
                        label = { Text(state.activeFormat.fontFamily.label.substringBefore(' ')) }
                    )

                    // Size cycle
                    FilterChip(
                        selected = false,
                        onClick = {
                            val sizes = listOf(12f, 15f, 18f, 22f, 26f)
                            val curIdx = sizes.indexOfFirst { it >= state.activeFormat.fontSizeSp }
                            val next = sizes[(curIdx + 1) % sizes.size]
                            viewModel.toggleInlineFormat({ it.copy(fontSizeSp = next) }, { it.copy(fontSizeSp = next) })
                        },
                        label = { Text("${state.activeFormat.fontSizeSp.toInt()}pt") }
                    )

                    // Text color cycle
                    FilterChip(
                        selected = state.activeFormat.textColorHex != null,
                        onClick = {
                            val palette = listOf(null, "#2D55E5", "#1E8458", "#B36816", "#B83A44")
                            val next = palette[(palette.indexOf(state.activeFormat.textColorHex) + 1) % palette.size]
                            viewModel.toggleInlineFormat({ it.copy(textColorHex = next) }, { it.copy(textColorHex = next) })
                        },
                        label = { Text("Color") }
                    )

                    // Highlight cycle
                    FilterChip(
                        selected = state.activeFormat.highlightHex != null,
                        onClick = {
                            val hl = listOf(null, "#FEF08A", "#BBF7D0", "#BFDBFE")
                            val next = hl[(hl.indexOf(state.activeFormat.highlightHex) + 1) % hl.size]
                            viewModel.toggleInlineFormat({ it.copy(highlightHex = next) }, { it.copy(highlightHex = next) })
                        },
                        label = { Text("Highlight") }
                    )

                    // Heading style cycle
                    FilterChip(
                        selected = activeBlock?.styleType != ParagraphStyleType.BODY,
                        onClick = {
                            val list = ParagraphStyleType.entries
                            val cur = activeBlock?.styleType ?: ParagraphStyleType.BODY
                            val next = list[(list.indexOf(cur) + 1) % list.size]
                            viewModel.updateActiveParagraph { it.copy(styleType = next) }
                        },
                        label = { Text(activeBlock?.styleType?.label ?: "Normal") }
                    )

                    MonoToolbarToggle(
                        icon = Icons.AutoMirrored.Outlined.FormatAlignLeft,
                        label = "Align Left",
                        selected = activeBlock?.alignment == DocAlignment.LEFT,
                        onClick = { viewModel.updateActiveParagraph { it.copy(alignment = DocAlignment.LEFT) } }
                    )
                    MonoToolbarToggle(
                        icon = Icons.Outlined.FormatAlignCenter,
                        label = "Align Center",
                        selected = activeBlock?.alignment == DocAlignment.CENTER,
                        onClick = { viewModel.updateActiveParagraph { it.copy(alignment = DocAlignment.CENTER) } }
                    )
                    MonoToolbarToggle(
                        icon = Icons.AutoMirrored.Outlined.FormatAlignRight,
                        label = "Align Right",
                        selected = activeBlock?.alignment == DocAlignment.RIGHT,
                        onClick = { viewModel.updateActiveParagraph { it.copy(alignment = DocAlignment.RIGHT) } }
                    )
                    MonoToolbarToggle(
                        icon = Icons.Outlined.FormatAlignJustify,
                        label = "Justify",
                        selected = activeBlock?.alignment == DocAlignment.JUSTIFY,
                        onClick = { viewModel.updateActiveParagraph { it.copy(alignment = DocAlignment.JUSTIFY) } }
                    )
                    MonoToolbarToggle(
                        icon = Icons.AutoMirrored.Outlined.FormatListBulleted,
                        label = "Bulleted list",
                        selected = activeBlock?.listStyle == ListStyleType.BULLET,
                        onClick = {
                            val next = if (activeBlock?.listStyle == ListStyleType.BULLET) ListStyleType.NONE else ListStyleType.BULLET
                            viewModel.updateActiveParagraph { it.copy(listStyle = next) }
                        }
                    )
                    MonoToolbarToggle(
                        icon = Icons.Outlined.FormatListNumbered,
                        label = "Numbered list",
                        selected = activeBlock?.listStyle == ListStyleType.NUMBERED,
                        onClick = {
                            val next = if (activeBlock?.listStyle == ListStyleType.NUMBERED) ListStyleType.NONE else ListStyleType.NUMBERED
                            viewModel.updateActiveParagraph { it.copy(listStyle = next) }
                        }
                    )
                    MonoToolbarToggle(
                        icon = Icons.AutoMirrored.Outlined.FormatIndentIncrease,
                        label = "Increase indent",
                        selected = false,
                        onClick = { viewModel.updateActiveParagraph { it.copy(indentLevel = (it.indentLevel + 1).coerceAtMost(4)) } }
                    )
                    MonoToolbarToggle(
                        icon = Icons.AutoMirrored.Outlined.FormatIndentDecrease,
                        label = "Decrease indent",
                        selected = false,
                        onClick = { viewModel.updateActiveParagraph { it.copy(indentLevel = (it.indentLevel - 1).coerceAtLeast(0)) } }
                    )
                    MonoToolbarToggle(
                        icon = Icons.Outlined.FormatClear,
                        label = "Clear formatting",
                        selected = false,
                        onClick = { viewModel.clearFormatting() }
                    )
                }

                WriterRibbonTab.INSERT -> {
                    FilterChip(
                        selected = false,
                        onClick = onInsertImage,
                        leadingIcon = { Icon(Icons.Outlined.Image, null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Image") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            viewModel.insertBlockAfterCurrent(
                                DocBlock(
                                    kind = DocBlockKind.TABLE,
                                    tableRows = listOf(
                                        listOf("Header 1", "Header 2", "Header 3"),
                                        listOf("Cell 1", "Cell 2", "Cell 3"),
                                        listOf("Cell 4", "Cell 5", "Cell 6")
                                    )
                                )
                            )
                        },
                        leadingIcon = { Icon(Icons.Outlined.TableChart, null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Table 3×3") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = onOpenFootnotes,
                        label = { Text("Footnote (${doc.footnotes.size})") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.insertTableOfContents() },
                        label = { Text("Auto TOC") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = onOpenMailMerge,
                        label = { Text("Mail Merge") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.insertBlockAfterCurrent(DocBlock(kind = DocBlockKind.DIVIDER)) },
                        leadingIcon = { Icon(Icons.Outlined.HorizontalRule, null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Divider") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.insertBlockAfterCurrent(DocBlock(kind = DocBlockKind.PAGE_BREAK)) },
                        leadingIcon = { Icon(Icons.Outlined.InsertPageBreak, null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Page Break") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = onOpenHeaderFooter,
                        label = { Text("Header / Footer") }
                    )
                }

                WriterRibbonTab.LAYOUT -> {
                    FilterChip(
                        selected = false,
                        onClick = {
                            val list = PageSizePreset.entries
                            val next = list[(list.indexOf(doc.pageSettings.size) + 1) % list.size]
                            viewModel.updatePageSize(next)
                        },
                        label = { Text(doc.pageSettings.size.name) }
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            val next = if (doc.pageSettings.orientation == PageOrientation.PORTRAIT) {
                                PageOrientation.LANDSCAPE
                            } else PageOrientation.PORTRAIT
                            viewModel.updateOrientation(next)
                        },
                        label = { Text(doc.pageSettings.orientation.label) }
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            val list = PageMargins.entries
                            val next = list[(list.indexOf(doc.pageSettings.margins) + 1) % list.size]
                            viewModel.updateMargins(next)
                        },
                        label = { Text("Margins: ${doc.pageSettings.margins.name}") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            val pages = listOf("#FFFFFF", "#FDF8EE", "#1A1A1A")
                            val next = pages[(pages.indexOf(doc.pageSettings.pageColorHex) + 1) % pages.size]
                            viewModel.updatePageColor(next)
                        },
                        label = { Text("Page Tone") }
                    )
                    FilterChip(
                        selected = doc.watermarkText.isNotBlank(),
                        onClick = onOpenWatermark,
                        label = { Text(if (doc.watermarkText.isNotBlank()) "Watermark: ${doc.watermarkText}" else "Watermark") }
                    )
                }

                WriterRibbonTab.REVIEW -> {
                    val pendingRevs = doc.revisions.count { it.status == RevisionStatus.PENDING }
                    FilterChip(
                        selected = doc.trackChangesEnabled,
                        onClick = { viewModel.toggleTrackChanges() },
                        label = { Text(if (doc.trackChangesEnabled) "Track: ON" else "Track Changes") }
                    )
                    FilterChip(
                        selected = pendingRevs > 0,
                        onClick = onOpenRevisions,
                        label = { Text("Revisions ($pendingRevs)") }
                    )
                    FilterChip(
                        selected = doc.readOnly,
                        onClick = { viewModel.toggleReadOnly() },
                        label = { Text(if (doc.readOnly) "Read-Only: ON" else "Read-Only") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = onAddComment,
                        leadingIcon = { Icon(Icons.Outlined.Comment, null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Add Comment") }
                    )
                    FilterChip(
                        selected = doc.comments.isNotEmpty(),
                        onClick = onViewComments,
                        label = { Text("Comments (${doc.comments.size})") }
                    )
                }

                WriterRibbonTab.VIEW -> {
                    FilterChip(
                        selected = state.printLayout,
                        onClick = { viewModel.setPrintLayout(true) },
                        label = { Text("Print Layout") }
                    )
                    FilterChip(
                        selected = !state.printLayout,
                        onClick = { viewModel.setPrintLayout(false) },
                        label = { Text("Flow View") }
                    )
                    FilterChip(
                        selected = state.focusMode,
                        onClick = { viewModel.setFocusMode(!state.focusMode) },
                        label = { Text("Focus Mode") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.setZoom(state.zoom - 0.15f) },
                        label = { Text("Zoom -") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.setZoom(state.zoom + 0.15f) },
                        label = { Text("Zoom +") }
                    )
                }
            }
        }
}

@Composable
private fun EditableParagraphBlock(
    block: DocBlock,
    listNumber: Int,
    isFocused: Boolean,
    readOnly: Boolean,
    paperFg: Color,
    paperSubtle: Color,
    accentColor: Color,
    zoom: Float,
    onFocus: (TextRange) -> Unit,
    onChange: (String, TextRange) -> Unit,
    onInsertNext: () -> Unit
) {
    var tfv by remember(block.id) { mutableStateOf(TextFieldValue(block.text)) }
    LaunchedEffect(block.text) {
        if (tfv.text != block.text) {
            tfv = tfv.copy(
                text = block.text,
                selection = TextRange(
                    tfv.selection.start.coerceIn(0, block.text.length),
                    tfv.selection.end.coerceIn(0, block.text.length)
                )
            )
        }
    }

    val baseFontFamily = when (block.styleType) {
        ParagraphStyleType.CODE -> MonoCodeFont
        ParagraphStyleType.HEADING_1, ParagraphStyleType.HEADING_2 -> MonoDisplayFont
        else -> MonoBodyFont
    }
    val baseStyle = TextStyle(
        fontFamily = baseFontFamily,
        fontSize = (block.styleType.defaultSizeSp * zoom).sp,
        fontWeight = if (block.styleType.isBoldDefault) FontWeight.Bold else FontWeight.Normal,
        fontStyle = if (block.styleType == ParagraphStyleType.QUOTE) FontStyle.Italic else FontStyle.Normal,
        color = paperFg,
        lineHeight = (block.styleType.defaultSizeSp * block.lineSpacing * zoom).sp,
        textAlign = when (block.alignment) {
            DocAlignment.LEFT -> TextAlign.Start
            DocAlignment.CENTER -> TextAlign.Center
            DocAlignment.RIGHT -> TextAlign.End
            DocAlignment.JUSTIFY -> TextAlign.Justify
        }
    )

    val visualTransformation = remember(block.runs, zoom) {
        SpanRunsVisualTransformation(block.runs, zoom)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = (block.indentLevel * 18).dp)
            .then(
                if (block.styleType == ParagraphStyleType.QUOTE) {
                    Modifier
                        .border(1.dp, paperSubtle.copy(alpha = 0.25f), RoundedCornerShape(4.dp))
                        .padding(8.dp)
                } else if (block.styleType == ParagraphStyleType.CODE) {
                    Modifier
                        .background(paperSubtle.copy(alpha = 0.1f), RoundedCornerShape(4.dp))
                        .padding(8.dp)
                } else Modifier
            ),
        verticalAlignment = Alignment.Top
    ) {
        if (block.listStyle != ListStyleType.NONE) {
            Text(
                text = if (block.listStyle == ListStyleType.BULLET) "•  " else "$listNumber.  ",
                style = baseStyle,
                color = paperFg
            )
        }

        Box(modifier = Modifier.weight(1f)) {
            if (tfv.text.isEmpty() && isFocused) {
                Text(
                    text = "Start writing...",
                    style = baseStyle,
                    color = paperSubtle.copy(alpha = 0.6f)
                )
            }
            BasicTextField(
                value = tfv,
                onValueChange = { updated ->
                    tfv = updated
                    onChange(updated.text, updated.selection)
                },
                readOnly = readOnly,
                textStyle = baseStyle,
                cursorBrush = SolidColor(accentColor),
                visualTransformation = visualTransformation,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("writer_paragraph_${block.id}")
                    .onFocusChanged { focusState ->
                        if (focusState.isFocused) {
                            onFocus(tfv.selection)
                        }
                    }
            )
        }
    }
}

private class SpanRunsVisualTransformation(
    private val runs: List<TextSpanRun>,
    private val zoom: Float
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val annotated = buildAnnotatedString {
            append(text.text)
            for (r in runs) {
                val s = r.start.coerceIn(0, text.length)
                val e = r.end.coerceIn(s, text.length)
                if (e <= s) continue
                val decorations = buildList {
                    if (r.underline) add(TextDecoration.Underline)
                    if (r.strikethrough) add(TextDecoration.LineThrough)
                }
                val ff = when (r.fontFamily) {
                    DocFontFamily.INTER -> MonoBodyFont
                    DocFontFamily.PLUS_JAKARTA -> MonoDisplayFont
                    DocFontFamily.MERRIWEATHER -> MonoSerifFont
                    DocFontFamily.JETBRAINS_MONO -> MonoCodeFont
                }
                addStyle(
                    SpanStyle(
                        fontWeight = if (r.bold) FontWeight.Bold else null,
                        fontStyle = if (r.italic) FontStyle.Italic else null,
                        textDecoration = if (decorations.isNotEmpty()) TextDecoration.combine(decorations) else null,
                        fontFamily = ff,
                        fontSize = (r.fontSizeSp * zoom).sp,
                        color = r.textColorHex?.let { parseHexColor(it) } ?: Color.Unspecified,
                        background = r.highlightHex?.let { parseHexColor(it) } ?: Color.Unspecified,
                        baselineShift = when {
                            r.superscript -> BaselineShift.Superscript
                            r.subscript -> BaselineShift.Subscript
                            else -> null
                        }
                    ),
                    start = s,
                    end = e
                )
            }
        }
        return TransformedText(annotated, OffsetMapping.Identity)
    }
}

@Composable
private fun EditableTableBlock(
    block: DocBlock,
    readOnly: Boolean,
    paperFg: Color,
    borderColor: Color,
    accentColor: Color,
    onCellEdit: (Int, Int, String) -> Unit,
    onDelete: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        block.tableRows.forEachIndexed { rIdx, row ->
            Row(modifier = Modifier.fillMaxWidth()) {
                row.forEachIndexed { cIdx, cellText ->
                    val isHeader = rIdx == 0 && block.tableHasHeader
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .border(0.8.dp, borderColor)
                            .background(if (isHeader) borderColor.copy(alpha = 0.16f) else Color.Transparent)
                            .padding(6.dp)
                    ) {
                        BasicTextField(
                            value = cellText,
                            onValueChange = { onCellEdit(rIdx, cIdx, it) },
                            readOnly = readOnly,
                            textStyle = TextStyle(
                                color = paperFg,
                                fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 13.sp
                            ),
                            cursorBrush = SolidColor(accentColor),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
        if (!readOnly) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDelete) { Text("Remove Table", style = MaterialTheme.typography.labelSmall) }
            }
        }
    }
}

private fun parseHexColor(hex: String): Color {
    return runCatching {
        Color(android.graphics.Color.parseColor(hex))
    }.getOrDefault(Color.Unspecified)
}
