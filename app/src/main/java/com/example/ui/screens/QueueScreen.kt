package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.db.DownloadEntity
import com.example.data.model.DownloadStatus
import com.example.data.model.MemoryTelemetry
import com.example.data.model.formatDuration
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGradientButton
import com.example.ui.components.LiquidProgressTrack
import com.example.ui.components.MemoryTelemetryCard
import com.example.ui.components.PlatformBadge
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CoralError
import com.example.ui.theme.LocalLiquidExtras
import com.example.ui.theme.MintActive
import com.example.ui.theme.SignalCyan

@Composable
fun QueueScreen(
    queueItems: List<DownloadEntity>,
    memoryTelemetry: MemoryTelemetry,
    activeQueueCount: Int,
    maxQueueLimit: Int,
    runningCount: Int,
    onPauseItem: (Long) -> Unit,
    onResumeItem: (Long) -> Unit,
    onCancelItem: (Long) -> Unit,
    onMoveToFront: (Long) -> Unit,
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit,
    onClearFailed: () -> Unit,
    onGoToCapture: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalLiquidExtras.current

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                MemoryTelemetryCard(
                    telemetry = memoryTelemetry,
                    activeQueueCount = activeQueueCount,
                    maxQueueLimit = maxQueueLimit,
                    runningCount = runningCount
                )
            }

            if (queueItems.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onPauseAll,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, extras.specularTop),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("pause_all_button")
                        ) {
                            Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Pause All", maxLines = 1)
                        }

                        FilledTonalButton(
                            onClick = onResumeAll,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("resume_all_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Resume All", maxLines = 1)
                        }

                        if (queueItems.any { it.status == DownloadStatus.FAILED || it.status == DownloadStatus.CANCELLED }) {
                            Surface(
                                shape = CircleShape,
                                color = extras.glassContainer,
                                border = BorderStroke(1.dp, extras.specularBottom)
                            ) {
                                IconButton(
                                    onClick = onClearFailed,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("clear_failed_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CleaningServices,
                                        contentDescription = "Clear failed downloads"
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (queueItems.isEmpty()) {
                item {
                    EmptyQueueCard(onGoToCapture = onGoToCapture)
                }
            } else {
                items(queueItems, key = { it.id }) { item ->
                    QueueItemCard(
                        item = item,
                        onPause = { onPauseItem(item.id) },
                        onResume = { onResumeItem(item.id) },
                        onCancel = { onCancelItem(item.id) },
                        onMoveToFront = { onMoveToFront(item.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueItemCard(
    item: DownloadEntity,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onMoveToFront: () -> Unit
) {
    val statusColor by animateColorAsState(
        targetValue = when (item.status) {
            DownloadStatus.DOWNLOADING, DownloadStatus.REMUXING -> MintActive
            DownloadStatus.ANALYZING, DownloadStatus.QUEUED -> SignalCyan
            DownloadStatus.PAUSED -> AmberWarn
            DownloadStatus.FAILED, DownloadStatus.CANCELLED -> CoralError
            DownloadStatus.COMPLETED -> MintActive
        },
        label = "queue_status_color"
    )

    LiquidGlassCard(
        cornerRadius = 22.dp,
        highlightAccent = statusColor,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp, 56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center
            ) {
                if (!item.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = item.thumbnailUrl,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    PlatformBadge(platform = item.platform)
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlatformBadge(platform = item.platform)
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.45f)
                    ) {
                        Text(
                            text = item.displayCodecLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (item.status == DownloadStatus.DOWNLOADING || item.status == DownloadStatus.REMUXING) {
            LiquidProgressTrack(
                progress = item.progressPercent / 100f,
                colorStart = SignalCyan,
                colorEnd = MintActive,
                height = 7.dp
            )
        } else if (item.status == DownloadStatus.ANALYZING) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = statusColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = buildString {
                        append(item.statusLine)
                        if (item.etaSeconds > 0 && item.status == DownloadStatus.DOWNLOADING) {
                            append(" • ETA ${formatDuration(item.etaSeconds)}")
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!item.errorMessage.isNullOrBlank()) {
                    Text(
                        text = item.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = CoralError,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (item.status == DownloadStatus.QUEUED) {
                    IconButton(onClick = onMoveToFront, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowUpward,
                            contentDescription = "Prioritize to top of queue"
                        )
                    }
                }

                when (item.status) {
                    DownloadStatus.QUEUED,
                    DownloadStatus.ANALYZING,
                    DownloadStatus.DOWNLOADING,
                    DownloadStatus.REMUXING -> {
                        IconButton(onClick = onPause, modifier = Modifier.size(48.dp)) {
                            Icon(imageVector = Icons.Rounded.Pause, contentDescription = "Pause download")
                        }
                    }
                    DownloadStatus.PAUSED -> {
                        IconButton(onClick = onResume, modifier = Modifier.size(48.dp)) {
                            Icon(imageVector = Icons.Rounded.PlayArrow, contentDescription = "Resume download")
                        }
                    }
                    DownloadStatus.FAILED, DownloadStatus.CANCELLED -> {
                        IconButton(onClick = onResume, modifier = Modifier.size(48.dp)) {
                            Icon(imageVector = Icons.Rounded.Refresh, contentDescription = "Retry download")
                        }
                    }
                    DownloadStatus.COMPLETED -> Unit
                }

                IconButton(onClick = onCancel, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Remove from queue",
                        tint = CoralError
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyQueueCard(onGoToCapture: () -> Unit) {
    LiquidGlassCard(
        cornerRadius = 26.dp,
        highlightAccent = SignalCyan,
        contentPadding = PaddingValues(26.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(SignalCyan.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.DownloadForOffline,
                    contentDescription = null,
                    tint = SignalCyan,
                    modifier = Modifier.size(34.dp)
                )
            }
            Text(
                text = "Queue is Clear",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "Queue up to 100 links from YouTube, Shorts, Live, TikTok, Facebook Reels, or Instagram Reels. RAM Guard adapts active threads smoothly so your device stays fast.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LiquidGradientButton(
                text = "Grab Media Links",
                onClick = onGoToCapture,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("empty_queue_grab_cta")
            )
        }
    }
}
