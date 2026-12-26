package com.typewriter.notes.app.engine.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import androidx.compose.ui.text.input.TextFieldValue
import com.typewriter.notes.app.engine.editor.CaretTracker
import com.typewriter.notes.app.engine.editor.TypewriterInputEvent
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

enum class TypewriterSoundType(val fileName: String, val durationMs: Int) {
    KEY_CLICK("key_click_v2.wav", 48),
    SPACEBAR("spacebar_v2.wav", 62),
    CARRIAGE_STEP("carriage_step_v2.wav", 26),
    BACKSPACE("backspace_v2.wav", 44),
    NEWLINE_BELL("newline_bell_v2.wav", 220),
    CARRIAGE_RETURN("carriage_return_v2.wav", 125),
    PAPER_FEED("paper_feed_v2.wav", 74),
    SAVE_TICK("save_tick_v2.wav", 28)
}

/**
 * Pure-Kotlin 16-bit 44.1kHz mono PCM WAV synthesizer generating authentic damped mechanical
 * typewriter acoustics without external assets or arcade tones.
 */
object WavSampleSynthesizer {
    const val SAMPLE_RATE_HZ = 44_100
    private const val TWO_PI = 2.0 * PI

    fun synthesizeWavBytes(type: TypewriterSoundType): ByteArray {
        val sampleCount = ((SAMPLE_RATE_HZ * type.durationMs) / 1000).coerceAtLeast(64)
        val pcm = ShortArray(sampleCount)
        var rngState = (type.ordinal + 1) * 0x45D9F3B

        fun nextNoise(): Double {
            rngState = rngState xor (rngState shl 13)
            rngState = rngState xor (rngState ushr 17)
            rngState = rngState xor (rngState shl 5)
            return ((rngState and 0x7FFFFFFF).toDouble() / 0x7FFFFFFF.toDouble()) * 2.0 - 1.0
        }

        for (i in 0 until sampleCount) {
            val t = i.toDouble() / SAMPLE_RATE_HZ.toDouble()
            val sample = when (type) {
                TypewriterSoundType.KEY_CLICK -> {
                    // Punchy retro typewriter key-arm clack: crisp strike crack + cast chassis resonance
                    val strikerSnap = nextNoise() * exp(-t * 280.0) * 0.86
                    val chassisBody = sin(TWO_PI * 195.0 * t) * exp(-t * 95.0) * 0.56
                    val metalClick = sin(TWO_PI * 1560.0 * t) * exp(-t * 180.0) * 0.44
                    val paperThud = sin(TWO_PI * 88.0 * t) * exp(-t * 72.0) * 0.36
                    (strikerSnap + chassisBody + metalClick + paperThud) * 0.86
                }
                TypewriterSoundType.SPACEBAR -> {
                    // Heavy mechanical spacebar lever thump + muted frame rattle
                    val barThud = sin(TWO_PI * 112.0 * t) * exp(-t * 68.0) * 0.72
                    val mutedClack = nextNoise() * exp(-t * 210.0) * 0.48
                    val frameRes = sin(TWO_PI * 265.0 * t) * exp(-t * 95.0) * 0.36
                    (barThud + mutedClack + frameRes) * 0.84
                }
                TypewriterSoundType.CARRIAGE_STEP -> {
                    val pawlClick = sin(TWO_PI * 2250.0 * t) * exp(-t * 290.0) * 0.50 +
                        nextNoise() * exp(-t * 360.0) * 0.42
                    val bodyTap = sin(TWO_PI * 340.0 * t) * exp(-t * 170.0) * 0.28
                    (pawlClick + bodyTap) * 0.70
                }
                TypewriterSoundType.BACKSPACE -> {
                    // Crisp double-tooth reverse escapement pawl ratchet
                    val t2 = (t - 0.012).coerceAtLeast(0.0)
                    val secondClick = if (t >= 0.012) {
                        (sin(TWO_PI * 1940.0 * t2) * exp(-t2 * 220.0) * 0.58 +
                            nextNoise() * exp(-t2 * 320.0) * 0.40)
                    } else {
                        0.0
                    }
                    val firstClick = sin(TWO_PI * 1180.0 * t) * exp(-t * 210.0) * 0.56 +
                        nextNoise() * exp(-t * 290.0) * 0.44
                    (firstClick + secondClick) * 0.82
                }
                TypewriterSoundType.NEWLINE_BELL -> {
                    // Bright metallic vintage brass carriage-return DING!
                    val bellAttack = nextNoise() * exp(-t * 360.0) * 0.24
                    val fundamental = sin(TWO_PI * 2040.0 * t) * exp(-t * 13.5) * 0.58
                    val partial1 = sin(TWO_PI * 3460.0 * t) * exp(-t * 19.0) * 0.30
                    val partial2 = sin(TWO_PI * 4920.0 * t) * exp(-t * 28.0) * 0.16
                    val fadeOut = (1.0 - (i.toDouble() / sampleCount.toDouble())).coerceIn(0.0, 1.0)
                    (bellAttack + fundamental + partial1 + partial2) * fadeOut * 0.86
                }
                TypewriterSoundType.CARRIAGE_RETURN -> {
                    // Subtle mechanical ratchet roll along guide rail
                    val toothFreq = 62.0
                    val pulse = (0.5 + 0.5 * cos(TWO_PI * toothFreq * t)).let { it * it * it * it }
                    val env = exp(-t * 18.0) * (1.0 - exp(-t * 140.0))
                    val rattle = (nextNoise() * 0.55 + sin(TWO_PI * 520.0 * t) * 0.45) * pulse * env
                    rattle * 0.52
                }
                TypewriterSoundType.PAPER_FEED -> {
                    // Dry roller grip swish + gentle indexing detent
                    val rollerSwish = nextNoise() * (1.0 - exp(-t * 90.0)) * exp(-t * 26.0) * 0.42
                    val notchBump = sin(TWO_PI * 190.0 * t) * exp(-t * 110.0) * 0.30 +
                        sin(TWO_PI * 760.0 * t) * exp(-t * 220.0) * 0.16
                    (rollerSwish + notchBump) * 0.58
                }
                TypewriterSoundType.SAVE_TICK -> {
                    val tick = sin(TWO_PI * 980.0 * t) * exp(-t * 280.0) * 0.35 +
                        sin(TWO_PI * 420.0 * t) * exp(-t * 180.0) * 0.22
                    tick * 0.45
                }
            }

            val clamped = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            pcm[i] = clamped.toShort()
        }

        return encodePcm16MonoWav(pcm, SAMPLE_RATE_HZ)
    }

    internal fun encodePcm16MonoWav(samples: ShortArray, sampleRate: Int): ByteArray {
        val dataSize = samples.size * 2
        val totalSize = 44 + dataSize
        val out = ByteArray(totalSize)

        fun writeAscii(offset: Int, text: String) {
            for (i in text.indices) out[offset + i] = text[i].code.toByte()
        }

        fun writeIntLE(offset: Int, value: Int) {
            out[offset] = (value and 0xFF).toByte()
            out[offset + 1] = ((value ushr 8) and 0xFF).toByte()
            out[offset + 2] = ((value ushr 16) and 0xFF).toByte()
            out[offset + 3] = ((value ushr 24) and 0xFF).toByte()
        }

        fun writeShortLE(offset: Int, value: Int) {
            out[offset] = (value and 0xFF).toByte()
            out[offset + 1] = ((value ushr 8) and 0xFF).toByte()
        }

        writeAscii(0, "RIFF")
        writeIntLE(4, 36 + dataSize)
        writeAscii(8, "WAVE")
        writeAscii(12, "fmt ")
        writeIntLE(16, 16) // PCM chunk size
        writeShortLE(20, 1) // PCM format
        writeShortLE(22, 1) // Mono
        writeIntLE(24, sampleRate)
        writeIntLE(28, sampleRate * 2) // Byte rate
        writeShortLE(32, 2) // Block align
        writeShortLE(34, 16) // Bits per sample
        writeAscii(36, "data")
        writeIntLE(40, dataSize)

        var idx = 44
        for (s in samples) {
            val v = s.toInt()
            out[idx++] = (v and 0xFF).toByte()
            out[idx++] = ((v ushr 8) and 0xFF).toByte()
        }
        return out
    }
}

/**
 * Classifies committed keystrokes for mechanical sound playback, suppressing duplicate
 * IME composition events and multi-character paste operations.
 */
object TypewriterSoundInputClassifier {

    fun classifyCommittedEdit(
        previous: TextFieldValue,
        incoming: TextFieldValue
    ): TypewriterSoundType? {
        return when (CaretTracker.classifyInputEvent(previous, incoming)) {
            TypewriterInputEvent.CHAR_INSERT,
            TypewriterInputEvent.SELECTION_REPLACEMENT -> TypewriterSoundType.KEY_CLICK
            TypewriterInputEvent.SPACE -> TypewriterSoundType.SPACEBAR
            TypewriterInputEvent.BACKSPACE -> TypewriterSoundType.BACKSPACE
            TypewriterInputEvent.ENTER -> TypewriterSoundType.NEWLINE_BELL
            TypewriterInputEvent.BULK_PASTE,
            TypewriterInputEvent.NONE -> null
        }
    }
}

/**
 * Low-latency [SoundPool] audio engine preloading synthesized mechanical typewriter samples
 * off the main thread and respecting Android silent/vibrate modes and user volume.
 */
class TypewriterSoundEngine(
    context: Context,
    scope: CoroutineScope
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(16)
        .setAudioAttributes(
            AudioAttributes.Builder()
                // Use USAGE_MEDIA so retro typewriter sounds remain reliably audible on speakers & headphones
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val soundIds = HashMap<TypewriterSoundType, Int>()
    private val loadedIds = HashSet<Int>()

    @Volatile
    var isEnabled: Boolean = true

    @Volatile
    var volume: Float = 0.88f

    init {
        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                synchronized(loadedIds) {
                    loadedIds.add(sampleId)
                }
            }
        }

        scope.launch(Dispatchers.IO) {
            val dir = File(appContext.cacheDir, "typewriter_sounds").apply { mkdirs() }
            for (type in TypewriterSoundType.entries) {
                val file = File(dir, type.fileName)
                if (!file.exists() || file.length() < 44L) {
                    val bytes = WavSampleSynthesizer.synthesizeWavBytes(type)
                    FileOutputStream(file).use { it.write(bytes) }
                }
                val id = soundPool.load(file.absolutePath, 1)
                synchronized(soundIds) {
                    soundIds[type] = id
                }
            }
        }
    }

    fun playKeystroke(type: TypewriterSoundType) {
        if (!isEnabled) return
        val safeVol = volume.coerceIn(0f, 1f)
        if (safeVol <= 0.01f) return
        // Only suppress when device is explicitly in Silent mode; allow normal & vibrate modes
        if (audioManager != null && audioManager.ringerMode == AudioManager.RINGER_MODE_SILENT) {
            return
        }

        if (type == TypewriterSoundType.NEWLINE_BELL) {
            playSample(TypewriterSoundType.NEWLINE_BELL, (safeVol * 0.96f).coerceIn(0f, 1f), pitch = 1.0f)
            playSample(TypewriterSoundType.CARRIAGE_RETURN, (safeVol * 0.78f).coerceIn(0f, 1f), pitch = 0.98f)
            playSample(TypewriterSoundType.PAPER_FEED, (safeVol * 0.58f).coerceIn(0f, 1f), pitch = 0.98f)
            return
        }

        val gain = when (type) {
            TypewriterSoundType.SPACEBAR -> (safeVol * 0.92f).coerceIn(0f, 1f)
            TypewriterSoundType.CARRIAGE_STEP -> (safeVol * 0.44f).coerceIn(0f, 1f)
            TypewriterSoundType.BACKSPACE -> (safeVol * 0.88f).coerceIn(0f, 1f)
            TypewriterSoundType.PAPER_FEED -> (safeVol * 0.65f).coerceIn(0f, 1f)
            TypewriterSoundType.SAVE_TICK -> (safeVol * 0.45f).coerceIn(0f, 1f)
            TypewriterSoundType.CARRIAGE_RETURN -> (safeVol * 0.80f).coerceIn(0f, 1f)
            else -> safeVol
        }
        val pitch = when (type) {
            TypewriterSoundType.KEY_CLICK -> 0.94f + Random.nextFloat() * 0.12f
            TypewriterSoundType.SPACEBAR -> 0.96f + Random.nextFloat() * 0.08f
            TypewriterSoundType.CARRIAGE_STEP -> 0.95f + Random.nextFloat() * 0.10f
            TypewriterSoundType.BACKSPACE -> 0.97f + Random.nextFloat() * 0.06f
            TypewriterSoundType.PAPER_FEED -> 0.96f + Random.nextFloat() * 0.08f
            else -> 1.0f
        }
        playSample(type, gain, pitch)

        if (type == TypewriterSoundType.KEY_CLICK || type == TypewriterSoundType.SPACEBAR) {
            playSample(
                TypewriterSoundType.CARRIAGE_STEP,
                safeVol * 0.26f,
                0.95f + Random.nextFloat() * 0.10f
            )
        }
    }

    fun playPaperFeed() {
        playKeystroke(TypewriterSoundType.PAPER_FEED)
    }

    fun playCarriageMovement() {
        playKeystroke(TypewriterSoundType.CARRIAGE_RETURN)
    }

    private fun playSample(type: TypewriterSoundType, gain: Float, pitch: Float) {
        val sampleId = synchronized(soundIds) { soundIds[type] } ?: return
        val isReady = synchronized(loadedIds) { sampleId in loadedIds }
        if (!isReady) return
        val vol = gain.coerceIn(0f, 1f)
        soundPool.play(sampleId, vol, vol, 1, 0, pitch.coerceIn(0.8f, 1.25f))
    }

    fun release() {
        soundPool.release()
    }
}
