package com.example.grammar

enum class CommandDomain(val code: String, val label: String) {
    UNIVERSAL("", "Ara"),
    FILES(".d", "Dosyalar"),
    FLASHLIGHT(".fl", "El Feneri"),
    SMS(".m", "Mesaj"),
    WHATSAPP(".w", "WhatsApp"),
    TELEGRAM(".tg", "Telegram"),
    CALL(".a", "Arama"),
    EMAIL(".e", "E-posta"),
    CONTACTS(".c", "Kişiler"),
    VOLUME(".s", "Ses"),
    MEDIA(".p", "Medya"),
    CONNECTIVITY(".b", "Ayarlar"),
    CAMERA(".cam", "Kamera"),
    APPS(".u", "Uygulamalar"),
    TIME(".z", "Zaman"),
    WEB(".g", "Web & Harita"),
    NOTES(".n", "Notlar"),
    CLIPBOARD(".pano", "Pano"),
    QR(".qr", "QR Kod"),
    INTENT(".i", "Intent"),
    SYSTEM(".k", "Sistem")
}

enum class FileFilterFacet(val token: String, val label: String) {
    BIG(".big", "Büyük (>5 MB)"),
    HUGE(".huge", "Dev (>50 MB)"),
    SMALL(".small", "Küçük (<1 MB)"),
    EMPTY(".empty", "Boş (0 B)"),
    TODAY(".today", "Bugün"),
    WEEK(".week", "Son 7 Gün"),
    MONTH(".month", "Son 30 Gün"),
    RECENT(".new", "Yeni Dosyalar"),
    OLD(".old", "Eski (>90 Gün)"),
    IMAGE(".img", "Görseller"),
    VIDEO(".vid", "Videolar"),
    AUDIO(".aud", "Sesler"),
    DOCUMENT(".doc", "Belgeler"),
    CODE(".code", "Kod & Metin"),
    ARCHIVE(".zip", "Arşivler"),
    DUPLICATES(".dup", "Yinelenenler")
}

enum class SortFacet(val token: String, val label: String) {
    AZ(".az", "A → Z"),
    ZA(".za", "Z → A"),
    NEWEST(".new", "En Yeni"),
    OLDEST(".old", "En Eski"),
    SIZE_DESC(".size", "Büyükten Küçüğe"),
    SIZE_ASC(".smallest", "Küçükten Büyüğe"),
    TYPE(".type", "Türe Göre")
}

enum class PowerActionFacet(val token: String, val label: String) {
    ON(".on", "Aç"),
    OFF(".off", "Kapat"),
    TOGGLE(".toggle", "Değiştir")
}

enum class VolumeChannelFacet(val token: String, val label: String) {
    MEDIA(".medya", "Medya"),
    RING(".zil", "Zil"),
    ALARM(".alarm", "Alarm"),
    CALL(".arama", "Arama"),
    NOTIFICATION(".bildirim", "Bildirim"),
    SYSTEM(".sistem", "Sistem")
}

enum class VolumeActionFacet(val token: String, val label: String) {
    SILENT(".sessiz", "Sessiz"),
    VIBRATE(".titreşim", "Titreşim"),
    NORMAL(".normal", "Normal"),
    UP(".artır", "Artır"),
    DOWN(".azalt", "Azalt"),
    MAX(".max", "Maksimum"),
    MIN(".min", "Kısık"),
    HALF(".yarı", "Yarı (%50)"),
    PANEL(".panel", "Ses Paneli")
}

enum class MediaActionFacet(val token: String, val label: String) {
    PLAY(".oynat", "Oynat"),
    PAUSE(".dur", "Duraklat"),
    TOGGLE(".pp", "Oynat/Duraklat"),
    NEXT(".ileri", "Sonraki"),
    PREV(".geri", "Önceki"),
    STOP(".durdur", "Durdur"),
    FAST_FORWARD(".sar", "İleri Sar"),
    REWIND(".gerisar", "Geri Sar")
}

enum class CameraActionFacet(val token: String, val label: String) {
    PHOTO(".foto", "Fotoğraf"),
    VIDEO(".video", "Video"),
    SELFIE(".selfie", "Ön Kamera"),
    VOICE(".ses", "Ses Kaydı")
}

enum class ConnectivityFacet(val token: String, val label: String) {
    WIFI(".wifi", "Wi-Fi"),
    INTERNET(".internet", "İnternet Paneli"),
    BLUETOOTH(".bt", "Bluetooth"),
    AIRPLANE(".uçak", "Uçak Modu"),
    LOCATION(".konum", "Konum"),
    HOTSPOT(".hotspot", "Hotspot"),
    NFC(".nfc", "NFC"),
    VPN(".vpn", "VPN"),
    MOBILE_DATA(".mobil", "Mobil Veri"),
    SIM(".sim", "SIM & Ağ"),
    DISPLAY(".ekran", "Ekran"),
    SOUND(".sesayar", "Ses Ayarları"),
    BATTERY(".pil", "Pil"),
    BATTERY_SAVER(".tasarruf", "Pil Tasarrufu"),
    STORAGE(".depolama", "Depolama"),
    NOTIFICATIONS(".bildirim", "Bildirimler"),
    NOTIFICATION_HISTORY(".bildirimgecmisi", "Bildirim Geçmişi"),
    DND(".dnd", "Rahatsız Etme"),
    SECURITY(".güvenlik", "Güvenlik"),
    PRIVACY(".gizlilik", "Gizlilik"),
    LANGUAGE(".dil", "Dil & Bölge"),
    DATE_TIME(".tarih", "Tarih & Saat"),
    APPS_MANAGE(".uygulamalar", "Uygulama Yönetimi"),
    DEFAULT_APPS(".varsayılan", "Varsayılan Uygulamalar"),
    KEYBOARD(".klavye", "Klavye & Giriş"),
    DEVELOPER(".geliştirici", "Geliştirici"),
    ABOUT_DEVICE(".hakkında", "Cihaz Hakkında"),
    ACCESSIBILITY(".erişilebilirlik", "Erişilebilirlik"),
    CAST(".yansıt", "Ekran Yansıtma"),
    ACCOUNTS(".hesap", "Hesaplar & Senk"),
    PRINT(".yazdır", "Yazdırma"),
    GENERAL_SETTINGS(".genel", "Sistem Ayarları")
}

enum class TimeKindFacet(val token: String, val label: String) {
    ALARM(".alarm", "Alarm Kur"),
    SHOW_ALARMS(".alarmlar", "Alarmları Göster"),
    TIMER(".sayaç", "Sayaç Kur"),
    SHOW_TIMERS(".sayaçlar", "Sayaçları Göster"),
    CALENDAR(".takvim", "Etkinlik Ekle"),
    CALENDAR_OPEN(".ajanda", "Takvimi Aç")
}

enum class WebKindFacet(val token: String, val label: String) {
    SEARCH(".web", "Google"),
    DDG(".ddg", "DuckDuckGo"),
    MAP(".harita", "Harita"),
    NAVIGATE(".yol", "Yol Tarifi"),
    YOUTUBE(".yt", "YouTube"),
    TRANSLATE(".çevir", "Türkçe Çevir"),
    TRANSLATE_EN(".en", "İngilizce Çevir"),
    WIKI(".wiki", "Vikipedi"),
    GITHUB(".gh", "GitHub"),
    REDDIT(".rd", "Reddit"),
    SPOTIFY(".sp", "Spotify"),
    PLAY_STORE(".store", "Play Store"),
    IMDB(".imdb", "IMDb"),
    DICTIONARY(".sözlük", "Sözlük"),
    NEWS(".haber", "Haberler"),
    IMAGES(".görsel", "Görseller"),
    DIRECT_URL(".url", "URL Aç")
}

enum class ContactFilterFacet(val token: String, val label: String) {
    STARRED(".favori", "Favoriler"),
    HAS_EMAIL(".epostalı", "E-postalı"),
    HAS_PHONE(".telefonlu", "Telefonlu"),
    MOBILE(".mobil", "Mobil"),
    HOME(".ev", "Ev"),
    WORK(".iş", "İş")
}

enum class IntentActionFacet(val token: String, val label: String) {
    VIEW(".view", "Görüntüle (VIEW)"),
    SHARE(".share", "Paylaş (SEND)"),
    WEB_SEARCH(".search", "Web Ara"),
    DIAL(".dial", "Tuşla (DIAL)"),
    SMS(".sms", "SMS (SENDTO)"),
    EMAIL(".mail", "E-posta"),
    CAMERA(".cam", "Kamera"),
    VIDEO_CAM(".video", "Video Kamera"),
    VOICE(".voice", "Sesli Arama"),
    MAP(".map", "Harita"),
    NAVIGATE(".nav", "Navigasyon"),
    PLAY_STORE(".store", "Play Store"),
    MUSIC_SEARCH(".music", "Müzik Ara"),
    CREATE_NOTE(".note", "Not Oluştur"),
    SETTINGS(".settings", "Ayarlar"),
    APP_INFO(".appinfo", "Uygulama Bilgisi"),
    UNINSTALL(".uninstall", "Kaldır"),
    HOME_SETTINGS(".home", "Başlatıcı Seç"),
    PACKAGE_LAUNCH(".pkg", "Paket Aç"),
    RAW(".raw", "Ham Intent")
}

enum class ThemeActionFacet(val token: String, val label: String) {
    LIGHT(".açık", "Açık Tema"),
    DARK(".koyu", "Koyu Tema"),
    SYSTEM(".oto", "Sistem Teması")
}

enum class PipeActionFacet(val token: String, val label: String) {
    SERVE_WIFI(".sun", "Wi-Fi Sun"),
    SERVE_HTTP(".http", "HTTP Modu"),
    SERVE_HTTPS(".https", "HTTPS Modu"),
    SERVE_PIN(".pin", "PIN Korumalı"),
    STOP_WIFI(".sun.kapat", "Yayını Durdur"),
    TO_QR(".qr", "QR Oluştur"),
    SHARE(".paylaş", "Paylaş"),
    COPY(".kopyala", "Kopyala"),
    PREVIEW(".önizle", "Önizle"),
    OPEN_EXTERNAL(".ext", "Dış Uygulamada Aç"),
    MOVE(".taşı", "Taşı"),
    RENAME(".yeniden", "Yeniden Adlandır"),
    DELETE(".sil", "Sil"),
    MOUNT_FOLDER(".bağla", "Klasör Bağla"),
    PICK_FILE(".seç", "Dosya Seç"),
    PICK_PHOTO(".galeri", "Fotoğraf Seç"),
    NEW_ITEM(".oluştur", "Yeni Oluştur"),
    EDIT(".düzenle", "Düzenle"),
    VIEW_CARD(".kart", "Kartı Aç"),
    OPEN_MAP(".adres", "Haritada Göster"),
    INFO(".bilgi", "Bilgi & Özet"),
    STORE(".store", "Play Store"),
    PIN(".sabitle", "Sabitle"),
    STATUS(".durum", "Cihaz Durumu"),
    REFRESH(".yenile", "Yenile"),
    HISTORY(".geçmiş", "Geçmiş"),
    EXPORT_JSON(".dışa", "JSON Dışa Aktar"),
    IMPORT_JSON(".içe", "JSON İçe Aktar"),
    DEFAULT_LAUNCHER(".başlatıcı", "Varsayılan Başlatıcı"),
    PERMISSIONS(".izin", "İzinler"),
    LOCK_SCREEN(".kilit", "Ekranı Kilitle"),
    NOTIFICATION_SHADE(".bildirimpaneli", "Bildirim Paneli"),
    QUICK_SETTINGS(".hızlıayar", "Hızlı Ayarlar"),
    WIDGETS(".widget", "Widget Ekle"),
    WALLPAPER(".duvar", "Duvar Kağıdı"),
    GESTURES(".hareket", "Ana Ekran Hareketleri"),
    GRAMMAR_RULE(".kural", "Gramer Kuralı"),
    SHORTCUT_ADD(".ekle", "Kısayol Stüdyosu"),
    LIST(".liste", "Listele"),
    HELP(".yardım", "Komut Rehberi"),
    ZIP_CREATE(".zipla", "ZIP Oluştur"),
    NETWORK_INFO(".net", "Ağ Röntgeni"),
    PING(".ping", "Ping Testi"),
    APK_EXPORT(".apk", "APK Dışa Aktar"),
    WORKSPACES(".alan", "Çalışma Alanı"),
    QUICK_SKETCH(".çiz", "Karalama Tahtası"),
    FIDGET(".fidget", "Braun 3B Fidget"),
    SNIPPETS(".şablon", "Şablonlar"),
    PIPE_SMS(".m", "Mesaja Aktar"),
    PIPE_WHATSAPP(".w", "WhatsApp'a Aktar"),
    PIPE_TELEGRAM(".tg", "Telegram'a Aktar"),
    PIPE_EMAIL(".e", "E-postaya Aktar"),
    PIPE_NOTE(".n", "Nota Kaydet"),
    PIPE_TRANSLATE(".çevir", "Çevir")
}

enum class AppFilterFacet(val token: String, val label: String) {
    NEWEST(".yeni", "Yeni Kurulanlar"),
    FREQUENT(".sık", "Sık Kullanılanlar"),
    HAS_SHORTCUTS(".kısayol", "Kısayollu")
}

data class IntentBadge(
    val label: String,
    val role: BadgeRole
)

enum class BadgeRole { DOMAIN, MODIFIER, PIPE, PAYLOAD }

/**
 * Order-independent (commutative) semantic intent bag.
 * Tokens can be entered in ANY order:
 * `.d.big.az.new *.mp4` == `.new.mp4.big.d.az` == `.big.d.az.new mp4`
 */
data class CommutativeIntent(
    val raw: String,
    val domain: CommandDomain = CommandDomain.UNIVERSAL,
    val fileFilters: Set<FileFilterFacet> = emptySet(),
    val contactFilters: Set<ContactFilterFacet> = emptySet(),
    val appFilter: AppFilterFacet? = null,
    val sort: SortFacet? = null,
    val powerAction: PowerActionFacet? = null,
    val volumeChannel: VolumeChannelFacet? = null,
    val volumeAction: VolumeActionFacet? = null,
    val volumeLevel: Int? = null,
    val mediaAction: MediaActionFacet? = null,
    val cameraAction: CameraActionFacet? = null,
    val connectivityTarget: ConnectivityFacet? = null,
    val timeKind: TimeKindFacet? = null,
    val webKind: WebKindFacet? = null,
    val intentAction: IntentActionFacet? = null,
    val themeAction: ThemeActionFacet? = null,
    val pipeActions: List<PipeActionFacet> = emptyList(),
    val globPatterns: List<String> = emptyList(),
    val quotedPayloads: List<String> = emptyList(),
    val freeWords: List<String> = emptyList(),
    val pipeTargetQuery: String? = null,
    val calcResult: CalcResult? = null,
    val hasExplicitDot: Boolean = false
) {
    /** For contact commands like `.m Ahmet 'gelirken ekmek al'` or `.m 'gelirken ekmek al' Ahmet` */
    val contactQuery: String
        get() = when {
            quotedPayloads.isNotEmpty() -> freeWords.joinToString(" ").trim()
            freeWords.isNotEmpty() -> {
                if (domain in setOf(CommandDomain.CONTACTS, CommandDomain.CALL)) {
                    freeWords.joinToString(" ").trim()
                } else {
                    freeWords.first()
                }
            }
            else -> ""
        }

    /** Message / email / note body regardless of whether quotes were used or order was swapped */
    val messageBody: String
        get() = when {
            quotedPayloads.isNotEmpty() -> quotedPayloads.joinToString(" ").trim()
            domain in setOf(CommandDomain.SMS, CommandDomain.WHATSAPP, CommandDomain.TELEGRAM, CommandDomain.EMAIL) && freeWords.size > 1 ->
                freeWords.drop(1).joinToString(" ").trim()
            else -> ""
        }

    val freeText: String
        get() = (freeWords + quotedPayloads).joinToString(" ").trim()

    val isCommandMode: Boolean
        get() = domain != CommandDomain.UNIVERSAL || hasExplicitDot || pipeActions.isNotEmpty()

    fun toBadges(): List<IntentBadge> {
        val badges = mutableListOf<IntentBadge>()
        if (domain != CommandDomain.UNIVERSAL) {
            badges += IntentBadge(domain.label, BadgeRole.DOMAIN)
        }
        powerAction?.let { badges += IntentBadge(it.label, BadgeRole.MODIFIER) }
        volumeChannel?.let { badges += IntentBadge(it.label, BadgeRole.MODIFIER) }
        volumeAction?.let { badges += IntentBadge(it.label, BadgeRole.MODIFIER) }
        volumeLevel?.let { badges += IntentBadge("%$it", BadgeRole.PAYLOAD) }
        mediaAction?.let { badges += IntentBadge(it.label, BadgeRole.MODIFIER) }
        cameraAction?.let { badges += IntentBadge(it.label, BadgeRole.MODIFIER) }
        connectivityTarget?.let { badges += IntentBadge(it.label, BadgeRole.MODIFIER) }
        timeKind?.let { badges += IntentBadge(it.label, BadgeRole.MODIFIER) }
        webKind?.let { badges += IntentBadge(it.label, BadgeRole.MODIFIER) }
        intentAction?.let { badges += IntentBadge(it.label, BadgeRole.MODIFIER) }
        themeAction?.let { badges += IntentBadge(it.label, BadgeRole.MODIFIER) }
        appFilter?.let { badges += IntentBadge(it.label, BadgeRole.MODIFIER) }
        contactFilters.forEach { badges += IntentBadge(it.label, BadgeRole.MODIFIER) }
        fileFilters.forEach { badges += IntentBadge(it.label, BadgeRole.MODIFIER) }
        sort?.let { badges += IntentBadge(it.label, BadgeRole.MODIFIER) }
        globPatterns.forEach { badges += IntentBadge(it, BadgeRole.PAYLOAD) }
        if (domain in setOf(CommandDomain.SMS, CommandDomain.WHATSAPP, CommandDomain.TELEGRAM, CommandDomain.CALL, CommandDomain.EMAIL, CommandDomain.CONTACTS)) {
            if (contactQuery.isNotBlank()) badges += IntentBadge("Kişi: $contactQuery", BadgeRole.PAYLOAD)
            if (messageBody.isNotBlank()) badges += IntentBadge("\"$messageBody\"", BadgeRole.PAYLOAD)
        } else if (freeText.isNotBlank() && domain != CommandDomain.UNIVERSAL) {
            badges += IntentBadge(freeText, BadgeRole.PAYLOAD)
        }
        calcResult?.let {
            badges += IntentBadge("= ${it.formattedValue}", BadgeRole.PAYLOAD)
        }
        pipeActions.forEach { p ->
            val extra = if (!pipeTargetQuery.isNullOrBlank() && (p == PipeActionFacet.PIPE_SMS || p == PipeActionFacet.PIPE_WHATSAPP || p == PipeActionFacet.PIPE_TELEGRAM)) {
                " → $pipeTargetQuery"
            } else ""
            badges += IntentBadge("→ ${p.label}$extra", BadgeRole.PIPE)
        }
        return badges
    }
}

data class CommandPlan(
    val raw: String,
    val stages: List<CommutativeIntent>,
    val tokenized: TokenizedInput,
    val appliedUserRules: List<String> = emptyList()
) {
    val primary: CommutativeIntent get() = stages.firstOrNull() ?: CommutativeIntent(raw)
    val isMultiStep: Boolean get() = stages.size > 1
}
