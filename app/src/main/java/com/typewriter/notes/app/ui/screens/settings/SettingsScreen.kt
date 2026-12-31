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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.typewriter.notes.app.data.repository.BackupZipExporter
import com.typewriter.notes.app.data.repository.NoteExporter
import com.typewriter.notes.app.data.repository.NotesRepository
import com.typewriter.notes.app.data.repository.SettingsRepository
import com.typewriter.notes.app.notifications.PinnedNoteNotificationManager
import com.typewriter.notes.app.studio.garden.GardenMode
import com.typewriter.notes.app.studio.garden.TypeGardenEngine
import com.typewriter.notes.app.studio.garden.drawTypeGardenScene
import com.typewriter.notes.app.studio.paper.PaperStyle
import com.typewriter.notes.app.studio.paper.PaperStyleRegistry
import com.typewriter.notes.app.studio.print.PrintStudioConfig
import com.typewriter.notes.app.studio.print.VintagePdfRenderer
import com.typewriter.notes.app.studio.productivity.OccasionReminderManager
import com.typewriter.notes.app.studio.productivity.OccasionReminderStore
import com.typewriter.notes.app.studio.productivity.SignatureStorage
import com.typewriter.notes.app.studio.productivity.WritingStats
import com.typewriter.notes.app.studio.render.PaperSurfaceRenderer
import com.typewriter.notes.app.studio.render.rememberWarmedPaperTileRevision
import com.typewriter.notes.app.studio.typography.InkColorPreset
import com.typewriter.notes.app.studio.typography.VintageFontSpec
import com.typewriter.notes.app.studio.typography.VintageTypographyCatalog
import com.typewriter.notes.app.ui.components.MechanicalParameterSlider
import com.typewriter.notes.app.ui.screens.studio.LibraryStatsDialog
import com.typewriter.notes.app.ui.screens.studio.OccasionRemindersDialog
import com.typewriter.notes.app.ui.screens.studio.SignaturePadSheet
import com.typewriter.notes.app.ui.theme.TypecraftTheme
import com.typewriter.notes.app.ui.theme.TypecraftThemeMode
import com.typewriter.notes.app.ui.theme.paletteFor
import com.typewriter.notes.app.update.UpdateChecker
import com.typewriter.notes.app.update.UpdateStatus
import java.io.ByteArrayInputStream
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val FONT_SIZE_OPTIONS_SP = listOf(13f, 15f, 17f, 19f, 21f)
private val LETTER_SPACING_OPTIONS_SP = listOf(-0.2f, 0.0f, 0.4f, 0.9f)
private val LINE_HEIGHT_OPTIONS_MULT = listOf(0.90f, 1.00f, 1.15f, 1.30f)

/**
 * Page 3 (Swipe Right from Archive / Top Studio Gear Icon): Clean iOS-inspired grouped
 * Settings across calm sections without heavy borders or noisy outlines.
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
    onHorizontalChildScrollChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val allNotes by (
        notesRepository?.allNotes?.collectAsStateWithLifecycle(initialValue = emptyList())
            ?: remember { mutableStateOf(emptyList()) }
        )
    val categories by (
        notesRepository?.categories?.collectAsStateWithLifecycle(initialValue = emptyList())
            ?: remember { mutableStateOf(emptyList()) }
        )
    val reminderStore = remember(context) { OccasionReminderStore(context.applicationContext) }
    val occasionReminders by reminderStore.remindersFlow.collectAsStateWithLifecycle(initialValue = emptyList())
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
    var showOccasionReminders by remember { mutableStateOf(false) }
    var showSignaturePad by remember { mutableStateOf(false) }
    var showLibraryStats by remember { mutableStateOf(false) }
    var signatureRevision by remember { mutableIntStateOf(0) }
    var hasSignature by remember(signatureRevision) {
        mutableStateOf(SignatureStorage.hasSavedSignature(context))
    }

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

    val exportZipBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri: Uri? ->
        if (uri == null || notesRepository == null) return@rememberLauncherForActivityResult
        scope.launch {
            val resultMessage = runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        notesRepository.exportFullBackupZip(stream)
                    } ?: error("Unable to open output stream")
                }
                "ZIP archive exported cleanly"
            }.getOrElse { err -> "ZIP export failed: ${err.message ?: "IO error"}" }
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
                    val bytes = context.contentResolver.openInputStream(uri)?.use {
                        it.readBytes()
                    } ?: error("Unable to read backup file")
                    val isZip = bytes.size >= 4 &&
                        bytes[0] == 0x50.toByte() &&
                        bytes[1] == 0x4B.toByte() &&
                        bytes[2] == 0x03.toByte() &&
                        bytes[3] == 0x04.toByte()
                    if (isZip) {
                        BackupZipExporter.extractBackupJsonFromZip(ByteArrayInputStream(bytes))
                            ?: error("ZIP archive missing backup.json")
                    } else {
                        bytes.toString(Charsets.UTF_8)
                    }
                }
                val summary = notesRepository.importFullBackupJson(raw)
                val skippedPart = if (summary.notesSkipped > 0) " (${summary.notesSkipped} duplicates skipped)" else ""
                "Imported ${summary.notesImported} notes$skippedPart · ${summary.categoriesImported} shelves · ${summary.labelsImported} labels"
            }.getOrElse { err -> "Import failed: ${err.message ?: "Invalid backup"}" }
            studioFeedback = resultMessage
        }
    }

    val exportTxtFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        val item = activeNoteItem ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val msg = runCatching {
                val txt = NoteExporter.toPlainText(item)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(txt.toByteArray(Charsets.UTF_8))
                    } ?: error("Unable to open output stream")
                }
                "Plain text note saved"
            }.getOrElse { err -> "Save failed: ${err.message ?: "IO error"}" }
            studioFeedback = msg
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

    val exportPdfFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        val item = activeNoteItem ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val staticPalette = paletteFor(themeMode)
            val msg = runCatching {
                withContext(Dispatchers.IO) {
                    val pdfConfig = PrintStudioConfig(
                        paperStyleId = studioPreferences.paperStyleId,
                        fontPresetId = studioPreferences.fontPresetId,
                        inkColorId = studioPreferences.inkColorId,
                        title = item.note.title,
                        subtitle = item.note.subtitle,
                        bodyText = item.note.contentPlain,
                        timestampMillis = item.note.updatedAt
                    )
                    val pdf = VintagePdfRenderer.renderToPdfDocument(
                        context = context,
                        config = pdfConfig,
                        palette = staticPalette
                    )
                    try {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            pdf.writeTo(stream)
                        } ?: error("Unable to open output stream")
                    } finally {
                        pdf.close()
                    }
                }
                "PDF note exported"
            }.getOrElse { err -> "PDF export failed: ${err.message ?: "IO error"}" }
            studioFeedback = msg
        }
    }

    val areControlsAtDefault = EditorControlParam.entries.all { editorControls.isDefault(it) }
    val paperSwatchScroll = rememberScrollState()
    val fontSwatchScroll = rememberScrollState()
    val inkSwatchScroll = rememberScrollState()
    val gardenSwatchScroll = rememberScrollState()

    LaunchedEffect(
        paperSwatchScroll.isScrollInProgress,
        fontSwatchScroll.isScrollInProgress,
        inkSwatchScroll.isScrollInProgress,
        gardenSwatchScroll.isScrollInProgress
    ) {
        onHorizontalChildScrollChange(
            paperSwatchScroll.isScrollInProgress ||
                fontSwatchScroll.isScrollInProgress ||
                inkSwatchScroll.isScrollInProgress ||
                gardenSwatchScroll.isScrollInProgress
        )
    }

    val activePaperStyle = remember(studioPreferences.paperStyleId, colors) {
        PaperStyleRegistry.resolveById(studioPreferences.paperStyleId, colors)
    }
    val activePaperTileRev = rememberWarmedPaperTileRevision(activePaperStyle)
    val defaultInkPreset = remember(colors) { VintageTypographyCatalog.defaultInkForPalette(colors) }
    val activeInkPreset = remember(studioPreferences.inkColorId, colors) {
        VintageTypographyCatalog.resolveInkPreset(studioPreferences.inkColorId, colors)
    }
    val activeFontSpec = remember(studioPreferences.fontPresetId) {
        VintageTypographyCatalog.fontSpecById(studioPreferences.fontPresetId)
    }
    val activeGardenMode = remember(studioPreferences.gardenModeId) {
        GardenMode.fromId(studioPreferences.gardenModeId)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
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
            IosToggleRow(
                title = "Minimal Mode",
                subtitle = "Curved paper, sliding LED typing motor & compact tool pill",
                checked = studioPreferences.minimalMode,
                reducedMotion = studioPreferences.reducedMotion,
                onToggle = {
                    scope.launch {
                        settingsRepository?.setMinimalMode(!studioPreferences.minimalMode)
                    }
                }
            )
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

        // 2. PAPER SURFACE
        IosSettingsSection(title = "PAPER SURFACE") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicText(
                        text = activePaperStyle.displayName,
                        style = typography.h3.copy(color = colors.inkPrimary)
                    )
                    BasicText(
                        text = if (activePaperStyle.id == PaperStyleRegistry.DEFAULT_STYLE_ID) "DEFAULT" else "CUSTOM",
                        style = typography.controlLabel.copy(color = colors.capsuleAccent)
                    )
                }
                BasicText(
                    text = activePaperStyle.description,
                    style = typography.metadata.copy(color = colors.inkSecondary)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(paperSwatchScroll),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PaperStyleRegistry.curatedStyles.forEach { style ->
                        PaperStyleSwatchCard(
                            style = style,
                            selected = activePaperStyle.id == style.id,
                            isDarkContext = colors.isDark,
                            onClick = {
                                scope.launch { settingsRepository?.setPaperStyleId(style.id) }
                            }
                        )
                    }
                }
            }
        }

        // 3. TYPOGRAPHY & INK
        IosSettingsSection(title = "TYPOGRAPHY & INK") {
            // Compact live preview card on active paper & ink
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(0.75.dp, colors.hairlineBorder, RoundedCornerShape(10.dp))
            ) {
                Canvas(
                    modifier = Modifier
                        .matchParentSize()
                ) {
                    @Suppress("UNUSED_VARIABLE")
                    val rev = activePaperTileRev
                    PaperSurfaceRenderer.drawPaperBackdrop(
                        drawScope = this,
                        style = activePaperStyle,
                        isDarkContext = colors.isDark,
                        showRuledLines = activePaperStyle.ruledLinesEnabled,
                        showGrain = true
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    BasicText(
                        text = "Dispatch Preview",
                        style = typography.h3.copy(color = activeInkPreset.primaryInk),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    BasicText(
                        text = "Quick brown keys strike warm ivory fiber in quiet cadence.",
                        style = typography.body.copy(color = activeInkPreset.primaryInk),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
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
                        text = "Font Style",
                        style = typography.h3.copy(color = colors.inkPrimary)
                    )
                    BasicText(
                        text = activeFontSpec.displayName,
                        style = typography.metadata.copy(color = colors.capsuleAccent)
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(fontSwatchScroll),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VintageTypographyCatalog.allFontSpecs.forEach { spec ->
                        FontPresetSwatchCard(
                            spec = spec,
                            selected = spec.id == activeFontSpec.id,
                            onClick = {
                                scope.launch { settingsRepository?.setFontPresetId(spec.id) }
                            }
                        )
                    }
                }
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
                        text = "Ink Color",
                        style = typography.h3.copy(color = colors.inkPrimary)
                    )
                    BasicText(
                        text = activeInkPreset.displayName,
                        style = typography.metadata.copy(color = colors.capsuleAccent)
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(inkSwatchScroll),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InkPresetSwatchChip(
                        preset = defaultInkPreset,
                        labelOverride = "Default",
                        selected = studioPreferences.inkColorId == VintageTypographyCatalog.DEFAULT_INK_ID,
                        onClick = {
                            scope.launch {
                                settingsRepository?.setInkColorId(VintageTypographyCatalog.DEFAULT_INK_ID)
                            }
                        }
                    )
                    VintageTypographyCatalog.inkPresets.forEach { preset ->
                        InkPresetSwatchChip(
                            preset = preset,
                            selected = studioPreferences.inkColorId == preset.id,
                            onClick = {
                                scope.launch { settingsRepository?.setInkColorId(preset.id) }
                            }
                        )
                    }
                }
            }

            IosInsetDivider()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicText(
                        text = "Font Size",
                        style = typography.h3.copy(color = colors.inkPrimary)
                    )
                    BasicText(
                        text = String.format(Locale.US, "%.0f sp", studioPreferences.fontSizeSp),
                        style = typography.numericValue.copy(color = colors.capsuleAccent)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FONT_SIZE_OPTIONS_SP.forEach { sizeSp ->
                        val selected = abs(studioPreferences.fontSizeSp - sizeSp) < 0.5f
                        IosChoiceChip(
                            label = "${sizeSp.toInt()}sp",
                            selected = selected,
                            onClick = {
                                scope.launch { settingsRepository?.setFontSizeSp(sizeSp) }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicText(
                        text = "Letter Spacing",
                        style = typography.h3.copy(color = colors.inkPrimary)
                    )
                    BasicText(
                        text = String.format(Locale.US, "%+.1f sp", studioPreferences.letterSpacingSp),
                        style = typography.numericValue.copy(color = colors.capsuleAccent)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LETTER_SPACING_OPTIONS_SP.forEach { spacing ->
                        val selected = abs(studioPreferences.letterSpacingSp - spacing) < 0.08f
                        val label = when {
                            spacing < 0f -> "Tight"
                            spacing < 0.1f -> "Normal"
                            spacing < 0.6f -> "Wide"
                            else -> "Airy"
                        }
                        IosChoiceChip(
                            label = label,
                            selected = selected,
                            onClick = {
                                scope.launch { settingsRepository?.setLetterSpacingSp(spacing) }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicText(
                        text = "Line Spacing",
                        style = typography.h3.copy(color = colors.inkPrimary)
                    )
                    BasicText(
                        text = String.format(Locale.US, "%.2fx", studioPreferences.lineHeightMultiplier),
                        style = typography.numericValue.copy(color = colors.capsuleAccent)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LINE_HEIGHT_OPTIONS_MULT.forEach { mult ->
                        val selected = abs(studioPreferences.lineHeightMultiplier - mult) < 0.04f
                        IosChoiceChip(
                            label = String.format(Locale.US, "%.2fx", mult),
                            selected = selected,
                            onClick = {
                                scope.launch { settingsRepository?.setLineHeightMultiplier(mult) }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // TYPE GARDEN MODE
        IosSettingsSection(title = "TYPE GARDEN & WRITING MODES") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicText(
                        text = activeGardenMode.displayName,
                        style = typography.h3.copy(color = colors.inkPrimary)
                    )
                    BasicText(
                        text = if (activeGardenMode == GardenMode.OFF) "OFF" else "ACTIVE",
                        style = typography.controlLabel.copy(color = colors.capsuleAccent)
                    )
                }
                BasicText(
                    text = activeGardenMode.description,
                    style = typography.metadata.copy(color = colors.inkSecondary)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(gardenSwatchScroll),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GardenMode.entries.forEach { mode ->
                        GardenModeSwatchCard(
                            mode = mode,
                            selected = activeGardenMode == mode,
                            onClick = {
                                scope.launch { settingsRepository?.setGardenModeId(mode.id) }
                            }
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
                reducedMotion = studioPreferences.reducedMotion,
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
                            scope.launch { settingsRepository?.setSoundVolume(0.88f) }
                        },
                        labelOverride = "SOUND VOLUME",
                        defaultValueOverride = 0.88f,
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
                reducedMotion = studioPreferences.reducedMotion,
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
            IosToggleRow(
                title = "Typing Animation",
                subtitle = "Smooth per-character reveal & liquid cursor motion while typing",
                checked = studioPreferences.typingAnimationEnabled,
                reducedMotion = studioPreferences.reducedMotion,
                onToggle = {
                    scope.launch {
                        settingsRepository?.setTypingAnimationEnabled(!studioPreferences.typingAnimationEnabled)
                    }
                }
            )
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
                reducedMotion = studioPreferences.reducedMotion,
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

        // 7b. PRODUCTIVITY STUDIO & REMINDERS
        val enabledReminderCount = occasionReminders.count { it.enabled }
        IosSettingsSection(title = "PRODUCTIVITY & REMINDERS") {
            IosNavigationRow(
                title = "Birthday & Occasion Reminders",
                subtitle = "Yearly offline reminders via local WorkManager alerts",
                statusText = if (enabledReminderCount == 0) "None" else "$enabledReminderCount active",
                statusColor = if (enabledReminderCount > 0) colors.capsuleAccent else colors.inkSecondary,
                onClick = { showOccasionReminders = true }
            )
            IosInsetDivider()
            IosNavigationRow(
                title = "Handwritten Signature Stamp",
                subtitle = "Draw signature locally for Story Cards, PDFs, and Envelopes",
                statusText = if (hasSignature) "Saved" else "Not set",
                statusColor = if (hasSignature) colors.capsuleAccent else colors.inkSecondary,
                onClick = { showSignaturePad = true }
            )
            IosInsetDivider()
            IosNavigationRow(
                title = "Library Writing Statistics",
                subtitle = "Aggregate words, reading time, favourites, and active sheets",
                onClick = { showLibraryStats = true }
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
                title = "Export Full ZIP Archive (.zip)",
                subtitle = "Bundle JSON backup + individual Markdown (.md) notes",
                onClick = {
                    exportZipBackupLauncher.launch("typecraft-archive-${System.currentTimeMillis()}.zip")
                }
            )
            IosInsetDivider()
            IosNavigationRow(
                title = "Import JSON or ZIP Backup",
                subtitle = "Duplicate-safe merge restore from .json or .zip backup",
                onClick = {
                    importBackupLauncher.launch(arrayOf("application/json", "application/zip", "text/*", "*/*"))
                }
            )
            IosInsetDivider()
            IosNavigationRow(
                title = "Save Active Note (.txt)",
                subtitle = currentTitleLabel,
                enabled = currentItem != null,
                onClick = {
                    val item = currentItem ?: return@IosNavigationRow
                    exportTxtFileLauncher.launch(
                        NoteExporter.suggestedFileName(item.note.title, "txt")
                    )
                }
            )
            IosInsetDivider()
            IosNavigationRow(
                title = "Save Active Note (.md)",
                subtitle = currentTitleLabel,
                enabled = currentItem != null,
                onClick = {
                    val item = currentItem ?: return@IosNavigationRow
                    exportMarkdownFileLauncher.launch(
                        NoteExporter.suggestedFileName(item.note.title, "md")
                    )
                }
            )
            IosInsetDivider()
            IosNavigationRow(
                title = "Export Active Note (.pdf)",
                subtitle = currentTitleLabel,
                enabled = currentItem != null,
                onClick = {
                    val item = currentItem ?: return@IosNavigationRow
                    exportPdfFileLauncher.launch(
                        NoteExporter.suggestedFileName(item.note.title, "pdf")
                    )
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

    if (showOccasionReminders) {
        OccasionRemindersDialog(
            reminders = occasionReminders,
            onAddReminder = { newReminder ->
                scope.launch {
                    reminderStore.upsertReminder(newReminder)
                    OccasionReminderManager.syncScheduleFromStore(context)
                }
            },
            onToggleEnabled = { id ->
                scope.launch {
                    reminderStore.toggleEnabled(id)
                    OccasionReminderManager.syncScheduleFromStore(context)
                }
            },
            onDeleteReminder = { id ->
                scope.launch {
                    reminderStore.deleteReminder(id)
                    OccasionReminderManager.syncScheduleFromStore(context)
                }
            },
            onDismiss = { showOccasionReminders = false }
        )
    }

    if (showSignaturePad) {
        SignaturePadSheet(
            onSignatureSaved = { saved ->
                signatureRevision++
                hasSignature = saved
                studioFeedback = if (saved) "Signature stamp saved" else "Signature cleared"
            },
            onDismiss = { showSignaturePad = false }
        )
    }

    if (showLibraryStats) {
        val summary = remember(allNotes) { WritingStats.summarizeLibrary(allNotes) }
        LibraryStatsDialog(
            summary = summary,
            onDismiss = { showLibraryStats = false }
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
    reducedMotion: Boolean = false,
    onToggle: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val interaction = remember { MutableInteractionSource() }

    val trackColor by animateColorAsState(
        targetValue = if (checked) colors.capsuleAccent else colors.surfaceInset,
        animationSpec = tween(durationMillis = if (reducedMotion) 40 else 200),
        label = "switchTrack"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 18.dp else 0.dp,
        animationSpec = if (reducedMotion) {
            tween(durationMillis = 40)
        } else {
            spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium)
        },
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

@Composable
private fun PaperStyleSwatchCard(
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
            .width(78.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.controlSelectedSurface else colors.surfaceInset)
            .then(
                if (selected) {
                    Modifier.border(1.5.dp, colors.capsuleAccent, RoundedCornerShape(10.dp))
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
            .semantics { contentDescription = "Select paper style ${style.displayName}" }
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(6.dp))
                .border(0.5.dp, colors.hairlineBorder, RoundedCornerShape(6.dp))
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

@Composable
private fun FontPresetSwatchCard(
    spec: VintageFontSpec,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val interaction = remember { MutableInteractionSource() }

    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.controlSelectedSurface else colors.surfaceInset)
            .then(
                if (selected) {
                    Modifier.border(1.2.dp, colors.capsuleAccent, RoundedCornerShape(10.dp))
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
            .semantics { contentDescription = "Select font ${spec.displayName}" }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        BasicText(
            text = "Aa",
            style = typography.h2.copy(
                fontFamily = spec.bodyFamily,
                fontWeight = spec.bodyWeight,
                color = if (selected) colors.onSelectedControlSurface else colors.inkPrimary
            )
        )
        BasicText(
            text = spec.displayName,
            style = typography.controlLabel.copy(
                color = if (selected) colors.onSelectedControlSurface else colors.inkSecondary
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun InkPresetSwatchChip(
    preset: InkColorPreset,
    selected: Boolean,
    labelOverride: String? = null,
    onClick: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val interaction = remember { MutableInteractionSource() }
    val label = labelOverride ?: preset.displayName

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) colors.controlSelectedSurface else colors.surfaceInset)
            .then(
                if (selected) {
                    Modifier.border(1.2.dp, colors.capsuleAccent, RoundedCornerShape(999.dp))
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
            .semantics { contentDescription = "Select ink color $label" }
            .padding(horizontal = 11.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(preset.primaryInk)
                .border(0.75.dp, colors.hairlineBorder, CircleShape)
        )
        BasicText(
            text = label,
            style = typography.controlLabel.copy(
                color = if (selected) colors.onSelectedControlSurface else colors.inkSecondary
            )
        )
    }
}

@Composable
private fun GardenModeSwatchCard(
    mode: GardenMode,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val interaction = remember { MutableInteractionSource() }
    val previewScene = remember(mode) {
        TypeGardenEngine.generateScene(text = "Bloom", mode = mode)
    }

    Column(
        modifier = Modifier
            .width(86.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.controlSelectedSurface else colors.surfaceInset)
            .then(
                if (selected) {
                    Modifier.border(1.5.dp, colors.capsuleAccent, RoundedCornerShape(10.dp))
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
            .semantics { contentDescription = "Select garden mode ${mode.displayName}" }
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(
                    when (mode) {
                        GardenMode.MIDNIGHT_GARDEN -> Color(0xFF17181B)
                        GardenMode.OFF -> colors.paperSheetPrimary
                        else -> Color(0xFFF6F0E1)
                    }
                )
                .border(0.5.dp, colors.hairlineBorder, RoundedCornerShape(6.dp))
        ) {
            if (mode == GardenMode.OFF) {
                val ink = colors.paperInkSecondary.copy(alpha = 0.25f)
                drawLine(ink, androidx.compose.ui.geometry.Offset(8f, size.height * 0.38f), androidx.compose.ui.geometry.Offset(size.width - 8f, size.height * 0.38f), strokeWidth = 1.5f)
                drawLine(ink, androidx.compose.ui.geometry.Offset(8f, size.height * 0.65f), androidx.compose.ui.geometry.Offset(size.width * 0.68f, size.height * 0.65f), strokeWidth = 1.5f)
            } else {
                drawTypeGardenScene(
                    scene = previewScene,
                    alphaScale = 0.96f,
                    showVineBridges = true
                )
            }
        }
        BasicText(
            text = mode.displayName,
            style = typography.controlLabel.copy(
                color = if (selected) colors.onSelectedControlSurface else colors.inkSecondary
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
