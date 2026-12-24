package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.system.DigitalWellbeingMonitor
import com.example.system.MonthConsumptionSnapshot
import com.example.system.WeekConsumptionSnapshot
import com.example.system.WellbeingStatsSnapshot
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Shared fused "Piece of Time Killed" crimson burn slab:
 * packs all wasted minutes into one continuous horizontal cut biting across the time period.
 */
@Composable
internal fun FusedKilledBurnSlab(
    killedFraction: Float,
    elapsedFraction: Float,
    isDarkSurface: Boolean,
    primaryInk: Color,
    signalOrange: Color,
    scorchedCrimson: Color,
    modifier: Modifier = Modifier
) {
    val trackBg = if (isDarkSurface) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.06f)
    val livedChunk = if (isDarkSurface) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.15f)
    val safeKilled = killedFraction.coerceIn(0f, 1f)
    val safeElapsed = elapsedFraction.coerceIn(safeKilled, 1f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
    ) {
        val h = size.height
        val w = size.width
        val radius = CornerRadius(h / 2f, h / 2f)

        drawRoundRect(
            color = trackBg,
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = radius
        )
        if (safeElapsed > 0f) {
            drawRoundRect(
                color = livedChunk,
                topLeft = Offset.Zero,
                size = Size((w * safeElapsed).coerceAtLeast(h), h),
                cornerRadius = radius
            )
        }
        if (safeKilled > 0.002f) {
            val killedW = (w * safeKilled).coerceAtLeast(h * 0.85f)
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(signalOrange, scorchedCrimson),
                    startX = 0f,
                    endX = killedW
                ),
                topLeft = Offset.Zero,
                size = Size(killedW, h),
                cornerRadius = radius
            )
            if (killedW < w - 3.dp.toPx()) {
                drawRect(
                    color = primaryInk.copy(alpha = 0.85f),
                    topLeft = Offset(killedW, 0f),
                    size = Size(1.5.dp.toPx(), h)
                )
            }
        }
    }
}

/**
 * Quiet minimal period stepper (< BU HAFTA > / < ARALIK >) with strict 48dp accessible hit targets
 * and zero bulky chrome.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun QuietPeriodStepper(
    label: String,
    canStepBack: Boolean,
    canStepForward: Boolean,
    mutedInk: Color,
    isEditing: Boolean,
    onStepBack: () -> Unit,
    onStepForward: () -> Unit,
    onLongPress: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .semantics {
                    contentDescription = "Önceki dönem"
                    role = Role.Button
                }
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = canStepBack && !isEditing,
                    onClick = onStepBack,
                    onLongClick = onLongPress
                )
                .testTag("wellbeing_period_prev"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = null,
                tint = mutedInk.copy(alpha = if (canStepBack) 0.90f else 0.22f),
                modifier = Modifier.size(16.dp)
            )
        }

        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 9.5.sp,
                letterSpacing = 0.8.sp,
                fontFeatureSettings = "tnum"
            ),
            color = mutedInk,
            maxLines = 1
        )

        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .semantics {
                    contentDescription = "Sonraki dönem"
                    role = Role.Button
                }
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = canStepForward && !isEditing,
                    onClick = onStepForward,
                    onLongClick = onLongPress
                )
                .testTag("wellbeing_period_next"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = mutedInk.copy(alpha = if (canStepForward) 0.90f else 0.22f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * HAFTA (Week) Page:
 * 7-column stacked thermal brick matrix (PZT..PAZ, 8 hourly bricks per day) so heavy days
 * literally stack into blazing Braun orange-to-crimson towers.
 */
@Composable
internal fun WellbeingWeekPage(
    snapshot: WeekConsumptionSnapshot,
    isCompact: Boolean,
    showBurnBar: Boolean,
    isDarkSurface: Boolean,
    primaryInk: Color,
    mutedInk: Color,
    signalOrange: Color,
    scorchedCrimson: Color,
    warmAmber: Color,
    isEditing: Boolean,
    canStepBack: Boolean,
    canStepForward: Boolean,
    onStepBack: () -> Unit,
    onStepForward: () -> Unit,
    onLongPress: () -> Unit,
    haptics: ZarHapticController
) {
    var inspectedDay by remember(snapshot.weekOffset) { mutableIntStateOf(-1) }
    LaunchedEffect(inspectedDay) {
        if (inspectedDay in 0..6) {
            delay(4_000L)
            inspectedDay = -1
        }
    }

    val severityInk = remember(snapshot.dailyAverageMinutes, snapshot.hasPermission, isDarkSurface) {
        when {
            !snapshot.hasPermission || snapshot.dailyAverageMinutes <= 45 -> primaryInk
            snapshot.dailyAverageMinutes <= 120 -> warmAmber
            snapshot.dailyAverageMinutes <= 210 -> signalOrange
            else -> scorchedCrimson
        }
    }

    val latestIsEditing by rememberUpdatedState(isEditing)
    val latestOnLongPress by rememberUpdatedState(onLongPress)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("wellbeing_week_page"),
        verticalArrangement = Arrangement.spacedBy(if (isCompact) 4.dp else 7.dp)
    ) {
        // Header: Monumental weekly killed total + period stepper & waking %
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                val inspected = snapshot.days.getOrNull(inspectedDay)
                val heroText = when {
                    !snapshot.hasPermission -> "0d"
                    inspected != null && !inspected.isFuture ->
                        DigitalWellbeingMonitor.formatDurationCompact(inspected.minutes)
                    inspected != null -> "—"
                    else -> DigitalWellbeingMonitor.formatDurationCompact(snapshot.totalMinutes)
                }
                val heroSub = when {
                    inspected != null -> inspected.fullDateLabel
                    else -> "ÖLDÜ"
                }

                Text(
                    text = heroText,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (isCompact) 19.sp else 24.sp,
                        lineHeight = if (isCompact) 21.sp else 26.sp,
                        letterSpacing = (-0.8).sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (inspected != null) primaryInk else severityInk,
                    maxLines = 1,
                    modifier = Modifier.alignByBaseline()
                )
                Text(
                    text = heroSub,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 8.5.sp,
                        letterSpacing = 0.9.sp
                    ),
                    color = mutedInk,
                    maxLines = 1,
                    modifier = Modifier.alignByBaseline()
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                QuietPeriodStepper(
                    label = snapshot.rangeLabel,
                    canStepBack = canStepBack,
                    canStepForward = canStepForward,
                    mutedInk = mutedInk,
                    isEditing = isEditing,
                    onStepBack = {
                        haptics.tick()
                        onStepBack()
                    },
                    onStepForward = {
                        haptics.tick()
                        onStepForward()
                    },
                    onLongPress = onLongPress
                )
                if (snapshot.hasPermission) {
                    Text(
                        text = "${snapshot.wakingConsumedPercent.roundToInt()}%",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isCompact) 15.sp else 18.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = severityInk,
                        maxLines = 1
                    )
                }
            }
        }

        // 7-Column Thermal Brick Heatmap (each brick = ~45m, 8 rows = 6h+ ceiling)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            val emptySlot = if (isDarkSurface) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.055f)
            val futureDot = if (isDarkSurface) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.16f)
            val activeOutline = if (isDarkSurface) Color.White.copy(alpha = 0.72f) else Color.Black.copy(alpha = 0.58f)

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .pointerInput(snapshot.weekOffset) {
                        detectTapGestures(
                            onTap = { tapOffset ->
                                if (latestIsEditing || !snapshot.hasPermission) return@detectTapGestures
                                val w = size.width.toFloat()
                                if (w <= 0f) return@detectTapGestures
                                val dayIdx = floor((tapOffset.x / w) * 7f).toInt().coerceIn(0, 6)
                                haptics.tick()
                                inspectedDay = if (inspectedDay == dayIdx) -1 else dayIdx
                            },
                            onLongPress = { latestOnLongPress() }
                        )
                    }
                    .testTag("wellbeing_week_canvas")
            ) {
                val cols = 7
                val bricksPerCol = 6 // 6 tiers = 0..6h+ (1 brick per hour)
                val gapX = 6.dp.toPx()
                val gapY = 2.5.dp.toPx()
                val colW = ((size.width - gapX * (cols - 1)) / cols).coerceAtLeast(8f)
                val brickH = ((size.height - gapY * (bricksPerCol - 1)) / bricksPerCol).coerceAtLeast(3f)
                val corner = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx())

                for (col in 0 until cols) {
                    val day = snapshot.days.getOrNull(col) ?: continue
                    val left = col * (colW + gapX)

                    if (col == inspectedDay) {
                        drawRoundRect(
                            color = primaryInk.copy(alpha = if (isDarkSurface) 0.12f else 0.08f),
                            topLeft = Offset((left - gapX * 0.35f).coerceAtLeast(0f), 0f),
                            size = Size(colW + gapX * 0.7f, size.height),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }

                    val hours = day.minutes / 60f
                    for (tier in 0 until bricksPerCol) {
                        // tier 0 is bottom brick (hour 1), tier 5 is top brick (hour 6+)
                        val rowFromTop = bricksPerCol - 1 - tier
                        val top = rowFromTop * (brickH + gapY)
                        val cx = left + colW / 2f
                        val cy = top + brickH / 2f

                        if (!snapshot.hasPermission || day.isFuture) {
                            drawCircle(
                                color = futureDot,
                                radius = (minOf(colW, brickH) * 0.18f).coerceAtLeast(1.2f),
                                center = Offset(cx, cy)
                            )
                        } else {
                            val fillRatio = (hours - tier).coerceIn(0f, 1f)
                            if (fillRatio <= 0.05f) {
                                drawRoundRect(
                                    color = emptySlot,
                                    topLeft = Offset(left, top),
                                    size = Size(colW, brickH),
                                    cornerRadius = corner
                                )
                            } else {
                                val brickColor = dailyTierColor(
                                    tierIndex = tier,
                                    isDark = isDarkSurface,
                                    signalOrange = signalOrange,
                                    crimson = scorchedCrimson
                                ).copy(alpha = (0.35f + 0.65f * fillRatio).coerceIn(0.35f, 1f))
                                drawRoundRect(
                                    color = brickColor,
                                    topLeft = Offset(left, top),
                                    size = Size(colW, brickH),
                                    cornerRadius = corner
                                )
                            }
                        }
                    }

                    if (day.isToday && snapshot.hasPermission) {
                        val stroke = 1.dp.toPx()
                        drawRoundRect(
                            color = activeOutline,
                            topLeft = Offset(left + stroke / 2f, stroke / 2f),
                            size = Size((colW - stroke).coerceAtLeast(1f), (size.height - stroke).coerceAtLeast(1f)),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                            style = Stroke(width = stroke)
                        )
                    }
                }
            }

            // Quiet weekday hairline labels
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                snapshot.days.forEachIndexed { idx, day ->
                    val highlighted = day.isToday || idx == inspectedDay
                    Text(
                        text = day.shortLabel.take(2),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 8.5.sp,
                            fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Normal
                        ),
                        color = if (highlighted) primaryInk else mutedInk.copy(alpha = 0.65f),
                        maxLines = 1
                    )
                }
            }
        }

        if (showBurnBar) {
            FusedKilledBurnSlab(
                killedFraction = if (snapshot.hasPermission) snapshot.wakingConsumedPercent / 100f else 0f,
                elapsedFraction = if (snapshot.hasPermission) snapshot.elapsedDaysCount / 7f else 0f,
                isDarkSurface = isDarkSurface,
                primaryInk = primaryInk,
                signalOrange = signalOrange,
                scorchedCrimson = scorchedCrimson
            )
        }
    }
}

/**
 * AY (Month) Page:
 * Memento Mori Full-Month Thermal Burn Calendar (5–6 rows × 7 columns Mon..Sun).
 * Heavy addiction days glow blazing Braun orange / blood crimson; clean days stay calm stone;
 * future days stay quiet pinprick dots.
 */
@Composable
internal fun WellbeingMonthPage(
    snapshot: MonthConsumptionSnapshot,
    isCompact: Boolean,
    showBurnBar: Boolean,
    isDarkSurface: Boolean,
    primaryInk: Color,
    mutedInk: Color,
    signalOrange: Color,
    scorchedCrimson: Color,
    warmAmber: Color,
    isEditing: Boolean,
    canStepBack: Boolean,
    canStepForward: Boolean,
    onStepBack: () -> Unit,
    onStepForward: () -> Unit,
    onLongPress: () -> Unit,
    haptics: ZarHapticController
) {
    var inspectedDayNum by remember(snapshot.monthOffset) { mutableIntStateOf(-1) }
    LaunchedEffect(inspectedDayNum) {
        if (inspectedDayNum in 1..31) {
            delay(4_000L)
            inspectedDayNum = -1
        }
    }

    val severityInk = remember(snapshot.wakingConsumedPercent, snapshot.hasPermission, isDarkSurface) {
        when {
            !snapshot.hasPermission || snapshot.wakingConsumedPercent < 8f -> primaryInk
            snapshot.wakingConsumedPercent < 16f -> warmAmber
            snapshot.wakingConsumedPercent < 25f -> signalOrange
            else -> scorchedCrimson
        }
    }

    val latestIsEditing by rememberUpdatedState(isEditing)
    val latestOnLongPress by rememberUpdatedState(onLongPress)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("wellbeing_month_page"),
        verticalArrangement = Arrangement.spacedBy(if (isCompact) 4.dp else 7.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                val heroText = when {
                    !snapshot.hasPermission -> "0d"
                    inspectedDayNum in 1..snapshot.daysInMonth -> {
                        val m = snapshot.dayMinutes.getOrElse(inspectedDayNum - 1) { -1 }
                        if (m < 0) "—" else DigitalWellbeingMonitor.formatDurationCompact(m)
                    }
                    snapshot.wakingDaysKilled >= 1.0f ->
                        String.format(Locale.US, "%.1f GÜN", snapshot.wakingDaysKilled)
                    else -> DigitalWellbeingMonitor.formatDurationCompact(snapshot.totalMinutes)
                }
                val heroSub = when {
                    inspectedDayNum in 1..snapshot.daysInMonth -> "$inspectedDayNum ${snapshot.monthLabel.take(3)}"
                    else -> "ÖLDÜ"
                }

                Text(
                    text = heroText,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (isCompact) 18.sp else 23.sp,
                        lineHeight = if (isCompact) 20.sp else 25.sp,
                        letterSpacing = (-0.8).sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (inspectedDayNum > 0) primaryInk else severityInk,
                    maxLines = 1,
                    modifier = Modifier.alignByBaseline()
                )
                Text(
                    text = heroSub,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 8.5.sp,
                        letterSpacing = 0.9.sp
                    ),
                    color = mutedInk,
                    maxLines = 1,
                    modifier = Modifier.alignByBaseline()
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                QuietPeriodStepper(
                    label = snapshot.monthLabel.take(6),
                    canStepBack = canStepBack,
                    canStepForward = canStepForward,
                    mutedInk = mutedInk,
                    isEditing = isEditing,
                    onStepBack = {
                        haptics.tick()
                        onStepBack()
                    },
                    onStepForward = {
                        haptics.tick()
                        onStepForward()
                    },
                    onLongPress = onLongPress
                )
                if (snapshot.hasPermission) {
                    Text(
                        text = "${snapshot.wakingConsumedPercent.roundToInt()}%",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isCompact) 15.sp else 18.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = severityInk,
                        maxLines = 1
                    )
                }
            }
        }

        // Full-Month Memento Mori Thermal Calendar Grid (7 cols × 5..6 rows)
        val totalSlots = snapshot.firstDayOfWeekOffset + snapshot.daysInMonth
        val rowsCount = ceil(totalSlots / 7.0).toInt().coerceIn(4, 6)

        val cleanColor = if (isDarkSurface) Color.White.copy(alpha = 0.085f) else Color.Black.copy(alpha = 0.065f)
        val futureDot = if (isDarkSurface) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.16f)
        val todayRing = if (isDarkSurface) Color.White.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.72f)

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .pointerInput(snapshot.monthOffset, rowsCount) {
                    detectTapGestures(
                        onTap = { tapOffset ->
                            if (latestIsEditing || !snapshot.hasPermission) return@detectTapGestures
                            val w = size.width.toFloat()
                            val h = size.height.toFloat()
                            if (w <= 0f || h <= 0f) return@detectTapGestures
                            val c = floor((tapOffset.x / w) * 7f).toInt().coerceIn(0, 6)
                            val r = floor((tapOffset.y / h) * rowsCount).toInt().coerceIn(0, rowsCount - 1)
                            val dayNum = (r * 7 + c) - snapshot.firstDayOfWeekOffset + 1
                            if (dayNum in 1..snapshot.daysInMonth) {
                                haptics.tick()
                                inspectedDayNum = if (inspectedDayNum == dayNum) -1 else dayNum
                            }
                        },
                        onLongPress = { latestOnLongPress() }
                    )
                }
                .testTag("wellbeing_month_canvas")
        ) {
            val cols = 7
            val gapX = 4.dp.toPx()
            val gapY = 3.dp.toPx()
            val cellW = ((size.width - gapX * (cols - 1)) / cols).coerceAtLeast(4f)
            val cellH = ((size.height - gapY * (rowsCount - 1)) / rowsCount).coerceAtLeast(4f)
            val cornerPx = (minOf(cellW, cellH) * 0.28f).coerceAtMost(3.5.dp.toPx())
            val corner = CornerRadius(cornerPx, cornerPx)

            for (dayNum in 1..snapshot.daysInMonth) {
                val slot = snapshot.firstDayOfWeekOffset + (dayNum - 1)
                val r = slot / 7
                val c = slot % 7
                val left = c * (cellW + gapX)
                val top = r * (cellH + gapY)
                val cx = left + cellW / 2f
                val cy = top + cellH / 2f

                val mins = snapshot.dayMinutes.getOrElse(dayNum - 1) { -1 }

                if (!snapshot.hasPermission || mins < 0) {
                    drawCircle(
                        color = futureDot,
                        radius = (minOf(cellW, cellH) * 0.18f).coerceAtLeast(1.2f),
                        center = Offset(cx, cy)
                    )
                } else if (mins < 30) {
                    drawRoundRect(
                        color = cleanColor,
                        topLeft = Offset(left, top),
                        size = Size(cellW, cellH),
                        cornerRadius = corner
                    )
                } else {
                    val heat = dayTotalHeatColor(
                        minutes = mins,
                        isDark = isDarkSurface,
                        signalOrange = signalOrange,
                        crimson = scorchedCrimson
                    )
                    if (mins >= 300) {
                        val bloomR = maxOf(cellW, cellH) * 0.95f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(heat.copy(alpha = 0.34f), Color.Transparent),
                                center = Offset(cx, cy),
                                radius = bloomR
                            ),
                            radius = bloomR,
                            center = Offset(cx, cy)
                        )
                    }
                    drawRoundRect(
                        color = heat,
                        topLeft = Offset(left, top),
                        size = Size(cellW, cellH),
                        cornerRadius = corner
                    )
                }

                if (snapshot.hasPermission && (dayNum == snapshot.todayDayOfMonth || dayNum == inspectedDayNum)) {
                    val stroke = if (dayNum == inspectedDayNum) 1.6.dp.toPx() else 1.1.dp.toPx()
                    drawRoundRect(
                        color = if (dayNum == inspectedDayNum) primaryInk else todayRing,
                        topLeft = Offset(left + stroke / 2f, top + stroke / 2f),
                        size = Size((cellW - stroke).coerceAtLeast(1f), (cellH - stroke).coerceAtLeast(1f)),
                        cornerRadius = corner,
                        style = Stroke(width = stroke)
                    )
                }
            }
        }

        if (showBurnBar) {
            FusedKilledBurnSlab(
                killedFraction = if (snapshot.hasPermission) snapshot.wakingConsumedPercent / 100f else 0f,
                elapsedFraction = if (snapshot.hasPermission) {
                    snapshot.elapsedDaysCount.toFloat() / snapshot.daysInMonth.coerceAtLeast(1).toFloat()
                } else {
                    0f
                },
                isDarkSurface = isDarkSurface,
                primaryInk = primaryInk,
                signalOrange = signalOrange,
                scorchedCrimson = scorchedCrimson
            )
        }
    }
}

/**
 * İSTATİSTİK (Stats / Reality Check) Page:
 * Zero corporate fluff — brutally confronts you with your annual waking-life cost at current pace,
 * your #1 time-killer app, your peak addiction hour, and how many clean (<2h) days you kept.
 */
@Composable
internal fun WellbeingStatsPage(
    stats: WellbeingStatsSnapshot,
    isCompact: Boolean,
    showBurnBar: Boolean,
    isDarkSurface: Boolean,
    primaryInk: Color,
    mutedInk: Color,
    signalOrange: Color,
    scorchedCrimson: Color,
    warmAmber: Color
) {
    val annualSeverityInk = remember(stats.projectedWakingDaysPerYear, stats.hasPermission, isDarkSurface) {
        when {
            !stats.hasPermission || stats.projectedWakingDaysPerYear < 20 -> primaryInk
            stats.projectedWakingDaysPerYear < 45 -> warmAmber
            stats.projectedWakingDaysPerYear < 75 -> signalOrange
            else -> scorchedCrimson
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("wellbeing_stats_page"),
        verticalArrangement = Arrangement.spacedBy(if (isCompact) 4.dp else 8.dp)
    ) {
        // Monumental Annual Life-Cost Projection
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (stats.hasPermission) "${stats.projectedWakingDaysPerYear} GÜN" else "—",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (isCompact) 20.sp else 26.sp,
                        lineHeight = if (isCompact) 22.sp else 28.sp,
                        letterSpacing = (-0.9).sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = annualSeverityInk,
                    maxLines = 1,
                    modifier = Modifier.alignByBaseline()
                )
                Text(
                    text = "/ YIL ÖLÜYOR",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 8.5.sp,
                        letterSpacing = 0.9.sp
                    ),
                    color = mutedInk,
                    maxLines = 1,
                    modifier = Modifier.alignByBaseline()
                )
            }

            if (stats.hasPermission) {
                Text(
                    text = "ORT ${DigitalWellbeingMonitor.formatDurationCompact(stats.dailyAverageMinutes)}",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = primaryInk.copy(alpha = 0.84f),
                    maxLines = 1
                )
            }
        }

        // 3 Stark Swiss Telemetry Columns (zero noisy card chrome)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatsMetricColumn(
                label = "EN ÇOK ÖLDÜREN",
                value = if (stats.hasPermission && !stats.topKillerAppName.isNullOrBlank()) {
                    stats.topKillerAppName
                } else {
                    "—"
                },
                sub = if (stats.hasPermission && stats.topKillerAppMinutes > 0) {
                    DigitalWellbeingMonitor.formatDurationCompact(stats.topKillerAppMinutes)
                } else {
                    ""
                },
                valueColor = if (stats.topKillerAppMinutes >= 60) signalOrange else primaryInk,
                mutedInk = mutedInk,
                modifier = Modifier.weight(1.35f)
            )

            StatsMetricColumn(
                label = "ZİRVE SAAT",
                value = if (stats.hasPermission && stats.peakAddictionHour in 0..23) {
                    String.format(Locale.US, "%02d:00", stats.peakAddictionHour)
                } else {
                    "—"
                },
                sub = stats.todayVsAvgDeltaPercent?.let { d ->
                    if (d >= 0) "+%$d bugün" else "%$d bugün"
                } ?: "",
                valueColor = primaryInk,
                mutedInk = mutedInk,
                modifier = Modifier.weight(0.95f)
            )

            StatsMetricColumn(
                label = "TEMİZ (<2s)",
                value = if (stats.hasPermission) "${stats.cleanDaysLast14}/14" else "—",
                sub = "son 2 hafta",
                valueColor = if (stats.cleanDaysLast14 >= 7) {
                    if (isDarkSurface) Color(0xFF5EEAD4) else Color(0xFF0F766E)
                } else {
                    primaryInk
                },
                mutedInk = mutedInk,
                modifier = Modifier.weight(0.95f)
            )
        }

        if (showBurnBar) {
            FusedKilledBurnSlab(
                killedFraction = if (stats.hasPermission) {
                    (stats.projectedWakingDaysPerYear / 365f).coerceIn(0f, 1f)
                } else {
                    0f
                },
                elapsedFraction = 1f,
                isDarkSurface = isDarkSurface,
                primaryInk = primaryInk,
                signalOrange = signalOrange,
                scorchedCrimson = scorchedCrimson
            )
        }
    }
}

@Composable
private fun StatsMetricColumn(
    label: String,
    value: String,
    sub: String,
    valueColor: Color,
    mutedInk: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 8.sp,
                letterSpacing = 0.7.sp,
                fontWeight = FontWeight.Medium
            ),
            color = mutedInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (sub.isNotBlank()) {
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 9.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = mutedInk.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun dailyTierColor(
    tierIndex: Int,
    isDark: Boolean,
    signalOrange: Color,
    crimson: Color
): Color = when (tierIndex) {
    0 -> if (isDark) Color(0xFFD99A3B) else Color(0xFFE09F3E)
    1 -> if (isDark) Color(0xFFF59E0B) else Color(0xFFE5890A)
    2 -> if (isDark) Color(0xFFFF8A1F) else Color(0xFFF27405)
    3 -> signalOrange
    else -> crimson
}

internal fun dayTotalHeatColor(
    minutes: Int,
    isDark: Boolean,
    signalOrange: Color,
    crimson: Color
): Color = when {
    minutes < 90 -> if (isDark) Color(0xFFD99A3B).copy(alpha = 0.72f) else Color(0xFFE09F3E).copy(alpha = 0.78f)
    minutes < 180 -> if (isDark) Color(0xFFFF8A1F).copy(alpha = 0.90f) else Color(0xFFF27405).copy(alpha = 0.92f)
    minutes < 300 -> signalOrange
    else -> crimson
}
