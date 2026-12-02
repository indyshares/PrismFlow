package com.example.ui

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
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
import com.example.engine.CutterSegment
import com.example.engine.DeckId
import com.example.engine.DjMixerEngine
import com.example.engine.EditorAspectRatio
import com.example.engine.EditorOutputFormat
import com.example.engine.EditorVideoFilter
import com.example.engine.MediaEditorEngine
import com.example.engine.MidiInstrumentPreset
import com.example.engine.OpenSourceAudioProcessor
import com.example.engine.TimelineClip
import kotlinx.coroutines.Dispatchers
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
import java.net.URLEncoder

enum class StudioEditorTab {
    TIMELINE,
    BATCH_CUTTER
}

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
    val aspectRatio: EditorAspectRatio = EditorAspectRatio.ORIGINAL,
    val outputFormat: EditorOutputFormat = EditorOutputFormat.AUTO_SOURCE,
    val undoStack: List<List<TimelineClip>> = emptyList(),
    val cutterSegments: List<CutterSegment> = emptyList(),
    val cutterFolderName: String = "",
    val cutterOutputFormat: EditorOutputFormat = EditorOutputFormat.AUTO_SOURCE,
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

    private val _analysisState = MutableStateFlow<AnalysisUiState>(AnalysisUiState.Idle)
    val analysisState: StateFlow<AnalysisUiState> = _analysisState.asStateFlow()

    private val _playingItem = MutableStateFlow<DownloadEntity?>(null)
    val playingItem: StateFlow<DownloadEntity?> = _playingItem.asStateFlow()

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

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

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
        _onlineSearch.value = _onlineSearch.value.copy(surfaceMode = mode)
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
        val nextSurface = if (!platform.supportsDirectYtDlpSearch) {
            SearchSurfaceMode.BUILT_IN_BROWSER
        } else {
            current.surfaceMode
        }
        _onlineSearch.value = current.copy(
            selectedPlatform = platform,
            surfaceMode = nextSurface,
            browserCurrentUrl = targetPage,
            errorMessage = null
        )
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

        // Update built-in browser destination URL as well so user can switch seamlessly between Feed and Browser
        val encoded = URLEncoder.encode(cleanQuery, "UTF-8")
        val browserSearchUrl = String.format(st.selectedPlatform.searchPageTemplate, encoded)

        if (st.surfaceMode == SearchSurfaceMode.BUILT_IN_BROWSER || !st.selectedPlatform.supportsDirectYtDlpSearch) {
            _onlineSearch.value = st.copy(
                surfaceMode = SearchSurfaceMode.BUILT_IN_BROWSER,
                browserCurrentUrl = browserSearchUrl
            )
            return
        }

        viewModelScope.launch {
            _onlineSearch.value = _onlineSearch.value.copy(
                isSearching = true,
                errorMessage = null,
                browserCurrentUrl = browserSearchUrl
            )
            val res = extractorEngine.searchOnline(cleanQuery, st.selectedPlatform, limit = 15)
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
        _playingItem.value = item
    }

    fun closePlayer() {
        _playingItem.value = null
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

    // ---- CapCut-Style Studio Editor & Batch Cutter ----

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
                    undoStack = (cur.undoStack + listOf(cur.clips)).takeLast(12),
                    clips = updatedClips,
                    selectedClipId = newClip.id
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
                    undoStack = emptyList(),
                    cutterSegments = listOf(initialSegment),
                    cutterFolderName = cleanBase,
                    playheadMs = 0L
                )
            }
        }
    }

    fun selectTimelineClip(clipId: String) {
        _studioEditor.value = _studioEditor.value.copy(selectedClipId = clipId)
    }

    private fun pushTimelineEdit(newClips: List<TimelineClip>, nextSelectedId: String? = null) {
        val cur = _studioEditor.value
        _studioEditor.value = cur.copy(
            undoStack = (cur.undoStack + listOf(cur.clips)).takeLast(15),
            clips = newClips,
            selectedClipId = nextSelectedId ?: cur.selectedClipId?.takeIf { id -> newClips.any { it.id == id } }
                ?: newClips.firstOrNull()?.id
        )
    }

    fun undoTimelineEdit() {
        val cur = _studioEditor.value
        val prev = cur.undoStack.lastOrNull() ?: return
        _studioEditor.value = cur.copy(
            clips = prev,
            undoStack = cur.undoStack.dropLast(1),
            selectedClipId = prev.firstOrNull()?.id
        )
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
            pushTimelineEdit(splitResult)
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
        pushTimelineEdit(next, next.firstOrNull()?.id)
    }

    fun updateSelectedClip(transform: (TimelineClip) -> TimelineClip) {
        val cur = _studioEditor.value
        val targetId = cur.selectedClipId ?: cur.clips.firstOrNull()?.id ?: return
        val next = cur.clips.map { if (it.id == targetId) transform(it) else it }
        pushTimelineEdit(next, targetId)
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
                        // Also swap the clip source to the Vocal Cut instrumental right on the timeline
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
                    val totalDurSec = (cur.clips.sumOf { it.effectiveDurationMs } / 1000L).coerceAtLeast(1L)
                    dao.insert(
                        DownloadEntity(
                            url = "prismflow://studio/${System.currentTimeMillis()}",
                            title = finalTitle,
                            uploader = "CapCut Studio",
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

    // ---- Batch Cutter Actions (Split into N files -> Library/Cutter/<Folder>) ----

    fun addCutterSplitAtPlayhead(playheadMs: Long) {
        val cur = _studioEditor.value
        if (cur.sourceDurationMs <= 0L) return
        val next = MediaEditorEngine.addSplitPointToSegments(
            existing = cur.cutterSegments,
            splitPointMs = playheadMs,
            totalDurationMs = cur.sourceDurationMs,
            baseTitle = cur.sourceTitle.ifBlank { "Track" }
        )
        _studioEditor.value = cur.copy(cutterSegments = next)
    }

    fun splitCutterEqualParts(partsCount: Int) {
        val cur = _studioEditor.value
        if (cur.sourceDurationMs <= 0L) return
        val segs = MediaEditorEngine.buildEqualCutterSegments(
            baseTitle = cur.sourceTitle.ifBlank { "Track" },
            totalDurationMs = cur.sourceDurationMs,
            partsCount = partsCount
        )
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
                val segs = MediaEditorEngine.buildSegmentsFromSplitPoints(
                    baseTitle = cur.sourceTitle.ifBlank { "Track" },
                    totalDurationMs = cur.sourceDurationMs,
                    splitPointsMs = points
                )
                _studioEditor.value = _studioEditor.value.copy(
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

    fun updateCutterSegment(id: String, newTitle: String, startMs: Long, endMs: Long) {
        val cur = _studioEditor.value
        val maxDur = cur.sourceDurationMs.coerceAtLeast(1000L)
        val safeStart = startMs.coerceIn(0L, maxDur - 300L)
        val safeEnd = endMs.coerceIn(safeStart + 300L, maxDur)
        val next = cur.cutterSegments.map { seg ->
            if (seg.id == id) {
                seg.copy(
                    title = newTitle.ifBlank { seg.title },
                    startMs = safeStart,
                    endMs = safeEnd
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
        val cur = _studioEditor.value
        val src = cur.sourcePathOrUri ?: return
        if (cur.cutterSegments.isEmpty() || cur.isExporting) return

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
                        val exported = withContext(Dispatchers.IO) {
                            exporter.exportToDownloads(
                                sourceFile = item.outputFile,
                                preferredTitle = item.segment.title,
                                subFolderRelativePath = "Cutter/$uniqueSessionName"
                            )
                        }
                        dao.insert(
                            DownloadEntity(
                                url = "prismflow://cutter/$nowBase/${item.segment.index}",
                                title = item.segment.title,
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
}
