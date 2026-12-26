package com.typecraft.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material.icons.rounded.OpenInNew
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
 * Compact vintage mechanical formatting keycap strip docked cleanly above the keyboard.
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
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onToggleHeading: (HeadingLevel) -> Unit,
    onToggleInlineStyle: (InlineStyleType) -> Unit,
    onToggleList: (LineListKind) -> Unit,
    onInsertLink: (url: String, label: String) -> Unit,
    onOpenLink: (String) -> Unit,
    onToolbarScrollActiveChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val scrollState = rememberScrollState()

    var showLinkComposer by remember { mutableStateOf(false) }
    var linkUrlInput by remember { mutableStateOf("") }
    var linkLabelInput by remember { mutableStateOf("") }

    LaunchedEffect(scrollState.isScrollInProgress) {
        onToolbarScrollActiveChange(scrollState.isScrollInProgress)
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
                .border(1.dp, colors.hairlineBorder.copy(alpha = 0.7f)),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AnimatedVisibility(visible = showLinkComposer) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.surfaceInset)
                            .border(1.dp, colors.hairlineBorder, RoundedCornerShape(8.dp))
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
                            .border(1.dp, colors.hairlineBorder, RoundedCornerShape(8.dp))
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
                        onClick = { showLinkComposer = false }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(scrollState)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Undo / Redo
                KeycapIconButton(
                    icon = Icons.AutoMirrored.Rounded.Undo,
                    contentDescription = "Undo",
                    active = false,
                    enabled = canUndo,
                    onClick = onUndo
                )
                KeycapIconButton(
                    icon = Icons.AutoMirrored.Rounded.Redo,
                    contentDescription = "Redo",
                    active = false,
                    enabled = canRedo,
                    onClick = onRedo
                )

                ToolbarDivider()

                // Headings H1 / H2 / H3
                KeycapTextButton(
                    label = "H1",
                    active = isBodyFocused && currentHeading == HeadingLevel.H1,
                    enabled = isBodyFocused,
                    onClick = { onToggleHeading(HeadingLevel.H1) }
                )
                KeycapTextButton(
                    label = "H2",
                    active = isBodyFocused && currentHeading == HeadingLevel.H2,
                    enabled = isBodyFocused,
                    onClick = { onToggleHeading(HeadingLevel.H2) }
                )
                KeycapTextButton(
                    label = "H3",
                    active = isBodyFocused && currentHeading == HeadingLevel.H3,
                    enabled = isBodyFocused,
                    onClick = { onToggleHeading(HeadingLevel.H3) }
                )

                ToolbarDivider()

                // Inline styles: Bold, Italic, Underline, Strikethrough
                KeycapTextButton(
                    label = "B",
                    active = isBodyFocused && InlineStyleType.BOLD in activeInlineStyles,
                    enabled = isBodyFocused,
                    fontWeight = FontWeight.Bold,
                    onClick = { onToggleInlineStyle(InlineStyleType.BOLD) }
                )
                KeycapTextButton(
                    label = "I",
                    active = isBodyFocused && InlineStyleType.ITALIC in activeInlineStyles,
                    enabled = isBodyFocused,
                    fontStyle = FontStyle.Italic,
                    onClick = { onToggleInlineStyle(InlineStyleType.ITALIC) }
                )
                KeycapTextButton(
                    label = "U",
                    active = isBodyFocused && InlineStyleType.UNDERLINE in activeInlineStyles,
                    enabled = isBodyFocused,
                    textDecoration = TextDecoration.Underline,
                    onClick = { onToggleInlineStyle(InlineStyleType.UNDERLINE) }
                )
                KeycapTextButton(
                    label = "S",
                    active = isBodyFocused && InlineStyleType.STRIKETHROUGH in activeInlineStyles,
                    enabled = isBodyFocused,
                    textDecoration = TextDecoration.LineThrough,
                    onClick = { onToggleInlineStyle(InlineStyleType.STRIKETHROUGH) }
                )

                ToolbarDivider()

                // Lists: Bullet, Numbered, Interactive Checklist
                KeycapIconButton(
                    icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                    contentDescription = "Bullet list",
                    active = isBodyFocused && currentListKind == LineListKind.BULLET,
                    enabled = isBodyFocused,
                    onClick = { onToggleList(LineListKind.BULLET) }
                )
                KeycapIconButton(
                    icon = Icons.Rounded.FormatListNumbered,
                    contentDescription = "Numbered list",
                    active = isBodyFocused && currentListKind == LineListKind.NUMBERED,
                    enabled = isBodyFocused,
                    onClick = { onToggleList(LineListKind.NUMBERED) }
                )
                KeycapIconButton(
                    icon = Icons.Rounded.CheckBox,
                    contentDescription = "Checklist",
                    active = isBodyFocused && (
                        currentListKind == LineListKind.CHECKLIST_UNCHECKED ||
                            currentListKind == LineListKind.CHECKLIST_CHECKED
                        ),
                    enabled = isBodyFocused,
                    onClick = { onToggleList(LineListKind.CHECKLIST_UNCHECKED) }
                )

                ToolbarDivider()

                // Link insertion & Open action
                KeycapIconButton(
                    icon = Icons.Rounded.Link,
                    contentDescription = "Insert or apply link",
                    active = showLinkComposer || (isBodyFocused && InlineStyleType.LINK in activeInlineStyles),
                    enabled = isBodyFocused,
                    onClick = { showLinkComposer = !showLinkComposer }
                )

                if (detectedLinkAtCursor != null) {
                    KeycapIconButton(
                        icon = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = "Open link",
                        active = true,
                        enabled = true,
                        onClick = { onOpenLink(detectedLinkAtCursor) }
                    )
                }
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
            .height(16.dp)
            .background(colors.hairlineBorder.copy(alpha = 0.7f))
    )
}

@Composable
private fun KeycapTextButton(
    label: String,
    active: Boolean,
    enabled: Boolean,
    fontWeight: FontWeight = FontWeight.SemiBold,
    fontStyle: FontStyle = FontStyle.Normal,
    textDecoration: TextDecoration = TextDecoration.None,
    onClick: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }

    val textColor = when {
        !enabled -> colors.inkMuted.copy(alpha = 0.4f)
        active -> colors.capsuleAccent
        else -> colors.inkPrimary
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(
                when {
                    active -> colors.capsuleBody
                    else -> colors.railMetalBase.copy(alpha = 0.85f)
                }
            )
            .border(
                width = 1.dp,
                color = if (active) colors.capsuleAccent else colors.railMetalHighlight.copy(alpha = 0.65f),
                shape = RoundedCornerShape(7.dp)
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            )
            .semantics { contentDescription = label }
            .padding(horizontal = 9.dp, vertical = 5.dp),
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
    onClick: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }

    val tint = when {
        !enabled -> colors.inkMuted.copy(alpha = 0.4f)
        active -> colors.capsuleAccent
        else -> colors.inkPrimary
    }

    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(
                if (active) colors.capsuleBody else colors.railMetalBase.copy(alpha = 0.85f)
            )
            .border(
                width = 1.dp,
                color = if (active) colors.capsuleAccent else colors.railMetalHighlight.copy(alpha = 0.65f),
                shape = RoundedCornerShape(7.dp)
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
