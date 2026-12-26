package com.typecraft.app.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Dual aesthetic theme modes supported by TYPECRAFT.
 */
enum class TypecraftThemeMode(
    val storageKey: String,
    val displayName: String
) {
    CINEMATIC_DARK(
        storageKey = "cinematic_dark",
        displayName = "Cinematic Dark"
    ),
    VINTAGE_PAPER(
        storageKey = "vintage_paper",
        displayName = "Vintage Paper"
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
 * Complete color token set for TYPECRAFT's vintage mechanical typewriter design language.
 * Separates studio environment mat, physical paper surface, aged olive-brass carriage hardware,
 * and high-contrast light-on-dark control ink so Vintage Paper buttons never render dark-on-dark.
 */
@Immutable
data class TypecraftColorPalette(
    val isDark: Boolean,
    // Studio desk/environment mat surrounding the physical paper
    val backgroundPrimary: Color,
    val backgroundSecondary: Color,
    // Physical paper sheet & elevated cards
    val paperSheetPrimary: Color,
    val paperSheetSecondary: Color,
    val paperSheetEdgeHighlight: Color,
    val paperSheetEdgeShadow: Color,
    val surfaceElevated: Color,
    val surfaceInset: Color,
    // Atmospheric tungsten spotlight & paper grain
    val spotlightCore: Color,
    val spotlightMid: Color,
    val spotlightAmbientAlpha: Float,
    val paperGrainColor: Color,
    val paperGrainAlpha: Float,
    // Typewriter ink on paper & surfaces
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val inkSelectionBackground: Color,
    val caretColor: Color,
    // Control surfaces & guaranteed high-contrast control ink
    val controlSurface: Color,
    val controlSelectedSurface: Color,
    val onControlSurface: Color,
    val onSelectedControlSurface: Color,
    val onDarkControlInk: Color,
    // Mechanical rail & compact olive-brass carriage hardware
    val railMetalBase: Color,
    val railMetalHighlight: Color,
    val railMetalShadow: Color,
    val carriageHousingTop: Color,
    val carriageHousingBase: Color,
    val carriageHousingShadow: Color,
    val capsuleBody: Color,
    val capsuleAccent: Color,
    val capsuleGlow: Color,
    // Minimal hairline divider (subtle, never harsh white/grey outlines)
    val hairlineBorder: Color,
    val dangerInk: Color
)

/**
 * Theme A (Default): Cinematic Dark
 * Deep charcoal studio mat framing an atmospheric dark paper sheet with warm tungsten illumination.
 */
val CinematicDarkPalette = TypecraftColorPalette(
    isDark = true,
    backgroundPrimary = Color(0xFF070709),
    backgroundSecondary = Color(0xFF0C0C0F),
    paperSheetPrimary = Color(0xFF17171B),
    paperSheetSecondary = Color(0xFF111114),
    paperSheetEdgeHighlight = Color(0x18FFEEDB),
    paperSheetEdgeShadow = Color(0xCC020203),
    surfaceElevated = Color(0xFF141418),
    surfaceInset = Color(0xFF0D0D10),
    spotlightCore = Color(0xFFFFE5BE),
    spotlightMid = Color(0xFFFFB74D),
    spotlightAmbientAlpha = 0.28f,
    paperGrainColor = Color(0xFFEDE8DF),
    paperGrainAlpha = 0.030f,
    inkPrimary = Color(0xFFEDE8DF),
    inkSecondary = Color(0xFF969188),
    inkMuted = Color(0xFF5F5B53),
    inkSelectionBackground = Color(0x47FFB74D),
    caretColor = Color(0xFFFFC978),
    controlSurface = Color(0xFF1A1B20),
    controlSelectedSurface = Color(0xFF2B2D33),
    onControlSurface = Color(0xFFDAD4CA),
    onSelectedControlSurface = Color(0xFFFFE0B2),
    onDarkControlInk = Color(0xFFF4EFE6),
    railMetalBase = Color(0xFF202226),
    railMetalHighlight = Color(0xFF3E4148),
    railMetalShadow = Color(0xFF040406),
    carriageHousingTop = Color(0xFF565B4B),
    carriageHousingBase = Color(0xFF2A2D25),
    carriageHousingShadow = Color(0xFF070806),
    capsuleBody = Color(0xFF2A2D25),
    capsuleAccent = Color(0xFFFFC56E),
    capsuleGlow = Color(0x88FFE0B2),
    hairlineBorder = Color(0x22EDE8DF),
    dangerInk = Color(0xFFE06C58)
)

/**
 * Theme B: Vintage Paper
 * Warm studio desk mat framing an aged cream rag paper sheet with charcoal-olive machinery.
 */
val VintagePaperPalette = TypecraftColorPalette(
    isDark = false,
    backgroundPrimary = Color(0xFFDCD3C1),
    backgroundSecondary = Color(0xFFD1C6B2),
    paperSheetPrimary = Color(0xFFF6F1E6),
    paperSheetSecondary = Color(0xFFEDE4D2),
    paperSheetEdgeHighlight = Color(0xCCFFFDF9),
    paperSheetEdgeShadow = Color(0x4D5E523E),
    surfaceElevated = Color(0xFFEDE5D5),
    surfaceInset = Color(0xFFE0D6C3),
    spotlightCore = Color(0xFFFFFCF6),
    spotlightMid = Color(0xFFEBDDC3),
    spotlightAmbientAlpha = 0.16f,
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
    hairlineBorder = Color(0x28473D2F),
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
        paperSheetPrimary = animateColorAsState(target.paperSheetPrimary, colorSpec, label = "paperPrimary").value,
        paperSheetSecondary = animateColorAsState(target.paperSheetSecondary, colorSpec, label = "paperSecondary").value,
        paperSheetEdgeHighlight = animateColorAsState(target.paperSheetEdgeHighlight, colorSpec, label = "paperEdgeHi").value,
        paperSheetEdgeShadow = animateColorAsState(target.paperSheetEdgeShadow, colorSpec, label = "paperEdgeShadow").value,
        surfaceElevated = animateColorAsState(target.surfaceElevated, colorSpec, label = "surfaceElevated").value,
        surfaceInset = animateColorAsState(target.surfaceInset, colorSpec, label = "surfaceInset").value,
        spotlightCore = animateColorAsState(target.spotlightCore, colorSpec, label = "spotlightCore").value,
        spotlightMid = animateColorAsState(target.spotlightMid, colorSpec, label = "spotlightMid").value,
        spotlightAmbientAlpha = animateFloatAsState(target.spotlightAmbientAlpha, floatSpec, label = "spotlightAlpha").value,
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
