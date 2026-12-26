package com.typewriter.notes.app

import androidx.compose.ui.graphics.luminance
import com.typewriter.notes.app.engine.audio.TypewriterSoundType
import com.typewriter.notes.app.engine.audio.WavSampleSynthesizer
import com.typewriter.notes.app.ui.theme.CinematicDarkPalette
import com.typewriter.notes.app.ui.theme.VintagePaperPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class TypewriterBatch4Test {

    @Test
    fun `dark theme pairs near-black studio and charcoal machine with warm ivory paper and almost-black ink`() {
        assertTrue(CinematicDarkPalette.backgroundPrimary.luminance() < 0.006f)
        assertTrue(CinematicDarkPalette.surfaceElevated.luminance() > CinematicDarkPalette.backgroundPrimary.luminance())
        assertTrue(CinematicDarkPalette.surfaceElevated.luminance() < 0.04f)
        assertTrue(CinematicDarkPalette.railMetalBase.luminance() < 0.04f)

        // Dimmed warm ivory paper in dark theme so beam & shadows read clearly while preserving crisp dark-ink contrast
        assertTrue(CinematicDarkPalette.paperSheetPrimary.luminance() in 0.50f..0.75f)
        assertTrue(CinematicDarkPalette.paperInkPrimary.luminance() < 0.015f)
        val paperContrast = (CinematicDarkPalette.paperSheetPrimary.luminance() + 0.05f) /
            (CinematicDarkPalette.paperInkPrimary.luminance() + 0.05f)
        assertTrue("Dark theme ivory paper must have strong dark-ink contrast ($paperContrast)", paperContrast > 10f)

        // UI chrome text on dark charcoal Settings/Vault surfaces stays light & legible
        assertTrue(CinematicDarkPalette.inkPrimary.luminance() > 0.70f)
        assertTrue(CinematicDarkPalette.electricAccent.blue > CinematicDarkPalette.electricAccent.red)
    }

    @Test
    fun `vintage paper theme preserves high ink contrast and warm paper hierarchy`() {
        assertTrue(VintagePaperPalette.backgroundPrimary.luminance() > 0.60f)
        assertTrue(VintagePaperPalette.paperSheetPrimary.luminance() > VintagePaperPalette.backgroundPrimary.luminance())
        assertTrue(VintagePaperPalette.paperInkPrimary.luminance() < 0.015f)
    }

    @Test
    fun `sound synthesizer generates all 8 distinct typewriter sound waves cleanly`() {
        assertEquals(8, TypewriterSoundType.entries.size)
        val signatures = mutableSetOf<Int>()
        for (type in TypewriterSoundType.entries) {
            val bytes = WavSampleSynthesizer.synthesizeWavBytes(type)
            assertTrue("Expected non-empty WAV for $type", bytes.size > 44)
            var peak = 0
            var idx = 44
            while (idx + 1 < bytes.size) {
                val lo = bytes[idx].toInt() and 0xFF
                val hi = bytes[idx + 1].toInt() shl 8
                val sample = (hi or lo).toShort().toInt()
                if (abs(sample) > peak) peak = abs(sample)
                idx += 2
            }
            assertTrue("Peak amplitude for $type should be audible ($peak)", peak > 120)
            signatures += bytes.size
        }
        // Distinct durations across key click, spacebar, carriage step, backspace, bell, return, feed, save
        assertEquals(8, signatures.size)
    }
}
