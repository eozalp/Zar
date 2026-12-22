package com.example.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class ZarThemeMode { LIGHT, DARK, SYSTEM }

@Immutable
data class ZarVisualStyle(
    val translucentSurfaces: Boolean = true,
    val frostedGlassBlurEnabled: Boolean = true,
    val springAnimationsEnabled: Boolean = true,
    val eyecandyEnabled: Boolean = true,
    val isWallpaperBackdrop: Boolean = false,
    val isDark: Boolean = false,
    val wallpaperAccentTint: Color? = null
) {
    /**
     * Computes clean wallpaper-adaptive surface alpha:
     * translucent frosted feel when over a wallpaper & toggle is ON, crisp solid otherwise.
     */
    fun surfaceAlpha(defaultAlpha: Float = 1f, glassAlpha: Float = 0.80f): Float {
        if (!translucentSurfaces) return defaultAlpha
        return if (isWallpaperBackdrop) glassAlpha else (glassAlpha + 0.14f).coerceAtMost(0.96f)
    }

    fun pillAlpha(): Float {
        if (!translucentSurfaces) return 1f
        return if (isWallpaperBackdrop) 0.74f else 0.92f
    }

    /**
     * Luminous 1dp top-lit crystal glass rim for cards, pills, and capsules.
     * Adapts across dark/light themes and solid/wallpaper backdrops, softly infusing
     * the dominant wallpaper or semantic accent when available.
     */
    fun glassSpecularBorder(accentTint: Color? = null): BorderStroke? {
        if (!translucentSurfaces && !eyecandyEnabled) return null
        val topAlpha = when {
            isWallpaperBackdrop && isDark -> 0.42f
            isWallpaperBackdrop -> 0.68f
            isDark -> 0.24f
            else -> 0.78f
        }
        val midAlpha = when {
            isWallpaperBackdrop && isDark -> 0.14f
            isWallpaperBackdrop -> 0.22f
            isDark -> 0.08f
            else -> 0.16f
        }
        val bottomAlpha = if (isDark) 0.10f else 0.11f
        val accent = accentTint ?: wallpaperAccentTint
        val topColor = if (accent != null && (isWallpaperBackdrop || accentTint != null)) {
            Color(
                red = (Color.White.red * 0.72f + accent.red * 0.28f).coerceIn(0f, 1f),
                green = (Color.White.green * 0.72f + accent.green * 0.28f).coerceIn(0f, 1f),
                blue = (Color.White.blue * 0.72f + accent.blue * 0.28f).coerceIn(0f, 1f),
                alpha = topAlpha
            )
        } else {
            Color.White.copy(alpha = topAlpha)
        }
        val midColor = if (isDark) Color.White.copy(alpha = midAlpha) else Color(0xFF94A3B8).copy(alpha = midAlpha)
        val bottomColor = if (isDark) Color.Black.copy(alpha = bottomAlpha) else Color(0xFF64748B).copy(alpha = bottomAlpha)
        return BorderStroke(
            width = 1.dp,
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to topColor,
                    0.42f to midColor,
                    1.0f to bottomColor
                )
            )
        )
    }
}

val LocalZarVisualStyle = staticCompositionLocalOf { ZarVisualStyle() }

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
    dynamicColorEnabled: Boolean = true,
    translucentSurfaces: Boolean = true,
    frostedGlassBlurEnabled: Boolean = true,
    springAnimationsEnabled: Boolean = true,
    eyecandyEnabled: Boolean = true,
    isWallpaperBackdrop: Boolean = false,
    wallpaperAccentTint: Color? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val isDark = when (themeMode) {
        ZarThemeMode.LIGHT -> false
        ZarThemeMode.DARK -> true
        ZarThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val useDynamic = dynamicColorEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val colorScheme = when {
        useDynamic && isDark -> dynamicDarkColorScheme(context)
        useDynamic && !isDark -> dynamicLightColorScheme(context)
        isDark -> ZarDarkColorScheme
        else -> ZarLightColorScheme
    }
    val baseSemantics = if (isDark) DarkZarSemantics else LightZarSemantics
    val semantics = if (useDynamic) {
        baseSemantics.copy(
            domainToken = colorScheme.primary,
            modifierToken = colorScheme.tertiary,
            pipeToken = colorScheme.secondary,
            payloadToken = colorScheme.onSurface,
            ghostText = colorScheme.onSurfaceVariant.copy(alpha = 0.48f),
            focusRingStart = colorScheme.primary,
            focusRingMid = colorScheme.secondary,
            focusRingEnd = colorScheme.tertiary,
            pipeChipContainer = colorScheme.secondaryContainer,
            pipeChipContent = colorScheme.onSecondaryContainer
        )
    } else {
        baseSemantics
    }
    val visualStyle = ZarVisualStyle(
        translucentSurfaces = translucentSurfaces,
        frostedGlassBlurEnabled = frostedGlassBlurEnabled,
        springAnimationsEnabled = springAnimationsEnabled,
        eyecandyEnabled = eyecandyEnabled,
        isWallpaperBackdrop = isWallpaperBackdrop,
        isDark = isDark,
        wallpaperAccentTint = wallpaperAccentTint
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val useLightIcons = isWallpaperBackdrop || isDark
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !useLightIcons
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !useLightIcons
            }
        }
    }

    CompositionLocalProvider(
        LocalZarColors provides semantics,
        LocalZarVisualStyle provides visualStyle
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ZarTypography,
            shapes = ZarShapes,
            content = content
        )
    }
}
