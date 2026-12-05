package com.example.engine

import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.data.db.DownloadDao
import com.example.data.db.DownloadEntity
import com.example.data.model.AudioCodecPref
import com.example.data.model.AudioContainer
import com.example.data.model.AudioPostProcessMode
import com.example.data.model.DownloadMode
import com.example.data.model.DownloadRequestSpec
import com.example.data.model.DownloadStatus
import com.example.data.model.EnqueueResult
import com.example.data.model.MemoryPressureLevel
import com.example.data.model.SourcePlatform
import com.example.data.model.sanitizeMediaFileName
import com.example.data.settings.EngineSettings
import com.example.data.settings.SettingsRepository
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

class DownloadQueueManager(
    private val context: Context,
    private val dao: DownloadDao,
    private val settingsRepo: SettingsRepository,
    val memoryMonitor: MemoryMonitor,
    val extractorEngine: MediaExtractorEngine,
    private val exporter: MediaStoreExporter
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val dispatchMutex = Mutex()
    private val activeJobs = ConcurrentHashMap<Long, Job>()
    private val processIds = ConcurrentHashMap<Long, String>()

    private val _liveProgressOverlay = MutableStateFlow<Map<Long, LiveProgressSnapshot>>(emptyMap())
    val liveProgressOverlay: StateFlow<Map<Long, LiveProgressSnapshot>> = _liveProgressOverlay.asStateFlow()

    @Volatile
    private var latestSettings = EngineSettings()

    @Volatile
    private var isQueuePausedGlobally = false

    @Volatile
    private var lastNotifUpdateMs = 0L

    data class LiveProgressSnapshot(
        val progress: Float,
        val etaSeconds: Long,
        val statusLine: String,
        val title: String = "",
        val isIndeterminate: Boolean = false
    )

    init {
        scope.launch {
            dao.recoverInterruptedDownloads()
            settingsRepo.settingsFlow.collect { settings ->
                latestSettings = settings
                memoryMonitor.updatePolicy(
                    userMaxConcurrency = settings.maxConcurrentDownloads,
                    memoryGuardEnabled = settings.memoryGuardEnabled,
                    cpuGuardEnabled = settings.cpuGuardEnabled,
                    gpuGuardEnabled = settings.gpuGuardEnabled,
                    renderComputeMode = settings.renderComputeMode
                )
                schedulePendingDownloads()
            }
        }

        scope.launch {
            memoryMonitor.telemetry.collect {
                schedulePendingDownloads()
            }
        }

        scope.launch {
            while (isActive) {
                delay(2500L)
                schedulePendingDownloads()
            }
        }
    }

    suspend fun enqueueSingle(spec: DownloadRequestSpec): EnqueueResult {
        return enqueueBatch(listOf(spec))
    }

    suspend fun enqueueBatch(specs: List<DownloadRequestSpec>): EnqueueResult {
        val maxLimit = latestSettings.maxQueueCapacity.coerceIn(10, 100)
        val currentQueueCount = dao.getActiveQueueCount()
        val remainingSlots = (maxLimit - currentQueueCount).coerceAtLeast(0)

        val validSpecs = specs
            .map { it.copy(url = it.url.trim()) }
            .filter { it.url.startsWith("http://", ignoreCase = true) || it.url.startsWith("https://", ignoreCase = true) }
            .distinctBy { "${it.url}|${it.mode}|${it.customFormatId}" }

        val invalidCount = specs.size - validSpecs.size
        val accepted = validSpecs.take(remainingSlots)
        val skippedLimit = (validSpecs.size - accepted.size).coerceAtLeast(0)

        if (accepted.isNotEmpty()) {
            val now = System.currentTimeMillis()
            val entities = accepted.mapIndexed { idx, spec ->
                val platform = SourcePlatform.detect(spec.url)
                DownloadEntity(
                    url = spec.url,
                    title = spec.title?.takeIf { it.isNotBlank() } ?: deriveFallbackTitle(spec.url, platform),
                    uploader = spec.uploader ?: platform.displayName,
                    platformName = platform.name,
                    thumbnailUrl = spec.thumbnailUrl,
                    durationSec = spec.durationSec,
                    modeName = spec.mode.name,
                    videoContainerName = spec.videoContainer.name,
                    audioContainerName = spec.audioContainer.name,
                    videoCodecName = spec.videoCodec.name,
                    audioCodecName = spec.audioCodec.name,
                    resolutionName = spec.resolution.name,
                    postProcessModeName = spec.postProcessMode.name,
                    vocalCutStrength = spec.vocalCutStrength,
                    preserveBass = spec.preserveBass,
                    stemBalance = spec.stemBalance,
                    midiInstrumentName = spec.midiInstrumentName,
                    midiSensitivity = spec.midiSensitivity,
                    customFormatId = spec.customFormatId,
                    isLiveStream = spec.isLiveStream || platform == SourcePlatform.YOUTUBE_LIVE,
                    useAria2c = spec.useAria2c,
                    statusName = DownloadStatus.QUEUED.name,
                    statusLine = "Queued (${platform.shortTag})",
                    priorityOrder = now + idx
                )
            }
            dao.insertAll(entities)
            isQueuePausedGlobally = false
            schedulePendingDownloads()
        }

        return EnqueueResult(
            addedCount = accepted.size,
            skippedDueToLimitCount = skippedLimit,
            skippedDuplicateOrInvalidCount = invalidCount,
            currentQueueCount = dao.getActiveQueueCount()
        )
    }

    suspend fun pauseItem(id: Long) {
        cancelRunningProcess(id)
        dao.updateStatus(id, DownloadStatus.PAUSED.name, "Paused by user")
        removeOverlay(id)
        schedulePendingDownloads()
    }

    suspend fun resumeItem(id: Long) {
        isQueuePausedGlobally = false
        dao.updateStatus(id, DownloadStatus.QUEUED.name, "Queued")
        schedulePendingDownloads()
    }

    suspend fun cancelAndRemoveItem(id: Long) {
        cancelRunningProcess(id)
        removeOverlay(id)
        val entity = dao.getById(id)
        if (entity != null) {
            exporter.deleteExportedMedia(entity.outputFilePath, entity.publicUriString)
        }
        dao.deleteById(id)
        schedulePendingDownloads()
    }

    suspend fun deleteLibraryItems(ids: List<Long>) {
        if (ids.isEmpty()) return
        val entities = dao.getByIds(ids)
        entities.forEach { entity ->
            cancelRunningProcess(entity.id)
            removeOverlay(entity.id)
            exporter.deleteExportedMedia(entity.outputFilePath, entity.publicUriString)
        }
        dao.deleteByIds(ids)
    }

    suspend fun moveToFront(id: Long) {
        val minOrder = System.currentTimeMillis() - 10_000_000_000L
        dao.updatePriority(id, minOrder)
        schedulePendingDownloads()
    }

    suspend fun pauseAll() {
        isQueuePausedGlobally = true
        val runningIds = activeJobs.keys.toList()
        runningIds.forEach { cancelRunningProcess(it) }
        dao.pauseAllActiveAndQueued()
        _liveProgressOverlay.value = emptyMap()
        stopForegroundServiceIfIdle()
    }

    suspend fun resumeAll() {
        isQueuePausedGlobally = false
        dao.resumeAllPausedAndRetryable()
        schedulePendingDownloads()
    }

    suspend fun clearCompleted() {
        dao.clearCompleted()
    }

    suspend fun clearFailed() {
        dao.clearFailedAndCancelled()
    }

    private fun cancelRunningProcess(id: Long) {
        processIds.remove(id)?.let { pid ->
            runCatching { YoutubeDL.getInstance().destroyProcessById(pid) }
        }
        activeJobs.remove(id)?.cancel()
    }

    private fun schedulePendingDownloads() {
        if (isQueuePausedGlobally) return
        scope.launch {
            dispatchMutex.withLock {
                val telemetry = memoryMonitor.sampleNow()
                val allowedWorkers = telemetry.effectiveConcurrency
                if (allowedWorkers <= 0) {
                    updateForegroundServiceState(activeJobs.size, telemetry.pressureLevel, force = true)
                    return@withLock
                }

                val availableWorkerSlots = (allowedWorkers - activeJobs.size).coerceAtLeast(0)
                if (availableWorkerSlots == 0) {
                    updateForegroundServiceState(activeJobs.size, telemetry.pressureLevel)
                    return@withLock
                }

                val nextItems = dao.getNextQueuedItems(availableWorkerSlots)
                if (nextItems.isEmpty() && activeJobs.isEmpty()) {
                    stopForegroundServiceIfIdle()
                    return@withLock
                }

                if (nextItems.isNotEmpty()) {
                    startForegroundService()
                    nextItems.forEach { item ->
                        if (!activeJobs.containsKey(item.id)) {
                            val job = scope.launch { executeDownloadJob(item) }
                            activeJobs[item.id] = job
                        }
                    }
                }
                updateForegroundServiceState(activeJobs.size, telemetry.pressureLevel)
            }
        }
    }

    private suspend fun executeDownloadJob(initialItem: DownloadEntity) {
        val itemId = initialItem.id
        val stagingDir = File(context.cacheDir, "dl_stage_$itemId").apply {
            if (exists()) deleteRecursively()
            mkdirs()
        }

        try {
            var currentItem = dao.getById(itemId) ?: initialItem
            _liveProgressOverlay.value = _liveProgressOverlay.value + (
                itemId to LiveProgressSnapshot(0f, 0L, "Initializing engine…", currentItem.title, isIndeterminate = true)
                )
            dao.updateStatus(itemId, DownloadStatus.ANALYZING.name, "Initializing open-source engine…")
            updateForegroundServiceState(activeJobs.size, memoryMonitor.telemetry.value.pressureLevel, force = true)

            val initialized = extractorEngine.ensureInitialized()
            if (!initialized) {
                throw IllegalStateException("Could not initialize yt-dlp/FFmpeg engine")
            }

            // Enrich title/thumbnail/duration if item was quick-added from URL
            currentItem = dao.getById(itemId) ?: currentItem
            if (currentItem.thumbnailUrl.isNullOrBlank()) {
                val analyzingStatus = "Fetching stream metadata…"
                _liveProgressOverlay.value = _liveProgressOverlay.value + (
                    itemId to LiveProgressSnapshot(0f, 0L, analyzingStatus, currentItem.title, isIndeterminate = true)
                    )
                dao.updateStatus(itemId, DownloadStatus.ANALYZING.name, analyzingStatus)
                updateForegroundServiceState(activeJobs.size, memoryMonitor.telemetry.value.pressureLevel, force = true)

                extractorEngine.analyzeUrl(currentItem.url).onSuccess { meta ->
                    currentItem = currentItem.copy(
                        title = meta.title,
                        uploader = meta.uploader,
                        thumbnailUrl = meta.thumbnailUrl,
                        durationSec = meta.durationSec,
                        isLiveStream = currentItem.isLiveStream || meta.isLive
                    )
                    dao.update(currentItem)
                }
            }

            val telemetrySnap = memoryMonitor.sampleNow()
            val isConstrained = telemetrySnap.pressureLevel != MemoryPressureLevel.OPTIMAL
            val processId = "flux_proc_${itemId}_${System.currentTimeMillis()}"
            processIds[itemId] = processId

            memoryMonitor.updateActiveWorkload(
                downloadWorkers = activeJobs.size,
                renderWorkers = _liveProgressOverlay.value.values.count { it.isIndeterminate }
            )

            val connectingStatus = "Connecting to ${currentItem.platform.displayName}…"
            _liveProgressOverlay.value = _liveProgressOverlay.value + (
                itemId to LiveProgressSnapshot(0f, 0L, connectingStatus, currentItem.title, isIndeterminate = true)
                )
            dao.updateStatus(itemId, DownloadStatus.DOWNLOADING.name, connectingStatus)
            updateForegroundServiceState(activeJobs.size, memoryMonitor.telemetry.value.pressureLevel, force = true)

            suspend fun runWithClientProfile(clientProfile: String) {
                val request = extractorEngine.buildDownloadRequest(
                    entity = currentItem,
                    stagingDir = stagingDir,
                    isMemoryConstrained = isConstrained,
                    ffmpegThreads = telemetrySnap.recommendedFfmpegThreads,
                    youtubeClientProfile = clientProfile
                )
                var lastDbWriteTime = 0L
                YoutubeDL.getInstance().execute(request, processId) { progress, etaInSeconds, line ->
                    val rawProgress = if (progress.isNaN()) -1f else progress
                    val clamped = if (rawProgress < 0f) 0f else rawProgress.coerceIn(0f, 100f)
                    val cleanLine = line.trim().take(120)
                    val isMuxing = cleanLine.contains("ffmpeg", ignoreCase = true) ||
                        cleanLine.contains("Merger", ignoreCase = true) ||
                        cleanLine.contains("ExtractAudio", ignoreCase = true) ||
                        cleanLine.contains("Fixup", ignoreCase = true)

                    val displayLine = when {
                        isMuxing -> "FFmpeg converting & merging…"
                        cleanLine.isNotBlank() -> cleanLine
                        rawProgress >= 0f -> "Downloading ${clamped.toInt()}%"
                        else -> "Preparing stream…"
                    }

                    _liveProgressOverlay.value = _liveProgressOverlay.value + (
                        itemId to LiveProgressSnapshot(
                            progress = if (isMuxing && clamped <= 0f) 99f else clamped,
                            etaSeconds = etaInSeconds,
                            statusLine = displayLine,
                            title = currentItem.title,
                            isIndeterminate = isMuxing || rawProgress < 0f
                        )
                    )

                    val now = System.currentTimeMillis()
                    updateForegroundServiceState(activeJobs.size, memoryMonitor.telemetry.value.pressureLevel, force = isMuxing)

                    if (now - lastDbWriteTime > 450L) {
                        lastDbWriteTime = now
                        scope.launch {
                            if (isMuxing) {
                                dao.updateStatus(itemId, DownloadStatus.REMUXING.name, displayLine)
                            } else {
                                dao.updateProgress(itemId, clamped, etaInSeconds, displayLine)
                            }
                        }
                    }
                }
            }

            try {
                runWithClientProfile(MediaExtractorEngine.PRIMARY_YT_CLIENTS)
            } catch (ce: CancellationException) {
                throw ce
            } catch (firstErr: Throwable) {
                if (MediaExtractorEngine.isBotOrAuthError(firstErr.message)) {
                    _liveProgressOverlay.value = _liveProgressOverlay.value + (
                        itemId to LiveProgressSnapshot(0f, 0L, "Switching extraction profile (Tier 2)…", currentItem.title, isIndeterminate = true)
                        )
                    dao.updateStatus(itemId, DownloadStatus.DOWNLOADING.name, "Switching extraction profile (Tier 2)…")
                    stagingDir.listFiles()?.forEach { f ->
                        if (f.name.endsWith(".part") || f.name.endsWith(".ytdl")) f.delete()
                    }
                    try {
                        runWithClientProfile(MediaExtractorEngine.FALLBACK_YT_CLIENTS)
                    } catch (secondErr: Throwable) {
                        if (MediaExtractorEngine.isBotOrAuthError(secondErr.message)) {
                            _liveProgressOverlay.value = _liveProgressOverlay.value + (
                                itemId to LiveProgressSnapshot(0f, 0L, "Switching extraction profile (Tier 3)…", currentItem.title, isIndeterminate = true)
                                )
                            dao.updateStatus(itemId, DownloadStatus.DOWNLOADING.name, "Switching extraction profile (Tier 3)…")
                            stagingDir.listFiles()?.forEach { f ->
                                if (f.name.endsWith(".part") || f.name.endsWith(".ytdl")) f.delete()
                            }
                            try {
                                runWithClientProfile(MediaExtractorEngine.DEEP_FALLBACK_YT_CLIENTS)
                            } catch (thirdErr: Throwable) {
                                throw IllegalStateException(
                                    "YouTube extraction temporarily restricted by network anti-bot policy. Please try again shortly. (${thirdErr.message?.take(100)})"
                                )
                            }
                        } else {
                            throw secondErr
                        }
                    }
                } else {
                    throw firstErr
                }
            }

            // Recover full Unicode/Thai metadata title & details from yt-dlp .info.json
            val infoJsonFile = stagingDir.listFiles()
                ?.firstOrNull { it.isFile && it.name.endsWith(".info.json") }
            if (infoJsonFile != null) {
                runCatching {
                    val json = org.json.JSONObject(infoJsonFile.readText(Charsets.UTF_8))
                    val jsonTitle = json.optString("title").takeIf { it.isNotBlank() }
                    val jsonUploader = json.optString("uploader").takeIf { it.isNotBlank() }
                        ?: json.optString("channel").takeIf { it.isNotBlank() }
                    val jsonThumb = json.optString("thumbnail").takeIf { it.isNotBlank() }
                    val jsonDuration = json.optLong("duration", 0L).coerceAtLeast(0L)
                    currentItem = (dao.getById(itemId) ?: currentItem).copy(
                        title = jsonTitle ?: currentItem.title,
                        uploader = jsonUploader ?: currentItem.uploader,
                        thumbnailUrl = currentItem.thumbnailUrl ?: jsonThumb,
                        durationSec = if (currentItem.durationSec > 0L) currentItem.durationSec else jsonDuration
                    )
                    dao.update(currentItem)
                }
                runCatching { infoJsonFile.delete() }
            }

            val outputFile = stagingDir.listFiles()
                ?.filter {
                    it.isFile && it.length() > 0L &&
                        !it.name.endsWith(".part") &&
                        !it.name.endsWith(".ytdl") &&
                        !it.name.endsWith(".info.json") &&
                        it.name != "webview_cookies.txt"
                }
                ?.maxByOrNull { it.lastModified() }
                ?: throw IllegalStateException("Download completed but output file was empty")

            val effectivePostMode = when {
                currentItem.audioContainer == AudioContainer.MIDI ||
                    currentItem.audioCodec == AudioCodecPref.MIDI ||
                    currentItem.postProcessMode == AudioPostProcessMode.MIDI_CONVERT -> AudioPostProcessMode.MIDI_CONVERT
                else -> currentItem.postProcessMode
            }

            if (effectivePostMode == AudioPostProcessMode.MIDI_CONVERT) {
                val isPureMidiPreset = currentItem.mode == DownloadMode.AUDIO_ONLY &&
                    (currentItem.audioContainer == AudioContainer.MIDI || currentItem.audioCodec == AudioCodecPref.MIDI)
                val instrument = MidiInstrumentPreset.entries.firstOrNull {
                    it.name == currentItem.midiInstrumentName
                } ?: MidiInstrumentPreset.PIANO

                val inputForMidi = if (isPureMidiPreset) {
                    outputFile.absolutePath
                } else {
                    val exportedOrig = exporter.exportToDownloads(outputFile, preferredTitle = currentItem.title)
                    val finishedOrig = (dao.getById(itemId) ?: currentItem).copy(
                        statusName = DownloadStatus.COMPLETED.name,
                        progressPercent = 100f,
                        etaSeconds = 0L,
                        statusLine = "Saved • ${outputFile.extension.uppercase()} (+ MIDI)",
                        outputFilePath = exportedOrig.localFilePath,
                        publicUriString = exportedOrig.publicUriString,
                        fileSizeBytes = exportedOrig.fileSizeBytes,
                        codecSummary = "${currentItem.displayCodecLabel} • ${outputFile.extension.uppercase()}",
                        updatedAt = System.currentTimeMillis(),
                        errorMessage = null
                    )
                    dao.update(finishedOrig)
                    exportedOrig.localFilePath
                }

                val midiStageDir = File(stagingDir, "midi_out")
                val safeBase = sanitizeMediaFileName(currentItem.title)
                val midiResult = OpenSourceAudioProcessor.transcribeToMidi(
                    context = context,
                    inputPathOrUri = inputForMidi,
                    outputDir = midiStageDir,
                    baseName = safeBase,
                    instrument = instrument,
                    sensitivity = currentItem.midiSensitivity,
                    onProgress = { p, msg ->
                        _liveProgressOverlay.value = _liveProgressOverlay.value + (
                            itemId to LiveProgressSnapshot(90f + p * 10f, 0L, msg, currentItem.title, isIndeterminate = false)
                            )
                    }
                ).getOrThrow()

                val midiTitle = if (isPureMidiPreset) currentItem.title else "${currentItem.title} (MIDI)"
                val exported = exporter.exportToDownloads(midiResult, preferredTitle = midiTitle)
                if (isPureMidiPreset) {
                    val finished = (dao.getById(itemId) ?: currentItem).copy(
                        modeName = DownloadMode.AUDIO_ONLY.name,
                        audioContainerName = AudioContainer.MIDI.name,
                        statusName = DownloadStatus.COMPLETED.name,
                        progressPercent = 100f,
                        etaSeconds = 0L,
                        statusLine = "Saved • MIDI",
                        outputFilePath = exported.localFilePath,
                        publicUriString = exported.publicUriString,
                        fileSizeBytes = exported.fileSizeBytes,
                        codecSummary = "MIDI (.mid) • ${instrument.label}",
                        updatedAt = System.currentTimeMillis(),
                        errorMessage = null
                    )
                    dao.update(finished)
                } else {
                    dao.insert(
                        currentItem.copy(
                            id = 0L,
                            title = midiTitle,
                            uploader = instrument.label,
                            modeName = DownloadMode.AUDIO_ONLY.name,
                            audioContainerName = AudioContainer.MIDI.name,
                            audioCodecName = AudioCodecPref.MIDI.name,
                            statusName = DownloadStatus.COMPLETED.name,
                            progressPercent = 100f,
                            etaSeconds = 0L,
                            statusLine = "Saved • Auto MIDI",
                            outputFilePath = exported.localFilePath,
                            publicUriString = exported.publicUriString,
                            fileSizeBytes = exported.fileSizeBytes,
                            codecSummary = "MIDI (.mid) • ${instrument.label}",
                            updatedAt = System.currentTimeMillis() + 1L,
                            errorMessage = null
                        )
                    )
                }
            } else if (effectivePostMode == AudioPostProcessMode.VOCAL_CUT ||
                effectivePostMode == AudioPostProcessMode.SPLIT_STEMS
            ) {
                val keepOriginalVideo = currentItem.mode != DownloadMode.AUDIO_ONLY
                if (keepOriginalVideo) {
                    val exportedOrig = exporter.exportToDownloads(outputFile, preferredTitle = currentItem.title)
                    val finishedOrig = (dao.getById(itemId) ?: currentItem).copy(
                        statusName = DownloadStatus.COMPLETED.name,
                        progressPercent = 100f,
                        etaSeconds = 0L,
                        statusLine = "Saved • ${outputFile.extension.uppercase()} (+ Vocal Cut)",
                        outputFilePath = exportedOrig.localFilePath,
                        publicUriString = exportedOrig.publicUriString,
                        fileSizeBytes = exportedOrig.fileSizeBytes,
                        codecSummary = "${currentItem.displayCodecLabel} • ${outputFile.extension.uppercase()}",
                        updatedAt = System.currentTimeMillis(),
                        errorMessage = null
                    )
                    dao.update(finishedOrig)
                }

                val stemStageDir = File(stagingDir, "stem_out")
                val safeBase = sanitizeMediaFileName(currentItem.title)
                val balance = currentItem.stemBalance.coerceIn(-1f, 1f)
                val isSplitMode = effectivePostMode == AudioPostProcessMode.SPLIT_STEMS
                val useCustomBalanceAsPrimary = !isSplitMode && balance < 0.95f
                val produceBalancedExtra = isSplitMode && abs(balance) < 0.95f

                val splitResult = OpenSourceAudioProcessor.separateVocalsAndMusic(
                    context = context,
                    inputPathOrUri = outputFile.absolutePath,
                    outputDir = stemStageDir,
                    baseName = safeBase,
                    produceInstrumental = !useCustomBalanceAsPrimary,
                    produceVocal = isSplitMode,
                    vocalSuppressionStrength = currentItem.vocalCutStrength,
                    preserveBass = currentItem.preserveBass,
                    stemBalance = balance,
                    produceBalancedMix = useCustomBalanceAsPrimary || produceBalancedExtra,
                    onProgress = { p, msg ->
                        _liveProgressOverlay.value = _liveProgressOverlay.value + (
                            itemId to LiveProgressSnapshot(85f + p * 14f, 0L, msg, currentItem.title, isIndeterminate = false)
                            )
                    }
                ).getOrThrow()

                val primaryStemFile = if (useCustomBalanceAsPrimary) {
                    splitResult.balancedMixFile ?: splitResult.instrumentalFile
                } else {
                    splitResult.instrumentalFile
                } ?: throw IllegalStateException("Vocal Cut output missing")

                val primaryLabel = when {
                    useCustomBalanceAsPrimary && balance <= -0.95f -> "Vocal Solo"
                    useCustomBalanceAsPrimary -> "Balance Mix"
                    else -> "Vocal Cut"
                }
                val primaryTitle = "${currentItem.title} ($primaryLabel)"
                val exportedPrimary = exporter.exportToDownloads(primaryStemFile, preferredTitle = primaryTitle)

                if (keepOriginalVideo) {
                    dao.insert(
                        currentItem.copy(
                            id = 0L,
                            title = primaryTitle,
                            modeName = DownloadMode.AUDIO_ONLY.name,
                            audioContainerName = AudioContainer.WAV.name,
                            statusName = DownloadStatus.COMPLETED.name,
                            progressPercent = 100f,
                            etaSeconds = 0L,
                            statusLine = "Saved • $primaryLabel",
                            outputFilePath = exportedPrimary.localFilePath,
                            publicUriString = exportedPrimary.publicUriString,
                            fileSizeBytes = exportedPrimary.fileSizeBytes,
                            codecSummary = "$primaryLabel • WAV",
                            updatedAt = System.currentTimeMillis() + 1L,
                            errorMessage = null
                        )
                    )
                } else {
                    val finished = (dao.getById(itemId) ?: currentItem).copy(
                        title = primaryTitle,
                        modeName = DownloadMode.AUDIO_ONLY.name,
                        audioContainerName = AudioContainer.WAV.name,
                        statusName = DownloadStatus.COMPLETED.name,
                        progressPercent = 100f,
                        etaSeconds = 0L,
                        statusLine = "Saved • $primaryLabel",
                        outputFilePath = exportedPrimary.localFilePath,
                        publicUriString = exportedPrimary.publicUriString,
                        fileSizeBytes = exportedPrimary.fileSizeBytes,
                        codecSummary = "$primaryLabel • WAV",
                        updatedAt = System.currentTimeMillis(),
                        errorMessage = null
                    )
                    dao.update(finished)
                }

                if (produceBalancedExtra) {
                    splitResult.balancedMixFile?.let { balFile ->
                        val balTitle = "${currentItem.title} (Balance Mix)"
                        val exportedBal = exporter.exportToDownloads(balFile, preferredTitle = balTitle)
                        dao.insert(
                            currentItem.copy(
                                id = 0L,
                                title = balTitle,
                                modeName = DownloadMode.AUDIO_ONLY.name,
                                audioContainerName = AudioContainer.WAV.name,
                                statusName = DownloadStatus.COMPLETED.name,
                                progressPercent = 100f,
                                etaSeconds = 0L,
                                statusLine = "Saved • Balance Mix",
                                outputFilePath = exportedBal.localFilePath,
                                publicUriString = exportedBal.publicUriString,
                                fileSizeBytes = exportedBal.fileSizeBytes,
                                codecSummary = "Balance Mix • WAV",
                                updatedAt = System.currentTimeMillis() + 2L,
                                errorMessage = null
                            )
                        )
                    }
                }

                splitResult.vocalFile?.let { vocalFile ->
                    val vocalTitle = "${currentItem.title} (Vocals)"
                    val exportedVocal = exporter.exportToDownloads(vocalFile, preferredTitle = vocalTitle)
                    dao.insert(
                        currentItem.copy(
                            id = 0L,
                            title = vocalTitle,
                            modeName = DownloadMode.AUDIO_ONLY.name,
                            audioContainerName = AudioContainer.WAV.name,
                            statusName = DownloadStatus.COMPLETED.name,
                            progressPercent = 100f,
                            etaSeconds = 0L,
                            statusLine = "Saved • Isolated Vocals",
                            outputFilePath = exportedVocal.localFilePath,
                            publicUriString = exportedVocal.publicUriString,
                            fileSizeBytes = exportedVocal.fileSizeBytes,
                            codecSummary = "Vocals Stem • WAV",
                            updatedAt = System.currentTimeMillis() + 3L,
                            errorMessage = null
                        )
                    )
                }
            } else {
                val exportingStatus = "Saving to Downloads/PrismFlow…"
                _liveProgressOverlay.value = _liveProgressOverlay.value + (
                    itemId to LiveProgressSnapshot(100f, 0L, exportingStatus, currentItem.title, isIndeterminate = true)
                    )
                dao.updateStatus(itemId, DownloadStatus.REMUXING.name, exportingStatus)
                updateForegroundServiceState(activeJobs.size, memoryMonitor.telemetry.value.pressureLevel, force = true)

                val exported = exporter.exportToDownloads(outputFile, preferredTitle = currentItem.title)

                val finished = (dao.getById(itemId) ?: currentItem).copy(
                    statusName = DownloadStatus.COMPLETED.name,
                    progressPercent = 100f,
                    etaSeconds = 0L,
                    statusLine = "Saved • ${outputFile.extension.uppercase()}",
                    outputFilePath = exported.localFilePath,
                    publicUriString = exported.publicUriString,
                    fileSizeBytes = exported.fileSizeBytes,
                    codecSummary = "${currentItem.displayCodecLabel} • ${outputFile.extension.uppercase()}",
                    updatedAt = System.currentTimeMillis(),
                    errorMessage = null
                )
                dao.update(finished)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Log.e(TAG, "Download error for $itemId", t)
            val latest = dao.getById(itemId)
            if (latest != null && latest.status != DownloadStatus.PAUSED && latest.status != DownloadStatus.CANCELLED) {
                dao.updateStatus(
                    id = itemId,
                    statusName = DownloadStatus.FAILED.name,
                    statusLine = "Failed",
                    errorMessage = t.message?.take(220) ?: "Unknown download error"
                )
            }
        } finally {
            processIds.remove(itemId)
            activeJobs.remove(itemId)
            removeOverlay(itemId)
            memoryMonitor.updateActiveWorkload(
                downloadWorkers = activeJobs.size,
                renderWorkers = _liveProgressOverlay.value.values.count { it.isIndeterminate }
            )
            runCatching { stagingDir.deleteRecursively() }
            schedulePendingDownloads()
        }
    }

    private fun removeOverlay(id: Long) {
        _liveProgressOverlay.value = _liveProgressOverlay.value - id
    }

    private fun deriveFallbackTitle(url: String, platform: SourcePlatform): String {
        val clean = url.substringAfter("://").substringBefore("?").trimEnd('/')
        val slug = clean.substringAfterLast('/', "").take(36)
        return if (slug.isNotBlank()) "${platform.displayName} • $slug" else "${platform.displayName} Media"
    }

    private fun startForegroundService() {
        runCatching {
            val intent = Intent(context, DownloadForegroundService::class.java).apply {
                action = DownloadForegroundService.ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    private fun updateForegroundServiceState(
        activeCount: Int,
        pressure: MemoryPressureLevel,
        force: Boolean = false
    ) {
        if (activeCount <= 0) return
        val now = System.currentTimeMillis()
        if (!force && now - lastNotifUpdateMs < 550L) return
        lastNotifUpdateMs = now

        val snapshots = _liveProgressOverlay.value.values.toList()
        val leadSnapshot = snapshots.firstOrNull { !it.isIndeterminate } ?: snapshots.firstOrNull()
        val avgProgress = if (snapshots.isNotEmpty() && snapshots.any { !it.isIndeterminate }) {
            snapshots.filter { !it.isIndeterminate }.map { it.progress }.average().toInt().coerceIn(0, 100)
        } else {
            -1
        }
        val title = leadSnapshot?.title.orEmpty()
        val statusText = leadSnapshot?.statusLine.orEmpty()

        runCatching {
            val intent = Intent(context, DownloadForegroundService::class.java).apply {
                action = DownloadForegroundService.ACTION_UPDATE
                putExtra(DownloadForegroundService.EXTRA_ACTIVE_COUNT, activeCount)
                putExtra(DownloadForegroundService.EXTRA_PRESSURE, pressure.label)
                putExtra(DownloadForegroundService.EXTRA_TITLE, title)
                putExtra(DownloadForegroundService.EXTRA_STATUS_TEXT, statusText)
                putExtra(DownloadForegroundService.EXTRA_PROGRESS, avgProgress)
            }
            context.startService(intent)
        }
    }

    private fun stopForegroundServiceIfIdle() {
        runCatching {
            val intent = Intent(context, DownloadForegroundService::class.java).apply {
                action = DownloadForegroundService.ACTION_STOP
            }
            context.startService(intent)
        }
    }

    companion object {
        private const val TAG = "DownloadQueueManager"
    }
}
