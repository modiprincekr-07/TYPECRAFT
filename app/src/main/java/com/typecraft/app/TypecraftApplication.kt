package com.typecraft.app

import android.app.Application
import com.typecraft.app.data.local.ActiveDraftDataStore
import com.typecraft.app.data.local.EditorControlsDataStore
import com.typecraft.app.data.local.ThemePreferencesDataStore
import com.typecraft.app.ui.theme.ThemeManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class TypecraftApplication : Application() {

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val themePreferencesDataStore: ThemePreferencesDataStore by lazy {
        ThemePreferencesDataStore(applicationContext)
    }

    val editorControlsDataStore: EditorControlsDataStore by lazy {
        EditorControlsDataStore(applicationContext)
    }

    val activeDraftDataStore: ActiveDraftDataStore by lazy {
        ActiveDraftDataStore(applicationContext)
    }

    val themeManager: ThemeManager by lazy {
        ThemeManager(
            preferencesDataStore = themePreferencesDataStore,
            scope = applicationScope
        )
    }
}
