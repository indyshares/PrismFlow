package com.example.engine

import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.data.db.DownloadDao
import com.example.data.db.DownloadEntity
import com.example.data.model.DownloadRequestSpec
import com.example.data.model.DownloadStatus
import com.example.data.model.EnqueueResult
import com.example.data.model.MemoryPressureLevel
import com.example.data.model.SourcePlatform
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

    data class LiveProgressSnapshot(
        val progress: Float,
        val etaSeconds: Long,
        val statusLine: String
    )

    init {
        scope.launch {
            dao.recoverInterruptedDownloads()
            settingsRepo.settingsFlow.collect { settings ->
                latestSettings = settings
                memoryMonitor.updatePolicy(settings.maxConcurrentDownloads, settings.memoryGuardEnabled)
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
        if (entity?.outputFilePath != null && entity.status == DownloadStatus.COMPLETED) {
            runCatching { File(entity.outputFilePath).delete() }
        }
        dao.deleteById(id)
        schedulePendingDownloads()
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
                    updateForegroundServiceState(activeJobs.size, telemetry.pressureLevel)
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
            dao.updateStatus(itemId, DownloadStatus.ANALYZING.name, "Initializing open-source engine…")
            val initialized = extractorEngine.ensureInitialized()
            if (!initialized) {
                throw IllegalStateException("Could not initialize yt-dlp/FFmpeg engine")
            }

            // Enrich title/thumbnail/duration if item was quick-added from URL
            var currentItem = dao.getById(itemId) ?: initialItem
            if (currentItem.thumbnailUrl.isNullOrBlank()) {
                dao.updateStatus(itemId, DownloadStatus.ANALYZING.name, "Fetching stream metadata…")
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

            val isConstrained = memoryMonitor.telemetry.value.pressureLevel != MemoryPressureLevel.OPTIMAL
            val request = extractorEngine.buildDownloadRequest(currentItem, stagingDir, isConstrained)
            val processId = "flux_proc_${itemId}_${System.currentTimeMillis()}"
            processIds[itemId] = processId

            dao.updateStatus(itemId, DownloadStatus.DOWNLOADING.name, "Connecting to ${currentItem.platform.displayName}…")

            var lastDbWriteTime = 0L
            YoutubeDL.getInstance().execute(request, processId) { progress, etaInSeconds, line ->
                val clamped = progress.coerceIn(0f, 100f)
                val cleanLine = line.trim().take(90)
                val isMuxing = cleanLine.contains("ffmpeg", ignoreCase = true) ||
                    cleanLine.contains("Merger", ignoreCase = true) ||
                    cleanLine.contains("ExtractAudio", ignoreCase = true)

                val displayLine = when {
                    isMuxing -> "FFmpeg processing codecs…"
                    cleanLine.isNotBlank() -> cleanLine
                    else -> "Downloading ${clamped.toInt()}%"
                }

                _liveProgressOverlay.value = _liveProgressOverlay.value + (
                    itemId to LiveProgressSnapshot(clamped, etaInSeconds, displayLine)
                    )

                val now = System.currentTimeMillis()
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

            val outputFile = stagingDir.listFiles()
                ?.filter { it.isFile && it.length() > 0L && !it.name.endsWith(".part") && !it.name.endsWith(".ytdl") }
                ?.maxByOrNull { it.lastModified() }
                ?: throw IllegalStateException("Download completed but output file was empty")

            dao.updateStatus(itemId, DownloadStatus.REMUXING.name, "Exporting to Downloads/PrismFlow…")
            val exported = exporter.exportToDownloads(outputFile)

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

    private fun updateForegroundServiceState(activeCount: Int, pressure: MemoryPressureLevel) {
        if (activeCount <= 0) return
        runCatching {
            val intent = Intent(context, DownloadForegroundService::class.java).apply {
                action = DownloadForegroundService.ACTION_UPDATE
                putExtra(DownloadForegroundService.EXTRA_ACTIVE_COUNT, activeCount)
                putExtra(DownloadForegroundService.EXTRA_PRESSURE, pressure.label)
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
