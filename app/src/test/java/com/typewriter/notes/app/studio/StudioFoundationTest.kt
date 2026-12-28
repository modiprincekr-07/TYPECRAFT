package com.typewriter.notes.app.studio

import com.typewriter.notes.app.data.local.TypecraftFontVariant
import com.typewriter.notes.app.studio.paper.PaperStyleRegistry
import com.typewriter.notes.app.studio.render.PaperSurfaceRenderer
import com.typewriter.notes.app.studio.typography.VintageTypographyCatalog
import com.typewriter.notes.app.ui.theme.CinematicDarkPalette
import com.typewriter.notes.app.ui.theme.TypecraftFonts
import com.typewriter.notes.app.ui.theme.VintagePaperPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioFoundationTest {

    @Test
    fun `paper style registry preserves dark and vintage paper palette defaults`() {
        val darkStyle = PaperStyleRegistry.defaultForPalette(CinematicDarkPalette)
        assertEquals(CinematicDarkPalette.paperSheetPrimary, darkStyle.paperPrimary)
        assertEquals(CinematicDarkPalette.paperSheetSecondary, darkStyle.paperSecondary)
        assertEquals(CinematicDarkPalette.paperGrainColor, darkStyle.grainColor)
        assertEquals(CinematicDarkPalette.paperGrainAlpha, darkStyle.grainAlpha, 0.0001f)
        assertEquals(darkStyle, PaperStyleRegistry.resolveById(null, CinematicDarkPalette))

        val paperStyle = PaperStyleRegistry.defaultForPalette(VintagePaperPalette)
        assertEquals(VintagePaperPalette.paperSheetPrimary, paperStyle.paperPrimary)
        assertEquals(VintagePaperPalette.paperSheetSecondary, paperStyle.paperSecondary)
        assertEquals(VintagePaperPalette.paperGrainColor, paperStyle.grainColor)
        assertEquals(VintagePaperPalette.paperGrainAlpha, paperStyle.grainAlpha, 0.0001f)
        assertEquals(paperStyle, PaperStyleRegistry.resolveById("unknown", VintagePaperPalette))
    }

    @Test
    fun `vintage typography catalog resolves all existing font variants and ink presets`() {
        val classic = VintageTypographyCatalog.fontSpecFor(TypecraftFontVariant.CLASSIC_TYPEWRITER)
        assertEquals(TypecraftFonts.SpecialElite, classic.titleFamily)
        assertEquals(TypecraftFonts.CourierPrime, classic.bodyFamily)

        val technical = VintageTypographyCatalog.fontSpecFor(TypecraftFontVariant.CRISP_TECHNICAL)
        assertEquals(TypecraftFonts.IbmPlexMono, technical.bodyFamily)

        val editorial = VintageTypographyCatalog.fontSpecFor(TypecraftFontVariant.EDITORIAL_SERIF)
        assertEquals(TypecraftFonts.EditorialSerif, editorial.bodyFamily)

        val typography = VintageTypographyCatalog.resolveTypography(classic, fontScale = 1.15f)
        assertTrue(typography.body.fontSize.value > 15f)

        val darkInk = VintageTypographyCatalog.defaultInkForPalette(CinematicDarkPalette)
        assertEquals(CinematicDarkPalette.paperInkPrimary, darkInk.primaryInk)
        assertEquals(CinematicDarkPalette.paperAccentInk, darkInk.accentInk)
    }

    @Test
    fun `paper surface renderer line and width calculations stay bounded`() {
        assertEquals(16, PaperSurfaceRenderer.computeContentWidthPx(surfaceWidthPx = 10, horizontalMarginPx = 20))
        assertEquals(840, PaperSurfaceRenderer.computeContentWidthPx(surfaceWidthPx = 1000, horizontalMarginPx = 80))

        val lines = PaperSurfaceRenderer.computeRuledLinePositions(
            startY = 28f,
            endLimitY = 100f,
            stepPx = 22f
        )
        assertEquals(listOf(28f, 50f, 72f, 94f), lines)
        assertTrue(PaperSurfaceRenderer.computeRuledLinePositions(100f, 50f, 22f).isEmpty())
    }
}
