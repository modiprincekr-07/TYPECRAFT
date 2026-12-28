package com.typewriter.notes.app.studio

import com.typewriter.notes.app.studio.story.StoryAspectRatio
import com.typewriter.notes.app.studio.story.StoryCardConfig
import com.typewriter.notes.app.studio.story.StoryCardRenderer
import com.typewriter.notes.app.studio.story.StoryTextAlignment
import com.typewriter.notes.app.studio.typography.VintageTypographyCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryCardTest {

    @Test
    fun `aspect ratios match exact export pixel dimensions`() {
        assertEquals(1080, StoryAspectRatio.STORY_9_16.widthPx)
        assertEquals(1920, StoryAspectRatio.STORY_9_16.heightPx)
        assertEquals(9f / 16f, StoryAspectRatio.STORY_9_16.aspectFloat, 0.001f)

        assertEquals(1080, StoryAspectRatio.SQUARE_1_1.widthPx)
        assertEquals(1080, StoryAspectRatio.SQUARE_1_1.heightPx)
        assertEquals(1f, StoryAspectRatio.SQUARE_1_1.aspectFloat, 0.001f)

        assertEquals(1080, StoryAspectRatio.PORTRAIT_4_5.widthPx)
        assertEquals(1350, StoryAspectRatio.PORTRAIT_4_5.heightPx)
        assertEquals(4f / 5f, StoryAspectRatio.PORTRAIT_4_5.aspectFloat, 0.001f)
    }

    @Test
    fun `story card config defaults match studio specifications`() {
        val config = StoryCardConfig()
        assertEquals(StoryAspectRatio.STORY_9_16, config.aspectRatio)
        assertEquals(VintageTypographyCatalog.ID_CLASSIC_MONO, config.fontPresetId)
        assertEquals(VintageTypographyCatalog.DEFAULT_INK_ID, config.inkColorId)
        assertEquals(StoryTextAlignment.LEFT, config.textAlignment)
        assertTrue(config.showDateStamp)
        assertTrue(config.showWatermark)
        assertTrue(config.showBorder)
        assertEquals("Typed on Typewriter Notes", StoryCardConfig.WATERMARK_TEXT)
    }

    @Test
    fun `quote selection resolver prefers non-blank selection and falls back to full text`() {
        val body = "First line.\nSelected quote here.\nClosing line."
        val start = body.indexOf("Selected")
        val end = body.indexOf("here.") + "here.".length

        assertEquals(
            "Selected quote here.",
            StoryCardConfig.resolveQuoteSelection(body, start, end)
        )
        assertEquals(
            body,
            StoryCardConfig.resolveQuoteSelection(body, 5, 5)
        )
        // Whitespace-only selection falls back to full note text
        val newlineIdx = body.indexOf('\n')
        assertEquals(
            body,
            StoryCardConfig.resolveQuoteSelection(body, newlineIdx, newlineIdx + 1)
        )
        assertEquals("", StoryCardConfig.resolveQuoteSelection("", 0, 0))
    }

    @Test
    fun `story card renderer sizing and formatting helpers scale across lengths and borders`() {
        val borderInset = StoryCardRenderer.computeBorderInsetPx(1080)
        assertTrue(borderInset > 40f)

        val borderedPad = StoryCardRenderer.computeContentPaddingPx(1080, showBorder = true)
        val unborderedPad = StoryCardRenderer.computeContentPaddingPx(1080, showBorder = false)
        assertTrue(borderedPad > unborderedPad)
        assertTrue(borderedPad > borderInset)

        val baseStory = StoryCardRenderer.computeBaseBodySizePx(1080, StoryAspectRatio.STORY_9_16)
        val baseSquare = StoryCardRenderer.computeBaseBodySizePx(1080, StoryAspectRatio.SQUARE_1_1)
        assertTrue(baseStory >= baseSquare)

        val shortFit = StoryCardRenderer.computeFittedBodySizePx(40, baseStory, 20f)
        val mediumFit = StoryCardRenderer.computeFittedBodySizePx(420, baseStory, 20f)
        val longFit = StoryCardRenderer.computeFittedBodySizePx(1200, baseStory, 20f)
        assertTrue(shortFit > mediumFit)
        assertTrue(mediumFit > longFit)
        assertTrue(longFit >= 20f)

        assertEquals("", StoryCardRenderer.buildAttributionLine("   "))
        assertEquals("— Midnight Dispatch", StoryCardRenderer.buildAttributionLine("  Midnight Dispatch  "))
        assertTrue(StoryCardRenderer.formatDateStamp(1735382400000L).matches(Regex("[A-Z]{3} \\d{2}, \\d{4}")))
    }
}
