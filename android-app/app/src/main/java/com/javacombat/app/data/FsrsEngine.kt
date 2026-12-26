package com.javacombat.app.data

import com.javacombat.app.model.LevelProgress
import com.javacombat.app.model.Question
import com.javacombat.app.model.QuestionProgress
import com.javacombat.app.model.RadarCell
import com.javacombat.app.model.RadarStats
import com.javacombat.app.model.TypeRadarSummary
import com.javacombat.app.model.UnitRadarSummary
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sqrt

/**
 * Exact Kotlin port of server/fsrs.js, server/db.js (levelFromXp),
 * and server/index.js (normalizeAnswer, gradeQuestion).
 */
object FsrsEngine {
    const val DAY_MS: Long = 24L * 60L * 60L * 1000L

    val MAINLINE_UNITS: List<Int> = listOf(1, 2, 3, 4, 5, 6, 8, 11, 12)
    val ALL_TYPES: List<String> = listOf("mcq", "tf", "fill", "bug_hunt", "code_trace", "short_answer", "coding")

    fun levelFromXp(xp: Int): Int {
        return max(1, floor(sqrt(max(0, xp).toDouble() / 120.0)).toInt() + 1)
    }

    fun xpForLevel(level: Int): Int {
        val l = max(1, level)
        return (l - 1) * (l - 1) * 120
    }

    fun scheduleReview(
        prev: QuestionProgress?,
        question: Question,
        correct: Boolean,
        usedHint: Boolean = false,
        selfRating: String? = null,
        now: Long = System.currentTimeMillis(),
    ): QuestionProgress {
        val attempts = (prev?.attempts ?: 0) + 1
        val correctCount = (prev?.correctCount ?: 0) + if (correct) 1 else 0
        val wrongCount = (prev?.wrongCount ?: 0) + if (correct) 0 else 1
        var box = prev?.box ?: 0
        var ease = prev?.ease ?: 2.5
        var intervalDays = prev?.intervalDays ?: 0.0
        val status: String

        if (!correct || selfRating == "again") {
            box = 0
            ease = max(1.3, ease - 0.2)
            intervalDays = 0.04 // ~1 hour retry queue
            status = "review"
        } else if (usedHint || selfRating == "hard") {
            box = max(1, box)
            ease = max(1.3, ease - 0.08)
            intervalDays = 0.5 // ~12 hours reinforce
            status = "review"
        } else {
            box += 1
            ease = min(3.0, ease + 0.08)
            intervalDays = when (box) {
                1 -> 1.0
                2 -> 3.0
                else -> round(intervalDays * ease * 10.0) / 10.0
            }
            status = if (box >= 2) "mastered" else "learning"
        }

        val nextReviewAt = now + round(intervalDays * DAY_MS).toLong()
        return QuestionProgress(
            questionId = question.id,
            unitId = question.unitId,
            questionType = question.type,
            isExtension = question.isExtension,
            attempts = attempts,
            correctCount = correctCount,
            wrongCount = wrongCount,
            lastCorrect = correct,
            usedHint = usedHint,
            box = box,
            ease = ease,
            intervalDays = intervalDays,
            nextReviewAt = nextReviewAt,
            status = status,
            updatedAt = now,
        )
    }

    fun computeRadar(
        allQuestions: List<Question>,
        progressMap: Map<String, QuestionProgress>,
        levelMap: Map<String, LevelProgress> = emptyMap(),
    ): RadarStats {
        val mandatory = allQuestions.filter { !it.isExtension }
        val mutMatrix = linkedMapOf<Int, LinkedHashMap<String, MutableCell>>()

        for (uid in MAINLINE_UNITS) {
            val row = linkedMapOf<String, MutableCell>()
            for (tp in ALL_TYPES) {
                row[tp] = MutableCell()
            }
            mutMatrix[uid] = row
        }

        var totalM = 0
        var masteredM = 0.0
        var attemptedM = 0

        for (q in mandatory) {
            val row = mutMatrix[q.unitId] ?: continue
            val cell = row[q.type] ?: continue
            cell.total += 1
            totalM += 1

            val p = progressMap[q.id]
            if (p != null && p.attempts > 0) {
                cell.attempted += 1
                attemptedM += 1
                val score = when {
                    p.status == "mastered" -> 1.0
                    p.lastCorrect -> if (p.usedHint) 0.65 else 0.85
                    else -> 0.15
                }
                cell.correctScore += score
                masteredM += score
            }
        }

        val finalMatrix = linkedMapOf<Int, Map<String, RadarCell>>()
        val unitSummaries = mutableListOf<UnitRadarSummary>()

        for (uid in MAINLINE_UNITS) {
            val row = mutMatrix[uid]!!
            var ut = 0
            var ua = 0
            var uc = 0.0
            val outRow = linkedMapOf<String, RadarCell>()
            for (tp in ALL_TYPES) {
                val cell = row[tp]!!
                val mastery = if (cell.total > 0) round((cell.correctScore / cell.total) * 100.0).toInt() else null
                outRow[tp] = RadarCell(cell.total, cell.attempted, cell.correctScore, mastery)
                ut += cell.total
                ua += cell.attempted
                uc += cell.correctScore
            }
            finalMatrix[uid] = outRow
            unitSummaries.add(
                UnitRadarSummary(
                    unitId = uid,
                    total = ut,
                    attempted = ua,
                    mastery = if (ut > 0) round((uc / ut) * 100.0).toInt() else 0,
                )
            )
        }

        val typeSummaries = ALL_TYPES.map { tp ->
            var tt = 0
            var ta = 0
            var tc = 0.0
            for (uid in MAINLINE_UNITS) {
                val cell = finalMatrix[uid]!![tp]!!
                tt += cell.total
                ta += cell.attempted
                tc += cell.correctScore
            }
            TypeRadarSummary(
                type = tp,
                total = tt,
                attempted = ta,
                mastery = if (tt > 0) round((tc / tt) * 100.0).toInt() else 0,
            )
        }

        var labsPassed = 0
        var arenasPassed = 0
        for (lp in levelMap.values) {
            if (lp.isExtension || !lp.passed) continue
            if (lp.kind == "arena") arenasPassed += 1
            if (lp.kind == "lab") labsPassed += 1
        }

        var totalAnswered = 0
        var totalCorrect = 0
        var totalWrong = 0
        for (p in progressMap.values) {
            totalAnswered += p.attempts
            totalCorrect += p.correctCount
            totalWrong += p.wrongCount
        }

        return RadarStats(
            overallReadiness = if (totalM > 0) round((masteredM / totalM) * 100.0).toInt() else 0,
            mandatoryTotal = totalM,
            mandatoryAttempted = attemptedM,
            totalAnswered = totalAnswered,
            totalCorrect = totalCorrect,
            totalWrong = totalWrong,
            labsPassed = labsPassed,
            arenasPassed = arenasPassed,
            units = unitSummaries,
            types = typeSummaries,
            matrix = finalMatrix,
        )
    }

    private class MutableCell(
        var total: Int = 0,
        var attempted: Int = 0,
        var correctScore: Double = 0.0,
    )
}

object QuestionGrader {
    fun normalizeAnswer(raw: String?): String {
        return (raw ?: "")
            .trim()
            .replace('！', '!')
            .replace('；', ';')
            .replace('：', ':')
            .replace('，', ',')
            .replace('（', '(')
            .replace('）', ')')
            .replace(Regex("\\s+"), " ")
            .lowercase()
    }

    fun grade(question: Question, userAnswer: String?): Boolean {
        return when (question.type) {
            "mcq", "bug_hunt" ->
                (userAnswer ?: "").trim().uppercase() == question.answer.trim().uppercase()

            "tf" -> {
                val str = (userAnswer ?: "").trim().lowercase()
                val userTrue = str in setOf("true", "t", "√", "对", "正确")
                val userFalse = str in setOf("false", "f", "×", "错", "错误")
                if (!userTrue && !userFalse) false
                else userTrue == question.answer.trim().equals("true", ignoreCase = true)
            }

            "fill", "code_trace" -> {
                val uNorm = normalizeAnswer(userAnswer)
                if (uNorm.isEmpty()) return false
                val uNoSpace = uNorm.replace(" ", "")
                val targets = buildList {
                    if (question.answer.isNotBlank()) add(question.answer)
                    addAll(question.acceptedAnswers.filter { it.isNotBlank() })
                }
                targets.any { t ->
                    val tn = normalizeAnswer(t)
                    uNorm == tn || uNoSpace == tn.replace(" ", "")
                }
            }

            "short_answer" -> {
                val text = normalizeAnswer(userAnswer)
                val kws = question.keywords.map { normalizeAnswer(it) }.filter { it.isNotEmpty() }
                if (kws.isEmpty()) return text.length >= 4
                val hits = kws.count { text.contains(it) }
                hits >= min(2, kws.size)
            }

            else -> !userAnswer.isNullOrBlank() && userAnswer != "skip"
        }
    }
}
