package com.typewriter.notes.app.studio.typography

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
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
 * Reusable vintage font family contract decoupled from Compose UI screens so typography packs
 * plug in cleanly alongside existing [TypecraftFontVariant] settings without APK bloat.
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
    val bodyWeight: FontWeight = FontWeight.Normal,
    val defaultLetterSpacingDeltaSp: Float = 0f,
    val defaultLineHeightMultiplier: Float = 1.0f
)

/**
 * Catalog mapping bundled offline fonts, system-safe archival families, and ink presets
 * to studio typography contracts.
 */
object VintageTypographyCatalog {

    const val DEFAULT_INK_ID = "typewriter_carbon"
    const val BASE_BODY_SIZE_SP = 15.0f
    const val MIN_FONT_SIZE_SP = 12.0f
    const val MAX_FONT_SIZE_SP = 22.0f
    const val MIN_LETTER_SPACING_SP = -0.5f
    const val MAX_LETTER_SPACING_SP = 2.0f
    const val MIN_LINE_HEIGHT_MULT = 0.85f
    const val MAX_LINE_HEIGHT_MULT = 1.45f

    const val ID_CLASSIC_MONO = "classic_mono"
    const val ID_DISTRESSED_ELITE = "distressed_elite"
    const val ID_ARCHIVAL_COURIER = "archival_courier"
    const val ID_TECHNICAL_MONO = "technical_mono"
    const val ID_EDITORIAL_SERIF = "editorial_serif"
    const val ID_CLEAN_SANS = "clean_sans"

    const val INK_CARBON_BLACK = "carbon_black"
    const val INK_SEPIA_BROWN = "sepia_brown"
    const val INK_FADED_BLUE = "faded_blue"
    const val INK_ARCHIVAL_OLIVE = "archival_olive"
    const val INK_MIDNIGHT = "midnight_ink"

    val allFontSpecs: List<VintageFontSpec> = listOf(
        VintageFontSpec(
            id = ID_CLASSIC_MONO,
            displayName = TypecraftFontVariant.CLASSIC_TYPEWRITER.displayName,
            subtitle = TypecraftFontVariant.CLASSIC_TYPEWRITER.subtitle,
            variant = TypecraftFontVariant.CLASSIC_TYPEWRITER,
            titleFamily = TypecraftFonts.SpecialElite,
            bodyFamily = TypecraftFonts.CourierPrime,
            subtitleFamily = TypecraftFonts.CourierPrime,
            defaultLetterSpacingDeltaSp = 0.0f
        ),
        VintageFontSpec(
            id = ID_DISTRESSED_ELITE,
            displayName = "Distressed Type",
            subtitle = "Weathered ribbon hammer texture across titles and prose",
            variant = TypecraftFontVariant.CLASSIC_TYPEWRITER,
            titleFamily = TypecraftFonts.SpecialElite,
            bodyFamily = TypecraftFonts.SpecialElite,
            subtitleFamily = TypecraftFonts.CourierPrime,
            defaultLetterSpacingDeltaSp = 0.15f
        ),
        VintageFontSpec(
            id = ID_ARCHIVAL_COURIER,
            displayName = "Archival Courier",
            subtitle = "Uniform mechanical pitch for clean manuscripts",
            variant = TypecraftFontVariant.CLASSIC_TYPEWRITER,
            titleFamily = TypecraftFonts.CourierPrime,
            bodyFamily = TypecraftFonts.CourierPrime,
            subtitleFamily = TypecraftFonts.CourierPrime,
            defaultLetterSpacingDeltaSp = 0.0f
        ),
        VintageFontSpec(
            id = ID_TECHNICAL_MONO,
            displayName = TypecraftFontVariant.CRISP_TECHNICAL.displayName,
            subtitle = TypecraftFontVariant.CRISP_TECHNICAL.subtitle,
            variant = TypecraftFontVariant.CRISP_TECHNICAL,
            titleFamily = TypecraftFonts.IbmPlexMono,
            bodyFamily = TypecraftFonts.IbmPlexMono,
            subtitleFamily = TypecraftFonts.IbmPlexMono,
            bodyWeight = FontWeight.Medium,
            defaultLetterSpacingDeltaSp = -0.15f
        ),
        VintageFontSpec(
            id = ID_EDITORIAL_SERIF,
            displayName = TypecraftFontVariant.EDITORIAL_SERIF.displayName,
            subtitle = TypecraftFontVariant.EDITORIAL_SERIF.subtitle,
            variant = TypecraftFontVariant.EDITORIAL_SERIF,
            titleFamily = TypecraftFonts.EditorialSerif,
            bodyFamily = TypecraftFonts.EditorialSerif,
            subtitleFamily = TypecraftFonts.EditorialSerif,
            defaultLetterSpacingDeltaSp = 0.10f
        ),
        VintageFontSpec(
            id = ID_CLEAN_SANS,
            displayName = "Archival Sans",
            subtitle = "Minimalist geometric legibility for quick field notes",
            variant = TypecraftFontVariant.CRISP_TECHNICAL,
            titleFamily = FontFamily.SansSerif,
            bodyFamily = FontFamily.SansSerif,
            subtitleFamily = FontFamily.SansSerif,
            defaultLetterSpacingDeltaSp = 0.05f
        )
    )

    val inkPresets: List<InkColorPreset> = listOf(
        InkColorPreset(
            id = INK_CARBON_BLACK,
            displayName = "Carbon Black",
            primaryInk = Color(0xFF151311),
            secondaryInk = Color(0xFF423C34),
            mutedInk = Color(0xFF72695C),
            accentInk = Color(0xFF9E4B12)
        ),
        InkColorPreset(
            id = INK_SEPIA_BROWN,
            displayName = "Sepia Brown",
            primaryInk = Color(0xFF3E2718),
            secondaryInk = Color(0xFF634532),
            mutedInk = Color(0xFF8C715E),
            accentInk = Color(0xFFA64B1E)
        ),
        InkColorPreset(
            id = INK_FADED_BLUE,
            displayName = "Faded Blue",
            primaryInk = Color(0xFF1E3A5F),
            secondaryInk = Color(0xFF3D5A7D),
            mutedInk = Color(0xFF6C84A1),
            accentInk = Color(0xFF18558C)
        ),
        InkColorPreset(
            id = INK_ARCHIVAL_OLIVE,
            displayName = "Archival Olive",
            primaryInk = Color(0xFF2B3524),
            secondaryInk = Color(0xFF4C5941),
            mutedInk = Color(0xFF75826A),
            accentInk = Color(0xFF5D6B2F)
        ),
        InkColorPreset(
            id = INK_MIDNIGHT,
            displayName = "Midnight Ink",
            primaryInk = Color(0xFF10192B),
            secondaryInk = Color(0xFF2E3C56),
            mutedInk = Color(0xFF5D6B82),
            accentInk = Color(0xFFB56B27)
        )
    )

    fun fontSpecFor(variant: TypecraftFontVariant): VintageFontSpec =
        allFontSpecs.firstOrNull { it.id == variant.storageKey } ?: allFontSpecs.first()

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

    fun resolveInkPreset(inkColorId: String?, colors: TypecraftColorPalette): InkColorPreset {
        if (inkColorId.isNullOrBlank() || inkColorId == DEFAULT_INK_ID) {
            return defaultInkForPalette(colors)
        }
        return inkPresets.firstOrNull { it.id == inkColorId } ?: defaultInkForPalette(colors)
    }

    val defaultDarkInk: InkColorPreset = defaultInkForPalette(CinematicDarkPalette)
    val defaultPaperInk: InkColorPreset = defaultInkForPalette(VintagePaperPalette)

    fun resolveTypography(
        fontSpec: VintageFontSpec,
        fontScale: Float = 1.0f
    ): TypecraftTypography = buildStudioTypography(
        fontSpec = fontSpec,
        fontSizeSp = BASE_BODY_SIZE_SP * fontScale,
        letterSpacingSp = 0f,
        lineHeightMultiplier = 1.0f
    )

    fun buildStudioTypography(
        fontSpec: VintageFontSpec,
        fontSizeSp: Float = BASE_BODY_SIZE_SP,
        letterSpacingSp: Float = 0f,
        lineHeightMultiplier: Float = 1.0f
    ): TypecraftTypography {
        val safeBodySize = fontSizeSp.coerceIn(MIN_FONT_SIZE_SP, MAX_FONT_SIZE_SP)
        val safeLetterDelta = letterSpacingSp.coerceIn(MIN_LETTER_SPACING_SP, MAX_LETTER_SPACING_SP)
        val safeLineMult = lineHeightMultiplier.coerceIn(MIN_LINE_HEIGHT_MULT, MAX_LINE_HEIGHT_MULT)
        val safeScale = safeBodySize / BASE_BODY_SIZE_SP

        // Keep exact Phase 0 defaults when classic/technical/editorial baseline params are unchanged
        if (fontSpec.id in setOf(ID_CLASSIC_MONO, ID_TECHNICAL_MONO, ID_EDITORIAL_SERIF) &&
            kotlin.math.abs(safeLetterDelta) < 0.001f &&
            kotlin.math.abs(safeLineMult - 1.0f) < 0.001f &&
            safeScale in 0.85f..1.35f
        ) {
            return buildTypecraftTypography(variant = fontSpec.variant, fontScale = safeScale)
        }

        val trackingDelta = fontSpec.defaultLetterSpacingDeltaSp + safeLetterDelta
        val effectiveLineMult = fontSpec.defaultLineHeightMultiplier * safeLineMult

        return TypecraftTypography(
            title = TextStyle(
                fontFamily = fontSpec.titleFamily,
                fontWeight = FontWeight.Normal,
                fontSize = (24f * safeScale).sp,
                lineHeight = (32f * safeScale * effectiveLineMult).sp,
                letterSpacing = (0.1f + trackingDelta).sp
            ),
            subtitle = TextStyle(
                fontFamily = fontSpec.subtitleFamily,
                fontWeight = FontWeight.Normal,
                fontStyle = FontStyle.Italic,
                fontSize = (14.5f * safeScale).sp,
                lineHeight = (21f * safeScale * effectiveLineMult).sp,
                letterSpacing = (0.1f + trackingDelta).sp
            ),
            h1 = TextStyle(
                fontFamily = fontSpec.bodyFamily,
                fontWeight = FontWeight.Bold,
                fontSize = (20f * safeScale).sp,
                lineHeight = (28f * safeScale * effectiveLineMult).sp,
                letterSpacing = (-0.1f + trackingDelta).sp
            ),
            h2 = TextStyle(
                fontFamily = fontSpec.bodyFamily,
                fontWeight = FontWeight.Bold,
                fontSize = (17.5f * safeScale).sp,
                lineHeight = (24.5f * safeScale * effectiveLineMult).sp,
                letterSpacing = trackingDelta.sp
            ),
            h3 = TextStyle(
                fontFamily = fontSpec.bodyFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = (15.5f * safeScale).sp,
                lineHeight = (22f * safeScale * effectiveLineMult).sp,
                letterSpacing = (0.15f + trackingDelta).sp
            ),
            body = TextStyle(
                fontFamily = fontSpec.bodyFamily,
                fontWeight = fontSpec.bodyWeight,
                fontSize = safeBodySize.sp,
                lineHeight = (23.5f * safeScale * effectiveLineMult).sp,
                letterSpacing = (0.1f + trackingDelta).sp
            ),
            metadata = TextStyle(
                fontFamily = TypecraftFonts.IbmPlexMono,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                letterSpacing = 1.0.sp
            ),
            controlLabel = TextStyle(
                fontFamily = TypecraftFonts.IbmPlexMono,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp,
                lineHeight = 14.sp,
                letterSpacing = 1.25.sp
            ),
            numericValue = TextStyle(
                fontFamily = TypecraftFonts.IbmPlexMono,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                letterSpacing = 0.4.sp,
                fontFeatureSettings = "tnum"
            )
        )
    }
}
