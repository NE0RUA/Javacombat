package com.javacombat.app.data

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.javacombat.app.model.ArenaLevel
import com.javacombat.app.model.CodingLab
import com.javacombat.app.model.CurriculumData
import com.javacombat.app.model.ExamPaper
import com.javacombat.app.model.Question
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

class AssetDataLoader(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val maxCacheKb: Int = ((Runtime.getRuntime().maxMemory() / 1024L) / 16L)
        .toInt()
        .coerceIn(4 * 1024, 24 * 1024)

    private val imageCache = object : LruCache<String, ImageBitmap>(maxCacheKb) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            return (value.width * value.height * 4) / 1024
        }
    }

    @Volatile private var cachedArenas: List<ArenaLevel>? = null
    @Volatile private var cachedCurriculum: CurriculumData? = null
    @Volatile private var cachedQuestions: List<Question>? = null
    @Volatile private var cachedPapers: List<ExamPaper>? = null
    @Volatile private var cachedLabs: List<CodingLab>? = null

    private fun readAssetText(path: String): String {
        return context.assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    suspend fun loadArenas(): List<ArenaLevel> = withContext(Dispatchers.IO) {
        cachedArenas ?: json.decodeFromString<List<ArenaLevel>>(readAssetText("data/arena-levels.json"))
            .sortedWith(compareBy({ it.isExtension }, { it.unitId }, { it.order }))
            .also { cachedArenas = it }
    }

    suspend fun loadCurriculum(): CurriculumData = withContext(Dispatchers.IO) {
        cachedCurriculum ?: json.decodeFromString<CurriculumData>(readAssetText("data/curriculum.json"))
            .also { cachedCurriculum = it }
    }

    suspend fun loadQuestions(): List<Question> = withContext(Dispatchers.IO) {
        cachedQuestions ?: json.decodeFromString<List<Question>>(readAssetText("data/question-bank.json"))
            .also { cachedQuestions = it }
    }

    suspend fun loadPapers(): List<ExamPaper> = withContext(Dispatchers.IO) {
        cachedPapers ?: json.decodeFromString<List<ExamPaper>>(readAssetText("data/papers.json"))
            .also { cachedPapers = it }
    }

    suspend fun loadLabs(): List<CodingLab> = withContext(Dispatchers.IO) {
        cachedLabs ?: json.decodeFromString<List<CodingLab>>(readAssetText("data/labs.json"))
            .also { cachedLabs = it }
    }

    /**
     * Maps raw JSON paths like "/media/p4_image8.png" to bundled lossless WebP assets ("media/p4_image8.webp").
     */
    fun resolveMediaAssetPath(rawPath: String): String {
        val fileName = rawPath.substringAfterLast('/').substringBeforeLast('.')
        return "media/$fileName.webp"
    }

    suspend fun loadMediaBitmap(rawPath: String): ImageBitmap? = withContext(Dispatchers.IO) {
        val assetPath = resolveMediaAssetPath(rawPath)
        imageCache.get(assetPath)?.let { return@withContext it }
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.assets.open(assetPath).use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > MAX_IMAGE_WIDTH_PX) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            context.assets.open(assetPath).use { stream ->
                val bmp = BitmapFactory.decodeStream(stream, null, decodeOpts) ?: return@runCatching null
                bmp.asImageBitmap().also { imageCache.put(assetPath, it) }
            }
        }.getOrNull()
    }

    companion object {
        private const val MAX_IMAGE_WIDTH_PX = 2048
    }
}
