package com.example

import com.example.system.DigitalWellbeingMonitor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DigitalWellbeingMonitorTest {

    private val minuteMs = 60_000L
    private val hourMs = 3_600_000L

    @Test
    fun splitsCrossHourSessionAccuratelyIntoQuarterAndHourlyBuckets() {
        val dayStart = 1_700_000_000_000L
        // Session from 13:50 to 14:20 -> 10m in 13:45 (q=55), 15m in 14:00 (q=56), 5m in 14:15 (q=57)
        val start = dayStart + 13 * hourMs + 50 * minuteMs
        val end = dayStart + 14 * hourMs + 20 * minuteMs
        val now = dayStart + 15 * hourMs

        val snapshot = DigitalWellbeingMonitor.buildSnapshotFromIntervals(
            intervals = listOf(start to end),
            dayStartMs = dayStart,
            nowMs = now,
            currentHour = 15
        )

        assertTrue(snapshot.hasPermission)
        assertEquals(96, snapshot.quarterHourlyMinutes.size)
        assertEquals(10f, snapshot.quarterHourlyMinutes[13 * 4 + 3], 0.01f)
        assertEquals(15f, snapshot.quarterHourlyMinutes[14 * 4 + 0], 0.01f)
        assertEquals(5f, snapshot.quarterHourlyMinutes[14 * 4 + 1], 0.01f)
        assertEquals(10f, snapshot.hourlyMinutes[13], 0.01f)
        assertEquals(20f, snapshot.hourlyMinutes[14], 0.01f)
        assertEquals(30, snapshot.totalMinutesToday)
        assertEquals(14, snapshot.peakHour)
        assertEquals(3.125f, snapshot.wakingConsumedPercent, 0.02f)
        assertEquals(2.0833f, snapshot.dayConsumedPercent, 0.02f)
    }

    @Test
    fun clampsSessionStartedBeforeMidnightAndMergesOverlaps() {
        val dayStart = 1_700_000_000_000L
        val beforeMidnight = (dayStart - 30 * minuteMs) to (dayStart + 40 * minuteMs)
        val overlapping = (dayStart + 20 * minuteMs) to (dayStart + 50 * minuteMs)
        val now = dayStart + 2 * hourMs

        val snapshot = DigitalWellbeingMonitor.buildSnapshotFromIntervals(
            intervals = listOf(beforeMidnight, overlapping),
            dayStartMs = dayStart,
            nowMs = now,
            currentHour = 2
        )

        assertEquals(15f, snapshot.quarterHourlyMinutes[0], 0.01f)
        assertEquals(15f, snapshot.quarterHourlyMinutes[1], 0.01f)
        assertEquals(15f, snapshot.quarterHourlyMinutes[2], 0.01f)
        assertEquals(5f, snapshot.quarterHourlyMinutes[3], 0.01f)
        assertEquals(50f, snapshot.hourlyMinutes[0], 0.01f)
        assertEquals(50, snapshot.totalMinutesToday)
        assertEquals(5.208f, snapshot.wakingConsumedPercent, 0.02f)
    }

    @Test
    fun buildsWeekSnapshotWithElapsedDaysAndWakingShare() {
        val week = DigitalWellbeingMonitor.buildWeekSnapshotFromDailyMinutes(
            hasPermission = true,
            weekOffset = 0,
            rangeLabel = "BU HAFTA",
            dayMinutes = listOf(180, 240, 300, 120, 0, 0, 0),
            dayDateLabels = listOf("21 ARA", "22 ARA", "23 ARA", "24 ARA", "25 ARA", "26 ARA", "27 ARA"),
            todayIndex = 3
        )

        assertEquals(4, week.elapsedDaysCount)
        assertEquals(840, week.totalMinutes)
        assertEquals(210, week.dailyAverageMinutes)
        assertTrue(week.days[3].isToday)
        assertTrue(week.days[4].isFuture)
        // 840 / (4 * 960) = 21.875%
        assertEquals(21.875f, week.wakingConsumedPercent, 0.05f)
    }

    @Test
    fun buildsMonthAndStatsSnapshotsWithAnnualProjectionAndCleanDays() {
        val month = DigitalWellbeingMonitor.buildMonthSnapshotFromDailyMinutes(
            hasPermission = true,
            monthOffset = 1,
            monthLabel = "KASIM",
            daysInMonth = 30,
            firstDayOfWeekOffset = 5,
            dayMinutes = List(30) { 192 }, // 192m/day * 30 = 5760m = 6.0 waking days killed!
            todayDayOfMonth = -1
        )
        assertEquals(5760, month.totalMinutes)
        assertEquals(6.0f, month.wakingDaysKilled, 0.01f)
        assertEquals(20.0f, month.wakingConsumedPercent, 0.05f)

        val stats = DigitalWellbeingMonitor.buildStatsSnapshot(
            hasPermission = true,
            last14DaysMinutes = listOf(90, 110, 240, 240, 240, 240, 240, 240, 240, 240, 240, 240, 240, 240),
            todayMinutes = 240,
            peakAddictionHour = 22,
            topKillerAppName = "Instagram",
            topKillerAppMinutes = 95
        )
        assertEquals(2, stats.cleanDaysLast14)
        assertEquals(22, stats.peakAddictionHour)
        assertEquals("Instagram", stats.topKillerAppName)
        assertTrue(stats.projectedWakingDaysPerYear in 75..90)
    }

    @Test
    fun formatDurationCompactUsesTurkishShortUnits() {
        assertEquals("0d", DigitalWellbeingMonitor.formatDurationCompact(0))
        assertEquals("42d", DigitalWellbeingMonitor.formatDurationCompact(42))
        assertEquals("2s", DigitalWellbeingMonitor.formatDurationCompact(120))
        assertEquals("2s 14d", DigitalWellbeingMonitor.formatDurationCompact(134))
    }
}
