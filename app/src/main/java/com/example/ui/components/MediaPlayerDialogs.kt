package com.example.ui.components

import android.media.MediaPlayer
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.R
import com.example.data.db.DownloadEntity
import com.example.data.model.DownloadMode
import com.example.data.model.formatDuration
import com.example.engine.FolderPlaybackQueue
import com.example.engine.PlaybackAudioFxState
import com.example.engine.PlaybackEqPreset
import com.example.ui.ActivePlaybackUiState
import com.example.ui.lStr
import com.example.ui.theme.LocalLiquidExtras
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.roundToInt

private val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "opus", "flac", "ogg", "wav", "aac", "weba", "mid", "midi")

fun isAudioDownload(item: DownloadEntity): Boolean {
    if (item.mode == DownloadMode.AUDIO_ONLY) return true
    val ext = item.outputFilePath?.substringAfterLast('.', "")?.lowercase().orEmpty()
    return ext in AUDIO_EXTENSIONS
}

fun isMidiDownload(item: DownloadEntity): Boolean {
    val ext = item.outputFilePath?.substringAfterLast('.', "")?.lowercase().orEmpty()
    return ext == "mid" || ext == "midi" || item.audioContainer.ext == "mid"
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun VideoPlayerDialog(
    item: DownloadEntity,
    playbackState: ActivePlaybackUiState,
    player: Player?,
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
    onOpenWith: (DownloadEntity) -> Unit,
    onShare: (DownloadEntity) -> Unit
) {
    // Theater-surface high-contrast dark tokens (always deep obsidian theater)
    val theaterBg = Color(0xFA080D18)
    val theaterCyan = Color(0xFF2BE7FF)
    val theaterMint = Color(0xFF2EE8A5)
    val theaterTextSub = Color(0xFFC5D2E8)

    val speeds = remember { listOf(0.5f, 1.0f, 1.25f, 1.5f, 2.0f) }
    var isFullscreen by remember { mutableStateOf(false) }
    var attachedPlayerView by remember { mutableStateOf<PlayerView?>(null) }

    DisposableEffect(attachedPlayerView, player) {
        attachedPlayerView?.player = player
        onDispose {
            // Detach video surface only; do NOT pause/release the shared MediaSessionService player!
            attachedPlayerView?.player = null
        }
    }

    Dialog(
        onDismissRequest = onMinimize,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isFullscreen) Modifier.fillMaxSize()
                    else Modifier.padding(horizontal = 12.dp).heightIn(max = 790.dp)
                ),
            shape = RoundedCornerShape(if (isFullscreen) 0.dp else 28.dp),
            color = theaterBg,
            border = if (isFullscreen) null else BorderStroke(
                1.2.dp,
                Brush.linearGradient(listOf(Color(0x55FFFFFF), theaterCyan.copy(alpha = 0.45f)))
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (isFullscreen) Modifier.fillMaxSize() else Modifier.verticalScroll(rememberScrollState()))
                    .padding(if (isFullscreen) 12.dp else 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0xFF1A2844),
                                border = BorderStroke(1.dp, theaterCyan.copy(alpha = 0.6f))
                            ) {
                                Text(
                                    text = item.platform.shortTag,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = theaterCyan,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = theaterCyan.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, theaterCyan.copy(alpha = 0.50f))
                            ) {
                                Text(
                                    text = item.displayCodecLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = theaterCyan,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onMinimize,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("video_minimize_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = lStr(R.string.player_minimize_bg),
                                tint = theaterCyan
                            )
                        }
                        IconButton(
                            onClick = { isFullscreen = !isFullscreen },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("video_fullscreen_button")
                        ) {
                            Icon(
                                imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                contentDescription = if (isFullscreen) lStr(R.string.player_exit_fullscreen) else lStr(R.string.player_fullscreen),
                                tint = Color.White
                            )
                        }
                        IconButton(
                            onClick = onStopClose,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("close_player_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = lStr(R.string.player_stop_close),
                                tint = Color.White
                            )
                        }
                    }
                }

                // Theater Video Viewport attached to shared MediaController
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (isFullscreen) Modifier.weight(1f)
                            else Modifier.aspectRatio(16f / 9f)
                        )
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black)
                ) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                this.player = player
                                useController = true
                                setShowFastForwardButton(true)
                                setShowRewindButton(true)
                                setShowPreviousButton(true)
                                setShowNextButton(true)
                                layoutParams = FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                attachedPlayerView = this
                            }
                        },
                        update = { view ->
                            attachedPlayerView = view
                            if (view.player !== player) {
                                view.player = player
                            }
                        },
                        onRelease = { view ->
                            view.player = null
                            if (attachedPlayerView === view) attachedPlayerView = null
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Pro Seek & Transport Strip
                val durationMs = playbackState.durationMs.coerceAtLeast(0L)
                val currentPosMs = playbackState.currentPositionMs.coerceAtLeast(0L)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val safeMax = durationMs.coerceAtLeast(1L).toFloat()
                    Slider(
                        value = currentPosMs.coerceAtMost(durationMs).toFloat(),
                        onValueChange = { onSeekTo(it.toLong()) },
                        valueRange = 0f..safeMax,
                        colors = SliderDefaults.colors(
                            thumbColor = theaterCyan,
                            activeTrackColor = theaterCyan,
                            inactiveTrackColor = Color(0xFF2B3C5E)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatDuration(currentPosMs / 1000L),
                            style = MaterialTheme.typography.labelSmall,
                            color = theaterTextSub
                        )
                        Text(
                            text = lStr(R.string.player_background_audio_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = theaterMint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = formatDuration(durationMs / 1000L),
                            style = MaterialTheme.typography.labelSmall,
                            color = theaterTextSub
                        )
                    }
                }

                // Primary Transport Controls (Prev / -10s / Play-Pause / +10s / Next)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onPreviousTrack,
                        enabled = playbackState.hasPrevious || currentPosMs > 3000L,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("video_prev_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = lStr(R.string.player_previous_track),
                            tint = if (playbackState.hasPrevious || currentPosMs > 3000L) Color.White else Color(0xFF4F6080)
                        )
                    }

                    IconButton(
                        onClick = { onSkipBy(-10_000L) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Rounded.Replay10, contentDescription = "-10s", tint = Color.White)
                    }

                    FilledTonalIconButton(
                        onClick = onTogglePlayPause,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = theaterCyan,
                            contentColor = Color(0xFF031820)
                        ),
                        modifier = Modifier
                            .size(54.dp)
                            .testTag("video_play_pause_button")
                    ) {
                        Icon(
                            imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play or pause",
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    IconButton(
                        onClick = { onSkipBy(10_000L) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Rounded.Forward10, contentDescription = "+10s", tint = Color.White)
                    }

                    IconButton(
                        onClick = onNextTrack,
                        enabled = playbackState.hasNext,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("video_next_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = lStr(R.string.player_next_track),
                            tint = if (playbackState.hasNext) Color.White else Color(0xFF4F6080)
                        )
                    }
                }

                // Secondary Toolbar: Repeat Folder / Speed / Mute
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val repeatIcon = if (playbackState.repeatMode == Player.REPEAT_MODE_ONE) {
                        Icons.Rounded.RepeatOne
                    } else {
                        Icons.Rounded.Repeat
                    }
                    val repeatLabel = when (playbackState.repeatMode) {
                        Player.REPEAT_MODE_ALL -> lStr(R.string.player_repeat_all)
                        Player.REPEAT_MODE_ONE -> lStr(R.string.player_repeat_one)
                        else -> lStr(R.string.player_repeat_off)
                    }
                    val repeatTint = if (playbackState.repeatMode == Player.REPEAT_MODE_OFF) theaterTextSub else theaterMint
                    TextButton(
                        onClick = onCycleRepeatMode,
                        modifier = Modifier.testTag("video_repeat_button")
                    ) {
                        Icon(repeatIcon, contentDescription = null, tint = repeatTint, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(repeatLabel, color = repeatTint, style = MaterialTheme.typography.labelSmall)
                    }

                    TextButton(
                        onClick = {
                            val idx = speeds.indexOfFirst { kotlin.math.abs(it - playbackState.playbackSpeed) < 0.05f }
                            val nextSpeed = speeds[((if (idx >= 0) idx else 1) + 1) % speeds.size]
                            onSetSpeed(nextSpeed)
                        },
                        modifier = Modifier.testTag("video_speed_button")
                    ) {
                        Icon(Icons.Rounded.Speed, contentDescription = null, tint = theaterCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "${playbackState.playbackSpeed}x",
                            color = theaterCyan,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }

                    IconButton(
                        onClick = onToggleMute,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("video_mute_button")
                    ) {
                        Icon(
                            imageVector = if (playbackState.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "Mute",
                            tint = if (playbackState.isMuted) Color(0xFFFF6E82) else Color.White
                        )
                    }
                }

                // Folder Queue Strip ("Up Next in Folder")
                if (!isFullscreen) {
                    FolderQueueSection(
                        queueItems = playbackState.queueItems,
                        currentIndex = playbackState.currentIndex,
                        folderName = playbackState.folderName,
                        accentColor = theaterCyan,
                        isDarkSurface = true,
                        textColor = Color.White,
                        subTextColor = theaterTextSub,
                        onJumpToIndex = onJumpToTrack
                    )
                }

                // External Real Media Player ("Open With...") & Share Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (playbackState.isPlaying) onTogglePlayPause()
                            onOpenWith(item)
                        },
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.2.dp, theaterCyan.copy(alpha = 0.75f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color(0xFF122036),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("player_open_with_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            tint = theaterCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(lStr(R.string.player_open_with), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    LiquidGradientButton(
                        text = lStr(R.string.player_share),
                        icon = Icons.Rounded.Share,
                        colors = listOf(theaterCyan, theaterMint),
                        onClick = { onShare(item) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("player_share_button")
                    )
                }
            }
        }
    }
}

@Composable
fun AudioPlayerDialog(
    item: DownloadEntity,
    playbackState: ActivePlaybackUiState,
    audioFxState: PlaybackAudioFxState,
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
    onToggleEq: (Boolean) -> Unit,
    onBandGainChange: (Int, Float) -> Unit,
    onBassStrengthChange: (Float) -> Unit,
    onApplyPreset: (PlaybackEqPreset) -> Unit,
    onOpenWith: (DownloadEntity) -> Unit,
    onShare: (DownloadEntity) -> Unit
) {
    val context = LocalContext.current
    val extras = LocalLiquidExtras.current
    val isMidi = playbackState.isMidiFallback || isMidiDownload(item)

    // Local MIDI MediaPlayer fallback (ExoPlayer does not decode Standard MIDI files)
    var midiIsPlaying by remember(item.id) { mutableStateOf(true) }
    var midiLoop by remember(item.id) { mutableStateOf(false) }
    var midiPosMs by remember(item.id) { mutableLongStateOf(0L) }
    var midiDurMs by remember(item.id) { mutableLongStateOf((item.durationSec * 1000L).coerceAtLeast(0L)) }

    val midiUri = remember(item) { FolderPlaybackQueue.resolvePlayableUri(item) }
    val midiPlayer = remember(midiUri, isMidi) {
        if (isMidi) {
            runCatching {
                MediaPlayer().apply {
                    setDataSource(context, midiUri)
                    prepare()
                    start()
                }
            }.getOrNull()
        } else null
    }

    DisposableEffect(midiPlayer) {
        midiPlayer?.let { mp ->
            midiDurMs = mp.duration.toLong().coerceAtLeast(0L)
            midiIsPlaying = mp.isPlaying
            mp.setOnCompletionListener { midiIsPlaying = false }
        }
        onDispose {
            runCatching { midiPlayer?.stop() }
            runCatching { midiPlayer?.release() }
        }
    }

    LaunchedEffect(midiPlayer) {
        val mp = midiPlayer ?: return@LaunchedEffect
        while (isActive) {
            runCatching {
                midiPosMs = mp.currentPosition.toLong().coerceAtLeast(0L)
                midiDurMs = mp.duration.toLong().coerceAtLeast(0L)
                midiIsPlaying = mp.isPlaying
            }
            delay(250L)
        }
    }

    val speeds = remember { listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f) }
    var showEqPanel by remember { mutableStateOf(true) }

    val effectivePlaying = if (isMidi) midiIsPlaying else playbackState.isPlaying
    val effectivePosMs = if (isMidi) midiPosMs else playbackState.currentPositionMs
    val effectiveDurMs = if (isMidi) midiDurMs else playbackState.durationMs

    Dialog(
        onDismissRequest = if (isMidi) onStopClose else onMinimize,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .heightIn(max = 790.dp),
            shape = RoundedCornerShape(30.dp),
            color = extras.glassDock,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shadowElevation = 20.dp,
            border = BorderStroke(
                1.2.dp,
                Brush.linearGradient(listOf(extras.specularTop, extras.specularBottom))
            )
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(extras.accentSecondary.copy(alpha = if (extras.isDark) 0.22f else 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = extras.accentSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        PlatformBadge(platform = item.platform)
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = extras.accentSecondary.copy(alpha = if (extras.isDark) 0.18f else 0.12f),
                            border = BorderStroke(1.dp, extras.accentSecondary.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = item.displayCodecLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = extras.accentSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!isMidi) {
                            IconButton(
                                onClick = onMinimize,
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("audio_minimize_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = lStr(R.string.player_minimize_bg),
                                    tint = extras.accentSecondary
                                )
                            }
                        }
                        IconButton(
                            onClick = onStopClose,
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("close_player_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = lStr(R.string.player_stop_close),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Cover Art + Title Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        extras.accentPrimary.copy(alpha = 0.24f),
                                        extras.accentTertiary.copy(alpha = 0.24f)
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
                                imageVector = Icons.Rounded.Album,
                                contentDescription = null,
                                tint = extras.accentSecondary,
                                modifier = Modifier.size(42.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = item.uploader.ifBlank { item.platform.displayName },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!isMidi) {
                            Text(
                                text = lStr(R.string.player_background_audio_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = extras.accentSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Seekbar + Time
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val maxSeek = effectiveDurMs.coerceAtLeast(1L).toFloat()
                    Slider(
                        value = effectivePosMs.coerceAtMost(effectiveDurMs).toFloat(),
                        onValueChange = { target ->
                            val targetMs = target.toLong()
                            if (isMidi) {
                                runCatching { midiPlayer?.seekTo(targetMs.toInt()) }
                            } else {
                                onSeekTo(targetMs)
                            }
                        },
                        valueRange = 0f..maxSeek,
                        colors = SliderDefaults.colors(
                            thumbColor = extras.accentSecondary,
                            activeTrackColor = extras.accentSecondary,
                            inactiveTrackColor = extras.trackBackground
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatDuration(effectivePosMs / 1000L),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatDuration(effectiveDurMs / 1000L),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Primary Transport Controls (Prev / -10s / Play-Pause / +10s / Next)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onPreviousTrack,
                        enabled = !isMidi && (playbackState.hasPrevious || effectivePosMs > 3000L),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("audio_prev_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = lStr(R.string.player_previous_track),
                            tint = if (!isMidi && (playbackState.hasPrevious || effectivePosMs > 3000L)) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                            }
                        )
                    }

                    IconButton(
                        onClick = {
                            if (isMidi) {
                                val pos = (effectivePosMs - 10_000L).coerceAtLeast(0L)
                                runCatching { midiPlayer?.seekTo(pos.toInt()) }
                            } else {
                                onSkipBy(-10_000L)
                            }
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Rounded.Replay10, contentDescription = "-10s", tint = MaterialTheme.colorScheme.onSurface)
                    }

                    FilledTonalIconButton(
                        onClick = {
                            if (isMidi) {
                                midiPlayer?.let { mp ->
                                    runCatching {
                                        if (mp.isPlaying) {
                                            mp.pause()
                                            midiIsPlaying = false
                                        } else {
                                            mp.start()
                                            midiIsPlaying = true
                                        }
                                    }
                                }
                            } else {
                                onTogglePlayPause()
                            }
                        },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = extras.accentSecondary,
                            contentColor = if (extras.isDark) Color(0xFF04140D) else Color.White
                        ),
                        modifier = Modifier
                            .size(58.dp)
                            .testTag("audio_play_pause_button")
                    ) {
                        Icon(
                            imageVector = if (effectivePlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play or pause",
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            if (isMidi) {
                                val maxTarget = if (effectiveDurMs > 0L) effectiveDurMs else Long.MAX_VALUE
                                val target = (effectivePosMs + 10_000L).coerceAtMost(maxTarget)
                                runCatching { midiPlayer?.seekTo(target.toInt()) }
                            } else {
                                onSkipBy(10_000L)
                            }
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Rounded.Forward10, contentDescription = "+10s", tint = MaterialTheme.colorScheme.onSurface)
                    }

                    IconButton(
                        onClick = onNextTrack,
                        enabled = !isMidi && playbackState.hasNext,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("audio_next_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = lStr(R.string.player_next_track),
                            tint = if (!isMidi && playbackState.hasNext) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                            }
                        )
                    }
                }

                // Secondary Row: Repeat Mode + Playback Speed
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isMidi) {
                        TextButton(onClick = {
                            midiLoop = !midiLoop
                            midiPlayer?.isLooping = midiLoop
                        }) {
                            Icon(
                                imageVector = if (midiLoop) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                contentDescription = null,
                                tint = if (midiLoop) extras.accentSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (midiLoop) lStr(R.string.player_loop_on) else lStr(R.string.player_loop_off),
                                color = if (midiLoop) extras.accentSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    } else {
                        val repeatIcon = if (playbackState.repeatMode == Player.REPEAT_MODE_ONE) {
                            Icons.Rounded.RepeatOne
                        } else {
                            Icons.Rounded.Repeat
                        }
                        val repeatLabel = when (playbackState.repeatMode) {
                            Player.REPEAT_MODE_ALL -> lStr(R.string.player_repeat_all)
                            Player.REPEAT_MODE_ONE -> lStr(R.string.player_repeat_one)
                            else -> lStr(R.string.player_repeat_off)
                        }
                        val repeatTint = if (playbackState.repeatMode == Player.REPEAT_MODE_OFF) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            extras.accentSecondary
                        }
                        TextButton(
                            onClick = onCycleRepeatMode,
                            modifier = Modifier.testTag("audio_repeat_button")
                        ) {
                            Icon(repeatIcon, contentDescription = null, tint = repeatTint, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(repeatLabel, color = repeatTint, style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    TextButton(
                        onClick = {
                            val idx = speeds.indexOfFirst { kotlin.math.abs(it - playbackState.playbackSpeed) < 0.05f }
                            val nextSpeed = speeds[((if (idx >= 0) idx else 1) + 1) % speeds.size]
                            onSetSpeed(nextSpeed)
                        },
                        enabled = !isMidi,
                        modifier = Modifier.testTag("audio_speed_button")
                    ) {
                        Text(
                            text = "${playbackState.playbackSpeed}x",
                            color = extras.accentPrimary,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }

                // Folder Queue Strip ("Up Next in Folder")
                if (!isMidi) {
                    FolderQueueSection(
                        queueItems = playbackState.queueItems,
                        currentIndex = playbackState.currentIndex,
                        folderName = playbackState.folderName,
                        accentColor = extras.accentSecondary,
                        isDarkSurface = extras.isDark,
                        textColor = MaterialTheme.colorScheme.onSurface,
                        subTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        onJumpToIndex = onJumpToTrack
                    )
                }

                // Persistent Service Equalizer & Bass Boost Panel
                if (!isMidi) {
                    LiquidGlassCard(
                        cornerRadius = 20.dp,
                        highlightAccent = extras.accentTertiary,
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Equalizer,
                                    contentDescription = null,
                                    tint = extras.accentPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = lStr(R.string.player_eq_title),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Switch(
                                    checked = audioFxState.eqEnabled,
                                    onCheckedChange = onToggleEq,
                                    modifier = Modifier.testTag("audio_eq_switch")
                                )
                                TextButton(onClick = { showEqPanel = !showEqPanel }) {
                                    Text(
                                        text = if (showEqPanel) "▲" else "▼",
                                        color = extras.accentPrimary
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = showEqPanel) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    PlaybackEqPreset.entries
                                        .filter { it != PlaybackEqPreset.CUSTOM || audioFxState.selectedPreset == PlaybackEqPreset.CUSTOM }
                                        .forEach { preset ->
                                            val isSel = audioFxState.selectedPreset == preset
                                            FilterChip(
                                                selected = isSel,
                                                onClick = { if (preset != PlaybackEqPreset.CUSTOM) onApplyPreset(preset) },
                                                shape = RoundedCornerShape(999.dp),
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = extras.accentPrimary.copy(alpha = if (extras.isDark) 0.24f else 0.16f),
                                                    selectedLabelColor = extras.accentPrimary,
                                                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                                                    labelColor = MaterialTheme.colorScheme.onSurface
                                                ),
                                                border = FilterChipDefaults.filterChipBorder(
                                                    enabled = true,
                                                    selected = isSel,
                                                    borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                                                    selectedBorderColor = extras.accentPrimary
                                                ),
                                                label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) }
                                            )
                                        }
                                }

                                if (!audioFxState.eqAvailable) {
                                    Text(
                                        text = lStr(R.string.player_eq_unavailable),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    for (i in 0 until audioFxState.bandCount.coerceAtMost(audioFxState.bandSliders.size)) {
                                        val norm = audioFxState.bandSliders[i]
                                        val db = ((audioFxState.minLevelMb + (audioFxState.maxLevelMb - audioFxState.minLevelMb) * norm) / 100f).roundToInt()
                                        val dbStr = if (db > 0) "+${db} dB" else "${db} dB"
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = audioFxState.bandLabels.getOrElse(i) { "${i + 1}" },
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = extras.accentPrimary,
                                                modifier = Modifier.width(50.dp)
                                            )
                                            Slider(
                                                value = norm,
                                                enabled = audioFxState.eqEnabled,
                                                onValueChange = { value -> onBandGainChange(i, value) },
                                                valueRange = 0f..1f,
                                                colors = SliderDefaults.colors(
                                                    thumbColor = extras.accentPrimary,
                                                    activeTrackColor = extras.accentPrimary,
                                                    inactiveTrackColor = extras.trackBackground
                                                ),
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = dbStr,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.width(44.dp)
                                            )
                                        }
                                    }

                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = lStr(R.string.player_eq_bass),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = extras.accentSecondary,
                                            modifier = Modifier.width(68.dp),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Slider(
                                            value = audioFxState.bassStrength,
                                            enabled = audioFxState.eqEnabled,
                                            onValueChange = onBassStrengthChange,
                                            valueRange = 0f..1f,
                                            colors = SliderDefaults.colors(
                                                thumbColor = extras.accentSecondary,
                                                activeTrackColor = extras.accentSecondary,
                                                inactiveTrackColor = extras.trackBackground
                                            ),
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "${(audioFxState.bassStrength * 100).roundToInt()}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.width(38.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // External Music App ("Open With...") & Share Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (isMidi) {
                                runCatching { midiPlayer?.pause() }
                                midiIsPlaying = false
                            } else if (playbackState.isPlaying) {
                                onTogglePlayPause()
                            }
                            onOpenWith(item)
                        },
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.2.dp, extras.accentSecondary.copy(alpha = 0.75f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("player_open_with_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            tint = extras.accentSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(lStr(R.string.player_open_with), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    LiquidGradientButton(
                        text = lStr(R.string.player_share),
                        icon = Icons.Rounded.Share,
                        onClick = { onShare(item) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("player_share_button")
                    )
                }
            }
        }
    }
}
