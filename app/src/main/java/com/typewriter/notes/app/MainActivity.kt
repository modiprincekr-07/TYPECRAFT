package com.typewriter.notes.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.typewriter.notes.app.data.local.StudioPreferences
import com.typewriter.notes.app.notifications.NotificationActions
import com.typewriter.notes.app.notifications.PinnedNoteDeepLink
import com.typewriter.notes.app.studio.typography.VintageTypographyCatalog
import com.typewriter.notes.app.ui.screens.DeepLinkCommand
import com.typewriter.notes.app.ui.screens.TypecraftStudioPagerHost
import com.typewriter.notes.app.ui.theme.TypecraftTheme
import com.typewriter.notes.app.update.UpdateStatus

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
        val settingsRepository = app.settingsRepository
        val soundEngine = app.soundEngine
        val applicationScope = app.applicationScope

        app.checkForUpdatesOnLaunch()

        setContent {
            val themeMode by themeManager.themeMode.collectAsStateWithLifecycle()
            val isInitialized by themeManager.isInitialized.collectAsStateWithLifecycle()
            val updateStatus by app.updateStatus.collectAsStateWithLifecycle()
            val launchUpdateDismissed by app.launchUpdateDismissed.collectAsStateWithLifecycle()
            val studioPreferences by settingsRepository.studioPreferences.collectAsStateWithLifecycle(
                initialValue = StudioPreferences()
            )
            val typography = remember(
                studioPreferences.fontPresetId,
                studioPreferences.fontSizeSp,
                studioPreferences.letterSpacingSp,
                studioPreferences.lineHeightMultiplier
            ) {
                VintageTypographyCatalog.buildStudioTypography(
                    fontSpec = VintageTypographyCatalog.fontSpecById(studioPreferences.fontPresetId),
                    fontSizeSp = studioPreferences.fontSizeSp,
                    letterSpacingSp = studioPreferences.letterSpacingSp,
                    lineHeightMultiplier = studioPreferences.lineHeightMultiplier
                )
            }

            LaunchedEffect(studioPreferences.soundEnabled, studioPreferences.soundVolume) {
                soundEngine.isEnabled = studioPreferences.soundEnabled
                soundEngine.volume = studioPreferences.soundVolume
            }

            if (isInitialized) {
                TypecraftTheme(
                    themeMode = themeMode,
                    typography = typography
                ) {
                    TypecraftStudioPagerHost(
                        controlsDataStore = controlsDataStore,
                        draftDataStore = draftDataStore,
                        notesRepository = notesRepository,
                        settingsRepository = settingsRepository,
                        studioPreferences = studioPreferences,
                        soundEngine = soundEngine,
                        persistScope = applicationScope,
                        themeMode = themeMode,
                        deepLinkCommand = activeDeepLinkCommand,
                        updateStatus = updateStatus,
                        launchUpdateRelease = (updateStatus as? UpdateStatus.Available)
                            ?.takeIf { !launchUpdateDismissed }
                            ?.release,
                        onCheckForUpdates = app::checkForUpdatesManually,
                        onDismissLaunchUpdateDialog = app::dismissLaunchUpdateDialog,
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
