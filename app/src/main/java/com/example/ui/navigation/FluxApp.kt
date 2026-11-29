package com.example.ui.navigation

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.db.DownloadEntity
import com.example.ui.FluxViewModel
import com.example.ui.LocalAppResources
import com.example.ui.components.LiquidAmbientBackdrop
import com.example.ui.components.LiquidFloatingNavBar
import com.example.ui.components.LiquidNavItem
import com.example.ui.components.MediaPlayerDialog
import com.example.ui.components.isAudioDownload
import com.example.ui.lStr
import com.example.ui.screens.CaptureScreen
import com.example.ui.screens.EngineScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.QueueScreen
import com.example.ui.theme.FluxDlTheme
import com.example.ui.theme.LocalLiquidExtras
import com.example.ui.withAppLanguage
import kotlinx.serialization.Serializable
import java.io.File

@Serializable object CaptureRoute
@Serializable object QueueRoute
@Serializable object LibraryRoute
@Serializable object EngineRoute

private data class NavTab(
    val route: Any,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FluxApp(viewModel: FluxViewModel) {
    val baseContext = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val localizedContext = remember(baseContext, settings.appLanguage) {
        baseContext.withAppLanguage(settings.appLanguage)
    }

    val engineInitState by viewModel.engineInitState.collectAsStateWithLifecycle()
    val memoryTelemetry by viewModel.memoryTelemetry.collectAsStateWithLifecycle()
    val captureConfig by viewModel.captureConfig.collectAsStateWithLifecycle()
    val analysisState by viewModel.analysisState.collectAsStateWithLifecycle()
    val queueItems by viewModel.queueItems.collectAsStateWithLifecycle()
    val completedItems by viewModel.completedItems.collectAsStateWithLifecycle()
    val playingItem by viewModel.playingItem.collectAsStateWithLifecycle()

    val activeQueueCount = viewModel.getActiveQueueCount(queueItems)
    val runningCount = viewModel.getRunningCount(queueItems)
    val detectedLinks = remember(captureConfig.urlInput) {
        viewModel.extractUrls(captureConfig.urlInput)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Queue works even if notification permission is denied */ }

    fun ensureNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                baseContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    fun resolveContentUri(item: DownloadEntity): Uri? {
        val file = item.outputFilePath?.let { File(it) }
        return when {
            file != null && file.exists() -> FileProvider.getUriForFile(
                baseContext,
                "${baseContext.packageName}.fileprovider",
                file
            )
            !item.publicUriString.isNullOrBlank() -> Uri.parse(item.publicUriString)
            else -> null
        }
    }

    fun resolveExactMime(item: DownloadEntity): String {
        val ext = item.outputFilePath?.substringAfterLast('.', "")?.lowercase().orEmpty()
        return when (ext) {
            "mp4" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "mov" -> "video/quicktime"
            "mp3" -> "audio/mpeg"
            "m4a", "aac" -> "audio/mp4"
            "flac" -> "audio/flac"
            "opus" -> "audio/opus"
            "ogg" -> "audio/ogg"
            "wav" -> "audio/wav"
            else -> if (isAudioDownload(item)) "audio/*" else "video/*"
        }
    }

    fun shareMediaItem(item: DownloadEntity) {
        val shareUri = resolveContentUri(item) ?: return
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = resolveExactMime(item)
            putExtra(Intent.EXTRA_STREAM, shareUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            baseContext.startActivity(Intent.createChooser(intent, item.title))
        }
    }

    fun openWithExternalPlayer(item: DownloadEntity) {
        val viewUri = resolveContentUri(item) ?: return
        val mime = resolveExactMime(item)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(viewUri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(
            intent,
            localizedContext.getString(R.string.player_open_with)
        )
        runCatching {
            baseContext.startActivity(chooser)
        }.onFailure {
            viewModel.emitMessage(localizedContext.getString(R.string.msg_no_player_app))
        }
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val tabs = remember {
        listOf(
            NavTab(CaptureRoute, R.string.nav_capture, Icons.Rounded.Link, Icons.Outlined.Link, "tab_capture"),
            NavTab(QueueRoute, R.string.nav_queue, Icons.Rounded.Download, Icons.Outlined.Download, "tab_queue"),
            NavTab(LibraryRoute, R.string.nav_library, Icons.Rounded.Folder, Icons.Outlined.Folder, "tab_library"),
            NavTab(EngineRoute, R.string.nav_engine, Icons.Rounded.Tune, Icons.Outlined.Tune, "tab_engine")
        )
    }

    val selectedTabIndex = tabs.indexOfFirst { tab ->
        currentDestination?.hasRoute(tab.route::class) == true
    }.let { if (it >= 0) it else 0 }

    fun navigateToTab(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    CompositionLocalProvider(LocalAppResources provides localizedContext.resources) {
        FluxDlTheme(darkTheme = settings.darkMode) {
            val extras = LocalLiquidExtras.current
            LiquidAmbientBackdrop {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useNavRail = maxWidth >= 600.dp

                    Box(modifier = Modifier.fillMaxSize()) {
                        Scaffold(
                            containerColor = Color.Transparent,
                            contentWindowInsets = WindowInsets.safeDrawing,
                            snackbarHost = {
                                SnackbarHost(
                                    hostState = snackbarHostState,
                                    modifier = Modifier.padding(bottom = if (useNavRail) 0.dp else 76.dp)
                                )
                            },
                            topBar = {
                                TopAppBar(
                                    title = {
                                        Text(
                                            text = lStr(R.string.app_name),
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    },
                                    actions = {
                                        Surface(
                                            modifier = Modifier
                                                .padding(end = 12.dp)
                                                .clip(RoundedCornerShape(999.dp))
                                                .clickable { navigateToTab(QueueRoute) }
                                                .testTag("topbar_queue_pill"),
                                            shape = RoundedCornerShape(999.dp),
                                            color = extras.glassContainer,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                val pillAccent = if (runningCount > 0) extras.accentSecondary else extras.accentPrimary
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
                                                        .clip(CircleShape)
                                                        .background(pillAccent)
                                                )
                                                Text(
                                                    text = if (runningCount > 0) {
                                                        lStr(R.string.active_badge, runningCount)
                                                    } else {
                                                        "$activeQueueCount/${settings.maxQueueCapacity}"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    },
                                    colors = TopAppBarDefaults.topAppBarColors(
                                        containerColor = Color.Transparent
                                    )
                                )
                            }
                        ) { innerPadding ->
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                            ) {
                                if (useNavRail) {
                                    NavigationRail(
                                        containerColor = extras.glassDock
                                    ) {
                                        tabs.forEach { tab ->
                                            val selected = currentDestination?.hasRoute(tab.route::class) == true
                                            NavigationRailItem(
                                                selected = selected,
                                                onClick = { navigateToTab(tab.route) },
                                                modifier = Modifier.testTag(tab.testTag),
                                                icon = {
                                                    val iconVector = if (selected) tab.selectedIcon else tab.unselectedIcon
                                                    if (tab.route is QueueRoute && activeQueueCount > 0) {
                                                        BadgedBox(badge = { Badge { Text("$activeQueueCount") } }) {
                                                            Icon(iconVector, contentDescription = lStr(tab.labelRes))
                                                        }
                                                    } else {
                                                        Icon(iconVector, contentDescription = lStr(tab.labelRes))
                                                    }
                                                },
                                                label = { Text(lStr(tab.labelRes)) }
                                            )
                                        }
                                    }
                                }

                                NavHost(
                                    navController = navController,
                                    startDestination = CaptureRoute,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    composable<CaptureRoute> {
                                        CaptureScreen(
                                            config = captureConfig,
                                            engineInitState = engineInitState,
                                            analysisState = analysisState,
                                            memoryTelemetry = memoryTelemetry,
                                            activeQueueCount = activeQueueCount,
                                            maxQueueLimit = settings.maxQueueCapacity,
                                            runningCount = runningCount,
                                            detectedLinkCount = detectedLinks.size,
                                            onUrlChange = viewModel::onUrlInputChange,
                                            onModeChange = viewModel::setMode,
                                            onVideoContainerChange = viewModel::setVideoContainer,
                                            onAudioContainerChange = viewModel::setAudioContainer,
                                            onVideoCodecChange = viewModel::setVideoCodec,
                                            onAudioCodecChange = viewModel::setAudioCodec,
                                            onResolutionChange = viewModel::setResolution,
                                            onLiveStreamToggle = viewModel::setLiveStreamMode,
                                            onAria2cToggle = viewModel::setUseAria2cOption,
                                            onAnalyzeClick = viewModel::analyzeFirstUrl,
                                            onAddToQueueClick = {
                                                ensureNotificationPermissionIfNeeded()
                                                viewModel.enqueueInputLinks()
                                            },
                                            onSavePresetsClick = viewModel::saveCurrentPresetsAsDefault,
                                            onDismissAnalysis = viewModel::dismissAnalysis,
                                            onEnqueueAnalyzed = { media, fmt ->
                                                ensureNotificationPermissionIfNeeded()
                                                viewModel.enqueueAnalyzedMedia(media, fmt)
                                            }
                                        )
                                    }

                                    composable<QueueRoute> {
                                        QueueScreen(
                                            queueItems = queueItems,
                                            memoryTelemetry = memoryTelemetry,
                                            activeQueueCount = activeQueueCount,
                                            maxQueueLimit = settings.maxQueueCapacity,
                                            runningCount = runningCount,
                                            onPauseItem = viewModel::pauseItem,
                                            onResumeItem = { id ->
                                                ensureNotificationPermissionIfNeeded()
                                                viewModel.resumeItem(id)
                                            },
                                            onCancelItem = viewModel::cancelItem,
                                            onMoveToFront = viewModel::moveToFront,
                                            onPauseAll = viewModel::pauseAll,
                                            onResumeAll = {
                                                ensureNotificationPermissionIfNeeded()
                                                viewModel.resumeAll()
                                            },
                                            onClearFailed = viewModel::clearFailed,
                                            onGoToCapture = { navigateToTab(CaptureRoute) }
                                        )
                                    }

                                    composable<LibraryRoute> {
                                        LibraryScreen(
                                            completedItems = completedItems,
                                            onPlayItem = viewModel::openPlayer,
                                            onShareItem = ::shareMediaItem,
                                            onDeleteItem = viewModel::cancelItem,
                                            onClearAll = viewModel::clearCompleted
                                        )
                                    }

                                    composable<EngineRoute> {
                                        EngineScreen(
                                            settings = settings,
                                            memoryTelemetry = memoryTelemetry,
                                            activeQueueCount = activeQueueCount,
                                            runningCount = runningCount,
                                            onLanguageChange = viewModel::setAppLanguage,
                                            onMaxConcurrentChange = viewModel::setMaxConcurrentDownloads,
                                            onMemoryGuardToggle = viewModel::setMemoryGuardEnabled,
                                            onMaxQueueCapacityChange = viewModel::setMaxQueueCapacity,
                                            onAria2cToggle = viewModel::setDefaultUseAria2c,
                                            onLiveFromStartToggle = viewModel::setLiveFromStart,
                                            onDarkModeToggle = viewModel::setDarkMode
                                        )
                                    }
                                }
                            }
                        }

                        if (!useNavRail) {
                            val navItems = tabs.map { tab ->
                                LiquidNavItem(
                                    label = lStr(tab.labelRes),
                                    selectedIcon = tab.selectedIcon,
                                    unselectedIcon = tab.unselectedIcon,
                                    testTag = tab.testTag,
                                    badgeCount = if (tab.route is QueueRoute) activeQueueCount else 0
                                )
                            }
                            LiquidFloatingNavBar(
                                items = navItems,
                                selectedIndex = selectedTabIndex,
                                onSelect = { idx -> navigateToTab(tabs[idx].route) },
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }

                        playingItem?.let { currentPlaying ->
                            MediaPlayerDialog(
                                item = currentPlaying,
                                onDismiss = viewModel::closePlayer,
                                onOpenWith = ::openWithExternalPlayer,
                                onShare = ::shareMediaItem
                            )
                        }
                    }
                }
            }
        }
    }
}
