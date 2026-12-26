package com.example

import android.net.Uri
import com.example.grammar.CommutativeGrammar
import com.example.grammar.FileCommandMutator
import com.example.grammar.FileFilterFacet
import com.example.grammar.FileSearchEngine
import com.example.grammar.SortFacet
import com.example.grammar.ZarTokenizer
import com.example.system.FolderEntry
import com.example.system.SafFileBridge
import com.example.system.SafFileItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FileSearchEngineTest {

    private val now = 1_760_000_000_000L
    private val dayMs = 24L * 3_600_000L

    private fun fakeFile(
        name: String,
        sizeBytes: Long = 1024L,
        ageDays: Long = 1L,
        folder: String = "Download"
    ): SafFileItem {
        val ext = name.substringAfterLast('.', "").lowercase()
        val mime = SafFileBridge.guessMimeFromExtension(ext)
        val uri = Uri.parse("file:///storage/emulated/0/$folder/$name")
        return SafFileItem(
            documentId = "$folder/$name",
            treeUri = Uri.parse("file:///storage/emulated/0/$folder"),
            documentUri = uri,
            name = name,
            normalizedName = ZarTokenizer.normalize(name),
            mimeType = mime,
            sizeBytes = sizeBytes,
            lastModified = now - ageDays * dayMs,
            folderLabel = folder,
            extension = ext,
            category = SafFileBridge.categorize(mime, ext)
        )
    }

    private fun fakeFolder(
        name: String,
        itemCount: Int = 5,
        ageDays: Long = 2L,
        isSd: Boolean = false
    ): FolderEntry = FolderEntry(
        id = "local:/storage/$name",
        name = name,
        normalizedName = ZarTokenizer.normalize(name),
        localPath = "/storage/$name",
        treeUri = null,
        documentId = null,
        itemCount = itemCount,
        lastModified = now - ageDays * dayMs,
        isRemovableSd = isSd,
        subtitle = "$itemCount öğe"
    )

    @Test
    fun `fuzzy typo, initials, and relevance ranking prioritize exact and prefix matches`() {
        val files = listOf(
            fakeFile("archive_fatura_backup.pdf", ageDays = 0),
            fakeFile("fatura.pdf", ageDays = 20),
            fakeFile("Fatura_2026.pdf", ageDays = 10),
            fakeFile("QuarterlyReport.docx", ageDays = 5)
        )

        // Exact stem ("fatura") beats prefix ("Fatura_2026") beats contains ("archive_fatura_backup") despite being older!
        val exactIntent = CommutativeGrammar.parsePlan(".d fatura").primary
        val ranked = FileSearchEngine.filterAndSortFiles(files, exactIntent, fuzzyEnabled = true, nowMs = now)
        assertEquals(listOf("fatura.pdf", "Fatura_2026.pdf", "archive_fatura_backup.pdf"), ranked.map { it.name })

        // 1-edit typo ("faura" -> "fatura") matches via fuzzy
        val typoIntent = CommutativeGrammar.parsePlan(".d faura").primary
        val typoMatches = FileSearchEngine.filterAndSortFiles(files, typoIntent, fuzzyEnabled = true, nowMs = now)
        assertTrue(typoMatches.any { it.name == "fatura.pdf" })

        // CamelCase initials ("qr" -> "QuarterlyReport.docx")
        val initialsIntent = CommutativeGrammar.parsePlan(".d qr").primary
        val initialsMatches = FileSearchEngine.filterAndSortFiles(files, initialsIntent, fuzzyEnabled = true, nowMs = now)
        assertEquals(listOf("QuarterlyReport.docx"), initialsMatches.map { it.name })
    }

    @Test
    fun `quoted exact phrase and minus exclusion filter precisely`() {
        val files = listOf(
            fakeFile("tax 2026 final.pdf"),
            fakeFile("tax 2026 draft.pdf"),
            fakeFile("tax_notes_2026.txt")
        )

        val intent = CommutativeGrammar.parsePlan(".d \"tax 2026\" -draft").primary
        val result = FileSearchEngine.filterAndSortFiles(files, intent, fuzzyEnabled = true, nowMs = now)
        assertEquals(listOf("tax 2026 final.pdf"), result.map { it.name })
    }

    @Test
    fun `multi-category combines with OR while size and time combine with AND`() {
        val mb = 1024L * 1024L
        val files = listOf(
            fakeFile("photo_big.jpg", sizeBytes = 8 * mb, ageDays = 0),
            fakeFile("photo_small.jpg", sizeBytes = 200_000L, ageDays = 0),
            fakeFile("clip_big.mp4", sizeBytes = 25 * mb, ageDays = 0),
            fakeFile("clip_old.mp4", sizeBytes = 30 * mb, ageDays = 40),
            fakeFile("book_big.pdf", sizeBytes = 12 * mb, ageDays = 0)
        )

        // (.img OR .vid) AND .big AND .today
        val intent = CommutativeGrammar.parsePlan(".d .img .vid .big .today").primary
        val result = FileSearchEngine.filterAndSortFiles(files, intent, nowMs = now)
        assertEquals(listOf("clip_big.mp4", "photo_big.jpg"), result.map { it.name })
    }

    @Test
    fun `office and ebook extensions match DOCUMENT while source code stays in CODE`() {
        val files = listOf(
            fakeFile("proposal.docx"),
            fakeFile("budget.xlsx"),
            fakeFile("slides.pptx"),
            fakeFile("novel.epub"),
            fakeFile("manual.pdf"),
            fakeFile("MainActivity.kt"),
            fakeFile("backup.7z")
        )

        val docIntent = CommutativeGrammar.parsePlan(".d .doc .az").primary
        val docs = FileSearchEngine.filterAndSortFiles(files, docIntent, nowMs = now).map { it.name }
        assertEquals(listOf("budget.xlsx", "manual.pdf", "novel.epub", "proposal.docx", "slides.pptx"), docs)

        val codeIntent = CommutativeGrammar.parsePlan(".d .code").primary
        val codeFiles = FileSearchEngine.filterAndSortFiles(files, codeIntent, nowMs = now).map { it.name }
        assertEquals(listOf("MainActivity.kt"), codeFiles)

        val archiveIntent = CommutativeGrammar.parsePlan(".d .zip").primary
        val archives = FileSearchEngine.filterAndSortFiles(files, archiveIntent, nowMs = now).map { it.name }
        assertEquals(listOf("backup.7z"), archives)
    }

    @Test
    fun `live duplicate filter retains only duplicate positive byte sizes grouped side by side`() {
        val files = listOf(
            fakeFile("unique.pdf", sizeBytes = 5000L),
            fakeFile("copy_a.jpg", sizeBytes = 2048L),
            fakeFile("copy_b.jpg", sizeBytes = 2048L),
            fakeFile("empty_1.txt", sizeBytes = 0L),
            fakeFile("empty_2.txt", sizeBytes = 0L)
        )

        val dupIntent = CommutativeGrammar.parsePlan(".d .dup").primary
        val dups = FileSearchEngine.filterAndSortFiles(files, dupIntent, nowMs = now).map { it.name }
        assertEquals(listOf("copy_a.jpg", "copy_b.jpg"), dups)
    }

    @Test
    fun `all seven sorts work cleanly on files and folders`() {
        val files = listOf(
            fakeFile("zeta.pdf", sizeBytes = 100L, ageDays = 5),
            fakeFile("alpha.mp4", sizeBytes = 900L, ageDays = 1),
            fakeFile("beta.aac", sizeBytes = 500L, ageDays = 10)
        )

        assertEquals(
            listOf("alpha.mp4", "beta.aac", "zeta.pdf"),
            FileSearchEngine.filterAndSortFiles(files, CommutativeGrammar.parsePlan(".d .az").primary, nowMs = now).map { it.name }
        )
        assertEquals(
            listOf("zeta.pdf", "beta.aac", "alpha.mp4"),
            FileSearchEngine.filterAndSortFiles(files, CommutativeGrammar.parsePlan(".d .za").primary, nowMs = now).map { it.name }
        )
        assertEquals(
            listOf("alpha.mp4", "zeta.pdf", "beta.aac"),
            FileSearchEngine.filterAndSortFiles(files, CommutativeGrammar.parsePlan(".d .new").primary, nowMs = now).map { it.name }
        )
        assertEquals(
            listOf("beta.aac", "zeta.pdf", "alpha.mp4"),
            FileSearchEngine.filterAndSortFiles(files, CommutativeGrammar.parsePlan(".d .old").primary, nowMs = now).map { it.name }
        )
        assertEquals(
            listOf("alpha.mp4", "beta.aac", "zeta.pdf"),
            FileSearchEngine.filterAndSortFiles(files, CommutativeGrammar.parsePlan(".d .size").primary, nowMs = now).map { it.name }
        )
        assertEquals(
            listOf("zeta.pdf", "beta.aac", "alpha.mp4"),
            FileSearchEngine.filterAndSortFiles(files, CommutativeGrammar.parsePlan(".d .smallest").primary, nowMs = now).map { it.name }
        )
        assertEquals(
            listOf("beta.aac", "alpha.mp4", "zeta.pdf"),
            FileSearchEngine.filterAndSortFiles(files, CommutativeGrammar.parsePlan(".d .type").primary, nowMs = now).map { it.name }
        )

        val folders = listOf(
            fakeFolder("Docs", itemCount = 12),
            fakeFolder("BackupSD", itemCount = 3, isSd = true),
            fakeFolder("Camera", itemCount = 85)
        )
        val byCount = FileSearchEngine.filterAndSortFolders(folders, CommutativeGrammar.parsePlan(".d .size").primary)
        assertEquals(listOf("Camera", "Docs", "BackupSD"), byCount.map { it.name })
    }

    @Test
    fun `FileCommandMutator handles dot-chained commands and preserves filters across folder navigation`() {
        assertTrue(FileCommandMutator.isFileDomainInput(".d"))
        assertTrue(FileCommandMutator.isFileDomainInput(".d.vid.size"))
        assertTrue(FileCommandMutator.isFileDomainInput(".dosya .img"))
        assertFalse(FileCommandMutator.isFileDomainInput(".m ahmet"))

        // Switching category on a dot-chained query `.d.vid.size` must NOT leave `.vid` behind!
        val switched = FileCommandMutator.setCategoryFilter(".d.vid.size fatura", FileFilterFacet.IMAGE)
        assertEquals(".d .img .size fatura ", switched)
        val parsedSwitched = CommutativeGrammar.parsePlan(switched).primary
        assertEquals(setOf(FileFilterFacet.IMAGE), parsedSwitched.fileFilters)
        assertEquals(SortFacet.SIZE_DESC, parsedSwitched.sort)

        // Swapping mutually exclusive time facets cleanly replaces `.today` with `.week`
        val swappedTime = FileCommandMutator.toggleModifierFilter(".d .today .big", FileFilterFacet.WEEK)
        assertEquals(".d .big .week ", swappedTime)

        // Navigating into a folder preserves `.vid` and `.size`, strips stale free text & exclusions
        val preserved = FileCommandMutator.preserveFiltersForFolderNav(".d.vid.size \"my trip\" -tmp")
        assertEquals(".d .vid .size ", preserved)
    }
}
