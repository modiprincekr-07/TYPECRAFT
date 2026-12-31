package com.typewriter.notes.app.studio.garden

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.res.ResourcesCompat
import com.typewriter.notes.app.R
import com.typewriter.notes.app.studio.paper.PaperStyle
import com.typewriter.notes.app.studio.paper.PaperStyleRegistry
import com.typewriter.notes.app.studio.render.PaperSurfaceRenderer
import com.typewriter.notes.app.studio.typography.VintageTypographyCatalog
import com.typewriter.notes.app.ui.theme.TypecraftColorPalette
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

/**
 * Lightweight, non-blocking procedural Canvas overlay rendering deterministic flora
 * behind/around live typing ink without disrupting mechanical hammer or carriage latency.
 */
@Composable
fun TypeGardenOverlay(
    text: String,
    mode: GardenMode,
    modifier: Modifier = Modifier,
    alphaScale: Float = 0.36f,
    showVineBridges: Boolean = true
) {
    if (mode == GardenMode.OFF) return

    val scene = remember(text, mode) {
        TypeGardenEngine.generateScene(text = text, mode = mode)
    }

    var previousScene by remember(mode) { mutableStateOf(scene) }
    var witheringBlooms by remember(mode) { mutableStateOf<List<BotanicalBloom>>(emptyList()) }
    val witherAnim = remember(mode) { Animatable(0f) }

    LaunchedEffect(scene) {
        val removed = TypeGardenEngine.detectRemovedBlooms(previousScene, scene)
        previousScene = scene
        if (removed.isNotEmpty()) {
            witheringBlooms = removed.takeLast(8)
            witherAnim.snapTo(1f)
            witherAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
            )
            witheringBlooms = emptyList()
        } else if (witheringBlooms.isNotEmpty()) {
            delay(50L)
            witheringBlooms = emptyList()
        }
    }

    val vinePath = remember { Path() }

    Canvas(modifier = modifier.fillMaxSize()) {
        drawTypeGardenScene(
            scene = scene,
            alphaScale = alphaScale,
            showVineBridges = showVineBridges,
            reusablePath = vinePath,
            witheredBlooms = witheringBlooms,
            witherProgress = witherAnim.value
        )
    }
}

/**
 * Shared DrawScope botanical renderer used both live inside [TypeGardenOverlay] and offscreen
 * in [TypeGardenRenderer.renderGardenArtworkBitmap] / [SettingsScreen] swatches.
 */
fun DrawScope.drawTypeGardenScene(
    scene: TypeGardenScene,
    alphaScale: Float = 1.0f,
    showVineBridges: Boolean = true,
    reusablePath: Path = Path(),
    witheredBlooms: List<BotanicalBloom> = emptyList(),
    witherProgress: Float = 0f
) {
    if (scene.mode == GardenMode.OFF) return

    val w = size.width
    val h = size.height
    if (w <= 2f || h <= 2f) return

    val effectiveAlpha = alphaScale.coerceIn(0f, 1f)
    val baseRadiusPx = (minOf(w, h) * 0.021f).coerceIn(3.5f, 19f)
    val maxStemPx = (minOf(w, h) * 0.075f).coerceIn(10f, 68f)

    // Subtle dark vignette glow in Midnight Garden artwork mode
    if (scene.mode == GardenMode.MIDNIGHT_GARDEN && effectiveAlpha > 0.65f) {
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0x284A7385),
                    Color.Transparent
                ),
                center = Offset(w * 0.5f, h * 0.48f),
                radius = maxOf(w, h) * 0.72f
            )
        )
    }

    // Connect same-cluster blooms gently without crossing word/space breaks
    if (showVineBridges && scene.blooms.size >= 2) {
        reusablePath.reset()
        var lastBloom: BotanicalBloom? = null
        val bridgeAlpha = (if (scene.mode == GardenMode.BOTANICAL) 0.52f else 0.28f) * effectiveAlpha
        val stemStrokeWidth = (baseRadiusPx * 0.14f).coerceIn(0.8f, 2.2f)

        for (i in scene.blooms.indices) {
            val cur = scene.blooms[i]
            val prev = lastBloom
            if (prev != null && prev.clusterIndex == cur.clusterIndex && prev.rowIndex == cur.rowIndex) {
                val p1x = prev.normalizedX * w
                val p1y = prev.normalizedY * h + maxStemPx * prev.stemHeightFactor * 0.28f
                val p2x = cur.normalizedX * w
                val p2y = cur.normalizedY * h + maxStemPx * cur.stemHeightFactor * 0.28f
                val midX = (p1x + p2x) * 0.5f
                val sagY = maxOf(p1y, p2y) + baseRadiusPx * 0.45f
                reusablePath.reset()
                reusablePath.moveTo(p1x, p1y)
                reusablePath.quadraticTo(midX, sagY, p2x, p2y)
                drawPath(
                    path = reusablePath,
                    color = Color(cur.stemColorArgb).copy(alpha = bridgeAlpha),
                    style = Stroke(width = stemStrokeWidth, cap = StrokeCap.Round)
                )
            }
            lastBloom = cur
        }
    }

    for (i in scene.blooms.indices) {
        drawSingleBloom(
            bloom = scene.blooms[i],
            canvasWidth = w,
            canvasHeight = h,
            baseRadiusPx = baseRadiusPx,
            maxStemPx = maxStemPx,
            alphaScale = effectiveAlpha,
            reusablePath = reusablePath,
            witherFactor = 1f
        )
    }

    if (witherProgress > 0.02f && witheredBlooms.isNotEmpty()) {
        for (i in witheredBlooms.indices) {
            drawSingleBloom(
                bloom = witheredBlooms[i],
                canvasWidth = w,
                canvasHeight = h,
                baseRadiusPx = baseRadiusPx,
                maxStemPx = maxStemPx,
                alphaScale = effectiveAlpha * witherProgress,
                reusablePath = reusablePath,
                witherFactor = 0.45f + 0.55f * witherProgress
            )
        }
    }
}

private fun DrawScope.drawSingleBloom(
    bloom: BotanicalBloom,
    canvasWidth: Float,
    canvasHeight: Float,
    baseRadiusPx: Float,
    maxStemPx: Float,
    alphaScale: Float,
    reusablePath: Path,
    witherFactor: Float
) {
    val headX = bloom.normalizedX * canvasWidth
    val headY = bloom.normalizedY * canvasHeight
    val stemLen = maxStemPx * bloom.stemHeightFactor * witherFactor
    val leanOffsetX = sin(bloom.stemLeanRad) * stemLen * 0.65f
    val rootX = (headX - leanOffsetX).coerceIn(2f, canvasWidth - 2f)
    val rootY = (headY + stemLen).coerceIn(2f, canvasHeight - 2f)

    val stemColor = Color(bloom.stemColorArgb).copy(alpha = 0.84f * alphaScale)
    val petalColor = Color(bloom.petalColorArgb).copy(alpha = 0.90f * alphaScale)
    val highlightColor = Color(bloom.petalHighlightArgb).copy(alpha = 0.72f * alphaScale)
    val centerColor = Color(bloom.centerColorArgb).copy(alpha = 0.95f * alphaScale)
    val stemWidth = (baseRadiusPx * 0.16f).coerceIn(0.9f, 2.5f)

    // 1. Stem curve
    reusablePath.reset()
    val ctrlX = (headX + rootX) * 0.5f + bloom.leafSide * stemLen * 0.14f
    val ctrlY = (headY + rootY) * 0.5f
    reusablePath.moveTo(rootX, rootY)
    reusablePath.quadraticTo(ctrlX, ctrlY, headX, headY)
    drawPath(
        path = reusablePath,
        color = stemColor,
        style = Stroke(width = stemWidth, cap = StrokeCap.Round)
    )

    // 2. Small stem leaf
    val leafX = (headX + rootX) * 0.5f + bloom.leafSide * (baseRadiusPx * 0.25f)
    val leafY = (headY + rootY) * 0.55f
    rotate(degrees = bloom.leafSide * 34f, pivot = Offset(leafX, leafY)) {
        drawOval(
            color = stemColor,
            topLeft = Offset(leafX - baseRadiusPx * 0.44f, leafY - baseRadiusPx * 0.18f),
            size = Size(baseRadiusPx * 0.88f, baseRadiusPx * 0.36f)
        )
    }

    val radius = baseRadiusPx * bloom.petalScale * witherFactor

    // 3. Soft halo glow for Midnight Garden
    bloom.glowColorArgb?.let { glowArgb ->
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(glowArgb).copy(alpha = 0.55f * alphaScale), Color.Transparent),
                center = Offset(headX, headY),
                radius = radius * 2.15f
            ),
            radius = radius * 2.15f,
            center = Offset(headX, headY)
        )
    }

    // 4. Species-specific procedural petals
    when (bloom.species) {
        FlowerSpecies.ROSE -> {
            val count = bloom.petalCount
            for (p in 0 until count) {
                val angle = bloom.petalRotationDeg + (360f / count) * p
                val rad = Math.toRadians(angle.toDouble())
                val offsetDist = radius * 0.38f
                val px = headX + (cos(rad) * offsetDist).toFloat()
                val py = headY + (sin(rad) * offsetDist).toFloat()
                rotate(degrees = angle, pivot = Offset(px, py)) {
                    drawOval(
                        color = if (p % 2 == 0) petalColor else highlightColor,
                        topLeft = Offset(px - radius * 0.48f, py - radius * 0.36f),
                        size = Size(radius * 0.96f, radius * 0.72f)
                    )
                }
            }
            drawCircle(
                color = petalColor,
                radius = radius * 0.42f,
                center = Offset(headX, headY)
            )
            drawCircle(
                color = centerColor,
                radius = radius * 0.22f,
                center = Offset(headX, headY)
            )
        }

        FlowerSpecies.DAISY -> {
            val count = bloom.petalCount
            for (p in 0 until count) {
                val angle = bloom.petalRotationDeg + (360f / count) * p
                rotate(degrees = angle, pivot = Offset(headX, headY)) {
                    drawOval(
                        color = if (p % 2 == 0) petalColor else highlightColor,
                        topLeft = Offset(headX + radius * 0.16f, headY - radius * 0.20f),
                        size = Size(radius * 0.78f, radius * 0.40f)
                    )
                }
            }
            drawCircle(
                color = centerColor,
                radius = radius * 0.30f,
                center = Offset(headX, headY)
            )
        }

        FlowerSpecies.TULIP -> {
            rotate(degrees = bloom.stemLeanRad * 28f, pivot = Offset(headX, headY)) {
                drawOval(
                    color = highlightColor,
                    topLeft = Offset(headX - radius * 0.34f, headY - radius * 0.65f),
                    size = Size(radius * 0.68f, radius * 0.92f)
                )
                rotate(degrees = -22f, pivot = Offset(headX, headY)) {
                    drawOval(
                        color = petalColor,
                        topLeft = Offset(headX - radius * 0.42f, headY - radius * 0.54f),
                        size = Size(radius * 0.56f, radius * 0.80f)
                    )
                }
                rotate(degrees = 22f, pivot = Offset(headX, headY)) {
                    drawOval(
                        color = petalColor,
                        topLeft = Offset(headX - radius * 0.14f, headY - radius * 0.54f),
                        size = Size(radius * 0.56f, radius * 0.80f)
                    )
                }
            }
        }

        FlowerSpecies.LAVENDER -> {
            for (step in 0 until 4) {
                val offsetY = -step * (radius * 0.34f)
                val dotRadius = radius * (0.28f - step * 0.03f)
                val sideOffset = if (step % 2 == 0) -radius * 0.16f else radius * 0.16f
                drawOval(
                    color = if (step % 2 == 0) petalColor else highlightColor,
                    topLeft = Offset(headX + sideOffset - dotRadius, headY + offsetY - dotRadius),
                    size = Size(dotRadius * 2f, dotRadius * 2.4f)
                )
            }
        }

        FlowerSpecies.FERN_LEAF -> {
            for (step in 0 until 3) {
                val yOff = -step * (radius * 0.36f)
                val span = radius * (0.58f - step * 0.10f)
                rotate(degrees = -38f, pivot = Offset(headX, headY + yOff)) {
                    drawOval(
                        color = petalColor,
                        topLeft = Offset(headX - span, headY + yOff - radius * 0.15f),
                        size = Size(span, radius * 0.30f)
                    )
                }
                rotate(degrees = 38f, pivot = Offset(headX, headY + yOff)) {
                    drawOval(
                        color = highlightColor,
                        topLeft = Offset(headX, headY + yOff - radius * 0.15f),
                        size = Size(span, radius * 0.30f)
                    )
                }
            }
        }

        FlowerSpecies.BOTANICAL_BUD -> {
            rotate(degrees = bloom.stemLeanRad * 20f, pivot = Offset(headX, headY)) {
                drawOval(
                    color = petalColor,
                    topLeft = Offset(headX - radius * 0.28f, headY - radius * 0.62f),
                    size = Size(radius * 0.56f, radius * 0.78f)
                )
                drawCircle(
                    color = centerColor,
                    radius = radius * 0.16f,
                    center = Offset(headX, headY - radius * 0.28f)
                )
            }
        }
    }
}

/**
 * Offscreen artwork PNG renderer combining procedural [PaperSurfaceRenderer] paper texture
 * with [TypeGardenEngine] botanical flora and optional minimal manuscript caption.
 */
object TypeGardenRenderer {

    private const val ARTWORK_WIDTH_PX = 1080
    private const val ARTWORK_HEIGHT_PX = 1350

    /**
     * Resolves the paper surface for Type Garden artwork/preview, ensuring Midnight Garden
     * always uses dark stock even under light themes and Vintage Garden defaults to cream stock.
     */
    fun resolveGardenPaperStyle(
        mode: GardenMode,
        paperStyleId: String?,
        palette: TypecraftColorPalette
    ): PaperStyle = when {
        mode == GardenMode.MIDNIGHT_GARDEN -> PaperStyleRegistry.distressedParchment
        paperStyleId != null -> PaperStyleRegistry.resolveById(paperStyleId, palette)
        mode == GardenMode.VINTAGE_GARDEN -> PaperStyleRegistry.foldedLetter
        else -> PaperStyleRegistry.resolveById(null, palette)
    }

    fun renderGardenArtworkBitmap(
        context: Context,
        text: String,
        title: String,
        mode: GardenMode,
        paperStyleId: String?,
        palette: TypecraftColorPalette,
        includeTextCaption: Boolean = true
    ): Bitmap {
        val w = ARTWORK_WIDTH_PX
        val h = ARTWORK_HEIGHT_PX

        val activeMode = if (mode == GardenMode.OFF) GardenMode.ROSE_GARDEN else mode
        val paperStyle = resolveGardenPaperStyle(activeMode, paperStyleId, palette)
        val isDarkPaper = activeMode == GardenMode.MIDNIGHT_GARDEN
        val scene = TypeGardenEngine.generateScene(text = text, mode = activeMode)

        val imageBitmap = ImageBitmap(w, h)
        val composeCanvas = androidx.compose.ui.graphics.Canvas(imageBitmap)
        val drawScope = CanvasDrawScope()

        drawScope.draw(
            density = Density(2f, 1f),
            layoutDirection = LayoutDirection.Ltr,
            canvas = composeCanvas,
            size = Size(w.toFloat(), h.toFloat())
        ) {
            PaperSurfaceRenderer.drawPaperBackdrop(
                drawScope = this,
                style = paperStyle,
                isDarkContext = isDarkPaper,
                showRuledLines = paperStyle.ruledLinesEnabled,
                showGrain = true,
                grainSeed = 1984
            )
            if (isDarkPaper) {
                drawRect(color = Color(0xFF13161E).copy(alpha = 0.84f))
            }
            // Render lush top botanical field
            drawTypeGardenScene(
                scene = scene,
                alphaScale = 0.94f,
                showVineBridges = true
            )
        }

        val bitmap = imageBitmap.asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(bitmap)

        val inkColorArgb = if (isDarkPaper) {
            0xFFEBE2D2.toInt()
        } else {
            VintageTypographyCatalog.defaultPaperInk.primaryInk.toArgb()
        }
        val mutedInkArgb = if (isDarkPaper) {
            0xFFA89F91.toInt()
        } else {
            VintageTypographyCatalog.defaultPaperInk.mutedInk.toArgb()
        }

        // Subtle botanical frame border
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedInkArgb
            alpha = 110
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        val inset = w * 0.048f
        canvas.drawRect(inset, inset, w - inset, h - inset, borderPaint)

        val courier = runCatching { ResourcesCompat.getFont(context, R.font.courier_prime_regular) }
            .getOrNull() ?: Typeface.MONOSPACE
        val specialElite = runCatching { ResourcesCompat.getFont(context, R.font.special_elite_regular) }
            .getOrNull() ?: courier

        if (includeTextCaption && (title.isNotBlank() || text.isNotBlank())) {
            val cardTop = h * 0.69f
            val cardBottom = h - inset - 54f
            val cardLeft = inset + 36f
            val cardRight = w - inset - 36f

            val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDarkPaper) 0xFF171A24.toInt() else paperStyle.paperPrimary.toArgb()
                alpha = 216
                style = Paint.Style.FILL
            }
            canvas.drawRect(cardLeft, cardTop, cardRight, cardBottom, scrimPaint)

            val contentWidth = (cardRight - cardLeft - 48f).toInt().coerceAtLeast(120)
            var cursorY = cardTop + 26f

            if (title.isNotBlank()) {
                val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = inkColorArgb
                    textSize = 36f
                    typeface = specialElite
                }
                val titleLayout = StaticLayout.Builder
                    .obtain(title.trim(), 0, title.trim().length, titlePaint, contentWidth)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .build()
                canvas.save()
                canvas.translate(cardLeft + 24f, cursorY)
                titleLayout.draw(canvas)
                canvas.restore()
                cursorY += titleLayout.height + 14f
            }

            val snippet = text.trim().take(240)
            if (snippet.isNotEmpty()) {
                val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = inkColorArgb
                    textSize = 24f
                    typeface = courier
                }
                val bodyLayout = StaticLayout.Builder
                    .obtain(snippet, 0, snippet.length, bodyPaint, contentWidth)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .setLineSpacing(0f, 1.32f)
                    .build()
                canvas.save()
                canvas.clipRect(cardLeft + 20f, cursorY, cardRight - 20f, cardBottom - 16f)
                canvas.translate(cardLeft + 24f, cursorY)
                bodyLayout.draw(canvas)
                canvas.restore()
            }
        }

        // Subtle signature stamp
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedInkArgb
            alpha = 185
            textSize = 20f
            letterSpacing = 0.08f
            typeface = courier
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            "TYPE GARDEN · ${activeMode.displayName.uppercase()} · TYPEWRITER NOTES",
            w * 0.5f,
            h - inset - 22f,
            footerPaint
        )

        return bitmap
    }
}
