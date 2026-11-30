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
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Poll
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.ViewKanban
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.monooffice.core.designsystem.MonoSurfaceCard
import com.example.monooffice.core.designsystem.MonoTagChip

data class MonoAppDescriptor(
    val id: String,
    val name: String,
    val description: String,
    val category: String,
    val icon: ImageVector,
    val isAvailableNow: Boolean,
    val roadmapNote: String = ""
)

@Composable
fun AppLauncherScreen(
    onLaunchApp: (String) -> Unit
) {
    val colors = LocalMonoColors.current
    var roadmapDialogApp by remember { mutableStateOf<MonoAppDescriptor?>(null) }

    val apps = remember {
        listOf(
            // DOCUMENTS
            MonoAppDescriptor("writer", "Mono Writer", "Offline word processor (.modoc, ODT, DOCX, PDF)", "DOCUMENTS", Icons.Outlined.Description, true),
            MonoAppDescriptor("sheets", "Mono Sheets", "Virtualized spreadsheets & formula engine (.mosheet, CSV)", "DOCUMENTS", Icons.Outlined.TableChart, true),
            MonoAppDescriptor("slides", "Mono Slides", "Slide deck editor & presenter mode (.moslide)", "DOCUMENTS", Icons.Outlined.Slideshow, true),
            MonoAppDescriptor("notebook", "Mono Notebook", "Sections, pages, checklists & ink canvas (.monote)", "DOCUMENTS", Icons.Outlined.EditNote, true),
            MonoAppDescriptor("pdf", "Mono PDF", "Local PDF reader, zoom & freehand annotation overlay", "DOCUMENTS", Icons.Outlined.PictureAsPdf, true),
            MonoAppDescriptor("publisher", "Mono Publisher", "Page-based brochures & print layouts", "DOCUMENTS", Icons.Outlined.Newspaper, false, "Scheduled for Phase 5 of the MonoOffice roadmap."),

            // ORGANIZATION & MATH
            MonoAppDescriptor("tasks", "Mono Tasks", "Local SQLite task lists, priorities & categories", "ORGANIZATION", Icons.Outlined.CheckBox, true),
            MonoAppDescriptor("planner", "Mono Planner", "Offline Kanban boards & milestones", "ORGANIZATION", Icons.Outlined.ViewKanban, false, "Scheduled for Phase 5 of the MonoOffice roadmap."),
            MonoAppDescriptor("project", "Mono Project", "Gantt charts & critical-path scheduling", "ORGANIZATION", Icons.Outlined.Timeline, false, "Scheduled for Phase 5 of the MonoOffice roadmap."),
            MonoAppDescriptor("forms", "Mono Forms", "Offline survey builder & CSV export", "ORGANIZATION", Icons.Outlined.Poll, false, "Scheduled for Phase 5 of the MonoOffice roadmap."),

            // DESIGN & MATH
            MonoAppDescriptor("math", "Mono Math", "Scientific calculator, function plotter & unit converter", "DESIGN & MATH", Icons.Outlined.Calculate, true),
            MonoAppDescriptor("draw", "Mono Draw", "Flowcharts, UML & SVG diagramming", "DESIGN & MATH", Icons.Outlined.Draw, false, "Scheduled for Phase 5 of the MonoOffice roadmap."),
            MonoAppDescriptor("whiteboard", "Mono Whiteboard", "Infinite canvas, sticky notes & mind maps", "DESIGN & MATH", Icons.Outlined.Brush, false, "Scheduled for Phase 5 of the MonoOffice roadmap."),

            // COMMUNICATION
            MonoAppDescriptor("mail", "Mono Mail", "Offline-first IMAP/SMTP client with local outbox", "COMMUNICATION", Icons.Outlined.MailOutline, false, "Scheduled for Phase 5 (isolated optional mail transport)."),
            MonoAppDescriptor("calendar", "Mono Calendar", "Local calendars, agenda & ICS import/export", "COMMUNICATION", Icons.Outlined.CalendarMonth, false, "Scheduled for Phase 5 of the MonoOffice roadmap."),
            MonoAppDescriptor("contacts", "Mono Contacts", "Local address book & vCard import/export", "COMMUNICATION", Icons.Outlined.Contacts, false, "Scheduled for Phase 5 of the MonoOffice roadmap."),

            // UTILITIES
            MonoAppDescriptor("files", "Mono Files", "Folders, SAF import/export, trash & local storage", "UTILITIES", Icons.Outlined.FolderOpen, true),
            MonoAppDescriptor("database", "Mono Database", "Local SQLite schema builder & SQL runner", "UTILITIES", Icons.Outlined.Storage, false, "Scheduled for Phase 5 of the MonoOffice roadmap."),
            MonoAppDescriptor("automate", "Mono Automate", "Sandboxed local workflow automation", "UTILITIES", Icons.Outlined.AutoMode, false, "Scheduled for Phase 5 of the MonoOffice roadmap.")
        )
    }

    val grouped = remember(apps) { apps.groupBy { it.category } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Column {
                Text(
                    text = "MonoOffice Suite",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.primaryText
                )
                Text(
                    text = "All applications operate 100% locally with zero ads or subscriptions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText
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
                            onClick = {
                                if (app.isAvailableNow) onLaunchApp(app.id)
                                else roadmapDialogApp = app
                            },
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
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(accent.copy(alpha = if (app.isAvailableNow) 0.16f else 0.07f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = app.icon,
                                        contentDescription = null,
                                        tint = if (app.isAvailableNow) accent else colors.disabledText,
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
                                            color = if (app.isAvailableNow) colors.primaryText else colors.secondaryText
                                        )
                                        MonoTagChip(
                                            label = if (app.isAvailableNow) "READY" else "ROADMAP",
                                            accent = if (app.isAvailableNow) accent else colors.disabledText
                                        )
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

    roadmapDialogApp?.let { app ->
        AlertDialog(
            onDismissRequest = { roadmapDialogApp = null },
            title = { Text(app.name) },
            text = {
                Text(
                    text = "${app.description}\n\nStatus: ${app.roadmapNote}\n\nMonoOffice builds each engine from scratch with zero fake screens or mock behavior.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = { roadmapDialogApp = null }) { Text("OK") }
            }
        )
    }
}

@Composable
private fun appAccentColor(id: String): Color {
    val colors = LocalMonoColors.current
    return when (id) {
        "writer" -> colors.writerAccent
        "sheets" -> colors.sheetsAccent
        "slides" -> colors.slidesAccent
        "notebook" -> colors.notebookAccent
        "pdf" -> colors.pdfAccent
        "tasks" -> colors.tasksAccent
        "math" -> colors.mathAccent
        "files" -> colors.filesAccent
        else -> colors.secondaryText
    }
}
