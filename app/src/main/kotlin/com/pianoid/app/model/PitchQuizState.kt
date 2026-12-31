package com.pianoid.app.model

import kotlin.random.Random

enum class QuizFeedback {
    WAITING,
    CORRECT,
    TOO_LOW,
    TOO_HIGH,
    REVEALED,
}

data class PitchQuizState(
    val active: Boolean = false,
    val whiteKeysOnly: Boolean = false,
    val targetMidi: Int? = null,
    val lastGuessedMidi: Int? = null,
    val feedback: QuizFeedback = QuizFeedback.WAITING,
    val correctCount: Int = 0,
    val totalAttempts: Int = 0,
    val streak: Int = 0,
    val answeredCurrent: Boolean = false,
)

object PitchQuizEngine {
    fun nextQuestion(
        state: PitchQuizState,
        candidateMidis: List<Int>,
        random: Random = Random,
    ): PitchQuizState {
        if (candidateMidis.isEmpty()) return state

        val previous = state.targetMidi
        val pool = if (previous != null && candidateMidis.size > 1) {
            candidateMidis.filterNot { it == previous }
        } else {
            candidateMidis
        }
        val nextTarget = pool[random.nextInt(pool.size)]

        return state.copy(
            active = true,
            targetMidi = nextTarget,
            lastGuessedMidi = null,
            feedback = QuizFeedback.WAITING,
            answeredCurrent = false,
        )
    }

    fun submitGuess(state: PitchQuizState, guessedMidi: Int): PitchQuizState {
        val target = state.targetMidi
        if (!state.active || target == null || state.answeredCurrent) return state

        return if (guessedMidi == target) {
            state.copy(
                lastGuessedMidi = guessedMidi,
                feedback = QuizFeedback.CORRECT,
                correctCount = state.correctCount + 1,
                totalAttempts = state.totalAttempts + 1,
                streak = state.streak + 1,
                answeredCurrent = true,
            )
        } else {
            state.copy(
                lastGuessedMidi = guessedMidi,
                feedback = if (guessedMidi < target) QuizFeedback.TOO_LOW else QuizFeedback.TOO_HIGH,
                totalAttempts = state.totalAttempts + 1,
                streak = 0,
            )
        }
    }

    fun revealAnswer(state: PitchQuizState): PitchQuizState {
        if (!state.active || state.targetMidi == null) return state
        return state.copy(
            feedback = QuizFeedback.REVEALED,
            streak = 0,
            answeredCurrent = true,
        )
    }
}
