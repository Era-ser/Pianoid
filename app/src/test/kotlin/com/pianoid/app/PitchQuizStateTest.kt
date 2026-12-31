package com.pianoid.app

import com.pianoid.app.model.PitchQuizEngine
import com.pianoid.app.model.PitchQuizState
import com.pianoid.app.model.QuizFeedback
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PitchQuizStateTest {

    @Test
    fun nextQuestionAvoidsImmediateRepeat() {
        val candidates = listOf(60, 62, 64)
        val rng = Random(42)
        var state = PitchQuizState(active = true, targetMidi = 60)

        repeat(20) {
            val prev = state.targetMidi
            state = PitchQuizEngine.nextQuestion(state, candidates, rng)
            assertTrue(state.targetMidi in candidates)
            assertNotEquals(prev, state.targetMidi)
            assertEquals(QuizFeedback.WAITING, state.feedback)
            assertFalse(state.answeredCurrent)
        }
    }

    @Test
    fun submitGuessTracksLowHighAndCorrectFeedback() {
        val base = PitchQuizState(active = true, targetMidi = 64)

        val tooLow = PitchQuizEngine.submitGuess(base, 60)
        assertEquals(QuizFeedback.TOO_LOW, tooLow.feedback)
        assertEquals(60, tooLow.lastGuessedMidi)
        assertEquals(0, tooLow.correctCount)
        assertEquals(1, tooLow.totalAttempts)
        assertEquals(0, tooLow.streak)
        assertFalse(tooLow.answeredCurrent)

        val tooHigh = PitchQuizEngine.submitGuess(tooLow, 67)
        assertEquals(QuizFeedback.TOO_HIGH, tooHigh.feedback)
        assertEquals(67, tooHigh.lastGuessedMidi)
        assertEquals(0, tooHigh.correctCount)
        assertEquals(2, tooHigh.totalAttempts)
        assertEquals(0, tooHigh.streak)
        assertFalse(tooHigh.answeredCurrent)

        val correct = PitchQuizEngine.submitGuess(tooHigh, 64)
        assertEquals(QuizFeedback.CORRECT, correct.feedback)
        assertEquals(1, correct.correctCount)
        assertEquals(3, correct.totalAttempts)
        assertEquals(1, correct.streak)
        assertTrue(correct.answeredCurrent)
    }

    @Test
    fun revealAnswerMarksRevealedAndResetsStreak() {
        val state = PitchQuizState(
            active = true,
            targetMidi = 69,
            streak = 4,
            correctCount = 4,
            totalAttempts = 4,
        )
        val revealed = PitchQuizEngine.revealAnswer(state)
        assertEquals(QuizFeedback.REVEALED, revealed.feedback)
        assertEquals(0, revealed.streak)
        assertTrue(revealed.answeredCurrent)
    }
}
