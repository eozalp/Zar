package com.example.ui.fidget

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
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
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 3D Braun/Leica-grade face renderers for Bank E ("M-05 SENSÖR"):
 *  - Face 25 (VOLAN): TERAZİ   — Machined Brass Precision Bullseye Spirit Level
 *  - Face 26 (SALTER): ROTOR   — Swiss Automatic Watch Winding Rotor & Skeleton Balance
 *  - Face 27 (KLIK): LABİRENT  — Braun Brass Tilt-Labyrinth Chrome Marble Maze
 *  - Face 28 (BULUB): CIVA     — 12-Droplet Liquid Mercury / Ferrofluid Dish
 *  - Face 29 (CARK): KUZEY     — True Geomagnetic Expedition Compass & µT Flux Bar
 *  - Face 30 (SARKAC): SİSMİK  — Live 3-Axis Analog Gyro/G-Force Seismograph Plotter
 */
internal fun DrawScope.drawBankEFace(
    engine: MonolithPhysicsEngine,
    face: MonolithFace,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    when (face) {
        MonolithFace.VOLAN -> drawSpiritLevelFace(engine, pt, shade, palette)
        MonolithFace.SALTER -> drawWatchRotorFace(engine, pt, shade, palette)
        MonolithFace.KLIK -> drawTiltLabyrinthFace(engine, pt, shade, palette)
        MonolithFace.BULUB -> drawLiquidMercuryFace(engine, pt, shade, palette)
        MonolithFace.CARK -> drawRealCompassFace(engine, pt, shade, palette)
        MonolithFace.SARKAC -> drawSeismographFace(engine, pt, shade, palette)
    }
}

// -----------------------------------------------------------------------------
// FACE 25: TERAZİ — Braun Machined Brass Precision Bullseye Spirit Level
// -----------------------------------------------------------------------------
private fun DrawScope.drawSpiritLevelFace(
    engine: MonolithPhysicsEngine,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    val e = engine.bankE

    // 1. Machined brass circular level bezel
    val rimColor = if (e.isDeadLevel) palette.ledOn else lerp(palette.brassAccent, Color.White, shade * 0.25f)
    drawProjectedDisc(pt, 0f, -0.06f, 0.72f, 0.032f, 44, rimColor)
    // Fluorescent chartreuse-emerald spirit fluid glass cavity
    val fluidColor = if (e.isDeadLevel) Color(0xFF1F422D) else Color(0xFF1A2F22)
    drawProjectedDisc(pt, 0f, -0.06f, 0.65f, 0.01f, 44, fluidColor)
    drawProjectedDisc(pt, 0f, -0.06f, 0.56f, 0.014f, 40, Color(0xFF284D35).copy(alpha = 0.72f))

    // Concentric engraved target rings + crosshairs
    drawProjectedRing(pt, 0f, -0.06f, 0.44f, 0.022f, 36, Color(0xFF86EFAC).copy(alpha = 0.28f), 1.4f)
    drawProjectedRing(pt, 0f, -0.06f, 0.25f, 0.022f, 30, Color(0xFF86EFAC).copy(alpha = 0.45f), 1.6f)
    drawProjectedRing(
        pt, 0f, -0.06f, 0.135f, 0.026f, 24,
        if (e.isDeadLevel) palette.ledOn else palette.signalOrange,
        if (e.isDeadLevel) 3.0f else 2.0f
    )
    drawLine(
        color = Color(0xFFA7F3D0).copy(alpha = 0.35f),
        start = pt(-0.62f, -0.06f, 0.022f),
        end = pt(0.62f, -0.06f, 0.022f),
        strokeWidth = 1.4f
    )
    drawLine(
        color = Color(0xFFA7F3D0).copy(alpha = 0.35f),
        start = pt(0f, -0.68f, 0.022f),
        end = pt(0f, 0.56f, 0.022f),
        strokeWidth = 1.4f
    )

    // 2. Buoyant air bubble with realistic bright meniscus & specular glint
    val bu = e.bubbleU * 0.90f
    val bv = -0.06f + e.bubbleV * 0.90f
    val bubbleCenter = pt(bu, bv, 0.048f)
    val bubbleEdge = pt(bu + 0.12f, bv, 0.048f)
    val bubbleR = (bubbleEdge - bubbleCenter).getDistance().coerceAtLeast(10f)

    // Bubble halo + crisp translucent pearl sphere
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFF0FDF4),
                Color(0xFFBBF7D0),
                if (e.isDeadLevel) palette.ledOn else Color(0xFF6EE7B7),
                Color(0xFF14532D).copy(alpha = 0.55f)
            ),
            center = Offset(bubbleCenter.x - bubbleR * 0.28f, bubbleCenter.y - bubbleR * 0.28f),
            radius = bubbleR * 1.25f
        ),
        radius = bubbleR,
        center = bubbleCenter
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.85f),
        radius = bubbleR,
        center = bubbleCenter,
        style = Stroke(width = 1.8f)
    )
    drawCircle(
        color = Color.White,
        radius = bubbleR * 0.22f,
        center = Offset(bubbleCenter.x - bubbleR * 0.30f, bubbleCenter.y - bubbleR * 0.30f)
    )

    // Domed glass reflection arc over spirit cavity
    val glarePath = Path()
    for (i in 0..14) {
        val a = (-PI * 0.82 + i * (PI * 0.45 / 14.0)).toFloat()
        val p = pt(cos(a) * 0.54f, -0.06f + sin(a) * 0.54f, 0.056f)
        if (i == 0) glarePath.moveTo(p.x, p.y) else glarePath.lineTo(p.x, p.y)
    }
    drawPath(glarePath, color = Color.White.copy(alpha = 0.26f), style = Stroke(width = 3.2f, cap = StrokeCap.Round))

    // 3. Bottom recessed readout & TARE button bar
    drawProjectedQuad(pt, -0.72f, 0.64f, 0.72f, 0.84f, 0.01f, palette.recessDeep)
    val degInt = e.levelTiltDeg.roundToInt().coerceIn(0, 99)
    val dCol = if (e.isDeadLevel) palette.ledOn else palette.signalOrange
    draw3DSevenSegmentDigit(pt, (degInt / 10) % 10, -0.44f, 0.74f, 0.048f, 0.068f, 0.025f, dCol)
    draw3DSevenSegmentDigit(pt, degInt % 10, -0.28f, 0.74f, 0.048f, 0.068f, 0.025f, dCol)
    // Degree circle dot
    drawProjectedRing(pt, -0.17f, 0.69f, 0.022f, 0.025f, 12, dCol, 2.0f)

    // Tare indicator pill on right
    val hasTare = abs(e.levelTareX) > 0.05f || abs(e.levelTareY) > 0.05f
    drawProjectedQuad(
        pt, 0.08f, 0.67f, 0.66f, 0.81f, 0.065f,
        if (hasTare) palette.braunYellow else palette.slateKey
    )
    drawProjectedDisc(pt, 0.20f, 0.74f, 0.032f, 0.074f, 12, if (hasTare) palette.recessDeep else palette.signalOrange)
    drawLine(
        color = if (hasTare) palette.recessDeep else Color.White.copy(alpha = 0.9f),
        start = pt(0.30f, 0.74f, 0.074f),
        end = pt(0.58f, 0.74f, 0.074f),
        strokeWidth = 2.6f,
        cap = StrokeCap.Round
    )
}

// -----------------------------------------------------------------------------
// FACE 26: ROTOR — Swiss Automatic Watch Winding Rotor & Skeleton Balance
// -----------------------------------------------------------------------------
private fun DrawScope.drawWatchRotorFace(
    engine: MonolithPhysicsEngine,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    val e = engine.bankE
    val cy = -0.05f

    // 1. Exhibition sapphire caseback well
    drawProjectedDisc(pt, 0f, cy, 0.73f, 0.03f, 44, lerp(palette.bodyDark, palette.brushedMetal, 0.35f + shade * 0.35f))
    drawProjectedDisc(pt, 0f, cy, 0.67f, 0.008f, 44, palette.recessDeep)

    // Skeletonized mainplate bridges & golden gear train underneath rotor
    drawProjectedDisc(pt, -0.24f, cy - 0.16f, 0.21f, 0.018f, 24, palette.brassAccent.copy(alpha = 0.45f))
    drawProjectedDisc(pt, 0.24f, cy + 0.14f, 0.18f, 0.018f, 22, palette.brushedMetal.copy(alpha = 0.28f))
    // Ruby jewel bearings!
    val rubies = arrayOf(-0.24f to (cy - 0.16f), 0.24f to (cy + 0.14f), 0.22f to (cy - 0.22f))
    for ((ru, rv) in rubies) {
        drawProjectedDisc(pt, ru, rv, 0.044f, 0.025f, 14, Color(0xFFE11D48))
        drawProjectedRing(pt, ru, rv, 0.054f, 0.026f, 14, palette.brassAccent, 1.5f)
    }

    // Oscillating Swiss balance wheel at 12 o'clock (visible through skeleton cutout)
    val balU = 0f
    val balV = cy - 0.32f
    val balOsc = sin(e.balancePhase) * 0.65f
    drawProjectedRing(pt, balU, balV, 0.155f, 0.028f, 22, palette.brassAccent, 2.8f)
    for (s in 0 until 3) {
        val a = balOsc + (s * 2.0 * PI / 3.0).toFloat()
        drawLine(
            color = palette.brassAccent,
            start = pt(balU, balV, 0.028f),
            end = pt(balU + cos(a) * 0.15f, balV + sin(a) * 0.15f, 0.028f),
            strokeWidth = 2.0f
        )
    }
    drawProjectedDisc(pt, balU, balV, 0.032f, 0.032f, 12, Color(0xFFE11D48))

    // 2. Heavy Half-Moon Tungsten/Brass Winding Rotor (rotates with real Gyro-Z + Gravity!)
    val rotA = e.rotorAngle
    val arcPath = Path()
    val outerR = 0.62f
    val innerR = 0.16f
    val steps = 22
    // Outer semicircular weighted rim (from rotA - PI/2 to rotA + PI/2)
    for (i in 0..steps) {
        val a = rotA - (PI / 2.0).toFloat() + (PI.toFloat() * i / steps)
        val p = pt(cos(a) * outerR, cy + sin(a) * outerR, 0.095f)
        if (i == 0) arcPath.moveTo(p.x, p.y) else arcPath.lineTo(p.x, p.y)
    }
    for (i in steps downTo 0) {
        val a = rotA - (PI / 2.0).toFloat() + (PI.toFloat() * i / steps)
        val p = pt(cos(a) * innerR, cy + sin(a) * innerR, 0.085f)
        arcPath.lineTo(p.x, p.y)
    }
    arcPath.close()
    drawPath(arcPath, color = lerp(palette.slateKey, palette.brushedMetal, 0.38f + shade * 0.35f))
    drawPath(arcPath, color = palette.chamferRim.copy(alpha = 0.65f), style = Stroke(width = 1.8f))

    // Heavy machined 24k brass outer mass arc on rotor perimeter
    val weightPath = Path()
    for (i in 0..steps) {
        val a = rotA - (PI * 0.44).toFloat() + (PI * 0.88 * i / steps).toFloat()
        val p = pt(cos(a) * (outerR - 0.01f), cy + sin(a) * (outerR - 0.01f), 0.115f)
        if (i == 0) weightPath.moveTo(p.x, p.y) else weightPath.lineTo(p.x, p.y)
    }
    drawPath(weightPath, color = palette.brassAccent, style = Stroke(width = 7.5f, cap = StrokeCap.Round))

    // 3 radial Côtes-de-Genève stripes on rotor body + red/orange index needle
    for (s in -1..1) {
        val sa = rotA + s * 0.48f
        drawLine(
            color = if (s == 0) palette.signalOrange else palette.recessDeep.copy(alpha = 0.55f),
            start = pt(cos(sa) * 0.21f, cy + sin(sa) * 0.21f, 0.105f),
            end = pt(cos(sa) * 0.50f, cy + sin(sa) * 0.50f, 0.105f),
            strokeWidth = if (s == 0) 3.4f else 2.0f,
            cap = StrokeCap.Round
        )
    }

    // Center ceramic ball-bearing hub (7 micro bearings!)
    drawProjectedDisc(pt, 0f, cy, 0.155f, 0.125f, 22, palette.brushedMetal)
    for (b in 0 until 7) {
        val ba = rotA * 0.5f + (b * 2.0 * PI / 7.0).toFloat()
        drawProjectedDisc(pt, cos(ba) * 0.088f, cy + sin(ba) * 0.088f, 0.022f, 0.132f, 10, palette.recessDeep)
    }
    drawProjectedDisc(pt, 0f, cy, 0.042f, 0.138f, 14, palette.brassAccent)

    // 3. Bottom Mainspring Power Reserve Bar + Unwind Zip Button
    drawProjectedQuad(pt, -0.72f, 0.66f, 0.24f, 0.84f, 0.01f, palette.recessDeep)
    val fillRight = -0.68f + e.powerReserve.coerceIn(0f, 1f) * 0.88f
    if (e.powerReserve > 0.02f) {
        val barColor = if (e.powerReserve > 0.80f) palette.signalOrange else palette.braunYellow
        drawProjectedQuad(pt, -0.68f, 0.695f, fillRight, 0.805f, 0.026f, barColor)
    }
    // Unwind release trigger button on right
    drawProjectedQuad(
        pt, 0.30f, 0.66f, 0.72f, 0.84f,
        if (e.rotorUnwinding) 0.035f else 0.085f,
        if (e.powerReserve > 0.05f) palette.signalOrange else palette.slateKey
    )
    drawLine(
        color = Color.White,
        start = pt(0.42f, 0.75f, 0.095f),
        end = pt(0.60f, 0.75f, 0.095f),
        strokeWidth = 3.2f,
        cap = StrokeCap.Round
    )
}

// -----------------------------------------------------------------------------
// FACE 27: LABİRENT — Braun Brass Tilt-Labyrinth Chrome Marble Maze
// -----------------------------------------------------------------------------
private fun DrawScope.drawTiltLabyrinthFace(
    engine: MonolithPhysicsEngine,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    val e = engine.bankE

    // 1. Recessed matte-slate labyrinth tray (-0.70..0.70, -0.70..0.48)
    drawProjectedQuad(pt, -0.74f, -0.74f, 0.74f, 0.52f, 0.03f, palette.brassAccent)
    drawProjectedQuad(pt, -0.70f, -0.70f, 0.70f, 0.48f, -0.015f, palette.recessDeep)
    drawProjectedQuadStroke(pt, -0.70f, -0.70f, 0.70f, 0.48f, 0.034f, palette.chamferRim.copy(alpha = 0.45f), 2.0f)

    // Subtle millimeter grid etched on labyrinth floor
    for (g in -3..3) {
        val u = g * 0.20f
        drawLine(
            color = palette.inkSubtle.copy(alpha = 0.14f),
            start = pt(u, -0.68f, -0.01f),
            end = pt(u, 0.46f, -0.01f),
            strokeWidth = 1.0f
        )
    }

    // 2. Glowing target brass capture pocket
    val goalColor = if (e.mazeWinFlash > 0.1f) palette.ledOn else palette.signalOrange
    drawProjectedDisc(pt, e.mazeGoalU, e.mazeGoalV, 0.115f, -0.012f, 22, Color.Black.copy(alpha = 0.80f))
    drawProjectedRing(pt, e.mazeGoalU, e.mazeGoalV, 0.125f, 0.008f, 22, goalColor, 3.0f)
    drawProjectedDisc(pt, e.mazeGoalU, e.mazeGoalV, 0.042f, -0.008f, 14, goalColor.copy(alpha = 0.65f))

    // 3. Raised machined brass maze walls
    val wallTopColor = lerp(palette.brassAccent, Color.White, shade * 0.22f)
    for (wall in e.mazeLayouts[e.mazeIndex]) {
        // Wall shadow
        drawProjectedQuad(pt, wall.u1 + 0.02f, wall.v1 + 0.02f, wall.u2 + 0.02f, wall.v2 + 0.02f, -0.01f, Color.Black.copy(alpha = 0.50f))
        // Wall extrusion base + top
        drawProjectedQuad(pt, wall.u1, wall.v1, wall.u2, wall.v2, 0.015f, palette.recessMid)
        drawProjectedQuad(pt, wall.u1, wall.v1, wall.u2, wall.v2, 0.082f, wallTopColor)
        drawProjectedQuadStroke(pt, wall.u1, wall.v1, wall.u2, wall.v2, 0.086f, Color.White.copy(alpha = 0.35f), 1.2f)
    }

    // 4. Chrome steel marble with contact shadow & specular highlight
    val shadowP = pt(e.mazeBallU + 0.025f, e.mazeBallV + 0.028f, -0.008f)
    val ballP = pt(e.mazeBallU, e.mazeBallV, 0.068f)
    val edgeP = pt(e.mazeBallU + 0.078f, e.mazeBallV, 0.068f)
    val screenR = (edgeP - ballP).getDistance().coerceAtLeast(7f)
    drawCircle(color = Color.Black.copy(alpha = 0.58f), radius = screenR * 0.96f, center = shadowP)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White, Color(0xFFE2E8F0), Color(0xFF64748B), Color(0xFF1E293B)),
            center = Offset(ballP.x - screenR * 0.32f, ballP.y - screenR * 0.32f),
            radius = screenR * 1.4f
        ),
        radius = screenR,
        center = ballP
    )

    // 5. Bottom score counter & Next Maze selector bar
    drawProjectedQuad(pt, -0.72f, 0.60f, 0.72f, 0.82f, 0.01f, palette.recessDeep)
    val cleared = e.mazeCompletedCount.coerceIn(0, 99)
    draw3DSevenSegmentDigit(pt, (cleared / 10) % 10, -0.46f, 0.71f, 0.045f, 0.065f, 0.025f, palette.ledOn)
    draw3DSevenSegmentDigit(pt, cleared % 10, -0.31f, 0.71f, 0.045f, 0.065f, 0.025f, palette.ledOn)

    // 3 layout indicator dots
    for (i in 0 until e.mazeLayouts.size) {
        drawProjectedDisc(
            pt, -0.05f + i * 0.11f, 0.71f, 0.032f, 0.028f, 12,
            if (i == e.mazeIndex) palette.signalOrange else palette.inkSubtle.copy(alpha = 0.45f)
        )
    }

    // Next Maze button on right
    drawProjectedQuad(pt, 0.30f, 0.63f, 0.68f, 0.79f, 0.075f, palette.slateKey)
    drawLine(
        color = palette.signalOrange,
        start = pt(0.42f, 0.71f, 0.085f),
        end = pt(0.58f, 0.71f, 0.085f),
        strokeWidth = 3.2f,
        cap = StrokeCap.Round
    )
}

// -----------------------------------------------------------------------------
// FACE 28: CIVA — 12-Droplet Liquid Mercury / Ferrofluid Dish
// -----------------------------------------------------------------------------
private fun DrawScope.drawLiquidMercuryFace(
    engine: MonolithPhysicsEngine,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    val e = engine.bankE

    // 1. Machined dark titanium parabolic dish
    drawProjectedDisc(pt, 0f, 0f, 0.78f, 0.034f, 44, lerp(palette.bodyDark, palette.brushedMetal, 0.40f + shade * 0.35f))
    drawProjectedDisc(pt, 0f, 0f, 0.71f, -0.025f, 44, Color(0xFF0A0D12))
    drawProjectedRing(pt, 0f, 0f, 0.71f, 0.024f, 44, palette.chamferRim.copy(alpha = 0.42f), 2.0f)

    // Concentric scientific dish rings
    drawProjectedRing(pt, 0f, 0f, 0.48f, -0.016f, 36, palette.inkSubtle.copy(alpha = 0.22f), 1.2f)
    drawProjectedRing(pt, 0f, 0f, 0.24f, -0.016f, 28, palette.inkSubtle.copy(alpha = 0.28f), 1.2f)

    // 2. Cohesive liquid-metal bridges between nearby droplets (metaball-like sheen!)
    val drops = e.droplets
    for (i in drops.indices) {
        val a = drops[i]
        val pa = pt(a.x, a.y, 0.048f)
        for (j in i + 1 until drops.size) {
            val b = drops[j]
            val dx = b.x - a.x
            val dy = b.y - a.y
            val dist = kotlin.math.hypot(dx, dy)
            val bridgeLimit = (a.radius + b.radius) * 1.45f
            if (dist < bridgeLimit && dist > 1e-4f) {
                val pb = pt(b.x, b.y, 0.048f)
                val alpha = ((1f - dist / bridgeLimit) * 0.85f).coerceIn(0f, 0.85f)
                drawLine(
                    color = Color(0xFFCBD5E1).copy(alpha = alpha),
                    start = pa,
                    end = pb,
                    strokeWidth = 9.0f * alpha + 2.0f,
                    cap = StrokeCap.Round
                )
            }
        }
    }

    // 3. Mirror-chrome liquid mercury droplets with crisp highlights
    for (d in drops) {
        val shadowPos = pt(d.x + 0.02f, d.y + 0.025f, -0.015f)
        val pos = pt(d.x, d.y, 0.056f)
        val edge = pt(d.x + d.radius * 1.12f, d.y, 0.056f)
        val r = (edge - pos).getDistance().coerceAtLeast(6.5f)
        drawCircle(color = Color.Black.copy(alpha = 0.52f), radius = r * 0.95f, center = shadowPos)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White,
                    Color(0xFFF1F5F9),
                    Color(0xFF94A3B8),
                    Color(0xFF334155),
                    Color(0xFF0F172A)
                ),
                center = Offset(pos.x - r * 0.34f, pos.y - r * 0.34f),
                radius = r * 1.45f
            ),
            radius = r,
            center = pos
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.92f),
            radius = r * 0.22f,
            center = Offset(pos.x - r * 0.30f, pos.y - r * 0.30f)
        )
    }
}

// -----------------------------------------------------------------------------
// FACE 29: KUZEY — Real Geomagnetic Expedition Compass & Live µT Flux Meter
// -----------------------------------------------------------------------------
private fun DrawScope.drawRealCompassFace(
    engine: MonolithPhysicsEngine,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    val e = engine.bankE
    val cy = -0.06f

    // 1. Machined Leica/Braun expedition compass bezel
    drawProjectedDisc(pt, 0f, cy, 0.73f, 0.034f, 44, lerp(palette.bodyDark, palette.slateKey, 0.45f + shade * 0.35f))
    drawProjectedDisc(pt, 0f, cy, 0.66f, 0.01f, 44, palette.recessDeep)
    drawProjectedRing(pt, 0f, cy, 0.66f, 0.026f, 44, palette.chamferRim.copy(alpha = 0.45f), 2.0f)

    // 36 degree bezel tick marks (every 10 degrees; cardinal N/E/S/W emphasized)
    for (i in 0 until 36) {
        val a = (-PI / 2.0 + i * (2.0 * PI / 36.0)).toFloat()
        val isCardinal = i % 9 == 0
        val rIn = if (isCardinal) 0.50f else if (i % 3 == 0) 0.55f else 0.59f
        val rOut = 0.64f
        drawLine(
            color = when {
                i == 0 -> palette.signalOrange
                isCardinal -> Color.White.copy(alpha = 0.90f)
                else -> palette.inkSubtle.copy(alpha = 0.55f)
            },
            start = pt(cos(a) * rIn, cy + sin(a) * rIn, 0.024f),
            end = pt(cos(a) * rOut, cy + sin(a) * rOut, 0.024f),
            strokeWidth = if (isCardinal) 3.2f else 1.5f,
            cap = StrokeCap.Round
        )
    }

    // Locked bearing index line (when user taps KERTERİZ!)
    val lockRad = e.compassBearingLockRad
    if (lockRad != null) {
        val la = lockRad - (PI / 2.0).toFloat()
        drawLine(
            color = palette.braunYellow,
            start = pt(cos(la) * 0.22f, cy + sin(la) * 0.22f, 0.032f),
            end = pt(cos(la) * 0.63f, cy + sin(la) * 0.63f, 0.032f),
            strokeWidth = 3.0f,
            cap = StrokeCap.Round
        )
        drawProjectedDisc(pt, cos(la) * 0.62f, cy + sin(la) * 0.62f, 0.042f, 0.04f, 12, palette.braunYellow)
    }

    // 2. Floating damped geomagnetic compass needle (North = Signal Orange, South = Brushed Silver)
    val na = e.compassNeedleRad - (PI / 2.0).toFloat()
    val perpA = na + (PI / 2.0).toFloat()
    val tipN = pt(cos(na) * 0.52f, cy + sin(na) * 0.52f, 0.088f)
    val tipS = pt(-cos(na) * 0.44f, cy - sin(na) * 0.44f, 0.088f)
    val wingL = pt(cos(perpA) * 0.095f, cy + sin(perpA) * 0.095f, 0.084f)
    val wingR = pt(-cos(perpA) * 0.095f, cy - sin(perpA) * 0.095f, 0.084f)

    // North half (Braun Orange)
    val northPath = Path().apply {
        moveTo(tipN.x, tipN.y)
        lineTo(wingL.x, wingL.y)
        lineTo(wingR.x, wingR.y)
        close()
    }
    drawPath(northPath, color = palette.signalOrange)

    // South half (Machined Metal)
    val southPath = Path().apply {
        moveTo(tipS.x, tipS.y)
        lineTo(wingL.x, wingL.y)
        lineTo(wingR.x, wingR.y)
        close()
    }
    drawPath(southPath, color = palette.brushedMetal)

    // Center brass jewel cap
    drawProjectedDisc(pt, 0f, cy, 0.088f, 0.105f, 18, palette.brassAccent)
    drawProjectedDisc(pt, 0f, cy, 0.034f, 0.115f, 12, palette.recessDeep)

    // 3. Bottom 3-Digit Heading Display + Live Magnetic Flux (µT) Bar
    drawProjectedQuad(pt, -0.72f, 0.64f, 0.72f, 0.84f, 0.01f, palette.recessDeep)
    val h = e.compassHeadingDeg.coerceIn(0, 359)
    draw3DSevenSegmentDigit(pt, (h / 100) % 10, -0.52f, 0.74f, 0.042f, 0.064f, 0.025f, palette.signalOrange)
    draw3DSevenSegmentDigit(pt, (h / 10) % 10, -0.37f, 0.74f, 0.042f, 0.064f, 0.025f, palette.signalOrange)
    draw3DSevenSegmentDigit(pt, h % 10, -0.22f, 0.74f, 0.042f, 0.064f, 0.025f, palette.signalOrange)

    // Live geomagnetic flux bar (20..120 µT)
    val fluxNorm = ((e.compassFluxUt - 15f) / 105f).coerceIn(0.06f, 1f)
    val fluxCol = if (e.compassFluxUt > 75f) palette.signalOrange else palette.ledOn
    drawProjectedQuad(pt, -0.04f, 0.70f, 0.66f, 0.78f, 0.018f, palette.recessMid)
    drawProjectedQuad(pt, -0.02f, 0.71f, -0.02f + fluxNorm * 0.66f, 0.77f, 0.03f, fluxCol)
}

// -----------------------------------------------------------------------------
// FACE 30: SİSMİK — Live 3-Axis Analog Gyro/G-Force Seismograph Plotter
// -----------------------------------------------------------------------------
private fun DrawScope.drawSeismographFace(
    engine: MonolithPhysicsEngine,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    val e = engine.bankE

    // 1. Deep CRT/Braun oscilloscope plotter screen (-0.74..0.74, -0.70..0.46)
    drawProjectedQuad(pt, -0.74f, -0.72f, 0.74f, 0.48f, 0.008f, Color(0xFF0A0E12))
    drawProjectedQuadStroke(pt, -0.74f, -0.72f, 0.74f, 0.48f, 0.028f, palette.chamferRim.copy(alpha = 0.45f), 2.0f)

    // 3 horizontal trace channel baselines & millimeter grid
    val chCenters = floatArrayOf(-0.46f, -0.12f, 0.22f)
    val chColors = arrayOf(palette.signalOrange, palette.ledOn, palette.braunYellow)
    val traces = arrayOf(e.seismicTraceX, e.seismicTraceY, e.seismicTraceGyro)

    for (gx in -3..3) {
        val gu = gx * 0.22f
        drawLine(
            color = Color(0xFF334155).copy(alpha = 0.35f),
            start = pt(gu, -0.68f, 0.014f),
            end = pt(gu, 0.44f, 0.014f),
            strokeWidth = 1.0f
        )
    }

    for (ch in 0 until 3) {
        val cv = chCenters[ch]
        val col = chColors[ch]
        val samples = traces[ch]
        // Center graticule line
        drawLine(
            color = col.copy(alpha = 0.22f),
            start = pt(-0.70f, cv, 0.016f),
            end = pt(0.70f, cv, 0.016f),
            strokeWidth = 1.2f
        )
        // Live scrolling analog stylus trace!
        val path = Path()
        val n = samples.size
        for (i in 0 until n) {
            val u = -0.68f + (1.36f * i / (n - 1).coerceAtLeast(1))
            val v = cv - samples[i].coerceIn(-1f, 1f) * 0.14f
            val p = pt(u, v, 0.032f)
            if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
        }
        // Phosphor glow + crisp stylus line
        drawPath(path, color = col.copy(alpha = 0.32f), style = Stroke(width = 6.0f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(path, color = col, style = Stroke(width = 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        // Live glowing stylus tip dot on right edge
        val tipV = cv - samples[n - 1].coerceIn(-1f, 1f) * 0.14f
        drawProjectedDisc(pt, 0.68f, tipV, 0.028f, 0.042f, 10, Color.White)
    }

    // 2. Bottom Gain Switch (1x / 2x / 3x) & Impulse Tap Bar
    drawProjectedQuad(pt, -0.72f, 0.58f, 0.72f, 0.82f, 0.01f, palette.recessDeep)
    // Peak G-force bar on left
    val gNorm = (e.seismicPeakG / 2.2f).coerceIn(0.05f, 1f)
    drawProjectedQuad(pt, -0.66f, 0.65f, -0.66f + gNorm * 0.70f, 0.75f, 0.028f, palette.signalOrange)

    // Gain selector pill on right (3 LED pips for 1x, 2x, 3x)
    val gainLevel = when {
        e.seismicGain < 1.3f -> 1
        e.seismicGain < 2.4f -> 2
        else -> 3
    }
    drawProjectedQuad(pt, 0.14f, 0.61f, 0.68f, 0.79f, 0.075f, lerp(palette.slateKey, Color.White, shade * 0.12f))
    for (p in 0 until 3) {
        drawProjectedDisc(
            pt, 0.26f + p * 0.15f, 0.70f, 0.036f, 0.088f, 12,
            if (p < gainLevel) palette.braunYellow else palette.recessDeep
        )
    }
}
