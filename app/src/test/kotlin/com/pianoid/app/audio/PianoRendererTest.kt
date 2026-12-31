package com.pianoid.app.audio

import com.pianoid.app.model.PitchTheory
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PianoRendererTest {
    private val rate = 48_000

    @Test
    fun savedToneHasStableIdAndSafeDefault() {
        assertEquals(PianoTone.BRIGHT, PianoTone.fromId(null))
        assertEquals(PianoTone.BRIGHT, PianoTone.fromId("removed"))
        for (tone in PianoTone.entries) assertEquals(tone, PianoTone.fromId(tone.id))
    }

    @Test
    fun fullKeyboardProducesSoundAtSupportedSampleRates() {
        for (sampleRate in listOf(22_050, 44_100, rate, 96_000)) {
            val renderer = PianoRenderer(sampleRate)
            val block = ShortArray(sampleRate / 50)
            for (tone in PianoTone.entries) {
                renderer.setTone(tone)
                for (midi in PitchTheory.MIN_MIDI..PitchTheory.MAX_MIDI) {
                    renderer.resetAllVoices()
                    renderer.noteOn(midi, 1f)
                    renderer.renderBlock(block)
                    val peak = block.maxOf { abs(it.toInt()) }
                    assertTrue("$tone at $sampleRate Hz, MIDI $midi: $peak", peak in 1000..32000)
                }
            }
        }
    }

    @Test
    fun a4StaysInTuneAndHasDistinctOvertoneBalance() {
        val brightness = PianoTone.entries.associateWith { tone ->
            val samples = ShortArray(rate / 2)
            val renderer = PianoRenderer(rate)
            renderer.setTone(tone)
            renderer.noteOn(69, 1f)
            renderer.renderBlock(samples)
            val fundamental = amplitude(samples, 440.0, samples.size)
            assertTrue(fundamental > 10 * amplitude(samples, 438.0, samples.size))
            assertTrue(fundamental > 10 * amplitude(samples, 442.0, samples.size))
            // Compare the first 50 ms relative to the fundamental, independent of volume.
            val onset = rate / 20
            (3..6).sumOf { amplitude(samples, 440.0 * it, onset) } / amplitude(samples, 440.0, onset)
        }
        val ordered = listOf(PianoTone.BRIGHT, PianoTone.CRYSTAL, PianoTone.BALANCED, PianoTone.WARM)
        for ((a, b) in ordered.zipWithNext()) {
            assertTrue(brightness.toString(), brightness.getValue(a) > brightness.getValue(b) * 1.05)
        }
    }

    @Test
    fun toneSwitchFadesSustainedVoicesAndNewNoteUsesNewTone() {
        val renderer = PianoRenderer(rate)
        renderer.noteOn(60, 1f)
        val block = ShortArray(rate / 40)
        renderer.renderBlock(block)
        renderer.noteOff(60)
        renderer.setTone(PianoTone.DEFAULT)
        renderer.renderBlock(block)
        assertTrue(block.any { it != 0.toShort() })

        renderer.setTone(PianoTone.WARM)
        renderer.renderBlock(block)
        assertTrue(block.take(100).any { it != 0.toShort() })
        assertTrue(block.takeLast(500).all { it == 0.toShort() })
        renderer.noteOn(69, 1f)
        renderer.renderBlock(block)

        val fresh = PianoRenderer(rate)
        fresh.setTone(PianoTone.WARM)
        fresh.noteOn(69, 1f)
        val reference = ShortArray(block.size)
        fresh.renderBlock(reference)
        assertArrayEquals(reference, block)
    }

    @Test
    fun fullPolyphonyAndRestrikesStayWithinPcmRangeAndRelease() {
        val renderer = PianoRenderer(rate)
        renderer.sustainEnabled = false
        val block = ShortArray(rate / 10)
        for (tone in PianoTone.entries) {
            renderer.setTone(tone)
            repeat(2) {
                for (midi in 48..63) renderer.noteOn(midi, 1f)
                renderer.renderBlock(block)
                assertTrue(block.maxOf { abs(it.toInt()) } in 5000 until Short.MAX_VALUE.toInt())
            }
            for (midi in 48..63) renderer.noteOff(midi)
            renderer.renderBlock(block)
            assertTrue(block.takeLast(1000).all { it == 0.toShort() })
        }
    }

    private fun amplitude(samples: ShortArray, hz: Double, length: Int): Double {
        var real = 0.0
        var imaginary = 0.0
        for (i in 0 until length) {
            val phase = 2 * PI * hz * i / rate
            real += samples[i] * cos(phase)
            imaginary += samples[i] * sin(phase)
        }
        return hypot(real, imaginary) * 2 / length
    }
}
