package com.typewriter.notes.app.ui.screens.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Work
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.typewriter.notes.app.data.local.CategoryEntity
import com.typewriter.notes.app.data.local.LabelEntity
import com.typewriter.notes.app.data.local.NoteWithRelations
import com.typewriter.notes.app.ui.theme.TypecraftTheme

internal val CATEGORY_ICON_KEYS = listOf("folder", "book", "work", "tag", "clock")
internal val CATEGORY_COLOR_HEXES = listOf("#FFB74D", "#C86D2D", "#8E8B82", "#7A8B7B", "#9A7D62")

internal fun categoryIconFor(key: String): ImageVector = when (key) {
    "book" -> Icons.Rounded.Book
    "work" -> Icons.Rounded.Work
    "tag" -> Icons.Rounded.Tag
    "clock" -> Icons.Rounded.Schedule
    else -> Icons.Rounded.Folder
}

internal fun parseHexColorOrFallback(hex: String, fallback: Color): Color {
    return try {
        val cleaned = hex.removePrefix("#")
        val value = cleaned.toLong(16)
        when (cleaned.length) {
            6 -> Color(0xFF000000L or value)
            8 -> Color(value)
            else -> fallback
        }
    } catch (_: Throwable) {
        fallback
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VintageNoteActionsDialog(
    item: NoteWithRelations,
    categories: List<CategoryEntity>,
    labels: List<LabelEntity>,
    onDismiss: () -> Unit,
    onOpenInEditor: () -> Unit,
    onTogglePinInApp: () -> Unit,
    onToggleNotificationPin: () -> Unit,
    onToggleFavourite: () -> Unit,
    onAssignCategory: (Long?) -> Unit,
    onToggleLabel: (Long) -> Unit,
    onDuplicate: () -> Unit,
    onShare: () -> Unit,
    onExportTxt: () -> Unit = {},
    onExportMarkdown: () -> Unit = {},
    onCreateStoryCard: () -> Unit = {},
    onPrintPdf: () -> Unit = {},
    onSendEnvelope: () -> Unit = {},
    onOpenGarden: () -> Unit = {},
    onToggleArchive: () -> Unit,
    onMoveToTrash: () -> Unit,
    onRestore: () -> Unit,
    onRequestPermanentDelete: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val note = item.note
    val assignedLabelIds = remember(item.labels) { item.labels.map { it.id }.toSet() }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(colors.surfaceElevated)
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicText(
                    text = note.title.ifBlank { "Untitled Sheet" },
                    style = typography.h2.copy(color = colors.inkPrimary),
                    modifier = Modifier.weight(1f)
                )
                VintageIconCloseButton(onClick = onDismiss)
            }

            if (!note.isTrashed) {
                ActionRowItem(
                    icon = Icons.Rounded.Edit,
                    label = "Open in Editor",
                    accent = true,
                    onClick = {
                        onOpenInEditor()
                        onDismiss()
                    }
                )
                ActionRowItem(
                    icon = Icons.Rounded.PushPin,
                    label = if (note.isPinnedInApp) "Unpin in Library" else "Pin in Library",
                    active = note.isPinnedInApp,
                    onClick = onTogglePinInApp
                )
                ActionRowItem(
                    icon = Icons.Rounded.NotificationsActive,
                    label = if (note.isNotificationPinned) "Unpin Notification" else "Pin to Notification",
                    active = note.isNotificationPinned,
                    onClick = onToggleNotificationPin
                )
                ActionRowItem(
                    icon = Icons.Rounded.Star,
                    label = if (note.isFavourite) "Remove Favourite" else "Mark Favourite",
                    active = note.isFavourite,
                    onClick = onToggleFavourite
                )
                ActionRowItem(
                    icon = Icons.Rounded.ContentCopy,
                    label = "Duplicate Sheet",
                    onClick = {
                        onDuplicate()
                        onDismiss()
                    }
                )
                ActionRowItem(
                    icon = Icons.Rounded.Share,
                    label = "Share Plain Text",
                    onClick = {
                        onShare()
                        onDismiss()
                    }
                )
                ActionRowItem(
                    icon = Icons.Rounded.SaveAlt,
                    label = "Export as .txt",
                    onClick = {
                        onExportTxt()
                        onDismiss()
                    }
                )
                ActionRowItem(
                    icon = Icons.Rounded.SaveAlt,
                    label = "Export as .md (Markdown)",
                    onClick = {
                        onExportMarkdown()
                        onDismiss()
                    }
                )
                ActionRowItem(
                    icon = Icons.Rounded.Style,
                    label = "Create Story Card",
                    accent = true,
                    onClick = {
                        onCreateStoryCard()
                        onDismiss()
                    }
                )
                ActionRowItem(
                    icon = Icons.Rounded.Print,
                    label = "Print / Export PDF",
                    accent = true,
                    onClick = {
                        onPrintPdf()
                        onDismiss()
                    }
                )
                ActionRowItem(
                    icon = Icons.Rounded.Mail,
                    label = "Send as Envelope",
                    accent = true,
                    onClick = {
                        onSendEnvelope()
                        onDismiss()
                    }
                )
                ActionRowItem(
                    icon = Icons.Rounded.LocalFlorist,
                    label = "Type Garden Artwork",
                    accent = true,
                    onClick = {
                        onOpenGarden()
                        onDismiss()
                    }
                )
                ActionRowItem(
                    icon = Icons.Rounded.Archive,
                    label = if (note.isArchived) "Unarchive" else "Move to Archive",
                    active = note.isArchived,
                    onClick = {
                        onToggleArchive()
                        onDismiss()
                    }
                )
                ActionRowItem(
                    icon = Icons.Rounded.Delete,
                    label = "Move to Trash",
                    danger = true,
                    onClick = {
                        onMoveToTrash()
                        onDismiss()
                    }
                )

                BasicText(
                    text = "CATEGORY SHELF",
                    style = typography.controlLabel.copy(color = colors.inkSecondary)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VintageSelectChip(
                        label = "None",
                        selected = note.categoryId == null,
                        onClick = { onAssignCategory(null) }
                    )
                    categories.forEach { category ->
                        VintageSelectChip(
                            label = category.name,
                            selected = note.categoryId == category.id,
                            dotColor = parseHexColorOrFallback(category.subtleColorHex, colors.capsuleAccent),
                            onClick = { onAssignCategory(category.id) }
                        )
                    }
                }

                if (labels.isNotEmpty()) {
                    BasicText(
                        text = "LABELS (MULTI-SELECT)",
                        style = typography.controlLabel.copy(color = colors.inkSecondary)
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        labels.forEach { label ->
                            VintageSelectChip(
                                label = "#${label.name}",
                                selected = label.id in assignedLabelIds,
                                onClick = { onToggleLabel(label.id) }
                            )
                        }
                    }
                }
            } else {
                ActionRowItem(
                    icon = Icons.Rounded.RestoreFromTrash,
                    label = "Restore from Trash",
                    accent = true,
                    onClick = {
                        onRestore()
                        onDismiss()
                    }
                )
                ActionRowItem(
                    icon = Icons.Rounded.DeleteForever,
                    label = "Delete Permanently",
                    danger = true,
                    onClick = {
                        onDismiss()
                        onRequestPermanentDelete()
                    }
                )
            }
        }
    }
}

@Composable
internal fun VintageConfirmDeleteDialog(
    noteTitle: String,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.surfaceElevated)
                .border(1.dp, colors.dangerInk.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BasicText(
                text = "PERMANENTLY DELETE?",
                style = typography.controlLabel.copy(color = colors.dangerInk)
            )
            BasicText(
                text = "Remove \"${noteTitle.ifBlank { "Untitled Sheet" }}\" permanently? This action cannot be undone.",
                style = typography.body.copy(color = colors.inkPrimary)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                VintageSelectChip(
                    label = "CANCEL",
                    selected = false,
                    onClick = onDismiss
                )
                Box(modifier = Modifier.size(10.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.dangerInk)
                        .clickable(role = Role.Button, onClick = onConfirmDelete)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    BasicText(
                        text = "DELETE",
                        style = typography.controlLabel.copy(color = colors.onDarkControlInk)
                    )
                }
            }
        }
    }
}

@Composable
internal fun VintageCategoryManagerDialog(
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onCreate: (name: String, icon: String, colorHex: String) -> Unit,
    onRename: (Long, String) -> Unit,
    onDelete: (Long) -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    var newName by remember { mutableStateOf("") }
    var selectedIcon by remember { mutableStateOf(CATEGORY_ICON_KEYS.first()) }
    var selectedColor by remember { mutableStateOf(CATEGORY_COLOR_HEXES.first()) }
    var editingId by remember { mutableStateOf<Long?>(null) }
    var editingName by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(colors.surfaceElevated)
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicText(
                    text = "MANAGE CATEGORIES",
                    style = typography.controlLabel.copy(color = colors.capsuleAccent)
                )
                VintageIconCloseButton(onClick = onDismiss)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VintageInlineTextBox(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = "New category name",
                    modifier = Modifier.weight(1f)
                )
                VintageSelectChip(
                    label = "ADD",
                    selected = newName.isNotBlank(),
                    onClick = {
                        if (newName.isNotBlank()) {
                            onCreate(newName, selectedIcon, selectedColor)
                            newName = ""
                        }
                    }
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CATEGORY_ICON_KEYS.forEach { key ->
                    val active = key == selectedIcon
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (active) colors.controlSelectedSurface else colors.controlSurface)
                            .clickable(role = Role.RadioButton) { selectedIcon = key },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = categoryIconFor(key),
                            contentDescription = key,
                            tint = if (active) colors.onSelectedControlSurface else colors.onControlSurface,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Box(modifier = Modifier.weight(1f))
                CATEGORY_COLOR_HEXES.forEach { hex ->
                    val active = hex == selectedColor
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(parseHexColorOrFallback(hex, colors.capsuleAccent))
                            .then(
                                if (active) {
                                    Modifier.border(2.dp, colors.inkPrimary, CircleShape)
                                } else {
                                    Modifier
                                }
                            )
                            .clickable(role = Role.RadioButton) { selectedColor = hex }
                    )
                }
            }

            categories.forEach { cat ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(colors.backgroundSecondary.copy(alpha = 0.55f))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = categoryIconFor(cat.monochromeIcon),
                        contentDescription = null,
                        tint = parseHexColorOrFallback(cat.subtleColorHex, colors.capsuleAccent),
                        modifier = Modifier.size(15.dp)
                    )
                    if (editingId == cat.id) {
                        VintageInlineTextBox(
                            value = editingName,
                            onValueChange = { editingName = it },
                            placeholder = "Category name",
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Save category name",
                            tint = colors.capsuleAccent,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable(role = Role.Button) {
                                    if (editingName.isNotBlank()) onRename(cat.id, editingName)
                                    editingId = null
                                }
                        )
                    } else {
                        BasicText(
                            text = cat.name,
                            style = typography.body.copy(color = colors.inkPrimary),
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Rename ${cat.name}",
                            tint = colors.inkSecondary,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable(role = Role.Button) {
                                    editingId = cat.id
                                    editingName = cat.name
                                }
                        )
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Delete ${cat.name}",
                            tint = colors.dangerInk,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable(role = Role.Button) { onDelete(cat.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun VintageLabelManagerDialog(
    labels: List<LabelEntity>,
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit,
    onRename: (Long, String) -> Unit,
    onDelete: (Long) -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    var newName by remember { mutableStateOf("") }
    var editingId by remember { mutableStateOf<Long?>(null) }
    var editingName by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 480.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(colors.surfaceElevated)
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicText(
                    text = "MANAGE LABELS",
                    style = typography.controlLabel.copy(color = colors.capsuleAccent)
                )
                VintageIconCloseButton(onClick = onDismiss)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VintageInlineTextBox(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = "New label tag",
                    modifier = Modifier.weight(1f)
                )
                VintageSelectChip(
                    label = "ADD",
                    selected = newName.isNotBlank(),
                    onClick = {
                        if (newName.isNotBlank()) {
                            onCreate(newName)
                            newName = ""
                        }
                    }
                )
            }

            labels.forEach { label ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(colors.backgroundSecondary.copy(alpha = 0.55f))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (editingId == label.id) {
                        VintageInlineTextBox(
                            value = editingName,
                            onValueChange = { editingName = it },
                            placeholder = "Label name",
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Save label name",
                            tint = colors.capsuleAccent,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable(role = Role.Button) {
                                    if (editingName.isNotBlank()) onRename(label.id, editingName)
                                    editingId = null
                                }
                        )
                    } else {
                        BasicText(
                            text = "#${label.name}",
                            style = typography.body.copy(color = colors.inkPrimary),
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Rename ${label.name}",
                            tint = colors.inkSecondary,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable(role = Role.Button) {
                                    editingId = label.id
                                    editingName = label.name
                                }
                        )
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Delete ${label.name}",
                            tint = colors.dangerInk,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable(role = Role.Button) { onDelete(label.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionRowItem(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    accent: Boolean = false,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val interaction = remember { MutableInteractionSource() }
    val bg = if (active) colors.controlSelectedSurface else colors.controlSurface.copy(alpha = 0.72f)
    val fg = when {
        danger -> colors.dangerInk
        active -> colors.onSelectedControlSurface
        accent -> colors.capsuleAccent
        else -> colors.inkPrimary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(16.dp)
        )
        BasicText(
            text = label,
            style = typography.h3.copy(color = fg)
        )
    }
}

@Composable
internal fun VintageSelectChip(
    label: String,
    selected: Boolean,
    dotColor: Color? = null,
    onClick: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val interaction = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) colors.controlSelectedSurface else colors.controlSurface)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 11.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (dotColor != null) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
        BasicText(
            text = label,
            style = typography.controlLabel.copy(
                color = if (selected) colors.onSelectedControlSurface else colors.onControlSurface
            )
        )
    }
}

@Composable
private fun VintageInlineTextBox(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surfaceInset)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = typography.body.copy(color = colors.inkPrimary),
            cursorBrush = SolidColor(colors.caretColor),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
                if (value.isEmpty()) {
                    BasicText(
                        text = placeholder,
                        style = typography.body.copy(color = colors.inkMuted)
                    )
                }
                inner()
            }
        )
    }
}

@Composable
private fun VintageIconCloseButton(onClick: () -> Unit) {
    val colors = TypecraftTheme.colors
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(colors.controlSurface)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Close",
            tint = colors.onControlSurface,
            modifier = Modifier.size(14.dp)
        )
    }
}
