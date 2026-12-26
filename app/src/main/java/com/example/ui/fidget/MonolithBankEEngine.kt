package com.example.ui.fidget

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Real-time hardware sensor fusion telemetry fed directly from Android SensorManager:
 * TYPE_GYROSCOPE + TYPE_ACCELEROMETER + TYPE_MAGNETIC_FIELD + TYPE_LIGHT.
 */
class MonolithSensorFusion {
    // Low-pass gravity vector in screen-remapped coordinates (m/s^2)
    var gravityX: Float = 0f
    var gravityY: Float = 0f
    var gravityZ: Float = 9.81f

    // High-pass linear shock / wrist-flick jolt (m/s^2)
    var linearJoltX: Float = 0f
    var linearJoltY: Float = 0f
    var linearJoltMag: Float = 0f

    // Real Gyroscope angular velocities (rad/s) in screen-remapped coordinates
    var gyroX: Float = 0f
    var gyroY: Float = 0f
    var gyroZ: Float = 0f
    var hasGyroHardware: Boolean = false

    // Smooth gyroscopic wrist-parallax offsets for real weighted 3D analog inertia
    var gyroParallaxYaw: Float = 0f
    var gyroParallaxPitch: Float = 0f

    // Real Magnetometer (microTesla) + tilt-compensated geomagnetic heading (radians)
    var magX: Float = 0f
    var magY: Float = 0f
    var magZ: Float = 0f
    var magStrengthUt: Float = 45f
    var headingRad: Float = 0f
    var hasMagHardware: Boolean = false

    // Real Ambient Light sensor (lux) for studio specular breathing
    var ambientLux: Float = 220f
    var lightFactor: Float = 0.5f // 0..1 normalized studio brightness

    fun onAccelerometer(ax: Float, ay: Float, az: Float) {
        val alpha = 0.18f
        gravityX += (ax - gravityX) * alpha
        gravityY += (ay - gravityY) * alpha
        gravityZ += (az - gravityZ) * alpha

        linearJoltX = ax - gravityX
        linearJoltY = ay - gravityY
        val jz = az - gravityZ
        val mag = kotlin.math.sqrt(linearJoltX * linearJoltX + linearJoltY * linearJoltY + jz * jz)
        linearJoltMag = linearJoltMag * 0.65f + mag * 0.35f
        recomputeHeading()
    }

    fun onGyroscope(gx: Float, gy: Float, gz: Float) {
        hasGyroHardware = true
        // Mild low-pass filter to kill MEMS noise while keeping crisp wrist-flick response
        gyroX = gyroX * 0.35f + gx * 0.65f
        gyroY = gyroY * 0.35f + gy * 0.65f
        gyroZ = gyroZ * 0.35f + gz * 0.65f
    }

    fun onMagnetometer(mx: Float, my: Float, mz: Float) {
        hasMagHardware = true
        magX = magX * 0.72f + mx * 0.28f
        magY = magY * 0.72f + my * 0.28f
        magZ = magZ * 0.72f + mz * 0.28f
        magStrengthUt = kotlin.math.sqrt(magX * magX + magY * magY + magZ * magZ)
        recomputeHeading()
    }

    fun onLight(lux: Float) {
        ambientLux = ambientLux * 0.85f + lux.coerceIn(0f, 10000f) * 0.15f
        lightFactor = (kotlin.math.ln1p(ambientLux.toDouble()) / kotlin.math.ln1p(2500.0))
            .toFloat()
            .coerceIn(0.15f, 1f)
    }

    private fun recomputeHeading() {
        if (!hasMagHardware) return
        // Cross product tilt-compensated North projection
        val gNorm = kotlin.math.sqrt(gravityX * gravityX + gravityY * gravityY + gravityZ * gravityZ)
            .coerceAtLeast(0.1f)
        val nx = gravityX / gNorm
        val ny = gravityY / gNorm
        val nz = gravityZ / gNorm

        // East = Mag x Gravity
        val ex = magY * nz - magZ * ny
        val ey = magZ * nx - magX * nz
        val ez = magX * ny - magY * nx
        val eNorm = kotlin.math.sqrt(ex * ex + ey * ey + ez * ez)
        if (eNorm < 0.05f) return

        // North = Gravity x East
        val hx = ny * (ez / eNorm) - nz * (ey / eNorm)
        val hy = nz * (ex / eNorm) - nx * (ez / eNorm)
        val targetHeading = atan2(hx, hy)

        var diff = (targetHeading - headingRad) % (2f * PI.toFloat())
        if (diff > PI.toFloat()) diff -= 2f * PI.toFloat()
        if (diff < -PI.toFloat()) diff += 2f * PI.toFloat()
        headingRad = (headingRad + diff * 0.22f)
    }

    /** Advances gyroscopic weighted parallax spring return (feels like holding a real weighted cube!). */
    fun stepParallax(dt: Float, enabled: Boolean) {
        if (!enabled) {
            gyroParallaxYaw *= exp(-10f * dt)
            gyroParallaxPitch *= exp(-10f * dt)
            return
        }
        // Gyro angular rate imparts weighted lag opposite to wrist twist, then springs gently back to center
        val targetYaw = (-gyroY * 0.095f).coerceIn(-0.28f, 0.28f)
        val targetPitch = (gyroX * 0.095f).coerceIn(-0.28f, 0.28f)
        val k = 1f - exp(-12f * dt)
        gyroParallaxYaw += (targetYaw - gyroParallaxYaw) * k
        gyroParallaxPitch += (targetPitch - gyroParallaxPitch) * k
        // Decay raw gyro gently in case sensor pauses
        val gDecay = exp(-4.5f * dt)
        gyroX *= gDecay
        gyroY *= gDecay
        gyroZ *= gDecay
        linearJoltMag *= exp(-6f * dt)
    }
}

data class MercuryDrop(
    var x: Float,
    var y: Float,
    var vx: Float = 0f,
    var vy: Float = 0f,
    val radius: Float
)

data class MazeWall(val u1: Float, val v1: Float, val u2: Float, val v2: Float)

/**
 * Pure Kotlin hardware-sensor-native analog fidget engine for Bank E ("M-05 SENSÖR"):
 *  - Face 25 (VOLAN): TERAZİ   — Braun Precision Bullseye Spirit Level (Accelerometer + Gyro Fluid)
 *  - Face 26 (SALTER): ROTOR   — Swiss Automatic Watch Winding Rotor & Mainspring (Gyro-Z + Gravity)
 *  - Face 27 (KLIK): LABİRENT  — Braun Brass Tilt-Labyrinth Chrome Marble Maze (Tilt + Jolt Physics)
 *  - Face 28 (BULUB): CIVA     — 12-Droplet Liquid Mercury / Ferrofluid Dish (Tilt + Gyro + Magnet)
 *  - Face 29 (CARK): KUZEY     — Real Geomagnetic Expedition Compass & Live µT Flux Meter
 *  - Face 30 (SARKAC): SİSMİK  — Live 3-Axis Analog Gyro/G-Force Seismograph Plotter
 */
class MonolithBankEState {
    // ---- Face 25: TERAZİ (Precision Bullseye Spirit Level) ----
    var bubbleU: Float = 0f
    var bubbleV: Float = 0f
    var bubbleVu: Float = 0f
    var bubbleVv: Float = 0f
    var levelTareX: Float = 0f
    var levelTareY: Float = 0f
    var levelTiltDeg: Float = 0f
    var isDeadLevel: Boolean = false
    private var wasDeadLevel: Boolean = false

    // ---- Face 26: ROTOR (Swiss Automatic Watch Winding Rotor) ----
    var rotorAngle: Float = 0.6f
    var rotorVel: Float = 0f
    var balancePhase: Float = 0f
    var powerReserve: Float = 0.25f // 0..1 mainspring charge
    var rotorUnwinding: Boolean = false
    private var lastRotorClickTooth: Int = 0
    private var rotorUnwindTickAccum: Float = 0f

    // ---- Face 27: LABİRENT (Braun Brass Tilt Labyrinth) ----
    var mazeIndex: Int = 0
    var mazeBallU: Float = -0.52f
    var mazeBallV: Float = -0.52f
    var mazeBallVu: Float = 0f
    var mazeBallVv: Float = 0f
    var mazeGoalU: Float = 0.52f
    var mazeGoalV: Float = 0.36f
    var mazeCompletedCount: Int = 0
    var mazeWinFlash: Float = 0f
    private var mazeClinkCooldown: Float = 0f

    val mazeLayouts: List<List<MazeWall>> = listOf(
        // Layout 0: Architectural S-Corridor
        listOf(
            MazeWall(-0.70f, -0.26f, 0.24f, -0.20f),
            MazeWall(-0.24f, 0.14f, 0.70f, 0.20f),
            MazeWall(0.24f, -0.70f, 0.30f, -0.42f)
        ),
        // Layout 1: Braun Asymmetric Gallery
        listOf(
            MazeWall(-0.34f, -0.70f, -0.28f, 0.08f),
            MazeWall(0.08f, -0.34f, 0.14f, 0.48f),
            MazeWall(0.14f, -0.34f, 0.48f, -0.28f),
            MazeWall(-0.70f, 0.24f, -0.14f, 0.30f)
        ),
        // Layout 2: Concentric Vault Chamber
        listOf(
            MazeWall(-0.42f, -0.42f, 0.42f, -0.36f),
            MazeWall(0.36f, -0.36f, 0.42f, 0.18f),
            MazeWall(-0.42f, -0.02f, 0.10f, 0.04f),
            MazeWall(-0.18f, 0.24f, 0.42f, 0.30f)
        )
    )

    // ---- Face 28: CIVA (12-Droplet Liquid Mercury / Ferrofluid Dish) ----
    val droplets: Array<MercuryDrop> = Array(12) { i ->
        val a = (i * 2.0 * PI / 12.0).toFloat()
        val r = if (i % 2 == 0) 0.22f else 0.40f
        MercuryDrop(
            x = cos(a) * r,
            y = sin(a) * r,
            radius = 0.068f + (i % 3) * 0.015f
        )
    }
    private var mercuryPopCooldown: Float = 0f

    // ---- Face 29: KUZEY (Real Geomagnetic Compass & Tesla Flux Meter) ----
    var compassNeedleRad: Float = 0f
    var compassNeedleVel: Float = 0f
    var compassBearingLockRad: Float? = null
    var compassHeadingDeg: Int = 0
    var compassFluxUt: Float = 45f

    // ---- Face 30: SİSMİK (Live 3-Axis Analog Seismograph Plotter) ----
    companion object {
        const val SEISMIC_SAMPLES = 44
    }
    val seismicTraceX: FloatArray = FloatArray(SEISMIC_SAMPLES) { 0f }
    val seismicTraceY: FloatArray = FloatArray(SEISMIC_SAMPLES) { 0f }
    val seismicTraceGyro: FloatArray = FloatArray(SEISMIC_SAMPLES) { 0f }
    var seismicGain: Float = 1.5f // cycles 1.0f -> 1.8f -> 3.0f
    var seismicPeakG: Float = 0f
    private var seismicSampleAccum: Float = 0f
    private var seismicTickCooldown: Float = 0f

    // ========================================================================================
    // FACE 25: TERAZİ Actions
    // ========================================================================================

    fun tareSpiritLevel(sensor: MonolithSensorFusion, events: MutableList<FidgetEvent>) {
        levelTareX = sensor.gravityX
        levelTareY = sensor.gravityY
        events.add(FidgetEvent.RatchetClunk(1.12f))
    }

    fun resetSpiritLevelTare(events: MutableList<FidgetEvent>) {
        levelTareX = 0f
        levelTareY = 0f
        events.add(FidgetEvent.Tick(0.95f))
    }

    // ========================================================================================
    // FACE 26: ROTOR Actions
    // ========================================================================================

    fun spinRotorBy(deltaRad: Float, bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        rotorAngle += deltaRad
        powerReserve = (powerReserve + abs(deltaRad) * 0.024f).coerceIn(0f, 1f)
        checkRotorClicks(bankB, events, audible = true)
    }

    fun releaseRotorFling(vel: Float) {
        rotorVel = vel.coerceIn(-34f, 34f)
    }

    fun releaseWatchMainspring(bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        if (powerReserve < 0.04f) {
            events.add(FidgetEvent.Tick(0.76f))
            return
        }
        rotorUnwinding = true
        rotorVel = -26f * (0.45f + powerReserve)
        events.add(FidgetEvent.Eject)
        bankB.boostFlow(0.22f, events)
    }

    private fun checkRotorClicks(bankB: MonolithBankBState, events: MutableList<FidgetEvent>, audible: Boolean) {
        val step = (2.0 * PI / 32.0).toFloat()
        val tooth = floor(rotorAngle / step).toInt()
        if (tooth != lastRotorClickTooth) {
            lastRotorClickTooth = tooth
            if (audible) {
                val speedNorm = (abs(rotorVel) / 24f).coerceIn(0f, 1f)
                events.add(FidgetEvent.Tick(0.92f + speedNorm * 0.52f))
                bankB.boostFlow(0.025f, events)
            }
        }
    }

    // ========================================================================================
    // FACE 27: LABİRENT Actions
    // ========================================================================================

    fun nextMazeLayout(events: MutableList<FidgetEvent>) {
        mazeIndex = (mazeIndex + 1) % mazeLayouts.size
        resetMazeBall()
        events.add(FidgetEvent.RatchetClunk(1.06f))
    }

    fun nudgeMazeBall(vx: Float, vy: Float) {
        mazeBallVu = (mazeBallVu + vx).coerceIn(-3.2f, 3.2f)
        mazeBallVv = (mazeBallVv + vy).coerceIn(-3.2f, 3.2f)
    }

    private fun resetMazeBall() {
        mazeBallU = -0.52f
        mazeBallV = -0.52f
        mazeBallVu = 0f
        mazeBallVv = 0f
    }

    // ========================================================================================
    // FACE 28: CIVA Actions
    // ========================================================================================

    fun swirlMercuryAt(u: Float, v: Float, vx: Float, vy: Float, bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        var splashed = false
        for (d in droplets) {
            val dx = d.x - u
            val dy = d.y - v
            val dist = hypot(dx, dy)
            if (dist < 0.42f) {
                val weight = (1f - dist / 0.42f)
                d.vx = (d.vx + vx * weight).coerceIn(-3.6f, 3.6f)
                d.vy = (d.vy + vy * weight).coerceIn(-3.6f, 3.6f)
                splashed = true
            }
        }
        if (splashed && mercuryPopCooldown <= 0f) {
            mercuryPopCooldown = 0.08f
            events.add(FidgetEvent.BubblePop(0.95f + (abs(vx) + abs(vy)).coerceAtMost(2f) * 0.15f))
            bankB.boostFlow(0.04f, events)
        }
    }

    // ========================================================================================
    // FACE 29: KUZEY Actions
    // ========================================================================================

    fun toggleCompassBearingLock(events: MutableList<FidgetEvent>) {
        compassBearingLockRad = if (compassBearingLockRad == null) compassNeedleRad else null
        events.add(FidgetEvent.RatchetClunk(if (compassBearingLockRad != null) 1.18f else 0.88f))
    }

    // ========================================================================================
    // FACE 30: SİSMİK Actions
    // ========================================================================================

    fun cycleSeismicGain(events: MutableList<FidgetEvent>) {
        seismicGain = when {
            seismicGain < 1.3f -> 1.8f
            seismicGain < 2.4f -> 3.0f
            else -> 1.0f
        }
        events.add(FidgetEvent.RatchetClunk(0.90f + seismicGain * 0.12f))
    }

    fun injectSeismicTapImpulse(bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        val last = SEISMIC_SAMPLES - 1
        seismicTraceX[last] = 0.85f
        seismicTraceY[last] = -0.75f
        seismicTraceGyro[last] = 0.92f
        seismicPeakG = maxOf(seismicPeakG, 2.4f)
        events.add(FidgetEvent.Tick(1.32f))
        bankB.boostFlow(0.08f, events)
    }

    // ========================================================================================
    // Master Real-Sensor Physics Step for Bank E
    // ========================================================================================

    fun step(
        dt: Float,
        isBankEVisible: Boolean,
        activeFace: MonolithFace,
        sensor: MonolithSensorFusion,
        bankB: MonolithBankBState,
        events: MutableList<FidgetEvent>
    ): Boolean {
        var moving = false
        val relGx = sensor.gravityX - levelTareX
        val relGy = sensor.gravityY - levelTareY

        // ---- Face 25: TERAZİ (Fluid Spirit Level) ----
        // Bubble floats UPWARD against gravity!
        val targetBu = (relGx / 4.2f).coerceIn(-0.60f, 0.60f)
        val targetBv = (-relGy / 4.2f).coerceIn(-0.60f, 0.60f)
        // Viscous fluid second-order spring + gyro slosh coupling
        val fluidStiff = 42f
        val fluidDamp = 9.5f
        bubbleVu += ((targetBu - bubbleU) * fluidStiff + sensor.gyroY * 0.55f - bubbleVu * fluidDamp) * dt
        bubbleVv += ((targetBv - bubbleV) * fluidStiff - sensor.gyroX * 0.55f - bubbleVv * fluidDamp) * dt
        bubbleU += bubbleVu * dt
        bubbleV += bubbleVv * dt
        val br = hypot(bubbleU, bubbleV)
        if (br > 0.56f && br > 1e-4f) {
            bubbleU = (bubbleU / br) * 0.56f
            bubbleV = (bubbleV / br) * 0.56f
            bubbleVu *= -0.25f
            bubbleVv *= -0.25f
        }
        val tiltRad = atan2(hypot(relGx, relGy), abs(sensor.gravityZ).coerceAtLeast(0.5f))
        levelTiltDeg = (tiltRad * 180.0 / PI).toFloat().coerceIn(0f, 90f)
        isDeadLevel = levelTiltDeg < 2.2f && hypot(bubbleU, bubbleV) < 0.085f
        if (isBankEVisible && activeFace == MonolithFace.VOLAN) {
            if (isDeadLevel && !wasDeadLevel) {
                events.add(FidgetEvent.SynthNote(5))
                bankB.boostFlow(0.16f, events)
            }
            wasDeadLevel = isDeadLevel
            moving = true
        } else {
            wasDeadLevel = isDeadLevel
        }

        // ---- Face 26: ROTOR (Automatic Watch Winding Rotor) ----
        // Real gravity torque pulls heavy brass half-moon downward + real Gyro-Z wrist twist accelerates it!
        val gravAngle = atan2(sensor.gravityY, -sensor.gravityX)
        val gravMag = hypot(sensor.gravityX, sensor.gravityY).coerceAtMost(9.81f)
        val gravTorque = sin(gravAngle - rotorAngle) * (gravMag * 1.65f)
        val gyroTorque = -sensor.gyroZ * 14.5f
        val joltKick = if (sensor.linearJoltMag > 3.2f) sensor.linearJoltX * 2.2f else 0f

        if (rotorUnwinding) {
            powerReserve = (powerReserve - dt * 0.48f).coerceAtLeast(0f)
            rotorUnwindTickAccum += dt
            if (rotorUnwindTickAccum >= 0.042f) {
                rotorUnwindTickAccum = 0f
                if (isBankEVisible && activeFace == MonolithFace.SALTER) {
                    events.add(FidgetEvent.Tick(0.95f + powerReserve * 0.65f))
                }
            }
            if (powerReserve <= 0.002f) {
                powerReserve = 0f
                rotorUnwinding = false
            }
            moving = true
        }

        rotorVel = (rotorVel + (gravTorque + gyroTorque + joltKick) * dt) * exp(-1.15f * dt)
        rotorAngle += rotorVel * dt
        if (abs(rotorVel) > 0.4f) {
            powerReserve = (powerReserve + abs(rotorVel) * dt * 0.015f).coerceIn(0f, 1f)
            checkRotorClicks(bankB, events, audible = isBankEVisible && activeFace == MonolithFace.SALTER)
        }
        // Balance wheel ticks faster when mainspring is charged!
        if (powerReserve > 0.01f) {
            balancePhase += dt * (12f + powerReserve * 14f)
            powerReserve = (powerReserve - dt * 0.012f).coerceAtLeast(0f)
        }
        if (isBankEVisible && activeFace == MonolithFace.SALTER) {
            moving = true
        }

        // ---- Face 27: LABİRENT (Brass Tilt-Labyrinth Chrome Marble) ----
        if (mazeClinkCooldown > 0f) mazeClinkCooldown = (mazeClinkCooldown - dt).coerceAtLeast(0f)
        if (mazeWinFlash > 0.01f) {
            mazeWinFlash = (mazeWinFlash - dt * 1.4f).coerceAtLeast(0f)
            moving = true
        }
        if (isBankEVisible && activeFace == MonolithFace.KLIK) {
            val gx = (-sensor.gravityX / 5.5f).coerceIn(-1.4f, 1.4f) * 2.8f + sensor.gyroY * 0.35f
            val gy = ((sensor.gravityY - 2.2f) / 5.5f).coerceIn(-1.4f, 1.4f) * 2.8f - sensor.gyroX * 0.35f
            mazeBallVu = (mazeBallVu + gx * dt) * exp(-1.65f * dt)
            mazeBallVv = (mazeBallVv + gy * dt) * exp(-1.65f * dt)
            mazeBallU += mazeBallVu * dt
            mazeBallV += mazeBallVv * dt

            val r = 0.072f
            // Outer tray walls (-0.70..0.70 horizontally, -0.70..0.48 vertically)
            if (mazeBallU < -0.70f + r) {
                mazeBallU = -0.70f + r
                if (abs(mazeBallVu) > 0.35f) emitMazeClink(abs(mazeBallVu), events)
                mazeBallVu = abs(mazeBallVu) * 0.52f
            } else if (mazeBallU > 0.70f - r) {
                mazeBallU = 0.70f - r
                if (abs(mazeBallVu) > 0.35f) emitMazeClink(abs(mazeBallVu), events)
                mazeBallVu = -abs(mazeBallVu) * 0.52f
            }
            if (mazeBallV < -0.70f + r) {
                mazeBallV = -0.70f + r
                if (abs(mazeBallVv) > 0.35f) emitMazeClink(abs(mazeBallVv), events)
                mazeBallVv = abs(mazeBallVv) * 0.52f
            } else if (mazeBallV > 0.48f - r) {
                mazeBallV = 0.48f - r
                if (abs(mazeBallVv) > 0.35f) emitMazeClink(abs(mazeBallVv), events)
                mazeBallVv = -abs(mazeBallVv) * 0.52f
            }

            // Internal brass walls AABB circle collision
            for (wall in mazeLayouts[mazeIndex]) {
                val closestU = mazeBallU.coerceIn(wall.u1, wall.u2)
                val closestV = mazeBallV.coerceIn(wall.v1, wall.v2)
                val dx = mazeBallU - closestU
                val dy = mazeBallV - closestV
                val dist = hypot(dx, dy)
                if (dist < r && dist > 1e-4f) {
                    val nx = dx / dist
                    val ny = dy / dist
                    mazeBallU = closestU + nx * r
                    mazeBallV = closestV + ny * r
                    val vn = mazeBallVu * nx + mazeBallVv * ny
                    if (vn < 0f) {
                        mazeBallVu -= 1.55f * vn * nx
                        mazeBallVv -= 1.55f * vn * ny
                        if (abs(vn) > 0.32f) emitMazeClink(abs(vn), events)
                    }
                }
            }

            // Target brass pocket capture!
            if (hypot(mazeBallU - mazeGoalU, mazeBallV - mazeGoalV) < 0.11f) {
                mazeCompletedCount += 1
                mazeWinFlash = 1f
                mazeIndex = (mazeIndex + 1) % mazeLayouts.size
                resetMazeBall()
                events.add(FidgetEvent.OverdriveChime)
                bankB.boostFlow(0.45f, events)
            }
            moving = true
        }

        // ---- Face 28: CIVA (12-Droplet Liquid Mercury Dish) ----
        if (mercuryPopCooldown > 0f) mercuryPopCooldown = (mercuryPopCooldown - dt).coerceAtLeast(0f)
        if (isBankEVisible && activeFace == MonolithFace.BULUB) {
            val gx = (-sensor.gravityX / 5.2f).coerceIn(-1.5f, 1.5f) * 3.1f
            val gy = ((sensor.gravityY - 2.0f) / 5.2f).coerceIn(-1.5f, 1.5f) * 3.1f
            val swirl = sensor.gyroZ * 1.4f
            val joltScatter = if (sensor.linearJoltMag > 5.5f) 1.6f else 0f

            for (i in droplets.indices) {
                val d = droplets[i]
                // Gravity + Coriolis wrist-swirl + gentle dish centering bowl
                val swX = -d.y * swirl
                val swY = d.x * swirl
                val bowlX = -d.x * 0.45f
                val bowlY = -d.y * 0.45f
                d.vx = (d.vx + (gx + swX + bowlX + sensor.linearJoltX * joltScatter * 0.15f) * dt) * exp(-1.5f * dt)
                d.vy = (d.vy + (gy + swY + bowlY + sensor.linearJoltY * joltScatter * 0.15f) * dt) * exp(-1.5f * dt)
                d.x += d.vx * dt
                d.y += d.vy * dt

                val maxR = 0.68f - d.radius
                val dist = hypot(d.x, d.y)
                if (dist > maxR && dist > 1e-4f) {
                    val nx = d.x / dist
                    val ny = d.y / dist
                    d.x = nx * maxR
                    d.y = ny * maxR
                    val vn = d.vx * nx + d.vy * ny
                    if (vn > 0f) {
                        d.vx -= 1.45f * vn * nx
                        d.vy -= 1.45f * vn * ny
                        if (vn > 0.75f && mercuryPopCooldown <= 0f) {
                            mercuryPopCooldown = 0.08f
                            events.add(FidgetEvent.BubblePop(0.88f + (vn * 0.15f).coerceAtMost(0.45f)))
                        }
                    }
                }
            }

            // Cohesive surface tension pull at medium range + elastic separation on contact
            for (i in droplets.indices) {
                for (j in i + 1 until droplets.size) {
                    val a = droplets[i]
                    val b = droplets[j]
                    val dx = b.x - a.x
                    val dy = b.y - a.y
                    val dist = hypot(dx, dy)
                    val minDist = (a.radius + b.radius) * 0.92f
                    if (dist < minDist && dist > 1e-4f) {
                        val nx = dx / dist
                        val ny = dy / dist
                        val overlap = (minDist - dist) * 0.5f
                        a.x -= nx * overlap; a.y -= ny * overlap
                        b.x += nx * overlap; b.y += ny * overlap
                        val relN = (b.vx - a.vx) * nx + (b.vy - a.vy) * ny
                        if (relN < 0f) {
                            val imp = -0.82f * relN
                            a.vx -= imp * nx; a.vy -= imp * ny
                            b.vx += imp * nx; b.vy += imp * ny
                        }
                    } else if (dist < minDist * 2.1f && dist > 1e-4f) {
                        // Gentle mercury surface-tension attraction
                        val pull = 0.42f * dt
                        val nx = dx / dist
                        val ny = dy / dist
                        a.vx += nx * pull; a.vy += ny * pull
                        b.vx -= nx * pull; b.vy -= ny * pull
                    }
                }
            }
            moving = true
        }

        // ---- Face 29: KUZEY (Real Geomagnetic Compass) ----
        val targetHeading = if (sensor.hasMagHardware) -sensor.headingRad else (compassNeedleRad - sensor.gyroZ * dt)
        var hDiff = (targetHeading - compassNeedleRad) % (2f * PI.toFloat())
        if (hDiff > PI.toFloat()) hDiff -= 2f * PI.toFloat()
        if (hDiff < -PI.toFloat()) hDiff += 2f * PI.toFloat()
        compassNeedleVel += (hDiff * 48f - compassNeedleVel * 8.5f) * dt
        compassNeedleRad += compassNeedleVel * dt
        val deg = ((-compassNeedleRad * 180.0 / PI).roundToInt()).mod(360)
        compassHeadingDeg = deg
        compassFluxUt = sensor.magStrengthUt
        if (isBankEVisible && activeFace == MonolithFace.CARK) {
            moving = true
        }

        // ---- Face 30: SİSMİK (Live 3-Axis Analog Seismograph) ----
        if (seismicTickCooldown > 0f) seismicTickCooldown = (seismicTickCooldown - dt).coerceAtLeast(0f)
        if (isBankEVisible && activeFace == MonolithFace.SARKAC) {
            seismicSampleAccum += dt
            if (seismicSampleAccum >= 0.032f) {
                seismicSampleAccum = 0f
                // Shift traces left
                for (i in 0 until SEISMIC_SAMPLES - 1) {
                    seismicTraceX[i] = seismicTraceX[i + 1]
                    seismicTraceY[i] = seismicTraceY[i + 1]
                    seismicTraceGyro[i] = seismicTraceGyro[i + 1]
                }
                val sx = (sensor.linearJoltX * 0.16f * seismicGain).coerceIn(-1f, 1f)
                val sy = (sensor.linearJoltY * 0.16f * seismicGain).coerceIn(-1f, 1f)
                val sg = (sensor.gyroZ * 0.22f * seismicGain).coerceIn(-1f, 1f)
                seismicTraceX[SEISMIC_SAMPLES - 1] = sx
                seismicTraceY[SEISMIC_SAMPLES - 1] = sy
                seismicTraceGyro[SEISMIC_SAMPLES - 1] = sg

                val curG = (sensor.linearJoltMag / 9.81f)
                seismicPeakG = maxOf(curG, seismicPeakG * 0.96f)
                val peakAmp = maxOf(abs(sx), abs(sy), abs(sg))
                if (peakAmp > 0.62f && seismicTickCooldown <= 0f) {
                    seismicTickCooldown = 0.075f
                    events.add(FidgetEvent.Tick(0.88f + peakAmp * 0.55f))
                    bankB.boostFlow(0.035f, events)
                }
            }
            moving = true
        }

        return moving
    }

    private fun emitMazeClink(speed: Float, events: MutableList<FidgetEvent>) {
        if (mazeClinkCooldown <= 0f) {
            mazeClinkCooldown = 0.06f
            events.add(FidgetEvent.BallClink(0.88f + (speed * 0.18f).coerceAtMost(0.45f)))
        }
    }
}
