package com.novadrift.game.engine

enum class GamePhase {
    MENU,
    HANGAR,
    PLAYING,
    PAUSED,
    GAME_OVER
}

enum class GameMode(val label: String, val desc: String) {
    SECTOR("SEKTÖR", "Aşamalı dalgalar, mini-boss & boss"),
    ENDLESS("SONSUZ", "Sınırsız rekor avı • bossesuz"),
    BOSS_RUSH("BOSS HÜCUMU", "Doğrudan dev boss savaşları"),
    TIME_ATTACK("ZAMANA KARŞI", "${GameConstants.TIME_ATTACK_DURATION.toInt()} saniyede en yüksek skoru yap"),
    DAILY("GÜNLÜK", "Her gün yeni kilitli zorluk")
}

enum class ShipId(
    val displayName: String,
    val tag: String,
    val unlockCost: Int,
    val baseLives: Int,
    val baseSpeedMult: Float,
    val baseDamageMult: Float,
    val baseFireRateMult: Float,
    val primaryColorArgb: Long,
    val accentColorArgb: Long
) {
    NOVA_X(
        displayName = "NOVA-X",
        tag = "Dengeli Avcı",
        unlockCost = 0,
        baseLives = 3,
        baseSpeedMult = 1.0f,
        baseDamageMult = 1.0f,
        baseFireRateMult = 1.0f,
        primaryColorArgb = 0xFF00F0FFL,
        accentColorArgb = 0xFFFF2E93L
    ),
    VALKYRIE(
        displayName = "VALKYRIE",
        tag = "Yüksek Hız • Çift Plazma",
        unlockCost = 350,
        baseLives = 3,
        baseSpeedMult = 1.28f,
        baseDamageMult = 1.15f,
        baseFireRateMult = 1.22f,
        primaryColorArgb = 0xFFFACC15L,
        accentColorArgb = 0xFFFF4D6DL
    ),
    VIPER(
        displayName = "VIPER",
        tag = "Yılan Hızı • Mermi Yağmuru",
        unlockCost = 480,
        baseLives = 3,
        baseSpeedMult = 1.24f,
        baseDamageMult = 0.85f,
        baseFireRateMult = 1.34f,
        primaryColorArgb = 0xFF22C55EL,
        accentColorArgb = 0xFF14B8A6L
    ),
    AEGIS(
        displayName = "AEGIS",
        tag = "Ağır Zırh • Kalkanlı",
        unlockCost = 700,
        baseLives = 5,
        baseSpeedMult = 0.94f,
        baseDamageMult = 1.35f,
        baseFireRateMult = 0.95f,
        primaryColorArgb = 0xFF22C55EL,
        accentColorArgb = 0xFF00F0FFL
    ),
    PHANTOM(
        displayName = "PHANTOM",
        tag = "Cam Topu • Aşırı Hasar",
        unlockCost = 950,
        baseLives = 2,
        baseSpeedMult = 1.16f,
        baseDamageMult = 1.55f,
        baseFireRateMult = 1.3f,
        primaryColorArgb = 0xFFFFFFFFL,
        accentColorArgb = 0xFFA855F7L
    ),
    SERAPH(
        displayName = "SERAPH",
        tag = "Işık Hızı • Cam Topu",
        unlockCost = 1200,
        baseLives = 2,
        baseSpeedMult = 1.34f,
        baseDamageMult = 1.2f,
        baseFireRateMult = 1.42f,
        primaryColorArgb = 0xFFFDE68AL,
        accentColorArgb = 0xFFFF2E93L
    ),
    TITAN(
        displayName = "TITAN",
        tag = "Ağır Topçu • Sınırsıza Yakın",
        unlockCost = 1600,
        baseLives = 4,
        baseSpeedMult = 0.88f,
        baseDamageMult = 1.65f,
        baseFireRateMult = 0.92f,
        primaryColorArgb = 0xFFFF7A18L,
        accentColorArgb = 0xFFFACC15L
    )
}

/**
 * Permanent primary weapons. Unlocked once with credits in the Hangar (like ships) and then
 * stay equipped across every run until the player switches — distinct from the temporary
 * TRIPLE/RAPID power-ups picked up mid-run.
 */
enum class WeaponId(
    val displayName: String,
    val tag: String,
    val unlockCost: Int,
    val fireRateMult: Float,
    val damageMult: Float,
    val colorArgb: Long
) {
    PLASMA(
        displayName = "PLAZMA",
        tag = "Dengeli ikiz atış",
        unlockCost = 0,
        fireRateMult = 1.0f,
        damageMult = 1.0f,
        colorArgb = 0xFF00F0FFL
    ),
    SCATTER(
        displayName = "DAĞILIM TOPU",
        tag = "Geniş açılı 5'li saçma, gruplara karşı güçlü",
        unlockCost = 240,
        fireRateMult = 0.9f,
        damageMult = 0.6f,
        colorArgb = 0xFF22C55EL
    ),
    RAILGUN(
        displayName = "RAYLI TOP",
        tag = "Yavaş ama delici tek atış, düşmanları deler geçer",
        unlockCost = 520,
        fireRateMult = 0.42f,
        damageMult = 2.3f,
        colorArgb = 0xFFFACC15L
    )
}

enum class UpgradeType(
    val displayName: String,
    val shortDesc: String,
    val maxLevel: Int,
    val baseCost: Int,
    val costStep: Int,
    val colorArgb: Long
) {
    WEAPON("PLAZMA GÜCÜ", "Lazer hasarı & kalınlık", 5, 60, 75, 0xFF00F0FFL),
    FIRE_RATE("ATIŞ HIZI", "Daha seri otomatik atış", 5, 70, 80, 0xFFFACC15L),
    HULL("GÖVDE ZIRHI", "Başlangıç canını artır", 4, 90, 110, 0xFFFF2E93L),
    MISSILES("GÜDÜMLÜ FÜZE", "Hedef takip eden roketler", 4, 110, 120, 0xFFFF4D6DL),
    DRONES("ORBİTAL DRONE", "Yanda ateş eden destek drone", 2, 180, 260, 0xFFA855F7L),
    MAGNET("KREDİ MIKNATISI", "Kredileri uzaktan çeker", 4, 55, 65, 0xFF22C55EL),
    ENERGY_CORE("ENERJİ ÇEKİRDEĞİ", "EMP & Overdrive şarj hızını artırır", 5, 65, 70, 0xFF14B8A6L),
    CRITICAL("KRİTİK SİSTEM", "Şansla çift hasar vuran kritik atışlar", 5, 80, 85, 0xFFFF3864L),
    REGEN("REJENERASYON", "Zamanla kayıp canı geri kazandırır", 4, 140, 160, 0xFF4ADE80L),
    EMP_REACTOR("EMP REAKTÖRÜ", "EMP patlamasının hasarını büyütür", 4, 75, 85, 0xFF00F0FFL),
    CREDIT("KREDİ USTASI", "Kazanılan Nova kredilerini artırır", 5, 90, 100, 0xFFFACC15L);

    fun costForNextLevel(currentLevel: Int): Int {
        return baseCost + currentLevel * costStep
    }
}

data class PlayerLoadout(
    val ship: ShipId = ShipId.NOVA_X,
    val upgradeLevels: Map<UpgradeType, Int> = emptyMap(),
    val weapon: WeaponId = WeaponId.PLASMA
) {
    fun level(type: UpgradeType): Int = (upgradeLevels[type] ?: 0).coerceIn(0, type.maxLevel)
}

data class SectorTheme(
    val index: Int,
    val name: String,
    val bossName: String,
    val bgTopArgb: Long,
    val bgBottomArgb: Long,
    val nebulaAArgb: Long,
    val nebulaBArgb: Long,
    val gridColorArgb: Long
)

object GameCatalog {
    val sectors = listOf(
        SectorTheme(
            index = 1,
            name = "NEON KUŞAĞI",
            bossName = "KRİSTAL TİTAN",
            bgTopArgb = 0xFF0C0726L,
            bgBottomArgb = 0xFF050819L,
            nebulaAArgb = 0x33A855F7L,
            nebulaBArgb = 0x2600F0FFL,
            gridColorArgb = 0x1A00F0FFL
        ),
        SectorTheme(
            index = 2,
            name = "PLAZMA FIRTINASI",
            bossName = "GÜNEŞ YUTAN",
            bgTopArgb = 0xFF21091FL,
            bgBottomArgb = 0xFF090512L,
            nebulaAArgb = 0x38FF2E93L,
            nebulaBArgb = 0x28FACC15L,
            gridColorArgb = 0x1AFF2E93L
        ),
        SectorTheme(
            index = 3,
            name = "ZÜMRÜT VAKUM",
            bossName = "KUANTUM HİDRA",
            bgTopArgb = 0xFF041C1BL,
            bgBottomArgb = 0xFF040A12L,
            nebulaAArgb = 0x3222C55EL,
            nebulaBArgb = 0x2600F0FFL,
            gridColorArgb = 0x1A22C55EL
        ),
        SectorTheme(
            index = 4,
            name = "OLAY UFKU",
            bossName = "NOVA İMPARATORU",
            bgTopArgb = 0xFF1F0610L,
            bgBottomArgb = 0xFF05020BL,
            nebulaAArgb = 0x3CFF4D6DL,
            nebulaBArgb = 0x30A855F7L,
            gridColorArgb = 0x1DFF4D6DL
        )
    )

    fun sectorFor(wave: Int): SectorTheme {
        val idx = ((wave - 1) / 5) % sectors.size
        return sectors[idx]
    }
}

enum class EnemyType {
    SCOUT,
    INTERCEPTOR,
    TANK,
    ASTEROID,
    CHASER,
    SNIPER,
    SPLITTER,
    WEAVER,
    MINELAYER,
    MINE,
    BOMBER,
    SHIELDER,
    MINI_BOSS,
    BOSS
}

enum class PowerUpType {
    TRIPLE,
    RAPID,
    SHIELD,
    REPAIR,
    EMP_BOOST,
    OVERDRIVE,
    SCORE2X,
    MAGNET_PULSE
}

enum class GameEvent {
    LASER_SHOT,
    MISSILE_LAUNCH,
    ENEMY_HIT,
    ENEMY_EXPLODE,
    BOSS_EXPLODE,
    BOSS_PHASE,
    PLAYER_HIT,
    SHIELD_BREAK,
    POWER_UP,
    CREDIT_PICKUP,
    EMP_BLAST,
    OVERDRIVE_START,
    LASER_CHARGE,
    WAVE_START,
    BOSS_ALERT,
    GAME_OVER,
    ACHIEVEMENT_UNLOCKED
}

data class Star(
    var x: Float,
    var y: Float,
    var speed: Float,
    var size: Float,
    var alpha: Float,
    var colorArgb: Long
)

data class NebulaCloud(
    var x: Float,
    var y: Float,
    var radius: Float,
    var speed: Float,
    var isPrimary: Boolean,
    var alpha: Float
)

data class SpeedLine(
    var x: Float,
    var y: Float,
    var length: Float,
    var speed: Float,
    var alpha: Float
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
    var maxLives: Int = GameConstants.START_LIVES,
    var hasShield: Boolean = false,
    var invulnerableTimer: Float = 0f,
    var fireCooldown: Float = 0f,
    var missileCooldown: Float = 2.0f,
    var droneFireCooldown: Float = 0.5f,
    var tripleShotTimer: Float = 0f,
    var rapidFireTimer: Float = 0f,
    var scoreBoostTimer: Float = 0f,
    var muzzleFlashTimer: Float = 0f,
    var regenTimer: Float = 0f,
    var empCharge: Float = 50f,
    var overdriveCharge: Float = 35f,
    var overdriveTimer: Float = 0f,
    var thrusterPhase: Float = 0f
)

data class TrailPoint(val x: Float, val y: Float)

data class Bullet(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val radius: Float,
    val damage: Int,
    val fromPlayer: Boolean,
    val colorArgb: Long,
    var life: Float = 4f,
    /** Remaining pierce charges (railgun bolts punch through enemies). */
    var pierce: Int = 0,
    /** Last enemy this bullet damaged — prevents multi-frame re-hits on the same target. */
    var lastHitId: Long = -1L
)

data class HomingMissile(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var angle: Float,
    val damage: Int,
    var targetId: Long = -1L,
    var life: Float = 4.2f,
    val trail: ArrayList<TrailPoint> = ArrayList(12)
)

data class LaserBeam(
    var ownerId: Long,
    var x: Float,
    var yStart: Float,
    var width: Float,
    var warningTimer: Float,
    val warningDuration: Float,
    var activeTimer: Float,
    val colorArgb: Long
)

data class CreditOrb(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val value: Int,
    var age: Float = 0f,
    var magnetized: Boolean = false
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
    val creditValue: Int = 10,
    var age: Float = 0f,
    var fireTimer: Float = 1.5f,
    var laserTimer: Float = 3.8f,
    var rotation: Float = 0f,
    var rotationSpeed: Float = 0f,
    var hitFlashTimer: Float = 0f,
    var phaseOffset: Float = 0f,
    var patternTimer: Float = 0f,
    var bossPhase: Int = 1,
    var shielded: Boolean = false,
    var shieldTimer: Float = 0f
)

data class PowerUp(
    var x: Float,
    var y: Float,
    var vy: Float,
    val radius: Float = 30f,
    val type: PowerUpType,
    var age: Float = 0f
)

/** Rotating hull shard — pure visual debris flung from destroyed ships. */
data class Debris(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var rotation: Float,
    var rotationSpeed: Float,
    val size: Float,
    val colorArgb: Long,
    var life: Float,
    val maxLife: Float,
    val drag: Float = 0.955f
)

/** Far-background comet streaking across the star field (pure visual, no gameplay effect). */
data class Comet(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val maxLife: Float,
    val colorArgb: Long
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
    val mode: GameMode = GameMode.SECTOR,
    val sectorIndex: Int = 1,
    val sectorName: String = "NEON KUŞAĞI",
    val score: Int = 0,
    val highScore: Int = 0,
    val isNewRecord: Boolean = false,
    val creditsEarnedRun: Int = 0,
    val wave: Int = 1,
    val bestWave: Int = 1,
    val lives: Int = GameConstants.START_LIVES,
    val maxLives: Int = GameConstants.START_LIVES,
    val hasShield: Boolean = false,
    val combo: Int = 1,
    val maxCombo: Int = 1,
    val comboProgress: Float = 0f,
    val empCharge: Float = 50f,
    val overdriveCharge: Float = 35f,
    val overdriveActive: Boolean = false,
    val overdriveProgress: Float = 0f,
    val tripleShotProgress: Float = 0f,
    val rapidFireProgress: Float = 0f,
    val scoreBoostProgress: Float = 0f,
    val destroyedCount: Int = 0,
    val bossName: String? = null,
    val bossPhase: Int = 1,
    val bossHpProgress: Float? = null,
    val bannerText: String? = null,
    val bannerSubtext: String? = null,
    val bannerAlpha: Float = 0f,
    val waveProgress: Float = 0f,
    /** Remaining Time Attack seconds; null in other modes. */
    val timeRemaining: Float? = null
)

object GameConstants {
    const val WORLD_W = 1000f
    const val DEFAULT_WORLD_H = 1800f
    const val START_LIVES = 3
    const val MAX_LIVES = 7
    const val TRIPLE_DURATION = 9.0f
    const val RAPID_DURATION = 7.5f
    const val SCORE_BOOST_DURATION = 10.0f
    const val OVERDRIVE_DURATION = 5.5f
    const val COMBO_WINDOW = 3.5f
    const val MAX_COMBO = 12
    const val EMP_MAX = 100f
    const val OVERDRIVE_MAX = 100f
    const val TIME_ATTACK_DURATION = 150f

    const val COLOR_BG = 0xFF060714L
    const val COLOR_CYAN = 0xFF00F0FFL
    const val COLOR_MAGENTA = 0xFFFF2E93L
    const val COLOR_VIOLET = 0xFFA855F7L
    const val COLOR_AMBER = 0xFFFACC15L
    const val COLOR_EMERALD = 0xFF22C55EL
    const val COLOR_RED = 0xFFFF4D6DL
    const val COLOR_WHITE = 0xFFFFFFFFL
    const val COLOR_SLATE = 0xFF7DD3FCL
    const val COLOR_ORANGE = 0xFFFF7A18L
    const val COLOR_TEAL = 0xFF14B8A6L
}
