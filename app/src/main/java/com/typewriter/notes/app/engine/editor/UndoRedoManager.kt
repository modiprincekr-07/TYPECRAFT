package com.typewriter.notes.app.engine.editor

import androidx.compose.runtime.Immutable

@Immutable
data class EditorHistorySnapshot(
    val title: String = "",
    val titleSelectionStart: Int = 0,
    val titleSelectionEnd: Int = 0,
    val subtitle: String = "",
    val subtitleSelectionStart: Int = 0,
    val subtitleSelectionEnd: Int = 0,
    val body: RichDocumentData = RichDocumentData(),
    val bodySelectionStart: Int = 0,
    val bodySelectionEnd: Int = 0,
    val activeFieldKey: String = "BODY"
) {
    fun hasSameContentAs(other: EditorHistorySnapshot): Boolean =
        title == other.title &&
            subtitle == other.subtitle &&
            body == other.body
}

private enum class BurstEditKind {
    INSERT,
    DELETE,
    STRUCTURAL
}

/**
 * Memory-bounded, snapshot-debounced Undo/Redo stack across Title, Subtitle, and Body.
 * Rapid typing bursts coalesce cleanly while structural edits (newlines, pastes, formatting,
 * checklist toggles, or pauses) commit dedicated restore checkpoints immediately.
 */
class UndoRedoManager(
    private val maxHistorySize: Int = DEFAULT_MAX_HISTORY,
    private val debounceWindowMs: Long = DEFAULT_DEBOUNCE_MS,
    private val timeProviderMs: () -> Long = { System.currentTimeMillis() }
) {
    companion object {
        const val DEFAULT_MAX_HISTORY = 64
        const val DEFAULT_DEBOUNCE_MS = 650L
    }

    private val undoStack = ArrayDeque<EditorHistorySnapshot>(maxHistorySize)
    private val redoStack = ArrayDeque<EditorHistorySnapshot>(maxHistorySize)

    private var lastPushTimeMs: Long = 0L
    private var lastBurstKind: BurstEditKind? = null
    private var lastBurstFieldKey: String? = null

    val canUndo: Boolean
        get() = undoStack.isNotEmpty()

    val canRedo: Boolean
        get() = redoStack.isNotEmpty()

    val undoCount: Int
        get() = undoStack.size

    val redoCount: Int
        get() = redoStack.size

    fun recordChange(
        previous: EditorHistorySnapshot,
        next: EditorHistorySnapshot,
        forceCommit: Boolean = false
    ) {
        if (previous.hasSameContentAs(next)) return

        val now = timeProviderMs()
        val burstKind = classifyBurst(previous, next, forceCommit)
        val withinWindow = (now - lastPushTimeMs) <= debounceWindowMs
        val sameBurst = !forceCommit &&
            undoStack.isNotEmpty() &&
            withinWindow &&
            burstKind != BurstEditKind.STRUCTURAL &&
            burstKind == lastBurstKind &&
            next.activeFieldKey == lastBurstFieldKey

        redoStack.clear()

        if (!sameBurst) {
            if (undoStack.size >= maxHistorySize) {
                undoStack.removeFirst()
            }
            undoStack.addLast(previous)
            lastPushTimeMs = now
            lastBurstKind = burstKind
            lastBurstFieldKey = next.activeFieldKey
        } else {
            lastPushTimeMs = now
        }
    }

    fun undo(current: EditorHistorySnapshot): EditorHistorySnapshot? {
        if (undoStack.isEmpty()) return null
        val target = undoStack.removeLast()
        if (redoStack.size >= maxHistorySize) {
            redoStack.removeFirst()
        }
        redoStack.addLast(current)
        resetBurstState()
        return target
    }

    fun redo(current: EditorHistorySnapshot): EditorHistorySnapshot? {
        if (redoStack.isEmpty()) return null
        val target = redoStack.removeLast()
        if (undoStack.size >= maxHistorySize) {
            undoStack.removeFirst()
        }
        undoStack.addLast(current)
        resetBurstState()
        return target
    }

    fun clear() {
        undoStack.clear()
        redoStack.clear()
        resetBurstState()
    }

    private fun resetBurstState() {
        lastPushTimeMs = 0L
        lastBurstKind = null
        lastBurstFieldKey = null
    }

    private fun classifyBurst(
        previous: EditorHistorySnapshot,
        next: EditorHistorySnapshot,
        forceCommit: Boolean
    ): BurstEditKind {
        if (forceCommit) return BurstEditKind.STRUCTURAL
        if (previous.activeFieldKey != next.activeFieldKey) return BurstEditKind.STRUCTURAL
        if (previous.body.inlineSpans != next.body.inlineSpans ||
            previous.body.headingSpans != next.body.headingSpans
        ) {
            return BurstEditKind.STRUCTURAL
        }

        val prevText = textForActiveField(previous, next.activeFieldKey)
        val nextText = textForActiveField(next, next.activeFieldKey)
        val lenDelta = nextText.length - prevText.length
        return when {
            lenDelta in 1..2 && !nextText.endsWith("\n") &&
                nextText.count { it == '\n' } == prevText.count { it == '\n' } -> BurstEditKind.INSERT
            lenDelta in -2..-1 -> BurstEditKind.DELETE
            else -> BurstEditKind.STRUCTURAL
        }
    }

    private fun textForActiveField(snapshot: EditorHistorySnapshot, fieldKey: String): String =
        when (fieldKey) {
            "TITLE" -> snapshot.title
            "SUBTITLE" -> snapshot.subtitle
            else -> snapshot.body.text
        }
}
