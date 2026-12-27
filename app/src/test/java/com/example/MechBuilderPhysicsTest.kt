package com.example

import com.example.ui.fidget.FidgetEvent
import com.example.ui.fidget.builder.BuiltInContraptions
import com.example.ui.fidget.builder.MechBlueprint
import com.example.ui.fidget.builder.MechContraptionStorage
import com.example.ui.fidget.builder.MechLinkSpec
import com.example.ui.fidget.builder.MechLinkType
import com.example.ui.fidget.builder.MechPartSpec
import com.example.ui.fidget.builder.MechPartType
import com.example.ui.fidget.builder.MechPhysicsWorld
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

class MechBuilderPhysicsTest {

    @Test
    fun allBuiltInContraptions_loadWithValidLinks_andRoundTripJson() {
        val encoded = MechContraptionStorage.encodeBlueprints(BuiltInContraptions.all)
        val decoded = MechContraptionStorage.decodeBlueprints(encoded)
        assertEquals(BuiltInContraptions.all.size, decoded.size)

        for (bp in decoded) {
            val world = MechPhysicsWorld(bp)
            assertEquals("Parts count mismatch for ${bp.id}", bp.parts.size, world.bodies.size)
            assertEquals("Links count mismatch for ${bp.id}", bp.links.size, world.links.size)
            val events = mutableListOf<FidgetEvent>()
            repeat(30) {
                world.step(0.016f, events)
            }
            for (b in world.bodies) {
                assertTrue("Body x NaN in ${bp.id}", b.x.isFinite())
                assertTrue("Body y NaN in ${bp.id}", b.y.isFinite())
                assertTrue("Body angle NaN in ${bp.id}", b.angle.isFinite())
            }
        }
    }

    @Test
    fun hookesLawSpring_pullsDisplacedSteelBallTowardPinAnchor() {
        val bp = MechBlueprint(
            id = "test_spring",
            name = "Spring Test",
            description = "Pin + Ball connected by Hooke's law spring",
            parts = listOf(
                MechPartSpec("pin", MechPartType.PIN_ANCHOR, x = 0.25f, y = 0.50f),
                MechPartSpec("ball", MechPartType.STEEL_BALL, x = 0.72f, y = 0.50f)
            ),
            links = listOf(
                MechLinkSpec("s1", "pin", "ball", MechLinkType.SPRING, restLength = 0.16f, stiffness = 48f)
            )
        )
        val world = MechPhysicsWorld(bp)
        world.gravityX = 0f
        world.gravityY = 0f
        val ball = world.bodyById("ball")!!
        val startDist = hypot(ball.x - 0.25f, ball.y - 0.50f)

        val events = mutableListOf<FidgetEvent>()
        repeat(20) { world.step(0.016f, events) }

        val endDist = hypot(ball.x - 0.25f, ball.y - 0.50f)
        assertTrue("Spring should pull ball closer ($endDist < $startDist)", endDist < startDist - 0.05f)
        assertTrue("Ball velocity should point toward anchor (vx=${ball.vx})", ball.vx < -0.1f)
    }

    @Test
    fun autoMeshingGears_driveAdjacentGearInOppositeDirection() {
        val bp = MechBlueprint(
            id = "test_gears",
            name = "Gear Train",
            description = "Two meshed gears",
            parts = listOf(
                MechPartSpec("g1", MechPartType.GEAR_WHEEL, x = 0.35f, y = 0.50f, radius = 0.10f, motorEnabled = true, motorSpeed = 3.5f),
                MechPartSpec("g2", MechPartType.GEAR_WHEEL, x = 0.55f, y = 0.50f, radius = 0.10f, motorEnabled = false)
            ),
            links = emptyList()
        )
        val world = MechPhysicsWorld(bp)
        assertEquals(1, world.findMeshedGearPairs().size)

        val events = mutableListOf<FidgetEvent>()
        repeat(35) { world.step(0.016f, events) }

        val g1 = world.bodyById("g1")!!
        val g2 = world.bodyById("g2")!!
        assertTrue("Motorized gear should spin positively (g1=${g1.angularVel})", g1.angularVel > 1.5f)
        assertTrue("Meshed gear should spin oppositely (g2=${g2.angularVel})", g2.angularVel < -1.5f)
    }

    @Test
    fun buttonSignalWire_firesPistonAndLaunchesSteelBall() {
        val world = MechPhysicsWorld(BuiltInContraptions.catapultBell)
        val btn = world.bodyById("btn1")!!
        val ball = world.bodyById("bal1")!!
        val events = mutableListOf<FidgetEvent>()

        world.actuateButton(btn, events)

        assertTrue("Button should emit TapeKey", events.any { it is FidgetEvent.TapeKey })
        assertTrue("Piston should emit SpringBoing", events.any { it is FidgetEvent.SpringBoing })
        assertTrue("Ball should receive strong upward-right launch impulse (vy=${ball.vy})", ball.vy < -1.0f)
        assertTrue("Signal wire should illuminate pulse", world.links.first { it.spec.id == "lnk1" }.signalPulse > 0.9f)
    }

    @Test
    fun fallingBall_transfersRotationalTorqueToLever_andRingsBell() {
        val bp = MechBlueprint(
            id = "test_lever_bell",
            name = "Lever & Bell",
            description = "Ball drops on lever right tip and strikes bell",
            parts = listOf(
                MechPartSpec("ball", MechPartType.STEEL_BALL, x = 0.62f, y = 0.38f),
                MechPartSpec("lever", MechPartType.LEVER, x = 0.50f, y = 0.52f, angleRad = 0f, length = 0.34f),
                MechPartSpec("bell", MechPartType.BUMPER_BELL, x = 0.62f, y = 0.72f)
            ),
            links = emptyList()
        )
        val world = MechPhysicsWorld(bp)
        val lever = world.bodyById("lever")!!
        val events = mutableListOf<FidgetEvent>()

        repeat(45) { world.step(0.016f, events) }

        assertTrue("Lever should rotate from ball impact torque (angle=${lever.angle})", abs(lever.angle) > 0.04f)
        assertTrue("Collision should emit tactile BallClink", events.any { it is FidgetEvent.BallClink })

        // Verify direct bell ring emits harmonic SynthNote
        val bell = world.bodyById("bell")!!
        val bellEvents = mutableListOf<FidgetEvent>()
        world.ringBell(bell, bellEvents)
        assertTrue("Bell should emit SynthNote", bellEvents.any { it is FidgetEvent.SynthNote })
    }

    @Test
    fun montageEditOperations_addMoveRotateLinkDuplicateDeleteAndUndo() {
        val world = MechPhysicsWorld(BuiltInContraptions.blankBoard)
        val events = mutableListOf<FidgetEvent>()

        val g1 = world.addPart(MechPartType.GEAR_WHEEL, 0.32f, 0.50f, events)
        val g2 = world.addPart(MechPartType.GEAR_WHEEL, 0.54f, 0.50f, events)
        assertEquals(2, world.bodies.size)

        // Magnetic gear mesh snap should put g1 and g2 in meshed tolerance
        world.movePart(g2.spec.id, g1.spec.x + g1.spec.radius + g2.spec.radius + 0.015f, g1.spec.y)
        assertEquals(1, world.findMeshedGearPairs().size)

        val link = world.addLink(g1.spec.id, g2.spec.id, MechLinkType.SPRING, events)
        assertNotNull(link)
        assertEquals(1, world.links.size)

        val dup = world.duplicatePart(g1.spec.id, events)
        assertNotNull(dup)
        assertEquals(3, world.bodies.size)

        world.rotatePart(dup!!.spec.id, 15f, events)
        assertTrue("Rotation should update spec angle", abs(dup.spec.angleRad) > 0.2f)

        world.deletePart(dup.spec.id, events)
        assertEquals(2, world.bodies.size)

        assertTrue(world.undo(events))
        assertEquals(3, world.bodies.size)
    }
}
