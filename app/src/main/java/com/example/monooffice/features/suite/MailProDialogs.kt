package com.example.monooffice.features.suite

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import com.example.monooffice.core.database.MailRuleEntity
import com.example.monooffice.core.database.MailSignatureEntity
import com.example.monooffice.core.designsystem.LocalMonoColors
import java.util.UUID

@Composable
fun MailRulesDialog(
    rules: List<MailRuleEntity>,
    onUpsertRule: (MailRuleEntity) -> Unit,
    onDeleteRule: (String) -> Unit,
    onRunRulesNow: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalMonoColors.current
    var name by remember { mutableStateOf("") }
    var matchField by remember { mutableStateOf("SUBJECT") }
    var matchValue by remember { mutableStateOf("") }
    var actionType by remember { mutableStateOf("MOVE_FOLDER") }
    var targetFolder by remember { mutableStateOf("ARCHIVE") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("Inbox Rules", color = colors.primaryText, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = onRunRulesNow, enabled = rules.any { it.enabled }) {
                    Text("Run Now")
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                if (rules.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 160.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(rules, key = { it.id }) { r ->
                            Surface(
                                color = colors.secondaryBackground,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, colors.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Switch(
                                        checked = r.enabled,
                                        onCheckedChange = { onUpsertRule(r.copy(enabled = it)) }
                                    )
                                    Column(modifier = Modifier.weight(1f).padding(horizontal = 6.dp)) {
                                        Text(r.name, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = colors.primaryText)
                                        Text(
                                            "If ${r.matchField} contains '${r.matchValue}' -> ${r.actionType}" +
                                                if (r.actionType == "MOVE_FOLDER") " (${r.targetFolder})" else "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.secondaryText
                                        )
                                    }
                                    IconButton(onClick = { onDeleteRule(r.id) }) {
                                        Icon(Icons.Outlined.Delete, "Delete rule", tint = colors.danger, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = colors.border)
                }

                Text("NEW RULE", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Rule Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("FROM", "SUBJECT", "BODY").forEach { f ->
                        FilterChip(selected = matchField == f, onClick = { matchField = f }, label = { Text(f) })
                    }
                }
                OutlinedTextField(value = matchValue, onValueChange = { matchValue = it }, label = { Text("Contains Text") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("MOVE_FOLDER" to "Move", "STAR" to "Star", "MARK_READ" to "Mark Read").forEach { (act, lbl) ->
                        FilterChip(selected = actionType == act, onClick = { actionType = act }, label = { Text(lbl) })
                    }
                }
                if (actionType == "MOVE_FOLDER") {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("ARCHIVE", "TRASH", "DRAFTS", "INBOX").forEach { fld ->
                            FilterChip(selected = targetFolder == fld, onClick = { targetFolder = fld }, label = { Text(fld) })
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = matchValue.isNotBlank(),
                onClick = {
                    onUpsertRule(
                        MailRuleEntity(
                            id = UUID.randomUUID().toString(),
                            name = name.ifBlank { "${matchField}: ${matchValue.trim()}" },
                            matchField = matchField,
                            matchValue = matchValue.trim(),
                            actionType = actionType,
                            targetFolder = targetFolder
                        )
                    )
                    name = ""
                    matchValue = ""
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
            ) {
                Text("Add Rule")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun MailSignaturesDialog(
    signatures: List<MailSignatureEntity>,
    onUpsertSignature: (MailSignatureEntity) -> Unit,
    onDeleteSignature: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalMonoColors.current
    var sigName by remember { mutableStateOf("") }
    var sigBody by remember { mutableStateOf("") }
    var isDefault by remember { mutableStateOf(signatures.isEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = { Text("Email Signatures", color = colors.primaryText) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                if (signatures.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 150.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(signatures, key = { it.id }) { s ->
                            Surface(
                                color = colors.secondaryBackground,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (s.isDefault) colors.accent else colors.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            s.name + if (s.isDefault) " (Default)" else "",
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = colors.primaryText
                                        )
                                        Text(s.signatureText, style = MaterialTheme.typography.labelSmall, color = colors.secondaryText, maxLines = 2)
                                    }
                                    if (!s.isDefault) {
                                        TextButton(onClick = { onUpsertSignature(s.copy(isDefault = true)) }) { Text("Default") }
                                    }
                                    IconButton(onClick = { onDeleteSignature(s.id) }) {
                                        Icon(Icons.Outlined.Delete, "Delete signature", tint = colors.danger, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = colors.border)
                }
                OutlinedTextField(value = sigName, onValueChange = { sigName = it }, label = { Text("Signature Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = sigBody, onValueChange = { sigBody = it }, label = { Text("Signature Text") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isDefault, onCheckedChange = { isDefault = it })
                    Text("Set as default for new mail", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = sigBody.isNotBlank(),
                onClick = {
                    if (isDefault) {
                        signatures.filter { it.isDefault }.forEach { onUpsertSignature(it.copy(isDefault = false)) }
                    }
                    onUpsertSignature(
                        MailSignatureEntity(
                            id = UUID.randomUUID().toString(),
                            name = sigName.ifBlank { "Work Signature" },
                            signatureText = sigBody.trim(),
                            isDefault = isDefault
                        )
                    )
                    sigName = ""
                    sigBody = ""
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
            ) {
                Text("Save Signature")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
