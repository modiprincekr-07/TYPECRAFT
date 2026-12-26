package com.typewriter.notes.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.unit.dp
import com.typewriter.notes.app.engine.editor.HeadingLevel
import com.typewriter.notes.app.engine.editor.InlineStyleType
import com.typewriter.notes.app.engine.editor.LineListKind
import com.typewriter.notes.app.ui.theme.TypecraftTheme

/**
 * Single-row, low-weight contextual studio formatting bar directly above the keyboard.
 * Shows only high-frequency controls (`Undo`, `Redo`, `Aa`, `B`, `Checklist`, `More` overflow,
 * and `Tune` optics sheet) with secondary formatting neatly housed in an overflow menu.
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

    var showOverflowMenu by remember { mutableStateOf(false) }
    var showLinkComposer by remember { mutableStateOf(false) }
    var linkUrlInput by remember { mutableStateOf("") }
    var linkLabelInput by remember { mutableStateOf("") }

    AnimatedVisibility(
        visible = visible,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.backgroundSecondary.copy(alpha = 0.96f))
                .padding(horizontal = 12.dp, vertical = 3.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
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
                            .clip(RoundedCornerShape(7.dp))
                            .background(colors.surfaceInset)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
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
                            .weight(0.70f)
                            .clip(RoundedCornerShape(7.dp))
                            .background(colors.surfaceInset)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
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

                    QuietTextControl(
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

                    QuietTextControl(
                        label = "×",
                        active = false,
                        enabled = true,
                        hapticsEnabled = hapticsEnabled,
                        onClick = { showLinkComposer = false }
                    )
                }
            }

            // Top hairline separator cleanly decoupling toolbar from IME
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(colors.hairlineBorder)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 1.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QuietIconControl(
                        icon = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = "Undo",
                        active = false,
                        enabled = canUndo,
                        hapticsEnabled = hapticsEnabled,
                        onClick = onUndo
                    )
                    QuietIconControl(
                        icon = Icons.AutoMirrored.Rounded.Redo,
                        contentDescription = "Redo",
                        active = false,
                        enabled = canRedo,
                        hapticsEnabled = hapticsEnabled,
                        onClick = onRedo
                    )

                    ToolbarHairlineDivider()

                    val headingLabel = when {
                        !isBodyFocused || currentHeading == HeadingLevel.BODY -> "Aa"
                        else -> currentHeading.prefixTag.uppercase()
                    }
                    QuietTextControl(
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

                    QuietTextControl(
                        label = "B",
                        active = isBodyFocused && InlineStyleType.BOLD in activeInlineStyles,
                        enabled = isBodyFocused,
                        fontWeight = FontWeight.Bold,
                        hapticsEnabled = hapticsEnabled,
                        onClick = { onToggleInlineStyle(InlineStyleType.BOLD) }
                    )

                    QuietIconControl(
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

                    // Compact overflow menu button housing secondary formatting options
                    Box {
                        QuietIconControl(
                            icon = Icons.Rounded.MoreHoriz,
                            contentDescription = "More formatting options",
                            active = showOverflowMenu || showLinkComposer,
                            enabled = true,
                            hapticsEnabled = hapticsEnabled,
                            onClick = { showOverflowMenu = true }
                        )

                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                            containerColor = colors.surfaceElevated
                        ) {
                            HeadingLevel.entries.forEach { level ->
                                val label = when (level) {
                                    HeadingLevel.BODY -> "Body Paragraph"
                                    HeadingLevel.H1 -> "Heading 1 (H1)"
                                    HeadingLevel.H2 -> "Heading 2 (H2)"
                                    HeadingLevel.H3 -> "Heading 3 (H3)"
                                }
                                OverflowFormatItem(
                                    label = label,
                                    selected = isBodyFocused && currentHeading == level,
                                    enabled = isBodyFocused,
                                    onClick = {
                                        showOverflowMenu = false
                                        onToggleHeading(level)
                                    }
                                )
                            }

                            OverflowFormatItem(
                                label = "Italic",
                                selected = isBodyFocused && InlineStyleType.ITALIC in activeInlineStyles,
                                enabled = isBodyFocused,
                                onClick = {
                                    showOverflowMenu = false
                                    onToggleInlineStyle(InlineStyleType.ITALIC)
                                }
                            )
                            OverflowFormatItem(
                                label = "Underline",
                                selected = isBodyFocused && InlineStyleType.UNDERLINE in activeInlineStyles,
                                enabled = isBodyFocused,
                                onClick = {
                                    showOverflowMenu = false
                                    onToggleInlineStyle(InlineStyleType.UNDERLINE)
                                }
                            )
                            OverflowFormatItem(
                                label = "Strikethrough",
                                selected = isBodyFocused && InlineStyleType.STRIKETHROUGH in activeInlineStyles,
                                enabled = isBodyFocused,
                                onClick = {
                                    showOverflowMenu = false
                                    onToggleInlineStyle(InlineStyleType.STRIKETHROUGH)
                                }
                            )
                            OverflowFormatItem(
                                label = "Bullet List",
                                icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                                selected = isBodyFocused && currentListKind == LineListKind.BULLET,
                                enabled = isBodyFocused,
                                onClick = {
                                    showOverflowMenu = false
                                    onToggleList(LineListKind.BULLET)
                                }
                            )
                            OverflowFormatItem(
                                label = "Numbered List",
                                icon = Icons.Rounded.FormatListNumbered,
                                selected = isBodyFocused && currentListKind == LineListKind.NUMBERED,
                                enabled = isBodyFocused,
                                onClick = {
                                    showOverflowMenu = false
                                    onToggleList(LineListKind.NUMBERED)
                                }
                            )
                            OverflowFormatItem(
                                label = "Insert Link...",
                                icon = Icons.Rounded.Link,
                                selected = showLinkComposer || (isBodyFocused && InlineStyleType.LINK in activeInlineStyles),
                                enabled = isBodyFocused,
                                onClick = {
                                    showOverflowMenu = false
                                    showLinkComposer = !showLinkComposer
                                }
                            )
                        }
                    }

                    if (detectedLinkAtCursor != null) {
                        QuietIconControl(
                            icon = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "Open link",
                            active = true,
                            enabled = true,
                            hapticsEnabled = hapticsEnabled,
                            onClick = { onOpenLink(detectedLinkAtCursor) }
                        )
                    }
                }

                QuietIconControl(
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
private fun OverflowFormatItem(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    icon: ImageVector? = null,
    onClick: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography

    DropdownMenuItem(
        enabled = enabled,
        text = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) colors.capsuleAccent else colors.inkSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                BasicText(
                    text = label,
                    style = typography.metadata.copy(
                        color = when {
                            !enabled -> colors.inkMuted.copy(alpha = 0.45f)
                            selected -> colors.capsuleAccent
                            else -> colors.inkPrimary
                        }
                    )
                )
            }
        },
        trailingIcon = if (selected) {
            {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = colors.capsuleAccent,
                    modifier = Modifier.size(15.dp)
                )
            }
        } else {
            null
        },
        onClick = onClick
    )
}

@Composable
private fun ToolbarHairlineDivider() {
    val colors = TypecraftTheme.colors
    Box(
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .width(1.dp)
            .height(14.dp)
            .background(colors.hairlineBorder)
    )
}

@Composable
private fun QuietTextControl(
    label: String,
    active: Boolean,
    enabled: Boolean,
    hapticsEnabled: Boolean,
    fontWeight: FontWeight = FontWeight.SemiBold,
    fontStyle: FontStyle = FontStyle.Normal,
    onClick: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }

    val bg = if (active) colors.capsuleAccent.copy(alpha = 0.16f) else Color.Transparent
    val textColor = when {
        !enabled -> colors.inkMuted.copy(alpha = 0.42f)
        active -> colors.capsuleAccent
        else -> colors.inkSecondary
    }

    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 38.dp, minHeight = 36.dp)
            .clip(RoundedCornerShape(6.dp))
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
            .padding(horizontal = 9.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        BasicText(
            text = label,
            style = typography.controlLabel.copy(
                color = textColor,
                fontWeight = fontWeight,
                fontStyle = fontStyle
            )
        )
    }
}

@Composable
private fun QuietIconControl(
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

    val bg = if (active) colors.capsuleAccent.copy(alpha = 0.16f) else Color.Transparent
    val tint = when {
        !enabled -> colors.inkMuted.copy(alpha = 0.42f)
        active -> colors.capsuleAccent
        else -> colors.inkSecondary
    }

    Box(
        modifier = Modifier
            .size(width = 38.dp, height = 36.dp)
            .clip(RoundedCornerShape(6.dp))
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
            modifier = Modifier.size(16.dp)
        )
    }
}
