package com.example.monooffice.features.suite

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PlayArrow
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.monooffice.core.database.AutomateData
import com.example.monooffice.core.database.AutomationWorkflow
import com.example.monooffice.core.database.MonoRepository
import com.example.monooffice.core.database.SuiteRepository
import com.example.monooffice.core.database.SuiteWorkspaceEntity
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoCodeFont
import com.example.monooffice.core.designsystem.MonoEmptyState
import com.example.monooffice.core.designsystem.MonoSurfaceCard
import com.example.monooffice.core.designsystem.MonoTagChip
import com.example.monooffice.core.model.MonoDocumentType
import com.example.monooffice.engines.monodoc.DocBlock
import com.example.monooffice.engines.monodoc.MonoDocDocument
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Date
import java.util.UUID

private val WORKFLOW_ACTIONS = listOf(
    "EXPORT_TASKS_MD" to "Export Tasks to Writer",
    "EXPORT_CALENDAR_MD" to "Export Agenda to Writer",
    "ARCHIVE_DONE_TASKS" to "Clear Completed Tasks",
    "SNAPSHOT_BACKUP" to "Create Local .mobackup.zip"
)

@Composable
fun AutomateScreen(
    suiteRepository: SuiteRepository,
    monoRepository: MonoRepository,
    onNavigateBack: () -> Unit
) {
    val colors = LocalMonoColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val adapter = remember { suiteRepository.moshi.adapter(AutomateData::class.java) }
    val workspaces by suiteRepository.observeWorkspaces("AUTOMATE").collectAsStateWithLifecycle(initialValue = emptyList())

    BackHandler(onBack = onNavigateBack)

    var selectedWsId by remember { mutableStateOf<String?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var confirmDestructive by remember { mutableStateOf<AutomationWorkflow?>(null) }

    LaunchedEffect(workspaces) {
        if (workspaces.isEmpty()) {
            val starter = AutomateData(
                workflows = listOf(
                    AutomationWorkflow(name = "Daily Task Report", trigger = "MANUAL", action = "EXPORT_TASKS_MD"),
                    AutomationWorkflow(name = "Local Backup Snapshot", trigger = "MANUAL", action = "SNAPSHOT_BACKUP")
                )
            )
            suiteRepository.upsertWorkspace(
                SuiteWorkspaceEntity(
                    id = UUID.randomUUID().toString(),
                    appType = "AUTOMATE",
                    title = "Local Flows",
                    updatedAt = System.currentTimeMillis(),
                    payloadJson = adapter.toJson(starter)
                )
            )
        } else if (selectedWsId == null || workspaces.none { it.id == selectedWsId }) {
            selectedWsId = workspaces.first().id
        }
    }

    val currentWs = workspaces.find { it.id == selectedWsId }
    val automateData = remember(currentWs) {
        currentWs?.let { runCatching { adapter.fromJson(it.payloadJson) }.getOrNull() } ?: AutomateData()
    }

    fun saveAutomate(newData: AutomateData) {
        val ws = currentWs ?: return
        scope.launch {
            suiteRepository.upsertWorkspace(ws.copy(updatedAt = System.currentTimeMillis(), payloadJson = adapter.toJson(newData)))
        }
    }

    fun executeWorkflow(wf: AutomationWorkflow) {
        scope.launch {
            val now = System.currentTimeMillis()
            val timestampLabel = DateFormat.format("HH:mm:ss", Date(now)).toString()
            val summary = when (wf.action) {
                "EXPORT_TASKS_MD" -> {
                    val tasks = monoRepository.tasks.first()
                    val meta = monoRepository.createDocument(MonoDocumentType.WRITER, "Tasks Snapshot $timestampLabel")
                    val loaded = monoRepository.loadWriterDocument(meta.id)?.first ?: MonoDocDocument(id = meta.id, title = meta.title)
                    val blocks = if (tasks.isEmpty()) listOf(DocBlock(text = "No tasks found."))
                    else tasks.map { t -> DocBlock(text = "[${if (t.isCompleted) "x" else " "}] ${t.title} (${t.priority})") }
                    monoRepository.saveWriterDocument(loaded.copy(blocks = blocks))
                    "Created Writer doc with ${tasks.size} task(s)"
                }
                "EXPORT_CALENDAR_MD" -> {
                    val events = suiteRepository.allEvents.first()
                    val meta = monoRepository.createDocument(MonoDocumentType.WRITER, "Agenda Snapshot $timestampLabel")
                    val loaded = monoRepository.loadWriterDocument(meta.id)?.first ?: MonoDocDocument(id = meta.id, title = meta.title)
                    val blocks = if (events.isEmpty()) listOf(DocBlock(text = "No scheduled events."))
                    else events.map { e -> DocBlock(text = "${e.dateIso} ${e.startTime}-${e.endTime}: ${e.title}") }
                    monoRepository.saveWriterDocument(loaded.copy(blocks = blocks))
                    "Created Writer doc with ${events.size} event(s)"
                }
                "ARCHIVE_DONE_TASKS" -> {
                    val done = monoRepository.tasks.first().filter { it.isCompleted }
                    done.forEach { monoRepository.deleteTask(it.id) }
                    "Removed ${done.size} completed task(s)"
                }
                "SNAPSHOT_BACKUP" -> {
                    val res = monoRepository.createLocalBackup(context, null)
                    res.fold(
                        onSuccess = { rec -> "Saved backup (${rec.documentCount} docs)" },
                        onFailure = { err -> "Backup failed: ${err.message}" }
                    )
                }
                else -> "Completed"
            }

            val updatedFlows = automateData.workflows.map {
                if (it.id == wf.id) it.copy(lastRunAt = now, lastStatus = summary) else it
            }
            val newLogs = (listOf("[$timestampLabel] ${wf.name}: $summary") + automateData.logs).take(30)
            saveAutomate(automateData.copy(workflows = updatedFlows, logs = newLogs))
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            SuiteTopBar(
                title = "Mono Automate",
                subtitle = "${automateData.workflows.size} sandboxed local flow(s)",
                onNavigateBack = onNavigateBack,
                backTestTag = "automate_back_button"
            )

            if (automateData.workflows.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    MonoEmptyState(
                        icon = Icons.Outlined.AutoMode,
                        title = "No workflows configured",
                        subtitle = "Automate local task exports, agenda snapshots, and verified workspace backups.",
                        actionLabel = "Create Flow",
                        onAction = { showAddDialog = true }
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).padding(horizontal = 14.dp),
                    contentPadding = PaddingValues(top = 10.dp, bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(automateData.workflows, key = { it.id }) { wf ->
                        val actionLabel = WORKFLOW_ACTIONS.find { it.first == wf.action }?.second ?: wf.action
                        MonoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(wf.name, style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                                    Text(actionLabel, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        MonoTagChip(label = wf.trigger, accent = colors.accent)
                                        MonoTagChip(label = wf.lastStatus, accent = colors.success)
                                    }
                                }
                                Button(
                                    onClick = {
                                        if (wf.action == "ARCHIVE_DONE_TASKS") confirmDestructive = wf
                                        else executeWorkflow(wf)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                                ) {
                                    Icon(Icons.Outlined.PlayArrow, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Run")
                                }
                                IconButton(onClick = {
                                    saveAutomate(automateData.copy(workflows = automateData.workflows.filterNot { it.id == wf.id }))
                                }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete flow", tint = colors.secondaryText)
                                }
                            }
                        }
                    }

                    if (automateData.logs.isNotEmpty()) {
                        item {
                            MonoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("EXECUTION HISTORY", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                                    automateData.logs.forEach { log ->
                                        Text(log, style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoCodeFont), color = colors.primaryText)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = colors.accent,
            contentColor = colors.onAccent,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("automate_add_fab")
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "Create workflow")
        }
    }

    confirmDestructive?.let { wf ->
        AlertDialog(
            onDismissRequest = { confirmDestructive = null },
            title = { Text("Confirm Local Action") },
            text = { Text("Run '${wf.name}'? This will permanently clear completed tasks from your local database.") },
            confirmButton = {
                Button(onClick = {
                    executeWorkflow(wf)
                    confirmDestructive = null
                }) { Text("Run") }
            },
            dismissButton = { TextButton(onClick = { confirmDestructive = null }) { Text("Cancel") } }
        )
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var action by remember { mutableStateOf(WORKFLOW_ACTIONS.first().first) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("New Local Workflow") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()).imePadding(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Workflow Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("LOCAL ACTION", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                    WORKFLOW_ACTIONS.forEach { (key, label) ->
                        FilterChip(selected = action == key, onClick = { action = key }, label = { Text(label) })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            val wf = AutomationWorkflow(name = name.trim(), trigger = "MANUAL", action = action)
                            saveAutomate(automateData.copy(workflows = automateData.workflows + wf))
                            showAddDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
    }
}
