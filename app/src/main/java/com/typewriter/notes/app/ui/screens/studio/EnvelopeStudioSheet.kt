package com.typewriter.notes.app.ui.screens.studio

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.typewriter.notes.app.studio.envelope.EnvelopeCardRenderer
import com.typewriter.notes.app.studio.envelope.EnvelopeCodec
import com.typewriter.notes.app.studio.envelope.EnvelopeConfig
import com.typewriter.notes.app.studio.envelope.EnvelopeStyle
import com.typewriter.notes.app.studio.envelope.EnvelopeTemplate
import com.typewriter.notes.app.studio.envelope.WaxSealStyle
import com.typewriter.notes.app.studio.paper.PaperStyle
import com.typewriter.notes.app.studio.paper.PaperStyleRegistry
import com.typewriter.notes.app.studio.productivity.SignaturePoint
import com.typewriter.notes.app.studio.productivity.SignatureStorage
import com.typewriter.notes.app.studio.productivity.SignatureStroke
import com.typewriter.notes.app.studio.render.PaperSurfaceRenderer
import com.typewriter.notes.app.studio.story.StoryCardRenderer
import com.typewriter.notes.app.studio.typography.InkColorPreset
import com.typewriter.notes.app.studio.typography.VintageFontSpec
import com.typewriter.notes.app.studio.typography.VintageTypographyCatalog
import com.typewriter.notes.app.ui.theme.TypecraftTheme
import com.typewriter.notes.app.ui.theme.paletteFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Full-screen Interactive Envelope & Birthday Studio modal allowing users to customize
 * envelope & wax-seal themes, compose wishes/letters, preview the animated seal-breaking
 * letter reveal in-app, share an offline encoded web link, copy the link, or export a PNG card.
 */
@Composable
fun EnvelopeStudioSheet(
    initialConfig: EnvelopeConfig,
    reducedMotion: Boolean = false,
    onDismiss: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val themeMode = TypecraftTheme.mode
    val typography = TypecraftTheme.typography
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var config by remember(initialConfig) { mutableStateOf(initialConfig) }
    var selectedTemplate by remember { mutableStateOf(EnvelopeTemplate.BLANK_LETTER) }
    var isEnvelopeOpened by remember { mutableStateOf(false) }
    var isExportingPng by remember { mutableStateOf(false) }
    var showSignaturePad by remember { mutableStateOf(false) }
    var signatureRevision by remember { mutableIntStateOf(0) }
    val signatureStrokes = remember(signatureRevision) { SignatureStorage.loadStrokes(context) }
    val hasSignature = signatureStrokes.isNotEmpty()

    val activePalette = remember(themeMode) { paletteFor(themeMode) }
    val paperStyle = remember(config.paperStyleId, activePalette) {
        PaperStyleRegistry.resolveById(config.paperStyleId, activePalette)
    }
    val fontSpec = remember(config.fontPresetId) {
        VintageTypographyCatalog.fontSpecById(config.fontPresetId)
    }
    val inkPreset = remember(config.inkColorId, paperStyle, activePalette) {
        val resolved = VintageTypographyCatalog.resolveInkPreset(config.inkColorId, activePalette)
        if (paperStyle.id == PaperStyleRegistry.DEFAULT_DARK_STYLE_ID) {
            VintageTypographyCatalog.resolveInkPreset(VintageTypographyCatalog.DEFAULT_INK_ID, activePalette)
        } else {
            resolved
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.backgroundPrimary)
                .safeDrawingPadding()
        ) {
            EnvelopeStudioTopBar(
                isOpened = isEnvelopeOpened,
                onToggleOpen = { isEnvelopeOpened = !isEnvelopeOpened },
                onDismiss = onDismiss
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.95f)
                    .background(colors.surfaceInset.copy(alpha = 0.45f))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                InteractiveEnvelopePreview(
                    config = config,
                    paperStyle = paperStyle,
                    fontSpec = fontSpec,
                    inkPreset = inkPreset,
                    signatureStrokes = signatureStrokes,
                    isOpened = isEnvelopeOpened,
                    reducedMotion = reducedMotion,
                    onToggleOpen = { isEnvelopeOpened = !isEnvelopeOpened }
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1.05f)
                    .background(colors.surfaceElevated)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                EnvelopeSectionLabel("OCCASION TEMPLATE")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EnvelopeTemplate.entries.forEach { template ->
                        val isSelected = selectedTemplate == template
                        EnvelopeChoiceChip(
                            label = template.label,
                            selected = isSelected,
                            onClick = {
                                selectedTemplate = template
                                config = if (template == EnvelopeTemplate.BLANK_LETTER) {
                                    config.copy(
                                        envelopeStyle = template.recommendedEnvelope,
                                        waxSealStyle = template.recommendedSeal
                                    )
                                } else {
                                    config.copy(
                                        envelopeStyle = template.recommendedEnvelope,
                                        waxSealStyle = template.recommendedSeal,
                                        title = if (config.title.isBlank() || EnvelopeTemplate.entries.any { it.defaultTitle == config.title }) {
                                            template.defaultTitle
                                        } else {
                                            config.title
                                        },
                                        messageText = if (config.messageText.isBlank() || EnvelopeTemplate.entries.any { it.defaultMessage == config.messageText }) {
                                            template.defaultMessage
                                        } else {
                                            config.messageText
                                        }
                                    )
                                }
                            }
                        )
                    }
                }

                EnvelopeSectionLabel("ENVELOPE FINISH")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EnvelopeStyle.entries.forEach { style ->
                        EnvelopeStyleSwatch(
                            style = style,
                            selected = config.envelopeStyle == style,
                            onClick = { config = config.copy(envelopeStyle = style) }
                        )
                    }
                }

                EnvelopeSectionLabel("WAX SEAL")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WaxSealStyle.entries.forEach { seal ->
                        WaxSealSwatch(
                            seal = seal,
                            initial = config.sanitizedSealInitial(),
                            selected = config.waxSealStyle == seal,
                            onClick = { config = config.copy(waxSealStyle = seal) }
                        )
                    }
                }

                EnvelopeSectionLabel("ADDRESSEE & NOTE")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EnvelopeFieldInput(
                        label = "To",
                        value = config.receiverName,
                        placeholder = "Recipient",
                        onValueChange = { config = config.copy(receiverName = it) },
                        modifier = Modifier.weight(1f)
                    )
                    EnvelopeFieldInput(
                        label = "From",
                        value = config.senderName,
                        placeholder = "Your name",
                        onValueChange = { config = config.copy(senderName = it) },
                        modifier = Modifier.weight(1f)
                    )
                    EnvelopeFieldInput(
                        label = "Seal",
                        value = config.sealInitial,
                        placeholder = "T",
                        onValueChange = { raw ->
                            val clean = raw.uppercase().take(2)
                            config = config.copy(sealInitial = clean)
                        },
                        modifier = Modifier.width(68.dp)
                    )
                }

                EnvelopeFieldInput(
                    label = "Heading",
                    value = config.title,
                    placeholder = "Letter title (optional)",
                    onValueChange = { config = config.copy(title = it) },
                    modifier = Modifier.fillMaxWidth()
                )

                EnvelopeFieldInput(
                    label = "Message",
                    value = config.messageText,
                    placeholder = "Write your letter or wish...",
                    singleLine = false,
                    onValueChange = { config = config.copy(messageText = it) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 76.dp, max = 140.dp)
                )

                EnvelopeSectionLabel("LETTER PAPER")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PaperStyleRegistry.curatedStyles.forEach { style ->
                        EnvelopePaperChip(
                            style = style,
                            selected = paperStyle.id == style.id,
                            onClick = { config = config.copy(paperStyleId = style.id) }
                        )
                    }
                }

                EnvelopeSectionLabel("TYPEFACE & INK")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VintageTypographyCatalog.allFontSpecs.forEach { spec ->
                        EnvelopeFontChip(
                            spec = spec,
                            selected = fontSpec.id == spec.id,
                            onClick = { config = config.copy(fontPresetId = spec.id) }
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VintageTypographyCatalog.inkPresets.forEach { preset ->
                        EnvelopeInkChip(
                            preset = preset,
                            selected = config.inkColorId == preset.id,
                            onClick = { config = config.copy(inkColorId = preset.id) }
                        )
                    }
                }

                EnvelopeSectionLabel("SIGNATURE STAMP")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EnvelopeChoiceChip(
                        label = if (config.includeSignature && hasSignature) "Stamp Signature ✓" else "Stamp Signature",
                        selected = config.includeSignature && hasSignature,
                        onClick = {
                            if (hasSignature) {
                                config = config.copy(includeSignature = !config.includeSignature)
                            } else {
                                showSignaturePad = true
                            }
                        }
                    )
                    EnvelopeChoiceChip(
                        label = if (hasSignature) "Edit Signature" else "Draw Signature",
                        selected = false,
                        onClick = { showSignaturePad = true }
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
            }

            EnvelopeActionBar(
                isExportingPng = isExportingPng,
                onShareLink = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, config.title.ifBlank { "A letter for you" })
                        putExtra(Intent.EXTRA_TEXT, EnvelopeCodec.buildShareMessage(config))
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Share Envelope Link"))
                },
                onCopyLink = {
                    val url = EnvelopeCodec.buildShareUrl(config)
                    clipboard.setText(AnnotatedString(url))
                    Toast.makeText(context, "Interactive envelope link copied", Toast.LENGTH_SHORT).show()
                },
                onShareCardPng = {
                    if (!isExportingPng) {
                        isExportingPng = true
                        scope.launch {
                            val result = withContext(Dispatchers.Default) {
                                val bitmap = EnvelopeCardRenderer.renderToBitmap(
                                    context = context,
                                    config = config,
                                    palette = activePalette,
                                    isOpened = isEnvelopeOpened
                                )
                                try {
                                    StoryCardRenderer.savePngToShareCache(context, bitmap)
                                } finally {
                                    bitmap.recycle()
                                }
                            }
                            isExportingPng = false
                            val uri = StoryCardRenderer.uriForSharedCard(context, result)
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "image/png"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share Envelope Card"))
                        }
                    }
                }
            )
        }

        if (showSignaturePad) {
            SignaturePadSheet(
                onSignatureSaved = { saved ->
                    signatureRevision++
                    config = config.copy(includeSignature = saved)
                },
                onDismiss = { showSignaturePad = false }
            )
        }
    }
}

@Composable
private fun EnvelopeStudioTopBar(
    isOpened: Boolean,
    onToggleOpen: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val closeInteraction = remember { MutableInteractionSource() }
    val toggleInteraction = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            BasicText(
                text = "Envelope Studio",
                style = typography.h2.copy(color = colors.inkPrimary)
            )
            BasicText(
                text = if (isOpened) "Letter opened — tap seal area to re-seal" else "Tap wax seal to preview animation",
                style = typography.metadata.copy(color = colors.inkMuted)
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(colors.controlSurface)
                    .clickable(
                        interactionSource = toggleInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = onToggleOpen
                    )
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                BasicText(
                    text = if (isOpened) "Seal" else "Open",
                    style = typography.controlLabel.copy(color = colors.inkPrimary)
                )
            }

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
                    .semantics { contentDescription = "Close Envelope Studio" },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    tint = colors.inkPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun InteractiveEnvelopePreview(
    config: EnvelopeConfig,
    paperStyle: PaperStyle,
    fontSpec: VintageFontSpec,
    inkPreset: InkColorPreset,
    signatureStrokes: List<SignatureStroke>,
    isOpened: Boolean,
    reducedMotion: Boolean,
    onToggleOpen: () -> Unit
) {
    val openProgress by animateFloatAsState(
        targetValue = if (isOpened) 1f else 0f,
        animationSpec = tween(durationMillis = if (reducedMotion) 120 else 720, easing = FastOutSlowInEasing),
        label = "envelopeOpenProgress"
    )
    val interaction = remember { MutableInteractionSource() }
    val envelopeStyle = config.envelopeStyle
    val sealStyle = config.waxSealStyle
    val bodyColor = envelopeStyle.bodyColor
    val flapColor = envelopeStyle.flapColor
    val liningColor = envelopeStyle.liningColor
    val envTextColor = envelopeStyle.textColor
    val sealWaxColor = sealStyle.waxColor
    val sealRimColor = sealStyle.rimColor
    val sealEmblemColor = sealStyle.emblemColor

    val paperSlideOffsetDp = (-104f * openProgress).dp
    val envelopeShiftDownDp = (58f * openProgress).dp
    val flapOpenFactor = (openProgress * 1.45f).coerceIn(0f, 1f)
    val letterAlpha = ((openProgress - 0.12f) / 0.35f).coerceIn(0f, 1f)
    val sealAlpha = (1f - openProgress * 2.4f).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(276.dp)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onToggleOpen
            )
            .semantics {
                contentDescription = if (isOpened) {
                    "Seal envelope preview"
                } else {
                    "Break wax seal and open envelope preview"
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(300.dp)
                .height(190.dp)
                .graphicsLayer { translationY = envelopeShiftDownDp.toPx() }
        ) {
            // Back lining pocket
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(0f)
                    .shadow(10.dp, RoundedCornerShape(8.dp))
            ) {
                drawRoundRect(
                    color = liningColor,
                    cornerRadius = CornerRadius(18f, 18f)
                )
                if (envelopeStyle.isAirmail) {
                    val stripeCount = 12
                    val segment = size.width / stripeCount
                    for (i in 0 until stripeCount) {
                        val stripeColor = if (i % 2 == 0) Color(0xFFB83430) else Color(0xFF28558A)
                        drawRect(
                            color = stripeColor,
                            topLeft = Offset(i * segment + 4f, 0f),
                            size = Size(segment * 0.55f, 8f)
                        )
                        drawRect(
                            color = stripeColor,
                            topLeft = Offset(i * segment + 4f, size.height - 8f),
                            size = Size(segment * 0.55f, 8f)
                        )
                    }
                }
            }

            // Sliding Letter Sheet
            if (letterAlpha > 0.02f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .width(268.dp)
                        .height(216.dp)
                        .zIndex(if (openProgress > 0.45f) 4f else 1f)
                        .graphicsLayer {
                            translationY = paperSlideOffsetDp.toPx()
                            alpha = letterAlpha
                        }
                        .shadow(8.dp, RoundedCornerShape(4.dp))
                        .clip(RoundedCornerShape(4.dp))
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        PaperSurfaceRenderer.drawPaperBackdrop(
                            drawScope = this,
                            style = paperStyle,
                            isDarkContext = paperStyle.id == PaperStyleRegistry.DEFAULT_DARK_STYLE_ID,
                            showRuledLines = paperStyle.ruledLinesEnabled,
                            showGrain = false
                        )
                    }
                    val inkColor = inkPreset.primaryInk
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            if (config.title.isNotBlank()) {
                                BasicText(
                                    text = config.title.uppercase(),
                                    style = androidx.compose.ui.text.TextStyle(
                                        fontFamily = fontSpec.titleFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        letterSpacing = 0.8.sp,
                                        color = inkColor
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (config.receiverName.isNotBlank()) {
                                BasicText(
                                    text = "Dear ${config.receiverName.trim()},",
                                    style = androidx.compose.ui.text.TextStyle(
                                        fontFamily = fontSpec.bodyFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.sp,
                                        color = inkColor.copy(alpha = 0.86f)
                                    ),
                                    maxLines = 1
                                )
                            }
                            BasicText(
                                text = config.messageText.ifBlank { "Write a heartfelt message..." },
                                style = androidx.compose.ui.text.TextStyle(
                                    fontFamily = fontSpec.bodyFamily,
                                    fontWeight = fontSpec.bodyWeight,
                                    fontSize = 10.5.sp,
                                    lineHeight = 14.5.sp,
                                    color = inkColor
                                ),
                                maxLines = 7,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            if (config.includeSignature && signatureStrokes.isNotEmpty()) {
                                val sigPath = remember { Path() }
                                Canvas(
                                    modifier = Modifier
                                        .align(Alignment.End)
                                        .width(84.dp)
                                        .height(28.dp)
                                ) {
                                    val w = size.width
                                    val h = size.height
                                    val strokeStyle = Stroke(
                                        width = 1.6.dp.toPx(),
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round
                                    )
                                    for (stroke in signatureStrokes) {
                                        val pts: List<SignaturePoint> = stroke.points
                                        if (pts.isEmpty()) continue
                                        if (pts.size == 1) {
                                            drawCircle(
                                                color = inkColor,
                                                radius = 1.2.dp.toPx(),
                                                center = Offset(pts[0].x * w, pts[0].y * h)
                                            )
                                        } else {
                                            sigPath.reset()
                                            sigPath.moveTo(pts[0].x * w, pts[0].y * h)
                                            for (i in 1 until pts.size) {
                                                val prev = pts[i - 1]
                                                val cur = pts[i]
                                                val px = prev.x * w
                                                val py = prev.y * h
                                                sigPath.quadraticTo(px, py, (px + cur.x * w) * 0.5f, (py + cur.y * h) * 0.5f)
                                            }
                                            sigPath.lineTo(pts.last().x * w, pts.last().y * h)
                                            drawPath(sigPath, color = inkColor, style = strokeStyle)
                                        }
                                    }
                                }
                            }
                            if (config.senderName.isNotBlank()) {
                                BasicText(
                                    text = "— ${config.senderName.trim()}",
                                    style = androidx.compose.ui.text.TextStyle(
                                        fontFamily = fontSpec.bodyFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = inkColor.copy(alpha = 0.9f),
                                        textAlign = TextAlign.End
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            BasicText(
                                text = "Typed on Typewriter Notes",
                                style = androidx.compose.ui.text.TextStyle(
                                    fontFamily = fontSpec.bodyFamily,
                                    fontSize = 8.sp,
                                    color = inkColor.copy(alpha = 0.5f),
                                    textAlign = TextAlign.Center
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // Front pocket folds & addressee
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(2f)
            ) {
                val w = size.width
                val h = size.height
                val leftFold = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(w * 0.52f, h * 0.55f)
                    lineTo(0f, h)
                    close()
                }
                drawPath(leftFold, color = bodyColor.copy(alpha = 0.94f))

                val rightFold = Path().apply {
                    moveTo(w, 0f)
                    lineTo(w * 0.48f, h * 0.55f)
                    lineTo(w, h)
                    close()
                }
                drawPath(rightFold, color = bodyColor.copy(alpha = 0.90f))

                val bottomFold = Path().apply {
                    moveTo(0f, h)
                    lineTo(w * 0.5f, h * 0.46f)
                    lineTo(w, h)
                    close()
                }
                drawPath(bottomFold, color = bodyColor)
                drawLine(
                    color = liningColor.copy(alpha = 0.45f),
                    start = Offset(0f, h),
                    end = Offset(w * 0.5f, h * 0.46f),
                    strokeWidth = 1.4f
                )
                drawLine(
                    color = liningColor.copy(alpha = 0.45f),
                    start = Offset(w, h),
                    end = Offset(w * 0.5f, h * 0.46f),
                    strokeWidth = 1.4f
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp)
                    .zIndex(3f)
                    .alpha(1f - openProgress * 0.65f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                BasicText(
                    text = "FOR",
                    style = androidx.compose.ui.text.TextStyle(
                        fontFamily = fontSpec.bodyFamily,
                        fontSize = 8.sp,
                        letterSpacing = 1.8.sp,
                        color = envTextColor.copy(alpha = 0.65f)
                    )
                )
                BasicText(
                    text = config.receiverName.ifBlank { "You" },
                    style = androidx.compose.ui.text.TextStyle(
                        fontFamily = fontSpec.titleFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = envTextColor
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Animated top flap
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(106.dp)
                    .align(Alignment.TopCenter)
                    .zIndex(if (flapOpenFactor > 0.5f) 0f else 5f)
            ) {
                val tipY = size.height * (1f - flapOpenFactor * 1.65f)
                val flapPath = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(size.width, 0f)
                    lineTo(size.width * 0.5f, tipY)
                    close()
                }
                drawPath(flapPath, color = if (flapOpenFactor > 0.5f) liningColor else flapColor)
            }

            // Wax seal
            if (sealAlpha > 0.02f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(top = 10.dp)
                        .size(48.dp)
                        .zIndex(6f)
                        .graphicsLayer {
                            alpha = sealAlpha
                            val scale = 1f + openProgress * 0.25f
                            scaleX = scale
                            scaleY = scale
                        }
                        .shadow(6.dp, CircleShape)
                        .clip(CircleShape)
                        .background(sealWaxColor)
                        .border(2.5.dp, sealRimColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            color = sealEmblemColor.copy(alpha = 0.28f),
                            radius = size.minDimension * 0.36f,
                            style = Stroke(width = 1.3f)
                        )
                    }
                    BasicText(
                        text = config.sanitizedSealInitial(),
                        style = androidx.compose.ui.text.TextStyle(
                            fontFamily = fontSpec.titleFamily,
                            fontWeight = FontWeight.Bold,
                            fontStyle = FontStyle.Normal,
                            fontSize = 15.sp,
                            color = sealEmblemColor
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun EnvelopeActionBar(
    isExportingPng: Boolean,
    onShareLink: () -> Unit,
    onCopyLink: () -> Unit,
    onShareCardPng: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceElevated)
            .border(0.5.dp, colors.hairlineBorder)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val shareInteraction = remember { MutableInteractionSource() }
        Row(
            modifier = Modifier
                .weight(1.25f)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.controlSelectedSurface)
                .clickable(
                    interactionSource = shareInteraction,
                    indication = null,
                    role = Role.Button,
                    onClick = onShareLink
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Link,
                contentDescription = null,
                tint = colors.onSelectedControlSurface,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            BasicText(
                text = "Share Link",
                style = typography.controlLabel.copy(color = colors.onSelectedControlSurface),
                maxLines = 1
            )
        }

        val copyInteraction = remember { MutableInteractionSource() }
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.controlSurface)
                .clickable(
                    interactionSource = copyInteraction,
                    indication = null,
                    role = Role.Button,
                    onClick = onCopyLink
                )
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.ContentCopy,
                contentDescription = null,
                tint = colors.inkPrimary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            BasicText(
                text = "Copy",
                style = typography.controlLabel.copy(color = colors.inkPrimary),
                maxLines = 1
            )
        }

        val pngInteraction = remember { MutableInteractionSource() }
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.controlSurface)
                .clickable(
                    interactionSource = pngInteraction,
                    indication = null,
                    role = Role.Button,
                    onClick = onShareCardPng
                )
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isExportingPng) {
                CircularProgressIndicator(
                    modifier = Modifier.size(15.dp),
                    strokeWidth = 2.dp,
                    color = colors.inkPrimary
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Image,
                    contentDescription = null,
                    tint = colors.inkPrimary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                BasicText(
                    text = "Card PNG",
                    style = typography.controlLabel.copy(color = colors.inkPrimary),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun EnvelopeSectionLabel(text: String) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    BasicText(
        text = text,
        style = typography.metadata.copy(
            color = colors.inkMuted,
            letterSpacing = 1.1.sp,
            fontSize = 10.sp
        )
    )
}

@Composable
private fun EnvelopeChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val interaction = remember { MutableInteractionSource() }

    Box(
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
            .padding(horizontal = 12.dp, vertical = 7.dp)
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
private fun EnvelopeStyleSwatch(
    style: EnvelopeStyle,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val interaction = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) colors.controlSelectedSurface else colors.surfaceInset)
            .then(
                if (selected) {
                    Modifier.border(1.dp, colors.capsuleAccent, RoundedCornerShape(9.dp))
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
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(style.bodyColor)
                .border(0.8.dp, style.accentColor, RoundedCornerShape(4.dp))
        )
        BasicText(
            text = style.label,
            style = typography.controlLabel.copy(
                color = if (selected) colors.onSelectedControlSurface else colors.inkSecondary
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun WaxSealSwatch(
    seal: WaxSealStyle,
    initial: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val interaction = remember { MutableInteractionSource() }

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
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(seal.waxColor)
                .border(1.5.dp, seal.rimColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            BasicText(
                text = initial.take(1),
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    color = seal.emblemColor
                )
            )
        }
        BasicText(
            text = seal.label,
            style = typography.controlLabel.copy(
                color = if (selected) colors.onSelectedControlSurface else colors.inkSecondary
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun EnvelopeFieldInput(
    label: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surfaceInset)
            .border(0.6.dp, colors.hairlineBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        BasicText(
            text = label.uppercase(),
            style = typography.metadata.copy(
                fontSize = 9.sp,
                letterSpacing = 0.9.sp,
                color = colors.inkMuted
            )
        )
        Box {
            if (value.isEmpty()) {
                BasicText(
                    text = placeholder,
                    style = typography.controlLabel.copy(color = colors.inkMuted.copy(alpha = 0.65f))
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = singleLine,
                textStyle = typography.controlLabel.copy(color = colors.inkPrimary),
                cursorBrush = SolidColor(colors.capsuleAccent),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun EnvelopePaperChip(
    style: PaperStyle,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val interaction = remember { MutableInteractionSource() }

    Column(
        modifier = Modifier
            .width(82.dp)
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
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .clip(RoundedCornerShape(4.dp))
        ) {
            PaperSurfaceRenderer.drawPaperBackdrop(
                drawScope = this,
                style = style,
                isDarkContext = style.id == PaperStyleRegistry.DEFAULT_DARK_STYLE_ID,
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
private fun EnvelopeFontChip(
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
private fun EnvelopeInkChip(
    preset: InkColorPreset,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val interaction = remember { MutableInteractionSource() }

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
            text = preset.displayName,
            style = typography.controlLabel.copy(
                color = if (selected) colors.onSelectedControlSurface else colors.inkSecondary
            )
        )
    }
}
