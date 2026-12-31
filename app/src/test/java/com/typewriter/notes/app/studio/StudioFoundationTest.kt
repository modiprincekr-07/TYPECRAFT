package com.typewriter.notes.app.studio

import androidx.compose.ui.graphics.luminance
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
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioFoundationTest {

    @Test
    fun `paper style registry exposes 8 procedural styles and migrates legacy ids safely`() {
        val curated = PaperStyleRegistry.curatedStyles
        assertEquals(8, curated.size)
        assertEquals(8, PaperPatternType.entries.size)
        assertEquals(8, curated.map { it.id }.toSet().size)
        assertEquals(8, curated.map { it.patternType }.toSet().size)

        val expectedIds = listOf(
            PaperStyleRegistry.ID_STAMP_STITCHED,
            PaperStyleRegistry.ID_LINEN_WEAVE,
            PaperStyleRegistry.ID_GRID_NOTEBOOK,
            PaperStyleRegistry.ID_RULED_TEXTURED,
            PaperStyleRegistry.ID_FOLDED_LETTER,
            PaperStyleRegistry.ID_POSTAGE_DARK_EDGE,
            PaperStyleRegistry.ID_COLLAGE_JOURNAL,
            PaperStyleRegistry.ID_DISTRESSED_PARCHMENT
        )
        for (id in expectedIds) {
            val resolved = PaperStyleRegistry.resolveById(id, CinematicDarkPalette)
            assertEquals(id, resolved.id)
            assertTrue(resolved.displayName.isNotBlank())
            assertTrue(resolved.description.isNotBlank())
        }

        // Legacy & unknown IDs safely resolve to the default style without crashing
        val legacyIds = listOf(
            null,
            "",
            "unknown",
            "classic_receipt_dark",
            "classic_receipt_ivory",
            "aged_parchment",
            "vintage_cream",
            "old_newspaper",
            "ruled_letter",
            "engineering_grid",
            "dot_grid",
            "air_mail",
            "telegram_paper",
            "receipt_paper",
            "personal_letterhead"
        )
        for (legacyId in legacyIds) {
            assertEquals(PaperStyleRegistry.DEFAULT_STYLE_ID, PaperStyleRegistry.migrateId(legacyId))
            assertEquals(PaperStyleRegistry.defaultStyle, PaperStyleRegistry.resolveById(legacyId, CinematicDarkPalette))
            assertEquals(PaperStyleRegistry.defaultStyle, PaperStyleRegistry.resolveById(legacyId, VintagePaperPalette))
        }
    }

    @Test
    fun `all 8 paper styles preserve readable ink contrast on primary and secondary tones`() {
        val inkLum = CinematicDarkPalette.paperInkPrimary.luminance()
        for (style in PaperStyleRegistry.curatedStyles) {
            val primaryContrast = (style.paperPrimary.luminance() + 0.05f) / (inkLum + 0.05f)
            val secondaryContrast = (style.paperSecondary.luminance() + 0.05f) / (inkLum + 0.05f)
            assertTrue(
                "${style.id} primary contrast too low: $primaryContrast",
                primaryContrast >= 5.0f
            )
            assertTrue(
                "${style.id} secondary contrast too low: $secondaryContrast",
                secondaryContrast >= 4.5f
            )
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
    fun `studio preferences datastore mapper migrates legacy paper ids and clamps typography fields`() {
        val emptyMapped = StudioPreferences.mapPreferences(emptyPreferences())
        assertEquals(PaperStyleRegistry.DEFAULT_STYLE_ID, emptyMapped.paperStyleId)
        assertEquals(TypecraftFontVariant.CLASSIC_TYPEWRITER.storageKey, emptyMapped.fontPresetId)
        assertEquals(VintageTypographyCatalog.DEFAULT_INK_ID, emptyMapped.inkColorId)
        assertEquals(15f, emptyMapped.fontSizeSp, 0.001f)
        assertEquals(0f, emptyMapped.letterSpacingSp, 0.001f)
        assertEquals(1.0f, emptyMapped.lineHeightMultiplier, 0.001f)
        assertFalse(emptyMapped.minimalMode)
        assertFalse(emptyMapped.typingAnimationEnabled)

        val legacyMapped = StudioPreferences.mapPreferences(
            preferencesOf(stringPreferencesKey("paper_style_id") to "air_mail")
        )
        assertEquals(PaperStyleRegistry.DEFAULT_STYLE_ID, legacyMapped.paperStyleId)

        val populated = StudioPreferences.mapPreferences(
            preferencesOf(
                stringPreferencesKey("paper_style_id") to PaperStyleRegistry.ID_STAMP_STITCHED,
                stringPreferencesKey("font_preset_id") to VintageTypographyCatalog.ID_ARCHIVAL_COURIER,
                stringPreferencesKey("ink_color_id") to VintageTypographyCatalog.INK_FADED_BLUE,
                floatPreferencesKey("font_size_sp") to 40f,
                floatPreferencesKey("letter_spacing_sp") to -5f,
                floatPreferencesKey("line_height_multiplier") to 3f,
                booleanPreferencesKey("minimal_mode") to true,
                booleanPreferencesKey("typing_animation_enabled") to true
            )
        )
        assertEquals(PaperStyleRegistry.ID_STAMP_STITCHED, populated.paperStyleId)
        assertEquals(VintageTypographyCatalog.ID_ARCHIVAL_COURIER, populated.fontPresetId)
        assertEquals(VintageTypographyCatalog.INK_FADED_BLUE, populated.inkColorId)
        assertEquals(VintageTypographyCatalog.MAX_FONT_SIZE_SP, populated.fontSizeSp, 0.001f)
        assertEquals(VintageTypographyCatalog.MIN_LETTER_SPACING_SP, populated.letterSpacingSp, 0.001f)
        assertEquals(VintageTypographyCatalog.MAX_LINE_HEIGHT_MULT, populated.lineHeightMultiplier, 0.001f)
        assertTrue(populated.minimalMode)
        assertTrue(populated.typingAnimationEnabled)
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
