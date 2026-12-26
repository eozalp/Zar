package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZarVisualStyle
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Built-in Home Widget 1: Braun Mini Fidget Deck & M-01 Launcher.
 * Interactive knurled thumb-wheel, 3 tactile Braun LED switches, ET66 clicker counter,
 * and a 1-tap shortcut straight into the full 3D ZAR M-01 Monolith.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BuiltInBraunFidgetMiniWidget(
    hapticEnabled: Boolean,
    isEditing: Boolean,
    onOpenFidget: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visualStyle = LocalZarVisualStyle.current
    val isDark = visualStyle.isDark
    val signalOrange = braunSignalOrange()
    val haptics = rememberZarHaptics(hapticEnabled)

    val switches = remember { mutableStateListOf(true, false, true) }
    var clicks by remember { mutableIntStateOf(0) }
    var wheelPhase by remember { mutableFloatStateOf(0f) }
    var wheelTickAccum by remember { mutableFloatStateOf(0f) }

    val cardBg = if (isDark) Color(0xFF1A1D22).copy(alpha = 0.90f) else Color(0xFFF6F4EE).copy(alpha = 0.94f)
    val slotBg = if (isDark) Color(0xFF101216) else Color(0xFFE5E1D8)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxSize()
            .combinedClickable(
                onClick = {},
                onLongClick = onLongPress
            )
            .testTag("widget_braun_fidget_mini")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar: model stamp + 3 switches + M-01 3B launch chip
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "ZAR · M-01",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.7.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = clicks.toString().padStart(4, '0'),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = signalOrange
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = signalOrange,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = !isEditing) {
                            haptics.ratchetClunk(1.1f)
                            onOpenFidget()
                        }
                        .testTag("widget_fidget_open_3d")
                        .semantics { contentDescription = "3B M-01 Fidget ekranını aç" }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "3B AÇ",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            ),
                            color = Color.White
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }

            // Middle/Bottom: 3 Tactile Switches + ET66 Clicker + Knurled Mini Flywheel
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val swAccents = listOf(signalOrange, Color(0xFF4D6F57), Color(0xFFE0A419))
                switches.forEachIndexed { idx, isOn ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isOn) swAccents[idx] else slotBg,
                        border = BorderStroke(0.75.dp, borderColor),
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = !isEditing) {
                                val next = !isOn
                                switches[idx] = next
                                clicks = (clicks + 1) % 10000
                                if (next) haptics.switchOn() else haptics.switchOff()
                            }
                            .testTag("widget_mini_switch_$idx")
                            .semantics { contentDescription = "Mini şalter ${idx + 1}" }
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (isOn) Color.White else MaterialTheme.colorScheme.outlineVariant)
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = if (isOn) "ON" else "OFF",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (isOn) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Knurled horizontal fidget thumb-wheel
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(slotBg)
                        .pointerInput(isEditing) {
                            if (isEditing) return@pointerInput
                            detectHorizontalDragGestures { change, dragAmount ->
                                change.consume()
                                wheelPhase = (wheelPhase + dragAmount) % 24f
                                wheelTickAccum += dragAmount
                                if (abs(wheelTickAccum) >= 22f) {
                                    wheelTickAccum = 0f
                                    clicks = (clicks + 1) % 10000
                                    haptics.tickPitched(0.95f + (clicks % 6) * 0.05f)
                                }
                            }
                        }
                        .clickable(enabled = !isEditing) {
                            clicks = (clicks + 1) % 10000
                            haptics.tapeKey()
                        }
                        .testTag("widget_mini_flywheel")
                        .semantics { contentDescription = "Mini volan tekeri" }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val sp = 14f
                        val count = (size.width / sp).toInt() + 2
                        val startX = wheelPhase % sp
                        val tickC = if (isDark) Color(0xFF7A828F) else Color(0xFF6B675E)
                        for (i in -1..count) {
                            val x = startX + i * sp
                            if (x in 8f..(size.width - 8f)) {
                                val h = if (i % 3 == 0) size.height * 0.50f else size.height * 0.30f
                                drawLine(
                                    color = tickC.copy(alpha = 0.72f),
                                    start = Offset(x, size.height * 0.5f - h * 0.5f),
                                    end = Offset(x, size.height * 0.5f + h * 0.5f),
                                    strokeWidth = if (i % 3 == 0) 2.4f else 1.4f,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                        drawLine(
                            color = signalOrange,
                            start = Offset(size.width * 0.5f, 6f),
                            end = Offset(size.width * 0.5f, size.height - 6f),
                            strokeWidth = 3f,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }
        }
    }
}

/**
 * Built-in Home Widget 2: Braun Dual Dice & Decision Oracle.
 * Tap to tumble two tactile Braun Bakelite dice (Orange & Bone) with spring physics + clack audio,
 * or flip the mechanical EVET / HAYIR / HEMEN / BEKLE decision tumbler.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BuiltInBraunDiceWidget(
    hapticEnabled: Boolean,
    isEditing: Boolean,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visualStyle = LocalZarVisualStyle.current
    val isDark = visualStyle.isDark
    val signalOrange = braunSignalOrange()
    val haptics = rememberZarHaptics(hapticEnabled)

    var die1 by remember { mutableIntStateOf(5) }
    var die2 by remember { mutableIntStateOf(6) }
    var rollNonce by remember { mutableIntStateOf(0) }
    var isRolling by remember { mutableStateOf(false) }
    var oracleIndex by remember { mutableIntStateOf(0) }
    val oracleLabels = remember { listOf("EVET", "HAYIR", "HEMEN YAP", "BEKLE", "KESİNLİKLE", "PAS GEÇ") }

    LaunchedEffect(rollNonce) {
        if (rollNonce == 0) return@LaunchedEffect
        isRolling = true
        repeat(6) { step ->
            die1 = Random.nextInt(1, 7)
            die2 = Random.nextInt(1, 7)
            haptics.diceClack(0.90f + step * 0.05f)
            delay(55L)
        }
        haptics.ratchetClunk(1.08f)
        isRolling = false
    }

    val bounceScale by animateFloatAsState(
        targetValue = if (isRolling) 0.90f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "dice_bounce"
    )

    val cardBg = if (isDark) Color(0xFF1A1D22).copy(alpha = 0.90f) else Color(0xFFF6F4EE).copy(alpha = 0.94f)
    val feltBg = Color(0xFF1F3327)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxSize()
            .combinedClickable(
                onClick = { if (!isEditing) rollNonce += 1 },
                onLongClick = onLongPress
            )
            .testTag("widget_braun_dice")
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Felt Shaker Tray with 2 Tactile Braun Dice
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = feltBg,
                border = BorderStroke(1.dp, Color(0xFFC59338).copy(alpha = 0.45f)),
                modifier = Modifier
                    .weight(1.25f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = !isEditing) { rollNonce += 1 }
                    .testTag("widget_dice_roll_area")
                    .semantics { contentDescription = "Braun çift zar at, toplam ${die1 + die2}" }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = bounceScale
                            scaleY = bounceScale
                        }
                        .padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BraunDieFaceView(value = die1, bg = signalOrange, pip = Color(0xFFFAF8F4), modifier = Modifier.size(52.dp))
                    BraunDieFaceView(value = die2, bg = Color(0xFFF3EFE6), pip = Color(0xFF1D2025), modifier = Modifier.size(52.dp))
                }
            }

            // Right: Sum readout + Mechanical Decision Oracle Flipper
            Column(
                modifier = Modifier
                    .weight(0.95f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Casino,
                        contentDescription = null,
                        tint = signalOrange,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Σ ${die1 + die2}",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                // Decision Tumbler Button (>= 48dp touch target)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isDark) Color(0xFF282C34) else Color(0xFFE7E3DA),
                    border = BorderStroke(0.75.dp, borderColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = !isEditing) {
                            oracleIndex = Random.nextInt(oracleLabels.size)
                            haptics.switchOn()
                        }
                        .testTag("widget_dice_oracle_btn")
                        .semantics { contentDescription = "Karar çarkını çevir: ${oracleLabels[oracleIndex]}" }
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "KARAR",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 8.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = oracleLabels[oracleIndex],
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            ),
                            color = signalOrange,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BraunDieFaceView(
    value: Int,
    bg: Color,
    pip: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.28f),
            topLeft = Offset(3f, 4f),
            size = Size(size.width - 3f, size.height - 3f),
            cornerRadius = CornerRadius(12.dp.toPx())
        )
        drawRoundRect(
            color = bg,
            topLeft = Offset.Zero,
            size = Size(size.width - 3f, size.height - 3f),
            cornerRadius = CornerRadius(12.dp.toPx())
        )
        val cx = (size.width - 3f) * 0.5f
        val cy = (size.height - 3f) * 0.5f
        val off = size.width * 0.23f
        val r = size.width * 0.085f
        val pts = when (value.coerceIn(1, 6)) {
            1 -> listOf(Offset(cx, cy))
            2 -> listOf(Offset(cx - off, cy - off), Offset(cx + off, cy + off))
            3 -> listOf(Offset(cx - off, cy - off), Offset(cx, cy), Offset(cx + off, cy + off))
            4 -> listOf(Offset(cx - off, cy - off), Offset(cx + off, cy - off), Offset(cx - off, cy + off), Offset(cx + off, cy + off))
            5 -> listOf(Offset(cx - off, cy - off), Offset(cx + off, cy - off), Offset(cx, cy), Offset(cx - off, cy + off), Offset(cx + off, cy + off))
            else -> listOf(Offset(cx - off, cy - off), Offset(cx + off, cy - off), Offset(cx - off, cy), Offset(cx + off, cy), Offset(cx - off, cy + off), Offset(cx + off, cy + off))
        }
        pts.forEach { drawCircle(color = pip, radius = r, center = it) }
    }
}

/**
 * Built-in Home Widget 3: Braun AB1 Analog Pomodoro & 4-4-4-4 Breathing Timer.
 * Classic Dieter Rams circular clock dial with yellow-tipped sweeping hand, quick 5m/15m/25m/NEFES
 * presets, and tactile mechanical transport keys right on the Home screen.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BuiltInBraunTimerWidget(
    hapticEnabled: Boolean,
    isEditing: Boolean,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visualStyle = LocalZarVisualStyle.current
    val isDark = visualStyle.isDark
    val signalOrange = braunSignalOrange()
    val haptics = rememberZarHaptics(hapticEnabled)

    var isBreathMode by remember { mutableStateOf(false) }
    var totalSeconds by remember { mutableIntStateOf(15 * 60) }
    var remainingSeconds by remember { mutableIntStateOf(15 * 60) }
    var breathTickSec by remember { mutableIntStateOf(0) }
    var isRunning by remember { mutableStateOf(false) }

    LaunchedEffect(isRunning, isBreathMode) {
        while (isRunning) {
            delay(1000L)
            if (isBreathMode) {
                breathTickSec = (breathTickSec + 1) % 16
                if (breathTickSec % 4 == 0) {
                    haptics.tickPitched(if (breathTickSec == 0) 1.15f else 0.92f)
                }
            } else if (remainingSeconds > 0) {
                remainingSeconds -= 1
                if (remainingSeconds == 0) {
                    isRunning = false
                    haptics.overdriveChime()
                }
            } else {
                isRunning = false
            }
        }
    }

    val cardBg = if (isDark) Color(0xFF1A1D22).copy(alpha = 0.90f) else Color(0xFFF6F4EE).copy(alpha = 0.94f)
    val slotBg = if (isDark) Color(0xFF101216) else Color(0xFFE5E1D8)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f)

    val progress = if (isBreathMode) {
        (breathTickSec % 4) / 4f
    } else if (totalSeconds > 0) {
        (remainingSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val breathPhaseLabel = when (breathTickSec / 4) {
        0 -> "NEFES AL"
        1 -> "TUT"
        2 -> "YAVAŞ VER"
        else -> "BEKLE"
    }

    val formattedTime = if (isBreathMode) {
        "0${4 - (breathTickSec % 4)}"
    } else {
        val m = remainingSeconds / 60
        val s = remainingSeconds % 60
        "${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxSize()
            .combinedClickable(onClick = {}, onLongClick = onLongPress)
            .testTag("widget_braun_timer")
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Braun AB1 Analog Dial
            Box(
                modifier = Modifier
                    .size(106.dp)
                    .clip(CircleShape)
                    .clickable(enabled = !isEditing) {
                        isRunning = !isRunning
                        if (isRunning) haptics.switchOn() else haptics.switchOff()
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val r = size.minDimension * 0.46f
                    val center = Offset(size.width * 0.5f, size.height * 0.5f)
                    drawCircle(color = if (isDark) Color(0xFF111317) else Color(0xFF1E2126), radius = r, center = center)

                    // 12 Braun hour/5-min ticks
                    for (i in 0 until 12) {
                        val a = (i * 30.0 - 90.0) * PI / 180.0
                        val rIn = r * if (i % 3 == 0) 0.74f else 0.82f
                        val rOut = r * 0.92f
                        drawLine(
                            color = Color.White.copy(alpha = if (i % 3 == 0) 0.85f else 0.42f),
                            start = Offset(center.x + (cos(a) * rIn).toFloat(), center.y + (sin(a) * rIn).toFloat()),
                            end = Offset(center.x + (cos(a) * rOut).toFloat(), center.y + (sin(a) * rOut).toFloat()),
                            strokeWidth = if (i % 3 == 0) 2.5f else 1.4f,
                            cap = StrokeCap.Round
                        )
                    }

                    // Luminous progress sweep arc
                    drawArc(
                        color = signalOrange,
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        topLeft = Offset(center.x - r * 0.66f, center.y - r * 0.66f),
                        size = Size(r * 1.32f, r * 1.32f),
                        style = Stroke(width = 5f, cap = StrokeCap.Round)
                    )

                    // Iconic Braun yellow-tipped sweeping second/progress hand
                    val handDeg = -90.0 + (360.0 * progress)
                    val handRad = handDeg * PI / 180.0
                    drawLine(
                        color = Color(0xFFE9B93B),
                        start = center,
                        end = Offset(
                            center.x + (cos(handRad) * r * 0.72f).toFloat(),
                            center.y + (sin(handRad) * r * 0.72f).toFloat()
                        ),
                        strokeWidth = 3f,
                        cap = StrokeCap.Round
                    )
                    drawCircle(color = signalOrange, radius = 5f, center = center)
                }
            }

            // Right: Digital readout, preset chips, and start/reset keys
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (isBreathMode) breathPhaseLabel else "BRAUN · AB1",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (isRunning) signalOrange else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formattedTime,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isRunning) signalOrange else slotBg,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !isEditing) {
                                    isRunning = !isRunning
                                    if (isRunning) haptics.switchOn() else haptics.switchOff()
                                }
                                .testTag("widget_timer_play_pause")
                                .semantics { contentDescription = if (isRunning) "Zamanlayıcıyı duraklat" else "Zamanlayıcıyı başlat" }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    tint = if (isRunning) Color.White else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = slotBg,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !isEditing) {
                                    isRunning = false
                                    remainingSeconds = totalSeconds
                                    breathTickSec = 0
                                    haptics.eject()
                                }
                                .testTag("widget_timer_reset")
                                .semantics { contentDescription = "Zamanlayıcıyı sıfırla" }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Preset row: 5d | 15d | 25d | NEFES
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    val presets = listOf("5d" to 300, "15d" to 900, "25d" to 1500)
                    presets.forEach { (lbl, secs) ->
                        val active = !isBreathMode && totalSeconds == secs
                        TimerPresetChip(
                            label = lbl,
                            active = active,
                            accent = signalOrange,
                            slotBg = slotBg,
                            enabled = !isEditing,
                            onClick = {
                                isBreathMode = false
                                isRunning = false
                                totalSeconds = secs
                                remainingSeconds = secs
                                haptics.tick()
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    TimerPresetChip(
                        label = "NEFES",
                        active = isBreathMode,
                        accent = Color(0xFF4D6F57),
                        slotBg = slotBg,
                        enabled = !isEditing,
                        onClick = {
                            isBreathMode = true
                            breathTickSec = 0
                            isRunning = true
                            haptics.switchOn()
                        },
                        modifier = Modifier.weight(1.25f)
                    )
                }
            }
        }
    }
}

@Composable
private fun TimerPresetChip(
    label: String,
    active: Boolean,
    accent: Color,
    slotBg: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (active) accent else slotBg,
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                ),
                color = if (active) Color.White else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/**
 * Built-in Home Widget 4: Braun Mini Pentatonic Synth & Infinite Pop-It Toy.
 * Dual-mode instant enjoyment right on the Home screen: play soothing 7-note Rhodes chimes
 * or pop 6 silicone Braun bubbles with auto-wave reset!
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BuiltInBraunSynthPopWidget(
    hapticEnabled: Boolean,
    isEditing: Boolean,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visualStyle = LocalZarVisualStyle.current
    val isDark = visualStyle.isDark
    val signalOrange = braunSignalOrange()
    val haptics = rememberZarHaptics(hapticEnabled)

    var isPopMode by remember { mutableStateOf(false) }
    var lastNoteIdx by remember { mutableIntStateOf(-1) }
    val bubbles = remember { mutableStateListOf(false, false, false, false, false, false) }
    var popClearNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(popClearNonce) {
        if (popClearNonce == 0) return@LaunchedEffect
        delay(260L)
        for (i in 0 until bubbles.size) {
            bubbles[i] = false
            haptics.bubblePop(0.84f + i * 0.06f)
            delay(55L)
        }
    }

    val cardBg = if (isDark) Color(0xFF1A1D22).copy(alpha = 0.90f) else Color(0xFFF6F4EE).copy(alpha = 0.94f)
    val slotBg = if (isDark) Color(0xFF101216) else Color(0xFFE5E1D8)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxSize()
            .combinedClickable(onClick = {}, onLongClick = onLongPress)
            .testTag("widget_braun_synth_pop")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header + Mode Toggle (PİYANO / POP-IT)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isPopMode) "BRAUN · POP-IT" else "BRAUN · SYNTH 7",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (!isPopMode) signalOrange else slotBg,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = !isEditing) {
                                isPopMode = false
                                haptics.switchOn()
                            }
                            .testTag("widget_mode_synth")
                    ) {
                        Text(
                            text = "PİYANO",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp
                            ),
                            color = if (!isPopMode) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isPopMode) signalOrange else slotBg,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = !isEditing) {
                                isPopMode = true
                                haptics.switchOn()
                            }
                            .testTag("widget_mode_popit")
                    ) {
                        Text(
                            text = "POP-IT",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp
                            ),
                            color = if (isPopMode) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            if (!isPopMode) {
                // 7 Pentatonic Braun Synth Keys (C5..D6)
                val noteLabels = listOf("C", "D", "E", "G", "A", "C+", "D+")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    noteLabels.forEachIndexed { idx, lbl ->
                        val isLast = lastNoteIdx == idx
                        val keyBg = when {
                            isLast -> signalOrange
                            idx == 0 -> signalOrange.copy(alpha = 0.82f)
                            idx == 3 -> Color(0xFFE0A419)
                            else -> if (isDark) Color(0xFFE8E6E0) else Color(0xFFFFFFFF)
                        }
                        Surface(
                            shape = RoundedCornerShape(11.dp),
                            color = keyBg,
                            border = BorderStroke(1.dp, borderColor),
                            shadowElevation = if (isLast) 0.dp else 2.dp,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(11.dp))
                                .clickable(enabled = !isEditing) {
                                    lastNoteIdx = idx
                                    haptics.synthNote(idx)
                                }
                                .testTag("widget_synth_key_$idx")
                                .semantics { contentDescription = "Nota $lbl" }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(bottom = 6.dp),
                                verticalArrangement = Arrangement.Bottom,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = lbl,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    ),
                                    color = if (isLast || idx == 0) Color.White else Color(0xFF1D2025)
                                )
                            }
                        }
                    }
                }
            } else {
                // 6 Juicy Silicone Pop-It Bubbles
                val colors = listOf(
                    signalOrange, Color(0xFFE0A419), Color(0xFF4D6F57),
                    signalOrange, Color(0xFFE0A419), Color(0xFF4D6F57)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    bubbles.forEachIndexed { idx, popped ->
                        val c = colors[idx]
                        Surface(
                            shape = CircleShape,
                            color = if (popped) c.copy(alpha = 0.30f) else c,
                            border = BorderStroke(2.dp, if (popped) c else Color.White.copy(alpha = 0.45f)),
                            shadowElevation = if (popped) 0.dp else 4.dp,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(enabled = !isEditing) {
                                    val next = !popped
                                    bubbles[idx] = next
                                    haptics.bubblePop(if (next) 0.90f + idx * 0.06f else 0.78f)
                                    if (bubbles.all { it }) {
                                        haptics.overdriveChime()
                                        popClearNonce += 1
                                    }
                                }
                                .testTag("widget_pop_bubble_$idx")
                                .semantics { contentDescription = "Pop-it balonu ${idx + 1}" }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (!popped) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.35f))
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
