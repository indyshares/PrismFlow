package com.example.ui.screens

import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoFixHigh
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
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VideoFile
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.data.model.DownloadMode
import com.example.data.model.formatDuration
import com.example.engine.CutterSegment
import com.example.engine.EditorAspectRatio
import com.example.engine.EditorOutputFormat
import com.example.engine.EditorVideoFilter
import com.example.engine.TimelineClip
import com.example.ui.StudioEditorTab
import com.example.ui.StudioEditorUiState
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGradientButton
import com.example.ui.lStr
import com.example.ui.theme.LocalLiquidExtras
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale

private enum class TimelineToolDrawer {
    NONE,
    TRIM,
    SPEED,
    VOLUME,
    FILTER,
    RATIO
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@OptIn(UnstableApi::class)
@Composable
fun StudioEditorScreen(
    state: StudioEditorUiState,
    completedItems: List<DownloadEntity>,
    initialCutterMode: Boolean,
    onSelectTab: (StudioEditorTab) -> Unit,
    onLoadLibraryItem: (DownloadEntity, Boolean, Boolean) -> Unit,
    onLoadLocalUri: (Uri, Boolean, Boolean) -> Unit,
    onSelectClip: (String) -> Unit,
    onUndoTimeline: () -> Unit,
    onSplitAtPlayhead: (Long) -> Unit,
    onDeleteSelectedClip: () -> Unit,
    onUpdateSelectedClip: ((TimelineClip) -> TimelineClip) -> Unit,
    onAspectRatioChange: (EditorAspectRatio) -> Unit,
    onOutputFormatChange: (EditorOutputFormat) -> Unit,
    onRunVocalCut: () -> Unit,
    onExportTimeline: (String?) -> Unit,
    onAddCutterSplit: (Long) -> Unit,
    onAutoDetectSilence: () -> Unit,
    onSplitEqualParts: (Int) -> Unit,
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
        if (state.sourcePathOrUri == null) {
            onSelectTab(if (initialCutterMode) StudioEditorTab.BATCH_CUTTER else StudioEditorTab.TIMELINE)
        }
    }

    var showSourcePickerSheet by remember { mutableStateOf(false) }
    var appendOnPick by remember { mutableStateOf(false) }
    var activeDrawer by rememberSaveable { mutableStateOf(TimelineToolDrawer.NONE) }
    var zoomFactor by rememberSaveable { mutableIntStateOf(1) }
    var showExportDialog by remember { mutableStateOf(false) }
    var exportNameDraft by remember { mutableStateOf("") }
    var showEqualPartsDialog by remember { mutableStateOf(false) }
    var equalPartsInput by remember { mutableStateOf("10") }
    var editingSegment by remember { mutableStateOf<CutterSegment?>(null) }

    val devicePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onLoadLocalUri(uri, state.activeTab == StudioEditorTab.BATCH_CUTTER, appendOnPick)
            appendOnPick = false
        }
    }

    // Real Media3 ExoPlayer preview synced with playhead & filters
    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build()
    }
    var isPlaying by remember { mutableStateOf(false) }
    var playheadMs by remember { mutableStateOf(0L) }
    var segmentPreviewEndMs by remember { mutableStateOf<Long?>(null) }

    val selectedClip = remember(state.clips, state.selectedClipId) {
        state.clips.firstOrNull { it.id == state.selectedClipId } ?: state.clips.firstOrNull()
    }
    val totalTimelineMs = remember(state.clips, state.sourceDurationMs, state.activeTab) {
        if (state.activeTab == StudioEditorTab.BATCH_CUTTER) {
            state.sourceDurationMs.coerceAtLeast(1000L)
        } else {
            state.clips.sumOf { it.effectiveDurationMs }.coerceAtLeast(state.sourceDurationMs).coerceAtLeast(1000L)
        }
    }

    val activePlaySource = remember(state.sourcePathOrUri, selectedClip?.sourcePathOrUri, state.activeTab) {
        if (state.activeTab == StudioEditorTab.TIMELINE && selectedClip != null) {
            selectedClip.sourcePathOrUri
        } else {
            state.sourcePathOrUri
        }
    }

    LaunchedEffect(activePlaySource) {
        if (!activePlaySource.isNullOrBlank()) {
            val mediaUri = if (activePlaySource.startsWith("content://") || activePlaySource.startsWith("file://")) {
                Uri.parse(activePlaySource)
            } else {
                Uri.fromFile(File(activePlaySource))
            }
            exoPlayer.setMediaItem(MediaItem.fromUri(mediaUri))
            exoPlayer.prepare()
            exoPlayer.playWhenReady = false
            isPlaying = false
            playheadMs = 0L
        }
    }

    // Apply live playback speed & volume from active Timeline clip
    LaunchedEffect(selectedClip?.speed, selectedClip?.volume, state.activeTab) {
        if (state.activeTab == StudioEditorTab.TIMELINE && selectedClip != null) {
            exoPlayer.setPlaybackSpeed(selectedClip.speed.coerceIn(0.25f, 4.0f))
            exoPlayer.volume = selectedClip.volume.coerceIn(0f, 1.5f)
        } else {
            exoPlayer.setPlaybackSpeed(1.0f)
            exoPlayer.volume = 1.0f
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(isPlaying, segmentPreviewEndMs) {
        while (isPlaying) {
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            playheadMs = pos
            val previewEnd = segmentPreviewEndMs
            if (previewEnd != null && pos >= previewEnd) {
                exoPlayer.pause()
                segmentPreviewEndMs = null
            }
            delay(65L)
        }
    }

    fun seekToMs(targetMs: Long) {
        val clamped = targetMs.coerceIn(0L, totalTimelineMs)
        playheadMs = clamped
        segmentPreviewEndMs = null
        exoPlayer.seekTo(clamped)
    }

    fun togglePlayPause() {
        if (activePlaySource.isNullOrBlank()) return
        segmentPreviewEndMs = null
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            if (exoPlayer.playbackState == Player.STATE_ENDED) {
                exoPlayer.seekTo(0L)
            }
            exoPlayer.play()
        }
    }

    fun previewSegment(seg: CutterSegment) {
        if (activePlaySource.isNullOrBlank()) return
        segmentPreviewEndMs = seg.endMs
        playheadMs = seg.startMs
        exoPlayer.seekTo(seg.startMs)
        exoPlayer.play()
    }

    BackHandler {
        exoPlayer.pause()
        onExit()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0D14))
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // 1. CapCut-style Top Bar (Back | Mode Switcher | Export Pill)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = {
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
                            onClick = { onSelectTab(StudioEditorTab.TIMELINE) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("editor_tab_timeline")
                        )
                        EditorModeTabPill(
                            label = lStr(R.string.editor_tab_cutter),
                            selected = state.activeTab == StudioEditorTab.BATCH_CUTTER,
                            accent = extras.accentTertiary,
                            onClick = { onSelectTab(StudioEditorTab.BATCH_CUTTER) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("editor_tab_cutter")
                        )
                    }
                }

                // Export CTA (CapCut signature bright button at top right)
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
                // Empty state: Pick media right away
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
                                    onClick = {
                                        appendOnPick = false
                                        showSourcePickerSheet = true
                                    },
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
                                        appendOnPick = false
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
                // 2. Preview Canvas Stage (Real Video Player or Audio Spectrum Visualizer)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(195.dp)
                        .padding(horizontal = 12.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF05070B))
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
                        .clickable { togglePlayPause() },
                    contentAlignment = Alignment.Center
                ) {
                    val activeFilter = selectedClip?.filter ?: EditorVideoFilter.NONE
                    val activeRot = selectedClip?.rotationDeg ?: 0
                    val previewAspect = state.aspectRatio.ratioValue

                    val previewMod = if (previewAspect != null && state.isSourceVideo) {
                        Modifier
                            .fillMaxHeight()
                            .aspectRatio(previewAspect.coerceIn(0.45f, 2.2f), matchHeightConstraintsFirst = true)
                    } else {
                        Modifier.fillMaxSize()
                    }

                    if (state.isSourceVideo) {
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

                            // Live visual filter overlay approximation on video frame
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
                        // Sleek Audio Visualizer Preview (great for MP3 multi-song mixes!)
                        AudioPreviewVisualizerCanvas(
                            title = state.sourceTitle,
                            peaks = state.waveformPeaks,
                            progressFraction = (playheadMs.toFloat() / totalTimelineMs.toFloat()).coerceIn(0f, 1f),
                            isPlaying = isPlaying,
                            accentA = extras.accentPrimary,
                            accentB = extras.accentTertiary
                        )
                    }

                    // Top corner badges on preview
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
                        if ((selectedClip?.speed ?: 1f) != 1f && state.activeTab == StudioEditorTab.TIMELINE) {
                            PreviewTagPill("${"%.2f".format(selectedClip?.speed ?: 1f)}x", extras.accentTertiary)
                        }
                    }

                    IconButton(
                        onClick = {
                            appendOnPick = false
                            showSourcePickerSheet = true
                        },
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
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Play",
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }
                }

                // 3. Transport Bar (Timecode | -5s / Play / +5s | Undo / Zoom)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${formatMillisPrecise(playheadMs)} / ${formatMillisPrecise(totalTimelineMs)}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        ),
                        color = extras.accentPrimary
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(onClick = { seekToMs(playheadMs - 5_000L) }, modifier = Modifier.size(38.dp)) {
                            Icon(Icons.Rounded.Replay5, contentDescription = "-5s", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Surface(
                            shape = CircleShape,
                            color = extras.accentPrimary.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, extras.accentPrimary),
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable { togglePlayPause() }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        IconButton(onClick = { seekToMs(playheadMs + 5_000L) }, modifier = Modifier.size(38.dp)) {
                            Icon(Icons.Rounded.Forward5, contentDescription = "+5s", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (state.activeTab == StudioEditorTab.TIMELINE && state.undoStack.isNotEmpty()) {
                            IconButton(onClick = onUndoTimeline, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                        IconButton(
                            onClick = { zoomFactor = if (zoomFactor > 1) zoomFactor / 2 else 1 },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Rounded.ZoomOut, contentDescription = "Zoom Out", tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(18.dp))
                        }
                        Text(
                            text = "${zoomFactor}x",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                        IconButton(
                            onClick = { zoomFactor = if (zoomFactor < 8) zoomFactor * 2 else 8 },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom In", tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // 4. Interactive Waveform / Clip Timeline Track
                CapCutWaveformTimeline(
                    isBatchCutterMode = state.activeTab == StudioEditorTab.BATCH_CUTTER,
                    clips = state.clips,
                    selectedClipId = selectedClip?.id,
                    cutterSegments = state.cutterSegments,
                    peaks = state.waveformPeaks,
                    playheadMs = playheadMs,
                    totalDurationMs = totalTimelineMs,
                    zoomFactor = zoomFactor,
                    accentPrimary = extras.accentPrimary,
                    accentSecondary = extras.accentSecondary,
                    accentTertiary = extras.accentTertiary,
                    onSeekMs = ::seekToMs,
                    onSelectClip = onSelectClip,
                    onAddClipClick = {
                        appendOnPick = true
                        showSourcePickerSheet = true
                    }
                )

                Spacer(Modifier.height(6.dp))

                // 5. Mode-specific Lower Workspace
                if (state.activeTab == StudioEditorTab.TIMELINE) {
                    // Contextual Tool Panel (Trim / Speed / Volume / Filter / Ratio)
                    AnimatedVisibility(visible = activeDrawer != TimelineToolDrawer.NONE && selectedClip != null) {
                        selectedClip?.let { clip ->
                            TimelineToolAdjustmentPanel(
                                drawer = activeDrawer,
                                clip = clip,
                                playheadMs = playheadMs,
                                aspectRatio = state.aspectRatio,
                                outputFormat = state.outputFormat,
                                accent = extras.accentPrimary,
                                accentSecondary = extras.accentSecondary,
                                onUpdateClip = onUpdateSelectedClip,
                                onAspectRatioChange = onAspectRatioChange,
                                onOutputFormatChange = onOutputFormatChange,
                                onSeekMs = ::seekToMs
                            )
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    // CapCut Signature Bottom Horizontal Toolbar
                    Surface(
                        color = Color(0xFF101520),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CapCutDockToolButton(
                                icon = Icons.AutoMirrored.Rounded.CallSplit,
                                label = lStr(R.string.editor_tool_split),
                                accent = extras.accentPrimary,
                                onClick = { onSplitAtPlayhead(playheadMs) },
                                testTag = "tool_split_btn"
                            )
                            CapCutDockToolButton(
                                icon = Icons.Rounded.ContentCut,
                                label = lStr(R.string.editor_tool_trim),
                                selected = activeDrawer == TimelineToolDrawer.TRIM,
                                accent = extras.accentPrimary,
                                onClick = {
                                    activeDrawer = if (activeDrawer == TimelineToolDrawer.TRIM) TimelineToolDrawer.NONE else TimelineToolDrawer.TRIM
                                }
                            )
                            CapCutDockToolButton(
                                icon = Icons.Rounded.Speed,
                                label = lStr(R.string.editor_tool_speed),
                                selected = activeDrawer == TimelineToolDrawer.SPEED,
                                accent = extras.accentSecondary,
                                onClick = {
                                    activeDrawer = if (activeDrawer == TimelineToolDrawer.SPEED) TimelineToolDrawer.NONE else TimelineToolDrawer.SPEED
                                }
                            )
                            CapCutDockToolButton(
                                icon = Icons.Rounded.Tune,
                                label = lStr(R.string.editor_tool_volume),
                                selected = activeDrawer == TimelineToolDrawer.VOLUME,
                                accent = extras.accentPrimary,
                                onClick = {
                                    activeDrawer = if (activeDrawer == TimelineToolDrawer.VOLUME) TimelineToolDrawer.NONE else TimelineToolDrawer.VOLUME
                                }
                            )
                            CapCutDockToolButton(
                                icon = Icons.Rounded.AutoFixHigh,
                                label = lStr(R.string.editor_tool_filter),
                                selected = activeDrawer == TimelineToolDrawer.FILTER,
                                accent = extras.accentTertiary,
                                onClick = {
                                    activeDrawer = if (activeDrawer == TimelineToolDrawer.FILTER) TimelineToolDrawer.NONE else TimelineToolDrawer.FILTER
                                }
                            )
                            CapCutDockToolButton(
                                icon = Icons.Rounded.AspectRatio,
                                label = lStr(R.string.editor_tool_ratio),
                                selected = activeDrawer == TimelineToolDrawer.RATIO,
                                accent = extras.accentSecondary,
                                onClick = {
                                    activeDrawer = if (activeDrawer == TimelineToolDrawer.RATIO) TimelineToolDrawer.NONE else TimelineToolDrawer.RATIO
                                }
                            )
                            CapCutDockToolButton(
                                icon = Icons.Rounded.Rotate90DegreesCw,
                                label = lStr(R.string.editor_tool_rotate),
                                accent = Color.White,
                                onClick = {
                                    onUpdateSelectedClip { c -> c.copy(rotationDeg = (c.rotationDeg + 90) % 360) }
                                }
                            )
                            CapCutDockToolButton(
                                icon = Icons.Rounded.GraphicEq,
                                label = lStr(R.string.editor_tool_vocal_cut),
                                accent = extras.accentSecondary,
                                onClick = onRunVocalCut
                            )
                            CapCutDockToolButton(
                                icon = Icons.Rounded.Add,
                                label = lStr(R.string.editor_tool_add_clip),
                                accent = extras.accentPrimary,
                                onClick = {
                                    appendOnPick = true
                                    showSourcePickerSheet = true
                                }
                            )
                            CapCutDockToolButton(
                                icon = Icons.Rounded.DeleteOutline,
                                label = lStr(R.string.editor_tool_delete),
                                accent = extras.statusError,
                                enabled = state.clips.size > 1,
                                onClick = onDeleteSelectedClip
                            )
                        }
                    }
                } else {
                    // BATCH CUTTER MODE: Cut long MP3/Video into N separate files -> Cutter/<Folder>
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Quick Split Tools Row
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

                        // Output Folder Name ("Cutter / <Folder>") + Format Chips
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

                        // Segments List (each item = 1 output file)
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(state.cutterSegments, key = { it.id }) { seg ->
                                CutterSegmentRowCard(
                                    segment = seg,
                                    accent = extras.accentTertiary,
                                    accentSecondary = extras.accentPrimary,
                                    canDelete = state.cutterSegments.size > 1,
                                    onPlaySegment = { previewSegment(seg) },
                                    onSetStartNow = {
                                        onUpdateCutterSegment(seg.id, seg.title, playheadMs, seg.endMs)
                                    },
                                    onSetEndNow = {
                                        onUpdateCutterSegment(seg.id, seg.title, seg.startMs, playheadMs)
                                    },
                                    onEditClick = { editingSegment = seg },
                                    onDelete = { onDeleteCutterSegment(seg.id) }
                                )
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

        // Export / Processing Progress Overlay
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

    // Source Picker Modal Sheet (Library + Device Storage)
    if (showSourcePickerSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSourcePickerSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color(0xFF121824)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = lStr(R.string.editor_pick_source),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    FilledTonalButton(
                        onClick = {
                            showSourcePickerSheet = false
                            devicePickerLauncher.launch(arrayOf("audio/*", "video/*"))
                        }
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(lStr(R.string.studio_pick_device))
                    }
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.1f))

                val validItems = remember(completedItems) {
                    completedItems.filter {
                        val ext = it.outputFilePath?.substringAfterLast('.', "")?.lowercase().orEmpty()
                        ext != "mid" && ext != "midi"
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(validItems, key = { it.id }) { item ->
                        val isAudio = item.mode == DownloadMode.AUDIO_ONLY
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFF1B2332),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    showSourcePickerSheet = false
                                    onLoadLibraryItem(
                                        item,
                                        state.activeTab == StudioEditorTab.BATCH_CUTTER,
                                        appendOnPick
                                    )
                                    appendOnPick = false
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (isAudio) Icons.Rounded.AudioFile else Icons.Rounded.VideoFile,
                                    contentDescription = null,
                                    tint = if (isAudio) extras.accentSecondary else extras.accentPrimary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${formatDuration(item.durationSec)} • ${item.displayCodecLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.65f)
                                    )
                                }
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = extras.accentPrimary)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Export Dialog for Timeline Edit Mode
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

    // Equal N Parts Dialog (e.g., split into 10 files)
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

    // Rename Segment Title Dialog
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
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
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
            .padding(horizontal = 18.dp, vertical = 14.dp),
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
                .height(86.dp)
        ) {
            val count = peaks.size.coerceAtLeast(32)
            val barW = (size.width / count.toFloat())
            val activeCutoff = (progressFraction * count).toInt()
            for (i in 0 until count) {
                val amp = if (i < peaks.size) peaks[i] else 0.3f
                val pulseBoost = if (isPlaying && kotlin.math.abs(i - activeCutoff) < 4) 1.18f else 1f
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
            text = if (isPlaying) "PLAYING AUDIO STREAM" else "TAP WAVEFORM OR CANVAS TO SCRUB / PLAY",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = Color.White.copy(alpha = 0.55f)
        )
    }
}

@Composable
private fun CapCutWaveformTimeline(
    isBatchCutterMode: Boolean,
    clips: List<TimelineClip>,
    selectedClipId: String?,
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
    onAddClipClick: () -> Unit
) {
    val scrollState = rememberScrollState()
    val trackWidthDp = (340 * zoomFactor.coerceIn(1, 8)).dp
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
            Box(
                modifier = Modifier
                    .width(trackWidthDp)
                    .height(92.dp)
                    .pointerInput(durSafe) {
                        detectTapGestures { offset ->
                            val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            onSeekMs((frac * durSafe).toLong())
                        }
                    }
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Time Ruler ticks
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(16.dp)
                    ) {
                        val ticks = 8 * zoomFactor.coerceIn(1, 8)
                        val stepW = size.width / ticks.toFloat()
                        for (t in 0..ticks) {
                            val x = t * stepW
                            val h = if (t % 2 == 0) size.height * 0.75f else size.height * 0.4f
                            drawLine(
                                color = Color.White.copy(alpha = 0.35f),
                                start = Offset(x, size.height - h),
                                end = Offset(x, size.height),
                                strokeWidth = 1.5f
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    if (isBatchCutterMode) {
                        // Waveform colored by numbered Segments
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

                                // Draw bright cut boundary vertical markers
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
                        // CapCut Clip Strip
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            clips.forEach { clip ->
                                val weightFrac = (clip.effectiveDurationMs.toFloat() / durSafe.toFloat()).coerceAtLeast(0.08f)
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
                                ) {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            val sampleBars = 24
                                            val step = size.width / sampleBars
                                            for (b in 0 until sampleBars) {
                                                val pIdx = ((b.toFloat() / sampleBars) * peaks.size).toInt().coerceIn(0, (peaks.size - 1).coerceAtLeast(0))
                                                val amp = peaks.getOrElse(pIdx) { 0.35f }
                                                val h = (amp * size.height * 0.6f).coerceAtLeast(4f)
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
                                                .padding(horizontal = 6.dp, vertical = 4.dp),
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
                }

                // Bright vertical Playhead needle
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val x = (playFrac * size.width).coerceIn(0f, size.width)
                    drawCircle(
                        color = Color.White,
                        radius = 6f,
                        center = Offset(x, 8f)
                    )
                    drawLine(
                        color = Color.White,
                        start = Offset(x, 8f),
                        end = Offset(x, size.height),
                        strokeWidth = 3f
                    )
                }
            }

            if (!isBatchCutterMode) {
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accentPrimary.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, accentPrimary.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .size(width = 44.dp, height = 64.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onAddClipClick)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Add, contentDescription = lStr(R.string.editor_tool_add_clip), tint = accentPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineToolAdjustmentPanel(
    drawer: TimelineToolDrawer,
    clip: TimelineClip,
    playheadMs: Long,
    aspectRatio: EditorAspectRatio,
    outputFormat: EditorOutputFormat,
    accent: Color,
    accentSecondary: Color,
    onUpdateClip: ((TimelineClip) -> TimelineClip) -> Unit,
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
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (drawer) {
                TimelineToolDrawer.TRIM -> {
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
                                selected = kotlin.math.abs(clip.speed - sp) < 0.04f,
                                onClick = { onUpdateClip { it.copy(speed = sp) } },
                                label = { Text("${sp}x", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                TimelineToolDrawer.VOLUME -> {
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

                TimelineToolDrawer.NONE -> {}
            }
        }
    }
}

@Composable
private fun CapCutDockToolButton(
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
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = (if (selected) accent else Color.White).copy(alpha = alpha),
                modifier = Modifier.size(22.dp)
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
private fun CutterSegmentRowCard(
    segment: CutterSegment,
    accent: Color,
    accentSecondary: Color,
    canDelete: Boolean,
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

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onEditClick)
                ) {
                    Text(
                        text = segment.title,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${formatMillisPrecise(segment.startMs)} → ${formatMillisPrecise(segment.endMs)}  (${formatMillisPrecise(segment.durationMs)})",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = accentSecondary
                    )
                }

                IconButton(onClick = onPlaySegment, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play segment", tint = accentSecondary, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onEditClick, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Edit, contentDescription = lStr(R.string.lib_rename), tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(16.dp))
                }
                if (canDelete) {
                    IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = lStr(R.string.editor_tool_delete), tint = Color(0xFFFF6B6B), modifier = Modifier.size(16.dp))
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                        modifier = Modifier.padding(vertical = 5.dp)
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
                        modifier = Modifier.padding(vertical = 5.dp)
                    )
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
