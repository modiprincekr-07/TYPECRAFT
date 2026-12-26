package com.typewriter.notes.app.ui.theme

import com.typewriter.notes.app.data.local.ThemePreferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Coordinates the active [TypecraftThemeMode] state and persists changes via DataStore.
 */
class ThemeManager(
    private val preferencesDataStore: ThemePreferencesDataStore,
    private val scope: CoroutineScope
) {
    private val _themeMode = MutableStateFlow(TypecraftThemeMode.CINEMATIC_DARK)
    val themeMode: StateFlow<TypecraftThemeMode> = _themeMode.asStateFlow()

    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    init {
        scope.launch {
            val initial = preferencesDataStore.themeModeFlow.first()
            _themeMode.value = initial
            _isInitialized.value = true

            preferencesDataStore.themeModeFlow.collect { persisted ->
                _themeMode.value = persisted
            }
        }
    }

    fun setTheme(mode: TypecraftThemeMode) {
        if (_themeMode.value == mode) return
        _themeMode.value = mode
        scope.launch {
            preferencesDataStore.saveThemeMode(mode)
        }
    }

    fun toggleTheme() {
        setTheme(_themeMode.value.toggled())
    }
}
