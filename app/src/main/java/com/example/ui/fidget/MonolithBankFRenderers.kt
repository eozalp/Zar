package com.example.ui.fidget

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * 3D Projected Face Renderers for Bank F ("M-06 KOKPİT" — Aviation, Levers, Guarded Switches & EDC Sliders):
 *  - Face 31 (VOLAN):  SİGORTA   — 3x Guarded Aviation Missile Toggle Switches + Spring-Loaded Launch Plunger
 *  - Face 32 (SALTER): GAZ KOLU  — Twin-Engine Jet Throttle Quadrant (IDLE/CLIMB/CRUISE/MIL/AB) + SYNC Latch
 *  - Face 33 (KLIK):   SÜRGÜ     — Titanium Bolt-Action J-Slot Mechanism with Visible Helical Coil Spring
 *  - Face 34 (BULUB):  KİLİT     — Heavy Twin Steel Deadbolts + Central 90° Vault Cam Throw
 *  - Face 35 (CARK):   ZİPPO     — Cam-and-Flat-Spring Hinged Lighter Lid + Knurled Flint Wheel + Tilt Flame
 *  - Face 36 (SARKAC): SLİDER    — 6-Magnet Titanium EDC Haptic Slider Block (2×3 Neodymium Track)
 */
internal fun DrawScope.drawBankFFace(
    engine: MonolithPhysicsEngine,
    face: MonolithFace,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    when (face) {
        MonolithFace.VOLAN -> drawGuardedSwitchesFace(engine.bankF, pt, shade, palette)
        MonolithFace.SALTER -> drawJetThrottleFace(engine.bankF, pt, shade, palette)
        MonolithFace.KLIK -> drawBoltActionFace(engine.bankF, pt, shade, palette)
        MonolithFace.BULUB -> drawDeadboltVaultFace(engine.bankF, pt, shade, palette)
        MonolithFace.CARK -> drawZippoLighterFace(engine, pt, shade, palette)
        MonolithFace.SARKAC -> drawEdcSliderFace(engine.bankF, pt, shade, palette)
    }
}

// -----------------------------------------------------------------------------
// FACE 31: SİGORTA — 3x Guarded Aviation Missile Toggle Switches + Launch Button
// -----------------------------------------------------------------------------
private fun DrawScope.drawGuardedSwitchesFace(
    f: MonolithBankFState,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    // Dark aviation instrument panel backing
    drawProjectedQuad(pt, -0.76f, -0.74f, 0.76f, 0.22f, 0.008f, palette.recessDeep)
    drawProjectedQuadStroke(pt, -0.76f, -0.74f, 0.76f, 0.22f, 0.02f, palette.chamferRim.copy(alpha = 0.28f), 1.6f)

    val cols = floatArrayOf(-0.48f, 0f, 0.48f)
    val guardCrimson = Color(0xFFD92D20)
    val guardBright = lerp(guardCrimson, Color.White, shade * 0.20f)

    for (i in 0..2) {
        val cx = cols[i]
        val gAnim = f.guardAnim[i]    // 0 = closed over bat, 1 = flipped up
        val aAnim = f.armedAnim[i]    // 0 = safe/down, 1 = armed/up
        val isArmed = f.armedToggle[i]

        // Top arming status LED
        val ledPos = pt(cx, -0.64f, 0.03f)
        if (isArmed) {
            drawCircle(color = palette.signalOrange.copy(alpha = 0.35f), radius = 10f, center = ledPos)
            drawCircle(color = palette.signalOrange, radius = 5.0f, center = ledPos)
        } else if (f.guardOpen[i]) {
            drawCircle(color = palette.braunYellow, radius = 4.6f, center = ledPos)
        } else {
            drawCircle(color = palette.recessMid, radius = 4.4f, center = ledPos)
        }

        // Hexagonal threaded chrome mounting bushing
        drawProjectedDisc(pt, cx, -0.18f, 0.135f, 0.025f, 6, palette.brushedMetal)
        drawProjectedDisc(pt, cx, -0.18f, 0.075f, 0.032f, 16, palette.recessDeep)

        // Chrome toggle bat lever (tilts up when ARMED)
        val batTipV = -0.02f - aAnim * 0.32f
        val batExtrude = 0.155f
        drawLine(
            color = Color.Black.copy(alpha = 0.45f),
            start = pt(cx + 0.02f, -0.18f, 0.035f),
            end = pt(cx + 0.03f, batTipV + 0.02f, 0.045f),
            strokeWidth = 7.0f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = palette.brushedMetal,
            start = pt(cx, -0.18f, 0.045f),
            end = pt(cx, batTipV, batExtrude),
            strokeWidth = 6.2f,
            cap = StrokeCap.Round
        )
        drawProjectedDisc(
            pt, cx, batTipV, 0.056f, batExtrude + 0.01f, 16,
            if (isArmed) palette.signalOrange else palette.brushedMetal
        )

        // Spring-loaded Crimson Aviation Safety Guard Cover!
        // Hinges at top (v = -0.54). When closed (gAnim=0), covers v=-0.54..0.12 at extrude 0.18.
        // When open (gAnim=1), flips upward into a vertical hood protruding out to extrude 0.28!
        val hingeV = -0.54f
        val guardBottomV = hingeV + (1f - gAnim * 0.72f) * 0.64f
        val guardBottomExt = 0.175f + gAnim * 0.135f
        val guardTopExt = 0.055f + gAnim * 0.04f

        // Side guard walls + top crimson canopy
        val gLeft = cx - 0.165f
        val gRight = cx + 0.165f
        val p0 = pt(gLeft, hingeV, guardTopExt)
        val p1 = pt(gRight, hingeV, guardTopExt)
        val p2 = pt(gRight, guardBottomV, guardBottomExt)
        val p3 = pt(gLeft, guardBottomV, guardBottomExt)
        val guardPath = Path().apply {
            moveTo(p0.x, p0.y); lineTo(p1.x, p1.y); lineTo(p2.x, p2.y); lineTo(p3.x, p3.y); close()
        }
        drawPath(guardPath, color = guardBright.copy(alpha = if (gAnim > 0.5f) 0.88f else 0.94f))
        drawPath(guardPath, color = Color.White.copy(alpha = 0.34f), style = Stroke(width = 1.6f, join = StrokeJoin.Round))

        // Hazard diagonal stripe across closed guard tip
        val midV = hingeV + (guardBottomV - hingeV) * 0.68f
        val midExt = guardTopExt + (guardBottomExt - guardTopExt) * 0.68f
        drawLine(
            color = palette.braunYellow.copy(alpha = 0.85f),
            start = pt(gLeft + 0.04f, midV, midExt + 0.008f),
            end = pt(gRight - 0.04f, midV, midExt + 0.008f),
            strokeWidth = 2.6f,
            cap = StrokeCap.Round
        )
    }

    // Bottom Heavy Spring-Loaded Launch / Fire Plunger Button (v = 0.56)
    val anyArmed = f.armedCount > 0
    val btnDepth = f.launchDepth
    val btnH = 0.145f * (1f - btnDepth * 0.70f) + 0.025f
    drawProjectedQuad(pt, -0.74f, 0.32f, 0.74f, 0.80f, 0.01f, palette.recessDeep)

    // Armed progress pips left of button
    for (p in 0..2) {
        val py = 0.42f + p * 0.14f
        val pipColor = if (p < f.armedCount) palette.signalOrange else palette.recessMid
        drawProjectedQuad(pt, -0.66f, py - 0.04f, -0.44f, py + 0.04f, 0.025f, pipColor)
    }

    // Launch counter 2-digit display right of button
    val cnt = f.launchCount % 100
    draw3DSevenSegmentDigit(pt, (cnt / 10) % 10, 0.46f, 0.56f, 0.055f, 0.095f, 0.025f, palette.signalOrange)
    draw3DSevenSegmentDigit(pt, cnt % 10, 0.62f, 0.56f, 0.055f, 0.095f, 0.025f, palette.signalOrange)

    // Central recessed collar + heavy cylindrical launch plunger
    drawProjectedDisc(pt, 0f, 0.56f, 0.23f, 0.02f, 28, palette.recessMid)
    val plungerColor = when {
        f.launchFlash > 0.1f -> Color(0xFFFFE066)
        anyArmed -> palette.signalOrange
        else -> palette.slateKey
    }
    drawProjectedDisc(pt, 0f, 0.56f, 0.195f, 0.03f, 26, lerp(plungerColor, Color.Black, 0.45f))
    drawProjectedDisc(pt, 0f, 0.56f, 0.19f, btnH, 26, lerp(plungerColor, Color.White, shade * 0.18f))
    drawProjectedRing(
        pt, 0f, 0.56f, 0.145f, btnH + 0.008f, 24,
        if (anyArmed) Color.White.copy(alpha = 0.85f) else palette.inkSubtle.copy(alpha = 0.4f),
        2.4f
    )
}

// -----------------------------------------------------------------------------
// FACE 32: GAZ KOLU — Twin-Engine Jet Throttle Quadrant & Afterburner Gate
// -----------------------------------------------------------------------------
private fun DrawScope.drawJetThrottleFace(
    f: MonolithBankFState,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    // Deep recessed throttle quadrant housing
    drawProjectedQuad(pt, -0.76f, -0.76f, 0.76f, 0.76f, 0.006f, palette.recessDeep)
    drawProjectedQuadStroke(pt, -0.76f, -0.76f, 0.76f, 0.76f, 0.02f, palette.chamferRim.copy(alpha = 0.30f), 1.6f)

    // 5 Horizontal Detent Gate Marks (IDLE, CLIMB, CRUISE, MIL, AB)
    val detents = floatArrayOf(0f, 0.25f, 0.50f, 0.75f, 0.94f)
    for (i in detents.indices) {
        val vPos = 0.58f - detents[i] * 1.18f
        val isAB = i == 4
        drawLine(
            color = if (isAB) palette.signalOrange else palette.inkSubtle.copy(alpha = 0.55f),
            start = pt(-0.68f, vPos, 0.02f),
            end = pt(0.68f, vPos, 0.02f),
            strokeWidth = if (isAB) 3.2f else 1.5f
        )
        // Side machined gate teeth
        drawProjectedQuad(
            pt, -0.72f, vPos - 0.02f, -0.62f, vPos + 0.02f, 0.03f,
            if (isAB) palette.signalOrange else palette.brushedMetal.copy(alpha = 0.75f)
        )
        drawProjectedQuad(
            pt, 0.62f, vPos - 0.02f, 0.72f, vPos + 0.02f, 0.03f,
            if (isAB) palette.signalOrange else palette.brushedMetal.copy(alpha = 0.75f)
        )
    }

    // Twin Engine Tracks (Left u = -0.28, Right u = +0.28)
    val trackCols = floatArrayOf(-0.28f, 0.28f)
    val values = floatArrayOf(f.throttleL, f.throttleR)

    for (idx in 0..1) {
        val cu = trackCols[idx]
        val vVal = values[idx]
        val handleV = 0.58f - vVal * 1.18f
        val inAB = vVal >= 0.88f

        // Recessed guide track groove
        drawProjectedQuad(pt, cu - 0.055f, -0.64f, cu + 0.055f, 0.64f, 0.004f, Color.Black)

        // Glowing thrust plasma bar from bottom to current handle position
        val thrustColor = when {
            inAB -> palette.signalOrange
            vVal > 0.60f -> palette.braunYellow
            else -> palette.ledOn
        }
        drawProjectedQuad(pt, cu - 0.035f, handleV, cu + 0.035f, 0.62f, 0.015f, thrustColor.copy(alpha = 0.85f))

        // Articulated steel throttle arm connecting track to elevated ergonomic T-handle
        drawLine(
            color = palette.brushedMetal,
            start = pt(cu, handleV, 0.02f),
            end = pt(cu, handleV, 0.16f),
            strokeWidth = 6.5f,
            cap = StrokeCap.Round
        )

        // 3D Extruded Ergonomic Jet T-Handle Grip
        val gripColor = if (inAB) lerp(palette.signalOrange, Color.White, shade * 0.2f) else palette.slateKey
        drawProjectedQuad(pt, cu - 0.22f, handleV - 0.095f, cu + 0.22f, handleV + 0.095f, 0.04f, palette.recessMid)
        drawProjectedQuad(pt, cu - 0.21f, handleV - 0.088f, cu + 0.21f, handleV + 0.088f, 0.175f, gripColor)
        drawProjectedQuadStroke(pt, cu - 0.21f, handleV - 0.088f, cu + 0.21f, handleV + 0.088f, 0.178f, palette.chamferRim.copy(alpha = 0.45f), 1.5f)
        // Machined grip ridges
        for (r in -1..1) {
            val rv = handleV + r * 0.036f
            drawLine(
                color = palette.brushedMetal.copy(alpha = 0.6f),
                start = pt(cu - 0.15f, rv, 0.184f),
                end = pt(cu + 0.15f, rv, 0.184f),
                strokeWidth = 2.0f,
                cap = StrokeCap.Round
            )
        }
    }

    // Center SYNC Cross-Lock Pin (when linked, brass bar bridges Left & Right handles!)
    if (f.throttleLinked) {
        val avgV = 0.58f - ((f.throttleL + f.throttleR) * 0.5f) * 1.18f
        drawLine(
            color = palette.brassAccent,
            start = pt(-0.16f, avgV, 0.18f),
            end = pt(0.16f, avgV, 0.18f),
            strokeWidth = 6.5f,
            cap = StrokeCap.Round
        )
    }

    // Bottom SYNC Toggle Pill (v = 0.69)
    val syncBg = if (f.throttleLinked) palette.brassAccent else palette.recessMid
    drawProjectedQuad(pt, -0.22f, 0.62f, 0.22f, 0.76f, 0.06f, syncBg)
    drawProjectedDisc(pt, 0f, 0.69f, 0.038f, 0.07f, 14, if (f.throttleLinked) palette.recessDeep else palette.inkSubtle)
}

// -----------------------------------------------------------------------------
// FACE 33: SÜRGÜ — Titanium Bolt-Action J-Slot Mechanism + Exposed Coil Spring
// -----------------------------------------------------------------------------
private fun DrawScope.drawBoltActionFace(
    f: MonolithBankFState,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    // Machined Titanium Barrel Housing
    drawProjectedQuad(pt, -0.58f, -0.76f, 0.58f, 0.76f, 0.025f, lerp(palette.bodyDark, palette.brushedMetal, 0.42f + shade * 0.30f))
    drawProjectedQuadStroke(pt, -0.58f, -0.76f, 0.58f, 0.76f, 0.03f, palette.chamferRim.copy(alpha = 0.50f), 1.8f)

    // Left Telemetry Cycle Counter (2 digits)
    val cycles = f.boltCycleCount % 100
    drawProjectedQuad(pt, -0.52f, -0.66f, -0.22f, -0.34f, 0.028f, palette.recessDeep)
    draw3DSevenSegmentDigit(pt, (cycles / 10) % 10, -0.43f, -0.50f, 0.042f, 0.085f, 0.036f, palette.signalOrange)
    draw3DSevenSegmentDigit(pt, cycles % 10, -0.30f, -0.50f, 0.042f, 0.085f, 0.036f, palette.signalOrange)

    // Recessed J-Slot Channel (vertical shaft at u = -0.04, horizontal lock notch at v = 0.35 -> u = +0.36)
    drawProjectedQuad(pt, -0.14f, -0.54f, 0.06f, 0.48f, 0.005f, palette.recessDeep)
    drawProjectedQuad(pt, -0.06f, 0.24f, 0.44f, 0.46f, 0.005f, palette.recessDeep)
    // Lock pocket indicator ring
    drawProjectedRing(
        pt, 0.34f, 0.35f, 0.095f, 0.032f, 18,
        if (f.boltLocked) palette.signalOrange else palette.inkSubtle.copy(alpha = 0.45f),
        2.4f
    )

    // Visible Helical Compression Coil Spring below the bolt carrier (compresses from bottom v=0.66 up to bolt!)
    val boltV = -0.46f + f.boltPull * 0.84f
    val boltU = -0.04f + f.boltSide * 0.38f
    draw3DHelicalSpring(
        pt = pt,
        cu = -0.04f,
        vStart = boltV + 0.10f,
        vEnd = 0.68f,
        halfWidth = 0.088f,
        coils = 8,
        extrude = 0.055f,
        color = lerp(palette.brassAccent, palette.signalOrange, f.boltPull * 0.65f),
        strokeWidth = 3.6f
    )

    // Internal steel bolt carrier rod
    drawProjectedQuad(pt, -0.10f, -0.50f, 0.02f, boltV, 0.05f, palette.slateKey)

    // Heavy Knurled Titanium Bolt Thumb Stud (extruded cylindrical knob!)
    val studColor = if (f.boltLocked) palette.signalOrange else palette.brushedMetal
    drawProjectedDisc(pt, boltU + 0.02f, boltV + 0.02f, 0.145f, 0.03f, 22, Color.Black.copy(alpha = 0.45f))
    drawProjectedDisc(pt, boltU, boltV, 0.142f, 0.075f, 22, lerp(studColor, Color.Black, 0.35f))
    drawProjectedDisc(pt, boltU, boltV, 0.132f, 0.185f, 22, lerp(studColor, Color.White, shade * 0.22f))
    drawProjectedRing(pt, boltU, boltV, 0.085f, 0.192f, 18, palette.recessDeep.copy(alpha = 0.55f), 2.2f)
    drawProjectedDisc(pt, boltU, boltV, 0.038f, 0.198f, 14, palette.brassAccent)
}

// -----------------------------------------------------------------------------
// FACE 34: KİLİT — Heavy Twin Steel Deadbolts & Central 90° Vault Cam Throw
// -----------------------------------------------------------------------------
private fun DrawScope.drawDeadboltVaultFace(
    f: MonolithBankFState,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    // Vault steel door backing plate
    drawProjectedQuad(pt, -0.76f, -0.76f, 0.76f, 0.76f, 0.008f, palette.recessDeep)
    drawProjectedQuadStroke(pt, -0.76f, -0.76f, 0.76f, 0.76f, 0.02f, palette.chamferRim.copy(alpha = 0.30f), 1.8f)

    // Top Deadbolt (v = -0.46)
    drawSingleDeadbolt(pt, vCenter = -0.46f, extension = f.boltTop, shade = shade, palette = palette)
    // Bottom Deadbolt (v = +0.46)
    drawSingleDeadbolt(pt, vCenter = 0.46f, extension = f.boltBottom, shade = shade, palette = palette)

    // Central Master Vault Cam Wheel (u = 0, v = 0)
    val bothLocked = f.boltTop > 0.75f && f.boltBottom > 0.75f
    drawProjectedDisc(pt, 0f, 0f, 0.26f, 0.02f, 28, palette.recessMid)
    drawProjectedRing(
        pt, 0f, 0f, 0.24f, 0.03f, 28,
        if (bothLocked) palette.signalOrange else palette.brassAccent.copy(alpha = 0.65f),
        2.8f
    )

    // Connecting steel linkage rods from center cam to both deadbolts
    val camA = f.camAngle
    drawLine(
        color = palette.brassAccent,
        start = pt(cos(camA) * 0.14f, sin(camA) * 0.14f, 0.07f),
        end = pt(-0.35f + f.boltTop * 0.55f, -0.46f, 0.07f),
        strokeWidth = 3.6f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = palette.brassAccent,
        start = pt(-cos(camA) * 0.14f, -sin(camA) * 0.14f, 0.07f),
        end = pt(-0.35f + f.boltBottom * 0.55f, 0.46f, 0.07f),
        strokeWidth = 3.6f,
        cap = StrokeCap.Round
    )

    // Extruded Vault Cam T-Handle
    drawProjectedDisc(pt, 0f, 0f, 0.19f, 0.11f, 24, palette.slateKey)
    val bx = cos(camA) * 0.17f
    val by = sin(camA) * 0.17f
    drawLine(
        color = palette.brushedMetal,
        start = pt(-bx, -by, 0.165f),
        end = pt(bx, by, 0.165f),
        strokeWidth = 9.5f,
        cap = StrokeCap.Round
    )
    drawProjectedDisc(pt, 0f, 0f, 0.065f, 0.18f, 16, if (bothLocked) palette.signalOrange else palette.brassAccent)
}

private fun DrawScope.drawSingleDeadbolt(
    pt: ProjectFn,
    vCenter: Float,
    extension: Float,
    shade: Float,
    palette: BraunMonolithPalette
) {
    // Deep bolt channel + right strike receiver pocket
    drawProjectedQuad(pt, -0.68f, vCenter - 0.14f, 0.68f, vCenter + 0.14f, 0.01f, Color.Black.copy(alpha = 0.72f))
    val isLocked = extension > 0.80f
    // Strike receiver frame on right side
    drawProjectedQuad(
        pt, 0.44f, vCenter - 0.16f, 0.70f, vCenter + 0.16f, 0.045f,
        if (isLocked) palette.signalOrange.copy(alpha = 0.85f) else palette.recessMid
    )

    // Sliding Heavy Steel Cylindrical Bolt Bar
    val boltLeft = -0.62f + extension * 0.46f
    val boltRight = boltLeft + 0.78f
    val steelColor = lerp(palette.bodyDark, palette.brushedMetal, 0.50f + shade * 0.40f)
    drawProjectedQuad(pt, boltLeft, vCenter - 0.11f, boltRight, vCenter + 0.11f, 0.095f, steelColor)
    drawProjectedQuadStroke(pt, boltLeft, vCenter - 0.11f, boltRight, vCenter + 0.11f, 0.10f, Color.White.copy(alpha = 0.35f), 1.5f)

    // Raised knurled thumb-throw tab on left half of bolt
    val tabU = boltLeft + 0.24f
    drawProjectedQuad(pt, tabU - 0.10f, vCenter - 0.12f, tabU + 0.10f, vCenter + 0.12f, 0.165f, palette.brassAccent)
    for (g in -1..1) {
        val gu = tabU + g * 0.045f
        drawLine(
            color = palette.recessDeep.copy(alpha = 0.70f),
            start = pt(gu, vCenter - 0.08f, 0.172f),
            end = pt(gu, vCenter + 0.08f, 0.172f),
            strokeWidth = 2.0f
        )
    }
}

// -----------------------------------------------------------------------------
// FACE 35: ZİPPO — Cam-Spring Hinged Lid, Flint Spark Wheel & Tilt-Reactive Flame
// -----------------------------------------------------------------------------
private fun DrawScope.drawZippoLighterFace(
    engine: MonolithPhysicsEngine,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    val f = engine.bankF
    val brassBody = lerp(palette.brassAccent, Color.White, shade * 0.26f)
    val brassDark = lerp(palette.brassAccent, Color.Black, 0.38f)

    // Recessed matte cavity behind lighter
    drawProjectedQuad(pt, -0.74f, -0.76f, 0.74f, 0.76f, 0.005f, palette.recessDeep)

    // Lower Brushed Brass Lighter Case (v = -0.02 .. +0.72)
    drawProjectedQuad(pt, -0.46f, -0.02f, 0.46f, 0.72f, 0.11f, brassBody)
    drawProjectedQuadStroke(pt, -0.46f, -0.02f, 0.46f, 0.72f, 0.115f, Color.White.copy(alpha = 0.42f), 1.8f)
    // Signature horizontal Braun/Zippo engraving bands
    drawLine(color = brassDark.copy(alpha = 0.65f), start = pt(-0.40f, 0.52f, 0.118f), end = pt(0.40f, 0.52f, 0.118f), strokeWidth = 2.4f)
    drawLine(color = brassDark.copy(alpha = 0.45f), start = pt(-0.40f, 0.59f, 0.118f), end = pt(0.40f, 0.59f, 0.118f), strokeWidth = 1.6f)

    // Exposed Windproof Steel Chimney & Knurled Flint Wheel (revealed when lid opens!)
    if (f.zippoLidAnim > 0.08f) {
        // Perforated steel chimney (-0.28..0.06, -0.44..-0.02)
        drawProjectedQuad(pt, -0.26f, -0.42f, 0.06f, -0.02f, 0.075f, palette.brushedMetal)
        // 6 ventilation holes in chimney
        for (row in 0..1) {
            for (col in 0..2) {
                drawProjectedDisc(
                    pt, -0.19f + col * 0.09f, -0.32f + row * 0.14f, 0.028f, 0.082f, 10, palette.recessDeep
                )
            }
        }
        // Cam-action steel hinge tab on left
        drawProjectedQuad(pt, -0.46f, -0.14f, -0.32f, 0.02f, 0.09f, palette.slateKey)

        // Knurled Spark Flint Wheel on right (u = 0.24, v = -0.20)
        drawProjectedDisc(pt, 0.24f, -0.20f, 0.15f, 0.095f, 20, palette.slateKey)
        for (t in 0 until 12) {
            val a = f.flintAngle + (t * 2.0 * PI / 12.0).toFloat()
            drawLine(
                color = palette.brushedMetal,
                start = pt(0.24f + cos(a) * 0.07f, -0.20f + sin(a) * 0.07f, 0.105f),
                end = pt(0.24f + cos(a) * 0.15f, -0.20f + sin(a) * 0.15f, 0.105f),
                strokeWidth = 2.0f
            )
        }
        drawProjectedDisc(pt, 0.24f, -0.20f, 0.045f, 0.11f, 12, palette.brassAccent)

        // Flint Spark Burst!
        if (f.sparkFlash > 0.04f) {
            for (s in 0..5) {
                val sa = -2.2f + s * 0.42f
                val len = 0.14f + f.sparkFlash * 0.22f
                drawLine(
                    color = Color(0xFFFFF3B0).copy(alpha = f.sparkFlash),
                    start = pt(0.14f, -0.28f, 0.12f),
                    end = pt(0.14f + cos(sa) * len, -0.28f + sin(sa) * len, 0.15f),
                    strokeWidth = 2.8f,
                    cap = StrokeCap.Round
                )
            }
        }

        // Live Tilt-Reactive Zippo Flame!
        if (f.flameLit) {
            val leanU = (engine.sensor.gravityX / 9.8f).coerceIn(-0.6f, 0.6f) * 0.26f +
                sin(f.flamePhase) * 0.045f
            val flickerH = 0.34f + cos(f.flamePhase * 1.7f) * 0.045f
            val baseU = -0.10f
            val baseV = -0.42f
            val tipU = baseU + leanU
            val tipV = baseV - flickerH

            // Outer amber glow halo
            val glowCenter = pt(baseU + leanU * 0.5f, baseV - flickerH * 0.5f, 0.12f)
            drawCircle(color = palette.signalOrange.copy(alpha = 0.28f), radius = 42f, center = glowCenter)

            // Outer orange flame teardrop
            val outerFlame = Path().apply {
                val bL = pt(baseU - 0.10f, baseV, 0.10f)
                val bR = pt(baseU + 0.10f, baseV, 0.10f)
                val mL = pt(baseU - 0.13f + leanU * 0.4f, baseV - flickerH * 0.45f, 0.12f)
                val mR = pt(baseU + 0.13f + leanU * 0.4f, baseV - flickerH * 0.45f, 0.12f)
                val tip = pt(tipU, tipV, 0.135f)
                moveTo(bL.x, bL.y); lineTo(mL.x, mL.y); lineTo(tip.x, tip.y); lineTo(mR.x, mR.y); lineTo(bR.x, bR.y); close()
            }
            drawPath(outerFlame, color = palette.signalOrange)

            // Bright golden-white inner flame core
            val innerFlame = Path().apply {
                val bL = pt(baseU - 0.055f, baseV - 0.02f, 0.11f)
                val bR = pt(baseU + 0.055f, baseV - 0.02f, 0.11f)
                val tip = pt(baseU + leanU * 0.65f, baseV - flickerH * 0.68f, 0.142f)
                moveTo(bL.x, bL.y); lineTo(tip.x, tip.y); lineTo(bR.x, bR.y); close()
            }
            drawPath(innerFlame, color = Color(0xFFFFF7C2))
        }
    }

    // Articulated Hinged Brass Lid (pivots around left hinge at u = -0.46, v = -0.02 by up to 118°)
    val openRad = f.zippoLidAnim * 2.06f
    val hingeU = -0.46f
    val hingeV = -0.02f
    fun rotLid(lu: Float, lv: Float): Pair<Float, Float> {
        val du = lu - hingeU
        val dv = lv - hingeV
        val ca = cos(-openRad)
        val sa = sin(-openRad)
        return (hingeU + du * ca - dv * sa) to (hingeV + du * sa + dv * ca)
    }
    val c0 = rotLid(-0.46f, -0.52f)
    val c1 = rotLid(0.46f, -0.52f)
    val c2 = rotLid(0.46f, -0.03f)
    val c3 = rotLid(-0.46f, -0.03f)
    val lidExt = 0.115f + f.zippoLidAnim * 0.04f
    val lidPath = Path().apply {
        val p0 = pt(c0.first, c0.second, lidExt)
        val p1 = pt(c1.first, c1.second, lidExt)
        val p2 = pt(c2.first, c2.second, lidExt)
        val p3 = pt(c3.first, c3.second, lidExt)
        moveTo(p0.x, p0.y); lineTo(p1.x, p1.y); lineTo(p2.x, p2.y); lineTo(p3.x, p3.y); close()
    }
    drawPath(lidPath, color = lerp(brassBody, brassDark, f.zippoLidAnim * 0.25f))
    drawPath(lidPath, color = Color.White.copy(alpha = 0.45f), style = Stroke(width = 1.8f, join = StrokeJoin.Round))

    // Machined 5-barrel steel hinge knuckle on left edge
    drawProjectedQuad(pt, -0.51f, -0.09f, -0.42f, 0.05f, 0.135f, palette.brushedMetal)
}

// -----------------------------------------------------------------------------
// FACE 36: SLİDER — 6-Magnet Titanium EDC Haptic Slider Block
// -----------------------------------------------------------------------------
private fun DrawScope.drawEdcSliderFace(
    f: MonolithBankFState,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    // Machined Base Plate with 3x3 Recessed Neodymium Magnet Wells
    drawProjectedQuad(pt, -0.74f, -0.74f, 0.74f, 0.74f, 0.008f, palette.recessDeep)
    drawProjectedQuadStroke(pt, -0.74f, -0.74f, 0.74f, 0.74f, 0.02f, palette.chamferRim.copy(alpha = 0.30f), 1.6f)

    // 3x3 Neodymium Magnet Grid (-0.28, 0, +0.28)
    for (r in -1..1) {
        for (c in -1..1) {
            val mu = c * 0.28f
            val mv = r * 0.28f
            val active = (c == f.sliderCol && r == f.sliderRow)
            drawProjectedDisc(pt, mu, mv, 0.075f, 0.015f, 16, palette.recessMid)
            drawProjectedRing(
                pt, mu, mv, 0.078f, 0.022f, 16,
                if (active) palette.signalOrange else palette.brushedMetal.copy(alpha = 0.45f),
                if (active) 2.8f else 1.5f
            )
            // Magnet polarity core dot
            drawProjectedDisc(pt, mu, mv, 0.032f, 0.024f, 10, if (active) palette.signalOrange else palette.brassAccent)
        }
    }

    // Floating Top Titanium Haptic Slider Block (tracks sliderU, sliderV with crisp chamfer + grip grooves!)
    val su = f.sliderU
    val sv = f.sliderV
    val halfW = 0.31f
    val halfH = 0.31f
    val blockExt = if (f.sliderDragging) 0.165f else 0.135f

    // Cast drop shadow onto magnet track
    drawProjectedQuad(pt, su - halfW + 0.04f, sv - halfH + 0.04f, su + halfW + 0.04f, sv + halfH + 0.04f, 0.03f, Color.Black.copy(alpha = 0.55f))
    // Lower skirt
    drawProjectedQuad(pt, su - halfW, sv - halfH, su + halfW, sv + halfH, 0.055f, palette.slateKey)
    // Machined brushed titanium top face
    val blockColor = lerp(palette.bodyMid, palette.brushedMetal, 0.52f + shade * 0.35f)
    drawProjectedQuad(pt, su - halfW, sv - halfH, su + halfW, sv + halfH, blockExt, blockColor)
    drawProjectedQuadStroke(pt, su - halfW, sv - halfH, su + halfW, sv + halfH, blockExt + 0.004f, Color.White.copy(alpha = 0.55f), 2.0f)

    // 5 Precision CNC Traction Grooves milled across top block
    for (g in -2..2) {
        val gv = sv + g * 0.088f
        drawLine(
            color = palette.recessDeep.copy(alpha = 0.55f),
            start = pt(su - halfW + 0.07f, gv, blockExt + 0.008f),
            end = pt(su + halfW - 0.07f, gv, blockExt + 0.008f),
            strokeWidth = 3.0f,
            cap = StrokeCap.Round
        )
    }

    // Signature Braun Orange Corner Index Jewel on block
    drawProjectedDisc(pt, su + halfW - 0.08f, sv - halfH + 0.08f, 0.036f, blockExt + 0.012f, 14, palette.signalOrange)
}

/**
 * Shared 3D projected helical coil spring drawer used by Bolt-Action, Pinball, Keyboard Switches & Spring Bench.
 */
internal fun DrawScope.draw3DHelicalSpring(
    pt: ProjectFn,
    cu: Float,
    vStart: Float,
    vEnd: Float,
    halfWidth: Float,
    coils: Int,
    extrude: Float,
    color: Color,
    strokeWidth: Float = 3.2f
) {
    val len = vEnd - vStart
    if (abs(len) < 0.01f) return
    val steps = coils * 2
    val path = Path()
    val pStart = pt(cu, vStart, extrude)
    path.moveTo(pStart.x, pStart.y)
    for (i in 1 until steps) {
        val t = i.toFloat() / steps
        val side = if (i % 2 == 1) 1f else -1f
        val p = pt(cu + side * halfWidth, vStart + len * t, extrude + (if (side > 0f) 0.012f else -0.008f))
        path.lineTo(p.x, p.y)
    }
    val pEnd = pt(cu, vEnd, extrude)
    path.lineTo(pEnd.x, pEnd.y)
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}
