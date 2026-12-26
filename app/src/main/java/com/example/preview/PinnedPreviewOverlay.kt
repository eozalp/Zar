package com.example.preview

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.system.FileCategory
import com.example.system.SafFileItem
import com.example.ui.components.ZarKinematics
import com.example.ui.components.frostedMicroGrain
import com.example.ui.components.glassGlossSheen
import com.example.ui.components.rememberZarHaptics
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZarVisualStyle
import java.io.File
import kotlin.math.roundToInt

private enum class PinnedCardMode { COMPACT, READING, GHOST }
private enum class DockedEdge { NONE, LEFT, RIGHT }

/**
 * Ghost-Glass floating PiP overlay for pinned file previews:
 * - Drag anywhere across the launcher while typing, calculating, or calling.
 * - Push into left/right screen edge to collapse into a slim glass Edge Tab (Kenar Kulakçığı).
 * - Double-tap card to cycle Compact ↔ Reading ↔ Semi-Transparent Ghost mode.
 * - Supports live PDF page stepping, text scrolling, images, and 1-tap expand back to full screen.
 */
@Composable
fun PinnedPreviewOverlay(
    file: SafFileItem,
    content: FilePreviewContent,
    hapticEnabled: Boolean,
    onSelectPdfPage: (Int) -> Unit,
    onExpand: () -> Unit,
    onUnpin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visualStyle = LocalZarVisualStyle.current
    val density = LocalDensity.current
    val haptics = rememberZarHaptics(hapticEnabled)

    var cardMode by remember(file.documentUri) { mutableStateOf(PinnedCardMode.COMPACT) }
    var dockedEdge by remember(file.documentUri) { mutableStateOf(DockedEdge.NONE) }
    var offsetX by remember(file.documentUri) { mutableFloatStateOf(Float.NaN) }
    var offsetY by remember(file.documentUri) { mutableFloatStateOf(Float.NaN) }

    val targetWidth by animateDpAsState(
        targetValue = when (cardMode) {
            PinnedCardMode.COMPACT -> 226.dp
            PinnedCardMode.READING -> 308.dp
            PinnedCardMode.GHOST -> 248.dp
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "pinned_pip_width"
    )
    val targetHeight by animateDpAsState(
        targetValue = when (cardMode) {
            PinnedCardMode.COMPACT -> 178.dp
            PinnedCardMode.READING -> 252.dp
            PinnedCardMode.GHOST -> 196.dp
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "pinned_pip_height"
    )
    val cardAlpha by animateFloatAsState(
        targetValue = if (cardMode == PinnedCardMode.GHOST) 0.66f else 0.96f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "pinned_pip_alpha"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        val containerW = with(density) { maxWidth.toPx() }
        val containerH = with(density) { maxHeight.toPx() }
        val cardW = with(density) { targetWidth.toPx() }
        val cardH = with(density) { targetHeight.toPx() }
        val marginPx = with(density) { 12.dp.toPx() }
        val topSafePx = with(density) { 64.dp.toPx() }
        val bottomSafePx = with(density) { 108.dp.toPx() }

        if (offsetX.isNaN()) {
            offsetX = (containerW - cardW - marginPx).coerceAtLeast(marginPx)
        }
        if (offsetY.isNaN()) {
            offsetY = topSafePx
        }

        val clampedX = offsetX.coerceIn(marginPx, (containerW - cardW - marginPx).coerceAtLeast(marginPx))
        val clampedY = offsetY.coerceIn(topSafePx, (containerH - cardH - bottomSafePx).coerceAtLeast(topSafePx))

        if (dockedEdge != DockedEdge.NONE) {
            val isLeft = dockedEdge == DockedEdge.LEFT
            val tabShape = if (isLeft) {
                RoundedCornerShape(topEnd = 18.dp, bottomEnd = 18.dp)
            } else {
                RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp)
            }
            val tabY = clampedY.coerceIn(topSafePx, (containerH - with(density) { 140.dp.toPx() }).coerceAtLeast(topSafePx))
            Surface(
                onClick = {
                    haptics.detent()
                    dockedEdge = DockedEdge.NONE
                    offsetX = if (isLeft) marginPx else (containerW - cardW - marginPx).coerceAtLeast(marginPx)
                },
                shape = tabShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(
                    alpha = visualStyle.surfaceAlpha(0.95f, 0.88f)
                ),
                border = visualStyle.glassSpecularBorder()
                    ?: BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(if (isLeft) Alignment.TopStart else Alignment.TopEnd)
                    .offset { IntOffset(0, tabY.roundToInt()) }
                    .glassGlossSheen(cornerRadius = 18.dp, intensity = 1.0f)
                    .frostedMicroGrain(cornerRadius = 18.dp)
                    .pointerInput(isLeft) {
                        detectDragGestures(
                            onDrag = { change, drag ->
                                change.consume()
                                offsetY = (offsetY + drag.y).coerceIn(topSafePx, containerH - bottomSafePx)
                                val pulledInward = (isLeft && drag.x > 16f) || (!isLeft && drag.x < -16f)
                                if (pulledInward) {
                                    haptics.detent()
                                    dockedEdge = DockedEdge.NONE
                                    offsetX = if (isLeft) marginPx else (containerW - cardW - marginPx).coerceAtLeast(marginPx)
                                }
                            }
                        )
                    }
                    .testTag("pinned_preview_edge_tab")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp)
                ) {
                    if (!isLeft) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Sabitli önizlemeyi aç",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Icon(
                        imageVector = categoryIcon(file.category),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    if (isLeft) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Sabitli önizlemeyi aç",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        } else {
            val edgeTrigger = with(density) { 42.dp.toPx() }
            var isDraggingPip by remember { mutableStateOf(false) }
            var edgeDetentFired by remember { mutableStateOf(false) }

            val leftPull = if (isDraggingPip && offsetX < marginPx) {
                ((marginPx - offsetX) / (edgeTrigger + marginPx)).coerceIn(0f, 1.15f)
            } else 0f
            val rightOverflow = (offsetX + cardW) - (containerW - marginPx)
            val rightPull = if (isDraggingPip && rightOverflow > 0f) {
                (rightOverflow / (edgeTrigger + marginPx)).coerceIn(0f, 1.15f)
            } else 0f
            val edgePull = maxOf(leftPull, rightPull)

            val displayTargetX = if (isDraggingPip) {
                offsetX.coerceIn(-edgeTrigger * 1.15f, (containerW - cardW + edgeTrigger * 1.15f).coerceAtLeast(marginPx))
            } else {
                clampedX
            }
            val animX by animateFloatAsState(
                targetValue = displayTargetX,
                animationSpec = spring(
                    dampingRatio = if (isDraggingPip) Spring.DampingRatioNoBouncy else Spring.DampingRatioLowBouncy,
                    stiffness = if (isDraggingPip) Spring.StiffnessHigh else Spring.StiffnessMedium
                ),
                label = "pinned_pip_x"
            )
            val animY by animateFloatAsState(
                targetValue = clampedY,
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
                label = "pinned_pip_y"
            )
            val gooeyActive = visualStyle.eyecandyEnabled
            val gooeyScaleX by animateFloatAsState(
                targetValue = if (gooeyActive) (1f - edgePull * 0.13f).coerceAtLeast(0.84f) else 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                label = "pip_gooey_sx"
            )
            val gooeyScaleY by animateFloatAsState(
                targetValue = if (gooeyActive) (1f + edgePull * 0.055f).coerceAtMost(1.07f) else 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                label = "pip_gooey_sy"
            )
            val leftCornerDp by animateDpAsState(
                targetValue = if (gooeyActive && leftPull > 0.15f) (22f - leftPull * 12f).coerceIn(8f, 22f).dp else 22.dp,
                animationSpec = spring(stiffness = Spring.StiffnessMedium),
                label = "pip_left_corner"
            )
            val rightCornerDp by animateDpAsState(
                targetValue = if (gooeyActive && rightPull > 0.15f) (22f - rightPull * 12f).coerceIn(8f, 22f).dp else 22.dp,
                animationSpec = spring(stiffness = Spring.StiffnessMedium),
                label = "pip_right_corner"
            )
            val pipShape = RoundedCornerShape(
                topStart = leftCornerDp,
                bottomStart = leftCornerDp,
                topEnd = rightCornerDp,
                bottomEnd = rightCornerDp
            )
            val pipBorder = if (gooeyActive && edgePull > 0.5f) {
                BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = (0.55f + edgePull * 0.35f).coerceAtMost(0.95f)))
            } else {
                visualStyle.glassSpecularBorder()
                    ?: BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
            }

            Surface(
                shape = pipShape,
                color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(
                    alpha = visualStyle.surfaceAlpha(0.97f, 0.90f)
                ),
                border = pipBorder,
                shadowElevation = if (isDraggingPip) 14.dp else 10.dp,
                modifier = Modifier
                    .offset { IntOffset(animX.roundToInt(), animY.roundToInt()) }
                    .glassGlossSheen(cornerRadius = 22.dp, intensity = 1.0f)
                    .frostedMicroGrain(cornerRadius = 22.dp)
                    .width(targetWidth)
                    .height(targetHeight)
                    .graphicsLayer {
                        alpha = cardAlpha * (1f - edgePull * 0.12f).coerceAtLeast(0.82f)
                        scaleX = gooeyScaleX
                        scaleY = gooeyScaleY
                    }
                    .pointerInput(file.documentUri, containerW, containerH, cardW, cardH) {
                        val velocityTracker = VelocityTracker()
                        detectDragGestures(
                            onDragStart = {
                                velocityTracker.resetTracking()
                                isDraggingPip = true
                                edgeDetentFired = false
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                offsetX += dragAmount.x
                                offsetY += dragAmount.y
                                val pastEdge = offsetX < -edgeTrigger || offsetX + cardW > containerW + edgeTrigger
                                if (pastEdge && !edgeDetentFired) {
                                    edgeDetentFired = true
                                    haptics.detent()
                                } else if (!pastEdge) {
                                    edgeDetentFired = false
                                }
                            },
                            onDragCancel = {
                                isDraggingPip = false
                                edgeDetentFired = false
                                offsetX = offsetX.coerceIn(marginPx, (containerW - cardW - marginPx).coerceAtLeast(marginPx))
                                offsetY = offsetY.coerceIn(topSafePx, (containerH - cardH - bottomSafePx).coerceAtLeast(topSafePx))
                            },
                            onDragEnd = {
                                val vel = velocityTracker.calculateVelocity()
                                isDraggingPip = false
                                edgeDetentFired = false
                                val projected = ZarKinematics.projectCoastOffset(
                                    position = Offset(offsetX, offsetY),
                                    velocityPxPerSec = Offset(vel.x, vel.y),
                                    friction = 5.0f,
                                    maxThrowPx = 420f
                                )
                                val flickDockLeft = offsetX < -edgeTrigger ||
                                    (offsetX < marginPx * 2f && vel.x < -1150f)
                                val flickDockRight = offsetX + cardW > containerW + edgeTrigger ||
                                    (offsetX + cardW > containerW - marginPx * 2f && vel.x > 1150f)
                                when {
                                    flickDockLeft -> {
                                        haptics.stage2Lock()
                                        dockedEdge = DockedEdge.LEFT
                                    }
                                    flickDockRight -> {
                                        haptics.stage2Lock()
                                        dockedEdge = DockedEdge.RIGHT
                                    }
                                    else -> {
                                        offsetX = projected.x.coerceIn(marginPx, (containerW - cardW - marginPx).coerceAtLeast(marginPx))
                                        offsetY = projected.y.coerceIn(topSafePx, (containerH - cardH - bottomSafePx).coerceAtLeast(topSafePx))
                                    }
                                }
                            }
                        )
                    }
                    .testTag("pinned_preview_pip_card")
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Compact Glass Drag Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f))
                            .pointerInput(file.documentUri) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        haptics.tick()
                                        cardMode = when (cardMode) {
                                            PinnedCardMode.COMPACT -> PinnedCardMode.READING
                                            PinnedCardMode.READING -> PinnedCardMode.GHOST
                                            PinnedCardMode.GHOST -> PinnedCardMode.COMPACT
                                        }
                                    }
                                )
                            }
                            .padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = file.name,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.8f),
                            modifier = Modifier.padding(horizontal = 4.dp)
                        ) {
                            Text(
                                text = when (cardMode) {
                                    PinnedCardMode.COMPACT -> "1×"
                                    PinnedCardMode.READING -> "2×"
                                    PinnedCardMode.GHOST -> "◐"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                        IconButton(
                            onClick = onExpand,
                            modifier = Modifier.testTag("pinned_pip_expand_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.OpenInFull,
                                contentDescription = "Tam ekran aç",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(
                            onClick = onUnpin,
                            modifier = Modifier.testTag("pinned_pip_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Sabitlemeyi kaldır",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }

                    // Miniature Content Body (double-tap also cycles mode)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .pointerInput(file.documentUri) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        haptics.tick()
                                        cardMode = when (cardMode) {
                                            PinnedCardMode.COMPACT -> PinnedCardMode.READING
                                            PinnedCardMode.READING -> PinnedCardMode.GHOST
                                            PinnedCardMode.GHOST -> PinnedCardMode.COMPACT
                                        }
                                    }
                                )
                            }
                    ) {
                        PinnedPreviewBody(
                            file = file,
                            content = content,
                            hapticEnabled = hapticEnabled,
                            onSelectPdfPage = onSelectPdfPage
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun PinnedPreviewBody(
    file: SafFileItem,
    content: FilePreviewContent,
    hapticEnabled: Boolean = true,
    onSelectPdfPage: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val zarHaptics = rememberZarHaptics(hapticEnabled)
    when (content) {
        is FilePreviewContent.ImageContent -> {
            val dataModel: Any = remember(file.documentUri, file.localPath) {
                file.localPath?.let { File(it) }?.takeIf { it.exists() } ?: file.documentUri
            }
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(dataModel)
                    .crossfade(true)
                    .build(),
                contentDescription = file.name,
                contentScale = ContentScale.Fit,
                modifier = modifier
                    .fillMaxSize()
                    .background(Color(0xFF101216))
            )
        }
        is FilePreviewContent.PdfContent -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(Color(0xFFF3F4F6))
            ) {
                Image(
                    bitmap = content.pageBitmap,
                    contentDescription = "PDF sayfa ${content.currentPage + 1}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
                if (content.pageCount > 1) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.90f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    if (content.currentPage > 0) {
                                        zarHaptics.tick()
                                        onSelectPdfPage(content.currentPage - 1)
                                    }
                                },
                                enabled = content.currentPage > 0
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = "Önceki sayfa",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = "${content.currentPage + 1}/${content.pageCount}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold
                            )
                            IconButton(
                                onClick = {
                                    if (content.currentPage < content.pageCount - 1) {
                                        zarHaptics.tick()
                                        onSelectPdfPage(content.currentPage + 1)
                                    }
                                },
                                enabled = content.currentPage < content.pageCount - 1
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Sonraki sayfa",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
        is FilePreviewContent.TextCodeContent -> {
            val scrollState = rememberScrollState()
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(10.dp)
            ) {
                Text(
                    text = content.text.take(4000),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        is FilePreviewContent.AudioContent -> {
            Row(
                modifier = modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (content.albumArt != null) {
                    Image(
                        bitmap = content.albumArt,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(56.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.AudioFile, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = content.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (content.artist.isNotBlank()) {
                        Text(
                            text = content.artist,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        is FilePreviewContent.BinaryContent -> {
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "SHA-256: ${content.sha256Short}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                content.hexRows.take(5).forEach { (hex, ascii) ->
                    Text(
                        text = "$hex  $ascii",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 9.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        is FilePreviewContent.VideoContent -> {
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .background(Color(0xFF101216))
                    .padding(12.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.Movie,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.88f),
                    modifier = Modifier.size(28.dp)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = buildString {
                        if (content.resolution.isNotBlank()) {
                            append(content.resolution)
                        }
                        if (content.durationMs > 0L) {
                            if (isNotEmpty()) append(" · ")
                            append(formatDuration(content.durationMs))
                        }
                    }.ifBlank { file.formattedSize },
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.82f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        is FilePreviewContent.ArchiveContent -> {
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "${content.totalEntries} öğe · ${file.formattedSize}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                content.entries.take(4).forEach { entry ->
                    Text(
                        text = entry.name,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 9.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        else -> {
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = categoryIcon(file.category),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = file.name,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun categoryIcon(category: FileCategory) = when (category) {
    FileCategory.IMAGE -> Icons.Default.Image
    FileCategory.PDF -> Icons.Default.PictureAsPdf
    FileCategory.VIDEO -> Icons.Default.Movie
    FileCategory.AUDIO -> Icons.Default.AudioFile
    FileCategory.ARCHIVE -> Icons.Default.FolderZip
    else -> Icons.Default.Description
}
