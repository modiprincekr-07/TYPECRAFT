package com.typewriter.notes.app

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.typewriter.notes.app.engine.editor.EditorHistorySnapshot
import com.typewriter.notes.app.engine.editor.HeadingLevel
import com.typewriter.notes.app.engine.editor.InlineStyleType
import com.typewriter.notes.app.engine.editor.RichDocumentData
import com.typewriter.notes.app.engine.editor.RichTextController
import com.typewriter.notes.app.engine.editor.RichTextSerializer
import com.typewriter.notes.app.engine.editor.UndoRedoManager
import com.typewriter.notes.app.engine.physics.MechanicalPhysicsEngine
import com.typewriter.notes.app.engine.physics.SpringProfiles
import kotlin.math.abs
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuditStressTest {

    private class ManualClock : MonotonicFrameClock {
        var nowNanos = 0L
        private val listeners = mutableListOf<(Long) -> Unit>()

        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
            return kotlin.coroutines.suspendCoroutine { cont ->
                listeners += { t -> cont.resumeWith(runCatching { onFrame(t) }) }
            }
        }

        fun step(deltaNanos: Long = 8_333_333L) { // 120 FPS tick
            nowNanos += deltaNanos
            val copy = listeners.toList()
            listeners.clear()
            copy.forEach { it(nowNanos) }
        }
    }

    @Test
    fun `rapid typing backspace bursts and 25 line carriage returns stay stable at 120fps`() {
        val dispatcher = StandardTestDispatcher()
        val clock = ManualClock()
        val scope = TestScope(dispatcher + clock)
        val engine = MechanicalPhysicsEngine(scope = scope)

        var x = 48f
        var y = 320f
        engine.updateCaretTarget(x, y)
        dispatcher.scheduler.runCurrent()

        // 120 rapid forward characters + 25 carriage returns
        for (line in 0 until 25) {
            for (col in 0 until 5) {
                x += 22f
                engine.updateCaretTarget(x, y, isLineWrapOrReturn = false)
                engine.triggerKeystrokeRecoil(isDelete = false)
                dispatcher.scheduler.runCurrent()
                clock.step()
                dispatcher.scheduler.runCurrent()
                engine.stepFrame(clock.nowNanos, 1080f, 1920f)
                assertTrue(engine.capsuleXProvider().isFinite())
                assertTrue(engine.spotlightXProvider().isFinite())
                assertTrue(abs(engine.recoilTiltDegProvider()) <= SpringProfiles.MAX_RECOIL_TILT_DEG)
            }
            // Carriage return to left margin
            x = 48f
            y += 42f
            engine.updateCaretTarget(x, y, isLineWrapOrReturn = true)
            dispatcher.scheduler.runCurrent()
            clock.step()
            dispatcher.scheduler.runCurrent()
            engine.stepFrame(clock.nowNanos, 1080f, 1920f)
        }

        // Rapid backspace burst (40 deletes)
        x = 640f
        engine.updateCaretTarget(x, y)
        repeat(40) {
            x = (x - 14f).coerceAtLeast(48f)
            engine.updateCaretTarget(x, y)
            engine.triggerKeystrokeRecoil(isDelete = true)
            dispatcher.scheduler.runCurrent()
            clock.step()
            dispatcher.scheduler.runCurrent()
            engine.stepFrame(clock.nowNanos, 1080f, 1920f)
        }

        // Let springs settle completely onto final target
        repeat(180) {
            clock.step()
            dispatcher.scheduler.runCurrent()
            engine.stepFrame(clock.nowNanos, 1080f, 1920f)
        }

        assertEquals(x, engine.capsuleXProvider(), 1.5f)
        assertEquals(x, engine.spotlightXProvider(), 2.5f)
        assertEquals(0f, engine.recoilOffsetYProvider(), 0.5f)
        assertEquals(0f, engine.recoilTiltDegProvider(), 0.1f)
    }

    @Test
    fun `pasting 2500 words preserves formatting spans previews and undo redo`() {
        var doc = RichDocumentData(text = "Header\nTail marker")
        doc = RichTextController.toggleHeading(doc, TextRange(0, 6), HeadingLevel.H1)
        val (styledDoc, _) = RichTextController.toggleInlineStyle(
            doc = doc,
            selection = TextRange(7, 18),
            style = InlineStyleType.BOLD,
            activeTypingStyles = emptySet()
        )

        val largeBlock = buildString {
            repeat(500) { idx ->
                append("typecraft escapement word$idx ")
                if (idx % 25 == 24) append('\n')
            }
        }
        val combinedText = styledDoc.text.substring(0, 7) + largeBlock + styledDoc.text.substring(7)
        val pasted = RichTextController.applyTextEdit(
            currentDoc = styledDoc,
            previousSelection = TextRange(7),
            incomingValue = TextFieldValue(combinedText, TextRange(7 + largeBlock.length)),
            activeTypingStyles = emptySet()
        )

        val span = pasted.document.inlineSpans.first()
        assertEquals("Tail marker", pasted.document.text.substring(span.start, span.end))
        assertEquals(HeadingLevel.H1, RichTextController.headingAtOffset(pasted.document, 0))

        val serialized = RichTextSerializer.serialize(pasted.document)
        assertEquals(pasted.document, RichTextSerializer.deserialize(serialized))

        val preview = RichTextSerializer.toPlainTextPreview("Sub", pasted.document, maxLength = 240)
        assertTrue(preview.length <= 240)
        assertFalse(preview.isBlank())

        val undoRedo = UndoRedoManager()
        val beforeSnap = EditorHistorySnapshot(body = styledDoc, bodySelectionStart = 7, bodySelectionEnd = 7)
        val afterSnap = EditorHistorySnapshot(
            body = pasted.document,
            bodySelectionStart = pasted.selection.start,
            bodySelectionEnd = pasted.selection.end
        )
        undoRedo.recordChange(beforeSnap, afterSnap, forceCommit = true)

        val undone = undoRedo.undo(afterSnap)
        assertEquals(styledDoc, undone?.body)
        val redone = undoRedo.redo(undone!!)
        assertEquals(pasted.document, redone?.body)
    }
}
