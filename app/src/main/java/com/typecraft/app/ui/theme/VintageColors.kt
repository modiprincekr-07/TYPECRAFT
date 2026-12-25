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
 * Complete color token set for TYPECRAFT's custom mechanical typewriter design language.
 */
@Immutable
data class TypecraftColorPalette(
    val isDark: Boolean,
    val backgroundPrimary: Color,
    val backgroundSecondary: Color,
    val surfaceElevated: Color,
    val surfaceInset: Color,
    val spotlightCore: Color,
    val spotlightMid: Color,
    val spotlightAmbientAlpha: Float,
    val paperGrainColor: Color,
    val paperGrainAlpha: Float,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val inkSelectionBackground: Color,
    val caretColor: Color,
    val railMetalBase: Color,
    val railMetalHighlight: Color,
    val railMetalShadow: Color,
    val capsuleBody: Color,
    val capsuleAccent: Color,
    val capsuleGlow: Color,
    val hairlineBorder: Color,
    val dangerInk: Color
)

/**
 * Theme A (Default): Cinematic Dark
 * Obsidian stage with warm tungsten spotlight, ivory ink, and brushed-metal accents.
 */
val CinematicDarkPalette = TypecraftColorPalette(
    isDark = true,
    backgroundPrimary = Color(0xFF0A0A0C),
    backgroundSecondary = Color(0xFF111114),
    surfaceElevated = Color(0xFF18181D),
    surfaceInset = Color(0xFF070709),
    spotlightCore = Color(0xFFFFE0B2),
    spotlightMid = Color(0xFFFFB74D),
    spotlightAmbientAlpha = 0.24f,
    paperGrainColor = Color(0xFFEDE8DF),
    paperGrainAlpha = 0.025f,
    inkPrimary = Color(0xFFEDE8DF),
    inkSecondary = Color(0xFF8E8B82),
    inkMuted = Color(0xFF5D5A53),
    inkSelectionBackground = Color(0x47FFB74D),
    caretColor = Color(0xFFFFB74D),
    railMetalBase = Color(0xFF1E2025),
    railMetalHighlight = Color(0xFF343740),
    railMetalShadow = Color(0xFF040406),
    capsuleBody = Color(0xFF262830),
    capsuleAccent = Color(0xFFFFB74D),
    capsuleGlow = Color(0x73FFE0B2),
    hairlineBorder = Color(0xFF2A2A31),
    dangerInk = Color(0xFFE06C58)
)

/**
 * Theme B: Vintage Paper
 * Aged rag paper base with organic fiber overlay, dark typewriter ink, and charcoal steel hardware.
 */
val VintagePaperPalette = TypecraftColorPalette(
    isDark = false,
    backgroundPrimary = Color(0xFFF4EFE6),
    backgroundSecondary = Color(0xFFEAE2D3),
    surfaceElevated = Color(0xFFF8F4EC),
    surfaceInset = Color(0xFFE2D9C8),
    spotlightCore = Color(0xFFFFFCF7),
    spotlightMid = Color(0xFFE8DEC9),
    spotlightAmbientAlpha = 0.12f,
    paperGrainColor = Color(0xFF594B38),
    paperGrainAlpha = 0.065f,
    inkPrimary = Color(0xFF1F1C18),
    inkSecondary = Color(0xFF6B6358),
    inkMuted = Color(0xFF9C9386),
    inkSelectionBackground = Color(0x2E1F1C18),
    caretColor = Color(0xFF1F1C18),
    railMetalBase = Color(0xFF2C2924),
    railMetalHighlight = Color(0xFF4B463E),
    railMetalShadow = Color(0x668C816E),
    capsuleBody = Color(0xFF1F1C18),
    capsuleAccent = Color(0xFFC86D2D),
    capsuleGlow = Color(0x291F1C18),
    hairlineBorder = Color(0xFFD3C9B7),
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
        railMetalBase = animateColorAsState(target.railMetalBase, colorSpec, label = "railBase").value,
        railMetalHighlight = animateColorAsState(target.railMetalHighlight, colorSpec, label = "railHighlight").value,
        railMetalShadow = animateColorAsState(target.railMetalShadow, colorSpec, label = "railShadow").value,
        capsuleBody = animateColorAsState(target.capsuleBody, colorSpec, label = "capsuleBody").value,
        capsuleAccent = animateColorAsState(target.capsuleAccent, colorSpec, label = "capsuleAccent").value,
        capsuleGlow = animateColorAsState(target.capsuleGlow, colorSpec, label = "capsuleGlow").value,
        hairlineBorder = animateColorAsState(target.hairlineBorder, colorSpec, label = "hairlineBorder").value,
        dangerInk = animateColorAsState(target.dangerInk, colorSpec, label = "dangerInk").value
    )
}
