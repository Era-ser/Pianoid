package com.pianoid.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pianoid.app.audio.PianoTone
import com.pianoid.app.model.KeyDensity
import com.pianoid.app.model.PitchQuizState
import com.pianoid.app.model.PitchTheory
import com.pianoid.app.model.QuizFeedback

@Composable
fun TopPitchBar(
    pressedNotes: Set<Int>,
    lastPlayedMidi: Int?,
    rangeLabel: String,
    isAtMiddleC: Boolean,
    canShiftLeft: Boolean,
    canShiftRight: Boolean,
    keyDensity: KeyDensity,
    sustainEnabled: Boolean,
    tone: PianoTone,
    onToneSelected: (PianoTone) -> Unit,
    quizState: PitchQuizState,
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
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(74.dp)
            .background(PitchColors.TopBarBg)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (quizState.active) {
            QuizTopBarContent(
                quizState = quizState,
                onReplayQuiz = onReplayQuiz,
                onRevealQuiz = onRevealQuiz,
                onNextQuiz = onNextQuiz,
                onToggleQuizWhiteOnly = onToggleQuizWhiteOnly,
                modifier = Modifier.weight(1f),
            )
        } else {
            FreePlayTopBarContent(
                pressedNotes = pressedNotes,
                lastPlayedMidi = lastPlayedMidi,
                rangeLabel = rangeLabel,
                isAtMiddleC = isAtMiddleC,
                canShiftLeft = canShiftLeft,
                canShiftRight = canShiftRight,
                keyDensity = keyDensity,
                sustainEnabled = sustainEnabled,
                onShiftLeft = onShiftLeft,
                onShiftRight = onShiftRight,
                onResetToMiddleC = onResetToMiddleC,
                onCycleDensity = onCycleDensity,
                onToggleSustain = onToggleSustain,
                modifier = Modifier.weight(1f),
            )
        }

        // Keep both actions within reach even when the other controls scroll.
        PianoToneMenu(tone = tone, onToneSelected = onToneSelected)
        ActionChip(
            text = if (quizState.active) "退出" else "听音",
            active = quizState.active,
            activeAccent = PitchColors.QuizCorrect,
            onClick = if (quizState.active) onExitQuiz else onEnterQuiz,
        )
    }
}

@Composable
private fun FreePlayTopBarContent(
    pressedNotes: Set<Int>,
    lastPlayedMidi: Int?,
    rangeLabel: String,
    isAtMiddleC: Boolean,
    canShiftLeft: Boolean,
    canShiftRight: Boolean,
    keyDensity: KeyDensity,
    sustainEnabled: Boolean,
    onShiftLeft: () -> Unit,
    onShiftRight: () -> Unit,
    onResetToMiddleC: () -> Unit,
    onCycleDensity: () -> Unit,
    onToggleSustain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // Left: Prominent Absolute Pitch Readout (~46% width)
        Box(
            modifier = Modifier
                .weight(0.47f)
                .padding(end = 10.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            PitchReadout(
                pressedNotes = pressedNotes,
                lastPlayedMidi = lastPlayedMidi,
            )
        }

        // Right: Ultra-simple single-row controls (~53% width)
        Row(
            modifier = Modifier
                .weight(0.53f)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        ) {
            // Octave shift pill
            Row(
                modifier = Modifier
                    .height(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(PitchColors.ChipBg)
                    .border(1.dp, PitchColors.ChipBorder, RoundedCornerShape(10.dp)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 38.dp)
                        .alpha(if (canShiftLeft) 1f else 0.35f)
                        .clickable(enabled = canShiftLeft, onClick = onShiftLeft),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "◀",
                        color = PitchColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Box(
                    modifier = Modifier
                        .height(38.dp)
                        .clickable(enabled = !isAtMiddleC, onClick = onResetToMiddleC)
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = rangeLabel,
                        style = TextStyle(
                            color = if (isAtMiddleC) PitchColors.TextPrimary else Color(0xFF93C5FD),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 38.dp)
                        .alpha(if (canShiftRight) 1f else 0.35f)
                        .clickable(enabled = canShiftRight, onClick = onShiftRight),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "▶",
                        color = PitchColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            ActionChip(
                text = keyDensity.label,
                active = false,
                onClick = onCycleDensity,
            )

            ActionChip(
                text = "延音",
                active = sustainEnabled,
                activeAccent = Color(0xFF38BDF8),
                onClick = onToggleSustain,
            )
        }
    }
}

@Composable
private fun PitchReadout(
    pressedNotes: Set<Int>,
    lastPlayedMidi: Int?,
) {
    val sorted = pressedNotes.sorted()
    when {
        sorted.size >= 3 -> {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    for (midi in sorted) {
                        val p = PitchTheory.pitchOf(midi)
                        val accent = PitchColors.pitchClassColor(p.pitchClass)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(accent.copy(alpha = 0.22f))
                                .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = p.scientificName,
                                style = TextStyle(
                                    color = PitchColors.TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                ),
                            )
                        }
                    }
                }
                Text(
                    text = "同时按下 ${sorted.size} 音 · 跨度 ${PitchTheory.describeInterval(sorted.first(), sorted.last())}",
                    style = TextStyle(
                        color = PitchColors.TextSecondary,
                        fontSize = 12.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        sorted.size == 2 -> {
            val low = PitchTheory.pitchOf(sorted[0])
            val high = PitchTheory.pitchOf(sorted[1])
            val interval = PitchTheory.describeInterval(low.midi, high.midi)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "${low.scientificName} + ${high.scientificName}",
                    style = TextStyle(
                        color = PitchColors.TextPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum",
                    ),
                    maxLines = 1,
                )
                Column {
                    Text(
                        text = interval,
                        color = Color(0xFF93C5FD),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "${String.format(java.util.Locale.US, "%.1f", low.frequencyHz)} / ${String.format(java.util.Locale.US, "%.1f", high.frequencyHz)} Hz",
                        style = TextStyle(
                            color = PitchColors.TextSecondary,
                            fontSize = 11.5.sp,
                            fontFeatureSettings = "tnum",
                        ),
                        maxLines = 1,
                    )
                }
            }
        }

        sorted.size == 1 || lastPlayedMidi != null -> {
            val isLive = sorted.size == 1
            val midi = if (isLive) sorted[0] else lastPlayedMidi!!
            val pitch = PitchTheory.pitchOf(midi)
            val accent = PitchColors.pitchClassColor(pitch.pitchClass)

            Row(
                modifier = Modifier.alpha(if (isLive) 1f else 0.78f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
                Text(
                    text = pitch.displayName,
                    style = TextStyle(
                        color = PitchColors.TextPrimary,
                        fontSize = if (pitch.isBlackKey) 23.sp else 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum",
                    ),
                    maxLines = 1,
                )
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "${pitch.fixedDoSolfege} · ${pitch.formattedHz}",
                            style = TextStyle(
                                color = accent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum",
                            ),
                            maxLines = 1,
                        )
                        if (pitch.isMiddleC) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(accent.copy(alpha = 0.25f))
                                    .padding(horizontal = 5.dp, vertical = 1.dp),
                            ) {
                                Text(
                                    text = "中央C",
                                    color = PitchColors.TextPrimary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                    Text(
                        text = "亥姆霍兹 ${pitch.helmholtzName} · MIDI ${pitch.midi}",
                        style = TextStyle(
                            color = PitchColors.TextSecondary,
                            fontSize = 11.5.sp,
                            fontFeatureSettings = "tnum",
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        else -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(PitchColors.TextMuted),
                )
                Text(
                    text = "按下琴键显示绝对音高 · A4 = 440 Hz",
                    style = TextStyle(
                        color = PitchColors.TextSecondary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum",
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun QuizTopBarContent(
    quizState: PitchQuizState,
    onReplayQuiz: () -> Unit,
    onRevealQuiz: () -> Unit,
    onNextQuiz: () -> Unit,
    onToggleQuizWhiteOnly: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val targetPitch = quizState.targetMidi?.let { PitchTheory.pitchOf(it) }
    val guessedPitch = quizState.lastGuessedMidi?.let { PitchTheory.pitchOf(it) }

    val (message, messageColor) = when (quizState.feedback) {
        QuizFeedback.WAITING -> "听音辨高 · 请在下方按下对应琴键" to PitchColors.TextPrimary
        QuizFeedback.TOO_LOW -> {
            val g = guessedPitch?.let { "${it.scientificName} (${it.formattedHz})" } ?: ""
            "你按了 $g · 目标偏高 ↑" to PitchColors.QuizHint
        }
        QuizFeedback.TOO_HIGH -> {
            val g = guessedPitch?.let { "${it.scientificName} (${it.formattedHz})" } ?: ""
            "你按了 $g · 目标偏低 ↓" to PitchColors.QuizHint
        }
        QuizFeedback.CORRECT -> {
            val t = targetPitch?.let { "${it.displayName} · ${it.formattedHz}" } ?: ""
            "✓ 正确！$t" to PitchColors.QuizCorrect
        }
        QuizFeedback.REVEALED -> {
            val t = targetPitch?.let { "${it.displayName} · ${it.formattedHz}" } ?: ""
            "答案：$t" to PitchColors.QuizReveal
        }
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = message,
            modifier = Modifier
                .weight(0.45f)
                .padding(end = 10.dp),
            style = TextStyle(
                color = messageColor,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        Row(
            modifier = Modifier
                .weight(0.55f)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.End),
        ) {
            Box(
                modifier = Modifier
                    .height(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(PitchColors.ChipBg)
                    .border(1.dp, PitchColors.ChipBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "对 ${quizState.correctCount}/${quizState.totalAttempts}",
                    style = TextStyle(
                        color = PitchColors.QuizCorrect,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                )
            }

            ActionChip(text = "重播", active = false, onClick = onReplayQuiz)
            ActionChip(text = "答案", active = quizState.feedback == QuizFeedback.REVEALED, activeAccent = PitchColors.QuizReveal, onClick = onRevealQuiz)
            ActionChip(text = "下一题", active = false, onClick = onNextQuiz)
            ActionChip(
                text = if (quizState.whiteKeysOnly) "白键" else "全音",
                active = quizState.whiteKeysOnly,
                activeAccent = Color(0xFF93C5FD),
                onClick = onToggleQuizWhiteOnly,
            )
        }
    }
}

@Composable
private fun ActionChip(
    text: String,
    active: Boolean,
    activeAccent: Color = Color(0xFF60A5FA),
    onClick: () -> Unit,
) {
    val bg = if (active) activeAccent.copy(alpha = 0.22f) else PitchColors.ChipBg
    val borderColor = if (active) activeAccent else PitchColors.ChipBorder
    val textColor = if (active) activeAccent else PitchColors.TextPrimary

    Box(
        modifier = Modifier
            .height(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 13.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}
