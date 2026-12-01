package com.example.monooffice.ui

import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.monooffice.core.MonoAppContainer
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoCodeFont
import com.example.monooffice.core.designsystem.MonoLogoMark
import com.example.monooffice.core.designsystem.MonoOfficeTheme
import com.example.monooffice.core.model.DocumentMetadata
import com.example.monooffice.core.model.MonoDocumentType
import com.example.monooffice.features.data.MonoDataScreen
import com.example.monooffice.features.files.FilesScreen
import com.example.monooffice.features.home.DashboardFilter
import com.example.monooffice.features.home.DashboardScreen
import com.example.monooffice.features.home.DashboardViewModel
import com.example.monooffice.features.launcher.AppLauncherScreen
import com.example.monooffice.features.notebook.NotebookScreen
import com.example.monooffice.features.publish.MonoPublishScreen
import com.example.monooffice.features.settings.SettingsScreen
import com.example.monooffice.features.sheets.SheetsScreen
import com.example.monooffice.features.sheets.SheetsViewModel
import com.example.monooffice.features.slides.SlidesScreen
import com.example.monooffice.features.slides.SlidesViewModel
import com.example.monooffice.features.writer.WriterScreen
import com.example.monooffice.features.writer.WriterViewModel

private enum class ShellSection(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Outlined.Home),
    RECENT("Recent", Icons.Outlined.History),
    STARRED("Starred", Icons.Outlined.StarOutline),
    FILES("My Files", Icons.Outlined.FolderOpen),
    TRASH("Trash", Icons.Outlined.Delete),
    APPS("6 Apps", Icons.Outlined.Apps),
    SETTINGS("Settings", Icons.Outlined.Settings)
}

data class OpenWorkspaceTab(
    val route: String,
    val title: String,
    val badge: String
)

@Composable
fun MonoOfficeApp(container: MonoAppContainer) {
    val dashboardVm: DashboardViewModel = viewModel(
        factory = DashboardViewModel.Factory(container.repository, container.preferences)
    )
    val prefs by dashboardVm.preferences.collectAsStateWithLifecycle()
    val dashboardState by dashboardVm.uiState.collectAsStateWithLifecycle()

    MonoOfficeTheme(
        themeMode = prefs.themeMode,
        accentOption = prefs.accentOption,
        surfaceStyle = prefs.surfaceStyle,
        cornerStyle = prefs.cornerStyle,
        uiDensity = prefs.uiDensity,
        customAccentHex = prefs.customAccentHex,
        fontScale = prefs.fontScale,
        reducedMotion = prefs.reducedMotion
    ) {
        val navController = rememberNavController()
        val context = LocalContext.current
        val openTabs = remember { mutableStateListOf<OpenWorkspaceTab>() }
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route ?: "shell"

        val registerAndNavigate: (String, String, String) -> Unit = { route, title, badge ->
            if (openTabs.none { it.route == route }) {
                openTabs.add(OpenWorkspaceTab(route = route, title = title, badge = badge))
            } else {
                val idx = openTabs.indexOfFirst { it.route == route }
                if (idx >= 0) openTabs[idx] = openTabs[idx].copy(title = title)
            }
            navController.navigate(route) {
                launchSingleTop = true
            }
        }

        val openDocument: (DocumentMetadata) -> Unit = { doc ->
            when (doc.type) {
                MonoDocumentType.WRITER -> registerAndNavigate("writer/${doc.id}", doc.title, "DOC")
                MonoDocumentType.SHEETS -> registerAndNavigate("sheets/${doc.id}", doc.title, "SHEET")
                MonoDocumentType.SLIDES -> registerAndNavigate("slides/${doc.id}", doc.title, "SLIDE")
                MonoDocumentType.NOTEBOOK -> registerAndNavigate("notebook/${doc.id}", doc.title, "NOTE")
            }
        }

        val importLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                dashboardVm.importFile(context, uri) { meta ->
                    openDocument(meta)
                }
            }
        }

        val launchAppById: (String) -> Unit = { appId ->
            when (appId) {
                "writer" -> dashboardVm.createNewDocument(MonoDocumentType.WRITER, "Untitled Document", openDocument)
                "sheets" -> dashboardVm.createNewDocument(MonoDocumentType.SHEETS, "Untitled Sheet", openDocument)
                "slides" -> dashboardVm.createNewDocument(MonoDocumentType.SLIDES, "Untitled Deck", openDocument)
                "notebook" -> dashboardVm.createNewDocument(MonoDocumentType.NOTEBOOK, "Untitled Notebook", openDocument)
                "publish" -> registerAndNavigate("publish", "MonoPublish", "PUB")
                "data" -> registerAndNavigate("data", "MonoData", "DB")
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(LocalMonoColors.current.background)
        ) {
            if (openTabs.isNotEmpty() && currentRoute != "shell") {
                OpenDocumentTabsStrip(
                    tabs = openTabs,
                    activeDocId = backStackEntry?.arguments?.getString("docId"),
                    currentRoute = currentRoute,
                    onSelectTab = { tab ->
                        navController.navigate(tab.route) {
                            launchSingleTop = true
                        }
                    },
                    onGoHome = {
                        navController.popBackStack("shell", inclusive = false)
                    },
                    onCloseTab = { tab ->
                        val wasCurrent = currentRoute.startsWith(tab.route.substringBefore('/')) &&
                            (tab.route == currentRoute || backStackEntry?.arguments?.getString("docId") == tab.route.substringAfter('/'))
                        openTabs.remove(tab)
                        if (wasCurrent) {
                            val next = openTabs.lastOrNull()
                            if (next != null) {
                                navController.navigate(next.route) {
                                    popUpTo("shell") { inclusive = false }
                                }
                            } else {
                                navController.popBackStack("shell", inclusive = false)
                            }
                        }
                    }
                )
            }

            NavHost(
                navController = navController,
                startDestination = "shell",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                composable("shell") {
                    var section by remember { mutableStateOf(ShellSection.HOME) }
                    val colors = LocalMonoColors.current

                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val isTabletOrLandscape = maxWidth >= 700.dp

                        if (isTabletOrLandscape) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .statusBarsPadding()
                                    .navigationBarsPadding()
                            ) {
                                Surface(
                                    color = colors.secondaryBackground,
                                    border = BorderStroke(1.dp, colors.border),
                                    modifier = Modifier.width(224.dp).fillMaxHeight()
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxSize().padding(12.dp),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                                            ) {
                                                MonoLogoMark()
                                                Column {
                                                    Text("MonoOffice", style = MaterialTheme.typography.titleMedium, color = colors.primaryText)
                                                    Text("V1.0 (build #1) • 6 Apps", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                                                }
                                            }
                                            HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 6.dp))

                                            ShellSection.entries.forEach { item ->
                                                val selected = section == item
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .minimumInteractiveComponentSize()
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(if (selected) colors.accentSubtle else Color.Transparent)
                                                        .clickable { section = item }
                                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                                        .testTag("sidebar_${item.name.lowercase()}"),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = item.icon,
                                                        contentDescription = item.label,
                                                        tint = if (selected) colors.accent else colors.secondaryText,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                    Text(
                                                        text = item.label,
                                                        style = MaterialTheme.typography.labelLarge.copy(
                                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                                        ),
                                                        color = if (selected) colors.accent else colors.primaryText
                                                    )
                                                }
                                            }
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = colors.surface,
                                            border = BorderStroke(1.dp, colors.border)
                                        ) {
                                            Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                                                Text("LOCAL STORAGE", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                                                Spacer(Modifier.height(4.dp))
                                                Text(
                                                    text = Formatter.formatShortFileSize(context, dashboardState.storageOverview.totalBytes),
                                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoCodeFont),
                                                    color = colors.primaryText
                                                )
                                                Text(
                                                    text = "${dashboardState.storageOverview.documentCount} local doc(s) • ${openTabs.size} tab(s)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.secondaryText
                                                )
                                            }
                                        }
                                    }
                                }

                                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                    ShellSectionContent(
                                        section = section,
                                        onSelectSection = { section = it },
                                        dashboardVm = dashboardVm,
                                        dashboardState = dashboardState,
                                        isGridView = prefs.showGridView,
                                        onOpenDocument = openDocument,
                                        onImportFile = { importLauncher.launch(arrayOf("*/*")) },
                                        onLaunchApp = launchAppById
                                    )
                                }
                            }
                        } else {
                            Scaffold(
                                containerColor = colors.background,
                                contentWindowInsets = WindowInsets.safeDrawing,
                                bottomBar = {
                                    val compactTabs = listOf(ShellSection.HOME, ShellSection.FILES, ShellSection.APPS, ShellSection.SETTINGS)
                                    val activeCompact = when (section) {
                                        ShellSection.RECENT, ShellSection.STARRED, ShellSection.TRASH -> ShellSection.HOME
                                        else -> section
                                    }
                                    NavigationBar(
                                        containerColor = colors.secondaryBackground,
                                        contentColor = colors.primaryText
                                    ) {
                                        compactTabs.forEach { tab ->
                                            NavigationBarItem(
                                                selected = activeCompact == tab,
                                                onClick = { section = tab },
                                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                                label = { Text(tab.label, maxLines = 1) },
                                                colors = NavigationBarItemDefaults.colors(
                                                    selectedIconColor = colors.accent,
                                                    selectedTextColor = colors.accent,
                                                    indicatorColor = colors.accentSubtle,
                                                    unselectedIconColor = colors.secondaryText,
                                                    unselectedTextColor = colors.secondaryText
                                                ),
                                                modifier = Modifier.testTag("bottom_nav_${tab.name.lowercase()}")
                                            )
                                        }
                                    }
                                }
                            ) { innerPadding ->
                                Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                                    ShellSectionContent(
                                        section = section,
                                        onSelectSection = { section = it },
                                        dashboardVm = dashboardVm,
                                        dashboardState = dashboardState,
                                        isGridView = prefs.showGridView,
                                        onOpenDocument = openDocument,
                                        onImportFile = { importLauncher.launch(arrayOf("*/*")) },
                                        onLaunchApp = launchAppById
                                    )
                                }
                            }
                        }
                    }
                }

                val editorModifier = if (openTabs.isEmpty()) {
                    Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                } else {
                    Modifier.fillMaxSize().navigationBarsPadding()
                }

                composable(
                    route = "writer/{docId}",
                    arguments = listOf(navArgument("docId") { type = NavType.StringType })
                ) { entry ->
                    val docId = entry.arguments?.getString("docId") ?: return@composable
                    val vm: WriterViewModel = viewModel(
                        key = "writer_$docId",
                        factory = WriterViewModel.Factory(docId, container.repository, container.suiteRepository)
                    )
                    Box(modifier = editorModifier) {
                        WriterScreen(
                            viewModel = vm,
                            onNavigateBack = {
                                dashboardVm.refreshStorageOverview()
                                navController.popBackStack("shell", inclusive = false)
                            }
                        )
                    }
                }

                composable(
                    route = "sheets/{docId}",
                    arguments = listOf(navArgument("docId") { type = NavType.StringType })
                ) { entry ->
                    val docId = entry.arguments?.getString("docId") ?: return@composable
                    val vm: SheetsViewModel = viewModel(
                        key = "sheets_$docId",
                        factory = SheetsViewModel.Factory(docId, container.repository)
                    )
                    Box(modifier = editorModifier) {
                        SheetsScreen(
                            viewModel = vm,
                            onNavigateBack = {
                                dashboardVm.refreshStorageOverview()
                                navController.popBackStack("shell", inclusive = false)
                            }
                        )
                    }
                }

                composable(
                    route = "slides/{docId}",
                    arguments = listOf(navArgument("docId") { type = NavType.StringType })
                ) { entry ->
                    val docId = entry.arguments?.getString("docId") ?: return@composable
                    val vm: SlidesViewModel = viewModel(
                        key = "slides_$docId",
                        factory = SlidesViewModel.Factory(docId, container.repository)
                    )
                    Box(modifier = editorModifier) {
                        SlidesScreen(
                            viewModel = vm,
                            onNavigateBack = {
                                dashboardVm.refreshStorageOverview()
                                navController.popBackStack("shell", inclusive = false)
                            }
                        )
                    }
                }

                composable(
                    route = "notebook/{docId}",
                    arguments = listOf(navArgument("docId") { type = NavType.StringType })
                ) { entry ->
                    val docId = entry.arguments?.getString("docId") ?: return@composable
                    Box(modifier = editorModifier) {
                        NotebookScreen(
                            docId = docId,
                            repository = container.repository,
                            onNavigateBack = {
                                dashboardVm.refreshStorageOverview()
                                navController.popBackStack("shell", inclusive = false)
                            }
                        )
                    }
                }

                composable("publish") {
                    Box(modifier = editorModifier) {
                        MonoPublishScreen(
                            suiteRepository = container.suiteRepository,
                            monoRepository = container.repository,
                            onNavigateBack = { navController.popBackStack("shell", inclusive = false) }
                        )
                    }
                }

                composable("data") {
                    Box(modifier = editorModifier) {
                        MonoDataScreen(
                            monoRepository = container.repository,
                            onNavigateBack = { navController.popBackStack("shell", inclusive = false) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OpenDocumentTabsStrip(
    tabs: List<OpenWorkspaceTab>,
    activeDocId: String?,
    currentRoute: String,
    onSelectTab: (OpenWorkspaceTab) -> Unit,
    onGoHome: () -> Unit,
    onCloseTab: (OpenWorkspaceTab) -> Unit
) {
    val colors = LocalMonoColors.current
    Surface(
        color = colors.secondaryBackground,
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier.fillMaxWidth().statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onGoHome)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Outlined.Home, contentDescription = "Workspace Home", modifier = Modifier.size(16.dp), tint = colors.accent)
                    Text("Hub", style = MaterialTheme.typography.labelMedium, color = colors.primaryText)
                }
            }

            tabs.forEach { tab ->
                val isSelected = if (tab.route.contains('/')) {
                    activeDocId != null && tab.route.endsWith(activeDocId) && currentRoute.startsWith(tab.route.substringBefore('/'))
                } else {
                    currentRoute == tab.route
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isSelected) colors.accentSubtle else colors.surface,
                    border = BorderStroke(1.dp, if (isSelected) colors.accent else colors.border),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { onSelectTab(tab) }
                ) {
                    Row(
                        modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = tab.badge,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoCodeFont),
                            color = if (isSelected) colors.accent else colors.secondaryText
                        )
                        Text(
                            text = tab.title,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = colors.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(88.dp)
                        )
                        IconButton(
                            onClick = { onCloseTab(tab) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Close tab ${tab.title}",
                                tint = colors.secondaryText,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShellSectionContent(
    section: ShellSection,
    onSelectSection: (ShellSection) -> Unit,
    dashboardVm: DashboardViewModel,
    dashboardState: com.example.monooffice.features.home.DashboardUiState,
    isGridView: Boolean,
    onOpenDocument: (DocumentMetadata) -> Unit,
    onImportFile: () -> Unit,
    onLaunchApp: (String) -> Unit
) {
    val context = LocalContext.current
    val prefs by dashboardVm.preferences.collectAsStateWithLifecycle()

    when (section) {
        ShellSection.HOME, ShellSection.RECENT, ShellSection.STARRED, ShellSection.TRASH -> {
            val filter = when (section) {
                ShellSection.RECENT -> DashboardFilter.RECENT
                ShellSection.STARRED -> DashboardFilter.STARRED
                ShellSection.TRASH -> DashboardFilter.TRASH
                else -> DashboardFilter.HOME
            }
            DashboardScreen(
                state = dashboardState,
                isGridView = isGridView,
                activeFilter = filter,
                onFilterChange = { f ->
                    onSelectSection(
                        when (f) {
                            DashboardFilter.HOME -> ShellSection.HOME
                            DashboardFilter.RECENT -> ShellSection.RECENT
                            DashboardFilter.STARRED -> ShellSection.STARRED
                            DashboardFilter.TRASH -> ShellSection.TRASH
                        }
                    )
                },
                onSearchChange = { dashboardVm.setSearchQuery(it) },
                onSortChange = { dashboardVm.setSortOrder(it) },
                onToggleGridView = { dashboardVm.toggleGridView() },
                onCreateNew = { type, title ->
                    dashboardVm.createNewDocument(type, title, onOpenDocument)
                },
                onOpenDocument = onOpenDocument,
                onImportFile = onImportFile,
                onOpenTool = onLaunchApp,
                onToggleStar = { dashboardVm.toggleStar(it) },
                onRename = { id, title -> dashboardVm.renameDocument(id, title) },
                onDuplicate = { dashboardVm.duplicateDocument(it) },
                onMoveToFolder = { id, fId -> dashboardVm.moveDocumentToFolder(id, fId) },
                onMoveToTrash = { dashboardVm.moveToTrash(it) },
                onRestoreFromTrash = { dashboardVm.restoreFromTrash(it) },
                onDeletePermanently = { dashboardVm.deletePermanently(it) },
                onDismissBanner = { dashboardVm.clearBanner() }
            )
        }
        ShellSection.FILES -> {
            FilesScreen(
                state = dashboardState,
                onSelectFolder = { dashboardVm.setSelectedFolder(it) },
                onSelectTypeFilter = { dashboardVm.setTypeFilter(it) },
                onCreateFolder = { dashboardVm.createFolder(it) },
                onDeleteFolder = { dashboardVm.deleteFolder(it) },
                onImportViaSaf = onImportFile,
                onOpenDocument = onOpenDocument,
                onToggleStar = { dashboardVm.toggleStar(it) },
                onRename = { id, title -> dashboardVm.renameDocument(id, title) },
                onDuplicate = { dashboardVm.duplicateDocument(it) },
                onMoveToFolder = { id, fId -> dashboardVm.moveDocumentToFolder(id, fId) },
                onMoveToTrash = { dashboardVm.moveToTrash(it) }
            )
        }
        ShellSection.APPS -> {
            AppLauncherScreen(onLaunchApp = onLaunchApp)
        }
        ShellSection.SETTINGS -> {
            SettingsScreen(
                prefs = prefs,
                prefsManager = dashboardVm.preferencesManager,
                dashboardState = dashboardState,
                onCreateLocalBackup = { dashboardVm.createBackup(context, null) },
                onExportBackupUri = { uri -> dashboardVm.createBackup(context, uri) },
                onRestoreBackupUri = { uri -> dashboardVm.restoreBackup(context, uri) }
            )
        }
    }
}
