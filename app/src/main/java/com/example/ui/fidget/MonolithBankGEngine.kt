package com.example.ui.fidget

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pure Kotlin tactile physics engine for Bank G ("M-07 YAYLAR" — Springs, Mechanical Switches, Camera Optics & Horology):
 *  - Face 37 (VOLAN): KLAVYE     — 4-Type Mechanical Keyboard Switch Tester (Clicky Blue / Tactile Orange / Linear Red / Buckling Green)
 *  - Face 38 (SALTER): KAMERA    — Leica Film Advance Ratchet Lever, 5-Speed Shutter Dial & 6-Blade Mechanical Iris
 *  - Face 39 (KLIK): PİNBOL      — Coiled Spring Plunger & 3-Bell Pinball Bumper Launcher
 *  - Face 40 (BULUB): BEZEL      — Strictly Unidirectional 60-Click Diver's Watch Bezel with Hard Pawl Stop
 *  - Face 41 (CARK): KADRAN      — Vintage Rotary Telephone Dial with Centrifugal Governor Return Clicks
 *  - Face 42 (SARKAC): YAYLAR    — 3-Architecture Spring Bench (Helical Coil + Belleville Snap-Through Arch + Spiral Clockwork)
 */
class MonolithBankGState {
    // ---- Face 37: KLAVYE (4-Type Mechanical Switch Tester) ----
    // 0 = Blue Clicky (65g), 1 = Orange Tactile (62g), 2 = Red Linear (45g), 3 = Green Buckling Spring (78g)
    val keyPressed: BooleanArray = BooleanArray(4) { false }
    val keyDepth: FloatArray = FloatArray(4) { 0f }
    var lastSwitchIndex: Int = 0
    var totalSwitchActuations: Int = 0

    // ---- Face 38: KAMERA (Leica Film Advance Lever + Mechanical Shutter + 6-Blade Iris) ----
    var filmCocked: Boolean = false
    var advanceAngle: Float = 0f      // 0..1 normalized lever sweep
    var advanceDragging: Boolean = false
    var shutterSpeedIdx: Int = 2      // 0: 1/15, 1: 1/60, 2: 1/250, 3: 1/500, 4: 1/1000
    var irisClosure: Float = 0f       // 0 = open lens, 1 = snapped shut flash
    var filmFrame: Int = 1
    private var lastAdvanceRatchet: Int = 0

    // ---- Face 39: PİNBOL (Coiled Spring Plunger + Steel Ball + 3 Bumper Bells) ----
    var plungerPull: Float = 0f       // 0..1 compression
    var plungerDragging: Boolean = false
    var plungerVel: Float = 0f
    var pinBallActive: Boolean = false
    var pinBallU: Float = 0.56f
    var pinBallV: Float = 0.30f
    var pinBallVu: Float = 0f
    var pinBallVv: Float = 0f
    val bumperGlow: FloatArray = floatArrayOf(0f, 0f, 0f)
    var pinballScore: Int = 0
    private var lastPlungerCoil: Int = 0
    private var pinballClinkCooldown: Float = 0f

    val bumpers = arrayOf(
        -0.36f to -0.34f,
        0.10f to -0.44f,
        -0.14f to -0.02f
    )

    // ---- Face 40: BEZEL (60-Click Unidirectional Diver's Watch Bezel) ----
    var bezelAngle: Float = 0f
    var bezelVel: Float = 0f
    var bezelClickIndex: Int = 0      // 0..59
    var bezelBlockFlash: Float = 0f
    private var bezelBlockCooldown: Float = 0f

    // ---- Face 41: KADRAN (Vintage Rotary Telephone Dial) ----
    var rotaryAngle: Float = 0f       // 0 (rest) .. maxAngle (at finger stop)
    var rotaryDragging: Boolean = false
    var rotarySelectedDigit: Int = 0  // 1..10 (10 = '0')
    var rotaryReturning: Boolean = false
    var dialedBuffer: String = "0000"
    private var lastGovernorPulse: Int = 0

    // ---- Face 42: YAYLAR (3-Architecture Pure Spring Bench) ----
    // 1) Left: Helical Coil Spring (-1..+1 displacement)
    var coilDisp: Float = 0f
    var coilVel: Float = 0f
    var coilDragging: Boolean = false
    // 2) Center: Belleville Snap-Through Arch Leaf Spring (snaps between -1 UP and +1 INVERTED)
    var leafInverted: Boolean = false
    var leafAnim: Float = -1f
    // 3) Right: Archimedes Spiral Torsion Clockwork Spring (0..1 wound)
    var spiralWind: Float = 0f
    var spiralVel: Float = 0f
    var spiralDragging: Boolean = false
    private var lastSpiralTick: Int = 0

    // ========================================================================================
    // FACE 37: KLAVYE Actions
    // ========================================================================================

    fun pressMechSwitch(index: Int, bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        if (index !in 0..3 || keyPressed[index]) return
        keyPressed[index] = true
        lastSwitchIndex = index
        totalSwitchActuations += 1
        when (index) {
            0 -> {
                // Blue Clicky Box Navy: crisp click-bar double snap
                events.add(FidgetEvent.SwitchChanged(true))
                events.add(FidgetEvent.BallClink(1.30f))
            }
            1 -> {
                // Orange Tactile Boba: deep rounded tactile thock
                events.add(FidgetEvent.TapeKey)
            }
            2 -> {
                // Red Linear Silk: smooth quiet bottom-out tick
                events.add(FidgetEvent.Tick(0.86f))
            }
            3 -> {
                // Green IBM Model M Buckling Spring: authoritative heavy metallic snap!
                events.add(FidgetEvent.RatchetClunk(1.18f))
                events.add(FidgetEvent.SpringBoing)
            }
        }
        bankB.boostFlow(0.08f, events)
    }

    fun releaseAllMechSwitches(events: MutableList<FidgetEvent>) {
        for (i in 0..3) {
            if (keyPressed[i]) {
                keyPressed[i] = false
                if (i == 0 || i == 3) {
                    events.add(FidgetEvent.Tick(1.12f))
                }
            }
        }
    }

    // ========================================================================================
    // FACE 38: KAMERA Actions
    // ========================================================================================

    fun sweepFilmAdvance(norm: Float, bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        advanceDragging = true
        val clamped = norm.coerceIn(0f, 1f)
        advanceAngle = clamped
        val step = (clamped * 6f).roundToInt()
        if (step != lastAdvanceRatchet) {
            lastAdvanceRatchet = step
            events.add(FidgetEvent.Tick(0.90f + step * 0.08f))
        }
        if (clamped >= 0.88f && !filmCocked) {
            filmCocked = true
            events.add(FidgetEvent.SwitchChanged(true))
            bankB.boostFlow(0.14f, events)
        }
    }

    fun releaseFilmAdvance() {
        advanceDragging = false
    }

    fun cycleShutterSpeed(events: MutableList<FidgetEvent>) {
        shutterSpeedIdx = (shutterSpeedIdx + 1) % 5
        events.add(FidgetEvent.RatchetClunk(0.92f + shutterSpeedIdx * 0.07f))
    }

    fun pressCameraShutter(bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        if (!filmCocked) {
            // Auto-cock with one crisp lever kick if user taps shutter directly, or fire ready!
            filmCocked = true
            advanceAngle = 1f
            events.add(FidgetEvent.Tick(1.06f))
            events.add(FidgetEvent.SwitchChanged(true))
            return
        }
        filmCocked = false
        irisClosure = 1f
        filmFrame = if (filmFrame >= 36) 1 else filmFrame + 1
        events.add(FidgetEvent.Eject)
        events.add(FidgetEvent.BallClink(1.24f))
        bankB.boostFlow(0.20f, events)
    }

    // ========================================================================================
    // FACE 39: PİNBOL Actions
    // ========================================================================================

    fun pullPinballPlunger(norm: Float, events: MutableList<FidgetEvent>) {
        plungerDragging = true
        plungerPull = norm.coerceIn(0f, 1f)
        val coil = (plungerPull * 8f).roundToInt()
        if (coil != lastPlungerCoil) {
            lastPlungerCoil = coil
            events.add(FidgetEvent.Tick(0.82f + coil * 0.07f))
        }
    }

    fun releasePinballPlunger(bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        if (!plungerDragging) return
        plungerDragging = false
        val power = plungerPull.coerceAtLeast(0.32f)
        plungerVel = -(7f + power * 8f)
        // Launch steel ball up the right brass chute and into the bumper arena!
        pinBallActive = true
        pinBallU = 0.54f
        pinBallV = 0.24f
        pinBallVu = -(1.4f + power * 1.8f)
        pinBallVv = -(3.2f + power * 2.8f)
        events.add(FidgetEvent.SpringBoing)
        events.add(FidgetEvent.BallClink(1.15f))
        bankB.boostFlow(0.16f, events)
    }

    fun quickLaunchPinball(bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        plungerDragging = true
        plungerPull = 0.85f
        releasePinballPlunger(bankB, events)
    }

    // ========================================================================================
    // FACE 40: BEZEL (60-Click Strictly Unidirectional Diver Bezel) Actions
    // ========================================================================================

    fun spinBezelBy(deltaRad: Float, bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        // Strictly counter-clockwise (negative deltaRad) like a real Rolex/Tudor diver's bezel!
        if (deltaRad > 0.015f) {
            bezelBlockFlash = 1f
            if (bezelBlockCooldown <= 0f) {
                bezelBlockCooldown = 0.14f
                events.add(FidgetEvent.RatchetClunk(0.76f))
            }
            return
        }
        bezelAngle += deltaRad
        checkBezelClicks(bankB, events)
    }

    fun releaseBezelFling(vel: Float) {
        // Only allow counter-clockwise coasting!
        bezelVel = vel.coerceIn(-22f, 0f)
    }

    private fun checkBezelClicks(bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        val step = (2.0 * PI / 60.0).toFloat()
        val idx = (floor(-bezelAngle / step).toInt()).mod(60)
        if (idx != bezelClickIndex) {
            bezelClickIndex = idx
            val isFiveMin = (idx % 5 == 0)
            if (isFiveMin) {
                events.add(FidgetEvent.RatchetClunk(1.06f))
            } else {
                events.add(FidgetEvent.Tick(0.96f + (idx % 5) * 0.03f))
            }
            bankB.boostFlow(0.03f, events)
        }
    }

    // ========================================================================================
    // FACE 41: KADRAN (Vintage Rotary Phone Dial) Actions
    // ========================================================================================

    fun startRotaryDigit(digitIndex: Int, events: MutableList<FidgetEvent>) {
        // digitIndex 1..10 (where 10 represents '0')
        rotarySelectedDigit = digitIndex.coerceIn(1, 10)
        rotaryDragging = true
        rotaryReturning = false
        events.add(FidgetEvent.Tick(0.95f))
    }

    fun dragRotaryBy(deltaRad: Float) {
        if (!rotaryDragging) return
        val maxSweep = (0.48f + rotarySelectedDigit * 0.36f).coerceAtMost(4.4f)
        rotaryAngle = (rotaryAngle + deltaRad.coerceAtLeast(0f)).coerceIn(0f, maxSweep)
    }

    fun releaseRotaryDial(bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        if (!rotaryDragging) return
        rotaryDragging = false
        if (rotaryAngle > 0.25f) {
            rotaryReturning = true
            lastGovernorPulse = floor(rotaryAngle / 0.36f).toInt()
            val digitChar = if (rotarySelectedDigit == 10) '0' else ('0' + rotarySelectedDigit)
            dialedBuffer = (dialedBuffer + digitChar).takeLast(4)
            events.add(FidgetEvent.SwitchChanged(false))
            bankB.boostFlow(0.14f, events)
        } else {
            rotaryAngle = 0f
        }
    }

    fun quickDialDigit(digitIndex: Int, bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        rotarySelectedDigit = digitIndex.coerceIn(1, 10)
        rotaryAngle = (0.42f + rotarySelectedDigit * 0.34f).coerceAtMost(4.2f)
        rotaryDragging = false
        rotaryReturning = true
        lastGovernorPulse = floor(rotaryAngle / 0.36f).toInt()
        val digitChar = if (rotarySelectedDigit == 10) '0' else ('0' + rotarySelectedDigit)
        dialedBuffer = (dialedBuffer + digitChar).takeLast(4)
        events.add(FidgetEvent.RatchetClunk(1.04f))
        bankB.boostFlow(0.14f, events)
    }

    // ========================================================================================
    // FACE 42: YAYLAR (3-Architecture Pure Spring Bench) Actions
    // ========================================================================================

    fun dragHelicalCoil(normV: Float, events: MutableList<FidgetEvent>) {
        coilDragging = true
        val next = normV.coerceIn(-0.95f, 0.95f)
        if (floor(next * 5f).toInt() != floor(coilDisp * 5f).toInt()) {
            events.add(FidgetEvent.Tick(0.88f + abs(next) * 0.35f))
        }
        coilDisp = next
        coilVel = 0f
    }

    fun releaseHelicalCoil(bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        if (!coilDragging) return
        coilDragging = false
        if (abs(coilDisp) > 0.16f) {
            events.add(FidgetEvent.SpringBoing)
            bankB.boostFlow(0.14f, events)
        }
    }

    fun snapBellevilleLeaf(bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        leafInverted = !leafInverted
        // Classic over-center Belleville metal clicker snap!
        events.add(FidgetEvent.BubblePop(if (leafInverted) 1.24f else 0.92f))
        events.add(FidgetEvent.RatchetClunk(if (leafInverted) 1.18f else 0.96f))
        bankB.boostFlow(0.15f, events)
    }

    fun windSpiralSpring(norm: Float, events: MutableList<FidgetEvent>) {
        spiralDragging = true
        spiralWind = norm.coerceIn(0f, 1f)
        spiralVel = 0f
        val t = (spiralWind * 10f).roundToInt()
        if (t != lastSpiralTick) {
            lastSpiralTick = t
            events.add(FidgetEvent.Tick(0.85f + t * 0.06f))
        }
    }

    fun releaseSpiralSpring(bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        if (!spiralDragging) return
        spiralDragging = false
        if (spiralWind > 0.12f) {
            spiralVel = -(3.2f + spiralWind * 4.5f)
            events.add(FidgetEvent.Eject)
            bankB.boostFlow(0.16f, events)
        }
    }

    // ========================================================================================
    // Master Physics Step for Bank G
    // ========================================================================================

    fun step(
        dt: Float,
        isBankGVisible: Boolean,
        activeFace: MonolithFace,
        sensor: MonolithSensorFusion,
        bankB: MonolithBankBState,
        events: MutableList<FidgetEvent>
    ): Boolean {
        var moving = false

        // 1. Face 37: Mechanical keyboard switch spring return
        for (i in 0..3) {
            val target = if (keyPressed[i]) 1f else 0f
            val speed = if (i == 3) 18f else 28f
            if (abs(target - keyDepth[i]) > 0.005f) {
                keyDepth[i] += (target - keyDepth[i]) * (1f - exp(-speed * dt))
                moving = true
            } else keyDepth[i] = target
        }

        // 2. Face 38: Leica advance lever spring return + iris shutter flash
        if (!advanceDragging && advanceAngle > 0.004f) {
            advanceAngle *= exp(-12f * dt)
            if (advanceAngle < 0.004f) advanceAngle = 0f
            moving = true
        }
        if (irisClosure > 0.005f) {
            val shutterRate = 6f + shutterSpeedIdx * 4.5f
            irisClosure = (irisClosure - dt * shutterRate).coerceAtLeast(0f)
            moving = true
        }

        // 3. Face 39: Pinball spring plunger + steel ball bumper physics
        if (pinballClinkCooldown > 0f) pinballClinkCooldown = (pinballClinkCooldown - dt).coerceAtLeast(0f)
        if (!plungerDragging && (plungerPull > 0.004f || abs(plungerVel) > 0.02f)) {
            plungerVel += (-plungerPull * 220f - plungerVel * 18f) * dt
            plungerPull = (plungerPull + plungerVel * dt).coerceAtLeast(0f)
            if (plungerPull == 0f) plungerVel = 0f
            moving = true
        }
        for (i in bumperGlow.indices) {
            if (bumperGlow[i] > 0.01f) {
                bumperGlow[i] = (bumperGlow[i] - dt * 3.5f).coerceAtLeast(0f)
                moving = true
            }
        }
        if (pinBallActive) {
            val gravX = (-sensor.gravityX / 9.8f).coerceIn(-0.8f, 0.8f) * 1.4f
            pinBallVu = (pinBallVu + gravX * dt) * exp(-0.42f * dt)
            pinBallVv = (pinBallVv + 2.85f * dt) * exp(-0.35f * dt)
            pinBallU += pinBallVu * dt
            pinBallV += pinBallVv * dt

            val br = 0.068f
            // Outer pinball arena bounds (-0.68..0.64, -0.68..0.56)
            if (pinBallU < -0.68f + br) {
                pinBallU = -0.68f + br; pinBallVu = abs(pinBallVu) * 0.78f
            } else if (pinBallU > 0.64f - br) {
                pinBallU = 0.64f - br; pinBallVu = -abs(pinBallVu) * 0.78f
            }
            if (pinBallV < -0.68f + br) {
                pinBallV = -0.68f + br; pinBallVv = abs(pinBallVv) * 0.78f
            }
            // Bumper bell collisions!
            for (i in bumpers.indices) {
                val (bu, bv) = bumpers[i]
                val dx = pinBallU - bu
                val dy = pinBallV - bv
                val dist = hypot(dx, dy)
                val minD = 0.145f + br
                if (dist < minD && dist > 1e-4f) {
                    val nx = dx / dist
                    val ny = dy / dist
                    pinBallU = bu + nx * minD
                    pinBallV = bv + ny * minD
                    pinBallVu = nx * 2.65f
                    pinBallVv = ny * 2.65f - 0.55f
                    bumperGlow[i] = 1f
                    pinballScore += 10
                    if (isBankGVisible && activeFace == MonolithFace.KLIK && pinballClinkCooldown <= 0f) {
                        pinballClinkCooldown = 0.05f
                        events.add(FidgetEvent.BallClink(1.12f + i * 0.12f))
                        events.add(FidgetEvent.SynthNote(2 + i * 2))
                        bankB.boostFlow(0.08f, events)
                    }
                }
            }
            // Drain back into plunger chute
            if (pinBallV > 0.56f) {
                pinBallActive = false
                pinBallU = 0.56f
                pinBallV = 0.30f
                pinBallVu = 0f
                pinBallVv = 0f
            }
            moving = true
        }

        // 4. Face 40: Diver's watch bezel coasting & block flash
        if (bezelBlockCooldown > 0f) bezelBlockCooldown = (bezelBlockCooldown - dt).coerceAtLeast(0f)
        if (bezelBlockFlash > 0.01f) {
            bezelBlockFlash = (bezelBlockFlash - dt * 4.5f).coerceAtLeast(0f)
            moving = true
        }
        if (abs(bezelVel) > 0.05f) {
            bezelAngle += bezelVel * dt
            bezelVel *= exp(-5.2f * dt)
            if (isBankGVisible && activeFace == MonolithFace.BULUB) {
                checkBezelClicks(bankB, events)
            }
            moving = true
        } else bezelVel = 0f

        // 5. Face 41: Rotary dial governor spring return with exact metered pulse ticks!
        if (rotaryReturning) {
            val returnRate = 2.65f // realistic vintage mechanical governor speed
            rotaryAngle = (rotaryAngle - returnRate * dt).coerceAtLeast(0f)
            val pulse = floor(rotaryAngle / 0.36f).toInt()
            if (pulse != lastGovernorPulse) {
                lastGovernorPulse = pulse
                if (isBankGVisible && activeFace == MonolithFace.CARK) {
                    events.add(FidgetEvent.Tick(1.06f))
                }
            }
            if (rotaryAngle <= 0.002f) {
                rotaryAngle = 0f
                rotaryReturning = false
                if (isBankGVisible && activeFace == MonolithFace.CARK) {
                    events.add(FidgetEvent.RatchetClunk(0.92f))
                }
            }
            moving = true
        }

        // 6. Face 42: 3-Architecture Spring Bench physics
        if (!coilDragging && (abs(coilDisp) > 0.004f || abs(coilVel) > 0.01f)) {
            coilVel += (-coilDisp * 95f - coilVel * 2.8f) * dt
            coilDisp = (coilDisp + coilVel * dt).coerceIn(-1f, 1f)
            moving = true
        } else if (!coilDragging) {
            coilDisp = 0f; coilVel = 0f
        }

        val targetLeaf = if (leafInverted) 1f else -1f
        if (abs(targetLeaf - leafAnim) > 0.005f) {
            leafAnim += (targetLeaf - leafAnim) * (1f - exp(-30f * dt))
            moving = true
        } else leafAnim = targetLeaf

        if (!spiralDragging && (spiralWind > 0.004f || abs(spiralVel) > 0.02f)) {
            spiralVel += (-spiralWind * 34f - spiralVel * 4.5f) * dt
            spiralWind = (spiralWind + spiralVel * dt).coerceIn(0f, 1f)
            val tick = (spiralWind * 14f).roundToInt()
            if (tick != lastSpiralTick) {
                lastSpiralTick = tick
                if (isBankGVisible && activeFace == MonolithFace.SARKAC) {
                    events.add(FidgetEvent.Tick(0.88f + spiralWind * 0.52f))
                }
            }
            if (spiralWind <= 0.004f && abs(spiralVel) < 0.08f) {
                spiralWind = 0f; spiralVel = 0f
            }
            moving = true
        }

        return moving
    }
}
