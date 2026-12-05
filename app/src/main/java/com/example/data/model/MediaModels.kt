package com.example.data.model

import kotlinx.serialization.Serializable

enum class SourcePlatform(val displayName: String, val shortTag: String) {
    YOUTUBE("YouTube", "YT"),
    YOUTUBE_SHORTS("YouTube Shorts", "SHORTS"),
    YOUTUBE_LIVE("YouTube Live", "LIVE"),
    TIKTOK("TikTok", "TIKTOK"),
    FACEBOOK("Facebook Reels", "FB"),
    INSTAGRAM("Instagram Reels", "IG"),
    TWITTER_X("X / Twitter", "X"),
    TWITCH("Twitch", "TWITCH"),
    VIMEO("Vimeo", "VIMEO"),
    SOUNDCLOUD("SoundCloud", "SC"),
    REDDIT("Reddit", "REDDIT"),
    BILIBILI("Bilibili", "BILI"),
    PEERTUBE("PeerTube", "PT"),
    ARCHIVE("Internet Archive", "ARC"),
    GENERIC("Direct / Web", "WEB");

    companion object {
        fun detect(rawUrl: String): SourcePlatform {
            val url = rawUrl.trim().lowercase()
            return when {
                url.contains("youtube.com/shorts/") -> YOUTUBE_SHORTS
                url.contains("youtube.com/live/") -> YOUTUBE_LIVE
                url.contains("youtube.com") || url.contains("youtu.be") -> YOUTUBE
                url.contains("tiktok.com") -> TIKTOK
                url.contains("facebook.com") || url.contains("fb.watch") || url.contains("fb.com") -> FACEBOOK
                url.contains("instagram.com") -> INSTAGRAM
                url.contains("twitter.com") || url.contains("x.com") -> TWITTER_X
                url.contains("twitch.tv") -> TWITCH
                url.contains("vimeo.com") -> VIMEO
                url.contains("soundcloud.com") -> SOUNDCLOUD
                url.contains("reddit.com") || url.contains("redd.it") -> REDDIT
                url.contains("bilibili.com") || url.contains("b23.tv") -> BILIBILI
                url.contains("archive.org") -> ARCHIVE
                url.contains("peertube") || url.contains("sepiasearch.org") -> PEERTUBE
                else -> GENERIC
            }
        }

        fun isPlaylistUrl(rawUrl: String): Boolean {
            val url = rawUrl.trim().lowercase()
            if (url.isBlank()) return false
            return url.contains("/playlist") ||
                url.contains("playlist?") ||
                Regex("""[?&]list=[^&#\s]+""").containsMatchIn(url) ||
                (url.contains("soundcloud.com") && (url.contains("/sets/") || url.contains("/albums"))) ||
                url.contains("/playlists/") ||
                url.contains("/album/")
        }
    }
}

enum class SearchPlatform(
    val displayName: String,
    val shortTag: String,
    val searchPageTemplate: String,
    val supportsDirectYtDlpSearch: Boolean
) {
    YOUTUBE("YouTube", "YT", "https://m.youtube.com/results?search_query=%s", true),
    YOUTUBE_MUSIC("YT Music", "YTM", "https://music.youtube.com/search?q=%s", true),
    SOUNDCLOUD("SoundCloud", "SC", "https://m.soundcloud.com/search?q=%s", true),
    BILIBILI("Bilibili", "BILI", "https://search.bilibili.com/all?keyword=%s", true),
    PEERTUBE("PeerTube", "PT", "https://sepiasearch.org/search?search=%s", false),
    ARCHIVE("Archive.org", "ARC", "https://archive.org/search?query=%s", false),
    WEB("Open Web", "WEB", "https://duckduckgo.com/?q=%s", false)
}

data class OnlineSearchResult(
    val id: String,
    val title: String,
    val url: String,
    val uploader: String,
    val durationSec: Long,
    val thumbnailUrl: String?,
    val platform: SourcePlatform,
    val viewCountText: String = ""
)

enum class AudioPostProcessMode(val label: String) {
    NONE("Standard"),
    VOCAL_CUT("Vocal Cut"),
    SPLIT_STEMS("Vocals + Music"),
    MIDI_CONVERT("Audio to MIDI")
}

enum class DownloadMode(val label: String) {
    VIDEO_AUDIO("Video + Audio"),
    AUDIO_ONLY("Audio Only"),
    VIDEO_ONLY("Video Only")
}

enum class VideoContainer(val ext: String, val label: String) {
    AUTO("auto", "Auto (Best)"),
    MP4("mp4", "MP4"),
    MKV("mkv", "MKV (All Codecs)"),
    WEBM("webm", "WebM")
}

enum class AudioContainer(val ext: String, val label: String) {
    AUTO("auto", "Auto (Best)"),
    M4A("m4a", "M4A"),
    MP3("mp3", "MP3"),
    OPUS("opus", "Opus"),
    FLAC("flac", "FLAC"),
    VORBIS("vorbis", "Ogg Vorbis"),
    WAV("wav", "WAV"),
    MIDI("mid", "MIDI (.mid)")
}

enum class VideoCodecPref(val label: String, val ytDlpSortKey: String?, val ffmpegRecodeCodec: String?) {
    AUTO("Auto (Best)", null, null),
    H264("H.264 (AVC)", "vcodec:h264", "libx264"),
    H265("H.265 (HEVC)", "vcodec:h265", "libx265"),
    VP9("VP9", "vcodec:vp9", "libvpx-vp9"),
    AV1("AV1", "vcodec:av01", "libaom-av1")
}

enum class AudioCodecPref(val label: String, val ytDlpSortKey: String?, val audioFormatArg: String?) {
    AUTO("Auto (Best)", null, null),
    AAC("AAC", "acodec:aac", "m4a"),
    OPUS("Opus", "acodec:opus", "opus"),
    MP3("MP3", "acodec:mp3", "mp3"),
    FLAC("FLAC (Lossless)", "acodec:flac", "flac"),
    VORBIS("Vorbis", "acodec:vorbis", "vorbis"),
    WAV("WAV (PCM)", "acodec:wav", "wav"),
    MIDI("MIDI (SMF)", null, "mid")
}

enum class ResolutionPref(val label: String, val maxHeight: Int?) {
    BEST("Best (4K/8K)", null),
    P2160("2160p (4K)", 2160),
    P1440("1440p (2K)", 1440),
    P1080("1080p HD", 1080),
    P720("720p HD", 720),
    P480("480p SD", 480),
    P360("360p", 360)
}

enum class DownloadStatus {
    QUEUED,
    ANALYZING,
    DOWNLOADING,
    REMUXING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELLED;

    fun isActiveOrPending(): Boolean =
        this == QUEUED || this == ANALYZING || this == DOWNLOADING || this == REMUXING

    fun countsTowardQueueLimit(): Boolean =
        this == QUEUED || this == ANALYZING || this == DOWNLOADING || this == REMUXING || this == PAUSED
}

@Serializable
data class FormatOption(
    val formatId: String,
    val ext: String,
    val vcodec: String,
    val acodec: String,
    val resolutionLabel: String,
    val height: Int,
    val fps: Int,
    val tbrKbps: Double,
    val fileSizeBytes: Long,
    val formatNote: String
) {
    val isAudioOnly: Boolean get() = vcodec == "none" || vcodec.isBlank()
    val isVideoOnly: Boolean get() = !isAudioOnly && (acodec == "none" || acodec.isBlank())
    val hasBoth: Boolean get() = !isAudioOnly && !isVideoOnly

    val codecBadge: String
        get() = buildList {
            if (!isAudioOnly && vcodec != "none") add(normalizeCodecName(vcodec))
            if (!isVideoOnly && acodec != "none") add(normalizeCodecName(acodec))
        }.joinToString(" + ").ifBlank { ext.uppercase() }

    companion object {
        fun normalizeCodecName(raw: String): String {
            val lower = raw.lowercase()
            return when {
                lower.startsWith("avc1") || lower.contains("h264") -> "H.264"
                lower.startsWith("hev1") || lower.startsWith("hvc1") || lower.contains("hevc") || lower.contains("h265") -> "H.265"
                lower.startsWith("vp09") || lower.contains("vp9") -> "VP9"
                lower.startsWith("vp8") -> "VP8"
                lower.startsWith("av01") || lower.contains("av1") -> "AV1"
                lower.startsWith("mp4a") || lower.contains("aac") -> "AAC"
                lower.contains("opus") -> "Opus"
                lower.contains("vorbis") -> "Vorbis"
                lower.contains("mp3") -> "MP3"
                lower.contains("flac") -> "FLAC"
                lower.contains("mid") -> "MIDI"
                else -> raw.substringBefore('.').uppercase()
            }
        }
    }
}

data class AnalyzedMedia(
    val url: String,
    val title: String,
    val uploader: String,
    val durationSec: Long,
    val thumbnailUrl: String?,
    val isLive: Boolean,
    val platform: SourcePlatform,
    val formats: List<FormatOption>
)

enum class RenderComputeMode {
    AUTO,
    CPU,
    GPU,
    HYBRID
}

enum class GpuVendor(val displayName: String) {
    ADRENO("Qualcomm Adreno"),
    MALI("ARM Mali"),
    POWERVR("PowerVR"),
    OTHER("Hardware GPU"),
    SOFTWARE("CPU Software")
}

enum class MemoryPressureLevel(val label: String) {
    OPTIMAL("Optimal"),
    MODERATE("Moderate"),
    HIGH("High Load"),
    CRITICAL("Critical — Throttled")
}

fun computeDeviceMaxWorkers(cpuCores: Int, totalRamMb: Long): Int {
    val ramBound = (totalRamMb / 600L).toInt().coerceAtLeast(2)
    val cpuBound = cpuCores.coerceAtLeast(2)
    return minOf(cpuBound, ramBound).coerceIn(2, 16)
}

data class MemoryTelemetry(
    val availRamMb: Long = 2048L,
    val totalRamMb: Long = 4096L,
    val usedHeapMb: Long = 32L,
    val maxHeapMb: Long = 256L,
    val isSystemLowMemory: Boolean = false,
    val pressureLevel: MemoryPressureLevel = MemoryPressureLevel.OPTIMAL,
    val effectiveConcurrency: Int = 2,
    val safeQueueHeadroom: Int = 100,
    val cpuCores: Int = Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
    val cpuLoadPercent: Int = 12,
    val cpuPressure: MemoryPressureLevel = MemoryPressureLevel.OPTIMAL,
    val gpuName: String = "Hardware GPU / MediaCodec",
    val gpuVendor: GpuVendor = GpuVendor.OTHER,
    val gpuClockMhz: Int = 0,
    val gpuProfileHint: String = "Adaptive HW Codec",
    val hasHardwareGpu: Boolean = true,
    val gpuLoadPercent: Int = 8,
    val gpuPressure: MemoryPressureLevel = MemoryPressureLevel.OPTIMAL,
    val thermalStatusLabel: String = "Normal",
    val deviceMaxWorkers: Int = 4,
    val recommendedFfmpegThreads: Int = 2,
    val activeRenderTarget: RenderComputeMode = RenderComputeMode.HYBRID
)

data class DownloadRequestSpec(
    val url: String,
    val title: String? = null,
    val uploader: String? = null,
    val thumbnailUrl: String? = null,
    val durationSec: Long = 0L,
    val mode: DownloadMode = DownloadMode.VIDEO_AUDIO,
    val videoContainer: VideoContainer = VideoContainer.AUTO,
    val audioContainer: AudioContainer = AudioContainer.M4A,
    val videoCodec: VideoCodecPref = VideoCodecPref.AUTO,
    val audioCodec: AudioCodecPref = AudioCodecPref.AUTO,
    val resolution: ResolutionPref = ResolutionPref.BEST,
    val customFormatId: String? = null,
    val isLiveStream: Boolean = false,
    val useAria2c: Boolean = false,
    val postProcessMode: AudioPostProcessMode = AudioPostProcessMode.NONE,
    val vocalCutStrength: Float = 0.92f,
    val preserveBass: Boolean = true,
    val stemBalance: Float = 1.0f,
    val midiInstrumentName: String = "PIANO",
    val midiSensitivity: Float = 0.65f
)

data class EnqueueResult(
    val addedCount: Int,
    val skippedDueToLimitCount: Int,
    val skippedDuplicateOrInvalidCount: Int,
    val currentQueueCount: Int
)

sealed interface EngineInitState {
    data object Uninitialized : EngineInitState
    data object Initializing : EngineInitState
    data object Ready : EngineInitState
    data class Error(val message: String) : EngineInitState
}

enum class AppLanguage(val tag: String) {
    SYSTEM(""),
    ENGLISH("en"),
    THAI("th")
}

/**
 * Sanitizes a media metadata title into a safe filename supporting Thai and all Unicode letters/marks.
 * Any unsupported filesystem/control/symbol characters are replaced with a single space.
 */
fun sanitizeMediaFileName(rawTitle: String, fallback: String = "PrismFlow Media"): String {
    val sb = StringBuilder(rawTitle.length)
    for (ch in rawTitle) {
        val type = Character.getType(ch)
        val isForbiddenAscii = ch == '/' || ch == '\\' || ch == ':' || ch == '*' ||
            ch == '?' || ch == '"' || ch == '<' || ch == '>' || ch == '|' || ch == '\u0000'
        val isSupported = !isForbiddenAscii && (
            Character.isLetterOrDigit(ch) ||
                type == Character.NON_SPACING_MARK.toInt() ||
                type == Character.COMBINING_SPACING_MARK.toInt() ||
                type == Character.ENCLOSING_MARK.toInt() ||
                ch == ' ' || ch == '-' || ch == '_' || ch == '.' ||
                ch == '(' || ch == ')' || ch == '[' || ch == ']' ||
                ch == '&' || ch == '+' || ch == ','
            )
        if (isSupported) {
            sb.append(ch)
        } else {
            sb.append(' ')
        }
    }
    val collapsed = sb.toString()
        .replace(Regex("""\s+"""), " ")
        .trim()
        .trimEnd('.')
        .take(120)
        .trim()
    return collapsed.ifBlank { fallback }
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "—"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format("%.2f GB", gb)
        mb >= 1.0 -> String.format("%.1f MB", mb)
        kb >= 1.0 -> String.format("%.0f KB", kb)
        else -> "$bytes B"
    }
}

fun formatDuration(seconds: Long): String {
    if (seconds <= 0L) return "0:00"
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s)
    else String.format("%d:%02d", m, s)
}
