package com.pianoid.app.model

import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow

data class PitchInfo(
    val midi: Int,
    val pitchClass: Int,
    val octave: Int,
    val isBlackKey: Boolean,
    val sharpName: String,
    val flatName: String,
    val scientificName: String,
    val scientificFlatName: String,
    val displayName: String,
    val fixedDoSolfege: String,
    val helmholtzName: String,
    val isMiddleC: Boolean,
    val frequencyHz: Double,
    val formattedHz: String,
    val compactHz: String,
)

data class VisibleKeyboard(
    val startWhiteIndex: Int,
    val whiteKeys: List<PitchInfo>,
    val blackKeys: List<Pair<Int, PitchInfo>>,
) {
    val rangeLabel: String
        get() = if (whiteKeys.isEmpty()) "" else "${whiteKeys.first().scientificName}–${whiteKeys.last().scientificName}"

    fun allVisibleMidis(whiteKeysOnly: Boolean): List<Int> {
        if (whiteKeysOnly) return whiteKeys.map { it.midi }
        val result = ArrayList<Int>(whiteKeys.size + blackKeys.size)
        val blackByLeft = blackKeys.associateBy({ it.first }, { it.second.midi })
        for (i in whiteKeys.indices) {
            result.add(whiteKeys[i].midi)
            val blackMidi = blackByLeft[i]
            if (blackMidi != null) result.add(blackMidi)
        }
        return result
    }
}

enum class KeyDensity(val whiteKeyCount: Int, val label: String) {
    LARGE(8, "8键"),
    MEDIUM(11, "11键"),
    WIDE(15, "15键"),
    ;

    fun next(): KeyDensity = entries[(ordinal + 1) % entries.size]
}

object PitchTheory {
    const val MIN_MIDI = 21 // A0
    const val MAX_MIDI = 108 // C8
    const val MIDDLE_C_MIDI = 60 // C4
    const val MIDDLE_C_WHITE_INDEX = 23

    private val SHARP_NAMES = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    private val FLAT_NAMES = arrayOf("C", "D♭", "D", "E♭", "E", "F", "G♭", "G", "A♭", "A", "B♭", "B")
    private val FIXED_DO_SOLFEGE = arrayOf(
        "Do", "#Do", "Re", "#Re", "Mi", "Fa", "#Fa", "Sol", "#Sol", "La", "#La", "Si",
    )
    private val BLACK_PITCH_CLASSES = setOf(1, 3, 6, 8, 10)
    private val SUPERSCRIPTS = arrayOf("", "¹", "²", "³", "⁴", "⁵")

    private val pitchByMidi: Array<PitchInfo> = Array(MAX_MIDI - MIN_MIDI + 1) { offset ->
        createPitchInfo(MIN_MIDI + offset)
    }

    val allPitches: List<PitchInfo> = pitchByMidi.toList()

    val whiteKeyMidis: List<Int> = allPitches.filterNot { it.isBlackKey }.map { it.midi }

    fun pitchOf(midi: Int): PitchInfo {
        require(midi in MIN_MIDI..MAX_MIDI) { "MIDI note out of 88-key range: $midi" }
        return pitchByMidi[midi - MIN_MIDI]
    }

    fun frequencyHz(midi: Int): Double = 440.0 * 2.0.pow((midi - 69) / 12.0)

    fun describeInterval(lowMidi: Int, highMidi: Int): String {
        val semitones = abs(highMidi - lowMidi)
        return when (semitones) {
            0 -> "同度"
            1 -> "小二度"
            2 -> "大二度"
            3 -> "小三度"
            4 -> "大三度"
            5 -> "纯四度"
            6 -> "增四/减五度"
            7 -> "纯五度"
            8 -> "小六度"
            9 -> "大六度"
            10 -> "小七度"
            11 -> "大七度"
            12 -> "纯八度"
            else -> "${semitones}半音"
        }
    }

    fun buildVisibleKeyboard(startWhiteIndex: Int, whiteKeyCount: Int): VisibleKeyboard {
        val count = whiteKeyCount.coerceIn(1, whiteKeyMidis.size)
        val maxStart = whiteKeyMidis.size - count
        val clampedStart = startWhiteIndex.coerceIn(0, maxStart)

        val whiteKeys = ArrayList<PitchInfo>(count)
        for (i in 0 until count) {
            whiteKeys.add(pitchOf(whiteKeyMidis[clampedStart + i]))
        }

        // Only include black keys strictly between consecutive visible white keys.
        val blackKeys = ArrayList<Pair<Int, PitchInfo>>()
        for (i in 0 until count - 1) {
            val leftMidi = whiteKeys[i].midi
            val rightMidi = whiteKeys[i + 1].midi
            if (rightMidi - leftMidi == 2) {
                blackKeys.add(i to pitchOf(leftMidi + 1))
            }
        }

        return VisibleKeyboard(
            startWhiteIndex = clampedStart,
            whiteKeys = whiteKeys,
            blackKeys = blackKeys,
        )
    }

    private fun createPitchInfo(midi: Int): PitchInfo {
        val pitchClass = midi % 12
        val octave = midi / 12 - 1
        val isBlack = pitchClass in BLACK_PITCH_CLASSES
        val sharp = SHARP_NAMES[pitchClass]
        val flat = FLAT_NAMES[pitchClass]
        val scientific = "$sharp$octave"
        val scientificFlat = "$flat$octave"
        val display = if (isBlack) "$scientific / $scientificFlat" else scientific
        val freq = frequencyHz(midi)
        val formattedHz = String.format(Locale.US, "%.2f Hz", freq)
        val compactHz = if (freq < 100.0) {
            String.format(Locale.US, "%.1f", freq)
        } else {
            String.format(Locale.US, "%.0f", freq)
        }

        return PitchInfo(
            midi = midi,
            pitchClass = pitchClass,
            octave = octave,
            isBlackKey = isBlack,
            sharpName = sharp,
            flatName = flat,
            scientificName = scientific,
            scientificFlatName = scientificFlat,
            displayName = display,
            fixedDoSolfege = FIXED_DO_SOLFEGE[pitchClass],
            helmholtzName = toHelmholtz(sharp, octave),
            isMiddleC = midi == MIDDLE_C_MIDI,
            frequencyHz = freq,
            formattedHz = formattedHz,
            compactHz = compactHz,
        )
    }

    private fun toHelmholtz(sharpName: String, octave: Int): String = when {
        octave == 0 -> "${sharpName}₂"
        octave == 1 -> "${sharpName}₁"
        octave == 2 -> sharpName
        octave == 3 -> sharpName.lowercase(Locale.US)
        octave in 4..8 -> "${sharpName.lowercase(Locale.US)}${SUPERSCRIPTS[octave - 3]}"
        else -> "$sharpName$octave"
    }
}
