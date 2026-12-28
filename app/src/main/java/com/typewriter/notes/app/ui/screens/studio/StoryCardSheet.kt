package com.typewriter.notes.app.ui.screens.studio

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.typewriter.notes.app.studio.paper.PaperStyle
import com.typewriter.notes.app.studio.paper.PaperStyleRegistry
import com.typewriter.notes.app.studio.productivity.SignatureStorage
import com.typewriter.notes.app.studio.render.PaperSurfaceRenderer
import com.typewriter.notes.app.studio.story.StoryAspectRatio
import com.typewriter.notes.app.studio.story.StoryCardConfig
import com.typewriter.notes.app.studio.story.StoryCardRenderer
import com.typewriter.notes.app.studio.story.StoryTextAlignment
import com.typewriter.notes.app.studio.typography.InkColorPreset
import com.typewriter.notes.app.studio.typography.VintageFontSpec
import com.typewriter.notes.app.studio.typography.VintageTypographyCatalog
import com.typewriter.notes.app.ui.theme.TypecraftTheme
import com.typewriter.notes.app.ui.theme.paletteFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Full-screen Story Card Studio modal offering live WYSIWYG scaled preview,
 * aspect ratio / paper / font / ink / layout customization, Gallery save, and PNG share.
 */
@Composable
fun StoryCardSheet(
    initialConfig: StoryCardConfig,
    onDismiss: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val themeMode = TypecraftTheme.mode
    val typography = TypecraftTheme.typography
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var config by remember(initialConfig) { mutableStateOf(initialConfig) }
    var isExporting by remember { mutableStateOf(false) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var showSignaturePad by remember { mutableStateOf(false) }
    var signatureRevision by remember { mutableIntStateOf(0) }
    var hasSignature by remember(signatureRevision) {
        mutableStateOf(SignatureStorage.hasSavedSignature(context))
    }

    LaunchedEffect(feedbackMessage) {
        if (feedbackMessage != null) {
            kotlinx.coroutines.delay(2800L)
            feedbackMessage = null
        }
    }

    val staticPalette = remember(themeMode) { paletteFor(themeMode) }
    val previewBitmap by produceState<Bitmap?>(
        initialValue = null,
        keys = arrayOf(config, staticPalette, signatureRevision)
    ) {
        value = withContext(Dispatchers.Default) {
            StoryCardRenderer.renderToBitmap(
                context = context,
                config = config,
                palette = staticPalette,
                scaleFactor = 0.45f
            )
        }
    }

    val defaultPaperStyle = remember(colors) { PaperStyleRegistry.defaultForPalette(colors) }
    val defaultInkPreset = remember(colors) { VintageTypographyCatalog.defaultInkForPalette(colors) }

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
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    BasicText(
                        text = "STORY CARD STUDIO",
                        style = typography.controlLabel.copy(color = colors.capsuleAccent)
                    )
                    BasicText(
                        text = "${config.aspectRatio.widthPx}×${config.aspectRatio.heightPx} PNG",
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
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close story card studio",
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

            // Scaled WYSIWYG Preview Stage
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val bmp = previewBitmap
                Box(
                    modifier = Modifier
                        .fillMaxHeight(0.96f)
                        .aspectRatio(config.aspectRatio.aspectFloat, matchHeightConstraintsFirst = true)
                        .shadow(
                            elevation = if (colors.isDark) 16.dp else 8.dp,
                            shape = RoundedCornerShape(6.dp),
                            ambientColor = colors.paperSheetEdgeShadow,
                            spotColor = colors.paperSheetEdgeShadow
                        )
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.surfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Story card preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp,
                            color = colors.capsuleAccent
                        )
                    }
                }
            }

            // Compact Customization Controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surfaceElevated)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Aspect Ratios
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StoryAspectRatio.entries.forEach { ratio ->
                        StoryPillChip(
                            label = ratio.label,
                            selected = config.aspectRatio == ratio,
                            onClick = { config = config.copy(aspectRatio = ratio) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Paper Styles
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StoryPaperSwatch(
                        style = defaultPaperStyle,
                        selected = config.paperStyleId == null,
                        isDarkContext = colors.isDark,
                        onClick = { config = config.copy(paperStyleId = null) }
                    )
                    PaperStyleRegistry.curatedStyles.forEach { style ->
                        StoryPaperSwatch(
                            style = style,
                            selected = config.paperStyleId == style.id,
                            isDarkContext = colors.isDark,
                            onClick = { config = config.copy(paperStyleId = style.id) }
                        )
                    }
                }

                // Font Presets
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VintageTypographyCatalog.allFontSpecs.forEach { spec ->
                        StoryFontChip(
                            spec = spec,
                            selected = config.fontPresetId == spec.id,
                            onClick = { config = config.copy(fontPresetId = spec.id) }
                        )
                    }
                }

                // Ink Colors
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StoryInkChip(
                        preset = defaultInkPreset,
                        labelOverride = "Default Ink",
                        selected = config.inkColorId == VintageTypographyCatalog.DEFAULT_INK_ID,
                        onClick = { config = config.copy(inkColorId = VintageTypographyCatalog.DEFAULT_INK_ID) }
                    )
                    VintageTypographyCatalog.inkPresets.forEach { preset ->
                        StoryInkChip(
                            preset = preset,
                            selected = config.inkColorId == preset.id,
                            onClick = { config = config.copy(inkColorId = preset.id) }
                        )
                    }
                }

                // Alignment + Stamp Toggles
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StoryTextAlignment.entries.forEach { align ->
                        StoryPillChip(
                            label = align.label,
                            selected = config.textAlignment == align,
                            onClick = { config = config.copy(textAlignment = align) }
                        )
                    }
                    StoryPillChip(
                        label = "Date",
                        selected = config.showDateStamp,
                        onClick = { config = config.copy(showDateStamp = !config.showDateStamp) }
                    )
                    StoryPillChip(
                        label = "Border",
                        selected = config.showBorder,
                        onClick = { config = config.copy(showBorder = !config.showBorder) }
                    )
                    StoryPillChip(
                        label = "Watermark",
                        selected = config.showWatermark,
                        onClick = { config = config.copy(showWatermark = !config.showWatermark) }
                    )
                    StoryPillChip(
                        label = if (config.includeSignature && hasSignature) "Signature ✓" else "Signature",
                        selected = config.includeSignature && hasSignature,
                        onClick = {
                            if (hasSignature) {
                                config = config.copy(includeSignature = !config.includeSignature)
                            } else {
                                showSignaturePad = true
                            }
                        }
                    )
                    StoryPillChip(
                        label = if (hasSignature) "Edit Sign" else "Draw Sign",
                        selected = false,
                        onClick = { showSignaturePad = true }
                    )
                }
            }

            // Export Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                                    val msg = withContext(Dispatchers.IO) {
                                        val fullBmp = StoryCardRenderer.renderToBitmap(
                                            context = context,
                                            config = config,
                                            palette = staticPalette,
                                            scaleFactor = 1.0f
                                        )
                                        try {
                                            StoryCardRenderer.savePngToGallery(context, fullBmp)
                                                .fold(
                                                    onSuccess = { "Saved to Pictures/Typewriter Notes" },
                                                    onFailure = { err -> "Save failed: ${err.message ?: "Error"}" }
                                                )
                                        } finally {
                                            fullBmp.recycle()
                                        }
                                    }
                                    isExporting = false
                                    feedbackMessage = msg
                                }
                            }
                        )
                        .padding(vertical = 12.dp),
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
                        text = "Save to Gallery",
                        style = typography.controlLabel.copy(color = colors.onControlSurface)
                    )
                }

                val shareInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .weight(1.2f)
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
                                            val fullBmp = StoryCardRenderer.renderToBitmap(
                                                context = context,
                                                config = config,
                                                palette = staticPalette,
                                                scaleFactor = 1.0f
                                            )
                                            val file = try {
                                                StoryCardRenderer.savePngToShareCache(context, fullBmp)
                                            } finally {
                                                fullBmp.recycle()
                                            }
                                            StoryCardRenderer.uriForSharedCard(context, file)
                                        }
                                    }
                                    isExporting = false
                                    shareOutcome.onSuccess { uri ->
                                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "image/png"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(sendIntent, "Share Story Card"))
                                    }.onFailure { err ->
                                        feedbackMessage = "Share failed: ${err.message ?: "Error"}"
                                    }
                                }
                            }
                        )
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        tint = colors.onSelectedControlSurface,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    BasicText(
                        text = if (isExporting) "Rendering..." else "Share Card",
                        style = typography.controlLabel.copy(
                            color = colors.onSelectedControlSurface,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }
        }

        if (showSignaturePad) {
            SignaturePadSheet(
                onSignatureSaved = { saved ->
                    signatureRevision++
                    hasSignature = saved
                    config = config.copy(includeSignature = saved)
                },
                onDismiss = { showSignaturePad = false }
            )
        }
    }
}

@Composable
private fun StoryPillChip(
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
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        BasicText(
            text = label,
            style = typography.controlLabel.copy(
                color = if (selected) colors.onSelectedControlSurface else colors.inkSecondary
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun StoryPaperSwatch(
    style: PaperStyle,
    selected: Boolean,
    isDarkContext: Boolean,
    onClick: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val interaction = remember { MutableInteractionSource() }

    Column(
        modifier = Modifier
            .width(66.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) colors.controlSelectedSurface else colors.surfaceInset)
            .then(
                if (selected) {
                    Modifier.border(1.2.dp, colors.capsuleAccent, RoundedCornerShape(8.dp))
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
            .semantics { contentDescription = "Story paper ${style.displayName}" }
            .padding(5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
                .clip(RoundedCornerShape(4.dp))
        ) {
            PaperSurfaceRenderer.drawPaperBackdrop(
                drawScope = this,
                style = style,
                isDarkContext = isDarkContext,
                showRuledLines = style.ruledLinesEnabled,
                showGrain = false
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
private fun StoryFontChip(
    spec: VintageFontSpec,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val interaction = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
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
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicText(
            text = "Aa",
            style = typography.metadata.copy(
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
private fun StoryInkChip(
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
                    Modifier.border(1.dp, colors.capsuleAccent, RoundedCornerShape(999.dp))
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
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(preset.primaryInk)
                .border(0.5.dp, colors.hairlineBorder, CircleShape)
        )
        BasicText(
            text = label,
            style = typography.controlLabel.copy(
                color = if (selected) colors.onSelectedControlSurface else colors.inkSecondary
            )
        )
    }
}
