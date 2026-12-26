package com.typewriter.notes.app.engine.physics

import androidx.compose.runtime.MonotonicFrameClock
import kotlin.math.abs
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MechanicalPhysicsEngineTest {

    private class ManualFrameClock : MonotonicFrameClock {
        var currentTimeNanos = 0L
        private val waiters = mutableListOf<(Long) -> Unit>()

        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
            return kotlin.coroutines.suspendCoroutine { cont ->
                waiters += { nanos ->
                    cont.resumeWith(runCatching { onFrame(nanos) })
                }
            }
        }

        fun advanceFrame(deltaNanos: Long = 16_666_667L) {
            currentTimeNanos += deltaNanos
            val snapshot = waiters.toList()
            waiters.clear()
            snapshot.forEach { it(currentTimeNanos) }
        }
    }

    @Test
    fun `classifyMotionRegime distinguishes escapement jump and carriage return`() {
        assertEquals(
            CarriageMotionRegime.ESCAPEMENT,
            SpringProfiles.classifyMotionRegime(dx = 14f, dy = 0f, isLineWrapOrReturn = false)
        )
        assertEquals(
            CarriageMotionRegime.CURSOR_JUMP,
            SpringProfiles.classifyMotionRegime(dx = 120f, dy = 0f, isLineWrapOrReturn = false)
        )
        assertEquals(
            CarriageMotionRegime.CARRIAGE_RETURN,
            SpringProfiles.classifyMotionRegime(dx = -280f, dy = 36f, isLineWrapOrReturn = false)
        )
        assertEquals(
            CarriageMotionRegime.CARRIAGE_RETURN,
            SpringProfiles.classifyMotionRegime(dx = 0f, dy = 24f, isLineWrapOrReturn = true)
        )
    }

    @Test
    fun `tunedSpring clamps damping within safe mechanical stability range`() {
        val bouncy = SpringProfiles.tunedSpring(1400f, 0.72f, bounceMultiplier = 10f)
        val stiff = SpringProfiles.tunedSpring(1400f, 0.72f, bounceMultiplier = 0.01f)

        assertTrue(bouncy.dampingRatio >= 0.45f)
        assertTrue(stiff.dampingRatio <= 1.0f)
    }

    @Test
    fun `particle system applies carriage wake and cleans up sparks in reducedMotion`() {
        val stillSystem = ParticleSystem(moteCapacity = 16, sparkCapacity = 8, seed = 42)
        val wakeSystem = ParticleSystem(moteCapacity = 16, sparkCapacity = 8, seed = 42)

        stillSystem.step(
            dtSeconds = 0.016f,
            viewportWidth = 1080f,
            viewportHeight = 1920f,
            spotlightX = 540f,
            spotlightY = 800f,
            carriageVelocityX = 0f,
            carriageAccelerationX = 0f
        )
        wakeSystem.step(
            dtSeconds = 0.016f,
            viewportWidth = 1080f,
            viewportHeight = 1920f,
            spotlightX = 540f,
            spotlightY = 800f,
            carriageVelocityX = 1600f,
            carriageAccelerationX = 3200f
        )

        var anyShifted = false
        for (i in 0 until 16) {
            if (abs(stillSystem.moteXAt(i) - wakeSystem.moteXAt(i)) > 0.01f) {
                anyShifted = true
                break
            }
        }
        assertTrue("Carriage velocity should displace motes via parallax/wake", anyShifted)

        wakeSystem.emitSparks(
            originX = 540f,
            originY = 800f,
            carriageVelocityX = 200f,
            isDelete = false,
            reducedMotion = false
        )
        assertTrue(wakeSystem.activeSparkCount() > 0)

        wakeSystem.step(
            dtSeconds = 0.016f,
            viewportWidth = 1080f,
            viewportHeight = 1920f,
            spotlightX = 540f,
            spotlightY = 800f,
            carriageVelocityX = 0f,
            carriageAccelerationX = 0f,
            reducedMotion = true
        )
        assertEquals(0, wakeSystem.activeSparkCount())
    }

    @Test
    fun `capsule tracks faster than lagging spotlight and recoil stays within bounds`() {
        val dispatcher = StandardTestDispatcher()
        val clock = ManualFrameClock()
        val testScope = TestScope(dispatcher + clock)

        var hapticCalls = 0
        val engine = MechanicalPhysicsEngine(
            scope = testScope,
            onHapticTrigger = { hapticCalls++ }
        )

        // Initial caret anchor snaps without flying from (0,0)
        engine.updateCaretTarget(targetX = 100f, targetY = 400f)
        dispatcher.scheduler.runCurrent()
        assertEquals(100f, engine.capsuleXProvider(), 0.01f)
        assertEquals(100f, engine.spotlightXProvider(), 0.01f)

        // Rapid cursor jump to x=460: capsule (stiffness=700) should lead spotlight (stiffness=260)
        engine.updateCaretTarget(targetX = 460f, targetY = 400f)
        engine.triggerKeystrokeRecoil(isDelete = false)
        dispatcher.scheduler.runCurrent()

        repeat(4) {
            clock.advanceFrame()
            dispatcher.scheduler.runCurrent()
            engine.stepFrame(clock.currentTimeNanos, 1080f, 1920f)
        }

        val capsuleX = engine.capsuleXProvider()
        val spotlightX = engine.spotlightXProvider()
        assertTrue("Capsule should advance toward 460f (was $capsuleX)", capsuleX > 120f)
        assertTrue(
            "Spotlight ($spotlightX) should lag behind capsule ($capsuleX) during travel",
            spotlightX < capsuleX
        )
        assertEquals(1, hapticCalls)
        assertTrue(
            "Recoil tilt must stay within ±1.5 deg",
            abs(engine.recoilTiltDegProvider()) <= SpringProfiles.MAX_RECOIL_TILT_DEG
        )

        // Let all springs settle to rest
        repeat(90) {
            clock.advanceFrame()
            dispatcher.scheduler.runCurrent()
            engine.stepFrame(clock.currentTimeNanos, 1080f, 1920f)
        }

        assertEquals(460f, engine.capsuleXProvider(), 1.5f)
        assertEquals(460f, engine.spotlightXProvider(), 2.5f)
        assertEquals(0f, engine.recoilOffsetYProvider(), 0.5f)
        assertEquals(0f, engine.recoilTiltDegProvider(), 0.1f)
        assertEquals(1f, engine.recoilScaleProvider(), 0.02f)
    }
}
