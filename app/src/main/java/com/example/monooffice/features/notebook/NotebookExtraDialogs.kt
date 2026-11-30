package com.example.monooffice.features.notebook

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.example.monooffice.core.designsystem.MonoCodeFont
import com.example.monooffice.engines.mononote.MonoNotePage
import com.example.monooffice.engines.mononote.MonoNoteSection
import com.example.monooffice.engines.mononote.NotePageTemplate
import com.example.monooffice.engines.mononote.NotePageVersion

@Composable
fun NotebookMathSolverDialog(
    onInsertResult: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var expr by remember { mutableStateOf("sqrt(144) + 5 * 3") }
    val result = remember(expr) { NotebookProHelper.solveMathLine(expr) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Note Math Solver") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = expr, onValueChange = { expr = it }, label = { Text("Equation (+,-,*,/,^,sqrt,sin,cos)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text(
                    text = if (result != null) "= ${"%.6f".format(result).trimEnd('0').trimEnd('.')}" else "Enter valid math expression",
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoCodeFont, fontWeight = FontWeight.Bold)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (result != null) {
                    val fmt = "%.6f".format(result).trimEnd('0').trimEnd('.')
                    onInsertResult("$expr = $fmt")
                    onDismiss()
                }
            }) { Text("Insert Into Note") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun NotebookSectionManageDialog(
    section: MonoNoteSection,
    onUpdateSectionMeta: (name: String, group: String) -> Unit,
    onToggleSectionPassword: (String) -> Unit,
    onRestoreDeletedPage: (MonoNotePage) -> Unit,
    onDismiss: () -> Unit
) {
    var secName by remember { mutableStateOf(section.name) }
    var secGroup by remember { mutableStateOf(section.sectionGroup) }
    var pwd by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Section Settings & Recycle Bin") },
        text = {
            Column(modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = secName, onValueChange = { secName = it }, label = { Text("Section Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = secGroup, onValueChange = { secGroup = it }, label = { Text("Section Group (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                TextButton(onClick = { onUpdateSectionMeta(secName, secGroup) }) { Text("Save Name & Group") }
                HorizontalDivider()
                OutlinedTextField(value = pwd, onValueChange = { pwd = it }, label = { Text("Section Lock Password (blank=unlock/clear)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                TextButton(onClick = { onToggleSectionPassword(pwd) }) {
                    Text(if (section.passwordHash == null) "Lock Section" else "Update / Remove Section Lock")
                }
                HorizontalDivider()
                Text("Deleted Pages Recycle Bin (${section.deletedPages.size})", style = MaterialTheme.typography.labelLarge)
                if (section.deletedPages.isEmpty()) Text("Recycle bin is empty.", style = MaterialTheme.typography.bodySmall)
                else section.deletedPages.forEach { dp ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(dp.title.ifBlank { "Untitled" }, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        TextButton(onClick = { onRestoreDeletedPage(dp) }) { Text("Restore") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun NotebookPageStyleAndToolsDialog(
    page: MonoNotePage,
    onApplyTemplate: (NotePageTemplate) -> Unit,
    onSetPageColor: (String?) -> Unit,
    onTranslateTerms: (String) -> Unit,
    onSaveWebClip: (String) -> Unit,
    onAddTable: () -> Unit,
    onDismiss: () -> Unit
) {
    var clipSource by remember { mutableStateOf(page.webClipSource.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Templates, Paper & Note Tools") },
        text = {
            Column(modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Page Templates", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    NotePageTemplate.entries.forEach { t ->
                        FilterChip(selected = false, onClick = { onApplyTemplate(t); onDismiss() }, label = { Text(t.label) })
                    }
                }
                Text("Page Color", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(null to "Theme", "#FFFDF7" to "Ivory", "#FEF3C7" to "Cream", "#EFF6FF" to "Ice Blue", "#ECFDF5" to "Mint", "#18181B" to "Charcoal").forEach { (hex, label) ->
                        FilterChip(selected = page.pageColorHex == hex, onClick = { onSetPageColor(hex) }, label = { Text(label) })
                    }
                }
                HorizontalDivider()
                Text("Insert Structured Content", style = MaterialTheme.typography.labelMedium)
                TextButton(onClick = { onAddTable(); onDismiss() }) { Text("+ Insert Editable Note Table") }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = clipSource, onValueChange = { clipSource = it }, label = { Text("Web Clip Source / Ref") }, singleLine = true, modifier = Modifier.weight(1f))
                    TextButton(onClick = { onSaveWebClip(clipSource) }) { Text("Attach") }
                }
                HorizontalDivider()
                Text("Offline Glossary Annotator", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("ES" to "Spanish", "FR" to "French", "DE" to "German").forEach { (code, name) ->
                        FilterChip(selected = false, onClick = { onTranslateTerms(code); onDismiss() }, label = { Text("Annotate $name") })
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}

@Composable
fun NotebookCommentsAndHistoryDialog(
    page: MonoNotePage,
    onAddComment: (String) -> Unit,
    onSaveSnapshot: (String) -> Unit,
    onRestoreSnapshot: (NotePageVersion) -> Unit,
    onDismiss: () -> Unit
) {
    var commentText by remember { mutableStateOf("") }
    var snapLabel by remember { mutableStateOf("Revision ${page.versions.size + 1}") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Comments & Page Versions") },
        text = {
            Column(modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Page Comments (${page.comments.size})", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = commentText, onValueChange = { commentText = it }, label = { Text("Add comment") }, singleLine = true, modifier = Modifier.weight(1f))
                    TextButton(onClick = { if (commentText.isNotBlank()) { onAddComment(commentText); commentText = "" } }) { Text("Add") }
                }
                page.comments.forEach { c -> Text("• $c", style = MaterialTheme.typography.bodySmall) }
                HorizontalDivider()
                Text("Version Snapshots (${page.versions.size})", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = snapLabel, onValueChange = { snapLabel = it }, label = { Text("Snapshot label") }, singleLine = true, modifier = Modifier.weight(1f))
                    TextButton(onClick = { onSaveSnapshot(snapLabel) }) { Text("Save") }
                }
                page.versions.reversed().forEach { v ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${v.label}: ${v.title}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        TextButton(onClick = { onRestoreSnapshot(v); onDismiss() }) { Text("Restore") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
