package com.typewriter.notes.app.studio.typography

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import com.typewriter.notes.app.data.local.TypecraftFontVariant
import com.typewriter.notes.app.ui.theme.CinematicDarkPalette
import com.typewriter.notes.app.ui.theme.TypecraftColorPalette
import com.typewriter.notes.app.ui.theme.TypecraftFonts
import com.typewriter.notes.app.ui.theme.TypecraftTypography
import com.typewriter.notes.app.ui.theme.VintagePaperPalette
import com.typewriter.notes.app.ui.theme.buildTypecraftTypography

/**
 * Reusable printed-ink palette contract for editor paper, Story Cards, and Print Studio.
 */
@Immutable
data class InkColorPreset(
    val id: String,
    val displayName: String,
    val primaryInk: Color,
    val secondaryInk: Color,
    val mutedInk: Color,
    val accentInk: Color
)

/**
 * Reusable vintage font family contract decoupled from Compose UI screens so upcoming
 * typography packs can plug in cleanly alongside existing [TypecraftFontVariant] settings.
 */
@Immutable
data class VintageFontSpec(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val variant: TypecraftFontVariant,
    val titleFamily: FontFamily,
    val bodyFamily: FontFamily,
    val subtitleFamily: FontFamily,
    val defaultLetterSpacingDeltaSp: Float = 0f,
    val defaultLineHeightMultiplier: Float = 1.0f
)

/**
 * Catalog mapping existing bundled offline fonts and ink presets to studio contracts.
 */
object VintageTypographyCatalog {

    const val DEFAULT_INK_ID = "typewriter_carbon"

    val allFontSpecs: List<VintageFontSpec> = listOf(
        VintageFontSpec(
            id = TypecraftFontVariant.CLASSIC_TYPEWRITER.storageKey,
            displayName = TypecraftFontVariant.CLASSIC_TYPEWRITER.displayName,
            subtitle = TypecraftFontVariant.CLASSIC_TYPEWRITER.subtitle,
            variant = TypecraftFontVariant.CLASSIC_TYPEWRITER,
            titleFamily = TypecraftFonts.SpecialElite,
            bodyFamily = TypecraftFonts.CourierPrime,
            subtitleFamily = TypecraftFonts.CourierPrime,
            defaultLetterSpacingDeltaSp = 0.0f
        ),
        VintageFontSpec(
            id = TypecraftFontVariant.CRISP_TECHNICAL.storageKey,
            displayName = TypecraftFontVariant.CRISP_TECHNICAL.displayName,
            subtitle = TypecraftFontVariant.CRISP_TECHNICAL.subtitle,
            variant = TypecraftFontVariant.CRISP_TECHNICAL,
            titleFamily = TypecraftFonts.IbmPlexMono,
            bodyFamily = TypecraftFonts.IbmPlexMono,
            subtitleFamily = TypecraftFonts.IbmPlexMono,
            defaultLetterSpacingDeltaSp = -0.15f
        ),
        VintageFontSpec(
            id = TypecraftFontVariant.EDITORIAL_SERIF.storageKey,
            displayName = TypecraftFontVariant.EDITORIAL_SERIF.displayName,
            subtitle = TypecraftFontVariant.EDITORIAL_SERIF.subtitle,
            variant = TypecraftFontVariant.EDITORIAL_SERIF,
            titleFamily = TypecraftFonts.EditorialSerif,
            bodyFamily = TypecraftFonts.EditorialSerif,
            subtitleFamily = TypecraftFonts.EditorialSerif,
            defaultLetterSpacingDeltaSp = 0.10f
        )
    )

    fun fontSpecFor(variant: TypecraftFontVariant): VintageFontSpec =
        allFontSpecs.firstOrNull { it.variant == variant } ?: allFontSpecs.first()

    fun fontSpecById(id: String?): VintageFontSpec =
        allFontSpecs.firstOrNull { it.id == id } ?: allFontSpecs.first()

    fun defaultInkForPalette(colors: TypecraftColorPalette): InkColorPreset = InkColorPreset(
        id = DEFAULT_INK_ID,
        displayName = "Typewriter Carbon",
        primaryInk = colors.paperInkPrimary,
        secondaryInk = colors.paperInkSecondary,
        mutedInk = colors.paperInkMuted,
        accentInk = colors.paperAccentInk
    )

    val defaultDarkInk: InkColorPreset = defaultInkForPalette(CinematicDarkPalette)
    val defaultPaperInk: InkColorPreset = defaultInkForPalette(VintagePaperPalette)

    fun resolveTypography(
        fontSpec: VintageFontSpec,
        fontScale: Float = 1.0f
    ): TypecraftTypography = buildTypecraftTypography(
        variant = fontSpec.variant,
        fontScale = fontScale
    )
}
