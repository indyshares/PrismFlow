package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Log
import com.example.data.model.sanitizeMediaFileName
import com.yausername.ffmpeg.FFmpeg
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class EditorVideoFilter(val label: String, val ffmpegVf: String?) {
    NONE("Original", null),
    VIVID("Vivid", "eq=saturation=1.45:contrast=1.12:brightness=0.02"),
    WARM("Warm", "colorbalance=rs=0.14:gs=0.04:bs=-0.12,eq=saturation=1.15"),
    COOL("Cool", "colorbalance=rs=-0.10:gs=0.02:bs=0.16,eq=contrast=1.06"),
    BW("Noir B&W", "hue=s=0,eq=contrast=1.22"),
    VINTAGE("Vintage", "colorchannelmixer=.393:.769:.189:0:.349:.686:.168:0:.272:.534:.131,eq=contrast=0.95"),
    CINEMA("Cinema", "eq=contrast=1.18:saturation=1.18:gamma=0.94")
}

enum class EditorAspectRatio(val label: String, val ratioValue: Float?, val w: Int, val h: Int) {
    ORIGINAL("Original", null, 0, 0),
    RATIO_9_16("9:16", 9f / 16f, 1080, 1920),
    RATIO_16_9("16:9", 16f / 9f, 1920, 1080),
    RATIO_1_1("1:1", 1f, 1080, 1080),
    RATIO_4_5("4:5", 4f / 5f, 1080, 1350)
}

enum class EditorOutputFormat(val label: String, val ext: String, val isAudioOnly: Boolean) {
    AUTO_SOURCE("Auto", "auto", false),
    MP4_H264("MP4 Video", "mp4", false),
    MP3_320("MP3 Audio", "mp3", true),
    M4A_AAC("M4A AAC", "m4a", true),
    WAV_PCM("WAV Lossless", "wav", true)
}

data class TimelineClip(
    val id: String,
    val sourcePathOrUri: String,
    val title: String,
    val isVideo: Boolean,
    val totalSourceDurationMs: Long,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = totalSourceDurationMs,
    val speed: Float = 1.0f,
    val volume: Float = 1.0f,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val filter: EditorVideoFilter = EditorVideoFilter.NONE,
    val rotationDeg: Int = 0,
    val thumbnailUrl: String? = null
) {
    val trimmedSourceDurationMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(250L)

    val effectiveDurationMs: Long
        get() = (trimmedSourceDurationMs.toDouble() / speed.coerceIn(0.25f, 4.0f).toDouble())
            .toLong()
            .coerceAtLeast(150L)
}

data class AudioLayer(
    val id: String,
    val sourcePathOrUri: String,
    val title: String,
    val totalSourceDurationMs: Long,
    val timelineStartMs: Long = 0L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = totalSourceDurationMs,
    val speed: Float = 1.0f,
    val volume: Float = 0.85f,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val isMuted: Boolean = false
) {
    val trimmedSourceDurationMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(250L)

    val effectiveDurationMs: Long
        get() = (trimmedSourceDurationMs.toDouble() / speed.coerceIn(0.25f, 4.0f).toDouble())
            .toLong()
            .coerceAtLeast(150L)

    val timelineEndMs: Long
        get() = timelineStartMs + effectiveDurationMs
}

data class TextLayer(
    val id: String,
    val text: String,
    val timelineStartMs: Long = 0L,
    val timelineEndMs: Long = 3500L,
    val normX: Float = 0.5f,
    val normY: Float = 0.78f,
    val fontScale: Float = 1.0f,
    val colorArgb: Int = 0xFFFFFFFF.toInt(),
    val bgColorArgb: Int = 0x99000000.toInt(),
    val bold: Boolean = true
) {
    val durationMs: Long
        get() = (timelineEndMs - timelineStartMs).coerceAtLeast(300L)
}

data class TimelinePlaybackSlice(
    val clipIndex: Int,
    val clip: TimelineClip,
    val clipTimelineStartMs: Long,
    val clipTimelineEndMs: Long,
    val sourcePositionMs: Long
)

data class CutterSegment(
    val id: String,
    val index: Int,
    val title: String,
    val startMs: Long,
    val endMs: Long,
    val extractAudioOnly: Boolean = false,
    val hasCustomTitle: Boolean = false
) {
    val durationMs: Long
        get() = (endMs - startMs).coerceAtLeast(0L)
}

data class CutterBatchFileResult(
    val segment: CutterSegment,
    val outputFile: File,
    val effectiveTitle: String = segment.title
)

/**
 * Open-Source PrismCut Multi-Track Timeline Editor & Prism Batch Cutter Engine.
 * Supports sequential video/audio clips, layered BGM/SFX audio tracks, draggable canvas text overlays,
 * FFmpeg complex filtering, and AOSP MediaExtractor/MediaMuxer/PCM fallback.
 */
object MediaEditorEngine {
    private const val TAG = "MediaEditorEngine"

    fun totalTimelineDurationMs(
        clips: List<TimelineClip>,
        audioLayers: List<AudioLayer> = emptyList(),
        textLayers: List<TextLayer> = emptyList()
    ): Long {
        val clipsTotal = clips.sumOf { it.effectiveDurationMs }
        val audioMax = audioLayers.maxOfOrNull { it.timelineEndMs } ?: 0L
        val textMax = textLayers.maxOfOrNull { it.timelineEndMs } ?: 0L
        return maxOf(clipsTotal, audioMax, textMax, 1000L)
    }

    fun resolveTimelinePlaybackSlice(
        clips: List<TimelineClip>,
        timelinePosMs: Long
    ): TimelinePlaybackSlice? {
        if (clips.isEmpty()) return null
        val clampedPos = timelinePosMs.coerceAtLeast(0L)
        var acc = 0L
        for (idx in clips.indices) {
            val clip = clips[idx]
            val dur = clip.effectiveDurationMs
            val end = acc + dur
            if (clampedPos < end || idx == clips.lastIndex) {
                val effOffset = (clampedPos - acc).coerceIn(0L, dur)
                val sourceDelta = (effOffset.toDouble() * clip.speed.coerceIn(0.25f, 4.0f).toDouble()).toLong()
                val sourcePos = (clip.trimStartMs + sourceDelta).coerceIn(clip.trimStartMs, clip.trimEndMs)
                return TimelinePlaybackSlice(
                    clipIndex = idx,
                    clip = clip,
                    clipTimelineStartMs = acc,
                    clipTimelineEndMs = end,
                    sourcePositionMs = sourcePos
                )
            }
            acc = end
        }
        return null
    }

    fun moveTimelineClip(
        clips: List<TimelineClip>,
        clipId: String,
        delta: Int
    ): List<TimelineClip> {
        val idx = clips.indexOfFirst { it.id == clipId }
        if (idx < 0) return clips
        val target = (idx + delta).coerceIn(0, clips.lastIndex)
        if (target == idx) return clips
        return clips.toMutableList().apply {
            val item = removeAt(idx)
            add(target, item)
        }
    }

    fun moveAudioLayerStart(
        layers: List<AudioLayer>,
        layerId: String,
        newTimelineStartMs: Long,
        maxTimelineMs: Long? = null
    ): List<AudioLayer> {
        val upper = (maxTimelineMs ?: Long.MAX_VALUE).coerceAtLeast(0L)
        val clamped = newTimelineStartMs.coerceIn(0L, upper)
        return layers.map { layer ->
            if (layer.id == layerId) layer.copy(timelineStartMs = clamped) else layer
        }
    }

    fun moveAudioLayerOrder(
        layers: List<AudioLayer>,
        layerId: String,
        delta: Int
    ): List<AudioLayer> {
        val idx = layers.indexOfFirst { it.id == layerId }
        if (idx < 0) return layers
        val target = (idx + delta).coerceIn(0, layers.lastIndex)
        if (target == idx) return layers
        return layers.toMutableList().apply {
            val item = removeAt(idx)
            add(target, item)
        }
    }

    fun splitAudioLayer(
        layers: List<AudioLayer>,
        layerId: String,
        splitTimelineMs: Long
    ): List<AudioLayer> {
        val idx = layers.indexOfFirst { it.id == layerId }
        if (idx < 0) return layers
        val target = layers[idx]
        val minEff = 250L
        if (target.effectiveDurationMs <= minEff * 2) return layers

        val offsetEff = (splitTimelineMs - target.timelineStartMs).coerceIn(
            minEff,
            target.effectiveDurationMs - minEff
        )
        val sourceDelta = (offsetEff.toDouble() * target.speed.coerceIn(0.25f, 4.0f)).toLong()
        val splitSourceMs = (target.trimStartMs + sourceDelta).coerceIn(
            target.trimStartMs + 200L,
            target.trimEndMs - 200L
        )
        if (splitSourceMs <= target.trimStartMs + 150L || splitSourceMs >= target.trimEndMs - 150L) {
            return layers
        }
        val part1 = target.copy(trimEndMs = splitSourceMs, fadeOutMs = 0L)
        val part2StartMs = target.timelineStartMs + part1.effectiveDurationMs
        val part2 = target.copy(
            id = "${target.id}_s_${System.nanoTime()}",
            timelineStartMs = part2StartMs,
            trimStartMs = splitSourceMs,
            fadeInMs = 0L
        )
        return layers.toMutableList().apply {
            set(idx, part1)
            add(idx + 1, part2)
        }
    }

    fun moveTextLayerWindow(
        layers: List<TextLayer>,
        layerId: String,
        newStartMs: Long,
        maxTimelineMs: Long
    ): List<TextLayer> {
        return layers.map { layer ->
            if (layer.id == layerId) {
                val dur = layer.durationMs
                val maxStart = (maxTimelineMs - 300L).coerceAtLeast(0L)
                val safeStart = newStartMs.coerceIn(0L, maxStart)
                val safeEnd = (safeStart + dur).coerceAtMost(maxTimelineMs.coerceAtLeast(safeStart + 300L))
                layer.copy(timelineStartMs = safeStart, timelineEndMs = safeEnd)
            } else layer
        }
    }

    fun moveTextLayerCanvasPosition(
        layers: List<TextLayer>,
        layerId: String,
        normX: Float,
        normY: Float
    ): List<TextLayer> {
        return layers.map { layer ->
            if (layer.id == layerId) {
                layer.copy(
                    normX = normX.coerceIn(0.08f, 0.92f),
                    normY = normY.coerceIn(0.10f, 0.90f)
                )
            } else layer
        }
    }

    fun splitTimelineClip(
        clips: List<TimelineClip>,
        clipId: String,
        splitOffsetInClipEffectiveMs: Long
    ): List<TimelineClip> {
        val idx = clips.indexOfFirst { it.id == clipId }
        if (idx < 0) return clips
        val target = clips[idx]
        val minEffectiveMs = 300L
        if (target.effectiveDurationMs <= minEffectiveMs * 2) return clips

        val clampedEff = splitOffsetInClipEffectiveMs.coerceIn(
            minEffectiveMs,
            target.effectiveDurationMs - minEffectiveMs
        )
        val sourceDeltaMs = (clampedEff.toDouble() * target.speed.coerceIn(0.25f, 4.0f)).toLong()
        val splitSourceMs = (target.trimStartMs + sourceDeltaMs).coerceIn(
            target.trimStartMs + 250L,
            target.trimEndMs - 250L
        )
        if (splitSourceMs <= target.trimStartMs + 200L || splitSourceMs >= target.trimEndMs - 200L) {
            return clips
        }

        val now = System.nanoTime()
        val firstPart = target.copy(
            trimEndMs = splitSourceMs,
            fadeOutMs = 0L
        )
        val secondPart = target.copy(
            id = "${target.id}_s_$now",
            trimStartMs = splitSourceMs,
            fadeInMs = 0L
        )

        return clips.toMutableList().apply {
            set(idx, firstPart)
            add(idx + 1, secondPart)
        }
    }

    fun parseBulkCutterNames(bulkText: String): List<String> =
        bulkText.split('\n', '\r')
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    fun applyBulkNamesToSegments(
        segments: List<CutterSegment>,
        bulkText: String
    ): List<CutterSegment> {
        val names = parseBulkCutterNames(bulkText)
        if (names.isEmpty()) return segments
        return segments.mapIndexed { idx, seg ->
            val entered = names.getOrNull(idx)
            if (entered != null) {
                seg.copy(title = entered, hasCustomTitle = true)
            } else {
                seg
            }
        }
    }

    fun resolveUniqueCutterOutputBaseName(
        desiredName: String,
        ext: String,
        usedKeys: MutableSet<String>,
        fallbackIndex: Int
    ): String {
        val cleanBase = sanitizeMediaFileName(desiredName, fallback = "Slice_$fallbackIndex")
        val normalizedExt = ext.trim().lowercase()
        var candidate = cleanBase
        var suffix = 2
        while (!usedKeys.add("${candidate.lowercase()}|$normalizedExt")) {
            candidate = "${cleanBase}_$suffix"
            suffix++
        }
        return candidate
    }

    fun buildEqualCutterSegments(
        baseTitle: String,
        totalDurationMs: Long,
        partsCount: Int,
        existingSegments: List<CutterSegment> = emptyList()
    ): List<CutterSegment> {
        val count = partsCount.coerceIn(1, 50)
        val dur = totalDurationMs.coerceAtLeast(1000L)
        val step = dur.toDouble() / count.toDouble()
        val cleanBase = sanitizeMediaFileName(baseTitle, fallback = "Track")
        return (0 until count).map { i ->
            val start = (i * step).toLong()
            val end = if (i == count - 1) dur else ((i + 1) * step).toLong()
            val prev = existingSegments.getOrNull(i)
            val useCustom = prev?.hasCustomTitle == true && prev.title.isNotBlank()
            CutterSegment(
                id = "seg_${i}_${start}_$end",
                index = i + 1,
                title = if (useCustom) prev!!.title else String.format(Locale.US, "%02d - %s (Part %d)", i + 1, cleanBase.take(40), i + 1),
                startMs = start,
                endMs = end.coerceAtLeast(start + 250L),
                extractAudioOnly = prev?.extractAudioOnly ?: false,
                hasCustomTitle = useCustom
            )
        }
    }

    fun buildSegmentsFromSplitPoints(
        baseTitle: String,
        totalDurationMs: Long,
        splitPointsMs: List<Long>,
        existingSegments: List<CutterSegment> = emptyList()
    ): List<CutterSegment> {
        val dur = totalDurationMs.coerceAtLeast(1000L)
        val cleanBase = sanitizeMediaFileName(baseTitle, fallback = "Track")
        val sortedBounds = buildList {
            add(0L)
            splitPointsMs
                .map { it.coerceIn(300L, dur - 300L) }
                .sorted()
                .distinct()
                .forEach { pt ->
                    if (pt - last() >= 300L && dur - pt >= 300L) {
                        add(pt)
                    }
                }
            add(dur)
        }

        val segments = mutableListOf<CutterSegment>()
        for (i in 0 until sortedBounds.size - 1) {
            val start = sortedBounds[i]
            val end = sortedBounds[i + 1]
            val prev = existingSegments.getOrNull(i)
            val useCustom = prev?.hasCustomTitle == true && prev.title.isNotBlank()
            segments += CutterSegment(
                id = "seg_${i}_${start}_$end",
                index = i + 1,
                title = if (useCustom) prev!!.title else String.format(Locale.US, "%02d - %s (Track %d)", i + 1, cleanBase.take(40), i + 1),
                startMs = start,
                endMs = end,
                extractAudioOnly = prev?.extractAudioOnly ?: false,
                hasCustomTitle = useCustom
            )
        }
        return segments
    }

    fun addSplitPointToSegments(
        existing: List<CutterSegment>,
        splitPointMs: Long,
        totalDurationMs: Long,
        baseTitle: String
    ): List<CutterSegment> {
        val dur = totalDurationMs.coerceAtLeast(1000L)
        val clamped = splitPointMs.coerceIn(300L, dur - 300L)
        if (existing.isEmpty()) {
            return buildSegmentsFromSplitPoints(baseTitle, dur, listOf(clamped))
        }
        val boundaries = existing.drop(1).map { it.startMs }.toMutableList()
        if (boundaries.any { abs(it - clamped) < 400L }) {
            return existing
        }
        boundaries.add(clamped)
        return buildSegmentsFromSplitPoints(baseTitle, dur, boundaries, existingSegments = existing)
    }

    suspend fun exportTimelineProject(
        context: Context,
        clips: List<TimelineClip>,
        aspectRatio: EditorAspectRatio,
        outputFormat: EditorOutputFormat,
        outputTitle: String,
        audioLayers: List<AudioLayer> = emptyList(),
        textLayers: List<TextLayer> = emptyList(),
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<File> = withContext(Dispatchers.IO) {
        var createdWorkDir: File? = null
        return@withContext runCatching {
            require(clips.isNotEmpty()) { "Timeline has no clips to export" }
            val workDir = File(context.cacheDir, "editor_export_${System.currentTimeMillis()}").apply {
                mkdirs()
            }
            createdWorkDir = workDir

            val hasAnyVideo = clips.any { it.isVideo }
            val resolvedExt = when (outputFormat) {
                EditorOutputFormat.AUTO_SOURCE -> if (hasAnyVideo) "mp4" else "m4a"
                EditorOutputFormat.MP4_H264 -> if (hasAnyVideo) "mp4" else "m4a"
                EditorOutputFormat.MP3_320 -> "mp3"
                EditorOutputFormat.M4A_AAC -> "m4a"
                EditorOutputFormat.WAV_PCM -> "wav"
            }
            val isAudioTarget = outputFormat.isAudioOnly || !hasAnyVideo
            val activeAudioLayers = audioLayers.filter { !it.isMuted }
            val activeTextLayers = if (!isAudioTarget) textLayers.filter { it.text.isNotBlank() } else emptyList()

            val ffmpeg = findFfmpegRuntime(context)
            val safeTitle = sanitizeMediaFileName(outputTitle, fallback = "PrismFlow Edit")
            val finalOut = File(workDir, "$safeTitle.$resolvedExt")

            onProgress(0.06f, "Preparing ${clips.size} clip(s)…")
            val localCacheMap = HashMap<String, File>()

            fun resolveInput(pathOrUri: String, prefix: String): File {
                return localCacheMap.getOrPut(pathOrUri) {
                    materializeToLocalFile(context, pathOrUri, workDir, prefix)
                }
            }

            if (ffmpeg != null) {
                val normalizeVideoDims: Pair<Int, Int>? = if (!isAudioTarget && (clips.size > 1 || clips.any { !it.isVideo })) {
                    if (aspectRatio != EditorAspectRatio.ORIGINAL && aspectRatio.w > 0 && aspectRatio.h > 0) {
                        aspectRatio.w to aspectRatio.h
                    } else {
                        val firstVideo = clips.firstOrNull { it.isVideo }
                        val dims = firstVideo?.let { probeVideoDimensions(resolveInput(it.sourcePathOrUri, "probe0").absolutePath) }
                        dims ?: (1280 to 720)
                    }
                } else null

                val renderedParts = mutableListOf<File>()
                val normalizeVideoForConcat = clips.size > 1 && !isAudioTarget

                clips.forEachIndexed { idx, clip ->
                    val stepStart = 0.10f + (idx.toFloat() / clips.size) * 0.45f
                    onProgress(stepStart, "Rendering clip ${idx + 1}/${clips.size}: ${clip.title}")
                    val localSrc = resolveInput(clip.sourcePathOrUri, "src_$idx")
                    val partFile = File(workDir, "part_$idx.$resolvedExt")
                    val hasVideoStream = if (isAudioTarget) false else hasMediaTrack(localSrc.absolutePath, "video/")
                    val hasAudioStream = hasMediaTrack(localSrc.absolutePath, "audio/")
                    val cmd = buildSingleClipFfmpegArgs(
                        ffmpegBin = ffmpeg.executablePath,
                        inputFile = localSrc,
                        outputFile = partFile,
                        clip = clip,
                        aspectRatio = aspectRatio,
                        targetExt = resolvedExt,
                        forceAudioOnly = isAudioTarget,
                        inputHasVideo = hasVideoStream,
                        inputHasAudio = hasAudioStream,
                        normalizeForConcat = normalizeVideoForConcat,
                        normalizedDims = normalizeVideoDims
                    )
                    val ok = runFfmpegProcess(cmd, ffmpeg.env)
                    if (ok && partFile.exists() && partFile.length() > 512L) {
                        renderedParts += partFile
                    } else {
                        val fallbackExt = if (isAudioTarget) "wav" else "mp4"
                        val fbFile = File(workDir, "part_fb_$idx.$fallbackExt")
                        val fbOk = renderClipWithAospFallback(context, clip, fbFile, isAudioTarget)
                        if (!fbOk || !fbFile.exists()) {
                            throw IllegalStateException("Failed rendering clip ${clip.title}")
                        }
                        renderedParts += fbFile
                    }
                }

                onProgress(0.58f, "Merging timeline sequence…")
                var currentStageFile: File? = null
                if (renderedParts.size == 1) {
                    currentStageFile = renderedParts.first()
                } else {
                    val mergedFile = File(workDir, "merged.$resolvedExt")
                    val listFile = File(workDir, "concat_list.txt")
                    listFile.writeText(
                        renderedParts.joinToString("\n") { f ->
                            "file '${f.absolutePath.replace("'", "'\\''")}'"
                        }
                    )
                    val concatArgs = if (isAudioTarget) {
                        listOf(
                            ffmpeg.executablePath,
                            "-y", "-f", "concat", "-safe", "0",
                            "-i", listFile.absolutePath,
                            "-c:a", ffmpegAudioCodecForExt(resolvedExt),
                            mergedFile.absolutePath
                        )
                    } else {
                        listOf(
                            ffmpeg.executablePath,
                            "-y", "-f", "concat", "-safe", "0",
                            "-i", listFile.absolutePath,
                            "-c", "copy",
                            mergedFile.absolutePath
                        )
                    }
                    val concatOk = runFfmpegProcess(concatArgs, ffmpeg.env)
                    if (concatOk && mergedFile.exists() && mergedFile.length() > 0L) {
                        currentStageFile = mergedFile
                    }
                }

                // Stage 2: Mix layered BGM / Sound-FX tracks if any active AudioLayers exist
                if (currentStageFile != null && activeAudioLayers.isNotEmpty()) {
                    onProgress(0.72f, "Mixing ${activeAudioLayers.size} audio layer(s)…")
                    val mixedOut = File(workDir, "mixed_audio.$resolvedExt")
                    val resolvedAudioInputs = activeAudioLayers.mapIndexed { idx, layer ->
                        layer to resolveInput(layer.sourcePathOrUri, "aud_layer_$idx")
                    }
                    val mixedOk = mixAudioLayersWithFfmpeg(
                        ffmpeg = ffmpeg,
                        baseMedia = currentStageFile,
                        audioInputs = resolvedAudioInputs,
                        outputFile = mixedOut,
                        targetExt = resolvedExt,
                        isAudioOnly = isAudioTarget,
                        baseHasAudio = hasMediaTrack(currentStageFile.absolutePath, "audio/")
                    )
                    if (mixedOk && mixedOut.exists() && mixedOut.length() > 0L) {
                        currentStageFile = mixedOut
                    }
                }

                // Stage 3: Burn-in draggable PNG text overlays if video export & TextLayers present
                if (currentStageFile != null && !isAudioTarget && activeTextLayers.isNotEmpty()) {
                    onProgress(0.86f, "Rendering ${activeTextLayers.size} text overlay(s)…")
                    val (vw, vh) = if (aspectRatio != EditorAspectRatio.ORIGINAL && aspectRatio.w > 0 && aspectRatio.h > 0) {
                        aspectRatio.w to aspectRatio.h
                    } else {
                        probeVideoDimensions(currentStageFile.absolutePath)
                    }
                    val placements = activeTextLayers.mapIndexedNotNull { idx, layer ->
                        val pngFile = File(workDir, "txt_$idx.png")
                        renderTextOverlayPng(layer, vw, vh, pngFile)
                    }
                    if (placements.isNotEmpty()) {
                        val textOut = File(workDir, "with_text.$resolvedExt")
                        val textOk = compositeTextOverlaysFfmpeg(
                            ffmpeg = ffmpeg,
                            inputVideo = currentStageFile,
                            placements = placements,
                            outputFile = textOut
                        )
                        if (textOk && textOut.exists() && textOut.length() > 0L) {
                            currentStageFile = textOut
                        }
                    }
                }

                if (currentStageFile != null && currentStageFile.exists() && currentStageFile.length() > 0L) {
                    val actualOut = if (currentStageFile.extension.equals(finalOut.extension, ignoreCase = true)) {
                        finalOut
                    } else {
                        File(workDir, "$safeTitle.${currentStageFile.extension}")
                    }
                    currentStageFile.copyTo(actualOut, overwrite = true)
                    onProgress(1.0f, "Export complete")
                    return@runCatching actualOut
                }
            }

            // Pure Android AOSP / OpenSourceAudioProcessor Fallback
            val fallbackExt = if (isAudioTarget) "wav" else "mp4"
            val fbOut = File(workDir, "$safeTitle.$fallbackExt")
            if (isAudioTarget) {
                val wavParts = clips.mapIndexed { idx, clip ->
                    onProgress(0.15f + idx * 0.45f / clips.size, "Slicing audio clip ${idx + 1}/${clips.size}…")
                    val partWav = File(workDir, "aosp_part_$idx.wav")
                    OpenSourceAudioProcessor.exportAudioRangeToWav(
                        context = context,
                        inputPathOrUri = clip.sourcePathOrUri,
                        destWav = partWav,
                        startMs = clip.trimStartMs,
                        endMs = clip.trimEndMs,
                        speed = clip.speed,
                        volume = clip.volume,
                        fadeInMs = clip.fadeInMs,
                        fadeOutMs = clip.fadeOutMs
                    ).getOrThrow()
                    partWav
                }
                val baseMerged = File(workDir, "aosp_base.wav")
                mergeWavFiles(wavParts, baseMerged)
                if (activeAudioLayers.isNotEmpty()) {
                    onProgress(0.75f, "Mixing ${activeAudioLayers.size} audio track(s)…")
                    mixWavWithAudioLayers(context, baseMerged, activeAudioLayers, fbOut, workDir)
                } else {
                    baseMerged.copyTo(fbOut, overwrite = true)
                }
                onProgress(1.0f, "Export complete")
                return@runCatching fbOut
            } else {
                onProgress(0.45f, "Processing with AOSP Media Engine…")
                val ok = renderClipWithAospFallback(context, clips.first(), fbOut, forceAudioOnly = false)
                require(ok && fbOut.exists() && fbOut.length() > 0L) {
                    "Unable to export video on this device"
                }
                onProgress(1.0f, "Export complete")
                return@runCatching fbOut
            }
        }.map { resultFile ->
            val stable = File(context.cacheDir, "prism_ready_${System.currentTimeMillis()}_${resultFile.name}")
            resultFile.copyTo(stable, overwrite = true)
            createdWorkDir?.deleteRecursively()
            stable
        }.onFailure {
            runCatching { createdWorkDir?.deleteRecursively() }
        }
    }

    private data class OverlayPlacement(
        val pngFile: File,
        val xPx: Int,
        val yPx: Int,
        val startSec: Double,
        val endSec: Double
    )

    private fun renderTextOverlayPng(
        layer: TextLayer,
        videoWidth: Int,
        videoHeight: Int,
        destPng: File
    ): OverlayPlacement? {
        val text = layer.text.trim()
        if (text.isEmpty()) return null
        val vw = videoWidth.coerceAtLeast(320)
        val vh = videoHeight.coerceAtLeast(240)
        val baseTextSize = (minOf(vw, vh) * 0.052f * layer.fontScale.coerceIn(0.6f, 2.2f))
            .coerceIn(20f, 128f)

        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = layer.colorArgb
            textSize = baseTextSize
            typeface = Typeface.create(Typeface.DEFAULT, if (layer.bold) Typeface.BOLD else Typeface.NORMAL)
        }

        val maxBoxWidth = (vw * 0.84f).toInt().coerceAtLeast(160)
        val lines = text.split('\n')
        val measuredWidth = lines.maxOf { paint.measureText(it) }.toInt().coerceIn(40, maxBoxWidth)
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, measuredWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setIncludePad(true)
            .build()

        val padH = (baseTextSize * 0.55f).toInt().coerceAtLeast(12)
        val padV = (baseTextSize * 0.34f).toInt().coerceAtLeast(8)
        val bmpW = (layout.width + padH * 2).coerceIn(32, vw)
        val bmpH = (layout.height + padV * 2).coerceIn(24, vh)

        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        if ((layer.bgColorArgb ushr 24) > 0) {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = layer.bgColorArgb
                style = Paint.Style.FILL
            }
            val radius = baseTextSize * 0.36f
            canvas.drawRoundRect(RectF(0f, 0f, bmpW.toFloat(), bmpH.toFloat()), radius, radius, bgPaint)
        }
        canvas.save()
        canvas.translate(padH.toFloat(), padV.toFloat())
        layout.draw(canvas)
        canvas.restore()

        FileOutputStream(destPng).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bitmap.recycle()

        val centerX = (layer.normX.coerceIn(0.05f, 0.95f) * vw).roundToInt()
        val centerY = (layer.normY.coerceIn(0.05f, 0.95f) * vh).roundToInt()
        val xPx = (centerX - bmpW / 2).coerceIn(0, (vw - bmpW).coerceAtLeast(0))
        val yPx = (centerY - bmpH / 2).coerceIn(0, (vh - bmpH).coerceAtLeast(0))

        return OverlayPlacement(
            pngFile = destPng,
            xPx = xPx,
            yPx = yPx,
            startSec = (layer.timelineStartMs / 1000.0).coerceAtLeast(0.0),
            endSec = (layer.timelineEndMs / 1000.0).coerceAtLeast((layer.timelineStartMs + 200L) / 1000.0)
        )
    }

    private fun compositeTextOverlaysFfmpeg(
        ffmpeg: FfmpegRuntime,
        inputVideo: File,
        placements: List<OverlayPlacement>,
        outputFile: File
    ): Boolean {
        val args = mutableListOf(ffmpeg.executablePath, "-y", "-i", inputVideo.absolutePath)
        placements.forEach { p ->
            args += listOf("-i", p.pngFile.absolutePath)
        }
        val filterChains = mutableListOf<String>()
        var lastLabel = "[0:v]"
        placements.forEachIndexed { idx, p ->
            val inPng = "[${idx + 1}:v]"
            val outLabel = if (idx == placements.lastIndex) "[vout]" else "[vtmp_$idx]"
            val startStr = String.format(Locale.US, "%.2f", p.startSec)
            val endStr = String.format(Locale.US, "%.2f", p.endSec)
            filterChains += "${lastLabel}${inPng}overlay=x=${p.xPx}:y=${p.yPx}:enable='between(t,$startStr,$endStr)'$outLabel"
            lastLabel = outLabel
        }
        args += listOf(
            "-filter_complex", filterChains.joinToString(";"),
            "-map", "[vout]",
            "-map", "0:a?",
            "-c:v", "libx264", "-preset", "veryfast", "-crf", "20", "-pix_fmt", "yuv420p",
            "-c:a", "copy",
            "-movflags", "+faststart",
            outputFile.absolutePath
        )
        return runFfmpegProcess(args, ffmpeg.env)
    }

    private fun mixAudioLayersWithFfmpeg(
        ffmpeg: FfmpegRuntime,
        baseMedia: File,
        audioInputs: List<Pair<AudioLayer, File>>,
        outputFile: File,
        targetExt: String,
        isAudioOnly: Boolean,
        baseHasAudio: Boolean
    ): Boolean {
        val args = mutableListOf(ffmpeg.executablePath, "-y", "-i", baseMedia.absolutePath)
        audioInputs.forEach { (_, file) ->
            args += listOf("-i", file.absolutePath)
        }
        val chains = mutableListOf<String>()
        val mixLabels = mutableListOf<String>()
        if (baseHasAudio) {
            chains += "[0:a]aformat=sample_rates=44100:channel_layouts=stereo[base_a]"
            mixLabels += "[base_a]"
        }
        audioInputs.forEachIndexed { idx, (layer, _) ->
            val inputIdx = idx + 1
            val startSec = String.format(Locale.US, "%.3f", layer.trimStartMs / 1000.0)
            val durSec = String.format(Locale.US, "%.3f", layer.trimmedSourceDurationMs / 1000.0)
            val filters = buildList {
                add("atrim=start=$startSec:duration=$durSec")
                add("asetpts=PTS-STARTPTS")
                add("aformat=sample_rates=44100:channel_layouts=stereo")
                if (abs(layer.speed - 1.0f) > 0.02f) add(buildAtempoFilterChain(layer.speed))
                if (abs(layer.volume - 1.0f) > 0.02f) add(String.format(Locale.US, "volume=%.2f", layer.volume.coerceIn(0f, 2f)))
                if (layer.fadeInMs > 50L) add(String.format(Locale.US, "afade=t=in:st=0:d=%.2f", layer.fadeInMs / 1000.0))
                if (layer.fadeOutMs > 50L) {
                    val effDurSec = layer.effectiveDurationMs / 1000.0
                    val fd = (layer.fadeOutMs / 1000.0).coerceAtMost(effDurSec * 0.45)
                    val fst = (effDurSec - fd).coerceAtLeast(0.0)
                    add(String.format(Locale.US, "afade=t=out:st=%.2f:d=%.2f", fst, fd))
                }
                if (layer.timelineStartMs > 0L) {
                    add("adelay=${layer.timelineStartMs}|${layer.timelineStartMs}")
                }
            }
            val label = "[al_$idx]"
            chains += "[$inputIdx:a]${filters.joinToString(",")}$label"
            mixLabels += label
        }

        if (mixLabels.size == 1) {
            chains += "${mixLabels.first()}acopy[aout]"
        } else {
            val durMode = if (isAudioOnly || !baseHasAudio) "longest" else "first"
            chains += "${mixLabels.joinToString("")}amix=inputs=${mixLabels.size}:duration=$durMode:normalize=0[aout]"
        }

        args += listOf("-filter_complex", chains.joinToString(";"))
        if (!isAudioOnly) {
            args += listOf("-map", "0:v?", "-c:v", "copy")
        } else {
            args += "-vn"
        }
        args += listOf("-map", "[aout]")
        when (targetExt) {
            "mp3" -> args += listOf("-c:a", "libmp3lame", "-b:a", "320k")
            "wav" -> args += listOf("-c:a", "pcm_s16le")
            else -> args += listOf("-c:a", "aac", "-b:a", "256k")
        }
        if (!isAudioOnly && targetExt == "mp4") {
            args += listOf("-movflags", "+faststart")
        }
        args += outputFile.absolutePath
        return runFfmpegProcess(args, ffmpeg.env)
    }

    /**
     * Pure-Kotlin PCM audio mixing helper: mixes [audioLayers] onto [baseWav] at each layer's
     * [AudioLayer.timelineStartMs] offset and writes normalized 16-bit 44.1kHz stereo WAV to [destWav].
     */
    suspend fun mixWavWithAudioLayers(
        context: Context,
        baseWav: File,
        audioLayers: List<AudioLayer>,
        destWav: File,
        workDir: File
    ) {
        val (baseL, baseR) = OpenSourceAudioProcessor.readWavStereoFramesStreaming(baseWav)
        val baseFrames = baseL.size
        if (baseFrames <= 0 && audioLayers.none { !it.isMuted }) {
            baseWav.copyTo(destWav, overwrite = true)
            return
        }

        val decodedLayers = mutableListOf<Triple<Int, FloatArray, FloatArray>>()
        var maxEndFrame = baseFrames
        audioLayers.filter { !it.isMuted }.forEachIndexed { idx, layer ->
            val layerWav = File(workDir, "mix_layer_$idx.wav")
            val decoded = OpenSourceAudioProcessor.exportAudioRangeToWav(
                context = context,
                inputPathOrUri = layer.sourcePathOrUri,
                destWav = layerWav,
                startMs = layer.trimStartMs,
                endMs = layer.trimEndMs,
                speed = layer.speed,
                volume = layer.volume,
                fadeInMs = layer.fadeInMs,
                fadeOutMs = layer.fadeOutMs
            )
            if (decoded.isSuccess && layerWav.exists()) {
                val (layerL, layerR) = OpenSourceAudioProcessor.readWavStereoFramesStreaming(layerWav)
                val startFrame = ((layer.timelineStartMs / 1000.0) * OpenSourceAudioProcessor.SAMPLE_RATE)
                    .roundToInt()
                    .coerceAtLeast(0)
                if (layerL.isNotEmpty()) {
                    maxEndFrame = maxOf(maxEndFrame, startFrame + layerL.size)
                    decodedLayers += Triple(startFrame, layerL, layerR)
                }
            }
        }

        val outFrames = maxEndFrame.coerceAtLeast(1)
        val mixL = FloatArray(outFrames)
        val mixR = FloatArray(outFrames)
        for (i in 0 until baseFrames) {
            mixL[i] = baseL[i]
            mixR[i] = baseR[i]
        }
        for ((startFrame, layerL, layerR) in decodedLayers) {
            val len = minOf(layerL.size, outFrames - startFrame)
            for (i in 0 until len) {
                val dst = startFrame + i
                mixL[dst] = (mixL[dst] + layerL[i]).coerceIn(-1f, 1f)
                mixR[dst] = (mixR[dst] + layerR[i]).coerceIn(-1f, 1f)
            }
        }
        writeStereoWavSimple(mixL, mixR, outFrames, destWav)
    }

    private fun writeStereoWavSimple(left: FloatArray, right: FloatArray, frames: Int, destWav: File) {
        val byteRate = OpenSourceAudioProcessor.SAMPLE_RATE * 2 * 2
        val dataBytes = frames.toLong() * 4L
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put('R'.code.toByte()); put('I'.code.toByte()); put('F'.code.toByte()); put('F'.code.toByte())
            putInt((dataBytes + 36L).toInt())
            put('W'.code.toByte()); put('A'.code.toByte()); put('V'.code.toByte()); put('E'.code.toByte())
            put('f'.code.toByte()); put('m'.code.toByte()); put('t'.code.toByte()); put(' '.code.toByte())
            putInt(16)
            putShort(1)
            putShort(2)
            putInt(OpenSourceAudioProcessor.SAMPLE_RATE)
            putInt(byteRate)
            putShort(4)
            putShort(16)
            put('d'.code.toByte()); put('a'.code.toByte()); put('t'.code.toByte()); put('a'.code.toByte())
            putInt(dataBytes.toInt())
        }.array()

        FileOutputStream(destWav).use { out ->
            out.write(header)
            val chunkFrames = 8192
            val bb = ByteBuffer.allocate(chunkFrames * 4).order(ByteOrder.LITTLE_ENDIAN)
            var idx = 0
            while (idx < frames) {
                val end = minOf(idx + chunkFrames, frames)
                bb.clear()
                for (i in idx until end) {
                    val l = (left[i].coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                    val r = (right[i].coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                    bb.putShort(l)
                    bb.putShort(r)
                }
                out.write(bb.array(), 0, (end - idx) * 4)
                idx = end
            }
            out.flush()
        }
    }

    suspend fun exportCutterSegmentsBatch(
        context: Context,
        sourcePathOrUri: String,
        sourceTitle: String,
        isVideo: Boolean,
        segments: List<CutterSegment>,
        outputFormat: EditorOutputFormat,
        onProgress: (Int, Int, String) -> Unit = { _, _, _ -> }
    ): Result<List<CutterBatchFileResult>> = withContext(Dispatchers.IO) {
        var createdBatchDir: File? = null
        runCatching {
            require(segments.isNotEmpty()) { "No segments defined to cut" }
            val batchDir = File(context.cacheDir, "cutter_batch_${System.currentTimeMillis()}").apply {
                mkdirs()
            }
            createdBatchDir = batchDir
            val localSrc = materializeToLocalFile(context, sourcePathOrUri, batchDir, "source_media")
            val srcExt = localSrc.extension.lowercase().ifBlank { if (isVideo) "mp4" else "mp3" }
            val resolvedExt = when (outputFormat) {
                EditorOutputFormat.AUTO_SOURCE -> when (srcExt) {
                    "webm", "opus", "ogg" -> if (isVideo) "mp4" else "m4a"
                    else -> srcExt
                }
                EditorOutputFormat.MP4_H264 -> if (isVideo) "mp4" else "m4a"
                EditorOutputFormat.MP3_320 -> "mp3"
                EditorOutputFormat.M4A_AAC -> "m4a"
                EditorOutputFormat.WAV_PCM -> "wav"
            }
            val srcHasVideo = hasMediaTrack(localSrc.absolutePath, "video/")
            val ffmpeg = findFfmpegRuntime(context)
            val usedOutputKeys = mutableSetOf<String>()
            val results = mutableListOf<CutterBatchFileResult>()

            segments.forEachIndexed { index, seg ->
                val sliceAudioOnly = outputFormat.isAudioOnly || !isVideo || !srcHasVideo || seg.extractAudioOnly
                val sliceExt = if (seg.extractAudioOnly && !outputFormat.isAudioOnly) {
                    "m4a"
                } else {
                    resolvedExt
                }
                val uniqueStem = resolveUniqueCutterOutputBaseName(
                    desiredName = seg.title,
                    ext = sliceExt,
                    usedKeys = usedOutputKeys,
                    fallbackIndex = index + 1
                )
                onProgress(index + 1, segments.size, uniqueStem)
                val targetFile = File(batchDir, "$uniqueStem.$sliceExt")
                var produced: File? = null

                if (ffmpeg != null) {
                    val startSec = String.format(Locale.US, "%.3f", seg.startMs / 1000.0)
                    val durSec = String.format(Locale.US, "%.3f", seg.durationMs.coerceAtLeast(250L) / 1000.0)

                    val args = mutableListOf(
                        ffmpeg.executablePath,
                        "-y",
                        "-ss", startSec,
                        "-t", durSec,
                        "-i", localSrc.absolutePath
                    )
                    if (sliceAudioOnly) {
                        args += "-vn"
                        when (sliceExt) {
                            "mp3" -> args += listOf("-c:a", "libmp3lame", "-b:a", "320k")
                            "wav" -> args += listOf("-c:a", "pcm_s16le")
                            else -> args += listOf("-c:a", "aac", "-b:a", "256k")
                        }
                    } else {
                        args += listOf(
                            "-vf", "scale=trunc(iw/2)*2:trunc(ih/2)*2,format=yuv420p",
                            "-c:v", "libx264", "-preset", "veryfast", "-crf", "21",
                            "-c:a", "aac", "-b:a", "192k", "-ar", "44100", "-ac", "2",
                            "-movflags", "+faststart"
                        )
                    }
                    args += targetFile.absolutePath

                    val ok = runFfmpegProcess(args, ffmpeg.env)
                    if (ok && targetFile.exists() && targetFile.length() > 512L) {
                        produced = targetFile
                    }
                }

                if (produced == null) {
                    if (!sliceAudioOnly && sliceExt == "mp4") {
                        val mp4Out = File(batchDir, "${uniqueStem}_mux.mp4")
                        if (trimWithMediaMuxer(context, localSrc.absolutePath, mp4Out, seg.startMs, seg.endMs, includeVideo = true)) {
                            produced = mp4Out
                        }
                    } else if (sliceExt == "m4a") {
                        val m4aOut = File(batchDir, "${uniqueStem}_mux.m4a")
                        if (trimWithMediaMuxer(context, localSrc.absolutePath, m4aOut, seg.startMs, seg.endMs, includeVideo = false)) {
                            produced = m4aOut
                        }
                    }

                    if (produced == null) {
                        val wavOut = File(batchDir, "${uniqueStem}.wav")
                        OpenSourceAudioProcessor.exportAudioRangeToWav(
                            context = context,
                            inputPathOrUri = localSrc.absolutePath,
                            destWav = wavOut,
                            startMs = seg.startMs,
                            endMs = seg.endMs
                        ).getOrThrow()
                        produced = wavOut
                    }
                }

                results += CutterBatchFileResult(
                    segment = seg,
                    outputFile = produced!!,
                    effectiveTitle = uniqueStem
                )
            }
            if (localSrc.parentFile == batchDir) {
                runCatching { localSrc.delete() }
            }
            results
        }.onFailure {
            runCatching { createdBatchDir?.deleteRecursively() }
        }
    }

    private fun ffmpegAudioCodecForExt(ext: String): String = when (ext) {
        "mp3" -> "libmp3lame"
        "wav" -> "pcm_s16le"
        else -> "aac"
    }

    private fun buildSingleClipFfmpegArgs(
        ffmpegBin: String,
        inputFile: File,
        outputFile: File,
        clip: TimelineClip,
        aspectRatio: EditorAspectRatio,
        targetExt: String,
        forceAudioOnly: Boolean,
        inputHasVideo: Boolean,
        inputHasAudio: Boolean,
        normalizeForConcat: Boolean,
        normalizedDims: Pair<Int, Int>?
    ): List<String> {
        val startSec = String.format(Locale.US, "%.3f", clip.trimStartMs / 1000.0)
        val durSec = String.format(Locale.US, "%.3f", clip.trimmedSourceDurationMs / 1000.0)
        val effDurSec = String.format(Locale.US, "%.3f", clip.effectiveDurationMs / 1000.0)

        // Always place -ss and -t BEFORE -i so seeking & duration attach to the media input accurately
        val args = mutableListOf(
            ffmpegBin,
            "-y",
            "-ss", startSec,
            "-t", durSec,
            "-i", inputFile.absolutePath
        )

        var nextInputIdx = 1
        var genVideoIdx = -1
        var genAudioIdx = -1

        val targetW = if (aspectRatio != EditorAspectRatio.ORIGINAL && aspectRatio.w > 0) aspectRatio.w else normalizedDims?.first ?: 0
        val targetH = if (aspectRatio != EditorAspectRatio.ORIGINAL && aspectRatio.h > 0) aspectRatio.h else normalizedDims?.second ?: 0

        if (!forceAudioOnly && !inputHasVideo) {
            val canvasW = (if (targetW > 0) targetW else 1280) / 2 * 2
            val canvasH = (if (targetH > 0) targetH else 720) / 2 * 2
            args += listOf("-f", "lavfi", "-t", effDurSec, "-i", "color=c=0x0A0D14:s=${canvasW}x${canvasH}:r=30")
            genVideoIdx = nextInputIdx++
        }

        if (!inputHasAudio) {
            args += listOf("-f", "lavfi", "-t", effDurSec, "-i", "anullsrc=channel_layout=stereo:sample_rate=44100")
            genAudioIdx = nextInputIdx++
        }

        val afChain = buildList {
            if (inputHasAudio) {
                if (abs(clip.speed - 1.0f) > 0.02f) add(buildAtempoFilterChain(clip.speed))
                if (abs(clip.volume - 1.0f) > 0.02f) add(String.format(Locale.US, "volume=%.2f", clip.volume.coerceIn(0f, 2f)))
                if (clip.fadeInMs > 50L) add(String.format(Locale.US, "afade=t=in:st=0:d=%.2f", clip.fadeInMs / 1000.0))
                if (clip.fadeOutMs > 50L) {
                    val effSec = clip.effectiveDurationMs / 1000.0
                    val fadeDur = (clip.fadeOutMs / 1000.0).coerceAtMost(effSec * 0.45)
                    val fadeStart = (effSec - fadeDur).coerceAtLeast(0.0)
                    add(String.format(Locale.US, "afade=t=out:st=%.2f:d=%.2f", fadeStart, fadeDur))
                }
            }
            if (normalizeForConcat || !inputHasAudio) {
                add("aformat=sample_rates=44100:channel_layouts=stereo")
            }
        }

        if (forceAudioOnly) {
            val audioSrcIdx = if (inputHasAudio) 0 else genAudioIdx
            args += listOf("-vn", "-map", "$audioSrcIdx:a:0")
            if (afChain.isNotEmpty()) args += listOf("-af", afChain.joinToString(","))
            when (targetExt) {
                "mp3" -> args += listOf("-c:a", "libmp3lame", "-b:a", "320k")
                "m4a" -> args += listOf("-c:a", "aac", "-b:a", "256k")
                "wav" -> args += listOf("-c:a", "pcm_s16le")
                else -> args += listOf("-c:a", "aac", "-b:a", "256k")
            }
        } else {
            val videoSrcIdx = if (inputHasVideo) 0 else genVideoIdx
            val audioSrcIdx = if (inputHasAudio) 0 else genAudioIdx
            val vfChain = buildList {
                if (inputHasVideo) {
                    if (abs(clip.speed - 1.0f) > 0.02f) {
                        val ptsFactor = 1.0 / clip.speed.coerceIn(0.25f, 4.0f).toDouble()
                        add(String.format(Locale.US, "setpts=%.4f*PTS", ptsFactor))
                    }
                    when (((clip.rotationDeg % 360) + 360) % 360) {
                        90 -> add("transpose=1")
                        180 -> add("transpose=1,transpose=1")
                        270 -> add("transpose=2")
                    }
                    clip.filter.ffmpegVf?.let { add(it) }
                    if (targetW > 0 && targetH > 0) {
                        add(
                            "scale=$targetW:$targetH:force_original_aspect_ratio=decrease," +
                                "pad=$targetW:$targetH:(ow-iw)/2:(oh-ih)/2:black"
                        )
                    } else {
                        add("scale=trunc(iw/2)*2:trunc(ih/2)*2")
                    }
                    if (normalizeForConcat) {
                        add("fps=30")
                    }
                }
                add("format=yuv420p")
            }
            args += listOf("-map", "$videoSrcIdx:v:0", "-map", "$audioSrcIdx:a:0")
            if (vfChain.isNotEmpty()) args += listOf("-vf", vfChain.joinToString(","))
            if (afChain.isNotEmpty()) args += listOf("-af", afChain.joinToString(","))
            args += listOf(
                "-c:v", "libx264", "-preset", "veryfast", "-crf", "21",
                "-c:a", "aac", "-b:a", "192k", "-ar", "44100", "-ac", "2",
                "-shortest",
                "-movflags", "+faststart"
            )
        }

        args += outputFile.absolutePath
        return args
    }

    private fun buildAtempoFilterChain(speed: Float): String {
        var remaining = speed.coerceIn(0.25f, 4.0f).toDouble()
        val filters = mutableListOf<String>()
        while (remaining > 2.0) {
            filters += "atempo=2.0"
            remaining /= 2.0
        }
        while (remaining < 0.5) {
            filters += "atempo=0.5"
            remaining /= 0.5
        }
        filters += String.format(Locale.US, "atempo=%.3f", remaining)
        return filters.joinToString(",")
    }

    private fun hasMediaTrack(path: String, mimePrefix: String): Boolean {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(path)
            for (i in 0 until extractor.trackCount) {
                val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith(mimePrefix, ignoreCase = true)) return true
            }
            false
        } catch (_: Throwable) {
            mimePrefix == "audio/"
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun probeVideoDimensions(path: String): Pair<Int, Int> {
        val mmr = MediaMetadataRetriever()
        return try {
            mmr.setDataSource(path)
            val w = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 1280
            val h = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 720
            val rot = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val (rw, rh) = if (rot == 90 || rot == 270) h to w else w to h
            (rw.coerceAtLeast(320) / 2 * 2) to (rh.coerceAtLeast(240) / 2 * 2)
        } catch (_: Throwable) {
            1280 to 720
        } finally {
            runCatching { mmr.release() }
        }
    }

    private suspend fun renderClipWithAospFallback(
        context: Context,
        clip: TimelineClip,
        outputFile: File,
        forceAudioOnly: Boolean
    ): Boolean {
        if (!forceAudioOnly && clip.isVideo && outputFile.extension.equals("mp4", ignoreCase = true)) {
            if (trimWithMediaMuxer(context, clip.sourcePathOrUri, outputFile, clip.trimStartMs, clip.trimEndMs, includeVideo = true)) {
                return true
            }
        }
        val wavDest = if (outputFile.extension.equals("wav", ignoreCase = true)) {
            outputFile
        } else {
            File(outputFile.parentFile, "${outputFile.nameWithoutExtension}.wav")
        }
        val res = OpenSourceAudioProcessor.exportAudioRangeToWav(
            context = context,
            inputPathOrUri = clip.sourcePathOrUri,
            destWav = wavDest,
            startMs = clip.trimStartMs,
            endMs = clip.trimEndMs,
            speed = clip.speed,
            volume = clip.volume,
            fadeInMs = clip.fadeInMs,
            fadeOutMs = clip.fadeOutMs
        )
        if (res.isSuccess && wavDest != outputFile) {
            wavDest.copyTo(outputFile, overwrite = true)
            wavDest.delete()
        }
        return res.isSuccess
    }

    private fun trimWithMediaMuxer(
        context: Context,
        inputPathOrUri: String,
        outputFile: File,
        startMs: Long,
        endMs: Long,
        includeVideo: Boolean
    ): Boolean {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        return try {
            if (inputPathOrUri.startsWith("content://", ignoreCase = true) ||
                inputPathOrUri.startsWith("file://", ignoreCase = true)
            ) {
                extractor.setDataSource(context, Uri.parse(inputPathOrUri), null)
            } else {
                extractor.setDataSource(inputPathOrUri)
            }

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val indexMap = HashMap<Int, Int>()
            var maxBufSize = 256 * 1024

            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                val keep = mime.startsWith("audio/", ignoreCase = true) ||
                    (includeVideo && mime.startsWith("video/", ignoreCase = true))
                if (keep) {
                    extractor.selectTrack(i)
                    val dstIdx = muxer.addTrack(fmt)
                    indexMap[i] = dstIdx
                    if (fmt.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                        maxBufSize = maxOf(maxBufSize, fmt.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                    }
                }
            }
            if (indexMap.isEmpty()) return false

            val startUs = (startMs * 1000L).coerceAtLeast(0L)
            val endUs = (endMs * 1000L).coerceAtLeast(startUs + 100_000L)
            if (startUs > 0L) {
                extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            }

            muxer.start()
            val buffer = ByteBuffer.allocate(maxBufSize)
            val info = MediaCodec.BufferInfo()
            var basePtsUs = -1L

            while (true) {
                info.offset = 0
                info.size = extractor.readSampleData(buffer, 0)
                if (info.size < 0) break

                val sampleTimeUs = extractor.sampleTime
                if (sampleTimeUs > endUs) break

                if (sampleTimeUs >= startUs) {
                    if (basePtsUs < 0L) basePtsUs = sampleTimeUs
                    info.presentationTimeUs = (sampleTimeUs - basePtsUs).coerceAtLeast(0L)
                    @Suppress("DEPRECATION")
                    info.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                        MediaCodec.BUFFER_FLAG_KEY_FRAME
                    } else 0
                    val trackIdx = extractor.sampleTrackIndex
                    val dstTrack = indexMap[trackIdx]
                    if (dstTrack != null) {
                        muxer.writeSampleData(dstTrack, buffer, info)
                    }
                }
                extractor.advance()
            }

            muxer.stop()
            outputFile.exists() && outputFile.length() > 1024L
        } catch (t: Throwable) {
            Log.w(TAG, "MediaMuxer trim fallback failed: ${t.message}")
            false
        } finally {
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun mergeWavFiles(parts: List<File>, destWav: File) {
        if (parts.isEmpty()) return
        if (parts.size == 1) {
            parts.first().copyTo(destWav, overwrite = true)
            return
        }
        var totalDataBytes = 0L
        FileOutputStream(destWav).use { out ->
            out.write(ByteArray(44))
            val buf = ByteArray(64 * 1024)
            for (part in parts) {
                if (!part.exists() || part.length() <= 44L) continue
                part.inputStream().use { inp ->
                    inp.skip(44L)
                    while (true) {
                        val read = inp.read(buf)
                        if (read <= 0) break
                        out.write(buf, 0, read)
                        totalDataBytes += read
                    }
                }
            }
            out.flush()
        }
        val byteRate = OpenSourceAudioProcessor.SAMPLE_RATE * 2 * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put('R'.code.toByte()); put('I'.code.toByte()); put('F'.code.toByte()); put('F'.code.toByte())
            putInt((totalDataBytes + 36L).toInt())
            put('W'.code.toByte()); put('A'.code.toByte()); put('V'.code.toByte()); put('E'.code.toByte())
            put('f'.code.toByte()); put('m'.code.toByte()); put('t'.code.toByte()); put(' '.code.toByte())
            putInt(16)
            putShort(1)
            putShort(2)
            putInt(OpenSourceAudioProcessor.SAMPLE_RATE)
            putInt(byteRate)
            putShort(4)
            putShort(16)
            put('d'.code.toByte()); put('a'.code.toByte()); put('t'.code.toByte()); put('a'.code.toByte())
            putInt(totalDataBytes.toInt())
        }.array()
        RandomAccessFile(destWav, "rw").use { raf ->
            raf.seek(0)
            raf.write(header)
        }
    }

    private fun materializeToLocalFile(
        context: Context,
        pathOrUri: String,
        destDir: File,
        prefix: String
    ): File {
        if (!pathOrUri.startsWith("content://", ignoreCase = true) &&
            !pathOrUri.startsWith("file://", ignoreCase = true)
        ) {
            return File(pathOrUri)
        }
        if (pathOrUri.startsWith("file://", ignoreCase = true)) {
            val f = Uri.parse(pathOrUri).path?.let { File(it) }
            if (f != null && f.exists()) return f
        }
        val uri = Uri.parse(pathOrUri)
        val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
        val ext = when {
            mime.contains("mp4") -> "mp4"
            mime.contains("mpeg") -> "mp3"
            mime.contains("wav") -> "wav"
            mime.contains("webm") -> "webm"
            mime.contains("matroska") -> "mkv"
            mime.contains("flac") -> "flac"
            mime.contains("aac") || mime.contains("m4a") -> "m4a"
            else -> "media"
        }
        val outFile = File(destDir, "$prefix.$ext")
        context.contentResolver.openInputStream(uri)?.use { inp ->
            FileOutputStream(outFile).use { out ->
                inp.copyTo(out, bufferSize = 64 * 1024)
            }
        }
        return outFile
    }

    private data class FfmpegRuntime(
        val executablePath: String,
        val env: Map<String, String>
    )

    private fun findFfmpegRuntime(context: Context): FfmpegRuntime? {
        runCatching { FFmpeg.getInstance().init(context) }

        val nativeLibDir = context.applicationInfo.nativeLibraryDir
        val pkgDir = File(context.noBackupFilesDir, "youtubedl-android")
        val candidates = listOfNotNull(
            File(pkgDir, "packages/ffmpeg/usr/bin/ffmpeg"),
            File(pkgDir, "packages/ffmpeg/ffmpeg"),
            File(nativeLibDir, "libffmpeg.so")
        ).toMutableList()

        if (pkgDir.exists()) {
            pkgDir.walkTopDown()
                .maxDepth(5)
                .filter { it.isFile && (it.name == "ffmpeg" || it.name == "libffmpeg.so") }
                .forEach { candidates += it }
        }

        val exe = candidates.firstOrNull { f ->
            f.exists() && f.length() > 0L && (f.canExecute() || f.setExecutable(true))
        } ?: return null

        val libPaths = buildList {
            if (!nativeLibDir.isNullOrBlank()) add(nativeLibDir)
            val ffLib = File(pkgDir, "packages/ffmpeg/usr/lib")
            if (ffLib.exists()) add(ffLib.absolutePath)
            val pyLib = File(pkgDir, "packages/python/usr/lib")
            if (pyLib.exists()) add(pyLib.absolutePath)
        }.joinToString(":")

        return FfmpegRuntime(
            executablePath = exe.absolutePath,
            env = mapOf("LD_LIBRARY_PATH" to libPaths)
        )
    }

    private fun runFfmpegProcess(args: List<String>, extraEnv: Map<String, String>): Boolean {
        return try {
            val pb = ProcessBuilder(args)
            pb.redirectErrorStream(true)
            pb.environment().putAll(extraEnv)
            val proc = pb.start()
            BufferedReader(InputStreamReader(proc.inputStream)).use { reader ->
                while (reader.readLine() != null) {
                    // Drain output buffer so process never blocks
                }
            }
            val code = proc.waitFor()
            code == 0
        } catch (t: Throwable) {
            Log.w(TAG, "FFmpeg execution failed: ${t.message}")
            false
        }
    }
}
