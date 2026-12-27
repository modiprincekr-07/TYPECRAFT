package com.typewriter.notes.app.update

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Listens for [DownloadManager.ACTION_DOWNLOAD_COMPLETE] for APK updates enqueued by
 * [UpdateChecker.downloadAndInstallUpdate] and launches the package installer via FileProvider.
 */
class ApkDownloadReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
        val completedId = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
        if (completedId <= 0L) return

        val prefs = context.applicationContext.getSharedPreferences(
            UpdateChecker.PREFS_UPDATE_DOWNLOADS,
            Context.MODE_PRIVATE
        )
        val expectedId = prefs.getLong(UpdateChecker.KEY_ACTIVE_DOWNLOAD_ID, -1L)
        if (completedId != expectedId) return

        prefs.edit().remove(UpdateChecker.KEY_ACTIVE_DOWNLOAD_ID).apply()

        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager ?: return
        val query = DownloadManager.Query().setFilterById(completedId)
        dm.query(query)?.use { cursor ->
            if (!cursor.moveToFirst()) return
            val statusIdx = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
            if (statusIdx < 0 || cursor.getInt(statusIdx) != DownloadManager.STATUS_SUCCESSFUL) {
                return
            }
            val uriIdx = cursor.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI)
            val localUri = if (uriIdx >= 0) cursor.getString(uriIdx) else null
            UpdateChecker.launchApkInstaller(
                context = context.applicationContext,
                localUriString = localUri,
                downloadId = completedId
            )
        }
    }
}
