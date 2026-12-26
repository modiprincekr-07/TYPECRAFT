package com.typewriter.notes.app.data.repository

import com.typewriter.notes.app.data.local.CategoryEntity
import com.typewriter.notes.app.data.local.LabelEntity
import com.typewriter.notes.app.data.local.NoteEntity
import com.typewriter.notes.app.data.local.NoteWithRelations
import com.typewriter.notes.app.engine.editor.RichDocumentData
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryQueryEngineTest {

    private val catWork = CategoryEntity(id = 1L, name = "Manuscript")
    private val catDiary = CategoryEntity(id = 2L, name = "Journal")
    private val lblDraft = LabelEntity(id = 10L, name = "draft")
    private val lblUrgent = LabelEntity(id = 11L, name = "urgent")

    private fun sampleDataset(): List<NoteWithRelations> = listOf(
        NoteWithRelations(
            note = NoteEntity.fromRichContent(
                id = 1L,
                title = "Bravo Scene",
                subtitle = "Midnight street",
                body = RichDocumentData("Rain on cobblestones"),
                categoryId = catWork.id,
                isPinnedInApp = false,
                isFavourite = true,
                cursorPosition = 7,
                createdAt = 100L,
                updatedAt = 300L
            ),
            category = catWork,
            labels = listOf(lblDraft, lblUrgent)
        ),
        NoteWithRelations(
            note = NoteEntity.fromRichContent(
                id = 2L,
                title = "Alpha Opening",
                subtitle = "Typewriter intro",
                body = RichDocumentData("Click clack escapement"),
                categoryId = catDiary.id,
                isPinnedInApp = true,
                isFavourite = false,
                cursorPosition = 5,
                createdAt = 200L,
                updatedAt = 200L
            ),
            category = catDiary,
            labels = listOf(lblDraft)
        ),
        NoteWithRelations(
            note = NoteEntity.fromRichContent(
                id = 3L,
                title = "Archived Note",
                subtitle = "",
                body = RichDocumentData("Stored away"),
                isArchived = true,
                createdAt = 50L,
                updatedAt = 500L
            )
        ),
        NoteWithRelations(
            note = NoteEntity.fromRichContent(
                id = 4L,
                title = "Discarded Draft",
                subtitle = "",
                body = RichDocumentData("In trash bin"),
                isTrashed = true,
                trashedAt = 600L,
                createdAt = 400L,
                updatedAt = 600L
            )
        )
    )

    @Test
    fun `quick filters isolate active pinned favourites archive and trash`() {
        val data = sampleDataset()

        val allIds = LibraryQueryEngine.filterAndSort(
            data,
            LibraryQueryState(quickFilter = LibraryQuickFilter.ALL)
        ).map { it.note.id }
        // Pinned note #2 comes first in ALL
        assertEquals(listOf(2L, 1L), allIds)

        assertEquals(
            listOf(2L),
            LibraryQueryEngine.filterAndSort(
                data,
                LibraryQueryState(quickFilter = LibraryQuickFilter.PINNED)
            ).map { it.note.id }
        )
        assertEquals(
            listOf(1L),
            LibraryQueryEngine.filterAndSort(
                data,
                LibraryQueryState(quickFilter = LibraryQuickFilter.FAVOURITES)
            ).map { it.note.id }
        )
        assertEquals(
            listOf(3L),
            LibraryQueryEngine.filterAndSort(
                data,
                LibraryQueryState(quickFilter = LibraryQuickFilter.ARCHIVE)
            ).map { it.note.id }
        )
        assertEquals(
            listOf(4L),
            LibraryQueryEngine.filterAndSort(
                data,
                LibraryQueryState(quickFilter = LibraryQuickFilter.TRASH)
            ).map { it.note.id }
        )
    }

    @Test
    fun `search category and multi-label intersection filter accurately`() {
        val data = sampleDataset()

        // Search matches body text ("cobblestones")
        assertEquals(
            listOf(1L),
            LibraryQueryEngine.filterAndSort(
                data,
                LibraryQueryState(searchQuery = "cobble")
            ).map { it.note.id }
        )

        // Category filter
        assertEquals(
            listOf(2L),
            LibraryQueryEngine.filterAndSort(
                data,
                LibraryQueryState(selectedCategoryId = catDiary.id)
            ).map { it.note.id }
        )

        // Multi-label intersection (draft + urgent -> only note #1)
        assertEquals(
            listOf(1L),
            LibraryQueryEngine.filterAndSort(
                data,
                LibraryQueryState(selectedLabelIds = setOf(lblDraft.id, lblUrgent.id))
            ).map { it.note.id }
        )
    }

    @Test
    fun `sorting modes order results deterministically`() {
        val unpinnedData = sampleDataset().map {
            it.copy(note = it.note.copy(isPinnedInApp = false))
        }

        assertEquals(
            listOf(1L, 2L),
            LibraryQueryEngine.filterAndSort(
                unpinnedData,
                LibraryQueryState(sortOrder = LibrarySortOrder.RECENTLY_EDITED)
            ).map { it.note.id }
        )
        assertEquals(
            listOf(2L, 1L),
            LibraryQueryEngine.filterAndSort(
                unpinnedData,
                LibraryQueryState(sortOrder = LibrarySortOrder.RECENTLY_CREATED)
            ).map { it.note.id }
        )
        assertEquals(
            listOf(2L, 1L),
            LibraryQueryEngine.filterAndSort(
                unpinnedData,
                LibraryQueryState(sortOrder = LibrarySortOrder.ALPHABETICAL)
            ).map { it.note.id }
        )
        assertEquals(
            listOf(2L, 1L),
            LibraryQueryEngine.filterAndSort(
                unpinnedData,
                LibraryQueryState(sortOrder = LibrarySortOrder.OLDEST_FIRST)
            ).map { it.note.id }
        )
    }

    @Test
    fun `note entity preserves cursor position within bounds`() {
        val entity = NoteEntity.fromRichContent(
            title = "Test",
            subtitle = "Sub",
            body = RichDocumentData("Hello"),
            cursorPosition = 99
        )
        assertEquals(5, entity.cursorPosition)
        assertEquals("Hello", entity.contentPlain)
    }
}
