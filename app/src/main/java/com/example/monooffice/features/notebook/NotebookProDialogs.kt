package com.example.monooffice.features.notebook

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.example.monooffice.engines.mononote.MonoNotebook

@Composable
fun NotebookSearchDialog(
    notebook: MonoNotebook,
    onJumpToHit: (sectionIndex: Int, pageIndex: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalMonoColors.current
    var query by remember { mutableStateOf("") }
    val hits = remember(notebook, query) { NotebookProHelper.searchNotebook(notebook, query) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Search, null, tint = colors.notebookAccent)
                Text("Search Notebook", color = colors.primaryText)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search pages, tags, checklists...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (query.isNotBlank() && hits.isEmpty()) {
                    Text("No matching pages found.", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(hits) { hit ->
                            Surface(
                                color = colors.secondaryBackground,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, colors.border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onJumpToHit(hit.sectionIndex, hit.pageIndex)
                                        onDismiss()
                                    }
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        "${hit.sectionName} / ${hit.pageTitle}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.primaryText
                                    )
                                    if (hit.snippet.isNotBlank()) {
                                        Text(
                                            hit.snippet,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.secondaryText,
                                            maxLines = 2
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun NotebookTagDialog(
    currentTags: List<String>,
    onToggleTag: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalMonoColors.current
    var customTag by remember { mutableStateOf("") }
    val presets = listOf("Important", "Question", "To-Do", "Idea", "Meeting", "Remember")
    val combined = (presets + currentTags).distinct()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = { Text("Page Tags", color = colors.primaryText) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customTag,
                        onValueChange = { customTag = it },
                        label = { Text("Custom Tag") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        val trimmed = customTag.trim()
                        if (trimmed.isNotEmpty()) {
                            onToggleTag(trimmed)
                            customTag = ""
                        }
                    }) {
                        Icon(Icons.Outlined.Add, "Add tag", tint = colors.notebookAccent)
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    combined.chunked(3).forEach { rowTags ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            rowTags.forEach { tag ->
                                FilterChip(
                                    selected = tag in currentTags,
                                    onClick = { onToggleTag(tag) },
                                    label = { Text(tag, maxLines = 1) }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = colors.notebookAccent)
            ) {
                Text("Done")
            }
        }
    )
}
