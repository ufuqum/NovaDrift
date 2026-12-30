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
    private var lastCoinMs = 0L

    var enabled: Boolean = true

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        soundPool = SoundPool.Builder()
            .setMaxStreams(10)
            .setAudioAttributes(attrs)
            .build()

        val sfxDir = File(context.cacheDir, "novadrift_sfx_v2").apply { mkdirs() }
        runCatching {
            loadSound(sfxDir, GameEvent.LASER_SHOT, synthLaser())
            loadSound(sfxDir, GameEvent.MISSILE_LAUNCH, synthMissile())
            loadSound(sfxDir, GameEvent.ENEMY_HIT, synthHit())
            loadSound(sfxDir, GameEvent.ENEMY_EXPLODE, synthExplosion(0.28f, 0.95f))
            loadSound(sfxDir, GameEvent.BOSS_EXPLODE, synthExplosion(0.75f, 1.0f))
            loadSound(sfxDir, GameEvent.BOSS_PHASE, synthBossPhase())
            loadSound(sfxDir, GameEvent.PLAYER_HIT, synthDamage())
            loadSound(sfxDir, GameEvent.SHIELD_BREAK, synthShieldBreak())
            loadSound(sfxDir, GameEvent.POWER_UP, synthPowerUp())
            loadSound(sfxDir, GameEvent.CREDIT_PICKUP, synthCoin())
            loadSound(sfxDir, GameEvent.EMP_BLAST, synthEmp())
            loadSound(sfxDir, GameEvent.OVERDRIVE_START, synthOverdrive())
            loadSound(sfxDir, GameEvent.LASER_CHARGE, synthLaserCharge())
            loadSound(sfxDir, GameEvent.WAVE_START, synthWaveStart())
            loadSound(sfxDir, GameEvent.BOSS_ALERT, synthBossAlert())
            loadSound(sfxDir, GameEvent.GAME_OVER, synthGameOver())
            loadSound(sfxDir, GameEvent.ACHIEVEMENT_UNLOCKED, synthAchievement())
        }
    }

    fun play(event: GameEvent) {
        if (!enabled) return
        val now = System.currentTimeMillis()
        if (event == GameEvent.LASER_SHOT) {
            if (now - lastLaserMs < 72L) return
            lastLaserMs = now
        } else if (event == GameEvent.CREDIT_PICKUP) {
            if (now - lastCoinMs < 48L) return
            lastCoinMs = now
        }
        val id = soundIds[event] ?: return
        val vol = when (event) {
            GameEvent.LASER_SHOT -> 0.22f
            GameEvent.CREDIT_PICKUP -> 0.30f
            GameEvent.ENEMY_HIT -> 0.28f
            GameEvent.MISSILE_LAUNCH -> 0.44f
            GameEvent.ENEMY_EXPLODE -> 0.62f
            GameEvent.BOSS_EXPLODE -> 0.92f
            GameEvent.EMP_BLAST -> 0.85f
            GameEvent.OVERDRIVE_START -> 0.80f
            GameEvent.ACHIEVEMENT_UNLOCKED -> 0.85f
            else -> 0.58f
        }
        val pitch = if (event == GameEvent.CREDIT_PICKUP) 0.95f + Random.nextFloat() * 0.2f else 1.0f
        soundPool.play(id, vol, vol, 1, 0, pitch)
    }

    fun release() {
        soundPool.release()
    }

    private fun loadSound(dir: File, event: GameEvent, pcm: ShortArray) {
        val file = File(dir, "${event.name.lowercase()}.wav")
        writeWav(file, pcm)
        soundIds[event] = soundPool.load(file.absolutePath(), 1)
    }

    private fun writeWav(file: File, pcm: ShortArray) {
        val dataSize = pcm.size * 2
        val buffer = ByteBuffer.allocate(44 + dataSize).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put("RIFF".toByteArray(Charsets.US_ASCII))
        buffer.putInt(36 + dataSize)
        buffer.put("WAVE".toByteArray(Charsets.US_ASCII))
        buffer.put("fmt ".toByteArray(Charsets.US_ASCII))
        buffer.putInt(16)
        buffer.putShort(1)
        buffer.putShort(1)
        buffer.putInt(sampleRate)
        buffer.putInt(sampleRate * 2)
        buffer.putShort(2)
        buffer.putShort(16)
        buffer.put("data".toByteArray(Charsets.US_ASCII))
        buffer.putInt(dataSize)
        for (sample in pcm) buffer.putShort(sample)
        FileOutputStream(file).use { it.write(buffer.array()) }
    }

    private fun synthLaser(): ShortArray {
        val count = (sampleRate * 0.085f).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = 1140.0 - 820.0 * t
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-t * 4.0) * (1.0 - t)
            out[i] = ((sin(phase) * 0.72 + sin(phase * 2.0) * 0.22) * env * 21000.0)
                .toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthMissile(): ShortArray {
        val count = (sampleRate * 0.22f).toInt()
        val out = ShortArray(count)
        val rng = Random(12)
        var lp = 0.0
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            lp = lp * 0.8 + (rng.nextFloat() * 2f - 1f) * 0.2
            val freq = 260.0 + 380.0 * t
            phase += 2.0 * PI * freq / sampleRate
            val env = sin(t * PI) * 0.9
            out[i] = ((lp * 0.75 + sin(phase) * 0.35) * env * 22000.0)
                .toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthCoin(): ShortArray {
        val count = (sampleRate * 0.11f).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = if (t < 0.45f) 1180.0 else 1568.0
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-t * 6.0)
            out[i] = (sin(phase) * env * 18000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthHit(): ShortArray {
        val count = (sampleRate * 0.055f).toInt()
        val out = ShortArray(count)
        val rng = Random(7)
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val env = exp(-t * 8.0)
            val tone = sin(2.0 * PI * (360.0 - 180.0 * t) * i / sampleRate)
            val noise = (rng.nextFloat() * 2f - 1f) * 0.38
            out[i] = ((tone * 0.65 + noise) * env * 20000.0).toInt().coerceIn(-32767, 32767).toShort()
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
            val freq = 185.0 * exp(-t * 3.0) + 28.0
            phase += 2.0 * PI * freq / sampleRate
            lp = lp * 0.74 + (rng.nextFloat() * 2f - 1f) * 0.26
            val env = exp(-t * (if (duration > 0.4f) 2.5 else 4.6))
            out[i] = ((sin(phase) * 0.6 + lp * 0.9) * env * amp * 29000.0)
                .toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthDamage(): ShortArray {
        val count = (sampleRate * 0.30f).toInt()
        val out = ShortArray(count)
        val rng = Random(99)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = 230.0 - 160.0 * t
            phase += 2.0 * PI * freq / sampleRate
            val square = if (sin(phase) > 0) 0.75 else -0.75
            val noise = (rng.nextFloat() * 2f - 1f) * 0.35
            val env = exp(-t * 4.2)
            out[i] = ((square + noise) * env * 24000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthShieldBreak(): ShortArray {
        val count = (sampleRate * 0.28f).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = 960.0 * exp(-t * 2.8) + 180.0
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-t * 4.0)
            out[i] = ((sin(phase) * 0.65 + sin(phase * 1.5) * 0.35) * env * 22000.0)
                .toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthPowerUp(): ShortArray {
        val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.50)
        val count = (sampleRate * 0.28f).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val idx = (t * notes.size).toInt().coerceIn(0, notes.lastIndex)
            phase += 2.0 * PI * notes[idx] / sampleRate
            out[i] = (sin(phase) * (1.0 - t) * 23000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthEmp(): ShortArray {
        val count = (sampleRate * 0.58f).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        var shimmer = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = 460.0 * exp(-t * 3.8) + 40.0
            phase += 2.0 * PI * freq / sampleRate
            shimmer += 2.0 * PI * (1280.0 + 420.0 * sin(t * 28.0)) / sampleRate
            val env = exp(-t * 2.4)
            out[i] = ((sin(phase) * 0.72 + sin(shimmer) * 0.28 * (1.0 - t)) * env * 30000.0)
                .toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthOverdrive(): ShortArray {
        val count = (sampleRate * 0.50f).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = 220.0 + 660.0 * t * t
            phase += 2.0 * PI * freq / sampleRate
            val env = sin(t * PI) * 0.9
            out[i] = ((sin(phase) * 0.6 + sin(phase * 1.5) * 0.4) * env * 25000.0)
                .toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthLaserCharge(): ShortArray {
        val count = (sampleRate * 0.42f).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = 320.0 + 920.0 * t
            phase += 2.0 * PI * freq / sampleRate
            val env = t * 0.9
            out[i] = (sin(phase) * env * 19000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthBossPhase(): ShortArray {
        val count = (sampleRate * 0.45f).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = 190.0 + 340.0 * (1.0 - t)
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-t * 2.2)
            out[i] = ((sin(phase) * 0.7 + sin(phase * 2.0) * 0.3) * env * 26000.0)
                .toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthWaveStart(): ShortArray {
        val notes = doubleArrayOf(440.0, 554.37, 659.25)
        val count = (sampleRate * 0.30f).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val idx = (t * notes.size).toInt().coerceIn(0, notes.lastIndex)
            phase += 2.0 * PI * notes[idx] / sampleRate
            out[i] = (sin(phase) * (1.0 - t * 0.85) * 19000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthBossAlert(): ShortArray {
        val count = (sampleRate * 0.56f).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val pulse = if (((t * 4.0).toInt() % 2) == 0) 240.0 else 175.0
            phase += 2.0 * PI * pulse / sampleRate
            val env = (1.0 - t * 0.45) * (0.5 + 0.5 * sin(t * 2.0 * PI * 4.0).coerceAtLeast(0.0))
            out[i] = (sin(phase) * env * 25000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthGameOver(): ShortArray {
        val notes = doubleArrayOf(392.0, 349.23, 293.66, 220.0)
        val count = (sampleRate * 0.58f).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val idx = (t * notes.size).toInt().coerceIn(0, notes.lastIndex)
            phase += 2.0 * PI * notes[idx] / sampleRate
            out[i] = ((sin(phase) * 0.8 + sin(phase * 0.5) * 0.2) * exp(-t * 1.8) * 22000.0)
                .toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    /** Bright ascending fanfare with shimmer for achievement unlocks. */
    private fun synthAchievement(): ShortArray {
        val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.50, 1318.51)
        val count = (sampleRate * 0.64f).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        var shimmer = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val idx = (t * notes.size).toInt().coerceIn(0, notes.lastIndex)
            phase += 2.0 * PI * notes[idx] / sampleRate
            shimmer += 2.0 * PI * (notes[idx] * 2.0) / sampleRate
            val env = if (t < 0.12f) (t / 0.12f).toDouble() else (1.0 - t) * 0.9 + 0.1
            out[i] = ((sin(phase) * 0.68 + sin(shimmer) * 0.24) * env * 26000.0)
                .toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }
}
