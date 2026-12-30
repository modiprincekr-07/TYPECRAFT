package com.typewriter.notes.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.typewriter.notes.app.engine.haptics.TypewriterHapticEvent
import com.typewriter.notes.app.engine.haptics.rememberTypewriterHapticEngine
import com.typewriter.notes.app.studio.paper.PaperStyle
import com.typewriter.notes.app.studio.render.PaperSurfaceRenderer
import com.typewriter.notes.app.ui.theme.TypecraftTheme
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Minimal Mode typewriter editor stage:
 * - Centered gravity-curved cream/off-white paper sheet (`0.88f` width, max `420.dp`)
 * - Sleek horizontal black rail sitting right below the active typing line
 * - Sliding 3-LED Typing Motor mounted on the rail, tracking the caret X with springs
 *   and zipping back rapidly on carriage return; clickable to toggle warm upward lamp light
 * - Slim metallic typing hammer snapping upward ~80ms onto the typed character coordinate
 */
@Composable
fun MinimalTypewriterStage(
    scrollState: ScrollState,
    paperStyle: PaperStyle,
    lampOn: Boolean,
    reducedMotion: Boolean,
    hapticsEnabled: Boolean,
    caretXInPaper: Float,
    caretTopInPaper: Float,
    caretBottomInPaper: Float,
    caretLineHeightPx: Float,
    isSelectionActive: Boolean,
    isFocused: Boolean,
    strikeTriggerToken: Int,
    carriageReturnToken: Int,
    onToggleLamp: () -> Unit,
    onStageMaxHeightPx: (Int) -> Unit,
    onPaperSizeChanged: (IntSize) -> Unit,
    onPaperPositioned: (LayoutCoordinates) -> Unit,
    onPaperContentPositioned: (LayoutCoordinates) -> Unit,
    paperTapModifier: Modifier,
    modifier: Modifier = Modifier,
    paperContent: @Composable BoxScope.() -> Unit
) {
    val colors = TypecraftTheme.colors
    val density = LocalDensity.current
    val hapticEngine = rememberTypewriterHapticEngine(enabled = hapticsEnabled)

    var stageCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var paperCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var paperSize by remember { mutableStateOf(IntSize.Zero) }

    val motorXAnim = remember { Animatable(0f) }
    val railYAnim = remember { Animatable(0f) }
    val hammerStrikeAnim = remember { Animatable(0f) }
    val impactPulseAnim = remember { Animatable(0f) }

    var hasInitialMotorAnchor by remember { mutableStateOf(false) }
    var lastHandledCarriageReturnToken by remember { mutableStateOf(carriageReturnToken) }
    var currentRailYInPaper by remember { mutableFloatStateOf(0f) }

    val lampProgress by animateFloatAsState(
        targetValue = if (lampOn) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 60 else 300,
            easing = FastOutSlowInEasing
        ),
        label = "minimalLampGlow"
    )

    val railGapPx = with(density) { 11.dp.toPx() }
    val minRailYPx = with(density) { 46.dp.toPx() }
    val bottomMotorDroopReservePx = with(density) { 96.dp.toPx() }
    val marginXPx = with(density) { 24.dp.toPx() }

    // Synchronize typing motor X & rail Y strictly with real caret coordinates
    LaunchedEffect(
        caretXInPaper,
        caretBottomInPaper,
        paperSize,
        scrollState.isScrollInProgress,
        carriageReturnToken
    ) {
        if (paperSize.width <= 0 || paperSize.height <= 0) return@LaunchedEffect

        val clampedX = caretXInPaper.coerceIn(
            marginXPx,
            (paperSize.width.toFloat() - marginXPx).coerceAtLeast(marginXPx)
        )
        val maxRailYPx = (paperSize.height.toFloat() - bottomMotorDroopReservePx).coerceAtLeast(minRailYPx)
        val clampedRailY = (caretBottomInPaper + railGapPx).coerceIn(minRailYPx, maxRailYPx)
        currentRailYInPaper = clampedRailY

        val isCarriageReturnJump = carriageReturnToken != lastHandledCarriageReturnToken ||
            (hasInitialMotorAnchor && clampedX < motorXAnim.targetValue - with(density) { 36.dp.toPx() })
        lastHandledCarriageReturnToken = carriageReturnToken

        if (!hasInitialMotorAnchor) {
            hasInitialMotorAnchor = true
            motorXAnim.snapTo(clampedX)
            railYAnim.snapTo(clampedRailY)
            return@LaunchedEffect
        }

        if (scrollState.isScrollInProgress) {
            motorXAnim.snapTo(clampedX)
            railYAnim.snapTo(clampedRailY)
            return@LaunchedEffect
        }

        val xSpec = when {
            reducedMotion -> tween<Float>(durationMillis = 55)
            isCarriageReturnJump -> spring(dampingRatio = 0.72f, stiffness = 560f)
            else -> spring(dampingRatio = 0.84f, stiffness = 1350f)
        }
        val ySpec = when {
            reducedMotion -> tween<Float>(durationMillis = 55)
            else -> spring(dampingRatio = 0.88f, stiffness = 780f)
        }

        coroutineScope {
            if (abs(motorXAnim.targetValue - clampedX) > 0.5f) {
                launch { motorXAnim.animateTo(clampedX, animationSpec = xSpec) }
            }
            if (abs(railYAnim.targetValue - clampedRailY) > 0.5f) {
                launch { railYAnim.animateTo(clampedRailY, animationSpec = ySpec) }
            }
        }
    }

    // Fast (~85ms) mechanical typing hammer snap + impact pulse on every committed character
    LaunchedEffect(strikeTriggerToken) {
        if (strikeTriggerToken <= 0 || reducedMotion) return@LaunchedEffect
        hammerStrikeAnim.snapTo(0.08f)
        impactPulseAnim.snapTo(0f)
        coroutineScope {
            launch {
                hammerStrikeAnim.animateTo(
                    targetValue = 1.06f,
                    animationSpec = tween(durationMillis = 32, easing = FastOutLinearInEasing)
                )
                hammerStrikeAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = 0.68f, stiffness = 1050f)
                )
            }
            launch {
                impactPulseAnim.snapTo(1f)
                impactPulseAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 135, easing = FastOutSlowInEasing)
                )
            }
        }
    }

    val droopCurvePath = remember { Path() }
    val lampConePath = remember { Path() }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { stageCoords = it },
        contentAlignment = Alignment.TopCenter
    ) {
        val stageMaxH = with(density) { maxHeight.toPx() }.roundToInt().coerceAtLeast(1)
        LaunchedEffect(stageMaxH) {
            onStageMaxHeightPx(stageMaxH)
        }

        val paperBasePrimary = if (colors.isDark && !lampOn) {
            // Calm off-white cream tone when lamp is switched off in dark mode
            paperStyle.paperPrimary.copy(alpha = 0.94f)
        } else {
            paperStyle.paperPrimary
        }
        val paperBaseSecondary = paperStyle.paperSecondary

        val paperShape = RoundedCornerShape(
            topStart = 12.dp,
            topEnd = 12.dp,
            bottomStart = 18.dp,
            bottomEnd = 18.dp
        )

        // Centered gravity-curved cream/off-white paper sheet (0.88f width, max 420.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .widthIn(max = 420.dp)
                .fillMaxHeight()
                .padding(top = 4.dp, bottom = 10.dp)
                .onSizeChanged {
                    paperSize = it
                    onPaperSizeChanged(it)
                }
                .onGloballyPositioned {
                    paperCoords = it
                    onPaperPositioned(it)
                }
                .graphicsLayer {
                    val scrollFrac = if (scrollState.maxValue > 0) {
                        (scrollState.value.toFloat() / scrollState.maxValue.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    transformOrigin = TransformOrigin(0.5f, 0.72f)
                    rotationX = if (reducedMotion) 0f else (-1.6f - scrollFrac * 1.8f)
                    cameraDistance = 14f * density.density
                }
                .drawBehind {
                    val corner = CornerRadius(18.dp.toPx(), 18.dp.toPx())
                    // Deep studio drop shadow expanding softly at the gravity-drooped bottom
                    drawRoundRect(
                        color = colors.paperSheetEdgeShadow.copy(
                            alpha = if (colors.isDark) 0.60f else 0.22f
                        ),
                        topLeft = Offset(-6.dp.toPx(), 10.dp.toPx()),
                        size = Size(size.width + 12.dp.toPx(), size.height + 2.dp.toPx()),
                        cornerRadius = corner
                    )
                    drawRoundRect(
                        color = colors.paperSheetEdgeShadow.copy(
                            alpha = if (colors.isDark) 0.72f else 0.30f
                        ),
                        topLeft = Offset(1.dp.toPx(), 3.dp.toPx()),
                        size = Size((size.width - 2.dp.toPx()).coerceAtLeast(1f), size.height),
                        cornerRadius = corner
                    )
                }
                .clip(paperShape)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(paperBasePrimary, paperBaseSecondary)
                    )
                )
                .then(paperTapModifier)
        ) {
            PaperGrainOverlay(
                grainColor = paperStyle.grainColor,
                grainAlpha = paperStyle.grainAlpha * 0.85f
            )

            // Paper surface details + upward warm lamp spotlight + typing hammer + subtle caret
            Canvas(modifier = Modifier.fillMaxSize()) {
                PaperSurfaceRenderer.drawPaperEdgeShading(
                    drawScope = this,
                    style = paperStyle,
                    isDarkContext = colors.isDark
                )

                val w = size.width
                val h = size.height
                val motorX = motorXAnim.value.coerceIn(18.dp.toPx(), (w - 18.dp.toPx()).coerceAtLeast(18.dp.toPx()))
                val railY = railYAnim.value.coerceIn(minRailYPx, (h - 40.dp.toPx()).coerceAtLeast(minRailYPx))

                // 1. Warm lamp spotlight cone cast upward from the 3-LED typing motor
                if (lampProgress > 0.01f) {
                    if (colors.isDark) {
                        drawRect(
                            color = Color(0xFF0A0907).copy(alpha = 0.28f * lampProgress)
                        )
                    }

                    val lampOrigin = Offset(motorX, (railY - 12.dp.toPx()).coerceAtLeast(0f))
                    val lampRadius = (h * 0.78f).coerceAtLeast(240.dp.toPx())
                    val halfTopSpread = w * 0.62f

                    lampConePath.reset()
                    lampConePath.moveTo(lampOrigin.x - 22.dp.toPx(), lampOrigin.y + 4.dp.toPx())
                    lampConePath.lineTo((lampOrigin.x - halfTopSpread), 0f)
                    lampConePath.lineTo((lampOrigin.x + halfTopSpread), 0f)
                    lampConePath.lineTo(lampOrigin.x + 22.dp.toPx(), lampOrigin.y + 4.dp.toPx())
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
                    // Muted calm ambient shade when lamp is toggled OFF
                    drawRect(color = Color(0xFF0D0B09).copy(alpha = 0.08f))
                }

                // 2. Slim metallic typing hammer extending upward from motor top-center to active character
                val strikeProgress = hammerStrikeAnim.value.coerceIn(0f, 1.12f)
                val motorTopY = railY - 11.dp.toPx()
                val restTipY = (motorTopY - 4.dp.toPx()).coerceAtLeast(0f)
                val strikeTargetY = (caretBottomInPaper - caretLineHeightPx * 0.22f)
                    .coerceIn(8.dp.toPx(), (railY - 2.dp.toPx()).coerceAtLeast(8.dp.toPx()))
                val currentTipY = restTipY + (strikeTargetY - restTipY) * strikeProgress

                val armBaseLeft = Offset(motorX - 3.2.dp.toPx(), motorTopY + 3.dp.toPx())
                val armBaseRight = Offset(motorX + 3.2.dp.toPx(), motorTopY + 3.dp.toPx())
                val armTipCenter = Offset(motorX, currentTipY)

                if (strikeProgress > 0.02f) {
                    // Slim tapered steel shaft
                    drawLine(
                        color = Color(0xFF1F2126).copy(alpha = 0.45f + 0.45f * strikeProgress),
                        start = Offset(motorX, motorTopY + 2.dp.toPx()),
                        end = armTipCenter,
                        strokeWidth = 2.4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color(0xFFB8B4AA).copy(alpha = 0.55f + 0.40f * strikeProgress),
                        start = Offset(motorX - 0.5.dp.toPx(), motorTopY + 2.dp.toPx()),
                        end = Offset(motorX - 0.3.dp.toPx(), currentTipY),
                        strokeWidth = 1.0.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    // Compact striker head slug
                    drawRoundRect(
                        color = Color(0xFF2B2D33),
                        topLeft = Offset(motorX - 3.0.dp.toPx(), currentTipY - 2.4.dp.toPx()),
                        size = Size(6.0.dp.toPx(), 4.2.dp.toPx()),
                        cornerRadius = CornerRadius(1.2.dp.toPx(), 1.2.dp.toPx())
                    )
                } else {
                    // Dormant typebar tip resting neatly at top-center of motor
                    drawLine(
                        color = Color(0xFF2C2E33),
                        start = armBaseLeft,
                        end = Offset(motorX, restTipY),
                        strokeWidth = 1.4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color(0xFF2C2E33),
                        start = armBaseRight,
                        end = Offset(motorX, restTipY),
                        strokeWidth = 1.4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Impact pulse bloom right at the typed character coordinate
                val impactAlpha = impactPulseAnim.value.coerceIn(0f, 1f)
                if (impactAlpha > 0.03f) {
                    val pulseR = 6.dp.toPx() + (1f - impactAlpha) * 8.dp.toPx()
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.0f to colors.capsuleAccent.copy(alpha = 0.42f * impactAlpha),
                            0.55f to colors.spotlightCore.copy(alpha = 0.20f * impactAlpha),
                            1.0f to Color.Transparent,
                            center = Offset(motorX, strikeTargetY),
                            radius = pulseR
                        ),
                        radius = pulseR,
                        center = Offset(motorX, strikeTargetY)
                    )
                }

                // Subtle thin caret alignment tick (clearer during selection or while focused)
                if (isFocused || isSelectionActive) {
                    val caretAlpha = if (isSelectionActive) 0.85f else 0.58f
                    val topY = caretTopInPaper.coerceIn(4.dp.toPx(), (h - 12.dp.toPx()).coerceAtLeast(4.dp.toPx()))
                    val botY = caretBottomInPaper.coerceIn(topY + 8.dp.toPx(), (h - 4.dp.toPx()).coerceAtLeast(topY + 8.dp.toPx()))
                    drawLine(
                        color = colors.caretColor.copy(alpha = caretAlpha),
                        start = Offset(caretXInPaper, topY),
                        end = Offset(caretXInPaper, botY),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // Scrollable editorial fields container
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned(onPaperContentPositioned)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(bottom = 104.dp)
                ) {
                    paperContent()
                }
            }

            // Gravity-curved lower droop shading overlay (below the rail) + crisp bottom edge
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        drawContent()
                    }
            ) {
                val w = size.width
                val h = size.height
                val railY = railYAnim.value.coerceIn(minRailYPx, (h - 40.dp.toPx()).coerceAtLeast(minRailYPx))

                // Curved droop band right below the rail simulating paper bending forward under gravity
                val droopStart = (railY + 8.dp.toPx()).coerceAtMost(h)
                val droopHeight = (h - droopStart).coerceAtLeast(0f)
                if (droopHeight > 4f) {
                    val archSag = 10.dp.toPx().coerceAtMost(droopHeight * 0.28f)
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
                            0.24f to Color.White.copy(alpha = 0.14f),
                            0.65f to Color.Transparent,
                            1.0f to colors.paperInkSecondary.copy(alpha = 0.18f),
                            startY = droopStart,
                            endY = h
                        )
                    )
                }

                // Soft underside bottom-edge shadow curve
                val bottomVignetteH = 24.dp.toPx().coerceAtMost(h * 0.22f)
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, colors.paperInkPrimary.copy(alpha = 0.13f)),
                        startY = (h - bottomVignetteH).coerceAtLeast(0f),
                        endY = h
                    ),
                    topLeft = Offset(0f, (h - bottomVignetteH).coerceAtLeast(0f)),
                    size = Size(w, bottomVignetteH)
                )
            }
        }

        // Full-stage overlay: Horizontal Black Rail + Sliding 3-LED Typing Motor (spans paper width + end caps)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val sCoords = stageCoords ?: return@Canvas
            val pCoords = paperCoords ?: return@Canvas
            if (!sCoords.isAttached || !pCoords.isAttached || paperSize.width <= 0) return@Canvas

            val paperTopLeftInStage = sCoords.localPositionOf(pCoords, Offset.Zero)
            val paperW = paperSize.width.toFloat()
            val railYInStage = paperTopLeftInStage.y +
                railYAnim.value.coerceIn(minRailYPx, (paperSize.height - 40.dp.toPx()).coerceAtLeast(minRailYPx))
            val motorXInStage = paperTopLeftInStage.x +
                motorXAnim.value.coerceIn(marginXPx, (paperW - marginXPx).coerceAtLeast(marginXPx))

            val railLeft = (paperTopLeftInStage.x - 10.dp.toPx()).coerceAtLeast(6.dp.toPx())
            val railRight = (paperTopLeftInStage.x + paperW + 10.dp.toPx()).coerceAtMost(size.width - 6.dp.toPx())
            val railThickness = 5.5.dp.toPx()

            // Soft drop shadow beneath the horizontal black rail
            drawLine(
                color = Color.Black.copy(alpha = 0.36f),
                start = Offset(railLeft, railYInStage + 2.dp.toPx()),
                end = Offset(railRight, railYInStage + 2.dp.toPx()),
                strokeWidth = railThickness + 1.5.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Sleek horizontal black metal rail with subtle specular top edge & rounded end-caps
            drawLine(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF2D2F34), Color(0xFF0E0F12), Color(0xFF050507)),
                    startY = railYInStage - railThickness * 0.5f,
                    endY = railYInStage + railThickness * 0.5f
                ),
                start = Offset(railLeft, railYInStage),
                end = Offset(railRight, railYInStage),
                strokeWidth = railThickness,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White.copy(alpha = 0.14f),
                start = Offset(railLeft + 4.dp.toPx(), railYInStage - railThickness * 0.30f),
                end = Offset(railRight - 4.dp.toPx(), railYInStage - railThickness * 0.30f),
                strokeWidth = 0.8.dp.toPx(),
                cap = StrokeCap.Round
            )

            // End-cap rings
            val capRadius = 3.5.dp.toPx()
            drawCircle(color = Color(0xFF222429), radius = capRadius, center = Offset(railLeft, railYInStage))
            drawCircle(color = Color(0xFF222429), radius = capRadius, center = Offset(railRight, railYInStage))

            // Sliding 3-LED Typing Motor (compact rounded pill carriage)
            val motorW = 58.dp.toPx()
            val motorH = 22.dp.toPx()
            val motorLeft = motorXInStage - motorW * 0.5f
            val motorTop = railYInStage - motorH * 0.5f
            val motorRadius = CornerRadius(motorH * 0.5f, motorH * 0.5f)

            // Motor shadow
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.45f),
                topLeft = Offset(motorLeft, motorTop + 2.5.dp.toPx()),
                size = Size(motorW, motorH),
                cornerRadius = motorRadius
            )

            // Motor matte obsidian body
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF2E3036), Color(0xFF141519), Color(0xFF0A0B0D)),
                    startY = motorTop,
                    endY = motorTop + motorH
                ),
                topLeft = Offset(motorLeft, motorTop),
                size = Size(motorW, motorH),
                cornerRadius = motorRadius
            )

            // Crisp metallic rim
            drawRoundRect(
                color = Color.White.copy(alpha = 0.16f),
                topLeft = Offset(motorLeft, motorTop),
                size = Size(motorW, motorH),
                cornerRadius = motorRadius,
                style = Stroke(width = 0.9.dp.toPx())
            )

            // 3 tiny circular LED dots on the face of the typing motor
            val ledSpacing = 8.5.dp.toPx()
            val ledRadius = 1.9.dp.toPx()
            val ledGlowRadius = 6.5.dp.toPx()
            for (idx in -1..1) {
                val lx = motorXInStage + idx * ledSpacing
                val ly = railYInStage
                val ledCenter = Offset(lx, ly)

                if (lampProgress > 0.03f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFFFD882).copy(alpha = 0.78f * lampProgress),
                                Color(0xFFFF9F2E).copy(alpha = 0.25f * lampProgress),
                                Color.Transparent
                            ),
                            center = ledCenter,
                            radius = ledGlowRadius
                        ),
                        radius = ledGlowRadius,
                        center = ledCenter
                    )
                }

                // Dormant / lit LED core
                drawCircle(
                    color = if (lampProgress > 0.03f) {
                        Color(0xFF3E352A).copy(alpha = 1f - lampProgress * 0.7f)
                    } else {
                        Color(0xFF3A3C42)
                    },
                    radius = ledRadius,
                    center = ledCenter
                )
                if (lampProgress > 0.03f) {
                    drawCircle(
                        color = Color(0xFFFFECC2).copy(alpha = (0.35f + 0.65f * lampProgress).coerceIn(0f, 1f)),
                        radius = ledRadius,
                        center = ledCenter
                    )
                }
            }
        }

        // Clickable hit target aligned dynamically over the sliding Typing Motor to toggle Lamp Light
        if (stageCoords != null && paperCoords != null && paperSize.width > 0) {
            val sCoords = stageCoords!!
            val pCoords = paperCoords!!
            if (sCoords.isAttached && pCoords.isAttached) {
                val paperTopLeftInStage = sCoords.localPositionOf(pCoords, Offset.Zero)
                val paperW = paperSize.width.toFloat()
                val hitW = 72.dp
                val hitH = 40.dp
                val hitWPx = with(density) { hitW.toPx() }
                val hitHPx = with(density) { hitH.toPx() }
                val motorInteraction = remember { MutableInteractionSource() }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset {
                            val mx = paperTopLeftInStage.x + motorXAnim.value.coerceIn(
                                marginXPx,
                                (paperW - marginXPx).coerceAtLeast(marginXPx)
                            )
                            val ry = paperTopLeftInStage.y + railYAnim.value.coerceIn(
                                minRailYPx,
                                (paperSize.height - 40.dp.toPx()).coerceAtLeast(minRailYPx)
                            )
                            IntOffset(
                                x = (mx - hitWPx * 0.5f).roundToInt(),
                                y = (ry - hitHPx * 0.5f).roundToInt()
                            )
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
