package com.example.ui

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import android.provider.OpenableColumns
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.FluxDlApplication
import com.example.R
import com.example.data.db.DownloadEntity
import com.example.data.db.LibraryFolderEntity
import com.example.data.model.AnalyzedMedia
import com.example.data.model.AppLanguage
import com.example.data.model.AudioCodecPref
import com.example.data.model.AudioContainer
import com.example.data.model.AudioPostProcessMode
import com.example.data.model.DownloadMode
import com.example.data.model.DownloadRequestSpec
import com.example.data.model.DownloadStatus
import com.example.data.model.EngineInitState
import com.example.data.model.FormatOption
import com.example.data.model.MemoryTelemetry
import com.example.data.model.OnlineSearchResult
import com.example.data.model.RenderComputeMode
import com.example.data.model.ResolutionPref
import com.example.data.model.SearchPlatform
import com.example.data.model.SourcePlatform
import com.example.data.model.VideoCodecPref
import com.example.data.model.VideoContainer
import com.example.data.model.sanitizeMediaFileName
import com.example.data.settings.EngineSettings
import com.example.engine.AudioLayer
import com.example.engine.CutterSegment
import com.example.engine.DeckId
import com.example.engine.DjMixerEngine
import com.example.engine.EditorAspectRatio
import com.example.engine.EditorOutputFormat
import com.example.engine.EditorVideoFilter
import com.example.engine.FolderPlaybackQueue
import com.example.engine.FolderQueueResult
import com.example.engine.InteractiveStemsSession
import com.example.engine.LiveStemPreviewPlayer
import com.example.engine.MediaEditorEngine
import com.example.engine.MidiInstrumentPreset
import com.example.engine.OpenSourceAudioProcessor
import com.example.engine.PlaybackAudioFxState
import com.example.engine.PlaybackEqPreset
import com.example.engine.PrismPlaybackService
import com.example.engine.TextLayer
import com.example.engine.TimelineClip
import com.example.ui.components.isMidiDownload
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URLDecoder
import java.net.URLEncoder

enum class StudioEditorTab {
    TIMELINE,
    BATCH_CUTTER
}

enum class CutterNamingMode {
    PER_SLICE,
    BATCH_TEXT
}

data class TimelineSnapshot(
    val clips: List<TimelineClip>,
    val audioLayers: List<AudioLayer>,
    val textLayers: List<TextLayer>
)

data class StudioAudioLabUiState(
    val sourceTitle: String = "",
    val sourcePathOrUri: String? = null,
    val isSourceVideo: Boolean = false,
    val vocalCutStrength: Float = 0.92f,
    val preserveBass: Boolean = true,
    val stemBalance: Float = 0.0f,
    val hasPreparedStems: Boolean = false,
    val isPreviewPlaying: Boolean = false,
    val previewPositionMs: Long = 0L,
    val previewDurationMs: Long = 0L,
    val midiInstrument: MidiInstrumentPreset = MidiInstrumentPreset.PIANO,
    val midiSensitivity: Float = 0.65f,
    val isProcessing: Boolean = false,
    val progress: Float = 0f,
    val statusText: String = ""
)

data class StudioEditorUiState(
    val activeTab: StudioEditorTab = StudioEditorTab.TIMELINE,
    val isLoadingMedia: Boolean = false,
    val sourceTitle: String = "",
    val sourcePathOrUri: String? = null,
    val sourceThumbnailUrl: String? = null,
    val isSourceVideo: Boolean = false,
    val sourceDurationMs: Long = 0L,
    val waveformPeaks: List<Float> = emptyList(),
    val clips: List<TimelineClip> = emptyList(),
    val selectedClipId: String? = null,
    val audioLayers: List<AudioLayer> = emptyList(),
    val selectedAudioLayerId: String? = null,
    val textLayers: List<TextLayer> = emptyList(),
    val selectedTextLayerId: String? = null,
    val aspectRatio: EditorAspectRatio = EditorAspectRatio.ORIGINAL,
    val outputFormat: EditorOutputFormat = EditorOutputFormat.AUTO_SOURCE,
    val undoStack: List<TimelineSnapshot> = emptyList(),
    val cutterSegments: List<CutterSegment> = emptyList(),
    val cutterFolderName: String = "",
    val cutterOutputFormat: EditorOutputFormat = EditorOutputFormat.AUTO_SOURCE,
    val cutterNamingMode: CutterNamingMode = CutterNamingMode.PER_SLICE,
    val cutterBulkNamesText: String = "",
    val isDetectingSilence: Boolean = false,
    val isExporting: Boolean = false,
    val exportProgress: Float = 0f,
    val exportStatusText: String = "",
    val playheadMs: Long = 0L
)

sealed interface AnalysisUiState {
    data object Idle : AnalysisUiState
    data class Loading(val url: String) : AnalysisUiState
    data class Success(val media: AnalyzedMedia) : AnalysisUiState
    data class Error(val message: String) : AnalysisUiState
}

enum class GrabSubMode {
    PASTE_LINK,
    ONLINE_SEARCH
}

enum class SearchSurfaceMode {
    SEARCH_FEED,
    BUILT_IN_BROWSER
}

data class OnlineSearchUiState(
    val query: String = "",
    val selectedPlatform: SearchPlatform = SearchPlatform.YOUTUBE,
    val surfaceMode: SearchSurfaceMode = SearchSurfaceMode.BUILT_IN_BROWSER,
    val isSearching: Boolean = false,
    val results: List<OnlineSearchResult> = emptyList(),
    val selectedUrls: Set<String> = emptySet(),
    val stagedItems: List<OnlineSearchResult> = emptyList(),
    val browserCurrentUrl: String = "https://m.youtube.com/",
    val browserPageTitle: String = "YouTube",
    val activeBrowserMediaUrl: String? = null,
    val activeBrowserMediaTitle: String? = null,
    val activeBrowserMediaThumb: String? = null,
    val errorMessage: String? = null
)

data class CaptureConfigState(
    val urlInput: String = "",
    val mode: DownloadMode = DownloadMode.VIDEO_AUDIO,
    val videoContainer: VideoContainer = VideoContainer.AUTO,
    val audioContainer: AudioContainer = AudioContainer.M4A,
    val videoCodec: VideoCodecPref = VideoCodecPref.AUTO,
    val audioCodec: AudioCodecPref = AudioCodecPref.AUTO,
    val resolution: ResolutionPref = ResolutionPref.BEST,
    val postProcessMode: AudioPostProcessMode = AudioPostProcessMode.NONE,
    val vocalCutStrength: Float = 0.92f,
    val preserveBass: Boolean = true,
    val stemBalance: Float = 1.0f,
    val midiInstrument: MidiInstrumentPreset = MidiInstrumentPreset.PIANO,
    val midiSensitivity: Float = 0.65f,
    val liveStreamMode: Boolean = false,
    val useAria2c: Boolean = false,
    val useCustomConfig: Boolean = false
)

enum class QueueViewMode {
    LIST,
    GRID
}

enum class LibraryViewMode {
    GRID,
    LIST,
    TABLE,
    FREE_POSITION
}

enum class LibrarySortField {
    DATE_DESC,
    DATE_ASC,
    NAME_ASC,
    NAME_DESC,
    SIZE_DESC,
    TYPE_ASC
}

data class ActivePlaybackUiState(
    val activeItem: DownloadEntity? = null,
    val queueItems: List<DownloadEntity> = emptyList(),
    val currentIndex: Int = 0,
    val folderName: String = "",
    val isDialogExpanded: Boolean = false,
    val isPlaying: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val playbackSpeed: Float = 1.0f,
    val isMuted: Boolean = false,
    val hasPrevious: Boolean = false,
    val hasNext: Boolean = false,
    val isMidiFallback: Boolean = false
)

class FluxViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as FluxDlApplication
    private val dao = app.database.downloadDao()
    private val folderDao = app.database.folderDao()
    private val settingsRepo = app.settingsRepository
    private val queueManager = app.queueManager
    private val extractorEngine = app.extractorEngine
    private val exporter = app.exporter
    private val memoryMonitor = app.memoryMonitor
    val djMixerEngine: DjMixerEngine = app.djMixerEngine

    val engineInitState: StateFlow<EngineInitState> = extractorEngine.initState
    val memoryTelemetry: StateFlow<MemoryTelemetry> = memoryMonitor.telemetry

    val settings: StateFlow<EngineSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), EngineSettings())

    val queueItems: StateFlow<List<DownloadEntity>> = combine(
        dao.observeQueueDownloads(),
        queueManager.liveProgressOverlay
    ) { items, overlay ->
        items.map { entity ->
            val snap = overlay[entity.id]
            if (snap != null && entity.status.isActiveOrPending()) {
                entity.copy(
                    progressPercent = snap.progress,
                    etaSeconds = snap.etaSeconds,
                    statusLine = snap.statusLine
                )
            } else {
                entity
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val completedItems: StateFlow<List<DownloadEntity>> = dao.observeCompletedDownloads()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val libraryFolders: StateFlow<List<LibraryFolderEntity>> = folderDao.observeAllFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _captureConfig = MutableStateFlow(CaptureConfigState())
    val captureConfig: StateFlow<CaptureConfigState> = _captureConfig.asStateFlow()

    private val _grabSubMode = MutableStateFlow(GrabSubMode.PASTE_LINK)
    val grabSubMode: StateFlow<GrabSubMode> = _grabSubMode.asStateFlow()

    private val _onlineSearch = MutableStateFlow(OnlineSearchUiState())
    val onlineSearch: StateFlow<OnlineSearchUiState> = _onlineSearch.asStateFlow()
    private var onlineSearchJob: Job? = null
    private var lastSearchedSignature: String? = null

    private val _analysisState = MutableStateFlow<AnalysisUiState>(AnalysisUiState.Idle)
    val analysisState: StateFlow<AnalysisUiState> = _analysisState.asStateFlow()

    private val _playingItem = MutableStateFlow<DownloadEntity?>(null)
    val playingItem: StateFlow<DownloadEntity?> = _playingItem.asStateFlow()

    private val _activePlayback = MutableStateFlow(ActivePlaybackUiState())
    val activePlayback: StateFlow<ActivePlaybackUiState> = _activePlayback.asStateFlow()

    private val _playbackPlayer = MutableStateFlow<Player?>(null)
    val playbackPlayer: StateFlow<Player?> = _playbackPlayer.asStateFlow()

    val playbackAudioFx: StateFlow<PlaybackAudioFxState> = PrismPlaybackService.audioFxState

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var pendingPlayQueue: FolderQueueResult? = null
    private var playbackTickerJob: Job? = null

    private val _isExpandingPlaylist = MutableStateFlow(false)
    val isExpandingPlaylist: StateFlow<Boolean> = _isExpandingPlaylist.asStateFlow()

    private val _queueViewMode = MutableStateFlow(QueueViewMode.LIST)
    val queueViewMode: StateFlow<QueueViewMode> = _queueViewMode.asStateFlow()

    private val _libraryViewMode = MutableStateFlow(LibraryViewMode.GRID)
    val libraryViewMode: StateFlow<LibraryViewMode> = _libraryViewMode.asStateFlow()

    private val _librarySortField = MutableStateFlow(LibrarySortField.DATE_DESC)
    val librarySortField: StateFlow<LibrarySortField> = _librarySortField.asStateFlow()

    private val _studioEditor = MutableStateFlow(StudioEditorUiState())
    val studioEditor: StateFlow<StudioEditorUiState> = _studioEditor.asStateFlow()

    private val _audioLab = MutableStateFlow(StudioAudioLabUiState())
    val audioLab: StateFlow<StudioAudioLabUiState> = _audioLab.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private val stemPreviewPlayer = LiveStemPreviewPlayer()
    private var activeStemsSession: InteractiveStemsSession? = null
    private var preparedStemsSignature: String? = null

    init {
        viewModelScope.launch {
            val initial = settingsRepo.settingsFlow.first()
            _captureConfig.value = _captureConfig.value.copy(
                mode = initial.defaultMode,
                videoContainer = initial.defaultVideoContainer,
                audioContainer = initial.defaultAudioContainer,
                videoCodec = initial.defaultVideoCodec,
                audioCodec = initial.defaultAudioCodec,
                resolution = initial.defaultResolution,
                useAria2c = initial.useAria2c
            )
            if (PrismPlaybackService.hasActiveSession()) {
                ensureMediaControllerConnected()
            }
        }
    }

    fun setGrabSubMode(mode: GrabSubMode) {
        _grabSubMode.value = mode
        if (mode == GrabSubMode.ONLINE_SEARCH && _onlineSearch.value.results.isEmpty() && _onlineSearch.value.query.isBlank()) {
            _onlineSearch.value = _onlineSearch.value.copy(
                selectedPlatform = SearchPlatform.YOUTUBE,
                surfaceMode = SearchSurfaceMode.BUILT_IN_BROWSER,
                browserCurrentUrl = "https://m.youtube.com/",
                browserPageTitle = "YouTube"
            )
        }
    }

    fun setSearchSurfaceMode(mode: SearchSurfaceMode) {
        val current = _onlineSearch.value
        val inferredQuery = if (mode == SearchSurfaceMode.SEARCH_FEED && current.query.isBlank()) {
            extractQueryFromSearchUrl(current.browserCurrentUrl).orEmpty()
        } else {
            current.query
        }
        _onlineSearch.value = current.copy(
            surfaceMode = mode,
            query = inferredQuery,
            errorMessage = null
        )
        if (mode == SearchSurfaceMode.SEARCH_FEED && inferredQuery.isNotBlank()) {
            val sig = "${current.selectedPlatform.name}|${inferredQuery.trim()}"
            if (current.results.isEmpty() || lastSearchedSignature != sig) {
                runOnlineSearch()
            }
        }
    }

    fun setSearchQuery(query: String) {
        _onlineSearch.value = _onlineSearch.value.copy(query = query, errorMessage = null)
    }

    fun selectSearchPlatform(platform: SearchPlatform) {
        val current = _onlineSearch.value
        val q = current.query.trim()
        val encoded = URLEncoder.encode(q.ifBlank { "music" }, "UTF-8")
        val targetPage = if (q.isNotBlank()) {
            String.format(platform.searchPageTemplate, encoded)
        } else {
            when (platform) {
                SearchPlatform.YOUTUBE -> "https://m.youtube.com/"
                SearchPlatform.YOUTUBE_MUSIC -> "https://music.youtube.com/"
                SearchPlatform.SOUNDCLOUD -> "https://m.soundcloud.com/"
                SearchPlatform.BILIBILI -> "https://m.bilibili.com/"
                SearchPlatform.PEERTUBE -> "https://sepiasearch.org/"
                SearchPlatform.ARCHIVE -> "https://archive.org/"
                SearchPlatform.WEB -> "https://duckduckgo.com/"
            }
        }
        val platformChanged = current.selectedPlatform != platform
        onlineSearchJob?.cancel()
        _onlineSearch.value = current.copy(
            selectedPlatform = platform,
            isSearching = false,
            results = if (platformChanged) emptyList() else current.results,
            browserCurrentUrl = targetPage,
            errorMessage = null
        )
        if (platformChanged && current.surfaceMode == SearchSurfaceMode.SEARCH_FEED && q.isNotBlank()) {
            runOnlineSearch()
        }
    }

    private fun extractQueryFromSearchUrl(url: String): String? {
        val match = Regex("""[?&](?:search_query|q|keyword|search)=([^&#]+)""", RegexOption.IGNORE_CASE).find(url)
            ?: return null
        return runCatching { URLDecoder.decode(match.groupValues[1], "UTF-8").trim() }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
    }

    fun updateBrowserPageState(url: String, title: String) {
        _onlineSearch.value = _onlineSearch.value.copy(
            browserCurrentUrl = url,
            browserPageTitle = title.ifBlank { _onlineSearch.value.selectedPlatform.displayName }
        )
    }

    fun updateActiveBrowserMedia(url: String?, title: String?, thumbnailUrl: String?) {
        val cleanUrl = url?.trim()?.takeIf { it.startsWith("http") }
        _onlineSearch.value = _onlineSearch.value.copy(
            activeBrowserMediaUrl = cleanUrl,
            activeBrowserMediaTitle = title?.trim()?.takeIf { it.isNotBlank() },
            activeBrowserMediaThumb = thumbnailUrl?.trim()?.takeIf { it.startsWith("http") }
        )
    }

    private fun canonicalMediaKey(url: String): String {
        val trimmed = url.trim()
        val ytWatch = Regex("""[?&]v=([A-Za-z0-9_-]{6,})""").find(trimmed)?.groupValues?.getOrNull(1)
        if (!ytWatch.isNullOrBlank()) return "yt:$ytWatch"
        val ytShort = Regex("""(?:youtu\.be|youtube\.com/shorts|youtube\.com/live)/([A-Za-z0-9_-]{6,})""").find(trimmed)?.groupValues?.getOrNull(1)
        if (!ytShort.isNullOrBlank()) return "yt:$ytShort"
        return trimmed.substringBefore('#').trimEnd('/')
    }

    fun toggleSearchResultSelection(url: String) {
        val state = _onlineSearch.value
        val key = canonicalMediaKey(url)
        val existingIdx = state.stagedItems.indexOfFirst { canonicalMediaKey(it.url) == key }
        val updatedStaged = if (existingIdx >= 0) {
            state.stagedItems.toMutableList().apply { removeAt(existingIdx) }
        } else {
            val found = state.results.firstOrNull { canonicalMediaKey(it.url) == key }
                ?: OnlineSearchResult(
                    id = key,
                    title = url,
                    url = url,
                    uploader = state.selectedPlatform.displayName,
                    durationSec = 0L,
                    thumbnailUrl = inferThumbnailForUrl(url),
                    platform = SourcePlatform.detect(url)
                )
            state.stagedItems + found
        }
        _onlineSearch.value = state.copy(
            stagedItems = updatedStaged,
            selectedUrls = updatedStaged.map { it.url }.toSet()
        )
    }

    fun toggleStagedItem(
        url: String,
        title: String,
        thumbnailUrl: String? = null,
        emitFeedback: Boolean = true
    ): Boolean {
        val cleanUrl = extractUrls(url).firstOrNull() ?: url.trim()
        if (!cleanUrl.startsWith("http")) return false
        val state = _onlineSearch.value
        val key = canonicalMediaKey(cleanUrl)
        val existingIdx = state.stagedItems.indexOfFirst { canonicalMediaKey(it.url) == key }
        return if (existingIdx >= 0) {
            val updated = state.stagedItems.toMutableList().apply { removeAt(existingIdx) }
            _onlineSearch.value = state.copy(
                stagedItems = updated,
                selectedUrls = updated.map { it.url }.toSet()
            )
            if (emitFeedback) {
                _snackbarEvents.tryEmit(lMsg(R.string.msg_removed_from_list, updated.size))
            }
            false
        } else {
            val resolvedTitle = title.trim().ifBlank { state.browserPageTitle }.ifBlank { cleanUrl }
            val resolvedThumb = thumbnailUrl?.takeIf { it.startsWith("http") } ?: inferThumbnailForUrl(cleanUrl)
            val entry = OnlineSearchResult(
                id = "${key}_${System.currentTimeMillis()}",
                title = resolvedTitle,
                url = cleanUrl,
                uploader = state.selectedPlatform.displayName,
                durationSec = 0L,
                thumbnailUrl = resolvedThumb,
                platform = SourcePlatform.detect(cleanUrl)
            )
            val updated = state.stagedItems + entry
            _onlineSearch.value = state.copy(
                stagedItems = updated,
                selectedUrls = updated.map { it.url }.toSet()
            )
            if (emitFeedback) {
                _snackbarEvents.tryEmit(lMsg(R.string.msg_added_to_list, resolvedTitle.take(28), updated.size))
            }
            true
        }
    }

    fun removeStagedItem(url: String) {
        val state = _onlineSearch.value
        val key = canonicalMediaKey(url)
        val updated = state.stagedItems.filterNot { canonicalMediaKey(it.url) == key }
        _onlineSearch.value = state.copy(
            stagedItems = updated,
            selectedUrls = updated.map { it.url }.toSet()
        )
    }

    fun clearSearchSelections() {
        _onlineSearch.value = _onlineSearch.value.copy(
            selectedUrls = emptySet(),
            stagedItems = emptyList()
        )
    }

    private fun inferThumbnailForUrl(url: String): String? {
        val ytId = Regex("""(?:[?&]v=|youtu\.be/|/shorts/|/live/)([A-Za-z0-9_-]{11})""").find(url)?.groupValues?.getOrNull(1)
        return ytId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }
    }

    fun runOnlineSearch() {
        val st = _onlineSearch.value
        val cleanQuery = st.query.trim()
        if (cleanQuery.isBlank()) {
            _snackbarEvents.tryEmit(lMsg(R.string.search_empty_hint))
            return
        }

        // Update built-in browser destination URL as well so user can switch seamlessly between Open Search and Browser
        val encoded = URLEncoder.encode(cleanQuery, "UTF-8")
        val browserSearchUrl = String.format(st.selectedPlatform.searchPageTemplate, encoded)

        if (st.surfaceMode == SearchSurfaceMode.BUILT_IN_BROWSER) {
            _onlineSearch.value = st.copy(
                surfaceMode = SearchSurfaceMode.BUILT_IN_BROWSER,
                browserCurrentUrl = browserSearchUrl
            )
            return
        }

        val targetPlatform = st.selectedPlatform
        onlineSearchJob?.cancel()
        onlineSearchJob = viewModelScope.launch {
            _onlineSearch.value = _onlineSearch.value.copy(
                isSearching = true,
                errorMessage = null,
                browserCurrentUrl = browserSearchUrl
            )
            val res = extractorEngine.searchOnline(cleanQuery, targetPlatform, limit = 15)
            // Guard against stale platform switch
            if (_onlineSearch.value.selectedPlatform != targetPlatform) return@launch
            lastSearchedSignature = "${targetPlatform.name}|$cleanQuery"
            _onlineSearch.value = res.fold(
                onSuccess = { items ->
                    _onlineSearch.value.copy(
                        isSearching = false,
                        results = items,
                        errorMessage = if (items.isEmpty()) lMsg(R.string.search_no_results) else null
                    )
                },
                onFailure = { err ->
                    _onlineSearch.value.copy(
                        isSearching = false,
                        errorMessage = err.message ?: "Search failed"
                    )
                }
            )
        }
    }

    fun enqueueSearchItems(items: List<OnlineSearchResult>) {
        if (items.isEmpty()) return
        val cfg = _captureConfig.value
        val specs = items.map { item ->
            DownloadRequestSpec(
                url = item.url,
                title = item.title,
                uploader = item.uploader,
                thumbnailUrl = item.thumbnailUrl,
                durationSec = item.durationSec,
                mode = cfg.mode,
                videoContainer = cfg.videoContainer,
                audioContainer = cfg.audioContainer,
                videoCodec = cfg.videoCodec,
                audioCodec = cfg.audioCodec,
                resolution = cfg.resolution,
                isLiveStream = cfg.liveStreamMode || item.platform == SourcePlatform.YOUTUBE_LIVE,
                useAria2c = cfg.useAria2c,
                postProcessMode = cfg.postProcessMode,
                vocalCutStrength = cfg.vocalCutStrength,
                preserveBass = cfg.preserveBass,
                stemBalance = cfg.stemBalance,
                midiInstrumentName = cfg.midiInstrument.name,
                midiSensitivity = cfg.midiSensitivity
            )
        }
        viewModelScope.launch {
            val result = queueManager.enqueueBatch(specs)
            val enqueuedKeys = items.map { canonicalMediaKey(it.url) }.toSet()
            val remainingStaged = _onlineSearch.value.stagedItems.filterNot { canonicalMediaKey(it.url) in enqueuedKeys }
            _onlineSearch.value = _onlineSearch.value.copy(
                stagedItems = remainingStaged,
                selectedUrls = remainingStaged.map { it.url }.toSet()
            )
            val msg = buildString {
                append(lMsg(R.string.msg_batch_queued, result.addedCount, result.currentQueueCount))
                if (result.skippedDueToLimitCount > 0) {
                    append(lMsg(R.string.msg_batch_skipped, result.skippedDueToLimitCount))
                }
            }
            _snackbarEvents.tryEmit(msg)
        }
    }

    fun enqueueStagedOrFallback(fallbackUrl: String?, fallbackTitle: String?) {
        val staged = _onlineSearch.value.stagedItems
        if (staged.isNotEmpty()) {
            enqueueSearchItems(staged)
        } else if (!fallbackUrl.isNullOrBlank()) {
            enqueueBrowserUrl(fallbackUrl, fallbackTitle)
        }
    }

    fun enqueueBrowserUrl(rawUrl: String, pageTitle: String? = null) {
        val urls = extractUrls(rawUrl)
        val clean = urls.firstOrNull() ?: rawUrl.trim().takeIf { it.startsWith("http") }
        if (clean == null) {
            _snackbarEvents.tryEmit(lMsg(R.string.msg_no_links))
            return
        }
        val cfg = _captureConfig.value
        val platform = SourcePlatform.detect(clean)
        viewModelScope.launch {
            val template = DownloadRequestSpec(
                url = clean,
                title = pageTitle?.takeIf { it.isNotBlank() },
                thumbnailUrl = inferThumbnailForUrl(clean),
                mode = cfg.mode,
                videoContainer = cfg.videoContainer,
                audioContainer = cfg.audioContainer,
                videoCodec = cfg.videoCodec,
                audioCodec = cfg.audioCodec,
                resolution = cfg.resolution,
                isLiveStream = cfg.liveStreamMode || platform == SourcePlatform.YOUTUBE_LIVE,
                useAria2c = cfg.useAria2c,
                postProcessMode = cfg.postProcessMode,
                vocalCutStrength = cfg.vocalCutStrength,
                preserveBass = cfg.preserveBass,
                stemBalance = cfg.stemBalance,
                midiInstrumentName = cfg.midiInstrument.name,
                midiSensitivity = cfg.midiSensitivity
            )
            if (SourcePlatform.isPlaylistUrl(clean)) {
                _isExpandingPlaylist.value = true
                val remaining = (settings.value.maxQueueCapacity - getActiveQueueCount(queueItems.value)).coerceIn(1, 100)
                val extracted = extractorEngine.extractPlaylistSpecs(clean, template, remaining).getOrNull().orEmpty()
                _isExpandingPlaylist.value = false
                if (extracted.isNotEmpty()) {
                    val res = queueManager.enqueueBatch(extracted)
                    _snackbarEvents.tryEmit(lMsg(R.string.msg_playlist_queued, res.addedCount, res.currentQueueCount))
                    return@launch
                }
            }
            val res = queueManager.enqueueSingle(template)
            if (res.addedCount > 0) {
                _snackbarEvents.tryEmit(lMsg(R.string.msg_added_queue, (pageTitle ?: clean).take(32), res.currentQueueCount))
            } else {
                _snackbarEvents.tryEmit(lMsg(R.string.msg_queue_full, res.currentQueueCount))
            }
        }
    }

    fun analyzeSpecificUrl(url: String) {
        viewModelScope.launch {
            _analysisState.value = AnalysisUiState.Loading(url)
            val result = extractorEngine.analyzeUrl(url)
            _analysisState.value = result.fold(
                onSuccess = { AnalysisUiState.Success(it) },
                onFailure = { err -> AnalysisUiState.Error(err.message ?: "Unable to analyze link") }
            )
        }
    }

    // DJ Console loading directly from Library / Device Storage lives inside DjMixScreen

    fun loadLibraryTrackToDj(deckId: DeckId, entity: DownloadEntity) {
        val src = entity.outputFilePath?.takeIf { File(it).exists() } ?: entity.publicUriString ?: return
        djMixerEngine.loadTrack(
            deckId = deckId,
            pathOrUri = src,
            title = entity.title,
            subtitle = entity.uploader.ifBlank { entity.displayCodecLabel }
        )
    }

    fun loadLocalUriToDj(deckId: DeckId, uri: Uri) {
        val title = resolveDisplayName(uri) ?: "Device Track"
        djMixerEngine.loadTrack(
            deckId = deckId,
            pathOrUri = uri.toString(),
            title = title,
            subtitle = "Local Device Storage"
        )
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return runCatching {
            app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0)?.substringBeforeLast('.') else null
            }
        }.getOrNull() ?: uri.lastPathSegment?.substringBeforeLast('.')
    }

    fun onUrlInputChange(text: String) {
        val detectedLive = text.contains("youtube.com/live/", ignoreCase = true) ||
            text.contains("twitch.tv/", ignoreCase = true)
        _captureConfig.value = _captureConfig.value.copy(
            urlInput = text,
            liveStreamMode = if (detectedLive) true else _captureConfig.value.liveStreamMode
        )
    }

    private fun lMsg(@StringRes id: Int, vararg args: Any): String {
        val loc = app.withAppLanguage(settings.value.appLanguage)
        return if (args.isEmpty()) loc.getString(id) else loc.getString(id, *args)
    }

    fun emitMessage(message: String) {
        _snackbarEvents.tryEmit(message)
    }

    fun handleIncomingSharedText(sharedText: String) {
        val extracted = extractUrls(sharedText)
        if (extracted.isNotEmpty()) {
            val joined = extracted.joinToString("\n")
            _grabSubMode.value = GrabSubMode.PASTE_LINK
            onUrlInputChange(joined)
            _snackbarEvents.tryEmit(lMsg(R.string.msg_link_imported))
        } else if (sharedText.isNotBlank()) {
            _grabSubMode.value = GrabSubMode.PASTE_LINK
            onUrlInputChange(sharedText)
        }
    }

    fun applyQuickPreset(
        mode: DownloadMode,
        resolution: ResolutionPref,
        videoCodec: VideoCodecPref,
        videoContainer: VideoContainer,
        audioCodec: AudioCodecPref,
        audioContainer: AudioContainer,
        postProcessMode: AudioPostProcessMode = AudioPostProcessMode.NONE
    ) {
        _captureConfig.value = _captureConfig.value.copy(
            mode = mode,
            resolution = resolution,
            videoCodec = videoCodec,
            videoContainer = videoContainer,
            audioCodec = audioCodec,
            audioContainer = audioContainer,
            postProcessMode = postProcessMode,
            useCustomConfig = false
        )
    }

    fun activateCustomConfig() {
        _captureConfig.value = _captureConfig.value.copy(useCustomConfig = true)
    }

    fun setMode(mode: DownloadMode) {
        _captureConfig.value = _captureConfig.value.copy(mode = mode, useCustomConfig = true)
    }

    fun setVideoContainer(container: VideoContainer) {
        _captureConfig.value = _captureConfig.value.copy(videoContainer = container, useCustomConfig = true)
    }

    fun setAudioContainer(container: AudioContainer) {
        val updatedPost = if (container == AudioContainer.MIDI) AudioPostProcessMode.MIDI_CONVERT
        else if (_captureConfig.value.postProcessMode == AudioPostProcessMode.MIDI_CONVERT) AudioPostProcessMode.NONE
        else _captureConfig.value.postProcessMode
        _captureConfig.value = _captureConfig.value.copy(
            audioContainer = container,
            postProcessMode = updatedPost,
            useCustomConfig = true
        )
    }

    fun setVideoCodec(codec: VideoCodecPref) {
        _captureConfig.value = _captureConfig.value.copy(videoCodec = codec, useCustomConfig = true)
    }

    fun setAudioCodec(codec: AudioCodecPref) {
        val updatedPost = if (codec == AudioCodecPref.MIDI) AudioPostProcessMode.MIDI_CONVERT
        else _captureConfig.value.postProcessMode
        _captureConfig.value = _captureConfig.value.copy(
            audioCodec = codec,
            postProcessMode = updatedPost,
            useCustomConfig = true
        )
    }

    fun setResolution(resolution: ResolutionPref) {
        _captureConfig.value = _captureConfig.value.copy(resolution = resolution, useCustomConfig = true)
    }

    fun setPostProcessMode(mode: AudioPostProcessMode) {
        _captureConfig.value = _captureConfig.value.copy(postProcessMode = mode, useCustomConfig = true)
    }

    fun setVocalCutStrength(strength: Float) {
        _captureConfig.value = _captureConfig.value.copy(
            vocalCutStrength = strength.coerceIn(0.4f, 1.0f),
            useCustomConfig = true
        )
    }

    fun setPreserveBass(preserve: Boolean) {
        _captureConfig.value = _captureConfig.value.copy(
            preserveBass = preserve,
            useCustomConfig = true
        )
    }

    fun setStemBalance(balance: Float) {
        _captureConfig.value = _captureConfig.value.copy(
            stemBalance = balance.coerceIn(-1f, 1f),
            useCustomConfig = true
        )
    }

    fun setMidiInstrument(instrument: MidiInstrumentPreset) {
        _captureConfig.value = _captureConfig.value.copy(
            midiInstrument = instrument,
            postProcessMode = AudioPostProcessMode.MIDI_CONVERT,
            useCustomConfig = true
        )
    }

    fun setMidiSensitivity(sensitivity: Float) {
        _captureConfig.value = _captureConfig.value.copy(
            midiSensitivity = sensitivity.coerceIn(0.2f, 1.0f),
            postProcessMode = AudioPostProcessMode.MIDI_CONVERT,
            useCustomConfig = true
        )
    }

    fun setLiveStreamMode(enabled: Boolean) {
        _captureConfig.value = _captureConfig.value.copy(liveStreamMode = enabled, useCustomConfig = true)
    }

    fun setUseAria2cOption(enabled: Boolean) {
        _captureConfig.value = _captureConfig.value.copy(useAria2c = enabled, useCustomConfig = true)
    }

    fun analyzeFirstUrl() {
        val urls = extractUrls(_captureConfig.value.urlInput)
        val target = urls.firstOrNull()
        if (target == null) {
            _snackbarEvents.tryEmit(lMsg(R.string.msg_paste_valid))
            return
        }
        analyzeSpecificUrl(target)
    }

    fun dismissAnalysis() {
        _analysisState.value = AnalysisUiState.Idle
    }

    fun enqueueAnalyzedMedia(media: AnalyzedMedia, chosenFormat: FormatOption? = null) {
        val cfg = _captureConfig.value
        val mode = when {
            chosenFormat == null -> cfg.mode
            chosenFormat.isAudioOnly -> DownloadMode.AUDIO_ONLY
            chosenFormat.isVideoOnly -> DownloadMode.VIDEO_ONLY
            else -> DownloadMode.VIDEO_AUDIO
        }
        val spec = DownloadRequestSpec(
            url = media.url,
            title = media.title,
            uploader = media.uploader,
            thumbnailUrl = media.thumbnailUrl,
            durationSec = media.durationSec,
            mode = mode,
            videoContainer = cfg.videoContainer,
            audioContainer = cfg.audioContainer,
            videoCodec = cfg.videoCodec,
            audioCodec = cfg.audioCodec,
            resolution = cfg.resolution,
            customFormatId = chosenFormat?.formatId,
            isLiveStream = cfg.liveStreamMode || media.isLive,
            useAria2c = cfg.useAria2c,
            postProcessMode = cfg.postProcessMode,
            vocalCutStrength = cfg.vocalCutStrength,
            preserveBass = cfg.preserveBass,
            stemBalance = cfg.stemBalance,
            midiInstrumentName = cfg.midiInstrument.name,
            midiSensitivity = cfg.midiSensitivity
        )
        viewModelScope.launch {
            val res = queueManager.enqueueSingle(spec)
            _analysisState.value = AnalysisUiState.Idle
            if (res.addedCount > 0) {
                _snackbarEvents.tryEmit(lMsg(R.string.msg_added_queue, media.title.take(32), res.currentQueueCount))
            } else {
                _snackbarEvents.tryEmit(lMsg(R.string.msg_queue_full, res.currentQueueCount))
            }
        }
    }

    fun enqueueInputLinks() {
        if (_isExpandingPlaylist.value) return
        val cfg = _captureConfig.value
        val urls = extractUrls(cfg.urlInput)
        if (urls.isEmpty()) {
            _snackbarEvents.tryEmit(lMsg(R.string.msg_no_links))
            return
        }

        val hasPlaylist = urls.any { SourcePlatform.isPlaylistUrl(it) }
        viewModelScope.launch {
            var expandedFromPlaylist = false
            val specs = mutableListOf<DownloadRequestSpec>()
            try {
                if (hasPlaylist) {
                    _isExpandingPlaylist.value = true
                }
                val currentActive = getActiveQueueCount(queueItems.value)
                var remainingHeadroom = (settings.value.maxQueueCapacity - currentActive).coerceIn(1, 100)

                for (url in urls) {
                    val platform = SourcePlatform.detect(url)
                    val template = DownloadRequestSpec(
                        url = url,
                        mode = cfg.mode,
                        videoContainer = cfg.videoContainer,
                        audioContainer = cfg.audioContainer,
                        videoCodec = cfg.videoCodec,
                        audioCodec = cfg.audioCodec,
                        resolution = cfg.resolution,
                        isLiveStream = cfg.liveStreamMode || platform == SourcePlatform.YOUTUBE_LIVE,
                        useAria2c = cfg.useAria2c,
                        postProcessMode = cfg.postProcessMode,
                        vocalCutStrength = cfg.vocalCutStrength,
                        preserveBass = cfg.preserveBass,
                        stemBalance = cfg.stemBalance,
                        midiInstrumentName = cfg.midiInstrument.name,
                        midiSensitivity = cfg.midiSensitivity
                    )

                    if (SourcePlatform.isPlaylistUrl(url)) {
                        val extracted = extractorEngine
                            .extractPlaylistSpecs(url, template, remainingHeadroom)
                            .getOrNull()
                            .orEmpty()
                        if (extracted.isNotEmpty()) {
                            expandedFromPlaylist = true
                            specs.addAll(extracted)
                            remainingHeadroom = (remainingHeadroom - extracted.size).coerceAtLeast(1)
                        } else {
                            specs.add(template)
                        }
                    } else {
                        specs.add(template)
                    }
                }
            } finally {
                _isExpandingPlaylist.value = false
            }

            val result = queueManager.enqueueBatch(specs)
            val msg = buildString {
                if (expandedFromPlaylist) {
                    append(lMsg(R.string.msg_playlist_queued, result.addedCount, result.currentQueueCount))
                } else {
                    append(lMsg(R.string.msg_batch_queued, result.addedCount, result.currentQueueCount))
                }
                if (result.skippedDueToLimitCount > 0) {
                    append(lMsg(R.string.msg_batch_skipped, result.skippedDueToLimitCount))
                }
            }
            if (result.addedCount > 0) {
                _captureConfig.value = _captureConfig.value.copy(urlInput = "")
            }
            _snackbarEvents.tryEmit(msg)
        }
    }

    fun pauseItem(id: Long) = viewModelScope.launch { queueManager.pauseItem(id) }
    fun resumeItem(id: Long) = viewModelScope.launch { queueManager.resumeItem(id) }
    fun cancelItem(id: Long) = viewModelScope.launch { queueManager.cancelAndRemoveItem(id) }
    fun moveToFront(id: Long) = viewModelScope.launch { queueManager.moveToFront(id) }
    fun pauseAll() = viewModelScope.launch { queueManager.pauseAll() }
    fun resumeAll() = viewModelScope.launch { queueManager.resumeAll() }
    fun clearFailed() = viewModelScope.launch { queueManager.clearFailed() }

    fun setQueueViewMode(mode: QueueViewMode) {
        _queueViewMode.value = mode
    }

    // ---- Windows File Explorer + macOS Finder Library Actions ----

    fun setLibraryViewMode(mode: LibraryViewMode) {
        _libraryViewMode.value = mode
    }

    fun setLibrarySortField(field: LibrarySortField) {
        _librarySortField.value = field
    }

    fun createLibraryFolder(name: String, parentFolderId: Long?) {
        val clean = name.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            folderDao.insert(
                LibraryFolderEntity(
                    name = clean,
                    parentFolderId = parentFolderId
                )
            )
            _snackbarEvents.tryEmit(lMsg(R.string.msg_folder_created, clean))
        }
    }

    fun renameLibraryFolder(folderId: Long, newName: String) {
        val clean = newName.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            folderDao.renameFolder(folderId, clean)
            _snackbarEvents.tryEmit(lMsg(R.string.msg_renamed, clean))
        }
    }

    fun deleteLibraryFolder(folderId: Long) {
        viewModelScope.launch {
            val folder = folderDao.getById(folderId)
            val parentId = folder?.parentFolderId
            dao.clearFolderReference(folderId)
            // Promote any immediate child folders up cleanly if deleted
            libraryFolders.value.filter { it.parentFolderId == folderId }.forEach { child ->
                folderDao.insert(child.copy(parentFolderId = parentId, updatedAt = System.currentTimeMillis()))
            }
            folderDao.deleteById(folderId)
        }
    }

    fun renameLibraryItem(entity: DownloadEntity, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            val (nextPath, nextUri) = withContext(Dispatchers.IO) {
                exporter.renameExportedMedia(entity.outputFilePath, entity.publicUriString, clean)
            }
            dao.renameLibraryItem(
                id = entity.id,
                title = clean,
                outputFilePath = nextPath,
                publicUriString = nextUri
            )
            _snackbarEvents.tryEmit(lMsg(R.string.msg_renamed, clean))
        }
    }

    fun moveLibraryItemsToFolder(ids: List<Long>, folderId: Long?) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            dao.moveItemsToFolder(ids, folderId)
            val targetName = if (folderId == null) {
                lMsg(R.string.lib_root_folder)
            } else {
                folderDao.getById(folderId)?.name ?: lMsg(R.string.lib_root_folder)
            }
            _snackbarEvents.tryEmit(lMsg(R.string.msg_moved_items, ids.size, targetName))
        }
    }

    fun updateLibraryItemPosition(id: Long, x: Float, y: Float) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.updatePosition(id, x, y)
        }
    }

    fun updateLibraryFolderPosition(id: Long, x: Float, y: Float) {
        viewModelScope.launch(Dispatchers.IO) {
            folderDao.updatePosition(id, x, y)
        }
    }

    fun tidyLibraryPositions() {
        viewModelScope.launch {
            dao.resetAllLibraryPositions()
            folderDao.resetAllPositions()
        }
    }

    fun deleteLibraryItems(ids: List<Long>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            queueManager.deleteLibraryItems(ids)
            _snackbarEvents.tryEmit(lMsg(R.string.msg_deleted_device, ids.size))
        }
    }

    fun openPlayer(item: DownloadEntity) {
        val folderName = if (item.folderId == null) {
            lMsg(R.string.lib_root_folder)
        } else {
            libraryFolders.value.firstOrNull { it.id == item.folderId }?.name ?: lMsg(R.string.lib_root_folder)
        }

        if (isMidiDownload(item)) {
            mediaController?.pause()
            _playingItem.value = item
            _activePlayback.value = ActivePlaybackUiState(
                activeItem = item,
                queueItems = listOf(item),
                currentIndex = 0,
                folderName = folderName,
                isDialogExpanded = true,
                isPlaying = true,
                durationMs = (item.durationSec * 1000L).coerceAtLeast(0L),
                isMidiFallback = true
            )
            return
        }

        val queueResult = FolderPlaybackQueue.build(
            clickedItem = item,
            completedItems = completedItems.value,
            folders = libraryFolders.value,
            sortField = _librarySortField.value,
            rootFolderName = lMsg(R.string.lib_root_folder)
        )
        val initialItem = queueResult.items.getOrElse(queueResult.startIndex) { item }
        pendingPlayQueue = queueResult

        _playingItem.value = initialItem
        _activePlayback.value = ActivePlaybackUiState(
            activeItem = initialItem,
            queueItems = queueResult.items,
            currentIndex = queueResult.startIndex,
            folderName = queueResult.folderName,
            isDialogExpanded = true,
            isPlaying = true,
            currentPositionMs = 0L,
            durationMs = (initialItem.durationSec * 1000L).coerceAtLeast(0L),
            repeatMode = mediaController?.repeatMode ?: Player.REPEAT_MODE_OFF,
            playbackSpeed = mediaController?.playbackParameters?.speed ?: 1.0f,
            isMuted = (mediaController?.volume ?: 1f) <= 0.01f,
            hasPrevious = queueResult.startIndex > 0,
            hasNext = queueResult.startIndex < queueResult.items.lastIndex,
            isMidiFallback = false
        )

        val controller = mediaController
        if (controller != null) {
            applyPendingQueueToController(controller)
        } else {
            ensureMediaControllerConnected()
        }
    }

    fun minimizePlayer() {
        val curr = _activePlayback.value
        if (curr.isMidiFallback) {
            closePlayer()
            return
        }
        if (curr.activeItem != null) {
            _activePlayback.value = curr.copy(isDialogExpanded = false)
        }
    }

    fun reopenActivePlayer() {
        val curr = _activePlayback.value
        if (curr.activeItem != null) {
            _activePlayback.value = curr.copy(isDialogExpanded = true)
        }
    }

    fun closePlayer() {
        stopBackgroundPlayback()
    }

    fun stopBackgroundPlayback() {
        pendingPlayQueue = null
        playbackTickerJob?.cancel()
        playbackTickerJob = null
        runCatching {
            mediaController?.stop()
            mediaController?.clearMediaItems()
        }
        PrismPlaybackService.stopPlaybackService()
        _playingItem.value = null
        _activePlayback.value = ActivePlaybackUiState()
    }

    fun togglePlaybackPlayPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) controller.pause() else controller.play()
    }

    fun seekPlaybackTo(positionMs: Long) {
        val controller = mediaController ?: return
        val maxDur = _activePlayback.value.durationMs
        val clamped = if (maxDur > 0L) positionMs.coerceIn(0L, maxDur) else positionMs.coerceAtLeast(0L)
        controller.seekTo(clamped)
        _activePlayback.value = _activePlayback.value.copy(currentPositionMs = clamped)
    }

    fun skipPlaybackBy(deltaMs: Long) {
        val controller = mediaController ?: return
        seekPlaybackTo(controller.currentPosition + deltaMs)
    }

    fun playNextInFolder() {
        val controller = mediaController ?: return
        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
            controller.play()
        }
    }

    fun playPreviousInFolder() {
        val controller = mediaController ?: return
        if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
            controller.play()
        } else if (controller.currentPosition > 3000L) {
            controller.seekTo(0L)
        }
    }

    fun jumpToFolderQueueIndex(index: Int) {
        val controller = mediaController ?: return
        val curr = _activePlayback.value
        if (index in curr.queueItems.indices) {
            controller.seekToDefaultPosition(index)
            controller.play()
        }
    }

    fun cyclePlaybackRepeatMode() {
        val controller = mediaController ?: return
        val nextMode = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        controller.repeatMode = nextMode
        syncPlaybackStateFromController(controller)
    }

    fun setPlaybackSpeed(speed: Float) {
        val controller = mediaController ?: return
        controller.setPlaybackSpeed(speed)
        _activePlayback.value = _activePlayback.value.copy(playbackSpeed = speed)
    }

    fun togglePlaybackMute() {
        val controller = mediaController ?: return
        val nowMuted = controller.volume > 0.01f
        controller.volume = if (nowMuted) 0f else 1f
        _activePlayback.value = _activePlayback.value.copy(isMuted = nowMuted)
    }

    fun setPlaybackEqEnabled(enabled: Boolean) = PrismPlaybackService.setEqEnabled(enabled)
    fun setPlaybackEqBand(bandIdx: Int, normalized: Float) = PrismPlaybackService.setBandGain(bandIdx, normalized)
    fun setPlaybackBassStrength(normalized: Float) = PrismPlaybackService.setBassStrength(normalized)
    fun applyPlaybackEqPreset(preset: PlaybackEqPreset) = PrismPlaybackService.applyEqPreset(preset)

    private fun ensureMediaControllerConnected() {
        if (controllerFuture != null) return
        val token = SessionToken(app, ComponentName(app, PrismPlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                val controller = runCatching { future.get() }.getOrNull() ?: return@addListener
                mediaController = controller
                _playbackPlayer.value = controller
                controller.addListener(mediaControllerListener)
                if (pendingPlayQueue != null) {
                    applyPendingQueueToController(controller)
                } else {
                    syncPlaybackStateFromController(controller)
                }
            },
            ContextCompat.getMainExecutor(app)
        )
    }

    private fun applyPendingQueueToController(controller: MediaController) {
        val pending = pendingPlayQueue ?: return
        pendingPlayQueue = null
        val mediaItems = FolderPlaybackQueue.toMediaItems(pending.items, pending.folderName)
        controller.setMediaItems(mediaItems, pending.startIndex, 0L)
        controller.prepare()
        controller.play()
        startPlaybackTicker()
        syncPlaybackStateFromController(controller)
    }

    private fun startPlaybackTicker() {
        playbackTickerJob?.cancel()
        playbackTickerJob = viewModelScope.launch {
            while (isActive) {
                val controller = mediaController ?: break
                if (_activePlayback.value.activeItem != null && !_activePlayback.value.isMidiFallback) {
                    val dur = if (controller.duration > 0L && controller.duration != C.TIME_UNSET) {
                        controller.duration
                    } else {
                        _activePlayback.value.durationMs
                    }
                    _activePlayback.value = _activePlayback.value.copy(
                        currentPositionMs = controller.currentPosition.coerceAtLeast(0L),
                        durationMs = dur,
                        isPlaying = controller.isPlaying
                    )
                }
                delay(250L)
            }
        }
    }

    private fun syncPlaybackStateFromController(controller: MediaController) {
        val curr = _activePlayback.value
        val itemCount = controller.mediaItemCount
        if (itemCount == 0 && !curr.isMidiFallback) {
            return
        }
        val idx = controller.currentMediaItemIndex.coerceAtLeast(0)
        val mediaIdLong = controller.currentMediaItem?.mediaId?.toLongOrNull()
        val matchedItem = curr.queueItems.firstOrNull { it.id == mediaIdLong }
            ?: curr.queueItems.getOrNull(idx)
            ?: completedItems.value.firstOrNull { it.id == mediaIdLong }
            ?: curr.activeItem

        val dur = if (controller.duration > 0L && controller.duration != C.TIME_UNSET) {
            controller.duration
        } else {
            ((matchedItem?.durationSec ?: 0L) * 1000L).coerceAtLeast(0L)
        }

        _playingItem.value = matchedItem
        _activePlayback.value = curr.copy(
            activeItem = matchedItem,
            currentIndex = idx.coerceIn(0, (curr.queueItems.size - 1).coerceAtLeast(0)),
            isPlaying = controller.isPlaying,
            currentPositionMs = controller.currentPosition.coerceAtLeast(0L),
            durationMs = dur,
            repeatMode = controller.repeatMode,
            playbackSpeed = controller.playbackParameters.speed,
            isMuted = controller.volume <= 0.01f,
            hasPrevious = controller.hasPreviousMediaItem(),
            hasNext = controller.hasNextMediaItem()
        )
    }

    private val mediaControllerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            mediaController?.let(::syncPlaybackStateFromController)
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            mediaController?.let(::syncPlaybackStateFromController)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            mediaController?.let(::syncPlaybackStateFromController)
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            mediaController?.let(::syncPlaybackStateFromController)
        }

        override fun onPlaybackParametersChanged(playbackParameters: androidx.media3.common.PlaybackParameters) {
            mediaController?.let(::syncPlaybackStateFromController)
        }

        override fun onVolumeChanged(volume: Float) {
            mediaController?.let(::syncPlaybackStateFromController)
        }
    }

    fun setMaxConcurrentDownloads(value: Int) = viewModelScope.launch {
        settingsRepo.setMaxConcurrentDownloads(value)
    }

    fun setMemoryGuardEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepo.setMemoryGuardEnabled(enabled)
    }

    fun setCpuGuardEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepo.setCpuGuardEnabled(enabled)
    }

    fun setGpuGuardEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepo.setGpuGuardEnabled(enabled)
    }

    fun setRenderComputeMode(mode: RenderComputeMode) = viewModelScope.launch {
        settingsRepo.setRenderComputeMode(mode)
    }

    fun setMaxQueueCapacity(value: Int) = viewModelScope.launch {
        settingsRepo.setMaxQueueCapacity(value)
    }

    fun setDefaultUseAria2c(enabled: Boolean) = viewModelScope.launch {
        settingsRepo.setUseAria2c(enabled)
    }

    fun setLiveFromStart(enabled: Boolean) = viewModelScope.launch {
        settingsRepo.setLiveFromStart(enabled)
    }

    fun setAppLanguage(language: AppLanguage) = viewModelScope.launch {
        settingsRepo.setAppLanguage(language)
    }

    fun setDarkMode(enabled: Boolean) = viewModelScope.launch {
        settingsRepo.setDarkMode(enabled)
    }

    fun saveCurrentPresetsAsDefault() = viewModelScope.launch {
        val cfg = _captureConfig.value
        settingsRepo.updateDefaultPresets(
            mode = cfg.mode,
            videoContainer = cfg.videoContainer,
            audioContainer = cfg.audioContainer,
            videoCodec = cfg.videoCodec,
            audioCodec = cfg.audioCodec,
            resolution = cfg.resolution
        )
        _snackbarEvents.tryEmit(lMsg(R.string.msg_presets_saved))
    }

    fun extractUrls(rawText: String): List<String> {
        val regex = Regex("""https?://[^\s<>"'\)\]]+""", RegexOption.IGNORE_CASE)
        return regex.findAll(rawText)
            .map { it.value.trimEnd(',', ';', '.') }
            .distinct()
            .toList()
    }

    fun getActiveQueueCount(items: List<DownloadEntity>): Int =
        items.count { it.status.countsTowardQueueLimit() }

    fun getRunningCount(items: List<DownloadEntity>): Int =
        items.count { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.ANALYZING || it.status == DownloadStatus.REMUXING }

    // ---- PrismCut Studio Editor & Prism Batch Cutter ----

    fun setStudioEditorTab(tab: StudioEditorTab) {
        _studioEditor.value = _studioEditor.value.copy(activeTab = tab)
    }

    fun setEditorPlayheadMs(ms: Long) {
        _studioEditor.value = _studioEditor.value.copy(playheadMs = ms.coerceAtLeast(0L))
    }

    fun loadLibraryItemIntoEditor(entity: DownloadEntity, openInCutter: Boolean, appendClip: Boolean = false) {
        val src = entity.outputFilePath?.takeIf { File(it).exists() } ?: entity.publicUriString ?: return
        val isVid = entity.mode != DownloadMode.AUDIO_ONLY
        loadMediaIntoEditor(
            pathOrUri = src,
            title = entity.title,
            isVideoHint = isVid,
            thumbnailUrl = entity.thumbnailUrl,
            openInCutter = openInCutter,
            appendClip = appendClip
        )
    }

    fun loadLocalUriIntoEditor(uri: Uri, openInCutter: Boolean, appendClip: Boolean = false) {
        val title = resolveDisplayName(uri) ?: "Local Media"
        val mime = app.contentResolver.getType(uri).orEmpty().lowercase()
        val isVid = mime.startsWith("video/")
        loadMediaIntoEditor(
            pathOrUri = uri.toString(),
            title = title,
            isVideoHint = isVid,
            thumbnailUrl = null,
            openInCutter = openInCutter,
            appendClip = appendClip
        )
    }

    private fun loadMediaIntoEditor(
        pathOrUri: String,
        title: String,
        isVideoHint: Boolean,
        thumbnailUrl: String?,
        openInCutter: Boolean,
        appendClip: Boolean
    ) {
        viewModelScope.launch {
            _studioEditor.value = _studioEditor.value.copy(
                activeTab = if (openInCutter) StudioEditorTab.BATCH_CUTTER else StudioEditorTab.TIMELINE,
                isLoadingMedia = true
            )
            val summary = runCatching {
                OpenSourceAudioProcessor.probeMediaSummary(app, pathOrUri, bucketCount = 180)
            }.getOrNull()

            val durMs = (summary?.durationMs ?: 60_000L).coerceAtLeast(1000L)
            val isVid = summary?.hasVideo ?: isVideoHint
            val peaks = summary?.waveformPeaks ?: List(160) { 0.4f }
            val newClip = TimelineClip(
                id = "clip_${System.currentTimeMillis()}_${_studioEditor.value.clips.size}",
                sourcePathOrUri = pathOrUri,
                title = title,
                isVideo = isVid,
                totalSourceDurationMs = durMs,
                trimStartMs = 0L,
                trimEndMs = durMs,
                thumbnailUrl = thumbnailUrl
            )

            val cur = _studioEditor.value
            if (appendClip && cur.clips.isNotEmpty()) {
                val updatedClips = cur.clips + newClip
                _studioEditor.value = cur.copy(
                    isLoadingMedia = false,
                    undoStack = (cur.undoStack + TimelineSnapshot(cur.clips, cur.audioLayers, cur.textLayers)).takeLast(15),
                    clips = updatedClips,
                    selectedClipId = newClip.id,
                    selectedAudioLayerId = null,
                    selectedTextLayerId = null
                )
            } else {
                val cleanBase = sanitizeMediaFileName(title, fallback = "Mix")
                val initialSegment = CutterSegment(
                    id = "seg_init_0",
                    index = 1,
                    title = "01 - ${cleanBase.take(40)} (Track 1)",
                    startMs = 0L,
                    endMs = durMs
                )
                _studioEditor.value = cur.copy(
                    activeTab = if (openInCutter) StudioEditorTab.BATCH_CUTTER else StudioEditorTab.TIMELINE,
                    isLoadingMedia = false,
                    sourceTitle = title,
                    sourcePathOrUri = pathOrUri,
                    sourceThumbnailUrl = thumbnailUrl,
                    isSourceVideo = isVid,
                    sourceDurationMs = durMs,
                    waveformPeaks = peaks,
                    clips = listOf(newClip),
                    selectedClipId = newClip.id,
                    audioLayers = emptyList(),
                    selectedAudioLayerId = null,
                    textLayers = emptyList(),
                    selectedTextLayerId = null,
                    undoStack = emptyList(),
                    cutterSegments = listOf(initialSegment),
                    cutterFolderName = cleanBase,
                    cutterBulkNamesText = "",
                    playheadMs = 0L
                )
            }
        }
    }

    private fun StudioEditorUiState.snapshot(): TimelineSnapshot =
        TimelineSnapshot(clips = clips, audioLayers = audioLayers, textLayers = textLayers)

    fun selectTimelineClip(clipId: String) {
        _studioEditor.value = _studioEditor.value.copy(
            selectedClipId = clipId,
            selectedAudioLayerId = null,
            selectedTextLayerId = null
        )
    }

    private fun pushTimelineEdit(
        newClips: List<TimelineClip> = _studioEditor.value.clips,
        newAudioLayers: List<AudioLayer> = _studioEditor.value.audioLayers,
        newTextLayers: List<TextLayer> = _studioEditor.value.textLayers,
        nextSelectedClipId: String? = _studioEditor.value.selectedClipId,
        nextSelectedAudioId: String? = _studioEditor.value.selectedAudioLayerId,
        nextSelectedTextId: String? = _studioEditor.value.selectedTextLayerId,
        recordUndo: Boolean = true
    ) {
        val cur = _studioEditor.value
        val nextUndo = if (recordUndo) (cur.undoStack + cur.snapshot()).takeLast(15) else cur.undoStack
        _studioEditor.value = cur.copy(
            undoStack = nextUndo,
            clips = newClips,
            audioLayers = newAudioLayers,
            textLayers = newTextLayers,
            selectedClipId = nextSelectedClipId?.takeIf { id -> newClips.any { it.id == id } } ?: newClips.firstOrNull()?.id,
            selectedAudioLayerId = nextSelectedAudioId?.takeIf { id -> newAudioLayers.any { it.id == id } },
            selectedTextLayerId = nextSelectedTextId?.takeIf { id -> newTextLayers.any { it.id == id } }
        )
    }

    fun undoTimelineEdit() {
        val cur = _studioEditor.value
        val prev = cur.undoStack.lastOrNull() ?: return
        _studioEditor.value = cur.copy(
            clips = prev.clips,
            audioLayers = prev.audioLayers,
            textLayers = prev.textLayers,
            undoStack = cur.undoStack.dropLast(1),
            selectedClipId = prev.clips.firstOrNull()?.id,
            selectedAudioLayerId = prev.audioLayers.firstOrNull()?.id,
            selectedTextLayerId = null
        )
    }

    fun moveTimelineClipOrder(clipId: String, delta: Int) {
        val cur = _studioEditor.value
        val next = MediaEditorEngine.moveTimelineClip(cur.clips, clipId, delta)
        if (next != cur.clips) {
            pushTimelineEdit(newClips = next, nextSelectedClipId = clipId)
        }
    }

    fun splitSelectedOrPlayheadClip(playheadTimelineMs: Long) {
        val cur = _studioEditor.value
        if (cur.clips.isEmpty()) return
        var accMs = 0L
        var targetClip: TimelineClip? = null
        var offsetInClip = 0L
        for (c in cur.clips) {
            val len = c.effectiveDurationMs
            if (playheadTimelineMs >= accMs && playheadTimelineMs <= accMs + len) {
                targetClip = c
                offsetInClip = playheadTimelineMs - accMs
                break
            }
            accMs += len
        }
        val chosen = targetClip ?: return
        val splitResult = MediaEditorEngine.splitTimelineClip(cur.clips, chosen.id, offsetInClip)
        if (splitResult != cur.clips) {
            pushTimelineEdit(newClips = splitResult, nextSelectedClipId = chosen.id)
            _snackbarEvents.tryEmit(lMsg(R.string.editor_split_done))
        } else {
            _snackbarEvents.tryEmit(lMsg(R.string.editor_split_too_short))
        }
    }

    fun deleteSelectedTimelineClip() {
        val cur = _studioEditor.value
        if (cur.clips.size <= 1) {
            _snackbarEvents.tryEmit(lMsg(R.string.editor_keep_one_clip))
            return
        }
        val targetId = cur.selectedClipId ?: return
        val next = cur.clips.filterNot { it.id == targetId }
        pushTimelineEdit(newClips = next, nextSelectedClipId = next.firstOrNull()?.id)
    }

    fun updateSelectedClip(transform: (TimelineClip) -> TimelineClip) {
        val cur = _studioEditor.value
        val targetId = cur.selectedClipId ?: cur.clips.firstOrNull()?.id ?: return
        val next = cur.clips.map { if (it.id == targetId) transform(it) else it }
        pushTimelineEdit(newClips = next, nextSelectedClipId = targetId)
    }

    // ---- Audio Overlay Layer Track ----

    fun addLibraryAudioLayer(entity: DownloadEntity, atTimelineMs: Long) {
        val src = entity.outputFilePath?.takeIf { File(it).exists() } ?: entity.publicUriString ?: return
        addAudioLayerFromSource(src, entity.title, atTimelineMs)
    }

    fun addLocalAudioLayer(uri: Uri, atTimelineMs: Long) {
        val title = resolveDisplayName(uri) ?: "Audio Layer"
        addAudioLayerFromSource(uri.toString(), title, atTimelineMs)
    }

    private fun addAudioLayerFromSource(pathOrUri: String, title: String, atTimelineMs: Long) {
        viewModelScope.launch {
            _studioEditor.value = _studioEditor.value.copy(isLoadingMedia = true)
            val summary = runCatching {
                OpenSourceAudioProcessor.probeMediaSummary(app, pathOrUri, bucketCount = 60)
            }.getOrNull()
            val durMs = (summary?.durationMs ?: 30_000L).coerceAtLeast(1000L)
            val layer = AudioLayer(
                id = "aud_${System.currentTimeMillis()}_${_studioEditor.value.audioLayers.size}",
                sourcePathOrUri = pathOrUri,
                title = title,
                totalSourceDurationMs = durMs,
                timelineStartMs = atTimelineMs.coerceAtLeast(0L),
                trimStartMs = 0L,
                trimEndMs = durMs
            )
            val cur = _studioEditor.value
            pushTimelineEdit(
                newAudioLayers = cur.audioLayers + layer,
                nextSelectedAudioId = layer.id,
                nextSelectedTextId = null
            )
            _studioEditor.value = _studioEditor.value.copy(isLoadingMedia = false)
            _snackbarEvents.tryEmit(lMsg(R.string.editor_audio_layer_added, title.take(28)))
        }
    }

    fun selectAudioLayer(layerId: String?) {
        _studioEditor.value = _studioEditor.value.copy(
            selectedAudioLayerId = layerId,
            selectedTextLayerId = if (layerId != null) null else _studioEditor.value.selectedTextLayerId
        )
    }

    fun moveAudioLayerStart(layerId: String, newStartMs: Long, recordUndo: Boolean = false) {
        val cur = _studioEditor.value
        val totalDur = MediaEditorEngine.totalTimelineDurationMs(cur.clips, cur.audioLayers, cur.textLayers)
        val next = MediaEditorEngine.moveAudioLayerStart(cur.audioLayers, layerId, newStartMs, totalDur)
        pushTimelineEdit(newAudioLayers = next, nextSelectedAudioId = layerId, recordUndo = recordUndo)
    }

    fun moveAudioLayerOrder(layerId: String, delta: Int) {
        val cur = _studioEditor.value
        val next = MediaEditorEngine.moveAudioLayerOrder(cur.audioLayers, layerId, delta)
        if (next != cur.audioLayers) {
            pushTimelineEdit(newAudioLayers = next, nextSelectedAudioId = layerId)
        }
    }

    fun updateSelectedAudioLayer(transform: (AudioLayer) -> AudioLayer) {
        val cur = _studioEditor.value
        val targetId = cur.selectedAudioLayerId ?: cur.audioLayers.firstOrNull()?.id ?: return
        val next = cur.audioLayers.map { if (it.id == targetId) transform(it) else it }
        pushTimelineEdit(newAudioLayers = next, nextSelectedAudioId = targetId)
    }

    fun splitSelectedAudioLayer(playheadTimelineMs: Long) {
        val cur = _studioEditor.value
        val targetId = cur.selectedAudioLayerId ?: cur.audioLayers.firstOrNull()?.id ?: return
        val next = MediaEditorEngine.splitAudioLayer(cur.audioLayers, targetId, playheadTimelineMs)
        if (next != cur.audioLayers) {
            pushTimelineEdit(newAudioLayers = next, nextSelectedAudioId = targetId)
            _snackbarEvents.tryEmit(lMsg(R.string.editor_split_done))
        } else {
            _snackbarEvents.tryEmit(lMsg(R.string.editor_split_too_short))
        }
    }

    fun deleteSelectedAudioLayer() {
        val cur = _studioEditor.value
        val targetId = cur.selectedAudioLayerId ?: return
        val next = cur.audioLayers.filterNot { it.id == targetId }
        pushTimelineEdit(newAudioLayers = next, nextSelectedAudioId = next.firstOrNull()?.id)
    }

    // ---- Text / Caption Overlay Layer Track ----

    fun addTextLayer(text: String, atTimelineMs: Long) {
        val clean = text.trim()
        if (clean.isBlank()) return
        val cur = _studioEditor.value
        val totalDur = MediaEditorEngine.totalTimelineDurationMs(cur.clips, cur.audioLayers, cur.textLayers)
        val start = atTimelineMs.coerceIn(0L, (totalDur - 500L).coerceAtLeast(0L))
        val end = (start + 4000L).coerceAtMost(maxOf(totalDur, start + 1500L))
        val layer = TextLayer(
            id = "txt_${System.currentTimeMillis()}_${cur.textLayers.size}",
            text = clean,
            timelineStartMs = start,
            timelineEndMs = end
        )
        pushTimelineEdit(
            newTextLayers = cur.textLayers + layer,
            nextSelectedTextId = layer.id,
            nextSelectedAudioId = null
        )
    }

    fun selectTextLayer(layerId: String?) {
        _studioEditor.value = _studioEditor.value.copy(
            selectedTextLayerId = layerId,
            selectedAudioLayerId = if (layerId != null) null else _studioEditor.value.selectedAudioLayerId
        )
    }

    fun updateSelectedTextLayer(transform: (TextLayer) -> TextLayer) {
        val cur = _studioEditor.value
        val targetId = cur.selectedTextLayerId ?: cur.textLayers.firstOrNull()?.id ?: return
        val next = cur.textLayers.map { if (it.id == targetId) transform(it) else it }
        pushTimelineEdit(newTextLayers = next, nextSelectedTextId = targetId)
    }

    fun moveTextLayerWindow(layerId: String, newStartMs: Long, recordUndo: Boolean = false) {
        val cur = _studioEditor.value
        val maxMs = MediaEditorEngine.totalTimelineDurationMs(cur.clips, cur.audioLayers, cur.textLayers)
        val next = MediaEditorEngine.moveTextLayerWindow(cur.textLayers, layerId, newStartMs, maxMs)
        pushTimelineEdit(newTextLayers = next, nextSelectedTextId = layerId, recordUndo = recordUndo)
    }

    fun moveTextLayerCanvasPosition(layerId: String, normX: Float, normY: Float) {
        val cur = _studioEditor.value
        val next = MediaEditorEngine.moveTextLayerCanvasPosition(cur.textLayers, layerId, normX, normY)
        pushTimelineEdit(newTextLayers = next, nextSelectedTextId = layerId, recordUndo = false)
    }

    fun deleteSelectedTextLayer() {
        val cur = _studioEditor.value
        val targetId = cur.selectedTextLayerId ?: return
        val next = cur.textLayers.filterNot { it.id == targetId }
        pushTimelineEdit(newTextLayers = next, nextSelectedTextId = next.firstOrNull()?.id)
    }

    fun setEditorAspectRatio(ratio: EditorAspectRatio) {
        _studioEditor.value = _studioEditor.value.copy(aspectRatio = ratio)
    }

    fun setEditorOutputFormat(format: EditorOutputFormat) {
        _studioEditor.value = _studioEditor.value.copy(outputFormat = format)
    }

    fun runSelectedClipVocalCut() {
        val cur = _studioEditor.value
        val targetId = cur.selectedClipId ?: cur.clips.firstOrNull()?.id ?: return
        val clip = cur.clips.firstOrNull { it.id == targetId } ?: return
        if (cur.isExporting) return

        viewModelScope.launch {
            _studioEditor.value = _studioEditor.value.copy(
                isExporting = true,
                exportProgress = 0.05f,
                exportStatusText = lMsg(R.string.studio_processing_start)
            )
            val tempDir = File(app.cacheDir, "editor_vcut_${System.currentTimeMillis()}")
            val baseName = sanitizeMediaFileName(clip.title)
            val res = OpenSourceAudioProcessor.separateVocalsAndMusic(
                context = app,
                inputPathOrUri = clip.sourcePathOrUri,
                outputDir = tempDir,
                baseName = baseName,
                produceInstrumental = true,
                produceVocal = false,
                vocalSuppressionStrength = 0.92f,
                preserveBass = true,
                onProgress = { p, msg ->
                    _studioEditor.value = _studioEditor.value.copy(
                        exportProgress = p,
                        exportStatusText = msg
                    )
                }
            )
            res.fold(
                onSuccess = { stems ->
                    val instr = stems.instrumentalFile
                    if (instr != null && instr.exists()) {
                        val exported = withContext(Dispatchers.IO) {
                            exporter.exportToDownloads(
                                sourceFile = instr,
                                preferredTitle = "${clip.title} (Vocal Cut)",
                                subFolderRelativePath = "Studio"
                            )
                        }
                        val studioFolderId = ensureRootLibraryFolder("Studio")
                        dao.insert(
                            DownloadEntity(
                                url = "prismflow://studio/vcut/${System.currentTimeMillis()}",
                                title = "${clip.title} (Vocal Cut)",
                                uploader = "PrismFlow Studio",
                                modeName = DownloadMode.AUDIO_ONLY.name,
                                audioContainerName = AudioContainer.WAV.name,
                                folderId = studioFolderId,
                                statusName = DownloadStatus.COMPLETED.name,
                                progressPercent = 100f,
                                statusLine = "Studio • Vocal Cut",
                                outputFilePath = exported.localFilePath,
                                publicUriString = exported.publicUriString,
                                fileSizeBytes = exported.fileSizeBytes,
                                codecSummary = "Vocal Cut • WAV"
                            )
                        )
                        val updatedClips = _studioEditor.value.clips.map { c ->
                            if (c.id == clip.id) {
                                c.copy(
                                    sourcePathOrUri = exported.localFilePath,
                                    title = "${c.title} (Vocal Cut)",
                                    isVideo = false
                                )
                            } else c
                        }
                        _studioEditor.value = _studioEditor.value.copy(
                            clips = updatedClips,
                            isExporting = false
                        )
                        _snackbarEvents.tryEmit(lMsg(R.string.msg_vocal_cut_done))
                    } else {
                        _studioEditor.value = _studioEditor.value.copy(isExporting = false)
                    }
                },
                onFailure = { err ->
                    _studioEditor.value = _studioEditor.value.copy(isExporting = false)
                    _snackbarEvents.tryEmit(err.message ?: "Vocal Cut error")
                }
            )
            runCatching { tempDir.deleteRecursively() }
        }
    }

    fun exportTimelineProject(customTitle: String?) {
        val cur = _studioEditor.value
        if (cur.clips.isEmpty() || cur.isExporting) return
        val finalTitle = customTitle?.trim()?.takeIf { it.isNotBlank() }
            ?: "${cur.sourceTitle.ifBlank { "PrismFlow Edit" }} (Edited)"

        viewModelScope.launch {
            _studioEditor.value = _studioEditor.value.copy(
                isExporting = true,
                exportProgress = 0.05f,
                exportStatusText = lMsg(R.string.editor_exporting)
            )
            val result = MediaEditorEngine.exportTimelineProject(
                context = app,
                clips = cur.clips,
                aspectRatio = cur.aspectRatio,
                outputFormat = cur.outputFormat,
                outputTitle = finalTitle,
                audioLayers = cur.audioLayers,
                textLayers = cur.textLayers,
                onProgress = { p, msg ->
                    _studioEditor.value = _studioEditor.value.copy(
                        exportProgress = p,
                        exportStatusText = msg
                    )
                }
            )
            result.fold(
                onSuccess = { outFile ->
                    val ext = outFile.extension.lowercase()
                    val isAudio = ext in setOf("mp3", "m4a", "wav", "aac", "flac", "opus")
                    val exported = withContext(Dispatchers.IO) {
                        exporter.exportToDownloads(
                            sourceFile = outFile,
                            preferredTitle = finalTitle,
                            subFolderRelativePath = "Studio"
                        )
                    }
                    val studioFolderId = ensureRootLibraryFolder("Studio")
                    val totalDurSec = (MediaEditorEngine.totalTimelineDurationMs(
                        cur.clips,
                        cur.audioLayers,
                        cur.textLayers
                    ) / 1000L).coerceAtLeast(1L)
                    dao.insert(
                        DownloadEntity(
                            url = "prismflow://studio/${System.currentTimeMillis()}",
                            title = finalTitle,
                            uploader = "PrismCut Studio",
                            thumbnailUrl = cur.sourceThumbnailUrl,
                            durationSec = totalDurSec,
                            modeName = if (isAudio) DownloadMode.AUDIO_ONLY.name else DownloadMode.VIDEO_AUDIO.name,
                            folderId = studioFolderId,
                            statusName = DownloadStatus.COMPLETED.name,
                            progressPercent = 100f,
                            statusLine = "Studio • ${ext.uppercase()}",
                            outputFilePath = exported.localFilePath,
                            publicUriString = exported.publicUriString,
                            fileSizeBytes = exported.fileSizeBytes,
                            codecSummary = "Studio Edit • ${ext.uppercase()}"
                        )
                    )
                    _studioEditor.value = _studioEditor.value.copy(isExporting = false)
                    _snackbarEvents.tryEmit(lMsg(R.string.msg_studio_export_done, finalTitle.take(28)))
                },
                onFailure = { err ->
                    _studioEditor.value = _studioEditor.value.copy(isExporting = false)
                    _snackbarEvents.tryEmit(err.message ?: "Export failed")
                }
            )
        }
    }

    // ---- Studio Hub Audio Lab Actions (Vocal Cut / Split Stems / Auto-MIDI) ----

    private fun releaseActiveStemsSession() {
        stemPreviewPlayer.release()
        activeStemsSession?.releaseFiles()
        activeStemsSession = null
        preparedStemsSignature = null
    }

    fun selectAudioLabLibraryItem(entity: DownloadEntity) {
        val src = entity.outputFilePath?.takeIf { File(it).exists() } ?: entity.publicUriString ?: return
        releaseActiveStemsSession()
        _audioLab.value = _audioLab.value.copy(
            sourceTitle = entity.title,
            sourcePathOrUri = src,
            isSourceVideo = entity.mode != DownloadMode.AUDIO_ONLY,
            hasPreparedStems = false,
            isPreviewPlaying = false,
            previewPositionMs = 0L,
            previewDurationMs = 0L
        )
    }

    fun selectAudioLabLocalUri(uri: Uri) {
        val title = resolveDisplayName(uri) ?: "Local Media"
        val mime = app.contentResolver.getType(uri).orEmpty().lowercase()
        releaseActiveStemsSession()
        _audioLab.value = _audioLab.value.copy(
            sourceTitle = title,
            sourcePathOrUri = uri.toString(),
            isSourceVideo = mime.startsWith("video/"),
            hasPreparedStems = false,
            isPreviewPlaying = false,
            previewPositionMs = 0L,
            previewDurationMs = 0L
        )
    }

    fun updateAudioLabSettings(
        vocalCutStrength: Float? = null,
        preserveBass: Boolean? = null,
        stemBalance: Float? = null,
        midiInstrument: MidiInstrumentPreset? = null,
        midiSensitivity: Float? = null
    ) {
        val cur = _audioLab.value
        val nextStrength = vocalCutStrength?.coerceIn(0.4f, 1.0f) ?: cur.vocalCutStrength
        val nextBass = preserveBass ?: cur.preserveBass
        val nextBalance = stemBalance?.coerceIn(-1f, 1f) ?: cur.stemBalance
        val dspChanged = (vocalCutStrength != null && nextStrength != cur.vocalCutStrength) ||
            (preserveBass != null && nextBass != cur.preserveBass)
        if (dspChanged) {
            releaseActiveStemsSession()
        }
        if (stemBalance != null) {
            stemPreviewPlayer.setBalance(nextBalance)
        }
        _audioLab.value = cur.copy(
            vocalCutStrength = nextStrength,
            preserveBass = nextBass,
            stemBalance = nextBalance,
            hasPreparedStems = if (dspChanged) false else cur.hasPreparedStems,
            isPreviewPlaying = if (dspChanged) false else cur.isPreviewPlaying,
            previewPositionMs = if (dspChanged) 0L else cur.previewPositionMs,
            midiInstrument = midiInstrument ?: cur.midiInstrument,
            midiSensitivity = midiSensitivity?.coerceIn(0.2f, 1.0f) ?: cur.midiSensitivity
        )
    }

    fun prepareAudioLabStems(autoPlay: Boolean = true) {
        val cur = _audioLab.value
        val src = cur.sourcePathOrUri ?: return
        if (cur.isProcessing) return

        val sig = "$src|${cur.vocalCutStrength}|${cur.preserveBass}"
        if (preparedStemsSignature == sig && activeStemsSession?.isValid() == true) {
            stemPreviewPlayer.setBalance(cur.stemBalance)
            if (autoPlay) startAudioLabStemPlayback()
            return
        }

        viewModelScope.launch {
            stemPreviewPlayer.pause()
            _audioLab.value = _audioLab.value.copy(
                isProcessing = true,
                isPreviewPlaying = false,
                progress = 0.05f,
                statusText = lMsg(R.string.studio_processing_start)
            )
            val res = OpenSourceAudioProcessor.prepareInteractiveStems(
                context = app,
                inputPathOrUri = src,
                sourceTitle = cur.sourceTitle.ifBlank { "Track" },
                vocalSuppressionStrength = cur.vocalCutStrength,
                preserveBass = cur.preserveBass,
                onProgress = { p, msg ->
                    _audioLab.value = _audioLab.value.copy(progress = p, statusText = msg)
                }
            )
            res.fold(
                onSuccess = { session ->
                    releaseActiveStemsSession()
                    activeStemsSession = session
                    preparedStemsSignature = sig
                    stemPreviewPlayer.loadSession(session)
                    stemPreviewPlayer.setBalance(_audioLab.value.stemBalance)
                    _audioLab.value = _audioLab.value.copy(
                        isProcessing = false,
                        progress = 1f,
                        hasPreparedStems = true,
                        previewDurationMs = session.durationMs,
                        previewPositionMs = 0L
                    )
                    if (autoPlay) {
                        startAudioLabStemPlayback()
                    }
                },
                onFailure = { err ->
                    _audioLab.value = _audioLab.value.copy(isProcessing = false)
                    _snackbarEvents.tryEmit(err.message ?: "Stem analysis failed")
                }
            )
        }
    }

    private fun startAudioLabStemPlayback() {
        if (activeStemsSession == null) return
        stemPreviewPlayer.setBalance(_audioLab.value.stemBalance)
        stemPreviewPlayer.play(viewModelScope) { posMs, playing ->
            _audioLab.value = _audioLab.value.copy(
                previewPositionMs = posMs,
                isPreviewPlaying = playing
            )
        }
    }

    fun toggleAudioLabStemPreview() {
        val cur = _audioLab.value
        if (cur.isPreviewPlaying) {
            stemPreviewPlayer.pause()
            _audioLab.value = cur.copy(isPreviewPlaying = false)
        } else if (activeStemsSession?.isValid() == true && cur.hasPreparedStems) {
            startAudioLabStemPlayback()
        } else {
            prepareAudioLabStems(autoPlay = true)
        }
    }

    fun seekAudioLabPreview(positionMs: Long) {
        stemPreviewPlayer.seekToMs(positionMs)
        _audioLab.value = _audioLab.value.copy(
            previewPositionMs = positionMs.coerceIn(0L, _audioLab.value.previewDurationMs.coerceAtLeast(1L))
        )
    }

    fun exportAudioLabBalancedMix() {
        val cur = _audioLab.value
        val src = cur.sourcePathOrUri ?: return
        if (cur.isProcessing) return

        viewModelScope.launch {
            _audioLab.value = cur.copy(
                isProcessing = true,
                progress = 0.1f,
                statusText = lMsg(R.string.stem_export_balanced)
            )
            val tempDir = File(app.cacheDir, "audiolab_mix_${System.currentTimeMillis()}")
            val baseName = sanitizeMediaFileName(cur.sourceTitle, fallback = "AudioLab")
            val tag = when {
                cur.stemBalance <= -0.95f -> "Vocal Solo"
                cur.stemBalance >= 0.95f -> "Vocal Cut"
                else -> "Balance Mix"
            }
            val sig = "$src|${cur.vocalCutStrength}|${cur.preserveBass}"
            val session = activeStemsSession?.takeIf { preparedStemsSignature == sig && it.isValid() }

            val fileRes = if (session != null) {
                OpenSourceAudioProcessor.exportInteractiveSessionMix(
                    session = session,
                    outputDir = tempDir,
                    fileNameBase = "$baseName ($tag)",
                    balance = cur.stemBalance
                )
            } else {
                OpenSourceAudioProcessor.separateVocalsAndMusic(
                    context = app,
                    inputPathOrUri = src,
                    outputDir = tempDir,
                    baseName = baseName,
                    produceInstrumental = false,
                    produceVocal = false,
                    vocalSuppressionStrength = cur.vocalCutStrength,
                    preserveBass = cur.preserveBass,
                    stemBalance = cur.stemBalance,
                    produceBalancedMix = true,
                    onProgress = { p, msg ->
                        _audioLab.value = _audioLab.value.copy(progress = p, statusText = msg)
                    }
                ).map { res ->
                    res.balancedMixFile ?: throw IllegalStateException("Balanced mix export failed")
                }
            }

            fileRes.fold(
                onSuccess = { outFile ->
                    val mixTitle = "${cur.sourceTitle} ($tag)"
                    val exported = withContext(Dispatchers.IO) {
                        exporter.exportToDownloads(outFile, mixTitle, "Studio")
                    }
                    val studioFolderId = ensureRootLibraryFolder("Studio")
                    dao.insert(
                        DownloadEntity(
                            url = "prismflow://audiolab/mix/${System.currentTimeMillis()}",
                            title = mixTitle,
                            uploader = "Audio Lab",
                            modeName = DownloadMode.AUDIO_ONLY.name,
                            audioContainerName = AudioContainer.WAV.name,
                            folderId = studioFolderId,
                            statusName = DownloadStatus.COMPLETED.name,
                            progressPercent = 100f,
                            statusLine = "Audio Lab • $tag",
                            outputFilePath = exported.localFilePath,
                            publicUriString = exported.publicUriString,
                            fileSizeBytes = exported.fileSizeBytes,
                            codecSummary = "$tag • WAV"
                        )
                    )
                    _audioLab.value = _audioLab.value.copy(isProcessing = false, progress = 1f)
                    _snackbarEvents.tryEmit(lMsg(R.string.msg_studio_export_done, mixTitle.take(28)))
                },
                onFailure = { err ->
                    _audioLab.value = _audioLab.value.copy(isProcessing = false)
                    _snackbarEvents.tryEmit(err.message ?: "Balanced mix failed")
                }
            )
            runCatching { tempDir.deleteRecursively() }
        }
    }

    fun runStudioAudioLabVocalCut(splitStems: Boolean) {
        val cur = _audioLab.value
        val src = cur.sourcePathOrUri ?: return
        if (cur.isProcessing) return

        viewModelScope.launch {
            _audioLab.value = cur.copy(
                isProcessing = true,
                progress = 0.05f,
                statusText = lMsg(R.string.studio_processing_start)
            )
            val tempDir = File(app.cacheDir, "audiolab_stems_${System.currentTimeMillis()}")
            val baseName = sanitizeMediaFileName(cur.sourceTitle, fallback = "AudioLab")
            val res = OpenSourceAudioProcessor.separateVocalsAndMusic(
                context = app,
                inputPathOrUri = src,
                outputDir = tempDir,
                baseName = baseName,
                produceInstrumental = true,
                produceVocal = splitStems,
                vocalSuppressionStrength = cur.vocalCutStrength,
                preserveBass = cur.preserveBass,
                onProgress = { p, msg ->
                    _audioLab.value = _audioLab.value.copy(progress = p, statusText = msg)
                }
            )
            res.fold(
                onSuccess = { stems ->
                    val studioFolderId = ensureRootLibraryFolder("Studio")
                    val now = System.currentTimeMillis()
                    stems.instrumentalFile?.takeIf { it.exists() }?.let { instr ->
                        val instrTitle = "${cur.sourceTitle} (Instrumental)"
                        val exported = withContext(Dispatchers.IO) {
                            exporter.exportToDownloads(instr, instrTitle, "Studio")
                        }
                        dao.insert(
                            DownloadEntity(
                                url = "prismflow://audiolab/instr/$now",
                                title = instrTitle,
                                uploader = "Audio Lab",
                                modeName = DownloadMode.AUDIO_ONLY.name,
                                audioContainerName = AudioContainer.WAV.name,
                                folderId = studioFolderId,
                                statusName = DownloadStatus.COMPLETED.name,
                                progressPercent = 100f,
                                statusLine = "Audio Lab • Vocal Cut",
                                outputFilePath = exported.localFilePath,
                                publicUriString = exported.publicUriString,
                                fileSizeBytes = exported.fileSizeBytes,
                                codecSummary = "Vocal Cut • WAV"
                            )
                        )
                    }
                    stems.vocalFile?.takeIf { it.exists() }?.let { vocal ->
                        val vocTitle = "${cur.sourceTitle} (Vocals)"
                        val exported = withContext(Dispatchers.IO) {
                            exporter.exportToDownloads(vocal, vocTitle, "Studio")
                        }
                        dao.insert(
                            DownloadEntity(
                                url = "prismflow://audiolab/vocal/$now",
                                title = vocTitle,
                                uploader = "Audio Lab",
                                modeName = DownloadMode.AUDIO_ONLY.name,
                                audioContainerName = AudioContainer.WAV.name,
                                folderId = studioFolderId,
                                statusName = DownloadStatus.COMPLETED.name,
                                progressPercent = 100f,
                                statusLine = "Audio Lab • Vocals",
                                outputFilePath = exported.localFilePath,
                                publicUriString = exported.publicUriString,
                                fileSizeBytes = exported.fileSizeBytes,
                                codecSummary = "Vocals Stem • WAV"
                            )
                        )
                    }
                    _audioLab.value = _audioLab.value.copy(isProcessing = false, progress = 1f)
                    _snackbarEvents.tryEmit(
                        lMsg(if (splitStems) R.string.msg_split_done else R.string.msg_vocal_cut_done)
                    )
                },
                onFailure = { err ->
                    _audioLab.value = _audioLab.value.copy(isProcessing = false)
                    _snackbarEvents.tryEmit(err.message ?: "Audio Lab error")
                }
            )
            runCatching { tempDir.deleteRecursively() }
        }
    }

    fun runStudioAudioLabMidi() {
        val cur = _audioLab.value
        val src = cur.sourcePathOrUri ?: return
        if (cur.isProcessing) return

        viewModelScope.launch {
            _audioLab.value = cur.copy(
                isProcessing = true,
                progress = 0.05f,
                statusText = lMsg(R.string.studio_processing_start)
            )
            val tempDir = File(app.cacheDir, "audiolab_midi_${System.currentTimeMillis()}").apply { mkdirs() }
            val cleanBase = sanitizeMediaFileName(cur.sourceTitle, fallback = "MidiTrack")
            val res = OpenSourceAudioProcessor.transcribeToMidi(
                context = app,
                inputPathOrUri = src,
                outputDir = tempDir,
                baseName = cleanBase,
                instrument = cur.midiInstrument,
                sensitivity = cur.midiSensitivity,
                onProgress = { p, msg ->
                    _audioLab.value = _audioLab.value.copy(progress = p, statusText = msg)
                }
            )
            res.fold(
                onSuccess = { midiFile ->
                    val midiTitle = "${cur.sourceTitle} (${cur.midiInstrument.label})"
                    val exported = withContext(Dispatchers.IO) {
                        exporter.exportToDownloads(midiFile, midiTitle, "Studio")
                    }
                    val studioFolderId = ensureRootLibraryFolder("Studio")
                    dao.insert(
                        DownloadEntity(
                            url = "prismflow://audiolab/midi/${System.currentTimeMillis()}",
                            title = midiTitle,
                            uploader = "Audio Lab",
                            modeName = DownloadMode.AUDIO_ONLY.name,
                            audioContainerName = AudioContainer.MIDI.name,
                            folderId = studioFolderId,
                            statusName = DownloadStatus.COMPLETED.name,
                            progressPercent = 100f,
                            statusLine = "Audio Lab • SMF MIDI",
                            outputFilePath = exported.localFilePath,
                            publicUriString = exported.publicUriString,
                            fileSizeBytes = exported.fileSizeBytes,
                            codecSummary = "MIDI • ${cur.midiInstrument.label}"
                        )
                    )
                    _audioLab.value = _audioLab.value.copy(isProcessing = false, progress = 1f)
                    _snackbarEvents.tryEmit(lMsg(R.string.msg_midi_done))
                },
                onFailure = { err ->
                    _audioLab.value = _audioLab.value.copy(isProcessing = false)
                    _snackbarEvents.tryEmit(err.message ?: "MIDI conversion error")
                }
            )
            runCatching { tempDir.deleteRecursively() }
        }
    }

    // ---- Batch Cutter Actions (Split into N files -> Library/Cutter/<Folder>) ----

    fun addCutterSplitAtPlayhead(playheadMs: Long) {
        val cur = _studioEditor.value
        if (cur.sourceDurationMs <= 0L) return
        val split = MediaEditorEngine.addSplitPointToSegments(
            existing = cur.cutterSegments,
            splitPointMs = playheadMs,
            totalDurationMs = cur.sourceDurationMs,
            baseTitle = cur.sourceTitle.ifBlank { "Track" }
        )
        val next = if (cur.cutterBulkNamesText.isNotBlank()) {
            MediaEditorEngine.applyBulkNamesToSegments(split, cur.cutterBulkNamesText)
        } else {
            split
        }
        _studioEditor.value = cur.copy(cutterSegments = next)
    }

    fun splitCutterEqualParts(partsCount: Int) {
        val cur = _studioEditor.value
        if (cur.sourceDurationMs <= 0L) return
        val split = MediaEditorEngine.buildEqualCutterSegments(
            baseTitle = cur.sourceTitle.ifBlank { "Track" },
            totalDurationMs = cur.sourceDurationMs,
            partsCount = partsCount,
            existingSegments = cur.cutterSegments
        )
        val segs = if (cur.cutterBulkNamesText.isNotBlank()) {
            MediaEditorEngine.applyBulkNamesToSegments(split, cur.cutterBulkNamesText)
        } else {
            split
        }
        _studioEditor.value = cur.copy(cutterSegments = segs)
    }

    fun autoDetectCutterSilenceSplits() {
        val cur = _studioEditor.value
        val src = cur.sourcePathOrUri ?: return
        if (cur.isDetectingSilence || cur.sourceDurationMs <= 0L) return

        viewModelScope.launch {
            _studioEditor.value = _studioEditor.value.copy(isDetectingSilence = true)
            val points = runCatching {
                OpenSourceAudioProcessor.detectTrackSplitPoints(
                    context = app,
                    inputPathOrUri = src,
                    durationMs = cur.sourceDurationMs,
                    bucketCount = 360
                )
            }.getOrDefault(emptyList())

            if (points.isNotEmpty()) {
                val latest = _studioEditor.value
                val split = MediaEditorEngine.buildSegmentsFromSplitPoints(
                    baseTitle = latest.sourceTitle.ifBlank { "Track" },
                    totalDurationMs = latest.sourceDurationMs,
                    splitPointsMs = points,
                    existingSegments = latest.cutterSegments
                )
                val segs = if (latest.cutterBulkNamesText.isNotBlank()) {
                    MediaEditorEngine.applyBulkNamesToSegments(split, latest.cutterBulkNamesText)
                } else {
                    split
                }
                _studioEditor.value = latest.copy(
                    isDetectingSilence = false,
                    cutterSegments = segs
                )
                _snackbarEvents.tryEmit(lMsg(R.string.msg_silence_detected, segs.size))
            } else {
                _studioEditor.value = _studioEditor.value.copy(isDetectingSilence = false)
                _snackbarEvents.tryEmit(lMsg(R.string.msg_silence_none))
            }
        }
    }

    fun setCutterNamingMode(mode: CutterNamingMode) {
        val cur = _studioEditor.value
        val nextBulk = if (
            mode == CutterNamingMode.BATCH_TEXT &&
            cur.cutterBulkNamesText.isBlank() &&
            cur.cutterSegments.any { it.hasCustomTitle }
        ) {
            cur.cutterSegments.joinToString("\n") { it.title }
        } else {
            cur.cutterBulkNamesText
        }
        _studioEditor.value = cur.copy(
            cutterNamingMode = mode,
            cutterBulkNamesText = nextBulk
        )
    }

    fun setCutterBulkNamesText(text: String) {
        _studioEditor.value = _studioEditor.value.copy(cutterBulkNamesText = text)
    }

    fun applyBulkNamesToCutterSegments() {
        val cur = _studioEditor.value
        val names = MediaEditorEngine.parseBulkCutterNames(cur.cutterBulkNamesText)
        if (names.isEmpty()) return
        val updated = MediaEditorEngine.applyBulkNamesToSegments(cur.cutterSegments, cur.cutterBulkNamesText)
        _studioEditor.value = cur.copy(cutterSegments = updated)
        val appliedCount = minOf(names.size, updated.size)
        _snackbarEvents.tryEmit(lMsg(R.string.msg_cutter_bulk_applied, appliedCount, updated.size))
    }

    fun loadCurrentSliceNamesIntoBulkBox() {
        val cur = _studioEditor.value
        val lines = cur.cutterSegments.joinToString("\n") { it.title }
        _studioEditor.value = cur.copy(cutterBulkNamesText = lines)
    }

    fun autoSplitToMatchBulkNamesCount() {
        val cur = _studioEditor.value
        if (cur.sourceDurationMs <= 0L) return
        val names = MediaEditorEngine.parseBulkCutterNames(cur.cutterBulkNamesText)
        if (names.isEmpty()) return
        val targetCount = names.size.coerceIn(1, 50)
        val split = MediaEditorEngine.buildEqualCutterSegments(
            baseTitle = cur.sourceTitle.ifBlank { "Track" },
            totalDurationMs = cur.sourceDurationMs,
            partsCount = targetCount,
            existingSegments = cur.cutterSegments
        )
        val named = MediaEditorEngine.applyBulkNamesToSegments(split, cur.cutterBulkNamesText)
        _studioEditor.value = cur.copy(cutterSegments = named)
        _snackbarEvents.tryEmit(lMsg(R.string.msg_cutter_bulk_applied, minOf(names.size, named.size), named.size))
    }

    fun renameCutterSegment(id: String, newTitle: String) {
        val cur = _studioEditor.value
        val next = cur.cutterSegments.map { seg ->
            if (seg.id == id) {
                seg.copy(
                    title = newTitle,
                    hasCustomTitle = newTitle.isNotBlank()
                )
            } else seg
        }
        _studioEditor.value = cur.copy(cutterSegments = next)
    }

    fun toggleCutterSegmentAudioOnly(id: String) {
        val cur = _studioEditor.value
        val next = cur.cutterSegments.map { seg ->
            if (seg.id == id) {
                seg.copy(extractAudioOnly = !seg.extractAudioOnly)
            } else seg
        }
        _studioEditor.value = cur.copy(cutterSegments = next)
    }

    fun updateCutterSegment(id: String, newTitle: String, startMs: Long, endMs: Long) {
        val cur = _studioEditor.value
        val maxDur = cur.sourceDurationMs.coerceAtLeast(1000L)
        val safeStart = startMs.coerceIn(0L, maxDur - 300L)
        val safeEnd = endMs.coerceIn(safeStart + 300L, maxDur)
        val next = cur.cutterSegments.map { seg ->
            if (seg.id == id) {
                val trimmed = newTitle.trim()
                val titleChanged = trimmed.isNotEmpty() && trimmed != seg.title
                seg.copy(
                    title = trimmed.ifBlank { seg.title },
                    startMs = safeStart,
                    endMs = safeEnd,
                    hasCustomTitle = seg.hasCustomTitle || titleChanged
                )
            } else seg
        }
        _studioEditor.value = cur.copy(cutterSegments = next)
    }

    fun deleteCutterSegment(id: String) {
        val cur = _studioEditor.value
        if (cur.cutterSegments.size <= 1) return
        val filtered = cur.cutterSegments.filterNot { it.id == id }
            .mapIndexed { idx, seg -> seg.copy(index = idx + 1) }
        _studioEditor.value = cur.copy(cutterSegments = filtered)
    }

    fun setCutterFolderName(name: String) {
        _studioEditor.value = _studioEditor.value.copy(cutterFolderName = name)
    }

    fun setCutterOutputFormat(format: EditorOutputFormat) {
        _studioEditor.value = _studioEditor.value.copy(cutterOutputFormat = format)
    }

    fun exportCutterBatch() {
        val rawCur = _studioEditor.value
        val src = rawCur.sourcePathOrUri ?: return
        if (rawCur.cutterSegments.isEmpty() || rawCur.isExporting) return

        val syncedSegments = if (
            rawCur.cutterNamingMode == CutterNamingMode.BATCH_TEXT &&
            rawCur.cutterBulkNamesText.isNotBlank()
        ) {
            MediaEditorEngine.applyBulkNamesToSegments(rawCur.cutterSegments, rawCur.cutterBulkNamesText)
        } else {
            rawCur.cutterSegments
        }
        val cur = rawCur.copy(cutterSegments = syncedSegments)
        _studioEditor.value = cur

        viewModelScope.launch {
            _studioEditor.value = _studioEditor.value.copy(
                isExporting = true,
                exportProgress = 0.02f,
                exportStatusText = lMsg(R.string.cutter_exporting_start, cur.cutterSegments.size)
            )
            val result = MediaEditorEngine.exportCutterSegmentsBatch(
                context = app,
                sourcePathOrUri = src,
                sourceTitle = cur.sourceTitle,
                isVideo = cur.isSourceVideo,
                segments = cur.cutterSegments,
                outputFormat = cur.cutterOutputFormat,
                onProgress = { idx, total, segTitle ->
                    _studioEditor.value = _studioEditor.value.copy(
                        exportProgress = (idx.toFloat() / total.toFloat()).coerceIn(0.05f, 0.92f),
                        exportStatusText = "$idx/$total • $segTitle"
                    )
                }
            )

            result.fold(
                onSuccess = { batchResults ->
                    val cutterRootId = ensureRootLibraryFolder("Cutter")
                    val desiredSessionName = sanitizeMediaFileName(
                        cur.cutterFolderName.ifBlank { cur.sourceTitle },
                        fallback = "Cut Session"
                    )
                    val uniqueSessionName = resolveUniqueSubFolderName(cutterRootId, desiredSessionName)
                    val sessionFolderId = folderDao.insert(
                        LibraryFolderEntity(
                            name = uniqueSessionName,
                            parentFolderId = cutterRootId
                        )
                    )

                    val nowBase = System.currentTimeMillis()
                    batchResults.forEachIndexed { idx, item ->
                        val ext = item.outputFile.extension.lowercase()
                        val isAudio = ext in setOf("mp3", "m4a", "wav", "aac", "flac", "opus")
                        val finalTitle = item.effectiveTitle.ifBlank { item.segment.title }
                        val exported = withContext(Dispatchers.IO) {
                            exporter.exportToDownloads(
                                sourceFile = item.outputFile,
                                preferredTitle = finalTitle,
                                subFolderRelativePath = "Cutter/$uniqueSessionName"
                            )
                        }
                        dao.insert(
                            DownloadEntity(
                                url = "prismflow://cutter/$nowBase/${item.segment.index}",
                                title = finalTitle,
                                uploader = uniqueSessionName,
                                platformName = SourcePlatform.GENERIC.name,
                                thumbnailUrl = cur.sourceThumbnailUrl,
                                durationSec = (item.segment.durationMs / 1000L).coerceAtLeast(1L),
                                modeName = if (isAudio) DownloadMode.AUDIO_ONLY.name else DownloadMode.VIDEO_AUDIO.name,
                                audioContainerName = when (ext) {
                                    "mp3" -> AudioContainer.MP3.name
                                    "wav" -> AudioContainer.WAV.name
                                    else -> AudioContainer.M4A.name
                                },
                                folderId = sessionFolderId,
                                statusName = DownloadStatus.COMPLETED.name,
                                progressPercent = 100f,
                                etaSeconds = 0L,
                                statusLine = "Cutter • ${ext.uppercase()}",
                                outputFilePath = exported.localFilePath,
                                publicUriString = exported.publicUriString,
                                fileSizeBytes = exported.fileSizeBytes,
                                codecSummary = "Cutter #${item.segment.index} • ${ext.uppercase()}",
                                createdAt = nowBase + idx,
                                updatedAt = nowBase + idx
                            )
                        )
                    }
                    runCatching { batchResults.firstOrNull()?.outputFile?.parentFile?.deleteRecursively() }
                    _studioEditor.value = _studioEditor.value.copy(
                        isExporting = false,
                        exportProgress = 1f
                    )
                    _snackbarEvents.tryEmit(
                        lMsg(R.string.msg_cutter_batch_done, batchResults.size, uniqueSessionName)
                    )
                },
                onFailure = { err ->
                    _studioEditor.value = _studioEditor.value.copy(isExporting = false)
                    _snackbarEvents.tryEmit(err.message ?: "Batch cut failed")
                }
            )
        }
    }

    private suspend fun ensureRootLibraryFolder(folderName: String): Long {
        val existing = libraryFolders.value.firstOrNull {
            it.parentFolderId == null && it.name.equals(folderName, ignoreCase = true)
        }
        if (existing != null) return existing.id
        return folderDao.insert(
            LibraryFolderEntity(
                name = folderName,
                parentFolderId = null
            )
        )
    }

    private fun resolveUniqueSubFolderName(parentId: Long, baseName: String): String {
        val siblingNames = libraryFolders.value
            .filter { it.parentFolderId == parentId }
            .map { it.name.lowercase() }
            .toSet()
        if (baseName.lowercase() !in siblingNames) return baseName
        var idx = 2
        while ("$baseName ($idx)".lowercase() in siblingNames && idx < 99) {
            idx++
        }
        return "$baseName ($idx)"
    }

    override fun onCleared() {
        playbackTickerJob?.cancel()
        mediaController?.removeListener(mediaControllerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
        releaseActiveStemsSession()
        super.onCleared()
    }
}
