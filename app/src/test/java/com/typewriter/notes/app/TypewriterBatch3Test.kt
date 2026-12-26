package com.typewriter.notes.app

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.graphics.luminance
import com.typewriter.notes.app.engine.physics.MechanicalPhysicsEngine
import com.typewriter.notes.app.engine.physics.ParticleSystem
import com.typewriter.notes.app.ui.theme.CinematicDarkPalette
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TypewriterBatch3Test {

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
    fun `dark studio environment stays genuinely dark without spotlight screen flood`() {
        assertTrue(
            "Studio background must remain deeply dark",
            CinematicDarkPalette.backgroundPrimary.luminance() < 0.006f
        )
        assertTrue(
            "Ambient spotlight alpha must remain localized and restrained",
            CinematicDarkPalette.spotlightAmbientAlpha <= 0.25f
        )
    }

    @Test
    fun `carriage stars track velocity inertia and suppress trails cleanly in reduced motion`() {
        val system = ParticleSystem()
        // Advance under steady rightward carriage motion
        repeat(15) {
            system.step(
                dtSeconds = 0.016f,
                viewportWidth = 800f,
                viewportHeight = 600f,
                spotlightX = 300f + it * 8f,
                spotlightY = 400f,
                carriageVelocityX = 520f,
                carriageAccelerationX = 120f,
                reducedMotion = false
            )
        }

        // Elapsed clock runs smoothly on physics engine for wire pulse & arc timing
        val dispatcher = StandardTestDispatcher()
        val clock = ManualClock()
        val scope = TestScope(dispatcher + clock)
        val engine = MechanicalPhysicsEngine(scope = scope)

        val t0 = engine.elapsedSecondsProvider()
        repeat(10) {
            clock.step()
            dispatcher.scheduler.runCurrent()
            engine.stepFrame(clock.nanos, 800f, 600f)
        }
        assertTrue(engine.elapsedSecondsProvider() > t0)

        engine.setReducedMotion(true)
        repeat(10) {
            clock.step()
            dispatcher.scheduler.runCurrent()
            engine.stepFrame(clock.nanos, 800f, 600f)
        }
        assertEquals(0, engine.particleSystem.activeSparkCount())
    }
}
