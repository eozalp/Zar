package com.example.system

import android.content.Context
import android.content.Intent
import android.os.Environment
import androidx.compose.runtime.Immutable
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@Immutable
data class ArchiveEntryItem(
    val path: String,
    val displayName: String,
    val sizeBytes: Long,
    val isDirectory: Boolean
) {
    val formattedSize: String
        get() = if (isDirectory) "Klasör" else SafFileItem.formatBytes(sizeBytes.coerceAtLeast(0L))
}

@Immutable
data class DuplicateFileGroup(
    val fingerprint: String,
    val sizeBytes: Long,
    val files: List<SafFileItem>
) {
    val wastedBytes: Long get() = sizeBytes * (files.size - 1).coerceAtLeast(0)
    val formattedSize: String get() = SafFileItem.formatBytes(sizeBytes)
    val formattedWasted: String get() = SafFileItem.formatBytes(wastedBytes)
}

/**
 * Real file power tools for Zar:
 * - Peek inside ZIP/JAR/APK archives without extracting
 * - Extract single entry or extract all (zip-slip hardened)
 * - Create ZIP archive from files or folders for instant sharing
 * - Fast two-phase duplicate file detector (size bucket + SHA-256 fingerprint)
 */
object FilePowerTools {

    private const val MAX_ARCHIVE_ENTRIES = 500
    private const val MAX_ZIP_FILES = 250
    private const val MAX_ZIP_BYTES = 150L * 1024L * 1024L
    private const val HASH_SAMPLE_BYTES = 64 * 1024

    fun isInspectableArchive(file: SafFileItem): Boolean {
        val ext = file.extension.lowercase()
        return ext in setOf("zip", "jar", "apk", "epub", "cbz")
    }

    suspend fun inspectArchive(context: Context, archive: SafFileItem): Result<List<ArchiveEntryItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val entries = mutableListOf<ArchiveEntryItem>()
                openFileStream(context, archive)?.use { raw ->
                    ZipInputStream(BufferedInputStream(raw)).use { zis ->
                        var entry = zis.nextEntry
                        while (entry != null && entries.size < MAX_ARCHIVE_ENTRIES) {
                            val cleanPath = entry.name.trimStart('/')
                            if (cleanPath.isNotBlank() && !cleanPath.contains("..")) {
                                val display = cleanPath.trimEnd('/').substringAfterLast('/')
                                entries += ArchiveEntryItem(
                                    path = cleanPath,
                                    displayName = display.ifBlank { cleanPath },
                                    sizeBytes = entry.size.coerceAtLeast(0L),
                                    isDirectory = entry.isDirectory
                                )
                            }
                            zis.closeEntry()
                            entry = zis.nextEntry
                        }
                    }
                } ?: error("Arşiv dosyası açılamadı")
                entries.sortedWith(compareBy<ArchiveEntryItem> { !it.isDirectory }.thenBy { it.path.lowercase() })
            }
        }

    suspend fun extractSingleEntry(
        context: Context,
        archive: SafFileItem,
        entryPath: String
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val baseDir = resolveExtractBaseDir(context, archive.name.substringBeforeLast('.'))
            val safeName = entryPath.substringAfterLast('/').ifBlank { "extracted_file" }
                .replace(Regex("[^a-zA-Z0-9._\\- ]"), "_")
            val outFile = File(baseDir, safeName)
            ensureInsideDir(baseDir, outFile)

            var found = false
            openFileStream(context, archive)?.use { raw ->
                ZipInputStream(BufferedInputStream(raw)).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (entry.name.trimStart('/') == entryPath && !entry.isDirectory) {
                            FileOutputStream(outFile).use { fos ->
                                zis.copyTo(fos, bufferSize = 16 * 1024)
                            }
                            found = true
                            break
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            }
            if (!found) error("Arşiv öğesi bulunamadı: $entryPath")
            outFile
        }
    }

    suspend fun extractAll(context: Context, archive: SafFileItem): Result<Pair<File, Int>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val baseDir = resolveExtractBaseDir(context, archive.name.substringBeforeLast('.'))
                var extractedCount = 0
                openFileStream(context, archive)?.use { raw ->
                    ZipInputStream(BufferedInputStream(raw)).use { zis ->
                        var entry = zis.nextEntry
                        while (entry != null && extractedCount < MAX_ARCHIVE_ENTRIES) {
                            val clean = entry.name.trimStart('/')
                            if (clean.isNotBlank() && !clean.contains("..")) {
                                val target = File(baseDir, clean)
                                ensureInsideDir(baseDir, target)
                                if (entry.isDirectory) {
                                    target.mkdirs()
                                } else {
                                    target.parentFile?.mkdirs()
                                    FileOutputStream(target).use { fos ->
                                        zis.copyTo(fos, bufferSize = 16 * 1024)
                                    }
                                    extractedCount++
                                }
                            }
                            zis.closeEntry()
                            entry = zis.nextEntry
                        }
                    }
                } ?: error("Arşiv açılamadı")
                baseDir to extractedCount
            }
        }

    suspend fun createZipFromFiles(
        context: Context,
        archiveName: String,
        files: List<SafFileItem>
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(files.isNotEmpty()) { "Sıkıştırılacak dosya yok" }
            val outDir = File(context.cacheDir, "shared_zips").apply { mkdirs() }
            val safeBase = archiveName.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_").ifBlank { "zar_arsiv" }
            val outFile = File(outDir, "$safeBase.zip")
            var totalBytes = 0L
            val usedNames = mutableSetOf<String>()

            ZipOutputStream(BufferedOutputStream(FileOutputStream(outFile))).use { zos ->
                for (item in files.take(MAX_ZIP_FILES)) {
                    if (totalBytes + item.sizeBytes > MAX_ZIP_BYTES) break
                    var entryName = item.name.ifBlank { "file" }
                    var suffix = 1
                    while (!usedNames.add(entryName)) {
                        val base = item.name.substringBeforeLast('.', item.name)
                        val ext = item.name.substringAfterLast('.', "")
                        entryName = if (ext.isNotEmpty() && ext != item.name) "${base}_$suffix.$ext" else "${base}_$suffix"
                        suffix++
                    }
                    openFileStream(context, item)?.use { input ->
                        zos.putNextEntry(ZipEntry(entryName))
                        val copied = input.copyTo(zos, bufferSize = 16 * 1024)
                        totalBytes += copied
                        zos.closeEntry()
                    }
                }
            }
            outFile
        }
    }

    suspend fun createZipFromLocalFolder(
        context: Context,
        folderName: String,
        folderPath: String
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val root = File(folderPath)
            require(root.exists() && root.isDirectory) { "Klasör bulunamadı" }
            val outDir = File(context.cacheDir, "shared_zips").apply { mkdirs() }
            val safeBase = folderName.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_").ifBlank { "klasor" }
            val outFile = File(outDir, "$safeBase.zip")
            var count = 0
            var totalBytes = 0L

            ZipOutputStream(BufferedOutputStream(FileOutputStream(outFile))).use { zos ->
                root.walkTopDown()
                    .filter { it.isFile && it.canRead() }
                    .forEach { file ->
                        if (count >= MAX_ZIP_FILES || totalBytes + file.length() > MAX_ZIP_BYTES) return@forEach
                        val rel = file.relativeTo(root).path.replace('\\', '/')
                        zos.putNextEntry(ZipEntry(rel))
                        FileInputStream(file).use { fis ->
                            totalBytes += fis.copyTo(zos, bufferSize = 16 * 1024)
                        }
                        zos.closeEntry()
                        count++
                    }
            }
            require(count > 0) { "Klasör boş, ZIP oluşturulamadı" }
            outFile
        }
    }

    suspend fun findDuplicateFiles(
        context: Context,
        files: List<SafFileItem>
    ): List<DuplicateFileGroup> = withContext(Dispatchers.IO) {
        val sizeBuckets = files
            .filter { it.sizeBytes > 0L }
            .groupBy { it.sizeBytes }
            .filterValues { it.size >= 2 }

        if (sizeBuckets.isEmpty()) return@withContext emptyList()

        val groups = mutableListOf<DuplicateFileGroup>()
        for ((size, candidates) in sizeBuckets) {
            val byHash = mutableMapOf<String, MutableList<SafFileItem>>()
            for (item in candidates) {
                val hash = computeFastFingerprint(context, item) ?: continue
                byHash.getOrPut(hash) { mutableListOf() }.add(item)
            }
            byHash.forEach { (hash, matched) ->
                if (matched.size >= 2) {
                    groups += DuplicateFileGroup(
                        fingerprint = hash,
                        sizeBytes = size,
                        files = matched.sortedByDescending { it.lastModified }
                    )
                }
            }
        }
        groups.sortedByDescending { it.wastedBytes }
    }

    fun shareCachedFile(context: Context, file: File, mimeType: String, chooserTitle: String): Result<Unit> {
        return runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    private fun computeFastFingerprint(context: Context, item: SafFileItem): String? {
        return runCatching {
            val md = MessageDigest.getInstance("SHA-256")
            md.update(item.sizeBytes.toString().toByteArray())
            val localPath = item.localPath?.takeIf { it.isNotBlank() }
                ?: item.documentUri.takeIf { it.scheme == "file" }?.path
            if (localPath != null) {
                val f = File(localPath)
                if (!f.exists() || !f.canRead()) return null
                java.io.RandomAccessFile(f, "r").use { raf ->
                    val len = raf.length()
                    val buf = ByteArray(HASH_SAMPLE_BYTES)
                    if (len <= HASH_SAMPLE_BYTES * 2L) {
                        var read = raf.read(buf)
                        while (read > 0) {
                            md.update(buf, 0, read)
                            read = raf.read(buf)
                        }
                    } else {
                        val headRead = raf.read(buf)
                        if (headRead > 0) md.update(buf, 0, headRead)
                        raf.seek(len - HASH_SAMPLE_BYTES)
                        val tailRead = raf.read(buf)
                        if (tailRead > 0) md.update(buf, 0, tailRead)
                    }
                }
            } else {
                openFileStream(context, item)?.use { input ->
                    val buf = ByteArray(HASH_SAMPLE_BYTES)
                    var remaining = HASH_SAMPLE_BYTES * 2
                    while (remaining > 0) {
                        val read = input.read(buf, 0, minOf(buf.size, remaining))
                        if (read <= 0) break
                        md.update(buf, 0, read)
                        remaining -= read
                    }
                } ?: return null
            }
            md.digest().joinToString("") { "%02x".format(it) }.take(16)
        }.getOrNull()
    }

    private fun openFileStream(context: Context, item: SafFileItem): InputStream? {
        val localPath = item.localPath?.takeIf { it.isNotBlank() }
            ?: item.documentUri.takeIf { it.scheme == "file" }?.path
        if (localPath != null) {
            val f = File(localPath)
            if (f.exists() && f.canRead()) return FileInputStream(f)
        }
        return runCatching { context.contentResolver.openInputStream(item.documentUri) }.getOrNull()
    }

    private fun resolveExtractBaseDir(context: Context, archiveBaseName: String): File {
        val safeSub = archiveBaseName.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_").ifBlank { "arsiv" }
        val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val preferred = File(File(downloads, "ZarExtracted"), safeSub)
        if (runCatching { preferred.mkdirs() || preferred.exists() }.getOrDefault(false) && preferred.canWrite()) {
            return preferred
        }
        return File(File(context.cacheDir, "extracted"), safeSub).apply { mkdirs() }
    }

    private fun ensureInsideDir(baseDir: File, target: File) {
        val baseCanonical = baseDir.canonicalPath
        val targetCanonical = target.canonicalPath
        if (!targetCanonical.startsWith(baseCanonical + File.separator) && targetCanonical != baseCanonical) {
            throw SecurityException("Geçersiz arşiv yolu engellendi")
        }
    }
}
