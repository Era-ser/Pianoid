package com.pianoid.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Process
import com.pianoid.app.model.PitchTheory
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.max

/**
 * Low-latency, zero-allocation additive piano synthesizer running on a dedicated audio thread.
 */
class PianoSynthEngine(context: Context) {

    private sealed interface Command {
        data class NoteOn(val midi: Int, val velocity: Float) : Command
        data class NoteOff(val midi: Int) : Command
        data class SetTone(val tone: PianoTone) : Command
        data class SetSustain(val enabled: Boolean) : Command
        data object AllNotesOff : Command
    }

    private val sampleRate: Int
    private val framesPerBuffer: Int
    private val renderer: PianoRenderer
    private val commandQueue = ConcurrentLinkedQueue<Command>()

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
        renderer = PianoRenderer(sampleRate)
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

    fun setTone(tone: PianoTone) {
        commandQueue.offer(Command.SetTone(tone))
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
                renderer.renderBlock(pcmBuffer)
                val written = audioTrack.write(pcmBuffer, 0, pcmBuffer.size, AudioTrack.WRITE_BLOCKING)
                if (written < 0) {
                    break
                }
            }
        } catch (_: IllegalStateException) {
            // AudioTrack may be torn down during pause/stop transitions.
        } finally {
            renderer.resetAllVoices()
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
                is Command.NoteOn -> renderer.noteOn(cmd.midi, cmd.velocity)
                is Command.NoteOff -> renderer.noteOff(cmd.midi)
                is Command.SetTone -> renderer.setTone(cmd.tone)
                is Command.SetSustain -> renderer.sustainEnabled = cmd.enabled
                Command.AllNotesOff -> renderer.fadeAllVoicesQuickly()
            }
        }
    }

    private companion object {
        const val DEFAULT_SAMPLE_RATE = 48_000
        const val DEFAULT_FRAMES_PER_BUFFER = 192
    }
}
