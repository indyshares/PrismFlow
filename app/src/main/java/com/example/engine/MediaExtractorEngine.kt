package com.example.engine

import android.content.Context
import android.util.Log
import com.example.data.db.DownloadEntity
import com.example.data.model.AnalyzedMedia
import com.example.data.model.AudioCodecPref
import com.example.data.model.AudioContainer
import com.example.data.model.DownloadMode
import com.example.data.model.DownloadRequestSpec
import com.example.data.model.EngineInitState
import com.example.data.model.FormatOption
import com.example.data.model.SourcePlatform
import com.example.data.model.VideoCodecPref
import com.example.data.model.VideoContainer
import com.yausername.aria2c.Aria2c
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import com.yausername.youtubedl_android.mapper.VideoFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

class MediaExtractorEngine(private val context: Context) {
    private val initMutex = Mutex()

    private val _initState = MutableStateFlow<EngineInitState>(EngineInitState.Uninitialized)
    val initState: StateFlow<EngineInitState> = _initState.asStateFlow()

    @Volatile
    var isAria2cAvailable: Boolean = false
        private set

    @Volatile
    var isFfmpegAvailable: Boolean = false
        private set

    suspend fun ensureInitialized(): Boolean = initMutex.withLock {
        if (_initState.value is EngineInitState.Ready) return true
        _initState.value = EngineInitState.Initializing
        return withContext(Dispatchers.IO) {
            try {
                YoutubeDL.getInstance().init(context)
                runCatching {
                    val status = YoutubeDL.getInstance().updateYoutubeDL(
                        context,
                        YoutubeDL.UpdateChannel._STABLE
                    )
                    Log.i(TAG, "yt-dlp update check: $status (version=${YoutubeDL.getInstance().version(context)})")
                }.onFailure {
                    Log.w(TAG, "yt-dlp update check skipped: ${it.message}")
                }
                isFfmpegAvailable = runCatching {
                    FFmpeg.getInstance().init(context)
                    true
                }.getOrElse {
                    Log.w(TAG, "FFmpeg init warning: ${it.message}")
                    false
                }
                isAria2cAvailable = runCatching {
                    Aria2c.getInstance().init(context)
                    true
                }.getOrElse {
                    Log.w(TAG, "Aria2c init warning: ${it.message}")
                    false
                }
                _initState.value = EngineInitState.Ready
                true
            } catch (t: Throwable) {
                Log.e(TAG, "Engine init failed", t)
                _initState.value = EngineInitState.Error(t.message ?: "Engine initialization failed")
                false
            }
        }
    }

    fun getEngineVersion(): String {
        return runCatching { YoutubeDL.getInstance().version(context) ?: "yt-dlp bundled" }
            .getOrDefault("yt-dlp bundled")
    }

    suspend fun analyzeUrl(rawUrl: String): Result<AnalyzedMedia> = withContext(Dispatchers.IO) {
        val ready = ensureInitialized()
        if (!ready) {
            val msg = (_initState.value as? EngineInitState.Error)?.message ?: "Engine unavailable"
            return@withContext Result.failure(IllegalStateException(msg))
        }

        val cleanUrl = rawUrl.trim()
        if (cleanUrl.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Empty URL"))
        }

        runCatching {
            val request = YoutubeDLRequest(cleanUrl).apply {
                if (SourcePlatform.isPlaylistUrl(cleanUrl)) {
                    addOption("--playlist-items", "1")
                } else {
                    addOption("--no-playlist")
                }
                addOption("--socket-timeout", "18")
                addOption("--no-warnings")
            }
            val info = YoutubeDL.getInstance().getInfo(request)
            val platform = SourcePlatform.detect(cleanUrl)

            val parsedFormats = (info.formats ?: emptyList())
                .mapNotNull { fmt -> mapVideoFormat(fmt) }
                .sortedWith(
                    compareByDescending<FormatOption> { !it.isAudioOnly }
                        .thenByDescending { it.height }
                        .thenByDescending { it.tbrKbps }
                )

            val durationSec = info.duration.toLong().coerceAtLeast(0L)
            val isLive = platform == SourcePlatform.YOUTUBE_LIVE ||
                parsedFormats.any { it.formatNote.contains("live", ignoreCase = true) }

            AnalyzedMedia(
                url = cleanUrl,
                title = info.title?.takeIf { it.isNotBlank() } ?: "Untitled Media",
                uploader = info.uploader?.takeIf { it.isNotBlank() } ?: platform.displayName,
                durationSec = durationSec,
                thumbnailUrl = info.thumbnail?.takeIf { it.isNotBlank() },
                isLive = isLive,
                platform = platform,
                formats = parsedFormats
            )
        }
    }

    suspend fun extractPlaylistSpecs(
        rawUrl: String,
        templateSpec: DownloadRequestSpec,
        maxItems: Int
    ): Result<List<DownloadRequestSpec>> = withContext(Dispatchers.IO) {
        val ready = ensureInitialized()
        if (!ready) {
            val msg = (_initState.value as? EngineInitState.Error)?.message ?: "Engine unavailable"
            return@withContext Result.failure(IllegalStateException(msg))
        }

        val cleanUrl = rawUrl.trim()
        if (cleanUrl.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Empty playlist URL"))
        }

        val cappedLimit = maxItems.coerceIn(1, 100)
        runCatching {
            val request = YoutubeDLRequest(cleanUrl).apply {
                addOption("--flat-playlist")
                addOption("--dump-single-json")
                addOption("--no-warnings")
                addOption("--ignore-errors")
                addOption("--socket-timeout", "20")
                addOption("--playlist-end", cappedLimit.toString())
            }
            val response = YoutubeDL.getInstance().execute(request)
            val rawOut = response.out.trim()
            val jsonStart = rawOut.indexOf('{')
            if (jsonStart < 0) {
                return@runCatching emptyList<DownloadRequestSpec>()
            }
            val root = org.json.JSONObject(rawOut.substring(jsonStart))
            val playlistUploader = root.optString("uploader").takeIf { it.isNotBlank() }
                ?: root.optString("channel").takeIf { it.isNotBlank() }

            val entries = root.optJSONArray("entries")
            val specs = mutableListOf<DownloadRequestSpec>()
            if (entries != null) {
                for (i in 0 until entries.length()) {
                    if (specs.size >= cappedLimit) break
                    val entry = entries.optJSONObject(i) ?: continue
                    val rawTitle = entry.optString("title").trim()
                    if (rawTitle.equals("[Private video]", ignoreCase = true) ||
                        rawTitle.equals("[Deleted video]", ignoreCase = true)
                    ) {
                        continue
                    }

                    val webpageUrl = entry.optString("webpage_url").trim()
                    val directUrl = entry.optString("url").trim()
                    val entryId = entry.optString("id").trim()
                    val ieKey = entry.optString("ie_key").trim().lowercase()

                    val resolvedUrl = when {
                        webpageUrl.startsWith("http://", ignoreCase = true) ||
                            webpageUrl.startsWith("https://", ignoreCase = true) -> webpageUrl
                        directUrl.startsWith("http://", ignoreCase = true) ||
                            directUrl.startsWith("https://", ignoreCase = true) -> directUrl
                        entryId.isNotBlank() && (ieKey.contains("youtube") ||
                            cleanUrl.contains("youtube.com", ignoreCase = true) ||
                            cleanUrl.contains("youtu.be", ignoreCase = true)) -> {
                            "https://www.youtube.com/watch?v=$entryId"
                        }
                        else -> ""
                    }
                    if (resolvedUrl.isBlank()) continue

                    val entryUploader = entry.optString("uploader").takeIf { it.isNotBlank() }
                        ?: entry.optString("channel").takeIf { it.isNotBlank() }
                        ?: playlistUploader
                    val durationSec = entry.optDouble("duration", 0.0)
                        .takeIf { !it.isNaN() && it > 0.0 }
                        ?.toLong()
                        ?: 0L
                    val thumbUrl = entry.optString("thumbnail").takeIf { it.isNotBlank() }
                        ?: entry.optJSONArray("thumbnails")?.let { arr ->
                            if (arr.length() > 0) {
                                arr.optJSONObject(arr.length() - 1)?.optString("url")?.takeIf { it.isNotBlank() }
                            } else {
                                null
                            }
                        }

                    specs += templateSpec.copy(
                        url = resolvedUrl,
                        title = rawTitle.takeIf { it.isNotBlank() },
                        uploader = entryUploader,
                        thumbnailUrl = thumbUrl,
                        durationSec = durationSec,
                        isLiveStream = templateSpec.isLiveStream ||
                            SourcePlatform.detect(resolvedUrl) == SourcePlatform.YOUTUBE_LIVE
                    )
                }
            }

            if (specs.isEmpty()) {
                val singleUrl = root.optString("webpage_url").trim()
                if (singleUrl.startsWith("http://", ignoreCase = true) ||
                    singleUrl.startsWith("https://", ignoreCase = true)
                ) {
                    specs += templateSpec.copy(
                        url = singleUrl,
                        title = root.optString("title").takeIf { it.isNotBlank() },
                        uploader = playlistUploader,
                        thumbnailUrl = root.optString("thumbnail").takeIf { it.isNotBlank() },
                        durationSec = root.optDouble("duration", 0.0)
                            .takeIf { !it.isNaN() && it > 0.0 }?.toLong() ?: 0L
                    )
                }
            }
            specs
        }
    }

    fun buildDownloadRequest(
        entity: DownloadEntity,
        stagingDir: File,
        isMemoryConstrained: Boolean
    ): YoutubeDLRequest {
        val request = YoutubeDLRequest(entity.url)
        request.addOption("--no-playlist")
        request.addOption("--newline")
        request.addOption("--no-mtime")
        request.addOption("--socket-timeout", "20")
        request.addOption("--retries", "5")
        request.addOption("--fragment-retries", "5")
        request.addOption("--concurrent-fragments", if (isMemoryConstrained) "1" else "2")

        // Stage safely with ID while writing UTF-8 info JSON so Thai & Unicode titles export cleanly
        request.addOption("--write-info-json")
        request.addOption("-o", "${stagingDir.absolutePath}/stage_%(id)s.%(ext)s")

        val customId = entity.customFormatId
        if (!customId.isNullOrBlank()) {
            val selected = if (entity.mode == DownloadMode.VIDEO_AUDIO && !customId.contains("+")) {
                "$customId+bestaudio/$customId/best"
            } else {
                customId
            }
            request.addOption("-f", selected)
        } else {
            when (entity.mode) {
                DownloadMode.AUDIO_ONLY -> configureAudioOnly(request, entity)
                DownloadMode.VIDEO_ONLY -> configureVideoOnly(request, entity)
                DownloadMode.VIDEO_AUDIO -> configureVideoAudio(request, entity)
            }
        }

        if (entity.isLiveStream) {
            request.addOption("--hls-use-mpegts")
            request.addOption("--live-from-start")
        } else if (entity.useAria2c && isAria2cAvailable && entity.mode != DownloadMode.AUDIO_ONLY) {
            request.addOption("--downloader", "aria2c")
            request.addOption("--downloader-args", "aria2c:-x 6 -s 6 -k 1M")
        }

        if (isFfmpegAvailable) {
            request.addOption("--add-metadata")
        }

        return request
    }

    private fun configureAudioOnly(request: YoutubeDLRequest, entity: DownloadEntity) {
        request.addOption("-x")
        val targetAudioFormat = when {
            entity.audioContainer != AudioContainer.AUTO -> entity.audioContainer.ext
            entity.audioCodec.audioFormatArg != null -> entity.audioCodec.audioFormatArg!!
            else -> "best"
        }
        request.addOption("--audio-format", targetAudioFormat)
        request.addOption("--audio-quality", "0")

        val sortKeys = buildList {
            entity.audioCodec.ytDlpSortKey?.let { add(it) }
            add("abr")
        }
        if (sortKeys.isNotEmpty()) {
            request.addOption("-S", sortKeys.joinToString(","))
        }
    }

    private fun configureVideoOnly(request: YoutubeDLRequest, entity: DownloadEntity) {
        val maxH = entity.resolution.maxHeight
        val formatExpr = if (maxH != null) {
            "bestvideo[height<=$maxH]/bestvideo"
        } else {
            "bestvideo"
        }
        request.addOption("-f", formatExpr)
        applyVideoSortAndContainer(request, entity)
    }

    private fun configureVideoAudio(request: YoutubeDLRequest, entity: DownloadEntity) {
        val maxH = entity.resolution.maxHeight
        val formatExpr = if (maxH != null) {
            "bestvideo[height<=$maxH]+bestaudio/best[height<=$maxH]/best"
        } else {
            "bestvideo+bestaudio/best"
        }
        request.addOption("-f", formatExpr)
        applyVideoSortAndContainer(request, entity)
    }

    private fun applyVideoSortAndContainer(request: YoutubeDLRequest, entity: DownloadEntity) {
        val sortKeys = buildList {
            entity.resolution.maxHeight?.let { add("res:$it") }
            entity.videoCodec.ytDlpSortKey?.let { add(it) }
            entity.audioCodec.ytDlpSortKey?.let { add(it) }
            if (entity.videoContainer != VideoContainer.AUTO) {
                add("ext:${entity.videoContainer.ext}")
            }
        }
        if (sortKeys.isNotEmpty()) {
            request.addOption("-S", sortKeys.joinToString(","))
        }

        if (entity.videoContainer != VideoContainer.AUTO && isFfmpegAvailable) {
            request.addOption("--merge-output-format", entity.videoContainer.ext)
        }

        if (isFfmpegAvailable && entity.videoContainer != VideoContainer.AUTO) {
            request.addOption("--remux-video", entity.videoContainer.ext)
        }
    }

    private fun mapVideoFormat(fmt: VideoFormat): FormatOption? {
        val id = fmt.formatId?.takeIf { it.isNotBlank() } ?: return null
        val vcodec = fmt.vcodec ?: "none"
        val acodec = fmt.acodec ?: "none"
        val height = fmt.height.coerceAtLeast(0)
        val width = fmt.width.coerceAtLeast(0)
        val size = when {
            fmt.fileSize > 0L -> fmt.fileSize
            fmt.fileSizeApproximate > 0L -> fmt.fileSizeApproximate
            else -> 0L
        }
        val resLabel = when {
            height > 0 -> "${height}p"
            width > 0 -> "${width}w"
            vcodec == "none" -> "Audio"
            else -> fmt.formatNote ?: "Stream"
        }
        return FormatOption(
            formatId = id,
            ext = fmt.ext ?: "mp4",
            vcodec = vcodec,
            acodec = acodec,
            resolutionLabel = resLabel,
            height = height,
            fps = fmt.fps.coerceAtLeast(0),
            tbrKbps = fmt.tbr.toDouble().coerceAtLeast(0.0),
            fileSizeBytes = size,
            formatNote = fmt.formatNote ?: ""
        )
    }

    companion object {
        private const val TAG = "MediaExtractorEngine"
    }
}
