package com.example.ui.components

import android.appwidget.AppWidgetHostView
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.view.ViewGroup
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BorderStyle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.system.ClockAlignment
import com.example.system.ClockWidgetConfig
import com.example.system.HardwareToggleId
import com.example.system.HomeWidgetController
import com.example.system.HomeWidgetEntry
import com.example.system.WidgetFrameStyle
import com.example.system.ZarAppWidgetHostView
import com.example.ui.theme.LocalZarVisualStyle
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Effortless, minimalist Home Widget host:
 * - Long-press ANY widget (Android AppWidget or built-in Clock) to edit it directly.
 * - Drag any of the 4 corner handles to resize width & height smoothly in 2D.
 * - Tap the small Save pill (or tap outside / press Back) to finish.
 */
@Composable
fun HomeWidgetSection(
    widgets: List<HomeWidgetEntry>,
    widgetController: HomeWidgetController,
    batteryPercent: Int?,
    hardwareToggleStates: Map<HardwareToggleId, Boolean> = emptyMap(),
    onDarkWallpaper: Boolean,
    isEditMode: Boolean,
    editingWidgetId: Int?,
    onLongPressWidget: (appWidgetId: Int) -> Unit,
    onSaveAndExitEdit: () -> Unit,
    onAddWidgetClick: () -> Unit,
    onClockStatusClick: () -> Unit,
    onHardwareToggle: (HardwareToggleId, Boolean) -> Unit = { _, _ -> },
    onLockScreen: () -> Unit = {},
    onResizeWidgetBounds: (appWidgetId: Int, newHeightDp: Int, newWidthFraction: Float) -> Unit,
    onCycleFrameStyle: (appWidgetId: Int) -> Unit,
    onUpdateClockConfig: (appWidgetId: Int, ClockWidgetConfig) -> Unit,
    onRemoveWidget: (appWidgetId: Int) -> Unit,
    hapticEnabled: Boolean = true,
    onOpenFidget: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (widgets.isEmpty()) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        widgets.forEach { entry ->
            val isThisEditing = isEditMode && (editingWidgetId == null || editingWidgetId == entry.appWidgetId)
            ResizableHomeWidgetCard(
                entry = entry,
                widgetController = widgetController,
                batteryPercent = batteryPercent,
                hardwareToggleStates = hardwareToggleStates,
                onDarkWallpaper = onDarkWallpaper,
                isEditing = isThisEditing,
                onLongPress = { onLongPressWidget(entry.appWidgetId) },
                onSaveAndExit = onSaveAndExitEdit,
                onAddWidgetClick = onAddWidgetClick,
                onClockStatusClick = onClockStatusClick,
                onHardwareToggle = onHardwareToggle,
                onLockScreen = onLockScreen,
                onResizeBounds = { h, w -> onResizeWidgetBounds(entry.appWidgetId, h, w) },
                onCycleFrameStyle = { onCycleFrameStyle(entry.appWidgetId) },
                onUpdateClockConfig = { cfg -> onUpdateClockConfig(entry.appWidgetId, cfg) },
                onRemove = { onRemoveWidget(entry.appWidgetId) },
                hapticEnabled = hapticEnabled,
                onOpenFidget = onOpenFidget
            )
        }
    }
}

@Composable
private fun ResizableHomeWidgetCard(
    entry: HomeWidgetEntry,
    widgetController: HomeWidgetController,
    batteryPercent: Int?,
    hardwareToggleStates: Map<HardwareToggleId, Boolean>,
    onDarkWallpaper: Boolean,
    isEditing: Boolean,
    onLongPress: () -> Unit,
    onSaveAndExit: () -> Unit,
    onAddWidgetClick: () -> Unit,
    onClockStatusClick: () -> Unit,
    onHardwareToggle: (HardwareToggleId, Boolean) -> Unit,
    onLockScreen: () -> Unit,
    onResizeBounds: (heightDp: Int, widthFraction: Float) -> Unit,
    onCycleFrameStyle: () -> Unit,
    onUpdateClockConfig: (ClockWidgetConfig) -> Unit,
    onRemove: () -> Unit,
    hapticEnabled: Boolean = true,
    onOpenFidget: () -> Unit = {}
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val currentOnLongPress by rememberUpdatedState(onLongPress)

    var liveHeightDp by remember(entry.appWidgetId, entry.heightDp) {
        mutableFloatStateOf(entry.heightDp.toFloat())
    }
    var liveWidthFraction by remember(entry.appWidgetId, entry.widthFraction) {
        mutableFloatStateOf(entry.clampedWidthFraction)
    }

    val hostView: AppWidgetHostView? = remember(entry.appWidgetId, entry.isBuiltIn) {
        if (entry.isBuiltIn) null
        else widgetController.createHostView(context, entry) { currentOnLongPress() }
    }

    // Keep long-press callback and edit-mode click suppression synced on the native host view
    LaunchedEffect(hostView, isEditing) {
        val zarHost = hostView as? ZarAppWidgetHostView ?: return@LaunchedEffect
        zarHost.onLongPressListener = { currentOnLongPress() }
        zarHost.suppressChildClicks = isEditing
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        val availableWidthDp = maxWidth.value.coerceAtLeast(180f)
        val clampedW = liveWidthFraction.coerceIn(
            HomeWidgetEntry.MIN_WIDTH_FRACTION,
            HomeWidgetEntry.MAX_WIDTH_FRACTION
        )
        val clampedH = liveHeightDp.roundToInt().coerceIn(
            HomeWidgetEntry.MIN_HEIGHT_DP,
            HomeWidgetEntry.MAX_HEIGHT_DP
        )
        val targetWidthDp = (availableWidthDp * clampedW).roundToInt().coerceAtLeast(110)

        LaunchedEffect(hostView, targetWidthDp, clampedH) {
            if (hostView != null) {
                widgetController.updateWidgetSize(hostView, targetWidthDp, clampedH)
            }
        }

        val containerColor = when {
            entry.frameStyle == WidgetFrameStyle.NONE -> Color.Transparent
            entry.frameStyle == WidgetFrameStyle.THIN -> MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.22f)
            else -> MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.78f)
        }
        val containerBorder = when {
            isEditing -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
            entry.frameStyle == WidgetFrameStyle.NONE -> null
            entry.frameStyle == WidgetFrameStyle.THIN -> BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
            else -> BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
        }
        val innerPadding = when (entry.frameStyle) {
            WidgetFrameStyle.NONE -> 0.dp
            WidgetFrameStyle.THIN -> 2.dp
            WidgetFrameStyle.CARD -> 6.dp
        }
        val cornerRadius = when (entry.frameStyle) {
            WidgetFrameStyle.NONE -> 18.dp
            WidgetFrameStyle.THIN -> 20.dp
            WidgetFrameStyle.CARD -> 22.dp
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = if (isEditing) 10.dp else 0.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clampedW)
                    .height(clampedH.dp)
                    .testTag("home_widget_${entry.appWidgetId}"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(cornerRadius),
                    color = containerColor,
                    border = containerBorder,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .clip(RoundedCornerShape(if (entry.frameStyle == WidgetFrameStyle.NONE) 16.dp else 14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (entry.isBuiltInClock) {
                            BuiltInClockWidgetView(
                                config = entry.clockConfig,
                                heightDp = clampedH,
                                batteryPercent = batteryPercent,
                                onDarkWallpaper = onDarkWallpaper && entry.frameStyle != WidgetFrameStyle.CARD,
                                onStatusClick = if (isEditing) ({}) else onClockStatusClick,
                                onLongPress = onLongPress
                            )
                        } else if (entry.isBuiltInToggles) {
                            BuiltInQuickTogglesWidgetView(
                                toggleStates = hardwareToggleStates,
                                isEditing = isEditing,
                                onHardwareToggle = onHardwareToggle,
                                onLockScreen = onLockScreen,
                                onLongPress = onLongPress
                            )
                        } else if (entry.isBuiltInWellbeing) {
                            BuiltInWellbeingHeatmapWidget(
                                heightDp = clampedH,
                                onDarkWallpaper = onDarkWallpaper && entry.frameStyle != WidgetFrameStyle.CARD,
                                isEditing = isEditing,
                                onLongPress = onLongPress
                            )
                        } else if (entry.isBuiltInBraunFidgetMini) {
                            BuiltInBraunFidgetMiniWidget(
                                hapticEnabled = hapticEnabled,
                                isEditing = isEditing,
                                onOpenFidget = onOpenFidget,
                                onLongPress = onLongPress
                            )
                        } else if (entry.isBuiltInBraunDice) {
                            BuiltInBraunDiceWidget(
                                hapticEnabled = hapticEnabled,
                                isEditing = isEditing,
                                onLongPress = onLongPress
                            )
                        } else if (entry.isBuiltInBraunTimer) {
                            BuiltInBraunTimerWidget(
                                hapticEnabled = hapticEnabled,
                                isEditing = isEditing,
                                onLongPress = onLongPress
                            )
                        } else if (entry.isBuiltInBraunSynthPop) {
                            BuiltInBraunSynthPopWidget(
                                hapticEnabled = hapticEnabled,
                                isEditing = isEditing,
                                onLongPress = onLongPress
                            )
                        } else if (entry.isBuiltInBraunSequencer) {
                            BuiltInBraunSequencerWidget(
                                hapticEnabled = hapticEnabled,
                                isEditing = isEditing,
                                onLongPress = onLongPress
                            )
                        } else if (entry.isBuiltInBraunAbacus) {
                            BuiltInBraunAbacusWidget(
                                hapticEnabled = hapticEnabled,
                                isEditing = isEditing,
                                onLongPress = onLongPress
                            )
                        } else if (entry.isBuiltInBraunLightsOut) {
                            BuiltInBraunLightsOutWidget(
                                hapticEnabled = hapticEnabled,
                                isEditing = isEditing,
                                onLongPress = onLongPress
                            )
                        } else if (entry.isBuiltInBraunOrrery) {
                            BuiltInBraunOrreryWidget(
                                hapticEnabled = hapticEnabled,
                                isEditing = isEditing,
                                onLongPress = onLongPress
                            )
                        } else if (entry.isBuiltInBraunLevel) {
                            BuiltInBraunLevelWidget(
                                hapticEnabled = hapticEnabled,
                                isEditing = isEditing,
                                onLongPress = onLongPress
                            )
                        } else if (entry.isBuiltInBraunRotor) {
                            BuiltInBraunRotorWidget(
                                hapticEnabled = hapticEnabled,
                                isEditing = isEditing,
                                onLongPress = onLongPress
                            )
                        } else if (entry.isBuiltInBraunCockpit) {
                            BuiltInBraunCockpitWidget(
                                hapticEnabled = hapticEnabled,
                                isEditing = isEditing,
                                onLongPress = onLongPress
                            )
                        } else if (entry.isBuiltInBraunSwitches) {
                            BuiltInBraunSwitchesWidget(
                                hapticEnabled = hapticEnabled,
                                isEditing = isEditing,
                                onLongPress = onLongPress
                            )
                        } else if (hostView != null) {
                            AndroidView(
                                factory = {
                                    (hostView.parent as? ViewGroup)?.removeView(hostView)
                                    hostView
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = "${entry.label} yüklenemedi",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // 4 minimalist draggable corner resize handles (only shown while editing this widget)
                if (isEditing) {
                    val commitBounds = {
                        val finalH = liveHeightDp.roundToInt().coerceIn(
                            HomeWidgetEntry.MIN_HEIGHT_DP,
                            HomeWidgetEntry.MAX_HEIGHT_DP
                        )
                        val finalW = liveWidthFraction.coerceIn(
                            HomeWidgetEntry.MIN_WIDTH_FRACTION,
                            HomeWidgetEntry.MAX_WIDTH_FRACTION
                        )
                        onResizeBounds(finalH, finalW)
                    }

                    val applyCornerDrag: (dxPx: Float, dyPx: Float, xSign: Float, ySign: Float) -> Unit =
                        { dxPx, dyPx, xSign, ySign ->
                            val dxDp = with(density) { dxPx.toDp().value }
                            val dyDp = with(density) { dyPx.toDp().value }
                            // Multiply dx by 2 because widget is centered horizontally (tracks finger 1:1)
                            val deltaFraction = (dxDp * xSign * 2f) / availableWidthDp
                            liveWidthFraction = (liveWidthFraction + deltaFraction).coerceIn(
                                HomeWidgetEntry.MIN_WIDTH_FRACTION,
                                HomeWidgetEntry.MAX_WIDTH_FRACTION
                            )
                            liveHeightDp = (liveHeightDp + dyDp * ySign).coerceIn(
                                HomeWidgetEntry.MIN_HEIGHT_DP.toFloat(),
                                HomeWidgetEntry.MAX_HEIGHT_DP.toFloat()
                            )
                        }

                    CornerResizeHandle(
                        alignment = Alignment.TopStart,
                        offsetX = (-10).dp,
                        offsetY = (-10).dp,
                        description = "Sol üst köşeden boyutlandır",
                        tag = "widget_handle_tl_${entry.appWidgetId}",
                        onDrag = { dx, dy -> applyCornerDrag(dx, dy, -1f, -1f) },
                        onDragEnd = commitBounds
                    )
                    CornerResizeHandle(
                        alignment = Alignment.TopEnd,
                        offsetX = 10.dp,
                        offsetY = (-10).dp,
                        description = "Sağ üst köşeden boyutlandır",
                        tag = "widget_handle_tr_${entry.appWidgetId}",
                        onDrag = { dx, dy -> applyCornerDrag(dx, dy, +1f, -1f) },
                        onDragEnd = commitBounds
                    )
                    CornerResizeHandle(
                        alignment = Alignment.BottomStart,
                        offsetX = (-10).dp,
                        offsetY = 10.dp,
                        description = "Sol alt köşeden boyutlandır",
                        tag = "widget_handle_bl_${entry.appWidgetId}",
                        onDrag = { dx, dy -> applyCornerDrag(dx, dy, -1f, +1f) },
                        onDragEnd = commitBounds
                    )
                    CornerResizeHandle(
                        alignment = Alignment.BottomEnd,
                        offsetX = 10.dp,
                        offsetY = 10.dp,
                        description = "Sağ alt köşeden boyutlandır",
                        tag = "widget_handle_br_${entry.appWidgetId}",
                        onDrag = { dx, dy -> applyCornerDrag(dx, dy, +1f, +1f) },
                        onDragEnd = commitBounds
                    )
                }
            }

            // Minimalist floating action pill: small Save button + Frame / Add / Delete icons
            if (isEditing) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 4.dp,
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier.padding(start = 6.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Surface(
                            onClick = {
                                onResizeBounds(clampedH, clampedW)
                                onSaveAndExit()
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("widget_edit_save_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Kaydet",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Kaydet",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }

                        IconButton(
                            onClick = onCycleFrameStyle,
                            modifier = Modifier.testTag("widget_frame_cycle_${entry.appWidgetId}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.BorderStyle,
                                contentDescription = "Çerçeve: ${entry.frameStyle.label}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = onAddWidgetClick,
                            modifier = Modifier.testTag("widget_edit_add_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Widget ekle",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = onRemove,
                            modifier = Modifier.testTag("widget_remove_${entry.appWidgetId}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Widget'ı sil",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Compact inline Clock toggles only when editing the built-in Clock widget
                if (entry.isBuiltInClock) {
                    val cfg = entry.clockConfig
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        item {
                            FilterChip(
                                selected = cfg.showDate,
                                onClick = { onUpdateClockConfig(cfg.copy(showDate = !cfg.showDate)) },
                                label = { Text("Tarih") }
                            )
                        }
                        item {
                            FilterChip(
                                selected = cfg.showBattery,
                                onClick = { onUpdateClockConfig(cfg.copy(showBattery = !cfg.showBattery)) },
                                label = { Text("Pil") }
                            )
                        }
                        item {
                            FilterChip(
                                selected = cfg.showSeconds,
                                onClick = { onUpdateClockConfig(cfg.copy(showSeconds = !cfg.showSeconds)) },
                                label = { Text("Saniye") }
                            )
                        }
                        item {
                            FilterChip(
                                selected = cfg.alignment == ClockAlignment.START,
                                onClick = { onUpdateClockConfig(cfg.copy(alignment = cfg.alignment.toggle())) },
                                label = { Text(cfg.alignment.label) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.CornerResizeHandle(
    alignment: Alignment,
    offsetX: androidx.compose.ui.unit.Dp,
    offsetY: androidx.compose.ui.unit.Dp,
    description: String,
    tag: String,
    onDrag: (dxPx: Float, dyPx: Float) -> Unit,
    onDragEnd: () -> Unit
) {
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)

    Box(
        modifier = Modifier
            .align(alignment)
            .offset(x = offsetX, y = offsetY)
            .size(48.dp)
            .semantics { contentDescription = description }
            .testTag(tag)
            .pointerInput(tag) {
                detectDragGestures(
                    onDragEnd = { currentOnDragEnd() },
                    onDragCancel = { currentOnDragEnd() },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        currentOnDrag(dragAmount.x, dragAmount.y)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            border = BorderStroke(2.5.dp, MaterialTheme.colorScheme.surface),
            shadowElevation = 3.dp,
            modifier = Modifier.size(18.dp)
        ) {}
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BuiltInClockWidgetView(
    config: ClockWidgetConfig,
    heightDp: Int,
    batteryPercent: Int?,
    onDarkWallpaper: Boolean,
    onStatusClick: () -> Unit,
    onLongPress: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Zero-polling on minute mode via ACTION_TIME_TICK; 1s ticker only when user explicitly enables seconds
    DisposableEffect(context, lifecycleOwner) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                nowMillis = System.currentTimeMillis()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        var registered = false
        fun registerSafe() {
            if (!registered) {
                runCatching {
                    ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
                    registered = true
                }
            }
            nowMillis = System.currentTimeMillis()
        }
        fun unregisterSafe() {
            if (registered) {
                runCatching { context.unregisterReceiver(receiver) }
                registered = false
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> registerSafe()
                Lifecycle.Event.ON_STOP -> unregisterSafe()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) registerSafe()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            unregisterSafe()
        }
    }

    // Lifecycle-gated seconds ticker: zero background wakeups when screen is off or launcher is paused
    LaunchedEffect(config.showSeconds, lifecycleOwner) {
        if (config.showSeconds) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    val now = System.currentTimeMillis()
                    nowMillis = now
                    val waitMs = (1000L - (now % 1000L)).coerceIn(50L, 1000L)
                    delay(waitMs)
                }
            }
        }
    }

    val timePattern = if (config.showSeconds) "HH:mm:ss" else "HH:mm"
    val timeFormatter = remember(timePattern) { SimpleDateFormat(timePattern, Locale.getDefault()) }
    val dateFormatter = remember { SimpleDateFormat("d MMMM EEEE", Locale.forLanguageTag("tr")) }
    val timeText = remember(nowMillis, timeFormatter) { timeFormatter.format(Date(nowMillis)) }
    val dateText = remember(nowMillis, dateFormatter) { dateFormatter.format(Date(nowMillis)) }

    val baseSp = (heightDp * 0.44f).coerceIn(34f, 84f) * config.fontScale
    val clockFontSize = (if (config.showSeconds) baseSp * 0.80f else baseSp).coerceIn(28f, 92f).sp
    val horizAlign = if (config.alignment == ClockAlignment.START) Alignment.Start else Alignment.CenterHorizontally

    val primaryColor = if (onDarkWallpaper) Color.White else MaterialTheme.colorScheme.onSurface
    val secondaryColor = if (onDarkWallpaper) Color.White.copy(alpha = 0.84f) else MaterialTheme.colorScheme.onSurfaceVariant

    val metaLine = buildString {
        if (config.showDate) append(dateText)
        if (config.showBattery && batteryPercent != null) {
            if (isNotEmpty()) append(" · ")
            append("%$batteryPercent")
        }
    }

    val visualStyle = LocalZarVisualStyle.current
    val flowingClockActive = visualStyle.eyecandyEnabled && visualStyle.springAnimationsEnabled

    val clockStyle = MaterialTheme.typography.displayLarge.copy(
        fontSize = clockFontSize,
        lineHeight = (clockFontSize.value * 1.06f).sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = (-1.8).sp,
        fontFeatureSettings = "tnum"
    )
    val timeParts = remember(timeText) { timeText.split(":") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (visualStyle.eyecandyEnabled && onDarkWallpaper) {
                    Modifier.drawBehind {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.24f),
                                    Color.Transparent
                                ),
                                center = Offset(
                                    x = if (config.alignment == ClockAlignment.START) size.width * 0.28f else size.width * 0.5f,
                                    y = size.height * 0.48f
                                ),
                                radius = maxOf(size.width, size.height) * 0.62f
                            )
                        )
                    }
                } else Modifier
            )
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onStatusClick,
                onLongClick = onLongPress
            )
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = horizAlign
    ) {
        if (flowingClockActive && timeParts.size >= 2) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                timeParts.forEachIndexed { idx, segment ->
                    RollingOdometerText(
                        text = segment,
                        style = clockStyle,
                        color = primaryColor,
                        animate = true
                    )
                    if (idx < timeParts.lastIndex) {
                        Text(
                            text = ":",
                            style = clockStyle,
                            color = primaryColor.copy(alpha = 0.78f),
                            maxLines = 1
                        )
                    }
                }
            }
        } else {
            Text(
                text = timeText,
                style = clockStyle,
                color = primaryColor,
                maxLines = 1
            )
        }
        if (metaLine.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = metaLine,
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                color = secondaryColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BuiltInQuickTogglesWidgetView(
    toggleStates: Map<HardwareToggleId, Boolean>,
    isEditing: Boolean,
    onHardwareToggle: (HardwareToggleId, Boolean) -> Unit,
    onLockScreen: () -> Unit,
    onLongPress: () -> Unit
) {
    val visualStyle = LocalZarVisualStyle.current
    val items = listOf(
        Triple(Icons.Default.FlashlightOn, "Fener", HardwareToggleId.TORCH),
        Triple(Icons.Default.NotificationsOff, "Sessiz", HardwareToggleId.RINGER_SILENT),
        Triple(Icons.Default.DoNotDisturbOn, "DND", HardwareToggleId.DND),
        Triple(Icons.Default.ScreenRotation, "Döndür", HardwareToggleId.AUTO_ROTATE),
        Triple(Icons.Default.Lock, "Kilitle", null)
    )

    Row(
        modifier = Modifier
            .fillMaxSize()
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
                onLongClick = onLongPress
            )
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { (icon, label, toggleId) ->
            val isOn = toggleId != null && (toggleStates[toggleId] == true)
            val pillColor = if (isOn) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = visualStyle.surfaceAlpha(1f, 0.90f))
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = visualStyle.pillAlpha())
            }
            val iconColor = if (isOn) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            }

            Surface(
                shape = CircleShape,
                color = pillColor,
                modifier = Modifier
                    .size(48.dp)
                    .combinedClickable(
                        onClick = {
                            if (!isEditing) {
                                if (toggleId != null) onHardwareToggle(toggleId, !isOn)
                                else onLockScreen()
                            }
                        },
                        onLongClick = onLongPress
                    )
                    .testTag("widget_quick_toggle_${toggleId?.name ?: "LOCK"}")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = iconColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

