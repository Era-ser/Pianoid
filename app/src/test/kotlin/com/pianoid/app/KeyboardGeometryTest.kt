package com.pianoid.app

import com.pianoid.app.model.KeyDensity
import com.pianoid.app.model.PitchTheory
import com.pianoid.app.ui.KeyboardGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyboardGeometryTest {

    @Test
    fun blackKeyTakesPriorityInUpperRegionAndWhiteKeyBelow() {
        val visible = PitchTheory.buildVisibleKeyboard(PitchTheory.MIDDLE_C_WHITE_INDEX, 11)
        val layout = KeyboardGeometry.computeLayout(visible, width = 1100f, height = 500f)

        val cSharp = layout.blackKeys.first { it.pitch.scientificName == "C#4" }
        val centerX = (cSharp.rect.left + cSharp.rect.right) / 2f

        // Upper region hits C#4 (MIDI 61)
        val upperHit = KeyboardGeometry.hitTest(centerX, layout.blackKeyHeight * 0.5f, layout)
        assertEquals(61, upperHit)

        // Lower region directly below hits white key underneath (C4=60 or D4=62)
        val lowerHit = KeyboardGeometry.hitTest(centerX, layout.blackKeyHeight + 40f, layout)
        assertTrue(lowerHit == 60 || lowerHit == 62)
    }

    @Test
    fun boundaryAndOutOfBoundsHitTests() {
        val visible = PitchTheory.buildVisibleKeyboard(PitchTheory.MIDDLE_C_WHITE_INDEX, 11)
        val layout = KeyboardGeometry.computeLayout(visible, width = 1100f, height = 500f)

        assertEquals(60, KeyboardGeometry.hitTest(1f, 450f, layout))
        assertEquals(77, KeyboardGeometry.hitTest(1099f, 450f, layout))
        assertNull(KeyboardGeometry.hitTest(-1f, 200f, layout))
        assertNull(KeyboardGeometry.hitTest(1101f, 200f, layout))
        assertNull(KeyboardGeometry.hitTest(200f, -5f, layout))
        assertNull(KeyboardGeometry.hitTest(200f, 505f, layout))
    }

    @Test
    fun blackKeysNeverOverlapAcrossAllDensities() {
        for (density in KeyDensity.entries) {
            val visible = PitchTheory.buildVisibleKeyboard(
                startWhiteIndex = PitchTheory.MIDDLE_C_WHITE_INDEX,
                whiteKeyCount = density.whiteKeyCount,
            )
            val layout = KeyboardGeometry.computeLayout(visible, width = 1200f, height = 400f)
            for (i in 0 until layout.blackKeys.lastIndex) {
                val current = layout.blackKeys[i].rect
                val next = layout.blackKeys[i + 1].rect
                assertTrue(
                    "Overlap in $density between ${layout.blackKeys[i].pitch.scientificName} and ${layout.blackKeys[i + 1].pitch.scientificName}",
                    current.right < next.left,
                )
            }
        }
    }
}
