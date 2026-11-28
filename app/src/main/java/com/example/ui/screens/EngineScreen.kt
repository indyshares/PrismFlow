package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.MemoryTelemetry
import com.example.data.settings.EngineSettings
import com.example.ui.components.MemoryTelemetryCard
import com.example.ui.theme.MintActive
import com.example.ui.theme.SignalCyan
import kotlin.math.roundToInt

@Composable
fun EngineScreen(
    settings: EngineSettings,
    memoryTelemetry: MemoryTelemetry,
    activeQueueCount: Int,
    runningCount: Int,
    onMaxConcurrentChange: (Int) -> Unit,
    onMemoryGuardToggle: (Boolean) -> Unit,
    onMaxQueueCapacityChange: (Int) -> Unit,
    onAria2cToggle: (Boolean) -> Unit,
    onLiveFromStartToggle: (Boolean) -> Unit,
    onDarkModeToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(16.dp),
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

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Memory, contentDescription = null, tint = SignalCyan)
                            Text("Queue & Memory Guard", style = MaterialTheme.typography.titleMedium)
                        }

                        SwitchRow(
                            title = "Adaptive RAM Guard (Anti-Freeze)",
                            subtitle = "Automatically throttles worker threads when free RAM drops to prevent device lag or OOM",
                            checked = settings.memoryGuardEnabled,
                            onCheckedChange = onMemoryGuardToggle,
                            testTag = "memory_guard_switch"
                        )

                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Max Concurrent Downloads", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${settings.maxConcurrentDownloads} thread(s)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SignalCyan
                                )
                            }
                            Slider(
                                value = settings.maxConcurrentDownloads.toFloat(),
                                onValueChange = { onMaxConcurrentChange(it.roundToInt().coerceIn(1, 3)) },
                                valueRange = 1f..3f,
                                steps = 1,
                                modifier = Modifier.testTag("concurrency_slider")
                            )
                        }

                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Queue Capacity Limit", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${settings.maxQueueCapacity} / 100 items",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MintActive
                                )
                            }
                            Slider(
                                value = settings.maxQueueCapacity.toFloat(),
                                onValueChange = { onMaxQueueCapacityChange(it.roundToInt().coerceIn(10, 100)) },
                                valueRange = 10f..100f,
                                steps = 8,
                                modifier = Modifier.testTag("queue_capacity_slider")
                            )
                        }
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, tint = MintActive)
                            Text("Downloader & UI Defaults", style = MaterialTheme.typography.titleMedium)
                        }

                        SwitchRow(
                            title = "aria2c Multi-Connection Default",
                            subtitle = "Accelerate HTTP/HTTPS streams using open-source aria2c",
                            checked = settings.useAria2c,
                            onCheckedChange = onAria2cToggle,
                            testTag = "default_aria2c_switch"
                        )

                        SwitchRow(
                            title = "Capture Live Streams From Start",
                            subtitle = "Use --live-from-start and MPEG-TS buffering for YouTube Live & Twitch",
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
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.DarkMode, contentDescription = null, modifier = Modifier.size(20.dp))
                                Column {
                                    Text("Precision Studio Dark Theme", style = MaterialTheme.typography.titleSmall)
                                    Text("High-contrast obsidian console palette", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            }

            item {
                OpenSourceStackCard()
            }

            item { Spacer(Modifier.height(16.dp)) }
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
            Text(title, style = MaterialTheme.typography.titleSmall)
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
    val stack = listOf(
        "yt-dlp (Unlicense)" to "1000+ extractors: YouTube, Shorts, Live, TikTok, FB/IG Reels, X, Twitch",
        "FFmpeg (LGPL / GPL)" to "Full codec muxing & transcoding: H.264, H.265/HEVC, VP9, AV1, AAC, Opus, MP3, FLAC, Vorbis, WAV",
        "aria2c (GPLv2)" to "Lightweight multi-connection HTTP/HTTPS download accelerator",
        "youtubedl-android (GPLv3)" to "Native Android JNI bridge bundling Python, yt-dlp, FFmpeg, aria2c",
        "Jetpack Media3 ExoPlayer (Apache 2.0)" to "In-app adaptive HLS, DASH, MKV, WebM, MP4, FLAC, Opus playback",
        "AndroidX Room, DataStore & Compose M3 (Apache 2.0)" to "Reactive disk-backed 100-item queue without RAM bloat"
    )

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Code, contentDescription = null, tint = SignalCyan)
                Text("100% Open-Source Stack & Codecs", style = MaterialTheme.typography.titleMedium)
            }

            stack.forEachIndexed { idx, (name, desc) ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.labelMedium,
                            color = SignalCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = desc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (idx < stack.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                }
            }
        }
    }
}
