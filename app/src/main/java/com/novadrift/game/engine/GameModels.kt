package com.novadrift.game.engine

enum class GamePhase {
    MENU,
    PLAYING,
    PAUSED,
    GAME_OVER
}

enum class EnemyType {
    SCOUT,
    INTERCEPTOR,
    TANK,
    ASTEROID,
    BOSS
}

enum class PowerUpType {
    TRIPLE,
    RAPID,
    SHIELD,
    REPAIR,
    EMP_BOOST
}

enum class GameEvent {
    LASER_SHOT,
    ENEMY_HIT,
    ENEMY_EXPLODE,
    BOSS_EXPLODE,
    PLAYER_HIT,
    SHIELD_BREAK,
    POWER_UP,
    EMP_BLAST,
    WAVE_START,
    BOSS_ALERT,
    GAME_OVER
}

data class Star(
    var x: Float,
    var y: Float,
    var speed: Float,
    var size: Float,
    var alpha: Float,
    var colorArgb: Long
)

data class Player(
    var x: Float = GameConstants.WORLD_W / 2f,
    var y: Float = 1440f,
    var targetX: Float = GameConstants.WORLD_W / 2f,
    var targetY: Float = 1440f,
    var vx: Float = 0f,
    var tilt: Float = 0f,
    val radius: Float = 34f,
    var lives: Int = GameConstants.START_LIVES,
    val maxLives: Int = GameConstants.MAX_LIVES,
    var hasShield: Boolean = false,
    var invulnerableTimer: Float = 0f,
    var fireCooldown: Float = 0f,
    var tripleShotTimer: Float = 0f,
    var rapidFireTimer: Float = 0f,
    var empCharge: Float = 50f,
    var thrusterPhase: Float = 0f
)

data class Bullet(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val radius: Float,
    val damage: Int,
    val fromPlayer: Boolean,
    val colorArgb: Long,
    var life: Float = 4f
)

data class Enemy(
    val id: Long,
    val type: EnemyType,
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val baseX: Float,
    val radius: Float,
    var hp: Int,
    val maxHp: Int,
    val scoreValue: Int,
    var age: Float = 0f,
    var fireTimer: Float = 1.5f,
    var rotation: Float = 0f,
    var rotationSpeed: Float = 0f,
    var hitFlashTimer: Float = 0f,
    var phaseOffset: Float = 0f,
    var patternTimer: Float = 0f
)

data class PowerUp(
    var x: Float,
    var y: Float,
    var vy: Float,
    val radius: Float = 28f,
    val type: PowerUpType,
    var age: Float = 0f
)

data class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var size: Float,
    var colorArgb: Long,
    var life: Float,
    val maxLife: Float,
    var drag: Float = 0.94f
)

data class Shockwave(
    var x: Float,
    var y: Float,
    var radius: Float,
    val maxRadius: Float,
    var life: Float,
    val maxLife: Float,
    val colorArgb: Long,
    val strokeWidth: Float
)

data class FloatingText(
    var x: Float,
    var y: Float,
    var vy: Float,
    val text: String,
    val colorArgb: Long,
    var life: Float,
    val maxLife: Float,
    val scale: Float = 1f
)

data class HudSnapshot(
    val phase: GamePhase = GamePhase.MENU,
    val score: Int = 0,
    val highScore: Int = 0,
    val isNewRecord: Boolean = false,
    val wave: Int = 1,
    val bestWave: Int = 1,
    val lives: Int = GameConstants.START_LIVES,
    val maxLives: Int = GameConstants.MAX_LIVES,
    val hasShield: Boolean = false,
    val combo: Int = 1,
    val maxCombo: Int = 1,
    val comboProgress: Float = 0f,
    val empCharge: Float = 50f,
    val tripleShotProgress: Float = 0f,
    val rapidFireProgress: Float = 0f,
    val destroyedCount: Int = 0,
    val bossHpProgress: Float? = null,
    val bannerText: String? = null,
    val bannerAlpha: Float = 0f
)

object GameConstants {
    const val WORLD_W = 1000f
    const val DEFAULT_WORLD_H = 1800f
    const val START_LIVES = 3
    const val MAX_LIVES = 4
    const val TRIPLE_DURATION = 8.5f
    const val RAPID_DURATION = 7.0f
    const val COMBO_WINDOW = 3.2f
    const val MAX_COMBO = 10
    const val EMP_MAX = 100f

    const val COLOR_BG = 0xFF060714L
    const val COLOR_CYAN = 0xFF00F0FFL
    const val COLOR_MAGENTA = 0xFFFF2E93L
    const val COLOR_VIOLET = 0xFFA855F7L
    const val COLOR_AMBER = 0xFFFACC15L
    const val COLOR_EMERALD = 0xFF22C55EL
    const val COLOR_RED = 0xFFFF4D6DL
    const val COLOR_WHITE = 0xFFFFFFFFL
    const val COLOR_SLATE = 0xFF7DD3FCL
}
