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
import kotlin.math.sqrt

/**
 * Pure Kotlin 3D vector for zero-dependency perspective projection and lighting math.
 */
data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
    fun dot(o: Vec3): Float = x * o.x + y * o.y + z * o.z
    fun length(): Float = sqrt(x * x + y * y + z * z)
    fun normalized(): Vec3 {
        val len = length()
        return if (len > 1e-6f) Vec3(x / len, y / len, z / len) else Vec3(0f, 0f, 1f)
    }
}

/**
 * The 6 interlocking mechanical faces of the ZAR M-01 Braun 3D Monolith.
 * Each face defines its canonical 3D basis (normal, right uAxis, down vAxis)
 * and magnetic snap orientation (targetYaw, targetPitch).
 */
enum class MonolithFace(
    val index: Int,
    val code: String,
    val label: String,
    val subtitle: String,
    val normal: Vec3,
    val uAxis: Vec3,
    val vAxis: Vec3,
    val targetYaw: Float,
    val targetPitch: Float
) {
    VOLAN(
        index = 0,
        code = "01",
        label = "VOLAN",
        subtitle = "36 Dişli Ağır Volan",
        normal = Vec3(0f, 0f, 1f),
        uAxis = Vec3(1f, 0f, 0f),
        vAxis = Vec3(0f, 1f, 0f),
        targetYaw = 0f,
        targetPitch = 0f
    ),
    SALTER(
        index = 1,
        code = "02",
        label = "ŞALTER",
        subtitle = "4x Şalter & Stüdyo Fader",
        normal = Vec3(1f, 0f, 0f),
        uAxis = Vec3(0f, 0f, -1f),
        vAxis = Vec3(0f, 1f, 0f),
        targetYaw = (-PI / 2.0).toFloat(),
        targetPitch = 0f
    ),
    KLIK(
        index = 2,
        code = "03",
        label = "KLİK",
        subtitle = "ET66 Tuşlar & Sayaç",
        normal = Vec3(0f, 0f, -1f),
        uAxis = Vec3(-1f, 0f, 0f),
        vAxis = Vec3(0f, 1f, 0f),
        targetYaw = PI.toFloat(),
        targetPitch = 0f
    ),
    BULUB(
        index = 3,
        code = "04",
        label = "BÜLÜB",
        subtitle = "Manyetik Çelik Bilyeler",
        normal = Vec3(-1f, 0f, 0f),
        uAxis = Vec3(0f, 0f, 1f),
        vAxis = Vec3(0f, 1f, 0f),
        targetYaw = (PI / 2.0).toFloat(),
        targetPitch = 0f
    ),
    CARK(
        index = 4,
        code = "05",
        label = "ÇARK",
        subtitle = "İkiz Dişli & 6-Durak Mandal",
        normal = Vec3(0f, -1f, 0f),
        uAxis = Vec3(1f, 0f, 0f),
        vAxis = Vec3(0f, 0f, 1f),
        targetYaw = 0f,
        targetPitch = (-PI / 2.0).toFloat()
    ),
    SARKAC(
        index = 5,
        code = "06",
        label = "SARKAÇ",
        subtitle = "Denge Sarkacı & Nefes",
        normal = Vec3(0f, 1f, 0f),
        uAxis = Vec3(1f, 0f, 0f),
        vAxis = Vec3(0f, 0f, -1f),
        targetYaw = 0f,
        targetPitch = (PI / 2.0).toFloat()
    );

    companion object {
        fun fromIndex(idx: Int): MonolithFace = entries[idx.coerceIn(0, entries.lastIndex)]
    }
}

/**
 * Semantic acoustic/haptic events emitted by the physics step.
 */
sealed class FidgetEvent {
    data class Tick(val pitch: Float = 1.0f) : FidgetEvent()
    data class SwitchChanged(val isOn: Boolean) : FidgetEvent()
    data object TapeKey : FidgetEvent()
    data object Eject : FidgetEvent()
    data class BallClink(val pitch: Float = 1.0f) : FidgetEvent()
    data class RatchetClunk(val pitch: Float = 1.0f) : FidgetEvent()
    data object SpringBoing : FidgetEvent()
    data class FaceCrossed(val face: MonolithFace) : FidgetEvent()
    data class BubblePop(val pitch: Float = 1.0f) : FidgetEvent()
    data class DiceClack(val pitch: Float = 1.0f) : FidgetEvent()
    data class SynthNote(val noteIndex: Int) : FidgetEvent()
    data object OverdriveChime : FidgetEvent()
}

data class ProjectedPoint(val x: Float, val y: Float, val depth: Float)

data class FaceRenderProjection(
    val face: MonolithFace,
    val centerDepth: Float,
    val lightIntensity: Float,
    val specularIntensity: Float,
    val normalZ: Float,
    val corners: List<ProjectedPoint>
)

data class SteelBall(
    var x: Float,
    var y: Float,
    var vx: Float = 0f,
    var vy: Float = 0f,
    val radius: Float = 0.125f,
    var trappedDimple: Int = -1
)

/**
 * High-frequency mutable physics state for the ZAR M-01 3D Monolith.
 * Designed for 60-120fps draw-phase updates with zero Compose recompositions during animation.
 */
class MonolithPhysicsEngine {
    companion object {
        const val CAMERA_DISTANCE = 4.6f
        const val FLYWHEEL_TEETH = 36
        const val PRIMARY_GEAR_TEETH = 16
        const val SECONDARY_GEAR_TEETH = 10
        const val DISH_RADIUS = 0.72f
        val LIGHT_DIR = Vec3(-0.42f, -0.58f, 0.70f).normalized()
        val DIMPLES = arrayOf(
            -0.38f to 0f,
            0.38f to 0f,
            0f to -0.38f,
            0f to 0.38f
        )
    }

    // 3D Orientation (radians) & angular velocities
    var yaw: Float = 0.24f
    var pitch: Float = -0.18f
    var yawVel: Float = 0f
    var pitchVel: Float = 0f
    var sensorTiltX: Float = 0f
    var sensorTiltY: Float = 0f
    var isOrbitDragging: Boolean = false
    var isFaceLocked: Boolean = false
    var targetSnapFace: MonolithFace? = MonolithFace.VOLAN
    var activeFace: MonolithFace = MonolithFace.VOLAN
    var activeBank: MonolithBank = MonolithBank.BANK_A
    val bankB: MonolithBankBState = MonolithBankBState()
    val bankC: MonolithBankCState = MonolithBankCState()
    val bankD: MonolithBankDState = MonolithBankDState()
    val bankE: MonolithBankEState = MonolithBankEState()
    val bankF: MonolithBankFState = MonolithBankFState()
    val bankG: MonolithBankGState = MonolithBankGState()
    val sensor: MonolithSensorFusion = MonolithSensorFusion()
    var gyroWeightEnabled: Boolean = true

    // Physically-coupled 3D chassis micro-recoil (tri-sensory visuotactile mass feedback!)
    var recoilYaw: Float = 0f
    var recoilPitch: Float = 0f
    var recoilScale: Float = 0f
    var recoilYawVel: Float = 0f
    var recoilPitchVel: Float = 0f
    var recoilScaleVel: Float = 0f
    private var recoilToggleSign: Float = 1f

    fun applyPhysicalImpulse(event: FidgetEvent) {
        recoilToggleSign = -recoilToggleSign
        when (event) {
            is FidgetEvent.Tick -> {
                recoilScaleVel = (recoilScaleVel - 0.08f).coerceIn(-0.9f, 0.9f)
                recoilYawVel = (recoilYawVel + recoilToggleSign * 0.10f).coerceIn(-1.4f, 1.4f)
            }
            is FidgetEvent.SwitchChanged -> {
                recoilPitchVel = (recoilPitchVel + if (event.isOn) -0.58f else 0.50f).coerceIn(-1.6f, 1.6f)
                recoilScaleVel = (recoilScaleVel - 0.30f).coerceIn(-0.9f, 0.9f)
            }
            FidgetEvent.TapeKey -> {
                recoilScaleVel = (recoilScaleVel - 0.40f).coerceIn(-0.9f, 0.9f)
                recoilPitchVel = (recoilPitchVel + 0.22f).coerceIn(-1.6f, 1.6f)
            }
            FidgetEvent.Eject -> {
                recoilPitchVel = (recoilPitchVel - 0.78f).coerceIn(-1.8f, 1.8f)
                recoilScaleVel = (recoilScaleVel - 0.52f).coerceIn(-1.0f, 1.0f)
            }
            is FidgetEvent.BallClink -> {
                recoilYawVel = (recoilYawVel + recoilToggleSign * 0.28f).coerceIn(-1.4f, 1.4f)
                recoilScaleVel = (recoilScaleVel - 0.16f).coerceIn(-0.9f, 0.9f)
            }
            is FidgetEvent.RatchetClunk, is FidgetEvent.FaceCrossed -> {
                recoilScaleVel = (recoilScaleVel - 0.44f).coerceIn(-1.0f, 1.0f)
                recoilYawVel = (recoilYawVel + recoilToggleSign * 0.46f).coerceIn(-1.6f, 1.6f)
            }
            FidgetEvent.SpringBoing -> {
                recoilYawVel = (recoilYawVel + recoilToggleSign * 0.62f).coerceIn(-1.6f, 1.6f)
                recoilScaleVel = (recoilScaleVel + 0.26f).coerceIn(-0.9f, 0.9f)
            }
            is FidgetEvent.BubblePop -> {
                recoilScaleVel = (recoilScaleVel + 0.36f).coerceIn(-0.9f, 0.9f)
            }
            is FidgetEvent.DiceClack -> {
                recoilYawVel = (recoilYawVel + recoilToggleSign * 0.34f).coerceIn(-1.4f, 1.4f)
                recoilPitchVel = (recoilPitchVel + 0.26f).coerceIn(-1.4f, 1.4f)
            }
            is FidgetEvent.SynthNote -> {
                recoilScaleVel = (recoilScaleVel - 0.14f).coerceIn(-0.9f, 0.9f)
            }
            FidgetEvent.OverdriveChime -> {
                recoilScaleVel = (recoilScaleVel + 0.54f).coerceIn(-1.0f, 1.0f)
            }
        }
    }

    fun switchBank(bank: MonolithBank, events: MutableList<FidgetEvent>) {
        if (activeBank == bank) return
        val dir = if (bank.ordinal > activeBank.ordinal) 1f else -1f
        activeBank = bank
        // Dramatic tactile 3D spin kick when flipping between M-01 Classic, M-02 Fun, and M-03 Hyper!
        yawVel = dir * 7.8f
        targetSnapFace = activeFace
        events.add(FidgetEvent.RatchetClunk(0.92f + bank.ordinal * 0.14f))
        bankB.boostFlow(0.12f, events)
    }

    // Interlocking shared mechanical energy
    var springTension: Float = 0.18f
    var unwindActive: Boolean = false
    var unwindTickAccum: Float = 0f

    // Face 01 — VOLAN (Heavy Flywheel)
    var flywheelAngle: Float = 0f
    var flywheelVel: Float = 0f
    var escapementKick: Float = 0f
    private var lastFlywheelTooth: Int = 0

    // Face 02 — ŞALTER (4 Braun toggles + 2 studio faders)
    val toggles: BooleanArray = booleanArrayOf(true, false, true, false)
    val toggleAnim: FloatArray = floatArrayOf(1f, 0f, 1f, 0f)
    var faderA: Float = 0.65f
    var faderB: Float = 0.35f
    private var lastFaderABucket: Int = 2
    private var lastFaderBBucket: Int = 1

    // Face 03 — KLİK (3 ET66 plungers + 4-digit odometer + eject lever)
    val plungerPressed: BooleanArray = booleanArrayOf(false, false, false)
    val plungerDepth: FloatArray = floatArrayOf(0f, 0f, 0f)
    var odometerCount: Int = 0
    var odometerVisual: Float = 0f
    var ejectLeverPull: Float = 0f

    // Face 04 — BÜLÜB (3 chrome steel ball bearings)
    val balls: Array<SteelBall> = arrayOf(
        SteelBall(-0.38f, 0f, trappedDimple = 0),
        SteelBall(0.38f, 0f, trappedDimple = 1),
        SteelBall(0f, 0.38f, trappedDimple = 3)
    )
    private var ballClinkCooldown: Float = 0f

    // Face 05 — ÇARK (Meshed 16:10 gears + 6-stop Leica selector)
    var primaryGearAngle: Float = 0f
    var primaryGearVel: Float = 0f
    private var lastPrimaryTooth: Int = 0
    var ratchetStop: Int = 2
    var ratchetVisual: Float = 2f

    // Face 06 — SARKAÇ (Weighted harmonic pendulum & breathing escapement)
    var pendulumAngle: Float = 0f
    var pendulumVel: Float = 0f
    var isPendulumHeld: Boolean = false
    var escapementDriveOn: Boolean = false
    var breathPhaseSec: Float = 0f
    private var lastPendulumSign: Int = 0

    // Telemetry snapshot helpers
    val flywheelRpm: Int
        get() = ((abs(flywheelVel) * 60f) / (2f * PI.toFloat())).roundToInt()

    val secondaryGearAngle: Float
        get() = -primaryGearAngle * (PRIMARY_GEAR_TEETH.toFloat() / SECONDARY_GEAR_TEETH.toFloat()) +
            (PI.toFloat() / SECONDARY_GEAR_TEETH.toFloat())

    val activeSwitchCount: Int
        get() = toggles.count { it }

    /** Acoustic harmonic shift influenced by the 4 Braun toggles (interlocking monolith feel). */
    fun switchPitchModifier(): Float = 0.90f + activeSwitchCount * 0.055f

    /** Rotates a 3D point by (yaw, pitch) including subtle accelerometer parallax tilt. */
    fun rotate3D(p: Vec3, yawRad: Float = effectiveYaw(), pitchRad: Float = effectivePitch()): Vec3 {
        val cosY = cos(yawRad)
        val sinY = sin(yawRad)
        val x1 = p.x * cosY + p.z * sinY
        val z1 = -p.x * sinY + p.z * cosY
        val y1 = p.y

        val cosP = cos(pitchRad)
        val sinP = sin(pitchRad)
        val y2 = y1 * cosP - z1 * sinP
        val z2 = y1 * sinP + z1 * cosP
        return Vec3(x1, y2, z2)
    }

    fun effectiveYaw(): Float = yaw + sensorTiltX * 0.085f + sensor.gyroParallaxYaw + recoilYaw
    fun effectivePitch(): Float = pitch + sensorTiltY * 0.085f + sensor.gyroParallaxPitch + recoilPitch
    fun effectiveFocalScale(baseFocalScale: Float): Float = baseFocalScale * (1f + recoilScale)

    /** Projects a 3D point in local monolith coordinates [-1, 1] onto screen pixels. */
    fun projectPoint(
        p: Vec3,
        centerX: Float,
        centerY: Float,
        focalScale: Float,
        yawRad: Float = effectiveYaw(),
        pitchRad: Float = effectivePitch()
    ): ProjectedPoint {
        val r = rotate3D(p, yawRad, pitchRad)
        val denom = (CAMERA_DISTANCE - r.z).coerceAtLeast(0.6f)
        val factor = focalScale / denom
        return ProjectedPoint(
            x = centerX + r.x * factor,
            y = centerY + r.y * factor,
            depth = r.z
        )
    }

    /** Projects a face's local (u, v) in [-1, 1] with optional outward z-extrusion height. */
    fun projectFaceUV(
        face: MonolithFace,
        u: Float,
        v: Float,
        extrude: Float,
        centerX: Float,
        centerY: Float,
        focalScale: Float,
        yawRad: Float = effectiveYaw(),
        pitchRad: Float = effectivePitch()
    ): ProjectedPoint {
        val p = face.normal * (1f + extrude) + face.uAxis * u + face.vAxis * v
        return projectPoint(p, centerX, centerY, focalScale, yawRad, pitchRad)
    }

    /** Returns back-to-front sorted visible faces with real-time directional & specular shading. */
    fun computeVisibleFaces(
        centerX: Float,
        centerY: Float,
        focalScale: Float,
        yawRad: Float = effectiveYaw(),
        pitchRad: Float = effectivePitch()
    ): List<FaceRenderProjection> {
        val viewDir = Vec3(0f, 0f, 1f)
        val halfVec = (LIGHT_DIR + viewDir).normalized()
        val result = ArrayList<FaceRenderProjection>(3)

        for (face in MonolithFace.entries) {
            val rotNormal = rotate3D(face.normal, yawRad, pitchRad)
            // Backface culling: skip faces pointing away from camera
            if (rotNormal.z <= -0.04f) continue

            val center3D = rotate3D(face.normal, yawRad, pitchRad)
            val ndl = rotNormal.dot(LIGHT_DIR).coerceIn(0f, 1f)
            val ndh = rotNormal.dot(halfVec).coerceIn(0f, 1f)
            val specular = ndh * ndh * ndh * ndh * ndh * ndh

            val corners = listOf(
                projectFaceUV(face, -1f, -1f, 0f, centerX, centerY, focalScale, yawRad, pitchRad),
                projectFaceUV(face, 1f, -1f, 0f, centerX, centerY, focalScale, yawRad, pitchRad),
                projectFaceUV(face, 1f, 1f, 0f, centerX, centerY, focalScale, yawRad, pitchRad),
                projectFaceUV(face, -1f, 1f, 0f, centerX, centerY, focalScale, yawRad, pitchRad)
            )
            result.add(
                FaceRenderProjection(
                    face = face,
                    centerDepth = center3D.z,
                    lightIntensity = ndl,
                    specularIntensity = specular,
                    normalZ = rotNormal.z,
                    corners = corners
                )
            )
        }
        result.sortBy { it.centerDepth }
        return result
    }

    /** Finds which of the 6 faces currently points most directly toward the viewer. */
    fun findDominantFace(
        yawRad: Float = yaw,
        pitchRad: Float = pitch
    ): MonolithFace {
        var best = MonolithFace.VOLAN
        var bestZ = Float.NEGATIVE_INFINITY
        for (face in MonolithFace.entries) {
            val z = rotate3D(face.normal, yawRad, pitchRad).z
            if (z > bestZ) {
                bestZ = z
                best = face
            }
        }
        return best
    }

    /**
     * Exact ray-plane intersection mapping a 2D screen touch (sx, sy) into local [-1, 1] UV
     * coordinates on the currently dominant face. Returns null if touch misses the face quad.
     */
    fun unprojectTouchToFaceUV(
        face: MonolithFace,
        sx: Float,
        sy: Float,
        centerX: Float,
        centerY: Float,
        focalScale: Float,
        yawRad: Float = effectiveYaw(),
        pitchRad: Float = effectivePitch()
    ): Pair<Float, Float>? {
        if (focalScale <= 1f) return null
        val nRot = rotate3D(face.normal, yawRad, pitchRad)
        if (nRot.z <= 0.22f) return null

        val uRot = rotate3D(face.uAxis, yawRad, pitchRad)
        val vRot = rotate3D(face.vAxis, yawRad, pitchRad)
        val rayDir = Vec3((sx - centerX) / focalScale, (sy - centerY) / focalScale, -1f)
        val denom = rayDir.dot(nRot)
        if (abs(denom) < 1e-5f) return null

        val camOrigin = Vec3(0f, 0f, CAMERA_DISTANCE)
        val t = (nRot - camOrigin).dot(nRot) / denom
        if (t <= 0f) return null

        val hit = camOrigin + rayDir * t
        val rel = hit - nRot
        val u = rel.dot(uRot)
        val v = rel.dot(vRot)
        if (abs(u) <= 1.06f && abs(v) <= 1.06f) {
            return u.coerceIn(-1f, 1f) to v.coerceIn(-1f, 1f)
        }
        return null
    }

    /** Selects a target face for smooth magnetic orbit rotation from the lower Braun deck. */
    fun snapToFace(face: MonolithFace, events: MutableList<FidgetEvent>) {
        targetSnapFace = face
        yawVel = 0f
        pitchVel = 0f
        if (activeFace != face) {
            activeFace = face
            events.add(FidgetEvent.RatchetClunk(switchPitchModifier()))
        } else {
            events.add(FidgetEvent.Tick(1.05f))
        }
    }

    /** Applies 3D drag orbit deltas from finger movement. */
    fun applyOrbitDrag(deltaYaw: Float, deltaPitch: Float, events: MutableList<FidgetEvent>) {
        if (isFaceLocked) return
        isOrbitDragging = true
        targetSnapFace = null
        yaw = wrapAngle(yaw + deltaYaw)
        pitch = (pitch + deltaPitch).coerceIn(-1.62f, 1.62f)
        val dominant = findDominantFace()
        if (dominant != activeFace) {
            activeFace = dominant
            events.add(FidgetEvent.FaceCrossed(dominant))
        }
    }

    /** Releases orbit drag with angular velocity so the monolith spins with weighted inertia. */
    fun releaseOrbitFling(velYaw: Float, velPitch: Float) {
        isOrbitDragging = false
        if (isFaceLocked) return
        yawVel = velYaw.coerceIn(-14f, 14f)
        pitchVel = velPitch.coerceIn(-12f, 12f)
        targetSnapFace = null
    }

    /** Updates smooth accelerometer tilt (normalized -1..1). */
    fun updateSensorTilt(rawX: Float, rawY: Float) {
        val clampedX = rawX.coerceIn(-1f, 1f)
        val clampedY = rawY.coerceIn(-1f, 1f)
        sensorTiltX += (clampedX - sensorTiltX) * 0.16f
        sensorTiltY += (clampedY - sensorTiltY) * 0.16f
    }

    // ---- Face 01: VOLAN ----

    fun spinFlywheelBy(deltaAngle: Float, events: MutableList<FidgetEvent>) {
        flywheelAngle += deltaAngle
        springTension = (springTension + abs(deltaAngle) * 0.022f).coerceIn(0f, 1f)
        checkFlywheelDetents(events)
    }

    fun releaseFlywheelFling(angularVelocity: Float) {
        flywheelVel = angularVelocity.coerceIn(-42f, 42f)
    }

    private fun checkFlywheelDetents(events: MutableList<FidgetEvent>) {
        val toothStep = (2.0 * PI / FLYWHEEL_TEETH).toFloat()
        val currentTooth = floor(flywheelAngle / toothStep).toInt()
        if (currentTooth != lastFlywheelTooth) {
            lastFlywheelTooth = currentTooth
            escapementKick = 1f
            val speedNorm = (abs(flywheelVel) / 28f).coerceIn(0f, 1f)
            val pitch = (0.86f + speedNorm * 0.56f) * switchPitchModifier()
            events.add(FidgetEvent.Tick(pitch))
            bankB.boostFlow(0.025f, events)
        }
    }

    // ---- Face 02: ŞALTER ----

    fun flipToggle(index: Int, events: MutableList<FidgetEvent>) {
        if (index !in toggles.indices) return
        val next = !toggles[index]
        toggles[index] = next
        odometerCount = (odometerCount + 1) % 10000
        events.add(FidgetEvent.SwitchChanged(next))
        bankB.boostFlow(0.08f, events)
    }

    fun setFader(isLeft: Boolean, normalized: Float, events: MutableList<FidgetEvent>) {
        val clamped = normalized.coerceIn(0f, 1f)
        val bucket = (clamped * 4f).roundToInt()
        if (isLeft) {
            faderA = clamped
            if (bucket != lastFaderABucket) {
                lastFaderABucket = bucket
                events.add(FidgetEvent.Tick(0.92f + bucket * 0.08f))
            }
        } else {
            faderB = clamped
            if (bucket != lastFaderBBucket) {
                lastFaderBBucket = bucket
                events.add(FidgetEvent.Tick(0.92f + bucket * 0.08f))
            }
        }
    }

    // ---- Face 03: KLİK ----

    fun pressPlunger(index: Int, events: MutableList<FidgetEvent>) {
        if (index !in plungerPressed.indices) return
        if (!plungerPressed[index]) {
            plungerPressed[index] = true
            odometerCount = (odometerCount + 1) % 10000
            springTension = (springTension + 0.04f).coerceIn(0f, 1f)
            events.add(FidgetEvent.TapeKey)
            bankB.boostFlow(0.08f, events)
        }
    }

    fun releaseAllPlungers() {
        for (i in plungerPressed.indices) plungerPressed[i] = false
    }

    fun triggerEjectReset(events: MutableList<FidgetEvent>) {
        ejectLeverPull = 1f
        odometerCount = 0
        if (springTension > 0.05f) {
            unwindActive = true
        }
        events.add(FidgetEvent.Eject)
    }

    // ---- Face 04: BÜLÜB ----

    fun impulseBallsAt(u: Float, v: Float, vxImpulse: Float, vyImpulse: Float, events: MutableList<FidgetEvent>) {
        var nearestIdx = 0
        var bestDist = Float.MAX_VALUE
        for (i in balls.indices) {
            val d = hypot(balls[i].x - u, balls[i].y - v)
            if (d < bestDist) {
                bestDist = d
                nearestIdx = i
            }
        }
        if (bestDist < 0.45f) {
            val b = balls[nearestIdx]
            b.vx = (b.vx + vxImpulse).coerceIn(-3.6f, 3.6f)
            b.vy = (b.vy + vyImpulse).coerceIn(-3.6f, 3.6f)
            if (b.trappedDimple != -1) {
                b.trappedDimple = -1
                events.add(FidgetEvent.BallClink(1.12f))
            }
        }
    }

    // ---- Face 05: ÇARK ----

    fun spinPrimaryGearBy(deltaAngle: Float, events: MutableList<FidgetEvent>) {
        primaryGearAngle += deltaAngle
        springTension = (springTension + abs(deltaAngle) * 0.03f).coerceIn(0f, 1f)
        checkGearDetents(events)
    }

    fun releaseGearFling(angularVelocity: Float) {
        primaryGearVel = angularVelocity.coerceIn(-28f, 28f)
    }

    fun stepRatchetSelector(delta: Int, events: MutableList<FidgetEvent>) {
        val next = (ratchetStop + delta).mod(6)
        if (next != ratchetStop) {
            ratchetStop = next
            odometerCount = (odometerCount + 1) % 10000
            events.add(FidgetEvent.RatchetClunk((0.88f + next * 0.05f) * switchPitchModifier()))
        }
    }

    private fun checkGearDetents(events: MutableList<FidgetEvent>) {
        val toothStep = (2.0 * PI / PRIMARY_GEAR_TEETH).toFloat()
        val tooth = floor(primaryGearAngle / toothStep).toInt()
        if (tooth != lastPrimaryTooth) {
            lastPrimaryTooth = tooth
            val speedNorm = (abs(primaryGearVel) / 20f).coerceIn(0f, 1f)
            events.add(FidgetEvent.Tick((0.78f + speedNorm * 0.42f) * switchPitchModifier()))
        }
    }

    // ---- Face 06: SARKAÇ ----

    fun dragPendulumTo(angleRad: Float) {
        isPendulumHeld = true
        pendulumVel = 0f
        // Hyperbolic soft-limit around +-0.92 rad
        val limit = 0.92f
        pendulumAngle = if (abs(angleRad) <= limit) {
            angleRad
        } else {
            val sign = if (angleRad > 0f) 1f else -1f
            val over = abs(angleRad) - limit
            sign * (limit + (0.20f * over) / (over + 0.35f))
        }
    }

    fun releasePendulum(events: MutableList<FidgetEvent>) {
        if (!isPendulumHeld) return
        isPendulumHeld = false
        if (abs(pendulumAngle) > 0.14f) {
            events.add(FidgetEvent.SpringBoing)
        }
    }

    fun toggleEscapementDrive(events: MutableList<FidgetEvent>) {
        escapementDriveOn = !escapementDriveOn
        if (escapementDriveOn && abs(pendulumAngle) < 0.1f && abs(pendulumVel) < 0.2f) {
            pendulumVel = 2.1f
        }
        events.add(FidgetEvent.SwitchChanged(escapementDriveOn))
    }

    /** Triggers a full mechanical unwind cascade from the lower Braun deck ("BOŞALT"). */
    fun triggerMechanicalUnwind(events: MutableList<FidgetEvent>) {
        unwindActive = true
        ejectLeverPull = 1f
        flywheelVel = -22f * (0.4f + springTension)
        primaryGearVel = 14f * (0.4f + springTension)
        pendulumVel = if (pendulumAngle >= 0f) -2.4f else 2.4f
        events.add(FidgetEvent.Eject)
    }

    /**
     * Advances the entire monolith physics by `dt` seconds (clamped for stability).
     * Returns true if visual state is still actively moving (allows Compose frame loop to sleep at idle!).
     */
    fun step(rawDt: Float, events: MutableList<FidgetEvent>): Boolean {
        val dt = rawDt.coerceIn(0.001f, 0.033f)
        var isMoving = false

        // 1. 3D Monolith Orientation & Magnetic Snap
        if (!isOrbitDragging) {
            val target = targetSnapFace
            if (target != null) {
                val dYaw = shortestAngleDelta(yaw, target.targetYaw)
                val dPitch = target.targetPitch - pitch
                val stiffness = 120f
                val damping = 18.5f
                yawVel += (dYaw * stiffness - yawVel * damping) * dt
                pitchVel += (dPitch * stiffness - pitchVel * damping) * dt
                yaw = wrapAngle(yaw + yawVel * dt)
                pitch = (pitch + pitchVel * dt).coerceIn(-1.62f, 1.62f)
                if (abs(dYaw) < 0.003f && abs(dPitch) < 0.003f && abs(yawVel) < 0.02f && abs(pitchVel) < 0.02f) {
                    yaw = target.targetYaw
                    pitch = target.targetPitch
                    yawVel = 0f
                    pitchVel = 0f
                } else {
                    isMoving = true
                }
            } else {
                // Free angular coasting before magnetic capture
                val speed = hypot(yawVel, pitchVel)
                if (speed > 0.45f) {
                    val decay = exp(-3.2f * dt)
                    yawVel *= decay
                    pitchVel *= decay
                    yaw = wrapAngle(yaw + yawVel * dt)
                    pitch = (pitch + pitchVel * dt).coerceIn(-1.62f, 1.62f)
                    val dominant = findDominantFace()
                    if (dominant != activeFace) {
                        activeFace = dominant
                        events.add(FidgetEvent.FaceCrossed(dominant))
                    }
                    isMoving = true
                } else {
                    val nearest = findDominantFace()
                    targetSnapFace = nearest
                    if (nearest != activeFace) {
                        activeFace = nearest
                        events.add(FidgetEvent.FaceCrossed(nearest))
                    } else if (speed > 0.05f) {
                        events.add(FidgetEvent.RatchetClunk(switchPitchModifier()))
                    }
                    isMoving = true
                }
            }
        } else {
            isMoving = true
        }

        // 2. Shared mechanical unwind cascade
        if (unwindActive) {
            springTension = (springTension - dt * 0.55f).coerceAtLeast(0f)
            unwindTickAccum += dt
            if (unwindTickAccum >= 0.045f) {
                unwindTickAccum = 0f
                events.add(FidgetEvent.Tick(0.85f + springTension * 0.5f))
            }
            if (springTension <= 0.001f) {
                springTension = 0f
                unwindActive = false
            } else {
                isMoving = true
            }
        }

        // 3. Face 01 — Flywheel coasting & escapement pawl kickback
        if (abs(flywheelVel) > 0.04f) {
            flywheelAngle += flywheelVel * dt
            flywheelVel *= exp(-1.65f * dt)
            springTension = (springTension + abs(flywheelVel) * dt * 0.012f).coerceIn(0f, 1f)
            checkFlywheelDetents(events)
            isMoving = true
        } else {
            flywheelVel = 0f
        }
        if (escapementKick > 0.01f) {
            escapementKick = (escapementKick - dt * 7.5f).coerceAtLeast(0f)
            isMoving = true
        }

        // 4. Face 02 — Braun toggle spring interpolation
        for (i in toggles.indices) {
            val target = if (toggles[i]) 1f else 0f
            val diff = target - toggleAnim[i]
            if (abs(diff) > 0.005f) {
                toggleAnim[i] += diff * (1f - exp(-22f * dt))
                isMoving = true
            } else {
                toggleAnim[i] = target
            }
        }

        // 5. Face 03 — ET66 plunger travel, rolling odometer, eject lever return
        for (i in plungerDepth.indices) {
            val target = if (plungerPressed[i]) 1f else 0f
            val diff = target - plungerDepth[i]
            if (abs(diff) > 0.005f) {
                plungerDepth[i] += diff * (1f - exp(-26f * dt))
                isMoving = true
            } else {
                plungerDepth[i] = target
            }
        }
        val odoDiff = odometerCount.toFloat() - odometerVisual
        if (abs(odoDiff) > 0.01f) {
            odometerVisual += odoDiff * (1f - exp(-14f * dt))
            isMoving = true
        } else {
            odometerVisual = odometerCount.toFloat()
        }
        if (ejectLeverPull > 0.01f) {
            ejectLeverPull = (ejectLeverPull - dt * 5.2f).coerceAtLeast(0f)
            isMoving = true
        }

        // 6. Face 04 — Chrome Steel Ball Bearing Rigid-Body Physics
        if (ballClinkCooldown > 0f) {
            ballClinkCooldown = (ballClinkCooldown - dt).coerceAtLeast(0f)
        }
        val ballsMoving = stepSteelBalls(dt, events)
        if (ballsMoving) isMoving = true

        // 7. Face 05 — Meshed Twin Gears & 6-Stop Selector
        if (abs(primaryGearVel) > 0.04f) {
            primaryGearAngle += primaryGearVel * dt
            primaryGearVel *= exp(-2.4f * dt)
            checkGearDetents(events)
            isMoving = true
        } else {
            primaryGearVel = 0f
        }
        val ratchetDiff = ratchetStop.toFloat() - ratchetVisual
        if (abs(ratchetDiff) > 0.008f) {
            ratchetVisual += ratchetDiff * (1f - exp(-18f * dt))
            isMoving = true
        } else {
            ratchetVisual = ratchetStop.toFloat()
        }

        // 8. Face 06 — Harmonic Balance Pendulum & Breathing Escapement
        if (!isPendulumHeld) {
            if (escapementDriveOn) {
                breathPhaseSec = (breathPhaseSec + dt) % 16f
                // Smooth 4s-period harmonic swing (2s half-swing = calm breathing beat)
                val targetAngle = sin(breathPhaseSec * PI.toFloat() / 2f) * 0.68f
                val prevSign = if (pendulumAngle >= 0f) 1 else -1
                pendulumAngle += (targetAngle - pendulumAngle) * (1f - exp(-10f * dt))
                val curSign = if (pendulumAngle >= 0f) 1 else -1
                if (curSign != prevSign && activeFace == MonolithFace.SARKAC) {
                    events.add(FidgetEvent.Tick(if (curSign > 0) 1.04f else 0.90f))
                }
                isMoving = true
            } else if (abs(pendulumAngle) > 0.005f || abs(pendulumVel) > 0.01f) {
                val omegaSq = 18.5f
                val damping = 0.85f
                val accel = -omegaSq * sin(pendulumAngle) - damping * pendulumVel
                pendulumVel += accel * dt
                pendulumAngle += pendulumVel * dt
                val sign = if (pendulumAngle >= 0f) 1 else -1
                if (sign != lastPendulumSign && abs(pendulumVel) > 0.65f) {
                    lastPendulumSign = sign
                    if (activeFace == MonolithFace.SARKAC) {
                        events.add(FidgetEvent.Tick(if (sign > 0) 1.06f else 0.92f))
                    }
                }
                isMoving = true
            } else {
                pendulumAngle = 0f
                pendulumVel = 0f
            }
        } else {
            isMoving = true
        }

        // 9. Bank B (M-02 OYUN) mechanisms & Flow VU / Overdrive decay
        if (bankB.step(dt, activeBank == MonolithBank.BANK_B, activeFace, sensorTiltX, sensorTiltY, events)) {
            isMoving = true
        }

        // 10. Bank C (M-03 HİPER) hyper-stim mechanisms
        if (bankC.step(dt, activeBank == MonolithBank.BANK_C, activeFace, sensorTiltX, bankB, events)) {
            isMoving = true
        }

        // 11. Bank D (M-04 ZEKA) cerebral puzzle & kinetic instrument mechanisms
        if (bankD.step(dt, activeBank == MonolithBank.BANK_D, activeFace, bankB, events)) {
            isMoving = true
        }

        // 12. Real Multi-Sensor Fusion (Gyroscope, Accelerometer, Magnetometer, Ambient Light)
        sensor.stepParallax(dt, gyroWeightEnabled)
        if (gyroWeightEnabled) {
            // Face 01 VOLAN: real wrist-twist (Gyro-Z) torques the heavy machined flywheel
            if (activeBank == MonolithBank.BANK_A && activeFace == MonolithFace.VOLAN && abs(sensor.gyroZ) > 0.55f) {
                flywheelVel = (flywheelVel - sensor.gyroZ * 4.8f * dt).coerceIn(-42f, 42f)
                isMoving = true
            }
            // Face 04 BÜLÜB: sharp wrist shake kicks chrome steel balls out of magnetic dimples
            if (activeBank == MonolithBank.BANK_A && activeFace == MonolithFace.BULUB && sensor.linearJoltMag > 3.6f) {
                for (b in balls) {
                    b.vx = (b.vx - sensor.linearJoltX * 0.22f * dt).coerceIn(-3.6f, 3.6f)
                    b.vy = (b.vy + sensor.linearJoltY * 0.22f * dt).coerceIn(-3.6f, 3.6f)
                }
                isMoving = true
            }
            // Face 06 SARKAÇ: real lateral wrist motion swings the balance pendulum
            if (activeBank == MonolithBank.BANK_A && activeFace == MonolithFace.SARKAC && !isPendulumHeld && abs(sensor.linearJoltX) > 2.4f) {
                pendulumVel = (pendulumVel + sensor.linearJoltX * 0.48f * dt).coerceIn(-4.8f, 4.8f)
                isMoving = true
            }
            // Face 21 NİTON: sharp lateral flick launches Newton's Cradle steel spheres
            if (activeBank == MonolithBank.BANK_D && activeFace == MonolithFace.KLIK && abs(sensor.linearJoltX) > 4.6f &&
                !bankD.cradleDragging && bankD.cradleAmplitude < 0.12f
            ) {
                bankD.launchCradle(
                    balls = bankD.cradleBallCount,
                    side = if (sensor.linearJoltX > 0f) -1 else 1,
                    bankB = bankB,
                    events = events
                )
                isMoving = true
            }
        }

        // 13. Bank E (M-05 SENSÖR) true analog sensor-native instruments
        if (bankE.step(dt, activeBank == MonolithBank.BANK_E, activeFace, sensor, bankB, events)) {
            isMoving = true
        }

        // 13b. Bank F (M-06 KOKPİT) guarded switches, throttles, bolt-action, deadbolts, Zippo & EDC slider
        if (bankF.step(dt, activeBank == MonolithBank.BANK_F, activeFace, sensor, bankB, events)) {
            isMoving = true
        }

        // 13c. Bank G (M-07 YAYLAR) mechanical keyboard switches, Leica camera, pinball, diver bezel, rotary dial & spring bench
        if (bankG.step(dt, activeBank == MonolithBank.BANK_G, activeFace, sensor, bankB, events)) {
            isMoving = true
        }

        // 14. Critically-damped 3D chassis micro-recoil spring integration (snaps back crisp in ~65ms)
        if (abs(recoilYaw) > 0.0004f || abs(recoilYawVel) > 0.004f ||
            abs(recoilPitch) > 0.0004f || abs(recoilPitchVel) > 0.004f ||
            abs(recoilScale) > 0.0004f || abs(recoilScaleVel) > 0.004f
        ) {
            val k = 380f
            val d = 27f
            recoilYawVel += (-recoilYaw * k - recoilYawVel * d) * dt
            recoilPitchVel += (-recoilPitch * k - recoilPitchVel * d) * dt
            recoilScaleVel += (-recoilScale * k - recoilScaleVel * d) * dt
            recoilYaw = (recoilYaw + recoilYawVel * dt).coerceIn(-0.075f, 0.075f)
            recoilPitch = (recoilPitch + recoilPitchVel * dt).coerceIn(-0.075f, 0.075f)
            recoilScale = (recoilScale + recoilScaleVel * dt).coerceIn(-0.042f, 0.042f)
            isMoving = true
        } else {
            recoilYaw = 0f; recoilYawVel = 0f
            recoilPitch = 0f; recoilPitchVel = 0f
            recoilScale = 0f; recoilScaleVel = 0f
        }

        // Keep rendering smoothly while gyro parallax settles or BÜLÜB is tilted
        if (abs(sensor.gyroParallaxYaw) > 0.004f || abs(sensor.gyroParallaxPitch) > 0.004f) {
            isMoving = true
        }
        if (activeFace == MonolithFace.BULUB && (abs(sensorTiltX) > 0.04f || abs(sensorTiltY) > 0.04f)) {
            isMoving = true
        }

        return isMoving
    }

    private fun stepSteelBalls(dt: Float, events: MutableList<FidgetEvent>): Boolean {
        var anyMoved = false
        val gx = sensorTiltX * 3.1f
        val gy = sensorTiltY * 3.1f
        val drag = exp(-1.25f * dt)

        for (b in balls) {
            b.vx = (b.vx + gx * dt) * drag
            b.vy = (b.vy + gy * dt) * drag

            // Magnetic dimple pocket pull
            var captured = -1
            for (dIdx in DIMPLES.indices) {
                val (dx0, dy0) = DIMPLES[dIdx]
                val dx = dx0 - b.x
                val dy = dy0 - b.y
                val dist = hypot(dx, dy)
                if (dist < 0.20f) {
                    val pull = (1f - dist / 0.20f) * 4.2f
                    if (dist > 0.002f) {
                        b.vx += (dx / dist) * pull * dt
                        b.vy += (dy / dist) * pull * dt
                    }
                    if (dist < 0.055f && hypot(b.vx, b.vy) < 0.35f) {
                        captured = dIdx
                    }
                }
            }
            if (captured != -1 && b.trappedDimple != captured) {
                b.trappedDimple = captured
                if (activeFace == MonolithFace.BULUB && ballClinkCooldown <= 0f) {
                    ballClinkCooldown = 0.055f
                    events.add(FidgetEvent.BallClink(1.18f))
                }
            } else if (captured == -1 && b.trappedDimple != -1 && hypot(b.vx, b.vy) > 0.55f) {
                b.trappedDimple = -1
            }

            b.x += b.vx * dt
            b.y += b.vy * dt

            // Circular brass rim boundary collision
            val maxR = DISH_RADIUS - b.radius
            val r = hypot(b.x, b.y)
            if (r > maxR && r > 1e-4f) {
                val nx = b.x / r
                val ny = b.y / r
                b.x = nx * maxR
                b.y = ny * maxR
                val vn = b.vx * nx + b.vy * ny
                if (vn > 0f) {
                    b.vx -= 1.65f * vn * nx
                    b.vy -= 1.65f * vn * ny
                    if (vn > 0.38f && activeFace == MonolithFace.BULUB && ballClinkCooldown <= 0f) {
                        ballClinkCooldown = 0.05f
                        events.add(FidgetEvent.BallClink(0.88f + (vn * 0.14f).coerceAtMost(0.35f)))
                    }
                }
            }

            if (hypot(b.vx, b.vy) > 0.025f) {
                anyMoved = true
            } else if (b.trappedDimple != -1) {
                b.vx = 0f
                b.vy = 0f
            }
        }

        // Elastic ball-to-ball collisions
        for (i in 0 until balls.size) {
            for (j in i + 1 until balls.size) {
                val a = balls[i]
                val b = balls[j]
                val dx = b.x - a.x
                val dy = b.y - a.y
                val dist = hypot(dx, dy)
                val minDist = a.radius + b.radius
                if (dist < minDist && dist > 1e-4f) {
                    val nx = dx / dist
                    val ny = dy / dist
                    val overlap = (minDist - dist) * 0.5f
                    a.x -= nx * overlap
                    a.y -= ny * overlap
                    b.x += nx * overlap
                    b.y += ny * overlap

                    val rvx = b.vx - a.vx
                    val rvy = b.vy - a.vy
                    val relNormal = rvx * nx + rvy * ny
                    if (relNormal < 0f) {
                        val impulse = -(1f + 0.82f) * relNormal * 0.5f
                        a.vx -= impulse * nx
                        a.vy -= impulse * ny
                        b.vx += impulse * nx
                        b.vy += impulse * ny
                        a.trappedDimple = -1
                        b.trappedDimple = -1
                        if (abs(relNormal) > 0.32f && activeFace == MonolithFace.BULUB && ballClinkCooldown <= 0f) {
                            ballClinkCooldown = 0.045f
                            events.add(FidgetEvent.BallClink(1.02f + (abs(relNormal) * 0.12f).coerceAtMost(0.35f)))
                        }
                        anyMoved = true
                    }
                }
            }
        }
        return anyMoved
    }

    fun wrapAngle(rad: Float): Float {
        var a = rad % (2f * PI.toFloat())
        if (a > PI.toFloat()) a -= 2f * PI.toFloat()
        if (a < -PI.toFloat()) a += 2f * PI.toFloat()
        return a
    }

    fun shortestAngleDelta(from: Float, to: Float): Float = wrapAngle(to - from)
}
