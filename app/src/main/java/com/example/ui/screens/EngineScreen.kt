package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Speed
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
import com.example.data.model.MemoryPressureLevel
import com.example.data.model.MemoryTelemetry
import com.example.data.model.RenderComputeMode
import com.example.data.settings.EngineSettings
import com.example.ui.components.LiquidGlassCard
import com.example.ui.lStr
import com.example.ui.theme.LocalLiquidExtras
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EngineScreen(
    settings: EngineSettings,
    memoryTelemetry: MemoryTelemetry,
    onLanguageChange: (AppLanguage) -> Unit,
    onMaxConcurrentChange: (Int) -> Unit,
    onMemoryGuardToggle: (Boolean) -> Unit,
    onCpuGuardToggle: (Boolean) -> Unit,
    onGpuGuardToggle: (Boolean) -> Unit,
    onRenderModeChange: (RenderComputeMode) -> Unit,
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

    val deviceMaxWorkers = memoryTelemetry.deviceMaxWorkers.coerceAtLeast(2)
    val clampedSliderConcurrency = settings.maxConcurrentDownloads.coerceIn(1, deviceMaxWorkers)
    val totalRamGb = (memoryTelemetry.totalRamMb / 1024f).coerceAtLeast(0.5f)

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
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

            // Dynamic Hardware-Scaled Queue Workers & Triple Guards (RAM / CPU / GPU)
            item {
                LiquidGlassCard(
                    cornerRadius = 24.dp,
                    highlightAccent = extras.accentPrimary
                ) {
                    SectionHeader(
                        icon = Icons.Rounded.Memory,
                        accent = extras.accentPrimary,
                        title = lStr(R.string.engine_queue_guard_title),
                        subtitle = lStr(
                            R.string.engine_device_spec,
                            memoryTelemetry.cpuCores,
                            totalRamGb,
                            deviceMaxWorkers
                        )
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                    SwitchRow(
                        title = lStr(R.string.engine_ram_guard_switch),
                        subtitle = lStr(R.string.engine_ram_guard_sub),
                        checked = settings.memoryGuardEnabled,
                        onCheckedChange = onMemoryGuardToggle,
                        testTag = "memory_guard_switch"
                    )

                    SwitchRow(
                        title = lStr(R.string.engine_cpu_guard_switch),
                        subtitle = lStr(R.string.engine_cpu_guard_sub),
                        checked = settings.cpuGuardEnabled,
                        onCheckedChange = onCpuGuardToggle,
                        testTag = "cpu_guard_switch"
                    )

                    SwitchRow(
                        title = lStr(R.string.engine_gpu_guard_switch),
                        subtitle = lStr(R.string.engine_gpu_guard_sub),
                        checked = settings.gpuGuardEnabled,
                        onCheckedChange = onGpuGuardToggle,
                        testTag = "gpu_guard_switch"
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
                                text = lStr(R.string.engine_threads_count, clampedSliderConcurrency, deviceMaxWorkers),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = extras.accentPrimary
                            )
                        }
                        Slider(
                            value = clampedSliderConcurrency.toFloat(),
                            onValueChange = { onMaxConcurrentChange(it.roundToInt().coerceIn(1, deviceMaxWorkers)) },
                            valueRange = 1f..deviceMaxWorkers.toFloat(),
                            steps = (deviceMaxWorkers - 2).coerceAtLeast(0),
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

            // Render Compute Allocation (Auto / CPU / GPU / Both) + Live Hardware Guard Telemetry
            item {
                RenderComputeCard(
                    selectedMode = settings.renderComputeMode,
                    telemetry = memoryTelemetry,
                    onModeSelected = onRenderModeChange
                )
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
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp)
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
private fun RenderComputeCard(
    selectedMode: RenderComputeMode,
    telemetry: MemoryTelemetry,
    onModeSelected: (RenderComputeMode) -> Unit
) {
    val extras = LocalLiquidExtras.current
    LiquidGlassCard(
        cornerRadius = 24.dp,
        highlightAccent = extras.accentTertiary
    ) {
        SectionHeader(
            icon = Icons.Rounded.DeveloperBoard,
            accent = extras.accentTertiary,
            title = lStr(R.string.engine_render_title),
            subtitle = lStr(R.string.engine_render_sub)
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

        // Live hardware chip info + Active resolved compute engine
        val activeTargetLabel = when (telemetry.activeRenderTarget) {
            RenderComputeMode.AUTO -> lStr(R.string.render_mode_auto)
            RenderComputeMode.CPU -> lStr(R.string.render_mode_cpu)
            RenderComputeMode.GPU -> lStr(R.string.render_mode_gpu)
            RenderComputeMode.HYBRID -> lStr(R.string.render_mode_hybrid)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = buildString {
                        append(telemetry.gpuVendor.displayName)
                        if (telemetry.gpuClockMhz > 0) append(" • ${telemetry.gpuClockMhz} MHz")
                    },
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${telemetry.gpuName} • ${telemetry.gpuProfileHint}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = extras.accentTertiary.copy(alpha = if (extras.isDark) 0.18f else 0.12f),
                border = BorderStroke(1.dp, extras.accentTertiary.copy(alpha = 0.45f))
            ) {
                Text(
                    text = lStr(R.string.render_active_chip, activeTargetLabel),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = extras.accentTertiary,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
        }

        // Clean 2x2 Grid selector for Auto / CPU / GPU / Both (never truncates labels)
        val options = listOf(
            Triple(RenderComputeMode.AUTO, R.string.render_mode_auto, Icons.Rounded.AutoAwesome),
            Triple(RenderComputeMode.CPU, R.string.render_mode_cpu, Icons.Rounded.Speed),
            Triple(RenderComputeMode.GPU, R.string.render_mode_gpu, Icons.Rounded.GraphicEq),
            Triple(RenderComputeMode.HYBRID, R.string.render_mode_hybrid, Icons.Rounded.DeveloperBoard)
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEach { (mode, labelRes, icon) ->
                        val isSelected = selectedMode == mode
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onModeSelected(mode) }
                                .testTag("render_mode_${mode.name.lowercase()}"),
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface.copy(alpha = if (extras.isDark) 0.55f else 0.80f)
                            },
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) extras.accentPrimary else MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = lStr(labelRes),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Live CPU Guard & GPU Guard pressure chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GuardMetricPill(
                label = lStr(R.string.guard_cpu_chip, telemetry.cpuLoadPercent, telemetry.cpuPressure.label.substringBefore(" ")),
                pressure = telemetry.cpuPressure,
                modifier = Modifier.weight(1f)
            )
            GuardMetricPill(
                label = lStr(R.string.guard_gpu_chip, telemetry.gpuLoadPercent, telemetry.gpuPressure.label.substringBefore(" ")),
                pressure = telemetry.gpuPressure,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun GuardMetricPill(
    label: String,
    pressure: MemoryPressureLevel,
    modifier: Modifier = Modifier
) {
    val extras = LocalLiquidExtras.current
    val tint = when (pressure) {
        MemoryPressureLevel.OPTIMAL -> extras.accentSecondary
        MemoryPressureLevel.MODERATE -> extras.accentPrimary
        MemoryPressureLevel.HIGH -> extras.statusWarn
        MemoryPressureLevel.CRITICAL -> extras.statusError
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = tint.copy(alpha = if (extras.isDark) 0.14f else 0.10f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.40f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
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
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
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
        "yt-dlp (Unlicense)" to "1000+ extractors & open online search (YouTube, YT Music, SoundCloud, Bilibili, Shorts, Live, TikTok, IG)",
        "FFmpeg (LGPL / GPL)" to "Full codec muxing & transcoding: H.264, H.265/HEVC, VP9, AV1, AAC, Opus, MP3, FLAC, Vorbis, WAV",
        "PrismFlow DSP Vocal Cut & Stem Lab" to "Open-source STFT Mid/Side spectral separation (Vocal Cut + Isolated Vocals) for any audio or video",
        "Polyphonic FFT -> Standard MIDI (.mid)" to "Harmonic Product Spectrum note transcription to SMF Format 0 with instrument selection",
        "PrismDeck Dual-Deck DJ Engine" to "Real-time AudioTrack PCM mixer: Crossfader, Pitch/BPM Sync, 3-Band EQ, Sweep Filter, Hot Cues, Loops, Echo/Flanger/Reverb, Synth Pads",
        "Adreno / Mali Hardware Render Optimizer" to "Prefers Qualcomm c2.qti.* or ARM/MTK/Exynos hardware MediaCodecs with GPU/RAM adaptive buffering",
        "aria2c (GPLv2) & youtubedl-android (GPLv3)" to "Native multi-connection downloader & Python/FFmpeg JNI runtime",
        "Jetpack Media3 ExoPlayer, Room & Compose M3 (Apache 2.0)" to "In-app adaptive playback + Hardware EQ + disk-backed 100-item queue"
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
