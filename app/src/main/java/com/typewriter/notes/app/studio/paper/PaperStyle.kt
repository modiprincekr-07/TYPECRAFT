package com.typewriter.notes.app.studio.paper

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.typewriter.notes.app.ui.theme.CinematicDarkPalette
import com.typewriter.notes.app.ui.theme.TypecraftColorPalette
import com.typewriter.notes.app.ui.theme.VintagePaperPalette

/**
 * Procedural Canvas paper surface contract for upcoming Paper Styles, Story Cards,
 * and Print/PDF Studio without altering existing Dark or Vintage Paper defaults.
 */
@Immutable
data class PaperStyle(
    val id: String,
    val displayName: String,
    val description: String,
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
    val borderAccentColor: Color? = null
)

/**
 * Central registry resolving procedural [PaperStyle] definitions from active theme palettes.
 */
object PaperStyleRegistry {

    const val DEFAULT_DARK_STYLE_ID = "classic_receipt_dark"
    const val DEFAULT_PAPER_STYLE_ID = "classic_receipt_ivory"

    fun defaultForPalette(colors: TypecraftColorPalette): PaperStyle = PaperStyle(
        id = if (colors.isDark) DEFAULT_DARK_STYLE_ID else DEFAULT_PAPER_STYLE_ID,
        displayName = if (colors.isDark) "Aged Receipt (Studio)" else "Classic Ivory Receipt",
        description = "Warm cellulose receipt sheet with subtle ruled ink guides",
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

    val availableStyles: List<PaperStyle> = listOf(
        defaultDarkStyle,
        defaultVintagePaperStyle
    )

    fun resolveById(id: String?, colors: TypecraftColorPalette): PaperStyle {
        if (id.isNullOrBlank()) return defaultForPalette(colors)
        return availableStyles.firstOrNull { it.id == id } ?: defaultForPalette(colors)
    }
}
