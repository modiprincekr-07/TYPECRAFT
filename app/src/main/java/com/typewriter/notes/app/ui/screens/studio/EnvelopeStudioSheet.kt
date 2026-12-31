package com.typewriter.notes.app.ui.screens.studio

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.typewriter.notes.app.engine.audio.TypewriterSoundEngine
import com.typewriter.notes.app.studio.envelope.EnvelopeCodec
import com.typewriter.notes.app.studio.envelope.EnvelopeConfig
import com.typewriter.notes.app.studio.envelope.EnvelopeStampStyle
import com.typewriter.notes.app.studio.envelope.EnvelopeStyle
import com.typewriter.notes.app.studio.envelope.EnvelopeTemplate
import com.typewriter.notes.app.studio.envelope.PostmarkStyle
import com.typewriter.notes.app.studio.envelope.ProceduralPostageStamp
import com.typewriter.notes.app.studio.envelope.ProceduralPostmarkOverlay
import com.typewriter.notes.app.studio.envelope.ProceduralWaxSeal
import com.typewriter.notes.app.studio.envelope.SealEmblem
import com.typewriter.notes.app.studio.envelope.WaxSealStyle
import com.typewriter.notes.app.studio.envelope.drawRoyalEmblem
import com.typewriter.notes.app.studio.paper.PaperStyle
import com.typewriter.notes.app.studio.paper.PaperStyleRegistry
import com.typewriter.notes.app.studio.productivity.SignaturePoint
import com.typewriter.notes.app.studio.productivity.SignatureStorage
import com.typewriter.notes.app.studio.productivity.SignatureStroke
import com.typewriter.notes.app.studio.render.PaperSurfaceRenderer
import com.typewriter.notes.app.studio.render.rememberWarmedPaperTileRevision
import com.typewriter.notes.app.studio.typography.InkColorPreset
import com.typewriter.notes.app.studio.typography.VintageFontSpec
import com.typewriter.notes.app.studio.typography.VintageTypographyCatalog
import com.typewriter.notes.app.ui.theme.TypecraftTheme
import com.typewriter.notes.app.ui.theme.paletteFor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay

/**
 * Full-screen Interactive 3D Envelope & Postal Studio modal allowing users to craft
 * physically shaded envelopes, 3D organic wax seals (3-char monograms or 10 Royal Emblems),
 * perforated stamps & Custom Stamp Maker photos, distressed ink postmarks, preview the
 * 4-stage physics-based open sequence with synthesized audio, and share compressed short links.
 */
@Composable
fun EnvelopeStudioSheet(
    initialConfig: EnvelopeConfig,
    reducedMotion: Boolean = false,
    soundEngine: TypewriterSoundEngine? = null,
    onDismiss: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val themeMode = TypecraftTheme.mode
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var config by remember(initialConfig) { mutableStateOf(initialConfig) }
    var selectedTemplate by remember { mutableStateOf(EnvelopeTemplate.BLANK_LETTER) }
    var isEnvelopeOpened by remember { mutableStateOf(false) }
    var showSignaturePad by remember { mutableStateOf(false) }
    var showCustomStampMaker by remember { mutableStateOf(false) }
    var customStampBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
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
        VintageTypographyCatalog.resolveInkPreset(config.inkColorId, activePalette)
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
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                colors.surfaceElevated.copy(alpha = 0.65f),
                                colors.surfaceInset.copy(alpha = 0.85f),
                                colors.backgroundPrimary
                            )
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                InteractiveEnvelopePreview(
                    config = config,
                    paperStyle = paperStyle,
                    fontSpec = fontSpec,
                    inkPreset = inkPreset,
                    signatureStrokes = signatureStrokes,
                    customStampBitmap = customStampBitmap,
                    isOpened = isEnvelopeOpened,
                    reducedMotion = reducedMotion,
                    soundEngine = soundEngine,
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

                EnvelopeSectionLabel("WAX SEAL FINISH")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WaxSealStyle.entries.forEach { seal ->
                        WaxSealSwatch(
                            seal = seal,
                            emblem = config.sealEmblem,
                            initial = config.sanitizedSealInitial(),
                            selected = config.waxSealStyle == seal,
                            onClick = { config = config.copy(waxSealStyle = seal) }
                        )
                    }
                }

                EnvelopeSectionLabel("SEAL EMBLEM OR MONOGRAM (UP TO 3 CHARS)")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SealEmblem.entries.forEach { emblem ->
                        SealEmblemChip(
                            emblem = emblem,
                            sealStyle = config.waxSealStyle,
                            selected = config.sealEmblem == emblem,
                            onClick = { config = config.copy(sealEmblem = emblem) }
                        )
                    }
                }

                EnvelopeSectionLabel("POSTAGE STAMP & CUSTOM MAKER")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EnvelopeStampStyle.entries.forEach { stamp ->
                        val isCustomTile = stamp == EnvelopeStampStyle.CUSTOM
                        StampPickerSwatch(
                            stampStyle = stamp,
                            customStamp = config.customStamp,
                            customBitmap = customStampBitmap,
                            fontFamily = fontSpec.titleFamily,
                            selected = config.stampStyle == stamp,
                            isCustomTile = isCustomTile,
                            onClick = {
                                if (isCustomTile) {
                                    config = config.copy(stampStyle = EnvelopeStampStyle.CUSTOM)
                                    showCustomStampMaker = true
                                } else {
                                    config = config.copy(stampStyle = stamp)
                                }
                            }
                        )
                    }
                }

                EnvelopeSectionLabel("DISTRESSED INK POSTMARK")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PostmarkStyle.entries.forEach { pm ->
                        EnvelopeChoiceChip(
                            label = pm.label,
                            selected = config.postmarkStyle == pm,
                            onClick = { config = config.copy(postmarkStyle = pm) }
                        )
                    }
                }
                if (config.postmarkStyle != PostmarkStyle.NONE) {
                    EnvelopeFieldInput(
                        label = "Postmark City / Date",
                        value = config.postmarkLabel,
                        placeholder = "MUMBAI · 1957",
                        onValueChange = { config = config.copy(postmarkLabel = it.take(24)) },
                        modifier = Modifier.fillMaxWidth()
                    )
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
                            val clean = raw.uppercase().take(3)
                            config = config.copy(sealInitial = clean, sealEmblem = SealEmblem.NONE)
                        },
                        modifier = Modifier.width(76.dp)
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
                    Toast.makeText(context, "Compact envelope link copied", Toast.LENGTH_SHORT).show()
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

        if (showCustomStampMaker) {
            CustomStampMakerSheet(
                initialSpec = config.customStamp,
                initialBitmap = customStampBitmap,
                fontFamily = fontSpec.titleFamily,
                onApply = { updatedSpec, updatedBitmap ->
                    customStampBitmap = updatedBitmap
                    config = config.copy(
                        stampStyle = EnvelopeStampStyle.CUSTOM,
                        customStamp = updatedSpec
                    )
                    showCustomStampMaker = false
                },
                onDismiss = { showCustomStampMaker = false }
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
                text = if (isOpened) "Letter opened — tap Seal to close" else "Tap the wax seal to open",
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
                    .padding(horizontal = 14.dp, vertical = 7.dp)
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

private data class AmbientDustMote(
    val xFrac: Float,
    val yFrac: Float,
    val radiusDp: Float,
    val phase: Float,
    val speed: Float,
    val alpha: Float
)

@Composable
private fun InteractiveEnvelopePreview(
    config: EnvelopeConfig,
    paperStyle: PaperStyle,
    fontSpec: VintageFontSpec,
    inkPreset: InkColorPreset,
    signatureStrokes: List<SignatureStroke>,
    customStampBitmap: ImageBitmap?,
    isOpened: Boolean,
    reducedMotion: Boolean,
    soundEngine: TypewriterSoundEngine?,
    onToggleOpen: () -> Unit
) {
    val density = LocalDensity.current
    val tileRev = rememberWarmedPaperTileRevision(paperStyle)
    val needsUnfold = remember(config.messageText) { config.shouldUnfoldLetter() }

    // 4-Stage Physics Open Sequence:
    // 1. sealBreak (crack + lift + scatter)
    // 2. flapOpen (3D rotationX)
    // 3. letterExtract (full upward exit out of pocket)
    // 4. letterUnfold (conditional 3D fold-packet unfold for long/multi-line letters)
    val sealBreak = remember { Animatable(0f) }
    val flapOpen = remember { Animatable(0f) }
    val letterExtract = remember { Animatable(0f) }
    val letterUnfold = remember { Animatable(1f) }
    var hasEverInteracted by remember { mutableStateOf(false) }

    LaunchedEffect(isOpened, needsUnfold, reducedMotion) {
        if (isOpened) {
            hasEverInteracted = true
            if (reducedMotion) {
                sealBreak.snapTo(1f)
                flapOpen.snapTo(1f)
                letterExtract.snapTo(1f)
                letterUnfold.snapTo(1f)
            } else {
                // Stage 1: Wax Seal Break
                soundEngine?.playSealCrack()
                sealBreak.animateTo(1f, tween(durationMillis = 190, easing = FastOutSlowInEasing))

                // Stage 2: Top Flap 3D Fold Open
                flapOpen.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 280f)
                )

                // Stage 3: Full Letter Extraction upward out of the pocket
                soundEngine?.playPaperSlide()
                letterUnfold.snapTo(if (needsUnfold) 0f else 1f)
                letterExtract.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.84f, stiffness = 210f)
                )

                // Stage 4: Conditional Unfold if multi-line / long
                if (needsUnfold) {
                    delay(45L)
                    soundEngine?.playPaperUnfold()
                    letterUnfold.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(dampingRatio = 0.80f, stiffness = 240f)
                    )
                }
            }
        } else {
            if (!hasEverInteracted) {
                sealBreak.snapTo(0f)
                flapOpen.snapTo(0f)
                letterExtract.snapTo(0f)
                letterUnfold.snapTo(1f)
            } else if (reducedMotion) {
                letterUnfold.snapTo(1f)
                letterExtract.snapTo(0f)
                flapOpen.snapTo(0f)
                sealBreak.snapTo(0f)
            } else {
                if (needsUnfold) {
                    letterUnfold.animateTo(0f, tween(durationMillis = 150))
                }
                soundEngine?.playPaperSlide()
                letterExtract.animateTo(0f, spring(dampingRatio = 0.86f, stiffness = 300f))
                flapOpen.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = 320f))
                sealBreak.animateTo(0f, tween(durationMillis = 180))
                letterUnfold.snapTo(1f)
            }
        }
    }

    // Instanced floating ambient dust motes (zero per-frame allocations)
    val motes = remember {
        val rng = Random(4207)
        List(18) {
            AmbientDustMote(
                xFrac = rng.nextFloat(),
                yFrac = rng.nextFloat(),
                radiusDp = 0.8f + rng.nextFloat() * 1.4f,
                phase = rng.nextFloat() * PI.toFloat() * 2f,
                speed = 0.6f + rng.nextFloat() * 0.8f,
                alpha = 0.12f + rng.nextFloat() * 0.22f
            )
        }
    }
    val motePhase by if (!reducedMotion) {
        val inf = rememberInfiniteTransition(label = "moteDrift")
        inf.animateFloat(
            initialValue = 0f,
            targetValue = PI.toFloat() * 2f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 9000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "motePhase"
        )
    } else {
        remember { mutableStateOf(0f) }
    }

    val interaction = remember { MutableInteractionSource() }
    val envelopeStyle = config.envelopeStyle
    val sealStyle = config.waxSealStyle
    val bodyColor = envelopeStyle.bodyColor
    val flapColor = envelopeStyle.flapColor
    val liningColor = envelopeStyle.liningColor
    val envTextColor = envelopeStyle.textColor

    val flapDeg = flapOpen.value * 174f
    val flapPastMid = flapDeg > 88f
    val extractP = letterExtract.value
    val unfoldP = letterUnfold.value
    val sealCrackP = sealBreak.value

    // Envelope drops down smoothly while extracted letter rises clear above the pocket lip
    val envelopeShiftDownDp = (74f * extractP).dp
    val paperSlideOffsetDp = (-196f * extractP).dp
    val letterVisible = extractP > 0.02f || flapOpen.value > 0.35f
    val letterAlpha = (extractP * 2.6f).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(294.dp)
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
        // Ambient floating dust motes & subtle warm stage bloom
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            for (m in motes) {
                val mx = (m.xFrac * w + sin(motePhase * m.speed + m.phase) * 14.dp.toPx()).coerceIn(0f, w)
                val my = (m.yFrac * h + cos(motePhase * m.speed * 0.8f + m.phase) * 10.dp.toPx()).coerceIn(0f, h)
                drawCircle(
                    color = Color(0xFFFFE7C2).copy(alpha = m.alpha * (0.6f + 0.4f * sin(motePhase + m.phase))),
                    radius = m.radiusDp.dp.toPx(),
                    center = Offset(mx, my)
                )
            }
        }

        Box(
            modifier = Modifier
                .width(304.dp)
                .height(192.dp)
                .graphicsLayer { translationY = envelopeShiftDownDp.toPx() }
        ) {
            // 1. Soft Layered Contact Shadow + Physically Shaded Back Lining Pocket
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(0f)
            ) {
                val w = size.width
                val h = size.height
                val cr = CornerRadius(10.dp.toPx(), 10.dp.toPx())

                // Ambient + directional contact drop shadow beneath envelope
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.38f),
                    topLeft = Offset(-4.dp.toPx(), 10.dp.toPx()),
                    size = Size(w + 8.dp.toPx(), h + 4.dp.toPx()),
                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
                )
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.48f),
                    topLeft = Offset(1.dp.toPx(), 3.dp.toPx()),
                    size = Size(w - 2.dp.toPx(), h + 1.dp.toPx()),
                    cornerRadius = cr
                )

                // Back pocket lining with inner crease shadow
                drawRoundRect(color = liningColor, cornerRadius = cr)
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.32f), Color.Transparent, Color.Black.copy(alpha = 0.14f))
                    ),
                    cornerRadius = cr
                )

                if (envelopeStyle.isAirmail) {
                    val stripeCount = 12
                    val segment = w / stripeCount
                    for (i in 0 until stripeCount) {
                        val stripeColor = if (i % 2 == 0) Color(0xFFB83430) else Color(0xFF28558A)
                        drawRect(
                            color = stripeColor,
                            topLeft = Offset(i * segment + 4f, 0f),
                            size = Size(segment * 0.55f, 7.dp.toPx())
                        )
                        drawRect(
                            color = stripeColor,
                            topLeft = Offset(i * segment + 4f, h - 7.dp.toPx()),
                            size = Size(segment * 0.55f, 7.dp.toPx())
                        )
                    }
                }
            }

            // 2. Extracted Letter Sheet (slides completely clear of pocket before conditional 3D unfold)
            if (letterVisible) {
                val foldedScaleY = if (needsUnfold) (0.58f + 0.42f * unfoldP) else 1f
                val foldTiltDeg = if (needsUnfold) (1f - unfoldP) * 18f else 0f

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .width(268.dp)
                        .height(216.dp)
                        .zIndex(if (extractP > 0.72f) 6f else 1f)
                        .graphicsLayer {
                            translationY = paperSlideOffsetDp.toPx()
                            alpha = letterAlpha
                            transformOrigin = TransformOrigin(0.5f, 0.5f)
                            scaleY = foldedScaleY
                            rotationX = foldTiltDeg
                            cameraDistance = 14f * density.density
                        }
                        .shadow(if (extractP > 0.5f) 14.dp else 4.dp, RoundedCornerShape(4.dp))
                        .clip(RoundedCornerShape(4.dp))
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        @Suppress("UNUSED_VARIABLE")
                        val rev = tileRev
                        PaperSurfaceRenderer.drawPaperBackdrop(
                            drawScope = this,
                            style = paperStyle,
                            isDarkContext = false,
                            showRuledLines = paperStyle.ruledLinesEnabled,
                            showGrain = true
                        )
                        // Shifting highlight ridge & crease shadow during conditional unfold
                        if (needsUnfold && unfoldP < 0.99f) {
                            val creaseY = size.height * 0.5f
                            val creaseShadowAlpha = (1f - unfoldP) * 0.34f
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0.0f to Color.Transparent,
                                    0.46f to Color.Black.copy(alpha = creaseShadowAlpha),
                                    0.50f to Color.White.copy(alpha = (1f - unfoldP) * 0.45f),
                                    0.54f to Color.Black.copy(alpha = creaseShadowAlpha * 0.6f),
                                    1.0f to Color.Transparent
                                ),
                                topLeft = Offset(0f, creaseY - 26.dp.toPx()),
                                size = Size(size.width, 52.dp.toPx())
                            )
                        }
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

            // 3. Physically Shaded Front Pocket with Linen/Paper Grain, Edge Bevels & Subsurface Rim
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(3f)
                    .clip(RoundedCornerShape(10.dp))
            ) {
                val w = size.width
                val h = size.height

                // Left fold with soft cast shadow onto inner pocket
                val leftFold = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(w * 0.52f, h * 0.55f)
                    lineTo(0f, h)
                    close()
                }
                drawPath(
                    path = leftFold,
                    brush = Brush.linearGradient(
                        colors = listOf(bodyColor, bodyColor.copy(alpha = 0.90f), liningColor.copy(alpha = 0.85f)),
                        start = Offset(0f, 0f),
                        end = Offset(w * 0.52f, h * 0.55f)
                    )
                )

                // Right fold
                val rightFold = Path().apply {
                    moveTo(w, 0f)
                    lineTo(w * 0.48f, h * 0.55f)
                    lineTo(w, h)
                    close()
                }
                drawPath(
                    path = rightFold,
                    brush = Brush.linearGradient(
                        colors = listOf(bodyColor.copy(alpha = 0.96f), liningColor.copy(alpha = 0.88f)),
                        start = Offset(w, 0f),
                        end = Offset(w * 0.48f, h * 0.55f)
                    )
                )

                // Bottom fold with warm bevel highlight along V-seam
                val bottomFold = Path().apply {
                    moveTo(0f, h)
                    lineTo(w * 0.5f, h * 0.45f)
                    lineTo(w, h)
                    close()
                }
                drawPath(
                    path = bottomFold,
                    brush = Brush.verticalGradient(
                        colors = listOf(bodyColor, bodyColor.copy(alpha = 0.94f), liningColor.copy(alpha = 0.82f)),
                        startY = h * 0.45f,
                        endY = h
                    )
                )
                drawLine(
                    color = Color.Black.copy(alpha = 0.18f),
                    start = Offset(0f, h),
                    end = Offset(w * 0.5f, h * 0.45f),
                    strokeWidth = 1.6.dp.toPx()
                )
                drawLine(
                    color = Color.Black.copy(alpha = 0.18f),
                    start = Offset(w, h),
                    end = Offset(w * 0.5f, h * 0.45f),
                    strokeWidth = 1.6.dp.toPx()
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.22f),
                    start = Offset(1.dp.toPx(), h),
                    end = Offset(w * 0.5f, h * 0.45f + 1.2.dp.toPx()),
                    strokeWidth = 0.8.dp.toPx()
                )

                // Procedural cardstock micro-grain & fiber flecks across envelope front
                drawCardstockGrain(seed = envelopeStyle.ordinal * 401 + 77)

                // Subtle outer edge bevel highlight + bottom rim shadow
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.16f),
                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                    style = Stroke(width = 1.2.dp.toPx())
                )
            }

            // 4. Perforated Postage Stamp & Distressed Postmark (top-right of envelope)
            if (config.stampStyle != EnvelopeStampStyle.NONE) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 12.dp, end = 14.dp)
                        .zIndex(if (flapPastMid) 4f else 4f)
                ) {
                    ProceduralPostageStamp(
                        stampStyle = config.stampStyle,
                        customStamp = config.customStamp,
                        customBitmap = customStampBitmap,
                        fontFamily = fontSpec.titleFamily,
                        modifier = Modifier
                            .width(46.dp)
                            .height(54.dp)
                            .shadow(3.dp)
                    )
                }
            }
            if (config.postmarkStyle != PostmarkStyle.NONE) {
                ProceduralPostmarkOverlay(
                    style = config.postmarkStyle,
                    label = config.postmarkLabel,
                    inkColor = envTextColor,
                    fontFamily = fontSpec.bodyFamily,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 18.dp, end = 34.dp)
                        .size(56.dp)
                        .zIndex(4.5f)
                )
            }

            // 5. Addressee on front bottom fold
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp)
                    .zIndex(4f)
                    .alpha(1f - extractP * 0.60f),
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

            // 6. 3D Perspective Top Flap (rotationX around top edge with animated normal light)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp)
                    .align(Alignment.TopCenter)
                    .zIndex(if (flapPastMid) 1f else 5f)
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0.5f, 0f)
                        rotationX = -flapDeg
                        cameraDistance = 12f * density.density
                    }
            ) {
                val w = size.width
                val h = size.height
                val flapPath = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(w, 0f)
                    lineTo(w * 0.5f, h)
                    close()
                }
                if (!flapPastMid) {
                    // Cast shadow from closed flap onto pocket below
                    val shadowPath = Path().apply {
                        moveTo(0f, 2.dp.toPx())
                        lineTo(w, 2.dp.toPx())
                        lineTo(w * 0.5f, h + 5.dp.toPx())
                        close()
                    }
                    drawPath(shadowPath, Color.Black.copy(alpha = 0.24f * (1f - flapOpen.value)))
                }

                // Dynamic normal-like light shift as flap opens
                val lightShift = (flapDeg / 90f).coerceIn(0f, 1f)
                val baseFill = if (flapPastMid) liningColor else flapColor
                drawPath(
                    path = flapPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            baseFill,
                            baseFill.copy(alpha = 0.94f),
                            Color(0xFFFFF3DC).copy(alpha = 0.14f * (1f - lightShift))
                        )
                    )
                )
                clipPath(flapPath) {
                    drawCardstockGrain(seed = envelopeStyle.ordinal * 401 + 19)
                }
                // Warm subsurface rim along flap edges
                drawPath(
                    path = flapPath,
                    color = Color.White.copy(alpha = 0.18f),
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            // 7. Ultra-Realistic 3D Melted Wax Seal with Break / Crack Impulse
            if (sealCrackP < 0.98f) {
                val sealLiftPx = with(density) { (-22f * sealCrackP).dp.toPx() }
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(top = 14.dp)
                        .size(64.dp)
                        .zIndex(7f)
                        .graphicsLayer {
                            alpha = (1f - sealCrackP).coerceIn(0f, 1f)
                            translationY = sealLiftPx
                            val popScale = 1f + sin(sealCrackP * PI.toFloat()) * 0.18f + sealCrackP * 0.12f
                            scaleX = popScale
                            scaleY = popScale
                            rotationZ = sealCrackP * -12f
                        },
                    contentAlignment = Alignment.Center
                ) {
                    ProceduralWaxSeal(
                        sealStyle = sealStyle,
                        emblem = config.sealEmblem,
                        initials = config.sanitizedSealInitial(),
                        fontFamily = fontSpec.titleFamily,
                        lightAngleOffset = flapOpen.value * 0.8f,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawCardstockGrain(seed: Int) {
    val w = size.width
    val h = size.height
    val rng = Random(seed)
    for (i in 0 until 140) {
        val gx = rng.nextFloat() * w
        val gy = rng.nextFloat() * h
        val isLight = i % 2 == 0
        drawCircle(
            color = (if (isLight) Color.White else Color.Black).copy(alpha = 0.032f + rng.nextFloat() * 0.028f),
            radius = 0.55f + rng.nextFloat() * 0.9f,
            center = Offset(gx, gy)
        )
    }
    for (i in 0 until 24) {
        val x0 = rng.nextFloat() * w
        val y0 = rng.nextFloat() * h
        val len = 6f + rng.nextFloat() * 14f
        val a = rng.nextFloat() * PI.toFloat() * 2f
        drawLine(
            color = Color.Black.copy(alpha = 0.035f),
            start = Offset(x0, y0),
            end = Offset(x0 + cos(a) * len, y0 + sin(a) * len),
            strokeWidth = 0.7f
        )
    }
}

@Composable
private fun EnvelopeActionBar(
    onShareLink: () -> Unit,
    onCopyLink: () -> Unit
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
                .weight(1.35f)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.controlSelectedSurface)
                .clickable(
                    interactionSource = shareInteraction,
                    indication = null,
                    role = Role.Button,
                    onClick = onShareLink
                )
                .padding(horizontal = 12.dp, vertical = 11.dp),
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
                .padding(horizontal = 12.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.ContentCopy,
                contentDescription = null,
                tint = colors.inkPrimary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            BasicText(
                text = "Copy",
                style = typography.controlLabel.copy(color = colors.inkPrimary),
                maxLines = 1
            )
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
    emblem: SealEmblem,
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
        ProceduralWaxSeal(
            sealStyle = seal,
            emblem = emblem,
            initials = initial,
            fontFamily = typography.h3.fontFamily ?: androidx.compose.ui.text.font.FontFamily.Serif,
            isMiniSwatch = true,
            modifier = Modifier.size(22.dp)
        )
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
private fun SealEmblemChip(
    emblem: SealEmblem,
    sealStyle: WaxSealStyle,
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
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (emblem == SealEmblem.NONE) {
            BasicText(
                text = "Aa",
                style = typography.controlLabel.copy(
                    fontWeight = FontWeight.Bold,
                    color = if (selected) colors.onSelectedControlSurface else colors.inkPrimary
                )
            )
        } else {
            Canvas(modifier = Modifier.size(16.dp)) {
                drawRoyalEmblem(
                    emblem = emblem,
                    cx = size.width * 0.5f,
                    cy = size.height * 0.5f,
                    r = size.minDimension * 0.44f,
                    color = if (selected) colors.onSelectedControlSurface else sealStyle.subsurfaceGlow
                )
            }
        }
        BasicText(
            text = emblem.label,
            style = typography.controlLabel.copy(
                color = if (selected) colors.onSelectedControlSurface else colors.inkSecondary
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun StampPickerSwatch(
    stampStyle: EnvelopeStampStyle,
    customStamp: com.typewriter.notes.app.studio.envelope.CustomStampSpec,
    customBitmap: ImageBitmap?,
    fontFamily: androidx.compose.ui.text.font.FontFamily,
    selected: Boolean,
    isCustomTile: Boolean,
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
            .padding(5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .width(34.dp)
                .height(38.dp),
            contentAlignment = Alignment.Center
        ) {
            if (stampStyle == EnvelopeStampStyle.NONE) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(0.8.dp, colors.inkMuted.copy(alpha = 0.4f), RoundedCornerShape(4.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText(
                        text = "—",
                        style = typography.controlLabel.copy(color = colors.inkMuted)
                    )
                }
            } else {
                ProceduralPostageStamp(
                    stampStyle = stampStyle,
                    customStamp = customStamp,
                    customBitmap = customBitmap,
                    fontFamily = fontFamily,
                    compactText = true,
                    modifier = Modifier.fillMaxSize()
                )
                if (isCustomTile) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = colors.capsuleAccent,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(11.dp)
                    )
                }
            }
        }
        BasicText(
            text = stampStyle.label,
            style = typography.controlLabel.copy(
                color = if (selected) colors.onSelectedControlSurface else colors.inkSecondary,
                fontSize = 9.sp
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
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
    val tileRev = rememberWarmedPaperTileRevision(style)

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
            @Suppress("UNUSED_VARIABLE")
            val rev = tileRev
            PaperSurfaceRenderer.drawPaperBackdrop(
                drawScope = this,
                style = style,
                isDarkContext = false,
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
private fun EnvelopeFontChip(
    spec: VintageFontSpec,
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
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        BasicText(
            text = spec.displayName,
            style = typography.controlLabel.copy(
                fontFamily = spec.bodyFamily,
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
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(preset.primaryInk)
        )
        BasicText(
            text = preset.displayName,
            style = typography.controlLabel.copy(
                color = if (selected) colors.onSelectedControlSurface else colors.inkSecondary
            ),
            maxLines = 1
        )
    }
}
