package com.typecraft.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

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

val DefaultTypecraftTypography = TypecraftTypography(
    title = TextStyle(
        fontFamily = TypecraftFonts.Typewriter,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.4).sp
    ),
    subtitle = TextStyle(
        fontFamily = TypecraftFonts.EditorialSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.2.sp
    ),
    h1 = TextStyle(
        fontFamily = TypecraftFonts.Typewriter,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 29.sp,
        letterSpacing = (-0.2).sp
    ),
    h2 = TextStyle(
        fontFamily = TypecraftFonts.Typewriter,
        fontWeight = FontWeight.Medium,
        fontSize = 18.sp,
        lineHeight = 25.sp,
        letterSpacing = 0.sp
    ),
    h3 = TextStyle(
        fontFamily = TypecraftFonts.Typewriter,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.2.sp
    ),
    body = TextStyle(
        fontFamily = TypecraftFonts.Typewriter,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp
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
