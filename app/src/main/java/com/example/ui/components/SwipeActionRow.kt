package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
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
 * Two-Stage Progressive Bidirectional Swipe-to-Action wrapper for result rows:
 * - Short drag (~70dp) arms Stage-1 primary action with a crisp detent tick.
 * - Deeper pull (~136dp) locks Stage-2 secondary action (if provided) with a deeper mechanical lock,
 *   color morph, and icon swap — giving up to 4 thumb actions per row with zero visual clutter!
 */
@Composable
fun SwipeActionRow(
    enabled: Boolean,
    hapticEnabled: Boolean,
    startAction: SwipeRowAction? = null,
    startSecondaryAction: SwipeRowAction? = null,
    endAction: SwipeRowAction? = null,
    endSecondaryAction: SwipeRowAction? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    if (!enabled || (startAction == null && endAction == null)) {
        Box(modifier = modifier.fillMaxWidth()) { content() }
        return
    }

    val density = LocalDensity.current
    val stage1Px = remember(density) { with(density) { 68.dp.toPx() } }
    val stage2Px = remember(density) { with(density) { 136.dp.toPx() } }
    val maxDragPx = remember(density) { with(density) { 176.dp.toPx() } }
    val offsetX = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptics = rememberZarHaptics(hapticEnabled)
    // -2 = endSecondary, -1 = endPrimary, 0 = none, +1 = startPrimary, +2 = startSecondary
    var armedStage by remember { mutableIntStateOf(0) }

    val latestStart by rememberUpdatedState(startAction)
    val latestStartSecondary by rememberUpdatedState(startSecondaryAction)
    val latestEnd by rememberUpdatedState(endAction)
    val latestEndSecondary by rememberUpdatedState(endSecondaryAction)

    val currentOffset = offsetX.value
    val isStage2Right = currentOffset >= stage2Px && startSecondaryAction != null
    val isStage2Left = currentOffset <= -stage2Px && endSecondaryAction != null
    val activeAction = when {
        isStage2Right -> startSecondaryAction
        currentOffset > 4f -> startAction
        isStage2Left -> endSecondaryAction
        currentOffset < -4f -> endAction
        else -> null
    }
    val progress = (abs(currentOffset) / stage1Px).coerceIn(0f, 1.15f)
    val isArmed = abs(currentOffset) >= stage1Px
    val isStage2 = isStage2Right || isStage2Left
    val armedIconPop by animateFloatAsState(
        targetValue = when {
            isStage2 -> 1.24f
            isArmed -> 1.14f
            else -> 0.94f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "swipe_armed_pop"
    )

    val animatedBgColor by animateColorAsState(
        targetValue = activeAction?.containerColor ?: Color.Transparent,
        animationSpec = tween(140),
        label = "swipe_stage_bg"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
    ) {
        if (activeAction != null) {
            val isStart = currentOffset > 0f
            val bgAlpha = (0.24f + progress * 0.76f).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(animatedBgColor.copy(alpha = bgAlpha))
                    .padding(horizontal = 18.dp),
                contentAlignment = if (isStart) Alignment.CenterStart else Alignment.CenterEnd
            ) {
                AnimatedContent(
                    targetState = activeAction,
                    transitionSpec = {
                        (fadeIn(tween(110)) + scaleIn(initialScale = 0.86f)) togetherWith
                            (fadeOut(tween(80)) + scaleOut(targetScale = 0.88f))
                    },
                    label = "swipe_stage_action"
                ) { action ->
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
                                imageVector = action.icon,
                                contentDescription = action.label,
                                tint = action.contentColor,
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = action.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isArmed) FontWeight.Bold else FontWeight.Medium,
                                color = action.contentColor
                            )
                        } else {
                            Text(
                                text = action.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isArmed) FontWeight.Bold else FontWeight.Medium,
                                color = action.contentColor
                            )
                            Icon(
                                imageVector = action.icon,
                                contentDescription = action.label,
                                tint = action.contentColor,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = offsetX.value }
                .pointerInput(enabled, startAction != null, startSecondaryAction != null, endAction != null, endSecondaryAction != null) {
                    val velocityTracker = VelocityTracker()
                    var rawDragPx = 0f
                    detectHorizontalDragGestures(
                        onDragStart = {
                            armedStage = 0
                            rawDragPx = offsetX.value
                            velocityTracker.resetTracking()
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            rawDragPx += dragAmount
                            val minLimit = when {
                                latestEndSecondary != null -> -maxDragPx
                                latestEnd != null -> -stage2Px * 0.92f
                                else -> 0f
                            }
                            val maxLimit = when {
                                latestStartSecondary != null -> maxDragPx
                                latestStart != null -> stage2Px * 0.92f
                                else -> 0f
                            }
                            val damped = ZarKinematics.rubberBandRange(
                                rawValue = rawDragPx,
                                minLimit = minLimit,
                                maxLimit = maxLimit,
                                overshootPx = 38f
                            )
                            val nextStage = when {
                                damped >= stage2Px && latestStartSecondary != null -> 2
                                damped >= stage1Px && latestStart != null -> 1
                                damped <= -stage2Px && latestEndSecondary != null -> -2
                                damped <= -stage1Px && latestEnd != null -> -1
                                else -> 0
                            }
                            if (nextStage != armedStage) {
                                when (abs(nextStage)) {
                                    2 -> haptics.stage2Lock()
                                    1 -> haptics.detent()
                                }
                            }
                            armedStage = nextStage
                            scope.launch { offsetX.snapTo(damped) }
                        },
                        onDragEnd = {
                            val vx = velocityTracker.calculateVelocity().x.coerceIn(-2400f, 2400f)
                            val stage = armedStage
                            armedStage = 0
                            when (stage) {
                                2 -> {
                                    haptics.confirm()
                                    latestStartSecondary?.onTrigger?.invoke()
                                }
                                1 -> {
                                    haptics.confirm()
                                    latestStart?.onTrigger?.invoke()
                                }
                                -2 -> {
                                    haptics.confirm()
                                    latestEndSecondary?.onTrigger?.invoke()
                                }
                                -1 -> {
                                    haptics.confirm()
                                    latestEnd?.onTrigger?.invoke()
                                }
                            }
                            scope.launch {
                                offsetX.animateTo(
                                    targetValue = 0f,
                                    initialVelocity = vx * 0.35f,
                                    animationSpec = ZarKinematics.weightedReturn()
                                )
                            }
                        },
                        onDragCancel = {
                            armedStage = 0
                            scope.launch {
                                offsetX.animateTo(
                                    targetValue = 0f,
                                    animationSpec = ZarKinematics.weightedReturn()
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
