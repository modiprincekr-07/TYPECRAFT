package com.typecraft.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.typecraft.app.ui.screens.TypecraftStudioPagerHost
import com.typecraft.app.ui.theme.TypecraftTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val app = application as TypecraftApplication
        val themeManager = app.themeManager
        val controlsDataStore = app.editorControlsDataStore
        val draftDataStore = app.activeDraftDataStore
        val notesRepository = app.notesRepository
        val applicationScope = app.applicationScope

        setContent {
            val themeMode by themeManager.themeMode.collectAsStateWithLifecycle()
            val isInitialized by themeManager.isInitialized.collectAsStateWithLifecycle()

            if (isInitialized) {
                TypecraftTheme(themeMode = themeMode) {
                    TypecraftStudioPagerHost(
                        controlsDataStore = controlsDataStore,
                        draftDataStore = draftDataStore,
                        notesRepository = notesRepository,
                        persistScope = applicationScope,
                        themeMode = themeMode,
                        onSelectTheme = themeManager::setTheme,
                        onToggleTheme = themeManager::toggleTheme
                    )
                }
            }
        }
    }
}
