package com.pianoid.app.ui

import androidx.compose.ui.graphics.Color

object PitchColors {
    val SurfaceBg = Color(0xFF0E1117)
    val TopBarBg = Color(0xFF151922)
    val TopBarBorder = Color(0xFF252B3B)
    val ChipBg = Color(0xFF1F2534)
    val ChipActiveBg = Color(0xFF2B3A5C)
    val ChipBorder = Color(0xFF31394F)
    val TextPrimary = Color(0xFFF3F6FC)
    val TextSecondary = Color(0xFF9AA5B8)
    val TextMuted = Color(0xFF6B7487)

    val WhiteKeyIdleTop = Color(0xFFFCFDFF)
    val WhiteKeyIdleBottom = Color(0xFFE8ECF4)
    val WhiteKeyDivider = Color(0xFFBCC4D4)
    val WhiteKeyLabel = Color(0xFF1E2430)
    val WhiteKeySubLabel = Color(0xFF5D677A)
    val WhiteKeyHzLabel = Color(0xFF7B8599)

    val BlackKeyIdleTop = Color(0xFF2B303B)
    val BlackKeyIdleBottom = Color(0xFF14171E)
    val BlackKeyBevel = Color(0xFF424A5C)
    val BlackKeyLabel = Color(0xFFF1F5F9)
    val BlackKeySubLabel = Color(0xFFAEBACF)

    val QuizCorrect = Color(0xFF22C55E)
    val QuizReveal = Color(0xFFF59E0B)
    val QuizHint = Color(0xFFFB923C)

    // 12 tasteful, distinct pitch-class accents (C .. B)
    private val pitchClassAccents = arrayOf(
        Color(0xFFEF5350), // C
        Color(0xFFF06292), // C#
        Color(0xFFFF7043), // D
        Color(0xFFFFA726), // D#
        Color(0xFFFFCA28), // E
        Color(0xFF66BB6A), // F
        Color(0xFF26A69A), // F#
        Color(0xFF26C6DA), // G
        Color(0xFF42A5F5), // G#
        Color(0xFF5C6BC0), // A
        Color(0xFF7E57C2), // A#
        Color(0xFFAB47BC), // B
    )

    fun pitchClassColor(pitchClass: Int): Color {
        val idx = ((pitchClass % 12) + 12) % 12
        return pitchClassAccents[idx]
    }
}
