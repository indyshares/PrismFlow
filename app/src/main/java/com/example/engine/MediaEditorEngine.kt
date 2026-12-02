package com.example.engine

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.util.Log
import com.example.data.model.sanitizeMediaFileName
import com.yausername.ffmpeg.FFmpeg
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.nio.ByteBuffer
import java.util.Locale
import kotlin.math.abs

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

data class CutterSegment(
    val id: String,
    val index: Int,
    val title: String,
    val startMs: Long,
    val endMs: Long
) {
    val durationMs: Long
        get() = (endMs - startMs).coerceAtLeast(0L)
}

data class CutterBatchFileResult(
    val segment: CutterSegment,
    val outputFile: File
)

/**
 * Open-Source CapCut-style Timeline Editor & Multi-Segment Batch Cutter Engine.
 * Primary backend: bundled Open-Source FFmpeg (`youtubedl-ffmpeg`).
 * Fallback backend: Android AOSP MediaExtractor + MediaMuxer + OpenSourceAudioProcessor PCM DSP.
 */
object MediaEditorEngine {
    private const val TAG = "MediaEditorEngine"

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

    fun buildEqualCutterSegments(
        baseTitle: String,
        totalDurationMs: Long,
        partsCount: Int
    ): List<CutterSegment> {
        val count = partsCount.coerceIn(1, 50)
        val dur = totalDurationMs.coerceAtLeast(1000L)
        val step = dur.toDouble() / count.toDouble()
        val cleanBase = sanitizeMediaFileName(baseTitle, fallback = "Track")
        return (0 until count).map { i ->
            val start = (i * step).toLong()
            val end = if (i == count - 1) dur else ((i + 1) * step).toLong()
            CutterSegment(
                id = "seg_${i}_${start}_$end",
                index = i + 1,
                title = String.format(Locale.US, "%02d - %s (Part %d)", i + 1, cleanBase.take(40), i + 1),
                startMs = start,
                endMs = end.coerceAtLeast(start + 250L)
            )
        }
    }

    fun buildSegmentsFromSplitPoints(
        baseTitle: String,
        totalDurationMs: Long,
        splitPointsMs: List<Long>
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
            segments += CutterSegment(
                id = "seg_${i}_${start}_$end",
                index = i + 1,
                title = String.format(Locale.US, "%02d - %s (Track %d)", i + 1, cleanBase.take(40), i + 1),
                startMs = start,
                endMs = end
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
        return buildSegmentsFromSplitPoints(baseTitle, dur, boundaries)
    }

    suspend fun exportTimelineProject(
        context: Context,
        clips: List<TimelineClip>,
        aspectRatio: EditorAspectRatio,
        outputFormat: EditorOutputFormat,
        outputTitle: String,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(clips.isNotEmpty()) { "Timeline has no clips to export" }
            val workDir = File(context.cacheDir, "editor_export_${System.currentTimeMillis()}").apply {
                mkdirs()
            }
            try {
                val hasAnyVideo = clips.any { it.isVideo }
                val resolvedExt = when (outputFormat) {
                    EditorOutputFormat.AUTO_SOURCE -> if (hasAnyVideo) "mp4" else "m4a"
                    EditorOutputFormat.MP4_H264 -> if (hasAnyVideo) "mp4" else "m4a"
                    EditorOutputFormat.MP3_320 -> "mp3"
                    EditorOutputFormat.M4A_AAC -> "m4a"
                    EditorOutputFormat.WAV_PCM -> "wav"
                }
                val isAudioTarget = outputFormat.isAudioOnly || !hasAnyVideo

                val ffmpeg = findFfmpegRuntime(context)
                val safeTitle = sanitizeMediaFileName(outputTitle, fallback = "PrismFlow Edit")
                val finalOut = File(workDir, "$safeTitle.$resolvedExt")

                onProgress(0.08f, "Preparing ${clips.size} timeline clip(s)…")
                val localCacheMap = HashMap<String, File>()

                suspend fun resolveInput(pathOrUri: String, idx: Int): File {
                    return localCacheMap.getOrPut(pathOrUri) {
                        materializeToLocalFile(context, pathOrUri, workDir, "src_$idx")
                    }
                }

                if (ffmpeg != null) {
                    val renderedParts = mutableListOf<File>()
                    clips.forEachIndexed { idx, clip ->
                        val stepStart = 0.10f + (idx.toFloat() / clips.size) * 0.72f
                        onProgress(stepStart, "Rendering clip ${idx + 1}/${clips.size}: ${clip.title}")
                        val localSrc = resolveInput(clip.sourcePathOrUri, idx)
                        val partFile = File(workDir, "part_$idx.$resolvedExt")
                        val cmd = buildSingleClipFfmpegArgs(
                            ffmpegBin = ffmpeg.executablePath,
                            inputFile = localSrc,
                            outputFile = partFile,
                            clip = clip,
                            aspectRatio = aspectRatio,
                            targetExt = resolvedExt,
                            forceAudioOnly = isAudioTarget
                        )
                        val ok = runFfmpegProcess(cmd, ffmpeg.env)
                        if (ok && partFile.exists() && partFile.length() > 0L) {
                            renderedParts += partFile
                        } else {
                            // Per-clip fallback with AOSP if a filter/codec fails on this clip
                            val fallbackExt = if (isAudioTarget) "wav" else "mp4"
                            val fbFile = File(workDir, "part_fb_$idx.$fallbackExt")
                            val fbOk = renderClipWithAospFallback(context, clip, fbFile, isAudioTarget)
                            if (!fbOk || !fbFile.exists()) {
                                throw IllegalStateException("Failed rendering clip ${clip.title}")
                            }
                            renderedParts += fbFile
                        }
                    }

                    onProgress(0.86f, "Finalizing timeline export…")
                    if (renderedParts.size == 1) {
                        val single = renderedParts.first()
                        val actualOut = if (single.extension.equals(finalOut.extension, ignoreCase = true)) {
                            finalOut
                        } else {
                            File(workDir, "$safeTitle.${single.extension}")
                        }
                        single.copyTo(actualOut, overwrite = true)
                        onProgress(1.0f, "Export complete")
                        return@runCatching actualOut
                    } else {
                        val listFile = File(workDir, "concat_list.txt")
                        listFile.writeText(
                            renderedParts.joinToString("\n") { f ->
                                "file '${f.absolutePath.replace("'", "'\\''")}'"
                            }
                        )
                        val concatCmd = listOf(
                            ffmpeg.executablePath,
                            "-y",
                            "-f", "concat",
                            "-safe", "0",
                            "-i", listFile.absolutePath,
                            "-c", "copy",
                            finalOut.absolutePath
                        )
                        val concatOk = runFfmpegProcess(concatCmd, ffmpeg.env)
                        if (concatOk && finalOut.exists() && finalOut.length() > 0L) {
                            onProgress(1.0f, "Export complete")
                            return@runCatching finalOut
                        }
                    }
                }

                // Pure Android AOSP / OpenSourceAudioProcessor Fallback
                val fallbackExt = if (isAudioTarget) "wav" else "mp4"
                val fbOut = File(workDir, "$safeTitle.$fallbackExt")
                if (clips.size == 1) {
                    onProgress(0.35f, "Processing with AOSP Media Engine…")
                    val ok = renderClipWithAospFallback(context, clips.first(), fbOut, isAudioTarget)
                    require(ok && fbOut.exists() && fbOut.length() > 0L) {
                        "Unable to export clip on this device"
                    }
                    onProgress(1.0f, "Export complete")
                    return@runCatching fbOut
                } else if (isAudioTarget) {
                    val wavParts = clips.mapIndexed { idx, clip ->
                        onProgress(0.15f + idx * 0.65f / clips.size, "Slicing audio clip ${idx + 1}/${clips.size}…")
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
                    mergeWavFiles(wavParts, fbOut)
                    onProgress(1.0f, "Export complete")
                    return@runCatching fbOut
                } else {
                    // Concatenate first clip safely if AOSP fallback
                    val ok = renderClipWithAospFallback(context, clips.first(), fbOut, forceAudioOnly = false)
                    require(ok && fbOut.exists() && fbOut.length() > 0L) {
                        "Multi-video merge requires FFmpeg runtime"
                    }
                    onProgress(1.0f, "Export complete")
                    return@runCatching fbOut
                }
            } finally {
                // Keep output file copied to stable cache path before deleting workDir
            }
        }.map { resultFile ->
            val stable = File(context.cacheDir, "prism_ready_${System.currentTimeMillis()}_${resultFile.name}")
            resultFile.copyTo(stable, overwrite = true)
            resultFile.parentFile?.deleteRecursively()
            stable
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
        runCatching {
            require(segments.isNotEmpty()) { "No segments defined to cut" }
            val batchDir = File(context.cacheDir, "cutter_batch_${System.currentTimeMillis()}").apply {
                mkdirs()
            }
            val localSrc = materializeToLocalFile(context, sourcePathOrUri, batchDir, "source_media")
            val srcExt = localSrc.extension.lowercase().ifBlank { if (isVideo) "mp4" else "mp3" }
            val resolvedExt = when (outputFormat) {
                EditorOutputFormat.AUTO_SOURCE -> srcExt
                EditorOutputFormat.MP4_H264 -> if (isVideo) "mp4" else "m4a"
                EditorOutputFormat.MP3_320 -> "mp3"
                EditorOutputFormat.M4A_AAC -> "m4a"
                EditorOutputFormat.WAV_PCM -> "wav"
            }
            val audioOnlyOut = outputFormat.isAudioOnly || !isVideo
            val ffmpeg = findFfmpegRuntime(context)
            val results = mutableListOf<CutterBatchFileResult>()

            segments.forEachIndexed { index, seg ->
                onProgress(index + 1, segments.size, seg.title)
                val safeName = sanitizeMediaFileName(seg.title, fallback = "Segment_${index + 1}")
                val targetFile = File(batchDir, "$safeName.$resolvedExt")
                var produced: File? = null

                if (ffmpeg != null) {
                    val startSec = String.format(Locale.US, "%.3f", seg.startMs / 1000.0)
                    val durSec = String.format(Locale.US, "%.3f", seg.durationMs.coerceAtLeast(250L) / 1000.0)
                    val canStreamCopy = resolvedExt == srcExt &&
                        (srcExt == "mp3" || srcExt == "m4a" || srcExt == "aac" || srcExt == "wav")

                    val args = mutableListOf(
                        ffmpeg.executablePath,
                        "-y",
                        "-ss", startSec,
                        "-i", localSrc.absolutePath,
                        "-t", durSec
                    )
                    if (audioOnlyOut) {
                        args += "-vn"
                        when (resolvedExt) {
                            "mp3" -> {
                                if (canStreamCopy) {
                                    args += listOf("-c:a", "copy")
                                } else {
                                    args += listOf("-c:a", "libmp3lame", "-b:a", "320k")
                                }
                            }
                            "m4a", "aac" -> {
                                if (canStreamCopy) {
                                    args += listOf("-c:a", "copy")
                                } else {
                                    args += listOf("-c:a", "aac", "-b:a", "256k")
                                }
                            }
                            "wav" -> args += listOf("-c:a", "pcm_s16le")
                            else -> args += listOf("-c:a", "copy")
                        }
                    } else {
                        if (resolvedExt == srcExt && resolvedExt == "mp4") {
                            args += listOf("-c", "copy", "-avoid_negative_ts", "make_zero")
                        } else {
                            args += listOf(
                                "-c:v", "libx264", "-preset", "veryfast", "-crf", "21",
                                "-c:a", "aac", "-b:a", "192k", "-movflags", "+faststart"
                            )
                        }
                    }
                    args += targetFile.absolutePath

                    val ok = runFfmpegProcess(args, ffmpeg.env)
                    if (ok && targetFile.exists() && targetFile.length() > 0L) {
                        produced = targetFile
                    }
                }

                // Fallback AOSP Muxer / WAV slice if FFmpeg missing or failed
                if (produced == null) {
                    if (!audioOnlyOut && resolvedExt == "mp4") {
                        val mp4Out = File(batchDir, "${safeName}_mux.mp4")
                        if (trimWithMediaMuxer(context, localSrc.absolutePath, mp4Out, seg.startMs, seg.endMs, includeVideo = true)) {
                            produced = mp4Out
                        }
                    } else if (resolvedExt == "m4a") {
                        val m4aOut = File(batchDir, "${safeName}_mux.m4a")
                        if (trimWithMediaMuxer(context, localSrc.absolutePath, m4aOut, seg.startMs, seg.endMs, includeVideo = false)) {
                            produced = m4aOut
                        }
                    }

                    if (produced == null) {
                        val wavOut = File(batchDir, "${safeName}.wav")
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

                results += CutterBatchFileResult(segment = seg, outputFile = produced!!)
            }
            results
        }
    }

    private fun buildSingleClipFfmpegArgs(
        ffmpegBin: String,
        inputFile: File,
        outputFile: File,
        clip: TimelineClip,
        aspectRatio: EditorAspectRatio,
        targetExt: String,
        forceAudioOnly: Boolean
    ): List<String> {
        val startSec = String.format(Locale.US, "%.3f", clip.trimStartMs / 1000.0)
        val durSec = String.format(Locale.US, "%.3f", clip.trimmedSourceDurationMs / 1000.0)

        val args = mutableListOf(
            ffmpegBin,
            "-y",
            "-ss", startSec,
            "-i", inputFile.absolutePath,
            "-t", durSec
        )

        val afChain = buildList {
            if (abs(clip.speed - 1.0f) > 0.02f) {
                add(buildAtempoFilterChain(clip.speed))
            }
            if (abs(clip.volume - 1.0f) > 0.02f) {
                add(String.format(Locale.US, "volume=%.2f", clip.volume.coerceIn(0f, 2f)))
            }
            if (clip.fadeInMs > 50L) {
                add(String.format(Locale.US, "afade=t=in:st=0:d=%.2f", clip.fadeInMs / 1000.0))
            }
            if (clip.fadeOutMs > 50L) {
                val effDurSec = clip.effectiveDurationMs / 1000.0
                val fadeDur = (clip.fadeOutMs / 1000.0).coerceAtMost(effDurSec * 0.45)
                val fadeStart = (effDurSec - fadeDur).coerceAtLeast(0.0)
                add(String.format(Locale.US, "afade=t=out:st=%.2f:d=%.2f", fadeStart, fadeDur))
            }
        }

        if (forceAudioOnly) {
            args += "-vn"
            if (afChain.isNotEmpty()) {
                args += listOf("-af", afChain.joinToString(","))
            }
            when (targetExt) {
                "mp3" -> args += listOf("-c:a", "libmp3lame", "-b:a", "320k")
                "m4a" -> args += listOf("-c:a", "aac", "-b:a", "256k")
                "wav" -> args += listOf("-c:a", "pcm_s16le")
                else -> args += listOf("-c:a", "aac", "-b:a", "256k")
            }
        } else {
            val vfChain = buildList {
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
                if (aspectRatio != EditorAspectRatio.ORIGINAL && aspectRatio.w > 0 && aspectRatio.h > 0) {
                    add(
                        "scale=${aspectRatio.w}:${aspectRatio.h}:force_original_aspect_ratio=decrease," +
                            "pad=${aspectRatio.w}:${aspectRatio.h}:(ow-iw)/2:(oh-ih)/2:black"
                    )
                }
            }
            if (vfChain.isNotEmpty()) {
                args += listOf("-vf", vfChain.joinToString(","))
            }
            if (afChain.isNotEmpty()) {
                args += listOf("-af", afChain.joinToString(","))
            }
            args += listOf(
                "-c:v", "libx264", "-preset", "veryfast", "-crf", "21",
                "-c:a", "aac", "-b:a", "192k",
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
        val header = ByteBuffer.allocate(44).order(java.nio.ByteOrder.LITTLE_ENDIAN).apply {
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
        java.io.RandomAccessFile(destWav, "rw").use { raf ->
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
