package com.novadrift.game.data

import android.content.Context
import com.novadrift.game.engine.GameMode
import com.novadrift.game.engine.PlayerLoadout
import com.novadrift.game.engine.ShipId
import com.novadrift.game.engine.UpgradeType

class GamePreferences(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var highScore: Int
        get() = prefs.getInt(KEY_HIGH_SCORE, 0)
        set(value) {
            if (value > highScore) prefs.edit().putInt(KEY_HIGH_SCORE, value).apply()
        }

    var bestWave: Int
        get() = prefs.getInt(KEY_BEST_WAVE, 1)
        set(value) {
            if (value > bestWave) prefs.edit().putInt(KEY_BEST_WAVE, value).apply()
        }

    var credits: Int
        get() = prefs.getInt(KEY_CREDITS, 80) // Friendly starter credits so Hangar is fun immediately
        set(value) {
            prefs.edit().putInt(KEY_CREDITS, value.coerceAtLeast(0)).apply()
        }

    fun addCredits(amount: Int) {
        if (amount > 0) credits += amount
    }

    var selectedShip: ShipId
        get() {
            val name = prefs.getString(KEY_SHIP, ShipId.NOVA_X.name) ?: ShipId.NOVA_X.name
            return runCatching { ShipId.valueOf(name) }.getOrDefault(ShipId.NOVA_X)
        }
        set(value) {
            prefs.edit().putString(KEY_SHIP, value.name).apply()
        }

    var selectedMode: GameMode
        get() {
            val name = prefs.getString(KEY_MODE, GameMode.SECTOR.name) ?: GameMode.SECTOR.name
            return runCatching { GameMode.valueOf(name) }.getOrDefault(GameMode.SECTOR)
        }
        set(value) {
            prefs.edit().putString(KEY_MODE, value.name).apply()
        }

    fun isShipUnlocked(ship: ShipId): Boolean {
        if (ship.unlockCost == 0) return true
        return prefs.getBoolean("ship_unlocked_${ship.name}", false)
    }

    fun unlockShip(ship: ShipId) {
        prefs.edit().putBoolean("ship_unlocked_${ship.name}", true).apply()
    }

    fun getUpgradeLevel(type: UpgradeType): Int {
        return prefs.getInt("upg_${type.name}", 0).coerceIn(0, type.maxLevel)
    }

    fun setUpgradeLevel(type: UpgradeType, level: Int) {
        prefs.edit().putInt("upg_${type.name}", level.coerceIn(0, type.maxLevel)).apply()
    }

    fun loadLoadout(): PlayerLoadout {
        val levels = UpgradeType.entries.associateWith { getUpgradeLevel(it) }
        val ship = if (isShipUnlocked(selectedShip)) selectedShip else ShipId.NOVA_X
        return PlayerLoadout(ship = ship, upgradeLevels = levels)
    }

    var musicEnabled: Boolean
        get() = prefs.getBoolean(KEY_MUSIC, true)
        set(value) {
            prefs.edit().putBoolean(KEY_MUSIC, value).apply()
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
        private const val PREFS_NAME = "nova_drift_prefs_v2"
        private const val KEY_HIGH_SCORE = "high_score"
        private const val KEY_BEST_WAVE = "best_wave"
        private const val KEY_CREDITS = "credits"
        private const val KEY_SHIP = "selected_ship"
        private const val KEY_MODE = "selected_mode"
        private const val KEY_MUSIC = "music_enabled"
        private const val KEY_SOUND = "sound_enabled"
        private const val KEY_VIBRATION = "vibration_enabled"
    }
}
