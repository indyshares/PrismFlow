package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.DownloadEntity
import com.example.data.model.MemoryPressureLevel
import com.example.data.model.MemoryTelemetry
import com.example.data.model.SourcePlatform
import com.example.ui.lStr
import com.example.ui.theme.LocalLiquidExtras

@Composable
fun PlatformBadge(platform: SourcePlatform, modifier: Modifier = Modifier) {
    val extras = LocalLiquidExtras.current
    val isDark = extras.isDark
    val badgeColor = when (platform) {
        SourcePlatform.YOUTUBE, SourcePlatform.YOUTUBE_SHORTS, SourcePlatform.YOUTUBE_LIVE ->
            if (isDark) Color(0xFFFF6E84) else Color(0xFFC81E3A)
        SourcePlatform.TIKTOK -> extras.accentPrimary
        SourcePlatform.FACEBOOK -> if (isDark) Color(0xFF6EA8FF) else Color(0xFF1D4ED8)
        SourcePlatform.INSTAGRAM -> if (isDark) Color(0xFFFF6EB4) else Color(0xFFBE185D)
        SourcePlatform.TWITCH -> extras.accentTertiary
        SourcePlatform.SOUNDCLOUD -> if (isDark) Color(0xFFFF9E44) else Color(0xFFC2410C)
        else -> extras.accentPrimary
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = badgeColor.copy(alpha = if (isDark) 0.20f else 0.12f),
        border = BorderStroke(1.dp, badgeColor.copy(alpha = if (isDark) 0.55f else 0.45f))
    ) {
        Text(
            text = platform.shortTag,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = badgeColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun MemoryTelemetryCard(
    telemetry: MemoryTelemetry,
    activeQueueCount: Int,
    maxQueueLimit: Int,
    runningCount: Int,
    modifier: Modifier = Modifier
) {
    val extras = LocalLiquidExtras.current
    val pressureColor by animateColorAsState(
        targetValue = when (telemetry.pressureLevel) {
            MemoryPressureLevel.OPTIMAL -> extras.accentSecondary
            MemoryPressureLevel.MODERATE -> extras.accentPrimary
            MemoryPressureLevel.HIGH -> extras.statusWarn
            MemoryPressureLevel.CRITICAL -> extras.statusError
        },
        label = "pressure_color"
    )

    LiquidGlassCard(
        modifier = modifier,
        cornerRadius = 22.dp,
        highlightAccent = pressureColor,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(pressureColor)
                )
                Icon(
                    imageVector = Icons.Rounded.Memory,
                    contentDescription = "Memory telemetry",
                    tint = pressureColor,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = lStr(R.string.ram_guard_label, telemetry.pressureLevel.label),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = pressureColor.copy(alpha = if (extras.isDark) 0.20f else 0.12f),
                border = BorderStroke(1.dp, pressureColor.copy(alpha = 0.50f))
            ) {
                Text(
                    text = "$activeQueueCount / $maxQueueLimit",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = pressureColor,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        LiquidProgressTrack(
            progress = activeQueueCount.toFloat() / maxQueueLimit.coerceAtLeast(1).toFloat(),
            colorStart = pressureColor,
            colorEnd = extras.accentPrimary,
            height = 7.dp
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = lStr(R.string.free_ram_label, telemetry.availRamMb, telemetry.totalRamMb),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Speed,
                    contentDescription = "Worker threads",
                    tint = extras.accentPrimary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = lStr(R.string.workers_label, runningCount, telemetry.effectiveConcurrency),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = extras.accentPrimary
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val cpuColor = when (telemetry.cpuPressure) {
                MemoryPressureLevel.OPTIMAL -> extras.accentSecondary
                MemoryPressureLevel.MODERATE -> extras.accentPrimary
                MemoryPressureLevel.HIGH -> extras.statusWarn
                MemoryPressureLevel.CRITICAL -> extras.statusError
            }
            val gpuColor = when (telemetry.gpuPressure) {
                MemoryPressureLevel.OPTIMAL -> extras.accentSecondary
                MemoryPressureLevel.MODERATE -> extras.accentPrimary
                MemoryPressureLevel.HIGH -> extras.statusWarn
                MemoryPressureLevel.CRITICAL -> extras.statusError
            }
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(999.dp),
                color = cpuColor.copy(alpha = if (extras.isDark) 0.14f else 0.10f),
                border = BorderStroke(1.dp, cpuColor.copy(alpha = 0.40f))
            ) {
                Text(
                    text = lStr(R.string.guard_cpu_chip, telemetry.cpuLoadPercent, telemetry.cpuPressure.label.substringBefore(" ")),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = cpuColor,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(999.dp),
                color = gpuColor.copy(alpha = if (extras.isDark) 0.14f else 0.10f),
                border = BorderStroke(1.dp, gpuColor.copy(alpha = 0.40f))
            ) {
                Text(
                    text = lStr(R.string.guard_gpu_chip, telemetry.gpuLoadPercent, telemetry.gpuPressure.label.substringBefore(" ")),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = gpuColor,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
fun MediaPlayerDialog(
    item: DownloadEntity,
    playbackState: com.example.ui.ActivePlaybackUiState,
    player: androidx.media3.common.Player?,
    audioFxState: com.example.engine.PlaybackAudioFxState,
    onMinimize: () -> Unit,
    onStopClose: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipBy: (Long) -> Unit,
    onPreviousTrack: () -> Unit,
    onNextTrack: () -> Unit,
    onJumpToTrack: (Int) -> Unit,
    onCycleRepeatMode: () -> Unit,
    onSetSpeed: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onToggleEq: (Boolean) -> Unit,
    onBandGainChange: (Int, Float) -> Unit,
    onBassStrengthChange: (Float) -> Unit,
    onApplyPreset: (com.example.engine.PlaybackEqPreset) -> Unit,
    onOpenWith: (DownloadEntity) -> Unit,
    onShare: (DownloadEntity) -> Unit
) {
    if (isAudioDownload(item)) {
        AudioPlayerDialog(
            item = item,
            playbackState = playbackState,
            audioFxState = audioFxState,
            onMinimize = onMinimize,
            onStopClose = onStopClose,
            onTogglePlayPause = onTogglePlayPause,
            onSeekTo = onSeekTo,
            onSkipBy = onSkipBy,
            onPreviousTrack = onPreviousTrack,
            onNextTrack = onNextTrack,
            onJumpToTrack = onJumpToTrack,
            onCycleRepeatMode = onCycleRepeatMode,
            onSetSpeed = onSetSpeed,
            onToggleEq = onToggleEq,
            onBandGainChange = onBandGainChange,
            onBassStrengthChange = onBassStrengthChange,
            onApplyPreset = onApplyPreset,
            onOpenWith = onOpenWith,
            onShare = onShare
        )
    } else {
        VideoPlayerDialog(
            item = item,
            playbackState = playbackState,
            player = player,
            onMinimize = onMinimize,
            onStopClose = onStopClose,
            onTogglePlayPause = onTogglePlayPause,
            onSeekTo = onSeekTo,
            onSkipBy = onSkipBy,
            onPreviousTrack = onPreviousTrack,
            onNextTrack = onNextTrack,
            onJumpToTrack = onJumpToTrack,
            onCycleRepeatMode = onCycleRepeatMode,
            onSetSpeed = onSetSpeed,
            onToggleMute = onToggleMute,
            onOpenWith = onOpenWith,
            onShare = onShare
        )
    }
}
