package com.example.ui.fidget

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 3D Perspective Renderers for Bank D ("M-04 ZEKA") — 6 Smart, Elegant Braun Puzzles & Instruments:
 *  - Face 19 (VOLAN): IŞIK   — 4×4 Braun Lights Out Logic Matrix
 *  - Face 20 (SALTER): HANOİ — 4-Disc Minimalist Braun Tower of Hanoi
 *  - Face 21 (KLIK): NİTON   — 5-Sphere Newton's Cradle Kinetic Sculpture
 *  - Face 22 (BULUB): ŞİFRE  — 4-Pin Braun Mastermind Color Codebreaker
 *  - Face 23 (CARK): ROTA    — 3×3 Rotatable Brass Circuit Power-Routing Puzzle
 *  - Face 24 (SARKAC): ORBİT — 4-Planet Golden-Ratio Harmonic Orrery Music Box
 */
internal fun DrawScope.drawBankDFace(
    engine: MonolithPhysicsEngine,
    face: MonolithFace,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    when (face) {
        MonolithFace.VOLAN -> drawLightsOutFace(engine.bankD, pt, shade, palette)
        MonolithFace.SALTER -> drawHanoiFace(engine.bankD, pt, shade, palette)
        MonolithFace.KLIK -> drawNewtonsCradleFace(engine.bankD, pt, shade, palette)
        MonolithFace.BULUB -> drawMastermindFace(engine.bankD, pt, shade, palette)
        MonolithFace.CARK -> drawCircuitPipeFace(engine.bankD, pt, shade, palette)
        MonolithFace.SARKAC -> drawHarmonicOrreryFace(engine.bankD, pt, shade, palette)
    }
}

// ============================================================================================
// FACE 19 — IŞIK (4×4 Braun Lights Out Logic Matrix)
// ============================================================================================
private fun DrawScope.drawLightsOutFace(
    d: MonolithBankDState,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    drawProjectedQuad(pt, -0.74f, -0.74f, 0.74f, 0.48f, 0.012f, palette.recessDeep)
    drawProjectedQuadStroke(
        pt,
        -0.74f,
        -0.74f,
        0.74f,
        0.48f,
        0.018f,
        if (d.lightsSolvedFlash > 0.05f) palette.ledOn else palette.chamferRim.copy(alpha = 0.28f),
        2.0f
    )

    val cols = floatArrayOf(-0.51f, -0.17f, 0.17f, 0.51f)
    val rows = floatArrayOf(-0.56f, -0.26f, 0.04f, 0.34f)
    val hw = 0.142f
    val hh = 0.122f

    for (r in 0..3) {
        for (c in 0..3) {
            val idx = r * 4 + c
            val g = d.lightsGlow[idx]
            val isHint = d.lightsHintCell == idx && d.lightsHintTimer > 0f
            val cu = cols[c]
            val cv = rows[r]
            val ext = 0.032f + g * 0.036f

            drawProjectedQuad(pt, cu - hw, cv - hh + 0.016f, cu + hw, cv + hh + 0.016f, 0.020f, Color.Black.copy(alpha = 0.45f))
            val fill = lerp(
                lerp(palette.recessMid, palette.slateKey, 0.35f + shade * 0.25f),
                palette.braunYellow,
                g
            )
            drawProjectedQuad(pt, cu - hw, cv - hh, cu + hw, cv + hh, ext, fill)
            drawProjectedQuadStroke(
                pt,
                cu - hw,
                cv - hh,
                cu + hw,
                cv + hh,
                ext + 0.003f,
                when {
                    isHint -> palette.signalOrange
                    g > 0.5f -> Color.White.copy(alpha = 0.65f)
                    else -> palette.chamferRim.copy(alpha = 0.18f)
                },
                if (isHint) 2.8f else 1.2f
            )
            // Warm recessed filament core
            drawProjectedDisc(
                pt,
                cu,
                cv,
                if (g > 0.4f) 0.045f else 0.024f,
                ext + 0.008f,
                12,
                if (isHint) palette.signalOrange else if (g > 0.4f) Color.White.copy(alpha = 0.90f) else palette.recessDeep.copy(alpha = 0.8f)
            )
        }
    }

    // Bottom bar: Move Counter + HINT (Yellow) + NEW (Orange)
    drawProjectedQuad(pt, -0.74f, 0.56f, -0.14f, 0.80f, 0.024f, palette.recessDeep)
    val mv = d.lightsMoves.coerceAtMost(99)
    draw3DSevenSegmentDigit(pt, mv / 10, -0.56f, 0.68f, 0.052f, 0.082f, 0.034f, palette.signalOrange)
    draw3DSevenSegmentDigit(pt, mv % 10, -0.34f, 0.68f, 0.052f, 0.082f, 0.034f, palette.signalOrange)

    // Hint button (center)
    drawProjectedQuad(pt, -0.06f, 0.56f, 0.32f, 0.80f, 0.058f, palette.braunYellow)
    drawProjectedDisc(pt, 0.13f, 0.68f, 0.042f, 0.066f, 12, palette.recessDeep)

    // New solvable board button (right)
    drawProjectedQuad(pt, 0.38f, 0.56f, 0.74f, 0.80f, 0.058f, palette.signalOrange)
    drawLine(Color.White, pt(0.49f, 0.63f, 0.066f), pt(0.63f, 0.73f, 0.066f), strokeWidth = 2.4f, cap = StrokeCap.Round)
    drawLine(Color.White, pt(0.49f, 0.73f, 0.066f), pt(0.63f, 0.63f, 0.066f), strokeWidth = 2.4f, cap = StrokeCap.Round)
}

// ============================================================================================
// FACE 20 — HANOİ (4-Disc Minimalist Braun Tower of Hanoi)
// ============================================================================================
private fun DrawScope.drawHanoiFace(
    d: MonolithBankDState,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    // Deep architectural showcase bay
    drawProjectedQuad(pt, -0.76f, -0.74f, 0.76f, 0.48f, 0.012f, palette.recessDeep)
    drawProjectedQuadStroke(
        pt,
        -0.76f,
        -0.74f,
        0.76f,
        0.48f,
        0.018f,
        when {
            d.hanoiSolvedFlash > 0.05f -> palette.ledOn
            d.hanoiRejectFlash > 0.05f -> palette.signalOrange
            else -> palette.chamferRim.copy(alpha = 0.28f)
        },
        2.0f
    )

    // Horizontal brushed base plinth inside showcase
    drawProjectedQuad(pt, -0.70f, 0.34f, 0.70f, 0.44f, 0.048f, lerp(palette.bodyDark, palette.brushedMetal, 0.45f))

    val pegUs = floatArrayOf(-0.46f, 0f, 0.46f)
    val discColors = arrayOf(
        palette.signalOrange,   // size 1 (smallest)
        palette.braunYellow,    // size 2
        palette.braunOlive,     // size 3
        palette.brushedMetal    // size 4 (largest)
    )
    val discHalfWidths = floatArrayOf(0.085f, 0.125f, 0.165f, 0.205f)

    for (p in 0..2) {
        val pu = pegUs[p]
        val isSel = d.hanoiSelectedPeg == p
        val rodCol = if (isSel) palette.signalOrange else palette.brassAccent
        // Vertical brass peg rod
        drawLine(
            color = rodCol,
            start = pt(pu, -0.50f, 0.042f),
            end = pt(pu, 0.34f, 0.042f),
            strokeWidth = if (isSel) 5.2f else 3.8f,
            cap = StrokeCap.Round
        )
        drawProjectedDisc(pt, pu, -0.50f, 0.032f, 0.046f, 12, rodCol)

        // Target goal dot under rightmost peg
        if (p == 2) {
            drawProjectedDisc(pt, pu, 0.39f, 0.026f, 0.054f, 10, if (d.isHanoiSolved()) palette.ledOn else palette.signalOrange)
        }

        val stack = d.hanoiPegs[p]
        stack.forEachIndexed { level, discSize ->
            val isTopLifted = isSel && level == stack.lastIndex
            val hw = discHalfWidths[(discSize - 1).coerceIn(0, 3)]
            val baseV = if (isTopLifted) -0.58f else (0.26f - level * 0.145f)
            val hh = 0.056f
            val ext = if (isTopLifted) 0.095f else 0.068f
            val col = lerp(discColors[(discSize - 1).coerceIn(0, 3)], Color.White, shade * 0.18f)

            drawProjectedQuad(pt, pu - hw, baseV - hh + 0.018f, pu + hw, baseV + hh + 0.018f, 0.025f, Color.Black.copy(alpha = 0.45f))
            drawProjectedQuad(pt, pu - hw, baseV - hh, pu + hw, baseV + hh, ext, col)
            drawProjectedQuadStroke(pt, pu - hw, baseV - hh, pu + hw, baseV + hh, ext + 0.002f, Color.White.copy(alpha = 0.50f), 1.3f)
        }
    }

    // Bottom telemetry: Moves count + RESET button
    drawProjectedQuad(pt, -0.74f, 0.56f, 0.16f, 0.80f, 0.024f, palette.recessDeep)
    val mv = d.hanoiMoves.coerceAtMost(99)
    draw3DSevenSegmentDigit(pt, mv / 10, -0.48f, 0.68f, 0.052f, 0.082f, 0.034f, palette.braunYellow)
    draw3DSevenSegmentDigit(pt, mv % 10, -0.24f, 0.68f, 0.052f, 0.082f, 0.034f, palette.braunYellow)
    drawProjectedDisc(pt, 0.02f, 0.68f, 0.034f, 0.036f, 12, if (d.isHanoiSolved()) palette.ledOn else palette.recessMid)

    drawProjectedQuad(pt, 0.24f, 0.56f, 0.74f, 0.80f, 0.058f, palette.signalOrange)
    drawProjectedRing(pt, 0.49f, 0.68f, 0.062f, 0.066f, 16, Color.White, 2.4f)
}

// ============================================================================================
// FACE 21 — NİTON (5-Sphere Chrome Newton's Cradle Kinetic Sculpture)
// ============================================================================================
private fun DrawScope.drawNewtonsCradleFace(
    d: MonolithBankDState,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    // Architectural recessed studio showcase
    drawProjectedQuad(pt, -0.76f, -0.74f, 0.76f, 0.48f, 0.012f, palette.recessDeep)
    drawProjectedQuadStroke(pt, -0.76f, -0.74f, 0.76f, 0.48f, 0.018f, palette.chamferRim.copy(alpha = 0.30f), 1.8f)

    // Upper machined titanium suspension bridge
    drawProjectedQuad(pt, -0.66f, -0.66f, 0.66f, -0.56f, 0.058f, palette.brushedMetal)
    drawProjectedQuadStroke(pt, -0.66f, -0.66f, 0.66f, -0.56f, 0.060f, Color.White.copy(alpha = 0.6f), 1.4f)

    val stringLen = 0.66f
    val ballRadius = 0.092f
    val spacing = ballRadius * 2.02f
    val pivotV = -0.56f

    // Determine exact swing angle for left vs right side balls!
    val rawSwing = if (d.cradleDragging) {
        d.cradleDragSide * d.cradleDragAngle
    } else {
        sin(d.cradlePhase) * d.cradleAmplitude
    }
    val k = d.cradleBallCount.coerceIn(1, 3)

    for (i in 0 until 5) {
        val anchorU = (i - 2) * spacing
        val angle = when {
            rawSwing < 0f && i < k -> rawSwing           // Left k spheres swing outward left
            rawSwing > 0f && i >= (5 - k) -> rawSwing    // Right k spheres swing outward right
            else -> 0f                                    // Stationary spheres transmit impulse cleanly
        }
        val bu = anchorU + sin(angle) * stringLen
        val bv = pivotV + cos(angle) * stringLen

        // Hairline steel suspension cable
        drawLine(
            color = palette.brushedMetal.copy(alpha = 0.78f),
            start = pt(anchorU, pivotV, 0.056f),
            end = pt(bu, bv, 0.066f),
            strokeWidth = 1.8f,
            cap = StrokeCap.Round
        )
        // Sphere drop shadow
        drawProjectedDisc(pt, bu + 0.02f, bv + 0.04f, ballRadius * 0.96f, 0.020f, 18, Color.Black.copy(alpha = 0.45f))
        // Chrome / Signal-Orange outer spheres
        val sphereCol = if (i == 0 || i == 4) {
            lerp(palette.signalOrange, Color.White, 0.14f + shade * 0.16f)
        } else {
            lerp(palette.brushedMetal, Color.White, 0.20f + shade * 0.25f)
        }
        drawProjectedDisc(pt, bu, bv, ballRadius, 0.072f, 22, sphereCol)
        // Specular studio highlight
        drawProjectedDisc(pt, bu - ballRadius * 0.34f, bv - ballRadius * 0.34f, ballRadius * 0.32f, 0.084f, 12, Color.White.copy(alpha = 0.78f))
        drawProjectedRing(pt, bu, bv, ballRadius, 0.074f, 22, Color.Black.copy(alpha = 0.28f), 1.1f)
    }

    // Bottom 3 ball-count selector keys: 1-BALL, 2-BALL, 3-BALL kinetic modes
    val btnX = floatArrayOf(-0.48f, 0f, 0.48f)
    for (m in 1..3) {
        val bx = btnX[m - 1]
        val active = d.cradleBallCount == m
        drawProjectedQuad(pt, bx - 0.20f, 0.56f, bx + 0.20f, 0.80f, 0.058f, if (active) palette.signalOrange else palette.slateKey)
        for (dot in 0 until m) {
            val du = bx + (dot - (m - 1) * 0.5f) * 0.085f
            drawProjectedDisc(pt, du, 0.68f, 0.028f, 0.066f, 10, Color.White)
        }
    }
}

// ============================================================================================
// FACE 22 — ŞİFRE (4-Pin Braun Mastermind Logic Codebreaker)
// ============================================================================================
private fun DrawScope.drawMastermindFace(
    d: MonolithBankDState,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    val pinColors = arrayOf(
        palette.signalOrange,   // 0
        palette.braunYellow,    // 1
        palette.braunOlive,     // 2
        Color(0xFF3B82F6)       // 3
    )

    // Upper history bay (5 deduction rows)
    drawProjectedQuad(pt, -0.74f, -0.74f, 0.74f, 0.30f, 0.012f, palette.recessDeep)
    drawProjectedQuadStroke(
        pt,
        -0.74f,
        -0.74f,
        0.74f,
        0.30f,
        0.018f,
        if (d.masterWon) palette.ledOn else palette.chamferRim.copy(alpha = 0.28f),
        2.0f
    )

    val pinUs = floatArrayOf(-0.56f, -0.32f, -0.08f, 0.16f)
    for (rowIdx in 0 until 5) {
        val rv = -0.60f + rowIdx * 0.19f
        val entry = d.masterHistory.getOrNull(rowIdx)
        for (slot in 0..3) {
            val col = if (entry != null) pinColors[entry.pins[slot]] else palette.recessMid.copy(alpha = 0.55f)
            drawProjectedDisc(pt, pinUs[slot], rv, if (entry != null) 0.062f else 0.042f, 0.036f, 14, col)
        }
        // 2×2 precision feedback peg cluster on the right
        val fbBaseU = 0.44f
        for (f in 0..3) {
            val fu = fbBaseU + (f % 2) * 0.12f
            val fv = rv - 0.038f + (f / 2) * 0.076f
            val fCol = when {
                entry == null -> palette.recessMid.copy(alpha = 0.40f)
                f < entry.exactMatches -> palette.signalOrange
                f < entry.exactMatches + entry.colorMatches -> Color.White
                else -> palette.recessMid.copy(alpha = 0.35f)
            }
            drawProjectedDisc(pt, fu, fv, 0.030f, 0.038f, 10, fCol)
        }
    }

    // Bottom active guess row: 4 tappable Braun color pins + SUBMIT/NEW button
    drawProjectedQuad(pt, -0.74f, 0.38f, 0.28f, 0.80f, 0.024f, lerp(palette.bodyDark, palette.recessMid, 0.6f))
    for (slot in 0..3) {
        val pu = pinUs[slot]
        val col = if (d.masterWon || d.masterLost) pinColors[d.masterSecret[slot]] else pinColors[d.masterGuess[slot]]
        drawProjectedDisc(pt, pu, 0.59f, 0.086f, 0.068f, 18, lerp(col, Color.White, shade * 0.16f))
        drawProjectedRing(pt, pu, 0.59f, 0.086f, 0.072f, 18, Color.White.copy(alpha = 0.55f), 1.4f)
    }

    // Right submit / new button
    val btnCol = if (d.masterWon) palette.ledOn else palette.signalOrange
    drawProjectedQuad(pt, 0.34f, 0.38f, 0.74f, 0.80f, 0.062f, btnCol)
    drawProjectedQuadStroke(pt, 0.34f, 0.38f, 0.74f, 0.80f, 0.065f, Color.White.copy(alpha = 0.45f), 1.4f)
    // Crisp checkmark / play icon
    drawLine(Color.White, pt(0.44f, 0.59f, 0.072f), pt(0.52f, 0.68f, 0.072f), strokeWidth = 3.0f, cap = StrokeCap.Round)
    drawLine(Color.White, pt(0.52f, 0.68f, 0.072f), pt(0.65f, 0.50f, 0.072f), strokeWidth = 3.0f, cap = StrokeCap.Round)
}

// ============================================================================================
// FACE 23 — ROTA (3×3 Rotatable Brass Circuit Power-Routing Puzzle)
// ============================================================================================
private fun DrawScope.drawCircuitPipeFace(
    d: MonolithBankDState,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    // Deep matte PCB substrate bay
    drawProjectedQuad(pt, -0.74f, -0.74f, 0.74f, 0.52f, 0.012f, Color(0xFF101514))
    drawProjectedQuadStroke(
        pt,
        -0.74f,
        -0.74f,
        0.74f,
        0.52f,
        0.018f,
        if (d.pipeSolved) palette.ledOn else palette.brassAccent.copy(alpha = 0.45f),
        2.0f
    )

    // Power Input Beacon (Top-Left edge) & Output Beacon (Bottom-Right edge)
    drawProjectedDisc(pt, -0.74f, -0.49f, 0.048f, 0.056f, 14, palette.signalOrange)
    drawProjectedDisc(pt, 0.74f, 0.29f, 0.048f, 0.056f, 14, if (d.pipeSolved) palette.ledOn else palette.recessMid)

    val cellW = 0.44f
    val cellH = 0.39f
    val originU = -0.44f
    val originV = -0.49f

    for (r in 0..2) {
        for (c in 0..2) {
            val idx = r * 3 + c
            val cu = originU + c * cellW
            val cv = originV + r * cellH
            val hw = 0.195f
            val hh = 0.172f
            val powered = d.pipePowered[idx]

            // Rotatable machined square module tile
            val tileCol = lerp(palette.recessMid, palette.slateKey, 0.35f + shade * 0.22f)
            drawProjectedQuad(pt, cu - hw, cv - hh, cu + hw, cv + hh, 0.036f, tileCol)
            drawProjectedQuadStroke(
                pt,
                cu - hw,
                cv - hh,
                cu + hw,
                cv + hh,
                0.038f,
                if (powered) palette.signalOrange.copy(alpha = 0.65f) else palette.chamferRim.copy(alpha = 0.20f),
                1.3f
            )

            // Draw smooth-rotating brass/orange conduit arms from tile center
            val traceColor = if (powered) palette.signalOrange else palette.brassAccent.copy(alpha = 0.75f)
            val rotRad = (d.pipeVisualRot[idx] * PI / 180.0).toFloat()
            val armAngles = when (d.pipeType[idx]) {
                0 -> floatArrayOf(-PI.toFloat() / 2f, PI.toFloat() / 2f)                // N, S
                1 -> floatArrayOf(0f, PI.toFloat() / 2f)                                // E, S
                else -> floatArrayOf(0f, PI.toFloat() / 2f, PI.toFloat())               // E, S, W
            }
            val centerPt = pt(cu, cv, 0.056f)
            for (baseA in armAngles) {
                val a = baseA + rotRad
                val eu = cu + cos(a) * hw * 0.96f
                val ev = cv + sin(a) * hh * 0.96f
                drawLine(
                    color = traceColor,
                    start = centerPt,
                    end = pt(eu, ev, 0.056f),
                    strokeWidth = if (powered) 6.5f else 4.8f,
                    cap = StrokeCap.Round
                )
            }
            drawProjectedDisc(pt, cu, cv, 0.044f, 0.062f, 12, if (powered) Color.White else palette.brassAccent)
        }
    }

    // Bottom status bar + NEW CIRCUIT button
    drawProjectedQuad(pt, -0.74f, 0.58f, 0.14f, 0.80f, 0.024f, palette.recessDeep)
    drawProjectedDisc(pt, -0.54f, 0.69f, 0.042f, 0.040f, 12, if (d.pipeSolved) palette.ledOn else palette.signalOrange)
    draw3DSevenSegmentDigit(pt, d.pipeSolvedCount.coerceAtMost(9), -0.18f, 0.69f, 0.052f, 0.082f, 0.034f, palette.braunYellow)

    drawProjectedQuad(pt, 0.22f, 0.58f, 0.74f, 0.80f, 0.058f, palette.signalOrange)
    drawProjectedRing(pt, 0.48f, 0.69f, 0.060f, 0.066f, 16, Color.White, 2.4f)
}

// ============================================================================================
// FACE 24 — ORBİT (4-Planet Golden-Ratio Harmonic Orrery Music Box)
// ============================================================================================
private fun DrawScope.drawHarmonicOrreryFace(
    d: MonolithBankDState,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    // Deep nocturnal astronomical dial dish
    drawProjectedDisc(pt, 0f, -0.10f, 0.72f, 0.012f, 44, Color(0xFF0E1218))
    drawProjectedRing(pt, 0f, -0.10f, 0.73f, 0.022f, 44, palette.brassAccent.copy(alpha = 0.65f), 2.2f)

    // 12-o'clock brass meridian chime hairline
    val anyFlash = d.planetMeridianFlash.maxOrNull() ?: 0f
    drawLine(
        color = lerp(palette.brassAccent.copy(alpha = 0.55f), palette.signalOrange, anyFlash),
        start = pt(0f, -0.10f, 0.032f),
        end = pt(0f, -0.80f, 0.032f),
        strokeWidth = 2.2f + anyFlash * 2.4f,
        cap = StrokeCap.Round
    )

    // Central warm golden sun core
    drawProjectedDisc(pt, 0f, -0.10f, 0.115f, 0.064f, 20, palette.braunYellow)
    drawProjectedDisc(pt, -0.025f, -0.125f, 0.042f, 0.074f, 12, Color.White.copy(alpha = 0.7f))

    val planetColors = arrayOf(
        palette.brushedMetal,    // Inner fast
        palette.braunYellow,     // Venus
        Color(0xFF3B82F6),       // Earth Cobalt
        palette.signalOrange     // Mars Signal Orange
    )
    val planetSizes = floatArrayOf(0.048f, 0.058f, 0.064f, 0.056f)

    for (i in 0..3) {
        val r = d.planetRadii[i]
        val flash = d.planetMeridianFlash[i]
        // Concentric brass orbit track
        drawProjectedRing(
            pt,
            0f,
            -0.10f,
            r,
            0.024f,
            40,
            lerp(palette.brassAccent.copy(alpha = 0.30f), Color.White.copy(alpha = 0.85f), flash),
            1.3f + flash * 1.4f
        )

        val ang = d.planetAngles[i]
        val pu = cos(ang) * r
        val pv = -0.10f + sin(ang) * r
        val pSize = planetSizes[i] + flash * 0.018f
        val pCol = lerp(planetColors[i], Color.White, flash * 0.55f + shade * 0.12f)

        drawProjectedDisc(pt, pu + 0.015f, pv + 0.022f, pSize, 0.026f, 14, Color.Black.copy(alpha = 0.45f))
        drawProjectedDisc(pt, pu, pv, pSize, 0.068f, 18, pCol)
        drawProjectedDisc(pt, pu - pSize * 0.30f, pv - pSize * 0.30f, pSize * 0.30f, 0.078f, 10, Color.White.copy(alpha = 0.72f))
    }

    // Bottom 3 controls: SPEED, SYZYGY ALIGN (HİZA), CHIME ON/OFF
    val btnX = floatArrayOf(-0.48f, 0f, 0.48f)
    drawProjectedQuad(pt, btnX[0] - 0.20f, 0.62f, btnX[0] + 0.20f, 0.82f, 0.056f, palette.slateKey)
    val spdDots = when {
        d.orrerySpeedScale < 0.1f -> 0
        d.orrerySpeedScale < 0.75f -> 1
        d.orrerySpeedScale < 1.35f -> 2
        else -> 3
    }
    for (k in 0 until 3) {
        drawProjectedDisc(pt, btnX[0] - 0.08f + k * 0.08f, 0.72f, 0.024f, 0.064f, 8, if (k < spdDots) palette.braunYellow else palette.recessDeep)
    }

    // Center Syzygy align button (Orange)
    drawProjectedQuad(pt, btnX[1] - 0.20f, 0.62f, btnX[1] + 0.20f, 0.82f, 0.056f, palette.signalOrange)
    drawLine(Color.White, pt(0f, 0.66f, 0.064f), pt(0f, 0.78f, 0.064f), strokeWidth = 2.4f, cap = StrokeCap.Round)
    drawProjectedDisc(pt, 0f, 0.72f, 0.032f, 0.066f, 10, Color.White)

    // Right Chime Audio toggle (Green / Slate)
    drawProjectedQuad(pt, btnX[2] - 0.20f, 0.62f, btnX[2] + 0.20f, 0.82f, 0.056f, if (d.orreryChimeOn) palette.ledOn else palette.slateKey)
    drawProjectedDisc(pt, btnX[2], 0.72f, 0.036f, 0.064f, 12, if (d.orreryChimeOn) palette.recessDeep else Color.White.copy(alpha = 0.45f))
}
