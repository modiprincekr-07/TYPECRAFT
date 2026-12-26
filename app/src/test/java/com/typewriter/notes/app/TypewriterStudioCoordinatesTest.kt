package com.typewriter.notes.app

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.unit.dp
import com.typewriter.notes.app.engine.physics.MechanicalPhysicsEngine
import com.typewriter.notes.app.ui.components.TypewriterStudioCoordinates
import com.typewriter.notes.app.ui.components.TypewriterStudioLayer
import kotlin.math.abs
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TypewriterStudioCoordinatesTest {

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
    fun `studio defines strict 8-layer architecture without duplicate orders`() {
        val layers = TypewriterStudioLayer.entries
        assertEquals(8, layers.size)
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 7, 8), layers.map { it.order })
    }

    @Test
    fun `machine deck height adapts dynamically across compact keyboard, phone, and tablet heights`() {
        val compactImeHeight = TypewriterStudioCoordinates.computeMachineDeckHeight(180.dp)
        val regularPhoneHeight = TypewriterStudioCoordinates.computeMachineDeckHeight(500.dp)
        val largeTabletHeight = TypewriterStudioCoordinates.computeMachineDeckHeight(900.dp)

        assertTrue(compactImeHeight >= 92.dp)
        assertTrue(compactImeHeight < regularPhoneHeight)
        assertTrue(regularPhoneHeight <= 142.dp)
        assertEquals(142.dp, largeTabletHeight)
    }

    @Test
    fun `paper caret x maps column-for-column into centered 90-percent machine deck rail`() {
        val deckW = 1000f
        val paperW = 900f // left margin in deck = 50f, right edge = 950f
        val marginPx = 24f

        val centerMapped = TypewriterStudioCoordinates.mapPaperXToDeckX(
            paperCaretX = 450f,
            paperWidthPx = paperW,
            deckWidthPx = deckW,
            railMarginPx = marginPx
        )
        assertEquals(500f, centerMapped, 0.01f)

        val clampedLeft = TypewriterStudioCoordinates.mapPaperXToDeckX(
            paperCaretX = 0f,
            paperWidthPx = paperW,
            deckWidthPx = deckW,
            railMarginPx = marginPx
        )
        assertEquals(74f, clampedLeft, 0.01f)

        val clampedRight = TypewriterStudioCoordinates.mapPaperXToDeckX(
            paperCaretX = 900f,
            paperWidthPx = paperW,
            deckWidthPx = deckW,
            railMarginPx = marginPx
        )
        assertEquals(926f, clampedRight, 0.01f)
    }

    @Test
    fun `safe scroll delta keeps active typing line cleanly above platen reserve`() {
        val deltaDown = TypewriterStudioCoordinates.computeSafePaperScrollDelta(
            caretTopInPaperY = 470f,
            caretBottomInPaperY = 496f,
            paperViewportHeightPx = 500f,
            topPadPx = 26f,
            bottomReservePx = 24f
        )
        assertEquals(20f, deltaDown, 0.01f)

        val deltaUp = TypewriterStudioCoordinates.computeSafePaperScrollDelta(
            caretTopInPaperY = 10f,
            caretBottomInPaperY = 36f,
            paperViewportHeightPx = 500f,
            topPadPx = 26f,
            bottomReservePx = 24f
        )
        assertEquals(-16f, deltaUp, 0.01f)

        val noScroll = TypewriterStudioCoordinates.computeSafePaperScrollDelta(
            caretTopInPaperY = 120f,
            caretBottomInPaperY = 148f,
            paperViewportHeightPx = 500f,
            topPadPx = 26f,
            bottomReservePx = 24f
        )
        assertEquals(0f, noScroll, 0.01f)
    }

    @Test
    fun `striker throws forward on keystroke and rollers turn continuously left to right`() {
        val dispatcher = StandardTestDispatcher()
        val clock = ManualClock()
        val scope = TestScope(dispatcher + clock)
        val engine = MechanicalPhysicsEngine(scope = scope)

        engine.updateCaretTarget(targetX = 80f, targetY = 120f)
        dispatcher.scheduler.runCurrent()
        val initialRoller = engine.rollerAngleRadProvider()

        // Step right while hitting a key
        engine.updateCaretTarget(targetX = 108f, targetY = 120f)
        engine.triggerKeystrokeRecoil(isDelete = false)
        dispatcher.scheduler.runCurrent()

        repeat(3) {
            clock.step()
            dispatcher.scheduler.runCurrent()
            engine.stepFrame(clock.nanos, 900f, 500f)
        }

        assertTrue("Striker should swing positively toward platen", engine.strikerThrowProvider() > 0.05f)
        assertTrue("Roller angle must rotate clockwise moving left -> right", engine.rollerAngleRadProvider() > initialRoller)

        // Let springs settle completely
        repeat(80) {
            clock.step()
            dispatcher.scheduler.runCurrent()
            engine.stepFrame(clock.nanos, 900f, 500f)
        }
        assertTrue(abs(engine.strikerThrowProvider()) < 0.03f)
        assertEquals(108f, engine.capsuleXProvider(), 1.0f)
    }
}
