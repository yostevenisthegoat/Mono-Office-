package com.example.monooffice.features.tasks

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.monooffice.core.database.MonoRepository
import com.example.monooffice.core.database.TaskEntity
import com.example.monooffice.core.database.TaskPriority
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoEmptyState
import com.example.monooffice.core.designsystem.MonoSurfaceCard
import com.example.monooffice.core.designsystem.MonoTagChip
import kotlinx.coroutines.launch
import java.util.UUID

private enum class TaskFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    DONE("Completed")
}

@Composable
fun TasksScreen(
    repository: MonoRepository,
    onNavigateBack: () -> Unit
) {
    val colors = LocalMonoColors.current
    val scope = rememberCoroutineScope()
    val tasks by repository.tasks.collectAsStateWithLifecycle(initialValue = emptyList())
    var filter by remember { mutableStateOf(TaskFilter.ALL) }
    var showAddDialog by remember { mutableStateOf(false) }

    BackHandler(onBack = onNavigateBack)

    val visibleTasks = remember(tasks, filter) {
        when (filter) {
            TaskFilter.ALL -> tasks
            TaskFilter.ACTIVE -> tasks.filter { !it.isCompleted }
            TaskFilter.DONE -> tasks.filter { it.isCompleted }
        }
    }
    val completedCount = tasks.count { it.isCompleted }
    val progress = if (tasks.isEmpty()) 0f else completedCount.toFloat() / tasks.size

    Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            Surface(color = colors.secondaryBackground, border = BorderStroke(1.dp, colors.border)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("tasks_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = colors.primaryText)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Mono Tasks", style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                        Text("$completedCount of ${tasks.size} completed", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                    }
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(3.dp),
                color = colors.tasksAccent,
                trackColor = colors.border
            )

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TaskFilter.entries.forEach { f ->
                    FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(f.label) })
                }
            }

            if (visibleTasks.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    MonoEmptyState(
                        icon = Icons.Outlined.CheckBox,
                        title = "No tasks here",
                        subtitle = "Tasks are stored locally in SQLite with zero cloud sync.",
                        actionLabel = "Add Task",
                        onAction = { showAddDialog = true }
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(visibleTasks, key = { it.id }) { task ->
                        val prioColor = when (task.priority) {
                            TaskPriority.HIGH.name -> colors.danger
                            TaskPriority.MEDIUM.name -> colors.warning
                            else -> colors.tasksAccent
                        }
                        MonoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = task.isCompleted,
                                    onCheckedChange = { done ->
                                        scope.launch { repository.toggleTask(task.id, done) }
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = task.title,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null
                                        ),
                                        color = if (task.isCompleted) colors.disabledText else colors.primaryText
                                    )
                                    if (task.notes.isNotBlank()) {
                                        Text(task.notes, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        MonoTagChip(label = task.priority, accent = prioColor)
                                        MonoTagChip(label = task.category, accent = colors.secondaryText)
                                        if (task.dueDateLabel.isNotBlank()) {
                                            MonoTagChip(label = task.dueDateLabel, accent = colors.accent)
                                        }
                                    }
                                }
                                IconButton(onClick = { scope.launch { repository.deleteTask(task.id) } }) {
                                    Icon(Icons.Outlined.Delete, "Delete task", tint = colors.secondaryText, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = colors.tasksAccent,
            contentColor = colors.onAccent,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("tasks_add_fab")
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "New task")
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("General") }
        var due by remember { mutableStateOf("") }
        var prio by remember { mutableStateOf(TaskPriority.MEDIUM) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("New Local Task") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Task title") }, singleLine = true)
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes (optional)") })
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true)
                    OutlinedTextField(value = due, onValueChange = { due = it }, label = { Text("Due date (e.g. Tomorrow)") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TaskPriority.entries.forEach { p ->
                            FilterChip(selected = prio == p, onClick = { prio = p }, label = { Text(p.label) })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (title.isNotBlank()) {
                        scope.launch {
                            repository.upsertTask(
                                TaskEntity(
                                    id = UUID.randomUUID().toString(),
                                    title = title.trim(),
                                    notes = notes.trim(),
                                    category = category.trim().ifEmpty { "General" },
                                    priority = prio.name,
                                    dueDateLabel = due.trim()
                                )
                            )
                        }
                        showAddDialog = false
                    }
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
    }
}
