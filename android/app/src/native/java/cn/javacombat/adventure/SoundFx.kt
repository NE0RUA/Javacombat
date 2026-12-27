package cn.javacombat.adventure

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.*

internal enum class Sfx {
    CLICK,
    TICK,
    MODAL_OPEN,
    MODAL_CLOSE,
    PAGE_TURN,
    STEP,
    COMPILE_RUN,
    SPELL,
    ATTACK,
    CRIT,
    SHIELD_BREAK,
    HURT,
    ERROR,
    VICTORY,
    LEVEL_UP,
    GEM,
    CLEAR,
}

/**
 * Zero-dependency procedural PCM synthesizer backed by a single SoundPool.
 * Generates compact 22.05 kHz 16-bit mono WAV clips once into cacheDir/sfx_v1 off the UI thread.
 */
internal object SoundFx {
    private const val SAMPLE_RATE = 22050
    private val initialized = AtomicBoolean(false)
    private var pool: SoundPool? = null
    private val ids = ConcurrentHashMap<Sfx, Int>()
    @Volatile var enabled: Boolean = true

    fun init(context: Context) {
        if (!initialized.compareAndSet(false, true)) return
        val appCtx = context.applicationContext
        runCatching {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val sp = SoundPool.Builder().setMaxStreams(6).setAudioAttributes(attrs).build()
            pool = sp
            val dir = File(appCtx.cacheDir, "sfx_v1").apply { mkdirs() }
            for (effect in Sfx.entries) {
                val wav = File(dir, "${effect.name.lowercase()}.wav")
                if (!wav.exists() || wav.length() < 64L) {
                    writeWav(wav, render(effect))
                }
                val id = sp.load(wav.absolutePath, 1)
                if (id > 0) ids[effect] = id
            }
        }.onFailure {
            initialized.set(false)
        }
    }

    fun play(effect: Sfx, volume: Float = 1f) {
        if (!enabled) return
        val sp = pool ?: return
        val id = ids[effect] ?: return
        val v = volume.coerceIn(0f, 1f)
        runCatching { sp.play(id, v, v, 1, 0, 1f) }
    }

    fun release() {
        runCatching { pool?.release() }
        pool = null
        ids.clear()
        initialized.set(false)
    }

    private fun midi(n: Int): Double = 440.0 * 2.0.pow((n - 69) / 12.0)

    private fun buf(durSec: Double): DoubleArray = DoubleArray((SAMPLE_RATE * durSec).toInt().coerceAtLeast(1))

    private fun addTone(
        dst: DoubleArray,
        freq: Double,
        endFreq: Double = freq,
        delay: Double = 0.0,
        dur: Double,
        gain: Double,
        wave: Int = 0, // 0=sine, 1=triangle, 2=saw
        attack: Double = 0.005,
    ) {
        val start = (delay * SAMPLE_RATE).toInt().coerceAtLeast(0)
        val len = (dur * SAMPLE_RATE).toInt().coerceAtLeast(1)
        val atk = (attack * SAMPLE_RATE).toInt().coerceAtLeast(1)
        var phase = 0.0
        for (i in 0 until len) {
            val idx = start + i
            if (idx >= dst.size) break
            val t = i.toDouble() / len
            val f = freq * (endFreq / freq).pow(t)
            phase += 2.0 * PI * f / SAMPLE_RATE
            val s = when (wave) {
                0 -> sin(phase)
                1 -> (2.0 / PI) * asin(sin(phase))
                else -> 2.0 * ((phase / (2.0 * PI)) - floor(0.5 + phase / (2.0 * PI)))
            }
            val env = if (i < atk) i.toDouble() / atk else (1.0 - (i - atk).toDouble() / (len - atk).coerceAtLeast(1)).pow(2.2)
            dst[idx] += s * env * gain
        }
    }

    private fun addNoise(dst: DoubleArray, delay: Double = 0.0, dur: Double, gain: Double, bright: Double = 0.45, seed: Int = 13) {
        val start = (delay * SAMPLE_RATE).toInt().coerceAtLeast(0)
        val len = (dur * SAMPLE_RATE).toInt().coerceAtLeast(1)
        var rng = seed * 1103515245 + 12345
        var lp = 0.0
        for (i in 0 until len) {
            val idx = start + i
            if (idx >= dst.size) break
            rng = rng * 1103515245 + 12345
            val w = ((rng ushr 16) and 0x7FFF) / 16384.0 - 1.0
            lp = lp * (1.0 - bright) + w * bright
            val t = i.toDouble() / len
            val env = (1.0 - t).pow(2.0) * min(1.0, i / (SAMPLE_RATE * 0.005))
            dst[idx] += lp * env * gain
        }
    }

    private fun render(sfx: Sfx): DoubleArray = when (sfx) {
        Sfx.CLICK -> buf(0.065).also {
            addTone(it, 880.0, 440.0, dur = 0.055, gain = 0.30, wave = 1, attack = 0.002)
            addNoise(it, dur = 0.02, gain = 0.10, bright = 0.7)
        }
        Sfx.TICK -> buf(0.032).also {
            addTone(it, 1320.0, 980.0, dur = 0.024, gain = 0.22, wave = 0, attack = 0.001)
        }
        Sfx.MODAL_OPEN -> buf(0.32).also {
            addTone(it, midi(72), dur = 0.24, gain = 0.22, wave = 0, attack = 0.012)
            addTone(it, midi(79), delay = 0.045, dur = 0.26, gain = 0.20, wave = 1, attack = 0.015)
        }
        Sfx.MODAL_CLOSE -> buf(0.20).also {
            addTone(it, midi(79), midi(74), dur = 0.16, gain = 0.20, wave = 0, attack = 0.006)
            addTone(it, midi(74), delay = 0.03, dur = 0.15, gain = 0.12, wave = 1)
        }
        Sfx.PAGE_TURN -> buf(0.16).also {
            addNoise(it, dur = 0.11, gain = 0.14, bright = 0.52, seed = 7)
            addTone(it, midi(81), delay = 0.03, dur = 0.12, gain = 0.13, wave = 0)
        }
        Sfx.STEP -> buf(0.095).also {
            addTone(it, 310.0, 520.0, dur = 0.085, gain = 0.26, wave = 1, attack = 0.003)
            addTone(it, 620.0, dur = 0.05, gain = 0.10, wave = 0)
        }
        Sfx.COMPILE_RUN -> buf(0.22).also {
            addTone(it, 330.0, 660.0, dur = 0.18, gain = 0.22, wave = 0, attack = 0.01)
            addTone(it, 495.0, 990.0, delay = 0.03, dur = 0.17, gain = 0.15, wave = 1, attack = 0.01)
        }
        Sfx.SPELL -> buf(0.56).also {
            intArrayOf(74, 78, 81, 86, 88).forEachIndexed { i, n ->
                addTone(it, midi(n), delay = i * 0.045, dur = 0.34, gain = 0.19, wave = 0, attack = 0.006)
                addTone(it, midi(n) * 2.0, delay = i * 0.045, dur = 0.16, gain = 0.06, wave = 1)
            }
        }
        Sfx.ATTACK -> buf(0.18).also {
            addNoise(it, dur = 0.13, gain = 0.34, bright = 0.65, seed = 29)
            addTone(it, 460.0, 160.0, dur = 0.13, gain = 0.38, wave = 1, attack = 0.003)
            addTone(it, 1240.0, 920.0, delay = 0.02, dur = 0.08, gain = 0.14, wave = 0)
        }
        Sfx.CRIT -> buf(0.54).also {
            addNoise(it, dur = 0.15, gain = 0.32, bright = 0.72, seed = 41)
            doubleArrayOf(523.25, 659.25, 783.99, 1046.5).forEachIndexed { i, f ->
                addTone(it, f, delay = i * 0.04, dur = if (i == 3) 0.38 else 0.24, gain = 0.24, wave = if (i == 3) 0 else 1)
            }
        }
        Sfx.SHIELD_BREAK -> buf(0.38).also {
            addNoise(it, dur = 0.22, gain = 0.30, bright = 0.85, seed = 61)
            intArrayOf(76, 83, 88).forEachIndexed { i, n ->
                addTone(it, midi(n), delay = i * 0.045, dur = 0.25, gain = 0.24, wave = 1)
            }
        }
        Sfx.HURT -> buf(0.26).also {
            addTone(it, 148.0, 52.0, dur = 0.22, gain = 0.48, wave = 0, attack = 0.004)
            addTone(it, 200.0, 130.0, dur = 0.16, gain = 0.24, wave = 1, attack = 0.005)
            addTone(it, 210.0, 140.0, dur = 0.14, gain = 0.10, wave = 2, attack = 0.005)
        }
        Sfx.ERROR -> buf(0.25).also {
            addTone(it, 280.0, 235.0, dur = 0.095, gain = 0.34, wave = 1, attack = 0.003)
            addTone(it, 195.0, 160.0, delay = 0.085, dur = 0.14, gain = 0.36, wave = 1, attack = 0.003)
        }
        Sfx.VICTORY -> buf(1.05).also {
            intArrayOf(72, 76, 79, 83, 84).forEachIndexed { i, n ->
                val last = i == 4
                addTone(it, midi(n), delay = i * 0.085, dur = if (last) 0.65 else 0.24, gain = if (last) 0.28 else 0.22, wave = 1)
                if (last) addTone(it, midi(60), delay = i * 0.085, dur = 0.65, gain = 0.18, wave = 0, attack = 0.02)
            }
        }
        Sfx.LEVEL_UP -> buf(1.02).also {
            intArrayOf(72, 74, 76, 79, 81, 84, 88).forEachIndexed { i, n ->
                val last = i == 6
                addTone(it, midi(n), delay = i * 0.062, dur = if (last) 0.58 else 0.22, gain = if (last) 0.28 else 0.20, wave = i % 2)
            }
        }
        Sfx.GEM -> buf(0.45).also {
            addTone(it, midi(81), dur = 0.25, gain = 0.24, wave = 0, attack = 0.003)
            addTone(it, midi(88), delay = 0.045, dur = 0.28, gain = 0.21, wave = 0, attack = 0.003)
            addTone(it, midi(93), delay = 0.08, dur = 0.32, gain = 0.12, wave = 1, attack = 0.003)
        }
        Sfx.CLEAR -> buf(0.56).also {
            addNoise(it, dur = 0.36, gain = 0.16, bright = 0.55, seed = 91)
            intArrayOf(79, 76, 72, 67).forEachIndexed { i, n ->
                addTone(it, midi(n), delay = i * 0.065, dur = 0.30, gain = 0.20, wave = 0)
            }
        }
    }

    private fun writeWav(file: File, samples: DoubleArray) {
        val dataBytes = samples.size * 2
        val header = ByteBuffer.allocate(44 + dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(36 + dataBytes)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16) // PCM chunk size
        header.putShort(1) // PCM format
        header.putShort(1) // mono
        header.putInt(SAMPLE_RATE)
        header.putInt(SAMPLE_RATE * 2) // byte rate
        header.putShort(2) // block align
        header.putShort(16) // bits per sample
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(dataBytes)
        for (s in samples) {
            val pcm = (s.coerceIn(-0.98, 0.98) * 32767.0).toInt().toShort()
            header.putShort(pcm)
        }
        FileOutputStream(file).use { it.write(header.array()) }
    }
}
