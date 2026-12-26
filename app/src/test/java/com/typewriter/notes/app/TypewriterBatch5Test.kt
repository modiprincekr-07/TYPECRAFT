package com.typewriter.notes.app

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import com.typewriter.notes.app.engine.editor.TypewriterInputEvent
import com.typewriter.notes.app.engine.haptics.TypewriterHapticEngine
import com.typewriter.notes.app.engine.haptics.TypewriterHapticEvent
import com.typewriter.notes.app.engine.physics.MechanicalPhysicsEngine
import com.typewriter.notes.app.engine.physics.SpringProfiles
import kotlin.math.abs
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TypewriterBatch5Test {

    private class RecordingHaptic : HapticFeedback {
        val types = mutableListOf<HapticFeedbackType>()
        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
            types += hapticFeedbackType
        }
    }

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
    fun `haptic engine distinguishes normal keys vs Enter carriage return, never fires on frames, and honors disable flag`() {
        val recorded = RecordingHaptic()
        val hapticEngine = TypewriterHapticEngine(
            composeHaptic = recorded,
            initialEnabled = true
        )

        val dispatcher = StandardTestDispatcher()
        val clock = ManualClock()
        val scope = TestScope(dispatcher + clock)
        val engine = MechanicalPhysicsEngine(
            scope = scope,
            hapticEngine = hapticEngine,
            initialHapticsEnabled = true
        )

        engine.updateCaretTarget(targetX = 100f, targetY = 100f)
        dispatcher.scheduler.runCurrent()

        // Normal key triggers TextHandleMove fallback
        engine.triggerMechanicalInputEvent(TypewriterInputEvent.CHAR_INSERT)
        // Enter triggers distinct LongPress fallback
        engine.triggerMechanicalInputEvent(TypewriterInputEvent.ENTER)
        // Bulk paste triggers zero haptics
        engine.triggerMechanicalInputEvent(TypewriterInputEvent.BULK_PASTE)
        dispatcher.scheduler.runCurrent()

        assertEquals(listOf(HapticFeedbackType.TextHandleMove, HapticFeedbackType.LongPress), recorded.types)

        // Stepping 60 animation frames never emits haptics
        repeat(60) {
            clock.step()
            dispatcher.scheduler.runCurrent()
            engine.stepFrame(clock.nanos, 800f, 600f)
        }
        assertEquals(2, recorded.types.size)

        // Disabling haptics suppresses all events cleanly
        engine.setHapticsEnabled(false)
        hapticEngine.trigger(TypewriterHapticEvent.CONTROL_DETENT)
        engine.triggerMechanicalInputEvent(TypewriterInputEvent.ENTER)
        dispatcher.scheduler.runCurrent()
        assertEquals(2, recorded.types.size)
    }

    @Test
    fun `motion spring profiles avoid toy overshoot and pauseFrameTicker resets live velocity`() {
        assertTrue(SpringProfiles.PAPER_FEED_DAMPING >= 0.90f)
        assertTrue(SpringProfiles.CARRIAGE_RETURN_DAMPING >= 0.80f)
        assertTrue(SpringProfiles.STRIKER_THROW_STIFFNESS >= 3000f)

        val dispatcher = StandardTestDispatcher()
        val clock = ManualClock()
        val scope = TestScope(dispatcher + clock)
        val engine = MechanicalPhysicsEngine(scope = scope)

        engine.updateCaretTarget(targetX = 100f, targetY = 200f)
        dispatcher.scheduler.runCurrent()
        engine.updateCaretTarget(targetX = 360f, targetY = 200f)
        dispatcher.scheduler.runCurrent()

        repeat(4) {
            clock.step()
            dispatcher.scheduler.runCurrent()
            engine.stepFrame(clock.nanos, 800f, 600f)
        }
        assertTrue(abs(engine.capsuleVelocityXProvider()) > 10f)

        // Simulate lifecycle ON_PAUSE / backgrounding
        engine.pauseFrameTicker()
        assertEquals(0f, engine.capsuleVelocityXProvider(), 0.001f)
        assertEquals(0f, engine.capsuleAccelerationXProvider(), 0.001f)
    }
}
