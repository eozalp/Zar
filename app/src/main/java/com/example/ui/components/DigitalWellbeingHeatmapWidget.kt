package com.example.ui.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.system.DayConsumptionSnapshot
import com.example.system.DigitalWellbeingMonitor
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZarVisualStyle
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Striking, dead-simple "Time Killed Today" Memento Mori Thermal Heatmap Widget.
 *
 * Composed like a stark Swiss/Braun poster with three unmistakable graphic elements:
 * 1. Monumental tabular display readout of time killed (`3h 42m`) + waking-day share (`23%`).
 * 2. 96-cell 15-minute Thermal Burn Matrix (`4 rows × 24 hours`): future quarters are quiet pinprick
 *    dots, clean offline time is calm matte stone, and phone-killed quarters scorch ember → crimson.
 * 3. Fused "Piece of Day Killed" Burn Slab along the bottom edge packing every wasted minute into
 *    one continuous crimson cut eating across the day.
 *
 * Zero fake data, zero idle battery polling: reads real OS UsageStatsManager events strictly on
 * ON_RESUME and minute ticks while visible.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BuiltInWellbeingHeatmapWidget(
    heightDp: Int,
    onDarkWallpaper: Boolean,
    isEditing: Boolean,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val visualStyle = LocalZarVisualStyle.current
    val haptics = rememberZarHaptics(enabled = true)

    var snapshot by remember { mutableStateOf(DayConsumptionSnapshot.noPermission()) }
    var refreshTrigger by remember { mutableIntStateOf(0) }
    var inspectedHour by remember { mutableIntStateOf(-1) }
    var useFullDayBasis by remember { mutableStateOf(false) } // default: honest 16h waking day

    // Refresh strictly on lifecycle resume & minute ticks while started (zero background polling)
    DisposableEffect(lifecycleOwner, context) {
        val tickReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                refreshTrigger++
            }
        }
        var receiverRegistered = false

        fun registerTicks() {
            if (!receiverRegistered) {
                runCatching {
                    ContextCompat.registerReceiver(
                        context,
                        tickReceiver,
                        IntentFilter(Intent.ACTION_TIME_TICK),
                        ContextCompat.RECEIVER_NOT_EXPORTED
                    )
                    receiverRegistered = true
                }
            }
        }

        fun unregisterTicks() {
            if (receiverRegistered) {
                runCatching { context.unregisterReceiver(tickReceiver) }
                receiverRegistered = false
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> registerTicks()
                Lifecycle.Event.ON_RESUME -> refreshTrigger++
                Lifecycle.Event.ON_STOP -> unregisterTicks()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            registerTicks()
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            unregisterTicks()
        }
    }

    LaunchedEffect(refreshTrigger) {
        snapshot = DigitalWellbeingMonitor.queryTodaySnapshot(context)
    }

    LaunchedEffect(inspectedHour) {
        if (inspectedHour in 0..23) {
            delay(4_000L)
            inspectedHour = -1
        }
    }

    val isDarkSurface = onDarkWallpaper || visualStyle.isDark
    val primaryInk = if (onDarkWallpaper) Color.White else MaterialTheme.colorScheme.onSurface
    val mutedInk = if (onDarkWallpaper) {
        Color.White.copy(alpha = 0.56f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
    }

    val signalOrange = braunSignalOrange()
    val scorchedCrimson = if (isDarkSurface) Color(0xFFFF2D20) else Color(0xFFD91818)
    val warmAmber = if (isDarkSurface) Color(0xFFF59E0B) else Color(0xFFD97706)

    // Hero ink escalates emotionally from calm neutral -> amber -> Braun orange -> arterial crimson
    val severityInk = remember(snapshot.totalMinutesToday, snapshot.hasPermission, isDarkSurface) {
        when {
            !snapshot.hasPermission || snapshot.totalMinutesToday <= 30 -> primaryInk
            snapshot.totalMinutesToday <= 90 -> warmAmber
            snapshot.totalMinutesToday <= 180 -> signalOrange
            else -> scorchedCrimson
        }
    }

    val latestIsEditing by rememberUpdatedState(isEditing)
    val latestOnLongPress by rememberUpdatedState(onLongPress)
    val latestSnapshot by rememberUpdatedState(snapshot)

    val isCompact = heightDp < 108
    val showBurnBar = heightDp >= 108

    val heatmapDesc = stringResource(R.string.wellbeing_heatmap_desc)
    val toggleRatioDesc = stringResource(R.string.wellbeing_toggle_ratio_desc)

    Box(
        modifier = modifier
            .fillMaxSize()
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
                onLongClick = onLongPress
            )
            .padding(horizontal = 14.dp, vertical = if (isCompact) 8.dp else 12.dp)
            .testTag("wellbeing_heatmap_widget")
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 10.dp)
        ) {
            // 1. MONUMENTAL SWISS HEADER — Stark "Time Killed" Display + Brutal Waking-Day %
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val heroValue = when {
                        !snapshot.hasPermission -> "0m"
                        inspectedHour in 0..23 -> {
                            val hrMins = snapshot.hourlyMinutes.getOrElse(inspectedHour) { 0f }.roundToInt()
                            if (inspectedHour > snapshot.currentHour) "—" else "${hrMins}m"
                        }
                        else -> DigitalWellbeingMonitor.formatDurationCompact(snapshot.totalMinutesToday)
                    }
                    val heroTag = when {
                        !snapshot.hasPermission -> "TODAY"
                        inspectedHour in 0..23 -> String.format(Locale.US, "%02d:00", inspectedHour)
                        else -> "KILLED"
                    }

                    Text(
                        text = heroValue,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isCompact) 21.sp else 28.sp,
                            lineHeight = if (isCompact) 23.sp else 30.sp,
                            letterSpacing = (-1.0).sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (inspectedHour in 0..23) primaryInk else severityInk,
                        maxLines = 1,
                        modifier = Modifier
                            .alignByBaseline()
                            .testTag("wellbeing_headline_value")
                    )
                    Text(
                        text = heroTag,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 9.sp,
                            letterSpacing = 1.1.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = mutedInk,
                        maxLines = 1,
                        modifier = Modifier.alignByBaseline()
                    )
                }

                if (snapshot.hasPermission) {
                    val pct = if (useFullDayBasis) snapshot.dayConsumedPercent else snapshot.wakingConsumedPercent
                    val pctText = if (pct > 0f && pct < 1f) "<1%" else "${pct.roundToInt()}%"
                    val basisTag = if (useFullDayBasis) "24H" else "16H"

                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .semantics {
                                contentDescription = toggleRatioDesc
                                role = Role.Button
                            }
                            .combinedClickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    if (!isEditing) {
                                        haptics.tick()
                                        useFullDayBasis = !useFullDayBasis
                                    }
                                },
                                onLongClick = onLongPress
                            )
                            .testTag("wellbeing_ratio_toggle"),
                        contentAlignment = Alignment.BottomEnd
                    ) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = pctText,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (isCompact) 18.sp else 23.sp,
                                    lineHeight = if (isCompact) 20.sp else 25.sp,
                                    letterSpacing = (-0.6).sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = severityInk,
                                maxLines = 1,
                                modifier = Modifier.alignByBaseline()
                            )
                            Text(
                                text = basisTag,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 8.5.sp,
                                    letterSpacing = 0.6.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = mutedInk,
                                maxLines = 1,
                                modifier = Modifier.alignByBaseline()
                            )
                        }
                    }
                }
            }

            // 2. 96-BLOCK 15-MINUTE THERMAL BURN MATRIX (4 rows × 24 hours)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                val cleanPastColor = if (isDarkSurface) {
                    Color.White.copy(alpha = 0.085f)
                } else {
                    Color.Black.copy(alpha = 0.065f)
                }
                val futureDotColor = if (isDarkSurface) {
                    Color.White.copy(alpha = 0.22f)
                } else {
                    Color.Black.copy(alpha = 0.17f)
                }
                val activeRingColor = if (isDarkSurface) {
                    Color.White.copy(alpha = 0.86f)
                } else {
                    Color.Black.copy(alpha = 0.72f)
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .semantics { contentDescription = heatmapDesc }
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = { tapOffset ->
                                    if (latestIsEditing || !latestSnapshot.hasPermission) return@detectTapGestures
                                    val w = size.width.toFloat()
                                    if (w <= 0f) return@detectTapGestures
                                    val tappedHour = floor((tapOffset.x / w) * 24f).toInt().coerceIn(0, 23)
                                    haptics.tick()
                                    inspectedHour = if (inspectedHour == tappedHour) -1 else tappedHour
                                },
                                onLongPress = { latestOnLongPress() }
                            )
                        }
                        .testTag("wellbeing_heatmap_canvas")
                ) {
                    val cols = 24
                    val rows = 4
                    val gapX = 2.5.dp.toPx()
                    val gapY = 2.5.dp.toPx()
                    val cellW = ((size.width - gapX * (cols - 1)) / cols).coerceAtLeast(2f)
                    val cellH = ((size.height - gapY * (rows - 1)) / rows).coerceAtLeast(2f)
                    val cornerPx = (minOf(cellW, cellH) * 0.28f).coerceAtMost(3.dp.toPx())
                    val corner = CornerRadius(cornerPx, cornerPx)

                    // Optional crisp inspected-hour column spotlight
                    if (snapshot.hasPermission && inspectedHour in 0..23) {
                        val colLeft = inspectedHour * (cellW + gapX) - gapX * 0.45f
                        drawRoundRect(
                            color = primaryInk.copy(alpha = if (isDarkSurface) 0.14f else 0.09f),
                            topLeft = Offset(colLeft.coerceAtLeast(0f), 0f),
                            size = Size(cellW + gapX * 0.9f, size.height),
                            cornerRadius = CornerRadius(cornerPx * 1.4f, cornerPx * 1.4f)
                        )
                    }

                    for (hour in 0 until cols) {
                        for (q in 0 until rows) {
                            val qIndex = hour * 4 + q
                            val left = hour * (cellW + gapX)
                            val top = q * (cellH + gapY)
                            val cx = left + cellW / 2f
                            val cy = top + cellH / 2f

                            if (!snapshot.hasPermission) {
                                // Unlit calm dot-matrix silhouette until Usage Access is enabled
                                drawCircle(
                                    color = futureDotColor.copy(alpha = futureDotColor.alpha * 0.75f),
                                    radius = (minOf(cellW, cellH) * 0.22f).coerceAtLeast(1.2f),
                                    center = Offset(cx, cy)
                                )
                                continue
                            }

                            val isFuture = qIndex > snapshot.currentQuarter
                            val mins = snapshot.quarterHourlyMinutes.getOrElse(qIndex) { 0f }

                            if (isFuture) {
                                // Whisper-quiet unspent pinprick dot — negative space that makes the red burns pop!
                                drawCircle(
                                    color = futureDotColor,
                                    radius = (minOf(cellW, cellH) * 0.18f).coerceAtLeast(1.1f),
                                    center = Offset(cx, cy)
                                )
                            } else if (mins < 0.5f) {
                                // Clean offline 15-min slice you kept
                                drawRoundRect(
                                    color = cleanPastColor,
                                    topLeft = Offset(left, top),
                                    size = Size(cellW, cellH),
                                    cornerRadius = corner
                                )
                            } else {
                                val heat = quarterHeatColor(
                                    minutes = mins,
                                    isDark = isDarkSurface,
                                    signalOrange = signalOrange,
                                    crimson = scorchedCrimson
                                )
                                // Subtle thermal bloom on heavy 10-15m burn blocks so binges scar visually
                                if (mins >= 10f) {
                                    val bloomRadius = maxOf(cellW, cellH) * 1.15f
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(heat.copy(alpha = 0.36f), Color.Transparent),
                                            center = Offset(cx, cy),
                                            radius = bloomRadius
                                        ),
                                        radius = bloomRadius,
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

                            // Crisp live hairline on the exact current 15-minute slice
                            if (qIndex == snapshot.currentQuarter) {
                                val stroke = 1.1.dp.toPx()
                                drawRoundRect(
                                    color = activeRingColor,
                                    topLeft = Offset(left + stroke / 2f, top + stroke / 2f),
                                    size = Size(
                                        (cellW - stroke).coerceAtLeast(1f),
                                        (cellH - stroke).coerceAtLeast(1f)
                                    ),
                                    cornerRadius = corner,
                                    style = Stroke(width = stroke)
                                )
                            }
                        }
                    }
                }

                // Graceful 1-tap Usage Access pill when permission isn't enabled yet
                if (!snapshot.hasPermission) {
                    val grantDesc = stringResource(R.string.wellbeing_grant_usage_desc)
                    Surface(
                        onClick = {
                            if (!isEditing) {
                                haptics.switchOn()
                                DigitalWellbeingMonitor.openUsageAccessSettings(context)
                            }
                        },
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(
                            alpha = visualStyle.surfaceAlpha(0.96f, 0.90f)
                        ),
                        border = visualStyle.glassSpecularBorder(),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .semantics { contentDescription = grantDesc }
                            .testTag("wellbeing_grant_usage_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.BarChart,
                                contentDescription = null,
                                tint = signalOrange,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.wellbeing_grant_usage),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // 3. FUSED "PIECE OF DAY KILLED" BURN SLAB — Packs every wasted minute into one solid crimson cut
            if (showBurnBar) {
                val basisMinutes = if (useFullDayBasis) {
                    DayConsumptionSnapshot.FULL_DAY_MINUTES
                } else {
                    DayConsumptionSnapshot.WAKING_DAY_MINUTES
                }
                val killedFraction = if (snapshot.hasPermission) {
                    (snapshot.totalMinutesToday.toFloat() / basisMinutes).coerceIn(0f, 1f)
                } else {
                    0f
                }
                val elapsedFraction = if (snapshot.hasPermission) {
                    (snapshot.elapsedDayMinutes.toFloat() / DayConsumptionSnapshot.FULL_DAY_MINUTES)
                        .coerceIn(killedFraction, 1f)
                } else {
                    0f
                }

                val trackBg = if (isDarkSurface) {
                    Color.White.copy(alpha = 0.07f)
                } else {
                    Color.Black.copy(alpha = 0.06f)
                }
                val livedChunk = if (isDarkSurface) {
                    Color.White.copy(alpha = 0.18f)
                } else {
                    Color.Black.copy(alpha = 0.15f)
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .testTag("wellbeing_killed_slab")
                ) {
                    val h = size.height
                    val w = size.width
                    val radius = CornerRadius(h / 2f, h / 2f)

                    // Base unspent day track
                    drawRoundRect(
                        color = trackBg,
                        topLeft = Offset.Zero,
                        size = Size(w, h),
                        cornerRadius = radius
                    )

                    // Calm lived offline portion of today
                    if (elapsedFraction > 0f) {
                        drawRoundRect(
                            color = livedChunk,
                            topLeft = Offset.Zero,
                            size = Size((w * elapsedFraction).coerceAtLeast(h), h),
                            cornerRadius = radius
                        )
                    }

                    // Blazing solid KILLED slab eating across the day from left to right
                    if (killedFraction > 0.002f) {
                        val killedW = (w * killedFraction).coerceAtLeast(h * 0.85f)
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
                        // Razor-sharp guillotine notch marking where killed time stops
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
        }
    }
}

/**
 * High-contrast 4-tier thermal burn ramp for a single 15-minute slice (0..15m):
 * - 0.5..3m: smoldering ochre ember
 * - 3..7m: hot amber-orange
 * - 7..11m: Braun Signal Orange
 * - 11..15m: incandescent blood crimson
 */
internal fun quarterHeatColor(
    minutes: Float,
    isDark: Boolean,
    signalOrange: Color,
    crimson: Color
): Color {
    val m = minutes.coerceIn(0f, 15f)
    return when {
        m <= 3f -> {
            val base = if (isDark) Color(0xFFD99A3B) else Color(0xFFE09F3E)
            val t = ((m - 0.5f) / 2.5f).coerceIn(0f, 1f)
            base.copy(alpha = 0.55f + 0.30f * t)
        }
        m <= 7f -> {
            val base = if (isDark) Color(0xFFFF8A1F) else Color(0xFFF27405)
            val t = ((m - 3f) / 4f).coerceIn(0f, 1f)
            base.copy(alpha = 0.82f + 0.16f * t)
        }
        m <= 11f -> {
            val t = ((m - 7f) / 4f).coerceIn(0f, 1f)
            signalOrange.copy(alpha = 0.90f + 0.10f * t)
        }
        else -> crimson
    }
}
