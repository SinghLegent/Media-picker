package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.domain.model.MediaCategory
import com.example.domain.model.TaskStatus
import com.example.ui.InspectionUiState
import com.example.ui.MediaVaultViewModel
import com.example.ui.components.MediaPreviewDialog
import com.example.ui.components.QualityPickerBottomSheet
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.HelpScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.LocalVaultColors
import com.example.ui.theme.MediaVaultTheme
import kotlinx.coroutines.launch

const val ROUTE_HOME = "home"
const val ROUTE_DOWNLOADS = "downloads"
const val ROUTE_HISTORY = "history"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_HELP = "help"

private data class VaultNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val bottomNavItems = listOf(
    VaultNavItem(ROUTE_HOME, "Dashboard", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    VaultNavItem(ROUTE_DOWNLOADS, "Downloads", Icons.Filled.Download, Icons.Outlined.Download, "nav_downloads"),
    VaultNavItem(ROUTE_HISTORY, "History", Icons.Filled.History, Icons.Outlined.History, "nav_history"),
    VaultNavItem(ROUTE_SETTINGS, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
)

private val sidebarNavItems = bottomNavItems + VaultNavItem(
    ROUTE_HELP,
    "Help",
    Icons.AutoMirrored.Filled.HelpOutline,
    Icons.AutoMirrored.Filled.HelpOutline,
    "nav_help"
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: MediaVaultViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            MediaVaultTheme(themeMode = settings.themeMode) {
                MediaVaultAppShell(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun MediaVaultAppShell(viewModel: MediaVaultViewModel) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val coroutineScope = rememberCoroutineScope()
    val vaultColors = LocalVaultColors.current

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val urlInput by viewModel.urlInput.collectAsStateWithLifecycle()
    val detectedPlatform by viewModel.detectedPlatform.collectAsStateWithLifecycle()
    val inspectionState by viewModel.inspectionState.collectAsStateWithLifecycle()
    val selectedFormatId by viewModel.selectedFormatId.collectAsStateWithLifecycle()
    val dashboardStats by viewModel.dashboardStats.collectAsStateWithLifecycle()
    val activeTasks by viewModel.activeTasks.collectAsStateWithLifecycle()
    val batchInputText by viewModel.batchInputText.collectAsStateWithLifecycle()
    val batchItems by viewModel.batchItems.collectAsStateWithLifecycle()
    val localExtractorBusy by viewModel.localExtractorBusy.collectAsStateWithLifecycle()
    val localExtractorProgress by viewModel.localExtractorProgress.collectAsStateWithLifecycle()
    val localExtractorStatus by viewModel.localExtractorStatus.collectAsStateWithLifecycle()
    val filteredFiles by viewModel.filteredFiles.collectAsStateWithLifecycle()
    val fileSearchQuery by viewModel.fileSearchQuery.collectAsStateWithLifecycle()
    val fileCategoryFilter by viewModel.fileCategoryFilter.collectAsStateWithLifecycle()
    val historyEntries by viewModel.historyEntries.collectAsStateWithLifecycle()
    val previewTarget by viewModel.previewTarget.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    val runningTaskCount = remember(activeTasks) {
        activeTasks.count {
            it.status == TaskStatus.DOWNLOADING ||
                it.status == TaskStatus.EXTRACTING_AUDIO ||
                it.status == TaskStatus.QUEUED
        }
    }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissBanner()
        }
    }

    // Quality Picker Bottom Sheet (Screenshot 2) when URL inspection succeeds
    val inspectedSuccess = inspectionState as? InspectionUiState.Success
    if (inspectedSuccess != null) {
        QualityPickerBottomSheet(
            metadata = inspectedSuccess.metadata,
            selectedFormatId = selectedFormatId,
            onSelectFormat = viewModel::selectFormat,
            onDownloadClick = { customTitle -> viewModel.startSelectedDownload(customTitle) },
            onOpenPreview = viewModel::openPreview,
            onDismiss = viewModel::dismissInspection
        )
    }

    previewTarget?.let { target ->
        MediaPreviewDialog(
            target = target,
            onDismiss = { viewModel.closePreview() }
        )
    }

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(vaultColors.purpleGlow, Color.Transparent),
                        center = Offset(size.width * 0.90f, size.height * 0.12f),
                        radius = size.maxDimension * 0.45f
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(vaultColors.purpleGlow, Color.Transparent),
                        center = Offset(size.width * 0.08f, size.height * 0.85f),
                        radius = size.maxDimension * 0.45f
                    )
                )
            }
    ) {
        val useSidebar = maxWidth >= 700.dp

        val mainContent: @Composable () -> Unit = {
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useSidebar) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
                        ) {
                            bottomNavItems.forEach { item ->
                                val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(item.route) },
                                    icon = {
                                        val iconVector = if (selected) item.selectedIcon else item.unselectedIcon
                                        if (item.route == ROUTE_DOWNLOADS && runningTaskCount > 0) {
                                            BadgedBox(badge = { Badge { Text("$runningTaskCount") } }) {
                                                Icon(iconVector, contentDescription = item.label)
                                            }
                                        } else {
                                            Icon(iconVector, contentDescription = item.label)
                                        }
                                    },
                                    label = { Text(item.label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = vaultColors.purpleAccent,
                                        selectedTextColor = vaultColors.purpleAccent,
                                        indicatorColor = vaultColors.purpleGlow
                                    ),
                                    modifier = Modifier.testTag(item.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useSidebar) {
                        VaultSidebar(
                            currentRoute = currentDestination?.route,
                            runningTaskCount = runningTaskCount,
                            onSelectRoute = ::navigateTo,
                            modifier = Modifier
                                .width(230.dp)
                                .fillMaxHeight()
                        )
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_HOME
                        ) {
                            composable(ROUTE_HOME) {
                                HomeScreen(
                                    urlInput = urlInput,
                                    detectedPlatform = detectedPlatform,
                                    inspectionState = inspectionState,
                                    dashboardStats = dashboardStats,
                                    batchInputText = batchInputText,
                                    batchItems = batchItems,
                                    localExtractorBusy = localExtractorBusy,
                                    localExtractorProgress = localExtractorProgress,
                                    localExtractorStatus = localExtractorStatus,
                                    defaultAudioFormat = settings.defaultAudioFormat,
                                    defaultAudioBitrate = settings.defaultAudioBitrate,
                                    showMenuButton = !useSidebar,
                                    onOpenDrawer = { coroutineScope.launch { drawerState.open() } },
                                    onUrlChanged = viewModel::onUrlInputChanged,
                                    onClearUrl = viewModel::clearUrlInput,
                                    onFetchInfo = { viewModel.fetchMediaInfo() },
                                    onBatchInputChanged = viewModel::onBatchInputChanged,
                                    onProcessBatch = viewModel::processBatchUrls,
                                    onExtractLocalAudio = viewModel::extractAudioFromLocalVideo,
                                    onExportCleanOriginal = viewModel::exportCleanLocalOriginal
                                )
                            }
                            composable(ROUTE_DOWNLOADS) {
                                DownloadsScreen(
                                    activeTasks = activeTasks,
                                    files = filteredFiles,
                                    searchQuery = fileSearchQuery,
                                    selectedCategory = fileCategoryFilter,
                                    defaultAudioFormat = settings.defaultAudioFormat,
                                    defaultAudioBitrate = settings.defaultAudioBitrate,
                                    showMenuButton = !useSidebar,
                                    onOpenDrawer = { coroutineScope.launch { drawerState.open() } },
                                    onSearchQueryChanged = viewModel::updateFileSearchQuery,
                                    onCategorySelected = viewModel::updateFileCategoryFilter,
                                    onCancelTask = viewModel::cancelActiveTask,
                                    onClearFinishedTasks = viewModel::clearFinishedTasks,
                                    onPreviewFile = { file ->
                                        val cat = runCatching { MediaCategory.valueOf(file.category) }
                                            .getOrDefault(MediaCategory.VIDEO)
                                        viewModel.openPreview(
                                            title = file.title,
                                            category = cat,
                                            mediaUriOrUrl = file.filePath,
                                            subtitle = "${file.platformName} • ${file.formatExt.uppercase()}"
                                        )
                                    },
                                    onExportFile = viewModel::exportFileToDeviceGallery,
                                    onDeleteFile = viewModel::deleteDownloadedFile,
                                    onImportImage = viewModel::importLocalImageToVault,
                                    onCleanExportVideo = viewModel::exportCleanLocalOriginal,
                                    onExtractAudioVideo = viewModel::extractAudioFromLocalVideo
                                )
                            }
                            composable(ROUTE_HISTORY) {
                                HistoryScreen(
                                    historyEntries = historyEntries,
                                    onRedownloadUrl = { url ->
                                        navigateTo(ROUTE_HOME)
                                        viewModel.fetchMediaInfo(url)
                                    },
                                    onDeleteEntry = viewModel::deleteHistoryEntry,
                                    onClearAllHistory = viewModel::clearAllHistory
                                )
                            }
                            composable(ROUTE_SETTINGS) {
                                SettingsScreen(
                                    settings = settings,
                                    onUpdateVideoQuality = viewModel::updateVideoQuality,
                                    onUpdateAudioFormat = viewModel::updateAudioFormat,
                                    onUpdateAudioBitrate = viewModel::updateAudioBitrate,
                                    onUpdateSaveLocation = viewModel::updateSaveLocation,
                                    onUpdateThemeMode = viewModel::updateThemeMode,
                                    onUpdatePersonalAdapterUrl = viewModel::updatePersonalAdapterUrl,
                                    onClearHistory = viewModel::clearAllHistory,
                                    onClearVaultFiles = viewModel::clearAllVaultFiles
                                )
                            }
                            composable(ROUTE_HELP) {
                                HelpScreen(
                                    showMenuButton = !useSidebar,
                                    onOpenDrawer = { coroutineScope.launch { drawerState.open() } }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (useSidebar) {
            mainContent()
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.width(260.dp)
                    ) {
                        VaultSidebar(
                            currentRoute = currentDestination?.route,
                            runningTaskCount = runningTaskCount,
                            onSelectRoute = { route ->
                                coroutineScope.launch { drawerState.close() }
                                navigateTo(route)
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding()
                        )
                    }
                },
                content = mainContent
            )
        }
    }
}

@Composable
private fun VaultSidebar(
    currentRoute: String?,
    runningTaskCount: Int,
    onSelectRoute: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val vaultColors = LocalVaultColors.current
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.88f))
            .padding(horizontal = 14.dp, vertical = 18.dp)
    ) {
        // Brand Header matching Screenshot 1
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(vaultColors.purpleAccent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.CloudDownload,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(22.dp))

        sidebarNavItems.forEach { item ->
            val selected = currentRoute == item.route
            val rowShape = RoundedCornerShape(12.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
                    .clip(rowShape)
                    .then(
                        if (selected) {
                            Modifier
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            vaultColors.purpleAccent.copy(alpha = 0.14f),
                                            vaultColors.purpleAccent.copy(alpha = 0.34f)
                                        )
                                    )
                                )
                                .border(1.dp, vaultColors.purpleAccent.copy(alpha = 0.4f), rowShape)
                        } else {
                            Modifier
                        }
                    )
                    .clickable { onSelectRoute(item.route) }
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                        contentDescription = item.label,
                        tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (item.route == ROUTE_DOWNLOADS && runningTaskCount > 0) {
                    Badge { Text("$runningTaskCount") }
                } else if (selected) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(18.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.85f))
                    )
                }
            }
        }
    }
}
