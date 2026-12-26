package com.example.ui.fidget

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * Pure Kotlin physics, sequencer, cellular automaton, and stimming-toy state for Bank C ("M-03 HİPER"):
 *  - Face 13 (VOLAN): RİTİM  — 4×4 Braun Pocket Step Sequencer & Groove Matrix
 *  - Face 14 (SALTER): DALGA — Dual-Harmonic Braun CRT Lissajous Oscilloscope
 *  - Face 15 (KLIK): DİZİL   — 3×3 Tactile Sliding Number Tile Puzzle (8-Puzzle)
 *  - Face 16 (BULUB): HAFIZA — 4-Quadrant Braun Memory Sequence Toy (Simon)
 *  - Face 17 (CARK): YAŞAM   — 8×8 Conway's Game of Life LED Cellular Automaton
 *  - Face 18 (SARKAC): BONCUK — 5×5 Precision Sliding Bead Abacus
 */
class MonolithBankCState(seed: Long = 0xB4A0_C0DEEL) {
    private var rngState: Long = seed

    private fun nextInt(bound: Int): Int {
        rngState = (rngState * 6364136223846793005L + 1442695040888963407L)
        val v = ((rngState ushr 16) and 0x7FFF_FFFFL).toInt()
        return v % bound
    }

    // ---- Face 13: RİTİM (4x4 Step Sequencer) ----
    // Row 0 = High Pentatonic Bell, Row 1 = Mid Synth Pluck, Row 2 = Crisp Tick, Row 3 = Deep Clunk
    val seqGrid: BooleanArray = booleanArrayOf(
        true, false, false, true,
        false, false, true, false,
        true, true, false, true,
        true, false, true, false
    )
    val seqPulse: FloatArray = FloatArray(16) { 0f }
    var seqPlaying: Boolean = true
    var seqBpm: Int = 128 // cycles 104 -> 128 -> 160
    var seqStep: Int = 0
    private var seqTimer: Float = 0f

    // ---- Face 14: DALGA (Harmonic Lissajous CRT) ----
    var waveFreqX: Int = 3 // 1..6
    var waveFreqY: Int = 2 // 1..6
    var wavePhase: Float = 0.6f
    var waveTime: Float = 0f
    var waveAutoSweep: Boolean = true

    // ---- Face 15: DİZİL (3x3 Mechanical 8-Puzzle) ----
    // tiles[cell] = 1..8, or 0 for empty slot
    val puzzleTiles: IntArray = intArrayOf(1, 2, 3, 4, 5, 6, 7, 0, 8)
    val puzzleVisualX: FloatArray = FloatArray(9) { idx -> (idx % 3).toFloat() }
    val puzzleVisualY: FloatArray = FloatArray(9) { idx -> (idx / 3).toFloat() }
    var puzzleMoves: Int = 0
    var puzzleSolvedCount: Int = 0
    var puzzleCelebrateFlash: Float = 0f

    // ---- Face 16: HAFIZA (4-Quadrant Braun Memory Game) ----
    val simonGlow: FloatArray = FloatArray(4) { 0f }
    val simonSequence: MutableList<Int> = mutableListOf()
    var simonActive: Boolean = false
    var simonShowingDemo: Boolean = false
    var simonDemoIndex: Int = 0
    private var simonDemoTimer: Float = 0f
    var simonInputIndex: Int = 0
    var simonLevel: Int = 0
    var simonBestLevel: Int = 0
    var simonErrorFlash: Float = 0f

    // ---- Face 17: YAŞAM (8x8 Conway's Game of Life LED Matrix) ----
    val lifeCells: BooleanArray = BooleanArray(64) { false }
    private val lifeNext: BooleanArray = BooleanArray(64) { false }
    val lifeGlow: FloatArray = FloatArray(64) { 0f }
    var lifeRunning: Boolean = true
    var lifeGeneration: Int = 0
    var lifePresetIndex: Int = 0
    private var lifeTimer: Float = 0f

    // ---- Face 18: BONCUK (5x5 Braun Bead Abacus) ----
    // 5 rows, each row holds 5 beads with x positions in [-0.62, 0.62]
    val beadPos: Array<FloatArray> = Array(5) { row ->
        FloatArray(5) { col ->
            if (col < (row % 3) + 1) -0.58f + col * 0.145f
            else 0.58f - (4 - col) * 0.145f
        }
    }
    val beadVel: Array<FloatArray> = Array(5) { FloatArray(5) { 0f } }
    private var lastBeadRowClack: Int = -1

    init {
        syncPuzzleVisualsImmediate()
        loadLifePreset(0, null)
    }

    // ---- Face 13: RİTİM Actions ----

    fun toggleSeqPad(row: Int, col: Int, bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        if (row !in 0..3 || col !in 0..3) return
        val idx = row * 4 + col
        val next = !seqGrid[idx]
        seqGrid[idx] = next
        seqPulse[idx] = if (next) 1f else 0.35f
        if (next) {
            emitSeqTrackSound(row, col, events)
            bankB.boostFlow(0.08f, events)
        } else {
            events.add(FidgetEvent.Tick(0.76f))
        }
    }

    fun setSeqPadOn(row: Int, col: Int, bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        if (row !in 0..3 || col !in 0..3) return
        val idx = row * 4 + col
        if (!seqGrid[idx]) {
            toggleSeqPad(row, col, bankB, events)
        }
    }

    fun toggleSeqPlay(events: MutableList<FidgetEvent>) {
        seqPlaying = !seqPlaying
        events.add(FidgetEvent.SwitchChanged(seqPlaying))
    }

    fun cycleSeqBpm(events: MutableList<FidgetEvent>) {
        seqBpm = when (seqBpm) {
            104 -> 128
            128 -> 160
            else -> 104
        }
        events.add(FidgetEvent.RatchetClunk(0.95f + (seqBpm - 104) / 220f))
    }

    fun randomizeSeqPattern(bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        for (row in 0..3) {
            for (col in 0..3) {
                val prob = when (row) {
                    3 -> 45
                    2 -> 55
                    else -> 38
                }
                seqGrid[row * 4 + col] = nextInt(100) < prob
                seqPulse[row * 4 + col] = if (seqGrid[row * 4 + col]) 0.85f else 0f
            }
        }
        // Always ensure at least step 0 kick so rhythm feels grounded
        seqGrid[12] = true
        events.add(FidgetEvent.DiceClack(1.08f))
        bankB.boostFlow(0.14f, events)
    }

    private fun emitSeqTrackSound(row: Int, col: Int, events: MutableList<FidgetEvent>) {
        when (row) {
            0 -> events.add(FidgetEvent.SynthNote(4 + (col % 3))) // High pentatonic chime (4,5,6)
            1 -> events.add(FidgetEvent.SynthNote(col % 4))       // Warm mid pentatonic (0,1,2,3)
            2 -> events.add(FidgetEvent.BubblePop(1.02f + col * 0.06f)) // Crisp synth snare/pop
            else -> events.add(FidgetEvent.RatchetClunk(0.84f + (col % 2) * 0.12f)) // Deep mechanical kick
        }
    }

    // ---- Face 14: DALGA Actions ----

    fun tuneWaveFromUV(u: Float, v: Float, bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        val fx = (((u + 0.70f) / 1.40f) * 6f).toInt().coerceIn(1, 6)
        val fy = (((v + 0.70f) / 1.40f) * 6f).toInt().coerceIn(1, 6)
        wavePhase = (u * PI.toFloat()).coerceIn(-PI.toFloat(), PI.toFloat())
        if (fx != waveFreqX || fy != waveFreqY) {
            waveFreqX = fx
            waveFreqY = fy
            events.add(FidgetEvent.SynthNote((fx + fy) % 7))
            bankB.boostFlow(0.07f, events)
        }
    }

    fun toggleWaveAutoSweep(events: MutableList<FidgetEvent>) {
        waveAutoSweep = !waveAutoSweep
        events.add(FidgetEvent.SwitchChanged(waveAutoSweep))
    }

    // ---- Face 15: DİZİL (8-Puzzle) Actions ----

    fun tapPuzzleCell(row: Int, col: Int, bankB: MonolithBankBState, events: MutableList<FidgetEvent>): Boolean {
        if (row !in 0..2 || col !in 0..2) return false
        val idx = row * 3 + col
        if (puzzleTiles[idx] == 0) return false
        val emptyIdx = puzzleTiles.indexOf(0)
        val er = emptyIdx / 3
        val ec = emptyIdx % 3
        if (abs(er - row) + abs(ec - col) != 1) {
            events.add(FidgetEvent.Tick(0.70f))
            return false
        }
        val tile = puzzleTiles[idx]
        puzzleTiles[emptyIdx] = tile
        puzzleTiles[idx] = 0
        puzzleMoves += 1
        events.add(FidgetEvent.TapeKey)
        bankB.boostFlow(0.09f, events)
        if (isPuzzleSolved()) {
            puzzleSolvedCount += 1
            puzzleCelebrateFlash = 1f
            events.add(FidgetEvent.OverdriveChime)
            bankB.boostFlow(0.50f, events)
        }
        return true
    }

    fun isPuzzleSolved(): Boolean {
        for (i in 0 until 8) {
            if (puzzleTiles[i] != i + 1) return false
        }
        return puzzleTiles[8] == 0
    }

    fun scramblePuzzle(bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        // Start from solved state and execute 26 legal random moves -> 100% guaranteed solvable!
        for (i in 0 until 8) puzzleTiles[i] = i + 1
        puzzleTiles[8] = 0
        var emptyIdx = 8
        var prevEmpty = -1
        val neighbors = IntArray(4)
        repeat(26) {
            val r = emptyIdx / 3
            val c = emptyIdx % 3
            var count = 0
            if (r > 0) neighbors[count++] = (r - 1) * 3 + c
            if (r < 2) neighbors[count++] = (r + 1) * 3 + c
            if (c > 0) neighbors[count++] = r * 3 + (c - 1)
            if (c < 2) neighbors[count++] = r * 3 + (c + 1)
            var pick = neighbors[nextInt(count)]
            if (pick == prevEmpty && count > 1) {
                pick = neighbors[(neighbors.indexOf(pick) + 1) % count]
            }
            puzzleTiles[emptyIdx] = puzzleTiles[pick]
            puzzleTiles[pick] = 0
            prevEmpty = emptyIdx
            emptyIdx = pick
        }
        puzzleMoves = 0
        puzzleCelebrateFlash = 0f
        events.add(FidgetEvent.DiceClack(1.0f))
        bankB.boostFlow(0.10f, events)
    }

    private fun syncPuzzleVisualsImmediate() {
        for (cell in 0 until 9) {
            val tile = puzzleTiles[cell]
            if (tile in 1..8) {
                puzzleVisualX[tile] = (cell % 3).toFloat()
                puzzleVisualY[tile] = (cell / 3).toFloat()
            }
        }
    }

    // ---- Face 16: HAFIZA (Simon Memory) Actions ----

    fun startSimonGame(events: MutableList<FidgetEvent>) {
        simonSequence.clear()
        simonSequence.add(nextInt(4))
        simonActive = true
        simonShowingDemo = true
        simonDemoIndex = 0
        simonDemoTimer = 0.25f
        simonInputIndex = 0
        simonLevel = 1
        simonErrorFlash = 0f
        events.add(FidgetEvent.RatchetClunk(1.12f))
    }

    fun pressSimonPad(pad: Int, bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        if (pad !in 0..3) return
        val noteMap = intArrayOf(0, 2, 4, 6) // Pleasant C-E-G-C pentatonic chord tones
        simonGlow[pad] = 1f
        events.add(FidgetEvent.SynthNote(noteMap[pad]))

        if (!simonActive || simonShowingDemo) {
            // Free-play stim mode when game is idle!
            bankB.boostFlow(0.08f, events)
            return
        }

        if (simonSequence.getOrNull(simonInputIndex) == pad) {
            simonInputIndex += 1
            bankB.boostFlow(0.11f, events)
            if (simonInputIndex >= simonSequence.size) {
                if (simonLevel > simonBestLevel) simonBestLevel = simonLevel
                simonLevel += 1
                simonSequence.add(nextInt(4))
                simonShowingDemo = true
                simonDemoIndex = 0
                simonDemoTimer = 0.55f
                simonInputIndex = 0
                events.add(FidgetEvent.OverdriveChime)
                bankB.boostFlow(0.25f, events)
            }
        } else {
            simonErrorFlash = 1f
            simonActive = false
            simonShowingDemo = false
            events.add(FidgetEvent.Eject)
        }
    }

    // ---- Face 17: YAŞAM (8x8 Game of Life) Actions ----

    fun toggleLifeCell(row: Int, col: Int, forceAlive: Boolean, bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        if (row !in 0..7 || col !in 0..7) return
        val idx = row * 8 + col
        val next = if (forceAlive) true else !lifeCells[idx]
        if (lifeCells[idx] != next) {
            lifeCells[idx] = next
            lifeGlow[idx] = if (next) 1f else 0.2f
            events.add(FidgetEvent.BubblePop(0.82f + ((row + col) % 8) * 0.055f))
            bankB.boostFlow(0.05f, events)
        }
    }

    fun toggleLifeRunning(events: MutableList<FidgetEvent>) {
        lifeRunning = !lifeRunning
        events.add(FidgetEvent.SwitchChanged(lifeRunning))
    }

    fun cycleLifePreset(bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        lifePresetIndex = (lifePresetIndex + 1) % 4
        loadLifePreset(lifePresetIndex, events)
        bankB.boostFlow(0.14f, events)
    }

    fun clearLife(events: MutableList<FidgetEvent>) {
        for (i in lifeCells.indices) {
            lifeCells[i] = false
            lifeGlow[i] = 0f
        }
        lifeGeneration = 0
        events.add(FidgetEvent.Eject)
    }

    private fun loadLifePreset(preset: Int, events: MutableList<FidgetEvent>?) {
        for (i in lifeCells.indices) lifeCells[i] = false
        val coords: List<Pair<Int, Int>> = when (preset % 4) {
            0 -> listOf( // Classic Glider + Blinker orbit
                1 to 2, 2 to 3, 3 to 1, 3 to 2, 3 to 3,
                5 to 5, 5 to 6, 6 to 5, 6 to 6
            )
            1 -> listOf( // Symmetric Toad + Beacon oscillator
                1 to 1, 1 to 2, 2 to 1, 3 to 4, 4 to 3, 4 to 4,
                5 to 2, 5 to 3, 5 to 4, 6 to 1, 6 to 2, 6 to 3
            )
            2 -> listOf( // R-Pentomino chaotic bloom
                2 to 4, 2 to 5, 3 to 3, 3 to 4, 4 to 4
            )
            else -> buildList { // Symmetric Mandala Random Seed
                for (r in 1..3) {
                    for (c in 1..3) {
                        if (nextInt(100) < 55) {
                            add(r to c)
                            add(r to (7 - c))
                            add((7 - r) to c)
                            add((7 - r) to (7 - c))
                        }
                    }
                }
            }
        }
        for ((r, c) in coords) {
            val idx = r * 8 + c
            lifeCells[idx] = true
            lifeGlow[idx] = 1f
        }
        lifeGeneration = 0
        events?.add(FidgetEvent.RatchetClunk(1.06f))
    }

    fun stepLifeGeneration(events: MutableList<FidgetEvent>?, emitAudio: Boolean) {
        var aliveCount = 0
        var changed = false
        for (r in 0 until 8) {
            for (c in 0 until 8) {
                var n = 0
                for (dr in -1..1) {
                    for (dc in -1..1) {
                        if (dr == 0 && dc == 0) continue
                        val nr = (r + dr).mod(8)
                        val nc = (c + dc).mod(8)
                        if (lifeCells[nr * 8 + nc]) n++
                    }
                }
                val idx = r * 8 + c
                val alive = if (lifeCells[idx]) (n == 2 || n == 3) else (n == 3)
                lifeNext[idx] = alive
                if (alive) aliveCount++
                if (alive != lifeCells[idx]) changed = true
            }
        }
        for (i in 0 until 64) {
            lifeCells[i] = lifeNext[i]
            if (lifeCells[i]) lifeGlow[i] = 1f
        }
        lifeGeneration += 1
        if (emitAudio && changed && events != null) {
            events.add(FidgetEvent.Tick(0.84f + (aliveCount.coerceAtMost(32) / 32f) * 0.42f))
        }
        // Auto-reseed if population ever dies out completely so it stays endlessly hypnotic
        if (aliveCount == 0) {
            lifePresetIndex = (lifePresetIndex + 1) % 4
            loadLifePreset(lifePresetIndex, if (emitAudio) events else null)
        }
    }

    // ---- Face 18: BONCUK (5x5 Braun Bead Abacus) Actions ----

    fun dragAbacusBead(row: Int, targetU: Float, bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        if (row !in 0..4) return
        val beads = beadPos[row]
        // Find nearest bead on this rod
        var bestIdx = 0
        var bestDist = Float.MAX_VALUE
        for (i in 0 until 5) {
            val d = abs(beads[i] - targetU)
            if (d < bestDist) {
                bestDist = d
                bestIdx = i
            }
        }
        val minSpacing = 0.145f
        val minX = -0.60f + bestIdx * minSpacing
        val maxX = 0.60f - (4 - bestIdx) * minSpacing
        val clamped = targetU.coerceIn(minX, maxX)
        val oldPos = beads[bestIdx]
        beads[bestIdx] = clamped

        // Push neighboring beads cleanly (real abacus cascade!)
        var clacked = false
        for (i in (bestIdx - 1) downTo 0) {
            val limit = beads[i + 1] - minSpacing
            if (beads[i] > limit) {
                beads[i] = limit
                clacked = true
            }
        }
        for (i in (bestIdx + 1) until 5) {
            val limit = beads[i - 1] + minSpacing
            if (beads[i] < limit) {
                beads[i] = limit
                clacked = true
            }
        }

        if ((clacked || abs(clamped - oldPos) > 0.09f) && lastBeadRowClack != row * 10 + bestIdx) {
            lastBeadRowClack = row * 10 + bestIdx
            events.add(FidgetEvent.BallClink(0.88f + row * 0.08f + bestIdx * 0.03f))
            bankB.boostFlow(0.055f, events)
        }
    }

    fun releaseAbacusDrag() {
        lastBeadRowClack = -1
    }

    fun alignAbacusPattern(pattern: Int, bankB: MonolithBankBState, events: MutableList<FidgetEvent>) {
        val spacing = 0.145f
        for (row in 0 until 5) {
            val leftCount = when (pattern % 3) {
                0 -> row + 1          // Perfect ascending staircase
                1 -> if (row % 2 == 0) 5 else 0 // Crisp alternating bars
                else -> 5 - row       // Descending staircase
            }
            for (col in 0 until 5) {
                beadPos[row][col] = if (col < leftCount) {
                    -0.60f + col * spacing
                } else {
                    0.60f - (4 - col) * spacing
                }
                beadVel[row][col] = 0f
            }
        }
        events.add(FidgetEvent.OverdriveChime)
        bankB.boostFlow(0.18f, events)
    }

    // ---- Master Physics Step for Bank C ----

    fun step(
        dt: Float,
        isBankCVisible: Boolean,
        activeFace: MonolithFace,
        sensorTiltX: Float,
        bankB: MonolithBankBState,
        events: MutableList<FidgetEvent>
    ): Boolean {
        var moving = false

        // Face 13 — Step Sequencer Clock
        if (seqPlaying) {
            val stepDuration = 60f / (seqBpm * 2f) // eighth-note groove
            seqTimer += dt
            if (seqTimer >= stepDuration) {
                seqTimer -= stepDuration
                seqStep = (seqStep + 1) % 4
                val audible = isBankCVisible && activeFace == MonolithFace.VOLAN
                for (row in 0..3) {
                    val idx = row * 4 + seqStep
                    if (seqGrid[idx]) {
                        seqPulse[idx] = 1f
                        if (audible) {
                            emitSeqTrackSound(row, seqStep, events)
                            bankB.boostFlow(0.02f, events)
                        }
                    }
                }
            }
            if (isBankCVisible && activeFace == MonolithFace.VOLAN) moving = true
        }
        for (i in seqPulse.indices) {
            if (seqPulse[i] > 0.01f) {
                seqPulse[i] = (seqPulse[i] - dt * 3.8f).coerceAtLeast(0f)
                if (isBankCVisible && activeFace == MonolithFace.VOLAN) moving = true
            }
        }

        // Face 14 — Lissajous CRT Phase Sweep
        if (isBankCVisible && activeFace == MonolithFace.SALTER) {
            waveTime += dt * 1.35f
            if (waveAutoSweep) {
                wavePhase = (wavePhase + dt * 0.72f) % (2f * PI.toFloat())
            }
            moving = true
        }

        // Face 15 — 8-Puzzle Smooth Spring Gliding
        for (cell in 0 until 9) {
            val tile = puzzleTiles[cell]
            if (tile in 1..8) {
                val tx = (cell % 3).toFloat()
                val ty = (cell / 3).toFloat()
                val dx = tx - puzzleVisualX[tile]
                val dy = ty - puzzleVisualY[tile]
                if (abs(dx) > 0.005f || abs(dy) > 0.005f) {
                    val k = 1f - exp(-24f * dt)
                    puzzleVisualX[tile] += dx * k
                    puzzleVisualY[tile] += dy * k
                    moving = true
                } else {
                    puzzleVisualX[tile] = tx
                    puzzleVisualY[tile] = ty
                }
            }
        }
        if (puzzleCelebrateFlash > 0.01f) {
            puzzleCelebrateFlash = (puzzleCelebrateFlash - dt * 1.4f).coerceAtLeast(0f)
            moving = true
        }

        // Face 16 — Simon Memory Demo Playback & Glow Decay
        for (i in simonGlow.indices) {
            if (simonGlow[i] > 0.01f) {
                simonGlow[i] = (simonGlow[i] - dt * 2.8f).coerceAtLeast(0f)
                moving = true
            }
        }
        if (simonErrorFlash > 0.01f) {
            simonErrorFlash = (simonErrorFlash - dt * 2.4f).coerceAtLeast(0f)
            moving = true
        }
        if (simonActive && simonShowingDemo && isBankCVisible && activeFace == MonolithFace.BULUB) {
            simonDemoTimer -= dt
            moving = true
            if (simonDemoTimer <= 0f) {
                if (simonDemoIndex < simonSequence.size) {
                    val pad = simonSequence[simonDemoIndex]
                    val noteMap = intArrayOf(0, 2, 4, 6)
                    simonGlow[pad] = 1f
                    events.add(FidgetEvent.SynthNote(noteMap[pad]))
                    simonDemoIndex += 1
                    simonDemoTimer = (0.48f - (simonLevel * 0.018f)).coerceAtLeast(0.24f)
                } else {
                    simonShowingDemo = false
                }
            }
        }

        // Face 17 — Conway's Game of Life Generation Clock
        if (lifeRunning && isBankCVisible && activeFace == MonolithFace.CARK) {
            lifeTimer += dt
            if (lifeTimer >= 0.34f) {
                lifeTimer -= 0.34f
                stepLifeGeneration(events, emitAudio = true)
            }
            moving = true
        }
        for (i in lifeGlow.indices) {
            val target = if (lifeCells[i]) 1f else 0f
            val diff = target - lifeGlow[i]
            if (abs(diff) > 0.01f) {
                lifeGlow[i] += diff * (1f - exp(-16f * dt))
                if (isBankCVisible && activeFace == MonolithFace.CARK) moving = true
            } else {
                lifeGlow[i] = target
            }
        }

        // Face 18 — Abacus subtle tilt gravity when tilted steeply
        if (isBankCVisible && activeFace == MonolithFace.SARKAC && abs(sensorTiltX) > 0.34f) {
            val spacing = 0.145f
            val accel = sensorTiltX * 1.85f
            for (row in 0 until 5) {
                val beads = beadPos[row]
                val vels = beadVel[row]
                for (i in 0 until 5) {
                    vels[i] = (vels[i] + accel * dt) * exp(-3.4f * dt)
                    beads[i] += vels[i] * dt
                }
                // Enforce rail ends & non-overlap ordering
                for (i in 0 until 5) {
                    val minX = -0.60f + i * spacing
                    val maxX = 0.60f - (4 - i) * spacing
                    if (beads[i] < minX) { beads[i] = minX; vels[i] = 0f }
                    if (beads[i] > maxX) { beads[i] = maxX; vels[i] = 0f }
                }
                for (i in 1 until 5) {
                    if (beads[i] < beads[i - 1] + spacing) {
                        val mid = (beads[i] + beads[i - 1]) * 0.5f
                        beads[i - 1] = mid - spacing * 0.5f
                        beads[i] = mid + spacing * 0.5f
                        val avgV = (vels[i] + vels[i - 1]) * 0.45f
                        vels[i - 1] = avgV
                        vels[i] = avgV
                    }
                }
            }
            moving = true
        }

        return moving
    }
}
