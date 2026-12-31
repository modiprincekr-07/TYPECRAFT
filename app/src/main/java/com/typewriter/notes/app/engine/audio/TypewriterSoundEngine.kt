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
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

enum class TypewriterSoundType(val fileName: String, val durationMs: Int) {
    KEY_CLICK("key_click_v3.wav", 54),
    SPACEBAR("spacebar_v3.wav", 68),
    CARRIAGE_STEP("carriage_step_v3.wav", 28),
    BACKSPACE("backspace_v3.wav", 46),
    NEWLINE_BELL("newline_bell_v3.wav", 280),
    CARRIAGE_RETURN("carriage_return_v3.wav", 155),
    PAPER_FEED("paper_feed_v3.wav", 78),
    SAVE_TICK("save_tick_v3.wav", 30)
}

enum class EnvelopeSoundType(val fileName: String, val durationMs: Int) {
    SEAL_CRACK("seal_crack_v1.wav", 120),
    PAPER_SLIDE("paper_slide_v1.wav", 260),
    PAPER_UNFOLD("paper_unfold_v1.wav", 240)
}

/**
 * Pure-Kotlin 16-bit 44.1kHz mono PCM WAV synthesizer generating authentic damped mechanical
 * typewriter acoustics (filtered noise bursts, metallic hammer pings, woody chassis thuds,
 * and dual-harmonic brass carriage-return bell) without external assets or digital blips.
 */
object WavSampleSynthesizer {
    const val SAMPLE_RATE_HZ = 44_100
    private const val TWO_PI = 2.0 * PI

    fun synthesizeWavBytes(type: TypewriterSoundType): ByteArray {
        val sampleCount = ((SAMPLE_RATE_HZ * type.durationMs) / 1000).coerceAtLeast(64)
        val pcm = ShortArray(sampleCount)
        var rngState = (type.ordinal + 1) * 0x45D9F3B

        // Paul Kellet 3-pole pink noise filter state for warm woody/mechanical body
        var b0 = 0.0
        var b1 = 0.0
        var b2 = 0.0
        // Simple 1-pole high-pass memory for crisp broadband click transients
        var prevWhite = 0.0
        var hpState = 0.0

        fun nextWhite(): Double {
            rngState = rngState xor (rngState shl 13)
            rngState = rngState xor (rngState ushr 17)
            rngState = rngState xor (rngState shl 5)
            return ((rngState and 0x7FFFFFFF).toDouble() / 0x7FFFFFFF.toDouble()) * 2.0 - 1.0
        }

        fun nextPink(white: Double): Double {
            b0 = 0.99765 * b0 + white * 0.0990460
            b1 = 0.96300 * b1 + white * 0.2965164
            b2 = 0.57000 * b2 + white * 1.0526913
            return ((b0 + b1 + b2 + white * 0.1848) * 0.24).coerceIn(-1.0, 1.0)
        }

        fun nextCrispNoise(white: Double): Double {
            hpState = 0.72 * (hpState + white - prevWhite)
            prevWhite = white
            return hpState.coerceIn(-1.0, 1.0)
        }

        for (i in 0 until sampleCount) {
            val t = i.toDouble() / SAMPLE_RATE_HZ.toDouble()
            val white = nextWhite()
            val pink = nextPink(white)
            val crisp = nextCrispNoise(white)

            val rawSample = when (type) {
                TypewriterSoundType.KEY_CLICK -> {
                    // Stage 1 (t=0): Finger keycap + linkage release snap
                    val keyCapBurst = (crisp * 0.65 + pink * 0.35) * exp(-t * 520.0) * 0.52
                    val linkageThump = sin(TWO_PI * 185.0 * t) * exp(-t * 190.0) * 0.26

                    // Stage 2 (t=4.8ms): Typebar hammer stamping ribbon/platen + cast-iron chassis thud
                    val tHit = t - 0.0048
                    val hammerImpact = if (tHit >= 0.0) {
                        val transientNoise = (crisp * 0.55 + pink * 0.45) * exp(-tHit * 440.0) * 0.92
                        // 2.2-3.8 kHz metallic hammer ping cluster (very short decay -> crisp clack, zero sine beep)
                        val metalPing = (
                            sin(TWO_PI * 2420.0 * tHit) * exp(-tHit * 360.0) * 0.28 +
                                sin(TWO_PI * 3180.0 * tHit) * exp(-tHit * 430.0) * 0.24 +
                                sin(TWO_PI * 3740.0 * tHit) * exp(-tHit * 510.0) * 0.18
                            )
                        // 140-220 Hz woody/iron chassis thud
                        val chassisThud = (
                            sin(TWO_PI * 156.0 * tHit) * exp(-tHit * 135.0) * 0.36 +
                                sin(TWO_PI * 212.0 * tHit) * exp(-tHit * 165.0) * 0.22
                            )
                        transientNoise + metalPing + chassisThud
                    } else {
                        0.0
                    }
                    tanh((keyCapBurst + linkageThump + hammerImpact) * 1.35) * 0.92
                }
                TypewriterSoundType.SPACEBAR -> {
                    // Heavier, deeper resonant spacebar clunk + escapement bar thump
                    val barClunk = (pink * 0.72 + crisp * 0.28) * exp(-t * 235.0) * 0.78
                    val heavyThud = (
                        sin(TWO_PI * 114.0 * t) * exp(-t * 88.0) * 0.48 +
                            sin(TWO_PI * 168.0 * t) * exp(-t * 118.0) * 0.30
                        )
                    val tLatch = t - 0.006
                    val latchClick = if (tLatch >= 0.0) {
                        (pink * 0.55 + crisp * 0.45) * exp(-tLatch * 380.0) * 0.42 +
                            sin(TWO_PI * 2280.0 * tLatch) * exp(-tLatch * 390.0) * 0.16
                    } else {
                        0.0
                    }
                    tanh((barClunk + heavyThud + latchClick) * 1.32) * 0.92
                }
                TypewriterSoundType.CARRIAGE_STEP -> {
                    val pawlSnap = (crisp * 0.68 + pink * 0.32) * exp(-t * 460.0) * 0.62
                    val pawlPing = sin(TWO_PI * 2650.0 * t) * exp(-t * 420.0) * 0.22
                    val bodyTap = sin(TWO_PI * 215.0 * t) * exp(-t * 220.0) * 0.20
                    tanh((pawlSnap + pawlPing + bodyTap) * 1.2) * 0.76
                }
                TypewriterSoundType.BACKSPACE -> {
                    // Dry mechanical reverse-escapement double click
                    val click1 = (crisp * 0.70 + pink * 0.30) * exp(-t * 490.0) * 0.74 +
                        sin(TWO_PI * 2740.0 * t) * exp(-t * 410.0) * 0.22 +
                        sin(TWO_PI * 192.0 * t) * exp(-t * 210.0) * 0.24
                    val t2 = t - 0.013
                    val click2 = if (t2 >= 0.0) {
                        (crisp * 0.60 + pink * 0.40) * exp(-t2 * 440.0) * 0.52 +
                            sin(TWO_PI * 3340.0 * t2) * exp(-t2 * 450.0) * 0.18
                    } else {
                        0.0
                    }
                    tanh((click1 + click2) * 1.28) * 0.88
                }
                TypewriterSoundType.NEWLINE_BELL -> {
                    // Crisp metallic brass typewriter Enter DING! (striker ping + dual harmonic resonance)
                    val strikerClick = crisp * exp(-t * 580.0) * 0.30 +
                        sin(TWO_PI * 4850.0 * t) * exp(-t * 320.0) * 0.22
                    val fundamental = sin(TWO_PI * 2140.0 * t) * exp(-t * 11.2) * 0.54
                    val harmonic2 = sin(TWO_PI * 4280.0 * t) * exp(-t * 16.5) * 0.28
                    val shimmer = sin(TWO_PI * 5720.0 * t) * exp(-t * 24.0) * 0.12
                    val subWarmth = sin(TWO_PI * 1070.0 * t) * exp(-t * 18.0) * 0.12
                    val fadeWindow = (1.0 - (i.toDouble() / sampleCount.toDouble())).let {
                        if (it < 0.10) it / 0.10 else 1.0
                    }
                    (strikerClick + fundamental + harmonic2 + shimmer + subWarmth) * fadeWindow * 0.90
                }
                TypewriterSoundType.CARRIAGE_RETURN -> {
                    // Crisp mechanical ratchet zip slide + solid end-stop clunk
                    val toothFreq = 92.0 - 34.0 * (t / 0.155)
                    val toothPulse = (0.5 + 0.5 * cos(TWO_PI * toothFreq * t)).let { it * it * it * it * it * it }
                    val slideEnv = exp(-t * 15.0) * (1.0 - exp(-t * 190.0))
                    val ratchetZip = ((crisp * 0.58 + pink * 0.42) + sin(TWO_PI * 2380.0 * t) * 0.18) *
                        toothPulse * slideEnv * 0.72
                    val tStop = t - 0.115
                    val endStopClunk = if (tStop >= 0.0) {
                        pink * exp(-tStop * 170.0) * 0.44 +
                            sin(TWO_PI * 164.0 * tStop) * exp(-tStop * 140.0) * 0.34
                    } else {
                        0.0
                    }
                    tanh((ratchetZip + endStopClunk) * 1.25) * 0.78
                }
                TypewriterSoundType.PAPER_FEED -> {
                    // Dry roller detent notch + paper friction rustle
                    val swish = pink * (1.0 - exp(-t * 140.0)) * exp(-t * 32.0) * 0.48
                    val notch1 = (crisp * 0.65 + pink * 0.35) * exp(-t * 420.0) * 0.36 +
                        sin(TWO_PI * 182.0 * t) * exp(-t * 160.0) * 0.22
                    val tNotch2 = t - 0.026
                    val notch2 = if (tNotch2 >= 0.0) {
                        (crisp * 0.60 + pink * 0.40) * exp(-tNotch2 * 400.0) * 0.32
                    } else {
                        0.0
                    }
                    tanh((swish + notch1 + notch2) * 1.2) * 0.74
                }
                TypewriterSoundType.SAVE_TICK -> {
                    val tick = (crisp * 0.7 + pink * 0.3) * exp(-t * 410.0) * 0.42 +
                        sin(TWO_PI * 1650.0 * t) * exp(-t * 350.0) * 0.20
                    tick * 0.62
                }
            }

            val clamped = (rawSample * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            pcm[i] = clamped.toShort()
        }

        return encodePcm16MonoWav(pcm, SAMPLE_RATE_HZ)
    }

    fun synthesizeEnvelopeWavBytes(type: EnvelopeSoundType): ByteArray {
        val sampleCount = ((SAMPLE_RATE_HZ * type.durationMs) / 1000).coerceAtLeast(64)
        val pcm = ShortArray(sampleCount)
        var rngState = (type.ordinal + 11) * 0x45D9F3B
        var b0 = 0.0
        var b1 = 0.0
        var b2 = 0.0
        var prevWhite = 0.0
        var hpState = 0.0

        fun nextWhite(): Double {
            rngState = rngState xor (rngState shl 13)
            rngState = rngState xor (rngState ushr 17)
            rngState = rngState xor (rngState shl 5)
            return ((rngState and 0x7FFFFFFF).toDouble() / 0x7FFFFFFF.toDouble()) * 2.0 - 1.0
        }

        fun nextPink(white: Double): Double {
            b0 = 0.99765 * b0 + white * 0.0990460
            b1 = 0.96300 * b1 + white * 0.2965164
            b2 = 0.57000 * b2 + white * 1.0526913
            return ((b0 + b1 + b2 + white * 0.1848) * 0.24).coerceIn(-1.0, 1.0)
        }

        fun nextCrisp(white: Double): Double {
            hpState = 0.72 * (hpState + white - prevWhite)
            prevWhite = white
            return hpState.coerceIn(-1.0, 1.0)
        }

        for (i in 0 until sampleCount) {
            val t = i.toDouble() / SAMPLE_RATE_HZ.toDouble()
            val white = nextWhite()
            val pink = nextPink(white)
            val crisp = nextCrisp(white)

            val rawSample = when (type) {
                EnvelopeSoundType.SEAL_CRACK -> {
                    val crack1 = (crisp * 0.75 + pink * 0.25) * exp(-t * 280.0) * 0.78 +
                        sin(TWO_PI * 1450.0 * t) * exp(-t * 220.0) * 0.32 +
                        sin(TWO_PI * 360.0 * t) * exp(-t * 140.0) * 0.28
                    val tSnap = t - 0.018
                    val snap2 = if (tSnap >= 0.0) {
                        (crisp * 0.80 + pink * 0.20) * exp(-tSnap * 320.0) * 0.64 +
                            sin(TWO_PI * 2180.0 * tSnap) * exp(-tSnap * 290.0) * 0.26
                    } else {
                        0.0
                    }
                    tanh((crack1 + snap2) * 1.35) * 0.88
                }
                EnvelopeSoundType.PAPER_SLIDE -> {
                    val env = (1.0 - exp(-t * 28.0)) * exp(-t * 9.5)
                    val flutter = 0.78 + 0.22 * sin(TWO_PI * 34.0 * t)
                    val rustle = (pink * 0.55 + crisp * 0.45) * env * flutter * 0.76
                    tanh(rustle * 1.25) * 0.78
                }
                EnvelopeSoundType.PAPER_UNFOLD -> {
                    val fold1 = (crisp * 0.58 + pink * 0.42) * (1.0 - exp(-t * 85.0)) * exp(-t * 24.0) * 0.65
                    val t2 = t - 0.085
                    val fold2 = if (t2 >= 0.0) {
                        (crisp * 0.64 + pink * 0.36) * (1.0 - exp(-t2 * 90.0)) * exp(-t2 * 22.0) * 0.70
                    } else {
                        0.0
                    }
                    tanh((fold1 + fold2) * 1.25) * 0.80
                }
            }

            val clamped = (rawSample * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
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
    private val envelopeSoundIds = HashMap<EnvelopeSoundType, Int>()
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
            val expectedNames = (
                TypewriterSoundType.entries.map { it.fileName } +
                    EnvelopeSoundType.entries.map { it.fileName }
                ).toSet()
            dir.listFiles()?.forEach { stale ->
                if (stale.name !in expectedNames) stale.delete()
            }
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
            for (envType in EnvelopeSoundType.entries) {
                val file = File(dir, envType.fileName)
                if (!file.exists() || file.length() < 44L) {
                    val bytes = WavSampleSynthesizer.synthesizeEnvelopeWavBytes(envType)
                    FileOutputStream(file).use { it.write(bytes) }
                }
                val id = soundPool.load(file.absolutePath, 1)
                synchronized(envelopeSoundIds) {
                    envelopeSoundIds[envType] = id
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

    fun playSealCrack() {
        playEnvelopeSound(EnvelopeSoundType.SEAL_CRACK, 0.90f)
    }

    fun playPaperSlide() {
        playEnvelopeSound(EnvelopeSoundType.PAPER_SLIDE, 0.76f)
    }

    fun playPaperUnfold() {
        playEnvelopeSound(EnvelopeSoundType.PAPER_UNFOLD, 0.78f)
    }

    private fun playEnvelopeSound(type: EnvelopeSoundType, gainScale: Float) {
        if (!isEnabled) return
        val safeVol = volume.coerceIn(0f, 1f)
        if (safeVol <= 0.01f) return
        if (audioManager != null && audioManager.ringerMode == AudioManager.RINGER_MODE_SILENT) {
            return
        }
        val sampleId = synchronized(envelopeSoundIds) { envelopeSoundIds[type] } ?: return
        val isReady = synchronized(loadedIds) { sampleId in loadedIds }
        if (!isReady) return
        val vol = (safeVol * gainScale).coerceIn(0f, 1f)
        soundPool.play(sampleId, vol, vol, 1, 0, 1.0f)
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
