package com.javacombat.app.data

import android.content.Context
import androidx.compose.ui.graphics.ImageBitmap
import com.javacombat.app.model.ArenaLevel
import com.javacombat.app.model.CodingLab
import com.javacombat.app.model.CurriculumData
import com.javacombat.app.model.CurriculumUnit
import com.javacombat.app.model.ExamAttempt
import com.javacombat.app.model.ExamPaper
import com.javacombat.app.model.FavoriteCardEntry
import com.javacombat.app.model.GradeResult
import com.javacombat.app.model.LevelProgress
import com.javacombat.app.model.MicroCard
import com.javacombat.app.model.Question
import com.javacombat.app.model.QuestionProgress
import com.javacombat.app.model.RadarStats
import com.javacombat.app.model.UserProfile
import com.javacombat.app.model.WrongKpGroup
import com.javacombat.app.model.WrongQuestionSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

class JavaCombatRepository(context: Context) {
    private val appContext = context.applicationContext
    private val loader = AssetDataLoader(appContext)
    private val db = JavaCombatDatabase(appContext)
    val prefs = ProfilePreferences(appContext)

    val profileFlow: Flow<UserProfile> = prefs.profileFlow

    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    private val _curriculum = MutableStateFlow(CurriculumData())
    val curriculum: StateFlow<CurriculumData> = _curriculum.asStateFlow()

    private val _arenas = MutableStateFlow<List<ArenaLevel>>(emptyList())
    val arenas: StateFlow<List<ArenaLevel>> = _arenas.asStateFlow()

    private val _questions = MutableStateFlow<List<Question>>(emptyList())
    val questions: StateFlow<List<Question>> = _questions.asStateFlow()

    private val _papers = MutableStateFlow<List<ExamPaper>>(emptyList())
    val papers: StateFlow<List<ExamPaper>> = _papers.asStateFlow()

    private val _labs = MutableStateFlow<List<CodingLab>>(emptyList())
    val labs: StateFlow<List<CodingLab>> = _labs.asStateFlow()

    private val _questionProgress = MutableStateFlow<Map<String, QuestionProgress>>(emptyMap())
    val questionProgress: StateFlow<Map<String, QuestionProgress>> = _questionProgress.asStateFlow()

    private val _levelProgress = MutableStateFlow<Map<String, LevelProgress>>(emptyMap())
    val levelProgress: StateFlow<Map<String, LevelProgress>> = _levelProgress.asStateFlow()

    private val _favoriteCardIds = MutableStateFlow<Map<String, Long>>(emptyMap())
    val favoriteCardIds: StateFlow<Map<String, Long>> = _favoriteCardIds.asStateFlow()

    private val _examAttempts = MutableStateFlow<List<ExamAttempt>>(emptyList())
    val examAttempts: StateFlow<List<ExamAttempt>> = _examAttempts.asStateFlow()

    private val _radar = MutableStateFlow(RadarStats())
    val radar: StateFlow<RadarStats> = _radar.asStateFlow()

    private val _dueQuestions = MutableStateFlow<List<Question>>(emptyList())
    val dueQuestions: StateFlow<List<Question>> = _dueQuestions.asStateFlow()

    private val _favorites = MutableStateFlow<List<FavoriteCardEntry>>(emptyList())
    val favorites: StateFlow<List<FavoriteCardEntry>> = _favorites.asStateFlow()

    private val _wrongKps = MutableStateFlow<List<WrongKpGroup>>(emptyList())
    val wrongKps: StateFlow<List<WrongKpGroup>> = _wrongKps.asStateFlow()

    suspend fun initialize() = withContext(Dispatchers.IO) {
        if (_ready.value) return@withContext
        val arenas = loader.loadArenas()
        val curriculum = loader.loadCurriculum()
        val questions = loader.loadQuestions()
        val papers = loader.loadPapers()
        val labs = loader.loadLabs()

        _arenas.value = arenas
        _curriculum.value = curriculum
        _questions.value = questions
        _papers.value = papers
        _labs.value = labs

        refreshDerivedState()
        _ready.value = true
    }

    private fun refreshDerivedState(now: Long = System.currentTimeMillis()) {
        val qp = db.getAllQuestionProgress()
        val lp = db.getAllLevelProgress()
        val favMap = db.getFavoriteCardIds()
        val attempts = db.getExamAttempts()
        val qs = _questions.value
        val cur = _curriculum.value

        _questionProgress.value = qp
        _levelProgress.value = lp
        _favoriteCardIds.value = favMap
        _examAttempts.value = attempts
        _radar.value = FsrsEngine.computeRadar(qs, qp, lp)

        val due = qs.filter { q ->
            val p = qp[q.id] ?: return@filter false
            p.status == "review" || (p.nextReviewAt > 0L && p.nextReviewAt <= now)
        }.sortedBy { qp[it.id]?.nextReviewAt ?: 0L }
        _dueQuestions.value = due

        val cardIndex = linkedMapOf<String, Pair<MicroCard, CurriculumUnit>>()
        val firstCardByUnit = linkedMapOf<Int, Pair<MicroCard, CurriculumUnit>>()
        for (unit in cur.allUnits()) {
            for (card in unit.cards) {
                cardIndex[card.id] = card to unit
                if (!firstCardByUnit.containsKey(unit.id)) {
                    firstCardByUnit[unit.id] = card to unit
                }
            }
        }

        _favorites.value = favMap.entries.mapNotNull { (cardId, ts) ->
            val (card, unit) = cardIndex[cardId] ?: return@mapNotNull null
            FavoriteCardEntry(
                cardId = cardId,
                unitId = unit.id,
                unitTitle = unit.title,
                templeName = unit.templeName,
                badgeColor = unit.badgeColor,
                card = card,
                createdAt = ts,
            )
        }

        val qMap = qs.associateBy { it.id }
        val groups = linkedMapOf<String, MutableKp>()
        for (row in qp.values) {
            if (row.wrongCount <= 0) continue
            val q = qMap[row.questionId] ?: continue
            val (card, unit) = (q.kpId?.let { cardIndex[it] }) ?: firstCardByUnit[q.unitId] ?: continue
            val g = groups.getOrPut(card.id) {
                MutableKp(card, unit)
            }
            g.totalWrong += row.wrongCount
            g.questions.add(
                WrongQuestionSummary(
                    id = q.id,
                    type = q.type,
                    stem = q.stem,
                    wrongCount = row.wrongCount,
                    answer = q.answer,
                    explanation = q.explanation,
                )
            )
        }
        _wrongKps.value = groups.values
            .map { g ->
                WrongKpGroup(
                    kpId = g.card.id,
                    unitId = g.unit.id,
                    unitTitle = g.unit.title,
                    templeName = g.unit.templeName,
                    badgeColor = g.unit.badgeColor,
                    totalWrongCount = g.totalWrong,
                    wrongQuestionCount = g.questions.size,
                    card = g.card,
                    questions = g.questions.sortedByDescending { it.wrongCount },
                )
            }
            .sortedWith(compareByDescending<WrongKpGroup> { it.totalWrongCount }.thenByDescending { it.wrongQuestionCount })
    }

    suspend fun loadMediaBitmap(rawPath: String): ImageBitmap? = loader.loadMediaBitmap(rawPath)

    suspend fun recordQuestionAnswer(
        question: Question,
        userAnswer: String?,
        usedHint: Boolean = false,
        selfRating: String? = null,
        forceCorrect: Boolean? = null,
    ): GradeResult = withContext(Dispatchers.IO) {
        val correct = forceCorrect ?: QuestionGrader.grade(question, userAnswer)
        val prev = _questionProgress.value[question.id]
        val next = FsrsEngine.scheduleReview(prev, question, correct, usedHint, selfRating)
        db.upsertQuestionProgress(next)

        val xpGain = if (correct) (if (usedHint) 8 else 20) else 4
        val (newLevel, leveledUp) = prefs.awardXp(xpGain)
        prefs.updateStreak(correct)
        refreshDerivedState()

        GradeResult(
            correct = correct,
            expected = question.answer,
            explanation = question.explanation,
            keywords = question.keywords,
            progress = next,
            xpGained = xpGain,
            leveledUp = leveledUp,
            newLevel = newLevel,
        )
    }

    suspend fun recordArenaResult(
        level: ArenaLevel,
        code: String,
        passed: Boolean,
        stars: Int,
        tier: Int,
    ): Pair<Int, Boolean> = withContext(Dispatchers.IO) {
        val prev = _levelProgress.value[level.id]
        val now = System.currentTimeMillis()
        var xpGain = 0
        var leveledUp = false

        if (passed) {
            val newStars = max(prev?.stars ?: 0, stars.coerceIn(1, 3))
            val bestTier = max(prev?.bestTier ?: 0, tier.coerceIn(1, 3))
            val mult = when {
                tier >= 3 -> 1.5
                tier == 2 -> 1.0
                else -> 0.75
            }
            xpGain = if (prev?.passed == true) 15 else (level.xp * mult).roundToInt()
            db.upsertLevelProgress(
                LevelProgress(
                    itemId = level.id,
                    kind = "arena",
                    unitId = level.unitId,
                    isExtension = level.isExtension,
                    passed = true,
                    stars = newStars,
                    bestTier = bestTier,
                    attempts = (prev?.attempts ?: 0) + 1,
                    lastCode = code,
                    updatedAt = now,
                )
            )
            leveledUp = prefs.awardXp(xpGain).second
            prefs.setLastArena(level.id)
        } else {
            db.upsertLevelProgress(
                LevelProgress(
                    itemId = level.id,
                    kind = "arena",
                    unitId = level.unitId,
                    isExtension = level.isExtension,
                    passed = prev?.passed ?: false,
                    stars = prev?.stars ?: 0,
                    bestTier = prev?.bestTier ?: 1,
                    attempts = (prev?.attempts ?: 0) + 1,
                    lastCode = code,
                    updatedAt = now,
                )
            )
        }
        refreshDerivedState(now)
        xpGain to leveledUp
    }

    suspend fun toggleFavoriteCard(cardId: String, unitId: Int): Boolean = withContext(Dispatchers.IO) {
        val favorited = db.toggleFavoriteCard(cardId, unitId)
        refreshDerivedState()
        favorited
    }

    suspend fun clearWrongQueue() = withContext(Dispatchers.IO) {
        db.clearWrongQueue()
        refreshDerivedState()
    }

    suspend fun recordExamAttempt(
        paper: ExamPaper,
        correctCount: Int,
        wrongIds: List<String>,
        durationSec: Int,
    ): Int = withContext(Dispatchers.IO) {
        val total = paper.questionIds.size
        val score = if (total > 0) ((correctCount.toDouble() / total) * 100.0).roundToInt() else 0
        db.insertExamAttempt(
            ExamAttempt(
                paperId = paper.id,
                title = paper.title,
                score = score,
                correctCount = correctCount,
                totalQuestions = total,
                wrongIds = wrongIds,
                durationSec = durationSec,
                createdAt = System.currentTimeMillis(),
            )
        )
        val xpGain = 30 + correctCount * 5
        prefs.awardXp(xpGain)
        refreshDerivedState()
        xpGain
    }

    fun getQuestionsForPaper(paper: ExamPaper): List<Question> {
        val byId = _questions.value.associateBy { it.id }
        return paper.questionIds.mapNotNull { byId[it] }
    }

    fun getFilteredQuestions(
        unitId: Int? = null,
        type: String? = null,
        dueOnly: Boolean = false,
        dedupeVariants: Boolean = false,
    ): List<Question> {
        var list = if (dueOnly) _dueQuestions.value else _questions.value
        if (unitId != null) list = list.filter { it.unitId == unitId }
        if (!type.isNullOrBlank()) list = list.filter { it.type == type }
        if (dedupeVariants && !dueOnly) {
            val seen = mutableSetOf<String>()
            list = list.filter { q ->
                val vg = q.variantGroupId
                if (vg.isNullOrBlank()) true
                else seen.add(vg)
            }
        }
        return list
    }

    private class MutableKp(
        val card: MicroCard,
        val unit: CurriculumUnit,
        var totalWrong: Int = 0,
        val questions: MutableList<WrongQuestionSummary> = mutableListOf(),
    )
}
