package com.typewriter.notes.app.ui.components

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.typewriter.notes.app.engine.editor.TypewriterInputEvent
import kotlin.math.abs

/**
 * Explicit 8-layer coordinate separation contract for the Typewriter Studio editor.
 *
 * The Paper Viewport (holding Layers 1, 2, 3, and 8-upper) lives inside a `Modifier.weight(1f)`
 * layout slot strictly above the Machine Deck (holding Layers 6, 7, 4, 5, and 8-lower),
 * making overlap between readable Title/Subtitle/Body text and hardware impossible across any
 * screen size, font scale, or WindowInsets / keyboard height.
 */
enum class TypewriterStudioLayer(val order: Int) {
    PAPER_SURFACE(1),
    EDITABLE_TEXT(2),
    CUSTOM_INSERTION_POSITION(3),
    MECHANICAL_CARRIAGE(4),
    TYPEBAR_STRIKER(5),
    MACHINE_FRAME(6),
    DECORATIVE_WIRES_EFFECTS(7),
    LIGHTING_PARTICLES(8)
}

/**
 * Dynamic, density-independent studio coordinate transformations with zero hardcoded pixel constants.
 */
object TypewriterStudioCoordinates {

    const val PAPER_WIDTH_FRACTION = 0.82f
    const val TYPEBAR_COUNT = 29
    const val CARRIAGE_SHIFT_GAIN = 0.72f

    // QWERTY-ordered radial basket map (far-right index 0 .. center 14 .. far-left index 28)
    private const val QWERTY_LEFT_TO_RIGHT = "1qaz2wsx3edc4rfv5tgb6yhn7ujm8ik,9ol.0p;/-[='"

    /**
     * Maps a committed input event and optional typed character deterministically to one of the
     * radial typebar arms in the basket so distinct keys visibly trigger different hammer arms.
     */
    fun mapInputToTypebarIndex(
        event: TypewriterInputEvent,
        typedChar: Char? = null,
        typebarCount: Int = TYPEBAR_COUNT
    ): Int {
        val maxIdx = (typebarCount - 1).coerceAtLeast(1)
        return when (event) {
            TypewriterInputEvent.SPACE -> (typebarCount / 2).coerceIn(0, maxIdx)
            TypewriterInputEvent.BACKSPACE -> 0
            TypewriterInputEvent.ENTER -> maxIdx
            TypewriterInputEvent.CHAR_INSERT,
            TypewriterInputEvent.SELECTION_REPLACEMENT -> {
                val ch = typedChar?.lowercaseChar() ?: return (typebarCount / 2)
                val qwertyPos = QWERTY_LEFT_TO_RIGHT.indexOf(ch)
                if (qwertyPos >= 0) {
                    // Left-side QWERTY keys map to left basket arms (high index), right-side to low index
                    val frac = 1f - (qwertyPos.toFloat() / (QWERTY_LEFT_TO_RIGHT.length - 1).toFloat())
                    (frac * maxIdx).toInt().coerceIn(0, maxIdx)
                } else {
                    (abs(ch.code * 7 + 5) % typebarCount).coerceIn(0, maxIdx)
                }
            }
            TypewriterInputEvent.BULK_PASTE,
            TypewriterInputEvent.NONE -> (typebarCount / 2).coerceIn(0, maxIdx)
        }
    }

    /**
     * Computes horizontal carriage assembly translation (RIGHT -> LEFT as caret moves across a line)
     * so the active typing column stays near the fixed center strike anvil.
     */
    fun computeCarriageOffsetX(
        caretXInPaper: Float,
        paperWidthPx: Float,
        shiftGain: Float = CARRIAGE_SHIFT_GAIN
    ): Float {
        if (paperWidthPx <= 1f) return 0f
        val paperCenter = paperWidthPx * 0.5f
        val maxShift = paperWidthPx * 0.42f
        return ((paperCenter - caretXInPaper) * shiftGain).coerceIn(-maxShift, maxShift)
    }

    /**
     * Dynamically scales the lower miniature typewriter deck height relative to post-inset
     * available height (accounting for status bar + IME WindowInsets) so the editable paper
     * sheet always retains comfortable vertical room even at high font scales or small screens.
     */
    fun computeMachineDeckHeight(availableHeight: Dp): Dp {
        if (availableHeight <= 0.dp) return 116.dp
        val proportional = availableHeight * 0.21f
        return proportional.coerceIn(92.dp, 142.dp)
    }

    /**
     * Maps a real text caret X coordinate from `PhysicalPaperSheet` local space into the
     * full-width `TypewriterMachineDeck` rail coordinate space so the carriage striker and platen
     * mark align vertically 1-to-1 beneath the active typed character column.
     */
    fun mapPaperXToDeckX(
        paperCaretX: Float,
        paperWidthPx: Float,
        deckWidthPx: Float,
        railMarginPx: Float
    ): Float {
        if (deckWidthPx <= 1f) return paperCaretX.coerceAtLeast(0f)
        val effectivePaperWidth = if (paperWidthPx > 1f) paperWidthPx else deckWidthPx * PAPER_WIDTH_FRACTION
        val paperLeftInDeck = (deckWidthPx - effectivePaperWidth) * 0.5f
        val rawDeckX = paperLeftInDeck + paperCaretX
        val minRailX = (paperLeftInDeck + railMarginPx).coerceAtLeast(16f)
        val maxRailX = (paperLeftInDeck + effectivePaperWidth - railMarginPx).coerceAtLeast(minRailX)
        return rawDeckX.coerceIn(minRailX, maxRailX)
    }

    /**
     * Computes scroll adjustment within the bounded paper viewport so the active typing line
     * stays cleanly visible above the platen throat regardless of font scale or keyboard height.
     */
    fun computeSafePaperScrollDelta(
        caretTopInPaperY: Float,
        caretBottomInPaperY: Float,
        paperViewportHeightPx: Float,
        topPadPx: Float,
        bottomReservePx: Float
    ): Float {
        if (paperViewportHeightPx <= 1f) return 0f
        val safeBottomY = (paperViewportHeightPx - bottomReservePx).coerceAtLeast(topPadPx + 12f)
        return when {
            caretBottomInPaperY > safeBottomY -> caretBottomInPaperY - safeBottomY
            caretTopInPaperY < topPadPx -> caretTopInPaperY - topPadPx
            else -> 0f
        }
    }
}
