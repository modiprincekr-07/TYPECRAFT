package com.typecraft.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.typecraft.app.data.local.StudioPreferences
import com.typecraft.app.data.local.TypecraftFontVariant

/**
 * Authentic typewriter font pairing anchored on monospace mechanics with warm editorial serif subtitles.
 */
object TypecraftFonts {
    val Typewriter: FontFamily = FontFamily.Monospace
    val EditorialSerif: FontFamily = FontFamily.Serif
}

/**
 * Complete typographic scale for TYPECRAFT editorial writing and mechanical instrument readouts.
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
        TypecraftFontVariant.CLASSIC_TYPEWRITER,
        TypecraftFontVariant.CRISP_TECHNICAL -> TypecraftFonts.Typewriter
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
            fontFamily = primaryFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (26f * safeScale).sp,
            lineHeight = (34f * safeScale).sp,
            letterSpacing = (-0.4f + trackingDelta).sp
        ),
        subtitle = TextStyle(
            fontFamily = TypecraftFonts.EditorialSerif,
            fontWeight = FontWeight.Normal,
            fontSize = (15f * safeScale).sp,
            lineHeight = (22f * safeScale).sp,
            letterSpacing = (0.2f + trackingDelta).sp
        ),
        h1 = TextStyle(
            fontFamily = primaryFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (21f * safeScale).sp,
            lineHeight = (29f * safeScale).sp,
            letterSpacing = (-0.2f + trackingDelta).sp
        ),
        h2 = TextStyle(
            fontFamily = primaryFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (18f * safeScale).sp,
            lineHeight = (25f * safeScale).sp,
            letterSpacing = trackingDelta.sp
        ),
        h3 = TextStyle(
            fontFamily = primaryFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (15f * safeScale).sp,
            lineHeight = (21f * safeScale).sp,
            letterSpacing = (0.2f + trackingDelta).sp
        ),
        body = TextStyle(
            fontFamily = primaryFamily,
            fontWeight = bodyWeight,
            fontSize = (15f * safeScale).sp,
            lineHeight = (24f * safeScale).sp,
            letterSpacing = (0.15f + trackingDelta).sp
        ),
        metadata = TextStyle(
            fontFamily = TypecraftFonts.Typewriter,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            letterSpacing = 1.1.sp
        ),
        controlLabel = TextStyle(
            fontFamily = TypecraftFonts.Typewriter,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.sp,
            lineHeight = 14.sp,
            letterSpacing = 1.4.sp
        ),
        numericValue = TextStyle(
            fontFamily = TypecraftFonts.Typewriter,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            letterSpacing = 0.4.sp,
            fontFeatureSettings = "tnum"
        )
    )
}

val DefaultTypecraftTypography = buildTypecraftTypography()
