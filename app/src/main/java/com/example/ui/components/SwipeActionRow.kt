package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@Immutable
data class SwipeRowAction(
    val label: String,
    val icon: ImageVector,
    val containerColor: Color,
    val contentColor: Color,
    val onTrigger: () -> Unit
)

/**
 * Tactile bidirectional swipe-to-action wrapper for result rows:
 * - Dragging right reveals [startAction], dragging left reveals [endAction].
 * - Fires a semantic haptic detent the instant the thumb crosses the activation threshold,
 *   scales the icon smoothly, and springs cleanly back on release.
 */
@Composable
fun SwipeActionRow(
    enabled: Boolean,
    hapticEnabled: Boolean,
    startAction: SwipeRowAction? = null,
    endAction: SwipeRowAction? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    if (!enabled || (startAction == null && endAction == null)) {
        Box(modifier = modifier.fillMaxWidth()) { content() }
        return
    }

    val density = LocalDensity.current
    val thresholdPx = remember(density) { with(density) { 72.dp.toPx() } }
    val maxDragPx = remember(density) { with(density) { 124.dp.toPx() } }
    val offsetX = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptics = rememberZarHaptics(hapticEnabled)
    var armedDirection by remember { mutableStateOf(0) } // -1 = endAction, +1 = startAction, 0 = none

    val latestStart by rememberUpdatedState(startAction)
    val latestEnd by rememberUpdatedState(endAction)

    val currentOffset = offsetX.value
    val activeAction = when {
        currentOffset > 4f -> startAction
        currentOffset < -4f -> endAction
        else -> null
    }
    val progress = (abs(currentOffset) / thresholdPx).coerceIn(0f, 1.15f)
    val isArmed = abs(currentOffset) >= thresholdPx
    val armedIconPop by animateFloatAsState(
        targetValue = if (isArmed) 1.18f else 0.94f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "swipe_armed_pop"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
    ) {
        if (activeAction != null) {
            val isStart = currentOffset > 0f
            val bgAlpha = (0.22f + progress * 0.78f).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(activeAction.containerColor.copy(alpha = bgAlpha))
                    .padding(horizontal = 18.dp),
                contentAlignment = if (isStart) Alignment.CenterStart else Alignment.CenterEnd
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.graphicsLayer {
                        val s = (0.86f + progress.coerceAtMost(1f) * 0.14f) * armedIconPop
                        scaleX = s
                        scaleY = s
                        alpha = (progress * 1.25f).coerceIn(0f, 1f)
                    }
                ) {
                    if (isStart) {
                        Icon(
                            imageVector = activeAction.icon,
                            contentDescription = activeAction.label,
                            tint = activeAction.contentColor,
                            modifier = Modifier.size(19.dp)
                        )
                        Text(
                            text = activeAction.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isArmed) FontWeight.Bold else FontWeight.Medium,
                            color = activeAction.contentColor
                        )
                    } else {
                        Text(
                            text = activeAction.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isArmed) FontWeight.Bold else FontWeight.Medium,
                            color = activeAction.contentColor
                        )
                        Icon(
                            imageVector = activeAction.icon,
                            contentDescription = activeAction.label,
                            tint = activeAction.contentColor,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .pointerInput(enabled, startAction != null, endAction != null) {
                    detectHorizontalDragGestures(
                        onDragStart = { armedDirection = 0 },
                        onHorizontalDrag = { _, dragAmount ->
                            val rawNext = offsetX.value + dragAmount
                            val minAllowed = if (latestEnd != null) -maxDragPx else 0f
                            val maxAllowed = if (latestStart != null) maxDragPx else 0f
                            // Subtle rubber-band resistance beyond threshold
                            val clamped = rawNext.coerceIn(minAllowed, maxAllowed)
                            val nextArmed = when {
                                clamped >= thresholdPx && latestStart != null -> 1
                                clamped <= -thresholdPx && latestEnd != null -> -1
                                else -> 0
                            }
                            if (nextArmed != armedDirection && nextArmed != 0) {
                                haptics.detent()
                            }
                            armedDirection = nextArmed
                            scope.launch { offsetX.snapTo(clamped) }
                        },
                        onDragEnd = {
                            val dir = armedDirection
                            armedDirection = 0
                            if (dir == 1) {
                                haptics.confirm()
                                latestStart?.onTrigger?.invoke()
                            } else if (dir == -1) {
                                haptics.confirm()
                                latestEnd?.onTrigger?.invoke()
                            }
                            scope.launch {
                                offsetX.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    )
                                )
                            }
                        },
                        onDragCancel = {
                            armedDirection = 0
                            scope.launch {
                                offsetX.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(stiffness = Spring.StiffnessMedium)
                                )
                            }
                        }
                    )
                }
        ) {
            content()
        }
    }
}
