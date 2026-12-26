package com.javacombat.app

import com.javacombat.app.model.ArenaLevel
import com.javacombat.app.model.CodingLab
import com.javacombat.app.model.CurriculumData
import com.javacombat.app.model.ExamPaper
import com.javacombat.app.model.Question
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AssetParsingTest {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private fun readAsset(name: String): String {
        val candidates = listOf(
            File("src/main/assets/data/$name"),
            File("app/src/main/assets/data/$name"),
            File("../data/$name"),
            File("../../data/$name"),
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("Could not locate $name in ${candidates.map { it.absolutePath }}")
        return file.readText(Charsets.UTF_8)
    }

    @Test
    fun parsesAllFiveRealDatasets() {
        val arenas = json.decodeFromString<List<ArenaLevel>>(readAsset("arena-levels.json"))
        val curriculum = json.decodeFromString<CurriculumData>(readAsset("curriculum.json"))
        val questions = json.decodeFromString<List<Question>>(readAsset("question-bank.json"))
        val papers = json.decodeFromString<List<ExamPaper>>(readAsset("papers.json"))
        val labs = json.decodeFromString<List<CodingLab>>(readAsset("labs.json"))

        assertEquals(11, arenas.size)
        assertEquals(9, curriculum.mainline.size)
        assertEquals(3, curriculum.extensions.size)
        assertEquals(48, curriculum.allUnits().sumOf { it.cards.size })
        assertEquals(641, questions.size)
        assertEquals(21, papers.size)
        assertEquals(38, labs.size)

        val tfQuestions = questions.filter { it.type == "tf" }
        assertTrue(tfQuestions.isNotEmpty())
        assertTrue(tfQuestions.all { it.answer == "true" || it.answer == "false" })

        val imageQuestions = questions.filter { it.images.isNotEmpty() }
        assertEquals(180, imageQuestions.size)
    }
}
