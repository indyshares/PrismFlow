package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.db.DownloadEntity
import com.example.data.db.LibraryFolderEntity
import com.example.data.model.DownloadMode
import com.example.data.model.formatDuration
import com.example.engine.DjDeckUiState
import com.example.engine.DjMixerEngine
import com.example.engine.MidiInstrumentPreset
import com.example.ui.StudioAudioLabUiState
import com.example.ui.components.LibraryBrowserSheetContent
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGradientButton
import com.example.ui.components.LiquidProgressTrack
import com.example.ui.components.StemBalanceMixerPanel
import com.example.ui.lStr
import com.example.ui.theme.LocalLiquidExtras
import kotlin.math.roundToInt

private enum class StudioHubMode {
    PRISM_EDITOR,
    BATCH_CUTTER,
    AUDIO_LAB,
    DJ_MIX
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioScreen(
    djMixerEngine: DjMixerEngine,
    audioLabState: StudioAudioLabUiState,
    completedItems: List<DownloadEntity>,
    folders: List<LibraryFolderEntity> = emptyList(),
    onOpenDjMode: () -> Unit,
    onOpenEditor: (openInCutter: Boolean) -> Unit,
    onOpenLibraryItemInEditor: (DownloadEntity, Boolean) -> Unit,
    onOpenLocalUriInEditor: (Uri, Boolean) -> Unit,
    onSelectAudioLabLibraryItem: (DownloadEntity) -> Unit,
    onSelectAudioLabLocalUri: (Uri) -> Unit,
    onUpdateAudioLabSettings: (Float?, Boolean?, Float?, MidiInstrumentPreset?, Float?) -> Unit,
    onPrepareAudioLabStems: () -> Unit = {},
    onToggleAudioLabStemPreview: () -> Unit = {},
    onSeekAudioLabPreview: (Long) -> Unit = {},
    onExportAudioLabBalancedMix: () -> Unit = {},
    onRunAudioLabVocalCut: (splitStems: Boolean) -> Unit,
    onRunAudioLabMidi: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val extras = LocalLiquidExtras.current
    val djState by djMixerEngine.state.collectAsStateWithLifecycle()
    var selectedHubMode by rememberSaveable { mutableStateOf(StudioHubMode.PRISM_EDITOR) }
    var showAudioLabLibrarySheet by remember { mutableStateOf(false) }

    val devicePickerForEditor = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            if (selectedHubMode == StudioHubMode.AUDIO_LAB) {
                onSelectAudioLabLocalUri(uri)
            } else {
                onOpenLocalUriInEditor(uri, selectedHubMode == StudioHubMode.BATCH_CUTTER)
            }
        }
    }

    val allEditableMedia = remember(completedItems) {
        completedItems.filter {
            val ext = it.outputFilePath?.substringAfterLast('.', "")?.lowercase().orEmpty()
            ext != "mid" && ext != "midi"
        }
    }
    val editableMedia = remember(allEditableMedia) { allEditableMedia.take(8) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top 4-Mode Studio Switcher
            item {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = extras.glassDock,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        StudioModePill(
                            label = lStr(R.string.studio_mode_editor),
                            icon = Icons.Rounded.MovieCreation,
                            selected = selectedHubMode == StudioHubMode.PRISM_EDITOR,
                            accent = extras.accentPrimary,
                            onClick = { selectedHubMode = StudioHubMode.PRISM_EDITOR },
                            modifier = Modifier.testTag("studio_mode_editor_tab")
                        )
                        StudioModePill(
                            label = lStr(R.string.studio_mode_cutter),
                            icon = Icons.Rounded.ContentCut,
                            selected = selectedHubMode == StudioHubMode.BATCH_CUTTER,
                            accent = extras.accentSecondary,
                            onClick = { selectedHubMode = StudioHubMode.BATCH_CUTTER },
                            modifier = Modifier.testTag("studio_mode_cutter_tab")
                        )
                        StudioModePill(
                            label = lStr(R.string.library_audio_lab),
                            icon = Icons.Rounded.GraphicEq,
                            selected = selectedHubMode == StudioHubMode.AUDIO_LAB,
                            accent = extras.accentPrimary,
                            onClick = { selectedHubMode = StudioHubMode.AUDIO_LAB },
                            modifier = Modifier.testTag("studio_mode_audiolab_tab")
                        )
                        StudioModePill(
                            label = lStr(R.string.studio_mode_dj),
                            icon = Icons.Rounded.Album,
                            selected = selectedHubMode == StudioHubMode.DJ_MIX,
                            accent = extras.accentTertiary,
                            onClick = { selectedHubMode = StudioHubMode.DJ_MIX },
                            modifier = Modifier.testTag("studio_mode_dj_tab")
                        )
                    }
                }
            }

            when (selectedHubMode) {
                StudioHubMode.PRISM_EDITOR -> {
                    item {
                        LiquidGlassCard(
                            cornerRadius = 26.dp,
                            highlightAccent = extras.accentPrimary
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(extras.accentPrimary.copy(alpha = if (extras.isDark) 0.24f else 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MovieCreation,
                                        contentDescription = null,
                                        tint = extras.accentPrimary,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = lStr(R.string.studio_editor_card_title),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = lStr(R.string.studio_editor_card_sub),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ConsoleFeaturePill(
                                    icon = Icons.Rounded.Layers,
                                    label = "Video+Audio+Text",
                                    accent = extras.accentPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                ConsoleFeaturePill(
                                    icon = Icons.Rounded.Speed,
                                    label = "0.25x – 4x",
                                    accent = extras.accentSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                                ConsoleFeaturePill(
                                    icon = Icons.Rounded.AutoFixHigh,
                                    label = "Filters + Mix",
                                    accent = extras.accentTertiary,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            LiquidGradientButton(
                                text = lStr(R.string.studio_editor_launch),
                                icon = Icons.Rounded.MovieCreation,
                                onClick = { onOpenEditor(false) },
                                colors = listOf(extras.accentPrimary, extras.accentSecondary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("launch_prismcut_editor_btn")
                            )

                            OutlinedButton(
                                onClick = { devicePickerForEditor.launch(arrayOf("audio/*", "video/*")) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(lStr(R.string.studio_pick_device))
                            }
                        }
                    }
                }

                StudioHubMode.BATCH_CUTTER -> {
                    item {
                        LiquidGlassCard(
                            cornerRadius = 26.dp,
                            highlightAccent = extras.accentSecondary
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(extras.accentSecondary.copy(alpha = if (extras.isDark) 0.24f else 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCut,
                                        contentDescription = null,
                                        tint = extras.accentSecondary,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = lStr(R.string.studio_cutter_card_title),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = lStr(R.string.studio_cutter_card_sub),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ConsoleFeaturePill(
                                    icon = Icons.Rounded.Equalizer,
                                    label = "Auto Silence",
                                    accent = extras.accentSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                                ConsoleFeaturePill(
                                    icon = Icons.Rounded.ContentCut,
                                    label = "1 → N Tracks",
                                    accent = extras.accentTertiary,
                                    modifier = Modifier.weight(1f)
                                )
                                ConsoleFeaturePill(
                                    icon = Icons.Rounded.CreateNewFolder,
                                    label = "Cutter Folder",
                                    accent = extras.accentPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            LiquidGradientButton(
                                text = lStr(R.string.studio_cutter_launch),
                                icon = Icons.Rounded.ContentCut,
                                onClick = { onOpenEditor(true) },
                                colors = listOf(extras.accentSecondary, extras.accentTertiary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("launch_batch_cutter_btn")
                            )

                            OutlinedButton(
                                onClick = { devicePickerForEditor.launch(arrayOf("audio/*", "video/*")) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(lStr(R.string.studio_pick_device))
                            }
                        }
                    }
                }

                StudioHubMode.AUDIO_LAB -> {
                    item {
                        LiquidGlassCard(
                            cornerRadius = 26.dp,
                            highlightAccent = extras.accentPrimary
                        ) {
                            Text(
                                text = lStr(R.string.studio_source_title),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (audioLabState.sourcePathOrUri != null) {
                                    audioLabState.sourceTitle
                                } else {
                                    lStr(R.string.studio_no_source)
                                },
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (audioLabState.sourcePathOrUri != null) FontWeight.Bold else FontWeight.Normal
                                ),
                                color = if (audioLabState.sourcePathOrUri != null) extras.accentPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = { showAudioLabLibrarySheet = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("audiolab_pick_library_btn")
                                ) {
                                    Icon(Icons.Rounded.LibraryMusic, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(lStr(R.string.studio_pick_library), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = { devicePickerForEditor.launch(arrayOf("audio/*", "video/*")) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("audiolab_pick_device_btn")
                                ) {
                                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(lStr(R.string.studio_pick_device), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }

                            if (audioLabState.isProcessing) {
                                LinearProgressIndicator(
                                    progress = { audioLabState.progress.coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp)),
                                    color = extras.accentPrimary
                                )
                                Text(
                                    text = audioLabState.statusText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extras.accentPrimary
                                )
                            }
                        }
                    }

                    item {
                        LiquidGlassCard(
                            cornerRadius = 24.dp,
                            highlightAccent = extras.accentSecondary
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = lStr(R.string.studio_vocal_title),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = extras.accentPrimary.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = lStr(R.string.stem_engine_badge),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = extras.accentPrimary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Text(
                                text = lStr(R.string.studio_vocal_sub),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Text(
                                text = lStr(R.string.studio_vocal_strength, (audioLabState.vocalCutStrength * 100f).roundToInt()),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = extras.accentPrimary
                            )
                            Slider(
                                value = audioLabState.vocalCutStrength,
                                onValueChange = { onUpdateAudioLabSettings(it, null, null, null, null) },
                                valueRange = 0.4f..1.0f,
                                colors = SliderDefaults.colors(thumbColor = extras.accentPrimary, activeTrackColor = extras.accentPrimary)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = lStr(R.string.studio_preserve_bass),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Switch(
                                    checked = audioLabState.preserveBass,
                                    onCheckedChange = { onUpdateAudioLabSettings(null, it, null, null, null) }
                                )
                            }

                            StemBalanceMixerPanel(
                                balance = audioLabState.stemBalance,
                                onBalanceChange = { onUpdateAudioLabSettings(null, null, it, null, null) },
                                accentColor = extras.accentSecondary
                            )

                            val hasSource = audioLabState.sourcePathOrUri != null && !audioLabState.isProcessing
                            if (!audioLabState.hasPreparedStems) {
                                FilledTonalButton(
                                    enabled = hasSource,
                                    onClick = onPrepareAudioLabStems,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("audiolab_prepare_preview_btn")
                                ) {
                                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(lStr(R.string.stem_preview_prepare), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = extras.accentPrimary.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, extras.accentPrimary.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            FilledTonalButton(
                                                onClick = onToggleAudioLabStemPreview,
                                                modifier = Modifier.testTag("audiolab_live_audition_btn")
                                            ) {
                                                Icon(
                                                    imageVector = if (audioLabState.isPreviewPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(17.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    text = lStr(if (audioLabState.isPreviewPlaying) R.string.stem_preview_pause else R.string.stem_preview_play),
                                                    maxLines = 1
                                                )
                                            }
                                            Text(
                                                text = "${formatDuration(audioLabState.previewPositionMs / 1000L)} / ${formatDuration(audioLabState.previewDurationMs / 1000L)}",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = extras.accentPrimary
                                            )
                                        }
                                        Slider(
                                            value = audioLabState.previewPositionMs.toFloat(),
                                            onValueChange = { onSeekAudioLabPreview(it.toLong()) },
                                            valueRange = 0f..audioLabState.previewDurationMs.coerceAtLeast(1000L).toFloat(),
                                            colors = SliderDefaults.colors(thumbColor = extras.accentPrimary, activeTrackColor = extras.accentPrimary)
                                        )
                                    }
                                }
                            }

                            LiquidGradientButton(
                                text = lStr(R.string.stem_export_balanced),
                                icon = Icons.Rounded.DownloadDone,
                                enabled = hasSource,
                                onClick = onExportAudioLabBalancedMix,
                                colors = listOf(extras.accentPrimary, extras.accentTertiary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("audiolab_export_balanced_btn")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                LiquidGradientButton(
                                    text = lStr(R.string.studio_btn_vocal_cut),
                                    icon = Icons.Rounded.MicOff,
                                    enabled = hasSource,
                                    onClick = { onRunAudioLabVocalCut(false) },
                                    colors = listOf(extras.accentPrimary, extras.accentSecondary),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("audiolab_vocal_cut_btn")
                                )
                                OutlinedButton(
                                    enabled = hasSource,
                                    onClick = { onRunAudioLabVocalCut(true) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("audiolab_split_stems_btn")
                                ) {
                                    Icon(Icons.Rounded.CallSplit, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(lStr(R.string.dsp_split_stems), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }

                    item {
                        LiquidGlassCard(
                            cornerRadius = 24.dp,
                            highlightAccent = extras.accentTertiary
                        ) {
                            Text(
                                text = lStr(R.string.studio_midi_title),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = lStr(R.string.studio_midi_sub),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                MidiInstrumentPreset.entries.forEach { preset ->
                                    FilterChip(
                                        selected = audioLabState.midiInstrument == preset,
                                        onClick = { onUpdateAudioLabSettings(null, null, null, preset, null) },
                                        label = { Text(preset.label) }
                                    )
                                }
                            }
                            Text(
                                text = lStr(R.string.addon_midi_sensitivity, (audioLabState.midiSensitivity * 100f).roundToInt()),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = extras.accentTertiary
                            )
                            Slider(
                                value = audioLabState.midiSensitivity,
                                onValueChange = { onUpdateAudioLabSettings(null, null, null, null, it) },
                                valueRange = 0.25f..1.0f,
                                colors = SliderDefaults.colors(thumbColor = extras.accentTertiary, activeTrackColor = extras.accentTertiary)
                            )
                            LiquidGradientButton(
                                text = lStr(R.string.studio_midi_btn),
                                icon = Icons.Rounded.Piano,
                                enabled = audioLabState.sourcePathOrUri != null && !audioLabState.isProcessing,
                                onClick = onRunAudioLabMidi,
                                colors = listOf(extras.accentTertiary, extras.accentPrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("audiolab_midi_btn")
                            )
                        }
                    }
                }

                StudioHubMode.DJ_MIX -> {
                    item {
                        LiquidGlassCard(
                            cornerRadius = 26.dp,
                            highlightAccent = extras.accentTertiary
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(extras.accentTertiary.copy(alpha = if (extras.isDark) 0.24f else 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Album,
                                        contentDescription = null,
                                        tint = extras.accentTertiary,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = lStr(R.string.studio_dj_card_title),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = lStr(R.string.studio_dj_card_sub),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ConsoleFeaturePill(
                                    icon = Icons.Rounded.TouchApp,
                                    label = "Multi-Touch",
                                    accent = extras.accentPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                ConsoleFeaturePill(
                                    icon = Icons.Rounded.Equalizer,
                                    label = "3-Band EQ + FX",
                                    accent = extras.accentSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                                ConsoleFeaturePill(
                                    icon = Icons.Rounded.GraphicEq,
                                    label = "Live Vocal Cut",
                                    accent = extras.accentTertiary,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            LiquidGradientButton(
                                text = lStr(R.string.studio_dj_launch),
                                icon = Icons.Rounded.Album,
                                onClick = onOpenDjMode,
                                colors = listOf(extras.accentTertiary, extras.accentPrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("launch_dj_mode_button")
                            )
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            DeckPreviewCard(
                                label = lStr(R.string.studio_deck_a_label),
                                deck = djState.deckA,
                                accent = extras.accentPrimary,
                                onClick = onOpenDjMode,
                                modifier = Modifier.weight(1f)
                            )
                            DeckPreviewCard(
                                label = lStr(R.string.studio_deck_b_label),
                                deck = djState.deckB,
                                accent = extras.accentTertiary,
                                onClick = onOpenDjMode,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Quick open from Library for PrismCut Studio, Prism Batch Cutter, or Audio Lab
            if (selectedHubMode != StudioHubMode.DJ_MIX && editableMedia.isNotEmpty()) {
                item {
                    Text(
                        text = lStr(R.string.studio_recent_media),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(editableMedia, key = { it.id }) { media ->
                    val isAudio = media.mode == DownloadMode.AUDIO_ONLY
                    val openCutter = selectedHubMode == StudioHubMode.BATCH_CUTTER
                    LiquidGlassCard(
                        cornerRadius = 18.dp,
                        highlightAccent = if (openCutter) extras.accentSecondary else extras.accentPrimary,
                        contentPadding = PaddingValues(12.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                if (selectedHubMode == StudioHubMode.AUDIO_LAB) {
                                    onSelectAudioLabLibraryItem(media)
                                } else {
                                    onOpenLibraryItemInEditor(media, openCutter)
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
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
                                    text = media.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${formatDuration(media.durationSec)} • ${media.displayCodecLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = if (openCutter) Icons.Rounded.ContentCut else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = if (openCutter) extras.accentSecondary else extras.accentPrimary
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAudioLabLibrarySheet) {
        ModalBottomSheet(
            onDismissRequest = { showAudioLabLibrarySheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = extras.glassDock,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            LibraryBrowserSheetContent(
                title = lStr(R.string.editor_pick_source),
                items = allEditableMedia,
                folders = folders,
                deviceButtonLabel = lStr(R.string.studio_pick_device),
                onPickFromDevice = {
                    showAudioLabLibrarySheet = false
                    devicePickerForEditor.launch(arrayOf("audio/*", "video/*"))
                },
                onSelectItem = { item ->
                    onSelectAudioLabLibraryItem(item)
                    showAudioLabLibrarySheet = false
                }
            )
        }
    }
}

@Composable
private fun StudioModePill(
    label: String,
    icon: ImageVector,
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
        color = if (selected) accent.copy(alpha = 0.22f) else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, accent.copy(alpha = 0.72f)) else null
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ConsoleFeaturePill(
    icon: ImageVector,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val extras = LocalLiquidExtras.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = if (extras.isDark) 0.14f else 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.40f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DeckPreviewCard(
    label: String,
    deck: DjDeckUiState,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalLiquidExtras.current
    val progress = if (deck.durationSec > 0.0) {
        (deck.positionSec / deck.durationSec).toFloat().coerceIn(0f, 1f)
    } else 0f

    LiquidGlassCard(
        cornerRadius = 22.dp,
        highlightAccent = accent,
        contentPadding = PaddingValues(14.dp),
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = accent.copy(alpha = if (extras.isDark) 0.20f else 0.14f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.50f))
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = accent,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = if (deck.isLoaded) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }

        Spacer(Modifier.height(4.dp))

        Text(
            text = if (deck.isLoaded) deck.title else lStr(R.string.studio_deck_empty),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = if (deck.isLoaded) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        if (deck.isLoaded) {
            Text(
                text = "${formatDuration(deck.durationSec.toLong())} • ${"%.1f".format(deck.effectiveBpm)} BPM",
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            LiquidProgressTrack(
                progress = progress,
                colorStart = accent,
                colorEnd = extras.accentSecondary,
                height = 5.dp
            )
        }
    }
}
