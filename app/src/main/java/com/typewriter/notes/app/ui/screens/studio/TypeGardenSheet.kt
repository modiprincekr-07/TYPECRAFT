package com.typewriter.notes.app.ui.screens.studio

import android.content.Intent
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.typewriter.notes.app.studio.garden.GardenMode
import com.typewriter.notes.app.studio.garden.TypeGardenEngine
import com.typewriter.notes.app.studio.garden.TypeGardenRenderer
import com.typewriter.notes.app.studio.garden.drawTypeGardenScene
import com.typewriter.notes.app.studio.paper.PaperStyleRegistry
import com.typewriter.notes.app.studio.render.PaperSurfaceRenderer
import com.typewriter.notes.app.studio.render.rememberWarmedPaperTileRevision
import com.typewriter.notes.app.studio.story.StoryCardRenderer
import com.typewriter.notes.app.studio.typography.VintageTypographyCatalog
import com.typewriter.notes.app.ui.theme.TypecraftTheme
import com.typewriter.notes.app.ui.theme.paletteFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Full-screen Type Garden Studio modal for previewing typed prose as procedural flora,
 * switching botanical modes live, applying a live overlay to the editor, and exporting PNG artwork.
 */
@Composable
fun TypeGardenSheet(
    initialText: String,
    initialTitle: String,
    initialMode: GardenMode,
    paperStyleId: String?,
    onApplyModeToEditor: ((GardenMode) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val themeMode = TypecraftTheme.mode
    val typography = TypecraftTheme.typography
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var artworkMode by remember(initialMode) {
        mutableStateOf(if (initialMode == GardenMode.OFF) GardenMode.ROSE_GARDEN else initialMode)
    }
    var editorMode by remember(initialMode) { mutableStateOf(initialMode) }
    var includeCaption by remember { mutableStateOf(true) }
    var isExporting by remember { mutableStateOf(false) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(feedbackMessage) {
        if (feedbackMessage != null) {
            delay(2600L)
            feedbackMessage = null
        }
    }

    val staticPalette = remember(themeMode) { paletteFor(themeMode) }
    val previewSourceText = remember(initialText, initialTitle) {
        val trimmed = initialText.trim()
        if (trimmed.isNotEmpty()) {
            trimmed
        } else if (initialTitle.isNotBlank()) {
            initialTitle.trim()
        } else {
            "Wildflowers bloom quietly between every typed word."
        }
    }

    val scene = remember(previewSourceText, artworkMode) {
        TypeGardenEngine.generateScene(text = previewSourceText, mode = artworkMode)
    }

    val resolvedPaperStyle = remember(artworkMode, paperStyleId, staticPalette) {
        TypeGardenRenderer.resolveGardenPaperStyle(
            mode = artworkMode,
            paperStyleId = paperStyleId,
            palette = staticPalette
        )
    }
    val tileRev = rememberWarmedPaperTileRevision(resolvedPaperStyle)
    val isDarkPreviewPaper = artworkMode == GardenMode.MIDNIGHT_GARDEN
    val previewInkColor = remember(isDarkPreviewPaper) {
        if (isDarkPreviewPaper) Color(0xFFEBE2D2) else VintageTypographyCatalog.defaultPaperInk.primaryInk
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(colors.backgroundPrimary, colors.backgroundSecondary)
                    )
                )
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    BasicText(
                        text = "TYPE GARDEN STUDIO",
                        style = typography.controlLabel.copy(color = colors.capsuleAccent)
                    )
                    BasicText(
                        text = "${scene.blooms.size} blooms · ${scene.clusters.size} clusters · ${scene.rowCount} rows",
                        style = typography.numericValue.copy(color = colors.inkSecondary)
                    )
                }

                val closeInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(colors.controlSurface)
                        .clickable(
                            interactionSource = closeInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = onDismiss
                        )
                        .semantics { contentDescription = "Close Type Garden studio" },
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

            if (feedbackMessage != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.controlSelectedSurface)
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    BasicText(
                        text = feedbackMessage!!,
                        style = typography.metadata.copy(color = colors.onSelectedControlSurface)
                    )
                }
            }

            // Live 4:5 botanical artwork preview
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight(0.96f)
                        .aspectRatio(0.80f, matchHeightConstraintsFirst = true)
                        .shadow(
                            elevation = if (colors.isDark) 16.dp else 8.dp,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .clip(RoundedCornerShape(8.dp))
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        @Suppress("UNUSED_VARIABLE")
                        val rev = tileRev
                        PaperSurfaceRenderer.drawPaperBackdrop(
                            drawScope = this,
                            style = resolvedPaperStyle,
                            isDarkContext = isDarkPreviewPaper,
                            showRuledLines = resolvedPaperStyle.ruledLinesEnabled,
                            showGrain = true
                        )
                        if (isDarkPreviewPaper) {
                            drawRect(color = Color(0xFF13161E).copy(alpha = 0.84f))
                        }
                        drawTypeGardenScene(
                            scene = scene,
                            alphaScale = 0.94f,
                            showVineBridges = true
                        )
                    }

                    if (includeCaption) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 20.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    (if (isDarkPreviewPaper) Color(0xFF171A24) else resolvedPaperStyle.paperPrimary)
                                        .copy(alpha = 0.85f)
                                )
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                if (initialTitle.isNotBlank()) {
                                    BasicText(
                                        text = initialTitle.trim(),
                                        style = typography.h3.copy(
                                            color = previewInkColor,
                                            fontSize = 11.sp,
                                            textAlign = TextAlign.Center
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicText(
                                    text = previewSourceText,
                                    style = typography.body.copy(
                                        color = previewInkColor,
                                        fontSize = 9.5.sp,
                                        lineHeight = 13.sp,
                                        textAlign = TextAlign.Center
                                    ),
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    BasicText(
                        text = "TYPE GARDEN · ${artworkMode.displayName.uppercase()}",
                        style = typography.controlLabel.copy(
                            color = previewInkColor.copy(alpha = 0.56f),
                            fontSize = 7.5.sp,
                            letterSpacing = 0.9.sp
                        ),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 6.dp)
                    )
                }
            }

            // Controls panel
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surfaceElevated)
                    .border(0.6.dp, colors.hairlineBorder, RoundedCornerShape(14.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicText(
                        text = artworkMode.displayName,
                        style = typography.h3.copy(color = colors.inkPrimary)
                    )
                    BasicText(
                        text = artworkMode.description,
                        style = typography.metadata.copy(color = colors.inkMuted),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 10.dp)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GardenMode.entries.filter { it != GardenMode.OFF }.forEach { mode ->
                        GardenStudioSwatchCard(
                            mode = mode,
                            selected = artworkMode == mode,
                            onClick = { artworkMode = mode }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GardenToggleChip(
                        label = if (includeCaption) "Note Caption: On" else "Note Caption: Off",
                        selected = includeCaption,
                        onClick = { includeCaption = !includeCaption },
                        modifier = Modifier.weight(1f)
                    )

                    if (onApplyModeToEditor != null) {
                        val isApplied = editorMode == artworkMode
                        GardenToggleChip(
                            label = if (isApplied) "Active in Editor ✓" else "Use in Editor",
                            selected = isApplied,
                            onClick = {
                                val nextMode = if (isApplied) GardenMode.OFF else artworkMode
                                editorMode = nextMode
                                onApplyModeToEditor.invoke(nextMode)
                                feedbackMessage = if (nextMode == GardenMode.OFF) {
                                    "Live editor garden turned off"
                                } else {
                                    "${nextMode.displayName} active in live editor"
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Export Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val saveInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.controlSurface)
                        .clickable(
                            interactionSource = saveInteraction,
                            indication = null,
                            enabled = !isExporting,
                            role = Role.Button,
                            onClick = {
                                isExporting = true
                                scope.launch {
                                    val saved = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val bmp = TypeGardenRenderer.renderGardenArtworkBitmap(
                                                context = context,
                                                text = previewSourceText,
                                                title = initialTitle,
                                                mode = artworkMode,
                                                paperStyleId = paperStyleId,
                                                palette = staticPalette,
                                                includeTextCaption = includeCaption
                                            )
                                            try {
                                                StoryCardRenderer.savePngToGallery(context, bmp).getOrThrow()
                                            } finally {
                                                bmp.recycle()
                                            }
                                        }
                                    }
                                    isExporting = false
                                    feedbackMessage = saved.fold(
                                        onSuccess = { "Garden artwork saved to Pictures/Typewriter Notes" },
                                        onFailure = { err -> "Save failed: ${err.message ?: "error"}" }
                                    )
                                }
                            }
                        )
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        tint = colors.onControlSurface,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    BasicText(
                        text = "Save PNG",
                        style = typography.controlLabel.copy(color = colors.onControlSurface)
                    )
                }

                val shareInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .weight(1.25f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.controlSelectedSurface)
                        .clickable(
                            interactionSource = shareInteraction,
                            indication = null,
                            enabled = !isExporting,
                            role = Role.Button,
                            onClick = {
                                isExporting = true
                                scope.launch {
                                    val shareOutcome = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val bmp = TypeGardenRenderer.renderGardenArtworkBitmap(
                                                context = context,
                                                text = previewSourceText,
                                                title = initialTitle,
                                                mode = artworkMode,
                                                paperStyleId = paperStyleId,
                                                palette = staticPalette,
                                                includeTextCaption = includeCaption
                                            )
                                            val shareFile = try {
                                                StoryCardRenderer.savePngToShareCache(context, bmp)
                                            } finally {
                                                bmp.recycle()
                                            }
                                            StoryCardRenderer.uriForSharedCard(context, shareFile)
                                        }
                                    }
                                    isExporting = false
                                    shareOutcome.onSuccess { uri ->
                                        runCatching {
                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                type = "image/png"
                                                putExtra(Intent.EXTRA_STREAM, uri)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(Intent.createChooser(intent, "Share Type Garden PNG"))
                                        }.onFailure { err ->
                                            feedbackMessage = "Share failed: ${err.message ?: "error"}"
                                        }
                                    }.onFailure { err ->
                                        feedbackMessage = "Share failed: ${err.message ?: "error"}"
                                    }
                                }
                            }
                        )
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isExporting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 2.dp,
                            color = colors.onSelectedControlSurface
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            tint = colors.onSelectedControlSurface,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        BasicText(
                            text = "Share Artwork PNG",
                            style = typography.controlLabel.copy(color = colors.onSelectedControlSurface)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GardenStudioSwatchCard(
    mode: GardenMode,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val interaction = remember { MutableInteractionSource() }
    val sampleScene = remember(mode) {
        TypeGardenEngine.generateScene(text = "Bloom", mode = mode)
    }

    Column(
        modifier = Modifier
            .width(86.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.controlSelectedSurface else colors.surfaceInset)
            .then(
                if (selected) {
                    Modifier.border(1.3.dp, colors.capsuleAccent, RoundedCornerShape(10.dp))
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
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(
                    if (mode == GardenMode.MIDNIGHT_GARDEN) Color(0xFF17181B) else Color(0xFFF6F0E1)
                )
        ) {
            drawTypeGardenScene(
                scene = sampleScene,
                alphaScale = 0.95f,
                showVineBridges = true
            )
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

@Composable
private fun GardenToggleChip(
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
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) colors.controlSelectedSurface else colors.surfaceInset)
            .then(
                if (selected) {
                    Modifier.border(1.dp, colors.capsuleAccent, RoundedCornerShape(8.dp))
                } else {
                    Modifier
                }
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Switch,
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (selected) Icons.Rounded.Check else Icons.Rounded.LocalFlorist,
            contentDescription = null,
            tint = if (selected) colors.onSelectedControlSurface else colors.inkSecondary,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        BasicText(
            text = label,
            style = typography.controlLabel.copy(
                color = if (selected) colors.onSelectedControlSurface else colors.inkSecondary
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
