package com.example.system

import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import org.json.JSONArray
import org.json.JSONObject

enum class QuickActionTarget(val label: String) {
    CONTACT("Kişi"),
    FILE("Dosya"),
    APP("Uygulama")
}

/**
 * Decoupled, user-extensible micro-action attached to Contact, File, or App cards.
 * Eliminates hardcoded app coupling (e.g. WhatsApp is simply a default toggleable/editable template)
 * and lets users attach ANY URI scheme / deep link or built-in Zar action accepting placeholders:
 * - CONTACT: {phone} (digits only), {raw_phone}, {name}, {email}
 * - FILE:    zar://file/pin | zar://file/wifi | zar://file/share | zar://file/copy_name | {file_name} | {uri}
 * - APP:     zar://app/info | zar://app/copy_pkg | zar://app/uninstall | {pkg} | {name}
 */
@Immutable
data class CustomQuickAction(
    val id: String,
    val target: QuickActionTarget,
    val label: String,
    val iconKey: String,
    val uriTemplate: String,
    val enabled: Boolean = true,
    val isBuiltIn: Boolean = false
) {
    fun resolveTemplate(vars: Map<String, String>): String {
        var out = uriTemplate
        vars.forEach { (k, v) ->
            out = out.replace("{$k}", v)
        }
        return out
    }

    companion object {
        fun defaultActions(): List<CustomQuickAction> = listOf(
            // Contact defaults (WhatsApp is default ON, fully toggleable/removable, zero hardcoding)
            CustomQuickAction(
                id = "contact_wa",
                target = QuickActionTarget.CONTACT,
                label = "WhatsApp",
                iconKey = "chat",
                uriTemplate = "https://wa.me/{phone}",
                enabled = true,
                isBuiltIn = true
            ),
            CustomQuickAction(
                id = "contact_sms",
                target = QuickActionTarget.CONTACT,
                label = "SMS",
                iconKey = "sms",
                uriTemplate = "sms:{raw_phone}",
                enabled = true,
                isBuiltIn = true
            ),
            CustomQuickAction(
                id = "contact_tg",
                target = QuickActionTarget.CONTACT,
                label = "Telegram",
                iconKey = "send",
                uriTemplate = "https://t.me/+{phone}",
                enabled = true,
                isBuiltIn = true
            ),
            CustomQuickAction(
                id = "contact_copy",
                target = QuickActionTarget.CONTACT,
                label = "Kopyala",
                iconKey = "copy",
                uriTemplate = "zar://copy/{raw_phone}",
                enabled = false,
                isBuiltIn = true
            ),
            CustomQuickAction(
                id = "contact_signal",
                target = QuickActionTarget.CONTACT,
                label = "Signal",
                iconKey = "chat",
                uriTemplate = "https://signal.me/#p/+{phone}",
                enabled = false,
                isBuiltIn = true
            ),
            CustomQuickAction(
                id = "contact_email",
                target = QuickActionTarget.CONTACT,
                label = "E-posta",
                iconKey = "email",
                uriTemplate = "mailto:{email}",
                enabled = false,
                isBuiltIn = true
            ),
            CustomQuickAction(
                id = "contact_qr",
                target = QuickActionTarget.CONTACT,
                label = "QR",
                iconKey = "qr",
                uriTemplate = "zar://qr/{name}|{raw_phone}",
                enabled = false,
                isBuiltIn = true
            ),
            CustomQuickAction(
                id = "contact_call",
                target = QuickActionTarget.CONTACT,
                label = "Ara",
                iconKey = "call",
                uriTemplate = "tel:{raw_phone}",
                enabled = false,
                isBuiltIn = true
            ),
            // File ergonomic micro-actions
            CustomQuickAction(
                id = "file_pin",
                target = QuickActionTarget.FILE,
                label = "Sabitle",
                iconKey = "pin",
                uriTemplate = "zar://file/pin",
                enabled = true,
                isBuiltIn = true
            ),
            CustomQuickAction(
                id = "file_wifi",
                target = QuickActionTarget.FILE,
                label = "Wi-Fi",
                iconKey = "wifi",
                uriTemplate = "zar://file/wifi",
                enabled = false,
                isBuiltIn = true
            ),
            CustomQuickAction(
                id = "file_share",
                target = QuickActionTarget.FILE,
                label = "Paylaş",
                iconKey = "share",
                uriTemplate = "zar://file/share",
                enabled = false,
                isBuiltIn = true
            ),
            CustomQuickAction(
                id = "file_copy_name",
                target = QuickActionTarget.FILE,
                label = "Ad Kopyala",
                iconKey = "copy",
                uriTemplate = "zar://file/copy_name",
                enabled = false,
                isBuiltIn = true
            ),
            // App ergonomic micro-actions
            CustomQuickAction(
                id = "app_info",
                target = QuickActionTarget.APP,
                label = "Bilgi",
                iconKey = "info",
                uriTemplate = "zar://app/info",
                enabled = true,
                isBuiltIn = true
            ),
            CustomQuickAction(
                id = "app_copy_pkg",
                target = QuickActionTarget.APP,
                label = "Paket",
                iconKey = "copy",
                uriTemplate = "zar://app/copy_pkg",
                enabled = false,
                isBuiltIn = true
            ),
            CustomQuickAction(
                id = "app_uninstall",
                target = QuickActionTarget.APP,
                label = "Kaldır",
                iconKey = "delete",
                uriTemplate = "zar://app/uninstall",
                enabled = false,
                isBuiltIn = true
            )
        )

        fun encodeList(list: List<CustomQuickAction>): String {
            val arr = JSONArray()
            list.forEach { a ->
                arr.put(
                    JSONObject().apply {
                        put("id", a.id)
                        put("target", a.target.name)
                        put("label", a.label)
                        put("iconKey", a.iconKey)
                        put("uriTemplate", a.uriTemplate)
                        put("enabled", a.enabled)
                        put("isBuiltIn", a.isBuiltIn)
                    }
                )
            }
            return arr.toString()
        }

        fun decodeList(raw: String?): List<CustomQuickAction> {
            if (raw.isNullOrBlank()) return defaultActions()
            return runCatching {
                val arr = JSONArray(raw)
                val parsed = buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val targetName = o.optString("target", QuickActionTarget.CONTACT.name)
                        val target = QuickActionTarget.entries.firstOrNull { it.name == targetName }
                            ?: QuickActionTarget.CONTACT
                        val id = o.optString("id").takeIf { it.isNotBlank() } ?: "qa_$i"
                        val label = o.optString("label").takeIf { it.isNotBlank() } ?: continue
                        val uriTemplate = o.optString("uriTemplate").takeIf { it.isNotBlank() } ?: continue
                        add(
                            CustomQuickAction(
                                id = id,
                                target = target,
                                label = label,
                                iconKey = o.optString("iconKey", "bolt"),
                                uriTemplate = uriTemplate,
                                enabled = o.optBoolean("enabled", true),
                                isBuiltIn = o.optBoolean("isBuiltIn", false)
                            )
                        )
                    }
                }
                if (parsed.isEmpty()) defaultActions() else parsed
            }.getOrElse { defaultActions() }
        }
    }
}

fun quickActionIcon(iconKey: String): ImageVector = when (iconKey.lowercase()) {
    "chat" -> Icons.AutoMirrored.Filled.Chat
    "sms" -> Icons.Default.Sms
    "send" -> Icons.AutoMirrored.Filled.Send
    "call" -> Icons.Default.Call
    "email" -> Icons.Default.Email
    "copy" -> Icons.Default.ContentCopy
    "qr" -> Icons.Default.QrCode2
    "pin" -> Icons.Default.PushPin
    "wifi" -> Icons.Default.WifiTethering
    "share" -> Icons.Default.Share
    "info" -> Icons.Default.Info
    "delete" -> Icons.Default.DeleteOutline
    "open" -> Icons.AutoMirrored.Filled.OpenInNew
    "link" -> Icons.Default.Link
    else -> Icons.Default.Bolt
}

/**
 * Tasteful, instantly distinguishable semantic accent hues for Contact/File/App micro-actions
 * so multiple action icons (e.g. WhatsApp, SMS, Telegram, Signal, Call) never blur together.
 */
fun quickActionAccentColor(
    action: CustomQuickAction,
    isDark: Boolean,
    fallback: Color
): Color {
    val tpl = action.uriTemplate.lowercase()
    val lbl = action.label.lowercase()
    return when {
        tpl.contains("wa.me") || tpl.contains("whatsapp") || lbl.contains("whatsapp") ->
            if (isDark) Color(0xFF34D399) else Color(0xFF15803D)
        tpl.contains("t.me") || tpl.contains("tg:") || lbl.contains("telegram") ->
            if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7)
        tpl.contains("signal.me") || lbl.contains("signal") ->
            if (isDark) Color(0xFF60A5FA) else Color(0xFF2563EB)
        tpl.startsWith("sms:") || action.iconKey.equals("sms", ignoreCase = true) ->
            if (isDark) Color(0xFF818CF8) else Color(0xFF4F46E5)
        tpl.startsWith("tel:") || action.iconKey.equals("call", ignoreCase = true) ->
            if (isDark) Color(0xFF2DD4BF) else Color(0xFF0D9488)
        tpl.startsWith("mailto:") || action.iconKey.equals("email", ignoreCase = true) ->
            if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706)
        tpl.startsWith("zar://qr/") || action.iconKey.equals("qr", ignoreCase = true) ->
            if (isDark) Color(0xFFC084FC) else Color(0xFF7C3AED)
        tpl.startsWith("zar://copy/") || action.iconKey.equals("copy", ignoreCase = true) ->
            if (isDark) Color(0xFF94A3B8) else Color(0xFF475569)
        else -> fallback
    }
}

fun buildPhoneActionVars(
    rawPhone: String,
    name: String = "",
    email: String = "",
    message: String = ""
): Map<String, String> {
    val cleanRaw = rawPhone.trim()
    val digits = cleanRaw.filter { it.isDigit() }
    val normalizedDigits = when {
        digits.startsWith("00") -> digits.drop(2)
        digits.startsWith("0") && digits.length == 11 -> "90" + digits.drop(1)
        else -> digits
    }
    val trimmedMsg = message.trim()
    return mapOf(
        "phone" to normalizedDigits,
        "raw_phone" to cleanRaw,
        "e164" to if (normalizedDigits.isNotEmpty()) "+$normalizedDigits" else "",
        "name" to name,
        "name_enc" to Uri.encode(name),
        "email" to email,
        "message" to trimmedMsg,
        "message_enc" to Uri.encode(trimmedMsg)
    )
}

fun buildContactActionVars(contact: ContactEntry, message: String = ""): Map<String, String> {
    return buildPhoneActionVars(
        rawPhone = contact.primaryPhone.orEmpty(),
        name = contact.displayName,
        email = contact.primaryEmail.orEmpty(),
        message = message
    )
}

/**
 * Resolves a Contact custom quick-action template and automatically forwards a non-empty
 * message body for common messaging URI schemes when the template omitted {message}/{message_enc}.
 */
fun resolveContactActionUri(action: CustomQuickAction, vars: Map<String, String>): String {
    val resolved = action.resolveTemplate(vars).trim()
    val encodedMsg = vars["message_enc"].orEmpty()
    if (encodedMsg.isBlank() || action.uriTemplate.contains("{message")) {
        return resolved
    }
    val lower = resolved.lowercase()
    return when {
        lower.startsWith("https://wa.me/") || lower.startsWith("https://t.me/") -> {
            val sep = if ('?' in resolved) "&" else "?"
            "$resolved${sep}text=$encodedMsg"
        }
        lower.startsWith("sms:") -> {
            val sep = if ('?' in resolved) "&" else "?"
            "$resolved${sep}body=$encodedMsg"
        }
        else -> resolved
    }
}

