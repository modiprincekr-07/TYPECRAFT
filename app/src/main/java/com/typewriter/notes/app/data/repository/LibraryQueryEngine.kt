package com.typewriter.notes.app.data.repository

import com.typewriter.notes.app.data.local.NoteWithRelations
import java.util.Locale

enum class LibraryQuickFilter(val label: String) {
    ALL("ALL"),
    PINNED("PINNED"),
    FAVOURITES("FAVOURITES"),
    ARCHIVE("ARCHIVE"),
    TRASH("TRASH")
}

enum class LibrarySortOrder(val label: String) {
    RECENTLY_EDITED("RECENTLY EDITED"),
    RECENTLY_CREATED("RECENTLY CREATED"),
    ALPHABETICAL("ALPHABETICAL"),
    OLDEST_FIRST("OLDEST FIRST")
}

data class LibraryQueryState(
    val searchQuery: String = "",
    val quickFilter: LibraryQuickFilter = LibraryQuickFilter.ALL,
    val selectedCategoryId: Long? = null,
    val selectedLabelIds: Set<Long> = emptySet(),
    val sortOrder: LibrarySortOrder = LibrarySortOrder.RECENTLY_EDITED,
    val isGridLayout: Boolean = false
)

/**
 * Pure filtering, multi-label matching, full-text query, and sorting engine for [LibraryScreen].
 */
object LibraryQueryEngine {

    fun filterAndSort(
        notes: List<NoteWithRelations>,
        queryState: LibraryQueryState
    ): List<NoteWithRelations> {
        val needle = queryState.searchQuery.trim().lowercase(Locale.US)

        val filtered = notes.filter { item ->
            val note = item.note
            val matchesQuickFilter = when (queryState.quickFilter) {
                LibraryQuickFilter.ALL -> !note.isTrashed && !note.isArchived
                LibraryQuickFilter.PINNED -> !note.isTrashed && note.isPinnedInApp
                LibraryQuickFilter.FAVOURITES -> !note.isTrashed && note.isFavourite
                LibraryQuickFilter.ARCHIVE -> !note.isTrashed && note.isArchived
                LibraryQuickFilter.TRASH -> note.isTrashed
            }
            if (!matchesQuickFilter) return@filter false

            if (queryState.selectedCategoryId != null && note.categoryId != queryState.selectedCategoryId) {
                return@filter false
            }

            if (queryState.selectedLabelIds.isNotEmpty()) {
                val noteLabelIds = item.labels.map { it.id }.toSet()
                if (!queryState.selectedLabelIds.all { it in noteLabelIds }) {
                    return@filter false
                }
            }

            if (needle.isNotEmpty()) {
                val matchesText = note.title.lowercase(Locale.US).contains(needle) ||
                    note.subtitle.lowercase(Locale.US).contains(needle) ||
                    note.contentPlain.lowercase(Locale.US).contains(needle) ||
                    (item.category?.name?.lowercase(Locale.US)?.contains(needle) == true) ||
                    item.labels.any { it.name.lowercase(Locale.US).contains(needle) }
                if (!matchesText) return@filter false
            }

            true
        }

        val pinComparator = compareByDescending<NoteWithRelations> {
            if (queryState.quickFilter == LibraryQuickFilter.ALL) it.note.isPinnedInApp else false
        }

        val orderComparator = when (queryState.sortOrder) {
            LibrarySortOrder.RECENTLY_EDITED -> pinComparator.thenByDescending { it.note.updatedAt }
            LibrarySortOrder.RECENTLY_CREATED -> pinComparator.thenByDescending { it.note.createdAt }
            LibrarySortOrder.ALPHABETICAL -> pinComparator.thenBy {
                it.note.title.ifBlank { it.note.contentPlain }.trim().lowercase(Locale.US)
            }
            LibrarySortOrder.OLDEST_FIRST -> pinComparator.thenBy { it.note.updatedAt }
        }

        return filtered.sortedWith(orderComparator)
    }
}
