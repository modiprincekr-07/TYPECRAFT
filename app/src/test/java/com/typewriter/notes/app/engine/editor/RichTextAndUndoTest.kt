package com.typewriter.notes.app.engine.editor

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.typewriter.notes.app.data.local.NoteEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RichTextAndUndoTest {

    @Test
    fun `serializer roundtrips spans headings links and formats notification preview`() {
        val doc = RichDocumentData(
            text = "Scene \"One\"\n[ ] Buy ink\n[x] Oil carriage\nhttps://typecraft.app",
            inlineSpans = listOf(
                RichInlineSpan(6, 11, InlineStyleType.BOLD),
                RichInlineSpan(41, 62, InlineStyleType.LINK, url = "https://typecraft.app")
            ),
            headingSpans = listOf(
                RichHeadingSpan(0, 11, HeadingLevel.H1)
            )
        )

        val serialized = RichTextSerializer.serialize(doc)
        val restored = RichTextSerializer.deserialize(serialized)
        assertEquals(doc, restored)

        val entity = NoteEntity.fromRichContent(
            title = "Chapter 1",
            subtitle = "Morning draft",
            body = doc
        )
        assertEquals(doc, entity.toRichDocument())
        assertTrue(entity.notificationPreview.contains("Morning draft"))
        assertTrue(entity.notificationPreview.contains("☐ Buy ink"))
        assertTrue(entity.notificationPreview.contains("✓ Oil carriage"))
    }

    @Test
    fun `inline styles and headings toggle split and preserve spans across large paste`() {
        var doc = RichDocumentData(text = "Hello brave world\nNext line")

        // Bold "brave world" (6..17)
        val (boldDoc, _) = RichTextController.toggleInlineStyle(
            doc = doc,
            selection = TextRange(6, 17),
            style = InlineStyleType.BOLD,
            activeTypingStyles = emptySet()
        )
        doc = boldDoc
        assertEquals(listOf(RichInlineSpan(6, 17, InlineStyleType.BOLD)), doc.inlineSpans)

        // Toggle H1 on first line, verify second line stays BODY
        doc = RichTextController.toggleHeading(doc, TextRange(2), HeadingLevel.H1)
        assertEquals(HeadingLevel.H1, RichTextController.headingAtOffset(doc, 0))
        assertEquals(HeadingLevel.BODY, RichTextController.headingAtOffset(doc, 20))

        // Large paste before "brave" shifts bold span forward cleanly
        val pastedBlock = "Line A\nLine B\nLine C\n"
        val pastedText = doc.text.substring(0, 6) + pastedBlock + doc.text.substring(6)
        val editResult = RichTextController.applyTextEdit(
            currentDoc = doc,
            previousSelection = TextRange(6),
            incomingValue = TextFieldValue(pastedText, TextRange(6 + pastedBlock.length)),
            activeTypingStyles = emptySet()
        )
        val shiftedSpan = editResult.document.inlineSpans.first()
        assertEquals("brave world", editResult.document.text.substring(shiftedSpan.start, shiftedSpan.end))

        // Remove bold from middle ("ve wo") -> splits into two valid spans
        val (splitDoc, _) = RichTextController.toggleInlineStyle(
            doc = editResult.document,
            selection = TextRange(shiftedSpan.start + 3, shiftedSpan.start + 8),
            style = InlineStyleType.BOLD,
            activeTypingStyles = emptySet()
        )
        assertEquals(2, splitDoc.inlineSpans.size)
    }

    @Test
    fun `checklists and numbered lists continue on enter and toggle cleanly on tap`() {
        val initial = RichDocumentData(text = "Task one")
        val toggledList = RichTextController.toggleList(
            doc = initial,
            selection = TextRange(4),
            targetKind = LineListKind.CHECKLIST_UNCHECKED
        )
        assertEquals("[ ] Task one", toggledList.document.text)

        // Simulate Enter at end of "[ ] Task one"
        val afterNewline = toggledList.document.text + "\n"
        val continued = RichTextController.applyTextEdit(
            currentDoc = toggledList.document,
            previousSelection = TextRange(toggledList.document.text.length),
            incomingValue = TextFieldValue(afterNewline, TextRange(afterNewline.length)),
            activeTypingStyles = emptySet()
        )
        assertEquals("[ ] Task one\n[ ] ", continued.document.text)
        assertEquals(TextRange(continued.document.text.length), continued.selection)

        // Tap inside "[ ]" checkbox token at offset 1 toggles to "[x]"
        assertTrue(RichTextController.isOffsetOnChecklistCheckbox(continued.document.text, 1))
        assertFalse(RichTextController.isOffsetOnChecklistCheckbox(continued.document.text, 8))

        val checked = RichTextController.toggleChecklistAtOffset(
            doc = continued.document,
            offset = 1,
            currentSelection = continued.selection
        )
        assertNotNull(checked)
        assertTrue(checked!!.document.text.startsWith("[x] Task one"))

        // Pressing Enter on empty second item "[ ] " exits the list cleanly
        val exitAttempt = continued.document.text + "\n"
        val exited = RichTextController.applyTextEdit(
            currentDoc = continued.document,
            previousSelection = TextRange(continued.document.text.length),
            incomingValue = TextFieldValue(exitAttempt, TextRange(exitAttempt.length)),
            activeTypingStyles = emptySet()
        )
        assertEquals("[ ] Task one\n", exited.document.text)
    }

    @Test
    fun `undo redo manager debounces rapid typing and bounds history`() {
        var fakeTimeMs = 1000L
        val manager = UndoRedoManager(
            maxHistorySize = 4,
            debounceWindowMs = 650L,
            timeProviderMs = { fakeTimeMs }
        )

        var current = EditorHistorySnapshot(body = RichDocumentData(text = ""))
        val s1 = current.copy(body = RichDocumentData(text = "a"), bodySelectionStart = 1, bodySelectionEnd = 1)
        manager.recordChange(current, s1)
        current = s1

        // Rapid second char within 650ms coalesces into same undo burst
        fakeTimeMs += 120L
        val s2 = current.copy(body = RichDocumentData(text = "ab"), bodySelectionStart = 2, bodySelectionEnd = 2)
        manager.recordChange(current, s2)
        current = s2
        assertEquals(1, manager.undoCount)

        // Pause > 650ms creates new undo checkpoint
        fakeTimeMs += 800L
        val s3 = current.copy(body = RichDocumentData(text = "abc"), bodySelectionStart = 3, bodySelectionEnd = 3)
        manager.recordChange(current, s3)
        current = s3
        assertEquals(2, manager.undoCount)

        val undone = manager.undo(current)
        assertNotNull(undone)
        assertEquals("ab", undone!!.body.text)
        assertTrue(manager.canRedo)

        val redone = manager.redo(undone)
        assertNotNull(redone)
        assertEquals("abc", redone!!.body.text)
        assertFalse(manager.canRedo)

        // Bounded capacity check
        repeat(10) { i ->
            fakeTimeMs += 1000L
            val next = current.copy(body = RichDocumentData(text = "step-$i"))
            manager.recordChange(current, next, forceCommit = true)
            current = next
        }
        assertEquals(4, manager.undoCount)
        assertNull(manager.redo(current))
    }

    @Test
    fun `link detection and explicit link attachment resolve urls cleanly`() {
        val doc = RichDocumentData(text = "Visit typecraft note or www.example.org")
        val linked = RichTextController.applyLink(
            doc = doc,
            selection = TextRange(6, 15),
            rawUrl = "typecraft.app"
        )
        assertEquals("https://typecraft.app", RichTextController.linkAtOffset(linked.document, 9))
        assertEquals("https://www.example.org", RichTextController.linkAtOffset(linked.document, 28))
        assertNull(RichTextController.linkAtOffset(linked.document, 1))
    }
}
