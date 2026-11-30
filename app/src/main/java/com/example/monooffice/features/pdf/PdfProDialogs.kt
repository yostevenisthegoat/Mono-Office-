package com.example.monooffice.features.pdf

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.monooffice.core.database.PdfSignatureEntity
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoCodeFont

@Composable
fun PdfSplitExtractDialog(
    totalPages: Int,
    onDismiss: () -> Unit,
    onExportRange: (startOneBased: Int, endOneBased: Int) -> Unit
) {
    val colors = LocalMonoColors.current
    var startStr by remember { mutableStateOf("1") }
    var endStr by remember { mutableStateOf(totalPages.coerceAtLeast(1).toString()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = { Text("Split / Extract Page Range", color = colors.primaryText) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Extract a subset of pages (1 to $totalPages) into a brand-new local PDF file.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startStr,
                        onValueChange = { startStr = it.filter(Char::isDigit); validationError = null },
                        label = { Text("From Page") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endStr,
                        onValueChange = { endStr = it.filter(Char::isDigit); validationError = null },
                        label = { Text("To Page") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                validationError?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = colors.danger)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val s = startStr.toIntOrNull()
                    val e = endStr.toIntOrNull()
                    if (s == null || e == null || s < 1 || e > totalPages || s > e) {
                        validationError = "Enter a valid range between 1 and $totalPages."
                    } else {
                        onExportRange(s, e)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.pdfAccent)
            ) {
                Text("Extract & Save PDF")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun PdfPageOrganizerDialog(
    pageOrder: List<Int>,
    pageRotations: Map<Int, Float>,
    onMoveUp: (Int) -> Unit,
    onMoveDown: (Int) -> Unit,
    onRotatePage: (Int) -> Unit,
    onDeletePage: (Int) -> Unit,
    onJumpToSlot: (Int) -> Unit,
    onResetOrder: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalMonoColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("Organize Pages (${pageOrder.size})", color = colors.primaryText, modifier = Modifier.weight(1f))
                TextButton(onClick = onResetOrder) { Text("Reset") }
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(pageOrder) { slotIdx, origIdx ->
                    val rot = (pageRotations[origIdx] ?: 0f).toInt()
                    Surface(
                        color = colors.secondaryBackground,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onJumpToSlot(slotIdx); onDismiss() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Slot #${slotIdx + 1} • Source Page ${origIdx + 1}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = colors.primaryText
                                )
                                Text(
                                    "Rotation: ${rot}°",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoCodeFont),
                                    color = colors.secondaryText
                                )
                            }
                            IconButton(onClick = { onMoveUp(slotIdx) }, enabled = slotIdx > 0) {
                                Icon(Icons.Outlined.ArrowUpward, "Move up", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onMoveDown(slotIdx) }, enabled = slotIdx < pageOrder.lastIndex) {
                                Icon(Icons.Outlined.ArrowDownward, "Move down", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onRotatePage(origIdx) }) {
                                Icon(Icons.Outlined.RotateRight, "Rotate 90°", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onDeletePage(slotIdx) }, enabled = pageOrder.size > 1) {
                                Icon(Icons.Outlined.Delete, "Remove page", tint = colors.danger, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

@Composable
fun PdfSignaturePadDialog(
    savedSignatures: List<PdfSignatureEntity>,
    onSaveSignature: (name: String, strokes: List<List<Offset>>) -> Unit,
    onStampSignature: (name: String, strokes: List<List<Offset>>) -> Unit,
    onDeleteSavedSignature: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalMonoColors.current
    var sigName by remember { mutableStateOf("My Signature") }
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    val currentStroke = remember { mutableStateListOf<Offset>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Draw, null, tint = colors.pdfAccent)
                Text("Digital Signature Stamp", color = colors.primaryText)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                if (savedSignatures.isNotEmpty()) {
                    Text("SAVED SIGNATURES (TAP TO STAMP)", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itemsIndexed(savedSignatures) { _, saved ->
                            Surface(
                                color = colors.secondaryBackground,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, colors.border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val parsed = PdfProEngine.decodeSignatureStrokes(saved.strokesJson)
                                        if (parsed.isNotEmpty()) {
                                            onStampSignature(saved.name, parsed)
                                        }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(saved.name, style = MaterialTheme.typography.bodySmall, color = colors.primaryText, modifier = Modifier.weight(1f))
                                    Text("Tap to stamp", style = MaterialTheme.typography.labelSmall, color = colors.pdfAccent)
                                    IconButton(onClick = { onDeleteSavedSignature(saved.id) }, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Outlined.Delete, "Delete signature", tint = colors.danger, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = colors.border)
                }

                OutlinedTextField(
                    value = sigName,
                    onValueChange = { sigName = it },
                    label = { Text("Draw New Signature Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .background(Color.White, RoundedCornerShape(8.dp))
                        .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = { off ->
                                        currentStroke.clear()
                                        currentStroke.add(Offset((off.x / size.width).coerceIn(0f, 1f), (off.y / size.height).coerceIn(0f, 1f)))
                                    },
                                    onDrag = { ch, _ ->
                                        ch.consume()
                                        currentStroke.add(Offset((ch.position.x / size.width).coerceIn(0f, 1f), (ch.position.y / size.height).coerceIn(0f, 1f)))
                                    },
                                    onDragEnd = {
                                        if (currentStroke.size >= 2) {
                                            strokes.add(currentStroke.toList())
                                        }
                                        currentStroke.clear()
                                    }
                                )
                            }
                    ) {
                        val drawS: (List<Offset>) -> Unit = { pts ->
                            if (pts.size >= 2) {
                                val path = Path().apply {
                                    moveTo(pts[0].x * size.width, pts[0].y * size.height)
                                    for (i in 1 until pts.size) {
                                        lineTo(pts[i].x * size.width, pts[i].y * size.height)
                                    }
                                }
                                drawPath(
                                    path = path,
                                    color = Color(0xFF12245C),
                                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                        }
                        strokes.forEach(drawS)
                        if (currentStroke.size >= 2) drawS(currentStroke)
                    }
                    if (strokes.isEmpty() && currentStroke.isEmpty()) {
                        Text(
                            "Sign inside this pad",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.Gray,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { strokes.clear(); currentStroke.clear() }) {
                        Text("Clear")
                    }
                    Spacer(Modifier.weight(1f))
                    OutlinedButton(
                        enabled = strokes.isNotEmpty(),
                        onClick = {
                            onSaveSignature(sigName.ifBlank { "Signature" }, strokes.toList())
                            strokes.clear()
                        }
                    ) {
                        Text("Save Only")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = strokes.isNotEmpty(),
                onClick = {
                    val list = strokes.toList()
                    onSaveSignature(sigName.ifBlank { "Signature" }, list)
                    onStampSignature(sigName.ifBlank { "Signature" }, list)
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.pdfAccent)
            ) {
                Text("Save & Stamp Page")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun PdfFormTextDialog(
    onAddText: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalMonoColors.current
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = { Text("Add Form Text Overlay", color = colors.primaryText) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Form Field Value") },
                placeholder = { Text("Approved / Date / Initials...") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                enabled = text.isNotBlank(),
                onClick = { onAddText(text.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = colors.pdfAccent)
            ) {
                Text("Place on Page")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
