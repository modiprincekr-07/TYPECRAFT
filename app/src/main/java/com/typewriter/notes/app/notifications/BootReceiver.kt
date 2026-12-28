package com.typewriter.notes.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import androidx.core.os.UserManagerCompat
import com.typewriter.notes.app.TypecraftApplication
import com.typewriter.notes.app.studio.productivity.OccasionReminderManager
import kotlinx.coroutines.launch

/**
 * Restores all notes flagged `isNotificationPinned = true` after device reboot, locked boot,
 * app update, user unlock, or Battery Saver mode transitions, and ensures the 15-min watchdog runs.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in HANDLED_ACTIONS) return

        // Avoid touching credential-encrypted Room storage before first unlock on Direct Boot
        if (!UserManagerCompat.isUserUnlocked(context)) return

        PinnedNoteWatchdogWorker.schedule(context)

        val pendingResult = goAsync()
        val app = context.applicationContext as? TypecraftApplication
        if (app == null) {
            pendingResult.finish()
            return
        }

        app.applicationScope.launch {
            try {
                runCatching {
                    app.notesRepository.restoreAllPinnedNotifications(allowForegroundStart = false)
                }
                runCatching {
                    OccasionReminderManager.syncScheduleFromStore(context.applicationContext)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private val HANDLED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_USER_UNLOCKED,
            PowerManager.ACTION_POWER_SAVE_MODE_CHANGED
        )
    }
}
