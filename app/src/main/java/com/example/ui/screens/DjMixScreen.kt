package com.example.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.db.DownloadEntity
import com.example.data.model.DownloadMode
import com.example.data.model.formatDuration
import com.example.engine.DeckId
import com.example.engine.DjDeckUiState
import com.example.engine.DjMixerEngine
import com.example.engine.DjSamplerPad
import com.example.ui.lStr
import com.example.ui.theme.LocalLiquidExtras
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class DeckOverlayTool {
    LOOPS,
    CUES,
    PITCH
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DjMixScreen(
    djMixerEngine: DjMixerEngine,
    completedItems: List<DownloadEntity>,
    onLoadLibraryTrack: (DeckId, DownloadEntity) -> Unit,
    onLoadLocalUri: (DeckId, Uri) -> Unit,
    onExitDjMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val extras = LocalLiquidExtras.current
    val mixerState by djMixerEngine.state.collectAsStateWithLifecycle()

    var pickerTargetDeck by remember { mutableStateOf<DeckId?>(null) }
    var quickSourceDeck by rememberSaveable { mutableStateOf(DeckId.A) }

    var leftSidebarExpanded by rememberSaveable { mutableStateOf(false) }
    var rightSidebarExpanded by rememberSaveable { mutableStateOf(false) }
    var activeOverlayA by remember { mutableStateOf<DeckOverlayTool?>(null) }
    var activeOverlayB by remember { mutableStateOf<DeckOverlayTool?>(null) }

    val devicePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val target = pickerTargetDeck ?: quickSourceDeck
            onLoadLocalUri(target, uri)
            pickerTargetDeck = null
        }
    }

    // Lock Landscape Sensor orientation on entry & restore previous orientation on exit
    DisposableEffect(Unit) {
        val prevOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        djMixerEngine.startEngine()
        onDispose {
            djMixerEngine.stopEngine()
            activity?.requestedOrientation = prevOrientation
        }
    }

    BackHandler {
        onExitDjMode()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Top Console Transport, Source Selector (Library / Device Files), FX Toggles & Sampler Pads
        DjTopConsoleBar(
            selectedSourceDeck = quickSourceDeck,
            onSelectSourceDeck = { quickSourceDeck = it },
            onOpenLibraryPicker = { pickerTargetDeck = quickSourceDeck },
            onOpenDevicePicker = { devicePickerLauncher.launch(arrayOf("audio/*", "video/*")) },
            masterGain = mixerState.masterGain,
            masterVu = mixerState.masterVu,
            echoWet = mixerState.echoWet,
            flangerWet = mixerState.flangerWet,
            reverbWet = mixerState.reverbWet,
            onMasterGainChange = djMixerEngine::setMasterGain,
            onToggleEcho = { djMixerEngine.setEchoWet(if (mixerState.echoWet > 0.05f) 0f else 0.42f) },
            onToggleFlanger = { djMixerEngine.setFlangerWet(if (mixerState.flangerWet > 0.05f) 0f else 0.45f) },
            onToggleReverb = { djMixerEngine.setReverbWet(if (mixerState.reverbWet > 0.05f) 0f else 0.40f) },
            onTriggerPad = djMixerEngine::triggerSamplerPad,
            onExit = onExitDjMode
        )

        mixerState.errorMessage?.let { err ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { djMixerEngine.clearError() }
            ) {
                Text(
                    text = err,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        // 5-Column Landscape Console: [Left Sidebar] [Deck A] [Center Swipe Mixer] [Deck B] [Right Sidebar]
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // 1. Left Collapsible Sidebar (Deck A Tools)
            DjDeckSidebar(
                deckId = DeckId.A,
                isLeftSide = true,
                expanded = leftSidebarExpanded,
                activeTool = activeOverlayA,
                accent = extras.accentPrimary,
                isLoading = mixerState.deckA.isLoading,
                onToggleExpand = { leftSidebarExpanded = !leftSidebarExpanded },
                onToggleTool = { tool ->
                    activeOverlayA = if (activeOverlayA == tool) null else tool
                },
                onLoadClick = {
                    quickSourceDeck = DeckId.A
                    pickerTargetDeck = DeckId.A
                }
            )

            // 2. Deck A Stage (Waveform Top + Large Platter / Scoped Overlay Center + Multi-Touch Play/Cue/VCut Bottom)
            DjDeckStage(
                deck = mixerState.deckA,
                accent = extras.accentPrimary,
                activeOverlay = activeOverlayA,
                onCloseOverlay = { activeOverlayA = null },
                onLoadClick = {
                    quickSourceDeck = DeckId.A
                    pickerTargetDeck = DeckId.A
                },
                onPlayPause = { djMixerEngine.togglePlayPause(DeckId.A) },
                onCue = { djMixerEngine.triggerCue(DeckId.A) },
                onToggleVocalCut = { djMixerEngine.toggleVocalCut(DeckId.A) },
                onSeekFraction = { f -> djMixerEngine.seekToFraction(DeckId.A, f) },
                onJogSeconds = { ds -> djMixerEngine.jogFrames(DeckId.A, ds) },
                onTempoChange = { r -> djMixerEngine.setTempoRatio(DeckId.A, r) },
                onLoopBeat = { b -> djMixerEngine.toggleLoop(DeckId.A, b) },
                onHotCueTap = { slot -> djMixerEngine.triggerHotCue(DeckId.A, slot) },
                onHotCueClear = { slot -> djMixerEngine.clearHotCue(DeckId.A, slot) },
                modifier = Modifier.weight(1.12f)
            )

            // 3. Center Swipeable Multi-Touch Mixer Column (MIXER & EQ <-> FILTER & FX + SYNC A/B + Crossfader)
            DjCenterMixerPanel(
                deckA = mixerState.deckA,
                deckB = mixerState.deckB,
                crossfader = mixerState.crossfader,
                echoWet = mixerState.echoWet,
                flangerWet = mixerState.flangerWet,
                reverbWet = mixerState.reverbWet,
                onSyncA = { djMixerEngine.syncDeck(DeckId.A) },
                onSyncB = { djMixerEngine.syncDeck(DeckId.B) },
                onVolA = { djMixerEngine.setDeckVolume(DeckId.A, it) },
                onVolB = { djMixerEngine.setDeckVolume(DeckId.B, it) },
                onEqHighA = { djMixerEngine.setEqHigh(DeckId.A, it) },
                onEqMidA = { djMixerEngine.setEqMid(DeckId.A, it) },
                onEqLowA = { djMixerEngine.setEqLow(DeckId.A, it) },
                onFilterA = { djMixerEngine.setFilterSweep(DeckId.A, it) },
                onEqHighB = { djMixerEngine.setEqHigh(DeckId.B, it) },
                onEqMidB = { djMixerEngine.setEqMid(DeckId.B, it) },
                onEqLowB = { djMixerEngine.setEqLow(DeckId.B, it) },
                onFilterB = { djMixerEngine.setFilterSweep(DeckId.B, it) },
                onEchoWetChange = djMixerEngine::setEchoWet,
                onFlangerWetChange = djMixerEngine::setFlangerWet,
                onReverbWetChange = djMixerEngine::setReverbWet,
                onCrossfaderChange = djMixerEngine::setCrossfader,
                modifier = Modifier.weight(0.94f)
            )

            // 4. Deck B Stage
            DjDeckStage(
                deck = mixerState.deckB,
                accent = extras.accentSecondary,
                activeOverlay = activeOverlayB,
                onCloseOverlay = { activeOverlayB = null },
                onLoadClick = {
                    quickSourceDeck = DeckId.B
                    pickerTargetDeck = DeckId.B
                },
                onPlayPause = { djMixerEngine.togglePlayPause(DeckId.B) },
                onCue = { djMixerEngine.triggerCue(DeckId.B) },
                onToggleVocalCut = { djMixerEngine.toggleVocalCut(DeckId.B) },
                onSeekFraction = { f -> djMixerEngine.seekToFraction(DeckId.B, f) },
                onJogSeconds = { ds -> djMixerEngine.jogFrames(DeckId.B, ds) },
                onTempoChange = { r -> djMixerEngine.setTempoRatio(DeckId.B, r) },
                onLoopBeat = { b -> djMixerEngine.toggleLoop(DeckId.B, b) },
                onHotCueTap = { slot -> djMixerEngine.triggerHotCue(DeckId.B, slot) },
                onHotCueClear = { slot -> djMixerEngine.clearHotCue(DeckId.B, slot) },
                modifier = Modifier.weight(1.12f)
            )

            // 5. Right Collapsible Sidebar (Deck B Tools)
            DjDeckSidebar(
                deckId = DeckId.B,
                isLeftSide = false,
                expanded = rightSidebarExpanded,
                activeTool = activeOverlayB,
                accent = extras.accentSecondary,
                isLoading = mixerState.deckB.isLoading,
                onToggleExpand = { rightSidebarExpanded = !rightSidebarExpanded },
                onToggleTool = { tool ->
                    activeOverlayB = if (activeOverlayB == tool) null else tool
                },
                onLoadClick = {
                    quickSourceDeck = DeckId.B
                    pickerTargetDeck = DeckId.B
                }
            )
        }
    }

    // Track Picker Modal for Deck A / Deck B (Accessible directly from Top Bar & Sidebars)
    val targetDeck = pickerTargetDeck
    if (targetDeck != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { pickerTargetDeck = null },
            sheetState = sheetState,
            containerColor = extras.glassDock,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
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
                        Text(
                            text = lStr(R.string.dj_picker_title, targetDeck.name),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        // Quick Deck A / Deck B switcher inside the sheet
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DeckId.entries.forEach { d ->
                                val active = targetDeck == d
                                val deckColor = if (d == DeckId.A) extras.accentPrimary else extras.accentSecondary
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable {
                                            quickSourceDeck = d
                                            pickerTargetDeck = d
                                        },
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (active) deckColor else Color.Transparent,
                                    border = BorderStroke(1.dp, deckColor)
                                ) {
                                    Text(
                                        text = d.name,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = if (active) Color(0xFF04131D) else deckColor,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    FilledTonalButton(
                        onClick = {
                            devicePickerLauncher.launch(arrayOf("audio/*", "video/*"))
                        },
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = extras.accentPrimary.copy(alpha = 0.20f),
                            contentColor = extras.accentPrimary
                        )
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(lStr(R.string.dj_picker_device), fontWeight = FontWeight.Bold)
                    }
                }

                val playable = remember(completedItems) {
                    completedItems.filter {
                        val ext = it.outputFilePath?.substringAfterLast('.', "")?.lowercase().orEmpty()
                        ext != "mid" && ext != "midi"
                    }
                }

                if (playable.isEmpty()) {
                    Text(
                        text = lStr(R.string.studio_no_source),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 18.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(min = 140.dp, max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(playable, key = { it.id }) { item ->
                            val isAudio = item.mode == DownloadMode.AUDIO_ONLY
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        onLoadLibraryTrack(targetDeck, item)
                                        pickerTargetDeck = null
                                    },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = if (extras.isDark) 0.65f else 0.88f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.50f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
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
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${item.displayCodecLabel} • ${formatDuration(item.durationSec)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DjTopConsoleBar(
    selectedSourceDeck: DeckId,
    onSelectSourceDeck: (DeckId) -> Unit,
    onOpenLibraryPicker: () -> Unit,
    onOpenDevicePicker: () -> Unit,
    masterGain: Float,
    masterVu: Float,
    echoWet: Float,
    flangerWet: Float,
    reverbWet: Float,
    onMasterGainChange: (Float) -> Unit,
    onToggleEcho: () -> Unit,
    onToggleFlanger: () -> Unit,
    onToggleReverb: () -> Unit,
    onTriggerPad: (DjSamplerPad) -> Unit,
    onExit: () -> Unit
) {
    val extras = LocalLiquidExtras.current
    val deckAccent = if (selectedSourceDeck == DeckId.A) extras.accentPrimary else extras.accentSecondary

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = extras.glassContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(
                onClick = onExit,
                shape = RoundedCornerShape(999.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .height(34.dp)
                    .testTag("dj_exit_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(lStr(R.string.dj_exit), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Rounded.Album, contentDescription = null, tint = extras.accentTertiary, modifier = Modifier.size(17.dp))
                Text(
                    text = lStr(R.string.dj_mode_title),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = extras.accentTertiary
                )
            }

            // Direct Top-Bar Media Source Loader: [A | B] [From Library] [From Device]
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = if (extras.isDark) 0.55f else 0.78f))
                    .padding(horizontal = 4.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                DeckId.entries.forEach { d ->
                    val active = selectedSourceDeck == d
                    val dColor = if (d == DeckId.A) extras.accentPrimary else extras.accentSecondary
                    Surface(
                        modifier = Modifier
                            .height(26.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { onSelectSourceDeck(d) }
                            .testTag("dj_top_target_${d.name.lowercase()}"),
                        shape = RoundedCornerShape(999.dp),
                        color = if (active) dColor else Color.Transparent
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                            Text(
                                text = d.name,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.ExtraBold),
                                color = if (active) Color(0xFF04131D) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .height(26.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onOpenLibraryPicker)
                        .testTag("dj_top_from_library_btn"),
                    shape = RoundedCornerShape(999.dp),
                    color = deckAccent.copy(alpha = 0.20f),
                    border = BorderStroke(1.dp, deckAccent.copy(alpha = 0.7f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.LibraryMusic, contentDescription = null, tint = deckAccent, modifier = Modifier.size(13.dp))
                        Text(
                            text = lStr(R.string.studio_pick_library),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            color = deckAccent,
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .height(26.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onOpenDevicePicker)
                        .testTag("dj_top_from_device_btn"),
                    shape = RoundedCornerShape(999.dp),
                    color = extras.accentSecondary.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, extras.accentSecondary.copy(alpha = 0.7f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = extras.accentSecondary, modifier = Modifier.size(13.dp))
                        Text(
                            text = lStr(R.string.studio_pick_device),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            color = extras.accentSecondary,
                            maxLines = 1
                        )
                    }
                }
            }

            // Master Gain multi-touch fader + Live VU bar
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("MST", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                DjMultiTouchFader(
                    value = masterGain,
                    range = 0f..1f,
                    accent = extras.accentPrimary,
                    onValueChange = onMasterGainChange,
                    modifier = Modifier.width(74.dp),
                    height = 28.dp
                )
                Canvas(
                    modifier = Modifier
                        .width(38.dp)
                        .height(9.dp)
                        .clip(RoundedCornerShape(999.dp))
                ) {
                    drawRect(color = extras.trackBackground)
                    val w = size.width * masterVu.coerceIn(0f, 1f)
                    if (w > 0f) {
                        drawRect(
                            brush = Brush.horizontalGradient(
                                listOf(extras.accentSecondary, extras.accentPrimary, extras.accentTertiary)
                            ),
                            size = Size(w, size.height)
                        )
                    }
                }
            }

            // Global Multi-Touch FX Toggles: ECHO / FLANGER / REVERB
            DjFxPill("ECHO", echoWet > 0.05f, extras.accentPrimary, onToggleEcho)
            DjFxPill("FLNG", flangerWet > 0.05f, extras.accentTertiary, onToggleFlanger)
            DjFxPill("REVB", reverbWet > 0.05f, extras.accentSecondary, onToggleReverb)

            // Instant Multi-Touch Sampler Pads
            DjSamplerPad.entries.forEach { pad ->
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = extras.accentTertiary.copy(alpha = if (extras.isDark) 0.20f else 0.14f),
                    border = BorderStroke(1.dp, extras.accentTertiary.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .height(32.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .djMultiTouchInstantPress(enabled = true, onPress = { onTriggerPad(pad) })
                        .testTag("dj_pad_${pad.name.lowercase()}")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                        Text(
                            text = pad.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            color = extras.accentTertiary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DjFxPill(
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (active) accent else Color.Transparent,
        border = BorderStroke(1.dp, if (active) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = Modifier
            .height(30.dp)
            .clip(RoundedCornerShape(999.dp))
            .djMultiTouchInstantPress(enabled = true, onPress = onClick)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 9.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = if (active) Color(0xFF04131D) else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun DjDeckSidebar(
    deckId: DeckId,
    isLeftSide: Boolean,
    expanded: Boolean,
    activeTool: DeckOverlayTool?,
    accent: Color,
    isLoading: Boolean,
    onToggleExpand: () -> Unit,
    onToggleTool: (DeckOverlayTool) -> Unit,
    onLoadClick: () -> Unit
) {
    val extras = LocalLiquidExtras.current
    val targetWidth by animateDpAsState(
        targetValue = if (expanded) 90.dp else 46.dp,
        label = "djSidebarWidth"
    )

    Surface(
        modifier = Modifier
            .width(targetWidth)
            .fillMaxHeight()
            .testTag("dj_sidebar_${deckId.name.lowercase()}"),
        shape = RoundedCornerShape(18.dp),
        color = extras.glassContainer,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.48f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 6.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val collapseIcon = when {
                isLeftSide && expanded -> Icons.Rounded.ChevronLeft
                isLeftSide && !expanded -> Icons.Rounded.ChevronRight
                !isLeftSide && expanded -> Icons.Rounded.ChevronRight
                else -> Icons.Rounded.ChevronLeft
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onToggleExpand)
                    .testTag("dj_sidebar_toggle_${deckId.name.lowercase()}"),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = if (extras.isDark) 0.55f else 0.78f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = collapseIcon,
                        contentDescription = "Toggle sidebar",
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    if (expanded) {
                        Spacer(Modifier.width(2.dp))
                        Text(
                            text = "DECK ${deckId.name}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.ExtraBold),
                            color = accent,
                            maxLines = 1
                        )
                    }
                }
            }

            DjSidebarToolButton(
                label = lStr(R.string.dj_sidebar_loops),
                icon = Icons.Rounded.Loop,
                expanded = expanded,
                selected = activeTool == DeckOverlayTool.LOOPS,
                accent = accent,
                onClick = { onToggleTool(DeckOverlayTool.LOOPS) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("dj_sidebar_${deckId.name.lowercase()}_loops")
            )

            DjSidebarToolButton(
                label = lStr(R.string.dj_sidebar_cues),
                icon = Icons.Rounded.Bookmark,
                expanded = expanded,
                selected = activeTool == DeckOverlayTool.CUES,
                accent = accent,
                onClick = { onToggleTool(DeckOverlayTool.CUES) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("dj_sidebar_${deckId.name.lowercase()}_cues")
            )

            DjSidebarToolButton(
                label = lStr(R.string.dj_sidebar_pitch),
                icon = Icons.Rounded.Speed,
                expanded = expanded,
                selected = activeTool == DeckOverlayTool.PITCH,
                accent = accent,
                onClick = { onToggleTool(DeckOverlayTool.PITCH) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("dj_sidebar_${deckId.name.lowercase()}_pitch")
            )

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onLoadClick)
                    .testTag("dj_load_${deckId.name.lowercase()}"),
                shape = RoundedCornerShape(12.dp),
                color = accent.copy(alpha = if (extras.isDark) 0.22f else 0.14f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.72f))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = accent)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.UploadFile,
                            contentDescription = lStr(R.string.dj_sidebar_load),
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (expanded) {
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = lStr(R.string.dj_sidebar_load),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            color = accent,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DjSidebarToolButton(
    label: String,
    icon: ImageVector,
    expanded: Boolean,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalLiquidExtras.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .djMultiTouchInstantPress(enabled = true, onPress = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accent else MaterialTheme.colorScheme.surface.copy(alpha = if (extras.isDark) 0.50f else 0.76f),
        border = BorderStroke(1.dp, if (selected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.48f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) Color(0xFF04131D) else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp)
            )
            if (expanded) {
                Spacer(Modifier.width(5.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    color = if (selected) Color(0xFF04131D) else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DjDeckStage(
    deck: DjDeckUiState,
    accent: Color,
    activeOverlay: DeckOverlayTool?,
    onCloseOverlay: () -> Unit,
    onLoadClick: () -> Unit,
    onPlayPause: () -> Unit,
    onCue: () -> Unit,
    onToggleVocalCut: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onJogSeconds: (Double) -> Unit,
    onTempoChange: (Float) -> Unit,
    onLoopBeat: (Int) -> Unit,
    onHotCueTap: (Int) -> Unit,
    onHotCueClear: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalLiquidExtras.current
    val latestLoaded by rememberUpdatedState(deck.isLoaded)
    val latestJog by rememberUpdatedState(onJogSeconds)

    Surface(
        modifier = modifier.fillMaxHeight(),
        shape = RoundedCornerShape(20.dp),
        color = extras.glassContainer,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.54f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Top Track Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !deck.isLoaded) { onLoadClick() },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = if (extras.isDark) 0.24f else 0.16f),
                    modifier = Modifier.size(24.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = deck.deckId.name,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = accent
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = deck.title,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${String.format("%.1f", deck.effectiveBpm)} BPM • ${formatSec(deck.positionSec)} / ${formatSec(deck.durationSec)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                if (deck.loopBeats > 0) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = accent.copy(alpha = 0.20f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.7f))
                    ) {
                        Text(
                            text = "${deck.loopBeats}B",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                            color = accent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Multi-touch waveform scrub bar
            val progressFrac = if (deck.durationSec > 0.0) {
                (deck.positionSec / deck.durationSec).toFloat().coerceIn(0f, 1f)
            } else 0f

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = if (extras.isDark) 0.55f else 0.78f))
                    .pointerInput(deck.deckId) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (latestLoaded && size.width > 0) {
                                down.consume()
                                onSeekFraction((down.position.x / size.width.toFloat()).coerceIn(0f, 1f))
                            }
                            val pointerId = down.id
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                if (change.changedToUpIgnoreConsumed()) {
                                    change.consume()
                                    break
                                }
                                if (latestLoaded && size.width > 0 && change.position != change.previousPosition) {
                                    change.consume()
                                    onSeekFraction((change.position.x / size.width.toFloat()).coerceIn(0f, 1f))
                                }
                            }
                        }
                    }
            ) {
                val peaks = deck.waveformPeaks
                if (peaks.isNotEmpty()) {
                    val barW = size.width / peaks.size.toFloat()
                    peaks.forEachIndexed { idx, amp ->
                        val frac = idx.toFloat() / peaks.size.toFloat()
                        val played = frac <= progressFrac
                        val h = (amp * size.height * 0.85f).coerceAtLeast(3f)
                        val top = (size.height - h) / 2f
                        drawRect(
                            color = if (played) accent else accent.copy(alpha = 0.30f),
                            topLeft = Offset(idx * barW + 0.5f, top),
                            size = Size((barW - 1.2f).coerceAtLeast(1.5f), h)
                        )
                    }
                    val playX = progressFrac * size.width
                    drawLine(
                        color = Color.White,
                        start = Offset(playX, 0f),
                        end = Offset(playX, size.height),
                        strokeWidth = 2.5f
                    )
                }
            }

            // Center Stage: Large Multi-Touch Vinyl Jog Platter (independent pointer ID tracking)
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("dj_platter_stage_${deck.deckId.name.lowercase()}"),
                contentAlignment = Alignment.Center
            ) {
                val platterSize = minOf(maxWidth, maxHeight) * 0.94f
                val rotationDeg = ((deck.positionSec * 180.0) % 360.0).toFloat()

                Box(
                    modifier = Modifier
                        .size(platterSize)
                        .clip(CircleShape)
                        .pointerInput(deck.deckId, activeOverlay) {
                            if (activeOverlay == null) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val pointerId = down.id
                                    down.consume()
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                        if (change.changedToUpIgnoreConsumed()) {
                                            change.consume()
                                            break
                                        }
                                        val dx = change.position.x - change.previousPosition.x
                                        val dy = change.position.y - change.previousPosition.y
                                        if (dx != 0f || dy != 0f) {
                                            change.consume()
                                            if (latestLoaded) {
                                                val delta = (dx - dy * 0.35f) * 0.016
                                                latestJog(delta)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        .testTag("dj_platter_${deck.deckId.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val r = size.minDimension / 2f
                        drawCircle(color = Color(0xFF0A1320), radius = r)
                        listOf(0.86f, 0.74f, 0.62f, 0.50f).forEach { ring ->
                            drawCircle(
                                color = Color(0xFF1A2940),
                                radius = r * ring,
                                style = Stroke(width = 1.6f)
                            )
                        }
                        drawCircle(
                            color = accent.copy(alpha = if (deck.isPlaying) 0.94f else 0.45f),
                            radius = r - 4f,
                            style = Stroke(width = if (deck.isPlaying) 5.5f else 3.5f)
                        )
                        val rad = (rotationDeg * PI / 180.0)
                        val innerStart = Offset(
                            center.x + cos(rad).toFloat() * (r * 0.24f),
                            center.y + sin(rad).toFloat() * (r * 0.24f)
                        )
                        val outerEnd = Offset(
                            center.x + cos(rad).toFloat() * (r * 0.84f),
                            center.y + sin(rad).toFloat() * (r * 0.84f)
                        )
                        drawLine(
                            color = accent,
                            start = innerStart,
                            end = outerEnd,
                            strokeWidth = 5.5f,
                            cap = StrokeCap.Round
                        )
                        drawCircle(color = accent.copy(alpha = 0.26f), radius = r * 0.25f)
                        drawCircle(color = accent, radius = r * 0.14f)
                    }

                    if (!deck.isLoaded) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xCC0A1320),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(onClick = onLoadClick)
                        ) {
                            Text(
                                text = if (deck.deckId == DeckId.A) lStr(R.string.dj_load_deck_a) else lStr(R.string.dj_load_deck_b),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = accent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = activeOverlay != null,
                    enter = fadeIn() + scaleIn(initialScale = 0.94f),
                    exit = fadeOut() + scaleOut(targetScale = 0.94f),
                    modifier = Modifier.matchParentSize()
                ) {
                    val tool = activeOverlay ?: DeckOverlayTool.LOOPS
                    DjPlatterOverlayDrawer(
                        tool = tool,
                        deck = deck,
                        accent = accent,
                        onClose = onCloseOverlay,
                        onLoopBeat = onLoopBeat,
                        onHotCueTap = onHotCueTap,
                        onHotCueClear = onHotCueClear,
                        onTempoChange = onTempoChange
                    )
                }
            }

            // Bottom Essential Multi-Touch Transport Row: PLAY/PAUSE, CUE, VCUT
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1.4f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .djMultiTouchInstantPress(enabled = deck.isLoaded, onPress = onPlayPause)
                        .testTag("dj_play_${deck.deckId.name.lowercase()}"),
                    shape = RoundedCornerShape(12.dp),
                    color = if (deck.isPlaying) accent else accent.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, accent)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (deck.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play or pause deck ${deck.deckId.name}",
                            tint = if (deck.isPlaying) Color(0xFF04131D) else accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                DjDeckActionChip(
                    label = lStr(R.string.dj_cue_btn),
                    active = false,
                    accent = extras.accentTertiary,
                    enabled = deck.isLoaded,
                    onClick = onCue,
                    modifier = Modifier.weight(1f)
                )

                DjDeckActionChip(
                    label = lStr(R.string.dj_vocal_cut_btn),
                    active = deck.vocalCutEnabled,
                    accent = extras.accentTertiary,
                    enabled = deck.isLoaded,
                    onClick = onToggleVocalCut,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dj_vcut_${deck.deckId.name.lowercase()}")
                )
            }
        }
    }
}

@Composable
private fun DjPlatterOverlayDrawer(
    tool: DeckOverlayTool,
    deck: DjDeckUiState,
    accent: Color,
    onClose: () -> Unit,
    onLoopBeat: (Int) -> Unit,
    onHotCueTap: (Int) -> Unit,
    onHotCueClear: (Int) -> Unit,
    onTempoChange: (Float) -> Unit
) {
    val extras = LocalLiquidExtras.current
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("dj_overlay_${deck.deckId.name.lowercase()}_${tool.name.lowercase()}"),
        shape = RoundedCornerShape(16.dp),
        color = extras.glassDock.copy(alpha = 0.96f),
        border = BorderStroke(1.3.dp, accent.copy(alpha = 0.80f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when (tool) {
                        DeckOverlayTool.LOOPS -> lStr(R.string.dj_sidebar_loops)
                        DeckOverlayTool.CUES -> lStr(R.string.dj_sidebar_cues)
                        DeckOverlayTool.PITCH -> lStr(R.string.dj_sidebar_pitch)
                    },
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = accent
                )
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close overlay",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            when (tool) {
                DeckOverlayTool.LOOPS -> {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(1, 2, 4).forEach { beats ->
                                LoopPadButton(beats, deck.loopBeats == beats, deck.isLoaded, accent, { onLoopBeat(beats) }, Modifier.weight(1f))
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(8, 16).forEach { beats ->
                                LoopPadButton(beats, deck.loopBeats == beats, deck.isLoaded, accent, { onLoopBeat(beats) }, Modifier.weight(1f))
                            }
                        }
                    }
                }

                DeckOverlayTool.CUES -> {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            for (idx in 0..1) {
                                HotCueOverlayPad(idx, deck.hotCuesSec[idx], deck.isLoaded, accent, onHotCueTap, onHotCueClear, Modifier.weight(1f))
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            for (idx in 2..3) {
                                HotCueOverlayPad(idx, deck.hotCuesSec[idx], deck.isLoaded, accent, onHotCueTap, onHotCueClear, Modifier.weight(1f))
                            }
                        }
                    }
                }

                DeckOverlayTool.PITCH -> {
                    val pct = (deck.tempoRatio - 1f) * 100f
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = String.format("%+.1f%%", pct),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = accent
                        )
                        DjMultiTouchFader(
                            value = deck.tempoRatio,
                            range = 0.84f..1.16f,
                            accent = accent,
                            bipolar = true,
                            onValueChange = onTempoChange,
                            modifier = Modifier.fillMaxWidth(),
                            height = 32.dp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DjSmallPill("-0.5%", accent, onClick = { onTempoChange((deck.tempoRatio - 0.005f).coerceIn(0.84f, 1.16f)) }, modifier = Modifier.weight(1f))
                            DjSmallPill("0%", accent, highlighted = kotlin.math.abs(pct) < 0.1f, onClick = { onTempoChange(1.0f) }, modifier = Modifier.weight(1f))
                            DjSmallPill("+0.5%", accent, onClick = { onTempoChange((deck.tempoRatio + 0.005f).coerceIn(0.84f, 1.16f)) }, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            Text(
                text = lStr(R.string.dj_tap_close_overlay),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun LoopPadButton(
    beats: Int,
    active: Boolean,
    enabled: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .djMultiTouchInstantPress(enabled = enabled, onPress = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (active) accent else MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, if (active) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = "${beats}B",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = if (active) Color(0xFF04131D) else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun HotCueOverlayPad(
    slot: Int,
    cueSec: Double?,
    enabled: Boolean,
    accent: Color,
    onTap: (Int) -> Unit,
    onLongClear: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val isSet = cueSec != null
    Surface(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .pointerInput(enabled, slot) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        val released = tryAwaitRelease()
                        if (released) onTap(slot)
                    },
                    onLongPress = { onLongClear(slot) }
                )
            },
        shape = RoundedCornerShape(10.dp),
        color = if (isSet) accent.copy(alpha = 0.28f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.62f),
        border = BorderStroke(1.dp, if (isSet) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = if (isSet) formatSec(cueSec!!) else "HC${slot + 1}",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = if (isSet) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun DjSmallPill(
    label: String,
    accent: Color,
    highlighted: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(32.dp)
            .clip(RoundedCornerShape(9.dp))
            .djMultiTouchInstantPress(enabled = true, onPress = onClick),
        shape = RoundedCornerShape(9.dp),
        color = if (highlighted) accent else MaterialTheme.colorScheme.surface.copy(alpha = 0.68f),
        border = BorderStroke(1.dp, if (highlighted) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = if (highlighted) Color(0xFF04131D) else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun DjDeckActionChip(
    label: String,
    active: Boolean,
    accent: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .djMultiTouchInstantPress(enabled = enabled, onPress = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (active) accent else MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, if (active) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = if (active) Color(0xFF04131D) else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun DjCenterMixerPanel(
    deckA: DjDeckUiState,
    deckB: DjDeckUiState,
    crossfader: Float,
    echoWet: Float,
    flangerWet: Float,
    reverbWet: Float,
    onSyncA: () -> Unit,
    onSyncB: () -> Unit,
    onVolA: (Float) -> Unit,
    onVolB: (Float) -> Unit,
    onEqHighA: (Float) -> Unit,
    onEqMidA: (Float) -> Unit,
    onEqLowA: (Float) -> Unit,
    onFilterA: (Float) -> Unit,
    onEqHighB: (Float) -> Unit,
    onEqMidB: (Float) -> Unit,
    onEqLowB: (Float) -> Unit,
    onFilterB: (Float) -> Unit,
    onEchoWetChange: (Float) -> Unit,
    onFlangerWetChange: (Float) -> Unit,
    onReverbWetChange: (Float) -> Unit,
    onCrossfaderChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalLiquidExtras.current
    val pagerState = rememberPagerState(pageCount = { 2 })
    val scope = rememberCoroutineScope()

    Surface(
        modifier = modifier.fillMaxHeight(),
        shape = RoundedCornerShape(20.dp),
        color = extras.glassContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Center Header: SYNC A | MIXER/FX Tabs | SYNC B
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .djMultiTouchInstantPress(enabled = deckA.isLoaded && deckB.isLoaded, onPress = onSyncA)
                        .testTag("dj_center_sync_a"),
                    shape = RoundedCornerShape(10.dp),
                    color = extras.accentPrimary.copy(alpha = if (deckA.isLoaded && deckB.isLoaded) 0.22f else 0.08f),
                    border = BorderStroke(1.dp, extras.accentPrimary.copy(alpha = 0.65f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.Rounded.Sync, contentDescription = null, tint = extras.accentPrimary, modifier = Modifier.size(13.dp))
                        Text(
                            text = lStr(R.string.dj_sync_a),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.ExtraBold),
                            color = extras.accentPrimary,
                            maxLines = 1
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(30.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = if (extras.isDark) 0.48f else 0.72f))
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    listOf(
                        0 to lStr(R.string.dj_tab_mixer),
                        1 to lStr(R.string.dj_tab_fx)
                    ).forEach { (pageIdx, title) ->
                        val active = pagerState.currentPage == pageIdx
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { scope.launch { pagerState.animateScrollToPage(pageIdx) } }
                                .testTag("dj_center_tab_$pageIdx"),
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) extras.accentTertiary else Color.Transparent
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                    color = if (active) Color(0xFF04131D) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .djMultiTouchInstantPress(enabled = deckA.isLoaded && deckB.isLoaded, onPress = onSyncB)
                        .testTag("dj_center_sync_b"),
                    shape = RoundedCornerShape(10.dp),
                    color = extras.accentSecondary.copy(alpha = if (deckA.isLoaded && deckB.isLoaded) 0.22f else 0.08f),
                    border = BorderStroke(1.dp, extras.accentSecondary.copy(alpha = 0.65f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.Rounded.Sync, contentDescription = null, tint = extras.accentSecondary, modifier = Modifier.size(13.dp))
                        Text(
                            text = lStr(R.string.dj_sync_b),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.ExtraBold),
                            color = extras.accentSecondary,
                            maxLines = 1
                        )
                    }
                }
            }

            // Center Mixer Pages (tab-switched cleanly so horizontal sliders never fight swipe gestures!)
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = false,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("dj_center_pager")
            ) { page ->
                if (page == 0) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MixerChannelEqStrip(
                            title = "CH A",
                            accent = extras.accentPrimary,
                            vu = deckA.vuLevel,
                            volume = deckA.volume,
                            eqHigh = deckA.eqHigh,
                            eqMid = deckA.eqMid,
                            eqLow = deckA.eqLow,
                            onVol = onVolA,
                            onHigh = onEqHighA,
                            onMid = onEqMidA,
                            onLow = onEqLowA,
                            modifier = Modifier.weight(1f)
                        )
                        MixerChannelEqStrip(
                            title = "CH B",
                            accent = extras.accentSecondary,
                            vu = deckB.vuLevel,
                            volume = deckB.volume,
                            eqHigh = deckB.eqHigh,
                            eqMid = deckB.eqMid,
                            eqLow = deckB.eqLow,
                            onVol = onVolB,
                            onHigh = onEqHighB,
                            onMid = onEqMidB,
                            onLow = onEqLowB,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterSweepBox("FLT A", deckA.filterSweep, extras.accentPrimary, onFilterA, Modifier.weight(1f))
                            FilterSweepBox("FLT B", deckB.filterSweep, extras.accentSecondary, onFilterB, Modifier.weight(1f))
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.32f))
                        CompactMixerSlider("ECHO", echoWet, 0f..0.75f, extras.accentPrimary, onEchoWetChange)
                        CompactMixerSlider("FLNG", flangerWet, 0f..0.75f, extras.accentTertiary, onFlangerWetChange)
                        CompactMixerSlider("REVB", reverbWet, 0f..0.75f, extras.accentSecondary, onReverbWetChange)
                    }
                }
            }

            // Pinned Multi-Touch Horizontal Crossfader
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("DECK A", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold), color = extras.accentPrimary)
                    Text("XFADER", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("DECK B", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold), color = extras.accentSecondary)
                }
                DjMultiTouchFader(
                    value = crossfader,
                    range = 0f..1f,
                    accent = extras.accentTertiary,
                    secondaryTrackColor = extras.accentSecondary,
                    primaryTrackColor = extras.accentPrimary,
                    bipolar = true,
                    onValueChange = onCrossfaderChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dj_crossfader"),
                    height = 30.dp
                )
            }
        }
    }
}

@Composable
private fun MixerChannelEqStrip(
    title: String,
    accent: Color,
    vu: Float,
    volume: Float,
    eqHigh: Float,
    eqMid: Float,
    eqLow: Float,
    onVol: (Float) -> Unit,
    onHigh: (Float) -> Unit,
    onMid: (Float) -> Unit,
    onLow: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalLiquidExtras.current
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = accent)
            Canvas(
                modifier = Modifier
                    .width(42.dp)
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
            ) {
                drawRect(extras.trackBackground)
                drawRect(accent, size = Size(size.width * vu.coerceIn(0f, 1f), size.height))
            }
        }
        CompactMixerSlider("HI", eqHigh, 0f..1f, accent, onHigh)
        CompactMixerSlider("MID", eqMid, 0f..1f, accent, onMid)
        CompactMixerSlider("LOW", eqLow, 0f..1f, accent, onLow)
        CompactMixerSlider("VOL", volume, 0f..1f, accent, onVol)
    }
}

@Composable
private fun FilterSweepBox(
    label: String,
    value: Float,
    accent: Color,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalLiquidExtras.current
    val tag = when {
        value < -0.08f -> "LPF"
        value > 0.08f -> "HPF"
        else -> "FLAT"
    }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold), color = accent)
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onValueChange(0f) },
                shape = RoundedCornerShape(6.dp),
                color = extras.trackBackground
            ) {
                Text(
                    text = tag,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        }
        DjMultiTouchFader(
            value = value,
            range = -1f..1f,
            accent = accent,
            bipolar = true,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            height = 28.dp
        )
    }
}

@Composable
private fun CompactMixerSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    onValueChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(30.dp)
        )
        DjMultiTouchFader(
            value = value,
            range = range,
            accent = accent,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            height = 28.dp
        )
    }
}

/**
 * True zero-slop, pointer-ID-isolated multi-touch fader so multiple DJ sliders,
 * crossfaders, platters, and pads can be dragged simultaneously with two or more fingers.
 */
@Composable
private fun DjMultiTouchFader(
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 28.dp,
    bipolar: Boolean = false,
    primaryTrackColor: Color = accent,
    secondaryTrackColor: Color? = null
) {
    val extras = LocalLiquidExtras.current
    val latestCallback by rememberUpdatedState(onValueChange)
    val span = (range.endInclusive - range.start).coerceAtLeast(0.0001f)
    val fraction = ((value - range.start) / span).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .height(height)
            .pointerInput(range) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val pointerId: PointerId = down.id
                    fun mapX(x: Float): Float {
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val pad = 10f
                        val usable = (w - pad * 2f).coerceAtLeast(1f)
                        val frac = ((x - pad) / usable).coerceIn(0f, 1f)
                        return range.start + frac * span
                    }
                    down.consume()
                    latestCallback(mapX(down.position.x))

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        if (change.changedToUpIgnoreConsumed()) {
                            change.consume()
                            break
                        }
                        if (change.position.x != change.previousPosition.x) {
                            change.consume()
                            latestCallback(mapX(change.position.x))
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
        ) {
            val pad = 8.dp.toPx()
            val trackW = (size.width - pad * 2f).coerceAtLeast(1f)
            val trackH = 6.dp.toPx()
            val centerY = size.height / 2f
            val trackTop = centerY - trackH / 2f

            drawRoundRect(
                color = secondaryTrackColor?.copy(alpha = 0.35f) ?: extras.trackBackground,
                topLeft = Offset(pad, trackTop),
                size = Size(trackW, trackH),
                cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
            )

            val thumbX = pad + trackW * fraction
            if (bipolar) {
                val midX = pad + trackW * 0.5f
                val left = minOf(midX, thumbX)
                val fillW = kotlin.math.abs(thumbX - midX)
                drawRoundRect(
                    color = primaryTrackColor,
                    topLeft = Offset(left, trackTop),
                    size = Size(fillW.coerceAtLeast(2f), trackH),
                    cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.55f),
                    start = Offset(midX, centerY - 6.dp.toPx()),
                    end = Offset(midX, centerY + 6.dp.toPx()),
                    strokeWidth = 1.5.dp.toPx()
                )
            } else {
                drawRoundRect(
                    color = primaryTrackColor,
                    topLeft = Offset(pad, trackTop),
                    size = Size((trackW * fraction).coerceAtLeast(2f), trackH),
                    cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                )
            }

            // Crisp DJ Fader Cap
            val thumbW = 10.dp.toPx()
            val thumbH = 16.dp.toPx()
            drawRoundRect(
                color = accent,
                topLeft = Offset(thumbX - thumbW / 2f, centerY - thumbH / 2f),
                size = Size(thumbW, thumbH),
                cornerRadius = CornerRadius(thumbW / 2f, thumbW / 2f)
            )
            drawRoundRect(
                color = Color(0xFF04131D),
                topLeft = Offset(thumbX - 1.dp.toPx(), centerY - thumbH * 0.28f),
                size = Size(2.dp.toPx(), thumbH * 0.56f),
                cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
            )
        }
    }
}

/**
 * Triggers immediately on finger-down (`Press`) for each independent pointer, allowing
 * multiple DJ transport/sampler/loop pads to be hit simultaneously while preserving accessibility semantics.
 */
@Composable
private fun Modifier.djMultiTouchInstantPress(
    enabled: Boolean,
    onPress: () -> Unit
): Modifier {
    val latestEnabled by rememberUpdatedState(enabled)
    val latestOnPress by rememberUpdatedState(onPress)
    return this
        .semantics {
            if (latestEnabled) {
                onClick {
                    latestOnPress()
                    true
                }
            }
        }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (!latestEnabled) return@awaitEachGesture
                val pointerId = down.id
                down.consume()
                latestOnPress()
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                    if (change.changedToUpIgnoreConsumed()) {
                        change.consume()
                        break
                    }
                }
            }
        }
}

private fun formatSec(sec: Double): String {
    val total = sec.toInt().coerceAtLeast(0)
    return "%d:%02d".format(total / 60, total % 60)
}
