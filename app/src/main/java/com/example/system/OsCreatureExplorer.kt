package com.example.system

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import androidx.compose.runtime.Immutable
import com.example.grammar.CommutativeIntent
import com.example.grammar.ConnectivityFacet
import com.example.grammar.IntentActionFacet
import com.example.grammar.SortFacet
import com.example.grammar.ZarTokenizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

enum class OsCreatureKind(val label: String) {
    INTENT("Intent"),
    SETTING("Sistem Ayarı"),
    APP_PACKAGE("Uygulama Paketi"),
    CONTACT("Kişi")
}

/**
 * Unified searchable, filterable, sortable, and previewable OS entity ("OS creature")
 * built strictly with Google Play Creator Program-compliant Android APIs.
 */
@Immutable
data class OsCreatureItem(
    val id: String,
    val kind: OsCreatureKind,
    val title: String,
    val subtitle: String,
    val category: String,
    val commandHint: String,
    val executeCommand: String,
    val androidAction: String? = null,
    val dataUri: String? = null,
    val details: List<Pair<String, String>> = emptyList(),
    val resolvedHandlers: List<String> = emptyList(),
    val primaryActionLabel: String = "Çalıştır",
    val secondaryActionCommand: String? = null,
    val secondaryActionLabel: String? = null,
    val qrPayload: String? = null,
    val toggleId: HardwareToggleId? = null
)

object OsCreatureExplorer {

    // In-memory cache of PackageManager handler lookups keyed by "$action|$dataUri".
    // Never populated during typing — only queried lazily on Dispatchers.IO when previewing an item!
    private val handlerCache = ConcurrentHashMap<String, List<String>>()

    private val staticSettingCatalog: List<Pair<OsCreatureItem, String>> by lazy {
        val directHardware = listOf(
            OsCreatureItem(
                id = "hw:TORCH",
                kind = OsCreatureKind.SETTING,
                title = "El Feneri",
                subtitle = ".fl · Donanım · Anlık Aç/Kapat",
                category = "Donanım",
                commandHint = ".fl",
                executeCommand = ".fl.toggle",
                details = listOf("Komut" to ".fl / .fl.on / .fl.off", "Kontrol" to "Anlık Donanım Anahtarı"),
                primaryActionLabel = "Aç / Kapat",
                toggleId = HardwareToggleId.TORCH
            ),
            OsCreatureItem(
                id = "hw:RINGER_SILENT",
                kind = OsCreatureKind.SETTING,
                title = "Sessiz / Titreşim Modu",
                subtitle = ".s.zil.sessiz · Ses · Anlık Aç/Kapat",
                category = "Ses",
                commandHint = ".s.zil.sessiz",
                executeCommand = ".s.zil.sessiz",
                details = listOf("Komut" to ".s.zil.sessiz / .s.zil.normal", "Kontrol" to "Anlık Donanım Anahtarı"),
                primaryActionLabel = "Değiştir",
                toggleId = HardwareToggleId.RINGER_SILENT
            ),
            OsCreatureItem(
                id = "hw:MEDIA_MUTE",
                kind = OsCreatureKind.SETTING,
                title = "Medya Sesi Sustur",
                subtitle = ".s.medya.0 · Ses · Anlık Aç/Kapat",
                category = "Ses",
                commandHint = ".s.medya.0",
                executeCommand = ".s.medya.0",
                details = listOf("Komut" to ".s.medya.0 / .s.medya.50", "Kontrol" to "Anlık Donanım Anahtarı"),
                primaryActionLabel = "Sustur / Aç",
                toggleId = HardwareToggleId.MEDIA_MUTE
            ),
            OsCreatureItem(
                id = "hw:AUTO_ROTATE",
                kind = OsCreatureKind.SETTING,
                title = "Otomatik Döndürme",
                subtitle = ".b.ekran · Ekran · Sistem Anahtarı",
                category = "Ekran",
                commandHint = ".b.ekran",
                executeCommand = ".b.ekran",
                androidAction = Settings.ACTION_DISPLAY_SETTINGS,
                details = listOf("Komut" to ".b.ekran", "İzin" to "Sistem Ayarlarını Değiştirme (WRITE_SETTINGS)"),
                primaryActionLabel = "Ekran Ayarları",
                toggleId = HardwareToggleId.AUTO_ROTATE
            ),
            OsCreatureItem(
                id = "hw:AUTO_BRIGHTNESS",
                kind = OsCreatureKind.SETTING,
                title = "Otomatik Parlaklık",
                subtitle = ".b.parlaklık · Ekran · Sistem Anahtarı",
                category = "Ekran",
                commandHint = ".b.ekran",
                executeCommand = ".b.ekran",
                androidAction = Settings.ACTION_DISPLAY_SETTINGS,
                details = listOf("Komut" to ".b.ekran", "İzin" to "Sistem Ayarlarını Değiştirme (WRITE_SETTINGS)"),
                primaryActionLabel = "Ekran Ayarları",
                toggleId = HardwareToggleId.AUTO_BRIGHTNESS
            ),
            OsCreatureItem(
                id = "hw:DOUBLE_TAP_LOCK",
                kind = OsCreatureKind.SETTING,
                title = "Çift Dokunuşla Ekran Kilidi",
                subtitle = ".kilit · Güvenlik · Device Admin",
                category = "Güvenlik",
                commandHint = ".kilit",
                executeCommand = ".kilit",
                details = listOf("Komut" to ".kilit / Ana ekrana çift dokun", "Yetki" to "Device Admin (force-lock)"),
                primaryActionLabel = "Ekranı Kilitle",
                toggleId = HardwareToggleId.DOUBLE_TAP_LOCK
            ),
            OsCreatureItem(
                id = "hw:DARK_THEME",
                kind = OsCreatureKind.SETTING,
                title = "Koyu Tema",
                subtitle = ".k.koyu · Görünüm · Anlık Aç/Kapat",
                category = "Görünüm",
                commandHint = ".k.koyu",
                executeCommand = ".k.koyu",
                details = listOf("Komut" to ".k.koyu / .k.açık", "Kontrol" to "Anlık Anahtar"),
                primaryActionLabel = "Tema Değiştir",
                toggleId = HardwareToggleId.DARK_THEME
            )
        ).map { item ->
            item to ZarTokenizer.normalize("${item.title} ${item.subtitle} ${item.category} ${item.commandHint}")
        }

        val connectivitySettings = ConnectivityFacet.entries.map { facet ->
            val (category, actionConst) = settingMetadata(facet)
            val toggleId = when (facet) {
                ConnectivityFacet.WIFI -> HardwareToggleId.WIFI
                ConnectivityFacet.BLUETOOTH -> HardwareToggleId.BLUETOOTH
                ConnectivityFacet.LOCATION -> HardwareToggleId.LOCATION
                ConnectivityFacet.NFC -> HardwareToggleId.NFC
                ConnectivityFacet.AIRPLANE -> HardwareToggleId.AIRPLANE
                ConnectivityFacet.BATTERY_SAVER -> HardwareToggleId.BATTERY_SAVER
                ConnectivityFacet.DND -> HardwareToggleId.DND
                else -> null
            }
            val item = OsCreatureItem(
                id = "setting:${facet.name}",
                kind = OsCreatureKind.SETTING,
                title = facet.label,
                subtitle = "${facet.token} · $category",
                category = category,
                commandHint = ".b${facet.token}",
                executeCommand = ".b${facet.token}",
                androidAction = actionConst,
                details = listOf(
                    "Komut" to ".b${facet.token}",
                    "Kategori" to category,
                    "Android Action" to actionConst
                ),
                primaryActionLabel = "Ayar Ekranını Aç",
                toggleId = toggleId
            )
            val searchHaystack = ZarTokenizer.normalize(
                "${item.title} ${item.subtitle} ${item.category} $actionConst"
            )
            item to searchHaystack
        }

        directHardware + connectivitySettings
    }

    /**
     * Searches, filters, and sorts Android Intent creatures for `.i` commands with ZERO
     * PackageManager IPC on the typing path. Cached handler labels are attached if already
     * resolved; otherwise resolved lazily when the user opens the preview sheet.
     */
    fun queryIntentCreatures(
        context: Context?,
        intent: CommutativeIntent
    ): List<OsCreatureItem> {
        val rawText = intent.freeText.trim()
        val normQuery = ZarTokenizer.normalize(rawText)
        val selectedAction = intent.intentAction

        val catalog = buildIntentCatalog(rawText)
        val liveCustom = buildLiveRawIntentCreature(intent)

        val filtered = catalog.filter { item ->
            val actionMatch = selectedAction == null || selectedAction == IntentActionFacet.RAW ||
                item.id == "intent:${selectedAction.name}"
            val textMatch = normQuery.isBlank() ||
                selectedAction != null ||
                ZarTokenizer.normalize("${item.title} ${item.subtitle} ${item.category} ${item.commandHint} ${item.androidAction.orEmpty()}")
                    .contains(normQuery)
            actionMatch && textMatch
        }

        val sorted = applySort(filtered, intent.sort)
        val combined = if (liveCustom != null) listOf(liveCustom) + sorted else sorted
        return combined.take(24).map { item ->
            val cached = item.androidAction?.let { handlerCache[cacheKey(it, item.dataUri)] }
            if (cached != null) item.copy(resolvedHandlers = cached) else item
        }
    }

    /**
     * Searches, filters, and sorts Android System Settings & OS Panels (including Notification History) for `.b`
     * with zero binder IPC and a pre-indexed static catalog.
     */
    fun querySettingCreatures(
        context: Context?,
        intent: CommutativeIntent
    ): List<OsCreatureItem> {
        val normQuery = ZarTokenizer.normalize(intent.freeText.trim())
        val selectedTarget = intent.connectivityTarget

        val filtered = staticSettingCatalog.mapNotNull { (item, haystack) ->
            val targetMatch = selectedTarget == null || item.id == "setting:${selectedTarget.name}"
            val textMatch = normQuery.isBlank() || haystack.contains(normQuery)
            if (targetMatch && textMatch) {
                val cached = item.androidAction?.let { handlerCache[cacheKey(it, null)] }
                if (cached != null) item.copy(resolvedHandlers = cached) else item
            } else {
                null
            }
        }

        return applySort(filtered, intent.sort)
    }

    /**
     * Lazily resolves on-device Activity handlers for a single previewed OS creature on Dispatchers.IO,
     * caching the result per session so each Android action is queried at most once.
     */
    suspend fun resolveHandlersAsync(
        context: Context,
        action: String,
        dataUri: String?
    ): List<String> {
        val key = cacheKey(action, dataUri)
        handlerCache[key]?.let { return it }
        return withContext(Dispatchers.IO) {
            val resolved = resolveHandlers(context, action, dataUri)
            handlerCache[key] = resolved
            resolved
        }
    }

    private fun cacheKey(action: String, dataUri: String?): String = "$action|${dataUri.orEmpty()}"

    /**
     * Builds a rich preview model for an installed Android App package.
     */
    fun buildAppPreview(app: InstalledApp): OsCreatureItem {
        val dateFmt = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        val installed = if (app.firstInstallTime > 0L) dateFmt.format(Date(app.firstInstallTime)) else "Bilinmiyor"
        val updated = if (app.lastUpdateTime > 0L) dateFmt.format(Date(app.lastUpdateTime)) else "Bilinmiyor"
        val details = buildList {
            add("Paket ID" to app.packageName)
            add("Aktivite" to app.activityName.substringAfterLast('.'))
            if (app.versionName.isNotBlank()) add("Sürüm" to app.versionName)
            add("Kurulum" to installed)
            add("Son Güncelleme" to updated)
            if (app.shortcuts.isNotEmpty()) {
                add("Kısayollar" to app.shortcuts.joinToString(", ") { it.shortLabel })
            }
        }
        return OsCreatureItem(
            id = "app:${app.packageName}",
            kind = OsCreatureKind.APP_PACKAGE,
            title = app.label,
            subtitle = app.packageName,
            category = "Uygulama",
            commandHint = ".u ${app.label}",
            executeCommand = ".i.pkg ${app.packageName}",
            androidAction = Intent.ACTION_MAIN,
            dataUri = "package:${app.packageName}",
            details = details,
            primaryActionLabel = "Uygulamayı Aç",
            secondaryActionCommand = ".i.appinfo ${app.packageName}",
            secondaryActionLabel = "Sistem Bilgisi",
            qrPayload = "https://play.google.com/store/apps/details?id=${app.packageName}"
        )
    }

    /**
     * Builds a rich preview model for an Android Contact entry.
     */
    fun buildContactPreview(contact: ContactEntry): OsCreatureItem {
        val details = buildList {
            contact.phones.forEach { p -> add("Telefon (${p.typeLabel})" to p.number) }
            contact.emails.forEach { e -> add("E-posta" to e) }
            if (contact.isStarred) add("Durum" to "Favori Kişi")
        }
        return OsCreatureItem(
            id = "contact:${contact.id}",
            kind = OsCreatureKind.CONTACT,
            title = contact.displayName,
            subtitle = contact.primaryPhone ?: contact.primaryEmail ?: "Kişi kartı",
            category = if (contact.isStarred) "Favori Kişi" else "Rehber",
            commandHint = ".c ${contact.displayName}",
            executeCommand = ".c.kart ${contact.displayName}",
            androidAction = Intent.ACTION_VIEW,
            details = details,
            primaryActionLabel = "Kişi Kartını Aç",
            secondaryActionCommand = if (contact.primaryPhone != null) ".m ${contact.displayName}" else null,
            secondaryActionLabel = if (contact.primaryPhone != null) "SMS Hazırla" else null,
            qrPayload = contact.toMeCardPayload()
        )
    }

    private fun applySort(items: List<OsCreatureItem>, sort: SortFacet?): List<OsCreatureItem> {
        return when (sort) {
            SortFacet.AZ -> items.sortedBy { ZarTokenizer.normalize(it.title) }
            SortFacet.ZA -> items.sortedByDescending { ZarTokenizer.normalize(it.title) }
            SortFacet.TYPE -> items.sortedWith(
                compareBy<OsCreatureItem> { ZarTokenizer.normalize(it.category) }
                    .thenBy { ZarTokenizer.normalize(it.title) }
            )
            else -> items
        }
    }

    private fun buildLiveRawIntentCreature(
        intent: CommutativeIntent
    ): OsCreatureItem? {
        val text = intent.freeText.trim()
        if (text.isBlank()) return null

        val firstWord = intent.freeWords.firstOrNull().orEmpty()
        val isExplicitRawAction = firstWord.contains('.') && !firstWord.startsWith("http") && intent.intentAction in setOf(null, IntentActionFacet.RAW)
        val isUrlOrUri = firstWord.contains("://") || firstWord.startsWith("geo:") || firstWord.startsWith("tel:") || firstWord.startsWith("mailto:")

        if (!isExplicitRawAction && !isUrlOrUri && intent.intentAction == null) return null

        val actionName = when {
            isExplicitRawAction -> firstWord
            isUrlOrUri -> Intent.ACTION_VIEW
            else -> intentFacetMeta(intent.intentAction!!).second
        }
        val uriPreview = when {
            isUrlOrUri -> firstWord
            intent.intentAction == IntentActionFacet.VIEW -> if (text.contains("://")) text else "https://$text"
            intent.intentAction == IntentActionFacet.MAP -> "geo:0,0?q=$text"
            intent.intentAction == IntentActionFacet.NAVIGATE -> "google.navigation:q=$text"
            intent.intentAction == IntentActionFacet.PLAY_STORE -> "market://search?q=$text&c=apps"
            else -> intent.freeWords.firstOrNull { it.startsWith("uri=", ignoreCase = true) }?.substringAfter('=')
        }
        val cachedHandlers = handlerCache[cacheKey(actionName, uriPreview)].orEmpty()
        val details = buildList {
            add("Action" to actionName)
            if (!uriPreview.isNullOrBlank()) add("Data URI" to uriPreview)
            if (intent.quotedPayloads.isNotEmpty()) add("EXTRA_TEXT" to intent.quotedPayloads.joinToString(" "))
            if (cachedHandlers.isNotEmpty()) add("Karşılayanlar" to cachedHandlers.joinToString(", "))
        }
        return OsCreatureItem(
            id = "intent:live:$actionName:$text",
            kind = OsCreatureKind.INTENT,
            title = if (intent.intentAction != null) "${intent.intentAction.label}: $text" else actionName,
            subtitle = uriPreview ?: "Canlı Android Intent Önizlemesi",
            category = "Canlı Intent",
            commandHint = intent.raw.trim(),
            executeCommand = intent.raw.trim(),
            androidAction = actionName,
            dataUri = uriPreview,
            details = details,
            resolvedHandlers = cachedHandlers,
            primaryActionLabel = "Intent'i Çalıştır"
        )
    }

    private fun buildIntentCatalog(queryArg: String): List<OsCreatureItem> {
        val sampleSuffix = if (queryArg.isNotBlank()) " $queryArg" else ""
        return IntentActionFacet.entries
            .filter { it != IntentActionFacet.RAW }
            .map { facet ->
                val (category, actionConst, sampleUri) = intentFacetMeta(facet)
                val exec = if (sampleSuffix.isNotBlank()) ".i${facet.token}$sampleSuffix" else ".i${facet.token}"
                OsCreatureItem(
                    id = "intent:${facet.name}",
                    kind = OsCreatureKind.INTENT,
                    title = facet.label,
                    subtitle = ".i${facet.token} · $actionConst",
                    category = category,
                    commandHint = ".i${facet.token}",
                    executeCommand = exec,
                    androidAction = actionConst,
                    dataUri = sampleUri,
                    details = listOf(
                        "Komut" to ".i${facet.token}",
                        "Kategori" to category,
                        "Android Action" to actionConst
                    ) + if (sampleUri != null) listOf("URI Şablonu" to sampleUri) else emptyList(),
                    primaryActionLabel = "Intent'i Çalıştır"
                )
            }
    }

    private fun intentFacetMeta(facet: IntentActionFacet): Triple<String, String, String?> = when (facet) {
        IntentActionFacet.VIEW -> Triple("Web & URI", Intent.ACTION_VIEW, "https://...")
        IntentActionFacet.SHARE -> Triple("Paylaşım", Intent.ACTION_SEND, null)
        IntentActionFacet.WEB_SEARCH -> Triple("Web & URI", Intent.ACTION_WEB_SEARCH, null)
        IntentActionFacet.DIAL -> Triple("İletişim", Intent.ACTION_DIAL, "tel:")
        IntentActionFacet.SMS -> Triple("İletişim", Intent.ACTION_SENDTO, "smsto:")
        IntentActionFacet.EMAIL -> Triple("İletişim", Intent.ACTION_SENDTO, "mailto:")
        IntentActionFacet.CAMERA -> Triple("Medya & Kamera", MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA, null)
        IntentActionFacet.VIDEO_CAM -> Triple("Medya & Kamera", MediaStore.INTENT_ACTION_VIDEO_CAMERA, null)
        IntentActionFacet.VOICE -> Triple("Medya & Kamera", MediaStore.Audio.Media.RECORD_SOUND_ACTION, null)
        IntentActionFacet.MAP -> Triple("Konum", Intent.ACTION_VIEW, "geo:0,0?q=")
        IntentActionFacet.NAVIGATE -> Triple("Konum", Intent.ACTION_VIEW, "google.navigation:q=")
        IntentActionFacet.PLAY_STORE -> Triple("Uygulama", Intent.ACTION_VIEW, "market://search?q=")
        IntentActionFacet.MUSIC_SEARCH -> Triple("Medya & Kamera", MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH, null)
        IntentActionFacet.CREATE_NOTE -> Triple("Üretkenlik", "com.google.android.gms.actions.CREATE_NOTE", null)
        IntentActionFacet.SETTINGS -> Triple("Sistem", Settings.ACTION_SETTINGS, null)
        IntentActionFacet.APP_INFO -> Triple("Uygulama", Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:")
        IntentActionFacet.UNINSTALL -> Triple("Uygulama", Intent.ACTION_DELETE, "package:")
        IntentActionFacet.HOME_SETTINGS -> Triple("Sistem", Settings.ACTION_HOME_SETTINGS, null)
        IntentActionFacet.PACKAGE_LAUNCH -> Triple("Uygulama", Intent.ACTION_MAIN, null)
        IntentActionFacet.RAW -> Triple("Sistem", "CUSTOM_INTENT", null)
    }

    private fun settingMetadata(facet: ConnectivityFacet): Pair<String, String> = when (facet) {
        ConnectivityFacet.WIFI -> "Ağ & Bağlantı" to Settings.ACTION_WIFI_SETTINGS
        ConnectivityFacet.INTERNET -> "Ağ & Bağlantı" to "android.settings.panel.action.INTERNET_CONNECTIVITY"
        ConnectivityFacet.BLUETOOTH -> "Ağ & Bağlantı" to Settings.ACTION_BLUETOOTH_SETTINGS
        ConnectivityFacet.AIRPLANE -> "Ağ & Bağlantı" to Settings.ACTION_AIRPLANE_MODE_SETTINGS
        ConnectivityFacet.LOCATION -> "Gizlilik & Konum" to Settings.ACTION_LOCATION_SOURCE_SETTINGS
        ConnectivityFacet.HOTSPOT -> "Ağ & Bağlantı" to Settings.ACTION_WIRELESS_SETTINGS
        ConnectivityFacet.NFC -> "Ağ & Bağlantı" to Settings.ACTION_NFC_SETTINGS
        ConnectivityFacet.VPN -> "Ağ & Bağlantı" to Settings.ACTION_VPN_SETTINGS
        ConnectivityFacet.MOBILE_DATA -> "Ağ & Bağlantı" to Settings.ACTION_DATA_ROAMING_SETTINGS
        ConnectivityFacet.SIM -> "Ağ & Bağlantı" to Settings.ACTION_NETWORK_OPERATOR_SETTINGS
        ConnectivityFacet.DISPLAY -> "Cihaz & Donanım" to Settings.ACTION_DISPLAY_SETTINGS
        ConnectivityFacet.SOUND -> "Bildirim & Ses" to Settings.ACTION_SOUND_SETTINGS
        ConnectivityFacet.BATTERY -> "Cihaz & Donanım" to Intent.ACTION_POWER_USAGE_SUMMARY
        ConnectivityFacet.BATTERY_SAVER -> "Cihaz & Donanım" to Settings.ACTION_BATTERY_SAVER_SETTINGS
        ConnectivityFacet.STORAGE -> "Cihaz & Donanım" to Settings.ACTION_INTERNAL_STORAGE_SETTINGS
        ConnectivityFacet.NOTIFICATIONS -> "Bildirim & Ses" to "android.settings.ALL_APPS_NOTIFICATION_SETTINGS"
        ConnectivityFacet.NOTIFICATION_HISTORY -> "Bildirim & Ses" to "android.settings.NOTIFICATION_HISTORY"
        ConnectivityFacet.DND -> "Bildirim & Ses" to Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS
        ConnectivityFacet.SECURITY -> "Gizlilik & Konum" to Settings.ACTION_SECURITY_SETTINGS
        ConnectivityFacet.PRIVACY -> "Gizlilik & Konum" to Settings.ACTION_PRIVACY_SETTINGS
        ConnectivityFacet.LANGUAGE -> "Sistem" to Settings.ACTION_LOCALE_SETTINGS
        ConnectivityFacet.DATE_TIME -> "Sistem" to Settings.ACTION_DATE_SETTINGS
        ConnectivityFacet.APPS_MANAGE -> "Uygulama" to Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS
        ConnectivityFacet.DEFAULT_APPS -> "Uygulama" to Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS
        ConnectivityFacet.KEYBOARD -> "Sistem" to Settings.ACTION_INPUT_METHOD_SETTINGS
        ConnectivityFacet.DEVELOPER -> "Sistem" to Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS
        ConnectivityFacet.ABOUT_DEVICE -> "Cihaz & Donanım" to Settings.ACTION_DEVICE_INFO_SETTINGS
        ConnectivityFacet.ACCESSIBILITY -> "Sistem" to Settings.ACTION_ACCESSIBILITY_SETTINGS
        ConnectivityFacet.CAST -> "Cihaz & Donanım" to Settings.ACTION_CAST_SETTINGS
        ConnectivityFacet.ACCOUNTS -> "Sistem" to Settings.ACTION_SYNC_SETTINGS
        ConnectivityFacet.PRINT -> "Cihaz & Donanım" to Settings.ACTION_PRINT_SETTINGS
        ConnectivityFacet.GENERAL_SETTINGS -> "Sistem" to Settings.ACTION_SETTINGS
    }

    private fun resolveHandlers(context: Context, action: String, dataUri: String?): List<String> {
        return runCatching {
            val probe = Intent(action).apply {
                if (!dataUri.isNullOrBlank() && !dataUri.endsWith("...")) {
                    val safeUri = when {
                        dataUri.endsWith(":") -> Uri.parse("${dataUri}0")
                        dataUri.endsWith("=") -> Uri.parse("${dataUri}test")
                        else -> Uri.parse(dataUri)
                    }
                    data = safeUri
                }
            }
            val pm = context.packageManager
            val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(probe, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(probe, PackageManager.MATCH_DEFAULT_ONLY)
            }
            list.mapNotNull { it.loadLabel(pm)?.toString()?.trim()?.takeIf { s -> s.isNotBlank() } }
                .distinct()
                .take(4)
        }.getOrDefault(emptyList())
    }
}
