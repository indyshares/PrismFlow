package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddToQueue
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.ManageSearch
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AnalyzedMedia
import com.example.data.model.AudioCodecPref
import com.example.data.model.AudioContainer
import com.example.data.model.DownloadMode
import com.example.data.model.EngineInitState
import com.example.data.model.FormatOption
import com.example.data.model.MemoryTelemetry
import com.example.data.model.ResolutionPref
import com.example.data.model.VideoCodecPref
import com.example.data.model.VideoContainer
import com.example.data.model.formatBytes
import com.example.data.model.formatDuration
import com.example.ui.AnalysisUiState
import com.example.ui.CaptureConfigState
import com.example.ui.components.MemoryTelemetryCard
import com.example.ui.components.PlatformBadge
import com.example.ui.theme.MintActive
import com.example.ui.theme.SignalCyan

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaptureScreen(
    config: CaptureConfigState,
    engineInitState: EngineInitState,
    analysisState: AnalysisUiState,
    memoryTelemetry: MemoryTelemetry,
    activeQueueCount: Int,
    maxQueueLimit: Int,
    runningCount: Int,
    detectedLinkCount: Int,
    onUrlChange: (String) -> Unit,
    onModeChange: (DownloadMode) -> Unit,
    onVideoContainerChange: (VideoContainer) -> Unit,
    onAudioContainerChange: (AudioContainer) -> Unit,
    onVideoCodecChange: (VideoCodecPref) -> Unit,
    onAudioCodecChange: (AudioCodecPref) -> Unit,
    onResolutionChange: (ResolutionPref) -> Unit,
    onLiveStreamToggle: (Boolean) -> Unit,
    onAria2cToggle: (Boolean) -> Unit,
    onAnalyzeClick: () -> Unit,
    onAddToQueueClick: () -> Unit,
    onSavePresetsClick: () -> Unit,
    onDismissAnalysis: () -> Unit,
    onEnqueueAnalyzed: (AnalyzedMedia, FormatOption?) -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                HeroStudioCard(engineInitState = engineInitState)
            }

            item {
                MemoryTelemetryCard(
                    telemetry = memoryTelemetry,
                    activeQueueCount = activeQueueCount,
                    maxQueueLimit = maxQueueLimit,
                    runningCount = runningCount
                )
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Media Link or Batch List",
                                style = MaterialTheme.typography.titleMedium
                            )
                            if (detectedLinkCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = SignalCyan.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "$detectedLinkCount link(s) detected",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SignalCyan,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        SupportedSourcesRow()

                        OutlinedTextField(
                            value = config.urlInput,
                            onValueChange = onUrlChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("url_input_field"),
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.url_input_hint),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            },
                            minLines = 2,
                            maxLines = 5,
                            trailingIcon = {
                                if (config.urlInput.isNotEmpty()) {
                                    IconButton(
                                        onClick = { onUrlChange("") },
                                        modifier = Modifier.testTag("clear_url_button")
                                    ) {
                                        Icon(Icons.Rounded.Clear, contentDescription = "Clear links")
                                    }
                                }
                            }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val clip = clipboard.getText()?.text.orEmpty()
                                    if (clip.isNotBlank()) {
                                        val next = if (config.urlInput.isBlank()) clip else "${config.urlInput.trim()}\n$clip"
                                        onUrlChange(next)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("paste_url_button")
                            ) {
                                Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Paste")
                            }

                            OutlinedButton(
                                onClick = onAnalyzeClick,
                                enabled = detectedLinkCount >= 1 && analysisState !is AnalysisUiState.Loading,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("analyze_streams_button")
                            ) {
                                if (analysisState is AnalysisUiState.Loading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Rounded.ManageSearch, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("Analyze")
                            }
                        }

                        Button(
                            onClick = onAddToQueueClick,
                            enabled = detectedLinkCount >= 1,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("add_to_queue_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(Icons.Rounded.AddToQueue, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (detectedLinkCount > 1) "Queue $detectedLinkCount Links" else "Add to Download Queue",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        AnimatedVisibility(visible = analysisState is AnalysisUiState.Error) {
                            val errMsg = (analysisState as? AnalysisUiState.Error)?.message ?: ""
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.errorContainer
                            ) {
                                Text(
                                    text = errMsg,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }

            item {
                CodecStudioCard(
                    config = config,
                    onModeChange = onModeChange,
                    onVideoContainerChange = onVideoContainerChange,
                    onAudioContainerChange = onAudioContainerChange,
                    onVideoCodecChange = onVideoCodecChange,
                    onAudioCodecChange = onAudioCodecChange,
                    onResolutionChange = onResolutionChange,
                    onLiveStreamToggle = onLiveStreamToggle,
                    onAria2cToggle = onAria2cToggle,
                    onSavePresetsClick = onSavePresetsClick
                )
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (analysisState is AnalysisUiState.Success) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onDismissAnalysis,
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            StreamAnalyzerSheetContent(
                media = analysisState.media,
                onEnqueueBest = { onEnqueueAnalyzed(analysisState.media, null) },
                onEnqueueFormat = { fmt -> onEnqueueAnalyzed(analysisState.media, fmt) }
            )
        }
    }
}

@Composable
private fun HeroStudioCard(engineInitState: EngineInitState) {
    Card(
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_studio_hero_1795882962484),
                contentDescription = "PrismFlow open-source media studio banner",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xEC0B0E14),
                                Color(0xC00B0E14),
                                Color(0x660B0E14)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.hero_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White
                    )
                    val (statusText, statusColor) = when (engineInitState) {
                        is EngineInitState.Ready -> "Engine Ready" to MintActive
                        is EngineInitState.Initializing -> "Booting…" to SignalCyan
                        is EngineInitState.Uninitialized -> "Standby" to SignalCyan
                        is EngineInitState.Error -> "Init Error" to MaterialTheme.colorScheme.error
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = statusColor.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.hero_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFCBD5E1),
                    maxLines = 2
                )
            }
        }
    }
}

@Composable
private fun SupportedSourcesRow() {
    val sources = listOf(
        "YouTube", "Shorts", "YT Live", "TikTok", "FB Reels", "IG Reels", "X", "Twitch", "1000+ Sites"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        sources.forEach { src ->
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = src,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun CodecStudioCard(
    config: CaptureConfigState,
    onModeChange: (DownloadMode) -> Unit,
    onVideoContainerChange: (VideoContainer) -> Unit,
    onAudioContainerChange: (AudioContainer) -> Unit,
    onVideoCodecChange: (VideoCodecPref) -> Unit,
    onAudioCodecChange: (AudioCodecPref) -> Unit,
    onResolutionChange: (ResolutionPref) -> Unit,
    onLiveStreamToggle: (Boolean) -> Unit,
    onAria2cToggle: (Boolean) -> Unit,
    onSavePresetsClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Codec & Container Matrix", style = MaterialTheme.typography.titleMedium)
                TextButton(
                    onClick = onSavePresetsClick,
                    modifier = Modifier.testTag("save_presets_button")
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Save Default")
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                DownloadMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = config.mode == mode,
                        onClick = { onModeChange(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index, DownloadMode.entries.size),
                        modifier = Modifier.testTag("mode_${mode.name.lowercase()}")
                    ) {
                        Text(
                            text = when (mode) {
                                DownloadMode.VIDEO_AUDIO -> "Video+Audio"
                                DownloadMode.AUDIO_ONLY -> "Audio"
                                DownloadMode.VIDEO_ONLY -> "Video Only"
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            if (config.mode != DownloadMode.AUDIO_ONLY) {
                ChipSection(label = "Resolution") {
                    ResolutionPref.entries.forEach { res ->
                        FilterChip(
                            selected = config.resolution == res,
                            onClick = { onResolutionChange(res) },
                            label = { Text(res.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        )
                    }
                }

                ChipSection(label = "Video Codec (FFmpeg / yt-dlp)") {
                    VideoCodecPref.entries.forEach { codec ->
                        FilterChip(
                            selected = config.videoCodec == codec,
                            onClick = { onVideoCodecChange(codec) },
                            label = { Text(codec.label) }
                        )
                    }
                }

                ChipSection(label = "Video Container") {
                    VideoContainer.entries.forEach { container ->
                        FilterChip(
                            selected = config.videoContainer == container,
                            onClick = { onVideoContainerChange(container) },
                            label = { Text(container.label) }
                        )
                    }
                }
            }

            if (config.mode != DownloadMode.VIDEO_ONLY) {
                ChipSection(label = "Audio Codec") {
                    AudioCodecPref.entries.forEach { codec ->
                        FilterChip(
                            selected = config.audioCodec == codec,
                            onClick = { onAudioCodecChange(codec) },
                            label = { Text(codec.label) }
                        )
                    }
                }
            }

            if (config.mode == DownloadMode.AUDIO_ONLY) {
                ChipSection(label = "Audio Container / Format") {
                    AudioContainer.entries.forEach { container ->
                        FilterChip(
                            selected = config.audioContainer == container,
                            onClick = { onAudioContainerChange(container) },
                            label = { Text(container.label) }
                        )
                    }
                }
            }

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
                    Icon(Icons.Rounded.LiveTv, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Column {
                        Text("Live Stream Capture", style = MaterialTheme.typography.titleSmall)
                        Text("HLS MPEG-TS & live-from-start", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Switch(
                    checked = config.liveStreamMode,
                    onCheckedChange = onLiveStreamToggle,
                    modifier = Modifier.testTag("live_mode_switch")
                )
            }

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
                    Icon(Icons.Rounded.Bolt, contentDescription = null, tint = MintActive, modifier = Modifier.size(20.dp))
                    Column {
                        Text("aria2c Accelerator", style = MaterialTheme.typography.titleSmall)
                        Text("Multi-connection HTTP engine", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Switch(
                    checked = config.useAria2c,
                    onCheckedChange = onAria2cToggle,
                    modifier = Modifier.testTag("aria2c_switch")
                )
            }
        }
    }
}

@Composable
private fun ChipSection(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun StreamAnalyzerSheetContent(
    media: AnalyzedMedia,
    onEnqueueBest: () -> Unit,
    onEnqueueFormat: (FormatOption) -> Unit
) {
    var filterTab by remember { mutableStateOf(0) } // 0 = All, 1 = Video, 2 = Audio
    val filteredFormats = remember(media.formats, filterTab) {
        when (filterTab) {
            1 -> media.formats.filter { !it.isAudioOnly }
            2 -> media.formats.filter { it.isAudioOnly }
            else -> media.formats
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!media.thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                    model = media.thumbnailUrl,
                    contentDescription = media.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(96.dp, 64.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    PlatformBadge(platform = media.platform)
                    if (media.isLive) {
                        Surface(shape = RoundedCornerShape(4.dp), color = Color(0xFFFF3D57)) {
                            Text(
                                text = "LIVE",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (media.durationSec > 0) {
                        Text(
                            text = formatDuration(media.durationSec),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = media.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = media.uploader,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }

        Button(
            onClick = onEnqueueBest,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("sheet_queue_best_button")
        ) {
            Icon(Icons.Rounded.Download, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Queue with Selected Studio Presets")
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = filterTab == 0,
                onClick = { filterTab = 0 },
                label = { Text("All (${media.formats.size})") }
            )
            FilterChip(
                selected = filterTab == 1,
                onClick = { filterTab = 1 },
                label = { Text("Video") }
            )
            FilterChip(
                selected = filterTab == 2,
                onClick = { filterTab = 2 },
                label = { Text("Audio") }
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filteredFormats, key = { "${it.formatId}_${it.ext}" }) { fmt ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = when {
                                    fmt.isAudioOnly -> Icons.Rounded.AudioFile
                                    fmt.isVideoOnly -> Icons.Rounded.Movie
                                    else -> Icons.Rounded.VideoLibrary
                                },
                                contentDescription = null,
                                tint = if (fmt.isAudioOnly) MintActive else SignalCyan
                            )
                            Column {
                                Text(
                                    text = "${fmt.resolutionLabel} • ${fmt.ext.uppercase()}" +
                                        if (fmt.fps > 0) " • ${fmt.fps}fps" else "",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = buildString {
                                        append(fmt.codecBadge)
                                        if (fmt.tbrKbps > 0) append(" • ${fmt.tbrKbps.toInt()} kbps")
                                        if (fmt.fileSizeBytes > 0) append(" • ${formatBytes(fmt.fileSizeBytes)}")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = { onEnqueueFormat(fmt) },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Queue")
                        }
                    }
                }
            }
        }
    }
}
