package com.typewriter.notes.app.studio.paper

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.typewriter.notes.app.ui.theme.TypecraftColorPalette

/**
 * Pure-code procedural paper texture styles rendered via cached [android.graphics.Bitmap] tiles
 * and crisp resolution-independent Canvas geometry.
 */
enum class PaperPatternType {
    STAMP_STITCHED,
    LINEN_WEAVE,
    GRID_NOTEBOOK,
    RULED_TEXTURED,
    FOLDED_LETTER,
    POSTAGE_DARK_EDGE,
    COLLAGE_JOURNAL,
    DISTRESSED_PARCHMENT
}

/**
 * Procedural paper surface contract used across Studio Mode, Minimal Mode, Settings,
 * Story Cards, Envelopes, Type Garden, and Print/PDF Studio.
 */
@Immutable
data class PaperStyle(
    val id: String,
    val displayName: String,
    val description: String,
    val patternType: PaperPatternType,
    val paperPrimary: Color,
    val paperSecondary: Color,
    val edgeHighlight: Color,
    val edgeShadow: Color,
    val grainColor: Color,
    val grainAlpha: Float,
    val ruledLinesEnabled: Boolean = false,
    val ruledLineColor: Color,
    val ruledLineSpacingDp: Float = 27f,
    val deckleAmplitudeDp: Float = 1.0f,
    val marginGuideColor: Color? = null,
    val borderAccentColor: Color? = null,
    val secondaryAccentColor: Color? = null
)

/**
 * Central registry exposing the 8 ultra-realistic procedural [PaperStyle] textures and safely
 * migrating any legacy or unknown DataStore IDs to the default cotton-lined stationery style.
 */
object PaperStyleRegistry {

    const val ID_STAMP_STITCHED = "stamp_stitched"
    const val ID_LINEN_WEAVE = "linen_weave"
    const val ID_GRID_NOTEBOOK = "grid_notebook"
    const val ID_RULED_TEXTURED = "ruled_textured"
    const val ID_FOLDED_LETTER = "folded_letter"
    const val ID_POSTAGE_DARK_EDGE = "postage_dark_edge"
    const val ID_COLLAGE_JOURNAL = "collage_journal"
    const val ID_DISTRESSED_PARCHMENT = "distressed_parchment"

    const val DEFAULT_STYLE_ID = ID_RULED_TEXTURED

    val stampStitched = PaperStyle(
        id = ID_STAMP_STITCHED,
        displayName = "Kraft Stamp",
        description = "Scalloped kraft stamp with burnt edges and double-stitched brown border",
        patternType = PaperPatternType.STAMP_STITCHED,
        paperPrimary = Color(0xFFD8B888),
        paperSecondary = Color(0xFFC59B62),
        edgeHighlight = Color(0x88FFEED4),
        edgeShadow = Color(0xFFA87942),
        grainColor = Color(0xFF6B4823),
        grainAlpha = 0.095f,
        ruledLinesEnabled = false,
        ruledLineColor = Color(0xFF4E341D).copy(alpha = 0.14f),
        deckleAmplitudeDp = 1.35f,
        borderAccentColor = Color(0xFF4E341D),
        secondaryAccentColor = Color(0xFFA87942)
    )

    val linenWeave = PaperStyle(
        id = ID_LINEN_WEAVE,
        displayName = "Linen Weave",
        description = "Woven oatmeal burlap canvas with tactile warp-and-weft fabric threads",
        patternType = PaperPatternType.LINEN_WEAVE,
        paperPrimary = Color(0xFFD6CBB8),
        paperSecondary = Color(0xFFC2B49C),
        edgeHighlight = Color(0x88F8F1E4),
        edgeShadow = Color(0x885C4E3A),
        grainColor = Color(0xFF6A5C46),
        grainAlpha = 0.075f,
        ruledLinesEnabled = false,
        ruledLineColor = Color(0xFF5D503D).copy(alpha = 0.12f),
        deckleAmplitudeDp = 0.90f,
        secondaryAccentColor = Color(0xFF9C8D74)
    )

    val gridNotebook = PaperStyle(
        id = ID_GRID_NOTEBOOK,
        displayName = "Cream Graph",
        description = "Warm ivory archival sheet with crisp 15dp square taupe graph grid",
        patternType = PaperPatternType.GRID_NOTEBOOK,
        paperPrimary = Color(0xFFF6F2E4),
        paperSecondary = Color(0xFFEDE7D5),
        edgeHighlight = Color(0xCCFFFFFF),
        edgeShadow = Color(0x52645843),
        grainColor = Color(0xFF6D6453),
        grainAlpha = 0.036f,
        ruledLinesEnabled = false,
        ruledLineColor = Color(0xFFCFC8B6),
        ruledLineSpacingDp = 15f,
        deckleAmplitudeDp = 0.65f
    )

    val ruledTextured = PaperStyle(
        id = ID_RULED_TEXTURED,
        displayName = "Embossed Lined",
        description = "Thick pressed-cotton cream stationery with crisp charcoal ruled lines",
        patternType = PaperPatternType.RULED_TEXTURED,
        paperPrimary = Color(0xFFF4EEDB),
        paperSecondary = Color(0xFFEBE2CA),
        edgeHighlight = Color(0xCCFFFDF6),
        edgeShadow = Color(0x585E533F),
        grainColor = Color(0xFF645743),
        grainAlpha = 0.052f,
        ruledLinesEnabled = true,
        ruledLineColor = Color(0xFF2E2D2A).copy(alpha = 0.52f),
        ruledLineSpacingDp = 27f,
        deckleAmplitudeDp = 0.80f
    )

    val foldedLetter = PaperStyle(
        id = ID_FOLDED_LETTER,
        displayName = "Folded Letter",
        description = "Aged 4×2 creased parchment letter with 3D fold ridges and deckled edges",
        patternType = PaperPatternType.FOLDED_LETTER,
        paperPrimary = Color(0xFFEFE3C8),
        paperSecondary = Color(0xFFDFCEAE),
        edgeHighlight = Color(0xB8FFF7E6),
        edgeShadow = Color(0x8A634C2C),
        grainColor = Color(0xFF6E5738),
        grainAlpha = 0.072f,
        ruledLinesEnabled = false,
        ruledLineColor = Color(0xFF6E5738).copy(alpha = 0.12f),
        deckleAmplitudeDp = 1.65f,
        borderAccentColor = Color(0xFFA88C62),
        secondaryAccentColor = Color(0xFF7B5D38)
    )

    val postageDarkEdge = PaperStyle(
        id = ID_POSTAGE_DARK_EDGE,
        displayName = "Aged Postage",
        description = "Mottled taupe parchment stamp with cloudy aging and clean perforated edges",
        patternType = PaperPatternType.POSTAGE_DARK_EDGE,
        paperPrimary = Color(0xFFD7C2A3),
        paperSecondary = Color(0xFFBDA382),
        edgeHighlight = Color(0x88F9EAD4),
        edgeShadow = Color(0xA44F3B24),
        grainColor = Color(0xFF5A452D),
        grainAlpha = 0.078f,
        ruledLinesEnabled = false,
        ruledLineColor = Color(0xFF5A452D).copy(alpha = 0.14f),
        deckleAmplitudeDp = 1.10f,
        secondaryAccentColor = Color(0xFF8C6E4C)
    )

    val collageJournal = PaperStyle(
        id = ID_COLLAGE_JOURNAL,
        displayName = "Collage Journal",
        description = "Dimpled ivory watercolor center framed by layered torn slate, rust & ledger strips",
        patternType = PaperPatternType.COLLAGE_JOURNAL,
        paperPrimary = Color(0xFFF3EFE2),
        paperSecondary = Color(0xFFE9E2D0),
        edgeHighlight = Color(0xCCFFFFFF),
        edgeShadow = Color(0x60544A3A),
        grainColor = Color(0xFF635A4C),
        grainAlpha = 0.048f,
        ruledLinesEnabled = false,
        ruledLineColor = Color(0xFF635A4C).copy(alpha = 0.12f),
        deckleAmplitudeDp = 1.25f,
        borderAccentColor = Color(0xFF9EB2BF),
        secondaryAccentColor = Color(0xFFB96245)
    )

    val distressedParchment = PaperStyle(
        id = ID_DISTRESSED_PARCHMENT,
        displayName = "Antique Cracked",
        description = "Dusty distressed parchment with branching hairline cracks, stains & foxing",
        patternType = PaperPatternType.DISTRESSED_PARCHMENT,
        paperPrimary = Color(0xFFE2D7BE),
        paperSecondary = Color(0xFFCBB896),
        edgeHighlight = Color(0x99FAF2DF),
        edgeShadow = Color(0xAE563F24),
        grainColor = Color(0xFF5E472D),
        grainAlpha = 0.088f,
        ruledLinesEnabled = false,
        ruledLineColor = Color(0xFF5E472D).copy(alpha = 0.14f),
        deckleAmplitudeDp = 1.50f,
        borderAccentColor = Color(0xFF8F5838),
        secondaryAccentColor = Color(0xFF705638)
    )

    /**
     * All 8 curated pure-code procedural paper styles.
     */
    val curatedStyles: List<PaperStyle> = listOf(
        stampStitched,
        linenWeave,
        gridNotebook,
        ruledTextured,
        foldedLetter,
        postageDarkEdge,
        collageJournal,
        distressedParchment
    )

    val availableStyles: List<PaperStyle> = curatedStyles

    val defaultStyle: PaperStyle = ruledTextured

    private val stylesById: Map<String, PaperStyle> = curatedStyles.associateBy { it.id }

    /**
     * Maps any legacy, blank, null, or unrecognized paper ID safely to [DEFAULT_STYLE_ID].
     */
    fun migrateId(id: String?): String =
        if (id != null && stylesById.containsKey(id)) id else DEFAULT_STYLE_ID

    fun defaultForPalette(@Suppress("UNUSED_PARAMETER") colors: TypecraftColorPalette): PaperStyle =
        defaultStyle

    fun resolveById(id: String?, @Suppress("UNUSED_PARAMETER") colors: TypecraftColorPalette): PaperStyle =
        stylesById[migrateId(id)] ?: defaultStyle
}
