package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.GridView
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.example.ui.QueueViewMode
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
    viewMode: QueueViewMode,
    onViewModeChange: (QueueViewMode) -> Unit,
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

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val gridColumns = if (maxWidth >= 600.dp) 3 else 2
        val activeColumns = if (viewMode == QueueViewMode.GRID && queueItems.isNotEmpty()) gridColumns else 1

        LazyVerticalGrid(
            columns = GridCells.Fixed(activeColumns),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "ram_telemetry_card", span = { GridItemSpan(maxLineSpan) }) {
                MemoryTelemetryCard(
                    telemetry = memoryTelemetry,
                    activeQueueCount = activeQueueCount,
                    maxQueueLimit = maxQueueLimit,
                    runningCount = runningCount
                )
            }

            if (queueItems.isNotEmpty()) {
                item(key = "queue_view_bar", span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = lStr(R.string.queue_items_header, queueItems.size),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        )

                        QueueViewToggle(
                            viewMode = viewMode,
                            onSelect = onViewModeChange
                        )
                    }
                }

                item(key = "queue_bulk_actions", span = { GridItemSpan(maxLineSpan) }) {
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
                item(key = "empty_queue_card", span = { GridItemSpan(maxLineSpan) }) {
                    EmptyQueueCard(onGoToCapture = onGoToCapture)
                }
            } else {
                items(queueItems, key = { it.id }) { item ->
                    if (viewMode == QueueViewMode.GRID) {
                        QueueItemGridCard(
                            item = item,
                            onPause = { onPauseItem(item.id) },
                            onResume = { onResumeItem(item.id) },
                            onCancel = { onCancelItem(item.id) }
                        )
                    } else {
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
}

@Composable
private fun QueueViewToggle(
    viewMode: QueueViewMode,
    onSelect: (QueueViewMode) -> Unit
) {
    val extras = LocalLiquidExtras.current
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = extras.glassContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            QueueViewToggleButton(
                selected = viewMode == QueueViewMode.LIST,
                icon = Icons.AutoMirrored.Rounded.ViewList,
                label = lStr(R.string.view_mode_list),
                onClick = { onSelect(QueueViewMode.LIST) },
                testTag = "queue_view_list"
            )
            QueueViewToggleButton(
                selected = viewMode == QueueViewMode.GRID,
                icon = Icons.Rounded.GridView,
                label = lStr(R.string.view_mode_grid),
                onClick = { onSelect(QueueViewMode.GRID) },
                testTag = "queue_view_grid"
            )
        }
    }
}

@Composable
private fun QueueViewToggleButton(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String
) {
    val extras = LocalLiquidExtras.current
    Surface(
        modifier = Modifier
            .height(40.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(999.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, extras.accentPrimary.copy(alpha = 0.7f)) else null
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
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
private fun QueueItemGridCard(
    item: DownloadEntity,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit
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
        label = "grid_status_color"
    )

    LiquidGlassCard(
        cornerRadius = 20.dp,
        highlightAccent = statusColor,
        contentPadding = PaddingValues(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("queue_grid_card_${item.id}")
    ) {
        // 16:9-style fixed banner thumbnail with crisp overlaid platform badge & progress %
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .clip(RoundedCornerShape(13.dp))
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

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0x40050912), Color.Transparent, Color(0x99050912))
                        )
                    )
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlatformBadge(platform = item.platform)

                if (item.status == DownloadStatus.DOWNLOADING || item.status == DownloadStatus.REMUXING) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xDF08101E),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.65f))
                    ) {
                        Text(
                            text = "${item.progressPercent.toInt()}%",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Consistent 2-line title so adjacent cards never become uneven
        Text(
            text = item.title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        // Single-line codec tag
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.50f))
        ) {
            Text(
                text = item.displayCodecLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }

        // Fixed 6.dp progress slot so grid rows remain cleanly aligned
        when {
            item.status == DownloadStatus.DOWNLOADING || item.status == DownloadStatus.REMUXING -> {
                LiquidProgressTrack(
                    progress = item.progressPercent / 100f,
                    colorStart = extras.accentPrimary,
                    colorEnd = extras.accentSecondary,
                    height = 6.dp
                )
            }
            item.status == DownloadStatus.ANALYZING -> {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = statusColor,
                    trackColor = extras.trackBackground
                )
            }
            item.status == DownloadStatus.PAUSED && item.progressPercent > 0f -> {
                LiquidProgressTrack(
                    progress = item.progressPercent / 100f,
                    colorStart = statusColor.copy(alpha = 0.7f),
                    colorEnd = statusColor,
                    height = 6.dp
                )
            }
            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(extras.trackBackground)
                )
            }
        }

        // Full status text cleanly positioned below the progress bar (2 lines fixed height)
        val gridStatusText = if (!item.errorMessage.isNullOrBlank()) {
            item.errorMessage
        } else {
            buildString {
                append(item.statusLine)
                if (item.etaSeconds > 0 && item.status == DownloadStatus.DOWNLOADING) {
                    append(" • ${formatDuration(item.etaSeconds)}")
                }
            }
        }
        Text(
            text = gridStatusText,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (!item.errorMessage.isNullOrBlank()) extras.statusError else statusColor,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        // Clean symmetric 2-button bar with 48.dp touch targets that never clips on compact phones
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val (primaryIcon, primaryDesc, primaryTint, primaryAction) = when (item.status) {
                DownloadStatus.PAUSED -> Quad(Icons.Rounded.PlayArrow, "Resume download", extras.accentSecondary, onResume)
                DownloadStatus.FAILED, DownloadStatus.CANCELLED -> Quad(Icons.Rounded.Refresh, "Retry download", extras.accentPrimary, onResume)
                else -> Quad(Icons.Rounded.Pause, "Pause download", MaterialTheme.colorScheme.onSurface, onPause)
            }

            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = primaryAction),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = primaryIcon,
                        contentDescription = primaryDesc,
                        tint = primaryTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onCancel),
                shape = RoundedCornerShape(14.dp),
                color = extras.statusError.copy(alpha = if (extras.isDark) 0.16f else 0.10f),
                border = BorderStroke(1.dp, extras.statusError.copy(alpha = 0.45f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Remove from queue",
                        tint = extras.statusError,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)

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
