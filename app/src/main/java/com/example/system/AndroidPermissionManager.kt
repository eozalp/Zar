package com.example.system

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.app.admin.DevicePolicyManager
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.MountedFolderEntity

enum class ZarCapability {
    CONTACTS,
    DEFAULT_LAUNCHER,
    ALL_FILES_STORAGE,
    STORAGE_FOLDERS,
    LOCK_SCREEN_ADMIN,
    WRITE_SYSTEM_SETTINGS,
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
 * Lifecycle-aware Android permission and system-capability auditor.
 * Tracks Contacts runtime permission, RoleManager ROLE_HOME, Full SD Card / All Files access,
 * SAF persisted folders, Device Admin lock screen (<force-lock />), Write System Settings
 * (auto-rotate / auto-brightness), DND policy access, and LauncherApps shortcut host status.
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

    fun isAllFilesAccessGranted(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { Environment.isExternalStorageManager() }.getOrDefault(false)
        } else {
            false
        }
    }

    fun isLockScreenAdminActive(): Boolean = runCatching {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
        dpm?.isAdminActive(ZarDeviceAdminReceiver.componentName(context)) == true
    }.getOrDefault(false)

    fun isWriteSettingsGranted(): Boolean = runCatching {
        Settings.System.canWrite(context)
    }.getOrDefault(false)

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

    fun detectStorageVolumeLabels(): List<String> = runCatching {
        val sm = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager ?: return@runCatching emptyList()
        sm.storageVolumes.mapNotNull { vol ->
            if (vol.state != Environment.MEDIA_MOUNTED && vol.state != Environment.MEDIA_MOUNTED_READ_ONLY) {
                return@mapNotNull null
            }
            if (vol.isPrimary) "Dahili Depolama"
            else vol.getDescription(context)?.takeIf { it.isNotBlank() } ?: "SD Kart"
        }.distinct()
    }.getOrDefault(emptyList())

    fun auditAll(
        activity: Activity?,
        mountedFolders: List<MountedFolderEntity>,
        contactsAskedBefore: Boolean
    ): PermissionAuditSnapshot {
        val hasAllFiles = isAllFilesAccessGranted()
        val contactsItem = auditContacts(activity, contactsAskedBefore)
        val launcherItem = auditDefaultLauncher()
        val allFilesItem = auditAllFilesStorage(hasAllFiles)
        val (storageItem, validFolders, revokedFolders) = auditStorageFolders(mountedFolders, hasAllFiles)
        val lockAdminItem = auditLockScreenAdmin()
        val writeSettingsItem = auditWriteSystemSettings()
        val dndItem = auditDndPolicy()
        val shortcutsItem = auditShortcutHost()

        val items = listOf(
            contactsItem,
            launcherItem,
            allFilesItem,
            lockAdminItem,
            writeSettingsItem,
            dndItem,
            storageItem,
            shortcutsItem
        )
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

    private fun auditAllFilesStorage(granted: Boolean): CapabilityAuditItem {
        val volumes = detectStorageVolumeLabels()
        val volText = if (volumes.isNotEmpty()) volumes.joinToString(" + ") else "Dahili & SD Kart"
        val isApi30Plus = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
        return CapabilityAuditItem(
            capability = ZarCapability.ALL_FILES_STORAGE,
            title = "Tam Depolama ve SD Kart Erişimi",
            commandsHint = ".d  .big  .new  .sun  SD kart & tüm dosyalar",
            rationale = "Dahili hafıza ve harici SD karttaki tüm klasörleri anında indekslemek, önizlemek ve yerel Wi-Fi sunucusundan paylaşmak için Android 'Tüm Dosyalara Erişim' izni gerekir.",
            state = when {
                granted -> CapabilityGrantState.GRANTED
                isApi30Plus -> CapabilityGrantState.SETTINGS_REQUIRED
                else -> CapabilityGrantState.NOT_REQUESTED
            },
            statusLabel = when {
                granted -> "Aktif ($volText)"
                isApi30Plus -> "İzin Gerekli"
                else -> "SAF ile Bağla"
            },
            actionLabel = when {
                granted -> null
                isApi30Plus -> "İzin Ver"
                else -> "Klasör Bağla"
            },
            isEssential = true
        )
    }

    private fun auditLockScreenAdmin(): CapabilityAuditItem {
        val active = isLockScreenAdminActive()
        return CapabilityAuditItem(
            capability = ZarCapability.LOCK_SCREEN_ADMIN,
            title = "Ekran Kilidi (Çift Dokunuş)",
            commandsHint = "Ana ekrana çift dokun · .kilit · .lock",
            rationale = "Boş alana çift dokunarak veya .kilit komutuyla ekranı anında kilitlemek için yalnızca 'Ekranı Kilitle' yetkisine sahip Cihaz Yöneticisi izni gerekir.",
            state = if (active) CapabilityGrantState.GRANTED else CapabilityGrantState.SETTINGS_REQUIRED,
            statusLabel = if (active) "Aktif" else "Kapalı",
            actionLabel = if (active) null else "Etkinleştir",
            isEssential = false
        )
    }

    private fun auditWriteSystemSettings(): CapabilityAuditItem {
        val granted = isWriteSettingsGranted()
        return CapabilityAuditItem(
            capability = ZarCapability.WRITE_SYSTEM_SETTINGS,
            title = "Sistem Ayarlarını Değiştirme",
            commandsHint = "Otomatik Döndürme · Otomatik Parlaklık toggle",
            rationale = "Listeden tek dokunuşla Otomatik Döndürme ve Otomatik Parlaklık anahtarlarını doğrudan açıp kapatmak için sistem ayarları yazma izni gerekir.",
            state = if (granted) CapabilityGrantState.GRANTED else CapabilityGrantState.SETTINGS_REQUIRED,
            statusLabel = if (granted) "Aktif" else "İsteğe Bağlı",
            actionLabel = if (granted) null else "Ayarları Aç",
            isEssential = false
        )
    }

    private fun auditStorageFolders(
        mountedFolders: List<MountedFolderEntity>,
        hasAllFilesAccess: Boolean
    ): Triple<CapabilityAuditItem, Int, Int> {
        val persistedReadable = runCatching {
            context.contentResolver.persistedUriPermissions
                .filter { it.isReadPermission }
                .map { it.uri.toString() }
                .toSet()
        }.getOrDefault(emptySet())

        val validCount = mountedFolders.count { folder ->
            if (folder.uri.startsWith(SafFileBridge.LOCAL_URI_PREFIX)) {
                hasAllFilesAccess && java.io.File(folder.uri.removePrefix(SafFileBridge.LOCAL_URI_PREFIX)).canRead()
            } else {
                folder.uri in persistedReadable
            }
        }
        val revokedCount = mountedFolders.size - validCount

        val (state, statusLabel, actionLabel) = when {
            mountedFolders.isEmpty() && hasAllFilesAccess -> Triple(
                CapabilityGrantState.GRANTED,
                "Tam erişimle kapsamda",
                "Ek Klasör"
            )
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
            title = "Ek Bağlı Klasörler (SAF)",
            commandsHint = ".d.bağla  seçili özel klasörler",
            rationale = "Tam depolama izni vermeden yalnızca belirli klasörlere erişmek veya ek SAF/SD klasörleri bağlamak için kullanabilirsiniz.",
            state = state,
            statusLabel = statusLabel,
            actionLabel = actionLabel,
            isEssential = !hasAllFilesAccess
        )
        return Triple(item, validCount, revokedCount)
    }

    private fun auditDndPolicy(): CapabilityAuditItem {
        val granted = isDndPolicyGranted()
        return CapabilityAuditItem(
            capability = ZarCapability.DND_SILENT_POLICY,
            title = "Rahatsız Etme / Sessiz Mod",
            commandsHint = ".s.zil.sessiz · DND anlık aç/kapat",
            rationale = "Rahatsız Etme modunu ve tam sessiz zil profilini doğrudan listeden açıp kapatmak için Rahatsız Etme politikasına erişim gerekir.",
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

    fun createAllFilesAccessIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            createAppDetailsSettingsIntent()
        }
    }

    fun createAllFilesAccessFallbackIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            createAppDetailsSettingsIntent()
        }
    }

    fun createDeviceAdminLockIntent(): Intent =
        Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, ZarDeviceAdminReceiver.componentName(context))
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                context.getString(R.string.device_admin_lock_description)
            )
        }

    fun createWriteSettingsIntent(): Intent =
        Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
}
