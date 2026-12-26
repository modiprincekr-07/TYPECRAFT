package com.typewriter.notes.app

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.typewriter.notes.app.data.local.TypecraftFontVariant
import com.typewriter.notes.app.engine.editor.CaretTracker
import com.typewriter.notes.app.engine.editor.TypewriterInputEvent
import com.typewriter.notes.app.engine.physics.MechanicalPhysicsEngine
import com.typewriter.notes.app.ui.theme.TypecraftFonts
import com.typewriter.notes.app.ui.theme.VintagePaperPalette
import com.typewriter.notes.app.ui.theme.buildTypecraftTypography
import kotlin.math.abs
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TypewriterBatch2Test {

    private class ManualClock : MonotonicFrameClock {
        var nanos = 0L
        private val callbacks = mutableListOf<(Long) -> Unit>()

        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
            return kotlin.coroutines.suspendCoroutine { cont ->
                callbacks += { t -> cont.resumeWith(runCatching { onFrame(t) }) }
            }
        }

        fun step(dtNanos: Long = 16_666_667L) {
            nanos += dtNanos
            val batch = callbacks.toList()
            callbacks.clear()
            batch.forEach { it(nanos) }
        }
    }

    @Test
    fun `input event classifier differentiates char, space, backspace, enter, selection replacement, paste, and IME composition`() {
        val base = TextFieldValue("Draft", TextRange(5))

        assertEquals(
            TypewriterInputEvent.CHAR_INSERT,
            CaretTracker.classifyInputEvent(base, TextFieldValue("Drafts", TextRange(6)))
        )
        assertEquals(
            TypewriterInputEvent.SPACE,
            CaretTracker.classifyInputEvent(base, TextFieldValue("Draft ", TextRange(6)))
        )
        assertEquals(
            TypewriterInputEvent.ENTER,
            CaretTracker.classifyInputEvent(base, TextFieldValue("Draft\n", TextRange(6)))
        )
        assertEquals(
            TypewriterInputEvent.BACKSPACE,
            CaretTracker.classifyInputEvent(base, TextFieldValue("Draf", TextRange(4)))
        )

        // Highlighted span deletion -> still BACKSPACE
        val highlighted = TextFieldValue("Draft", TextRange(1, 5))
        assertEquals(
            TypewriterInputEvent.BACKSPACE,
            CaretTracker.classifyInputEvent(highlighted, TextFieldValue("D", TextRange(1)))
        )

        // Highlighted span replaced with typed letter -> SELECTION_REPLACEMENT
        assertEquals(
            TypewriterInputEvent.SELECTION_REPLACEMENT,
            CaretTracker.classifyInputEvent(highlighted, TextFieldValue("De", TextRange(2)))
        )

        // Clipboard paste (> 2 chars inserted) -> BULK_PASTE
        assertEquals(
            TypewriterInputEvent.BULK_PASTE,
            CaretTracker.classifyInputEvent(base, TextFieldValue("Draft pasted text", TextRange(17)))
        )

        // Unchanged text with composition / cursor shift -> NONE
        assertEquals(
            TypewriterInputEvent.NONE,
            CaretTracker.classifyInputEvent(base, TextFieldValue("Draft", TextRange(2), TextRange(0, 5)))
        )
    }

    @Test
    fun `enter advances platen roller and paper feed while bulk paste skips spark spam`() {
        val dispatcher = StandardTestDispatcher()
        val clock = ManualClock()
        val scope = TestScope(dispatcher + clock)
        val engine = MechanicalPhysicsEngine(scope = scope)

        engine.updateCaretTarget(targetX = 120f, targetY = 140f)
        dispatcher.scheduler.runCurrent()

        // Bulk paste emits zero keystroke sparks
        engine.triggerMechanicalInputEvent(TypewriterInputEvent.BULK_PASTE)
        dispatcher.scheduler.runCurrent()
        assertEquals(0, engine.particleSystem.activeSparkCount())

        // Enter triggers progressive paper feed + platen roller advance
        val initialPlatenAngle = engine.platenRollerAngleRadProvider()
        engine.triggerMechanicalInputEvent(TypewriterInputEvent.ENTER)
        dispatcher.scheduler.runCurrent()

        assertTrue(engine.particleSystem.activeSparkCount() > 0)
        assertTrue(engine.paperFeedOffsetYProvider() > 1f)

        repeat(40) {
            clock.step()
            dispatcher.scheduler.runCurrent()
            engine.stepFrame(clock.nanos, 800f, 900f)
        }

        assertTrue("Platen roller must rotate after Enter", engine.platenRollerAngleRadProvider() > initialPlatenAngle)
        assertTrue("Paper feed settles back smoothly to 0", abs(engine.paperFeedOffsetYProvider()) < 0.8f)
    }

    @Test
    fun `custom visual caret updates immediately on typing and glides smoothly on manual reposition`() {
        val dispatcher = StandardTestDispatcher()
        val clock = ManualClock()
        val scope = TestScope(dispatcher + clock)
        val engine = MechanicalPhysicsEngine(scope = scope)

        // Initial snap
        engine.updateVisualCaret(targetX = 40f, targetY = 60f, lineHeightPx = 30f, instant = true)
        dispatcher.scheduler.runCurrent()
        assertEquals(40f, engine.caretVisualXProvider(), 0.01f)
        assertEquals(60f, engine.caretVisualYProvider(), 0.01f)
        assertEquals(30f, engine.caretVisualHeightProvider(), 0.01f)

        // Manual cursor tap smoothly interpolates
        engine.updateVisualCaret(targetX = 220f, targetY = 180f, lineHeightPx = 34f, instant = false)
        dispatcher.scheduler.runCurrent()
        repeat(4) {
            clock.step()
            dispatcher.scheduler.runCurrent()
            engine.stepFrame(clock.nanos, 800f, 900f)
        }
        assertTrue(engine.caretVisualXProvider() > 60f)

        repeat(60) {
            clock.step()
            dispatcher.scheduler.runCurrent()
            engine.stepFrame(clock.nanos, 800f, 900f)
        }
        assertEquals(220f, engine.caretVisualXProvider(), 1.0f)
        assertEquals(180f, engine.caretVisualYProvider(), 1.0f)
        assertEquals(34f, engine.caretVisualHeightProvider(), 0.5f)
    }

    @Test
    fun `bundled font families load cleanly and vintage paper uses almost-black typewriter ink`() {
        val classic = buildTypecraftTypography(TypecraftFontVariant.CLASSIC_TYPEWRITER)
        val technical = buildTypecraftTypography(TypecraftFontVariant.CRISP_TECHNICAL)

        assertEquals(TypecraftFonts.CourierPrime, classic.body.fontFamily)
        assertEquals(TypecraftFonts.SpecialElite, classic.title.fontFamily)
        assertEquals(TypecraftFonts.IbmPlexMono, classic.metadata.fontFamily)
        assertEquals(TypecraftFonts.IbmPlexMono, technical.body.fontFamily)

        val inkLum = VintagePaperPalette.inkPrimary.luminance()
        val paperLum = VintagePaperPalette.paperSheetPrimary.luminance()
        val inkContrast = (maxOf(paperLum, inkLum) + 0.05f) / (minOf(paperLum, inkLum) + 0.05f)
        assertTrue("Vintage paper ink should be almost-black with >13:1 contrast ($inkContrast)", inkContrast > 13.0f)
    }
}
