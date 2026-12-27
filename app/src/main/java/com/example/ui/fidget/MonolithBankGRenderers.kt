package com.example.ui.fidget

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 3D Projected Face Renderers for Bank G ("M-07 YAYLAR" — Springs, Mechanical Switches, Camera Optics & Horology):
 *  - Face 37 (VOLAN):  KLAVYE — 4-Type Mechanical Keyboard Switch Tester (Blue Clicky / Orange Tactile / Red Linear / Green Buckling)
 *  - Face 38 (SALTER): KAMERA — Leica Film Advance Ratchet Lever, 5-Speed Shutter Dial & 6-Blade Mechanical Aperture Iris
 *  - Face 39 (KLIK):   PİNBOL — Coiled Spring Plunger & 3-Bell Steel Pinball Bumper Launcher
 *  - Face 40 (BULUB):  BEZEL  — Strictly Unidirectional 60-Click Diver's Watch Bezel with Hard Pawl Stop
 *  - Face 41 (CARK):   KADRAN — Vintage Rotary Telephone Dial with Centrifugal Governor Return Clicks
 *  - Face 42 (SARKAC): YAYLAR — 3-Architecture Spring Bench (Helical Coil + Belleville Snap-Through Arch + Archimedes Spiral)
 */
internal fun DrawScope.drawBankGFace(
    engine: MonolithPhysicsEngine,
    face: MonolithFace,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    when (face) {
        MonolithFace.VOLAN -> drawMechKeyboardFace(engine.bankG, pt, shade, palette)
        MonolithFace.SALTER -> drawLeicaCameraFace(engine.bankG, pt, shade, palette)
        MonolithFace.KLIK -> drawPinballPlungerFace(engine.bankG, pt, shade, palette)
        MonolithFace.BULUB -> drawDiverBezelFace(engine.bankG, pt, shade, palette)
        MonolithFace.CARK -> drawRotaryDialFace(engine.bankG, pt, shade, palette)
        MonolithFace.SARKAC -> drawSpringBenchFace(engine.bankG, pt, shade, palette)
    }
}

// -----------------------------------------------------------------------------
// FACE 37: KLAVYE — 4-Type Mechanical Keyboard Switch Tester with Exposed Coils
// -----------------------------------------------------------------------------
private fun DrawScope.drawMechKeyboardFace(
    g: MonolithBankGState,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    // Anodized aluminum switch plate + actuation counter header
    drawProjectedQuad(pt, -0.76f, -0.76f, 0.76f, 0.76f, 0.008f, palette.recessDeep)

    // Top 3-digit actuation counter window
    drawProjectedQuad(pt, -0.68f, -0.70f, 0.68f, -0.44f, 0.015f, palette.recessMid)
    val acts = g.totalSwitchActuations % 1000
    draw3DSevenSegmentDigit(pt, (acts / 100) % 10, 0.16f, -0.57f, 0.045f, 0.082f, 0.025f, palette.signalOrange)
    draw3DSevenSegmentDigit(pt, (acts / 10) % 10, 0.34f, -0.57f, 0.045f, 0.082f, 0.025f, palette.signalOrange)
    draw3DSevenSegmentDigit(pt, acts % 10, 0.52f, -0.57f, 0.045f, 0.082f, 0.025f, palette.signalOrange)

    // Active switch indicator LEDs on left of header
    val stemColors = arrayOf(
        Color(0xFF2563EB), // 0: Clicky Blue Box Navy
        Color(0xFFEA580C), // 1: Tactile Orange Boba
        Color(0xFFDC2626), // 2: Linear Red Silk
        Color(0xFF16A34A)  // 3: Buckling Spring Green
    )
    for (i in 0..3) {
        val lu = -0.56f + i * 0.14f
        val active = g.lastSwitchIndex == i
        drawProjectedDisc(
            pt, lu, -0.57f, if (active) 0.048f else 0.032f, 0.028f, 14,
            if (active) stemColors[i] else stemColors[i].copy(alpha = 0.35f)
        )
    }

    // 2x2 Mechanical Switch Tester Sockets
    val centers = arrayOf(
        -0.36f to -0.08f,
        0.36f to -0.08f,
        -0.36f to 0.44f,
        0.36f to 0.44f
    )
    for (i in 0..3) {
        val (cu, cv) = centers[i]
        val depth = g.keyDepth[i]
        val keyH = 0.175f * (1f - depth * 0.72f) + 0.025f
        val stemCol = stemColors[i]

        // Translucent switch housing base + exposed internal brass coil spring!
        drawProjectedQuad(pt, cu - 0.27f, cv - 0.21f, cu + 0.27f, cv + 0.21f, 0.018f, palette.recessMid)
        drawProjectedQuadStroke(pt, cu - 0.27f, cv - 0.21f, cu + 0.27f, cv + 0.21f, 0.024f, palette.chamferRim.copy(alpha = 0.35f), 1.4f)

        // Visible internal helical spring compressing on stem press
        val springTop = cv - 0.14f + depth * 0.10f
        draw3DHelicalSpring(
            pt = pt,
            cu = cu,
            vStart = springTop,
            vEnd = cv + 0.15f,
            halfWidth = 0.055f,
            coils = 4,
            extrude = 0.035f,
            color = palette.brassAccent.copy(alpha = 0.90f),
            strokeWidth = 2.6f
        )

        // Translucent sculpted Braun keycap collar & top
        drawProjectedQuad(pt, cu - 0.22f, cv - 0.165f, cu + 0.22f, cv + 0.165f, 0.04f, lerp(stemCol, Color.Black, 0.55f))
        val capCol = lerp(stemCol, Color.White, shade * 0.16f)
        drawProjectedQuad(pt, cu - 0.20f, cv - 0.15f, cu + 0.20f, cv + 0.15f, keyH, capCol.copy(alpha = 0.90f))
        drawProjectedQuadStroke(pt, cu - 0.20f, cv - 0.15f, cu + 0.20f, cv + 0.15f, keyH + 0.005f, Color.White.copy(alpha = 0.45f), 1.6f)

        // Iconic Cherry MX '+' cross-stem symbol sculpted into translucent cap center!
        val crossCol = Color.White.copy(alpha = 0.92f)
        drawLine(color = crossCol, start = pt(cu - 0.075f, cv, keyH + 0.01f), end = pt(cu + 0.075f, cv, keyH + 0.01f), strokeWidth = 4.0f, cap = StrokeCap.Round)
        drawLine(color = crossCol, start = pt(cu, cv - 0.075f, keyH + 0.01f), end = pt(cu, cv + 0.075f, keyH + 0.01f), strokeWidth = 4.0f, cap = StrokeCap.Round)
    }
}

// -----------------------------------------------------------------------------
// FACE 38: KAMERA — Leica Film Advance Lever, Shutter Dial & 6-Blade Iris
// -----------------------------------------------------------------------------
private fun DrawScope.drawLeicaCameraFace(
    g: MonolithBankGState,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    // Classic Leica Top Deck (silver chrome top band + vulcanite leatherette body)
    drawProjectedQuad(pt, -0.76f, -0.76f, 0.76f, -0.24f, 0.03f, lerp(palette.bodyMid, palette.brushedMetal, 0.58f + shade * 0.30f))
    drawProjectedQuad(pt, -0.76f, -0.24f, 0.76f, 0.76f, 0.012f, palette.recessDeep)

    // 1. Top-Left 5-Speed Shutter Dial (u = -0.44, v = -0.50)
    drawProjectedDisc(pt, -0.44f, -0.50f, 0.175f, 0.095f, 24, palette.slateKey)
    drawProjectedRing(pt, -0.44f, -0.50f, 0.175f, 0.10f, 24, palette.brushedMetal, 2.0f)
    val speedAngle = (-PI * 0.75 + g.shutterSpeedIdx * (PI * 0.35)).toFloat()
    drawLine(
        color = palette.signalOrange,
        start = pt(-0.44f, -0.50f, 0.108f),
        end = pt(-0.44f + cos(speedAngle) * 0.14f, -0.50f + sin(speedAngle) * 0.14f, 0.108f),
        strokeWidth = 3.8f,
        cap = StrokeCap.Round
    )

    // 2. Top-Center Frame Counter Window (01..36)
    drawProjectedQuad(pt, -0.15f, -0.62f, 0.17f, -0.38f, 0.035f, palette.recessDeep)
    draw3DSevenSegmentDigit(pt, (g.filmFrame / 10) % 10, -0.05f, -0.50f, 0.038f, 0.072f, 0.042f, palette.signalOrange)
    draw3DSevenSegmentDigit(pt, g.filmFrame % 10, 0.07f, -0.50f, 0.038f, 0.072f, 0.042f, palette.signalOrange)

    // 3. Top-Right Film Advance Ratchet Lever & Concentric Shutter Release Button (u = 0.44, v = -0.50)
    val pivotU = 0.44f
    val pivotV = -0.50f
    // Lever sweeps clockwise from 195° toward 310°
    val leverAng = (PI * 0.90 - g.advanceAngle * 1.45f).toFloat()
    val tipU = pivotU + cos(leverAng) * 0.44f
    val tipV = pivotV + sin(leverAng) * 0.44f
    // Advance lever arm + black ergonomic thumb tip
    drawLine(
        color = palette.brushedMetal,
        start = pt(pivotU, pivotV, 0.10f),
        end = pt(tipU, tipV, 0.125f),
        strokeWidth = 9.0f,
        cap = StrokeCap.Round
    )
    drawProjectedDisc(pt, tipU, tipV, 0.075f, 0.135f, 16, palette.slateKey)

    // Concentric Shutter Release Button at pivot (glows orange ring when film is COCKED!)
    drawProjectedDisc(pt, pivotU, pivotV, 0.155f, 0.125f, 22, palette.brushedMetal)
    drawProjectedDisc(
        pt, pivotU, pivotV, 0.10f, if (g.irisClosure > 0.2f) 0.12f else 0.175f, 18,
        if (g.filmCocked) palette.signalOrange else palette.brassAccent
    )

    // 4. Giant 6-Blade Mechanical Aperture Lens Barrel (u = 0, v = 0.26)
    val lu = 0f
    val lv = 0.26f
    drawProjectedDisc(pt, lu, lv, 0.44f, 0.085f, 36, palette.brushedMetal)
    drawProjectedDisc(pt, lu, lv, 0.37f, 0.10f, 36, palette.recessDeep)

    // 6 Interlocking Aperture Blades closing dynamically on shutter fire!
    val apertureR = 0.28f * (1f - g.irisClosure * 0.88f) + 0.02f
    for (b in 0 until 6) {
        val a0 = (b * PI / 3.0).toFloat() + g.irisClosure * 0.45f
        val a1 = ((b + 1) * PI / 3.0).toFloat() + g.irisClosure * 0.45f
        val pOuter0 = pt(lu + cos(a0) * 0.35f, lv + sin(a0) * 0.35f, 0.105f)
        val pOuter1 = pt(lu + cos(a1) * 0.35f, lv + sin(a1) * 0.35f, 0.105f)
        val pInner = pt(lu + cos(a0 + 0.55f) * apertureR, lv + sin(a0 + 0.55f) * apertureR, 0.112f)
        val bladePath = Path().apply {
            moveTo(pOuter0.x, pOuter0.y); lineTo(pOuter1.x, pOuter1.y); lineTo(pInner.x, pInner.y); close()
        }
        drawPath(bladePath, color = lerp(palette.slateKey, palette.recessMid, (b % 2) * 0.4f))
        drawPath(bladePath, color = palette.chamferRim.copy(alpha = 0.35f), style = Stroke(width = 1.2f))
    }

    // Optical glass glint inside open iris
    if (g.irisClosure < 0.7f) {
        drawProjectedDisc(pt, lu - 0.06f, lv - 0.06f, apertureR * 0.35f, 0.118f, 14, Color(0xFF38BDF8).copy(alpha = 0.28f))
    }
    drawProjectedRing(pt, lu, lv, 0.41f, 0.108f, 36, palette.signalOrange.copy(alpha = if (g.filmCocked) 0.85f else 0.30f), 2.2f)
}

// -----------------------------------------------------------------------------
// FACE 39: PİNBOL — Coiled Spring Plunger & 3-Bell Pinball Bumper Launcher
// -----------------------------------------------------------------------------
private fun DrawScope.drawPinballPlungerFace(
    g: MonolithBankGState,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    // Pinball Playfield Chamber
    drawProjectedQuad(pt, -0.74f, -0.74f, 0.74f, 0.74f, 0.006f, palette.recessDeep)
    drawProjectedQuadStroke(pt, -0.74f, -0.74f, 0.74f, 0.74f, 0.02f, palette.chamferRim.copy(alpha = 0.30f), 1.8f)

    // Right Brass Shooter Lane Divider Wall
    drawLine(
        color = palette.brassAccent,
        start = pt(0.42f, -0.28f, 0.04f),
        end = pt(0.42f, 0.68f, 0.04f),
        strokeWidth = 4.2f,
        cap = StrokeCap.Round
    )

    // Top-Left Mechanical Score Readout
    val score = g.pinballScore % 1000
    draw3DSevenSegmentDigit(pt, (score / 100) % 10, -0.58f, 0.56f, 0.042f, 0.075f, 0.025f, palette.braunYellow)
    draw3DSevenSegmentDigit(pt, (score / 10) % 10, -0.44f, 0.56f, 0.042f, 0.075f, 0.025f, palette.braunYellow)
    draw3DSevenSegmentDigit(pt, score % 10, -0.30f, 0.56f, 0.042f, 0.075f, 0.025f, palette.braunYellow)

    // 3 Steel Pop-Bumper Bells!
    for (i in g.bumpers.indices) {
        val (bu, bv) = g.bumpers[i]
        val glow = g.bumperGlow[i]
        if (glow > 0.05f) {
            val cPos = pt(bu, bv, 0.06f)
            drawCircle(color = palette.signalOrange.copy(alpha = glow * 0.45f), radius = 34f, center = cPos)
        }
        drawProjectedDisc(pt, bu, bv, 0.145f, 0.04f, 22, palette.brushedMetal)
        drawProjectedDisc(
            pt, bu, bv, 0.115f, 0.095f, 20,
            lerp(if (i == 1) palette.braunYellow else palette.signalOrange, Color.White, glow * 0.65f + shade * 0.12f)
        )
        drawProjectedDisc(pt, bu, bv, 0.045f, 0.105f, 14, palette.recessDeep)
    }

    // Coiled Pinball Shooter Plunger Rod in Right Chute (u = 0.56)
    val plungerTopV = 0.34f + g.plungerPull * 0.34f
    // Compressed helical coil spring between plunger head and bottom wall (v = 0.72)
    draw3DHelicalSpring(
        pt = pt,
        cu = 0.56f,
        vStart = plungerTopV + 0.04f,
        vEnd = 0.72f,
        halfWidth = 0.065f,
        coils = 7,
        extrude = 0.065f,
        color = lerp(palette.brushedMetal, palette.signalOrange, g.plungerPull * 0.75f),
        strokeWidth = 3.2f
    )
    // Plunger flat striker plate + chrome pull knob
    drawProjectedQuad(pt, 0.48f, plungerTopV - 0.03f, 0.64f, plungerTopV + 0.04f, 0.11f, palette.brassAccent)
    drawProjectedDisc(pt, 0.56f, plungerTopV + 0.06f, 0.085f, 0.155f, 18, palette.signalOrange)

    // Chrome Steel Pinball Sphere
    val ballPos = pt(g.pinBallU, g.pinBallV, 0.085f)
    val ballR = (pt(g.pinBallU + 0.068f, g.pinBallV, 0.085f) - ballPos).getDistance().coerceAtLeast(7f)
    drawCircle(color = Color.Black.copy(alpha = 0.5f), radius = ballR, center = pt(g.pinBallU + 0.02f, g.pinBallV + 0.025f, 0.02f))
    drawCircle(color = Color(0xFFE5EAF2), radius = ballR, center = ballPos)
    drawCircle(color = Color.White, radius = ballR * 0.38f, center = ballPos.copy(x = ballPos.x - ballR * 0.3f, y = ballPos.y - ballR * 0.3f))
}

// -----------------------------------------------------------------------------
// FACE 40: BEZEL — Strictly Unidirectional 60-Click Diver's Watch Bezel
// -----------------------------------------------------------------------------
private fun DrawScope.drawDiverBezelFace(
    g: MonolithBankGState,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    // Deep watch case recess
    drawProjectedDisc(pt, 0f, 0f, 0.78f, 0.01f, 48, palette.recessDeep)

    // Rotating 60-Click Knurled Outer Diver Bezel Ring
    val outerR = 0.74f
    val innerR = 0.50f
    val bezelExt = 0.115f

    // 60 Scalloped Knurl Flutes around outer rim
    for (i in 0 until 60) {
        val a = g.bezelAngle + (i * 2.0 * PI / 60.0).toFloat()
        val isFive = i % 5 == 0
        val r0 = if (isFive) outerR - 0.045f else outerR - 0.028f
        drawLine(
            color = lerp(palette.bodyDark, palette.brushedMetal, 0.45f + shade * 0.35f),
            start = pt(cos(a) * r0, sin(a) * r0, bezelExt),
            end = pt(cos(a) * outerR, sin(a) * outerR, bezelExt - 0.02f),
            strokeWidth = if (isFive) 3.4f else 1.8f,
            cap = StrokeCap.Round
        )
    }

    // Matte ceramic bezel insert annulus
    drawProjectedDisc(pt, 0f, 0f, outerR - 0.03f, bezelExt, 44, palette.slateKey)
    drawProjectedRing(
        pt, 0f, 0f, outerR - 0.03f, bezelExt + 0.004f, 44,
        if (g.bezelBlockFlash > 0.1f) Color(0xFFEF4444) else palette.chamferRim.copy(alpha = 0.45f),
        2.6f
    )

    // 15-Minute First-Quarter Dive Orange Sector + Minute Hash Marks!
    for (i in 0 until 60) {
        val a = g.bezelAngle - (PI / 2.0).toFloat() + (i * 2.0 * PI / 60.0).toFloat()
        val isFive = i % 5 == 0
        if (i in 1..15 || isFive) {
            val rIn = if (isFive) 0.54f else 0.58f
            val rOut = 0.67f
            val col = if (i in 1..15) palette.signalOrange else Color.White.copy(alpha = 0.90f)
            drawLine(
                color = col,
                start = pt(cos(a) * rIn, sin(a) * rIn, bezelExt + 0.008f),
                end = pt(cos(a) * rOut, sin(a) * rOut, bezelExt + 0.008f),
                strokeWidth = if (isFive) 3.2f else 1.6f,
                cap = StrokeCap.Round
            )
        }
    }

    // Iconic 12-o'clock Luminous Pearl Triangle Pip on Bezel
    val pipA = g.bezelAngle - (PI / 2.0).toFloat()
    drawProjectedDisc(pt, cos(pipA) * 0.61f, sin(pipA) * 0.61f, 0.068f, bezelExt + 0.015f, 16, palette.signalOrange)
    drawProjectedDisc(pt, cos(pipA) * 0.61f, sin(pipA) * 0.61f, 0.036f, bezelExt + 0.022f, 12, Color(0xFFD9F99D))

    // Fixed Center Sapphire Dial showing current click index (00..59) & Unidirectional CCW Arrow
    drawProjectedDisc(pt, 0f, 0f, innerR, 0.045f, 36, palette.recessDeep)
    drawProjectedRing(pt, 0f, 0f, innerR, 0.065f, 36, palette.brushedMetal.copy(alpha = 0.65f), 2.2f)

    // Digital elapsed-minutes readout inside sapphire dial
    val mins = g.bezelClickIndex % 60
    draw3DSevenSegmentDigit(pt, (mins / 10) % 10, -0.14f, -0.02f, 0.075f, 0.13f, 0.055f, palette.signalOrange)
    draw3DSevenSegmentDigit(pt, mins % 10, 0.14f, -0.02f, 0.075f, 0.13f, 0.055f, palette.signalOrange)

    // Pawl Stop Indicator at 12 o'clock (flashes crimson if user attempts illegal clockwise turn!)
    val pawlColor = if (g.bezelBlockFlash > 0.1f) Color(0xFFEF4444) else palette.brassAccent
    drawProjectedDisc(pt, 0f, -0.78f, 0.052f, bezelExt + 0.02f, 12, pawlColor)
}

// -----------------------------------------------------------------------------
// FACE 41: KADRAN — Vintage Rotary Telephone Dial with Centrifugal Governor
// -----------------------------------------------------------------------------
private fun DrawScope.drawRotaryDialFace(
    g: MonolithBankGState,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    // Top 4-Digit Dialed Mechanical Strip
    drawProjectedQuad(pt, -0.62f, -0.78f, 0.62f, -0.54f, 0.015f, palette.recessDeep)
    val buf = g.dialedBuffer.padStart(4, '0').takeLast(4)
    for (i in 0..3) {
        val d = buf[i].digitToIntOrNull() ?: 0
        draw3DSevenSegmentDigit(pt, d, -0.36f + i * 0.24f, -0.66f, 0.048f, 0.075f, 0.025f, palette.signalOrange)
    }

    val cu = 0f
    val cv = 0.12f
    val dialR = 0.62f

    // Base plate under transparent finger wheel (number dots visible through finger holes)
    drawProjectedDisc(pt, cu, cv, dialR, 0.02f, 40, palette.recessDeep)

    // Fixed number positions (1..9, 0) arranged around classic telephone arc
    for (i in 1..10) {
        val a = (-0.52f - (i - 1) * 0.42f)
        val nu = cu + cos(a) * 0.44f
        val nv = cv + sin(a) * 0.44f
        drawProjectedDisc(pt, nu, nv, 0.058f, 0.026f, 14, Color(0xFFF3F4F6))
        drawProjectedDisc(pt, nu, nv, 0.022f, 0.03f, 10, palette.recessDeep)
    }

    // Rotating Transparent/Brushed Finger Wheel with 10 Cutout Finger Holes!
    val wheelExt = 0.105f
    drawProjectedDisc(pt, cu, cv, dialR - 0.02f, wheelExt, 40, lerp(palette.bodyMid, palette.brushedMetal, 0.45f + shade * 0.30f).copy(alpha = 0.80f))
    drawProjectedRing(pt, cu, cv, dialR - 0.02f, wheelExt + 0.005f, 40, palette.chamferRim.copy(alpha = 0.65f), 2.2f)

    for (i in 1..10) {
        val a = (-0.52f - (i - 1) * 0.42f) + g.rotaryAngle
        val hu = cu + cos(a) * 0.44f
        val hv = cv + sin(a) * 0.44f
        val isPicked = g.rotaryDragging && g.rotarySelectedDigit == i
        drawProjectedDisc(pt, hu, hv, 0.088f, wheelExt + 0.004f, 16, palette.recessDeep.copy(alpha = 0.85f))
        drawProjectedRing(
            pt, hu, hv, 0.090f, wheelExt + 0.008f, 16,
            if (isPicked) palette.signalOrange else palette.chamferRim.copy(alpha = 0.55f),
            if (isPicked) 2.6f else 1.4f
        )
    }

    // Center Cream/Braun Number Card Hub
    drawProjectedDisc(pt, cu, cv, 0.24f, wheelExt + 0.015f, 24, palette.bodyLight)
    drawProjectedRing(pt, cu, cv, 0.24f, wheelExt + 0.02f, 24, palette.brassAccent, 2.5f)
    drawProjectedDisc(pt, cu, cv, 0.06f, wheelExt + 0.025f, 14, palette.signalOrange)

    // Iconic Chrome Curved Finger Stop at 4 o'clock (+0.36 rad)!
    val stopAng = 0.36f
    drawLine(
        color = palette.brushedMetal,
        start = pt(cu + cos(stopAng) * 0.65f, cv + sin(stopAng) * 0.65f, 0.05f),
        end = pt(cu + cos(stopAng) * 0.34f, cv + sin(stopAng) * 0.34f, wheelExt + 0.055f),
        strokeWidth = 8.0f,
        cap = StrokeCap.Round
    )
    drawProjectedDisc(pt, cu + cos(stopAng) * 0.34f, cv + sin(stopAng) * 0.34f, 0.052f, wheelExt + 0.06f, 14, palette.signalOrange)
}

// -----------------------------------------------------------------------------
// FACE 42: YAYLAR — 3-Architecture Spring Bench (Helical + Belleville + Spiral)
// -----------------------------------------------------------------------------
private fun DrawScope.drawSpringBenchFace(
    g: MonolithBankGState,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    // 3 Separate Machined Test Bays side-by-side!
    drawProjectedQuad(pt, -0.76f, -0.76f, -0.27f, 0.76f, 0.008f, palette.recessDeep)
    drawProjectedQuad(pt, -0.23f, -0.76f, 0.23f, 0.76f, 0.008f, palette.recessDeep)
    drawProjectedQuad(pt, 0.27f, -0.76f, 0.76f, 0.76f, 0.008f, palette.recessDeep)

    // ---- BAY 1 (LEFT): Helical Compression / Extension Coil Spring (u = -0.515) ----
    val coilU = -0.515f
    val bobV = g.coilDisp * 0.42f
    // Top coil (v = -0.66 -> bobV)
    draw3DHelicalSpring(
        pt = pt,
        cu = coilU,
        vStart = -0.66f,
        vEnd = bobV - 0.08f,
        halfWidth = 0.13f,
        coils = 6,
        extrude = 0.065f,
        color = palette.brushedMetal,
        strokeWidth = 3.2f
    )
    // Bottom coil (bobV -> v = +0.66)
    draw3DHelicalSpring(
        pt = pt,
        cu = coilU,
        vStart = bobV + 0.08f,
        vEnd = 0.66f,
        halfWidth = 0.13f,
        coils = 6,
        extrude = 0.065f,
        color = palette.brassAccent,
        strokeWidth = 3.2f
    )
    // Heavy Orange/Brass Mass Collar in Center
    drawProjectedQuad(pt, coilU - 0.18f, bobV - 0.08f, coilU + 0.18f, bobV + 0.08f, 0.145f, palette.signalOrange)
    drawProjectedDisc(pt, coilU, bobV, 0.045f, 0.155f, 12, Color.White)

    // ---- BAY 2 (CENTER): Belleville Snap-Through Arch Leaf Spring (u = 0) ----
    // Two rigid steel anchor clamps at top/bottom with a curved spring-steel arch that snaps left/right!
    drawProjectedQuad(pt, -0.14f, -0.66f, 0.14f, -0.52f, 0.08f, palette.slateKey)
    drawProjectedQuad(pt, -0.14f, 0.52f, 0.14f, 0.66f, 0.08f, palette.slateKey)

    val bowU = g.leafAnim * 0.18f
    val archPath = Path()
    for (s in 0..16) {
        val t = s / 16f
        val v = -0.54f + t * 1.08f
        val curve = sin(t * PI.toFloat())
        val p = pt(bowU * curve, v, 0.095f + curve * 0.045f)
        if (s == 0) archPath.moveTo(p.x, p.y) else archPath.lineTo(p.x, p.y)
    }
    drawPath(
        path = archPath,
        color = if (g.leafInverted) palette.signalOrange else palette.braunYellow,
        style = Stroke(width = 7.5f, cap = StrokeCap.Round)
    )
    // Center thumb dimple on leaf spring
    drawProjectedDisc(pt, bowU, 0f, 0.085f, 0.145f, 16, lerp(palette.brushedMetal, Color.White, shade * 0.25f))
    drawProjectedDisc(pt, bowU, 0f, 0.038f, 0.155f, 12, palette.recessDeep)

    // ---- BAY 3 (RIGHT): Archimedes Clockwork Spiral Torsion Spring (u = 0.515) ----
    val spU = 0.515f
    val spV = 0f
    drawProjectedDisc(pt, spU, spV, 0.22f, 0.02f, 24, palette.recessMid)
    val spiralPath = Path()
    val turns = 2.6f + g.spiralWind * 1.4f
    val steps = 48
    for (i in 0..steps) {
        val t = i.toFloat() / steps
        val a = t * turns * 2f * PI.toFloat() + g.spiralWind * 6.28f
        val r = 0.035f + t * (0.19f - g.spiralWind * 0.045f)
        val p = pt(spU + cos(a) * r, spV + sin(a) * r, 0.085f)
        if (i == 0) spiralPath.moveTo(p.x, p.y) else spiralPath.lineTo(p.x, p.y)
    }
    drawPath(
        path = spiralPath,
        color = lerp(palette.brassAccent, palette.signalOrange, g.spiralWind),
        style = Stroke(width = 3.2f, cap = StrokeCap.Round)
    )
    // Winding Crown Arbor
    drawProjectedDisc(pt, spU, spV, 0.068f, 0.135f, 16, palette.brushedMetal)
    // Bottom vertical wind tension bar
    drawProjectedQuad(pt, 0.34f, 0.42f, 0.69f, 0.58f, 0.03f, palette.recessMid)
    drawProjectedQuad(pt, 0.36f, 0.44f, 0.36f + g.spiralWind * 0.31f, 0.56f, 0.045f, palette.signalOrange)
}
