package com.typewriter.notes.app.ui.screens.studio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.typewriter.notes.app.studio.productivity.SignaturePoint
import com.typewriter.notes.app.studio.productivity.SignatureStorage
import com.typewriter.notes.app.studio.productivity.SignatureStroke
import com.typewriter.notes.app.ui.theme.TypecraftTheme

/**
 * Compact vintage fountain-pen signature pad saving normalized vector strokes & PNG stamp
 * locally in `filesDir/signatures/` for optional stamping on Story Cards, PDFs, and Envelopes.
 */
@Composable
fun SignaturePadSheet(
    onSignatureSaved: (hasSignature: Boolean) -> Unit = {},
    onDismiss: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val context = LocalContext.current

    val initialStrokes = remember(context) { SignatureStorage.loadStrokes(context) }
    val strokes = remember { mutableStateListOf<SignatureStroke>().apply { addAll(initialStrokes) } }
    val activeStrokePoints = remember { mutableStateListOf<SignaturePoint>() }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val reusablePath = remember { Path() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(colors.surfaceElevated)
                .border(0.8.dp, colors.hairlineBorder, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    BasicText(
                        text = "HANDWRITTEN SIGNATURE",
                        style = typography.controlLabel.copy(color = colors.capsuleAccent)
                    )
                    BasicText(
                        text = "Draw with finger or stylus to stamp on cards & letters",
                        style = typography.metadata.copy(color = colors.inkSecondary)
                    )
                }

                val closeInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(colors.controlSurface)
                        .clickable(
                            interactionSource = closeInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = onDismiss
                        )
                        .semantics { contentDescription = "Close signature pad" },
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

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.paperSheetPrimary)
                    .border(1.dp, colors.hairlineBorder, RoundedCornerShape(12.dp))
                    .onSizeChanged { canvasSize = it }
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                val w = canvasSize.width.toFloat().coerceAtLeast(1f)
                                val h = canvasSize.height.toFloat().coerceAtLeast(1f)
                                activeStrokePoints.clear()
                                activeStrokePoints.add(
                                    SignaturePoint(
                                        x = (offset.x / w).coerceIn(0f, 1f),
                                        y = (offset.y / h).coerceIn(0f, 1f)
                                    )
                                )
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val w = canvasSize.width.toFloat().coerceAtLeast(1f)
                                val h = canvasSize.height.toFloat().coerceAtLeast(1f)
                                activeStrokePoints.add(
                                    SignaturePoint(
                                        x = (change.position.x / w).coerceIn(0f, 1f),
                                        y = (change.position.y / h).coerceIn(0f, 1f)
                                    )
                                )
                            },
                            onDragEnd = {
                                if (activeStrokePoints.isNotEmpty()) {
                                    strokes.add(SignatureStroke(activeStrokePoints.toList()))
                                    activeStrokePoints.clear()
                                }
                            },
                            onDragCancel = {
                                activeStrokePoints.clear()
                            }
                        )
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    // Signature baseline rule
                    val ruleY = h * 0.76f
                    drawLine(
                        color = colors.paperInkMuted.copy(alpha = 0.35f),
                        start = Offset(w * 0.08f, ruleY),
                        end = Offset(w * 0.92f, ruleY),
                        strokeWidth = 1.5f
                    )

                    val inkColor = colors.paperInkPrimary
                    val strokeStyle = Stroke(
                        width = 3.6.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )

                    fun drawStroke(pts: List<SignaturePoint>) {
                        if (pts.isEmpty()) return
                        if (pts.size == 1) {
                            drawCircle(
                                color = inkColor,
                                radius = strokeStyle.width * 0.55f,
                                center = Offset(pts[0].x * w, pts[0].y * h)
                            )
                            return
                        }
                        reusablePath.reset()
                        reusablePath.moveTo(pts[0].x * w, pts[0].y * h)
                        for (i in 1 until pts.size) {
                            val prev = pts[i - 1]
                            val cur = pts[i]
                            val prevX = prev.x * w
                            val prevY = prev.y * h
                            val midX = (prevX + cur.x * w) * 0.5f
                            val midY = (prevY + cur.y * h) * 0.5f
                            reusablePath.quadraticTo(prevX, prevY, midX, midY)
                        }
                        reusablePath.lineTo(pts.last().x * w, pts.last().y * h)
                        drawPath(path = reusablePath, color = inkColor, style = strokeStyle)
                    }

                    strokes.forEach { drawStroke(it.points) }
                    if (activeStrokePoints.isNotEmpty()) {
                        drawStroke(activeStrokePoints)
                    }
                }

                if (strokes.isEmpty() && activeStrokePoints.isEmpty()) {
                    BasicText(
                        text = "Sign above the line",
                        style = typography.metadata.copy(color = colors.paperInkMuted),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 14.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val undoInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(colors.controlSurface)
                        .clickable(
                            interactionSource = undoInteraction,
                            indication = null,
                            enabled = strokes.isNotEmpty(),
                            role = Role.Button,
                            onClick = {
                                if (strokes.isNotEmpty()) {
                                    strokes.removeAt(strokes.lastIndex)
                                }
                            }
                        )
                        .semantics { contentDescription = "Undo last signature stroke" }
                        .padding(horizontal = 11.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = null,
                        tint = if (strokes.isNotEmpty()) colors.onControlSurface else colors.inkMuted,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    BasicText(
                        text = "Undo",
                        style = typography.controlLabel.copy(
                            color = if (strokes.isNotEmpty()) colors.onControlSurface else colors.inkMuted
                        )
                    )
                }

                val clearInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(colors.controlSurface)
                        .clickable(
                            interactionSource = clearInteraction,
                            indication = null,
                            enabled = strokes.isNotEmpty(),
                            role = Role.Button,
                            onClick = {
                                strokes.clear()
                                activeStrokePoints.clear()
                            }
                        )
                        .semantics { contentDescription = "Clear signature" }
                        .padding(horizontal = 11.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = if (strokes.isNotEmpty()) colors.dangerInk else colors.inkMuted,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    BasicText(
                        text = "Clear",
                        style = typography.controlLabel.copy(
                            color = if (strokes.isNotEmpty()) colors.dangerInk else colors.inkMuted
                        )
                    )
                }

                val saveInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(colors.controlSelectedSurface)
                        .clickable(
                            interactionSource = saveInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = {
                                val list = strokes.toList()
                                if (list.isEmpty()) {
                                    SignatureStorage.clearSignature(context)
                                    onSignatureSaved(false)
                                } else {
                                    SignatureStorage.saveSignature(
                                        context = context,
                                        strokes = list,
                                        inkColorArgb = colors.paperInkPrimary.toArgb()
                                    )
                                    onSignatureSaved(true)
                                }
                                onDismiss()
                            }
                        )
                        .semantics { contentDescription = "Save signature" }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = colors.onSelectedControlSurface,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    BasicText(
                        text = if (strokes.isEmpty()) "Clear & Close" else "Save Signature",
                        style = typography.controlLabel.copy(color = colors.onSelectedControlSurface)
                    )
                }
            }
        }
    }
}
