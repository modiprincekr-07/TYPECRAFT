package com.typecraft.app.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import com.typecraft.app.data.local.ActiveDraftDataStore
import com.typecraft.app.data.local.EditorControlsDataStore
import com.typecraft.app.data.local.StudioPreferences
import com.typecraft.app.data.repository.NotesRepository
import com.typecraft.app.data.repository.SettingsRepository
import com.typecraft.app.ui.components.PaperGrainOverlay
import com.typecraft.app.ui.components.TypecraftPage
import com.typecraft.app.ui.components.VintagePageIndicatorBar
import com.typecraft.app.ui.screens.editor.HomeEditorScreen
import com.typecraft.app.ui.screens.library.LibraryScreen
import com.typecraft.app.ui.screens.settings.SettingsScreen
import com.typecraft.app.ui.screens.vault.PinnedVaultScreen
import com.typecraft.app.ui.theme.TypecraftTheme
import com.typecraft.app.ui.theme.TypecraftThemeMode
import kotlin.math.abs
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
    isToolbarScrolling: Boolean = false
): Boolean = !isSliderDragging && !isSelectionActive && !isEditorVerticalScrolling && !isToolbarScrolling

/**
 * Home-first [HorizontalPager] architecture anchored on Page 1 ([HomeEditorScreen]),
 * maintaining continuous paper grain, atmospheric tungsten glow, and parallax rail continuity
 * across all studio pages.
 */
@Composable
fun TypecraftStudioPagerHost(
    controlsDataStore: EditorControlsDataStore,
    draftDataStore: ActiveDraftDataStore,
    notesRepository: NotesRepository,
    settingsRepository: SettingsRepository? = null,
    studioPreferences: StudioPreferences = StudioPreferences(),
    persistScope: CoroutineScope,
    themeMode: TypecraftThemeMode,
    deepLinkCommand: DeepLinkCommand? = null,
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
        notesRepository.setActiveNoteId(cmd.noteId)
        activeNoteId = cmd.noteId
        if (cmd.focusEditor) {
            editorFocusTargetNoteId = cmd.noteId
            editorFocusRequestToken++
        }
        pagerState.animateScrollToPage(TypecraftPage.TYPE.index)
    }

    // If the currently open note gets trashed or permanently deleted from Library, switch cleanly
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

    val pagerSwipeEnabled = shouldEnablePagerSwipe(
        isSliderDragging = isSliderDragging,
        isSelectionActive = isSelectionActive,
        isEditorVerticalScrolling = isEditorVerticalScrolling,
        isToolbarScrolling = isToolbarScrolling || isLibraryChildScrolling
    )

    val pagerFlingBehavior = PagerDefaults.flingBehavior(
        state = pagerState,
        pagerSnapDistance = PagerSnapDistance.atMost(1),
        snapAnimationSpec = spring(
            dampingRatio = 0.88f,
            stiffness = Spring.StiffnessMediumLow
        ),
        snapPositionalThreshold = 0.36f
    )

    val pagerOffsetProvider: () -> Float = remember(pagerState) {
        { pagerState.currentPage + pagerState.currentPageOffsetFraction }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(colors.backgroundPrimary, colors.backgroundSecondary)
                )
            )
    ) {
        // Shared continuous paper grain & atmospheric parallax layer across every page
        PaperGrainOverlay()

        Canvas(modifier = Modifier.fillMaxSize()) {
            val offset = pagerOffsetProvider()
            val deltaFromEditor = offset - TypecraftPage.TYPE.index.toFloat()
            val editorProximity = (1f - abs(deltaFromEditor) * 0.55f).coerceIn(0.28f, 1f)
            val parallaxCenterX = size.width * 0.5f - deltaFromEditor * size.width * 0.28f
            val horizonY = size.height * 0.64f

            val glowRadius = size.maxDimension * 0.68f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        colors.spotlightCore.copy(
                            alpha = colors.spotlightAmbientAlpha * 0.55f * editorProximity
                        ),
                        colors.spotlightMid.copy(
                            alpha = colors.spotlightAmbientAlpha * 0.22f * editorProximity
                        ),
                        Color.Transparent
                    ),
                    center = Offset(parallaxCenterX, horizonY),
                    radius = glowRadius
                ),
                radius = glowRadius,
                center = Offset(parallaxCenterX, horizonY)
            )

            val interPageProgress = abs(pagerState.currentPageOffsetFraction)
            if (interPageProgress > 0.01f) {
                val railEchoAlpha = (interPageProgress * 0.38f).coerceIn(0f, 0.32f)
                drawLine(
                    color = colors.railMetalHighlight.copy(alpha = railEchoAlpha),
                    start = Offset(0f, horizonY),
                    end = Offset(size.width, horizonY),
                    strokeWidth = 1.dp.toPx()
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            VintagePageIndicatorBar(
                currentPage = pagerState.currentPage,
                themeMode = themeMode,
                onSelectPage = { targetPage ->
                    scope.launch {
                        pagerState.animateScrollToPage(targetPage.index)
                    }
                },
                onToggleTheme = onToggleTheme
            )

            HorizontalPager(
                state = pagerState,
                userScrollEnabled = pagerSwipeEnabled,
                flingBehavior = pagerFlingBehavior,
                beyondViewportPageCount = 1,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { pageIndex ->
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
                        persistScope = persistScope,
                        draftDataStore = draftDataStore,
                        focusRequestToken = editorFocusRequestToken,
                        focusTargetNoteId = editorFocusTargetNoteId,
                        hostedInPager = true,
                        onSliderDragActiveChange = { active -> isSliderDragging = active },
                        onSelectionActiveChange = { active -> isSelectionActive = active },
                        onVerticalScrollActiveChange = { active -> isEditorVerticalScrolling = active },
                        onToolbarScrollActiveChange = { active -> isToolbarScrolling = active }
                    )
                    TypecraftPage.ARCHIVE.index -> LibraryScreen(
                        notesRepository = notesRepository,
                        activeNoteId = activeNoteId,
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
                        studioPreferences = studioPreferences
                    )
                }
            }
        }
    }
}
