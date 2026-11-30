package com.example.monooffice.features.suite

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.MergeType
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.monooffice.core.database.ContactEntity
import com.example.monooffice.core.database.SuiteRepository
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoCodeFont
import com.example.monooffice.core.designsystem.MonoEmptyState
import com.example.monooffice.core.designsystem.MonoSurfaceCard
import com.example.monooffice.core.designsystem.MonoTagChip
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun ContactsScreen(
    suiteRepository: SuiteRepository,
    onNavigateBack: () -> Unit
) {
    val colors = LocalMonoColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val contacts by suiteRepository.allContacts.collectAsStateWithLifecycle(initialValue = emptyList())

    BackHandler(onBack = onNavigateBack)

    var searchQuery by remember { mutableStateOf("") }
    var activeGroup by remember { mutableStateOf("All") }
    var editingContact by remember { mutableStateOf<ContactEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var showMergeDialog by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    val duplicateClusters = remember(contacts) { ContactMergeHelper.findDuplicateClusters(contacts) }

    val exportVcfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/vcard")
    ) { uri ->
        if (uri != null) {
            val vcf = VcfCodec.exportContacts(contacts)
            statusNotice = if (writeTextToUri(context, uri, vcf)) "Exported ${contacts.size} contact(s) to .vcf." else "Export failed."
        }
    }

    val importVcfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val raw = readTextFromUri(context, uri)
            if (raw != null) {
                val parsed = VcfCodec.parseContacts(raw)
                scope.launch { parsed.forEach { suiteRepository.upsertContact(it) } }
                statusNotice = "Imported ${parsed.size} contact(s) from .vcf."
            } else {
                statusNotice = "Could not read vCard file."
            }
        }
    }

    val groups = remember(contacts) {
        listOf("All", "Work", "Family", "General") + contacts.map { it.groupName }.distinct().filter { it !in listOf("All", "Work", "Family", "General") }
    }

    val filteredContacts = remember(contacts, searchQuery, activeGroup) {
        contacts.filter { c ->
            (activeGroup == "All" || c.groupName.equals(activeGroup, ignoreCase = true)) &&
                (searchQuery.isBlank() ||
                    c.fullName.contains(searchQuery, ignoreCase = true) ||
                    c.phone.contains(searchQuery, ignoreCase = true) ||
                    c.email.contains(searchQuery, ignoreCase = true) ||
                    c.organization.contains(searchQuery, ignoreCase = true))
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            SuiteTopBar(
                title = "Mono Contacts",
                subtitle = "${contacts.size} local contact(s)",
                onNavigateBack = onNavigateBack,
                backTestTag = "contacts_back_button"
            ) {
                if (duplicateClusters.isNotEmpty()) {
                    IconButton(onClick = { showMergeDialog = true }, modifier = Modifier.testTag("contacts_merge_button")) {
                        Icon(Icons.Outlined.MergeType, contentDescription = "Merge Duplicates", tint = colors.warning)
                    }
                }
                IconButton(onClick = { importVcfLauncher.launch(arrayOf("text/vcard", "text/x-vcard", "*/*")) }) {
                    Icon(Icons.Outlined.FileOpen, contentDescription = "Import vCard", tint = colors.primaryText)
                }
                IconButton(onClick = { exportVcfLauncher.launch("MonoContacts.vcf") }) {
                    Icon(Icons.Outlined.Download, contentDescription = "Export vCard", tint = colors.primaryText)
                }
            }

            if (statusNotice != null) {
                MonoSurfaceCard(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                    borderColor = colors.accent.copy(alpha = 0.4f)
                ) {
                    Text(statusNotice!!, style = MaterialTheme.typography.bodySmall, color = colors.primaryText, modifier = Modifier.padding(10.dp))
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search name, phone, email, org...") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                groups.forEach { g ->
                    FilterChip(selected = activeGroup == g, onClick = { activeGroup = g }, label = { Text(g) })
                }
            }

            if (filteredContacts.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    MonoEmptyState(
                        icon = Icons.Outlined.Contacts,
                        title = "No contacts yet",
                        subtitle = "Your address book stays on-device with standard .vcf vCard import/export.",
                        actionLabel = "Add Contact",
                        onAction = {
                            editingContact = null
                            showEditor = true
                        }
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).padding(horizontal = 14.dp),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredContacts, key = { it.id }) { contact ->
                        MonoSurfaceCard(
                            onClick = {
                                editingContact = contact
                                showEditor = true
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(colors.accentSubtle),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = contact.fullName.take(1).uppercase(),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = colors.accent
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(contact.fullName, style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                                        MonoTagChip(label = contact.groupName, accent = colors.accent)
                                    }
                                    if (contact.organization.isNotBlank()) {
                                        Text(contact.organization, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                                    }
                                    val contactMeta = listOf(contact.phone, contact.email).filter { it.isNotBlank() }.joinToString(" • ")
                                    if (contactMeta.isNotBlank()) {
                                        Text(contactMeta, style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoCodeFont), color = colors.secondaryText)
                                    }
                                }
                                IconButton(onClick = { scope.launch { suiteRepository.deleteContact(contact.id) } }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete contact", tint = colors.secondaryText)
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingContact = null
                showEditor = true
            },
            containerColor = colors.accent,
            contentColor = colors.onAccent,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("contacts_add_fab")
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "New contact")
        }
    }

    if (showEditor) {
        var name by remember { mutableStateOf(editingContact?.fullName ?: "") }
        var phone by remember { mutableStateOf(editingContact?.phone ?: "") }
        var email by remember { mutableStateOf(editingContact?.email ?: "") }
        var org by remember { mutableStateOf(editingContact?.organization ?: "") }
        var address by remember { mutableStateOf(editingContact?.address ?: "") }
        var group by remember { mutableStateOf(editingContact?.groupName ?: "General") }
        var notes by remember { mutableStateOf(editingContact?.notes ?: "") }

        val possibleDup = remember(name, email, contacts, editingContact) {
            contacts.any { c ->
                c.id != editingContact?.id && (
                    (name.isNotBlank() && c.fullName.equals(name.trim(), ignoreCase = true)) ||
                        (email.isNotBlank() && c.email.equals(email.trim(), ignoreCase = true))
                    )
            }
        }

        AlertDialog(
            onDismissRequest = { showEditor = false },
            title = { Text(if (editingContact == null) "New Contact" else "Edit Contact") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()).imePadding(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (possibleDup) {
                        Text(
                            text = "Duplicate name or email detected in local contacts.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.warning
                        )
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = org, onValueChange = { org = it }, label = { Text("Organization") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = group, onValueChange = { group = it }, label = { Text("Group (Work / Family / General)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            scope.launch {
                                suiteRepository.upsertContact(
                                    ContactEntity(
                                        id = editingContact?.id ?: UUID.randomUUID().toString(),
                                        fullName = name.trim(),
                                        phone = phone.trim(),
                                        email = email.trim(),
                                        organization = org.trim(),
                                        address = address.trim(),
                                        groupName = group.trim().ifEmpty { "General" },
                                        notes = notes.trim(),
                                        updatedAt = System.currentTimeMillis()
                                    )
                                )
                            }
                            showEditor = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showEditor = false }) { Text("Cancel") } }
        )
    }

    if (showMergeDialog) {
        AlertDialog(
            onDismissRequest = { showMergeDialog = false },
            containerColor = colors.surface,
            title = { Text("Duplicate Contacts (${duplicateClusters.size})", color = colors.primaryText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (duplicateClusters.isEmpty()) {
                        Text("No duplicate contacts found.", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                    } else {
                        duplicateClusters.forEach { cluster ->
                            MonoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cluster.first().fullName, style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                                        Text(
                                            "${cluster.size} matching records",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.secondaryText
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            val merged = ContactMergeHelper.mergeCluster(cluster)
                                            scope.launch {
                                                suiteRepository.upsertContact(merged)
                                                cluster.drop(1).forEach { dup -> suiteRepository.deleteContact(dup.id) }
                                            }
                                            statusNotice = "Merged ${cluster.size} duplicate entries for ${merged.fullName}."
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                                    ) {
                                        Text("Merge")
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMergeDialog = false }) { Text("Close") }
            }
        )
    }
}
