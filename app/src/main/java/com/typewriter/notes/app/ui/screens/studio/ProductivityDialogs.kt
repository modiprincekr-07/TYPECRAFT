package com.typewriter.notes.app.ui.screens.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.typewriter.notes.app.studio.productivity.LibraryWritingSummary
import com.typewriter.notes.app.studio.productivity.NoteTemplate
import com.typewriter.notes.app.studio.productivity.NoteTemplates
import com.typewriter.notes.app.studio.productivity.OccasionDateCalculator
import com.typewriter.notes.app.studio.productivity.OccasionReminder
import com.typewriter.notes.app.studio.productivity.OccasionType
import com.typewriter.notes.app.studio.productivity.WritingStatsSnapshot
import com.typewriter.notes.app.ui.theme.TypecraftTheme

@Composable
fun TemplatePickerDialog(
    onSelectTemplate: (NoteTemplate) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .heightIn(max = 560.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(colors.surfaceElevated)
                .border(0.8.dp, colors.hairlineBorder, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    BasicText(
                        text = "NEW FROM TEMPLATE",
                        style = typography.controlLabel.copy(color = colors.capsuleAccent)
                    )
                    BasicText(
                        text = "Choose a vintage dispatch layout",
                        style = typography.metadata.copy(color = colors.inkSecondary)
                    )
                }
                ProductivityCloseButton(
                    contentDesc = "Close template picker",
                    onClick = onDismiss
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NoteTemplates.all.forEach { template ->
                    val interaction = remember { MutableInteractionSource() }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(11.dp))
                            .background(colors.backgroundSecondary.copy(alpha = 0.65f))
                            .clickable(
                                interactionSource = interaction,
                                indication = null,
                                role = Role.Button,
                                onClick = {
                                    onSelectTemplate(template)
                                    onDismiss()
                                }
                            )
                            .semantics { contentDescription = "Create note from ${template.name} template" }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.controlSurface),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Description,
                                contentDescription = null,
                                tint = colors.capsuleAccent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            BasicText(
                                text = template.name,
                                style = typography.h3.copy(color = colors.inkPrimary)
                            )
                            BasicText(
                                text = template.description,
                                style = typography.metadata.copy(color = colors.inkSecondary),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NoteStatsDialog(
    noteTitle: String,
    stats: WritingStatsSnapshot,
    onDismiss: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.surfaceElevated)
                .border(0.8.dp, colors.hairlineBorder, RoundedCornerShape(16.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    BasicText(
                        text = "WRITING TELEMETRY",
                        style = typography.controlLabel.copy(color = colors.capsuleAccent)
                    )
                    BasicText(
                        text = noteTitle.ifBlank { "Untitled Dispatch" },
                        style = typography.h2.copy(color = colors.inkPrimary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                ProductivityCloseButton(
                    contentDesc = "Close note stats",
                    onClick = onDismiss
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("WORDS", stats.wordCount.toString(), Modifier.weight(1f))
                    StatTile("READ TIME", stats.readingTimeLabel, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("CHARACTERS", stats.charCount.toString(), Modifier.weight(1f))
                    StatTile("NO SPACES", stats.charCountNoSpaces.toString(), Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("PARAGRAPHS", stats.paragraphCount.toString(), Modifier.weight(1f))
                    StatTile("LINES", stats.lineCount.toString(), Modifier.weight(1f))
                }
                if (stats.checklistTotal > 0) {
                    StatTile(
                        "CHECKLIST PROGRESS",
                        "${stats.checklistCompleted} / ${stats.checklistTotal} done",
                        Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
fun LibraryStatsDialog(
    summary: LibraryWritingSummary,
    onDismiss: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.surfaceElevated)
                .border(0.8.dp, colors.hairlineBorder, RoundedCornerShape(16.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    BasicText(
                        text = "ARCHIVE STATS",
                        style = typography.controlLabel.copy(color = colors.capsuleAccent)
                    )
                    BasicText(
                        text = "Writing Summary",
                        style = typography.h2.copy(color = colors.inkPrimary)
                    )
                }
                ProductivityCloseButton(
                    contentDesc = "Close library stats",
                    onClick = onDismiss
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("ACTIVE SHEETS", summary.activeNoteCount.toString(), Modifier.weight(1f))
                    StatTile("FAVOURITES", summary.favouriteCount.toString(), Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("TOTAL WORDS", summary.totalWords.toString(), Modifier.weight(1f))
                    StatTile("READ TIME", "${summary.totalReadingMinutes} min", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("CHARACTERS", summary.totalChars.toString(), Modifier.weight(1f))
                    StatTile("PARAGRAPHS", summary.totalParagraphs.toString(), Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun OccasionRemindersDialog(
    reminders: List<OccasionReminder>,
    onAddReminder: (OccasionReminder) -> Unit,
    onToggleEnabled: (String) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography

    var title by remember { mutableStateOf("") }
    var noteHint by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(OccasionType.BIRTHDAY) }
    var month by remember { mutableIntStateOf(1) }
    var day by remember { mutableIntStateOf(1) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .heightIn(max = 580.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(colors.surfaceElevated)
                .border(0.8.dp, colors.hairlineBorder, RoundedCornerShape(16.dp))
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    BasicText(
                        text = "OCCASION REMINDERS",
                        style = typography.controlLabel.copy(color = colors.capsuleAccent)
                    )
                    BasicText(
                        text = "Yearly offline birthday & anniversary alerts",
                        style = typography.metadata.copy(color = colors.inkSecondary)
                    )
                }
                ProductivityCloseButton(
                    contentDesc = "Close occasion reminders",
                    onClick = onDismiss
                )
            }

            // Add new reminder card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.backgroundSecondary.copy(alpha = 0.65f))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OccasionType.entries.forEach { type ->
                        val active = type == selectedType
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) colors.controlSelectedSurface else colors.controlSurface)
                                .clickable(role = Role.RadioButton) { selectedType = type }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            BasicText(
                                text = type.label,
                                style = typography.controlLabel.copy(
                                    color = if (active) colors.onSelectedControlSurface else colors.onControlSurface
                                )
                            )
                        }
                    }
                }

                ReminderField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = "Name or occasion (e.g. Mom's Birthday)"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StepperChip(
                        label = "MONTH",
                        valueText = OccasionDateCalculator.formatMonthDay(month, 1).substringBefore(' '),
                        onDecrement = { month = if (month <= 1) 12 else month - 1 },
                        onIncrement = { month = if (month >= 12) 1 else month + 1 },
                        modifier = Modifier.weight(1f)
                    )
                    StepperChip(
                        label = "DAY",
                        valueText = day.toString(),
                        onDecrement = { day = if (day <= 1) 31 else day - 1 },
                        onIncrement = { day = if (day >= 31) 1 else day + 1 },
                        modifier = Modifier.weight(1f)
                    )
                }

                ReminderField(
                    value = noteHint,
                    onValueChange = { noteHint = it },
                    placeholder = "Optional gift or card note hint"
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (title.isNotBlank()) colors.controlSelectedSurface else colors.controlSurface)
                        .clickable(enabled = title.isNotBlank(), role = Role.Button) {
                            onAddReminder(
                                OccasionReminder(
                                    title = title.trim(),
                                    type = selectedType,
                                    month = month,
                                    day = day,
                                    noteHint = noteHint.trim(),
                                    enabled = true
                                )
                            )
                            title = ""
                            noteHint = ""
                        }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText(
                        text = "ADD YEARLY REMINDER",
                        style = typography.controlLabel.copy(
                            color = if (title.isNotBlank()) colors.onSelectedControlSurface else colors.inkMuted
                        )
                    )
                }
            }

            if (reminders.isEmpty()) {
                BasicText(
                    text = "No occasion reminders saved yet.",
                    style = typography.metadata.copy(color = colors.inkMuted),
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    reminders.forEach { reminder ->
                        val daysLeft = OccasionDateCalculator.daysUntilNext(
                            month = reminder.month,
                            day = reminder.day,
                            lastNotifiedYear = reminder.lastNotifiedYear
                        )
                        val countdown = when (daysLeft) {
                            0 -> "Today!"
                            1 -> "Tomorrow"
                            else -> "In $daysLeft days"
                        }
                        val icon = when (reminder.type) {
                            OccasionType.BIRTHDAY -> Icons.Rounded.Cake
                            OccasionType.ANNIVERSARY -> Icons.Rounded.Favorite
                            OccasionType.OTHER -> Icons.Rounded.Event
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.backgroundSecondary.copy(alpha = 0.5f))
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (reminder.enabled) colors.capsuleAccent else colors.inkMuted,
                                modifier = Modifier.size(16.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                BasicText(
                                    text = reminder.title,
                                    style = typography.h3.copy(
                                        color = if (reminder.enabled) colors.inkPrimary else colors.inkMuted
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                BasicText(
                                    text = "${OccasionDateCalculator.formatMonthDay(reminder.month, reminder.day)} · $countdown · Yearly",
                                    style = typography.metadata.copy(color = colors.inkSecondary)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(
                                        if (reminder.enabled) colors.controlSelectedSurface else colors.controlSurface
                                    )
                                    .clickable(role = Role.Switch) { onToggleEnabled(reminder.id) }
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                BasicText(
                                    text = if (reminder.enabled) "ON" else "OFF",
                                    style = typography.controlLabel.copy(
                                        color = if (reminder.enabled) colors.onSelectedControlSurface else colors.inkMuted
                                    )
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .clickable(role = Role.Button) { onDeleteReminder(reminder.id) }
                                    .semantics { contentDescription = "Delete reminder ${reminder.title}" },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = colors.dangerInk,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(colors.backgroundSecondary.copy(alpha = 0.7f))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        BasicText(
            text = label,
            style = typography.controlLabel.copy(color = colors.inkSecondary)
        )
        BasicText(
            text = value,
            style = typography.h2.copy(
                color = colors.inkPrimary,
                fontWeight = FontWeight.SemiBold
            )
        )
    }
}

@Composable
private fun ReminderField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography

    Box(
        modifier = Modifier
            .fillMaxWidth()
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
private fun StepperChip(
    label: String,
    valueText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surfaceInset)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicText(
            text = "−",
            style = typography.h3.copy(color = colors.capsuleAccent),
            modifier = Modifier
                .clip(RoundedCornerShape(5.dp))
                .clickable(role = Role.Button, onClick = onDecrement)
                .padding(horizontal = 6.dp, vertical = 2.dp)
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BasicText(
                text = label,
                style = typography.controlLabel.copy(color = colors.inkMuted)
            )
            BasicText(
                text = valueText,
                style = typography.numericValue.copy(color = colors.inkPrimary)
            )
        }
        BasicText(
            text = "+",
            style = typography.h3.copy(color = colors.capsuleAccent),
            modifier = Modifier
                .clip(RoundedCornerShape(5.dp))
                .clickable(role = Role.Button, onClick = onIncrement)
                .padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun ProductivityCloseButton(
    contentDesc: String,
    onClick: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(colors.controlSurface)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .semantics { contentDescription = contentDesc },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = null,
            tint = colors.onControlSurface,
            modifier = Modifier.size(16.dp)
        )
    }
}
