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
    val ambientBlobC: Color,
    val accentPrimary: Color,
    val accentSecondary: Color,
    val accentTertiary: Color,
    val statusWarn: Color,
    val statusError: Color,
    val trackBackground: Color,
    val primaryButtonGradient: List<Color>,
    val onPrimaryButtonGradient: Color
)

val LocalLiquidExtras = staticCompositionLocalOf {
    LiquidThemeExtras(
        isDark = true,
        glassContainer = LiquidGlassDark,
        glassDock = LiquidGlassDarkStrong,
        specularTop = Color(0x59FFFFFF),
        specularBottom = Color(0x382BE7FF),
        ambientBlobA = Color(0x2B00E5FF),
        ambientBlobB = Color(0x268B5CF6),
        ambientBlobC = Color(0x2200E699),
        accentPrimary = SignalCyan,
        accentSecondary = MintActive,
        accentTertiary = PrismViolet,
        statusWarn = AmberWarn,
        statusError = CoralError,
        trackBackground = Color(0xFF24324D),
        primaryButtonGradient = listOf(SignalCyan, MintActive),
        onPrimaryButtonGradient = Color(0xFF031920)
    )
}

private val FluxDarkColorScheme = darkColorScheme(
    primary = SignalCyan,
    onPrimary = OnSignalCyan,
    primaryContainer = Color(0xFF004556),
    onPrimaryContainer = Color(0xFFB5F4FF),
    secondary = MintActive,
    onSecondary = Color(0xFF002114),
    secondaryContainer = MintActiveContainer,
    onSecondaryContainer = Color(0xFFB0FFD9),
    tertiary = PrismViolet,
    onTertiary = Color(0xFF140836),
    tertiaryContainer = Color(0xFF332269),
    onTertiaryContainer = Color(0xFFE8DEFF),
    error = CoralError,
    onError = Color(0xFF330008),
    errorContainer = CoralErrorContainer,
    onErrorContainer = Color(0xFFFFC4CD),
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = CharcoalSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = SlateCard,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLow = CharcoalSurface,
    surfaceContainer = SlateCard,
    surfaceContainerHigh = SlateCardElevated,
    outline = BorderSubtle,
    outlineVariant = Color(0xFF283754)
)

private val FluxLightColorScheme = lightColorScheme(
    primary = CyanPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = CyanContainerLight,
    onPrimaryContainer = Color(0xFF00232C),
    secondary = EmeraldLight,
    onSecondary = Color.White,
    secondaryContainer = EmeraldContainerLight,
    onSecondaryContainer = Color(0xFF002413),
    tertiary = PrismVioletLightMode,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE7E0FF),
    onTertiaryContainer = Color(0xFF1C0C52),
    error = CoralErrorLightMode,
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD9),
    onErrorContainer = Color(0xFF410008),
    background = LightBg,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLow = LightSurface,
    surfaceContainer = Color(0xFFEBF2FC),
    surfaceContainerHigh = Color(0xFFD6E4F7),
    outline = LightOutline,
    outlineVariant = Color(0xFFB8C9E0)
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
            specularTop = Color(0x5EFFFFFF),
            specularBottom = Color(0x382BE7FF),
            ambientBlobA = Color(0x2800E5FF),
            ambientBlobB = Color(0x248B5CF6),
            ambientBlobC = Color(0x2000E699),
            accentPrimary = SignalCyan,
            accentSecondary = MintActive,
            accentTertiary = PrismViolet,
            statusWarn = AmberWarn,
            statusError = CoralError,
            trackBackground = Color(0xFF253450),
            primaryButtonGradient = listOf(SignalCyan, MintActive),
            onPrimaryButtonGradient = Color(0xFF031920)
        )
    } else {
        LiquidThemeExtras(
            isDark = false,
            glassContainer = LiquidGlassLight,
            glassDock = LiquidGlassLightStrong,
            specularTop = Color(0xFFFFFFFF),
            specularBottom = Color(0x707C98BD),
            ambientBlobA = Color(0x240096C7),
            ambientBlobB = Color(0x1E5433C4),
            ambientBlobC = Color(0x1E009E60),
            accentPrimary = CyanPrimaryLight,
            accentSecondary = EmeraldLight,
            accentTertiary = PrismVioletLightMode,
            statusWarn = AmberWarnLightMode,
            statusError = CoralErrorLightMode,
            trackBackground = Color(0xFFC5D6EC),
            primaryButtonGradient = listOf(Color(0xFF006A84), Color(0xFF007850)),
            onPrimaryButtonGradient = Color.White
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
