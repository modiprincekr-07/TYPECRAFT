package com.typewriter.notes.app.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PinnedNotificationManagerTest {

    @Test
    fun `notification IDs are distinct per note and avoid zero or anchor collision`() {
        val id1 = PinnedNoteNotificationManager.notificationIdFor(1L)
        val id2 = PinnedNoteNotificationManager.notificationIdFor(2L)
        val idZero = PinnedNoteNotificationManager.notificationIdFor(0L)
        val idAnchor = PinnedNoteNotificationManager.notificationIdFor(
            PinnedNoteNotificationManager.FOREGROUND_ANCHOR_ID.toLong()
        )

        assertNotEquals(id1, id2)
        assertNotEquals(0, idZero)
        assertNotEquals(PinnedNoteNotificationManager.FOREGROUND_ANCHOR_ID, idAnchor)
    }

    @Test
    fun `request codes isolate pending intents across notes and actions`() {
        val codes = setOf(
            PinnedNoteNotificationManager.requestCodeFor(1L, 1),
            PinnedNoteNotificationManager.requestCodeFor(1L, 2),
            PinnedNoteNotificationManager.requestCodeFor(1L, 3),
            PinnedNoteNotificationManager.requestCodeFor(1L, 4),
            PinnedNoteNotificationManager.requestCodeFor(2L, 1),
            PinnedNoteNotificationManager.requestCodeFor(2L, 2)
        )
        assertEquals(6, codes.size)
    }

    @Test
    fun `deep link parser resolves open vs edit actions and rejects invalid payloads`() {
        val openLink = NotificationActions.parseDeepLinkValues(
            action = NotificationActions.ACTION_OPEN_NOTE,
            noteId = 42L,
            focusExtra = false
        )
        assertNotNull(openLink)
        assertEquals(42L, openLink!!.noteId)
        assertFalse(openLink.focusEditor)

        val editLink = NotificationActions.parseDeepLinkValues(
            action = NotificationActions.ACTION_EDIT_NOTE,
            noteId = 42L,
            focusExtra = false
        )
        assertNotNull(editLink)
        assertEquals(42L, editLink!!.noteId)
        assertTrue(editLink.focusEditor)

        assertNull(
            NotificationActions.parseDeepLinkValues(
                action = NotificationActions.ACTION_TOGGLE_CHECKLIST,
                noteId = 42L,
                focusExtra = false
            )
        )
        assertNull(
            NotificationActions.parseDeepLinkValues(
                action = NotificationActions.ACTION_NOTIFICATION_DISMISSED,
                noteId = 42L,
                focusExtra = false
            )
        )
        assertNull(
            NotificationActions.parseDeepLinkValues(
                action = NotificationActions.ACTION_OPEN_NOTE,
                noteId = 0L,
                focusExtra = false
            )
        )
    }
}
