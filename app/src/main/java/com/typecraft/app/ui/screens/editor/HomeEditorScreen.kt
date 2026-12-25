package com.typecraft.app.ui.screens.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.typecraft.app.data.local.EditorControlParam
import com.typecraft.app.data.local.EditorControlSettings
import com.typecraft.app.data.local.EditorControlsDataStore
import com.typecraft.app.engine.editor.CaretTracker
import com.typecraft.app.engine.physics.MechanicalPhysicsEngine
import com.typecraft.app.engine.physics.MechanicalTuningParams
import com.typecraft.app.engine.physics.rememberMechanicalPhysicsEngine
import com.typecraft.app.ui.components.MechanicalControlPanel
import com.typecraft.app.ui.components.PaperGrainOverlay
import com.typecraft.app.ui.theme.TypecraftTheme
import com.typecraft.app.ui.theme.TypecraftThemeMode
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.launch

private enum class EditorFieldId {
    TITLE,
    SUBTITLE,
    BODY
}

/**
 * Home Cinematic Mechanical Typewriter Editor.
 *
 * The native [BasicTextField] instances are the single source of truth for text, selection,
 * IME composition, and layout. Exact pixel coordinates from [TextLayoutResult.getCursorRect]
 * drive [MechanicalPhysicsEngine], while the mechanical rail and capsule remain completely
 * non-interactive visual layers.
 */
@Composable
fun HomeEditorScreen(
    controlsDataStore: EditorControlsDataStore,
    themeMode: TypecraftThemeMode,
    onToggleTheme: () -> Unit,
    hostedInPager: Boolean = false,
    onSliderDragActiveChange: (Boolean) -> Unit = {},
    onSelectionActiveChange: (Boolean) -> Unit = {},
    onVerticalScrollActiveChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val persistedSettings by controlsDataStore.settingsFlow.collectAsStateWithLifecycle(
        initialValue = EditorControlSettings()
    )
    var localSettings by remember { mutableStateOf(persistedSettings) }
    var hasUserAdjustedControl by remember { mutableStateOf(false) }

    LaunchedEffect(persistedSettings) {
        if (!hasUserAdjustedControl) {
            localSettings = persistedSettings
        }
    }

    var stageSize by remember { mutableStateOf(IntSize.Zero) }
    val physicsEngine = rememberMechanicalPhysicsEngine(
        viewportWidthProvider = { stageSize.width.toFloat() },
        viewportHeightProvider = { stageSize.height.toFloat() },
        tuning = MechanicalTuningParams(lightIntensity = localSettings.light)
    )

    // Single source of truth text states
    var titleValue by remember { mutableStateOf(TextFieldValue("")) }
    var subtitleValue by remember { mutableStateOf(TextFieldValue("")) }
    var bodyValue by remember { mutableStateOf(TextFieldValue("")) }
    var activeField by remember { mutableStateOf(EditorFieldId.BODY) }

    var titleLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var subtitleLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var bodyLayout by remember { mutableStateOf<TextLayoutResult?>(null) }

    var lastLineByField by remember { mutableStateOf(emptyMap<EditorFieldId, Int>()) }
    var editGeneration by remember { mutableIntStateOf(0) }

    var stageCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var viewportCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var railCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var titleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var subtitleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var bodyCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    val scrollState = rememberScrollState()
    val railClearancePx = with(density) { 22.dp.toPx() }
    val topClearancePx = with(density) { 12.dp.toPx() }
    val fallbackMarginXPx = with(density) { 24.dp.toPx() }

    // Reusable pre-allocated spotlight beam Path (zero per-frame allocations)
    val spotlightBeamPath = remember { Path() }

    fun railCenterYInStage(): Float {
        val st = stageCoords
        val rl = railCoords
        if (st != null && rl != null && st.isAttached && rl.isAttached) {
            return st.localPositionOf(rl, Offset(0f, rl.size.height * 0.5f)).y
        }
        return stageSize.height * 0.62f
    }

    fun syncCaretToPhysics(
        fieldId: EditorFieldId,
        layout: TextLayoutResult?,
        coords: LayoutCoordinates?,
        cursorOffset: Int,
        isLineReturnOrWrap: Boolean
    ) {
        val st = stageCoords
        if (layout == null || coords == null || st == null || !coords.isAttached || !st.isAttached) {
            return
        }
        val rect = CaretTracker.resolveCursorRect(layout, cursorOffset)
        val caretInStage = st.localPositionOf(coords, Offset(rect.left, rect.center.y))
        val targetX = caretInStage.x.coerceIn(
            fallbackMarginXPx,
            (stageSize.width.toFloat() - fallbackMarginXPx).coerceAtLeast(fallbackMarginXPx)
        )
        val targetY = railCenterYInStage()
        physicsEngine.updateCaretTarget(
            targetX = targetX,
            targetY = targetY,
            isLineWrapOrReturn = isLineReturnOrWrap
        )
    }

    fun handleFieldChange(
        fieldId: EditorFieldId,
        previousValue: TextFieldValue,
        newValue: TextFieldValue
    ): TextFieldValue {
        val didTextChange = previousValue.text != newValue.text
        if (didTextChange) {
            val isDelete = newValue.text.length < previousValue.text.length
            physicsEngine.triggerKeystrokeRecoil(isDelete = isDelete)
        }
        editGeneration++
        return newValue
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

    // Re-sync caret whenever focus, layout, or selection shifts (including cursor drag & paste).
    // Guard against stale TextLayoutResult so getCursorRect always reads the current text layout.
    LaunchedEffect(
        activeField,
        activeValue.selection,
        activeValue.text,
        activeLayout,
        viewportSize.height,
        editGeneration
    ) {
        val layout = activeLayout ?: return@LaunchedEffect
        if (layout.layoutInput.text.text != activeValue.text) return@LaunchedEffect
        val fCoords = activeCoords ?: return@LaunchedEffect
        val vCoords = viewportCoords ?: return@LaunchedEffect
        val rCoords = railCoords ?: return@LaunchedEffect
        if (!fCoords.isAttached || !vCoords.isAttached || !rCoords.isAttached) return@LaunchedEffect

        val lineIdx = CaretTracker.resolveLineIndex(layout, activeValue.selection.end)
        val prevLine = lastLineByField[activeField]
        val wrappedOrReturned = prevLine != null && lineIdx > prevLine
        lastLineByField = lastLineByField + (activeField to lineIdx)

        syncCaretToPhysics(
            fieldId = activeField,
            layout = layout,
            coords = fCoords,
            cursorOffset = activeValue.selection.end,
            isLineReturnOrWrap = wrappedOrReturned
        )

        val rect = CaretTracker.resolveCursorRect(layout, activeValue.selection.end)
        val caretTopInViewport = vCoords.localPositionOf(fCoords, Offset(0f, rect.top)).y
        val caretBottomInViewport = vCoords.localPositionOf(fCoords, Offset(0f, rect.bottom)).y
        val railTopInViewport = vCoords.localPositionOf(rCoords, Offset.Zero).y

        val maxAllowedBottom = (railTopInViewport - railClearancePx).coerceAtLeast(rect.height + 16f)
        val delta = when {
            caretBottomInViewport > maxAllowedBottom -> caretBottomInViewport - maxAllowedBottom
            caretTopInViewport < topClearancePx -> caretTopInViewport - topClearancePx
            else -> 0f
        }
        if (abs(delta) > 2f) {
            val targetScroll = (scrollState.value + delta).roundToInt().coerceIn(0, scrollState.maxValue)
            if (targetScroll != scrollState.value) {
                scrollState.animateScrollTo(targetScroll)
            }
        }
    }

    LaunchedEffect(activeValue.selection) {
        onSelectionActiveChange(!activeValue.selection.collapsed)
    }

    LaunchedEffect(scrollState.isScrollInProgress) {
        onVerticalScrollActiveChange(scrollState.isScrollInProgress)
    }

    val wordCount = remember(titleValue.text, subtitleValue.text, bodyValue.text) {
        countWords(titleValue.text) + countWords(subtitleValue.text) + countWords(bodyValue.text)
    }
    val charCount = titleValue.text.length + subtitleValue.text.length + bodyValue.text.length

    Box(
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
            .onSizeChanged { stageSize = it }
            .onGloballyPositioned { stageCoords = it }
    ) {
        // Layer 0A: Procedural aged paper grain / obsidian texture (host renders when paged)
        if (!hostedInPager) {
            PaperGrainOverlay()
        }

        // Layer 0B: Procedural translucent smoke/web filament texture (cached Paths, zero alloc)
        ProceduralSmokeWebOverlay(
            spotlightXProvider = physicsEngine.spotlightXProvider,
            railYProvider = ::railCenterYInStage,
            controlsProvider = { localSettings },
            isDark = colors.isDark,
            tint = colors.spotlightCore
        )

        // Layer 0C: Hardware-accelerated Spotlight Cone + Ambient Darkness + ParticleSystem
        Canvas(modifier = Modifier.fillMaxSize()) {
            val controls = localSettings
            val sx = physicsEngine.spotlightXProvider()
            val sy = railCenterYInStage()
            val bloom = physicsEngine.spotlightBloomProvider()

            // Ambient darkness veil driven by Low slider (0.0..1.0)
            val darknessAlpha = if (colors.isDark) {
                (controls.low * 0.62f).coerceIn(0f, 0.72f)
            } else {
                (controls.low * 0.14f).coerceIn(0f, 0.18f)
            }
            if (darknessAlpha > 0.005f) {
                drawRect(color = Color.Black.copy(alpha = darknessAlpha))
            }

            // Directional Tungsten Spotlight Cone radiating upward from the capsule
            val lightFactor = (controls.light * bloom).coerceIn(0f, 1.35f)
            if (lightFactor > 0.01f) {
                val reachPx = (size.height * 0.56f * controls.reach).coerceIn(120f, size.height * 1.15f)
                val coneTopY = (sy - reachPx).coerceAtLeast(-size.height * 0.2f)
                val baseApertureHalf = 14.dp.toPx() * controls.size
                val topHalfWidth = baseApertureHalf + reachPx * 0.58f * controls.spread

                spotlightBeamPath.reset()
                spotlightBeamPath.moveTo(sx - baseApertureHalf, sy)
                spotlightBeamPath.lineTo(sx - topHalfWidth, coneTopY)
                spotlightBeamPath.lineTo(sx + topHalfWidth, coneTopY)
                spotlightBeamPath.lineTo(sx + baseApertureHalf, sy)
                spotlightBeamPath.close()

                val fallNorm = controls.fall.coerceIn(0.2f, 2.0f)
                val midStop = (0.48f / fallNorm.pow(0.55f)).coerceIn(0.14f, 0.78f)
                val coreAlpha = (if (colors.isDark) 0.44f else 0.18f) * lightFactor
                val midAlpha = (if (colors.isDark) 0.16f else 0.07f) * lightFactor

                drawPath(
                    path = spotlightBeamPath,
                    brush = Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        (1f - midStop) to colors.spotlightMid.copy(alpha = midAlpha.coerceIn(0f, 0.6f)),
                        1.0f to colors.spotlightCore.copy(alpha = coreAlpha.coerceIn(0f, 0.75f)),
                        startY = coneTopY,
                        endY = sy
                    )
                )

                // Soft radial tungsten pool right above the emitter
                val coreRadius = (135.dp.toPx() * controls.spread.coerceIn(0.4f, 1.5f)).coerceAtLeast(60f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colors.spotlightCore.copy(alpha = (coreAlpha * 0.92f).coerceIn(0f, 0.65f)),
                            colors.spotlightMid.copy(alpha = (midAlpha * 0.75f).coerceIn(0f, 0.35f)),
                            Color.Transparent
                        ),
                        center = Offset(sx, sy - 8.dp.toPx()),
                        radius = coreRadius
                    ),
                    radius = coreRadius,
                    center = Offset(sx, sy - 8.dp.toPx())
                )
            }

            // Atmospheric motes & striker sparks illuminated by the live beam
            physicsEngine.drawParticles(
                drawScope = this,
                moteColor = colors.spotlightCore,
                sparkColor = colors.capsuleAccent,
                isDarkTheme = colors.isDark
            )
        }

        // Layer 1 & 2: Interactive Writing Surface + Docked Controls with IME padding
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (hostedInPager) Modifier else Modifier.safeDrawingPadding())
                .imePadding()
        ) {
            if (hostedInPager) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicText(
                        text = "TYPEWRITER SHEET",
                        style = typography.controlLabel.copy(color = colors.inkMuted)
                    )
                    BasicText(
                        text = "$wordCount W · $charCount C",
                        style = typography.numericValue.copy(color = colors.inkSecondary)
                    )
                }
            } else {
                EditorTopHeader(
                    wordCount = wordCount,
                    charCount = charCount,
                    themeMode = themeMode,
                    onToggleTheme = onToggleTheme
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onSizeChanged { viewportSize = it }
                    .onGloballyPositioned { viewportCoords = it }
            ) {
                // Scrollable native BasicTextField sheet
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EditorialTextField(
                        value = titleValue,
                        onValueChange = { next ->
                            titleValue = handleFieldChange(
                                fieldId = EditorFieldId.TITLE,
                                previousValue = titleValue,
                                newValue = next
                            )
                        },
                        placeholder = "Untitled Note",
                        textStyle = typography.title.copy(color = colors.inkPrimary),
                        placeholderColor = colors.inkMuted,
                        cursorColor = colors.caretColor,
                        imeAction = ImeAction.Next,
                        onLayout = { titleLayout = it },
                        onPositioned = { titleCoords = it },
                        onFocused = { activeField = EditorFieldId.TITLE }
                    )

                    EditorialTextField(
                        value = subtitleValue,
                        onValueChange = { next ->
                            subtitleValue = handleFieldChange(
                                fieldId = EditorFieldId.SUBTITLE,
                                previousValue = subtitleValue,
                                newValue = next
                            )
                        },
                        placeholder = "Optional subtitle or scene note...",
                        textStyle = typography.subtitle.copy(color = colors.inkSecondary),
                        placeholderColor = colors.inkMuted,
                        cursorColor = colors.caretColor,
                        imeAction = ImeAction.Next,
                        onLayout = { subtitleLayout = it },
                        onPositioned = { subtitleCoords = it },
                        onFocused = { activeField = EditorFieldId.SUBTITLE }
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.32f)
                            .height(1.dp)
                            .background(colors.hairlineBorder.copy(alpha = 0.7f))
                    )

                    EditorialTextField(
                        value = bodyValue,
                        onValueChange = { next ->
                            bodyValue = handleFieldChange(
                                fieldId = EditorFieldId.BODY,
                                previousValue = bodyValue,
                                newValue = next
                            )
                        },
                        placeholder = "Begin typing here.",
                        textStyle = typography.body.copy(color = colors.inkPrimary),
                        placeholderColor = colors.inkMuted,
                        cursorColor = colors.caretColor,
                        imeAction = ImeAction.Default,
                        minHeightDp = 220,
                        onLayout = { bodyLayout = it },
                        onPositioned = { bodyCoords = it },
                        onFocused = { activeField = EditorFieldId.BODY }
                    )

                    // Extra paper feed clearance so active typing lines stay above the rail
                    Spacer(modifier = Modifier.height(124.dp))
                }

                // Non-interactive Mechanical Rail & Physics-Driven Capsule Layer (touch passthrough)
                MechanicalRailAndCapsuleLayer(
                    physicsEngine = physicsEngine,
                    indicatorScaleProvider = { localSettings.size },
                    lightIntensityProvider = { localSettings.light },
                    onRailPositioned = { railCoords = it },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 14.dp)
                )
            }

            // Compact Mechanical Control Panel
            MechanicalControlPanel(
                settings = localSettings,
                onParameterChange = { param, nextValue ->
                    hasUserAdjustedControl = true
                    localSettings = localSettings.withValue(param, nextValue)
                    scope.launch {
                        controlsDataStore.saveParameter(param, nextValue)
                    }
                },
                onParameterReset = { param ->
                    hasUserAdjustedControl = true
                    localSettings = localSettings.withValue(param, param.defaultValue)
                    scope.launch {
                        controlsDataStore.saveParameter(param, param.defaultValue)
                    }
                },
                onToggleExpanded = {
                    hasUserAdjustedControl = true
                    val nextExpanded = !localSettings.isPanelExpanded
                    localSettings = localSettings.copy(isPanelExpanded = nextExpanded)
                    scope.launch {
                        controlsDataStore.savePanelExpanded(nextExpanded)
                    }
                },
                onDragActiveChange = onSliderDragActiveChange
            )
        }
    }
}

@Composable
private fun EditorTopHeader(
    wordCount: Int,
    charCount: Int,
    themeMode: TypecraftThemeMode,
    onToggleTheme: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val interaction = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicText(
            text = "TYPECRAFT // STUDIO",
            style = typography.metadata.copy(color = colors.inkSecondary)
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicText(
                text = "$wordCount W · $charCount C",
                style = typography.numericValue.copy(color = colors.inkSecondary)
            )

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(colors.railMetalBase)
                    .border(1.dp, colors.railMetalHighlight.copy(alpha = 0.7f), RoundedCornerShape(999.dp))
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        role = Role.Switch,
                        onClick = onToggleTheme
                    )
                    .semantics {
                        contentDescription = "Toggle theme from ${themeMode.displayName}"
                    }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(colors.capsuleAccent)
                )
                BasicText(
                    text = if (themeMode == TypecraftThemeMode.CINEMATIC_DARK) "DARK" else "PAPER",
                    style = typography.controlLabel.copy(color = colors.inkPrimary)
                )
            }
        }
    }
}

@Composable
private fun EditorialTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    placeholder: String,
    textStyle: androidx.compose.ui.text.TextStyle,
    placeholderColor: Color,
    cursorColor: Color,
    imeAction: ImeAction,
    minHeightDp: Int = 0,
    onLayout: (TextLayoutResult) -> Unit,
    onPositioned: (LayoutCoordinates) -> Unit,
    onFocused: () -> Unit
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        textStyle = textStyle,
        cursorBrush = SolidColor(cursorColor),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = imeAction
        ),
        onTextLayout = onLayout,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (minHeightDp > 0) Modifier.height(minHeightDp.dp) else Modifier)
            .onGloballyPositioned(onPositioned)
            .onFocusChanged { state ->
                if (state.isFocused) onFocused()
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

/**
 * Non-interactive brushed-metal horizontal rail and physics-driven typewriter striker capsule.
 * Reads animated coordinates exclusively in `graphicsLayer` and `Canvas` draw phase.
 */
@Composable
private fun MechanicalRailAndCapsuleLayer(
    physicsEngine: MechanicalPhysicsEngine,
    indicatorScaleProvider: () -> Float,
    lightIntensityProvider: () -> Float,
    onRailPositioned: (LayoutCoordinates) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TypecraftTheme.colors
    val density = LocalDensity.current
    val capsuleWidth = 46.dp
    val capsuleHeight = 46.dp
    val capsuleHalfWidthPx = with(density) { (capsuleWidth * 0.5f).toPx() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        // Horizontal Brushed-Metal Mechanical Rail
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(10.dp)
                .align(Alignment.BottomCenter)
                .padding(bottom = 2.dp)
                .onGloballyPositioned(onRailPositioned)
        ) {
            val railHeight = size.height
            val corner = CornerRadius(railHeight * 0.5f, railHeight * 0.5f)

            // Directional shadow under the rail
            drawRoundRect(
                color = colors.railMetalShadow,
                topLeft = Offset(0f, 3.dp.toPx()),
                size = Size(size.width, railHeight),
                cornerRadius = corner
            )

            // Brushed steel body
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        colors.railMetalHighlight,
                        colors.railMetalBase,
                        colors.railMetalShadow
                    )
                ),
                topLeft = Offset.Zero,
                size = Size(size.width, railHeight),
                cornerRadius = corner
            )

            // Recessed precision guide groove along the rail
            val grooveY = railHeight * 0.5f
            drawLine(
                color = colors.surfaceInset.copy(alpha = 0.75f),
                start = Offset(10.dp.toPx(), grooveY),
                end = Offset((size.width - 10.dp.toPx()).coerceAtLeast(10.dp.toPx()), grooveY),
                strokeWidth = 1.3.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Subtle carriage scale ticks
            val tickSpacing = 18.dp.toPx()
            var x = 18.dp.toPx()
            while (x < size.width - 18.dp.toPx()) {
                drawLine(
                    color = colors.railMetalHighlight.copy(alpha = 0.45f),
                    start = Offset(x, 1.dp.toPx()),
                    end = Offset(x, 2.5.dp.toPx()),
                    strokeWidth = 0.8.dp.toPx()
                )
                x += tickSpacing
            }
        }

        // Moving Mechanical Capsule / Typewriter Striker Head (graphicsLayer driven)
        Canvas(
            modifier = Modifier
                .width(capsuleWidth)
                .height(capsuleHeight)
                .align(Alignment.BottomStart)
                .graphicsLayer {
                    translationX = physicsEngine.capsuleXProvider() - capsuleHalfWidthPx
                    translationY = physicsEngine.recoilOffsetYProvider()
                    rotationZ = physicsEngine.recoilTiltDegProvider()
                    val scale = (physicsEngine.recoilScaleProvider() * indicatorScaleProvider())
                        .coerceIn(0.45f, 1.85f)
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0.5f, 0.88f)
                }
        ) {
            val cx = size.width * 0.5f
            val bloom = (physicsEngine.spotlightBloomProvider() * lightIntensityProvider())
                .coerceIn(0f, 1.5f)

            // Typewriter striker T-head pointing toward the active line
            val hammerTop = 4.dp.toPx()
            val hammerWidth = 14.dp.toPx()
            val hammerHeight = 3.2.dp.toPx()
            val stemWidth = 3.6.dp.toPx()
            val carriageTop = 19.dp.toPx()
            val carriageWidth = 30.dp.toPx()
            val carriageHeight = 20.dp.toPx()

            // Striker shadow
            drawRoundRect(
                color = colors.railMetalShadow,
                topLeft = Offset(cx - stemWidth * 0.5f + 1.dp.toPx(), hammerTop + 2.dp.toPx()),
                size = Size(stemWidth, carriageTop - hammerTop),
                cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
            )

            // Striker stem
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        colors.railMetalHighlight,
                        colors.capsuleBody,
                        colors.railMetalShadow
                    ),
                    startX = cx - stemWidth * 0.5f,
                    endX = cx + stemWidth * 0.5f
                ),
                topLeft = Offset(cx - stemWidth * 0.5f, hammerTop),
                size = Size(stemWidth, carriageTop - hammerTop + 2.dp.toPx()),
                cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
            )

            // Striker T-bar head
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(colors.railMetalHighlight, colors.capsuleBody),
                    startY = hammerTop,
                    endY = hammerTop + hammerHeight
                ),
                topLeft = Offset(cx - hammerWidth * 0.5f, hammerTop),
                size = Size(hammerWidth, hammerHeight),
                cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
            )

            // Machined carriage housing riding on the rail
            val bodyLeft = cx - carriageWidth * 0.5f
            val bodyCorner = CornerRadius(6.dp.toPx(), 6.dp.toPx())

            drawRoundRect(
                color = colors.railMetalShadow,
                topLeft = Offset(bodyLeft, carriageTop + 2.5.dp.toPx()),
                size = Size(carriageWidth, carriageHeight),
                cornerRadius = bodyCorner
            )
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        colors.railMetalHighlight,
                        colors.capsuleBody,
                        colors.railMetalBase
                    ),
                    startY = carriageTop,
                    endY = carriageTop + carriageHeight
                ),
                topLeft = Offset(bodyLeft, carriageTop),
                size = Size(carriageWidth, carriageHeight),
                cornerRadius = bodyCorner
            )

            // Brushed top specular bevel
            drawLine(
                color = colors.railMetalHighlight.copy(alpha = 0.85f),
                start = Offset(bodyLeft + 5.dp.toPx(), carriageTop + 1.2.dp.toPx()),
                end = Offset(bodyLeft + carriageWidth - 5.dp.toPx(), carriageTop + 1.2.dp.toPx()),
                strokeWidth = 1.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Tungsten emitter jewel & halo
            val lensCenter = Offset(cx, carriageTop + carriageHeight * 0.45f)
            if (bloom > 0.02f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colors.capsuleGlow.copy(alpha = (0.7f * bloom).coerceIn(0f, 0.9f)),
                            Color.Transparent
                        ),
                        center = lensCenter,
                        radius = 12.dp.toPx()
                    ),
                    radius = 12.dp.toPx(),
                    center = lensCenter
                )
            }
            drawCircle(
                color = colors.capsuleAccent,
                radius = 2.8.dp.toPx(),
                center = lensCenter
            )
        }
    }
}

/**
 * Procedural translucent smoke/web wisps cached per viewport size and modulated by the
 * moving tungsten beam without per-frame Path allocations or blur bitmaps.
 */
@Composable
private fun ProceduralSmokeWebOverlay(
    spotlightXProvider: () -> Float,
    railYProvider: () -> Float,
    controlsProvider: () -> EditorControlSettings,
    isDark: Boolean,
    tint: Color
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width
                val h = size.height
                val wisps = List(14) { index ->
                    val seed = index * 1.37f
                    val baseY = h * (0.36f + (index % 7) * 0.075f)
                    val path = Path().apply {
                        val startX = -w * 0.08f
                        moveTo(startX, baseY)
                        val segments = 5
                        val segW = (w * 1.16f) / segments
                        for (s in 0 until segments) {
                            val x0 = startX + s * segW
                            val x1 = x0 + segW * 0.5f
                            val x2 = x0 + segW
                            val wave1 = sin(seed + s * 1.15f) * (18f + (index % 4) * 9f)
                            val wave2 = cos(seed * 0.7f + s * 1.45f) * (14f + (index % 3) * 8f)
                            quadraticTo(x1, baseY + wave1, x2, baseY + wave2)
                        }
                    }
                    path to (1.1f + (index % 4) * 0.6f)
                }

                onDrawBehind {
                    val controls = controlsProvider()
                    val sx = spotlightXProvider()
                    val sy = railYProvider()
                    val baseAlpha = (if (isDark) 0.055f else 0.028f) * controls.light.coerceIn(0.1f, 1f)
                    if (baseAlpha <= 0.002f) return@onDrawBehind

                    val beamRadius = (w * 0.52f * controls.spread.coerceIn(0.4f, 1.5f)).coerceAtLeast(120f)
                    val smokeBrush = Brush.radialGradient(
                        colors = listOf(
                            tint.copy(alpha = baseAlpha),
                            tint.copy(alpha = baseAlpha * 0.35f),
                            Color.Transparent
                        ),
                        center = Offset(sx, sy - h * 0.12f),
                        radius = beamRadius
                    )

                    for ((path, strokeWidth) in wisps) {
                        drawPath(
                            path = path,
                            brush = smokeBrush,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }
                }
            }
    )
}

private fun countWords(text: String): Int {
    if (text.isBlank()) return 0
    var count = 0
    var inWord = false
    for (ch in text) {
        if (ch.isWhitespace()) {
            inWord = false
        } else if (!inWord) {
            inWord = true
            count++
        }
    }
    return count
}
