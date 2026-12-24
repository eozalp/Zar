package com.example.system

import android.Manifest
import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Immutable snapshot of a single day's real phone consumption at 15-minute resolution
 * (96 slices = 24h × 4) plus rolled-up 24 hourly buckets.
 */
@Immutable
data class DayConsumptionSnapshot(
    val hasPermission: Boolean,
    val dayOffset: Int = 0,
    val dateLabel: String = "BUGÜN",
    val hasDetailedEvents: Boolean = true,
    val quarterHourlyMinutes: List<Float>,
    val hourlyMinutes: List<Float>,
    val totalMinutesToday: Int,
    val currentHour: Int,
    val currentQuarter: Int,
    val elapsedDayMinutes: Int,
    val wakingConsumedPercent: Float,
    val dayConsumedPercent: Float,
    val peakHour: Int
) {
    companion object {
        const val WAKING_DAY_MINUTES = 960f // 16 conscious waking hours
        const val FULL_DAY_MINUTES = 1440f  // 24 total hours

        fun noPermission(
            dayOffset: Int = 0,
            currentHour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
            currentMinute: Int = Calendar.getInstance().get(Calendar.MINUTE)
        ): DayConsumptionSnapshot {
            val h = currentHour.coerceIn(0, 23)
            val q = if (dayOffset == 0) {
                (h * 4 + (currentMinute.coerceIn(0, 59) / 15)).coerceIn(0, 95)
            } else {
                95
            }
            return DayConsumptionSnapshot(
                hasPermission = false,
                dayOffset = dayOffset,
                dateLabel = if (dayOffset == 0) "BUGÜN" else if (dayOffset == 1) "DÜN" else "${dayOffset}G ÖNCE",
                hasDetailedEvents = false,
                quarterHourlyMinutes = List(96) { 0f },
                hourlyMinutes = List(24) { 0f },
                totalMinutesToday = 0,
                currentHour = if (dayOffset == 0) h else 23,
                currentQuarter = q,
                elapsedDayMinutes = if (dayOffset == 0) (h * 60 + currentMinute.coerceIn(0, 59)).coerceAtLeast(1) else 1440,
                wakingConsumedPercent = 0f,
                dayConsumedPercent = 0f,
                peakHour = -1
            )
        }
    }
}

@Immutable
data class DayBarPoint(
    val shortLabel: String,
    val fullDateLabel: String,
    val minutes: Int,
    val isToday: Boolean,
    val isFuture: Boolean
)

@Immutable
data class WeekConsumptionSnapshot(
    val hasPermission: Boolean,
    val weekOffset: Int,
    val rangeLabel: String,
    val days: List<DayBarPoint>,
    val totalMinutes: Int,
    val elapsedDaysCount: Int,
    val dailyAverageMinutes: Int,
    val wakingConsumedPercent: Float,
    val fullDayConsumedPercent: Float
)

@Immutable
data class MonthConsumptionSnapshot(
    val hasPermission: Boolean,
    val monthOffset: Int,
    val monthLabel: String,
    val daysInMonth: Int,
    val firstDayOfWeekOffset: Int, // 0 = Monday .. 6 = Sunday
    val dayMinutes: List<Int>,     // -1 for future days not yet lived
    val todayDayOfMonth: Int,      // 1..31, or -1 if past month
    val totalMinutes: Int,
    val elapsedDaysCount: Int,
    val wakingDaysKilled: Float,
    val wakingConsumedPercent: Float,
    val fullDayConsumedPercent: Float
)

@Immutable
data class WellbeingStatsSnapshot(
    val hasPermission: Boolean,
    val dailyAverageMinutes: Int,
    val projectedWakingDaysPerYear: Int,
    val projectedFullDaysPerYear: Int,
    val topKillerAppName: String?,
    val topKillerAppMinutes: Int,
    val peakAddictionHour: Int,
    val cleanDaysLast14: Int,
    val trackedDaysCount: Int,
    val todayVsAvgDeltaPercent: Int?
)

/**
 * Real Android UsageStatsManager engine for Zar's swipeable Digital Wellbeing widget.
 * - Day views (0..6 days back): precise UsageEvents 15-minute bucketing with INTERVAL_DAILY fallback.
 * - Week views (0..7 weeks back): real daily rollups + today's live UsageEvents accuracy.
 * - Month views (0..5 months back): real daily rollups (and monthly aggregate fallback for aged months).
 * - Stats view: 14-day real average, annual life-cost projection, real top time-killer app, peak hour, clean days.
 * Zero fake/simulated metrics; all OS queries execute on Dispatchers.IO.
 */
object DigitalWellbeingMonitor {

    private const val MS_PER_MINUTE = 60_000L
    private const val MS_PER_QUARTER = 15 * MS_PER_MINUTE
    private const val MS_PER_HOUR = 60 * MS_PER_MINUTE
    private const val MS_PER_DAY = 24 * MS_PER_HOUR
    private const val LOOKBACK_BEFORE_MIDNIGHT_MS = 2 * MS_PER_HOUR
    const val CLEAN_DAY_THRESHOLD_MINUTES = 120

    // Standard AOSP UsageEvents.Event constants (safe on minSdk 24..36 without NewApi warnings)
    private const val EVENT_ACTIVITY_RESUMED = 1
    private const val EVENT_ACTIVITY_PAUSED = 2
    private const val EVENT_SCREEN_NON_INTERACTIVE = 16
    private const val EVENT_KEYGUARD_SHOWN = 17
    private const val EVENT_ACTIVITY_STOPPED = 23
    private const val EVENT_DEVICE_SHUTDOWN = 26

    private val TURKISH_LOCALE = Locale.forLanguageTag("tr-TR")
    private val WEEKDAY_SHORT_TR = listOf("PZT", "SAL", "ÇAR", "PER", "CUM", "CMT", "PAZ")

    private val IGNORED_PACKAGES = setOf(
        "com.android.systemui",
        "android",
        "com.android.launcher",
        "com.android.launcher3",
        "com.google.android.apps.nexuslauncher",
        "com.sec.android.app.launcher"
    )

    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            }
        }.getOrDefault(AppOpsManager.MODE_ERRORED)

        return if (mode == AppOpsManager.MODE_DEFAULT) {
            context.checkCallingOrSelfPermission(Manifest.permission.PACKAGE_USAGE_STATS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            mode == AppOpsManager.MODE_ALLOWED
        }
    }

    fun openUsageAccessSettings(context: Context) {
        val packageIntent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching {
            context.startActivity(packageIntent)
            true
        }.getOrDefault(false)
        if (!launched) {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }
        }
    }

    suspend fun queryTodaySnapshot(context: Context): DayConsumptionSnapshot =
        queryDaySnapshot(context, dayOffset = 0)

    suspend fun queryDaySnapshot(context: Context, dayOffset: Int): DayConsumptionSnapshot =
        withContext(Dispatchers.IO) {
            val safeOffset = dayOffset.coerceIn(0, 13)
            val nowCal = Calendar.getInstance()
            val nowMs = nowCal.timeInMillis
            val currentHour = nowCal.get(Calendar.HOUR_OF_DAY).coerceIn(0, 23)
            val currentMinute = nowCal.get(Calendar.MINUTE).coerceIn(0, 59)

            if (!hasUsageAccess(context)) {
                return@withContext DayConsumptionSnapshot.noPermission(safeOffset, currentHour, currentMinute)
            }

            val dayStartCal = startOfDayCalendar(nowCal, -safeOffset)
            val dayStartMs = dayStartCal.timeInMillis
            val dayEndMs = if (safeOffset == 0) nowMs else (dayStartMs + MS_PER_DAY)
            val label = formatDayLabel(safeOffset, dayStartMs)

            val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return@withContext DayConsumptionSnapshot.noPermission(safeOffset, currentHour, currentMinute)

            val (intervals, _) = extractEventIntervals(
                usageStatsManager = usageStatsManager,
                ownPackage = context.packageName,
                queryStartMs = (dayStartMs - LOOKBACK_BEFORE_MIDNIGHT_MS).coerceAtLeast(0L),
                queryEndMs = dayEndMs
            )

            val snapshot = buildSnapshotFromIntervals(
                intervals = intervals,
                dayStartMs = dayStartMs,
                nowMs = dayEndMs,
                currentHour = if (safeOffset == 0) currentHour else 23,
                dayOffset = safeOffset,
                dateLabel = label,
                hasDetailedEvents = intervals.isNotEmpty() || safeOffset == 0
            )

            // Fallback to INTERVAL_DAILY aggregate if OEM purged raw UsageEvents for an older day
            if (safeOffset > 0 && snapshot.totalMinutesToday == 0) {
                val dailyMap = queryDailyTotalsByDayKey(usageStatsManager, context.packageName, dayStartMs, dayEndMs)
                val fallbackMins = dailyMap[dayKeyFor(dayStartMs)] ?: 0
                if (fallbackMins > 0) {
                    val wakingPct = (fallbackMins / DayConsumptionSnapshot.WAKING_DAY_MINUTES * 100f).coerceIn(0f, 100f)
                    val dayPct = (fallbackMins / DayConsumptionSnapshot.FULL_DAY_MINUTES * 100f).coerceIn(0f, 100f)
                    return@withContext snapshot.copy(
                        hasDetailedEvents = false,
                        totalMinutesToday = fallbackMins,
                        wakingConsumedPercent = wakingPct,
                        dayConsumedPercent = dayPct
                    )
                }
            }

            snapshot
        }

    suspend fun queryWeekSnapshot(context: Context, weekOffset: Int): WeekConsumptionSnapshot =
        withContext(Dispatchers.IO) {
            val safeOffset = weekOffset.coerceIn(0, 7)
            val nowCal = Calendar.getInstance()
            val todayStartMs = startOfDayCalendar(nowCal, 0).timeInMillis
            val nowMs = nowCal.timeInMillis

            // Align week to Monday .. Sunday
            val dow = nowCal.get(Calendar.DAY_OF_WEEK)
            val daysSinceMonday = (dow - Calendar.MONDAY + 7) % 7
            val mondayCal = startOfDayCalendar(nowCal, -(daysSinceMonday + safeOffset * 7))
            val weekStartMs = mondayCal.timeInMillis
            val weekEndMs = weekStartMs + 7 * MS_PER_DAY
            val rangeLabel = formatWeekRangeLabel(safeOffset, weekStartMs, weekEndMs - 1L)

            if (!hasUsageAccess(context)) {
                return@withContext buildWeekSnapshotFromDailyMinutes(
                    hasPermission = false,
                    weekOffset = safeOffset,
                    rangeLabel = rangeLabel,
                    dayMinutes = List(7) { 0 },
                    dayDateLabels = List(7) { i -> formatShortDate(weekStartMs + i * MS_PER_DAY) },
                    todayIndex = if (safeOffset == 0) daysSinceMonday else -1
                )
            }

            val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return@withContext buildWeekSnapshotFromDailyMinutes(
                    hasPermission = false,
                    weekOffset = safeOffset,
                    rangeLabel = rangeLabel,
                    dayMinutes = List(7) { 0 },
                    dayDateLabels = List(7) { i -> formatShortDate(weekStartMs + i * MS_PER_DAY) },
                    todayIndex = if (safeOffset == 0) daysSinceMonday else -1
                )

            val queryEnd = minOf(weekEndMs, nowMs)
            val dailyTotals = if (queryEnd > weekStartMs) {
                queryDailyTotalsByDayKey(usageStatsManager, context.packageName, weekStartMs, queryEnd)
            } else {
                emptyMap()
            }

            // Override recent days (including today) with exact UsageEvents totals where available
            val eventEnd = minOf(weekEndMs, nowMs)
            val eventDailyTotals = if (safeOffset <= 1 && eventEnd > weekStartMs) {
                queryEventDailyTotals(usageStatsManager, context.packageName, weekStartMs, eventEnd)
            } else {
                emptyMap()
            }

            val dayMins = MutableList(7) { i ->
                val dayMs = weekStartMs + i * MS_PER_DAY
                if (dayMs > todayStartMs) {
                    0
                } else {
                    val key = dayKeyFor(dayMs)
                    val evMins = eventDailyTotals[key]
                    val aggMins = dailyTotals[key] ?: 0
                    when {
                        evMins != null && evMins > 0 -> evMins
                        else -> aggMins
                    }
                }
            }
            val dateLabels = List(7) { i -> formatShortDate(weekStartMs + i * MS_PER_DAY) }

            buildWeekSnapshotFromDailyMinutes(
                hasPermission = true,
                weekOffset = safeOffset,
                rangeLabel = rangeLabel,
                dayMinutes = dayMins,
                dayDateLabels = dateLabels,
                todayIndex = if (safeOffset == 0) daysSinceMonday else -1
            )
        }

    suspend fun queryMonthSnapshot(context: Context, monthOffset: Int): MonthConsumptionSnapshot =
        withContext(Dispatchers.IO) {
            val safeOffset = monthOffset.coerceIn(0, 5)
            val nowCal = Calendar.getInstance()
            val todayDay = nowCal.get(Calendar.DAY_OF_MONTH)
            val nowMs = nowCal.timeInMillis

            val monthCal = (nowCal.clone() as Calendar).apply {
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                add(Calendar.MONTH, -safeOffset)
            }
            val monthStartMs = monthCal.timeInMillis
            val daysInMonth = monthCal.getActualMaximum(Calendar.DAY_OF_MONTH)
            val firstDow = (monthCal.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
            val nextMonthCal = (monthCal.clone() as Calendar).apply { add(Calendar.MONTH, 1) }
            val monthEndMs = nextMonthCal.timeInMillis
            val monthLabel = SimpleDateFormat("MMMM", TURKISH_LOCALE)
                .format(Date(monthStartMs))
                .uppercase(TURKISH_LOCALE)
            val todayDom = if (safeOffset == 0) todayDay else -1

            if (!hasUsageAccess(context)) {
                return@withContext buildMonthSnapshotFromDailyMinutes(
                    hasPermission = false,
                    monthOffset = safeOffset,
                    monthLabel = monthLabel,
                    daysInMonth = daysInMonth,
                    firstDayOfWeekOffset = firstDow,
                    dayMinutes = List(daysInMonth) { i -> if (safeOffset == 0 && (i + 1) > todayDay) -1 else 0 },
                    todayDayOfMonth = todayDom
                )
            }

            val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return@withContext buildMonthSnapshotFromDailyMinutes(
                    hasPermission = false,
                    monthOffset = safeOffset,
                    monthLabel = monthLabel,
                    daysInMonth = daysInMonth,
                    firstDayOfWeekOffset = firstDow,
                    dayMinutes = List(daysInMonth) { i -> if (safeOffset == 0 && (i + 1) > todayDay) -1 else 0 },
                    todayDayOfMonth = todayDom
                )

            val queryEnd = minOf(monthEndMs, nowMs)
            val dailyTotals = queryDailyTotalsByDayKey(usageStatsManager, context.packageName, monthStartMs, queryEnd)

            // Refine the last 7 days with exact UsageEvents so current month is razor-accurate
            val recentStart = maxOf(monthStartMs, startOfDayCalendar(nowCal, -6).timeInMillis)
            val recentEvents = if (safeOffset == 0 && queryEnd > recentStart) {
                queryEventDailyTotals(usageStatsManager, context.packageName, recentStart, queryEnd)
            } else {
                emptyMap()
            }

            val minutesPerDay = List(daysInMonth) { idx ->
                val dayNum = idx + 1
                if (safeOffset == 0 && dayNum > todayDay) {
                    -1
                } else {
                    val dayMs = monthStartMs + idx * MS_PER_DAY
                    val key = dayKeyFor(dayMs)
                    val ev = recentEvents[key]
                    val agg = dailyTotals[key] ?: 0
                    if (ev != null && ev > 0) ev else agg
                }
            }

            // If an older month had daily buckets aged out by OEM, fall back to INTERVAL_MONTHLY total
            var fallbackMonthlyTotal: Int? = null
            if (safeOffset > 0 && minutesPerDay.all { it <= 0 }) {
                val monthlyStats = runCatching {
                    usageStatsManager.queryUsageStats(UsageStatsManager.INTERVAL_MONTHLY, monthStartMs, monthEndMs)
                }.getOrDefault(emptyList())
                val sumMs = monthlyStats
                    .filter { it.packageName != context.packageName && it.packageName !in IGNORED_PACKAGES }
                    .filter { it.firstTimeStamp >= monthStartMs - MS_PER_DAY && it.firstTimeStamp < monthEndMs }
                    .sumOf { it.totalTimeInForeground }
                if (sumMs > 0L) {
                    fallbackMonthlyTotal = (sumMs / MS_PER_MINUTE).toInt()
                }
            }

            buildMonthSnapshotFromDailyMinutes(
                hasPermission = true,
                monthOffset = safeOffset,
                monthLabel = monthLabel,
                daysInMonth = daysInMonth,
                firstDayOfWeekOffset = firstDow,
                dayMinutes = minutesPerDay,
                todayDayOfMonth = todayDom,
                fallbackTotalMinutes = fallbackMonthlyTotal
            )
        }

    suspend fun queryStatsSnapshot(context: Context): WellbeingStatsSnapshot =
        withContext(Dispatchers.IO) {
            if (!hasUsageAccess(context)) {
                return@withContext WellbeingStatsSnapshot(
                    hasPermission = false,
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
            }

            val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return@withContext WellbeingStatsSnapshot(
                    hasPermission = false,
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

            val nowCal = Calendar.getInstance()
            val nowMs = nowCal.timeInMillis
            val start14Ms = startOfDayCalendar(nowCal, -13).timeInMillis
            val start7Ms = startOfDayCalendar(nowCal, -6).timeInMillis
            val todayStartMs = startOfDayCalendar(nowCal, 0).timeInMillis

            val dailyAgg = queryDailyTotalsByDayKey(usageStatsManager, context.packageName, start14Ms, nowMs)
            val (intervals7d, perPackageTodayMs) = extractEventIntervals(
                usageStatsManager = usageStatsManager,
                ownPackage = context.packageName,
                queryStartMs = start7Ms,
                queryEndMs = nowMs,
                perPackageStartFloorMs = todayStartMs
            )

            // Roll up 7-day events into daily totals + 24-hour distribution to locate peak addiction hour
            val eventDaily = HashMap<Int, Long>()
            val hourlyTotalsMs = LongArray(24)
            val scratchCal = Calendar.getInstance()
            for ((s, e) in intervals7d) {
                var cursor = s.coerceAtLeast(start7Ms)
                val end = e.coerceAtMost(nowMs)
                while (cursor < end) {
                    scratchCal.timeInMillis = cursor
                    val key = dayKeyFromCal(scratchCal)
                    val hr = scratchCal.get(Calendar.HOUR_OF_DAY).coerceIn(0, 23)
                    scratchCal.set(Calendar.MINUTE, 0)
                    scratchCal.set(Calendar.SECOND, 0)
                    scratchCal.set(Calendar.MILLISECOND, 0)
                    val nextHour = scratchCal.timeInMillis + MS_PER_HOUR
                    val segEnd = minOf(end, nextHour)
                    val delta = (segEnd - cursor).coerceAtLeast(0L)
                    eventDaily[key] = (eventDaily[key] ?: 0L) + delta
                    hourlyTotalsMs[hr] += delta
                    cursor = segEnd
                }
            }

            // Build 14 daily totals (index 0 = 13 days ago .. index 13 = today)
            val last14DaysMinutes = List(14) { idx ->
                val dayMs = start14Ms + idx * MS_PER_DAY
                val key = dayKeyFor(dayMs)
                val evMins = eventDaily[key]?.let { (it / MS_PER_MINUTE).toInt() }
                val aggMins = dailyAgg[key] ?: 0
                if (evMins != null && evMins > 0) evMins else aggMins
            }

            var peakHour = -1
            var peakMs = 0L
            for (h in 0 until 24) {
                if (hourlyTotalsMs[h] > peakMs) {
                    peakMs = hourlyTotalsMs[h]
                    peakHour = h
                }
            }

            // Resolve real top time-killer app today (fallback to 7-day aggregate if today is empty)
            val topPkgEntry = perPackageTodayMs.maxByOrNull { it.value }
            var topAppName: String? = null
            var topAppMins = 0
            if (topPkgEntry != null && topPkgEntry.value >= MS_PER_MINUTE) {
                topAppName = resolveAppLabel(context, topPkgEntry.key)
                topAppMins = (topPkgEntry.value / MS_PER_MINUTE).toInt()
            } else {
                val stats7 = runCatching {
                    usageStatsManager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start7Ms, nowMs)
                }.getOrDefault(emptyList())
                val grouped = HashMap<String, Long>()
                for (st in stats7) {
                    val pkg = st.packageName ?: continue
                    if (pkg == context.packageName || pkg in IGNORED_PACKAGES) continue
                    grouped[pkg] = (grouped[pkg] ?: 0L) + st.totalTimeInForeground
                }
                val best = grouped.maxByOrNull { it.value }
                if (best != null && best.value >= MS_PER_MINUTE) {
                    topAppName = resolveAppLabel(context, best.key)
                    topAppMins = (best.value / MS_PER_MINUTE).toInt()
                }
            }

            buildStatsSnapshot(
                hasPermission = true,
                last14DaysMinutes = last14DaysMinutes,
                todayMinutes = last14DaysMinutes.lastOrNull() ?: 0,
                peakAddictionHour = peakHour,
                topKillerAppName = topAppName,
                topKillerAppMinutes = topAppMins
            )
        }

    private fun extractEventIntervals(
        usageStatsManager: UsageStatsManager,
        ownPackage: String,
        queryStartMs: Long,
        queryEndMs: Long,
        perPackageStartFloorMs: Long = Long.MIN_VALUE
    ): Pair<List<Pair<Long, Long>>, Map<String, Long>> {
        val intervals = ArrayList<Pair<Long, Long>>(128)
        val perPackageMs = HashMap<String, Long>()

        runCatching {
            val events = usageStatsManager.queryEvents(queryStartMs, queryEndMs)
            val event = UsageEvents.Event()
            var activePackage: String? = null
            var activeStartMs: Long = -1L

            fun closeActive(endMs: Long) {
                val pkg = activePackage
                val start = activeStartMs
                if (pkg != null && start >= 0L && endMs > start) {
                    if (pkg != ownPackage && pkg !in IGNORED_PACKAGES) {
                        intervals.add(start to endMs)
                        val clampedStart = maxOf(start, perPackageStartFloorMs)
                        if (endMs > clampedStart) {
                            perPackageMs[pkg] = (perPackageMs[pkg] ?: 0L) + (endMs - clampedStart)
                        }
                    }
                }
                activePackage = null
                activeStartMs = -1L
            }

            while (events != null && events.hasNextEvent()) {
                events.getNextEvent(event)
                val ts = event.timeStamp
                val pkg = event.packageName
                when (event.eventType) {
                    EVENT_ACTIVITY_RESUMED -> {
                        if (activePackage != pkg) {
                            closeActive(ts)
                            activePackage = pkg
                            activeStartMs = ts
                        }
                    }
                    EVENT_ACTIVITY_PAUSED,
                    EVENT_ACTIVITY_STOPPED -> {
                        if (activePackage == pkg) {
                            closeActive(ts)
                        }
                    }
                    EVENT_SCREEN_NON_INTERACTIVE,
                    EVENT_KEYGUARD_SHOWN,
                    EVENT_DEVICE_SHUTDOWN -> {
                        closeActive(ts)
                    }
                }
            }
            closeActive(queryEndMs)
        }

        return intervals to perPackageMs
    }

    private fun queryEventDailyTotals(
        usageStatsManager: UsageStatsManager,
        ownPackage: String,
        startMs: Long,
        endMs: Long
    ): Map<Int, Int> {
        val (intervals, _) = extractEventIntervals(
            usageStatsManager = usageStatsManager,
            ownPackage = ownPackage,
            queryStartMs = (startMs - LOOKBACK_BEFORE_MIDNIGHT_MS).coerceAtLeast(0L),
            queryEndMs = endMs
        )
        val byDayMs = HashMap<Int, Long>()
        val cal = Calendar.getInstance()
        for ((s, e) in intervals) {
            var cursor = s.coerceAtLeast(startMs)
            val clampedEnd = e.coerceAtMost(endMs)
            while (cursor < clampedEnd) {
                cal.timeInMillis = cursor
                val key = dayKeyFromCal(cal)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val nextDay = cal.timeInMillis + MS_PER_DAY
                val segEnd = minOf(clampedEnd, nextDay)
                byDayMs[key] = (byDayMs[key] ?: 0L) + (segEnd - cursor).coerceAtLeast(0L)
                cursor = segEnd
            }
        }
        return byDayMs.mapValues { (_, ms) -> (ms / MS_PER_MINUTE).toInt().coerceIn(0, 1440) }
    }

    private fun queryDailyTotalsByDayKey(
        usageStatsManager: UsageStatsManager,
        ownPackage: String,
        startMs: Long,
        endMs: Long
    ): Map<Int, Int> {
        val stats = runCatching {
            usageStatsManager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startMs, endMs)
        }.getOrDefault(emptyList())
        if (stats.isEmpty()) return emptyMap()

        val totalsMs = HashMap<Int, Long>()
        for (st in stats) {
            val pkg = st.packageName ?: continue
            if (pkg == ownPackage || pkg in IGNORED_PACKAGES) continue
            val fg = st.totalTimeInForeground
            if (fg <= 0L) continue
            val anchorTs = if (st.firstTimeStamp >= startMs) st.firstTimeStamp else st.lastTimeStamp
            if (anchorTs < startMs || anchorTs > endMs) continue
            val key = dayKeyFor(anchorTs)
            totalsMs[key] = (totalsMs[key] ?: 0L) + fg
        }
        return totalsMs.mapValues { (_, ms) -> (ms / MS_PER_MINUTE).toInt().coerceIn(0, 1440) }
    }

    private fun resolveAppLabel(context: Context, packageName: String): String {
        return runCatching {
            val pm = context.packageManager
            val info = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(info).toString()
        }.getOrElse {
            packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        }
    }

    private fun startOfDayCalendar(reference: Calendar, dayDelta: Int): Calendar {
        return (reference.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, dayDelta)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }

    private fun dayKeyFor(timestampMs: Long): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMs }
        return dayKeyFromCal(cal)
    }

    private fun dayKeyFromCal(cal: Calendar): Int {
        return cal.get(Calendar.YEAR) * 10000 +
            (cal.get(Calendar.MONTH) + 1) * 100 +
            cal.get(Calendar.DAY_OF_MONTH)
    }

    private fun formatDayLabel(dayOffset: Int, dayStartMs: Long): String = when (dayOffset) {
        0 -> "BUGÜN"
        1 -> "DÜN"
        else -> SimpleDateFormat("d MMM", TURKISH_LOCALE)
            .format(Date(dayStartMs))
            .uppercase(TURKISH_LOCALE)
    }

    private fun formatShortDate(dayStartMs: Long): String =
        SimpleDateFormat("d MMM", TURKISH_LOCALE)
            .format(Date(dayStartMs))
            .uppercase(TURKISH_LOCALE)

    private fun formatWeekRangeLabel(weekOffset: Int, startMs: Long, endMs: Long): String = when (weekOffset) {
        0 -> "BU HAFTA"
        1 -> "GEÇEN H."
        else -> {
            val s = SimpleDateFormat("d", TURKISH_LOCALE).format(Date(startMs))
            val e = SimpleDateFormat("d MMM", TURKISH_LOCALE).format(Date(endMs)).uppercase(TURKISH_LOCALE)
            "$s–$e"
        }
    }

    /**
     * Pure deterministic helper: merges overlapping intervals, clamps them to [dayStartMs, nowMs],
     * and splits each interval precisely across 96 quarter-hour buckets (0..95, 0..15m each)
     * plus 24 hourly sums (0..60m each).
     */
    internal fun buildSnapshotFromIntervals(
        intervals: List<Pair<Long, Long>>,
        dayStartMs: Long,
        nowMs: Long,
        currentHour: Int,
        dayOffset: Int = 0,
        dateLabel: String = "BUGÜN",
        hasDetailedEvents: Boolean = true
    ): DayConsumptionSnapshot {
        val quarterMs = LongArray(96)
        val clampedEnd = nowMs.coerceAtLeast(dayStartMs)

        val normalized = intervals.mapNotNull { (rawStart, rawEnd) ->
            val s = rawStart.coerceAtLeast(dayStartMs)
            val e = rawEnd.coerceAtMost(clampedEnd)
            if (e > s) s to e else null
        }.sortedBy { it.first }

        val merged = ArrayList<Pair<Long, Long>>(normalized.size)
        for (interval in normalized) {
            if (merged.isEmpty()) {
                merged.add(interval)
            } else {
                val last = merged[merged.lastIndex]
                if (interval.first <= last.second) {
                    merged[merged.lastIndex] = last.first to maxOf(last.second, interval.second)
                } else {
                    merged.add(interval)
                }
            }
        }

        for ((start, end) in merged) {
            var cursor = start
            while (cursor < end) {
                val qIndex = ((cursor - dayStartMs) / MS_PER_QUARTER).toInt()
                if (qIndex !in 0..95) break
                val nextQuarterBoundary = dayStartMs + (qIndex + 1) * MS_PER_QUARTER
                val segEnd = minOf(end, nextQuarterBoundary)
                quarterMs[qIndex] = (quarterMs[qIndex] + (segEnd - cursor)).coerceAtMost(MS_PER_QUARTER)
                cursor = segEnd
            }
        }

        val quarterHourlyMinutes = List(96) { idx ->
            (quarterMs[idx].toFloat() / MS_PER_MINUTE.toFloat()).coerceIn(0f, 15f)
        }
        val hourlyMinutes = List(24) { h ->
            val base = h * 4
            (quarterHourlyMinutes[base] +
                quarterHourlyMinutes[base + 1] +
                quarterHourlyMinutes[base + 2] +
                quarterHourlyMinutes[base + 3]).coerceIn(0f, 60f)
        }

        val totalMinutesExact = quarterHourlyMinutes.sum()
        val totalMinutesInt = totalMinutesExact.roundToInt()
        val elapsedMinutes = ((clampedEnd - dayStartMs) / MS_PER_MINUTE).toInt().coerceIn(1, 1440)
        val currentQuarter = if (dayOffset == 0) {
            ((clampedEnd - dayStartMs) / MS_PER_QUARTER).toInt().coerceIn(0, 95)
        } else {
            95
        }

        val wakingPct = (totalMinutesExact / DayConsumptionSnapshot.WAKING_DAY_MINUTES * 100f).coerceIn(0f, 100f)
        val dayPct = (totalMinutesExact / DayConsumptionSnapshot.FULL_DAY_MINUTES * 100f).coerceIn(0f, 100f)

        var peakIdx = -1
        var peakVal = 0f
        hourlyMinutes.forEachIndexed { idx, mins ->
            if (mins > peakVal) {
                peakVal = mins
                peakIdx = idx
            }
        }

        return DayConsumptionSnapshot(
            hasPermission = true,
            dayOffset = dayOffset,
            dateLabel = dateLabel,
            hasDetailedEvents = hasDetailedEvents,
            quarterHourlyMinutes = quarterHourlyMinutes,
            hourlyMinutes = hourlyMinutes,
            totalMinutesToday = totalMinutesInt,
            currentHour = currentHour.coerceIn(0, 23),
            currentQuarter = currentQuarter,
            elapsedDayMinutes = elapsedMinutes,
            wakingConsumedPercent = wakingPct,
            dayConsumedPercent = dayPct,
            peakHour = peakIdx
        )
    }

    internal fun buildWeekSnapshotFromDailyMinutes(
        hasPermission: Boolean,
        weekOffset: Int,
        rangeLabel: String,
        dayMinutes: List<Int>,
        dayDateLabels: List<String>,
        todayIndex: Int
    ): WeekConsumptionSnapshot {
        val safeMins = List(7) { idx -> dayMinutes.getOrElse(idx) { 0 }.coerceAtLeast(0) }
        val days = List(7) { idx ->
            val isFuture = weekOffset == 0 && todayIndex in 0..6 && idx > todayIndex
            DayBarPoint(
                shortLabel = WEEKDAY_SHORT_TR[idx],
                fullDateLabel = dayDateLabels.getOrElse(idx) { WEEKDAY_SHORT_TR[idx] },
                minutes = if (isFuture) 0 else safeMins[idx],
                isToday = weekOffset == 0 && idx == todayIndex,
                isFuture = isFuture
            )
        }
        val elapsedDays = if (weekOffset == 0 && todayIndex in 0..6) (todayIndex + 1) else 7
        val total = days.sumOf { it.minutes }
        val avg = (total.toFloat() / elapsedDays.toFloat()).roundToInt()
        val wakingPct = (total.toFloat() / (elapsedDays * DayConsumptionSnapshot.WAKING_DAY_MINUTES) * 100f)
            .coerceIn(0f, 100f)
        val fullPct = (total.toFloat() / (elapsedDays * DayConsumptionSnapshot.FULL_DAY_MINUTES) * 100f)
            .coerceIn(0f, 100f)

        return WeekConsumptionSnapshot(
            hasPermission = hasPermission,
            weekOffset = weekOffset,
            rangeLabel = rangeLabel,
            days = days,
            totalMinutes = total,
            elapsedDaysCount = elapsedDays,
            dailyAverageMinutes = avg,
            wakingConsumedPercent = wakingPct,
            fullDayConsumedPercent = fullPct
        )
    }

    internal fun buildMonthSnapshotFromDailyMinutes(
        hasPermission: Boolean,
        monthOffset: Int,
        monthLabel: String,
        daysInMonth: Int,
        firstDayOfWeekOffset: Int,
        dayMinutes: List<Int>,
        todayDayOfMonth: Int,
        fallbackTotalMinutes: Int? = null
    ): MonthConsumptionSnapshot {
        val elapsedDays = if (monthOffset == 0 && todayDayOfMonth in 1..daysInMonth) todayDayOfMonth else daysInMonth
        val summed = dayMinutes.filter { it > 0 }.sum()
        val total = if (summed > 0) summed else (fallbackTotalMinutes ?: 0)
        val wakingDays = total.toFloat() / DayConsumptionSnapshot.WAKING_DAY_MINUTES
        val wakingPct = (total.toFloat() / (elapsedDays * DayConsumptionSnapshot.WAKING_DAY_MINUTES) * 100f)
            .coerceIn(0f, 100f)
        val fullPct = (total.toFloat() / (elapsedDays * DayConsumptionSnapshot.FULL_DAY_MINUTES) * 100f)
            .coerceIn(0f, 100f)

        return MonthConsumptionSnapshot(
            hasPermission = hasPermission,
            monthOffset = monthOffset,
            monthLabel = monthLabel,
            daysInMonth = daysInMonth,
            firstDayOfWeekOffset = firstDayOfWeekOffset.coerceIn(0, 6),
            dayMinutes = dayMinutes,
            todayDayOfMonth = todayDayOfMonth,
            totalMinutes = total,
            elapsedDaysCount = elapsedDays,
            wakingDaysKilled = wakingDays,
            wakingConsumedPercent = wakingPct,
            fullDayConsumedPercent = fullPct
        )
    }

    internal fun buildStatsSnapshot(
        hasPermission: Boolean,
        last14DaysMinutes: List<Int>,
        todayMinutes: Int,
        peakAddictionHour: Int,
        topKillerAppName: String?,
        topKillerAppMinutes: Int
    ): WellbeingStatsSnapshot {
        // Compute average across completed active days (or all days with data) so unused early days don't skew zero
        val activeDays = last14DaysMinutes.filter { it > 0 }
        val tracked = activeDays.size.coerceAtLeast(if (hasPermission && last14DaysMinutes.isNotEmpty()) 1 else 0)
        val avgMins = if (activeDays.isNotEmpty()) {
            (activeDays.sum().toFloat() / activeDays.size.toFloat()).roundToInt()
        } else {
            0
        }
        val wakingDaysYr = (avgMins * 365f / DayConsumptionSnapshot.WAKING_DAY_MINUTES).roundToInt()
        val fullDaysYr = (avgMins * 365f / DayConsumptionSnapshot.FULL_DAY_MINUTES).roundToInt()
        val cleanDays = last14DaysMinutes.count { it in 1 until CLEAN_DAY_THRESHOLD_MINUTES }
        val deltaPct = if (avgMins >= 15 && todayMinutes > 0) {
            (((todayMinutes - avgMins).toFloat() / avgMins.toFloat()) * 100f).roundToInt()
        } else {
            null
        }

        return WellbeingStatsSnapshot(
            hasPermission = hasPermission,
            dailyAverageMinutes = avgMins,
            projectedWakingDaysPerYear = wakingDaysYr,
            projectedFullDaysPerYear = fullDaysYr,
            topKillerAppName = topKillerAppName,
            topKillerAppMinutes = topKillerAppMinutes,
            peakAddictionHour = peakAddictionHour,
            cleanDaysLast14 = cleanDays,
            trackedDaysCount = tracked,
            todayVsAvgDeltaPercent = deltaPct
        )
    }

    fun formatDurationCompact(totalMinutes: Int): String {
        val safe = totalMinutes.coerceAtLeast(0)
        val hours = safe / 60
        val mins = safe % 60
        return when {
            hours > 0 && mins > 0 -> "${hours}s ${mins}d"
            hours > 0 -> "${hours}s"
            else -> "${mins}d"
        }
    }
}
