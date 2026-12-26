package com.typewriter.notes.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.typewriter.notes.app.engine.editor.RichNoteDraft
import com.typewriter.notes.app.engine.editor.RichTextSerializer
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.activeDraftDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "typecraft_active_draft"
)

/**
 * Persists the currently open note ID and handles seamless migration of any pre-Room
 * Part 5 draft into [TypecraftDatabase].
 */
class ActiveDraftDataStore(private val context: Context) {

    private object Keys {
        val TITLE = stringPreferencesKey("draft_title")
        val SUBTITLE = stringPreferencesKey("draft_subtitle")
        val RICH_BODY_JSON = stringPreferencesKey("draft_rich_body_json")
        val ACTIVE_NOTE_ID = longPreferencesKey("active_note_id")
        val MIGRATED_TO_ROOM = booleanPreferencesKey("draft_migrated_to_room")
    }

    val activeNoteIdFlow: Flow<Long?> = context.activeDraftDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            prefs[Keys.ACTIVE_NOTE_ID]?.takeIf { it > 0L }
        }

    suspend fun getActiveNoteId(): Long? = activeNoteIdFlow.first()

    suspend fun saveActiveNoteId(noteId: Long) {
        context.activeDraftDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_NOTE_ID] = noteId
        }
    }

    suspend fun consumePendingLegacyDraft(): RichNoteDraft? {
        val prefs = context.activeDraftDataStore.data
            .catch { exception ->
                if (exception is IOException) emit(emptyPreferences()) else throw exception
            }
            .first()
        if (prefs[Keys.MIGRATED_TO_ROOM] == true) return null

        val title = prefs[Keys.TITLE] ?: ""
        val subtitle = prefs[Keys.SUBTITLE] ?: ""
        val body = RichTextSerializer.deserialize(prefs[Keys.RICH_BODY_JSON])
        val hasContent = title.isNotBlank() || subtitle.isNotBlank() || body.text.isNotBlank()
        return if (hasContent) {
            RichNoteDraft(title = title, subtitle = subtitle, body = body)
        } else {
            null
        }
    }

    suspend fun markLegacyDraftMigrated(migratedNoteId: Long? = null) {
        context.activeDraftDataStore.edit { prefs ->
            prefs[Keys.MIGRATED_TO_ROOM] = true
            prefs.remove(Keys.TITLE)
            prefs.remove(Keys.SUBTITLE)
            prefs.remove(Keys.RICH_BODY_JSON)
            if (migratedNoteId != null && migratedNoteId > 0L) {
                prefs[Keys.ACTIVE_NOTE_ID] = migratedNoteId
            }
        }
    }
}
