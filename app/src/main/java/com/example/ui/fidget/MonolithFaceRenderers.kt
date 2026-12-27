package com.example.ui.fidget

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

internal data class BraunMonolithPalette(
    val bodyLight: Color,
    val bodyMid: Color,
    val bodyDark: Color,
    val chamferRim: Color,
    val recessDeep: Color,
    val recessMid: Color,
    val signalOrange: Color,
    val braunYellow: Color,
    val braunOlive: Color,
    val slateKey: Color,
    val brushedMetal: Color,
    val brassAccent: Color,
    val ledOn: Color,
    val inkSubtle: Color,
    val shadowColor: Color
) {
    companion object {
        fun forTheme(
            isDark: Boolean,
            orangeAccent: Color,
            finish: MonolithFinish = MonolithFinish.AUTO
        ): BraunMonolithPalette {
            val resolved = if (finish == MonolithFinish.AUTO) {
                if (isDark) MonolithFinish.GRAPHITE else MonolithFinish.BONE
            } else finish
            return when (resolved) {
                MonolithFinish.GRAPHITE -> BraunMonolithPalette(
                    bodyLight = Color(0xFF3A3E45),
                    bodyMid = Color(0xFF282B30),
                    bodyDark = Color(0xFF191B1F),
                    chamferRim = Color(0xFF5A606B),
                    recessDeep = Color(0xFF0E1013),
                    recessMid = Color(0xFF1C1F24),
                    signalOrange = orangeAccent,
                    braunYellow = Color(0xFFE9B93B),
                    braunOlive = Color(0xFF5D8A6B),
                    slateKey = Color(0xFF4A505A),
                    brushedMetal = Color(0xFFC5CBD4),
                    brassAccent = Color(0xFFD9A648),
                    ledOn = Color(0xFF4ADE80),
                    inkSubtle = Color(0xFF9BA3AF),
                    shadowColor = Color.Black.copy(alpha = 0.62f)
                )
                MonolithFinish.BRASS -> BraunMonolithPalette(
                    bodyLight = Color(0xFFE0C17A),
                    bodyMid = Color(0xFFC4A052),
                    bodyDark = Color(0xFF8B6D32),
                    chamferRim = Color(0xFFF9E8B8),
                    recessDeep = Color(0xFF1A1610),
                    recessMid = Color(0xFF332B1E),
                    signalOrange = orangeAccent,
                    braunYellow = Color(0xFFF4C84A),
                    braunOlive = Color(0xFF5E7C5B),
                    slateKey = Color(0xFF35322C),
                    brushedMetal = Color(0xFFEDE2C2),
                    brassAccent = Color(0xFFE6BE5C),
                    ledOn = Color(0xFF4ADE80),
                    inkSubtle = Color(0xFF4A3D25),
                    shadowColor = Color(0xFF1F180D).copy(alpha = if (isDark) 0.62f else 0.34f)
                )
                MonolithFinish.SIGNAL -> BraunMonolithPalette(
                    bodyLight = Color(0xFFFF6D3B),
                    bodyMid = Color(0xFFE84A1A),
                    bodyDark = Color(0xFFB3320D),
                    chamferRim = Color(0xFFFFB194),
                    recessDeep = Color(0xFF191A1E),
                    recessMid = Color(0xFF2D2F36),
                    signalOrange = Color(0xFFF6F4EE),
                    braunYellow = Color(0xFFFFD147),
                    braunOlive = Color(0xFF3A5A46),
                    slateKey = Color(0xFF2A2E35),
                    brushedMetal = Color(0xFFF2F0EC),
                    brassAccent = Color(0xFFFFC95C),
                    ledOn = Color(0xFF4ADE80),
                    inkSubtle = Color(0xFFFFD6C7),
                    shadowColor = Color(0xFF3D1206).copy(alpha = if (isDark) 0.62f else 0.30f)
                )
                MonolithFinish.OLIVE -> BraunMonolithPalette(
                    bodyLight = Color(0xFF6A8370),
                    bodyMid = Color(0xFF4D6453),
                    bodyDark = Color(0xFF334438),
                    chamferRim = Color(0xFF9EB5A3),
                    recessDeep = Color(0xFF121814),
                    recessMid = Color(0xFF232E27),
                    signalOrange = orangeAccent,
                    braunYellow = Color(0xFFEBC048),
                    braunOlive = Color(0xFF7CA486),
                    slateKey = Color(0xFF2F3832),
                    brushedMetal = Color(0xFFDCE3DD),
                    brassAccent = Color(0xFFD9AE52),
                    ledOn = Color(0xFF86EFAC),
                    inkSubtle = Color(0xFFB7C7BA),
                    shadowColor = Color(0xFF0E1711).copy(alpha = if (isDark) 0.62f else 0.32f)
                )
                MonolithFinish.COBALT -> BraunMonolithPalette(
                    bodyLight = Color(0xFF4267A8),
                    bodyMid = Color(0xFF2B497D),
                    bodyDark = Color(0xFF1A2F54),
                    chamferRim = Color(0xFF8AAEE8),
                    recessDeep = Color(0xFF0E1626),
                    recessMid = Color(0xFF1A2842),
                    signalOrange = orangeAccent,
                    braunYellow = Color(0xFFF5C443),
                    braunOlive = Color(0xFF4D9975),
                    slateKey = Color(0xFF243452),
                    brushedMetal = Color(0xFFDCE6F7),
                    brassAccent = Color(0xFFE6BE5C),
                    ledOn = Color(0xFF4ADE80),
                    inkSubtle = Color(0xFFAEC4E8),
                    shadowColor = Color(0xFF0A1429).copy(alpha = if (isDark) 0.62f else 0.34f)
                )
                MonolithFinish.TITANIUM -> BraunMonolithPalette(
                    bodyLight = Color(0xFFD5D9DF),
                    bodyMid = Color(0xFFB1B7C0),
                    bodyDark = Color(0xFF7A818C),
                    chamferRim = Color(0xFFF4F7FA),
                    recessDeep = Color(0xFF15181D),
                    recessMid = Color(0xFF282D35),
                    signalOrange = orangeAccent,
                    braunYellow = Color(0xFFE9B93B),
                    braunOlive = Color(0xFF527D63),
                    slateKey = Color(0xFF39404A),
                    brushedMetal = Color(0xFFE7ECF2),
                    brassAccent = Color(0xFFD9AE52),
                    ledOn = Color(0xFF4ADE80),
                    inkSubtle = Color(0xFF434A54),
                    shadowColor = Color(0xFF14181F).copy(alpha = if (isDark) 0.60f else 0.28f)
                )
                MonolithFinish.OBSIDIAN -> BraunMonolithPalette(
                    bodyLight = Color(0xFF23262C),
                    bodyMid = Color(0xFF15171B),
                    bodyDark = Color(0xFF0A0B0D),
                    chamferRim = Color(0xFF4B515C),
                    recessDeep = Color(0xFF040506),
                    recessMid = Color(0xFF101216),
                    signalOrange = Color(0xFFFF4D1A),
                    braunYellow = Color(0xFFF2C144),
                    braunOlive = Color(0xFF49A878),
                    slateKey = Color(0xFF252930),
                    brushedMetal = Color(0xFFB7C0CC),
                    brassAccent = Color(0xFFE5B54F),
                    ledOn = Color(0xFF34D399),
                    inkSubtle = Color(0xFF8B94A3),
                    shadowColor = Color.Black.copy(alpha = 0.72f)
                )
                else -> BraunMonolithPalette(
                    bodyLight = Color(0xFFF6F4EE),
                    bodyMid = Color(0xFFE6E2D9),
                    bodyDark = Color(0xFFC9C4B8),
                    chamferRim = Color(0xFFFFFFFF),
                    recessDeep = Color(0xFF1D2025),
                    recessMid = Color(0xFF30353D),
                    signalOrange = orangeAccent,
                    braunYellow = Color(0xFFE0A419),
                    braunOlive = Color(0xFF4D6F57),
                    slateKey = Color(0xFF3E444D),
                    brushedMetal = Color(0xFFD8DCE2),
                    brassAccent = Color(0xFFC59338),
                    ledOn = Color(0xFF22C55E),
                    inkSubtle = Color(0xFF5C6066),
                    shadowColor = Color(0xFF1E2229).copy(alpha = 0.26f)
                )
            }
        }
    }
}

/**
 * Draws the floating ground shadow underneath the 3D monolith, dynamically shifting with tilt.
 */
internal fun DrawScope.drawMonolithGroundShadow(
    engine: MonolithPhysicsEngine,
    centerX: Float,
    centerY: Float,
    focalScale: Float,
    palette: BraunMonolithPalette
) {
    val shadowRadius = focalScale * 0.34f
    val shiftX = -engine.sensorTiltX * 14f + sin(engine.yaw) * 6f
    val shiftY = focalScale * 0.34f + engine.sensorTiltY * 10f
    val center = Offset(centerX + shiftX, centerY + shiftY)
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                palette.shadowColor,
                palette.shadowColor.copy(alpha = palette.shadowColor.alpha * 0.42f),
                Color.Transparent
            ),
            center = center,
            radius = shadowRadius * 1.15f
        ),
        topLeft = Offset(center.x - shadowRadius * 1.15f, center.y - shadowRadius * 0.26f),
        size = androidx.compose.ui.geometry.Size(shadowRadius * 2.3f, shadowRadius * 0.52f)
    )
}

/**
 * Draws a single 3D-projected face of the ZAR M-01 Monolith including chamfered chassis,
 * directional PBR-like shading, micro-screws, and its bespoke interactive mechanism.
 */
internal fun DrawScope.drawMonolithFace(
    engine: MonolithPhysicsEngine,
    projection: FaceRenderProjection,
    centerX: Float,
    centerY: Float,
    focalScale: Float,
    palette: BraunMonolithPalette,
    isDark: Boolean
) {
    val face = projection.face
    val shade = projection.lightIntensity
    val lightGain = 0.75f + engine.sensor.lightFactor * 0.45f
    val baseFill = lerp(palette.bodyDark, palette.bodyLight, (0.28f + shade * 0.72f).coerceIn(0f, 1f))
    val specBoost = (projection.specularIntensity * 0.22f * lightGain).coerceIn(0f, 0.28f)
    val litFill = lerp(baseFill, Color.White, specBoost)

    // Helper for projecting local (u, v, extrude) on this face
    fun pt(u: Float, v: Float, extrude: Float = 0f): Offset {
        val p = engine.projectFaceUV(face, u, v, extrude, centerX, centerY, focalScale)
        return Offset(p.x, p.y)
    }

    // 1. Outer 3D cube face polygon (chassis edge)
    val outerPath = Path().apply {
        val c = projection.corners
        moveTo(c[0].x, c[0].y)
        lineTo(c[1].x, c[1].y)
        lineTo(c[2].x, c[2].y)
        lineTo(c[3].x, c[3].y)
        close()
    }
    drawPath(outerPath, color = lerp(palette.bodyDark, palette.bodyMid, shade))

    // 2. Machined inner chamfer bevel (inset 0.93)
    val bevelCorners = arrayOf(
        pt(-0.93f, -0.93f, 0.018f),
        pt(0.93f, -0.93f, 0.018f),
        pt(0.93f, 0.93f, 0.018f),
        pt(-0.93f, 0.93f, 0.018f)
    )
    val innerPath = Path().apply {
        moveTo(bevelCorners[0].x, bevelCorners[0].y)
        lineTo(bevelCorners[1].x, bevelCorners[1].y)
        lineTo(bevelCorners[2].x, bevelCorners[2].y)
        lineTo(bevelCorners[3].x, bevelCorners[3].y)
        close()
    }
    drawPath(innerPath, color = litFill)

    // Specular chamfer edge strokes (top/left catch light, bottom/right shadow)
    drawLine(
        color = palette.chamferRim.copy(alpha = if (isDark) 0.42f else 0.85f),
        start = bevelCorners[0],
        end = bevelCorners[1],
        strokeWidth = 2.2f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = palette.chamferRim.copy(alpha = if (isDark) 0.30f else 0.72f),
        start = bevelCorners[0],
        end = bevelCorners[3],
        strokeWidth = 2.0f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color.Black.copy(alpha = if (isDark) 0.55f else 0.22f),
        start = bevelCorners[2],
        end = bevelCorners[1],
        strokeWidth = 2.0f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color.Black.copy(alpha = if (isDark) 0.60f else 0.25f),
        start = bevelCorners[2],
        end = bevelCorners[3],
        strokeWidth = 2.2f,
        cap = StrokeCap.Round
    )
    drawPath(
        outerPath,
        color = Color.Black.copy(alpha = if (isDark) 0.55f else 0.20f),
        style = Stroke(width = 1.6f, join = StrokeJoin.Round)
    )

    // 3. Recessed corner slotted Braun precision screws
    val screwCoords = arrayOf(-0.82f to -0.82f, 0.82f to -0.82f, 0.82f to 0.82f, -0.82f to 0.82f)
    for ((su, sv) in screwCoords) {
        val sc = pt(su, sv, 0.02f)
        val sr = (pt(su + 0.042f, sv, 0.02f) - sc).getDistance().coerceAtLeast(2.2f)
        drawCircle(color = palette.recessMid.copy(alpha = 0.55f), radius = sr, center = sc)
        drawCircle(color = palette.bodyMid, radius = sr * 0.78f, center = sc)
        val sA = pt(su - 0.028f, sv - 0.022f, 0.022f)
        val sB = pt(su + 0.028f, sv + 0.022f, 0.022f)
        drawLine(color = palette.recessDeep.copy(alpha = 0.7f), start = sA, end = sB, strokeWidth = 1.3f)
    }

    // Skip heavy detail on extreme grazing angles to stay ultra-crisp
    if (projection.normalZ < 0.06f) return

    // 4. Bespoke 3D Face Mechanism Renderer (Bank A Classic vs Bank B Fun vs Bank C Hyper)
    when (engine.activeBank) {
        MonolithBank.BANK_A -> when (face) {
            MonolithFace.VOLAN -> drawVolanFace(engine, ::pt, shade, palette, isDark)
            MonolithFace.SALTER -> drawSalterFace(engine, ::pt, shade, palette)
            MonolithFace.KLIK -> drawKlikFace(engine, ::pt, shade, palette)
            MonolithFace.BULUB -> drawBulubFace(engine, ::pt, shade, palette)
            MonolithFace.CARK -> drawCarkFace(engine, ::pt, shade, palette)
            MonolithFace.SARKAC -> drawSarkacFace(engine, ::pt, shade, palette)
        }
        MonolithBank.BANK_B -> drawBankBFace(engine, face, ::pt, shade, palette)
        MonolithBank.BANK_C -> drawBankCFace(engine, face, ::pt, shade, palette)
        MonolithBank.BANK_D -> drawBankDFace(engine, face, ::pt, shade, palette)
        MonolithBank.BANK_E -> drawBankEFace(engine, face, ::pt, shade, palette)
        MonolithBank.BANK_F -> drawBankFFace(engine, face, ::pt, shade, palette)
        MonolithBank.BANK_G -> drawBankGFace(engine, face, ::pt, shade, palette)
    }

    // Celebratory Overdrive golden/orange rim glow when hitting 100% Flow VU!
    if (engine.bankB.overdriveFlash > 0.02f) {
        drawPath(
            innerPath,
            color = palette.signalOrange.copy(alpha = engine.bankB.overdriveFlash * 0.85f),
            style = Stroke(width = 4.5f, join = StrokeJoin.Round)
        )
    }
}

internal typealias ProjectFn = (u: Float, v: Float, extrude: Float) -> Offset

// -----------------------------------------------------------------------------
// FACE 01: VOLAN — Heavy 36-Tooth Knurled Radio Flywheel & Swiss Escapement
// -----------------------------------------------------------------------------
private fun DrawScope.drawVolanFace(
    engine: MonolithPhysicsEngine,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette,
    isDark: Boolean
) {
    // Deep machined circular well
    drawProjectedDisc(pt, 0f, 0f, 0.75f, 0.01f, 44, palette.recessDeep)
    drawProjectedRing(pt, 0f, 0f, 0.75f, 0.02f, 44, palette.chamferRim.copy(alpha = 0.35f), 2.2f)

    // Millimeter perimeter scale ticks (36 marks)
    for (i in 0 until 36) {
        val a = (i * 2.0 * PI / 36.0).toFloat()
        val isMajor = i % 3 == 0
        val rIn = if (isMajor) 0.66f else 0.695f
        val rOut = 0.735f
        drawLine(
            color = if (i == 0) palette.signalOrange else palette.inkSubtle.copy(alpha = if (isMajor) 0.85f else 0.45f),
            start = pt(cos(a) * rIn, sin(a) * rIn, 0.018f),
            end = pt(cos(a) * rOut, sin(a) * rOut, 0.018f),
            strokeWidth = if (isMajor) 2.2f else 1.2f,
            cap = StrokeCap.Round
        )
    }

    // 3D Extruded flywheel sidewall (depth skirt)
    val wheelR = 0.60f
    val wheelH = 0.115f
    drawProjectedDisc(pt, 0f, 0f, wheelR, 0.025f, 40, palette.recessMid)
    val skirtPath = Path()
    for (i in 0 until 36) {
        val a0 = engine.flywheelAngle + (i * 2.0 * PI / 36.0).toFloat()
        val a1 = engine.flywheelAngle + ((i + 0.52f) * 2.0 * PI / 36.0).toFloat()
        val pBase0 = pt(cos(a0) * wheelR, sin(a0) * wheelR, 0.025f)
        val pTop0 = pt(cos(a0) * wheelR, sin(a0) * wheelR, wheelH)
        val pTop1 = pt(cos(a1) * wheelR, sin(a1) * wheelR, wheelH)
        val pBase1 = pt(cos(a1) * wheelR, sin(a1) * wheelR, 0.025f)
        skirtPath.reset()
        skirtPath.moveTo(pBase0.x, pBase0.y)
        skirtPath.lineTo(pTop0.x, pTop0.y)
        skirtPath.lineTo(pTop1.x, pTop1.y)
        skirtPath.lineTo(pBase1.x, pBase1.y)
        skirtPath.close()
        val knurlShade = ((cos(a0 - 2.3f) + 1f) * 0.5f)
        drawPath(skirtPath, color = lerp(palette.recessDeep, palette.brushedMetal, 0.25f + knurlShade * 0.55f))
    }

    // Top face of the brushed-metal flywheel
    val wheelTopColor = lerp(palette.bodyDark, palette.brushedMetal, 0.45f + shade * 0.45f)
    drawProjectedDisc(pt, 0f, 0f, wheelR * 0.96f, wheelH, 40, wheelTopColor)
    drawProjectedRing(pt, 0f, 0f, wheelR * 0.96f, wheelH + 0.004f, 40, palette.chamferRim.copy(alpha = 0.65f), 2.0f)

    // Concentric lathe-turned rings
    drawProjectedRing(pt, 0f, 0f, 0.44f, wheelH + 0.003f, 36, palette.recessMid.copy(alpha = 0.26f), 1.4f)
    drawProjectedRing(pt, 0f, 0f, 0.26f, wheelH + 0.003f, 28, palette.recessMid.copy(alpha = 0.30f), 1.4f)

    // Internal glowing spring tension arc (interlocking energy gauge!)
    val tensionSweep = (engine.springTension * 2.0 * PI).toFloat()
    if (tensionSweep > 0.04f) {
        val segs = (tensionSweep * 10f).toInt().coerceIn(4, 36)
        val arcPath = Path()
        for (i in 0..segs) {
            val a = (-PI / 2.0).toFloat() + (tensionSweep * i / segs)
            val p = pt(cos(a) * 0.21f, sin(a) * 0.21f, wheelH + 0.008f)
            if (i == 0) arcPath.moveTo(p.x, p.y) else arcPath.lineTo(p.x, p.y)
        }
        drawPath(
            arcPath,
            color = palette.signalOrange,
            style = Stroke(width = 4.2f, cap = StrokeCap.Round)
        )
    }

    // Concave thumb dimple rotating with flywheel
    val dimpleAngle = engine.flywheelAngle
    val du = cos(dimpleAngle) * 0.36f
    val dv = sin(dimpleAngle) * 0.36f
    drawProjectedDisc(pt, du, dv, 0.135f, wheelH + 0.005f, 22, palette.recessDeep.copy(alpha = if (isDark) 0.85f else 0.48f))
    drawProjectedDisc(pt, du + 0.015f, dv + 0.015f, 0.11f, wheelH + 0.004f, 20, lerp(palette.bodyMid, palette.recessMid, 0.55f))

    // Vivid Braun International Orange reference bar on wheel
    val barStart = pt(cos(dimpleAngle + PI.toFloat()) * 0.28f, sin(dimpleAngle + PI.toFloat()) * 0.28f, wheelH + 0.012f)
    val barEnd = pt(cos(dimpleAngle + PI.toFloat()) * 0.54f, sin(dimpleAngle + PI.toFloat()) * 0.54f, wheelH + 0.012f)
    drawLine(color = palette.signalOrange, start = barStart, end = barEnd, strokeWidth = 5.5f, cap = StrokeCap.Round)

    // Center machined brass axle screw
    drawProjectedDisc(pt, 0f, 0f, 0.105f, wheelH + 0.016f, 20, palette.brassAccent)
    drawProjectedDisc(pt, 0f, 0f, 0.045f, wheelH + 0.022f, 14, palette.recessDeep)

    // Exposed Swiss escapement pawl at 12 o'clock (physically kicks on every tooth!)
    val kickOffset = engine.escapementKick * 0.065f
    val pawlBase = pt(0f, -0.78f, 0.07f)
    val pawlTip = pt(kickOffset, -0.60f - kickOffset * 0.35f, wheelH + 0.02f)
    drawLine(color = palette.signalOrange, start = pawlBase, end = pawlTip, strokeWidth = 5.0f, cap = StrokeCap.Round)
    drawProjectedDisc(pt, 0f, -0.77f, 0.055f, 0.08f, 14, palette.brushedMetal)
}

// -----------------------------------------------------------------------------
// FACE 02: ŞALTER — 4 Heavy Braun Toggle Switches & Twin Studio Slide Faders
// -----------------------------------------------------------------------------
private fun DrawScope.drawSalterFace(
    engine: MonolithPhysicsEngine,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    val switchCols = floatArrayOf(-0.56f, -0.19f, 0.19f, 0.56f)
    val capColors = arrayOf(palette.signalOrange, palette.braunOlive, palette.braunYellow, palette.slateKey)

    for (i in 0 until 4) {
        val cx = switchCols[i]
        val isOn = engine.toggles[i]
        val anim = engine.toggleAnim[i] // 0 = OFF (down), 1 = ON (up)

        // Indicator LED above switch
        val ledPos = pt(cx, -0.72f, 0.03f)
        val ledR = (pt(cx + 0.042f, -0.72f, 0.03f) - ledPos).getDistance().coerceAtLeast(3.5f)
        if (isOn) {
            drawCircle(color = palette.ledOn.copy(alpha = 0.32f), radius = ledR * 2.1f, center = ledPos)
            drawCircle(color = palette.ledOn, radius = ledR, center = ledPos)
        } else {
            drawCircle(color = palette.recessMid, radius = ledR, center = ledPos)
        }

        // Recessed switch channel
        drawProjectedQuad(pt, cx - 0.11f, -0.58f, cx + 0.11f, -0.02f, 0.01f, palette.recessDeep)
        drawProjectedQuadStroke(pt, cx - 0.11f, -0.58f, cx + 0.11f, -0.02f, 0.02f, palette.chamferRim.copy(alpha = 0.25f), 1.4f)

        // 3D Extruded Braun Bakelite rocker bat (moves between v=-0.46 ON and v=-0.14 OFF)
        val batCenterV = -0.16f - anim * 0.28f
        val batExtrude = 0.15f
        val capColor = lerp(capColors[i], Color.White, shade * 0.18f)
        // Shadow skirt
        drawProjectedQuad(pt, cx - 0.09f, batCenterV - 0.12f, cx + 0.09f, batCenterV + 0.12f, 0.03f, palette.recessMid)
        // Raised bat top
        drawProjectedQuad(pt, cx - 0.085f, batCenterV - 0.10f, cx + 0.085f, batCenterV + 0.10f, batExtrude, capColor)
        // Tactile grip grooves on bat
        for (g in -1..1) {
            val gv = batCenterV + g * 0.038f
            drawLine(
                color = Color.Black.copy(alpha = 0.35f),
                start = pt(cx - 0.06f, gv, batExtrude + 0.005f),
                end = pt(cx + 0.06f, gv, batExtrude + 0.005f),
                strokeWidth = 1.8f,
                cap = StrokeCap.Round
            )
        }
    }

    // Divider groove
    drawLine(
        color = palette.recessMid.copy(alpha = 0.45f),
        start = pt(-0.74f, 0.12f, 0.02f),
        end = pt(0.74f, 0.12f, 0.02f),
        strokeWidth = 1.8f
    )

    // Twin Studio Millimeter Faders (v = 0.34 and v = 0.64)
    drawStudioFader(pt, vCenter = 0.34f, value = engine.faderA, accent = palette.signalOrange, palette = palette)
    drawStudioFader(pt, vCenter = 0.64f, value = engine.faderB, accent = palette.braunOlive, palette = palette)
}

private fun DrawScope.drawStudioFader(
    pt: ProjectFn,
    vCenter: Float,
    value: Float,
    accent: Color,
    palette: BraunMonolithPalette
) {
    // 5 detent tick marks
    for (i in 0..4) {
        val tu = -0.66f + i * 0.33f
        drawLine(
            color = palette.inkSubtle.copy(alpha = 0.65f),
            start = pt(tu, vCenter - 0.10f, 0.02f),
            end = pt(tu, vCenter + 0.10f, 0.02f),
            strokeWidth = if (i == 2) 2.2f else 1.4f
        )
    }
    // Deep fader slot
    drawProjectedQuad(pt, -0.68f, vCenter - 0.032f, 0.68f, vCenter + 0.032f, 0.005f, palette.recessDeep)
    // Active accent fill
    val knobU = -0.60f + value.coerceIn(0f, 1f) * 1.20f
    drawProjectedQuad(pt, -0.66f, vCenter - 0.022f, knobU, vCenter + 0.022f, 0.012f, accent.copy(alpha = 0.85f))

    // Extruded machined fader cap
    drawProjectedQuad(pt, knobU - 0.11f, vCenter - 0.095f, knobU + 0.11f, vCenter + 0.095f, 0.03f, palette.recessMid)
    drawProjectedQuad(pt, knobU - 0.10f, vCenter - 0.088f, knobU + 0.10f, vCenter + 0.088f, 0.125f, palette.brushedMetal)
    // Center hairline indicator
    drawLine(
        color = accent,
        start = pt(knobU, vCenter - 0.072f, 0.132f),
        end = pt(knobU, vCenter + 0.072f, 0.132f),
        strokeWidth = 3.2f,
        cap = StrokeCap.Round
    )
}

// -----------------------------------------------------------------------------
// FACE 03: KLİK — 3 ET66 Concave Plungers, 4-Digit Mechanical Odometer & Eject
// -----------------------------------------------------------------------------
private fun DrawScope.drawKlikFace(
    engine: MonolithPhysicsEngine,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    // 1. Recessed 4-digit mechanical drum odometer window
    drawProjectedQuad(pt, -0.72f, -0.72f, 0.72f, -0.26f, 0.005f, palette.recessDeep)
    drawProjectedQuadStroke(pt, -0.72f, -0.72f, 0.72f, -0.26f, 0.022f, palette.chamferRim.copy(alpha = 0.35f), 2.0f)

    val displayVal = engine.odometerVisual.roundToInt().coerceIn(0, 9999)
    val digits = intArrayOf(
        (displayVal / 1000) % 10,
        (displayVal / 100) % 10,
        (displayVal / 10) % 10,
        displayVal % 10
    )
    val slotCenters = floatArrayOf(-0.48f, -0.16f, 0.16f, 0.48f)
    for (i in 0 until 4) {
        val su = slotCenters[i]
        val drumBg = if (i == 3) palette.signalOrange.copy(alpha = 0.22f) else palette.recessMid
        drawProjectedQuad(pt, su - 0.13f, -0.66f, su + 0.13f, -0.32f, 0.014f, drumBg)
        val digitColor = if (i == 3) palette.signalOrange else Color(0xFFF3F4F6)
        draw3DSevenSegmentDigit(pt, digits[i], su, -0.49f, 0.082f, 0.125f, 0.022f, digitColor)
    }

    // 2. Three giant Braun ET66 circular cylindrical pushbuttons
    val keyCenters = floatArrayOf(-0.50f, 0f, 0.50f)
    val keyColors = arrayOf(palette.signalOrange, palette.braunYellow, palette.slateKey)
    for (i in 0 until 3) {
        val ku = keyCenters[i]
        val kv = 0.16f
        val depth = engine.plungerDepth[i]
        val keyH = 0.14f * (1f - depth * 0.72f) + 0.025f
        // Recessed socket collar
        drawProjectedDisc(pt, ku, kv, 0.225f, 0.01f, 26, palette.recessDeep)
        // Cylinder side wall
        drawProjectedDisc(pt, ku, kv, 0.195f, 0.025f, 24, lerp(keyColors[i], Color.Black, 0.45f))
        // Raised top cap
        val capColor = lerp(keyColors[i], Color.White, shade * 0.16f)
        drawProjectedDisc(pt, ku, kv, 0.190f, keyH, 24, capColor)
        // Concave Braun center dimple
        drawProjectedDisc(pt, ku, kv, 0.115f, keyH + 0.004f, 18, lerp(capColor, Color.Black, 0.16f))
        drawProjectedRing(pt, ku, kv, 0.185f, keyH + 0.005f, 24, Color.White.copy(alpha = 0.35f), 1.4f)
    }

    // 3. Spring-loaded Cassette Eject / Reset Slide Latch
    drawProjectedQuad(pt, -0.68f, 0.54f, 0.68f, 0.78f, 0.008f, palette.recessDeep)
    val pullOffset = engine.ejectLeverPull * 0.32f
    val latchLeft = -0.62f + pullOffset
    val latchRight = 0.05f + pullOffset
    drawProjectedQuad(pt, latchLeft, 0.565f, latchRight, 0.755f, 0.095f, palette.brushedMetal)
    // Orange hazard indicator on latch tip
    drawProjectedQuad(pt, latchRight - 0.11f, 0.575f, latchRight - 0.02f, 0.745f, 0.102f, palette.signalOrange)
    // Tactile grip ribs
    for (g in 0 until 4) {
        val gu = latchLeft + 0.09f + g * 0.10f
        drawLine(
            color = palette.recessDeep.copy(alpha = 0.65f),
            start = pt(gu, 0.59f, 0.102f),
            end = pt(gu, 0.73f, 0.102f),
            strokeWidth = 2.2f,
            cap = StrokeCap.Round
        )
    }
}

// -----------------------------------------------------------------------------
// FACE 04: BÜLÜB — Recessed Obsidian Dish, 4 Magnetic Dimples & 3 Steel Balls
// -----------------------------------------------------------------------------
private fun DrawScope.drawBulubFace(
    engine: MonolithPhysicsEngine,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    // Outer chamfered brass/aluminum bezel ring
    drawProjectedDisc(pt, 0f, 0f, 0.79f, 0.032f, 44, lerp(palette.bodyDark, palette.brassAccent, 0.45f + shade * 0.35f))
    // Deep obsidian recessed dish
    drawProjectedDisc(pt, 0f, 0f, MonolithPhysicsEngine.DISH_RADIUS, -0.025f, 44, palette.recessDeep)
    drawProjectedRing(pt, 0f, 0f, MonolithPhysicsEngine.DISH_RADIUS, 0.02f, 44, palette.chamferRim.copy(alpha = 0.40f), 2.0f)

    // Engraved reticle crosshairs & concentric spirit-level circle
    drawLine(color = palette.inkSubtle.copy(alpha = 0.30f), start = pt(-0.68f, 0f, -0.015f), end = pt(0.68f, 0f, -0.015f), strokeWidth = 1.2f)
    drawLine(color = palette.inkSubtle.copy(alpha = 0.30f), start = pt(0f, -0.68f, -0.015f), end = pt(0f, 0.68f, -0.015f), strokeWidth = 1.2f)
    drawProjectedRing(pt, 0f, 0f, 0.38f, -0.012f, 36, palette.brassAccent.copy(alpha = 0.35f), 1.5f)

    // 4 Magnetic dimple pockets
    for (dIdx in MonolithPhysicsEngine.DIMPLES.indices) {
        val (du, dv) = MonolithPhysicsEngine.DIMPLES[dIdx]
        val isOccupied = engine.balls.any { it.trappedDimple == dIdx }
        drawProjectedDisc(pt, du, dv, 0.105f, -0.02f, 18, Color.Black.copy(alpha = 0.65f))
        drawProjectedRing(
            pt, du, dv, 0.115f, -0.01f, 18,
            if (isOccupied) palette.signalOrange else palette.brassAccent.copy(alpha = 0.55f),
            if (isOccupied) 2.6f else 1.5f
        )
    }

    // 3 Chrome steel ball bearings with contact shadow & specular glint
    for (ball in engine.balls) {
        val shadowPos = pt(ball.x + 0.03f, ball.y + 0.035f, -0.018f)
        val ballPos = pt(ball.x, ball.y, 0.075f)
        val edgePos = pt(ball.x + ball.radius, ball.y, 0.075f)
        val screenR = (edgePos - ballPos).getDistance().coerceAtLeast(8f)

        // Dish contact shadow
        drawCircle(color = Color.Black.copy(alpha = 0.58f), radius = screenR * 0.96f, center = shadowPos)
        // Metallic sphere gradient
        val specCenter = Offset(ballPos.x - screenR * 0.34f, ballPos.y - screenR * 0.34f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White,
                    Color(0xFFD8DEE8),
                    Color(0xFF7B8594),
                    Color(0xFF2B313B)
                ),
                center = specCenter,
                radius = screenR * 1.45f
            ),
            radius = screenR,
            center = ballPos
        )
        // Crisp orange rim reflection when magnetically locked
        if (ball.trappedDimple != -1) {
            drawCircle(
                color = palette.signalOrange.copy(alpha = 0.72f),
                radius = screenR + 1.5f,
                center = ballPos,
                style = Stroke(width = 2.0f)
            )
        }
    }
}

// -----------------------------------------------------------------------------
// FACE 05: ÇARK — Interlocking 16:10 Twin Gears & 6-Stop Leica Selector
// -----------------------------------------------------------------------------
private fun DrawScope.drawCarkFace(
    engine: MonolithPhysicsEngine,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    // Recessed gearbox window
    drawProjectedQuad(pt, -0.76f, -0.74f, 0.76f, 0.24f, 0.005f, palette.recessDeep)
    drawProjectedQuadStroke(pt, -0.76f, -0.74f, 0.76f, 0.24f, 0.02f, palette.chamferRim.copy(alpha = 0.28f), 1.6f)

    // 16-tooth Primary Brushed Metal Gear at (-0.23, -0.22)
    drawProjectedGear(
        pt = pt,
        cu = -0.23f,
        cv = -0.22f,
        innerR = 0.34f,
        outerR = 0.43f,
        teeth = MonolithPhysicsEngine.PRIMARY_GEAR_TEETH,
        angle = engine.primaryGearAngle,
        extrude = 0.095f,
        bodyColor = lerp(palette.bodyMid, palette.brushedMetal, 0.55f + shade * 0.35f),
        hubColor = palette.brassAccent,
        recessColor = palette.recessDeep
    )

    // 10-tooth Secondary Counter-Rotating Orange/Brass Gear at (+0.40, -0.34)
    drawProjectedGear(
        pt = pt,
        cu = 0.40f,
        cv = -0.34f,
        innerR = 0.205f,
        outerR = 0.275f,
        teeth = MonolithPhysicsEngine.SECONDARY_GEAR_TEETH,
        angle = engine.secondaryGearAngle,
        extrude = 0.088f,
        bodyColor = lerp(palette.brassAccent, Color.White, shade * 0.22f),
        hubColor = palette.signalOrange,
        recessColor = palette.recessDeep
    )

    // Bottom 6-Stop Heavy Leica/Braun Selector Dial at (0.0, 0.54)
    val su = 0f
    val sv = 0.55f
    drawProjectedDisc(pt, su, sv, 0.26f, 0.01f, 28, palette.recessDeep)
    // 6 detent index dots around selector
    for (i in 0 until 6) {
        val a = (-PI * 0.85 + i * (PI * 1.7 / 5.0)).toFloat()
        val dotPos = pt(su + cos(a) * 0.32f, sv + sin(a) * 0.22f, 0.025f)
        val isSel = i == engine.ratchetStop
        drawCircle(
            color = if (isSel) palette.signalOrange else palette.inkSubtle.copy(alpha = 0.55f),
            radius = if (isSel) 5.5f else 3.2f,
            center = dotPos
        )
    }
    // Extruded selector knob + raised pointer ridge
    drawProjectedDisc(pt, su, sv, 0.21f, 0.115f, 26, palette.slateKey)
    val selAngle = (-PI * 0.85 + engine.ratchetVisual * (PI * 1.7 / 5.0)).toFloat()
    val pBack = pt(su - cos(selAngle) * 0.14f, sv - sin(selAngle) * 0.14f, 0.155f)
    val pFront = pt(su + cos(selAngle) * 0.17f, sv + sin(selAngle) * 0.17f, 0.155f)
    drawLine(color = palette.brushedMetal, start = pBack, end = pFront, strokeWidth = 8.5f, cap = StrokeCap.Round)
    drawLine(color = palette.signalOrange, start = pt(su + cos(selAngle) * 0.06f, sv + sin(selAngle) * 0.06f, 0.16f), end = pFront, strokeWidth = 3.5f, cap = StrokeCap.Round)
}

private fun DrawScope.drawProjectedGear(
    pt: ProjectFn,
    cu: Float,
    cv: Float,
    innerR: Float,
    outerR: Float,
    teeth: Int,
    angle: Float,
    extrude: Float,
    bodyColor: Color,
    hubColor: Color,
    recessColor: Color
) {
    val gearPath = Path()
    val steps = teeth * 4
    for (i in 0 until steps) {
        val a = angle + (i * 2.0 * PI / steps).toFloat()
        val phase = i % 4
        val r = if (phase == 1 || phase == 2) outerR else innerR
        val p = pt(cu + cos(a) * r, cv + sin(a) * r, extrude)
        if (i == 0) gearPath.moveTo(p.x, p.y) else gearPath.lineTo(p.x, p.y)
    }
    gearPath.close()
    // Subtle dark base gear shadow
    val shadowPath = Path()
    for (i in 0 until steps) {
        val a = angle + (i * 2.0 * PI / steps).toFloat()
        val phase = i % 4
        val r = if (phase == 1 || phase == 2) outerR else innerR
        val p = pt(cu + cos(a) * r, cv + sin(a) * r, 0.02f)
        if (i == 0) shadowPath.moveTo(p.x, p.y) else shadowPath.lineTo(p.x, p.y)
    }
    shadowPath.close()
    drawPath(shadowPath, color = Color.Black.copy(alpha = 0.45f))
    drawPath(gearPath, color = bodyColor)
    drawPath(gearPath, color = Color.White.copy(alpha = 0.25f), style = Stroke(width = 1.4f))

    // 4 mechanical spoke cutouts
    for (s in 0 until 4) {
        val sa = angle + (s * PI / 2.0).toFloat()
        drawProjectedDisc(pt, cu + cos(sa) * (innerR * 0.56f), cv + sin(sa) * (innerR * 0.56f), innerR * 0.22f, extrude + 0.003f, 12, recessColor)
    }
    // Central hub & axle
    drawProjectedDisc(pt, cu, cv, innerR * 0.30f, extrude + 0.015f, 18, hubColor)
    drawProjectedDisc(pt, cu, cv, innerR * 0.11f, extrude + 0.022f, 12, recessColor)
}

// -----------------------------------------------------------------------------
// FACE 06: SARKAÇ — Weighted Harmonic Balance Pendulum & Breathing Escapement
// -----------------------------------------------------------------------------
private fun DrawScope.drawSarkacFace(
    engine: MonolithPhysicsEngine,
    pt: ProjectFn,
    shade: Float,
    palette: BraunMonolithPalette
) {
    val pivotU = 0f
    val pivotV = -0.56f
    val rodLen = 0.94f

    // Recessed semicircular pendulum chamber
    drawProjectedQuad(pt, -0.74f, -0.72f, 0.74f, 0.50f, 0.005f, palette.recessDeep)

    // Graduated arc scale (-55 deg to +55 deg)
    val arcPath = Path()
    for (i in 0..24) {
        val a = -0.96f + (1.92f * i / 24f)
        val p = pt(pivotU + sin(a) * rodLen, pivotV + cos(a) * rodLen, 0.015f)
        if (i == 0) arcPath.moveTo(p.x, p.y) else arcPath.lineTo(p.x, p.y)
    }
    drawPath(
        arcPath,
        color = if (engine.escapementDriveOn) palette.signalOrange.copy(alpha = 0.55f) else palette.inkSubtle.copy(alpha = 0.38f),
        style = Stroke(width = 3.0f, cap = StrokeCap.Round)
    )
    // Scale ticks along arc
    for (i in -4..4) {
        val a = i * 0.22f
        val p1 = pt(pivotU + sin(a) * (rodLen - 0.06f), pivotV + cos(a) * (rodLen - 0.06f), 0.018f)
        val p2 = pt(pivotU + sin(a) * (rodLen + 0.05f), pivotV + cos(a) * (rodLen + 0.05f), 0.018f)
        drawLine(
            color = if (i == 0) palette.signalOrange else palette.inkSubtle.copy(alpha = 0.6f),
            start = p1,
            end = p2,
            strokeWidth = if (i == 0) 2.6f else 1.4f
        )
    }

    // Pendulum rod & heavy brushed-brass bob
    val bobU = pivotU + sin(engine.pendulumAngle) * rodLen
    val bobV = pivotV + cos(engine.pendulumAngle) * rodLen
    // Shadow
    drawLine(
        color = Color.Black.copy(alpha = 0.45f),
        start = pt(pivotU + 0.03f, pivotV + 0.03f, 0.015f),
        end = pt(bobU + 0.04f, bobV + 0.04f, 0.015f),
        strokeWidth = 5.0f,
        cap = StrokeCap.Round
    )
    // Rod
    drawLine(
        color = palette.brushedMetal,
        start = pt(pivotU, pivotV, 0.085f),
        end = pt(bobU, bobV, 0.095f),
        strokeWidth = 4.6f,
        cap = StrokeCap.Round
    )
    // Top pivot bearing & hairspring ring
    drawProjectedDisc(pt, pivotU, pivotV, 0.11f, 0.095f, 20, palette.brassAccent)
    drawProjectedDisc(pt, pivotU, pivotV, 0.045f, 0.11f, 14, palette.recessDeep)

    // Heavy extruded bob
    drawProjectedDisc(pt, bobU, bobV, 0.165f, 0.03f, 24, palette.recessMid)
    drawProjectedDisc(pt, bobU, bobV, 0.158f, 0.125f, 24, lerp(palette.brassAccent, Color.White, shade * 0.25f))
    drawProjectedDisc(pt, bobU, bobV, 0.072f, 0.138f, 18, palette.signalOrange)

    // Bottom Escapement Drive (Breathing Cadence) Switch Pill
    val btnColor = if (engine.escapementDriveOn) palette.signalOrange else palette.slateKey
    drawProjectedQuad(pt, -0.58f, 0.58f, 0.58f, 0.80f, 0.015f, palette.recessDeep)
    drawProjectedQuad(pt, -0.54f, 0.60f, 0.54f, 0.78f, if (engine.escapementDriveOn) 0.065f else 0.10f, btnColor)
    // Status LED on left of pill
    val ledP = pt(-0.38f, 0.69f, 0.108f)
    drawCircle(
        color = if (engine.escapementDriveOn) Color.White else palette.inkSubtle,
        radius = 4.5f,
        center = ledP
    )
    // Breathing rhythm wave line inside pill
    val wavePath = Path()
    for (i in 0..16) {
        val t = i / 16f
        val wu = -0.22f + t * 0.64f
        val wv = 0.69f + sin((t * 2f * PI).toFloat() + engine.breathPhaseSec * 2f) * 0.038f
        val wp = pt(wu, wv, 0.108f)
        if (i == 0) wavePath.moveTo(wp.x, wp.y) else wavePath.lineTo(wp.x, wp.y)
    }
    drawPath(wavePath, color = Color.White.copy(alpha = 0.90f), style = Stroke(width = 2.4f, cap = StrokeCap.Round))
}

// -----------------------------------------------------------------------------
// 3D Projected Primitive Helpers (Disc, Ring, Quad, 7-Segment Vector Digits)
// -----------------------------------------------------------------------------

internal fun DrawScope.drawProjectedDisc(
    pt: ProjectFn,
    cu: Float,
    cv: Float,
    radius: Float,
    extrude: Float,
    segments: Int,
    color: Color
) {
    val path = Path()
    for (i in 0 until segments) {
        val a = (i * 2.0 * PI / segments).toFloat()
        val p = pt(cu + cos(a) * radius, cv + sin(a) * radius, extrude)
        if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
    }
    path.close()
    drawPath(path, color = color, style = Fill)
}

internal fun DrawScope.drawProjectedRing(
    pt: ProjectFn,
    cu: Float,
    cv: Float,
    radius: Float,
    extrude: Float,
    segments: Int,
    color: Color,
    strokeWidth: Float
) {
    val path = Path()
    for (i in 0 until segments) {
        val a = (i * 2.0 * PI / segments).toFloat()
        val p = pt(cu + cos(a) * radius, cv + sin(a) * radius, extrude)
        if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
    }
    path.close()
    drawPath(path, color = color, style = Stroke(width = strokeWidth, join = StrokeJoin.Round))
}

internal fun DrawScope.drawProjectedQuad(
    pt: ProjectFn,
    uMin: Float,
    vMin: Float,
    uMax: Float,
    vMax: Float,
    extrude: Float,
    color: Color
) {
    val p0 = pt(uMin, vMin, extrude)
    val p1 = pt(uMax, vMin, extrude)
    val p2 = pt(uMax, vMax, extrude)
    val p3 = pt(uMin, vMax, extrude)
    val path = Path().apply {
        moveTo(p0.x, p0.y)
        lineTo(p1.x, p1.y)
        lineTo(p2.x, p2.y)
        lineTo(p3.x, p3.y)
        close()
    }
    drawPath(path, color = color)
}

internal fun DrawScope.drawProjectedQuadStroke(
    pt: ProjectFn,
    uMin: Float,
    vMin: Float,
    uMax: Float,
    vMax: Float,
    extrude: Float,
    color: Color,
    strokeWidth: Float
) {
    val p0 = pt(uMin, vMin, extrude)
    val p1 = pt(uMax, vMin, extrude)
    val p2 = pt(uMax, vMax, extrude)
    val p3 = pt(uMin, vMax, extrude)
    val path = Path().apply {
        moveTo(p0.x, p0.y)
        lineTo(p1.x, p1.y)
        lineTo(p2.x, p2.y)
        lineTo(p3.x, p3.y)
        close()
    }
    drawPath(path, color = color, style = Stroke(width = strokeWidth, join = StrokeJoin.Round))
}

/**
 * Draws crisp Braun geometric 7-segment numerals directly in 3D UV space so digits
 * warp and foreshorten faithfully with the 3D monolith perspective.
 */
internal fun DrawScope.draw3DSevenSegmentDigit(
    pt: ProjectFn,
    digit: Int,
    cu: Float,
    cv: Float,
    halfW: Float,
    halfH: Float,
    extrude: Float,
    color: Color
) {
    // Bitmask: 0=top, 1=topRight, 2=botRight, 3=bottom, 4=botLeft, 5=topLeft, 6=mid
    val mask = when (digit.coerceIn(0, 9)) {
        0 -> 0b0111111
        1 -> 0b0000110
        2 -> 0b1011011
        3 -> 0b1001111
        4 -> 0b1100110
        5 -> 0b1101101
        6 -> 0b1111101
        7 -> 0b0000111
        8 -> 0b1111111
        else -> 0b1101111
    }
    val l = cu - halfW
    val r = cu + halfW
    val t = cv - halfH
    val m = cv
    val b = cv + halfH
    val pad = 0.012f
    val strokeW = 3.2f

    fun seg(bit: Int, u1: Float, v1: Float, u2: Float, v2: Float) {
        val active = (mask and (1 shl bit)) != 0
        drawLine(
            color = if (active) color else color.copy(alpha = 0.11f),
            start = pt(u1, v1, extrude),
            end = pt(u2, v2, extrude),
            strokeWidth = strokeW,
            cap = StrokeCap.Round
        )
    }

    seg(0, l + pad, t, r - pad, t)
    seg(1, r, t + pad, r, m - pad)
    seg(2, r, m + pad, r, b - pad)
    seg(3, l + pad, b, r - pad, b)
    seg(4, l, m + pad, l, b - pad)
    seg(5, l, t + pad, l, m - pad)
    seg(6, l + pad, m, r - pad, m)
}
