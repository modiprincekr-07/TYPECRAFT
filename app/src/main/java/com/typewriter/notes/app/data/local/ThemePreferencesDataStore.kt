package com.typewriter.notes.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.typewriter.notes.app.ui.theme.TypecraftThemeMode
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.typecraftPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "typecraft_preferences"
)

/**
 * Local DataStore-backed persistence for theme and core visual studio preferences.
 */
class ThemePreferencesDataStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val themeModeFlow: Flow<TypecraftThemeMode> = context.typecraftPreferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            TypecraftThemeMode.fromStorageKey(preferences[Keys.THEME_MODE])
        }

    suspend fun saveThemeMode(mode: TypecraftThemeMode) {
        context.typecraftPreferencesDataStore.edit { preferences ->
            preferences[Keys.THEME_MODE] = mode.storageKey
        }
    }
}
