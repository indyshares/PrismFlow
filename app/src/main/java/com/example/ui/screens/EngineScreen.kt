package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppLanguage
import com.example.data.model.MemoryTelemetry
import com.example.data.settings.EngineSettings
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.MemoryTelemetryCard
import com.example.ui.lStr
import com.example.ui.theme.LocalLiquidExtras
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EngineScreen(
    settings: EngineSettings,
    memoryTelemetry: MemoryTelemetry,
    activeQueueCount: Int,
    runningCount: Int,
    onLanguageChange: (AppLanguage) -> Unit,
    onMaxConcurrentChange: (Int) -> Unit,
    onMemoryGuardToggle: (Boolean) -> Unit,
    onMaxQueueCapacityChange: (Int) -> Unit,
    onAria2cToggle: (Boolean) -> Unit,
    onLiveFromStartToggle: (Boolean) -> Unit,
    onDarkModeToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalLiquidExtras.current
    val segColors = SegmentedButtonDefaults.colors(
        activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
        activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        activeBorderColor = extras.accentPrimary,
        inactiveContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (extras.isDark) 0.50f else 0.80f),
        inactiveContentColor = MaterialTheme.colorScheme.onSurface,
        inactiveBorderColor = MaterialTheme.colorScheme.outline
    )

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                MemoryTelemetryCard(
                    telemetry = memoryTelemetry,
                    activeQueueCount = activeQueueCount,
                    maxQueueLimit = settings.maxQueueCapacity,
                    runningCount = runningCount
                )
            }

            // Language Switcher Card (Thai / English / System)
            item {
                LiquidGlassCard(
                    cornerRadius = 24.dp,
                    highlightAccent = extras.accentPrimary
                ) {
                    SectionHeader(
                        icon = Icons.Rounded.Language,
                        accent = extras.accentPrimary,
                        title = lStr(R.string.engine_language_title),
                        subtitle = lStr(R.string.engine_language_sub)
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("language_segmented_row")
                    ) {
                        AppLanguage.entries.forEachIndexed { index, lang ->
                            SegmentedButton(
                                selected = settings.appLanguage == lang,
                                onClick = { onLanguageChange(lang) },
                                shape = SegmentedButtonDefaults.itemShape(index, AppLanguage.entries.size),
                                colors = segColors,
                                modifier = Modifier.testTag("lang_${lang.name.lowercase()}")
                            ) {
                                Text(
                                    text = when (lang) {
                                        AppLanguage.SYSTEM -> lStr(R.string.lang_system)
                                        AppLanguage.ENGLISH -> lStr(R.string.lang_english)
                                        AppLanguage.THAI -> lStr(R.string.lang_thai)
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (settings.appLanguage == lang) FontWeight.Bold else FontWeight.Medium
                                    )
                                )
                            }
                        }
                    }
                }
            }

            item {
                LiquidGlassCard(
                    cornerRadius = 24.dp,
                    highlightAccent = extras.accentPrimary
                ) {
                    SectionHeader(
                        icon = Icons.Rounded.Memory,
                        accent = extras.accentPrimary,
                        title = lStr(R.string.engine_queue_guard_title)
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                    SwitchRow(
                        title = lStr(R.string.engine_ram_guard_switch),
                        subtitle = lStr(R.string.engine_ram_guard_sub),
                        checked = settings.memoryGuardEnabled,
                        onCheckedChange = onMemoryGuardToggle,
                        testTag = "memory_guard_switch"
                    )

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                lStr(R.string.engine_max_concurrent),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = lStr(R.string.engine_threads_count, settings.maxConcurrentDownloads),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = extras.accentPrimary
                            )
                        }
                        Slider(
                            value = settings.maxConcurrentDownloads.toFloat(),
                            onValueChange = { onMaxConcurrentChange(it.roundToInt().coerceIn(1, 3)) },
                            valueRange = 1f..3f,
                            steps = 1,
                            colors = SliderDefaults.colors(
                                thumbColor = extras.accentPrimary,
                                activeTrackColor = extras.accentPrimary,
                                inactiveTrackColor = extras.trackBackground
                            ),
                            modifier = Modifier.testTag("concurrency_slider")
                        )
                    }

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                lStr(R.string.engine_queue_limit),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = lStr(R.string.engine_queue_limit_val, settings.maxQueueCapacity),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = extras.accentSecondary
                            )
                        }
                        Slider(
                            value = settings.maxQueueCapacity.toFloat(),
                            onValueChange = { onMaxQueueCapacityChange(it.roundToInt().coerceIn(10, 100)) },
                            valueRange = 10f..100f,
                            steps = 8,
                            colors = SliderDefaults.colors(
                                thumbColor = extras.accentSecondary,
                                activeTrackColor = extras.accentSecondary,
                                inactiveTrackColor = extras.trackBackground
                            ),
                            modifier = Modifier.testTag("queue_capacity_slider")
                        )
                    }
                }
            }

            item {
                LiquidGlassCard(
                    cornerRadius = 24.dp,
                    highlightAccent = extras.accentSecondary
                ) {
                    SectionHeader(
                        icon = Icons.Rounded.Tune,
                        accent = extras.accentSecondary,
                        title = lStr(R.string.engine_defaults_title)
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                    SwitchRow(
                        title = lStr(R.string.engine_aria2c_default),
                        subtitle = lStr(R.string.engine_aria2c_default_sub),
                        checked = settings.useAria2c,
                        onCheckedChange = onAria2cToggle,
                        testTag = "default_aria2c_switch"
                    )

                    SwitchRow(
                        title = lStr(R.string.engine_live_default),
                        subtitle = lStr(R.string.engine_live_default_sub),
                        checked = settings.liveFromStart,
                        onCheckedChange = onLiveFromStartToggle,
                        testTag = "default_live_switch"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f).padding(end = 12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(extras.accentTertiary.copy(alpha = if (extras.isDark) 0.22f else 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.DarkMode,
                                    contentDescription = null,
                                    tint = extras.accentTertiary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    lStr(R.string.engine_dark_mode),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = lStr(R.string.engine_dark_mode_sub),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = settings.darkMode,
                            onCheckedChange = onDarkModeToggle,
                            modifier = Modifier.testTag("dark_mode_switch")
                        )
                    }
                }
            }

            item {
                OpenSourceStackCard()
            }

            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = extras.glassContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Text(
                            text = lStr(R.string.developed_by_indyshares),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .padding(horizontal = 18.dp, vertical = 8.dp)
                                .testTag("developed_by_footer")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String? = null
) {
    val extras = LocalLiquidExtras.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = if (extras.isDark) 0.22f else 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(19.dp)
            )
        }
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun OpenSourceStackCard() {
    val extras = LocalLiquidExtras.current
    val stack = listOf(
        "yt-dlp (Unlicense)" to "1000+ extractors: YouTube, Shorts, Live, TikTok, FB/IG Reels, X, Twitch",
        "FFmpeg (LGPL / GPL)" to "Full codec muxing & transcoding: H.264, H.265/HEVC, VP9, AV1, AAC, Opus, MP3, FLAC, Vorbis, WAV",
        "aria2c (GPLv2)" to "Lightweight multi-connection HTTP/HTTPS download accelerator",
        "youtubedl-android (GPLv3)" to "Native Android JNI bridge bundling Python, yt-dlp, FFmpeg, aria2c",
        "Jetpack Media3 ExoPlayer (Apache 2.0)" to "In-app adaptive HLS, DASH, MKV, WebM, MP4, FLAC, Opus playback + Hardware EQ",
        "AndroidX Room, DataStore & Compose M3 (Apache 2.0)" to "Reactive disk-backed 100-item queue without RAM bloat"
    )

    LiquidGlassCard(
        cornerRadius = 24.dp,
        highlightAccent = extras.accentTertiary
    ) {
        SectionHeader(
            icon = Icons.Rounded.Code,
            accent = extras.accentTertiary,
            title = lStr(R.string.engine_oss_title)
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

        stack.forEachIndexed { idx, (name, desc) ->
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = extras.accentPrimary.copy(alpha = if (extras.isDark) 0.18f else 0.12f),
                    border = BorderStroke(1.dp, extras.accentPrimary.copy(alpha = 0.40f))
                ) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = extras.accentPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (idx < stack.lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            }
        }
    }
}
