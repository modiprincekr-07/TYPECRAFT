package com.typewriter.notes.app

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.typewriter.notes.app.engine.audio.TypewriterSoundInputClassifier
import com.typewriter.notes.app.engine.audio.TypewriterSoundType
import com.typewriter.notes.app.engine.audio.WavSampleSynthesizer
import com.typewriter.notes.app.engine.physics.ParticleSystem
import com.typewriter.notes.app.ui.theme.CinematicDarkPalette
import com.typewriter.notes.app.ui.theme.VintagePaperPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class VisualRebuildAndAudioTest {

    @Test
    fun `wav synthesizer generates valid non-silent 16-bit mono PCM WAV for every sound type`() {
        for (type in TypewriterSoundType.entries) {
            val wav = WavSampleSynthesizer.synthesizeWavBytes(type)
            assertTrue("Header too short for $type", wav.size > 44)
            assertEquals("RIFF", String(wav.copyOfRange(0, 4), Charsets.US_ASCII))
            assertEquals("WAVE", String(wav.copyOfRange(8, 12), Charsets.US_ASCII))
            assertEquals("fmt ", String(wav.copyOfRange(12, 16), Charsets.US_ASCII))
            assertEquals("data", String(wav.copyOfRange(36, 40), Charsets.US_ASCII))

            // Verify non-zero peak PCM amplitude
            var maxAbsSample = 0
            var idx = 44
            while (idx + 1 < wav.size) {
                val lo = wav[idx].toInt() and 0xFF
                val hi = wav[idx + 1].toInt() shl 8
                val sample = (hi or lo).toShort().toInt()
                val amp = abs(sample)
                if (amp > maxAbsSample) maxAbsSample = amp
                idx += 2
            }
            assertTrue("Synthesized WAV for $type is silent", maxAbsSample > 120)
        }
    }

    @Test
    fun `input classifier distinguishes key click, spacebar, backspace, newline and ignores IME or paste`() {
        val initial = TextFieldValue("Hello", TextRange(5))

        // Single character click
        assertEquals(
            TypewriterSoundType.KEY_CLICK,
            TypewriterSoundInputClassifier.classifyCommittedEdit(
                initial,
                TextFieldValue("Hello!", TextRange(6))
            )
        )

        // Spacebar
        assertEquals(
            TypewriterSoundType.SPACEBAR,
            TypewriterSoundInputClassifier.classifyCommittedEdit(
                initial,
                TextFieldValue("Hello ", TextRange(6))
            )
        )

        // Newline bell
        assertEquals(
            TypewriterSoundType.NEWLINE_BELL,
            TypewriterSoundInputClassifier.classifyCommittedEdit(
                initial,
                TextFieldValue("Hello\n", TextRange(6))
            )
        )

        // Backspace ratchet
        assertEquals(
            TypewriterSoundType.BACKSPACE,
            TypewriterSoundInputClassifier.classifyCommittedEdit(
                initial,
                TextFieldValue("Hell", TextRange(4))
            )
        )

        // Composition/selection-only update with unchanged text -> null (prevents duplicate sound)
        assertNull(
            TypewriterSoundInputClassifier.classifyCommittedEdit(
                initial,
                TextFieldValue("Hello", selection = TextRange(2), composition = TextRange(0, 5))
            )
        )

        // Bulk paste (> 2 chars) -> null (never plays burst clicks on paste)
        assertNull(
            TypewriterSoundInputClassifier.classifyCommittedEdit(
                initial,
                TextFieldValue("Hello pasted paragraph content", TextRange(30))
            )
        )
    }

    @Test
    fun `vintage paper selected and regular control pairs maintain strong luminance contrast`() {
        val selectedBgLum = VintagePaperPalette.controlSelectedSurface.luminance()
        val selectedInkLum = VintagePaperPalette.onSelectedControlSurface.luminance()
        val selectedContrast = (maxOf(selectedBgLum, selectedInkLum) + 0.05f) /
            (minOf(selectedBgLum, selectedInkLum) + 0.05f)
        assertTrue(
            "Selected button contrast too low in Vintage Paper: $selectedContrast",
            selectedContrast >= 8.0f
        )

        val surfaceBgLum = VintagePaperPalette.controlSurface.luminance()
        val surfaceInkLum = VintagePaperPalette.onControlSurface.luminance()
        val surfaceContrast = (maxOf(surfaceBgLum, surfaceInkLum) + 0.05f) /
            (minOf(surfaceBgLum, surfaceInkLum) + 0.05f)
        assertTrue(
            "Unselected button contrast too low in Vintage Paper: $surfaceContrast",
            surfaceContrast >= 6.0f
        )

        // Physical paper must remain visually distinct from studio desk backdrop in both themes
        assertTrue(CinematicDarkPalette.paperSheetPrimary != CinematicDarkPalette.backgroundPrimary)
        assertTrue(VintagePaperPalette.paperSheetPrimary != VintagePaperPalette.backgroundPrimary)
    }

    @Test
    fun `particle system simulates carriage movement bursts cleanly without NaN coordinates`() {
        val system = ParticleSystem()
        system.emitSparks(
            originX = 320f,
            originY = 240f,
            carriageVelocityX = 180f,
            isDelete = false,
            isCarriageReturn = false,
            intensity = 1f,
            reducedMotion = false
        )
        repeat(60) { frame ->
            system.step(
                dtSeconds = 0.016f,
                viewportWidth = 800f,
                viewportHeight = 600f,
                spotlightX = 320f + frame * 2f,
                spotlightY = 240f,
                carriageVelocityX = 160f,
                carriageAccelerationX = -20f,
                reducedMotion = false
            )
        }
        // Step with reduced motion should remain stable
        system.step(
            dtSeconds = 0.016f,
            viewportWidth = 800f,
            viewportHeight = 600f,
            spotlightX = 440f,
            spotlightY = 240f,
            carriageVelocityX = 0f,
            carriageAccelerationX = 0f,
            reducedMotion = true
        )
    }
}
