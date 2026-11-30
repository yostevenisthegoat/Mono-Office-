package com.example.monooffice.features.suite

import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.monooffice.core.database.PublisherDocData
import com.example.monooffice.core.database.PublisherFrame
import com.example.monooffice.core.database.SuiteRepository
import com.example.monooffice.core.database.SuiteWorkspaceEntity
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoSurfaceCard
import com.example.monooffice.core.designsystem.MonoTagChip
import kotlinx.coroutines.launch
import java.util.UUID

private val PUB_TEMPLATES = listOf("Newsletter", "Flyer", "Brochure", "Card")
private val PUB_ACCENTS = listOf("#6B8AFF", "#45B884", "#E39B4B", "#E06C75", "#171717")

@Composable
fun PublisherScreen(
    suiteRepository: SuiteRepository,
    onNavigateBack: () -> Unit
) {
    val colors = LocalMonoColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val adapter = remember { suiteRepository.moshi.adapter(PublisherDocData::class.java) }
    val workspaces by suiteRepository.observeWorkspaces("PUBLISHER").collectAsStateWithLifecycle(initialValue = emptyList())

    BackHandler(onBack = onNavigateBack)

    var selectedWsId by remember { mutableStateOf<String?>(null) }
    var activePage by remember { mutableIntStateOf(1) }
    var editingFrame by remember { mutableStateOf<PublisherFrame?>(null) }
    var showFrameDialog by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(workspaces) {
        if (workspaces.isEmpty()) {
            val starter = PublisherDocData(
                template = "Newsletter",
                subtitle = "Local Print Edition • Issue 01",
                frames = listOf(
                    PublisherFrame(heading = "Headline Banner", body = "Tap any frame to customize print copy, layout width, and accent stripe.", spanFullWidth = true),
                    PublisherFrame(heading = "Feature Column", body = "Exports directly to a vector-crisp local PDF page with zero cloud rendering.", accentHex = "#45B884", spanFullWidth = false)
                )
            )
            suiteRepository.upsertWorkspace(
                SuiteWorkspaceEntity(
                    id = UUID.randomUUID().toString(),
                    appType = "PUBLISHER",
                    title = "Monthly Newsletter",
                    updatedAt = System.currentTimeMillis(),
                    payloadJson = adapter.toJson(starter)
                )
            )
        } else if (selectedWsId == null || workspaces.none { it.id == selectedWsId }) {
            selectedWsId = workspaces.first().id
        }
    }

    val currentWs = workspaces.find { it.id == selectedWsId }
    val pubDoc = remember(currentWs) {
        currentWs?.let { runCatching { adapter.fromJson(it.payloadJson) }.getOrNull() } ?: PublisherDocData()
    }

    fun savePub(newData: PublisherDocData) {
        val ws = currentWs ?: return
        scope.launch {
            suiteRepository.upsertWorkspace(ws.copy(updatedAt = System.currentTimeMillis(), payloadJson = adapter.toJson(newData)))
        }
    }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null && currentWs != null) {
            val ok = runCatching {
                val doc = PdfDocument()
                val titlePaint = Paint().apply { color = android.graphics.Color.BLACK; textSize = 24f; isFakeBoldText = true; isAntiAlias = true }
                val subPaint = Paint().apply { color = android.graphics.Color.DKGRAY; textSize = 12f; isAntiAlias = true }
                val headPaint = Paint().apply { color = android.graphics.Color.BLACK; textSize = 15f; isFakeBoldText = true; isAntiAlias = true }
                val bodyPaint = Paint().apply { color = android.graphics.Color.DKGRAY; textSize = 12f; isAntiAlias = true }
                val barPaint = Paint().apply { style = Paint.Style.FILL }

                val pages = pubDoc.pageCount.coerceAtLeast(1)
                for (pNum in 1..pages) {
                    val pageInfo = PdfDocument.PageInfo.Builder(595, 842, pNum).create()
                    val page = doc.startPage(pageInfo)
                    val c = page.canvas
                    c.drawColor(android.graphics.Color.WHITE)

                    var y = 56f
                    c.drawText(currentWs.title, 40f, y, titlePaint)
                    y += 20f
                    c.drawText("${pubDoc.template.uppercase()} • Page $pNum/$pages • ${pubDoc.subtitle}", 40f, y, subPaint)
                    y += 24f

                    pubDoc.frames.filter { it.pageNumber == pNum }.forEach { f ->
                        if (y > 780f) return@forEach
                        barPaint.color = runCatching { android.graphics.Color.parseColor(f.accentHex) }.getOrDefault(android.graphics.Color.BLUE)
                        c.drawRect(40f, y, 44f, y + 48f, barPaint)
                        c.drawText(f.heading, 54f, y + 16f, headPaint)
                        var bodyY = y + 34f
                        f.body.chunked(72).take(4).forEach { line ->
                            c.drawText(line, 54f, bodyY, bodyPaint)
                            bodyY += 15f
                        }
                        y = bodyY + 18f
                    }
                    doc.finishPage(page)
                }
                context.contentResolver.openOutputStream(uri)?.use { out -> doc.writeTo(out) }
                doc.close()
                true
            }.getOrDefault(false)
            statusNotice = if (ok) "Exported ${pubDoc.pageCount.coerceAtLeast(1)}-page publication PDF." else "PDF export failed."
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            SuiteTopBar(
                title = "Mono Publisher",
                subtitle = "${pubDoc.template} • ${pubDoc.frames.size} frame(s)",
                onNavigateBack = onNavigateBack,
                backTestTag = "publisher_back_button"
            ) {
                IconButton(onClick = { exportPdfLauncher.launch("${currentWs?.title ?: "Publication"}.pdf") }) {
                    Icon(Icons.Outlined.Download, contentDescription = "Export PDF", tint = colors.primaryText)
                }
            }

            WorkspaceSelectorStrip(
                workspaces = workspaces,
                selectedId = currentWs?.id,
                newLabel = "New Publication",
                onSelect = { selectedWsId = it.id },
                onCreate = { name ->
                    val id = UUID.randomUUID().toString()
                    scope.launch {
                        suiteRepository.upsertWorkspace(
                            SuiteWorkspaceEntity(id, "PUBLISHER", name, System.currentTimeMillis(), adapter.toJson(PublisherDocData()))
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
                PUB_TEMPLATES.forEach { tpl ->
                    FilterChip(
                        selected = pubDoc.template == tpl,
                        onClick = { savePub(pubDoc.copy(template = tpl)) },
                        label = { Text(tpl) }
                    )
                }
                for (p in 1..pubDoc.pageCount.coerceAtLeast(1)) {
                    FilterChip(
                        selected = activePage == p,
                        onClick = { activePage = p },
                        label = { Text("Pg $p") }
                    )
                }
                TextButton(onClick = {
                    val nextTotal = pubDoc.pageCount.coerceAtLeast(1) + 1
                    savePub(pubDoc.copy(pageCount = nextTotal))
                    activePage = nextTotal
                }) { Text("+ Page") }
            }

            if (statusNotice != null) {
                Text(statusNotice!!, style = MaterialTheme.typography.labelSmall, color = colors.accent, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
            }

            // Print Page Preview
            LazyColumn(
                modifier = Modifier.weight(1f).padding(horizontal = 14.dp),
                contentPadding = PaddingValues(top = 8.dp, bottom = 84.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, colors.borderStrong),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = currentWs?.title ?: "Publication",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFF171717)
                            )
                            Text(
                                text = "${pubDoc.template.uppercase()} • Page $activePage/${pubDoc.pageCount.coerceAtLeast(1)} • ${pubDoc.subtitle.ifBlank { "Offline Print Sheet" }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF666666)
                            )
                            pubDoc.frames.filter { it.pageNumber == activePage }.forEach { frame ->
                                val stripe = parseHexColorSafe(frame.accentHex, colors.accent)
                                Surface(
                                    onClick = { editingFrame = frame; showFrameDialog = true },
                                    color = Color(0xFFF7F7F7),
                                    shape = RoundedCornerShape(4.dp),
                                    border = BorderStroke(1.dp, Color(0xFFDDDDDD)),
                                    modifier = Modifier.fillMaxWidth(if (frame.spanFullWidth) 1f else 0.72f)
                                ) {
                                    Row(modifier = Modifier.fillMaxWidth()) {
                                        Box(modifier = Modifier.size(width = 5.dp, height = 74.dp).background(stripe))
                                        Column(modifier = Modifier.weight(1f).padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(frame.heading, style = MaterialTheme.typography.titleSmall, color = Color(0xFF171717))
                                                MonoTagChip(label = if (frame.spanFullWidth) "FULL" else "COL", accent = stripe)
                                            }
                                            Text(frame.body, style = MaterialTheme.typography.bodySmall, color = Color(0xFF444444))
                                        }
                                        IconButton(onClick = {
                                            savePub(pubDoc.copy(frames = pubDoc.frames.filterNot { it.id == frame.id }))
                                        }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete frame", tint = Color(0xFF777777))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { editingFrame = null; showFrameDialog = true },
            containerColor = colors.accent,
            contentColor = colors.onAccent,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("publisher_add_fab")
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "Add layout frame")
        }
    }

    if (showFrameDialog) {
        var heading by remember { mutableStateOf(editingFrame?.heading ?: "") }
        var body by remember { mutableStateOf(editingFrame?.body ?: "") }
        var accentHex by remember { mutableStateOf(editingFrame?.accentHex ?: PUB_ACCENTS.first()) }
        var fullWidth by remember { mutableStateOf(editingFrame?.spanFullWidth ?: true) }
        var framePage by remember { mutableIntStateOf(editingFrame?.pageNumber ?: activePage) }

        AlertDialog(
            onDismissRequest = { showFrameDialog = false },
            title = { Text(if (editingFrame == null) "New Page Frame" else "Edit Page Frame") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()).imePadding(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = heading, onValueChange = { heading = it }, label = { Text("Frame heading") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Frame copy") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = fullWidth, onCheckedChange = { fullWidth = it })
                        Text("Full page width")
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (p in 1..pubDoc.pageCount.coerceAtLeast(1)) {
                            FilterChip(selected = framePage == p, onClick = { framePage = p }, label = { Text("Page $p") })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PUB_ACCENTS.forEach { hex ->
                            Surface(
                                onClick = { accentHex = hex },
                                shape = CircleShape,
                                color = parseHexColorSafe(hex, colors.accent),
                                border = if (accentHex == hex) BorderStroke(2.dp, colors.primaryText) else null,
                                modifier = Modifier.size(28.dp)
                            ) {}
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (heading.isNotBlank()) {
                            val frame = PublisherFrame(
                                id = editingFrame?.id ?: UUID.randomUUID().toString(),
                                heading = heading.trim(),
                                body = body.trim(),
                                accentHex = accentHex,
                                spanFullWidth = fullWidth,
                                pageNumber = framePage
                            )
                            val updated = if (editingFrame == null) pubDoc.frames + frame else pubDoc.frames.map { if (it.id == frame.id) frame else it }
                            savePub(pubDoc.copy(frames = updated))
                            showFrameDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showFrameDialog = false }) { Text("Cancel") } }
        )
    }
}
