package com.pianoid.app

import com.pianoid.app.model.KeyDensity
import com.pianoid.app.model.PitchTheory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PitchTheoryTest {

    @Test
    fun referenceFrequenciesAreAccurate() {
        assertEquals(440.00, PitchTheory.frequencyHz(69), 0.001)
        assertEquals(261.6256, PitchTheory.frequencyHz(60), 0.01)
        assertEquals(27.50, PitchTheory.frequencyHz(21), 0.01)
        assertEquals(4186.01, PitchTheory.frequencyHz(108), 0.02)
    }

    @Test
    fun standard88KeyWhiteKeyCountAndMiddleC() {
        assertEquals(88, PitchTheory.allPitches.size)
        assertEquals(52, PitchTheory.whiteKeyMidis.size)
        assertEquals(60, PitchTheory.whiteKeyMidis[PitchTheory.MIDDLE_C_WHITE_INDEX])
        assertEquals(23, PitchTheory.MIDDLE_C_WHITE_INDEX)
        assertTrue(PitchTheory.pitchOf(60).isMiddleC)
        assertEquals("C4", PitchTheory.pitchOf(60).displayName)
        assertEquals("C#4 / D♭4", PitchTheory.pitchOf(61).displayName)
        assertEquals("La", PitchTheory.pitchOf(69).fixedDoSolfege)
        assertEquals("a¹", PitchTheory.pitchOf(69).helmholtzName)
        assertEquals("A₂", PitchTheory.pitchOf(21).helmholtzName)
        assertEquals("c⁵", PitchTheory.pitchOf(108).helmholtzName)
    }

    @Test
    fun buildVisibleKeyboardMiddleCMediumHasNoDanglingBlackKey() {
        val visible = PitchTheory.buildVisibleKeyboard(
            startWhiteIndex = PitchTheory.MIDDLE_C_WHITE_INDEX,
            whiteKeyCount = KeyDensity.MEDIUM.whiteKeyCount,
        )
        assertEquals(11, visible.whiteKeys.size)
        assertEquals("C4", visible.whiteKeys.first().scientificName)
        assertEquals("F5", visible.whiteKeys.last().scientificName)
        assertEquals("C4–F5", visible.rangeLabel)

        val expectedBlacks = listOf("C#4", "D#4", "F#4", "G#4", "A#4", "C#5", "D#5")
        assertEquals(expectedBlacks, visible.blackKeys.map { it.second.scientificName })
        for ((leftIdx, _) in visible.blackKeys) {
            assertTrue(leftIdx in 0 until visible.whiteKeys.lastIndex)
        }
    }

    @Test
    fun buildVisibleKeyboardClampsEdges() {
        val low = PitchTheory.buildVisibleKeyboard(startWhiteIndex = -10, whiteKeyCount = 8)
        assertEquals(0, low.startWhiteIndex)
        assertEquals("A0", low.whiteKeys.first().scientificName)

        val high = PitchTheory.buildVisibleKeyboard(startWhiteIndex = 999, whiteKeyCount = 8)
        assertEquals(52 - 8, high.startWhiteIndex)
        assertEquals("C8", high.whiteKeys.last().scientificName)
        assertFalse(high.whiteKeys.last().isBlackKey)
    }

    @Test
    fun describeIntervalMatchesExpectedNames() {
        assertEquals("同度", PitchTheory.describeInterval(60, 60))
        assertEquals("大三度", PitchTheory.describeInterval(60, 64))
        assertEquals("纯五度", PitchTheory.describeInterval(60, 67))
        assertEquals("纯八度", PitchTheory.describeInterval(60, 72))
        assertEquals("15半音", PitchTheory.describeInterval(60, 75))
    }
}
