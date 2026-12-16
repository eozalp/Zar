package com.example.system

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings
import android.speech.RecognizerIntent
import com.example.grammar.CommutativeIntent
import com.example.grammar.IntentActionFacet

/**
 * Play-compliant Android Intent launcher for `.i` / `.intent` commands.
 * Supports both semantic shorthands (`.i.share`, `.i.view`, `.i.store`, `.i.music`, `.i.appinfo`, etc.)
 * and power-user raw activity intents (`.i android.settings.WIFI_SETTINGS` or
 * `.i android.intent.action.VIEW uri=https://example.com pkg=... extra:k=v`).
 */
class IntentBridge(
    private val context: Context,
    private val appBridge: AppBridge,
    private val contactsBridge: ContactsBridge,
    private val hardwareBridge: HardwareSystemBridge
) {

    fun executeIntentCommand(
        intent: CommutativeIntent,
        installedApps: List<InstalledApp>,
        onFallbackNote: (String) -> Unit
    ): Result<String> {
        val action = intent.intentAction
        val text = intent.freeText

        return when (action) {
            IntentActionFacet.VIEW -> {
                val rawUri = text.trim()
                if (rawUri.isBlank()) {
                    return Result.failure(IllegalArgumentException("Açılacak URL veya URI yazın (örn. .i.view https://...)"))
                }
                val uri = if (rawUri.contains("://") || rawUri.startsWith("geo:") || rawUri.startsWith("tel:") || rawUri.startsWith("mailto:") || rawUri.startsWith("market:")) {
                    Uri.parse(rawUri)
                } else {
                    Uri.parse("https://$rawUri")
                }
                startSafe(Intent(Intent.ACTION_VIEW, uri), "Açıldı: $rawUri")
            }

            IntentActionFacet.SHARE -> {
                val payload = text.ifBlank { hardwareBridge.readClipboard().orEmpty() }
                if (payload.isBlank()) {
                    return Result.failure(IllegalArgumentException("Paylaşılacak metin yazın veya panoya kopyalayın"))
                }
                if (hardwareBridge.shareText(payload)) Result.success("Paylaşım ekranı açıldı")
                else Result.failure(IllegalStateException("Paylaşım başlatılamadı"))
            }

            IntentActionFacet.WEB_SEARCH -> {
                if (text.isBlank()) return Result.failure(IllegalArgumentException("Aranacak metni yazın"))
                val searchIntent = Intent(Intent.ACTION_WEB_SEARCH).apply {
                    putExtra(SearchManager.QUERY, text)
                }
                startSafe(searchIntent, "Web araması: $text").recoverCatching {
                    hardwareBridge.openWeb(null, text)
                    "Web araması: $text"
                }
            }

            IntentActionFacet.DIAL -> {
                if (text.isBlank()) return Result.failure(IllegalArgumentException("Numara yazın"))
                contactsBridge.dial(text)
                Result.success("Tuşlama ekranı açıldı: $text")
            }

            IntentActionFacet.SMS -> {
                val target = intent.contactQuery
                val body = intent.messageBody
                if (target.isBlank()) return Result.failure(IllegalArgumentException("Numara ve mesaj yazın"))
                contactsBridge.sendSms(target, body)
                Result.success("SMS ekranı açıldı")
            }

            IntentActionFacet.EMAIL -> {
                val target = intent.contactQuery
                val body = intent.messageBody
                if (target.isBlank()) return Result.failure(IllegalArgumentException("E-posta adresi yazın"))
                contactsBridge.sendEmail(target, body)
                Result.success("E-posta ekranı açıldı")
            }

            IntentActionFacet.CAMERA -> {
                startSafe(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA), "Kamera açıldı")
            }

            IntentActionFacet.VIDEO_CAM -> {
                startSafe(Intent(MediaStore.INTENT_ACTION_VIDEO_CAMERA), "Video kamera açıldı")
            }

            IntentActionFacet.VOICE -> {
                startSafe(Intent(RecognizerIntent.ACTION_WEB_SEARCH), "Sesli arama açıldı").recoverCatching {
                    startSafe(Intent(MediaStore.Audio.Media.RECORD_SOUND_ACTION), "Ses kaydedici açıldı").getOrThrow()
                }
            }

            IntentActionFacet.MAP -> {
                val q = text.ifBlank { return Result.failure(IllegalArgumentException("Konum yazın")) }
                startSafe(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(q)}")), "Harita: $q")
            }

            IntentActionFacet.NAVIGATE -> {
                val q = text.ifBlank { return Result.failure(IllegalArgumentException("Hedef adres yazın")) }
                startSafe(Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=${Uri.encode(q)}")), "Yol tarifi: $q")
            }

            IntentActionFacet.PLAY_STORE -> {
                val q = text.trim()
                val uri = if (q.isBlank()) Uri.parse("market://") else Uri.parse("market://search?q=${Uri.encode(q)}&c=apps")
                startSafe(Intent(Intent.ACTION_VIEW, uri), "Play Store: $q").recoverCatching {
                    val webUri = Uri.parse("https://play.google.com/store/search?q=${Uri.encode(q)}&c=apps")
                    startSafe(Intent(Intent.ACTION_VIEW, webUri), "Play Store: $q").getOrThrow()
                }
            }

            IntentActionFacet.MUSIC_SEARCH -> {
                val q = text.trim()
                val musicIntent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
                    putExtra(SearchManager.QUERY, q)
                    putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
                }
                startSafe(musicIntent, "Müzik araması: $q")
            }

            IntentActionFacet.CREATE_NOTE -> {
                val noteIntent = Intent("com.google.android.gms.actions.CREATE_NOTE").apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text)
                }
                startSafe(noteIntent, "Not uygulaması açıldı").recoverCatching {
                    if (text.isNotBlank()) onFallbackNote(text)
                    "Zar notlarına kaydedildi"
                }
            }

            IntentActionFacet.SETTINGS -> {
                startSafe(Intent(Settings.ACTION_SETTINGS), "Sistem ayarları açıldı")
            }

            IntentActionFacet.APP_INFO -> {
                val app = findApp(text, installedApps)
                    ?: return Result.failure(IllegalArgumentException("Uygulama bulunamadı: $text"))
                appBridge.openAppInfo(app.packageName)
                Result.success("${app.label} bilgisi açıldı")
            }

            IntentActionFacet.UNINSTALL -> {
                val app = findApp(text, installedApps)
                    ?: return Result.failure(IllegalArgumentException("Uygulama bulunamadı: $text"))
                appBridge.uninstallApp(app.packageName)
                Result.success("${app.label} kaldırma ekranı açıldı")
            }

            IntentActionFacet.HOME_SETTINGS -> {
                hardwareBridge.openDefaultLauncherSettings()
                Result.success("Varsayılan başlatıcı ayarları açıldı")
            }

            IntentActionFacet.PACKAGE_LAUNCH -> {
                val pkg = text.trim()
                if (pkg.isBlank()) return Result.failure(IllegalArgumentException("Paket adı yazın (örn. com.android.settings)"))
                val launch = context.packageManager.getLaunchIntentForPackage(pkg)
                    ?: return Result.failure(IllegalArgumentException("Paket bulunamadı veya açılamıyor: $pkg"))
                startSafe(launch, "Açıldı: $pkg")
            }

            IntentActionFacet.RAW, null -> executeRawIntent(intent)
        }
    }

    private fun executeRawIntent(intent: CommutativeIntent): Result<String> {
        val parts = intent.freeWords
        if (parts.isEmpty()) {
            return Result.failure(
                IllegalArgumentException("Örn: .i.view https://... · .i.store spotify · .i.music jazz · .i android.settings.WIFI_SETTINGS")
            )
        }
        val first = parts.first()
        // If first word looks like a URI, fire ACTION_VIEW automatically
        if (first.contains("://") || first.startsWith("geo:") || first.startsWith("tel:") || first.startsWith("mailto:")) {
            return startSafe(Intent(Intent.ACTION_VIEW, Uri.parse(first)), "Açıldı: $first")
        }

        val actionName = first
        val androidIntent = Intent(actionName)
        var dataUri: Uri? = null
        var mimeType: String? = null

        for (token in parts.drop(1)) {
            when {
                token.startsWith("uri=", ignoreCase = true) -> {
                    dataUri = Uri.parse(token.substringAfter('='))
                }
                token.startsWith("type=", ignoreCase = true) -> {
                    mimeType = token.substringAfter('=')
                }
                token.startsWith("pkg=", ignoreCase = true) -> {
                    androidIntent.setPackage(token.substringAfter('='))
                }
                token.startsWith("extra:", ignoreCase = true) && token.contains('=') -> {
                    val kv = token.substringAfter(':')
                    val key = kv.substringBefore('=')
                    val value = kv.substringAfter('=')
                    androidIntent.putExtra(key, value)
                }
                dataUri == null && (token.contains("://") || token.startsWith("geo:") || token.startsWith("tel:") || token.startsWith("mailto:")) -> {
                    dataUri = Uri.parse(token)
                }
            }
        }
        if (intent.quotedPayloads.isNotEmpty()) {
            androidIntent.putExtra(Intent.EXTRA_TEXT, intent.quotedPayloads.joinToString(" "))
        }
        when {
            dataUri != null && mimeType != null -> androidIntent.setDataAndType(dataUri, mimeType)
            dataUri != null -> androidIntent.data = dataUri
            mimeType != null -> androidIntent.type = mimeType
        }

        return startSafe(androidIntent, "Intent çalıştırıldı: $actionName")
    }

    private fun findApp(query: String, apps: List<InstalledApp>): InstalledApp? {
        val q = com.example.grammar.ZarTokenizer.normalize(query.trim())
        if (q.isBlank()) return null
        return apps.firstOrNull { it.normalizedLabel == q || it.packageName.equals(query.trim(), ignoreCase = true) }
            ?: apps.firstOrNull { it.normalizedLabel.startsWith(q) }
            ?: apps.firstOrNull { it.normalizedLabel.contains(q) }
    }

    private fun startSafe(intent: Intent, successMessage: String): Result<String> {
        return runCatching {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            successMessage
        }.recoverCatching { e ->
            throw IllegalStateException("Bu Intent'i karşılayan uygulama bulunamadı (${e.localizedMessage ?: "hata"})")
        }
    }
}
