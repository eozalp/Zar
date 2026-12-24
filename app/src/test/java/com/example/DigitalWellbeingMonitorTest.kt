package com.example

import com.example.system.DigitalWellbeingMonitor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DigitalWellbeingMonitorTest {

    private val minuteMs = 60_000L
    private val hourMs = 3_600_000L

    @Test
    fun splitsCrossHourSessionAccuratelyIntoHourlyBuckets() {
        val dayStart = 1_700_000_000_000L
        // Session from 13:50 to 14:20 -> 10m in hour 13, 20m in hour 14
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
        assertEquals(10f, snapshot.hourlyMinutes[13], 0.01f)
        assertEquals(20f, snapshot.hourlyMinutes[14], 0.01f)
        assertEquals(0f, snapshot.hourlyMinutes[12], 0.01f)
        assertEquals(30, snapshot.totalMinutesToday)
        assertEquals(14, snapshot.peakHour)
        // 30 / 1440 = 2.0833%
        assertEquals(2.0833f, snapshot.dayConsumedPercent, 0.02f)
    }

    @Test
    fun clampsSessionStartedBeforeMidnightAndMergesOverlaps() {
        val dayStart = 1_700_000_000_000L
        // Session starts 30m before midnight and runs until 00:40 -> only 40m counted in hour 0
        val beforeMidnight = (dayStart - 30 * minuteMs) to (dayStart + 40 * minuteMs)
        // Overlapping duplicate inside hour 0 (00:20..00:50) -> merged total for hour 0 is 50m (not 70m)
        val overlapping = (dayStart + 20 * minuteMs) to (dayStart + 50 * minuteMs)
        val now = dayStart + 2 * hourMs

        val snapshot = DigitalWellbeingMonitor.buildSnapshotFromIntervals(
            intervals = listOf(beforeMidnight, overlapping),
            dayStartMs = dayStart,
            nowMs = now,
            currentHour = 2
        )

        assertEquals(50f, snapshot.hourlyMinutes[0], 0.01f)
        assertEquals(50, snapshot.totalMinutesToday)
        // 50 / 120 elapsed minutes = 41.67%
        assertEquals(41.67f, snapshot.elapsedConsumedPercent, 0.05f)
    }

    @Test
    fun formatDurationCompactHandlesZeroMinutesAndHours() {
        assertEquals("0m", DigitalWellbeingMonitor.formatDurationCompact(0))
        assertEquals("42m", DigitalWellbeingMonitor.formatDurationCompact(42))
        assertEquals("2h", DigitalWellbeingMonitor.formatDurationCompact(120))
        assertEquals("2h 14m", DigitalWellbeingMonitor.formatDurationCompact(134))
    }
}
