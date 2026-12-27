package com.example

import com.example.system.HomeWidgetEntry
import com.example.ui.components.HapticStrength
import com.example.ui.fidget.FidgetEvent
import com.example.ui.fidget.MONOLITH_MECHANICAL_CATALOG
import com.example.ui.fidget.MechTaxonomyCategory
import com.example.ui.fidget.MonolithBank
import com.example.ui.fidget.MonolithFace
import com.example.ui.fidget.MonolithFinish
import com.example.ui.fidget.MonolithPhysicsEngine
import com.example.ui.fidget.descriptorFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test
    fun bankBDescriptorsCoverAllSixOyunFaces() {
        val codes = MonolithFace.entries.map { it.descriptorFor(MonolithBank.BANK_B).code }
        assertEquals(listOf("07", "08", "09", "10", "11", "12"), codes)
    }

    @Test
    fun bankBDiceRollEmitsClacksAndSettlesInValidRange() {
        val engine = MonolithPhysicsEngine()
        val events = mutableListOf<FidgetEvent>()
        engine.switchBank(MonolithBank.BANK_B, events)
        engine.activeFace = MonolithFace.VOLAN

        engine.bankB.rollDice(events)
        assertTrue(events.any { it is FidgetEvent.DiceClack })
        assertTrue(engine.bankB.diceRollTimer > 0f)

        repeat(50) {
            engine.step(0.016f, events)
        }
        assertEquals(0f, engine.bankB.diceRollTimer, 0.001f)
        assertTrue(engine.bankB.die1 in 1..6)
        assertTrue(engine.bankB.die2 in 1..6)
    }

    @Test
    fun bankBPopItClearsAllNineBubblesAndAutoResetsWithWave() {
        val engine = MonolithPhysicsEngine()
        val events = mutableListOf<FidgetEvent>()
        engine.switchBank(MonolithBank.BANK_B, events)
        engine.activeFace = MonolithFace.KLIK

        for (i in 0 until 9) {
            engine.bankB.popBubble(i, events)
        }
        assertEquals(1, engine.bankB.popSetsCleared)
        assertTrue(events.any { it is FidgetEvent.OverdriveChime })
        assertTrue(engine.bankB.popResetTimer > 0f)

        // Step past 0.48s wave reset; all 9 bubbles should pop back up
        repeat(45) {
            engine.step(0.016f, events)
        }
        assertTrue("All bubbles should auto-reset after wave", engine.bankB.popped.none { it })
    }

    @Test
    fun bankBSafeCrackerAdvancesAllThreeStagesAndCracksVault() {
        val engine = MonolithPhysicsEngine()
        val events = mutableListOf<FidgetEvent>()
        engine.switchBank(MonolithBank.BANK_B, events)
        engine.activeFace = MonolithFace.CARK

        val stepRad = (2.0 * PI / 40.0).toFloat()
        repeat(3) { stage ->
            val secret = engine.bankB.safeSecret[stage]
            // Dial directly onto the secret number
            val deltaSteps = (secret - engine.bankB.safeDialNumber).mod(40)
            repeat(deltaSteps) {
                engine.bankB.spinSafeBy(stepRad, events)
            }
            assertEquals(secret, engine.bankB.safeDialNumber)
            engine.bankB.tryLockSafeCenter(events)
        }

        assertEquals(1, engine.bankB.safeCrackedCount)
        assertEquals(0, engine.bankB.safeStage)
        assertTrue(events.any { it is FidgetEvent.OverdriveChime })
    }

    @Test
    fun bankBFlowMeterReachesOverdriveAndTriggersChime() {
        val engine = MonolithPhysicsEngine()
        val events = mutableListOf<FidgetEvent>()
        engine.switchBank(MonolithBank.BANK_B, events)

        repeat(15) {
            engine.bankB.pressSynthKey(it % 7, events)
            engine.bankB.releaseSynthKeys()
        }

        assertTrue("Flow VU should trigger at least one Overdrive", engine.bankB.overdriveCount >= 1)
        assertTrue(events.any { it is FidgetEvent.OverdriveChime })
    }

    @Test
    fun bankBMagneticCompassTracksFingerTarget() {
        val engine = MonolithPhysicsEngine()
        val events = mutableListOf<FidgetEvent>()
        engine.switchBank(MonolithBank.BANK_B, events)
        engine.activeFace = MonolithFace.SARKAC

        engine.bankB.updateMagnetPointer(0.6f, 0.0f, events)
        repeat(60) {
            engine.step(0.016f, events)
        }
        // Center needle at (0,0) should point almost due east (angle ~ 0 rad) toward (0.6, 0)
        assertEquals(0f, engine.bankB.needleAngles[12], 0.15f)
        engine.bankB.releaseMagnetPointer()
        assertFalse(engine.bankB.magnetActive)
    }

    @Test
    fun braunFunBuiltInWidgetsEncodeAndDecodeCleanly() {
        val entries = listOf(
            HomeWidgetEntry.createBuiltInBraunFidgetMini(0),
            HomeWidgetEntry.createBuiltInBraunDice(1),
            HomeWidgetEntry.createBuiltInBraunTimer(2),
            HomeWidgetEntry.createBuiltInBraunSynthPop(3),
            HomeWidgetEntry.createBuiltInBraunSequencer(4),
            HomeWidgetEntry.createBuiltInBraunAbacus(5),
            HomeWidgetEntry.createBuiltInBraunLightsOut(6),
            HomeWidgetEntry.createBuiltInBraunOrrery(7),
            HomeWidgetEntry.createBuiltInBraunLevel(8),
            HomeWidgetEntry.createBuiltInBraunRotor(9),
            HomeWidgetEntry.createBuiltInBraunCockpit(10),
            HomeWidgetEntry.createBuiltInBraunSwitches(11)
        )

        val encoded = HomeWidgetEntry.encodeList(entries)
        val decoded = HomeWidgetEntry.decodeList(encoded)

        assertEquals(12, decoded.size)
        assertTrue(decoded[0].isBuiltIn && decoded[0].isBuiltInBraunFidgetMini)
        assertTrue(decoded[1].isBuiltIn && decoded[1].isBuiltInBraunDice)
        assertTrue(decoded[2].isBuiltIn && decoded[2].isBuiltInBraunTimer)
        assertTrue(decoded[3].isBuiltIn && decoded[3].isBuiltInBraunSynthPop)
        assertTrue(decoded[4].isBuiltIn && decoded[4].isBuiltInBraunSequencer)
        assertTrue(decoded[5].isBuiltIn && decoded[5].isBuiltInBraunAbacus)
        assertTrue(decoded[6].isBuiltIn && decoded[6].isBuiltInBraunLightsOut)
        assertTrue(decoded[7].isBuiltIn && decoded[7].isBuiltInBraunOrrery)
        assertTrue(decoded[8].isBuiltIn && decoded[8].isBuiltInBraunLevel)
        assertTrue(decoded[9].isBuiltIn && decoded[9].isBuiltInBraunRotor)
        assertTrue(decoded[10].isBuiltIn && decoded[10].isBuiltInBraunCockpit)
        assertTrue(decoded[11].isBuiltIn && decoded[11].isBuiltInBraunSwitches)
    }

    @Test
    fun bankCDescriptorsCoverAllSixHiperFaces() {
        val codes = MonolithFace.entries.map { it.descriptorFor(MonolithBank.BANK_C).code }
        assertEquals(listOf("13", "14", "15", "16", "17", "18"), codes)
    }

    @Test
    fun bankCSequencerStepsAndTriggersTrackAudio() {
        val engine = MonolithPhysicsEngine()
        val events = mutableListOf<FidgetEvent>()
        engine.switchBank(MonolithBank.BANK_C, events)
        engine.activeFace = MonolithFace.VOLAN

        val startStep = engine.bankC.seqStep
        repeat(40) {
            engine.step(0.016f, events)
        }
        assertTrue("Sequencer should advance steps while playing", engine.bankC.seqStep != startStep || events.isNotEmpty())
        assertTrue("Sequencer playback should emit audible events", events.any { it is FidgetEvent.SynthNote || it is FidgetEvent.BubblePop || it is FidgetEvent.RatchetClunk })
    }

    @Test
    fun bankCSlidingPuzzleMovesAdjacentTileAndDetectsSolved() {
        val engine = MonolithPhysicsEngine()
        val events = mutableListOf<FidgetEvent>()
        engine.switchBank(MonolithBank.BANK_C, events)
        engine.activeFace = MonolithFace.KLIK

        // Initial board is [1,2,3,4,5,6,7,0,8] — tapping (2,2) slides tile 8 into solved state!
        assertFalse(engine.bankC.isPuzzleSolved())
        val moved = engine.bankC.tapPuzzleCell(2, 2, engine.bankB, events)
        assertTrue("Adjacent tile 8 should slide into empty slot", moved)
        assertTrue("Sliding tile 8 should solve the 8-puzzle", engine.bankC.isPuzzleSolved())
        assertEquals(1, engine.bankC.puzzleSolvedCount)
        assertTrue(events.any { it is FidgetEvent.OverdriveChime })
    }

    @Test
    fun bankCSimonMemoryAdvancesLevelOnMatchingInput() {
        val engine = MonolithPhysicsEngine()
        val events = mutableListOf<FidgetEvent>()
        engine.switchBank(MonolithBank.BANK_C, events)
        engine.activeFace = MonolithFace.BULUB

        engine.bankC.startSimonGame(events)
        // Step through initial 1-note demo playback
        repeat(60) {
            engine.step(0.016f, events)
        }
        assertFalse("Demo should finish so user can input", engine.bankC.simonShowingDemo)
        val firstPad = engine.bankC.simonSequence[0]
        engine.bankC.pressSimonPad(firstPad, engine.bankB, events)
        assertEquals(2, engine.bankC.simonLevel)
        assertEquals(1, engine.bankC.simonBestLevel)
    }

    @Test
    fun bankCGameOfLifeAdvancesGenerationsAndMaintainsNonOverlappingAbacus() {
        val engine = MonolithPhysicsEngine()
        val events = mutableListOf<FidgetEvent>()
        engine.switchBank(MonolithBank.BANK_C, events)
        engine.activeFace = MonolithFace.CARK

        val genBefore = engine.bankC.lifeGeneration
        engine.bankC.stepLifeGeneration(events, emitAudio = true)
        assertEquals(genBefore + 1, engine.bankC.lifeGeneration)

        // Abacus pushing bead 0 far right should preserve strict bead ordering on rod 0
        engine.bankC.dragAbacusBead(0, 0.50f, engine.bankB, events)
        val row0 = engine.bankC.beadPos[0]
        for (i in 1 until 5) {
            assertTrue("Abacus beads must stay strictly ordered", row0[i] >= row0[i - 1] + 0.14f)
        }
    }

    @Test
    fun bankDDescriptorsCoverAllSixZekaFaces() {
        val codes = MonolithFace.entries.map { it.descriptorFor(MonolithBank.BANK_D).code }
        assertEquals(listOf("19", "20", "21", "22", "23", "24"), codes)
    }

    @Test
    fun bankDLightsOutIsGuaranteedSolvableViaTrackedParity() {
        val engine = MonolithPhysicsEngine()
        val events = mutableListOf<FidgetEvent>()
        engine.switchBank(MonolithBank.BANK_D, events)
        engine.activeFace = MonolithFace.VOLAN

        assertFalse("Fresh Lights Out puzzle should start unsolved", engine.bankD.isLightsSolved())
        val paritySnapshot = engine.bankD.lightsSolutionParity.copyOf()
        for (idx in paritySnapshot.indices) {
            if (paritySnapshot[idx]) {
                engine.bankD.toggleLightCell(idx / 4, idx % 4, engine.bankB, events)
            }
        }
        assertTrue("Applying tracked parity cells must solve Lights Out 100%", engine.bankD.isLightsSolved())
        assertEquals(1, engine.bankD.lightsSolvedCount)
    }

    @Test
    fun bankDHanoiEnforcesSmallerOnLargerRule() {
        val engine = MonolithPhysicsEngine()
        val events = mutableListOf<FidgetEvent>()
        engine.switchBank(MonolithBank.BANK_D, events)
        engine.activeFace = MonolithFace.SALTER

        // Move smallest disc (1) from peg 0 to peg 1
        engine.bankD.tapHanoiPeg(0, engine.bankB, events)
        engine.bankD.tapHanoiPeg(1, engine.bankB, events)
        assertEquals(listOf(4, 3, 2), engine.bankD.hanoiPegs[0])
        assertEquals(listOf(1), engine.bankD.hanoiPegs[1])

        // Attempting to place disc 2 onto disc 1 must be rejected!
        engine.bankD.tapHanoiPeg(0, engine.bankB, events)
        engine.bankD.tapHanoiPeg(1, engine.bankB, events)
        assertEquals(listOf(4, 3, 2), engine.bankD.hanoiPegs[0])
        assertEquals(listOf(1), engine.bankD.hanoiPegs[1])
    }

    @Test
    fun bankDMastermindScoresExactAndColorMatchesAndDetectsWin() {
        val engine = MonolithPhysicsEngine()
        val events = mutableListOf<FidgetEvent>()
        engine.switchBank(MonolithBank.BANK_D, events)
        engine.activeFace = MonolithFace.BULUB

        // Copy secret directly into guess to verify 4 exact matches win cleanly
        for (i in 0..3) engine.bankD.masterGuess[i] = engine.bankD.masterSecret[i]
        engine.bankD.submitMasterGuess(engine.bankB, events)
        assertTrue(engine.bankD.masterWon)
        assertEquals(4, engine.bankD.masterHistory.last().exactMatches)
        assertEquals(0, engine.bankD.masterHistory.last().colorMatches)
    }

    @Test
    fun bankDCradlePipeAndOrreryStepCleanly() {
        val engine = MonolithPhysicsEngine()
        val events = mutableListOf<FidgetEvent>()
        engine.switchBank(MonolithBank.BANK_D, events)

        // Newton's Cradle emits elastic BallClink when passing center
        engine.activeFace = MonolithFace.KLIK
        engine.bankD.launchCradle(2, -1, engine.bankB, events)
        repeat(45) { engine.step(0.016f, events) }
        assertTrue(events.any { it is FidgetEvent.BallClink })

        // Circuit Pipe BFS rotates & updates power cleanly
        engine.activeFace = MonolithFace.CARK
        val beforeRot = engine.bankD.pipeRot[0]
        engine.bankD.rotatePipeTile(0, 0, engine.bankB, events)
        assertEquals((beforeRot + 1) % 4, engine.bankD.pipeRot[0])

        // Harmonic Orrery Syzygy aligns all 4 planets and chimes
        engine.activeFace = MonolithFace.SARKAC
        events.clear()
        engine.bankD.alignOrrerySyzygy(engine.bankB, events)
        assertTrue(events.any { it is FidgetEvent.OverdriveChime })
    }

    @Test
    fun bankEDescriptorsAndObsidianFinishCycleCleanly() {
        val codes = MonolithFace.entries.map { it.descriptorFor(MonolithBank.BANK_E).code }
        assertEquals(listOf("25", "26", "27", "28", "29", "30"), codes)
        assertEquals(MonolithFinish.OBSIDIAN, MonolithFinish.TITANIUM.next())
        assertEquals(MonolithFinish.AUTO, MonolithFinish.OBSIDIAN.next())
    }

    @Test
    fun sensorFusionProcessesGyroParallaxMagnetometerAndLight() {
        val engine = MonolithPhysicsEngine()
        val events = mutableListOf<FidgetEvent>()
        engine.sensor.onAccelerometer(0f, 0f, 9.81f)
        engine.sensor.onGyroscope(1.6f, -2.2f, 3.0f)
        repeat(10) { engine.sensor.onMagnetometer(0f, 42f, -12f) }
        repeat(10) { engine.sensor.onLight(1500f) }

        assertTrue(engine.sensor.hasGyroHardware)
        assertTrue(engine.sensor.hasMagHardware)
        assertTrue(engine.sensor.magStrengthUt > 30f)
        assertTrue(engine.sensor.lightFactor > 0.5f)

        engine.step(0.016f, events)
        assertTrue(kotlin.math.abs(engine.sensor.gyroParallaxYaw) > 0.005f)
        assertTrue(kotlin.math.abs(engine.sensor.gyroParallaxPitch) > 0.005f)
    }

    @Test
    fun bankESpiritLevelTareAndAutomaticRotorGyroWindWork() {
        val engine = MonolithPhysicsEngine()
        val events = mutableListOf<FidgetEvent>()
        engine.switchBank(MonolithBank.BANK_E, events)

        // Face 25: Spirit level tare brings tilted surface to dead-level and chimes
        engine.activeFace = MonolithFace.VOLAN
        repeat(20) { engine.sensor.onAccelerometer(2.5f, -1.8f, 9.2f) }
        engine.bankE.tareSpiritLevel(engine.sensor, events)
        events.clear()
        repeat(40) { engine.step(0.016f, events) }
        assertTrue(engine.bankE.isDeadLevel)

        // Face 26: Automatic Watch Rotor winds from real Gyro-Z wrist twists & unwinds cleanly
        engine.activeFace = MonolithFace.SALTER
        val beforeReserve = engine.bankE.powerReserve
        repeat(25) {
            engine.sensor.onGyroscope(0f, 0f, -5.5f)
            engine.step(0.016f, events)
        }
        assertTrue(engine.bankE.powerReserve > beforeReserve)
        events.clear()
        engine.bankE.releaseWatchMainspring(engine.bankB, events)
        assertTrue(engine.bankE.rotorUnwinding)
        assertTrue(events.any { it is FidgetEvent.Eject })
    }

    @Test
    fun bankELabyrinthMercuryCompassAndSeismographStepSafely() {
        val engine = MonolithPhysicsEngine()
        val events = mutableListOf<FidgetEvent>()
        engine.switchBank(MonolithBank.BANK_E, events)

        // Face 27: Labyrinth marble stays bounded inside tray walls
        engine.activeFace = MonolithFace.KLIK
        engine.sensor.onAccelerometer(-6.0f, 7.0f, 4.0f)
        repeat(40) { engine.step(0.016f, events) }
        assertTrue(engine.bankE.mazeBallU in -0.71f..0.71f)
        assertTrue(engine.bankE.mazeBallV in -0.71f..0.49f)

        // Face 28: Liquid mercury swirl pops and keeps all 12 droplets inside circular dish
        engine.activeFace = MonolithFace.BULUB
        engine.bankE.swirlMercuryAt(0f, 0f, 2.2f, -1.8f, engine.bankB, events)
        repeat(30) { engine.step(0.016f, events) }
        assertTrue(engine.bankE.droplets.all { kotlin.math.hypot(it.x, it.y) <= 0.70f })

        // Face 29: Compass bearing lock toggles cleanly
        engine.activeFace = MonolithFace.CARK
        assertEquals(null, engine.bankE.compassBearingLockRad)
        engine.bankE.toggleCompassBearingLock(events)
        assertTrue(engine.bankE.compassBearingLockRad != null)

        // Face 30: Seismograph tap impulse & gain cycle
        engine.activeFace = MonolithFace.SARKAC
        val initialGain = engine.bankE.seismicGain
        engine.bankE.cycleSeismicGain(events)
        assertTrue(engine.bankE.seismicGain != initialGain)
        engine.bankE.injectSeismicTapImpulse(engine.bankB, events)
        assertTrue(engine.bankE.seismicPeakG >= 2.0f)
    }

    @Test
    fun physicalRecoilAndHapticStrengthCycleCleanly() {
        assertEquals(HapticStrength.LIGHT, HapticStrength.OFF.next())
        assertEquals(HapticStrength.HEAVY, HapticStrength.LIGHT.next())
        assertEquals(HapticStrength.MAX, HapticStrength.HEAVY.next())
        assertEquals(HapticStrength.OFF, HapticStrength.MAX.next())
        assertTrue(HapticStrength.MAX.scale > HapticStrength.HEAVY.scale)

        val engine = MonolithPhysicsEngine()
        val events = mutableListOf<FidgetEvent>()
        engine.applyPhysicalImpulse(FidgetEvent.SwitchChanged(true))
        assertTrue(engine.step(0.016f, events))
        assertTrue(abs(engine.recoilPitch) > 0.001f || abs(engine.recoilScale) > 0.001f)

        // Critically damped spring settles back to rest cleanly
        repeat(60) { engine.step(0.016f, events) }
        assertEquals(0f, engine.recoilPitch, 0.002f)
        assertEquals(0f, engine.recoilScale, 0.002f)
    }

    @Test
    fun bankFAndBankGDescriptorsAnd42MechanismCatalogAreComplete() {
        val codesF = MonolithFace.entries.map { it.descriptorFor(MonolithBank.BANK_F).code }
        val codesG = MonolithFace.entries.map { it.descriptorFor(MonolithBank.BANK_G).code }
        assertEquals(listOf("31", "32", "33", "34", "35", "36"), codesF)
        assertEquals(listOf("37", "38", "39", "40", "41", "42"), codesG)

        // Verify exact 42-face catalog completeness: every (bank, face) pair appears exactly once!
        assertEquals(42, MONOLITH_MECHANICAL_CATALOG.size)
        val uniquePairs = MONOLITH_MECHANICAL_CATALOG.map { it.bank to it.face }.toSet()
        assertEquals(42, uniquePairs.size)
        for (cat in MechTaxonomyCategory.entries) {
            assertTrue("Category ${cat.name} must contain mechanisms", MONOLITH_MECHANICAL_CATALOG.any { it.category == cat })
        }
    }

    @Test
    fun bankFCockpitSwitchesThrottleBoltDeadboltZippoAndSliderWork() {
        val engine = MonolithPhysicsEngine()
        val events = mutableListOf<FidgetEvent>()
        engine.switchBank(MonolithBank.BANK_F, events)

        // Face 31: 2-stage guarded missile switch arm -> launch cascade resets guards
        engine.bankF.tapGuardedSwitch(0, engine.bankB, events)
        assertTrue(engine.bankF.guardOpen[0])
        assertFalse(engine.bankF.armedToggle[0])
        engine.bankF.tapGuardedSwitch(0, engine.bankB, events)
        assertTrue(engine.bankF.armedToggle[0])
        engine.bankF.pressLaunchButton(engine.bankB, events)
        assertEquals(1, engine.bankF.launchCount)
        assertFalse(engine.bankF.armedToggle[0])
        assertFalse(engine.bankF.guardOpen[0])

        // Face 32: Jet throttle enters Afterburner detent with Eject event
        events.clear()
        engine.bankF.setThrottle(true, 0.95f, engine.bankB, events)
        assertTrue(engine.bankF.throttleL >= 0.90f)
        assertTrue(events.any { it is FidgetEvent.Eject })

        // Face 33: Bolt-action J-slot locks and quick-releases with SpringBoing
        events.clear()
        engine.bankF.tapBoltQuickAction(engine.bankB, events)
        assertTrue(engine.bankF.boltLocked)
        engine.bankF.tapBoltQuickAction(engine.bankB, events)
        assertFalse(engine.bankF.boltLocked)
        assertTrue(events.any { it is FidgetEvent.SpringBoing })

        // Face 34: Vault cam locks both deadbolts cleanly
        engine.bankF.throwMasterVaultCam(engine.bankB, events)
        assertEquals(1f, engine.bankF.boltTop, 0.01f)
        assertEquals(1f, engine.bankF.boltBottom, 0.01f)

        // Face 35: Zippo opens & sparks flame
        engine.bankF.toggleZippoLid(engine.bankB, events)
        assertTrue(engine.bankF.zippoOpen)
        engine.bankF.flickFlintWheel(0.4f, engine.bankB, events)
        assertTrue(engine.bankF.flameLit)

        // Face 36: 6-magnet EDC slider snaps to grid node and counts click
        engine.bankF.dragEdcSlider(0.32f, -0.32f, engine.bankB, events)
        assertEquals(1, engine.bankF.sliderCol)
        assertEquals(-1, engine.bankF.sliderRow)
        assertTrue(engine.bankF.sliderClicks >= 1)
    }

    @Test
    fun bankGSwitchesCameraPinballUnidirectionalBezelRotaryAndSpringBenchWork() {
        val engine = MonolithPhysicsEngine()
        val events = mutableListOf<FidgetEvent>()
        engine.switchBank(MonolithBank.BANK_G, events)

        // Face 37: All 4 mechanical switches actuate with distinct profiles
        for (i in 0..3) {
            engine.bankG.pressMechSwitch(i, engine.bankB, events)
        }
        assertEquals(4, engine.bankG.totalSwitchActuations)
        engine.bankG.releaseAllMechSwitches(events)

        // Face 38: Leica film advance cocks & shutter advances film frame
        val startFrame = engine.bankG.filmFrame
        engine.bankG.sweepFilmAdvance(0.95f, engine.bankB, events)
        assertTrue(engine.bankG.filmCocked)
        engine.bankG.pressCameraShutter(engine.bankB, events)
        assertEquals(startFrame + 1, engine.bankG.filmFrame)
        assertFalse(engine.bankG.filmCocked)

        // Face 39: Pinball quick launch activates ball
        engine.bankG.quickLaunchPinball(engine.bankB, events)
        assertTrue(engine.bankG.pinBallActive)

        // Face 40: Unidirectional 60-click Diver's Bezel blocks clockwise & allows counter-clockwise!
        val beforeBezel = engine.bankG.bezelAngle
        engine.bankG.spinBezelBy(+0.20f, engine.bankB, events) // illegal CW turn
        assertEquals("Diver bezel must block clockwise rotation", beforeBezel, engine.bankG.bezelAngle, 0.0001f)
        assertTrue(engine.bankG.bezelBlockFlash > 0.5f)
        engine.bankG.spinBezelBy(-0.25f, engine.bankB, events) // valid CCW turn
        assertTrue(engine.bankG.bezelAngle < beforeBezel)

        // Face 41: Rotary dial quick-dials digit into 4-digit buffer and returns via governor
        engine.activeFace = MonolithFace.CARK
        engine.bankG.quickDialDigit(7, engine.bankB, events)
        assertTrue(engine.bankG.dialedBuffer.endsWith("7"))
        assertTrue(engine.bankG.rotaryReturning)
        repeat(90) { engine.step(0.016f, events) }
        assertFalse(engine.bankG.rotaryReturning)
        assertEquals(0f, engine.bankG.rotaryAngle, 0.01f)

        // Face 42: 3-Architecture Spring Bench (Helical Coil, Belleville Leaf, Clockwork Spiral)
        engine.activeFace = MonolithFace.SARKAC
        engine.bankG.dragHelicalCoil(0.75f, events)
        engine.bankG.releaseHelicalCoil(engine.bankB, events)
        val leafBefore = engine.bankG.leafInverted
        engine.bankG.snapBellevilleLeaf(engine.bankB, events)
        assertEquals(!leafBefore, engine.bankG.leafInverted)
        engine.bankG.windSpiralSpring(0.85f, events)
        engine.bankG.releaseSpiralSpring(engine.bankB, events)
        repeat(80) { engine.step(0.016f, events) }
        assertTrue(engine.bankG.spiralWind < 0.15f)
    }
}



