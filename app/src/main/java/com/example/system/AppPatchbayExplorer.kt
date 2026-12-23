package com.example.system

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

@Immutable
data class ExposedActivityInfo(
    val packageName: String,
    val className: String,
    val simpleName: String,
    val label: String,
    val requiresPermission: Boolean
)

@Immutable
data class AppPatchbaySnapshot(
    val packageName: String,
    val versionName: String,
    val apkSizeLabel: String,
    val targetSdk: Int,
    val isSystemApp: Boolean,
    val exposedActivities: List<ExposedActivityInfo>
)

/**
 * Real Android PackageManager Patchbay Inspector:
 * Exposes an app's exported internal Activities, APK metadata, and direct Android system levers
 * (Notifications, Open-by-Default, App Info, Uninstall) lazily on Dispatchers.IO with session caching.
 */
object AppPatchbayExplorer {
    private val cache = ConcurrentHashMap<String, AppPatchbaySnapshot>()

    suspend fun inspectPackageAsync(
        context: Context,
        packageName: String
    ): AppPatchbaySnapshot? {
        if (packageName.isBlank()) return null
        cache[packageName]?.let { return it }
        return withContext(Dispatchers.IO) {
            val inspected = inspectBlocking(context, packageName)
            if (inspected != null) {
                cache[packageName] = inspected
            }
            inspected
        }
    }

    private fun inspectBlocking(context: Context, packageName: String): AppPatchbaySnapshot? {
        return runCatching {
            val pm = context.packageManager
            val flags = PackageManager.GET_ACTIVITIES
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, flags)
            }
            val appInfo = pkgInfo.applicationInfo
            val apkBytes = appInfo?.sourceDir?.let { path ->
                runCatching { File(path).length() }.getOrDefault(0L)
            } ?: 0L
            val isSystem = appInfo != null && (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val targetSdk = appInfo?.targetSdkVersion ?: 0
            val version = pkgInfo.versionName.orEmpty().ifBlank { "—" }

            val activities = pkgInfo.activities.orEmpty()
                .filter { it.exported && it.enabled }
                .map { info ->
                    val simple = info.name.substringAfterLast('.')
                    val rawLabel = runCatching { info.loadLabel(pm).toString().trim() }.getOrDefault("")
                    val cleanLabel = if (rawLabel.isNotBlank() && rawLabel != packageName) rawLabel else simple
                    ExposedActivityInfo(
                        packageName = packageName,
                        className = info.name,
                        simpleName = simple,
                        label = cleanLabel,
                        requiresPermission = !info.permission.isNullOrBlank()
                    )
                }
                .distinctBy { it.className }
                .sortedWith(compareBy<ExposedActivityInfo> { it.requiresPermission }.thenBy { it.label.lowercase() })
                .take(28)

            AppPatchbaySnapshot(
                packageName = packageName,
                versionName = version,
                apkSizeLabel = formatSize(apkBytes),
                targetSdk = targetSdk,
                isSystemApp = isSystem,
                exposedActivities = activities
            )
        }.getOrNull()
    }

    fun launchExportedActivity(context: Context, info: ExposedActivityInfo): Boolean {
        return runCatching {
            val intent = Intent().apply {
                component = ComponentName(info.packageName, info.className)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openAppInfo(context: Context, packageName: String): Boolean {
        return runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:$packageName")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openAppNotifications(context: Context, packageName: String): Boolean {
        return runCatching {
            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                }
            } else {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:$packageName")
                }
            }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openAppDefaults(context: Context, packageName: String): Boolean {
        return runCatching {
            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Intent(Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS, Uri.parse("package:$packageName"))
            } else {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
            }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.getOrElse { openAppInfo(context, packageName) }
    }

    fun requestUninstall(context: Context, packageName: String): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun formatSize(bytes: Long): String {
        if (bytes <= 0L) return "—"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return when {
            mb >= 1.0 -> "%.1f MB".format(mb)
            kb >= 1.0 -> "%.0f KB".format(kb)
            else -> "$bytes B"
        }
    }
}
