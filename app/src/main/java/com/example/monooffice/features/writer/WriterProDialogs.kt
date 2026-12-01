package com.example.monooffice.features.writer

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoTagChip
import com.example.monooffice.core.media.MonoBitmapUtils
import com.example.monooffice.core.model.DocumentMetadata
import com.example.monooffice.engines.monodoc.DocBlock
import com.example.monooffice.engines.monodoc.MailMergeEngine
import com.example.monooffice.engines.monodoc.MonoDocDocument
import com.example.monooffice.engines.monodoc.RevisionStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun WriterImageBlock(
    block: DocBlock,
    readOnly: Boolean,
    paperSubtle: Color,
    onUpdateImage: (caption: String, widthPercent: Float) -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalMonoColors.current
    var editOpen by remember { mutableStateOf(false) }
    val bitmap by produceState<Bitmap?>(initialValue = null, block.imagePath) {
        value = withContext(Dispatchers.IO) {
            block.imagePath?.let { MonoBitmapUtils.decodeSampledBitmap(it, 1024, 1024) }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val loadedBitmap = bitmap
        if (loadedBitmap != null) {
            Image(
                bitmap = loadedBitmap.asImageBitmap(),
                contentDescription = block.imageCaption.ifBlank { "Document image" },
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth(block.imageWidthPercent.coerceIn(0.3f, 1.0f))
                    .clip(RoundedCornerShape(6.dp))
                    .border(1.dp, paperSubtle.copy(alpha = 0.25f), RoundedCornerShape(6.dp))
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .height(100.dp)
                    .border(1.dp, paperSubtle.copy(alpha = 0.4f), RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text("Image file missing locally", style = MaterialTheme.typography.labelSmall, color = paperSubtle)
            }
        }
        if (block.imageCaption.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = block.imageCaption,
                style = MaterialTheme.typography.labelSmall,
                color = paperSubtle,
                textAlign = TextAlign.Center
            )
        }
        if (!readOnly) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { editOpen = true }) {
                    Icon(Icons.Outlined.Edit, null, modifier = Modifier.size(14.dp))
                    Text(" Caption & Size", style = MaterialTheme.typography.labelSmall)
                }
                TextButton(onClick = onDelete) {
                    Icon(Icons.Outlined.Delete, null, modifier = Modifier.size(14.dp), tint = colors.danger)
                    Text(" Remove", style = MaterialTheme.typography.labelSmall, color = colors.danger)
                }
            }
        }
    }

    if (editOpen) {
        var cap by remember { mutableStateOf(block.imageCaption) }
        var widthPct by remember { mutableFloatStateOf(block.imageWidthPercent) }
        AlertDialog(
            onDismissRequest = { editOpen = false },
            title = { Text("Image Settings") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = cap,
                        onValueChange = { cap = it },
                        label = { Text("Caption") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Width: ${(widthPct * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = widthPct,
                        onValueChange = { widthPct = it },
                        valueRange = 0.35f..1.0f
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateImage(cap, widthPct)
                    editOpen = false
                }) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { editOpen = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun WriterWatermarkDialog(
    currentWatermark: String,
    onApply: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(currentWatermark) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Document Watermark") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Watermark text (leave empty to clear)") },
                    placeholder = { Text("CONFIDENTIAL / DRAFT") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("CONFIDENTIAL", "DRAFT", "INTERNAL").forEach { preset ->
                        FilterChip(
                            selected = text == preset,
                            onClick = { text = preset },
                            label = { Text(preset) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onApply(text)
                onDismiss()
            }) { Text("Apply") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun WriterFootnoteDialog(
    doc: MonoDocDocument,
    onAdd: (String, Boolean) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalMonoColors.current
    var text by remember { mutableStateOf("") }
    var isEndnote by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Footnotes & Endnotes (${doc.footnotes.size})") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Note text") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isEndnote, onCheckedChange = { isEndnote = it })
                    Text("Place as Endnote", style = MaterialTheme.typography.bodySmall)
                }
                if (doc.footnotes.isNotEmpty()) {
                    HorizontalDivider()
                    doc.footnotes.sortedBy { it.number }.forEach { fn ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "[${fn.number}] ${if (fn.isEndnote) "Endnote" else "Footnote"}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.accent
                                )
                                Text(fn.text, style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { onDelete(fn.id) }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Delete note", tint = colors.danger)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (text.isNotBlank()) {
                    onAdd(text, isEndnote)
                    text = ""
                }
            }) { Text("Insert Note") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun WriterRevisionsDialog(
    doc: MonoDocDocument,
    onAccept: (String) -> Unit,
    onReject: (String) -> Unit,
    onAcceptAll: () -> Unit,
    onRejectAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalMonoColors.current
    val pendingCount = doc.revisions.count { it.status == RevisionStatus.PENDING }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Track Changes ($pendingCount pending)") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (doc.revisions.isEmpty()) {
                    Text(
                        "No tracked revisions yet. Turn on Track Changes in the Review tab before editing paragraphs.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                } else {
                    if (pendingCount > 0) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = false, onClick = onAcceptAll, label = { Text("Accept All") })
                            FilterChip(selected = false, onClick = onRejectAll, label = { Text("Reject All") })
                        }
                    }
                    doc.revisions.reversed().forEach { rev ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = colors.secondaryBackground,
                            border = BorderStroke(1.dp, colors.border)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MonoTagChip(
                                        label = rev.status.name,
                                        accent = when (rev.status) {
                                            RevisionStatus.PENDING -> colors.warning
                                            RevisionStatus.ACCEPTED -> colors.success
                                            RevisionStatus.REJECTED -> colors.danger
                                        }
                                    )
                                    if (rev.status == RevisionStatus.PENDING) {
                                        Row {
                                            IconButton(onClick = { onAccept(rev.id) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                                Icon(Icons.Outlined.Check, contentDescription = "Accept", tint = colors.success, modifier = Modifier.size(18.dp))
                                            }
                                            IconButton(onClick = { onReject(rev.id) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                                Icon(Icons.Outlined.Close, contentDescription = "Reject", tint = colors.danger, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                                if (rev.originalText.isNotBlank()) {
                                    Text("Before: ${rev.originalText.take(90)}", style = MaterialTheme.typography.labelSmall, color = colors.danger)
                                }
                                Text("After: ${rev.proposedText.take(90)}", style = MaterialTheme.typography.bodySmall, color = colors.primaryText)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun WriterMailMergeDialog(
    doc: MonoDocDocument,
    sheetDocuments: List<DocumentMetadata>,
    viewModel: WriterViewModel,
    onExportMergedPdf: (List<Map<String, String>>) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalMonoColors.current
    val fields = remember(doc) { MailMergeEngine.extractMergeFields(doc) }
    var useCsv by remember { mutableStateOf(sheetDocuments.isEmpty()) }
    var csvInput by remember { mutableStateOf("Name,Email,Organization\nAlex Rivera,alex@example.com,Mono Labs\nSam Lee,sam@example.com,Open Studio") }
    var selectedSheetId by remember(sheetDocuments) { mutableStateOf(sheetDocuments.firstOrNull()?.id) }
    var rows by remember { mutableStateOf<List<Map<String, String>>>(emptyList()) }

    LaunchedEffect(useCsv, csvInput, selectedSheetId) {
        rows = if (useCsv) {
            MailMergeEngine.rowsFromCsv(csvInput)
        } else {
            selectedSheetId?.let { viewModel.loadSheetMergeRows(it) }.orEmpty()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Mail Merge to PDF") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Placeholders in document: ${if (fields.isEmpty()) "None (use {{Name}}, {{Email}}, etc.)" else fields.joinToString { "{{$it}}" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.secondaryText
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !useCsv,
                        onClick = { useCsv = false },
                        label = { Text("MonoSheet (${sheetDocuments.size})") }
                    )
                    FilterChip(
                        selected = useCsv,
                        onClick = { useCsv = true },
                        label = { Text("CSV Table") }
                    )
                }
                if (useCsv) {
                    OutlinedTextField(
                        value = csvInput,
                        onValueChange = { csvInput = it },
                        label = { Text("CSV Data (Row 1 = Headers)") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else if (sheetDocuments.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        sheetDocuments.forEach { sheetMeta ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (selectedSheetId == sheetMeta.id) colors.accentSubtle else Color.Transparent)
                                    .clickable { selectedSheetId = sheetMeta.id }
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(sheetMeta.title, style = MaterialTheme.typography.bodySmall)
                                if (selectedSheetId == sheetMeta.id) {
                                    Text("Selected", style = MaterialTheme.typography.labelSmall, color = colors.accent)
                                }
                            }
                        }
                    }
                } else {
                    Text("No MonoSheet files found. Switch to CSV Table or create a MonoSheet first.", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                }
                HorizontalDivider()
                Text("Records ready: ${rows.size}", style = MaterialTheme.typography.labelMedium, color = colors.primaryText)
                rows.firstOrNull()?.let { first ->
                    val previewDoc = MailMergeEngine.mergeDocument(doc, first)
                    val firstLine = previewDoc.blocks.firstOrNull { it.text.isNotBlank() }?.text.orEmpty()
                    Text(
                        "Preview #1: ${firstLine.take(120)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = rows.isNotEmpty(),
                onClick = {
                    onExportMergedPdf(rows)
                    onDismiss()
                }
            ) { Text("Merge & Export PDF") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
