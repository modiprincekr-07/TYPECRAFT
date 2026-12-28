package com.typewriter.notes.app.studio.productivity

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.runtime.Immutable
import com.typewriter.notes.app.data.repository.BackupSerializer
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

@Immutable
data class SignaturePoint(
    val x: Float,
    val y: Float
)

@Immutable
data class SignatureStroke(
    val points: List<SignaturePoint>
)

/**
 * Lightweight local storage for user handwritten signature strokes (JSON vector paths + PNG stamp)
 * saved under `filesDir/signatures/` with zero cloud dependencies.
 */
object SignatureStorage {

    private const val SIGNATURE_DIR = "signatures"
    private const val SIGNATURE_JSON_FILE = "user_signature.json"
    private const val SIGNATURE_PNG_FILE = "user_signature.png"
    private const val PNG_WIDTH_PX = 480
    private const val PNG_HEIGHT_PX = 160

    fun serializeStrokes(strokes: List<SignatureStroke>): String {
        val sb = StringBuilder(strokes.size * 64 + 16)
        sb.append('[')
        var firstStroke = true
        for (stroke in strokes) {
            if (stroke.points.isEmpty()) continue
            if (!firstStroke) sb.append(',')
            firstStroke = false
            sb.append('[')
            stroke.points.forEachIndexed { j, pt ->
                if (j > 0) sb.append(',')
                sb.append("{\"x\":")
                sb.append(String.format(Locale.US, "%.4f", pt.x.coerceIn(0f, 1f)))
                sb.append(",\"y\":")
                sb.append(String.format(Locale.US, "%.4f", pt.y.coerceIn(0f, 1f)))
                sb.append('}')
            }
            sb.append(']')
        }
        sb.append(']')
        return sb.toString()
    }

    fun deserializeStrokes(raw: String?): List<SignatureStroke> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val root = BackupSerializer.parseJsonArray(raw)
            root.mapNotNull { strokeEntry ->
                val pts = strokeEntry as? List<*> ?: return@mapNotNull null
                val parsedPts = pts.mapNotNull { ptEntry ->
                    val obj = ptEntry as? Map<*, *> ?: return@mapNotNull null
                    val x = (obj["x"] as? Number)?.toFloat() ?: return@mapNotNull null
                    val y = (obj["y"] as? Number)?.toFloat() ?: return@mapNotNull null
                    SignaturePoint(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f))
                }
                if (parsedPts.isEmpty()) null else SignatureStroke(parsedPts)
            }
        }.getOrDefault(emptyList())
    }

    fun saveSignature(
        context: Context,
        strokes: List<SignatureStroke>,
        inkColorArgb: Int = AndroidColor.rgb(34, 30, 26)
    ): Result<File> = runCatching {
        val cleanStrokes = strokes.filter { it.points.isNotEmpty() }
        val dir = File(context.filesDir, SIGNATURE_DIR).apply { mkdirs() }
        val jsonFile = File(dir, SIGNATURE_JSON_FILE)
        val pngFile = File(dir, SIGNATURE_PNG_FILE)

        if (cleanStrokes.isEmpty()) {
            if (jsonFile.exists()) jsonFile.delete()
            if (pngFile.exists()) pngFile.delete()
            return@runCatching pngFile
        }

        jsonFile.writeText(serializeStrokes(cleanStrokes), Charsets.UTF_8)

        val bitmap = Bitmap.createBitmap(PNG_WIDTH_PX, PNG_HEIGHT_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawSignatureOnCanvas(
            canvas = canvas,
            strokes = cleanStrokes,
            left = 12f,
            top = 12f,
            width = PNG_WIDTH_PX - 24f,
            height = PNG_HEIGHT_PX - 24f,
            colorArgb = inkColorArgb,
            strokeWidthPx = 4.2f
        )
        try {
            FileOutputStream(pngFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
        } finally {
            bitmap.recycle()
        }
        pngFile
    }

    fun loadStrokes(context: Context): List<SignatureStroke> {
        val jsonFile = File(File(context.filesDir, SIGNATURE_DIR), SIGNATURE_JSON_FILE)
        if (!jsonFile.exists()) return emptyList()
        return runCatching {
            deserializeStrokes(jsonFile.readText(Charsets.UTF_8))
        }.getOrDefault(emptyList())
    }

    fun hasSavedSignature(context: Context): Boolean {
        val jsonFile = File(File(context.filesDir, SIGNATURE_DIR), SIGNATURE_JSON_FILE)
        return jsonFile.exists() && loadStrokes(context).isNotEmpty()
    }

    fun clearSignature(context: Context) {
        val dir = File(context.filesDir, SIGNATURE_DIR)
        File(dir, SIGNATURE_JSON_FILE).delete()
        File(dir, SIGNATURE_PNG_FILE).delete()
    }

    fun drawSignatureOnCanvas(
        canvas: Canvas,
        strokes: List<SignatureStroke>,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        colorArgb: Int,
        strokeWidthPx: Float
    ) {
        if (strokes.isEmpty() || width <= 2f || height <= 2f) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorArgb
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = strokeWidthPx.coerceAtLeast(0.8f)
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorArgb
            style = Paint.Style.FILL
        }
        val path = Path()

        for (stroke in strokes) {
            val pts = stroke.points
            if (pts.isEmpty()) continue
            if (pts.size == 1) {
                val px = left + pts[0].x * width
                val py = top + pts[0].y * height
                canvas.drawCircle(px, py, paint.strokeWidth * 0.6f, dotPaint)
                continue
            }
            path.reset()
            val p0x = left + pts[0].x * width
            val p0y = top + pts[0].y * height
            path.moveTo(p0x, p0y)
            for (i in 1 until pts.size) {
                val prev = pts[i - 1]
                val cur = pts[i]
                val prevX = left + prev.x * width
                val prevY = top + prev.y * height
                val curX = left + cur.x * width
                val curY = top + cur.y * height
                val midX = (prevX + curX) * 0.5f
                val midY = (prevY + curY) * 0.5f
                path.quadTo(prevX, prevY, midX, midY)
            }
            val last = pts.last()
            path.lineTo(left + last.x * width, top + last.y * height)
            canvas.drawPath(path, paint)
        }
    }
}
