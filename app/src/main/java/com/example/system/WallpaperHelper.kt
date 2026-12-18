package com.example.system

import android.app.WallpaperManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class WallpaperMode(val title: String, val subtitle: String) {
    CLEAN_CANVAS(
        title = "Sade Zar Tuvali",
        subtitle = "Minimal Material 3 yumuşak arka plan"
    ),
    LIVE_SYSTEM_WALLPAPER(
        title = "Canlı Sistem Duvar Kağıdı",
        subtitle = "Android'in mevcut (canlı/statik) duvar kağıdını şeffaf gösterir"
    ),
    PRESET_GRADIENT(
        title = "Atmosferik Gradyan",
        subtitle = "Zar'ın pil dostu minimal renk temaları"
    ),
    CUSTOM_PHOTO(
        title = "Özel Fotoğraf",
        subtitle = "Galeriden seçilen yüksek çözünürlüklü arka plan"
    )
}

enum class WallpaperPreset(
    val title: String,
    val colorsArgb: List<Long>
) {
    NIGHT_OCEAN(
        title = "Gece Okyanusu",
        colorsArgb = listOf(0xFF0A1628L, 0xFF132F4CL, 0xFF1D4E6EL)
    ),
    DAWN_SAND(
        title = "Şafak Kumu",
        colorsArgb = listOf(0xFF2B1E1AL, 0xFF5C3D2EL, 0xFF9C6644L)
    ),
    FOREST_MIST(
        title = "Orman Sisi",
        colorsArgb = listOf(0xFF0D1F18L, 0xFF1B4332L, 0xFF2D6A4FL)
    ),
    OBSIDIAN_EMBER(
        title = "Obsidyen Köz",
        colorsArgb = listOf(0xFF121016L, 0xFF2A1B2EL, 0xFF5E2B3AL)
    ),
    AURORA_SLATE(
        title = "Kuzey Arduvaz",
        colorsArgb = listOf(0xFF0F172AL, 0xFF1E293BL, 0xFF0F766EL)
    ),
    DAYLIGHT_MIST(
        title = "Gün Işığı Sisi",
        colorsArgb = listOf(0xFFEAF2FBL, 0xFFD9E6F7L, 0xFFCDE5E2L)
    ),
    PAPER_WARMTH(
        title = "Sıcak Kâğıt",
        colorsArgb = listOf(0xFFFBF6EEL, 0xFFF2E6D8L, 0xFFE6D4C0L)
    );

    fun composeColors(): List<Color> = colorsArgb.map { Color(it) }

    /**
     * Computes perceived luminance [0f..1f] after applying the dark scrim overlay.
     * Used by Zar's auto-contrast engine so clocks, status icons, and hints stay razor-sharp.
     */
    fun effectiveLuminance(scrimAlpha: Float = 0f): Float {
        if (colorsArgb.isEmpty()) return 0f
        var sum = 0f
        for (argb in colorsArgb) {
            val r = ((argb shr 16) and 0xFF) / 255f
            val g = ((argb shr 8) and 0xFF) / 255f
            val b = (argb and 0xFF) / 255f
            sum += 0.299f * r + 0.587f * g + 0.114f * b
        }
        val baseLum = sum / colorsArgb.size
        return (baseLum * (1f - scrimAlpha.coerceIn(0f, 1f))).coerceIn(0f, 1f)
    }

    fun isDarkBackdrop(scrimAlpha: Float = 0f): Boolean = effectiveLuminance(scrimAlpha) < 0.54f
}

@Immutable
data class WallpaperConfig(
    val mode: WallpaperMode = WallpaperMode.CLEAN_CANVAS,
    val preset: WallpaperPreset = WallpaperPreset.NIGHT_OCEAN,
    val customImagePath: String? = null,
    val scrimAlpha: Float = 0.28f
)

enum class SystemWallpaperTarget(val label: String) {
    HOME("Ana Ekran"),
    LOCK("Kilit Ekranı"),
    BOTH("Her İkisi")
}

class WallpaperHelper(private val context: Context) {

    private val localWallpaperFile: File
        get() = File(context.filesDir, "zar_custom_wallpaper.jpg")

    fun createSystemWallpaperChooserIntent(): Intent =
        Intent.createChooser(
            Intent(Intent.ACTION_SET_WALLPAPER),
            "Duvar Kağıdı Seç"
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    suspend fun importPickedPhoto(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = decodeSampledBitmap(uri, maxDimension = 2160)
                ?: error("Görsel okunamadı")
            try {
                localWallpaperFile.outputStream().use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
                }
            } finally {
                bitmap.recycle()
            }
            localWallpaperFile.absolutePath
        }
    }

    suspend fun applyCustomPhotoAsSystemWallpaper(
        path: String,
        target: SystemWallpaperTarget
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(path)
            require(file.exists()) { "Duvar kağıdı dosyası bulunamadı" }
            val bitmap = BitmapFactory.decodeFile(file.absolutePath)
                ?: error("Duvar kağıdı çözümlenemedi")
            try {
                applyBitmapToWallpaperManager(bitmap, target)
            } finally {
                bitmap.recycle()
            }
        }
    }

    suspend fun applyPresetAsSystemWallpaper(
        preset: WallpaperPreset,
        target: SystemWallpaperTarget
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val dm = context.resources.displayMetrics
            val w = dm.widthPixels.coerceIn(720, 1440)
            val h = dm.heightPixels.coerceIn(1280, 3200)
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            try {
                val canvas = Canvas(bitmap)
                val colorsInt = preset.colorsArgb.map { it.toInt() }.toIntArray()
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, 0f, w * 0.35f, h.toFloat(),
                        colorsInt, null, Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
                applyBitmapToWallpaperManager(bitmap, target)
            } finally {
                bitmap.recycle()
            }
        }
    }

    private fun applyBitmapToWallpaperManager(bitmap: Bitmap, target: SystemWallpaperTarget) {
        val wm = WallpaperManager.getInstance(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val flag = when (target) {
                SystemWallpaperTarget.HOME -> WallpaperManager.FLAG_SYSTEM
                SystemWallpaperTarget.LOCK -> WallpaperManager.FLAG_LOCK
                SystemWallpaperTarget.BOTH -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
            }
            wm.setBitmap(bitmap, null, true, flag)
        } else {
            wm.setBitmap(bitmap)
        }
    }

    private fun decodeSampledBitmap(uri: Uri, maxDimension: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        val origW = bounds.outWidth
        val origH = bounds.outHeight
        if (origW <= 0 || origH <= 0) return null
        var sample = 1
        while (origW / sample > maxDimension || origH / sample > maxDimension) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)
        }
    }
}
