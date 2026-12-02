package com.example.engine

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import com.example.data.model.GpuVendor
import com.example.data.model.MemoryPressureLevel

/**
 * Hardware-aware render & playback optimizer specifically tuned for Qualcomm Adreno and ARM Mali SoCs.
 * Prioritizes native C2/OMX hardware decoders and tunes buffer watermarks according to RAM & GPU Guard pressure.
 */
@OptIn(UnstableApi::class)
object HardwareRenderOptimizer {

    fun createOptimizedExoPlayer(
        context: Context,
        gpuVendor: GpuVendor,
        pressureLevel: MemoryPressureLevel
    ): ExoPlayer {
        val codecSelector = MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
            val defaults = MediaCodecSelector.DEFAULT.getDecoderInfos(
                mimeType,
                requiresSecureDecoder,
                requiresTunnelingDecoder
            )
            prioritizeVendorDecoders(defaults, gpuVendor)
        }

        val renderersFactory = DefaultRenderersFactory(context)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
            .setMediaCodecSelector(codecSelector)
            .setEnableDecoderFallback(true)

        val (minBufferMs, maxBufferMs, playbackStartMs) = when (pressureLevel) {
            MemoryPressureLevel.CRITICAL -> Triple(8_000, 18_000, 1_000)
            MemoryPressureLevel.HIGH -> Triple(12_000, 26_000, 1_250)
            else -> Triple(15_000, 45_000, 1_500)
        }

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                minBufferMs,
                maxBufferMs,
                playbackStartMs,
                playbackStartMs * 2
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        return ExoPlayer.Builder(context, renderersFactory)
            .setLoadControl(loadControl)
            .setVideoScalingMode(C.VIDEO_SCALING_MODE_SCALE_TO_FIT)
            .build()
    }

    internal fun prioritizeVendorDecoders(
        decoders: List<MediaCodecInfo>,
        gpuVendor: GpuVendor
    ): List<MediaCodecInfo> {
        if (decoders.size <= 1) return decoders
        return decoders.sortedByDescending { info ->
            val name = info.name.lowercase()
            var score = if (!name.startsWith("c2.android.") && !name.startsWith("omx.google.")) 100 else 0
            score += when (gpuVendor) {
                GpuVendor.ADRENO -> when {
                    name.startsWith("c2.qti.") || name.contains("qcom") -> 50
                    name.startsWith("omx.qcom.") -> 35
                    else -> 0
                }
                GpuVendor.MALI -> when {
                    name.startsWith("c2.mtk.") || name.startsWith("c2.exynos.") || name.startsWith("c2.arm.") -> 50
                    name.startsWith("omx.mtk.") || name.startsWith("omx.exynos.") || name.startsWith("omx.arm.") -> 35
                    else -> 0
                }
                else -> 0
            }
            score
        }
    }
}
