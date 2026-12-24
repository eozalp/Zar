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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
 * Dead-simple, Braun/Dieter Rams–inspired Digital Wellbeing 24-hour Day-Consumption Heatmap Widget.
 *
 * Shows a single brutal truth at a glance: how much of each hour of your day was consumed by your phone.
 * - Zero fake data: reads real OS UsageStatsManager events on Dispatchers.IO.
 * - Zero idle battery drain: refreshes only on ON_RESUME and system ACTION_TIME_TICK while visible.
 * - Pure vector Canvas: adapts smoothly between 2×12 matrix and ultra-slim 1×24 strip as resized.
 * - Quiet interaction: tap any hour block to inspect its exact minutes; tap the % readout to toggle
 *   between "% of 24h day" and "% of day so far"; long-press anywhere to resize/style the widget.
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
    var showElapsedRatio by remember { mutableStateOf(false) }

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

    // Auto-clear inspected hour after 4 seconds so the widget returns to today's total
    LaunchedEffect(inspectedHour) {
        if (inspectedHour in 0..23) {
            delay(4_000L)
            inspectedHour = -1
        }
    }

    val isDarkSurface = onDarkWallpaper || visualStyle.isDark
    val primaryInk = if (onDarkWallpaper) Color.White else MaterialTheme.colorScheme.onSurface
    val secondaryInk = if (onDarkWallpaper) {
        Color.White.copy(alpha = 0.68f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    val signalOrange = braunSignalOrange()
    val ledColor = remember(snapshot.totalMinutesToday, snapshot.hasPermission, isDarkSurface, signalOrange) {
        when {
            !snapshot.hasPermission || snapshot.totalMinutesToday <= 0 -> Color.Transparent
            snapshot.totalMinutesToday < 60 -> if (isDarkSurface) Color(0xFF5EEAD4) else Color(0xFF0F766E)
            snapshot.totalMinutesToday < 150 -> if (isDarkSurface) Color(0xFFFBBF24) else Color(0xFFD97706)
            snapshot.totalMinutesToday < 240 -> signalOrange
            else -> if (isDarkSurface) Color(0xFFEF4444) else Color(0xFFDC2626)
        }
    }

    val latestIsEditing by rememberUpdatedState(isEditing)
    val latestOnLongPress by rememberUpdatedState(onLongPress)
    val latestSnapshot by rememberUpdatedState(snapshot)

    val isUltraCompact = heightDp < 94
    val showAxisLabels = heightDp >= 104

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
            .padding(horizontal = 12.dp, vertical = if (isUltraCompact) 6.dp else 10.dp)
            .testTag("wellbeing_heatmap_widget")
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // 1. Minimalist single-line readout (LED + duration on left, % of day on right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    BraunIndicatorLed(
                        isOn = snapshot.hasPermission && snapshot.totalMinutesToday > 0,
                        activeColor = if (ledColor == Color.Transparent) signalOrange else ledColor,
                        size = 6.dp
                    )
                    val headlineText = if (!snapshot.hasPermission) {
                        "24h"
                    } else if (inspectedHour in 0..23) {
                        val hrMins = snapshot.hourlyMinutes.getOrElse(inspectedHour) { 0f }.roundToInt()
                        val hrLabel = String.format(Locale.US, "%02d:00", inspectedHour)
                        if (inspectedHour > snapshot.currentHour) "$hrLabel · —" else "$hrLabel · ${hrMins}m"
                    } else {
                        DigitalWellbeingMonitor.formatDurationCompact(snapshot.totalMinutesToday)
                    }
                    Text(
                        text = headlineText,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                            letterSpacing = (-0.2).sp
                        ),
                        color = primaryInk,
                        maxLines = 1,
                        modifier = Modifier.testTag("wellbeing_headline_value")
                    )
                }

                if (snapshot.hasPermission) {
                    val pct = if (showElapsedRatio) snapshot.elapsedConsumedPercent else snapshot.dayConsumedPercent
                    val pctFormatted = if (pct < 10f && pct > 0f) {
                        String.format(Locale.US, "%.1f%%", pct)
                    } else {
                        "${pct.roundToInt()}%"
                    }
                    val suffix = if (showElapsedRatio) "so far" else "day"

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
                                        showElapsedRatio = !showElapsedRatio
                                    }
                                },
                                onLongClick = onLongPress
                            )
                            .testTag("wellbeing_ratio_toggle"),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Text(
                            text = "$pctFormatted $suffix",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (pct >= 20f) signalOrange else secondaryInk,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(Modifier.height(if (isUltraCompact) 2.dp else 4.dp))

            // 2. Pure Vector 24-Hour Day-Consumption Heatmap Canvas + exact hairline scale
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                val useTwoRows = maxWidth < 250.dp || heightDp >= 148
                val rows = if (useTwoRows) 2 else 1
                val cols = if (useTwoRows) 12 else 24

                val emptyCellColor = if (isDarkSurface) {
                    Color.White.copy(alpha = 0.08f)
                } else {
                    Color.Black.copy(alpha = 0.065f)
                }
                val futureStrokeColor = if (isDarkSurface) {
                    Color.White.copy(alpha = 0.17f)
                } else {
                    Color.Black.copy(alpha = 0.14f)
                }
                val currentHourRing = if (isDarkSurface) {
                    Color.White.copy(alpha = 0.72f)
                } else {
                    Color.Black.copy(alpha = 0.62f)
                }

                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(if (showAxisLabels) 4.dp else 0.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .semantics { contentDescription = heatmapDesc }
                                .pointerInput(rows, cols) {
                                    detectTapGestures(
                                        onTap = { tapOffset ->
                                            if (latestIsEditing || !latestSnapshot.hasPermission) return@detectTapGestures
                                            val w = size.width.toFloat()
                                            val h = size.height.toFloat()
                                            if (w <= 0f || h <= 0f) return@detectTapGestures
                                            val col = floor((tapOffset.x / w) * cols).toInt().coerceIn(0, cols - 1)
                                            val row = floor((tapOffset.y / h) * rows).toInt().coerceIn(0, rows - 1)
                                            val hour = (row * cols + col).coerceIn(0, 23)
                                            haptics.tick()
                                            inspectedHour = if (inspectedHour == hour) -1 else hour
                                        },
                                        onLongPress = {
                                            latestOnLongPress()
                                        }
                                    )
                                }
                                .testTag("wellbeing_heatmap_canvas")
                        ) {
                            val gapX = if (cols == 24) 2.5.dp.toPx() else 4.dp.toPx()
                            val gapY = 4.dp.toPx()
                            val cellW = ((size.width - gapX * (cols - 1)) / cols).coerceAtLeast(2f)
                            val cellH = ((size.height - gapY * (rows - 1)) / rows).coerceAtLeast(4f)
                            val cornerRadiusPx = (minOf(cellW, cellH) * 0.26f).coerceAtMost(4.5.dp.toPx())
                            val corner = CornerRadius(cornerRadiusPx, cornerRadiusPx)
                            val strokePx = 1.dp.toPx()

                            for (hour in 0 until 24) {
                                val r = hour / cols
                                val c = hour % cols
                                val left = c * (cellW + gapX)
                                val top = r * (cellH + gapY)
                                val topLeft = Offset(left, top)
                                val cellSize = Size(cellW, cellH)

                                val isFuture = snapshot.hasPermission && hour > snapshot.currentHour
                                val mins = if (snapshot.hasPermission) {
                                    snapshot.hourlyMinutes.getOrElse(hour) { 0f }
                                } else {
                                    0f
                                }

                                if (!snapshot.hasPermission) {
                                    drawRoundRect(
                                        color = emptyCellColor.copy(alpha = emptyCellColor.alpha * 0.7f),
                                        topLeft = topLeft,
                                        size = cellSize,
                                        cornerRadius = corner
                                    )
                                } else if (isFuture) {
                                    // Unspent future hour — clean hollow outline showing remaining day
                                    drawRoundRect(
                                        color = futureStrokeColor,
                                        topLeft = Offset(left + strokePx / 2f, top + strokePx / 2f),
                                        size = Size(
                                            (cellW - strokePx).coerceAtLeast(1f),
                                            (cellH - strokePx).coerceAtLeast(1f)
                                        ),
                                        cornerRadius = corner,
                                        style = Stroke(width = strokePx)
                                    )
                                } else {
                                    val fill = heatColorForMinutes(
                                        minutes = mins,
                                        isDark = isDarkSurface,
                                        emptyColor = emptyCellColor,
                                        signalOrange = signalOrange
                                    )
                                    drawRoundRect(
                                        color = fill,
                                        topLeft = topLeft,
                                        size = cellSize,
                                        cornerRadius = corner
                                    )
                                }

                                if (snapshot.hasPermission && (hour == inspectedHour || hour == snapshot.currentHour)) {
                                    val ringColor = if (hour == inspectedHour) primaryInk else currentHourRing
                                    val ringWidth = if (hour == inspectedHour) 1.6.dp.toPx() else 1.1.dp.toPx()
                                    drawRoundRect(
                                        color = ringColor,
                                        topLeft = Offset(left + ringWidth / 2f, top + ringWidth / 2f),
                                        size = Size(
                                            (cellW - ringWidth).coerceAtLeast(1f),
                                            (cellH - ringWidth).coerceAtLeast(1f)
                                        ),
                                        cornerRadius = corner,
                                        style = Stroke(width = ringWidth)
                                    )
                                }
                            }
                        }

                        // Graceful 1-tap permission pill when Usage Access is not yet granted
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

                    // 3. Whisper-quiet hairline hour anchors matching the active grid geometry
                    if (showAxisLabels) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val anchors = if (useTwoRows) {
                                listOf("AM 00–11", "PM 12–23")
                            } else {
                                listOf("00", "06", "12", "18", "24")
                            }
                            anchors.forEach { mark ->
                                Text(
                                    text = mark,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 9.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = secondaryInk.copy(alpha = 0.62f),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 5-step honest thermal scale mapping 0..60 consumed minutes in an hour to a calm-to-scorching tone:
 * - 0m: peaceful neutral cell
 * - 1..10m: muted warm sand (light glance)
 * - 11..25m: warm amber (noticeable drift)
 * - 26..45m: Braun Signal Orange (heavy screen pull)
 * - 46..60m: deep crimson (hour consumed by phone)
 */
internal fun heatColorForMinutes(
    minutes: Float,
    isDark: Boolean,
    emptyColor: Color,
    signalOrange: Color
): Color {
    val m = minutes.coerceIn(0f, 60f)
    if (m < 0.5f) return emptyColor
    return when {
        m <= 10f -> {
            val base = if (isDark) Color(0xFFD4A754) else Color(0xFFE5B55C)
            val t = ((m - 0.5f) / 9.5f).coerceIn(0f, 1f)
            base.copy(alpha = 0.42f + 0.34f * t)
        }
        m <= 25f -> {
            val base = if (isDark) Color(0xFFF59E0B) else Color(0xFFEA8A0C)
            val t = ((m - 10f) / 15f).coerceIn(0f, 1f)
            base.copy(alpha = 0.74f + 0.22f * t)
        }
        m <= 45f -> {
            val t = ((m - 25f) / 20f).coerceIn(0f, 1f)
            signalOrange.copy(alpha = 0.84f + 0.16f * t)
        }
        else -> {
            val base = if (isDark) Color(0xFFEF4444) else Color(0xFFDC2626)
            val t = ((m - 45f) / 15f).coerceIn(0f, 1f)
            base.copy(alpha = 0.90f + 0.10f * t)
        }
    }
}
