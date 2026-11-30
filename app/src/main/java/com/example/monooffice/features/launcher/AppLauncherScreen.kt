package com.example.monooffice.features.launcher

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoMode
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Poll
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.ViewKanban
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.LocalMonoStyle
import com.example.monooffice.core.designsystem.MonoSurfaceCard
import com.example.monooffice.core.designsystem.MonoTagChip

data class MonoAppDescriptor(
    val id: String,
    val name: String,
    val description: String,
    val category: String,
    val icon: ImageVector,
    val isAvailableNow: Boolean = true
)

@Composable
fun AppLauncherScreen(
    onLaunchApp: (String) -> Unit
) {
    val colors = LocalMonoColors.current
    val style = LocalMonoStyle.current
    var searchQuery by remember { mutableStateOf("") }

    val apps = remember {
        listOf(
            // DOCUMENTS
            MonoAppDescriptor("writer", "Mono Writer", "Offline word processor (.modoc, ODT, DOCX, PDF)", "DOCUMENTS", Icons.Outlined.Description),
            MonoAppDescriptor("sheets", "Mono Sheets", "Virtualized spreadsheets & formula engine (.mosheet, CSV)", "DOCUMENTS", Icons.Outlined.TableChart),
            MonoAppDescriptor("slides", "Mono Slides", "Slide deck editor & presenter mode (.moslide)", "DOCUMENTS", Icons.Outlined.Slideshow),
            MonoAppDescriptor("notebook", "Mono Notebook", "Sections, pages, checklists & ink canvas (.monote)", "DOCUMENTS", Icons.Outlined.EditNote),
            MonoAppDescriptor("pdf", "Mono PDF", "Local PDF reader, zoom & freehand annotation overlay", "DOCUMENTS", Icons.Outlined.PictureAsPdf),
            MonoAppDescriptor("publisher", "Mono Publisher", "Flyers, brochures, newsletters & local PDF export", "DOCUMENTS", Icons.Outlined.Newspaper),
            MonoAppDescriptor("loop", "Mono Loop", "Modular block workspace pages, callouts & checklists", "DOCUMENTS", Icons.Outlined.ViewAgenda),

            // ORGANIZATION
            MonoAppDescriptor("tasks", "Mono Tasks", "Local SQLite task lists, priorities & categories", "ORGANIZATION", Icons.Outlined.CheckBox),
            MonoAppDescriptor("planner", "Mono Planner", "Offline Kanban boards, columns & priority cards", "ORGANIZATION", Icons.Outlined.ViewKanban),
            MonoAppDescriptor("project", "Mono Project", "Gantt charts, milestones & task dependencies", "ORGANIZATION", Icons.Outlined.Timeline),
            MonoAppDescriptor("forms", "Mono Forms", "Offline survey builder, response capture & CSV export", "ORGANIZATION", Icons.Outlined.Poll),

            // DESIGN & MATH
            MonoAppDescriptor("math", "Mono Math", "Scientific calculator, function plotter & unit converter", "DESIGN & MATH", Icons.Outlined.Calculate),
            MonoAppDescriptor("draw", "Mono Draw", "Flowcharts, org charts, mind maps, SVG & PNG export", "DESIGN & MATH", Icons.Outlined.Draw),
            MonoAppDescriptor("whiteboard", "Mono Whiteboard", "Sticky notes & freehand ink brainstorming canvas", "DESIGN & MATH", Icons.Outlined.Brush),

            // COMMUNICATION
            MonoAppDescriptor("mail", "Mono Mail", "Offline mailbox, drafts, outbox & .eml import/export", "COMMUNICATION", Icons.Outlined.MailOutline),
            MonoAppDescriptor("calendar", "Mono Calendar", "Month grid, agenda, recurrence & .ics import/export", "COMMUNICATION", Icons.Outlined.CalendarMonth),
            MonoAppDescriptor("contacts", "Mono Contacts", "Local address book, groups & .vcf vCard import/export", "COMMUNICATION", Icons.Outlined.Contacts),

            // UTILITIES
            MonoAppDescriptor("files", "Mono Files", "Folders, SAF import/export, trash & local storage", "UTILITIES", Icons.Outlined.FolderOpen),
            MonoAppDescriptor("database", "Mono Database", "Isolated SQLite table builder, SQL runner & CSV export", "UTILITIES", Icons.Outlined.Storage),
            MonoAppDescriptor("automate", "Mono Automate", "Sandboxed local workflows & backup automation", "UTILITIES", Icons.Outlined.AutoMode)
        )
    }

    val filteredApps = remember(apps, searchQuery) {
        if (searchQuery.isBlank()) apps
        else apps.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.description.contains(searchQuery, ignoreCase = true) ||
                it.category.contains(searchQuery, ignoreCase = true)
        }
    }

    val grouped = remember(filteredApps) { filteredApps.groupBy { it.category } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column {
                    Text(
                        text = "MonoOffice Suite (${apps.size} Apps)",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.primaryText
                    )
                    Text(
                        text = "Every Microsoft 365 & Office workflow, 100% local and free forever.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                }
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search all 20 suite apps...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(style.buttonRadius),
                    modifier = Modifier.fillMaxWidth().testTag("launcher_search_input")
                )
            }
        }

        grouped.forEach { (category, categoryApps) ->
            item(key = category) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = category,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.secondaryText
                    )
                    categoryApps.forEach { app ->
                        val accent = appAccentColor(app.id)
                        MonoSurfaceCard(
                            onClick = { onLaunchApp(app.id) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("launcher_app_${app.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(style.buttonRadius))
                                        .background(accent.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = app.icon,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = app.name,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = colors.primaryText
                                        )
                                        MonoTagChip(label = "READY", accent = accent)
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = app.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.secondaryText,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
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

@Composable
private fun appAccentColor(id: String): Color {
    val colors = LocalMonoColors.current
    return when (id) {
        "writer", "mail", "loop" -> colors.writerAccent
        "sheets", "project", "database" -> colors.sheetsAccent
        "slides", "publisher", "forms" -> colors.slidesAccent
        "notebook", "whiteboard", "automate" -> colors.notebookAccent
        "pdf" -> colors.pdfAccent
        "tasks", "planner", "calendar" -> colors.tasksAccent
        "math", "draw" -> colors.mathAccent
        "files", "contacts" -> colors.filesAccent
        else -> colors.accent
    }
}
