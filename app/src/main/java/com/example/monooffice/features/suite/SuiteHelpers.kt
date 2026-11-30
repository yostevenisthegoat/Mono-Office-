package com.example.monooffice.features.suite

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.monooffice.core.database.CalendarEventEntity
import com.example.monooffice.core.database.ContactEntity
import com.example.monooffice.core.database.SuiteWorkspaceEntity
import com.example.monooffice.core.designsystem.LocalMonoColors
import java.util.UUID

@Composable
fun SuiteTopBar(
    title: String,
    subtitle: String,
    onNavigateBack: () -> Unit,
    backTestTag: String = "suite_back_button",
    actions: @Composable RowScope.() -> Unit = {}
) {
    val colors = LocalMonoColors.current
    Surface(color = colors.secondaryBackground, border = BorderStroke(1.dp, colors.border)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onNavigateBack, modifier = Modifier.testTag(backTestTag)) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = colors.primaryText)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                content = actions
            )
        }
    }
}

@Composable
fun WorkspaceSelectorStrip(
    workspaces: List<SuiteWorkspaceEntity>,
    selectedId: String?,
    newLabel: String,
    onSelect: (SuiteWorkspaceEntity) -> Unit,
    onCreate: (String) -> Unit,
    onDeleteCurrent: ((SuiteWorkspaceEntity) -> Unit)? = null
) {
    val colors = LocalMonoColors.current
    var showCreateDialog by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilterChip(
            selected = false,
            onClick = { showCreateDialog = true },
            leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp)) },
            label = { Text(newLabel) }
        )
        workspaces.forEach { ws ->
            val isSelected = ws.id == selectedId
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(ws) },
                label = { Text(ws.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                trailingIcon = if (isSelected && onDeleteCurrent != null && workspaces.size > 1) {
                    {
                        IconButton(
                            onClick = { onDeleteCurrent(ws) },
                            modifier = Modifier.size(20.dp)
                        ) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete workspace",
                                tint = colors.secondaryText,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                } else null
            )
        }
    }

    if (showCreateDialog) {
        var title by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text(newLabel) },
            text = {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val clean = title.trim().ifEmpty { "Untitled" }
                    onCreate(clean)
                    showCreateDialog = false
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            }
        )
    }
}

fun parseHexColorSafe(hex: String, fallback: Color): Color {
    return runCatching {
        val clean = if (hex.startsWith("#")) hex else "#$hex"
        Color(android.graphics.Color.parseColor(clean))
    }.getOrDefault(fallback)
}

fun writeTextToUri(context: Context, uri: Uri, content: String): Boolean {
    return runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(content.toByteArray(Charsets.UTF_8))
        } ?: error("Output stream null")
        true
    }.getOrDefault(false)
}

fun readTextFromUri(context: Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            input.readBytes().toString(Charsets.UTF_8)
        }
    }.getOrNull()
}

fun escapeCsvCell(raw: String): String {
    val needsQuotes = raw.contains(',') || raw.contains('"') || raw.contains('\n') || raw.contains('\r')
    val escaped = raw.replace("\"", "\"\"")
    return if (needsQuotes) "\"$escaped\"" else escaped
}

object IcsCodec {
    fun exportEvents(events: List<CalendarEventEntity>): String {
        val sb = StringBuilder()
        sb.appendLine("BEGIN:VCALENDAR")
        sb.appendLine("VERSION:2.0")
        sb.appendLine("PRODID:-//MonoOffice//Mono Calendar//EN")
        for (e in events) {
            val dateCompact = e.dateIso.replace("-", "")
            val startCompact = e.startTime.replace(":", "").padEnd(4, '0') + "00"
            val endCompact = e.endTime.replace(":", "").padEnd(4, '0') + "00"
            sb.appendLine("BEGIN:VEVENT")
            sb.appendLine("UID:${e.id}@monooffice.local")
            sb.appendLine("SUMMARY:${e.title.replace("\n", " ")}")
            if (e.description.isNotBlank()) sb.appendLine("DESCRIPTION:${e.description.replace("\n", "\\n")}")
            if (e.location.isNotBlank()) sb.appendLine("LOCATION:${e.location.replace("\n", " ")}")
            sb.appendLine("DTSTART:${dateCompact}T${startCompact}")
            sb.appendLine("DTEND:${dateCompact}T${endCompact}")
            if (e.recurrence != "NONE") sb.appendLine("RRULE:FREQ=${e.recurrence}")
            sb.appendLine("CATEGORIES:${e.calendarName}")
            sb.appendLine("END:VEVENT")
        }
        sb.appendLine("END:VCALENDAR")
        return sb.toString()
    }

    fun parseEvents(icsText: String): List<CalendarEventEntity> {
        val result = mutableListOf<CalendarEventEntity>()
        val lines = icsText.replace("\r\n", "\n").split('\n')
        var inEvent = false
        var title = ""
        var desc = ""
        var loc = ""
        var dateIso = "2026-01-01"
        var startTime = "09:00"
        var endTime = "10:00"
        var cat = "Personal"
        var rrule = "NONE"

        for (rawLine in lines) {
            val line = rawLine.trim()
            when {
                line == "BEGIN:VEVENT" -> {
                    inEvent = true
                    title = ""
                    desc = ""
                    loc = ""
                    dateIso = "2026-01-01"
                    startTime = "09:00"
                    endTime = "10:00"
                    cat = "Personal"
                    rrule = "NONE"
                }
                line == "END:VEVENT" && inEvent -> {
                    inEvent = false
                    if (title.isNotBlank()) {
                        result.add(
                            CalendarEventEntity(
                                id = UUID.randomUUID().toString(),
                                title = title,
                                description = desc,
                                location = loc,
                                dateIso = dateIso,
                                startTime = startTime,
                                endTime = endTime,
                                calendarName = cat,
                                recurrence = rrule
                            )
                        )
                    }
                }
                inEvent -> {
                    val idx = line.indexOf(':')
                    if (idx > 0) {
                        val key = line.substring(0, idx).substringBefore(';').uppercase()
                        val value = line.substring(idx + 1)
                        when (key) {
                            "SUMMARY" -> title = value
                            "DESCRIPTION" -> desc = value.replace("\\n", "\n")
                            "LOCATION" -> loc = value
                            "CATEGORIES" -> cat = value.ifBlank { "Personal" }
                            "DTSTART" -> {
                                val digits = value.filter { it.isDigit() }
                                if (digits.length >= 8) {
                                    dateIso = "${digits.substring(0, 4)}-${digits.substring(4, 6)}-${digits.substring(6, 8)}"
                                }
                                if (digits.length >= 12) {
                                    startTime = "${digits.substring(8, 10)}:${digits.substring(10, 12)}"
                                }
                            }
                            "DTEND" -> {
                                val digits = value.filter { it.isDigit() }
                                if (digits.length >= 12) {
                                    endTime = "${digits.substring(8, 10)}:${digits.substring(10, 12)}"
                                }
                            }
                            "RRULE" -> {
                                val freq = value.substringAfter("FREQ=", "").substringBefore(';').uppercase()
                                if (freq in listOf("DAILY", "WEEKLY", "MONTHLY")) rrule = freq
                            }
                        }
                    }
                }
            }
        }
        return result
    }
}

object VcfCodec {
    fun exportContacts(contacts: List<ContactEntity>): String {
        val sb = StringBuilder()
        for (c in contacts) {
            sb.appendLine("BEGIN:VCARD")
            sb.appendLine("VERSION:3.0")
            sb.appendLine("FN:${c.fullName}")
            if (c.phone.isNotBlank()) sb.appendLine("TEL;TYPE=CELL:${c.phone}")
            if (c.email.isNotBlank()) sb.appendLine("EMAIL;TYPE=INTERNET:${c.email}")
            if (c.organization.isNotBlank()) sb.appendLine("ORG:${c.organization}")
            if (c.address.isNotBlank()) sb.appendLine("ADR;TYPE=HOME:;;${c.address};;;;")
            if (c.groupName.isNotBlank()) sb.appendLine("CATEGORIES:${c.groupName}")
            if (c.notes.isNotBlank()) sb.appendLine("NOTE:${c.notes.replace("\n", "\\n")}")
            sb.appendLine("END:VCARD")
        }
        return sb.toString()
    }

    fun parseContacts(vcfText: String): List<ContactEntity> {
        val result = mutableListOf<ContactEntity>()
        val lines = vcfText.replace("\r\n", "\n").split('\n')
        var inCard = false
        var name = ""
        var phone = ""
        var email = ""
        var org = ""
        var addr = ""
        var group = "General"
        var notes = ""

        for (rawLine in lines) {
            val line = rawLine.trim()
            when {
                line.equals("BEGIN:VCARD", ignoreCase = true) -> {
                    inCard = true
                    name = ""
                    phone = ""
                    email = ""
                    org = ""
                    addr = ""
                    group = "General"
                    notes = ""
                }
                line.equals("END:VCARD", ignoreCase = true) && inCard -> {
                    inCard = false
                    if (name.isNotBlank()) {
                        result.add(
                            ContactEntity(
                                id = UUID.randomUUID().toString(),
                                fullName = name,
                                phone = phone,
                                email = email,
                                organization = org,
                                address = addr,
                                groupName = group,
                                notes = notes
                            )
                        )
                    }
                }
                inCard -> {
                    val idx = line.indexOf(':')
                    if (idx > 0) {
                        val key = line.substring(0, idx).substringBefore(';').uppercase()
                        val value = line.substring(idx + 1)
                        when (key) {
                            "FN" -> name = value
                            "N" -> if (name.isBlank()) name = value.split(';').filter { it.isNotBlank() }.reversed().joinToString(" ")
                            "TEL" -> if (phone.isBlank()) phone = value
                            "EMAIL" -> if (email.isBlank()) email = value
                            "ORG" -> org = value.replace(";", " ").trim()
                            "ADR" -> addr = value.split(';').filter { it.isNotBlank() }.joinToString(", ")
                            "CATEGORIES" -> group = value.ifBlank { "General" }
                            "NOTE" -> notes = value.replace("\\n", "\n")
                        }
                    }
                }
            }
        }
        return result
    }
}
