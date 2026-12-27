package com.example.ui.fidget.builder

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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.ScreenRotation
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
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.ui.components.HapticStrength
import com.example.ui.components.braunSignalOrange
import com.example.ui.components.frostedMicroGrain
import com.example.ui.components.rememberZarHaptics
import com.example.ui.fidget.FidgetEvent
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZarVisualStyle
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * ZAR ATÖLYE — Braun Modular Mechanical Contraption Builder & 2D Physics Sandbox.
 *
 * Users switch instantaneously between MONTAJ (Build Mode: place/drag/rotate/link springs,
 * crank rods, signal wires, auto-meshing gears, levers, pistons, buttons, switches, bells,
 * rails, pins, and steel balls) and ÇALIŞTIR (Live Play Mode: interact directly with every
 * physical entity and optionally tilt the phone for analog gravity).
 */
@Composable
fun BraunWorkbenchScreen(
    soundOn: Boolean,
    hapticStrength: HapticStrength,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val visualStyle = LocalZarVisualStyle.current
    val isDark = visualStyle.isDark
    val signalOrange = braunSignalOrange()

    val zarHaptics = rememberZarHaptics(
        enabled = hapticStrength.active,
        soundEnabledOverride = soundOn,
        strengthOverride = hapticStrength
    )
    val latestHaptics by rememberUpdatedState(zarHaptics)

    val world = remember { MechPhysicsWorld(BuiltInContraptions.catapultBell) }
    val palette = remember(isDark, signalOrange) { WorkbenchPalette.forTheme(isDark, signalOrange) }

    var isPlayMode by remember { mutableStateOf(true) }
    var useTiltGravity by remember { mutableStateOf(false) }
    var snapToGrid by remember { mutableStateOf(true) }
    var selectedCategory by remember { mutableStateOf(MechPartCategory.ALL) }
    var selectedPartId by remember { mutableStateOf<String?>(null) }
    var pendingLinkFromId by remember { mutableStateOf<String?>(null) }
    var pendingLinkType by remember { mutableStateOf<MechLinkType?>(null) }
    var showBlueprintSheet by remember { mutableStateOf(false) }
    var userBlueprints by remember { mutableStateOf(MechContraptionStorage.loadUserBlueprints(context)) }

    // Frame invalidation token + discrete UI sync counters
    var frameCounter by remember { mutableLongStateOf(0L) }
    var uiSyncToken by remember { mutableIntStateOf(0) }
    var spawnCycle by remember { mutableIntStateOf(0) }

    BackHandler {
        if (pendingLinkFromId != null) {
            pendingLinkFromId = null
            pendingLinkType = null
        } else {
            onClose()
        }
    }

    val dispatchEvents: (List<FidgetEvent>) -> Unit = remember {
        { events ->
            val h = latestHaptics
            for (ev in events) {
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

    LaunchedEffect(isPlayMode) {
        world.isPlayMode = isPlayMode
        if (isPlayMode) {
            selectedPartId = null
            pendingLinkFromId = null
            pendingLinkType = null
        } else {
            world.resetPlayState()
        }
        frameCounter += 1L
    }

    LaunchedEffect(useTiltGravity) {
        world.useTiltGravity = useTiltGravity
        if (!useTiltGravity) world.updateSensorGravity(0f, 0f)
    }

    LaunchedEffect(snapToGrid) {
        world.snapToGrid = snapToGrid
    }

    // Lifecycle-safe Accelerometer Listener for real physical tilt gravity
    DisposableEffect(context, lifecycleOwner, useTiltGravity) {
        if (!useTiltGravity) {
            onDispose { }
        } else {
            val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val displayManager = context.getSystemService(DisplayManager::class.java)
            val accelSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val rawX = event.values.getOrElse(0) { 0f }
                    val rawY = event.values.getOrElse(1) { 0f }
                    val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation
                        ?: Surface.ROTATION_0
                    val (screenAx, screenAy) = when (rotation) {
                        Surface.ROTATION_90 -> -rawY to rawX
                        Surface.ROTATION_180 -> -rawX to -rawY
                        Surface.ROTATION_270 -> rawY to -rawX
                        else -> rawX to rawY
                    }
                    val normX = (-screenAx / 6.0f).coerceIn(-1f, 1f)
                    val normY = ((screenAy - 3.5f) / 6.0f).coerceIn(-1f, 1f)
                    world.updateSensorGravity(normX, normY)
                }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }

            fun register() {
                if (accelSensor != null) {
                    sensorManager.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_GAME)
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
    }

    // Frame-synced real-time 2D physics loop
    LaunchedEffect(Unit) {
        val frameEvents = ArrayList<FidgetEvent>(8)
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (lastNanos == 0L) 0.016f else ((now - lastNanos) / 1_000_000_000f)
                lastNanos = now
                frameEvents.clear()
                world.step(dt, frameEvents)
                if (frameEvents.isNotEmpty()) {
                    dispatchEvents(frameEvents)
                }
                if (world.isPlayMode) {
                    frameCounter += 1L
                }
            }
        }
    }

    val stageBgBrush = remember(isDark) {
        if (isDark) {
            Brush.radialGradient(listOf(Color(0xFF20242C), Color(0xFF12151A), Color(0xFF0A0C0F)))
        } else {
            Brush.radialGradient(listOf(Color(0xFFF6F4EE), Color(0xFFEAE5DC), Color(0xFFDDD8CE)))
        }
    }
    val surfaceBg = if (isDark) Color(0xFF1A1D22).copy(alpha = 0.92f) else Color(0xFFFAF8F4).copy(alpha = 0.94f)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)

    // Read uiSyncToken so header/inspector reflect edits immediately
    val syncGuard = uiSyncToken
    val partCount = remember(syncGuard) { world.bodies.size }
    val linkCount = remember(syncGuard) { world.links.size }
    val canUndo = remember(syncGuard) { world.canUndo() }
    val selectedBody = remember(selectedPartId, syncGuard) {
        selectedPartId?.let { world.bodyById(it) }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(stageBgBrush)
            .frostedMicroGrain(alpha = if (isDark) 0.022f else 0.028f, cornerRadius = 0.dp)
            .testTag("braun_workbench_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp)
                .align(Alignment.Center)
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 1. TOP BRAUN WORKBENCH HEADER + MODE SWITCH
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = surfaceBg,
                border = BorderStroke(1.dp, borderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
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
                                .clickable(onClick = onClose)
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                                .testTag("workbench_back_btn")
                                .semantics { contentDescription = "Fidget paneline dön" },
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
                                    text = "ZAR ATÖLYE",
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
                                    text = "${world.currentBlueprintName} · ${partCount}P/${linkCount}B",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 9.5.sp
                                    ),
                                    color = signalOrange,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Segmented MONTAJ / ÇALIŞTIR Switch
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isDark) Color(0xFF0E1014) else Color(0xFFE5E1D8),
                            border = BorderStroke(0.75.dp, borderColor),
                            modifier = Modifier.testTag("workbench_mode_toggle")
                        ) {
                            Row(
                                modifier = Modifier.padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                ModeSegmentPill(
                                    label = "MONTAJ",
                                    icon = Icons.Default.Build,
                                    selected = !isPlayMode,
                                    signalOrange = signalOrange,
                                    testTag = "workbench_mode_build",
                                    onClick = {
                                        if (isPlayMode) {
                                            isPlayMode = false
                                            zarHaptics.switchOff()
                                        }
                                    }
                                )
                                ModeSegmentPill(
                                    label = "ÇALIŞTIR",
                                    icon = Icons.Default.PlayArrow,
                                    selected = isPlayMode,
                                    signalOrange = signalOrange,
                                    testTag = "workbench_mode_play",
                                    onClick = {
                                        if (!isPlayMode) {
                                            isPlayMode = true
                                            zarHaptics.switchOn()
                                        }
                                    }
                                )
                            }
                        }
                    }

                    // Secondary Quick Toolbar Row (Presets, Tilt Gravity, Snap/Reset, Undo)
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item {
                            WorkbenchActionPill(
                                label = "ŞABLON",
                                icon = Icons.Default.FolderOpen,
                                active = false,
                                signalOrange = signalOrange,
                                isDark = isDark,
                                testTag = "workbench_presets_btn",
                                onClick = {
                                    zarHaptics.tickPitched(1.1f)
                                    showBlueprintSheet = true
                                }
                            )
                        }
                        item {
                            WorkbenchActionPill(
                                label = if (useTiltGravity) "EĞİM AÇIK" else "EĞİM",
                                icon = Icons.Default.ScreenRotation,
                                active = useTiltGravity,
                                signalOrange = signalOrange,
                                isDark = isDark,
                                testTag = "workbench_tilt_btn",
                                onClick = {
                                    useTiltGravity = !useTiltGravity
                                    if (useTiltGravity) zarHaptics.switchOn() else zarHaptics.switchOff()
                                }
                            )
                        }
                        if (isPlayMode) {
                            item {
                                WorkbenchActionPill(
                                    label = "BAŞA AL",
                                    icon = Icons.Default.Refresh,
                                    active = false,
                                    signalOrange = signalOrange,
                                    isDark = isDark,
                                    testTag = "workbench_reset_btn",
                                    onClick = {
                                        val ev = ArrayList<FidgetEvent>(2)
                                        world.resetPlayState(ev)
                                        dispatchEvents(ev)
                                        frameCounter += 1L
                                    }
                                )
                            }
                        } else {
                            item {
                                WorkbenchActionPill(
                                    label = "IZGARA",
                                    icon = Icons.Default.GridOn,
                                    active = snapToGrid,
                                    signalOrange = signalOrange,
                                    isDark = isDark,
                                    testTag = "workbench_grid_btn",
                                    onClick = {
                                        snapToGrid = !snapToGrid
                                        zarHaptics.tickPitched(1.05f)
                                    }
                                )
                            }
                            item {
                                WorkbenchActionPill(
                                    label = "GERİ",
                                    icon = Icons.AutoMirrored.Filled.Undo,
                                    active = false,
                                    enabled = canUndo,
                                    signalOrange = signalOrange,
                                    isDark = isDark,
                                    testTag = "workbench_undo_btn",
                                    onClick = {
                                        val ev = ArrayList<FidgetEvent>(2)
                                        if (world.undo(ev)) {
                                            dispatchEvents(ev)
                                            selectedPartId = null
                                            pendingLinkFromId = null
                                            pendingLinkType = null
                                            uiSyncToken += 1
                                            frameCounter += 1L
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // 2. CENTER INTERACTIVE MECHANICAL WORKBENCH CANVAS
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("workbench_stage"),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("workbench_canvas")
                        .pointerInput(isPlayMode, pendingLinkFromId, pendingLinkType) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                val unit = minOf(w, h).coerceAtLeast(1f)
                                val boardLeft = (w - unit) * 0.5f
                                val boardTop = (h - unit) * 0.5f

                                fun toWorld(pos: Offset): Pair<Float, Float> =
                                    ((pos.x - boardLeft) / unit) to ((pos.y - boardTop) / unit)

                                val (startWx, startWy) = toWorld(down.position)
                                val ev = ArrayList<FidgetEvent>(4)

                                if (isPlayMode) {
                                    world.onPlayPointerDown(startWx, startWy, ev)
                                    if (ev.isNotEmpty()) {
                                        dispatchEvents(ev)
                                        ev.clear()
                                    }
                                    frameCounter += 1L

                                    while (true) {
                                        val pointerEvent = awaitPointerEvent()
                                        val change = pointerEvent.changes.firstOrNull { it.id == down.id }
                                            ?: pointerEvent.changes.firstOrNull()
                                            ?: break
                                        if (!change.pressed) break
                                        val (wx, wy) = toWorld(change.position)
                                        world.onPlayPointerDrag(wx, wy, ev)
                                        if (ev.isNotEmpty()) {
                                            dispatchEvents(ev)
                                            ev.clear()
                                        }
                                        frameCounter += 1L
                                    }
                                    world.onPlayPointerUp(ev)
                                    if (ev.isNotEmpty()) dispatchEvents(ev)
                                    frameCounter += 1L
                                } else {
                                    // MONTAJ (Build Mode) gesture routing
                                    val hit = world.hitTestPart(startWx, startWy, extraMargin = 0.032f)
                                    val linkFrom = pendingLinkFromId
                                    val linkType = pendingLinkType

                                    if (linkFrom != null && linkType != null) {
                                        if (hit != null && hit.spec.id != linkFrom) {
                                            world.addLink(linkFrom, hit.spec.id, linkType, ev)
                                            dispatchEvents(ev)
                                            selectedPartId = hit.spec.id
                                        } else {
                                            zarHaptics.switchOff()
                                        }
                                        pendingLinkFromId = null
                                        pendingLinkType = null
                                        uiSyncToken += 1
                                        frameCounter += 1L
                                        // Drain pointer release cleanly
                                        while (true) {
                                            val pe = awaitPointerEvent()
                                            if (pe.changes.none { it.pressed }) break
                                        }
                                    } else if (hit != null) {
                                        selectedPartId = hit.spec.id
                                        zarHaptics.tickPitched(1.06f)
                                        frameCounter += 1L
                                        var pushedUndo = false
                                        val startPos = down.position

                                        while (true) {
                                            val pe = awaitPointerEvent()
                                            val change = pe.changes.firstOrNull { it.id == down.id }
                                                ?: pe.changes.firstOrNull()
                                                ?: break
                                            if (!change.pressed) break
                                            val distPx = hypot(
                                                change.position.x - startPos.x,
                                                change.position.y - startPos.y
                                            )
                                            if (distPx > 8f) {
                                                if (!pushedUndo) {
                                                    world.pushUndoSnapshot()
                                                    pushedUndo = true
                                                    uiSyncToken += 1
                                                }
                                                val (wx, wy) = toWorld(change.position)
                                                world.movePart(hit.spec.id, wx, wy)
                                                frameCounter += 1L
                                            }
                                        }
                                        if (pushedUndo) {
                                            zarHaptics.ratchetClunk(1.0f)
                                            uiSyncToken += 1
                                        }
                                    } else {
                                        selectedPartId = null
                                        frameCounter += 1L
                                        while (true) {
                                            val pe = awaitPointerEvent()
                                            if (pe.changes.none { it.pressed }) break
                                        }
                                    }
                                }
                            }
                        }
                ) {
                    // Read frameCounter inside DrawScope to trigger smooth canvas invalidations
                    val tick = frameCounter
                    if (tick >= 0L) {
                        drawMechWorkbench(
                            world = world,
                            palette = palette,
                            selectedPartId = selectedPartId,
                            pendingLinkFromId = pendingLinkFromId,
                            pendingLinkType = pendingLinkType,
                            isDark = isDark
                        )
                    }
                }

                // Linking Guide Banner when waiting for user to tap 2nd part
                if (!isPlayMode && pendingLinkFromId != null && pendingLinkType != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = signalOrange,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 10.dp)
                            .testTag("workbench_link_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "${pendingLinkType!!.label.uppercase()}: HEDEF PARÇAYA DOKUN",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color.White
                            )
                            Text(
                                text = "İPTAL",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = Color.White,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        pendingLinkFromId = null
                                        pendingLinkType = null
                                    }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Empty Workbench Helpful Hint
                if (partCount == 0) {
                    Text(
                        text = if (isPlayMode) "MONTAJ'a geçip parça ekle veya ŞABLON seç"
                        else "Aşağıdaki tepsiden parça seçerek tezgaha yerleştir",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            }

            // 3. FLOATING PART INSPECTOR STRIP (MONTAJ Mode when a part is selected)
            if (!isPlayMode && selectedBody != null) {
                val selId = selectedBody.spec.id
                val hasLinks = world.links.any { it.spec.fromId == selId || it.spec.toId == selId }
                val modeBtnLabel = when (selectedBody.spec.type) {
                    MechPartType.GEAR_WHEEL -> if (selectedBody.spec.motorEnabled) "MOTOR: AÇIK" else "MOTOR: KAPALI"
                    MechPartType.RAMP_BEAM, MechPartType.LEVER -> "BOYUT"
                    else -> "RENK"
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = surfaceBg,
                    border = BorderStroke(1.dp, signalOrange.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("workbench_part_inspector")
                ) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item {
                            Text(
                                text = selectedBody.spec.type.code,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = signalOrange,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                        item {
                            WorkbenchActionPill(
                                label = "DÖNDÜR",
                                icon = Icons.Default.RotateRight,
                                active = false,
                                signalOrange = signalOrange,
                                isDark = isDark,
                                testTag = "inspector_rotate_btn",
                                onClick = {
                                    val ev = ArrayList<FidgetEvent>(2)
                                    world.rotatePart(selId, 15f, ev)
                                    dispatchEvents(ev)
                                    uiSyncToken += 1
                                    frameCounter += 1L
                                }
                            )
                        }
                        item {
                            WorkbenchActionPill(
                                label = modeBtnLabel,
                                icon = null,
                                active = selectedBody.spec.type == MechPartType.GEAR_WHEEL && selectedBody.spec.motorEnabled,
                                signalOrange = signalOrange,
                                isDark = isDark,
                                testTag = "inspector_mode_btn",
                                onClick = {
                                    val ev = ArrayList<FidgetEvent>(2)
                                    world.togglePartMotorOrMode(selId, ev)
                                    dispatchEvents(ev)
                                    uiSyncToken += 1
                                    frameCounter += 1L
                                }
                            )
                        }
                        item {
                            WorkbenchActionPill(
                                label = "+ YAY",
                                icon = null,
                                active = pendingLinkFromId == selId && pendingLinkType == MechLinkType.SPRING,
                                signalOrange = signalOrange,
                                isDark = isDark,
                                testTag = "inspector_link_spring_btn",
                                onClick = {
                                    pendingLinkFromId = selId
                                    pendingLinkType = MechLinkType.SPRING
                                    zarHaptics.tickPitched(1.15f)
                                    frameCounter += 1L
                                }
                            )
                        }
                        item {
                            WorkbenchActionPill(
                                label = "+ KRANK",
                                icon = null,
                                active = pendingLinkFromId == selId && pendingLinkType == MechLinkType.CRANK_ROD,
                                signalOrange = signalOrange,
                                isDark = isDark,
                                testTag = "inspector_link_crank_btn",
                                onClick = {
                                    pendingLinkFromId = selId
                                    pendingLinkType = MechLinkType.CRANK_ROD
                                    zarHaptics.tickPitched(1.15f)
                                    frameCounter += 1L
                                }
                            )
                        }
                        item {
                            WorkbenchActionPill(
                                label = "+ TETİK",
                                icon = null,
                                active = pendingLinkFromId == selId && pendingLinkType == MechLinkType.SIGNAL_WIRE,
                                signalOrange = signalOrange,
                                isDark = isDark,
                                testTag = "inspector_link_signal_btn",
                                onClick = {
                                    pendingLinkFromId = selId
                                    pendingLinkType = MechLinkType.SIGNAL_WIRE
                                    zarHaptics.tickPitched(1.15f)
                                    frameCounter += 1L
                                }
                            )
                        }
                        if (hasLinks) {
                            item {
                                WorkbenchActionPill(
                                    label = "BAĞ SİL",
                                    icon = Icons.Default.LinkOff,
                                    active = false,
                                    signalOrange = signalOrange,
                                    isDark = isDark,
                                    testTag = "inspector_unlink_btn",
                                    onClick = {
                                        val ev = ArrayList<FidgetEvent>(2)
                                        world.removeLinksForPart(selId, ev)
                                        dispatchEvents(ev)
                                        uiSyncToken += 1
                                        frameCounter += 1L
                                    }
                                )
                            }
                        }
                        item {
                            WorkbenchActionPill(
                                label = "KOPYA",
                                icon = Icons.Default.ContentCopy,
                                active = false,
                                signalOrange = signalOrange,
                                isDark = isDark,
                                testTag = "inspector_duplicate_btn",
                                onClick = {
                                    val ev = ArrayList<FidgetEvent>(2)
                                    val dup = world.duplicatePart(selId, ev)
                                    dispatchEvents(ev)
                                    if (dup != null) selectedPartId = dup.spec.id
                                    uiSyncToken += 1
                                    frameCounter += 1L
                                }
                            )
                        }
                        item {
                            WorkbenchActionPill(
                                label = "SİL",
                                icon = Icons.Default.DeleteOutline,
                                active = false,
                                isDanger = true,
                                signalOrange = signalOrange,
                                isDark = isDark,
                                testTag = "inspector_delete_btn",
                                onClick = {
                                    val ev = ArrayList<FidgetEvent>(2)
                                    world.deletePart(selId, ev)
                                    dispatchEvents(ev)
                                    selectedPartId = null
                                    pendingLinkFromId = null
                                    pendingLinkType = null
                                    uiSyncToken += 1
                                    frameCounter += 1L
                                }
                            )
                        }
                    }
                }
            }

            // 4. BOTTOM BRAUN MODULAR PARTS DECK (MONTAJ) OR LIVE PLAY DECK (ÇALIŞTIR)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = surfaceBg,
                border = BorderStroke(1.dp, borderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (!isPlayMode) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Category Filter Tabs
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(MechPartCategory.entries) { cat ->
                                val active = selectedCategory == cat
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (active) signalOrange else if (isDark) Color(0xFF262A32) else Color(0xFFE9E5DC),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            selectedCategory = cat
                                            zarHaptics.tickPitched(1.08f)
                                        }
                                        .testTag("workbench_cat_${cat.name.lowercase()}")
                                ) {
                                    Text(
                                        text = cat.shortLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp
                                        ),
                                        color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }

                        // Spawnable Mechanical Building Blocks Tray
                        val visibleParts = remember(selectedCategory) {
                            if (selectedCategory == MechPartCategory.ALL) MechPartType.entries
                            else MechPartType.entries.filter { it.category == selectedCategory }
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(visibleParts) { partType ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isDark) Color(0xFF252932) else Color(0xFFFFFFFF),
                                    border = BorderStroke(1.dp, borderColor),
                                    modifier = Modifier
                                        .width(74.dp)
                                        .height(54.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            // Spiral stagger around center so consecutive spawns never collide on top of each other
                                            val angle = spawnCycle * 1.18f
                                            val rad = 0.05f + (spawnCycle % 4) * 0.045f
                                            spawnCycle += 1
                                            val sx = (0.50f + cos(angle) * rad).coerceIn(0.16f, 0.84f)
                                            val sy = (0.46f + sin(angle) * rad).coerceIn(0.16f, 0.84f)
                                            val ev = ArrayList<FidgetEvent>(2)
                                            val created = world.addPart(partType, sx, sy, ev)
                                            dispatchEvents(ev)
                                            selectedPartId = created.spec.id
                                            pendingLinkFromId = null
                                            pendingLinkType = null
                                            uiSyncToken += 1
                                            frameCounter += 1L
                                        }
                                        .testTag("workbench_spawn_${partType.name.lowercase()}")
                                        .semantics { contentDescription = "${partType.label} parçasını tezgaha ekle" }
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = partType.code,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.ExtraBold
                                            ),
                                            color = signalOrange
                                        )
                                        Text(
                                            text = partType.label,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Live Play Mode Bottom Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF22C55E))
                            )
                            Text(
                                text = "Butona bas, bilyeyi fırlat, dişliyi çevir",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        WorkbenchActionPill(
                            label = "+ BİLYE",
                            icon = Icons.Default.AddCircleOutline,
                            active = true,
                            signalOrange = signalOrange,
                            isDark = isDark,
                            testTag = "workbench_live_drop_ball_btn",
                            onClick = {
                                val ev = ArrayList<FidgetEvent>(2)
                                val offset = ((spawnCycle % 5) - 2) * 0.08f
                                spawnCycle += 1
                                world.addPart(MechPartType.STEEL_BALL, 0.50f + offset, 0.14f, ev)
                                dispatchEvents(ev)
                                uiSyncToken += 1
                                frameCounter += 1L
                            }
                        )
                    }
                }
            }
        }

        if (showBlueprintSheet) {
            MechBlueprintSheet(
                currentBlueprintId = world.currentBlueprintId,
                currentBlueprintName = world.currentBlueprintName,
                userBlueprints = userBlueprints,
                signalOrange = signalOrange,
                isDark = isDark,
                onSaveCurrent = { chosenName ->
                    val bp = world.exportBlueprint(
                        name = chosenName,
                        id = "user_${System.currentTimeMillis()}"
                    )
                    userBlueprints = MechContraptionStorage.saveUserBlueprint(context, bp)
                    world.currentBlueprintId = bp.id
                    world.currentBlueprintName = bp.name
                    zarHaptics.overdriveChime()
                    uiSyncToken += 1
                    showBlueprintSheet = false
                },
                onLoadBlueprint = { bp ->
                    world.loadBlueprint(bp, clearUndo = false)
                    selectedPartId = null
                    pendingLinkFromId = null
                    pendingLinkType = null
                    isPlayMode = bp.parts.isNotEmpty()
                    world.isPlayMode = isPlayMode
                    zarHaptics.eject()
                    uiSyncToken += 1
                    frameCounter += 1L
                    showBlueprintSheet = false
                },
                onDeleteUserBlueprint = { id ->
                    userBlueprints = MechContraptionStorage.deleteUserBlueprint(context, id)
                    zarHaptics.switchOff()
                },
                onDismiss = { showBlueprintSheet = false }
            )
        }
    }
}

@Composable
private fun ModeSegmentPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    signalOrange: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (selected) signalOrange else Color.Transparent,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
            .semantics { contentDescription = "$label modu" }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp
                ),
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun WorkbenchActionPill(
    label: String,
    icon: ImageVector?,
    active: Boolean,
    signalOrange: Color,
    isDark: Boolean,
    testTag: String,
    enabled: Boolean = true,
    isDanger: Boolean = false,
    onClick: () -> Unit
) {
    val bg = when {
        !enabled -> if (isDark) Color(0xFF1F2228) else Color(0xFFECE9E2)
        isDanger -> MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
        active -> signalOrange.copy(alpha = if (isDark) 0.28f else 0.16f)
        else -> if (isDark) Color(0xFF282C34) else Color(0xFFE7E3DA)
    }
    val fg = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.40f)
        isDanger -> MaterialTheme.colorScheme.error
        active -> signalOrange
        else -> MaterialTheme.colorScheme.onSurface
    }
    val stroke = when {
        isDanger -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
        active -> signalOrange.copy(alpha = 0.65f)
        else -> if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = BorderStroke(0.75.dp, stroke),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag)
            .semantics { contentDescription = label }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp
                ),
                color = fg,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
