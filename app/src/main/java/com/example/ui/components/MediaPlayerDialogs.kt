package com.example.ui.components

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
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
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledTonalIconButton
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.R
import com.example.data.db.DownloadEntity
import com.example.data.model.DownloadMode
import com.example.data.model.formatDuration
import com.example.ui.lStr
import com.example.ui.theme.LocalLiquidExtras
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.io.File
import kotlin.math.roundToInt

import com.example.data.model.GpuVendor
import com.example.data.model.MemoryPressureLevel
import com.example.engine.HardwareRenderOptimizer
import android.media.MediaPlayer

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

@Composable
private fun rememberPlayableUri(item: DownloadEntity): Uri {
    return remember(item) {
        val file = item.outputFilePath?.let { File(it) }
        when {
            file != null && file.exists() -> Uri.fromFile(file)
            !item.publicUriString.isNullOrBlank() -> Uri.parse(item.publicUriString)
            else -> Uri.parse(item.url)
        }
    }
}

private enum class EqPreset(val label: String, val gainsNormalized: List<Float>, val bassStrength: Float) {
    FLAT("Flat", listOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f), 0f),
    BASS_BOOST("Bass+", listOf(0.88f, 0.72f, 0.50f, 0.52f, 0.55f), 0.75f),
    POP("Pop", listOf(0.45f, 0.65f, 0.75f, 0.68f, 0.52f), 0.30f),
    ROCK("Rock", listOf(0.78f, 0.62f, 0.42f, 0.68f, 0.80f), 0.45f),
    JAZZ("Jazz", listOf(0.68f, 0.58f, 0.46f, 0.65f, 0.72f), 0.35f),
    VOCAL("Vocal", listOf(0.35f, 0.48f, 0.78f, 0.74f, 0.55f), 0.15f),
    CUSTOM("Custom", listOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f), 0f)
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun VideoPlayerDialog(
    item: DownloadEntity,
    onDismiss: () -> Unit,
    onOpenWith: (DownloadEntity) -> Unit,
    onShare: (DownloadEntity) -> Unit
) {
    val context = LocalContext.current
    val mediaUri = rememberPlayableUri(item)

    // Theater-surface high-contrast dark tokens (always deep obsidian theater)
    val theaterBg = Color(0xFA080D18)
    val theaterCyan = Color(0xFF2BE7FF)
    val theaterMint = Color(0xFF2EE8A5)
    val theaterTextSub = Color(0xFFC5D2E8)

    val speeds = remember { listOf(0.5f, 1.0f, 1.25f, 1.5f, 2.0f) }
    var speedIndex by remember { mutableIntStateOf(1) }
    var isPlaying by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(false) }
    var isFullscreen by remember { mutableStateOf(false) }
    var currentPosMs by remember { mutableStateOf(0L) }
    var durationMs by remember { mutableStateOf((item.durationSec * 1000L).coerceAtLeast(0L)) }

    val exoPlayer = remember(mediaUri) {
        HardwareRenderOptimizer.createOptimizedExoPlayer(
            context = context,
            gpuVendor = GpuVendor.ADRENO,
            pressureLevel = MemoryPressureLevel.OPTIMAL
        ).apply {
            setMediaItem(MediaItem.fromUri(mediaUri))
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (exoPlayer.duration > 0L && exoPlayer.duration != C.TIME_UNSET) {
                    durationMs = exoPlayer.duration
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(exoPlayer) {
        while (isActive) {
            currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            if (exoPlayer.duration > 0L && exoPlayer.duration != C.TIME_UNSET) {
                durationMs = exoPlayer.duration
            }
            delay(250L)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isFullscreen) Modifier.fillMaxSize()
                    else Modifier.padding(horizontal = 12.dp).heightIn(max = 760.dp)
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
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
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("close_player_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close player",
                                tint = Color.White
                            )
                        }
                    }
                }

                // Theater Video Viewport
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
                                player = exoPlayer
                                useController = true
                                setShowFastForwardButton(true)
                                setShowRewindButton(true)
                                layoutParams = FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Pro Seek & Transport Strip
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val safeMax = durationMs.coerceAtLeast(1L).toFloat()
                    Slider(
                        value = currentPosMs.coerceAtMost(durationMs).toFloat(),
                        onValueChange = { exoPlayer.seekTo(it.toLong()) },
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
                            text = formatDuration(durationMs / 1000L),
                            style = MaterialTheme.typography.labelSmall,
                            color = theaterTextSub
                        )
                    }
                }

                // Quick Pro Toolbar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            speedIndex = (speedIndex + 1) % speeds.size
                            exoPlayer.setPlaybackSpeed(speeds[speedIndex])
                        },
                        modifier = Modifier.testTag("video_speed_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Speed,
                            contentDescription = null,
                            tint = theaterCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "${speeds[speedIndex]}x",
                            color = theaterCyan,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }

                    IconButton(
                        onClick = { exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Rounded.Replay10, contentDescription = "-10s", tint = Color.White)
                    }

                    FilledTonalIconButton(
                        onClick = { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = theaterCyan,
                            contentColor = Color(0xFF031820)
                        ),
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("video_play_pause_button")
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play or pause",
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            val maxTarget = if (durationMs > 0L) durationMs else Long.MAX_VALUE
                            exoPlayer.seekTo((exoPlayer.currentPosition + 10_000L).coerceAtMost(maxTarget))
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Rounded.Forward10, contentDescription = "+10s", tint = Color.White)
                    }

                    IconButton(
                        onClick = {
                            isMuted = !isMuted
                            exoPlayer.volume = if (isMuted) 0f else 1f
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("video_mute_button")
                    ) {
                        Icon(
                            imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "Mute",
                            tint = if (isMuted) Color(0xFFFF6E82) else Color.White
                        )
                    }
                }

                // External Real Media Player ("Open With...") & Share Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            exoPlayer.pause()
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

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun AudioPlayerDialog(
    item: DownloadEntity,
    onDismiss: () -> Unit,
    onOpenWith: (DownloadEntity) -> Unit,
    onShare: (DownloadEntity) -> Unit
) {
    val context = LocalContext.current
    val extras = LocalLiquidExtras.current
    val mediaUri = rememberPlayableUri(item)

    val speeds = remember { listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f) }
    var speedIndex by remember { mutableIntStateOf(1) }
    var isPlaying by remember { mutableStateOf(true) }
    var loopEnabled by remember { mutableStateOf(false) }
    var currentPosMs by remember { mutableStateOf(0L) }
    var durationMs by remember { mutableStateOf((item.durationSec * 1000L).coerceAtLeast(0L)) }
    var audioSessionId by remember { mutableIntStateOf(C.AUDIO_SESSION_ID_UNSET) }

    // EQ state
    var showEqPanel by remember { mutableStateOf(true) }
    var eqEnabled by remember { mutableStateOf(true) }
    var selectedPreset by remember { mutableStateOf(EqPreset.FLAT) }
    var eqAvailable by remember { mutableStateOf(false) }
    var minLevelMb by remember { mutableIntStateOf(-1500) }
    var maxLevelMb by remember { mutableIntStateOf(1500) }
    var bandCount by remember { mutableIntStateOf(5) }
    val bandLabels = remember { mutableStateListOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz") }
    val bandSliders = remember { mutableStateListOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f) }
    var bassStrengthNormalized by remember { mutableFloatStateOf(0f) }

    val isMidi = remember(item) { isMidiDownload(item) }
    val midiPlayer = remember(mediaUri, isMidi) {
        if (isMidi) {
            runCatching {
                MediaPlayer().apply {
                    setDataSource(context, mediaUri)
                    prepare()
                    start()
                }
            }.getOrNull()
        } else null
    }

    val exoPlayer = remember(mediaUri, isMidi) {
        if (!isMidi) {
            HardwareRenderOptimizer.createOptimizedExoPlayer(
                context = context,
                gpuVendor = GpuVendor.ADRENO,
                pressureLevel = MemoryPressureLevel.OPTIMAL
            ).apply {
                setMediaItem(MediaItem.fromUri(mediaUri))
                prepare()
                playWhenReady = true
            }
        } else null
    }

    DisposableEffect(exoPlayer, midiPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onAudioSessionIdChanged(id: Int) {
                audioSessionId = id
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val p = exoPlayer ?: return
                if (p.duration > 0L && p.duration != C.TIME_UNSET) {
                    durationMs = p.duration
                }
                if (p.audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
                    audioSessionId = p.audioSessionId
                }
            }
        }
        exoPlayer?.let { p ->
            p.addListener(listener)
            if (p.audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
                audioSessionId = p.audioSessionId
            }
        }
        midiPlayer?.let { mp ->
            durationMs = mp.duration.toLong().coerceAtLeast(0L)
            isPlaying = mp.isPlaying
            audioSessionId = mp.audioSessionId
            mp.setOnCompletionListener { isPlaying = false }
        }
        onDispose {
            exoPlayer?.removeListener(listener)
            exoPlayer?.release()
            runCatching { midiPlayer?.stop() }
            runCatching { midiPlayer?.release() }
        }
    }

    var hardwareEq by remember { mutableStateOf<Equalizer?>(null) }
    var hardwareBass by remember { mutableStateOf<BassBoost?>(null) }

    DisposableEffect(audioSessionId) {
        var eq: Equalizer? = null
        var bass: BassBoost? = null
        if (audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioSessionId != 0) {
            runCatching {
                val createdEq = Equalizer(0, audioSessionId).apply {
                    enabled = eqEnabled
                }
                eq = createdEq
                val numBands = createdEq.numberOfBands.toInt().coerceIn(1, 10)
                val range = createdEq.bandLevelRange
                minLevelMb = range[0].toInt()
                maxLevelMb = range[1].toInt()
                bandCount = numBands
                bandLabels.clear()
                val currentValues = bandSliders.toList()
                bandSliders.clear()
                for (b in 0 until numBands) {
                    val hz = createdEq.getCenterFreq(b.toShort()) / 1000
                    val label = if (hz >= 1000) String.format("%.1fkHz", hz / 1000f) else "${hz}Hz"
                    bandLabels.add(label)
                    val initialNorm = currentValues.getOrElse(b) { 0.5f }
                    bandSliders.add(initialNorm)
                    val targetMb = (minLevelMb + (maxLevelMb - minLevelMb) * initialNorm).roundToInt().toShort()
                    createdEq.setBandLevel(b.toShort(), targetMb)
                }
                eqAvailable = true
            }.onFailure {
                eqAvailable = false
            }

            runCatching {
                bass = BassBoost(0, audioSessionId).apply {
                    enabled = eqEnabled && bassStrengthNormalized > 0.02f
                    if (strengthSupported) {
                        setStrength((bassStrengthNormalized * 1000f).roundToInt().coerceIn(0, 1000).toShort())
                    }
                }
            }
        }
        hardwareEq = eq
        hardwareBass = bass
        onDispose {
            runCatching { eq?.release() }
            runCatching { bass?.release() }
            hardwareEq = null
            hardwareBass = null
        }
    }

    fun applyBandGain(bandIdx: Int, normalized: Float) {
        if (bandIdx in bandSliders.indices) {
            bandSliders[bandIdx] = normalized.coerceIn(0f, 1f)
        }
        hardwareEq?.let { eq ->
            runCatching {
                eq.enabled = eqEnabled
                val level = (minLevelMb + (maxLevelMb - minLevelMb) * normalized.coerceIn(0f, 1f)).roundToInt().toShort()
                eq.setBandLevel(bandIdx.toShort(), level)
            }
        }
    }

    fun applyPreset(preset: EqPreset) {
        selectedPreset = preset
        for (i in 0 until bandCount) {
            val target = preset.gainsNormalized.getOrElse(i) { preset.gainsNormalized.last() }
            applyBandGain(i, target)
        }
        bassStrengthNormalized = preset.bassStrength
        hardwareBass?.let { bass ->
            runCatching {
                bass.enabled = eqEnabled && bassStrengthNormalized > 0.02f
                if (bass.strengthSupported) {
                    bass.setStrength((bassStrengthNormalized * 1000f).roundToInt().coerceIn(0, 1000).toShort())
                }
            }
        }
    }

    LaunchedEffect(exoPlayer, midiPlayer) {
        while (isActive) {
            if (exoPlayer != null) {
                currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                if (exoPlayer.duration > 0L && exoPlayer.duration != C.TIME_UNSET) {
                    durationMs = exoPlayer.duration
                }
                if (exoPlayer.audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioSessionId != exoPlayer.audioSessionId) {
                    audioSessionId = exoPlayer.audioSessionId
                }
            } else if (midiPlayer != null) {
                runCatching {
                    currentPosMs = midiPlayer.currentPosition.toLong().coerceAtLeast(0L)
                    durationMs = midiPlayer.duration.toLong().coerceAtLeast(0L)
                    isPlaying = midiPlayer.isPlaying
                }
            }
            delay(250L)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .heightIn(max = 760.dp),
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_player_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close player",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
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
                    }
                }

                // Seekbar + Time
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val maxSeek = durationMs.coerceAtLeast(1L).toFloat()
                    Slider(
                        value = currentPosMs.coerceAtMost(durationMs).toFloat(),
                        onValueChange = { target ->
                            val targetMs = target.toLong()
                            exoPlayer?.seekTo(targetMs)
                            midiPlayer?.let { runCatching { it.seekTo(targetMs.toInt()) } }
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
                            text = formatDuration(currentPosMs / 1000L),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatDuration(durationMs / 1000L),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Transport Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            loopEnabled = !loopEnabled
                            exoPlayer?.repeatMode = if (loopEnabled) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                            midiPlayer?.isLooping = loopEnabled
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (loopEnabled) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            contentDescription = if (loopEnabled) lStr(R.string.player_loop_on) else lStr(R.string.player_loop_off),
                            tint = if (loopEnabled) extras.accentSecondary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(
                        onClick = {
                            val pos = (currentPosMs - 10_000L).coerceAtLeast(0L)
                            exoPlayer?.seekTo(pos)
                            midiPlayer?.let { runCatching { it.seekTo(pos.toInt()) } }
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Replay10,
                            contentDescription = "-10s",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    FilledTonalIconButton(
                        onClick = {
                            if (exoPlayer != null) {
                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            } else if (midiPlayer != null) {
                                runCatching {
                                    if (midiPlayer.isPlaying) {
                                        midiPlayer.pause()
                                        isPlaying = false
                                    } else {
                                        midiPlayer.start()
                                        isPlaying = true
                                    }
                                }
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
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play or pause",
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            val maxTarget = if (durationMs > 0L) durationMs else Long.MAX_VALUE
                            val target = (currentPosMs + 10_000L).coerceAtMost(maxTarget)
                            exoPlayer?.seekTo(target)
                            midiPlayer?.let { runCatching { it.seekTo(target.toInt()) } }
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Forward10,
                            contentDescription = "+10s",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    TextButton(
                        onClick = {
                            speedIndex = (speedIndex + 1) % speeds.size
                            exoPlayer?.setPlaybackSpeed(speeds[speedIndex])
                        },
                        enabled = !isMidi,
                        modifier = Modifier.testTag("audio_speed_button")
                    ) {
                        Text(
                            text = "${speeds[speedIndex]}x",
                            color = extras.accentPrimary,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }

                // Equalizer & Bass Boost Panel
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
                                checked = eqEnabled,
                                onCheckedChange = { checked ->
                                    eqEnabled = checked
                                    runCatching { hardwareEq?.enabled = checked }
                                    runCatching { hardwareBass?.enabled = checked && bassStrengthNormalized > 0.02f }
                                },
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
                                EqPreset.entries.filter { it != EqPreset.CUSTOM || selectedPreset == EqPreset.CUSTOM }
                                    .forEach { preset ->
                                        val isSel = selectedPreset == preset
                                        FilterChip(
                                            selected = isSel,
                                            onClick = { if (preset != EqPreset.CUSTOM) applyPreset(preset) },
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

                            if (!eqAvailable) {
                                Text(
                                    text = lStr(R.string.player_eq_unavailable),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                for (i in 0 until bandCount.coerceAtMost(bandSliders.size)) {
                                    val norm = bandSliders[i]
                                    val db = ((minLevelMb + (maxLevelMb - minLevelMb) * norm) / 100f).roundToInt()
                                    val dbStr = if (db > 0) "+${db} dB" else "${db} dB"
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = bandLabels.getOrElse(i) { "${i + 1}" },
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = extras.accentPrimary,
                                            modifier = Modifier.width(50.dp)
                                        )
                                        Slider(
                                            value = norm,
                                            enabled = eqEnabled,
                                            onValueChange = { value ->
                                                selectedPreset = EqPreset.CUSTOM
                                                applyBandGain(i, value)
                                            },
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
                                        value = bassStrengthNormalized,
                                        enabled = eqEnabled,
                                        onValueChange = { v ->
                                            selectedPreset = EqPreset.CUSTOM
                                            bassStrengthNormalized = v
                                            hardwareBass?.let { bass ->
                                                runCatching {
                                                    bass.enabled = eqEnabled && v > 0.02f
                                                    if (bass.strengthSupported) {
                                                        bass.setStrength((v * 1000f).roundToInt().coerceIn(0, 1000).toShort())
                                                    }
                                                }
                                            }
                                        },
                                        valueRange = 0f..1f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = extras.accentSecondary,
                                            activeTrackColor = extras.accentSecondary,
                                            inactiveTrackColor = extras.trackBackground
                                        ),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${(bassStrengthNormalized * 100).roundToInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.width(38.dp)
                                    )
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
                            exoPlayer?.pause()
                            runCatching { midiPlayer?.pause() }
                            isPlaying = false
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
