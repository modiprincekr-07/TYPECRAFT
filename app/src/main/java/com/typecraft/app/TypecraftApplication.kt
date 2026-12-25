package com.typecraft.app

import android.app.Application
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

    val themeManager: ThemeManager by lazy {
        ThemeManager(
            preferencesDataStore = themePreferencesDataStore,
            scope = applicationScope
        )
    }
}
