package com.example.ui.navigation

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import androidx.navigation.toRoute
import com.example.R
import com.example.data.db.DownloadEntity
import com.example.data.model.MemoryPressureLevel
import com.example.ui.FluxViewModel
import com.example.ui.LocalAppResources
import com.example.ui.StudioEditorTab
import com.example.ui.components.LiquidAmbientBackdrop
import com.example.ui.components.LiquidFloatingNavBar
import com.example.ui.components.LiquidNavItem
import com.example.ui.components.MediaPlayerDialog
import com.example.ui.components.MiniNowPlayingBar
import com.example.ui.components.isAudioDownload
import com.example.ui.lStr
import com.example.ui.screens.CaptureScreen
import com.example.ui.screens.DjMixScreen
import com.example.ui.screens.EngineScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.QueueScreen
import com.example.ui.screens.StudioEditorScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.FluxDlTheme
import com.example.ui.theme.LocalLiquidExtras
import com.example.ui.withAppLanguage
import kotlinx.serialization.Serializable
import java.io.File

@Serializable object CaptureRoute
@Serializable object QueueRoute
@Serializable object LibraryRoute
@Serializable object StudioRoute
@Serializable object EngineRoute
@Serializable object DjMixRoute
@Serializable data class StudioEditorRoute(val openInCutter: Boolean = false)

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
    val grabSubMode by viewModel.grabSubMode.collectAsStateWithLifecycle()
    val onlineSearch by viewModel.onlineSearch.collectAsStateWithLifecycle()
    val analysisState by viewModel.analysisState.collectAsStateWithLifecycle()
    val queueItems by viewModel.queueItems.collectAsStateWithLifecycle()
    val completedItems by viewModel.completedItems.collectAsStateWithLifecycle()
    val libraryFolders by viewModel.libraryFolders.collectAsStateWithLifecycle()
    val libraryViewMode by viewModel.libraryViewMode.collectAsStateWithLifecycle()
    val librarySortField by viewModel.librarySortField.collectAsStateWithLifecycle()
    val activePlayback by viewModel.activePlayback.collectAsStateWithLifecycle()
    val playbackPlayer by viewModel.playbackPlayer.collectAsStateWithLifecycle()
    val playbackAudioFx by viewModel.playbackAudioFx.collectAsStateWithLifecycle()
    val isExpandingPlaylist by viewModel.isExpandingPlaylist.collectAsStateWithLifecycle()
    val queueViewMode by viewModel.queueViewMode.collectAsStateWithLifecycle()
    val studioEditorState by viewModel.studioEditor.collectAsStateWithLifecycle()
    val audioLabState by viewModel.audioLab.collectAsStateWithLifecycle()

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
            "mid", "midi" -> "audio/midi"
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

    fun shareMediaItems(items: List<DownloadEntity>) {
        if (items.isEmpty()) return
        if (items.size == 1) {
            shareMediaItem(items.first())
            return
        }
        val uris = ArrayList<Uri>(items.mapNotNull(::resolveContentUri))
        if (uris.isEmpty()) return
        val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "*/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            baseContext.startActivity(Intent.createChooser(intent, localizedContext.getString(R.string.player_share)))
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
    val isDjRoute = currentDestination?.hasRoute(DjMixRoute::class) == true
    val isStudioEditorRoute = currentDestination?.hasRoute(StudioEditorRoute::class) == true
    val isFullScreenStudio = isDjRoute || isStudioEditorRoute

    val tabs = remember {
        listOf(
            NavTab(CaptureRoute, R.string.nav_capture, Icons.Rounded.Link, Icons.Outlined.Link, "tab_capture"),
            NavTab(QueueRoute, R.string.nav_queue, Icons.Rounded.Download, Icons.Outlined.Download, "tab_queue"),
            NavTab(LibraryRoute, R.string.nav_library, Icons.Rounded.Folder, Icons.Outlined.Folder, "tab_library"),
            NavTab(StudioRoute, R.string.nav_studio, Icons.Rounded.GraphicEq, Icons.Outlined.GraphicEq, "tab_studio"),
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

    val reduceGpuLoad = settings.gpuGuardEnabled &&
        (memoryTelemetry.gpuPressure >= MemoryPressureLevel.HIGH || isFullScreenStudio)

    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0

    CompositionLocalProvider(LocalAppResources provides localizedContext.resources) {
        FluxDlTheme(darkTheme = settings.darkMode) {
            val extras = LocalLiquidExtras.current
            LiquidAmbientBackdrop(reduceGpuLoad = reduceGpuLoad) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useNavRail = maxWidth >= 600.dp

                    Box(modifier = Modifier.fillMaxSize()) {
                        Scaffold(
                            containerColor = Color.Transparent,
                            contentWindowInsets = if (isFullScreenStudio) WindowInsets(0, 0, 0, 0) else WindowInsets.safeDrawing,
                            snackbarHost = {
                                SnackbarHost(
                                    hostState = snackbarHostState,
                                    modifier = Modifier.padding(bottom = if (useNavRail || isFullScreenStudio || isImeVisible) 8.dp else 76.dp)
                                )
                            },
                            topBar = {
                                if (!isFullScreenStudio && !(isImeVisible && !useNavRail)) {
                                    TopAppBar(
                                        title = {
                                            Text(
                                                text = lStr(R.string.app_name),
                                                style = MaterialTheme.typography.headlineSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        colors = TopAppBarDefaults.topAppBarColors(
                                            containerColor = Color.Transparent
                                        )
                                    )
                                }
                            }
                        ) { innerPadding ->
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                            ) {
                                if (useNavRail && !isFullScreenStudio) {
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
                                            grabSubMode = grabSubMode,
                                            searchState = onlineSearch,
                                            engineInitState = engineInitState,
                                            analysisState = analysisState,
                                            activeQueueCount = activeQueueCount,
                                            maxQueueLimit = settings.maxQueueCapacity,
                                            runningCount = runningCount,
                                            detectedLinks = detectedLinks,
                                            isExpandingPlaylist = isExpandingPlaylist,
                                            useNavRail = useNavRail,
                                            onGrabSubModeChange = viewModel::setGrabSubMode,
                                            onSearchSurfaceChange = viewModel::setSearchSurfaceMode,
                                            onSearchPlatformSelect = viewModel::selectSearchPlatform,
                                            onSearchQueryChange = viewModel::setSearchQuery,
                                            onRunOnlineSearch = viewModel::runOnlineSearch,
                                            onToggleSearchSelection = viewModel::toggleSearchResultSelection,
                                            onUpdateBrowserPage = viewModel::updateBrowserPageState,
                                            onUpdateActiveBrowserMedia = viewModel::updateActiveBrowserMedia,
                                            onToggleStagedItem = viewModel::toggleStagedItem,
                                            onRemoveStagedItem = viewModel::removeStagedItem,
                                            onClearStagedItems = viewModel::clearSearchSelections,
                                            onEnqueueStagedOrFallback = { fallbackUrl, fallbackTitle ->
                                                ensureNotificationPermissionIfNeeded()
                                                viewModel.enqueueStagedOrFallback(fallbackUrl, fallbackTitle)
                                            },
                                            onInspectSpecificUrl = viewModel::analyzeSpecificUrl,
                                            onUrlChange = viewModel::onUrlInputChange,
                                            onApplyPreset = viewModel::applyQuickPreset,
                                            onActivateCustomConfig = viewModel::activateCustomConfig,
                                            onModeChange = viewModel::setMode,
                                            onVideoContainerChange = viewModel::setVideoContainer,
                                            onAudioContainerChange = viewModel::setAudioContainer,
                                            onVideoCodecChange = viewModel::setVideoCodec,
                                            onAudioCodecChange = viewModel::setAudioCodec,
                                            onResolutionChange = viewModel::setResolution,
                                            onPostProcessModeChange = viewModel::setPostProcessMode,
                                            onVocalCutStrengthChange = viewModel::setVocalCutStrength,
                                            onPreserveBassToggle = viewModel::setPreserveBass,
                                            onStemBalanceChange = viewModel::setStemBalance,
                                            onMidiInstrumentChange = viewModel::setMidiInstrument,
                                            onMidiSensitivityChange = viewModel::setMidiSensitivity,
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
                                            viewMode = queueViewMode,
                                            onViewModeChange = viewModel::setQueueViewMode,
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
                                            folders = libraryFolders,
                                            viewMode = libraryViewMode,
                                            sortField = librarySortField,
                                            onViewModeChange = viewModel::setLibraryViewMode,
                                            onSortFieldChange = viewModel::setLibrarySortField,
                                            onPlayItem = { entity ->
                                                ensureNotificationPermissionIfNeeded()
                                                viewModel.openPlayer(entity)
                                            },
                                            onShareItems = ::shareMediaItems,
                                            onDeleteItems = viewModel::deleteLibraryItems,
                                            onRenameItem = viewModel::renameLibraryItem,
                                            onCreateFolder = viewModel::createLibraryFolder,
                                            onRenameFolder = viewModel::renameLibraryFolder,
                                            onDeleteFolder = viewModel::deleteLibraryFolder,
                                            onMoveItemsToFolder = viewModel::moveLibraryItemsToFolder,
                                            onUpdateItemPosition = viewModel::updateLibraryItemPosition,
                                            onUpdateFolderPosition = viewModel::updateLibraryFolderPosition,
                                            onTidyPositions = viewModel::tidyLibraryPositions,
                                            onSendToAudioLab = { entity ->
                                                viewModel.loadLibraryItemIntoEditor(entity, openInCutter = false)
                                                navController.navigate(StudioEditorRoute(openInCutter = false)) {
                                                    launchSingleTop = true
                                                }
                                            },
                                            onOpenInBatchCutter = { entity ->
                                                viewModel.loadLibraryItemIntoEditor(entity, openInCutter = true)
                                                navController.navigate(StudioEditorRoute(openInCutter = true)) {
                                                    launchSingleTop = true
                                                }
                                            },
                                            onLoadToDjDeck = { deckId, entity ->
                                                viewModel.loadLibraryTrackToDj(deckId, entity)
                                                navController.navigate(DjMixRoute) {
                                                    launchSingleTop = true
                                                }
                                            }
                                        )
                                    }

                                    composable<StudioRoute> {
                                        StudioScreen(
                                            djMixerEngine = viewModel.djMixerEngine,
                                            audioLabState = audioLabState,
                                            completedItems = completedItems,
                                            folders = libraryFolders,
                                            onOpenDjMode = {
                                                navController.navigate(DjMixRoute) {
                                                    launchSingleTop = true
                                                }
                                            },
                                            onOpenEditor = { openInCutter ->
                                                viewModel.setStudioEditorTab(
                                                    if (openInCutter) StudioEditorTab.BATCH_CUTTER else StudioEditorTab.TIMELINE
                                                )
                                                navController.navigate(StudioEditorRoute(openInCutter = openInCutter)) {
                                                    launchSingleTop = true
                                                }
                                            },
                                            onOpenLibraryItemInEditor = { entity, openInCutter ->
                                                viewModel.loadLibraryItemIntoEditor(entity, openInCutter = openInCutter)
                                                navController.navigate(StudioEditorRoute(openInCutter = openInCutter)) {
                                                    launchSingleTop = true
                                                }
                                            },
                                            onOpenLocalUriInEditor = { uri, openInCutter ->
                                                viewModel.loadLocalUriIntoEditor(uri, openInCutter = openInCutter)
                                                navController.navigate(StudioEditorRoute(openInCutter = openInCutter)) {
                                                    launchSingleTop = true
                                                }
                                            },
                                            onSelectAudioLabLibraryItem = viewModel::selectAudioLabLibraryItem,
                                            onSelectAudioLabLocalUri = viewModel::selectAudioLabLocalUri,
                                            onUpdateAudioLabSettings = viewModel::updateAudioLabSettings,
                                            onPrepareAudioLabStems = { viewModel.prepareAudioLabStems(true) },
                                            onToggleAudioLabStemPreview = viewModel::toggleAudioLabStemPreview,
                                            onSeekAudioLabPreview = viewModel::seekAudioLabPreview,
                                            onExportAudioLabBalancedMix = viewModel::exportAudioLabBalancedMix,
                                            onRunAudioLabVocalCut = viewModel::runStudioAudioLabVocalCut,
                                            onRunAudioLabMidi = viewModel::runStudioAudioLabMidi
                                        )
                                    }

                                    composable<EngineRoute> {
                                        EngineScreen(
                                            settings = settings,
                                            memoryTelemetry = memoryTelemetry,
                                            onLanguageChange = viewModel::setAppLanguage,
                                            onMaxConcurrentChange = viewModel::setMaxConcurrentDownloads,
                                            onMemoryGuardToggle = viewModel::setMemoryGuardEnabled,
                                            onCpuGuardToggle = viewModel::setCpuGuardEnabled,
                                            onGpuGuardToggle = viewModel::setGpuGuardEnabled,
                                            onRenderModeChange = viewModel::setRenderComputeMode,
                                            onMaxQueueCapacityChange = viewModel::setMaxQueueCapacity,
                                            onAria2cToggle = viewModel::setDefaultUseAria2c,
                                            onLiveFromStartToggle = viewModel::setLiveFromStart,
                                            onDarkModeToggle = viewModel::setDarkMode
                                        )
                                    }

                                    composable<DjMixRoute> {
                                        DjMixScreen(
                                            djMixerEngine = viewModel.djMixerEngine,
                                            completedItems = completedItems,
                                            folders = libraryFolders,
                                            onLoadLibraryTrack = viewModel::loadLibraryTrackToDj,
                                            onLoadLocalUri = viewModel::loadLocalUriToDj,
                                            onExitDjMode = { navController.popBackStack() }
                                        )
                                    }

                                    composable<StudioEditorRoute> { backStack ->
                                        val isCutter = backStack.toRoute<StudioEditorRoute>().openInCutter
                                        StudioEditorScreen(
                                            state = studioEditorState,
                                            completedItems = completedItems,
                                            folders = libraryFolders,
                                            initialCutterMode = isCutter,
                                            onSelectTab = viewModel::setStudioEditorTab,
                                            onLoadLibraryItem = viewModel::loadLibraryItemIntoEditor,
                                            onLoadLocalUri = viewModel::loadLocalUriIntoEditor,
                                            onSelectClip = viewModel::selectTimelineClip,
                                            onMoveClipOrder = viewModel::moveTimelineClipOrder,
                                            onUndoTimeline = viewModel::undoTimelineEdit,
                                            onSplitAtPlayhead = viewModel::splitSelectedOrPlayheadClip,
                                            onDeleteSelectedClip = viewModel::deleteSelectedTimelineClip,
                                            onUpdateSelectedClip = viewModel::updateSelectedClip,
                                            onAddLibraryAudioLayer = viewModel::addLibraryAudioLayer,
                                            onAddLocalAudioLayer = viewModel::addLocalAudioLayer,
                                            onSelectAudioLayer = viewModel::selectAudioLayer,
                                            onMoveAudioLayerStart = viewModel::moveAudioLayerStart,
                                            onMoveAudioLayerOrder = viewModel::moveAudioLayerOrder,
                                            onUpdateAudioLayer = viewModel::updateSelectedAudioLayer,
                                            onSplitAudioLayer = viewModel::splitSelectedAudioLayer,
                                            onDeleteAudioLayer = viewModel::deleteSelectedAudioLayer,
                                            onAddTextLayer = viewModel::addTextLayer,
                                            onSelectTextLayer = viewModel::selectTextLayer,
                                            onUpdateTextLayer = viewModel::updateSelectedTextLayer,
                                            onMoveTextWindow = viewModel::moveTextLayerWindow,
                                            onMoveTextCanvas = viewModel::moveTextLayerCanvasPosition,
                                            onDeleteTextLayer = viewModel::deleteSelectedTextLayer,
                                            onAspectRatioChange = viewModel::setEditorAspectRatio,
                                            onOutputFormatChange = viewModel::setEditorOutputFormat,
                                            onRunVocalCut = viewModel::runSelectedClipVocalCut,
                                            onExportTimeline = viewModel::exportTimelineProject,
                                            onAddCutterSplit = viewModel::addCutterSplitAtPlayhead,
                                            onAutoDetectSilence = viewModel::autoDetectCutterSilenceSplits,
                                            onSplitEqualParts = viewModel::splitCutterEqualParts,
                                            onCutterNamingModeChange = viewModel::setCutterNamingMode,
                                            onCutterBulkNamesChange = viewModel::setCutterBulkNamesText,
                                            onApplyBulkCutterNames = viewModel::applyBulkNamesToCutterSegments,
                                            onLoadCurrentNamesToBulk = viewModel::loadCurrentSliceNamesIntoBulkBox,
                                            onAutoSplitToMatchBulkCount = viewModel::autoSplitToMatchBulkNamesCount,
                                            onRenameCutterSegment = viewModel::renameCutterSegment,
                                            onToggleCutterSegmentAudioOnly = viewModel::toggleCutterSegmentAudioOnly,
                                            onUpdateCutterSegment = viewModel::updateCutterSegment,
                                            onDeleteCutterSegment = viewModel::deleteCutterSegment,
                                            onCutterFolderNameChange = viewModel::setCutterFolderName,
                                            onCutterOutputFormatChange = viewModel::setCutterOutputFormat,
                                            onExportCutterBatch = viewModel::exportCutterBatch,
                                            onExit = { navController.popBackStack() }
                                        )
                                    }
                                }
                            }
                        }

                        val showBottomNav = !useNavRail && !isFullScreenStudio && !isImeVisible
                        val showMiniPlayer = activePlayback.activeItem != null &&
                            !activePlayback.isDialogExpanded &&
                            !isImeVisible &&
                            !isDjRoute

                        if (showBottomNav || showMiniPlayer) {
                            Column(
                                modifier = Modifier.align(Alignment.BottomCenter),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (showMiniPlayer) {
                                    MiniNowPlayingBar(
                                        playbackState = activePlayback,
                                        onExpand = viewModel::reopenActivePlayer,
                                        onTogglePlayPause = viewModel::togglePlaybackPlayPause,
                                        onPreviousTrack = viewModel::playPreviousInFolder,
                                        onNextTrack = viewModel::playNextInFolder,
                                        onStopClose = viewModel::stopBackgroundPlayback,
                                        modifier = if (showBottomNav) Modifier else Modifier.navigationBarsPadding()
                                    )
                                }
                                if (showBottomNav) {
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
                                        onSelect = { idx -> navigateToTab(tabs[idx].route) }
                                    )
                                }
                            }
                        }

                        if (activePlayback.isDialogExpanded) {
                            activePlayback.activeItem?.let { currentPlaying ->
                                MediaPlayerDialog(
                                    item = currentPlaying,
                                    playbackState = activePlayback,
                                    player = playbackPlayer,
                                    audioFxState = playbackAudioFx,
                                    onMinimize = viewModel::minimizePlayer,
                                    onStopClose = viewModel::stopBackgroundPlayback,
                                    onTogglePlayPause = viewModel::togglePlaybackPlayPause,
                                    onSeekTo = viewModel::seekPlaybackTo,
                                    onSkipBy = viewModel::skipPlaybackBy,
                                    onPreviousTrack = viewModel::playPreviousInFolder,
                                    onNextTrack = viewModel::playNextInFolder,
                                    onJumpToTrack = viewModel::jumpToFolderQueueIndex,
                                    onCycleRepeatMode = viewModel::cyclePlaybackRepeatMode,
                                    onSetSpeed = viewModel::setPlaybackSpeed,
                                    onToggleMute = viewModel::togglePlaybackMute,
                                    onToggleEq = viewModel::setPlaybackEqEnabled,
                                    onBandGainChange = viewModel::setPlaybackEqBand,
                                    onBassStrengthChange = viewModel::setPlaybackBassStrength,
                                    onApplyPreset = viewModel::applyPlaybackEqPreset,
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
}
