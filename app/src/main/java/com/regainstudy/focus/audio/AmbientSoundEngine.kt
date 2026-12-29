package com.regainstudy.focus.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.regainstudy.focus.data.AmbientSoundType
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure-Kotlin DSP ambient focus sound synthesizer.
 * Generates warm rain, brown noise, 40Hz gamma focus hum, and fireplace crackle offline
 * with zero external audio assets required.
 */
class AmbientSoundEngine {

    @Volatile
    private var activeType: AmbientSoundType = AmbientSoundType.NONE

    @Volatile
    private var volume: Float = 0.55f

    @Volatile
    private var running = false

    private var workerThread: Thread? = null
    private var audioTrack: AudioTrack? = null

    fun setSound(type: AmbientSoundType, newVolume: Float) {
        volume = newVolume.coerceIn(0f, 1f)
        if (type == AmbientSoundType.NONE) {
            stop()
            return
        }
        val needsStart = !running || activeType != type
        activeType = type
        if (needsStart) {
            startInternal(type)
        }
    }

    fun setVolume(newVolume: Float) {
        volume = newVolume.coerceIn(0f, 1f)
    }

    @Synchronized
    fun stop() {
        running = false
        activeType = AmbientSoundType.NONE
        workerThread?.interrupt()
        workerThread = null
        runCatching {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.release()
        }
        audioTrack = null
    }

    @Synchronized
    private fun startInternal(type: AmbientSoundType) {
        stop()
        activeType = type
        if (type == AmbientSoundType.NONE) return

        val sampleRate = 22050
        val minBufBytes = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBufBytes * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        audioTrack = track
        running = true
        track.play()

        workerThread = thread(name = "RegainAmbientAudio", isDaemon = true) {
            val samples = ShortArray(1024)
            val rng = Random(System.nanoTime())

            // Pink noise state (Voss-McCartney approximation)
            var b0 = 0.0
            var b1 = 0.0
            var b2 = 0.0
            var b3 = 0.0
            var brown = 0.0
            var dropEnv = 0.0
            var dropFreq = 900.0
            var dropPhase = 0.0
            var crackleEnv = 0.0
            var phaseA = 0.0
            var phaseB = 0.0
            var swellPhase = 0.0
            var fadeIn = 0.0

            while (running && !Thread.currentThread().isInterrupted) {
                val currentType = activeType
                val vol = volume
                for (i in samples.indices) {
                    if (fadeIn < 1.0) fadeIn = (fadeIn + 0.00025).coerceAtMost(1.0)
                    val white = rng.nextDouble() * 2.0 - 1.0

                    // Filtered pink noise base
                    b0 = 0.99765 * b0 + white * 0.0990460
                    b1 = 0.96300 * b1 + white * 0.2965164
                    b2 = 0.57000 * b2 + white * 1.0526913
                    val pink = (b0 + b1 + b2 + b3 + white * 0.1848) * 0.14
                    b3 = white * 0.115926

                    // Brown noise base
                    brown = (brown + white * 0.045).coerceIn(-1.0, 1.0) * 0.996

                    val sampleDouble = when (currentType) {
                        AmbientSoundType.NONE -> 0.0
                        AmbientSoundType.RAIN -> {
                            if (dropEnv < 0.001 && rng.nextDouble() < 0.00035) {
                                dropEnv = 0.22 + rng.nextDouble() * 0.18
                                dropFreq = 750.0 + rng.nextDouble() * 950.0
                                dropPhase = 0.0
                            }
                            dropPhase += 2.0 * PI * dropFreq / sampleRate
                            val drop = sin(dropPhase) * dropEnv
                            dropEnv *= 0.994
                            (pink * 0.72 + brown * 0.35 + drop * 0.25)
                        }

                        AmbientSoundType.BROWN_NOISE -> {
                            brown * 0.85
                        }

                        AmbientSoundType.GAMMA_FOCUS -> {
                            phaseA += 2.0 * PI * 192.0 / sampleRate
                            phaseB += 2.0 * PI * 232.0 / sampleRate // 40 Hz beat difference
                            swellPhase += 2.0 * PI * 0.12 / sampleRate
                            if (phaseA > 2.0 * PI) phaseA -= 2.0 * PI
                            if (phaseB > 2.0 * PI) phaseB -= 2.0 * PI
                            if (swellPhase > 2.0 * PI) swellPhase -= 2.0 * PI
                            val mod = 0.65 + 0.35 * sin(swellPhase)
                            val tone = (sin(phaseA) + sin(phaseB)) * 0.18
                            (tone + brown * 0.42 * mod)
                        }

                        AmbientSoundType.FIREPLACE -> {
                            if (crackleEnv < 0.001 && rng.nextDouble() < 0.0011) {
                                crackleEnv = 0.45 + rng.nextDouble() * 0.55
                            }
                            val pop = white * crackleEnv
                            crackleEnv *= 0.972
                            (brown * 0.68 + pop * 0.45)
                        }
                    }

                    val scaled = (sampleDouble * vol * fadeIn * 24000.0)
                        .toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    samples[i] = scaled.toShort()
                }

                val written = runCatching {
                    track.write(samples, 0, samples.size)
                }.getOrDefault(-1)
                if (written < 0) break
            }
        }
    }
}
