package com.example

import androidx.compose.ui.geometry.Offset
import com.example.ui.components.ZarKinematics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ZarKinematicsTest {

    @Test
    fun rubberBand_isLinearInsideLimitAndAsymptoticBeyond() {
        assertEquals(50f, ZarKinematics.rubberBand(50f, limit = 100f), 0.001f)
        assertEquals(-100f, ZarKinematics.rubberBand(-100f, limit = 100f), 0.001f)

        val slightOver = ZarKinematics.rubberBand(140f, limit = 100f, overshootAllowance = 40f)
        val hugeOver = ZarKinematics.rubberBand(5000f, limit = 100f, overshootAllowance = 40f)
        assertTrue(slightOver > 100f && slightOver < 140f)
        assertTrue(hugeOver > slightOver && hugeOver < 140f)
    }

    @Test
    fun rubberBandRange_respectsAsymmetricBounds() {
        assertEquals(-60f, ZarKinematics.rubberBandRange(-60f, minLimit = -120f, maxLimit = 0f), 0.001f)
        val pastMin = ZarKinematics.rubberBandRange(-300f, minLimit = -120f, maxLimit = 0f, overshootPx = 40f)
        assertTrue(pastMin < -120f && pastMin > -160f)

        val pastZero = ZarKinematics.rubberBandRange(200f, minLimit = -120f, maxLimit = 0f, overshootPx = 40f)
        assertTrue(pastZero > 0f && pastZero < 15f)
    }

    @Test
    fun projectCoastOffset_projectsBallisticEndpointAndCapsThrow() {
        val calm = ZarKinematics.projectCoastOffset(
            position = Offset(100f, 200f),
            velocityPxPerSec = Offset(20f, -15f),
            friction = 5f
        )
        assertEquals(Offset(100f, 200f), calm)

        val thrown = ZarKinematics.projectCoastOffset(
            position = Offset(100f, 200f),
            velocityPxPerSec = Offset(1000f, -500f),
            friction = 5f,
            maxThrowPx = 400f
        )
        assertEquals(300f, thrown.x, 0.01f)
        assertEquals(100f, thrown.y, 0.01f)

        val capped = ZarKinematics.projectCoastOffset(
            position = Offset.Zero,
            velocityPxPerSec = Offset(9000f, -9000f),
            friction = 5f,
            maxThrowPx = 400f
        )
        assertEquals(400f, capped.x, 0.01f)
        assertEquals(-400f, capped.y, 0.01f)
    }

    @Test
    fun shouldTriggerDirectionalFlick_supportsBothDistanceAndFastVelocityFlick() {
        // Slow drag past distance threshold triggers
        assertTrue(
            ZarKinematics.shouldTriggerDirectionalFlick(
                displacementPx = -90f,
                velocityPxPerSec = -100f,
                direction = -1,
                distanceThresholdPx = 80f,
                velocityThresholdPxPerSec = 700f
            )
        )
        // Fast short flick triggers even below distance threshold
        assertTrue(
            ZarKinematics.shouldTriggerDirectionalFlick(
                displacementPx = -32f,
                velocityPxPerSec = -950f,
                direction = -1,
                distanceThresholdPx = 80f,
                velocityThresholdPxPerSec = 700f
            )
        )
        // Tiny accidental tap jitter does NOT trigger even with velocity spike
        assertFalse(
            ZarKinematics.shouldTriggerDirectionalFlick(
                displacementPx = -8f,
                velocityPxPerSec = -1200f,
                direction = -1,
                distanceThresholdPx = 80f,
                velocityThresholdPxPerSec = 700f
            )
        )
        // Opposite velocity direction does NOT trigger
        assertFalse(
            ZarKinematics.shouldTriggerDirectionalFlick(
                displacementPx = -35f,
                velocityPxPerSec = +900f,
                direction = -1,
                distanceThresholdPx = 80f,
                velocityThresholdPxPerSec = 700f
            )
        )
    }

    @Test
    fun computeFlywheelCoastDistance_ignoresSlowReleaseAndCoastsOnFlick() {
        assertEquals(0f, ZarKinematics.computeFlywheelCoastDistancePx(90f), 0.001f)
        val coast = ZarKinematics.computeFlywheelCoastDistancePx(1260f, friction = 4.2f)
        assertEquals(300f, coast, 0.01f)
    }
}
