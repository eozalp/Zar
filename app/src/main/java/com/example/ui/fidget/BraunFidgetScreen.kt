package com.example.ui.fidget

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.components.HapticStrength
import com.example.ui.components.ZarHapticController
import com.example.ui.components.braunSignalOrange
import com.example.ui.components.frostedMicroGrain
import com.example.ui.components.rememberZarHaptics
import com.example.ui.fidget.builder.BraunWorkbenchScreen
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZarVisualStyle
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

private enum class TouchCaptureMode {
    NONE,
    ORBIT_3D,
    FLYWHEEL,
    FADER_A,
    FADER_B,
    PLUNGER,
    EJECT_LATCH,
    STEEL_BALLS,
    GEAR_PRIMARY,
    RATCHET_DIAL,
    PENDULUM,
    POP_IT,
    SYNTH_KEYS,
    SAFE_DIAL,
    MAGNET_FIELD,
    SEQ_PAINT,
    WAVE_TUNE,
    LIFE_PAINT,
    ABACUS_DRAG,
    CRADLE_DRAG,
    ROTOR_SPIN,
    MAZE_NUDGE,
    MERCURY_SWIRL,
    LAUNCH_BTN,
    THROTTLE_L,
    THROTTLE_R,
    BOLT_ACTION,
    DEADBOLT_TOP,
    DEADBOLT_BOT,
    ZIPPO_FLINT,
    EDC_SLIDER,
    MECH_KEY,
    FILM_ADVANCE,
    PINBALL_PLUNGER,
    DIVER_BEZEL,
    ROTARY_DIAL,
    SPRING_COIL,
    SPRING_SPIRAL,
    EDGE_BACK_SWIPE
}

/**
 * ZAR M-01 — Braun / Dieter Rams Monolithic 3D Mechanical Fidget Instrument Screen.
 *
 * Features a real-time 3D rotatable 6-face machined monolith in the upper/center stage paired
 * with an ergonomic single-hand Braun control deck in the lower thumb zone.
 */
@Composable
fun BraunFidgetScreen(
    initialHapticEnabled: Boolean,
    initialSoundEnabled: Boolean,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onClose)

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current
    val visualStyle = LocalZarVisualStyle.current
    val isDark = visualStyle.isDark
    val signalOrange = braunSignalOrange()

    // Instant on-deck physical mute/weight/lock/bank/finish switches
    var soundOn by remember(initialSoundEnabled) { mutableStateOf(initialSoundEnabled) }
    var hapticStrength by remember(initialHapticEnabled) {
        mutableStateOf(if (initialHapticEnabled) HapticStrength.HEAVY else HapticStrength.OFF)
    }
    var isFaceLocked by remember { mutableStateOf(false) }
    var activeBankUi by remember { mutableStateOf(MonolithBank.BANK_A) }
    var activeFinish by remember { mutableStateOf(MonolithFinish.AUTO) }
    var gyroWeightUi by remember { mutableStateOf(true) }
    var showCatalogSheet by remember { mutableStateOf(false) }
    var showWorkbench by remember { mutableStateOf(false) }

    val zarHaptics = rememberZarHaptics(
        enabled = hapticStrength.active,
        soundEnabledOverride = soundOn,
        strengthOverride = hapticStrength
    )
    val latestHaptics by rememberUpdatedState(zarHaptics)
    val latestOnClose by rememberUpdatedState(onClose)

    val engine = remember { MonolithPhysicsEngine() }
    LaunchedEffect(isFaceLocked) {
        engine.isFaceLocked = isFaceLocked
        if (isFaceLocked) {
            engine.targetSnapFace = engine.findDominantFace()
        }
    }
    LaunchedEffect(gyroWeightUi) {
        engine.gyroWeightEnabled = gyroWeightUi
    }

    // Draw-phase frame invalidation trigger (read ONLY inside Canvas DrawScope -> 0 outer recompositions!)
    var frameCounter by remember { mutableLongStateOf(0L) }
    var wakeToken by remember { mutableIntStateOf(0) }

    // Discrete telemetry snapshots (recompose header only when numbers/face actually change)
    var activeFaceUi by remember { mutableStateOf(MonolithFace.VOLAN) }
    var rpmUi by remember { mutableIntStateOf(0) }
    var tensionPctUi by remember { mutableIntStateOf(18) }
    var clickCountUi by remember { mutableIntStateOf(0) }
    var activeSwitchesUi by remember { mutableIntStateOf(2) }
    var breathDriveUi by remember { mutableStateOf(false) }
    var flowPctUi by remember { mutableIntStateOf(0) }
    var overdriveCountUi by remember { mutableIntStateOf(0) }
    var tiltDegUi by remember { mutableIntStateOf(0) }
    var headingDegUi by remember { mutableIntStateOf(0) }
    var fluxUtUi by remember { mutableIntStateOf(45) }

    val palette = remember(isDark, signalOrange, activeFinish) {
        BraunMonolithPalette.forTheme(isDark, signalOrange, activeFinish)
    }

    val dispatchEvents: (List<FidgetEvent>) -> Unit = remember {
        { events ->
            val h = latestHaptics
            for (ev in events) {
                engine.applyPhysicalImpulse(ev)
                when (ev) {
                    is FidgetEvent.Tick -> h.tickPitched(ev.pitch)
                    is FidgetEvent.SwitchChanged -> if (ev.isOn) h.switchOn() else h.switchOff()
                    FidgetEvent.TapeKey -> h.tapeKey()
                    FidgetEvent.Eject -> h.eject()
                    is FidgetEvent.BallClink -> h.ballClink(ev.pitch)
                    is FidgetEvent.RatchetClunk -> h.ratchetClunk(ev.pitch)
                    FidgetEvent.SpringBoing -> h.springBoing()
                    is FidgetEvent.FaceCrossed -> h.ratchetClunk(0.95f)
                    is FidgetEvent.BubblePop -> h.bubblePop(ev.pitch)
                    is FidgetEvent.DiceClack -> h.diceClack(ev.pitch)
                    is FidgetEvent.SynthNote -> h.synthNote(ev.noteIndex)
                    FidgetEvent.OverdriveChime -> h.overdriveChime()
                }
            }
        }
    }

    // Lifecycle-safe Multi-Sensor Fusion Listener (Gyroscope + Accelerometer + Magnetometer + Light)
    // All 4 are standard zero-permission Android hardware sensors remapped via DisplayManager rotation.
    DisposableEffect(context, lifecycleOwner) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val displayManager = context.getSystemService(DisplayManager::class.java)
        val accelSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val gyroSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        val magSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        val lightSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)

        var lastShakeMs = 0L
        fun remapXY(rawX: Float, rawY: Float): Pair<Float, Float> {
            val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation
                ?: Surface.ROTATION_0
            return when (rotation) {
                Surface.ROTATION_90 -> -rawY to rawX
                Surface.ROTATION_180 -> -rawX to -rawY
                Surface.ROTATION_270 -> rawY to -rawX
                else -> rawX to rawY
            }
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ACCELEROMETER -> {
                        val rawX = event.values.getOrElse(0) { 0f }
                        val rawY = event.values.getOrElse(1) { 0f }
                        val rawZ = event.values.getOrElse(2) { 9.81f }
                        val (screenAx, screenAy) = remapXY(rawX, rawY)
                        engine.sensor.onAccelerometer(screenAx, screenAy, rawZ)

                        // Tilt right -> positive X; tilt forward -> positive Y
                        val normX = (-screenAx / 6.2f).coerceIn(-1f, 1f)
                        val normY = ((screenAy - 4.2f) / 6.2f).coerceIn(-1f, 1f)
                        engine.updateSensorTilt(normX, normY)

                        // Shake-to-roll Braun Dice on Face 07!
                        val accelMag = kotlin.math.sqrt(rawX * rawX + rawY * rawY + rawZ * rawZ)
                        val nowMs = System.currentTimeMillis()
                        if (accelMag > 17.5f &&
                            nowMs - lastShakeMs > 550L &&
                            engine.activeBank == MonolithBank.BANK_B &&
                            engine.activeFace == MonolithFace.VOLAN
                        ) {
                            lastShakeMs = nowMs
                            val ev = ArrayList<FidgetEvent>(2)
                            engine.bankB.rollDice(ev)
                            dispatchEvents(ev)
                            wakeToken += 1
                            frameCounter += 1L
                        } else if (engine.activeBank == MonolithBank.BANK_E ||
                            engine.activeFace == MonolithFace.BULUB ||
                            (engine.activeBank != MonolithBank.BANK_A && engine.activeFace == MonolithFace.SARKAC) ||
                            engine.sensor.linearJoltMag > 2.2f ||
                            abs(normX) > 0.08f || abs(normY) > 0.08f
                        ) {
                            if (engine.sensor.linearJoltMag > 2.2f) wakeToken += 1
                            frameCounter += 1L
                        }
                    }
                    Sensor.TYPE_GYROSCOPE -> {
                        val rawGx = event.values.getOrElse(0) { 0f }
                        val rawGy = event.values.getOrElse(1) { 0f }
                        val rawGz = event.values.getOrElse(2) { 0f }
                        val (screenGx, screenGy) = remapXY(rawGx, rawGy)
                        engine.sensor.onGyroscope(screenGx, screenGy, rawGz)
                        if (engine.gyroWeightEnabled && (abs(screenGx) + abs(screenGy) + abs(rawGz)) > 0.16f) {
                            wakeToken += 1
                            frameCounter += 1L
                        }
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        val rawMx = event.values.getOrElse(0) { 0f }
                        val rawMy = event.values.getOrElse(1) { 0f }
                        val rawMz = event.values.getOrElse(2) { 0f }
                        val (screenMx, screenMy) = remapXY(rawMx, rawMy)
                        engine.sensor.onMagnetometer(screenMx, screenMy, rawMz)
                        if (engine.activeBank == MonolithBank.BANK_E && engine.activeFace == MonolithFace.CARK) {
                            frameCounter += 1L
                        }
                    }
                    Sensor.TYPE_LIGHT -> {
                        val lux = event.values.getOrElse(0) { 220f }
                        engine.sensor.onLight(lux)
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        fun register() {
            if (accelSensor != null) {
                sensorManager.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_GAME)
            }
            if (gyroSensor != null) {
                sensorManager.registerListener(listener, gyroSensor, SensorManager.SENSOR_DELAY_GAME)
            }
            if (magSensor != null) {
                sensorManager.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_UI)
            }
            if (lightSensor != null) {
                sensorManager.registerListener(listener, lightSensor, SensorManager.SENSOR_DELAY_UI)
            }
        }

        fun unregister() {
            sensorManager?.unregisterListener(listener)
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> register()
                Lifecycle.Event.ON_PAUSE -> unregister()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            register()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            unregister()
        }
    }

    // 60-120fps Frame-Synced Physics Loop (sleeps automatically when monolith is completely idle)
    LaunchedEffect(Unit) {
        val frameEvents = ArrayList<FidgetEvent>(8)
        var lastNanos = 0L
        while (true) {
            val moving = withFrameNanos { now ->
                val dt = if (lastNanos == 0L) 0.016f else ((now - lastNanos) / 1_000_000_000f)
                lastNanos = now
                frameEvents.clear()
                val active = engine.step(dt, frameEvents)
                if (frameEvents.isNotEmpty()) {
                    dispatchEvents(frameEvents)
                }
                frameCounter += 1L

                // Sync discrete header telemetry without unnecessary recompositions
                if (activeFaceUi != engine.activeFace) activeFaceUi = engine.activeFace
                val curRpm = engine.flywheelRpm
                if (rpmUi != curRpm) rpmUi = curRpm
                val curTension = (engine.springTension * 100f).roundToInt()
                if (tensionPctUi != curTension) tensionPctUi = curTension
                if (clickCountUi != engine.odometerCount) clickCountUi = engine.odometerCount
                val curSw = engine.activeSwitchCount
                if (activeSwitchesUi != curSw) activeSwitchesUi = curSw
                if (breathDriveUi != engine.escapementDriveOn) breathDriveUi = engine.escapementDriveOn
                val curFlow = (engine.bankB.flowEnergy * 100f).roundToInt()
                if (flowPctUi != curFlow) flowPctUi = curFlow
                if (overdriveCountUi != engine.bankB.overdriveCount) overdriveCountUi = engine.bankB.overdriveCount
                val curTilt = engine.bankE.levelTiltDeg.roundToInt()
                if (tiltDegUi != curTilt) tiltDegUi = curTilt
                if (headingDegUi != engine.bankE.compassHeadingDeg) headingDegUi = engine.bankE.compassHeadingDeg
                val curFlux = engine.bankE.compassFluxUt.roundToInt()
                if (fluxUtUi != curFlux) fluxUtUi = curFlux

                active
            }
            if (!moving) {
                lastNanos = 0L
                val snapWake = wakeToken
                while (snapWake == wakeToken && !engine.isOrbitDragging && !engine.escapementDriveOn && engine.activeBank != MonolithBank.BANK_E) {
                    delay(48L)
                }
            }
        }
    }

    val stageBgBrush = remember(isDark) {
        if (isDark) {
            Brush.radialGradient(
                colors = listOf(Color(0xFF21242B), Color(0xFF131519), Color(0xFF0C0D10))
            )
        } else {
            Brush.radialGradient(
                colors = listOf(Color(0xFFF7F5F0), Color(0xFFEBE7DF), Color(0xFFDFDAD0))
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(stageBgBrush)
            .frostedMicroGrain(alpha = if (isDark) 0.025f else 0.032f, cornerRadius = 0.dp)
            .testTag("braun_fidget_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.Center)
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // 1. TOP BRAUN INSTRUMENT TELEMETRY HEADER + LIVE FLOW VU METER
            BraunFidgetHeader(
                activeBank = activeBankUi,
                activeFace = activeFaceUi,
                activeFinish = activeFinish,
                gyroWeightOn = gyroWeightUi,
                rpm = rpmUi,
                tensionPct = tensionPctUi,
                clicks = clickCountUi,
                tiltDeg = tiltDegUi,
                headingDeg = headingDegUi,
                fluxUt = fluxUtUi,
                flowPct = flowPctUi,
                overdriveCount = overdriveCountUi,
                signalOrange = signalOrange,
                isDark = isDark,
                onToggleGyroWeight = {
                    gyroWeightUi = !gyroWeightUi
                    if (gyroWeightUi) zarHaptics.switchOn() else zarHaptics.switchOff()
                    wakeToken += 1
                },
                onCycleFinish = {
                    activeFinish = activeFinish.next()
                    zarHaptics.ratchetClunk(1.08f)
                },
                onOpenCatalog = {
                    showCatalogSheet = true
                    zarHaptics.tickPitched(1.12f)
                },
                onOpenWorkbench = {
                    showWorkbench = true
                    zarHaptics.ratchetClunk(1.12f)
                },
                onBack = onClose
            )

            // 2. CENTER 3D MONOLITH STAGE (Interactive 6-Face 3D Sculptural Engine)
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("fidget_monolith_stage"),
                contentAlignment = Alignment.Center
            ) {
                val edgeSwipeZonePx = with(density) { 28.dp.toPx() }
                val backSwipeTriggerPx = with(density) { 78.dp.toPx() }

                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(isFaceLocked) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                val cx = w * 0.5f
                                val cy = h * 0.48f
                                val focalScale = minOf(w, h) * 1.18f

                                val velocityTracker = VelocityTracker()
                                velocityTracker.addPosition(down.uptimeMillis, down.position)
                                val gestureEvents = ArrayList<FidgetEvent>(4)

                                val dominant = engine.findDominantFace()
                                val uvHit = engine.unprojectTouchToFaceUV(
                                    face = dominant,
                                    sx = down.position.x,
                                    sy = down.position.y,
                                    centerX = cx,
                                    centerY = cy,
                                    focalScale = focalScale
                                )
                                val normalZ = engine.rotate3D(dominant.normal).z

                                var mode = TouchCaptureMode.NONE
                                var lastAngle = 0f
                                var angularVel = 0f
                                var lastTimeMs = down.uptimeMillis
                                var ratchetAccumU = 0f
                                var lastPos = down.position

                                if (down.position.x < edgeSwipeZonePx) {
                                    mode = TouchCaptureMode.EDGE_BACK_SWIPE
                                } else if (uvHit != null && normalZ > 0.62f) {
                                    val (u, v) = uvHit
                                    mode = routeFaceTouchDown(
                                        engine = engine,
                                        face = dominant,
                                        u = u,
                                        v = v,
                                        events = gestureEvents
                                    )
                                    when (mode) {
                                        TouchCaptureMode.FLYWHEEL -> {
                                            lastAngle = atan2(v, u)
                                            engine.flywheelVel = 0f
                                        }
                                        TouchCaptureMode.GEAR_PRIMARY -> {
                                            lastAngle = atan2(v + 0.22f, u + 0.23f)
                                            engine.primaryGearVel = 0f
                                        }
                                        TouchCaptureMode.PENDULUM -> {
                                            val ang = atan2(u, (v + 0.56f).coerceAtLeast(0.08f))
                                            engine.dragPendulumTo(ang)
                                        }
                                        TouchCaptureMode.SAFE_DIAL -> {
                                            lastAngle = atan2(v - 0.06f, u)
                                            engine.bankB.safeVel = 0f
                                        }
                                        TouchCaptureMode.MAGNET_FIELD -> {
                                            engine.bankB.updateMagnetPointer(u, v, gestureEvents)
                                        }
                                        TouchCaptureMode.WAVE_TUNE -> {
                                            engine.bankC.tuneWaveFromUV(u, v, engine.bankB, gestureEvents)
                                        }
                                        TouchCaptureMode.ABACUS_DRAG -> {
                                            val row = (((v + 0.68f) / 1.20f) * 5f).toInt().coerceIn(0, 4)
                                            engine.bankC.dragAbacusBead(row, u, engine.bankB, gestureEvents)
                                        }
                                        TouchCaptureMode.CRADLE_DRAG -> {
                                            engine.bankD.dragCradle(u)
                                        }
                                        TouchCaptureMode.ROTOR_SPIN -> {
                                            lastAngle = atan2(v + 0.05f, u)
                                            engine.bankE.rotorVel = 0f
                                        }
                                        TouchCaptureMode.DIVER_BEZEL -> {
                                            lastAngle = atan2(v, u)
                                            engine.bankG.bezelVel = 0f
                                        }
                                        TouchCaptureMode.ROTARY_DIAL -> {
                                            lastAngle = atan2(v - 0.12f, u)
                                        }
                                        TouchCaptureMode.ZIPPO_FLINT -> {
                                            lastAngle = atan2(v + 0.20f, u - 0.24f)
                                        }
                                        TouchCaptureMode.NONE -> {
                                            mode = TouchCaptureMode.ORBIT_3D
                                        }
                                        else -> Unit
                                    }
                                } else {
                                    mode = TouchCaptureMode.ORBIT_3D
                                }

                                if (gestureEvents.isNotEmpty()) {
                                    dispatchEvents(gestureEvents)
                                    gestureEvents.clear()
                                }
                                wakeToken += 1
                                frameCounter += 1L

                                var totalDx = 0f
                                var totalDy = 0f

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                        ?: event.changes.firstOrNull()
                                        ?: break
                                    if (!change.pressed) break

                                    val pos = change.position
                                    val dx = pos.x - lastPos.x
                                    val dy = pos.y - lastPos.y
                                    totalDx += dx
                                    totalDy += dy
                                    val dtSec = ((change.uptimeMillis - lastTimeMs).coerceAtLeast(1L)) / 1000f
                                    lastTimeMs = change.uptimeMillis
                                    lastPos = pos
                                    velocityTracker.addPosition(change.uptimeMillis, pos)

                                    when (mode) {
                                        TouchCaptureMode.EDGE_BACK_SWIPE -> {
                                            if (totalDx > backSwipeTriggerPx && abs(totalDx) > abs(totalDy) * 1.3f) {
                                                latestHaptics.eject()
                                                latestOnClose()
                                                break
                                            }
                                        }
                                        TouchCaptureMode.ORBIT_3D -> {
                                            if (!engine.isFaceLocked) {
                                                engine.applyOrbitDrag(
                                                    deltaYaw = dx / (focalScale * 0.34f),
                                                    deltaPitch = -dy / (focalScale * 0.34f),
                                                    events = gestureEvents
                                                )
                                            } else if (totalDx > backSwipeTriggerPx * 1.25f && abs(totalDx) > abs(totalDy) * 1.6f) {
                                                latestHaptics.eject()
                                                latestOnClose()
                                                break
                                            }
                                        }
                                        TouchCaptureMode.FLYWHEEL -> {
                                            val curUv = engine.unprojectTouchToFaceUV(dominant, pos.x, pos.y, cx, cy, focalScale)
                                            if (curUv != null) {
                                                val ang = atan2(curUv.second, curUv.first)
                                                val delta = engine.shortestAngleDelta(lastAngle, ang)
                                                lastAngle = ang
                                                angularVel = angularVel * 0.45f + (delta / dtSec) * 0.55f
                                                engine.spinFlywheelBy(delta, gestureEvents)
                                            }
                                        }
                                        TouchCaptureMode.FADER_A, TouchCaptureMode.FADER_B -> {
                                            val curUv = engine.unprojectTouchToFaceUV(dominant, pos.x, pos.y, cx, cy, focalScale)
                                            if (curUv != null) {
                                                val norm = ((curUv.first + 0.60f) / 1.20f).coerceIn(0f, 1f)
                                                engine.setFader(mode == TouchCaptureMode.FADER_A, norm, gestureEvents)
                                            }
                                        }
                                        TouchCaptureMode.STEEL_BALLS -> {
                                            val curUv = engine.unprojectTouchToFaceUV(dominant, pos.x, pos.y, cx, cy, focalScale)
                                            if (curUv != null && hypot(dx, dy) > 1.5f) {
                                                val vx = (dx / (focalScale * 0.14f)) / dtSec.coerceAtLeast(0.012f)
                                                val vy = (dy / (focalScale * 0.14f)) / dtSec.coerceAtLeast(0.012f)
                                                engine.impulseBallsAt(curUv.first, curUv.second, vx * 0.14f, vy * 0.14f, gestureEvents)
                                            }
                                        }
                                        TouchCaptureMode.GEAR_PRIMARY -> {
                                            val curUv = engine.unprojectTouchToFaceUV(dominant, pos.x, pos.y, cx, cy, focalScale)
                                            if (curUv != null) {
                                                val ang = atan2(curUv.second + 0.22f, curUv.first + 0.23f)
                                                val delta = engine.shortestAngleDelta(lastAngle, ang)
                                                lastAngle = ang
                                                angularVel = angularVel * 0.45f + (delta / dtSec) * 0.55f
                                                engine.spinPrimaryGearBy(delta, gestureEvents)
                                            }
                                        }
                                        TouchCaptureMode.RATCHET_DIAL -> {
                                            ratchetAccumU += dx
                                            val stepPx = 46f
                                            if (abs(ratchetAccumU) >= stepPx) {
                                                val dir = if (ratchetAccumU > 0f) 1 else -1
                                                ratchetAccumU -= dir * stepPx
                                                engine.stepRatchetSelector(dir, gestureEvents)
                                            }
                                        }
                                        TouchCaptureMode.PENDULUM -> {
                                            val curUv = engine.unprojectTouchToFaceUV(dominant, pos.x, pos.y, cx, cy, focalScale)
                                            if (curUv != null) {
                                                val ang = atan2(curUv.first, (curUv.second + 0.56f).coerceAtLeast(0.08f))
                                                engine.dragPendulumTo(ang)
                                            }
                                        }
                                        TouchCaptureMode.EJECT_LATCH -> {
                                            if (totalDx > 36f && engine.ejectLeverPull < 0.2f) {
                                                engine.triggerEjectReset(gestureEvents)
                                            }
                                        }
                                        TouchCaptureMode.POP_IT -> {
                                            val curUv = engine.unprojectTouchToFaceUV(dominant, pos.x, pos.y, cx, cy, focalScale)
                                            if (curUv != null) {
                                                val bIdx = hitPopItBubble(curUv.first, curUv.second)
                                                if (bIdx != -1 && !engine.bankB.popped[bIdx]) {
                                                    engine.bankB.popBubble(bIdx, gestureEvents)
                                                }
                                            }
                                        }
                                        TouchCaptureMode.SYNTH_KEYS -> {
                                            val curUv = engine.unprojectTouchToFaceUV(dominant, pos.x, pos.y, cx, cy, focalScale)
                                            if (curUv != null && curUv.second in -0.22f..0.78f) {
                                                val kIdx = (((curUv.first + 0.72f) / 1.44f) * 7f).toInt().coerceIn(0, 6)
                                                if (kIdx != engine.bankB.lastPlayedNote) {
                                                    engine.bankB.releaseSynthKeys()
                                                    engine.bankB.pressSynthKey(kIdx, gestureEvents)
                                                }
                                            }
                                        }
                                        TouchCaptureMode.SAFE_DIAL -> {
                                            val curUv = engine.unprojectTouchToFaceUV(dominant, pos.x, pos.y, cx, cy, focalScale)
                                            if (curUv != null) {
                                                val ang = atan2(curUv.second - 0.06f, curUv.first)
                                                val delta = engine.shortestAngleDelta(lastAngle, ang)
                                                lastAngle = ang
                                                angularVel = angularVel * 0.45f + (delta / dtSec) * 0.55f
                                                engine.bankB.spinSafeBy(delta, gestureEvents)
                                            }
                                        }
                                        TouchCaptureMode.MAGNET_FIELD -> {
                                            val curUv = engine.unprojectTouchToFaceUV(dominant, pos.x, pos.y, cx, cy, focalScale)
                                            if (curUv != null) {
                                                engine.bankB.updateMagnetPointer(curUv.first, curUv.second, gestureEvents)
                                            }
                                        }
                                        TouchCaptureMode.SEQ_PAINT -> {
                                            val curUv = engine.unprojectTouchToFaceUV(dominant, pos.x, pos.y, cx, cy, focalScale)
                                            if (curUv != null && curUv.second in -0.58f..0.42f && abs(curUv.first) <= 0.74f) {
                                                val col = (((curUv.first + 0.72f) / 1.44f) * 4f).toInt().coerceIn(0, 3)
                                                val row = (((curUv.second + 0.58f) / 1.00f) * 4f).toInt().coerceIn(0, 3)
                                                engine.bankC.setSeqPadOn(row, col, engine.bankB, gestureEvents)
                                            }
                                        }
                                        TouchCaptureMode.WAVE_TUNE -> {
                                            val curUv = engine.unprojectTouchToFaceUV(dominant, pos.x, pos.y, cx, cy, focalScale)
                                            if (curUv != null) {
                                                engine.bankC.tuneWaveFromUV(curUv.first, curUv.second, engine.bankB, gestureEvents)
                                            }
                                        }
                                        TouchCaptureMode.LIFE_PAINT -> {
                                            val curUv = engine.unprojectTouchToFaceUV(dominant, pos.x, pos.y, cx, cy, focalScale)
                                            if (curUv != null && curUv.second in -0.70f..0.44f && abs(curUv.first) <= 0.70f) {
                                                val col = (((curUv.first + 0.66f) / 1.32f) * 8f).toInt().coerceIn(0, 7)
                                                val row = (((curUv.second + 0.68f) / 1.08f) * 8f).toInt().coerceIn(0, 7)
                                                engine.bankC.toggleLifeCell(row, col, forceAlive = true, engine.bankB, gestureEvents)
                                            }
                                        }
                                        TouchCaptureMode.ABACUS_DRAG -> {
                                            val curUv = engine.unprojectTouchToFaceUV(dominant, pos.x, pos.y, cx, cy, focalScale)
                                            if (curUv != null) {
                                                val row = (((curUv.second + 0.68f) / 1.20f) * 5f).toInt().coerceIn(0, 4)
                                                engine.bankC.dragAbacusBead(row, curUv.first, engine.bankB, gestureEvents)
                                            }
                                        }
                                        TouchCaptureMode.CRADLE_DRAG -> {
                                            val curUv = engine.unprojectTouchToFaceUV(dominant, pos.x, pos.y, cx, cy, focalScale)
                                            if (curUv != null) {
                                                engine.bankD.dragCradle(curUv.first)
                                            }
                                        }
                                        TouchCaptureMode.ROTOR_SPIN -> {
                                            val curUv = engine.unprojectTouchToFaceUV(dominant, pos.x, pos.y, cx, cy, focalScale)
                                            if (curUv != null) {
                                                val ang = atan2(curUv.second + 0.05f, curUv.first)
                                                val delta = engine.shortestAngleDelta(lastAngle, ang)
                                                lastAngle = ang
                                                angularVel = angularVel * 0.45f + (delta / dtSec) * 0.55f
                                                engine.bankE.spinRotorBy(delta, engine.bankB, gestureEvents)
                                            }
                                        }
                                        TouchCaptureMode.MAZE_NUDGE -> {
                                            if (hypot(dx, dy) > 1.5f) {
                                                val vx = (dx / (focalScale * 0.14f)) / dtSec.coerceAtLeast(0.014f)
                                                val vy = (dy / (focalScale * 0.14f)) / dtSec.coerceAtLeast(0.014f)
                                                engine.bankE.nudgeMazeBall(vx * 0.10f, vy * 0.10f)
                                            }
                                        }
                                        TouchCaptureMode.MERCURY_SWIRL -> {
                                            val curUv = engine.unprojectTouchToFaceUV(dominant, pos.x, pos.y, cx, cy, focalScale)
                                            if (curUv != null && hypot(dx, dy) > 1.2f) {
                                                val vx = (dx / (focalScale * 0.14f)) / dtSec.coerceAtLeast(0.012f)
                                                val vy = (dy / (focalScale * 0.14f)) / dtSec.coerceAtLeast(0.012f)
                                                engine.bankE.swirlMercuryAt(
                                                    curUv.first,
                                                    curUv.second,
                                                    vx * 0.16f,
                                                    vy * 0.16f,
                                                    engine.bankB,
                                                    gestureEvents
                                                )
                                            }
                                        }
                                        TouchCaptureMode.THROTTLE_L, TouchCaptureMode.THROTTLE_R -> {
                                            val curUv = engine.unprojectTouchToFaceUV(dominant, pos.x, pos.y, cx, cy, focalScale)
                                            if (curUv != null) {
                                                val norm = ((0.58f - curUv.second) / 1.18f).coerceIn(0f, 1f)
                                                engine.bankF.setThrottle(mode == TouchCaptureMode.THROTTLE_L, norm, engine.bankB, gestureEvents)
                                            }
                                        }
                                        TouchCaptureMode.BOLT_ACTION -> {
                                            val curUv = engine.unprojectTouchToFaceUV(dominant, pos.x, pos.y, cx, cy, focalScale)
                                            if (curUv != null) {
                                                engine.bankF.dragBolt(curUv.first, curUv.second, engine.bankB, gestureEvents)
                                            }
                                        }
                                        TouchCaptureMode.DEADBOLT_TOP, TouchCaptureMode.DEADBOLT_BOT -> {
                                            val curUv = engine.unprojectTouchToFaceUV(dominant, pos.x, pos.y, cx, cy, focalScale)
                                            if (curUv != null) {
                                                val norm = ((curUv.first + 0.56f) / 1.06f).coerceIn(0f, 1f)
                                                engine.bankF.slideDeadbolt(mode == TouchCaptureMode.DEADBOLT_TOP, norm, engine.bankB, gestureEvents)
                                            }
                                        }
                                        TouchCaptureMode.ZIPPO_FLINT -> {
                                            val curUv = engine.unprojectTouchToFaceUV(dominant, pos.x, pos.y, cx, cy, focalScale)
                                            if (curUv != null) {
                                                val ang = atan2(curUv.second + 0.20f, curUv.first - 0.24f)
                                                val delta = engine.shortestAngleDelta(lastAngle, ang)
                                                lastAngle = ang
                                                if (abs(delta) > 0.04f) {
                                                    engine.bankF.flickFlintWheel(delta, engine.bankB, gestureEvents)
                                                }
                                            }
                                        }
                                        TouchCaptureMode.EDC_SLIDER -> {
                                            val curUv = engine.unprojectTouchToFaceUV(dominant, pos.x, pos.y, cx, cy, focalScale)
                                            if (curUv != null) {
                                                engine.bankF.dragEdcSlider(curUv.first, curUv.second, engine.bankB, gestureEvents)
                                            }
                                        }
                                        TouchCaptureMode.FILM_ADVANCE -> {
                                            val curUv = engine.unprojectTouchToFaceUV(dominant, pos.x, pos.y, cx, cy, focalScale)
                                            if (curUv != null) {
                                                val norm = ((curUv.first + 0.15f) / 0.80f).coerceIn(0f, 1f)
                                                engine.bankG.sweepFilmAdvance(norm, engine.bankB, gestureEvents)
                                            }
                                        }
                                        TouchCaptureMode.PINBALL_PLUNGER -> {
                                            val curUv = engine.unprojectTouchToFaceUV(dominant, pos.x, pos.y, cx, cy, focalScale)
                                            if (curUv != null) {
                                                val norm = ((curUv.second - 0.22f) / 0.52f).coerceIn(0f, 1f)
                                                engine.bankG.pullPinballPlunger(norm, gestureEvents)
                                            }
                                        }
                                        TouchCaptureMode.DIVER_BEZEL -> {
                                            val curUv = engine.unprojectTouchToFaceUV(dominant, pos.x, pos.y, cx, cy, focalScale)
                                            if (curUv != null) {
                                                val ang = atan2(curUv.second, curUv.first)
                                                val delta = engine.shortestAngleDelta(lastAngle, ang)
                                                lastAngle = ang
                                                angularVel = angularVel * 0.45f + (delta / dtSec) * 0.55f
                                                engine.bankG.spinBezelBy(delta, engine.bankB, gestureEvents)
                                            }
                                        }
                                        TouchCaptureMode.ROTARY_DIAL -> {
                                            val curUv = engine.unprojectTouchToFaceUV(dominant, pos.x, pos.y, cx, cy, focalScale)
                                            if (curUv != null) {
                                                val ang = atan2(curUv.second - 0.12f, curUv.first)
                                                val delta = engine.shortestAngleDelta(lastAngle, ang)
                                                lastAngle = ang
                                                engine.bankG.dragRotaryBy(delta)
                                            }
                                        }
                                        TouchCaptureMode.SPRING_COIL -> {
                                            val curUv = engine.unprojectTouchToFaceUV(dominant, pos.x, pos.y, cx, cy, focalScale)
                                            if (curUv != null) {
                                                val norm = (curUv.second / 0.54f).coerceIn(-0.95f, 0.95f)
                                                engine.bankG.dragHelicalCoil(norm, gestureEvents)
                                            }
                                        }
                                        TouchCaptureMode.SPRING_SPIRAL -> {
                                            val curUv = engine.unprojectTouchToFaceUV(dominant, pos.x, pos.y, cx, cy, focalScale)
                                            if (curUv != null) {
                                                val norm = ((0.55f - curUv.second) / 1.10f).coerceIn(0f, 1f)
                                                engine.bankG.windSpiralSpring(norm, gestureEvents)
                                            }
                                        }
                                        else -> Unit
                                    }

                                    if (gestureEvents.isNotEmpty()) {
                                        dispatchEvents(gestureEvents)
                                        gestureEvents.clear()
                                    }
                                    change.consume()
                                    wakeToken += 1
                                    frameCounter += 1L
                                }

                                // Gesture release: apply physical momentum & spring returns
                                val vel = velocityTracker.calculateVelocity()
                                when (mode) {
                                    TouchCaptureMode.ORBIT_3D -> {
                                        engine.releaseOrbitFling(
                                            velYaw = vel.x / (focalScale * 0.36f),
                                            velPitch = -vel.y / (focalScale * 0.36f)
                                        )
                                    }
                                    TouchCaptureMode.FLYWHEEL -> {
                                        engine.releaseFlywheelFling(angularVel)
                                    }
                                    TouchCaptureMode.GEAR_PRIMARY -> {
                                        engine.releaseGearFling(angularVel)
                                    }
                                    TouchCaptureMode.PLUNGER -> {
                                        engine.releaseAllPlungers()
                                    }
                                    TouchCaptureMode.PENDULUM -> {
                                        engine.releasePendulum(gestureEvents)
                                    }
                                    TouchCaptureMode.SYNTH_KEYS -> {
                                        engine.bankB.releaseSynthKeys()
                                    }
                                    TouchCaptureMode.SAFE_DIAL -> {
                                        engine.bankB.releaseSafeFling(angularVel)
                                    }
                                    TouchCaptureMode.MAGNET_FIELD -> {
                                        engine.bankB.releaseMagnetPointer()
                                    }
                                    TouchCaptureMode.ABACUS_DRAG -> {
                                        engine.bankC.releaseAbacusDrag()
                                    }
                                    TouchCaptureMode.CRADLE_DRAG -> {
                                        engine.bankD.releaseCradle(engine.bankB, gestureEvents)
                                    }
                                    TouchCaptureMode.ROTOR_SPIN -> {
                                        engine.bankE.releaseRotorFling(angularVel)
                                    }
                                    TouchCaptureMode.LAUNCH_BTN -> {
                                        engine.bankF.releaseLaunchButton()
                                    }
                                    TouchCaptureMode.BOLT_ACTION -> {
                                        if (hypot(totalDx, totalDy) < 16f) {
                                            engine.bankF.boltDragging = false
                                            engine.bankF.tapBoltQuickAction(engine.bankB, gestureEvents)
                                        } else {
                                            engine.bankF.releaseBolt(engine.bankB, gestureEvents)
                                        }
                                    }
                                    TouchCaptureMode.EDC_SLIDER -> {
                                        engine.bankF.releaseEdcSlider(gestureEvents)
                                    }
                                    TouchCaptureMode.MECH_KEY -> {
                                        engine.bankG.releaseAllMechSwitches(gestureEvents)
                                    }
                                    TouchCaptureMode.FILM_ADVANCE -> {
                                        engine.bankG.releaseFilmAdvance()
                                    }
                                    TouchCaptureMode.PINBALL_PLUNGER -> {
                                        if (hypot(totalDx, totalDy) < 14f) {
                                            engine.bankG.quickLaunchPinball(engine.bankB, gestureEvents)
                                        } else {
                                            engine.bankG.releasePinballPlunger(engine.bankB, gestureEvents)
                                        }
                                    }
                                    TouchCaptureMode.DIVER_BEZEL -> {
                                        engine.bankG.releaseBezelFling(angularVel)
                                    }
                                    TouchCaptureMode.ROTARY_DIAL -> {
                                        if (hypot(totalDx, totalDy) < 18f) {
                                            engine.bankG.quickDialDigit(engine.bankG.rotarySelectedDigit, engine.bankB, gestureEvents)
                                        } else {
                                            engine.bankG.releaseRotaryDial(engine.bankB, gestureEvents)
                                        }
                                    }
                                    TouchCaptureMode.SPRING_COIL -> {
                                        engine.bankG.releaseHelicalCoil(engine.bankB, gestureEvents)
                                    }
                                    TouchCaptureMode.SPRING_SPIRAL -> {
                                        engine.bankG.releaseSpiralSpring(engine.bankB, gestureEvents)
                                    }
                                    else -> Unit
                                }
                                if (gestureEvents.isNotEmpty()) {
                                    dispatchEvents(gestureEvents)
                                    gestureEvents.clear()
                                }
                                wakeToken += 1
                                frameCounter += 1L
                            }
                        }
                ) {
                    // Read draw-phase counter so ONLY this Canvas invalidates at 60-120fps
                    @Suppress("UNUSED_VARIABLE")
                    val tick = frameCounter

                    val cx = size.width * 0.5f
                    val cy = size.height * 0.48f
                    val focalScale = engine.effectiveFocalScale(minOf(size.width, size.height) * 1.18f)

                    // Subtle studio calibration crosshairs on backdrop
                    val crossColor = palette.inkSubtle.copy(alpha = if (isDark) 0.14f else 0.18f)
                    drawLine(crossColor, Offset(cx - 18f, cy), Offset(cx + 18f, cy), strokeWidth = 1f)
                    drawLine(crossColor, Offset(cx, cy - 18f), Offset(cx, cy + 18f), strokeWidth = 1f)

                    // Ground shadow + depth-sorted visible 3D faces
                    drawMonolithGroundShadow(engine, cx, cy, focalScale, palette)
                    val visibleFaces = engine.computeVisibleFaces(cx, cy, focalScale)
                    for (proj in visibleFaces) {
                        drawMonolithFace(
                            engine = engine,
                            projection = proj,
                            centerX = cx,
                            centerY = cy,
                            focalScale = focalScale,
                            palette = palette,
                            isDark = isDark
                        )
                    }
                }

                // Subtle bottom-of-stage active face hint pill (non-blocking)
                val faceDescriptor = activeFaceUi.descriptorFor(activeBankUi)
                val hintText = if (activeBankUi == MonolithBank.BANK_A && activeFaceUi == MonolithFace.SARKAC && breathDriveUi) {
                    "4-4-4-4 ritmik nefes eşapmanı aktif"
                } else {
                    faceDescriptor.hint
                }
                Text(
                    text = hintText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        letterSpacing = 0.1.sp
                    ),
                    color = palette.inkSubtle.copy(alpha = 0.88f),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }

            // 3. LOWER INTEGRATED SINGLE-HAND BRAUN CONTROL DECK (Thumb Zone)
            BraunControlDeck(
                activeBank = activeBankUi,
                activeFace = activeFaceUi,
                soundOn = soundOn,
                hapticStrength = hapticStrength,
                isFaceLocked = isFaceLocked,
                activeSwitches = activeSwitchesUi,
                signalOrange = signalOrange,
                isDark = isDark,
                onSwitchBank = { bank ->
                    val ev = ArrayList<FidgetEvent>(3)
                    engine.switchBank(bank, ev)
                    dispatchEvents(ev)
                    activeBankUi = bank
                    wakeToken += 1
                    frameCounter += 1L
                },
                onSelectFace = { face ->
                    val ev = ArrayList<FidgetEvent>(2)
                    engine.snapToFace(face, ev)
                    dispatchEvents(ev)
                    activeFaceUi = face
                    wakeToken += 1
                    frameCounter += 1L
                },
                onOrbitScrub = { deltaYaw ->
                    val ev = ArrayList<FidgetEvent>(2)
                    val prevLock = engine.isFaceLocked
                    engine.isFaceLocked = false
                    engine.applyOrbitDrag(deltaYaw, 0f, ev)
                    engine.isFaceLocked = prevLock
                    dispatchEvents(ev)
                    wakeToken += 1
                    frameCounter += 1L
                },
                onOrbitScrubEnd = {
                    engine.isOrbitDragging = false
                    engine.targetSnapFace = engine.findDominantFace()
                    wakeToken += 1
                    frameCounter += 1L
                },
                onToggleSound = {
                    soundOn = !soundOn
                    if (soundOn) zarHaptics.switchOn() else zarHaptics.switchOff()
                },
                onCycleHapticStrength = {
                    hapticStrength = hapticStrength.next()
                    engine.applyPhysicalImpulse(FidgetEvent.SwitchChanged(hapticStrength.active))
                    wakeToken += 1
                },
                onToggleLock = {
                    isFaceLocked = !isFaceLocked
                    if (isFaceLocked) zarHaptics.safetyLock() else zarHaptics.switchOff()
                },
                onMechanicalUnwind = {
                    val ev = ArrayList<FidgetEvent>(2)
                    engine.triggerMechanicalUnwind(ev)
                    dispatchEvents(ev)
                    wakeToken += 1
                    frameCounter += 1L
                }
            )
            // Fire an immediate hardware test snap whenever user cycles haptic strength (LIGHT / HEAVY / MAX)
            var didInitStrength by remember { mutableStateOf(false) }
            LaunchedEffect(hapticStrength) {
                if (didInitStrength && hapticStrength.active) {
                    zarHaptics.ratchetClunk(if (hapticStrength == HapticStrength.MAX) 1.12f else 1.0f)
                }
                didInitStrength = true
            }
        }

        if (showCatalogSheet) {
            MonolithCatalogSheet(
                activeBank = activeBankUi,
                activeFace = activeFaceUi,
                signalOrange = signalOrange,
                isDark = isDark,
                onSelectMechanism = { targetBank, targetFace ->
                    val ev = ArrayList<FidgetEvent>(4)
                    engine.switchBank(targetBank, ev)
                    engine.snapToFace(targetFace, ev)
                    dispatchEvents(ev)
                    activeBankUi = targetBank
                    activeFaceUi = targetFace
                    showCatalogSheet = false
                    wakeToken += 1
                    frameCounter += 1L
                },
                onDismiss = { showCatalogSheet = false }
            )
        }

        if (showWorkbench) {
            BraunWorkbenchScreen(
                soundOn = soundOn,
                hapticStrength = hapticStrength,
                onClose = {
                    showWorkbench = false
                    zarHaptics.switchOff()
                }
            )
        }
    }
}

private fun hitPopItBubble(u: Float, v: Float): Int {
    val coords = floatArrayOf(-0.46f, 0f, 0.46f)
    for (row in 0 until 3) {
        for (col in 0 until 3) {
            if (hypot(u - coords[col], v - coords[row]) <= 0.22f) {
                return row * 3 + col
            }
        }
    }
    return -1
}

private fun routeFaceTouchDown(
    engine: MonolithPhysicsEngine,
    face: MonolithFace,
    u: Float,
    v: Float,
    events: MutableList<FidgetEvent>
): TouchCaptureMode {
    if (engine.activeBank == MonolithBank.BANK_B) {
        val b = engine.bankB
        return when (face) {
            MonolithFace.VOLAN -> {
                if (abs(u) <= 0.78f && abs(v) <= 0.80f) {
                    b.rollDice(events)
                    TouchCaptureMode.PLUNGER
                } else TouchCaptureMode.NONE
            }
            MonolithFace.SALTER -> {
                if (v in 0.32f..0.82f && abs(u) <= 0.76f) {
                    val keyIdx = (((u + 0.74f) / 1.48f) * 4f).toInt().coerceIn(0, 3)
                    val modes = intArrayOf(-1, 0, 1, 2)
                    b.setTapeMode(modes[keyIdx], events)
                    TouchCaptureMode.PLUNGER
                } else TouchCaptureMode.NONE
            }
            MonolithFace.KLIK -> {
                val bIdx = hitPopItBubble(u, v)
                if (bIdx != -1) {
                    b.popBubble(bIdx, events)
                    TouchCaptureMode.POP_IT
                } else TouchCaptureMode.NONE
            }
            MonolithFace.BULUB -> {
                if (v in -0.22f..0.78f && abs(u) <= 0.74f) {
                    val kIdx = (((u + 0.72f) / 1.44f) * 7f).toInt().coerceIn(0, 6)
                    b.pressSynthKey(kIdx, events)
                    TouchCaptureMode.SYNTH_KEYS
                } else TouchCaptureMode.NONE
            }
            MonolithFace.CARK -> {
                val r = hypot(u, v - 0.06f)
                when {
                    r <= 0.22f -> {
                        b.tryLockSafeCenter(events)
                        TouchCaptureMode.PLUNGER
                    }
                    r <= 0.72f -> TouchCaptureMode.SAFE_DIAL
                    else -> TouchCaptureMode.NONE
                }
            }
            MonolithFace.SARKAC -> {
                if (abs(u) <= 0.78f && abs(v) <= 0.78f) TouchCaptureMode.MAGNET_FIELD else TouchCaptureMode.NONE
            }
        }
    }
    if (engine.activeBank == MonolithBank.BANK_C) {
        val c = engine.bankC
        val b = engine.bankB
        return when (face) {
            MonolithFace.VOLAN -> {
                when {
                    v in -0.58f..0.42f && abs(u) <= 0.74f -> {
                        val col = (((u + 0.72f) / 1.44f) * 4f).toInt().coerceIn(0, 3)
                        val row = (((v + 0.58f) / 1.00f) * 4f).toInt().coerceIn(0, 3)
                        c.toggleSeqPad(row, col, b, events)
                        TouchCaptureMode.SEQ_PAINT
                    }
                    v in 0.48f..0.82f && abs(u) <= 0.74f -> {
                        when {
                            u < -0.24f -> c.toggleSeqPlay(events)
                            u <= 0.24f -> c.cycleSeqBpm(events)
                            else -> c.randomizeSeqPattern(b, events)
                        }
                        TouchCaptureMode.PLUNGER
                    }
                    else -> TouchCaptureMode.NONE
                }
            }
            MonolithFace.SALTER -> {
                when {
                    v in -0.74f..0.46f && abs(u) <= 0.76f -> TouchCaptureMode.WAVE_TUNE
                    v in 0.50f..0.82f && u in 0.28f..0.76f -> {
                        c.toggleWaveAutoSweep(events)
                        TouchCaptureMode.PLUNGER
                    }
                    else -> TouchCaptureMode.NONE
                }
            }
            MonolithFace.KLIK -> {
                when {
                    v in -0.72f..0.52f && abs(u) <= 0.72f -> {
                        val col = (((u + 0.66f) / 1.32f) * 3f).toInt().coerceIn(0, 2)
                        val row = (((v + 0.68f) / 1.16f) * 3f).toInt().coerceIn(0, 2)
                        c.tapPuzzleCell(row, col, b, events)
                        TouchCaptureMode.PLUNGER
                    }
                    v in 0.56f..0.84f && u in 0.20f..0.74f -> {
                        c.scramblePuzzle(b, events)
                        TouchCaptureMode.PLUNGER
                    }
                    else -> TouchCaptureMode.NONE
                }
            }
            MonolithFace.BULUB -> {
                val r = hypot(u, v)
                when {
                    r <= 0.26f -> {
                        c.startSimonGame(events)
                        TouchCaptureMode.PLUNGER
                    }
                    abs(u) <= 0.72f && abs(v) <= 0.72f -> {
                        val pad = (if (v >= 0f) 2 else 0) + (if (u >= 0f) 1 else 0)
                        c.pressSimonPad(pad, b, events)
                        TouchCaptureMode.PLUNGER
                    }
                    else -> TouchCaptureMode.NONE
                }
            }
            MonolithFace.CARK -> {
                when {
                    v in -0.70f..0.44f && abs(u) <= 0.72f -> {
                        val col = (((u + 0.66f) / 1.32f) * 8f).toInt().coerceIn(0, 7)
                        val row = (((v + 0.68f) / 1.08f) * 8f).toInt().coerceIn(0, 7)
                        c.toggleLifeCell(row, col, forceAlive = false, b, events)
                        TouchCaptureMode.LIFE_PAINT
                    }
                    v in 0.52f..0.82f && abs(u) <= 0.74f -> {
                        when {
                            u < -0.24f -> c.toggleLifeRunning(events)
                            u <= 0.24f -> c.cycleLifePreset(b, events)
                            else -> c.clearLife(events)
                        }
                        TouchCaptureMode.PLUNGER
                    }
                    else -> TouchCaptureMode.NONE
                }
            }
            MonolithFace.SARKAC -> {
                when {
                    v in -0.70f..0.54f && abs(u) <= 0.74f -> TouchCaptureMode.ABACUS_DRAG
                    v in 0.58f..0.82f && abs(u) <= 0.74f -> {
                        val pat = when {
                            u < -0.24f -> 0
                            u <= 0.24f -> 1
                            else -> 2
                        }
                        c.alignAbacusPattern(pat, b, events)
                        TouchCaptureMode.PLUNGER
                    }
                    else -> TouchCaptureMode.NONE
                }
            }
        }
    }
    if (engine.activeBank == MonolithBank.BANK_D) {
        val d = engine.bankD
        val b = engine.bankB
        return when (face) {
            MonolithFace.VOLAN -> {
                when {
                    v in -0.72f..0.48f && abs(u) <= 0.74f -> {
                        val col = (((u + 0.68f) / 1.36f) * 4f).toInt().coerceIn(0, 3)
                        val row = (((v + 0.70f) / 1.18f) * 4f).toInt().coerceIn(0, 3)
                        d.toggleLightCell(row, col, b, events)
                        TouchCaptureMode.PLUNGER
                    }
                    v in 0.54f..0.82f && u in -0.08f..0.34f -> {
                        d.requestLightHint(events)
                        TouchCaptureMode.PLUNGER
                    }
                    v in 0.54f..0.82f && u in 0.36f..0.76f -> {
                        d.newLightsPuzzle(b, events)
                        TouchCaptureMode.PLUNGER
                    }
                    else -> TouchCaptureMode.NONE
                }
            }
            MonolithFace.SALTER -> {
                when {
                    v in -0.74f..0.48f && abs(u) <= 0.76f -> {
                        val peg = when {
                            u < -0.23f -> 0
                            u <= 0.23f -> 1
                            else -> 2
                        }
                        d.tapHanoiPeg(peg, b, events)
                        TouchCaptureMode.PLUNGER
                    }
                    v in 0.54f..0.82f && u in 0.22f..0.76f -> {
                        d.resetHanoi(events)
                        TouchCaptureMode.PLUNGER
                    }
                    else -> TouchCaptureMode.NONE
                }
            }
            MonolithFace.KLIK -> {
                when {
                    v in -0.68f..0.48f && abs(u) <= 0.76f -> TouchCaptureMode.CRADLE_DRAG
                    v in 0.54f..0.82f && abs(u) <= 0.74f -> {
                        val balls = when {
                            u < -0.24f -> 1
                            u <= 0.24f -> 2
                            else -> 3
                        }
                        d.launchCradle(balls, -1, b, events)
                        TouchCaptureMode.PLUNGER
                    }
                    else -> TouchCaptureMode.NONE
                }
            }
            MonolithFace.BULUB -> {
                when {
                    v in 0.36f..0.82f && u in -0.74f..0.30f -> {
                        val slot = (((u + 0.68f) / 0.96f) * 4f).toInt().coerceIn(0, 3)
                        d.cycleMasterPin(slot, b, events)
                        TouchCaptureMode.PLUNGER
                    }
                    v in 0.36f..0.82f && u in 0.32f..0.76f -> {
                        d.submitMasterGuess(b, events)
                        TouchCaptureMode.PLUNGER
                    }
                    else -> TouchCaptureMode.NONE
                }
            }
            MonolithFace.CARK -> {
                when {
                    v in -0.72f..0.52f && abs(u) <= 0.74f -> {
                        val col = (((u + 0.66f) / 1.32f) * 3f).toInt().coerceIn(0, 2)
                        val row = (((v + 0.70f) / 1.18f) * 3f).toInt().coerceIn(0, 2)
                        d.rotatePipeTile(row, col, b, events)
                        TouchCaptureMode.PLUNGER
                    }
                    v in 0.56f..0.82f && u in 0.20f..0.76f -> {
                        d.newPipePuzzle(b, events)
                        TouchCaptureMode.PLUNGER
                    }
                    else -> TouchCaptureMode.NONE
                }
            }
            MonolithFace.SARKAC -> {
                when {
                    v in 0.60f..0.84f && abs(u) <= 0.74f -> {
                        when {
                            u < -0.24f -> d.cycleOrrerySpeed(events)
                            u <= 0.24f -> d.alignOrrerySyzygy(b, events)
                            else -> d.toggleOrreryChime(events)
                        }
                        TouchCaptureMode.PLUNGER
                    }
                    hypot(u, v + 0.10f) <= 0.72f -> {
                        d.alignOrrerySyzygy(b, events)
                        TouchCaptureMode.PLUNGER
                    }
                    else -> TouchCaptureMode.NONE
                }
            }
        }
    }
    if (engine.activeBank == MonolithBank.BANK_E) {
        val e = engine.bankE
        val b = engine.bankB
        return when (face) {
            MonolithFace.VOLAN -> {
                when {
                    v in 0.62f..0.86f && u >= 0.04f -> {
                        val hasTare = abs(e.levelTareX) > 0.05f || abs(e.levelTareY) > 0.05f
                        if (hasTare) e.resetSpiritLevelTare(events) else e.tareSpiritLevel(engine.sensor, events)
                        TouchCaptureMode.PLUNGER
                    }
                    hypot(u, v + 0.06f) <= 0.68f -> {
                        e.tareSpiritLevel(engine.sensor, events)
                        TouchCaptureMode.PLUNGER
                    }
                    else -> TouchCaptureMode.NONE
                }
            }
            MonolithFace.SALTER -> {
                when {
                    v in 0.64f..0.86f && u >= 0.26f -> {
                        e.releaseWatchMainspring(b, events)
                        TouchCaptureMode.PLUNGER
                    }
                    hypot(u, v + 0.05f) <= 0.72f -> TouchCaptureMode.ROTOR_SPIN
                    else -> TouchCaptureMode.NONE
                }
            }
            MonolithFace.KLIK -> {
                when {
                    v in 0.58f..0.84f && u >= 0.24f -> {
                        e.nextMazeLayout(events)
                        TouchCaptureMode.PLUNGER
                    }
                    v in -0.72f..0.50f && abs(u) <= 0.74f -> TouchCaptureMode.MAZE_NUDGE
                    else -> TouchCaptureMode.NONE
                }
            }
            MonolithFace.BULUB -> {
                if (hypot(u, v) <= 0.76f) TouchCaptureMode.MERCURY_SWIRL else TouchCaptureMode.NONE
            }
            MonolithFace.CARK -> {
                if (abs(u) <= 0.74f && abs(v) <= 0.80f) {
                    e.toggleCompassBearingLock(events)
                    TouchCaptureMode.PLUNGER
                } else TouchCaptureMode.NONE
            }
            MonolithFace.SARKAC -> {
                when {
                    v in 0.58f..0.84f && u >= 0.10f -> {
                        e.cycleSeismicGain(events)
                        TouchCaptureMode.PLUNGER
                    }
                    v in -0.72f..0.50f && abs(u) <= 0.74f -> {
                        e.injectSeismicTapImpulse(b, events)
                        TouchCaptureMode.PLUNGER
                    }
                    else -> TouchCaptureMode.NONE
                }
            }
        }
    }
    if (engine.activeBank == MonolithBank.BANK_F) {
        val f = engine.bankF
        val b = engine.bankB
        return when (face) {
            MonolithFace.VOLAN -> {
                when {
                    v in -0.74f..0.24f && abs(u) <= 0.78f -> {
                        val idx = when {
                            u < -0.24f -> 0
                            u <= 0.24f -> 1
                            else -> 2
                        }
                        f.tapGuardedSwitch(idx, b, events)
                        TouchCaptureMode.PLUNGER
                    }
                    v in 0.30f..0.84f && abs(u) <= 0.44f -> {
                        f.pressLaunchButton(b, events)
                        TouchCaptureMode.LAUNCH_BTN
                    }
                    else -> TouchCaptureMode.NONE
                }
            }
            MonolithFace.SALTER -> {
                when {
                    v in 0.60f..0.82f && abs(u) <= 0.26f -> {
                        f.toggleThrottleLink(events)
                        TouchCaptureMode.PLUNGER
                    }
                    abs(u) <= 0.74f && v in -0.72f..0.68f -> {
                        val isLeft = u < 0f
                        val norm = ((0.58f - v) / 1.18f).coerceIn(0f, 1f)
                        f.setThrottle(isLeft, norm, b, events)
                        if (isLeft) TouchCaptureMode.THROTTLE_L else TouchCaptureMode.THROTTLE_R
                    }
                    else -> TouchCaptureMode.NONE
                }
            }
            MonolithFace.KLIK -> {
                if (abs(u) <= 0.64f && abs(v) <= 0.76f) {
                    f.boltDragging = true
                    TouchCaptureMode.BOLT_ACTION
                } else TouchCaptureMode.NONE
            }
            MonolithFace.BULUB -> {
                when {
                    hypot(u, v) <= 0.28f -> {
                        f.throwMasterVaultCam(b, events)
                        TouchCaptureMode.PLUNGER
                    }
                    v in -0.72f..-0.22f && abs(u) <= 0.76f -> {
                        f.slideDeadbolt(true, ((u + 0.56f) / 1.06f).coerceIn(0f, 1f), b, events)
                        TouchCaptureMode.DEADBOLT_TOP
                    }
                    v in 0.22f..0.72f && abs(u) <= 0.76f -> {
                        f.slideDeadbolt(false, ((u + 0.56f) / 1.06f).coerceIn(0f, 1f), b, events)
                        TouchCaptureMode.DEADBOLT_BOT
                    }
                    else -> TouchCaptureMode.NONE
                }
            }
            MonolithFace.CARK -> {
                when {
                    f.zippoOpen && u in 0.04f..0.52f && v in -0.44f..0.06f -> {
                        f.flickFlintWheel(0.35f, b, events)
                        TouchCaptureMode.ZIPPO_FLINT
                    }
                    abs(u) <= 0.68f && abs(v) <= 0.76f -> {
                        f.toggleZippoLid(b, events)
                        TouchCaptureMode.PLUNGER
                    }
                    else -> TouchCaptureMode.NONE
                }
            }
            MonolithFace.SARKAC -> {
                if (abs(u) <= 0.76f && abs(v) <= 0.76f) {
                    f.dragEdcSlider(u, v, b, events)
                    TouchCaptureMode.EDC_SLIDER
                } else TouchCaptureMode.NONE
            }
        }
    }
    if (engine.activeBank == MonolithBank.BANK_G) {
        val g = engine.bankG
        val b = engine.bankB
        return when (face) {
            MonolithFace.VOLAN -> {
                if (v in -0.36f..0.76f && abs(u) <= 0.74f) {
                    val col = if (u < 0f) 0 else 1
                    val row = if (v < 0.18f) 0 else 1
                    g.pressMechSwitch(row * 2 + col, b, events)
                    TouchCaptureMode.MECH_KEY
                } else TouchCaptureMode.NONE
            }
            MonolithFace.SALTER -> {
                when {
                    v in -0.76f..-0.24f && u < -0.18f -> {
                        g.cycleShutterSpeed(events)
                        TouchCaptureMode.PLUNGER
                    }
                    hypot(u - 0.44f, v + 0.50f) <= 0.22f -> {
                        g.pressCameraShutter(b, events)
                        TouchCaptureMode.PLUNGER
                    }
                    v in -0.76f..-0.18f && u >= -0.18f -> TouchCaptureMode.FILM_ADVANCE
                    hypot(u, v - 0.26f) <= 0.44f -> {
                        g.pressCameraShutter(b, events)
                        TouchCaptureMode.PLUNGER
                    }
                    else -> TouchCaptureMode.NONE
                }
            }
            MonolithFace.KLIK -> {
                when {
                    u >= 0.34f && v in -0.10f..0.80f -> {
                        g.plungerDragging = true
                        TouchCaptureMode.PINBALL_PLUNGER
                    }
                    abs(u) <= 0.74f && abs(v) <= 0.74f -> {
                        g.quickLaunchPinball(b, events)
                        TouchCaptureMode.PLUNGER
                    }
                    else -> TouchCaptureMode.NONE
                }
            }
            MonolithFace.BULUB -> {
                if (hypot(u, v) <= 0.78f) TouchCaptureMode.DIVER_BEZEL else TouchCaptureMode.NONE
            }
            MonolithFace.CARK -> {
                if (hypot(u, v - 0.12f) <= 0.68f) {
                    val ang = atan2(v - 0.12f, u)
                    // Pick nearest finger hole 1..10
                    var bestDigit = 5
                    var bestDist = Float.MAX_VALUE
                    for (i in 1..10) {
                        val a = -0.52f - (i - 1) * 0.42f
                        val d = abs(engine.shortestAngleDelta(a, ang))
                        if (d < bestDist) {
                            bestDist = d
                            bestDigit = i
                        }
                    }
                    g.startRotaryDigit(bestDigit, events)
                    TouchCaptureMode.ROTARY_DIAL
                } else TouchCaptureMode.NONE
            }
            MonolithFace.SARKAC -> {
                when {
                    u < -0.25f && abs(v) <= 0.76f -> {
                        g.dragHelicalCoil((v / 0.54f).coerceIn(-0.95f, 0.95f), events)
                        TouchCaptureMode.SPRING_COIL
                    }
                    u in -0.25f..0.25f && abs(v) <= 0.76f -> {
                        g.snapBellevilleLeaf(b, events)
                        TouchCaptureMode.PLUNGER
                    }
                    u > 0.25f && abs(v) <= 0.76f -> {
                        g.windSpiralSpring(((0.55f - v) / 1.10f).coerceIn(0f, 1f), events)
                        TouchCaptureMode.SPRING_SPIRAL
                    }
                    else -> TouchCaptureMode.NONE
                }
            }
        }
    }
    return when (face) {
        MonolithFace.VOLAN -> {
            if (hypot(u, v) <= 0.74f) TouchCaptureMode.FLYWHEEL else TouchCaptureMode.NONE
        }
        MonolithFace.SALTER -> {
            when {
                v in -0.68f..0.06f -> {
                    val cols = floatArrayOf(-0.56f, -0.19f, 0.19f, 0.56f)
                    var bestIdx = -1
                    var bestDist = 0.22f
                    for (i in cols.indices) {
                        val d = abs(u - cols[i])
                        if (d < bestDist) {
                            bestDist = d
                            bestIdx = i
                        }
                    }
                    if (bestIdx != -1) {
                        engine.flipToggle(bestIdx, events)
                        TouchCaptureMode.PLUNGER
                    } else TouchCaptureMode.NONE
                }
                v in 0.16f..0.49f -> {
                    engine.setFader(true, ((u + 0.60f) / 1.20f).coerceIn(0f, 1f), events)
                    TouchCaptureMode.FADER_A
                }
                v in 0.50f..0.82f -> {
                    engine.setFader(false, ((u + 0.60f) / 1.20f).coerceIn(0f, 1f), events)
                    TouchCaptureMode.FADER_B
                }
                else -> TouchCaptureMode.NONE
            }
        }
        MonolithFace.KLIK -> {
            when {
                v in -0.10f..0.44f -> {
                    val idx = when {
                        u < -0.24f -> 0
                        u <= 0.24f -> 1
                        else -> 2
                    }
                    engine.pressPlunger(idx, events)
                    TouchCaptureMode.PLUNGER
                }
                v in 0.48f..0.84f -> {
                    engine.triggerEjectReset(events)
                    TouchCaptureMode.EJECT_LATCH
                }
                else -> TouchCaptureMode.NONE
            }
        }
        MonolithFace.BULUB -> {
            if (hypot(u, v) <= 0.76f) TouchCaptureMode.STEEL_BALLS else TouchCaptureMode.NONE
        }
        MonolithFace.CARK -> {
            when {
                v in -0.74f..0.24f -> TouchCaptureMode.GEAR_PRIMARY
                v in 0.28f..0.82f -> {
                    engine.stepRatchetSelector(if (u >= 0f) 1 else -1, events)
                    TouchCaptureMode.RATCHET_DIAL
                }
                else -> TouchCaptureMode.NONE
            }
        }
        MonolithFace.SARKAC -> {
            when {
                v in 0.54f..0.84f && abs(u) <= 0.62f -> {
                    engine.toggleEscapementDrive(events)
                    TouchCaptureMode.PLUNGER
                }
                v in -0.64f..0.52f -> TouchCaptureMode.PENDULUM
                else -> TouchCaptureMode.NONE
            }
        }
    }
}

@Composable
private fun BraunFidgetHeader(
    activeBank: MonolithBank,
    activeFace: MonolithFace,
    activeFinish: MonolithFinish,
    gyroWeightOn: Boolean,
    rpm: Int,
    tensionPct: Int,
    clicks: Int,
    tiltDeg: Int,
    headingDeg: Int,
    fluxUt: Int,
    flowPct: Int,
    overdriveCount: Int,
    signalOrange: Color,
    isDark: Boolean,
    onToggleGyroWeight: () -> Unit,
    onCycleFinish: () -> Unit,
    onOpenCatalog: () -> Unit,
    onOpenWorkbench: () -> Unit,
    onBack: () -> Unit
) {
    val cardColor = if (isDark) Color(0xFF1A1D22).copy(alpha = 0.88f) else Color(0xFFFAF8F4).copy(alpha = 0.90f)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)
    val chipBg = if (isDark) Color(0xFF282C34) else Color(0xFFE7E3DA)
    val descriptor = activeFace.descriptorFor(activeBank)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cardColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Row 1: Identity + Back on left, 3 crisp non-wrapping telemetry readouts on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onBack)
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                        .testTag("fidget_back_button")
                        .semantics { contentDescription = "Ana ekrana dön" },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = null,
                        tint = signalOrange,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ZAR · ${activeBank.code}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.4.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${descriptor.code} ${descriptor.label}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp
                            ),
                            color = signalOrange,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (activeBank == MonolithBank.BANK_E) {
                        TelemetryCell(label = "EĞİM", value = "${tiltDeg}°", highlight = tiltDeg <= 2, accent = Color(0xFF22C55E))
                        TelemetryCell(label = "YÖN", value = "${headingDeg.toString().padStart(3, '0')}°", highlight = true, accent = signalOrange)
                        TelemetryCell(label = "µT", value = "$fluxUt", highlight = fluxUt > 70, accent = signalOrange)
                    } else {
                        TelemetryCell(label = "RPM", value = rpm.toString().padStart(3, '0'), highlight = rpm > 0, accent = signalOrange)
                        TelemetryCell(label = "YAY", value = "$tensionPct%", highlight = tensionPct > 35, accent = signalOrange)
                        TelemetryCell(label = "KLİK", value = clicks.toString().padStart(4, '0'), highlight = clicks > 0, accent = signalOrange)
                    }
                }
            }

            // Row 2: Symmetrical 4-Pill Instrument Action Strip (JİRO · Finish · 42 Catalog · ATÖLYE Builder)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (gyroWeightOn) signalOrange.copy(alpha = if (isDark) 0.24f else 0.14f) else chipBg,
                    border = BorderStroke(0.75.dp, if (gyroWeightOn) signalOrange.copy(alpha = 0.6f) else borderColor),
                    modifier = Modifier
                        .weight(0.88f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onToggleGyroWeight)
                        .testTag("fidget_gyro_toggle")
                        .semantics { contentDescription = if (gyroWeightOn) "Jiroskop ağırlık hissi açık" else "Jiroskop ağırlık hissi kapalı" }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(if (gyroWeightOn) Color(0xFF22C55E) else MaterialTheme.colorScheme.outlineVariant)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "JİRO",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp
                            ),
                            color = if (gyroWeightOn) signalOrange else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = chipBg,
                    border = BorderStroke(0.75.dp, borderColor),
                    modifier = Modifier
                        .weight(1.08f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onCycleFinish)
                        .testTag("fidget_finish_button")
                        .semantics { contentDescription = "Kasa malzemesini değiştir: ${activeFinish.label}" }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = activeFinish.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = signalOrange.copy(alpha = if (isDark) 0.22f else 0.14f),
                    border = BorderStroke(0.75.dp, signalOrange.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .weight(0.84f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenCatalog)
                        .testTag("fidget_catalog_button")
                        .semantics { contentDescription = "42 mekanizma kataloğunu aç" }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.GridView,
                            contentDescription = null,
                            tint = signalOrange,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = "42",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp
                            ),
                            color = signalOrange,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = signalOrange,
                    modifier = Modifier
                        .weight(1.20f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenWorkbench)
                        .testTag("fidget_workbench_button")
                        .semantics { contentDescription = "Mekanik düzenek atölyesini aç" }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Build,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(11.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "ATÖLYE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 9.sp,
                                letterSpacing = 0.3.sp
                            ),
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Row 3: Full-Width Braun Analog Segmented Flow VU Meter + Overdrive Counter
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (overdriveCount > 0) "AKIŞ x$overdriveCount" else "AKIŞ VU",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (flowPct > 70) signalOrange else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val litBars = (flowPct / 6.25f).roundToInt().coerceIn(0, 16)
                    for (i in 0 until 16) {
                        val barColor = when {
                            i >= litBars -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                            i >= 12 -> signalOrange
                            i >= 8 -> Color(0xFFE5A910)
                            else -> Color(0xFF22C55E)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(2.dp))
                                .background(barColor)
                        )
                    }
                }
                Text(
                    text = "$flowPct%",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 8.5.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun TelemetryCell(
    label: String,
    value: String,
    highlight: Boolean,
    accent: Color
) {
    Column(horizontalAlignment = Alignment.End) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 8.5.sp,
                letterSpacing = 0.4.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.5.sp
            ),
            color = if (highlight) accent else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun BraunControlDeck(
    activeBank: MonolithBank,
    activeFace: MonolithFace,
    soundOn: Boolean,
    hapticStrength: HapticStrength,
    isFaceLocked: Boolean,
    activeSwitches: Int,
    signalOrange: Color,
    isDark: Boolean,
    onSwitchBank: (MonolithBank) -> Unit,
    onSelectFace: (MonolithFace) -> Unit,
    onOrbitScrub: (Float) -> Unit,
    onOrbitScrubEnd: () -> Unit,
    onToggleSound: () -> Unit,
    onCycleHapticStrength: () -> Unit,
    onToggleLock: () -> Unit,
    onMechanicalUnwind: () -> Unit
) {
    val deckBg = if (isDark) Color(0xFF1A1D22).copy(alpha = 0.94f) else Color(0xFFF9F7F2).copy(alpha = 0.95f)
    val deckBorder = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f)
    val slotBg = if (isDark) Color(0xFF101216) else Color(0xFFE7E3DA)

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = deckBg,
        border = BorderStroke(1.dp, deckBorder),
        shadowElevation = if (isDark) 6.dp else 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("fidget_control_deck")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Row 0: Horizontally Scrollable 7-Bank Selector (M-01..M-07 — 42 Interactive 3D Faces!)
            val bankListState = rememberLazyListState()
            LaunchedEffect(activeBank) {
                bankListState.animateScrollToItem(activeBank.ordinal.coerceAtLeast(0))
            }
            LazyRow(
                state = bankListState,
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                itemsIndexed(MonolithBank.entries) { _, bank ->
                    val selected = bank == activeBank
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = if (selected) signalOrange else slotBg,
                        border = if (selected) null else BorderStroke(0.75.dp, deckBorder),
                        modifier = Modifier
                            .width(72.dp)
                            .height(48.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .clickable { onSwitchBank(bank) }
                            .testTag("fidget_bank_${bank.code}")
                            .semantics { contentDescription = "${bank.code} ${bank.label} bankası" }
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(4.5.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) Color.White else MaterialTheme.colorScheme.outlineVariant)
                                )
                                Text(
                                    text = bank.code,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        letterSpacing = 0.2.sp
                                    ),
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                            Text(
                                text = bank.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 8.sp,
                                    letterSpacing = 0.2.sp
                                ),
                                color = if (selected) Color.White.copy(alpha = 0.90f)
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Row 1: 6-Face Direct Braun Selector Buttons (Updates dynamically for Bank A 01-06 vs Bank B 07-12)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                MonolithFace.entries.forEach { face ->
                    val desc = face.descriptorFor(activeBank)
                    val selected = face == activeFace
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) signalOrange else slotBg,
                        border = if (selected) null else BorderStroke(0.75.dp, deckBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectFace(face) }
                            .testTag("fidget_face_btn_${desc.code}")
                            .semantics { contentDescription = "Yüz ${desc.code} ${desc.label}" }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 2.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = desc.code,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.5.sp
                                ),
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = desc.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 7.5.sp,
                                    letterSpacing = 0.sp
                                ),
                                color = if (selected) Color.White.copy(alpha = 0.92f)
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Row 2: Knurled 3D Orbit Thumb-Wheel Scrub Strip (Spin the 3D Monolith with 1 Thumb!)
            var scrubPhase by remember { mutableStateOf(0f) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(slotBg)
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragEnd = onOrbitScrubEnd,
                            onDragCancel = onOrbitScrubEnd
                        ) { change, dragAmount ->
                            change.consume()
                            scrubPhase = (scrubPhase + dragAmount) % 24f
                            onOrbitScrub(dragAmount * 0.0115f)
                        }
                    }
                    .testTag("fidget_orbit_scrub_bar")
                    .semantics { contentDescription = "3B monoliti yatay döndürme tekeri" },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val spacing = 16f
                    val count = (size.width / spacing).toInt() + 2
                    val startX = (scrubPhase % spacing)
                    val tickColor = if (isDark) Color(0xFF6B7280) else Color(0xFF7B776F)
                    val leftSafe = size.width * 0.27f
                    val rightSafe = size.width * 0.73f
                    for (i in -1..count) {
                        val x = startX + i * spacing
                        if (x in leftSafe..rightSafe) {
                            val distFromMid = abs(x - size.width * 0.5f) / (size.width * 0.25f)
                            val alpha = (1f - distFromMid * 0.55f).coerceIn(0.22f, 0.85f)
                            val h = if (i % 4 == 0) size.height * 0.44f else size.height * 0.26f
                            drawLine(
                                color = tickColor.copy(alpha = alpha),
                                start = Offset(x, size.height * 0.5f - h * 0.5f),
                                end = Offset(x, size.height * 0.5f + h * 0.5f),
                                strokeWidth = if (i % 4 == 0) 2.4f else 1.5f,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                    // Center Braun signal-orange pointer hairline
                    drawLine(
                        color = signalOrange,
                        start = Offset(size.width * 0.5f, 7f),
                        end = Offset(size.width * 0.5f, size.height - 7f),
                        strokeWidth = 3.2f,
                        cap = StrokeCap.Round
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "◀ 3B ÇEVİR",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f),
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "LED $activeSwitches/4 ▶",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            // Row 3: 4 Physical Braun Hardware Switches (SES, TİT, KİLİT, BOŞALT)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DeckToggleKey(
                    label = if (soundOn) "SES AÇIK" else "SESSİZ",
                    icon = if (soundOn) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                    active = soundOn,
                    accent = Color(0xFF22C55E),
                    slotBg = slotBg,
                    border = deckBorder,
                    testTag = "fidget_sound_toggle",
                    onClick = onToggleSound,
                    modifier = Modifier.weight(1f)
                )
                DeckToggleKey(
                    label = hapticStrength.label,
                    icon = Icons.Default.Vibration,
                    active = hapticStrength.active,
                    accent = if (hapticStrength == HapticStrength.MAX) signalOrange else Color(0xFF22C55E),
                    slotBg = slotBg,
                    border = deckBorder,
                    testTag = "fidget_haptic_toggle",
                    onClick = onCycleHapticStrength,
                    modifier = Modifier.weight(1f)
                )
                DeckToggleKey(
                    label = if (isFaceLocked) "KİLİTLİ" else "SERBEST",
                    icon = if (isFaceLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                    active = isFaceLocked,
                    accent = signalOrange,
                    slotBg = slotBg,
                    border = deckBorder,
                    testTag = "fidget_lock_toggle",
                    onClick = onToggleLock,
                    modifier = Modifier.weight(1f)
                )
                DeckToggleKey(
                    label = "BOŞALT",
                    icon = Icons.Default.Refresh,
                    active = true,
                    accent = signalOrange,
                    slotBg = signalOrange.copy(alpha = if (isDark) 0.22f else 0.14f),
                    border = signalOrange.copy(alpha = 0.45f),
                    testTag = "fidget_unwind_button",
                    onClick = onMechanicalUnwind,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun DeckToggleKey(
    label: String,
    icon: ImageVector,
    active: Boolean,
    accent: Color,
    slotBg: Color,
    border: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = slotBg,
        border = BorderStroke(1.dp, border),
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(13.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
            .semantics { contentDescription = label }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 3.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (active) accent else MaterialTheme.colorScheme.outlineVariant)
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.sp
                ),
                color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
