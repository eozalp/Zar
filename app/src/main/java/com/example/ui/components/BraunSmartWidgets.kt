package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Lightbulb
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZarVisualStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Built-in Home Widget 7: Braun 4×4 Lights Out Smart Logic Matrix (ZEKA · IŞIK).
 * Guaranteed-solvable cerebral puzzle with smart hint tracking, relay ticks, and solved count.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BuiltInBraunLightsOutWidget(
    hapticEnabled: Boolean,
    isEditing: Boolean,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visualStyle = LocalZarVisualStyle.current
    val isDark = visualStyle.isDark
    val signalOrange = braunSignalOrange()
    val haptics = rememberZarHaptics(hapticEnabled)

    val lights = remember { mutableStateListOf<Boolean>().apply { repeat(16) { add(false) } } }
    val parity = remember { mutableStateListOf<Boolean>().apply { repeat(16) { add(false) } } }
    var hintCell by remember { mutableIntStateOf(-1) }
    var moves by remember { mutableIntStateOf(0) }
    var solvedCount by remember { mutableIntStateOf(0) }

    fun applyCross(idx: Int) {
        val r = idx / 4
        val c = idx % 4
        lights[idx] = !lights[idx]
        if (r > 0) lights[(r - 1) * 4 + c] = !lights[(r - 1) * 4 + c]
        if (r < 3) lights[(r + 1) * 4 + c] = !lights[(r + 1) * 4 + c]
        if (c > 0) lights[r * 4 + (c - 1)] = !lights[r * 4 + (c - 1)]
        if (c < 3) lights[r * 4 + (c + 1)] = !lights[r * 4 + (c + 1)]
    }

    fun generateBoard() {
        for (i in 0 until 16) {
            lights[i] = false
            parity[i] = false
        }
        var applied = 0
        var guard = 0
        while (applied < 4 && guard < 40) {
            guard++
            val idx = Random.nextInt(16)
            if (!parity[idx]) {
                applyCross(idx)
                parity[idx] = true
                applied++
            }
        }
        if (lights.none { it }) {
            applyCross(5)
            parity[5] = true
        }
        hintCell = -1
        moves = 0
    }

    LaunchedEffect(Unit) {
        if (lights.none { it }) generateBoard()
    }

    val isSolved = lights.none { it }
    val cardBg = if (isDark) Color(0xFF1A1D22).copy(alpha = 0.92f) else Color(0xFFF6F4EE).copy(alpha = 0.95f)
    val slotBg = if (isDark) Color(0xFF101216) else Color(0xFFE5E1D8)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f)
    val warmAmber = Color(0xFFE9B93B)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        border = BorderStroke(1.dp, if (isSolved) Color(0xFF22C55E) else borderColor),
        modifier = modifier
            .fillMaxSize()
            .combinedClickable(onClick = {}, onLongClick = onLongPress)
            .testTag("widget_braun_lights_out")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (isSolved) Color(0xFF22C55E) else warmAmber)
                    )
                    Text(
                        text = if (isSolved) "ÇÖZÜLDÜ · $solvedCount" else "BRAUN · IŞIK ($moves)",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 0.5.sp
                        ),
                        color = if (isSolved) Color(0xFF22C55E) else MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = slotBg,
                        border = BorderStroke(0.75.dp, borderColor),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = !isEditing) {
                                val nextHint = parity.indexOfFirst { it }
                                hintCell = nextHint
                                if (nextHint != -1) haptics.synthNote(4) else haptics.tickPitched(0.85f)
                            }
                            .testTag("widget_lights_hint_btn")
                            .semantics { contentDescription = "İpucu göster" }
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lightbulb,
                                contentDescription = null,
                                tint = warmAmber,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = signalOrange,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = !isEditing) {
                                generateBoard()
                                haptics.diceClack(1.02f)
                            }
                            .testTag("widget_lights_new_btn")
                            .semantics { contentDescription = "Yeni bulmaca" }
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            // 4×4 Recessed Tactile Light Switches
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (r in 0 until 4) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        for (c in 0 until 4) {
                            val idx = r * 4 + c
                            val on = lights[idx]
                            val isHint = hintCell == idx
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = if (on) warmAmber else slotBg,
                                border = BorderStroke(
                                    width = if (isHint) 2.dp else 0.75.dp,
                                    color = if (isHint) signalOrange else borderColor
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(7.dp))
                                    .clickable(enabled = !isEditing) {
                                        applyCross(idx)
                                        parity[idx] = !parity[idx]
                                        moves += 1
                                        if (hintCell == idx) hintCell = -1
                                        if (lights.none { it }) {
                                            solvedCount += 1
                                            haptics.overdriveChime()
                                        } else {
                                            if (lights[idx]) haptics.switchOn() else haptics.switchOff()
                                        }
                                    }
                                    .testTag("widget_lights_cell_${r}_$c")
                                    .semantics { contentDescription = "Işık satır ${r + 1} sütun ${c + 1}" }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Box(
                                        modifier = Modifier
                                            .size(if (on) 7.dp else 4.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    isHint -> signalOrange
                                                    on -> Color.White.copy(alpha = 0.90f)
                                                    else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.40f)
                                                }
                                            )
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

/**
 * Built-in Home Widget 8: Braun Harmonic Orrery (ORBİT).
 * An elegant Dieter Rams astronomical desk sculpture with 4 golden-ratio orbiting planets.
 * Optional meridian pentatonic chime mode turns orbital motion into a serene generative music box.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BuiltInBraunOrreryWidget(
    hapticEnabled: Boolean,
    isEditing: Boolean,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visualStyle = LocalZarVisualStyle.current
    val isDark = visualStyle.isDark
    val signalOrange = braunSignalOrange()
    val haptics = rememberZarHaptics(hapticEnabled)
    val lifecycleOwner = LocalLifecycleOwner.current

    var speedScale by remember { mutableFloatStateOf(1.0f) }
    var chimeOn by remember { mutableStateOf(false) } // Silent serene motion by default on Home!
    val angles = remember { floatArrayOf(0.5f, 2.0f, 3.7f, 5.1f) }
    val flashes = remember { floatArrayOf(0f, 0f, 0f, 0f) }
    var drawTick by remember { mutableIntStateOf(0) }

    val speeds = remember { floatArrayOf(1.62f, 1.00f, 0.62f, 0.38f) }
    val notes = remember { intArrayOf(6, 4, 2, 0) }

    LaunchedEffect(speedScale, chimeOn, lifecycleOwner) {
        if (speedScale <= 0.01f) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var lastNanos = 0L
            val twoPi = (2.0 * PI).toFloat()
            val meridian = (1.5 * PI).toFloat()
            while (true) {
                withFrameNanos { now ->
                    val dt = if (lastNanos == 0L) 0.016f else ((now - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                    lastNanos = now
                    for (i in 0..3) {
                        val prev = angles[i].mod(twoPi)
                        val next = (prev + speeds[i] * speedScale * dt).mod(twoPi)
                        angles[i] = next
                        if (prev < meridian && next >= meridian) {
                            flashes[i] = 1f
                            if (chimeOn) haptics.synthNote(notes[i])
                        }
                        if (flashes[i] > 0.01f) {
                            flashes[i] = (flashes[i] - dt * 2.4f).coerceAtLeast(0f)
                        }
                    }
                    drawTick += 1
                }
            }
        }
    }

    val cardBg = if (isDark) Color(0xFF14171D).copy(alpha = 0.94f) else Color(0xFFF6F4EE).copy(alpha = 0.96f)
    val slotBg = if (isDark) Color(0xFF0D1015) else Color(0xFFE5E1D8)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f)
    val brass = Color(0xFFD4A745)
    val planetCols = listOf(Color(0xFFD5DCE6), Color(0xFFE9B93B), Color(0xFF3B82F6), signalOrange)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxSize()
            .combinedClickable(onClick = {}, onLongClick = onLongPress)
            .testTag("widget_braun_orrery")
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Left: Live Astronomical Braun Orrery Dial
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(1f)
                    .clip(CircleShape)
                    .background(Color(0xFF0E1218))
                    .clickable(enabled = !isEditing) {
                        val meridian = (1.5 * PI).toFloat()
                        for (i in 0..3) {
                            angles[i] = meridian
                            flashes[i] = 1f
                        }
                        drawTick += 1
                        haptics.overdriveChime()
                    }
                    .testTag("widget_orrery_dial")
                    .semantics { contentDescription = "Gezegenleri meridyende hizala" }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    @Suppress("UNUSED_VARIABLE")
                    val tick = drawTick
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f
                    val maxR = minOf(size.width, size.height) * 0.45f

                    // Brass meridian line (12 o'clock)
                    val peakFlash = flashes.maxOrNull() ?: 0f
                    drawLine(
                        color = lerp(brass.copy(alpha = 0.45f), signalOrange, peakFlash),
                        start = Offset(cx, cy),
                        end = Offset(cx, cy - maxR),
                        strokeWidth = 2f + peakFlash * 2f,
                        cap = StrokeCap.Round
                    )

                    // Warm golden sun core
                    drawCircle(color = Color(0xFFE9B93B), radius = maxR * 0.16f, center = Offset(cx, cy))
                    drawCircle(color = Color.White.copy(alpha = 0.65f), radius = maxR * 0.06f, center = Offset(cx - 2f, cy - 2f))

                    val radiiFrac = floatArrayOf(0.32f, 0.52f, 0.72f, 0.92f)
                    for (i in 0..3) {
                        val r = maxR * radiiFrac[i]
                        val fl = flashes[i]
                        drawCircle(
                            color = lerp(brass.copy(alpha = 0.28f), Color.White.copy(alpha = 0.8f), fl),
                            radius = r,
                            center = Offset(cx, cy),
                            style = Stroke(width = 1.2f + fl * 1.2f)
                        )
                        val px = cx + cos(angles[i]) * r
                        val py = cy + sin(angles[i]) * r
                        val pR = (maxR * 0.085f) + fl * 2.5f
                        drawCircle(
                            color = lerp(planetCols[i], Color.White, fl * 0.5f),
                            radius = pR,
                            center = Offset(px, py)
                        )
                    }
                }
            }

            // Right: Clean Dieter Rams Instrument Controls
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "BRAUN · ORBİT",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            letterSpacing = 0.7.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Altın oran armonik yörünge",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = slotBg,
                        border = BorderStroke(0.75.dp, borderColor),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = !isEditing) {
                                speedScale = when {
                                    speedScale < 0.1f -> 0.5f
                                    speedScale < 0.75f -> 1.0f
                                    speedScale < 1.35f -> 1.8f
                                    else -> 0.0f
                                }
                                haptics.ratchetClunk(0.95f + speedScale * 0.15f)
                            }
                            .testTag("widget_orrery_speed_btn")
                            .semantics { contentDescription = "Yörünge hızını değiştir" }
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val label = when {
                                speedScale < 0.1f -> "DUR"
                                speedScale < 0.75f -> "0.5x"
                                speedScale < 1.35f -> "1.0x"
                                else -> "1.8x"
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (chimeOn) Color(0xFF22C55E) else slotBg,
                        border = if (chimeOn) null else BorderStroke(0.75.dp, borderColor),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = !isEditing) {
                                chimeOn = !chimeOn
                                if (chimeOn) haptics.synthNote(4) else haptics.switchOff()
                            }
                            .testTag("widget_orrery_chime_btn")
                            .semantics { contentDescription = if (chimeOn) "Armonik sesi kapat" else "Armonik sesi aç" }
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (chimeOn) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                contentDescription = null,
                                tint = if (chimeOn) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = signalOrange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = !isEditing) {
                            val meridian = (1.5 * PI).toFloat()
                            for (i in 0..3) {
                                angles[i] = meridian
                                flashes[i] = 1f
                            }
                            drawTick += 1
                            haptics.overdriveChime()
                        }
                        .testTag("widget_orrery_syzygy_btn")
                        .semantics { contentDescription = "Hiza akoru çal" }
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "HİZA AKORU",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                letterSpacing = 0.6.sp
                            ),
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}
