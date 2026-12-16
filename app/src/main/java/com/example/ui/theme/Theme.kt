package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class ZarThemeMode { LIGHT, DARK, SYSTEM }

@Immutable
data class ZarSemanticColors(
    val domainToken: Color,
    val modifierToken: Color,
    val pipeToken: Color,
    val payloadToken: Color,
    val ghostText: Color,
    val focusRingStart: Color,
    val focusRingMid: Color,
    val focusRingEnd: Color,
    val success: Color,
    val successContainer: Color,
    val pipeChipContainer: Color,
    val pipeChipContent: Color
)

private val LightZarSemantics = ZarSemanticColors(
    domainToken = GoogleIntelligentBlue,
    modifierToken = MineralTeal,
    pipeToken = CalmIndigo,
    payloadToken = DeepGraphiteInk,
    ghostText = MutedOutline.copy(alpha = 0.52f),
    focusRingStart = FocusRingBlue,
    focusRingMid = FocusRingPeriwinkle,
    focusRingEnd = FocusRingTeal,
    success = EmeraldSuccess,
    successContainer = SoftEmeraldContainer,
    pipeChipContainer = SoftIndigoContainer,
    pipeChipContent = CalmIndigo
)

private val DarkZarSemantics = ZarSemanticColors(
    domainToken = DarkSoftBlue,
    modifierToken = DarkSoftTeal,
    pipeToken = DarkSoftIndigo,
    payloadToken = DarkOnSurface,
    ghostText = DarkOutline.copy(alpha = 0.58f),
    focusRingStart = DarkSoftBlue,
    focusRingMid = DarkSoftIndigo,
    focusRingEnd = DarkSoftTeal,
    success = DarkSuccess,
    successContainer = DarkSuccessContainer,
    pipeChipContainer = Color(0xFF282C4B),
    pipeChipContent = DarkSoftIndigo
)

val LocalZarColors = staticCompositionLocalOf { LightZarSemantics }

private val ZarLightColorScheme = lightColorScheme(
    primary = GoogleIntelligentBlue,
    onPrimary = PureWhiteSurface,
    primaryContainer = SoftIceBlueContainer,
    onPrimaryContainer = DeepBlueOnContainer,
    secondary = BalancedCerulean,
    onSecondary = PureWhiteSurface,
    secondaryContainer = PaleSkyContainer,
    onSecondaryContainer = DeepSkyOnContainer,
    tertiary = MineralTeal,
    onTertiary = PureWhiteSurface,
    tertiaryContainer = SoftMintContainer,
    onTertiaryContainer = DeepTealOnContainer,
    background = CloudBackground,
    onBackground = DeepGraphiteInk,
    surface = CloudBackground,
    onSurface = DeepGraphiteInk,
    surfaceVariant = CoolNeutralSurface,
    onSurfaceVariant = SoftAshInk,
    surfaceContainerLowest = PureWhiteSurface,
    surfaceContainerLow = SoftIceSurfaceLow,
    surfaceContainer = CoolNeutralSurface,
    surfaceContainerHigh = SoftSlateSurfaceHigh,
    surfaceContainerHighest = SoftSlateSurfaceHighest,
    outline = MutedOutline,
    outlineVariant = HairlineOutline,
    error = RefinedRedError,
    onError = PureWhiteSurface,
    errorContainer = SoftRedContainer,
    onErrorContainer = DeepRedOnContainer
)

private val ZarDarkColorScheme = darkColorScheme(
    primary = DarkSoftBlue,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = SoftIceBlueContainer,
    secondary = DarkSoftSky,
    onSecondary = DeepSkyOnContainer,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = PaleSkyContainer,
    tertiary = DarkSoftTeal,
    onTertiary = DeepTealOnContainer,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = SoftMintContainer,
    background = DarkGraphiteBackground,
    onBackground = DarkOnSurface,
    surface = DarkGraphiteBackground,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkCardSurface,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkLowestSurface,
    surfaceContainerLow = DarkLowSurface,
    surfaceContainer = DarkCardSurface,
    surfaceContainerHigh = DarkHighSurface,
    surfaceContainerHighest = DarkHighestSurface,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC)
)

val ZarShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun ZarTheme(
    themeMode: ZarThemeMode = ZarThemeMode.LIGHT,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ZarThemeMode.LIGHT -> false
        ZarThemeMode.DARK -> true
        ZarThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (isDark) ZarDarkColorScheme else ZarLightColorScheme
    val semantics = if (isDark) DarkZarSemantics else LightZarSemantics

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !isDark
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    CompositionLocalProvider(LocalZarColors provides semantics) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ZarTypography,
            shapes = ZarShapes,
            content = content
        )
    }
}
