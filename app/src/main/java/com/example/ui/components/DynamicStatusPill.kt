package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.preview.BackgroundMediaState
import com.example.ui.InlineFeedbackCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZarColors
import com.example.ui.theme.LocalZarVisualStyle

/**
 * Living Interactive Dynamic Status Island pinned to the top safe area (and reachable to thumb height):
 * 1. Expandable Background Media Player Capsule (1-tap morph into Prev / -10s / Play-Pause / +10s / Next / Speed / Fullscreen).
 * 2. Live Torch 1-tap off & Wi-Fi Share live indicator pills.
 * 3. Shared-Element Compact Clock + Battery pill when Home keyboard is open.
 * 4. Transient auto-dismissing status banners.
 */
@Composable
fun DynamicStatusPill(
    banner: InlineFeedbackCard.StatusBanner?,
    onDismiss: () -> Unit,
    backgroundMedia: BackgroundMediaState = BackgroundMediaState(),
    onToggleMediaPlayPause: () -> Unit = {},
    onMediaSeekBy: (Int) -> Unit = {},
    onMediaSeekToFraction: (Float) -> Unit = {},
    onMediaCycleSpeed: () -> Unit = {},
    onMediaNext: () -> Unit = {},
    onMediaPrev: () -> Unit = {},
    onOpenMediaPreview: () -> Unit = {},
    onStopMedia: () -> Unit = {},
    forceExpandedMedia: Boolean = false,
    isTorchOn: Boolean = false,
    onTurnOffTorch: (() -> Unit)? = null,
    isWifiSharing: Boolean = false,
    onOpenWifiShare: (() -> Unit)? = null,
    compactClockText: String? = null,
    batteryPercent: Int? = null,
    modifier: Modifier = Modifier
) {
    val visualStyle = LocalZarVisualStyle.current
    val zarColors = LocalZarColors.current

    var renderedBanner by remember { mutableStateOf(banner) }
    if (banner != null) {
        renderedBanner = banner
    }

    var isMediaExpanded by remember(backgroundMedia.isActive) { mutableStateOf(forceExpandedMedia) }
    LaunchedEffect(forceExpandedMedia) {
        if (forceExpandedMedia && backgroundMedia.isActive) {
            isMediaExpanded = true
        }
    }

    val progress = remember { Animatable(1f) }
    LaunchedEffect(banner?.message, banner?.isError) {
        if (banner != null) {
            progress.snapTo(1f)
            val durationMs = if (banner.isError) 4400 else 3000
            progress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = durationMs, easing = LinearEasing)
            )
            onDismiss()
        }
    }

    val enterTransition = if (visualStyle.springAnimationsEnabled) {
        slideInVertically(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            initialOffsetY = { -it - 24 }
        ) + scaleIn(
            initialScale = 0.88f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            )
        ) + fadeIn(tween(150))
    } else {
        fadeIn(tween(120))
    }

    val exitTransition = if (visualStyle.springAnimationsEnabled) {
        slideOutVertically(
            animationSpec = spring(stiffness = Spring.StiffnessMedium),
            targetOffsetY = { -it - 16 }
        ) + scaleOut(targetScale = 0.92f) + fadeOut(tween(140))
    } else {
        fadeOut(tween(120))
    }

    val hasLiveMicroIsland = banner == null && (
        backgroundMedia.isActive || isTorchOn || isWifiSharing || !compactClockText.isNullOrBlank()
    )

    Box(
        modifier = modifier,
        contentAlignment = Alignment.TopCenter
    ) {
        // 1. Living Micro-Island (Background Media Player / Torch / Wi-Fi Share / Compact Clock+Battery)
        AnimatedVisibility(
            visible = hasLiveMicroIsland,
            enter = enterTransition,
            exit = exitTransition
        ) {
            val dropletEnter = if (visualStyle.springAnimationsEnabled) {
                scaleIn(
                    initialScale = 0.55f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                ) + expandHorizontally(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                ) + fadeIn(tween(150))
            } else fadeIn(tween(100))
            val dropletExit = if (visualStyle.springAnimationsEnabled) {
                scaleOut(targetScale = 0.6f) + shrinkHorizontally() + fadeOut(tween(120))
            } else fadeOut(tween(100))

            when {
                backgroundMedia.isActive -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.animateContentSize(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioLowBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                    ) {
                        BackgroundMediaIslandCapsule(
                            media = backgroundMedia,
                            expanded = isMediaExpanded,
                            onToggleExpanded = { isMediaExpanded = !isMediaExpanded },
                            onTogglePlayPause = onToggleMediaPlayPause,
                            onSeekBy = onMediaSeekBy,
                            onSeekToFraction = onMediaSeekToFraction,
                            onCycleSpeed = onMediaCycleSpeed,
                            onNext = onMediaNext,
                            onPrev = onMediaPrev,
                            onOpenPreview = onOpenMediaPreview,
                            onStop = onStopMedia
                        )
                        // Split-Merge Companion Droplet #1: Torch active alongside Background Media
                        AnimatedVisibility(
                            visible = isTorchOn && onTurnOffTorch != null && !isMediaExpanded,
                            enter = dropletEnter,
                            exit = dropletExit
                        ) {
                            Surface(
                                onClick = { onTurnOffTorch?.invoke() },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(
                                    alpha = visualStyle.surfaceAlpha(defaultAlpha = 0.96f, glassAlpha = 0.88f)
                                ),
                                border = visualStyle.glassSpecularBorder()
                                    ?: BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)),
                                shadowElevation = 4.dp,
                                modifier = Modifier
                                    .size(48.dp)
                                    .glassGlossSheen(cornerRadius = 24.dp, intensity = 1.0f, accentTint = MaterialTheme.colorScheme.tertiary)
                                    .semantics { contentDescription = "Fener açık, kapatmak için dokunun" }
                                    .testTag("living_island_split_torch")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.FlashlightOn,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                        // Split-Merge Companion Droplet #2: Wi-Fi Share active alongside Background Media
                        AnimatedVisibility(
                            visible = isWifiSharing && onOpenWifiShare != null && !isMediaExpanded,
                            enter = dropletEnter,
                            exit = dropletExit
                        ) {
                            Surface(
                                onClick = { onOpenWifiShare?.invoke() },
                                shape = CircleShape,
                                color = zarColors.successContainer.copy(
                                    alpha = visualStyle.surfaceAlpha(defaultAlpha = 0.96f, glassAlpha = 0.88f)
                                ),
                                border = visualStyle.glassSpecularBorder(zarColors.success)
                                    ?: BorderStroke(1.dp, zarColors.success.copy(alpha = 0.5f)),
                                shadowElevation = 4.dp,
                                modifier = Modifier
                                    .size(48.dp)
                                    .glassGlossSheen(cornerRadius = 24.dp, intensity = 1.0f, accentTint = zarColors.success)
                                    .semantics { contentDescription = "Wi-Fi paylaşım aktif" }
                                    .testTag("living_island_split_wifi")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Wifi,
                                        contentDescription = null,
                                        tint = zarColors.success,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                isTorchOn && onTurnOffTorch != null -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.animateContentSize(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioLowBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                    ) {
                        Surface(
                            onClick = onTurnOffTorch,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(
                                alpha = visualStyle.surfaceAlpha(defaultAlpha = 0.96f, glassAlpha = 0.88f)
                            ),
                            border = visualStyle.glassSpecularBorder(),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .semantics { contentDescription = "Fener açık, kapatmak için dokunun" }
                                .testTag("living_island_torch")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FlashlightOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Fener Açık · Kapat",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                        // Split-Merge Companion Droplet: Wi-Fi Share alongside Torch
                        AnimatedVisibility(
                            visible = isWifiSharing && onOpenWifiShare != null,
                            enter = dropletEnter,
                            exit = dropletExit
                        ) {
                            Surface(
                                onClick = { onOpenWifiShare?.invoke() },
                                shape = CircleShape,
                                color = zarColors.successContainer.copy(
                                    alpha = visualStyle.surfaceAlpha(defaultAlpha = 0.96f, glassAlpha = 0.88f)
                                ),
                                border = visualStyle.glassSpecularBorder()
                                    ?: BorderStroke(1.dp, zarColors.success.copy(alpha = 0.5f)),
                                shadowElevation = 4.dp,
                                modifier = Modifier
                                    .size(48.dp)
                                    .semantics { contentDescription = "Wi-Fi paylaşım aktif" }
                                    .testTag("living_island_split_wifi_torch")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Wifi,
                                        contentDescription = null,
                                        tint = zarColors.success,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                isWifiSharing && onOpenWifiShare != null -> {
                    Surface(
                        onClick = onOpenWifiShare,
                        shape = CircleShape,
                        color = zarColors.successContainer.copy(
                            alpha = visualStyle.surfaceAlpha(defaultAlpha = 0.96f, glassAlpha = 0.88f)
                        ),
                        border = visualStyle.glassSpecularBorder(),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .semantics { contentDescription = "Wi-Fi paylaşım aktif" }
                            .testTag("living_island_wifi")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(zarColors.success)
                            )
                            Icon(
                                imageVector = Icons.Default.Wifi,
                                contentDescription = null,
                                tint = zarColors.success,
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                text = "Wi-Fi Paylaşım Aktif",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                !compactClockText.isNullOrBlank() -> {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(
                            alpha = visualStyle.surfaceAlpha(defaultAlpha = 0.90f, glassAlpha = 0.72f)
                        ),
                        border = visualStyle.glassSpecularBorder(),
                        modifier = Modifier.testTag("living_island_compact_clock")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = compactClockText,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (batteryPercent != null && batteryPercent > 0) {
                                Text(
                                    text = "·  %$batteryPercent",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Transient Status Banner Pill (overlays micro-island smoothly)
        AnimatedVisibility(
            visible = banner != null,
            enter = enterTransition,
            exit = exitTransition
        ) {
            val current = renderedBanner ?: return@AnimatedVisibility
            val icon = resolvePillIcon(current.message, current.isError)
            val containerColor = if (current.isError) {
                MaterialTheme.colorScheme.errorContainer.copy(
                    alpha = visualStyle.surfaceAlpha(defaultAlpha = 0.98f, glassAlpha = 0.92f)
                )
            } else {
                MaterialTheme.colorScheme.surfaceContainerHighest.copy(
                    alpha = visualStyle.surfaceAlpha(defaultAlpha = 0.96f, glassAlpha = 0.86f)
                )
            }
            val contentColor = if (current.isError) {
                MaterialTheme.colorScheme.onErrorContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            }
            val accentColor = if (current.isError) {
                MaterialTheme.colorScheme.error
            } else {
                zarColors.domainToken
            }

            Surface(
                onClick = onDismiss,
                shape = CircleShape,
                color = containerColor,
                border = visualStyle.glassSpecularBorder(),
                shadowElevation = if (visualStyle.translucentSurfaces && visualStyle.isWallpaperBackdrop) 0.dp else 6.dp,
                modifier = Modifier
                    .widthIn(min = 120.dp, max = 340.dp)
                    .defaultMinSize(minHeight = 48.dp)
                    .frostedMicroGrain(cornerRadius = 24.dp)
                    .semantics { contentDescription = "Durum bildirimi: ${current.message}. Kapatmak için dokunun" }
                    .testTag("dynamic_status_pill")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = current.message,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                            color = contentColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.75f)
                            .height(2.dp)
                            .clip(CircleShape)
                            .background(contentColor.copy(alpha = 0.12f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress.value.coerceIn(0f, 1f))
                                .height(2.dp)
                                .clip(CircleShape)
                                .background(accentColor.copy(alpha = 0.85f))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BackgroundMediaIslandCapsule(
    media: BackgroundMediaState,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekBy: (Int) -> Unit,
    onSeekToFraction: (Float) -> Unit,
    onCycleSpeed: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onOpenPreview: () -> Unit,
    onStop: () -> Unit
) {
    val visualStyle = LocalZarVisualStyle.current
    val title = media.file?.name?.substringBeforeLast('.') ?: "Medya"
    val speedLabel = "${if (media.playbackSpeed == media.playbackSpeed.toInt().toFloat()) media.playbackSpeed.toInt() else media.playbackSpeed}×"

    val islandRadius = if (expanded) 26.dp else 28.dp
    val islandAlpha = if (expanded) {
        visualStyle.surfaceAlpha(defaultAlpha = 0.99f, glassAlpha = 0.97f)
    } else {
        visualStyle.surfaceAlpha(defaultAlpha = 0.99f, glassAlpha = 0.94f)
    }
    Surface(
        shape = RoundedCornerShape(islandRadius),
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = islandAlpha),
        border = visualStyle.glassSpecularBorder()
            ?: BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        shadowElevation = 6.dp,
        modifier = Modifier
            .widthIn(min = 210.dp, max = 356.dp)
            .glassGlossSheen(cornerRadius = islandRadius, intensity = 1.05f)
            .touchSpecularGlint(cornerRadius = islandRadius)
            .frostedMicroGrain(cornerRadius = islandRadius)
            .testTag("living_island_bg_media")
    ) {
        Box(
            modifier = Modifier.animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessHigh
                )
            )
        ) {
        if (!expanded) {
            // Compact morphic pill with 1-tap expand + organic audio wave + direct play/pause + progress hairline
            Column(
                modifier = Modifier
                    .clickable(onClick = onToggleExpanded)
                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 5.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OrganicAudioWaveBars(
                        isPlaying = media.isPlaying,
                        accentColor = MaterialTheme.colorScheme.primary
                    )
                    Column(modifier = Modifier.weight(1f, fill = false).widthIn(max = 175.dp)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${formatIslandTime(media.positionMs)} / ${formatIslandTime(media.durationMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    IconButton(
                        onClick = onTogglePlayPause,
                        modifier = Modifier.testTag("bg_media_mini_play_pause")
                    ) {
                        Icon(
                            imageVector = if (media.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (media.isPlaying) "Duraklat" else "Oynat",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 18.dp, top = 2.dp)
                        .height(2.5.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(media.progress.coerceIn(0.02f, 1f))
                            .height(2.5.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
        } else {
            // Expanded Dynamic Media Island Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onToggleExpanded)
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OrganicAudioWaveBars(
                            isPlaying = media.isPlaying,
                            accentColor = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    append(if (media.isPlaying) "Arka planda çalıyor" else "Duraklatıldı")
                                    if (media.playableSiblings.size > 1 && media.currentIndex >= 0) {
                                        append(" · ${media.currentIndex + 1}/${media.playableSiblings.size}")
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenPreview,
                        modifier = Modifier.testTag("bg_media_open_preview_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.OpenInFull,
                            contentDescription = "Önizleyiciyi aç",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onStop,
                        modifier = Modifier.testTag("bg_media_stop_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Durdur ve kapat",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                // Ultra-Slim Apple / Teenage Engineering Precision Scrub Track (4dp calm -> 7dp while dragging)
                Column(modifier = Modifier.fillMaxWidth()) {
                    PrecisionMediaScrubBar(
                        progress = media.progress,
                        onSeekToFraction = onSeekToFraction,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatIslandTime(media.positionMs),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        // Compact mechanical speed keycap centered cleanly between elapsed & total time (48dp touch target)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onCycleSpeed)
                                .testTag("bg_media_speed_btn")
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                                border = BorderStroke(
                                    0.75.dp,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)
                                )
                            ) {
                                Text(
                                    text = speedLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = formatIslandTime(media.durationMs),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Transport Controls Row (all 48dp touch targets)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onPrev,
                        enabled = media.hasPrev || media.positionMs > 4000,
                        modifier = Modifier.testTag("bg_media_prev_btn")
                    ) {
                        Icon(Icons.Default.SkipPrevious, contentDescription = "Önceki parça", modifier = Modifier.size(22.dp))
                    }
                    IconButton(
                        onClick = { onSeekBy(-10_000) },
                        modifier = Modifier.testTag("bg_media_rew_btn")
                    ) {
                        Icon(Icons.Default.Replay10, contentDescription = "10 saniye geri", modifier = Modifier.size(22.dp))
                    }
                    Surface(
                        onClick = onTogglePlayPause,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 52.dp, minHeight = 52.dp)
                            .testTag("bg_media_expanded_play_pause")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(12.dp)) {
                            Icon(
                                imageVector = if (media.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (media.isPlaying) "Duraklat" else "Oynat",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = { onSeekBy(10_000) },
                        modifier = Modifier.testTag("bg_media_fwd_btn")
                    ) {
                        Icon(Icons.Default.Forward10, contentDescription = "10 saniye ileri", modifier = Modifier.size(22.dp))
                    }
                    IconButton(
                        onClick = onNext,
                        enabled = media.hasNext,
                        modifier = Modifier.testTag("bg_media_next_btn")
                    ) {
                        Icon(Icons.Default.SkipNext, contentDescription = "Sonraki parça", modifier = Modifier.size(22.dp))
                    }
                }
            }
        }
        }
    }
}

private fun formatIslandTime(ms: Int): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val mins = totalSec / 60
    val secs = totalSec % 60
    return "%d:%02d".format(mins, secs)
}

/**
 * Custom Ultra-Slim Precision Scrub Bar (Apple Music / Teenage Engineering feel):
 * Rests at a razor-clean 4dp track (0 idle GPU frames), expands smoothly to 7dp ONLY while scrubbing,
 * supports instant tap-to-seek and horizontal drag with subtle haptic quarter-detents.
 */
@Composable
private fun PrecisionMediaScrubBar(
    progress: Float,
    onSeekToFraction: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(progress.coerceIn(0f, 1f)) }
    var lastDetentBucket by remember { mutableIntStateOf(-1) }

    val displayFraction = if (isDragging) dragFraction else progress.coerceIn(0f, 1f)
    val trackHeight by animateDpAsState(
        targetValue = if (isDragging) 7.dp else 4.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "media_scrub_track_height"
    )

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .height(26.dp)
            .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSeekToFraction(frac)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        dragFraction = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                        lastDetentBucket = (dragFraction * 4f).toInt()
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val frac = (change.position.x / trackWidthPx).coerceIn(0f, 1f)
                        dragFraction = frac
                        val bucket = (frac * 4f).toInt()
                        if (bucket != lastDetentBucket && bucket in 1..3) {
                            lastDetentBucket = bucket
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onSeekToFraction(frac)
                    },
                    onDragEnd = {
                        isDragging = false
                        lastDetentBucket = -1
                    },
                    onDragCancel = {
                        isDragging = false
                        lastDetentBucket = -1
                    }
                )
            }
            .testTag("bg_media_precision_scrub")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeight)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(displayFraction.coerceIn(0.015f, 1f))
                    .height(trackHeight)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}

private fun resolvePillIcon(message: String, isError: Boolean): ImageVector {
    if (isError) return Icons.Default.ErrorOutline
    val lower = message.lowercase()
    return when {
        "arka plan" in lower || "oynatma hızı" in lower -> Icons.Default.Headphones
        "fener" in lower -> Icons.Default.FlashlightOn
        "kopya" in lower || "pano" in lower -> Icons.Default.ContentCopy
        "çalışma alanı" in lower || "alan:" in lower -> Icons.Default.Layers
        "wi-fi" in lower || "ping" in lower || "ağ" in lower -> Icons.Default.Wifi
        "zip" in lower || "arşiv" in lower || "apk" in lower -> Icons.Default.FolderZip
        "kaydedildi" in lower || "oluşturuldu" in lower || "taşındı" in lower || "sabitlendi" in lower -> Icons.Default.CheckCircle
        else -> Icons.Default.Bolt
    }
}
