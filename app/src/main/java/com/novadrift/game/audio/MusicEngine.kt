package com.novadrift.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Real-time procedural synthwave soundtrack generator (124 BPM).
 * Produces a pulsing analog bassline, sparkling minor arpeggio, kick drum,
 * and crisp hi-hat with dynamic intensity for Boss & Overdrive moments.
 */
class MusicEngine {
    private val sampleRate = 22050
    private val bpm = 124.0
    private val stepSamples = (sampleRate * (60.0 / bpm) / 4.0).toInt() // 16th note

    @Volatile var enabled: Boolean = true
    @Volatile var bossMode: Boolean = false
    @Volatile var overdriveMode: Boolean = false
    @Volatile var paused: Boolean = false

    private var thread: Thread? = null
    @Volatile private var running = false

    // D minor / F major synthwave progression (root frequencies in Hz)
    private val bassRoots = doubleArrayOf(73.42, 73.42, 58.27, 65.41) // D2, D2, Bb1, C2
    private val arpOffsets = intArrayOf(0, 7, 12, 7, 3, 7, 12, 15, 0, 7, 12, 10, 7, 3, 12, 15)

    fun start() {
        if (running) return
        running = true
        thread = Thread({
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(stepSamples * 2)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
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
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return@Thread

            val buf = ShortArray(stepSamples)
            val rng = Random(2026)
            var step = 0
            var bassPhase = 0.0
            var arpPhase = 0.0

            runCatching { track.play() }

            try {
                while (running) {
                    if (!enabled || paused) {
                        buf.fill(0)
                        track.write(buf, 0, buf.size)
                        Thread.sleep(60)
                        continue
                    }

                    val bar = (step / 16) % bassRoots.size
                    val beatStep = step % 16
                    val pitchMult = when {
                        overdriveMode -> 0.88
                        bossMode -> 1.12
                        else -> 1.0
                    }

                    val bassFreq = bassRoots[bar] * pitchMult
                    val semitone = arpOffsets[beatStep]
                    val arpFreq = bassRoots[bar] * 4.0 * pitchMult * Math.pow(2.0, semitone / 12.0)

                    val hasKick = (beatStep % 4 == 0) || (bossMode && beatStep == 14)
                    val hasSnare = (beatStep == 4 || beatStep == 12)
                    val hasHat = (beatStep % 2 == 1) || bossMode

                    for (i in 0 until stepSamples) {
                        val t = i.toDouble() / stepSamples
                        var mix = 0.0

                        // Rolling synthwave saw-like bass
                        bassPhase += 2.0 * PI * bassFreq / sampleRate
                        val bassEnv = exp(-t * 2.4) * (if (beatStep % 2 == 0) 1.0 else 0.72)
                        val bassWave = sin(bassPhase) * 0.7 + sin(bassPhase * 2.0) * 0.35 + sin(bassPhase * 3.0) * 0.16
                        mix += bassWave * bassEnv * 0.34

                        // Sparkling arpeggio lead
                        arpPhase += 2.0 * PI * arpFreq / sampleRate
                        val arpEnv = exp(-t * (if (overdriveMode) 3.2 else 4.8))
                        val arpWave = sin(arpPhase) * 0.72 + sin(arpPhase * 2.0) * 0.24
                        mix += arpWave * arpEnv * (if (bossMode) 0.19 else 0.13)

                        // Kick drum
                        if (hasKick) {
                            val kEnv = exp(-t * 8.5)
                            val kFreq = 135.0 * exp(-t * 14.0) + 42.0
                            mix += sin(2.0 * PI * kFreq * (i.toDouble() / sampleRate)) * kEnv * 0.48
                        }

                        // Snare punch
                        if (hasSnare) {
                            val sEnv = exp(-t * 11.0)
                            val noise = (rng.nextDouble() * 2.0 - 1.0)
                            mix += noise * sEnv * 0.22
                        }

                        // Crisp hi-hat
                        if (hasHat) {
                            val hEnv = exp(-t * 22.0)
                            val hat = (rng.nextDouble() * 2.0 - 1.0)
                            mix += hat * hEnv * (if (bossMode) 0.11 else 0.07)
                        }

                        // Gentle master volume so SFX always cuts through cleanly
                        val sample = (mix * 11500.0).toInt().coerceIn(-32767, 32767)
                        buf[i] = sample.toShort()
                    }

                    track.write(buf, 0, buf.size)
                    step++
                }
            } catch (_: Throwable) {
                // Swallow audio stop exceptions cleanly
            } finally {
                runCatching {
                    track.stop()
                    track.release()
                }
            }
        }, "NovaDriftMusic").apply {
            isDaemon = true
            start()
        }
    }

    fun stop() {
        running = false
        thread?.interrupt()
        thread = null
    }
}
