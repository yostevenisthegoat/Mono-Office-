package com.example.monooffice.features.writer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.model.DocumentMetadata
import com.example.monooffice.core.proof.MonoProofingEngine
import com.example.monooffice.core.proof.ProofingReport
import com.example.monooffice.engines.monodoc.DocBlock
import com.example.monooffice.engines.monodoc.DocBlockKind
import com.example.monooffice.engines.monodoc.DocProperties
import com.example.monooffice.engines.monodoc.DocumentDiffEntry
import com.example.monooffice.engines.monodoc.MonoDocDocument

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WriterInsertSpecialDialog(
    onInsertBlock: (DocBlock) -> Unit,
    onDismiss: () -> Unit
) {
    var mode by remember { mutableStateOf("SYMBOL") }
    var textInput by remember { mutableStateOf("") }
    var urlInput by remember { mutableStateOf("https://") }
    val symbols = listOf("©", "®", "™", "§", "¶", "•", "→", "⇒", "≈", "≠", "≤", "≥", "∑", "∏", "√", "∞", "π", "Δ", "Ω", "€", "£", "¥", "°", "±")
    val icons = listOf("★", "✓", "⚠", "⚑", "⚙", "☎", "✉", "✎", "✂", "⚓", "⚡", "☀")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Insert Special Element") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("SYMBOL", "EQUATION", "WORDART", "TEXTBOX", "HYPERLINK", "SHAPE", "DIAGRAM", "CHART").forEach { m ->
                        FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m) })
                    }
                }
                when (mode) {
                    "SYMBOL" -> {
                        Text("Tap a Symbol or Icon to insert:", style = MaterialTheme.typography.labelSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            (symbols + icons).forEach { sym ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        onInsertBlock(DocBlock(text = sym))
                                        onDismiss()
                                    },
                                    label = { Text(sym) }
                                )
                            }
                        }
                    }
                    "HYPERLINK" -> {
                        OutlinedTextField(value = textInput, onValueChange = { textInput = it }, label = { Text("Display label") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = urlInput, onValueChange = { urlInput = it }, label = { Text("URL / Anchor") }, modifier = Modifier.fillMaxWidth())
                    }
                    else -> {
                        OutlinedTextField(
                            value = textInput,
                            onValueChange = { textInput = it },
                            label = { Text("Content / Title") },
                            placeholder = { Text(if (mode == "EQUATION") "e.g. E = mc² or ∫ x dx" else "Enter text...") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (mode != "SYMBOL") {
                TextButton(onClick = {
                    val blk = when (mode) {
                        "EQUATION" -> DocBlock(kind = DocBlockKind.EQUATION, text = textInput.ifBlank { "a² + b² = c²" })
                        "WORDART" -> DocBlock(kind = DocBlockKind.WORDART, text = textInput.ifBlank { "MonoOffice" })
                        "TEXTBOX" -> DocBlock(kind = DocBlockKind.TEXT_BOX, text = textInput.ifBlank { "Callout Note" })
                        "HYPERLINK" -> DocBlock(kind = DocBlockKind.HYPERLINK, text = textInput.ifBlank { urlInput }, hyperlinkUrl = urlInput)
                        "SHAPE" -> DocBlock(kind = DocBlockKind.SHAPE, text = textInput.ifBlank { "Process Box" }, shapeKind = "ROUNDED_RECT")
                        "DIAGRAM" -> DocBlock(kind = DocBlockKind.DIAGRAM, text = textInput.ifBlank { "Step 1 → Step 2 → Step 3" })
                        "CHART" -> DocBlock(kind = DocBlockKind.CHART, text = textInput.ifBlank { "Data Overview" }, chartLabels = listOf("Q1", "Q2", "Q3", "Q4"), chartValues = listOf(35f, 62f, 48f, 84f))
                        else -> DocBlock(text = textInput)
                    }
                    onInsertBlock(blk)
                    onDismiss()
                }) { Text("Insert") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WriterProofingDialog(
    report: ProofingReport,
    onApplyFix: (String, String) -> Unit,
    onAddDictionary: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalMonoColors.current
    var thesaurusQuery by remember { mutableStateOf("") }
    val synonyms = remember(thesaurusQuery) { MonoProofingEngine.synonymsFor(thesaurusQuery) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Spelling, Grammar & Thesaurus") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Checked ${report.wordCount} word(s): ${report.spellingIssues.size} spelling, ${report.grammarIssues.size} grammar.", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                if (report.spellingIssues.isNotEmpty()) {
                    Text("SPELLING", style = MaterialTheme.typography.labelSmall, color = colors.accent)
                    report.spellingIssues.take(10).forEach { issue ->
                        Surface(shape = RoundedCornerShape(6.dp), color = colors.secondaryBackground, border = BorderStroke(1.dp, colors.border)) {
                            Column(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(issue.word, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = colors.danger)
                                    TextButton(onClick = { onAddDictionary(issue.word) }) { Text("Add to Dict") }
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    issue.suggestions.forEach { sug ->
                                        FilterChip(selected = false, onClick = { onApplyFix(issue.word, sug) }, label = { Text(sug) })
                                    }
                                }
                            }
                        }
                    }
                }
                if (report.grammarIssues.isNotEmpty()) {
                    Text("GRAMMAR", style = MaterialTheme.typography.labelSmall, color = colors.warning)
                    report.grammarIssues.forEach { g ->
                        Text("• ${g.message} (${g.excerpt})", style = MaterialTheme.typography.bodySmall)
                    }
                }
                HorizontalDivider()
                Text("OFFLINE THESAURUS", style = MaterialTheme.typography.labelSmall, color = colors.accent)
                OutlinedTextField(value = thesaurusQuery, onValueChange = { thesaurusQuery = it }, label = { Text("Lookup synonyms (e.g. good, fast, plan)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (synonyms.isNotEmpty()) {
                    Text("Synonyms: ${synonyms.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = colors.primaryText)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun WriterCitationDialog(
    doc: MonoDocDocument,
    onAddCitation: (String, String, String, String, String) -> Unit,
    onInsertBib: () -> Unit,
    onDismiss: () -> Unit
) {
    var author by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("2025") }
    var publisher by remember { mutableStateOf("") }
    var style by remember { mutableStateOf("APA") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Citations & Bibliography (${doc.citations.size})") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("APA", "MLA", "CHICAGO").forEach { s ->
                        FilterChip(selected = style == s, onClick = { style = s }, label = { Text(s) })
                    }
                }
                OutlinedTextField(value = author, onValueChange = { author = it }, label = { Text("Author") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Source Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = year, onValueChange = { year = it }, label = { Text("Year") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = publisher, onValueChange = { publisher = it }, label = { Text("Publisher") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = { onInsertBib(); onDismiss() }) { Text("Insert Bib") }
                TextButton(onClick = {
                    if (title.isNotBlank()) {
                        onAddCitation(author, title, year, publisher, style)
                        author = ""; title = ""; publisher = ""
                    }
                }) { Text("Add Source") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun WriterPropertiesSecurityDialog(
    doc: MonoDocDocument,
    onSaveProperties: (DocProperties) -> Unit,
    onSetPassword: (String?) -> Unit,
    onSignDocument: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var author by remember { mutableStateOf(doc.properties.author) }
    var subject by remember { mutableStateOf(doc.properties.subject) }
    var keywords by remember { mutableStateOf(doc.properties.keywords) }
    var passwordInput by remember { mutableStateOf("") }
    var signerInput by remember { mutableStateOf(doc.properties.author) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Properties, Password & Signature") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = author, onValueChange = { author = it }, label = { Text("Author") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = keywords, onValueChange = { keywords = it }, label = { Text("Keywords") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                HorizontalDivider()
                OutlinedTextField(value = passwordInput, onValueChange = { passwordInput = it }, label = { Text(if (doc.passwordHash != null) "New password (blank removes)" else "Set local lock password") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                TextButton(onClick = { onSetPassword(passwordInput.ifBlank { null }) }) {
                    Text(if (doc.passwordHash != null) "Update / Remove Lock" else "Lock Document")
                }
                HorizontalDivider()
                OutlinedTextField(value = signerInput, onValueChange = { signerInput = it }, label = { Text("Digital signature signer") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                TextButton(onClick = { onSignDocument(signerInput) }) { Text("Apply SHA-256 Digital Signature") }
                doc.digitalSignatureSeal?.let { seal ->
                    Text(seal, style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSaveProperties(doc.properties.copy(author = author, subject = subject, keywords = keywords))
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun WriterCompareAndTemplatesDialog(
    otherDocs: List<DocumentMetadata>,
    diffs: List<DocumentDiffEntry>,
    onCompareWith: (String) -> Unit,
    onApplyTemplate: (String) -> Unit,
    onInsertEnvelope: (String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalMonoColors.current
    var tab by remember { mutableStateOf("TEMPLATES") }
    var recipient by remember { mutableStateOf("Recipient Name\n123 Local Street\nCity, 10001") }
    var sender by remember { mutableStateOf("MonoOffice Author\nLocal Studio") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Templates, Envelopes & Compare") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("TEMPLATES", "ENVELOPES", "COMPARE").forEach { t ->
                        FilterChip(selected = tab == t, onClick = { tab = t }, label = { Text(t) })
                    }
                }
                when (tab) {
                    "TEMPLATES" -> {
                        listOf("Business Report", "Modern Resume", "Formal Letter", "Structured Outline").forEach { tpl ->
                            TextButton(onClick = { onApplyTemplate(tpl); onDismiss() }) {
                                Text("Apply $tpl Template")
                            }
                        }
                    }
                    "ENVELOPES" -> {
                        OutlinedTextField(value = sender, onValueChange = { sender = it }, label = { Text("Sender") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = recipient, onValueChange = { recipient = it }, label = { Text("Recipient") }, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { onInsertEnvelope("ENVELOPE", recipient, sender); onDismiss() }) { Text("Insert Envelope") }
                            TextButton(onClick = { onInsertEnvelope("LABELS", recipient, sender); onDismiss() }) { Text("Insert Labels") }
                        }
                    }
                    else -> {
                        if (otherDocs.isEmpty()) {
                            Text("Create another MonoDocs file to compare.", style = MaterialTheme.typography.bodySmall)
                        } else {
                            otherDocs.forEach { d ->
                                TextButton(onClick = { onCompareWith(d.id) }) { Text("Compare with: ${d.title}") }
                            }
                        }
                        diffs.forEach { diff ->
                            val c = when (diff.changeType) {
                                "ADDED" -> colors.success
                                "REMOVED" -> colors.danger
                                "MODIFIED" -> colors.warning
                                else -> colors.secondaryText
                            }
                            Text("[${diff.changeType}] ¶${diff.lineIndex}: ${diff.otherText.ifBlank { diff.baseText }.take(90)}", style = MaterialTheme.typography.labelSmall, color = c)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
