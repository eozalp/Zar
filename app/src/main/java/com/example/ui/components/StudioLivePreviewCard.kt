package com.example.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ZarPreferences
import com.example.system.WallpaperMode
import com.example.ui.CachedWallpaper
import com.example.ui.CustomWallpaperCache
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZarColors
import com.example.ui.theme.LocalZarVisualStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Interactive miniature Home Screen preview inside Studio Workshop:
 * Reflects wallpaper, scrim, automatic luminance contrast, frosted glass blur,
 * specular rims, live capsule aura, token pills, and thumb-first ordering in real time.
 */
@Composable
fun StudioLivePreviewCard(
    preferences: ZarPreferences,
    modifier: Modifier = Modifier
) {
    val visualStyle = LocalZarVisualStyle.current
    val zarColors = LocalZarColors.current
    var previewSearchMode by remember { mutableStateOf(true) }

    val wp = preferences.wallpaperConfig
    val cachedWallpaper by produceState<CachedWallpaper?>(initialValue = null, wp.mode, wp.customImagePath) {
        value = if (wp.mode == WallpaperMode.CUSTOM_PHOTO && !wp.customImagePath.isNullOrBlank()) {
            withContext(Dispatchers.IO) {
                runCatching { CustomWallpaperCache.decodeCached(wp.customImagePath) }.getOrNull()
            }
        } else null
    }

    val isDarkBackdrop = remember(
        wp.mode,
        wp.preset,
        wp.scrimAlpha,
        cachedWallpaper?.baseLuminance,
        preferences.autoWallpaperContrastEnabled,
        visualStyle.isDark
    ) {
        if (!preferences.autoWallpaperContrastEnabled) {
            wp.mode != WallpaperMode.CLEAN_CANVAS
        } else {
            when (wp.mode) {
                WallpaperMode.CLEAN_CANVAS -> visualStyle.isDark
                WallpaperMode.PRESET_GRADIENT -> wp.preset.isDarkBackdrop(wp.scrimAlpha)
                WallpaperMode.CUSTOM_PHOTO -> {
                    val baseLum = cachedWallpaper?.baseLuminance ?: 0.25f
                    (baseLum * (1f - wp.scrimAlpha)) < 0.54f
                }
                WallpaperMode.LIVE_SYSTEM_WALLPAPER -> true
            }
        }
    }

    val clockPrimary by animateColorAsState(
        targetValue = if (isDarkBackdrop) Color.White else MaterialTheme.colorScheme.onSurface,
        label = "studio_preview_clock_fg"
    )
    val clockSecondary by animateColorAsState(
        targetValue = if (isDarkBackdrop) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "studio_preview_clock_sub"
    )

    val blurTarget = if (
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        preferences.frostedGlassBlurEnabled &&
        preferences.translucentSurfaces &&
        previewSearchMode &&
        wp.mode != WallpaperMode.CLEAN_CANVAS
    ) 10.dp else 0.dp

    val blurRadius by animateDpAsState(
        targetValue = blurTarget,
        animationSpec = if (preferences.springAnimationsEnabled) spring(stiffness = Spring.StiffnessLow) else snap(),
        label = "studio_preview_blur"
    )

    val timeNow = remember {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    }
    val dateNow = remember {
        SimpleDateFormat("d MMMM", Locale.forLanguageTag("tr")).format(Date())
    }

    val primaryContainerColor = MaterialTheme.colorScheme.primaryContainer
    val bgColor = MaterialTheme.colorScheme.background
    val cleanBrush = remember(primaryContainerColor, bgColor) {
        Brush.verticalGradient(listOf(primaryContainerColor.copy(alpha = 0.2f), bgColor))
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("studio_live_preview_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Canlı Atölye Önizlemesi",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = buildString {
                            append(if (isDarkBackdrop) "Açık metin kontrastı" else "Koyu mürekkep kontrastı")
                            if (preferences.thumbFirstResults) append(" · Başparmak altta")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PreviewModePill(
                        label = "Boş",
                        selected = !previewSearchMode,
                        onClick = { previewSearchMode = false }
                    )
                    PreviewModePill(
                        label = "Arama",
                        selected = previewSearchMode,
                        onClick = { previewSearchMode = true }
                    )
                }
            }

            // Miniature Live Phone Viewport
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(206.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(20.dp)
                    )
            ) {
                // Wallpaper Layer
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (blurRadius > 0.dp) Modifier.blur(blurRadius) else Modifier)
                ) {
                    when (wp.mode) {
                        WallpaperMode.CLEAN_CANVAS -> {
                            Box(Modifier.fillMaxSize().background(cleanBrush))
                        }
                        WallpaperMode.LIVE_SYSTEM_WALLPAPER -> {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFF101828), Color(0xFF1E3A5F), Color(0xFF164E63))
                                        )
                                    )
                            )
                        }
                        WallpaperMode.PRESET_GRADIENT -> {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .background(Brush.verticalGradient(wp.preset.composeColors()))
                            )
                            if (wp.scrimAlpha > 0f) {
                                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = wp.scrimAlpha)))
                            }
                        }
                        WallpaperMode.CUSTOM_PHOTO -> {
                            val bmp = cachedWallpaper?.bitmap
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (wp.scrimAlpha > 0f) {
                                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = wp.scrimAlpha)))
                                }
                            } else {
                                Box(Modifier.fillMaxSize().background(cleanBrush))
                            }
                        }
                    }
                }

                // Miniature Interactive Foreground
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Top: Dynamic Status Pill or Serene Clock
                    if (!previewSearchMode) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = timeNow,
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontSize = 36.sp,
                                    fontWeight = FontWeight.Normal,
                                    letterSpacing = (-1.2).sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = clockPrimary
                            )
                            Text(
                                text = "$dateNow · ${preferences.activeSpace.name}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = clockSecondary
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (preferences.dynamicStatusPillEnabled) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(
                                        alpha = visualStyle.surfaceAlpha(0.96f, 0.84f)
                                    ),
                                    border = visualStyle.glassSpecularBorder(),
                                    modifier = Modifier.align(Alignment.CenterHorizontally)
                                ) {
                                    Text(
                                        text = "✓ ${preferences.activeSpace.name} alanı aktif",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            // Sample Result Card respecting Thumb-First ordering & Glass Surface
                            val sampleRows = if (preferences.thumbFirstResults) {
                                listOf("2 · Fatura_Arsiv.pdf" to false, "1 · Rapor_2026.pdf  (En yakın)" to true)
                            } else {
                                listOf("1 · Rapor_2026.pdf  (En iyi)" to true, "2 · Fatura_Arsiv.pdf" to false)
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(
                                    alpha = visualStyle.surfaceAlpha(1f, 0.84f)
                                ),
                                border = visualStyle.glassSpecularBorder()
                                    ?: BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    sampleRows.forEach { (title, isPrimary) ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(
                                                    if (isPrimary) MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)
                                                    else Color.Transparent
                                                )
                                                .padding(horizontal = 6.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.PictureAsPdf,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = title,
                                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                fontWeight = if (isPrimary) FontWeight.SemiBold else FontWeight.Normal,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (isPrimary && preferences.swipeRowActionsEnabled) {
                                                Icon(
                                                    imageVector = Icons.Default.Swipe,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Bottom: Live Token Pills + Miniature Command Capsule
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        AnimatedVisibility(
                            visible = previewSearchMode && preferences.liveTokenPillsEnabled,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                MiniTokenBadge(".d", zarColors.domainToken, visualStyle.isDark)
                                MiniTokenBadge(".pdf", zarColors.modifierToken, visualStyle.isDark)
                                MiniTokenBadge(".sun", zarColors.pipeToken, visualStyle.isDark)
                            }
                        }

                        val capsuleBorder = if (previewSearchMode && preferences.capsuleAuraEnabled) {
                            BorderStroke(
                                width = 1.5.dp,
                                brush = Brush.horizontalGradient(
                                    listOf(zarColors.focusRingStart, zarColors.focusRingMid, zarColors.focusRingEnd)
                                )
                            )
                        } else {
                            visualStyle.glassSpecularBorder()
                                ?: BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        }

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(
                                alpha = visualStyle.surfaceAlpha(1f, 0.86f)
                            ),
                            border = capsuleBorder,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (previewSearchMode) {
                                        Text(
                                            text = ".",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = zarColors.domainToken
                                        )
                                        Text(
                                            text = ".d.pdf.sun rapor",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Search,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "Ara veya .komut yaz",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                            maxLines = 1
                                        )
                                    }
                                }
                                if (previewSearchMode && preferences.cursorScrubberEnabled) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.CenterHorizontally)
                                            .width(42.dp)
                                            .height(2.dp)
                                            .clip(CircleShape)
                                            .background(zarColors.domainToken.copy(alpha = 0.45f))
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewModePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun MiniTokenBadge(
    token: String,
    accent: Color,
    isDark: Boolean
) {
    Surface(
        shape = CircleShape,
        color = accent.copy(alpha = if (isDark) 0.25f else 0.16f),
        border = BorderStroke(0.75.dp, accent.copy(alpha = 0.45f))
    ) {
        Text(
            text = token,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = accent,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}
