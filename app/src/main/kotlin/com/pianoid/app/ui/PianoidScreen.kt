package com.pianoid.app.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.pianoid.app.audio.PianoSynthEngine
import com.pianoid.app.audio.PianoTone
import com.pianoid.app.model.KeyDensity
import com.pianoid.app.model.PitchQuizEngine
import com.pianoid.app.model.PitchQuizState
import com.pianoid.app.model.PitchTheory
import com.pianoid.app.model.QuizFeedback
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val TONE_KEY = "piano_tone"

@Composable
fun PianoidScreen(
    synthEngine: PianoSynthEngine?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val preferences = remember(context) {
        context.getSharedPreferences("pianoid", Context.MODE_PRIVATE)
    }
    var tone by remember(preferences) {
        mutableStateOf(PianoTone.fromId(preferences.getString(TONE_KEY, null)))
    }
    LaunchedEffect(synthEngine) {
        synthEngine?.setTone(tone)
    }

    var keyDensity by remember { mutableStateOf(KeyDensity.MEDIUM) }
    var startWhiteIndex by remember { mutableIntStateOf(PitchTheory.MIDDLE_C_WHITE_INDEX) }
    var sustainEnabled by remember { mutableStateOf(true) }
    var pressedNotes by remember { mutableStateOf(emptySet<Int>()) }
    var lastPlayedMidi by remember { mutableStateOf<Int?>(null) }
    var quizState by remember { mutableStateOf(PitchQuizState()) }

    val coroutineScope = rememberCoroutineScope()
    var previewJob by remember { mutableStateOf<Job?>(null) }

    val visibleKeyboard = remember(startWhiteIndex, keyDensity) {
        PitchTheory.buildVisibleKeyboard(startWhiteIndex, keyDensity.whiteKeyCount)
    }

    val maxStartIndex = PitchTheory.whiteKeyMidis.size - keyDensity.whiteKeyCount
    val canShiftLeft = visibleKeyboard.startWhiteIndex > 0
    val canShiftRight = visibleKeyboard.startWhiteIndex < maxStartIndex
    val isAtMiddleC = visibleKeyboard.startWhiteIndex == PitchTheory.MIDDLE_C_WHITE_INDEX

    fun playCueNote(midi: Int) {
        val engine = synthEngine ?: return
        previewJob?.cancel()
        previewJob = coroutineScope.launch {
            engine.allNotesOff()
            engine.noteOn(midi, velocity = 0.95f)
            delay(720L)
            engine.noteOff(midi)
        }
    }

    fun startNewQuizQuestion(baseState: PitchQuizState, whiteOnly: Boolean = baseState.whiteKeysOnly) {
        val candidates = visibleKeyboard.allVisibleMidis(whiteKeysOnly = whiteOnly)
        val next = PitchQuizEngine.nextQuestion(baseState.copy(whiteKeysOnly = whiteOnly), candidates)
        quizState = next
        next.targetMidi?.let { playCueNote(it) }
    }

    // Automatically advance to the next ear-training question after a correct answer.
    LaunchedEffect(quizState.active, quizState.feedback, quizState.targetMidi, tone) {
        if (quizState.active && quizState.feedback == QuizFeedback.CORRECT) {
            delay(1100L)
            startNewQuizQuestion(quizState)
        }
    }

    // Ensure the quiz target stays inside the visible keyboard range after shifting/density changes.
    LaunchedEffect(visibleKeyboard) {
        if (quizState.active) {
            val candidates = visibleKeyboard.allVisibleMidis(whiteKeysOnly = quizState.whiteKeysOnly)
            if (quizState.targetMidi !in candidates) {
                startNewQuizQuestion(quizState)
            }
        }
    }

    val quizHighlightMidi = when {
        !quizState.active -> null
        quizState.feedback == QuizFeedback.CORRECT || quizState.feedback == QuizFeedback.REVEALED -> quizState.targetMidi
        else -> null
    }
    val quizHighlightColor = when (quizState.feedback) {
        QuizFeedback.CORRECT -> PitchColors.QuizCorrect
        QuizFeedback.REVEALED -> PitchColors.QuizReveal
        else -> null
    }

    PianoidScreenContent(
        visibleKeyboard = visibleKeyboard,
        keyDensity = keyDensity,
        pressedNotes = pressedNotes,
        lastPlayedMidi = lastPlayedMidi,
        isAtMiddleC = isAtMiddleC,
        canShiftLeft = canShiftLeft,
        canShiftRight = canShiftRight,
        sustainEnabled = sustainEnabled,
        tone = tone,
        onToneSelected = { selected ->
            if (selected != tone) {
                tone = selected
                preferences.edit { putString(TONE_KEY, selected.id) }
                // Queue the tone change before replaying the same question.
                synthEngine?.setTone(selected)
                if (quizState.active) quizState.targetMidi?.let { playCueNote(it) }
            }
        },
        quizState = quizState,
        quizHighlightMidi = quizHighlightMidi,
        quizHighlightColor = quizHighlightColor,
        onShiftLeft = {
            startWhiteIndex = (visibleKeyboard.startWhiteIndex - 7).coerceIn(0, maxStartIndex)
        },
        onShiftRight = {
            startWhiteIndex = (visibleKeyboard.startWhiteIndex + 7).coerceIn(0, maxStartIndex)
        },
        onResetToMiddleC = {
            startWhiteIndex = PitchTheory.MIDDLE_C_WHITE_INDEX.coerceIn(0, maxStartIndex)
        },
        onCycleDensity = {
            val nextDensity = keyDensity.next()
            keyDensity = nextDensity
            val newMax = PitchTheory.whiteKeyMidis.size - nextDensity.whiteKeyCount
            startWhiteIndex = visibleKeyboard.startWhiteIndex.coerceIn(0, newMax)
        },
        onToggleSustain = {
            val next = !sustainEnabled
            sustainEnabled = next
            synthEngine?.setSustain(next)
            if (!next) {
                synthEngine?.allNotesOff()
            }
        },
        onEnterQuiz = {
            pressedNotes = emptySet()
            startNewQuizQuestion(PitchQuizState(active = true, whiteKeysOnly = quizState.whiteKeysOnly))
        },
        onExitQuiz = {
            previewJob?.cancel()
            synthEngine?.allNotesOff()
            pressedNotes = emptySet()
            quizState = quizState.copy(active = false, feedback = QuizFeedback.WAITING, targetMidi = null)
        },
        onReplayQuiz = {
            quizState.targetMidi?.let { playCueNote(it) }
        },
        onRevealQuiz = {
            quizState = PitchQuizEngine.revealAnswer(quizState)
            quizState.targetMidi?.let { playCueNote(it) }
        },
        onNextQuiz = {
            startNewQuizQuestion(quizState)
        },
        onToggleQuizWhiteOnly = {
            val nextWhiteOnly = !quizState.whiteKeysOnly
            startNewQuizQuestion(quizState, whiteOnly = nextWhiteOnly)
        },
        onNoteDown = { midi ->
            pressedNotes = pressedNotes + midi
            lastPlayedMidi = midi
            synthEngine?.noteOn(midi)
            if (quizState.active) {
                quizState = PitchQuizEngine.submitGuess(quizState, midi)
            }
        },
        onNoteUp = { midi ->
            pressedNotes = pressedNotes - midi
            synthEngine?.noteOff(midi)
        },
        modifier = modifier,
    )
}

@Composable
private fun PianoidScreenContent(
    visibleKeyboard: com.pianoid.app.model.VisibleKeyboard,
    keyDensity: KeyDensity,
    pressedNotes: Set<Int>,
    lastPlayedMidi: Int?,
    isAtMiddleC: Boolean,
    canShiftLeft: Boolean,
    canShiftRight: Boolean,
    sustainEnabled: Boolean,
    tone: PianoTone,
    onToneSelected: (PianoTone) -> Unit,
    quizState: PitchQuizState,
    quizHighlightMidi: Int?,
    quizHighlightColor: androidx.compose.ui.graphics.Color?,
    onShiftLeft: () -> Unit,
    onShiftRight: () -> Unit,
    onResetToMiddleC: () -> Unit,
    onCycleDensity: () -> Unit,
    onToggleSustain: () -> Unit,
    onEnterQuiz: () -> Unit,
    onExitQuiz: () -> Unit,
    onReplayQuiz: () -> Unit,
    onRevealQuiz: () -> Unit,
    onNextQuiz: () -> Unit,
    onToggleQuizWhiteOnly: () -> Unit,
    onNoteDown: (Int) -> Unit,
    onNoteUp: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PitchColors.SurfaceBg)
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
    ) {
        TopPitchBar(
            pressedNotes = pressedNotes,
            lastPlayedMidi = lastPlayedMidi,
            rangeLabel = visibleKeyboard.rangeLabel,
            isAtMiddleC = isAtMiddleC,
            canShiftLeft = canShiftLeft,
            canShiftRight = canShiftRight,
            keyDensity = keyDensity,
            sustainEnabled = sustainEnabled,
            tone = tone,
            onToneSelected = onToneSelected,
            quizState = quizState,
            onShiftLeft = onShiftLeft,
            onShiftRight = onShiftRight,
            onResetToMiddleC = onResetToMiddleC,
            onCycleDensity = onCycleDensity,
            onToggleSustain = onToggleSustain,
            onEnterQuiz = onEnterQuiz,
            onExitQuiz = onExitQuiz,
            onReplayQuiz = onReplayQuiz,
            onRevealQuiz = onRevealQuiz,
            onNextQuiz = onNextQuiz,
            onToggleQuizWhiteOnly = onToggleQuizWhiteOnly,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(PitchColors.TopBarBorder),
        )
        PianoKeyboard(
            visibleKeyboard = visibleKeyboard,
            keyDensity = keyDensity,
            pressedNotes = pressedNotes,
            quizHighlightMidi = quizHighlightMidi,
            quizHighlightColor = quizHighlightColor,
            onNoteDown = onNoteDown,
            onNoteUp = onNoteUp,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        )
    }
}

@Preview(widthDp = 916, heightDp = 422, showBackground = true)
@Composable
fun PianoidScreenPreview() {
    val keyboard = PitchTheory.buildVisibleKeyboard(
        startWhiteIndex = PitchTheory.MIDDLE_C_WHITE_INDEX,
        whiteKeyCount = KeyDensity.MEDIUM.whiteKeyCount,
    )
    PianoidScreenContent(
        visibleKeyboard = keyboard,
        keyDensity = KeyDensity.MEDIUM,
        pressedNotes = setOf(69),
        lastPlayedMidi = 69,
        isAtMiddleC = true,
        canShiftLeft = true,
        canShiftRight = true,
        sustainEnabled = true,
        tone = PianoTone.DEFAULT,
        onToneSelected = {},
        quizState = PitchQuizState(),
        quizHighlightMidi = null,
        quizHighlightColor = null,
        onShiftLeft = {},
        onShiftRight = {},
        onResetToMiddleC = {},
        onCycleDensity = {},
        onToggleSustain = {},
        onEnterQuiz = {},
        onExitQuiz = {},
        onReplayQuiz = {},
        onRevealQuiz = {},
        onNextQuiz = {},
        onToggleQuizWhiteOnly = {},
        onNoteDown = {},
        onNoteUp = {},
    )
}
