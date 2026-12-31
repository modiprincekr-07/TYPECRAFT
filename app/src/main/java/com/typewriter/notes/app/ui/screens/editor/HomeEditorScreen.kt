package com.typewriter.notes.app.ui.screens.editor

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import kotlin.math.PI
import kotlin.math.sin
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.typewriter.notes.app.data.local.ActiveDraftDataStore
import com.typewriter.notes.app.data.local.EditorControlSettings
import com.typewriter.notes.app.data.local.EditorControlsDataStore
import com.typewriter.notes.app.data.local.StudioPreferences
import com.typewriter.notes.app.data.repository.NotesRepository
import com.typewriter.notes.app.engine.audio.TypewriterSoundEngine
import com.typewriter.notes.app.engine.audio.TypewriterSoundInputClassifier
import com.typewriter.notes.app.engine.audio.TypewriterSoundType
import com.typewriter.notes.app.engine.editor.CaretTracker
import com.typewriter.notes.app.engine.editor.EditorHistorySnapshot
import com.typewriter.notes.app.engine.editor.InlineStyleType
import com.typewriter.notes.app.engine.editor.LineListKind
import com.typewriter.notes.app.engine.editor.RichDocumentData
import com.typewriter.notes.app.engine.editor.RichTextController
import com.typewriter.notes.app.engine.editor.TypewriterInputEvent
import com.typewriter.notes.app.engine.editor.UndoRedoManager
import com.typewriter.notes.app.engine.physics.MechanicalTuningParams
import com.typewriter.notes.app.engine.physics.rememberMechanicalPhysicsEngine
import com.typewriter.notes.app.studio.envelope.EnvelopeConfig
import com.typewriter.notes.app.studio.garden.GardenMode
import com.typewriter.notes.app.studio.garden.TypeGardenOverlay
import com.typewriter.notes.app.studio.paper.PaperPatternType
import com.typewriter.notes.app.studio.paper.PaperStyleRegistry
import com.typewriter.notes.app.studio.print.PrintStudioConfig
import com.typewriter.notes.app.studio.productivity.InNoteSearchEngine
import com.typewriter.notes.app.studio.productivity.NoteTemplate
import com.typewriter.notes.app.studio.productivity.WritingStats
import com.typewriter.notes.app.studio.story.StoryCardConfig
import com.typewriter.notes.app.studio.typography.VintageTypographyCatalog
import com.typewriter.notes.app.ui.components.MinimalToolPillBar
import com.typewriter.notes.app.ui.components.MinimalTypewriterStage
import com.typewriter.notes.app.ui.components.PaperAtmosphereLightingLayer
import com.typewriter.notes.app.ui.components.PaperCaretStrikerLayer
import com.typewriter.notes.app.ui.components.PhysicalPaperSheet
import com.typewriter.notes.app.ui.components.PlatenGapTypebarOverlay
import com.typewriter.notes.app.ui.components.StudioControlsBottomSheet
import com.typewriter.notes.app.ui.components.TypewriterMachineDeck
import com.typewriter.notes.app.ui.components.TypewriterStudioCoordinates
import com.typewriter.notes.app.ui.components.VintageFormattingToolbar
import com.typewriter.notes.app.ui.screens.studio.EnvelopeStudioSheet
import com.typewriter.notes.app.ui.screens.studio.NoteStatsDialog
import com.typewriter.notes.app.ui.screens.studio.PrintStudioSheet
import com.typewriter.notes.app.ui.screens.studio.SignaturePadSheet
import com.typewriter.notes.app.ui.screens.studio.StoryCardSheet
import com.typewriter.notes.app.ui.screens.studio.TemplatePickerDialog
import com.typewriter.notes.app.ui.screens.studio.TypeGardenSheet
import com.typewriter.notes.app.ui.theme.TypecraftTheme
import com.typewriter.notes.app.ui.theme.TypecraftThemeMode
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class AutosaveStatus(val label: String) {
    IDLE(""),
    SAVING("SAVING..."),
    SAVED("SAVED")
}

private enum class EditorFieldId {
    TITLE,
    SUBTITLE,
    BODY
}

/**
 * Home Cinematic Mechanical Typewriter Editor.
 *
 * Renders a compact, physical vintage paper sheet (~90% width) inside the studio backdrop.
 * All lighting, stars, web filaments, horizontal rail, and compact olive-brass carriage are
 * clipped strictly within the paper bounds and track directly beneath the active typing line
 * using real [TextLayoutResult.getCursorRect] coordinates.
 */
@Composable
fun HomeEditorScreen(
    controlsDataStore: EditorControlsDataStore,
    themeMode: TypecraftThemeMode,
    onToggleTheme: () -> Unit,
    notesRepository: NotesRepository? = null,
    activeNoteId: Long? = null,
    studioPreferences: StudioPreferences = StudioPreferences(),
    soundEngine: TypewriterSoundEngine? = null,
    persistScope: CoroutineScope? = null,
    draftDataStore: ActiveDraftDataStore? = null,
    focusRequestToken: Long = 0L,
    focusTargetNoteId: Long? = null,
    hostedInPager: Boolean = false,
    onNoteCreated: ((Long) -> Unit)? = null,
    onSelectGardenMode: ((GardenMode) -> Unit)? = null,
    onSelectPaperStyle: ((String) -> Unit)? = null,
    onOpenSettings: () -> Unit = {},
    onSliderDragActiveChange: (Boolean) -> Unit = {},
    onSelectionActiveChange: (Boolean) -> Unit = {},
    onVerticalScrollActiveChange: (Boolean) -> Unit = {},
    onToolbarScrollActiveChange: (Boolean) -> Unit = {},
    onDeckTouchActiveChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val activePaperStyle = remember(studioPreferences.paperStyleId, colors) {
        PaperStyleRegistry.resolveById(studioPreferences.paperStyleId, colors)
    }
    val activeGardenMode = remember(studioPreferences.gardenModeId) {
        GardenMode.fromId(studioPreferences.gardenModeId)
    }
    val activeInkPreset = remember(studioPreferences.inkColorId, colors) {
        VintageTypographyCatalog.resolveInkPreset(studioPreferences.inkColorId, colors)
    }
    val paperColors = remember(colors, activeInkPreset) {
        colors.copy(
            paperInkPrimary = activeInkPreset.primaryInk,
            paperInkSecondary = activeInkPreset.secondaryInk,
            paperInkMuted = activeInkPreset.mutedInk,
            paperAccentInk = activeInkPreset.accentInk
        )
    }
    val scope = rememberCoroutineScope()
    val effectivePersistScope = persistScope ?: scope
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current
    val uriHandler = LocalUriHandler.current
    val viewConfiguration = LocalViewConfiguration.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val bodyFocusRequester = remember { FocusRequester() }
    val subtitleFocusRequester = remember { FocusRequester() }

    val persistedSettings by controlsDataStore.settingsFlow.collectAsStateWithLifecycle(
        initialValue = EditorControlSettings()
    )
    var localSettings by remember { mutableStateOf(persistedSettings) }
    var isStudioSheetVisible by rememberSaveable { mutableStateOf(false) }
    var storyCardConfig by remember { mutableStateOf<StoryCardConfig?>(null) }
    var printStudioConfig by remember { mutableStateOf<PrintStudioConfig?>(null) }
    var envelopeConfig by remember { mutableStateOf<EnvelopeConfig?>(null) }
    var isGardenSheetVisible by rememberSaveable { mutableStateOf(false) }
    var isTemplatePickerVisible by rememberSaveable { mutableStateOf(false) }
    var isNoteStatsVisible by rememberSaveable { mutableStateOf(false) }
    var isSignaturePadVisible by rememberSaveable { mutableStateOf(false) }
    var isInNoteSearchOpen by rememberSaveable { mutableStateOf(false) }
    var inNoteSearchQuery by rememberSaveable { mutableStateOf("") }
    var activeSearchMatchIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(persistedSettings) {
        localSettings = persistedSettings
    }

    var paperSize by remember { mutableStateOf(IntSize.Zero) }
    val preset = studioPreferences.physicsPreset
    val physicsEngine = rememberMechanicalPhysicsEngine(
        viewportWidthProvider = { paperSize.width.toFloat() },
        viewportHeightProvider = { paperSize.height.toFloat() },
        tuning = MechanicalTuningParams(
            bounce = preset.bounceMultiplier,
            stiffnessMultiplier = preset.stiffnessMultiplier,
            gravity = preset.gravityMultiplier,
            sparkIntensity = preset.sparkMultiplier,
            lightIntensity = localSettings.light
        ),
        reducedMotion = studioPreferences.reducedMotion,
        hapticsEnabled = studioPreferences.hapticsEnabled
    )

    // Single source of truth text states + rich document + undo/redo stack
    var titleValue by remember { mutableStateOf(TextFieldValue("")) }
    var subtitleValue by remember { mutableStateOf(TextFieldValue("")) }
    var bodyDoc by remember { mutableStateOf(RichDocumentData()) }
    var bodyValue by remember { mutableStateOf(TextFieldValue("")) }
    var activeField by remember { mutableStateOf(EditorFieldId.BODY) }
    var activeTypingStyles by remember { mutableStateOf(emptySet<InlineStyleType>()) }
    var isFormattingToolbarVisible by rememberSaveable { mutableStateOf(true) }
    var hasHydratedDraft by remember { mutableStateOf(notesRepository == null) }
    var loadedNoteId by remember { mutableStateOf<Long?>(null) }
    var autosaveStatus by remember { mutableStateOf(AutosaveStatus.IDLE) }
    var lastSavedSignature by remember { mutableStateOf<Triple<String, String, RichDocumentData>?>(null) }
    var isCurrentNoteNotificationPinned by remember { mutableStateOf(false) }
    var isCurrentNoteFavourite by remember { mutableStateOf(false) }

    val observedActiveNote by (
        if (notesRepository != null && loadedNoteId != null) {
            notesRepository.observeNote(loadedNoteId!!).collectAsStateWithLifecycle(initialValue = null)
        } else {
            remember { mutableStateOf(null) }
        }
        )

    LaunchedEffect(observedActiveNote?.note?.isNotificationPinned, observedActiveNote?.note?.isFavourite) {
        observedActiveNote?.note?.let {
            isCurrentNoteNotificationPinned = it.isNotificationPinned
            isCurrentNoteFavourite = it.isFavourite
        }
    }

    LaunchedEffect(focusRequestToken, loadedNoteId, hasHydratedDraft) {
        if (focusRequestToken > 0L && hasHydratedDraft &&
            (focusTargetNoteId == null || loadedNoteId == focusTargetNoteId)
        ) {
            bodyFocusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    val undoRedoManager = remember { UndoRedoManager() }
    var canUndo by remember { mutableStateOf(false) }
    var canRedo by remember { mutableStateOf(false) }
    val lastLineByField = remember { mutableMapOf<EditorFieldId, Int>() }
    var editGeneration by remember { mutableIntStateOf(0) }
    var lastEnterFeedGeneration by remember { mutableIntStateOf(-1) }
    var lastTrackedEditGeneration by remember { mutableIntStateOf(-1) }
    var lastStageMaxHeightPx by remember { mutableIntStateOf(0) }
    var minimalStrikeToken by remember { mutableIntStateOf(0) }
    var minimalCarriageReturnToken by remember { mutableIntStateOf(0) }
    var minimalAutosavePulseToken by remember { mutableIntStateOf(0) }
    var minimalCaretXInContent by remember { mutableFloatStateOf(0f) }
    var minimalCaretTopInContent by remember { mutableFloatStateOf(0f) }
    var minimalCaretBottomInContent by remember { mutableFloatStateOf(0f) }
    var minimalCaretLineHeightPx by remember { mutableFloatStateOf(24f) }
    var minimalHasValidCaretLayout by remember { mutableStateOf(false) }
    var minimalBottomReserveDp by remember { mutableStateOf(160.dp) }
    val scrollState = rememberScrollState()

    fun syncHistoryFlags() {
        canUndo = undoRedoManager.canUndo
        canRedo = undoRedoManager.canRedo
    }

    fun captureSnapshot(): EditorHistorySnapshot = EditorHistorySnapshot(
        title = titleValue.text,
        titleSelectionStart = titleValue.selection.start,
        titleSelectionEnd = titleValue.selection.end,
        subtitle = subtitleValue.text,
        subtitleSelectionStart = subtitleValue.selection.start,
        subtitleSelectionEnd = subtitleValue.selection.end,
        body = bodyDoc,
        bodySelectionStart = bodyValue.selection.start,
        bodySelectionEnd = bodyValue.selection.end,
        activeFieldKey = activeField.name
    )

    val inNoteSearchMatches = remember(bodyDoc.text, inNoteSearchQuery, isInNoteSearchOpen) {
        if (isInNoteSearchOpen) {
            InNoteSearchEngine.findMatches(bodyDoc.text, inNoteSearchQuery)
        } else {
            emptyList()
        }
    }
    val clampedSearchMatchIndex = if (inNoteSearchMatches.isEmpty()) {
        -1
    } else {
        activeSearchMatchIndex.coerceIn(0, inNoteSearchMatches.lastIndex)
    }

    fun rebuildBodyField(
        doc: RichDocumentData,
        selection: TextRange,
        composition: TextRange? = null
    ): TextFieldValue = TextFieldValue(
        annotatedString = RichTextController.buildAnnotatedString(
            doc = doc,
            colors = paperColors,
            searchMatches = inNoteSearchMatches,
            activeSearchMatchIndex = clampedSearchMatchIndex
        ),
        selection = TextRange(
            start = selection.start.coerceIn(0, doc.text.length),
            end = selection.end.coerceIn(0, doc.text.length)
        ),
        composition = composition?.takeIf {
            it.start in 0..doc.text.length && it.end in 0..doc.text.length
        }
    )

    fun applyHistorySnapshot(snapshot: EditorHistorySnapshot) {
        titleValue = TextFieldValue(
            text = snapshot.title,
            selection = TextRange(
                snapshot.titleSelectionStart.coerceIn(0, snapshot.title.length),
                snapshot.titleSelectionEnd.coerceIn(0, snapshot.title.length)
            )
        )
        subtitleValue = TextFieldValue(
            text = snapshot.subtitle,
            selection = TextRange(
                snapshot.subtitleSelectionStart.coerceIn(0, snapshot.subtitle.length),
                snapshot.subtitleSelectionEnd.coerceIn(0, snapshot.subtitle.length)
            )
        )
        bodyDoc = snapshot.body
        bodyValue = rebuildBodyField(
            doc = snapshot.body,
            selection = TextRange(snapshot.bodySelectionStart, snapshot.bodySelectionEnd)
        )
        activeField = EditorFieldId.entries.firstOrNull { it.name == snapshot.activeFieldKey }
            ?: EditorFieldId.BODY
        activeTypingStyles = emptySet()
        syncHistoryFlags()
        editGeneration++
    }

    // Sync external Room edits (e.g., notification checklist check/uncheck) back into live editor
    LaunchedEffect(observedActiveNote?.note?.contentRich, observedActiveNote?.note?.updatedAt) {
        val externalNote = observedActiveNote?.note ?: return@LaunchedEffect
        if (!hasHydratedDraft || externalNote.id != loadedNoteId) return@LaunchedEffect
        val externalDoc = externalNote.toRichDocument()
        if (externalDoc != bodyDoc && lastSavedSignature?.third != externalDoc) {
            bodyDoc = externalDoc
            bodyValue = rebuildBodyField(
                doc = externalDoc,
                selection = bodyValue.selection
            )
            lastSavedSignature = Triple(titleValue.text, subtitleValue.text, externalDoc)
            autosaveStatus = AutosaveStatus.SAVED
        }
    }

    // Hydrate saved note from Room
    LaunchedEffect(notesRepository, activeNoteId) {
        if (notesRepository != null) {
            val targetId = activeNoteId ?: return@LaunchedEffect

            val prevId = loadedNoteId
            if (prevId != null && prevId != targetId && hasHydratedDraft) {
                val curSig = Triple(titleValue.text, subtitleValue.text, bodyDoc)
                if (curSig != lastSavedSignature) {
                    notesRepository.saveNoteContent(
                        noteId = prevId,
                        title = titleValue.text,
                        subtitle = subtitleValue.text,
                        body = bodyDoc,
                        cursorPosition = bodyValue.selection.end
                    )
                } else {
                    notesRepository.updateCursorPosition(prevId, bodyValue.selection.end)
                }
            }

            if (loadedNoteId != targetId) {
                val hydrated = notesRepository.getNoteWithRelations(targetId)?.note
                if (hydrated != null) {
                    val doc = hydrated.toRichDocument()
                    val restoredCursor = hydrated.cursorPosition.coerceIn(0, doc.text.length)
                    titleValue = TextFieldValue(hydrated.title, TextRange(hydrated.title.length))
                    subtitleValue = TextFieldValue(hydrated.subtitle, TextRange(hydrated.subtitle.length))
                    bodyDoc = doc
                    bodyValue = rebuildBodyField(doc, TextRange(restoredCursor))
                    activeField = EditorFieldId.BODY
                    activeTypingStyles = emptySet()
                    undoRedoManager.clear()
                    syncHistoryFlags()
                    lastLineByField.clear()
                    lastEnterFeedGeneration = -1
                    loadedNoteId = hydrated.id
                    lastSavedSignature = Triple(hydrated.title, hydrated.subtitle, doc)
                    autosaveStatus = AutosaveStatus.SAVED
                    hasHydratedDraft = true
                    scrollState.scrollTo(0)
                    editGeneration++
                }
            }
        }
    }

    // Re-apply theme, ink colors, and in-note search highlights cleanly when changed
    LaunchedEffect(paperColors, inNoteSearchMatches, clampedSearchMatchIndex) {
        bodyValue = rebuildBodyField(
            doc = bodyDoc,
            selection = bodyValue.selection,
            composition = bodyValue.composition
        )
    }

    // Debounced 400ms Room autosave with subtle save tick sound
    LaunchedEffect(hasHydratedDraft, loadedNoteId, titleValue.text, subtitleValue.text, bodyDoc) {
        if (!hasHydratedDraft) return@LaunchedEffect
        val currentSig = Triple(titleValue.text, subtitleValue.text, bodyDoc)
        if (notesRepository != null) {
            val noteId = loadedNoteId ?: return@LaunchedEffect
            if (currentSig == lastSavedSignature) return@LaunchedEffect
            autosaveStatus = AutosaveStatus.SAVING
            delay(400L)
            notesRepository.saveNoteContent(
                noteId = noteId,
                title = titleValue.text,
                subtitle = subtitleValue.text,
                body = bodyDoc,
                cursorPosition = bodyValue.selection.end
            )
            lastSavedSignature = currentSig
            autosaveStatus = AutosaveStatus.SAVED
            minimalAutosavePulseToken++
            soundEngine?.playKeystroke(TypewriterSoundType.SAVE_TICK)
        }
    }

    // Persist cursor position cleanly across reopens even without text edits
    LaunchedEffect(hasHydratedDraft, loadedNoteId, bodyValue.selection.end) {
        if (notesRepository != null && hasHydratedDraft) {
            val noteId = loadedNoteId ?: return@LaunchedEffect
            delay(450L)
            notesRepository.updateCursorPosition(noteId, bodyValue.selection.end)
        }
    }

    // Immediate lifecycle-safe flush on ON_PAUSE / ON_STOP
    val latestFlushNoteId by rememberUpdatedState(loadedNoteId)
    val latestFlushTitle by rememberUpdatedState(titleValue.text)
    val latestFlushSubtitle by rememberUpdatedState(subtitleValue.text)
    val latestFlushDoc by rememberUpdatedState(bodyDoc)
    val latestFlushCursor by rememberUpdatedState(bodyValue.selection.end)
    val latestFlushReady by rememberUpdatedState(hasHydratedDraft)

    DisposableEffect(lifecycleOwner, notesRepository) {
        val observer = LifecycleEventObserver { _, event ->
            if ((event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) &&
                notesRepository != null &&
                latestFlushReady
            ) {
                val noteId = latestFlushNoteId ?: return@LifecycleEventObserver
                val t = latestFlushTitle
                val s = latestFlushSubtitle
                val d = latestFlushDoc
                val c = latestFlushCursor
                effectivePersistScope.launch {
                    notesRepository.saveNoteContent(
                        noteId = noteId,
                        title = t,
                        subtitle = s,
                        body = d,
                        cursorPosition = c
                    )
                    notesRepository.setActiveNoteId(noteId)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var titleLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var subtitleLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var bodyLayout by remember { mutableStateOf<TextLayoutResult?>(null) }

    var stageCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var paperCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var paperContentCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var contentColumnCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var deckCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var deckSize by remember { mutableStateOf(IntSize.Zero) }
    var paperContentHeightPx by remember { mutableIntStateOf(0) }
    var stageMaxHeightPx by remember { mutableIntStateOf(0) }
    var titleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var subtitleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var bodyCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    var titleFocused by remember { mutableStateOf(false) }
    var subtitleFocused by remember { mutableStateOf(false) }
    var bodyFocused by remember { mutableStateOf(false) }
    val paperTopCaretPadPx = with(density) { 26.dp.toPx() }
    val paperBottomReservePx = with(density) { 24.dp.toPx() }
    val fallbackMarginXPx = with(density) { 24.dp.toPx() }

    fun handlePlainFieldChange(
        fieldId: EditorFieldId,
        previousValue: TextFieldValue,
        newValue: TextFieldValue
    ): TextFieldValue {
        val inputEvent = CaretTracker.classifyInputEvent(previousValue, newValue)
        if (inputEvent != TypewriterInputEvent.NONE) {
            val prevSnapshot = captureSnapshot()
            val typedChar = CaretTracker.extractCommittedChar(previousValue, newValue)
            physicsEngine.triggerMechanicalInputEvent(inputEvent, typedChar = typedChar)
            TypewriterSoundInputClassifier.classifyCommittedEdit(previousValue, newValue)?.let { sound ->
                soundEngine?.playKeystroke(sound)
            }
            if (inputEvent == TypewriterInputEvent.ENTER) {
                lastEnterFeedGeneration = editGeneration + 1
                minimalCarriageReturnToken++
            }
            if (inputEvent != TypewriterInputEvent.BULK_PASTE) {
                minimalStrikeToken++
            }

            val nextSnapshot = when (fieldId) {
                EditorFieldId.TITLE -> prevSnapshot.copy(
                    title = newValue.text,
                    titleSelectionStart = newValue.selection.start,
                    titleSelectionEnd = newValue.selection.end,
                    activeFieldKey = fieldId.name
                )
                EditorFieldId.SUBTITLE -> prevSnapshot.copy(
                    subtitle = newValue.text,
                    subtitleSelectionStart = newValue.selection.start,
                    subtitleSelectionEnd = newValue.selection.end,
                    activeFieldKey = fieldId.name
                )
                EditorFieldId.BODY -> prevSnapshot
            }
            undoRedoManager.recordChange(prevSnapshot, nextSnapshot)
            syncHistoryFlags()
        }
        editGeneration++
        return newValue
    }

    fun handleBodyChange(incomingValue: TextFieldValue) {
        val prevSnapshot = captureSnapshot()
        val prevText = bodyDoc.text
        val inputEvent = CaretTracker.classifyInputEvent(bodyValue, incomingValue)
        val soundType = TypewriterSoundInputClassifier.classifyCommittedEdit(bodyValue, incomingValue)

        val result = RichTextController.applyTextEdit(
            currentDoc = bodyDoc,
            previousSelection = bodyValue.selection,
            incomingValue = incomingValue,
            activeTypingStyles = activeTypingStyles
        )
        val didTextChange = prevText != result.document.text
        if (didTextChange) {
            val effectiveEvent = if (inputEvent == TypewriterInputEvent.NONE) {
                if (result.document.text.length < prevText.length) {
                    TypewriterInputEvent.BACKSPACE
                } else {
                    TypewriterInputEvent.CHAR_INSERT
                }
            } else {
                inputEvent
            }
            val typedChar = CaretTracker.extractCommittedChar(bodyValue, incomingValue)
            physicsEngine.triggerMechanicalInputEvent(effectiveEvent, typedChar = typedChar)
            soundType?.let { soundEngine?.playKeystroke(it) }
            if (effectiveEvent == TypewriterInputEvent.ENTER) {
                lastEnterFeedGeneration = editGeneration + 1
                minimalCarriageReturnToken++
            }
            if (effectiveEvent != TypewriterInputEvent.BULK_PASTE) {
                minimalStrikeToken++
            }

            val nextSnapshot = prevSnapshot.copy(
                body = result.document,
                bodySelectionStart = result.selection.start,
                bodySelectionEnd = result.selection.end,
                activeFieldKey = EditorFieldId.BODY.name
            )
            undoRedoManager.recordChange(
                previous = prevSnapshot,
                next = nextSnapshot,
                forceCommit = !result.preserveComposition || abs(result.document.text.length - prevText.length) > 3
            )
            syncHistoryFlags()
        }
        bodyDoc = result.document
        bodyValue = rebuildBodyField(
            doc = result.document,
            selection = result.selection,
            composition = if (result.preserveComposition) incomingValue.composition else null
        )
        editGeneration++
    }

    fun commitRichBodyMutation(
        newDoc: RichDocumentData,
        newSelection: TextRange,
        triggerFeedback: Boolean = true
    ) {
        val prevSnapshot = captureSnapshot()
        if (newDoc != bodyDoc) {
            val nextSnapshot = prevSnapshot.copy(
                body = newDoc,
                bodySelectionStart = newSelection.start,
                bodySelectionEnd = newSelection.end,
                activeFieldKey = EditorFieldId.BODY.name
            )
            undoRedoManager.recordChange(prevSnapshot, nextSnapshot, forceCommit = true)
            syncHistoryFlags()
            if (triggerFeedback) {
                physicsEngine.triggerKeystrokeRecoil(isDelete = newDoc.text.length < bodyDoc.text.length)
                soundEngine?.playKeystroke(TypewriterSoundType.KEY_CLICK)
            }
        }
        bodyDoc = newDoc
        bodyValue = rebuildBodyField(newDoc, newSelection)
        editGeneration++
    }

    val activeValue = when (activeField) {
        EditorFieldId.TITLE -> titleValue
        EditorFieldId.SUBTITLE -> subtitleValue
        EditorFieldId.BODY -> bodyValue
    }
    val activeLayout = when (activeField) {
        EditorFieldId.TITLE -> titleLayout
        EditorFieldId.SUBTITLE -> subtitleLayout
        EditorFieldId.BODY -> bodyLayout
    }
    val activeCoords = when (activeField) {
        EditorFieldId.TITLE -> titleCoords
        EditorFieldId.SUBTITLE -> subtitleCoords
        EditorFieldId.BODY -> bodyCoords
    }

    // Track real caret coordinates inside the physical paper sheet so the horizontal rail and
    // carriage stay mounted directly beneath the active typing line.
    LaunchedEffect(
        activeField,
        activeValue.selection,
        activeValue.text.length,
        activeLayout,
        activeCoords,
        contentColumnCoords,
        paperContentCoords,
        paperSize.height,
        stageMaxHeightPx,
        editGeneration,
        studioPreferences.minimalMode
    ) {
        val layout = activeLayout ?: return@LaunchedEffect
        if (layout.layoutInput.text.text != activeValue.text) return@LaunchedEffect
        val fCoords = activeCoords ?: return@LaunchedEffect
        if (!fCoords.isAttached) return@LaunchedEffect

        val didEditOccur = editGeneration != lastTrackedEditGeneration
        lastTrackedEditGeneration = editGeneration

        val lineIdx = CaretTracker.resolveLineIndex(layout, activeValue.selection.end)
        val prevLine = lastLineByField[activeField]
        val wrappedOrReturned = didEditOccur && prevLine != null && lineIdx > prevLine
        lastLineByField[activeField] = lineIdx

        if (wrappedOrReturned && lastEnterFeedGeneration != editGeneration) {
            physicsEngine.triggerPaperFeedPulse(lineStepFraction = 0.85f)
            soundEngine?.playPaperFeed()
            if (studioPreferences.minimalMode) {
                minimalCarriageReturnToken++
                soundEngine?.playCarriageMovement()
            }
        }

        val rect = CaretTracker.resolveCursorRect(layout, activeValue.selection.end)
        val colCoords = contentColumnCoords
        if (studioPreferences.minimalMode) {
            if (colCoords != null && colCoords.isAttached) {
                val topInCol = colCoords.localPositionOf(fCoords, Offset(rect.left, rect.top)).y
                val botInCol = colCoords.localPositionOf(fCoords, Offset(rect.left, rect.bottom))
                minimalCaretXInContent = botInCol.x
                minimalCaretTopInContent = topInCol
                minimalCaretBottomInContent = botInCol.y
                minimalCaretLineHeightPx = rect.height
                minimalHasValidCaretLayout = true
            }
            return@LaunchedEffect
        }

        val pCoords = paperContentCoords ?: paperCoords ?: return@LaunchedEffect
        if (!pCoords.isAttached || paperSize.height <= 0) return@LaunchedEffect

        val caretTopInPaper = pCoords.localPositionOf(fCoords, Offset(rect.left, rect.top)).y
        val caretBottomPosInPaper = pCoords.localPositionOf(fCoords, Offset(rect.left, rect.bottom))

        val isImeOrLayoutResize = lastStageMaxHeightPx != 0 && stageMaxHeightPx != lastStageMaxHeightPx
        if (stageMaxHeightPx > 0) {
            lastStageMaxHeightPx = stageMaxHeightPx
        }

        val rawScrollDelta = TypewriterStudioCoordinates.computeSafePaperScrollDelta(
            caretTopInPaperY = caretTopInPaper,
            caretBottomInPaperY = caretBottomPosInPaper.y,
            paperViewportHeightPx = paperSize.height.toFloat(),
            topPadPx = paperTopCaretPadPx,
            bottomReservePx = paperBottomReservePx
        )
        val targetScroll = (scrollState.value + rawScrollDelta).roundToInt().coerceIn(0, scrollState.maxValue)
        val actualScrollDelta = (targetScroll - scrollState.value).toFloat()

        val targetX = caretBottomPosInPaper.x.coerceIn(
            fallbackMarginXPx,
            (paperSize.width.toFloat() - fallbackMarginXPx).coerceAtLeast(fallbackMarginXPx)
        )
        val minLineY = with(density) { 18.dp.toPx() }
        val maxLineY = (paperSize.height - with(density) { 18.dp.toPx() }).coerceAtLeast(minLineY)
        val caretBottomVisibleY = (caretBottomPosInPaper.y - actualScrollDelta)
            .coerceIn(minLineY, paperSize.height.toFloat().coerceAtLeast(minLineY))
        val targetLineY = ((caretBottomPosInPaper.y - actualScrollDelta) - rect.height * 0.45f)
            .coerceIn(minLineY, maxLineY)

        physicsEngine.updateCaretTarget(
            targetX = targetX,
            targetY = targetLineY,
            isLineWrapOrReturn = wrappedOrReturned,
            paperWidthPx = paperSize.width.toFloat()
        )
        physicsEngine.updateVisualCaret(
            targetX = targetX,
            targetY = caretBottomVisibleY,
            lineHeightPx = rect.height,
            instant = isImeOrLayoutResize
        )

        if (abs(rawScrollDelta) > 2f && targetScroll != scrollState.value) {
            if (isImeOrLayoutResize) {
                scrollState.scrollTo(targetScroll)
            } else {
                scrollState.animateScrollTo(targetScroll)
            }
        }
    }

    // Keep paper lighting and horizontal carriage synced during manual finger scrolling
    LaunchedEffect(scrollState.value) {
        if (studioPreferences.minimalMode) return@LaunchedEffect
        if (!scrollState.isScrollInProgress) return@LaunchedEffect
        val layout = activeLayout ?: return@LaunchedEffect
        if (layout.layoutInput.text.text != activeValue.text) return@LaunchedEffect
        val fCoords = activeCoords ?: return@LaunchedEffect
        val pCoords = paperContentCoords ?: paperCoords ?: return@LaunchedEffect
        if (!fCoords.isAttached || !pCoords.isAttached || paperSize.height <= 0) return@LaunchedEffect

        val rect = CaretTracker.resolveCursorRect(layout, activeValue.selection.end)
        val caretBottomPosInPaper = pCoords.localPositionOf(fCoords, Offset(rect.left, rect.bottom))
        val targetX = caretBottomPosInPaper.x.coerceIn(
            fallbackMarginXPx,
            (paperSize.width.toFloat() - fallbackMarginXPx).coerceAtLeast(fallbackMarginXPx)
        )

        val minLineY = with(density) { 18.dp.toPx() }
        val maxLineY = (paperSize.height - with(density) { 18.dp.toPx() }).coerceAtLeast(minLineY)
        val caretBottomVisibleY = caretBottomPosInPaper.y
            .coerceIn(minLineY, paperSize.height.toFloat().coerceAtLeast(minLineY))
        val targetLineY = (caretBottomPosInPaper.y - rect.height * 0.45f).coerceIn(minLineY, maxLineY)
        physicsEngine.updateCaretTarget(
            targetX = targetX,
            targetY = targetLineY,
            isLineWrapOrReturn = false,
            paperWidthPx = paperSize.width.toFloat()
        )
        physicsEngine.updateVisualCaret(
            targetX = targetX,
            targetY = caretBottomVisibleY,
            lineHeightPx = rect.height,
            instant = true
        )
    }

    LaunchedEffect(activeValue.selection) {
        onSelectionActiveChange(!activeValue.selection.collapsed)
    }

    LaunchedEffect(scrollState.isScrollInProgress) {
        onVerticalScrollActiveChange(scrollState.isScrollInProgress)
    }

    val writingStats = remember(titleValue.text, subtitleValue.text, bodyDoc.text) {
        WritingStats.analyze(
            title = titleValue.text,
            subtitle = subtitleValue.text,
            body = bodyDoc.text
        )
    }
    val wordCount = writingStats.wordCount
    val charCount = writingStats.charCount

    LaunchedEffect(clampedSearchMatchIndex, inNoteSearchMatches, bodyLayout) {
        if (clampedSearchMatchIndex in inNoteSearchMatches.indices && bodyLayout != null) {
            val targetOffset = inNoteSearchMatches[clampedSearchMatchIndex].first.coerceIn(0, bodyDoc.text.length)
            val rect = CaretTracker.resolveCursorRect(bodyLayout!!, targetOffset)
            val desiredY = (rect.top - 48f).roundToInt().coerceIn(0, scrollState.maxValue)
            scrollState.animateScrollTo(desiredY)
        }
    }

    val inkShadow = remember(paperColors.paperInkPrimary) {
        Shadow(
            color = paperColors.paperInkPrimary.copy(alpha = 0.09f),
            offset = Offset(0.35f, 0.55f),
            blurRadius = 0.7f
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (hostedInPager) {
                    Modifier
                } else {
                    Modifier.background(
                        brush = Brush.verticalGradient(
                            colors = listOf(colors.backgroundPrimary, colors.backgroundSecondary)
                        )
                    )
                }
            )
            .then(if (hostedInPager) Modifier else Modifier.safeDrawingPadding())
    ) {
        val machineDeckHeight = TypewriterStudioCoordinates.computeMachineDeckHeight(maxHeight)

        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            if (!studioPreferences.minimalMode) {
                // Subtle two-row status & studio strip above the physical paper sheet (no borders)
                Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (autosaveStatus != AutosaveStatus.IDLE) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (autosaveStatus == AutosaveStatus.SAVING) {
                                            colors.capsuleAccent
                                        } else {
                                            colors.inkMuted.copy(alpha = 0.7f)
                                        }
                                    )
                            )
                            BasicText(
                                text = autosaveStatus.label,
                                style = typography.controlLabel.copy(
                                    color = if (autosaveStatus == AutosaveStatus.SAVING) {
                                        colors.capsuleAccent
                                    } else {
                                        colors.inkMuted
                                    }
                                )
                            )
                        }
                        val fmtInteraction = remember { MutableInteractionSource() }
                        BasicText(
                            text = if (isFormattingToolbarVisible) "FMT" else "CLEAN",
                            style = typography.controlLabel.copy(
                                color = if (isFormattingToolbarVisible) colors.inkSecondary else colors.capsuleAccent
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable(
                                    interactionSource = fmtInteraction,
                                    indication = null,
                                    role = Role.Switch,
                                    onClick = { isFormattingToolbarVisible = !isFormattingToolbarVisible }
                                )
                                .padding(horizontal = 4.dp, vertical = 3.dp)
                        )
                        if (notesRepository != null && loadedNoteId != null) {
                            val pinInteraction = remember { MutableInteractionSource() }
                            BasicText(
                                text = if (isCurrentNoteNotificationPinned) "TRAY·ON" else "PIN·TRAY",
                                style = typography.controlLabel.copy(
                                    color = if (isCurrentNoteNotificationPinned) colors.capsuleAccent else colors.inkMuted
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .clickable(
                                        interactionSource = pinInteraction,
                                        indication = null,
                                        role = Role.Switch,
                                        onClick = {
                                            val id = loadedNoteId ?: return@clickable
                                            scope.launch { notesRepository.toggleNotificationPin(id) }
                                        }
                                    )
                                    .padding(horizontal = 4.dp, vertical = 3.dp)
                            )
                        }
                        if (notesRepository != null) {
                            val newNoteInteraction = remember { MutableInteractionSource() }
                            BasicText(
                                text = "+ NEW",
                                style = typography.controlLabel.copy(
                                    color = colors.inkSecondary
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .clickable(
                                        interactionSource = newNoteInteraction,
                                        indication = null,
                                        role = Role.Button,
                                        onClick = {
                                            scope.launch {
                                                val curId = loadedNoteId
                                                if (curId != null) {
                                                    val curSig = Triple(titleValue.text, subtitleValue.text, bodyDoc)
                                                    if (curSig != lastSavedSignature) {
                                                        autosaveStatus = AutosaveStatus.SAVING
                                                        notesRepository.saveNoteContent(
                                                            noteId = curId,
                                                            title = titleValue.text,
                                                            subtitle = subtitleValue.text,
                                                            body = bodyDoc,
                                                            cursorPosition = bodyValue.selection.end
                                                        )
                                                        lastSavedSignature = curSig
                                                    }
                                                }
                                                val freshId = notesRepository.createBlankNote(
                                                    defaultCategoryId = studioPreferences.defaultCategoryId
                                                )
                                                soundEngine?.playKeystroke(TypewriterSoundType.SAVE_TICK)
                                                autosaveStatus = AutosaveStatus.SAVED
                                                if (onNoteCreated != null) {
                                                    onNoteCreated(freshId)
                                                } else {
                                                    titleValue = TextFieldValue("")
                                                    subtitleValue = TextFieldValue("")
                                                    bodyDoc = RichDocumentData()
                                                    bodyValue = rebuildBodyField(RichDocumentData(), TextRange.Zero)
                                                    activeField = EditorFieldId.BODY
                                                    activeTypingStyles = emptySet()
                                                    undoRedoManager.clear()
                                                    syncHistoryFlags()
                                                    lastLineByField.clear()
                                                    lastEnterFeedGeneration = -1
                                                    loadedNoteId = freshId
                                                    lastSavedSignature = Triple("", "", RichDocumentData())
                                                    hasHydratedDraft = true
                                                    scrollState.scrollTo(0)
                                                    editGeneration++
                                                }
                                            }
                                        }
                                    )
                                    .padding(horizontal = 4.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val statsInteraction = remember { MutableInteractionSource() }
                        BasicText(
                            text = "$wordCount W · $charCount C · ${writingStats.readingTimeLabel}",
                            style = typography.numericValue.copy(color = colors.inkSecondary),
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable(
                                    interactionSource = statsInteraction,
                                    indication = null,
                                    role = Role.Button,
                                    onClick = { isNoteStatsVisible = true }
                                )
                                .semantics { contentDescription = "View note writing stats" }
                                .padding(horizontal = 4.dp, vertical = 3.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (notesRepository != null) {
                            val tplInteraction = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(colors.controlSurface)
                                    .clickable(
                                        interactionSource = tplInteraction,
                                        indication = null,
                                        role = Role.Button,
                                        onClick = { isTemplatePickerVisible = true }
                                    )
                                    .semantics { contentDescription = "New note from template" },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Description,
                                    contentDescription = null,
                                    tint = colors.onControlSurface,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }

                        if (notesRepository != null && loadedNoteId != null) {
                            val favInteraction = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isCurrentNoteFavourite) colors.controlSelectedSurface else colors.controlSurface
                                    )
                                    .clickable(
                                        interactionSource = favInteraction,
                                        indication = null,
                                        role = Role.Switch,
                                        onClick = {
                                            val id = loadedNoteId ?: return@clickable
                                            scope.launch { notesRepository.toggleFavourite(id) }
                                        }
                                    )
                                    .semantics {
                                        contentDescription = if (isCurrentNoteFavourite) {
                                            "Remove note from favourites"
                                        } else {
                                            "Mark note as favourite"
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isCurrentNoteFavourite) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                                    contentDescription = null,
                                    tint = if (isCurrentNoteFavourite) colors.capsuleAccent else colors.onControlSurface,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }

                        val searchInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isInNoteSearchOpen) colors.controlSelectedSurface else colors.controlSurface
                                )
                                .clickable(
                                    interactionSource = searchInteraction,
                                    indication = null,
                                    role = Role.Switch,
                                    onClick = {
                                        isInNoteSearchOpen = !isInNoteSearchOpen
                                        if (!isInNoteSearchOpen) {
                                            inNoteSearchQuery = ""
                                            activeSearchMatchIndex = 0
                                        }
                                    }
                                )
                                .semantics { contentDescription = "Search inside note" },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = if (isInNoteSearchOpen) colors.onSelectedControlSurface else colors.onControlSurface,
                                modifier = Modifier.size(13.dp)
                            )
                        }

                        val signInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(colors.controlSurface)
                                .clickable(
                                    interactionSource = signInteraction,
                                    indication = null,
                                    role = Role.Button,
                                    onClick = { isSignaturePadVisible = true }
                                )
                                .semantics { contentDescription = "Open signature pad" },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Draw,
                                contentDescription = null,
                                tint = colors.onControlSurface,
                                modifier = Modifier.size(13.dp)
                            )
                        }

                        val gardenInteraction = remember { MutableInteractionSource() }
                        val isGardenActive = activeGardenMode != GardenMode.OFF
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(if (isGardenActive) colors.controlSelectedSurface else colors.controlSurface)
                                .clickable(
                                    interactionSource = gardenInteraction,
                                    indication = null,
                                    role = Role.Button,
                                    onClick = { isGardenSheetVisible = true }
                                )
                                .semantics { contentDescription = "Open Type Garden studio" },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFlorist,
                                contentDescription = null,
                                tint = if (isGardenActive) colors.onSelectedControlSurface else colors.onControlSurface,
                                modifier = Modifier.size(13.dp)
                            )
                        }

                        val envelopeInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(colors.controlSurface)
                                .clickable(
                                    interactionSource = envelopeInteraction,
                                    indication = null,
                                    role = Role.Button,
                                    onClick = {
                                        val selectedBody = StoryCardConfig.resolveQuoteSelection(
                                            fullBodyText = bodyDoc.text,
                                            selectionStart = bodyValue.selection.start,
                                            selectionEnd = bodyValue.selection.end
                                        )
                                        envelopeConfig = EnvelopeConfig(
                                            paperStyleId = studioPreferences.paperStyleId,
                                            fontPresetId = studioPreferences.fontPresetId,
                                            inkColorId = studioPreferences.inkColorId,
                                            title = titleValue.text,
                                            messageText = selectedBody
                                        )
                                    }
                                )
                                .semantics { contentDescription = "Send as Envelope" },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mail,
                                contentDescription = null,
                                tint = colors.onControlSurface,
                                modifier = Modifier.size(13.dp)
                            )
                        }

                        val printInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(colors.controlSurface)
                                .clickable(
                                    interactionSource = printInteraction,
                                    indication = null,
                                    role = Role.Button,
                                    onClick = {
                                        printStudioConfig = PrintStudioConfig(
                                            paperStyleId = studioPreferences.paperStyleId,
                                            fontPresetId = studioPreferences.fontPresetId,
                                            inkColorId = studioPreferences.inkColorId,
                                            title = titleValue.text,
                                            subtitle = subtitleValue.text,
                                            bodyText = bodyDoc.text,
                                            timestampMillis = observedActiveNote?.note?.updatedAt
                                                ?: System.currentTimeMillis()
                                        )
                                    }
                                )
                                .semantics { contentDescription = "Print or export PDF" },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Print,
                                contentDescription = null,
                                tint = colors.onControlSurface,
                                modifier = Modifier.size(13.dp)
                            )
                        }

                        val cardInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(colors.controlSurface)
                                .clickable(
                                    interactionSource = cardInteraction,
                                    indication = null,
                                    role = Role.Button,
                                    onClick = {
                                        val quote = StoryCardConfig.resolveQuoteSelection(
                                            fullBodyText = bodyDoc.text,
                                            selectionStart = bodyValue.selection.start,
                                            selectionEnd = bodyValue.selection.end
                                        )
                                        storyCardConfig = StoryCardConfig(
                                            paperStyleId = studioPreferences.paperStyleId,
                                            fontPresetId = studioPreferences.fontPresetId,
                                            inkColorId = studioPreferences.inkColorId,
                                            title = titleValue.text,
                                            quoteText = quote,
                                            subtitle = subtitleValue.text,
                                            dateStampEpochMs = observedActiveNote?.note?.updatedAt
                                                ?: System.currentTimeMillis()
                                        )
                                    }
                                )
                                .semantics { contentDescription = "Create Story Card" },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Style,
                                contentDescription = null,
                                tint = colors.onControlSurface,
                                modifier = Modifier.size(13.dp)
                            )
                        }

                        val isTorchOn = localSettings.isTorchEnabledFor(colors.isDark)
                        val torchInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(if (isTorchOn) colors.controlSelectedSurface else colors.controlSurface)
                                .clickable(
                                    interactionSource = torchInteraction,
                                    indication = null,
                                    role = Role.Switch,
                                    onClick = {
                                        val next = !isTorchOn
                                        localSettings = localSettings.withTorchEnabledFor(colors.isDark, next)
                                        scope.launch {
                                            controlsDataStore.saveTorchLightEnabled(colors.isDark, next)
                                        }
                                    }
                                )
                                .semantics {
                                    contentDescription = if (isTorchOn) "Turn torch light off" else "Turn torch light on"
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isTorchOn) Icons.Rounded.Lightbulb else Icons.Outlined.Lightbulb,
                                contentDescription = null,
                                tint = if (isTorchOn) colors.capsuleAccent else colors.inkMuted,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }

                if (isInNoteSearchOpen) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(9.dp))
                            .background(colors.surfaceInset)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = colors.inkSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        BasicTextField(
                            value = inNoteSearchQuery,
                            onValueChange = {
                                inNoteSearchQuery = it
                                activeSearchMatchIndex = 0
                            },
                            textStyle = typography.body.copy(color = colors.inkPrimary),
                            cursorBrush = SolidColor(colors.caretColor),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            decorationBox = { inner ->
                                if (inNoteSearchQuery.isEmpty()) {
                                    BasicText(
                                        text = "Find in note...",
                                        style = typography.metadata.copy(color = colors.inkMuted)
                                    )
                                }
                                inner()
                            }
                        )
                        if (inNoteSearchQuery.isNotEmpty()) {
                            BasicText(
                                text = if (inNoteSearchMatches.isEmpty()) {
                                    "0/0"
                                } else {
                                    "${clampedSearchMatchIndex + 1}/${inNoteSearchMatches.size}"
                                },
                                style = typography.numericValue.copy(color = colors.capsuleAccent)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .clickable(enabled = inNoteSearchMatches.isNotEmpty(), role = Role.Button) {
                                    activeSearchMatchIndex = InNoteSearchEngine.previousMatchIndex(
                                        clampedSearchMatchIndex,
                                        inNoteSearchMatches.size
                                    )
                                }
                                .semantics { contentDescription = "Previous search match" },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowUp,
                                contentDescription = null,
                                tint = if (inNoteSearchMatches.isNotEmpty()) colors.inkPrimary else colors.inkMuted,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .clickable(enabled = inNoteSearchMatches.isNotEmpty(), role = Role.Button) {
                                    activeSearchMatchIndex = InNoteSearchEngine.nextMatchIndex(
                                        clampedSearchMatchIndex,
                                        inNoteSearchMatches.size
                                    )
                                }
                                .semantics { contentDescription = "Next search match" },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = if (inNoteSearchMatches.isNotEmpty()) colors.inkPrimary else colors.inkMuted,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Button) {
                                    isInNoteSearchOpen = false
                                    inNoteSearchQuery = ""
                                    activeSearchMatchIndex = 0
                                }
                                .semantics { contentDescription = "Close in-note search" },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                tint = colors.inkSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
            }

            val latestAnyFocused by rememberUpdatedState(titleFocused || subtitleFocused || bodyFocused)
            val paperTapFocusModifier = Modifier.pointerInput(viewConfiguration) {
                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial
                    )
                    val downPos = down.position
                    val downTime = down.uptimeMillis
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            val movedDist = (change.position - downPos).getDistance()
                            val elapsed = change.uptimeMillis - downTime
                            if (movedDist < viewConfiguration.touchSlop && elapsed < 360L) {
                                // Ensure tapping empty/lower paper area cleanly brings up IME without leaking
                                if (!latestAnyFocused) {
                                    bodyFocusRequester.requestFocus()
                                }
                                keyboardController?.show()
                            }
                            break
                        }
                    }
                }
            }

            val selectionColors = remember(colors.caretColor, colors.inkSelectionBackground) {
                TextSelectionColors(
                    handleColor = colors.caretColor,
                    backgroundColor = colors.inkSelectionBackground
                )
            }
            val latestBodyDoc by rememberUpdatedState(bodyDoc)
            val latestBodyValue by rememberUpdatedState(bodyValue)
            val latestBodyLayout by rememberUpdatedState(bodyLayout)
            val checklistTapModifier = Modifier.pointerInput(viewConfiguration) {
                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial
                    )
                    val downPos = down.position
                    val downTime = down.uptimeMillis
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            val movedDist = (change.position - downPos).getDistance()
                            val elapsed = change.uptimeMillis - downTime
                            val layout = latestBodyLayout
                            if (movedDist < viewConfiguration.touchSlop && elapsed < 320L && layout != null) {
                                val tappedOffset = layout.getOffsetForPosition(change.position)
                                val doc = latestBodyDoc
                                if (RichTextController.isOffsetOnChecklistCheckbox(doc.text, tappedOffset)) {
                                    val toggled = RichTextController.toggleChecklistAtOffset(
                                        doc = doc,
                                        offset = tappedOffset,
                                        currentSelection = latestBodyValue.selection
                                    )
                                    if (toggled != null) {
                                        change.consume()
                                        commitRichBodyMutation(
                                            newDoc = toggled.document,
                                            newSelection = toggled.selection
                                        )
                                    }
                                }
                            }
                            break
                        }
                    }
                }
            }

            val contentPaddingH = when (activePaperStyle.patternType) {
                PaperPatternType.STAMP_STITCHED,
                PaperPatternType.POSTAGE_DARK_EDGE,
                PaperPatternType.COLLAGE_JOURNAL,
                PaperPatternType.DISTRESSED_PARCHMENT -> 24.dp
                else -> 22.dp
            }
            val contentPaddingV = when (activePaperStyle.patternType) {
                PaperPatternType.STAMP_STITCHED,
                PaperPatternType.POSTAGE_DARK_EDGE,
                PaperPatternType.COLLAGE_JOURNAL -> 18.dp
                else -> 14.dp
            }
            val isTypingAnimActive = studioPreferences.typingAnimationEnabled && !studioPreferences.reducedMotion
            val paperFieldsContent: @Composable () -> Unit = {
                CompositionLocalProvider(LocalTextSelectionColors provides selectionColors) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { contentColumnCoords = it }
                            .onSizeChanged { paperContentHeightPx = it.height }
                            .padding(horizontal = contentPaddingH, vertical = contentPaddingV),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EditorialTextField(
                            value = titleValue,
                            onValueChange = { next ->
                                titleValue = handlePlainFieldChange(
                                    fieldId = EditorFieldId.TITLE,
                                    previousValue = titleValue,
                                    newValue = next
                                )
                            },
                            placeholder = "Write a love note?",
                            textStyle = typography.title.copy(
                                color = paperColors.paperInkPrimary,
                                shadow = inkShadow
                            ),
                            placeholderColor = paperColors.paperInkMuted,
                            imeAction = ImeAction.Next,
                            keyboardActions = KeyboardActions(
                                onNext = { subtitleFocusRequester.requestFocus() }
                            ),
                            typingAnimationEnabled = isTypingAnimActive,
                            paperRevealTint = activePaperStyle.paperPrimary,
                            liquidCursorColor = colors.caretColor,
                            onLayout = { titleLayout = it },
                            onPositioned = { titleCoords = it },
                            onFocusedChange = { focused ->
                                titleFocused = focused
                                if (focused) activeField = EditorFieldId.TITLE
                            }
                        )

                        EditorialTextField(
                            value = subtitleValue,
                            onValueChange = { next ->
                                subtitleValue = handlePlainFieldChange(
                                    fieldId = EditorFieldId.SUBTITLE,
                                    previousValue = subtitleValue,
                                    newValue = next
                                )
                            },
                            placeholder = "Optional subtitle...",
                            textStyle = typography.subtitle.copy(
                                color = paperColors.paperInkSecondary,
                                shadow = inkShadow
                            ),
                            placeholderColor = paperColors.paperInkMuted.copy(alpha = 0.78f),
                            imeAction = ImeAction.Next,
                            keyboardActions = KeyboardActions(
                                onNext = { bodyFocusRequester.requestFocus() }
                            ),
                            typingAnimationEnabled = isTypingAnimActive,
                            paperRevealTint = activePaperStyle.paperPrimary,
                            liquidCursorColor = colors.caretColor,
                            extraModifier = Modifier.focusRequester(subtitleFocusRequester),
                            onLayout = { subtitleLayout = it },
                            onPositioned = { subtitleCoords = it },
                            onFocusedChange = { focused ->
                                subtitleFocused = focused
                                if (focused) activeField = EditorFieldId.SUBTITLE
                            }
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        EditorialTextField(
                            value = bodyValue,
                            onValueChange = ::handleBodyChange,
                            placeholder = "Begin here.",
                            textStyle = typography.body.copy(
                                color = paperColors.paperInkPrimary,
                                shadow = inkShadow
                            ),
                            placeholderColor = paperColors.paperInkMuted,
                            imeAction = ImeAction.Default,
                            minHeightDp = 38,
                            typingAnimationEnabled = isTypingAnimActive,
                            paperRevealTint = activePaperStyle.paperPrimary,
                            liquidCursorColor = colors.caretColor,
                            extraModifier = checklistTapModifier.focusRequester(bodyFocusRequester),
                            onLayout = { bodyLayout = it },
                            onPositioned = { bodyCoords = it },
                            onFocusedChange = { focused ->
                                bodyFocused = focused
                                if (focused) activeField = EditorFieldId.BODY
                            }
                        )

                        Spacer(
                            modifier = Modifier.height(
                                if (studioPreferences.minimalMode) minimalBottomReserveDp else 14.dp
                            )
                        )
                    }
                }
            }

            if (studioPreferences.minimalMode) {
                val isLampOn = localSettings.isTorchEnabledFor(colors.isDark)
                MinimalTypewriterStage(
                    scrollState = scrollState,
                    paperStyle = activePaperStyle,
                    lampOn = isLampOn,
                    reducedMotion = studioPreferences.reducedMotion,
                    hapticsEnabled = studioPreferences.hapticsEnabled,
                    caretXInContent = minimalCaretXInContent,
                    caretTopInContent = minimalCaretTopInContent,
                    caretBottomInContent = minimalCaretBottomInContent,
                    caretLineHeightPx = minimalCaretLineHeightPx,
                    hasValidCaretLayout = minimalHasValidCaretLayout,
                    isSelectionActive = !activeValue.selection.collapsed,
                    isFocused = latestAnyFocused,
                    strikeTriggerToken = minimalStrikeToken,
                    carriageReturnToken = minimalCarriageReturnToken,
                    autosavePulseToken = minimalAutosavePulseToken,
                    onToggleLamp = {
                        val next = !isLampOn
                        localSettings = localSettings.withTorchEnabledFor(colors.isDark, next)
                        scope.launch {
                            controlsDataStore.saveTorchLightEnabled(colors.isDark, next)
                        }
                    },
                    onStageMaxHeightPx = { nextH ->
                        if (stageMaxHeightPx != nextH) {
                            stageMaxHeightPx = nextH
                        }
                    },
                    onPaperSizeChanged = { paperSize = it },
                    onPaperPositioned = { paperCoords = it },
                    onPaperContentPositioned = { paperContentCoords = it },
                    onRequiredBottomReserveDpChanged = { nextReserve ->
                        minimalBottomReserveDp = nextReserve
                    },
                    paperTapModifier = paperTapFocusModifier,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    paperFieldsContent()
                }
            } else {
            // Combined Paper Stage + Machine Deck container so full-reach typebar arms bridge the platen cleanly
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onGloballyPositioned { stageCoords = it }
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Upper Stage (Layers 1, 2, 3, 8-upper): Compact bottom-up emerging receipt paper out of platen roller
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clipToBounds()
                            .padding(top = 4.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        val maxStageHeightDp = maxHeight.coerceAtLeast(136.dp)
                        val paperMaxCapDp = (maxStageHeightDp - 12.dp).coerceAtLeast(124.dp)
                        val minEmergingHeightDp = 148.dp.coerceAtMost(paperMaxCapDp)
                        val contentHeightDp = with(density) { paperContentHeightPx.toDp() }
                        val desiredPaperHeightDp = if (paperContentHeightPx > 0) {
                            (contentHeightDp + 14.dp).coerceIn(minEmergingHeightDp, paperMaxCapDp)
                        } else {
                            minEmergingHeightDp
                        }
                        val animatedPaperHeightDp by animateDpAsState(
                            targetValue = desiredPaperHeightDp,
                            animationSpec = if (studioPreferences.reducedMotion) {
                                tween(durationMillis = 80)
                            } else {
                                spring(
                                    dampingRatio = 0.90f,
                                    stiffness = 340f
                                )
                            },
                            label = "emergingPaperHeight"
                        )
                        val maxStageHeightPx = with(density) { maxStageHeightDp.toPx() }.coerceAtLeast(1f)
                        val maxStageHeightRounded = maxStageHeightPx.roundToInt()
                        if (stageMaxHeightPx != maxStageHeightRounded) {
                            stageMaxHeightPx = maxStageHeightRounded
                        }
                        val heightRatio = (paperSize.height.toFloat() / maxStageHeightPx).coerceIn(0f, 1f)
                        val scrollBoost = (scrollState.value.toFloat() / 120f).coerceIn(0f, 0.35f)
                        val overhangFraction = (((heightRatio + scrollBoost) - 0.58f) / 0.32f).coerceIn(0f, 1f)

                        PhysicalPaperSheet(
                            carriageOffsetXProvider = physicsEngine.carriageOffsetXProvider,
                            paperFeedOffsetProvider = physicsEngine.paperFeedOffsetYProvider,
                            paperGravityDroopProvider = physicsEngine.paperGravityDroopProvider,
                            topOverhangFractionProvider = { overhangFraction },
                            hasTopScrollSegmentProvider = {
                                scrollState.value > 8 || overhangFraction > 0.15f || bodyDoc.text.count { it == '\n' } >= 2
                            },
                            scrollOffsetPxProvider = { scrollState.value.toFloat() },
                            paperStyle = activePaperStyle,
                            reducedMotion = studioPreferences.reducedMotion,
                            modifier = Modifier
                                .fillMaxWidth(TypewriterStudioCoordinates.PAPER_WIDTH_FRACTION)
                                .widthIn(max = 396.dp)
                                .height(animatedPaperHeightDp)
                                .onSizeChanged { paperSize = it }
                                .onGloballyPositioned { paperCoords = it }
                                .then(paperTapFocusModifier)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .onGloballyPositioned { paperContentCoords = it }
                            ) {
                                // Layers 1 / 3 / 8a (Strictly clipped to paper, drawn behind striker & editable text)
                                PaperAtmosphereLightingLayer(
                                    physicsEngine = physicsEngine,
                                    controlsProvider = { localSettings },
                                    paperStyle = activePaperStyle
                                )

                                TypeGardenOverlay(
                                    text = bodyDoc.text,
                                    mode = activeGardenMode,
                                    alphaScale = 0.34f
                                )

                                // Paper-interior full-reach typebar striker drawn strictly BEHIND text ink
                                PaperCaretStrikerLayer(
                                    physicsEngine = physicsEngine,
                                    controlsProvider = { localSettings },
                                    paperCoordsProvider = { paperContentCoords ?: paperCoords },
                                    deckCoordsProvider = { deckCoords },
                                    deckSizeProvider = { deckSize }
                                )

                                // Layer 2 & Layer 3: Scroll-locked content container keeping native BasicTextField + custom glowing caret in sync
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(scrollState)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                    ) {
                                        paperFieldsContent()
                                    }
                                }
                            }
                        }
                    }

                    // Lower Dedicated Stage (Layers 6, Platen, 7, 4, 5, 8b): Miniature Typewriter Deck directly above toolbar / IME
                    val deckTouchIsolationModifier = Modifier.pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            onDeckTouchActiveChange(true)
                            try {
                                do {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                } while (event.changes.any { it.pressed })
                            } finally {
                                onDeckTouchActiveChange(false)
                            }
                        }
                    }

                    TypewriterMachineDeck(
                        physicsEngine = physicsEngine,
                        controlsProvider = { localSettings },
                        paperWidthPxProvider = { paperSize.width.toFloat() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(machineDeckHeight)
                            .onSizeChanged { deckSize = it }
                            .onGloballyPositioned { deckCoords = it }
                            .then(deckTouchIsolationModifier)
                    )
                }

                // Non-clipped striker overlay spanning platen gap & machine deck right up to paper bottom edge
                PlatenGapTypebarOverlay(
                    physicsEngine = physicsEngine,
                    controlsProvider = { localSettings },
                    stageCoordsProvider = { stageCoords },
                    paperCoordsProvider = { paperContentCoords ?: paperCoords },
                    deckCoordsProvider = { deckCoords },
                    deckSizeProvider = { deckSize }
                )
            }
            }

            val bodyOffset = bodyValue.selection.end
            val currentHeading = RichTextController.headingAtOffset(bodyDoc, bodyOffset)
            val currentInlineStyles = RichTextController.activeInlineStylesAt(
                doc = bodyDoc,
                selection = bodyValue.selection,
                typingStyles = activeTypingStyles
            )
            val currentListKind = RichTextController.listKindAtOffset(bodyDoc.text, bodyOffset)
            val detectedLinkAtCursor = if (activeField == EditorFieldId.BODY) {
                RichTextController.linkAtOffset(bodyDoc, bodyOffset)
            } else {
                null
            }

            if (studioPreferences.minimalMode) {
                val isLampOn = localSettings.isTorchEnabledFor(colors.isDark)
                MinimalToolPillBar(
                    visible = isFormattingToolbarVisible,
                    isBodyFocused = activeField == EditorFieldId.BODY,
                    canUndo = canUndo,
                    canRedo = canRedo,
                    isBoldActive = InlineStyleType.BOLD in currentInlineStyles,
                    isItalicActive = InlineStyleType.ITALIC in currentInlineStyles,
                    isChecklistActive = currentListKind == LineListKind.CHECKLIST_UNCHECKED ||
                        currentListKind == LineListKind.CHECKLIST_CHECKED,
                    lampOn = isLampOn,
                    hapticsEnabled = studioPreferences.hapticsEnabled,
                    onUndo = {
                        undoRedoManager.undo(captureSnapshot())?.let(::applyHistorySnapshot)
                    },
                    onRedo = {
                        undoRedoManager.redo(captureSnapshot())?.let(::applyHistorySnapshot)
                    },
                    onToggleBold = {
                        val (nextDoc, nextTyping) = RichTextController.toggleInlineStyle(
                            doc = bodyDoc,
                            selection = bodyValue.selection,
                            style = InlineStyleType.BOLD,
                            activeTypingStyles = activeTypingStyles
                        )
                        activeTypingStyles = nextTyping
                        commitRichBodyMutation(nextDoc, bodyValue.selection)
                    },
                    onToggleItalic = {
                        val (nextDoc, nextTyping) = RichTextController.toggleInlineStyle(
                            doc = bodyDoc,
                            selection = bodyValue.selection,
                            style = InlineStyleType.ITALIC,
                            activeTypingStyles = activeTypingStyles
                        )
                        activeTypingStyles = nextTyping
                        commitRichBodyMutation(nextDoc, bodyValue.selection)
                    },
                    onToggleChecklist = {
                        val result = RichTextController.toggleList(
                            doc = bodyDoc,
                            selection = bodyValue.selection,
                            targetKind = LineListKind.CHECKLIST_UNCHECKED
                        )
                        commitRichBodyMutation(result.document, result.selection)
                    },
                    onToggleLamp = {
                        val next = !isLampOn
                        localSettings = localSettings.withTorchEnabledFor(colors.isDark, next)
                        scope.launch {
                            controlsDataStore.saveTorchLightEnabled(colors.isDark, next)
                        }
                    },
                    onOpenStudioSheet = { isStudioSheetVisible = true },
                    onOpenSettings = onOpenSettings
                )
            } else {
            // Minimal Vintage Formatting Bar + Studio Optics Sheet Trigger (no 6-slider dashboard)
            VintageFormattingToolbar(
                visible = isFormattingToolbarVisible,
                isBodyFocused = activeField == EditorFieldId.BODY,
                canUndo = canUndo,
                canRedo = canRedo,
                currentHeading = currentHeading,
                activeInlineStyles = currentInlineStyles,
                currentListKind = currentListKind,
                detectedLinkAtCursor = detectedLinkAtCursor,
                hapticsEnabled = studioPreferences.hapticsEnabled,
                onUndo = {
                    undoRedoManager.undo(captureSnapshot())?.let(::applyHistorySnapshot)
                },
                onRedo = {
                    undoRedoManager.redo(captureSnapshot())?.let(::applyHistorySnapshot)
                },
                onToggleHeading = { level ->
                    val nextDoc = RichTextController.toggleHeading(
                        doc = bodyDoc,
                        selection = bodyValue.selection,
                        targetLevel = level
                    )
                    commitRichBodyMutation(nextDoc, bodyValue.selection)
                },
                onToggleInlineStyle = { style ->
                    val (nextDoc, nextTyping) = RichTextController.toggleInlineStyle(
                        doc = bodyDoc,
                        selection = bodyValue.selection,
                        style = style,
                        activeTypingStyles = activeTypingStyles
                    )
                    activeTypingStyles = nextTyping
                    commitRichBodyMutation(nextDoc, bodyValue.selection)
                },
                onToggleList = { kind ->
                    val result = RichTextController.toggleList(
                        doc = bodyDoc,
                        selection = bodyValue.selection,
                        targetKind = kind
                    )
                    commitRichBodyMutation(result.document, result.selection)
                },
                onInsertLink = { url, label ->
                    val result = RichTextController.applyLink(
                        doc = bodyDoc,
                        selection = bodyValue.selection,
                        rawUrl = url,
                        optionalLabel = label
                    )
                    commitRichBodyMutation(result.document, result.selection)
                },
                onOpenLink = { url ->
                    runCatching { uriHandler.openUri(url) }
                },
                onOpenStudioSheet = { isStudioSheetVisible = true },
                onToolbarScrollActiveChange = onToolbarScrollActiveChange
            )
            }
        }
    }

    // Advanced 6-slider Studio Controls in an on-demand collapsible Bottom Sheet
    StudioControlsBottomSheet(
        visible = isStudioSheetVisible,
        settings = localSettings,
        hapticsEnabled = studioPreferences.hapticsEnabled,
        onParameterChange = { param, nextValue ->
            localSettings = localSettings.withValue(param, nextValue)
            scope.launch {
                controlsDataStore.saveParameter(param, nextValue)
            }
        },
        onParameterReset = { param ->
            localSettings = localSettings.withValue(param, param.defaultValue)
            scope.launch {
                controlsDataStore.saveParameter(param, param.defaultValue)
            }
        },
        onResetAll = {
            localSettings = EditorControlSettings(isPanelExpanded = localSettings.isPanelExpanded)
            scope.launch {
                controlsDataStore.resetAllToDefaults()
            }
        },
        onDismiss = { isStudioSheetVisible = false },
        paperStyleId = activePaperStyle.id,
        onSelectPaperStyle = onSelectPaperStyle
    )

    storyCardConfig?.let { activeCardConfig ->
        StoryCardSheet(
            initialConfig = activeCardConfig,
            onDismiss = { storyCardConfig = null }
        )
    }

    printStudioConfig?.let { activePrintConfig ->
        PrintStudioSheet(
            initialConfig = activePrintConfig,
            onDismiss = { printStudioConfig = null }
        )
    }

    envelopeConfig?.let { activeEnvelopeConfig ->
        EnvelopeStudioSheet(
            initialConfig = activeEnvelopeConfig,
            reducedMotion = studioPreferences.reducedMotion,
            soundEngine = soundEngine,
            onDismiss = { envelopeConfig = null }
        )
    }

    if (isGardenSheetVisible) {
        TypeGardenSheet(
            initialText = bodyDoc.text,
            initialTitle = titleValue.text,
            initialMode = activeGardenMode,
            paperStyleId = studioPreferences.paperStyleId,
            onApplyModeToEditor = onSelectGardenMode,
            onDismiss = { isGardenSheetVisible = false }
        )
    }

    if (isTemplatePickerVisible && notesRepository != null) {
        TemplatePickerDialog(
            onSelectTemplate = { template: NoteTemplate ->
                scope.launch {
                    val curId = loadedNoteId
                    if (curId != null) {
                        val curSig = Triple(titleValue.text, subtitleValue.text, bodyDoc)
                        if (curSig != lastSavedSignature) {
                            notesRepository.saveNoteContent(
                                noteId = curId,
                                title = titleValue.text,
                                subtitle = subtitleValue.text,
                                body = bodyDoc,
                                cursorPosition = bodyValue.selection.end
                            )
                            lastSavedSignature = curSig
                        }
                    }
                    val freshId = notesRepository.createNoteFromTemplate(
                        template = template,
                        defaultCategoryId = studioPreferences.defaultCategoryId
                    )
                    soundEngine?.playKeystroke(TypewriterSoundType.SAVE_TICK)
                    autosaveStatus = AutosaveStatus.SAVED
                    if (onNoteCreated != null) {
                        onNoteCreated(freshId)
                    } else {
                        val doc = template.toRichDocument()
                        titleValue = TextFieldValue(template.noteTitle, TextRange(template.noteTitle.length))
                        subtitleValue = TextFieldValue(template.noteSubtitle, TextRange(template.noteSubtitle.length))
                        bodyDoc = doc
                        bodyValue = rebuildBodyField(doc, TextRange(doc.text.length))
                        loadedNoteId = freshId
                        lastSavedSignature = Triple(template.noteTitle, template.noteSubtitle, doc)
                        hasHydratedDraft = true
                        scrollState.scrollTo(0)
                        editGeneration++
                    }
                }
            },
            onDismiss = { isTemplatePickerVisible = false }
        )
    }

    if (isNoteStatsVisible) {
        NoteStatsDialog(
            noteTitle = titleValue.text,
            stats = writingStats,
            onDismiss = { isNoteStatsVisible = false }
        )
    }

    if (isSignaturePadVisible) {
        SignaturePadSheet(
            onDismiss = { isSignaturePadVisible = false }
        )
    }
}

@Composable
private fun EditorialTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    placeholder: String,
    textStyle: TextStyle,
    placeholderColor: Color,
    imeAction: ImeAction,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    minHeightDp: Int = 0,
    typingAnimationEnabled: Boolean = false,
    paperRevealTint: Color = Color.Transparent,
    liquidCursorColor: Color = Color.Transparent,
    extraModifier: Modifier = Modifier,
    onLayout: (TextLayoutResult) -> Unit,
    onPositioned: (LayoutCoordinates) -> Unit,
    onFocusedChange: (Boolean) -> Unit
) {
    val animModifier = if (typingAnimationEnabled) {
        val animScope = rememberCoroutineScope()
        var isFieldFocused by remember { mutableStateOf(false) }
        var lastTextLen by remember { mutableIntStateOf(value.text.length) }
        var revealedCharIdx by remember { mutableIntStateOf(-1) }
        var latestLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
        val revealProgress = remember { Animatable(1f) }
        val liquidCursorX = remember { Animatable(0f) }
        val liquidCursorY = remember { Animatable(0f) }
        val liquidCursorH = remember { Animatable(24f) }
        var hasCursorAnchor by remember { mutableStateOf(false) }
        val cursorStretch = remember { Animatable(1f) }

        LaunchedEffect(value.text, value.selection) {
            val newLen = value.text.length
            if (newLen == lastTextLen + 1 && value.selection.collapsed && value.selection.end > 0) {
                revealedCharIdx = value.selection.end - 1
                revealProgress.snapTo(0f)
                animScope.launch {
                    revealProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing)
                    )
                }
                cursorStretch.snapTo(1.24f)
                animScope.launch {
                    cursorStretch.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(dampingRatio = 0.65f, stiffness = 750f)
                    )
                }
            }
            lastTextLen = newLen

            val layout = latestLayout
            if (layout != null && isFieldFocused && value.selection.collapsed) {
                val safeOffset = value.selection.end.coerceIn(0, layout.layoutInput.text.length)
                val rect = layout.getCursorRect(safeOffset)
                if (!hasCursorAnchor) {
                    hasCursorAnchor = true
                    liquidCursorX.snapTo(rect.left)
                    liquidCursorY.snapTo(rect.top)
                    liquidCursorH.snapTo(rect.height.coerceAtLeast(12f))
                } else {
                    animScope.launch {
                        liquidCursorX.animateTo(
                            targetValue = rect.left,
                            animationSpec = spring(dampingRatio = 0.78f, stiffness = 1150f)
                        )
                    }
                    animScope.launch {
                        liquidCursorY.animateTo(
                            targetValue = rect.top,
                            animationSpec = spring(dampingRatio = 0.84f, stiffness = 980f)
                        )
                    }
                    animScope.launch {
                        liquidCursorH.animateTo(
                            targetValue = rect.height.coerceAtLeast(12f),
                            animationSpec = spring(dampingRatio = 0.85f, stiffness = 980f)
                        )
                    }
                }
            }
        }

        Modifier
            .onFocusChanged { isFieldFocused = it.isFocused }
            .drawWithContent {
                drawContent()
                val layout = latestLayout
                val p = revealProgress.value
                if (layout != null && p < 0.99f) {
                    val idx = revealedCharIdx
                    if (idx in 0 until layout.layoutInput.text.length) {
                        val box = layout.getBoundingBox(idx)
                        val slideOffset = (1f - p) * box.height * 0.18f
                        drawRect(
                            color = paperRevealTint.copy(alpha = ((1f - p) * 0.88f).coerceIn(0f, 1f)),
                            topLeft = Offset(box.left, box.top),
                            size = Size(box.width.coerceAtLeast(1f), (box.height - slideOffset).coerceAtLeast(0f))
                        )
                        val bloomAlpha = (sin(p * PI.toFloat()) * 0.16f).coerceIn(0f, 0.2f)
                        if (bloomAlpha > 0.01f) {
                            drawCircle(
                                color = textStyle.color.copy(alpha = bloomAlpha),
                                radius = maxOf(box.width, box.height) * 0.55f,
                                center = box.center
                            )
                        }
                    }
                }
                if (isFieldFocused && value.selection.collapsed && hasCursorAnchor) {
                    val baseH = liquidCursorH.value
                    val stretchedH = baseH * cursorStretch.value
                    val topY = liquidCursorY.value - (stretchedH - baseH) * 0.5f
                    val barW = 2.2.dp.toPx()
                    val cx = liquidCursorX.value
                    drawRoundRect(
                        color = liquidCursorColor.copy(alpha = 0.22f),
                        topLeft = Offset(cx - 2.dp.toPx(), topY - 1.dp.toPx()),
                        size = Size(barW + 4.dp.toPx(), stretchedH + 2.dp.toPx()),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                    drawRoundRect(
                        color = liquidCursorColor.copy(alpha = 0.92f),
                        topLeft = Offset(cx, topY),
                        size = Size(barW, stretchedH),
                        cornerRadius = CornerRadius(barW * 0.5f, barW * 0.5f)
                    )
                }
            } to { result: TextLayoutResult ->
            latestLayout = result
            onLayout(result)
        }
    } else {
        Modifier to onLayout
    }

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        textStyle = textStyle,
        // Hide native platform yellow cursor while keeping full IME, selection, and accessibility active
        cursorBrush = SolidColor(Color.Transparent),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = imeAction
        ),
        keyboardActions = keyboardActions,
        onTextLayout = animModifier.second,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (minHeightDp > 0) Modifier.defaultMinSize(minHeight = minHeightDp.dp) else Modifier)
            .then(extraModifier)
            .then(animModifier.first)
            .onGloballyPositioned(onPositioned)
            .onFocusChanged { state ->
                onFocusedChange(state.isFocused)
            },
        decorationBox = { innerTextField ->
            Box(modifier = Modifier.fillMaxWidth()) {
                if (value.text.isEmpty()) {
                    BasicText(
                        text = placeholder,
                        style = textStyle.copy(color = placeholderColor)
                    )
                }
                innerTextField()
            }
        }
    )
}
