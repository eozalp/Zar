package com.example.system

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.SizeF
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.compose.runtime.Immutable
import java.util.Locale
import kotlin.math.hypot

/**
 * Visual frame thickness around placed home screen widgets.
 * NONE is the clean default so Android widgets float directly on the canvas with zero white halo.
 */
enum class WidgetFrameStyle(val label: String) {
    NONE("Çerçevesiz"),
    THIN("İnce"),
    CARD("Kart");

    fun next(): WidgetFrameStyle = when (this) {
        NONE -> THIN
        THIN -> CARD
        CARD -> NONE
    }
}

enum class ClockAlignment(val label: String) {
    CENTER("Orta"),
    START("Sol");

    fun toggle(): ClockAlignment = if (this == CENTER) START else CENTER
}

@Immutable
data class ClockWidgetConfig(
    val showDate: Boolean = true,
    val showBattery: Boolean = true,
    val showSeconds: Boolean = false,
    val alignment: ClockAlignment = ClockAlignment.CENTER,
    val fontScale: Float = 1.0f
) {
    fun encode(): String =
        "${if (showDate) 1 else 0},${if (showBattery) 1 else 0},${if (showSeconds) 1 else 0},${alignment.name},$fontScale"

    companion object {
        fun decode(raw: String?): ClockWidgetConfig {
            if (raw.isNullOrBlank()) return ClockWidgetConfig()
            val p = raw.split(",")
            return ClockWidgetConfig(
                showDate = p.getOrNull(0) != "0",
                showBattery = p.getOrNull(1) != "0",
                showSeconds = p.getOrNull(2) == "1",
                alignment = runCatching { ClockAlignment.valueOf(p.getOrNull(3).orEmpty()) }.getOrDefault(ClockAlignment.CENTER),
                fontScale = (p.getOrNull(4)?.toFloatOrNull() ?: 1.0f).coerceIn(0.65f, 1.5f)
            )
        }
    }
}

@Immutable
data class HomeWidgetEntry(
    val appWidgetId: Int,
    val providerFlatName: String,
    val label: String,
    val heightDp: Int = 160,
    val fullWidth: Boolean = true,
    val orderIndex: Int = 0,
    val frameStyle: WidgetFrameStyle = WidgetFrameStyle.NONE,
    val clockConfig: ClockWidgetConfig = ClockWidgetConfig(),
    val widthFraction: Float = if (fullWidth) MAX_WIDTH_FRACTION else 0.56f
) {
    val isBuiltInClock: Boolean
        get() = providerFlatName == BUILTIN_CLOCK_PROVIDER

    val isBuiltInToggles: Boolean
        get() = providerFlatName == BUILTIN_TOGGLES_PROVIDER

    val isBuiltInWellbeing: Boolean
        get() = providerFlatName == BUILTIN_WELLBEING_PROVIDER

    val isBuiltInBraunFidgetMini: Boolean
        get() = providerFlatName == BUILTIN_BRAUN_FIDGET_MINI_PROVIDER

    val isBuiltInBraunDice: Boolean
        get() = providerFlatName == BUILTIN_BRAUN_DICE_PROVIDER

    val isBuiltInBraunTimer: Boolean
        get() = providerFlatName == BUILTIN_BRAUN_TIMER_PROVIDER

    val isBuiltInBraunSynthPop: Boolean
        get() = providerFlatName == BUILTIN_BRAUN_SYNTH_POP_PROVIDER

    val isBuiltInBraunSequencer: Boolean
        get() = providerFlatName == BUILTIN_BRAUN_SEQUENCER_PROVIDER

    val isBuiltInBraunAbacus: Boolean
        get() = providerFlatName == BUILTIN_BRAUN_ABACUS_PROVIDER

    val isBuiltInBraunLightsOut: Boolean
        get() = providerFlatName == BUILTIN_BRAUN_LIGHTS_OUT_PROVIDER

    val isBuiltInBraunOrrery: Boolean
        get() = providerFlatName == BUILTIN_BRAUN_ORRERY_PROVIDER

    val isBuiltInBraunLevel: Boolean
        get() = providerFlatName == BUILTIN_BRAUN_LEVEL_PROVIDER

    val isBuiltInBraunRotor: Boolean
        get() = providerFlatName == BUILTIN_BRAUN_ROTOR_PROVIDER

    val isBuiltInBraunCockpit: Boolean
        get() = providerFlatName == BUILTIN_BRAUN_COCKPIT_PROVIDER

    val isBuiltInBraunSwitches: Boolean
        get() = providerFlatName == BUILTIN_BRAUN_SWITCHES_PROVIDER

    val isBuiltIn: Boolean
        get() = isBuiltInClock || isBuiltInToggles || isBuiltInWellbeing ||
            isBuiltInBraunFidgetMini || isBuiltInBraunDice || isBuiltInBraunTimer ||
            isBuiltInBraunSynthPop || isBuiltInBraunSequencer || isBuiltInBraunAbacus ||
            isBuiltInBraunLightsOut || isBuiltInBraunOrrery ||
            isBuiltInBraunLevel || isBuiltInBraunRotor ||
            isBuiltInBraunCockpit || isBuiltInBraunSwitches

    val clampedWidthFraction: Float
        get() = widthFraction.coerceIn(MIN_WIDTH_FRACTION, MAX_WIDTH_FRACTION)

    companion object {
        const val MIN_HEIGHT_DP = 76
        const val MAX_HEIGHT_DP = 440
        const val MIN_WIDTH_FRACTION = 0.42f
        const val MAX_WIDTH_FRACTION = 1.0f
        const val BUILTIN_CLOCK_PROVIDER = "zar://builtin/clock"
        const val BUILTIN_CLOCK_WIDGET_ID = -1001
        const val BUILTIN_TOGGLES_PROVIDER = "zar://builtin/toggles"
        const val BUILTIN_TOGGLES_WIDGET_ID = -2001
        const val BUILTIN_WELLBEING_PROVIDER = "zar://builtin/wellbeing"
        const val BUILTIN_WELLBEING_WIDGET_ID = -3001
        const val BUILTIN_BRAUN_FIDGET_MINI_PROVIDER = "zar://builtin/braun_fidget_mini"
        const val BUILTIN_BRAUN_FIDGET_MINI_ID = -4001
        const val BUILTIN_BRAUN_DICE_PROVIDER = "zar://builtin/braun_dice"
        const val BUILTIN_BRAUN_DICE_ID = -5001
        const val BUILTIN_BRAUN_TIMER_PROVIDER = "zar://builtin/braun_timer"
        const val BUILTIN_BRAUN_TIMER_ID = -6001
        const val BUILTIN_BRAUN_SYNTH_POP_PROVIDER = "zar://builtin/braun_synth_pop"
        const val BUILTIN_BRAUN_SYNTH_POP_ID = -7001
        const val BUILTIN_BRAUN_SEQUENCER_PROVIDER = "zar://builtin/braun_sequencer"
        const val BUILTIN_BRAUN_SEQUENCER_ID = -8001
        const val BUILTIN_BRAUN_ABACUS_PROVIDER = "zar://builtin/braun_abacus"
        const val BUILTIN_BRAUN_ABACUS_ID = -9001
        const val BUILTIN_BRAUN_LIGHTS_OUT_PROVIDER = "zar://builtin/braun_lights_out"
        const val BUILTIN_BRAUN_LIGHTS_OUT_ID = -10001
        const val BUILTIN_BRAUN_ORRERY_PROVIDER = "zar://builtin/braun_orrery"
        const val BUILTIN_BRAUN_ORRERY_ID = -11001
        const val BUILTIN_BRAUN_LEVEL_PROVIDER = "zar://builtin/braun_level"
        const val BUILTIN_BRAUN_LEVEL_ID = -12001
        const val BUILTIN_BRAUN_ROTOR_PROVIDER = "zar://builtin/braun_rotor"
        const val BUILTIN_BRAUN_ROTOR_ID = -13001
        const val BUILTIN_BRAUN_COCKPIT_PROVIDER = "zar://builtin/braun_cockpit"
        const val BUILTIN_BRAUN_COCKPIT_ID = -14001
        const val BUILTIN_BRAUN_SWITCHES_PROVIDER = "zar://builtin/braun_switches"
        const val BUILTIN_BRAUN_SWITCHES_ID = -15001

        fun createBuiltInClock(orderIndex: Int): HomeWidgetEntry = HomeWidgetEntry(
            appWidgetId = BUILTIN_CLOCK_WIDGET_ID - orderIndex,
            providerFlatName = BUILTIN_CLOCK_PROVIDER,
            label = "Zar Saat & Pil",
            heightDp = 128,
            fullWidth = true,
            orderIndex = orderIndex,
            frameStyle = WidgetFrameStyle.NONE,
            clockConfig = ClockWidgetConfig(),
            widthFraction = MAX_WIDTH_FRACTION
        )

        fun createBuiltInToggles(orderIndex: Int): HomeWidgetEntry = HomeWidgetEntry(
            appWidgetId = BUILTIN_TOGGLES_WIDGET_ID - orderIndex,
            providerFlatName = BUILTIN_TOGGLES_PROVIDER,
            label = "Zar Hızlı Anahtarlar",
            heightDp = 82,
            fullWidth = true,
            orderIndex = orderIndex,
            frameStyle = WidgetFrameStyle.NONE,
            clockConfig = ClockWidgetConfig(),
            widthFraction = MAX_WIDTH_FRACTION
        )

        fun createBuiltInWellbeing(orderIndex: Int): HomeWidgetEntry = HomeWidgetEntry(
            appWidgetId = BUILTIN_WELLBEING_WIDGET_ID - orderIndex,
            providerFlatName = BUILTIN_WELLBEING_PROVIDER,
            label = "Time Killed",
            heightDp = 168,
            fullWidth = true,
            orderIndex = orderIndex,
            frameStyle = WidgetFrameStyle.CARD,
            clockConfig = ClockWidgetConfig(),
            widthFraction = MAX_WIDTH_FRACTION
        )

        fun createBuiltInBraunFidgetMini(orderIndex: Int): HomeWidgetEntry = HomeWidgetEntry(
            appWidgetId = BUILTIN_BRAUN_FIDGET_MINI_ID - orderIndex,
            providerFlatName = BUILTIN_BRAUN_FIDGET_MINI_PROVIDER,
            label = "Braun Mini Fidget",
            heightDp = 114,
            fullWidth = true,
            orderIndex = orderIndex,
            frameStyle = WidgetFrameStyle.NONE,
            clockConfig = ClockWidgetConfig(),
            widthFraction = MAX_WIDTH_FRACTION
        )

        fun createBuiltInBraunDice(orderIndex: Int): HomeWidgetEntry = HomeWidgetEntry(
            appWidgetId = BUILTIN_BRAUN_DICE_ID - orderIndex,
            providerFlatName = BUILTIN_BRAUN_DICE_PROVIDER,
            label = "Braun Zar & Karar",
            heightDp = 118,
            fullWidth = true,
            orderIndex = orderIndex,
            frameStyle = WidgetFrameStyle.NONE,
            clockConfig = ClockWidgetConfig(),
            widthFraction = MAX_WIDTH_FRACTION
        )

        fun createBuiltInBraunTimer(orderIndex: Int): HomeWidgetEntry = HomeWidgetEntry(
            appWidgetId = BUILTIN_BRAUN_TIMER_ID - orderIndex,
            providerFlatName = BUILTIN_BRAUN_TIMER_PROVIDER,
            label = "Braun AB1 Pomodoro & Nefes",
            heightDp = 148,
            fullWidth = true,
            orderIndex = orderIndex,
            frameStyle = WidgetFrameStyle.NONE,
            clockConfig = ClockWidgetConfig(),
            widthFraction = MAX_WIDTH_FRACTION
        )

        fun createBuiltInBraunSynthPop(orderIndex: Int): HomeWidgetEntry = HomeWidgetEntry(
            appWidgetId = BUILTIN_BRAUN_SYNTH_POP_ID - orderIndex,
            providerFlatName = BUILTIN_BRAUN_SYNTH_POP_PROVIDER,
            label = "Braun Synth & Pop-It",
            heightDp = 144,
            fullWidth = true,
            orderIndex = orderIndex,
            frameStyle = WidgetFrameStyle.NONE,
            clockConfig = ClockWidgetConfig(),
            widthFraction = MAX_WIDTH_FRACTION
        )

        fun createBuiltInBraunSequencer(orderIndex: Int): HomeWidgetEntry = HomeWidgetEntry(
            appWidgetId = BUILTIN_BRAUN_SEQUENCER_ID - orderIndex,
            providerFlatName = BUILTIN_BRAUN_SEQUENCER_PROVIDER,
            label = "Braun 4×4 Ritim Sequencer",
            heightDp = 166,
            fullWidth = true,
            orderIndex = orderIndex,
            frameStyle = WidgetFrameStyle.NONE,
            clockConfig = ClockWidgetConfig(),
            widthFraction = MAX_WIDTH_FRACTION
        )

        fun createBuiltInBraunAbacus(orderIndex: Int): HomeWidgetEntry = HomeWidgetEntry(
            appWidgetId = BUILTIN_BRAUN_ABACUS_ID - orderIndex,
            providerFlatName = BUILTIN_BRAUN_ABACUS_PROVIDER,
            label = "Braun Abaküs & Sıralama",
            heightDp = 152,
            fullWidth = true,
            orderIndex = orderIndex,
            frameStyle = WidgetFrameStyle.NONE,
            clockConfig = ClockWidgetConfig(),
            widthFraction = MAX_WIDTH_FRACTION
        )

        fun createBuiltInBraunLightsOut(orderIndex: Int): HomeWidgetEntry = HomeWidgetEntry(
            appWidgetId = BUILTIN_BRAUN_LIGHTS_OUT_ID - orderIndex,
            providerFlatName = BUILTIN_BRAUN_LIGHTS_OUT_PROVIDER,
            label = "Braun 4×4 Işık Mantığı",
            heightDp = 172,
            fullWidth = true,
            orderIndex = orderIndex,
            frameStyle = WidgetFrameStyle.NONE,
            clockConfig = ClockWidgetConfig(),
            widthFraction = MAX_WIDTH_FRACTION
        )

        fun createBuiltInBraunOrrery(orderIndex: Int): HomeWidgetEntry = HomeWidgetEntry(
            appWidgetId = BUILTIN_BRAUN_ORRERY_ID - orderIndex,
            providerFlatName = BUILTIN_BRAUN_ORRERY_PROVIDER,
            label = "Braun Harmonik Yörünge",
            heightDp = 156,
            fullWidth = true,
            orderIndex = orderIndex,
            frameStyle = WidgetFrameStyle.NONE,
            clockConfig = ClockWidgetConfig(),
            widthFraction = MAX_WIDTH_FRACTION
        )

        fun createBuiltInBraunLevel(orderIndex: Int): HomeWidgetEntry = HomeWidgetEntry(
            appWidgetId = BUILTIN_BRAUN_LEVEL_ID - orderIndex,
            providerFlatName = BUILTIN_BRAUN_LEVEL_PROVIDER,
            label = "Braun Su Terazisi",
            heightDp = 148,
            fullWidth = true,
            orderIndex = orderIndex,
            frameStyle = WidgetFrameStyle.NONE,
            clockConfig = ClockWidgetConfig(),
            widthFraction = MAX_WIDTH_FRACTION
        )

        fun createBuiltInBraunRotor(orderIndex: Int): HomeWidgetEntry = HomeWidgetEntry(
            appWidgetId = BUILTIN_BRAUN_ROTOR_ID - orderIndex,
            providerFlatName = BUILTIN_BRAUN_ROTOR_PROVIDER,
            label = "Braun Otomatik Rotor",
            heightDp = 152,
            fullWidth = true,
            orderIndex = orderIndex,
            frameStyle = WidgetFrameStyle.NONE,
            clockConfig = ClockWidgetConfig(),
            widthFraction = MAX_WIDTH_FRACTION
        )

        fun createBuiltInBraunCockpit(orderIndex: Int): HomeWidgetEntry = HomeWidgetEntry(
            appWidgetId = BUILTIN_BRAUN_COCKPIT_ID - orderIndex,
            providerFlatName = BUILTIN_BRAUN_COCKPIT_PROVIDER,
            label = "Braun Kokpit Şalteri",
            heightDp = 148,
            fullWidth = true,
            orderIndex = orderIndex,
            frameStyle = WidgetFrameStyle.NONE,
            clockConfig = ClockWidgetConfig(),
            widthFraction = MAX_WIDTH_FRACTION
        )

        fun createBuiltInBraunSwitches(orderIndex: Int): HomeWidgetEntry = HomeWidgetEntry(
            appWidgetId = BUILTIN_BRAUN_SWITCHES_ID - orderIndex,
            providerFlatName = BUILTIN_BRAUN_SWITCHES_PROVIDER,
            label = "Braun Mekanik Klavye",
            heightDp = 136,
            fullWidth = true,
            orderIndex = orderIndex,
            frameStyle = WidgetFrameStyle.NONE,
            clockConfig = ClockWidgetConfig(),
            widthFraction = MAX_WIDTH_FRACTION
        )

        fun encodeList(items: List<HomeWidgetEntry>): String {
            return items.sortedBy { it.orderIndex }.joinToString("\n") { entry ->
                val safeLabel = entry.label.replace("\n", " ").replace("|", " ").trim()
                val safeProvider = entry.providerFlatName.replace("\n", "").replace("|", "").trim()
                val safeW = String.format(Locale.US, "%.3f", entry.clampedWidthFraction)
                "${entry.appWidgetId}|$safeProvider|$safeLabel|${entry.heightDp}|${entry.fullWidth}|${entry.orderIndex}|${entry.frameStyle.name}|${entry.clockConfig.encode()}|$safeW"
            }
        }

        fun decodeList(raw: String?): List<HomeWidgetEntry> {
            if (raw.isNullOrBlank()) return emptyList()
            return raw.lineSequence().mapIndexedNotNull { idx, line ->
                val parts = line.split("|")
                if (parts.size < 4) return@mapIndexedNotNull null
                val id = parts[0].trim().toIntOrNull() ?: return@mapIndexedNotNull null
                val provider = parts[1].trim()
                val label = parts[2].trim().ifBlank { "Widget" }
                val height = parts[3].trim().toIntOrNull()?.coerceIn(MIN_HEIGHT_DP, MAX_HEIGHT_DP) ?: 160
                val fullWidth = parts.getOrNull(4)?.trim()?.toBooleanStrictOrNull() ?: true
                val order = parts.getOrNull(5)?.trim()?.toIntOrNull() ?: idx
                val frameStyle = runCatching {
                    WidgetFrameStyle.valueOf(parts.getOrNull(6)?.trim().orEmpty())
                }.getOrDefault(WidgetFrameStyle.NONE)
                val clockConfig = ClockWidgetConfig.decode(parts.getOrNull(7))
                val widthFraction = parts.getOrNull(8)?.trim()?.toFloatOrNull()
                    ?.coerceIn(MIN_WIDTH_FRACTION, MAX_WIDTH_FRACTION)
                    ?: if (fullWidth) MAX_WIDTH_FRACTION else 0.56f
                HomeWidgetEntry(
                    appWidgetId = id,
                    providerFlatName = provider,
                    label = label,
                    heightDp = height,
                    fullWidth = widthFraction >= 0.92f,
                    orderIndex = order,
                    frameStyle = frameStyle,
                    clockConfig = clockConfig,
                    widthFraction = widthFraction
                )
            }.sortedBy { it.orderIndex }.toList()
        }
    }
}

@Immutable
data class AvailableWidgetInfo(
    val providerFlatName: String,
    val packageName: String,
    val appLabel: String,
    val widgetLabel: String,
    val defaultHeightDp: Int,
    val isResizable: Boolean,
    val isBuiltIn: Boolean = false
)

sealed class WidgetBindOutcome {
    data class BoundReady(val entry: HomeWidgetEntry) : WidgetBindOutcome()
    data class NeedsBindPermission(
        val appWidgetId: Int,
        val provider: ComponentName,
        val label: String,
        val defaultHeightDp: Int,
        val bindIntent: Intent
    ) : WidgetBindOutcome()
    data class NeedsConfigure(
        val appWidgetId: Int,
        val provider: ComponentName,
        val label: String,
        val defaultHeightDp: Int
    ) : WidgetBindOutcome()
    data class Failed(val reason: String) : WidgetBindOutcome()
}

/**
 * Custom AppWidgetHostView that cleanly detects a stationary long-press on any Android widget
 * to open resize/edit mode while leaving normal taps and internal widget scrolling untouched.
 */
class ZarAppWidgetHostView(context: Context) : AppWidgetHostView(context) {
    var onLongPressListener: (() -> Unit)? = null
    var suppressChildClicks: Boolean = false

    private val touchSlop: Float = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val longPressTimeoutMs: Long = ViewConfiguration.getLongPressTimeout().toLong().coerceIn(320L, 550L)

    private var downX: Float = 0f
    private var downY: Float = 0f
    private var hasTriggeredLongPress: Boolean = false
    private var pendingLongPress: Runnable? = null

    private fun cancelPendingLongPress() {
        pendingLongPress?.let { removeCallbacks(it) }
        pendingLongPress = null
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (suppressChildClicks) {
            return true
        }
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                hasTriggeredLongPress = false
                downX = ev.x
                downY = ev.y
                cancelPendingLongPress()
                val listener = onLongPressListener
                if (listener != null) {
                    val runnable = Runnable {
                        hasTriggeredLongPress = true
                        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        // Cancel any in-flight pressed state on child widget views so their click won't fire
                        val now = SystemClock.uptimeMillis()
                        val cancelEvent = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, 0f, 0f, 0)
                        super.dispatchTouchEvent(cancelEvent)
                        cancelEvent.recycle()
                        listener.invoke()
                    }
                    pendingLongPress = runnable
                    postDelayed(runnable, longPressTimeoutMs)
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (hypot((ev.x - downX).toDouble(), (ev.y - downY).toDouble()) > touchSlop) {
                    cancelPendingLongPress()
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                cancelPendingLongPress()
            }
        }
        return hasTriggeredLongPress
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
            cancelPendingLongPress()
            hasTriggeredLongPress = false
        }
        return suppressChildClicks || hasTriggeredLongPress || super.onTouchEvent(event)
    }

    override fun onDetachedFromWindow() {
        cancelPendingLongPress()
        super.onDetachedFromWindow()
    }
}

private class ZarAppWidgetHost(context: Context, hostId: Int) : AppWidgetHost(context, hostId) {
    override fun onCreateView(
        context: Context,
        appWidgetId: Int,
        appWidget: AppWidgetProviderInfo?
    ): AppWidgetHostView {
        return ZarAppWidgetHostView(context)
    }
}

/**
 * Manages Android's AppWidgetHost lifecycle, built-in optional Zar widgets (Clock),
 * widget discovery, binding permission handoff, dynamic resizing, and AppWidgetHostView creation.
 */
class HomeWidgetController(private val context: Context) {

    companion object {
        const val APPWIDGET_HOST_ID = 0x5A4152 // "ZAR"
    }

    val appWidgetManager: AppWidgetManager? = runCatching { AppWidgetManager.getInstance(context) }.getOrNull()
    val appWidgetHost: AppWidgetHost = ZarAppWidgetHost(context.applicationContext, APPWIDGET_HOST_ID)

    @Volatile
    private var isListening: Boolean = false

    fun startListening() {
        if (!isListening) {
            runCatching {
                appWidgetHost.startListening()
                isListening = true
            }
        }
    }

    fun stopListening() {
        if (isListening) {
            runCatching {
                appWidgetHost.stopListening()
                isListening = false
            }
        }
    }

    fun listAvailableWidgets(): List<AvailableWidgetInfo> {
        val builtIn = listOf(
            AvailableWidgetInfo(
                providerFlatName = HomeWidgetEntry.BUILTIN_CLOCK_PROVIDER,
                packageName = context.packageName,
                appLabel = "Zar (Yerleşik)",
                widgetLabel = "Saat, Tarih & Pil (Ayarlanabilir)",
                defaultHeightDp = 128,
                isResizable = true,
                isBuiltIn = true
            ),
            AvailableWidgetInfo(
                providerFlatName = HomeWidgetEntry.BUILTIN_TOGGLES_PROVIDER,
                packageName = context.packageName,
                appLabel = "Zar (Yerleşik)",
                widgetLabel = "Hızlı Anahtarlar (Fener, Sessiz, DND, Kilit)",
                defaultHeightDp = 82,
                isResizable = true,
                isBuiltIn = true
            ),
            AvailableWidgetInfo(
                providerFlatName = HomeWidgetEntry.BUILTIN_WELLBEING_PROVIDER,
                packageName = context.packageName,
                appLabel = "Zar (Yerleşik)",
                widgetLabel = "Time Killed Heatmap (Gün / Hafta / Ay / İst)",
                defaultHeightDp = 168,
                isResizable = true,
                isBuiltIn = true
            ),
            AvailableWidgetInfo(
                providerFlatName = HomeWidgetEntry.BUILTIN_BRAUN_FIDGET_MINI_PROVIDER,
                packageName = context.packageName,
                appLabel = "Zar · Braun Fun",
                widgetLabel = "Braun Mini Fidget (Volan, 3 Şalter & 3B M-01)",
                defaultHeightDp = 114,
                isResizable = true,
                isBuiltIn = true
            ),
            AvailableWidgetInfo(
                providerFlatName = HomeWidgetEntry.BUILTIN_BRAUN_DICE_PROVIDER,
                packageName = context.packageName,
                appLabel = "Zar · Braun Fun",
                widgetLabel = "Braun Çift Zar & Karar Çarkı (Evet / Hayır)",
                defaultHeightDp = 118,
                isResizable = true,
                isBuiltIn = true
            ),
            AvailableWidgetInfo(
                providerFlatName = HomeWidgetEntry.BUILTIN_BRAUN_TIMER_PROVIDER,
                packageName = context.packageName,
                appLabel = "Zar · Braun Fun",
                widgetLabel = "Braun AB1 Pomodoro & 4-4-4-4 Nefes Sayacı",
                defaultHeightDp = 148,
                isResizable = true,
                isBuiltIn = true
            ),
            AvailableWidgetInfo(
                providerFlatName = HomeWidgetEntry.BUILTIN_BRAUN_SYNTH_POP_PROVIDER,
                packageName = context.packageName,
                appLabel = "Zar · Braun Fun",
                widgetLabel = "Braun Mini Synth (7 Nota) & Sonsuz Pop-It",
                defaultHeightDp = 144,
                isResizable = true,
                isBuiltIn = true
            ),
            AvailableWidgetInfo(
                providerFlatName = HomeWidgetEntry.BUILTIN_BRAUN_SEQUENCER_PROVIDER,
                packageName = context.packageName,
                appLabel = "Zar · Braun Hiper",
                widgetLabel = "Braun 4×4 Ritim Sequencer (Canlı Döngü)",
                defaultHeightDp = 166,
                isResizable = true,
                isBuiltIn = true
            ),
            AvailableWidgetInfo(
                providerFlatName = HomeWidgetEntry.BUILTIN_BRAUN_ABACUS_PROVIDER,
                packageName = context.packageName,
                appLabel = "Zar · Braun Hiper",
                widgetLabel = "Braun Abaküs & Simetri Boncukları (20 Boncuk)",
                defaultHeightDp = 152,
                isResizable = true,
                isBuiltIn = true
            ),
            AvailableWidgetInfo(
                providerFlatName = HomeWidgetEntry.BUILTIN_BRAUN_LIGHTS_OUT_PROVIDER,
                packageName = context.packageName,
                appLabel = "Zar · Braun Zeka",
                widgetLabel = "Braun 4×4 Işıklar Sönsün (İpuçlu Mantık)",
                defaultHeightDp = 172,
                isResizable = true,
                isBuiltIn = true
            ),
            AvailableWidgetInfo(
                providerFlatName = HomeWidgetEntry.BUILTIN_BRAUN_ORRERY_PROVIDER,
                packageName = context.packageName,
                appLabel = "Zar · Braun Zeka",
                widgetLabel = "Braun Harmonik Yörünge & Gezegen Akoru",
                defaultHeightDp = 156,
                isResizable = true,
                isBuiltIn = true
            ),
            AvailableWidgetInfo(
                providerFlatName = HomeWidgetEntry.BUILTIN_BRAUN_LEVEL_PROVIDER,
                packageName = context.packageName,
                appLabel = "Zar · Braun Sensör",
                widgetLabel = "Braun Su Terazisi (Canlı İvmeölçer & Sıfırlama)",
                defaultHeightDp = 148,
                isResizable = true,
                isBuiltIn = true
            ),
            AvailableWidgetInfo(
                providerFlatName = HomeWidgetEntry.BUILTIN_BRAUN_ROTOR_PROVIDER,
                packageName = context.packageName,
                appLabel = "Zar · Braun Sensör",
                widgetLabel = "Braun Otomatik Rotor (Jiroskop Bilek Kurmalı)",
                defaultHeightDp = 152,
                isResizable = true,
                isBuiltIn = true
            ),
            AvailableWidgetInfo(
                providerFlatName = HomeWidgetEntry.BUILTIN_BRAUN_COCKPIT_PROVIDER,
                packageName = context.packageName,
                appLabel = "Zar · Braun Mekanik",
                widgetLabel = "Braun Kokpit Şalteri (3 Koruyuculu Füze Anahtarı)",
                defaultHeightDp = 148,
                isResizable = true,
                isBuiltIn = true
            ),
            AvailableWidgetInfo(
                providerFlatName = HomeWidgetEntry.BUILTIN_BRAUN_SWITCHES_PROVIDER,
                packageName = context.packageName,
                appLabel = "Zar · Braun Mekanik",
                widgetLabel = "Braun Mekanik Klavye (4 Tip Switch & Sarmal Yay)",
                defaultHeightDp = 136,
                isResizable = true,
                isBuiltIn = true
            )
        )
        val manager = appWidgetManager ?: return builtIn
        val pm = context.packageManager
        val providers = runCatching { manager.installedProviders }.getOrDefault(emptyList())
        val systemWidgets = providers.mapNotNull { info ->
            val provider = info.provider ?: return@mapNotNull null
            val appLabel = runCatching {
                val appInfo = pm.getApplicationInfo(provider.packageName, 0)
                pm.getApplicationLabel(appInfo).toString()
            }.getOrDefault(provider.packageName)
            val widgetLabel = runCatching {
                info.loadLabel(pm)?.takeIf { it.isNotBlank() }
            }.getOrNull() ?: appLabel
            val heightDp = info.minHeight.coerceIn(HomeWidgetEntry.MIN_HEIGHT_DP, 320)
            AvailableWidgetInfo(
                providerFlatName = provider.flattenToString(),
                packageName = provider.packageName,
                appLabel = appLabel,
                widgetLabel = widgetLabel,
                defaultHeightDp = heightDp,
                isResizable = info.resizeMode != AppWidgetProviderInfo.RESIZE_NONE
            )
        }.sortedWith(compareBy<AvailableWidgetInfo> { it.appLabel.lowercase() }.thenBy { it.widgetLabel.lowercase() })

        return builtIn + systemWidgets
    }

    fun allocateAndTryBind(
        providerFlatName: String,
        label: String,
        defaultHeightDp: Int,
        nextOrderIndex: Int
    ): WidgetBindOutcome {
        if (providerFlatName == HomeWidgetEntry.BUILTIN_CLOCK_PROVIDER) {
            return WidgetBindOutcome.BoundReady(HomeWidgetEntry.createBuiltInClock(nextOrderIndex))
        }
        if (providerFlatName == HomeWidgetEntry.BUILTIN_TOGGLES_PROVIDER) {
            return WidgetBindOutcome.BoundReady(HomeWidgetEntry.createBuiltInToggles(nextOrderIndex))
        }
        if (providerFlatName == HomeWidgetEntry.BUILTIN_WELLBEING_PROVIDER) {
            return WidgetBindOutcome.BoundReady(HomeWidgetEntry.createBuiltInWellbeing(nextOrderIndex))
        }
        if (providerFlatName == HomeWidgetEntry.BUILTIN_BRAUN_FIDGET_MINI_PROVIDER) {
            return WidgetBindOutcome.BoundReady(HomeWidgetEntry.createBuiltInBraunFidgetMini(nextOrderIndex))
        }
        if (providerFlatName == HomeWidgetEntry.BUILTIN_BRAUN_DICE_PROVIDER) {
            return WidgetBindOutcome.BoundReady(HomeWidgetEntry.createBuiltInBraunDice(nextOrderIndex))
        }
        if (providerFlatName == HomeWidgetEntry.BUILTIN_BRAUN_TIMER_PROVIDER) {
            return WidgetBindOutcome.BoundReady(HomeWidgetEntry.createBuiltInBraunTimer(nextOrderIndex))
        }
        if (providerFlatName == HomeWidgetEntry.BUILTIN_BRAUN_SYNTH_POP_PROVIDER) {
            return WidgetBindOutcome.BoundReady(HomeWidgetEntry.createBuiltInBraunSynthPop(nextOrderIndex))
        }
        if (providerFlatName == HomeWidgetEntry.BUILTIN_BRAUN_SEQUENCER_PROVIDER) {
            return WidgetBindOutcome.BoundReady(HomeWidgetEntry.createBuiltInBraunSequencer(nextOrderIndex))
        }
        if (providerFlatName == HomeWidgetEntry.BUILTIN_BRAUN_ABACUS_PROVIDER) {
            return WidgetBindOutcome.BoundReady(HomeWidgetEntry.createBuiltInBraunAbacus(nextOrderIndex))
        }
        if (providerFlatName == HomeWidgetEntry.BUILTIN_BRAUN_LIGHTS_OUT_PROVIDER) {
            return WidgetBindOutcome.BoundReady(HomeWidgetEntry.createBuiltInBraunLightsOut(nextOrderIndex))
        }
        if (providerFlatName == HomeWidgetEntry.BUILTIN_BRAUN_ORRERY_PROVIDER) {
            return WidgetBindOutcome.BoundReady(HomeWidgetEntry.createBuiltInBraunOrrery(nextOrderIndex))
        }
        if (providerFlatName == HomeWidgetEntry.BUILTIN_BRAUN_LEVEL_PROVIDER) {
            return WidgetBindOutcome.BoundReady(HomeWidgetEntry.createBuiltInBraunLevel(nextOrderIndex))
        }
        if (providerFlatName == HomeWidgetEntry.BUILTIN_BRAUN_ROTOR_PROVIDER) {
            return WidgetBindOutcome.BoundReady(HomeWidgetEntry.createBuiltInBraunRotor(nextOrderIndex))
        }
        if (providerFlatName == HomeWidgetEntry.BUILTIN_BRAUN_COCKPIT_PROVIDER) {
            return WidgetBindOutcome.BoundReady(HomeWidgetEntry.createBuiltInBraunCockpit(nextOrderIndex))
        }
        if (providerFlatName == HomeWidgetEntry.BUILTIN_BRAUN_SWITCHES_PROVIDER) {
            return WidgetBindOutcome.BoundReady(HomeWidgetEntry.createBuiltInBraunSwitches(nextOrderIndex))
        }

        val manager = appWidgetManager ?: return WidgetBindOutcome.Failed("Widget yöneticisi kullanılamıyor")
        val provider = ComponentName.unflattenFromString(providerFlatName)
            ?: return WidgetBindOutcome.Failed("Geçersiz widget sağlayıcısı")

        val appWidgetId = runCatching { appWidgetHost.allocateAppWidgetId() }.getOrElse {
            return WidgetBindOutcome.Failed("Widget kimliği ayrılmadı")
        }

        val bound = runCatching { manager.bindAppWidgetIdIfAllowed(appWidgetId, provider) }.getOrDefault(false)
        if (!bound) {
            val bindIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider)
            }
            return WidgetBindOutcome.NeedsBindPermission(
                appWidgetId = appWidgetId,
                provider = provider,
                label = label,
                defaultHeightDp = defaultHeightDp,
                bindIntent = bindIntent
            )
        }

        val info = runCatching { manager.getAppWidgetInfo(appWidgetId) }.getOrNull()
        if (info?.configure != null) {
            return WidgetBindOutcome.NeedsConfigure(
                appWidgetId = appWidgetId,
                provider = provider,
                label = label,
                defaultHeightDp = defaultHeightDp
            )
        }

        return WidgetBindOutcome.BoundReady(
            HomeWidgetEntry(
                appWidgetId = appWidgetId,
                providerFlatName = providerFlatName,
                label = label,
                heightDp = defaultHeightDp.coerceIn(HomeWidgetEntry.MIN_HEIGHT_DP, HomeWidgetEntry.MAX_HEIGHT_DP),
                fullWidth = true,
                orderIndex = nextOrderIndex,
                frameStyle = WidgetFrameStyle.NONE,
                widthFraction = HomeWidgetEntry.MAX_WIDTH_FRACTION
            )
        )
    }

    fun getProviderInfo(appWidgetId: Int): AppWidgetProviderInfo? =
        if (appWidgetId < 0) null else runCatching { appWidgetManager?.getAppWidgetInfo(appWidgetId) }.getOrNull()

    fun createHostView(
        activityContext: Context,
        entry: HomeWidgetEntry,
        onLongPress: (() -> Unit)? = null
    ): AppWidgetHostView? {
        if (entry.isBuiltIn) return null
        val info = getProviderInfo(entry.appWidgetId) ?: return null
        return runCatching {
            appWidgetHost.createView(activityContext, entry.appWidgetId, info).apply {
                setAppWidget(entry.appWidgetId, info)
                setPadding(0, 0, 0, 0)
                if (this is ZarAppWidgetHostView) {
                    onLongPressListener = onLongPress
                }
            }
        }.getOrNull()
    }

    fun updateWidgetSize(view: AppWidgetHostView, widthDp: Int, heightDp: Int) {
        val safeW = widthDp.coerceAtLeast(100)
        val safeH = heightDp.coerceIn(HomeWidgetEntry.MIN_HEIGHT_DP, HomeWidgetEntry.MAX_HEIGHT_DP)
        runCatching {
            view.setPadding(0, 0, 0, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                view.updateAppWidgetSize(
                    Bundle(),
                    listOf(SizeF(safeW.toFloat(), safeH.toFloat()))
                )
            } else {
                @Suppress("DEPRECATION")
                view.updateAppWidgetSize(null, safeW, safeH, safeW, safeH)
            }
        }
    }

    fun deleteWidgetId(appWidgetId: Int) {
        if (appWidgetId > 0) {
            runCatching { appWidgetHost.deleteAppWidgetId(appWidgetId) }
        }
    }
}

