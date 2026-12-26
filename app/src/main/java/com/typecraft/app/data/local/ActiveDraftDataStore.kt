package com.typecraft.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.typecraft.app.engine.editor.RichNoteDraft
import com.typecraft.app.engine.editor.RichTextSerializer
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.activeDraftDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "typecraft_active_draft"
)

/**
 * Persists the live active note draft (including serialized rich spans and headings) across
 * app restarts prior to full multi-note Room repository wiring in Part 6.
 */
class ActiveDraftDataStore(private val context: Context) {

    private object Keys {
        val TITLE = stringPreferencesKey("draft_title")
        val SUBTITLE = stringPreferencesKey("draft_subtitle")
        val RICH_BODY_JSON = stringPreferencesKey("draft_rich_body_json")
    }

    val draftFlow: Flow<RichNoteDraft> = context.activeDraftDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            RichNoteDraft(
                title = prefs[Keys.TITLE] ?: "",
                subtitle = prefs[Keys.SUBTITLE] ?: "",
                body = RichTextSerializer.deserialize(prefs[Keys.RICH_BODY_JSON])
            )
        }

    suspend fun saveDraft(draft: RichNoteDraft) {
        val serializedBody = RichTextSerializer.serialize(draft.body)
        context.activeDraftDataStore.edit { prefs ->
            prefs[Keys.TITLE] = draft.title
            prefs[Keys.SUBTITLE] = draft.subtitle
            prefs[Keys.RICH_BODY_JSON] = serializedBody
        }
    }
}
