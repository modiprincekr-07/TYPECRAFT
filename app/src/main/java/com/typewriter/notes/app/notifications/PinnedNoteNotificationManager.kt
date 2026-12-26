package com.typewriter.notes.app.notifications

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
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.typewriter.notes.app.MainActivity
import com.typewriter.notes.app.R
import com.typewriter.notes.app.data.local.NoteEntity
import com.typewriter.notes.app.engine.editor.ChecklistNotificationItem
import com.typewriter.notes.app.engine.editor.RichTextController

/**
 * Manages strictly persistent Android status-tray notifications for pinned notes:
 * - Zero Unpin action inside the shade (unpin only inside app Vault or Editor `PIN·TRAY`).
 * - `deleteIntent` re-posts any dismissed notification if `isNotificationPinned = true` in Room.
 * - Vertical line rendering (`InboxStyle` for text notes; vertical `RemoteViews` checklist where
 *   every row toggles directly in Room via `PendingIntent.getBroadcast` without opening the app).
 */
object PinnedNoteNotificationManager {

    const val CHANNEL_ID = "typecraft_pinned_notes"
    const val CHANNEL_NAME = "Pinned Notes"
    const val GROUP_KEY = "com.typewriter.notes.app.PINNED_NOTES_GROUP"
    const val FOREGROUND_ANCHOR_ID = 0x7F00_0001
    const val MAX_NOTIFICATION_CHECKLIST_ROWS = 8

    private const val SALT_CONTENT = 1
    private const val SALT_OPEN = 2
    private const val SALT_EDIT = 3
    private const val SALT_DISMISS = 4
    private const val SALT_CHECKLIST_ROW_BASE = 100

    private val CHECKLIST_ROW_IDS = intArrayOf(
        R.id.notif_check_row_0,
        R.id.notif_check_row_1,
        R.id.notif_check_row_2,
        R.id.notif_check_row_3,
        R.id.notif_check_row_4,
        R.id.notif_check_row_5,
        R.id.notif_check_row_6,
        R.id.notif_check_row_7
    )

    private val CHECKLIST_BOX_IDS = intArrayOf(
        R.id.notif_check_box_0,
        R.id.notif_check_box_1,
        R.id.notif_check_box_2,
        R.id.notif_check_box_3,
        R.id.notif_check_box_4,
        R.id.notif_check_box_5,
        R.id.notif_check_box_6,
        R.id.notif_check_box_7
    )

    private val CHECKLIST_TEXT_IDS = intArrayOf(
        R.id.notif_check_text_0,
        R.id.notif_check_text_1,
        R.id.notif_check_text_2,
        R.id.notif_check_text_3,
        R.id.notif_check_text_4,
        R.id.notif_check_text_5,
        R.id.notif_check_text_6,
        R.id.notif_check_text_7
    )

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
            description = "Persistent status-tray dispatches for pinned Typewriter Notes."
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
        val checklistItems = RichTextController.extractChecklistItems(note.contentPlain)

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
        val dismissReboundIntent = buildDeletePendingIntent(
            context = context,
            noteId = note.id,
            requestCode = requestCodeFor(note.id, SALT_DISMISS)
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_typewriter_notification)
            .setContentTitle(title)
            .setContentIntent(contentIntent)
            .setDeleteIntent(dismissReboundIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setAutoCancel(false)
            .setGroup(GROUP_KEY)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, "Open", openIntent)

        if (checklistItems.isNotEmpty()) {
            val collapsedSummary = buildChecklistLineText(checklistItems.first(), includeGlyph = true)
            val collapsedViews = buildCollapsedChecklistRemoteViews(context, title, checklistItems)
            val expandedViews = buildExpandedChecklistRemoteViews(
                context = context,
                noteId = note.id,
                title = title,
                subtitle = note.subtitle.trim(),
                nonChecklistLines = RichTextController.extractNonChecklistLines(note.contentPlain),
                items = checklistItems
            )
            builder
                .setContentText(collapsedSummary)
                .setStyle(NotificationCompat.DecoratedCustomViewStyle())
                .setCustomContentView(collapsedViews)
                .setCustomBigContentView(expandedViews)
        } else {
            val verticalLines = buildVerticalNoteLines(
                subtitle = note.subtitle,
                rawPreview = note.notificationPreview,
                contentPlain = note.contentPlain
            )
            val inboxStyle = NotificationCompat.InboxStyle().setBigContentTitle(title)
            verticalLines.forEach { line -> inboxStyle.addLine(line) }
            builder
                .setContentText(verticalLines.firstOrNull() ?: "Tap Open to continue writing.")
                .setStyle(inboxStyle)
                .addAction(0, "Edit", editIntent)
        }

        return builder.build()
    }

    private fun buildCollapsedChecklistRemoteViews(
        context: Context,
        title: String,
        items: List<ChecklistNotificationItem>
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.notification_pinned_checklist_collapsed)
        views.setTextViewText(R.id.notif_collapsed_title, title)
        val first = items.getOrNull(0)
        if (first != null) {
            views.setViewVisibility(R.id.notif_collapsed_line_0, View.VISIBLE)
            views.setTextViewText(R.id.notif_collapsed_line_0, buildChecklistLineText(first, includeGlyph = true))
        } else {
            views.setViewVisibility(R.id.notif_collapsed_line_0, View.GONE)
        }
        val second = items.getOrNull(1)
        if (second != null) {
            views.setViewVisibility(R.id.notif_collapsed_line_1, View.VISIBLE)
            views.setTextViewText(R.id.notif_collapsed_line_1, buildChecklistLineText(second, includeGlyph = true))
        } else {
            views.setViewVisibility(R.id.notif_collapsed_line_1, View.GONE)
        }
        return views
    }

    private fun buildExpandedChecklistRemoteViews(
        context: Context,
        noteId: Long,
        title: String,
        subtitle: String,
        nonChecklistLines: List<String>,
        items: List<ChecklistNotificationItem>
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.notification_pinned_checklist)
        views.setTextViewText(R.id.notif_note_title, title)

        val headerNoteLines = buildList {
            if (subtitle.isNotBlank()) add(subtitle)
            nonChecklistLines.take(2).forEach { add(it) }
        }
        if (headerNoteLines.isNotEmpty()) {
            views.setViewVisibility(R.id.notif_note_subtitle, View.VISIBLE)
            views.setTextViewText(R.id.notif_note_subtitle, headerNoteLines.joinToString("\n"))
        } else {
            views.setViewVisibility(R.id.notif_note_subtitle, View.GONE)
        }

        val visibleCount = items.size.coerceAtMost(MAX_NOTIFICATION_CHECKLIST_ROWS)
        for (i in 0 until MAX_NOTIFICATION_CHECKLIST_ROWS) {
            val rowId = CHECKLIST_ROW_IDS[i]
            if (i < visibleCount) {
                val item = items[i]
                views.setViewVisibility(rowId, View.VISIBLE)
                views.setTextViewText(CHECKLIST_BOX_IDS[i], if (item.isChecked) "☑" else "☐")
                views.setTextViewText(
                    CHECKLIST_TEXT_IDS[i],
                    buildChecklistLineText(item, includeGlyph = false)
                )
                views.setOnClickPendingIntent(
                    rowId,
                    buildChecklistRowBroadcastIntent(
                        context = context,
                        noteId = noteId,
                        checklistIndex = item.checklistIndex,
                        requestCode = requestCodeFor(noteId, SALT_CHECKLIST_ROW_BASE + i)
                    )
                )
            } else {
                views.setViewVisibility(rowId, View.GONE)
            }
        }

        val remaining = items.size - visibleCount
        if (remaining > 0) {
            views.setViewVisibility(R.id.notif_more_count, View.VISIBLE)
            views.setTextViewText(
                R.id.notif_more_count,
                "+$remaining more ${if (remaining == 1) "item" else "items"} — Tap Open"
            )
        } else {
            views.setViewVisibility(R.id.notif_more_count, View.GONE)
        }

        return views
    }

    private fun buildChecklistLineText(
        item: ChecklistNotificationItem,
        includeGlyph: Boolean
    ): CharSequence {
        val rawLabel = item.text.ifBlank { "(empty item)" }
        val prefix = if (includeGlyph) (if (item.isChecked) "✓ " else "☐ ") else ""
        val full = prefix + rawLabel
        if (!item.isChecked) return full
        val spannable = SpannableString(full)
        val strikeStart = prefix.length
        if (full.length > strikeStart) {
            spannable.setSpan(
                StrikethroughSpan(),
                strikeStart,
                full.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
        return spannable
    }

    private fun buildVerticalNoteLines(
        subtitle: String,
        rawPreview: String,
        contentPlain: String
    ): List<CharSequence> {
        val sourceLines = contentPlain
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()
            .ifEmpty {
                rawPreview.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
            }
        val combined = buildList {
            if (subtitle.isNotBlank() && sourceLines.firstOrNull() != subtitle.trim()) {
                add(subtitle.trim())
            }
            addAll(sourceLines)
        }.take(7)

        if (combined.isEmpty()) return listOf("Tap Open to continue writing.")
        return combined.map { buildStyledNotificationPreview(it) }
    }

    /**
     * Applies native Android [StrikethroughSpan] formatting across checked checklist items (`✓ ...`).
     */
    internal fun buildStyledNotificationPreview(line: String): CharSequence {
        val trimmed = line.trimStart()
        val offset = line.length - trimmed.length
        val isChecked = (trimmed.startsWith("✓ ") || trimmed.startsWith("☑ "))
        if (!isChecked) return line
        val spannable = SpannableString(line)
        val strikeStart = (offset + 2).coerceAtMost(line.length)
        if (line.length > strikeStart) {
            spannable.setSpan(
                StrikethroughSpan(),
                strikeStart,
                line.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
        return spannable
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
        val summaryDeleteIntent = buildDeletePendingIntent(
            context = context,
            noteId = FOREGROUND_ANCHOR_ID.toLong(),
            requestCode = FOREGROUND_ANCHOR_ID + SALT_DISMISS
        )

        val subtitle = "$pinnedCount pinned ${if (pinnedCount == 1) "note" else "notes"} active"
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_typewriter_notification)
            .setContentTitle("Typewriter Vault")
            .setContentText(subtitle)
            .setContentIntent(openVaultIntent)
            .setDeleteIntent(summaryDeleteIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setAutoCancel(false)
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

    private fun buildChecklistRowBroadcastIntent(
        context: Context,
        noteId: Long,
        checklistIndex: Int,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, NotificationActionsReceiver::class.java).apply {
            this.action = NotificationActions.ACTION_TOGGLE_CHECKLIST
            putExtra(NotificationActions.EXTRA_NOTE_ID, noteId)
            putExtra(NotificationActions.EXTRA_CHECKLIST_INDEX, checklistIndex)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildDeletePendingIntent(
        context: Context,
        noteId: Long,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, NotificationDismissedReceiver::class.java).apply {
            this.action = NotificationActions.ACTION_NOTIFICATION_DISMISSED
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
