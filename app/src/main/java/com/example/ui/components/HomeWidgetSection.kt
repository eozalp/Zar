package com.example.ui.components

import android.appwidget.AppWidgetHostView
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.view.ViewGroup
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BorderStyle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.WidthFull
import androidx.compose.material.icons.filled.WidthNormal
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.system.ClockAlignment
import com.example.system.ClockWidgetConfig
import com.example.system.HomeWidgetController
import com.example.system.HomeWidgetEntry
import com.example.system.WidgetFrameStyle
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Renders live, resizable Android AppWidgets AND optional built-in Zar widgets (e.g. Configurable Clock).
 * Supports borderless (NONE), ultra-thin (THIN), and card (CARD) frame styles per widget,
 * plus smooth vertical drag-to-resize and width/order controls in edit mode.
 */
@Composable
fun HomeWidgetSection(
    widgets: List<HomeWidgetEntry>,
    widgetController: HomeWidgetController,
    batteryPercent: Int?,
    onDarkWallpaper: Boolean,
    isEditMode: Boolean,
    onExitEditMode: () -> Unit,
    onAddWidgetClick: () -> Unit,
    onClockStatusClick: () -> Unit,
    onResizeWidget: (appWidgetId: Int, newHeightDp: Int) -> Unit,
    onToggleWidth: (appWidgetId: Int) -> Unit,
    onCycleFrameStyle: (appWidgetId: Int) -> Unit,
    onUpdateClockConfig: (appWidgetId: Int, ClockWidgetConfig) -> Unit,
    onMoveWidget: (appWidgetId: Int, delta: Int) -> Unit,
    onRemoveWidget: (appWidgetId: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (widgets.isEmpty()) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AnimatedVisibility(visible = isEditMode) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Widget Düzenleme",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalButton(
                        onClick = onAddWidgetClick,
                        modifier = Modifier.testTag("widget_edit_add_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Ekle")
                    }
                    FilledTonalButton(
                        onClick = onExitEditMode,
                        modifier = Modifier.testTag("widget_edit_done_btn")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Bitti")
                    }
                }
            }
        }

        widgets.forEachIndexed { idx, entry ->
            ResizableHomeWidgetCard(
                entry = entry,
                canMoveUp = idx > 0,
                canMoveDown = idx < widgets.lastIndex,
                widgetController = widgetController,
                batteryPercent = batteryPercent,
                onDarkWallpaper = onDarkWallpaper,
                isEditMode = isEditMode,
                onClockStatusClick = onClockStatusClick,
                onResize = { newHeight -> onResizeWidget(entry.appWidgetId, newHeight) },
                onToggleWidth = { onToggleWidth(entry.appWidgetId) },
                onCycleFrameStyle = { onCycleFrameStyle(entry.appWidgetId) },
                onUpdateClockConfig = { cfg -> onUpdateClockConfig(entry.appWidgetId, cfg) },
                onMoveUp = { onMoveWidget(entry.appWidgetId, -1) },
                onMoveDown = { onMoveWidget(entry.appWidgetId, +1) },
                onRemove = { onRemoveWidget(entry.appWidgetId) }
            )
        }
    }
}

@Composable
private fun ResizableHomeWidgetCard(
    entry: HomeWidgetEntry,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    widgetController: HomeWidgetController,
    batteryPercent: Int?,
    onDarkWallpaper: Boolean,
    isEditMode: Boolean,
    onClockStatusClick: () -> Unit,
    onResize: (Int) -> Unit,
    onToggleWidth: () -> Unit,
    onCycleFrameStyle: () -> Unit,
    onUpdateClockConfig: (ClockWidgetConfig) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    var liveHeightDp by remember(entry.appWidgetId, entry.heightDp) {
        mutableFloatStateOf(entry.heightDp.toFloat())
    }

    val hostView: AppWidgetHostView? = remember(entry.appWidgetId, entry.isBuiltInClock) {
        if (entry.isBuiltInClock) null else widgetController.createHostView(context, entry)
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        val targetWidthFraction = if (entry.fullWidth) 1f else 0.56f
        val targetWidthDp = (maxWidth.value * targetWidthFraction).roundToInt().coerceAtLeast(120)
        val clampedHeight = liveHeightDp.roundToInt()
            .coerceIn(HomeWidgetEntry.MIN_HEIGHT_DP, HomeWidgetEntry.MAX_HEIGHT_DP)

        LaunchedEffect(hostView, targetWidthDp, clampedHeight) {
            if (hostView != null) {
                widgetController.updateWidgetSize(hostView, targetWidthDp, clampedHeight)
            }
        }

        val containerColor = when {
            isEditMode -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.92f)
            entry.frameStyle == WidgetFrameStyle.NONE -> Color.Transparent
            entry.frameStyle == WidgetFrameStyle.THIN -> MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.22f)
            else -> MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.78f)
        }
        val containerBorder = when {
            isEditMode -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
            entry.frameStyle == WidgetFrameStyle.NONE -> null
            entry.frameStyle == WidgetFrameStyle.THIN -> BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
            else -> BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
        }
        val innerPadding = when {
            isEditMode -> 4.dp
            entry.frameStyle == WidgetFrameStyle.NONE -> 0.dp
            entry.frameStyle == WidgetFrameStyle.THIN -> 2.dp
            else -> 6.dp
        }
        val cornerRadius = when (entry.frameStyle) {
            WidgetFrameStyle.NONE -> 18.dp
            WidgetFrameStyle.THIN -> 20.dp
            WidgetFrameStyle.CARD -> 22.dp
        }

        Surface(
            shape = RoundedCornerShape(cornerRadius),
            color = containerColor,
            border = containerBorder,
            modifier = Modifier
                .fillMaxWidth(targetWidthFraction)
                .testTag("home_widget_${entry.appWidgetId}")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (isEditMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${entry.label} · ${entry.frameStyle.label}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 6.dp)
                        )
                        IconButton(
                            onClick = onCycleFrameStyle,
                            modifier = Modifier.testTag("widget_frame_cycle_${entry.appWidgetId}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.BorderStyle,
                                contentDescription = "Çerçeve: ${entry.frameStyle.label}",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = onToggleWidth) {
                            Icon(
                                imageVector = if (entry.fullWidth) Icons.Default.WidthNormal else Icons.Default.WidthFull,
                                contentDescription = if (entry.fullWidth) "Yarım genişlik" else "Tam genişlik",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        if (canMoveUp) {
                            IconButton(onClick = onMoveUp) {
                                Icon(Icons.Default.ArrowUpward, contentDescription = "Yukarı taşı", modifier = Modifier.size(18.dp))
                            }
                        }
                        if (canMoveDown) {
                            IconButton(onClick = onMoveDown) {
                                Icon(Icons.Default.ArrowDownward, contentDescription = "Aşağı taşı", modifier = Modifier.size(18.dp))
                            }
                        }
                        IconButton(onClick = onRemove) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = "Widget'ı kaldır",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Inline Clock Widget customization pills in Edit Mode
                    if (entry.isBuiltInClock) {
                        val cfg = entry.clockConfig
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceContainerLow),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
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
                                    label = { Text("Hiza: ${cfg.alignment.label}") }
                                )
                            }
                            item {
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        val nextScale = when {
                                            cfg.fontScale < 0.9f -> 1.0f
                                            cfg.fontScale < 1.15f -> 1.25f
                                            else -> 0.8f
                                        }
                                        onUpdateClockConfig(cfg.copy(fontScale = nextScale))
                                    },
                                    label = { Text("Boyut %${(cfg.fontScale * 100).roundToInt()}") }
                                )
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(clampedHeight.dp)
                        .padding(innerPadding)
                        .clip(RoundedCornerShape(if (entry.frameStyle == WidgetFrameStyle.NONE) 16.dp else 14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (entry.isBuiltInClock) {
                        BuiltInClockWidgetView(
                            config = entry.clockConfig,
                            heightDp = clampedHeight,
                            batteryPercent = batteryPercent,
                            onDarkWallpaper = onDarkWallpaper && entry.frameStyle != WidgetFrameStyle.CARD,
                            onStatusClick = onClockStatusClick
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

                if (isEditMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = {
                                val next = (clampedHeight - 24).coerceAtLeast(HomeWidgetEntry.MIN_HEIGHT_DP)
                                liveHeightDp = next.toFloat()
                                onResize(next)
                            }
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "Yüksekliği azalt", modifier = Modifier.size(18.dp))
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .pointerInput(entry.appWidgetId) {
                                    detectVerticalDragGestures(
                                        onDragEnd = {
                                            onResize(
                                                liveHeightDp.roundToInt()
                                                    .coerceIn(HomeWidgetEntry.MIN_HEIGHT_DP, HomeWidgetEntry.MAX_HEIGHT_DP)
                                            )
                                        },
                                        onVerticalDrag = { change, dragAmount ->
                                            change.consume()
                                            val deltaDp = with(density) { dragAmount.toDp().value }
                                            liveHeightDp = (liveHeightDp + deltaDp)
                                                .coerceIn(
                                                    HomeWidgetEntry.MIN_HEIGHT_DP.toFloat(),
                                                    HomeWidgetEntry.MAX_HEIGHT_DP.toFloat()
                                                )
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Default.DragHandle,
                                        contentDescription = "Boyutlandırmak için sürükle",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "${clampedHeight}dp · Sürükle",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = {
                                val next = (clampedHeight + 24).coerceAtMost(HomeWidgetEntry.MAX_HEIGHT_DP)
                                liveHeightDp = next.toFloat()
                                onResize(next)
                            }
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Yüksekliği artır", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BuiltInClockWidgetView(
    config: ClockWidgetConfig,
    heightDp: Int,
    batteryPercent: Int?,
    onDarkWallpaper: Boolean,
    onStatusClick: () -> Unit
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

    LaunchedEffect(config.showSeconds) {
        if (config.showSeconds) {
            while (true) {
                nowMillis = System.currentTimeMillis()
                delay(1000L)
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onStatusClick
            )
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = horizAlign
    ) {
        Text(
            text = timeText,
            fontSize = clockFontSize,
            lineHeight = (clockFontSize.value * 1.06f).sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = (-1.8).sp,
            color = primaryColor,
            maxLines = 1
        )
        if (metaLine.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = metaLine,
                style = MaterialTheme.typography.bodyMedium,
                color = secondaryColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
