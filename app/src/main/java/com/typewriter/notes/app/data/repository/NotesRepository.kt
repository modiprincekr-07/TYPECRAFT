package com.typewriter.notes.app.data.repository

import com.typewriter.notes.app.data.local.ActiveDraftDataStore
import com.typewriter.notes.app.data.local.CategoryDao
import com.typewriter.notes.app.data.local.CategoryEntity
import com.typewriter.notes.app.data.local.LabelDao
import com.typewriter.notes.app.data.local.LabelEntity
import com.typewriter.notes.app.data.local.NoteDao
import com.typewriter.notes.app.data.local.NoteEntity
import com.typewriter.notes.app.data.local.NoteLabelCrossRef
import com.typewriter.notes.app.data.local.NoteWithRelations
import com.typewriter.notes.app.engine.editor.RichDocumentData
import com.typewriter.notes.app.engine.editor.RichTextController
import com.typewriter.notes.app.engine.editor.RichTextSerializer
import com.typewriter.notes.app.studio.productivity.NoteTemplate
import java.io.OutputStream
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Decoupled notification shade synchronization hook invoked whenever pinned notes change.
 */
interface PinnedNotificationSync {
    fun onNoteUpdated(note: NoteEntity)
    fun onNoteRemoved(noteId: Long)
    fun onPinnedNotesSynced(pinnedNotes: List<NoteEntity>, allowForegroundStart: Boolean)
}

/**
 * Offline-first repository coordinating Room persistence for Notes, Categories, and Labels,
 * active note resolution, Part 5 draft migration, and live notification pinning sync.
 */
class NotesRepository(
    private val noteDao: NoteDao,
    private val categoryDao: CategoryDao,
    private val labelDao: LabelDao,
    private val draftDataStore: ActiveDraftDataStore,
    private val notificationSync: PinnedNotificationSync? = null,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    private val initMutex = Mutex()

    val allNotes: Flow<List<NoteWithRelations>> = noteDao.observeAllNotesWithRelations()
    val notificationPinnedNotes: Flow<List<NoteWithRelations>> = noteDao.observeNotificationPinnedNotes()
    val categories: Flow<List<CategoryEntity>> = categoryDao.observeCategories()
    val labels: Flow<List<LabelEntity>> = labelDao.observeLabels()

    fun observeNote(noteId: Long): Flow<NoteWithRelations?> = noteDao.observeNoteWithRelations(noteId)

    suspend fun getNoteWithRelations(noteId: Long): NoteWithRelations? =
        noteDao.getNoteWithRelationsById(noteId)

    /**
     * Resolves the launch note ID cleanly: migrates any pending Part 5 draft first,
     * restores the last active note if valid, falls back to most recent active note,
     * or creates a clean blank sheet in Room.
     */
    suspend fun resolveInitialActiveNoteId(defaultCategoryId: Long? = null): Long = initMutex.withLock {
        val pendingLegacyDraft = draftDataStore.consumePendingLegacyDraft()
        if (pendingLegacyDraft != null) {
            val now = clockMs()
            val migratedEntity = NoteEntity.fromRichContent(
                title = pendingLegacyDraft.title,
                subtitle = pendingLegacyDraft.subtitle,
                body = pendingLegacyDraft.body,
                categoryId = validateCategoryId(defaultCategoryId),
                cursorPosition = pendingLegacyDraft.body.text.length,
                createdAt = now,
                updatedAt = now
            )
            val newId = noteDao.upsertNote(migratedEntity)
            draftDataStore.markLegacyDraftMigrated(newId)
            return newId
        }
        draftDataStore.markLegacyDraftMigrated(null)

        val savedId = draftDataStore.getActiveNoteId()
        if (savedId != null) {
            val existing = noteDao.getNoteById(savedId)
            if (existing != null && !existing.isTrashed) {
                return existing.id
            }
        }

        val recent = noteDao.getMostRecentActiveNote()
        if (recent != null) {
            draftDataStore.saveActiveNoteId(recent.id)
            return recent.id
        }

        val freshId = createBlankNoteInternal(defaultCategoryId)
        draftDataStore.saveActiveNoteId(freshId)
        return freshId
    }

    suspend fun setActiveNoteId(noteId: Long) {
        draftDataStore.saveActiveNoteId(noteId)
    }

    suspend fun createBlankNote(defaultCategoryId: Long? = null): Long {
        val id = createBlankNoteInternal(defaultCategoryId)
        draftDataStore.saveActiveNoteId(id)
        return id
    }

    suspend fun createNoteFromTemplate(
        template: NoteTemplate,
        defaultCategoryId: Long? = null
    ): Long {
        val now = clockMs()
        val richDoc = template.toRichDocument()
        val entity = NoteEntity.fromRichContent(
            title = template.noteTitle,
            subtitle = template.noteSubtitle,
            body = richDoc,
            categoryId = validateCategoryId(defaultCategoryId),
            cursorPosition = richDoc.text.length,
            createdAt = now,
            updatedAt = now
        )
        val id = noteDao.upsertNote(entity)
        draftDataStore.saveActiveNoteId(id)
        return id
    }

    private suspend fun createBlankNoteInternal(defaultCategoryId: Long? = null): Long {
        val now = clockMs()
        return noteDao.upsertNote(
            NoteEntity(
                categoryId = validateCategoryId(defaultCategoryId),
                createdAt = now,
                updatedAt = now
            )
        )
    }

    private suspend fun validateCategoryId(categoryId: Long?): Long? {
        if (categoryId == null || categoryId <= 0L) return null
        return categoryDao.getCategoryById(categoryId)?.id
    }

    suspend fun saveNoteContent(
        noteId: Long,
        title: String,
        subtitle: String,
        body: RichDocumentData,
        cursorPosition: Int
    ) {
        val existing = noteDao.getNoteById(noteId) ?: return
        val now = clockMs()
        val updated = existing.copy(
            title = title,
            subtitle = subtitle,
            contentRich = RichTextSerializer.serialize(body),
            contentPlain = body.text,
            notificationPreview = RichTextSerializer.toPlainTextPreview(subtitle, body),
            cursorPosition = cursorPosition.coerceIn(0, body.text.length),
            updatedAt = now
        )
        noteDao.updateNote(updated)
        if (updated.isNotificationPinned && !updated.isTrashed) {
            notificationSync?.onNoteUpdated(updated)
        }
    }

    suspend fun updateCursorPosition(noteId: Long, cursorPosition: Int) {
        val existing = noteDao.getNoteById(noteId) ?: return
        val clamped = cursorPosition.coerceIn(0, existing.contentPlain.length)
        if (existing.cursorPosition != clamped) {
            noteDao.updateNote(existing.copy(cursorPosition = clamped))
        }
    }

    suspend fun duplicateNote(noteId: Long): Long? {
        val source = noteDao.getNoteWithRelationsById(noteId) ?: return null
        val now = clockMs()
        val baseTitle = source.note.title.trim()
        val copyTitle = if (baseTitle.isEmpty()) "Untitled Copy" else "$baseTitle (Copy)"
        val duplicatedId = noteDao.upsertNote(
            source.note.copy(
                id = 0L,
                title = copyTitle,
                isPinnedInApp = false,
                isNotificationPinned = false,
                isTrashed = false,
                trashedAt = null,
                createdAt = now,
                updatedAt = now
            )
        )
        for (label in source.labels) {
            labelDao.addNoteLabelCrossRef(NoteLabelCrossRef(noteId = duplicatedId, labelId = label.id))
        }
        return duplicatedId
    }

    suspend fun togglePinInApp(noteId: Long) {
        val existing = noteDao.getNoteById(noteId) ?: return
        noteDao.setPinnedInApp(noteId, !existing.isPinnedInApp, clockMs())
    }

    suspend fun toggleNotificationPin(noteId: Long) {
        val existing = noteDao.getNoteById(noteId) ?: return
        val nextPinned = !existing.isNotificationPinned
        noteDao.setNotificationPinned(noteId, nextPinned, clockMs())
        if (!nextPinned) {
            notificationSync?.onNoteRemoved(noteId)
        }
        val allPinned = noteDao.getNotificationPinnedNotes()
        notificationSync?.onPinnedNotesSynced(allPinned, allowForegroundStart = true)
    }

    suspend fun toggleChecklistFromNotification(noteId: Long) {
        toggleChecklistItemFromNotification(noteId = noteId, checklistIndex = -1)
    }

    /**
     * Toggles a specific checklist line directly from the pinned Android notification shade
     * (without opening the app), persists the updated document in Room, and refreshes the notification.
     */
    suspend fun toggleChecklistItemFromNotification(noteId: Long, checklistIndex: Int) {
        val existing = noteDao.getNoteById(noteId) ?: return
        val doc = existing.toRichDocument()
        val toggled = if (checklistIndex >= 0) {
            RichTextController.toggleChecklistItemByIndex(doc, checklistIndex)
        } else {
            RichTextController.toggleFirstChecklistItem(doc)
        } ?: return
        val now = clockMs()
        val updated = existing.copy(
            contentRich = RichTextSerializer.serialize(toggled),
            contentPlain = toggled.text,
            notificationPreview = RichTextSerializer.toPlainTextPreview(existing.subtitle, toggled),
            updatedAt = now
        )
        noteDao.updateNote(updated)
        if (updated.isNotificationPinned && !updated.isTrashed) {
            notificationSync?.onNoteUpdated(updated)
        }
    }

    suspend fun unpinNotification(noteId: Long) {
        noteDao.setNotificationPinned(noteId, false, clockMs())
        notificationSync?.onNoteRemoved(noteId)
        val allPinned = noteDao.getNotificationPinnedNotes()
        notificationSync?.onPinnedNotesSynced(allPinned, allowForegroundStart = true)
    }

    suspend fun restoreAllPinnedNotifications(allowForegroundStart: Boolean = true): Int {
        val allPinned = noteDao.getNotificationPinnedNotes()
        notificationSync?.onPinnedNotesSynced(allPinned, allowForegroundStart = allowForegroundStart)
        return allPinned.size
    }

    suspend fun toggleFavourite(noteId: Long) {
        val existing = noteDao.getNoteById(noteId) ?: return
        noteDao.setFavourite(noteId, !existing.isFavourite, clockMs())
    }

    suspend fun setArchived(noteId: Long, archived: Boolean) {
        noteDao.setArchived(noteId, archived, clockMs())
    }

    suspend fun moveToTrash(noteId: Long) {
        noteDao.moveToTrash(noteId, clockMs())
        notificationSync?.onNoteRemoved(noteId)
        val allPinned = noteDao.getNotificationPinnedNotes()
        notificationSync?.onPinnedNotesSynced(allPinned, allowForegroundStart = true)
    }

    suspend fun restoreFromTrash(noteId: Long) {
        noteDao.restoreFromTrash(noteId, clockMs())
    }

    suspend fun deleteNotePermanently(noteId: Long) {
        noteDao.deleteNoteById(noteId)
        notificationSync?.onNoteRemoved(noteId)
        val allPinned = noteDao.getNotificationPinnedNotes()
        notificationSync?.onPinnedNotesSynced(allPinned, allowForegroundStart = true)
    }

    suspend fun assignCategory(noteId: Long, categoryId: Long?) {
        noteDao.assignCategory(noteId, categoryId, clockMs())
    }

    suspend fun createCategory(
        name: String,
        monochromeIcon: String = "folder",
        subtleColorHex: String = "#FFB74D"
    ): Long? {
        val clean = name.trim()
        if (clean.isEmpty()) return null
        val order = categoryDao.nextSortOrder()
        return categoryDao.insertCategory(
            CategoryEntity(
                name = clean,
                monochromeIcon = monochromeIcon,
                subtleColorHex = subtleColorHex,
                sortOrder = order
            )
        )
    }

    suspend fun renameCategory(categoryId: Long, newName: String) {
        val clean = newName.trim()
        if (clean.isNotEmpty()) {
            categoryDao.renameCategory(categoryId, clean)
        }
    }

    suspend fun deleteCategory(categoryId: Long) {
        categoryDao.deleteCategory(categoryId)
    }

    suspend fun createLabel(name: String): Long? {
        val clean = name.trim()
        if (clean.isEmpty()) return null
        val order = labelDao.nextSortOrder()
        return labelDao.insertLabel(
            LabelEntity(
                name = clean,
                sortOrder = order
            )
        )
    }

    suspend fun renameLabel(labelId: Long, newName: String) {
        val clean = newName.trim()
        if (clean.isNotEmpty()) {
            labelDao.renameLabel(labelId, clean)
        }
    }

    suspend fun deleteLabel(labelId: Long) {
        labelDao.deleteLabel(labelId)
    }

    suspend fun toggleLabelForNote(noteId: Long, labelId: Long) {
        val current = labelDao.getLabelIdsForNote(noteId)
        if (labelId in current) {
            labelDao.removeNoteLabelCrossRef(noteId, labelId)
        } else {
            labelDao.addNoteLabelCrossRef(NoteLabelCrossRef(noteId = noteId, labelId = labelId))
        }
    }

    suspend fun exportFullBackupJson(): String {
        val notes = noteDao.getAllNotesOnce()
        val categories = categoryDao.getAllCategoriesOnce()
        val labels = labelDao.getAllLabelsOnce()
        val crossRefs = labelDao.getAllCrossRefsOnce()
        return BackupSerializer.serialize(
            notes = notes,
            categories = categories,
            labels = labels,
            crossRefs = crossRefs,
            exportedAtEpochMs = clockMs()
        )
    }

    suspend fun exportFullBackupZip(outputStream: OutputStream) {
        val backupJson = exportFullBackupJson()
        val notesWithRelations = allNotes.first()
        BackupZipExporter.writeZipBackup(
            outputStream = outputStream,
            backupJson = backupJson,
            notes = notesWithRelations
        )
    }

    suspend fun importFullBackupJson(rawJson: String): BackupImportResult {
        val payload = BackupSerializer.deserialize(rawJson)

        val existingCategories = categoryDao.getAllCategoriesOnce()
            .associateBy { it.name.trim().lowercase() }
            .toMutableMap()
        val categoryIdMap = HashMap<Long, Long>()
        var categoriesAdded = 0

        for (cat in payload.categories) {
            val key = cat.name.trim().lowercase()
            val match = existingCategories[key]
            if (match != null) {
                categoryIdMap[cat.id] = match.id
            } else {
                val insertedId = categoryDao.insertCategory(
                    cat.copy(id = 0L, sortOrder = categoryDao.nextSortOrder())
                )
                val inserted = cat.copy(id = insertedId)
                existingCategories[key] = inserted
                categoryIdMap[cat.id] = insertedId
                categoriesAdded++
            }
        }

        val existingLabels = labelDao.getAllLabelsOnce()
            .associateBy { it.name.trim().lowercase() }
            .toMutableMap()
        val labelIdMap = HashMap<Long, Long>()
        var labelsAdded = 0

        for (lbl in payload.labels) {
            val key = lbl.name.trim().lowercase()
            val match = existingLabels[key]
            if (match != null) {
                labelIdMap[lbl.id] = match.id
            } else {
                val insertedId = labelDao.insertLabel(
                    lbl.copy(id = 0L, sortOrder = labelDao.nextSortOrder())
                )
                val inserted = lbl.copy(id = insertedId)
                existingLabels[key] = inserted
                labelIdMap[lbl.id] = insertedId
                labelsAdded++
            }
        }

        val existingNotesByFingerprint = noteDao.getAllNotesOnce()
            .associateBy { noteFingerprint(it) }
            .toMutableMap()
        val noteIdMap = HashMap<Long, Long>()
        var notesAdded = 0
        var notesSkipped = 0
        for (note in payload.notes) {
            val fingerprint = noteFingerprint(note)
            val existingMatch = existingNotesByFingerprint[fingerprint]
            if (existingMatch != null) {
                noteIdMap[note.id] = existingMatch.id
                notesSkipped++
                continue
            }
            val mappedCategoryId = note.categoryId?.let { categoryIdMap[it] }
            val insertedNoteId = noteDao.upsertNote(
                note.copy(
                    id = 0L,
                    categoryId = mappedCategoryId
                )
            )
            existingNotesByFingerprint[fingerprint] = note.copy(
                id = insertedNoteId,
                categoryId = mappedCategoryId
            )
            noteIdMap[note.id] = insertedNoteId
            notesAdded++
        }

        for (ref in payload.crossRefs) {
            val newNoteId = noteIdMap[ref.noteId] ?: continue
            val newLabelId = labelIdMap[ref.labelId] ?: continue
            labelDao.addNoteLabelCrossRef(NoteLabelCrossRef(noteId = newNoteId, labelId = newLabelId))
        }

        val allPinned = noteDao.getNotificationPinnedNotes()
        if (allPinned.isNotEmpty()) {
            notificationSync?.onPinnedNotesSynced(allPinned, allowForegroundStart = true)
        }

        return BackupImportResult(
            notesImported = notesAdded,
            categoriesImported = categoriesAdded,
            labelsImported = labelsAdded,
            notesSkipped = notesSkipped
        )
    }

    private fun noteFingerprint(note: NoteEntity): String =
        "${note.createdAt}|${note.title.trim()}|${note.subtitle.trim()}|${note.contentPlain}"

    fun formatShareText(item: NoteWithRelations): String = buildString {
        val title = item.note.title.trim()
        val subtitle = item.note.subtitle.trim()
        val body = item.note.contentPlain.trim()
        if (title.isNotEmpty()) {
            append(title)
            if (subtitle.isNotEmpty() || body.isNotEmpty()) append('\n')
        }
        if (subtitle.isNotEmpty()) {
            append(subtitle)
            if (body.isNotEmpty()) append("\n\n")
        } else if (title.isNotEmpty() && body.isNotEmpty()) {
            append('\n')
        }
        append(body)
    }
}
