package com.javacombat.app.engine

import com.javacombat.app.model.ArenaLevel

data class ArenaEnemyState(
    val x: Int,
    val y: Int,
    val name: String,
    var hp: Int,
    val maxHp: Int,
    val kind: String,
    var alive: Boolean = true,
)

data class ArenaEvent(
    val type: String,
    val x: Int,
    val y: Int,
    val detail: String,
    val vars: Map<String, String> = emptyMap(),
)

data class ArenaExecutionResult(
    val passed: Boolean,
    val reachedGoal: Boolean,
    val gemsCollected: Int,
    val totalGems: Int,
    val allEnemiesDefeated: Boolean,
    val stars: Int,
    val studentLines: Int,
    val optimalLines: Int,
    val finalX: Int,
    val finalY: Int,
    val events: List<ArenaEvent>,
    val consoleOutput: List<String>,
    val vars: Map<String, String>,
    val error: String? = null,
    val diagnostic: TranslatedJavaError? = null,
)

/**
 * Kotlin port of java-sdk/arena-sdk/src/javacombat/arena/GridWorld.java and Hero.java.
 */
class ArenaWorld(level: ArenaLevel) {
    val width: Int
    val height: Int
    val cells: Array<CharArray>
    var startX: Int = 0
    var startY: Int = 0
    var goalX: Int = 0
    var goalY: Int = 0
    val gems = linkedSetOf<String>()
    var totalGems: Int = 0
    val doors = linkedMapOf<String, Int>()
    val openedDoors = linkedSetOf<String>()
    val enemies = mutableListOf<ArenaEnemyState>()
    val events = mutableListOf<ArenaEvent>()
    val vars = linkedMapOf<String, String>()
    val consoleOutput = mutableListOf<String>()
    val maxSteps: Int = 200
    var steps: Int = 0

    var heroX: Int
    var heroY: Int
    var heroHp: Int = 100
    var collectedGems: Int = 0

    init {
        val rows = level.grid.ifEmpty { listOf("###", "#S#", "#G#", "###") }
        height = rows.size
        width = rows.maxOf { it.length }
        cells = Array(height) { CharArray(width) { '#' } }

        for (y in 0 until height) {
            val row = rows[y]
            for (x in 0 until width) {
                val c = if (x < row.length) row[x] else '#'
                when (c) {
                    'S' -> {
                        startX = x
                        startY = y
                        cells[y][x] = '.'
                    }
                    'G' -> {
                        goalX = x
                        goalY = y
                        cells[y][x] = 'G'
                    }
                    '*' -> {
                        gems.add(key(x, y))
                        totalGems++
                        cells[y][x] = '.'
                    }
                    'E' -> {
                        cells[y][x] = '.'
                    }
                    else -> {
                        cells[y][x] = c
                    }
                }
            }
        }
        for (d in level.doors) {
            doors[key(d.x, d.y)] = d.code
        }
        for (e in level.enemies) {
            enemies.add(ArenaEnemyState(e.x, e.y, e.name, e.hp, e.hp, e.kind, alive = true))
        }
        heroX = startX
        heroY = startY
        emit("spawn", heroX, heroY, "英雄降临战场")
    }

    fun inBounds(x: Int, y: Int): Boolean = x in 0 until width && y in 0 until height

    fun getEnemyAt(x: Int, y: Int): ArenaEnemyState? {
        return enemies.firstOrNull { it.alive && it.x == x && it.y == y }
    }

    fun isBlocked(x: Int, y: Int): Boolean {
        if (!inBounds(x, y)) return true
        if (cells[y][x] == '#') return true
        val k = key(x, y)
        if (doors.containsKey(k) && !openedDoors.contains(k)) return true
        if (getEnemyAt(x, y) != null) return true
        return false
    }

    private fun stepGuard() {
        steps++
        if (steps > maxSteps) {
            throw ArenaRuntimeException("RuntimeException: 超过最大步数限制 ($maxSteps)，请检查是否出现死循环！")
        }
    }

    fun emit(type: String, x: Int, y: Int, detail: String) {
        events.add(ArenaEvent(type, x, y, detail, if (vars.isEmpty()) emptyMap() else LinkedHashMap(vars)))
    }

    private fun dirDelta(dir: String?): Pair<Int, Int> {
        return when ((dir ?: "right").lowercase()) {
            "right", "east" -> 1 to 0
            "left", "west" -> -1 to 0
            "up", "north" -> 0 to -1
            "down", "south" -> 0 to 1
            else -> 1 to 0
        }
    }

    fun moveRight(n: Int = 1) = repeat(n.coerceAtLeast(0)) { move("right") }
    fun moveLeft(n: Int = 1) = repeat(n.coerceAtLeast(0)) { move("left") }
    fun moveUp(n: Int = 1) = repeat(n.coerceAtLeast(0)) { move("up") }
    fun moveDown(n: Int = 1) = repeat(n.coerceAtLeast(0)) { move("down") }

    private fun move(dir: String) {
        stepGuard()
        val (dx, dy) = dirDelta(dir)
        val nx = heroX + dx
        val ny = heroY + dy
        if (isBlocked(nx, ny)) {
            emit("blocked", heroX, heroY, "前方受阻: ($nx,$ny)")
            return
        }
        heroX = nx
        heroY = ny
        emit("move", heroX, heroY, dir)
    }

    fun canMove(dir: String): Boolean {
        val (dx, dy) = dirDelta(dir)
        return !isBlocked(heroX + dx, heroY + dy)
    }

    fun hasEnemyAhead(): Boolean = getEnemyAt(heroX + 1, heroY) != null

    fun collectGem() {
        stepGuard()
        val k = key(heroX, heroY)
        if (gems.remove(k)) {
            collectedGems++
            emit("gem", heroX, heroY, "宝石 +1 (共 $collectedGems/$totalGems)")
        } else {
            emit("say", heroX, heroY, "脚下没有宝石")
        }
    }

    fun attack() {
        stepGuard()
        val dirs = listOf(1 to 0, 0 to -1, 0 to 1, -1 to 0)
        for ((dx, dy) in dirs) {
            if (getEnemyAt(heroX + dx, heroY + dy) != null) {
                attackCoords(heroX + dx, heroY + dy, "auto")
                return
            }
        }
        emit("attack", heroX, heroY, "挥空了！")
    }

    fun attack(dir: String) {
        stepGuard()
        val (dx, dy) = dirDelta(dir)
        attackCoords(heroX + dx, heroY + dy, dir)
    }

    private fun attackCoords(tx: Int, ty: Int, dir: String) {
        val e = getEnemyAt(tx, ty)
        if (e == null) {
            emit("attack", heroX, heroY, "$dir:miss")
            return
        }
        e.hp -= 1
        if (e.hp <= 0) {
            e.alive = false
            emit("kill", tx, ty, "击败了 ${e.name}!")
        } else {
            emit("attack", tx, ty, "击中 ${e.name} (HP ${e.hp}/${e.maxHp})")
        }
    }

    fun unlockDoor(code: Int) {
        stepGuard()
        val dirs = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1, 0 to 0)
        for ((dx, dy) in dirs) {
            val k = key(heroX + dx, heroY + dy)
            val expected = doors[k]
            if (expected != null && !openedDoors.contains(k)) {
                if (expected == code) {
                    openedDoors.add(k)
                    emit("unlock", heroX + dx, heroY + dy, "密门解锁成功 ($code)")
                } else {
                    emit("blocked", heroX + dx, heroY + dy, "密码错误: $code")
                }
                return
            }
        }
        emit("say", heroX, heroY, "附近没有密门")
    }

    fun summonEvent(name: String, element: String) {
        stepGuard()
        emit("summon", heroX, heroY, "$name:$element")
    }

    fun say(msg: String) {
        emit("say", heroX, heroY, msg)
    }

    fun logVar(name: String, value: String) {
        vars[name] = value
        emit("var", heroX, heroY, "$name=$value")
    }

    fun printLine(text: String) {
        consoleOutput.add(text)
        emit("say", heroX, heroY, text)
    }

    fun allEnemiesDefeated(): Boolean = enemies.none { it.alive }

    fun toResult(
        level: ArenaLevel,
        studentLines: Int,
        errorMessage: String? = null,
        diagnostic: TranslatedJavaError? = null,
    ): ArenaExecutionResult {
        val reachedGoal = heroX == goalX && heroY == goalY
        val allGems = collectedGems == totalGems
        val allDefeated = allEnemiesDefeated()
        val passed = errorMessage == null && reachedGoal
        var stars = 0
        if (passed) {
            stars = 1
            if (allGems && allDefeated) stars = 2
            if (stars == 2 && (studentLines == 0 || studentLines <= level.optimalLines)) stars = 3
        }
        return ArenaExecutionResult(
            passed = passed,
            reachedGoal = reachedGoal,
            gemsCollected = collectedGems,
            totalGems = totalGems,
            allEnemiesDefeated = allDefeated,
            stars = stars,
            studentLines = studentLines,
            optimalLines = level.optimalLines,
            finalX = heroX,
            finalY = heroY,
            events = events.toList(),
            consoleOutput = consoleOutput.toList(),
            vars = LinkedHashMap(vars),
            error = errorMessage,
            diagnostic = diagnostic,
        )
    }

    companion object {
        fun key(x: Int, y: Int): String = "$x,$y"
    }
}

class ArenaRuntimeException(message: String) : RuntimeException(message)
