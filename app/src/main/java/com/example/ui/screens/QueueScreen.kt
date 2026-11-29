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
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.db.DownloadEntity
import com.example.data.model.DownloadStatus
import com.example.data.model.MemoryTelemetry
import com.example.data.model.formatDuration
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGradientButton
import com.example.ui.components.LiquidProgressTrack
import com.example.ui.components.MemoryTelemetryCard
import com.example.ui.components.PlatformBadge
import com.example.ui.lStr
import com.example.ui.theme.LocalLiquidExtras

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
                            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = extras.glassContainer,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("pause_all_button")
                        ) {
                            Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(lStr(R.string.action_pause_all), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        FilledTonalButton(
                            onClick = onResumeAll,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("resume_all_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(lStr(R.string.action_resume_all), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        if (queueItems.any { it.status == DownloadStatus.FAILED || it.status == DownloadStatus.CANCELLED }) {
                            Surface(
                                shape = CircleShape,
                                color = extras.glassContainer,
                                border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                IconButton(
                                    onClick = onClearFailed,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("clear_failed_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CleaningServices,
                                        contentDescription = "Clear failed downloads",
                                        tint = MaterialTheme.colorScheme.onSurface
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
    val extras = LocalLiquidExtras.current
    val statusColor by animateColorAsState(
        targetValue = when (item.status) {
            DownloadStatus.DOWNLOADING, DownloadStatus.REMUXING -> extras.accentSecondary
            DownloadStatus.ANALYZING, DownloadStatus.QUEUED -> extras.accentPrimary
            DownloadStatus.PAUSED -> extras.statusWarn
            DownloadStatus.FAILED, DownloadStatus.CANCELLED -> extras.statusError
            DownloadStatus.COMPLETED -> extras.accentSecondary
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
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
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

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        PlatformBadge(platform = item.platform)
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = item.displayCodecLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (item.status == DownloadStatus.DOWNLOADING || item.status == DownloadStatus.REMUXING) {
                        Text(
                            text = "${item.progressPercent.toInt()}%",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = statusColor
                        )
                    }
                }

                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (item.status == DownloadStatus.DOWNLOADING || item.status == DownloadStatus.REMUXING) {
            LiquidProgressTrack(
                progress = item.progressPercent / 100f,
                colorStart = extras.accentPrimary,
                colorEnd = extras.accentSecondary,
                height = 7.dp
            )
        } else if (item.status == DownloadStatus.ANALYZING) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = statusColor,
                trackColor = extras.trackBackground
            )
        }

        // Full Status Text cleanly placed BELOW progress bar so nothing truncates next to buttons
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("queue_item_status_block"),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = buildString {
                    append(item.statusLine)
                    if (item.etaSeconds > 0 && item.status == DownloadStatus.DOWNLOADING) {
                        append(" • ETA ${formatDuration(item.etaSeconds)}")
                    }
                },
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = statusColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!item.errorMessage.isNullOrBlank()) {
                Text(
                    text = item.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = extras.statusError,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (item.status == DownloadStatus.QUEUED) {
                IconButton(onClick = onMoveToFront, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowUpward,
                        contentDescription = "Prioritize to top of queue",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            when (item.status) {
                DownloadStatus.QUEUED,
                DownloadStatus.ANALYZING,
                DownloadStatus.DOWNLOADING,
                DownloadStatus.REMUXING -> {
                    IconButton(onClick = onPause, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Pause,
                            contentDescription = "Pause download",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                DownloadStatus.PAUSED -> {
                    IconButton(onClick = onResume, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Resume download",
                            tint = extras.accentSecondary
                        )
                    }
                }
                DownloadStatus.FAILED, DownloadStatus.CANCELLED -> {
                    IconButton(onClick = onResume, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Retry download",
                            tint = extras.accentPrimary
                        )
                    }
                }
                DownloadStatus.COMPLETED -> Unit
            }

            IconButton(onClick = onCancel, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Remove from queue",
                    tint = extras.statusError
                )
            }
        }
    }
}

@Composable
private fun EmptyQueueCard(onGoToCapture: () -> Unit) {
    val extras = LocalLiquidExtras.current
    LiquidGlassCard(
        cornerRadius = 26.dp,
        highlightAccent = extras.accentPrimary,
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
                    .background(extras.accentPrimary.copy(alpha = if (extras.isDark) 0.18f else 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.DownloadForOffline,
                    contentDescription = null,
                    tint = extras.accentPrimary,
                    modifier = Modifier.size(34.dp)
                )
            }
            Text(
                text = lStr(R.string.empty_queue_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = lStr(R.string.empty_queue_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LiquidGradientButton(
                text = lStr(R.string.empty_queue_cta),
                onClick = onGoToCapture,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("empty_queue_grab_cta")
            )
        }
    }
}
