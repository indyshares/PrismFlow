package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

data class LiquidThemeExtras(
    val isDark: Boolean,
    val glassContainer: Color,
    val glassDock: Color,
    val specularTop: Color,
    val specularBottom: Color,
    val ambientBlobA: Color,
    val ambientBlobB: Color,
    val ambientBlobC: Color
)

val LocalLiquidExtras = staticCompositionLocalOf {
    LiquidThemeExtras(
        isDark = true,
        glassContainer = LiquidGlassDark,
        glassDock = LiquidGlassDarkStrong,
        specularTop = SpecularWhite,
        specularBottom = Color(0x18FFFFFF),
        ambientBlobA = Color(0x3800E5FF),
        ambientBlobB = Color(0x338B5CF6),
        ambientBlobC = Color(0x2800E699)
    )
}

private val FluxDarkColorScheme = darkColorScheme(
    primary = SignalCyan,
    onPrimary = OnSignalCyan,
    primaryContainer = Color(0xFF003B46),
    onPrimaryContainer = Color(0xFF9DF0FF),
    secondary = MintActive,
    onSecondary = Color(0xFF002114),
    secondaryContainer = MintActiveContainer,
    onSecondaryContainer = Color(0xFF9BFFCE),
    tertiary = PrismViolet,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF2D1E5F),
    onTertiaryContainer = Color(0xFFE0D4FF),
    error = CoralError,
    onError = Color(0xFF330008),
    errorContainer = CoralErrorContainer,
    onErrorContainer = Color(0xFFFFB4BE),
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = CharcoalSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = SlateCard,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLow = CharcoalSurface,
    surfaceContainer = SlateCard,
    surfaceContainerHigh = SlateCardElevated,
    outline = BorderSubtle
)

private val FluxLightColorScheme = lightColorScheme(
    primary = CyanPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = CyanContainerLight,
    onPrimaryContainer = Color(0xFF002026),
    secondary = EmeraldLight,
    onSecondary = Color.White,
    secondaryContainer = EmeraldContainerLight,
    onSecondaryContainer = Color(0xFF002110),
    tertiary = PrismIndigo,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE0E7FF),
    onTertiaryContainer = Color(0xFF1E1B4B),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = LightBg,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightSurfaceVariant,
    surfaceContainerHigh = Color(0xFFD5E4F6),
    outline = LightOutline
)

val FluxShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

@Composable
fun FluxDlTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> FluxDarkColorScheme
        else -> FluxLightColorScheme
    }

    val liquidExtras = if (darkTheme) {
        LiquidThemeExtras(
            isDark = true,
            glassContainer = LiquidGlassDark,
            glassDock = LiquidGlassDarkStrong,
            specularTop = Color(0x4DFFFFFF),
            specularBottom = Color(0x1400E5FF),
            ambientBlobA = Color(0x3600E5FF),
            ambientBlobB = Color(0x308B5CF6),
            ambientBlobC = Color(0x2800E699)
        )
    } else {
        LiquidThemeExtras(
            isDark = false,
            glassContainer = LiquidGlassLight,
            glassDock = LiquidGlassLightStrong,
            specularTop = Color(0xCCFFFFFF),
            specularBottom = Color(0x4400839E),
            ambientBlobA = Color(0x3000B4D8),
            ambientBlobB = Color(0x266366F1),
            ambientBlobC = Color(0x2400C48C)
        )
    }

    CompositionLocalProvider(LocalLiquidExtras provides liquidExtras) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FluxTypography,
            shapes = FluxShapes,
            content = content
        )
    }
}
