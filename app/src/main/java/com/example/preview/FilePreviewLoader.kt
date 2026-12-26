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
import java.io.InputStream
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
 * - Direct local-path I/O with ContentResolver fallback for speed and reliability.
 * - EXIF orientation-aware image dimensions so portrait photos report accurate width × height.
 * - Bounded LRU cache (max 6 rendered PDF pages) + serialized PdfRenderer mutex + bidirectional prefetch.
 * - RFC-4180 + semicolon-aware CSV parser & instant readable text extraction for DOCX/ODT documents.
 */
class FilePreviewLoader(private val context: Context) {

    private data class CachedPdfMeta(val pageCount: Int, val bitmap: ImageBitmap)

    private val pdfMutex = Mutex()
    private val pdfPageCache = object : LruCache<String, CachedPdfMeta>(6) {}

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
                FileCategory.OTHER -> {
                    val ext = file.extension.lowercase()
                    if (ext == "docx" || ext == "odt") {
                        tryExtractXmlDocumentText(file, ext) ?: loadBinaryInfo(file)
                    } else {
                        loadBinaryInfo(file)
                    }
                }
            }
        }.getOrElse { err ->
            FilePreviewContent.ErrorContent(err.localizedMessage ?: "Dosya önizlenemedi")
        }
    }

    /** Silently pre-renders an adjacent PDF page into the LRU cache for zero-latency page flipping. */
    suspend fun prefetchPdfPage(file: SafFileItem, pageIndex: Int) = withContext(Dispatchers.IO) {
        if (file.category != FileCategory.PDF || pageIndex < 0) return@withContext
        val key = pdfCacheKey(file, pageIndex)
        if (pdfPageCache.get(key) != null) return@withContext
        runCatching { renderPdfPageLocked(file, pageIndex) }
    }

    private fun pdfCacheKey(file: SafFileItem, page: Int): String =
        "${file.documentUri}|${file.lastModified}|p$page"

    private fun openReadableStream(file: SafFileItem): InputStream? {
        val local = file.localPath?.takeIf { it.isNotBlank() }?.let { File(it) }
        if (local != null && local.exists() && local.canRead()) {
            return runCatching { local.inputStream() }.getOrNull()
        }
        return runCatching { context.contentResolver.openInputStream(file.documentUri) }.getOrNull()
    }

    private fun openReadOnlyPfd(file: SafFileItem): ParcelFileDescriptor? {
        val local = file.localPath?.takeIf { it.isNotBlank() }?.let { File(it) }
        if (local != null && local.exists() && local.canRead()) {
            runCatching { ParcelFileDescriptor.open(local, ParcelFileDescriptor.MODE_READ_ONLY) }
                .getOrNull()
                ?.let { return it }
        }
        return runCatching { context.contentResolver.openFileDescriptor(file.documentUri, "r") }.getOrNull()
    }

    private fun loadImageInfo(file: SafFileItem): FilePreviewContent.ImageContent {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val localPath = file.localPath?.takeIf { it.isNotBlank() && File(it).exists() && File(it).canRead() }
        if (localPath != null) {
            BitmapFactory.decodeFile(localPath, opts)
        } else {
            context.contentResolver.openInputStream(file.documentUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            }
        }
        val (exif, swapDimensions) = readExifAndOrientationSwap(file, localPath)
        val rawW = opts.outWidth.coerceAtLeast(0)
        val rawH = opts.outHeight.coerceAtLeast(0)
        val displayW = if (swapDimensions) rawH else rawW
        val displayH = if (swapDimensions) rawW else rawH
        return FilePreviewContent.ImageContent(
            file = file,
            widthPx = displayW,
            heightPx = displayH,
            exif = exif
        )
    }

    private fun readExifAndOrientationSwap(file: SafFileItem, localPath: String?): Pair<ImageExifInfo, Boolean> {
        return runCatching {
            val exif = if (localPath != null) {
                ExifInterface(localPath)
            } else {
                context.contentResolver.openInputStream(file.documentUri)?.use { ExifInterface(it) }
            } ?: return@runCatching ImageExifInfo() to false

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
            val orientCode = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            val swapDims = orientCode == ExifInterface.ORIENTATION_ROTATE_90 ||
                orientCode == ExifInterface.ORIENTATION_ROTATE_270 ||
                orientCode == ExifInterface.ORIENTATION_TRANSPOSE ||
                orientCode == ExifInterface.ORIENTATION_TRANSVERSE
            val orient = when (orientCode) {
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
            ) to swapDims
        }.getOrDefault(ImageExifInfo() to false)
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
            val pfd = openReadOnlyPfd(file)
                ?: return@withLock FilePreviewContent.ErrorContent("PDF belgesi açılamadı")
            pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    val count = renderer.pageCount
                    if (count <= 0) return@withLock FilePreviewContent.ErrorContent("PDF boş görünüyor")
                    val safeIndex = requestedPage.coerceIn(0, count - 1)
                    renderer.openPage(safeIndex).use { page ->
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
            val localPath = file.localPath?.takeIf { it.isNotBlank() && File(it).exists() && File(it).canRead() }
            if (localPath != null) mmr.setDataSource(localPath) else mmr.setDataSource(context, file.documentUri)
            duration = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val w = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
            val h = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
            val rot = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (w != null && h != null) {
                res = if (rot == 90 || rot == 270) "${h}×${w}" else "${w}×${h}"
            }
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
            val localPath = file.localPath?.takeIf { it.isNotBlank() && File(it).exists() && File(it).canRead() }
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
        val rawBytes = openReadableStream(file)?.use { input ->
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
        var text = slice.toString(Charsets.UTF_8).removePrefix("\uFEFF")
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
            parseCsvRows(text)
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

    /**
     * Extracts clean readable paragraph text from ZIP-XML Office documents (DOCX / ODT)
     * so opening a Word document shows an instant readable preview instead of raw hex bytes.
     */
    private fun tryExtractXmlDocumentText(file: SafFileItem, ext: String): FilePreviewContent.TextCodeContent? {
        val targetEntry = if (ext == "docx") "word/document.xml" else "content.xml"
        val maxXmlBytes = 512 * 1024
        val xmlString = runCatching {
            openReadableStream(file)?.use { input ->
                ZipInputStream(input).use { zis ->
                    var extracted: String? = null
                    while (true) {
                        val entry = zis.nextEntry ?: break
                        if (entry.name.equals(targetEntry, ignoreCase = true)) {
                            val buf = ByteArray(maxXmlBytes)
                            var total = 0
                            while (total < buf.size) {
                                val r = zis.read(buf, total, buf.size - total)
                                if (r <= 0) break
                                total += r
                            }
                            extracted = buf.copyOf(total).toString(Charsets.UTF_8)
                            break
                        }
                        zis.closeEntry()
                    }
                    extracted
                }
            }
        }.getOrNull() ?: return null

        val plain = extractPlainTextFromOfficeXml(xmlString)
        if (plain.isBlank()) return null

        val lineCount = plain.count { it == '\n' } + 1
        val wordCount = plain.trim().split(Regex("\\s+")).size
        return FilePreviewContent.TextCodeContent(
            file = file,
            text = plain,
            lineCount = lineCount,
            wordCount = wordCount,
            truncated = xmlString.length >= maxXmlBytes - 16
        )
    }

    private fun loadZipEntries(file: SafFileItem): FilePreviewContent.ArchiveContent {
        val entries = mutableListOf<ZipEntryInfo>()
        var total = 0
        openReadableStream(file)?.use { input ->
            ZipInputStream(input).use { zis ->
                while (total < 2_000) {
                    val entry = zis.nextEntry ?: break
                    total++
                    if (entries.size < 250) {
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
        openReadableStream(file)?.use { input ->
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

    companion object {
        private val OFFICE_PARAGRAPH_END = Regex("</w:p>|</text:p>|<w:br\\s*/>|<text:line-break\\s*/>")
        private val OFFICE_TAB = Regex("<w:tab\\s*/>|<text:tab\\s*/>")
        private val XML_TAG = Regex("<[^>]+>")
        private val MULTI_BLANK_LINES = Regex("\n{3,}")

        internal fun extractPlainTextFromOfficeXml(xml: String): String {
            return xml
                .replace(OFFICE_TAB, "\t")
                .replace(OFFICE_PARAGRAPH_END, "\n")
                .replace(XML_TAG, "")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&apos;", "'")
                .replace("&#10;", "\n")
                .replace(MULTI_BLANK_LINES, "\n\n")
                .trim()
        }

        /**
         * RFC-4180 compliant CSV parser with automatic `;` vs `,` delimiter detection
         * (handles Turkish/European Excel exports and quoted commas cleanly).
         */
        internal fun parseCsvRows(text: String, maxRows: Int = 250): List<List<String>> {
            val nonBlank = text.lines().filter { it.isNotBlank() }.take(maxRows)
            if (nonBlank.isEmpty()) return emptyList()
            val header = nonBlank.first()
            val delimiter = if (header.count { it == ';' } > header.count { it == ',' }) ';' else ','
            return nonBlank.map { parseCsvLine(it, delimiter) }
        }

        private fun parseCsvLine(line: String, delimiter: Char): List<String> {
            val cells = mutableListOf<String>()
            val current = StringBuilder()
            var inQuotes = false
            var i = 0
            while (i < line.length) {
                val ch = line[i]
                when {
                    ch == '"' -> {
                        if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                            current.append('"')
                            i++
                        } else {
                            inQuotes = !inQuotes
                        }
                    }
                    ch == delimiter && !inQuotes -> {
                        cells.add(current.toString().trim())
                        current.setLength(0)
                    }
                    else -> current.append(ch)
                }
                i++
            }
            cells.add(current.toString().trim())
            return cells
        }
    }
}
