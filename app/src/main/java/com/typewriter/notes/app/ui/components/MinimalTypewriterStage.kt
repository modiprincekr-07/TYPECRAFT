package com.typewriter.notes.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.typewriter.notes.app.engine.haptics.TypewriterHapticEvent
import com.typewriter.notes.app.engine.haptics.rememberTypewriterHapticEngine
import com.typewriter.notes.app.studio.paper.PaperPatternType
import com.typewriter.notes.app.studio.paper.PaperStyle
import com.typewriter.notes.app.studio.render.PaperSurfaceRenderer
import com.typewriter.notes.app.studio.render.rememberWarmedPaperTileRevision
import com.typewriter.notes.app.ui.theme.TypecraftTheme
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Minimal Mode typewriter editor stage:
 * - Bottom-anchored fixed cylindrical metallic rail (~75% down the stage) with realistic 3D
 *   specular highlight and cast drop shadow onto the paper
 * - Sliding pill-shaped Typing Motor with matte charcoal (Dark) / warm off-white (Light) finish,
 *   3 purpose-based LEDs (Red strike, Amber return/autosave, Green lamp), and T-shaped metallic hammer
 * - Paper feeds upward from the fixed typing baseline above the T-hammer for TITLE, SUBTITLE, and BODY,
 *   curling into a visible front-facing accordion fold at the top once lines approach/scroll past top
 * - Zero per-frame recompositions: all animated state is consumed in layout/draw phases with cached brushes
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MinimalTypewriterStage(
    scrollState: ScrollState,
    paperStyle: PaperStyle,
    lampOn: Boolean,
    reducedMotion: Boolean,
    hapticsEnabled: Boolean,
    caretXInContent: Float,
    caretTopInContent: Float,
    caretBottomInContent: Float,
    caretLineHeightPx: Float,
    hasValidCaretLayout: Boolean,
    isSelectionActive: Boolean,
    isFocused: Boolean,
    strikeTriggerToken: Int,
    carriageReturnToken: Int,
    autosavePulseToken: Int,
    onToggleLamp: () -> Unit,
    onStageMaxHeightPx: (Int) -> Unit,
    onPaperSizeChanged: (IntSize) -> Unit,
    onPaperPositioned: (LayoutCoordinates) -> Unit,
    onPaperContentPositioned: (LayoutCoordinates) -> Unit,
    onRequiredBottomReserveDpChanged: (Dp) -> Unit,
    paperTapModifier: Modifier,
    modifier: Modifier = Modifier,
    paperContent: @Composable BoxScope.() -> Unit
) {
    val colors = TypecraftTheme.colors
    val density = LocalDensity.current
    val animScope = rememberCoroutineScope()
    val hapticEngine = rememberTypewriterHapticEngine(enabled = hapticsEnabled)

    var stageCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var paperCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var latestPaperSize by remember { mutableStateOf(IntSize.Zero) }

    val motorXAnim = remember { Animatable(0f) }
    val paperTopYAnim = remember { Animatable(0f) }
    val hammerStrikeAnim = remember { Animatable(0f) }
    val impactPulseAnim = remember { Animatable(0f) }
    val lampProgressAnim = remember { Animatable(if (lampOn) 1f else 0f) }

    // Purpose-based LED channels
    val redLedAnim = remember { Animatable(0f) }
    val amberLedAnim = remember { Animatable(0f) }
    val greenPulseAnim = remember { Animatable(0f) }

    var hasInitialMotorAnchor by remember { mutableStateOf(false) }
    var hasInitialPaperAnchor by remember { mutableStateOf(false) }
    var lastHandledCarriageReturnToken by remember { mutableIntStateOf(carriageReturnToken) }
    var lastLampOn by remember { mutableStateOf(lampOn) }
    var lastTargetScroll by remember { mutableIntStateOf(-1) }

    // Conflated non-blocking animation jobs so rapid keystrokes never stall or queue up
    var paperTopJob by remember { mutableStateOf<Job?>(null) }
    var scrollJob by remember { mutableStateOf<Job?>(null) }
    var motorXJob by remember { mutableStateOf<Job?>(null) }
    var hammerJob by remember { mutableStateOf<Job?>(null) }
    var impactJob by remember { mutableStateOf<Job?>(null) }
    var redLedJob by remember { mutableStateOf<Job?>(null) }
    var amberLedJob by remember { mutableStateOf<Job?>(null) }
    var greenLedJob by remember { mutableStateOf<Job?>(null) }
    var lampGlowJob by remember { mutableStateOf<Job?>(null) }

    val marginXPx = with(density) { 24.dp.toPx() }
    val minPaperTopPx = with(density) { 26.dp.toPx() }
    val paperBottomMarginPx = with(density) { 10.dp.toPx() }
    val motorHeightPx = with(density) { 32.dp.toPx() }
    val hammerRestClearancePx = with(density) { 15.dp.toPx() }
    val rodThicknessPx = with(density) { 11.dp.toPx() }
    val maxPaperWidthPx = with(density) { 420.dp.toPx() }
    val nearTopRampPx = with(density) { 52.dp.toPx() }
    val foldScrollRangePx = with(density) { 44.dp.toPx() }

    val foldCrestPath = remember { Path() }
    val backFlapPath = remember { Path() }
    val droopCurvePath = remember { Path() }
    val lampConePath = remember { Path() }

    val tileRevision = rememberWarmedPaperTileRevision(paperStyle)
    val paperShape = remember(paperStyle.patternType, paperStyle.deckleAmplitudeDp, density) {
        when (paperStyle.patternType) {
            PaperPatternType.STAMP_STITCHED,
            PaperPatternType.POSTAGE_DARK_EDGE -> {
                val notchR = with(density) { 4.2.dp.toPx() }
                val notchPitch = with(density) { 12.5.dp.toPx() }
                GenericShape { size, _ ->
                    addPath(
                        PaperSurfaceRenderer.buildStampPerimeterPath(
                            w = size.width,
                            h = size.height,
                            notchRadiusPx = notchR,
                            notchPitchPx = notchPitch,
                            flatBottomEdge = false
                        )
                    )
                }
            }
            PaperPatternType.FOLDED_LETTER,
            PaperPatternType.DISTRESSED_PARCHMENT -> vintagePaperShape(
                topCornerPx = with(density) { 8.dp.toPx() },
                bottomCornerPx = with(density) { 8.dp.toPx() },
                deckleAmplitudePx = with(density) { paperStyle.deckleAmplitudeDp.dp.toPx() },
                foldSizePx = 0f,
                curlAmount = 0f
            )
            else -> RoundedCornerShape(
                topStart = 10.dp,
                topEnd = 10.dp,
                bottomStart = 18.dp,
                bottomEnd = 18.dp
            )
        }
    }

    // Prevent BasicTextField BringIntoView requests from fighting our fixed-baseline scroll control
    val noOpBringIntoViewSpec = remember {
        object : BringIntoViewSpec {
            override fun calculateScrollDistance(
                offset: Float,
                size: Float,
                containerSize: Float
            ): Float = 0f
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { stageCoords = it }
    ) {
        val stageHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val stageMaxH = stageHeightPx.roundToInt().coerceAtLeast(1)
        LaunchedEffect(stageMaxH) {
            onStageMaxHeightPx(stageMaxH)
        }

        val minRailStagePx = minOf(with(density) { 96.dp.toPx() }, stageHeightPx * 0.75f)
        val maxRailStagePx = (stageHeightPx - with(density) { 32.dp.toPx() }).coerceAtLeast(minRailStagePx)
        val fixedRailYInStage = (stageHeightPx * 0.75f).coerceIn(minRailStagePx, maxRailStagePx)
        val fixedBaselineYInStage = (fixedRailYInStage - motorHeightPx * 0.5f - hammerRestClearancePx)
            .coerceIn(minPaperTopPx.coerceAtMost(fixedRailYInStage), fixedRailYInStage)
        val paperBottomYInStage = (stageHeightPx - paperBottomMarginPx)
            .coerceIn(fixedRailYInStage.coerceAtMost(stageHeightPx), stageHeightPx)

        val paperBottomPadPx = (stageHeightPx - paperBottomYInStage)
            .coerceAtLeast(minOf(paperBottomMarginPx, stageHeightPx * 0.1f))
        val maxPaperTopAllowed = (stageHeightPx - paperBottomPadPx - with(density) { 36.dp.toPx() })
            .coerceAtLeast(minPaperTopPx)
        val paperTopMaxBound = minOf(fixedBaselineYInStage, maxPaperTopAllowed)
            .coerceAtLeast(minPaperTopPx)

        // Report required bottom spacer inside the paper scroll column so the last line can reach fixedBaselineY
        val requiredBottomReserveDp = with(density) {
            (paperBottomYInStage - fixedBaselineYInStage + 44.dp.toPx())
                .coerceAtLeast(136.dp.toPx())
                .toDp()
        }
        LaunchedEffect(requiredBottomReserveDp) {
            onRequiredBottomReserveDpChanged(requiredBottomReserveDp)
        }

        // Align active line (TITLE, SUBTITLE, or BODY) strictly to fixedBaselineYInStage;
        // only animate vertical scroll when the caret Y / target scroll actually changes.
        LaunchedEffect(
            caretBottomInContent,
            hasValidCaretLayout,
            stageHeightPx,
            fixedBaselineYInStage,
            scrollState.maxValue,
            scrollState.isScrollInProgress
        ) {
            if (stageHeightPx <= 4f || !hasValidCaretLayout) return@LaunchedEffect
            if (scrollState.isScrollInProgress) return@LaunchedEffect

            val maxPaperTopShift = (fixedBaselineYInStage - minPaperTopPx).coerceAtLeast(1f)
            val maxPaperTopForFields = (fixedBaselineYInStage - with(density) { 18.dp.toPx() })
                .coerceAtLeast(minPaperTopPx)
            val targetScroll = (caretBottomInContent - maxPaperTopShift)
                .roundToInt()
                .coerceIn(0, scrollState.maxValue.coerceAtLeast(0))
            val targetPaperTopY = (fixedBaselineYInStage - (caretBottomInContent - targetScroll.toFloat()))
                .coerceIn(minPaperTopPx.coerceAtMost(maxPaperTopForFields), minOf(maxPaperTopForFields, paperTopMaxBound))

            if (!hasInitialPaperAnchor) {
                hasInitialPaperAnchor = true
                paperTopYAnim.snapTo(targetPaperTopY)
                lastTargetScroll = targetScroll
                if (targetScroll != scrollState.value) {
                    scrollState.scrollTo(targetScroll)
                }
                return@LaunchedEffect
            }

            if (abs(paperTopYAnim.targetValue - targetPaperTopY) > 0.75f) {
                paperTopJob?.cancel()
                paperTopJob = animScope.launch {
                    paperTopYAnim.animateTo(
                        targetValue = targetPaperTopY,
                        animationSpec = if (reducedMotion) {
                            tween(durationMillis = 60)
                        } else {
                            spring(dampingRatio = 0.88f, stiffness = 700f)
                        }
                    )
                }
            }

            if (targetScroll != lastTargetScroll && abs(targetScroll - scrollState.value) > 1) {
                lastTargetScroll = targetScroll
                scrollJob?.cancel()
                scrollJob = animScope.launch {
                    if (reducedMotion) {
                        scrollState.scrollTo(targetScroll)
                    } else {
                        scrollState.animateScrollTo(
                            value = targetScroll,
                            animationSpec = spring(dampingRatio = 0.90f, stiffness = 640f)
                        )
                    }
                }
            }
        }

        // Track horizontal caret X across TITLE, SUBTITLE, and BODY with conflated spring animations
        LaunchedEffect(
            caretXInContent,
            latestPaperSize.width,
            hasValidCaretLayout,
            scrollState.isScrollInProgress,
            carriageReturnToken
        ) {
            val pw = latestPaperSize.width.toFloat()
            if (pw <= 0f || !hasValidCaretLayout) return@LaunchedEffect

            val clampedMarginX = minOf(marginXPx, pw * 0.5f)
            val clampedX = caretXInContent.coerceIn(
                clampedMarginX,
                (pw - clampedMarginX).coerceAtLeast(clampedMarginX)
            )

            val isCarriageReturnJump = carriageReturnToken != lastHandledCarriageReturnToken ||
                (hasInitialMotorAnchor && clampedX < motorXAnim.targetValue - with(density) { 36.dp.toPx() })
            lastHandledCarriageReturnToken = carriageReturnToken

            if (!hasInitialMotorAnchor) {
                hasInitialMotorAnchor = true
                motorXAnim.snapTo(clampedX)
                return@LaunchedEffect
            }

            if (scrollState.isScrollInProgress) {
                motorXJob?.cancel()
                motorXAnim.snapTo(clampedX)
                return@LaunchedEffect
            }

            val xSpec = when {
                reducedMotion -> tween<Float>(durationMillis = 55)
                isCarriageReturnJump -> spring(dampingRatio = 0.72f, stiffness = 580f)
                else -> spring(dampingRatio = 0.85f, stiffness = 1480f)
            }

            if (abs(motorXAnim.targetValue - clampedX) > 0.5f) {
                motorXJob?.cancel()
                motorXJob = animScope.launch {
                    motorXAnim.animateTo(clampedX, animationSpec = xSpec)
                }
            }
        }

        // LED 1 (Red/Coral ~90ms) + T-Hammer snap (~42ms up, ~60ms rebound) via conflated jobs
        LaunchedEffect(strikeTriggerToken) {
            if (strikeTriggerToken <= 0) return@LaunchedEffect
            redLedJob?.cancel()
            redLedJob = animScope.launch {
                redLedAnim.snapTo(1f)
                redLedAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 90, easing = FastOutSlowInEasing)
                )
            }
            if (!reducedMotion) {
                hammerJob?.cancel()
                hammerJob = animScope.launch {
                    hammerStrikeAnim.snapTo(0.10f)
                    hammerStrikeAnim.animateTo(
                        targetValue = 1.04f,
                        animationSpec = tween(durationMillis = 40, easing = FastOutLinearInEasing)
                    )
                    hammerStrikeAnim.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(dampingRatio = 0.68f, stiffness = 1280f)
                    )
                }
                impactJob?.cancel()
                impactJob = animScope.launch {
                    impactPulseAnim.snapTo(1f)
                    impactPulseAnim.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing)
                    )
                }
            }
        }

        // LED 2 (Amber ~300ms) on carriage return (Enter / line wrap) or auto-save
        LaunchedEffect(carriageReturnToken, autosavePulseToken) {
            if (carriageReturnToken <= 0 && autosavePulseToken <= 0) return@LaunchedEffect
            amberLedJob?.cancel()
            amberLedJob = animScope.launch {
                amberLedAnim.snapTo(1f)
                amberLedAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
                )
            }
        }

        // Lamp glow + LED 3 brief confirmation pulse when lamp toggles ON/OFF
        LaunchedEffect(lampOn) {
            lampGlowJob?.cancel()
            lampGlowJob = animScope.launch {
                lampProgressAnim.animateTo(
                    targetValue = if (lampOn) 1f else 0f,
                    animationSpec = tween(
                        durationMillis = if (reducedMotion) 60 else 280,
                        easing = FastOutSlowInEasing
                    )
                )
            }
            if (lampOn != lastLampOn) {
                lastLampOn = lampOn
                greenLedJob?.cancel()
                greenLedJob = animScope.launch {
                    greenPulseAnim.snapTo(1f)
                    greenPulseAnim.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
                    )
                }
            }
        }

        val paperBasePrimary = if (colors.isDark && !lampOn) {
            paperStyle.paperPrimary.copy(alpha = 0.94f)
        } else {
            paperStyle.paperPrimary
        }
        val paperBaseSecondary = paperStyle.paperSecondary

        fun computeFoldProgress(paperTopInStage: Float): Float {
            val nearTop = (1f - ((paperTopInStage - minPaperTopPx) / nearTopRampPx)).coerceIn(0f, 1f)
            val scrolled = (scrollState.value.toFloat() / foldScrollRangePx).coerceIn(0f, 1f)
            return maxOf(nearTop * 0.52f, scrolled).coerceIn(0f, 1f)
        }

        // Layer 1: Tucked back-flap peeking above the top accordion fold crest (unclipped by front paper)
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.width <= 1f || size.height <= 1f) return@Canvas
            val pCoords = paperCoords ?: return@Canvas
            val sCoords = stageCoords ?: return@Canvas
            if (!pCoords.isAttached || !sCoords.isAttached || latestPaperSize.width <= 0) return@Canvas

            val paperTopLeftInStage = sCoords.localPositionOf(pCoords, Offset.Zero)
            val foldProgress = computeFoldProgress(paperTopLeftInStage.y)
            val flapPeepPx = 18.dp.toPx() * foldProgress
            if (flapPeepPx < 1.5f) return@Canvas

            val pw = latestPaperSize.width.toFloat()
            val foldArchPx = 6.dp.toPx() * foldProgress
            val crestY = paperTopLeftInStage.y + foldArchPx
            val flapTopY = (crestY - flapPeepPx).coerceAtLeast(2.dp.toPx())
            val taperInset = (pw * 0.044f) * foldProgress

            backFlapPath.reset()
            backFlapPath.moveTo(paperTopLeftInStage.x + taperInset, flapTopY + 3.dp.toPx())
            backFlapPath.quadraticTo(
                paperTopLeftInStage.x + pw * 0.5f,
                flapTopY - 2.dp.toPx() * foldProgress,
                paperTopLeftInStage.x + pw - taperInset,
                flapTopY + 3.dp.toPx()
            )
            backFlapPath.lineTo(paperTopLeftInStage.x + pw - 1.5.dp.toPx(), crestY + 8.dp.toPx())
            backFlapPath.lineTo(paperTopLeftInStage.x + 1.5.dp.toPx(), crestY + 8.dp.toPx())
            backFlapPath.close()

            val flapEndY = (crestY + 8.dp.toPx()).coerceAtLeast(flapTopY + 1f)
            drawPath(
                path = backFlapPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        paperStyle.paperSecondary.copy(alpha = 0.85f),
                        paperStyle.paperSecondary
                    ),
                    startY = flapTopY,
                    endY = flapEndY
                )
            )
            // Darker tucked-back paper shadow + horizontal crease shadow band
            drawPath(
                path = backFlapPath,
                brush = Brush.verticalGradient(
                    0.00f to Color.Black.copy(alpha = (if (colors.isDark) 0.24f else 0.14f) * foldProgress),
                    0.45f to Color.Black.copy(alpha = (if (colors.isDark) 0.36f else 0.20f) * foldProgress),
                    1.00f to Color.Black.copy(alpha = (if (colors.isDark) 0.62f else 0.38f) * foldProgress),
                    startY = flapTopY,
                    endY = flapEndY
                )
            )
        }

        // Layer 2: Dynamic Cream Paper Sheet positioned strictly in the layout phase (zero recomposition)
        Box(
            modifier = Modifier
                .layout { measurable, constraints ->
                    val minTop = minPaperTopPx.coerceAtMost(paperTopMaxBound)
                    val topPx = if (hasInitialPaperAnchor) {
                        paperTopYAnim.value.coerceIn(minTop, paperTopMaxBound).roundToInt()
                    } else {
                        minTop.roundToInt()
                    }
                    val bottomPx = paperBottomYInStage.roundToInt().coerceAtLeast(topPx + 1)
                    val sheetHeightPx = (bottomPx - topPx).coerceAtLeast(1)
                    val sheetWidthPx = minOf(
                        (constraints.maxWidth * 0.88f).roundToInt(),
                        maxPaperWidthPx.roundToInt()
                    ).coerceAtLeast(1)
                    val placeable = measurable.measure(
                        Constraints.fixed(width = sheetWidthPx, height = sheetHeightPx)
                    )
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        val leftPx = ((constraints.maxWidth - sheetWidthPx) / 2).coerceAtLeast(0)
                        placeable.placeRelative(leftPx, topPx)
                    }
                }
                .onSizeChanged {
                    latestPaperSize = it
                    onPaperSizeChanged(it)
                }
                .onGloballyPositioned {
                    paperCoords = it
                    onPaperPositioned(it)
                }
                .graphicsLayer {
                    val scrollFrac = (scrollState.value.toFloat() / foldScrollRangePx).coerceIn(0f, 1f)
                    alpha = if (hasInitialPaperAnchor) 1f else 0f
                    transformOrigin = TransformOrigin(0.5f, 0.75f)
                    rotationX = if (reducedMotion) 0f else (-1.4f - scrollFrac * 1.4f)
                    cameraDistance = 14f * density.density
                }
                .drawWithCache {
                    val corner = CornerRadius(18.dp.toPx(), 18.dp.toPx())
                    val shadowColorOuter = colors.paperSheetEdgeShadow.copy(
                        alpha = if (colors.isDark) 0.60f else 0.22f
                    )
                    val shadowColorInner = colors.paperSheetEdgeShadow.copy(
                        alpha = if (colors.isDark) 0.72f else 0.30f
                    )
                    val paperGradient = Brush.verticalGradient(
                        colors = listOf(paperBasePrimary, paperBaseSecondary)
                    )
                    onDrawBehind {
                        drawRoundRect(
                            color = shadowColorOuter,
                            topLeft = Offset(-6.dp.toPx(), 10.dp.toPx()),
                            size = Size(size.width + 12.dp.toPx(), size.height + 2.dp.toPx()),
                            cornerRadius = corner
                        )
                        drawRoundRect(
                            color = shadowColorInner,
                            topLeft = Offset(1.dp.toPx(), 3.dp.toPx()),
                            size = Size((size.width - 2.dp.toPx()).coerceAtLeast(1f), size.height),
                            cornerRadius = corner
                        )
                    }
                }
                .clip(paperShape)
                .drawWithCache {
                    @Suppress("UNUSED_VARIABLE")
                    val rev = tileRevision
                    onDrawBehind {
                        PaperSurfaceRenderer.drawPaperBackdrop(
                            drawScope = this,
                            style = paperStyle,
                            isDarkContext = colors.isDark,
                            showRuledLines = paperStyle.ruledLinesEnabled,
                            showGrain = true,
                            drawOuterCutouts = false,
                            flatBottomEdge = false
                        )
                    }
                }
                .then(paperTapModifier)
        ) {
            // Paper-interior upward warm lamp spotlight, impact pulse & subtle caret alignment tick
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                if (w <= 1f || h <= 1f) return@Canvas

                val pCoords = paperCoords
                val sCoords = stageCoords
                val paperTopInStage = if (pCoords != null && sCoords != null && pCoords.isAttached && sCoords.isAttached) {
                    sCoords.localPositionOf(pCoords, Offset.Zero).y
                } else {
                    paperTopYAnim.value
                }
                val minRailInPaper = minOf(24.dp.toPx(), h)
                val railYInPaper = (fixedRailYInStage - paperTopInStage).coerceIn(minRailInPaper, h)
                val minBaselineInPaper = minOf(12.dp.toPx(), railYInPaper)
                val baselineYInPaper = (fixedBaselineYInStage - paperTopInStage).coerceIn(minBaselineInPaper, railYInPaper)
                val clampedMarginX = minOf(marginXPx, w * 0.5f)
                val motorX = motorXAnim.value.coerceIn(clampedMarginX, (w - clampedMarginX).coerceAtLeast(clampedMarginX))

                // 1. Warm lamp spotlight cone cast upward from the 3-LED typing motor
                val lampProgress = lampProgressAnim.value.coerceIn(0f, 1f)
                if (lampProgress > 0.01f) {
                    if (colors.isDark) {
                        drawRect(color = Color(0xFF0A0907).copy(alpha = 0.28f * lampProgress))
                    }

                    val lampOrigin = Offset(motorX, (railYInPaper - motorHeightPx * 0.4f).coerceAtLeast(0f))
                    val lampRadius = (h * 0.82f).coerceAtLeast(240.dp.toPx())
                    val halfTopSpread = w * 0.65f

                    lampConePath.reset()
                    lampConePath.moveTo(lampOrigin.x - 24.dp.toPx(), lampOrigin.y + 4.dp.toPx())
                    lampConePath.lineTo(lampOrigin.x - halfTopSpread, 0f)
                    lampConePath.lineTo(lampOrigin.x + halfTopSpread, 0f)
                    lampConePath.lineTo(lampOrigin.x + 24.dp.toPx(), lampOrigin.y + 4.dp.toPx())
                    lampConePath.close()

                    drawPath(
                        path = lampConePath,
                        brush = Brush.radialGradient(
                            0.0f to Color(0xFFFFF4DC).copy(alpha = (if (colors.isDark) 0.56f else 0.34f) * lampProgress),
                            0.42f to Color(0xFFFFE0A3).copy(alpha = (if (colors.isDark) 0.28f else 0.16f) * lampProgress),
                            1.0f to Color.Transparent,
                            center = lampOrigin,
                            radius = lampRadius
                        )
                    )
                } else if (colors.isDark) {
                    drawRect(color = Color(0xFF0D0B09).copy(alpha = 0.08f))
                }

                // 2. Impact pulse bloom right at the typed character coordinate on the fixed baseline
                val impactAlpha = impactPulseAnim.value.coerceIn(0f, 1f)
                if (impactAlpha > 0.03f) {
                    val minStrikeY = minOf(8.dp.toPx(), railYInPaper)
                    val strikeY = (baselineYInPaper - caretLineHeightPx * 0.25f).coerceIn(minStrikeY, railYInPaper)
                    val pulseR = 6.dp.toPx() + (1f - impactAlpha) * 9.dp.toPx()
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.0f to Color(0xFFFF6E5E).copy(alpha = 0.36f * impactAlpha),
                            0.55f to colors.spotlightCore.copy(alpha = 0.20f * impactAlpha),
                            1.0f to Color.Transparent,
                            center = Offset(motorX, strikeY),
                            radius = pulseR
                        ),
                        radius = pulseR,
                        center = Offset(motorX, strikeY)
                    )
                }

                // 3. Subtle thin caret alignment tick (clearer during selection or while focused)
                if (hasValidCaretLayout && (isFocused || isSelectionActive)) {
                    val caretX = caretXInContent.coerceIn(clampedMarginX, (w - clampedMarginX).coerceAtLeast(clampedMarginX))
                    val scrolledBotY = caretBottomInContent - scrollState.value.toFloat()
                    val scrolledTopY = caretTopInContent - scrollState.value.toFloat()
                    val minTopPad = minOf(4.dp.toPx(), h)
                    val maxTopPad = (h - 12.dp.toPx()).coerceAtLeast(minTopPad)
                    val topY = scrolledTopY.coerceIn(minTopPad, maxTopPad)
                    val minBotY = minOf(topY + 8.dp.toPx(), h)
                    val botY = scrolledBotY.coerceIn(minBotY, h)
                    val caretAlpha = if (isSelectionActive) 0.85f else 0.52f
                    drawLine(
                        color = colors.caretColor.copy(alpha = caretAlpha),
                        start = Offset(caretX, topY),
                        end = Offset(caretX, botY),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // Scrollable editorial fields container (clipped strictly to text content viewport)
            CompositionLocalProvider(LocalBringIntoViewSpec provides noOpBringIntoViewSpec) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .onGloballyPositioned(onPaperContentPositioned)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                    ) {
                        paperContent()
                    }
                }
            }

            // Prominent convex top accordion fold lip + lower gravity droop shading
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val bottomVignetteH = 22.dp.toPx().coerceIn(1f, (size.height * 0.22f).coerceAtLeast(1f))
                        val vigStartY = (size.height - bottomVignetteH).coerceAtLeast(0f)
                        val bottomVignetteBrush = Brush.verticalGradient(
                            colors = listOf(Color.Transparent, colors.paperInkPrimary.copy(alpha = 0.14f)),
                            startY = vigStartY,
                            endY = size.height.coerceAtLeast(vigStartY + 1f)
                        )
                        onDrawWithContent {
                            drawContent()
                            val w = size.width
                            val h = size.height
                            if (w <= 1f || h <= 1f) return@onDrawWithContent

                            val pCoords = paperCoords
                            val sCoords = stageCoords
                            val paperTopInStage = if (pCoords != null && sCoords != null && pCoords.isAttached && sCoords.isAttached) {
                                sCoords.localPositionOf(pCoords, Offset.Zero).y
                            } else {
                                paperTopYAnim.value
                            }
                            val foldProgress = computeFoldProgress(paperTopInStage)
                            val minRailInPaper = minOf(24.dp.toPx(), h)
                            val railYInPaper = (fixedRailYInStage - paperTopInStage).coerceIn(minRailInPaper, h)

                            // Prominent convex curved crest/lip along the top edge (~22.dp cylindrical gradient band)
                            if (foldProgress > 0.02f) {
                                val maxBandH = (h * 0.28f).coerceAtLeast(2f)
                                val bandHeight = (24.dp.toPx() * (0.45f + 0.55f * foldProgress)).coerceIn(2f, maxBandH)
                                val archLift = (5.dp.toPx() * foldProgress).coerceIn(0f, (bandHeight * 0.35f).coerceAtLeast(0f))

                                foldCrestPath.reset()
                                foldCrestPath.moveTo(0f, archLift)
                                foldCrestPath.quadraticTo(w * 0.5f, 0f, w, archLift)
                                foldCrestPath.lineTo(w, bandHeight)
                                foldCrestPath.quadraticTo(w * 0.5f, bandHeight - archLift * 0.3f, 0f, bandHeight)
                                foldCrestPath.close()

                                drawPath(
                                    path = foldCrestPath,
                                    brush = Brush.verticalGradient(
                                        0.00f to Color.Black.copy(alpha = (if (colors.isDark) 0.28f else 0.18f) * foldProgress),
                                        0.20f to Color.White.copy(alpha = 0.44f * foldProgress),
                                        0.48f to paperStyle.paperPrimary.copy(alpha = 0.20f * foldProgress),
                                        0.74f to colors.paperInkPrimary.copy(alpha = 0.14f * foldProgress),
                                        1.00f to Color.Transparent,
                                        startY = 0f,
                                        endY = bandHeight.coerceAtLeast(1f)
                                    )
                                )

                                // Specular curved ridge line at the convex fold peak
                                val safeCorner = minOf(8.dp.toPx(), w * 0.4f)
                                foldCrestPath.reset()
                                foldCrestPath.moveTo(safeCorner, archLift)
                                foldCrestPath.quadraticTo(w * 0.5f, 0.8.dp.toPx(), w - safeCorner, archLift)
                                drawPath(
                                    path = foldCrestPath,
                                    color = Color.White.copy(alpha = 0.42f * foldProgress),
                                    style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }

                            // Bottom Edge Gravity Droop shading below the fixed rail
                            val droopStart = (railYInPaper + rodThicknessPx * 0.45f).coerceIn(0f, h)
                            val droopHeight = (h - droopStart).coerceAtLeast(0f)
                            if (droopHeight > 4f) {
                                val archSag = 8.dp.toPx().coerceIn(0f, (droopHeight * 0.26f).coerceAtLeast(0f))
                                droopCurvePath.reset()
                                droopCurvePath.moveTo(0f, droopStart)
                                droopCurvePath.quadraticTo(w * 0.5f, droopStart + archSag, w, droopStart)
                                droopCurvePath.lineTo(w, h)
                                droopCurvePath.lineTo(0f, h)
                                droopCurvePath.close()

                                drawPath(
                                    path = droopCurvePath,
                                    brush = Brush.verticalGradient(
                                        0.0f to colors.paperInkPrimary.copy(alpha = 0.08f),
                                        0.26f to Color.White.copy(alpha = 0.14f),
                                        0.65f to Color.Transparent,
                                        1.0f to colors.paperInkSecondary.copy(alpha = 0.16f),
                                        startY = droopStart,
                                        endY = h.coerceAtLeast(droopStart + 1f)
                                    )
                                )
                            }

                            drawRect(
                                brush = bottomVignetteBrush,
                                topLeft = Offset(0f, vigStartY),
                                size = Size(w, bottomVignetteH)
                            )
                        }
                    }
            )
        }

        // Layer 3: Fixed Cylindrical Metallic Rod + T-Shaped Hammer + Sliding 3-LED Typing Motor (cached brushes)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val railY = fixedRailYInStage
                    val railLeft = 6.dp.toPx()
                    val railRight = (size.width - 6.dp.toPx()).coerceAtLeast(railLeft + 24f)
                    val rodTop = railY - rodThicknessPx * 0.5f
                    val rodBottom = railY + rodThicknessPx * 0.5f

                    val rodShadowBrush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = if (colors.isDark) 0.52f else 0.34f),
                            Color.Black.copy(alpha = if (colors.isDark) 0.20f else 0.12f),
                            Color.Transparent
                        ),
                        startY = rodBottom - 1.dp.toPx(),
                        endY = rodBottom + 6.dp.toPx()
                    )

                    val specMid1 = if (colors.isDark) Color(0xFF5A5A60) else Color(0xFF727278)
                    val specPeak = if (colors.isDark) Color(0xFF808088) else Color(0xFF9E9EA6)
                    val specFade = if (colors.isDark) Color(0xFF28282C) else Color(0xFF34343A)
                    val rodMetalBrush = Brush.verticalGradient(
                        0.00f to Color(0xFF1E1E1E),
                        0.18f to specMid1,
                        0.30f to specPeak,
                        0.44f to specFade,
                        0.68f to Color(0xFF0E0E10),
                        1.00f to Color(0xFF050505),
                        startY = rodTop,
                        endY = rodBottom.coerceAtLeast(rodTop + 1f)
                    )

                    val motorW = 72.dp.toPx()
                    val motorH = motorHeightPx
                    val motorTop = railY - motorH * 0.5f
                    val motorRadius = CornerRadius(motorH * 0.5f, motorH * 0.5f)
                    val motorBodyBrush = if (colors.isDark) {
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF2E3036), Color(0xFF17181B), Color(0xFF0E0F12)),
                            startY = motorTop,
                            endY = motorTop + motorH
                        )
                    } else {
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFFF2ECE4), Color(0xFFE7DFD3), Color(0xFFDDD4C8)),
                            startY = motorTop,
                            endY = motorTop + motorH
                        )
                    }
                    val motorRimColor = if (colors.isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.14f)
                    val motorShadowColor = Color.Black.copy(alpha = if (colors.isDark) 0.54f else 0.32f)
                    val socketRingColor = if (colors.isDark) Color(0xFF08090B) else Color(0xFFB7AEA2)

                    onDrawBehind {
                        if (size.width <= 1f || size.height <= 1f) return@onDrawBehind
                        val sCoords = stageCoords ?: return@onDrawBehind
                        val pCoords = paperCoords ?: return@onDrawBehind
                        if (!sCoords.isAttached || !pCoords.isAttached || latestPaperSize.width <= 0) return@onDrawBehind

                        val paperTopLeftInStage = sCoords.localPositionOf(pCoords, Offset.Zero)
                        val paperW = latestPaperSize.width.toFloat()
                        val clampedMarginX = minOf(marginXPx, paperW * 0.5f)
                        val motorXInStage = paperTopLeftInStage.x +
                            motorXAnim.value.coerceIn(clampedMarginX, (paperW - clampedMarginX).coerceAtLeast(clampedMarginX))

                        // 1. Soft cast shadow + 3D cylindrical metallic rod + end-caps
                        drawRect(
                            brush = rodShadowBrush,
                            topLeft = Offset(railLeft, rodBottom - 1.dp.toPx()),
                            size = Size(railRight - railLeft, 7.dp.toPx())
                        )
                        drawRoundRect(
                            brush = rodMetalBrush,
                            topLeft = Offset(railLeft, rodTop),
                            size = Size(railRight - railLeft, rodThicknessPx),
                            cornerRadius = CornerRadius(rodThicknessPx * 0.5f, rodThicknessPx * 0.5f)
                        )
                        val capW = 7.dp.toPx()
                        drawRoundRect(
                            color = Color(0xFF0B0B0D),
                            topLeft = Offset(railLeft, rodTop - 0.5.dp.toPx()),
                            size = Size(capW, rodThicknessPx + 1.dp.toPx()),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                        )
                        drawRoundRect(
                            color = Color(0xFF0B0B0D),
                            topLeft = Offset(railRight - capW, rodTop - 0.5.dp.toPx()),
                            size = Size(capW, rodThicknessPx + 1.dp.toPx()),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                        )

                        // 2. Guide Neck + T-Shaped Flat Metallic Hammer
                        val motorLeft = motorXInStage - motorW * 0.5f
                        val strikeProgress = hammerStrikeAnim.value.coerceIn(0f, 1.08f)
                        val neckW = 10.dp.toPx()
                        val neckH = 4.5.dp.toPx()
                        val neckTop = motorTop - neckH + 1.dp.toPx()

                        val restTipY = neckTop - 3.dp.toPx()
                        val strikeTargetY = (fixedBaselineYInStage - caretLineHeightPx * 0.16f)
                            .coerceAtMost(restTipY - 2.dp.toPx())
                        val currentTipY = restTipY + (strikeTargetY - restTipY) * strikeProgress

                        val stemWidth = 2.8.dp.toPx()
                        drawLine(
                            color = Color(0xFF3E4046),
                            start = Offset(motorXInStage, motorTop + 2.dp.toPx()),
                            end = Offset(motorXInStage, currentTipY),
                            strokeWidth = stemWidth,
                            cap = StrokeCap.Butt
                        )
                        drawLine(
                            color = Color(0xFF8E9096),
                            start = Offset(motorXInStage - 0.6.dp.toPx(), motorTop + 2.dp.toPx()),
                            end = Offset(motorXInStage - 0.6.dp.toPx(), currentTipY),
                            strokeWidth = 0.9.dp.toPx(),
                            cap = StrokeCap.Butt
                        )

                        val tBarW = 11.5.dp.toPx()
                        val tBarH = 3.2.dp.toPx()
                        drawRoundRect(
                            color = Color(0xFF2E3036),
                            topLeft = Offset(motorXInStage - tBarW * 0.5f, currentTipY - tBarH * 0.5f),
                            size = Size(tBarW, tBarH),
                            cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
                        )
                        drawLine(
                            color = Color(0xFFA8A6A0),
                            start = Offset(motorXInStage - tBarW * 0.45f, currentTipY - tBarH * 0.28f),
                            end = Offset(motorXInStage + tBarW * 0.45f, currentTipY - tBarH * 0.28f),
                            strokeWidth = 0.9.dp.toPx(),
                            cap = StrokeCap.Round
                        )

                        drawRoundRect(
                            color = Color(0xFF3B3D44),
                            topLeft = Offset(motorXInStage - neckW * 0.5f, neckTop),
                            size = Size(neckW, neckH + 2.dp.toPx()),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                        )

                        // 3. Sliding Pill-Shaped Typing Motor Body
                        drawRoundRect(
                            color = motorShadowColor,
                            topLeft = Offset(motorLeft, motorTop + 3.dp.toPx()),
                            size = Size(motorW, motorH),
                            cornerRadius = motorRadius
                        )
                        drawRoundRect(
                            brush = motorBodyBrush,
                            topLeft = Offset(motorLeft, motorTop),
                            size = Size(motorW, motorH),
                            cornerRadius = motorRadius
                        )
                        drawRoundRect(
                            color = motorRimColor,
                            topLeft = Offset(motorLeft, motorTop),
                            size = Size(motorW, motorH),
                            cornerRadius = motorRadius,
                            style = Stroke(width = 0.9.dp.toPx())
                        )

                        // 4. Functional 3-LED Status Indicators on left-center face
                        val ledSpacing = 8.5.dp.toPx()
                        val ledBaseX = motorXInStage - 14.dp.toPx()
                        val ledRadius = 2.1.dp.toPx()
                        val ledGlowRadius = 6.8.dp.toPx()

                        fun drawStatusLed(
                            cx: Float,
                            activeColor: Color,
                            dimColor: Color,
                            intensity: Float
                        ) {
                            val center = Offset(cx, railY)
                            val f = intensity.coerceIn(0f, 1f)
                            drawCircle(
                                color = socketRingColor,
                                radius = ledRadius + 0.8.dp.toPx(),
                                center = center
                            )
                            if (f > 0.03f) {
                                drawCircle(
                                    color = activeColor.copy(alpha = 0.24f * f),
                                    radius = ledGlowRadius,
                                    center = center
                                )
                            }
                            drawCircle(
                                color = dimColor,
                                radius = ledRadius,
                                center = center
                            )
                            if (f > 0.03f) {
                                drawCircle(
                                    color = activeColor.copy(alpha = (0.35f + 0.65f * f).coerceIn(0f, 1f)),
                                    radius = ledRadius,
                                    center = center
                                )
                            }
                        }

                        drawStatusLed(
                            cx = ledBaseX,
                            activeColor = Color(0xFFFF685B),
                            dimColor = if (colors.isDark) Color(0xFF3E2626) else Color(0xFF9C8480),
                            intensity = redLedAnim.value
                        )
                        drawStatusLed(
                            cx = ledBaseX + ledSpacing,
                            activeColor = Color(0xFFFFCA52),
                            dimColor = if (colors.isDark) Color(0xFF3D3422) else Color(0xFF9C9076),
                            intensity = amberLedAnim.value
                        )
                        val greenIntensity = if (lampOn) {
                            (0.76f + 0.24f * greenPulseAnim.value).coerceIn(0f, 1f)
                        } else {
                            0.08f * greenPulseAnim.value
                        }
                        drawStatusLed(
                            cx = ledBaseX + ledSpacing * 2f,
                            activeColor = Color(0xFF4ADE80),
                            dimColor = if (colors.isDark) Color(0xFF22362B) else Color(0xFF7D8E82),
                            intensity = greenIntensity
                        )
                    }
                }
        )

        // Clickable hit target aligned in placement phase over the sliding Typing Motor (never recomposes)
        val hitW = 84.dp
        val hitH = 44.dp
        val hitWPx = with(density) { hitW.toPx() }
        val hitHPx = with(density) { hitH.toPx() }
        val motorInteraction = remember { MutableInteractionSource() }

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset {
                    val sCoords = stageCoords
                    val pCoords = paperCoords
                    val pw = latestPaperSize.width.toFloat()
                    if (sCoords == null || pCoords == null || !sCoords.isAttached || !pCoords.isAttached || pw <= 0f) {
                        IntOffset(-10000, -10000)
                    } else {
                        val paperTopLeftInStage = sCoords.localPositionOf(pCoords, Offset.Zero)
                        val clampedMarginX = minOf(marginXPx, pw * 0.5f)
                        val mx = paperTopLeftInStage.x + motorXAnim.value.coerceIn(
                            clampedMarginX,
                            (pw - clampedMarginX).coerceAtLeast(clampedMarginX)
                        )
                        IntOffset(
                            x = (mx - hitWPx * 0.5f).roundToInt(),
                            y = (fixedRailYInStage - hitHPx * 0.5f).roundToInt()
                        )
                    }
                }
                .size(width = hitW, height = hitH)
                .clip(RoundedCornerShape(999.dp))
                .clickable(
                    interactionSource = motorInteraction,
                    indication = null,
                    role = Role.Switch,
                    onClick = {
                        hapticEngine.trigger(TypewriterHapticEvent.CONTROL_DETENT)
                        onToggleLamp()
                    }
                )
                .semantics {
                    contentDescription = if (lampOn) {
                        "Turn typing motor lamp off"
                    } else {
                        "Turn typing motor lamp on"
                    }
                }
        )
    }
}

/**
 * Compact rounded pill bar (`height ~44.dp`) shown above the keyboard in Minimal Mode.
 * Displays essential monochrome icons: Undo, Redo, Bold, Italic, Checklist, Lamp toggle,
 * Studio Controls (`Tune`), and Settings.
 */
@Composable
fun MinimalToolPillBar(
    visible: Boolean,
    isBodyFocused: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    isBoldActive: Boolean,
    isItalicActive: Boolean,
    isChecklistActive: Boolean,
    lampOn: Boolean,
    hapticsEnabled: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onToggleBold: () -> Unit,
    onToggleItalic: () -> Unit,
    onToggleChecklist: () -> Unit,
    onToggleLamp: () -> Unit,
    onOpenStudioSheet: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TypecraftTheme.colors
    val hapticEngine = rememberTypewriterHapticEngine(enabled = hapticsEnabled)

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .height(44.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(colors.surfaceElevated.copy(alpha = 0.96f))
                    .border(0.75.dp, colors.hairlineBorder, RoundedCornerShape(999.dp))
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MinimalPillIconButton(
                    icon = Icons.AutoMirrored.Rounded.Undo,
                    contentDescription = "Undo",
                    active = false,
                    enabled = canUndo,
                    onClick = {
                        hapticEngine.trigger(TypewriterHapticEvent.CONTROL_DETENT)
                        onUndo()
                    }
                )
                MinimalPillIconButton(
                    icon = Icons.AutoMirrored.Rounded.Redo,
                    contentDescription = "Redo",
                    active = false,
                    enabled = canRedo,
                    onClick = {
                        hapticEngine.trigger(TypewriterHapticEvent.CONTROL_DETENT)
                        onRedo()
                    }
                )

                MinimalPillDivider()

                MinimalPillIconButton(
                    icon = Icons.Rounded.FormatBold,
                    contentDescription = "Bold",
                    active = isBodyFocused && isBoldActive,
                    enabled = isBodyFocused,
                    onClick = {
                        hapticEngine.trigger(TypewriterHapticEvent.CONTROL_DETENT)
                        onToggleBold()
                    }
                )
                MinimalPillIconButton(
                    icon = Icons.Rounded.FormatItalic,
                    contentDescription = "Italic",
                    active = isBodyFocused && isItalicActive,
                    enabled = isBodyFocused,
                    onClick = {
                        hapticEngine.trigger(TypewriterHapticEvent.CONTROL_DETENT)
                        onToggleItalic()
                    }
                )
                MinimalPillIconButton(
                    icon = Icons.Rounded.CheckBox,
                    contentDescription = "Checklist",
                    active = isBodyFocused && isChecklistActive,
                    enabled = isBodyFocused,
                    onClick = {
                        hapticEngine.trigger(TypewriterHapticEvent.CONTROL_DETENT)
                        onToggleChecklist()
                    }
                )

                MinimalPillDivider()

                MinimalPillIconButton(
                    icon = if (lampOn) Icons.Rounded.Lightbulb else Icons.Outlined.Lightbulb,
                    contentDescription = if (lampOn) "Turn lamp off" else "Turn lamp on",
                    active = lampOn,
                    enabled = true,
                    onClick = {
                        hapticEngine.trigger(TypewriterHapticEvent.CONTROL_DETENT)
                        onToggleLamp()
                    }
                )
                MinimalPillIconButton(
                    icon = Icons.Rounded.Tune,
                    contentDescription = "Open studio controls",
                    active = false,
                    enabled = true,
                    onClick = {
                        hapticEngine.trigger(TypewriterHapticEvent.CONTROL_DETENT)
                        onOpenStudioSheet()
                    }
                )
                MinimalPillIconButton(
                    icon = Icons.Rounded.Settings,
                    contentDescription = "Open settings",
                    active = false,
                    enabled = true,
                    onClick = {
                        hapticEngine.trigger(TypewriterHapticEvent.CONTROL_DETENT)
                        onOpenSettings()
                    }
                )
            }
        }
    }
}

@Composable
private fun MinimalPillDivider() {
    val colors = TypecraftTheme.colors
    Box(
        modifier = Modifier
            .padding(horizontal = 3.dp)
            .width(1.dp)
            .height(16.dp)
            .background(colors.hairlineBorder)
    )
}

@Composable
private fun MinimalPillIconButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val bgColor = if (active) colors.inkPrimary.copy(alpha = 0.12f) else Color.Transparent
    val tint = when {
        !enabled -> colors.inkMuted.copy(alpha = 0.40f)
        active -> colors.inkPrimary
        else -> colors.inkSecondary
    }

    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(bgColor)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(17.dp)
        )
    }
}
