package com.example.ui.fidget

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pure Kotlin tactile physics engine for Bank F ("M-06 KOKPİT" — Aviation, Levers, Guarded Switches & EDC Sliders):
 *  - Face 31 (VOLAN): SİGORTA   — 3x Guarded Aviation Missile Switches + Central Spring-Loaded Launch Plunger
 *  - Face 32 (SALTER): GAZ KOLU — Twin-Engine Jet Throttle Quadrant with 5 Physical Friction Detents & Afterburner Gate
 *  - Face 33 (KLIK): SÜRGÜ      — Titanium Bolt-Action J-Slot Mechanism with Compressed Helical Coil Spring
 *  - Face 34 (BULUB): KİLİT     — Heavy Twin Steel Deadbolts + Central 90° Vault Cam Throw
 *  - Face 35 (CARK): ZİPPO      — Iconic Cam-and-Flat-Spring Lighter Lid, Knurled Flint Spark Wheel & Tilt-Reactive Flame
 *  - Face 36 (SARKAC): SLİDER   — 6-Magnet Titanium EDC Haptic Slider Block (2×3 Magnetic Detent Matrix)
 */
class MonolithBankFState {
    // ---- Face 31: SİGORTA (3 Guarded Aviation Toggle Switches + Launch Button) ----
    val guardOpen: BooleanArray = booleanArrayOf(false, false, false)
    val guardAnim: FloatArray = floatArrayOf(0f, 0f, 0f)
    val armedToggle: BooleanArray = booleanArrayOf(false, false, false)
    val armedAnim: FloatArray = floatArrayOf(0f, 0f, 0f)
    var launchPressed: Boolean = false
    var launchDepth: Float = 0f
    var launchFlash: Float = 0f
    var launchCount: Int = 0

    val armedCount: Int
        get() = armedToggle.count { it }

    // ---- Face 32: GAZ KOLU (Twin Jet Throttle Quadrant with 5 Detents + Afterburner Gate) ----
    var throttleL: Float = 0.25f // 0..1 (detents at 0.0, 0.25, 0.50, 0.75, 0.92 AB)
    var throttleR: Float = 0.25f
    var throttleLinked: Boolean = true
    private var lastDetentL: Int = 1
    private var lastDetentR: Int = 1

    // ---- Face 33: SÜRGÜ (Bolt-Action J-Slot Pen/Rifle Slide + Coil Spring) ----
    var boltPull: Float = 0f       // 0 (top rest) .. 1 (bottom full spring compression)
    var boltSide: Float = 0f       // 0 (vertical shaft) .. 1 (locked right in J-notch)
    var boltLocked: Boolean = false
    var boltDragging: Boolean = false
    var boltVel: Float = 0f
    var boltCycleCount: Int = 0
    private var lastBoltCoilStep: Int = 0

    // ---- Face 34: KİLİT (Twin Heavy Steel Deadbolts + Center Cam) ----
    var boltTop: Float = 0f        // 0 = unlocked, 1 = locked
    var boltBottom: Float = 1f
    var camAngle: Float = 0f       // 0..PI/2
    private var lastTopStep: Int = 0
    private var lastBotStep: Int = 3

    // ---- Face 35: ZİPPO (Cam-Spring Hinged Lid + Flint Wheel + Live Tilt Flame) ----
    var zippoOpen: Boolean = false
    var zippoLidAnim: Float = 0f   // 0 = closed, 1 = snapped open
    var zippoLidVel: Float = 0f
    var flintAngle: Float = 0f
    var flintVel: Float = 0f
    var flameLit: Boolean = false
    var flamePhase: Float = 0f
    var sparkFlash: Float = 0f
    private var lastFlintTooth: Int = 0

    // ---- Face 36: SLİDER (6-Magnet Titanium EDC Haptic Block) ----
    var sliderCol: Int = 0         // -1, 0, +1
    var sliderRow: Int = 0         // -1, 0, +1
    var sliderU: Float = 0f
    var sliderV: Float = 0f
    var sliderDragging: Boolean = false
    var sliderClicks: Int = 0

    // ========================================================================================
    // FACE 31: SİGORTA Actions
    // ========================================================================================

    fun tapGuardedSwitch(index: Int, bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        if (index !in 0..2) return
        if (!guardOpen[index]) {
            // Stage 1: Flip open the crimson spring-loaded safety guard!
            guardOpen[index] = true
            events.add(FidgetEvent.SwitchChanged(true))
            bankB.boostFlow(0.08f, events)
        } else if (!armedToggle[index]) {
            // Stage 2: Throw the exposed chrome bat switch to ARMED!
            armedToggle[index] = true
            events.add(FidgetEvent.RatchetClunk(1.04f + index * 0.08f))
            bankB.boostFlow(0.14f, events)
        } else {
            // Stage 3: Disarm & snap the guard shut!
            armedToggle[index] = false
            guardOpen[index] = false
            events.add(FidgetEvent.SwitchChanged(false))
        }
    }

    fun pressLaunchButton(bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        launchPressed = true
        if (armedCount > 0) {
            launchCount += 1
            launchFlash = 1f
            // Dramatic cockpit launch cascade: all switches snap shut with authority!
            for (i in 0..2) {
                armedToggle[i] = false
                guardOpen[i] = false
            }
            events.add(FidgetEvent.Eject)
            if (armedCount == 0) {
                events.add(FidgetEvent.OverdriveChime)
            }
            bankB.boostFlow(0.32f, events)
        } else {
            // Locked mechanical dead-click when no guards are armed
            events.add(FidgetEvent.TapeKey)
        }
    }

    fun releaseLaunchButton() {
        launchPressed = false
    }

    // ========================================================================================
    // FACE 32: GAZ KOLU Actions
    // ========================================================================================

    fun toggleThrottleLink(events: MutableList<FidgetEvent>) {
        throttleLinked = !throttleLinked
        if (throttleLinked) {
            val avg = (throttleL + throttleR) * 0.5f
            throttleL = avg
            throttleR = avg
        }
        events.add(FidgetEvent.SwitchChanged(throttleLinked))
    }

    fun setThrottle(isLeft: Boolean, rawNorm: Float, bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        val clamped = rawNorm.coerceIn(0f, 1f)
        // Magnetic notch feel around detents: IDLE(0), CLIMB(0.25), CRUISE(0.50), MIL(0.75), AB(0.94)
        val detents = floatArrayOf(0.0f, 0.25f, 0.50f, 0.75f, 0.94f)
        var snapped = clamped
        var activeBucket = 0
        var bestDist = Float.MAX_VALUE
        for (i in detents.indices) {
            val d = abs(clamped - detents[i])
            if (d < bestDist) {
                bestDist = d
                activeBucket = i
            }
            if (d < 0.038f) {
                snapped = detents[i]
            }
        }

        if (throttleLinked) {
            throttleL = snapped
            throttleR = snapped
            if (activeBucket != lastDetentL) {
                val enteredAB = activeBucket == 4 && lastDetentL < 4
                lastDetentL = activeBucket
                lastDetentR = activeBucket
                emitThrottleDetent(activeBucket, enteredAB, bankB, events)
            }
        } else if (isLeft) {
            throttleL = snapped
            if (activeBucket != lastDetentL) {
                val enteredAB = activeBucket == 4 && lastDetentL < 4
                lastDetentL = activeBucket
                emitThrottleDetent(activeBucket, enteredAB, bankB, events)
            }
        } else {
            throttleR = snapped
            if (activeBucket != lastDetentR) {
                val enteredAB = activeBucket == 4 && lastDetentR < 4
                lastDetentR = activeBucket
                emitThrottleDetent(activeBucket, enteredAB, bankB, events)
            }
        }
    }

    private fun emitThrottleDetent(
        bucket: Int,
        enteredAB: Boolean,
        bankB: MonolithBankBState,
        events: MutableList<FidgetEvent>
    ) {
        if (enteredAB) {
            events.add(FidgetEvent.Eject)
            bankB.boostFlow(0.22f, events)
        } else {
            events.add(FidgetEvent.RatchetClunk(0.86f + bucket * 0.09f))
            bankB.boostFlow(0.06f, events)
        }
    }

    // ========================================================================================
    // FACE 33: SÜRGÜ (Bolt-Action J-Slot) Actions
    // ========================================================================================

    fun dragBolt(u: Float, v: Float, bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        boltDragging = true
        // Vertical track runs v = -0.46 (top rest) to v = 0.42 (bottom compressed)
        val rawPull = ((v + 0.46f) / 0.88f).coerceIn(0f, 1f)
        boltPull = rawPull
        val coilStep = (boltPull * 6f).roundToInt()
        if (coilStep != lastBoltCoilStep) {
            lastBoltCoilStep = coilStep
            events.add(FidgetEvent.Tick(0.84f + coilStep * 0.08f))
        }
        // When compressed near bottom (pull > 0.78), horizontal J-notch opens toward right (u > 0.06)
        if (boltPull > 0.78f) {
            val sideNorm = ((u + 0.05f) / 0.42f).coerceIn(0f, 1f)
            boltSide = sideNorm
            if (sideNorm > 0.65f && !boltLocked) {
                boltLocked = true
                boltPull = 0.92f
                boltSide = 1f
                boltCycleCount += 1
                events.add(FidgetEvent.RatchetClunk(1.18f))
                bankB.boostFlow(0.16f, events)
            } else if (sideNorm < 0.35f && boltLocked) {
                boltLocked = false
                events.add(FidgetEvent.SwitchChanged(false))
            }
        } else {
            boltSide = 0f
            if (boltLocked) {
                boltLocked = false
                events.add(FidgetEvent.SwitchChanged(false))
            }
        }
    }

    fun tapBoltQuickAction(bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        if (boltLocked) {
            // Instant satisfying spring-rocket release!
            boltLocked = false
            boltSide = 0f
            boltVel = -7.8f
            events.add(FidgetEvent.SpringBoing)
            events.add(FidgetEvent.Eject)
            bankB.boostFlow(0.18f, events)
        } else {
            // Quick cock into locked notch
            boltPull = 0.92f
            boltSide = 1f
            boltLocked = true
            boltCycleCount += 1
            events.add(FidgetEvent.RatchetClunk(1.16f))
            bankB.boostFlow(0.14f, events)
        }
    }

    fun releaseBolt(bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        if (!boltDragging) return
        boltDragging = false
        if (!boltLocked && boltPull > 0.25f) {
            boltSide = 0f
            boltVel = -(5.5f + boltPull * 4.5f)
            events.add(FidgetEvent.SpringBoing)
            bankB.boostFlow(0.12f, events)
        }
    }

    // ========================================================================================
    // FACE 34: KİLİT (Twin Heavy Steel Deadbolts) Actions
    // ========================================================================================

    fun slideDeadbolt(isTop: Boolean, norm: Float, bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        val c = norm.coerceIn(0f, 1f)
        val step = (c * 3f).roundToInt()
        if (isTop) {
            boltTop = c
            if (step != lastTopStep) {
                val seated = (step == 3 || step == 0)
                lastTopStep = step
                events.add(if (seated) FidgetEvent.RatchetClunk(if (step == 3) 1.14f else 0.88f) else FidgetEvent.Tick(0.95f + step * 0.08f))
                bankB.boostFlow(if (seated) 0.12f else 0.04f, events)
            }
        } else {
            boltBottom = c
            if (step != lastBotStep) {
                val seated = (step == 3 || step == 0)
                lastBotStep = step
                events.add(if (seated) FidgetEvent.RatchetClunk(if (step == 3) 1.10f else 0.85f) else FidgetEvent.Tick(0.92f + step * 0.08f))
                bankB.boostFlow(if (seated) 0.12f else 0.04f, events)
            }
        }
    }

    fun throwMasterVaultCam(bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        val lockBoth = (boltTop < 0.5f || boltBottom < 0.5f)
        val target = if (lockBoth) 1f else 0f
        boltTop = target
        boltBottom = target
        lastTopStep = if (lockBoth) 3 else 0
        lastBotStep = if (lockBoth) 3 else 0
        camAngle = if (lockBoth) (PI / 2.0).toFloat() else 0f
        events.add(FidgetEvent.RatchetClunk(if (lockBoth) 1.16f else 0.86f))
        events.add(FidgetEvent.SwitchChanged(lockBoth))
        bankB.boostFlow(0.18f, events)
    }

    // ========================================================================================
    // FACE 35: ZİPPO (Cam-Spring Hinged Lid & Flint Spark Wheel) Actions
    // ========================================================================================

    fun toggleZippoLid(bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        zippoOpen = !zippoOpen
        if (zippoOpen) {
            zippoLidVel = 8.5f
            // Classic Zippo piercing metallic ping!
            events.add(FidgetEvent.BallClink(1.36f))
            events.add(FidgetEvent.SwitchChanged(true))
            bankB.boostFlow(0.14f, events)
        } else {
            flameLit = false
            zippoLidVel = -9.5f
            events.add(FidgetEvent.RatchetClunk(1.12f))
            bankB.boostFlow(0.10f, events)
        }
    }

    fun flickFlintWheel(delta: Float, bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        if (!zippoOpen) {
            toggleZippoLid(bankB, events)
            return
        }
        flintAngle += delta
        flintVel = (delta * 26f).coerceIn(-30f, 30f)
        sparkFlash = 1f
        if (!flameLit && abs(delta) > 0.06f) {
            flameLit = true
            events.add(FidgetEvent.DiceClack(1.25f))
            events.add(FidgetEvent.BubblePop(1.08f))
            bankB.boostFlow(0.20f, events)
        } else {
            events.add(FidgetEvent.Tick(1.18f))
        }
    }

    // ========================================================================================
    // FACE 36: SLİDER (6-Magnet Titanium EDC Haptic Block) Actions
    // ========================================================================================

    fun dragEdcSlider(u: Float, v: Float, bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        sliderDragging = true
        sliderU = u.coerceIn(-0.44f, 0.44f)
        sliderV = v.coerceIn(-0.44f, 0.44f)
        val col = when {
            sliderU < -0.15f -> -1
            sliderU > 0.15f -> 1
            else -> 0
        }
        val row = when {
            sliderV < -0.15f -> -1
            sliderV > 0.15f -> 1
            else -> 0
        }
        if (col != sliderCol || row != sliderRow) {
            sliderCol = col
            sliderRow = row
            sliderClicks += 1
            val pitch = 0.94f + (row + 1) * 0.08f + (col + 1) * 0.06f
            events.add(FidgetEvent.BallClink(pitch))
            events.add(FidgetEvent.Tick(pitch * 1.05f))
            bankB.boostFlow(0.08f, events)
        }
    }

    fun releaseEdcSlider(events: MutableList<FidgetEvent>) {
        if (!sliderDragging) return
        sliderDragging = false
        events.add(FidgetEvent.RatchetClunk(1.05f))
    }

    // ========================================================================================
    // Master Physics Step for Bank F
    // ========================================================================================

    fun step(
        dt: Float,
        isBankFVisible: Boolean,
        activeFace: MonolithFace,
        sensor: MonolithSensorFusion,
        bankB: MonolithBankBState,
        events: MutableList<FidgetEvent>
    ): Boolean {
        var moving = false

        // 1. Face 31: Guard & Switch spring animations
        for (i in 0..2) {
            val tg = if (guardOpen[i]) 1f else 0f
            if (abs(tg - guardAnim[i]) > 0.005f) {
                guardAnim[i] += (tg - guardAnim[i]) * (1f - exp(-22f * dt))
                moving = true
            } else guardAnim[i] = tg

            val ta = if (armedToggle[i]) 1f else 0f
            if (abs(ta - armedAnim[i]) > 0.005f) {
                armedAnim[i] += (ta - armedAnim[i]) * (1f - exp(-24f * dt))
                moving = true
            } else armedAnim[i] = ta
        }
        val ldTarget = if (launchPressed) 1f else 0f
        if (abs(ldTarget - launchDepth) > 0.005f) {
            launchDepth += (ldTarget - launchDepth) * (1f - exp(-28f * dt))
            moving = true
        } else launchDepth = ldTarget
        if (launchFlash > 0.01f) {
            launchFlash = (launchFlash - dt * 2.2f).coerceAtLeast(0f)
            moving = true
        }

        // 2. Face 33: Bolt-Action helical spring return
        if (!boltDragging && !boltLocked && (boltPull > 0.003f || abs(boltVel) > 0.02f)) {
            boltVel += (-boltPull * 165f - boltVel * 16f) * dt
            boltPull += boltVel * dt
            if (boltPull <= 0f) {
                if (boltVel < -1.8f && isBankFVisible && activeFace == MonolithFace.KLIK) {
                    events.add(FidgetEvent.BallClink(1.12f))
                }
                boltPull = 0f
                boltVel = -boltVel * 0.18f
                if (abs(boltVel) < 0.15f) boltVel = 0f
            }
            boltSide *= exp(-20f * dt)
            moving = true
        }

        // 3. Face 35: Zippo cam-spring lid + flint wheel + live flame
        val lidTarget = if (zippoOpen) 1f else 0f
        if (abs(lidTarget - zippoLidAnim) > 0.004f || abs(zippoLidVel) > 0.03f) {
            zippoLidVel += ((lidTarget - zippoLidAnim) * 210f - zippoLidVel * 19f) * dt
            zippoLidAnim = (zippoLidAnim + zippoLidVel * dt).coerceIn(0f, 1.08f)
            moving = true
        } else {
            zippoLidAnim = lidTarget
            zippoLidVel = 0f
        }
        if (abs(flintVel) > 0.08f) {
            flintAngle += flintVel * dt
            flintVel *= exp(-5.5f * dt)
            val tooth = kotlin.math.floor(flintAngle / (2f * PI.toFloat() / 18f)).toInt()
            if (tooth != lastFlintTooth) {
                lastFlintTooth = tooth
                if (isBankFVisible && activeFace == MonolithFace.CARK) {
                    events.add(FidgetEvent.Tick(1.18f))
                }
            }
            moving = true
        } else flintVel = 0f
        if (sparkFlash > 0.01f) {
            sparkFlash = (sparkFlash - dt * 4.5f).coerceAtLeast(0f)
            moving = true
        }
        if (flameLit && isBankFVisible && activeFace == MonolithFace.CARK) {
            flamePhase = (flamePhase + dt * 9.5f) % (2f * PI.toFloat())
            // Shake hard to blow out Zippo flame!
            if (sensor.linearJoltMag > 7.5f) {
                flameLit = false
                events.add(FidgetEvent.BubblePop(0.75f))
            }
            moving = true
        }

        // 4. Face 36: Magnetic EDC slider snap to nearest magnet node
        if (!sliderDragging) {
            val targetU = sliderCol * 0.28f
            val targetV = sliderRow * 0.28f
            val du = targetU - sliderU
            val dv = targetV - sliderV
            if (hypot(du, dv) > 0.004f) {
                val k = 1f - exp(-24f * dt)
                sliderU += du * k
                sliderV += dv * k
                moving = true
            } else {
                sliderU = targetU
                sliderV = targetV
            }
        }

        // Gentle shake kicks Zippo open when on Face 35!
        if (isBankFVisible && activeFace == MonolithFace.CARK && !zippoOpen && sensor.linearJoltMag > 8.2f) {
            toggleZippoLid(bankB, events)
            moving = true
        }

        return moving
    }
}
