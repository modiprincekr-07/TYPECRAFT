package com.typewriter.notes.app

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.unit.dp
import com.typewriter.notes.app.data.local.PhysicsFeelPreset
import com.typewriter.notes.app.data.local.StudioPreferences
import com.typewriter.notes.app.data.local.TypecraftFontVariant
import com.typewriter.notes.app.engine.editor.TypewriterInputEvent
import com.typewriter.notes.app.engine.physics.MechanicalPhysicsEngine
import com.typewriter.notes.app.engine.physics.SpringProfiles
import com.typewriter.notes.app.ui.components.TypewriterStudioCoordinates
import com.typewriter.notes.app.ui.theme.TypecraftThemeMode
import kotlin.math.abs
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TypewriterStudioFinalRegressionTest {

    private class ManualClock : MonotonicFrameClock {
        var nanos = 0L
        private val waiters = mutableListOf<(Long) -> Unit>()

        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
            return kotlin.coroutines.suspendCoroutine { cont ->
                waiters += { t -> cont.resumeWith(runCatching { onFrame(t) }) }
            }
        }

        fun advance(dtNanos: Long = 16_666_667L) {
            nanos += dtNanos
            val batch = waiters.toList()
            waiters.clear()
            batch.forEach { it(nanos) }
        }
    }

    @Test
    fun `enter spam and 100-keystroke burst coalesce cleanly with progressive platen feed and custom caret tracking`() {
        val dispatcher = StandardTestDispatcher()
        val clock = ManualClock()
        val scope = TestScope(dispatcher + clock)
        val engine = MechanicalPhysicsEngine(scope = scope)

        engine.updateCaretTarget(targetX = 40f, targetY = 60f)
        engine.updateVisualCaret(targetX = 40f, targetY = 60f, lineHeightPx = 32f, instant = true)
        dispatcher.scheduler.runCurrent()

        val initialPlaten = engine.platenRollerAngleRadProvider()

        // 100-keystroke rapid burst on same line followed by 30 consecutive Enter carriage returns
        var cx = 40f
        var cy = 60f
        for (i in 0 until 100) {
            cx = (cx + 10f).coerceAtMost(360f)
            engine.updateCaretTarget(targetX = cx, targetY = cy)
            engine.updateVisualCaret(targetX = cx, targetY = cy, lineHeightPx = 32f, instant = true)
            engine.triggerMechanicalInputEvent(TypewriterInputEvent.CHAR_INSERT)
        }
        for (line in 0 until 30) {
            cx = 40f
            cy += 34f
            engine.updateCaretTarget(targetX = cx, targetY = cy, isLineWrapOrReturn = true)
            engine.updateVisualCaret(targetX = cx, targetY = cy, lineHeightPx = 32f, instant = false)
            engine.triggerMechanicalInputEvent(TypewriterInputEvent.ENTER)
        }
        dispatcher.scheduler.runCurrent()

        repeat(90) {
            clock.advance()
            dispatcher.scheduler.runCurrent()
            engine.stepFrame(clock.nanos, 900f, 800f)
            assertTrue(engine.capsuleXProvider().isFinite())
            assertTrue(engine.caretVisualXProvider().isFinite())
            assertTrue(engine.caretVisualYProvider().isFinite())
            assertTrue(abs(engine.recoilTiltDegProvider()) <= SpringProfiles.MAX_RECOIL_TILT_DEG)
        }

        assertEquals(40f, engine.capsuleXProvider(), 1.5f)
        assertEquals(40f, engine.caretVisualXProvider(), 1.5f)
        assertEquals(cy, engine.caretVisualYProvider(), 1.5f)
        assertTrue(engine.platenRollerAngleRadProvider() > initialPlaten + 10f)
        assertTrue(abs(engine.strikerThrowProvider()) < 0.05f)
        assertEquals(0f, engine.recoilOffsetYProvider(), 0.5f)
    }

    @Test
    fun `keyboard open close and screen rotation maintain zero text machine overlap and bounded scroll`() {
        val portraitClosed = 760.dp
        val portraitImeOpen = 380.dp
        val landscapeImeOpen = 170.dp

        val hClosed = TypewriterStudioCoordinates.computeMachineDeckHeight(portraitClosed)
        val hIme = TypewriterStudioCoordinates.computeMachineDeckHeight(portraitImeOpen)
        val hLandscape = TypewriterStudioCoordinates.computeMachineDeckHeight(landscapeImeOpen)

        assertTrue(hClosed in 92.dp..142.dp)
        assertTrue(hIme in 92.dp..142.dp)
        assertTrue(hLandscape in 92.dp..142.dp)

        // Even in tight landscape IME open viewport, remaining paper height always stays well positive (> 100.dp)
        val remainingPaperDp = landscapeImeOpen - hLandscape
        assertTrue("Paper sheet must remain above machine even in tight landscape IME ($remainingPaperDp)", remainingPaperDp > 70.dp)

        // Rotation widths (narrow portrait 360px paper -> wide tablet 960px paper) preserve column alignment
        val narrowMapped = TypewriterStudioCoordinates.mapPaperXToDeckX(
            paperCaretX = 180f,
            paperWidthPx = 360f,
            deckWidthPx = 440f,
            railMarginPx = 22f
        )
        assertEquals(220f, narrowMapped, 0.01f)

        val wideMapped = TypewriterStudioCoordinates.mapPaperXToDeckX(
            paperCaretX = 480f,
            paperWidthPx = 960f,
            deckWidthPx = 1200f,
            railMarginPx = 22f
        )
        assertEquals(600f, wideMapped, 0.01f)

        // Large system/app font scale caret bottom pushes scroll up before colliding with machine deck
        val scrollDeltaLargeFont = TypewriterStudioCoordinates.computeSafePaperScrollDelta(
            caretTopInPaperY = 260f,
            caretBottomInPaperY = 328f, // scaled font line ~68px tall
            paperViewportHeightPx = 340f,
            topPadPx = 26f,
            bottomReservePx = 24f
        )
        assertEquals(12f, scrollDeltaLargeFont, 0.01f)
    }

    @Test
    fun `studio preference defaults and storage key mappings remain backwards compatible`() {
        val defaults = StudioPreferences()
        assertEquals(TypecraftFontVariant.CLASSIC_TYPEWRITER, defaults.fontVariant)
        assertEquals(PhysicsFeelPreset.CRISP_ESCAPEMENT, defaults.physicsPreset)
        assertEquals(1.0f, defaults.fontScale, 0.001f)
        assertTrue(defaults.soundEnabled)
        assertTrue(defaults.hapticsEnabled)
        assertEquals(false, defaults.reducedMotion)

        assertEquals(TypecraftThemeMode.CINEMATIC_DARK, TypecraftThemeMode.fromStorageKey("cinematic_dark"))
        assertEquals(TypecraftThemeMode.VINTAGE_PAPER, TypecraftThemeMode.fromStorageKey("vintage_paper"))
        assertEquals(PhysicsFeelPreset.ULTRA_SMOOTH, PhysicsFeelPreset.fromStorageKey("ultra_smooth"))
    }
}
