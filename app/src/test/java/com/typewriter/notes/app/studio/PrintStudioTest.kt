package com.typewriter.notes.app.studio

import com.typewriter.notes.app.studio.print.PrintMarginScale
import com.typewriter.notes.app.studio.print.PrintPageSize
import com.typewriter.notes.app.studio.print.PrintStudioConfig
import com.typewriter.notes.app.studio.print.VintagePdfRenderer
import com.typewriter.notes.app.studio.typography.VintageTypographyCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PrintStudioTest {

    @Test
    fun `page size presets match exact PostScript point dimensions`() {
        assertEquals(595, PrintPageSize.A4.widthPt)
        assertEquals(842, PrintPageSize.A4.heightPt)

        assertEquals(420, PrintPageSize.A5.widthPt)
        assertEquals(595, PrintPageSize.A5.heightPt)

        assertEquals(298, PrintPageSize.A6.widthPt)
        assertEquals(420, PrintPageSize.A6.heightPt)

        assertEquals(612, PrintPageSize.LETTER.widthPt)
        assertEquals(792, PrintPageSize.LETTER.heightPt)

        assertEquals(288, PrintPageSize.POSTCARD_4X6.widthPt)
        assertEquals(432, PrintPageSize.POSTCARD_4X6.heightPt)

        assertEquals(226, PrintPageSize.RECEIPT.widthPt)
        assertEquals(640, PrintPageSize.RECEIPT.heightPt)

        assertEquals(144, PrintPageSize.BOOKMARK.widthPt)
        assertEquals(504, PrintPageSize.BOOKMARK.heightPt)

        assertEquals(7, PrintPageSize.entries.size)
        for (size in PrintPageSize.entries) {
            assertTrue(size.aspectFloat > 0f)
        }
    }

    @Test
    fun `print studio config defaults match studio specifications`() {
        val config = PrintStudioConfig()
        assertEquals(PrintPageSize.A4, config.pageSize)
        assertEquals(PrintMarginScale.NORMAL, config.marginScale)
        assertEquals(VintageTypographyCatalog.ID_CLASSIC_MONO, config.fontPresetId)
        assertEquals(VintageTypographyCatalog.DEFAULT_INK_ID, config.inkColorId)
        assertTrue(config.showBorder)
        assertTrue(config.showDateStamp)
        assertTrue(config.showPageNumbers)
        assertTrue(config.showHeaderTitle)
    }

    @Test
    fun `pagination splits lines contiguously across multiple pages without clipping`() {
        // Empty input produces single empty slice
        val emptySlices = VintagePdfRenderer.paginateLineBreaks(
            lineTops = intArrayOf(),
            lineBottoms = intArrayOf(),
            firstPageAvailableHeight = 400f,
            subsequentPageAvailableHeight = 500f
        )
        assertEquals(1, emptySlices.size)
        assertEquals(0, emptySlices[0].startLine)
        assertEquals(0, emptySlices[0].endLineExclusive)

        // 10 lines, each 20pt tall (total 200pt). First page fits 50pt (2 lines), subsequent fit 70pt (3 lines)
        val lineCount = 10
        val tops = IntArray(lineCount) { it * 20 }
        val bottoms = IntArray(lineCount) { (it + 1) * 20 }
        val slices = VintagePdfRenderer.paginateLineBreaks(
            lineTops = tops,
            lineBottoms = bottoms,
            firstPageAvailableHeight = 50f,
            subsequentPageAvailableHeight = 70f
        )

        // Page 0: lines [0, 2) = 40pt <= 50pt
        // Page 1: lines [2, 5) = 60pt <= 70pt
        // Page 2: lines [5, 8) = 60pt <= 70pt
        // Page 3: lines [8, 10) = 40pt <= 70pt
        assertEquals(4, slices.size)
        assertEquals(0, slices[0].startLine)
        assertEquals(2, slices[0].endLineExclusive)
        assertEquals(2, slices[1].startLine)
        assertEquals(5, slices[1].endLineExclusive)
        assertEquals(5, slices[2].startLine)
        assertEquals(8, slices[2].endLineExclusive)
        assertEquals(8, slices[3].startLine)
        assertEquals(10, slices[3].endLineExclusive)

        // Oversized single line never stalls pagination
        val oversizedSlices = VintagePdfRenderer.paginateLineBreaks(
            lineTops = intArrayOf(0, 100),
            lineBottoms = intArrayOf(100, 200),
            firstPageAvailableHeight = 20f,
            subsequentPageAvailableHeight = 20f
        )
        assertEquals(2, oversizedSlices.size)
        assertEquals(0, oversizedSlices[0].startLine)
        assertEquals(1, oversizedSlices[0].endLineExclusive)
        assertEquals(1, oversizedSlices[1].startLine)
        assertEquals(2, oversizedSlices[1].endLineExclusive)
    }

    @Test
    fun `margin scaling footer labels and file name helpers behave deterministically`() {
        val compact = VintagePdfRenderer.computeMarginPt(595, PrintMarginScale.COMPACT)
        val normal = VintagePdfRenderer.computeMarginPt(595, PrintMarginScale.NORMAL)
        val wide = VintagePdfRenderer.computeMarginPt(595, PrintMarginScale.WIDE)
        assertTrue(compact < normal)
        assertTrue(normal < wide)

        assertTrue(
            VintagePdfRenderer.computeBodyFontSizePt(PrintPageSize.A4) >
                VintagePdfRenderer.computeBodyFontSizePt(PrintPageSize.BOOKMARK)
        )
        assertEquals("Page 2 of 5", VintagePdfRenderer.formatFooterLabel(2, 5))
        assertEquals("Typewriter_Note", VintagePdfRenderer.suggestedBaseName("   "))
        assertEquals("Midnight_Letter", VintagePdfRenderer.suggestedBaseName("Midnight Letter!"))
        assertTrue(VintagePdfRenderer.formatDateStamp(1735382400000L).matches(Regex("[A-Z]{3} \\d{2}, \\d{4}")))
    }
}
