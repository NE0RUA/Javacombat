package com.javacombat.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Zero-asset procedural WAV synthesizer backed by Android SoundPool.
 * Generates crisp iOS/RPG glass-chime waveforms asynchronously into cacheDir so cold start
 * never blocks the main UI thread, and releases cleanly on destroy.
 */
class SoundEngine(context: Context) {
    enum class Sfx {
        CLICK,
        TICK,
        MODAL_OPEN,
        MODAL_CLOSE,
        PAGE_TURN,
        STEP,
        GEM,
        ATTACK,
        CRIT,
        HURT,
        ERROR,
        SPELL,
        VICTORY,
        LEVEL_UP,
        CLEAR,
    }

    private val cacheDir = File(context.cacheDir, "jc_sfx").apply { mkdirs() }
    private val soundPool: SoundPool
    private val soundIds = ConcurrentHashMap<Sfx, Int>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    private var released = false

    @Volatile
    var enabled: Boolean = true

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        soundPool = SoundPool.Builder()
            .setMaxStreams(8)
            .setAudioAttributes(attrs)
            .build()
        scope.launch { preloadAll() }
    }

    fun play(sfx: Sfx, volume: Float = 0.85f) {
        if (!enabled || released) return
        val id = soundIds[sfx] ?: return
        runCatching { soundPool.play(id, volume, volume, 1, 0, 1.0f) }
    }

    fun release() {
        released = true
        scope.cancel()
        soundPool.release()
        soundIds.clear()
    }

    private fun preloadAll() {
        for (sfx in Sfx.entries) {
            if (released) return
            val wavFile = File(cacheDir, "${sfx.name.lowercase()}.wav")
            if (!wavFile.exists() || wavFile.length() < 44L) {
                val samples = synthesize(sfx)
                writeWav(wavFile, samples, SAMPLE_RATE)
            }
            if (!released) {
                soundIds[sfx] = soundPool.load(wavFile.absolutePath, 1)
            }
        }
    }

    private fun midiToHz(midi: Int): Double = 440.0 * 2.0.pow((midi - 69) / 12.0)

    private fun mixTone(
        buf: DoubleArray,
        startSec: Double,
        durSec: Double,
        startHz: Double,
        endHz: Double = startHz,
        amp: Double = 0.25,
        attackSec: Double = 0.005,
        triangle: Boolean = false,
    ) {
        val startIdx = (startSec * SAMPLE_RATE).toInt().coerceAtLeast(0)
        val count = (durSec * SAMPLE_RATE).toInt().coerceAtLeast(1)
        var phase = 0.0
        for (i in 0 until count) {
            val idx = startIdx + i
            if (idx >= buf.size) break
            val t = i.toDouble() / SAMPLE_RATE
            val frac = i.toDouble() / count
            val freq = if (endHz == startHz) startHz else startHz * (endHz / startHz).pow(frac)
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val wave = if (triangle) {
                val norm = (phase / (2.0 * PI)) % 1.0
                if (norm < 0.5) 4.0 * norm - 1.0 else 3.0 - 4.0 * norm
            } else {
                sin(phase)
            }
            val env = if (t < attackSec) (t / attackSec) else exp(-5.0 * (t - attackSec) / (durSec - attackSec).coerceAtLeast(0.01))
            buf[idx] += wave * amp * env
        }
    }

    private fun mixNoise(buf: DoubleArray, startSec: Double, durSec: Double, amp: Double) {
        val startIdx = (startSec * SAMPLE_RATE).toInt().coerceAtLeast(0)
        val count = (durSec * SAMPLE_RATE).toInt().coerceAtLeast(1)
        val rng = Random(42)
        var lp = 0.0
        for (i in 0 until count) {
            val idx = startIdx + i
            if (idx >= buf.size) break
            val frac = i.toDouble() / count
            val white = rng.nextDouble(-1.0, 1.0)
            lp = lp * 0.65 + white * 0.35
            val env = (1.0 - frac).pow(2.2)
            buf[idx] += lp * amp * env
        }
    }

    private fun synthesize(sfx: Sfx): DoubleArray {
        val dur = when (sfx) {
            Sfx.TICK -> 0.04
            Sfx.CLICK -> 0.08
            Sfx.STEP -> 0.11
            Sfx.PAGE_TURN -> 0.18
            Sfx.MODAL_CLOSE -> 0.20
            Sfx.MODAL_OPEN -> 0.34
            Sfx.ATTACK -> 0.20
            Sfx.HURT -> 0.26
            Sfx.ERROR -> 0.28
            Sfx.GEM -> 0.42
            Sfx.SPELL -> 0.58
            Sfx.CRIT -> 0.50
            Sfx.CLEAR -> 0.55
            Sfx.VICTORY -> 0.90
            Sfx.LEVEL_UP -> 1.00
        }
        val buf = DoubleArray((dur * SAMPLE_RATE).toInt())
        when (sfx) {
            Sfx.CLICK -> {
                mixTone(buf, 0.0, 0.06, 880.0, 440.0, 0.24, 0.002, triangle = true)
                mixNoise(buf, 0.0, 0.025, 0.08)
            }
            Sfx.TICK -> {
                mixTone(buf, 0.0, 0.03, 1320.0, 980.0, 0.16, 0.001)
            }
            Sfx.MODAL_OPEN -> {
                mixTone(buf, 0.0, 0.24, midiToHz(72), amp = 0.20, attackSec = 0.01)
                mixTone(buf, 0.045, 0.28, midiToHz(79), amp = 0.18, attackSec = 0.015, triangle = true)
            }
            Sfx.MODAL_CLOSE -> {
                mixTone(buf, 0.0, 0.16, midiToHz(79), midiToHz(74), 0.18, 0.006)
                mixTone(buf, 0.03, 0.15, midiToHz(74), amp = 0.10, triangle = true)
            }
            Sfx.PAGE_TURN -> {
                mixNoise(buf, 0.0, 0.12, 0.12)
                mixTone(buf, 0.03, 0.13, midiToHz(81), amp = 0.12)
            }
            Sfx.STEP -> {
                mixTone(buf, 0.0, 0.09, 310.0, 520.0, 0.22, 0.003, triangle = true)
                mixTone(buf, 0.0, 0.05, 620.0, amp = 0.09)
            }
            Sfx.GEM -> {
                mixTone(buf, 0.0, 0.26, midiToHz(81), amp = 0.22)
                mixTone(buf, 0.045, 0.30, midiToHz(88), amp = 0.20)
                mixTone(buf, 0.08, 0.32, midiToHz(93), amp = 0.12, triangle = true)
            }
            Sfx.ATTACK -> {
                mixNoise(buf, 0.0, 0.15, 0.24)
                mixTone(buf, 0.0, 0.13, 460.0, 170.0, 0.28, 0.003, triangle = true)
                mixTone(buf, 0.02, 0.09, 1240.0, 920.0, 0.13)
            }
            Sfx.CRIT -> {
                mixNoise(buf, 0.0, 0.16, 0.22)
                listOf(523.25, 659.25, 783.99, 1046.5).forEachIndexed { idx, f ->
                    mixTone(buf, idx * 0.04, 0.30, f, amp = 0.20, triangle = idx < 3)
                }
            }
            Sfx.HURT -> {
                mixTone(buf, 0.0, 0.22, 145.0, 52.0, 0.36, 0.004)
                mixTone(buf, 0.0, 0.16, 196.0, 132.0, 0.18, 0.005, triangle = true)
            }
            Sfx.ERROR -> {
                mixTone(buf, 0.0, 0.095, 280.0, 240.0, 0.26, 0.003, triangle = true)
                mixTone(buf, 0.085, 0.15, 195.0, 165.0, 0.28, 0.003, triangle = true)
            }
            Sfx.SPELL -> {
                listOf(74, 78, 81, 86, 88).forEachIndexed { idx, n ->
                    mixTone(buf, idx * 0.045, 0.34, midiToHz(n), amp = 0.17)
                }
            }
            Sfx.VICTORY -> {
                val notes = listOf(72, 76, 79, 83, 84)
                notes.forEachIndexed { idx, n ->
                    val last = idx == notes.lastIndex
                    mixTone(buf, idx * 0.085, if (last) 0.54 else 0.24, midiToHz(n), amp = if (last) 0.24 else 0.18, triangle = true)
                    if (last) mixTone(buf, idx * 0.085, 0.54, midiToHz(60), amp = 0.16)
                }
            }
            Sfx.LEVEL_UP -> {
                val notes = listOf(72, 74, 76, 79, 81, 84, 88)
                notes.forEachIndexed { idx, n ->
                    mixTone(buf, idx * 0.062, if (idx == notes.lastIndex) 0.55 else 0.22, midiToHz(n), amp = 0.18, triangle = idx % 2 == 1)
                }
            }
            Sfx.CLEAR -> {
                mixNoise(buf, 0.0, 0.36, 0.10)
                listOf(79, 76, 72, 67).forEachIndexed { idx, n ->
                    mixTone(buf, idx * 0.065, 0.30, midiToHz(n), amp = 0.18)
                }
            }
        }
        return buf
    }

    private fun writeWav(file: File, samples: DoubleArray, sampleRate: Int) {
        val pcm = ShortArray(samples.size) { i ->
            (samples[i].coerceIn(-0.98, 0.98) * 32767.0).toInt().toShort()
        }
        val dataSize = pcm.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(36 + dataSize)
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16)
            putShort(1) // PCM
            putShort(1) // mono
            putInt(sampleRate)
            putInt(sampleRate * 2)
            putShort(2)
            putShort(16)
            put("data".toByteArray())
            putInt(dataSize)
        }
        FileOutputStream(file).use { out ->
            out.write(header.array())
            val dataBuf = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
            for (s in pcm) dataBuf.putShort(s)
            out.write(dataBuf.array())
        }
    }

    companion object {
        private const val SAMPLE_RATE = 22050
    }
}
