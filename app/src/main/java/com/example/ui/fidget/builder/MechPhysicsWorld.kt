package com.example.ui.fidget.builder

import com.example.ui.fidget.FidgetEvent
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
 * Live mutable runtime physical entity corresponding to a placed MechPartSpec.
 */
class MechBody(var spec: MechPartSpec) {
    var x: Float = spec.x
    var y: Float = spec.y
    var vx: Float = 0f
    var vy: Float = 0f
    var angle: Float = spec.angleRad
    var angularVel: Float = 0f

    // Mechanism-specific tactile states
    var pressedDepth: Float = 0f      // 0..1 for BUTTON
    var isHeldDown: Boolean = false   // user holding BUTTON
    var switchOn: Boolean = false     // TOGGLE_SWITCH state
    var switchAnim: Float = 0f        // 0..1 smooth rocker interpolation
    var motorRunning: Boolean = spec.motorEnabled
    var pistonPull: Float = 0f        // 0..1 spring compression
    var pistonVel: Float = 0f
    var pistonStrikeFlash: Float = 0f
    var bellGlow: Float = 0f
    var triggerCooldown: Float = 0f
    var lastGearTooth: Int = 0

    fun resetToBlueprint() {
        x = spec.x
        y = spec.y
        vx = 0f
        vy = 0f
        angle = spec.angleRad
        angularVel = 0f
        pressedDepth = 0f
        isHeldDown = false
        switchOn = false
        switchAnim = 0f
        motorRunning = spec.motorEnabled
        pistonPull = 0f
        pistonVel = 0f
        pistonStrikeFlash = 0f
        bellGlow = 0f
        triggerCooldown = 0f
    }

    /** Returns the world-space attachment point for springs, crank rods, and linkages. */
    fun worldAnchor(side: Float = 1f): Pair<Float, Float> = when (spec.type) {
        MechPartType.LEVER -> {
            val arm = spec.length * 0.44f * side
            (x + cos(angle) * arm) to (y + sin(angle) * arm)
        }
        MechPartType.GEAR_WHEEL -> {
            val r = spec.radius * 0.62f
            (x + cos(angle) * r) to (y + sin(angle) * r)
        }
        MechPartType.PENDULUM_BOB -> {
            (x + sin(angle) * spec.length) to (y + cos(angle) * spec.length)
        }
        MechPartType.PISTON_PLUNGER -> {
            val ext = spec.length * (0.48f - pistonPull * 0.34f)
            (x + cos(angle) * ext) to (y + sin(angle) * ext)
        }
        else -> x to y
    }

    /** Endpoints of a linear beam (RAMP_BEAM or LEVER). */
    fun segmentEndpoints(): Pair<Pair<Float, Float>, Pair<Float, Float>> {
        val half = spec.length * 0.5f
        val dx = cos(angle) * half
        val dy = sin(angle) * half
        return ((x - dx) to (y - dy)) to ((x + dx) to (y + dy))
    }
}

class MechRuntimeLink(val spec: MechLinkSpec) {
    var signalPulse: Float = 0f // > 0 animates traveling orange impulse bead along wire
}

/**
 * Pure Kotlin 2D Rigid-Body, Hooke's Law Spring, Auto-Meshing Gear & Signal Linkage Physics Sandbox.
 * Runs at 60-120fps with 4 substeps per frame for rock-solid tactile stability.
 */
class MechPhysicsWorld(initialBlueprint: MechBlueprint = BuiltInContraptions.catapultBell) {

    val bodies: MutableList<MechBody> = mutableListOf()
    val links: MutableList<MechRuntimeLink> = mutableListOf()

    var currentBlueprintName: String = initialBlueprint.name
    var currentBlueprintId: String = initialBlueprint.id
    var isPlayMode: Boolean = true
    var useTiltGravity: Boolean = false
    var snapToGrid: Boolean = true

    var gravityX: Float = 0f
    var gravityY: Float = 1.65f

    // Direct interactive grab state in PLAY mode
    var grabbedBodyId: String? = null
    var grabTargetX: Float = 0.5f
    var grabTargetY: Float = 0.5f

    private var idSeq: Int = 100
    private var clinkCooldown: Float = 0f
    private val undoStack: ArrayDeque<MechBlueprint> = ArrayDeque()

    init {
        loadBlueprint(initialBlueprint, clearUndo = true)
    }

    fun bodyById(id: String): MechBody? = bodies.firstOrNull { it.spec.id == id }

    fun loadBlueprint(blueprint: MechBlueprint, clearUndo: Boolean = false) {
        if (clearUndo) undoStack.clear() else pushUndoSnapshot()
        currentBlueprintId = blueprint.id
        currentBlueprintName = blueprint.name
        bodies.clear()
        links.clear()
        for (p in blueprint.parts) {
            bodies.add(MechBody(p))
        }
        for (l in blueprint.links) {
            if (bodyById(l.fromId) != null && bodyById(l.toId) != null) {
                links.add(MechRuntimeLink(l))
            }
        }
        grabbedBodyId = null
    }

    fun exportBlueprint(name: String = currentBlueprintName, id: String = currentBlueprintId): MechBlueprint {
        return MechBlueprint(
            id = id,
            name = name,
            description = "${bodies.size} parça · ${links.size} bağlantı",
            parts = bodies.map { it.spec },
            links = links.map { it.spec },
            isBuiltIn = false
        )
    }

    fun resetPlayState(events: MutableList<FidgetEvent>? = null) {
        grabbedBodyId = null
        for (b in bodies) b.resetToBlueprint()
        for (l in links) l.signalPulse = 0f
        events?.add(FidgetEvent.Eject)
    }

    fun updateSensorGravity(normTiltX: Float, normTiltY: Float) {
        if (useTiltGravity) {
            gravityX = (normTiltX * 1.95f).coerceIn(-2.1f, 2.1f)
            gravityY = ((0.55f + normTiltY) * 1.75f).coerceIn(-1.9f, 2.2f)
        } else {
            gravityX = 0f
            gravityY = 1.65f
        }
    }

    // ========================================================================================
    // MONTAGE (BUILD MODE) EDITING API
    // ========================================================================================

    fun pushUndoSnapshot() {
        if (undoStack.size >= 24) undoStack.removeFirst()
        undoStack.addLast(exportBlueprint())
    }

    fun canUndo(): Boolean = undoStack.isNotEmpty()

    fun undo(events: MutableList<FidgetEvent>): Boolean {
        val prev = undoStack.removeLastOrNull() ?: return false
        loadBlueprint(prev, clearUndo = true)
        events.add(FidgetEvent.SwitchChanged(false))
        return true
    }

    fun snapCoord(v: Float): Float {
        val clamped = v.coerceIn(0.08f, 0.92f)
        if (!snapToGrid) return clamped
        val step = 0.04f
        return ((clamped / step).roundToInt() * step).coerceIn(0.08f, 0.92f)
    }

    fun addPart(type: MechPartType, rawX: Float, rawY: Float, events: MutableList<FidgetEvent>): MechBody {
        pushUndoSnapshot()
        idSeq += 1
        val x = snapCoord(rawX)
        val y = snapCoord(rawY)
        val defaultAngle = when (type) {
            MechPartType.PISTON_PLUNGER -> -PI.toFloat() / 2f
            MechPartType.RAMP_BEAM -> 0.22f
            MechPartType.PENDULUM_BOB -> 0.35f
            else -> 0f
        }
        val accent = when (type) {
            MechPartType.BUTTON, MechPartType.PISTON_PLUNGER -> 0
            MechPartType.LEVER, MechPartType.GEAR_WHEEL -> 1
            MechPartType.TOGGLE_SWITCH -> 2
            MechPartType.BUMPER_BELL -> 3
            else -> 4
        }
        val spec = MechPartSpec(
            id = "p_$idSeq",
            type = type,
            x = x,
            y = y,
            angleRad = defaultAngle,
            radius = type.defaultRadius,
            length = type.defaultLength,
            motorEnabled = false,
            accentIndex = accent
        )
        val body = MechBody(spec)
        bodies.add(body)
        // Auto-mesh snap if placed right next to an existing gear!
        if (type == MechPartType.GEAR_WHEEL) {
            applyGearMeshMagneticSnap(body)
        }
        events.add(FidgetEvent.RatchetClunk(1.06f))
        return body
    }

    fun movePart(id: String, rawX: Float, rawY: Float) {
        val body = bodyById(id) ?: return
        val nx = snapCoord(rawX)
        val ny = snapCoord(rawY)
        body.spec = body.spec.copy(x = nx, y = ny)
        body.x = nx
        body.y = ny
        body.vx = 0f
        body.vy = 0f
        if (body.spec.type == MechPartType.GEAR_WHEEL) {
            applyGearMeshMagneticSnap(body)
        }
        // Update spring rest lengths cleanly if edited in build mode
        for (i in links.indices) {
            val l = links[i].spec
            if ((l.fromId == id || l.toId == id) && l.type == MechLinkType.SPRING) {
                val a = bodyById(l.fromId)?.worldAnchor(l.anchorSideFrom)
                val b = bodyById(l.toId)?.worldAnchor(l.anchorSideTo)
                if (a != null && b != null) {
                    val d = hypot(b.first - a.first, b.second - a.second).coerceIn(0.08f, 0.55f)
                    links[i] = MechRuntimeLink(l.copy(restLength = d))
                }
            }
        }
    }

    /** Gently snaps a dragged gear onto exact tooth-meshing distance of a nearby gear! */
    private fun applyGearMeshMagneticSnap(gear: MechBody) {
        for (other in bodies) {
            if (other.spec.id == gear.spec.id || other.spec.type != MechPartType.GEAR_WHEEL) continue
            val dx = gear.spec.x - other.spec.x
            val dy = gear.spec.y - other.spec.y
            val dist = hypot(dx, dy)
            val ideal = gear.spec.radius + other.spec.radius
            if (dist > 0.02f && abs(dist - ideal) < 0.042f) {
                val sx = (other.spec.x + (dx / dist) * ideal).coerceIn(0.08f, 0.92f)
                val sy = (other.spec.y + (dy / dist) * ideal).coerceIn(0.08f, 0.92f)
                gear.spec = gear.spec.copy(x = sx, y = sy)
                gear.x = sx
                gear.y = sy
                break
            }
        }
    }

    fun rotatePart(id: String, deltaDeg: Float, events: MutableList<FidgetEvent>) {
        val body = bodyById(id) ?: return
        pushUndoSnapshot()
        val nextAngle = wrapAngle(body.spec.angleRad + (deltaDeg * PI / 180.0).toFloat())
        body.spec = body.spec.copy(angleRad = nextAngle)
        body.angle = nextAngle
        events.add(FidgetEvent.Tick(1.08f))
    }

    fun togglePartMotorOrMode(id: String, events: MutableList<FidgetEvent>) {
        val body = bodyById(id) ?: return
        pushUndoSnapshot()
        when (body.spec.type) {
            MechPartType.GEAR_WHEEL -> {
                val nextMotor = !body.spec.motorEnabled
                body.spec = body.spec.copy(motorEnabled = nextMotor)
                body.motorRunning = nextMotor
                events.add(FidgetEvent.SwitchChanged(nextMotor))
            }
            MechPartType.RAMP_BEAM, MechPartType.LEVER -> {
                val nextLen = if (body.spec.length < 0.36f) 0.40f else 0.24f
                body.spec = body.spec.copy(length = nextLen)
                events.add(FidgetEvent.RatchetClunk(1.04f))
            }
            else -> {
                val nextAccent = (body.spec.accentIndex + 1) % 5
                body.spec = body.spec.copy(accentIndex = nextAccent)
                events.add(FidgetEvent.Tick(1.10f))
            }
        }
    }

    fun duplicatePart(id: String, events: MutableList<FidgetEvent>): MechBody? {
        val orig = bodyById(id) ?: return null
        pushUndoSnapshot()
        idSeq += 1
        val nx = snapCoord((orig.spec.x + 0.08f).coerceAtMost(0.90f))
        val ny = snapCoord((orig.spec.y + 0.08f).coerceAtMost(0.90f))
        val copy = MechBody(orig.spec.copy(id = "p_$idSeq", x = nx, y = ny))
        bodies.add(copy)
        events.add(FidgetEvent.TapeKey)
        return copy
    }

    fun deletePart(id: String, events: MutableList<FidgetEvent>) {
        if (bodyById(id) == null) return
        pushUndoSnapshot()
        bodies.removeAll { it.spec.id == id }
        links.removeAll { it.spec.fromId == id || it.spec.toId == id }
        if (grabbedBodyId == id) grabbedBodyId = null
        events.add(FidgetEvent.SwitchChanged(false))
    }

    fun addLink(
        fromId: String,
        toId: String,
        type: MechLinkType,
        events: MutableList<FidgetEvent>
    ): MechRuntimeLink? {
        if (fromId == toId) return null
        val a = bodyById(fromId) ?: return null
        val b = bodyById(toId) ?: return null
        // Avoid duplicate link of same type between same pair
        val exists = links.any {
            it.spec.type == type &&
                ((it.spec.fromId == fromId && it.spec.toId == toId) ||
                    (it.spec.fromId == toId && it.spec.toId == fromId))
        }
        if (exists) return null

        pushUndoSnapshot()
        idSeq += 1
        val sideFrom = if (a.spec.type == MechPartType.LEVER) 1f else 0f
        val sideTo = if (b.spec.type == MechPartType.LEVER) {
            if (a.x < b.x) -1f else 1f
        } else 0f
        val pA = a.worldAnchor(sideFrom)
        val pB = b.worldAnchor(sideTo)
        val dist = hypot(pB.first - pA.first, pB.second - pA.second).coerceIn(0.08f, 0.60f)

        val link = MechRuntimeLink(
            MechLinkSpec(
                id = "l_$idSeq",
                fromId = fromId,
                toId = toId,
                type = type,
                restLength = dist,
                stiffness = 34f,
                anchorSideFrom = sideFrom,
                anchorSideTo = sideTo
            )
        )
        links.add(link)
        events.add(FidgetEvent.RatchetClunk(1.16f))
        return link
    }

    fun removeLinksForPart(partId: String, events: MutableList<FidgetEvent>) {
        if (links.none { it.spec.fromId == partId || it.spec.toId == partId }) return
        pushUndoSnapshot()
        links.removeAll { it.spec.fromId == partId || it.spec.toId == partId }
        events.add(FidgetEvent.SwitchChanged(false))
    }

    /** Hit-tests any part at normalized workbench coordinates (wx, wy). */
    fun hitTestPart(wx: Float, wy: Float, extraMargin: Float = 0.025f): MechBody? {
        for (i in bodies.indices.reversed()) {
            val b = bodies[i]
            when (b.spec.type) {
                MechPartType.RAMP_BEAM, MechPartType.LEVER -> {
                    val (p1, p2) = b.segmentEndpoints()
                    val dist = pointToSegmentDistance(wx, wy, p1.first, p1.second, p2.first, p2.second)
                    if (dist <= b.spec.radius + extraMargin + 0.022f) return b
                }
                MechPartType.PENDULUM_BOB -> {
                    val bob = b.worldAnchor()
                    val dBob = hypot(wx - bob.first, wy - bob.second)
                    val dPivot = hypot(wx - b.x, wy - b.y)
                    if (dBob <= b.spec.radius + extraMargin || dPivot <= 0.055f) return b
                }
                MechPartType.PISTON_PLUNGER -> {
                    val tip = b.worldAnchor()
                    val d = pointToSegmentDistance(wx, wy, b.x, b.y, tip.first, tip.second)
                    if (d <= b.spec.radius + extraMargin) return b
                }
                else -> {
                    if (hypot(wx - b.x, wy - b.y) <= b.spec.radius + extraMargin) return b
                }
            }
        }
        return null
    }

    /** Returns pairs of gears currently within physical tooth-meshing tolerance. */
    fun findMeshedGearPairs(): List<Pair<MechBody, MechBody>> {
        val pairs = mutableListOf<Pair<MechBody, MechBody>>()
        for (i in 0 until bodies.size) {
            val g1 = bodies[i]
            if (g1.spec.type != MechPartType.GEAR_WHEEL) continue
            for (j in i + 1 until bodies.size) {
                val g2 = bodies[j]
                if (g2.spec.type != MechPartType.GEAR_WHEEL) continue
                val d = hypot(g2.x - g1.x, g2.y - g1.y)
                val ideal = g1.spec.radius + g2.spec.radius
                if (d in (ideal * 0.72f)..(ideal * 1.18f)) {
                    pairs.add(g1 to g2)
                }
            }
        }
        return pairs
    }

    // ========================================================================================
    // LIVE PLAY MODE INTERACTIONS
    // ========================================================================================

    fun onPlayPointerDown(wx: Float, wy: Float, events: MutableList<FidgetEvent>): Boolean {
        val hit = hitTestPart(wx, wy, extraMargin = 0.032f) ?: return false
        grabbedBodyId = hit.spec.id
        grabTargetX = wx
        grabTargetY = wy

        when (hit.spec.type) {
            MechPartType.BUTTON -> {
                hit.isHeldDown = true
                actuateButton(hit, events)
            }
            MechPartType.TOGGLE_SWITCH -> {
                flipToggleSwitch(hit, events)
                grabbedBodyId = null
            }
            MechPartType.BUMPER_BELL -> {
                ringBell(hit, events)
                grabbedBodyId = null
            }
            MechPartType.PISTON_PLUNGER -> {
                hit.pistonPull = 0.55f
                events.add(FidgetEvent.Tick(0.92f))
            }
            MechPartType.STEEL_BALL, MechPartType.LEVER, MechPartType.PENDULUM_BOB, MechPartType.GEAR_WHEEL -> {
                events.add(FidgetEvent.Tick(1.02f))
            }
            else -> grabbedBodyId = null
        }
        return true
    }

    fun onPlayPointerDrag(wx: Float, wy: Float, events: MutableList<FidgetEvent>) {
        val id = grabbedBodyId ?: return
        val b = bodyById(id) ?: return
        val prevX = grabTargetX
        val prevY = grabTargetY
        grabTargetX = wx.coerceIn(0.04f, 0.96f)
        grabTargetY = wy.coerceIn(0.04f, 0.96f)

        when (b.spec.type) {
            MechPartType.PISTON_PLUNGER -> {
                // Project drag backward along piston barrel to compress spring!
                val dx = wx - b.x
                val dy = wy - b.y
                val along = dx * cos(b.angle) + dy * sin(b.angle)
                val nextPull = ((0.06f - along) / 0.18f).coerceIn(0f, 1f)
                if ((nextPull * 6f).roundToInt() != (b.pistonPull * 6f).roundToInt()) {
                    events.add(FidgetEvent.Tick(0.84f + nextPull * 0.35f))
                }
                b.pistonPull = nextPull
            }
            MechPartType.GEAR_WHEEL -> {
                val a0 = atan2(prevY - b.y, prevX - b.x)
                val a1 = atan2(wy - b.y, wx - b.x)
                val delta = shortestAngleDelta(a0, a1)
                b.angle += delta
                b.angularVel = (delta * 38f).coerceIn(-18f, 18f)
            }
            MechPartType.LEVER -> {
                val targetAngle = atan2(wy - b.y, wx - b.x)
                val delta = shortestAngleDelta(b.angle, targetAngle)
                b.angularVel = (delta * 16f).coerceIn(-12f, 12f)
            }
            MechPartType.PENDULUM_BOB -> {
                val targetAngle = atan2(wx - b.x, (wy - b.y).coerceAtLeast(0.04f))
                b.angle = targetAngle.coerceIn(-1.25f, 1.25f)
                b.angularVel = 0f
            }
            else -> Unit
        }
    }

    fun onPlayPointerUp(events: MutableList<FidgetEvent>) {
        val id = grabbedBodyId ?: return
        val b = bodyById(id)
        grabbedBodyId = null
        if (b == null) return

        when (b.spec.type) {
            MechPartType.BUTTON -> {
                b.isHeldDown = false
            }
            MechPartType.PISTON_PLUNGER -> {
                firePiston(b, b.pistonPull.coerceAtLeast(0.65f), events)
            }
            MechPartType.PENDULUM_BOB -> {
                if (abs(b.angle) > 0.15f) events.add(FidgetEvent.SpringBoing)
            }
            else -> Unit
        }
    }

    fun actuateButton(btn: MechBody, events: MutableList<FidgetEvent>) {
        if (btn.triggerCooldown > 0f) return
        btn.pressedDepth = 1f
        btn.triggerCooldown = 0.18f
        events.add(FidgetEvent.TapeKey)
        fireOutgoingSignals(btn, events)
    }

    fun flipToggleSwitch(sw: MechBody, events: MutableList<FidgetEvent>) {
        if (sw.triggerCooldown > 0f) return
        sw.switchOn = !sw.switchOn
        sw.triggerCooldown = 0.22f
        events.add(FidgetEvent.SwitchChanged(sw.switchOn))
        fireOutgoingSignals(sw, events, explicitToggleState = sw.switchOn)
    }

    fun ringBell(bell: MechBody, events: MutableList<FidgetEvent>) {
        bell.bellGlow = 1f
        events.add(FidgetEvent.BallClink(1.18f))
        events.add(FidgetEvent.SynthNote((bell.spec.accentIndex * 2 + 1) % 7))
    }

    fun firePiston(piston: MechBody, power: Float, events: MutableList<FidgetEvent>) {
        piston.pistonPull = 0f
        piston.pistonVel = 0f
        piston.pistonStrikeFlash = 1f
        events.add(FidgetEvent.SpringBoing)
        events.add(FidgetEvent.Eject)

        val dirX = cos(piston.angle)
        val dirY = sin(piston.angle)
        val tipX = piston.x + dirX * (piston.spec.length * 0.55f)
        val tipY = piston.y + dirY * (piston.spec.length * 0.55f)
        val kick = 1.65f + power * 1.45f

        // Apply direct real impulse to any ball, lever, or pendulum in front of the plunger barrel!
        for (other in bodies) {
            if (other.spec.id == piston.spec.id) continue
            when (other.spec.type) {
                MechPartType.STEEL_BALL -> {
                    val dist = hypot(other.x - tipX, other.y - tipY)
                    if (dist < 0.22f) {
                        val falloff = (1f - dist / 0.22f).coerceIn(0.35f, 1f)
                        other.vx += dirX * kick * falloff
                        other.vy += dirY * kick * falloff
                        events.add(FidgetEvent.BallClink(1.22f))
                    }
                }
                MechPartType.LEVER -> {
                    val dist = hypot(other.x - tipX, other.y - tipY)
                    if (dist < other.spec.length * 0.72f) {
                        val rx = tipX - other.x
                        val ry = tipY - other.y
                        val torque = (rx * dirY - ry * dirX) * kick * 12f
                        other.angularVel = (other.angularVel + torque).coerceIn(-16f, 16f)
                    }
                }
                MechPartType.PENDULUM_BOB -> {
                    val bob = other.worldAnchor()
                    if (hypot(bob.first - tipX, bob.second - tipY) < 0.22f) {
                        other.angularVel = (other.angularVel + dirX * kick * 4f).coerceIn(-12f, 12f)
                    }
                }
                else -> Unit
            }
        }
    }

    private fun fireOutgoingSignals(
        source: MechBody,
        events: MutableList<FidgetEvent>,
        explicitToggleState: Boolean? = null
    ) {
        for (link in links) {
            if (link.spec.type != MechLinkType.SIGNAL_WIRE || link.spec.fromId != source.spec.id) continue
            link.signalPulse = 1f
            val target = bodyById(link.spec.toId) ?: continue
            when (target.spec.type) {
                MechPartType.PISTON_PLUNGER -> firePiston(target, 0.92f, events)
                MechPartType.GEAR_WHEEL -> {
                    target.motorRunning = explicitToggleState ?: !target.motorRunning
                    if (target.motorRunning && abs(target.angularVel) < 1f) {
                        target.angularVel = target.spec.motorSpeed
                    }
                    events.add(FidgetEvent.RatchetClunk(1.10f))
                }
                MechPartType.BUMPER_BELL -> ringBell(target, events)
                MechPartType.LEVER -> {
                    target.angularVel = (target.angularVel + if (target.angle >= 0f) -7.5f else 7.5f).coerceIn(-14f, 14f)
                    events.add(FidgetEvent.SpringBoing)
                }
                MechPartType.PENDULUM_BOB -> {
                    target.angularVel = (target.angularVel + 4.8f).coerceIn(-12f, 12f)
                }
                else -> Unit
            }
        }
    }

    // ========================================================================================
    // REAL-TIME SUB-STEPPED RIGID-BODY PHYSICS ENGINE
    // ========================================================================================

    fun step(rawDt: Float, events: MutableList<FidgetEvent>): Boolean {
        val totalDt = rawDt.coerceIn(0.001f, 0.032f)
        if (!isPlayMode) {
            // Smooth visual decay in build mode
            for (l in links) {
                if (l.signalPulse > 0.01f) l.signalPulse = (l.signalPulse - totalDt * 3f).coerceAtLeast(0f)
            }
            return false
        }

        if (clinkCooldown > 0f) clinkCooldown = (clinkCooldown - totalDt).coerceAtLeast(0f)

        val subSteps = 4
        val dt = totalDt / subSteps
        repeat(subSteps) {
            stepSub(dt, events)
        }

        // Visual feedback decays once per frame
        for (b in bodies) {
            if (b.triggerCooldown > 0f) b.triggerCooldown = (b.triggerCooldown - totalDt).coerceAtLeast(0f)
            val btnTarget = if (b.isHeldDown) 1f else 0f
            b.pressedDepth += (btnTarget - b.pressedDepth) * (1f - exp(-18f * totalDt))
            val swTarget = if (b.switchOn) 1f else 0f
            b.switchAnim += (swTarget - b.switchAnim) * (1f - exp(-22f * totalDt))
            if (b.pistonStrikeFlash > 0.01f) b.pistonStrikeFlash = (b.pistonStrikeFlash - totalDt * 4.5f).coerceAtLeast(0f)
            if (b.bellGlow > 0.01f) b.bellGlow = (b.bellGlow - totalDt * 3.2f).coerceAtLeast(0f)
        }
        for (l in links) {
            if (l.signalPulse > 0.01f) l.signalPulse = (l.signalPulse - totalDt * 2.8f).coerceAtLeast(0f)
        }
        return true
    }

    private fun stepSub(dt: Float, events: MutableList<FidgetEvent>) {
        // 1. Apply Hooke's Law Coil Springs & Crank-Rod Constraints
        for (link in links) {
            val a = bodyById(link.spec.fromId) ?: continue
            val b = bodyById(link.spec.toId) ?: continue
            when (link.spec.type) {
                MechLinkType.SPRING -> applyHookesSpring(a, b, link.spec, dt)
                MechLinkType.CRANK_ROD -> applyCrankRod(a, b, link.spec, dt)
                MechLinkType.SIGNAL_WIRE -> Unit
            }
        }

        // 2. Integrate Motors, Gravity, Pendulums & User Grab Spring
        for (b in bodies) {
            when (b.spec.type) {
                MechPartType.STEEL_BALL -> {
                    if (grabbedBodyId == b.spec.id) {
                        val dx = grabTargetX - b.x
                        val dy = grabTargetY - b.y
                        b.vx = (dx * 16f).coerceIn(-3.2f, 3.2f)
                        b.vy = (dy * 16f).coerceIn(-3.2f, 3.2f)
                    } else {
                        b.vx = (b.vx + gravityX * dt) * exp(-0.22f * dt)
                        b.vy = (b.vy + gravityY * dt) * exp(-0.22f * dt)
                    }
                    b.x += b.vx * dt
                    b.y += b.vy * dt
                    b.angle += b.vx * dt * 10f
                }
                MechPartType.LEVER -> {
                    // Subtle self-centering damping + realistic rotational inertia
                    b.angularVel *= exp(-1.35f * dt)
                    b.angle += b.angularVel * dt
                    if (b.angle > 0.85f) {
                        b.angle = 0.85f; b.angularVel = -abs(b.angularVel) * 0.45f
                    } else if (b.angle < -0.85f) {
                        b.angle = -0.85f; b.angularVel = abs(b.angularVel) * 0.45f
                    }
                }
                MechPartType.PENDULUM_BOB -> {
                    if (grabbedBodyId != b.spec.id) {
                        val gEff = hypot(gravityX, gravityY).coerceAtLeast(0.6f)
                        val gDir = atan2(gravityX, gravityY)
                        val accel = -(gEff / b.spec.length.coerceAtLeast(0.10f)) * sin(b.angle - gDir) - 0.55f * b.angularVel
                        b.angularVel += accel * dt
                        b.angle += b.angularVel * dt
                    }
                }
                MechPartType.GEAR_WHEEL -> {
                    if (b.motorRunning) {
                        b.angularVel += (b.spec.motorSpeed - b.angularVel) * (1f - exp(-10f * dt))
                    } else {
                        b.angularVel *= exp(-1.15f * dt)
                        if (abs(b.angularVel) < 0.02f) b.angularVel = 0f
                    }
                    b.angle += b.angularVel * dt
                    val tooth = floor(b.angle / (2f * PI.toFloat() / 12f)).toInt()
                    if (tooth != b.lastGearTooth) {
                        b.lastGearTooth = tooth
                        if (abs(b.angularVel) > 0.45f && clinkCooldown <= 0f) {
                            clinkCooldown = 0.055f
                            events.add(FidgetEvent.Tick(0.88f + (abs(b.angularVel) * 0.05f).coerceAtMost(0.35f)))
                        }
                    }
                }
                else -> Unit
            }
        }

        // 3. Automatic Gear-to-Gear Physical Tooth Meshing
        val gearPairs = findMeshedGearPairs()
        for ((g1, g2) in gearPairs) {
            val ratio12 = g1.spec.radius / g2.spec.radius
            val ratio21 = g2.spec.radius / g1.spec.radius
            when {
                g1.motorRunning && !g2.motorRunning -> {
                    g2.angularVel = -g1.angularVel * ratio12
                }
                g2.motorRunning && !g1.motorRunning -> {
                    g1.angularVel = -g2.angularVel * ratio21
                }
                grabbedBodyId == g1.spec.id -> {
                    g2.angularVel = -g1.angularVel * ratio12
                }
                grabbedBodyId == g2.spec.id -> {
                    g1.angularVel = -g2.angularVel * ratio21
                }
                else -> {
                    val target2 = -g1.angularVel * ratio12
                    val target1 = -g2.angularVel * ratio21
                    g2.angularVel += (target2 - g2.angularVel) * 0.35f
                    g1.angularVel += (target1 - g1.angularVel) * 0.35f
                }
            }
        }

        // 4. Rigid-Body Collisions: Balls vs Walls, Balls, Ramps, Levers, Bells, Gears, Buttons, Switches
        resolveAllCollisions(events)
    }

    private fun applyHookesSpring(a: MechBody, b: MechBody, spec: MechLinkSpec, dt: Float) {
        val pA = a.worldAnchor(spec.anchorSideFrom)
        val pB = b.worldAnchor(spec.anchorSideTo)
        val dx = pB.first - pA.first
        val dy = pB.second - pA.second
        val dist = hypot(dx, dy).coerceAtLeast(0.002f)
        val nx = dx / dist
        val ny = dy / dist
        val stretch = dist - spec.restLength

        val vAx = bodyAnchorVx(a, spec.anchorSideFrom)
        val vAy = bodyAnchorVy(a, spec.anchorSideFrom)
        val vBx = bodyAnchorVx(b, spec.anchorSideTo)
        val vBy = bodyAnchorVy(b, spec.anchorSideTo)
        val relVelAlong = (vBx - vAx) * nx + (vBy - vAy) * ny

        val forceMag = (spec.stiffness * stretch + 2.4f * relVelAlong).coerceIn(-18f, 18f)
        val fx = nx * forceMag
        val fy = ny * forceMag

        applyForceAtAnchor(a, +fx, +fy, spec.anchorSideFrom, dt)
        applyForceAtAnchor(b, -fx, -fy, spec.anchorSideTo, dt)
    }

    private fun applyCrankRod(a: MechBody, b: MechBody, spec: MechLinkSpec, dt: Float) {
        val pA = a.worldAnchor(spec.anchorSideFrom)
        val pB = b.worldAnchor(spec.anchorSideTo)
        val dx = pB.first - pA.first
        val dy = pB.second - pA.second
        val dist = hypot(dx, dy).coerceAtLeast(0.002f)
        val err = dist - spec.restLength
        val nx = dx / dist
        val ny = dy / dist
        // Stiff mechanical rod transmits rotary crank motion cleanly into lever oscillation
        val fx = nx * (err * 110f).coerceIn(-24f, 24f)
        val fy = ny * (err * 110f).coerceIn(-24f, 24f)
        if (b.spec.type == MechPartType.LEVER || b.spec.type == MechPartType.STEEL_BALL || b.spec.type == MechPartType.PENDULUM_BOB) {
            applyForceAtAnchor(b, -fx, -fy, spec.anchorSideTo, dt)
        } else if (a.spec.type == MechPartType.LEVER || a.spec.type == MechPartType.STEEL_BALL || a.spec.type == MechPartType.PENDULUM_BOB) {
            applyForceAtAnchor(a, +fx, +fy, spec.anchorSideFrom, dt)
        }
    }

    private fun bodyAnchorVx(b: MechBody, side: Float): Float = when (b.spec.type) {
        MechPartType.STEEL_BALL -> b.vx
        MechPartType.LEVER -> -sin(b.angle) * (b.spec.length * 0.44f * side) * b.angularVel
        MechPartType.PENDULUM_BOB -> cos(b.angle) * b.spec.length * b.angularVel
        else -> 0f
    }

    private fun bodyAnchorVy(b: MechBody, side: Float): Float = when (b.spec.type) {
        MechPartType.STEEL_BALL -> b.vy
        MechPartType.LEVER -> cos(b.angle) * (b.spec.length * 0.44f * side) * b.angularVel
        MechPartType.PENDULUM_BOB -> -sin(b.angle) * b.spec.length * b.angularVel
        else -> 0f
    }

    private fun applyForceAtAnchor(b: MechBody, fx: Float, fy: Float, side: Float, dt: Float) {
        when (b.spec.type) {
            MechPartType.STEEL_BALL -> {
                if (grabbedBodyId != b.spec.id) {
                    b.vx = (b.vx + fx * dt).coerceIn(-3.6f, 3.6f)
                    b.vy = (b.vy + fy * dt).coerceIn(-3.6f, 3.6f)
                }
            }
            MechPartType.LEVER -> {
                val p = b.worldAnchor(side)
                val rx = p.first - b.x
                val ry = p.second - b.y
                val torque = (rx * fy - ry * fx) * 18f
                b.angularVel = (b.angularVel + torque * dt).coerceIn(-16f, 16f)
            }
            MechPartType.PENDULUM_BOB -> {
                val p = b.worldAnchor()
                val rx = p.first - b.x
                val ry = p.second - b.y
                val torque = (rx * fy - ry * fx) * 12f
                b.angularVel = (b.angularVel + torque * dt).coerceIn(-12f, 12f)
            }
            else -> Unit
        }
    }

    private fun resolveAllCollisions(events: MutableList<FidgetEvent>) {
        // A. Steel Ball collisions
        for (i in bodies.indices) {
            val ball = bodies[i]
            if (ball.spec.type != MechPartType.STEEL_BALL) continue
            val r = ball.spec.radius

            // 1. Machined chassis boundary walls [0.03..0.97]
            if (ball.x < 0.03f + r) {
                ball.x = 0.03f + r; ball.vx = abs(ball.vx) * 0.74f
                emitBallClink(abs(ball.vx), events)
            } else if (ball.x > 0.97f - r) {
                ball.x = 0.97f - r; ball.vx = -abs(ball.vx) * 0.74f
                emitBallClink(abs(ball.vx), events)
            }
            if (ball.y < 0.03f + r) {
                ball.y = 0.03f + r; ball.vy = abs(ball.vy) * 0.74f
                emitBallClink(abs(ball.vy), events)
            } else if (ball.y > 0.97f - r) {
                ball.y = 0.97f - r; ball.vy = -abs(ball.vy) * 0.68f
                ball.vx *= 0.985f
                emitBallClink(abs(ball.vy), events)
            }

            // 2. Ball vs Ball elastic collision
            for (j in i + 1 until bodies.size) {
                val other = bodies[j]
                if (other.spec.type != MechPartType.STEEL_BALL) continue
                val dx = other.x - ball.x
                val dy = other.y - ball.y
                val dist = hypot(dx, dy)
                val minD = r + other.spec.radius
                if (dist < minD && dist > 1e-4f) {
                    val nx = dx / dist
                    val ny = dy / dist
                    val overlap = (minD - dist) * 0.5f
                    ball.x -= nx * overlap; ball.y -= ny * overlap
                    other.x += nx * overlap; other.y += ny * overlap
                    val relN = (other.vx - ball.vx) * nx + (other.vy - ball.vy) * ny
                    if (relN < 0f) {
                        val imp = -0.92f * relN
                        ball.vx -= imp * nx; ball.vy -= imp * ny
                        other.vx += imp * nx; other.vy += imp * ny
                        emitBallClink(abs(relN), events)
                    }
                }
            }

            // 3. Ball vs All Solid & Interactive Parts
            for (other in bodies) {
                if (other.spec.id == ball.spec.id || other.spec.type == MechPartType.STEEL_BALL) continue
                when (other.spec.type) {
                    MechPartType.RAMP_BEAM -> collideBallWithSegment(ball, other, isLever = false, events)
                    MechPartType.LEVER -> collideBallWithSegment(ball, other, isLever = true, events)
                    MechPartType.BUMPER_BELL -> {
                        val dx = ball.x - other.x
                        val dy = ball.y - other.y
                        val dist = hypot(dx, dy)
                        val minD = r + other.spec.radius
                        if (dist < minD && dist > 1e-4f) {
                            val nx = dx / dist
                            val ny = dy / dist
                            ball.x = other.x + nx * minD
                            ball.y = other.y + ny * minD
                            val outSpeed = hypot(ball.vx, ball.vy).coerceAtLeast(1.15f) * 1.12f
                            ball.vx = (nx * outSpeed).coerceIn(-3.2f, 3.2f)
                            ball.vy = (ny * outSpeed).coerceIn(-3.2f, 3.2f)
                            if (other.bellGlow < 0.6f) ringBell(other, events)
                        }
                    }
                    MechPartType.GEAR_WHEEL -> {
                        val dx = ball.x - other.x
                        val dy = ball.y - other.y
                        val dist = hypot(dx, dy)
                        val minD = r + other.spec.radius
                        if (dist < minD && dist > 1e-4f) {
                            val nx = dx / dist
                            val ny = dy / dist
                            ball.x = other.x + nx * minD
                            ball.y = other.y + ny * minD
                            // Gear rim tangential tooth kick!
                            val tx = -ny
                            val ty = nx
                            val rimSpeed = other.angularVel * other.spec.radius * 1.6f
                            val vn = ball.vx * nx + ball.vy * ny
                            if (vn < 0f) {
                                ball.vx -= 1.65f * vn * nx
                                ball.vy -= 1.65f * vn * ny
                            }
                            ball.vx = (ball.vx + tx * rimSpeed * 0.45f).coerceIn(-3.2f, 3.2f)
                            ball.vy = (ball.vy + ty * rimSpeed * 0.45f).coerceIn(-3.2f, 3.2f)
                            if (!other.motorRunning) {
                                other.angularVel = (other.angularVel + (ball.vx * tx + ball.vy * ty) * 2.5f).coerceIn(-12f, 12f)
                            }
                            emitBallClink(abs(vn) + abs(rimSpeed) * 0.4f, events)
                        }
                    }
                    MechPartType.BUTTON -> {
                        val dx = ball.x - other.x
                        val dy = ball.y - other.y
                        val dist = hypot(dx, dy)
                        val minD = r + other.spec.radius
                        if (dist < minD && dist > 1e-4f) {
                            val nx = dx / dist
                            val ny = dy / dist
                            ball.x = other.x + nx * minD
                            ball.y = other.y + ny * minD
                            val vn = ball.vx * nx + ball.vy * ny
                            if (vn < 0f) {
                                ball.vx -= 1.55f * vn * nx
                                ball.vy -= 1.55f * vn * ny
                                actuateButton(other, events)
                            }
                        }
                    }
                    MechPartType.TOGGLE_SWITCH -> {
                        val dx = ball.x - other.x
                        val dy = ball.y - other.y
                        val dist = hypot(dx, dy)
                        val minD = r + other.spec.radius
                        if (dist < minD && dist > 1e-4f) {
                            val nx = dx / dist
                            val ny = dy / dist
                            ball.x = other.x + nx * minD
                            ball.y = other.y + ny * minD
                            val vn = ball.vx * nx + ball.vy * ny
                            if (vn < 0f) {
                                ball.vx -= 1.55f * vn * nx
                                ball.vy -= 1.55f * vn * ny
                                flipToggleSwitch(other, events)
                            }
                        }
                    }
                    MechPartType.PENDULUM_BOB -> {
                        val bob = other.worldAnchor()
                        val dx = ball.x - bob.first
                        val dy = ball.y - bob.second
                        val dist = hypot(dx, dy)
                        val minD = r + other.spec.radius
                        if (dist < minD && dist > 1e-4f) {
                            val nx = dx / dist
                            val ny = dy / dist
                            ball.x = bob.first + nx * minD
                            ball.y = bob.second + ny * minD
                            val bVx = cos(other.angle) * other.spec.length * other.angularVel
                            val bVy = -sin(other.angle) * other.spec.length * other.angularVel
                            val relN = (ball.vx - bVx) * nx + (ball.vy - bVy) * ny
                            if (relN < 0f) {
                                ball.vx -= 1.75f * relN * nx
                                ball.vy -= 1.75f * relN * ny
                                other.angularVel = (other.angularVel + relN * 3.5f).coerceIn(-12f, 12f)
                                emitBallClink(abs(relN), events)
                            }
                        }
                    }
                    else -> Unit
                }
            }
        }

        // B. Lever Tips & Pendulum Bobs interacting with Bells, Buttons & Switches!
        for (mover in bodies) {
            if (mover.spec.type != MechPartType.LEVER && mover.spec.type != MechPartType.PENDULUM_BOB) continue
            val tips = if (mover.spec.type == MechPartType.LEVER) {
                listOf(mover.worldAnchor(-1f), mover.worldAnchor(1f))
            } else {
                listOf(mover.worldAnchor(1f))
            }
            for ((tx, ty) in tips) {
                for (target in bodies) {
                    if (target.spec.id == mover.spec.id) continue
                    val d = hypot(tx - target.x, ty - target.y)
                    val hitR = target.spec.radius + mover.spec.radius * 0.85f
                    if (d < hitR && abs(mover.angularVel) > 0.6f) {
                        when (target.spec.type) {
                            MechPartType.BUMPER_BELL -> {
                                if (target.bellGlow < 0.4f) {
                                    ringBell(target, events)
                                    mover.angularVel = -mover.angularVel * 0.72f
                                }
                            }
                            MechPartType.BUTTON -> actuateButton(target, events)
                            MechPartType.TOGGLE_SWITCH -> flipToggleSwitch(target, events)
                            else -> Unit
                        }
                    }
                }
            }
        }
    }

    private fun collideBallWithSegment(
        ball: MechBody,
        seg: MechBody,
        isLever: Boolean,
        events: MutableList<FidgetEvent>
    ) {
        val (p1, p2) = seg.segmentEndpoints()
        val abx = p2.first - p1.first
        val aby = p2.second - p1.second
        val abLenSq = (abx * abx + aby * aby).coerceAtLeast(1e-5f)
        val t = (((ball.x - p1.first) * abx + (ball.y - p1.second) * aby) / abLenSq).coerceIn(0f, 1f)
        val cx = p1.first + abx * t
        val cy = p1.second + aby * t

        val dx = ball.x - cx
        val dy = ball.y - cy
        val dist = hypot(dx, dy)
        val minD = ball.spec.radius + seg.spec.radius
        if (dist < minD && dist > 1e-5f) {
            val nx = dx / dist
            val ny = dy / dist
            ball.x = cx + nx * minD
            ball.y = cy + ny * minD

            // Velocity of contact point on lever due to rotation
            val rx = cx - seg.x
            val ry = cy - seg.y
            val segVx = if (isLever) -ry * seg.angularVel else 0f
            val segVy = if (isLever) rx * seg.angularVel else 0f

            val relN = (ball.vx - segVx) * nx + (ball.vy - segVy) * ny
            if (relN < 0f) {
                val bounce = if (isLever) 0.78f else 0.56f
                val j = -(1f + bounce) * relN
                ball.vx = (ball.vx + j * nx).coerceIn(-3.6f, 3.6f)
                ball.vy = (ball.vy + j * ny).coerceIn(-3.6f, 3.6f)
                if (isLever) {
                    // Real rotational torque transfer τ = r × (-J·n)
                    val torque = (rx * (-j * ny) - ry * (-j * nx)) * 16f
                    seg.angularVel = (seg.angularVel + torque).coerceIn(-16f, 16f)
                }
                emitBallClink(abs(relN), events)
            }
        }
    }

    private fun emitBallClink(impactSpeed: Float, events: MutableList<FidgetEvent>) {
        if (impactSpeed > 0.34f && clinkCooldown <= 0f) {
            clinkCooldown = 0.055f
            events.add(FidgetEvent.BallClink((0.88f + impactSpeed * 0.18f).coerceIn(0.85f, 1.42f)))
        }
    }

    companion object {
        fun pointToSegmentDistance(
            px: Float, py: Float,
            x1: Float, y1: Float,
            x2: Float, y2: Float
        ): Float {
            val dx = x2 - x1
            val dy = y2 - y1
            val lenSq = dx * dx + dy * dy
            if (lenSq < 1e-6f) return hypot(px - x1, py - y1)
            val t = (((px - x1) * dx + (py - y1) * dy) / lenSq).coerceIn(0f, 1f)
            return hypot(px - (x1 + dx * t), py - (y1 + dy * t))
        }

        fun wrapAngle(rad: Float): Float {
            var a = rad % (2f * PI.toFloat())
            if (a > PI.toFloat()) a -= 2f * PI.toFloat()
            if (a < -PI.toFloat()) a += 2f * PI.toFloat()
            return a
        }

        fun shortestAngleDelta(from: Float, to: Float): Float = wrapAngle(to - from)
    }
}
