package com.example.ui.fidget.builder

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

internal data class WorkbenchPalette(
    val boardBg: Color,
    val boardRim: Color,
    val pegDot: Color,
    val steelLight: Color,
    val steelMid: Color,
    val steelDark: Color,
    val brass: Color,
    val orange: Color,
    val yellow: Color,
    val olive: Color,
    val slate: Color,
    val recess: Color,
    val ledOn: Color
) {
    companion object {
        fun forTheme(isDark: Boolean, orange: Color): WorkbenchPalette = if (isDark) {
            WorkbenchPalette(
                boardBg = Color(0xFF171A1F),
                boardRim = Color(0xFF333942),
                pegDot = Color(0xFF474E5B),
                steelLight = Color(0xFFD8DEE8),
                steelMid = Color(0xFF8A94A3),
                steelDark = Color(0xFF3B414C),
                brass = Color(0xFFD9A648),
                orange = orange,
                yellow = Color(0xFFE9B93B),
                olive = Color(0xFF5D8A6B),
                slate = Color(0xFF454C56),
                recess = Color(0xFF0C0E12),
                ledOn = Color(0xFF4ADE80)
            )
        } else {
            WorkbenchPalette(
                boardBg = Color(0xFFEDEAE2),
                boardRim = Color(0xFFC4BFB4),
                pegDot = Color(0xFFB3AEA2),
                steelLight = Color(0xFFF3F5F8),
                steelMid = Color(0xFFA0A7B2),
                steelDark = Color(0xFF565D68),
                brass = Color(0xFFC59338),
                orange = orange,
                yellow = Color(0xFFE0A419),
                olive = Color(0xFF4D6F57),
                slate = Color(0xFF3E444D),
                recess = Color(0xFF23262C),
                ledOn = Color(0xFF22C55E)
            )
        }
    }

    fun accentColor(index: Int): Color = when (index.mod(5)) {
        0 -> orange
        1 -> brass
        2 -> olive
        3 -> yellow
        else -> slate
    }
}

/**
 * Renders the complete Braun / Dieter Rams Mechanical Workbench pegboard, links, springs,
 * crank rods, signal conduits, meshed gears, levers, pistons, buttons, switches, bells, and balls.
 */
internal fun DrawScope.drawMechWorkbench(
    world: MechPhysicsWorld,
    palette: WorkbenchPalette,
    selectedPartId: String?,
    pendingLinkFromId: String?,
    pendingLinkType: MechLinkType?,
    isDark: Boolean
) {
    val w = size.width
    val h = size.height
    val unit = minOf(w, h)
    val boardLeft = (w - unit) * 0.5f
    val boardTop = (h - unit) * 0.5f

    fun toPx(wx: Float, wy: Float): Offset = Offset(boardLeft + wx * unit, boardTop + wy * unit)
    fun lenPx(wl: Float): Float = wl * unit

    // 1. Machined Braun Chassis Pegboard Plate
    drawRoundRect(
        color = palette.boardBg,
        topLeft = Offset(boardLeft, boardTop),
        size = Size(unit, unit),
        cornerRadius = CornerRadius(24f, 24f)
    )
    drawRoundRect(
        color = palette.boardRim,
        topLeft = Offset(boardLeft, boardTop),
        size = Size(unit, unit),
        cornerRadius = CornerRadius(24f, 24f),
        style = Stroke(width = 3.0f)
    )

    // Precision Pegboard Grid Holes (brighter in Montage/Build mode)
    val gridAlpha = if (world.isPlayMode) (if (isDark) 0.22f else 0.30f) else (if (isDark) 0.52f else 0.62f)
    val gridSteps = 12
    for (gx in 1 until gridSteps) {
        for (gy in 1 until gridSteps) {
            val fx = gx.toFloat() / gridSteps
            val fy = gy.toFloat() / gridSteps
            val isMajor = gx % 3 == 0 && gy % 3 == 0
            drawCircle(
                color = palette.pegDot.copy(alpha = if (isMajor) gridAlpha * 1.35f else gridAlpha),
                radius = if (isMajor) 2.6f else 1.5f,
                center = toPx(fx, fy)
            )
        }
    }

    // Gravity direction subtle vector indicator in corner when Tilt Gravity is enabled
    if (world.useTiltGravity && world.isPlayMode) {
        val gCenter = toPx(0.92f, 0.08f)
        val gMag = hypot(world.gravityX, world.gravityY).coerceAtLeast(0.1f)
        val gx = (world.gravityX / gMag) * lenPx(0.032f)
        val gy = (world.gravityY / gMag) * lenPx(0.032f)
        drawCircle(color = palette.recess.copy(alpha = 0.55f), radius = lenPx(0.038f), center = gCenter)
        drawLine(
            color = palette.orange,
            start = gCenter,
            end = Offset(gCenter.x + gx, gCenter.y + gy),
            strokeWidth = 3.2f,
            cap = StrokeCap.Round
        )
    }

    // 2. Render Signal Wires underneath bodies
    for (link in world.links) {
        if (link.spec.type != MechLinkType.SIGNAL_WIRE) continue
        val a = world.bodyById(link.spec.fromId) ?: continue
        val b = world.bodyById(link.spec.toId) ?: continue
        val pA = toPx(a.x, a.y)
        val pB = toPx(b.x, b.y)
        drawLine(
            color = palette.orange.copy(alpha = if (link.signalPulse > 0.05f) 0.95f else 0.50f),
            start = pA,
            end = pB,
            strokeWidth = if (link.signalPulse > 0.05f) 4.2f else 2.6f,
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
        )
        // Traveling luminous trigger impulse bead!
        if (link.signalPulse > 0.02f) {
            val t = (1f - link.signalPulse).coerceIn(0f, 1f)
            val bead = Offset(pA.x + (pB.x - pA.x) * t, pA.y + (pB.y - pA.y) * t)
            drawCircle(color = palette.orange.copy(alpha = 0.35f), radius = 14f, center = bead)
            drawCircle(color = Color.White, radius = 5.5f, center = bead)
        }
    }

    // 3. Highlight Auto-Meshed Gear Engagement Points!
    val meshedPairs = world.findMeshedGearPairs()
    for ((g1, g2) in meshedPairs) {
        val t = g1.spec.radius / (g1.spec.radius + g2.spec.radius)
        val mx = g1.x + (g2.x - g1.x) * t
        val my = g1.y + (g2.y - g1.y) * t
        val mp = toPx(mx, my)
        val spinning = abs(g1.angularVel) > 0.2f || abs(g2.angularVel) > 0.2f
        drawCircle(
            color = (if (spinning) palette.orange else palette.ledOn).copy(alpha = 0.28f),
            radius = lenPx(0.036f),
            center = mp
        )
        drawCircle(
            color = if (spinning) palette.orange else palette.ledOn,
            radius = 4.2f,
            center = mp
        )
    }

    // 4. Render Mechanical Parts (layered: static rails/gears first, then actuators, then dynamic balls on top)
    val sortedBodies = world.bodies.sortedBy {
        when (it.spec.type) {
            MechPartType.RAMP_BEAM, MechPartType.PIN_ANCHOR -> 0
            MechPartType.GEAR_WHEEL -> 1
            MechPartType.BUMPER_BELL, MechPartType.BUTTON, MechPartType.TOGGLE_SWITCH -> 2
            MechPartType.PISTON_PLUNGER, MechPartType.LEVER, MechPartType.PENDULUM_BOB -> 3
            MechPartType.STEEL_BALL -> 4
        }
    }

    for (b in sortedBodies) {
        drawMechBody(b, palette, ::toPx, ::lenPx, isDark)
    }

    // 5. Render Helical Coil Springs & Crank Rods ON TOP of attachment pins so kinematics are crystal clear!
    for (link in world.links) {
        val a = world.bodyById(link.spec.fromId) ?: continue
        val b = world.bodyById(link.spec.toId) ?: continue
        val wA = a.worldAnchor(link.spec.anchorSideFrom)
        val wB = b.worldAnchor(link.spec.anchorSideTo)
        val pA = toPx(wA.first, wA.second)
        val pB = toPx(wB.first, wB.second)

        when (link.spec.type) {
            MechLinkType.SPRING -> {
                val dist = hypot(wB.first - wA.first, wB.second - wA.second)
                val tension = (abs(dist - link.spec.restLength) / 0.14f).coerceIn(0f, 1f)
                val col = lerp(palette.brass, palette.orange, tension)
                draw2DHelicalSpring(pA, pB, coilWidth = lenPx(0.022f), coils = 8, color = col, strokeWidth = 3.4f)
                drawCircle(color = palette.recess, radius = 5.5f, center = pA)
                drawCircle(color = palette.brass, radius = 3.4f, center = pA)
                drawCircle(color = palette.recess, radius = 5.5f, center = pB)
                drawCircle(color = palette.brass, radius = 3.4f, center = pB)
            }
            MechLinkType.CRANK_ROD -> {
                drawLine(color = Color.Black.copy(alpha = 0.35f), start = pA + Offset(2f, 3f), end = pB + Offset(2f, 3f), strokeWidth = 7.0f, cap = StrokeCap.Round)
                drawLine(color = palette.steelLight, start = pA, end = pB, strokeWidth = 5.6f, cap = StrokeCap.Round)
                drawLine(color = palette.steelDark, start = pA, end = pB, strokeWidth = 1.6f, cap = StrokeCap.Round)
                drawCircle(color = palette.orange, radius = 6.0f, center = pA)
                drawCircle(color = palette.recess, radius = 2.6f, center = pA)
                drawCircle(color = palette.brass, radius = 6.0f, center = pB)
                drawCircle(color = palette.recess, radius = 2.6f, center = pB)
            }
            MechLinkType.SIGNAL_WIRE -> Unit
        }
    }

    // 6. Build Mode Selection Reticle & Pending Link Guide
    if (!world.isPlayMode && selectedPartId != null) {
        val sel = world.bodyById(selectedPartId)
        if (sel != null) {
            val c = toPx(sel.x, sel.y)
            val r = lenPx(maxOf(sel.spec.radius, sel.spec.length * 0.45f) + 0.028f)
            drawCircle(
                color = palette.orange,
                radius = r,
                center = c,
                style = Stroke(width = 2.8f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f), 0f))
            )
        }
    }
    if (!world.isPlayMode && pendingLinkFromId != null && pendingLinkType != null) {
        val src = world.bodyById(pendingLinkFromId)
        if (src != null) {
            val sc = toPx(src.x, src.y)
            drawCircle(color = palette.orange.copy(alpha = 0.25f), radius = lenPx(0.09f), center = sc)
            // Highlight all other bodies as valid connection targets
            for (b in world.bodies) {
                if (b.spec.id == pendingLinkFromId) continue
                drawCircle(
                    color = palette.ledOn.copy(alpha = 0.72f),
                    radius = lenPx(b.spec.radius + 0.022f),
                    center = toPx(b.x, b.y),
                    style = Stroke(width = 2.4f)
                )
            }
        }
    }
}

private fun DrawScope.drawMechBody(
    b: MechBody,
    palette: WorkbenchPalette,
    toPx: (Float, Float) -> Offset,
    lenPx: (Float) -> Float,
    isDark: Boolean
) {
    val c = toPx(b.x, b.y)
    val accent = palette.accentColor(b.spec.accentIndex)

    when (b.spec.type) {
        MechPartType.RAMP_BEAM -> {
            val (p1w, p2w) = b.segmentEndpoints()
            val p1 = toPx(p1w.first, p1w.second)
            val p2 = toPx(p2w.first, p2w.second)
            val thick = lenPx(b.spec.radius * 2f).coerceAtLeast(10f)
            drawLine(Color.Black.copy(alpha = 0.28f), p1 + Offset(2f, 4f), p2 + Offset(2f, 4f), strokeWidth = thick, cap = StrokeCap.Round)
            drawLine(palette.slate, p1, p2, strokeWidth = thick, cap = StrokeCap.Round)
            drawLine(palette.steelLight.copy(alpha = 0.55f), p1, p2, strokeWidth = thick * 0.34f, cap = StrokeCap.Round)
            // End brass rivets
            drawCircle(palette.brass, radius = thick * 0.24f, center = p1)
            drawCircle(palette.brass, radius = thick * 0.24f, center = p2)
        }

        MechPartType.PIN_ANCHOR -> {
            val r = lenPx(b.spec.radius)
            drawCircle(Color.Black.copy(alpha = 0.32f), radius = r, center = c + Offset(2f, 3f))
            drawCircle(palette.brass, radius = r, center = c)
            drawCircle(palette.recess, radius = r * 0.45f, center = c)
            drawLine(palette.steelLight, c - Offset(r * 0.5f, 0f), c + Offset(r * 0.5f, 0f), strokeWidth = 2.2f, cap = StrokeCap.Round)
        }

        MechPartType.GEAR_WHEEL -> {
            val outerR = lenPx(b.spec.radius)
            val innerR = outerR * 0.80f
            val teeth = 12
            val steps = teeth * 4
            val path = Path()
            for (i in 0 until steps) {
                val a = b.angle + (i * 2.0 * PI / steps).toFloat()
                val phase = i % 4
                val rr = if (phase == 1 || phase == 2) outerR else innerR
                val px = c.x + cos(a) * rr
                val py = c.y + sin(a) * rr
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            drawPath(path, color = lerp(accent, palette.steelLight, 0.25f))
            drawPath(path, color = Color.White.copy(alpha = 0.32f), style = Stroke(width = 1.6f))
            // 4 mechanical lightening cutouts
            for (s in 0 until 4) {
                val sa = b.angle + (s * PI / 2.0).toFloat()
                drawCircle(
                    color = palette.boardBg,
                    radius = innerR * 0.22f,
                    center = Offset(c.x + cos(sa) * innerR * 0.54f, c.y + sin(sa) * innerR * 0.54f)
                )
            }
            // Crank pin stud
            val crank = b.worldAnchor()
            drawCircle(color = palette.orange, radius = outerR * 0.12f, center = toPx(crank.first, crank.second))
            // Center axle + motor status LED
            drawCircle(color = palette.recess, radius = innerR * 0.30f, center = c)
            drawCircle(
                color = if (b.motorRunning) palette.ledOn else palette.steelMid,
                radius = innerR * 0.14f,
                center = c
            )
        }

        MechPartType.LEVER -> {
            val (p1w, p2w) = b.segmentEndpoints()
            val p1 = toPx(p1w.first, p1w.second)
            val p2 = toPx(p2w.first, p2w.second)
            val thick = lenPx(b.spec.radius * 1.9f).coerceAtLeast(12f)
            drawLine(Color.Black.copy(alpha = 0.30f), p1 + Offset(2f, 4f), p2 + Offset(2f, 4f), strokeWidth = thick, cap = StrokeCap.Round)
            drawLine(palette.brass, p1, p2, strokeWidth = thick, cap = StrokeCap.Round)
            drawLine(palette.steelLight.copy(alpha = 0.72f), p1, p2, strokeWidth = thick * 0.40f, cap = StrokeCap.Round)
            // Tactile end bumper tips
            drawCircle(palette.orange, radius = thick * 0.45f, center = p1)
            drawCircle(palette.orange, radius = thick * 0.45f, center = p2)
            // Center heavy brass fulcrum bearing
            drawCircle(palette.recess, radius = thick * 0.72f, center = c)
            drawCircle(palette.steelLight, radius = thick * 0.42f, center = c)
            drawCircle(palette.orange, radius = thick * 0.18f, center = c)
        }

        MechPartType.PISTON_PLUNGER -> {
            val r = lenPx(b.spec.radius)
            val len = lenPx(b.spec.length)
            val dirX = cos(b.angle)
            val dirY = sin(b.angle)
            val base = Offset(c.x - dirX * len * 0.45f, c.y - dirY * len * 0.45f)
            val tipDist = len * (0.48f - b.pistonPull * 0.34f + b.pistonStrikeFlash * 0.18f)
            val tip = Offset(c.x + dirX * tipDist, c.y + dirY * tipDist)

            // Recessed cylinder barrel
            drawLine(palette.recess, base, c + Offset(dirX * len * 0.18f, dirY * len * 0.18f), strokeWidth = r * 1.35f, cap = StrokeCap.Round)
            // Exposed internal coil spring between base and striker head
            draw2DHelicalSpring(
                start = base,
                end = tip,
                coilWidth = r * 0.48f,
                coils = 6,
                color = lerp(palette.brass, palette.orange, b.pistonPull),
                strokeWidth = 3.2f
            )
            // Striker head plate (perpendicular to barrel)
            val px = -dirY * r * 0.65f
            val py = dirX * r * 0.65f
            drawLine(
                color = if (b.pistonStrikeFlash > 0.1f) Color(0xFFFFF3B0) else palette.orange,
                start = Offset(tip.x - px, tip.y - py),
                end = Offset(tip.x + px, tip.y + py),
                strokeWidth = 9.0f,
                cap = StrokeCap.Round
            )
            // Mounting collar
            drawCircle(palette.steelMid, radius = r * 0.42f, center = base)
        }

        MechPartType.PENDULUM_BOB -> {
            val bobW = b.worldAnchor()
            val bob = toPx(bobW.first, bobW.second)
            val r = lenPx(b.spec.radius)
            // Pivot bearing + connecting rod
            drawLine(Color.Black.copy(alpha = 0.25f), c + Offset(2f, 3f), bob + Offset(2f, 3f), strokeWidth = 5f, cap = StrokeCap.Round)
            drawLine(palette.steelLight, c, bob, strokeWidth = 4.5f, cap = StrokeCap.Round)
            drawCircle(palette.recess, radius = r * 0.42f, center = c)
            drawCircle(palette.brass, radius = r * 0.24f, center = c)
            // Heavy cylindrical brass bob
            drawCircle(Color.Black.copy(alpha = 0.35f), radius = r, center = bob + Offset(2f, 4f))
            drawCircle(palette.brass, radius = r, center = bob)
            drawCircle(palette.orange, radius = r * 0.42f, center = bob)
        }

        MechPartType.BUTTON -> {
            val r = lenPx(b.spec.radius)
            val travel = b.pressedDepth * 4.5f
            // Recessed ET66 socket
            drawCircle(palette.recess, radius = r * 1.12f, center = c)
            if (b.pressedDepth > 0.1f) {
                drawCircle(accent.copy(alpha = b.pressedDepth * 0.38f), radius = r * 1.48f, center = c)
            }
            // Cylindrical Braun button cap
            val capCenter = c + Offset(0f, travel)
            drawCircle(lerp(accent, Color.Black, 0.35f), radius = r * 0.94f, center = c + Offset(0f, 3.5f))
            drawCircle(accent, radius = r * 0.92f, center = capCenter)
            // Concave finger dimple
            drawCircle(lerp(accent, Color.Black, 0.16f), radius = r * 0.56f, center = capCenter)
            drawCircle(Color.White.copy(alpha = 0.35f), radius = r * 0.88f, center = capCenter, style = Stroke(width = 1.8f))
        }

        MechPartType.TOGGLE_SWITCH -> {
            val r = lenPx(b.spec.radius)
            val boxW = r * 1.25f
            val boxH = r * 1.85f
            drawRoundRect(
                color = palette.recess,
                topLeft = Offset(c.x - boxW * 0.5f, c.y - boxH * 0.5f),
                size = Size(boxW, boxH),
                cornerRadius = CornerRadius(10f, 10f)
            )
            // Status LED at top
            drawCircle(
                color = if (b.switchOn) palette.ledOn else palette.steelDark,
                radius = r * 0.18f,
                center = Offset(c.x, c.y - boxH * 0.34f)
            )
            // Sliding Bakelite Rocker Bat
            val batY = c.y + (0.20f - b.switchAnim * 0.36f) * boxH
            val batH = boxH * 0.42f
            drawRoundRect(
                color = if (b.switchOn) palette.orange else palette.olive,
                topLeft = Offset(c.x - boxW * 0.38f, batY - batH * 0.5f),
                size = Size(boxW * 0.76f, batH),
                cornerRadius = CornerRadius(6f, 6f)
            )
            drawLine(
                color = Color.White.copy(alpha = 0.45f),
                start = Offset(c.x - boxW * 0.24f, batY),
                end = Offset(c.x + boxW * 0.24f, batY),
                strokeWidth = 2.4f,
                cap = StrokeCap.Round
            )
        }

        MechPartType.BUMPER_BELL -> {
            val r = lenPx(b.spec.radius)
            if (b.bellGlow > 0.04f) {
                drawCircle(palette.orange.copy(alpha = b.bellGlow * 0.42f), radius = r * (1.25f + b.bellGlow * 0.55f), center = c)
            }
            drawCircle(Color.Black.copy(alpha = 0.35f), radius = r, center = c + Offset(2f, 4f))
            drawCircle(palette.steelLight, radius = r, center = c)
            drawCircle(lerp(accent, Color.White, b.bellGlow * 0.65f), radius = r * 0.78f, center = c)
            drawCircle(palette.recess, radius = r * 0.30f, center = c)
            drawCircle(palette.brass, radius = r * 0.14f, center = c)
        }

        MechPartType.STEEL_BALL -> {
            val r = lenPx(b.spec.radius)
            drawCircle(Color.Black.copy(alpha = if (isDark) 0.52f else 0.30f), radius = r * 0.96f, center = c + Offset(3f, 4f))
            val specOffset = Offset(c.x - r * 0.34f, c.y - r * 0.34f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White, Color(0xFFDDE3EC), Color(0xFF7B8594), Color(0xFF2B313B)),
                    center = specOffset,
                    radius = r * 1.45f
                ),
                radius = r,
                center = c
            )
            // Subtle accent equatorial dot so spin is visually palpable!
            val dotX = c.x + cos(b.angle) * r * 0.48f
            val dotY = c.y + sin(b.angle) * r * 0.48f
            drawCircle(color = accent.copy(alpha = 0.85f), radius = r * 0.18f, center = Offset(dotX, dotY))
        }
    }
}

private fun DrawScope.draw2DHelicalSpring(
    start: Offset,
    end: Offset,
    coilWidth: Float,
    coils: Int,
    color: Color,
    strokeWidth: Float
) {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val len = hypot(dx, dy)
    if (len < 6f) return
    val ux = dx / len
    val uy = dy / len
    val nx = -uy
    val ny = ux

    val steps = coils * 2
    val path = Path()
    path.moveTo(start.x, start.y)
    for (i in 1 until steps) {
        val t = i.toFloat() / steps
        val side = if (i % 2 == 1) 1f else -1f
        val px = start.x + dx * t + nx * side * coilWidth
        val py = start.y + dy * t + ny * side * coilWidth
        path.lineTo(px, py)
    }
    path.lineTo(end.x, end.y)
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}
