package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZarVisualStyle
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * Braun / Dieter Rams signature International Signal Orange.
 * Used sparingly as the sole analog instrument accent (tuning needles, active switch tracks, status LEDs).
 */
@Composable
fun braunSignalOrange(): Color {
    val isDark = LocalZarVisualStyle.current.isDark
    return if (isDark) Color(0xFFFF6B2B) else Color(0xFFFF4F00)
}

/**
 * Static analog jewel status LED (Braun / Hi-Fi amplifier indicator).
 * Zero infinite animations — purely declarative vector Canvas with recessed bezel + specular glint.
 */
@Composable
fun BraunIndicatorLed(
    isOn: Boolean,
    modifier: Modifier = Modifier,
    activeColor: Color = braunSignalOrange(),
    size: Dp = 7.dp
) {
    val isDark = LocalZarVisualStyle.current.isDark
    val offCore = if (isDark) Color(0xFF474A52) else Color(0xFFB5B9C2)
    val bezel = if (isDark) Color.Black.copy(alpha = 0.55f) else Color.Black.copy(alpha = 0.22f)

    Canvas(modifier = modifier.size(size)) {
        val r = this.size.minDimension / 2f
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        if (isOn) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(activeColor.copy(alpha = 0.42f), Color.Transparent),
                    center = center,
                    radius = r * 2.0f
                ),
                radius = r * 2.0f,
                center = center
            )
        }
        drawCircle(color = bezel, radius = r, center = center)
        drawCircle(
            color = if (isOn) activeColor else offCore,
            radius = r * 0.78f,
            center = center
        )
        // Tiny top-left specular glass reflection
        drawCircle(
            color = Color.White.copy(alpha = if (isOn) 0.72f else 0.30f),
            radius = r * 0.26f,
            center = Offset(center.x - r * 0.24f, center.y - r * 0.24f)
        )
    }
}

/**
 * Braun / Sony ICF-inspired Thumb-Never-Lifts Knurled Radio Tuner Wheel.
 *
 * Lives cleanly inside the bottom rail of CommandCapsuleBar whenever 2+ results exist:
 * - Drag right/left to roll the perspective-curved knurled drum and tune through results without
 *   lifting your thumb or hiding the keyboard.
 * - Hold thumb inside the outer 18% left/right zones for smooth Edge Auto-Cruise (press-scoped only).
 * - Tap left/right half to step -1/+1; double-tap to launch the tuned item.
 * - 0% idle battery/GPU cost: pure Canvas geometry, zero idle animation loops.
 */
@Composable
fun RadioTunerScrollWheel(
    selectedIndex: Int,
    totalCount: Int,
    hapticEnabled: Boolean,
    onStepSelection: (Int) -> Unit,
    onExecuteSelected: (() -> Unit)? = null,
    onScrubbingChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (totalCount < 2) return

    val visualStyle = LocalZarVisualStyle.current
    val zarHaptics = rememberZarHaptics(hapticEnabled)
    val density = LocalDensity.current
    val signalOrange = braunSignalOrange()

    val latestSelected by rememberUpdatedState(selectedIndex.coerceIn(0, totalCount - 1))
    val latestTotal by rememberUpdatedState(totalCount)
    val latestOnStep by rememberUpdatedState(onStepSelection)
    val latestOnExecute by rememberUpdatedState(onExecuteSelected)
    val latestOnScrubbingChanged by rememberUpdatedState(onScrubbingChanged)

    val scope = rememberCoroutineScope()
    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    var isDragging by remember { mutableStateOf(false) }
    var isCoasting by remember { mutableStateOf(false) }
    val drumPhase = remember { Animatable(0f) }
    var carryPx by remember { mutableFloatStateOf(0f) }
    var autoCruiseDir by remember { mutableIntStateOf(0) }
    var coastJob by remember { mutableStateOf<Job?>(null) }

    val isScrubActive = isDragging || isCoasting
    LaunchedEffect(isScrubActive) {
        latestOnScrubbingChanged(isScrubActive)
    }
    DisposableEffect(Unit) {
        onDispose {
            coastJob?.cancel()
            latestOnScrubbingChanged(false)
        }
    }

    val stepPx = remember(density) { with(density) { 20.dp.toPx() } }

    // Press-scoped Edge Auto-Cruise: runs strictly while thumb holds inside outer 16% zones.
    LaunchedEffect(isDragging, autoCruiseDir) {
        if (!isDragging || autoCruiseDir == 0) return@LaunchedEffect
        delay(220L)
        while (isDragging && autoCruiseDir != 0) {
            val cur = latestSelected
            val maxIdx = (latestTotal - 1).coerceAtLeast(0)
            val canStep = (autoCruiseDir > 0 && cur < maxIdx) || (autoCruiseDir < 0 && cur > 0)
            if (canStep) {
                drumPhase.snapTo(drumPhase.value + autoCruiseDir * stepPx * 0.72f)
                latestOnStep(autoCruiseDir)
                zarHaptics.tick()
            } else {
                break
            }
            delay(145L)
        }
    }

    val clampedIdx = selectedIndex.coerceIn(0, totalCount - 1)
    val canStepPrev = clampedIdx > 0
    val canStepNext = clampedIdx < totalCount - 1

    val housingBg = if (visualStyle.isDark) {
        MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.72f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.74f)
    }
    val housingBorder = if (isDragging) {
        signalOrange.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (visualStyle.isDark) 0.42f else 0.52f)
    }
    val ridgeBaseColor = if (visualStyle.isDark) Color.White else MaterialTheme.colorScheme.onSurface
    val shadowEdgeColor = if (visualStyle.isDark) Color.Black.copy(alpha = 0.48f) else Color.Black.copy(alpha = 0.14f)
    val counterColor = if (isDragging) signalOrange else MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .padding(horizontal = 16.dp)
            .semantics {
                contentDescription = "Radyo ayar tekeri, sonuç ${clampedIdx + 1} / $totalCount"
            }
            .testTag("radio_tuner_wheel"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Left subtle edge-cruise / boundary cue
        Text(
            text = "‹",
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = when {
                autoCruiseDir < 0 && canStepPrev -> signalOrange
                canStepPrev -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f)
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            }
        )

        // Perspective-curved machined knurled radio drum
        Box(
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(totalCount, hapticEnabled) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (latestOnExecute != null) {
                                zarHaptics.confirm()
                                latestOnExecute?.invoke()
                            }
                        },
                        onTap = { offset ->
                            coastJob?.cancel()
                            isCoasting = false
                            val delta = if (offset.x >= trackWidthPx * 0.5f) 1 else -1
                            val cur = latestSelected
                            val next = (cur + delta).coerceIn(0, (latestTotal - 1).coerceAtLeast(0))
                            if (next != cur) {
                                scope.launch {
                                    drumPhase.animateTo(
                                        targetValue = drumPhase.value + delta * stepPx,
                                        animationSpec = ZarKinematics.tactileDetent()
                                    )
                                }
                                latestOnStep(delta)
                                zarHaptics.tick()
                            }
                        }
                    )
                }
                .pointerInput(totalCount, hapticEnabled) {
                    val velocityTracker = VelocityTracker()
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            coastJob?.cancel()
                            isCoasting = false
                            velocityTracker.resetTracking()
                            isDragging = true
                            carryPx = 0f
                            val frac = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                            autoCruiseDir = when {
                                frac >= 0.84f -> 1
                                frac <= 0.16f -> -1
                                else -> 0
                            }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            scope.launch { drumPhase.snapTo(drumPhase.value + dragAmount) }
                            carryPx += dragAmount

                            val frac = (change.position.x / trackWidthPx).coerceIn(0f, 1f)
                            autoCruiseDir = when {
                                frac >= 0.84f -> 1
                                frac <= 0.16f -> -1
                                else -> 0
                            }

                            val steps = (carryPx / stepPx).toInt()
                            if (steps != 0) {
                                carryPx -= steps * stepPx
                                val cur = latestSelected
                                val next = (cur + steps).coerceIn(0, (latestTotal - 1).coerceAtLeast(0))
                                if (next != cur) {
                                    latestOnStep(next - cur)
                                    zarHaptics.tick()
                                }
                            }
                        },
                        onDragEnd = {
                            val vx = velocityTracker.calculateVelocity().x
                            isDragging = false
                            autoCruiseDir = 0
                            val coastDist = ZarKinematics.computeFlywheelCoastDistancePx(vx)
                            if (abs(coastDist) >= stepPx * 0.65f) {
                                coastJob?.cancel()
                                coastJob = scope.launch {
                                    isCoasting = true
                                    var prevPhase = drumPhase.value
                                    var coastCarry = carryPx
                                    carryPx = 0f
                                    try {
                                        drumPhase.animateDecay(
                                            initialVelocity = vx.coerceIn(-2200f, 2200f),
                                            animationSpec = exponentialDecay(frictionMultiplier = 2.8f)
                                        ) {
                                            val delta = value - prevPhase
                                            prevPhase = value
                                            coastCarry += delta
                                            val steps = (coastCarry / stepPx).toInt()
                                            if (steps != 0) {
                                                coastCarry -= steps * stepPx
                                                val cur = latestSelected
                                                val maxIdx = (latestTotal - 1).coerceAtLeast(0)
                                                val next = (cur + steps).coerceIn(0, maxIdx)
                                                if (next != cur) {
                                                    latestOnStep(next - cur)
                                                    zarHaptics.tick()
                                                } else {
                                                    // Hit list boundary: arrest flywheel with clean mechanical stop
                                                    coastJob?.cancel()
                                                }
                                            }
                                        }
                                    } finally {
                                        isCoasting = false
                                    }
                                }
                            } else {
                                carryPx = 0f
                            }
                        },
                        onDragCancel = {
                            isDragging = false
                            carryPx = 0f
                            autoCruiseDir = 0
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
            ) {
                val w = size.width
                val h = size.height
                val corner = CornerRadius(h / 2f, h / 2f)

                // Recessed drum housing
                drawRoundRect(
                    color = housingBg,
                    cornerRadius = corner
                )

                // Cylindrical top-to-bottom machined sheen
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            shadowEdgeColor.copy(alpha = shadowEdgeColor.alpha * 0.6f),
                            Color.Transparent,
                            Color.Transparent,
                            shadowEdgeColor.copy(alpha = shadowEdgeColor.alpha * 0.45f)
                        )
                    ),
                    cornerRadius = corner
                )

                // Cylindrical perspective-curved knurled vertical ridges
                val halfW = (w - 14f) / 2f
                val centerX = w / 2f
                val ridgeCount = 24
                val phaseRad = (drumPhase.value / (w.coerceAtLeast(120f) * 0.55f))
                val spacingRad = (PI.toFloat() / ridgeCount)

                for (i in -ridgeCount..ridgeCount) {
                    val rawAngle = i * spacingRad + (phaseRad % spacingRad)
                    if (rawAngle < -PI.toFloat() * 0.47f || rawAngle > PI.toFloat() * 0.47f) continue
                    val x = centerX + halfW * sin(rawAngle)
                    val depth = cos(rawAngle).coerceIn(0f, 1f) // 1.0 at center, 0.0 at cylindrical edge
                    val ridgeHeight = h * (0.44f + 0.24f * depth)
                    val topY = (h - ridgeHeight) / 2f
                    val alpha = (0.10f + 0.36f * depth * depth) * (if (isDragging) 1.25f else 1f)
                    val strokeW = (0.9f + 1.15f * depth) * density.density * 0.65f

                    drawLine(
                        color = ridgeBaseColor.copy(alpha = alpha.coerceIn(0f, 0.68f)),
                        start = Offset(x, topY),
                        end = Offset(x, topY + ridgeHeight),
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round
                    )
                }

                // Soft cylindrical edge vignette
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        0.0f to shadowEdgeColor,
                        0.16f to Color.Transparent,
                        0.84f to Color.Transparent,
                        1.0f to shadowEdgeColor
                    ),
                    cornerRadius = corner
                )

                // Outer crisp instrument bezel
                drawRoundRect(
                    color = housingBorder,
                    cornerRadius = corner,
                    style = Stroke(width = 1.dp.toPx())
                )

                // Fixed Braun International Orange tuning needle at exact center
                val needleX = w / 2f
                drawLine(
                    color = signalOrange.copy(alpha = if (isDragging) 1f else 0.88f),
                    start = Offset(needleX, 2.dp.toPx()),
                    end = Offset(needleX, h - 2.dp.toPx()),
                    strokeWidth = (if (isDragging) 2.2.dp else 1.8.dp).toPx(),
                    cap = StrokeCap.Round
                )
                // Tiny top needle index jewel
                drawCircle(
                    color = signalOrange,
                    radius = (if (isDragging) 2.4.dp else 1.8.dp).toPx(),
                    center = Offset(needleX, 2.4.dp.toPx())
                )
            }
        }

        // Right edge-cruise cue + crisp tabular mono index readout
        Text(
            text = "›",
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = when {
                autoCruiseDir > 0 && canStepNext -> signalOrange
                canStepNext -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f)
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            }
        )

        Text(
            text = "%02d/%02d".format(clampedIdx + 1, totalCount),
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.5.sp,
            color = counterColor
        )
    }
}

/**
 * Braun / Dieter Rams Tactile Mechanical Slide Switch.
 *
 * Features a recessed anodized channel that reveals International Signal Orange (or custom activeColor)
 * with engraved `I` / `O` markings, and a 3-ridge knurled sliding thumb block that supports BOTH
 * instant tap and physical horizontal slide with spring snap + crisp haptic click.
 * Guarantees 48dp minimum touch target via minimumInteractiveComponentSize().
 */
@Composable
fun BraunSlideSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    hapticEnabled: Boolean = true,
    activeColor: Color = braunSignalOrange(),
    contentDesc: String? = null
) {
    val visualStyle = LocalZarVisualStyle.current
    val zarHaptics = rememberZarHaptics(hapticEnabled)
    val latestChecked by rememberUpdatedState(checked)
    val latestOnChange by rememberUpdatedState(onCheckedChange)

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(if (checked) 1f else 0f) }

    val animatedFraction by animateFloatAsState(
        targetValue = if (isDragging) dragFraction else if (checked) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.74f,
            stiffness = Spring.StiffnessHigh
        ),
        label = "braun_slide_switch_fraction"
    )

    val trackOffColor = if (visualStyle.isDark) {
        MaterialTheme.colorScheme.surfaceContainerHighest
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val trackColor by animateColorAsState(
        targetValue = if (animatedFraction > 0.5f) activeColor else trackOffColor,
        animationSpec = tween(150),
        label = "braun_slide_track_color"
    )
    val thumbColor = if (visualStyle.isDark) {
        Color(0xFFE7E9EE)
    } else {
        Color(0xFFFCFCFD)
    }
    val ridgeColor = if (visualStyle.isDark) {
        Color(0xFF3A3E46).copy(alpha = 0.55f)
    } else {
        Color(0xFF555B66).copy(alpha = 0.36f)
    }
    val bezelColor = if (visualStyle.isDark) {
        Color.White.copy(alpha = 0.14f)
    } else {
        Color.Black.copy(alpha = 0.14f)
    }
    val offRingColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)

    val trackWidthDp = 52.dp
    val trackHeightDp = 28.dp

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .semantics {
                role = Role.Switch
                stateDescription = if (checked) "Açık" else "Kapalı"
                if (contentDesc != null) contentDescription = contentDesc
            }
            .pointerInput(hapticEnabled) {
                detectTapGestures(
                    onTap = {
                        val next = !latestChecked
                        if (next) zarHaptics.switchOn() else zarHaptics.switchOff()
                        latestOnChange(next)
                    }
                )
            }
            .pointerInput(hapticEnabled) {
                val travelPx = with(this) { (trackWidthDp - 24.dp).toPx().coerceAtLeast(1f) }
                detectHorizontalDragGestures(
                    onDragStart = {
                        isDragging = true
                        dragFraction = if (latestChecked) 1f else 0f
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        dragFraction = (dragFraction + dragAmount / travelPx).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        val next = dragFraction >= 0.5f
                        isDragging = false
                        if (next != latestChecked) {
                            if (next) zarHaptics.switchOn() else zarHaptics.switchOff()
                            latestOnChange(next)
                        }
                    },
                    onDragCancel = {
                        isDragging = false
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .width(trackWidthDp)
                .height(trackHeightDp)
        ) {
            val w = size.width
            val h = size.height
            val trackRadius = CornerRadius(h * 0.36f, h * 0.36f)

            // Recessed channel body
            drawRoundRect(
                color = trackColor,
                cornerRadius = trackRadius
            )
            // Subtle inner top recess shadow for genuine physical depth
            drawRoundRect(
                brush = Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = if (visualStyle.isDark) 0.34f else 0.14f),
                    0.35f to Color.Transparent,
                    1f to Color.White.copy(alpha = if (visualStyle.isDark) 0.05f else 0.25f)
                ),
                cornerRadius = trackRadius
            )

            // Engraved "I" (left, revealed when ON) and "O" (right, visible when OFF)
            val cy = h / 2f
            if (animatedFraction > 0.25f) {
                val iAlpha = ((animatedFraction - 0.25f) / 0.75f).coerceIn(0f, 1f)
                val ix = w * 0.23f
                drawLine(
                    color = Color.White.copy(alpha = 0.92f * iAlpha),
                    start = Offset(ix, cy - 4.2.dp.toPx()),
                    end = Offset(ix, cy + 4.2.dp.toPx()),
                    strokeWidth = 1.8.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            if (animatedFraction < 0.75f) {
                val oAlpha = ((0.75f - animatedFraction) / 0.75f).coerceIn(0f, 1f)
                drawCircle(
                    color = offRingColor.copy(alpha = offRingColor.alpha * oAlpha),
                    radius = 3.6.dp.toPx(),
                    center = Offset(w * 0.77f, cy),
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }

            // Outer hairline bezel
            drawRoundRect(
                color = bezelColor,
                cornerRadius = trackRadius,
                style = Stroke(width = 0.85.dp.toPx())
            )

            // Machined sliding thumb block with 3 knurled ridges
            val pad = 3.dp.toPx()
            val thumbW = 24.dp.toPx()
            val thumbH = h - pad * 2f
            val travel = (w - pad * 2f - thumbW).coerceAtLeast(0f)
            val thumbX = pad + travel * animatedFraction
            val thumbCorner = CornerRadius(thumbH * 0.32f, thumbH * 0.32f)

            // Subtle drop shadow under mechanical slider block
            drawRoundRect(
                color = Color.Black.copy(alpha = if (visualStyle.isDark) 0.42f else 0.20f),
                topLeft = Offset(thumbX, pad + 1.dp.toPx()),
                size = Size(thumbW, thumbH),
                cornerRadius = thumbCorner
            )
            // Main slider body
            drawRoundRect(
                color = thumbColor,
                topLeft = Offset(thumbX, pad),
                size = Size(thumbW, thumbH),
                cornerRadius = thumbCorner
            )
            // Top chamfer specular glint
            drawRoundRect(
                brush = Brush.verticalGradient(
                    0f to Color.White.copy(alpha = 0.85f),
                    0.32f to Color.Transparent
                ),
                topLeft = Offset(thumbX, pad),
                size = Size(thumbW, thumbH),
                cornerRadius = thumbCorner
            )
            // 3 tactile vertical grip ridges in the center of the slider block
            val thumbCenterX = thumbX + thumbW / 2f
            val ridgeSpacing = 3.4.dp.toPx()
            val ridgeTop = pad + thumbH * 0.24f
            val ridgeBottom = pad + thumbH * 0.76f
            for (rIdx in -1..1) {
                val rx = thumbCenterX + rIdx * ridgeSpacing
                drawLine(
                    color = ridgeColor,
                    start = Offset(rx, ridgeTop),
                    end = Offset(rx, ridgeBottom),
                    strokeWidth = 1.25.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

/**
 * Analog Radio Frequency Scale Scrubber (Braun / Sony Red-Needle Dial) for Background Media.
 *
 * Renders 37 precision millimeter tick marks with a Braun International Orange vertical tuning needle.
 * Only while actively dragged, ticks near the thumb gently rise in a Leica loupe wave — 0 idle GPU cost.
 * Provides 48dp accessible touch height, tap-to-seek, drag-to-seek, and quarter-detent haptics.
 */
@Composable
fun AnalogFrequencyScrubBar(
    progress: Float,
    onSeekToFraction: (Float) -> Unit,
    modifier: Modifier = Modifier,
    hapticEnabled: Boolean = true
) {
    val visualStyle = LocalZarVisualStyle.current
    val zarHaptics = rememberZarHaptics(hapticEnabled)
    val signalOrange = braunSignalOrange()
    val latestOnSeek by rememberUpdatedState(onSeekToFraction)

    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(progress.coerceIn(0f, 1f)) }
    var lastDetentBucket by remember { mutableIntStateOf(-1) }

    val displayFraction = if (isDragging) dragFraction else progress.coerceIn(0f, 1f)
    val loupeStrength by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "analog_scrub_loupe"
    )

    val passedTickColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (visualStyle.isDark) 0.72f else 0.62f)
    val unpassedTickColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (visualStyle.isDark) 0.52f else 0.65f)
    val baselineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.32f)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(48.dp)
            .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(hapticEnabled) {
                detectTapGestures { offset ->
                    val frac = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                    zarHaptics.tick()
                    latestOnSeek(frac)
                }
            }
            .pointerInput(hapticEnabled) {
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
                            zarHaptics.tick()
                        }
                        latestOnSeek(frac)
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
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
        ) {
            val w = size.width
            val h = size.height
            val padX = 4.dp.toPx()
            val usableW = (w - padX * 2f).coerceAtLeast(1f)
            val needleX = padX + usableW * displayFraction
            val baseY = h * 0.74f

            // Fine radio dial baseline + warm elapsed hairline
            drawLine(
                color = baselineColor,
                start = Offset(padX, baseY),
                end = Offset(w - padX, baseY),
                strokeWidth = 1.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = signalOrange.copy(alpha = 0.34f),
                start = Offset(padX, baseY),
                end = Offset(needleX, baseY),
                strokeWidth = 1.8.dp.toPx(),
                cap = StrokeCap.Round
            )

            // 37 crisp millimeter frequency ticks with Leica loupe wave while dragging
            val tickCount = 36
            for (i in 0..tickCount) {
                val frac = i / tickCount.toFloat()
                val x = padX + usableW * frac
                val isQuarter = i % 9 == 0
                val isMajor = i % 4 == 0
                val baseTickH = when {
                    isQuarter -> 11.dp.toPx()
                    isMajor -> 8.dp.toPx()
                    else -> 4.8.dp.toPx()
                }
                val dist = abs(frac - displayFraction)
                val wave = if (loupeStrength > 0.01f) {
                    exp(-(dist * dist) / 0.0055f) * loupeStrength
                } else 0f
                val tickH = baseTickH + wave * 6.5.dp.toPx()
                val isPassed = frac <= displayFraction
                val tickColor = when {
                    wave > 0.45f -> signalOrange.copy(alpha = 0.55f + 0.40f * wave)
                    isPassed -> passedTickColor
                    else -> unpassedTickColor
                }

                drawLine(
                    color = tickColor,
                    start = Offset(x, baseY - tickH),
                    end = Offset(x, baseY),
                    strokeWidth = (if (isQuarter || wave > 0.5f) 1.5.dp else 1.05.dp).toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Razor-sharp Braun International Orange vertical tuning needle
            val needleTop = if (isDragging) 1.dp.toPx() else 3.5.dp.toPx()
            val needleBottom = h - 1.5.dp.toPx()
            // Subtle warm halo behind needle while actively tuning
            if (loupeStrength > 0.02f) {
                drawLine(
                    color = signalOrange.copy(alpha = 0.22f * loupeStrength),
                    start = Offset(needleX, needleTop),
                    end = Offset(needleX, needleBottom),
                    strokeWidth = 7.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            drawLine(
                color = signalOrange,
                start = Offset(needleX, needleTop),
                end = Offset(needleX, needleBottom),
                strokeWidth = (if (isDragging) 2.4.dp else 2.0.dp).toPx(),
                cap = StrokeCap.Round
            )
            // Classic analog needle cap bead
            drawCircle(
                color = signalOrange,
                radius = (if (isDragging) 3.0.dp else 2.2.dp).toPx(),
                center = Offset(needleX, needleTop + 1.dp.toPx())
            )
        }
    }
}

/**
 * Sony / Braun Tape-Deck Mechanical Key Depression Modifier.
 * Simulates a physical tactile key depressing downward (+1.8dp travel + micro compression) on press.
 * Pure GPU graphicsLayer transform — zero layout passes and zero idle GPU frames.
 */
fun Modifier.tapeDeckPress(
    interactionSource: InteractionSource,
    travelDp: Dp = 1.8.dp,
    pressedScale: Float = 0.96f,
    enabled: Boolean = true
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressProgress by animateFloatAsState(
        targetValue = if (enabled && isPressed) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessHigh
        ),
        label = "tape_deck_press"
    )
    graphicsLayer {
        val travelPx = travelDp.toPx()
        translationY = travelPx * pressProgress
        val s = 1f - (1f - pressedScale) * pressProgress
        scaleX = s
        scaleY = s
    }
}

/**
 * Draw-Phase-Isolated Analog Sliding Selector Band.
 *
 * Reads animated Y/Height exclusively inside Canvas DrawScope so gliding across 10+ list rows
 * triggers ZERO sibling row recompositions, ZERO layout passes, and ZERO flicker — feeling like
 * a damped analog radio tuning indicator gliding smoothly across silkscreened glass stations.
 */
@Composable
fun AnalogSlidingSelectorCanvas(
    targetY: Float,
    targetHeight: Float,
    visible: Boolean,
    cornerRadius: Dp = 18.dp,
    modifier: Modifier = Modifier
) {
    if (!visible || targetHeight <= 4f) return
    val visualStyle = LocalZarVisualStyle.current
    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val isDark = visualStyle.isDark

    // Track first valid measurement so initial appearance snaps solidly without expanding from y=0
    val animY = remember { androidx.compose.animation.core.Animatable(targetY) }
    val animH = remember { androidx.compose.animation.core.Animatable(targetHeight) }
    var hasInitialized by remember { mutableStateOf(false) }

    LaunchedEffect(targetY, targetHeight) {
        if (!hasInitialized) {
            animY.snapTo(targetY)
            animH.snapTo(targetHeight)
            hasInitialized = true
        } else {
            // Smooth oiled-flywheel analog glide — critically damped, zero bounce, zero overshoot
            val glideSpec = spring<Float>(
                dampingRatio = 0.94f,
                stiffness = 560f
            )
            coroutineScope {
                launch { animY.animateTo(targetY, glideSpec) }
                launch { animH.animateTo(targetHeight, glideSpec) }
            }
        }
    }

    val startFill = primary.copy(alpha = if (isDark) 0.14f else 0.08f)
    val endFill = primaryContainer.copy(alpha = if (isDark) 0.25f else 0.30f)
    val topLip = Color.White.copy(alpha = if (isDark) 0.20f else 0.52f)
    val bottomLip = if (isDark) Color.Black.copy(alpha = 0.22f) else primary.copy(alpha = 0.10f)

    Canvas(modifier = modifier) {
        val y = animY.value
        val h = animH.value
        if (h <= 4f || size.width <= 0f) return@Canvas
        val cr = cornerRadius.toPx().coerceAtMost(h * 0.5f)
        val corner = CornerRadius(cr, cr)

        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(startFill, endFill),
                startX = 0f,
                endX = size.width
            ),
            topLeft = Offset(0f, y),
            size = Size(size.width, h),
            cornerRadius = corner
        )

        // Subtle crisp optical top-lip rim (drawn cleanly inside the same single pass)
        val strokeW = 0.85.dp.toPx()
        val inset = strokeW * 0.5f
        drawRoundRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to topLip,
                    0.35f to Color.Transparent,
                    0.82f to Color.Transparent,
                    1.0f to bottomLip
                ),
                startY = y,
                endY = y + h
            ),
            topLeft = Offset(inset, y + inset),
            size = Size((size.width - strokeW).coerceAtLeast(0f), (h - strokeW).coerceAtLeast(0f)),
            cornerRadius = CornerRadius((cr - inset).coerceAtLeast(0f), (cr - inset).coerceAtLeast(0f)),
            style = Stroke(width = strokeW)
        )
    }
}

