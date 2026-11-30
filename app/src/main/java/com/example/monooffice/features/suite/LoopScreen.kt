package com.example.monooffice.features.suite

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.monooffice.core.database.LoopBlock
import com.example.monooffice.core.database.LoopPageData
import com.example.monooffice.core.database.SuiteRepository
import com.example.monooffice.core.database.SuiteWorkspaceEntity
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoEmptyState
import com.example.monooffice.core.designsystem.MonoSurfaceCard
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun LoopScreen(
    suiteRepository: SuiteRepository,
    onNavigateBack: () -> Unit
) {
    val colors = LocalMonoColors.current
    val scope = rememberCoroutineScope()
    val adapter = remember { suiteRepository.moshi.adapter(LoopPageData::class.java) }
    val workspaces by suiteRepository.observeWorkspaces("LOOP").collectAsStateWithLifecycle(initialValue = emptyList())

    BackHandler(onBack = onNavigateBack)

    var selectedWsId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(workspaces) {
        if (workspaces.isEmpty()) {
            val starter = LoopPageData(
                blocks = listOf(
                    LoopBlock(kind = "HEADING", content = "Workspace Overview"),
                    LoopBlock(kind = "CALLOUT", content = "Modular offline blocks — organize headings, checklists, callouts, and notes."),
                    LoopBlock(kind = "CHECKLIST", content = "Review sprint deliverables", checked = false),
                    LoopBlock(kind = "TEXT", content = "Tap any block below to edit or reorder.")
                )
            )
            suiteRepository.upsertWorkspace(
                SuiteWorkspaceEntity(
                    id = UUID.randomUUID().toString(),
                    appType = "LOOP",
                    title = "Project Hub",
                    updatedAt = System.currentTimeMillis(),
                    payloadJson = adapter.toJson(starter)
                )
            )
        } else if (selectedWsId == null || workspaces.none { it.id == selectedWsId }) {
            selectedWsId = workspaces.first().id
        }
    }

    val currentWs = workspaces.find { it.id == selectedWsId }
    val pageData = remember(currentWs) {
        currentWs?.let { runCatching { adapter.fromJson(it.payloadJson) }.getOrNull() } ?: LoopPageData()
    }

    fun savePage(newData: LoopPageData) {
        val ws = currentWs ?: return
        scope.launch {
            suiteRepository.upsertWorkspace(ws.copy(updatedAt = System.currentTimeMillis(), payloadJson = adapter.toJson(newData)))
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(colors.background)) {
        SuiteTopBar(
            title = "Mono Loop",
            subtitle = "${currentWs?.title ?: "Page"} • ${pageData.blocks.size} block(s)",
            onNavigateBack = onNavigateBack,
            backTestTag = "loop_back_button"
        )

        WorkspaceSelectorStrip(
            workspaces = workspaces,
            selectedId = currentWs?.id,
            newLabel = "New Page",
            onSelect = { selectedWsId = it.id },
            onCreate = { name ->
                val id = UUID.randomUUID().toString()
                scope.launch {
                    suiteRepository.upsertWorkspace(
                        SuiteWorkspaceEntity(id, "LOOP", name, System.currentTimeMillis(), adapter.toJson(LoopPageData()))
                    )
                    selectedWsId = id
                }
            },
            onDeleteCurrent = { ws -> scope.launch { suiteRepository.deleteWorkspace(ws.id) } }
        )

        // Add Block Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(onClick = { savePage(pageData.copy(blocks = pageData.blocks + LoopBlock(kind = "HEADING", content = "New Section"))) }) {
                Icon(Icons.Outlined.Title, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Heading")
            }
            OutlinedButton(onClick = { savePage(pageData.copy(blocks = pageData.blocks + LoopBlock(kind = "TEXT", content = ""))) }) {
                Icon(Icons.Outlined.Notes, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Text")
            }
            OutlinedButton(onClick = { savePage(pageData.copy(blocks = pageData.blocks + LoopBlock(kind = "CHECKLIST", content = "Action item"))) }) {
                Icon(Icons.Outlined.CheckBox, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Checklist")
            }
            Button(
                onClick = { savePage(pageData.copy(blocks = pageData.blocks + LoopBlock(kind = "CALLOUT", content = "Important note"))) },
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
            ) {
                Icon(Icons.Outlined.Info, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Callout")
            }
        }

        if (pageData.blocks.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                MonoEmptyState(
                    icon = Icons.Outlined.ViewAgenda,
                    title = "Empty Loop page",
                    subtitle = "Compose modular pages with headings, text blocks, checklists, and callouts.",
                    actionLabel = "Add Text Block",
                    onAction = { savePage(pageData.copy(blocks = listOf(LoopBlock(kind = "TEXT", content = "")))) }
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).padding(horizontal = 14.dp),
                contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(pageData.blocks, key = { _, b -> b.id }) { idx, block ->
                    val borderColor = if (block.kind == "CALLOUT") colors.accent else null
                    MonoSurfaceCard(
                        elevated = block.kind == "CALLOUT",
                        borderColor = borderColor,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (block.kind == "CHECKLIST") {
                                    Checkbox(
                                        checked = block.checked,
                                        onCheckedChange = { chk ->
                                            val updated = pageData.blocks.map { if (it.id == block.id) it.copy(checked = chk) else it }
                                            savePage(pageData.copy(blocks = updated))
                                        }
                                    )
                                } else if (block.kind == "CALLOUT") {
                                    Icon(Icons.Outlined.Info, contentDescription = null, tint = colors.accent, modifier = Modifier.padding(end = 8.dp).size(18.dp))
                                }

                                OutlinedTextField(
                                    value = block.content,
                                    onValueChange = { txt ->
                                        val updated = pageData.blocks.map { if (it.id == block.id) it.copy(content = txt) else it }
                                        savePage(pageData.copy(blocks = updated))
                                    },
                                    textStyle = when (block.kind) {
                                        "HEADING" -> MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                        "CHECKLIST" -> MaterialTheme.typography.bodyMedium.copy(
                                            textDecoration = if (block.checked) TextDecoration.LineThrough else null
                                        )
                                        else -> MaterialTheme.typography.bodyMedium
                                    },
                                    placeholder = { Text(block.kind.lowercase().replaceFirstChar(Char::uppercase)) },
                                    modifier = Modifier.weight(1f)
                                )

                                IconButton(
                                    enabled = idx > 0,
                                    onClick = {
                                        val mutable = pageData.blocks.toMutableList()
                                        val moved = mutable.removeAt(idx)
                                        mutable.add(idx - 1, moved)
                                        savePage(pageData.copy(blocks = mutable))
                                    }
                                ) {
                                    Icon(Icons.Outlined.ArrowUpward, contentDescription = "Move up", tint = if (idx > 0) colors.primaryText else colors.disabledText, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    enabled = idx < pageData.blocks.lastIndex,
                                    onClick = {
                                        val mutable = pageData.blocks.toMutableList()
                                        val moved = mutable.removeAt(idx)
                                        mutable.add(idx + 1, moved)
                                        savePage(pageData.copy(blocks = mutable))
                                    }
                                ) {
                                    Icon(Icons.Outlined.ArrowDownward, contentDescription = "Move down", tint = if (idx < pageData.blocks.lastIndex) colors.primaryText else colors.disabledText, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = {
                                    savePage(pageData.copy(blocks = pageData.blocks.filterNot { it.id == block.id }))
                                }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete block", tint = colors.secondaryText, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
