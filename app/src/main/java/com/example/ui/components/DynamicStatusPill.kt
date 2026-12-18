package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.InlineFeedbackCard
import com.example.ui.theme.LocalZarColors
import com.example.ui.theme.LocalZarVisualStyle

/**
 * Floating spring-animated Dynamic Status Pill pinned to the top safe area.
 * Replaces jarring inline status banners so transient feedback (copied, torch toggled,
 * workspace switched, archive extracted, errors) never shifts the Home layout or widgets.
 */
@Composable
fun DynamicStatusPill(
    banner: InlineFeedbackCard.StatusBanner?,
    onDismiss: () -> Unit,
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

    // Keep last non-null banner content during exit animation so it never flashes blank
    var renderedBanner by remember { mutableStateOf(banner) }
    if (banner != null) {
        renderedBanner = banner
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

    val hasLiveMicroIsland = banner == null && (isTorchOn || isWifiSharing || !compactClockText.isNullOrBlank())

    Box(
        modifier = modifier,
        contentAlignment = Alignment.TopCenter
    ) {
        // 1. Living Micro-Island (Torch active / Wi-Fi Share live / Compact Clock+Battery when keyboard open)
        AnimatedVisibility(
            visible = hasLiveMicroIsland,
            enter = enterTransition,
            exit = exitTransition
        ) {
            when {
                isTorchOn && onTurnOffTorch != null -> {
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
                    // Whisper-thin animated auto-dismiss progress hairline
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

private fun resolvePillIcon(message: String, isError: Boolean): ImageVector {
    if (isError) return Icons.Default.ErrorOutline
    val lower = message.lowercase()
    return when {
        "fener" in lower -> Icons.Default.FlashlightOn
        "kopya" in lower || "pano" in lower -> Icons.Default.ContentCopy
        "çalışma alanı" in lower || "alan:" in lower -> Icons.Default.Layers
        "wi-fi" in lower || "ping" in lower || "ağ" in lower -> Icons.Default.Wifi
        "zip" in lower || "arşiv" in lower || "apk" in lower -> Icons.Default.FolderZip
        "kaydedildi" in lower || "oluşturuldu" in lower || "taşındı" in lower -> Icons.Default.CheckCircle
        else -> Icons.Default.Bolt
    }
}
