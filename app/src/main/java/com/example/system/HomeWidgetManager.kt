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

@Immutable
data class HomeWidgetEntry(
    val appWidgetId: Int,
    val providerFlatName: String,
    val label: String,
    val heightDp: Int = 160,
    val fullWidth: Boolean = true,
    val orderIndex: Int = 0
) {
    companion object {
        const val MIN_HEIGHT_DP = 84
        const val MAX_HEIGHT_DP = 440

        fun encodeList(items: List<HomeWidgetEntry>): String {
            return items.sortedBy { it.orderIndex }.joinToString("\n") { entry ->
                val safeLabel = entry.label.replace("\n", " ").replace("|", " ").trim()
                val safeProvider = entry.providerFlatName.replace("\n", "").replace("|", "").trim()
                "${entry.appWidgetId}|$safeProvider|$safeLabel|${entry.heightDp}|${entry.fullWidth}|${entry.orderIndex}"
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
                HomeWidgetEntry(
                    appWidgetId = id,
                    providerFlatName = provider,
                    label = label,
                    heightDp = height,
                    fullWidth = fullWidth,
                    orderIndex = order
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
    val isResizable: Boolean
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
 * Manages Android's AppWidgetHost lifecycle, widget discovery, binding permission handoff,
 * dynamic resizing, and AppWidgetHostView creation for Zar's home screen.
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
        val manager = appWidgetManager ?: return emptyList()
        val pm = context.packageManager
        val providers = runCatching { manager.installedProviders }.getOrDefault(emptyList())
        return providers.mapNotNull { info ->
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
    }

    fun allocateAndTryBind(
        providerFlatName: String,
        label: String,
        defaultHeightDp: Int,
        nextOrderIndex: Int
    ): WidgetBindOutcome {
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
                orderIndex = nextOrderIndex
            )
        )
    }

    fun getProviderInfo(appWidgetId: Int): AppWidgetProviderInfo? =
        runCatching { appWidgetManager?.getAppWidgetInfo(appWidgetId) }.getOrNull()

    fun createHostView(activityContext: Context, entry: HomeWidgetEntry): AppWidgetHostView? {
        val info = getProviderInfo(entry.appWidgetId) ?: return null
        return runCatching {
            appWidgetHost.createView(activityContext, entry.appWidgetId, info).apply {
                setAppWidget(entry.appWidgetId, info)
            }
        }.getOrNull()
    }

    fun updateWidgetSize(view: AppWidgetHostView, widthDp: Int, heightDp: Int) {
        val safeW = widthDp.coerceAtLeast(100)
        val safeH = heightDp.coerceIn(HomeWidgetEntry.MIN_HEIGHT_DP, HomeWidgetEntry.MAX_HEIGHT_DP)
        runCatching {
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
        runCatching { appWidgetHost.deleteAppWidgetId(appWidgetId) }
    }
}
