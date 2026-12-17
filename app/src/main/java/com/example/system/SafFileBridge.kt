package com.example.system

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import androidx.compose.runtime.Immutable
import androidx.core.content.FileProvider
import com.example.data.MountedFolderEntity
import com.example.grammar.CommutativeIntent
import com.example.grammar.FileFilterFacet
import com.example.grammar.SortFacet
import com.example.grammar.ZarTokenizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

enum class FileCategory { IMAGE, VIDEO, AUDIO, PDF, TEXT_CODE, ARCHIVE, OTHER }

@Immutable
data class SafFileItem(
    val documentId: String,
    val treeUri: Uri,
    val documentUri: Uri,
    val name: String,
    val normalizedName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val folderLabel: String,
    val extension: String,
    val category: FileCategory,
    val normalizedFolderLabel: String = ZarTokenizer.normalize(folderLabel),
    val localPath: String? = null
) {
    val formattedSize: String
        get() = formatBytes(sizeBytes)

    companion object {
        fun formatBytes(bytes: Long): String {
            return when {
                bytes >= 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
                bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
                bytes >= 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
                else -> "$bytes B"
            }
        }
    }
}

class SafFileBridge(private val context: Context) {

    private val skippedDirs = setOf("Android", "LOST.DIR", "System Volume Information", ".thumbnails", ".trash")

    fun persistTreePermission(treeUri: Uri): String {
        runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(treeUri, flags)
        }
        return extractFolderLabel(treeUri)
    }

    fun extractFolderLabel(treeUri: Uri): String {
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull().orEmpty()
        val tail = docId.substringAfterLast(':').substringAfterLast('/').trim()
        return tail.ifBlank { "Bağlı Klasör" }
    }

    /**
     * Discovers all mounted storage roots (Internal Storage + External SD Cards / USB OTG)
     * when Android 11+ Full Storage (MANAGE_EXTERNAL_STORAGE) is granted.
     */
    fun discoverStorageRoots(): List<Pair<String, File>> {
        val roots = linkedMapOf<String, Pair<String, File>>()
        runCatching {
            val sm = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
            sm?.storageVolumes?.forEach { vol ->
                if (vol.state != Environment.MEDIA_MOUNTED && vol.state != Environment.MEDIA_MOUNTED_READ_ONLY) {
                    return@forEach
                }
                val dir: File? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    vol.directory
                } else {
                    if (vol.isPrimary) Environment.getExternalStorageDirectory()
                    else vol.uuid?.let { File("/storage/$it") }
                }
                if (dir != null && dir.exists() && dir.canRead()) {
                    val label = if (vol.isPrimary) {
                        "Dahili Depolama"
                    } else {
                        vol.getDescription(context)?.takeIf { it.isNotBlank() } ?: "SD Kart"
                    }
                    roots[dir.absolutePath] = label to dir
                }
            }
        }
        if (roots.isEmpty()) {
            val primary = runCatching { Environment.getExternalStorageDirectory() }.getOrNull()
            if (primary != null && primary.exists() && primary.canRead()) {
                roots[primary.absolutePath] = "Dahili Depolama" to primary
            }
        }
        return roots.values.toList()
    }

    suspend fun indexAllFiles(
        folders: List<MountedFolderEntity>,
        hasAllFilesAccess: Boolean
    ): List<SafFileItem> = withContext(Dispatchers.IO) {
        val results = mutableListOf<SafFileItem>()
        val seenKeys = HashSet<String>()

        if (hasAllFilesAccess) {
            val roots = discoverStorageRoots()
            val maxPerRoot = if (roots.size > 1) 600 else 1000
            for ((volumeLabel, rootDir) in roots) {
                traverseLocalDirectory(
                    dir = rootDir,
                    volumeLabel = volumeLabel,
                    depth = 0,
                    maxDepth = 4,
                    maxItems = results.size + maxPerRoot,
                    out = results,
                    seenKeys = seenKeys
                )
            }
        }

        for (folder in folders) {
            val treeUri = runCatching { Uri.parse(folder.uri) }.getOrNull() ?: continue
            val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: continue
            traverseDirectory(
                treeUri = treeUri,
                parentDocId = rootDocId,
                folderLabel = folder.label,
                depth = 0,
                maxDepth = 3,
                maxItems = results.size + 500,
                out = results,
                seenKeys = seenKeys
            )
        }
        results
    }

    suspend fun indexMountedFolders(folders: List<MountedFolderEntity>): List<SafFileItem> =
        indexAllFiles(folders = folders, hasAllFilesAccess = false)

    private fun traverseLocalDirectory(
        dir: File,
        volumeLabel: String,
        depth: Int,
        maxDepth: Int,
        maxItems: Int,
        out: MutableList<SafFileItem>,
        seenKeys: MutableSet<String>
    ) {
        if (depth > maxDepth || out.size >= maxItems) return
        val children = runCatching { dir.listFiles() }.getOrNull() ?: return
        val subDirs = mutableListOf<File>()

        for (child in children) {
            if (out.size >= maxItems) break
            val name = child.name
            if (name.isBlank() || name.startsWith(".")) continue
            if (child.isDirectory) {
                if (name !in skippedDirs) subDirs.add(child)
            } else if (child.isFile) {
                val absPath = child.absolutePath
                if (!seenKeys.add("path:$absPath")) continue
                val ext = name.substringAfterLast('.', "").lowercase()
                val mime = guessMimeFromExtension(ext)
                val uri = toShareableUri(child)
                val parentLabel = child.parentFile?.name?.takeIf { it.isNotBlank() }?.let {
                    if (depth == 0) volumeLabel else "$volumeLabel / $it"
                } ?: volumeLabel
                out.add(
                    SafFileItem(
                        documentId = absPath,
                        treeUri = Uri.fromFile(dir),
                        documentUri = uri,
                        name = name,
                        normalizedName = ZarTokenizer.normalize(name),
                        mimeType = mime,
                        sizeBytes = child.length(),
                        lastModified = child.lastModified(),
                        folderLabel = parentLabel,
                        extension = ext,
                        category = categorize(mime, ext),
                        localPath = absPath
                    )
                )
            }
        }

        for (sub in subDirs) {
            if (out.size >= maxItems) break
            traverseLocalDirectory(sub, volumeLabel, depth + 1, maxDepth, maxItems, out, seenKeys)
        }
    }

    private fun toShareableUri(file: File): Uri {
        return runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.getOrElse { Uri.fromFile(file) }
    }

    private fun traverseDirectory(
        treeUri: Uri,
        parentDocId: String,
        folderLabel: String,
        depth: Int,
        maxDepth: Int,
        maxItems: Int,
        out: MutableList<SafFileItem>,
        seenKeys: MutableSet<String>
    ) {
        if (depth > maxDepth || out.size >= maxItems) return
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )

        val subDirs = mutableListOf<String>()
        runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                while (cursor.moveToNext() && out.size < maxItems) {
                    val docId = if (idIdx >= 0) cursor.getString(idIdx) ?: continue else continue
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx)?.trim().orEmpty() else ""
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else ""
                    val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L
                    val modified = if (modIdx >= 0) cursor.getLong(modIdx) else 0L

                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        if (!name.startsWith(".")) subDirs.add(docId)
                    } else if (name.isNotBlank()) {
                        val dedupKey = "saf:$name:$size:$modified"
                        if (!seenKeys.add(dedupKey)) continue
                        val ext = name.substringAfterLast('.', "").lowercase()
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        out.add(
                            SafFileItem(
                                documentId = docId,
                                treeUri = treeUri,
                                documentUri = docUri,
                                name = name,
                                normalizedName = ZarTokenizer.normalize(name),
                                mimeType = mime.ifBlank { guessMimeFromExtension(ext) },
                                sizeBytes = size,
                                lastModified = modified,
                                folderLabel = folderLabel,
                                extension = ext,
                                category = categorize(mime, ext)
                            )
                        )
                    }
                }
            }
        }

        for (subId in subDirs) {
            if (out.size >= maxItems) break
            traverseDirectory(treeUri, subId, folderLabel, depth + 1, maxDepth, maxItems, out, seenKeys)
        }
    }

    fun filterAndSort(allFiles: List<SafFileItem>, intent: CommutativeIntent): List<SafFileItem> {
        val now = System.currentTimeMillis()
        var seq = allFiles.asSequence()

        for (filter in intent.fileFilters) {
            seq = when (filter) {
                FileFilterFacet.BIG -> seq.filter { it.sizeBytes >= 5L * 1024L * 1024L }
                FileFilterFacet.HUGE -> seq.filter { it.sizeBytes >= 50L * 1024L * 1024L }
                FileFilterFacet.SMALL -> seq.filter { it.sizeBytes <= 1024L * 1024L }
                FileFilterFacet.EMPTY -> seq.filter { it.sizeBytes == 0L }
                FileFilterFacet.TODAY -> seq.filter { now - it.lastModified <= 24L * 3_600_000L }
                FileFilterFacet.WEEK -> seq.filter { now - it.lastModified <= 7L * 24L * 3_600_000L }
                FileFilterFacet.MONTH -> seq.filter { now - it.lastModified <= 30L * 24L * 3_600_000L }
                FileFilterFacet.RECENT -> seq.filter { now - it.lastModified <= 30L * 24L * 3_600_000L }
                FileFilterFacet.OLD -> seq.filter { now - it.lastModified >= 90L * 24L * 3_600_000L }
                FileFilterFacet.IMAGE -> seq.filter { it.category == FileCategory.IMAGE }
                FileFilterFacet.VIDEO -> seq.filter { it.category == FileCategory.VIDEO }
                FileFilterFacet.AUDIO -> seq.filter { it.category == FileCategory.AUDIO }
                FileFilterFacet.DOCUMENT -> seq.filter { it.category == FileCategory.PDF || it.category == FileCategory.TEXT_CODE }
                FileFilterFacet.CODE -> seq.filter { it.category == FileCategory.TEXT_CODE }
                FileFilterFacet.ARCHIVE -> seq.filter { it.category == FileCategory.ARCHIVE }
            }
        }

        // Apply wildcard globs e.g. *.mp4, *.pdf, fatura*
        if (intent.globPatterns.isNotEmpty()) {
            val regexes = intent.globPatterns.map { pattern ->
                val escaped = Regex.escape(ZarTokenizer.normalize(pattern))
                    .replace("\\*", ".*")
                    .replace("\\?", ".")
                Regex("^$escaped$")
            }
            seq = seq.filter { file ->
                regexes.any { r -> r.matches(file.normalizedName) || file.extension == r.pattern.removePrefix("^.*\\.").removeSuffix("$") }
            }
        }

        // Apply free text search terms (matches filename, extension, or pre-normalized folder label)
        val queryWords = intent.freeWords.map { ZarTokenizer.normalize(it) }.filter { it.isNotBlank() }
        if (queryWords.isNotEmpty()) {
            seq = seq.filter { file ->
                queryWords.all { q -> file.normalizedName.contains(q) || file.extension == q || file.normalizedFolderLabel.contains(q) }
            }
        }

        val filtered = seq.toList()
        return when (intent.sort) {
            SortFacet.AZ -> filtered.sortedBy { it.normalizedName }
            SortFacet.ZA -> filtered.sortedByDescending { it.normalizedName }
            SortFacet.NEWEST -> filtered.sortedByDescending { it.lastModified }
            SortFacet.OLDEST -> filtered.sortedBy { it.lastModified }
            SortFacet.SIZE_DESC -> filtered.sortedByDescending { it.sizeBytes }
            SortFacet.SIZE_ASC -> filtered.sortedBy { it.sizeBytes }
            SortFacet.TYPE -> filtered.sortedWith(compareBy<SafFileItem> { it.extension }.thenBy { it.normalizedName })
            null -> filtered.sortedByDescending { it.lastModified }
        }
    }

    fun inspectSingleUri(uri: Uri): SafFileItem? {
        return runCatching {
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED
            )
            var name = uri.lastPathSegment?.substringAfterLast('/') ?: "Dosya"
            var mime = context.contentResolver.getType(uri).orEmpty()
            var size = 0L
            var modified = System.currentTimeMillis()
            context.contentResolver.query(uri, projection, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val nIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                    val dIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                    if (nIdx >= 0) c.getString(nIdx)?.let { if (it.isNotBlank()) name = it }
                    if (mIdx >= 0) c.getString(mIdx)?.let { if (it.isNotBlank()) mime = it }
                    if (sIdx >= 0) size = c.getLong(sIdx)
                    if (dIdx >= 0) modified = c.getLong(dIdx)
                }
            }
            val ext = name.substringAfterLast('.', "").lowercase()
            val resolvedMime = mime.ifBlank { guessMimeFromExtension(ext) }
            SafFileItem(
                documentId = uri.toString(),
                treeUri = uri,
                documentUri = uri,
                name = name,
                normalizedName = ZarTokenizer.normalize(name),
                mimeType = resolvedMime,
                sizeBytes = size,
                lastModified = modified,
                folderLabel = "Seçili Dosya",
                extension = ext,
                category = categorize(resolvedMime, ext)
            )
        }.getOrNull()
    }

    fun openExternal(file: SafFileItem): Boolean = runCatching {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(file.documentUri, file.mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    fun shareFile(file: SafFileItem): Boolean = runCatching {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = file.mimeType
            putExtra(Intent.EXTRA_STREAM, file.documentUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, file.name).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        true
    }.getOrDefault(false)

    fun shareMultipleFiles(files: List<SafFileItem>): Boolean {
        if (files.isEmpty()) return false
        if (files.size == 1) return shareFile(files.first())
        return runCatching {
            val uris = ArrayList(files.take(20).map { it.documentUri })
            val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "${uris.size} dosya paylaş").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    suspend fun renameFile(file: SafFileItem, newName: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = newName.trim()
            require(clean.isNotBlank()) { "Yeni dosya adı boş olamaz" }
            if (file.localPath != null) {
                val src = File(file.localPath)
                val dst = File(src.parentFile, clean)
                if (!src.renameTo(dst)) error("Dosya yeniden adlandırılamadı")
            } else {
                DocumentsContract.renameDocument(context.contentResolver, file.documentUri, clean)
                    ?: error("Dosya yeniden adlandırılamadı")
            }
            Unit
        }
    }

    suspend fun computeFileInfoSummary(file: SafFileItem): String = withContext(Dispatchers.IO) {
        val sha256 = runCatching {
            val md = java.security.MessageDigest.getInstance("SHA-256")
            val input = if (file.localPath != null) File(file.localPath).inputStream()
            else context.contentResolver.openInputStream(file.documentUri)
            input?.use { stream ->
                val buf = ByteArray(16 * 1024)
                var total = 0L
                while (total < 32L * 1024L * 1024L) {
                    val read = stream.read(buf)
                    if (read <= 0) break
                    md.update(buf, 0, read)
                    total += read
                }
            }
            md.digest().joinToString("") { "%02x".format(it) }.take(16) + "…"
        }.getOrDefault("-")

        val dateStr = java.text.SimpleDateFormat("d MMM yyyy HH:mm", Locale.forLanguageTag("tr"))
            .format(java.util.Date(file.lastModified))
        "${file.name} · ${file.formattedSize} · ${file.mimeType} · $dateStr · SHA-256: $sha256"
    }

    suspend fun deleteFile(file: SafFileItem): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            if (file.localPath != null) {
                File(file.localPath).delete()
            } else {
                DocumentsContract.deleteDocument(context.contentResolver, file.documentUri)
            }
        }
    }

    suspend fun moveFile(file: SafFileItem, targetFolder: MountedFolderEntity): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val targetTreeUri = Uri.parse(targetFolder.uri)
            val targetParentId = DocumentsContract.getTreeDocumentId(targetTreeUri)
            val targetParentUri = DocumentsContract.buildDocumentUriUsingTree(targetTreeUri, targetParentId)
            val createdUri = DocumentsContract.createDocument(
                context.contentResolver,
                targetParentUri,
                file.mimeType,
                file.name
            ) ?: error("Hedef klasörde dosya oluşturulamadı")

            val sourceStream = if (file.localPath != null) File(file.localPath).inputStream()
            else context.contentResolver.openInputStream(file.documentUri)

            sourceStream?.use { input ->
                context.contentResolver.openOutputStream(createdUri)?.use { output ->
                    input.copyTo(output)
                    output.flush()
                } ?: error("Hedef dosyaya yazılamadı")
            } ?: error("Kaynak dosya okunamadı")

            if (file.localPath != null) {
                File(file.localPath).delete()
            } else {
                DocumentsContract.deleteDocument(context.contentResolver, file.documentUri)
            }
            Unit
        }
    }

    companion object {
        fun categorize(mime: String, ext: String): FileCategory {
            val m = mime.lowercase()
            return when {
                m.startsWith("image/") || ext in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic") -> FileCategory.IMAGE
                m.startsWith("video/") || ext in setOf("mp4", "mkv", "webm", "mov", "3gp", "avi") -> FileCategory.VIDEO
                m.startsWith("audio/") || ext in setOf("mp3", "wav", "m4a", "ogg", "flac", "aac") -> FileCategory.AUDIO
                m == "application/pdf" || ext == "pdf" -> FileCategory.PDF
                ext in setOf("zip", "jar", "apk") || m == "application/zip" -> FileCategory.ARCHIVE
                m.startsWith("text/") || ext in setOf(
                    "txt", "md", "json", "csv", "xml", "yaml", "yml", "log",
                    "kt", "java", "py", "js", "ts", "html", "css", "ini", "sh", "sql", "gradle"
                ) -> FileCategory.TEXT_CODE
                else -> FileCategory.OTHER
            }
        }

        fun guessMimeFromExtension(ext: String): String = when (ext) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "mp4" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "m4a" -> "audio/mp4"
            "pdf" -> "application/pdf"
            "json" -> "application/json"
            "csv" -> "text/csv"
            "html" -> "text/html"
            "txt", "md", "log", "kt", "py", "js", "xml", "yaml" -> "text/plain"
            "zip" -> "application/zip"
            else -> "application/octet-stream"
        }
    }
}
