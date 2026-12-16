package com.example.system

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.data.MountedFolderEntity

enum class ZarCapability {
    CONTACTS,
    DEFAULT_LAUNCHER,
    STORAGE_FOLDERS,
    DND_SILENT_POLICY,
    APP_SHORTCUTS_HOST
}

enum class CapabilityGrantState {
    GRANTED,
    NOT_REQUESTED,
    RATIONALE_NEEDED,
    PERMANENTLY_DENIED,
    SETTINGS_REQUIRED,
    REVOKED
}

data class CapabilityAuditItem(
    val capability: ZarCapability,
    val title: String,
    val commandsHint: String,
    val rationale: String,
    val state: CapabilityGrantState,
    val statusLabel: String,
    val actionLabel: String?,
    val isEssential: Boolean
) {
    val isGranted: Boolean get() = state == CapabilityGrantState.GRANTED
}

data class PermissionAuditSnapshot(
    val items: List<CapabilityAuditItem> = emptyList(),
    val grantedCount: Int = 0,
    val totalCount: Int = 0,
    val missingEssentialCount: Int = 0,
    val revokedFolderCount: Int = 0,
    val validFolderCount: Int = 0
) {
    val allGranted: Boolean get() = totalCount > 0 && grantedCount == totalCount
    val hasAnyMissing: Boolean get() = totalCount > grantedCount

    fun itemFor(capability: ZarCapability): CapabilityAuditItem? =
        items.firstOrNull { it.capability == capability }
}

/**
 * Play-compliant, lifecycle-aware Android permission and system-capability auditor.
 * Handles 4-state runtime permission tracking (granted, not asked, rationale needed,
 * permanently denied), RoleManager ROLE_HOME, SAF persisted URI liveness, DND ringer
 * policy access, and LauncherApps shortcut host status.
 */
class AndroidPermissionManager(private val context: Context) {

    fun isContactsGranted(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    fun isDefaultLauncher(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                return roleManager.isRoleHeld(RoleManager.ROLE_HOME)
            }
        }
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.resolveActivity(
                homeIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        return resolved?.activityInfo?.packageName == context.packageName
    }

    fun isDndPolicyGranted(): Boolean {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return false
        return nm.isNotificationPolicyAccessGranted
    }

    fun hasShortcutHostPermission(): Boolean {
        return runCatching {
            val launcherApps = context.getSystemService(LauncherApps::class.java)
            launcherApps?.hasShortcutHostPermission() == true
        }.getOrDefault(false)
    }

    fun auditAll(
        activity: Activity?,
        mountedFolders: List<MountedFolderEntity>,
        contactsAskedBefore: Boolean
    ): PermissionAuditSnapshot {
        val contactsItem = auditContacts(activity, contactsAskedBefore)
        val launcherItem = auditDefaultLauncher()
        val (storageItem, validFolders, revokedFolders) = auditStorageFolders(mountedFolders)
        val dndItem = auditDndPolicy()
        val shortcutsItem = auditShortcutHost()

        val items = listOf(contactsItem, launcherItem, storageItem, dndItem, shortcutsItem)
        val granted = items.count { it.isGranted }
        val missingEssential = items.count { it.isEssential && !it.isGranted }

        return PermissionAuditSnapshot(
            items = items,
            grantedCount = granted,
            totalCount = items.size,
            missingEssentialCount = missingEssential,
            revokedFolderCount = revokedFolders,
            validFolderCount = validFolders
        )
    }

    private fun auditContacts(
        activity: Activity?,
        contactsAskedBefore: Boolean
    ): CapabilityAuditItem {
        val granted = isContactsGranted()
        val state = when {
            granted -> CapabilityGrantState.GRANTED
            activity != null && ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.READ_CONTACTS
            ) -> CapabilityGrantState.RATIONALE_NEEDED
            contactsAskedBefore -> CapabilityGrantState.PERMANENTLY_DENIED
            else -> CapabilityGrantState.NOT_REQUESTED
        }
        val (statusLabel, actionLabel) = when (state) {
            CapabilityGrantState.GRANTED -> "Aktif" to null
            CapabilityGrantState.NOT_REQUESTED -> "İzin Gerekli" to "İzin Ver"
            CapabilityGrantState.RATIONALE_NEEDED -> "Reddedildi" to "Tekrar İste"
            CapabilityGrantState.PERMANENTLY_DENIED -> "Ayarlardan Kapalı" to "Ayarları Aç"
            else -> "İzin Gerekli" to "İzin Ver"
        }
        return CapabilityAuditItem(
            capability = ZarCapability.CONTACTS,
            title = "Kişiler (Rehber)",
            commandsHint = ".m  .w  .tg  .a  .e  .c  evrensel arama",
            rationale = "Kişileri anında bulmak, mesaj, WhatsApp, Telegram ve arama komutlarını tek dokunuşla başlatmak için rehber okuma izni gerekir.",
            state = state,
            statusLabel = statusLabel,
            actionLabel = actionLabel,
            isEssential = true
        )
    }

    private fun auditDefaultLauncher(): CapabilityAuditItem {
        val held = isDefaultLauncher()
        return CapabilityAuditItem(
            capability = ZarCapability.DEFAULT_LAUNCHER,
            title = "Varsayılan Başlatıcı",
            commandsHint = "Ana Ekran tuşu · uygulama kısayolları",
            rationale = "Zar'ı varsayılan ana ekran başlatıcısı yaptığınızda Ana Ekran tuşu doğrudan komut kapsülünü açar ve uygulama kısayolları etkinleşir.",
            state = if (held) CapabilityGrantState.GRANTED else CapabilityGrantState.NOT_REQUESTED,
            statusLabel = if (held) "Aktif" else "Seçilmedi",
            actionLabel = if (held) null else "Seç",
            isEssential = true
        )
    }

    private fun auditStorageFolders(
        mountedFolders: List<MountedFolderEntity>
    ): Triple<CapabilityAuditItem, Int, Int> {
        val persistedReadable = runCatching {
            context.contentResolver.persistedUriPermissions
                .filter { it.isReadPermission }
                .map { it.uri.toString() }
                .toSet()
        }.getOrDefault(emptySet())

        val validCount = mountedFolders.count { it.uri in persistedReadable }
        val revokedCount = mountedFolders.size - validCount

        val (state, statusLabel, actionLabel) = when {
            mountedFolders.isEmpty() -> Triple(
                CapabilityGrantState.NOT_REQUESTED,
                "Klasör Bağlı Değil",
                "Klasör Bağla"
            )
            validCount == 0 && revokedCount > 0 -> Triple(
                CapabilityGrantState.REVOKED,
                "Erişim İptal Edildi ($revokedCount)",
                "Yeniden Bağla"
            )
            revokedCount > 0 -> Triple(
                CapabilityGrantState.REVOKED,
                "$validCount aktif · $revokedCount iptal",
                "Klasör Bağla"
            )
            else -> Triple(
                CapabilityGrantState.GRANTED,
                "$validCount klasör aktif",
                null
            )
        }

        val item = CapabilityAuditItem(
            capability = ZarCapability.STORAGE_FOLDERS,
            title = "Bağlı Klasörler (SAF)",
            commandsHint = ".d  .big  .new  .sun  önizleme",
            rationale = "Zar, geniş depolama izni istemeden yalnızca sizin seçtiğiniz klasörlere Android Depolama Çerçevesi (SAF) üzerinden güvenli erişim sağlar.",
            state = state,
            statusLabel = statusLabel,
            actionLabel = actionLabel,
            isEssential = true
        )
        return Triple(item, validCount, revokedCount)
    }

    private fun auditDndPolicy(): CapabilityAuditItem {
        val granted = isDndPolicyGranted()
        return CapabilityAuditItem(
            capability = ZarCapability.DND_SILENT_POLICY,
            title = "Rahatsız Etme / Sessiz Mod",
            commandsHint = ".s.zil.sessiz  .s.sessiz",
            rationale = "Android, zil sesini tam sessize almak (.s.zil.sessiz) için Rahatsız Etme politikasına erişim izni gerektirir.",
            state = if (granted) CapabilityGrantState.GRANTED else CapabilityGrantState.SETTINGS_REQUIRED,
            statusLabel = if (granted) "Aktif" else "İsteğe Bağlı",
            actionLabel = if (granted) null else "Ayarları Aç",
            isEssential = false
        )
    }

    private fun auditShortcutHost(): CapabilityAuditItem {
        val granted = hasShortcutHostPermission()
        return CapabilityAuditItem(
            capability = ZarCapability.APP_SHORTCUTS_HOST,
            title = "Uygulama Kısayolları",
            commandsHint = ".u.kısayol  dinamik kısayollar",
            rationale = "Uygulamaların hızlı alt eylemlerini (ör. Yeni Mesaj, Kamera) listelemek için Zar'ın varsayılan başlatıcı olması gerekir.",
            state = if (granted) CapabilityGrantState.GRANTED else CapabilityGrantState.SETTINGS_REQUIRED,
            statusLabel = if (granted) "Aktif" else "Başlatıcı Gerekli",
            actionLabel = if (granted) null else "Etkinleştir",
            isEssential = false
        )
    }

    fun createRoleHomeIntent(): Intent? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null &&
                roleManager.isRoleAvailable(RoleManager.ROLE_HOME) &&
                !roleManager.isRoleHeld(RoleManager.ROLE_HOME)
            ) {
                return roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME)
            }
        }
        return null
    }

    fun createHomeSettingsIntent(): Intent =
        Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun createAppDetailsSettingsIntent(): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun createDndPolicySettingsIntent(): Intent =
        Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
}
