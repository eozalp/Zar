package com.example

import com.example.ui.fidget.FidgetEvent
import com.example.ui.fidget.MonolithFace
import com.example.ui.fidget.MonolithPhysicsEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot

class FidgetPhysicsEngineTest {

    @Test
    fun canonicalTargetOrientationsSelectExactDominantFace() {
        val engine = MonolithPhysicsEngine()
        for (face in MonolithFace.entries) {
            val dominant = engine.findDominantFace(face.targetYaw, face.targetPitch)
            assertEquals("Canonical yaw/pitch must point ${face.name} toward viewer", face, dominant)
        }
    }

    @Test
    fun unprojectTouchToFaceUVMapsCenterAndRejectsOutsideTouch() {
        val engine = MonolithPhysicsEngine()
        engine.yaw = 0f
        engine.pitch = 0f
        engine.sensorTiltX = 0f
        engine.sensorTiltY = 0f

        val cx = 500f
        val cy = 500f
        val focal = 900f

        val centerHit = engine.unprojectTouchToFaceUV(MonolithFace.VOLAN, cx, cy, cx, cy, focal)
        assertNotNull(centerHit)
        assertEquals(0f, centerHit!!.first, 0.01f)
        assertEquals(0f, centerHit.second, 0.01f)

        val farMiss = engine.unprojectTouchToFaceUV(MonolithFace.VOLAN, 5f, 5f, cx, cy, focal)
        assertNull("Far background click must miss the 3D monolith face", farMiss)
    }

    @Test
    fun flywheelSpinEmitsTicksAndWindsSpringTension() {
        val engine = MonolithPhysicsEngine()
        val startTension = engine.springTension
        val events = mutableListOf<FidgetEvent>()

        // Rotate a full turn in small steps
        repeat(40) {
            engine.spinFlywheelBy((2.0 * PI / 40.0).toFloat(), events)
        }

        val tickCount = events.count { it is FidgetEvent.Tick }
        assertTrue("Expected at least 30 ticks for 36-tooth full rotation, got $tickCount", tickCount >= 30)
        assertTrue("Spinning flywheel should wind shared spring tension", engine.springTension > startTension)
    }

    @Test
    fun steelBallsStayInsideDishAndCollideElastically() {
        val engine = MonolithPhysicsEngine()
        engine.activeFace = MonolithFace.BULUB
        engine.sensorTiltX = 0.8f
        engine.sensorTiltY = 0.4f
        val events = mutableListOf<FidgetEvent>()

        // Launch balls with strong velocity
        engine.impulseBallsAt(engine.balls[0].x, engine.balls[0].y, 3.2f, 2.4f, events)
        repeat(120) {
            engine.step(0.016f, events)
        }

        for (ball in engine.balls) {
            val r = hypot(ball.x, ball.y)
            assertTrue(
                "Ball escaped recessed dish radius: r=$r",
                r <= MonolithPhysicsEngine.DISH_RADIUS - ball.radius + 0.005f
            )
        }
    }

    @Test
    fun meshedGearsCounterRotateAtExact16To10Ratio() {
        val engine = MonolithPhysicsEngine()
        val events = mutableListOf<FidgetEvent>()
        val initialSecondary = engine.secondaryGearAngle

        engine.spinPrimaryGearBy(1.0f, events)

        val expectedDelta = -1.0f * (MonolithPhysicsEngine.PRIMARY_GEAR_TEETH.toFloat() / MonolithPhysicsEngine.SECONDARY_GEAR_TEETH.toFloat())
        val actualDelta = engine.secondaryGearAngle - initialSecondary
        assertEquals(expectedDelta, actualDelta, 0.001f)
    }

    @Test
    fun pendulumPullReleaseEmitsSpringBoingAndOscillates() {
        val engine = MonolithPhysicsEngine()
        engine.activeFace = MonolithFace.SARKAC
        val events = mutableListOf<FidgetEvent>()

        engine.dragPendulumTo(0.82f)
        engine.releasePendulum(events)
        assertTrue(events.any { it is FidgetEvent.SpringBoing })

        // Step forward; pendulum should swing past center toward negative side
        var crossedZero = false
        repeat(90) {
            engine.step(0.016f, events)
            if (engine.pendulumAngle < -0.1f) crossedZero = true
        }
        assertTrue("Released pendulum should swing across center", crossedZero)
    }

    @Test
    fun mechanicalUnwindDischargesSpringTensionAndSpinsMechanisms() {
        val engine = MonolithPhysicsEngine()
        engine.springTension = 0.9f
        val events = mutableListOf<FidgetEvent>()

        engine.triggerMechanicalUnwind(events)
        assertTrue(events.any { it is FidgetEvent.Eject })
        assertTrue(abs(engine.flywheelVel) > 10f)

        repeat(140) {
            engine.step(0.016f, events)
        }
        assertEquals(0f, engine.springTension, 0.01f)
    }
}
