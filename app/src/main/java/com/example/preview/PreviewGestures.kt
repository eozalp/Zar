package com.example.preview

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import com.example.ui.components.ZarKinematics
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Pure, unit-testable viewport transform math for Image & PDF previews.
 */
object PreviewTransformMath {

    fun clampPanOffset(
        offset: Offset,
        scale: Float,
        containerWidth: Float,
        containerHeight: Float
    ): Offset {
        if (scale <= 1.02f || containerWidth <= 0f || containerHeight <= 0f) return Offset.Zero
        val maxPanX = (containerWidth * (scale - 1f) * 0.52f).coerceAtLeast(0f)
        val maxPanY = (containerHeight * (scale - 1f) * 0.52f).coerceAtLeast(0f)
        return Offset(
            x = offset.x.coerceIn(-maxPanX, maxPanX),
            y = offset.y.coerceIn(-maxPanY, maxPanY)
        )
    }

    /**
     * Computes target (scale, panOffset) for a double-tap at [tapOffset] so zooming focuses
     * right where the user tapped, or resets cleanly to 1.0x when already zoomed.
     */
    fun doubleTapZoomTarget(
        tapOffset: Offset,
        containerWidth: Float,
        containerHeight: Float,
        currentScale: Float,
        targetZoom: Float = 2.5f
    ): Pair<Float, Offset> {
        if (currentScale > 1.15f) {
            return 1f to Offset.Zero
        }
        val cx = containerWidth * 0.5f
        val cy = containerHeight * 0.5f
        val rawPan = Offset(
            x = (cx - tapOffset.x) * (targetZoom - 1f),
            y = (cy - tapOffset.y) * (targetZoom - 1f)
        )
        return targetZoom to clampPanOffset(rawPan, targetZoom, containerWidth, containerHeight)
    }

    fun applyElasticEdgeDamping(
        rawX: Float,
        hasPrev: Boolean,
        hasNext: Boolean,
        maxDragPx: Float = 220f
    ): Float {
        val damped = when {
            rawX > 0f && !hasPrev -> rawX * 0.22f
            rawX < 0f && !hasNext -> rawX * 0.22f
            else -> rawX
        }
        return damped.coerceIn(-maxDragPx, maxDragPx)
    }
}

private enum class DragAxisLock { NONE, HORIZONTAL, VERTICAL }

/**
 * Unified, conflict-free gesture pipeline for Zoomable Image & PDF viewports:
 * - 2+ fingers: Pinch zoom (1x..5x) + smooth centroid pan (never triggers swipe/dismiss)
 * - 1 finger while zoomed: Clamped pan without accidentally switching siblings
 * - 1 finger while unzoomed: Cleanly axis-locked horizontal sibling/page swipe OR downward pull-to-dismiss
 * - Double-tap & hold-drag vertically: One-thumb continuous zoom (1x..4.5x)
 */
fun Modifier.previewViewportGestures(
    key: Any?,
    getScale: () -> Float,
    getOffset: () -> Offset,
    onTransform: (newScale: Float, newOffset: Offset) -> Unit,
    hasPrev: Boolean,
    hasNext: Boolean,
    allowPullDismiss: Boolean,
    swipeThresholdPx: Float,
    dismissThresholdPx: Float,
    maxScale: Float = 5f,
    onPanFling: (velocityPxPerSec: Offset) -> Unit = {},
    onHorizontalDragChanged: (Float) -> Unit = {},
    onPullDismissChanged: (Float) -> Unit = {},
    onSwipeDetent: () -> Unit = {},
    onSwipePrev: () -> Unit = {},
    onSwipeNext: () -> Unit = {},
    onPullDismiss: () -> Unit = {}
): Modifier = this.pointerInput(key, hasPrev, hasNext, allowPullDismiss) {
    var lastTapUpTimeMs = 0L
    var lastTapPos = Offset.Zero
    val touchSlop = viewConfiguration.touchSlop
    val velocityTracker = VelocityTracker()

    awaitEachGesture {
        val firstDown = awaitFirstDown(requireUnconsumed = false)
        velocityTracker.resetTracking()
        velocityTracker.addPosition(firstDown.uptimeMillis, firstDown.position)
        val downTime = System.currentTimeMillis()
        val isQuickSecondTouch = (downTime - lastTapUpTimeMs) in 30L..320L &&
            hypot(firstDown.position.x - lastTapPos.x, firstDown.position.y - lastTapPos.y) < touchSlop * 5f

        var axisLock = DragAxisLock.NONE
        var accumX = 0f
        var accumY = 0f
        var detentFired = false
        var multiTouchOccurred = false
        var oneThumbZoomActive = false
        var zoomedPanOccurred = false
        var totalMoved = 0f
        var lastSinglePos = firstDown.position

        while (true) {
            val event = awaitPointerEvent()
            val pressed = event.changes.filter { it.pressed }
            if (pressed.isEmpty()) break

            if (pressed.size >= 2) {
                // Multi-touch pinch zoom + pan: reset any unzoomed swipe/dismiss state
                if (!multiTouchOccurred) {
                    multiTouchOccurred = true
                    if (accumX != 0f) onHorizontalDragChanged(0f)
                    if (accumY != 0f) onPullDismissChanged(0f)
                    accumX = 0f
                    accumY = 0f
                    axisLock = DragAxisLock.NONE
                }
                val zoom = event.calculateZoom()
                val pan = event.calculatePan()
                if (zoom != 1f || pan != Offset.Zero) {
                    val curScale = getScale()
                    val newScale = (curScale * zoom).coerceIn(1f, maxScale)
                    val newOffset = PreviewTransformMath.clampPanOffset(
                        offset = getOffset() + pan,
                        scale = newScale,
                        containerWidth = size.width.toFloat(),
                        containerHeight = size.height.toFloat()
                    )
                    onTransform(newScale, newOffset)
                    pressed.forEach { if (it.positionChanged()) it.consume() }
                }
                continue
            }

            if (multiTouchOccurred) {
                // Remaining single finger lifted after pinch: don't trigger accidental swipe
                pressed.forEach { if (it.positionChanged()) it.consume() }
                continue
            }

            val change = pressed.first()
            velocityTracker.addPosition(change.uptimeMillis, change.position)
            val delta = change.position - lastSinglePos
            lastSinglePos = change.position
            totalMoved += hypot(delta.x, delta.y)

            // One-Thumb Zoom: double-tap & hold then drag up/down
            if (isQuickSecondTouch && (oneThumbZoomActive || abs(delta.y) > touchSlop * 0.5f && abs(delta.y) > abs(delta.x))) {
                oneThumbZoomActive = true
                change.consume()
                val nextScale = (getScale() + delta.y * 0.011f).coerceIn(1f, maxScale.coerceAtMost(4.5f))
                val nextOffset = PreviewTransformMath.clampPanOffset(
                    offset = getOffset(),
                    scale = nextScale,
                    containerWidth = size.width.toFloat(),
                    containerHeight = size.height.toFloat()
                )
                onTransform(nextScale, nextOffset)
                continue
            }

            val curScale = getScale()
            if (curScale > 1.02f) {
                // Zoomed 1-finger pan
                if (totalMoved > touchSlop * 0.5f) {
                    zoomedPanOccurred = true
                    change.consume()
                    val nextOffset = PreviewTransformMath.clampPanOffset(
                        offset = getOffset() + delta,
                        scale = curScale,
                        containerWidth = size.width.toFloat(),
                        containerHeight = size.height.toFloat()
                    )
                    onTransform(curScale, nextOffset)
                }
            } else {
                // Unzoomed 1-finger drag: lock strictly to horizontal or downward vertical axis
                accumX += delta.x
                accumY += delta.y

                if (axisLock == DragAxisLock.NONE && totalMoved > touchSlop) {
                    axisLock = when {
                        abs(accumX) >= abs(accumY) * 1.15f -> DragAxisLock.HORIZONTAL
                        allowPullDismiss && accumY > 0f -> DragAxisLock.VERTICAL
                        else -> DragAxisLock.HORIZONTAL
                    }
                }

                when (axisLock) {
                    DragAxisLock.HORIZONTAL -> {
                        change.consume()
                        val damped = PreviewTransformMath.applyElasticEdgeDamping(accumX, hasPrev, hasNext)
                        onHorizontalDragChanged(damped)
                        val crossed = (accumX > swipeThresholdPx && hasPrev) ||
                            (accumX < -swipeThresholdPx && hasNext)
                        if (crossed && !detentFired) {
                            detentFired = true
                            onSwipeDetent()
                        } else if (!crossed) {
                            detentFired = false
                        }
                    }
                    DragAxisLock.VERTICAL -> {
                        if (allowPullDismiss) {
                            change.consume()
                            val clampedY = accumY.coerceAtLeast(0f)
                            onPullDismissChanged(clampedY)
                            if (clampedY > dismissThresholdPx && !detentFired) {
                                detentFired = true
                                onSwipeDetent()
                            } else if (clampedY <= dismissThresholdPx) {
                                detentFired = false
                            }
                        }
                    }
                    DragAxisLock.NONE -> Unit
                }
            }
        }

        // Gesture ended: resolve velocity-aware swipe / dismiss / zoomed pan momentum / tap timing
        val releaseVelocity = velocityTracker.calculateVelocity()
        if (oneThumbZoomActive || multiTouchOccurred) {
            lastTapUpTimeMs = 0L
        } else if (zoomedPanOccurred && getScale() > 1.02f) {
            onPanFling(Offset(releaseVelocity.x, releaseVelocity.y))
            lastTapUpTimeMs = 0L
        } else if (axisLock == DragAxisLock.HORIZONTAL && getScale() <= 1.02f) {
            val triggerNext = hasNext && ZarKinematics.shouldTriggerDirectionalFlick(
                displacementPx = accumX,
                velocityPxPerSec = releaseVelocity.x,
                direction = -1,
                distanceThresholdPx = swipeThresholdPx,
                velocityThresholdPxPerSec = 720f
            )
            val triggerPrev = hasPrev && ZarKinematics.shouldTriggerDirectionalFlick(
                displacementPx = accumX,
                velocityPxPerSec = releaseVelocity.x,
                direction = +1,
                distanceThresholdPx = swipeThresholdPx,
                velocityThresholdPxPerSec = 720f
            )
            when {
                triggerNext -> onSwipeNext()
                triggerPrev -> onSwipePrev()
            }
            onHorizontalDragChanged(0f)
            lastTapUpTimeMs = 0L
        } else if (axisLock == DragAxisLock.VERTICAL && allowPullDismiss && getScale() <= 1.02f) {
            val triggerDismiss = ZarKinematics.shouldTriggerDirectionalFlick(
                displacementPx = accumY,
                velocityPxPerSec = releaseVelocity.y,
                direction = +1,
                distanceThresholdPx = dismissThresholdPx,
                velocityThresholdPxPerSec = 920f
            )
            if (triggerDismiss) {
                onPullDismiss()
            }
            onPullDismissChanged(0f)
            lastTapUpTimeMs = 0L
        } else if (totalMoved < touchSlop) {
            lastTapUpTimeMs = System.currentTimeMillis()
            lastTapPos = firstDown.position
        }
    }
}

/**
 * Multi-touch-ONLY pinch zoom modifier (e.g. for Text/Code font scaling) that NEVER
 * consumes or interferes with 1-finger vertical or horizontal scrolling.
 */
fun Modifier.pinchOnlyZoom(
    onZoom: (zoomFactor: Float) -> Unit
): Modifier = this.pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        while (true) {
            val event = awaitPointerEvent()
            val pressed = event.changes.filter { it.pressed }
            if (pressed.isEmpty()) break
            if (pressed.size >= 2) {
                val zoom = event.calculateZoom()
                if (zoom != 1f) {
                    onZoom(zoom)
                    pressed.forEach { if (it.positionChanged()) it.consume() }
                }
            }
        }
    }
}
