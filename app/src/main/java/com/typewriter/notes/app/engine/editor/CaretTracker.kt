package com.typewriter.notes.app.engine.editor

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.input.TextFieldValue

/**
 * Semantic typewriter input event derived from committed [TextFieldValue] changes.
 */
enum class TypewriterInputEvent {
    NONE,
    CHAR_INSERT,
    SPACE,
    BACKSPACE,
    ENTER,
    BULK_PASTE,
    SELECTION_REPLACEMENT
}

/**
 * Snapshot of the active text edit transition used to trigger authentic striker recoil
 * and carriage return impulses without estimating character widths.
 */
data class CaretEditTransition(
    val didTextChange: Boolean,
    val isDelete: Boolean,
    val isLineReturnOrWrap: Boolean,
    val inputEvent: TypewriterInputEvent = TypewriterInputEvent.NONE
)

/**
 * Computes exact pixel caret geometry from Compose [TextLayoutResult] as the single source of truth.
 */
object CaretTracker {

    /**
     * Resolves the real pixel [Rect] of the cursor inside the field's local coordinate space
     * using [TextLayoutResult.getCursorRect].
     */
    fun resolveCursorRect(
        layoutResult: TextLayoutResult,
        cursorOffset: Int
    ): Rect {
        val textLength = layoutResult.layoutInput.text.length
        val safeOffset = cursorOffset.coerceIn(0, textLength)
        return layoutResult.getCursorRect(safeOffset)
    }

    /**
     * Resolves the line index for [cursorOffset] safely within layout bounds.
     */
    fun resolveLineIndex(
        layoutResult: TextLayoutResult,
        cursorOffset: Int
    ): Int {
        val textLength = layoutResult.layoutInput.text.length
        val safeOffset = cursorOffset.coerceIn(0, textLength)
        return layoutResult.getLineForOffset(safeOffset)
    }

    /**
     * Differentiates committed characters, spacebar, backspace, enter, selection replacements,
     * and bulk pastes while suppressing duplicate IME composition updates.
     */
    fun classifyInputEvent(
        previous: TextFieldValue,
        incoming: TextFieldValue
    ): TypewriterInputEvent {
        val oldText = previous.text
        val newText = incoming.text
        if (oldText == newText) return TypewriterInputEvent.NONE

        var prefix = 0
        val minLen = minOf(oldText.length, newText.length)
        while (prefix < minLen && oldText[prefix] == newText[prefix]) {
            prefix++
        }

        var suffix = 0
        val remaining = minLen - prefix
        while (suffix < remaining &&
            oldText[oldText.length - 1 - suffix] == newText[newText.length - 1 - suffix]
        ) {
            suffix++
        }

        val deletedCount = (oldText.length - prefix - suffix).coerceAtLeast(0)
        val insertedEnd = (newText.length - suffix).coerceAtLeast(prefix)
        val insertedSlice = newText.substring(prefix, insertedEnd)
        val insertedCount = insertedSlice.length

        if (insertedCount > 2) {
            return TypewriterInputEvent.BULK_PASTE
        }
        if (insertedCount == 0 && deletedCount > 2 && previous.selection.collapsed) {
            return TypewriterInputEvent.BULK_PASTE
        }
        if (!previous.selection.collapsed && insertedCount in 1..2) {
            return TypewriterInputEvent.SELECTION_REPLACEMENT
        }
        if (insertedCount == 0 && deletedCount > 0) {
            return TypewriterInputEvent.BACKSPACE
        }
        if (insertedCount in 1..2) {
            return when (insertedSlice.lastOrNull()) {
                '\n' -> TypewriterInputEvent.ENTER
                ' ' -> TypewriterInputEvent.SPACE
                else -> TypewriterInputEvent.CHAR_INSERT
            }
        }
        return TypewriterInputEvent.CHAR_INSERT
    }

    /**
     * Extracts the committed character for single-keystroke events so individual radial typebars
     * map deterministically to the typed character, returning null for bulk pastes or unchanged text.
     */
    fun extractCommittedChar(
        previous: TextFieldValue,
        incoming: TextFieldValue
    ): Char? {
        val oldText = previous.text
        val newText = incoming.text
        if (oldText == newText) return null

        var prefix = 0
        val minLen = minOf(oldText.length, newText.length)
        while (prefix < minLen && oldText[prefix] == newText[prefix]) {
            prefix++
        }

        var suffix = 0
        val remaining = minLen - prefix
        while (suffix < remaining &&
            oldText[oldText.length - 1 - suffix] == newText[newText.length - 1 - suffix]
        ) {
            suffix++
        }

        val insertedEnd = (newText.length - suffix).coerceAtLeast(prefix)
        val insertedSlice = newText.substring(prefix, insertedEnd)
        if (insertedSlice.length !in 1..2) return null
        return insertedSlice.lastOrNull()
    }

    /**
     * Classifies a [TextFieldValue] transition and line movement into physical typewriter events.
     */
    fun classifyTransition(
        previousValue: TextFieldValue,
        newValue: TextFieldValue,
        previousLineIndex: Int?,
        newLineIndex: Int
    ): CaretEditTransition {
        val event = classifyInputEvent(previousValue, newValue)
        val didTextChange = event != TypewriterInputEvent.NONE
        val isDelete = event == TypewriterInputEvent.BACKSPACE
        val insertedNewline = event == TypewriterInputEvent.ENTER ||
            (didTextChange && newValue.text.count { it == '\n' } > previousValue.text.count { it == '\n' })
        val wrappedToNewLine = previousLineIndex != null && newLineIndex > previousLineIndex
        return CaretEditTransition(
            didTextChange = didTextChange,
            isDelete = isDelete,
            isLineReturnOrWrap = insertedNewline || wrappedToNewLine,
            inputEvent = event
        )
    }
}
