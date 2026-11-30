package com.example.monooffice.features.suite

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ViewKanban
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.monooffice.core.database.PlannerBoardData
import com.example.monooffice.core.database.PlannerCard
import com.example.monooffice.core.database.SuiteRepository
import com.example.monooffice.core.database.SuiteWorkspaceEntity
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoEmptyState
import com.example.monooffice.core.designsystem.MonoSurfaceCard
import com.example.monooffice.core.designsystem.MonoTagChip
import kotlinx.coroutines.launch
import java.util.UUID

private val KANBAN_COLUMNS = listOf(
    "TODO" to "To Do",
    "IN_PROGRESS" to "In Progress",
    "REVIEW" to "Review",
    "DONE" to "Done"
)

@Composable
fun PlannerScreen(
    suiteRepository: SuiteRepository,
    onNavigateBack: () -> Unit
) {
    val colors = LocalMonoColors.current
    val scope = rememberCoroutineScope()
    val adapter = remember { suiteRepository.moshi.adapter(PlannerBoardData::class.java) }
    val workspaces by suiteRepository.observeWorkspaces("PLANNER").collectAsStateWithLifecycle(initialValue = emptyList())

    BackHandler(onBack = onNavigateBack)

    var selectedWsId by remember { mutableStateOf<String?>(null) }
    var activeMobileCol by remember { mutableStateOf("TODO") }
    var editingCard by remember { mutableStateOf<PlannerCard?>(null) }
    var showCardDialog by remember { mutableStateOf(false) }

    LaunchedEffect(workspaces) {
        if (workspaces.isEmpty()) {
            suiteRepository.upsertWorkspace(
                SuiteWorkspaceEntity(
                    id = UUID.randomUUID().toString(),
                    appType = "PLANNER",
                    title = "Main Board",
                    updatedAt = System.currentTimeMillis(),
                    payloadJson = adapter.toJson(PlannerBoardData())
                )
            )
        } else if (selectedWsId == null || workspaces.none { it.id == selectedWsId }) {
            selectedWsId = workspaces.first().id
        }
    }

    val currentWs = workspaces.find { it.id == selectedWsId }
    val boardData = remember(currentWs) {
        currentWs?.let { runCatching { adapter.fromJson(it.payloadJson) }.getOrNull() } ?: PlannerBoardData()
    }

    fun saveBoard(newData: PlannerBoardData) {
        val ws = currentWs ?: return
        scope.launch {
            suiteRepository.upsertWorkspace(
                ws.copy(updatedAt = System.currentTimeMillis(), payloadJson = adapter.toJson(newData))
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            SuiteTopBar(
                title = "Mono Planner",
                subtitle = "${currentWs?.title ?: "Board"} • ${boardData.cards.size} card(s)",
                onNavigateBack = onNavigateBack,
                backTestTag = "planner_back_button"
            )

            WorkspaceSelectorStrip(
                workspaces = workspaces,
                selectedId = currentWs?.id,
                newLabel = "New Board",
                onSelect = { selectedWsId = it.id },
                onCreate = { name ->
                    val id = UUID.randomUUID().toString()
                    scope.launch {
                        suiteRepository.upsertWorkspace(
                            SuiteWorkspaceEntity(id, "PLANNER", name, System.currentTimeMillis(), adapter.toJson(PlannerBoardData()))
                        )
                        selectedWsId = id
                    }
                },
                onDeleteCurrent = { ws ->
                    scope.launch { suiteRepository.deleteWorkspace(ws.id) }
                }
            )

            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val isWide = maxWidth >= 700.dp

                if (isWide) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        KANBAN_COLUMNS.forEach { (colKey, colLabel) ->
                            val colCards = boardData.cards.filter { it.column == colKey }
                            MonoSurfaceCard(modifier = Modifier.width(280.dp).fillMaxHeight()) {
                                Column(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                                    Text(
                                        "$colLabel (${colCards.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.primaryText,
                                        modifier = Modifier.padding(bottom = 8.dp)
                                    )
                                    PlannerColumnCards(
                                        cards = colCards,
                                        onEdit = { editingCard = it; showCardDialog = true },
                                        onMoveColumn = { card, dir ->
                                            val idx = KANBAN_COLUMNS.indexOfFirst { it.first == card.column }
                                            val nextIdx = (idx + dir).coerceIn(0, KANBAN_COLUMNS.lastIndex)
                                            val nextCol = KANBAN_COLUMNS[nextIdx].first
                                            saveBoard(boardData.copy(cards = boardData.cards.map { if (it.id == card.id) it.copy(column = nextCol) else it }))
                                        },
                                        onDelete = { card ->
                                            saveBoard(boardData.copy(cards = boardData.cards.filterNot { it.id == card.id }))
                                        },
                                        onAddHere = {
                                            activeMobileCol = colKey
                                            editingCard = null
                                            showCardDialog = true
                                        }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 14.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            KANBAN_COLUMNS.forEach { (colKey, colLabel) ->
                                val count = boardData.cards.count { it.column == colKey }
                                FilterChip(
                                    selected = activeMobileCol == colKey,
                                    onClick = { activeMobileCol = colKey },
                                    label = { Text("$colLabel ($count)") }
                                )
                            }
                        }
                        val colCards = boardData.cards.filter { it.column == activeMobileCol }
                        Box(modifier = Modifier.weight(1f).padding(horizontal = 14.dp)) {
                            PlannerColumnCards(
                                cards = colCards,
                                onEdit = { editingCard = it; showCardDialog = true },
                                onMoveColumn = { card, dir ->
                                    val idx = KANBAN_COLUMNS.indexOfFirst { it.first == card.column }
                                    val nextIdx = (idx + dir).coerceIn(0, KANBAN_COLUMNS.lastIndex)
                                    val nextCol = KANBAN_COLUMNS[nextIdx].first
                                    saveBoard(boardData.copy(cards = boardData.cards.map { if (it.id == card.id) it.copy(column = nextCol) else it }))
                                },
                                onDelete = { card ->
                                    saveBoard(boardData.copy(cards = boardData.cards.filterNot { it.id == card.id }))
                                },
                                onAddHere = {
                                    editingCard = null
                                    showCardDialog = true
                                }
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingCard = null
                showCardDialog = true
            },
            containerColor = colors.accent,
            contentColor = colors.onAccent,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("planner_add_fab")
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "Add Kanban card")
        }
    }

    if (showCardDialog) {
        var title by remember { mutableStateOf(editingCard?.title ?: "") }
        var desc by remember { mutableStateOf(editingCard?.description ?: "") }
        var prio by remember { mutableStateOf(editingCard?.priority ?: "Medium") }
        var due by remember { mutableStateOf(editingCard?.dueDate ?: "") }
        var label by remember { mutableStateOf(editingCard?.label ?: "General") }
        var col by remember { mutableStateOf(editingCard?.column ?: activeMobileCol) }

        AlertDialog(
            onDismissRequest = { showCardDialog = false },
            title = { Text(if (editingCard == null) "New Kanban Card" else "Edit Card") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()).imePadding(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Card title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = due, onValueChange = { due = it }, label = { Text("Due date") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("PRIORITY", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Low", "Medium", "High").forEach { p ->
                            FilterChip(selected = prio == p, onClick = { prio = p }, label = { Text(p) })
                        }
                    }
                    Text("COLUMN", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        KANBAN_COLUMNS.forEach { (k, lbl) ->
                            FilterChip(selected = col == k, onClick = { col = k }, label = { Text(lbl) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            val card = PlannerCard(
                                id = editingCard?.id ?: UUID.randomUUID().toString(),
                                title = title.trim(),
                                description = desc.trim(),
                                column = col,
                                priority = prio,
                                dueDate = due.trim(),
                                label = label.trim().ifEmpty { "General" }
                            )
                            val updated = if (editingCard == null) boardData.cards + card else boardData.cards.map { if (it.id == card.id) card else it }
                            saveBoard(boardData.copy(cards = updated))
                            showCardDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showCardDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun PlannerColumnCards(
    cards: List<PlannerCard>,
    onEdit: (PlannerCard) -> Unit,
    onMoveColumn: (PlannerCard, Int) -> Unit,
    onDelete: (PlannerCard) -> Unit,
    onAddHere: () -> Unit
) {
    val colors = LocalMonoColors.current
    if (cards.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            MonoEmptyState(
                icon = Icons.Outlined.ViewKanban,
                title = "Empty column",
                subtitle = "Add cards or move items here.",
                actionLabel = "Add Card",
                onAction = onAddHere
            )
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 4.dp, bottom = 84.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(cards, key = { it.id }) { card ->
                val prioAccent = when (card.priority) {
                    "High" -> colors.danger
                    "Medium" -> colors.warning
                    else -> colors.success
                }
                val colIdx = KANBAN_COLUMNS.indexOfFirst { it.first == card.column }
                MonoSurfaceCard(onClick = { onEdit(card) }, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(card.title, style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                        if (card.description.isNotBlank()) {
                            Text(card.description, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MonoTagChip(label = card.priority, accent = prioAccent)
                            MonoTagChip(label = card.label, accent = colors.accent)
                            if (card.dueDate.isNotBlank()) MonoTagChip(label = card.dueDate, accent = colors.secondaryText)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row {
                                IconButton(
                                    enabled = colIdx > 0,
                                    onClick = { onMoveColumn(card, -1) }
                                ) {
                                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Move left", tint = if (colIdx > 0) colors.primaryText else colors.disabledText)
                                }
                                IconButton(
                                    enabled = colIdx < KANBAN_COLUMNS.lastIndex,
                                    onClick = { onMoveColumn(card, 1) }
                                ) {
                                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Move right", tint = if (colIdx < KANBAN_COLUMNS.lastIndex) colors.primaryText else colors.disabledText)
                                }
                            }
                            IconButton(onClick = { onDelete(card) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete card", tint = colors.secondaryText, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
