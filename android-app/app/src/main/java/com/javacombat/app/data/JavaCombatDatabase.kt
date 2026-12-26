package com.javacombat.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.javacombat.app.model.ExamAttempt
import com.javacombat.app.model.LevelProgress
import com.javacombat.app.model.QuestionProgress
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class JavaCombatDatabase(context: Context) :
    SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    private val json = Json { ignoreUnknownKeys = true }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS question_progress (
                question_id TEXT PRIMARY KEY,
                unit_id INTEGER NOT NULL,
                question_type TEXT NOT NULL,
                is_extension INTEGER NOT NULL DEFAULT 0,
                attempts INTEGER NOT NULL DEFAULT 0,
                correct_count INTEGER NOT NULL DEFAULT 0,
                wrong_count INTEGER NOT NULL DEFAULT 0,
                last_correct INTEGER NOT NULL DEFAULT 0,
                used_hint INTEGER NOT NULL DEFAULT 0,
                box INTEGER NOT NULL DEFAULT 0,
                ease REAL NOT NULL DEFAULT 2.5,
                interval_days REAL NOT NULL DEFAULT 0,
                next_review_at INTEGER NOT NULL DEFAULT 0,
                status TEXT NOT NULL DEFAULT 'new',
                updated_at INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS level_progress (
                item_id TEXT PRIMARY KEY,
                kind TEXT NOT NULL,
                unit_id INTEGER NOT NULL,
                is_extension INTEGER NOT NULL DEFAULT 0,
                passed INTEGER NOT NULL DEFAULT 0,
                stars INTEGER NOT NULL DEFAULT 0,
                best_tier INTEGER NOT NULL DEFAULT 1,
                attempts INTEGER NOT NULL DEFAULT 0,
                last_code TEXT NOT NULL DEFAULT '',
                updated_at INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS micro_favorites (
                card_id TEXT PRIMARY KEY,
                unit_id INTEGER NOT NULL,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS exam_attempts (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                paper_id TEXT NOT NULL,
                title TEXT NOT NULL,
                score INTEGER NOT NULL,
                correct_count INTEGER NOT NULL,
                total_questions INTEGER NOT NULL,
                wrong_ids_json TEXT NOT NULL DEFAULT '[]',
                duration_sec INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        onCreate(db)
    }

    fun getAllQuestionProgress(): Map<String, QuestionProgress> {
        val map = linkedMapOf<String, QuestionProgress>()
        readableDatabase.rawQuery("SELECT * FROM question_progress", null).use { c ->
            while (c.moveToNext()) {
                val item = QuestionProgress(
                    questionId = c.getString(c.getColumnIndexOrThrow("question_id")),
                    unitId = c.getInt(c.getColumnIndexOrThrow("unit_id")),
                    questionType = c.getString(c.getColumnIndexOrThrow("question_type")),
                    isExtension = c.getInt(c.getColumnIndexOrThrow("is_extension")) != 0,
                    attempts = c.getInt(c.getColumnIndexOrThrow("attempts")),
                    correctCount = c.getInt(c.getColumnIndexOrThrow("correct_count")),
                    wrongCount = c.getInt(c.getColumnIndexOrThrow("wrong_count")),
                    lastCorrect = c.getInt(c.getColumnIndexOrThrow("last_correct")) != 0,
                    usedHint = c.getInt(c.getColumnIndexOrThrow("used_hint")) != 0,
                    box = c.getInt(c.getColumnIndexOrThrow("box")),
                    ease = c.getDouble(c.getColumnIndexOrThrow("ease")),
                    intervalDays = c.getDouble(c.getColumnIndexOrThrow("interval_days")),
                    nextReviewAt = c.getLong(c.getColumnIndexOrThrow("next_review_at")),
                    status = c.getString(c.getColumnIndexOrThrow("status")),
                    updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at")),
                )
                map[item.questionId] = item
            }
        }
        return map
    }

    fun upsertQuestionProgress(p: QuestionProgress) {
        val values = ContentValues().apply {
            put("question_id", p.questionId)
            put("unit_id", p.unitId)
            put("question_type", p.questionType)
            put("is_extension", if (p.isExtension) 1 else 0)
            put("attempts", p.attempts)
            put("correct_count", p.correctCount)
            put("wrong_count", p.wrongCount)
            put("last_correct", if (p.lastCorrect) 1 else 0)
            put("used_hint", if (p.usedHint) 1 else 0)
            put("box", p.box)
            put("ease", p.ease)
            put("interval_days", p.intervalDays)
            put("next_review_at", p.nextReviewAt)
            put("status", p.status)
            put("updated_at", p.updatedAt)
        }
        writableDatabase.insertWithOnConflict("question_progress", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    /**
     * Clears only the wrong/review queue while preserving XP, cleared levels, and favorites.
     */
    fun clearWrongQueue(now: Long = System.currentTimeMillis()) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.execSQL(
                """
                DELETE FROM question_progress
                WHERE (wrong_count > 0 OR status = 'review' OR (next_review_at > 0 AND next_review_at <= ?))
                  AND correct_count = 0
                """.trimIndent(),
                arrayOf(now),
            )
            db.execSQL(
                """
                UPDATE question_progress
                SET wrong_count = 0, used_hint = 0, status = 'mastered', next_review_at = 0, updated_at = ?
                WHERE wrong_count > 0 OR status = 'review' OR (next_review_at > 0 AND next_review_at <= ?)
                """.trimIndent(),
                arrayOf(now, now),
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun getAllLevelProgress(): Map<String, LevelProgress> {
        val map = linkedMapOf<String, LevelProgress>()
        readableDatabase.rawQuery("SELECT * FROM level_progress", null).use { c ->
            while (c.moveToNext()) {
                val item = LevelProgress(
                    itemId = c.getString(c.getColumnIndexOrThrow("item_id")),
                    kind = c.getString(c.getColumnIndexOrThrow("kind")),
                    unitId = c.getInt(c.getColumnIndexOrThrow("unit_id")),
                    isExtension = c.getInt(c.getColumnIndexOrThrow("is_extension")) != 0,
                    passed = c.getInt(c.getColumnIndexOrThrow("passed")) != 0,
                    stars = c.getInt(c.getColumnIndexOrThrow("stars")),
                    bestTier = c.getInt(c.getColumnIndexOrThrow("best_tier")),
                    attempts = c.getInt(c.getColumnIndexOrThrow("attempts")),
                    lastCode = c.getString(c.getColumnIndexOrThrow("last_code")),
                    updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at")),
                )
                map[item.itemId] = item
            }
        }
        return map
    }

    fun upsertLevelProgress(lp: LevelProgress) {
        val values = ContentValues().apply {
            put("item_id", lp.itemId)
            put("kind", lp.kind)
            put("unit_id", lp.unitId)
            put("is_extension", if (lp.isExtension) 1 else 0)
            put("passed", if (lp.passed) 1 else 0)
            put("stars", lp.stars)
            put("best_tier", lp.bestTier)
            put("attempts", lp.attempts)
            put("last_code", lp.lastCode.take(12000))
            put("updated_at", lp.updatedAt)
        }
        writableDatabase.insertWithOnConflict("level_progress", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getFavoriteCardIds(): Map<String, Long> {
        val result = linkedMapOf<String, Long>()
        readableDatabase.rawQuery("SELECT card_id, created_at FROM micro_favorites ORDER BY created_at DESC", null).use { c ->
            while (c.moveToNext()) {
                result[c.getString(0)] = c.getLong(1)
            }
        }
        return result
    }

    fun toggleFavoriteCard(cardId: String, unitId: Int, now: Long = System.currentTimeMillis()): Boolean {
        val db = writableDatabase
        val exists = db.rawQuery("SELECT 1 FROM micro_favorites WHERE card_id = ?", arrayOf(cardId)).use { it.moveToFirst() }
        return if (exists) {
            db.delete("micro_favorites", "card_id = ?", arrayOf(cardId))
            false
        } else {
            val values = ContentValues().apply {
                put("card_id", cardId)
                put("unit_id", unitId)
                put("created_at", now)
            }
            db.insertWithOnConflict("micro_favorites", null, values, SQLiteDatabase.CONFLICT_REPLACE)
            true
        }
    }

    fun getExamAttempts(): List<ExamAttempt> {
        val list = mutableListOf<ExamAttempt>()
        readableDatabase.rawQuery("SELECT * FROM exam_attempts ORDER BY created_at DESC LIMIT 50", null).use { c ->
            while (c.moveToNext()) {
                val wrongJson = c.getString(c.getColumnIndexOrThrow("wrong_ids_json"))
                val wrongIds = runCatching { json.decodeFromString<List<String>>(wrongJson) }.getOrDefault(emptyList())
                list.add(
                    ExamAttempt(
                        id = c.getLong(c.getColumnIndexOrThrow("id")),
                        paperId = c.getString(c.getColumnIndexOrThrow("paper_id")),
                        title = c.getString(c.getColumnIndexOrThrow("title")),
                        score = c.getInt(c.getColumnIndexOrThrow("score")),
                        correctCount = c.getInt(c.getColumnIndexOrThrow("correct_count")),
                        totalQuestions = c.getInt(c.getColumnIndexOrThrow("total_questions")),
                        wrongIds = wrongIds,
                        durationSec = c.getInt(c.getColumnIndexOrThrow("duration_sec")),
                        createdAt = c.getLong(c.getColumnIndexOrThrow("created_at")),
                    )
                )
            }
        }
        return list
    }

    fun insertExamAttempt(attempt: ExamAttempt): Long {
        val values = ContentValues().apply {
            put("paper_id", attempt.paperId)
            put("title", attempt.title)
            put("score", attempt.score)
            put("correct_count", attempt.correctCount)
            put("total_questions", attempt.totalQuestions)
            put("wrong_ids_json", json.encodeToString(attempt.wrongIds))
            put("duration_sec", attempt.durationSec)
            put("created_at", attempt.createdAt)
        }
        return writableDatabase.insert("exam_attempts", null, values)
    }

    companion object {
        private const val DB_NAME = "javacombat_progress.db"
        private const val DB_VERSION = 1
    }
}
