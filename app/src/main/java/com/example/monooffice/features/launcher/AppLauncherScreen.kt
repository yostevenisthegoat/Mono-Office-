package com.example.monooffice.features.launcher

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.TableChart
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
    val subtitle: String,
    val description: String,
    val badge: String,
    val icon: ImageVector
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
            MonoAppDescriptor(
                id = "writer",
                name = "MonoDocs",
                subtitle = "Word Processor & Document Studio",
                description = "Multi-tab editing, styles, headers/footers, footnotes, TOC, track changes, mail merge, DOCX/ODT/RTF/PDF & Read Aloud.",
                badge = ".MODOC",
                icon = Icons.Outlined.Description
            ),
            MonoAppDescriptor(
                id = "sheets",
                name = "MonoSheet",
                subtitle = "Spreadsheet & BI Workbook",
                description = "Formulas (XLOOKUP, SUMIFS, financial, stats), pivot tables, charts, slicers, scenarios, validation, flash fill & CSV/DB import.",
                badge = ".MOSHEET",
                icon = Icons.Outlined.TableChart
            ),
            MonoAppDescriptor(
                id = "slides",
                name = "MonoSlides",
                subtitle = "Presentation & Media Studio",
                description = "Slide masters, animations, transitions, SmartArt, 3D wireframe shapes, presenter view, laser/ink, narration & MP4/PDF export.",
                badge = ".MOSLIDE",
                icon = Icons.Outlined.Slideshow
            ),
            MonoAppDescriptor(
                id = "notebook",
                name = "MonoNotes",
                subtitle = "Digital Notebook & Ink Canvas",
                description = "Section groups, subpages, ink & auto-shape, PDF printouts, document scan, voice notes, math solver, wiki-links & recycle bin.",
                badge = ".MONOTE",
                icon = Icons.Outlined.EditNote
            ),
            MonoAppDescriptor(
                id = "publish",
                name = "MonoPublish",
                subtitle = "Desktop Publishing & Print Layout",
                description = "19+ templates, 2D drag/resize/rotate canvas, master pages, linked text overflow, preflight, mail merge, crop marks & .mopub.zip.",
                badge = ".MOPUB",
                icon = Icons.Outlined.Newspaper
            ),
            MonoAppDescriptor(
                id = "data",
                name = "MonoData",
                subtitle = "Relational SQLite Database Studio",
                description = "Multi-DB tables, FK relationships & ER diagram, query builder, custom forms/subforms, grouped reports, macros & AES encryption.",
                badge = ".DB",
                icon = Icons.Outlined.Storage
            )
        )
    }

    val filteredApps = remember(apps, searchQuery) {
        if (searchQuery.isBlank()) apps
        else apps.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.subtitle.contains(searchQuery, ignoreCase = true) ||
                it.description.contains(searchQuery, ignoreCase = true)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        val isWide = maxWidth >= 680.dp
        val columns = if (maxWidth >= 1020.dp) 3 else if (isWide) 2 else 1

        if (columns > 1) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp),
                contentPadding = PaddingValues(vertical = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(span = { GridItemSpan(columns) }) {
                    LauncherHeaderSection(
                        appCount = apps.size,
                        searchQuery = searchQuery,
                        onSearchChange = { searchQuery = it }
                    )
                }
                items(filteredApps, key = { it.id }) { app ->
                    MonoAppLaunchCard(
                        app = app,
                        accent = appAccentColor(app.id),
                        onClick = { onLaunchApp(app.id) }
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    LauncherHeaderSection(
                        appCount = apps.size,
                        searchQuery = searchQuery,
                        onSearchChange = { searchQuery = it }
                    )
                }
                items(filteredApps, key = { it.id }) { app ->
                    MonoAppLaunchCard(
                        app = app,
                        accent = appAccentColor(app.id),
                        onClick = { onLaunchApp(app.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun LauncherHeaderSection(
    appCount: Int,
    searchQuery: String,
    onSearchChange: (String) -> Unit
) {
    val colors = LocalMonoColors.current
    val style = LocalMonoStyle.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(124.dp)
                .clip(RoundedCornerShape(style.cardRadius))
                .border(1.dp, colors.borderStrong, RoundedCornerShape(style.cardRadius))
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_suite_showcase),
                contentDescription = "MonoOffice 6-App Suite",
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0x550E1015), Color(0xEE0E1015))
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp)
            ) {
                Text(
                    text = "Mono Office V1.0 • $appCount Core Apps",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFFF5F7FA)
                )
                Text(
                    text = "MonoDocs, MonoSheet, MonoSlides, MonoNotes, MonoPublish & MonoData — 100% offline.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFD0D5E0)
                )
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Search the 6 MonoOffice apps...") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(style.buttonRadius),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("launcher_search_input")
        )
    }
}

@Composable
private fun MonoAppLaunchCard(
    app: MonoAppDescriptor,
    accent: Color,
    onClick: () -> Unit
) {
    val colors = LocalMonoColors.current
    val style = LocalMonoStyle.current
    MonoSurfaceCard(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("launcher_app_${app.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(style.buttonRadius))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = app.icon,
                    contentDescription = app.name,
                    tint = accent,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = app.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.primaryText
                    )
                    MonoTagChip(label = app.badge, accent = accent)
                }
                Text(
                    text = app.subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = accent
                )
                Text(
                    text = app.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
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
        "publish" -> colors.publishAccent
        "data" -> colors.dataAccent
        else -> colors.accent
    }
}
