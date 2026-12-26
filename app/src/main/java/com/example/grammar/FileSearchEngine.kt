package com.example.grammar

import com.example.system.FileCategory
import com.example.system.FolderEntry
import com.example.system.SafFileItem

/**
 * Pure, high-speed file & folder search, multi-dimensional filtering, relevance ranking,
 * and commutative command mutation engine for Zar's file navigator.
 */
object FileSearchEngine {

    val OFFICE_DOCUMENT_EXTENSIONS: Set<String> = setOf(
        "doc", "docx", "xls", "xlsx", "ppt", "pptx",
        "odt", "ods", "odp", "rtf", "epub", "mobi", "djvu", "fb2",
        "pages", "numbers", "key"
    )

    private val PLAIN_DOCUMENT_EXTENSIONS: Set<String> = setOf(
        "txt", "md", "csv", "rtf"
    )

    val CATEGORY_FACETS: Set<FileFilterFacet> = setOf(
        FileFilterFacet.IMAGE,
        FileFilterFacet.VIDEO,
        FileFilterFacet.AUDIO,
        FileFilterFacet.DOCUMENT,
        FileFilterFacet.CODE,
        FileFilterFacet.ARCHIVE
    )

    val SIZE_FACETS: Set<FileFilterFacet> = setOf(
        FileFilterFacet.BIG,
        FileFilterFacet.HUGE,
        FileFilterFacet.SMALL,
        FileFilterFacet.EMPTY
    )

    val TIME_FACETS: Set<FileFilterFacet> = setOf(
        FileFilterFacet.TODAY,
        FileFilterFacet.WEEK,
        FileFilterFacet.MONTH,
        FileFilterFacet.RECENT,
        FileFilterFacet.OLD
    )

    fun isOfficeDocument(ext: String): Boolean = ext.lowercase() in OFFICE_DOCUMENT_EXTENSIONS

    fun matchesCategory(file: SafFileItem, facet: FileFilterFacet): Boolean {
        val ext = file.extension.lowercase()
        return when (facet) {
            FileFilterFacet.IMAGE -> file.category == FileCategory.IMAGE
            FileFilterFacet.VIDEO -> file.category == FileCategory.VIDEO
            FileFilterFacet.AUDIO -> file.category == FileCategory.AUDIO
            FileFilterFacet.DOCUMENT -> file.category == FileCategory.PDF ||
                ext in OFFICE_DOCUMENT_EXTENSIONS ||
                ext in PLAIN_DOCUMENT_EXTENSIONS
            FileFilterFacet.CODE -> file.category == FileCategory.TEXT_CODE
            FileFilterFacet.ARCHIVE -> file.category == FileCategory.ARCHIVE
            else -> true
        }
    }

    private fun matchesSize(file: SafFileItem, facet: FileFilterFacet): Boolean = when (facet) {
        FileFilterFacet.BIG -> file.sizeBytes >= 5L * 1024L * 1024L
        FileFilterFacet.HUGE -> file.sizeBytes >= 50L * 1024L * 1024L
        FileFilterFacet.SMALL -> file.sizeBytes in 1L..(1024L * 1024L)
        FileFilterFacet.EMPTY -> file.sizeBytes == 0L
        else -> true
    }

    private fun matchesTime(file: SafFileItem, facet: FileFilterFacet, nowMs: Long): Boolean {
        val ageMs = (nowMs - file.lastModified).coerceAtLeast(0L)
        return when (facet) {
            FileFilterFacet.TODAY -> ageMs <= 24L * 3_600_000L
            FileFilterFacet.WEEK -> ageMs <= 7L * 24L * 3_600_000L
            FileFilterFacet.MONTH, FileFilterFacet.RECENT -> ageMs <= 30L * 24L * 3_600_000L
            FileFilterFacet.OLD -> ageMs >= 90L * 24L * 3_600_000L
            else -> true
        }
    }

    fun filterAndSortFiles(
        allFiles: List<SafFileItem>,
        intent: CommutativeIntent,
        fuzzyEnabled: Boolean = true,
        nowMs: Long = System.currentTimeMillis()
    ): List<SafFileItem> {
        if (allFiles.isEmpty()) return emptyList()

        val activeCategories = intent.fileFilters.filter { it in CATEGORY_FACETS }
        val activeSizes = intent.fileFilters.filter { it in SIZE_FACETS }
        val activeTimes = intent.fileFilters.filter { it in TIME_FACETS }
        val duplicatesOnly = FileFilterFacet.DUPLICATES in intent.fileFilters

        // Partition free words into positive search terms and `-excluded` terms
        val positiveWords = mutableListOf<String>()
        val excludedWords = mutableListOf<String>()
        for (rawWord in intent.freeWords) {
            val trimmed = rawWord.trim()
            if (trimmed.startsWith("-") && trimmed.length >= 2) {
                val ex = ZarTokenizer.normalize(trimmed.removePrefix("-"))
                if (ex.isNotBlank()) excludedWords.add(ex)
            } else {
                val norm = ZarTokenizer.normalize(trimmed)
                if (norm.isNotBlank()) positiveWords.add(norm)
            }
        }
        val quotedPhrases = intent.quotedPayloads
            .map { ZarTokenizer.normalize(it) }
            .filter { it.isNotBlank() }

        // Compile wildcard globs once
        val globMatchers: List<Pair<Regex, String>> = intent.globPatterns.map { pattern ->
            val normPattern = ZarTokenizer.normalize(pattern)
            val escaped = Regex.escape(normPattern)
                .replace("\\*", ".*")
                .replace("\\?", ".")
            val bareExt = normPattern.removePrefix("*.").takeIf { normPattern.startsWith("*.") && !it.contains('*') } ?: ""
            Regex("^$escaped$") to bareExt
        }

        // First pass: dimension filters + globs + exclusions + positive query scoring
        val scored = ArrayList<Pair<SafFileItem, Double>>(allFiles.size)

        for (file in allFiles) {
            // 1. Category group (OR within categories)
            if (activeCategories.isNotEmpty() && activeCategories.none { matchesCategory(file, it) }) {
                continue
            }
            // 2. Size group (OR within sizes)
            if (activeSizes.isNotEmpty() && activeSizes.none { matchesSize(file, it) }) {
                continue
            }
            // 3. Time group (OR within times)
            if (activeTimes.isNotEmpty() && activeTimes.none { matchesTime(file, it, nowMs) }) {
                continue
            }
            // 4. Wildcard globs (OR across globs)
            if (globMatchers.isNotEmpty()) {
                val globMatched = globMatchers.any { (regex, bareExt) ->
                    regex.matches(file.normalizedName) ||
                        (bareExt.isNotEmpty() && file.extension.equals(bareExt, ignoreCase = true))
                }
                if (!globMatched) continue
            }
            // 5. Exclusions (NONE may match)
            if (excludedWords.isNotEmpty()) {
                val isExcluded = excludedWords.any { ex ->
                    file.normalizedName.contains(ex) ||
                        file.extension.equals(ex, ignoreCase = true) ||
                        file.normalizedFolderLabel.contains(ex)
                }
                if (isExcluded) continue
            }

            // 6. Quoted exact phrases (ALL must match)
            var relevance = 0.0
            var matchedAll = true
            for (phrase in quotedPhrases) {
                when {
                    file.normalizedName.contains(phrase) -> relevance += 160.0
                    file.normalizedFolderLabel.contains(phrase) -> relevance += 95.0
                    else -> {
                        matchedAll = false
                        break
                    }
                }
            }
            if (!matchedAll) continue

            // 7. Positive free words (ALL must match, scored by stem > name > ext > folder)
            if (positiveWords.isNotEmpty()) {
                val dotIdx = file.name.lastIndexOf('.')
                val rawStem = if (dotIdx > 0) file.name.substring(0, dotIdx) else file.name
                val normStem = if (dotIdx > 0) ZarTokenizer.normalize(rawStem) else file.normalizedName
                val extLower = file.extension.lowercase()

                for (q in positiveWords) {
                    val stemKind = SmartSearchMatcher.match(rawStem, normStem, q, fuzzyEnabled)
                    val fullKind = SmartSearchMatcher.match(file.name, file.normalizedName, q, fuzzyEnabled)
                    val extScore = if (extLower.isNotEmpty() && extLower == q) 140.0 else 0.0
                    val folderKind = SmartSearchMatcher.match(file.folderLabel, file.normalizedFolderLabel, q, fuzzyEnabled)

                    val termBest = maxOf(
                        stemKind.baseScore * 1.2,
                        fullKind.baseScore,
                        extScore,
                        folderKind.baseScore * 0.65
                    )
                    if (termBest <= 0.0) {
                        matchedAll = false
                        break
                    }
                    relevance += termBest
                }
                if (!matchedAll) continue
            }

            scored.add(file to relevance)
        }

        // Live duplicate filtering: keep files whose positive byte size appears >= 2 times in pool
        val finalPool: List<Pair<SafFileItem, Double>> = if (duplicatesOnly) {
            val sizeCounts = HashMap<Long, Int>()
            for ((file, _) in scored) {
                if (file.sizeBytes > 0L) {
                    sizeCounts[file.sizeBytes] = (sizeCounts[file.sizeBytes] ?: 0) + 1
                }
            }
            scored.filter { (file, _) -> file.sizeBytes > 0L && (sizeCounts[file.sizeBytes] ?: 0) >= 2 }
        } else {
            scored
        }

        val hasPositiveQuery = positiveWords.isNotEmpty() || quotedPhrases.isNotEmpty()
        val effectiveSort = intent.sort ?: when {
            duplicatesOnly -> SortFacet.SIZE_DESC
            hasPositiveQuery -> null // Rank by relevance!
            FileFilterFacet.BIG in activeSizes || FileFilterFacet.HUGE in activeSizes -> SortFacet.SIZE_DESC
            else -> SortFacet.NEWEST
        }

        return when (effectiveSort) {
            SortFacet.AZ -> finalPool
                .sortedWith(compareBy<Pair<SafFileItem, Double>> { it.first.normalizedName }.thenByDescending { it.first.lastModified })
                .map { it.first }
            SortFacet.ZA -> finalPool
                .sortedWith(compareByDescending<Pair<SafFileItem, Double>> { it.first.normalizedName }.thenByDescending { it.first.lastModified })
                .map { it.first }
            SortFacet.NEWEST -> finalPool
                .sortedWith(compareByDescending<Pair<SafFileItem, Double>> { it.first.lastModified }.thenBy { it.first.normalizedName })
                .map { it.first }
            SortFacet.OLDEST -> finalPool
                .sortedWith(compareBy<Pair<SafFileItem, Double>> { it.first.lastModified }.thenBy { it.first.normalizedName })
                .map { it.first }
            SortFacet.SIZE_DESC -> finalPool
                .sortedWith(compareByDescending<Pair<SafFileItem, Double>> { it.first.sizeBytes }.thenBy { it.first.normalizedName })
                .map { it.first }
            SortFacet.SIZE_ASC -> finalPool
                .sortedWith(compareBy<Pair<SafFileItem, Double>> { it.first.sizeBytes }.thenBy { it.first.normalizedName })
                .map { it.first }
            SortFacet.TYPE -> finalPool
                .sortedWith(
                    compareBy<Pair<SafFileItem, Double>> { it.first.extension.ifBlank { "zzz" } }
                        .thenBy { it.first.normalizedName }
                )
                .map { it.first }
            null -> finalPool
                .sortedWith(
                    compareByDescending<Pair<SafFileItem, Double>> { it.second }
                        .thenByDescending { it.first.lastModified }
                        .thenBy { it.first.normalizedName }
                )
                .map { it.first }
        }
    }

    fun filterAndSortFolders(
        folders: List<FolderEntry>,
        intent: CommutativeIntent,
        fuzzyEnabled: Boolean = true
    ): List<FolderEntry> {
        if (folders.isEmpty()) return emptyList()

        val positiveWords = mutableListOf<String>()
        val excludedWords = mutableListOf<String>()
        for (rawWord in intent.freeWords) {
            val trimmed = rawWord.trim()
            if (trimmed.startsWith("-") && trimmed.length >= 2) {
                val ex = ZarTokenizer.normalize(trimmed.removePrefix("-"))
                if (ex.isNotBlank()) excludedWords.add(ex)
            } else {
                val norm = ZarTokenizer.normalize(trimmed)
                if (norm.isNotBlank()) positiveWords.add(norm)
            }
        }
        val quotedPhrases = intent.quotedPayloads
            .map { ZarTokenizer.normalize(it) }
            .filter { it.isNotBlank() }

        val scored = ArrayList<Pair<FolderEntry, Double>>(folders.size)

        for (folder in folders) {
            val normSubtitle = ZarTokenizer.normalize(folder.subtitle)

            if (excludedWords.isNotEmpty()) {
                val isExcluded = excludedWords.any { ex ->
                    folder.normalizedName.contains(ex) || normSubtitle.contains(ex)
                }
                if (isExcluded) continue
            }

            var relevance = 0.0
            var matchedAll = true
            for (phrase in quotedPhrases) {
                if (folder.normalizedName.contains(phrase) || normSubtitle.contains(phrase)) {
                    relevance += 150.0
                } else {
                    matchedAll = false
                    break
                }
            }
            if (!matchedAll) continue

            for (q in positiveWords) {
                val nameKind = SmartSearchMatcher.match(folder.name, folder.normalizedName, q, fuzzyEnabled)
                val subKind = SmartSearchMatcher.match(folder.subtitle, normSubtitle, q, fuzzyEnabled)
                val termBest = maxOf(nameKind.baseScore * 1.15, subKind.baseScore * 0.6)
                if (termBest <= 0.0) {
                    matchedAll = false
                    break
                }
                relevance += termBest
            }
            if (!matchedAll) continue

            scored.add(folder to relevance)
        }

        val hasPositiveQuery = positiveWords.isNotEmpty() || quotedPhrases.isNotEmpty()
        return when (intent.sort) {
            SortFacet.AZ -> scored.sortedBy { it.first.normalizedName }.map { it.first }
            SortFacet.ZA -> scored.sortedByDescending { it.first.normalizedName }.map { it.first }
            SortFacet.NEWEST -> scored.sortedWith(
                compareByDescending<Pair<FolderEntry, Double>> { it.first.lastModified }.thenBy { it.first.normalizedName }
            ).map { it.first }
            SortFacet.OLDEST -> scored.sortedWith(
                compareBy<Pair<FolderEntry, Double>> { it.first.lastModified }.thenBy { it.first.normalizedName }
            ).map { it.first }
            SortFacet.SIZE_DESC -> scored.sortedWith(
                compareByDescending<Pair<FolderEntry, Double>> { it.first.itemCount }.thenBy { it.first.normalizedName }
            ).map { it.first }
            SortFacet.SIZE_ASC -> scored.sortedWith(
                compareBy<Pair<FolderEntry, Double>> { it.first.itemCount }.thenBy { it.first.normalizedName }
            ).map { it.first }
            SortFacet.TYPE -> scored.sortedWith(
                compareByDescending<Pair<FolderEntry, Double>> { it.first.isRemovableSd }.thenBy { it.first.normalizedName }
            ).map { it.first }
            null -> if (hasPositiveQuery) {
                scored.sortedWith(
                    compareByDescending<Pair<FolderEntry, Double>> { it.second }.thenBy { it.first.normalizedName }
                ).map { it.first }
            } else {
                scored.sortedBy { it.first.normalizedName }.map { it.first }
            }
        }
    }
}

/**
 * Safe, dot-chain-aware mutator for Zar file commands (`.d`, `.d.vid.size`, `.d .img "fatura" -tmp`).
 * Properly decomposes chained tokens like `.d.vid.size` into atomic units before adding/removing/replacing
 * category, time, size, duplicate, or sort facets so UI controls never produce broken commands.
 */
object FileCommandMutator {

    private val DOMAIN_FILE_TOKENS = setOf(".d", ".dosya", ".dosyalar", ".file", ".files")

    private val CATEGORY_ALIASES: Map<FileFilterFacet, Set<String>> = mapOf(
        FileFilterFacet.IMAGE to setOf(".img", ".resim", ".foto"),
        FileFilterFacet.VIDEO to setOf(".vid", ".video"),
        FileFilterFacet.AUDIO to setOf(".aud", ".sesdosya"),
        FileFilterFacet.DOCUMENT to setOf(".doc", ".belge"),
        FileFilterFacet.CODE to setOf(".code", ".kod", ".metin"),
        FileFilterFacet.ARCHIVE to setOf(".zip", ".arsiv")
    )

    private val SIZE_ALIASES: Map<FileFilterFacet, Set<String>> = mapOf(
        FileFilterFacet.BIG to setOf(".big", ".buyuk"),
        FileFilterFacet.HUGE to setOf(".huge", ".dev"),
        FileFilterFacet.SMALL to setOf(".small", ".kucuk"),
        FileFilterFacet.EMPTY to setOf(".empty", ".bos")
    )

    private val TIME_ALIASES: Map<FileFilterFacet, Set<String>> = mapOf(
        FileFilterFacet.TODAY to setOf(".today", ".bugun"),
        FileFilterFacet.WEEK to setOf(".week", ".hafta"),
        FileFilterFacet.MONTH to setOf(".month", ".ay")
    )

    private val DUP_ALIASES: Set<String> = setOf(".dup", ".yinelenen", ".kopyadosya")

    private val SORT_ALIASES: Map<SortFacet, Set<String>> = mapOf(
        SortFacet.AZ to setOf(".az"),
        SortFacet.ZA to setOf(".za"),
        SortFacet.NEWEST to setOf(".new", ".yeni", ".son", ".recent"),
        SortFacet.OLDEST to setOf(".old", ".eski"),
        SortFacet.SIZE_DESC to setOf(".size", ".boyut"),
        SortFacet.SIZE_ASC to setOf(".smallest", ".enkucuk"),
        SortFacet.TYPE to setOf(".type", ".tur")
    )

    private val ALL_CATEGORY_TOKENS: Set<String> = CATEGORY_ALIASES.values.flatten().toSet()
    private val ALL_SIZE_TOKENS: Set<String> = SIZE_ALIASES.values.flatten().toSet()
    private val ALL_TIME_TOKENS: Set<String> = TIME_ALIASES.values.flatten().toSet()
    private val ALL_SORT_TOKENS: Set<String> = SORT_ALIASES.values.flatten().toSet()
    private val ALL_FILTER_TOKENS: Set<String> = ALL_CATEGORY_TOKENS + ALL_SIZE_TOKENS + ALL_TIME_TOKENS + DUP_ALIASES

    /**
     * True when the raw input targets the Files domain (`.d`, `.d `, `.d.vid`, `.dosya`, etc.).
     */
    fun isFileDomainInput(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return false
        val firstChunk = trimmed.substringBefore(' ').lowercase()
        val firstSeg = if (firstChunk.startsWith(".")) {
            val secondDot = firstChunk.indexOf('.', startIndex = 1)
            if (secondDot > 0) firstChunk.substring(0, secondDot) else firstChunk
        } else {
            firstChunk
        }
        val normFirst = ZarTokenizer.normalize(firstSeg)
        return normFirst in DOMAIN_FILE_TOKENS
    }

    /**
     * Breaks a raw command string into atomic tokens:
     * - Preserves `"quoted phrases"` / `'quoted phrases'` intact.
     * - Splits leading dot-chains (`.d.vid.size` -> `[".d", ".vid", ".size"]`).
     * - Preserves globs (`*.pdf`), exclusions (`-tmp`), filenames (`foo.pdf`), and words intact.
     */
    internal fun flattenTokens(raw: String): List<String> {
        val result = mutableListOf<String>()
        val s = raw.trim()
        var i = 0
        while (i < s.length) {
            while (i < s.length && s[i].isWhitespace()) i++
            if (i >= s.length) break

            val ch = s[i]
            if (ch == '"' || ch == '\'') {
                val quote = ch
                val start = i
                i++
                while (i < s.length && s[i] != quote) i++
                if (i < s.length) i++
                result.add(s.substring(start, i))
                continue
            }

            val start = i
            while (i < s.length && !s[i].isWhitespace()) i++
            val chunk = s.substring(start, i)

            if (chunk.startsWith(".") && chunk.length > 1 && chunk.indexOf('.', 1) > 0) {
                // Split dot-chained segments `.d.vid.size` -> `.d`, `.vid`, `.size`
                val parts = chunk.split('.').filter { it.isNotEmpty() }
                for (p in parts) {
                    result.add(".$p")
                }
            } else {
                result.add(chunk)
            }
        }
        return result
    }

    private fun aliasesFor(facet: FileFilterFacet): Set<String> = when (facet) {
        in CATEGORY_ALIASES -> CATEGORY_ALIASES.getValue(facet)
        in SIZE_ALIASES -> SIZE_ALIASES.getValue(facet)
        in TIME_ALIASES -> TIME_ALIASES.getValue(facet)
        FileFilterFacet.DUPLICATES -> DUP_ALIASES
        FileFilterFacet.RECENT -> setOf(".new", ".yeni", ".recent")
        FileFilterFacet.OLD -> setOf(".old", ".eski")
        else -> setOf(ZarTokenizer.normalize(facet.token))
    }

    private fun ensureFileDomainPrefix(tokens: MutableList<String>) {
        val hasDomain = tokens.any { ZarTokenizer.normalize(it) in DOMAIN_FILE_TOKENS }
        if (!hasDomain) {
            tokens.add(0, ".d")
        }
    }

    /**
     * Replaces any existing category band token with [target] (or clears categories if null).
     * Preserves sort, time/size filters, search text, quotes, and globs.
     */
    fun setCategoryFilter(raw: String, target: FileFilterFacet?): String {
        val tokens = flattenTokens(raw).filterNot {
            ZarTokenizer.normalize(it) in ALL_CATEGORY_TOKENS
        }.toMutableList()
        ensureFileDomainPrefix(tokens)
        if (target != null) {
            tokens.add(1, target.token)
        }
        return formatCommand(tokens)
    }

    /**
     * Toggles a secondary modifier filter (time, size, extra category like AUDIO, or DUPLICATES).
     * Within mutually exclusive groups (Time or Size), tapping a different option swaps cleanly.
     */
    fun toggleModifierFilter(raw: String, facet: FileFilterFacet): String {
        val tokens = flattenTokens(raw).toMutableList()
        ensureFileDomainPrefix(tokens)
        val targetAliases = aliasesFor(facet)
        val alreadyActive = tokens.any { ZarTokenizer.normalize(it) in targetAliases }

        if (alreadyActive) {
            tokens.removeAll { ZarTokenizer.normalize(it) in targetAliases }
        } else {
            when (facet) {
                in FileSearchEngine.TIME_FACETS -> tokens.removeAll { ZarTokenizer.normalize(it) in ALL_TIME_TOKENS }
                in FileSearchEngine.SIZE_FACETS -> tokens.removeAll { ZarTokenizer.normalize(it) in ALL_SIZE_TOKENS }
                else -> Unit
            }
            tokens.add(facet.token)
        }
        return formatCommand(tokens)
    }

    /**
     * Removes a single active filter facet (used by removable × chips in the File Control Dock).
     */
    fun removeFilter(raw: String, facet: FileFilterFacet): String {
        val targetAliases = aliasesFor(facet)
        val tokens = flattenTokens(raw).filterNot { ZarTokenizer.normalize(it) in targetAliases }.toMutableList()
        ensureFileDomainPrefix(tokens)
        return formatCommand(tokens)
    }

    /**
     * Sets or replaces the active sort token. Passing null or SortFacet.NEWEST when already newest
     * replaces cleanly without leaving orphan dot tokens.
     */
    fun setSort(raw: String, sort: SortFacet?): String {
        val tokens = flattenTokens(raw).filterNot {
            ZarTokenizer.normalize(it) in ALL_SORT_TOKENS
        }.toMutableList()
        ensureFileDomainPrefix(tokens)
        if (sort != null && sort != SortFacet.NEWEST) {
            tokens.add(sort.token)
        }
        return formatCommand(tokens)
    }

    /**
     * Resets all file filters, sort, globs, and search query back to clean `.d `.
     */
    fun clearAllFiltersAndSearch(): String = ".d "

    /**
     * Preserves active file filters & sort when entering/exiting folders, clearing only stale
     * free-text search words and globs so the newly entered folder's files appear immediately.
     */
    fun preserveFiltersForFolderNav(raw: String): String {
        val tokens = flattenTokens(raw)
        val kept = mutableListOf<String>()
        for (tok in tokens) {
            val norm = ZarTokenizer.normalize(tok)
            if (norm in DOMAIN_FILE_TOKENS || norm in ALL_FILTER_TOKENS || norm in ALL_SORT_TOKENS) {
                kept.add(tok)
            }
        }
        ensureFileDomainPrefix(kept)
        return formatCommand(kept)
    }

    private fun formatCommand(tokens: List<String>): String {
        val joined = tokens.joinToString(" ").trim()
        return if (joined.isEmpty()) ".d " else "$joined "
    }
}
