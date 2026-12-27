package cn.javacombat.adventure

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

internal enum class Sfx {
    CLICK,
    TICK,
    MODAL_OPEN,
    MODAL_CLOSE,
    PAGE_TURN,
    SPLASH_CHIME,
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
 * Loads the exact studio-grade 44.1 kHz stereo OGG Vorbis SFX rendered from main's
 * Web Audio API engine (stereo hall reverb + dynamics compressor) directly from APK assets.
 */
internal object SoundFx {
    private val initialized = AtomicBoolean(false)
    private var pool: SoundPool? = null
    private val ids = ConcurrentHashMap<Sfx, Int>()
    private val idToSfx = ConcurrentHashMap<Int, Sfx>()
    private val loadedIds = ConcurrentHashMap.newKeySet<Int>()
    private val pendingOnce = ConcurrentHashMap<Sfx, Float>()
    @Volatile var enabled: Boolean = true

    fun init(context: Context) {
        if (!initialized.compareAndSet(false, true)) return
        val appCtx = context.applicationContext
        runCatching {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val sp = SoundPool.Builder()
                .setMaxStreams(8)
                .setAudioAttributes(attrs)
                .build()
            sp.setOnLoadCompleteListener { soundPool, sampleId, status ->
                if (status != 0) return@setOnLoadCompleteListener
                loadedIds.add(sampleId)
                val sfx = idToSfx[sampleId] ?: return@setOnLoadCompleteListener
                val pendingVol = pendingOnce.remove(sfx)
                if (pendingVol != null && enabled) {
                    val v = pendingVol.coerceIn(0f, 1f)
                    runCatching { soundPool.play(sampleId, v, v, 2, 0, 1f) }
                }
            }
            pool = sp
            for (effect in Sfx.entries) {
                val path = "sfx/${effect.name.lowercase()}.ogg"
                val id = runCatching {
                    appCtx.assets.openFd(path).use { afd ->
                        sp.load(afd, 1)
                    }
                }.getOrDefault(0)
                if (id > 0) {
                    ids[effect] = id
                    idToSfx[id] = effect
                }
            }
        }.onFailure {
            initialized.set(false)
        }
    }

    fun play(effect: Sfx, volume: Float = 1f) {
        if (!enabled) return
        val sp = pool ?: return
        val id = ids[effect] ?: return
        if (!loadedIds.contains(id)) return
        val v = volume.coerceIn(0f, 1f)
        runCatching { sp.play(id, v, v, 1, 0, 1f) }
    }

    fun playOnceLoaded(effect: Sfx, volume: Float = 1f) {
        if (!enabled) return
        val id = ids[effect]
        val sp = pool
        if (id != null && sp != null && loadedIds.contains(id)) {
            val v = volume.coerceIn(0f, 1f)
            runCatching { sp.play(id, v, v, 2, 0, 1f) }
        } else {
            pendingOnce[effect] = volume
        }
    }

    fun release() {
        pendingOnce.clear()
        loadedIds.clear()
        idToSfx.clear()
        ids.clear()
        runCatching { pool?.release() }
        pool = null
        initialized.set(false)
    }
}
