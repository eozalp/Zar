package com.example.system

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.ThumbnailUtils
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Lightweight, battery-friendly in-memory thumbnail cache for `.d` file rows:
 * - Decodes tiny 96x96 thumbnails for photos, videos, and APK icons off the main thread.
 * - Strictly capped LRU cache (~6 MB max) + Semaphore(3) decode cap so scrolling stays 60fps
 *   without spiking CPU/battery during fast flings.
 */
object FileThumbnailCache {

    private const val THUMB_PX = 96

    private val cache = object : LruCache<String, ImageBitmap>(120) {}
    private val decodeSemaphore = Semaphore(permits = 3)

    fun getCached(key: String): ImageBitmap? = cache.get(key)

    fun clearCache() {
        cache.evictAll()
    }

    fun supportsThumbnail(file: SafFileItem): Boolean {
        return file.category == FileCategory.IMAGE ||
            file.category == FileCategory.VIDEO ||
            file.extension.equals("apk", ignoreCase = true)
    }

    suspend fun loadThumbnail(context: Context, file: SafFileItem): ImageBitmap? {
        if (!supportsThumbnail(file)) return null
        val key = "${file.documentUri}|${file.lastModified}"
        cache.get(key)?.let { return it }

        val decoded = decodeSemaphore.withPermit {
            if (!currentCoroutineContext().isActive) return null
            // Re-check cache after waiting for permit in case another row decoded it
            cache.get(key)?.let { return it }
            withContext(Dispatchers.IO) {
                if (!currentCoroutineContext().isActive) return@withContext null
                runCatching {
                    when {
                        file.category == FileCategory.IMAGE -> decodeImageThumb(context, file)
                        file.category == FileCategory.VIDEO -> decodeVideoThumb(context, file)
                        file.extension.equals("apk", ignoreCase = true) -> decodeApkIcon(context, file)
                        else -> null
                    }
                }.getOrNull()
            }
        }

        val imageBitmap = decoded?.asImageBitmap()
        if (imageBitmap != null) {
            cache.put(key, imageBitmap)
        }
        return imageBitmap
    }

    private fun resolvedLocalPath(file: SafFileItem): String? {
        return file.localPath?.takeIf { it.isNotBlank() }
            ?: file.documentUri.takeIf { it.scheme == "file" }?.path
    }

    private fun decodeImageThumb(context: Context, file: SafFileItem): Bitmap? {
        val localPath = resolvedLocalPath(file)
        if (localPath != null) {
            val localFile = File(localPath)
            if (!localFile.exists()) return null
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching {
                    ThumbnailUtils.createImageThumbnail(localFile, Size(THUMB_PX, THUMB_PX), null)
                }.getOrNull()?.let { return it }
            }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(localFile.absolutePath, bounds)
            val sample = computeInSampleSize(bounds.outWidth, bounds.outHeight, THUMB_PX)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            return BitmapFactory.decodeFile(localFile.absolutePath, opts)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                context.contentResolver.loadThumbnail(file.documentUri, Size(THUMB_PX, THUMB_PX), null)
            }.getOrNull()?.let { return it }
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(file.documentUri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        val sample = computeInSampleSize(bounds.outWidth, bounds.outHeight, THUMB_PX)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return context.contentResolver.openInputStream(file.documentUri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        }
    }

    private fun decodeVideoThumb(context: Context, file: SafFileItem): Bitmap? {
        val localPath = resolvedLocalPath(file)
        if (localPath != null) {
            val localFile = File(localPath)
            if (localFile.exists() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching {
                    ThumbnailUtils.createVideoThumbnail(localFile, Size(THUMB_PX, THUMB_PX), null)
                }.getOrNull()?.let { return it }
            }
        }
        val retriever = MediaMetadataRetriever()
        return try {
            if (localPath != null) {
                retriever.setDataSource(localPath)
            } else {
                retriever.setDataSource(context, file.documentUri)
            }
            val frame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(-1L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, THUMB_PX, THUMB_PX)
            } else {
                retriever.frameAtTime
            }
            frame
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun decodeApkIcon(context: Context, file: SafFileItem): Bitmap? {
        val path = resolvedLocalPath(file) ?: return null
        val pm = context.packageManager
        val pkgInfo = pm.getPackageArchiveInfo(path, 0) ?: return null
        val appInfo = pkgInfo.applicationInfo ?: return null
        appInfo.sourceDir = path
        appInfo.publicSourceDir = path
        return runCatching {
            appInfo.loadIcon(pm)?.toBitmap(width = THUMB_PX, height = THUMB_PX)
        }.getOrNull()
    }

    private fun computeInSampleSize(width: Int, height: Int, targetPx: Int): Int {
        if (width <= 0 || height <= 0) return 1
        var sample = 1
        while (width / (sample * 2) >= targetPx && height / (sample * 2) >= targetPx) {
            sample *= 2
        }
        return sample.coerceAtLeast(1)
    }
}
