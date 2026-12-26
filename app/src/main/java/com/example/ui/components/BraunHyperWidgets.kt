package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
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
import kotlinx.coroutines.delay
import kotlin.random.Random

/**
 * Built-in Home Widget 5: Braun 4×4 Pocket Step Sequencer (RİTİM).
 * Interactive 4-track × 4-step groove machine right on the Home screen.
 * Lifecycle-gated playback loop ensures zero background wakeups when paused or off-screen.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BuiltInBraunSequencerWidget(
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

    val pads = remember {
        mutableStateListOf(
            true, false, false, true,   // Row 0: High Pentatonic Chime
            false, false, true, false,  // Row 1: Mid Synth
            true, true, false, true,    // Row 2: Crisp Pop
            true, false, true, false    // Row 3: Deep Brass Kick
        )
    }
    var isPlaying by remember { mutableStateOf(false) }
    var bpm by remember { mutableIntStateOf(124) }
    var currentStep by remember { mutableIntStateOf(0) }

    LaunchedEffect(isPlaying, bpm, lifecycleOwner) {
        if (isPlaying) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    val step = currentStep
                    if (pads[0 * 4 + step]) haptics.synthNote(4 + (step % 3))
                    if (pads[1 * 4 + step]) haptics.synthNote(step % 4)
                    if (pads[2 * 4 + step]) haptics.bubblePop(1.04f + step * 0.05f)
                    if (pads[3 * 4 + step]) haptics.ratchetClunk(0.86f + (step % 2) * 0.10f)
                    val intervalMs = (60_000L / (bpm * 2L)).coerceIn(140L, 400L)
                    delay(intervalMs)
                    currentStep = (currentStep + 1) % 4
                }
            }
        }
    }

    val cardBg = if (isDark) Color(0xFF1A1D22).copy(alpha = 0.92f) else Color(0xFFF6F4EE).copy(alpha = 0.95f)
    val slotBg = if (isDark) Color(0xFF101216) else Color(0xFFE5E1D8)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f)
    val trackColors = listOf(
        Color(0xFFE5A910),
        Color(0xFF22C55E),
        signalOrange,
        if (isDark) Color(0xFFB8C0CC) else Color(0xFF3E444D)
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxSize()
            .combinedClickable(onClick = {}, onLongClick = onLongPress)
            .testTag("widget_braun_sequencer")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Top bar: Title + Play/Pause + BPM + Randomize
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
                            .background(if (isPlaying) Color(0xFF22C55E) else signalOrange)
                    )
                    Text(
                        text = "BRAUN · RİTİM",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 0.6.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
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
                                bpm = when (bpm) {
                                    104 -> 124
                                    124 -> 152
                                    else -> 104
                                }
                                haptics.ratchetClunk(1.04f)
                            }
                            .testTag("widget_seq_bpm_btn")
                            .semantics { contentDescription = "Tempo değiştir: $bpm BPM" }
                    ) {
                        Text(
                            text = "$bpm",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = slotBg,
                        border = BorderStroke(0.75.dp, borderColor),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = !isEditing) {
                                for (i in 0 until 16) {
                                    pads[i] = Random.nextFloat() < if (i >= 12) 0.45f else 0.36f
                                }
                                pads[12] = true
                                haptics.diceClack(1.06f)
                            }
                            .testTag("widget_seq_random_btn")
                            .semantics { contentDescription = "Rastgele ritim üret" }
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Casino,
                                contentDescription = null,
                                tint = signalOrange,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isPlaying) Color(0xFF22C55E) else signalOrange,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = !isEditing) {
                                isPlaying = !isPlaying
                                if (isPlaying) haptics.switchOn() else haptics.switchOff()
                            }
                            .testTag("widget_seq_play_btn")
                            .semantics { contentDescription = if (isPlaying) "Ritmi durdur" else "Ritmi başlat" }
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            // 4×4 Tactile Braun Pad Matrix
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (row in 0 until 4) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        for (col in 0 until 4) {
                            val idx = row * 4 + col
                            val on = pads[idx]
                            val isActiveCol = isPlaying && currentStep == col
                            val padBg = when {
                                on && isActiveCol -> trackColors[row]
                                on -> trackColors[row].copy(alpha = 0.85f)
                                isActiveCol -> slotBg.copy(alpha = 0.65f)
                                else -> slotBg
                            }
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = padBg,
                                border = BorderStroke(
                                    width = if (isActiveCol) 1.5.dp else 0.75.dp,
                                    color = if (isActiveCol) Color.White.copy(alpha = 0.72f) else borderColor
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(7.dp))
                                    .clickable(enabled = !isEditing) {
                                        val next = !pads[idx]
                                        pads[idx] = next
                                        if (next) {
                                            when (row) {
                                                0 -> haptics.synthNote(4 + (col % 3))
                                                1 -> haptics.synthNote(col % 4)
                                                2 -> haptics.bubblePop(1.02f + col * 0.05f)
                                                else -> haptics.ratchetClunk(0.88f)
                                            }
                                        } else {
                                            haptics.tickPitched(0.76f)
                                        }
                                    }
                                    .testTag("widget_seq_pad_${row}_$col")
                                    .semantics { contentDescription = "Satır ${row + 1} adım ${col + 1}" }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Box(
                                        modifier = Modifier
                                            .size(if (on && isActiveCol) 7.dp else 5.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (on) Color.White.copy(alpha = 0.9f)
                                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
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
 * Built-in Home Widget 6: Braun Precision Bead Abacus & Symmetry Toy (ABAKÜS).
 * 4 steel rods × 5 spring-gliding Bakelite beads — tap any bead to slide it and cascade
 * neighboring beads to the opposite rail, or tap DİZ to snap into geometric symmetry!
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BuiltInBraunAbacusWidget(
    hapticEnabled: Boolean,
    isEditing: Boolean,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visualStyle = LocalZarVisualStyle.current
    val isDark = visualStyle.isDark
    val signalOrange = braunSignalOrange()
    val haptics = rememberZarHaptics(hapticEnabled)

    // Number of beads pushed to the LEFT on each of the 4 rods (0..5)
    val leftCounts = remember { mutableStateListOf(1, 2, 3, 4) }
    var patternStep by remember { mutableIntStateOf(0) }

    val cardBg = if (isDark) Color(0xFF1A1D22).copy(alpha = 0.92f) else Color(0xFFF6F4EE).copy(alpha = 0.95f)
    val slotBg = if (isDark) Color(0xFF101216) else Color(0xFFE5E1D8)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f)
    val rodColor = if (isDark) Color(0xFF6B7280) else Color(0xFF8C877E)
    val beadColors = listOf(
        signalOrange,
        Color(0xFFE5A910),
        Color(0xFF4D8A65),
        if (isDark) Color(0xFFC5CBD4) else Color(0xFF3E444D)
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxSize()
            .combinedClickable(onClick = {}, onLongClick = onLongPress)
            .testTag("widget_braun_abacus")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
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
                            .background(signalOrange)
                    )
                    Text(
                        text = "BRAUN · ABAKÜS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 0.6.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = slotBg,
                    border = BorderStroke(0.75.dp, borderColor),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = !isEditing) {
                            patternStep = (patternStep + 1) % 4
                            val target = when (patternStep) {
                                0 -> intArrayOf(1, 2, 3, 4) // Merdiven
                                1 -> intArrayOf(5, 0, 5, 0) // Zebra
                                2 -> intArrayOf(4, 3, 2, 1) // Ters Merdiven
                                else -> intArrayOf(2, 3, 3, 2) // Simetri
                            }
                            for (r in 0 until 4) leftCounts[r] = target[r]
                            haptics.overdriveChime()
                        }
                        .testTag("widget_abacus_pattern_btn")
                        .semantics { contentDescription = "Simetri deseni uygula" }
                ) {
                    Text(
                        text = "DİZ · ${leftCounts.sum()}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        ),
                        color = signalOrange,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
            }

            // 4 Interactive Precision Abacus Rods
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(slotBg)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.SpaceEvenly
            ) {
                for (row in 0 until 4) {
                    val leftCount = leftCounts[row]
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .pointerInput(isEditing, row) {
                                if (isEditing) return@pointerInput
                                detectTapGestures { offset ->
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val nextCount = ((offset.x / w) * 6f).toInt().coerceIn(0, 5)
                                    val target = if (nextCount == leftCounts[row]) {
                                        if (nextCount > 0) nextCount - 1 else 1
                                    } else nextCount
                                    leftCounts[row] = target
                                    haptics.ballClink(0.90f + row * 0.08f + target * 0.03f)
                                }
                            }
                            .pointerInput(isEditing, row) {
                                if (isEditing) return@pointerInput
                                detectHorizontalDragGestures { change, _ ->
                                    change.consume()
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val nextCount = ((change.position.x / w) * 6f).toInt().coerceIn(0, 5)
                                    if (nextCount != leftCounts[row]) {
                                        leftCounts[row] = nextCount
                                        haptics.ballClink(0.90f + row * 0.08f + nextCount * 0.03f)
                                    }
                                }
                            }
                            .testTag("widget_abacus_rod_$row")
                            .semantics { contentDescription = "Abaküs sırası ${row + 1}: $leftCount boncuk solda" },
                        contentAlignment = Alignment.CenterStart
                    ) {
                        val rodWidthDp = maxWidth
                        val beadWidth = 22.dp
                        val beadGap = 3.dp
                        val stepDp = beadWidth + beadGap
                        val rightStartDp = (rodWidthDp - stepDp * 5).coerceAtLeast(0.dp)

                        // Brushed steel horizontal rod
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.5.dp)
                                .clip(CircleShape)
                                .background(rodColor)
                        )

                        for (col in 0 until 5) {
                            val isLeft = col < leftCount
                            val targetX = if (isLeft) {
                                (stepDp * col).value
                            } else {
                                (rightStartDp + stepDp * col).value
                            }
                            val animX by animateFloatAsState(
                                targetValue = targetX,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium
                                ),
                                label = "abacus_bead_${row}_$col"
                            )

                            Box(
                                modifier = Modifier
                                    .offset(x = animX.dp)
                                    .size(width = beadWidth, height = 20.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(beadColors[row]),
                                contentAlignment = Alignment.Center
                            ) {
                                // Subtle specular highlight groove on bead
                                Box(
                                    modifier = Modifier
                                        .width(8.dp)
                                        .height(3.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.45f))
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
