package com.pianoid.app.audio

import com.pianoid.app.model.PitchTheory
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Single-threaded DSP. All per-voice storage is allocated before playback. */
internal class PianoRenderer(private val sampleRate: Int) {
    private class Voice(maxPartials: Int) {
        var active = false
        var midi = -1
        var ageSamples = 0
        var attackSamples = 1
        var hammerDecayMul = 0.0
        var hammerEnv = 0.0
        var releasing = false
        var releaseGain = 1.0
        var releaseStep = 0.0
        var velocity = 1.0
        var startOrder = 0L
        var harmonicCount = 0

        val phase = DoubleArray(maxPartials)
        val phaseInc = DoubleArray(maxPartials)
        val env = DoubleArray(maxPartials)
        val envMul = DoubleArray(maxPartials)

        fun reset() {
            active = false
            midi = -1
            releasing = false
            releaseGain = 1.0
        }
    }

    private val wavetable = FloatArray(WAVETABLE_SIZE + 1) { index ->
        sin(2.0 * PI * index / WAVETABLE_SIZE).toFloat()
    }

    private val maxPartials = PianoTone.entries.maxOf { it.partialCount }
    private val voices = Array(MAX_VOICES) { Voice(maxPartials) }
    private var voiceCounter = 0L
    private var tone = PianoTone.DEFAULT
    var sustainEnabled = true

    fun setTone(next: PianoTone) {
        if (tone == next) return
        fadeAllVoicesQuickly()
        tone = next
    }

    fun noteOn(midi: Int, velocity: Float) {
        // Re-striking an active MIDI note: fade existing voice quickly to avoid pops/clicks.
        for (voice in voices) {
            if (voice.active && voice.midi == midi && !voice.releasing) {
                voice.releasing = true
                voice.releaseStep = 1.0 / max(1.0, sampleRate * RESTRIKE_FADE_SECONDS)
            }
        }

        val voice = acquireVoice()
        val freq = PitchTheory.frequencyHz(midi)
        val nyquistLimit = 0.45 * sampleRate
        val fundamentalTau = (tone.decaySeconds * (440.0 / freq).pow(0.32)).coerceIn(0.34, 2.8)
        val bass = ((60 - midi) / 28.0).coerceIn(0.0, 1.0)
        val stiffness = tone.stiffness * (freq / 440.0).pow(0.6)

        voice.active = true
        voice.midi = midi
        voice.ageSamples = 0
        voice.attackSamples = max(1, (sampleRate * tone.attackMs / 1000).toInt())
        voice.hammerEnv = tone.hammerBoost * velocity
        voice.hammerDecayMul = exp(-1000.0 / (sampleRate * tone.hammerMs))
        voice.releasing = false
        voice.releaseGain = 1.0
        voice.releaseStep = 0.0
        voice.startOrder = ++voiceCounter

        var count = 0
        var energy = 0.0
        for (k in 0 until tone.partialCount) {
            val n = k + 1
            // Stiff strings stretch upper partials. Keep n=1 exactly at the quiz pitch.
            val partialHz = freq * n * sqrt(1.0 + stiffness * (n * n - 1))
            if (partialHz >= nyquistLimit) break

            // Bring bass overtones into the phone speaker's range without a register jump.
            // Taper the very highest partials and let a lighter touch sound softer.
            val bassLift = when (n) {
                1 -> 1.0
                2, 3, 4 -> 1.0 + 0.52 * bass
                else -> 1.0 + 0.85 * bass
            }
            val treble = ((partialHz - 3800.0) / 10000.0).coerceIn(0.0, 1.0)
            val touch = 1.0 - (1.0 - velocity) * k / tone.partialCount
            val amp = tone.amplitude(k) * bassLift * touch * (1.0 - 0.96 * treble)
            val harmonicTau = fundamentalTau / (1.0 + tone.damping * k)
            // Stagger partial phases so their attack peaks don't all coincide.
            voice.phase[k] = (0.031 * k * k) % 1.0
            voice.phaseInc[k] = partialHz / sampleRate
            voice.env[k] = amp
            voice.envMul[k] = exp(-1.0 / (sampleRate * harmonicTau))
            energy += amp * amp
            count++
        }
        voice.harmonicCount = count
        voice.velocity = velocity / sqrt(energy)
    }

    fun noteOff(midi: Int) {
        if (sustainEnabled) return
        val step = 1.0 / max(1.0, sampleRate * RELEASE_FADE_SECONDS)
        for (voice in voices) {
            if (voice.active && voice.midi == midi && !voice.releasing) {
                voice.releasing = true
                voice.releaseStep = step
            }
        }
    }

    fun fadeAllVoicesQuickly() {
        val step = 1.0 / max(1.0, sampleRate * RESTRIKE_FADE_SECONDS)
        for (voice in voices) {
            if (voice.active) {
                voice.releasing = true
                voice.releaseStep = max(voice.releaseStep, step)
            }
        }
    }

    fun resetAllVoices() {
        for (voice in voices) {
            voice.reset()
        }
    }

    private fun acquireVoice(): Voice {
        // 1. Free slot
        for (voice in voices) {
            if (!voice.active) return voice
        }
        // 2. Oldest releasing voice
        var chosen: Voice? = null
        for (voice in voices) {
            if (voice.releasing && (chosen == null || voice.startOrder < chosen.startOrder)) {
                chosen = voice
            }
        }
        if (chosen != null) return chosen

        // 3. Oldest active voice
        var oldest = voices[0]
        for (i in 1 until voices.size) {
            if (voices[i].startOrder < oldest.startOrder) {
                oldest = voices[i]
            }
        }
        return oldest
    }

    fun renderBlock(outBuffer: ShortArray) {
        val size = outBuffer.size
        for (i in 0 until size) {
            var mix = 0.0
            for (v in 0 until MAX_VOICES) {
                val voice = voices[v]
                if (!voice.active) continue

                val attackGain = if (voice.ageSamples < voice.attackSamples) {
                    voice.ageSamples.toDouble() / voice.attackSamples
                } else {
                    1.0
                }
                voice.ageSamples++

                if (voice.releasing) {
                    voice.releaseGain -= voice.releaseStep
                    if (voice.releaseGain <= 0.0) {
                        voice.reset()
                        continue
                    }
                }

                val hBoost = 1.0 + voice.hammerEnv
                voice.hammerEnv *= voice.hammerDecayMul

                var sample = 0.0
                // Stop evaluating inaudible upper partials on long sustained notes.
                while (voice.harmonicCount > 1 && voice.env[voice.harmonicCount - 1] < SILENCE_THRESHOLD) {
                    voice.harmonicCount--
                }
                val hCount = voice.harmonicCount
                for (k in 0 until hCount) {
                    val phase = voice.phase[k]
                    val scaled = phase * WAVETABLE_SIZE
                    val idx = scaled.toInt()
                    val frac = (scaled - idx).toFloat()
                    val s0 = wavetable[idx]
                    val s1 = wavetable[idx + 1]
                    val wave = s0 + (s1 - s0) * frac

                    val brightness = if (k >= 1) hBoost else 1.0
                    sample += wave * voice.env[k] * brightness

                    var nextPhase = phase + voice.phaseInc[k]
                    if (nextPhase >= 1.0) nextPhase -= 1.0
                    voice.phase[k] = nextPhase
                    voice.env[k] *= voice.envMul[k]
                }

                if (voice.env[0] < SILENCE_THRESHOLD) {
                    voice.reset()
                    continue
                }

                mix += sample * attackGain * voice.releaseGain * voice.velocity
            }

            // Keep single notes linear. Round only the peaks of loud chords.
            val x = mix * MASTER_GAIN
            val excess = abs(x) - KNEE
            val limited = if (excess <= 0.0) x else {
                val peak = KNEE + (1.0 - KNEE) * excess / (1.0 - KNEE + excess)
                if (x < 0) -peak else peak
            }
            outBuffer[i] = (limited * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private companion object {
        const val WAVETABLE_SIZE = 4096
        const val MAX_VOICES = 16
        const val RELEASE_FADE_SECONDS = 0.065
        const val RESTRIKE_FADE_SECONDS = 0.012
        const val MASTER_GAIN = 0.36
        const val KNEE = 0.72
        const val SILENCE_THRESHOLD = 0.0005
    }
}
