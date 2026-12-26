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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import kotlinx.coroutines.launch

/**
 * Computes whether [HorizontalPager] should allow horizontal swipes without fighting
 * active slider drags, text selection handle drags, or active vertical paper scrolling.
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
    themeMode: TypecraftThemeMode,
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

    var isSliderDragging by remember { mutableStateOf(false) }
    var isSelectionActive by remember { mutableStateOf(false) }
    var isEditorVerticalScrolling by remember { mutableStateOf(false) }
    var isToolbarScrolling by remember { mutableStateOf(false) }

    val pagerSwipeEnabled = shouldEnablePagerSwipe(
        isSliderDragging = isSliderDragging,
        isSelectionActive = isSelectionActive,
        isEditorVerticalScrolling = isEditorVerticalScrolling,
        isToolbarScrolling = isToolbarScrolling
    )

    // Dismiss IME cleanly when navigating away from the Editor
    LaunchedEffect(pagerState.settledPage) {
        if (pagerState.settledPage != TypecraftPage.TYPE.index) {
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }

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

            // Ambient tungsten parallax wash so page transitions feel spatially continuous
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

            // Subtle continuous brushed-metal horizon echo during inter-page swipes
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
                    TypecraftPage.PINNED.index -> PinnedVaultScreen()
                    TypecraftPage.TYPE.index -> HomeEditorScreen(
                        controlsDataStore = controlsDataStore,
                        draftDataStore = draftDataStore,
                        themeMode = themeMode,
                        onToggleTheme = onToggleTheme,
                        hostedInPager = true,
                        onSliderDragActiveChange = { active -> isSliderDragging = active },
                        onSelectionActiveChange = { active -> isSelectionActive = active },
                        onVerticalScrollActiveChange = { active -> isEditorVerticalScrolling = active },
                        onToolbarScrollActiveChange = { active -> isToolbarScrolling = active }
                    )
                    TypecraftPage.ARCHIVE.index -> LibraryScreen()
                    TypecraftPage.SETTINGS.index -> SettingsScreen(
                        themeMode = themeMode,
                        onSelectTheme = onSelectTheme
                    )
                }
            }
        }
    }
}
