package com.typecraft.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.typecraft.app.notifications.NotificationActions
import com.typecraft.app.notifications.PinnedNoteDeepLink
import com.typecraft.app.ui.screens.DeepLinkCommand
import com.typecraft.app.ui.screens.TypecraftStudioPagerHost
import com.typecraft.app.ui.theme.TypecraftTheme

class MainActivity : ComponentActivity() {

    private var deepLinkSequence by mutableLongStateOf(0L)
    private var activeDeepLinkCommand by mutableStateOf<DeepLinkCommand?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        handleIncomingIntent(intent)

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
                        deepLinkCommand = activeDeepLinkCommand,
                        onSelectTheme = themeManager::setTheme,
                        onToggleTheme = themeManager::toggleTheme
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val parsed: PinnedNoteDeepLink = NotificationActions.parseDeepLink(intent) ?: return
        deepLinkSequence++
        activeDeepLinkCommand = DeepLinkCommand(
            token = deepLinkSequence,
            noteId = parsed.noteId,
            focusEditor = parsed.focusEditor
        )
    }
}
