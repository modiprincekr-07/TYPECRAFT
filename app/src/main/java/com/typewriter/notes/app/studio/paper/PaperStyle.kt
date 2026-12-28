package com.typewriter.notes.app.studio.paper

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.typewriter.notes.app.ui.theme.CinematicDarkPalette
import com.typewriter.notes.app.ui.theme.TypecraftColorPalette
import com.typewriter.notes.app.ui.theme.VintagePaperPalette

/**
 * Procedural Canvas surface patterns rendered without heavy bitmap assets.
 */
enum class PaperPatternType {
    CLASSIC_RULED,
    AGED_PARCHMENT,
    VINTAGE_CREAM,
    OLD_NEWSPAPER,
    RULED_LETTER,
    ENGINEERING_GRID,
    DOT_GRID,
    AIR_MAIL,
    TELEGRAM,
    RECEIPT,
    LETTERHEAD
}

/**
 * Procedural Canvas paper surface contract for the Editor, Paper Styles, Story Cards,
 * and Print/PDF Studio without altering existing Dark or Vintage Paper defaults.
 */
@Immutable
data class PaperStyle(
    val id: String,
    val displayName: String,
    val description: String,
    val patternType: PaperPatternType = PaperPatternType.CLASSIC_RULED,
    val paperPrimary: Color,
    val paperSecondary: Color,
    val edgeHighlight: Color,
    val edgeShadow: Color,
    val grainColor: Color,
    val grainAlpha: Float,
    val ruledLinesEnabled: Boolean = true,
    val ruledLineColor: Color,
    val ruledLineSpacingDp: Float = 22f,
    val deckleAmplitudeDp: Float = 1.15f,
    val marginGuideColor: Color? = null,
    val borderAccentColor: Color? = null,
    val secondaryAccentColor: Color? = null
)

/**
 * Central registry resolving procedural [PaperStyle] definitions from active theme palettes
 * and the curated 10-style Vintage Writing Studio paper collection.
 */
object PaperStyleRegistry {

    const val DEFAULT_DARK_STYLE_ID = "classic_receipt_dark"
    const val DEFAULT_PAPER_STYLE_ID = "classic_receipt_ivory"

    const val ID_AGED_PARCHMENT = "aged_parchment"
    const val ID_VINTAGE_CREAM = "vintage_cream"
    const val ID_OLD_NEWSPAPER = "old_newspaper"
    const val ID_RULED_LETTER = "ruled_letter"
    const val ID_ENGINEERING_GRID = "engineering_grid"
    const val ID_DOT_GRID = "dot_grid"
    const val ID_AIR_MAIL = "air_mail"
    const val ID_TELEGRAM = "telegram_paper"
    const val ID_RECEIPT = "receipt_paper"
    const val ID_LETTERHEAD = "personal_letterhead"

    fun defaultForPalette(colors: TypecraftColorPalette): PaperStyle = PaperStyle(
        id = if (colors.isDark) DEFAULT_DARK_STYLE_ID else DEFAULT_PAPER_STYLE_ID,
        displayName = if (colors.isDark) "Studio Default" else "Studio Paper",
        description = "Warm cellulose receipt sheet with subtle ruled ink guides",
        patternType = PaperPatternType.CLASSIC_RULED,
        paperPrimary = colors.paperSheetPrimary,
        paperSecondary = colors.paperSheetSecondary,
        edgeHighlight = colors.paperSheetEdgeHighlight,
        edgeShadow = colors.paperSheetEdgeShadow,
        grainColor = colors.paperGrainColor,
        grainAlpha = colors.paperGrainAlpha,
        ruledLinesEnabled = true,
        ruledLineColor = colors.paperInkSecondary.copy(alpha = if (colors.isDark) 0.065f else 0.048f),
        ruledLineSpacingDp = 22f,
        deckleAmplitudeDp = 1.15f
    )

    val defaultDarkStyle: PaperStyle = defaultForPalette(CinematicDarkPalette)
    val defaultVintagePaperStyle: PaperStyle = defaultForPalette(VintagePaperPalette)

    val agedParchment = PaperStyle(
        id = ID_AGED_PARCHMENT,
        displayName = "Aged Parchment",
        description = "Warm yellowed manuscript sheet with antique edge patina",
        patternType = PaperPatternType.AGED_PARCHMENT,
        paperPrimary = Color(0xFFE6D5AE),
        paperSecondary = Color(0xFFCBB282),
        edgeHighlight = Color(0x99FFF5DC),
        edgeShadow = Color(0xA64B371E),
        grainColor = Color(0xFF6B4F2B),
        grainAlpha = 0.088f,
        ruledLinesEnabled = false,
        ruledLineColor = Color(0xFF6B4F2B).copy(alpha = 0.05f),
        deckleAmplitudeDp = 1.55f,
        secondaryAccentColor = Color(0xFF8C693E)
    )

    val vintageCream = PaperStyle(
        id = ID_VINTAGE_CREAM,
        displayName = "Vintage Cream",
        description = "Soft archival cotton ivory for effortless long-form prose",
        patternType = PaperPatternType.VINTAGE_CREAM,
        paperPrimary = Color(0xFFF6F0E1),
        paperSecondary = Color(0xFFECE2CC),
        edgeHighlight = Color(0xCCFFFEFA),
        edgeShadow = Color(0x52645843),
        grainColor = Color(0xFF685A44),
        grainAlpha = 0.046f,
        ruledLinesEnabled = false,
        ruledLineColor = Color(0xFF685A44).copy(alpha = 0.04f),
        deckleAmplitudeDp = 0.95f
    )

    val oldNewspaper = PaperStyle(
        id = ID_OLD_NEWSPAPER,
        displayName = "Old Newspaper",
        description = "Muted newsprint gray-beige with column rules and halftone grain",
        patternType = PaperPatternType.OLD_NEWSPAPER,
        paperPrimary = Color(0xFFD5D1C4),
        paperSecondary = Color(0xFFC1BCB0),
        edgeHighlight = Color(0x88F0ECE1),
        edgeShadow = Color(0x882E2C26),
        grainColor = Color(0xFF3E3B34),
        grainAlpha = 0.075f,
        ruledLinesEnabled = false,
        ruledLineColor = Color(0xFF3E3B34).copy(alpha = 0.14f),
        deckleAmplitudeDp = 1.35f,
        secondaryAccentColor = Color(0xFF47443C)
    )

    val ruledLetter = PaperStyle(
        id = ID_RULED_LETTER,
        displayName = "Ruled Letter",
        description = "Classic fountain-pen ruled pad with crisp crimson left margin",
        patternType = PaperPatternType.RULED_LETTER,
        paperPrimary = Color(0xFFF3ECE0),
        paperSecondary = Color(0xFFE7DEC9),
        edgeHighlight = Color(0xCCFFFDF8),
        edgeShadow = Color(0x555E523E),
        grainColor = Color(0xFF5A4C38),
        grainAlpha = 0.048f,
        ruledLinesEnabled = true,
        ruledLineColor = Color(0xFF496A8A).copy(alpha = 0.18f),
        ruledLineSpacingDp = 22f,
        deckleAmplitudeDp = 0.90f,
        marginGuideColor = Color(0xFFA93832).copy(alpha = 0.34f)
    )

    val engineeringGrid = PaperStyle(
        id = ID_ENGINEERING_GRID,
        displayName = "Engineering Grid",
        description = "Precision drafting graph sheet with minor & major grid subdivisions",
        patternType = PaperPatternType.ENGINEERING_GRID,
        paperPrimary = Color(0xFFEBE8DC),
        paperSecondary = Color(0xFFDCD8CA),
        edgeHighlight = Color(0xCCFAF8F2),
        edgeShadow = Color(0x55474A43),
        grainColor = Color(0xFF4B554D),
        grainAlpha = 0.040f,
        ruledLinesEnabled = false,
        ruledLineColor = Color(0xFF3D6F63).copy(alpha = 0.16f),
        ruledLineSpacingDp = 18f,
        deckleAmplitudeDp = 0.70f,
        secondaryAccentColor = Color(0xFF3D6F63).copy(alpha = 0.08f)
    )

    val dotGrid = PaperStyle(
        id = ID_DOT_GRID,
        displayName = "Dot Grid",
        description = "Minimalist archival bullet-journal dot matrix",
        patternType = PaperPatternType.DOT_GRID,
        paperPrimary = Color(0xFFF1ECE1),
        paperSecondary = Color(0xFFE5DFD1),
        edgeHighlight = Color(0xCCFFFDF9),
        edgeShadow = Color(0x505E5445),
        grainColor = Color(0xFF5C5244),
        grainAlpha = 0.042f,
        ruledLinesEnabled = false,
        ruledLineColor = Color(0xFF5C5244).copy(alpha = 0.25f),
        ruledLineSpacingDp = 18f,
        deckleAmplitudeDp = 0.85f
    )

    val airMail = PaperStyle(
        id = ID_AIR_MAIL,
        displayName = "Air Mail",
        description = "Transatlantic par-avion stationary with diagonal red & blue border",
        patternType = PaperPatternType.AIR_MAIL,
        paperPrimary = Color(0xFFF5F1E8),
        paperSecondary = Color(0xFFE9E2D4),
        edgeHighlight = Color(0xCCFFFFFF),
        edgeShadow = Color(0x554C473C),
        grainColor = Color(0xFF554F44),
        grainAlpha = 0.044f,
        ruledLinesEnabled = true,
        ruledLineColor = Color(0xFF4E5E73).copy(alpha = 0.10f),
        ruledLineSpacingDp = 22f,
        deckleAmplitudeDp = 0.85f,
        borderAccentColor = Color(0xFFB3382F),
        secondaryAccentColor = Color(0xFF28558A)
    )

    val telegramPaper = PaperStyle(
        id = ID_TELEGRAM,
        displayName = "Telegram Paper",
        description = "Warm buff telegraph dispatch slip with vintage header rules",
        patternType = PaperPatternType.TELEGRAM,
        paperPrimary = Color(0xFFE8D19A),
        paperSecondary = Color(0xFFD7BC7B),
        edgeHighlight = Color(0x99FFF5D6),
        edgeShadow = Color(0x88524222),
        grainColor = Color(0xFF594520),
        grainAlpha = 0.072f,
        ruledLinesEnabled = true,
        ruledLineColor = Color(0xFF4A3B1E).copy(alpha = 0.14f),
        ruledLineSpacingDp = 22f,
        deckleAmplitudeDp = 1.25f,
        borderAccentColor = Color(0xFF3E3119).copy(alpha = 0.55f),
        secondaryAccentColor = Color(0xFF7D2E20).copy(alpha = 0.48f)
    )

    val receiptPaper = PaperStyle(
        id = ID_RECEIPT,
        displayName = "Receipt Paper",
        description = "Compact thermal off-white tape with perforated edge ticks",
        patternType = PaperPatternType.RECEIPT,
        paperPrimary = Color(0xFFF3F1EA),
        paperSecondary = Color(0xFFE5E2D8),
        edgeHighlight = Color(0xCCFFFFFF),
        edgeShadow = Color(0x554E4D47),
        grainColor = Color(0xFF4D4B45),
        grainAlpha = 0.036f,
        ruledLinesEnabled = false,
        ruledLineColor = Color(0xFF4D4B45).copy(alpha = 0.16f),
        ruledLineSpacingDp = 20f,
        deckleAmplitudeDp = 1.30f,
        borderAccentColor = Color(0xFF5C5951).copy(alpha = 0.28f)
    )

    val personalLetterhead = PaperStyle(
        id = ID_LETTERHEAD,
        displayName = "Personal Letterhead",
        description = "Classic double-rule top crest with clean editorial margins",
        patternType = PaperPatternType.LETTERHEAD,
        paperPrimary = Color(0xFFF4EFE4),
        paperSecondary = Color(0xFFE7DFCF),
        edgeHighlight = Color(0xCCFFFDF8),
        edgeShadow = Color(0x555E523E),
        grainColor = Color(0xFF5A4C38),
        grainAlpha = 0.045f,
        ruledLinesEnabled = false,
        ruledLineColor = Color(0xFF755233).copy(alpha = 0.16f),
        ruledLineSpacingDp = 22f,
        deckleAmplitudeDp = 0.90f,
        borderAccentColor = Color(0xFF8C5327).copy(alpha = 0.52f),
        marginGuideColor = Color(0xFF8C5327).copy(alpha = 0.14f)
    )

    /**
     * All selectable Phase 1 procedural papers (excluding theme-specific automatic defaults).
     */
    val curatedStyles: List<PaperStyle> = listOf(
        agedParchment,
        vintageCream,
        oldNewspaper,
        ruledLetter,
        engineeringGrid,
        dotGrid,
        airMail,
        telegramPaper,
        receiptPaper,
        personalLetterhead
    )

    val availableStyles: List<PaperStyle> = listOf(
        defaultDarkStyle,
        defaultVintagePaperStyle
    ) + curatedStyles

    fun resolveById(id: String?, colors: TypecraftColorPalette): PaperStyle {
        if (id.isNullOrBlank() ||
            id == DEFAULT_DARK_STYLE_ID ||
            id == DEFAULT_PAPER_STYLE_ID
        ) {
            return defaultForPalette(colors)
        }
        return curatedStyles.firstOrNull { it.id == id } ?: defaultForPalette(colors)
    }
}
