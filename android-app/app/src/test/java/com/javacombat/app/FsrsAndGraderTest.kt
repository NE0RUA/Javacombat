package com.javacombat.app

import com.javacombat.app.data.FsrsEngine
import com.javacombat.app.data.QuestionGrader
import com.javacombat.app.model.Question
import com.javacombat.app.model.QuestionOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FsrsAndGraderTest {
    @Test
    fun fsrsSchedulesReviewAndMastery() {
        val q = Question(id = "q1", type = "mcq", unitId = 1, stem = "s", answer = "A")
        val now = 1_700_000_000_000L

        val wrong = FsrsEngine.scheduleReview(null, q, correct = false, now = now)
        assertEquals(0, wrong.box)
        assertEquals("review", wrong.status)
        assertEquals(1, wrong.wrongCount)
        assertTrue(wrong.ease < 2.5)

        val firstOk = FsrsEngine.scheduleReview(wrong, q, correct = true, now = now)
        assertEquals(1, firstOk.box)
        assertEquals("learning", firstOk.status)
        assertEquals(1.0, firstOk.intervalDays, 0.001)

        val secondOk = FsrsEngine.scheduleReview(firstOk, q, correct = true, now = now)
        assertEquals(2, secondOk.box)
        assertEquals("mastered", secondOk.status)
        assertEquals(3.0, secondOk.intervalDays, 0.001)

        val hinted = FsrsEngine.scheduleReview(null, q, correct = true, usedHint = true, now = now)
        assertEquals("review", hinted.status)
        assertEquals(0.5, hinted.intervalDays, 0.001)
    }

    @Test
    fun gradesAllSevenQuestionTypes() {
        assertTrue(QuestionGrader.grade(Question(id = "1", type = "mcq", unitId = 1, stem = "", answer = "A", options = listOf(QuestionOption("A", "x"))), "a"))
        assertTrue(QuestionGrader.grade(Question(id = "2", type = "bug_hunt", unitId = 4, stem = "", answer = "C"), "C"))
        assertTrue(QuestionGrader.grade(Question(id = "3", type = "tf", unitId = 1, stem = "", answer = "true"), "T"))
        assertFalse(QuestionGrader.grade(Question(id = "4", type = "tf", unitId = 1, stem = "", answer = "false"), "√"))
        assertTrue(QuestionGrader.grade(Question(id = "5", type = "fill", unitId = 6, stem = "", answer = "StringBuffer"), "  stringbuffer "))
        assertTrue(QuestionGrader.grade(Question(id = "6", type = "code_trace", unitId = 4, stem = "", answer = "5", acceptedAnswers = listOf("5；")), "5;"))
        assertTrue(QuestionGrader.grade(Question(id = "7", type = "short_answer", unitId = 11, stem = "", answer = "", keywords = listOf("commit", "rollback")), "调用 commit 和 rollback"))
        assertTrue(QuestionGrader.grade(Question(id = "8", type = "coding", unitId = 4, stem = "", answer = ""), "done"))
    }

    @Test
    fun computesNineUnitRadarMatrix() {
        val qs = listOf(
            Question(id = "q1", type = "mcq", unitId = 1, stem = "", answer = "A"),
            Question(id = "q2", type = "tf", unitId = 2, stem = "", answer = "true"),
            Question(id = "q3", type = "mcq", unitId = 101, stem = "", answer = "A", isExtension = true),
        )
        val p1 = FsrsEngine.scheduleReview(null, qs[0], correct = true)
        val p2 = FsrsEngine.scheduleReview(p1, qs[0], correct = true)
        val radar = FsrsEngine.computeRadar(qs, mapOf("q1" to p2))

        assertEquals(2, radar.mandatoryTotal)
        assertEquals(1, radar.mandatoryAttempted)
        assertEquals(50, radar.overallReadiness)
        assertEquals(100, radar.units.first { it.unitId == 1 }.mastery)
    }
}
