package com.pianoid.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Process
import com.pianoid.app.model.PitchTheory
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Low-latency, zero-allocation additive piano synthesizer running on a dedicated audio thread.
 */
class PianoSynthEngine(context: Context) {

    private sealed interface Command {
        data class NoteOn(val midi: Int, val velocity: Float) : Command
        data class NoteOff(val midi: Int) : Command
        data class SetSustain(val enabled: Boolean) : Command
        data object AllNotesOff : Command
    }

    private class Voice {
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

        val phase = DoubleArray(MAX_HARMONICS)
        val phaseInc = DoubleArray(MAX_HARMONICS)
        val harmonicAmp = DoubleArray(MAX_HARMONICS)
        val env = DoubleArray(MAX_HARMONICS)
        val envMul = DoubleArray(MAX_HARMONICS)

        fun reset() {
            active = false
            midi = -1
            releasing = false
            releaseGain = 1.0
        }
    }

    private val sampleRate: Int
    private val framesPerBuffer: Int

    private val wavetable = FloatArray(WAVETABLE_SIZE + 1) { index ->
        sin(2.0 * PI * index / WAVETABLE_SIZE).toFloat()
    }

    private val commandQueue = ConcurrentLinkedQueue<Command>()
    private val voices = Array(MAX_VOICES) { Voice() }
    private var voiceCounter = 0L
    @Volatile
    private var sustainEnabled = true

    @Volatile
    private var running = false
    private var audioThread: Thread? = null
    private val lifecycleLock = Any()

    init {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val nativeSr = audioManager?.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull()
        val nativeFpb = audioManager?.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)?.toIntOrNull()
        sampleRate = if (nativeSr != null && nativeSr in 22050..96000) nativeSr else DEFAULT_SAMPLE_RATE
        framesPerBuffer = if (nativeFpb != null && nativeFpb in 64..1024) nativeFpb else DEFAULT_FRAMES_PER_BUFFER
    }

    fun start() {
        synchronized(lifecycleLock) {
            if (running) return
            running = true
            val thread = Thread(::runAudioLoop, "PianoidAudioThread")
            thread.isDaemon = true
            audioThread = thread
            thread.start()
        }
    }

    fun stop() {
        val threadToJoin: Thread?
        synchronized(lifecycleLock) {
            if (!running) return
            running = false
            threadToJoin = audioThread
            audioThread = null
        }
        try {
            threadToJoin?.join(400)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }

    fun noteOn(midi: Int, velocity: Float = 1.0f) {
        if (midi !in PitchTheory.MIN_MIDI..PitchTheory.MAX_MIDI) return
        commandQueue.offer(Command.NoteOn(midi, velocity.coerceIn(0.1f, 1.0f)))
    }

    fun noteOff(midi: Int) {
        commandQueue.offer(Command.NoteOff(midi))
    }

    fun setSustain(enabled: Boolean) {
        commandQueue.offer(Command.SetSustain(enabled))
    }

    fun allNotesOff() {
        commandQueue.offer(Command.AllNotesOff)
    }

    private fun runAudioLoop() {
        try {
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
        } catch (_: Throwable) {
            // Safe fallback if thread priority adjustment is denied.
        }

        val minBufferBytes = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        val chunkFrames = framesPerBuffer
        val targetBufferBytes = max(minBufferBytes, chunkFrames * 2 * 4)

        val audioTrack = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(targetBufferBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                .build()
        } catch (_: Throwable) {
            running = false
            return
        }

        if (audioTrack.state != AudioTrack.STATE_INITIALIZED) {
            try {
                audioTrack.release()
            } catch (_: Throwable) {
            }
            running = false
            return
        }

        val pcmBuffer = ShortArray(chunkFrames)

        try {
            audioTrack.play()
            while (running) {
                drainCommands()
                renderBlock(pcmBuffer)
                val written = audioTrack.write(pcmBuffer, 0, pcmBuffer.size, AudioTrack.WRITE_BLOCKING)
                if (written < 0) {
                    break
                }
            }
        } catch (_: IllegalStateException) {
            // AudioTrack may be torn down during pause/stop transitions.
        } finally {
            resetAllVoices()
            try {
                audioTrack.pause()
                audioTrack.flush()
                audioTrack.stop()
            } catch (_: IllegalStateException) {
            }
            try {
                audioTrack.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun drainCommands() {
        while (true) {
            val cmd = commandQueue.poll() ?: break
            when (cmd) {
                is Command.NoteOn -> triggerNoteOn(cmd.midi, cmd.velocity)
                is Command.NoteOff -> triggerNoteOff(cmd.midi)
                is Command.SetSustain -> {
                    sustainEnabled = cmd.enabled
                }
                Command.AllNotesOff -> fadeAllVoicesQuickly()
            }
        }
    }

    private fun triggerNoteOn(midi: Int, velocity: Float) {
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
        val fundamentalTau = (1.5 * (440.0 / freq).pow(0.32)).coerceIn(0.35, 3.2)

        voice.active = true
        voice.midi = midi
        voice.ageSamples = 0
        voice.attackSamples = max(1, (sampleRate * ATTACK_SECONDS).toInt())
        voice.hammerEnv = 1.0
        voice.hammerDecayMul = exp(-1.0 / max(1.0, sampleRate * HAMMER_TRANSIENT_SECONDS))
        voice.releasing = false
        voice.releaseGain = 1.0
        voice.releaseStep = 0.0
        voice.velocity = velocity.toDouble()
        voice.startOrder = ++voiceCounter

        val isBass = freq < 160.0
        var count = 0
        for (k in 0 until MAX_HARMONICS) {
            val harmonicNumber = k + 1
            val hFreq = freq * harmonicNumber
            if (hFreq > nyquistLimit) break

            var amp = BASE_HARMONIC_AMPS[k]
            if (isBass && harmonicNumber in 2..4) {
                // Boost upper-mid harmonics so low notes stay clear on phone speakers.
                amp *= BASS_HARMONIC_BOOST[harmonicNumber - 2]
            }

            val harmonicTau = fundamentalTau / (1.0 + 0.58 * k)
            voice.phase[k] = 0.0
            voice.phaseInc[k] = hFreq / sampleRate
            voice.harmonicAmp[k] = amp
            voice.env[k] = 1.0
            voice.envMul[k] = exp(-1.0 / max(1.0, sampleRate * harmonicTau))
            count++
        }
        voice.harmonicCount = count
    }

    private fun triggerNoteOff(midi: Int) {
        if (sustainEnabled) return
        val step = 1.0 / max(1.0, sampleRate * RELEASE_FADE_SECONDS)
        for (voice in voices) {
            if (voice.active && voice.midi == midi && !voice.releasing) {
                voice.releasing = true
                voice.releaseStep = step
            }
        }
    }

    private fun fadeAllVoicesQuickly() {
        val step = 1.0 / max(1.0, sampleRate * RESTRIKE_FADE_SECONDS)
        for (voice in voices) {
            if (voice.active) {
                voice.releasing = true
                voice.releaseStep = max(voice.releaseStep, step)
            }
        }
    }

    private fun resetAllVoices() {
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

    private fun renderBlock(outBuffer: ShortArray) {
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

                val hBoost = 1.0 + 0.35 * voice.hammerEnv
                voice.hammerEnv *= voice.hammerDecayMul

                var sample = 0.0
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
                    sample += wave * voice.harmonicAmp[k] * voice.env[k] * brightness

                    var nextPhase = phase + voice.phaseInc[k]
                    if (nextPhase >= 1.0) nextPhase -= 1.0
                    voice.phase[k] = nextPhase
                    voice.env[k] *= voice.envMul[k]
                }

                val fundamentalEnv = if (hCount > 0) voice.env[0] else 0.0
                if (fundamentalEnv < SILENCE_THRESHOLD) {
                    voice.reset()
                    continue
                }

                mix += sample * attackGain * voice.releaseGain * voice.velocity
            }

            val limited = tanh(mix * MASTER_GAIN)
            val pcm = (limited * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            outBuffer[i] = pcm.toShort()
        }
    }

    companion object {
        private const val DEFAULT_SAMPLE_RATE = 48_000
        private const val DEFAULT_FRAMES_PER_BUFFER = 192
        private const val WAVETABLE_SIZE = 4096
        private const val MAX_VOICES = 16
        private const val MAX_HARMONICS = 6
        private const val ATTACK_SECONDS = 0.004
        private const val HAMMER_TRANSIENT_SECONDS = 0.015
        private const val RELEASE_FADE_SECONDS = 0.065
        private const val RESTRIKE_FADE_SECONDS = 0.012
        private const val MASTER_GAIN = 0.34
        private const val SILENCE_THRESHOLD = 0.0005

        private val BASE_HARMONIC_AMPS = doubleArrayOf(1.0, 0.50, 0.28, 0.16, 0.08, 0.04)
        private val BASS_HARMONIC_BOOST = doubleArrayOf(1.6, 1.5, 1.35)
    }
}
