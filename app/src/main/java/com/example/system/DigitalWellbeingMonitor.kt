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
import java.util.Calendar
import kotlin.math.roundToInt

/**
 * Immutable snapshot of today's real phone consumption broken down into 24 hourly buckets (0..23).
 * Excludes the launcher itself and system UI so the metric reflects actual app-addiction screen time.
 */
@Immutable
data class DayConsumptionSnapshot(
    val hasPermission: Boolean,
    val hourlyMinutes: List<Float>,
    val totalMinutesToday: Int,
    val currentHour: Int,
    val elapsedDayMinutes: Int,
    val dayConsumedPercent: Float,
    val elapsedConsumedPercent: Float,
    val peakHour: Int
) {
    companion object {
        fun noPermission(currentHour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): DayConsumptionSnapshot =
            DayConsumptionSnapshot(
                hasPermission = false,
                hourlyMinutes = List(24) { 0f },
                totalMinutesToday = 0,
                currentHour = currentHour.coerceIn(0, 23),
                elapsedDayMinutes = ((currentHour.coerceIn(0, 23)) * 60).coerceAtLeast(1),
                dayConsumedPercent = 0f,
                elapsedConsumedPercent = 0f,
                peakHour = -1
            )
    }
}

/**
 * Real Android UsageStatsManager reader for Zar's minimalist Digital Wellbeing heatmap widget.
 * Zero fake/simulated metrics: reads actual OS UsageEvents on Dispatchers.IO.
 */
object DigitalWellbeingMonitor {

    private const val MINUTES_PER_DAY = 1440f
    private const val MS_PER_MINUTE = 60_000L
    private const val MS_PER_HOUR = 3_600_000L
    private const val LOOKBACK_BEFORE_MIDNIGHT_MS = 2 * MS_PER_HOUR

    // Standard AOSP UsageEvents.Event constants (safe on minSdk 24..36 without NewApi warnings)
    private const val EVENT_ACTIVITY_RESUMED = 1       // MOVE_TO_FOREGROUND / ACTIVITY_RESUMED
    private const val EVENT_ACTIVITY_PAUSED = 2        // MOVE_TO_BACKGROUND / ACTIVITY_PAUSED
    private const val EVENT_SCREEN_NON_INTERACTIVE = 16
    private const val EVENT_KEYGUARD_SHOWN = 17
    private const val EVENT_ACTIVITY_STOPPED = 23
    private const val EVENT_DEVICE_SHUTDOWN = 26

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

    suspend fun queryTodaySnapshot(context: Context): DayConsumptionSnapshot = withContext(Dispatchers.IO) {
        val nowCalendar = Calendar.getInstance()
        val nowMs = nowCalendar.timeInMillis
        val currentHour = nowCalendar.get(Calendar.HOUR_OF_DAY).coerceIn(0, 23)

        if (!hasUsageAccess(context)) {
            return@withContext DayConsumptionSnapshot.noPermission(currentHour)
        }

        val dayStartCalendar = (nowCalendar.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val dayStartMs = dayStartCalendar.timeInMillis
        val queryStartMs = (dayStartMs - LOOKBACK_BEFORE_MIDNIGHT_MS).coerceAtLeast(0L)

        val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return@withContext DayConsumptionSnapshot.noPermission(currentHour)

        val ownPackage = context.packageName
        val intervals = ArrayList<Pair<Long, Long>>(64)

        runCatching {
            val events = usageStatsManager.queryEvents(queryStartMs, nowMs)
            val event = UsageEvents.Event()
            var activePackage: String? = null
            var activeStartMs: Long = -1L

            fun closeActive(endMs: Long) {
                val pkg = activePackage
                val start = activeStartMs
                if (pkg != null && start >= 0L && endMs > start) {
                    if (pkg != ownPackage && pkg !in IGNORED_PACKAGES) {
                        intervals.add(start to endMs)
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
            // Close any session still active right now (e.g., user just returned from an app)
            closeActive(nowMs)
        }

        buildSnapshotFromIntervals(
            intervals = intervals,
            dayStartMs = dayStartMs,
            nowMs = nowMs,
            currentHour = currentHour
        )
    }

    /**
     * Pure deterministic helper: merges overlapping intervals, clamps them to [dayStartMs, nowMs],
     * and splits each interval precisely across 24 hourly buckets (0..23), clamping each hour to 60m.
     */
    internal fun buildSnapshotFromIntervals(
        intervals: List<Pair<Long, Long>>,
        dayStartMs: Long,
        nowMs: Long,
        currentHour: Int
    ): DayConsumptionSnapshot {
        val hourlyMs = LongArray(24)
        val clampedEnd = nowMs.coerceAtLeast(dayStartMs)

        // Clamp to today's window and sort/merge any overlapping intervals so we never double-count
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
                val hourIndex = ((cursor - dayStartMs) / MS_PER_HOUR).toInt()
                if (hourIndex !in 0..23) break
                val nextHourBoundary = dayStartMs + (hourIndex + 1) * MS_PER_HOUR
                val segEnd = minOf(end, nextHourBoundary)
                hourlyMs[hourIndex] = (hourlyMs[hourIndex] + (segEnd - cursor)).coerceAtMost(MS_PER_HOUR)
                cursor = segEnd
            }
        }

        val hourlyMinutes = List(24) { idx ->
            (hourlyMs[idx].toFloat() / MS_PER_MINUTE.toFloat()).coerceIn(0f, 60f)
        }
        val totalMinutesExact = hourlyMinutes.sum()
        val totalMinutesInt = totalMinutesExact.roundToInt()
        val elapsedMinutes = ((clampedEnd - dayStartMs) / MS_PER_MINUTE).toInt().coerceIn(1, 1440)
        val dayPct = (totalMinutesExact / MINUTES_PER_DAY * 100f).coerceIn(0f, 100f)
        val elapsedPct = (totalMinutesExact / elapsedMinutes.toFloat() * 100f).coerceIn(0f, 100f)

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
            hourlyMinutes = hourlyMinutes,
            totalMinutesToday = totalMinutesInt,
            currentHour = currentHour.coerceIn(0, 23),
            elapsedDayMinutes = elapsedMinutes,
            dayConsumedPercent = dayPct,
            elapsedConsumedPercent = elapsedPct,
            peakHour = peakIdx
        )
    }

    fun formatDurationCompact(totalMinutes: Int): String {
        val safe = totalMinutes.coerceAtLeast(0)
        val hours = safe / 60
        val mins = safe % 60
        return when {
            hours > 0 && mins > 0 -> "${hours}h ${mins}m"
            hours > 0 -> "${hours}h"
            else -> "${mins}m"
        }
    }
}
