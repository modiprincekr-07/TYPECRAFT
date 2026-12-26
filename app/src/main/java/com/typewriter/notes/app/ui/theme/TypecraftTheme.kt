package com.typewriter.notes.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

val LocalTypecraftColors = staticCompositionLocalOf { CinematicDarkPalette }
val LocalTypecraftTypography = staticCompositionLocalOf { DefaultTypecraftTypography }
val LocalTypecraftThemeMode = staticCompositionLocalOf { TypecraftThemeMode.CINEMATIC_DARK }

object TypecraftTheme {
    val colors: TypecraftColorPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalTypecraftColors.current

    val typography: TypecraftTypography
        @Composable
        @ReadOnlyComposable
        get() = LocalTypecraftTypography.current

    val mode: TypecraftThemeMode
        @Composable
        @ReadOnlyComposable
        get() = LocalTypecraftThemeMode.current
}

/**
 * Root theme provider for TYPECRAFT.
 *
 * Visual styling is driven entirely by [TypecraftColorPalette] and [TypecraftTypography].
 * Material 3 is wired underneath strictly for functional foundations (IME text selection,
 * accessibility contrast/semantics, and content color propagation).
 */
@Composable
fun TypecraftTheme(
    themeMode: TypecraftThemeMode = TypecraftThemeMode.CINEMATIC_DARK,
    typography: TypecraftTypography = DefaultTypecraftTypography,
    content: @Composable () -> Unit
) {
    val targetPalette = paletteFor(themeMode)
    val animatedColors = animateTypecraftColors(target = targetPalette)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            val useDarkSystemBarIcons = !targetPalette.isDark
            insetsController.isAppearanceLightStatusBars = useDarkSystemBarIcons
            insetsController.isAppearanceLightNavigationBars = useDarkSystemBarIcons
        }
    }

    val functionalColorScheme = if (animatedColors.isDark) {
        darkColorScheme(
            primary = animatedColors.capsuleAccent,
            onPrimary = animatedColors.backgroundPrimary,
            background = animatedColors.backgroundPrimary,
            onBackground = animatedColors.inkPrimary,
            surface = animatedColors.surfaceElevated,
            onSurface = animatedColors.inkPrimary,
            surfaceVariant = animatedColors.backgroundSecondary,
            onSurfaceVariant = animatedColors.inkSecondary,
            error = animatedColors.dangerInk
        )
    } else {
        lightColorScheme(
            primary = animatedColors.capsuleAccent,
            onPrimary = animatedColors.surfaceElevated,
            background = animatedColors.backgroundPrimary,
            onBackground = animatedColors.inkPrimary,
            surface = animatedColors.surfaceElevated,
            onSurface = animatedColors.inkPrimary,
            surfaceVariant = animatedColors.backgroundSecondary,
            onSurfaceVariant = animatedColors.inkSecondary,
            error = animatedColors.dangerInk
        )
    }

    val textSelectionColors = TextSelectionColors(
        handleColor = animatedColors.caretColor,
        backgroundColor = animatedColors.inkSelectionBackground
    )

    MaterialTheme(
        colorScheme = functionalColorScheme,
        typography = typography.toFunctionalMaterialTypography()
    ) {
        CompositionLocalProvider(
            LocalTypecraftColors provides animatedColors,
            LocalTypecraftTypography provides typography,
            LocalTypecraftThemeMode provides themeMode,
            LocalContentColor provides animatedColors.inkPrimary,
            LocalTextSelectionColors provides textSelectionColors,
            content = content
        )
    }
}
