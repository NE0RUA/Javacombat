package com.javacombat.app

import com.javacombat.app.engine.ArenaJavaInterpreter
import com.javacombat.app.model.ArenaLevel
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ArenaInterpreterTest {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private fun loadArenas(): List<ArenaLevel> {
        val candidates = listOf(
            File("src/main/assets/data/arena-levels.json"),
            File("app/src/main/assets/data/arena-levels.json"),
            File("../../data/arena-levels.json"),
        )
        val file = candidates.firstOrNull { it.exists() } ?: error("arena-levels.json not found")
        return json.decodeFromString(file.readText(Charsets.UTF_8))
    }

    @Test
    fun allElevenArenaSolutionsPass() {
        val arenas = loadArenas()
        assertEquals(11, arenas.size)
        for (level in arenas) {
            val res = ArenaJavaInterpreter.execute(level, level.solutionCode)
            assertTrue(
                "Level ${level.id} failed! error=${res.error}, final=(${res.finalX},${res.finalY}), gems=${res.gemsCollected}/${res.totalGems}, enemies=${res.allEnemiesDefeated}",
                res.passed,
            )
            assertTrue("Level ${level.id} should reach goal", res.reachedGoal)
            assertEquals("Level ${level.id} should collect all gems", res.totalGems, res.gemsCollected)
            assertTrue("Level ${level.id} should defeat all enemies", res.allEnemiesDefeated)
            assertTrue("Level ${level.id} should earn at least 2 stars", res.stars >= 2)
        }
    }

    @Test
    fun detectsChineseSemicolonAndMissingSemicolon() {
        val level = loadArenas().first()
        val cnSemi = ArenaJavaInterpreter.execute(level, "hero.moveRight()；")
        assertFalse(cnSemi.passed)
        assertNotNull(cnSemi.diagnostic)
        assertTrue(cnSemi.diagnostic!!.title.contains("全角分号"))

        val noSemi = ArenaJavaInterpreter.execute(level, "public class HeroAction { public void run(Hero hero) { hero.moveRight() } }")
        assertFalse(noSemi.passed)
        assertNotNull(noSemi.diagnostic)
        assertTrue(noSemi.diagnostic!!.title.contains("少了分号"))
    }

    @Test
    fun detectsPrivateFieldAccessAndIfAssignment() {
        val arenas = loadArenas()
        val vault = arenas.first { it.id == "arena-3-2" }
        val badAccess = vault.solutionCode.replace("acc.getBalance()", "acc.balance")
        val resPriv = ArenaJavaInterpreter.execute(vault, badAccess)
        assertFalse(resPriv.passed)
        assertNotNull(resPriv.error)
        assertTrue("Expected private access error, got ${resPriv.error}", resPriv.error!!.contains("private"))

        val door = arenas.first { it.id == "arena-2-1" }
        val badIf = door.solutionCode.replace("qian == ge", "qian = ge")
        val resIf = ArenaJavaInterpreter.execute(door, badIf)
        assertFalse(resIf.passed)
        assertNotNull(resIf.diagnostic)
    }

    @Test
    fun detectsInfiniteLoopGuard() {
        val level = loadArenas().first()
        val loopCode = """
            public class HeroAction {
                public void run(Hero hero) {
                    while (true) {
                        hero.moveRight();
                    }
                }
            }
        """.trimIndent()
        val res = ArenaJavaInterpreter.execute(level, loopCode)
        assertFalse(res.passed)
        assertTrue(res.error?.contains("死循环") == true || res.error?.contains("最大步数") == true)
    }
}
