package com.example.system

import androidx.compose.runtime.Immutable

/**
 * Configurable Home Screen gesture triggers on Zar's open launcher canvas.
 */
enum class HomeGestureTrigger(
    val title: String,
    val subtitle: String,
    val shortBadge: String
) {
    DOUBLE_TAP(
        title = "Çift Dokunuş",
        subtitle = "Boş alana hızlı iki dokunuş",
        shortBadge = "2x Dokun"
    ),
    LONG_PRESS(
        title = "Uzun Basma",
        subtitle = "Boş alana basılı tutma",
        shortBadge = "Basılı Tut"
    ),
    SWIPE_DOWN(
        title = "Aşağı Kaydır",
        subtitle = "Tek parmakla aşağı doğru çekme",
        shortBadge = "↓ Aşağı"
    ),
    SWIPE_UP(
        title = "Yukarı Kaydır",
        subtitle = "Tek parmakla yukarı doğru çekme",
        shortBadge = "↑ Yukarı"
    ),
    SWIPE_LEFT(
        title = "Sola Kaydır",
        subtitle = "Tek parmakla sola doğru kaydırma",
        shortBadge = "← Sola"
    ),
    SWIPE_RIGHT(
        title = "Sağa Kaydır",
        subtitle = "Tek parmakla sağa doğru kaydırma",
        shortBadge = "→ Sağa"
    ),
    TWO_FINGER_SWIPE_DOWN(
        title = "İki Parmak Aşağı",
        subtitle = "İki parmakla aşağı çekme",
        shortBadge = "↓↓ 2 Parmak"
    ),
    TWO_FINGER_SWIPE_UP(
        title = "İki Parmak Yukarı",
        subtitle = "İki parmakla yukarı çekme",
        shortBadge = "↑↑ 2 Parmak"
    )
}

enum class GestureActionCategory(val label: String) {
    SYSTEM("Sistem & Panel"),
    HARDWARE("Donanım & Ses"),
    NAVIGATION("Hızlı Erişim"),
    CUSTOMIZATION("Ana Ekran & Görünüm"),
    CUSTOM("Özel Komut")
}

/**
 * Rich repertoire of built-in actions assignable to any Home Screen gesture.
 */
enum class HomeGestureAction(
    val title: String,
    val subtitle: String,
    val category: GestureActionCategory
) {
    NONE(
        title = "Kapalı (Eylem Yok)",
        subtitle = "Bu hareket hiçbir işlem tetiklemez",
        category = GestureActionCategory.SYSTEM
    ),
    LOCK_SCREEN(
        title = "Ekranı Kilitle",
        subtitle = "Anında kilit ekranına geçer (Cihaz Yöneticisi)",
        category = GestureActionCategory.SYSTEM
    ),
    NOTIFICATION_SHADE(
        title = "Bildirim Panelini İndir",
        subtitle = "Üst bildirim çekmecesini (Notification Shade) açar",
        category = GestureActionCategory.SYSTEM
    ),
    QUICK_SETTINGS(
        title = "Hızlı Ayarları İndir",
        subtitle = "Quick Settings kısayol panelini doğrudan açar",
        category = GestureActionCategory.SYSTEM
    ),
    DEVICE_STATUS(
        title = "Sistem & Pil Durumu",
        subtitle = "Pil, RAM, depolama ve ağ özetini gösterir (.k.durum)",
        category = GestureActionCategory.SYSTEM
    ),
    OPEN_PERMISSIONS(
        title = "İzin Denetimi (.izin)",
        subtitle = "Tüm Android izinlerini ve SD erişimini yönet",
        category = GestureActionCategory.SYSTEM
    ),
    TOGGLE_TORCH(
        title = "El Feneri Aç / Kapat",
        subtitle = "Arka kamera flaşını anında değiştirir",
        category = GestureActionCategory.HARDWARE
    ),
    TOGGLE_DND(
        title = "Rahatsız Etme (DND)",
        subtitle = "Rahatsız Etme modunu anında açar veya kapatır",
        category = GestureActionCategory.HARDWARE
    ),
    TOGGLE_SILENT(
        title = "Sessiz / Titreşim Modu",
        subtitle = "Zil sesini sessiz/normal arasında değiştirir",
        category = GestureActionCategory.HARDWARE
    ),
    TOGGLE_MEDIA_MUTE(
        title = "Medya Sesi Sustur",
        subtitle = "Medya sesini tek harekette susturur veya açar",
        category = GestureActionCategory.HARDWARE
    ),
    TOGGLE_AUTO_ROTATE(
        title = "Otomatik Döndürme",
        subtitle = "Ekran döndürme kilidini anında açar veya kapatır",
        category = GestureActionCategory.HARDWARE
    ),
    MEDIA_PLAY_PAUSE(
        title = "Medya Oynat / Duraklat",
        subtitle = "Aktif müzik veya podcast oynatıcıyı kontrol eder",
        category = GestureActionCategory.HARDWARE
    ),
    OPEN_CAMERA(
        title = "Kamera Aç",
        subtitle = "Fotoğraf kamerasını hızla başlatır",
        category = GestureActionCategory.HARDWARE
    ),
    VOICE_RECORD(
        title = "Ses Kaydı Başlat",
        subtitle = "Cihaz ses kaydedicisini açar",
        category = GestureActionCategory.HARDWARE
    ),
    FOCUS_SEARCH(
        title = "Komut Satırı & Klavye",
        subtitle = "Komut kapsülüne odaklanır ve klavyeyi açar",
        category = GestureActionCategory.NAVIGATION
    ),
    OPEN_APPS(
        title = "Tüm Uygulamalar (.u)",
        subtitle = "Kurulu uygulamaları hızla listeler",
        category = GestureActionCategory.NAVIGATION
    ),
    APP_DRAWER(
        title = "A–Z Uygulama Çekmecesi",
        subtitle = "Hızlı harf indeksli tam ekran uygulama listesi",
        category = GestureActionCategory.NAVIGATION
    ),
    OPEN_FILES(
        title = "Dosyalar & SD Kart (.d)",
        subtitle = "Dahili hafıza ve SD kart dosyalarını açar",
        category = GestureActionCategory.NAVIGATION
    ),
    OPEN_DOWNLOADS(
        title = "İndirilenler (Download)",
        subtitle = "Download klasöründeki en yeni dosyaları listeler",
        category = GestureActionCategory.NAVIGATION
    ),
    OPEN_CONTACTS(
        title = "Kişiler (.c)",
        subtitle = "Rehber hızlı aramasını açar",
        category = GestureActionCategory.NAVIGATION
    ),
    OPEN_SETTINGS_EXPLORER(
        title = "Donanım & Sistem Ayarları (.b)",
        subtitle = "Canlı toggle'lı sistem ayar gezginini açar",
        category = GestureActionCategory.NAVIGATION
    ),
    OPEN_STUDIO(
        title = "Komut Stüdyosu",
        subtitle = "Makrolar, hareketler, depolama ve izin ayarlarını açar",
        category = GestureActionCategory.NAVIGATION
    ),
    HOME_MENU(
        title = "Ana Ekran Menüsü",
        subtitle = "Widget, duvar kağıdı, hareketler ve SD hızlı menüsü",
        category = GestureActionCategory.CUSTOMIZATION
    ),
    ADD_WIDGET(
        title = "Widget Ekle",
        subtitle = "Yeniden boyutlandırılabilir Android widget seçiciyi açar",
        category = GestureActionCategory.CUSTOMIZATION
    ),
    CHANGE_WALLPAPER(
        title = "Duvar Kağıdı & Atmosfer",
        subtitle = "Sistem duvar kağıdı veya özel arka plan seçiciyi açar",
        category = GestureActionCategory.CUSTOMIZATION
    ),
    TOGGLE_DARK_THEME(
        title = "Koyu / Açık Tema Geçişi",
        subtitle = "Arayüz temasını anında değiştirir",
        category = GestureActionCategory.CUSTOMIZATION
    ),
    CYCLE_SPACE(
        title = "Çalışma Alanı Değiştir (Ev / İş / Odak)",
        subtitle = "Widget ve duvar kağıdı profilini bir sonraki alana geçirir",
        category = GestureActionCategory.CUSTOMIZATION
    ),
    QUICK_SKETCH(
        title = "Anlık Karalama Tahtası (.çiz)",
        subtitle = "Hızlı çizim yap, PNG kaydet veya tek tıkla paylaş",
        category = GestureActionCategory.NAVIGATION
    ),
    OPEN_FIDGET(
        title = "Braun 3B Fidget (ZAR M-01)",
        subtitle = "6 yüzlü yekpare 3B mekanik Braun kontrol enstrümanı (.fidget)",
        category = GestureActionCategory.NAVIGATION
    ),
    CLIPBOARD_VAULT(
        title = "Pano Geçmişi & Şablonlar (.pano)",
        subtitle = "Son 20 kopyalanan öğe ve kalıcı şablonlar",
        category = GestureActionCategory.NAVIGATION
    ),
    NETWORK_INFO(
        title = "Ağ Röntgeni & Ping (.net)",
        subtitle = "Canlı Wi-Fi, IP, DNS ve gecikme testi",
        category = GestureActionCategory.SYSTEM
    ),
    CUSTOM_COMMAND(
        title = "Özel Zar Komutu",
        subtitle = "İstediğiniz herhangi bir Zar komutunu veya makrosunu çalıştırır",
        category = GestureActionCategory.CUSTOM
    )
}

@Immutable
data class GestureBinding(
    val action: HomeGestureAction,
    val customCommand: String = ""
) {
    fun displayLabel(): String {
        return if (action == HomeGestureAction.CUSTOM_COMMAND && customCommand.isNotBlank()) {
            "Komut: $customCommand"
        } else {
            action.title
        }
    }
}

@Immutable
data class HomeGestureConfig(
    val bindings: Map<HomeGestureTrigger, GestureBinding> = defaultBindings()
) {
    fun bindingFor(trigger: HomeGestureTrigger): GestureBinding =
        bindings[trigger] ?: defaultBindings().getValue(trigger)

    fun withBinding(trigger: HomeGestureTrigger, binding: GestureBinding): HomeGestureConfig =
        copy(bindings = bindings + (trigger to binding))

    fun encode(): String {
        return HomeGestureTrigger.entries.joinToString("\n") { trigger ->
            val b = bindingFor(trigger)
            val safeCmd = b.customCommand.replace("\n", " ").replace("|", " ").trim()
            "${trigger.name}|${b.action.name}|$safeCmd"
        }
    }

    companion object {
        fun defaultBindings(): Map<HomeGestureTrigger, GestureBinding> = mapOf(
            HomeGestureTrigger.DOUBLE_TAP to GestureBinding(HomeGestureAction.LOCK_SCREEN),
            HomeGestureTrigger.LONG_PRESS to GestureBinding(HomeGestureAction.HOME_MENU),
            HomeGestureTrigger.SWIPE_DOWN to GestureBinding(HomeGestureAction.NOTIFICATION_SHADE),
            HomeGestureTrigger.SWIPE_UP to GestureBinding(HomeGestureAction.FOCUS_SEARCH),
            HomeGestureTrigger.SWIPE_LEFT to GestureBinding(HomeGestureAction.OPEN_FIDGET),
            HomeGestureTrigger.SWIPE_RIGHT to GestureBinding(HomeGestureAction.TOGGLE_TORCH),
            HomeGestureTrigger.TWO_FINGER_SWIPE_DOWN to GestureBinding(HomeGestureAction.QUICK_SETTINGS),
            HomeGestureTrigger.TWO_FINGER_SWIPE_UP to GestureBinding(HomeGestureAction.OPEN_STUDIO)
        )

        fun decode(raw: String?, legacyDoubleTapLock: Boolean = true): HomeGestureConfig {
            val base = defaultBindings().toMutableMap()
            if (raw.isNullOrBlank()) {
                if (!legacyDoubleTapLock) {
                    base[HomeGestureTrigger.DOUBLE_TAP] = GestureBinding(HomeGestureAction.NONE)
                }
                return HomeGestureConfig(base)
            }
            raw.lineSequence().forEach { line ->
                val parts = line.split("|", limit = 3)
                if (parts.size >= 2) {
                    val trigger = runCatching { HomeGestureTrigger.valueOf(parts[0].trim()) }.getOrNull() ?: return@forEach
                    val action = runCatching { HomeGestureAction.valueOf(parts[1].trim()) }.getOrNull() ?: return@forEach
                    val cmd = parts.getOrNull(2).orEmpty().trim()
                    base[trigger] = GestureBinding(action, cmd)
                }
            }
            return HomeGestureConfig(base)
        }
    }
}
