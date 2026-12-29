package com.novadrift.game.data

import android.content.Context
import com.novadrift.game.engine.AchievementId
import com.novadrift.game.engine.GameMode
import com.novadrift.game.engine.PlayerLoadout
import com.novadrift.game.engine.ShipId
import com.novadrift.game.engine.UpgradeType
import com.novadrift.game.engine.WeaponId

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

    // --- Permanent primary weapons (persist across runs, unlike in-run power-ups) ---

    var selectedWeapon: WeaponId
        get() {
            val name = prefs.getString(KEY_WEAPON, WeaponId.PLASMA.name) ?: WeaponId.PLASMA.name
            return runCatching { WeaponId.valueOf(name) }.getOrDefault(WeaponId.PLASMA)
        }
        set(value) {
            prefs.edit().putString(KEY_WEAPON, value.name).apply()
        }

    fun isWeaponUnlocked(weapon: WeaponId): Boolean {
        if (weapon.unlockCost == 0) return true
        return prefs.getBoolean("weapon_unlocked_${weapon.name}", false)
    }

    fun unlockWeapon(weapon: WeaponId) {
        prefs.edit().putBoolean("weapon_unlocked_${weapon.name}", true).apply()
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
        val weapon = if (isWeaponUnlocked(selectedWeapon)) selectedWeapon else WeaponId.PLASMA
        return PlayerLoadout(ship = ship, upgradeLevels = levels, weapon = weapon)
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

    // --- Career stats (banked at game over) ---

    var careerKills: Int
        get() = prefs.getInt(KEY_CAREER_KILLS, 0)
        set(value) { prefs.edit().putInt(KEY_CAREER_KILLS, value.coerceAtLeast(0)).apply() }

    var careerBossKills: Int
        get() = prefs.getInt(KEY_CAREER_BOSS_KILLS, 0)
        set(value) { prefs.edit().putInt(KEY_CAREER_BOSS_KILLS, value.coerceAtLeast(0)).apply() }

    var careerRuns: Int
        get() = prefs.getInt(KEY_CAREER_RUNS, 0)
        set(value) { prefs.edit().putInt(KEY_CAREER_RUNS, value.coerceAtLeast(0)).apply() }

    var careerPlaySeconds: Long
        get() = prefs.getLong(KEY_CAREER_PLAY_SECONDS, 0L)
        set(value) { prefs.edit().putLong(KEY_CAREER_PLAY_SECONDS, value.coerceAtLeast(0L)).apply() }

    var careerCreditsEarned: Int
        get() = prefs.getInt(KEY_CAREER_CREDITS_EARNED, 0)
        set(value) { prefs.edit().putInt(KEY_CAREER_CREDITS_EARNED, value.coerceAtLeast(0)).apply() }

    var bestCombo: Int
        get() = prefs.getInt(KEY_BEST_COMBO, 1)
        set(value) { if (value > bestCombo) prefs.edit().putInt(KEY_BEST_COMBO, value).apply() }

    // --- Achievements ---

    fun unlockedAchievements(): Set<AchievementId> {
        val names = prefs.getStringSet(KEY_ACHIEVEMENTS, emptySet()) ?: emptySet()
        return names.mapNotNull { name -> AchievementId.entries.firstOrNull { it.name == name } }.toSet()
    }

    fun unlockAchievement(id: AchievementId) {
        val names = (prefs.getStringSet(KEY_ACHIEVEMENTS, emptySet()) ?: emptySet()) + id.name
        prefs.edit().putStringSet(KEY_ACHIEVEMENTS, names).apply()
    }

    // --- Daily challenge best (per calendar day) ---

    fun dailyBest(epochDay: Long): Int {
        return if (prefs.getLong(KEY_DAILY_DAY, -1L) == epochDay) {
            prefs.getInt(KEY_DAILY_BEST, 0)
        } else {
            0
        }
    }

    fun setDailyBest(epochDay: Long, score: Int) {
        if (score > dailyBest(epochDay)) {
            prefs.edit()
                .putLong(KEY_DAILY_DAY, epochDay)
                .putInt(KEY_DAILY_BEST, score)
                .apply()
        }
    }

    companion object {
        private const val PREFS_NAME = "nova_drift_prefs_v2"
        private const val KEY_HIGH_SCORE = "high_score"
        private const val KEY_BEST_WAVE = "best_wave"
        private const val KEY_CREDITS = "credits"
        private const val KEY_SHIP = "selected_ship"
        private const val KEY_MODE = "selected_mode"
        private const val KEY_WEAPON = "selected_weapon"
        private const val KEY_MUSIC = "music_enabled"
        private const val KEY_SOUND = "sound_enabled"
        private const val KEY_VIBRATION = "vibration_enabled"
        private const val KEY_CAREER_KILLS = "career_kills"
        private const val KEY_CAREER_BOSS_KILLS = "career_boss_kills"
        private const val KEY_CAREER_RUNS = "career_runs"
        private const val KEY_CAREER_PLAY_SECONDS = "career_play_seconds"
        private const val KEY_CAREER_CREDITS_EARNED = "career_credits_earned"
        private const val KEY_BEST_COMBO = "best_combo"
        private const val KEY_ACHIEVEMENTS = "achievements"
        private const val KEY_DAILY_DAY = "daily_day"
        private const val KEY_DAILY_BEST = "daily_best"
    }
}
