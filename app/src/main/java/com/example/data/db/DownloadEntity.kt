package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.AudioCodecPref
import com.example.data.model.AudioContainer
import com.example.data.model.AudioPostProcessMode
import com.example.data.model.DownloadMode
import com.example.data.model.DownloadStatus
import com.example.data.model.ResolutionPref
import com.example.data.model.SourcePlatform
import com.example.data.model.VideoCodecPref
import com.example.data.model.VideoContainer

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val url: String,
    val title: String,
    val uploader: String = "",
    val platformName: String = SourcePlatform.detect(url).name,
    val thumbnailUrl: String? = null,
    val durationSec: Long = 0L,
    val modeName: String = DownloadMode.VIDEO_AUDIO.name,
    val videoContainerName: String = VideoContainer.AUTO.name,
    val audioContainerName: String = AudioContainer.M4A.name,
    val videoCodecName: String = VideoCodecPref.AUTO.name,
    val audioCodecName: String = AudioCodecPref.AUTO.name,
    val resolutionName: String = ResolutionPref.BEST.name,
    val postProcessModeName: String = AudioPostProcessMode.NONE.name,
    val vocalCutStrength: Float = 0.92f,
    val preserveBass: Boolean = true,
    val stemBalance: Float = 1.0f,
    val midiInstrumentName: String = "PIANO",
    val midiSensitivity: Float = 0.65f,
    val folderId: Long? = null,
    val posX: Float = -1f,
    val posY: Float = -1f,
    val customFormatId: String? = null,
    val isLiveStream: Boolean = false,
    val useAria2c: Boolean = false,
    val statusName: String = DownloadStatus.QUEUED.name,
    val progressPercent: Float = 0f,
    val etaSeconds: Long = -1L,
    val statusLine: String = "Queued",
    val outputFilePath: String? = null,
    val publicUriString: String? = null,
    val fileSizeBytes: Long = 0L,
    val codecSummary: String = "",
    val priorityOrder: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val errorMessage: String? = null
) {
    val platform: SourcePlatform
        get() = runCatching { SourcePlatform.valueOf(platformName) }.getOrDefault(SourcePlatform.GENERIC)

    val mode: DownloadMode
        get() = runCatching { DownloadMode.valueOf(modeName) }.getOrDefault(DownloadMode.VIDEO_AUDIO)

    val videoContainer: VideoContainer
        get() = runCatching { VideoContainer.valueOf(videoContainerName) }.getOrDefault(VideoContainer.AUTO)

    val audioContainer: AudioContainer
        get() = runCatching { AudioContainer.valueOf(audioContainerName) }.getOrDefault(AudioContainer.M4A)

    val videoCodec: VideoCodecPref
        get() = runCatching { VideoCodecPref.valueOf(videoCodecName) }.getOrDefault(VideoCodecPref.AUTO)

    val audioCodec: AudioCodecPref
        get() = runCatching { AudioCodecPref.valueOf(audioCodecName) }.getOrDefault(AudioCodecPref.AUTO)

    val resolution: ResolutionPref
        get() = runCatching { ResolutionPref.valueOf(resolutionName) }.getOrDefault(ResolutionPref.BEST)

    val postProcessMode: AudioPostProcessMode
        get() = runCatching { AudioPostProcessMode.valueOf(postProcessModeName) }.getOrDefault(AudioPostProcessMode.NONE)

    val status: DownloadStatus
        get() = runCatching { DownloadStatus.valueOf(statusName) }.getOrDefault(DownloadStatus.QUEUED)

    val displayCodecLabel: String
        get() = codecSummary.ifBlank {
            val base = when (mode) {
                DownloadMode.AUDIO_ONLY -> {
                    val fmt = if (audioContainer == AudioContainer.AUTO) audioCodec.label else audioContainer.label
                    "Audio • $fmt"
                }
                DownloadMode.VIDEO_ONLY -> {
                    val res = resolution.label.substringBefore(" ")
                    val vc = if (videoCodec == VideoCodecPref.AUTO) videoContainer.label else videoCodec.label
                    "Video • $res • $vc"
                }
                DownloadMode.VIDEO_AUDIO -> {
                    val res = resolution.label.substringBefore(" ")
                    val vc = if (videoCodec == VideoCodecPref.AUTO) videoContainer.label else videoCodec.label
                    "$res • $vc"
                }
            }
            when (postProcessMode) {
                AudioPostProcessMode.NONE -> base
                AudioPostProcessMode.VOCAL_CUT -> "$base • Vocal Cut"
                AudioPostProcessMode.SPLIT_STEMS -> "$base • Vocals+Music"
                AudioPostProcessMode.MIDI_CONVERT -> "MIDI (.mid)"
            }
        }
}
