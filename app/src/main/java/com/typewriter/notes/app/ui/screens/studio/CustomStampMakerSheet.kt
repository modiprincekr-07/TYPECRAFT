package com.typewriter.notes.app.ui.screens.studio

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.typewriter.notes.app.studio.envelope.CustomStampSpec
import com.typewriter.notes.app.studio.envelope.EnvelopeStampStyle
import com.typewriter.notes.app.studio.envelope.ProceduralPostageStamp
import com.typewriter.notes.app.studio.envelope.decodeDownsampledStampBitmap
import com.typewriter.notes.app.ui.theme.TypecraftTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val STAMP_INK_PALETTE: List<Pair<String, Long>> = listOf(
    "Sepia" to 0xFF3E2718L,
    "Crimson" to 0xFF8A2424L,
    "Navy" to 0xFF1D3054L,
    "Forest" to 0xFF234B36L,
    "Charcoal" to 0xFF1F1D1AL
)

/**
 * Dedicated full-screen modal sheet for crafting a custom perforated postage stamp
 * using a safely downsampled gallery photo, custom labels/price/year, ink tinting, and grain.
 */
@Composable
fun CustomStampMakerSheet(
    initialSpec: CustomStampSpec,
    initialBitmap: ImageBitmap?,
    fontFamily: FontFamily,
    onApply: (CustomStampSpec, ImageBitmap?) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var spec by remember(initialSpec) { mutableStateOf(initialSpec) }
    var previewBitmap by remember(initialBitmap) { mutableStateOf(initialBitmap) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val downsampled = withContext(Dispatchers.IO) {
                decodeDownsampledStampBitmap(context, uri, maxDimPx = 256)
            }
            if (downsampled != null) {
                previewBitmap = downsampled
                spec = spec.copy(photoUri = uri.toString())
            }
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
            // Top Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    BasicText(
                        text = "Custom Stamp Maker",
                        style = typography.h2.copy(color = colors.inkPrimary)
                    )
                    BasicText(
                        text = "Pick any photo, set value & vintage ink grain",
                        style = typography.metadata.copy(color = colors.inkMuted)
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
                        .semantics { contentDescription = "Close Custom Stamp Maker" },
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

            // Live Large Stamp Preview Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .background(colors.surfaceInset.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center
            ) {
                ProceduralPostageStamp(
                    stampStyle = EnvelopeStampStyle.CUSTOM,
                    customStamp = spec,
                    customBitmap = previewBitmap,
                    fontFamily = fontFamily,
                    modifier = Modifier
                        .width(126.dp)
                        .height(152.dp)
                        .shadow(12.dp)
                )
            }

            // Controls
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(colors.surfaceElevated)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val pickInteraction = remember { MutableInteractionSource() }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.controlSelectedSurface)
                            .clickable(
                                interactionSource = pickInteraction,
                                indication = null,
                                role = Role.Button,
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = null,
                            tint = colors.onSelectedControlSurface,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        BasicText(
                            text = if (previewBitmap != null) "Change Photo" else "Pick Gallery Photo",
                            style = typography.controlLabel.copy(color = colors.onSelectedControlSurface)
                        )
                    }

                    if (previewBitmap != null) {
                        val clearInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.controlSurface)
                                .clickable(
                                    interactionSource = clearInteraction,
                                    indication = null,
                                    role = Role.Button,
                                    onClick = {
                                        previewBitmap = null
                                        spec = spec.copy(photoUri = null)
                                    }
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Remove photo",
                                tint = colors.inkPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StampMakerInput(
                        label = "Top Label",
                        value = spec.topText,
                        placeholder = "TYPECRAFT POST",
                        onValueChange = { spec = spec.copy(topText = it.take(20)) },
                        modifier = Modifier.weight(1.3f)
                    )
                    StampMakerInput(
                        label = "Value",
                        value = spec.valueText,
                        placeholder = "₹5",
                        onValueChange = { spec = spec.copy(valueText = it.take(6)) },
                        modifier = Modifier.weight(0.7f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StampMakerInput(
                        label = "Bottom Label",
                        value = spec.bottomText,
                        placeholder = "INDIA",
                        onValueChange = { spec = spec.copy(bottomText = it.take(20)) },
                        modifier = Modifier.weight(1.3f)
                    )
                    StampMakerInput(
                        label = "Year",
                        value = spec.yearText,
                        placeholder = "1957",
                        onValueChange = { spec = spec.copy(yearText = it.take(8)) },
                        modifier = Modifier.weight(0.7f)
                    )
                }

                BasicText(
                    text = "INK TINT & VINTAGE GRAIN",
                    style = typography.metadata.copy(color = colors.inkMuted, letterSpacing = 1.1.sp, fontSize = 10.sp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    STAMP_INK_PALETTE.forEach { (name, argb) ->
                        val selected = spec.inkColorArgb == argb
                        val inter = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (selected) colors.controlSelectedSurface else colors.surfaceInset)
                                .then(
                                    if (selected) Modifier.border(1.dp, colors.capsuleAccent, RoundedCornerShape(999.dp)) else Modifier
                                )
                                .clickable(
                                    interactionSource = inter,
                                    indication = null,
                                    role = Role.RadioButton,
                                    onClick = { spec = spec.copy(inkColorArgb = argb) }
                                )
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                            )
                            BasicText(
                                text = name,
                                style = typography.controlLabel.copy(
                                    color = if (selected) colors.onSelectedControlSurface else colors.inkSecondary
                                )
                            )
                        }
                    }

                    val grainInter = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (spec.vintageGrain) colors.controlSelectedSurface else colors.surfaceInset)
                            .then(
                                if (spec.vintageGrain) Modifier.border(1.dp, colors.capsuleAccent, RoundedCornerShape(999.dp)) else Modifier
                            )
                            .clickable(
                                interactionSource = grainInter,
                                indication = null,
                                role = Role.Switch,
                                onClick = { spec = spec.copy(vintageGrain = !spec.vintageGrain) }
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        BasicText(
                            text = if (spec.vintageGrain) "Grain ✓" else "Clean",
                            style = typography.controlLabel.copy(
                                color = if (spec.vintageGrain) colors.onSelectedControlSurface else colors.inkSecondary
                            )
                        )
                    }
                }
            }

            // Apply Footer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surfaceElevated)
                    .border(0.5.dp, colors.hairlineBorder)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val cancelInter = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(0.8f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.controlSurface)
                        .clickable(
                            interactionSource = cancelInter,
                            indication = null,
                            role = Role.Button,
                            onClick = onDismiss
                        )
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText(
                        text = "Cancel",
                        style = typography.controlLabel.copy(color = colors.inkPrimary)
                    )
                }

                val applyInter = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .weight(1.4f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.controlSelectedSurface)
                        .clickable(
                            interactionSource = applyInter,
                            indication = null,
                            role = Role.Button,
                            onClick = { onApply(spec, previewBitmap) }
                        )
                        .padding(vertical = 11.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = colors.onSelectedControlSurface,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    BasicText(
                        text = "Use Stamp",
                        style = typography.controlLabel.copy(color = colors.onSelectedControlSurface)
                    )
                }
            }
        }
    }
}

@Composable
private fun StampMakerInput(
    label: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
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
            style = typography.metadata.copy(fontSize = 9.sp, letterSpacing = 0.9.sp, color = colors.inkMuted)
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
                singleLine = true,
                textStyle = typography.controlLabel.copy(color = colors.inkPrimary),
                cursorBrush = SolidColor(colors.capsuleAccent),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
