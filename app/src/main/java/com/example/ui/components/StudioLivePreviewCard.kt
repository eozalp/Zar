package com.example.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.ripple
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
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
 * Interactive collapsible miniature Home Screen preview inside Studio Workshop:
 * Reflects wallpaper, scrim, automatic luminance contrast, frosted glass blur,
 * specular rims, live capsule aura, high-contrast token pills, and thumb-first ordering in real time.
 */
@Composable
fun StudioLivePreviewCard(
    preferences: ZarPreferences,
    collapsed: Boolean = false,
    onToggleCollapsed: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val visualStyle = LocalZarVisualStyle.current
    val zarColors = LocalZarColors.current
    val haptics = LocalHapticFeedback.current
    var previewSearchMode by remember { mutableStateOf(true) }
    var sandboxMessage by remember { mutableStateOf<String?>(null) }
    var sandboxSwipePx by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(sandboxMessage) {
        if (sandboxMessage != null) {
            delay(1800L)
            sandboxMessage = null
        }
    }

    val animatedSandboxSwipe by animateFloatAsState(
        targetValue = sandboxSwipePx,
        animationSpec = if (preferences.springAnimationsEnabled) {
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
        } else snap(),
        label = "studio_sandbox_swipe"
    )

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
        !collapsed &&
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

    val chevronRotation by animateFloatAsState(
        targetValue = if (collapsed) 0f else 180f,
        animationSpec = if (preferences.springAnimationsEnabled) {
            spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
        } else snap(),
        label = "studio_preview_chevron"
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
    val presetBrush = remember(wp.preset) {
        Brush.verticalGradient(wp.preset.composeColors())
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("studio_live_preview_card")
    ) {
        Column(
            modifier = Modifier.padding(
                start = 12.dp,
                end = 8.dp,
                top = if (collapsed) 4.dp else 10.dp,
                bottom = if (collapsed) 4.dp else 12.dp
            ),
            verticalArrangement = Arrangement.spacedBy(if (collapsed) 0.dp else 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Canlı Önizleme",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                    Text(
                        text = buildString {
                            append(if (isDarkBackdrop) "Açık metin" else "Koyu mürekkep")
                            append(if (preferences.thumbFirstResults) " · Başparmak altta" else " · Üstten")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                AnimatedVisibility(
                    visible = !collapsed,
                    enter = fadeIn(tween(140)),
                    exit = fadeOut(tween(100))
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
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

                IconButton(
                    onClick = onToggleCollapsed,
                    modifier = Modifier.testTag("studio_preview_toggle_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = if (collapsed) "Önizlemeyi aç" else "Önizlemeyi gizle",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(22.dp)
                            .graphicsLayer { rotationZ = chevronRotation }
                    )
                }
            }

            // Collapsible Miniature Live Phone Viewport
            AnimatedVisibility(
                visible = !collapsed,
                enter = if (preferences.springAnimationsEnabled) {
                    expandVertically(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) + fadeIn(tween(160))
                } else expandVertically(tween(90)) + fadeIn(tween(90)),
                exit = if (preferences.springAnimationsEnabled) {
                    shrinkVertically(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    ) + fadeOut(tween(110))
                } else shrinkVertically(tween(80)) + fadeOut(tween(80))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 4.dp)
                        .height(188.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(18.dp)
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
                                Box(Modifier.fillMaxSize().background(presetBrush))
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
                            .padding(horizontal = 11.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        AnimatedContent(
                            targetState = previewSearchMode,
                            transitionSpec = {
                                fadeIn(tween(150)) togetherWith fadeOut(tween(110))
                            },
                            label = "studio_preview_mode_content"
                        ) { isSearch ->
                            if (!isSearch) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = timeNow,
                                        style = MaterialTheme.typography.headlineLarge.copy(
                                            fontSize = 34.sp,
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
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    if (preferences.dynamicStatusPillEnabled) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(
                                                alpha = visualStyle.surfaceAlpha(0.96f, 0.88f)
                                            ),
                                            border = visualStyle.glassSpecularBorder(),
                                            modifier = Modifier.align(Alignment.CenterHorizontally)
                                        ) {
                                            Text(
                                                text = sandboxMessage ?: "✓ ${preferences.activeSpace.name} alanı aktif",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    // Interactive Sandbox Sample Result Card (swipe primary row left/right!)
                                    val sampleRows = if (preferences.thumbFirstResults) {
                                        listOf("2 · Fatura_Arsiv.pdf" to false, "1 · Rapor_2026.pdf  (Kaydır)" to true)
                                    } else {
                                        listOf("1 · Rapor_2026.pdf  (Kaydır)" to true, "2 · Fatura_Arsiv.pdf" to false)
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(13.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(
                                            alpha = visualStyle.surfaceAlpha(1f, 0.88f)
                                        ),
                                        border = visualStyle.glassSpecularBorder()
                                            ?: BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            sampleRows.forEach { (title, isPrimary) ->
                                                val rowMod = if (isPrimary && preferences.swipeRowActionsEnabled) {
                                                    Modifier
                                                        .graphicsLayer { translationX = animatedSandboxSwipe }
                                                        .pointerInput(preferences.hapticFeedback) {
                                                            detectHorizontalDragGestures(
                                                                onDragEnd = {
                                                                    if (sandboxSwipePx > 46f) {
                                                                        if (preferences.hapticFeedback) {
                                                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                        }
                                                                        sandboxMessage = "↗ Sağ kaydırma: Önizle"
                                                                    } else if (sandboxSwipePx < -46f) {
                                                                        if (preferences.hapticFeedback) {
                                                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                        }
                                                                        sandboxMessage = "↖ Sol kaydırma: Paylaş"
                                                                    }
                                                                    sandboxSwipePx = 0f
                                                                },
                                                                onDragCancel = { sandboxSwipePx = 0f },
                                                                onHorizontalDrag = { change, dragAmount ->
                                                                    change.consume()
                                                                    sandboxSwipePx = (sandboxSwipePx + dragAmount).coerceIn(-76f, 76f)
                                                                }
                                                            )
                                                        }
                                                } else Modifier
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .then(rowMod)
                                                        .background(
                                                            if (isPrimary) MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f)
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
                                                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                                                            modifier = Modifier.size(12.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Bottom: High-Contrast Token Pills + Miniature Command Capsule
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            AnimatedVisibility(
                                visible = previewSearchMode && preferences.liveTokenPillsEnabled,
                                enter = fadeIn(tween(140)),
                                exit = fadeOut(tween(100))
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    MiniTokenBadge(".d", zarColors.domainToken)
                                    MiniTokenBadge(".pdf", zarColors.modifierToken)
                                    MiniTokenBadge(".sun", zarColors.pipeToken)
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

                            val capsuleInteraction = remember { MutableInteractionSource() }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(
                                    alpha = visualStyle.surfaceAlpha(1f, 0.90f)
                                ),
                                border = capsuleBorder,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tactilePressScale(interactionSource = capsuleInteraction, pressedScale = 0.985f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable(
                                        interactionSource = capsuleInteraction,
                                        indication = ripple()
                                    ) {
                                        if (preferences.hapticFeedback) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        if (!previewSearchMode) {
                                            previewSearchMode = true
                                        } else {
                                            sandboxMessage = "⚡ .d.pdf.sun çalıştırıldı"
                                        }
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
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
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "Ara veya .komut yaz",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    if (previewSearchMode && preferences.cursorScrubberEnabled) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.CenterHorizontally)
                                                .width(40.dp)
                                                .height(2.dp)
                                                .clip(CircleShape)
                                                .background(zarColors.domainToken.copy(alpha = 0.5f))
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
}

@Composable
private fun PreviewModePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        label = "preview_pill_bg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "preview_pill_fg"
    )
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = bg
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun MiniTokenBadge(
    token: String,
    accent: Color
) {
    // Opaque-tinted pill backing keeps token pills razor-sharp on BOTH light paper and dark midnight wallpapers
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.90f),
        border = BorderStroke(0.9.dp, accent.copy(alpha = 0.65f))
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
