package com.example.monooffice.features.launcher

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Poll
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.TableRows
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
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
            MonoAppDescriptor("planner", "Mono Planner", "Kanban boards, WIP limits & card checklists", "ORGANIZATION", Icons.Outlined.ViewKanban),
            MonoAppDescriptor("lists", "Mono Lists", "Custom typed databases with Grid, Board & Gallery views", "ORGANIZATION", Icons.Outlined.TableRows),
            MonoAppDescriptor("project", "Mono Project", "Gantt charts, critical path, milestones & CSV export", "ORGANIZATION", Icons.Outlined.Timeline),
            MonoAppDescriptor("forms", "Mono Forms", "Offline survey builder, response capture & CSV export", "ORGANIZATION", Icons.Outlined.Poll),

            // DESIGN & MEDIA
            MonoAppDescriptor("math", "Mono Math", "Scientific calculator, function plotter & unit converter", "DESIGN & MEDIA", Icons.Outlined.Calculate),
            MonoAppDescriptor("draw", "Mono Draw", "Flowcharts, swimlanes, layers, snap-to-grid, SVG & PNG", "DESIGN & MEDIA", Icons.Outlined.Draw),
            MonoAppDescriptor("whiteboard", "Mono Whiteboard", "Sticky notes & freehand ink brainstorming canvas", "DESIGN & MEDIA", Icons.Outlined.Brush),
            MonoAppDescriptor("lens", "Mono Lens", "CameraX document scanner, crop, filters & PDF export", "DESIGN & MEDIA", Icons.Outlined.CameraAlt),
            MonoAppDescriptor("clipchamp", "Mono Clipchamp", "Offline video trimmer, title cards & storyboard PDF", "DESIGN & MEDIA", Icons.Outlined.Movie),

            // COMMUNICATION
            MonoAppDescriptor("mail", "Mono Mail", "Offline mailbox, inbox rules, signatures & .eml", "COMMUNICATION", Icons.Outlined.MailOutline),
            MonoAppDescriptor("calendar", "Mono Calendar", "Month, 3-day timeline, reminders & .ics", "COMMUNICATION", Icons.Outlined.CalendarMonth),
            MonoAppDescriptor("contacts", "Mono Contacts", "Address book, duplicate merge & .vcf import/export", "COMMUNICATION", Icons.Outlined.Contacts),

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
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(116.dp)
                        .clip(RoundedCornerShape(style.cardRadius))
                        .border(1.dp, colors.borderStrong, RoundedCornerShape(style.cardRadius))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_suite_showcase),
                        contentDescription = "MonoOffice Suite Showcase",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0x660E1015), Color(0xEE0E1015))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "MonoOffice Suite • ${apps.size} Apps",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFFF5F7FA)
                        )
                        Text(
                            text = "Every Microsoft 365 & Office workflow, 100% local and free forever.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD0D5E0)
                        )
                    }
                }
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search all 23 suite apps...") },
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
        "sheets", "project", "database", "lists" -> colors.sheetsAccent
        "slides", "publisher", "forms", "clipchamp" -> colors.slidesAccent
        "notebook", "whiteboard", "automate" -> colors.notebookAccent
        "pdf", "lens" -> colors.pdfAccent
        "tasks", "planner", "calendar" -> colors.tasksAccent
        "math", "draw" -> colors.mathAccent
        "files", "contacts" -> colors.filesAccent
        else -> colors.accent
    }
}
