package com.example.ui.screens

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddToQueue
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonColors
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AnalyzedMedia
import com.example.data.model.AudioCodecPref
import com.example.data.model.AudioContainer
import com.example.data.model.AudioPostProcessMode
import com.example.data.model.DownloadMode
import com.example.data.model.EngineInitState
import com.example.data.model.FormatOption
import com.example.data.model.ResolutionPref
import com.example.data.model.SearchPlatform
import com.example.data.model.SourcePlatform
import com.example.data.model.VideoCodecPref
import com.example.data.model.VideoContainer
import com.example.data.model.formatBytes
import com.example.data.model.formatDuration
import com.example.engine.MidiInstrumentPreset
import com.example.ui.AnalysisUiState
import com.example.ui.CaptureConfigState
import com.example.ui.GrabSubMode
import com.example.ui.OnlineSearchUiState
import com.example.ui.SearchSurfaceMode
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGradientButton
import com.example.ui.components.PlatformBadge
import com.example.ui.components.StemBalanceMixerPanel
import com.example.ui.lStr
import com.example.ui.theme.LocalLiquidExtras
import kotlin.math.roundToInt

private enum class QuickPreset(
    @StringRes val labelRes: Int,
    @StringRes val subtitleRes: Int,
    val icon: ImageVector,
    val mode: DownloadMode,
    val resolution: ResolutionPref,
    val videoCodec: VideoCodecPref,
    val videoContainer: VideoContainer,
    val audioCodec: AudioCodecPref,
    val audioContainer: AudioContainer,
    val postProcessMode: AudioPostProcessMode = AudioPostProcessMode.NONE
) {
    BEST_MP4(
        labelRes = R.string.preset_best_4k,
        subtitleRes = R.string.preset_best_4k_sub,
        icon = Icons.Rounded.HighQuality,
        mode = DownloadMode.VIDEO_AUDIO,
        resolution = ResolutionPref.BEST,
        videoCodec = VideoCodecPref.AUTO,
        videoContainer = VideoContainer.MP4,
        audioCodec = AudioCodecPref.AUTO,
        audioContainer = AudioContainer.M4A
    ),
    UNIVERSAL_1080(
        labelRes = R.string.preset_1080p,
        subtitleRes = R.string.preset_1080p_sub,
        icon = Icons.Rounded.VideoLibrary,
        mode = DownloadMode.VIDEO_AUDIO,
        resolution = ResolutionPref.P1080,
        videoCodec = VideoCodecPref.H264,
        videoContainer = VideoContainer.MP4,
        audioCodec = AudioCodecPref.AAC,
        audioContainer = AudioContainer.M4A
    ),
    AUDIO_MP3(
        labelRes = R.string.preset_mp3,
        subtitleRes = R.string.preset_mp3_sub,
        icon = Icons.Rounded.MusicNote,
        mode = DownloadMode.AUDIO_ONLY,
        resolution = ResolutionPref.BEST,
        videoCodec = VideoCodecPref.AUTO,
        videoContainer = VideoContainer.AUTO,
        audioCodec = AudioCodecPref.MP3,
        audioContainer = AudioContainer.MP3
    ),
    LOSSLESS_FLAC(
        labelRes = R.string.preset_flac,
        subtitleRes = R.string.preset_flac_sub,
        icon = Icons.Rounded.AudioFile,
        mode = DownloadMode.AUDIO_ONLY,
        resolution = ResolutionPref.BEST,
        videoCodec = VideoCodecPref.AUTO,
        videoContainer = VideoContainer.AUTO,
        audioCodec = AudioCodecPref.FLAC,
        audioContainer = AudioContainer.FLAC
    ),
    AUDIO_MIDI(
        labelRes = R.string.preset_midi,
        subtitleRes = R.string.preset_midi_sub,
        icon = Icons.Rounded.Piano,
        mode = DownloadMode.AUDIO_ONLY,
        resolution = ResolutionPref.BEST,
        videoCodec = VideoCodecPref.AUTO,
        videoContainer = VideoContainer.AUTO,
        audioCodec = AudioCodecPref.MIDI,
        audioContainer = AudioContainer.MIDI,
        postProcessMode = AudioPostProcessMode.MIDI_CONVERT
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaptureScreen(
    config: CaptureConfigState,
    grabSubMode: GrabSubMode,
    searchState: OnlineSearchUiState,
    engineInitState: EngineInitState,
    analysisState: AnalysisUiState,
    activeQueueCount: Int,
    maxQueueLimit: Int,
    runningCount: Int,
    detectedLinks: List<String>,
    isExpandingPlaylist: Boolean,
    useNavRail: Boolean,
    onGrabSubModeChange: (GrabSubMode) -> Unit,
    onSearchSurfaceChange: (SearchSurfaceMode) -> Unit,
    onSearchPlatformSelect: (SearchPlatform) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onRunOnlineSearch: () -> Unit,
    onToggleSearchSelection: (String) -> Unit,
    onUpdateBrowserPage: (String, String) -> Unit,
    onUpdateActiveBrowserMedia: (String?, String?, String?) -> Unit,
    onToggleStagedItem: (String, String, String?) -> Boolean,
    onRemoveStagedItem: (String) -> Unit,
    onClearStagedItems: () -> Unit,
    onEnqueueStagedOrFallback: (String?, String?) -> Unit,
    onInspectSpecificUrl: (String) -> Unit,
    onUrlChange: (String) -> Unit,
    onApplyPreset: (DownloadMode, ResolutionPref, VideoCodecPref, VideoContainer, AudioCodecPref, AudioContainer, AudioPostProcessMode) -> Unit,
    onActivateCustomConfig: () -> Unit,
    onModeChange: (DownloadMode) -> Unit,
    onVideoContainerChange: (VideoContainer) -> Unit,
    onAudioContainerChange: (AudioContainer) -> Unit,
    onVideoCodecChange: (VideoCodecPref) -> Unit,
    onAudioCodecChange: (AudioCodecPref) -> Unit,
    onResolutionChange: (ResolutionPref) -> Unit,
    onPostProcessModeChange: (AudioPostProcessMode) -> Unit,
    onVocalCutStrengthChange: (Float) -> Unit,
    onPreserveBassToggle: (Boolean) -> Unit,
    onStemBalanceChange: (Float) -> Unit,
    onMidiInstrumentChange: (MidiInstrumentPreset) -> Unit,
    onMidiSensitivityChange: (Float) -> Unit,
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
    val extras = LocalLiquidExtras.current
    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0

    var showConfigureSheet by rememberSaveable { mutableStateOf(false) }
    var showSearchDownloadSheet by rememberSaveable { mutableStateOf(false) }
    var searchDownloadInitialTab by rememberSaveable { mutableIntStateOf(0) }

    val detectedLinkCount = detectedLinks.size
    val hasPlaylistLink = remember(detectedLinks) {
        detectedLinks.any { SourcePlatform.isPlaylistUrl(it) }
    }

    val segColors = SegmentedButtonDefaults.colors(
        activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
        activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        activeBorderColor = extras.accentPrimary,
        inactiveContainerColor = extras.glassContainer,
        inactiveContentColor = MaterialTheme.colorScheme.onSurface,
        inactiveBorderColor = MaterialTheme.colorScheme.outline
    )

    val isBrowserFrameMode = grabSubMode == GrabSubMode.ONLINE_SEARCH &&
        searchState.surfaceMode == SearchSurfaceMode.BUILT_IN_BROWSER

    Box(modifier = modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            if (isBrowserFrameMode) {
                // Dedicated non-scrolling outer Column so Built-in WebView owns 100% of inner scroll
                // Collapses outer header chrome & bottom nav gap while IME keyboard is visible
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)
                        .padding(
                            start = 12.dp,
                            end = 12.dp,
                            top = if (isImeVisible) 4.dp else 8.dp,
                            bottom = if (useNavRail || isImeVisible) 4.dp else 88.dp
                        ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AnimatedVisibility(visible = !isImeVisible) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            GrabModeSwitchRow(
                                grabSubMode = grabSubMode,
                                segColors = segColors,
                                onGrabSubModeChange = onGrabSubModeChange
                            )

                            OnlineSearchHeaderCard(
                                searchState = searchState,
                                segColors = segColors,
                                compact = true,
                                onSearchPlatformSelect = onSearchPlatformSelect,
                                onSearchSurfaceChange = onSearchSurfaceChange,
                                onSearchQueryChange = onSearchQueryChange,
                                onRunOnlineSearch = onRunOnlineSearch
                            )
                        }
                    }

                    BuiltInMediaBrowserCard(
                        targetUrl = searchState.browserCurrentUrl,
                        pageTitle = searchState.browserPageTitle,
                        activeMediaUrl = searchState.activeBrowserMediaUrl,
                        activeMediaTitle = searchState.activeBrowserMediaTitle,
                        activeMediaThumb = searchState.activeBrowserMediaThumb,
                        stagedUrls = searchState.selectedUrls,
                        onPageChanged = onUpdateBrowserPage,
                        onActiveMediaDetected = onUpdateActiveBrowserMedia,
                        onToggleStagedItem = onToggleStagedItem,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = when {
                            isImeVisible -> 16.dp
                            grabSubMode == GrabSubMode.ONLINE_SEARCH -> 168.dp
                            else -> 104.dp
                        }
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        HeroPrismBanner(
                            engineInitState = engineInitState,
                            activeQueueCount = activeQueueCount,
                            maxQueueLimit = maxQueueLimit,
                            runningCount = runningCount
                        )
                    }

                    // 2-Mode Switch: Paste Link vs Search Online
                    item {
                        GrabModeSwitchRow(
                            grabSubMode = grabSubMode,
                            segColors = segColors,
                            onGrabSubModeChange = onGrabSubModeChange
                        )
                    }

                    if (grabSubMode == GrabSubMode.PASTE_LINK) {
                        item {
                            LiquidGlassCard(
                                cornerRadius = 26.dp,
                                highlightAccent = extras.accentPrimary
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = lStr(R.string.quick_grab_title),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (detectedLinkCount > 0) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (hasPlaylistLink) {
                                                Surface(
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = extras.accentTertiary.copy(alpha = if (extras.isDark) 0.22f else 0.14f),
                                                    border = BorderStroke(1.dp, extras.accentTertiary.copy(alpha = 0.55f))
                                                ) {
                                                    Text(
                                                        text = lStr(R.string.badge_playlist_detected),
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = extras.accentTertiary,
                                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = extras.accentSecondary.copy(alpha = if (extras.isDark) 0.20f else 0.14f),
                                                border = BorderStroke(1.dp, extras.accentSecondary.copy(alpha = 0.50f))
                                            ) {
                                                Text(
                                                    text = lStr(R.string.links_detected, detectedLinkCount),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = extras.accentSecondary,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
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
                                    shape = RoundedCornerShape(18.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (extras.isDark) 0.72f else 0.90f),
                                        unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (extras.isDark) 0.56f else 0.80f),
                                        focusedBorderColor = extras.accentPrimary,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                        focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    placeholder = {
                                        Text(
                                            text = lStr(R.string.url_input_hint),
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
                                                Icon(
                                                    Icons.Rounded.Clear,
                                                    contentDescription = "Clear links",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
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
                                        shape = RoundedCornerShape(999.dp),
                                        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (extras.isDark) 0.35f else 0.65f),
                                            contentColor = MaterialTheme.colorScheme.onSurface
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("paste_url_button")
                                    ) {
                                        Icon(
                                            Icons.Rounded.ContentPaste,
                                            contentDescription = null,
                                            tint = extras.accentPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(lStr(R.string.action_paste), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }

                                    OutlinedButton(
                                        onClick = onAnalyzeClick,
                                        enabled = detectedLinkCount >= 1 && analysisState !is AnalysisUiState.Loading,
                                        shape = RoundedCornerShape(999.dp),
                                        border = BorderStroke(
                                            1.2.dp,
                                            if (detectedLinkCount >= 1) extras.accentPrimary.copy(alpha = 0.7f)
                                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                        ),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (extras.isDark) 0.35f else 0.65f),
                                            contentColor = MaterialTheme.colorScheme.onSurface
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("analyze_streams_button")
                                    ) {
                                        if (analysisState is AnalysisUiState.Loading) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                                color = extras.accentPrimary
                                            )
                                        } else {
                                            Icon(
                                                Icons.Rounded.Radar,
                                                contentDescription = null,
                                                tint = if (detectedLinkCount >= 1) extras.accentPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Spacer(Modifier.width(6.dp))
                                        Text(lStr(R.string.action_analyze), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }

                                PresetStripRow(
                                    config = config,
                                    onApplyPreset = onApplyPreset
                                )

                                DownloadAddonStrip(
                                    config = config,
                                    onSelectMode = onPostProcessModeChange,
                                    onVocalCutStrengthChange = onVocalCutStrengthChange,
                                    onPreserveBassToggle = onPreserveBassToggle,
                                    onStemBalanceChange = onStemBalanceChange,
                                    onMidiInstrumentChange = onMidiInstrumentChange,
                                    onMidiSensitivityChange = onMidiSensitivityChange
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    LiquidGradientButton(
                                        text = when {
                                            isExpandingPlaylist -> lStr(R.string.action_expanding_playlist)
                                            detectedLinkCount > 1 -> lStr(R.string.action_queue_batch, detectedLinkCount)
                                            else -> lStr(R.string.action_add_queue)
                                        },
                                        icon = Icons.Rounded.AddToQueue,
                                        enabled = detectedLinkCount >= 1 && !isExpandingPlaylist,
                                        onClick = onAddToQueueClick,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("add_to_queue_button")
                                    )

                                    ConfigureSettingCircleButton(
                                        isActive = config.useCustomConfig,
                                        onClick = { showConfigureSheet = true }
                                    )
                                }

                                if (config.useCustomConfig) {
                                    val customSummary = buildCustomSummaryLabel(config)
                                    Text(
                                        text = lStr(R.string.configure_active_tag, customSummary),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = extras.accentPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                AnimatedVisibility(visible = analysisState is AnalysisUiState.Error) {
                                    val errMsg = (analysisState as? AnalysisUiState.Error)?.message ?: ""
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.errorContainer
                                    ) {
                                        Text(
                                            text = errMsg,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // ONLINE SEARCH FEED MODE (Open-source direct results)
                        item {
                            OnlineSearchHeaderCard(
                                searchState = searchState,
                                segColors = segColors,
                                compact = false,
                                onSearchPlatformSelect = onSearchPlatformSelect,
                                onSearchSurfaceChange = onSearchSurfaceChange,
                                onSearchQueryChange = onSearchQueryChange,
                                onRunOnlineSearch = onRunOnlineSearch
                            )
                        }

                        if (searchState.isSearching) {
                            item {
                                LiquidGlassCard(
                                    cornerRadius = 18.dp,
                                    highlightAccent = extras.accentPrimary,
                                    contentPadding = PaddingValues(14.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.4.dp,
                                            color = extras.accentPrimary
                                        )
                                        Text(
                                            text = lStr(R.string.search_searching_platform, searchState.selectedPlatform.displayName),
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        if (searchState.errorMessage != null) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = searchState.errorMessage,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                        }

                        if (searchState.results.isNotEmpty()) {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = lStr(R.string.search_results_count, searchState.results.size),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (searchState.stagedItems.isNotEmpty()) {
                                        Text(
                                            text = lStr(R.string.search_selected_count, searchState.stagedItems.size),
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = extras.accentSecondary
                                        )
                                    }
                                }
                            }

                            items(searchState.results, key = { it.id }) { result ->
                                val isChecked = result.url in searchState.selectedUrls
                                SearchResultCard(
                                    result = result,
                                    selected = isChecked,
                                    onToggleSelect = { onToggleSearchSelection(result.url) },
                                    onInspect = { onInspectSpecificUrl(result.url) },
                                    onQuickDownload = {
                                        if (!isChecked) {
                                            onToggleStagedItem(result.url, result.title, result.thumbnailUrl)
                                        }
                                        searchDownloadInitialTab = 0
                                        showSearchDownloadSheet = true
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom-Right Floating Download Button (hidden when keyboard is open to avoid overlap/crushing)
        if (grabSubMode == GrabSubMode.ONLINE_SEARCH && !isImeVisible) {
            val stagedCount = searchState.stagedItems.size
            ExtendedFloatingActionButton(
                onClick = {
                    searchDownloadInitialTab = 0
                    showSearchDownloadSheet = true
                },
                shape = RoundedCornerShape(999.dp),
                containerColor = extras.accentPrimary,
                contentColor = Color(0xFF031920),
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 10.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .then(if (useNavRail) Modifier.navigationBarsPadding() else Modifier)
                    .padding(end = 18.dp, bottom = if (useNavRail) 20.dp else 94.dp)
                    .testTag("search_floating_download_button"),
                icon = {
                    if (stagedCount > 0) {
                        BadgedBox(
                            badge = {
                                Badge(containerColor = extras.accentSecondary, contentColor = Color(0xFF002114)) {
                                    Text("$stagedCount")
                                }
                            }
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null)
                        }
                    } else {
                        Icon(Icons.Rounded.Download, contentDescription = null)
                    }
                },
                text = {
                    Text(
                        text = lStr(R.string.search_fab_download),
                        fontWeight = FontWeight.Bold
                    )
                }
            )
        }
    }

    // Configure Setting Modal Sheet (Paste Link Card)
    if (showConfigureSheet) {
        val configureSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showConfigureSheet = false },
            sheetState = configureSheetState,
            containerColor = extras.glassDock,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 620.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ConfigureSheetHeader()
                CodecStudioContent(
                    config = config,
                    includeAddonStrip = true,
                    onModeChange = onModeChange,
                    onVideoContainerChange = onVideoContainerChange,
                    onAudioContainerChange = onAudioContainerChange,
                    onVideoCodecChange = onVideoCodecChange,
                    onAudioCodecChange = onAudioCodecChange,
                    onResolutionChange = onResolutionChange,
                    onPostProcessModeChange = onPostProcessModeChange,
                    onVocalCutStrengthChange = onVocalCutStrengthChange,
                    onPreserveBassToggle = onPreserveBassToggle,
                    onStemBalanceChange = onStemBalanceChange,
                    onMidiInstrumentChange = onMidiInstrumentChange,
                    onMidiSensitivityChange = onMidiSensitivityChange,
                    onLiveStreamToggle = onLiveStreamToggle,
                    onAria2cToggle = onAria2cToggle,
                    onSavePresetsClick = onSavePresetsClick
                )
                LiquidGradientButton(
                    text = lStr(R.string.configure_setting_use),
                    icon = Icons.Rounded.Check,
                    onClick = {
                        onActivateCustomConfig()
                        showConfigureSheet = false
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("apply_configure_setting_button")
                )
            }
        }
    }

    // 2-Tab Download Modal Sheet (1: Preset & Configure, 2: List)
    if (showSearchDownloadSheet) {
        SearchDownloadTwoTabSheet(
            config = config,
            searchState = searchState,
            isBrowserFrameMode = isBrowserFrameMode,
            initialTab = searchDownloadInitialTab,
            onDismiss = { showSearchDownloadSheet = false },
            onApplyPreset = onApplyPreset,
            onModeChange = onModeChange,
            onVideoContainerChange = onVideoContainerChange,
            onAudioContainerChange = onAudioContainerChange,
            onVideoCodecChange = onVideoCodecChange,
            onAudioCodecChange = onAudioCodecChange,
            onResolutionChange = onResolutionChange,
            onPostProcessModeChange = onPostProcessModeChange,
            onVocalCutStrengthChange = onVocalCutStrengthChange,
            onPreserveBassToggle = onPreserveBassToggle,
            onStemBalanceChange = onStemBalanceChange,
            onMidiInstrumentChange = onMidiInstrumentChange,
            onMidiSensitivityChange = onMidiSensitivityChange,
            onLiveStreamToggle = onLiveStreamToggle,
            onAria2cToggle = onAria2cToggle,
            onSavePresetsClick = onSavePresetsClick,
            onToggleStagedItem = onToggleStagedItem,
            onRemoveStagedItem = onRemoveStagedItem,
            onClearStagedItems = onClearStagedItems,
            onConfirmDownload = {
                val fallbackUrl = searchState.activeBrowserMediaUrl ?: searchState.browserCurrentUrl
                val fallbackTitle = searchState.activeBrowserMediaTitle ?: searchState.browserPageTitle
                onEnqueueStagedOrFallback(fallbackUrl, fallbackTitle)
                showSearchDownloadSheet = false
            }
        )
    }

    if (analysisState is AnalysisUiState.Success) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onDismissAnalysis,
            sheetState = sheetState,
            containerColor = extras.glassDock,
            contentColor = MaterialTheme.colorScheme.onSurface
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
internal fun FilledSearchGoButton(isSearching: Boolean, onClick: () -> Unit) {
    val extras = LocalLiquidExtras.current
    Surface(
        modifier = Modifier
            .height(52.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(enabled = !isSearching, onClick = onClick)
            .testTag("run_online_search_button"),
        shape = RoundedCornerShape(999.dp),
        color = extras.accentPrimary
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isSearching) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.2.dp,
                    color = Color(0xFF031920)
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = null,
                        tint = Color(0xFF031920),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = lStr(R.string.search_go),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF031920)
                    )
                }
            }
        }
    }
}

@Composable
internal fun GrabModeSwitchRow(
    grabSubMode: GrabSubMode,
    segColors: SegmentedButtonColors,
    onGrabSubModeChange: (GrabSubMode) -> Unit
) {
    SingleChoiceSegmentedButtonRow(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("grab_mode_switch")
    ) {
        GrabSubMode.entries.forEachIndexed { idx, mode ->
            val isSelected = grabSubMode == mode
            SegmentedButton(
                selected = isSelected,
                onClick = { onGrabSubModeChange(mode) },
                shape = SegmentedButtonDefaults.itemShape(idx, GrabSubMode.entries.size),
                colors = segColors,
                icon = {
                    Icon(
                        imageVector = if (mode == GrabSubMode.PASTE_LINK) Icons.Rounded.Link else Icons.Rounded.Search,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                modifier = Modifier.testTag("grab_submode_${mode.name.lowercase()}")
            ) {
                Text(
                    text = if (mode == GrabSubMode.PASTE_LINK) lStr(R.string.grab_mode_paste) else lStr(R.string.grab_mode_search),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun PresetStripRow(
    config: CaptureConfigState,
    onApplyPreset: (DownloadMode, ResolutionPref, VideoCodecPref, VideoContainer, AudioCodecPref, AudioContainer, AudioPostProcessMode) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = lStr(R.string.one_tap_presets),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickPreset.entries.forEach { preset ->
                val postMatch = if (preset == QuickPreset.AUDIO_MIDI) {
                    config.postProcessMode == AudioPostProcessMode.MIDI_CONVERT
                } else {
                    config.postProcessMode != AudioPostProcessMode.MIDI_CONVERT
                }
                val isActive = config.mode == preset.mode &&
                    config.resolution == preset.resolution &&
                    config.videoCodec == preset.videoCodec &&
                    postMatch &&
                    (if (preset.mode == DownloadMode.AUDIO_ONLY) {
                        config.audioContainer == preset.audioContainer
                    } else {
                        config.videoContainer == preset.videoContainer
                    })

                PresetGlassPill(
                    preset = preset,
                    selected = !config.useCustomConfig && isActive,
                    onClick = {
                        onApplyPreset(
                            preset.mode,
                            preset.resolution,
                            preset.videoCodec,
                            preset.videoContainer,
                            preset.audioCodec,
                            preset.audioContainer,
                            preset.postProcessMode
                        )
                    }
                )
            }
        }
    }
}

@Composable
internal fun DownloadAddonStrip(
    config: CaptureConfigState,
    onSelectMode: (AudioPostProcessMode) -> Unit,
    onVocalCutStrengthChange: (Float) -> Unit,
    onPreserveBassToggle: (Boolean) -> Unit,
    onStemBalanceChange: (Float) -> Unit,
    onMidiInstrumentChange: (MidiInstrumentPreset) -> Unit,
    onMidiSensitivityChange: (Float) -> Unit
) {
    val extras = LocalLiquidExtras.current
    var isPanelExpanded by rememberSaveable { mutableStateOf(false) }

    val activeAccent = when (config.postProcessMode) {
        AudioPostProcessMode.VOCAL_CUT -> extras.accentSecondary
        AudioPostProcessMode.SPLIT_STEMS -> extras.accentTertiary
        else -> extras.accentPrimary
    }

    val summaryTag = when (config.postProcessMode) {
        AudioPostProcessMode.VOCAL_CUT,
        AudioPostProcessMode.SPLIT_STEMS ->
            "${(config.vocalCutStrength * 100f).roundToInt()}% • ${if (config.preserveBass) "Sub-Bass" else "Full"}"
        AudioPostProcessMode.MIDI_CONVERT ->
            "${config.midiInstrument.label} • ${(config.midiSensitivity * 100f).roundToInt()}%"
        AudioPostProcessMode.NONE -> null
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = lStr(R.string.download_addon_label),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            if (summaryTag != null) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = activeAccent.copy(alpha = if (extras.isDark) 0.18f else 0.12f),
                    border = BorderStroke(1.dp, activeAccent.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { isPanelExpanded = !isPanelExpanded }
                        .testTag("addon_summary_toggle_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = activeAccent,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = summaryTag,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = activeAccent
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AudioPostProcessMode.entries.forEach { postMode ->
                val isSelected = config.postProcessMode == postMode
                val (lbl, icon, accent) = when (postMode) {
                    AudioPostProcessMode.NONE -> Triple(lStr(R.string.dsp_none), Icons.Rounded.Download, extras.accentPrimary)
                    AudioPostProcessMode.VOCAL_CUT -> Triple(lStr(R.string.dsp_vocal_cut), Icons.Rounded.MicOff, extras.accentSecondary)
                    AudioPostProcessMode.SPLIT_STEMS -> Triple(lStr(R.string.dsp_split_stems), Icons.Rounded.CallSplit, extras.accentTertiary)
                    AudioPostProcessMode.MIDI_CONVERT -> Triple(lStr(R.string.dsp_midi), Icons.Rounded.Piano, extras.accentPrimary)
                }
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        if (postMode == AudioPostProcessMode.NONE) {
                            onSelectMode(AudioPostProcessMode.NONE)
                            isPanelExpanded = false
                        } else if (config.postProcessMode == postMode) {
                            isPanelExpanded = !isPanelExpanded
                        } else {
                            onSelectMode(postMode)
                            isPanelExpanded = true
                        }
                    },
                    shape = RoundedCornerShape(999.dp),
                    leadingIcon = {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accent.copy(alpha = if (extras.isDark) 0.24f else 0.16f),
                        selectedLabelColor = MaterialTheme.colorScheme.onSurface,
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (extras.isDark) 0.55f else 0.78f),
                        labelColor = MaterialTheme.colorScheme.onSurface
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
                        selectedBorderColor = accent
                    ),
                    label = {
                        Text(
                            text = lbl,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            maxLines = 1
                        )
                    },
                    modifier = Modifier.testTag("download_addon_${postMode.name.lowercase()}")
                )
            }
        }

        // Expandable inline Toggle Chip Panel for Vocal Cut / Stems & MIDI DSP tuning
        AnimatedVisibility(visible = isPanelExpanded && config.postProcessMode != AudioPostProcessMode.NONE) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = if (extras.isDark) 0.68f else 0.90f),
                border = BorderStroke(1.2.dp, activeAccent.copy(alpha = 0.60f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("addon_toggle_config_panel")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (config.postProcessMode == AudioPostProcessMode.VOCAL_CUT ||
                        config.postProcessMode == AudioPostProcessMode.SPLIT_STEMS
                    ) {
                        Text(
                            text = lStr(R.string.studio_vocal_strength, (config.vocalCutStrength * 100f).roundToInt()),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Slider(
                            value = config.vocalCutStrength,
                            onValueChange = onVocalCutStrengthChange,
                            valueRange = 0.4f..1.0f,
                            colors = SliderDefaults.colors(
                                thumbColor = activeAccent,
                                activeTrackColor = activeAccent,
                                inactiveTrackColor = extras.trackBackground
                            ),
                            modifier = Modifier.testTag("addon_vocal_strength_slider")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = lStr(R.string.studio_preserve_bass),
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = config.preserveBass,
                                onCheckedChange = onPreserveBassToggle,
                                modifier = Modifier.testTag("addon_preserve_bass_switch")
                            )
                        }
                        StemBalanceMixerPanel(
                            balance = config.stemBalance,
                            onBalanceChange = onStemBalanceChange,
                            accentColor = activeAccent
                        )
                    } else if (config.postProcessMode == AudioPostProcessMode.MIDI_CONVERT) {
                        Text(
                            text = lStr(R.string.configure_midi_instrument),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MidiInstrumentPreset.entries.forEach { preset ->
                                StyledChoiceChip(
                                    selected = config.midiInstrument == preset,
                                    onClick = { onMidiInstrumentChange(preset) },
                                    label = preset.label
                                )
                            }
                        }
                        Text(
                            text = lStr(R.string.addon_midi_sensitivity, (config.midiSensitivity * 100f).roundToInt()),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Slider(
                            value = config.midiSensitivity,
                            onValueChange = onMidiSensitivityChange,
                            valueRange = 0.2f..1.0f,
                            colors = SliderDefaults.colors(
                                thumbColor = activeAccent,
                                activeTrackColor = activeAccent,
                                inactiveTrackColor = extras.trackBackground
                            ),
                            modifier = Modifier.testTag("addon_midi_sensitivity_slider")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        FilledTonalButton(
                            onClick = { isPanelExpanded = false },
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = activeAccent,
                                contentColor = Color(0xFF031920)
                            ),
                            modifier = Modifier
                                .height(42.dp)
                                .testTag("addon_apply_use_button")
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = lStr(R.string.addon_apply_use),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfigureSheetHeader() {
    val extras = LocalLiquidExtras.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(extras.accentPrimary.copy(alpha = if (extras.isDark) 0.22f else 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = null,
                tint = extras.accentPrimary,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = lStr(R.string.configure_setting),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = lStr(R.string.configure_setting_sub),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun buildCustomSummaryLabel(config: CaptureConfigState): String {
    val base = "${config.mode.label} • ${
        if (config.mode == DownloadMode.AUDIO_ONLY) config.audioContainer.label
        else "${config.resolution.label.substringBefore(" ")} • ${config.videoCodec.label}"
    }"
    return when (config.postProcessMode) {
        AudioPostProcessMode.NONE -> base
        AudioPostProcessMode.MIDI_CONVERT -> "$base • Auto MIDI (${config.midiInstrument.label})"
        else -> "$base • ${config.postProcessMode.label}"
    }
}

@Composable
private fun HeroPrismBanner(
    engineInitState: EngineInitState,
    activeQueueCount: Int,
    maxQueueLimit: Int,
    runningCount: Int
) {
    val extras = LocalLiquidExtras.current
    val isDark = extras.isDark
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(
            1.2.dp,
            Brush.linearGradient(listOf(extras.specularTop, extras.accentPrimary.copy(alpha = if (isDark) 0.55f else 0.35f)))
        ),
        shadowElevation = if (isDark) 6.dp else 2.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(128.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_studio_hero_1795882962484),
                contentDescription = "PrismFlow Engine banner",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = if (isDark) {
                                listOf(
                                    Color(0xF2060A14),
                                    Color(0xD4060A14),
                                    Color(0x88060A14)
                                )
                            } else {
                                listOf(
                                    Color(0xF2F8FAFC),
                                    Color(0xDCF0F4F8),
                                    Color(0xB8E2E8F0)
                                )
                            }
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = lStr(R.string.hero_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = if (isDark) Color.White else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val (statusText, statusColor) = when (engineInitState) {
                    is EngineInitState.Ready -> lStr(R.string.engine_ready) to if (isDark) Color(0xFF7AF2C6) else Color(0xFF0D9488)
                    is EngineInitState.Initializing -> lStr(R.string.engine_booting) to if (isDark) Color(0xFF7BEBFF) else Color(0xFF0284C7)
                    is EngineInitState.Uninitialized -> lStr(R.string.engine_standby) to if (isDark) Color(0xFF7BEBFF) else Color(0xFF0284C7)
                    is EngineInitState.Error -> lStr(R.string.engine_error) to if (isDark) Color(0xFFFF8F9F) else Color(0xFFE11D48)
                }

                val queueStatusText = if (runningCount > 0) {
                    "$activeQueueCount/$maxQueueLimit • ${lStr(R.string.active_badge, runningCount)}"
                } else {
                    "$activeQueueCount/$maxQueueLimit"
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = queueStatusText,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = if (isDark) Color(0xFFD6E3F8) else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.testTag("hero_queue_counter")
                    )

                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = statusColor,
                        maxLines = 1,
                        modifier = Modifier.testTag("hero_engine_status")
                    )
                }
            }
        }
    }
}

@Composable
private fun ConfigureSettingCircleButton(
    isActive: Boolean,
    onClick: () -> Unit
) {
    val extras = LocalLiquidExtras.current
    Surface(
        modifier = Modifier
            .size(52.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag("configure_setting_button"),
        shape = CircleShape,
        color = if (isActive) {
            extras.accentPrimary
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = if (extras.isDark) 0.72f else 0.92f)
        },
        border = BorderStroke(
            width = if (isActive) 2.dp else 1.2.dp,
            color = if (isActive) extras.accentSecondary else MaterialTheme.colorScheme.outline
        ),
        shadowElevation = if (isActive) 6.dp else 2.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = lStr(R.string.configure_setting),
                tint = if (isActive) Color(0xFF04141A) else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun PresetGlassPill(
    preset: QuickPreset,
    selected: Boolean,
    onClick: () -> Unit
) {
    val extras = LocalLiquidExtras.current
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("preset_${preset.name.lowercase()}"),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = if (extras.isDark) 0.65f else 0.85f)
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) extras.accentPrimary else MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = preset.icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Column {
                Text(
                    text = lStr(preset.labelRes),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = lStr(preset.subtitleRes),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) extras.accentPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SupportedSourcesRow() {
    val extras = LocalLiquidExtras.current
    val sources = listOf(
        "YouTube", "Playlist", "Shorts", "YT Live", "TikTok", "FB Reels", "IG Reels", "X", "Twitch", "1000+ Sites"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        sources.forEach { src ->
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (extras.isDark) 0.75f else 0.85f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
            ) {
                Text(
                    text = src,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
internal fun CodecStudioContent(
    config: CaptureConfigState,
    includeAddonStrip: Boolean = true,
    onModeChange: (DownloadMode) -> Unit,
    onVideoContainerChange: (VideoContainer) -> Unit,
    onAudioContainerChange: (AudioContainer) -> Unit,
    onVideoCodecChange: (VideoCodecPref) -> Unit,
    onAudioCodecChange: (AudioCodecPref) -> Unit,
    onResolutionChange: (ResolutionPref) -> Unit,
    onPostProcessModeChange: (AudioPostProcessMode) -> Unit,
    onVocalCutStrengthChange: (Float) -> Unit,
    onPreserveBassToggle: (Boolean) -> Unit,
    onStemBalanceChange: (Float) -> Unit,
    onMidiInstrumentChange: (MidiInstrumentPreset) -> Unit,
    onMidiSensitivityChange: (Float) -> Unit,
    onLiveStreamToggle: (Boolean) -> Unit,
    onAria2cToggle: (Boolean) -> Unit,
    onSavePresetsClick: () -> Unit
) {
    val extras = LocalLiquidExtras.current
    val segColors = SegmentedButtonDefaults.colors(
        activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
        activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        activeBorderColor = extras.accentPrimary,
        inactiveContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (extras.isDark) 0.5f else 0.75f),
        inactiveContentColor = MaterialTheme.colorScheme.onSurface,
        inactiveBorderColor = MaterialTheme.colorScheme.outline
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            DownloadMode.entries.forEachIndexed { index, mode ->
                SegmentedButton(
                    selected = config.mode == mode,
                    onClick = { onModeChange(mode) },
                    shape = SegmentedButtonDefaults.itemShape(index, DownloadMode.entries.size),
                    colors = segColors,
                    modifier = Modifier.testTag("mode_${mode.name.lowercase()}")
                ) {
                    Text(
                        text = when (mode) {
                            DownloadMode.VIDEO_AUDIO -> lStr(R.string.mode_video_audio)
                            DownloadMode.AUDIO_ONLY -> lStr(R.string.mode_audio)
                            DownloadMode.VIDEO_ONLY -> lStr(R.string.mode_video_only)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        if (config.mode != DownloadMode.AUDIO_ONLY) {
            ChipSection(label = lStr(R.string.label_resolution)) {
                ResolutionPref.entries.forEach { res ->
                    StyledChoiceChip(
                        selected = config.resolution == res,
                        onClick = { onResolutionChange(res) },
                        label = res.label
                    )
                }
            }

            ChipSection(label = lStr(R.string.label_video_codec)) {
                VideoCodecPref.entries.forEach { codec ->
                    StyledChoiceChip(
                        selected = config.videoCodec == codec,
                        onClick = { onVideoCodecChange(codec) },
                        label = codec.label
                    )
                }
            }

            ChipSection(label = lStr(R.string.label_video_container)) {
                VideoContainer.entries.forEach { container ->
                    StyledChoiceChip(
                        selected = config.videoContainer == container,
                        onClick = { onVideoContainerChange(container) },
                        label = container.label
                    )
                }
            }
        }

        if (config.mode != DownloadMode.VIDEO_ONLY) {
            ChipSection(label = lStr(R.string.label_audio_codec)) {
                AudioCodecPref.entries.forEach { codec ->
                    StyledChoiceChip(
                        selected = config.audioCodec == codec,
                        onClick = { onAudioCodecChange(codec) },
                        label = codec.label
                    )
                }
            }
        }

        if (config.mode == DownloadMode.AUDIO_ONLY) {
            ChipSection(label = lStr(R.string.label_audio_format)) {
                AudioContainer.entries.forEach { container ->
                    StyledChoiceChip(
                        selected = config.audioContainer == container,
                        onClick = { onAudioContainerChange(container) },
                        label = container.label
                    )
                }
            }
        }

        if (includeAddonStrip) {
            DownloadAddonStrip(
                config = config,
                onSelectMode = onPostProcessModeChange,
                onVocalCutStrengthChange = onVocalCutStrengthChange,
                onPreserveBassToggle = onPreserveBassToggle,
                onStemBalanceChange = onStemBalanceChange,
                onMidiInstrumentChange = onMidiInstrumentChange,
                onMidiSensitivityChange = onMidiSensitivityChange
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
                Icon(Icons.Rounded.LiveTv, contentDescription = null, tint = extras.accentPrimary, modifier = Modifier.size(20.dp))
                Column {
                    Text(
                        lStr(R.string.live_capture_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        lStr(R.string.live_capture_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                Icon(Icons.Rounded.Bolt, contentDescription = null, tint = extras.accentSecondary, modifier = Modifier.size(20.dp))
                Column {
                    Text(
                        lStr(R.string.aria2c_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        lStr(R.string.aria2c_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Switch(
                checked = config.useAria2c,
                onCheckedChange = onAria2cToggle,
                modifier = Modifier.testTag("aria2c_switch")
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(
                onClick = onSavePresetsClick,
                modifier = Modifier.testTag("save_presets_button")
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, tint = extras.accentPrimary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(lStr(R.string.save_default), color = extras.accentPrimary, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
internal fun StyledChoiceChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String
) {
    val extras = LocalLiquidExtras.current
    FilterChip(
        selected = selected,
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (extras.isDark) 0.55f else 0.78f),
            labelColor = MaterialTheme.colorScheme.onSurface
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.75f),
            selectedBorderColor = extras.accentPrimary
        ),
        label = { Text(label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) }
    )
}

@Composable
internal fun ChipSection(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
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
    val extras = LocalLiquidExtras.current
    var filterTab by remember { mutableIntStateOf(0) }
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
            .heightIn(max = 620.dp)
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
                        .size(86.dp, 58.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PlatformBadge(platform = media.platform)
                Text(
                    text = media.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${media.uploader} • ${formatDuration(media.durationSec)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        LiquidGradientButton(
            text = lStr(R.string.sheet_queue_best),
            icon = Icons.Rounded.Download,
            onClick = onEnqueueBest,
            modifier = Modifier.fillMaxWidth()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                0 to lStr(R.string.filter_all_count, media.formats.size),
                1 to lStr(R.string.filter_video),
                2 to lStr(R.string.filter_audio)
            ).forEach { (idx, label) ->
                StyledChoiceChip(
                    selected = filterTab == idx,
                    onClick = { filterTab = idx },
                    label = label
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .heightIn(min = 160.dp, max = 360.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filteredFormats, key = { it.formatId }) { fmt ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = extras.glassContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = fmt.resolutionLabel,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = extras.accentPrimary
                                )
                                Text(
                                    text = fmt.ext.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (fmt.fps > 0) {
                                    Text(
                                        text = "${fmt.fps}fps",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = "${fmt.codecBadge} • ${formatBytes(fmt.fileSizeBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        TextButton(onClick = { onEnqueueFormat(fmt) }) {
                            Icon(Icons.Rounded.AddToQueue, contentDescription = null, tint = extras.accentPrimary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(lStr(R.string.btn_queue), color = extras.accentPrimary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
