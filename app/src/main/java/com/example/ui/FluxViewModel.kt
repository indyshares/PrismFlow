package com.example.ui

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.FluxDlApplication
import com.example.R
import com.example.data.db.DownloadEntity
import com.example.data.model.AnalyzedMedia
import com.example.data.model.AppLanguage
import com.example.data.model.AudioCodecPref
import com.example.data.model.AudioContainer
import com.example.data.model.DownloadMode
import com.example.data.model.DownloadRequestSpec
import com.example.data.model.DownloadStatus
import com.example.data.model.EngineInitState
import com.example.data.model.FormatOption
import com.example.data.model.MemoryTelemetry
import com.example.data.model.ResolutionPref
import com.example.data.model.SourcePlatform
import com.example.data.model.VideoCodecPref
import com.example.data.model.VideoContainer
import com.example.data.settings.EngineSettings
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

sealed interface AnalysisUiState {
    data object Idle : AnalysisUiState
    data class Loading(val url: String) : AnalysisUiState
    data class Success(val media: AnalyzedMedia) : AnalysisUiState
    data class Error(val message: String) : AnalysisUiState
}

data class CaptureConfigState(
    val urlInput: String = "",
    val mode: DownloadMode = DownloadMode.VIDEO_AUDIO,
    val videoContainer: VideoContainer = VideoContainer.AUTO,
    val audioContainer: AudioContainer = AudioContainer.M4A,
    val videoCodec: VideoCodecPref = VideoCodecPref.AUTO,
    val audioCodec: AudioCodecPref = AudioCodecPref.AUTO,
    val resolution: ResolutionPref = ResolutionPref.BEST,
    val liveStreamMode: Boolean = false,
    val useAria2c: Boolean = false,
    val useCustomConfig: Boolean = false
)

class FluxViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as FluxDlApplication
    private val dao = app.database.downloadDao()
    private val settingsRepo = app.settingsRepository
    private val queueManager = app.queueManager
    private val extractorEngine = app.extractorEngine
    private val memoryMonitor = app.memoryMonitor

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

    private val _captureConfig = MutableStateFlow(CaptureConfigState())
    val captureConfig: StateFlow<CaptureConfigState> = _captureConfig.asStateFlow()

    private val _analysisState = MutableStateFlow<AnalysisUiState>(AnalysisUiState.Idle)
    val analysisState: StateFlow<AnalysisUiState> = _analysisState.asStateFlow()

    private val _playingItem = MutableStateFlow<DownloadEntity?>(null)
    val playingItem: StateFlow<DownloadEntity?> = _playingItem.asStateFlow()

    private val _isExpandingPlaylist = MutableStateFlow(false)
    val isExpandingPlaylist: StateFlow<Boolean> = _isExpandingPlaylist.asStateFlow()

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
            onUrlInputChange(joined)
            _snackbarEvents.tryEmit(lMsg(R.string.msg_link_imported))
        } else if (sharedText.isNotBlank()) {
            onUrlInputChange(sharedText)
        }
    }

    fun applyQuickPreset(
        mode: DownloadMode,
        resolution: ResolutionPref,
        videoCodec: VideoCodecPref,
        videoContainer: VideoContainer,
        audioCodec: AudioCodecPref,
        audioContainer: AudioContainer
    ) {
        _captureConfig.value = _captureConfig.value.copy(
            mode = mode,
            resolution = resolution,
            videoCodec = videoCodec,
            videoContainer = videoContainer,
            audioCodec = audioCodec,
            audioContainer = audioContainer,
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
        _captureConfig.value = _captureConfig.value.copy(audioContainer = container, useCustomConfig = true)
    }

    fun setVideoCodec(codec: VideoCodecPref) {
        _captureConfig.value = _captureConfig.value.copy(videoCodec = codec, useCustomConfig = true)
    }

    fun setAudioCodec(codec: AudioCodecPref) {
        _captureConfig.value = _captureConfig.value.copy(audioCodec = codec, useCustomConfig = true)
    }

    fun setResolution(resolution: ResolutionPref) {
        _captureConfig.value = _captureConfig.value.copy(resolution = resolution, useCustomConfig = true)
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
        viewModelScope.launch {
            _analysisState.value = AnalysisUiState.Loading(target)
            val result = extractorEngine.analyzeUrl(target)
            _analysisState.value = result.fold(
                onSuccess = { AnalysisUiState.Success(it) },
                onFailure = { err ->
                    AnalysisUiState.Error(err.message ?: "Unable to analyze link")
                }
            )
        }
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
            useAria2c = cfg.useAria2c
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
                        useAria2c = cfg.useAria2c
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
    fun clearCompleted() = viewModelScope.launch { queueManager.clearCompleted() }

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
}
