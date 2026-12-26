package com.typecraft.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.typecraft.app.engine.editor.HeadingLevel
import com.typecraft.app.engine.editor.InlineStyleType
import com.typecraft.app.engine.editor.LineListKind
import com.typecraft.app.ui.theme.TypecraftTheme

/**
 * Minimal, unobtrusive vintage formatting bar docked cleanly above the keyboard.
 *
 * Default bar exposes only essential actions (Undo, Redo, Heading/Format, Checklist, More,
 * and Lighting/Studio sheet trigger). Secondary styles expand smoothly on demand.
 */
@Composable
fun VintageFormattingToolbar(
    visible: Boolean,
    isBodyFocused: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    currentHeading: HeadingLevel,
    activeInlineStyles: Set<InlineStyleType>,
    currentListKind: LineListKind,
    detectedLinkAtCursor: String?,
    hapticsEnabled: Boolean = true,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onToggleHeading: (HeadingLevel) -> Unit,
    onToggleInlineStyle: (InlineStyleType) -> Unit,
    onToggleList: (LineListKind) -> Unit,
    onInsertLink: (url: String, label: String) -> Unit,
    onOpenLink: (String) -> Unit,
    onOpenStudioSheet: () -> Unit,
    onToolbarScrollActiveChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val expandedScrollState = rememberScrollState()

    var showMoreFormatting by remember { mutableStateOf(false) }
    var showLinkComposer by remember { mutableStateOf(false) }
    var linkUrlInput by remember { mutableStateOf("") }
    var linkLabelInput by remember { mutableStateOf("") }

    LaunchedEffect(expandedScrollState.isScrollInProgress) {
        onToolbarScrollActiveChange(expandedScrollState.isScrollInProgress)
    }

    AnimatedVisibility(
        visible = visible,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.backgroundSecondary.copy(alpha = 0.92f))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AnimatedVisibility(visible = showLinkComposer) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.surfaceInset)
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        BasicTextField(
                            value = linkUrlInput,
                            onValueChange = { linkUrlInput = it },
                            textStyle = typography.numericValue.copy(color = colors.inkPrimary),
                            cursorBrush = SolidColor(colors.caretColor),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Done
                            ),
                            modifier = Modifier.fillMaxWidth(),
                            decorationBox = { inner ->
                                if (linkUrlInput.isEmpty()) {
                                    BasicText(
                                        text = "https://example.com",
                                        style = typography.numericValue.copy(color = colors.inkMuted)
                                    )
                                }
                                inner()
                            }
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(0.75f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.surfaceInset)
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        BasicTextField(
                            value = linkLabelInput,
                            onValueChange = { linkLabelInput = it },
                            textStyle = typography.numericValue.copy(color = colors.inkPrimary),
                            cursorBrush = SolidColor(colors.caretColor),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            decorationBox = { inner ->
                                if (linkLabelInput.isEmpty()) {
                                    BasicText(
                                        text = "Label (opt)",
                                        style = typography.numericValue.copy(color = colors.inkMuted)
                                    )
                                }
                                inner()
                            }
                        )
                    }

                    KeycapTextButton(
                        label = "SET",
                        active = linkUrlInput.isNotBlank(),
                        enabled = linkUrlInput.isNotBlank(),
                        hapticsEnabled = hapticsEnabled,
                        onClick = {
                            onInsertLink(linkUrlInput, linkLabelInput)
                            linkUrlInput = ""
                            linkLabelInput = ""
                            showLinkComposer = false
                        }
                    )

                    KeycapTextButton(
                        label = "×",
                        active = false,
                        enabled = true,
                        hapticsEnabled = hapticsEnabled,
                        onClick = { showLinkComposer = false }
                    )
                }
            }

            // Secondary expandable formatting row (H1/H2/H3, B/I/U/S, Bullet, Numbered, Link)
            AnimatedVisibility(visible = showMoreFormatting) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(expandedScrollState)
                        .padding(bottom = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    KeycapTextButton(
                        label = "H1",
                        active = isBodyFocused && currentHeading == HeadingLevel.H1,
                        enabled = isBodyFocused,
                        hapticsEnabled = hapticsEnabled,
                        onClick = { onToggleHeading(HeadingLevel.H1) }
                    )
                    KeycapTextButton(
                        label = "H2",
                        active = isBodyFocused && currentHeading == HeadingLevel.H2,
                        enabled = isBodyFocused,
                        hapticsEnabled = hapticsEnabled,
                        onClick = { onToggleHeading(HeadingLevel.H2) }
                    )
                    KeycapTextButton(
                        label = "H3",
                        active = isBodyFocused && currentHeading == HeadingLevel.H3,
                        enabled = isBodyFocused,
                        hapticsEnabled = hapticsEnabled,
                        onClick = { onToggleHeading(HeadingLevel.H3) }
                    )

                    ToolbarDivider()

                    KeycapTextButton(
                        label = "B",
                        active = isBodyFocused && InlineStyleType.BOLD in activeInlineStyles,
                        enabled = isBodyFocused,
                        fontWeight = FontWeight.Bold,
                        hapticsEnabled = hapticsEnabled,
                        onClick = { onToggleInlineStyle(InlineStyleType.BOLD) }
                    )
                    KeycapTextButton(
                        label = "I",
                        active = isBodyFocused && InlineStyleType.ITALIC in activeInlineStyles,
                        enabled = isBodyFocused,
                        fontStyle = FontStyle.Italic,
                        hapticsEnabled = hapticsEnabled,
                        onClick = { onToggleInlineStyle(InlineStyleType.ITALIC) }
                    )
                    KeycapTextButton(
                        label = "U",
                        active = isBodyFocused && InlineStyleType.UNDERLINE in activeInlineStyles,
                        enabled = isBodyFocused,
                        textDecoration = TextDecoration.Underline,
                        hapticsEnabled = hapticsEnabled,
                        onClick = { onToggleInlineStyle(InlineStyleType.UNDERLINE) }
                    )
                    KeycapTextButton(
                        label = "S",
                        active = isBodyFocused && InlineStyleType.STRIKETHROUGH in activeInlineStyles,
                        enabled = isBodyFocused,
                        textDecoration = TextDecoration.LineThrough,
                        hapticsEnabled = hapticsEnabled,
                        onClick = { onToggleInlineStyle(InlineStyleType.STRIKETHROUGH) }
                    )

                    ToolbarDivider()

                    KeycapIconButton(
                        icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                        contentDescription = "Bullet list",
                        active = isBodyFocused && currentListKind == LineListKind.BULLET,
                        enabled = isBodyFocused,
                        hapticsEnabled = hapticsEnabled,
                        onClick = { onToggleList(LineListKind.BULLET) }
                    )
                    KeycapIconButton(
                        icon = Icons.Rounded.FormatListNumbered,
                        contentDescription = "Numbered list",
                        active = isBodyFocused && currentListKind == LineListKind.NUMBERED,
                        enabled = isBodyFocused,
                        hapticsEnabled = hapticsEnabled,
                        onClick = { onToggleList(LineListKind.NUMBERED) }
                    )
                    KeycapIconButton(
                        icon = Icons.Rounded.Link,
                        contentDescription = "Insert or apply link",
                        active = showLinkComposer || (isBodyFocused && InlineStyleType.LINK in activeInlineStyles),
                        enabled = isBodyFocused,
                        hapticsEnabled = hapticsEnabled,
                        onClick = { showLinkComposer = !showLinkComposer }
                    )
                }
            }

            // Minimal primary row: Undo, Redo, Heading cycle, Checklist, More (...), Studio Optics
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    KeycapIconButton(
                        icon = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = "Undo",
                        active = false,
                        enabled = canUndo,
                        hapticsEnabled = hapticsEnabled,
                        onClick = onUndo
                    )
                    KeycapIconButton(
                        icon = Icons.AutoMirrored.Rounded.Redo,
                        contentDescription = "Redo",
                        active = false,
                        enabled = canRedo,
                        hapticsEnabled = hapticsEnabled,
                        onClick = onRedo
                    )

                    ToolbarDivider()

                    val headingLabel = when {
                        !isBodyFocused || currentHeading == HeadingLevel.BODY -> "Aa"
                        else -> currentHeading.prefixTag.uppercase()
                    }
                    KeycapTextButton(
                        label = headingLabel,
                        active = isBodyFocused && currentHeading != HeadingLevel.BODY,
                        enabled = isBodyFocused,
                        hapticsEnabled = hapticsEnabled,
                        onClick = {
                            val nextHeading = when (currentHeading) {
                                HeadingLevel.BODY -> HeadingLevel.H1
                                HeadingLevel.H1 -> HeadingLevel.H2
                                HeadingLevel.H2 -> HeadingLevel.H3
                                HeadingLevel.H3 -> HeadingLevel.BODY
                            }
                            onToggleHeading(nextHeading)
                        }
                    )

                    KeycapIconButton(
                        icon = Icons.Rounded.CheckBox,
                        contentDescription = "Checklist",
                        active = isBodyFocused && (
                            currentListKind == LineListKind.CHECKLIST_UNCHECKED ||
                                currentListKind == LineListKind.CHECKLIST_CHECKED
                            ),
                        enabled = isBodyFocused,
                        hapticsEnabled = hapticsEnabled,
                        onClick = { onToggleList(LineListKind.CHECKLIST_UNCHECKED) }
                    )

                    KeycapIconButton(
                        icon = Icons.Rounded.MoreHoriz,
                        contentDescription = "More formatting options",
                        active = showMoreFormatting,
                        enabled = true,
                        hapticsEnabled = hapticsEnabled,
                        onClick = { showMoreFormatting = !showMoreFormatting }
                    )

                    if (detectedLinkAtCursor != null) {
                        KeycapIconButton(
                            icon = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "Open link",
                            active = true,
                            enabled = true,
                            hapticsEnabled = hapticsEnabled,
                            onClick = { onOpenLink(detectedLinkAtCursor) }
                        )
                    }
                }

                // Compact Optics / Lighting Sheet Trigger
                KeycapIconButton(
                    icon = Icons.Rounded.Tune,
                    contentDescription = "Open lighting & carriage controls",
                    active = false,
                    enabled = true,
                    hapticsEnabled = hapticsEnabled,
                    onClick = onOpenStudioSheet
                )
            }
        }
    }
}

@Composable
private fun ToolbarDivider() {
    val colors = TypecraftTheme.colors
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(14.dp)
            .background(colors.hairlineBorder)
    )
}

@Composable
private fun KeycapTextButton(
    label: String,
    active: Boolean,
    enabled: Boolean,
    hapticsEnabled: Boolean,
    fontWeight: FontWeight = FontWeight.SemiBold,
    fontStyle: FontStyle = FontStyle.Normal,
    textDecoration: TextDecoration = TextDecoration.None,
    onClick: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }

    val bg = if (active) colors.controlSelectedSurface else colors.controlSurface
    val textColor = when {
        !enabled -> colors.inkMuted.copy(alpha = 0.45f)
        active -> colors.onSelectedControlSurface
        else -> colors.onControlSurface
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(bg)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            )
            .semantics { contentDescription = label }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        BasicText(
            text = label,
            style = typography.controlLabel.copy(
                color = textColor,
                fontWeight = fontWeight,
                fontStyle = fontStyle,
                textDecoration = textDecoration
            )
        )
    }
}

@Composable
private fun KeycapIconButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    enabled: Boolean,
    hapticsEnabled: Boolean,
    onClick: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }

    val bg = if (active) colors.controlSelectedSurface else colors.controlSurface
    val tint = when {
        !enabled -> colors.inkMuted.copy(alpha = 0.45f)
        active -> colors.onSelectedControlSurface
        else -> colors.onControlSurface
    }

    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(bg)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(15.dp)
        )
    }
}
