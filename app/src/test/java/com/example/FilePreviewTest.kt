package com.example

import androidx.compose.ui.geometry.Offset
import com.example.preview.FilePreviewLoader
import com.example.preview.PreviewTransformMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FilePreviewTest {

    @Test
    fun clampPanOffset_returnsZeroAtUnzoomedScale() {
        val clamped = PreviewTransformMath.clampPanOffset(
            offset = Offset(120f, -85f),
            scale = 1.0f,
            containerWidth = 1080f,
            containerHeight = 2400f
        )
        assertEquals(Offset.Zero, clamped)
    }

    @Test
    fun clampPanOffset_boundsPanWithinViewportExtentAtZoom() {
        val clamped = PreviewTransformMath.clampPanOffset(
            offset = Offset(2000f, -3000f),
            scale = 3.0f,
            containerWidth = 1000f,
            containerHeight = 2000f
        )
        // maxPanX = 1000 * 2 * 0.52 = 1040, maxPanY = 2000 * 2 * 0.52 = 2080
        assertEquals(1040f, clamped.x, 0.01f)
        assertEquals(-2080f, clamped.y, 0.01f)
    }

    @Test
    fun doubleTapZoomTarget_focusesAroundTapCentroidAndResetsWhenZoomed() {
        val (zoomScale, zoomOffset) = PreviewTransformMath.doubleTapZoomTarget(
            tapOffset = Offset(200f, 400f),
            containerWidth = 1000f,
            containerHeight = 2000f,
            currentScale = 1f,
            targetZoom = 2.5f
        )
        assertEquals(2.5f, zoomScale, 0.001f)
        // Tapping top-left quadrant shifts content down-right (positive X & Y)
        assertTrue(zoomOffset.x > 0f)
        assertTrue(zoomOffset.y > 0f)

        val (resetScale, resetOffset) = PreviewTransformMath.doubleTapZoomTarget(
            tapOffset = Offset(200f, 400f),
            containerWidth = 1000f,
            containerHeight = 2000f,
            currentScale = 2.5f
        )
        assertEquals(1f, resetScale, 0.001f)
        assertEquals(Offset.Zero, resetOffset)
    }

    @Test
    fun applyElasticEdgeDamping_appliesResistanceAtMissingBoundaries() {
        val dampedRight = PreviewTransformMath.applyElasticEdgeDamping(
            rawX = 100f,
            hasPrev = false,
            hasNext = true
        )
        assertEquals(22f, dampedRight, 0.01f)

        val freeRight = PreviewTransformMath.applyElasticEdgeDamping(
            rawX = 100f,
            hasPrev = true,
            hasNext = true
        )
        assertEquals(100f, freeRight, 0.01f)

        val dampedLeft = PreviewTransformMath.applyElasticEdgeDamping(
            rawX = -100f,
            hasPrev = true,
            hasNext = false
        )
        assertEquals(-22f, dampedLeft, 0.01f)
    }

    @Test
    fun parseCsvRows_handlesQuotedCommasEscapedQuotesAndSemicolonDelimiter() {
        val commaCsv = "Name,City,Note\n\"Ada Lovelace\",\"London, UK\",\"Says \"\"Hello\"\"\""
        val parsedComma = FilePreviewLoader.parseCsvRows(commaCsv)
        assertEquals(2, parsedComma.size)
        assertEquals(listOf("Name", "City", "Note"), parsedComma[0])
        assertEquals(listOf("Ada Lovelace", "London, UK", "Says \"Hello\""), parsedComma[1])

        val semiCsv = """
            Ad;Şehir;Tutar
            "Ali;Veli";İstanbul;125,50
        """.trimIndent()
        val parsedSemi = FilePreviewLoader.parseCsvRows(semiCsv)
        assertEquals(2, parsedSemi.size)
        assertEquals(listOf("Ad", "Şehir", "Tutar"), parsedSemi[0])
        assertEquals(listOf("Ali;Veli", "İstanbul", "125,50"), parsedSemi[1])
    }

    @Test
    fun extractPlainTextFromOfficeXml_preservesParagraphsTabsAndEntities() {
        val docxXml = """
            <w:document><w:body>
                <w:p><w:r><w:t>Merhaba &amp; Hoş Geldiniz</w:t></w:r></w:p>
                <w:p><w:r><w:t>A &lt; B</w:t><w:tab/><w:t>&quot;Test&quot;</w:t></w:r></w:p>
            </w:body></w:document>
        """.trimIndent()
        val text = FilePreviewLoader.extractPlainTextFromOfficeXml(docxXml)
        assertTrue(text.contains("Merhaba & Hoş Geldiniz"))
        assertTrue(text.contains("A < B\t\"Test\""))
    }
}
