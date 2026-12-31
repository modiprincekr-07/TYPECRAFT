package com.typewriter.notes.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.typewriter.notes.app.data.local.EditorControlParam
import com.typewriter.notes.app.data.local.EditorControlSettings
import com.typewriter.notes.app.engine.haptics.TypewriterHapticEvent
import com.typewriter.notes.app.engine.haptics.rememberTypewriterHapticEngine
import com.typewriter.notes.app.studio.paper.PaperStyle
import com.typewriter.notes.app.studio.paper.PaperStyleRegistry
import com.typewriter.notes.app.studio.render.PaperSurfaceRenderer
import com.typewriter.notes.app.studio.render.rememberWarmedPaperTileRevision
import com.typewriter.notes.app.ui.theme.TypecraftTheme

/**
 * On-demand collapsible Studio Controls bottom sheet holding the 6 advanced lighting and
 * carriage-size sliders (`Light`, `Low`, `Spread`, `Fall`, `Reach`, `Size`) plus Reset All.
 * Keeps the default writing canvas free of dashboard clutter.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioControlsBottomSheet(
    visible: Boolean,
    settings: EditorControlSettings,
    hapticsEnabled: Boolean,
    onParameterChange: (EditorControlParam, Float) -> Unit,
    onParameterReset: (EditorControlParam) -> Unit,
    onResetAll: () -> Unit,
    onDismiss: () -> Unit,
    paperStyleId: String? = null,
    onSelectPaperStyle: ((String) -> Unit)? = null
) {
    if (!visible) return

    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val hapticEngine = rememberTypewriterHapticEngine(enabled = hapticsEnabled)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val allDefault = EditorControlParam.entries.all { settings.isDefault(it) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceElevated,
        contentColor = colors.inkPrimary,
        scrimColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.48f),
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    BasicText(
                        text = "STUDIO OPTICS & CARRIAGE",
                        style = typography.controlLabel.copy(color = colors.capsuleAccent)
                    )
                    BasicText(
                        text = "Lighting & Indicator Calibration",
                        style = typography.h3.copy(color = colors.inkPrimary)
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val resetInteraction = remember { MutableInteractionSource() }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (allDefault) colors.controlSurface else colors.controlSelectedSurface)
                            .clickable(
                                interactionSource = resetInteraction,
                                indication = null,
                                enabled = !allDefault,
                                role = Role.Button,
                                onClick = {
                                    hapticEngine.trigger(TypewriterHapticEvent.CONTROL_DETENT)
                                    onResetAll()
                                }
                            )
                            .semantics { contentDescription = "Reset all lighting and carriage controls" }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = null,
                            tint = if (allDefault) colors.inkMuted else colors.onSelectedControlSurface,
                            modifier = Modifier.size(13.dp)
                        )
                        BasicText(
                            text = "RESET",
                            style = typography.controlLabel.copy(
                                color = if (allDefault) colors.inkMuted else colors.onSelectedControlSurface
                            )
                        )
                    }

                    val closeInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(colors.controlSurface)
                            .clickable(
                                interactionSource = closeInteraction,
                                indication = null,
                                role = Role.Button,
                                onClick = onDismiss
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close studio optics",
                            tint = colors.onControlSurface,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                MechanicalParameterSlider(
                    param = EditorControlParam.LIGHT,
                    value = settings.light,
                    hapticsEnabled = hapticsEnabled,
                    onValueChange = { onParameterChange(EditorControlParam.LIGHT, it) },
                    onReset = { onParameterReset(EditorControlParam.LIGHT) },
                    modifier = Modifier.weight(1f)
                )
                MechanicalParameterSlider(
                    param = EditorControlParam.LOW,
                    value = settings.low,
                    hapticsEnabled = hapticsEnabled,
                    onValueChange = { onParameterChange(EditorControlParam.LOW, it) },
                    onReset = { onParameterReset(EditorControlParam.LOW) },
                    modifier = Modifier.weight(1f)
                )
                MechanicalParameterSlider(
                    param = EditorControlParam.SPREAD,
                    value = settings.spread,
                    hapticsEnabled = hapticsEnabled,
                    onValueChange = { onParameterChange(EditorControlParam.SPREAD, it) },
                    onReset = { onParameterReset(EditorControlParam.SPREAD) },
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                MechanicalParameterSlider(
                    param = EditorControlParam.FALL,
                    value = settings.fall,
                    hapticsEnabled = hapticsEnabled,
                    onValueChange = { onParameterChange(EditorControlParam.FALL, it) },
                    onReset = { onParameterReset(EditorControlParam.FALL) },
                    modifier = Modifier.weight(1f)
                )
                MechanicalParameterSlider(
                    param = EditorControlParam.REACH,
                    value = settings.reach,
                    hapticsEnabled = hapticsEnabled,
                    onValueChange = { onParameterChange(EditorControlParam.REACH, it) },
                    onReset = { onParameterReset(EditorControlParam.REACH) },
                    modifier = Modifier.weight(1f)
                )
                MechanicalParameterSlider(
                    param = EditorControlParam.SIZE,
                    value = settings.size,
                    hapticsEnabled = hapticsEnabled,
                    onValueChange = { onParameterChange(EditorControlParam.SIZE, it) },
                    onReset = { onParameterReset(EditorControlParam.SIZE) },
                    modifier = Modifier.weight(1f)
                )
            }

            if (onSelectPaperStyle != null) {
                val resolvedPaperId = remember(paperStyleId) { PaperStyleRegistry.migrateId(paperStyleId) }
                val activePaper = remember(resolvedPaperId, colors) {
                    PaperStyleRegistry.resolveById(resolvedPaperId, colors)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BasicText(
                            text = "PAPER TEXTURE",
                            style = typography.controlLabel.copy(color = colors.capsuleAccent)
                        )
                        BasicText(
                            text = activePaper.displayName,
                            style = typography.metadata.copy(color = colors.inkSecondary)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PaperStyleRegistry.curatedStyles.forEach { style ->
                            StudioSheetPaperSwatch(
                                style = style,
                                selected = resolvedPaperId == style.id,
                                isDarkContext = colors.isDark,
                                onClick = {
                                    hapticEngine.trigger(TypewriterHapticEvent.CONTROL_DETENT)
                                    onSelectPaperStyle(style.id)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioSheetPaperSwatch(
    style: PaperStyle,
    selected: Boolean,
    isDarkContext: Boolean,
    onClick: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val interaction = remember { MutableInteractionSource() }
    val tileRev = rememberWarmedPaperTileRevision(style)

    Column(
        modifier = Modifier
            .width(74.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.controlSelectedSurface else colors.surfaceInset)
            .then(
                if (selected) {
                    Modifier.border(1.4.dp, colors.capsuleAccent, RoundedCornerShape(10.dp))
                } else {
                    Modifier
                }
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick
            )
            .semantics { contentDescription = "Select paper texture ${style.displayName}" }
            .padding(5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .clip(RoundedCornerShape(6.dp))
        ) {
            @Suppress("UNUSED_VARIABLE")
            val rev = tileRev
            PaperSurfaceRenderer.drawPaperBackdrop(
                drawScope = this,
                style = style,
                isDarkContext = isDarkContext,
                showRuledLines = style.ruledLinesEnabled,
                showGrain = true
            )
        }
        BasicText(
            text = style.displayName,
            style = typography.controlLabel.copy(
                color = if (selected) colors.onSelectedControlSurface else colors.inkSecondary
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
