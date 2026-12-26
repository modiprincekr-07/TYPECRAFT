package com.typewriter.notes.app.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Supported dual-theme identities for TYPECRAFT.
 */
enum class TypecraftThemeMode(
    val storageKey: String,
    val displayName: String,
    val tagline: String
) {
    CINEMATIC_DARK(
        storageKey = "cinematic_dark",
        displayName = "Cinematic Dark",
        tagline = "Near-black studio, charcoal machine & warm ivory paper"
    ),
    VINTAGE_PAPER(
        storageKey = "vintage_paper",
        displayName = "Vintage Paper",
        tagline = "Warm paper backdrop, tactile fibers & dark ink"
    );

    fun toggled(): TypecraftThemeMode = when (this) {
        CINEMATIC_DARK -> VINTAGE_PAPER
        VINTAGE_PAPER -> CINEMATIC_DARK
    }

    companion object {
        fun fromStorageKey(key: String?): TypecraftThemeMode =
            entries.firstOrNull { it.storageKey == key } ?: CINEMATIC_DARK
    }
}

/**
 * Cohesive studio palette separating surrounding desk/UI surfaces, warm ivory receipt paper,
 * almost-black printed typewriter ink, charcoal mechanical hardware, and cyan/amber accents.
 */
@Immutable
data class TypecraftColorPalette(
    val isDark: Boolean,
    // Studio desk environment & iOS-style grouped UI surfaces
    val backgroundPrimary: Color,
    val backgroundSecondary: Color,
    val surfaceElevated: Color,
    val surfaceInset: Color,
    // Physical receipt paper sheet tones
    val paperSheetPrimary: Color,
    val paperSheetSecondary: Color,
    val paperSheetEdgeHighlight: Color,
    val paperSheetEdgeShadow: Color,
    // Printed ink directly on the physical paper sheet (always dark against ivory/aged paper)
    val paperInkPrimary: Color,
    val paperInkSecondary: Color,
    val paperInkMuted: Color,
    val paperAccentInk: Color,
    // Atmospheric tungsten spotlight, cyan electrical pulse & paper grain
    val spotlightCore: Color,
    val spotlightMid: Color,
    val spotlightAmbientAlpha: Float,
    val electricAccent: Color,
    val paperGrainColor: Color,
    val paperGrainAlpha: Float,
    // UI chrome typography (navigation, Settings, Vault, Archive)
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val inkSelectionBackground: Color,
    val caretColor: Color,
    // Control surfaces & high-contrast control ink
    val controlSurface: Color,
    val controlSelectedSurface: Color,
    val onControlSurface: Color,
    val onSelectedControlSurface: Color,
    val onDarkControlInk: Color,
    // Mechanical rail & compact charcoal/olive carriage hardware
    val railMetalBase: Color,
    val railMetalHighlight: Color,
    val railMetalShadow: Color,
    val carriageHousingTop: Color,
    val carriageHousingBase: Color,
    val carriageHousingShadow: Color,
    val capsuleBody: Color,
    val capsuleAccent: Color,
    val capsuleGlow: Color,
    // Subtle iOS hairline separator
    val hairlineBorder: Color,
    val dangerInk: Color
)

/**
 * Theme A (Default): Cinematic Dark
 * Near-black studio environment, charcoal typewriter hardware, warm ivory receipt paper with
 * almost-black printed ink, restrained amber illumination, and subtle cyan electrical accents.
 */
val CinematicDarkPalette = TypecraftColorPalette(
    isDark = true,
    backgroundPrimary = Color(0xFF050507),
    backgroundSecondary = Color(0xFF09090C),
    surfaceElevated = Color(0xFF151519),
    surfaceInset = Color(0xFF0E0E12),
    paperSheetPrimary = Color(0xFFDAD2C1),
    paperSheetSecondary = Color(0xFFC5BCA8),
    paperSheetEdgeHighlight = Color(0x99FFF8EA),
    paperSheetEdgeShadow = Color(0xB8020203),
    paperInkPrimary = Color(0xFF151311),
    paperInkSecondary = Color(0xFF423C34),
    paperInkMuted = Color(0xFF72695C),
    paperAccentInk = Color(0xFF9E4B12),
    spotlightCore = Color(0xFFFFE0A3),
    spotlightMid = Color(0xFFFFAA3B),
    spotlightAmbientAlpha = 0.22f,
    electricAccent = Color(0xFF74E8FF),
    paperGrainColor = Color(0xFF5A4C38),
    paperGrainAlpha = 0.055f,
    inkPrimary = Color(0xFFECE7DF),
    inkSecondary = Color(0xFF969087),
    inkMuted = Color(0xFF5C5750),
    inkSelectionBackground = Color(0x36D4782A),
    caretColor = Color(0xFFD4782A),
    controlSurface = Color(0xFF1C1C22),
    controlSelectedSurface = Color(0xFF2D2E36),
    onControlSurface = Color(0xFFDAD4CA),
    onSelectedControlSurface = Color(0xFFFFE0B2),
    onDarkControlInk = Color(0xFFF4EFE6),
    railMetalBase = Color(0xFF1D1E22),
    railMetalHighlight = Color(0xFF3E4148),
    railMetalShadow = Color(0xFF040406),
    carriageHousingTop = Color(0xFF414446),
    carriageHousingBase = Color(0xFF1E2024),
    carriageHousingShadow = Color(0xFF050507),
    capsuleBody = Color(0xFF1E2024),
    capsuleAccent = Color(0xFFE5A454),
    capsuleGlow = Color(0x70FFE0B2),
    hairlineBorder = Color(0x1EECE7DF),
    dangerInk = Color(0xFFE36B58)
)

/**
 * Theme B: Vintage Paper
 * Warm paper desk backdrop, visible cellulose paper fibers, natural aged metallic machine tones,
 * soft ambient shadows, and crisp almost-black typewriter ink.
 */
val VintagePaperPalette = TypecraftColorPalette(
    isDark = false,
    backgroundPrimary = Color(0xFFDFD6C5),
    backgroundSecondary = Color(0xFFD4C8B4),
    surfaceElevated = Color(0xFFEFE8D9),
    surfaceInset = Color(0xFFE2D8C6),
    paperSheetPrimary = Color(0xFFF7F2E8),
    paperSheetSecondary = Color(0xFFEFE6D4),
    paperSheetEdgeHighlight = Color(0xCCFFFDF9),
    paperSheetEdgeShadow = Color(0x4D5E523E),
    paperInkPrimary = Color(0xFF151311),
    paperInkSecondary = Color(0xFF4F483E),
    paperInkMuted = Color(0xFF8C8274),
    paperAccentInk = Color(0xFFA24C16),
    spotlightCore = Color(0xFFFFFCF6),
    spotlightMid = Color(0xFFEBDDC3),
    spotlightAmbientAlpha = 0.08f,
    electricAccent = Color(0xFF42B4D4),
    paperGrainColor = Color(0xFF594B38),
    paperGrainAlpha = 0.068f,
    inkPrimary = Color(0xFF151311),
    inkSecondary = Color(0xFF4F483E),
    inkMuted = Color(0xFF8C8274),
    inkSelectionBackground = Color(0x2E151311),
    caretColor = Color(0xFFC86D2D),
    controlSurface = Color(0xFFE3DAC7),
    controlSelectedSurface = Color(0xFF26231D),
    onControlSurface = Color(0xFF26221C),
    onSelectedControlSurface = Color(0xFFF4EFE6),
    onDarkControlInk = Color(0xFFF4EFE6),
    railMetalBase = Color(0xFF2E2C26),
    railMetalHighlight = Color(0xFF524E44),
    railMetalShadow = Color(0x55756956),
    carriageHousingTop = Color(0xFF626854),
    carriageHousingBase = Color(0xFF31342A),
    carriageHousingShadow = Color(0x883A3327),
    capsuleBody = Color(0xFF26231D),
    capsuleAccent = Color(0xFFC86D2D),
    capsuleGlow = Color(0x38FFDFB0),
    hairlineBorder = Color(0x22473D2F),
    dangerInk = Color(0xFFA83226)
)

fun paletteFor(mode: TypecraftThemeMode): TypecraftColorPalette = when (mode) {
    TypecraftThemeMode.CINEMATIC_DARK -> CinematicDarkPalette
    TypecraftThemeMode.VINTAGE_PAPER -> VintagePaperPalette
}

private const val THEME_TRANSITION_DURATION_MS = 480

/**
 * Smoothly interpolates every palette token so switching themes feels like a studio dimmer
 * rather than a jarring frame flash.
 */
@Composable
fun animateTypecraftColors(target: TypecraftColorPalette): TypecraftColorPalette {
    val colorSpec = tween<Color>(durationMillis = THEME_TRANSITION_DURATION_MS, easing = FastOutSlowInEasing)
    val floatSpec = tween<Float>(durationMillis = THEME_TRANSITION_DURATION_MS, easing = FastOutSlowInEasing)

    return TypecraftColorPalette(
        isDark = target.isDark,
        backgroundPrimary = animateColorAsState(target.backgroundPrimary, colorSpec, label = "bgPrimary").value,
        backgroundSecondary = animateColorAsState(target.backgroundSecondary, colorSpec, label = "bgSecondary").value,
        surfaceElevated = animateColorAsState(target.surfaceElevated, colorSpec, label = "surfaceElevated").value,
        surfaceInset = animateColorAsState(target.surfaceInset, colorSpec, label = "surfaceInset").value,
        paperSheetPrimary = animateColorAsState(target.paperSheetPrimary, colorSpec, label = "paperPrimary").value,
        paperSheetSecondary = animateColorAsState(target.paperSheetSecondary, colorSpec, label = "paperSecondary").value,
        paperSheetEdgeHighlight = animateColorAsState(target.paperSheetEdgeHighlight, colorSpec, label = "paperEdgeHi").value,
        paperSheetEdgeShadow = animateColorAsState(target.paperSheetEdgeShadow, colorSpec, label = "paperEdgeShadow").value,
        paperInkPrimary = animateColorAsState(target.paperInkPrimary, colorSpec, label = "paperInkPrimary").value,
        paperInkSecondary = animateColorAsState(target.paperInkSecondary, colorSpec, label = "paperInkSecondary").value,
        paperInkMuted = animateColorAsState(target.paperInkMuted, colorSpec, label = "paperInkMuted").value,
        paperAccentInk = animateColorAsState(target.paperAccentInk, colorSpec, label = "paperAccentInk").value,
        spotlightCore = animateColorAsState(target.spotlightCore, colorSpec, label = "spotlightCore").value,
        spotlightMid = animateColorAsState(target.spotlightMid, colorSpec, label = "spotlightMid").value,
        spotlightAmbientAlpha = animateFloatAsState(target.spotlightAmbientAlpha, floatSpec, label = "spotlightAlpha").value,
        electricAccent = animateColorAsState(target.electricAccent, colorSpec, label = "electricAccent").value,
        paperGrainColor = animateColorAsState(target.paperGrainColor, colorSpec, label = "grainColor").value,
        paperGrainAlpha = animateFloatAsState(target.paperGrainAlpha, floatSpec, label = "grainAlpha").value,
        inkPrimary = animateColorAsState(target.inkPrimary, colorSpec, label = "inkPrimary").value,
        inkSecondary = animateColorAsState(target.inkSecondary, colorSpec, label = "inkSecondary").value,
        inkMuted = animateColorAsState(target.inkMuted, colorSpec, label = "inkMuted").value,
        inkSelectionBackground = animateColorAsState(target.inkSelectionBackground, colorSpec, label = "inkSelection").value,
        caretColor = animateColorAsState(target.caretColor, colorSpec, label = "caretColor").value,
        controlSurface = animateColorAsState(target.controlSurface, colorSpec, label = "controlSurface").value,
        controlSelectedSurface = animateColorAsState(target.controlSelectedSurface, colorSpec, label = "controlSelected").value,
        onControlSurface = animateColorAsState(target.onControlSurface, colorSpec, label = "onControlSurface").value,
        onSelectedControlSurface = animateColorAsState(target.onSelectedControlSurface, colorSpec, label = "onSelectedControl").value,
        onDarkControlInk = animateColorAsState(target.onDarkControlInk, colorSpec, label = "onDarkControlInk").value,
        railMetalBase = animateColorAsState(target.railMetalBase, colorSpec, label = "railBase").value,
        railMetalHighlight = animateColorAsState(target.railMetalHighlight, colorSpec, label = "railHighlight").value,
        railMetalShadow = animateColorAsState(target.railMetalShadow, colorSpec, label = "railShadow").value,
        carriageHousingTop = animateColorAsState(target.carriageHousingTop, colorSpec, label = "carriageTop").value,
        carriageHousingBase = animateColorAsState(target.carriageHousingBase, colorSpec, label = "carriageBase").value,
        carriageHousingShadow = animateColorAsState(target.carriageHousingShadow, colorSpec, label = "carriageShadow").value,
        capsuleBody = animateColorAsState(target.capsuleBody, colorSpec, label = "capsuleBody").value,
        capsuleAccent = animateColorAsState(target.capsuleAccent, colorSpec, label = "capsuleAccent").value,
        capsuleGlow = animateColorAsState(target.capsuleGlow, colorSpec, label = "capsuleGlow").value,
        hairlineBorder = animateColorAsState(target.hairlineBorder, colorSpec, label = "hairlineBorder").value,
        dangerInk = animateColorAsState(target.dangerInk, colorSpec, label = "dangerInk").value
    )
}
