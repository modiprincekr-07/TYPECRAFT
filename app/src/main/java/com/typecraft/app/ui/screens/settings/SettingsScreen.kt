package com.typecraft.app.ui.screens.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.typecraft.app.data.local.EditorControlParam
import com.typecraft.app.data.local.EditorControlSettings
import com.typecraft.app.data.local.PhysicsFeelPreset
import com.typecraft.app.data.local.StudioPreferences
import com.typecraft.app.data.local.TypecraftFontVariant
import com.typecraft.app.data.repository.NoteExporter
import com.typecraft.app.data.repository.NotesRepository
import com.typecraft.app.data.repository.SettingsRepository
import com.typecraft.app.notifications.PinnedNoteNotificationManager
import com.typecraft.app.ui.components.MechanicalParameterSlider
import com.typecraft.app.ui.theme.TypecraftTheme
import com.typecraft.app.ui.theme.TypecraftThemeMode
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val FONT_SCALE_OPTIONS = listOf(0.85f, 1.00f, 1.15f, 1.30f)

/**
 * Page 3 (Swipe Right from Archive / Top Studio Gear Icon): Borderless Studio Controls,
 * Typewriter Sound Engine, Accessibility, Notifications, Offline Backup, and Note Export.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    themeMode: TypecraftThemeMode,
    onSelectTheme: (TypecraftThemeMode) -> Unit,
    settingsRepository: SettingsRepository? = null,
    notesRepository: NotesRepository? = null,
    activeNoteId: Long? = null,
    studioPreferences: StudioPreferences = StudioPreferences(),
    modifier: Modifier = Modifier
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val categories by (
        notesRepository?.categories?.collectAsStateWithLifecycle(initialValue = emptyList())
            ?: remember { mutableStateOf(emptyList()) }
        )
    val editorControls by (
        settingsRepository?.editorControls?.collectAsStateWithLifecycle(initialValue = EditorControlSettings())
            ?: remember { mutableStateOf(EditorControlSettings()) }
        )
    val activeNoteItem by (
        if (notesRepository != null && activeNoteId != null) {
            notesRepository.observeNote(activeNoteId).collectAsStateWithLifecycle(initialValue = null)
        } else {
            remember { mutableStateOf(null) }
        }
        )

    var hasNotifPermission by remember {
        mutableStateOf(PinnedNoteNotificationManager.hasNotificationPermission(context))
    }
    var studioFeedback by remember { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotifPermission = PinnedNoteNotificationManager.hasNotificationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri == null || notesRepository == null) return@rememberLauncherForActivityResult
        scope.launch {
            val resultMessage = runCatching {
                val json = notesRepository.exportFullBackupJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Unable to open output stream")
                }
                "BACKUP EXPORTED CLEANLY"
            }.getOrElse { err -> "EXPORT FAILED: ${err.message ?: "IO error"}" }
            studioFeedback = resultMessage
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null || notesRepository == null) return@rememberLauncherForActivityResult
        scope.launch {
            val resultMessage = runCatching {
                val raw = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        it.readText()
                    } ?: error("Unable to read backup file")
                }
                val summary = notesRepository.importFullBackupJson(raw)
                "IMPORTED ${summary.notesImported} NOTES · ${summary.categoriesImported} SHELVES · ${summary.labelsImported} LABELS"
            }.getOrElse { err -> "IMPORT FAILED: ${err.message ?: "Invalid JSON"}" }
            studioFeedback = resultMessage
        }
    }

    val exportMarkdownFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri: Uri? ->
        val item = activeNoteItem ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val msg = runCatching {
                val md = NoteExporter.toMarkdown(item)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(md.toByteArray(Charsets.UTF_8))
                    } ?: error("Unable to open output stream")
                }
                "MARKDOWN SAVED"
            }.getOrElse { err -> "SAVE FAILED: ${err.message ?: "IO error"}" }
            studioFeedback = msg
        }
    }

    val areControlsAtDefault = EditorControlParam.entries.all { editorControls.isDefault(it) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        BasicText(
            text = "STUDIO // CALIBRATION",
            style = typography.metadata.copy(color = colors.inkSecondary)
        )
        BasicText(
            text = "Studio Controls",
            style = typography.h1.copy(color = colors.inkPrimary)
        )
        BasicText(
            text = "Appearance, typewriter acoustics, mechanics, accessibility, and offline backup.",
            style = typography.subtitle.copy(color = colors.inkSecondary)
        )

        if (studioFeedback != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.controlSelectedSurface)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                BasicText(
                    text = studioFeedback!!,
                    style = typography.controlLabel.copy(color = colors.onSelectedControlSurface)
                )
            }
        }

        // 1. THEME & APPEARANCE
        StudioSectionCard(title = "THEME & APPEARANCE") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TypecraftThemeMode.entries.forEach { mode ->
                    val selected = mode == themeMode
                    StudioSelectBox(
                        label = mode.displayName,
                        selected = selected,
                        onClick = { onSelectTheme(mode) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            BasicText(
                text = "TYPEFACE VARIANT",
                style = typography.controlLabel.copy(color = colors.inkSecondary)
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TypecraftFontVariant.entries.forEach { variant ->
                    val selected = variant == studioPreferences.fontVariant
                    StudioOptionRow(
                        title = variant.displayName,
                        subtitle = variant.subtitle,
                        selected = selected,
                        onClick = {
                            scope.launch { settingsRepository?.setFontVariant(variant) }
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicText(
                    text = "FONT SCALE",
                    style = typography.controlLabel.copy(color = colors.inkSecondary)
                )
                BasicText(
                    text = String.format(Locale.US, "%.2fx", studioPreferences.fontScale),
                    style = typography.numericValue.copy(color = colors.capsuleAccent)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FONT_SCALE_OPTIONS.forEach { scale ->
                    val selected = kotlin.math.abs(studioPreferences.fontScale - scale) < 0.03f
                    StudioPillButton(
                        label = String.format(Locale.US, "%.2fx", scale),
                        selected = selected,
                        onClick = {
                            scope.launch { settingsRepository?.setFontScale(scale) }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            BasicText(
                text = "DEFAULT CATEGORY FOR NEW DRAFTS",
                style = typography.controlLabel.copy(color = colors.inkSecondary)
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StudioPillButton(
                    label = "None",
                    selected = studioPreferences.defaultCategoryId == null,
                    onClick = {
                        scope.launch { settingsRepository?.setDefaultCategoryId(null) }
                    }
                )
                categories.forEach { cat ->
                    StudioPillButton(
                        label = cat.name,
                        selected = studioPreferences.defaultCategoryId == cat.id,
                        onClick = {
                            scope.launch { settingsRepository?.setDefaultCategoryId(cat.id) }
                        }
                    )
                }
            }
        }

        // 2. PHYSICS, ACOUSTICS & MOTION STUDIO
        StudioSectionCard(title = "MECHANICS & SOUND ENGINE") {
            StudioToggleRow(
                title = "Typewriter Keystroke Sound",
                subtitle = "Synthesized mechanical clack, spacebar thud, backspace & bell",
                checked = studioPreferences.soundEnabled,
                onToggle = {
                    scope.launch {
                        settingsRepository?.setSoundEnabled(!studioPreferences.soundEnabled)
                    }
                }
            )

            if (studioPreferences.soundEnabled) {
                MechanicalParameterSlider(
                    param = EditorControlParam.LIGHT, // Reused UI slider range 0..1 below via custom wrapper
                    value = studioPreferences.soundVolume,
                    onValueChange = { nextVol ->
                        scope.launch { settingsRepository?.setSoundVolume(nextVol) }
                    },
                    onReset = {
                        scope.launch { settingsRepository?.setSoundVolume(0.75f) }
                    },
                    labelOverride = "SOUND VOLUME",
                    defaultValueOverride = 0.75f,
                    hapticsEnabled = studioPreferences.hapticsEnabled
                )
            }

            StudioToggleRow(
                title = "Haptic Mechanical Click",
                subtitle = "Tactile striker click impulse on keypress and slider detents",
                checked = studioPreferences.hapticsEnabled,
                onToggle = {
                    scope.launch {
                        settingsRepository?.setHapticsEnabled(!studioPreferences.hapticsEnabled)
                    }
                }
            )

            StudioToggleRow(
                title = "Reduced Motion (Accessibility)",
                subtitle = "Softens striker recoil and filament drift while keeping exact caret tracking",
                checked = studioPreferences.reducedMotion,
                onToggle = {
                    scope.launch {
                        settingsRepository?.setReducedMotion(!studioPreferences.reducedMotion)
                    }
                }
            )

            BasicText(
                text = "ANIMATION FEEL PRESET",
                style = typography.controlLabel.copy(color = colors.inkSecondary)
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PhysicsFeelPreset.entries.forEach { preset ->
                    StudioOptionRow(
                        title = preset.displayName,
                        subtitle = preset.description,
                        selected = preset == studioPreferences.physicsPreset,
                        onClick = {
                            scope.launch { settingsRepository?.setPhysicsPreset(preset) }
                        }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (areControlsAtDefault) colors.controlSurface else colors.controlSelectedSurface)
                    .clickable(enabled = !areControlsAtDefault, role = Role.Button) {
                        scope.launch {
                            settingsRepository?.resetAllSpotlightControls()
                            studioFeedback = "SPOTLIGHT SLIDERS RESET TO DEFAULT"
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    BasicText(
                        text = "Reset Spotlight Sliders",
                        style = typography.h3.copy(
                            color = if (areControlsAtDefault) colors.onControlSurface else colors.onSelectedControlSurface
                        )
                    )
                    BasicText(
                        text = if (areControlsAtDefault) {
                            "Light, Low, Spread, Fall, Reach, Size at defaults"
                        } else {
                            "Restore Light, Low, Spread, Fall, Reach, Size"
                        },
                        style = typography.metadata.copy(
                            color = if (areControlsAtDefault) {
                                colors.inkMuted
                            } else {
                                colors.onSelectedControlSurface.copy(alpha = 0.78f)
                            }
                        )
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = "Reset all spotlight sliders",
                    tint = if (areControlsAtDefault) colors.inkMuted else colors.onSelectedControlSurface,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // 3. NOTIFICATIONS & OFFLINE BACKUP / EXPORT
        StudioSectionCard(title = "NOTIFICATIONS & DATA") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(9.dp))
                    .background(colors.controlSurface)
                    .clickable(role = Role.Button) {
                        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        }
                        runCatching { context.startActivity(intent) }.onFailure {
                            val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", context.packageName, null)
                            }
                            runCatching { context.startActivity(fallback) }
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    BasicText(
                        text = "System Notification Settings",
                        style = typography.h3.copy(color = colors.onControlSurface)
                    )
                    BasicText(
                        text = if (hasNotifPermission) {
                            "STATUS: GRANTED — Pinned Tray Ready"
                        } else {
                            "STATUS: DISABLED — Tap to Enable in System Settings"
                        },
                        style = typography.controlLabel.copy(
                            color = if (hasNotifPermission) colors.capsuleAccent else colors.dangerInk
                        )
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = "Open notification settings",
                    tint = colors.capsuleAccent,
                    modifier = Modifier.size(16.dp)
                )
            }

            BasicText(
                text = "FULL LIBRARY BACKUP (100% OFFLINE JSON)",
                style = typography.controlLabel.copy(color = colors.inkSecondary)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StudioActionChip(
                    icon = Icons.Rounded.Upload,
                    label = "EXPORT JSON",
                    onClick = {
                        exportBackupLauncher.launch("typecraft-backup-${System.currentTimeMillis()}.json")
                    },
                    modifier = Modifier.weight(1f)
                )
                StudioActionChip(
                    icon = Icons.Rounded.Download,
                    label = "IMPORT JSON",
                    onClick = {
                        importBackupLauncher.launch(arrayOf("application/json", "text/*"))
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            val currentItem = activeNoteItem
            BasicText(
                text = "EXPORT ACTIVE NOTE (${currentItem?.note?.title?.ifBlank { "Untitled" } ?: "None"})",
                style = typography.controlLabel.copy(color = colors.inkSecondary)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StudioActionChip(
                    icon = Icons.Rounded.Share,
                    label = "SHARE .TXT",
                    enabled = currentItem != null,
                    onClick = {
                        val item = currentItem ?: return@StudioActionChip
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_SUBJECT,
                                NoteExporter.suggestedFileName(item.note.title, "txt")
                            )
                            putExtra(Intent.EXTRA_TEXT, NoteExporter.toPlainText(item))
                        }
                        context.startActivity(Intent.createChooser(send, "Share as .txt"))
                    },
                    modifier = Modifier.weight(1f)
                )
                StudioActionChip(
                    icon = Icons.Rounded.Share,
                    label = "SHARE .MD",
                    enabled = currentItem != null,
                    onClick = {
                        val item = currentItem ?: return@StudioActionChip
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_SUBJECT,
                                NoteExporter.suggestedFileName(item.note.title, "md")
                            )
                            putExtra(Intent.EXTRA_TEXT, NoteExporter.toMarkdown(item))
                        }
                        context.startActivity(Intent.createChooser(send, "Share as .md"))
                    },
                    modifier = Modifier.weight(1f)
                )
                StudioActionChip(
                    icon = Icons.Rounded.Upload,
                    label = "SAVE .MD",
                    enabled = currentItem != null,
                    onClick = {
                        val item = currentItem ?: return@StudioActionChip
                        exportMarkdownFileLauncher.launch(
                            NoteExporter.suggestedFileName(item.note.title, "md")
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        BasicText(
            text = "← SWIPE LEFT TO RETURN TO ARCHIVE",
            style = typography.controlLabel.copy(color = colors.inkMuted)
        )
    }
}

@Composable
private fun StudioSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (colors.isDark) 6.dp else 3.dp,
                shape = RoundedCornerShape(14.dp),
                ambientColor = colors.paperSheetEdgeShadow,
                spotColor = colors.paperSheetEdgeShadow
            )
            .clip(RoundedCornerShape(14.dp))
            .background(colors.paperSheetPrimary)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        BasicText(
            text = title,
            style = typography.controlLabel.copy(color = colors.capsuleAccent)
        )
        content()
    }
}

@Composable
private fun StudioSelectBox(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val interaction = remember { MutableInteractionSource() }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.controlSelectedSurface else colors.controlSurface)
            .then(
                if (selected) {
                    Modifier.border(1.dp, colors.capsuleAccent.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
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
            .semantics { contentDescription = "Select $label" }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (selected) colors.capsuleAccent else colors.inkMuted.copy(alpha = 0.45f))
        )
        BasicText(
            text = label,
            style = typography.h3.copy(
                color = if (selected) colors.onSelectedControlSurface else colors.onControlSurface
            )
        )
    }
}

@Composable
private fun StudioOptionRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val interaction = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) colors.controlSelectedSurface else colors.controlSurface)
            .then(
                if (selected) {
                    Modifier.border(1.dp, colors.capsuleAccent.copy(alpha = 0.65f), RoundedCornerShape(9.dp))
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
            .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (selected) colors.capsuleAccent else colors.inkMuted.copy(alpha = 0.4f))
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            BasicText(
                text = title,
                style = typography.h3.copy(
                    color = if (selected) colors.onSelectedControlSurface else colors.onControlSurface
                )
            )
            BasicText(
                text = subtitle,
                style = typography.metadata.copy(
                    color = if (selected) {
                        colors.onSelectedControlSurface.copy(alpha = 0.78f)
                    } else {
                        colors.inkSecondary
                    }
                )
            )
        }
    }
}

@Composable
private fun StudioToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val interaction = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(colors.controlSurface.copy(alpha = 0.75f))
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Switch,
                onClick = onToggle
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f).padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            BasicText(
                text = title,
                style = typography.h3.copy(color = colors.inkPrimary)
            )
            BasicText(
                text = subtitle,
                style = typography.metadata.copy(color = colors.inkSecondary)
            )
        }

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(if (checked) colors.controlSelectedSurface else colors.surfaceInset)
                .padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            BasicText(
                text = if (checked) "ON" else "OFF",
                style = typography.controlLabel.copy(
                    color = if (checked) colors.onSelectedControlSurface else colors.inkMuted
                )
            )
        }
    }
}

@Composable
private fun StudioPillButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val interaction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) colors.controlSelectedSurface else colors.controlSurface)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        BasicText(
            text = label,
            style = typography.controlLabel.copy(
                color = if (selected) colors.onSelectedControlSurface else colors.onControlSurface
            )
        )
    }
}

@Composable
private fun StudioActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val interaction = remember { MutableInteractionSource() }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (enabled) colors.controlSelectedSurface else colors.controlSurface.copy(alpha = 0.5f))
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 8.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) colors.onSelectedControlSurface else colors.inkMuted,
            modifier = Modifier.size(13.dp)
        )
        Box(modifier = Modifier.size(4.dp))
        BasicText(
            text = label,
            style = typography.controlLabel.copy(
                color = if (enabled) colors.onSelectedControlSurface else colors.inkMuted
            )
        )
    }
}
