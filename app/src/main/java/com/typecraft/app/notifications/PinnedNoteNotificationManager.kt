package com.typecraft.app.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StrikethroughSpan
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.typecraft.app.MainActivity
import com.typecraft.app.R
import com.typecraft.app.data.local.NoteEntity
import com.typecraft.app.engine.editor.RichTextController

/**
 * Manages ongoing Android status-tray notifications for pinned notes, including unique IDs,
 * Open/Unpin/Edit actions, live edit sync, andForeground Service group anchor lifecycle.
 */
object PinnedNoteNotificationManager {

    const val CHANNEL_ID = "typecraft_pinned_notes"
    const val CHANNEL_NAME = "Pinned Notes"
    const val GROUP_KEY = "com.typecraft.app.PINNED_NOTES_GROUP"
    const val FOREGROUND_ANCHOR_ID = 0x7F00_0001

    private const val SALT_CONTENT = 1
    private const val SALT_OPEN = 2
    private const val SALT_UNPIN = 3
    private const val SALT_EDIT = 4
    private const val SALT_CHECKLIST = 5

    fun notificationIdFor(noteId: Long): Int {
        val raw = noteId.hashCode()
        return if (raw == 0 || raw == FOREGROUND_ANCHOR_ID) raw + 17 else raw
    }

    fun requestCodeFor(noteId: Long, actionSalt: Int): Int =
        noteId.hashCode() * 31 + actionSalt

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Persistent status-tray dispatches for pinned TYPECRAFT notes."
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
        }
        manager.createNotificationChannel(channel)
    }

    fun showOrUpdatePinnedNote(context: Context, note: NoteEntity) {
        if (note.isTrashed || !note.isNotificationPinned) {
            cancelPinnedNote(context, note.id)
            return
        }
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)

        val notification = buildPinnedNoteNotification(context, note)
        NotificationManagerCompat.from(context).notify(notificationIdFor(note.id), notification)
    }

    fun cancelPinnedNote(context: Context, noteId: Long) {
        NotificationManagerCompat.from(context).cancel(notificationIdFor(noteId))
    }

    fun syncPinnedNotesAndAnchor(
        context: Context,
        pinnedNotes: List<NoteEntity>,
        allowForegroundStart: Boolean = true
    ) {
        val activePinned = pinnedNotes.filter { !it.isTrashed && it.isNotificationPinned }
        if (activePinned.isEmpty() || !hasNotificationPermission(context)) {
            PinnedNoteForegroundService.stop(context)
            return
        }
        ensureChannel(context)
        for (note in activePinned) {
            showOrUpdatePinnedNote(context, note)
        }
        PinnedNoteForegroundService.startOrUpdate(
            context = context,
            pinnedCount = activePinned.size,
            allowForegroundStart = allowForegroundStart
        )
    }

    fun buildPinnedNoteNotification(context: Context, note: NoteEntity): Notification {
        val title = note.title.ifBlank { "Untitled Note" }
        val rawPreview = note.notificationPreview
            .ifBlank { note.contentPlain }
            .ifBlank { "Tap Open to continue writing." }
        val styledPreview = buildStyledNotificationPreview(rawPreview)

        val contentIntent = buildActivityPendingIntent(
            context = context,
            noteId = note.id,
            action = NotificationActions.ACTION_OPEN_NOTE,
            focusEditor = false,
            requestCode = requestCodeFor(note.id, SALT_CONTENT)
        )
        val openIntent = buildActivityPendingIntent(
            context = context,
            noteId = note.id,
            action = NotificationActions.ACTION_OPEN_NOTE,
            focusEditor = false,
            requestCode = requestCodeFor(note.id, SALT_OPEN)
        )
        val editIntent = buildActivityPendingIntent(
            context = context,
            noteId = note.id,
            action = NotificationActions.ACTION_EDIT_NOTE,
            focusEditor = true,
            requestCode = requestCodeFor(note.id, SALT_EDIT)
        )
        val unpinIntent = buildBroadcastActionPendingIntent(
            context = context,
            noteId = note.id,
            action = NotificationActions.ACTION_UNPIN_NOTE,
            requestCode = requestCodeFor(note.id, SALT_UNPIN)
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_typewriter_notification)
            .setContentTitle(title)
            .setContentText(styledPreview)
            .setStyle(NotificationCompat.BigTextStyle().bigText(styledPreview))
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setAutoCancel(false)
            .setGroup(GROUP_KEY)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, "Open", openIntent)
            .addAction(0, "Unpin", unpinIntent)

        if (RichTextController.hasChecklistItems(note.contentPlain)) {
            val allChecked = RichTextController.areAllChecklistItemsChecked(note.contentPlain)
            val toggleIntent = buildBroadcastActionPendingIntent(
                context = context,
                noteId = note.id,
                action = NotificationActions.ACTION_TOGGLE_CHECKLIST,
                requestCode = requestCodeFor(note.id, SALT_CHECKLIST)
            )
            builder.addAction(0, if (allChecked) "Uncheck" else "Check", toggleIntent)
        } else {
            builder.addAction(0, "Edit", editIntent)
        }

        return builder.build()
    }

    /**
     * Applies native Android [StrikethroughSpan] formatting across checked checklist items (`✓ ...`)
     * inside notification previews so completed tasks render cleanly struck-through in the shade.
     */
    private fun buildStyledNotificationPreview(preview: String): CharSequence {
        if (!preview.contains("✓ ") && !preview.contains("☑ ")) return preview
        val spannable = SpannableString(preview)
        var cursor = 0
        while (cursor < preview.length) {
            val nextSep = preview.indexOf(" · ", startIndex = cursor)
            val segmentEnd = if (nextSep == -1) preview.length else nextSep
            val trimmedStart = preview.indexOfFirstCharAfter(cursor, segmentEnd)
            if (trimmedStart >= 0 && trimmedStart + 1 < segmentEnd) {
                val ch = preview[trimmedStart]
                if ((ch == '✓' || ch == '☑') && preview[trimmedStart + 1] == ' ') {
                    val strikeStart = (trimmedStart + 2).coerceAtMost(segmentEnd)
                    if (segmentEnd > strikeStart) {
                        spannable.setSpan(
                            StrikethroughSpan(),
                            strikeStart,
                            segmentEnd,
                            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                        )
                    }
                }
            }
            if (nextSep == -1) break
            cursor = nextSep + 3
        }
        return spannable
    }

    private fun String.indexOfFirstCharAfter(start: Int, endExclusive: Int): Int {
        for (i in start until endExclusive) {
            if (!this[i].isWhitespace()) return i
        }
        return -1
    }

    fun buildGroupSummaryNotification(context: Context, pinnedCount: Int): Notification {
        val openVaultIntent = PendingIntent.getActivity(
            context,
            FOREGROUND_ANCHOR_ID,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val subtitle = "$pinnedCount pinned ${if (pinnedCount == 1) "note" else "notes"} active"
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_typewriter_notification)
            .setContentTitle("TYPECRAFT Vault")
            .setContentText(subtitle)
            .setContentIntent(openVaultIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setGroup(GROUP_KEY)
            .setGroupSummary(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun buildActivityPendingIntent(
        context: Context,
        noteId: Long,
        action: String,
        focusEditor: Boolean,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            this.action = action
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(NotificationActions.EXTRA_NOTE_ID, noteId)
            putExtra(NotificationActions.EXTRA_FOCUS_EDITOR, focusEditor)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildBroadcastActionPendingIntent(
        context: Context,
        noteId: Long,
        action: String,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, NotificationActionsReceiver::class.java).apply {
            this.action = action
            putExtra(NotificationActions.EXTRA_NOTE_ID, noteId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
