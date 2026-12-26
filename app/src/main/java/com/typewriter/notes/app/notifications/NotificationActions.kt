package com.typewriter.notes.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.typewriter.notes.app.TypecraftApplication
import kotlinx.coroutines.launch

/**
 * Intent action contracts and BroadcastReceiver handling non-launching notification shade
 * interactions (such as toggling individual vertical checklist items directly in Room).
 * Unpinning is intentionally restricted to inside the app (`Pinned Vault` or Editor `PIN·TRAY`).
 */
object NotificationActions {
    const val ACTION_OPEN_NOTE = "com.typewriter.notes.app.action.OPEN_PINNED_NOTE"
    const val ACTION_EDIT_NOTE = "com.typewriter.notes.app.action.EDIT_PINNED_NOTE"
    const val ACTION_TOGGLE_CHECKLIST = "com.typewriter.notes.app.action.TOGGLE_CHECKLIST_NOTE"
    const val ACTION_NOTIFICATION_DISMISSED = "com.typewriter.notes.app.action.NOTIFICATION_DISMISSED"

    const val EXTRA_NOTE_ID = "extra_note_id"
    const val EXTRA_FOCUS_EDITOR = "extra_focus_editor"
    const val EXTRA_CHECKLIST_INDEX = "extra_checklist_index"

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
        if (intent.action != NotificationActions.ACTION_TOGGLE_CHECKLIST) return

        val noteId = intent.getLongExtra(NotificationActions.EXTRA_NOTE_ID, -1L)
        if (noteId <= 0L) return
        val checklistIndex = intent.getIntExtra(NotificationActions.EXTRA_CHECKLIST_INDEX, -1)

        val pendingResult = goAsync()
        val app = context.applicationContext as? TypecraftApplication
        if (app == null) {
            pendingResult.finish()
            return
        }

        app.applicationScope.launch {
            try {
                app.notesRepository.toggleChecklistItemFromNotification(
                    noteId = noteId,
                    checklistIndex = checklistIndex
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}
