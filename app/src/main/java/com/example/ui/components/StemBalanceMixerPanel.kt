package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.OpenSourceAudioProcessor
import com.example.ui.lStr
import com.example.ui.theme.LocalLiquidExtras
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Interactive Vocal <-> Music Balance Mixer:
 * - `-1.0f` = Vocals Only (Mute Music)
 * - ` 0.0f` = 50/50 Blend (100% Vocals + 100% Music)
 * - `+1.0f` = Music Only (Mute Vocals / Karaoke)
 * Includes `-` / `+` fine buttons and one-tap Mute Music / 50/50 / Mute Vocal buttons.
 */
@Composable
fun StemBalanceMixerPanel(
    balance: Float,
    onBalanceChange: (Float) -> Unit,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val extras = LocalLiquidExtras.current
    val (vocalGain, musicGain) = OpenSourceAudioProcessor.computeStemGains(balance)
    val vocalPct = (vocalGain * 100f).roundToInt()
    val musicPct = (musicGain * 100f).roundToInt()

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accentColor.copy(alpha = if (extras.isDark) 0.10f else 0.07f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.36f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = lStr(R.string.stem_balance_title),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = accentColor.copy(alpha = 0.20f)
                ) {
                    Text(
                        text = lStr(R.string.stem_balance_readout, vocalPct, musicPct),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accentColor,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Slider with [-] and [+] fine step buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilledTonalIconButton(
                    onClick = { onBalanceChange((balance - 0.15f).coerceIn(-1f, 1f)) },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = extras.accentTertiary.copy(alpha = 0.20f),
                        contentColor = extras.accentTertiary
                    ),
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("stem_balance_minus_btn")
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Shift toward vocals", modifier = Modifier.size(18.dp))
                }

                Slider(
                    value = balance.coerceIn(-1f, 1f),
                    onValueChange = { onBalanceChange(it.coerceIn(-1f, 1f)) },
                    valueRange = -1f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = accentColor,
                        activeTrackColor = accentColor,
                        inactiveTrackColor = extras.trackBackground
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("stem_balance_slider")
                )

                FilledTonalIconButton(
                    onClick = { onBalanceChange((balance + 0.15f).coerceIn(-1f, 1f)) },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = extras.accentSecondary.copy(alpha = 0.20f),
                        contentColor = extras.accentSecondary
                    ),
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("stem_balance_plus_btn")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Shift toward music", modifier = Modifier.size(18.dp))
                }
            }

            // Direction hints
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = lStr(R.string.stem_balance_left_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = extras.accentTertiary
                )
                Text(
                    text = lStr(R.string.stem_balance_center_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = lStr(R.string.stem_balance_right_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = extras.accentSecondary
                )
            }

            // Quick Mute / Reset buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BalancePresetButton(
                    label = lStr(R.string.stem_balance_mute_music),
                    icon = Icons.Rounded.MusicOff,
                    selected = balance <= -0.95f,
                    accent = extras.accentTertiary,
                    onClick = { onBalanceChange(-1.0f) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("stem_mute_music_btn")
                )
                BalancePresetButton(
                    label = lStr(R.string.stem_balance_center_hint),
                    icon = Icons.Rounded.Balance,
                    selected = abs(balance) < 0.08f,
                    accent = extras.accentPrimary,
                    onClick = { onBalanceChange(0.0f) },
                    modifier = Modifier
                        .weight(0.8f)
                        .testTag("stem_balance_center_btn")
                )
                BalancePresetButton(
                    label = lStr(R.string.stem_balance_mute_vocal),
                    icon = Icons.Rounded.MicOff,
                    selected = balance >= 0.95f,
                    accent = extras.accentSecondary,
                    onClick = { onBalanceChange(1.0f) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("stem_mute_vocal_btn")
                )
            }
        }
    }
}

@Composable
private fun BalancePresetButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalLiquidExtras.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accent.copy(alpha = 0.24f) else MaterialTheme.colorScheme.surface.copy(alpha = if (extras.isDark) 0.55f else 0.85f),
        border = BorderStroke(1.dp, if (selected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.40f)),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
