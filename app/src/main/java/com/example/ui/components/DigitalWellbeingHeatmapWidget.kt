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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
import com.example.system.MonthConsumptionSnapshot
import com.example.system.WeekConsumptionSnapshot
import com.example.system.WellbeingStatsSnapshot
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZarVisualStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.floor
import kotlin.math.roundToInt

private const val HISTORY_DAY_COUNT = 7 // Pages 0..6 = 6 days ago .. Today
private const val PAGE_TODAY = HISTORY_DAY_COUNT - 1 // Page 6 = Today
private const val PAGE_WEEK = PAGE_TODAY + 1         // Page 7 = Week
private const val PAGE_MONTH = PAGE_TODAY + 2        // Page 8 = Month
private const val PAGE_STATS = PAGE_TODAY + 3        // Page 9 = Stats
private const val TOTAL_PAGER_PAGES = PAGE_STATS + 1 // 10 pages

/**
 * Swipeable "Time Killed" Digital Wellbeing Heatmap Widget:
 * - Starts on Today (Page 6).
 * - Swipe right (pull from left) to browse previous days (Dün, 2 gün önce ... 6 gün önce) with full 96-block heatmaps.
 * - Swipe left from Today to glide seamlessly through HAFTA (Weeks) -> AY (Months) -> İST (Stats & Annual Life Cost).
 * - Inside Week & Month pages, quiet < / > steppers navigate previous weeks (up to 8) & previous months (up to 6).
 * - Zero fake data, zero idle battery polling: queries Android UsageStatsManager on Dispatchers.IO.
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
    val scope = rememberCoroutineScope()

    val pagerState = rememberPagerState(initialPage = PAGE_TODAY) { TOTAL_PAGER_PAGES }

    var refreshTrigger by remember { mutableIntStateOf(0) }
    var hasUsagePermission by remember { mutableStateOf(DigitalWellbeingMonitor.hasUsageAccess(context)) }
    var useFullDayBasis by remember { mutableStateOf(false) }

    var weekOffset by remember { mutableIntStateOf(0) }
    var monthOffset by remember { mutableIntStateOf(0) }

    val dayCache = remember { mutableStateMapOf<Int, DayConsumptionSnapshot>() }
    val weekCache = remember { mutableStateMapOf<Int, WeekConsumptionSnapshot>() }
    val monthCache = remember { mutableStateMapOf<Int, MonthConsumptionSnapshot>() }
    var statsSnapshot by remember { mutableStateOf<WellbeingStatsSnapshot?>(null) }

    // Refresh strictly on lifecycle resume & minute ticks while started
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

    // Tactile watch-gear tick whenever user swipes to a new page
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .drop(1)
            .collect { haptics.tick() }
    }

    // Refresh live Today + clear stale caches on ON_RESUME / minute tick
    LaunchedEffect(refreshTrigger) {
        val granted = DigitalWellbeingMonitor.hasUsageAccess(context)
        hasUsagePermission = granted
        dayCache[0] = DigitalWellbeingMonitor.queryDaySnapshot(context, 0)
        // Refresh current week/month/stats quietly if already viewed or granted
        if (granted) {
            dayCache.keys.filter { it > 0 }.toList().forEach { dayCache.remove(it) }
            weekCache.clear()
            monthCache.clear()
            statsSnapshot = null
        }
    }

    // Lazy-load whichever page or period offset is currently visible (plus neighbor day prefetch)
    LaunchedEffect(pagerState.currentPage, weekOffset, monthOffset, refreshTrigger, hasUsagePermission) {
        val page = pagerState.currentPage
        when {
            page <= PAGE_TODAY -> {
                val offset = (PAGE_TODAY - page).coerceIn(0, HISTORY_DAY_COUNT - 1)
                if (!dayCache.containsKey(offset)) {
                    dayCache[offset] = DigitalWellbeingMonitor.queryDaySnapshot(context, offset)
                }
                // Quietly prefetch adjacent past day so swiping back feels instantaneous
                val nextPast = offset + 1
                if (hasUsagePermission && nextPast < HISTORY_DAY_COUNT && !dayCache.containsKey(nextPast)) {
                    dayCache[nextPast] = DigitalWellbeingMonitor.queryDaySnapshot(context, nextPast)
                }
            }
            page == PAGE_WEEK -> {
                if (!weekCache.containsKey(weekOffset)) {
                    weekCache[weekOffset] = DigitalWellbeingMonitor.queryWeekSnapshot(context, weekOffset)
                }
            }
            page == PAGE_MONTH -> {
                if (!monthCache.containsKey(monthOffset)) {
                    monthCache[monthOffset] = DigitalWellbeingMonitor.queryMonthSnapshot(context, monthOffset)
                }
            }
            page == PAGE_STATS -> {
                if (statsSnapshot == null) {
                    statsSnapshot = DigitalWellbeingMonitor.queryStatsSnapshot(context)
                }
            }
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

    val isCompact = heightDp < 114
    val showBurnBar = heightDp >= 106
    val showFooterNav = heightDp >= 126

    Box(
        modifier = modifier
            .fillMaxSize()
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
                onLongClick = onLongPress
            )
            .padding(
                horizontal = 14.dp,
                vertical = if (isCompact) 7.dp else 10.dp
            )
            .testTag("wellbeing_heatmap_widget")
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(if (showFooterNav) 5.dp else 0.dp)
        ) {
            // Swipeable HorizontalPager (Previous Days 0..5 <- Today 6 -> Week 7 -> Month 8 -> Stats 9)
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !isEditing,
                beyondViewportPageCount = 1,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("wellbeing_pager")
            ) { page ->
                when {
                    page <= PAGE_TODAY -> {
                        val dayOffset = (PAGE_TODAY - page).coerceIn(0, HISTORY_DAY_COUNT - 1)
                        val daySnap = dayCache[dayOffset] ?: DayConsumptionSnapshot.noPermission(dayOffset)
                        WellbeingDayPage(
                            snapshot = daySnap,
                            useFullDayBasis = useFullDayBasis,
                            onToggleBasis = {
                                haptics.tick()
                                useFullDayBasis = !useFullDayBasis
                            },
                            isCompact = isCompact,
                            showBurnBar = showBurnBar,
                            isDarkSurface = isDarkSurface,
                            primaryInk = primaryInk,
                            mutedInk = mutedInk,
                            signalOrange = signalOrange,
                            scorchedCrimson = scorchedCrimson,
                            warmAmber = warmAmber,
                            isEditing = isEditing,
                            onLongPress = onLongPress,
                            haptics = haptics
                        )
                    }
                    page == PAGE_WEEK -> {
                        val weekSnap = weekCache[weekOffset] ?: DigitalWellbeingMonitor.buildWeekSnapshotFromDailyMinutes(
                            hasPermission = hasUsagePermission,
                            weekOffset = weekOffset,
                            rangeLabel = if (weekOffset == 0) "BU HAFTA" else "GEÇEN H.",
                            dayMinutes = List(7) { 0 },
                            dayDateLabels = List(7) { "" },
                            todayIndex = -1
                        )
                        WellbeingWeekPage(
                            snapshot = weekSnap,
                            isCompact = isCompact,
                            showBurnBar = showBurnBar,
                            isDarkSurface = isDarkSurface,
                            primaryInk = primaryInk,
                            mutedInk = mutedInk,
                            signalOrange = signalOrange,
                            scorchedCrimson = scorchedCrimson,
                            warmAmber = warmAmber,
                            isEditing = isEditing,
                            canStepBack = weekOffset < 7,
                            canStepForward = weekOffset > 0,
                            onStepBack = { weekOffset = (weekOffset + 1).coerceAtMost(7) },
                            onStepForward = { weekOffset = (weekOffset - 1).coerceAtLeast(0) },
                            onLongPress = onLongPress,
                            haptics = haptics
                        )
                    }
                    page == PAGE_MONTH -> {
                        val monthSnap = monthCache[monthOffset] ?: DigitalWellbeingMonitor.buildMonthSnapshotFromDailyMinutes(
                            hasPermission = hasUsagePermission,
                            monthOffset = monthOffset,
                            monthLabel = "AY",
                            daysInMonth = 30,
                            firstDayOfWeekOffset = 0,
                            dayMinutes = List(30) { 0 },
                            todayDayOfMonth = -1
                        )
                        WellbeingMonthPage(
                            snapshot = monthSnap,
                            isCompact = isCompact,
                            showBurnBar = showBurnBar,
                            isDarkSurface = isDarkSurface,
                            primaryInk = primaryInk,
                            mutedInk = mutedInk,
                            signalOrange = signalOrange,
                            scorchedCrimson = scorchedCrimson,
                            warmAmber = warmAmber,
                            isEditing = isEditing,
                            canStepBack = monthOffset < 5,
                            canStepForward = monthOffset > 0,
                            onStepBack = { monthOffset = (monthOffset + 1).coerceAtMost(5) },
                            onStepForward = { monthOffset = (monthOffset - 1).coerceAtLeast(0) },
                            onLongPress = onLongPress,
                            haptics = haptics
                        )
                    }
                    else -> {
                        val st = statsSnapshot ?: WellbeingStatsSnapshot(
                            hasPermission = hasUsagePermission,
                            dailyAverageMinutes = 0,
                            projectedWakingDaysPerYear = 0,
                            projectedFullDaysPerYear = 0,
                            topKillerAppName = null,
                            topKillerAppMinutes = 0,
                            peakAddictionHour = -1,
                            cleanDaysLast14 = 0,
                            trackedDaysCount = 0,
                            todayVsAvgDeltaPercent = null
                        )
                        WellbeingStatsPage(
                            stats = st,
                            isCompact = isCompact,
                            showBurnBar = showBurnBar,
                            isDarkSurface = isDarkSurface,
                            primaryInk = primaryInk,
                            mutedInk = mutedInk,
                            signalOrange = signalOrange,
                            scorchedCrimson = scorchedCrimson,
                            warmAmber = warmAmber
                        )
                    }
                }
            }

            // Whisper-quiet 14dp Braun swipe-position indicator (leaves maximum room for the thermal heatmap)
            if (showFooterNav) {
                val activeMode = when {
                    pagerState.currentPage <= PAGE_TODAY -> 0
                    pagerState.currentPage == PAGE_WEEK -> 1
                    pagerState.currentPage == PAGE_MONTH -> 2
                    else -> 3
                }
                val dayTrailLabel = if (pagerState.currentPage < PAGE_TODAY) {
                    val off = PAGE_TODAY - pagerState.currentPage
                    dayCache[off]?.dateLabel ?: if (off == 1) "DÜN" else "${off}G"
                } else {
                    null
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wellbeing_mode_rail"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val modes = listOf(
                        0 to (dayTrailLabel ?: "‹ GÜN"),
                        1 to "HAFTA",
                        2 to "AY",
                        3 to "İST"
                    )
                    modes.forEach { (idx, label) ->
                        val isActive = activeMode == idx
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.testTag("wellbeing_mode_$idx")
                        ) {
                            if (isActive) {
                                BraunIndicatorLed(
                                    isOn = true,
                                    activeColor = signalOrange,
                                    size = 4.5.dp
                                )
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 8.5.sp,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                    letterSpacing = 0.8.sp
                                ),
                                color = if (isActive) primaryInk else mutedInk.copy(alpha = 0.52f),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Graceful 1-tap Usage Access pill centered over the unlit widget when permission is not granted
        if (!hasUsagePermission) {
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
                    .align(Alignment.Center)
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
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WellbeingDayPage(
    snapshot: DayConsumptionSnapshot,
    useFullDayBasis: Boolean,
    onToggleBasis: () -> Unit,
    isCompact: Boolean,
    showBurnBar: Boolean,
    isDarkSurface: Boolean,
    primaryInk: Color,
    mutedInk: Color,
    signalOrange: Color,
    scorchedCrimson: Color,
    warmAmber: Color,
    isEditing: Boolean,
    onLongPress: () -> Unit,
    haptics: ZarHapticController
) {
    var inspectedHour by remember(snapshot.dayOffset) { mutableIntStateOf(-1) }
    LaunchedEffect(inspectedHour) {
        if (inspectedHour in 0..23) {
            delay(4_000L)
            inspectedHour = -1
        }
    }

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

    val heatmapDesc = stringResource(R.string.wellbeing_heatmap_desc)
    val toggleRatioDesc = stringResource(R.string.wellbeing_toggle_ratio_desc)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("wellbeing_day_page_${snapshot.dayOffset}"),
        verticalArrangement = Arrangement.spacedBy(if (isCompact) 5.dp else 8.dp)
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
                    !snapshot.hasPermission -> "0d"
                    inspectedHour in 0..23 -> {
                        val hrMins = snapshot.hourlyMinutes.getOrElse(inspectedHour) { 0f }.roundToInt()
                        if (snapshot.dayOffset == 0 && inspectedHour > snapshot.currentHour) "—" else "${hrMins}d"
                    }
                    else -> DigitalWellbeingMonitor.formatDurationCompact(snapshot.totalMinutesToday)
                }
                val heroTag = when {
                    !snapshot.hasPermission -> snapshot.dateLabel
                    inspectedHour in 0..23 -> String.format(Locale.US, "%02d:00", inspectedHour)
                    snapshot.dayOffset == 0 -> "ÖLDÜ"
                    else -> snapshot.dateLabel
                }

                Text(
                    text = heroValue,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (isCompact) 20.sp else 26.sp,
                        lineHeight = if (isCompact) 22.sp else 28.sp,
                        letterSpacing = (-0.9).sp,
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
                        fontSize = 8.5.sp,
                        letterSpacing = 1.0.sp,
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
                val basisTag = if (useFullDayBasis) "24S" else "16S"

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
                                if (!isEditing) onToggleBasis()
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
                                fontSize = if (isCompact) 17.sp else 22.sp,
                                lineHeight = if (isCompact) 19.sp else 24.sp,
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
            val cleanPastColor = if (isDarkSurface) Color.White.copy(alpha = 0.085f) else Color.Black.copy(alpha = 0.065f)
            val futureDotColor = if (isDarkSurface) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.17f)
            val activeRingColor = if (isDarkSurface) Color.White.copy(alpha = 0.86f) else Color.Black.copy(alpha = 0.72f)

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .semantics { contentDescription = heatmapDesc }
                    .pointerInput(snapshot.dayOffset) {
                        detectTapGestures(
                            onTap = { tapOffset ->
                                if (latestIsEditing || !latestSnapshot.hasPermission || !latestSnapshot.hasDetailedEvents) {
                                    return@detectTapGestures
                                }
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

                        if (!snapshot.hasPermission || !snapshot.hasDetailedEvents) {
                            drawCircle(
                                color = futureDotColor.copy(alpha = futureDotColor.alpha * 0.75f),
                                radius = (minOf(cellW, cellH) * 0.22f).coerceAtLeast(1.2f),
                                center = Offset(cx, cy)
                            )
                            continue
                        }

                        val isFuture = snapshot.dayOffset == 0 && qIndex > snapshot.currentQuarter
                        val mins = snapshot.quarterHourlyMinutes.getOrElse(qIndex) { 0f }

                        if (isFuture) {
                            drawCircle(
                                color = futureDotColor,
                                radius = (minOf(cellW, cellH) * 0.18f).coerceAtLeast(1.1f),
                                center = Offset(cx, cy)
                            )
                        } else if (mins < 0.5f) {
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

                        if (snapshot.dayOffset == 0 && qIndex == snapshot.currentQuarter) {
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

            if (snapshot.hasPermission && !snapshot.hasDetailedEvents && snapshot.dayOffset > 0) {
                Text(
                    text = "saatlik detay sistemde silindi",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 9.sp
                    ),
                    color = mutedInk.copy(alpha = 0.78f),
                    maxLines = 1
                )
            }
        }

        // 3. FUSED "PIECE OF DAY KILLED" BURN SLAB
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
                if (snapshot.dayOffset == 0) {
                    (snapshot.elapsedDayMinutes.toFloat() / DayConsumptionSnapshot.FULL_DAY_MINUTES)
                        .coerceIn(killedFraction, 1f)
                } else {
                    1f
                }
            } else {
                0f
            }

            FusedKilledBurnSlab(
                killedFraction = killedFraction,
                elapsedFraction = elapsedFraction,
                isDarkSurface = isDarkSurface,
                primaryInk = primaryInk,
                signalOrange = signalOrange,
                scorchedCrimson = scorchedCrimson,
                modifier = Modifier.testTag("wellbeing_killed_slab")
            )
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
