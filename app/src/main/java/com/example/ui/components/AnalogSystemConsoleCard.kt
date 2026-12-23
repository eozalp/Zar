package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.system.HardwareToggleId
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZarVisualStyle
import kotlin.math.roundToInt

/**
 * Braun / Teenage Engineering Horizontal Studio Mixer Fader.
 *
 * Pure Canvas millimeter scale + machined sliding fader cap with center International Orange hairline.
 * Fires crisp audio+haptic detents at 0%, 25%, 50%, 75%, 100% — zero idle GPU frames.
 */
@Composable
fun BraunMixerFader(
    label: String,
    icon: ImageVector,
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    hapticEnabled: Boolean = true,
    testTag: String = "braun_mixer_fader"
) {
    val visualStyle = LocalZarVisualStyle.current
    val zarHaptics = rememberZarHaptics(hapticEnabled)
    val signalOrange = braunSignalOrange()
    val latestOnChange by rememberUpdatedState(onValueChange)

    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    var lastBucket by remember { mutableIntStateOf((value.coerceIn(0f, 1f) * 4f).roundToInt()) }
    var isDragging by remember { mutableStateOf(false) }
    val clamped = value.coerceIn(0f, 1f)

    val trackBg = if (visualStyle.isDark) {
        MaterialTheme.colorScheme.surfaceContainerLowest
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val tickColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (visualStyle.isDark) 0.55f else 0.70f)
    val capBody = if (visualStyle.isDark) Color(0xFFE7E9EE) else Color(0xFFFCFCFD)
    val capBorder = if (visualStyle.isDark) Color.Black.copy(alpha = 0.45f) else Color.Black.copy(alpha = 0.16f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.width(86.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (clamped > 0.01f) signalOrange else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .semantics { contentDescription = "$label %${(clamped * 100).roundToInt()}" }
                .pointerInput(hapticEnabled) {
                    detectTapGestures { offset ->
                        val frac = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                        zarHaptics.tick()
                        latestOnChange(frac)
                    }
                }
                .pointerInput(hapticEnabled) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            val frac = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                            lastBucket = (frac * 4f).roundToInt()
                            latestOnChange(frac)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val frac = (change.position.x / trackWidthPx).coerceIn(0f, 1f)
                            val bucket = (frac * 4f).roundToInt()
                            if (bucket != lastBucket) {
                                lastBucket = bucket
                                zarHaptics.tick()
                            }
                            latestOnChange(frac)
                        },
                        onDragEnd = { isDragging = false },
                        onDragCancel = { isDragging = false }
                    )
                }
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
            ) {
                val w = size.width
                val h = size.height
                val cy = h / 2f
                val capW = 22.dp.toPx()
                val padX = capW / 2f
                val usableW = (w - capW).coerceAtLeast(1f)
                val capCenterX = padX + usableW * clamped

                // Millimeter fader scale ticks along top and bottom
                val tickCount = 20
                for (i in 0..tickCount) {
                    val f = i / tickCount.toFloat()
                    val tx = padX + usableW * f
                    val isQuarter = i % 5 == 0
                    val tickH = if (isQuarter) 4.dp.toPx() else 2.2.dp.toPx()
                    drawLine(
                        color = if (f <= clamped) signalOrange.copy(alpha = 0.55f) else tickColor,
                        start = Offset(tx, 1.dp.toPx()),
                        end = Offset(tx, 1.dp.toPx() + tickH),
                        strokeWidth = (if (isQuarter) 1.2.dp else 0.85.dp).toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Recessed fader slot groove
                val slotH = 5.dp.toPx()
                val slotCorner = CornerRadius(slotH / 2f, slotH / 2f)
                drawRoundRect(
                    color = trackBg,
                    topLeft = Offset(padX, cy - slotH / 2f),
                    size = Size(usableW, slotH),
                    cornerRadius = slotCorner
                )
                // Active Braun orange energy bar inside groove
                if (clamped > 0.01f) {
                    drawRoundRect(
                        color = signalOrange.copy(alpha = if (isDragging) 0.95f else 0.82f),
                        topLeft = Offset(padX, cy - slotH / 2f),
                        size = Size(usableW * clamped, slotH),
                        cornerRadius = slotCorner
                    )
                }

                // Machined fader cap block
                val capH = 18.dp.toPx()
                val capX = capCenterX - capW / 2f
                val capY = cy - capH / 2f
                val capCorner = CornerRadius(5.dp.toPx(), 5.dp.toPx())

                drawRoundRect(
                    color = Color.Black.copy(alpha = if (visualStyle.isDark) 0.42f else 0.18f),
                    topLeft = Offset(capX, capY + 1.2.dp.toPx()),
                    size = Size(capW, capH),
                    cornerRadius = capCorner
                )
                drawRoundRect(
                    color = capBody,
                    topLeft = Offset(capX, capY),
                    size = Size(capW, capH),
                    cornerRadius = capCorner
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        0f to Color.White.copy(alpha = 0.85f),
                        0.4f to Color.Transparent
                    ),
                    topLeft = Offset(capX, capY),
                    size = Size(capW, capH),
                    cornerRadius = capCorner
                )
                drawRoundRect(
                    color = capBorder,
                    topLeft = Offset(capX, capY),
                    size = Size(capW, capH),
                    cornerRadius = capCorner,
                    style = Stroke(width = 0.85.dp.toPx())
                )
                // Signature center Braun orange index hairline on fader cap
                drawLine(
                    color = signalOrange,
                    start = Offset(capCenterX, capY + 3.dp.toPx()),
                    end = Offset(capCenterX, capY + capH - 3.dp.toPx()),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        Text(
            text = "%3d%%".format((clamped * 100).roundToInt()),
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            color = if (isDragging) signalOrange else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(36.dp)
        )
    }
}

private data class RelaySwitchSpec(
    val id: HardwareToggleId,
    val shortLabel: String
)

private val CONSOLE_RELAYS = listOf(
    RelaySwitchSpec(HardwareToggleId.TORCH, "FENER"),
    RelaySwitchSpec(HardwareToggleId.RINGER_SILENT, "SESSİZ"),
    RelaySwitchSpec(HardwareToggleId.DND, "DND"),
    RelaySwitchSpec(HardwareToggleId.AUTO_ROTATE, "DÖNDÜR"),
    RelaySwitchSpec(HardwareToggleId.AUTO_BRIGHTNESS, "OTO-IŞIK"),
    RelaySwitchSpec(HardwareToggleId.DOUBLE_TAP_LOCK, "KİLİT")
)

/**
 * Cassette-Futurism Analog System Console (.sys / .ses / .b):
 * Real Android audio mixer faders (Media, Ring, Alarm) + Screen Brightness fader +
 * compact 2-column Braun Relay Switchboard with static status LEDs. Zero idle GPU cost.
 */
@Composable
fun AnalogSystemConsoleCard(
    hardwareToggleStates: Map<HardwareToggleId, Boolean>,
    hapticEnabled: Boolean,
    onHardwareToggle: (HardwareToggleId, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val visualStyle = LocalZarVisualStyle.current
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    fun readStreamFraction(stream: Int): Float {
        val am = audioManager ?: return 0.5f
        val max = runCatching { am.getStreamMaxVolume(stream) }.getOrDefault(15).coerceAtLeast(1)
        val cur = runCatching { am.getStreamVolume(stream) }.getOrDefault(max / 2)
        return (cur.toFloat() / max.toFloat()).coerceIn(0f, 1f)
    }

    fun writeStreamFraction(stream: Int, frac: Float) {
        val am = audioManager ?: return
        runCatching {
            val max = am.getStreamMaxVolume(stream).coerceAtLeast(1)
            val target = (frac.coerceIn(0f, 1f) * max).roundToInt().coerceIn(0, max)
            am.setStreamVolume(stream, target, 0)
        }
    }

    fun readBrightnessFraction(): Float {
        return runCatching {
            val v = Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
            (v / 255f).coerceIn(0.02f, 1f)
        }.getOrDefault(0.5f)
    }

    var mediaVol by remember { mutableFloatStateOf(readStreamFraction(AudioManager.STREAM_MUSIC)) }
    var ringVol by remember { mutableFloatStateOf(readStreamFraction(AudioManager.STREAM_RING)) }
    var alarmVol by remember { mutableFloatStateOf(readStreamFraction(AudioManager.STREAM_ALARM)) }
    var brightness by remember { mutableFloatStateOf(readBrightnessFraction()) }
    val canWriteSettings = remember(context) {
        runCatching { Settings.System.canWrite(context) }.getOrDefault(false)
    }

    val sheetAlpha = visualStyle.surfaceAlpha(defaultAlpha = 1f, glassAlpha = 0.92f)
    val sheetBorder = visualStyle.glassSpecularBorder()
        ?: BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f))

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = sheetAlpha),
        border = sheetBorder,
        tonalElevation = if (visualStyle.translucentSurfaces) 0.dp else 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .glassGlossSheen(cornerRadius = 24.dp, intensity = 0.65f)
            .testTag("analog_system_console_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Cassette Header Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    BraunIndicatorLed(isOn = true, activeColor = braunSignalOrange(), size = 6.5.dp)
                    Text(
                        text = "SİSTEM KONTROL MASASI",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.9.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "MIX · RELAY",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                )
            }

            // Live Audio & Brightness Studio Faders
            BraunMixerFader(
                label = "MEDYA",
                icon = Icons.AutoMirrored.Filled.VolumeUp,
                value = mediaVol,
                hapticEnabled = hapticEnabled,
                onValueChange = { next ->
                    mediaVol = next
                    writeStreamFraction(AudioManager.STREAM_MUSIC, next)
                },
                testTag = "fader_media_volume"
            )
            BraunMixerFader(
                label = "ZİL",
                icon = Icons.Default.NotificationsActive,
                value = ringVol,
                hapticEnabled = hapticEnabled,
                onValueChange = { next ->
                    ringVol = next
                    writeStreamFraction(AudioManager.STREAM_RING, next)
                },
                testTag = "fader_ring_volume"
            )
            BraunMixerFader(
                label = "ALARM",
                icon = Icons.Default.Alarm,
                value = alarmVol,
                hapticEnabled = hapticEnabled,
                onValueChange = { next ->
                    alarmVol = next
                    writeStreamFraction(AudioManager.STREAM_ALARM, next)
                },
                testTag = "fader_alarm_volume"
            )

            if (canWriteSettings) {
                BraunMixerFader(
                    label = "PARLAK",
                    icon = Icons.Default.BrightnessMedium,
                    value = brightness,
                    hapticEnabled = hapticEnabled,
                    onValueChange = { next ->
                        brightness = next
                        runCatching {
                            Settings.System.putInt(
                                context.contentResolver,
                                Settings.System.SCREEN_BRIGHTNESS_MODE,
                                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                            )
                            Settings.System.putInt(
                                context.contentResolver,
                                Settings.System.SCREEN_BRIGHTNESS,
                                (next * 255f).roundToInt().coerceIn(8, 255)
                            )
                        }
                    },
                    testTag = "fader_screen_brightness"
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.BrightnessMedium,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Parlaklık fader'ı için sistem izni",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = {
                            runCatching {
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_WRITE_SETTINGS,
                                    Uri.parse("package:${context.packageName}")
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(intent)
                            }
                        }
                    ) {
                        Text("İzin Ver", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

            // 2-Column Mechanical Braun Relay Switchboard
            CONSOLE_RELAYS.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { relay ->
                        val isOn = hardwareToggleStates[relay.id] == true
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f),
                            border = BorderStroke(
                                0.75.dp,
                                if (isOn) braunSignalOrange().copy(alpha = 0.38f)
                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.32f)
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    BraunIndicatorLed(isOn = isOn, size = 5.5.dp)
                                    Text(
                                        text = relay.shortLabel,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 10.5.sp,
                                        fontWeight = if (isOn) FontWeight.Bold else FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BraunSlideSwitch(
                                    checked = isOn,
                                    onCheckedChange = { next -> onHardwareToggle(relay.id, next) },
                                    hapticEnabled = hapticEnabled,
                                    contentDesc = relay.shortLabel,
                                    modifier = Modifier.testTag("console_relay_${relay.id.name}")
                                )
                            }
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
