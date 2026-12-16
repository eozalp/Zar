package com.example.preview

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.media.MediaMetadataRetriever
import android.os.ParcelFileDescriptor
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.system.FileCategory
import com.example.system.SafFileItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.zip.ZipInputStream

data class ZipEntryInfo(
    val name: String,
    val sizeBytes: Long,
    val isDirectory: Boolean
)

sealed class FilePreviewContent {
    data object Loading : FilePreviewContent()

    data class ImageContent(
        val file: SafFileItem,
        val widthPx: Int,
        val heightPx: Int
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
        val resolution: String
    ) : FilePreviewContent()

    data class AudioContent(
        val file: SafFileItem,
        val title: String,
        val artist: String,
        val durationMs: Long
    ) : FilePreviewContent()

    data class TextCodeContent(
        val file: SafFileItem,
        val text: String,
        val isJsonFormatted: Boolean = false,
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
        val sha256Short: String,
        val hexHeader: String
    ) : FilePreviewContent()

    data class ErrorContent(val message: String) : FilePreviewContent()
}

class FilePreviewLoader(private val context: Context) {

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

    private fun loadImageInfo(file: SafFileItem): FilePreviewContent.ImageContent {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(file.documentUri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)
        }
        return FilePreviewContent.ImageContent(
            file = file,
            widthPx = opts.outWidth.coerceAtLeast(0),
            heightPx = opts.outHeight.coerceAtLeast(0)
        )
    }

    fun loadPdfPage(file: SafFileItem, requestedPage: Int): FilePreviewContent {
        val pfd: ParcelFileDescriptor = context.contentResolver.openFileDescriptor(file.documentUri, "r")
            ?: return FilePreviewContent.ErrorContent("PDF belgesi açılamadı")
        pfd.use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                val count = renderer.pageCount
                if (count <= 0) return FilePreviewContent.ErrorContent("PDF boş görünüyor")
                val safeIndex = requestedPage.coerceIn(0, count - 1)
                renderer.openPage(safeIndex).use { page ->
                    val scale = 2
                    val width = (page.width * scale).coerceAtMost(1600)
                    val height = (page.height * scale).coerceAtMost(2200)
                    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bmp)
                    canvas.drawColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    return FilePreviewContent.PdfContent(
                        file = file,
                        pageCount = count,
                        currentPage = safeIndex,
                        pageBitmap = bmp.asImageBitmap()
                    )
                }
            }
        }
    }

    private fun loadVideoInfo(file: SafFileItem): FilePreviewContent.VideoContent {
        val mmr = MediaMetadataRetriever()
        var duration = 0L
        var res = ""
        runCatching {
            mmr.setDataSource(context, file.documentUri)
            duration = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val w = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
            val h = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
            if (w != null && h != null) res = "${w}×${h}"
        }
        runCatching { mmr.release() }
        return FilePreviewContent.VideoContent(file, duration, res)
    }

    private fun loadAudioInfo(file: SafFileItem): FilePreviewContent.AudioContent {
        val mmr = MediaMetadataRetriever()
        var title = file.name.substringBeforeLast('.')
        var artist = file.folderLabel
        var duration = 0L
        runCatching {
            mmr.setDataSource(context, file.documentUri)
            mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }?.let { title = it }
            mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() }?.let { artist = it }
            duration = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        }
        runCatching { mmr.release() }
        return FilePreviewContent.AudioContent(file, title, artist, duration)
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

        if (file.extension == "json") {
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

        val csvRows = if (file.extension == "csv") {
            text.lines()
                .filter { it.isNotBlank() }
                .take(150)
                .map { line -> line.split(',').map { it.trim().trim('"') } }
        } else emptyList()

        return FilePreviewContent.TextCodeContent(
            file = file,
            text = text,
            isJsonFormatted = jsonFormatted,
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
        val headerBytes = ByteArray(64)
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
        val digest = md.digest().joinToString("") { "%02x".format(it) }.take(16)
        val hex = headerBytes.copyOf(headerLen)
            .toList()
            .chunked(8)
            .joinToString("\n") { chunk -> chunk.joinToString(" ") { "%02X".format(it) } }
        return FilePreviewContent.BinaryContent(file, digest, hex)
    }
}
