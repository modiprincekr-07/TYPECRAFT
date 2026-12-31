package com.typewriter.notes.app.studio.render

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.PathEffect
import android.graphics.DashPathEffect
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.typewriter.notes.app.engine.editor.RichDocumentData
import com.typewriter.notes.app.studio.paper.PaperPatternType
import com.typewriter.notes.app.studio.paper.PaperStyle
import com.typewriter.notes.app.studio.typography.InkColorPreset
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Target surface destinations supported by [PaperSurfaceRenderer]
 * (Screen preview, PNG Story Card Creator, and Print/PDF Studio).
 */
sealed interface RenderOutputTarget {
    data object ScreenPreview : RenderOutputTarget
    data class PngStoryCard(val widthPx: Int, val heightPx: Int) : RenderOutputTarget
    data class PdfPage(val pageWidthPt: Int = 595, val pageHeightPt: Int = 842, val dpi: Int = 150) : RenderOutputTarget
}

/**
 * Immutable visual specification pairing a procedural [PaperStyle] with an [InkColorPreset].
 */
@Immutable
data class PaperRenderSpec(
    val paperStyle: PaperStyle,
    val inkPreset: InkColorPreset,
    val showRuledLines: Boolean = paperStyle.ruledLinesEnabled,
    val showPaperGrain: Boolean = true,
    val grainSeed: Int = 1957,
    val isDarkContext: Boolean = true
)

/**
 * Renderer-ready immutable snapshot of a note decoupled from Room/Compose UI state.
 */
@Immutable
data class PrintableNoteDocument(
    val title: String,
    val subtitle: String,
    val body: RichDocumentData,
    val timestampText: String = "",
    val categoryName: String? = null,
    val labels: List<String> = emptyList()
)

/**
 * Thread-safe LRU cache holding seamless procedural material tiles (256x256 ARGB_8888)
 * generated purely in Kotlin code. Lazy-initialized so JVM unit tests never instantiate Android Bitmaps.
 */
internal object PaperTextureCache {
    private const val TILE_SIZE_PX = 256
    private const val MAX_CACHED_TILES = 12

    private val tileCache: LruCache<PaperPatternType, Bitmap> by lazy {
        object : LruCache<PaperPatternType, Bitmap>(MAX_CACHED_TILES) {}
    }

    fun peekTile(patternType: PaperPatternType): Bitmap? = tileCache.get(patternType)

    fun getOrCreateTile(patternType: PaperPatternType): Bitmap {
        tileCache.get(patternType)?.let { existing ->
            if (!existing.isRecycled) return existing
        }
        val generated = generateSeamlessTile(patternType, TILE_SIZE_PX)
        synchronized(this) {
            tileCache.get(patternType)?.let { existing ->
                if (!existing.isRecycled) {
                    generated.recycle()
                    return existing
                }
            }
            tileCache.put(patternType, generated)
        }
        return generated
    }

    private fun generateSeamlessTile(patternType: PaperPatternType, size: Int): Bitmap {
        val pixels = IntArray(size * size)
        when (patternType) {
            PaperPatternType.STAMP_STITCHED -> fillStampStitchedTile(pixels, size)
            PaperPatternType.LINEN_WEAVE -> fillLinenWeaveTile(pixels, size)
            PaperPatternType.GRID_NOTEBOOK -> fillGridNotebookTile(pixels, size)
            PaperPatternType.RULED_TEXTURED -> fillRuledTexturedTile(pixels, size)
            PaperPatternType.FOLDED_LETTER -> fillFoldedLetterTile(pixels, size)
            PaperPatternType.POSTAGE_DARK_EDGE -> fillPostageDarkEdgeTile(pixels, size)
            PaperPatternType.COLLAGE_JOURNAL -> fillCollageJournalTile(pixels, size)
            PaperPatternType.DISTRESSED_PARCHMENT -> fillDistressedParchmentTile(pixels, size)
        }

        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(pixels, 0, size, 0, 0, size, size)

        // Overlay seamless wrapped organic fibers & subtle micro-creases via Android Canvas
        val canvas = Canvas(bitmap)
        drawWrappedTileFibers(canvas, size, patternType)
        return bitmap
    }

    private fun fillStampStitchedTile(pixels: IntArray, size: Int) {
        // Warm kraft/tan fibrous paper (#D8B888 - #C59B62) with directional horizontal grain
        for (y in 0 until size) {
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val v = y.toFloat() / size
                val blotch = periodicFbm(u, v, baseX = 4, baseY = 4, octaves = 3, seed = 101)
                val dirGrain = periodicValueNoise(u * 4f, v * 16f, 4, 16, 131) * 0.6f +
                    periodicValueNoise(u * 8f, v * 32f, 8, 32, 149) * 0.4f
                val fineTooth = hashFloat(x, y, 173) - 0.5f

                val baseMix = (blotch * 0.65f + dirGrain * 0.35f).coerceIn(0f, 1f)
                // #D8B888 (216,184,136) <-> #C59B62 (197,155,98)
                val r = (197f + baseMix * 21f + fineTooth * 12f).roundToInt().coerceIn(0, 255)
                val g = (155f + baseMix * 30f + fineTooth * 10f).roundToInt().coerceIn(0, 255)
                val b = (98f + baseMix * 38f + fineTooth * 9f).roundToInt().coerceIn(0, 255)
                pixels[y * size + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
    }

    private fun fillLinenWeaveTile(pixels: IntArray, size: Int) {
        // Crisp crisscross warp-and-weft burlap/linen (#D6CBB8 - #C2B49C) with 8px thread pitch
        val pitch = 8
        for (y in 0 until size) {
            val ty = y / pitch
            val ly = y % pitch
            val weftDist = abs(ly - pitch * 0.5f + 0.5f) / (pitch * 0.5f)
            val weftProfile = sqrt((1f - weftDist * weftDist).coerceAtLeast(0.05f))
            val weftYarnTone = (hashFloat(ty, 17, 211) - 0.5f) * 14f

            for (x in 0 until size) {
                val tx = x / pitch
                val lx = x % pitch
                val warpDist = abs(lx - pitch * 0.5f + 0.5f) / (pitch * 0.5f)
                val warpProfile = sqrt((1f - warpDist * warpDist).coerceAtLeast(0.05f))
                val warpYarnTone = (hashFloat(tx, 31, 223) - 0.5f) * 16f

                val warpOnTop = ((tx + ty) and 1) == 0
                val primaryProfile = if (warpOnTop) warpProfile else weftProfile
                val crossProfile = if (warpOnTop) weftProfile else warpProfile

                // Crevice occlusion where thread passes under crossing yarn
                val underDip = if (warpOnTop) {
                    (1f - abs(ly - pitch * 0.5f) / (pitch * 0.5f)).coerceIn(0f, 1f) * 0.14f
                } else {
                    (1f - abs(lx - pitch * 0.5f) / (pitch * 0.5f)).coerceIn(0f, 1f) * 0.14f
                }

                // Subtle twisted-yarn twist micro-texture + broad oatmeal mottling
                val twistNoise = if (warpOnTop) {
                    sin((y * 0.9f + tx * 1.3f).toDouble()).toFloat() * 0.04f
                } else {
                    sin((x * 0.9f + ty * 1.3f).toDouble()).toFloat() * 0.04f
                }
                val speckle = (hashFloat(x, y, 251) - 0.5f) * 11f
                val band = (periodicValueNoise(x.toFloat() / size, y.toFloat() / size, 4, 2, 277) - 0.5f) * 10f

                val shade = (0.80f + primaryProfile * 0.25f - underDip + (1f - crossProfile) * 0.03f + twistNoise)
                    .coerceIn(0.68f, 1.10f)
                val yarnOffset = (if (warpOnTop) warpYarnTone else weftYarnTone) + band + speckle

                // Base oatmeal #CEC0AA (206, 192, 170)
                val r = (206f * shade + yarnOffset).roundToInt().coerceIn(0, 255)
                val g = (192f * shade + yarnOffset * 0.94f).roundToInt().coerceIn(0, 255)
                val b = (170f * shade + yarnOffset * 0.86f).roundToInt().coerceIn(0, 255)
                pixels[y * size + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
    }

    private fun fillGridNotebookTile(pixels: IntArray, size: Int) {
        // Clean warm ivory/cream (#F6F2E4) with subtle fine matte grain
        for (y in 0 until size) {
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val v = y.toFloat() / size
                val soft = periodicFbm(u, v, baseX = 4, baseY = 4, octaves = 2, seed = 307) - 0.5f
                val tooth = hashFloat(x, y, 313) - 0.5f
                val delta = soft * 7f + tooth * 5.5f
                val r = (246f + delta).roundToInt().coerceIn(0, 255)
                val g = (242f + delta * 0.95f).roundToInt().coerceIn(0, 255)
                val b = (228f + delta * 0.90f).roundToInt().coerceIn(0, 255)
                pixels[y * size + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
    }

    private fun fillRuledTexturedTile(pixels: IntArray, size: Int) {
        // Soft pale cream (#F4EEDB) with horizontal pressed-fiber embossed cotton tooth
        val heightField = FloatArray(size * size)
        for (y in 0 until size) {
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                // Horizontally elongated cotton fiber ridges
                val ridge1 = periodicValueNoise(u, v, 8, 32, 401) * 0.55f
                val ridge2 = periodicValueNoise(u, v, 16, 64, 419) * 0.30f
                val fineTooth = hashFloat(x, y, 433) * 0.15f
                heightField[y * size + x] = ridge1 + ridge2 + fineTooth
            }
        }

        for (y in 0 until size) {
            val yUp = (y - 1 + size) % size
            val yDown = (y + 1) % size
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val hUp = heightField[yUp * size + x]
                val hDown = heightField[yDown * size + x]
                // Light-top / shadow-bottom directional emboss
                val emboss = (hUp - hDown) * 26f
                val softPulp = (periodicValueNoise(u, v, 4, 4, 449) - 0.5f) * 9f
                val micro = (hashFloat(x, y, 461) - 0.5f) * 4.5f

                val delta = emboss + softPulp + micro
                val r = (244f + delta).roundToInt().coerceIn(0, 255)
                val g = (238f + delta * 0.96f).roundToInt().coerceIn(0, 255)
                val b = (219f + delta * 0.88f).roundToInt().coerceIn(0, 255)
                pixels[y * size + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
    }

    private fun fillFoldedLetterTile(pixels: IntArray, size: Int) {
        // Aged warm parchment (#EFE3C8 - #DFCEAE) with subtle organic pulp variation
        for (y in 0 until size) {
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val mottling = periodicFbm(u, v, baseX = 4, baseY = 4, octaves = 3, seed = 503)
                val grain = hashFloat(x, y, 521) - 0.5f
                val r = (223f + mottling * 17f + grain * 8f).roundToInt().coerceIn(0, 255)
                val g = (206f + mottling * 22f + grain * 7.5f).roundToInt().coerceIn(0, 255)
                val b = (174f + mottling * 26f + grain * 7f).roundToInt().coerceIn(0, 255)
                pixels[y * size + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
    }

    private fun fillPostageDarkEdgeTile(pixels: IntArray, size: Int) {
        // Mottled taupe/kraft parchment (#D7C2A3 - #BDA382) with cloudy watercolor blotches
        for (y in 0 until size) {
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val warpX = u + (periodicValueNoise(u, v, 4, 4, 601) - 0.5f) * 0.14f
                val warpY = v + (periodicValueNoise(u, v, 4, 4, 617) - 0.5f) * 0.14f
                val cloud = periodicFbm((warpX + 1f) % 1f, (warpY + 1f) % 1f, baseX = 4, baseY = 4, octaves = 3, seed = 631)
                // Subtle watercolor tide ring accentuation around mid-contour
                val ring = (1f - abs(cloud - 0.52f) * 5.2f).coerceIn(0f, 1f) * 0.16f
                val fine = hashFloat(x, y, 647) - 0.5f

                val mix = (cloud - ring).coerceIn(0f, 1f)
                val r = (189f + mix * 26f + fine * 9f).roundToInt().coerceIn(0, 255)
                val g = (163f + mix * 31f + fine * 8.5f).roundToInt().coerceIn(0, 255)
                val b = (130f + mix * 33f + fine * 8f).roundToInt().coerceIn(0, 255)
                pixels[y * size + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
    }

    private fun fillCollageJournalTile(pixels: IntArray, size: Int) {
        // Bright warm ivory watercolor center (#F3EFE2) with fine organic cold-press dimpled grain
        val height = FloatArray(size * size)
        for (y in 0 until size) {
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                // Cold-press watercolor dimple pattern
                val dimple = periodicValueNoise(u, v, 32, 32, 701) * 0.6f +
                    periodicValueNoise(u, v, 64, 64, 719) * 0.4f
                height[y * size + x] = dimple
            }
        }

        for (y in 0 until size) {
            val yUp = (y - 1 + size) % size
            val yDown = (y + 1) % size
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val xLeft = (x - 1 + size) % size
                val xRight = (x + 1) % size
                val u = x.toFloat() / size
                val gx = height[y * size + xLeft] - height[y * size + xRight]
                val gy = height[yUp * size + x] - height[yDown * size + x]
                val dimpleRelief = (gx + gy) * 14f
                val wash = (periodicValueNoise(u, v, 4, 4, 733) - 0.5f) * 6f
                val fine = (hashFloat(x, y, 751) - 0.5f) * 4f
                val delta = dimpleRelief + wash + fine

                val r = (243f + delta).roundToInt().coerceIn(0, 255)
                val g = (239f + delta * 0.98f).roundToInt().coerceIn(0, 255)
                val b = (226f + delta * 0.94f).roundToInt().coerceIn(0, 255)
                pixels[y * size + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
    }

    private fun fillDistressedParchmentTile(pixels: IntArray, size: Int) {
        // Warm dusty parchment (#E2D7BE - #CBB896) with dense fine grit and antique mottling
        for (y in 0 until size) {
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val fbm = periodicFbm(u, v, baseX = 4, baseY = 4, octaves = 4, seed = 809)
                val grit = hashFloat(x, y, 823)
                val gritDelta = when {
                    grit < 0.045f -> -18f
                    grit > 0.965f -> 11f
                    else -> (grit - 0.5f) * 13f
                }

                val r = (203f + fbm * 23f + gritDelta).roundToInt().coerceIn(0, 255)
                val g = (184f + fbm * 31f + gritDelta * 0.92f).roundToInt().coerceIn(0, 255)
                val b = (150f + fbm * 40f + gritDelta * 0.84f).roundToInt().coerceIn(0, 255)
                pixels[y * size + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
    }

    private fun drawWrappedTileFibers(canvas: Canvas, size: Int, patternType: PaperPatternType) {
        val (fiberCount, darkColor, lightColor, minLen, maxLen, angleSpread, directionalBias) = when (patternType) {
            PaperPatternType.STAMP_STITCHED -> FiberSpec(220, 0x3A6E471E, 0x38F2D6AC, 8f, 24f, 0.36f, true)
            PaperPatternType.LINEN_WEAVE -> FiberSpec(90, 0x266B5B45, 0x2CF4ECE0, 5f, 13f, PI.toFloat(), false)
            PaperPatternType.GRID_NOTEBOOK -> FiberSpec(36, 0x106B6251, 0x16FFFFFF, 5f, 12f, PI.toFloat(), false)
            PaperPatternType.RULED_TEXTURED -> FiberSpec(110, 0x1C6B5C44, 0x26FFFCF2, 8f, 20f, 0.22f, true)
            PaperPatternType.FOLDED_LETTER -> FiberSpec(135, 0x2A6C5232, 0x28FFF7E5, 7f, 19f, PI.toFloat(), false)
            PaperPatternType.POSTAGE_DARK_EDGE -> FiberSpec(120, 0x265C462C, 0x22FAEAD2, 6f, 16f, PI.toFloat(), false)
            PaperPatternType.COLLAGE_JOURNAL -> FiberSpec(55, 0x14655C4C, 0x1CFFFFFF, 6f, 14f, PI.toFloat(), false)
            PaperPatternType.DISTRESSED_PARCHMENT -> FiberSpec(180, 0x345C4326, 0x28FAF0DB, 6f, 22f, PI.toFloat(), false)
        }

        val rng = Random(patternType.ordinal * 9973 + 1957)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        val path = AndroidPath()

        for (i in 0 until fiberCount) {
            val sx = rng.nextFloat() * size
            val sy = rng.nextFloat() * size
            val len = minLen + rng.nextFloat() * (maxLen - minLen)
            val angle = if (directionalBias) {
                (rng.nextFloat() - 0.5f) * 2f * angleSpread
            } else {
                rng.nextFloat() * PI.toFloat() * 2f
            }
            val bend = (rng.nextFloat() - 0.5f) * len * 0.45f
            val ex = sx + cos(angle) * len
            val ey = sy + sin(angle) * len
            val cx = (sx + ex) * 0.5f - sin(angle) * bend
            val cy = (sy + ey) * 0.5f + cos(angle) * bend

            paint.color = if (i % 3 == 0) lightColor else darkColor
            paint.strokeWidth = 0.65f + rng.nextFloat() * 0.75f

            // Draw wrapped across tile boundaries so tiling remains 100% seamless
            for (ox in -1..1) {
                val dx = ox * size.toFloat()
                if (maxOf(sx, ex) + dx < -2f || minOf(sx, ex) + dx > size + 2f) continue
                for (oy in -1..1) {
                    val dy = oy * size.toFloat()
                    if (maxOf(sy, ey) + dy < -2f || minOf(sy, ey) + dy > size + 2f) continue
                    path.reset()
                    path.moveTo(sx + dx, sy + dy)
                    path.quadTo(cx + dx, cy + dy, ex + dx, ey + dy)
                    canvas.drawPath(path, paint)
                }
            }
        }

        // Subtle tiny foxing specks on Folded Letter and Distressed Parchment
        if (patternType == PaperPatternType.FOLDED_LETTER || patternType == PaperPatternType.DISTRESSED_PARCHMENT) {
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
            val count = if (patternType == PaperPatternType.FOLDED_LETTER) 28 else 65
            for (i in 0 until count) {
                val dx = rng.nextFloat() * size
                val dy = rng.nextFloat() * size
                val r = 0.6f + rng.nextFloat() * 1.4f
                dotPaint.color = if (patternType == PaperPatternType.FOLDED_LETTER) 0x1E78552E else 0x268F5838.toInt()
                canvas.drawCircle(dx, dy, r, dotPaint)
            }
        }

        // Subtle micro-creases on Stamp Stitched kraft paper
        if (patternType == PaperPatternType.STAMP_STITCHED) {
            val creasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 0.9f
            }
            for (i in 0 until 6) {
                val x0 = rng.nextFloat() * size
                val y0 = rng.nextFloat() * size
                val len = 34f + rng.nextFloat() * 48f
                val ang = (rng.nextFloat() - 0.5f) * 1.2f
                val x1 = x0 + cos(ang) * len
                val y1 = y0 + sin(ang) * len
                for (ox in -1..1) {
                    val dx = ox * size.toFloat()
                    for (oy in -1..1) {
                        val dy = oy * size.toFloat()
                        creasePaint.color = 0x185C3A16
                        canvas.drawLine(x0 + dx, y0 + dy, x1 + dx, y1 + dy, creasePaint)
                        creasePaint.color = 0x18FFEAD0
                        canvas.drawLine(x0 + dx, y0 + dy + 1f, x1 + dx, y1 + dy + 1f, creasePaint)
                    }
                }
            }
        }
    }

    private data class FiberSpec(
        val count: Int,
        val darkColor: Int,
        val lightColor: Int,
        val minLen: Float,
        val maxLen: Float,
        val angleSpread: Float,
        val directionalBias: Boolean
    )

    private fun periodicFbm(
        u: Float,
        v: Float,
        baseX: Int,
        baseY: Int,
        octaves: Int,
        seed: Int
    ): Float {
        var total = 0f
        var amp = 0.5f
        var norm = 0f
        var gx = baseX
        var gy = baseY
        for (o in 0 until octaves) {
            total += periodicValueNoise(u, v, gx, gy, seed + o * 53) * amp
            norm += amp
            amp *= 0.5f
            gx *= 2
            gy *= 2
        }
        return if (norm > 0f) total / norm else 0.5f
    }

    private fun periodicValueNoise(
        u: Float,
        v: Float,
        gridX: Int,
        gridY: Int,
        seed: Int
    ): Float {
        val fx = (u - kotlin.math.floor(u)) * gridX
        val fy = (v - kotlin.math.floor(v)) * gridY
        val x0 = kotlin.math.floor(fx).toInt()
        val y0 = kotlin.math.floor(fy).toInt()
        val tx = fx - x0
        val ty = fy - y0
        val sx = tx * tx * (3f - 2f * tx)
        val sy = ty * ty * (3f - 2f * ty)

        val ix0 = ((x0 % gridX) + gridX) % gridX
        val iy0 = ((y0 % gridY) + gridY) % gridY
        val ix1 = (ix0 + 1) % gridX
        val iy1 = (iy0 + 1) % gridY

        val v00 = hashFloat(ix0, iy0, seed)
        val v10 = hashFloat(ix1, iy0, seed)
        val v01 = hashFloat(ix0, iy1, seed)
        val v11 = hashFloat(ix1, iy1, seed)

        val nx0 = v00 + (v10 - v00) * sx
        val nx1 = v01 + (v11 - v01) * sx
        return nx0 + (nx1 - nx0) * sy
    }

    private fun hashFloat(x: Int, y: Int, seed: Int): Float {
        var h = x * 374761393 + y * 668265263 + seed * 1442695041
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return (h and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat()
    }
}

/**
 * Warms the procedural texture tile for [style] asynchronously on [Dispatchers.Default]
 * so live typing/scrolling in Studio Mode and Minimal Mode never blocks the UI thread.
 */
@Composable
fun rememberWarmedPaperTileRevision(style: PaperStyle): Int {
    var revision by remember(style.patternType) {
        mutableIntStateOf(if (PaperTextureCache.peekTile(style.patternType) != null) 1 else 0)
    }
    LaunchedEffect(style.patternType) {
        if (PaperTextureCache.peekTile(style.patternType) == null) {
            withContext(Dispatchers.Default) {
                PaperTextureCache.getOrCreateTile(style.patternType)
            }
            revision++
        }
    }
    return revision
}

/**
 * Shared offline procedural paper & note surface renderer capable of targeting:
 * 1. Live Compose `DrawScope` surfaces (`PhysicalPaperSheet`, `MinimalTypewriterStage`, Swatches)
 * 2. Offscreen `Bitmap` exports (Story Card Creator, Envelope Studio, Type Garden)
 * 3. Native Android `PdfDocument` pages (Print Studio)
 */
object PaperSurfaceRenderer {

    /**
     * Draws a full ultra-realistic procedural paper surface (cached seamless material tile,
     * edge shading/vignette, pattern layers, folds, torn collage strips, cracks, stains, or
     * scalloped stamp perforations) onto any Compose [DrawScope].
     */
    fun drawPaperBackdrop(
        drawScope: DrawScope,
        style: PaperStyle,
        isDarkContext: Boolean,
        showRuledLines: Boolean = style.ruledLinesEnabled,
        showGrain: Boolean = true,
        grainSeed: Int = 1957,
        drawOuterCutouts: Boolean = true,
        flatBottomEdge: Boolean = false
    ): Unit = with(drawScope) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return

        // 1. Base seamless procedural material bitmap tile (cached in LruCache)
        val tileBitmap = if (showGrain || style.patternType == PaperPatternType.LINEN_WEAVE ||
            style.patternType == PaperPatternType.RULED_TEXTURED ||
            style.patternType == PaperPatternType.STAMP_STITCHED ||
            style.patternType == PaperPatternType.POSTAGE_DARK_EDGE ||
            style.patternType == PaperPatternType.FOLDED_LETTER ||
            style.patternType == PaperPatternType.DISTRESSED_PARCHMENT ||
            style.patternType == PaperPatternType.COLLAGE_JOURNAL
        ) {
            PaperTextureCache.getOrCreateTile(style.patternType)
        } else {
            PaperTextureCache.peekTile(style.patternType)
        }

        if (tileBitmap != null && !tileBitmap.isRecycled) {
            val isSwatch = min(w, h) < 120.dp.toPx()
            val scaleFactor = if (isSwatch) {
                (density / 3.4f).coerceIn(0.45f, 0.85f)
            } else {
                (density / 2.2f).coerceIn(0.70f, 1.35f)
            }
            drawIntoCanvas { canvas ->
                val shader = BitmapShader(tileBitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
                if (scaleFactor != 1f) {
                    shader.setLocalMatrix(Matrix().apply { setScale(scaleFactor, scaleFactor) })
                }
                val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
                    this.shader = shader
                }
                canvas.nativeCanvas.drawRect(0f, 0f, w, h, paint)
            }
            // Subtle warm top-to-bottom natural lighting gradient over the material tile
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        style.paperPrimary.copy(alpha = 0.14f),
                        Color.Transparent,
                        style.paperSecondary.copy(alpha = 0.18f)
                    )
                )
            )
        } else {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(style.paperPrimary, style.paperSecondary)
                )
            )
        }

        // 2. Edge lighting/vignette & pattern-specific procedural layers
        drawPaperEdgeShading(this, style, isDarkContext)
        drawPaperPattern(
            drawScope = this,
            style = style,
            showRuledLines = showRuledLines,
            grainSeed = grainSeed,
            drawOuterCutouts = drawOuterCutouts,
            flatBottomEdge = flatBottomEdge
        )
    }

    /**
     * Draws edge highlights, right-edge thickness shadow, and style-specific perimeter vignette.
     */
    fun drawPaperEdgeShading(
        drawScope: DrawScope,
        style: PaperStyle,
        isDarkContext: Boolean
    ): Unit = with(drawScope) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return

        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(style.edgeHighlight.copy(alpha = 0.45f), Color.Transparent),
                startX = 0f,
                endX = 5.dp.toPx().coerceAtMost(w * 0.08f)
            )
        )

        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    style.edgeShadow.copy(alpha = if (isDarkContext) 0.24f else 0.14f)
                ),
                startX = (w - 7.dp.toPx()).coerceAtLeast(0f),
                endX = w
            )
        )

        val vignetteAlpha = when (style.patternType) {
            PaperPatternType.STAMP_STITCHED -> if (isDarkContext) 0.44f else 0.34f
            PaperPatternType.POSTAGE_DARK_EDGE -> if (isDarkContext) 0.46f else 0.36f
            PaperPatternType.DISTRESSED_PARCHMENT -> if (isDarkContext) 0.48f else 0.38f
            PaperPatternType.FOLDED_LETTER -> if (isDarkContext) 0.38f else 0.26f
            PaperPatternType.LINEN_WEAVE -> if (isDarkContext) 0.30f else 0.20f
            else -> if (isDarkContext) 0.24f else 0.12f
        }
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.Transparent,
                    style.edgeShadow.copy(alpha = vignetteAlpha)
                ),
                center = Offset(w * 0.5f, h * 0.5f),
                radius = maxOf(w, h) * 0.74f
            )
        )
    }

    /**
     * Draws pattern-specific procedural Canvas geometry for all 8 paper styles.
     */
    fun drawPaperPattern(
        drawScope: DrawScope,
        style: PaperStyle,
        showRuledLines: Boolean = style.ruledLinesEnabled,
        grainSeed: Int = 1957,
        drawOuterCutouts: Boolean = true,
        flatBottomEdge: Boolean = false
    ): Unit = with(drawScope) {
        val w = size.width
        val h = size.height
        if (w <= 4f || h <= 4f) return
        val isSwatch = min(w, h) < 120.dp.toPx()

        when (style.patternType) {
            PaperPatternType.STAMP_STITCHED -> drawStampStitchedOverlay(
                style = style,
                isSwatch = isSwatch,
                drawOuterCutouts = drawOuterCutouts,
                flatBottomEdge = flatBottomEdge,
                seed = grainSeed
            )

            PaperPatternType.LINEN_WEAVE -> drawLinenWeaveOverlay(style, isSwatch)

            PaperPatternType.GRID_NOTEBOOK -> drawGridNotebookOverlay(style, isSwatch)

            PaperPatternType.RULED_TEXTURED -> {
                if (showRuledLines) {
                    drawRuledTexturedOverlay(style, isSwatch)
                }
            }

            PaperPatternType.FOLDED_LETTER -> drawFoldedLetterOverlay(style, isSwatch, grainSeed)

            PaperPatternType.POSTAGE_DARK_EDGE -> drawPostageDarkEdgeOverlay(
                style = style,
                isSwatch = isSwatch,
                drawOuterCutouts = drawOuterCutouts,
                flatBottomEdge = flatBottomEdge,
                seed = grainSeed
            )

            PaperPatternType.COLLAGE_JOURNAL -> drawCollageJournalOverlay(isSwatch, grainSeed)

            PaperPatternType.DISTRESSED_PARCHMENT -> drawDistressedParchmentOverlay(style, isSwatch, grainSeed)
        }
    }

    /**
     * Builds a postage-stamp outer silhouette path with uniform semicircular perforated notches
     * along 4 edges (or top/left/right when [flatBottomEdge] is true for platen entry).
     */
    fun buildStampPerimeterPath(
        w: Float,
        h: Float,
        notchRadiusPx: Float,
        notchPitchPx: Float,
        flatBottomEdge: Boolean = false
    ): Path {
        val r = notchRadiusPx.coerceIn(1.5f, min(w, h) * 0.10f)
        val pitch = notchPitchPx.coerceAtLeast(r * 2.45f)
        return Path().apply {
            val topNotches = max(3, ((w - r * 2f) / pitch).toInt())
            val sideNotches = max(3, ((h - r * 2f) / pitch).toInt())

            moveTo(0f, 0f)
            // Top edge (left -> right)
            val topSpan = w / topNotches
            for (i in 0 until topNotches) {
                val x0 = i * topSpan
                val cx = x0 + topSpan * 0.5f
                lineTo(cx - r, 0f)
                // Semicircular inward notch
                cubicTo(
                    cx - r, r * 0.68f,
                    cx - r * 0.55f, r * 1.15f,
                    cx, r * 1.15f
                )
                cubicTo(
                    cx + r * 0.55f, r * 1.15f,
                    cx + r, r * 0.68f,
                    cx + r, 0f
                )
            }
            lineTo(w, 0f)

            // Right edge (top -> bottom)
            val rightSpan = h / sideNotches
            for (i in 0 until sideNotches) {
                val y0 = i * rightSpan
                val cy = y0 + rightSpan * 0.5f
                lineTo(w, cy - r)
                cubicTo(
                    w - r * 0.68f, cy - r,
                    w - r * 1.15f, cy - r * 0.55f,
                    w - r * 1.15f, cy
                )
                cubicTo(
                    w - r * 1.15f, cy + r * 0.55f,
                    w - r * 0.68f, cy + r,
                    w, cy + r
                )
            }
            lineTo(w, h)

            // Bottom edge (right -> left)
            if (flatBottomEdge) {
                lineTo(0f, h)
            } else {
                for (i in topNotches - 1 downTo 0) {
                    val x0 = i * topSpan
                    val cx = x0 + topSpan * 0.5f
                    lineTo(cx + r, h)
                    cubicTo(
                        cx + r, h - r * 0.68f,
                        cx + r * 0.55f, h - r * 1.15f,
                        cx, h - r * 1.15f
                    )
                    cubicTo(
                        cx - r * 0.55f, h - r * 1.15f,
                        cx - r, h - r * 0.68f,
                        cx - r, h
                    )
                }
                lineTo(0f, h)
            }

            // Left edge (bottom -> top)
            for (i in sideNotches - 1 downTo 0) {
                val y0 = i * rightSpan
                val cy = y0 + rightSpan * 0.5f
                lineTo(0f, cy + r)
                cubicTo(
                    r * 0.68f, cy + r,
                    r * 1.15f, cy + r * 0.55f,
                    r * 1.15f, cy
                )
                cubicTo(
                    r * 1.15f, cy - r * 0.55f,
                    r * 0.68f, cy - r,
                    0f, cy - r
                )
            }
            close()
        }
    }

    private fun DrawScope.drawStampStitchedOverlay(
        style: PaperStyle,
        isSwatch: Boolean,
        drawOuterCutouts: Boolean,
        flatBottomEdge: Boolean,
        seed: Int
    ) {
        val w = size.width
        val h = size.height
        val burnColor = style.secondaryAccentColor ?: Color(0xFFA87942)
        val burnDepth = if (isSwatch) min(w, h) * 0.16f else 22.dp.toPx().coerceAtMost(min(w, h) * 0.14f)

        // Burnt-tan perimeter edge burn keeping central writing space warm and clear
        drawEdgeBurn(burnColor.copy(alpha = 0.48f), Color(0xFF7D5224).copy(alpha = 0.34f), burnDepth)

        // Scalloped outer cutouts (for preview swatches / Story Cards / Print / Envelope)
        val notchR = if (isSwatch) 2.2.dp.toPx() else 4.2.dp.toPx()
        val notchPitch = if (isSwatch) 6.5.dp.toPx() else 12.5.dp.toPx()
        if (drawOuterCutouts) {
            drawStampOuterCutoutFrame(w, h, notchR, notchPitch, flatBottomEdge, Color(0xFF2B2219))
        }

        // Double-line dark brown stitched/inked frame (#4E341D) with jitter and overlapping corners
        val stitchColor = style.borderAccentColor ?: Color(0xFF4E341D)
        val outerInset = if (isSwatch) 5.5.dp.toPx() else 12.dp.toPx()
        val innerInset = outerInset + (if (isSwatch) 2.2.dp.toPx() else 4.0.dp.toPx())
        val jitterAmp = if (isSwatch) 0.25.dp.toPx() else 0.55.dp.toPx()
        val overlap = if (isSwatch) 1.5.dp.toPx() else 3.0.dp.toPx()
        val strokeW = if (isSwatch) 0.75.dp.toPx() else 1.25.dp.toPx()
        val innerStrokeW = if (isSwatch) 0.55.dp.toPx() else 0.90.dp.toPx()

        drawJitteredDoubleFrame(
            inset = outerInset,
            color = stitchColor.copy(alpha = 0.88f),
            strokeWidth = strokeW,
            overlap = overlap,
            jitterAmp = jitterAmp,
            seed = seed + 19
        )
        drawJitteredDoubleFrame(
            inset = innerInset,
            color = stitchColor.copy(alpha = 0.74f),
            strokeWidth = innerStrokeW,
            overlap = overlap * 0.85f,
            jitterAmp = jitterAmp * 0.85f,
            seed = seed + 47
        )
    }

    private fun DrawScope.drawJitteredDoubleFrame(
        inset: Float,
        color: Color,
        strokeWidth: Float,
        overlap: Float,
        jitterAmp: Float,
        seed: Int
    ) {
        val w = size.width
        val h = size.height
        if (w <= inset * 2.2f || h <= inset * 2.2f) return

        val left = inset
        val top = inset
        val right = w - inset
        val bottom = h - inset
        val rng = Random(seed)
        val steps = 20

        fun buildJitteredSegment(x0: Float, y0: Float, x1: Float, y1: Float, horiz: Boolean): Path {
            return Path().apply {
                moveTo(x0, y0)
                for (i in 1..steps) {
                    val t = i / steps.toFloat()
                    val x = x0 + (x1 - x0) * t
                    val y = y0 + (y1 - y0) * t
                    val edgeTaper = sin(t * PI.toFloat())
                    val jitter = (rng.nextFloat() - 0.5f) * 2f * jitterAmp * (0.4f + 0.6f * edgeTaper)
                    if (horiz) lineTo(x, y + jitter) else lineTo(x + jitter, y)
                }
            }
        }

        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        drawPath(buildJitteredSegment(left - overlap, top, right + overlap, top, horiz = true), color, style = stroke)
        drawPath(buildJitteredSegment(left - overlap, bottom, right + overlap, bottom, horiz = true), color, style = stroke)
        drawPath(buildJitteredSegment(left, top - overlap, left, bottom + overlap, horiz = false), color, style = stroke)
        drawPath(buildJitteredSegment(right, top - overlap, right, bottom + overlap, horiz = false), color, style = stroke)
    }

    private fun DrawScope.drawLinenWeaveOverlay(style: PaperStyle, isSwatch: Boolean) {
        val w = size.width
        val h = size.height
        // Subtle vertical woven yarn dye bands for authentic linen depth
        val bandColor = style.secondaryAccentColor ?: Color(0xFF9C8D74)
        drawRect(
            brush = Brush.horizontalGradient(
                0.00f to bandColor.copy(alpha = 0.08f),
                0.22f to Color.Transparent,
                0.41f to bandColor.copy(alpha = 0.07f),
                0.63f to Color(0xFFF3ECE0).copy(alpha = 0.08f),
                0.82f to bandColor.copy(alpha = 0.06f),
                1.00f to bandColor.copy(alpha = 0.09f)
            )
        )
        if (!isSwatch) {
            drawEdgeBurn(
                outerColor = style.edgeShadow.copy(alpha = 0.22f),
                cornerColor = style.edgeShadow.copy(alpha = 0.14f),
                depth = 14.dp.toPx().coerceAtMost(min(w, h) * 0.10f)
            )
        }
    }

    private fun DrawScope.drawGridNotebookOverlay(style: PaperStyle, isSwatch: Boolean) {
        val w = size.width
        val h = size.height
        val cellPx = if (isSwatch) {
            (min(w, h) / 4.2f).coerceIn(8f, 12.dp.toPx())
        } else {
            style.ruledLineSpacingDp.dp.toPx().coerceIn(14.dp.toPx(), 18.dp.toPx())
        }
        val strokeW = if (isSwatch) 0.5.dp.toPx() else 0.7.dp.toPx()
        val lineColor = style.ruledLineColor

        val gridPath = Path().apply {
            var x = cellPx * 0.5f
            while (x < w) {
                moveTo(x, 0f)
                lineTo(x, h)
                x += cellPx
            }
            var y = cellPx * 0.5f
            while (y < h) {
                moveTo(0f, y)
                lineTo(w, y)
                y += cellPx
            }
        }
        drawPath(
            path = gridPath,
            color = lineColor,
            style = Stroke(width = strokeW)
        )
    }

    private fun DrawScope.drawRuledTexturedOverlay(style: PaperStyle, isSwatch: Boolean) {
        val w = size.width
        val h = size.height
        val stepPx = if (isSwatch) {
            (h / 4.4f).coerceAtLeast(7.dp.toPx())
        } else {
            style.ruledLineSpacingDp.dp.toPx().coerceIn(24.dp.toPx(), 29.dp.toPx())
        }
        val startY = if (isSwatch) stepPx * 0.9f else 32.dp.toPx().coerceAtMost(h * 0.35f)
        val inset = if (isSwatch) (w * 0.10f).coerceAtLeast(4.dp.toPx()) else 16.dp.toPx().coerceAtMost(w * 0.12f)
        val endLimitY = (h - (if (isSwatch) 4.dp.toPx() else 14.dp.toPx())).coerceAtLeast(startY)
        val strokeW = if (isSwatch) 0.55.dp.toPx() else 0.80.dp.toPx()

        drawHorizontalRuledLines(
            drawScope = this,
            color = style.ruledLineColor,
            startY = startY,
            endLimitY = endLimitY,
            stepPx = stepPx,
            insetPx = inset,
            strokeWidthPx = strokeW
        )
    }

    private fun DrawScope.drawFoldedLetterOverlay(style: PaperStyle, isSwatch: Boolean, seed: Int) {
        val w = size.width
        val h = size.height

        // Darker weathered border edges
        val weatherDepth = if (isSwatch) min(w, h) * 0.14f else 18.dp.toPx().coerceAtMost(min(w, h) * 0.12f)
        drawEdgeBurn(
            outerColor = (style.borderAccentColor ?: Color(0xFFA88C62)).copy(alpha = 0.34f),
            cornerColor = (style.secondaryAccentColor ?: Color(0xFF7B5D38)).copy(alpha = 0.22f),
            depth = weatherDepth
        )

        // Subtle 4x2 alternating panel shading for real 3D paper depth
        val halfW = w * 0.5f
        val rowH = h * 0.25f
        for (row in 0 until 4) {
            for (col in 0 until 2) {
                val shadeTint = if ((row + col) % 2 == 0) {
                    Color.White.copy(alpha = 0.045f)
                } else {
                    Color(0xFF6B5230).copy(alpha = 0.038f)
                }
                drawRect(
                    color = shadeTint,
                    topLeft = Offset(col * halfW, row * rowH),
                    size = Size(halfW, rowH)
                )
            }
        }

        val ridgeHighlight = Color(0xFFFFF8E8).copy(alpha = 0.54f)
        val creaseCore = Color(0xFF6B512E).copy(alpha = 0.32f)
        val castShadowColor = Color(0xFF6B512E).copy(alpha = 0.19f)
        val bandPx = if (isSwatch) 3.2.dp.toPx() else 10.dp.toPx()
        val ridgeStroke = if (isSwatch) 0.7.dp.toPx() else 1.4.dp.toPx()
        val coreStroke = if (isSwatch) 0.45.dp.toPx() else 0.75.dp.toPx()

        // 1 vertical center fold
        val vx = w * 0.5f
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(castShadowColor, Color.Transparent),
                startX = vx,
                endX = (vx + bandPx).coerceAtMost(w)
            ),
            topLeft = Offset(vx, 0f),
            size = Size(bandPx.coerceAtMost(w - vx), h)
        )
        drawLine(
            color = ridgeHighlight,
            start = Offset(vx - ridgeStroke * 0.8f, 0f),
            end = Offset(vx - ridgeStroke * 0.8f, h),
            strokeWidth = ridgeStroke
        )
        drawLine(
            color = creaseCore,
            start = Offset(vx, 0f),
            end = Offset(vx, h),
            strokeWidth = coreStroke
        )

        // 3 horizontal folds (dividing height into 4x2 grid)
        val rng = Random(seed + 313)
        for (row in 1..3) {
            val hy = h * (row * 0.25f)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(castShadowColor, Color.Transparent),
                    startY = hy,
                    endY = (hy + bandPx).coerceAtMost(h)
                ),
                topLeft = Offset(0f, hy),
                size = Size(w, bandPx.coerceAtMost(h - hy))
            )
            // Subtle jittered fold ridge + valley
            val wobble = (rng.nextFloat() - 0.5f) * (if (isSwatch) 0.3f else 0.9f)
            drawLine(
                color = ridgeHighlight,
                start = Offset(0f, hy - ridgeStroke * 0.8f + wobble),
                end = Offset(w, hy - ridgeStroke * 0.8f - wobble),
                strokeWidth = ridgeStroke
            )
            drawLine(
                color = creaseCore,
                start = Offset(0f, hy + wobble),
                end = Offset(w, hy - wobble),
                strokeWidth = coreStroke
            )

            // Subtle pinch highlight at fold intersection
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFF8E8).copy(alpha = 0.28f), Color.Transparent),
                    center = Offset(vx, hy),
                    radius = bandPx * 1.1f
                ),
                radius = bandPx * 1.1f,
                center = Offset(vx, hy)
            )
        }
    }

    private fun DrawScope.drawPostageDarkEdgeOverlay(
        style: PaperStyle,
        isSwatch: Boolean,
        drawOuterCutouts: Boolean,
        flatBottomEdge: Boolean,
        seed: Int
    ) {
        val w = size.width
        val h = size.height

        // Cloudy watercolor aging blotches
        val rng = Random(seed + 421)
        val blotchColor = style.secondaryAccentColor ?: Color(0xFF8C6E4C)
        for (i in 0 until 5) {
            val bx = (0.12f + rng.nextFloat() * 0.76f) * w
            val by = (0.12f + rng.nextFloat() * 0.76f) * h
            val r = (0.24f + rng.nextFloat() * 0.26f) * max(w, h)
            val tint = if (i % 2 == 0) blotchColor.copy(alpha = 0.14f) else Color(0xFFE7D6BB).copy(alpha = 0.16f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(tint, Color.Transparent),
                    center = Offset(bx, by),
                    radius = r
                ),
                radius = r,
                center = Offset(bx, by)
            )
        }

        // Soft darker perimeter vignette (clean center for writing, no inner stitched line)
        val burnDepth = if (isSwatch) min(w, h) * 0.18f else 24.dp.toPx().coerceAtMost(min(w, h) * 0.16f)
        drawEdgeBurn(
            outerColor = Color(0xFF6B5236).copy(alpha = 0.42f),
            cornerColor = Color(0xFF4F3B24).copy(alpha = 0.30f),
            depth = burnDepth
        )

        if (drawOuterCutouts) {
            val notchR = if (isSwatch) 2.2.dp.toPx() else 4.0.dp.toPx()
            val notchPitch = if (isSwatch) 6.5.dp.toPx() else 12.0.dp.toPx()
            drawStampOuterCutoutFrame(w, h, notchR, notchPitch, flatBottomEdge, Color(0xFF282018))
        }
    }

    private fun DrawScope.drawCollageJournalOverlay(isSwatch: Boolean, seed: Int) {
        val w = size.width
        val h = size.height
        val rng = Random(seed + 777)

        // Margin scaling keeps bright #F3EFE2 watercolor center open and legible for text
        val topStripH = if (isSwatch) h * 0.22f else 15.dp.toPx().coerceAtMost(h * 0.10f)
        val botStripH = if (isSwatch) h * 0.18f else 13.dp.toPx().coerceAtMost(h * 0.09f)
        val rightStripW = if (isSwatch) w * 0.16f else 16.dp.toPx().coerceAtMost(w * 0.09f)
        val tearAmp = if (isSwatch) 1.2.dp.toPx() else 2.6.dp.toPx()

        // 1. Top thin kraft spacer (#C9AE86)
        drawTornHorizontalStrip(
            yBase = topStripH * 0.92f,
            startX = w * 0.18f,
            endX = w,
            isTop = true,
            tearAmp = tearAmp * 0.7f,
            fillColor = Color(0xFFC9AE86),
            edgeColor = Color(0xFFECE2D0),
            seed = seed + 11
        )

        // 2. Top warm rust/terracotta torn paper strip (#B96245) peeking on upper-right/center
        drawTornHorizontalStrip(
            yBase = topStripH * 0.85f,
            startX = w * 0.36f,
            endX = w,
            isTop = true,
            tearAmp = tearAmp,
            fillColor = Color(0xFFB96245),
            edgeColor = Color(0xFFEEE4D5),
            seed = seed + 23
        )

        // 3. Top cool pale slate-blue torn paper strip (#9EB2BF) on upper-left/center
        drawTornHorizontalStrip(
            yBase = topStripH,
            startX = 0f,
            endX = w * 0.68f,
            isTop = true,
            tearAmp = tearAmp,
            fillColor = Color(0xFF9EB2BF),
            edgeColor = Color(0xFFF2EDE3),
            seed = seed + 37
        )

        // 4. Right edge thin vertical translucent-look aged newspaper/ledger strip (abstract rules only)
        val ledgerPath = buildTornVerticalEdgePath(
            edgeX = w - rightStripW,
            startY = topStripH * 0.5f,
            endY = h - botStripH * 0.5f,
            isRight = true,
            tearAmp = tearAmp * 0.85f,
            seed = seed + 59
        )
        drawPath(path = ledgerPath, color = Color(0xFF2B231A).copy(alpha = 0.12f))
        drawPath(path = ledgerPath, color = Color(0xFFE5DEC9).copy(alpha = 0.88f))
        clipPath(ledgerPath) {
            val lineStep = if (isSwatch) 3.5.dp.toPx() else 6.5.dp.toPx()
            val ruleColor = Color(0xFF736B5E).copy(alpha = 0.28f)
            var ly = topStripH + lineStep
            var idx = 0
            while (ly < h - botStripH) {
                val segEnd = w - (if (idx % 3 == 0) rightStripW * 0.35f else rightStripW * 0.15f)
                drawLine(
                    color = ruleColor,
                    start = Offset(w - rightStripW * 0.85f, ly),
                    end = Offset(segEnd, ly),
                    strokeWidth = if (idx % 4 == 0) 1.2.dp.toPx() else 0.55.dp.toPx()
                )
                if (idx % 5 == 2) {
                    drawRect(
                        color = Color(0xFF736B5E).copy(alpha = 0.14f),
                        topLeft = Offset(w - rightStripW * 0.80f, ly + 1.5.dp.toPx()),
                        size = Size(rightStripW * 0.52f, lineStep * 0.45f)
                    )
                }
                ly += lineStep
                idx++
            }
        }
        drawPath(
            path = ledgerPath,
            color = Color(0xFFF3ECE0).copy(alpha = 0.65f),
            style = Stroke(width = if (isSwatch) 0.6.dp.toPx() else 1.0.dp.toPx())
        )

        // Small gray & rust torn accent patches on right margin
        val patchW = rightStripW * 1.15f
        val grayPatch = buildTornCornerPatchPath(
            x = w - patchW,
            y = h * 0.24f,
            pw = patchW,
            ph = if (isSwatch) h * 0.18f else 26.dp.toPx().coerceAtMost(h * 0.15f),
            tearAmp = tearAmp * 0.7f,
            seed = seed + 71
        )
        drawPath(grayPatch, Color(0xFF8E9294).copy(alpha = 0.90f))
        drawPath(grayPatch, Color(0xFFEFE9DE), style = Stroke(width = 0.8.dp.toPx()))

        val rustPatch = buildTornCornerPatchPath(
            x = w - patchW * 0.92f,
            y = h * 0.70f,
            pw = patchW * 0.92f,
            ph = if (isSwatch) h * 0.16f else 22.dp.toPx().coerceAtMost(h * 0.13f),
            tearAmp = tearAmp * 0.7f,
            seed = seed + 83
        )
        drawPath(rustPatch, Color(0xFFAE5D42).copy(alpha = 0.88f))
        drawPath(rustPatch, Color(0xFFEFE9DE), style = Stroke(width = 0.8.dp.toPx()))

        // 5. Bottom soft layered tan/beige torn kraft bands
        drawTornHorizontalStrip(
            yBase = h - botStripH,
            startX = 0f,
            endX = w * 0.78f,
            isTop = false,
            tearAmp = tearAmp,
            fillColor = Color(0xFFD7C2A3),
            edgeColor = Color(0xFFF3ECE0),
            seed = seed + 97
        )
        drawTornHorizontalStrip(
            yBase = h - botStripH * 0.68f,
            startX = w * 0.24f,
            endX = w,
            isTop = false,
            tearAmp = tearAmp * 0.85f,
            fillColor = Color(0xFFC2A67F),
            edgeColor = Color(0xFFEEE3D1),
            seed = seed + 113
        )
        // Unused rng guard kept deterministic
        if (rng.nextFloat() < 0f) return
    }

    private fun DrawScope.drawDistressedParchmentOverlay(
        style: PaperStyle,
        isSwatch: Boolean,
        seed: Int
    ) {
        val w = size.width
        val h = size.height
        val stainColor = style.borderAccentColor ?: Color(0xFF8F5838)
        val rng = Random(seed + 909)

        // Heavy antique edge distressing on left, bottom, and right margins
        val burnDepth = if (isSwatch) min(w, h) * 0.20f else 26.dp.toPx().coerceAtMost(min(w, h) * 0.18f)
        drawEdgeBurn(
            outerColor = Color(0xFF6B4E2E).copy(alpha = 0.44f),
            cornerColor = Color(0xFF4F381E).copy(alpha = 0.34f),
            depth = burnDepth
        )

        // Organic coffee/water stain rings clustered near left, bottom, and right margins
        val ringAnchors = listOf(
            Triple(0.11f, 0.22f, 0.15f),
            Triple(0.88f, 0.34f, 0.14f),
            Triple(0.16f, 0.83f, 0.17f),
            Triple(0.80f, 0.86f, 0.16f)
        )
        val ringStroke = if (isSwatch) 0.6.dp.toPx() else 1.25.dp.toPx()
        for ((idx, anchor) in ringAnchors.withIndex()) {
            val cx = anchor.first * w
            val cy = anchor.second * h
            val r = anchor.third * min(w, h)
            val stainPath = buildWobblyRingPath(cx, cy, r, seed + 930 + idx * 17)
            drawPath(stainPath, stainColor.copy(alpha = 0.085f))
            drawPath(stainPath, stainColor.copy(alpha = 0.24f), style = Stroke(width = ringStroke))
        }

        // Rust-brown foxing spots (#8F5838) clustered heavily near distressed margins
        val foxCount = if (isSwatch) 22 else 58
        for (i in 0 until foxCount) {
            // Bias points toward outer margins to keep central writing area clear
            val u = rng.nextFloat()
            val v = rng.nextFloat()
            val biasedX = if (i % 3 != 0) {
                if (u < 0.5f) u * 0.32f else 1f - (1f - u) * 0.32f
            } else {
                u
            }
            val biasedY = if (i % 2 == 0) {
                if (v < 0.3f) v * 0.45f else 0.68f + v * 0.32f
            } else {
                v
            }
            val fx = biasedX * w
            val fy = biasedY * h
            val fr = (if (isSwatch) 0.6f else 1.1f) + rng.nextFloat() * (if (isSwatch) 1.5f else 3.4f)
            val alpha = 0.11f + rng.nextFloat() * 0.18f
            drawCircle(
                color = stainColor.copy(alpha = alpha),
                radius = fr,
                center = Offset(fx, fy)
            )
        }

        // Branching hairline paper creases/cracks radiating diagonally across sheet
        val crackDark = Color(0xFF5A4226).copy(alpha = 0.36f)
        val crackLight = Color(0xFFFBF3E2).copy(alpha = 0.46f)
        val darkStroke = if (isSwatch) 0.55.dp.toPx() else 0.90.dp.toPx()
        val lightStroke = if (isSwatch) 0.40.dp.toPx() else 0.65.dp.toPx()

        val crackOrigins = listOf(
            Pair(Offset(0f, h * 0.18f), Offset(w * 0.42f, h * 0.46f)),
            Pair(Offset(w, h * 0.28f), Offset(w * 0.56f, h * 0.58f)),
            Pair(Offset(w * 0.15f, h), Offset(w * 0.48f, h * 0.68f)),
            Pair(Offset(w, h * 0.78f), Offset(w * 0.64f, h * 0.54f)),
            Pair(Offset(w * 0.72f, 0f), Offset(w * 0.48f, h * 0.28f))
        )
        for ((idx, pair) in crackOrigins.withIndex()) {
            drawBranchingCrack(
                start = pair.first,
                end = pair.second,
                darkColor = crackDark,
                lightColor = crackLight,
                darkWidth = darkStroke,
                lightWidth = lightStroke,
                wobbleAmp = if (isSwatch) 1.4.dp.toPx() else 3.5.dp.toPx(),
                seed = seed + 1000 + idx * 31
            )
        }
    }

    private fun DrawScope.drawEdgeBurn(outerColor: Color, cornerColor: Color, depth: Float) {
        val w = size.width
        val h = size.height
        val d = depth.coerceAtLeast(2f)
        drawRect(
            brush = Brush.verticalGradient(listOf(outerColor, Color.Transparent), startY = 0f, endY = d),
            topLeft = Offset.Zero,
            size = Size(w, d)
        )
        drawRect(
            brush = Brush.verticalGradient(listOf(Color.Transparent, outerColor), startY = (h - d).coerceAtLeast(0f), endY = h),
            topLeft = Offset(0f, (h - d).coerceAtLeast(0f)),
            size = Size(w, d)
        )
        drawRect(
            brush = Brush.horizontalGradient(listOf(outerColor, Color.Transparent), startX = 0f, endX = d),
            topLeft = Offset.Zero,
            size = Size(d, h)
        )
        drawRect(
            brush = Brush.horizontalGradient(listOf(Color.Transparent, outerColor), startX = (w - d).coerceAtLeast(0f), endX = w),
            topLeft = Offset((w - d).coerceAtLeast(0f), 0f),
            size = Size(d, h)
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, Color.Transparent, cornerColor),
                center = Offset(w * 0.5f, h * 0.5f),
                radius = max(w, h) * 0.72f
            )
        )
    }

    private fun DrawScope.drawStampOuterCutoutFrame(
        w: Float,
        h: Float,
        notchR: Float,
        notchPitch: Float,
        flatBottomEdge: Boolean,
        outerRimColor: Color
    ) {
        val stampPath = buildStampPerimeterPath(w, h, notchR, notchPitch, flatBottomEdge)
        val cutoutPath = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(androidx.compose.ui.geometry.Rect(0f, 0f, w, h))
            addPath(stampPath)
        }
        drawPath(path = cutoutPath, color = outerRimColor.copy(alpha = 0.84f))
        drawPath(
            path = stampPath,
            color = Color(0xFF4E341D).copy(alpha = 0.45f),
            style = Stroke(width = 0.8.dp.toPx())
        )
    }

    private fun DrawScope.drawTornHorizontalStrip(
        yBase: Float,
        startX: Float,
        endX: Float,
        isTop: Boolean,
        tearAmp: Float,
        fillColor: Color,
        edgeColor: Color,
        seed: Int
    ) {
        val h = size.height
        val rng = Random(seed)
        val steps = 28
        val span = (endX - startX).coerceAtLeast(4f)
        val path = Path()
        val tearLine = Path()

        if (isTop) {
            path.moveTo(startX, 0f)
            path.lineTo(endX, 0f)
            for (i in steps downTo 0) {
                val t = i / steps.toFloat()
                val x = startX + t * span
                val y = (yBase + (rng.nextFloat() - 0.5f) * 2f * tearAmp).coerceIn(1f, h)
                path.lineTo(x, y)
                if (i == steps) tearLine.moveTo(x, y) else tearLine.lineTo(x, y)
            }
            path.close()
        } else {
            path.moveTo(startX, h)
            path.lineTo(endX, h)
            for (i in steps downTo 0) {
                val t = i / steps.toFloat()
                val x = startX + t * span
                val y = (yBase + (rng.nextFloat() - 0.5f) * 2f * tearAmp).coerceIn(0f, h - 1f)
                path.lineTo(x, y)
                if (i == steps) tearLine.moveTo(x, y) else tearLine.lineTo(x, y)
            }
            path.close()
        }

        // Soft cast shadow behind torn strip
        drawPath(path = path, color = Color(0xFF241D15).copy(alpha = 0.16f))
        drawPath(path = path, color = fillColor)
        drawPath(path = tearLine, color = edgeColor.copy(alpha = 0.85f), style = Stroke(width = 1.15.dp.toPx()))
    }

    private fun buildTornVerticalEdgePath(
        edgeX: Float,
        startY: Float,
        endY: Float,
        isRight: Boolean,
        tearAmp: Float,
        seed: Int
    ): Path {
        val rng = Random(seed)
        val steps = 28
        val span = (endY - startY).coerceAtLeast(4f)
        val outerX = if (isRight) edgeX + 400f else 0f
        return Path().apply {
            moveTo(outerX, startY)
            for (i in 0..steps) {
                val t = i / steps.toFloat()
                val y = startY + t * span
                val x = (edgeX + (rng.nextFloat() - 0.5f) * 2f * tearAmp).coerceAtLeast(1f)
                lineTo(x, y)
            }
            lineTo(outerX, endY)
            close()
        }
    }

    private fun buildTornCornerPatchPath(
        x: Float,
        y: Float,
        pw: Float,
        ph: Float,
        tearAmp: Float,
        seed: Int
    ): Path {
        val rng = Random(seed)
        val steps = 10
        return Path().apply {
            moveTo(x + pw, y)
            for (i in 0..steps) {
                val t = i / steps.toFloat()
                val px = x + (rng.nextFloat() - 0.5f) * tearAmp
                val py = y + t * ph
                lineTo(px, py)
            }
            lineTo(x + pw, y + ph)
            close()
        }
    }

    private fun buildWobblyRingPath(cx: Float, cy: Float, radius: Float, seed: Int): Path {
        val rng = Random(seed)
        val pts = 18
        return Path().apply {
            for (i in 0 until pts) {
                val a = (i.toFloat() / pts) * PI.toFloat() * 2f
                val r = radius * (0.82f + rng.nextFloat() * 0.34f)
                val px = cx + cos(a) * r
                val py = cy + sin(a) * r * 0.88f
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }
    }

    private fun DrawScope.drawBranchingCrack(
        start: Offset,
        end: Offset,
        darkColor: Color,
        lightColor: Color,
        darkWidth: Float,
        lightWidth: Float,
        wobbleAmp: Float,
        seed: Int
    ) {
        val rng = Random(seed)
        val steps = 10
        val mainPts = ArrayList<Offset>(steps + 1)
        val dx = end.x - start.x
        val dy = end.y - start.y
        val len = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
        val nx = -dy / len
        val ny = dx / len

        for (i in 0..steps) {
            val t = i / steps.toFloat()
            val envelope = sin(t * PI.toFloat())
            val offset = (rng.nextFloat() - 0.5f) * 2f * wobbleAmp * envelope
            mainPts.add(Offset(start.x + dx * t + nx * offset, start.y + dy * t + ny * offset))
        }

        val darkPath = Path()
        val lightPath = Path()
        for (i in mainPts.indices) {
            val p = mainPts[i]
            if (i == 0) {
                darkPath.moveTo(p.x, p.y)
                lightPath.moveTo(p.x + 0.8f, p.y + 0.8f)
            } else {
                darkPath.lineTo(p.x, p.y)
                lightPath.lineTo(p.x + 0.8f, p.y + 0.8f)
            }
        }

        // Branch tributary from midpoint
        val mid = mainPts[steps / 2]
        val branchAngle = kotlin.math.atan2(dy, dx) + (if (seed % 2 == 0) 0.55f else -0.55f)
        val branchLen = len * 0.42f
        val bMid = Offset(
            mid.x + cos(branchAngle) * branchLen * 0.5f + (rng.nextFloat() - 0.5f) * wobbleAmp,
            mid.y + sin(branchAngle) * branchLen * 0.5f + (rng.nextFloat() - 0.5f) * wobbleAmp
        )
        val bEnd = Offset(
            mid.x + cos(branchAngle) * branchLen,
            mid.y + sin(branchAngle) * branchLen
        )
        darkPath.moveTo(mid.x, mid.y)
        darkPath.lineTo(bMid.x, bMid.y)
        darkPath.lineTo(bEnd.x, bEnd.y)

        lightPath.moveTo(mid.x + 0.7f, mid.y + 0.7f)
        lightPath.lineTo(bMid.x + 0.7f, bMid.y + 0.7f)
        lightPath.lineTo(bEnd.x + 0.7f, bEnd.y + 0.7f)

        drawPath(darkPath, darkColor, style = Stroke(width = darkWidth, cap = StrokeCap.Round))
        drawPath(lightPath, lightColor, style = Stroke(width = lightWidth, cap = StrokeCap.Round))
    }

    private fun drawHorizontalRuledLines(
        drawScope: DrawScope,
        color: Color,
        startY: Float,
        endLimitY: Float,
        stepPx: Float,
        insetPx: Float,
        strokeWidthPx: Float = 0.80f
    ) = with(drawScope) {
        val safeStep = stepPx.coerceAtLeast(14f)
        val linePositions = computeRuledLinePositions(startY, endLimitY, safeStep)
        val ruledPath = Path().apply {
            val endX = (size.width - insetPx).coerceAtLeast(insetPx)
            for (ly in linePositions) {
                moveTo(insetPx, ly)
                lineTo(endX, ly)
            }
        }
        drawPath(
            path = ruledPath,
            color = color,
            style = Stroke(width = strokeWidthPx)
        )
    }

    /**
     * Renders a note onto an offscreen [Bitmap] suitable for PNG Story Card export.
     */
    fun renderToBitmap(
        document: PrintableNoteDocument,
        widthPx: Int,
        heightPx: Int,
        spec: PaperRenderSpec,
        density: Density = Density(2f),
        typeface: Typeface = Typeface.MONOSPACE
    ): Bitmap {
        val safeW = widthPx.coerceAtLeast(64)
        val safeH = heightPx.coerceAtLeast(64)
        val imageBitmap = ImageBitmap(safeW, safeH)
        val composeCanvas = ComposeCanvas(imageBitmap)
        val drawScope = CanvasDrawScope()

        drawScope.draw(
            density = density,
            layoutDirection = LayoutDirection.Ltr,
            canvas = composeCanvas,
            size = Size(safeW.toFloat(), safeH.toFloat())
        ) {
            drawPaperBackdrop(
                drawScope = this,
                style = spec.paperStyle,
                isDarkContext = spec.isDarkContext,
                showRuledLines = spec.showRuledLines,
                showGrain = spec.showPaperGrain,
                grainSeed = spec.grainSeed
            )
        }

        val bitmap = imageBitmap.asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, true)
        val androidCanvas = Canvas(bitmap)
        drawNoteTextOnAndroidCanvas(
            canvas = androidCanvas,
            width = safeW,
            height = safeH,
            document = document,
            inkPreset = spec.inkPreset,
            typeface = typeface
        )
        return bitmap
    }

    /**
     * Renders a note into a native Android [PdfDocument] ready for Print / PDF Studio export.
     */
    fun renderToPdfDocument(
        document: PrintableNoteDocument,
        spec: PaperRenderSpec,
        pageWidthPt: Int = 595,
        pageHeightPt: Int = 842,
        typeface: Typeface = Typeface.MONOSPACE
    ): PdfDocument {
        val safeW = pageWidthPt.coerceAtLeast(200)
        val safeH = pageHeightPt.coerceAtLeast(200)
        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(safeW, safeH, 1).create()
        val page = pdf.startPage(pageInfo)

        val canvas = page.canvas
        val drawScope = CanvasDrawScope()
        drawScope.draw(
            density = Density(1f),
            layoutDirection = LayoutDirection.Ltr,
            canvas = ComposeCanvas(canvas),
            size = Size(safeW.toFloat(), safeH.toFloat())
        ) {
            drawPaperBackdrop(
                drawScope = this,
                style = spec.paperStyle,
                isDarkContext = spec.isDarkContext,
                showRuledLines = spec.showRuledLines,
                showGrain = spec.showPaperGrain,
                grainSeed = spec.grainSeed
            )
        }

        drawNoteTextOnAndroidCanvas(
            canvas = canvas,
            width = safeW,
            height = safeH,
            document = document,
            inkPreset = spec.inkPreset,
            typeface = typeface
        )

        pdf.finishPage(page)
        return pdf
    }

    internal fun computeContentWidthPx(surfaceWidthPx: Int, horizontalMarginPx: Int): Int =
        (surfaceWidthPx - horizontalMarginPx * 2).coerceAtLeast(16)

    internal fun computeRuledLinePositions(
        startY: Float,
        endLimitY: Float,
        stepPx: Float
    ): List<Float> {
        val safeStep = stepPx.coerceAtLeast(8f)
        if (endLimitY <= startY) return emptyList()
        val positions = ArrayList<Float>()
        var y = startY
        while (y < endLimitY) {
            positions.add(y)
            y += safeStep
        }
        return positions
    }

    private fun drawNoteTextOnAndroidCanvas(
        canvas: Canvas,
        width: Int,
        height: Int,
        document: PrintableNoteDocument,
        inkPreset: InkColorPreset,
        typeface: Typeface
    ) {
        val marginX = (width * 0.08f).toInt().coerceIn(24, 96)
        val contentWidth = computeContentWidthPx(width, marginX)
        var cursorY = (height * 0.07f).coerceIn(24f, 96f)
        val bottomLimit = height - (height * 0.07f).coerceIn(24f, 96f)

        if (document.title.isNotBlank()) {
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkPreset.primaryInk.toArgb()
                textSize = (width * 0.042f).coerceIn(18f, 44f)
                this.typeface = Typeface.create(typeface, Typeface.BOLD)
            }
            val titleLayout = StaticLayout.Builder
                .obtain(document.title.trim(), 0, document.title.trim().length, titlePaint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, 1.15f)
                .build()
            canvas.save()
            canvas.translate(marginX.toFloat(), cursorY)
            titleLayout.draw(canvas)
            canvas.restore()
            cursorY += titleLayout.height + 10f
        }

        if (document.subtitle.isNotBlank() && cursorY < bottomLimit) {
            val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkPreset.secondaryInk.toArgb()
                textSize = (width * 0.026f).coerceIn(12f, 28f)
                this.typeface = Typeface.create(typeface, Typeface.ITALIC)
            }
            val subLayout = StaticLayout.Builder
                .obtain(document.subtitle.trim(), 0, document.subtitle.trim().length, subPaint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, 1.2f)
                .build()
            canvas.save()
            canvas.translate(marginX.toFloat(), cursorY)
            subLayout.draw(canvas)
            canvas.restore()
            cursorY += subLayout.height + 14f
        }

        if (document.body.text.isNotBlank() && cursorY < bottomLimit) {
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkPreset.primaryInk.toArgb()
                textSize = (width * 0.025f).coerceIn(11.5f, 26f)
                this.typeface = typeface
            }
            val bodyText = document.body.text
            val bodyLayout = StaticLayout.Builder
                .obtain(bodyText, 0, bodyText.length, bodyPaint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, 1.32f)
                .build()
            canvas.save()
            canvas.clipRect(marginX.toFloat(), cursorY, (width - marginX).toFloat(), bottomLimit)
            canvas.translate(marginX.toFloat(), cursorY)
            bodyLayout.draw(canvas)
            canvas.restore()
        }
    }
}
