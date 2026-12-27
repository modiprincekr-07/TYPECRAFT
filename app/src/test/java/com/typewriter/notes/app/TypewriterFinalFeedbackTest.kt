package com.typewriter.notes.app

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.typewriter.notes.app.data.local.EditorControlSettings
import com.typewriter.notes.app.data.local.StudioPreferences
import com.typewriter.notes.app.engine.editor.CaretTracker
import com.typewriter.notes.app.engine.editor.InlineStyleType
import com.typewriter.notes.app.engine.editor.RichDocumentData
import com.typewriter.notes.app.engine.editor.RichTextController
import com.typewriter.notes.app.engine.editor.RichTextSerializer
import com.typewriter.notes.app.engine.editor.TypewriterInputEvent
import com.typewriter.notes.app.engine.physics.MechanicalPhysicsEngine
import com.typewriter.notes.app.engine.physics.ParticleSystem
import com.typewriter.notes.app.ui.components.TypewriterStudioCoordinates
import kotlin.math.abs
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TypewriterFinalFeedbackTest {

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
    fun `rgbLedsAndHammerStrikeRespondToKeystrokesAndSuppressBulkPaste`() {
        val dispatcher = StandardTestDispatcher()
        val clock = ManualClock()
        val scope = TestScope(dispatcher + clock)
        val engine = MechanicalPhysicsEngine(scope = scope)

        engine.updateCaretTarget(targetX = 110f, targetY = 120f)
        dispatcher.scheduler.runCurrent()

        // Bulk paste must not trigger hammer strike or RGB LED flashes
        engine.triggerMechanicalInputEvent(TypewriterInputEvent.BULK_PASTE)
        dispatcher.scheduler.runCurrent()
        clock.step()
        dispatcher.scheduler.runCurrent()
        assertEquals(0f, engine.strikerThrowProvider(), 0.001f)
        assertEquals(0f, engine.blueLedProvider(), 0.001f)
        assertEquals(0f, engine.redLedProvider(), 0.001f)
        assertEquals(0f, engine.greenLedProvider(), 0.001f)

        // Normal char insert -> Blue LED + two-phase hammer strike + stamp flash
        engine.triggerMechanicalInputEvent(TypewriterInputEvent.CHAR_INSERT)
        dispatcher.scheduler.runCurrent()
        var peakBlue = engine.blueLedProvider()
        var peakStriker = engine.strikerThrowProvider()
        var peakStampFlash = engine.stampFlashProvider()
        repeat(10) {
            clock.step()
            dispatcher.scheduler.runCurrent()
            peakBlue = maxOf(peakBlue, engine.blueLedProvider())
            peakStriker = maxOf(peakStriker, engine.strikerThrowProvider())
            peakStampFlash = maxOf(peakStampFlash, engine.stampFlashProvider())
        }
        assertTrue(peakBlue > 0.25f)
        assertEquals(0f, engine.redLedProvider(), 0.001f)
        assertEquals(0f, engine.greenLedProvider(), 0.001f)
        assertTrue(peakStriker > 0.25f)
        assertTrue(peakStampFlash > 0.25f)

        // Backspace -> Red LED flash
        engine.triggerMechanicalInputEvent(TypewriterInputEvent.BACKSPACE)
        dispatcher.scheduler.runCurrent()
        clock.step()
        dispatcher.scheduler.runCurrent()
        assertTrue(engine.redLedProvider() > 0.25f)

        // Enter -> Green LED flash
        engine.triggerMechanicalInputEvent(TypewriterInputEvent.ENTER)
        dispatcher.scheduler.runCurrent()
        clock.step()
        dispatcher.scheduler.runCurrent()
        assertTrue(engine.greenLedProvider() > 0.25f)
    }

    @Test
    fun `enterRotatesPlatenGearsAndTriggersPaperGravityDroopAndParticleStepStaysFinite`() {
        val dispatcher = StandardTestDispatcher()
        val clock = ManualClock()
        val scope = TestScope(dispatcher + clock)
        val engine = MechanicalPhysicsEngine(scope = scope)

        engine.updateCaretTarget(targetX = 96f, targetY = 140f)
        dispatcher.scheduler.runCurrent()

        val initialPlatenAngle = engine.platenRollerAngleRadProvider()
        engine.triggerMechanicalInputEvent(TypewriterInputEvent.ENTER)
        dispatcher.scheduler.runCurrent()

        var maxDroopObserved = 0f
        repeat(8) {
            clock.step()
            dispatcher.scheduler.runCurrent()
            maxDroopObserved = maxOf(maxDroopObserved, abs(engine.paperGravityDroopProvider()))
        }

        assertTrue(engine.platenRollerAngleRadProvider() > initialPlatenAngle)
        assertTrue(maxDroopObserved > 0.05f)

        val particles = ParticleSystem()
        particles.step(
            dtSeconds = 0.016f,
            viewportWidth = 360f,
            viewportHeight = 640f,
            spotlightX = 180f,
            spotlightY = 240f,
            carriageVelocityX = 240f,
            carriageAccelerationX = 80f,
            gravityScale = 1f,
            sparkIntensity = 1f,
            reducedMotion = false
        )
        assertFalse(engine.capsuleXProvider().isNaN())
        assertFalse(engine.paperGravityDroopProvider().isNaN())
    }

    @Test
    fun `smartAutoListsCheckboxesAndNotificationToggle`() {
        // Hyphen "- " transforms cleanly to bullet "• ", Enter continues "• ", empty Enter exits
        var doc = RichDocumentData()
        var res = RichTextController.applyTextEdit(
            currentDoc = doc,
            previousSelection = TextRange.Zero,
            incomingValue = TextFieldValue("- ", TextRange(2)),
            activeTypingStyles = emptySet()
        )
        assertEquals("• ", res.document.text)
        assertEquals(TextRange(2), res.selection)

        doc = res.document
        res = RichTextController.applyTextEdit(
            currentDoc = doc,
            previousSelection = TextRange(2),
            incomingValue = TextFieldValue("• Buy paper", TextRange(11)),
            activeTypingStyles = emptySet()
        )
        res = RichTextController.applyTextEdit(
            currentDoc = res.document,
            previousSelection = TextRange(11),
            incomingValue = TextFieldValue("• Buy paper\n", TextRange(12)),
            activeTypingStyles = emptySet()
        )
        assertEquals("• Buy paper\n• ", res.document.text)

        // Pressing Enter on empty bullet exits list
        res = RichTextController.applyTextEdit(
            currentDoc = res.document,
            previousSelection = res.selection,
            incomingValue = TextFieldValue("${res.document.text}\n", TextRange(res.document.text.length + 1)),
            activeTypingStyles = emptySet()
        )
        assertEquals("• Buy paper\n", res.document.text)

        // Numbered list auto-increments on Enter
        doc = RichDocumentData(text = "1. First")
        res = RichTextController.applyTextEdit(
            currentDoc = doc,
            previousSelection = TextRange(8),
            incomingValue = TextFieldValue("1. First\n", TextRange(9)),
            activeTypingStyles = emptySet()
        )
        assertEquals("1. First\n2. ", res.document.text)

        // "[] " transforms cleanly into unicode interactive checkbox "☐ " and notification toggles it
        res = RichTextController.applyTextEdit(
            currentDoc = RichDocumentData(),
            previousSelection = TextRange.Zero,
            incomingValue = TextFieldValue("[] ", TextRange(3)),
            activeTypingStyles = emptySet()
        )
        assertEquals("☐ ", res.document.text)
        assertTrue(RichTextController.hasChecklistItems(res.document.text))

        val itemDoc = RichDocumentData(text = "☐ Oil platen\n☐ Fresh ribbon")
        assertFalse(RichTextController.areAllChecklistItemsChecked(itemDoc.text))
        val toggledOnce = RichTextController.toggleFirstChecklistItem(itemDoc)
        assertNotNull(toggledOnce)
        assertEquals("☑ Oil platen\n☐ Fresh ribbon", toggledOnce!!.text)
        assertTrue(RichTextSerializer.toPlainTextPreview("", toggledOnce).contains("✓ Oil platen"))

        val toggledTwice = RichTextController.toggleFirstChecklistItem(toggledOnce)
        assertNotNull(toggledTwice)
        assertEquals("☑ Oil platen\n☑ Fresh ribbon", toggledTwice!!.text)
        assertTrue(RichTextController.areAllChecklistItemsChecked(toggledTwice.text))
    }

    @Test
    fun `inlineDelimitersStyleWithoutCorruptingContractions`() {
        val base = RichDocumentData(text = "don't *bold")
        val boldRes = RichTextController.applyTextEdit(
            currentDoc = base,
            previousSelection = TextRange(base.text.length),
            incomingValue = TextFieldValue("don't *bold*", TextRange(12)),
            activeTypingStyles = emptySet()
        )
        assertEquals("don't bold", boldRes.document.text)
        assertTrue(
            boldRes.document.inlineSpans.any {
                it.style == InlineStyleType.BOLD &&
                    boldRes.document.text.substring(it.start, it.end) == "bold"
            }
        )

        val underRes = RichTextController.applyTextEdit(
            currentDoc = RichDocumentData(text = "_line"),
            previousSelection = TextRange(5),
            incomingValue = TextFieldValue("_line_", TextRange(6)),
            activeTypingStyles = emptySet()
        )
        assertEquals("line", underRes.document.text)
        assertTrue(underRes.document.inlineSpans.any { it.style == InlineStyleType.UNDERLINE })

        val italicRes = RichTextController.applyTextEdit(
            currentDoc = RichDocumentData(text = "we don't rush 'note"),
            previousSelection = TextRange(19),
            incomingValue = TextFieldValue("we don't rush 'note'", TextRange(20)),
            activeTypingStyles = emptySet()
        )
        assertEquals("we don't rush note", italicRes.document.text)
        assertEquals(1, italicRes.document.inlineSpans.count { it.style == InlineStyleType.ITALIC })
        assertEquals(
            "note",
            italicRes.document.text.substring(
                italicRes.document.inlineSpans.first().start,
                italicRes.document.inlineSpans.first().end
            )
        )

        val strikeRes = RichTextController.applyTextEdit(
            currentDoc = RichDocumentData(text = "<old"),
            previousSelection = TextRange(4),
            incomingValue = TextFieldValue("<old>", TextRange(5)),
            activeTypingStyles = emptySet()
        )
        assertEquals("old", strikeRes.document.text)
        assertTrue(strikeRes.document.inlineSpans.any { it.style == InlineStyleType.STRIKETHROUGH })
    }

    @Test
    fun `studioPreferencesDefaultAudibleTypewriterSoundVolume`() {
        val defaults = StudioPreferences()
        assertTrue(defaults.soundEnabled)
        assertTrue(defaults.soundVolume >= 0.80f)
    }

    @Test
    fun `verticalNotificationChecklistExtractionAndIndexedTogglePreservesOrder`() {
        val doc = RichDocumentData(text = "☐ tel\n☐ haldi\n☑ sabji\n☐ msal")
        val items = RichTextController.extractChecklistItems(doc.text)
        assertEquals(4, items.size)
        assertEquals(listOf("tel", "haldi", "sabji", "msal"), items.map { it.text })
        assertEquals(listOf(false, false, true, false), items.map { it.isChecked })

        // Notification preview separates items vertically by newline, never horizontal collapse
        val preview = RichTextSerializer.toPlainTextPreview("", doc)
        assertEquals("☐ tel\n☐ haldi\n✓ sabji\n☐ msal", preview)

        // Toggling row index 1 flips ONLY "haldi" without altering "tel" or "sabji"
        val toggledSecond = RichTextController.toggleChecklistItemByIndex(doc, 1)
        assertNotNull(toggledSecond)
        assertEquals("☐ tel\n☑ haldi\n☑ sabji\n☐ msal", toggledSecond!!.text)
    }

    @Test
    fun `distinctLettersActivateDifferentTypebarsAndCarriageShiftsHorizontallyAcrossLineAndReturnsOnEnter`() {
        val dispatcher = StandardTestDispatcher()
        val clock = ManualClock()
        val scope = TestScope(dispatcher + clock)
        val engine = MechanicalPhysicsEngine(scope = scope)

        // Verify deterministic distinct typebar mapping across QWERTY left, center, right
        val leftIdx = TypewriterStudioCoordinates.mapInputToTypebarIndex(TypewriterInputEvent.CHAR_INSERT, 'q')
        val midIdx = TypewriterStudioCoordinates.mapInputToTypebarIndex(TypewriterInputEvent.CHAR_INSERT, 'g')
        val rightIdx = TypewriterStudioCoordinates.mapInputToTypebarIndex(TypewriterInputEvent.CHAR_INSERT, 'p')
        assertTrue("Expected distinct left ($leftIdx), mid ($midIdx), right ($rightIdx) arms",
            leftIdx != midIdx && midIdx != rightIdx && leftIdx != rightIdx)

        // Caret extraction suppresses IME composition and bulk paste
        val prev = TextFieldValue("hi", TextRange(2))
        assertEquals('!', CaretTracker.extractCommittedChar(prev, TextFieldValue("hi!", TextRange(3))))
        assertEquals(null, CaretTracker.extractCommittedChar(prev, TextFieldValue("hi", TextRange(1), TextRange(0, 2))))
        assertEquals(null, CaretTracker.extractCommittedChar(prev, TextFieldValue("hi pasted block", TextRange(15))))

        // Horizontal carriage shift: starts positive (shifted right) at left margin, moves left (negative) across line
        val paperW = 320f
        engine.updateCaretTarget(targetX = 24f, targetY = 120f, paperWidthPx = paperW)
        dispatcher.scheduler.runCurrent()
        val startCarriageX = engine.carriageOffsetXProvider()
        assertTrue("At left margin carriage should be shifted right (>0), was $startCarriageX", startCarriageX > 40f)

        // Type 'q' and 'p' across the line
        engine.triggerMechanicalInputEvent(TypewriterInputEvent.CHAR_INSERT, typedChar = 'q')
        clock.step()
        dispatcher.scheduler.runCurrent()
        engine.stepFrame(clock.nanos, paperW, 500f)
        assertTrue("Left key 'q' bar ($leftIdx) must be swinging", engine.typebarThrowAt(leftIdx) > 0.2f)

        engine.triggerMechanicalInputEvent(TypewriterInputEvent.CHAR_INSERT, typedChar = 'p')
        engine.updateCaretTarget(targetX = 290f, targetY = 120f, paperWidthPx = paperW)
        repeat(40) {
            clock.step()
            dispatcher.scheduler.runCurrent()
            engine.stepFrame(clock.nanos, paperW, 500f)
        }
        val endCarriageX = engine.carriageOffsetXProvider()
        assertTrue("At right margin carriage must shift left (<0), was $endCarriageX", endCarriageX < -40f)
        assertTrue(endCarriageX < startCarriageX - 80f)

        // Enter slides platen + paper assembly back toward line start
        engine.updateCaretTarget(targetX = 24f, targetY = 152f, isLineWrapOrReturn = true, paperWidthPx = paperW)
        engine.triggerMechanicalInputEvent(TypewriterInputEvent.ENTER)
        repeat(80) {
            clock.step()
            dispatcher.scheduler.runCurrent()
            engine.stepFrame(clock.nanos, paperW, 500f)
        }
        assertEquals(startCarriageX, engine.carriageOffsetXProvider(), 2.5f)
    }

    @Test
    fun `torchLightDefaultsOnInDarkThemeAndOffInPaperThemeWithIndependentToggle`() {
        val defaults = EditorControlSettings()
        assertTrue(defaults.isTorchEnabledFor(isDark = true))
        assertFalse(defaults.isTorchEnabledFor(isDark = false))

        val toggledPaperOn = defaults.withTorchEnabledFor(isDark = false, enabled = true)
        assertTrue(toggledPaperOn.isTorchEnabledFor(isDark = false))
        assertTrue(toggledPaperOn.isTorchEnabledFor(isDark = true))

        val toggledDarkOff = toggledPaperOn.withTorchEnabledFor(isDark = true, enabled = false)
        assertFalse(toggledDarkOff.isTorchEnabledFor(isDark = true))
        assertTrue(toggledDarkOff.isTorchEnabledFor(isDark = false))
    }
}
