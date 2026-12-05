package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Forward5
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay5
import androidx.compose.material.icons.rounded.Rotate90DegreesCw
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.db.DownloadEntity
import com.example.data.db.LibraryFolderEntity
import com.example.data.model.DownloadMode
import com.example.data.model.formatDuration
import com.example.engine.AudioLayer
import com.example.engine.CutterSegment
import com.example.engine.EditorAspectRatio
import com.example.engine.EditorOutputFormat
import com.example.engine.EditorVideoFilter
import com.example.engine.MediaEditorEngine
import com.example.engine.TextLayer
import com.example.engine.TimelineClip
import com.example.ui.CutterNamingMode
import com.example.ui.StudioEditorTab
import com.example.ui.StudioEditorUiState
import com.example.ui.components.LibraryBrowserSheetContent
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGradientButton
import com.example.ui.lStr
import com.example.ui.theme.LocalLiquidExtras
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class TimelineToolDrawer {
    NONE,
    TRIM,
    SPEED,
    VOLUME,
    FILTER,
    RATIO,
    AUDIO_LAYER,
    TEXT_LAYER
}

private enum class PickerTarget {
    MAIN_REPLACE,
    MAIN_APPEND,
    AUDIO_LAYER
}

private fun toMediaUri(sourcePathOrUri: String): Uri =
    if (sourcePathOrUri.startsWith("content://") || sourcePathOrUri.startsWith("file://")) {
        Uri.parse(sourcePathOrUri)
    } else {
        Uri.fromFile(File(sourcePathOrUri))
    }

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@OptIn(UnstableApi::class)
@Composable
fun StudioEditorScreen(
    state: StudioEditorUiState,
    completedItems: List<DownloadEntity>,
    folders: List<LibraryFolderEntity> = emptyList(),
    initialCutterMode: Boolean,
    onSelectTab: (StudioEditorTab) -> Unit,
    onLoadLibraryItem: (DownloadEntity, Boolean, Boolean) -> Unit,
    onLoadLocalUri: (Uri, Boolean, Boolean) -> Unit,
    onSelectClip: (String) -> Unit,
    onMoveClipOrder: (String, Int) -> Unit,
    onUndoTimeline: () -> Unit,
    onSplitAtPlayhead: (Long) -> Unit,
    onDeleteSelectedClip: () -> Unit,
    onUpdateSelectedClip: ((TimelineClip) -> TimelineClip) -> Unit,
    onAddLibraryAudioLayer: (DownloadEntity, Long) -> Unit,
    onAddLocalAudioLayer: (Uri, Long) -> Unit,
    onSelectAudioLayer: (String?) -> Unit,
    onMoveAudioLayerStart: (String, Long, Boolean) -> Unit,
    onMoveAudioLayerOrder: (String, Int) -> Unit,
    onUpdateAudioLayer: ((AudioLayer) -> AudioLayer) -> Unit,
    onSplitAudioLayer: (Long) -> Unit,
    onDeleteAudioLayer: () -> Unit,
    onAddTextLayer: (String, Long) -> Unit,
    onSelectTextLayer: (String?) -> Unit,
    onUpdateTextLayer: ((TextLayer) -> TextLayer) -> Unit,
    onMoveTextWindow: (String, Long, Boolean) -> Unit,
    onMoveTextCanvas: (String, Float, Float) -> Unit,
    onDeleteTextLayer: () -> Unit,
    onAspectRatioChange: (EditorAspectRatio) -> Unit,
    onOutputFormatChange: (EditorOutputFormat) -> Unit,
    onRunVocalCut: () -> Unit,
    onExportTimeline: (String?) -> Unit,
    onAddCutterSplit: (Long) -> Unit,
    onAutoDetectSilence: () -> Unit,
    onSplitEqualParts: (Int) -> Unit,
    onCutterNamingModeChange: (CutterNamingMode) -> Unit,
    onCutterBulkNamesChange: (String) -> Unit,
    onApplyBulkCutterNames: () -> Unit,
    onLoadCurrentNamesToBulk: () -> Unit,
    onAutoSplitToMatchBulkCount: () -> Unit,
    onRenameCutterSegment: (String, String) -> Unit,
    onToggleCutterSegmentAudioOnly: (String) -> Unit,
    onUpdateCutterSegment: (String, String, Long, Long) -> Unit,
    onDeleteCutterSegment: (String) -> Unit,
    onCutterFolderNameChange: (String) -> Unit,
    onCutterOutputFormatChange: (EditorOutputFormat) -> Unit,
    onExportCutterBatch: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val extras = LocalLiquidExtras.current

    LaunchedEffect(initialCutterMode) {
        onSelectTab(if (initialCutterMode) StudioEditorTab.BATCH_CUTTER else StudioEditorTab.TIMELINE)
    }

    var showSourcePickerSheet by remember { mutableStateOf(false) }
    var pickerTarget by remember { mutableStateOf(PickerTarget.MAIN_REPLACE) }
    var activeDrawer by rememberSaveable { mutableStateOf(TimelineToolDrawer.NONE) }
    var zoomFactor by rememberSaveable { mutableIntStateOf(1) }
    var showExportDialog by remember { mutableStateOf(false) }
    var exportNameDraft by remember { mutableStateOf("") }
    var showEqualPartsDialog by remember { mutableStateOf(false) }
    var equalPartsInput by remember { mutableStateOf("10") }
    var editingSegment by remember { mutableStateOf<CutterSegment?>(null) }

    var showTextDialog by remember { mutableStateOf(false) }
    var editingTextId by remember { mutableStateOf<String?>(null) }
    var textDialogDraft by remember { mutableStateOf("") }

    val exoPlayer = remember(context) { ExoPlayer.Builder(context).build() }
    val audioLayerPlayers = remember { mutableStateMapOf<String, ExoPlayer>() }

    var isPlaying by remember { mutableStateOf(false) }
    var playheadMs by remember { mutableStateOf(0L) }
    var segmentPreviewEndMs by remember { mutableStateOf<Long?>(null) }
    var loadedMainSource by remember { mutableStateOf<String?>(null) }

    val selectedClip = remember(state.clips, state.selectedClipId) {
        state.clips.firstOrNull { it.id == state.selectedClipId } ?: state.clips.firstOrNull()
    }
    val selectedAudioLayer = remember(state.audioLayers, state.selectedAudioLayerId) {
        state.audioLayers.firstOrNull { it.id == state.selectedAudioLayerId }
    }
    val selectedTextLayer = remember(state.textLayers, state.selectedTextLayerId) {
        state.textLayers.firstOrNull { it.id == state.selectedTextLayerId }
    }

    val totalTimelineMs = remember(state.clips, state.audioLayers, state.textLayers, state.sourceDurationMs, state.activeTab) {
        if (state.activeTab == StudioEditorTab.BATCH_CUTTER) {
            state.sourceDurationMs.coerceAtLeast(1000L)
        } else {
            MediaEditorEngine.totalTimelineDurationMs(state.clips, state.audioLayers, state.textLayers)
        }
    }

    val latestState by rememberUpdatedState(state)
    val latestPlayheadMs by rememberUpdatedState(playheadMs)
    val latestTotalMs by rememberUpdatedState(totalTimelineMs)

    val devicePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            when (pickerTarget) {
                PickerTarget.MAIN_REPLACE -> {
                    onLoadLocalUri(uri, state.activeTab == StudioEditorTab.BATCH_CUTTER, false)
                }
                PickerTarget.MAIN_APPEND -> {
                    onLoadLocalUri(uri, false, true)
                }
                PickerTarget.AUDIO_LAYER -> {
                    onAddLocalAudioLayer(uri, playheadMs)
                    activeDrawer = TimelineToolDrawer.AUDIO_LAYER
                }
            }
        }
    }

    fun openPicker(target: PickerTarget) {
        pickerTarget = target
        showSourcePickerSheet = true
    }

    // Current playback slice in TIMELINE mode or full file in BATCH_CUTTER mode
    val currentSlice = remember(state.clips, playheadMs, state.activeTab) {
        if (state.activeTab == StudioEditorTab.TIMELINE) {
            MediaEditorEngine.resolveTimelinePlaybackSlice(state.clips, playheadMs)
        } else {
            null
        }
    }

    val activePlaySource = remember(state.sourcePathOrUri, currentSlice?.clip?.sourcePathOrUri, state.activeTab) {
        if (state.activeTab == StudioEditorTab.TIMELINE && currentSlice != null) {
            currentSlice.clip.sourcePathOrUri
        } else {
            state.sourcePathOrUri
        }
    }

    val activeClipForPreview = currentSlice?.clip ?: selectedClip

    LaunchedEffect(activePlaySource, state.activeTab) {
        if (activePlaySource.isNullOrBlank()) {
            loadedMainSource = null
            return@LaunchedEffect
        }
        if (loadedMainSource != activePlaySource) {
            loadedMainSource = activePlaySource
            exoPlayer.setMediaItem(MediaItem.fromUri(toMediaUri(activePlaySource)))
            exoPlayer.prepare()
            val seekTarget = if (state.activeTab == StudioEditorTab.TIMELINE && currentSlice != null) {
                currentSlice.sourcePositionMs
            } else {
                playheadMs.coerceAtLeast(0L)
            }
            exoPlayer.seekTo(seekTarget)
            exoPlayer.playWhenReady = isPlaying
        }
    }

    LaunchedEffect(activeClipForPreview?.speed, activeClipForPreview?.volume, state.activeTab) {
        if (state.activeTab == StudioEditorTab.TIMELINE && activeClipForPreview != null) {
            exoPlayer.setPlaybackSpeed(activeClipForPreview.speed.coerceIn(0.25f, 4.0f))
            exoPlayer.volume = activeClipForPreview.volume.coerceIn(0f, 1.5f)
        } else {
            exoPlayer.setPlaybackSpeed(1.0f)
            exoPlayer.volume = 1.0f
        }
    }

    // Manage ExoPlayer pool for overlay audio layers
    LaunchedEffect(state.audioLayers.map { it.id to it.sourcePathOrUri }) {
        val currentIds = state.audioLayers.map { it.id }.toSet()
        val staleIds = audioLayerPlayers.keys.filter { it !in currentIds }
        staleIds.forEach { id ->
            audioLayerPlayers.remove(id)?.release()
        }
        state.audioLayers.forEach { layer ->
            if (!audioLayerPlayers.containsKey(layer.id)) {
                val p = ExoPlayer.Builder(context).build().apply {
                    setMediaItem(MediaItem.fromUri(toMediaUri(layer.sourcePathOrUri)))
                    prepare()
                    playWhenReady = false
                }
                audioLayerPlayers[layer.id] = p
            }
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && latestState.activeTab == StudioEditorTab.BATCH_CUTTER) {
                    isPlaying = false
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
            audioLayerPlayers.values.forEach { it.release() }
            audioLayerPlayers.clear()
        }
    }

    fun syncAudioLayersAt(posMs: Long, playing: Boolean) {
        val st = latestState
        if (!playing || st.activeTab != StudioEditorTab.TIMELINE) {
            audioLayerPlayers.values.forEach { p ->
                if (p.isPlaying) p.pause()
            }
            return
        }
        st.audioLayers.forEach { layer ->
            val p = audioLayerPlayers[layer.id] ?: return@forEach
            p.volume = if (layer.isMuted) 0f else layer.volume.coerceIn(0f, 1.5f)
            p.setPlaybackSpeed(layer.speed.coerceIn(0.25f, 4.0f))
            val inWindow = !layer.isMuted && posMs in layer.timelineStartMs until layer.timelineEndMs
            if (inWindow) {
                val offsetEff = (posMs - layer.timelineStartMs).coerceAtLeast(0L)
                val expectedSrc = (layer.trimStartMs + (offsetEff * layer.speed).toLong())
                    .coerceIn(layer.trimStartMs, layer.trimEndMs)
                if (abs(p.currentPosition - expectedSrc) > 220L) {
                    p.seekTo(expectedSrc)
                }
                if (!p.isPlaying) {
                    p.play()
                }
            } else if (p.isPlaying) {
                p.pause()
            }
        }
    }

    // Master playback sync loop
    LaunchedEffect(isPlaying, state.activeTab) {
        if (!isPlaying) {
            exoPlayer.pause()
            syncAudioLayersAt(latestPlayheadMs, playing = false)
            return@LaunchedEffect
        }

        while (isPlaying) {
            val st = latestState
            if (st.activeTab == StudioEditorTab.BATCH_CUTTER) {
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                playheadMs = pos
                val previewEnd = segmentPreviewEndMs
                if (previewEnd != null && pos >= previewEnd) {
                    exoPlayer.pause()
                    isPlaying = false
                    segmentPreviewEndMs = null
                }
            } else {
                val slice = MediaEditorEngine.resolveTimelinePlaybackSlice(st.clips, latestPlayheadMs)
                if (slice == null) {
                    isPlaying = false
                } else {
                    val clip = slice.clip
                    val speedSafe = clip.speed.coerceIn(0.25f, 4.0f)
                    val exoPos = exoPlayer.currentPosition.coerceAtLeast(0L)
                    val globalPos = if (loadedMainSource == clip.sourcePathOrUri) {
                        val relEff = ((exoPos - clip.trimStartMs).coerceAtLeast(0L).toDouble() / speedSafe).toLong()
                        (slice.clipTimelineStartMs + relEff).coerceIn(slice.clipTimelineStartMs, slice.clipTimelineEndMs)
                    } else {
                        (latestPlayheadMs + 60L).coerceAtMost(latestTotalMs)
                    }
                    playheadMs = globalPos
                    syncAudioLayersAt(globalPos, playing = true)

                    val clipEnded = (loadedMainSource == clip.sourcePathOrUri && exoPos >= clip.trimEndMs - 45L) ||
                        exoPlayer.playbackState == Player.STATE_ENDED
                    if (clipEnded) {
                        if (slice.clipIndex < st.clips.lastIndex) {
                            val nextStart = slice.clipTimelineEndMs + 12L
                            val nextSlice = MediaEditorEngine.resolveTimelinePlaybackSlice(st.clips, nextStart)
                            playheadMs = nextStart
                            if (nextSlice != null) {
                                if (loadedMainSource != nextSlice.clip.sourcePathOrUri) {
                                    loadedMainSource = nextSlice.clip.sourcePathOrUri
                                    exoPlayer.setMediaItem(MediaItem.fromUri(toMediaUri(nextSlice.clip.sourcePathOrUri)))
                                    exoPlayer.prepare()
                                }
                                exoPlayer.setPlaybackSpeed(nextSlice.clip.speed.coerceIn(0.25f, 4.0f))
                                exoPlayer.volume = nextSlice.clip.volume.coerceIn(0f, 1.5f)
                                exoPlayer.seekTo(nextSlice.sourcePositionMs)
                                exoPlayer.play()
                            }
                        } else {
                            // If audio or text layers extend beyond clips, stop cleanly at clip end or advance to max
                            if (globalPos >= latestTotalMs - 80L) {
                                exoPlayer.pause()
                                isPlaying = false
                                syncAudioLayersAt(latestTotalMs, playing = false)
                            } else {
                                exoPlayer.pause()
                                val stepped = (latestPlayheadMs + 60L).coerceAtMost(latestTotalMs)
                                playheadMs = stepped
                                syncAudioLayersAt(stepped, playing = true)
                                if (stepped >= latestTotalMs) {
                                    isPlaying = false
                                }
                            }
                        }
                    } else if (!exoPlayer.isPlaying && exoPlayer.playbackState != Player.STATE_BUFFERING) {
                        exoPlayer.play()
                    }
                }
            }
            delay(60L)
        }
    }

    fun seekToMs(targetMs: Long) {
        val clamped = targetMs.coerceIn(0L, totalTimelineMs)
        playheadMs = clamped
        segmentPreviewEndMs = null
        if (state.activeTab == StudioEditorTab.TIMELINE) {
            val slice = MediaEditorEngine.resolveTimelinePlaybackSlice(state.clips, clamped)
            if (slice != null) {
                if (loadedMainSource != slice.clip.sourcePathOrUri) {
                    loadedMainSource = slice.clip.sourcePathOrUri
                    exoPlayer.setMediaItem(MediaItem.fromUri(toMediaUri(slice.clip.sourcePathOrUri)))
                    exoPlayer.prepare()
                }
                exoPlayer.setPlaybackSpeed(slice.clip.speed.coerceIn(0.25f, 4.0f))
                exoPlayer.volume = slice.clip.volume.coerceIn(0f, 1.5f)
                exoPlayer.seekTo(slice.sourcePositionMs)
            }
            syncAudioLayersAt(clamped, playing = isPlaying)
        } else {
            exoPlayer.seekTo(clamped)
        }
    }

    fun togglePlayPause() {
        if (activePlaySource.isNullOrBlank()) return
        segmentPreviewEndMs = null
        if (isPlaying) {
            isPlaying = false
            exoPlayer.pause()
            syncAudioLayersAt(playheadMs, playing = false)
        } else {
            if (playheadMs >= totalTimelineMs - 100L) {
                seekToMs(0L)
            } else if (state.activeTab == StudioEditorTab.BATCH_CUTTER && exoPlayer.playbackState == Player.STATE_ENDED) {
                exoPlayer.seekTo(0L)
            }
            isPlaying = true
            exoPlayer.play()
            syncAudioLayersAt(playheadMs, playing = true)
        }
    }

    fun previewSegment(seg: CutterSegment) {
        if (activePlaySource.isNullOrBlank()) return
        segmentPreviewEndMs = seg.endMs
        playheadMs = seg.startMs
        exoPlayer.seekTo(seg.startMs)
        isPlaying = true
        exoPlayer.play()
    }

    BackHandler {
        isPlaying = false
        exoPlayer.pause()
        syncAudioLayersAt(playheadMs, playing = false)
        onExit()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0D14))
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. PrismCut Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = {
                        isPlaying = false
                        exoPlayer.pause()
                        onExit()
                    },
                    modifier = Modifier.testTag("editor_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFF151C28),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        EditorModeTabPill(
                            label = lStr(R.string.editor_tab_timeline),
                            selected = state.activeTab == StudioEditorTab.TIMELINE,
                            accent = extras.accentPrimary,
                            onClick = {
                                isPlaying = false
                                onSelectTab(StudioEditorTab.TIMELINE)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("editor_tab_timeline")
                        )
                        EditorModeTabPill(
                            label = lStr(R.string.editor_tab_cutter),
                            selected = state.activeTab == StudioEditorTab.BATCH_CUTTER,
                            accent = extras.accentTertiary,
                            onClick = {
                                isPlaying = false
                                onSelectTab(StudioEditorTab.BATCH_CUTTER)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("editor_tab_cutter")
                        )
                    }
                }

                val canExport = state.sourcePathOrUri != null && !state.isExporting
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (canExport) {
                                Brush.horizontalGradient(
                                    listOf(
                                        if (state.activeTab == StudioEditorTab.BATCH_CUTTER) extras.accentTertiary else extras.accentPrimary,
                                        extras.accentSecondary
                                    )
                                )
                            } else {
                                Brush.horizontalGradient(listOf(Color(0xFF2B3444), Color(0xFF2B3444)))
                            }
                        )
                        .clickable(enabled = canExport) {
                            isPlaying = false
                            exoPlayer.pause()
                            if (state.activeTab == StudioEditorTab.BATCH_CUTTER) {
                                onExportCutterBatch()
                            } else {
                                exportNameDraft = "${state.sourceTitle.ifBlank { "PrismFlow Edit" }} (Edited)"
                                showExportDialog = true
                            }
                        }
                        .testTag("editor_top_export_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DownloadDone,
                            contentDescription = lStr(R.string.editor_export),
                            tint = if (canExport) Color(0xFF04131B) else Color.White.copy(alpha = 0.45f),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = lStr(R.string.editor_export),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = if (canExport) Color(0xFF04131B) else Color.White.copy(alpha = 0.45f)
                        )
                    }
                }
            }

            if (state.sourcePathOrUri == null && !state.isLoadingMedia) {
                // Empty state
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    LiquidGlassCard(cornerRadius = 26.dp, highlightAccent = extras.accentPrimary) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(extras.accentPrimary.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (state.activeTab == StudioEditorTab.BATCH_CUTTER) {
                                        Icons.Rounded.ContentCut
                                    } else {
                                        Icons.Rounded.VideoFile
                                    },
                                    contentDescription = null,
                                    tint = extras.accentPrimary,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                            Text(
                                text = lStr(R.string.editor_empty_title),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = lStr(R.string.editor_empty_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = { openPicker(PickerTarget.MAIN_REPLACE) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("editor_empty_pick_library")
                                ) {
                                    Icon(Icons.Rounded.LibraryMusic, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(lStr(R.string.studio_pick_library), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = {
                                        pickerTarget = PickerTarget.MAIN_REPLACE
                                        devicePickerLauncher.launch(arrayOf("audio/*", "video/*"))
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("editor_empty_pick_device")
                                ) {
                                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(lStr(R.string.studio_pick_device), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            } else {
                // 2. Preview Canvas Stage with Live Draggable Text Overlays
                val activeClipIsVideo = activeClipForPreview?.isVideo ?: state.isSourceVideo
                val activeFilter = activeClipForPreview?.filter ?: EditorVideoFilter.NONE
                val activeRot = activeClipForPreview?.rotationDeg ?: 0
                val previewAspect = state.aspectRatio.ratioValue

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(172.dp)
                        .padding(horizontal = 12.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF05070B))
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
                        .clickable { togglePlayPause() },
                    contentAlignment = Alignment.Center
                ) {
                    val previewMod = if (previewAspect != null && activeClipIsVideo) {
                        Modifier
                            .fillMaxHeight()
                            .aspectRatio(previewAspect.coerceIn(0.45f, 2.2f), matchHeightConstraintsFirst = true)
                    } else {
                        Modifier.fillMaxSize()
                    }

                    if (activeClipIsVideo) {
                        Box(
                            modifier = previewMod
                                .clip(RoundedCornerShape(12.dp))
                                .graphicsLayer { rotationZ = activeRot.toFloat() }
                        ) {
                            AndroidView(
                                factory = { ctx ->
                                    PlayerView(ctx).apply {
                                        useController = false
                                        player = exoPlayer
                                        layoutParams = ViewGroup.LayoutParams(
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.MATCH_PARENT
                                        )
                                    }
                                },
                                update = { pv ->
                                    if (pv.player !== exoPlayer) pv.player = exoPlayer
                                },
                                modifier = Modifier.fillMaxSize()
                            )

                            val filterTint = when (activeFilter) {
                                EditorVideoFilter.WARM -> Color(0x28FF8A2B)
                                EditorVideoFilter.COOL -> Color(0x2838BDF8)
                                EditorVideoFilter.VINTAGE -> Color(0x32C28E4C)
                                EditorVideoFilter.BW -> Color(0x5510141A)
                                EditorVideoFilter.CINEMA -> Color(0x220D2D3D)
                                EditorVideoFilter.VIVID -> Color(0x1400F0FF)
                                EditorVideoFilter.NONE -> Color.Transparent
                            }
                            if (filterTint != Color.Transparent) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(filterTint)
                                )
                            }
                        }
                    } else {
                        AudioPreviewVisualizerCanvas(
                            title = activeClipForPreview?.title ?: state.sourceTitle,
                            peaks = state.waveformPeaks,
                            progressFraction = (playheadMs.toFloat() / totalTimelineMs.toFloat()).coerceIn(0f, 1f),
                            isPlaying = isPlaying,
                            accentA = extras.accentPrimary,
                            accentB = extras.accentTertiary
                        )
                    }

                    // Live Draggable Text Overlays visible at current playhead
                    if (state.activeTab == StudioEditorTab.TIMELINE && state.textLayers.isNotEmpty()) {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val maxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                            val maxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                            state.textLayers.filter { playheadMs in it.timelineStartMs..it.timelineEndMs }.forEach { layer ->
                                var pillSize by remember { mutableStateOf(IntSize.Zero) }
                                val latestLayer by rememberUpdatedState(layer)
                                val isSel = layer.id == state.selectedTextLayerId
                                val xPx = (layer.normX * maxW - pillSize.width / 2f).roundToInt()
                                    .coerceIn(0, (maxW - pillSize.width).toInt().coerceAtLeast(0))
                                val yPx = (layer.normY * maxH - pillSize.height / 2f).roundToInt()
                                    .coerceIn(0, (maxH - pillSize.height).toInt().coerceAtLeast(0))

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(layer.bgColorArgb),
                                    border = if (isSel) BorderStroke(1.5.dp, extras.accentPrimary) else null,
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .offset { IntOffset(xPx, yPx) }
                                        .onSizeChanged { pillSize = it }
                                        .pointerInput(layer.id, maxW, maxH) {
                                            var curNx = latestLayer.normX
                                            var curNy = latestLayer.normY
                                            detectDragGestures(
                                                onDragStart = {
                                                    curNx = latestLayer.normX
                                                    curNy = latestLayer.normY
                                                    onSelectTextLayer(latestLayer.id)
                                                    activeDrawer = TimelineToolDrawer.TEXT_LAYER
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    curNx = (curNx + dragAmount.x / maxW).coerceIn(0.08f, 0.92f)
                                                    curNy = (curNy + dragAmount.y / maxH).coerceIn(0.10f, 0.90f)
                                                    onMoveTextCanvas(latestLayer.id, curNx, curNy)
                                                }
                                            )
                                        }
                                        .clickable {
                                            onSelectTextLayer(layer.id)
                                            activeDrawer = TimelineToolDrawer.TEXT_LAYER
                                        }
                                        .testTag("preview_text_${layer.id}")
                                ) {
                                    Text(
                                        text = layer.text,
                                        color = Color(layer.colorArgb),
                                        fontSize = (14f * layer.fontScale.coerceIn(0.6f, 2.2f)).sp,
                                        fontWeight = if (layer.bold) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 2,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Top corner badges
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (state.aspectRatio != EditorAspectRatio.ORIGINAL && state.activeTab == StudioEditorTab.TIMELINE) {
                            PreviewTagPill(state.aspectRatio.label, extras.accentPrimary)
                        }
                        if (activeFilter != EditorVideoFilter.NONE && state.activeTab == StudioEditorTab.TIMELINE) {
                            PreviewTagPill(activeFilter.label, extras.accentSecondary)
                        }
                        if ((activeClipForPreview?.speed ?: 1f) != 1f && state.activeTab == StudioEditorTab.TIMELINE) {
                            PreviewTagPill("${"%.2f".format(activeClipForPreview?.speed ?: 1f)}x", extras.accentTertiary)
                        }
                        if (state.activeTab == StudioEditorTab.TIMELINE && selectedTextLayer != null) {
                            PreviewTagPill(lStr(R.string.editor_text_drag_hint), Color.White)
                        }
                    }

                    IconButton(
                        onClick = { openPicker(PickerTarget.MAIN_REPLACE) },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = lStr(R.string.editor_pick_source),
                            tint = Color.White.copy(alpha = 0.85f)
                        )
                    }

                    if (!isPlaying) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Play",
                                    tint = Color.White,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    }
                }

                // 3. Transport Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${formatMillisPrecise(playheadMs)} / ${formatMillisPrecise(totalTimelineMs)}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        ),
                        color = extras.accentPrimary
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(onClick = { seekToMs(playheadMs - 5_000L) }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Rounded.Replay5, contentDescription = "-5s", tint = Color.White, modifier = Modifier.size(19.dp))
                        }
                        Surface(
                            shape = CircleShape,
                            color = extras.accentPrimary.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, extras.accentPrimary),
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .clickable { togglePlayPause() }
                                .testTag("editor_play_pause_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        IconButton(onClick = { seekToMs(playheadMs + 5_000L) }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Rounded.Forward5, contentDescription = "+5s", tint = Color.White, modifier = Modifier.size(19.dp))
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (state.activeTab == StudioEditorTab.TIMELINE && state.undoStack.isNotEmpty()) {
                            IconButton(onClick = onUndoTimeline, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                        IconButton(
                            onClick = { zoomFactor = if (zoomFactor > 1) zoomFactor / 2 else 1 },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Rounded.ZoomOut, contentDescription = "Zoom Out", tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(17.dp))
                        }
                        Text(
                            text = "${zoomFactor}x",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                        IconButton(
                            onClick = { zoomFactor = if (zoomFactor < 8) zoomFactor * 2 else 8 },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom In", tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(17.dp))
                        }
                    }
                }

                // 4. Multi-Track Interactive Timeline (V1 Clips + A1 Audio Layers + T1 Text Layers)
                PrismCutMultiTrackTimeline(
                    isBatchCutterMode = state.activeTab == StudioEditorTab.BATCH_CUTTER,
                    clips = state.clips,
                    selectedClipId = selectedClip?.id,
                    audioLayers = state.audioLayers,
                    selectedAudioLayerId = state.selectedAudioLayerId,
                    textLayers = state.textLayers,
                    selectedTextLayerId = state.selectedTextLayerId,
                    cutterSegments = state.cutterSegments,
                    peaks = state.waveformPeaks,
                    playheadMs = playheadMs,
                    totalDurationMs = totalTimelineMs,
                    zoomFactor = zoomFactor,
                    accentPrimary = extras.accentPrimary,
                    accentSecondary = extras.accentSecondary,
                    accentTertiary = extras.accentTertiary,
                    onSeekMs = ::seekToMs,
                    onSelectClip = { clipId ->
                        onSelectClip(clipId)
                        if (activeDrawer == TimelineToolDrawer.AUDIO_LAYER || activeDrawer == TimelineToolDrawer.TEXT_LAYER) {
                            activeDrawer = TimelineToolDrawer.NONE
                        }
                    },
                    onAddClipClick = { openPicker(PickerTarget.MAIN_APPEND) },
                    onSelectAudioLayer = { id ->
                        onSelectAudioLayer(id)
                        activeDrawer = TimelineToolDrawer.AUDIO_LAYER
                    },
                    onMoveAudioLayerStart = onMoveAudioLayerStart,
                    onAddAudioLayerClick = { openPicker(PickerTarget.AUDIO_LAYER) },
                    onSelectTextLayer = { id ->
                        onSelectTextLayer(id)
                        activeDrawer = TimelineToolDrawer.TEXT_LAYER
                    },
                    onMoveTextWindow = onMoveTextWindow,
                    onAddTextLayerClick = {
                        editingTextId = null
                        textDialogDraft = ""
                        showTextDialog = true
                    }
                )

                Spacer(Modifier.height(4.dp))

                // 5. Lower Workspace (Timeline Drawers + Toolbar OR Batch Cutter)
                if (state.activeTab == StudioEditorTab.TIMELINE) {
                    AnimatedVisibility(visible = activeDrawer != TimelineToolDrawer.NONE) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 188.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            TimelineToolAdjustmentPanel(
                                drawer = activeDrawer,
                                clip = selectedClip,
                                audioLayer = selectedAudioLayer,
                                textLayer = selectedTextLayer,
                                playheadMs = playheadMs,
                                totalTimelineMs = totalTimelineMs,
                                aspectRatio = state.aspectRatio,
                                outputFormat = state.outputFormat,
                                accent = extras.accentPrimary,
                                accentSecondary = extras.accentSecondary,
                                accentTertiary = extras.accentTertiary,
                                onUpdateClip = onUpdateSelectedClip,
                                onUpdateAudioLayer = onUpdateAudioLayer,
                                onMoveAudioLayerStart = onMoveAudioLayerStart,
                                onMoveAudioLayerOrder = onMoveAudioLayerOrder,
                                onSplitAudioLayer = onSplitAudioLayer,
                                onDeleteAudioLayer = {
                                    onDeleteAudioLayer()
                                    activeDrawer = TimelineToolDrawer.NONE
                                },
                                onUpdateTextLayer = onUpdateTextLayer,
                                onMoveTextWindow = onMoveTextWindow,
                                onOpenEditTextDialog = { layer ->
                                    editingTextId = layer.id
                                    textDialogDraft = layer.text
                                    showTextDialog = true
                                },
                                onDeleteTextLayer = {
                                    onDeleteTextLayer()
                                    activeDrawer = TimelineToolDrawer.NONE
                                },
                                onAspectRatioChange = onAspectRatioChange,
                                onOutputFormatChange = onOutputFormatChange,
                                onSeekMs = ::seekToMs
                            )
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    // PrismCut Horizontal Tool Dock
                    Surface(
                        color = Color(0xFF101520),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PrismCutDockToolButton(
                                icon = Icons.AutoMirrored.Rounded.CallSplit,
                                label = lStr(R.string.editor_tool_split),
                                accent = extras.accentPrimary,
                                onClick = {
                                    if (selectedAudioLayer != null) {
                                        onSplitAudioLayer(playheadMs)
                                    } else {
                                        onSplitAtPlayhead(playheadMs)
                                    }
                                },
                                testTag = "tool_split_btn"
                            )
                            PrismCutDockToolButton(
                                icon = Icons.Rounded.Add,
                                label = lStr(R.string.editor_tool_add_clip),
                                accent = extras.accentPrimary,
                                onClick = { openPicker(PickerTarget.MAIN_APPEND) },
                                testTag = "tool_add_media_btn"
                            )
                            PrismCutDockToolButton(
                                icon = Icons.Rounded.AudioFile,
                                label = lStr(R.string.editor_tool_add_audio),
                                selected = activeDrawer == TimelineToolDrawer.AUDIO_LAYER,
                                accent = extras.accentSecondary,
                                onClick = { openPicker(PickerTarget.AUDIO_LAYER) },
                                testTag = "tool_add_audio_btn"
                            )
                            PrismCutDockToolButton(
                                icon = Icons.Rounded.TextFields,
                                label = lStr(R.string.editor_tool_add_text),
                                selected = activeDrawer == TimelineToolDrawer.TEXT_LAYER,
                                accent = extras.accentTertiary,
                                onClick = {
                                    editingTextId = null
                                    textDialogDraft = ""
                                    showTextDialog = true
                                },
                                testTag = "tool_add_text_btn"
                            )
                            PrismCutDockToolButton(
                                icon = Icons.Rounded.ChevronLeft,
                                label = lStr(R.string.editor_tool_move_left),
                                accent = Color.White,
                                onClick = {
                                    when {
                                        selectedTextLayer != null -> onMoveTextWindow(selectedTextLayer.id, selectedTextLayer.timelineStartMs - 500L, true)
                                        selectedAudioLayer != null -> onMoveAudioLayerStart(selectedAudioLayer.id, selectedAudioLayer.timelineStartMs - 500L, true)
                                        selectedClip != null -> onMoveClipOrder(selectedClip.id, -1)
                                    }
                                },
                                testTag = "tool_move_left_btn"
                            )
                            PrismCutDockToolButton(
                                icon = Icons.Rounded.ChevronRight,
                                label = lStr(R.string.editor_tool_move_right),
                                accent = Color.White,
                                onClick = {
                                    when {
                                        selectedTextLayer != null -> onMoveTextWindow(selectedTextLayer.id, selectedTextLayer.timelineStartMs + 500L, true)
                                        selectedAudioLayer != null -> onMoveAudioLayerStart(selectedAudioLayer.id, selectedAudioLayer.timelineStartMs + 500L, true)
                                        selectedClip != null -> onMoveClipOrder(selectedClip.id, +1)
                                    }
                                },
                                testTag = "tool_move_right_btn"
                            )
                            PrismCutDockToolButton(
                                icon = Icons.Rounded.ContentCut,
                                label = lStr(R.string.editor_tool_trim),
                                selected = activeDrawer == TimelineToolDrawer.TRIM,
                                accent = extras.accentPrimary,
                                onClick = {
                                    activeDrawer = if (activeDrawer == TimelineToolDrawer.TRIM) TimelineToolDrawer.NONE else TimelineToolDrawer.TRIM
                                }
                            )
                            PrismCutDockToolButton(
                                icon = Icons.Rounded.Speed,
                                label = lStr(R.string.editor_tool_speed),
                                selected = activeDrawer == TimelineToolDrawer.SPEED,
                                accent = extras.accentSecondary,
                                onClick = {
                                    activeDrawer = if (activeDrawer == TimelineToolDrawer.SPEED) TimelineToolDrawer.NONE else TimelineToolDrawer.SPEED
                                }
                            )
                            PrismCutDockToolButton(
                                icon = Icons.Rounded.Tune,
                                label = lStr(R.string.editor_tool_volume),
                                selected = activeDrawer == TimelineToolDrawer.VOLUME,
                                accent = extras.accentPrimary,
                                onClick = {
                                    activeDrawer = if (activeDrawer == TimelineToolDrawer.VOLUME) TimelineToolDrawer.NONE else TimelineToolDrawer.VOLUME
                                }
                            )
                            PrismCutDockToolButton(
                                icon = Icons.Rounded.AutoFixHigh,
                                label = lStr(R.string.editor_tool_filter),
                                selected = activeDrawer == TimelineToolDrawer.FILTER,
                                accent = extras.accentTertiary,
                                onClick = {
                                    activeDrawer = if (activeDrawer == TimelineToolDrawer.FILTER) TimelineToolDrawer.NONE else TimelineToolDrawer.FILTER
                                }
                            )
                            PrismCutDockToolButton(
                                icon = Icons.Rounded.AspectRatio,
                                label = lStr(R.string.editor_tool_ratio),
                                selected = activeDrawer == TimelineToolDrawer.RATIO,
                                accent = extras.accentSecondary,
                                onClick = {
                                    activeDrawer = if (activeDrawer == TimelineToolDrawer.RATIO) TimelineToolDrawer.NONE else TimelineToolDrawer.RATIO
                                }
                            )
                            PrismCutDockToolButton(
                                icon = Icons.Rounded.Rotate90DegreesCw,
                                label = lStr(R.string.editor_tool_rotate),
                                accent = Color.White,
                                onClick = {
                                    onUpdateSelectedClip { c -> c.copy(rotationDeg = (c.rotationDeg + 90) % 360) }
                                }
                            )
                            PrismCutDockToolButton(
                                icon = Icons.Rounded.GraphicEq,
                                label = lStr(R.string.editor_tool_vocal_cut),
                                accent = extras.accentSecondary,
                                onClick = onRunVocalCut
                            )
                            PrismCutDockToolButton(
                                icon = Icons.Rounded.DeleteOutline,
                                label = lStr(R.string.editor_tool_delete),
                                accent = extras.statusError,
                                enabled = selectedTextLayer != null || selectedAudioLayer != null || state.clips.size > 1,
                                onClick = {
                                    when {
                                        selectedTextLayer != null -> {
                                            onDeleteTextLayer()
                                            activeDrawer = TimelineToolDrawer.NONE
                                        }
                                        selectedAudioLayer != null -> {
                                            onDeleteAudioLayer()
                                            activeDrawer = TimelineToolDrawer.NONE
                                        }
                                        else -> onDeleteSelectedClip()
                                    }
                                }
                            )
                        }
                    }
                } else {
                    // BATCH CUTTER MODE
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilledTonalButton(
                                onClick = { onAddCutterSplit(playheadMs) },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = extras.accentTertiary.copy(alpha = 0.22f),
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1.2f)
                                    .testTag("cutter_split_playhead_btn")
                            ) {
                                Icon(Icons.Rounded.ContentCut, contentDescription = null, modifier = Modifier.size(16.dp), tint = extras.accentTertiary)
                                Spacer(Modifier.width(5.dp))
                                Text(lStr(R.string.cutter_cut_here), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
                            }

                            FilledTonalButton(
                                onClick = onAutoDetectSilence,
                                enabled = !state.isDetectingSilence,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("cutter_auto_silence_btn")
                            ) {
                                if (state.isDetectingSilence) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.Equalizer, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(5.dp))
                                Text(lStr(R.string.cutter_auto_silence), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
                            }

                            OutlinedButton(
                                onClick = { showEqualPartsDialog = true },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(0.9f)
                                    .testTag("cutter_equal_parts_btn")
                            ) {
                                Text(lStr(R.string.cutter_split_equal), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = state.cutterFolderName,
                                onValueChange = onCutterFolderNameChange,
                                singleLine = true,
                                label = { Text(lStr(R.string.cutter_folder_label), style = MaterialTheme.typography.labelSmall) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, tint = extras.accentTertiary, modifier = Modifier.size(18.dp))
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = lStr(R.string.cutter_segments_count, state.cutterSegments.size),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = extras.accentPrimary
                            )
                            Spacer(Modifier.width(4.dp))
                            EditorOutputFormat.entries.forEach { fmt ->
                                FilterChip(
                                    selected = state.cutterOutputFormat == fmt,
                                    onClick = { onCutterOutputFormatChange(fmt) },
                                    label = { Text(fmt.label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        // Naming mode switcher: Per-Slice vs Enter-separated Batch Name Text Box
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF101723),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val isPerSlice = state.cutterNamingMode == CutterNamingMode.PER_SLICE
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (isPerSlice) extras.accentTertiary.copy(alpha = 0.24f) else Color.Transparent,
                                    border = if (isPerSlice) BorderStroke(1.dp, extras.accentTertiary.copy(alpha = 0.7f)) else null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(9.dp))
                                        .clickable { onCutterNamingModeChange(CutterNamingMode.PER_SLICE) }
                                        .testTag("cutter_mode_per_slice_pill")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Rounded.ViewAgenda,
                                            contentDescription = null,
                                            tint = if (isPerSlice) extras.accentTertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = lStr(R.string.cutter_mode_per_slice),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (isPerSlice) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (isPerSlice) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                val isBatchText = state.cutterNamingMode == CutterNamingMode.BATCH_TEXT
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (isBatchText) extras.accentPrimary.copy(alpha = 0.24f) else Color.Transparent,
                                    border = if (isBatchText) BorderStroke(1.dp, extras.accentPrimary.copy(alpha = 0.7f)) else null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(9.dp))
                                        .clickable { onCutterNamingModeChange(CutterNamingMode.BATCH_TEXT) }
                                        .testTag("cutter_mode_batch_text_pill")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.FormatListBulleted,
                                            contentDescription = null,
                                            tint = if (isBatchText) extras.accentPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = lStr(R.string.cutter_mode_batch_text),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (isBatchText) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (isBatchText) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        AnimatedContent(
                            targetState = state.cutterNamingMode,
                            label = "cutter_naming_mode",
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) { namingMode ->
                            when (namingMode) {
                                CutterNamingMode.PER_SLICE -> {
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        items(state.cutterSegments, key = { it.id }) { seg ->
                                            CutterSegmentRowCard(
                                                segment = seg,
                                                isSourceVideo = state.isSourceVideo,
                                                batchOutputFormat = state.cutterOutputFormat,
                                                accent = extras.accentTertiary,
                                                accentSecondary = extras.accentPrimary,
                                                canDelete = state.cutterSegments.size > 1,
                                                onRenameInline = { updatedTitle ->
                                                    onRenameCutterSegment(seg.id, updatedTitle)
                                                },
                                                onToggleAudioOnly = {
                                                    onToggleCutterSegmentAudioOnly(seg.id)
                                                },
                                                onPlaySegment = { previewSegment(seg) },
                                                onSetStartNow = { onUpdateCutterSegment(seg.id, seg.title, playheadMs, seg.endMs) },
                                                onSetEndNow = { onUpdateCutterSegment(seg.id, seg.title, seg.startMs, playheadMs) },
                                                onEditClick = { editingSegment = seg },
                                                onDelete = { onDeleteCutterSegment(seg.id) }
                                            )
                                        }
                                    }
                                }

                                CutterNamingMode.BATCH_TEXT -> {
                                    BatchNamingBoxWorkspace(
                                        bulkText = state.cutterBulkNamesText,
                                        segments = state.cutterSegments,
                                        isSourceVideo = state.isSourceVideo,
                                        batchOutputFormat = state.cutterOutputFormat,
                                        accent = extras.accentPrimary,
                                        accentSecondary = extras.accentTertiary,
                                        onBulkTextChange = onCutterBulkNamesChange,
                                        onApplyNames = onApplyBulkCutterNames,
                                        onLoadCurrent = onLoadCurrentNamesToBulk,
                                        onAutoSplitToCount = onAutoSplitToMatchBulkCount,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }

                        LiquidGradientButton(
                            text = lStr(
                                R.string.cutter_export_all,
                                state.cutterSegments.size,
                                state.cutterFolderName.ifBlank { state.sourceTitle }.take(18)
                            ),
                            icon = Icons.Rounded.ContentCut,
                            enabled = !state.isExporting && state.cutterSegments.isNotEmpty(),
                            onClick = {
                                isPlaying = false
                                exoPlayer.pause()
                                onExportCutterBatch()
                            },
                            colors = listOf(extras.accentTertiary, extras.accentPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                                .testTag("cutter_export_all_btn")
                        )
                    }
                }
            }
        }

        if (state.isExporting || state.isLoadingMedia) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.72f))
                    .clickable(enabled = false) {},
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xFF141B26),
                    border = BorderStroke(1.dp, extras.accentPrimary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth(0.84f)
                        .padding(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = extras.accentPrimary)
                        Text(
                            text = if (state.isLoadingMedia) "Analyzing waveform…" else state.exportStatusText.ifBlank { lStr(R.string.editor_exporting) },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        if (state.isExporting) {
                            LinearProgressIndicator(
                                progress = { state.exportProgress.coerceIn(0f, 1f) },
                                color = extras.accentPrimary,
                                trackColor = Color.White.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(999.dp))
                            )
                            Text(
                                text = "${(state.exportProgress * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = extras.accentPrimary
                            )
                        }
                    }
                }
            }
        }
    }

    // Source Picker Modal Sheet (Folders + Files Browser + Fixed Header Layout)
    if (showSourcePickerSheet) {
        val validItems = remember(completedItems) {
            completedItems.filter {
                val ext = it.outputFilePath?.substringAfterLast('.', "")?.lowercase().orEmpty()
                ext != "mid" && ext != "midi"
            }
        }
        ModalBottomSheet(
            onDismissRequest = { showSourcePickerSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = extras.glassDock,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            LibraryBrowserSheetContent(
                title = if (pickerTarget == PickerTarget.AUDIO_LAYER) {
                    lStr(R.string.editor_tool_add_audio)
                } else {
                    lStr(R.string.editor_pick_source)
                },
                items = validItems,
                folders = folders,
                deviceButtonLabel = lStr(R.string.studio_pick_device),
                onPickFromDevice = {
                    showSourcePickerSheet = false
                    devicePickerLauncher.launch(arrayOf("audio/*", "video/*"))
                },
                onSelectItem = { item ->
                    showSourcePickerSheet = false
                    when (pickerTarget) {
                        PickerTarget.MAIN_REPLACE -> {
                            onLoadLibraryItem(item, state.activeTab == StudioEditorTab.BATCH_CUTTER, false)
                        }
                        PickerTarget.MAIN_APPEND -> {
                            onLoadLibraryItem(item, false, true)
                        }
                        PickerTarget.AUDIO_LAYER -> {
                            onAddLibraryAudioLayer(item, playheadMs)
                            activeDrawer = TimelineToolDrawer.AUDIO_LAYER
                        }
                    }
                }
            )
        }
    }

    // Add / Edit Text Overlay Dialog
    if (showTextDialog) {
        AlertDialog(
            onDismissRequest = { showTextDialog = false },
            title = { Text(lStr(R.string.editor_text_dialog_title)) },
            text = {
                OutlinedTextField(
                    value = textDialogDraft,
                    onValueChange = { textDialogDraft = it },
                    singleLine = false,
                    maxLines = 3,
                    label = { Text(lStr(R.string.editor_text_dialog_hint)) },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val clean = textDialogDraft.trim()
                        if (clean.isNotBlank()) {
                            val targetEditId = editingTextId
                            if (targetEditId == null) {
                                onAddTextLayer(clean, playheadMs)
                            } else {
                                onSelectTextLayer(targetEditId)
                                onUpdateTextLayer { it.copy(text = clean) }
                            }
                            activeDrawer = TimelineToolDrawer.TEXT_LAYER
                        }
                        showTextDialog = false
                    }
                ) {
                    Text(lStr(R.string.lib_btn_confirm), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTextDialog = false }) {
                    Text(lStr(R.string.lib_btn_cancel))
                }
            }
        )
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text(lStr(R.string.editor_export)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = exportNameDraft,
                        onValueChange = { exportNameDraft = it },
                        singleLine = true,
                        label = { Text(lStr(R.string.editor_export_title_label)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        EditorOutputFormat.entries.forEach { fmt ->
                            FilterChip(
                                selected = state.outputFormat == fmt,
                                onClick = { onOutputFormatChange(fmt) },
                                label = { Text(fmt.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showExportDialog = false
                        onExportTimeline(exportNameDraft)
                    }
                ) {
                    Text(lStr(R.string.editor_export), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showExportDialog = false }) {
                    Text(lStr(R.string.lib_btn_cancel))
                }
            }
        )
    }

    if (showEqualPartsDialog) {
        AlertDialog(
            onDismissRequest = { showEqualPartsDialog = false },
            title = { Text(lStr(R.string.cutter_equal_dialog_title)) },
            text = {
                OutlinedTextField(
                    value = equalPartsInput,
                    onValueChange = { equalPartsInput = it.filter { ch -> ch.isDigit() }.take(2) },
                    singleLine = true,
                    label = { Text(lStr(R.string.cutter_equal_dialog_hint)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val n = equalPartsInput.toIntOrNull()?.coerceIn(2, 50) ?: 10
                        showEqualPartsDialog = false
                        onSplitEqualParts(n)
                    }
                ) {
                    Text(lStr(R.string.lib_btn_confirm), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEqualPartsDialog = false }) {
                    Text(lStr(R.string.lib_btn_cancel))
                }
            }
        )
    }

    editingSegment?.let { seg ->
        var titleDraft by remember(seg.id) { mutableStateOf(seg.title) }
        AlertDialog(
            onDismissRequest = { editingSegment = null },
            title = { Text(lStr(R.string.lib_rename)) },
            text = {
                OutlinedTextField(
                    value = titleDraft,
                    onValueChange = { titleDraft = it },
                    singleLine = true,
                    label = { Text(lStr(R.string.lib_rename_hint)) },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateCutterSegment(seg.id, titleDraft, seg.startMs, seg.endMs)
                        editingSegment = null
                    }
                ) {
                    Text(lStr(R.string.lib_btn_confirm), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingSegment = null }) {
                    Text(lStr(R.string.lib_btn_cancel))
                }
            }
        )
    }
}

@Composable
private fun EditorModeTabPill(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(999.dp),
        color = if (selected) accent.copy(alpha = 0.24f) else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, accent.copy(alpha = 0.7f)) else null
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) Color.White else Color.White.copy(alpha = 0.65f),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun PreviewTagPill(text: String, accent: Color) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = Color.Black.copy(alpha = 0.62f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.7f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
            color = accent,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun AudioPreviewVisualizerCanvas(
    title: String,
    peaks: List<Float>,
    progressFraction: Float,
    isPlaying: Boolean,
    accentA: Color,
    accentB: Color
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = accentA, modifier = Modifier.size(18.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(74.dp)
        ) {
            val count = peaks.size.coerceAtLeast(32)
            val barW = (size.width / count.toFloat())
            val activeCutoff = (progressFraction * count).toInt()
            for (i in 0 until count) {
                val amp = if (i < peaks.size) peaks[i] else 0.3f
                val pulseBoost = if (isPlaying && abs(i - activeCutoff) < 4) 1.18f else 1f
                val h = (amp * pulseBoost * size.height * 0.9f).coerceIn(6f, size.height)
                val x = i * barW
                val top = (size.height - h) / 2f
                val color = if (i <= activeCutoff) accentA else Color.White.copy(alpha = 0.25f)
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x + 1f, top),
                    size = Size((barW - 2f).coerceAtLeast(2f), h),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }
            val headX = (progressFraction * size.width).coerceIn(0f, size.width)
            drawLine(
                color = accentB,
                start = Offset(headX, 0f),
                end = Offset(headX, size.height),
                strokeWidth = 3f
            )
        }

        Text(
            text = if (isPlaying) "PLAYING MULTI-TRACK MIX" else "TAP CANVAS OR TIMELINE TO SCRUB",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = Color.White.copy(alpha = 0.55f)
        )
    }
}

@Composable
private fun PrismCutMultiTrackTimeline(
    isBatchCutterMode: Boolean,
    clips: List<TimelineClip>,
    selectedClipId: String?,
    audioLayers: List<AudioLayer>,
    selectedAudioLayerId: String?,
    textLayers: List<TextLayer>,
    selectedTextLayerId: String?,
    cutterSegments: List<CutterSegment>,
    peaks: List<Float>,
    playheadMs: Long,
    totalDurationMs: Long,
    zoomFactor: Int,
    accentPrimary: Color,
    accentSecondary: Color,
    accentTertiary: Color,
    onSeekMs: (Long) -> Unit,
    onSelectClip: (String) -> Unit,
    onAddClipClick: () -> Unit,
    onSelectAudioLayer: (String) -> Unit,
    onMoveAudioLayerStart: (String, Long, Boolean) -> Unit,
    onAddAudioLayerClick: () -> Unit,
    onSelectTextLayer: (String) -> Unit,
    onMoveTextWindow: (String, Long, Boolean) -> Unit,
    onAddTextLayerClick: () -> Unit
) {
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val trackWidthDp = (320 * zoomFactor.coerceIn(1, 8)).dp
    val trackWidthPx = with(density) { trackWidthDp.toPx() }.coerceAtLeast(100f)
    val durSafe = totalDurationMs.coerceAtLeast(1000L)
    val playFrac = (playheadMs.toFloat() / durSafe.toFloat()).coerceIn(0f, 1f)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF0E141F),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(vertical = 8.dp, horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left track lane badges
            Column(
                modifier = Modifier
                    .width(34.dp)
                    .padding(end = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(14.dp))
                LaneTagBadge(label = "V1", color = accentPrimary, heightDp = if (isBatchCutterMode) 72 else 54)
                if (!isBatchCutterMode) {
                    LaneTagBadge(label = "A1", color = accentSecondary, heightDp = 36)
                    LaneTagBadge(label = "T1", color = accentTertiary, heightDp = 32)
                }
            }

            Box(
                modifier = Modifier
                    .width(trackWidthDp)
                    .height(if (isBatchCutterMode) 92.dp else 146.dp)
                    .pointerInput(durSafe) {
                        detectTapGestures { offset ->
                            val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            onSeekMs((frac * durSafe).toLong())
                        }
                    }
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Time Ruler
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                    ) {
                        val ticks = 8 * zoomFactor.coerceIn(1, 8)
                        val stepW = size.width / ticks.toFloat()
                        for (t in 0..ticks) {
                            val x = t * stepW
                            val h = if (t % 2 == 0) size.height * 0.78f else size.height * 0.42f
                            drawLine(
                                color = Color.White.copy(alpha = 0.35f),
                                start = Offset(x, size.height - h),
                                end = Offset(x, size.height),
                                strokeWidth = 1.5f
                            )
                        }
                    }

                    if (isBatchCutterMode) {
                        val segColors = listOf(accentTertiary, accentPrimary, accentSecondary, Color(0xFFFFB74D))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF161F2E))
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val count = peaks.size.coerceAtLeast(48)
                                val barW = size.width / count.toFloat()
                                for (i in 0 until count) {
                                    val timeAtBar = ((i + 0.5f) / count.toFloat() * durSafe).toLong()
                                    val segIdx = cutterSegments.indexOfFirst { timeAtBar in it.startMs..it.endMs }
                                    val barColor = if (segIdx >= 0) {
                                        segColors[segIdx % segColors.size].copy(alpha = 0.85f)
                                    } else {
                                        Color.White.copy(alpha = 0.30f)
                                    }
                                    val amp = if (i < peaks.size) peaks[i] else 0.35f
                                    val h = (amp * size.height * 0.84f).coerceIn(4f, size.height)
                                    drawRoundRect(
                                        color = barColor,
                                        topLeft = Offset(i * barW + 0.5f, (size.height - h) / 2f),
                                        size = Size((barW - 1f).coerceAtLeast(1.5f), h),
                                        cornerRadius = CornerRadius(3f, 3f)
                                    )
                                }

                                cutterSegments.drop(1).forEach { seg ->
                                    val cutX = (seg.startMs.toFloat() / durSafe.toFloat()) * size.width
                                    drawLine(
                                        color = Color.White,
                                        start = Offset(cutX, 0f),
                                        end = Offset(cutX, size.height),
                                        strokeWidth = 3f
                                    )
                                }
                            }
                        }
                    } else {
                        // Lane V1: Main Video / Audio Clips
                        val clipsSum = clips.sumOf { it.effectiveDurationMs }.coerceAtLeast(1L)
                        val v1WidthRatio = (clipsSum.toFloat() / durSafe.toFloat()).coerceIn(0.15f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth(v1WidthRatio)
                                    .fillMaxHeight(),
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                clips.forEach { clip ->
                                    val weightFrac = (clip.effectiveDurationMs.toFloat() / clipsSum.toFloat()).coerceAtLeast(0.08f)
                                    val isSel = clip.id == selectedClipId
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isSel) accentPrimary.copy(alpha = 0.28f) else Color(0xFF192233),
                                        border = BorderStroke(
                                            width = if (isSel) 2.dp else 1.dp,
                                            color = if (isSel) Color.White else Color.White.copy(alpha = 0.2f)
                                        ),
                                        modifier = Modifier
                                            .weight(weightFrac)
                                            .fillMaxHeight()
                                            .clickable { onSelectClip(clip.id) }
                                            .testTag("timeline_clip_${clip.id}")
                                    ) {
                                        Box(modifier = Modifier.fillMaxSize()) {
                                            Canvas(modifier = Modifier.fillMaxSize()) {
                                                val sampleBars = 20
                                                val step = size.width / sampleBars
                                                for (b in 0 until sampleBars) {
                                                    val pIdx = ((b.toFloat() / sampleBars) * peaks.size).toInt().coerceIn(0, (peaks.size - 1).coerceAtLeast(0))
                                                    val amp = peaks.getOrElse(pIdx) { 0.35f }
                                                    val h = (amp * size.height * 0.55f).coerceAtLeast(4f)
                                                    drawLine(
                                                        color = accentSecondary.copy(alpha = 0.45f),
                                                        start = Offset(b * step + step / 2f, size.height - 4f),
                                                        end = Offset(b * step + step / 2f, size.height - 4f - h),
                                                        strokeWidth = (step * 0.55f).coerceAtLeast(2f)
                                                    )
                                                }
                                            }
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(horizontal = 6.dp, vertical = 3.dp),
                                                verticalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = clip.title,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = buildString {
                                                        append(formatMillisPrecise(clip.effectiveDurationMs))
                                                        if (clip.speed != 1f) append(" • ${"%.1f".format(clip.speed)}x")
                                                    },
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                                    color = Color.White.copy(alpha = 0.8f),
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Lane A1: Layered Audio Overlay Track (Draggable in time!)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF121A28)),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (audioLayers.isEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clickable(onClick = onAddAudioLayerClick)
                                        .padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, tint = accentSecondary, modifier = Modifier.size(15.dp))
                                    Text(
                                        text = lStr(R.string.editor_no_audio_layers),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = Color.White.copy(alpha = 0.55f),
                                        maxLines = 1
                                    )
                                }
                            } else {
                                audioLayers.forEach { layer ->
                                    val latestLayer by rememberUpdatedState(layer)
                                    val leftPx = ((layer.timelineStartMs.toFloat() / durSafe.toFloat()) * trackWidthPx)
                                        .roundToInt().coerceAtLeast(0)
                                    val widthDp = ((layer.effectiveDurationMs.toFloat() / durSafe.toFloat()) * trackWidthDp.value)
                                        .dp.coerceAtLeast(54.dp)
                                    val isSel = layer.id == selectedAudioLayerId

                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isSel) accentSecondary.copy(alpha = 0.34f) else accentSecondary.copy(alpha = 0.18f),
                                        border = BorderStroke(
                                            if (isSel) 1.5.dp else 1.dp,
                                            if (isSel) Color.White else accentSecondary.copy(alpha = 0.65f)
                                        ),
                                        modifier = Modifier
                                            .offset { IntOffset(leftPx, 0) }
                                            .width(widthDp)
                                            .fillMaxHeight()
                                            .padding(vertical = 2.dp)
                                            .pointerInput(layer.id, durSafe, trackWidthPx) {
                                                var dragOriginMs = latestLayer.timelineStartMs
                                                var accumPx = 0f
                                                detectHorizontalDragGestures(
                                                    onDragStart = {
                                                        dragOriginMs = latestLayer.timelineStartMs
                                                        accumPx = 0f
                                                        onSelectAudioLayer(latestLayer.id)
                                                    },
                                                    onHorizontalDrag = { change, dragAmount ->
                                                        change.consume()
                                                        accumPx += dragAmount
                                                        val deltaMs = ((accumPx / trackWidthPx) * durSafe).toLong()
                                                        onMoveAudioLayerStart(latestLayer.id, dragOriginMs + deltaMs, false)
                                                    },
                                                    onDragEnd = {
                                                        val deltaMs = ((accumPx / trackWidthPx) * durSafe).toLong()
                                                        onMoveAudioLayerStart(latestLayer.id, dragOriginMs + deltaMs, true)
                                                    }
                                                )
                                            }
                                            .clickable { onSelectAudioLayer(layer.id) }
                                            .testTag("timeline_audio_${layer.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (layer.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.Rounded.MusicNote,
                                                contentDescription = null,
                                                tint = accentSecondary,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = layer.title,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Lane T1: Text Overlay Track (Draggable in time!)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF121A28)),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (textLayers.isEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clickable(onClick = onAddTextLayerClick)
                                        .padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, tint = accentTertiary, modifier = Modifier.size(15.dp))
                                    Text(
                                        text = lStr(R.string.editor_no_text_layers),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = Color.White.copy(alpha = 0.55f),
                                        maxLines = 1
                                    )
                                }
                            } else {
                                textLayers.forEach { layer ->
                                    val latestLayer by rememberUpdatedState(layer)
                                    val leftPx = ((layer.timelineStartMs.toFloat() / durSafe.toFloat()) * trackWidthPx)
                                        .roundToInt().coerceAtLeast(0)
                                    val widthDp = ((layer.durationMs.toFloat() / durSafe.toFloat()) * trackWidthDp.value)
                                        .dp.coerceAtLeast(48.dp)
                                    val isSel = layer.id == selectedTextLayerId

                                    Surface(
                                        shape = RoundedCornerShape(7.dp),
                                        color = if (isSel) accentTertiary.copy(alpha = 0.34f) else accentTertiary.copy(alpha = 0.20f),
                                        border = BorderStroke(
                                            if (isSel) 1.5.dp else 1.dp,
                                            if (isSel) Color.White else accentTertiary.copy(alpha = 0.65f)
                                        ),
                                        modifier = Modifier
                                            .offset { IntOffset(leftPx, 0) }
                                            .width(widthDp)
                                            .fillMaxHeight()
                                            .padding(vertical = 2.dp)
                                            .pointerInput(layer.id, durSafe, trackWidthPx) {
                                                var dragOriginMs = latestLayer.timelineStartMs
                                                var accumPx = 0f
                                                detectHorizontalDragGestures(
                                                    onDragStart = {
                                                        dragOriginMs = latestLayer.timelineStartMs
                                                        accumPx = 0f
                                                        onSelectTextLayer(latestLayer.id)
                                                    },
                                                    onHorizontalDrag = { change, dragAmount ->
                                                        change.consume()
                                                        accumPx += dragAmount
                                                        val deltaMs = ((accumPx / trackWidthPx) * durSafe).toLong()
                                                        onMoveTextWindow(latestLayer.id, dragOriginMs + deltaMs, false)
                                                    },
                                                    onDragEnd = {
                                                        val deltaMs = ((accumPx / trackWidthPx) * durSafe).toLong()
                                                        onMoveTextWindow(latestLayer.id, dragOriginMs + deltaMs, true)
                                                    }
                                                )
                                            }
                                            .clickable { onSelectTextLayer(layer.id) }
                                            .testTag("timeline_text_${layer.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Rounded.TextFields, contentDescription = null, tint = accentTertiary, modifier = Modifier.size(12.dp))
                                            Text(
                                                text = layer.text,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Bright vertical Playhead needle across all tracks
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val x = (playFrac * size.width).coerceIn(0f, size.width)
                    drawCircle(
                        color = Color.White,
                        radius = 5.5f,
                        center = Offset(x, 7f)
                    )
                    drawLine(
                        color = Color.White,
                        start = Offset(x, 7f),
                        end = Offset(x, size.height),
                        strokeWidth = 2.8f
                    )
                }
            }

            if (!isBatchCutterMode) {
                Spacer(Modifier.width(8.dp))
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(Modifier.height(14.dp))
                    TrackPlusMiniButton(
                        accent = accentPrimary,
                        contentDescription = lStr(R.string.editor_tool_add_clip),
                        heightDp = 54,
                        testTag = "track_add_media_btn",
                        onClick = onAddClipClick
                    )
                    TrackPlusMiniButton(
                        accent = accentSecondary,
                        contentDescription = lStr(R.string.editor_tool_add_audio),
                        heightDp = 36,
                        testTag = "track_add_audio_btn",
                        onClick = onAddAudioLayerClick
                    )
                    TrackPlusMiniButton(
                        accent = accentTertiary,
                        contentDescription = lStr(R.string.editor_tool_add_text),
                        heightDp = 32,
                        testTag = "track_add_text_btn",
                        onClick = onAddTextLayerClick
                    )
                }
            }
        }
    }
}

@Composable
private fun LaneTagBadge(label: String, color: Color, heightDp: Int) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
        modifier = Modifier
            .width(32.dp)
            .height(heightDp.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 9.sp),
                color = color
            )
        }
    }
}

@Composable
private fun TrackPlusMiniButton(
    accent: Color,
    contentDescription: String,
    heightDp: Int,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier
            .size(width = 36.dp, height = heightDp.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Add, contentDescription = contentDescription, tint = accent, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun TimelineToolAdjustmentPanel(
    drawer: TimelineToolDrawer,
    clip: TimelineClip?,
    audioLayer: AudioLayer?,
    textLayer: TextLayer?,
    playheadMs: Long,
    totalTimelineMs: Long,
    aspectRatio: EditorAspectRatio,
    outputFormat: EditorOutputFormat,
    accent: Color,
    accentSecondary: Color,
    accentTertiary: Color,
    onUpdateClip: ((TimelineClip) -> TimelineClip) -> Unit,
    onUpdateAudioLayer: ((AudioLayer) -> AudioLayer) -> Unit,
    onMoveAudioLayerStart: (String, Long, Boolean) -> Unit,
    onMoveAudioLayerOrder: (String, Int) -> Unit,
    onSplitAudioLayer: (Long) -> Unit,
    onDeleteAudioLayer: () -> Unit,
    onUpdateTextLayer: ((TextLayer) -> TextLayer) -> Unit,
    onMoveTextWindow: (String, Long, Boolean) -> Unit,
    onOpenEditTextDialog: (TextLayer) -> Unit,
    onDeleteTextLayer: () -> Unit,
    onAspectRatioChange: (EditorAspectRatio) -> Unit,
    onOutputFormatChange: (EditorOutputFormat) -> Unit,
    onSeekMs: (Long) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF131A26),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (drawer) {
                TimelineToolDrawer.TRIM -> {
                    clip ?: return@Column
                    Text(
                        text = "${lStr(R.string.editor_tool_trim)}: ${formatMillisPrecise(clip.trimStartMs)} → ${formatMillisPrecise(clip.trimEndMs)}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    val maxMs = clip.totalSourceDurationMs.coerceAtLeast(1000L).toFloat()
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilledTonalButton(
                            onClick = {
                                val nextStart = playheadMs.coerceIn(0L, clip.trimEndMs - 300L)
                                onUpdateClip { it.copy(trimStartMs = nextStart) }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(lStr(R.string.cutter_set_start), style = MaterialTheme.typography.labelSmall)
                        }
                        FilledTonalButton(
                            onClick = {
                                val nextEnd = playheadMs.coerceIn(clip.trimStartMs + 300L, clip.totalSourceDurationMs)
                                onUpdateClip { it.copy(trimEndMs = nextEnd) }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(lStr(R.string.cutter_set_end), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Slider(
                        value = clip.trimStartMs.toFloat(),
                        onValueChange = { v ->
                            val s = v.toLong().coerceIn(0L, clip.trimEndMs - 300L)
                            onUpdateClip { it.copy(trimStartMs = s) }
                            onSeekMs(s)
                        },
                        valueRange = 0f..maxMs,
                        colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
                    )
                    Slider(
                        value = clip.trimEndMs.toFloat(),
                        onValueChange = { v ->
                            val e = v.toLong().coerceIn(clip.trimStartMs + 300L, clip.totalSourceDurationMs)
                            onUpdateClip { it.copy(trimEndMs = e) }
                        },
                        valueRange = 0f..maxMs,
                        colors = SliderDefaults.colors(thumbColor = accentSecondary, activeTrackColor = accentSecondary)
                    )
                }

                TimelineToolDrawer.SPEED -> {
                    clip ?: return@Column
                    Text(
                        text = "${lStr(R.string.editor_tool_speed)}: ${"%.2f".format(clip.speed)}x",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Slider(
                        value = clip.speed,
                        onValueChange = { s -> onUpdateClip { it.copy(speed = s.coerceIn(0.25f, 4.0f)) } },
                        valueRange = 0.25f..4.0f,
                        colors = SliderDefaults.colors(thumbColor = accentSecondary, activeTrackColor = accentSecondary)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f).forEach { sp ->
                            FilterChip(
                                selected = abs(clip.speed - sp) < 0.04f,
                                onClick = { onUpdateClip { it.copy(speed = sp) } },
                                label = { Text("${sp}x", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                TimelineToolDrawer.VOLUME -> {
                    clip ?: return@Column
                    Text(
                        text = "${lStr(R.string.editor_tool_volume)}: ${(clip.volume * 100).toInt()}% • Fade ${clip.fadeInMs / 1000f}s / ${clip.fadeOutMs / 1000f}s",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Slider(
                        value = clip.volume,
                        onValueChange = { v -> onUpdateClip { it.copy(volume = v.coerceIn(0f, 2.0f)) } },
                        valueRange = 0f..2.0f,
                        colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilterChip(
                            selected = clip.fadeInMs > 0L,
                            onClick = { onUpdateClip { it.copy(fadeInMs = if (it.fadeInMs > 0L) 0L else 1500L) } },
                            label = { Text("Fade In 1.5s", style = MaterialTheme.typography.labelSmall) }
                        )
                        FilterChip(
                            selected = clip.fadeOutMs > 0L,
                            onClick = { onUpdateClip { it.copy(fadeOutMs = if (it.fadeOutMs > 0L) 0L else 2000L) } },
                            label = { Text("Fade Out 2.0s", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                TimelineToolDrawer.FILTER -> {
                    clip ?: return@Column
                    Text(
                        text = lStr(R.string.editor_tool_filter),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        EditorVideoFilter.entries.forEach { flt ->
                            FilterChip(
                                selected = clip.filter == flt,
                                onClick = { onUpdateClip { it.copy(filter = flt) } },
                                label = { Text(flt.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                TimelineToolDrawer.RATIO -> {
                    Text(
                        text = lStr(R.string.editor_tool_ratio),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        EditorAspectRatio.entries.forEach { r ->
                            FilterChip(
                                selected = aspectRatio == r,
                                onClick = { onAspectRatioChange(r) },
                                label = { Text(r.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        EditorOutputFormat.entries.forEach { fmt ->
                            FilterChip(
                                selected = outputFormat == fmt,
                                onClick = { onOutputFormatChange(fmt) },
                                label = { Text(fmt.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                TimelineToolDrawer.AUDIO_LAYER -> {
                    if (audioLayer == null) {
                        Text(
                            text = lStr(R.string.editor_no_audio_layers),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.7f)
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${audioLayer.title} (${formatMillisPrecise(audioLayer.timelineStartMs)})",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = accentSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(
                                    onClick = { onUpdateAudioLayer { it.copy(isMuted = !it.isMuted) } },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = if (audioLayer.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                        contentDescription = lStr(R.string.editor_mute),
                                        tint = if (audioLayer.isMuted) Color(0xFFFF6B6B) else accentSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onSplitAudioLayer(playheadMs) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.CallSplit, contentDescription = lStr(R.string.editor_tool_split), tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = onDeleteAudioLayer,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = lStr(R.string.editor_tool_delete), tint = Color(0xFFFF6B6B), modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        // Start Offset + Nudge + Order controls
                        Text(
                            text = "${lStr(R.string.editor_start_offset)}: ${formatMillisPrecise(audioLayer.timelineStartMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                        Slider(
                            value = audioLayer.timelineStartMs.toFloat(),
                            onValueChange = { onMoveAudioLayerStart(audioLayer.id, it.toLong(), false) },
                            valueRange = 0f..totalTimelineMs.coerceAtLeast(1000L).toFloat(),
                            colors = SliderDefaults.colors(thumbColor = accentSecondary, activeTrackColor = accentSecondary)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = false,
                                onClick = { onMoveAudioLayerStart(audioLayer.id, audioLayer.timelineStartMs - 500L, true) },
                                label = { Text("-0.5s", style = MaterialTheme.typography.labelSmall) }
                            )
                            FilterChip(
                                selected = false,
                                onClick = { onMoveAudioLayerStart(audioLayer.id, audioLayer.timelineStartMs + 500L, true) },
                                label = { Text("+0.5s", style = MaterialTheme.typography.labelSmall) }
                            )
                            FilterChip(
                                selected = false,
                                onClick = { onMoveAudioLayerOrder(audioLayer.id, -1) },
                                label = { Text("${lStr(R.string.editor_layer_order)} ◀", style = MaterialTheme.typography.labelSmall) }
                            )
                            FilterChip(
                                selected = false,
                                onClick = { onMoveAudioLayerOrder(audioLayer.id, +1) },
                                label = { Text("${lStr(R.string.editor_layer_order)} ▶", style = MaterialTheme.typography.labelSmall) }
                            )
                            FilterChip(
                                selected = audioLayer.fadeInMs > 0L,
                                onClick = { onUpdateAudioLayer { it.copy(fadeInMs = if (it.fadeInMs > 0L) 0L else 1200L) } },
                                label = { Text("Fade In", style = MaterialTheme.typography.labelSmall) }
                            )
                            FilterChip(
                                selected = audioLayer.fadeOutMs > 0L,
                                onClick = { onUpdateAudioLayer { it.copy(fadeOutMs = if (it.fadeOutMs > 0L) 0L else 1500L) } },
                                label = { Text("Fade Out", style = MaterialTheme.typography.labelSmall) }
                            )
                        }

                        Text(
                            text = "${lStr(R.string.editor_tool_volume)}: ${(audioLayer.volume * 100).toInt()}% • ${"%.2f".format(audioLayer.speed)}x",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        Slider(
                            value = audioLayer.volume,
                            onValueChange = { v -> onUpdateAudioLayer { it.copy(volume = v.coerceIn(0f, 1.5f)) } },
                            valueRange = 0f..1.5f,
                            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
                        )
                    }
                }

                TimelineToolDrawer.TEXT_LAYER -> {
                    if (textLayer == null) {
                        Text(
                            text = lStr(R.string.editor_no_text_layers),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.7f)
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "\"${textLayer.text}\"",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = accentTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(
                                    onClick = { onOpenEditTextDialog(textLayer) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = lStr(R.string.editor_text_edit), tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = onDeleteTextLayer,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = lStr(R.string.editor_tool_delete), tint = Color(0xFFFF6B6B), modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        // Color Swatches & Pill Background toggle
                        val palette = remember {
                            listOf(
                                Color.White,
                                Color(0xFFFFE066),
                                Color(0xFF4EF2FF),
                                Color(0xFFFF6BB5),
                                Color(0xFF6BFFB8)
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            palette.forEach { swatch ->
                                val argb = swatch.toArgb()
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(swatch)
                                        .border(
                                            width = if (textLayer.colorArgb == argb) 2.5.dp else 1.dp,
                                            color = if (textLayer.colorArgb == argb) accent else Color.White.copy(alpha = 0.35f),
                                            shape = CircleShape
                                        )
                                        .clickable { onUpdateTextLayer { it.copy(colorArgb = argb) } }
                                )
                            }
                            FilterChip(
                                selected = textLayer.bgColorArgb != 0,
                                onClick = {
                                    onUpdateTextLayer {
                                        it.copy(bgColorArgb = if (it.bgColorArgb == 0) 0x99000000.toInt() else 0)
                                    }
                                },
                                label = { Text("Pill BG", style = MaterialTheme.typography.labelSmall) }
                            )
                            FilterChip(
                                selected = false,
                                onClick = { onMoveTextWindow(textLayer.id, textLayer.timelineStartMs - 500L, true) },
                                label = { Text("-0.5s", style = MaterialTheme.typography.labelSmall) }
                            )
                            FilterChip(
                                selected = false,
                                onClick = { onMoveTextWindow(textLayer.id, textLayer.timelineStartMs + 500L, true) },
                                label = { Text("+0.5s", style = MaterialTheme.typography.labelSmall) }
                            )
                        }

                        Text(
                            text = "${lStr(R.string.editor_text_size)}: ${"%.1f".format(textLayer.fontScale)}x • ${formatMillisPrecise(textLayer.timelineStartMs)} → ${formatMillisPrecise(textLayer.timelineEndMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        Slider(
                            value = textLayer.fontScale,
                            onValueChange = { sc -> onUpdateTextLayer { it.copy(fontScale = sc.coerceIn(0.6f, 2.2f)) } },
                            valueRange = 0.6f..2.2f,
                            colors = SliderDefaults.colors(thumbColor = accentTertiary, activeTrackColor = accentTertiary)
                        )
                    }
                }

                TimelineToolDrawer.NONE -> {}
            }
        }
    }
}

@Composable
private fun PrismCutDockToolButton(
    icon: ImageVector,
    label: String,
    accent: Color,
    selected: Boolean = false,
    enabled: Boolean = true,
    testTag: String? = null,
    onClick: () -> Unit
) {
    val alpha = if (enabled) 1f else 0.35f
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) accent.copy(alpha = 0.22f) else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, accent.copy(alpha = 0.7f)) else null,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .let { if (testTag != null) it.testTag(testTag) else it }
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = (if (selected) accent else Color.White).copy(alpha = alpha),
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = Color.White.copy(alpha = alpha),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun BatchNamingBoxWorkspace(
    bulkText: String,
    segments: List<CutterSegment>,
    isSourceVideo: Boolean,
    batchOutputFormat: EditorOutputFormat,
    accent: Color,
    accentSecondary: Color,
    onBulkTextChange: (String) -> Unit,
    onApplyNames: () -> Unit,
    onLoadCurrent: () -> Unit,
    onAutoSplitToCount: () -> Unit,
    modifier: Modifier = Modifier
) {
    val parsedLines = remember(bulkText) { MediaEditorEngine.parseBulkCutterNames(bulkText) }
    val matchedCount = minOf(parsedLines.size, segments.size)

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = lStr(R.string.cutter_bulk_title),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = accent.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
            ) {
                Text(
                    text = lStr(R.string.cutter_bulk_matched_count, matchedCount, segments.size),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = accent,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        OutlinedTextField(
            value = bulkText,
            onValueChange = onBulkTextChange,
            singleLine = false,
            minLines = 4,
            maxLines = 7,
            placeholder = {
                Text(
                    text = lStr(R.string.cutter_bulk_placeholder),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                )
            },
            label = { Text(lStr(R.string.cutter_bulk_hint)) },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("cutter_bulk_names_input")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalButton(
                onClick = onApplyNames,
                enabled = parsedLines.isNotEmpty(),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = accent.copy(alpha = 0.24f),
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.testTag("cutter_apply_bulk_names_btn")
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(15.dp), tint = accent)
                Spacer(Modifier.width(4.dp))
                Text(lStr(R.string.cutter_bulk_apply), style = MaterialTheme.typography.labelMedium)
            }

            if (parsedLines.size in 2..50 && parsedLines.size != segments.size) {
                FilledTonalButton(
                    onClick = onAutoSplitToCount,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = accentSecondary.copy(alpha = 0.22f),
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("cutter_match_bulk_count_btn")
                ) {
                    Icon(Icons.Rounded.ContentCut, contentDescription = null, modifier = Modifier.size(15.dp), tint = accentSecondary)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        lStr(R.string.cutter_bulk_match_split, parsedLines.size),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            OutlinedButton(
                onClick = onLoadCurrent,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(lStr(R.string.cutter_bulk_load_current), style = MaterialTheme.typography.labelSmall)
            }

            if (bulkText.isNotEmpty()) {
                TextButton(
                    onClick = { onBulkTextChange("") },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.ClearAll, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(lStr(R.string.cutter_bulk_clear), style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        // Live mapping preview so users see exact filename -> slice time window
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFF101723),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = lStr(R.string.cutter_bulk_preview_title),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = accentSecondary
                )
                val usedPreviewKeys = mutableSetOf<String>()
                segments.forEachIndexed { idx, seg ->
                    val rawCandidate = parsedLines.getOrNull(idx) ?: seg.title
                    val sliceExt = when {
                        seg.extractAudioOnly && !batchOutputFormat.isAudioOnly -> "m4a"
                        batchOutputFormat == EditorOutputFormat.MP3_320 -> "mp3"
                        batchOutputFormat == EditorOutputFormat.M4A_AAC -> "m4a"
                        batchOutputFormat == EditorOutputFormat.WAV_PCM -> "wav"
                        isSourceVideo -> "mp4"
                        else -> "m4a"
                    }
                    val resolvedName = MediaEditorEngine.resolveUniqueCutterOutputBaseName(
                        desiredName = rawCandidate,
                        ext = sliceExt,
                        usedKeys = usedPreviewKeys,
                        fallbackIndex = idx + 1
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "#${seg.index}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = accent
                        )
                        Text(
                            text = "$resolvedName.$sliceExt",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${formatMillisPrecise(seg.startMs)}–${formatMillisPrecise(seg.endMs)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CutterSegmentRowCard(
    segment: CutterSegment,
    isSourceVideo: Boolean,
    batchOutputFormat: EditorOutputFormat,
    accent: Color,
    accentSecondary: Color,
    canDelete: Boolean,
    onRenameInline: (String) -> Unit,
    onToggleAudioOnly: () -> Unit,
    onPlaySegment: () -> Unit,
    onSetStartNow: () -> Unit,
    onSetEndNow: () -> Unit,
    onEditClick: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF131A26),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.09f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.75f)),
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "${segment.index}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = accent
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    OutlinedTextField(
                        value = segment.title,
                        onValueChange = onRenameInline,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        ),
                        placeholder = {
                            Text(
                                text = lStr(R.string.lib_rename_hint),
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cutter_slice_name_input_${segment.index}")
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "${formatMillisPrecise(segment.startMs)} → ${formatMillisPrecise(segment.endMs)}  (${formatMillisPrecise(segment.durationMs)})",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = accentSecondary
                    )
                }

                IconButton(onClick = onPlaySegment, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play segment", tint = accentSecondary, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onEditClick, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.Edit, contentDescription = lStr(R.string.lib_rename), tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(16.dp))
                }
                if (canDelete) {
                    IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = lStr(R.string.editor_tool_delete), tint = Color(0xFFFF6B6B), modifier = Modifier.size(16.dp))
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.White.copy(alpha = 0.07f),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onSetStartNow)
                ) {
                    Text(
                        text = lStr(R.string.cutter_set_start),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.White.copy(alpha = 0.07f),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onSetEndNow)
                ) {
                    Text(
                        text = lStr(R.string.cutter_set_end),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }
                if (isSourceVideo && !batchOutputFormat.isAudioOnly) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (segment.extractAudioOnly) accentSecondary.copy(alpha = 0.22f) else accent.copy(alpha = 0.16f),
                        border = BorderStroke(
                            1.dp,
                            if (segment.extractAudioOnly) accentSecondary.copy(alpha = 0.7f) else accent.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onToggleAudioOnly)
                            .testTag("cutter_slice_audio_toggle_${segment.index}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (segment.extractAudioOnly) Icons.Rounded.MusicNote else Icons.Rounded.Videocam,
                                contentDescription = null,
                                tint = if (segment.extractAudioOnly) accentSecondary else accent,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (segment.extractAudioOnly) lStr(R.string.cutter_slice_audio_only) else lStr(R.string.cutter_slice_video),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatMillisPrecise(ms: Long): String {
    val safeMs = ms.coerceAtLeast(0L)
    val totalSec = safeMs / 1000L
    val tenths = (safeMs % 1000L) / 100L
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) {
        String.format(Locale.US, "%d:%02d:%02d.%d", h, m, s, tenths)
    } else {
        String.format(Locale.US, "%02d:%02d.%d", m, s, tenths)
    }
}
