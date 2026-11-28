package com.example.ui.components

import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.data.db.DownloadEntity
import com.example.data.model.MemoryPressureLevel
import com.example.data.model.MemoryTelemetry
import com.example.data.model.SourcePlatform
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CoralError
import com.example.ui.theme.LocalLiquidExtras
import com.example.ui.theme.MintActive
import com.example.ui.theme.SignalCyan
import java.io.File

@Composable
fun PlatformBadge(platform: SourcePlatform, modifier: Modifier = Modifier) {
    val badgeColor = when (platform) {
        SourcePlatform.YOUTUBE, SourcePlatform.YOUTUBE_SHORTS, SourcePlatform.YOUTUBE_LIVE -> Color(0xFFFF4D67)
        SourcePlatform.TIKTOK -> SignalCyan
        SourcePlatform.FACEBOOK -> Color(0xFF4C8DFF)
        SourcePlatform.INSTAGRAM -> Color(0xFFE84393)
        SourcePlatform.TWITCH -> Color(0xFFA26BFF)
        SourcePlatform.SOUNDCLOUD -> Color(0xFFFF8822)
        else -> MaterialTheme.colorScheme.primary
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = badgeColor.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f))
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
    val pressureColor by animateColorAsState(
        targetValue = when (telemetry.pressureLevel) {
            MemoryPressureLevel.OPTIMAL -> MintActive
            MemoryPressureLevel.MODERATE -> SignalCyan
            MemoryPressureLevel.HIGH -> AmberWarn
            MemoryPressureLevel.CRITICAL -> CoralError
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
                    text = "RAM Guard • ${telemetry.pressureLevel.label}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = pressureColor.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, pressureColor.copy(alpha = 0.4f))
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
            colorEnd = SignalCyan,
            height = 7.dp
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Free RAM ${telemetry.availRamMb} / ${telemetry.totalRamMb} MB",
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
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Workers $runningCount/${telemetry.effectiveConcurrency}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun MediaPlayerDialog(
    item: DownloadEntity,
    onDismiss: () -> Unit,
    onShare: (DownloadEntity) -> Unit
) {
    val context = LocalContext.current
    val extras = LocalLiquidExtras.current
    val mediaUri = remember(item) {
        val file = item.outputFilePath?.let { File(it) }
        when {
            file != null && file.exists() -> Uri.fromFile(file)
            !item.publicUriString.isNullOrBlank() -> Uri.parse(item.publicUriString)
            else -> Uri.parse(item.url)
        }
    }

    val exoPlayer = remember(mediaUri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(mediaUri))
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(28.dp),
            color = extras.glassDock,
            border = BorderStroke(
                1.dp,
                Brush.linearGradient(listOf(extras.specularTop, extras.specularBottom))
            )
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = item.displayCodecLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_player_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close player"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black)
                ) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                player = exoPlayer
                                useController = true
                                layoutParams = FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            }
                        },
                        modifier = Modifier.matchParentSize()
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                LiquidGradientButton(
                    text = "Share / Open With",
                    icon = Icons.Rounded.Share,
                    onClick = { onShare(item) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("player_share_button")
                )
            }
        }
    }
}
