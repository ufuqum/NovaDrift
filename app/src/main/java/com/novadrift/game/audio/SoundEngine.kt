package com.novadrift.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.novadrift.game.engine.GameEvent
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Generates crisp procedural neon-synth sound effects as tiny WAV files
 * in cacheDir and plays them via low-latency [SoundPool].
 */
class SoundEngine(context: Context) {
    private val sampleRate = 22050
    private val soundPool: SoundPool
    private val soundIds = HashMap<GameEvent, Int>()
    private var lastLaserMs = 0L

    var enabled: Boolean = true

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        soundPool = SoundPool.Builder()
            .setMaxStreams(8)
            .setAudioAttributes(attrs)
            .build()

        val sfxDir = File(context.cacheDir, "novadrift_sfx").apply { mkdirs() }
        runCatching {
            loadSound(sfxDir, GameEvent.LASER_SHOT, synthLaser())
            loadSound(sfxDir, GameEvent.ENEMY_HIT, synthHit())
            loadSound(sfxDir, GameEvent.ENEMY_EXPLODE, synthExplosion(0.24f, 0.85f))
            loadSound(sfxDir, GameEvent.BOSS_EXPLODE, synthExplosion(0.65f, 1.0f))
            loadSound(sfxDir, GameEvent.PLAYER_HIT, synthDamage())
            loadSound(sfxDir, GameEvent.SHIELD_BREAK, synthShieldBreak())
            loadSound(sfxDir, GameEvent.POWER_UP, synthPowerUp())
            loadSound(sfxDir, GameEvent.EMP_BLAST, synthEmp())
            loadSound(sfxDir, GameEvent.WAVE_START, synthWaveStart())
            loadSound(sfxDir, GameEvent.BOSS_ALERT, synthBossAlert())
            loadSound(sfxDir, GameEvent.GAME_OVER, synthGameOver())
        }
    }

    fun play(event: GameEvent) {
        if (!enabled) return
        if (event == GameEvent.LASER_SHOT) {
            val now = System.currentTimeMillis()
            if (now - lastLaserMs < 75L) return
            lastLaserMs = now
        }
        val id = soundIds[event] ?: return
        val vol = when (event) {
            GameEvent.LASER_SHOT -> 0.22f
            GameEvent.ENEMY_HIT -> 0.28f
            GameEvent.ENEMY_EXPLODE -> 0.55f
            GameEvent.BOSS_EXPLODE -> 0.85f
            GameEvent.EMP_BLAST -> 0.80f
            else -> 0.55f
        }
        soundPool.play(id, vol, vol, 1, 0, 1.0f)
    }

    fun release() {
        soundPool.release()
    }

    private fun loadSound(dir: File, event: GameEvent, pcm: ShortArray) {
        val file = File(dir, "${event.name.lowercase()}.wav")
        writeWav(file, pcm)
        soundIds[event] = soundPool.load(file.absolutePath, 1)
    }

    private fun writeWav(file: File, pcm: ShortArray) {
        val dataSize = pcm.size * 2
        val buffer = ByteBuffer.allocate(44 + dataSize).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put("RIFF".toByteArray(Charsets.US_ASCII))
        buffer.putInt(36 + dataSize)
        buffer.put("WAVE".toByteArray(Charsets.US_ASCII))
        buffer.put("fmt ".toByteArray(Charsets.US_ASCII))
        buffer.putInt(16) // PCM chunk size
        buffer.putShort(1) // PCM format
        buffer.putShort(1) // mono
        buffer.putInt(sampleRate)
        buffer.putInt(sampleRate * 2)
        buffer.putShort(2) // block align
        buffer.putShort(16) // bits per sample
        buffer.put("data".toByteArray(Charsets.US_ASCII))
        buffer.putInt(dataSize)
        for (sample in pcm) {
            buffer.putShort(sample)
        }
        FileOutputStream(file).use { it.write(buffer.array()) }
    }

    private fun synthLaser(): ShortArray {
        val duration = 0.085f
        val count = (sampleRate * duration).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = 1080.0 - 760.0 * t
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-t * 4.2) * (1.0 - t)
            val s = sin(phase) * 0.7 + sin(phase * 2.0) * 0.18
            out[i] = (s * env * 20000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthHit(): ShortArray {
        val duration = 0.055f
        val count = (sampleRate * duration).toInt()
        val out = ShortArray(count)
        val rng = Random(7)
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val env = exp(-t * 8.0)
            val tone = sin(2.0 * PI * (340.0 - 160.0 * t) * i / sampleRate)
            val noise = (rng.nextFloat() * 2f - 1f) * 0.35
            out[i] = ((tone * 0.65 + noise) * env * 19000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthExplosion(duration: Float, amp: Float): ShortArray {
        val count = (sampleRate * duration).toInt()
        val out = ShortArray(count)
        val rng = Random(42)
        var phase = 0.0
        var lp = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = 160.0 * exp(-t * 3.2) + 32.0
            phase += 2.0 * PI * freq / sampleRate
            val rawNoise = rng.nextFloat() * 2f - 1f
            lp = lp * 0.78 + rawNoise * 0.22
            val env = exp(-t * (if (duration > 0.4f) 2.9 else 5.2))
            val s = sin(phase) * 0.55 + lp * 0.85
            out[i] = (s * env * amp * 26000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthDamage(): ShortArray {
        val duration = 0.28f
        val count = (sampleRate * duration).toInt()
        val out = ShortArray(count)
        val rng = Random(99)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = 220.0 - 150.0 * t
            phase += 2.0 * PI * freq / sampleRate
            val square = if (sin(phase) > 0) 0.7 else -0.7
            val noise = (rng.nextFloat() * 2f - 1f) * 0.35
            val env = exp(-t * 4.5)
            out[i] = ((square + noise) * env * 22000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthShieldBreak(): ShortArray {
        val duration = 0.26f
        val count = (sampleRate * duration).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = 920.0 * exp(-t * 2.8) + 180.0
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-t * 4.2)
            val s = sin(phase) * 0.65 + sin(phase * 1.5) * 0.35
            out[i] = (s * env * 21000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthPowerUp(): ShortArray {
        val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.50)
        val duration = 0.28f
        val count = (sampleRate * duration).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val idx = (t * notes.size).toInt().coerceIn(0, notes.lastIndex)
            phase += 2.0 * PI * notes[idx] / sampleRate
            val env = (1.0 - t) * 0.9
            out[i] = (sin(phase) * env * 22000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthEmp(): ShortArray {
        val duration = 0.55f
        val count = (sampleRate * duration).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        var shimmer = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = 420.0 * exp(-t * 3.8) + 42.0
            phase += 2.0 * PI * freq / sampleRate
            shimmer += 2.0 * PI * (1200.0 + 400.0 * sin(t * 28.0)) / sampleRate
            val env = exp(-t * 2.5)
            val s = sin(phase) * 0.72 + sin(shimmer) * 0.28 * (1.0 - t)
            out[i] = (s * env * 28000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthWaveStart(): ShortArray {
        val notes = doubleArrayOf(440.0, 554.37, 659.25)
        val duration = 0.30f
        val count = (sampleRate * duration).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val idx = (t * notes.size).toInt().coerceIn(0, notes.lastIndex)
            phase += 2.0 * PI * notes[idx] / sampleRate
            val env = (1.0 - t * 0.85)
            out[i] = (sin(phase) * env * 18000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthBossAlert(): ShortArray {
        val duration = 0.52f
        val count = (sampleRate * duration).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val pulse = if (((t * 4.0).toInt() % 2) == 0) 240.0 else 180.0
            phase += 2.0 * PI * pulse / sampleRate
            val env = (1.0 - t * 0.5) * (0.5 + 0.5 * sin(t * 2.0 * PI * 4.0).coerceAtLeast(0.0))
            out[i] = (sin(phase) * env * 23000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthGameOver(): ShortArray {
        val notes = doubleArrayOf(392.0, 349.23, 293.66, 220.0)
        val duration = 0.58f
        val count = (sampleRate * duration).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val idx = (t * notes.size).toInt().coerceIn(0, notes.lastIndex)
            phase += 2.0 * PI * notes[idx] / sampleRate
            val env = exp(-t * 1.8)
            out[i] = ((sin(phase) * 0.8 + sin(phase * 0.5) * 0.2) * env * 22000.0)
                .toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }
}
