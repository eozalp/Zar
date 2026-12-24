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
        // 30 / 960 waking minutes = 3.125%
        assertEquals(3.125f, snapshot.wakingConsumedPercent, 0.02f)
        // 30 / 1440 full-day minutes = 2.0833%
        assertEquals(2.0833f, snapshot.dayConsumedPercent, 0.02f)
    }

    @Test
    fun clampsSessionStartedBeforeMidnightAndMergesOverlaps() {
        val dayStart = 1_700_000_000_000L
        // Starts 30m before midnight, runs to 00:40 -> only 00:00..00:40 counted
        val beforeMidnight = (dayStart - 30 * minuteMs) to (dayStart + 40 * minuteMs)
        // Overlapping duplicate 00:20..00:50 -> merged total is 50m (15 + 15 + 15 + 5)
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
        // 50 / 960 waking minutes = 5.208%
        assertEquals(5.208f, snapshot.wakingConsumedPercent, 0.02f)
    }

    @Test
    fun formatDurationCompactHandlesZeroMinutesAndHours() {
        assertEquals("0m", DigitalWellbeingMonitor.formatDurationCompact(0))
        assertEquals("42m", DigitalWellbeingMonitor.formatDurationCompact(42))
        assertEquals("2h", DigitalWellbeingMonitor.formatDurationCompact(120))
        assertEquals("2h 14m", DigitalWellbeingMonitor.formatDurationCompact(134))
    }
}
