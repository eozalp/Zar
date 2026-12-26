package com.example.ui.fidget

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

/**
 * Pure Kotlin cerebral puzzle & kinetic instrument engine for Bank D ("M-04 ZEKA"):
 *  - Face 19 (VOLAN): IŞIK   — 4×4 Braun Lights Out Logic Matrix (100% guaranteed solvable)
 *  - Face 20 (SALTER): HANOİ — 4-Disc Minimalist Braun Tower of Hanoi
 *  - Face 21 (KLIK): NİTON   — 5-Sphere Newton's Cradle Kinetic Momentum Sculpture
 *  - Face 22 (BULUB): ŞİFRE  — 4-Pin Braun Mastermind Color Logic Codebreaker
 *  - Face 23 (CARK): ROTA    — 3×3 Rotatable Brass Circuit Power-Routing Puzzle
 *  - Face 24 (SARKAC): ORBİT — 4-Planet Golden-Ratio Harmonic Orrery Music Box
 */
class MonolithBankDState(seed: Long = 0xD1E7_E2AA1L) {
    private var rngState: Long = seed

    private fun nextInt(bound: Int): Int {
        rngState = (rngState * 6364136223846793005L + 1442695040888963407L)
        val v = ((rngState ushr 16) and 0x7FFF_FFFFL).toInt()
        return v % bound
    }

    // ---- Face 19: IŞIK (4x4 Lights Out) ----
    val lights: BooleanArray = BooleanArray(16) { false }
    val lightsGlow: FloatArray = FloatArray(16) { 0f }
    val lightsSolutionParity: BooleanArray = BooleanArray(16) { false }
    var lightsHintCell: Int = -1
    var lightsHintTimer: Float = 0f
    var lightsMoves: Int = 0
    var lightsSolvedCount: Int = 0
    var lightsSolvedFlash: Float = 0f

    // ---- Face 20: HANOİ (4-Disc Tower of Hanoi) ----
    // Each peg holds disc sizes (4=largest .. 1=smallest), bottom-to-top
    val hanoiPegs: Array<MutableList<Int>> = Array(3) { mutableListOf() }
    var hanoiSelectedPeg: Int = -1
    var hanoiMoves: Int = 0
    var hanoiSolvedCount: Int = 0
    var hanoiSolvedFlash: Float = 0f
    var hanoiRejectFlash: Float = 0f

    // ---- Face 21: NİTON (5-Sphere Newton's Cradle) ----
    var cradlePhase: Float = 0f          // harmonic oscillation phase
    var cradleAmplitude: Float = 0.52f   // swing amplitude in radians (0..0.85)
    var cradleBallCount: Int = 1         // 1, 2, or 3 swinging balls!
    var cradleDragging: Boolean = false
    var cradleDragSide: Int = -1         // -1 = left pull, +1 = right pull
    var cradleDragAngle: Float = 0f
    private var lastCradleSign: Int = 1

    // ---- Face 22: ŞİFRE (4-Pin Mastermind Codebreaker) ----
    // 4 Braun Rams colors: 0=Orange, 1=Yellow, 2=Olive, 3=Cobalt
    val masterSecret: IntArray = IntArray(4) { 0 }
    val masterGuess: IntArray = intArrayOf(0, 1, 2, 3)
    val masterHistory: MutableList<MastermindRow> = mutableListOf()
    var masterWon: Boolean = false
    var masterLost: Boolean = false
    var masterCrackedCount: Int = 0

    data class MastermindRow(
        val pins: IntArray,
        val exactMatches: Int,
        val colorMatches: Int
    )

    // ---- Face 23: ROTA (3x3 Brass Circuit Pipe Rotator) ----
    // Tile types: 0 = Straight (N-S at rot 0), 1 = Elbow (E-S at rot 0), 2 = Tee (E-S-W at rot 0)
    val pipeType: IntArray = IntArray(9) { 1 }
    val pipeRot: IntArray = IntArray(9) { 0 }       // 0..3 quarter turns CW
    val pipeVisualRot: FloatArray = FloatArray(9) { 0f }
    val pipePowered: BooleanArray = BooleanArray(9) { false }
    var pipeSolved: Boolean = false
    var pipeSolvedCount: Int = 0
    var pipeSolvedFlash: Float = 0f

    // ---- Face 24: ORBİT (4-Planet Harmonic Orrery Music Box) ----
    val planetAngles: FloatArray = floatArrayOf(0.4f, 1.9f, 3.6f, 5.2f)
    val planetSpeeds: FloatArray = floatArrayOf(1.62f, 1.00f, 0.62f, 0.38f) // Golden-ratio polyrhythms!
    val planetRadii: FloatArray = floatArrayOf(0.22f, 0.36f, 0.50f, 0.64f)
    val planetNotes: IntArray = intArrayOf(6, 4, 2, 0) // High C, G, E, Low C pentatonic chord
    val planetMeridianFlash: FloatArray = FloatArray(4) { 0f }
    var orrerySpeedScale: Float = 1.0f // 0f, 0.5f, 1.0f, 1.75f
    var orreryChimeOn: Boolean = true

    init {
        newLightsPuzzle(null, null)
        resetHanoi(null)
        newMastermindGame(null)
        newPipePuzzle(null, null)
    }

    // ========================================================================================
    // FACE 19: IŞIK (4×4 Lights Out)
    // ========================================================================================

    fun toggleLightCell(row: Int, col: Int, bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        if (row !in 0..3 || col !in 0..3) return
        val idx = row * 4 + col
        applyLightCross(idx)
        lightsSolutionParity[idx] = !lightsSolutionParity[idx]
        lightsMoves += 1
        if (lightsHintCell == idx) {
            lightsHintCell = -1
            lightsHintTimer = 0f
        }
        events.add(FidgetEvent.SwitchChanged(lights[idx]))
        bankB.boostFlow(0.08f, events)

        if (isLightsSolved()) {
            lightsSolvedCount += 1
            lightsSolvedFlash = 1f
            events.add(FidgetEvent.OverdriveChime)
            bankB.boostFlow(0.45f, events)
        }
    }

    fun requestLightHint(events: MutableList<FidgetEvent>) {
        val candidate = lightsSolutionParity.indexOfFirst { it }
        if (candidate != -1) {
            lightsHintCell = candidate
            lightsHintTimer = 2.2f
            events.add(FidgetEvent.SynthNote(4))
        } else {
            events.add(FidgetEvent.Tick(0.85f))
        }
    }

    fun isLightsSolved(): Boolean = lights.none { it }

    fun newLightsPuzzle(bankB: MonolithBankBState?, events: MutableList<FidgetEvent>?) {
        for (i in 0 until 16) {
            lights[i] = false
            lightsSolutionParity[i] = false
        }
        // Apply 5 distinct random flips so the board is always crisp, engaging, and 100% solvable!
        var applied = 0
        var guard = 0
        while (applied < 5 && guard < 40) {
            guard++
            val idx = nextInt(16)
            if (!lightsSolutionParity[idx]) {
                applyLightCross(idx)
                lightsSolutionParity[idx] = true
                applied++
            }
        }
        if (isLightsSolved()) {
            applyLightCross(5)
            lightsSolutionParity[5] = true
        }
        for (i in 0 until 16) lightsGlow[i] = if (lights[i]) 1f else 0f
        lightsMoves = 0
        lightsHintCell = -1
        lightsHintTimer = 0f
        lightsSolvedFlash = 0f
        events?.add(FidgetEvent.DiceClack(1.02f))
        if (bankB != null && events != null) bankB.boostFlow(0.10f, events)
    }

    private fun applyLightCross(idx: Int) {
        val r = idx / 4
        val c = idx % 4
        lights[idx] = !lights[idx]
        if (r > 0) lights[(r - 1) * 4 + c] = !lights[(r - 1) * 4 + c]
        if (r < 3) lights[(r + 1) * 4 + c] = !lights[(r + 1) * 4 + c]
        if (c > 0) lights[r * 4 + (c - 1)] = !lights[r * 4 + (c - 1)]
        if (c < 3) lights[r * 4 + (c + 1)] = !lights[r * 4 + (c + 1)]
    }

    // ========================================================================================
    // FACE 20: HANOİ (4-Disc Tower of Hanoi)
    // ========================================================================================

    fun tapHanoiPeg(peg: Int, bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        if (peg !in 0..2) return
        if (hanoiSelectedPeg == -1) {
            if (hanoiPegs[peg].isNotEmpty()) {
                hanoiSelectedPeg = peg
                val disc = hanoiPegs[peg].last()
                events.add(FidgetEvent.SynthNote(6 - disc))
                bankB.boostFlow(0.05f, events)
            } else {
                events.add(FidgetEvent.Tick(0.74f))
            }
        } else if (hanoiSelectedPeg == peg) {
            hanoiSelectedPeg = -1
            events.add(FidgetEvent.Tick(0.88f))
        } else {
            val fromList = hanoiPegs[hanoiSelectedPeg]
            val toList = hanoiPegs[peg]
            val movingDisc = fromList.lastOrNull()
            val topTarget = toList.lastOrNull()
            if (movingDisc != null && (topTarget == null || movingDisc < topTarget)) {
                fromList.removeAt(fromList.lastIndex)
                toList.add(movingDisc)
                hanoiSelectedPeg = -1
                hanoiMoves += 1
                events.add(FidgetEvent.RatchetClunk(0.92f + (5 - movingDisc) * 0.08f))
                bankB.boostFlow(0.11f, events)
                if (isHanoiSolved()) {
                    hanoiSolvedCount += 1
                    hanoiSolvedFlash = 1f
                    events.add(FidgetEvent.OverdriveChime)
                    bankB.boostFlow(0.50f, events)
                }
            } else {
                hanoiRejectFlash = 1f
                events.add(FidgetEvent.Eject)
            }
        }
    }

    fun isHanoiSolved(): Boolean = hanoiPegs[2].size == 4

    fun resetHanoi(events: MutableList<FidgetEvent>?) {
        for (p in 0..2) hanoiPegs[p].clear()
        hanoiPegs[0].addAll(listOf(4, 3, 2, 1))
        hanoiSelectedPeg = -1
        hanoiMoves = 0
        hanoiSolvedFlash = 0f
        hanoiRejectFlash = 0f
        events?.add(FidgetEvent.Eject)
    }

    // ========================================================================================
    // FACE 21: NİTON (5-Sphere Newton's Cradle)
    // ========================================================================================

    fun launchCradle(balls: Int, side: Int, bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        cradleBallCount = balls.coerceIn(1, 3)
        cradleAmplitude = 0.68f
        cradlePhase = if (side < 0) (-PI / 2.0).toFloat() else (PI / 2.0).toFloat()
        lastCradleSign = if (side < 0) -1 else 1
        events.add(FidgetEvent.BallClink(1.0f + cradleBallCount * 0.08f))
        bankB.boostFlow(0.12f, events)
    }

    fun dragCradle(u: Float) {
        cradleDragging = true
        cradleDragSide = if (u < 0f) -1 else 1
        cradleDragAngle = (abs(u) * 1.15f).coerceIn(0.12f, 0.84f)
    }

    fun releaseCradle(bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        if (!cradleDragging) return
        cradleDragging = false
        cradleAmplitude = cradleDragAngle.coerceIn(0.18f, 0.84f)
        cradlePhase = if (cradleDragSide < 0) (-PI / 2.0).toFloat() else (PI / 2.0).toFloat()
        lastCradleSign = cradleDragSide
        events.add(FidgetEvent.BallClink(1.06f))
        bankB.boostFlow(0.12f, events)
    }

    fun cycleCradleBallCount(bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        val next = (cradleBallCount % 3) + 1
        launchCradle(next, -1, bankB, events)
    }

    // ========================================================================================
    // FACE 22: ŞİFRE (4-Pin Braun Mastermind Codebreaker)
    // ========================================================================================

    fun cycleMasterPin(slot: Int, bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        if (slot !in 0..3 || masterWon || masterLost) return
        masterGuess[slot] = (masterGuess[slot] + 1) % 4
        events.add(FidgetEvent.BubblePop(0.86f + masterGuess[slot] * 0.11f))
        bankB.boostFlow(0.04f, events)
    }

    fun submitMasterGuess(bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        if (masterWon || masterLost) {
            newMastermindGame(events)
            return
        }
        val secretUsed = BooleanArray(4)
        val guessUsed = BooleanArray(4)
        var exact = 0
        for (i in 0..3) {
            if (masterGuess[i] == masterSecret[i]) {
                exact++
                secretUsed[i] = true
                guessUsed[i] = true
            }
        }
        var colorOnly = 0
        for (i in 0..3) {
            if (guessUsed[i]) continue
            for (j in 0..3) {
                if (!secretUsed[j] && masterGuess[i] == masterSecret[j]) {
                    colorOnly++
                    secretUsed[j] = true
                    break
                }
            }
        }
        masterHistory.add(MastermindRow(masterGuess.copyOf(), exact, colorOnly))
        if (exact == 4) {
            masterWon = true
            masterCrackedCount += 1
            events.add(FidgetEvent.OverdriveChime)
            bankB.boostFlow(0.55f, events)
        } else if (masterHistory.size >= 5) {
            masterLost = true
            events.add(FidgetEvent.Eject)
        } else {
            events.add(FidgetEvent.RatchetClunk(0.95f + exact * 0.10f))
            bankB.boostFlow(0.14f, events)
        }
    }

    fun newMastermindGame(events: MutableList<FidgetEvent>?) {
        for (i in 0..3) {
            masterSecret[i] = nextInt(4)
            masterGuess[i] = i
        }
        masterHistory.clear()
        masterWon = false
        masterLost = false
        events?.add(FidgetEvent.DiceClack(1.04f))
    }

    // ========================================================================================
    // FACE 23: ROTA (3×3 Brass Circuit Pipe Rotator)
    // ========================================================================================

    fun rotatePipeTile(row: Int, col: Int, bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        if (row !in 0..2 || col !in 0..2) return
        val idx = row * 3 + col
        pipeRot[idx] = (pipeRot[idx] + 1) % 4
        val wasSolved = pipeSolved
        recomputePipePower()
        events.add(FidgetEvent.RatchetClunk(0.94f + pipeRot[idx] * 0.06f))
        bankB.boostFlow(0.08f, events)
        if (!wasSolved && pipeSolved) {
            pipeSolvedCount += 1
            pipeSolvedFlash = 1f
            events.add(FidgetEvent.OverdriveChime)
            bankB.boostFlow(0.45f, events)
        }
    }

    fun newPipePuzzle(bankB: MonolithBankBState?, events: MutableList<FidgetEvent>?) {
        // Choose from 3 elegant guaranteed-solvable 3×3 Braun brass circuit templates
        val template = nextInt(3)
        // Types: 0=Straight(N-S), 1=Elbow(E-S), 2=Tee(E-S-W)
        val types = when (template) {
            0 -> intArrayOf(
                1, 0, 1,
                0, 2, 1,
                1, 0, 1
            )
            1 -> intArrayOf(
                2, 1, 1,
                1, 2, 0,
                1, 0, 1
            )
            else -> intArrayOf(
                0, 1, 1,
                1, 0, 2,
                1, 1, 2
            )
        }
        // Known solved rotations so we can scramble cleanly while guaranteeing a valid solution
        val solvedRots = when (template) {
            0 -> intArrayOf(
                0, 1, 1,
                0, 0, 2,
                3, 1, 2
            )
            1 -> intArrayOf(
                0, 1, 2,
                3, 1, 0,
                3, 1, 2
            )
            else -> intArrayOf(
                0, 0, 1,
                3, 1, 2,
                0, 3, 1
            )
        }
        for (i in 0 until 9) {
            pipeType[i] = types[i]
            val offset = 1 + nextInt(3)
            pipeRot[i] = (solvedRots[i] + offset) % 4
            pipeVisualRot[i] = pipeRot[i] * 90f
        }
        pipeSolvedFlash = 0f
        recomputePipePower()
        // If accidental scramble solved immediately, twist tile 4 once
        if (pipeSolved) {
            pipeRot[4] = (pipeRot[4] + 1) % 4
            pipeVisualRot[4] = pipeRot[4] * 90f
            recomputePipePower()
        }
        events?.add(FidgetEvent.DiceClack(0.98f))
        if (bankB != null && events != null) bankB.boostFlow(0.10f, events)
    }

    /** Returns 4-bit connection mask (bit0=N, bit1=E, bit2=S, bit3=W) for a tile. */
    fun pipeOpenings(idx: Int): Int {
        val base = when (pipeType[idx]) {
            0 -> 0b0101 // N + S
            1 -> 0b0110 // E + S
            else -> 0b1110 // E + S + W
        }
        val r = pipeRot[idx].mod(4)
        var out = 0
        for (bit in 0..3) {
            if ((base and (1 shl bit)) != 0) {
                val shifted = (bit + r) % 4
                out = out or (1 shl shifted)
            }
        }
        return out
    }

    fun recomputePipePower() {
        for (i in 0 until 9) pipePowered[i] = false
        // Source enters top-left tile (0) from the West (bit 3) or North (bit 0)
        val entryMask = pipeOpenings(0)
        if ((entryMask and 0b1001) == 0) {
            pipeSolved = false
            return
        }
        val queue = ArrayDeque<Int>()
        pipePowered[0] = true
        queue.add(0)
        val dr = intArrayOf(-1, 0, 1, 0)
        val dc = intArrayOf(0, 1, 0, -1)
        val opp = intArrayOf(2, 3, 0, 1)
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            val r = cur / 3
            val c = cur % 3
            val mask = pipeOpenings(cur)
            for (dir in 0..3) {
                if ((mask and (1 shl dir)) == 0) continue
                val nr = r + dr[dir]
                val nc = c + dc[dir]
                if (nr !in 0..2 || nc !in 0..2) continue
                val next = nr * 3 + nc
                if (!pipePowered[next] && (pipeOpenings(next) and (1 shl opp[dir])) != 0) {
                    pipePowered[next] = true
                    queue.add(next)
                }
            }
        }
        // Exit leaves bottom-right tile (8) via East (bit 1) or South (bit 2)
        pipeSolved = pipePowered[8] && ((pipeOpenings(8) and 0b0110) != 0)
    }

    // ========================================================================================
    // FACE 24: ORBİT (4-Planet Golden-Ratio Harmonic Orrery)
    // ========================================================================================

    fun alignOrrerySyzygy(bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        // Snap all 4 planets onto the top meridian (-PI/2) for a shimmering grand harmonic chord!
        val meridian = (-PI / 2.0).toFloat()
        for (i in 0..3) {
            planetAngles[i] = meridian
            planetMeridianFlash[i] = 1f
        }
        events.add(FidgetEvent.OverdriveChime)
        bankB.boostFlow(0.22f, events)
    }

    fun cycleOrrerySpeed(events: MutableList<FidgetEvent>) {
        orrerySpeedScale = when {
            orrerySpeedScale < 0.1f -> 0.5f
            orrerySpeedScale < 0.75f -> 1.0f
            orrerySpeedScale < 1.35f -> 1.75f
            else -> 0.0f
        }
        events.add(FidgetEvent.RatchetClunk(0.88f + orrerySpeedScale * 0.18f))
    }

    fun toggleOrreryChime(events: MutableList<FidgetEvent>) {
        orreryChimeOn = !orreryChimeOn
        events.add(FidgetEvent.SwitchChanged(orreryChimeOn))
    }

    // ========================================================================================
    // Master Physics Step for Bank D
    // ========================================================================================

    fun step(
        dt: Float,
        isBankDVisible: Boolean,
        activeFace: MonolithFace,
        bankB: MonolithBankBState,
        events: MutableList<FidgetEvent>
    ): Boolean {
        var moving = false

        // Face 19 — Lights Out glow & hint decay
        for (i in 0 until 16) {
            val target = if (lights[i]) 1f else 0f
            val diff = target - lightsGlow[i]
            if (abs(diff) > 0.01f) {
                lightsGlow[i] += diff * (1f - exp(-18f * dt))
                moving = true
            } else {
                lightsGlow[i] = target
            }
        }
        if (lightsHintTimer > 0f) {
            lightsHintTimer = (lightsHintTimer - dt).coerceAtLeast(0f)
            if (lightsHintTimer <= 0f) lightsHintCell = -1
            moving = true
        }
        if (lightsSolvedFlash > 0.01f) {
            lightsSolvedFlash = (lightsSolvedFlash - dt * 1.4f).coerceAtLeast(0f)
            moving = true
        }

        // Face 20 — Hanoi feedback flash decay
        if (hanoiSolvedFlash > 0.01f) {
            hanoiSolvedFlash = (hanoiSolvedFlash - dt * 1.3f).coerceAtLeast(0f)
            moving = true
        }
        if (hanoiRejectFlash > 0.01f) {
            hanoiRejectFlash = (hanoiRejectFlash - dt * 3.0f).coerceAtLeast(0f)
            moving = true
        }

        // Face 21 — Newton's Cradle harmonic momentum transfer
        if (!cradleDragging && cradleAmplitude > 0.008f) {
            cradlePhase += dt * 4.85f
            cradleAmplitude *= exp(-0.18f * dt)
            val s = sin(cradlePhase)
            val sign = if (s >= 0f) 1 else -1
            if (sign != lastCradleSign) {
                lastCradleSign = sign
                if (isBankDVisible && activeFace == MonolithFace.KLIK && cradleAmplitude > 0.05f) {
                    events.add(FidgetEvent.BallClink(0.92f + cradleAmplitude * 0.32f))
                    bankB.boostFlow(0.03f, events)
                }
            }
            if (isBankDVisible && activeFace == MonolithFace.KLIK) moving = true
        } else if (cradleDragging) {
            moving = true
        }

        // Face 23 — Smooth 90° pipe rotations
        for (i in 0 until 9) {
            val targetDeg = pipeRot[i] * 90f
            var diff = (targetDeg - pipeVisualRot[i]) % 360f
            if (diff > 180f) diff -= 360f
            if (diff < -180f) diff += 360f
            if (abs(diff) > 0.5f) {
                pipeVisualRot[i] += diff * (1f - exp(-20f * dt))
                moving = true
            } else {
                pipeVisualRot[i] = targetDeg
            }
        }
        if (pipeSolvedFlash > 0.01f) {
            pipeSolvedFlash = (pipeSolvedFlash - dt * 1.4f).coerceAtLeast(0f)
            moving = true
        }

        // Face 24 — Golden-ratio harmonic orrery
        val twoPi = (2.0 * PI).toFloat()
        val meridian = (1.5 * PI).toFloat() // 270 deg = 12 o'clock top hairline
        if (isBankDVisible && activeFace == MonolithFace.SARKAC) {
            if (orrerySpeedScale > 0.01f) {
                for (i in 0..3) {
                    val prev = planetAngles[i].mod(twoPi)
                    val next = (prev + planetSpeeds[i] * orrerySpeedScale * dt).mod(twoPi)
                    planetAngles[i] = next
                    // Detect crossing 12 o'clock meridian (1.5 * PI)
                    if (prev < meridian && next >= meridian) {
                        planetMeridianFlash[i] = 1f
                        if (orreryChimeOn) {
                            events.add(FidgetEvent.SynthNote(planetNotes[i]))
                            bankB.boostFlow(0.025f, events)
                        }
                    }
                }
                moving = true
            }
            for (i in 0..3) {
                if (planetMeridianFlash[i] > 0.01f) {
                    planetMeridianFlash[i] = (planetMeridianFlash[i] - dt * 2.4f).coerceAtLeast(0f)
                    moving = true
                }
            }
        }

        return moving
    }
}
