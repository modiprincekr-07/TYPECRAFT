package com.typewriter.notes.app.ui.screens.settings

import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.typewriter.notes.app.BuildConfig
import com.typewriter.notes.app.data.local.EditorControlParam
import com.typewriter.notes.app.data.local.EditorControlSettings
import com.typewriter.notes.app.data.local.PhysicsFeelPreset
import com.typewriter.notes.app.data.local.StudioPreferences
import com.typewriter.notes.app.data.local.TypecraftFontVariant
import com.typewriter.notes.app.data.repository.NoteExporter
import com.typewriter.notes.app.data.repository.NotesRepository
import com.typewriter.notes.app.data.repository.SettingsRepository
import com.typewriter.notes.app.notifications.PinnedNoteNotificationManager
import com.typewriter.notes.app.ui.components.MechanicalParameterSlider
import com.typewriter.notes.app.ui.theme.TypecraftTheme
import com.typewriter.notes.app.ui.theme.TypecraftThemeMode
import com.typewriter.notes.app.update.UpdateChecker
import com.typewriter.notes.app.update.UpdateStatus
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val FONT_SCALE_OPTIONS = listOf(0.85f, 1.00f, 1.15f, 1.30f)

/**
 * Page 3 (Swipe Right from Archive / Top Studio Gear Icon): Clean iOS-inspired grouped
 * Settings across 8 calm sections without heavy borders or noisy outlines.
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
    updateStatus: UpdateStatus = UpdateStatus.Idle,
    onOpenAbout: () -> Unit = {},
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
    var isIgnoringBatteryOptimizations by remember {
        mutableStateOf(
            (context.getSystemService(PowerManager::class.java))
                ?.isIgnoringBatteryOptimizations(context.packageName) == true
        )
    }
    var studioFeedback by remember { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotifPermission = PinnedNoteNotificationManager.hasNotificationPermission(context)
                isIgnoringBatteryOptimizations =
                    (context.getSystemService(PowerManager::class.java))
                        ?.isIgnoringBatteryOptimizations(context.packageName) == true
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
                "Backup exported cleanly"
            }.getOrElse { err -> "Export failed: ${err.message ?: "IO error"}" }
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
                "Imported ${summary.notesImported} notes · ${summary.categoriesImported} shelves · ${summary.labelsImported} labels"
            }.getOrElse { err -> "Import failed: ${err.message ?: "Invalid JSON"}" }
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
                "Markdown note saved"
            }.getOrElse { err -> "Save failed: ${err.message ?: "IO error"}" }
            studioFeedback = msg
        }
    }

    val areControlsAtDefault = EditorControlParam.entries.all { editorControls.isDefault(it) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            BasicText(
                text = "STUDIO PREFERENCES",
                style = typography.controlLabel.copy(color = colors.inkSecondary)
            )
            BasicText(
                text = "Settings",
                style = typography.h1.copy(color = colors.inkPrimary)
            )
        }

        if (studioFeedback != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.controlSelectedSurface)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                BasicText(
                    text = studioFeedback!!,
                    style = typography.metadata.copy(color = colors.onSelectedControlSurface)
                )
            }
        }

        // 1. THEME & APPEARANCE
        IosSettingsSection(title = "THEME & APPEARANCE") {
            TypecraftThemeMode.entries.forEachIndexed { idx, mode ->
                if (idx > 0) IosInsetDivider()
                IosCheckOptionRow(
                    title = mode.displayName,
                    subtitle = mode.tagline,
                    selected = mode == themeMode,
                    onClick = { onSelectTheme(mode) }
                )
            }
            IosInsetDivider()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BasicText(
                    text = "Default Category for New Notes",
                    style = typography.h3.copy(color = colors.inkPrimary)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IosChoiceChip(
                        label = "None",
                        selected = studioPreferences.defaultCategoryId == null,
                        onClick = {
                            scope.launch { settingsRepository?.setDefaultCategoryId(null) }
                        }
                    )
                    categories.forEach { cat ->
                        IosChoiceChip(
                            label = cat.name,
                            selected = studioPreferences.defaultCategoryId == cat.id,
                            onClick = {
                                scope.launch { settingsRepository?.setDefaultCategoryId(cat.id) }
                            }
                        )
                    }
                }
            }
        }

        // 2. TYPOGRAPHY
        IosSettingsSection(title = "TYPOGRAPHY") {
            TypecraftFontVariant.entries.forEachIndexed { idx, variant ->
                if (idx > 0) IosInsetDivider()
                IosCheckOptionRow(
                    title = variant.displayName,
                    subtitle = variant.subtitle,
                    selected = variant == studioPreferences.fontVariant,
                    onClick = {
                        scope.launch { settingsRepository?.setFontVariant(variant) }
                    }
                )
            }
            IosInsetDivider()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicText(
                        text = "Editor Font Size",
                        style = typography.h3.copy(color = colors.inkPrimary)
                    )
                    BasicText(
                        text = String.format(Locale.US, "%.2fx", studioPreferences.fontScale),
                        style = typography.numericValue.copy(color = colors.capsuleAccent)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FONT_SCALE_OPTIONS.forEach { scale ->
                        val selected = kotlin.math.abs(studioPreferences.fontScale - scale) < 0.03f
                        IosChoiceChip(
                            label = String.format(Locale.US, "%.2fx", scale),
                            selected = selected,
                            onClick = {
                                scope.launch { settingsRepository?.setFontScale(scale) }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 3. MECHANICAL SOUND
        IosSettingsSection(title = "MECHANICAL SOUND") {
            IosToggleRow(
                title = "Typewriter Keystroke Sound",
                subtitle = "Acoustic key strike, spacebar, carriage tick, bell & paper feed",
                checked = studioPreferences.soundEnabled,
                onToggle = {
                    scope.launch {
                        settingsRepository?.setSoundEnabled(!studioPreferences.soundEnabled)
                    }
                }
            )
            if (studioPreferences.soundEnabled) {
                IosInsetDivider()
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    MechanicalParameterSlider(
                        param = EditorControlParam.LIGHT,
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
            }
        }

        // 4. HAPTIC FEEDBACK
        IosSettingsSection(title = "HAPTIC FEEDBACK") {
            IosToggleRow(
                title = "Haptic Mechanical Click",
                subtitle = "Subtle striker detent impulse on typing and slider adjustments",
                checked = studioPreferences.hapticsEnabled,
                onToggle = {
                    scope.launch {
                        settingsRepository?.setHapticsEnabled(!studioPreferences.hapticsEnabled)
                    }
                }
            )
        }

        // 5. ANIMATION & MOTION
        IosSettingsSection(title = "ANIMATION & MOTION") {
            PhysicsFeelPreset.entries.forEachIndexed { idx, preset ->
                if (idx > 0) IosInsetDivider()
                IosCheckOptionRow(
                    title = preset.displayName,
                    subtitle = preset.description,
                    selected = preset == studioPreferences.physicsPreset,
                    onClick = {
                        scope.launch { settingsRepository?.setPhysicsPreset(preset) }
                    }
                )
            }
            IosInsetDivider()
            IosActionRow(
                title = "Reset Studio Lighting & Carriage Sliders",
                subtitle = if (areControlsAtDefault) {
                    "All parameters calibrated to defaults"
                } else {
                    "Restore Light, Low, Spread, Fall, Reach, and Size"
                },
                enabled = !areControlsAtDefault,
                accentValue = if (areControlsAtDefault) "Default" else "Reset",
                onClick = {
                    scope.launch {
                        settingsRepository?.resetAllSpotlightControls()
                        studioFeedback = "Spotlight sliders restored to defaults"
                    }
                }
            )
        }

        // 6. ACCESSIBILITY
        IosSettingsSection(title = "ACCESSIBILITY") {
            IosToggleRow(
                title = "Reduced Motion",
                subtitle = "Minimizes recoil, arcs, and star inertia while preserving exact caret tracking",
                checked = studioPreferences.reducedMotion,
                onToggle = {
                    scope.launch {
                        settingsRepository?.setReducedMotion(!studioPreferences.reducedMotion)
                    }
                }
            )
        }

        // 7. NOTIFICATIONS
        IosSettingsSection(title = "NOTIFICATIONS") {
            IosNavigationRow(
                title = "System Notification Settings",
                subtitle = if (hasNotifPermission) {
                    "Allowed — Pinned tray active"
                } else {
                    "Permission required for persistent pinned notes"
                },
                statusText = if (hasNotifPermission) "Allowed" else "Off",
                statusColor = if (hasNotifPermission) colors.capsuleAccent else colors.dangerInk,
                onClick = {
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
            )
            IosInsetDivider()
            IosNavigationRow(
                title = "Unrestricted Battery Mode",
                subtitle = if (isIgnoringBatteryOptimizations) {
                    "Exempt from Battery Saver & Doze — pinned notes stay alive"
                } else {
                    "Allow unrestricted background use so Battery Saver never clears pinned notes"
                },
                statusText = if (isIgnoringBatteryOptimizations) "Unrestricted" else "Optimized",
                statusColor = if (isIgnoringBatteryOptimizations) colors.capsuleAccent else colors.inkSecondary,
                onClick = {
                    val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                    runCatching { context.startActivity(intent) }.onFailure {
                        val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                        runCatching { context.startActivity(fallback) }
                    }
                }
            )
        }

        // 8. BACKUP & DATA
        val currentItem = activeNoteItem
        val currentTitleLabel = currentItem?.note?.title?.ifBlank { "Untitled" } ?: "No active note"
        IosSettingsSection(title = "BACKUP & DATA") {
            IosNavigationRow(
                title = "Export Offline JSON Backup",
                subtitle = "Save all notes, categories, labels, and pin states locally",
                onClick = {
                    exportBackupLauncher.launch("typecraft-backup-${System.currentTimeMillis()}.json")
                }
            )
            IosInsetDivider()
            IosNavigationRow(
                title = "Import JSON Backup",
                subtitle = "Restore notes and shelves from a saved backup file",
                onClick = {
                    importBackupLauncher.launch(arrayOf("application/json", "text/*"))
                }
            )
            IosInsetDivider()
            IosNavigationRow(
                title = "Share Active Note (.txt)",
                subtitle = currentTitleLabel,
                enabled = currentItem != null,
                onClick = {
                    val item = currentItem ?: return@IosNavigationRow
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(
                            Intent.EXTRA_SUBJECT,
                            NoteExporter.suggestedFileName(item.note.title, "txt")
                        )
                        putExtra(Intent.EXTRA_TEXT, NoteExporter.toPlainText(item))
                    }
                    context.startActivity(Intent.createChooser(send, "Share as .txt"))
                }
            )
            IosInsetDivider()
            IosNavigationRow(
                title = "Share Active Note (.md)",
                subtitle = currentTitleLabel,
                enabled = currentItem != null,
                onClick = {
                    val item = currentItem ?: return@IosNavigationRow
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(
                            Intent.EXTRA_SUBJECT,
                            NoteExporter.suggestedFileName(item.note.title, "md")
                        )
                        putExtra(Intent.EXTRA_TEXT, NoteExporter.toMarkdown(item))
                    }
                    context.startActivity(Intent.createChooser(send, "Share as .md"))
                }
            )
            IosInsetDivider()
            IosNavigationRow(
                title = "Save Active Note File (.md)",
                subtitle = currentTitleLabel,
                enabled = currentItem != null,
                onClick = {
                    val item = currentItem ?: return@IosNavigationRow
                    exportMarkdownFileLauncher.launch(
                        NoteExporter.suggestedFileName(item.note.title, "md")
                    )
                }
            )
        }

        // 9. ABOUT
        val availableUpdate = (updateStatus as? UpdateStatus.Available)?.release
        IosSettingsSection(title = "ABOUT") {
            IosNavigationRow(
                title = "About",
                subtitle = "Typewriter Notes · ${UpdateChecker.DEVELOPER_NAME}",
                statusText = if (availableUpdate != null) {
                    "Update v${availableUpdate.normalizedVersion}"
                } else {
                    "v${BuildConfig.VERSION_NAME}"
                },
                statusColor = if (availableUpdate != null) colors.capsuleAccent else colors.inkSecondary,
                onClick = onOpenAbout
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        BasicText(
            text = "Swipe left to return to Archive",
            style = typography.metadata.copy(color = colors.inkMuted),
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
        )
    }
}

@Composable
internal fun IosSettingsSection(
    title: String,
    content: @Composable () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BasicText(
            text = title,
            style = typography.controlLabel.copy(color = colors.inkSecondary),
            modifier = Modifier.padding(horizontal = 6.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceElevated)
        ) {
            content()
        }
    }
}

@Composable
internal fun IosInsetDivider() {
    val colors = TypecraftTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp)
            .height(0.5.dp)
            .background(colors.hairlineBorder)
    )
}

@Composable
private fun IosCheckOptionRow(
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
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick
            )
            .semantics { contentDescription = "Select $title" }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f).padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            BasicText(
                text = title,
                style = typography.h3.copy(
                    color = colors.inkPrimary,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                )
            )
            BasicText(
                text = subtitle,
                style = typography.metadata.copy(color = colors.inkSecondary)
            )
        }
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = colors.capsuleAccent,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun IosToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val interaction = remember { MutableInteractionSource() }

    val trackColor by animateColorAsState(
        targetValue = if (checked) colors.capsuleAccent else colors.surfaceInset,
        animationSpec = tween(durationMillis = 200),
        label = "switchTrack"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 18.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium),
        label = "switchThumb"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Switch,
                onClick = onToggle
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f).padding(end = 12.dp),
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
                .width(44.dp)
                .height(26.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(trackColor)
                .padding(3.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(if (checked) colors.onDarkControlInk else colors.inkPrimary.copy(alpha = 0.85f))
            )
        }
    }
}

@Composable
internal fun IosNavigationRow(
    title: String,
    subtitle: String,
    enabled: Boolean = true,
    statusText: String? = null,
    statusColor: Color = TypecraftTheme.colors.inkSecondary,
    onClick: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val interaction = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f).padding(end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            BasicText(
                text = title,
                style = typography.h3.copy(
                    color = if (enabled) colors.inkPrimary else colors.inkMuted
                )
            )
            BasicText(
                text = subtitle,
                style = typography.metadata.copy(
                    color = if (enabled) colors.inkSecondary else colors.inkMuted.copy(alpha = 0.65f)
                )
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (statusText != null) {
                BasicText(
                    text = statusText,
                    style = typography.metadata.copy(color = statusColor)
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = if (enabled) colors.inkMuted else colors.inkMuted.copy(alpha = 0.4f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun IosActionRow(
    title: String,
    subtitle: String,
    enabled: Boolean,
    accentValue: String,
    onClick: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val interaction = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f).padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            BasicText(
                text = title,
                style = typography.h3.copy(color = if (enabled) colors.inkPrimary else colors.inkSecondary)
            )
            BasicText(
                text = subtitle,
                style = typography.metadata.copy(color = colors.inkMuted)
            )
        }
        BasicText(
            text = accentValue,
            style = typography.metadata.copy(
                color = if (enabled) colors.capsuleAccent else colors.inkMuted
            )
        )
    }
}

@Composable
private fun IosChoiceChip(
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
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) colors.controlSelectedSurface else colors.surfaceInset)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        BasicText(
            text = label,
            style = typography.controlLabel.copy(
                color = if (selected) colors.onSelectedControlSurface else colors.inkSecondary
            )
        )
    }
}
