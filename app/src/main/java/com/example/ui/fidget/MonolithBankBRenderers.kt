package com.example.ui.fidget

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Dispatches 3D projected rendering for the 6 Bank-B ("M-02 OYUN") Braun mechanical toy faces.
 */
internal fun DrawScope.drawBankBFace(
    engine: MonolithPhysicsEngine,
    face: MonolithFace,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    val b = engine.bankB
    when (face) {
        MonolithFace.VOLAN -> drawDiceTrayFace(b, pt, shade, palette)
        MonolithFace.SALTER -> drawCassetteDeckFace(b, pt, shade, palette)
        MonolithFace.KLIK -> drawPopItFace(b, pt, shade, palette)
        MonolithFace.BULUB -> drawMiniSynthFace(b, pt, shade, palette)
        MonolithFace.CARK -> drawSwissSafeFace(b, pt, shade, palette)
        MonolithFace.SARKAC -> drawCompassFieldFace(b, pt, palette)
    }
}

// -----------------------------------------------------------------------------
// FACE 07: ZAR — Dual Braun Acrylic Dice in Recessed Felt Shaker Tray
// -----------------------------------------------------------------------------
private fun DrawScope.drawDiceTrayFace(
    b: MonolithBankBState,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    // Deep olive-felt recessed dice shaker tray
    drawProjectedQuad(pt, -0.76f, -0.74f, 0.76f, 0.42f, 0.004f, Color(0xFF1F3327))
    drawProjectedQuadStroke(pt, -0.76f, -0.74f, 0.76f, 0.42f, 0.02f, palette.brassAccent.copy(alpha = 0.55f), 2.2f)

    // Bounce altitude & slight tumble jitter while rolling
    val lift = sin(b.diceBounce * PI.toFloat()).coerceAtLeast(0f) * 0.24f
    val jitter = sin(b.diceSpinAngle) * b.diceBounce * 0.07f

    // Die 1 (Signal Orange) at (-0.34, -0.16)
    drawProjectedDie(
        pt = pt,
        cu = -0.34f + jitter,
        cv = -0.16f - jitter * 0.6f,
        halfSize = 0.27f,
        extrude = 0.135f + lift,
        value = b.die1,
        dieColor = lerp(palette.signalOrange, Color.White, shade * 0.14f),
        pipColor = Color(0xFFFAF8F4)
    )
    // Die 2 (Warm Braun Bone) at (+0.34, -0.16)
    drawProjectedDie(
        pt = pt,
        cu = 0.34f - jitter,
        cv = -0.16f + jitter * 0.6f,
        halfSize = 0.27f,
        extrude = 0.135f + lift * 0.85f,
        value = b.die2,
        dieColor = lerp(Color(0xFFF3EFE6), Color.White, shade * 0.15f),
        pipColor = Color(0xFF1D2025)
    )

    // Bottom sum display & ROLL bar
    drawProjectedQuad(pt, -0.72f, 0.52f, 0.72f, 0.78f, 0.01f, palette.recessDeep)
    val sum = b.die1 + b.die2
    val tens = sum / 10
    val ones = sum % 10
    if (tens > 0) {
        draw3DSevenSegmentDigit(pt, tens, -0.44f, 0.65f, 0.055f, 0.085f, 0.024f, palette.signalOrange)
    }
    draw3DSevenSegmentDigit(pt, ones, -0.26f, 0.65f, 0.055f, 0.085f, 0.024f, palette.signalOrange)

    // Tactile Orange Roll Plunger on right side of bottom strip
    val btnH = if (b.diceRollTimer > 0f) 0.055f else 0.105f
    drawProjectedQuad(pt, 0.02f, 0.55f, 0.66f, 0.75f, btnH, palette.signalOrange)
    drawProjectedDisc(pt, 0.34f, 0.65f, 0.045f, btnH + 0.008f, 12, Color.White)
}

private fun DrawScope.drawProjectedDie(
    pt: ProjectFn,
    cu: Float,
    cv: Float,
    halfSize: Float,
    extrude: Float,
    value: Int,
    dieColor: Color,
    pipColor: Color
) {
    // Contact shadow on felt tray
    drawProjectedQuad(pt, cu - halfSize + 0.04f, cv - halfSize + 0.05f, cu + halfSize + 0.04f, cv + halfSize + 0.05f, 0.012f, Color.Black.copy(alpha = 0.45f))
    // Lower sidewall base
    drawProjectedQuad(pt, cu - halfSize, cv - halfSize, cu + halfSize, cv + halfSize, 0.03f, lerp(dieColor, Color.Black, 0.38f))
    // Raised top face
    drawProjectedQuad(pt, cu - halfSize, cv - halfSize, cu + halfSize, cv + halfSize, extrude, dieColor)
    drawProjectedQuadStroke(pt, cu - halfSize, cv - halfSize, cu + halfSize, cv + halfSize, extrude + 0.004f, Color.White.copy(alpha = 0.38f), 1.5f)

    val s = halfSize * 0.52f
    val pips: List<Pair<Float, Float>> = when (value.coerceIn(1, 6)) {
        1 -> listOf(0f to 0f)
        2 -> listOf(-s to -s, s to s)
        3 -> listOf(-s to -s, 0f to 0f, s to s)
        4 -> listOf(-s to -s, s to -s, -s to s, s to s)
        5 -> listOf(-s to -s, s to -s, 0f to 0f, -s to s, s to s)
        else -> listOf(-s to -s, s to -s, -s to 0f, s to 0f, -s to s, s to s)
    }
    for ((pu, pv) in pips) {
        drawProjectedDisc(pt, cu + pu, cv + pv, halfSize * 0.165f, extrude + 0.008f, 12, pipColor)
    }
}

// -----------------------------------------------------------------------------
// FACE 08: KASET — Braun / Sony Dual-Reel Cassette Deck & Transport Keys
// -----------------------------------------------------------------------------
private fun DrawScope.drawCassetteDeckFace(
    b: MonolithBankBState,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    // Cassette shell recess
    drawProjectedQuad(pt, -0.76f, -0.74f, 0.76f, 0.24f, 0.006f, palette.recessDeep)
    drawProjectedQuadStroke(pt, -0.76f, -0.74f, 0.76f, 0.24f, 0.02f, palette.chamferRim.copy(alpha = 0.35f), 1.8f)

    // Orange retro Braun cassette label band across top
    drawProjectedQuad(pt, -0.70f, -0.68f, 0.70f, -0.46f, 0.02f, palette.signalOrange)
    // 3-digit live tape counter in top-right of cassette window
    val cnt = b.tapeCounter.roundToInt().coerceIn(0, 999)
    drawProjectedQuad(pt, 0.14f, -0.65f, 0.66f, -0.49f, 0.024f, palette.recessDeep)
    draw3DSevenSegmentDigit(pt, (cnt / 100) % 10, 0.25f, -0.57f, 0.042f, 0.055f, 0.03f, Color.White)
    draw3DSevenSegmentDigit(pt, (cnt / 10) % 10, 0.40f, -0.57f, 0.042f, 0.055f, 0.03f, Color.White)
    draw3DSevenSegmentDigit(pt, cnt % 10, 0.55f, -0.57f, 0.042f, 0.055f, 0.03f, Color.White)

    // Magnetic tape spool window with brown magnetic tape packs
    drawProjectedQuad(pt, -0.66f, -0.38f, 0.66f, 0.14f, 0.014f, Color(0xFF141210))
    val packRatio = (cnt / 1000f).coerceIn(0.15f, 0.85f)
    val leftPackR = 0.18f + (1f - packRatio) * 0.11f
    val rightPackR = 0.18f + packRatio * 0.11f
    drawProjectedDisc(pt, -0.34f, -0.12f, leftPackR, 0.022f, 22, Color(0xFF4B2E1E))
    drawProjectedDisc(pt, 0.34f, -0.12f, rightPackR, 0.022f, 22, Color(0xFF4B2E1E))
    // Tape ribbon bridge across bottom rollers
    drawLine(
        color = Color(0xFF6B4226),
        start = pt(-0.34f, -0.12f + leftPackR * 0.85f, 0.026f),
        end = pt(0.34f, -0.12f + rightPackR * 0.85f, 0.026f),
        strokeWidth = 3.0f
    )

    // Left & Right 3-tooth spinning white/metal cassette hubs
    drawCassetteHub(pt, -0.34f, -0.12f, b.tapeReelAngle, palette)
    drawCassetteHub(pt, 0.34f, -0.12f, b.tapeReelAngle * 1.15f, palette)

    // 4 Tactile Braun Tape Transport Piano Keys along bottom: [<< REW] [|| STOP] [> PLAY] [>> FF]
    val keyModes = intArrayOf(-1, 0, 1, 2)
    val keyColors = arrayOf(palette.slateKey, palette.recessMid, palette.signalOrange, palette.slateKey)
    for (i in 0 until 4) {
        val kuMin = -0.74f + i * 0.38f
        val kuMax = kuMin + 0.33f
        val active = b.tapeMode == keyModes[i]
        val kh = if (active) 0.055f else 0.12f
        val c = lerp(keyColors[i], Color.White, if (active) 0.15f else shade * 0.12f)
        drawProjectedQuad(pt, kuMin, 0.36f, kuMax, 0.78f, 0.015f, palette.recessDeep)
        drawProjectedQuad(pt, kuMin + 0.015f, 0.38f, kuMax - 0.015f, 0.76f, kh, c)
        // Minimal transport icon glyph on keycap
        val midU = (kuMin + kuMax) * 0.5f
        val midV = 0.57f
        val glyphColor = Color.White.copy(alpha = 0.92f)
        when (keyModes[i]) {
            0 -> drawProjectedQuad(pt, midU - 0.055f, midV - 0.055f, midU + 0.055f, midV + 0.055f, kh + 0.008f, glyphColor)
            1 -> {
                val p = Path().apply {
                    val a = pt(midU - 0.055f, midV - 0.07f, kh + 0.008f)
                    val bPt = pt(midU + 0.07f, midV, kh + 0.008f)
                    val cPt = pt(midU - 0.055f, midV + 0.07f, kh + 0.008f)
                    moveTo(a.x, a.y); lineTo(bPt.x, bPt.y); lineTo(cPt.x, cPt.y); close()
                }
                drawPath(p, color = glyphColor)
            }
            -1 -> {
                drawLine(glyphColor, pt(midU + 0.06f, midV - 0.06f, kh + 0.008f), pt(midU - 0.04f, midV, kh + 0.008f), 2.8f, StrokeCap.Round)
                drawLine(glyphColor, pt(midU - 0.04f, midV, kh + 0.008f), pt(midU + 0.06f, midV + 0.06f, kh + 0.008f), 2.8f, StrokeCap.Round)
            }
            2 -> {
                drawLine(glyphColor, pt(midU - 0.06f, midV - 0.06f, kh + 0.008f), pt(midU + 0.04f, midV, kh + 0.008f), 2.8f, StrokeCap.Round)
                drawLine(glyphColor, pt(midU + 0.04f, midV, kh + 0.008f), pt(midU - 0.06f, midV + 0.06f, kh + 0.008f), 2.8f, StrokeCap.Round)
            }
        }
    }
}

private fun DrawScope.drawCassetteHub(
    pt: ProjectFn,
    cu: Float,
    cv: Float,
    angle: Float,
    palette: BraunMonolithPalette
) {
    drawProjectedDisc(pt, cu, cv, 0.145f, 0.055f, 20, palette.brushedMetal)
    drawProjectedDisc(pt, cu, cv, 0.078f, 0.062f, 16, palette.recessDeep)
    for (t in 0 until 3) {
        val a = angle + (t * 2.0 * PI / 3.0).toFloat()
        drawLine(
            color = palette.signalOrange,
            start = pt(cu + cos(a) * 0.05f, cv + sin(a) * 0.05f, 0.072f),
            end = pt(cu + cos(a) * 0.13f, cv + sin(a) * 0.13f, 0.072f),
            strokeWidth = 3.4f,
            cap = StrokeCap.Round
        )
    }
}

// -----------------------------------------------------------------------------
// FACE 09: BALON — 3x3 Infinite Tactile Braun Pop-It Matrix
// -----------------------------------------------------------------------------
private fun DrawScope.drawPopItFace(
    b: MonolithBankBState,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    drawProjectedQuad(pt, -0.76f, -0.76f, 0.76f, 0.76f, 0.006f, palette.recessDeep)
    val rowColors = arrayOf(palette.signalOrange, palette.braunYellow, palette.braunOlive)
    val coords = floatArrayOf(-0.46f, 0f, 0.46f)

    for (row in 0 until 3) {
        for (col in 0 until 3) {
            val idx = row * 3 + col
            val cu = coords[col]
            val cv = coords[row]
            val pAnim = b.popAnim[idx] // 0 = raised dome, 1 = popped inward!
            val baseC = rowColors[row]

            // Socket ring
            drawProjectedDisc(pt, cu, cv, 0.215f, 0.015f, 24, palette.recessMid)
            if (pAnim < 0.5f) {
                // Raised glossy silicone dome
                val h = 0.145f * (1f - pAnim * 1.4f) + 0.02f
                val domeC = lerp(baseC, Color.White, shade * 0.22f)
                drawProjectedDisc(pt, cu, cv, 0.195f, 0.025f, 22, lerp(baseC, Color.Black, 0.35f))
                drawProjectedDisc(pt, cu, cv, 0.188f, h, 22, domeC)
                // Specular top-left glint on raised bubble
                drawProjectedDisc(pt, cu - 0.055f, cv - 0.055f, 0.055f, h + 0.008f, 12, Color.White.copy(alpha = 0.50f))
            } else {
                // Inverted recessed concave crater
                val craterC = lerp(baseC, Color.Black, 0.42f)
                drawProjectedDisc(pt, cu, cv, 0.185f, 0.008f, 22, craterC)
                drawProjectedDisc(pt, cu, cv, 0.125f, -0.025f, 18, lerp(baseC, Color.Black, 0.62f))
                drawProjectedRing(pt, cu, cv, 0.185f, 0.02f, 22, baseC.copy(alpha = 0.72f), 2.0f)
            }
        }
    }
}

// -----------------------------------------------------------------------------
// FACE 10: PİYANO — 7-Key Braun Pentatonic Analog Synth (C5..D6)
// -----------------------------------------------------------------------------
private fun DrawScope.drawMiniSynthFace(
    b: MonolithBankBState,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    // Upper glowing Braun LED frequency bar display
    drawProjectedQuad(pt, -0.76f, -0.74f, 0.76f, -0.30f, 0.008f, palette.recessDeep)
    val keyW = 1.44f / 7f

    for (i in 0 until 7) {
        val uMin = -0.72f + i * keyW + 0.015f
        val uMax = uMin + keyW - 0.03f
        val midU = (uMin + uMax) * 0.5f
        val glow = b.synthGlow[i]
        val pressed = b.synthPressed[i]

        // Glowing LED bar above each key
        val barTop = -0.34f - (0.08f + glow * 0.30f)
        val ledColor = when (i) {
            0, 5 -> palette.signalOrange
            2, 4 -> palette.braunYellow
            else -> palette.ledOn
        }
        drawProjectedQuad(pt, uMin + 0.02f, -0.68f, uMax - 0.02f, -0.35f, 0.012f, palette.recessMid)
        if (glow > 0.03f) {
            drawProjectedQuad(pt, uMin + 0.02f, barTop, uMax - 0.02f, -0.35f, 0.022f, ledColor.copy(alpha = 0.4f + glow * 0.6f))
        }

        // 3D Extruded Piano Key (Braun/TE style rounded-flat tactile keys)
        val keyH = if (pressed) 0.045f else 0.135f
        val keyBase = when (i) {
            0 -> palette.signalOrange
            3 -> palette.braunYellow
            else -> Color(0xFFF3F1EC)
        }
        val keyColor = lerp(keyBase, Color.White, shade * 0.14f)
        drawProjectedQuad(pt, uMin, -0.18f, uMax, 0.76f, 0.018f, palette.recessDeep)
        drawProjectedQuad(pt, uMin, -0.18f, uMax, 0.74f, keyH, keyColor)
        // Tactile circular finger dimple near bottom of each key
        drawProjectedDisc(pt, midU, 0.54f, 0.055f, keyH + 0.006f, 14, lerp(keyColor, Color.Black, 0.22f))
    }
}

// -----------------------------------------------------------------------------
// FACE 11: KASA — Swiss Steel Combination Safe Cracker (00..39)
// -----------------------------------------------------------------------------
private fun DrawScope.drawSwissSafeFace(
    b: MonolithBankBState,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    // 3 Vault Tumbler Lock Status LEDs across top
    val ledCols = floatArrayOf(-0.34f, 0f, 0.34f)
    for (i in 0 until 3) {
        val unlocked = i < b.safeStage || b.safeUnlockFlash > 0.1f
        val c = if (unlocked) palette.ledOn else palette.recessMid
        drawProjectedDisc(pt, ledCols[i], -0.74f, 0.065f, 0.035f, 16, c)
        if (unlocked) {
            drawProjectedRing(pt, ledCols[i], -0.74f, 0.095f, 0.04f, 16, palette.ledOn.copy(alpha = 0.5f), 2.4f)
        }
    }

    // Outer recessed steel safe ring (40 graduation marks)
    val cy = 0.06f
    drawProjectedDisc(pt, 0f, cy, 0.68f, 0.01f, 44, palette.recessDeep)
    val targetNum = b.safeSecret[b.safeStage.coerceIn(0, 2)]
    val isOnTarget = abs(b.safeDialNumber - targetNum) <= 1 || abs(b.safeDialNumber - targetNum) >= 39

    for (i in 0 until 40) {
        val a = -b.safeAngle + (i * 2.0 * PI / 40.0).toFloat() - (PI / 2.0).toFloat()
        val major = i % 5 == 0
        val rIn = if (major) 0.54f else 0.585f
        val rOut = 0.655f
        drawLine(
            color = if (major) Color.White.copy(alpha = 0.85f) else palette.inkSubtle.copy(alpha = 0.45f),
            start = pt(cos(a) * rIn, cy + sin(a) * rIn, 0.025f),
            end = pt(cos(a) * rOut, cy + sin(a) * rOut, 0.025f),
            strokeWidth = if (major) 2.2f else 1.1f
        )
    }

    // Top 12 o'clock red/orange alignment index triangle
    val markerColor = if (isOnTarget) palette.ledOn else palette.signalOrange
    drawProjectedDisc(pt, 0f, cy - 0.69f, 0.055f, 0.055f, 12, markerColor)

    // Heavy knurled steel vault knob in center
    val knobH = 0.145f
    drawProjectedDisc(pt, 0f, cy, 0.46f, 0.03f, 36, palette.recessMid)
    drawProjectedDisc(pt, 0f, cy, 0.44f, knobH, 36, lerp(palette.slateKey, palette.brushedMetal, 0.35f + shade * 0.40f))
    drawProjectedRing(pt, 0f, cy, 0.44f, knobH + 0.005f, 36, if (isOnTarget) palette.ledOn else palette.chamferRim.copy(alpha = 0.5f), if (isOnTarget) 3.4f else 1.8f)

    // Current dial number (00..39) printed cleanly in 3D inside vault hub
    val dTens = (b.safeDialNumber / 10) % 10
    val dOnes = b.safeDialNumber % 10
    draw3DSevenSegmentDigit(pt, dTens, -0.11f, cy, 0.075f, 0.12f, knobH + 0.015f, if (isOnTarget) palette.ledOn else Color.White)
    draw3DSevenSegmentDigit(pt, dOnes, 0.11f, cy, 0.075f, 0.12f, knobH + 0.015f, if (isOnTarget) palette.ledOn else Color.White)
}

// -----------------------------------------------------------------------------
// FACE 12: PUSULA — 5x5 Kinetic Ferrofluid / Magnetic Micro-Compass Grid
// -----------------------------------------------------------------------------
private fun DrawScope.drawCompassFieldFace(
    b: MonolithBankBState,
    pt: ProjectFn,
    palette: BraunMonolithPalette
) {
    // Deep recessed glass compass chamber
    drawProjectedQuad(pt, -0.76f, -0.76f, 0.76f, 0.76f, 0.004f, palette.recessDeep)
    drawProjectedQuadStroke(pt, -0.76f, -0.76f, 0.76f, 0.76f, 0.025f, palette.chamferRim.copy(alpha = 0.35f), 2.0f)

    // 25 pivoting steel & signal-orange micro-compass needles
    for (row in 0 until 5) {
        for (col in 0 until 5) {
            val idx = row * 5 + col
            val cu = -0.56f + col * 0.28f
            val cv = -0.56f + row * 0.28f
            val ang = b.needleAngles[idx]
            val halfL = 0.105f
            val dx = cos(ang) * halfL
            val dy = sin(ang) * halfL

            // Subtle circular dial cell
            drawProjectedRing(pt, cu, cv, 0.118f, 0.012f, 14, palette.inkSubtle.copy(alpha = 0.18f), 1.0f)
            // South half (brushed steel)
            drawLine(
                color = palette.brushedMetal.copy(alpha = 0.72f),
                start = pt(cu - dx, cv - dy, 0.048f),
                end = pt(cu, cv, 0.056f),
                strokeWidth = 3.2f,
                cap = StrokeCap.Round
            )
            // North magnetic tip (Braun Signal Orange)
            drawLine(
                color = palette.signalOrange,
                start = pt(cu, cv, 0.056f),
                end = pt(cu + dx, cv + dy, 0.048f),
                strokeWidth = 3.8f,
                cap = StrokeCap.Round
            )
            // Brass pivot pin
            drawProjectedDisc(pt, cu, cv, 0.024f, 0.065f, 8, palette.brassAccent)
        }
    }

    // Subtle glowing magnetic attraction halo under user's thumb
    if (b.magnetActive) {
        drawProjectedRing(pt, b.magnetTargetU, b.magnetTargetV, 0.18f, 0.08f, 20, palette.signalOrange.copy(alpha = 0.70f), 2.5f)
    }
}
