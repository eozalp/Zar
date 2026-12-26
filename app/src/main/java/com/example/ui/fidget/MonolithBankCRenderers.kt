package com.example.ui.fidget

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.sin

/**
 * 3D Perspective Renderers for Bank C ("M-03 HİPER") — 6 Hyper-Satisfying Braun Stimming Faces:
 *  - Face 13 (VOLAN): RİTİM  — 4×4 Step Sequencer & Groove Matrix
 *  - Face 14 (SALTER): DALGA — Dual-Harmonic Braun CRT Lissajous Oscilloscope
 *  - Face 15 (KLIK): DİZİL   — 3×3 Mechanical Sliding 8-Puzzle
 *  - Face 16 (BULUB): HAFIZA — 4-Quadrant Braun Color/Tone Memory Sequence Toy
 *  - Face 17 (CARK): YAŞAM   — 8×8 Conway's Game of Life LED Cellular Automaton
 *  - Face 18 (SARKAC): BONCUK — 5×5 Precision Sliding Bead Abacus
 */
internal fun DrawScope.drawBankCFace(
    engine: MonolithPhysicsEngine,
    face: MonolithFace,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    when (face) {
        MonolithFace.VOLAN -> drawSequencerFace(engine.bankC, pt, shade, palette)
        MonolithFace.SALTER -> drawLissajousFace(engine.bankC, pt, shade, palette)
        MonolithFace.KLIK -> drawSlidingPuzzleFace(engine.bankC, pt, shade, palette)
        MonolithFace.BULUB -> drawMemorySimonFace(engine.bankC, pt, shade, palette)
        MonolithFace.CARK -> drawGameOfLifeFace(engine.bankC, pt, shade, palette)
        MonolithFace.SARKAC -> drawAbacusFace(engine.bankC, pt, shade, palette)
    }
}

// ============================================================================================
// FACE 13 — RİTİM (4×4 Braun Pocket Step Sequencer Matrix)
// ============================================================================================
private fun DrawScope.drawSequencerFace(
    c: MonolithBankCState,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    // Recessed instrument tray
    drawProjectedQuad(pt, -0.76f, -0.74f, 0.76f, 0.42f, 0.014f, palette.recessDeep)
    drawProjectedQuadStroke(pt, -0.76f, -0.74f, 0.76f, 0.42f, 0.016f, palette.chamferRim.copy(alpha = 0.25f), 1.4f)

    // Top 4-step glowing playhead LED bar
    val cols = floatArrayOf(-0.54f, -0.18f, 0.18f, 0.54f)
    for (col in 0..3) {
        val activeCol = c.seqPlaying && c.seqStep == col
        drawProjectedDisc(
            pt = pt,
            cu = cols[col],
            cv = -0.66f,
            radius = 0.042f,
            extrude = 0.032f,
            segments = 12,
            color = if (activeCol) palette.signalOrange else palette.recessMid
        )
    }

    val trackColors = arrayOf(
        palette.braunYellow,
        palette.ledOn,
        palette.signalOrange,
        palette.brushedMetal
    )
    val rows = floatArrayOf(-0.46f, -0.20f, 0.06f, 0.30f)

    for (row in 0..3) {
        for (col in 0..3) {
            val idx = row * 4 + col
            val on = c.seqGrid[idx]
            val pulse = c.seqPulse[idx]
            val isPlayCol = c.seqPlaying && c.seqStep == col
            val cu = cols[col]
            val cv = rows[row]
            val hw = 0.145f
            val hh = 0.105f
            val ext = if (on) 0.060f + pulse * 0.025f else 0.030f

            // Pad shadow
            drawProjectedQuad(pt, cu - hw, cv - hh + 0.018f, cu + hw, cv + hh + 0.018f, 0.022f, Color.Black.copy(alpha = 0.48f))
            // Pad body
            val baseCol = when {
                on -> lerp(trackColors[row], Color.White, pulse * 0.42f)
                isPlayCol -> lerp(palette.slateKey, palette.chamferRim, 0.24f)
                else -> lerp(palette.recessMid, palette.slateKey, 0.45f + shade * 0.25f)
            }
            drawProjectedQuad(pt, cu - hw, cv - hh, cu + hw, cv + hh, ext, baseCol)
            drawProjectedQuadStroke(
                pt,
                cu - hw,
                cv - hh,
                cu + hw,
                cv + hh,
                ext + 0.002f,
                if (on) Color.White.copy(alpha = 0.55f) else palette.chamferRim.copy(alpha = 0.18f),
                1.2f
            )
            // Center indicator dot
            drawProjectedDisc(
                pt = pt,
                cu = cu,
                cv = cv,
                radius = 0.032f,
                extrude = ext + 0.008f,
                segments = 10,
                color = if (on) Color.White.copy(alpha = 0.88f) else palette.recessDeep.copy(alpha = 0.7f)
            )
        }
    }

    // Bottom 3 Braun transport keys: PLAY/STOP, BPM, RANDOMIZE
    val btnCenters = floatArrayOf(-0.48f, 0.0f, 0.48f)
    val btnColors = arrayOf(
        if (c.seqPlaying) palette.ledOn else palette.slateKey,
        palette.braunYellow,
        palette.signalOrange
    )
    for (i in 0..2) {
        val bx = btnCenters[i]
        drawProjectedQuad(pt, bx - 0.21f, 0.52f, bx + 0.21f, 0.78f, 0.055f, btnColors[i])
        drawProjectedQuadStroke(pt, bx - 0.21f, 0.52f, bx + 0.21f, 0.78f, 0.058f, Color.White.copy(alpha = 0.35f), 1.3f)
    }

    // Play/Pause glyph on left button
    if (c.seqPlaying) {
        drawProjectedQuad(pt, -0.54f, 0.60f, -0.50f, 0.70f, 0.064f, palette.recessDeep)
        drawProjectedQuad(pt, -0.46f, 0.60f, -0.42f, 0.70f, 0.064f, palette.recessDeep)
    } else {
        val tri = Path().apply {
            val a = pt(-0.53f, 0.59f, 0.064f)
            val b = pt(-0.53f, 0.71f, 0.064f)
            val p = pt(-0.41f, 0.65f, 0.064f)
            moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(p.x, p.y); close()
        }
        drawPath(tri, color = Color.White)
    }

    // BPM 3-dot tempo indicator on center button
    val tempoDots = when (c.seqBpm) {
        104 -> 1
        128 -> 2
        else -> 3
    }
    for (d in 0 until 3) {
        drawProjectedDisc(
            pt = pt,
            cu = -0.09f + d * 0.09f,
            cv = 0.65f,
            radius = 0.026f,
            extrude = 0.064f,
            segments = 10,
            color = if (d < tempoDots) palette.recessDeep else palette.recessDeep.copy(alpha = 0.25f)
        )
    }

    // Randomize dice pips on right button
    drawProjectedDisc(pt, 0.42f, 0.61f, 0.022f, 0.064f, 8, Color.White)
    drawProjectedDisc(pt, 0.48f, 0.65f, 0.022f, 0.064f, 8, Color.White)
    drawProjectedDisc(pt, 0.54f, 0.69f, 0.022f, 0.064f, 8, Color.White)
}

// ============================================================================================
// FACE 14 — DALGA (Braun Dual-Harmonic Phosphor CRT Lissajous Oscilloscope)
// ============================================================================================
private fun DrawScope.drawLissajousFace(
    c: MonolithBankCState,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    // Deep recessed Braun oscilloscope bezel & phosphor glass CRT
    drawProjectedQuad(pt, -0.76f, -0.74f, 0.76f, 0.46f, 0.012f, Color(0xFF0A1410))
    drawProjectedQuadStroke(pt, -0.76f, -0.74f, 0.76f, 0.46f, 0.020f, palette.brushedMetal.copy(alpha = 0.45f), 2.0f)

    // Hairline CRT calibration graticule
    val gridCol = Color(0xFF22C55E).copy(alpha = 0.16f)
    for (i in -3..3) {
        val u = i * 0.22f
        drawLine(gridCol, pt(u, -0.70f, 0.018f), pt(u, 0.42f, 0.018f), strokeWidth = 1f)
    }
    for (i in -2..2) {
        val v = -0.14f + i * 0.22f
        drawLine(gridCol, pt(-0.72f, v, 0.018f), pt(0.72f, v, 0.018f), strokeWidth = 1f)
    }

    // Parametric Lissajous harmonic curve in 3D space!
    val samples = 132
    val fx = c.waveFreqX.toFloat()
    val fy = c.waveFreqY.toFloat()
    val glowPath = Path()
    for (i in 0..samples) {
        val t = (i.toFloat() / samples) * (2f * PI.toFloat())
        val u = sin(fx * t + c.wavePhase) * 0.62f
        val v = -0.14f + sin(fy * t) * 0.48f
        val p = pt(u, v, 0.032f)
        if (i == 0) glowPath.moveTo(p.x, p.y) else glowPath.lineTo(p.x, p.y)
    }
    // Outer phosphor bloom + sharp bright CRT beam
    drawPath(glowPath, color = Color(0xFF22C55E).copy(alpha = 0.28f), style = Stroke(width = 7.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(glowPath, color = Color(0xFF86EFAC), style = Stroke(width = 2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))

    // Travelling live electron beam spark dot along the wave
    val sparkT = c.waveTime * 1.4f
    val su = sin(fx * sparkT + c.wavePhase) * 0.62f
    val sv = -0.14f + sin(fy * sparkT) * 0.48f
    drawProjectedDisc(pt, su, sv, 0.055f, 0.045f, 12, palette.signalOrange.copy(alpha = 0.45f))
    drawProjectedDisc(pt, su, sv, 0.028f, 0.052f, 10, Color.White)

    // Bottom readout bar: Freq X : Freq Y digits + AUTO sweep toggle
    drawProjectedQuad(pt, -0.74f, 0.54f, 0.24f, 0.78f, 0.020f, palette.recessDeep)
    draw3DSevenSegmentDigit(pt, c.waveFreqX, -0.44f, 0.66f, 0.06f, 0.09f, 0.030f, palette.signalOrange)
    drawProjectedDisc(pt, -0.25f, 0.62f, 0.018f, 0.030f, 8, palette.ledOn)
    drawProjectedDisc(pt, -0.25f, 0.70f, 0.018f, 0.030f, 8, palette.ledOn)
    draw3DSevenSegmentDigit(pt, c.waveFreqY, -0.06f, 0.66f, 0.06f, 0.09f, 0.030f, palette.ledOn)

    // Right AUTO sweep tactile Braun switch
    val swColor = if (c.waveAutoSweep) palette.signalOrange else lerp(palette.slateKey, palette.bodyMid, shade * 0.3f)
    drawProjectedQuad(pt, 0.32f, 0.54f, 0.74f, 0.78f, 0.056f, swColor)
    drawProjectedDisc(pt, 0.53f, 0.66f, 0.042f, 0.064f, 12, if (c.waveAutoSweep) Color.White else palette.inkSubtle)
}

// ============================================================================================
// FACE 15 — DİZİL (3×3 Braun Mechanical Sliding 8-Puzzle)
// ============================================================================================
private fun DrawScope.drawSlidingPuzzleFace(
    c: MonolithBankCState,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    // Deep recessed precision tile bay
    drawProjectedQuad(pt, -0.72f, -0.74f, 0.72f, 0.52f, 0.012f, palette.recessDeep)
    drawProjectedQuadStroke(
        pt,
        -0.72f,
        -0.74f,
        0.72f,
        0.52f,
        0.018f,
        if (c.puzzleCelebrateFlash > 0.05f) palette.ledOn else palette.chamferRim.copy(alpha = 0.30f),
        2.0f
    )

    val cellW = 0.44f
    val cellH = 0.38f
    val originU = -0.44f
    val originV = -0.48f

    for (tile in 1..8) {
        val vx = c.puzzleVisualX[tile]
        val vy = c.puzzleVisualY[tile]
        val cu = originU + vx * cellW
        val cv = originV + vy * cellH
        val hw = 0.195f
        val hh = 0.168f

        val tileColor = when (tile) {
            1 -> palette.signalOrange
            8 -> palette.braunYellow
            else -> lerp(palette.bodyLight, palette.bodyMid, 0.4f - shade * 0.2f)
        }
        val digitColor = when (tile) {
            1 -> Color.White
            else -> palette.recessDeep
        }

        // 3D beveled tile drop shadow + machined cap
        drawProjectedQuad(pt, cu - hw, cv - hh + 0.022f, cu + hw, cv + hh + 0.022f, 0.024f, Color.Black.copy(alpha = 0.48f))
        drawProjectedQuad(pt, cu - hw, cv - hh, cu + hw, cv + hh, 0.068f, tileColor)
        drawProjectedQuadStroke(pt, cu - hw, cv - hh, cu + hw, cv + hh, 0.070f, Color.White.copy(alpha = 0.48f), 1.4f)
        draw3DSevenSegmentDigit(pt, tile, cu, cv, 0.072f, 0.105f, 0.076f, digitColor)
    }

    // Bottom status + KARIŞTIR (Scramble) Braun bar
    drawProjectedQuad(pt, -0.72f, 0.58f, 0.14f, 0.80f, 0.024f, palette.recessDeep)
    val movesClamped = c.puzzleMoves.coerceAtMost(99)
    draw3DSevenSegmentDigit(pt, movesClamped / 10, -0.46f, 0.69f, 0.055f, 0.085f, 0.034f, palette.braunYellow)
    draw3DSevenSegmentDigit(pt, movesClamped % 10, -0.22f, 0.69f, 0.055f, 0.085f, 0.034f, palette.braunYellow)
    drawProjectedDisc(
        pt = pt,
        cu = 0.02f,
        cv = 0.69f,
        radius = 0.038f,
        extrude = 0.038f,
        segments = 12,
        color = if (c.isPuzzleSolved()) palette.ledOn else palette.recessMid
    )

    // Scramble plunger button (right)
    drawProjectedQuad(pt, 0.22f, 0.58f, 0.72f, 0.80f, 0.060f, palette.signalOrange)
    drawProjectedQuadStroke(pt, 0.22f, 0.58f, 0.72f, 0.80f, 0.062f, Color.White.copy(alpha = 0.45f), 1.4f)
    // Crossed shuffle bars glyph
    drawLine(Color.White, pt(0.35f, 0.64f, 0.068f), pt(0.59f, 0.74f, 0.068f), strokeWidth = 2.6f, cap = StrokeCap.Round)
    drawLine(Color.White, pt(0.35f, 0.74f, 0.068f), pt(0.59f, 0.64f, 0.068f), strokeWidth = 2.6f, cap = StrokeCap.Round)
}

// ============================================================================================
// FACE 16 — HAFIZA (4-Quadrant Braun Rams Color & Tone Memory Toy)
// ============================================================================================
private fun DrawScope.drawMemorySimonFace(
    c: MonolithBankCState,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    // Circular dark anodized dish
    drawProjectedDisc(pt, 0f, 0f, 0.76f, 0.012f, 40, palette.recessDeep)
    drawProjectedRing(
        pt = pt,
        cu = 0f,
        cv = 0f,
        radius = 0.77f,
        extrude = 0.022f,
        segments = 40,
        color = if (c.simonErrorFlash > 0.1f) palette.signalOrange else palette.chamferRim.copy(alpha = 0.35f),
        strokeWidth = 2.2f
    )

    val quadColors = arrayOf(
        palette.signalOrange,    // Top-Left (0)
        palette.braunYellow,     // Top-Right (1)
        palette.braunOlive,      // Bottom-Left (2)
        Color(0xFF3B82F6)        // Bottom-Right (3)
    )
    val quadBounds = arrayOf(
        floatArrayOf(-0.66f, -0.66f, -0.06f, -0.06f),
        floatArrayOf(0.06f, -0.66f, 0.66f, -0.06f),
        floatArrayOf(-0.66f, 0.06f, -0.06f, 0.66f),
        floatArrayOf(0.06f, 0.06f, 0.66f, 0.66f)
    )

    for (i in 0..3) {
        val b = quadBounds[i]
        val glow = c.simonGlow[i]
        val ext = 0.056f + glow * 0.036f
        val fill = lerp(quadColors[i].copy(alpha = 0.85f), Color.White, glow * 0.58f)
        drawProjectedQuad(pt, b[0], b[1] + 0.02f, b[2], b[3] + 0.02f, 0.020f, Color.Black.copy(alpha = 0.45f))
        drawProjectedQuad(pt, b[0], b[1], b[2], b[3], ext, fill)
        drawProjectedQuadStroke(
            pt,
            b[0],
            b[1],
            b[2],
            b[3],
            ext + 0.004f,
            Color.White.copy(alpha = 0.25f + glow * 0.65f),
            1.6f
        )
        // Tactile concentric dimple on each pad
        val mu = (b[0] + b[2]) * 0.5f
        val mv = (b[1] + b[3]) * 0.5f
        drawProjectedDisc(pt, mu, mv, 0.09f, ext + 0.008f, 16, Color.White.copy(alpha = 0.20f + glow * 0.55f))
    }

    // Central raised Braun Start / Level Hub
    drawProjectedDisc(pt, 0f, 0f, 0.26f, 0.088f, 28, lerp(palette.bodyDark, palette.bodyLight, 0.35f + shade * 0.4f))
    drawProjectedRing(pt, 0f, 0f, 0.26f, 0.092f, 28, palette.chamferRim.copy(alpha = 0.7f), 2.0f)
    drawProjectedDisc(pt, 0f, 0f, 0.20f, 0.095f, 24, palette.recessDeep)

    if (c.simonActive) {
        val lvl = c.simonLevel.coerceAtMost(9)
        draw3DSevenSegmentDigit(pt, lvl, 0f, 0f, 0.068f, 0.105f, 0.102f, if (c.simonShowingDemo) palette.braunYellow else palette.ledOn)
    } else {
        // Crisp Start Play triangle in hub
        val playTri = Path().apply {
            val a = pt(-0.055f, -0.075f, 0.104f)
            val b = pt(-0.055f, 0.075f, 0.104f)
            val p = pt(0.085f, 0f, 0.104f)
            moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(p.x, p.y); close()
        }
        drawPath(playTri, color = palette.signalOrange)
    }
}

// ============================================================================================
// FACE 17 — YAŞAM (8×8 Conway's Game of Life Braun LED Matrix)
// ============================================================================================
private fun DrawScope.drawGameOfLifeFace(
    c: MonolithBankCState,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    // Deep smoked-glass Braun LED bay
    drawProjectedQuad(pt, -0.74f, -0.74f, 0.74f, 0.46f, 0.012f, Color(0xFF0C0F12))
    drawProjectedQuadStroke(pt, -0.74f, -0.74f, 0.74f, 0.46f, 0.018f, palette.chamferRim.copy(alpha = 0.32f), 1.6f)

    val stepU = 1.32f / 8f
    val stepV = 1.08f / 8f
    val startU = -0.66f + stepU * 0.5f
    val startV = -0.68f + stepV * 0.5f

    for (r in 0 until 8) {
        for (col in 0 until 8) {
            val idx = r * 8 + col
            val g = c.lifeGlow[idx]
            val cu = startU + col * stepU
            val cv = startV + r * stepV
            val ledCol = when {
                g > 0.6f -> lerp(palette.ledOn, palette.braunYellow, ((r + col) % 4) * 0.18f)
                g > 0.08f -> palette.ledOn.copy(alpha = g * 0.7f)
                else -> palette.recessMid.copy(alpha = 0.65f)
            }
            val radius = if (g > 0.4f) 0.058f else 0.042f
            drawProjectedDisc(pt, cu, cv, radius, 0.026f + g * 0.018f, 10, ledCol)
        }
    }

    // Bottom 3 micro-keys: PLAY/PAUSE, TOHUM (Seed), SIFIRLA (Clear)
    val centers = floatArrayOf(-0.48f, 0f, 0.48f)
    val colors = arrayOf(
        if (c.lifeRunning) palette.ledOn else palette.slateKey,
        palette.braunYellow,
        lerp(palette.slateKey, palette.bodyMid, shade * 0.35f)
    )
    for (i in 0..2) {
        val bx = centers[i]
        drawProjectedQuad(pt, bx - 0.20f, 0.54f, bx + 0.20f, 0.78f, 0.056f, colors[i])
        drawProjectedQuadStroke(pt, bx - 0.20f, 0.54f, bx + 0.20f, 0.78f, 0.058f, Color.White.copy(alpha = 0.35f), 1.2f)
    }

    // Left: Play/Pause icon
    if (c.lifeRunning) {
        drawProjectedQuad(pt, -0.54f, 0.61f, -0.50f, 0.71f, 0.064f, palette.recessDeep)
        drawProjectedQuad(pt, -0.46f, 0.61f, -0.42f, 0.71f, 0.064f, palette.recessDeep)
    } else {
        val tri = Path().apply {
            val a = pt(-0.52f, 0.60f, 0.064f)
            val b = pt(-0.52f, 0.72f, 0.064f)
            val p = pt(-0.41f, 0.66f, 0.064f)
            moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(p.x, p.y); close()
        }
        drawPath(tri, color = Color.White)
    }
    // Center: 3-dot Glider/Seed cluster icon
    drawProjectedDisc(pt, -0.05f, 0.63f, 0.022f, 0.064f, 8, palette.recessDeep)
    drawProjectedDisc(pt, 0.05f, 0.63f, 0.022f, 0.064f, 8, palette.recessDeep)
    drawProjectedDisc(pt, 0f, 0.69f, 0.022f, 0.064f, 8, palette.recessDeep)
    // Right: Clear X glyph
    drawLine(Color.White, pt(0.41f, 0.61f, 0.064f), pt(0.55f, 0.71f, 0.064f), strokeWidth = 2.4f, cap = StrokeCap.Round)
    drawLine(Color.White, pt(0.55f, 0.61f, 0.064f), pt(0.41f, 0.71f, 0.064f), strokeWidth = 2.4f, cap = StrokeCap.Round)
}

// ============================================================================================
// FACE 18 — BONCUK (5×5 Braun Precision Bead Abacus)
// ============================================================================================
private fun DrawScope.drawAbacusFace(
    c: MonolithBankCState,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    // Deep recessed anodized frame
    drawProjectedQuad(pt, -0.74f, -0.74f, 0.74f, 0.54f, 0.012f, palette.recessDeep)
    drawProjectedQuadStroke(pt, -0.74f, -0.74f, 0.74f, 0.54f, 0.020f, palette.brassAccent.copy(alpha = 0.55f), 2.0f)

    val rowColors = arrayOf(
        palette.signalOrange,
        palette.braunYellow,
        palette.brushedMetal,
        palette.braunOlive,
        palette.brassAccent
    )

    for (row in 0 until 5) {
        val rv = -0.56f + row * 0.24f
        // Brushed steel horizontal rod
        drawLine(
            color = palette.brushedMetal.copy(alpha = 0.75f),
            start = pt(-0.70f, rv, 0.042f),
            end = pt(0.70f, rv, 0.042f),
            strokeWidth = 3.2f,
            cap = StrokeCap.Round
        )
        // Left & right brass ferrules
        drawProjectedDisc(pt, -0.70f, rv, 0.032f, 0.045f, 10, palette.brassAccent)
        drawProjectedDisc(pt, 0.70f, rv, 0.032f, 0.045f, 10, palette.brassAccent)

        // 5 Heavy machined beads on this rod
        val beadColor = rowColors[row]
        for (col in 0 until 5) {
            val bu = c.beadPos[row][col]
            // Bead drop shadow
            drawProjectedDisc(pt, bu + 0.012f, rv + 0.022f, 0.072f, 0.024f, 14, Color.Black.copy(alpha = 0.45f))
            // Bead body
            drawProjectedDisc(pt, bu, rv, 0.070f, 0.074f, 16, lerp(beadColor, Color.White, shade * 0.22f))
            // Specular crown highlight
            drawProjectedDisc(pt, bu - 0.022f, rv - 0.022f, 0.026f, 0.082f, 10, Color.White.copy(alpha = 0.55f))
            drawProjectedRing(pt, bu, rv, 0.070f, 0.076f, 16, Color.Black.copy(alpha = 0.28f), 1.1f)
        }
    }

    // Bottom 3 pattern symmetry buttons: Merdiven, Çizgi, Ters Merdiven
    val btnX = floatArrayOf(-0.48f, 0f, 0.48f)
    for (p in 0..2) {
        val bx = btnX[p]
        drawProjectedQuad(pt, bx - 0.20f, 0.60f, bx + 0.20f, 0.80f, 0.056f, if (p == 0) palette.signalOrange else palette.slateKey)
        drawProjectedQuadStroke(pt, bx - 0.20f, 0.60f, bx + 0.20f, 0.80f, 0.058f, Color.White.copy(alpha = 0.35f), 1.2f)
        // Mini dot pattern icon
        for (d in 0..2) {
            val dotU = bx - 0.08f + d * 0.08f
            val dotV = when (p) {
                0 -> 0.74f - d * 0.04f
                1 -> if (d % 2 == 0) 0.67f else 0.73f
                else -> 0.66f + d * 0.04f
            }
            drawProjectedDisc(pt, dotU, dotV, 0.022f, 0.064f, 8, Color.White)
        }
    }
}
