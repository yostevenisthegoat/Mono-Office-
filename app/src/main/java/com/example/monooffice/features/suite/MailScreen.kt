package com.example.monooffice.features.suite

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.MarkEmailUnread
import androidx.compose.material.icons.outlined.Reply
import androidx.compose.material.icons.outlined.Rule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.monooffice.core.database.MailMessageEntity
import com.example.monooffice.core.database.SuiteRepository
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoEmptyState
import com.example.monooffice.core.designsystem.MonoSurfaceCard
import com.example.monooffice.core.designsystem.MonoTagChip
import kotlinx.coroutines.launch
import java.util.Date
import java.util.UUID

private val MAIL_FOLDERS = listOf("INBOX", "DRAFTS", "OUTBOX", "SENT", "ARCHIVE", "TRASH")

@Composable
fun MailScreen(
    suiteRepository: SuiteRepository,
    onNavigateBack: () -> Unit
) {
    val colors = LocalMonoColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val allMail by suiteRepository.allMail.collectAsStateWithLifecycle(initialValue = emptyList())
    val mailRules by suiteRepository.allMailRules.collectAsStateWithLifecycle(initialValue = emptyList())
    val mailSignatures by suiteRepository.allMailSignatures.collectAsStateWithLifecycle(initialValue = emptyList())

    var activeFolder by remember { mutableStateOf("INBOX") }
    var searchQuery by remember { mutableStateOf("") }
    var selectedMailId by remember { mutableStateOf<String?>(null) }
    var composeTarget by remember { mutableStateOf<MailMessageEntity?>(null) }
    var showCompose by remember { mutableStateOf(false) }
    var showRulesDialog by remember { mutableStateOf(false) }
    var showSignaturesDialog by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    val selectedMail = remember(allMail, selectedMailId) { allMail.find { it.id == selectedMailId } }
    val defaultSignature = remember(mailSignatures) {
        mailSignatures.firstOrNull { it.isDefault } ?: mailSignatures.firstOrNull()
    }

    BackHandler {
        if (selectedMail != null) selectedMailId = null else onNavigateBack()
    }

    val exportEmlLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("message/rfc822")
    ) { uri ->
        val m = selectedMail
        if (uri != null && m != null) {
            val eml = buildString {
                appendLine("From: ${m.fromAddress}")
                appendLine("To: ${m.toAddress}")
                if (m.ccAddress.isNotBlank()) appendLine("Cc: ${m.ccAddress}")
                appendLine("Subject: ${m.subject}")
                appendLine("MIME-Version: 1.0")
                appendLine("Content-Type: text/plain; charset=UTF-8")
                appendLine()
                append(m.body)
            }
            statusNotice = if (writeTextToUri(context, uri, eml)) "Exported .eml archive." else "Failed to export .eml."
        }
    }

    val importEmlLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val raw = readTextFromUri(context, uri)
            if (raw != null) {
                val parsed = MailRuleEngine.applyRulesToMessage(parseEmlMessage(raw), mailRules)
                scope.launch { suiteRepository.upsertMail(parsed) }
                activeFolder = parsed.folder
                statusNotice = "Imported message into ${parsed.folder}."
            } else {
                statusNotice = "Could not read selected .eml file."
            }
        }
    }

    val visibleMail = remember(allMail, activeFolder, searchQuery) {
        allMail.filter { msg ->
            msg.folder == activeFolder && (
                searchQuery.isBlank() ||
                    msg.subject.contains(searchQuery, ignoreCase = true) ||
                    msg.fromAddress.contains(searchQuery, ignoreCase = true) ||
                    msg.toAddress.contains(searchQuery, ignoreCase = true) ||
                    msg.body.contains(searchQuery, ignoreCase = true)
                )
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            SuiteTopBar(
                title = "Mono Mail Pro",
                subtitle = "$activeFolder • ${visibleMail.size} message(s)",
                onNavigateBack = {
                    if (selectedMail != null) selectedMailId = null else onNavigateBack()
                },
                backTestTag = "mail_back_button"
            ) {
                IconButton(onClick = { showRulesDialog = true }, modifier = Modifier.testTag("mail_rules_button")) {
                    Icon(Icons.Outlined.Rule, contentDescription = "Inbox Rules", tint = colors.primaryText)
                }
                IconButton(onClick = { showSignaturesDialog = true }, modifier = Modifier.testTag("mail_signatures_button")) {
                    Icon(Icons.Outlined.Draw, contentDescription = "Signatures", tint = colors.primaryText)
                }
                IconButton(onClick = { importEmlLauncher.launch(arrayOf("message/rfc822", "text/plain", "*/*")) }) {
                    Icon(Icons.Outlined.FileOpen, contentDescription = "Import .eml", tint = colors.primaryText)
                }
            }

            // Honest Local-Only Notice
            MonoSurfaceCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                borderColor = colors.accent.copy(alpha = 0.35f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.Lock, contentDescription = null, tint = colors.success, modifier = Modifier.size(16.dp))
                    Text(
                        text = statusNotice ?: "Offline local mailbox & outbox. Messages queue locally and export as standard .eml files (zero network permission).",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.secondaryText,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val isWide = maxWidth >= 700.dp

                if (isWide) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        MailListPane(
                            activeFolder = activeFolder,
                            onSelectFolder = { activeFolder = it },
                            searchQuery = searchQuery,
                            onSearchChange = { searchQuery = it },
                            messages = visibleMail,
                            selectedId = selectedMail?.id,
                            onOpenMessage = { msg ->
                                selectedMailId = msg.id
                                if (!msg.isRead) scope.launch { suiteRepository.upsertMail(msg.copy(isRead = true)) }
                            },
                            onCompose = {
                                composeTarget = null
                                showCompose = true
                            },
                            modifier = Modifier.width(340.dp).fillMaxHeight()
                        )
                        HorizontalDivider(color = colors.border, modifier = Modifier.width(1.dp).fillMaxHeight())
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            if (selectedMail != null) {
                                MailReaderPane(
                                    message = selectedMail,
                                    onToggleStar = { scope.launch { suiteRepository.upsertMail(selectedMail.copy(isStarred = !selectedMail.isStarred)) } },
                                    onToggleRead = { scope.launch { suiteRepository.upsertMail(selectedMail.copy(isRead = !selectedMail.isRead)) } },
                                    onReply = {
                                        composeTarget = MailMessageEntity(
                                            id = UUID.randomUUID().toString(),
                                            folder = "DRAFTS",
                                            fromAddress = "me@local.monooffice",
                                            toAddress = selectedMail.fromAddress,
                                            subject = if (selectedMail.subject.startsWith("Re:")) selectedMail.subject else "Re: ${selectedMail.subject}",
                                            body = "\n\n--- Original Message ---\n${selectedMail.body}",
                                            timestamp = System.currentTimeMillis()
                                        )
                                        showCompose = true
                                    },
                                    onArchive = {
                                        scope.launch { suiteRepository.upsertMail(selectedMail.copy(folder = "ARCHIVE")) }
                                        selectedMailId = null
                                    },
                                    onDelete = {
                                        scope.launch {
                                            if (selectedMail.folder == "TRASH") suiteRepository.deleteMail(selectedMail.id)
                                            else suiteRepository.upsertMail(selectedMail.copy(folder = "TRASH"))
                                        }
                                        selectedMailId = null
                                    },
                                    onExportEml = { exportEmlLauncher.launch("${selectedMail.subject.take(24).ifBlank { "message" }}.eml") }
                                )
                            } else {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("Select a message to read", style = MaterialTheme.typography.bodyMedium, color = colors.secondaryText)
                                }
                            }
                        }
                    }
                } else {
                    if (selectedMail != null) {
                        MailReaderPane(
                            message = selectedMail,
                            onToggleStar = { scope.launch { suiteRepository.upsertMail(selectedMail.copy(isStarred = !selectedMail.isStarred)) } },
                            onToggleRead = { scope.launch { suiteRepository.upsertMail(selectedMail.copy(isRead = !selectedMail.isRead)) } },
                            onReply = {
                                composeTarget = MailMessageEntity(
                                    id = UUID.randomUUID().toString(),
                                    folder = "DRAFTS",
                                    fromAddress = "me@local.monooffice",
                                    toAddress = selectedMail.fromAddress,
                                    subject = if (selectedMail.subject.startsWith("Re:")) selectedMail.subject else "Re: ${selectedMail.subject}",
                                    body = "\n\n--- Original Message ---\n${selectedMail.body}",
                                    timestamp = System.currentTimeMillis()
                                )
                                showCompose = true
                            },
                            onArchive = {
                                scope.launch { suiteRepository.upsertMail(selectedMail.copy(folder = "ARCHIVE")) }
                                selectedMailId = null
                            },
                            onDelete = {
                                scope.launch {
                                    if (selectedMail.folder == "TRASH") suiteRepository.deleteMail(selectedMail.id)
                                    else suiteRepository.upsertMail(selectedMail.copy(folder = "TRASH"))
                                }
                                selectedMailId = null
                            },
                            onExportEml = { exportEmlLauncher.launch("${selectedMail.subject.take(24).ifBlank { "message" }}.eml") }
                        )
                    } else {
                        MailListPane(
                            activeFolder = activeFolder,
                            onSelectFolder = { activeFolder = it },
                            searchQuery = searchQuery,
                            onSearchChange = { searchQuery = it },
                            messages = visibleMail,
                            selectedId = null,
                            onOpenMessage = { msg ->
                                selectedMailId = msg.id
                                if (!msg.isRead) scope.launch { suiteRepository.upsertMail(msg.copy(isRead = true)) }
                            },
                            onCompose = {
                                composeTarget = null
                                showCompose = true
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }

        if (selectedMail == null) {
            FloatingActionButton(
                onClick = {
                    composeTarget = null
                    showCompose = true
                },
                containerColor = colors.accent,
                contentColor = colors.onAccent,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp)
                    .testTag("mail_compose_fab")
            ) {
                Icon(Icons.Outlined.Edit, contentDescription = "Compose mail")
            }
        }
    }

    if (showCompose) {
        var to by remember { mutableStateOf(composeTarget?.toAddress ?: "") }
        var cc by remember { mutableStateOf(composeTarget?.ccAddress ?: "") }
        var subject by remember { mutableStateOf(composeTarget?.subject ?: "") }
        val initialBody = remember(composeTarget, defaultSignature) {
            val base = composeTarget?.body ?: ""
            val sig = defaultSignature?.signatureText.orEmpty()
            if (sig.isNotBlank() && !base.contains(sig)) {
                if (base.isBlank()) "\n\n--\n$sig" else "$base\n\n--\n$sig"
            } else base
        }
        var body by remember { mutableStateOf(initialBody) }

        AlertDialog(
            onDismissRequest = { showCompose = false },
            title = { Text("Compose Local Message") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()).imePadding(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = to, onValueChange = { to = it }, label = { Text("To") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = cc, onValueChange = { cc = it }, label = { Text("CC (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Body") }, minLines = 4, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val msg = MailMessageEntity(
                            id = composeTarget?.id ?: UUID.randomUUID().toString(),
                            folder = "OUTBOX",
                            fromAddress = "me@local.monooffice",
                            toAddress = to.trim().ifEmpty { "recipient@example.com" },
                            ccAddress = cc.trim(),
                            subject = subject.trim().ifEmpty { "(No Subject)" },
                            body = body,
                            timestamp = System.currentTimeMillis(),
                            isRead = true
                        )
                        scope.launch { suiteRepository.upsertMail(msg) }
                        activeFolder = "OUTBOX"
                        statusNotice = "Queued to local Outbox (offline mode — export .eml to send via external relay)."
                        showCompose = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) { Text("Queue Outbox") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        val msg = MailMessageEntity(
                            id = composeTarget?.id ?: UUID.randomUUID().toString(),
                            folder = "DRAFTS",
                            fromAddress = "me@local.monooffice",
                            toAddress = to.trim(),
                            ccAddress = cc.trim(),
                            subject = subject.trim().ifEmpty { "(Draft)" },
                            body = body,
                            timestamp = System.currentTimeMillis(),
                            isRead = true
                        )
                        scope.launch { suiteRepository.upsertMail(msg) }
                        activeFolder = "DRAFTS"
                        statusNotice = "Saved to local Drafts."
                        showCompose = false
                    }) { Text("Save Draft") }
                    TextButton(onClick = { showCompose = false }) { Text("Cancel") }
                }
            }
        )
    }

    if (showRulesDialog) {
        MailRulesDialog(
            rules = mailRules,
            onUpsertRule = { r -> scope.launch { suiteRepository.upsertMailRule(r) } },
            onDeleteRule = { id -> scope.launch { suiteRepository.deleteMailRule(id) } },
            onRunRulesNow = {
                scope.launch {
                    var updatedCount = 0
                    allMail.filter { it.folder == "INBOX" }.forEach { msg ->
                        val next = MailRuleEngine.applyRulesToMessage(msg, mailRules)
                        if (next != msg) {
                            suiteRepository.upsertMail(next)
                            updatedCount++
                        }
                    }
                    statusNotice = "Applied rules to Inbox ($updatedCount message(s) updated)."
                }
                showRulesDialog = false
            },
            onDismiss = { showRulesDialog = false }
        )
    }

    if (showSignaturesDialog) {
        MailSignaturesDialog(
            signatures = mailSignatures,
            onUpsertSignature = { sig -> scope.launch { suiteRepository.upsertMailSignature(sig) } },
            onDeleteSignature = { id -> scope.launch { suiteRepository.deleteMailSignature(id) } },
            onDismiss = { showSignaturesDialog = false }
        )
    }
}

@Composable
private fun MailListPane(
    activeFolder: String,
    onSelectFolder: (String) -> Unit,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    messages: List<MailMessageEntity>,
    selectedId: String?,
    onOpenMessage: (MailMessageEntity) -> Unit,
    onCompose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMonoColors.current
    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MAIL_FOLDERS.forEach { folder ->
                FilterChip(
                    selected = activeFolder == folder,
                    onClick = { onSelectFolder(folder) },
                    label = { Text(folder) }
                )
            }
        }
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Search mailbox...") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)
        )
        if (messages.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                MonoEmptyState(
                    icon = Icons.Outlined.MailOutline,
                    title = "No messages in $activeFolder",
                    subtitle = "Compose a draft, queue to Outbox, or import an .eml file locally.",
                    actionLabel = "Compose",
                    onAction = onCompose
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).padding(horizontal = 14.dp),
                contentPadding = PaddingValues(top = 6.dp, bottom = 84.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    MonoSurfaceCard(
                        onClick = { onOpenMessage(msg) },
                        borderColor = if (msg.id == selectedId) colors.accent else null,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (msg.folder == "INBOX") msg.fromAddress else "To: ${msg.toAddress.ifBlank { "(none)" }}",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (msg.isRead) FontWeight.Normal else FontWeight.Bold
                                    ),
                                    color = colors.primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = DateFormat.format("MMM d", Date(msg.timestamp)).toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.secondaryText
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (!msg.isRead) MonoTagChip(label = "UNREAD", accent = colors.accent)
                                Text(
                                    text = msg.subject,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = if (msg.isRead) FontWeight.Medium else FontWeight.Bold
                                    ),
                                    color = colors.primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (msg.isStarred) {
                                    Icon(Icons.Filled.Star, contentDescription = "Starred", tint = colors.warning, modifier = Modifier.size(16.dp))
                                }
                            }
                            Text(
                                text = msg.body.replace("\n", " ").take(90),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MailReaderPane(
    message: MailMessageEntity,
    onToggleStar: () -> Unit,
    onToggleRead: () -> Unit,
    onReply: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit,
    onExportEml: () -> Unit
) {
    val colors = LocalMonoColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(message.subject, style = MaterialTheme.typography.headlineSmall, color = colors.primaryText)
        MonoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("From: ${message.fromAddress}", style = MaterialTheme.typography.bodySmall, color = colors.primaryText)
                Text("To: ${message.toAddress}", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                if (message.ccAddress.isNotBlank()) {
                    Text("Cc: ${message.ccAddress}", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                }
                Text(
                    "Folder: ${message.folder} • ${DateFormat.format("MMM d, yyyy HH:mm", Date(message.timestamp))}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.secondaryText
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(onClick = onReply) {
                Icon(Icons.Outlined.Reply, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Reply")
            }
            OutlinedButton(onClick = onToggleStar) {
                Icon(if (message.isStarred) Icons.Filled.Star else Icons.Outlined.StarOutline, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (message.isStarred) "Starred" else "Star")
            }
            OutlinedButton(onClick = onToggleRead) {
                Icon(if (message.isRead) Icons.Outlined.MarkEmailUnread else Icons.Outlined.MarkEmailRead, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (message.isRead) "Unread" else "Read")
            }
            OutlinedButton(onClick = onArchive) {
                Icon(Icons.Outlined.Archive, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Archive")
            }
            OutlinedButton(onClick = onExportEml) {
                Icon(Icons.Outlined.Download, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Export .eml")
            }
            OutlinedButton(onClick = onDelete) {
                Icon(Icons.Outlined.DeleteOutline, null, tint = colors.danger, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Delete", color = colors.danger)
            }
        }
        MonoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = message.body.ifBlank { "(Empty message body)" },
                style = MaterialTheme.typography.bodyMedium,
                color = colors.primaryText,
                modifier = Modifier.padding(14.dp)
            )
        }
    }
}

private fun parseEmlMessage(raw: String): MailMessageEntity {
    val normalized = raw.replace("\r\n", "\n")
    val splitIdx = normalized.indexOf("\n\n")
    val headerBlock = if (splitIdx >= 0) normalized.substring(0, splitIdx) else ""
    val bodyBlock = if (splitIdx >= 0) normalized.substring(splitIdx + 2) else normalized
    var from = "imported@local"
    var to = "me@local.monooffice"
    var cc = ""
    var subject = "Imported Message"
    headerBlock.split('\n').forEach { line ->
        val idx = line.indexOf(':')
        if (idx > 0) {
            val k = line.substring(0, idx).trim().lowercase()
            val v = line.substring(idx + 1).trim()
            when (k) {
                "from" -> from = v
                "to" -> to = v
                "cc" -> cc = v
                "subject" -> subject = v
            }
        }
    }
    return MailMessageEntity(
        id = UUID.randomUUID().toString(),
        folder = "INBOX",
        fromAddress = from,
        toAddress = to,
        ccAddress = cc,
        subject = subject,
        body = bodyBlock,
        timestamp = System.currentTimeMillis(),
        isRead = false
    )
}
