package com.typewriter.notes.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.typewriter.notes.app.TypecraftApplication
import kotlinx.coroutines.launch

/**
 * Restores all notes flagged `isNotificationPinned = true` after device reboot.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val pendingResult = goAsync()
        val app = context.applicationContext as? TypecraftApplication
        if (app == null) {
            pendingResult.finish()
            return
        }

        app.applicationScope.launch {
            try {
                app.notesRepository.restoreAllPinnedNotifications(allowForegroundStart = false)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
