package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZarVisualStyle
import kotlin.math.roundToInt

/**
 * Vintage Radio Multi-Position Mechanical Band Selector (FM · AM · SW style).
 *
 * Supports BOTH instant tap AND continuous horizontal finger slide across bands with
 * spring-gliding machined indicator block, Braun Signal Orange active LED, and watch-gear
 * audio+haptic ticks on every notch. Zero idle GPU frames.
 */
@Composable
fun BraunBandSelector(
    labels: List<String>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
    hapticEnabled: Boolean = true,
    activeAccent: Color = braunSignalOrange(),
    testTag: String = "braun_band_selector"
) {
    if (labels.isEmpty()) return

    val visualStyle = LocalZarVisualStyle.current
    val zarHaptics = rememberZarHaptics(hapticEnabled)
    val count = labels.size
    val clamped = selectedIndex.coerceIn(0, count - 1)
    val latestSelected by rememberUpdatedState(clamped)
    val latestOnSelect by rememberUpdatedState(onSelectIndex)

    var widthPx by remember { mutableFloatStateOf(1f) }
    var lastNotch by remember { mutableIntStateOf(clamped) }

    val animatedSlot by animateFloatAsState(
        targetValue = clamped.toFloat(),
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessHigh
        ),
        label = "braun_band_slot"
    )

    val housingBg = if (visualStyle.isDark) {
        MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.88f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.86f)
    }
    val sliderBg = if (visualStyle.isDark) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val bezelColor = if (visualStyle.isDark) {
        Color.White.copy(alpha = 0.12f)
    } else {
        Color.Black.copy(alpha = 0.12f)
    }

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(count, hapticEnabled) {
                detectTapGestures { offset ->
                    val slot = ((offset.x / widthPx) * count).toInt().coerceIn(0, count - 1)
                    if (slot != latestSelected) {
                        zarHaptics.tick()
                        latestOnSelect(slot)
                    }
                }
            }
            .pointerInput(count, hapticEnabled) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        val slot = ((offset.x / widthPx) * count).toInt().coerceIn(0, count - 1)
                        lastNotch = slot
                        if (slot != latestSelected) {
                            zarHaptics.tick()
                            latestOnSelect(slot)
                        }
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val slot = ((change.position.x / widthPx) * count).toInt().coerceIn(0, count - 1)
                        if (slot != lastNotch) {
                            lastNotch = slot
                            zarHaptics.tick()
                            latestOnSelect(slot)
                        }
                    }
                )
            }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(housingBg)
        ) {
            // Recessed groove & machined sliding selector cap rendered on Canvas
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val outerCorner = CornerRadius(11.dp.toPx(), 11.dp.toPx())
                // Subtle top recess shadow
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = if (visualStyle.isDark) 0.30f else 0.10f),
                        0.32f to Color.Transparent
                    ),
                    cornerRadius = outerCorner
                )
                // Slot divider ticks
                val slotW = w / count.toFloat()
                for (i in 1 until count) {
                    val x = slotW * i
                    drawLine(
                        color = bezelColor.copy(alpha = bezelColor.alpha * 0.7f),
                        start = Offset(x, h * 0.28f),
                        end = Offset(x, h * 0.72f),
                        strokeWidth = 1.dp.toPx()
                    )
                }
                // Active sliding machined cap
                val pad = 2.5.dp.toPx()
                val capW = (slotW - pad * 2f).coerceAtLeast(8f)
                val capH = h - pad * 2f
                val capX = slotW * animatedSlot + pad
                val capCorner = CornerRadius(8.5.dp.toPx(), 8.5.dp.toPx())

                drawRoundRect(
                    color = Color.Black.copy(alpha = if (visualStyle.isDark) 0.38f else 0.12f),
                    topLeft = Offset(capX, pad + 1.dp.toPx()),
                    size = Size(capW, capH),
                    cornerRadius = capCorner
                )
                drawRoundRect(
                    color = sliderBg,
                    topLeft = Offset(capX, pad),
                    size = Size(capW, capH),
                    cornerRadius = capCorner
                )
                // Top active Braun signal strip on sliding cap
                drawLine(
                    color = activeAccent,
                    start = Offset(capX + capW * 0.28f, pad + 2.5.dp.toPx()),
                    end = Offset(capX + capW * 0.72f, pad + 2.5.dp.toPx()),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                // Outer crisp bezel
                drawRoundRect(
                    color = bezelColor,
                    cornerRadius = outerCorner,
                    style = Stroke(width = 0.85.dp.toPx())
                )
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                labels.forEachIndexed { idx, label ->
                    val isSelected = idx == clamped
                    val textColor by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.76f),
                        animationSpec = tween(120),
                        label = "band_label_color_$idx"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(top = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Clip
                        )
                    }
                }
            }
        }
    }
}

/**
 * Red-Hooded Mechanical Safety Slide-to-Delete Latch.
 *
 * Prevents accidental destructive taps: drag the knurled thumb block past 82% across the
 * red-anodized groove to engage the safety bolt (distinct audio+haptic double-click) and confirm.
 */
@Composable
fun BraunSafetySlideToDelete(
    label: String = "SİLMEK İÇİN KAYDIR",
    hapticEnabled: Boolean = true,
    onConfirmedDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visualStyle = LocalZarVisualStyle.current
    val zarHaptics = rememberZarHaptics(hapticEnabled)
    val density = LocalDensity.current
    val latestConfirm by rememberUpdatedState(onConfirmedDelete)

    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    var isDragging by remember { mutableStateOf(false) }
    var rawFraction by remember { mutableFloatStateOf(0f) }
    var crossedMidDetent by remember { mutableStateOf(false) }
    var armed by remember { mutableStateOf(false) }

    val displayFraction by animateFloatAsState(
        targetValue = if (isDragging) rawFraction else 0f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "safety_slide_fraction"
    )

    val dangerColor = MaterialTheme.colorScheme.error
    val trackBg = dangerColor.copy(alpha = if (visualStyle.isDark) 0.16f else 0.10f)
    val fillBg = dangerColor.copy(alpha = if (armed) 0.85f else 0.32f + 0.35f * displayFraction)
    val thumbWidthDp = 50.dp
    val thumbWidthPx = remember(density) { with(density) { thumbWidthDp.toPx() } }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(trackBg)
            .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .semantics { contentDescription = "$label, silmek için sağa kaydırın" }
            .pointerInput(hapticEnabled) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        isDragging = true
                        rawFraction = 0f
                        crossedMidDetent = false
                        armed = false
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val usable = (trackWidthPx - thumbWidthPx - 8f).coerceAtLeast(1f)
                        rawFraction = (rawFraction + dragAmount / usable).coerceIn(0f, 1f)
                        if (!crossedMidDetent && rawFraction >= 0.45f) {
                            crossedMidDetent = true
                            zarHaptics.tick()
                        }
                        val nowArmed = rawFraction >= 0.82f
                        if (nowArmed && !armed) {
                            armed = true
                            zarHaptics.detent()
                        } else if (!nowArmed && armed) {
                            armed = false
                        }
                    },
                    onDragEnd = {
                        val shouldFire = rawFraction >= 0.82f
                        isDragging = false
                        rawFraction = 0f
                        crossedMidDetent = false
                        armed = false
                        if (shouldFire) {
                            zarHaptics.safetyLock()
                            latestConfirm()
                        }
                    },
                    onDragCancel = {
                        isDragging = false
                        rawFraction = 0f
                        crossedMidDetent = false
                        armed = false
                    }
                )
            }
            .testTag("braun_safety_slide_delete"),
        contentAlignment = Alignment.CenterStart
    ) {
        // Anodized safety groove + danger progress bar
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val corner = CornerRadius(14.dp.toPx(), 14.dp.toPx())
            val fillW = (thumbWidthPx + (w - thumbWidthPx) * displayFraction).coerceIn(0f, w)
            if (displayFraction > 0.01f) {
                drawRoundRect(
                    color = fillBg,
                    size = Size(fillW, h),
                    cornerRadius = corner
                )
            }
            drawRoundRect(
                color = dangerColor.copy(alpha = if (armed) 0.90f else 0.42f),
                cornerRadius = corner,
                style = Stroke(width = 1.dp.toPx())
            )
        }

        // Centered safety stencil text
        Text(
            text = if (armed) "BIRAK · SİL" else "$label  ▸▸",
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            color = if (armed) Color.White else dangerColor,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(start = 26.dp)
        )

        // Knurled mechanical safety thumb block
        val usableTravelPx = (trackWidthPx - thumbWidthPx - with(density) { 8.dp.toPx() }).coerceAtLeast(0f)
        val thumbOffsetX = (with(density) { 4.dp.toPx() } + usableTravelPx * displayFraction).roundToInt()

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (armed) Color.White else dangerColor,
            shadowElevation = 2.dp,
            modifier = Modifier
                .offset { IntOffset(thumbOffsetX, 0) }
                .width(thumbWidthDp)
                .height(40.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val ridgeColor = if (armed) dangerColor else Color.White.copy(alpha = 0.88f)
                val spacing = 4.dp.toPx()
                for (i in -1..1) {
                    val x = cx + i * spacing
                    drawLine(
                        color = ridgeColor,
                        start = Offset(x, size.height * 0.28f),
                        end = Offset(x, size.height * 0.72f),
                        strokeWidth = 1.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

/**
 * Sony / Braun Tape-Deck Mechanical Action Key.
 * Features downward travel on press (`tapeDeckPress`), top specular lip, optional active LED dot,
 * and chunky mechanical audio+haptic click. Supports both tap and long-press (e.g., locking default channel).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BraunTapeActionKey(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    accentColor: Color = MaterialTheme.colorScheme.onSurface,
    isLedOn: Boolean = false,
    ledColor: Color = braunSignalOrange(),
    hapticEnabled: Boolean = true,
    useEjectSound: Boolean = false,
    testTag: String? = null
) {
    val visualStyle = LocalZarVisualStyle.current
    val zarHaptics = rememberZarHaptics(hapticEnabled)
    val interaction = remember { MutableInteractionSource() }

    val bg = if (isLedOn) {
        ledColor.copy(alpha = if (visualStyle.isDark) 0.16f else 0.10f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (visualStyle.isDark) 0.78f else 0.84f)
    }
    val borderColor = if (isLedOn) {
        ledColor.copy(alpha = 0.45f)
    } else if (visualStyle.isDark) {
        Color.White.copy(alpha = 0.12f)
    } else {
        Color.Black.copy(alpha = 0.10f)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(0.85.dp, borderColor),
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .tapeDeckPress(interaction, travelDp = 1.8.dp, pressedScale = 0.955f)
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                interactionSource = interaction,
                indication = androidx.compose.material3.ripple(bounded = true),
                onClick = {
                    if (useEjectSound) zarHaptics.eject() else zarHaptics.tapeKey()
                    onClick()
                },
                onLongClick = onLongClick?.let { lp ->
                    {
                        zarHaptics.switchOn()
                        lp()
                    }
                }
            )
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (isLedOn) {
                    BraunIndicatorLed(isOn = true, activeColor = ledColor, size = 5.5.dp)
                }
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = label,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.5.sp,
                fontWeight = if (isLedOn) FontWeight.Bold else FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
