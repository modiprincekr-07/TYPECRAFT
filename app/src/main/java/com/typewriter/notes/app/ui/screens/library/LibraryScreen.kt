package com.typewriter.notes.app.ui.screens.library

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.typewriter.notes.app.data.local.NoteWithRelations
import com.typewriter.notes.app.data.local.StudioPreferences
import com.typewriter.notes.app.data.repository.LibraryQueryEngine
import com.typewriter.notes.app.data.repository.LibraryQueryState
import com.typewriter.notes.app.data.repository.LibraryQuickFilter
import com.typewriter.notes.app.data.repository.LibrarySortOrder
import com.typewriter.notes.app.data.repository.NoteExporter
import com.typewriter.notes.app.data.repository.NotesRepository
import com.typewriter.notes.app.studio.envelope.EnvelopeConfig
import com.typewriter.notes.app.studio.garden.GardenMode
import com.typewriter.notes.app.studio.print.PrintStudioConfig
import com.typewriter.notes.app.studio.productivity.NoteTemplate
import com.typewriter.notes.app.studio.productivity.WritingStats
import com.typewriter.notes.app.studio.story.StoryCardConfig
import com.typewriter.notes.app.ui.screens.studio.EnvelopeStudioSheet
import com.typewriter.notes.app.ui.screens.studio.LibraryStatsDialog
import com.typewriter.notes.app.ui.screens.studio.PrintStudioSheet
import com.typewriter.notes.app.ui.screens.studio.StoryCardSheet
import com.typewriter.notes.app.ui.screens.studio.TemplatePickerDialog
import com.typewriter.notes.app.ui.screens.studio.TypeGardenSheet
import com.typewriter.notes.app.ui.theme.TypecraftTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Page 2 (Swipe Right from Editor): Borderless Vintage Mechanical Notes Library with
 * Room-backed search, quick filters, Category & multi-Label management, sorting, and Grid/List view.
 */
@Composable
fun LibraryScreen(
    notesRepository: NotesRepository? = null,
    activeNoteId: Long? = null,
    studioPreferences: StudioPreferences = StudioPreferences(),
    onOpenNote: (Long) -> Unit = {},
    onCreateNewNote: () -> Unit = {},
    onCreateFromTemplate: ((NoteTemplate) -> Unit)? = null,
    onHorizontalChildScrollChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val allNotes by (notesRepository?.allNotes?.collectAsStateWithLifecycle(initialValue = emptyList())
        ?: remember { mutableStateOf(emptyList()) })
    val categories by (notesRepository?.categories?.collectAsStateWithLifecycle(initialValue = emptyList())
        ?: remember { mutableStateOf(emptyList()) })
    val labels by (notesRepository?.labels?.collectAsStateWithLifecycle(initialValue = emptyList())
        ?: remember { mutableStateOf(emptyList()) })

    var queryState by remember { mutableStateOf(LibraryQueryState()) }
    var actionTargetNoteId by remember { mutableStateOf<Long?>(null) }
    var deleteConfirmTarget by remember { mutableStateOf<NoteWithRelations?>(null) }
    var showCategoryManager by remember { mutableStateOf(false) }
    var showLabelManager by remember { mutableStateOf(false) }
    var storyCardConfig by remember { mutableStateOf<StoryCardConfig?>(null) }
    var printStudioConfig by remember { mutableStateOf<PrintStudioConfig?>(null) }
    var envelopeConfig by remember { mutableStateOf<EnvelopeConfig?>(null) }
    var gardenTargetNote by remember { mutableStateOf<NoteWithRelations?>(null) }
    var showTemplatePicker by remember { mutableStateOf(false) }
    var showLibraryStats by remember { mutableStateOf(false) }
    var pendingTxtExportItem by remember { mutableStateOf<NoteWithRelations?>(null) }
    var pendingMdExportItem by remember { mutableStateOf<NoteWithRelations?>(null) }
    var libraryFeedback by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(libraryFeedback) {
        if (libraryFeedback != null) {
            delay(2500L)
            libraryFeedback = null
        }
    }

    val exportTxtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        val target = pendingTxtExportItem
        pendingTxtExportItem = null
        if (uri == null || target == null) return@rememberLauncherForActivityResult
        scope.launch {
            libraryFeedback = runCatching {
                val txt = NoteExporter.toPlainText(target)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(txt.toByteArray(Charsets.UTF_8))
                    } ?: error("Unable to open output stream")
                }
                "Saved .txt note"
            }.getOrElse { err -> "Export failed: ${err.message ?: "IO error"}" }
        }
    }

    val exportMdLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri: Uri? ->
        val target = pendingMdExportItem
        pendingMdExportItem = null
        if (uri == null || target == null) return@rememberLauncherForActivityResult
        scope.launch {
            libraryFeedback = runCatching {
                val md = NoteExporter.toMarkdown(target)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(md.toByteArray(Charsets.UTF_8))
                    } ?: error("Unable to open output stream")
                }
                "Saved .md note"
            }.getOrElse { err -> "Export failed: ${err.message ?: "IO error"}" }
        }
    }

    val quickFilterScroll = rememberScrollState()
    val categoryScroll = rememberScrollState()
    val labelScroll = rememberScrollState()

    LaunchedEffect(
        quickFilterScroll.isScrollInProgress,
        categoryScroll.isScrollInProgress,
        labelScroll.isScrollInProgress
    ) {
        onHorizontalChildScrollChange(
            quickFilterScroll.isScrollInProgress ||
                categoryScroll.isScrollInProgress ||
                labelScroll.isScrollInProgress
        )
    }

    val displayedNotes = remember(allNotes, queryState) {
        LibraryQueryEngine.filterAndSort(allNotes, queryState)
    }
    val actionTargetItem = remember(allNotes, actionTargetNoteId) {
        allNotes.firstOrNull { it.note.id == actionTargetNoteId }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                BasicText(
                    text = "LIBRARY // ${displayedNotes.size} SHEETS",
                    style = typography.metadata.copy(color = colors.inkSecondary)
                )
                BasicText(
                    text = "Notes Archive",
                    style = typography.h1.copy(color = colors.inkPrimary)
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(colors.controlSurface)
                        .clickable(role = Role.Button) {
                            showLibraryStats = true
                        }
                        .semantics { contentDescription = "View archive writing stats" },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BarChart,
                        contentDescription = null,
                        tint = colors.onControlSurface,
                        modifier = Modifier.size(16.dp)
                    )
                }

                if (onCreateFromTemplate != null || notesRepository != null) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(colors.controlSurface)
                            .clickable(role = Role.Button) {
                                showTemplatePicker = true
                            }
                            .semantics { contentDescription = "New note from template" },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Description,
                            contentDescription = null,
                            tint = colors.onControlSurface,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(colors.controlSurface)
                        .clickable(role = Role.Switch) {
                            queryState = queryState.copy(isGridLayout = !queryState.isGridLayout)
                        }
                        .semantics {
                            contentDescription = if (queryState.isGridLayout) {
                                "Switch to list layout"
                            } else {
                                "Switch to grid layout"
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (queryState.isGridLayout) {
                            Icons.AutoMirrored.Rounded.ViewList
                        } else {
                            Icons.Rounded.GridView
                        },
                        contentDescription = null,
                        tint = colors.onControlSurface,
                        modifier = Modifier.size(16.dp)
                    )
                }

                // Prominent "+ NEW NOTE" button with guaranteed light-on-dark contrast
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(colors.controlSelectedSurface)
                        .clickable(role = Role.Button, onClick = onCreateNewNote)
                        .semantics { contentDescription = "Create new note" }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = colors.onSelectedControlSurface,
                        modifier = Modifier.size(15.dp)
                    )
                    BasicText(
                        text = "NEW NOTE",
                        style = typography.controlLabel.copy(color = colors.onSelectedControlSurface)
                    )
                }
            }
        }

        if (libraryFeedback != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.controlSelectedSurface)
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                BasicText(
                    text = libraryFeedback!!,
                    style = typography.metadata.copy(color = colors.onSelectedControlSurface)
                )
            }
        }

        // Recessed Search Tray (no harsh outline)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceInset)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = colors.inkSecondary,
                modifier = Modifier.size(16.dp)
            )
            BasicTextField(
                value = queryState.searchQuery,
                onValueChange = { next -> queryState = queryState.copy(searchQuery = next) },
                textStyle = typography.body.copy(color = colors.inkPrimary),
                cursorBrush = SolidColor(colors.caretColor),
                singleLine = true,
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    if (queryState.searchQuery.isEmpty()) {
                        BasicText(
                            text = "Search title, subtitle, or ink...",
                            style = typography.body.copy(color = colors.inkMuted)
                        )
                    }
                    inner()
                }
            )
            if (queryState.searchQuery.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button) {
                            queryState = queryState.copy(searchQuery = "")
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = colors.inkSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Quick Filter Chips + Sort Order button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(quickFilterScroll),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LibraryQuickFilter.entries.forEach { filter ->
                    VintageSelectChip(
                        label = filter.label,
                        selected = queryState.quickFilter == filter,
                        onClick = { queryState = queryState.copy(quickFilter = filter) }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.controlSurface)
                    .clickable(role = Role.Button) {
                        val entries = LibrarySortOrder.entries
                        val nextSort = entries[(queryState.sortOrder.ordinal + 1) % entries.size]
                        queryState = queryState.copy(sortOrder = nextSort)
                    }
                    .padding(horizontal = 9.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Sort,
                    contentDescription = "Cycle sort order",
                    tint = colors.capsuleAccent,
                    modifier = Modifier.size(13.dp)
                )
                BasicText(
                    text = queryState.sortOrder.label,
                    style = typography.controlLabel.copy(color = colors.onControlSurface)
                )
            }
        }

        // Category Filter + Management Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(categoryScroll),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VintageSelectChip(
                label = "ALL CATEGORIES",
                selected = queryState.selectedCategoryId == null,
                onClick = { queryState = queryState.copy(selectedCategoryId = null) }
            )
            categories.forEach { category ->
                VintageSelectChip(
                    label = category.name,
                    selected = queryState.selectedCategoryId == category.id,
                    dotColor = parseHexColorOrFallback(category.subtleColorHex, colors.capsuleAccent),
                    onClick = {
                        val nextId = if (queryState.selectedCategoryId == category.id) null else category.id
                        queryState = queryState.copy(selectedCategoryId = nextId)
                    }
                )
            }
            VintageSelectChip(
                label = "⚙ CATEGORIES",
                selected = false,
                onClick = { showCategoryManager = true }
            )
        }

        // Multi-Label Filter + Management Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(labelScroll),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            labels.forEach { label ->
                val selected = label.id in queryState.selectedLabelIds
                VintageSelectChip(
                    label = "#${label.name}",
                    selected = selected,
                    onClick = {
                        val nextSet = if (selected) {
                            queryState.selectedLabelIds - label.id
                        } else {
                            queryState.selectedLabelIds + label.id
                        }
                        queryState = queryState.copy(selectedLabelIds = nextSet)
                    }
                )
            }
            VintageSelectChip(
                label = "⚙ LABELS",
                selected = false,
                onClick = { showLabelManager = true }
            )
            if (queryState.quickFilter != LibraryQuickFilter.ALL ||
                queryState.selectedCategoryId != null ||
                queryState.selectedLabelIds.isNotEmpty()
            ) {
                VintageSelectChip(
                    label = "CLEAR FILTERS",
                    selected = true,
                    onClick = {
                        queryState = queryState.copy(
                            quickFilter = LibraryQuickFilter.ALL,
                            selectedCategoryId = null,
                            selectedLabelIds = emptySet()
                        )
                    }
                )
            }
        }

        if (displayedNotes.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surfaceElevated.copy(alpha = 0.72f))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BasicText(
                        text = "NO MATCHING SHEETS",
                        style = typography.controlLabel.copy(color = colors.capsuleAccent)
                    )
                    BasicText(
                        text = "Adjust filters or press + NEW NOTE to feed a fresh page.",
                        style = typography.subtitle.copy(color = colors.inkSecondary)
                    )
                }
            }
        } else if (queryState.isGridLayout) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(displayedNotes, key = { it.note.id }) { item ->
                    VintageNoteCard(
                        item = item,
                        isActiveInEditor = item.note.id == activeNoteId,
                        compactGrid = true,
                        onTap = {
                            if (item.note.isTrashed) {
                                actionTargetNoteId = item.note.id
                            } else {
                                onOpenNote(item.note.id)
                            }
                        },
                        onToggleFavourite = {
                            if (notesRepository != null && !item.note.isTrashed) {
                                scope.launch { notesRepository.toggleFavourite(item.note.id) }
                            }
                        },
                        onMoreClick = { actionTargetNoteId = item.note.id }
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(displayedNotes, key = { it.note.id }) { item ->
                    VintageNoteCard(
                        item = item,
                        isActiveInEditor = item.note.id == activeNoteId,
                        compactGrid = false,
                        onTap = {
                            if (item.note.isTrashed) {
                                actionTargetNoteId = item.note.id
                            } else {
                                onOpenNote(item.note.id)
                            }
                        },
                        onToggleFavourite = {
                            if (notesRepository != null && !item.note.isTrashed) {
                                scope.launch { notesRepository.toggleFavourite(item.note.id) }
                            }
                        },
                        onMoreClick = { actionTargetNoteId = item.note.id }
                    )
                }
            }
        }
    }

    if (actionTargetItem != null && notesRepository != null) {
        VintageNoteActionsDialog(
            item = actionTargetItem,
            categories = categories,
            labels = labels,
            onDismiss = { actionTargetNoteId = null },
            onOpenInEditor = { onOpenNote(actionTargetItem.note.id) },
            onTogglePinInApp = {
                scope.launch { notesRepository.togglePinInApp(actionTargetItem.note.id) }
            },
            onToggleNotificationPin = {
                scope.launch { notesRepository.toggleNotificationPin(actionTargetItem.note.id) }
            },
            onToggleFavourite = {
                scope.launch { notesRepository.toggleFavourite(actionTargetItem.note.id) }
            },
            onAssignCategory = { catId ->
                scope.launch { notesRepository.assignCategory(actionTargetItem.note.id, catId) }
            },
            onToggleLabel = { labelId ->
                scope.launch { notesRepository.toggleLabelForNote(actionTargetItem.note.id, labelId) }
            },
            onDuplicate = {
                scope.launch { notesRepository.duplicateNote(actionTargetItem.note.id) }
            },
            onShare = {
                val shareText = notesRepository.formatShareText(actionTargetItem)
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, actionTargetItem.note.title)
                    putExtra(Intent.EXTRA_TEXT, shareText)
                }
                context.startActivity(Intent.createChooser(sendIntent, "Share Note"))
            },
            onExportTxt = {
                pendingTxtExportItem = actionTargetItem
                exportTxtLauncher.launch(
                    NoteExporter.suggestedFileName(actionTargetItem.note.title, "txt")
                )
            },
            onExportMarkdown = {
                pendingMdExportItem = actionTargetItem
                exportMdLauncher.launch(
                    NoteExporter.suggestedFileName(actionTargetItem.note.title, "md")
                )
            },
            onCreateStoryCard = {
                val note = actionTargetItem.note
                storyCardConfig = StoryCardConfig(
                    paperStyleId = studioPreferences.paperStyleId,
                    fontPresetId = studioPreferences.fontPresetId,
                    inkColorId = studioPreferences.inkColorId,
                    title = note.title,
                    quoteText = note.contentPlain.trim(),
                    subtitle = note.subtitle,
                    dateStampEpochMs = note.updatedAt
                )
            },
            onPrintPdf = {
                val note = actionTargetItem.note
                printStudioConfig = PrintStudioConfig(
                    paperStyleId = studioPreferences.paperStyleId,
                    fontPresetId = studioPreferences.fontPresetId,
                    inkColorId = studioPreferences.inkColorId,
                    title = note.title,
                    subtitle = note.subtitle,
                    bodyText = note.contentPlain,
                    timestampMillis = note.updatedAt
                )
            },
            onSendEnvelope = {
                val note = actionTargetItem.note
                envelopeConfig = EnvelopeConfig(
                    paperStyleId = studioPreferences.paperStyleId,
                    fontPresetId = studioPreferences.fontPresetId,
                    inkColorId = studioPreferences.inkColorId,
                    title = note.title,
                    messageText = note.contentPlain.trim()
                )
            },
            onOpenGarden = {
                gardenTargetNote = actionTargetItem
            },
            onToggleArchive = {
                scope.launch {
                    notesRepository.setArchived(
                        actionTargetItem.note.id,
                        !actionTargetItem.note.isArchived
                    )
                }
            },
            onMoveToTrash = {
                scope.launch { notesRepository.moveToTrash(actionTargetItem.note.id) }
            },
            onRestore = {
                scope.launch { notesRepository.restoreFromTrash(actionTargetItem.note.id) }
            },
            onRequestPermanentDelete = {
                deleteConfirmTarget = actionTargetItem
            }
        )
    }

    val pendingDelete = deleteConfirmTarget
    if (pendingDelete != null && notesRepository != null) {
        VintageConfirmDeleteDialog(
            noteTitle = pendingDelete.note.title,
            onDismiss = { deleteConfirmTarget = null },
            onConfirmDelete = {
                deleteConfirmTarget = null
                scope.launch {
                    notesRepository.deleteNotePermanently(pendingDelete.note.id)
                }
            }
        )
    }

    if (showCategoryManager && notesRepository != null) {
        VintageCategoryManagerDialog(
            categories = categories,
            onDismiss = { showCategoryManager = false },
            onCreate = { name, icon, colorHex ->
                scope.launch { notesRepository.createCategory(name, icon, colorHex) }
            },
            onRename = { id, newName ->
                scope.launch { notesRepository.renameCategory(id, newName) }
            },
            onDelete = { id ->
                if (queryState.selectedCategoryId == id) {
                    queryState = queryState.copy(selectedCategoryId = null)
                }
                scope.launch { notesRepository.deleteCategory(id) }
            }
        )
    }

    if (showLabelManager && notesRepository != null) {
        VintageLabelManagerDialog(
            labels = labels,
            onDismiss = { showLabelManager = false },
            onCreate = { name ->
                scope.launch { notesRepository.createLabel(name) }
            },
            onRename = { id, newName ->
                scope.launch { notesRepository.renameLabel(id, newName) }
            },
            onDelete = { id ->
                if (id in queryState.selectedLabelIds) {
                    queryState = queryState.copy(selectedLabelIds = queryState.selectedLabelIds - id)
                }
                scope.launch { notesRepository.deleteLabel(id) }
            }
        )
    }

    storyCardConfig?.let { activeCardConfig ->
        StoryCardSheet(
            initialConfig = activeCardConfig,
            onDismiss = { storyCardConfig = null }
        )
    }

    printStudioConfig?.let { activePrintConfig ->
        PrintStudioSheet(
            initialConfig = activePrintConfig,
            onDismiss = { printStudioConfig = null }
        )
    }

    envelopeConfig?.let { activeEnvelopeConfig ->
        EnvelopeStudioSheet(
            initialConfig = activeEnvelopeConfig,
            reducedMotion = studioPreferences.reducedMotion,
            onDismiss = { envelopeConfig = null }
        )
    }

    gardenTargetNote?.let { targetItem ->
        TypeGardenSheet(
            initialText = targetItem.note.contentPlain,
            initialTitle = targetItem.note.title,
            initialMode = GardenMode.fromId(studioPreferences.gardenModeId),
            paperStyleId = studioPreferences.paperStyleId,
            onDismiss = { gardenTargetNote = null }
        )
    }

    if (showTemplatePicker) {
        TemplatePickerDialog(
            onSelectTemplate = { template ->
                if (onCreateFromTemplate != null) {
                    onCreateFromTemplate(template)
                } else if (notesRepository != null) {
                    scope.launch {
                        val id = notesRepository.createNoteFromTemplate(
                            template = template,
                            defaultCategoryId = studioPreferences.defaultCategoryId
                        )
                        onOpenNote(id)
                    }
                }
            },
            onDismiss = { showTemplatePicker = false }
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VintageNoteCard(
    item: NoteWithRelations,
    isActiveInEditor: Boolean,
    compactGrid: Boolean,
    onTap: () -> Unit,
    onToggleFavourite: () -> Unit,
    onMoreClick: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val note = item.note
    val interaction = remember { MutableInteractionSource() }
    val timestampText = remember(note.updatedAt) {
        SimpleDateFormat("MMM d · HH:mm", Locale.US).format(Date(note.updatedAt))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (colors.isDark) 6.dp else 3.dp,
                shape = RoundedCornerShape(13.dp),
                ambientColor = colors.paperSheetEdgeShadow,
                spotColor = colors.paperSheetEdgeShadow
            )
            .clip(RoundedCornerShape(13.dp))
            .background(colors.surfaceElevated)
            .then(
                if (isActiveInEditor) {
                    Modifier.border(1.dp, colors.capsuleAccent.copy(alpha = 0.7f), RoundedCornerShape(13.dp))
                } else {
                    Modifier
                }
            )
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onTap,
                onLongClick = onMoreClick
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                if (note.isPinnedInApp) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = "Pinned",
                        tint = colors.capsuleAccent,
                        modifier = Modifier.size(13.dp)
                    )
                }
                if (note.isNotificationPinned) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = "Notification pinned",
                        tint = colors.capsuleAccent,
                        modifier = Modifier.size(13.dp)
                    )
                }
                if (note.isFavourite) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = "Favourite",
                        tint = colors.capsuleAccent,
                        modifier = Modifier.size(13.dp)
                    )
                }
                if (item.category != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = categoryIconFor(item.category.monochromeIcon),
                            contentDescription = null,
                            tint = parseHexColorOrFallback(
                                item.category.subtleColorHex,
                                colors.inkSecondary
                            ),
                            modifier = Modifier.size(12.dp)
                        )
                        BasicText(
                            text = item.category.name.uppercase(Locale.US),
                            style = typography.controlLabel.copy(color = colors.inkSecondary),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    BasicText(
                        text = timestampText,
                        style = typography.numericValue.copy(color = colors.inkMuted)
                    )
                }
            }

            if (!note.isTrashed) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Switch, onClick = onToggleFavourite)
                        .semantics {
                            contentDescription = if (note.isFavourite) {
                                "Remove from favourites"
                            } else {
                                "Mark as favourite"
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (note.isFavourite) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                        contentDescription = null,
                        tint = if (note.isFavourite) colors.capsuleAccent else colors.inkMuted,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onMoreClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreHoriz,
                    contentDescription = "Note actions",
                    tint = colors.inkSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        BasicText(
            text = note.title.ifBlank { "Untitled Note" },
            style = typography.h2.copy(
                color = if (note.title.isBlank()) colors.inkSecondary else colors.inkPrimary
            ),
            maxLines = if (compactGrid) 2 else 1,
            overflow = TextOverflow.Ellipsis
        )

        if (note.subtitle.isNotBlank()) {
            BasicText(
                text = note.subtitle,
                style = typography.subtitle.copy(color = colors.inkSecondary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        val preview = note.notificationPreview.ifBlank { note.contentPlain }
        if (preview.isNotBlank()) {
            BasicText(
                text = preview,
                style = typography.body.copy(color = colors.inkSecondary),
                maxLines = if (compactGrid) 3 else 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (item.labels.isNotEmpty() || item.category != null) {
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    item.labels.take(if (compactGrid) 2 else 4).forEach { label ->
                        BasicText(
                            text = "#${label.name}",
                            style = typography.controlLabel.copy(color = colors.capsuleAccent),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (item.category != null) {
                    BasicText(
                        text = timestampText,
                        style = typography.numericValue.copy(color = colors.inkMuted)
                    )
                }
            }
        }
    }
}
