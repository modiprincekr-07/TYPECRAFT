package com.typewriter.notes.app.notifications

import android.content.Context
import androidx.core.os.UserManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.typewriter.notes.app.TypecraftApplication
import java.util.concurrent.TimeUnit

/**
 * Lightweight 15-minute periodic WorkManager watchdog that verifies Room for
 * `isNotificationPinned = true` notes and automatically re-posts any missing notifications
 * after Battery Saver, Doze, or OEM background kills.
 */
class PinnedNoteWatchdogWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (!UserManagerCompat.isUserUnlocked(applicationContext)) {
            return Result.success()
        }
        val app = applicationContext as? TypecraftApplication ?: return Result.success()
        runCatching {
            app.notesRepository.restoreAllPinnedNotifications(allowForegroundStart = false)
        }
        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "typecraft_pinned_note_watchdog"

        fun schedule(context: Context) {
            runCatching {
                val request = PeriodicWorkRequestBuilder<PinnedNoteWatchdogWorker>(
                    15L,
                    TimeUnit.MINUTES
                ).build()
                WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                    UNIQUE_WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request
                )
            }
        }
    }
}
