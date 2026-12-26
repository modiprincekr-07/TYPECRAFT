package com.typewriter.notes.app

import com.typewriter.notes.app.ui.theme.CinematicDarkPalette
import com.typewriter.notes.app.ui.theme.TypecraftThemeMode
import com.typewriter.notes.app.ui.theme.VintagePaperPalette
import com.typewriter.notes.app.ui.theme.paletteFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeTokensTest {

    @Test
    fun `theme mode defaults to cinematic dark for unknown storage keys`() {
        assertEquals(TypecraftThemeMode.CINEMATIC_DARK, TypecraftThemeMode.fromStorageKey(null))
        assertEquals(TypecraftThemeMode.CINEMATIC_DARK, TypecraftThemeMode.fromStorageKey("unknown"))
        assertEquals(TypecraftThemeMode.VINTAGE_PAPER, TypecraftThemeMode.fromStorageKey("vintage_paper"))
    }

    @Test
    fun `theme mode toggles cleanly between dark and paper`() {
        assertEquals(TypecraftThemeMode.VINTAGE_PAPER, TypecraftThemeMode.CINEMATIC_DARK.toggled())
        assertEquals(TypecraftThemeMode.CINEMATIC_DARK, TypecraftThemeMode.VINTAGE_PAPER.toggled())
    }

    @Test
    fun `palettes match theme polarity and exact spec ink and paper tokens`() {
        val dark = paletteFor(TypecraftThemeMode.CINEMATIC_DARK)
        val paper = paletteFor(TypecraftThemeMode.VINTAGE_PAPER)

        assertTrue(dark.isDark)
        assertFalse(paper.isDark)
        assertEquals(CinematicDarkPalette, dark)
        assertEquals(VintagePaperPalette, paper)
    }
}
