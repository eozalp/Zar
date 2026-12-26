package com.example.grammar

import androidx.compose.runtime.Immutable
import com.example.system.ContactEntry
import com.example.system.CustomQuickAction
import com.example.system.InstalledApp
import java.math.BigInteger
import java.util.Locale

enum class SmartEntityKind(val badgeLabel: String) {
    PHONE_NUMBER("Telefon Numarası"),
    EMAIL_ADDRESS("E-posta"),
    URL_OR_DOMAIN("Web Adresi"),
    LOCAL_IP("Yerel Ağ / IP"),
    IBAN("IBAN"),
    COORDINATES("GPS Konum"),
    TIME_ALARM("Saat / Alarm"),
    DURATION_TIMER("Süre / Sayaç"),
    COLOR_CODE("Renk Kodu"),
    SOCIAL_HANDLE("Kullanıcı Adı"),
    ANDROID_PACKAGE("Uygulama Paketi"),
    TRANSLATE_INTENT("Çeviri"),
    MAP_NAVIGATION("Harita / Rota"),
    QUICK_NOTE("Hızlı Not")
}

enum class SmartActionIcon {
    CALL, SMS, WHATSAPP, TELEGRAM, ADD_CONTACT, CONTACT_CARD,
    EMAIL, OPEN_URL, MAP, NAVIGATE, ALARM, TIMER, CALENDAR,
    COPY, SHARE, QR, SAVE_NOTE, TRANSLATE, SEARCH, APP_OPEN, APP_INFO, PLAY_STORE
}

@Immutable
sealed class SmartActionCommand {
    data class Dial(val phone: String) : SmartActionCommand()
    data class SendSms(val phone: String, val body: String = "") : SmartActionCommand()
    data class OpenWhatsApp(val phone: String, val body: String = "") : SmartActionCommand()
    data class OpenTelegram(val target: String, val body: String = "") : SmartActionCommand()
    data class CustomContactAction(
        val action: CustomQuickAction,
        val rawPhone: String,
        val name: String = "",
        val email: String = "",
        val message: String = ""
    ) : SmartActionCommand()
    data class InsertContact(val name: String = "", val phone: String = "", val email: String = "") : SmartActionCommand()
    data class ViewContact(val contact: ContactEntry) : SmartActionCommand()
    data class SendEmail(val address: String, val subject: String = "") : SmartActionCommand()
    data class OpenUrl(val url: String) : SmartActionCommand()
    data class OpenWebSearch(val kind: WebKindFacet, val query: String) : SmartActionCommand()
    data class SetAlarm(val hour: Int, val minute: Int, val label: String) : SmartActionCommand()
    data class SetTimer(val seconds: Int, val label: String) : SmartActionCommand()
    data class CreateCalendarEvent(val title: String, val tomorrow: Boolean, val hour: Int?, val minute: Int?) : SmartActionCommand()
    data class LaunchPackage(val packageName: String) : SmartActionCommand()
    data class OpenAppInfo(val packageName: String) : SmartActionCommand()
    data class OpenPlayStore(val packageNameOrQuery: String, val isExactPackage: Boolean) : SmartActionCommand()
    data class CopyText(val text: String, val toastMessage: String) : SmartActionCommand()
    data class ShareText(val text: String, val title: String) : SmartActionCommand()
    data class ShowQr(val title: String, val content: String) : SmartActionCommand()
    data class SaveNote(val content: String) : SmartActionCommand()
}

@Immutable
data class SmartSuggestedAction(
    val id: String,
    val label: String,
    val icon: SmartActionIcon,
    val isPrimary: Boolean = false,
    val command: SmartActionCommand
)

@Immutable
data class SmartContextSuggestion(
    val kind: SmartEntityKind,
    val title: String,
    val subtitle: String,
    val statusChip: String? = null,
    val isWarningStatus: Boolean = false,
    val previewColorArgb: Long? = null,
    val actions: List<SmartSuggestedAction>
) {
    val primaryAction: SmartSuggestedAction? get() = actions.firstOrNull { it.isPrimary } ?: actions.firstOrNull()
}

/**
 * Ultra-fast, zero-network, deterministic natural input interpreter.
 * Recognizes phone numbers (including inline messages), emails, URLs, LAN IPs, IBANs (with Mod-97
 * checksum + Turkish bank identification), GPS coordinates, alarm times, countdown durations,
 * HEX/RGB colors (with live swatch + contrast), @handles, Android package IDs, and natural
 * Turkish/English intents (translate, navigate, note) — surfacing instant thumb-zone actions.
 */
object SmartInputEngine {

    private val phoneLeadRegex = Regex(
        """^(\+?\d[\d\s\-()]{5,18}\d|\b444[\s\-]?\d[\s\-]?\d{3}\b|\b0?850[\s\-]?\d{3}[\s\-]?\d{2}[\s\-]?\d{2}\b|\b112\b|\b155\b|\b110\b|\b182\b)(?:\s+(.+))?$"""
    )
    private val emailRegex = Regex("""^([A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,})(?:\s+(.+))?$""")
    private val explicitUrlRegex = Regex("""^(https?://\S+)$""", RegexOption.IGNORE_CASE)
    private val bareDomainRegex = Regex(
        """^((?:www\.)?[a-zA-Z0-9](?:[a-zA-Z0-9\-]{0,61}[a-zA-Z0-9])?\.(?:com\.tr|org\.tr|edu\.tr|gov\.tr|net\.tr|gen\.tr|com|org|net|io|dev|ai|app|co|me|tr|uk|de|fr|nl|xyz|gg|tv|info|edu|gov|cloud|page|site)(?:/\S*)?)$""",
        RegexOption.IGNORE_CASE
    )
    private val localIpRegex = Regex("""^((?:192\.168|10\.\d{1,3}|172\.(?:1[6-9]|2\d|3[0-1])|127\.0)\.\d{1,3}\.\d{1,3}(?::\d{1,5})?(?:/\S*)?)$""")
    private val ibanCleanRegex = Regex("""^[A-Z]{2}\d{2}[A-Z0-9]{11,30}$""")
    private val coordsRegex = Regex("""^(-?\d{1,2}\.\d{2,8})\s*[,;\s]\s*(-?\d{1,3}\.\d{2,8})$""")
    private val timeAlarmRegex = Regex(
        """^(?:(yarın|yarin|tomorrow|bugün|bugun)\s+)?([01]?\d|2[0-3])[:.]([0-5]\d)(?:\s+(.+))?$""",
        RegexOption.IGNORE_CASE
    )
    private val durationTimerRegex = Regex(
        """^(?:(\d{1,2})\s*(?:saat|sa|s|h|hr|hrs)\s*)?(?:(\d{1,3})\s*(?:dakika|dak|dk|m|min|mins)\s*)?(?:(\d{1,3})\s*(?:saniye|san|sn|sec|secs)\s*)?(?:\s+(.+))?$""",
        RegexOption.IGNORE_CASE
    )
    private val hexColorRegex = Regex("""^#([0-9A-Fa-f]{6}|[0-9A-Fa-f]{8}|[0-9A-Fa-f]{3})$""")
    private val rgbColorRegex = Regex("""^rgb\(\s*(\d{1,3})\s*,\s*(\d{1,3})\s*,\s*(\d{1,3})\s*\)$""", RegexOption.IGNORE_CASE)
    private val handleRegex = Regex("""^@([A-Za-z0-9._]{2,32})$""")
    private val packageIdRegex = Regex(
        """^((?:(?:com|org|net|io|tr|app|dev|me|gov|edu|de|uk|fr|nl|co)\.[a-z][a-z0-9_]+(?:\.[a-z0-9_.]+)*)|(?:[a-z][a-z0-9_]*\.[a-z][a-z0-9_]*\.[a-z0-9_.]+))$"""
    )
    private val translatePrefixRegex = Regex("""^(?:çevir|cevir|translate|tr|en\s+çevir)\s+(.+)$""", RegexOption.IGNORE_CASE)
    private val routePrefixRegex = Regex("""^(?:yol\s+tarifi|rota|navigasyon|navigate|directions|nerede|harita|map)\s+(.+)$""", RegexOption.IGNORE_CASE)
    private val notePrefixRegex = Regex("""^(?:not[:\s]|hatırlat[:\s]|hatirlat[:\s]|remember[:\s]|note[:\s])\s*(.+)$""", RegexOption.IGNORE_CASE)

    private val trBankCodes = mapOf(
        "00010" to "Ziraat Bankası",
        "00012" to "Halkbank",
        "00015" to "VakıfBank",
        "00032" to "TEB",
        "00046" to "Akbank",
        "00059" to "Şekerbank",
        "00062" to "Garanti BBVA",
        "00064" to "İş Bankası",
        "00067" to "Yapı Kredi",
        "00099" to "ING Bank",
        "00103" to "Fibabanka",
        "00111" to "QNB Finansbank",
        "00123" to "HSBC",
        "00134" to "DenizBank",
        "00143" to "Aktif Bank",
        "00146" to "Odea Bank",
        "00203" to "Albaraka Türk",
        "00205" to "Kuveyt Türk",
        "00206" to "Türkiye Finans",
        "00209" to "Ziraat Katılım",
        "00210" to "Vakıf Katılım",
        "00211" to "Emlak Katılım"
    )

    fun analyze(
        rawInput: String,
        contacts: List<ContactEntry> = emptyList(),
        installedApps: List<InstalledApp> = emptyList(),
        hasCalcResult: Boolean = false,
        contactQuickActions: List<CustomQuickAction>? = null
    ): SmartContextSuggestion? {
        val trimmed = rawInput.trim()
        if (trimmed.length < 3 || trimmed.startsWith(".") || hasCalcResult) return null

        // Ordered from most specific structured formats to natural language intents:
        detectHexOrRgbColor(trimmed)?.let { return it }
        detectEmail(trimmed, contacts)?.let { return it }
        detectIban(trimmed)?.let { return it }
        detectLocalIp(trimmed)?.let { return it }
        detectCoordinates(trimmed)?.let { return it }
        detectUrlOrDomain(trimmed)?.let { return it }
        detectSocialHandle(trimmed)?.let { return it }
        detectAndroidPackage(trimmed, installedApps)?.let { return it }
        detectTimeAlarm(trimmed)?.let { return it }
        detectDurationTimer(trimmed)?.let { return it }
        detectPhoneNumber(trimmed, contacts, contactQuickActions)?.let { return it }
        detectTranslateIntent(trimmed)?.let { return it }
        detectMapNavigation(trimmed)?.let { return it }
        detectQuickNote(trimmed)?.let { return it }

        return null
    }

    private val isoDateGuardRegex = Regex("""^\d{4}[-./]\d{1,2}[-./]\d{1,2}$""")
    private val dmyDateGuardRegex = Regex("""^\d{1,2}[-./]\d{1,2}[-./]\d{4}$""")
    private val emergencyNumbers = setOf("112", "155", "110", "182")

    // 1. Phone Number Detection (Turkish, International, 444/0850, Emergency, + inline message!)
    private fun detectPhoneNumber(
        input: String,
        contacts: List<ContactEntry>,
        contactQuickActions: List<CustomQuickAction>? = null
    ): SmartContextSuggestion? {
        // Avoid triggering on pure math expressions or dates like 2025-12-16
        if (input.any { it == '*' || it == '/' || it == '=' || it == 'x' || it == 'X' }) return null
        if (isoDateGuardRegex.matches(input)) return null
        if (dmyDateGuardRegex.matches(input)) return null

        val match = phoneLeadRegex.matchEntire(input) ?: return null
        val rawNumber = match.groupValues[1].trim()
        val trailingMessage = match.groupValues[2].trim()

        val hasPlus = rawNumber.startsWith("+")
        val digitsOnly = rawNumber.filter { it.isDigit() }
        val isEmergency = digitsOnly in emergencyNumbers
        val isCallCenter = (digitsOnly.startsWith("444") && digitsOnly.length == 7) ||
            (digitsOnly.startsWith("0850") && digitsOnly.length == 11) ||
            (digitsOnly.startsWith("850") && digitsOnly.length == 10)

        if (!isEmergency && !isCallCenter) {
            if (digitsOnly.length < 7 || digitsOnly.length > 15) return null
            // If trailing text starts with a digit or decimal, it's probably not a phone+message
            if (trailingMessage.isNotEmpty() && trailingMessage.first().isDigit()) return null
            // Pure 7–8 digits without leading 0, +, space, or formatting could just be a random ID;
            // still recognize cleanly if >= 7 digits with formatting OR >= 10 digits (e.g. 5321234567 / 05321234567)
            val hasFormatting = hasPlus || rawNumber.any { it == ' ' || it == '-' || it == '(' }
            if (digitsOnly.length < 10 && !hasFormatting && !digitsOnly.startsWith("0")) return null
        }

        val dialable = if (hasPlus) "+$digitsOnly" else digitsOnly
        val formatted = formatPhoneNumber(dialable)
        val regionTag = inferPhoneRegionTag(dialable, isEmergency, isCallCenter)

        // Cross-match with user's existing Contacts!
        val tail10 = digitsOnly.takeLast(10)
        val matchedContact = if (tail10.length >= 7) {
            contacts.firstOrNull { c ->
                c.phones.any { p ->
                    val cDigits = p.number.filter { it.isDigit() }
                    cDigits == digitsOnly || (cDigits.length >= 7 && cDigits.takeLast(10) == tail10)
                }
            }
        } else null

        val subtitle = buildString {
            if (matchedContact != null) {
                append("Rehberde: ${matchedContact.displayName}")
            } else {
                append(regionTag)
            }
            if (trailingMessage.isNotBlank()) {
                append(" · “$trailingMessage”")
            }
        }

        val useConfiguredActions = contactQuickActions != null
        val customPhoneActions = if (!isEmergency && !isCallCenter && contactQuickActions != null) {
            contactQuickActions.filter { qa ->
                val tpl = qa.uriTemplate.lowercase()
                !tpl.startsWith("zar://copy/") && !tpl.startsWith("zar://qr/") && !tpl.startsWith("mailto:")
            }
        } else {
            emptyList()
        }

        val actions = buildList {
            if (trailingMessage.isNotBlank()) {
                if (useConfiguredActions) {
                    customPhoneActions.forEachIndexed { idx, qa ->
                        add(
                            SmartSuggestedAction(
                                id = "phone_custom_${qa.id}",
                                label = qa.label,
                                icon = mapQuickActionIcon(qa),
                                isPrimary = idx == 0,
                                command = SmartActionCommand.CustomContactAction(
                                    action = qa,
                                    rawPhone = dialable,
                                    name = matchedContact?.displayName.orEmpty(),
                                    email = matchedContact?.primaryEmail.orEmpty(),
                                    message = trailingMessage
                                )
                            )
                        )
                    }
                } else {
                    add(
                        SmartSuggestedAction(
                            id = "phone_sms",
                            label = "SMS Gönder",
                            icon = SmartActionIcon.SMS,
                            isPrimary = true,
                            command = SmartActionCommand.SendSms(dialable, trailingMessage)
                        )
                    )
                    add(
                        SmartSuggestedAction(
                            id = "phone_wa",
                            label = "WhatsApp",
                            icon = SmartActionIcon.WHATSAPP,
                            command = SmartActionCommand.OpenWhatsApp(dialable, trailingMessage)
                        )
                    )
                }
                if (customPhoneActions.none { it.uriTemplate.lowercase().startsWith("tel:") }) {
                    add(
                        SmartSuggestedAction(
                            id = "phone_dial",
                            label = "Ara",
                            icon = SmartActionIcon.CALL,
                            isPrimary = useConfiguredActions && customPhoneActions.isEmpty(),
                            command = SmartActionCommand.Dial(dialable)
                        )
                    )
                }
            } else {
                add(
                    SmartSuggestedAction(
                        id = "phone_dial",
                        label = "Ara",
                        icon = SmartActionIcon.CALL,
                        isPrimary = true,
                        command = SmartActionCommand.Dial(dialable)
                    )
                )
                if (!isEmergency) {
                    if (useConfiguredActions) {
                        customPhoneActions
                            .filterNot { it.uriTemplate.lowercase().startsWith("tel:") }
                            .forEach { qa ->
                                add(
                                    SmartSuggestedAction(
                                        id = "phone_custom_${qa.id}",
                                        label = qa.label,
                                        icon = mapQuickActionIcon(qa),
                                        command = SmartActionCommand.CustomContactAction(
                                            action = qa,
                                            rawPhone = dialable,
                                            name = matchedContact?.displayName.orEmpty(),
                                            email = matchedContact?.primaryEmail.orEmpty()
                                        )
                                    )
                                )
                            }
                    } else {
                        add(
                            SmartSuggestedAction(
                                id = "phone_sms",
                                label = "SMS",
                                icon = SmartActionIcon.SMS,
                                command = SmartActionCommand.SendSms(dialable)
                            )
                        )
                        if (!isCallCenter) {
                            add(
                                SmartSuggestedAction(
                                    id = "phone_wa",
                                    label = "WhatsApp",
                                    icon = SmartActionIcon.WHATSAPP,
                                    command = SmartActionCommand.OpenWhatsApp(dialable)
                                )
                            )
                            add(
                                SmartSuggestedAction(
                                    id = "phone_tg",
                                    label = "Telegram",
                                    icon = SmartActionIcon.TELEGRAM,
                                    command = SmartActionCommand.OpenTelegram(dialable)
                                )
                            )
                        }
                    }
                }
            }
            if (matchedContact != null) {
                add(
                    SmartSuggestedAction(
                        id = "phone_contact_card",
                        label = "Kişi Kartı",
                        icon = SmartActionIcon.CONTACT_CARD,
                        command = SmartActionCommand.ViewContact(matchedContact)
                    )
                )
            } else if (!isEmergency) {
                add(
                    SmartSuggestedAction(
                        id = "phone_add_contact",
                        label = "Rehbere Ekle",
                        icon = SmartActionIcon.ADD_CONTACT,
                        command = SmartActionCommand.InsertContact(phone = formatted)
                    )
                )
            }
            add(
                SmartSuggestedAction(
                    id = "phone_copy",
                    label = "Kopyala",
                    icon = SmartActionIcon.COPY,
                    command = SmartActionCommand.CopyText(formatted, "Numara kopyalandı: $formatted")
                )
            )
            add(
                SmartSuggestedAction(
                    id = "phone_qr",
                    label = "QR",
                    icon = SmartActionIcon.QR,
                    command = SmartActionCommand.ShowQr(matchedContact?.displayName ?: formatted, "tel:$dialable")
                )
            )
        }

        return SmartContextSuggestion(
            kind = SmartEntityKind.PHONE_NUMBER,
            title = formatted,
            subtitle = subtitle,
            statusChip = if (matchedContact != null) "Kayıtlı Kişi" else regionTag,
            actions = actions
        )
    }

    private fun mapQuickActionIcon(action: CustomQuickAction): SmartActionIcon {
        val tpl = action.uriTemplate.lowercase()
        return when {
            tpl.contains("wa.me") || tpl.contains("whatsapp") -> SmartActionIcon.WHATSAPP
            tpl.contains("t.me") || tpl.contains("tg:") -> SmartActionIcon.TELEGRAM
            tpl.startsWith("sms:") || action.iconKey.equals("sms", ignoreCase = true) -> SmartActionIcon.SMS
            tpl.startsWith("tel:") || action.iconKey.equals("call", ignoreCase = true) -> SmartActionIcon.CALL
            tpl.startsWith("mailto:") || action.iconKey.equals("email", ignoreCase = true) -> SmartActionIcon.EMAIL
            tpl.startsWith("zar://copy/") || action.iconKey.equals("copy", ignoreCase = true) -> SmartActionIcon.COPY
            tpl.startsWith("zar://qr/") || action.iconKey.equals("qr", ignoreCase = true) -> SmartActionIcon.QR
            action.iconKey.equals("chat", ignoreCase = true) -> SmartActionIcon.SMS
            action.iconKey.equals("send", ignoreCase = true) -> SmartActionIcon.TELEGRAM
            else -> SmartActionIcon.OPEN_URL
        }
    }

    private fun formatPhoneNumber(dialable: String): String {
        val digits = dialable.filter { it.isDigit() }
        return when {
            digits.startsWith("90") && digits.length == 12 ->
                "+90 ${digits.substring(2, 5)} ${digits.substring(5, 8)} ${digits.substring(8, 10)} ${digits.substring(10, 12)}"
            digits.startsWith("0") && digits.length == 11 ->
                "${digits.substring(0, 4)} ${digits.substring(4, 7)} ${digits.substring(7, 9)} ${digits.substring(9, 11)}"
            digits.startsWith("5") && digits.length == 10 ->
                "0${digits.substring(0, 3)} ${digits.substring(3, 6)} ${digits.substring(6, 8)} ${digits.substring(8, 10)}"
            digits.startsWith("444") && digits.length == 7 ->
                "444 ${digits.substring(3, 4)} ${digits.substring(4, 7)}"
            else -> dialable
        }
    }

    private fun inferPhoneRegionTag(dialable: String, isEmergency: Boolean, isCallCenter: Boolean): String {
        val digits = dialable.filter { it.isDigit() }
        return when {
            isEmergency -> "Acil Hat"
            isCallCenter -> "Çağrı Merkezi"
            digits.startsWith("905") || (digits.startsWith("05") && digits.length == 11) || (digits.startsWith("5") && digits.length == 10) -> "TR Mobil"
            digits.startsWith("90") || (digits.startsWith("0") && digits.length == 11) -> "TR Sabit Hat"
            dialable.startsWith("+") -> "Uluslararası"
            else -> "Telefon"
        }
    }

    // 2. Email Detection
    private fun detectEmail(input: String, contacts: List<ContactEntry>): SmartContextSuggestion? {
        val match = emailRegex.matchEntire(input) ?: return null
        val address = match.groupValues[1]
        val subject = match.groupValues[2].trim()
        val matchedContact = contacts.firstOrNull { c -> c.emails.any { it.equals(address, ignoreCase = true) } }

        val actions = buildList {
            add(
                SmartSuggestedAction(
                    id = "email_send",
                    label = "E-posta Gönder",
                    icon = SmartActionIcon.EMAIL,
                    isPrimary = true,
                    command = SmartActionCommand.SendEmail(address, subject)
                )
            )
            if (matchedContact != null) {
                add(
                    SmartSuggestedAction(
                        id = "email_card",
                        label = "Kişi Kartı",
                        icon = SmartActionIcon.CONTACT_CARD,
                        command = SmartActionCommand.ViewContact(matchedContact)
                    )
                )
            } else {
                add(
                    SmartSuggestedAction(
                        id = "email_add",
                        label = "Rehbere Ekle",
                        icon = SmartActionIcon.ADD_CONTACT,
                        command = SmartActionCommand.InsertContact(email = address)
                    )
                )
            }
            add(
                SmartSuggestedAction(
                    id = "email_copy",
                    label = "Kopyala",
                    icon = SmartActionIcon.COPY,
                    command = SmartActionCommand.CopyText(address, "E-posta kopyalandı: $address")
                )
            )
            add(
                SmartSuggestedAction(
                    id = "email_qr",
                    label = "QR",
                    icon = SmartActionIcon.QR,
                    command = SmartActionCommand.ShowQr(address, "mailto:$address")
                )
            )
            add(
                SmartSuggestedAction(
                    id = "email_note",
                    label = "Nota Kaydet",
                    icon = SmartActionIcon.SAVE_NOTE,
                    command = SmartActionCommand.SaveNote(if (subject.isNotBlank()) "$address — $subject" else address)
                )
            )
        }

        return SmartContextSuggestion(
            kind = SmartEntityKind.EMAIL_ADDRESS,
            title = address,
            subtitle = when {
                matchedContact != null && subject.isNotBlank() -> "Rehberde: ${matchedContact.displayName} · Konu: $subject"
                matchedContact != null -> "Rehberde: ${matchedContact.displayName}"
                subject.isNotBlank() -> "Konu: $subject"
                else -> "Hızlı e-posta veya rehber kaydı"
            },
            statusChip = if (matchedContact != null) "Kayıtlı Kişi" else address.substringAfter('@'),
            actions = actions
        )
    }

    // 3. IBAN Detection with ISO 7064 Mod-97 Checksum & TR Bank Recognition
    private fun detectIban(input: String): SmartContextSuggestion? {
        val compact = input.replace(" ", "").replace("-", "").uppercase(Locale.US)
        if (!ibanCleanRegex.matches(compact)) return null
        if (compact.startsWith("TR") && compact.length != 26) return null

        val isValid = validateIbanMod97(compact)
        val formatted = compact.chunked(4).joinToString(" ")
        val bankName = if (compact.startsWith("TR") && compact.length == 26) {
            trBankCodes[compact.substring(4, 9)] ?: "Türkiye IBAN"
        } else {
            "${compact.take(2)} IBAN"
        }

        return SmartContextSuggestion(
            kind = SmartEntityKind.IBAN,
            title = formatted,
            subtitle = if (isValid) "$bankName · Mod-97 doğrulandı" else "$bankName · Kontrol hanesi hatalı görünüyor",
            statusChip = if (isValid) "Geçerli ✓" else "Kontrol Et ⚠",
            isWarningStatus = !isValid,
            actions = listOf(
                SmartSuggestedAction(
                    id = "iban_copy",
                    label = "IBAN Kopyala",
                    icon = SmartActionIcon.COPY,
                    isPrimary = true,
                    command = SmartActionCommand.CopyText(formatted, "IBAN kopyalandı")
                ),
                SmartSuggestedAction(
                    id = "iban_share",
                    label = "Paylaş",
                    icon = SmartActionIcon.SHARE,
                    command = SmartActionCommand.ShareText(formatted, "IBAN")
                ),
                SmartSuggestedAction(
                    id = "iban_qr",
                    label = "QR",
                    icon = SmartActionIcon.QR,
                    command = SmartActionCommand.ShowQr(bankName, compact)
                ),
                SmartSuggestedAction(
                    id = "iban_note",
                    label = "Nota Kaydet",
                    icon = SmartActionIcon.SAVE_NOTE,
                    command = SmartActionCommand.SaveNote("$bankName: $formatted")
                )
            )
        )
    }

    internal fun validateIbanMod97(compactIban: String): Boolean {
        if (compactIban.length < 15) return false
        val rearranged = compactIban.substring(4) + compactIban.substring(0, 4)
        val numeric = buildString(rearranged.length * 2) {
            for (ch in rearranged) {
                when {
                    ch in '0'..'9' -> append(ch)
                    ch in 'A'..'Z' -> append(ch - 'A' + 10)
                    else -> return false
                }
            }
        }
        return runCatching {
            BigInteger(numeric).mod(BigInteger.valueOf(97L)) == BigInteger.ONE
        }.getOrDefault(false)
    }

    // 4. Local LAN IP / Router / Dev Server
    private fun detectLocalIp(input: String): SmartContextSuggestion? {
        val match = localIpRegex.matchEntire(input) ?: return null
        val host = match.groupValues[1]
        val httpUrl = "http://$host"
        val httpsUrl = "https://$host"

        return SmartContextSuggestion(
            kind = SmartEntityKind.LOCAL_IP,
            title = host,
            subtitle = "Yerel ağ cihazı, modem veya geliştirme sunucusu",
            statusChip = "LAN IP",
            actions = listOf(
                SmartSuggestedAction(
                    id = "ip_http",
                    label = "HTTP Aç",
                    icon = SmartActionIcon.OPEN_URL,
                    isPrimary = true,
                    command = SmartActionCommand.OpenUrl(httpUrl)
                ),
                SmartSuggestedAction(
                    id = "ip_https",
                    label = "HTTPS Aç",
                    icon = SmartActionIcon.OPEN_URL,
                    command = SmartActionCommand.OpenUrl(httpsUrl)
                ),
                SmartSuggestedAction(
                    id = "ip_qr",
                    label = "QR",
                    icon = SmartActionIcon.QR,
                    command = SmartActionCommand.ShowQr("Yerel Adres", httpUrl)
                ),
                SmartSuggestedAction(
                    id = "ip_copy",
                    label = "Kopyala",
                    icon = SmartActionIcon.COPY,
                    command = SmartActionCommand.CopyText(httpUrl, "Adres kopyalandı: $httpUrl")
                )
            )
        )
    }

    // 5. GPS Coordinates
    private fun detectCoordinates(input: String): SmartContextSuggestion? {
        val match = coordsRegex.matchEntire(input) ?: return null
        val lat = match.groupValues[1].toDoubleOrNull() ?: return null
        val lng = match.groupValues[2].toDoubleOrNull() ?: return null
        if (lat !in -90.0..90.0 || lng !in -180.0..180.0) return null

        val coordLabel = String.format(Locale.US, "%.5f, %.5f", lat, lng)
        val geoUri = "geo:$lat,$lng?q=$lat,$lng"
        val navUri = "google.navigation:q=$lat,$lng"
        val mapsShareUrl = "https://maps.google.com/?q=$lat,$lng"

        return SmartContextSuggestion(
            kind = SmartEntityKind.COORDINATES,
            title = coordLabel,
            subtitle = "Enlem / Boylam koordinatı",
            statusChip = "GPS",
            actions = listOf(
                SmartSuggestedAction(
                    id = "coord_map",
                    label = "Haritada Aç",
                    icon = SmartActionIcon.MAP,
                    isPrimary = true,
                    command = SmartActionCommand.OpenUrl(geoUri)
                ),
                SmartSuggestedAction(
                    id = "coord_nav",
                    label = "Yol Tarifi",
                    icon = SmartActionIcon.NAVIGATE,
                    command = SmartActionCommand.OpenUrl(navUri)
                ),
                SmartSuggestedAction(
                    id = "coord_share",
                    label = "Paylaş",
                    icon = SmartActionIcon.SHARE,
                    command = SmartActionCommand.ShareText(mapsShareUrl, "GPS Konumu")
                ),
                SmartSuggestedAction(
                    id = "coord_qr",
                    label = "QR",
                    icon = SmartActionIcon.QR,
                    command = SmartActionCommand.ShowQr("Konum", mapsShareUrl)
                ),
                SmartSuggestedAction(
                    id = "coord_copy",
                    label = "Kopyala",
                    icon = SmartActionIcon.COPY,
                    command = SmartActionCommand.CopyText(coordLabel, "Koordinat kopyalandı")
                )
            )
        )
    }

    // 6. Web URL or Domain
    private fun detectUrlOrDomain(input: String): SmartContextSuggestion? {
        if (input.contains(' ')) return null
        val fullUrl = when {
            explicitUrlRegex.matches(input) -> input
            bareDomainRegex.matches(input) -> "https://$input"
            else -> return null
        }
        val host = fullUrl.substringAfter("://").substringBefore('/')

        return SmartContextSuggestion(
            kind = SmartEntityKind.URL_OR_DOMAIN,
            title = host,
            subtitle = fullUrl,
            statusChip = if (fullUrl.startsWith("https://", ignoreCase = true)) "HTTPS" else "HTTP",
            actions = listOf(
                SmartSuggestedAction(
                    id = "url_open",
                    label = "Tarayıcıda Aç",
                    icon = SmartActionIcon.OPEN_URL,
                    isPrimary = true,
                    command = SmartActionCommand.OpenUrl(fullUrl)
                ),
                SmartSuggestedAction(
                    id = "url_qr",
                    label = "QR",
                    icon = SmartActionIcon.QR,
                    command = SmartActionCommand.ShowQr(host, fullUrl)
                ),
                SmartSuggestedAction(
                    id = "url_share",
                    label = "Paylaş",
                    icon = SmartActionIcon.SHARE,
                    command = SmartActionCommand.ShareText(fullUrl, host)
                ),
                SmartSuggestedAction(
                    id = "url_copy",
                    label = "Kopyala",
                    icon = SmartActionIcon.COPY,
                    command = SmartActionCommand.CopyText(fullUrl, "Bağlantı kopyalandı")
                ),
                SmartSuggestedAction(
                    id = "url_note",
                    label = "Nota Kaydet",
                    icon = SmartActionIcon.SAVE_NOTE,
                    command = SmartActionCommand.SaveNote(fullUrl)
                )
            )
        )
    }

    // 7. Social / Messaging Handle (@username)
    private fun detectSocialHandle(input: String): SmartContextSuggestion? {
        val match = handleRegex.matchEntire(input) ?: return null
        val handle = match.groupValues[1]

        return SmartContextSuggestion(
            kind = SmartEntityKind.SOCIAL_HANDLE,
            title = "@$handle",
            subtitle = "Telegram, X, Instagram veya GitHub profili",
            statusChip = "Profil",
            actions = listOf(
                SmartSuggestedAction(
                    id = "handle_tg",
                    label = "Telegram",
                    icon = SmartActionIcon.TELEGRAM,
                    isPrimary = true,
                    command = SmartActionCommand.OpenTelegram("@$handle")
                ),
                SmartSuggestedAction(
                    id = "handle_x",
                    label = "X / Twitter",
                    icon = SmartActionIcon.OPEN_URL,
                    command = SmartActionCommand.OpenUrl("https://x.com/$handle")
                ),
                SmartSuggestedAction(
                    id = "handle_ig",
                    label = "Instagram",
                    icon = SmartActionIcon.OPEN_URL,
                    command = SmartActionCommand.OpenUrl("https://instagram.com/$handle")
                ),
                SmartSuggestedAction(
                    id = "handle_gh",
                    label = "GitHub",
                    icon = SmartActionIcon.OPEN_URL,
                    command = SmartActionCommand.OpenUrl("https://github.com/$handle")
                ),
                SmartSuggestedAction(
                    id = "handle_copy",
                    label = "Kopyala",
                    icon = SmartActionIcon.COPY,
                    command = SmartActionCommand.CopyText("@$handle", "@$handle kopyalandı")
                )
            )
        )
    }

    // 8. Android Package ID (e.g. com.whatsapp)
    private fun detectAndroidPackage(input: String, installedApps: List<InstalledApp>): SmartContextSuggestion? {
        val match = packageIdRegex.matchEntire(input) ?: return null
        val pkg = match.groupValues[1]
        // Avoid matching normal website domains like www.example.com
        if (pkg.startsWith("www.")) return null
        val installed = installedApps.firstOrNull { it.packageName == pkg }

        val actions = buildList {
            if (installed != null) {
                add(
                    SmartSuggestedAction(
                        id = "pkg_open",
                        label = "${installed.label} Aç",
                        icon = SmartActionIcon.APP_OPEN,
                        isPrimary = true,
                        command = SmartActionCommand.LaunchPackage(pkg)
                    )
                )
                add(
                    SmartSuggestedAction(
                        id = "pkg_info",
                        label = "Sistem Bilgisi",
                        icon = SmartActionIcon.APP_INFO,
                        command = SmartActionCommand.OpenAppInfo(pkg)
                    )
                )
            }
            add(
                SmartSuggestedAction(
                    id = "pkg_store",
                    label = "Play Store",
                    icon = SmartActionIcon.PLAY_STORE,
                    isPrimary = installed == null,
                    command = SmartActionCommand.OpenPlayStore(pkg, isExactPackage = true)
                )
            )
            add(
                SmartSuggestedAction(
                    id = "pkg_copy",
                    label = "Kopyala",
                    icon = SmartActionIcon.COPY,
                    command = SmartActionCommand.CopyText(pkg, "Paket adı kopyalandı")
                )
            )
        }

        return SmartContextSuggestion(
            kind = SmartEntityKind.ANDROID_PACKAGE,
            title = installed?.label ?: pkg,
            subtitle = if (installed != null) "$pkg · Cihazda kurulu" else "Android uygulama paketi",
            statusChip = if (installed != null) "Kurulu" else "Play Store",
            actions = actions
        )
    }

    // 9. Time / Alarm / Calendar (e.g. "07:30", "14:45 toplantı", "yarın 09:00 doktor")
    private fun detectTimeAlarm(input: String): SmartContextSuggestion? {
        val match = timeAlarmRegex.matchEntire(input) ?: return null
        val dayPrefix = match.groupValues[1].lowercase(Locale.getDefault())
        val hour = match.groupValues[2].toIntOrNull() ?: return null
        val minute = match.groupValues[3].toIntOrNull() ?: return null
        val label = match.groupValues[4].trim()
        val isTomorrow = dayPrefix == "yarın" || dayPrefix == "yarin" || dayPrefix == "tomorrow"
        val formattedTime = String.format(Locale.US, "%02d:%02d", hour, minute)

        val actions = buildList {
            if (isTomorrow && label.isNotBlank()) {
                add(
                    SmartSuggestedAction(
                        id = "time_cal",
                        label = "Yarına Takvim Ekle",
                        icon = SmartActionIcon.CALENDAR,
                        isPrimary = true,
                        command = SmartActionCommand.CreateCalendarEvent(label, tomorrow = true, hour = hour, minute = minute)
                    )
                )
                add(
                    SmartSuggestedAction(
                        id = "time_alarm",
                        label = "Alarm Kur ($formattedTime)",
                        icon = SmartActionIcon.ALARM,
                        command = SmartActionCommand.SetAlarm(hour, minute, label)
                    )
                )
            } else {
                add(
                    SmartSuggestedAction(
                        id = "time_alarm",
                        label = "Alarm Kur ($formattedTime)",
                        icon = SmartActionIcon.ALARM,
                        isPrimary = true,
                        command = SmartActionCommand.SetAlarm(hour, minute, label)
                    )
                )
                add(
                    SmartSuggestedAction(
                        id = "time_cal",
                        label = "Takvime Ekle",
                        icon = SmartActionIcon.CALENDAR,
                        command = SmartActionCommand.CreateCalendarEvent(
                            title = label.ifBlank { "Etkinlik ($formattedTime)" },
                            tomorrow = isTomorrow,
                            hour = hour,
                            minute = minute
                        )
                    )
                )
            }
            add(
                SmartSuggestedAction(
                    id = "time_note",
                    label = "Nota Kaydet",
                    icon = SmartActionIcon.SAVE_NOTE,
                    command = SmartActionCommand.SaveNote(input)
                )
            )
        }

        return SmartContextSuggestion(
            kind = SmartEntityKind.TIME_ALARM,
            title = if (label.isNotBlank()) "$formattedTime · $label" else formattedTime,
            subtitle = if (isTomorrow) "Yarın için alarm veya takvim etkinliği" else "Hızlı alarm veya takvim etkinliği",
            statusChip = if (isTomorrow) "Yarın" else "Saat",
            actions = actions
        )
    }

    // 10. Duration / Countdown Timer (e.g. "15 dk", "15dk çay", "1s 30dk", "90 sn")
    private fun detectDurationTimer(input: String): SmartContextSuggestion? {
        val match = durationTimerRegex.matchEntire(input) ?: return null
        val hours = match.groupValues[1].toIntOrNull() ?: 0
        val minutes = match.groupValues[2].toIntOrNull() ?: 0
        val seconds = match.groupValues[3].toIntOrNull() ?: 0
        val label = match.groupValues[4].trim()

        val totalSeconds = hours * 3600 + minutes * 60 + seconds
        if (totalSeconds <= 0) return null

        val humanDuration = buildList {
            if (hours > 0) add("$hours sa")
            if (minutes > 0) add("$minutes dk")
            if (seconds > 0) add("$seconds sn")
        }.joinToString(" ")

        return SmartContextSuggestion(
            kind = SmartEntityKind.DURATION_TIMER,
            title = if (label.isNotBlank()) "$humanDuration · $label" else humanDuration,
            subtitle = "Geri sayım zamanlayıcısı başlat",
            statusChip = "Sayaç",
            actions = listOf(
                SmartSuggestedAction(
                    id = "timer_start",
                    label = "Sayaç Başlat",
                    icon = SmartActionIcon.TIMER,
                    isPrimary = true,
                    command = SmartActionCommand.SetTimer(totalSeconds, label)
                ),
                SmartSuggestedAction(
                    id = "timer_note",
                    label = "Nota Kaydet",
                    icon = SmartActionIcon.SAVE_NOTE,
                    command = SmartActionCommand.SaveNote(input)
                )
            )
        )
    }

    // 11. Color Code Detection (HEX / RGB with live swatch + WCAG contrast!)
    private fun detectHexOrRgbColor(input: String): SmartContextSuggestion? {
        var r = 0
        var g = 0
        var b = 0
        var a = 255

        val hexMatch = hexColorRegex.matchEntire(input)
        val rgbMatch = rgbColorRegex.matchEntire(input)
        when {
            hexMatch != null -> {
                val hex = hexMatch.groupValues[1]
                when (hex.length) {
                    3 -> {
                        r = "${hex[0]}${hex[0]}".toInt(16)
                        g = "${hex[1]}${hex[1]}".toInt(16)
                        b = "${hex[2]}${hex[2]}".toInt(16)
                    }
                    6 -> {
                        r = hex.substring(0, 2).toInt(16)
                        g = hex.substring(2, 4).toInt(16)
                        b = hex.substring(4, 6).toInt(16)
                    }
                    8 -> {
                        a = hex.substring(0, 2).toInt(16)
                        r = hex.substring(2, 4).toInt(16)
                        g = hex.substring(4, 6).toInt(16)
                        b = hex.substring(6, 8).toInt(16)
                    }
                    else -> return null
                }
            }
            rgbMatch != null -> {
                r = rgbMatch.groupValues[1].toIntOrNull() ?: return null
                g = rgbMatch.groupValues[2].toIntOrNull() ?: return null
                b = rgbMatch.groupValues[3].toIntOrNull() ?: return null
                if (r !in 0..255 || g !in 0..255 || b !in 0..255) return null
            }
            else -> return null
        }

        val argb = ((a.toLong() and 0xFF) shl 24) or
            ((r.toLong() and 0xFF) shl 16) or
            ((g.toLong() and 0xFF) shl 8) or
            (b.toLong() and 0xFF)
        val canonicalHex = String.format(Locale.US, "#%02X%02X%02X", r, g, b)
        val rgbString = "rgb($r, $g, $b)"
        val luma = 0.2126 * r + 0.7152 * g + 0.0722 * b
        val contrastTone = if (luma > 140.0) "Açık Ton" else "Koyu Ton"

        return SmartContextSuggestion(
            kind = SmartEntityKind.COLOR_CODE,
            title = canonicalHex,
            subtitle = "$rgbString · $contrastTone",
            statusChip = contrastTone,
            previewColorArgb = argb,
            actions = listOf(
                SmartSuggestedAction(
                    id = "color_copy_hex",
                    label = "HEX Kopyala",
                    icon = SmartActionIcon.COPY,
                    isPrimary = true,
                    command = SmartActionCommand.CopyText(canonicalHex, "Renk kopyalandı: $canonicalHex")
                ),
                SmartSuggestedAction(
                    id = "color_copy_rgb",
                    label = "RGB Kopyala",
                    icon = SmartActionIcon.COPY,
                    command = SmartActionCommand.CopyText(rgbString, "RGB kopyalandı: $rgbString")
                ),
                SmartSuggestedAction(
                    id = "color_note",
                    label = "Nota Kaydet",
                    icon = SmartActionIcon.SAVE_NOTE,
                    command = SmartActionCommand.SaveNote("$canonicalHex ($rgbString)")
                )
            )
        )
    }

    // 12. Natural Translate Intent ("çevir ephemeral", "translate merhaba")
    private fun detectTranslateIntent(input: String): SmartContextSuggestion? {
        val match = translatePrefixRegex.matchEntire(input) ?: return null
        val text = match.groupValues[1].trim()
        if (text.isBlank()) return null

        return SmartContextSuggestion(
            kind = SmartEntityKind.TRANSLATE_INTENT,
            title = "“$text”",
            subtitle = "Anında çeviri veya sözlük araması",
            statusChip = "Çeviri",
            actions = listOf(
                SmartSuggestedAction(
                    id = "tr_to_tr",
                    label = "Türkçeye Çevir",
                    icon = SmartActionIcon.TRANSLATE,
                    isPrimary = true,
                    command = SmartActionCommand.OpenWebSearch(WebKindFacet.TRANSLATE, text)
                ),
                SmartSuggestedAction(
                    id = "tr_to_en",
                    label = "İngilizceye Çevir",
                    icon = SmartActionIcon.TRANSLATE,
                    command = SmartActionCommand.OpenWebSearch(WebKindFacet.TRANSLATE_EN, text)
                ),
                SmartSuggestedAction(
                    id = "tr_dict",
                    label = "TDK Sözlük",
                    icon = SmartActionIcon.SEARCH,
                    command = SmartActionCommand.OpenWebSearch(WebKindFacet.DICTIONARY, text)
                )
            )
        )
    }

    // 13. Natural Map / Navigation Intent ("yol tarifi kadıköy", "nerede galata kulesi")
    private fun detectMapNavigation(input: String): SmartContextSuggestion? {
        val match = routePrefixRegex.matchEntire(input) ?: return null
        val place = match.groupValues[1].trim()
        if (place.isBlank()) return null
        val prefersNav = input.lowercase(Locale.getDefault()).let {
            it.startsWith("yol") || it.startsWith("rota") || it.startsWith("nav") || it.startsWith("dir")
        }

        return SmartContextSuggestion(
            kind = SmartEntityKind.MAP_NAVIGATION,
            title = place,
            subtitle = "Harita ve navigasyon önerisi",
            statusChip = "Konum",
            actions = listOf(
                SmartSuggestedAction(
                    id = "nav_go",
                    label = "Yol Tarifi",
                    icon = SmartActionIcon.NAVIGATE,
                    isPrimary = prefersNav,
                    command = SmartActionCommand.OpenWebSearch(WebKindFacet.NAVIGATE, place)
                ),
                SmartSuggestedAction(
                    id = "nav_map",
                    label = "Haritada Göster",
                    icon = SmartActionIcon.MAP,
                    isPrimary = !prefersNav,
                    command = SmartActionCommand.OpenWebSearch(WebKindFacet.MAP, place)
                ),
                SmartSuggestedAction(
                    id = "nav_web",
                    label = "Web'de Ara",
                    icon = SmartActionIcon.SEARCH,
                    command = SmartActionCommand.OpenWebSearch(WebKindFacet.SEARCH, place)
                )
            )
        )
    }

    // 14. Natural Quick Note / Reminder ("not: süt al", "hatırlat fatura öde")
    private fun detectQuickNote(input: String): SmartContextSuggestion? {
        val match = notePrefixRegex.matchEntire(input) ?: return null
        val noteBody = match.groupValues[1].trim()
        if (noteBody.isBlank()) return null

        return SmartContextSuggestion(
            kind = SmartEntityKind.QUICK_NOTE,
            title = noteBody,
            subtitle = "Hızlı not veya takvim hatırlatıcısı",
            statusChip = "Not",
            actions = listOf(
                SmartSuggestedAction(
                    id = "note_save",
                    label = "Nota Kaydet",
                    icon = SmartActionIcon.SAVE_NOTE,
                    isPrimary = true,
                    command = SmartActionCommand.SaveNote(noteBody)
                ),
                SmartSuggestedAction(
                    id = "note_cal",
                    label = "Takvime Ekle",
                    icon = SmartActionIcon.CALENDAR,
                    command = SmartActionCommand.CreateCalendarEvent(noteBody, tomorrow = false, hour = null, minute = null)
                ),
                SmartSuggestedAction(
                    id = "note_copy",
                    label = "Kopyala",
                    icon = SmartActionIcon.COPY,
                    command = SmartActionCommand.CopyText(noteBody, "Not kopyalandı")
                )
            )
        )
    }
}
