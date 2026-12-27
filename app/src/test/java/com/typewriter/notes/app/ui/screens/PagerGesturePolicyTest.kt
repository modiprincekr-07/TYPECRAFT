package com.typewriter.notes.app.ui.screens

import com.typewriter.notes.app.ui.components.TypecraftPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PagerGesturePolicyTest {

    @Test
    fun `home editor launches centered at page 1 between vault and archive`() {
        assertEquals(0, TypecraftPage.PINNED.index)
        assertEquals(1, TypecraftPage.TYPE.index)
        assertEquals(2, TypecraftPage.ARCHIVE.index)
        assertEquals(3, TypecraftPage.SETTINGS.index)
        assertEquals(listOf(TypecraftPage.PINNED, TypecraftPage.TYPE, TypecraftPage.ARCHIVE), TypecraftPage.primaryPages)
    }

    @Test
    fun `pager swipe is locked during slider drag text selection or vertical scroll`() {
        assertTrue(
            shouldEnablePagerSwipe(
                isSliderDragging = false,
                isSelectionActive = false,
                isEditorVerticalScrolling = false
            )
        )
        assertFalse(
            shouldEnablePagerSwipe(
                isSliderDragging = true,
                isSelectionActive = false,
                isEditorVerticalScrolling = false
            )
        )
        assertFalse(
            shouldEnablePagerSwipe(
                isSliderDragging = false,
                isSelectionActive = true,
                isEditorVerticalScrolling = false
            )
        )
        assertFalse(
            shouldEnablePagerSwipe(
                isSliderDragging = false,
                isSelectionActive = false,
                isEditorVerticalScrolling = true
            )
        )
        assertFalse(
            shouldEnablePagerSwipe(
                isSliderDragging = false,
                isSelectionActive = false,
                isEditorVerticalScrolling = false,
                isImeVisible = true
            )
        )
        assertFalse(
            shouldEnablePagerSwipe(
                isSliderDragging = false,
                isSelectionActive = false,
                isEditorVerticalScrolling = false,
                isDeckTouchActive = true
            )
        )
    }
}
