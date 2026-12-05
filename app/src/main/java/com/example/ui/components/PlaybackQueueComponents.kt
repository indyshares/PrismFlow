package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.data.model.formatDuration
import com.example.ui.ActivePlaybackUiState
import com.example.ui.lStr
import com.example.ui.theme.LocalLiquidExtras

@Composable
fun MiniNowPlayingBar(
    playbackState: ActivePlaybackUiState,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPreviousTrack: () -> Unit,
    onNextTrack: () -> Unit,
    onStopClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val item = playbackState.activeItem ?: return
    val extras = LocalLiquidExtras.current
    val progress = if (playbackState.durationMs > 0L) {
        (playbackState.currentPositionMs.toFloat() / playbackState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Surface(
        modifier = modifier
            .widthIn(max = 640.dp)
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onExpand)
            .testTag("mini_player_bar"),
        shape = RoundedCornerShape(22.dp),
        color = extras.glassDock,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(
            1.1.dp,
            Brush.linearGradient(listOf(extras.accentSecondary.copy(alpha = 0.55f), extras.specularBottom))
        ),
        shadowElevation = 12.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    extras.accentPrimary.copy(alpha = 0.28f),
                                    extras.accentSecondary.copy(alpha = 0.28f)
                                )
                            )
                        ),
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
                        Icon(
                            imageVector = if (isAudioDownload(item)) Icons.Rounded.Album else Icons.Rounded.VideoFile,
                            contentDescription = null,
                            tint = extras.accentSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = buildString {
                        if (playbackState.queueItems.size > 1) {
                            append("${playbackState.currentIndex + 1}/${playbackState.queueItems.size}")
                            if (playbackState.folderName.isNotBlank()) {
                                append(" • ${playbackState.folderName}")
                            }
                        } else if (playbackState.folderName.isNotBlank()) {
                            append(playbackState.folderName)
                        }
                        val who = item.uploader.ifBlank { item.platform.displayName }
                        if (who.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append(who)
                        }
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (playbackState.queueItems.size > 1) {
                    IconButton(
                        onClick = onPreviousTrack,
                        enabled = playbackState.hasPrevious || playbackState.currentPositionMs > 3000L,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("mini_prev_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = lStr(R.string.player_previous_track),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("mini_play_pause_button")
                ) {
                    Icon(
                        imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play or pause",
                        tint = extras.accentSecondary,
                        modifier = Modifier.size(26.dp)
                    )
                }

                if (playbackState.queueItems.size > 1) {
                    IconButton(
                        onClick = onNextTrack,
                        enabled = playbackState.hasNext,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("mini_next_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = lStr(R.string.player_next_track),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onStopClose,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("mini_stop_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = lStr(R.string.player_stop_close),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                color = extras.accentSecondary,
                trackColor = extras.trackBackground,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
            )
        }
    }
}

@Composable
fun FolderQueueSection(
    queueItems: List<DownloadEntity>,
    currentIndex: Int,
    folderName: String,
    accentColor: Color,
    isDarkSurface: Boolean,
    textColor: Color,
    subTextColor: Color,
    onJumpToIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (queueItems.size <= 1) return
    var expanded by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = if (isDarkSurface) Color(0xFF10192B) else MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QueueMusic,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = lStr(R.string.player_up_next),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = lStr(R.string.player_folder_queue_label, currentIndex + 1, queueItems.size, folderName),
                            style = MaterialTheme.typography.labelSmall,
                            color = subTextColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                TextButton(onClick = { expanded = !expanded }) {
                    Text(
                        text = if (expanded) "▲" else "▼",
                        color = accentColor
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 190.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    HorizontalDivider(color = accentColor.copy(alpha = 0.2f))
                    queueItems.forEachIndexed { idx, entry ->
                        val isCurrent = idx == currentIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isCurrent) accentColor.copy(alpha = 0.18f)
                                    else Color.Transparent
                                )
                                .clickable { onJumpToIndex(idx) }
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = when {
                                    isCurrent -> Icons.Rounded.GraphicEq
                                    isAudioDownload(entry) -> Icons.Rounded.AudioFile
                                    else -> Icons.Rounded.VideoFile
                                },
                                contentDescription = null,
                                tint = if (isCurrent) accentColor else subTextColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${idx + 1}. ${entry.title}",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                                ),
                                color = if (isCurrent) accentColor else textColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (entry.durationSec > 0L) {
                                Text(
                                    text = formatDuration(entry.durationSec),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = subTextColor
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
