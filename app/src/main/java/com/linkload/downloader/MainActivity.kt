package com.linkload.downloader

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Downloading
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Downloading
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.linkload.downloader.domain.model.PlatformType
import com.linkload.downloader.navigation.NavRoutes
import com.linkload.downloader.ui.AnalysisUiState
import com.linkload.downloader.ui.LinkLoadViewModel
import com.linkload.downloader.ui.UiEvent
import com.linkload.downloader.ui.analysis.AnalysisScreen
import com.linkload.downloader.ui.downloads.DownloadsScreen
import com.linkload.downloader.ui.home.HomeScreen
import com.linkload.downloader.ui.quality.QualityScreen
import com.linkload.downloader.ui.queue.QueueScreen
import com.linkload.downloader.ui.settings.SettingsScreen
import com.linkload.downloader.ui.theme.LinkLoadAccent
import com.linkload.downloader.ui.theme.LinkLoadAccentContainer
import com.linkload.downloader.ui.theme.LinkLoadBackground
import com.linkload.downloader.ui.theme.LinkLoadSurface
import com.linkload.downloader.ui.theme.LinkLoadTextPrimary
import com.linkload.downloader.ui.theme.LinkLoadTextSecondary
import com.linkload.downloader.ui.theme.LinkLoadTheme

class MainActivity : ComponentActivity() {

    private val viewModel: LinkLoadViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            handleIncomingIntent(intent)
        }
        setContent {
            LinkLoadTheme {
                LinkLoadAppRoot(
                    viewModel = viewModel,
                    initialTab = intent?.getStringExtra(EXTRA_OPEN_TAB),
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_SEND -> {
                if (intent.type == "text/plain") {
                    val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
                    viewModel.handleIncomingSharedText(sharedText)
                }
            }
            Intent.ACTION_VIEW -> {
                val uri = intent.dataString
                if (!uri.isNullOrBlank()) {
                    viewModel.handleIncomingSharedText(uri)
                }
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_TAB = "extra_open_tab"
    }
}

private data class BottomNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val PrimaryTabs = listOf(
    BottomNavTab(NavRoutes.HOME, "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    BottomNavTab(NavRoutes.QUEUE, "Queue", Icons.Rounded.Downloading, Icons.Outlined.Downloading),
    BottomNavTab(NavRoutes.DOWNLOADS, "Downloads", Icons.Rounded.Download, Icons.Outlined.Download),
    BottomNavTab(NavRoutes.SETTINGS, "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings),
)

@Composable
fun LinkLoadAppRoot(
    viewModel: LinkLoadViewModel,
    initialTab: String? = null,
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val urlInput by viewModel.urlInput.collectAsStateWithLifecycle()
    val sharedUrlChoices by viewModel.sharedUrlChoices.collectAsStateWithLifecycle()
    val analysisState by viewModel.analysisState.collectAsStateWithLifecycle()
    val selectedQuality by viewModel.selectedQuality.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val duplicatePrompt by viewModel.duplicatePrompt.collectAsStateWithLifecycle()
    val availableStorage by viewModel.availableStorageBytes.collectAsStateWithLifecycle()

    var pendingImportPlatform by remember { mutableStateOf(PlatformType.IMPORTED) }
    var pendingImportOriginUrl by remember { mutableStateOf("") }

    // Zero-permission SAF Document Picker for importing user-owned videos/images/audio
    val mediaImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.importOwnedMediaUri(
                uri = uri,
                sourcePlatform = pendingImportPlatform,
                originUrl = pendingImportOriginUrl,
            )
        }
    }

    fun launchOwnedMediaImport(platform: PlatformType = PlatformType.IMPORTED, originUrl: String = "") {
        pendingImportPlatform = platform
        pendingImportOriginUrl = originUrl
        mediaImportLauncher.launch(arrayOf("video/*", "image/*", "audio/*"))
    }

    LaunchedEffect(initialTab) {
        if (initialTab == "queue") {
            navController.navigate(NavRoutes.QUEUE) { launchSingleTop = true }
        } else if (initialTab == "downloads") {
            navController.navigate(NavRoutes.DOWNLOADS) { launchSingleTop = true }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.uiEvents.collect { event ->
            when (event) {
                is UiEvent.Snackbar -> snackbarHostState.showSnackbar(event.message)
                is UiEvent.NavigateToAnalysis -> {
                    navController.navigate(NavRoutes.ANALYSIS) {
                        launchSingleTop = true
                    }
                }
                is UiEvent.NavigateToQueue -> {
                    navController.navigate(NavRoutes.QUEUE) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            }
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showTopLevelNav = currentRoute in PrimaryTabs.map { it.route }

    fun navigateTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = LinkLoadBackground,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showTopLevelNav && !useRail) {
                    NavigationBar(containerColor = LinkLoadSurface) {
                        PrimaryTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = LinkLoadAccent,
                                    selectedTextColor = LinkLoadTextPrimary,
                                    indicatorColor = LinkLoadAccentContainer,
                                    unselectedIconColor = LinkLoadTextSecondary,
                                    unselectedTextColor = LinkLoadTextSecondary,
                                ),
                                modifier = Modifier.testTag("nav_${tab.route}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (showTopLevelNav && useRail) {
                    NavigationRail(containerColor = LinkLoadSurface) {
                        PrimaryTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = LinkLoadAccent,
                                    selectedTextColor = LinkLoadTextPrimary,
                                    indicatorColor = LinkLoadAccentContainer,
                                    unselectedIconColor = LinkLoadTextSecondary,
                                    unselectedTextColor = LinkLoadTextSecondary,
                                ),
                                modifier = Modifier.testTag("rail_${tab.route}"),
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = NavRoutes.HOME,
                    modifier = Modifier.weight(1f),
                ) {
                    composable(NavRoutes.HOME) {
                        HomeScreen(
                            urlInput = urlInput,
                            sharedUrlChoices = sharedUrlChoices,
                            downloads = downloads,
                            onUrlChange = viewModel::onUrlInputChange,
                            onClearUrl = viewModel::clearUrlInput,
                            onAnalyseClick = viewModel::analyzeCurrentUrl,
                            onSelectSharedUrl = viewModel::selectSharedUrl,
                            onDismissSharedChoices = viewModel::dismissSharedUrlChoices,
                            onOpenDownloads = { navigateTab(NavRoutes.DOWNLOADS) },
                            onOpenQueue = { navigateTab(NavRoutes.QUEUE) },
                            onImportOwnedMedia = { launchOwnedMediaImport() },
                        )
                    }
                    composable(NavRoutes.ANALYSIS) {
                        AnalysisScreen(
                            state = analysisState,
                            onBack = { navController.popBackStack() },
                            onRetry = viewModel::analyzeCurrentUrl,
                            onChooseQuality = { navController.navigate(NavRoutes.QUALITY) },
                            onImportOwnedMedia = { platform, origin -> launchOwnedMediaImport(platform, origin) },
                        )
                    }
                    composable(NavRoutes.QUALITY) {
                        val ready = (analysisState as? AnalysisUiState.Ready)?.result
                        QualityScreen(
                            result = ready,
                            selectedQuality = selectedQuality,
                            onSelectQuality = viewModel::selectQuality,
                            onStartDownload = { viewModel.startSelectedDownload() },
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable(NavRoutes.QUEUE) {
                        QueueScreen(
                            downloads = downloads,
                            onPause = viewModel::pauseDownload,
                            onResume = viewModel::resumeDownload,
                            onCancel = viewModel::cancelDownload,
                            onRetry = viewModel::retryDownload,
                        )
                    }
                    composable(NavRoutes.DOWNLOADS) {
                        DownloadsScreen(
                            downloads = downloads,
                            onImportMedia = { launchOwnedMediaImport() },
                            onRetry = viewModel::retryDownload,
                            onRename = viewModel::renameDownload,
                            onDelete = viewModel::deleteDownload,
                        )
                    }
                    composable(NavRoutes.SETTINGS) {
                        SettingsScreen(
                            settings = settings,
                            availableStorageBytes = availableStorage,
                            onPreferredQualityChange = viewModel::setPreferredQuality,
                            onWifiOnlyChange = viewModel::setWifiOnly,
                            onDownloadLocationChange = viewModel::setDownloadLocation,
                            onSimultaneousDownloadsChange = viewModel::setSimultaneousDownloads,
                            onNotificationsEnabledChange = viewModel::setNotificationsEnabled,
                            onAutoFileNamingChange = viewModel::setAutoFileNaming,
                            onClearHistory = viewModel::clearHistory,
                        )
                    }
                }
            }
        }
    }

    // Duplicate download warning dialog
    duplicatePrompt?.let { prompt ->
        AlertDialog(
            onDismissRequest = viewModel::dismissDuplicatePrompt,
            containerColor = LinkLoadSurface,
            title = { Text("Already in LinkLoad", color = LinkLoadTextPrimary) },
            text = {
                Text(
                    if (prompt.isActive) {
                        "'${prompt.fileName}' is already queued or downloading. Download another copy?"
                    } else {
                        "'${prompt.existing.fileName}' was already downloaded. Download another copy?"
                    },
                    color = LinkLoadTextSecondary,
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmDuplicateDownload) {
                    Text("Download again", color = LinkLoadAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissDuplicatePrompt) {
                    Text("Cancel", color = LinkLoadTextSecondary)
                }
            },
        )
    }
}
