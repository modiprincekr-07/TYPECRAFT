package com.typewriter.notes.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.typewriter.notes.app.data.local.ActiveDraftDataStore
import com.typewriter.notes.app.data.local.EditorControlsDataStore
import com.typewriter.notes.app.data.local.StudioPreferences
import com.typewriter.notes.app.data.repository.NotesRepository
import com.typewriter.notes.app.data.repository.SettingsRepository
import com.typewriter.notes.app.engine.audio.TypewriterSoundEngine
import com.typewriter.notes.app.studio.garden.GardenMode
import com.typewriter.notes.app.ui.components.TypecraftPage
import com.typewriter.notes.app.ui.components.VintagePageIndicatorBar
import com.typewriter.notes.app.ui.screens.editor.HomeEditorScreen
import com.typewriter.notes.app.ui.screens.library.LibraryScreen
import com.typewriter.notes.app.ui.screens.settings.AboutScreen
import com.typewriter.notes.app.ui.screens.settings.SettingsScreen
import com.typewriter.notes.app.ui.screens.settings.VintageUpdateDialog
import com.typewriter.notes.app.ui.screens.vault.PinnedVaultScreen
import com.typewriter.notes.app.ui.theme.TypecraftTheme
import com.typewriter.notes.app.ui.theme.TypecraftThemeMode
import com.typewriter.notes.app.update.GitHubReleaseInfo
import com.typewriter.notes.app.update.UpdateStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

data class DeepLinkCommand(
    val token: Long,
    val noteId: Long,
    val focusEditor: Boolean
)

/**
 * Computes whether [HorizontalPager] should allow horizontal swipes without fighting
 * active slider drags, text selection handle drags, or active vertical/horizontal child scrolling.
 */
internal fun shouldEnablePagerSwipe(
    isSliderDragging: Boolean,
    isSelectionActive: Boolean,
    isEditorVerticalScrolling: Boolean,
    isToolbarScrolling: Boolean = false,
    isImeVisible: Boolean = false,
    isDeckTouchActive: Boolean = false
): Boolean = !isSliderDragging &&
    !isSelectionActive &&
    !isEditorVerticalScrolling &&
    !isToolbarScrolling &&
    !isImeVisible &&
    !isDeckTouchActive

/**
 * Home-first [HorizontalPager] architecture anchored on Page 1 ([HomeEditorScreen]).
 * The studio desk backdrop stays calm and continuous while the warm spotlight and particles
 * remain strictly clipped inside the physical paper sheet on Page 1.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TypecraftStudioPagerHost(
    controlsDataStore: EditorControlsDataStore,
    draftDataStore: ActiveDraftDataStore,
    notesRepository: NotesRepository,
    settingsRepository: SettingsRepository? = null,
    studioPreferences: StudioPreferences = StudioPreferences(),
    soundEngine: TypewriterSoundEngine? = null,
    persistScope: CoroutineScope,
    themeMode: TypecraftThemeMode,
    deepLinkCommand: DeepLinkCommand? = null,
    updateStatus: UpdateStatus = UpdateStatus.Idle,
    launchUpdateRelease: GitHubReleaseInfo? = null,
    onCheckForUpdates: () -> Unit = {},
    onDismissLaunchUpdateDialog: () -> Unit = {},
    onSelectTheme: (TypecraftThemeMode) -> Unit,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TypecraftTheme.colors
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val pagerState = rememberPagerState(
        initialPage = TypecraftPage.TYPE.index,
        pageCount = { TypecraftPage.entries.size }
    )

    var activeNoteId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editorFocusRequestToken by remember { mutableLongStateOf(0L) }
    var editorFocusTargetNoteId by remember { mutableStateOf<Long?>(null) }
    var showAboutScreen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(notesRepository) {
        if (activeNoteId == null) {
            activeNoteId = notesRepository.resolveInitialActiveNoteId(
                defaultCategoryId = studioPreferences.defaultCategoryId
            )
        }
    }

    LaunchedEffect(deepLinkCommand) {
        val cmd = deepLinkCommand ?: return@LaunchedEffect
        val existing = notesRepository.getNoteWithRelations(cmd.noteId)?.note ?: return@LaunchedEffect
        if (existing.isTrashed) return@LaunchedEffect
        showAboutScreen = false
        notesRepository.setActiveNoteId(cmd.noteId)
        activeNoteId = cmd.noteId
        if (cmd.focusEditor) {
            editorFocusTargetNoteId = cmd.noteId
            editorFocusRequestToken++
        }
        pagerState.animateScrollToPage(TypecraftPage.TYPE.index)
    }

    LaunchedEffect(pagerState.targetPage) {
        if (pagerState.targetPage != TypecraftPage.TYPE.index) {
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }

    LaunchedEffect(pagerState.settledPage, activeNoteId) {
        if (pagerState.settledPage != TypecraftPage.TYPE.index) {
            focusManager.clearFocus()
            keyboardController?.hide()
        } else {
            val currentId = activeNoteId
            if (currentId != null) {
                val existing = notesRepository.getNoteWithRelations(currentId)?.note
                if (existing == null || existing.isTrashed) {
                    activeNoteId = notesRepository.resolveInitialActiveNoteId(
                        defaultCategoryId = studioPreferences.defaultCategoryId
                    )
                }
            }
        }
    }

    var isSliderDragging by remember { mutableStateOf(false) }
    var isSelectionActive by remember { mutableStateOf(false) }
    var isEditorVerticalScrolling by remember { mutableStateOf(false) }
    var isToolbarScrolling by remember { mutableStateOf(false) }
    var isLibraryChildScrolling by remember { mutableStateOf(false) }
    var isDeckTouchActive by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0

    BackHandler(enabled = showAboutScreen) {
        showAboutScreen = false
    }

    BackHandler(enabled = !showAboutScreen && pagerState.currentPage != TypecraftPage.TYPE.index) {
        scope.launch {
            pagerState.animateScrollToPage(TypecraftPage.TYPE.index)
        }
    }

    val pagerSwipeEnabled = shouldEnablePagerSwipe(
        isSliderDragging = isSliderDragging,
        isSelectionActive = isSelectionActive,
        isEditorVerticalScrolling = isEditorVerticalScrolling,
        isToolbarScrolling = isToolbarScrolling || isLibraryChildScrolling,
        isImeVisible = isImeVisible,
        isDeckTouchActive = isDeckTouchActive
    )

    // Prevent child BasicTextField BringIntoView requests (including horizontally shifted paper)
    // from ever causing HorizontalPager to auto-scroll to Archive/Pinned on tap or focus.
    val parentBringIntoViewSpec = LocalBringIntoViewSpec.current
    val pagerNoOpBringIntoViewSpec = remember {
        object : BringIntoViewSpec {
            override fun calculateScrollDistance(
                offset: Float,
                size: Float,
                containerSize: Float
            ): Float = 0f
        }
    }

    val pagerFlingBehavior = PagerDefaults.flingBehavior(
        state = pagerState,
        pagerSnapDistance = PagerSnapDistance.atMost(1),
        snapAnimationSpec = if (studioPreferences.reducedMotion) {
            tween(durationMillis = 120)
        } else {
            spring(
                dampingRatio = 0.95f,
                stiffness = Spring.StiffnessMediumLow
            )
        },
        snapPositionalThreshold = 0.36f
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(colors.backgroundPrimary, colors.backgroundSecondary)
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            VintagePageIndicatorBar(
                currentPage = pagerState.currentPage,
                themeMode = themeMode,
                isMinimal = studioPreferences.minimalMode && pagerState.currentPage == TypecraftPage.TYPE.index,
                onSelectPage = { targetPage ->
                    if (targetPage != TypecraftPage.TYPE) {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                    }
                    scope.launch {
                        pagerState.animateScrollToPage(targetPage.index)
                    }
                },
                onToggleTheme = onToggleTheme
            )

            CompositionLocalProvider(LocalBringIntoViewSpec provides pagerNoOpBringIntoViewSpec) {
                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = pagerSwipeEnabled,
                    flingBehavior = pagerFlingBehavior,
                    beyondViewportPageCount = 1,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) { pageIndex ->
                    CompositionLocalProvider(LocalBringIntoViewSpec provides parentBringIntoViewSpec) {
                        when (pageIndex) {
                            TypecraftPage.PINNED.index -> PinnedVaultScreen(
                                notesRepository = notesRepository,
                                onOpenNote = { noteId ->
                                    scope.launch {
                                        notesRepository.setActiveNoteId(noteId)
                                        activeNoteId = noteId
                                        pagerState.animateScrollToPage(TypecraftPage.TYPE.index)
                                    }
                                }
                            )
                            TypecraftPage.TYPE.index -> HomeEditorScreen(
                                controlsDataStore = controlsDataStore,
                                themeMode = themeMode,
                                onToggleTheme = onToggleTheme,
                                notesRepository = notesRepository,
                                activeNoteId = activeNoteId,
                                studioPreferences = studioPreferences,
                                soundEngine = soundEngine,
                                persistScope = persistScope,
                                draftDataStore = draftDataStore,
                                focusRequestToken = editorFocusRequestToken,
                                focusTargetNoteId = editorFocusTargetNoteId,
                                hostedInPager = true,
                                onNoteCreated = { freshId ->
                                    activeNoteId = freshId
                                    editorFocusTargetNoteId = freshId
                                    editorFocusRequestToken++
                                },
                                onSelectGardenMode = { nextMode ->
                                    scope.launch { settingsRepository?.setGardenModeId(nextMode.id) }
                                },
                                onSelectPaperStyle = { nextStyleId ->
                                    scope.launch { settingsRepository?.setPaperStyleId(nextStyleId) }
                                },
                                onOpenSettings = {
                                    scope.launch {
                                        pagerState.animateScrollToPage(TypecraftPage.SETTINGS.index)
                                    }
                                },
                                onSliderDragActiveChange = { active -> isSliderDragging = active },
                                onSelectionActiveChange = { active -> isSelectionActive = active },
                                onVerticalScrollActiveChange = { active -> isEditorVerticalScrolling = active },
                                onToolbarScrollActiveChange = { active -> isToolbarScrolling = active },
                                onDeckTouchActiveChange = { active -> isDeckTouchActive = active }
                            )
                            TypecraftPage.ARCHIVE.index -> LibraryScreen(
                                notesRepository = notesRepository,
                                activeNoteId = activeNoteId,
                                studioPreferences = studioPreferences,
                                onOpenNote = { noteId ->
                                    scope.launch {
                                        notesRepository.setActiveNoteId(noteId)
                                        activeNoteId = noteId
                                        pagerState.animateScrollToPage(TypecraftPage.TYPE.index)
                                    }
                                },
                                onCreateNewNote = {
                                    scope.launch {
                                        val newId = notesRepository.createBlankNote(
                                            defaultCategoryId = studioPreferences.defaultCategoryId
                                        )
                                        activeNoteId = newId
                                        pagerState.animateScrollToPage(TypecraftPage.TYPE.index)
                                    }
                                },
                                onCreateFromTemplate = { template ->
                                    scope.launch {
                                        val newId = notesRepository.createNoteFromTemplate(
                                            template = template,
                                            defaultCategoryId = studioPreferences.defaultCategoryId
                                        )
                                        activeNoteId = newId
                                        pagerState.animateScrollToPage(TypecraftPage.TYPE.index)
                                    }
                                },
                                onHorizontalChildScrollChange = { active ->
                                    isLibraryChildScrolling = active
                                }
                            )
                            TypecraftPage.SETTINGS.index -> SettingsScreen(
                                themeMode = themeMode,
                                onSelectTheme = onSelectTheme,
                                settingsRepository = settingsRepository,
                                notesRepository = notesRepository,
                                activeNoteId = activeNoteId,
                                studioPreferences = studioPreferences,
                                updateStatus = updateStatus,
                                onOpenAbout = { showAboutScreen = true },
                                onHorizontalChildScrollChange = { active ->
                                    isLibraryChildScrolling = active
                                }
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showAboutScreen,
            enter = slideInHorizontally(initialOffsetX = { it / 3 }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { it / 3 }) + fadeOut()
        ) {
            AboutScreen(
                updateStatus = updateStatus,
                onCheckForUpdates = onCheckForUpdates,
                onBack = { showAboutScreen = false }
            )
        }

        if (launchUpdateRelease != null && !showAboutScreen) {
            VintageUpdateDialog(
                release = launchUpdateRelease,
                onDismiss = onDismissLaunchUpdateDialog
            )
        }
    }
}
