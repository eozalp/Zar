package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZarVisualStyle

/**
 * Built-in Home Widget 11: Braun Kokpit Şalteri (M-06 SİGORTA).
 * 3 guarded aviation missile switches (Stage 1: flip crimson safety cover -> Stage 2: arm chrome bat ->
 * slam the spring-loaded ATEŞLE launch plunger to fire and snap all 3 guards shut!).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BuiltInBraunCockpitWidget(
    hapticEnabled: Boolean,
    isEditing: Boolean,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visualStyle = LocalZarVisualStyle.current
    val isDark = visualStyle.isDark
    val signalOrange = braunSignalOrange()
    val haptics = rememberZarHaptics(enabled = hapticEnabled)

    val guardOpen = remember { mutableStateListOf(false, false, false) }
    val armed = remember { mutableStateListOf(false, false, false) }
    var launches by remember { mutableIntStateOf(0) }
    val armedCount = armed.count { it }

    val cardBg = if (isDark) Color(0xFF191C21) else Color(0xFFF6F4EE)
    val slotBg = if (isDark) Color(0xFF0E1014) else Color(0xFFE7E3DA)
    val borderCol = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.09f)
    val guardCrimson = Color(0xFFD92D20)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        border = BorderStroke(1.dp, borderCol),
        modifier = modifier
            .fillMaxSize()
            .combinedClickable(
                onClick = {},
                onLongClick = onLongPress
            )
            .testTag("widget_braun_cockpit")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (armedCount > 0) signalOrange else Color(0xFF6B7280))
                    )
                    Text(
                        text = "ZAR · KOKPİT SİGORTA",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 0.4.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "HAZIR $armedCount/3 · #$launches",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp
                    ),
                    color = if (armedCount > 0) signalOrange else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }

            // 3 Guarded Aviation Toggle Switches + Launch Plunger
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val labels = arrayOf("SW-1", "SW-2", "SW-3")
                for (i in 0..2) {
                    val isOpen = guardOpen[i]
                    val isArmed = armed[i]
                    val coverScale by animateFloatAsState(
                        targetValue = if (isOpen) 0.28f else 1f,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.62f),
                        label = "guard_$i"
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = slotBg,
                        border = BorderStroke(
                            width = if (isArmed) 1.5.dp else 0.75.dp,
                            color = if (isArmed) signalOrange else borderCol
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(12.dp))
                            .combinedClickable(
                                onClick = {
                                    if (isEditing) return@combinedClickable
                                    if (!guardOpen[i]) {
                                        guardOpen[i] = true
                                        haptics.switchOn()
                                    } else if (!armed[i]) {
                                        armed[i] = true
                                        haptics.ratchetClunk(1.04f + i * 0.08f)
                                    } else {
                                        armed[i] = false
                                        guardOpen[i] = false
                                        haptics.switchOff()
                                    }
                                },
                                onLongClick = onLongPress
                            )
                            .testTag("cockpit_guard_$i")
                            .semantics {
                                contentDescription = "${labels[i]} ${if (isArmed) "kurulu" else if (isOpen) "kapak açık" else "kapalı"}"
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            // Underlying Chrome Bat Lever
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (isArmed) signalOrange else if (isOpen) Color(0xFFE5A910) else Color(0xFF4B5563))
                                )
                                Box(
                                    modifier = Modifier
                                        .size(width = 14.dp, height = 28.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (isArmed) signalOrange else Color(0xFF9CA3AF))
                                )
                                Text(
                                    text = if (isArmed) "AÇIK" else labels[i],
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (isArmed) signalOrange else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            // Hinged Crimson Safety Guard Overlay (retracts to top when open)
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .fillMaxWidth()
                                    .fillMaxHeight(coverScale)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(guardCrimson.copy(alpha = if (isOpen) 0.90f else 0.95f)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!isOpen) {
                                    Text(
                                        text = "KAPAĞI\nAÇ",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 8.sp,
                                            lineHeight = 10.sp
                                        ),
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                // Right Spring-Loaded Fire / Launch Plunger
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (armedCount > 0) signalOrange else slotBg,
                    border = BorderStroke(1.dp, if (armedCount > 0) signalOrange else borderCol),
                    modifier = Modifier
                        .weight(1.15f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(12.dp))
                        .combinedClickable(
                            onClick = {
                                if (isEditing) return@combinedClickable
                                if (armedCount > 0) {
                                    launches += 1
                                    for (j in 0..2) {
                                        armed[j] = false
                                        guardOpen[j] = false
                                    }
                                    haptics.eject()
                                    haptics.overdriveChime()
                                } else {
                                    haptics.tapeKey()
                                }
                            },
                            onLongClick = onLongPress
                        )
                        .testTag("cockpit_launch_btn")
                        .semantics { contentDescription = "Kokpit ateşleme butonu" }
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (armedCount > 0) "ATEŞLE" else "KİLİTLİ",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            ),
                            color = if (armedCount > 0) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (armedCount > 0) "SİSTEM HAZIR" else "ŞALTER KUR",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 8.sp
                            ),
                            color = if (armedCount > 0) Color.White.copy(alpha = 0.88f)
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Built-in Home Widget 12: Braun Mekanik Klavye (M-07 KLAVYE).
 * 4-type tactile mechanical switch tester (Blue Clicky / Orange Tactile / Red Linear / Green Buckling)
 * with exposed animated internal coil springs and distinct hardware LRA haptic profiles!
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BuiltInBraunSwitchesWidget(
    hapticEnabled: Boolean,
    isEditing: Boolean,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visualStyle = LocalZarVisualStyle.current
    val isDark = visualStyle.isDark
    val signalOrange = braunSignalOrange()
    val haptics = rememberZarHaptics(enabled = hapticEnabled)

    var totalClicks by remember { mutableIntStateOf(0) }
    var lastIndex by remember { mutableIntStateOf(0) }
    val pulseCounts = remember { mutableStateListOf(0, 0, 0, 0) }

    val cardBg = if (isDark) Color(0xFF191C21) else Color(0xFFF6F4EE)
    val slotBg = if (isDark) Color(0xFF0E1014) else Color(0xFFE7E3DA)
    val borderCol = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.09f)

    data class MechSwitchSpec(val name: String, val force: String, val feel: String, val color: Color)
    val specs = remember {
        listOf(
            MechSwitchSpec("MAVİ", "65g", "ÇITÇIT", Color(0xFF2563EB)),
            MechSwitchSpec("TURUNCU", "62g", "TOKLUK", Color(0xFFEA580C)),
            MechSwitchSpec("KIRMIZI", "45g", "LİNEER", Color(0xFFDC2626)),
            MechSwitchSpec("YEŞİL", "78g", "YAYLI", Color(0xFF16A34A))
        )
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        border = BorderStroke(1.dp, borderCol),
        modifier = modifier
            .fillMaxSize()
            .combinedClickable(
                onClick = {},
                onLongClick = onLongPress
            )
            .testTag("widget_braun_switches")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ZAR · MEKANİK KLAVYE",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 0.4.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${specs[lastIndex].name} ${specs[lastIndex].force} · ${totalClicks.toString().padStart(4, '0')}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp
                    ),
                    color = signalOrange,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                specs.forEachIndexed { idx, spec ->
                    val active = lastIndex == idx
                    val bounceScale by animateFloatAsState(
                        targetValue = if (pulseCounts[idx] % 2 == 1) 0.94f else 1f,
                        animationSpec = spring(stiffness = Spring.StiffnessHigh, dampingRatio = 0.45f),
                        label = "switch_scale_$idx"
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = slotBg,
                        border = BorderStroke(
                            width = if (active) 1.5.dp else 0.75.dp,
                            color = if (active) spec.color else borderCol
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .graphicsLayer {
                                scaleX = bounceScale
                                scaleY = bounceScale
                            }
                            .clip(RoundedCornerShape(12.dp))
                            .combinedClickable(
                                onClick = {
                                    if (isEditing) return@combinedClickable
                                    lastIndex = idx
                                    totalClicks += 1
                                    pulseCounts[idx] = pulseCounts[idx] + 1
                                    when (idx) {
                                        0 -> {
                                            haptics.switchOn()
                                            haptics.ballClink(1.30f)
                                        }
                                        1 -> haptics.tapeKey()
                                        2 -> haptics.tickPitched(0.86f)
                                        else -> {
                                            haptics.ratchetClunk(1.18f)
                                            haptics.springBoing()
                                        }
                                    }
                                },
                                onLongClick = onLongPress
                            )
                            .testTag("mech_switch_btn_$idx")
                            .semantics { contentDescription = "${spec.name} ${spec.feel} mekanik tuş" }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(6.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // Translucent Cherry MX Stem & Internal Coil Spring Graphic
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(spec.color.copy(alpha = if (isDark) 0.25f else 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val cx = size.width * 0.5f
                                    // Internal brass helical coil spring behind cross stem
                                    val path = Path()
                                    val topY = size.height * 0.16f
                                    val botY = size.height * 0.84f
                                    val halfW = size.width * 0.18f
                                    path.moveTo(cx, topY)
                                    val coils = 6
                                    for (s in 1 until coils) {
                                        val t = s.toFloat() / coils
                                        val dir = if (s % 2 == 1) 1f else -1f
                                        path.lineTo(cx + dir * halfW, topY + (botY - topY) * t)
                                    }
                                    path.lineTo(cx, botY)
                                    drawPath(
                                        path = path,
                                        color = Color(0xFFD9A648).copy(alpha = 0.72f),
                                        style = Stroke(width = 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                    )
                                    // MX '+' Cross Stem
                                    val arm = size.minDimension * 0.28f
                                    drawLine(spec.color, Offset(cx - arm, size.height * 0.5f), Offset(cx + arm, size.height * 0.5f), strokeWidth = 4.5f, cap = StrokeCap.Round)
                                    drawLine(spec.color, Offset(cx, size.height * 0.5f - arm), Offset(cx, size.height * 0.5f + arm), strokeWidth = 4.5f, cap = StrokeCap.Round)
                                }
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = spec.feel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp
                                    ),
                                    color = if (active) spec.color else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                Text(
                                    text = spec.force,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 8.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
