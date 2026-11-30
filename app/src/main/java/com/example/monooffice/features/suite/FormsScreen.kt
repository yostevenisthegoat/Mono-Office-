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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Poll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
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
import com.example.monooffice.core.database.FormDocumentData
import com.example.monooffice.core.database.FormQuestion
import com.example.monooffice.core.database.FormSubmission
import com.example.monooffice.core.database.SuiteRepository
import com.example.monooffice.core.database.SuiteWorkspaceEntity
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoCodeFont
import com.example.monooffice.core.designsystem.MonoEmptyState
import com.example.monooffice.core.designsystem.MonoSurfaceCard
import com.example.monooffice.core.designsystem.MonoTagChip
import kotlinx.coroutines.launch
import java.util.UUID

private val QUESTION_KINDS = listOf("SHORT_TEXT", "LONG_TEXT", "CHOICE", "RATING", "CHECKBOX")

@Composable
fun FormsScreen(
    suiteRepository: SuiteRepository,
    onNavigateBack: () -> Unit
) {
    val colors = LocalMonoColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val adapter = remember { suiteRepository.moshi.adapter(FormDocumentData::class.java) }
    val workspaces by suiteRepository.observeWorkspaces("FORMS").collectAsStateWithLifecycle(initialValue = emptyList())

    BackHandler(onBack = onNavigateBack)

    var selectedWsId by remember { mutableStateOf<String?>(null) }
    var activeTab by remember { mutableIntStateOf(0) } // 0=Build, 1=Respond, 2=Results
    var showAddQuestion by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    val draftAnswers = remember { mutableStateMapOf<String, String>() }

    LaunchedEffect(workspaces) {
        if (workspaces.isEmpty()) {
            suiteRepository.upsertWorkspace(
                SuiteWorkspaceEntity(
                    id = UUID.randomUUID().toString(),
                    appType = "FORMS",
                    title = "Feedback Survey",
                    updatedAt = System.currentTimeMillis(),
                    payloadJson = adapter.toJson(FormDocumentData(description = "Local offline questionnaire"))
                )
            )
        } else if (selectedWsId == null || workspaces.none { it.id == selectedWsId }) {
            selectedWsId = workspaces.first().id
        }
    }

    val currentWs = workspaces.find { it.id == selectedWsId }
    val formData = remember(currentWs) {
        currentWs?.let { runCatching { adapter.fromJson(it.payloadJson) }.getOrNull() } ?: FormDocumentData()
    }

    fun saveForm(newData: FormDocumentData) {
        val ws = currentWs ?: return
        scope.launch {
            suiteRepository.upsertWorkspace(
                ws.copy(updatedAt = System.currentTimeMillis(), payloadJson = adapter.toJson(newData))
            )
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            val csv = buildString {
                val headers = listOf("SubmissionId", "SubmittedAt") + formData.questions.map { it.prompt }
                appendLine(headers.joinToString(",") { escapeCsvCell(it) })
                formData.responses.forEach { sub ->
                    val row = listOf(sub.id, sub.submittedAt.toString()) + formData.questions.map { q -> sub.answers[q.id].orEmpty() }
                    appendLine(row.joinToString(",") { escapeCsvCell(it) })
                }
            }
            statusBanner = if (writeTextToUri(context, uri, csv)) "Exported ${formData.responses.size} response(s) to CSV." else "Export failed."
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(colors.background)) {
        SuiteTopBar(
            title = "Mono Forms",
            subtitle = "${currentWs?.title ?: "Form"} • ${formData.responses.size} response(s)",
            onNavigateBack = onNavigateBack,
            backTestTag = "forms_back_button"
        ) {
            IconButton(onClick = { exportCsvLauncher.launch("${currentWs?.title ?: "Form"}_Responses.csv") }) {
                Icon(Icons.Outlined.Download, contentDescription = "Export CSV", tint = colors.primaryText)
            }
        }

        WorkspaceSelectorStrip(
            workspaces = workspaces,
            selectedId = currentWs?.id,
            newLabel = "New Form",
            onSelect = {
                selectedWsId = it.id
                draftAnswers.clear()
            },
            onCreate = { name ->
                val id = UUID.randomUUID().toString()
                scope.launch {
                    suiteRepository.upsertWorkspace(
                        SuiteWorkspaceEntity(id, "FORMS", name, System.currentTimeMillis(), adapter.toJson(FormDocumentData()))
                    )
                    selectedWsId = id
                    draftAnswers.clear()
                }
            },
            onDeleteCurrent = { ws -> scope.launch { suiteRepository.deleteWorkspace(ws.id) } }
        )

        if (statusBanner != null) {
            MonoSurfaceCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                borderColor = colors.accent.copy(alpha = 0.4f)
            ) {
                Text(statusBanner!!, style = MaterialTheme.typography.bodySmall, color = colors.primaryText, modifier = Modifier.padding(10.dp))
            }
        }

        TabRow(selectedTabIndex = activeTab, containerColor = colors.secondaryBackground, contentColor = colors.accent) {
            Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Build (${formData.questions.size})") })
            Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Respond") })
            Tab(selected = activeTab == 2, onClick = { activeTab = 2 }, text = { Text("Results (${formData.responses.size})") })
        }

        when (activeTab) {
            0 -> {
                Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Button(
                            onClick = { showAddQuestion = true },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                            modifier = Modifier.testTag("forms_add_question_button")
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Add Question")
                        }
                    }
                    if (formData.questions.isEmpty()) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            MonoEmptyState(
                                icon = Icons.Outlined.Poll,
                                title = "Form has no questions",
                                subtitle = "Add text, choice, rating, or checkbox fields and collect offline responses.",
                                actionLabel = "Add Question",
                                onAction = { showAddQuestion = true }
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f).padding(horizontal = 14.dp),
                            contentPadding = PaddingValues(bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(formData.questions, key = { it.id }) { q ->
                                MonoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(q.prompt + if (q.required) " *" else "", style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                MonoTagChip(label = q.kind, accent = colors.accent)
                                                if (q.required) MonoTagChip(label = "REQUIRED", accent = colors.warning)
                                            }
                                        }
                                        IconButton(onClick = {
                                            saveForm(formData.copy(questions = formData.questions.filterNot { it.id == q.id }))
                                        }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete question", tint = colors.secondaryText)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                LazyColumn(
                    modifier = Modifier.weight(1f).padding(horizontal = 14.dp),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (formData.questions.isEmpty()) {
                        item {
                            Text("Switch to Build to add questions first.", style = MaterialTheme.typography.bodyMedium, color = colors.secondaryText)
                        }
                    } else {
                        items(formData.questions, key = { it.id }) { q ->
                            MonoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(q.prompt + if (q.required) " *" else "", style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                                    when (q.kind) {
                                        "SHORT_TEXT" -> OutlinedTextField(
                                            value = draftAnswers[q.id].orEmpty(),
                                            onValueChange = { draftAnswers[q.id] = it },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        "LONG_TEXT" -> OutlinedTextField(
                                            value = draftAnswers[q.id].orEmpty(),
                                            onValueChange = { draftAnswers[q.id] = it },
                                            minLines = 3,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        "CHOICE" -> Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            q.options.forEach { opt ->
                                                FilterChip(
                                                    selected = draftAnswers[q.id] == opt,
                                                    onClick = { draftAnswers[q.id] = opt },
                                                    label = { Text(opt) }
                                                )
                                            }
                                        }
                                        "RATING" -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            (1..5).forEach { r ->
                                                FilterChip(
                                                    selected = draftAnswers[q.id] == r.toString(),
                                                    onClick = { draftAnswers[q.id] = r.toString() },
                                                    label = { Text("$r ★") }
                                                )
                                            }
                                        }
                                        "CHECKBOX" -> Row(verticalAlignment = Alignment.CenterVertically) {
                                            val checked = draftAnswers[q.id] == "Yes"
                                            Checkbox(checked = checked, onCheckedChange = { draftAnswers[q.id] = if (it) "Yes" else "No" })
                                            Text(if (checked) "Yes" else "No", style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            Button(
                                onClick = {
                                    val missing = formData.questions.firstOrNull { it.required && draftAnswers[it.id].isNullOrBlank() }
                                    if (missing != null) {
                                        statusBanner = "Please complete required field: ${missing.prompt}"
                                    } else {
                                        val submission = FormSubmission(answers = draftAnswers.toMap())
                                        saveForm(formData.copy(responses = formData.responses + submission))
                                        draftAnswers.clear()
                                        statusBanner = "Response recorded locally."
                                        activeTab = 2
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Submit Offline Response") }
                        }
                    }
                }
            }
            2 -> {
                LazyColumn(
                    modifier = Modifier.weight(1f).padding(horizontal = 14.dp),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (formData.responses.isEmpty()) {
                        item {
                            Text("No responses yet. Use the Respond tab to collect local submissions.", style = MaterialTheme.typography.bodyMedium, color = colors.secondaryText)
                        }
                    } else {
                        items(formData.questions, key = { it.id }) { q ->
                            val vals = formData.responses.mapNotNull { it.answers[q.id]?.takeIf(String::isNotBlank) }
                            MonoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(q.prompt, style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                                    if (q.kind == "RATING") {
                                        val avg = vals.mapNotNull { it.toDoubleOrNull() }.average().takeIf { !it.isNaN() } ?: 0.0
                                        Text("Average rating: ${"%.2f".format(avg)} (${vals.size} votes)", style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoCodeFont), color = colors.accent)
                                    } else {
                                        val counts = vals.groupingBy { it }.eachCount()
                                        counts.entries.take(5).forEach { (ans, cnt) ->
                                            Text("• $ans: $cnt", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddQuestion) {
        var prompt by remember { mutableStateOf("") }
        var kind by remember { mutableStateOf("SHORT_TEXT") }
        var optionsCsv by remember { mutableStateOf("Option A, Option B, Option C") }
        var required by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAddQuestion = false },
            title = { Text("New Question") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()).imePadding(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = prompt, onValueChange = { prompt = it }, label = { Text("Question prompt") }, modifier = Modifier.fillMaxWidth())
                    Text("FIELD TYPE", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        QUESTION_KINDS.forEach { k ->
                            FilterChip(selected = kind == k, onClick = { kind = k }, label = { Text(k) })
                        }
                    }
                    if (kind == "CHOICE") {
                        OutlinedTextField(
                            value = optionsCsv,
                            onValueChange = { optionsCsv = it },
                            label = { Text("Choices (comma-separated)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = required, onCheckedChange = { required = it })
                        Text("Required field")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (prompt.isNotBlank()) {
                            val opts = optionsCsv.split(',').map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf("Option 1", "Option 2") }
                            val q = FormQuestion(prompt = prompt.trim(), kind = kind, options = opts, required = required)
                            saveForm(formData.copy(questions = formData.questions + q))
                            showAddQuestion = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAddQuestion = false }) { Text("Cancel") } }
        )
    }
}
