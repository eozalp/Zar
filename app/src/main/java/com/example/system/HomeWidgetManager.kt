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
import android.util.SizeF
import androidx.compose.runtime.Immutable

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
    val clockConfig: ClockWidgetConfig = ClockWidgetConfig()
) {
    val isBuiltInClock: Boolean
        get() = providerFlatName == BUILTIN_CLOCK_PROVIDER

    companion object {
        const val MIN_HEIGHT_DP = 76
        const val MAX_HEIGHT_DP = 440
        const val BUILTIN_CLOCK_PROVIDER = "zar://builtin/clock"
        const val BUILTIN_CLOCK_WIDGET_ID = -1001

        fun createBuiltInClock(orderIndex: Int): HomeWidgetEntry = HomeWidgetEntry(
            appWidgetId = BUILTIN_CLOCK_WIDGET_ID - orderIndex,
            providerFlatName = BUILTIN_CLOCK_PROVIDER,
            label = "Zar Saat & Pil",
            heightDp = 128,
            fullWidth = true,
            orderIndex = orderIndex,
            frameStyle = WidgetFrameStyle.NONE,
            clockConfig = ClockWidgetConfig()
        )

        fun encodeList(items: List<HomeWidgetEntry>): String {
            return items.sortedBy { it.orderIndex }.joinToString("\n") { entry ->
                val safeLabel = entry.label.replace("\n", " ").replace("|", " ").trim()
                val safeProvider = entry.providerFlatName.replace("\n", "").replace("|", "").trim()
                "${entry.appWidgetId}|$safeProvider|$safeLabel|${entry.heightDp}|${entry.fullWidth}|${entry.orderIndex}|${entry.frameStyle.name}|${entry.clockConfig.encode()}"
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
                HomeWidgetEntry(
                    appWidgetId = id,
                    providerFlatName = provider,
                    label = label,
                    heightDp = height,
                    fullWidth = fullWidth,
                    orderIndex = order,
                    frameStyle = frameStyle,
                    clockConfig = clockConfig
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
 * Manages Android's AppWidgetHost lifecycle, built-in optional Zar widgets (Clock),
 * widget discovery, binding permission handoff, dynamic resizing, and AppWidgetHostView creation.
 */
class HomeWidgetController(private val context: Context) {

    companion object {
        const val APPWIDGET_HOST_ID = 0x5A4152 // "ZAR"
    }

    val appWidgetManager: AppWidgetManager? = runCatching { AppWidgetManager.getInstance(context) }.getOrNull()
    val appWidgetHost: AppWidgetHost = AppWidgetHost(context.applicationContext, APPWIDGET_HOST_ID)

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
                info.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() }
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
                frameStyle = WidgetFrameStyle.NONE
            )
        )
    }

    fun getProviderInfo(appWidgetId: Int): AppWidgetProviderInfo? =
        if (appWidgetId < 0) null else runCatching { appWidgetManager?.getAppWidgetInfo(appWidgetId) }.getOrNull()

    fun createHostView(activityContext: Context, entry: HomeWidgetEntry): AppWidgetHostView? {
        if (entry.isBuiltInClock) return null
        val info = getProviderInfo(entry.appWidgetId) ?: return null
        return runCatching {
            appWidgetHost.createView(activityContext, entry.appWidgetId, info).apply {
                setAppWidget(entry.appWidgetId, info)
                // Remove Android's default outer widget margin so frameless/thin mode sits flush
                setPadding(0, 0, 0, 0)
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
