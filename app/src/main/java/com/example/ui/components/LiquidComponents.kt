package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalLiquidExtras

/**
 * Animated organic liquid backdrop with soft drifting radial gradient blobs.
 */
@Composable
fun LiquidAmbientBackdrop(
    modifier: Modifier = Modifier,
    reduceGpuLoad: Boolean = false,
    content: @Composable () -> Unit
) {
    val extras = LocalLiquidExtras.current
    val bgColor = MaterialTheme.colorScheme.background
    val transition = rememberInfiniteTransition(label = "liquid_ambient")

    val driftA by if (reduceGpuLoad) {
        remember { androidx.compose.runtime.mutableFloatStateOf(0.25f) }
    } else {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12000, easing = EaseInOutSine),
                repeatMode = RepeatMode.Reverse
            ),
            label = "drift_a"
        )
    }
    val driftB by if (reduceGpuLoad) {
        remember { androidx.compose.runtime.mutableFloatStateOf(0.55f) }
    } else {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 15500, easing = EaseInOutSine),
                repeatMode = RepeatMode.Reverse
            ),
            label = "drift_b"
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .drawBehind {
                val w = size.width
                val h = size.height

                val centerA = Offset(
                    x = w * (0.18f + 0.14f * driftA),
                    y = h * (0.14f + 0.08f * driftB)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(extras.ambientBlobA, Color.Transparent),
                        center = centerA,
                        radius = w * 0.72f
                    ),
                    radius = w * 0.72f,
                    center = centerA
                )

                val centerB = Offset(
                    x = w * (0.85f - 0.16f * driftB),
                    y = h * (0.42f + 0.12f * driftA)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(extras.ambientBlobB, Color.Transparent),
                        center = centerB,
                        radius = w * 0.68f
                    ),
                    radius = w * 0.68f,
                    center = centerB
                )

                if (!reduceGpuLoad) {
                    val centerC = Offset(
                        x = w * (0.35f + 0.22f * driftB),
                        y = h * (0.86f - 0.08f * driftA)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(extras.ambientBlobC, Color.Transparent),
                            center = centerC,
                            radius = w * 0.65f
                        ),
                        radius = w * 0.65f,
                        center = centerC
                    )
                }
            }
    ) {
        content()
    }
}

/**
 * Translucent Liquid Morphism card with specular top-left rim highlight and crisp contrast separation.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    highlightAccent: Color? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val extras = LocalLiquidExtras.current
    val shape = RoundedCornerShape(cornerRadius)
    val rimBrush = remember(extras, highlightAccent) {
        Brush.linearGradient(
            colors = listOf(
                highlightAccent?.copy(alpha = if (extras.isDark) 0.62f else 0.55f) ?: extras.specularTop,
                extras.specularBottom,
                highlightAccent?.copy(alpha = if (extras.isDark) 0.28f else 0.30f) ?: extras.specularBottom
            )
        )
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = extras.glassContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, rimBrush),
        shadowElevation = if (extras.isDark) 2.dp else 4.dp,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (extras.isDark) 0.05f else 0.42f),
                            Color.Transparent
                        )
                    )
                )
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

/**
 * Pill-shaped liquid gradient primary CTA with high-contrast label & tactile spring compression.
 */
@Composable
fun LiquidGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    colors: List<Color>? = null
) {
    val extras = LocalLiquidExtras.current
    val effectiveColors = colors ?: extras.primaryButtonGradient
    val activeContentColor = extras.onPrimaryButtonGradient
    val disabledBg = MaterialTheme.colorScheme.surfaceContainerHigh
    val disabledContent = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.97f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "btn_scale"
    )
    val shape = RoundedCornerShape(999.dp)

    Box(
        modifier = modifier
            .scale(scale)
            .height(52.dp)
            .clip(shape)
            .background(
                brush = if (enabled) {
                    Brush.horizontalGradient(effectiveColors)
                } else {
                    Brush.horizontalGradient(listOf(disabledBg, disabledBg))
                }
            )
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                enabled = enabled,
                onClick = onClick
            )
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) activeContentColor else disabledContent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (enabled) activeContentColor else disabledContent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Smooth animated liquid gradient progress bar with crisp visible track in both Dark & Light modes.
 */
@Composable
fun LiquidProgressTrack(
    progress: Float,
    colorStart: Color? = null,
    colorEnd: Color? = null,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp
) {
    val extras = LocalLiquidExtras.current
    val start = colorStart ?: extras.accentPrimary
    val end = colorEnd ?: extras.accentSecondary

    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "liquid_progress"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(999.dp))
            .background(extras.trackBackground)
    ) {
        if (animatedProgress > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedProgress)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(999.dp))
                    .background(Brush.horizontalGradient(listOf(start, end)))
            )
        }
    }
}

data class LiquidNavItem(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
    val badgeCount: Int = 0
)

/**
 * Floating Liquid Glass Pill Dock with spring-morphing active bubble and crisp contrast.
 */
@Composable
fun LiquidFloatingNavBar(
    items: List<LiquidNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalLiquidExtras.current
    val safeSelected = selectedIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp),
            shape = RoundedCornerShape(999.dp),
            color = extras.glassDock,
            border = BorderStroke(
                1.2.dp,
                Brush.linearGradient(listOf(extras.specularTop, extras.specularBottom))
            ),
            shadowElevation = 14.dp
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp)
            ) {
                val tabWidth = maxWidth / items.size.coerceAtLeast(1)
                val pillOffset by animateDpAsState(
                    targetValue = tabWidth * safeSelected,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "liquid_pill_offset"
                )

                // Morphing active liquid capsule
                Box(
                    modifier = Modifier
                        .offset(x = pillOffset)
                        .width(tabWidth)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    extras.accentPrimary.copy(alpha = if (extras.isDark) 0.24f else 0.16f),
                                    extras.accentSecondary.copy(alpha = if (extras.isDark) 0.22f else 0.14f)
                                )
                            )
                        )
                )

                Row(modifier = Modifier.fillMaxSize()) {
                    items.forEachIndexed { index, item ->
                        val selected = index == safeSelected
                        val contentColor by animateColorAsState(
                            targetValue = if (selected) {
                                extras.accentPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            label = "nav_item_color"
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { onSelect(index) }
                                .testTag(item.testTag),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                if (item.badgeCount > 0) {
                                    BadgedBox(
                                        badge = {
                                            Badge(
                                                containerColor = extras.accentSecondary,
                                                contentColor = if (extras.isDark) Color(0xFF002114) else Color.White
                                            ) {
                                                Text("${item.badgeCount}")
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label,
                                            tint = contentColor,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label,
                                        tint = contentColor,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                                    ),
                                    color = contentColor,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
