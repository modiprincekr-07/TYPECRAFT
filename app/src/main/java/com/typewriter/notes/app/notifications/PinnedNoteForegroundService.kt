package com.typewriter.notes.app.notifications

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.typewriter.notes.app.TypecraftApplication
import kotlinx.coroutines.launch

/**
 * Lightweight foreground anchor hosting the grouped TYPECRAFT pinned-note summary notification
 * so active pinned notes remain compliant and persistent across Android background limits.
 */
class PinnedNoteForegroundService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val count = intent?.getIntExtra(EXTRA_PINNED_COUNT, 1)?.coerceAtLeast(1) ?: 1
        if (!PinnedNoteNotificationManager.hasNotificationPermission(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        PinnedNoteNotificationManager.ensureChannel(this)
        val summaryNotification = PinnedNoteNotificationManager.buildGroupSummaryNotification(
            context = this,
            pinnedCount = count
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                PinnedNoteNotificationManager.FOREGROUND_ANCHOR_ID,
                summaryNotification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(
                PinnedNoteNotificationManager.FOREGROUND_ANCHOR_ID,
                summaryNotification
            )
        }

        // If Android restarted START_STICKY service after Battery Saver/Doze/process death, re-sync from Room
        if (intent == null) {
            val app = application as? TypecraftApplication
            app?.applicationScope?.launch {
                runCatching {
                    app.notesRepository.restoreAllPinnedNotifications(allowForegroundStart = false)
                }
            }
        }
        return START_STICKY
    }

    companion object {
        private const val ACTION_START_OR_UPDATE = "com.typewriter.notes.app.fgs.START_OR_UPDATE"
        private const val ACTION_STOP = "com.typewriter.notes.app.fgs.STOP"
        private const val EXTRA_PINNED_COUNT = "extra_pinned_count"

        fun startOrUpdate(
            context: Context,
            pinnedCount: Int,
            allowForegroundStart: Boolean = true
        ) {
            if (!allowForegroundStart) return
            val intent = Intent(context, PinnedNoteForegroundService::class.java).apply {
                action = ACTION_START_OR_UPDATE
                putExtra(EXTRA_PINNED_COUNT, pinnedCount)
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (_: Throwable) {
                // Background start restrictions on newer APIs are handled gracefully:
                // individual NotificationCompat ongoing notifications remain posted.
            }
        }

        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, PinnedNoteForegroundService::class.java))
            } catch (_: Throwable) {
                // Safe no-op if service was not running
            }
        }
    }
}
