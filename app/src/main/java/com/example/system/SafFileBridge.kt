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

@Immutable
data class StorageMountOption(
    val label: String,
    val path: String,
    val subtitle: String,
    val isRemovableSd: Boolean = false
) {
    val mountUri: String get() = "${SafFileBridge.LOCAL_URI_PREFIX}$path"
}

class SafFileBridge(private val context: Context) {

    private val skippedDirs = setOf("Android", "LOST.DIR", "System Volume Information", ".thumbnails", ".trash")
    private val priorityDirNames = listOf(
        "Download", "Downloads", "Documents", "DCIM", "Pictures", "Music", "Movies", "Books", "Podcasts", "Recordings"
    )

    fun isLocalMountUri(uriString: String): Boolean = uriString.startsWith(LOCAL_URI_PREFIX)

    fun localPathFromMountUri(uriString: String): String? =
        uriString.takeIf { it.startsWith(LOCAL_URI_PREFIX) }?.removePrefix(LOCAL_URI_PREFIX)

    fun persistTreePermission(treeUri: Uri): String {
        runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(treeUri, flags)
        }
        return extractFolderLabel(treeUri)
    }

    fun extractFolderLabel(treeUri: Uri): String {
        val raw = treeUri.toString()
        if (raw.startsWith(LOCAL_URI_PREFIX)) {
            val file = File(raw.removePrefix(LOCAL_URI_PREFIX))
            return file.name.ifBlank { file.absolutePath }
        }
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull().orEmpty()
        val tail = docId.substringAfterLast(':').substringAfterLast('/').trim()
        return tail.ifBlank { "Bağlı Klasör" }
    }

    /**
     * Multi-strategy storage root discovery for Internal Storage + External SD Cards / USB OTG:
     * 1. StorageManager.storageVolumes (API 30+ directory or /storage/<uuid>)
     * 2. Context.getExternalFilesDirs(null) root extraction (catches SD cards on OEMs where StorageVolume.directory is null)
     * 3. Direct /storage/ scan for readable removable volumes
     */
    fun discoverStorageRoots(): List<Pair<String, File>> {
        val roots = linkedMapOf<String, Pair<String, File>>()

        fun registerRoot(dir: File?, label: String) {
            if (dir == null) return
            val canonical = runCatching { dir.canonicalFile }.getOrDefault(dir)
            if (canonical.exists() && canonical.isDirectory && canonical.canRead()) {
                roots.putIfAbsent(canonical.absolutePath, label to canonical)
            }
        }

        // Strategy 1: StorageManager volumes
        runCatching {
            val sm = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
            sm?.storageVolumes?.forEach { vol ->
                if (vol.state != Environment.MEDIA_MOUNTED && vol.state != Environment.MEDIA_MOUNTED_READ_ONLY) {
                    return@forEach
                }
                val dir: File? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    vol.directory ?: if (vol.isPrimary) Environment.getExternalStorageDirectory() else vol.uuid?.let { File("/storage/$it") }
                } else {
                    if (vol.isPrimary) Environment.getExternalStorageDirectory()
                    else vol.uuid?.let { File("/storage/$it") }
                }
                val label = if (vol.isPrimary) {
                    "Dahili Depolama"
                } else {
                    vol.getDescription(context)?.takeIf { it.isNotBlank() } ?: "SD Kart"
                }
                registerRoot(dir, label)
            }
        }

        // Strategy 2: External files dirs root extraction (/storage/<uuid>/Android/data/... -> /storage/<uuid>)
        runCatching {
            val externalDirs = context.getExternalFilesDirs(null)
            externalDirs?.forEachIndexed { idx, appDir ->
                val path = appDir?.absolutePath ?: return@forEachIndexed
                val androidIdx = path.indexOf("/Android/")
                if (androidIdx > 0) {
                    val volumeRoot = File(path.substring(0, androidIdx))
                    val label = if (idx == 0) "Dahili Depolama" else "SD Kart (${volumeRoot.name})"
                    registerRoot(volumeRoot, label)
                }
            }
        }

        // Strategy 3: Direct /storage scan for removable volumes (e.g. /storage/XXXX-XXXX)
        runCatching {
            val storageDir = File("/storage")
            storageDir.listFiles()?.forEach { candidate ->
                val name = candidate.name
                if (candidate.isDirectory &&
                    name != "self" &&
                    name != "emulated" &&
                    !name.startsWith(".") &&
                    candidate.canRead()
                ) {
                    registerRoot(candidate, "SD Kart ($name)")
                }
            }
        }

        if (roots.isEmpty()) {
            registerRoot(runCatching { Environment.getExternalStorageDirectory() }.getOrNull(), "Dahili Depolama")
        }
        return roots.values.toList()
    }

    /**
     * Returns ready-to-add local storage locations (Full Internal, Download, Documents, DCIM,
     * Full SD Card, SD Card / Download, etc.) that Android SAF normally blocks from being picked.
     */
    fun discoverQuickMountOptions(): List<StorageMountOption> {
        val options = mutableListOf<StorageMountOption>()
        val seenPaths = HashSet<String>()
        val roots = discoverStorageRoots()

        fun addOption(label: String, dir: File, isRemovable: Boolean) {
            val canonical = runCatching { dir.canonicalFile }.getOrDefault(dir)
            if (!canonical.exists() || !canonical.isDirectory || !canonical.canRead()) return
            if (!seenPaths.add(canonical.absolutePath)) return
            val freeSpace = runCatching { SafFileItem.formatBytes(canonical.usableSpace) }.getOrDefault("")
            val subtitle = buildString {
                append(canonical.absolutePath)
                if (freeSpace.isNotBlank()) append(" · $freeSpace boş")
            }
            options.add(
                StorageMountOption(
                    label = label,
                    path = canonical.absolutePath,
                    subtitle = subtitle,
                    isRemovableSd = isRemovable
                )
            )
        }

        for ((volumeLabel, rootDir) in roots) {
            val isSd = volumeLabel != "Dahili Depolama"
            addOption(
                label = if (isSd) "$volumeLabel (Tamamı)" else "Dahili Depolama (Tamamı)",
                dir = rootDir,
                isRemovable = isSd
            )
            val keySubfolders = listOf(
                "Download" to "Download (İndirilenler)",
                "Documents" to "Belgeler (Documents)",
                "DCIM" to "DCIM (Kamera)",
                "Pictures" to "Resimler (Pictures)",
                "Music" to "Müzik (Music)",
                "Movies" to "Videolar (Movies)"
            )
            for ((dirName, friendly) in keySubfolders) {
                val sub = File(rootDir, dirName)
                if (sub.exists() && sub.isDirectory && sub.canRead()) {
                    val label = if (isSd) "$volumeLabel / $dirName" else friendly
                    addOption(label = label, dir = sub, isRemovable = isSd)
                }
            }
        }
        return options
    }

    /**
     * Lists immediate readable child subdirectories for local folder browsing when Full Storage is granted.
     */
    fun listSubdirectories(path: String): List<StorageMountOption> {
        val dir = File(path)
        if (!dir.exists() || !dir.isDirectory || !dir.canRead()) return emptyList()
        return runCatching {
            dir.listFiles()
                ?.filter { it.isDirectory && !it.name.startsWith(".") && it.name !in skippedDirs && it.canRead() }
                ?.sortedBy { it.name.lowercase() }
                ?.map { sub ->
                    StorageMountOption(
                        label = sub.name,
                        path = sub.absolutePath,
                        subtitle = sub.absolutePath,
                        isRemovableSd = !sub.absolutePath.startsWith("/storage/emulated")
                    )
                }.orEmpty()
        }.getOrDefault(emptyList())
    }

    suspend fun indexAllFiles(
        folders: List<MountedFolderEntity>,
        hasAllFilesAccess: Boolean
    ): List<SafFileItem> = withContext(Dispatchers.IO) {
        val results = mutableListOf<SafFileItem>()
        val seenKeys = HashSet<String>()

        // 1. Explicitly mounted local paths first (e.g. Download, specific SD folders)
        if (hasAllFilesAccess) {
            for (folder in folders) {
                val localPath = localPathFromMountUri(folder.uri) ?: continue
                val dir = File(localPath)
                if (dir.exists() && dir.isDirectory && dir.canRead()) {
                    traverseLocalBfs(
                        rootDir = dir,
                        volumeLabel = folder.label,
                        maxDepth = 6,
                        maxItems = results.size + 2500,
                        out = results,
                        seenKeys = seenKeys
                    )
                }
            }

            // 2. Full discovery across Internal Storage + all External SD Cards (Download prioritized first!)
            val roots = discoverStorageRoots()
            val maxPerRoot = if (roots.size > 1) 3000 else 4500
            for ((volumeLabel, rootDir) in roots) {
                traverseLocalBfs(
                    rootDir = rootDir,
                    volumeLabel = volumeLabel,
                    maxDepth = 6,
                    maxItems = results.size + maxPerRoot,
                    out = results,
                    seenKeys = seenKeys
                )
            }
        }

        // 3. SAF document tree folders
        for (folder in folders) {
            if (isLocalMountUri(folder.uri)) continue
            val treeUri = runCatching { Uri.parse(folder.uri) }.getOrNull() ?: continue
            val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: continue
            traverseDirectory(
                treeUri = treeUri,
                parentDocId = rootDocId,
                folderLabel = folder.label,
                depth = 0,
                maxDepth = 4,
                maxItems = results.size + 1000,
                out = results,
                seenKeys = seenKeys
            )
        }
        results
    }

    suspend fun indexMountedFolders(folders: List<MountedFolderEntity>): List<SafFileItem> =
        indexAllFiles(folders = folders, hasAllFilesAccess = false)

    /**
     * Breadth-First Search with priority ordering (Download, Documents, DCIM, etc. scanned first)
     * so large media trees never crowd out Download or SD card folders.
     */
    private fun traverseLocalBfs(
        rootDir: File,
        volumeLabel: String,
        maxDepth: Int,
        maxItems: Int,
        out: MutableList<SafFileItem>,
        seenKeys: MutableSet<String>
    ) {
        val queue = ArrayDeque<Pair<File, Int>>()
        queue.add(rootDir to 0)

        while (queue.isNotEmpty() && out.size < maxItems) {
            val (dir, depth) = queue.removeFirst()
            val children = runCatching { dir.listFiles() }.getOrNull() ?: continue

            val files = mutableListOf<File>()
            val subDirs = mutableListOf<File>()
            for (child in children) {
                val name = child.name
                if (name.isBlank() || name.startsWith(".")) continue
                if (child.isDirectory) {
                    if (depth < maxDepth && name !in skippedDirs && child.canRead()) {
                        subDirs.add(child)
                    }
                } else if (child.isFile) {
                    files.add(child)
                }
            }

            // Sort priority folders first at root level (Download -> Documents -> DCIM -> ...)
            if (depth == 0) {
                subDirs.sortBy { d ->
                    val idx = priorityDirNames.indexOfFirst { it.equals(d.name, ignoreCase = true) }
                    if (idx >= 0) idx else priorityDirNames.size + 1
                }
            }

            // Newest files first within each folder so recent downloads surface immediately
            files.sortByDescending { it.lastModified() }

            for (child in files) {
                if (out.size >= maxItems) break
                val absPath = child.absolutePath
                if (!seenKeys.add("path:$absPath")) continue
                val name = child.name
                val ext = name.substringAfterLast('.', "").lowercase()
                val mime = guessMimeFromExtension(ext)
                val uri = toShareableUri(child)
                val parentLabel = if (depth == 0) {
                    volumeLabel
                } else {
                    val relParent = child.parentFile?.name?.takeIf { it.isNotBlank() }
                    if (relParent != null && !volumeLabel.endsWith(relParent, ignoreCase = true)) {
                        "$volumeLabel / $relParent"
                    } else {
                        volumeLabel
                    }
                }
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

            for (sub in subDirs) {
                queue.add(sub to (depth + 1))
            }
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
                FileFilterFacet.DUPLICATES -> seq.filter { it.sizeBytes > 0L }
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
        val effectiveSort = intent.sort ?: when {
            FileFilterFacet.BIG in intent.fileFilters || FileFilterFacet.HUGE in intent.fileFilters -> SortFacet.SIZE_DESC
            else -> null
        }
        return when (effectiveSort) {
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
            val localTargetDirPath = localPathFromMountUri(targetFolder.uri)
            if (localTargetDirPath != null) {
                val targetDir = File(localTargetDirPath)
                if (!targetDir.exists() || !targetDir.isDirectory) error("Hedef klasör bulunamadı")
                val destFile = File(targetDir, file.name)
                if (file.localPath != null) {
                    val srcFile = File(file.localPath)
                    if (srcFile.renameTo(destFile)) return@runCatching Unit
                    srcFile.inputStream().use { input ->
                        destFile.outputStream().use { output -> input.copyTo(output); output.flush() }
                    }
                    srcFile.delete()
                } else {
                    context.contentResolver.openInputStream(file.documentUri)?.use { input ->
                        destFile.outputStream().use { output -> input.copyTo(output); output.flush() }
                    } ?: error("Kaynak dosya okunamadı")
                    DocumentsContract.deleteDocument(context.contentResolver, file.documentUri)
                }
                return@runCatching Unit
            }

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

    // ---- Folder Navigation, In-Folder Listing & Folder CRUD ----

    suspend fun listRootFolders(
        mountedFolders: List<MountedFolderEntity>,
        hasAllFilesAccess: Boolean
    ): List<FolderEntry> = withContext(Dispatchers.IO) {
        val result = mutableListOf<FolderEntry>()
        val seenIds = HashSet<String>()

        if (hasAllFilesAccess) {
            for (opt in discoverQuickMountOptions()) {
                val dir = File(opt.path)
                if (!dir.exists() || !dir.isDirectory || !dir.canRead()) continue
                val id = "local:${dir.absolutePath}"
                if (!seenIds.add(id)) continue
                val count = runCatching { dir.listFiles()?.count { !it.name.startsWith(".") } ?: 0 }.getOrDefault(0)
                result.add(
                    FolderEntry(
                        id = id,
                        name = opt.label,
                        normalizedName = ZarTokenizer.normalize(opt.label),
                        localPath = dir.absolutePath,
                        treeUri = null,
                        documentId = null,
                        itemCount = count,
                        lastModified = dir.lastModified(),
                        isRemovableSd = opt.isRemovableSd,
                        subtitle = opt.subtitle
                    )
                )
            }
        }

        for (mounted in mountedFolders) {
            val localPath = localPathFromMountUri(mounted.uri)
            if (localPath != null) {
                if (!hasAllFilesAccess) continue
                val dir = File(localPath)
                if (!dir.exists() || !dir.isDirectory || !dir.canRead()) continue
                val id = "local:${dir.absolutePath}"
                if (!seenIds.add(id)) continue
                val count = runCatching { dir.listFiles()?.count { !it.name.startsWith(".") } ?: 0 }.getOrDefault(0)
                result.add(
                    FolderEntry(
                        id = id,
                        name = mounted.label,
                        normalizedName = ZarTokenizer.normalize(mounted.label),
                        localPath = dir.absolutePath,
                        treeUri = null,
                        documentId = null,
                        itemCount = count,
                        lastModified = dir.lastModified(),
                        isRemovableSd = !dir.absolutePath.startsWith("/storage/emulated"),
                        subtitle = dir.absolutePath
                    )
                )
            } else {
                val treeUri = runCatching { Uri.parse(mounted.uri) }.getOrNull() ?: continue
                val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: continue
                val id = "saf:${treeUri}:$docId"
                if (!seenIds.add(id)) continue
                result.add(
                    FolderEntry(
                        id = id,
                        name = mounted.label,
                        normalizedName = ZarTokenizer.normalize(mounted.label),
                        localPath = null,
                        treeUri = treeUri,
                        documentId = docId,
                        itemCount = -1,
                        lastModified = System.currentTimeMillis(),
                        isRemovableSd = false,
                        subtitle = "Bağlı Klasör (SAF)"
                    )
                )
            }
        }
        result
    }

    suspend fun listFolderContents(folder: FolderEntry): Pair<List<FolderEntry>, List<SafFileItem>> =
        withContext(Dispatchers.IO) {
            val subFolders = mutableListOf<FolderEntry>()
            val files = mutableListOf<SafFileItem>()

            if (folder.localPath != null) {
                val dir = File(folder.localPath)
                val children = runCatching { dir.listFiles() }.getOrNull().orEmpty()
                for (child in children) {
                    val name = child.name
                    if (name.isBlank() || name.startsWith(".")) continue
                    if (child.isDirectory) {
                        if (name in skippedDirs || !child.canRead()) continue
                        val count = runCatching { child.listFiles()?.count { !it.name.startsWith(".") } ?: 0 }.getOrDefault(0)
                        subFolders.add(
                            FolderEntry(
                                id = "local:${child.absolutePath}",
                                name = name,
                                normalizedName = ZarTokenizer.normalize(name),
                                localPath = child.absolutePath,
                                treeUri = null,
                                documentId = null,
                                itemCount = count,
                                lastModified = child.lastModified(),
                                isRemovableSd = folder.isRemovableSd,
                                subtitle = "$count öğe"
                            )
                        )
                    } else if (child.isFile) {
                        val absPath = child.absolutePath
                        val ext = name.substringAfterLast('.', "").lowercase()
                        val mime = guessMimeFromExtension(ext)
                        files.add(
                            SafFileItem(
                                documentId = absPath,
                                treeUri = Uri.fromFile(dir),
                                documentUri = toShareableUri(child),
                                name = name,
                                normalizedName = ZarTokenizer.normalize(name),
                                mimeType = mime,
                                sizeBytes = child.length(),
                                lastModified = child.lastModified(),
                                folderLabel = folder.name,
                                extension = ext,
                                category = categorize(mime, ext),
                                localPath = absPath
                            )
                        )
                    }
                }
            } else if (folder.treeUri != null && folder.documentId != null) {
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(folder.treeUri, folder.documentId)
                val projection = arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_SIZE,
                    DocumentsContract.Document.COLUMN_LAST_MODIFIED
                )
                runCatching {
                    context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                        val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                        val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                        val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                        val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                        val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                        while (cursor.moveToNext()) {
                            val docId = if (idIdx >= 0) cursor.getString(idIdx) ?: continue else continue
                            val name = if (nameIdx >= 0) cursor.getString(nameIdx)?.trim().orEmpty() else ""
                            if (name.isBlank() || name.startsWith(".")) continue
                            val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else ""
                            val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L
                            val modified = if (modIdx >= 0) cursor.getLong(modIdx) else 0L

                            if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                                subFolders.add(
                                    FolderEntry(
                                        id = "saf:${folder.treeUri}:$docId",
                                        name = name,
                                        normalizedName = ZarTokenizer.normalize(name),
                                        localPath = null,
                                        treeUri = folder.treeUri,
                                        documentId = docId,
                                        itemCount = -1,
                                        lastModified = modified,
                                        isRemovableSd = false,
                                        subtitle = "Klasör"
                                    )
                                )
                            } else {
                                val ext = name.substringAfterLast('.', "").lowercase()
                                val docUri = DocumentsContract.buildDocumentUriUsingTree(folder.treeUri, docId)
                                files.add(
                                    SafFileItem(
                                        documentId = docId,
                                        treeUri = folder.treeUri,
                                        documentUri = docUri,
                                        name = name,
                                        normalizedName = ZarTokenizer.normalize(name),
                                        mimeType = mime.ifBlank { guessMimeFromExtension(ext) },
                                        sizeBytes = size,
                                        lastModified = modified,
                                        folderLabel = folder.name,
                                        extension = ext,
                                        category = categorize(mime, ext)
                                    )
                                )
                            }
                        }
                    }
                }
            }

            subFolders.sortBy { it.normalizedName }
            files.sortByDescending { it.lastModified }
            subFolders to files
        }

    suspend fun collectFilesInFolder(folder: FolderEntry, maxFiles: Int = 500): List<SafFileItem> =
        withContext(Dispatchers.IO) {
            val out = mutableListOf<SafFileItem>()
            val seen = HashSet<String>()
            if (folder.localPath != null) {
                val dir = File(folder.localPath)
                if (dir.exists() && dir.isDirectory && dir.canRead()) {
                    traverseLocalBfs(dir, folder.name, maxDepth = 4, maxItems = maxFiles, out = out, seenKeys = seen)
                }
            } else if (folder.treeUri != null && folder.documentId != null) {
                traverseDirectory(folder.treeUri, folder.documentId, folder.name, 0, 3, maxFiles, out, seen)
            }
            out
        }

    fun filterAndSortFolders(folders: List<FolderEntry>, intent: CommutativeIntent): List<FolderEntry> {
        var seq = folders.asSequence()
        val queryWords = intent.freeWords.map { ZarTokenizer.normalize(it) }.filter { it.isNotBlank() }
        if (queryWords.isNotEmpty()) {
            seq = seq.filter { f ->
                queryWords.all { q -> f.normalizedName.contains(q) || ZarTokenizer.normalize(f.subtitle).contains(q) }
            }
        }
        val list = seq.toList()
        return when (intent.sort) {
            SortFacet.AZ -> list.sortedBy { it.normalizedName }
            SortFacet.ZA -> list.sortedByDescending { it.normalizedName }
            SortFacet.NEWEST -> list.sortedByDescending { it.lastModified }
            SortFacet.OLDEST -> list.sortedBy { it.lastModified }
            else -> list.sortedBy { it.normalizedName }
        }
    }

    suspend fun createSubfolder(parent: FolderEntry, folderName: String): Result<FolderEntry> =
        withContext(Dispatchers.IO) {
            runCatching {
                val clean = folderName.trim()
                require(clean.isNotBlank()) { "Klasör adı boş olamaz" }
                if (parent.localPath != null) {
                    val created = File(parent.localPath, clean)
                    if (!created.exists() && !created.mkdirs()) error("Klasör oluşturulamadı")
                    FolderEntry(
                        id = "local:${created.absolutePath}",
                        name = created.name,
                        normalizedName = ZarTokenizer.normalize(created.name),
                        localPath = created.absolutePath,
                        treeUri = null,
                        documentId = null,
                        itemCount = 0,
                        lastModified = created.lastModified(),
                        isRemovableSd = parent.isRemovableSd,
                        subtitle = "0 öğe"
                    )
                } else if (parent.treeUri != null && parent.documentId != null) {
                    val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(parent.treeUri, parent.documentId)
                    val createdUri = DocumentsContract.createDocument(
                        context.contentResolver,
                        parentDocUri,
                        DocumentsContract.Document.MIME_TYPE_DIR,
                        clean
                    ) ?: error("Klasör oluşturulamadı")
                    val createdDocId = DocumentsContract.getDocumentId(createdUri)
                    FolderEntry(
                        id = "saf:${parent.treeUri}:$createdDocId",
                        name = clean,
                        normalizedName = ZarTokenizer.normalize(clean),
                        localPath = null,
                        treeUri = parent.treeUri,
                        documentId = createdDocId,
                        itemCount = 0,
                        lastModified = System.currentTimeMillis(),
                        isRemovableSd = false,
                        subtitle = "Klasör"
                    )
                } else {
                    error("Bu konumda yeni klasör oluşturulamıyor")
                }
            }
        }

    suspend fun copyFileIntoFolder(file: SafFileItem, targetFolder: FolderEntry): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (targetFolder.localPath != null) {
                    val destDir = File(targetFolder.localPath)
                    if (!destDir.exists() || !destDir.isDirectory) error("Hedef klasör bulunamadı")
                    val destFile = uniqueFileInDir(destDir, file.name)
                    val sourceStream = if (file.localPath != null) File(file.localPath).inputStream()
                    else context.contentResolver.openInputStream(file.documentUri)
                    sourceStream?.use { input ->
                        destFile.outputStream().use { output -> input.copyTo(output); output.flush() }
                    } ?: error("Kaynak dosya okunamadı")
                } else if (targetFolder.treeUri != null && targetFolder.documentId != null) {
                    val parentUri = DocumentsContract.buildDocumentUriUsingTree(targetFolder.treeUri, targetFolder.documentId)
                    val createdUri = DocumentsContract.createDocument(
                        context.contentResolver,
                        parentUri,
                        file.mimeType,
                        file.name
                    ) ?: error("Hedef dosya oluşturulamadı")
                    val sourceStream = if (file.localPath != null) File(file.localPath).inputStream()
                    else context.contentResolver.openInputStream(file.documentUri)
                    sourceStream?.use { input ->
                        context.contentResolver.openOutputStream(createdUri)?.use { output ->
                            input.copyTo(output)
                            output.flush()
                        } ?: error("Hedef dosyaya yazılamadı")
                    } ?: error("Kaynak dosya okunamadı")
                } else {
                    error("Geçersiz hedef klasör")
                }
                Unit
            }
        }

    suspend fun copyFolderIntoFolder(source: FolderEntry, targetParent: FolderEntry): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val srcPath = source.localPath ?: error("Yalnızca yerel klasörler kopyalanabilir")
                val dstParentPath = targetParent.localPath ?: error("Hedef yerel klasör olmalı")
                val srcDir = File(srcPath)
                val dstDir = uniqueFileInDir(File(dstParentPath), srcDir.name)
                if (dstDir.canonicalPath.startsWith(srcDir.canonicalPath)) {
                    error("Klasör kendi içine kopyalanamaz")
                }
                srcDir.copyRecursively(dstDir, overwrite = false)
                Unit
            }
        }

    suspend fun renameFolder(folder: FolderEntry, newName: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val clean = newName.trim()
                require(clean.isNotBlank()) { "Yeni klasör adı boş olamaz" }
                if (folder.localPath != null) {
                    val src = File(folder.localPath)
                    val dst = File(src.parentFile, clean)
                    if (!src.renameTo(dst)) error("Klasör yeniden adlandırılamadı")
                } else if (folder.treeUri != null && folder.documentId != null) {
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(folder.treeUri, folder.documentId)
                    DocumentsContract.renameDocument(context.contentResolver, docUri, clean)
                        ?: error("Klasör yeniden adlandırılamadı")
                } else {
                    error("Klasör yeniden adlandırılamadı")
                }
                Unit
            }
        }

    suspend fun deleteFolder(folder: FolderEntry): Result<Boolean> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (folder.localPath != null) {
                    File(folder.localPath).deleteRecursively()
                } else if (folder.treeUri != null && folder.documentId != null) {
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(folder.treeUri, folder.documentId)
                    DocumentsContract.deleteDocument(context.contentResolver, docUri)
                } else {
                    false
                }
            }
        }

    private fun uniqueFileInDir(dir: File, originalName: String): File {
        var candidate = File(dir, originalName)
        if (!candidate.exists()) return candidate
        val dot = originalName.lastIndexOf('.')
        val stem = if (dot > 0) originalName.substring(0, dot) else originalName
        val ext = if (dot > 0) originalName.substring(dot) else ""
        var index = 1
        while (candidate.exists()) {
            candidate = File(dir, "$stem ($index)$ext")
            index++
        }
        return candidate
    }

    companion object {
        const val LOCAL_URI_PREFIX = "local:"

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

@Immutable
data class FolderEntry(
    val id: String,
    val name: String,
    val normalizedName: String,
    val localPath: String?,
    val treeUri: Uri?,
    val documentId: String?,
    val itemCount: Int,
    val lastModified: Long,
    val isRemovableSd: Boolean = false,
    val subtitle: String = ""
)
