package com.novadrift.game.data

import android.content.Context

class GamePreferences(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var highScore: Int
        get() = prefs.getInt(KEY_HIGH_SCORE, 0)
        set(value) {
            if (value > highScore) {
                prefs.edit().putInt(KEY_HIGH_SCORE, value).apply()
            }
        }

    var bestWave: Int
        get() = prefs.getInt(KEY_BEST_WAVE, 1)
        set(value) {
            if (value > bestWave) {
                prefs.edit().putInt(KEY_BEST_WAVE, value).apply()
            }
        }

    var soundEnabled: Boolean
        get() = prefs.getBoolean(KEY_SOUND, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SOUND, value).apply()
        }

    var vibrationEnabled: Boolean
        get() = prefs.getBoolean(KEY_VIBRATION, true)
        set(value) {
            prefs.edit().putBoolean(KEY_VIBRATION, value).apply()
        }

    companion object {
        private const val PREFS_NAME = "nova_drift_prefs"
        private const val KEY_HIGH_SCORE = "high_score"
        private const val KEY_BEST_WAVE = "best_wave"
        private const val KEY_SOUND = "sound_enabled"
        private const val KEY_VIBRATION = "vibration_enabled"
    }
}
