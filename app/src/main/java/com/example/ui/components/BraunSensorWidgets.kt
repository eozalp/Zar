package com.example.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZarVisualStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private fun remapSensorToDisplay(context: Context, rawX: Float, rawY: Float): Pair<Float, Float> {
    val dm = context.getSystemService(DisplayManager::class.java)
    val rotation = dm?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
    return when (rotation) {
        Surface.ROTATION_90 -> -rawY to rawX
        Surface.ROTATION_180 -> -rawX to -rawY
        Surface.ROTATION_270 -> rawY to -rawX
        else -> rawX to rawY
    }
}

/**
 * Built-in Home Widget 9: Braun Precision Spirit Level (SENSÖR · TERAZİ).
 * Uses real lifecycle-gated TYPE_ACCELEROMETER with DisplayManager rotation remapping,
 * dual horizontal tube + circular bullseye bubble, tap-to-tare, and dead-level acoustic chime.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BuiltInBraunLevelWidget(
    hapticEnabled: Boolean,
    isEditing: Boolean,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val visualStyle = LocalZarVisualStyle.current
    val isDark = visualStyle.isDark
    val signalOrange = braunSignalOrange()
    val haptics = rememberZarHaptics(enabled = hapticEnabled)
    val latestHaptics by rememberUpdatedState(haptics)

    var gravX by remember { mutableFloatStateOf(0f) }
    var gravY by remember { mutableFloatStateOf(0f) }
    var gravZ by remember { mutableFloatStateOf(9.81f) }
    var tareX by remember { mutableFloatStateOf(0f) }
    var tareY by remember { mutableFloatStateOf(0f) }
    var wasDeadLevel by remember { mutableStateOf(false) }

    DisposableEffect(context, lifecycleOwner) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val (sx, sy) = remapSensorToDisplay(
                    context,
                    event.values.getOrElse(0) { 0f },
                    event.values.getOrElse(1) { 0f }
                )
                val sz = event.values.getOrElse(2) { 9.81f }
                gravX += (sx - gravX) * 0.18f
                gravY += (sy - gravY) * 0.18f
                gravZ += (sz - gravZ) * 0.18f
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        fun register() {
            if (accel != null) sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
        }
        fun unregister() {
            sm?.unregisterListener(listener)
        }
        val obs = LifecycleEventObserver { _, ev ->
            when (ev) {
                Lifecycle.Event.ON_RESUME -> register()
                Lifecycle.Event.ON_PAUSE -> unregister()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) register()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(obs)
            unregister()
        }
    }

    val relX = gravX - tareX
    val relY = gravY - tareY
    val tiltDeg = (atan2(hypot(relX, relY), abs(gravZ).coerceAtLeast(0.5f)) * 180.0 / PI)
        .toFloat()
        .coerceIn(0f, 90f)
    val isDeadLevel = tiltDeg < 2.0f
    val hasTare = abs(tareX) > 0.05f || abs(tareY) > 0.05f

    LaunchedEffect(isDeadLevel) {
        if (isDeadLevel && !wasDeadLevel && !isEditing) {
            latestHaptics.synthNote(5)
        }
        wasDeadLevel = isDeadLevel
    }

    val cardBg = if (isDark) Color(0xFF1A1D22).copy(alpha = 0.92f) else Color(0xFFF6F3EC).copy(alpha = 0.94f)
    val borderCol = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)
    val slotBg = if (isDark) Color(0xFF101216) else Color(0xFFE7E3DA)
    val levelGreen = Color(0xFF22C55E)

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
            .testTag("widget_braun_level")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header row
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
                            .background(if (isDeadLevel) levelGreen else signalOrange)
                    )
                    Text(
                        text = if (isDeadLevel) "BRAUN TERAZİ · DÜZ" else "BRAUN SU TERAZİSİ",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 0.4.sp
                        ),
                        color = if (isDeadLevel) levelGreen else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = String.format(Locale.US, "%.1f°", tiltDeg),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        ),
                        color = if (isDeadLevel) levelGreen else signalOrange,
                        maxLines = 1,
                        softWrap = false
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (hasTare) Color(0xFFE9B93B) else slotBg,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = !isEditing) {
                                if (hasTare) {
                                    tareX = 0f
                                    tareY = 0f
                                    haptics.tickPitched(0.95f)
                                } else {
                                    tareX = gravX
                                    tareY = gravY
                                    haptics.ratchetClunk(1.12f)
                                }
                            }
                            .testTag("widget_braun_level_tare")
                            .semantics {
                                contentDescription = if (hasTare) "Terazi sıfırlamasını kaldır" else "Mevcut açıyı sıfır kabul et"
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CenterFocusStrong,
                                contentDescription = null,
                                tint = if (hasTare) Color(0xFF14161A) else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = if (hasTare) "SIFIRLI" else "SIFIRLA",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 8.5.sp
                                ),
                                color = if (hasTare) Color(0xFF14161A) else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Dual Spirit Level Stage (Circular Bullseye + Horizontal Tube Vial)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Circular bullseye bubble level
                Canvas(
                    modifier = Modifier
                        .fillMaxHeight()
                        .aspectRatio(1f)
                        .testTag("widget_braun_level_bullseye")
                ) {
                    val r = size.minDimension * 0.48f
                    val c = Offset(size.width * 0.5f, size.height * 0.5f)
                    // Brass rim + spirit fluid cavity
                    drawCircle(color = if (isDeadLevel) levelGreen else Color(0xFFD9A648), radius = r, center = c)
                    drawCircle(color = Color(0xFF183123), radius = r * 0.89f, center = c)
                    drawCircle(color = Color(0xFF86EFAC).copy(alpha = 0.25f), radius = r * 0.54f, center = c, style = Stroke(1.4f))
                    drawCircle(
                        color = if (isDeadLevel) levelGreen else signalOrange,
                        radius = r * 0.24f,
                        center = c,
                        style = Stroke(2.0f)
                    )
                    drawLine(Color(0xFF86EFAC).copy(alpha = 0.28f), Offset(c.x - r * 0.82f, c.y), Offset(c.x + r * 0.82f, c.y), 1.2f)
                    drawLine(Color(0xFF86EFAC).copy(alpha = 0.28f), Offset(c.x, c.y - r * 0.82f), Offset(c.x, c.y + r * 0.82f), 1.2f)

                    // Buoyant bubble floats UP against gravity
                    val bx = (relX / 4.8f).coerceIn(-0.62f, 0.62f)
                    val by = (-relY / 4.8f).coerceIn(-0.62f, 0.62f)
                    val dist = hypot(bx, by)
                    val scale = if (dist > 0.62f) 0.62f / dist else 1f
                    val bc = Offset(c.x + bx * scale * r, c.y + by * scale * r)
                    val br = r * 0.21f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFF0FDF4), Color(0xFF86EFAC), Color(0xFF166534)),
                            center = Offset(bc.x - br * 0.25f, bc.y - br * 0.25f),
                            radius = br * 1.3f
                        ),
                        radius = br,
                        center = bc
                    )
                    drawCircle(Color.White.copy(alpha = 0.85f), radius = br, center = bc, style = Stroke(1.4f))
                }

                // Horizontal tubular spirit vial + axis numeric readout
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp)
                    ) {
                        val cr = size.height * 0.48f
                        drawRoundRect(
                            color = Color(0xFF183123),
                            cornerRadius = CornerRadius(cr, cr),
                            size = size
                        )
                        drawRoundRect(
                            color = if (isDeadLevel) levelGreen else Color(0xFFD9A648).copy(alpha = 0.7f),
                            cornerRadius = CornerRadius(cr, cr),
                            size = size,
                            style = Stroke(2.0f)
                        )
                        // Center reference hairlines
                        val midX = size.width * 0.5f
                        drawLine(Color.White.copy(alpha = 0.55f), Offset(midX - 18f, 3f), Offset(midX - 18f, size.height - 3f), 1.8f)
                        drawLine(Color.White.copy(alpha = 0.55f), Offset(midX + 18f, 3f), Offset(midX + 18f, size.height - 3f), 1.8f)

                        val normX = (relX / 5.2f).coerceIn(-0.82f, 0.82f)
                        val bubbleX = midX + normX * (size.width * 0.42f)
                        val bubbleW = size.height * 0.92f
                        val bubbleH = size.height * 0.68f
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color(0xFFF0FDF4), Color(0xFF86EFAC), Color(0xFF22C55E))
                            ),
                            topLeft = Offset(bubbleX - bubbleW * 0.5f, (size.height - bubbleH) * 0.5f),
                            size = Size(bubbleW, bubbleH),
                            cornerRadius = CornerRadius(bubbleH * 0.5f, bubbleH * 0.5f)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = String.format(Locale.US, "X %+.1f°", (relX * 9.0f).coerceIn(-90f, 90f)),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 9.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = String.format(Locale.US, "Y %+.1f°", (relY * 9.0f).coerceIn(-90f, 90f)),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 9.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/**
 * Built-in Home Widget 10: Braun Swiss Automatic Watch Winding Rotor (SENSÖR · ROTOR).
 * Lifecycle-gated TYPE_GYROSCOPE + TYPE_ACCELEROMETER wrist-wound watch rotor with
 * thumb-spin support, visible skeleton balance wheel, power reserve bar, and rapid unwind zip!
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BuiltInBraunRotorWidget(
    hapticEnabled: Boolean,
    isEditing: Boolean,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val visualStyle = LocalZarVisualStyle.current
    val isDark = visualStyle.isDark
    val signalOrange = braunSignalOrange()
    val haptics = rememberZarHaptics(enabled = hapticEnabled)
    val latestHaptics by rememberUpdatedState(haptics)

    // Mutable physics holder for 60fps draw-phase rendering with zero outer recompositions
    val state = remember {
        object {
            var gravX = 0f
            var gravY = 6.5f
            var gyroZ = 0f
            var rotorAngle = 0.7f
            var rotorVel = 0f
            var balancePhase = 0f
            var powerReserve = 0.30f
            var unwinding = false
            var lastTooth = 0
            var unwindTickAccum = 0f
        }
    }
    var frameCounter by remember { mutableLongStateOf(0L) }
    var reservePctUi by remember { mutableStateOf(30) }

    DisposableEffect(context, lifecycleOwner) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val gyro = sm?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ACCELEROMETER -> {
                        val (sx, sy) = remapSensorToDisplay(
                            context,
                            event.values.getOrElse(0) { 0f },
                            event.values.getOrElse(1) { 0f }
                        )
                        state.gravX += (sx - state.gravX) * 0.22f
                        state.gravY += (sy - state.gravY) * 0.22f
                    }
                    Sensor.TYPE_GYROSCOPE -> {
                        val gz = event.values.getOrElse(2) { 0f }
                        state.gyroZ = state.gyroZ * 0.35f + gz * 0.65f
                    }
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        fun register() {
            if (accel != null) sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_GAME)
            if (gyro != null) sm.registerListener(listener, gyro, SensorManager.SENSOR_DELAY_GAME)
        }
        fun unregister() {
            sm?.unregisterListener(listener)
        }
        val obs = LifecycleEventObserver { _, ev ->
            when (ev) {
                Lifecycle.Event.ON_RESUME -> register()
                Lifecycle.Event.ON_PAUSE -> unregister()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) register()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(obs)
            unregister()
        }
    }

    // Lifecycle-gated frame loop (zero CPU when launcher is paused!)
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var lastNanos = 0L
            while (true) {
                withFrameNanos { now ->
                    val dt = if (lastNanos == 0L) 0.016f else ((now - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.033f)
                    lastNanos = now

                    val gravAng = atan2(state.gravY, -state.gravX)
                    val gravMag = hypot(state.gravX, state.gravY).coerceAtMost(9.81f)
                    val gravTorque = sin(gravAng - state.rotorAngle) * (gravMag * 1.45f)
                    val gyroTorque = -state.gyroZ * 13.5f
                    state.gyroZ *= exp(-4.5f * dt)

                    if (state.unwinding) {
                        state.powerReserve = (state.powerReserve - dt * 0.50f).coerceAtLeast(0f)
                        state.unwindTickAccum += dt
                        if (state.unwindTickAccum >= 0.045f) {
                            state.unwindTickAccum = 0f
                            if (!isEditing) latestHaptics.tickPitched(0.95f + state.powerReserve * 0.55f)
                        }
                        if (state.powerReserve <= 0.002f) {
                            state.powerReserve = 0f
                            state.unwinding = false
                        }
                    }

                    state.rotorVel = (state.rotorVel + (gravTorque + gyroTorque) * dt) * exp(-1.25f * dt)
                    state.rotorAngle += state.rotorVel * dt

                    if (abs(state.rotorVel) > 0.55f) {
                        state.powerReserve = (state.powerReserve + abs(state.rotorVel) * dt * 0.014f).coerceIn(0f, 1f)
                        val step = (2.0 * PI / 24.0).toFloat()
                        val tooth = floor(state.rotorAngle / step).toInt()
                        if (tooth != state.lastTooth) {
                            state.lastTooth = tooth
                            if (!isEditing) latestHaptics.tickPitched(0.95f + (abs(state.rotorVel) / 26f).coerceIn(0f, 0.5f))
                        }
                    }
                    if (state.powerReserve > 0.01f) {
                        state.balancePhase += dt * (12f + state.powerReserve * 14f)
                        state.powerReserve = (state.powerReserve - dt * 0.010f).coerceAtLeast(0f)
                    }
                    val pct = (state.powerReserve * 100f).roundToInt()
                    if (pct != reservePctUi) reservePctUi = pct
                    frameCounter += 1L
                }
            }
        }
    }

    val cardBg = if (isDark) Color(0xFF1A1D22).copy(alpha = 0.92f) else Color(0xFFF6F3EC).copy(alpha = 0.94f)
    val borderCol = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)
    val slotBg = if (isDark) Color(0xFF101216) else Color(0xFFE7E3DA)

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
            .testTag("widget_braun_rotor")
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Interactive Sapphire Exhibition Watch Rotor Dial (responds to Gyro-Z + Gravity + Thumb drag!)
            Canvas(
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(1f)
                    .pointerInput(isEditing) {
                        if (!isEditing) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                state.rotorVel = (state.rotorVel + (dragAmount.x - dragAmount.y) * 0.25f)
                                    .coerceIn(-28f, 28f)
                            }
                        }
                    }
                    .testTag("widget_braun_rotor_dial")
            ) {
                @Suppress("UNUSED_VARIABLE")
                val tick = frameCounter
                val r = size.minDimension * 0.48f
                val c = Offset(size.width * 0.5f, size.height * 0.5f)

                // Watch caseback & dark skeleton recess
                drawCircle(color = Color(0xFFB7C0CC), radius = r, center = c)
                drawCircle(color = Color(0xFF0E1014), radius = r * 0.90f, center = c)

                // Skeleton balance wheel at top
                val balC = Offset(c.x, c.y - r * 0.42f)
                val balR = r * 0.22f
                val balOsc = sin(state.balancePhase) * 0.65f
                drawCircle(color = Color(0xFFD9A648), radius = balR, center = balC, style = Stroke(2.2f))
                for (s in 0 until 3) {
                    val a = balOsc + (s * 2.0 * PI / 3.0).toFloat()
                    drawLine(Color(0xFFD9A648), balC, Offset(balC.x + cos(a) * balR, balC.y + sin(a) * balR), 1.6f)
                }
                drawCircle(color = Color(0xFFE11D48), radius = balR * 0.24f, center = balC)

                // Half-moon tungsten/brass winding rotor
                val rotA = state.rotorAngle
                val outerR = r * 0.84f
                val innerR = r * 0.26f
                val path = Path()
                val segs = 20
                for (i in 0..segs) {
                    val a = rotA - (PI / 2.0).toFloat() + (PI.toFloat() * i / segs)
                    val p = Offset(c.x + cos(a) * outerR, c.y + sin(a) * outerR)
                    if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                }
                for (i in segs downTo 0) {
                    val a = rotA - (PI / 2.0).toFloat() + (PI.toFloat() * i / segs)
                    path.lineTo(c.x + cos(a) * innerR, c.y + sin(a) * innerR)
                }
                path.close()
                drawPath(path, color = Color(0xFF475569))
                drawPath(path, color = Color.White.copy(alpha = 0.35f), style = Stroke(1.4f))

                // 24k brass perimeter weight arc
                val wPath = Path()
                for (i in 0..segs) {
                    val a = rotA - (PI * 0.44).toFloat() + (PI * 0.88 * i / segs).toFloat()
                    val p = Offset(c.x + cos(a) * (outerR - 2f), c.y + sin(a) * (outerR - 2f))
                    if (i == 0) wPath.moveTo(p.x, p.y) else wPath.lineTo(p.x, p.y)
                }
                drawPath(wPath, color = Color(0xFFE5B54F), style = Stroke(width = 6.5f, cap = StrokeCap.Round))

                // Orange pointer stripe
                drawLine(
                    color = signalOrange,
                    start = Offset(c.x + cos(rotA) * (innerR + 4f), c.y + sin(rotA) * (innerR + 4f)),
                    end = Offset(c.x + cos(rotA) * (outerR - 8f), c.y + sin(rotA) * (outerR - 8f)),
                    strokeWidth = 3.0f,
                    cap = StrokeCap.Round
                )

                // Center bearing hub
                drawCircle(color = Color(0xFFD8DEE8), radius = r * 0.22f, center = c)
                drawCircle(color = Color(0xFFD9A648), radius = r * 0.08f, center = c)
            }

            // Right: Telemetry + Power Reserve Bar + Unwind Zip Trigger
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "BRAUN ROTOR",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 0.5.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Bilek salla veya çevir · Jiroskop",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 8.5.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Segmented Power Reserve Gauge
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "ZEMBEREK",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "%$reservePctUi",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (reservePctUi > 75) signalOrange else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        val lit = (reservePctUi / 10f).roundToInt().coerceIn(0, 10)
                        for (i in 0 until 10) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(
                                        when {
                                            i >= lit -> slotBg
                                            i >= 7 -> signalOrange
                                            else -> Color(0xFFE5B54F)
                                        }
                                    )
                            )
                        }
                    }
                }

                // Tactile Unwind Spring Release Button
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (reservePctUi > 5) signalOrange else slotBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = !isEditing) {
                            if (state.powerReserve > 0.05f) {
                                state.unwinding = true
                                state.rotorVel = -24f * (0.4f + state.powerReserve)
                                haptics.eject()
                            } else {
                                // Kick-start rotor if empty!
                                state.rotorVel = 18f
                                haptics.ratchetClunk(1.1f)
                            }
                        }
                        .testTag("widget_braun_rotor_action")
                        .semantics { contentDescription = if (reservePctUi > 5) "Zembereği boşalt" else "Rotoru hızlandır" }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            tint = if (reservePctUi > 5) Color.White else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.size(5.dp))
                        Text(
                            text = if (reservePctUi > 5) "ZEMBEREK BOŞALT" else "ROTORU KUR",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp
                            ),
                            color = if (reservePctUi > 5) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
