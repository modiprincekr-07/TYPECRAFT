package com.typecraft.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.typecraft.app.TypecraftApplication
import kotlinx.coroutines.launch

/**
 * Intent action contracts and BroadcastReceiver handling notification shade actions (`Unpin`).
 */
object NotificationActions {
    const val ACTION_OPEN_NOTE = "com.typecraft.app.action.OPEN_PINNED_NOTE"
    const val ACTION_EDIT_NOTE = "com.typecraft.app.action.EDIT_PINNED_NOTE"
    const val ACTION_UNPIN_NOTE = "com.typecraft.app.action.UNPIN_PINNED_NOTE"
    const val ACTION_TOGGLE_CHECKLIST = "com.typecraft.app.action.TOGGLE_CHECKLIST_NOTE"

    const val EXTRA_NOTE_ID = "extra_note_id"
    const val EXTRA_FOCUS_EDITOR = "extra_focus_editor"

    fun parseDeepLink(intent: Intent?): PinnedNoteDeepLink? {
        if (intent == null) return null
        return parseDeepLinkValues(
            action = intent.action,
            noteId = intent.getLongExtra(EXTRA_NOTE_ID, -1L),
            focusExtra = intent.getBooleanExtra(EXTRA_FOCUS_EDITOR, false)
        )
    }

    internal fun parseDeepLinkValues(
        action: String?,
        noteId: Long,
        focusExtra: Boolean
    ): PinnedNoteDeepLink? {
        if (action != ACTION_OPEN_NOTE && action != ACTION_EDIT_NOTE) return null
        if (noteId <= 0L) return null
        return PinnedNoteDeepLink(
            noteId = noteId,
            focusEditor = action == ACTION_EDIT_NOTE || focusExtra
        )
    }
}

data class PinnedNoteDeepLink(
    val noteId: Long,
    val focusEditor: Boolean
)

class NotificationActionsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != NotificationActions.ACTION_UNPIN_NOTE &&
            action != NotificationActions.ACTION_TOGGLE_CHECKLIST
        ) {
            return
        }
        val noteId = intent.getLongExtra(NotificationActions.EXTRA_NOTE_ID, -1L)
        if (noteId <= 0L) return

        val pendingResult = goAsync()
        val app = context.applicationContext as? TypecraftApplication
        if (app == null) {
            pendingResult.finish()
            return
        }

        app.applicationScope.launch {
            try {
                when (action) {
                    NotificationActions.ACTION_UNPIN_NOTE -> app.notesRepository.unpinNotification(noteId)
                    NotificationActions.ACTION_TOGGLE_CHECKLIST ->
                        app.notesRepository.toggleChecklistFromNotification(noteId)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
