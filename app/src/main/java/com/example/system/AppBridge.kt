package com.example.system

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.grammar.ZarTokenizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
data class AppShortcutAction(
    val id: String,
    val packageName: String,
    val shortLabel: String,
    val longLabel: String
)

@Immutable
data class InstalledApp(
    val packageName: String,
    val activityName: String,
    val label: String,
    val normalizedLabel: String,
    val firstInstallTime: Long,
    val lastUpdateTime: Long = 0L,
    val versionName: String = "",
    val icon: ImageBitmap?,
    val shortcuts: List<AppShortcutAction> = emptyList()
)

class AppBridge(private val context: Context) {

    suspend fun loadInstalledApps(): List<InstalledApp> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, 0)
        }

        val myPackage = context.packageName
        val shortcutsByPkg = loadLauncherShortcutsSafe()

        resolveInfos
            .filter { it.activityInfo.packageName != myPackage }
            .distinctBy { "${it.activityInfo.packageName}/${it.activityInfo.name}" }
            .map { info ->
                val pkg = info.activityInfo.packageName
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkg }
                val pkgInfo = runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                    } else {
                        @Suppress("DEPRECATION")
                        pm.getPackageInfo(pkg, 0)
                    }
                }.getOrNull()
                val installTime = pkgInfo?.firstInstallTime ?: 0L
                val updateTime = pkgInfo?.lastUpdateTime ?: 0L
                val versionName = pkgInfo?.versionName.orEmpty()

                val iconBitmap = runCatching {
                    drawableToImageBitmap(info.loadIcon(pm))
                }.getOrNull()

                InstalledApp(
                    packageName = pkg,
                    activityName = info.activityInfo.name,
                    label = label,
                    normalizedLabel = ZarTokenizer.normalize(label),
                    firstInstallTime = installTime,
                    lastUpdateTime = updateTime,
                    versionName = versionName,
                    icon = iconBitmap,
                    shortcuts = shortcutsByPkg[pkg].orEmpty()
                )
            }
            .sortedBy { it.normalizedLabel }
    }

    private fun loadLauncherShortcutsSafe(): Map<String, List<AppShortcutAction>> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return emptyMap()
        return runCatching {
            val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
                ?: return emptyMap()
            if (!launcherApps.hasShortcutHostPermission()) return emptyMap()
            val query = LauncherApps.ShortcutQuery().setQueryFlags(
                LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
            )
            val list: List<ShortcutInfo> = launcherApps.getShortcuts(query, Process.myUserHandle()).orEmpty()
            list.groupBy { it.`package` }.mapValues { (_, items) ->
                items.take(4).map { s ->
                    AppShortcutAction(
                        id = s.id,
                        packageName = s.`package`,
                        shortLabel = s.shortLabel?.toString().orEmpty().ifBlank { s.id },
                        longLabel = s.longLabel?.toString().orEmpty().ifBlank { s.shortLabel?.toString().orEmpty() }
                    )
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun launchApp(app: InstalledApp, activityOptions: android.os.Bundle? = null): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(app.packageName, app.activityName)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
            }
            if (activityOptions != null) {
                context.startActivity(intent, activityOptions)
            } else {
                context.startActivity(intent)
            }
            true
        }.getOrElse {
            runCatching {
                val fallback = context.packageManager.getLaunchIntentForPackage(app.packageName)
                if (fallback != null) {
                    fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    if (activityOptions != null) {
                        context.startActivity(fallback, activityOptions)
                    } else {
                        context.startActivity(fallback)
                    }
                    true
                } else false
            }.getOrDefault(false)
        }
    }

    fun launchShortcut(shortcut: AppShortcutAction): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return false
        return runCatching {
            val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
                ?: return false
            launcherApps.startShortcut(shortcut.packageName, shortcut.id, null, null, Process.myUserHandle())
            true
        }.getOrDefault(false)
    }

    fun openAppInfo(packageName: String): Boolean {
        return runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun uninstallApp(packageName: String): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_DELETE).apply {
                data = Uri.parse("package:$packageName")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openInPlayStore(packageName: String): Boolean {
        return runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            true
        }.getOrElse {
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$packageName"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                true
            }.getOrDefault(false)
        }
    }

    fun shareAppLink(app: InstalledApp): Boolean {
        return runCatching {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "${app.label}: https://play.google.com/store/apps/details?id=${app.packageName}")
            }
            context.startActivity(Intent.createChooser(send, app.label).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
    }

    private fun drawableToImageBitmap(drawable: Drawable): ImageBitmap {
        val targetSize = ICON_SIZE_PX
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val src = drawable.bitmap
            if (src.width <= targetSize && src.height <= targetSize) {
                return src.asImageBitmap()
            }
            val scaled = Bitmap.createScaledBitmap(src, targetSize, targetSize, true)
            return scaled.asImageBitmap()
        }
        val bitmap = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, targetSize, targetSize)
        drawable.draw(canvas)
        return bitmap.asImageBitmap()
    }

    companion object {
        // 34.dp display icon * ~2.1x density -> 72px crisp bitmap (~20 KB vs ~750 KB raw launcher icons)
        private const val ICON_SIZE_PX = 72
    }
}
