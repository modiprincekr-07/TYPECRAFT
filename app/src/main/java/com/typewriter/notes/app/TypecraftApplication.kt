package com.typewriter.notes.app

import android.app.Application
import com.typewriter.notes.app.data.local.ActiveDraftDataStore
import com.typewriter.notes.app.data.local.EditorControlsDataStore
import com.typewriter.notes.app.data.local.NoteEntity
import com.typewriter.notes.app.data.local.StudioSettingsDataStore
import com.typewriter.notes.app.data.local.ThemePreferencesDataStore
import com.typewriter.notes.app.data.local.TypecraftDatabase
import com.typewriter.notes.app.data.repository.NotesRepository
import com.typewriter.notes.app.data.repository.PinnedNotificationSync
import com.typewriter.notes.app.data.repository.SettingsRepository
import com.typewriter.notes.app.engine.audio.TypewriterSoundEngine
import com.typewriter.notes.app.notifications.PinnedNoteNotificationManager
import com.typewriter.notes.app.ui.theme.ThemeManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class TypecraftApplication : Application() {

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val themePreferencesDataStore: ThemePreferencesDataStore by lazy {
        ThemePreferencesDataStore(applicationContext)
    }

    val editorControlsDataStore: EditorControlsDataStore by lazy {
        EditorControlsDataStore(applicationContext)
    }

    val studioSettingsDataStore: StudioSettingsDataStore by lazy {
        StudioSettingsDataStore(applicationContext)
    }

    val activeDraftDataStore: ActiveDraftDataStore by lazy {
        ActiveDraftDataStore(applicationContext)
    }

    val database: TypecraftDatabase by lazy {
        TypecraftDatabase.getInstance(applicationContext)
    }

    val soundEngine: TypewriterSoundEngine by lazy {
        TypewriterSoundEngine(
            context = applicationContext,
            scope = applicationScope
        )
    }

    private val notificationSync = object : PinnedNotificationSync {
        override fun onNoteUpdated(note: NoteEntity) {
            PinnedNoteNotificationManager.showOrUpdatePinnedNote(applicationContext, note)
        }

        override fun onNoteRemoved(noteId: Long) {
            PinnedNoteNotificationManager.cancelPinnedNote(applicationContext, noteId)
        }

        override fun onPinnedNotesSynced(
            pinnedNotes: List<NoteEntity>,
            allowForegroundStart: Boolean
        ) {
            PinnedNoteNotificationManager.syncPinnedNotesAndAnchor(
                context = applicationContext,
                pinnedNotes = pinnedNotes,
                allowForegroundStart = allowForegroundStart
            )
        }
    }

    val notesRepository: NotesRepository by lazy {
        NotesRepository(
            noteDao = database.noteDao(),
            categoryDao = database.categoryDao(),
            labelDao = database.labelDao(),
            draftDataStore = activeDraftDataStore,
            notificationSync = notificationSync
        )
    }

    val themeManager: ThemeManager by lazy {
        ThemeManager(
            preferencesDataStore = themePreferencesDataStore,
            scope = applicationScope
        )
    }

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(
            themeManager = themeManager,
            studioSettingsDataStore = studioSettingsDataStore,
            editorControlsDataStore = editorControlsDataStore
        )
    }

    override fun onCreate() {
        super.onCreate()
        PinnedNoteNotificationManager.ensureChannel(this)
        // Warm up synthesized mechanical SoundPool samples asynchronously
        soundEngine
    }
}
