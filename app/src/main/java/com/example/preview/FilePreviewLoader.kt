package com.example.preview

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.system.FileCategory
import com.example.system.SafFileItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipInputStream

@Immutable
data class ZipEntryInfo(
    val name: String,
    val sizeBytes: Long,
    val isDirectory: Boolean
)

@Immutable
data class ImageExifInfo(
    val cameraModel: String? = null,
    val dateTaken: String? = null,
    val aperture: String? = null,
    val iso: String? = null,
    val exposure: String? = null,
    val focalLength: String? = null,
    val orientation: String? = null
) {
    val hasAny: Boolean
        get() = listOf(cameraModel, dateTaken, aperture, iso, exposure, focalLength, orientation).any { !it.isNullOrBlank() }
}

sealed class FilePreviewContent {
    data object Loading : FilePreviewContent()

    data class ImageContent(
        val file: SafFileItem,
        val widthPx: Int,
        val heightPx: Int,
        val exif: ImageExifInfo = ImageExifInfo()
    ) : FilePreviewContent()

    data class PdfContent(
        val file: SafFileItem,
        val pageCount: Int,
        val currentPage: Int,
        val pageBitmap: ImageBitmap
    ) : FilePreviewContent()

    data class VideoContent(
        val file: SafFileItem,
        val durationMs: Long,
        val resolution: String,
        val bitrateKbps: Int = 0
    ) : FilePreviewContent()

    data class AudioContent(
        val file: SafFileItem,
        val title: String,
        val artist: String,
        val album: String = "",
        val durationMs: Long,
        val albumArt: ImageBitmap? = null
    ) : FilePreviewContent()

    data class TextCodeContent(
        val file: SafFileItem,
        val text: String,
        val lineCount: Int = 0,
        val wordCount: Int = 0,
        val isJsonFormatted: Boolean = false,
        val isMarkdown: Boolean = false,
        val csvRows: List<List<String>> = emptyList(),
        val truncated: Boolean = false
    ) : FilePreviewContent()

    data class ArchiveContent(
        val file: SafFileItem,
        val entries: List<ZipEntryInfo>,
        val totalEntries: Int
    ) : FilePreviewContent()

    data class BinaryContent(
        val file: SafFileItem,
        val sha256Full: String,
        val sha256Short: String,
        val hexRows: List<Pair<String, String>>
    ) : FilePreviewContent()

    data class ErrorContent(val message: String) : FilePreviewContent()
}

/**
 * Memory-disciplined, battery-friendly preview loader:
 * - Bounded LRU cache (max 5 rendered PDF pages) + serialized PdfRenderer mutex so rapid page flips never spike RAM.
 * - Background prefetch of adjacent PDF page (`page + 1`) for instant 0ms page turns.
 * - Extracts EXIF camera details (zero external dependencies) and downsampled audio album art.
 */
class FilePreviewLoader(private val context: Context) {

    private data class CachedPdfMeta(val pageCount: Int, val bitmap: ImageBitmap)

    private val pdfMutex = Mutex()
    private val pdfPageCache = object : LruCache<String, CachedPdfMeta>(5) {}

    fun clearTransientCaches() {
        pdfPageCache.evictAll()
    }

    suspend fun load(file: SafFileItem, pdfPage: Int = 0): FilePreviewContent = withContext(Dispatchers.IO) {
        runCatching {
            when (file.category) {
                FileCategory.IMAGE -> loadImageInfo(file)
                FileCategory.PDF -> loadPdfPage(file, pdfPage)
                FileCategory.VIDEO -> loadVideoInfo(file)
                FileCategory.AUDIO -> loadAudioInfo(file)
                FileCategory.TEXT_CODE -> loadTextCode(file)
                FileCategory.ARCHIVE -> loadZipEntries(file)
                FileCategory.OTHER -> loadBinaryInfo(file)
            }
        }.getOrElse { err ->
            FilePreviewContent.ErrorContent(err.localizedMessage ?: "Dosya önizlenemedi")
        }
    }

    /** Silently pre-renders the next PDF page into the LRU cache for zero-latency page flipping. */
    suspend fun prefetchPdfPage(file: SafFileItem, pageIndex: Int) = withContext(Dispatchers.IO) {
        if (file.category != FileCategory.PDF || pageIndex < 0) return@withContext
        val key = pdfCacheKey(file, pageIndex)
        if (pdfPageCache.get(key) != null) return@withContext
        runCatching { renderPdfPageLocked(file, pageIndex) }
    }

    private fun pdfCacheKey(file: SafFileItem, page: Int): String =
        "${file.documentUri}|${file.lastModified}|p$page"

    private fun loadImageInfo(file: SafFileItem): FilePreviewContent.ImageContent {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val localPath = file.localPath?.takeIf { it.isNotBlank() }
        if (localPath != null && File(localPath).exists()) {
            BitmapFactory.decodeFile(localPath, opts)
        } else {
            context.contentResolver.openInputStream(file.documentUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            }
        }
        val exif = readExif(file, localPath)
        return FilePreviewContent.ImageContent(
            file = file,
            widthPx = opts.outWidth.coerceAtLeast(0),
            heightPx = opts.outHeight.coerceAtLeast(0),
            exif = exif
        )
    }

    private fun readExif(file: SafFileItem, localPath: String?): ImageExifInfo {
        return runCatching {
            val exif = if (localPath != null && File(localPath).exists()) {
                ExifInterface(localPath)
            } else {
                context.contentResolver.openInputStream(file.documentUri)?.use { ExifInterface(it) }
            } ?: return@runCatching ImageExifInfo()

            val make = exif.getAttribute(ExifInterface.TAG_MAKE)?.trim().orEmpty()
            val model = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim().orEmpty()
            val camera = when {
                model.isBlank() && make.isBlank() -> null
                model.startsWith(make, ignoreCase = true) -> model
                make.isBlank() -> model
                else -> "$make $model".trim()
            }
            val dateTaken = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
            val fNum = exif.getAttribute(ExifInterface.TAG_F_NUMBER)?.toDoubleOrNull()
                ?.let { "f/${"%.1f".format(it)}" }
            @Suppress("DEPRECATION")
            val iso = (exif.getAttribute(ExifInterface.TAG_ISO_SPEED_RATINGS)
                ?: exif.getAttribute("PhotographicSensitivity"))
                ?.takeIf { it.isNotBlank() }?.let { "ISO $it" }
            val expRaw = exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)?.toDoubleOrNull()
            val exposure = when {
                expRaw == null || expRaw <= 0.0 -> null
                expRaw < 1.0 -> "1/${(1.0 / expRaw).toInt().coerceAtLeast(1)}s"
                else -> "${"%.1f".format(expRaw)}s"
            }
            val focal = exif.getAttributeDouble(ExifInterface.TAG_FOCAL_LENGTH, -1.0)
                .takeIf { it > 0.0 }?.let { "${it.toInt()}mm" }
            val orient = when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> "90°"
                ExifInterface.ORIENTATION_ROTATE_180 -> "180°"
                ExifInterface.ORIENTATION_ROTATE_270 -> "270°"
                else -> null
            }
            ImageExifInfo(
                cameraModel = camera,
                dateTaken = dateTaken,
                aperture = fNum,
                iso = iso,
                exposure = exposure,
                focalLength = focal,
                orientation = orient
            )
        }.getOrDefault(ImageExifInfo())
    }

    suspend fun loadPdfPage(file: SafFileItem, requestedPage: Int): FilePreviewContent {
        val safeReq = requestedPage.coerceAtLeast(0)
        val cached = pdfPageCache.get(pdfCacheKey(file, safeReq))
        if (cached != null) {
            return FilePreviewContent.PdfContent(
                file = file,
                pageCount = cached.pageCount,
                currentPage = safeReq.coerceIn(0, (cached.pageCount - 1).coerceAtLeast(0)),
                pageBitmap = cached.bitmap
            )
        }
        return renderPdfPageLocked(file, safeReq)
    }

    private suspend fun renderPdfPageLocked(file: SafFileItem, requestedPage: Int): FilePreviewContent {
        return pdfMutex.withLock {
            val cacheKey = pdfCacheKey(file, requestedPage)
            pdfPageCache.get(cacheKey)?.let { cached ->
                return@withLock FilePreviewContent.PdfContent(
                    file = file,
                    pageCount = cached.pageCount,
                    currentPage = requestedPage.coerceIn(0, (cached.pageCount - 1).coerceAtLeast(0)),
                    pageBitmap = cached.bitmap
                )
            }
            val pfd: ParcelFileDescriptor = context.contentResolver.openFileDescriptor(file.documentUri, "r")
                ?: return@withLock FilePreviewContent.ErrorContent("PDF belgesi açılamadı")
            pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    val count = renderer.pageCount
                    if (count <= 0) return@withLock FilePreviewContent.ErrorContent("PDF boş görünüyor")
                    val safeIndex = requestedPage.coerceIn(0, count - 1)
                    renderer.openPage(safeIndex).use { page ->
                        // Aspect-preserving crisp render capped to ~1440px wide (~6MB RAM max per page)
                        val maxWidth = 1440
                        val maxHeight = 2048
                        val rawW = page.width.coerceAtLeast(1)
                        val rawH = page.height.coerceAtLeast(1)
                        val scale = minOf(2f, maxWidth.toFloat() / rawW, maxHeight.toFloat() / rawH)
                        val width = (rawW * scale).toInt().coerceAtLeast(1)
                        val height = (rawH * scale).toInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(bmp)
                        canvas.drawColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        val img = bmp.asImageBitmap()
                        pdfPageCache.put(pdfCacheKey(file, safeIndex), CachedPdfMeta(count, img))
                        FilePreviewContent.PdfContent(
                            file = file,
                            pageCount = count,
                            currentPage = safeIndex,
                            pageBitmap = img
                        )
                    }
                }
            }
        }
    }

    private fun loadVideoInfo(file: SafFileItem): FilePreviewContent.VideoContent {
        val mmr = MediaMetadataRetriever()
        var duration = 0L
        var res = ""
        var bitrateKbps = 0
        runCatching {
            val localPath = file.localPath?.takeIf { it.isNotBlank() && File(it).exists() }
            if (localPath != null) mmr.setDataSource(localPath) else mmr.setDataSource(context, file.documentUri)
            duration = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val w = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
            val h = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
            if (w != null && h != null) res = "${w}×${h}"
            bitrateKbps = ((mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull() ?: 0L) / 1000L).toInt()
        }
        runCatching { mmr.release() }
        return FilePreviewContent.VideoContent(file, duration, res, bitrateKbps)
    }

    private fun loadAudioInfo(file: SafFileItem): FilePreviewContent.AudioContent {
        val mmr = MediaMetadataRetriever()
        var title = file.name.substringBeforeLast('.')
        var artist = file.folderLabel
        var album = ""
        var duration = 0L
        var albumArt: ImageBitmap? = null
        runCatching {
            val localPath = file.localPath?.takeIf { it.isNotBlank() && File(it).exists() }
            if (localPath != null) mmr.setDataSource(localPath) else mmr.setDataSource(context, file.documentUri)
            mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }?.let { title = it }
            mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() }?.let { artist = it }
            mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.takeIf { it.isNotBlank() }?.let { album = it }
            duration = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            mmr.embeddedPicture?.let { bytes ->
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                var sample = 1
                while (bounds.outWidth / (sample * 2) >= 320 && bounds.outHeight / (sample * 2) >= 320) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()?.let {
                    albumArt = it
                }
            }
        }
        runCatching { mmr.release() }
        return FilePreviewContent.AudioContent(file, title, artist, album, duration, albumArt)
    }

    private fun loadTextCode(file: SafFileItem): FilePreviewContent.TextCodeContent {
        val maxBytes = 256 * 1024
        val rawBytes = context.contentResolver.openInputStream(file.documentUri)?.use { input ->
            val buf = ByteArray(maxBytes + 1)
            var total = 0
            while (total < buf.size) {
                val read = input.read(buf, total, buf.size - total)
                if (read <= 0) break
                total += read
            }
            buf.copyOf(total)
        } ?: ByteArray(0)

        val truncated = rawBytes.size > maxBytes
        val slice = if (truncated) rawBytes.copyOf(maxBytes) else rawBytes
        var text = slice.toString(Charsets.UTF_8)
        var jsonFormatted = false

        if (file.extension.equals("json", ignoreCase = true)) {
            val trimmed = text.trim()
            runCatching {
                text = when {
                    trimmed.startsWith("{") -> JSONObject(trimmed).toString(2)
                    trimmed.startsWith("[") -> JSONArray(trimmed).toString(2)
                    else -> text
                }
                jsonFormatted = true
            }
        }

        val csvRows = if (file.extension.equals("csv", ignoreCase = true)) {
            text.lines()
                .filter { it.isNotBlank() }
                .take(200)
                .map { line -> line.split(',').map { it.trim().trim('"') } }
        } else emptyList()

        val lineCount = if (text.isEmpty()) 0 else text.count { it == '\n' } + 1
        val wordCount = text.trim().takeIf { it.isNotEmpty() }?.split(Regex("\\s+"))?.size ?: 0
        val isMarkdown = file.extension.lowercase() in setOf("md", "markdown")

        return FilePreviewContent.TextCodeContent(
            file = file,
            text = text,
            lineCount = lineCount,
            wordCount = wordCount,
            isJsonFormatted = jsonFormatted,
            isMarkdown = isMarkdown,
            csvRows = csvRows,
            truncated = truncated
        )
    }

    private fun loadZipEntries(file: SafFileItem): FilePreviewContent.ArchiveContent {
        val entries = mutableListOf<ZipEntryInfo>()
        var total = 0
        context.contentResolver.openInputStream(file.documentUri)?.use { input ->
            ZipInputStream(input).use { zis ->
                while (total < 2_000) {
                    val entry = zis.nextEntry ?: break
                    total++
                    if (entries.size < 200) {
                        entries.add(
                            ZipEntryInfo(
                                name = entry.name,
                                sizeBytes = entry.size.coerceAtLeast(0L),
                                isDirectory = entry.isDirectory
                            )
                        )
                    }
                    zis.closeEntry()
                }
            }
        }
        return FilePreviewContent.ArchiveContent(file, entries, total)
    }

    private fun loadBinaryInfo(file: SafFileItem): FilePreviewContent.BinaryContent {
        val md = MessageDigest.getInstance("SHA-256")
        val headerBytes = ByteArray(96)
        var headerLen = 0
        context.contentResolver.openInputStream(file.documentUri)?.use { input ->
            val buf = ByteArray(8192)
            var readTotal = 0
            while (readTotal < 2 * 1024 * 1024) {
                val read = input.read(buf)
                if (read <= 0) break
                if (headerLen < headerBytes.size) {
                    val take = minOf(read, headerBytes.size - headerLen)
                    System.arraycopy(buf, 0, headerBytes, headerLen, take)
                    headerLen += take
                }
                md.update(buf, 0, read)
                readTotal += read
            }
        }
        val fullHash = md.digest().joinToString("") { "%02x".format(it) }
        val hexRows = headerBytes.copyOf(headerLen)
            .toList()
            .chunked(8)
            .map { chunk ->
                val hexCol = chunk.joinToString(" ") { "%02X".format(it) }.padEnd(23, ' ')
                val asciiCol = chunk.map { b ->
                    val c = b.toInt() and 0xFF
                    if (c in 32..126) c.toChar() else '.'
                }.joinToString("")
                hexCol to asciiCol
            }
        return FilePreviewContent.BinaryContent(file, fullHash, fullHash.take(16), hexRows)
    }
}
