package com.typewriter.notes.app.ui.screens.studio

import android.content.Intent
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Print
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
import com.typewriter.notes.app.studio.print.PdfPreviewPageResult
import com.typewriter.notes.app.studio.print.PrintMarginScale
import com.typewriter.notes.app.studio.print.PrintPageSize
import com.typewriter.notes.app.studio.print.PrintStudioConfig
import com.typewriter.notes.app.studio.print.TypewriterPrintAdapter
import com.typewriter.notes.app.studio.print.VintagePdfRenderer
import com.typewriter.notes.app.studio.render.PaperSurfaceRenderer
import com.typewriter.notes.app.studio.typography.InkColorPreset
import com.typewriter.notes.app.studio.typography.VintageFontSpec
import com.typewriter.notes.app.studio.typography.VintageTypographyCatalog
import com.typewriter.notes.app.ui.theme.TypecraftTheme
import com.typewriter.notes.app.ui.theme.paletteFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Full-screen Vintage Print & PDF Studio modal offering multi-page WYSIWYG previews,
 * page size / paper / font / ink / margin customization, Android [PrintManager] spooling,
 * `Downloads/Typewriter Notes` PDF export, and `FileProvider` PDF sharing.
 */
@Composable
fun PrintStudioSheet(
    initialConfig: PrintStudioConfig,
    onDismiss: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val themeMode = TypecraftTheme.mode
    val typography = TypecraftTheme.typography
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var config by remember(initialConfig) { mutableStateOf(initialConfig) }
    var currentPageIndex by remember(initialConfig) { mutableIntStateOf(0) }
    var isExporting by remember { mutableStateOf(false) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var showSignaturePad by remember { mutableStateOf(false) }
    var signatureRevision by remember { mutableIntStateOf(0) }
    var hasSignature by remember(signatureRevision) {
        mutableStateOf(SignatureStorage.hasSavedSignature(context))
    }

    LaunchedEffect(feedbackMessage) {
        if (feedbackMessage != null) {
            delay(2800L)
            feedbackMessage = null
        }
    }

    val staticPalette = remember(themeMode) { paletteFor(themeMode) }
    val previewResult by produceState<PdfPreviewPageResult?>(
        initialValue = null,
        keys = arrayOf(config, currentPageIndex, staticPalette, signatureRevision)
    ) {
        value = withContext(Dispatchers.Default) {
            VintagePdfRenderer.renderPagePreviewBitmap(
                context = context,
                config = config,
                palette = staticPalette,
                pageIndex = currentPageIndex,
                targetWidthPx = 680
            )
        }
    }

    LaunchedEffect(previewResult?.totalPages) {
        val total = previewResult?.totalPages ?: return@LaunchedEffect
        if (currentPageIndex >= total) {
            currentPageIndex = (total - 1).coerceAtLeast(0)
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
                        text = "PRINT & PDF STUDIO",
                        style = typography.controlLabel.copy(color = colors.capsuleAccent)
                    )
                    val totalPages = previewResult?.totalPages ?: 1
                    BasicText(
                        text = "${config.pageSize.label} · ${config.pageSize.widthPt}×${config.pageSize.heightPt} pt · $totalPages ${if (totalPages == 1) "page" else "pages"}",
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
                        contentDescription = "Close print studio",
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

            // Live Page Preview + Pagination Switcher
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    val preview = previewResult
                    Box(
                        modifier = Modifier
                            .fillMaxHeight(0.96f)
                            .aspectRatio(config.pageSize.aspectFloat, matchHeightConstraintsFirst = true)
                            .shadow(
                                elevation = if (colors.isDark) 16.dp else 8.dp,
                                shape = RoundedCornerShape(4.dp),
                                ambientColor = colors.paperSheetEdgeShadow,
                                spotColor = colors.paperSheetEdgeShadow
                            )
                            .clip(RoundedCornerShape(4.dp))
                            .background(colors.surfaceElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        if (preview != null) {
                            Image(
                                bitmap = preview.bitmap.asImageBitmap(),
                                contentDescription = "PDF page preview",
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

                val totalPages = previewResult?.totalPages ?: 1
                val displayPage = (previewResult?.pageIndex ?: 0) + 1
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val prevEnabled = currentPageIndex > 0
                    val prevInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(if (prevEnabled) colors.controlSurface else colors.surfaceInset)
                            .clickable(
                                interactionSource = prevInteraction,
                                indication = null,
                                enabled = prevEnabled,
                                role = Role.Button,
                                onClick = { currentPageIndex = (currentPageIndex - 1).coerceAtLeast(0) }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "Previous page",
                            tint = if (prevEnabled) colors.onControlSurface else colors.inkMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    BasicText(
                        text = "Page $displayPage / $totalPages",
                        style = typography.numericValue.copy(color = colors.inkSecondary)
                    )

                    val nextEnabled = currentPageIndex < totalPages - 1
                    val nextInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(if (nextEnabled) colors.controlSurface else colors.surfaceInset)
                            .clickable(
                                interactionSource = nextInteraction,
                                indication = null,
                                enabled = nextEnabled,
                                role = Role.Button,
                                onClick = { currentPageIndex = (currentPageIndex + 1).coerceAtMost(totalPages - 1) }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Next page",
                            tint = if (nextEnabled) colors.onControlSurface else colors.inkMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Customization Tray
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surfaceElevated)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                // Page Sizes
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PrintPageSize.entries.forEach { size ->
                        PrintPillChip(
                            label = size.label,
                            selected = config.pageSize == size,
                            onClick = {
                                currentPageIndex = 0
                                config = config.copy(pageSize = size)
                            }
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
                    PrintPaperSwatch(
                        style = defaultPaperStyle,
                        selected = config.paperStyleId == null,
                        isDarkContext = colors.isDark,
                        onClick = { config = config.copy(paperStyleId = null) }
                    )
                    PaperStyleRegistry.curatedStyles.forEach { style ->
                        PrintPaperSwatch(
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
                        PrintFontChip(
                            spec = spec,
                            selected = config.fontPresetId == spec.id,
                            onClick = { config = config.copy(fontPresetId = spec.id) }
                        )
                    }
                }

                // Ink Presets
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PrintInkChip(
                        preset = defaultInkPreset,
                        labelOverride = "Default Ink",
                        selected = config.inkColorId == VintageTypographyCatalog.DEFAULT_INK_ID,
                        onClick = { config = config.copy(inkColorId = VintageTypographyCatalog.DEFAULT_INK_ID) }
                    )
                    VintageTypographyCatalog.inkPresets.forEach { preset ->
                        PrintInkChip(
                            preset = preset,
                            selected = config.inkColorId == preset.id,
                            onClick = { config = config.copy(inkColorId = preset.id) }
                        )
                    }
                }

                // Margins + Toggle Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PrintMarginScale.entries.forEach { margin ->
                        PrintPillChip(
                            label = margin.label,
                            selected = config.marginScale == margin,
                            onClick = {
                                currentPageIndex = 0
                                config = config.copy(marginScale = margin)
                            }
                        )
                    }
                    PrintPillChip(
                        label = "Border",
                        selected = config.showBorder,
                        onClick = { config = config.copy(showBorder = !config.showBorder) }
                    )
                    PrintPillChip(
                        label = "Date",
                        selected = config.showDateStamp,
                        onClick = { config = config.copy(showDateStamp = !config.showDateStamp) }
                    )
                    PrintPillChip(
                        label = "Page #",
                        selected = config.showPageNumbers,
                        onClick = { config = config.copy(showPageNumbers = !config.showPageNumbers) }
                    )
                    PrintPillChip(
                        label = "Header",
                        selected = config.showHeaderTitle,
                        onClick = { config = config.copy(showHeaderTitle = !config.showHeaderTitle) }
                    )
                    PrintPillChip(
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
                    PrintPillChip(
                        label = if (hasSignature) "Edit Sign" else "Draw Sign",
                        selected = false,
                        onClick = { showSignaturePad = true }
                    )
                }
            }

            // Bottom Action Bar: Print / Save PDF / Share PDF
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val printInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.controlSurface)
                        .clickable(
                            interactionSource = printInteraction,
                            indication = null,
                            enabled = !isExporting,
                            role = Role.Button,
                            onClick = {
                                val started = TypewriterPrintAdapter.print(
                                    context = context,
                                    config = config,
                                    palette = staticPalette
                                )
                                if (!started) {
                                    feedbackMessage = "Print service unavailable on this device"
                                }
                            }
                        )
                        .padding(vertical = 11.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Print,
                        contentDescription = null,
                        tint = colors.onControlSurface,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    BasicText(
                        text = "Print",
                        style = typography.controlLabel.copy(color = colors.onControlSurface)
                    )
                }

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
                                        val pdf = VintagePdfRenderer.renderToPdfDocument(
                                            context = context,
                                            config = config,
                                            palette = staticPalette
                                        )
                                        try {
                                            VintagePdfRenderer.savePdfToDownloads(
                                                context = context,
                                                pdfDocument = pdf,
                                                titleHint = config.title
                                            ).fold(
                                                onSuccess = { path -> "Saved $path" },
                                                onFailure = { err -> "Save failed: ${err.message ?: "IO error"}" }
                                            )
                                        } finally {
                                            pdf.close()
                                        }
                                    }
                                    isExporting = false
                                    feedbackMessage = msg
                                }
                            }
                        )
                        .padding(vertical = 11.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        tint = colors.onControlSurface,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    BasicText(
                        text = "Save PDF",
                        style = typography.controlLabel.copy(color = colors.onControlSurface)
                    )
                }

                val shareInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .weight(1.15f)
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
                                            val pdf = VintagePdfRenderer.renderToPdfDocument(
                                                context = context,
                                                config = config,
                                                palette = staticPalette
                                            )
                                            val file = try {
                                                VintagePdfRenderer.savePdfToShareCache(
                                                    context = context,
                                                    pdfDocument = pdf,
                                                    titleHint = config.title
                                                )
                                            } finally {
                                                pdf.close()
                                            }
                                            VintagePdfRenderer.uriForSharedPdf(context, file)
                                        }
                                    }
                                    isExporting = false
                                    shareOutcome.onSuccess { uri ->
                                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/pdf"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(sendIntent, "Share PDF"))
                                    }.onFailure { err ->
                                        feedbackMessage = "Share failed: ${err.message ?: "Error"}"
                                    }
                                }
                            }
                        )
                        .padding(vertical = 11.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        tint = colors.onSelectedControlSurface,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    BasicText(
                        text = if (isExporting) "Building..." else "Share PDF",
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
private fun PrintPillChip(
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
private fun PrintPaperSwatch(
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
            .semantics { contentDescription = "Print paper ${style.displayName}" }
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
private fun PrintFontChip(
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
private fun PrintInkChip(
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
