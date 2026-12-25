package com.typecraft.app.engine.editor

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.input.TextFieldValue

/**
 * Snapshot of the active text edit transition used to trigger authentic striker recoil
 * and carriage return impulses without estimating character widths.
 */
data class CaretEditTransition(
    val didTextChange: Boolean,
    val isDelete: Boolean,
    val isLineReturnOrWrap: Boolean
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
     * Classifies a [TextFieldValue] transition and line movement into physical typewriter events.
     */
    fun classifyTransition(
        previousValue: TextFieldValue,
        newValue: TextFieldValue,
        previousLineIndex: Int?,
        newLineIndex: Int
    ): CaretEditTransition {
        val prevText = previousValue.text
        val newText = newValue.text
        val didTextChange = prevText != newText
        val isDelete = didTextChange && newText.length < prevText.length
        val insertedNewline = didTextChange &&
            !isDelete &&
            newText.count { it == '\n' } > prevText.count { it == '\n' }
        val wrappedToNewLine = previousLineIndex != null && newLineIndex > previousLineIndex
        return CaretEditTransition(
            didTextChange = didTextChange,
            isDelete = isDelete,
            isLineReturnOrWrap = insertedNewline || wrappedToNewLine
        )
    }
}
