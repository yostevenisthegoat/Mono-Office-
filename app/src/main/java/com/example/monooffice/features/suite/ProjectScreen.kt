package com.example.monooffice.features.suite

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.monooffice.core.database.ProjectScheduleData
import com.example.monooffice.core.database.ProjectTaskItem
import com.example.monooffice.core.database.SuiteRepository
import com.example.monooffice.core.database.SuiteWorkspaceEntity
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoCodeFont
import com.example.monooffice.core.designsystem.MonoEmptyState
import com.example.monooffice.core.designsystem.MonoSurfaceCard
import com.example.monooffice.core.designsystem.MonoTagChip
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.max

@Composable
fun ProjectScreen(
    suiteRepository: SuiteRepository,
    onNavigateBack: () -> Unit
) {
    val colors = LocalMonoColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val adapter = remember { suiteRepository.moshi.adapter(ProjectScheduleData::class.java) }
    val workspaces by suiteRepository.observeWorkspaces("PROJECT").collectAsStateWithLifecycle(initialValue = emptyList())

    BackHandler(onBack = onNavigateBack)

    var selectedWsId by remember { mutableStateOf<String?>(null) }
    var editingTask by remember { mutableStateOf<ProjectTaskItem?>(null) }
    var showTaskDialog by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(workspaces) {
        if (workspaces.isEmpty()) {
            suiteRepository.upsertWorkspace(
                SuiteWorkspaceEntity(
                    id = UUID.randomUUID().toString(),
                    appType = "PROJECT",
                    title = "Roadmap Plan",
                    updatedAt = System.currentTimeMillis(),
                    payloadJson = adapter.toJson(ProjectScheduleData())
                )
            )
        } else if (selectedWsId == null || workspaces.none { it.id == selectedWsId }) {
            selectedWsId = workspaces.first().id
        }
    }

    val currentWs = workspaces.find { it.id == selectedWsId }
    val scheduleData = remember(currentWs) {
        currentWs?.let { runCatching { adapter.fromJson(it.payloadJson) }.getOrNull() } ?: ProjectScheduleData()
    }

    fun saveSchedule(newData: ProjectScheduleData) {
        val ws = currentWs ?: return
        scope.launch {
            suiteRepository.upsertWorkspace(
                ws.copy(updatedAt = System.currentTimeMillis(), payloadJson = adapter.toJson(newData))
            )
        }
    }

    val criticalIds = remember(scheduleData.tasks) {
        ProjectScheduleEngine.computeCriticalPathIds(scheduleData.tasks)
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            val csv = ProjectScheduleEngine.exportScheduleToCsv(scheduleData.tasks, criticalIds)
            statusNotice = if (writeTextToUri(context, uri, csv)) "Exported Gantt schedule CSV." else "CSV export failed."
        }
    }

    val maxDay = remember(scheduleData.tasks) {
        max(14, scheduleData.tasks.maxOfOrNull { it.startDay + it.durationDays } ?: 14)
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            SuiteTopBar(
                title = "Mono Project",
                subtitle = "${currentWs?.title ?: "Schedule"} • ${scheduleData.tasks.size} task(s)",
                onNavigateBack = onNavigateBack,
                backTestTag = "project_back_button"
            ) {
                IconButton(
                    onClick = { exportCsvLauncher.launch("${currentWs?.title ?: "Schedule"}.csv") },
                    enabled = scheduleData.tasks.isNotEmpty()
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = "Export CSV", tint = colors.primaryText)
                }
            }

            WorkspaceSelectorStrip(
                workspaces = workspaces,
                selectedId = currentWs?.id,
                newLabel = "New Project",
                onSelect = { selectedWsId = it.id },
                onCreate = { name ->
                    val id = UUID.randomUUID().toString()
                    scope.launch {
                        suiteRepository.upsertWorkspace(
                            SuiteWorkspaceEntity(id, "PROJECT", name, System.currentTimeMillis(), adapter.toJson(ProjectScheduleData()))
                        )
                        selectedWsId = id
                    }
                },
                onDeleteCurrent = { ws -> scope.launch { suiteRepository.deleteWorkspace(ws.id) } }
            )

            if (statusNotice != null) {
                Text(statusNotice!!, style = MaterialTheme.typography.labelSmall, color = colors.accent, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
            }

            if (scheduleData.tasks.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    MonoEmptyState(
                        icon = Icons.Outlined.Timeline,
                        title = "No project tasks scheduled",
                        subtitle = "Create tasks, milestones, and dependencies to render your local Gantt timeline.",
                        actionLabel = "Add Task",
                        onAction = {
                            editingTask = null
                            showTaskDialog = true
                        }
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).padding(horizontal = 14.dp),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        MonoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("GANTT TIMELINE (DAYS 1–$maxDay)", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                                    MonoTagChip(label = "Critical Path: ${criticalIds.size}", accent = colors.danger)
                                }
                                val dayWidthDp = 28.dp
                                val rowHeightDp = 34.dp
                                val totalWidth = dayWidthDp * maxDay
                                val totalHeight = (rowHeightDp * scheduleData.tasks.size).coerceAtLeast(80.dp)
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                    Column {
                                        Row {
                                            for (d in 1..maxDay) {
                                                Text(
                                                    text = "D$d",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoCodeFont),
                                                    color = colors.secondaryText,
                                                    modifier = Modifier.width(dayWidthDp)
                                                )
                                            }
                                        }
                                        Canvas(
                                            modifier = Modifier
                                                .width(totalWidth)
                                                .height(totalHeight)
                                        ) {
                                            val dayPx = dayWidthDp.toPx()
                                            val rowPx = rowHeightDp.toPx()
                                            for (d in 0..maxDay) {
                                                val x = d * dayPx
                                                drawLine(
                                                    color = colors.border,
                                                    start = Offset(x, 0f),
                                                    end = Offset(x, size.height),
                                                    strokeWidth = 1f
                                                )
                                            }
                                            val taskPositions = mutableMapOf<String, Pair<Offset, Offset>>()
                                            scheduleData.tasks.forEachIndexed { idx, t ->
                                                val startX = (t.startDay - 1).coerceAtLeast(0) * dayPx
                                                val widthPx = max(1, t.durationDays) * dayPx
                                                val topY = idx * rowPx + 6f
                                                val barH = rowPx - 12f
                                                taskPositions[t.id] = Offset(startX, topY + barH / 2f) to Offset(startX + widthPx, topY + barH / 2f)

                                                if (t.isMilestone) {
                                                    val cx = startX + dayPx / 2f
                                                    val cy = topY + barH / 2f
                                                    val r = barH * 0.48f
                                                    val path = Path().apply {
                                                        moveTo(cx, cy - r)
                                                        lineTo(cx + r, cy)
                                                        lineTo(cx, cy + r)
                                                        lineTo(cx - r, cy)
                                                        close()
                                                    }
                                                    drawPath(path, color = colors.warning)
                                                } else {
                                                    val isCritical = t.id in criticalIds
                                                    drawRoundRect(
                                                        color = if (isCritical) colors.danger.copy(alpha = 0.24f) else colors.accentSubtle,
                                                        topLeft = Offset(startX, topY),
                                                        size = Size(widthPx, barH),
                                                        cornerRadius = CornerRadius(6f, 6f)
                                                    )
                                                    val fillW = widthPx * (t.progressPercent.coerceIn(0, 100) / 100f)
                                                    if (fillW > 0f) {
                                                        drawRoundRect(
                                                            color = if (isCritical) colors.danger else colors.accent,
                                                            topLeft = Offset(startX, topY),
                                                            size = Size(fillW, barH),
                                                            cornerRadius = CornerRadius(6f, 6f)
                                                        )
                                                    }
                                                }
                                            }
                                            // Dependencies
                                            scheduleData.tasks.forEach { t ->
                                                val depId = t.dependsOnId
                                                if (depId != null) {
                                                    val fromEnd = taskPositions[depId]?.second
                                                    val toStart = taskPositions[t.id]?.first
                                                    if (fromEnd != null && toStart != null) {
                                                        drawLine(
                                                            color = colors.danger,
                                                            start = fromEnd,
                                                            end = toStart,
                                                            strokeWidth = 2.5f
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    items(scheduleData.tasks, key = { it.id }) { task ->
                        MonoSurfaceCard(
                            onClick = { editingTask = task; showTaskDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(task.name, style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                                    Text(
                                        text = "Day ${task.startDay} • ${task.durationDays}d • ${task.progressPercent}% • ${task.assignee}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoCodeFont),
                                        color = colors.secondaryText
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (task.id in criticalIds) MonoTagChip(label = "CRITICAL", accent = colors.danger)
                                        if (task.isMilestone) MonoTagChip(label = "MILESTONE", accent = colors.warning)
                                        val depName = scheduleData.tasks.find { it.id == task.dependsOnId }?.name
                                        if (depName != null) MonoTagChip(label = "After: $depName", accent = colors.danger)
                                    }
                                }
                                IconButton(onClick = {
                                    saveSchedule(scheduleData.copy(tasks = scheduleData.tasks.filterNot { it.id == task.id }))
                                }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete task", tint = colors.secondaryText)
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingTask = null
                showTaskDialog = true
            },
            containerColor = colors.accent,
            contentColor = colors.onAccent,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("project_add_fab")
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "Add project task")
        }
    }

    if (showTaskDialog) {
        var name by remember { mutableStateOf(editingTask?.name ?: "") }
        var startDayStr by remember { mutableStateOf((editingTask?.startDay ?: 1).toString()) }
        var durationStr by remember { mutableStateOf((editingTask?.durationDays ?: 3).toString()) }
        var progress by remember { mutableFloatStateOf((editingTask?.progressPercent ?: 0).toFloat()) }
        var assignee by remember { mutableStateOf(editingTask?.assignee ?: "Me") }
        var isMilestone by remember { mutableStateOf(editingTask?.isMilestone ?: false) }
        var dependsOnId by remember { mutableStateOf(editingTask?.dependsOnId) }

        AlertDialog(
            onDismissRequest = { showTaskDialog = false },
            title = { Text(if (editingTask == null) "New Project Task" else "Edit Project Task") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()).imePadding(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Task name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = startDayStr, onValueChange = { startDayStr = it.filter(Char::isDigit) }, label = { Text("Start Day") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = durationStr, onValueChange = { durationStr = it.filter(Char::isDigit) }, label = { Text("Duration (d)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = assignee, onValueChange = { assignee = it }, label = { Text("Assignee") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("Progress: ${progress.toInt()}%", style = MaterialTheme.typography.labelMedium, color = colors.primaryText)
                    Slider(value = progress, onValueChange = { progress = it }, valueRange = 0f..100f)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isMilestone, onCheckedChange = { isMilestone = it })
                        Text("Mark as Milestone", style = MaterialTheme.typography.bodyMedium)
                    }
                    val otherTasks = scheduleData.tasks.filter { it.id != editingTask?.id }
                    if (otherTasks.isNotEmpty()) {
                        Text("DEPENDS ON", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = dependsOnId == null, onClick = { dependsOnId = null }, label = { Text("None") })
                            otherTasks.forEach { other ->
                                FilterChip(
                                    selected = dependsOnId == other.id,
                                    onClick = { dependsOnId = other.id },
                                    label = { Text(other.name) }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            val item = ProjectTaskItem(
                                id = editingTask?.id ?: UUID.randomUUID().toString(),
                                name = name.trim(),
                                startDay = (startDayStr.toIntOrNull() ?: 1).coerceAtLeast(1),
                                durationDays = (durationStr.toIntOrNull() ?: 1).coerceAtLeast(1),
                                progressPercent = progress.toInt().coerceIn(0, 100),
                                assignee = assignee.trim().ifEmpty { "Me" },
                                isMilestone = isMilestone,
                                dependsOnId = dependsOnId
                            )
                            val updated = if (editingTask == null) scheduleData.tasks + item else scheduleData.tasks.map { if (it.id == item.id) item else it }
                            saveSchedule(scheduleData.copy(tasks = updated))
                            showTaskDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showTaskDialog = false }) { Text("Cancel") } }
        )
    }
}
