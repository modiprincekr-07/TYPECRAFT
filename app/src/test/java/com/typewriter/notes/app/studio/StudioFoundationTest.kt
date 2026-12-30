package com.typewriter.notes.app.studio

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.typewriter.notes.app.data.local.StudioPreferences
import com.typewriter.notes.app.data.local.TypecraftFontVariant
import com.typewriter.notes.app.studio.paper.PaperPatternType
import com.typewriter.notes.app.studio.paper.PaperStyleRegistry
import com.typewriter.notes.app.studio.render.PaperSurfaceRenderer
import com.typewriter.notes.app.studio.typography.VintageTypographyCatalog
import com.typewriter.notes.app.ui.theme.CinematicDarkPalette
import com.typewriter.notes.app.ui.theme.TypecraftFonts
import com.typewriter.notes.app.ui.theme.VintagePaperPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
    fun `paper style registry includes all 10 curated procedural styles with unique ids and patterns`() {
        val curated = PaperStyleRegistry.curatedStyles
        assertEquals(10, curated.size)
        assertEquals(10, curated.map { it.id }.toSet().size)
        assertEquals(10, curated.map { it.patternType }.toSet().size)

        val expectedIds = listOf(
            PaperStyleRegistry.ID_AGED_PARCHMENT,
            PaperStyleRegistry.ID_VINTAGE_CREAM,
            PaperStyleRegistry.ID_OLD_NEWSPAPER,
            PaperStyleRegistry.ID_RULED_LETTER,
            PaperStyleRegistry.ID_ENGINEERING_GRID,
            PaperStyleRegistry.ID_DOT_GRID,
            PaperStyleRegistry.ID_AIR_MAIL,
            PaperStyleRegistry.ID_TELEGRAM,
            PaperStyleRegistry.ID_RECEIPT,
            PaperStyleRegistry.ID_LETTERHEAD
        )
        for (id in expectedIds) {
            val resolved = PaperStyleRegistry.resolveById(id, CinematicDarkPalette)
            assertEquals(id, resolved.id)
            assertTrue(resolved.displayName.isNotBlank())
            assertTrue(resolved.patternType != PaperPatternType.CLASSIC_RULED)
        }
    }

    @Test
    fun `vintage typography catalog resolves font presets ink presets and spacing controls`() {
        val classic = VintageTypographyCatalog.fontSpecFor(TypecraftFontVariant.CLASSIC_TYPEWRITER)
        assertEquals(TypecraftFonts.SpecialElite, classic.titleFamily)
        assertEquals(TypecraftFonts.CourierPrime, classic.bodyFamily)

        val technical = VintageTypographyCatalog.fontSpecFor(TypecraftFontVariant.CRISP_TECHNICAL)
        assertEquals(TypecraftFonts.IbmPlexMono, technical.bodyFamily)

        val editorial = VintageTypographyCatalog.fontSpecFor(TypecraftFontVariant.EDITORIAL_SERIF)
        assertEquals(TypecraftFonts.EditorialSerif, editorial.bodyFamily)

        assertEquals(6, VintageTypographyCatalog.allFontSpecs.size)
        assertEquals(6, VintageTypographyCatalog.allFontSpecs.map { it.id }.toSet().size)

        val inkPresets = VintageTypographyCatalog.inkPresets
        assertEquals(5, inkPresets.size)
        assertEquals(5, inkPresets.map { it.id }.toSet().size)
        assertEquals(
            CinematicDarkPalette.paperInkPrimary,
            VintageTypographyCatalog.resolveInkPreset(VintageTypographyCatalog.DEFAULT_INK_ID, CinematicDarkPalette).primaryInk
        )
        assertEquals(
            VintageTypographyCatalog.inkPresets.first { it.id == VintageTypographyCatalog.INK_SEPIA_BROWN },
            VintageTypographyCatalog.resolveInkPreset(VintageTypographyCatalog.INK_SEPIA_BROWN, CinematicDarkPalette)
        )

        val customTypo = VintageTypographyCatalog.buildStudioTypography(
            fontSpec = VintageTypographyCatalog.fontSpecById(VintageTypographyCatalog.ID_DISTRESSED_ELITE),
            fontSizeSp = 19f,
            letterSpacingSp = 0.9f,
            lineHeightMultiplier = 1.30f
        )
        assertEquals(19f, customTypo.body.fontSize.value, 0.01f)
        assertTrue(customTypo.body.letterSpacing.value > 0.9f)
        assertTrue(customTypo.body.lineHeight.value > 35f)
    }

    @Test
    fun `studio preferences datastore mapper preserves Phase 0 defaults and clamps new Phase 1 fields`() {
        val emptyMapped = StudioPreferences.mapPreferences(emptyPreferences())
        assertNull(emptyMapped.paperStyleId)
        assertEquals(TypecraftFontVariant.CLASSIC_TYPEWRITER.storageKey, emptyMapped.fontPresetId)
        assertEquals(VintageTypographyCatalog.DEFAULT_INK_ID, emptyMapped.inkColorId)
        assertEquals(15f, emptyMapped.fontSizeSp, 0.001f)
        assertEquals(0f, emptyMapped.letterSpacingSp, 0.001f)
        assertEquals(1.0f, emptyMapped.lineHeightMultiplier, 0.001f)
        assertFalse(emptyMapped.minimalMode)

        val populated = StudioPreferences.mapPreferences(
            preferencesOf(
                stringPreferencesKey("paper_style_id") to PaperStyleRegistry.ID_AIR_MAIL,
                stringPreferencesKey("font_preset_id") to VintageTypographyCatalog.ID_ARCHIVAL_COURIER,
                stringPreferencesKey("ink_color_id") to VintageTypographyCatalog.INK_FADED_BLUE,
                floatPreferencesKey("font_size_sp") to 40f,
                floatPreferencesKey("letter_spacing_sp") to -5f,
                floatPreferencesKey("line_height_multiplier") to 3f,
                booleanPreferencesKey("minimal_mode") to true
            )
        )
        assertEquals(PaperStyleRegistry.ID_AIR_MAIL, populated.paperStyleId)
        assertEquals(VintageTypographyCatalog.ID_ARCHIVAL_COURIER, populated.fontPresetId)
        assertEquals(VintageTypographyCatalog.INK_FADED_BLUE, populated.inkColorId)
        assertEquals(VintageTypographyCatalog.MAX_FONT_SIZE_SP, populated.fontSizeSp, 0.001f)
        assertEquals(VintageTypographyCatalog.MIN_LETTER_SPACING_SP, populated.letterSpacingSp, 0.001f)
        assertEquals(VintageTypographyCatalog.MAX_LINE_HEIGHT_MULT, populated.lineHeightMultiplier, 0.001f)
        assertTrue(populated.minimalMode)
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
