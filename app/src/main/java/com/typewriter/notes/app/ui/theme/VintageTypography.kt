package com.typewriter.notes.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.typewriter.notes.app.R
import com.typewriter.notes.app.data.local.StudioPreferences
import com.typewriter.notes.app.data.local.TypecraftFontVariant

/**
 * Local bundled typewriter and instrument typography families (100% offline TTF resources).
 * Editor surfaces favor authentic mechanical monospace typefaces; UI navigation and numeric
 * telemetry remain cleanly readable with IBM Plex Mono.
 */
object TypecraftFonts {
    val CourierPrime: FontFamily = FontFamily(
        Font(resId = R.font.courier_prime_regular, weight = FontWeight.Normal),
        Font(resId = R.font.courier_prime_bold, weight = FontWeight.Medium),
        Font(resId = R.font.courier_prime_bold, weight = FontWeight.SemiBold),
        Font(resId = R.font.courier_prime_bold, weight = FontWeight.Bold),
        Font(resId = R.font.courier_prime_italic, weight = FontWeight.Normal, style = FontStyle.Italic),
        Font(resId = R.font.courier_prime_bold_italic, weight = FontWeight.Bold, style = FontStyle.Italic)
    )

    val IbmPlexMono: FontFamily = FontFamily(
        Font(resId = R.font.ibm_plex_mono_regular, weight = FontWeight.Normal),
        Font(resId = R.font.ibm_plex_mono_medium, weight = FontWeight.Medium),
        Font(resId = R.font.ibm_plex_mono_medium, weight = FontWeight.SemiBold),
        Font(resId = R.font.ibm_plex_mono_medium, weight = FontWeight.Bold)
    )

    val SpecialElite: FontFamily = FontFamily(
        Font(resId = R.font.special_elite_regular, weight = FontWeight.Normal),
        Font(resId = R.font.special_elite_regular, weight = FontWeight.SemiBold),
        Font(resId = R.font.special_elite_regular, weight = FontWeight.Bold)
    )

    val Typewriter: FontFamily = CourierPrime
    val EditorialSerif: FontFamily = FontFamily.Serif
}

/**
 * Complete typographic scale for TYPECRAFT receipt writing and studio hardware controls.
 */
@Immutable
data class TypecraftTypography(
    val title: TextStyle,
    val subtitle: TextStyle,
    val h1: TextStyle,
    val h2: TextStyle,
    val h3: TextStyle,
    val body: TextStyle,
    val metadata: TextStyle,
    val controlLabel: TextStyle,
    val numericValue: TextStyle
) {
    /**
     * Maps core styles to Material3 Typography strictly for functional IME, accessibility, and text defaults.
     */
    fun toFunctionalMaterialTypography(): Typography = Typography(
        headlineLarge = title,
        headlineMedium = h1,
        headlineSmall = h2,
        titleMedium = h3,
        bodyLarge = body,
        bodyMedium = subtitle,
        labelMedium = metadata,
        labelSmall = controlLabel
    )
}

fun buildTypecraftTypography(
    variant: TypecraftFontVariant = TypecraftFontVariant.CLASSIC_TYPEWRITER,
    fontScale: Float = 1.0f
): TypecraftTypography {
    val safeScale = fontScale.coerceIn(
        StudioPreferences.MIN_FONT_SCALE,
        StudioPreferences.MAX_FONT_SCALE
    )
    val primaryFamily = when (variant) {
        TypecraftFontVariant.CLASSIC_TYPEWRITER -> TypecraftFonts.CourierPrime
        TypecraftFontVariant.CRISP_TECHNICAL -> TypecraftFonts.IbmPlexMono
        TypecraftFontVariant.EDITORIAL_SERIF -> TypecraftFonts.EditorialSerif
    }
    val subtitleFamily = when (variant) {
        TypecraftFontVariant.CLASSIC_TYPEWRITER -> TypecraftFonts.CourierPrime
        TypecraftFontVariant.CRISP_TECHNICAL -> TypecraftFonts.IbmPlexMono
        TypecraftFontVariant.EDITORIAL_SERIF -> TypecraftFonts.EditorialSerif
    }
    val bodyWeight = when (variant) {
        TypecraftFontVariant.CRISP_TECHNICAL -> FontWeight.Medium
        TypecraftFontVariant.CLASSIC_TYPEWRITER,
        TypecraftFontVariant.EDITORIAL_SERIF -> FontWeight.Normal
    }
    val trackingDelta = when (variant) {
        TypecraftFontVariant.CLASSIC_TYPEWRITER -> 0.0f
        TypecraftFontVariant.CRISP_TECHNICAL -> -0.15f
        TypecraftFontVariant.EDITORIAL_SERIF -> 0.10f
    }

    return TypecraftTypography(
        title = TextStyle(
            fontFamily = if (variant == TypecraftFontVariant.CLASSIC_TYPEWRITER) {
                TypecraftFonts.SpecialElite
            } else {
                primaryFamily
            },
            fontWeight = FontWeight.Normal,
            fontSize = (24f * safeScale).sp,
            lineHeight = (32f * safeScale).sp,
            letterSpacing = (0.1f + trackingDelta).sp
        ),
        subtitle = TextStyle(
            fontFamily = subtitleFamily,
            fontWeight = FontWeight.Normal,
            fontStyle = FontStyle.Italic,
            fontSize = (14.5f * safeScale).sp,
            lineHeight = (21f * safeScale).sp,
            letterSpacing = (0.1f + trackingDelta).sp
        ),
        h1 = TextStyle(
            fontFamily = primaryFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (20f * safeScale).sp,
            lineHeight = (28f * safeScale).sp,
            letterSpacing = (-0.1f + trackingDelta).sp
        ),
        h2 = TextStyle(
            fontFamily = primaryFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (17.5f * safeScale).sp,
            lineHeight = (24.5f * safeScale).sp,
            letterSpacing = trackingDelta.sp
        ),
        h3 = TextStyle(
            fontFamily = primaryFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (15.5f * safeScale).sp,
            lineHeight = (22f * safeScale).sp,
            letterSpacing = (0.15f + trackingDelta).sp
        ),
        body = TextStyle(
            fontFamily = primaryFamily,
            fontWeight = bodyWeight,
            fontSize = (15f * safeScale).sp,
            lineHeight = (23.5f * safeScale).sp,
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

val DefaultTypecraftTypography = buildTypecraftTypography()
