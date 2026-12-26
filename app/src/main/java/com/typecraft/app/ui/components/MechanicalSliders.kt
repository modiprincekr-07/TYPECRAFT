package com.typecraft.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.typecraft.app.data.local.EditorControlParam
import com.typecraft.app.data.local.EditorControlSettings
import com.typecraft.app.ui.theme.TypecraftTheme
import java.util.Locale
import kotlin.math.abs

/**
 * Tactile precision mechanical slider rendered on a recessed metallic slot with a machined
 * detent collar, tabular numeric readout, and inline Reset-to-Default action.
 */
@Composable
fun MechanicalParameterSlider(
    param: EditorControlParam,
    value: Float,
    onValueChange: (Float) -> Unit,
    onReset: () -> Unit,
    hapticsEnabled: Boolean = true,
    onDragActiveChange: (Boolean) -> Unit = {},
    labelOverride: String? = null,
    defaultValueOverride: Float? = null,
    modifier: Modifier = Modifier
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val haptic = LocalHapticFeedback.current
    val effectiveDefault = defaultValueOverride ?: param.defaultValue
    val effectiveLabel = (labelOverride ?: param.label).uppercase(Locale.US)
    val isDefault = abs(value - effectiveDefault) < 0.005f
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnDragActiveChange by rememberUpdatedState(onDragActiveChange)
    val latestValue by rememberUpdatedState(value)

    val fraction = ((value - param.min) / (param.max - param.min)).coerceIn(0f, 1f)
    val formattedValue = remember(value) {
        String.format(Locale.US, "%.2f", value)
    }

    Column(
        modifier = modifier
            .semantics(mergeDescendants = false) {
                contentDescription = "$effectiveLabel control, value $formattedValue"
            },
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicText(
                text = effectiveLabel,
                style = typography.controlLabel.copy(color = colors.onControlSurface)
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicText(
                    text = formattedValue,
                    style = typography.numericValue.copy(
                        color = if (isDefault) colors.inkSecondary else colors.capsuleAccent
                    )
                )

                val resetInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = resetInteraction,
                            indication = null,
                            enabled = !isDefault,
                            role = Role.Button,
                            onClick = {
                                if (hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onReset()
                            }
                        )
                        .semantics {
                            contentDescription = "Reset ${param.label} to default"
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        tint = if (isDefault) {
                            colors.inkMuted.copy(alpha = 0.45f)
                        } else {
                            colors.capsuleAccent
                        },
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .pointerInput(param) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        latestOnDragActiveChange(true)
                        try {
                            val width = size.width.toFloat().coerceAtLeast(1f)
                            val tappedFraction = (down.position.x / width).coerceIn(0f, 1f)
                            val tappedValue = param.min + tappedFraction * (param.max - param.min)
                            if (hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            latestOnValueChange(param.clamp(tappedValue))

                            var activePointerId = down.id
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == activePointerId }
                                    ?: event.changes.firstOrNull()
                                if (change == null || !change.pressed) break
                                val deltaX = change.position.x - change.previousPosition.x
                                if (deltaX != 0f) {
                                    val currentFraction =
                                        ((latestValue - param.min) / (param.max - param.min)).coerceIn(0f, 1f)
                                    val nextFraction = (currentFraction + deltaX / width).coerceIn(0f, 1f)
                                    val mapped = param.min + nextFraction * (param.max - param.min)
                                    latestOnValueChange(param.clamp(mapped))
                                }
                                change.consume()
                                activePointerId = change.id
                            }
                        } finally {
                            latestOnDragActiveChange(false)
                        }
                    }
                }
        ) {
            val trackHeight = 3.dp.toPx()
            val trackTop = (size.height - trackHeight) * 0.5f
            val knobWidth = 8.dp.toPx()
            val knobHeight = 14.dp.toPx()
            val usableWidth = (size.width - knobWidth).coerceAtLeast(1f)
            val knobCenterX = knobWidth * 0.5f + fraction * usableWidth
            val cornerRadius = CornerRadius(trackHeight * 0.5f, trackHeight * 0.5f)

            // Recessed groove shadow
            drawRoundRect(
                color = colors.railMetalShadow,
                topLeft = Offset(0f, trackTop + 0.8f),
                size = Size(size.width, trackHeight),
                cornerRadius = cornerRadius
            )

            // Metallic slot body
            drawRoundRect(
                color = colors.surfaceInset,
                topLeft = Offset(0f, trackTop),
                size = Size(size.width, trackHeight),
                cornerRadius = cornerRadius
            )

            // Active illuminated bar
            val activeWidth = (knobCenterX).coerceIn(0f, size.width)
            if (activeWidth > 1f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            colors.capsuleAccent.copy(alpha = 0.52f),
                            colors.capsuleAccent
                        ),
                        startX = 0f,
                        endX = activeWidth
                    ),
                    topLeft = Offset(0f, trackTop),
                    size = Size(activeWidth, trackHeight),
                    cornerRadius = cornerRadius
                )
            }

            // Default detent notch tick
            val defaultFraction = ((effectiveDefault - param.min) / (param.max - param.min)).coerceIn(0f, 1f)
            val defaultTickX = knobWidth * 0.5f + defaultFraction * usableWidth
            drawLine(
                color = colors.inkMuted.copy(alpha = 0.5f),
                start = Offset(defaultTickX, trackTop - 3.dp.toPx()),
                end = Offset(defaultTickX, trackTop + trackHeight + 3.dp.toPx()),
                strokeWidth = 1.dp.toPx()
            )

            // Machined detent collar knob
            val knobLeft = knobCenterX - knobWidth * 0.5f
            val knobTop = (size.height - knobHeight) * 0.5f
            val knobCorner = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx())

            drawRoundRect(
                color = colors.railMetalShadow,
                topLeft = Offset(knobLeft, knobTop + 1.2.dp.toPx()),
                size = Size(knobWidth, knobHeight),
                cornerRadius = knobCorner
            )
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(colors.railMetalHighlight, colors.capsuleBody),
                    startY = knobTop,
                    endY = knobTop + knobHeight
                ),
                topLeft = Offset(knobLeft, knobTop),
                size = Size(knobWidth, knobHeight),
                cornerRadius = knobCorner
            )
            drawLine(
                color = colors.capsuleAccent,
                start = Offset(knobCenterX, knobTop + 2.5.dp.toPx()),
                end = Offset(knobCenterX, knobTop + knobHeight - 2.5.dp.toPx()),
                strokeWidth = 1.4.dp.toPx()
            )
        }
    }
}

/**
 * Compact, collapsible 6-parameter studio deck docked cleanly beneath the typewriter rail.
 */
@Composable
fun MechanicalControlPanel(
    settings: EditorControlSettings,
    onParameterChange: (EditorControlParam, Float) -> Unit,
    onParameterReset: (EditorControlParam) -> Unit,
    onToggleExpanded: () -> Unit,
    hapticsEnabled: Boolean = true,
    onDragActiveChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
            .background(colors.backgroundSecondary.copy(alpha = 0.88f))
            .border(
                width = 1.dp,
                color = colors.hairlineBorder.copy(alpha = 0.7f),
                shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicText(
                text = "STUDIO OPTICS & CARRIAGE",
                style = typography.controlLabel.copy(color = colors.inkSecondary)
            )

            val toggleInteraction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(colors.railMetalBase)
                    .border(1.dp, colors.railMetalHighlight.copy(alpha = 0.7f), RoundedCornerShape(999.dp))
                    .clickable(
                        interactionSource = toggleInteraction,
                        indication = null,
                        role = Role.Switch,
                        onClick = {
                            if (hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onToggleExpanded()
                        }
                    )
                    .semantics {
                        contentDescription = if (settings.isPanelExpanded) {
                            "Collapse mechanical controls"
                        } else {
                            "Expand mechanical controls"
                        }
                    }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = colors.capsuleAccent,
                    modifier = Modifier.size(12.dp)
                )
                BasicText(
                    text = if (settings.isPanelExpanded) "HIDE" else "TUNE",
                    style = typography.controlLabel.copy(color = colors.inkPrimary)
                )
            }
        }

        AnimatedVisibility(
            visible = settings.isPanelExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 2.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SliderCell(
                        param = EditorControlParam.LIGHT,
                        settings = settings,
                        hapticsEnabled = hapticsEnabled,
                        onParameterChange = onParameterChange,
                        onParameterReset = onParameterReset,
                        onDragActiveChange = onDragActiveChange,
                        modifier = Modifier.weight(1f)
                    )
                    SliderCell(
                        param = EditorControlParam.LOW,
                        settings = settings,
                        hapticsEnabled = hapticsEnabled,
                        onParameterChange = onParameterChange,
                        onParameterReset = onParameterReset,
                        onDragActiveChange = onDragActiveChange,
                        modifier = Modifier.weight(1f)
                    )
                    SliderCell(
                        param = EditorControlParam.SPREAD,
                        settings = settings,
                        hapticsEnabled = hapticsEnabled,
                        onParameterChange = onParameterChange,
                        onParameterReset = onParameterReset,
                        onDragActiveChange = onDragActiveChange,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SliderCell(
                        param = EditorControlParam.FALL,
                        settings = settings,
                        hapticsEnabled = hapticsEnabled,
                        onParameterChange = onParameterChange,
                        onParameterReset = onParameterReset,
                        onDragActiveChange = onDragActiveChange,
                        modifier = Modifier.weight(1f)
                    )
                    SliderCell(
                        param = EditorControlParam.REACH,
                        settings = settings,
                        hapticsEnabled = hapticsEnabled,
                        onParameterChange = onParameterChange,
                        onParameterReset = onParameterReset,
                        onDragActiveChange = onDragActiveChange,
                        modifier = Modifier.weight(1f)
                    )
                    SliderCell(
                        param = EditorControlParam.SIZE,
                        settings = settings,
                        hapticsEnabled = hapticsEnabled,
                        onParameterChange = onParameterChange,
                        onParameterReset = onParameterReset,
                        onDragActiveChange = onDragActiveChange,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun SliderCell(
    param: EditorControlParam,
    settings: EditorControlSettings,
    hapticsEnabled: Boolean,
    onParameterChange: (EditorControlParam, Float) -> Unit,
    onParameterReset: (EditorControlParam) -> Unit,
    onDragActiveChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    MechanicalParameterSlider(
        param = param,
        value = settings.valueFor(param),
        onValueChange = { next -> onParameterChange(param, next) },
        onReset = { onParameterReset(param) },
        hapticsEnabled = hapticsEnabled,
        onDragActiveChange = onDragActiveChange,
        modifier = modifier
    )
}
