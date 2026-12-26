package com.javacombat.app.model

import androidx.compose.runtime.Immutable

@Immutable
data class UserProfile(
    val xp: Int = 0,
    val level: Int = 1,
    val streak: Int = 0,
    val bestStreak: Int = 0,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val lastUnitId: Int = 1,
    val lastArenaId: String = "arena-1-1",
    val lastCardId: String = "u1-c1",
)

@Immutable
data class QuestionProgress(
    val questionId: String,
    val unitId: Int,
    val questionType: String,
    val isExtension: Boolean,
    val attempts: Int = 0,
    val correctCount: Int = 0,
    val wrongCount: Int = 0,
    val lastCorrect: Boolean = false,
    val usedHint: Boolean = false,
    val box: Int = 0,
    val ease: Double = 2.5,
    val intervalDays: Double = 0.0,
    val nextReviewAt: Long = 0L,
    val status: String = "new",
    val updatedAt: Long = 0L,
)

@Immutable
data class LevelProgress(
    val itemId: String,
    val kind: String,
    val unitId: Int,
    val isExtension: Boolean,
    val passed: Boolean = false,
    val stars: Int = 0,
    val bestTier: Int = 1,
    val attempts: Int = 0,
    val lastCode: String = "",
    val updatedAt: Long = 0L,
)

@Immutable
data class ExamAttempt(
    val id: Long = 0L,
    val paperId: String,
    val title: String,
    val score: Int,
    val correctCount: Int,
    val totalQuestions: Int,
    val wrongIds: List<String> = emptyList(),
    val durationSec: Int = 0,
    val createdAt: Long = 0L,
)

@Immutable
data class RadarCell(
    val total: Int = 0,
    val attempted: Int = 0,
    val correctScore: Double = 0.0,
    val mastery: Int? = null,
)

@Immutable
data class UnitRadarSummary(
    val unitId: Int,
    val total: Int,
    val attempted: Int,
    val mastery: Int,
)

@Immutable
data class TypeRadarSummary(
    val type: String,
    val total: Int,
    val attempted: Int,
    val mastery: Int,
)

@Immutable
data class RadarStats(
    val overallReadiness: Int = 0,
    val mandatoryTotal: Int = 0,
    val mandatoryAttempted: Int = 0,
    val totalAnswered: Int = 0,
    val totalCorrect: Int = 0,
    val totalWrong: Int = 0,
    val labsPassed: Int = 0,
    val arenasPassed: Int = 0,
    val units: List<UnitRadarSummary> = emptyList(),
    val types: List<TypeRadarSummary> = emptyList(),
    val matrix: Map<Int, Map<String, RadarCell>> = emptyMap(),
) {
    val accuracyPercent: Int
        get() = if (totalAnswered <= 0) 0 else ((totalCorrect.toDouble() / totalAnswered.toDouble()) * 100.0).toInt()
}

@Immutable
data class WrongKpGroup(
    val kpId: String,
    val unitId: Int,
    val unitTitle: String,
    val templeName: String,
    val badgeColor: String,
    val totalWrongCount: Int,
    val wrongQuestionCount: Int,
    val card: MicroCard,
    val questions: List<WrongQuestionSummary>,
)

@Immutable
data class WrongQuestionSummary(
    val id: String,
    val type: String,
    val stem: String,
    val wrongCount: Int,
    val answer: String,
    val explanation: String,
)

@Immutable
data class FavoriteCardEntry(
    val cardId: String,
    val unitId: Int,
    val unitTitle: String,
    val templeName: String,
    val badgeColor: String,
    val card: MicroCard,
    val createdAt: Long,
)

@Immutable
data class SymbolDictItem(
    val term: String,
    val alias: String,
    val analog: String,
    val desc: String,
    val example: String,
)

data class GradeResult(
    val correct: Boolean,
    val expected: String,
    val explanation: String,
    val keywords: List<String>,
    val progress: QuestionProgress,
    val xpGained: Int,
    val leveledUp: Boolean,
    val newLevel: Int,
)

val QUESTION_TYPE_LABELS: Map<String, String> = mapOf(
    "mcq" to "选择",
    "tf" to "判断",
    "fill" to "填空",
    "bug_hunt" to "挑错",
    "code_trace" to "读程",
    "short_answer" to "简答",
    "coding" to "编程",
)
