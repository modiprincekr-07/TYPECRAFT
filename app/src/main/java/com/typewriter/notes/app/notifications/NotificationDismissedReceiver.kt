package com.typewriter.notes.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.typewriter.notes.app.TypecraftApplication
import kotlinx.coroutines.launch

/**
 * Re-posts pinned notifications immediately if the user dismisses/swipes them away on Android 14+,
 * keeping notifications strictly persistent for as long as `isNotificationPinned = true` in Room.
 */
class NotificationDismissedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != NotificationActions.ACTION_NOTIFICATION_DISMISSED) return

        val noteId = intent.getLongExtra(NotificationActions.EXTRA_NOTE_ID, -1L)
        val pendingResult = goAsync()
        val app = context.applicationContext as? TypecraftApplication
        if (app == null) {
            pendingResult.finish()
            return
        }

        app.applicationScope.launch {
            try {
                if (noteId > 0L && noteId != PinnedNoteNotificationManager.FOREGROUND_ANCHOR_ID.toLong()) {
                    val note = app.notesRepository.getNoteWithRelations(noteId)?.note
                    if (note != null && note.isNotificationPinned && !note.isTrashed) {
                        PinnedNoteNotificationManager.showOrUpdatePinnedNote(context, note)
                    }
                }
                app.notesRepository.restoreAllPinnedNotifications(allowForegroundStart = false)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
