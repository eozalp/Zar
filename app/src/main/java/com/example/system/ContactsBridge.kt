package com.example.system

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import com.example.grammar.ContactFilterFacet
import com.example.grammar.ZarTokenizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
data class ContactPhone(
    val number: String,
    val typeLabel: String
)

@Immutable
data class ContactEntry(
    val id: String,
    val displayName: String,
    val normalizedName: String,
    val phones: List<ContactPhone>,
    val emails: List<String> = emptyList(),
    val isStarred: Boolean = false
) {
    val primaryPhone: String? get() = phones.firstOrNull()?.number
    val primaryEmail: String? get() = emails.firstOrNull()

    fun preferredPhone(filters: Set<ContactFilterFacet>): String? {
        if (ContactFilterFacet.MOBILE in filters) {
            phones.firstOrNull { it.typeLabel == "Mobil" }?.let { return it.number }
        }
        if (ContactFilterFacet.HOME in filters) {
            phones.firstOrNull { it.typeLabel == "Ev" }?.let { return it.number }
        }
        if (ContactFilterFacet.WORK in filters) {
            phones.firstOrNull { it.typeLabel == "İş" }?.let { return it.number }
        }
        return primaryPhone
    }

    fun toShareSummary(): String = buildString {
        appendLine(displayName)
        phones.forEach { appendLine("${it.typeLabel}: ${it.number}") }
        emails.forEach { appendLine("E-posta: $it") }
    }.trim()

    fun toMeCardPayload(): String = buildString {
        append("MECARD:N:").append(displayName).append(';')
        primaryPhone?.let { append("TEL:").append(it.filter { ch -> ch.isDigit() || ch == '+' }).append(';') }
        primaryEmail?.let { append("EMAIL:").append(it).append(';') }
        append(';')
    }
}

class ContactsBridge(private val context: Context) {

    fun hasPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun loadContacts(): List<ContactEntry> = withContext(Dispatchers.IO) {
        if (!hasPermission()) return@withContext emptyList()

        val phonesByContact = linkedMapOf<String, Triple<String, Boolean, MutableList<ContactPhone>>>()
        val emailsByContact = mutableMapOf<String, MutableList<String>>()

        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.TYPE,
                    ContactsContract.CommonDataKinds.Phone.STARRED
                ),
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY} ASC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val typeIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.TYPE)
                val starIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.STARRED)
                while (cursor.moveToNext()) {
                    val id = if (idIdx >= 0) cursor.getString(idIdx) ?: continue else continue
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx)?.trim().orEmpty() else ""
                    val rawNum = if (numIdx >= 0) cursor.getString(numIdx)?.trim().orEmpty() else ""
                    if (name.isBlank() || rawNum.isBlank()) continue
                    val type = if (typeIdx >= 0) cursor.getInt(typeIdx) else ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE
                    val starred = if (starIdx >= 0) cursor.getInt(starIdx) == 1 else false
                    val typeLabel = when (type) {
                        ContactsContract.CommonDataKinds.Phone.TYPE_HOME -> "Ev"
                        ContactsContract.CommonDataKinds.Phone.TYPE_WORK -> "İş"
                        ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE -> "Mobil"
                        else -> "Tel"
                    }
                    val entry = phonesByContact.getOrPut(id) { Triple(name, starred, mutableListOf()) }
                    val cleanKey = rawNum.filter { it.isDigit() || it == '+' }
                    if (entry.third.none { it.number.filter { c -> c.isDigit() || c == '+' } == cleanKey }) {
                        entry.third.add(ContactPhone(rawNum, typeLabel))
                    }
                }
            }
        }

        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Email.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Email.CONTACT_ID,
                    ContactsContract.CommonDataKinds.Email.ADDRESS
                ),
                null,
                null,
                null
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Email.CONTACT_ID)
                val addrIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Email.ADDRESS)
                while (cursor.moveToNext()) {
                    val id = if (idIdx >= 0) cursor.getString(idIdx) ?: continue else continue
                    val addr = if (addrIdx >= 0) cursor.getString(addrIdx)?.trim().orEmpty() else ""
                    if (addr.isNotBlank()) {
                        val list = emailsByContact.getOrPut(id) { mutableListOf() }
                        if (addr !in list) list.add(addr)
                    }
                }
            }
        }

        phonesByContact.entries.map { (id, triple) ->
            ContactEntry(
                id = id,
                displayName = triple.first,
                normalizedName = ZarTokenizer.normalize(triple.first),
                phones = triple.third,
                emails = emailsByContact[id].orEmpty(),
                isStarred = triple.second
            )
        }
    }

    fun hasCallPhonePermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED

    /**
     * Places a direct phone call immediately without opening the dialer pad when CALL_PHONE
     * is granted; otherwise safely falls back to ACTION_DIAL.
     */
    fun callDirectly(phoneNumber: String): Boolean {
        val clean = phoneNumber.trim()
        if (clean.isBlank()) return false
        if (hasCallPhonePermission()) {
            val placed = runCatching {
                val intent = Intent(Intent.ACTION_CALL, Uri.parse("tel:${Uri.encode(clean)}")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (placed) return true
        }
        return dial(clean)
    }

    fun dial(phoneNumber: String): Boolean = runCatching {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(phoneNumber)}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    fun sendSms(phoneNumber: String, body: String): Boolean = runCatching {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(phoneNumber)}")).apply {
            if (body.isNotBlank()) putExtra("sms_body", body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    fun openWhatsApp(phoneNumber: String, body: String): Boolean = runCatching {
        val digits = phoneNumber.filter { it.isDigit() }
        val normalizedPhone = if (digits.startsWith("0") && digits.length == 11) {
            "90${digits.drop(1)}"
        } else digits
        val url = buildString {
            append("https://wa.me/")
            append(normalizedPhone)
            if (body.isNotBlank()) {
                append("?text=")
                append(Uri.encode(body))
            }
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    fun openTelegram(phoneOrHandle: String, body: String): Boolean = runCatching {
        val trimmed = phoneOrHandle.trim()
        val url = if (trimmed.startsWith("@")) {
            "https://t.me/${trimmed.removePrefix("@")}"
        } else {
            val digits = trimmed.filter { it.isDigit() }
            val normalizedPhone = if (digits.startsWith("0") && digits.length == 11) {
                "+90${digits.drop(1)}"
            } else if (trimmed.startsWith("+")) {
                "+$digits"
            } else {
                "+$digits"
            }
            buildString {
                append("https://t.me/")
                append(Uri.encode(normalizedPhone))
                if (body.isNotBlank()) {
                    append("?text=")
                    append(Uri.encode(body))
                }
            }
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    fun sendEmail(address: String, subject: String, body: String = ""): Boolean = runCatching {
        val query = buildList {
            if (subject.isNotBlank()) add("subject=${Uri.encode(subject)}")
            if (body.isNotBlank()) add("body=${Uri.encode(body)}")
        }.joinToString("&")
        val uri = Uri.parse("mailto:${Uri.encode(address)}" + if (query.isNotBlank()) "?$query" else "")
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    fun viewContactCard(contact: ContactEntry): Boolean = runCatching {
        val contactId = contact.id.toLongOrNull() ?: return false
        val uri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId)
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    fun editContact(contact: ContactEntry): Boolean = runCatching {
        val contactId = contact.id.toLongOrNull() ?: return false
        val uri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId)
        val intent = Intent(Intent.ACTION_EDIT).apply {
            setDataAndType(uri, ContactsContract.Contacts.CONTENT_ITEM_TYPE)
            putExtra("finishActivityOnSaveCompleted", true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    fun insertContact(name: String, phone: String, email: String = ""): Boolean = runCatching {
        val intent = Intent(ContactsContract.Intents.Insert.ACTION).apply {
            type = ContactsContract.RawContacts.CONTENT_TYPE
            if (name.isNotBlank()) putExtra(ContactsContract.Intents.Insert.NAME, name)
            if (phone.isNotBlank()) putExtra(ContactsContract.Intents.Insert.PHONE, phone)
            if (email.isNotBlank()) putExtra(ContactsContract.Intents.Insert.EMAIL, email)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}
