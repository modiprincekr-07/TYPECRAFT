package com.typewriter.notes.app.studio.envelope

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.res.ResourcesCompat
import com.typewriter.notes.app.R
import com.typewriter.notes.app.studio.paper.PaperStyleRegistry
import com.typewriter.notes.app.studio.productivity.SignatureStorage
import com.typewriter.notes.app.studio.render.PaperSurfaceRenderer
import com.typewriter.notes.app.studio.typography.VintageTypographyCatalog
import com.typewriter.notes.app.ui.theme.TypecraftColorPalette

/**
 * Offscreen PNG renderer for sharing a sealed or opened interactive envelope card
 * via [FileProvider] (`cacheDir/shared_cards/`).
 */
object EnvelopeCardRenderer {

    private const val EXPORT_WIDTH_PX = 1080
    private const val EXPORT_HEIGHT_PX = 1350

    fun renderToBitmap(
        context: Context,
        config: EnvelopeConfig,
        palette: TypecraftColorPalette,
        isOpened: Boolean
    ): Bitmap {
        val w = EXPORT_WIDTH_PX
        val h = EXPORT_HEIGHT_PX
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Studio desk background
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.backgroundPrimary.toArgb()
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        val courier = runCatching { ResourcesCompat.getFont(context, R.font.courier_prime_regular) }
            .getOrNull() ?: Typeface.MONOSPACE
        val specialElite = runCatching { ResourcesCompat.getFont(context, R.font.special_elite_regular) }
            .getOrNull() ?: courier
        val ibmPlex = runCatching { ResourcesCompat.getFont(context, R.font.ibm_plex_mono_regular) }
            .getOrNull() ?: Typeface.MONOSPACE

        val bodyTypeface = when (config.fontPresetId) {
            VintageTypographyCatalog.ID_DISTRESSED_ELITE -> specialElite
            VintageTypographyCatalog.ID_TECHNICAL_MONO -> ibmPlex
            VintageTypographyCatalog.ID_EDITORIAL_SERIF -> Typeface.SERIF
            VintageTypographyCatalog.ID_CLEAN_SANS -> Typeface.SANS_SERIF
            else -> courier
        }
        val titleTypeface = when (config.fontPresetId) {
            VintageTypographyCatalog.ID_ARCHIVAL_COURIER -> courier
            VintageTypographyCatalog.ID_TECHNICAL_MONO -> ibmPlex
            VintageTypographyCatalog.ID_EDITORIAL_SERIF -> Typeface.SERIF
            VintageTypographyCatalog.ID_CLEAN_SANS -> Typeface.SANS_SERIF
            else -> specialElite
        }

        val envLeft = w * 0.085f
        val envRight = w * 0.915f
        val envW = envRight - envLeft
        val envH = envW * 0.64f
        val envTop = if (isOpened) h * 0.56f else (h - envH) * 0.50f
        val envBottom = envTop + envH
        val envStyle = config.envelopeStyle

        // 1. If opened, draw emerging procedural paper sheet above/inside the envelope pocket
        if (isOpened) {
            val paperStyle = PaperStyleRegistry.resolveById(config.paperStyleId, palette)
            val inkPreset = VintageTypographyCatalog.resolveInkPreset(config.inkColorId, palette)

            val sheetLeft = envLeft + envW * 0.055f
            val sheetRight = envRight - envW * 0.055f
            val sheetW = (sheetRight - sheetLeft).toInt()
            val sheetTop = h * 0.09f
            val sheetBottom = envTop + envH * 0.30f
            val sheetH = (sheetBottom - sheetTop).toInt()

            val paperImg = ImageBitmap(sheetW, sheetH)
            val paperDrawScope = CanvasDrawScope()
            paperDrawScope.draw(
                density = Density(2.5f),
                layoutDirection = LayoutDirection.Ltr,
                canvas = ComposeCanvas(paperImg),
                size = Size(sheetW.toFloat(), sheetH.toFloat())
            ) {
                PaperSurfaceRenderer.drawPaperBackdrop(
                    drawScope = this,
                    style = paperStyle,
                    isDarkContext = palette.isDark,
                    showRuledLines = paperStyle.ruledLinesEnabled,
                    showGrain = true,
                    grainSeed = 1957
                )
            }

            // Drop shadow under emerging letter
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb(95, 0, 0, 0)
            }
            canvas.drawRoundRect(
                RectF(sheetLeft - 4f, sheetTop + 8f, sheetRight + 4f, sheetBottom),
                14f,
                14f,
                shadowPaint
            )
            canvas.drawBitmap(paperImg.asAndroidBitmap(), sheetLeft, sheetTop, null)

            // Draw letter content inside the emerging paper sheet
            val textPad = sheetW * 0.085f
            val textW = (sheetW - textPad * 2f).toInt()
            var cy = sheetTop + sheetW * 0.08f

            val recipient = config.receiverName.trim()
            if (recipient.isNotEmpty()) {
                val recPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = inkPreset.accentInk.toArgb()
                    textSize = 28f
                    typeface = Typeface.create(bodyTypeface, Typeface.ITALIC)
                }
                canvas.drawText("Dear $recipient,", sheetLeft + textPad, cy + 28f, recPaint)
                cy += 52f
            }

            val cleanTitle = config.title.trim()
            if (cleanTitle.isNotEmpty()) {
                val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = inkPreset.primaryInk.toArgb()
                    textSize = 42f
                    typeface = titleTypeface
                }
                val titleLayout = StaticLayout.Builder
                    .obtain(cleanTitle, 0, cleanTitle.length, titlePaint, textW)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(0f, 1.15f)
                    .build()
                canvas.save()
                canvas.translate(sheetLeft + textPad, cy)
                titleLayout.draw(canvas)
                canvas.restore()
                cy += titleLayout.height + 22f
            }

            val cleanMsg = config.messageText.trim().ifEmpty { "A quiet note sealed with ink." }
            val msgPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkPreset.primaryInk.toArgb()
                textSize = 31f
                typeface = bodyTypeface
            }
            val msgLayout = StaticLayout.Builder
                .obtain(cleanMsg, 0, cleanMsg.length, msgPaint, textW)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, 1.35f)
                .build()
            val maxMsgBottom = envTop - 24f
            canvas.save()
            canvas.clipRect(sheetLeft + textPad, cy, sheetRight - textPad, maxMsgBottom.coerceAtLeast(cy + 30f))
            canvas.translate(sheetLeft + textPad, cy)
            msgLayout.draw(canvas)
            canvas.restore()
            cy += minOf(msgLayout.height.toFloat(), (maxMsgBottom - cy).coerceAtLeast(30f)) + 20f

            val sender = config.senderName.trim()
            if (sender.isNotEmpty() && cy + 36f < envTop) {
                val sigPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = inkPreset.secondaryInk.toArgb()
                    textSize = 28f
                    typeface = Typeface.create(bodyTypeface, Typeface.ITALIC)
                }
                canvas.drawText("— $sender", sheetLeft + textPad, cy + 28f, sigPaint)
            }

            if (config.includeSignature) {
                val strokes = SignatureStorage.loadStrokes(context)
                if (strokes.isNotEmpty()) {
                    val sigW = sheetW * 0.30f
                    val sigH = sigW * 0.34f
                    val sigLeft = sheetRight - textPad - sigW
                    val sigTop = (envTop - sigH - 18f).coerceAtLeast(sheetTop + 40f)
                    SignatureStorage.drawSignatureOnCanvas(
                        canvas = canvas,
                        strokes = strokes,
                        left = sigLeft,
                        top = sigTop,
                        width = sigW,
                        height = sigH,
                        colorArgb = inkPreset.primaryInk.toArgb(),
                        strokeWidthPx = 3.2f
                    )
                }
            }
        }

        // 2. Envelope drop shadow + body
        val envShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(120, 0, 0, 0)
        }
        canvas.drawRoundRect(RectF(envLeft + 4f, envTop + 14f, envRight + 4f, envBottom + 14f), 20f, 20f, envShadow)

        val envRect = RectF(envLeft, envTop, envRight, envBottom)
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = envStyle.bodyColor.toArgb()
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(envRect, 18f, 18f, bodyPaint)

        // Optional Air Mail red/blue perimeter stripes
        if (envStyle.isAirmail) {
            drawAirmailStripes(canvas, envRect)
        }

        // Inner triangular pocket folds
        val liningPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = envStyle.liningColor.toArgb()
            alpha = 110
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        val pocketPath = Path().apply {
            moveTo(envLeft, envBottom)
            lineTo(w * 0.5f, envTop + envH * 0.45f)
            lineTo(envRight, envBottom)
        }
        canvas.drawPath(pocketPath, liningPaint)

        // Top flap (pointing up when opened, down over pocket when sealed)
        val flapPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = envStyle.flapColor.toArgb()
            style = Paint.Style.FILL
        }
        val flapPath = Path().apply {
            moveTo(envLeft, envTop)
            lineTo(envRight, envTop)
            if (isOpened) {
                lineTo(w * 0.5f, envTop - envH * 0.44f)
            } else {
                lineTo(w * 0.5f, envTop + envH * 0.56f)
            }
            close()
        }
        canvas.drawPath(flapPath, flapPaint)
        canvas.drawPath(flapPath, liningPaint)

        // Receiver & sender address lines on envelope front
        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = envStyle.textColor.toArgb()
            textSize = 30f
            typeface = bodyTypeface
            textAlign = Paint.Align.CENTER
        }
        val recLabel = config.receiverName.trim()
        if (recLabel.isNotEmpty()) {
            val recY = if (isOpened) envTop + envH * 0.64f else envBottom - envH * 0.17f
            canvas.drawText("For $recLabel", w * 0.5f, recY, labelPaint)
        }

        // Wax seal when sealed
        if (!isOpened) {
            val cx = w * 0.5f
            val cy = envTop + envH * 0.54f
            val radius = envW * 0.085f
            val seal = config.waxSealStyle

            canvas.drawCircle(cx, cy + 6f, radius + 3f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb(110, 0, 0, 0)
            })
            canvas.drawCircle(cx, cy, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = seal.rimColor.toArgb()
            })
            canvas.drawCircle(cx, cy, radius * 0.84f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = seal.waxColor.toArgb()
            })
            canvas.drawCircle(cx, cy, radius * 0.72f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = seal.rimColor.toArgb()
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
            })
            val initialPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = seal.emblemColor.toArgb()
                textSize = radius * 0.72f
                typeface = Typeface.create(titleTypeface, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val fm = initialPaint.fontMetrics
            val textY = cy - (fm.ascent + fm.descent) * 0.5f
            canvas.drawText(config.sanitizedSealInitial(), cx, textY, initialPaint)
        }

        // Bottom watermark
        val wmPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.inkMuted.toArgb()
            textSize = 22f
            letterSpacing = 0.08f
            typeface = ibmPlex
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Typed on Typewriter Notes", w * 0.5f, h - 42f, wmPaint)

        return bitmap
    }

    private fun drawAirmailStripes(canvas: Canvas, rect: RectF) {
        val red = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(179, 56, 47) }
        val blue = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(40, 85, 138) }
        val band = 14f
        val step = 34f
        var x = rect.left + 12f
        var idx = 0
        while (x < rect.right - 22f) {
            val paint = if (idx % 2 == 0) red else blue
            canvas.drawRect(x, rect.top, x + 18f, rect.top + band, paint)
            canvas.drawRect(x, rect.bottom - band, x + 18f, rect.bottom, paint)
            x += step
            idx++
        }
    }
}
