package com.novadrift.game.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Nova Drift v2.0 simulation engine.
 * Supports persistent ships & Hangar upgrades, 3 game modes, sector progression,
 * mini-bosses, multi-phase bosses with telegraphed laser beams, homing missiles,
 * orbital drones, credit magnet orbs, and Overdrive slow-motion time dilation.
 */
class GameEngine(
    private val random: Random = Random.Default,
    initialHighScore: Int = 0,
    initialBestWave: Int = 1
) {
    /**
     * Split RNG streams so daily seeding stays deterministic across devices:
     * [playRng] drives gameplay-affecting rolls (spawns, drops, jitters) and is
     * reseeded for DAILY runs; [atmosRng] drives pure visuals and is never reseeded,
     * so star-field wraparound can never desynchronize the gameplay stream.
     */
    private var playRng: Random = random
    private var atmosRng: Random = random
    var worldH: Float = GameConstants.DEFAULT_WORLD_H
        private set

    var phase: GamePhase = GamePhase.MENU
        private set

    var mode: GameMode = GameMode.SECTOR
    var loadout: PlayerLoadout = PlayerLoadout()
        private set

    /** Active daily challenge modifiers (null for non-daily runs). */
    var dailyModifiers: DailyModifiers? = null
        private set

    /** Elapsed seconds in the current run (for SURVIVOR style tracking). */
    var runTime: Float = 0f
        private set

    /** Bosses destroyed during the current run. */
    var bossKillsThisRun: Int = 0
        private set

    /** Remaining Time Attack seconds; 0 outside TIME_ATTACK runs. */
    var modeTimeRemaining: Float = 0f
        private set

    val player = Player()
    val stars = ArrayList<Star>(90)
    val nebulas = ArrayList<NebulaCloud>(8)
    val speedLines = ArrayList<SpeedLine>(22)
    val comets = ArrayList<Comet>(6)
    val debris = ArrayList<Debris>(96)
    val bullets = ArrayList<Bullet>(180)
    val missiles = ArrayList<HomingMissile>(24)
    val laserBeams = ArrayList<LaserBeam>(12)
    val creditOrbs = ArrayList<CreditOrb>(64)
    val enemies = ArrayList<Enemy>(56)
    val powerUps = ArrayList<PowerUp>(16)
    val particles = ArrayList<Particle>(320)
    val shockwaves = ArrayList<Shockwave>(20)
    val floatingTexts = ArrayList<FloatingText>(28)

    var score: Int = 0
        private set
    var highScore: Int = initialHighScore
        private set
    var isNewRecord: Boolean = false
        private set
    var creditsEarnedRun: Int = 0
        private set
    var wave: Int = 1
        private set
    var bestWave: Int = max(1, initialBestWave)
        private set
    var combo: Int = 1
        private set
    var maxCombo: Int = 1
        private set
    var comboTimer: Float = 0f
        private set
    var destroyedCount: Int = 0
        private set

    var gridOffset: Float = 0f
        private set
    var shakeIntensity: Float = 0f
        private set
    var shakeX: Float = 0f
        private set
    var shakeY: Float = 0f
        private set
    var worldTime: Float = 0f
        private set
    var hitVignetteAlpha: Float = 0f
        private set

    var bannerText: String? = null
        private set
    var bannerSubtext: String? = null
        private set
    var bannerTimer: Float = 0f
        private set
    private var bannerDuration: Float = 1.8f

    private var hitstopTimer: Float = 0f
    private var spawnTimer: Float = 0.6f
    private var waveKillsTarget: Int = 10
    private var waveKills: Int = 0
    private var bossActive: Boolean = false
    private var miniBossSpawnedThisWave: Boolean = false
    private var nextEnemyId: Long = 1L
    private var ambientFlash: Float = 0f
    var flashAlpha: Float
        get() = ambientFlash
        private set(value) { ambientFlash = value }

    private val pendingEvents = ArrayList<GameEvent>(24)

    init {
        populateAtmosphere()
        resetPlayerPosition()
    }

    fun currentSector(): SectorTheme = GameCatalog.sectorFor(wave)

    fun droneCount(): Int = loadout.level(UpgradeType.DRONES)

    fun dronePositions(): List<Pair<Float, Float>> {
        val count = droneCount()
        if (count <= 0) return emptyList()
        val list = ArrayList<Pair<Float, Float>>(count)
        for (i in 0 until count) {
            val side = if (i == 0) -1f else 1f
            val angle = worldTime * 2.2f + i * PI.toFloat()
            val dx = side * 86f + cos(angle) * 14f
            val dy = 14f + sin(angle * 1.4f) * 18f
            list.add((player.x + dx) to (player.y + dy))
        }
        return list
    }

    fun setWorldHeight(height: Float) {
        val clamped = height.coerceIn(1350f, 2400f)
        if (abs(clamped - worldH) > 1f) {
            worldH = clamped
            if (phase == GamePhase.MENU || phase == GamePhase.HANGAR) {
                resetPlayerPosition()
            } else {
                player.y = player.y.coerceIn(minPlayerY(), maxPlayerY())
                player.targetY = player.targetY.coerceIn(minPlayerY(), maxPlayerY())
            }
            populateAtmosphere()
        }
    }

    fun applyLoadout(newLoadout: PlayerLoadout) {
        loadout = newLoadout
    }

    fun openHangar() {
        phase = GamePhase.HANGAR
    }

    fun closeHangar() {
        phase = GamePhase.MENU
    }

    fun startNewGame(
        selectedMode: GameMode = mode,
        selectedLoadout: PlayerLoadout = loadout,
        seed: Long? = null,
        dailyModifiers: DailyModifiers? = null
    ) {
        mode = selectedMode
        loadout = selectedLoadout
        if (seed != null) playRng = Random(seed)
        this.dailyModifiers = if (selectedMode == GameMode.DAILY) dailyModifiers else null
        runTime = 0f
        bossKillsThisRun = 0
        modeTimeRemaining = if (selectedMode == GameMode.TIME_ATTACK) GameConstants.TIME_ATTACK_DURATION else 0f

        bullets.clear()
        missiles.clear()
        laserBeams.clear()
        creditOrbs.clear()
        enemies.clear()
        powerUps.clear()
        particles.clear()
        shockwaves.clear()
        floatingTexts.clear()
        pendingEvents.clear()

        score = 0
        isNewRecord = false
        creditsEarnedRun = 0
        wave = 1
        combo = 1
        maxCombo = 1
        comboTimer = 0f
        destroyedCount = 0
        waveKills = 0
        waveKillsTarget = computeWaveTarget(1)
        bossActive = false
        miniBossSpawnedThisWave = false
        spawnTimer = 0.65f
        shakeIntensity = 0f
        shakeX = 0f
        shakeY = 0f
        hitstopTimer = 0f
        ambientFlash = 0f
        hitVignetteAlpha = 0f

        val hullBonus = loadout.level(UpgradeType.HULL)
        val shipLives = loadout.ship.baseLives
        player.maxLives = (shipLives + hullBonus).coerceAtMost(GameConstants.MAX_LIVES)
        player.lives = player.maxLives
        player.hasShield = loadout.ship == ShipId.AEGIS
        player.invulnerableTimer = 1.3f
        player.fireCooldown = 0.1f
        player.missileCooldown = 1.8f
        player.droneFireCooldown = 0.6f
        player.tripleShotTimer = 0f
        player.rapidFireTimer = 0f
        player.regenTimer = 110f - loadout.level(UpgradeType.REGEN) * 20f
        player.scoreBoostTimer = 0f
        player.empCharge = 50f
        player.overdriveCharge = 35f
        player.overdriveTimer = 0f
        player.vx = 0f
        player.tilt = 0f
        if (this.dailyModifiers?.startShield == true) player.hasShield = true
        resetPlayerPosition()

        phase = GamePhase.PLAYING
        if (mode == GameMode.BOSS_RUSH) {
            spawnBoss()
        } else {
            val sector = currentSector()
            showBanner("DALGA 1", sector.name, 1.85f)
            emit(GameEvent.WAVE_START)
        }
    }

    fun pause() {
        if (phase == GamePhase.PLAYING) {
            phase = GamePhase.PAUSED
        }
    }

    fun resume() {
        if (phase == GamePhase.PAUSED) {
            phase = GamePhase.PLAYING
        }
    }

    fun returnToMenu() {
        bullets.clear()
        missiles.clear()
        laserBeams.clear()
        creditOrbs.clear()
        enemies.clear()
        powerUps.clear()
        particles.clear()
        shockwaves.clear()
        debris.clear()
        comets.clear()
        floatingTexts.clear()
        bannerText = null
        bannerSubtext = null
        bannerTimer = 0f
        bossActive = false
        ambientFlash = 0f
        hitVignetteAlpha = 0f
        shakeIntensity = 0f
        shakeX = 0f
        shakeY = 0f
        player.overdriveTimer = 0f
        resetPlayerPosition()
        phase = GamePhase.MENU
    }

    fun updateHighScore(savedHighScore: Int, savedBestWave: Int) {
        highScore = max(highScore, savedHighScore)
        bestWave = max(bestWave, savedBestWave)
    }

    fun movePlayerBy(dx: Float, dy: Float) {
        if (phase != GamePhase.PLAYING) return
        val mult = loadout.ship.baseSpeedMult
        player.targetX = (player.targetX + dx * mult).coerceIn(48f, GameConstants.WORLD_W - 48f)
        player.targetY = (player.targetY + dy * mult).coerceIn(minPlayerY(), maxPlayerY())
    }

    fun setPlayerTarget(x: Float, y: Float) {
        if (phase != GamePhase.PLAYING) return
        player.targetX = x.coerceIn(48f, GameConstants.WORLD_W - 48f)
        player.targetY = y.coerceIn(minPlayerY(), maxPlayerY())
    }

    fun triggerEmp(): Boolean {
        if (phase != GamePhase.PLAYING) return false
        if (player.empCharge < GameConstants.EMP_MAX) return false

        player.empCharge = 0f
        shakeIntensity = max(shakeIntensity, 28f)
        ambientFlash = 0.50f
        shockwaves.add(
            Shockwave(
                x = player.x,
                y = player.y,
                radius = 30f,
                maxRadius = hypot(GameConstants.WORLD_W, worldH) * 0.9f,
                life = 0.62f,
                maxLife = 0.62f,
                colorArgb = GameConstants.COLOR_CYAN,
                strokeWidth = 22f
            )
        )
        shockwaves.add(
            Shockwave(
                x = player.x,
                y = player.y,
                radius = 12f,
                maxRadius = 640f,
                life = 0.44f,
                maxLife = 0.44f,
                colorArgb = GameConstants.COLOR_VIOLET,
                strokeWidth = 12f
            )
        )

        // Cancel active sniper/boss beams
        laserBeams.clear()

        // Convert every enemy bullet into bonus sparks & score
        val bulletIterator = bullets.iterator()
        var clearedBullets = 0
        while (bulletIterator.hasNext()) {
            val b = bulletIterator.next()
            if (!b.fromPlayer) {
                spawnBurst(b.x, b.y, GameConstants.COLOR_CYAN, 4, 240f)
                bulletIterator.remove()
                clearedBullets++
            }
        }
        if (clearedBullets > 0) {
            addScore(clearedBullets * 20)
        }

        // Damage all enemies on screen (EMP REAKTÖRÜ piles on extra damage)
        val reactorBonus = loadout.level(UpgradeType.EMP_REACTOR) * 5
        val copy = ArrayList(enemies)
        for (enemy in copy) {
            val dmg = when (enemy.type) {
                EnemyType.BOSS -> 20
                EnemyType.MINI_BOSS -> 16
                else -> 14
            } + reactorBonus
            damageEnemy(enemy, dmg, isEmp = true)
        }

        addFloatingText(player.x, player.y - 84f, "EMP PATLAMASI!", GameConstants.COLOR_CYAN, 1.4f)
        emit(GameEvent.EMP_BLAST)
        return true
    }

    fun triggerOverdrive(): Boolean {
        if (phase != GamePhase.PLAYING) return false
        if (player.overdriveCharge < GameConstants.OVERDRIVE_MAX || player.overdriveTimer > 0f) return false

        activateOverdrive()
        return true
    }

    private fun activateOverdrive() {
        player.overdriveCharge = 0f
        player.overdriveTimer = GameConstants.OVERDRIVE_DURATION
        shakeIntensity = max(shakeIntensity, 16f)
        ambientFlash = 0.32f
        shockwaves.add(
            Shockwave(
                x = player.x,
                y = player.y,
                radius = 24f,
                maxRadius = 560f,
                life = 0.50f,
                maxLife = 0.50f,
                colorArgb = GameConstants.COLOR_AMBER,
                strokeWidth = 14f
            )
        )
        addFloatingText(player.x, player.y - 86f, "OVERDRIVE!", GameConstants.COLOR_AMBER, 1.42f)
        emit(GameEvent.OVERDRIVE_START)
    }

    fun drainEvents(): List<GameEvent> {
        if (pendingEvents.isEmpty()) return emptyList()
        val out = ArrayList(pendingEvents)
        pendingEvents.clear()
        return out
    }

    fun isBossActive(): Boolean = bossActive || enemies.any { it.type == EnemyType.BOSS || it.type == EnemyType.MINI_BOSS }

    fun step(rawDt: Float) {
        val dt = rawDt.coerceIn(0f, 0.05f)
        worldTime += dt

        val overdriveActive = player.overdriveTimer > 0f
        // Enemies & enemy bullets slow down during Overdrive!
        val enemyDt = if (overdriveActive) dt * 0.42f else dt

        val scrollMultiplier = when (phase) {
            GamePhase.PLAYING -> (1f + min(wave - 1, 12) * 0.08f) * if (overdriveActive) 0.58f else 1f
            GamePhase.PAUSED -> 0f
            GamePhase.MENU, GamePhase.HANGAR -> 0.55f
            GamePhase.GAME_OVER -> 0.25f
        }
        updateAtmosphere(dt, scrollMultiplier, overdriveActive)
        gridOffset = (gridOffset + dt * 215f * scrollMultiplier) % 120f

        if (phase == GamePhase.PAUSED) return

        updateShake(dt)
        if (ambientFlash > 0f) ambientFlash = max(0f, ambientFlash - dt * 1.4f)
        if (hitVignetteAlpha > 0f) hitVignetteAlpha = max(0f, hitVignetteAlpha - dt * 1.6f)
        updateParticles(dt)
        updateShockwaves(dt)
        updateFloatingTexts(dt)

        if (phase == GamePhase.MENU || phase == GamePhase.HANGAR) {
            player.thrusterPhase += dt * 22f
            player.x = GameConstants.WORLD_W / 2f + sin(worldTime * 1.0f) * 145f
            player.y = worldH * 0.72f + cos(worldTime * 1.6f) * 26f
            player.tilt = (cos(worldTime * 1.0f) * 0.45f).coerceIn(-1f, 1f)
            return
        }

        if (phase == GamePhase.GAME_OVER) {
            return
        }

        if (hitstopTimer > 0f) {
            hitstopTimer = max(0f, hitstopTimer - dt)
            return
        }

        if (bannerTimer > 0f) {
            bannerTimer = max(0f, bannerTimer - dt)
            if (bannerTimer <= 0f) {
                bannerText = null
                bannerSubtext = null
            }
        }

        if (phase == GamePhase.PLAYING) runTime += dt

        if (mode == GameMode.TIME_ATTACK) {
            modeTimeRemaining = max(0f, modeTimeRemaining - dt)
            if (modeTimeRemaining <= 0f) {
                endGameOver()
                return
            }
        }

        updatePlayer(dt)
        updateCombo(dt)
        updateSpawner(enemyDt)
        updateBullets(dt, enemyDt)
        updateMissiles(dt)
        updateLaserBeams(enemyDt)
        updateEnemies(enemyDt)
        updatePowerUps(enemyDt)
        updateCreditOrbs(dt)
        checkCollisions()
    }

    fun getHudSnapshot(): HudSnapshot {
        val boss = enemies.firstOrNull { it.type == EnemyType.BOSS || it.type == EnemyType.MINI_BOSS }
        val bannerAlpha = if (bannerTimer > 0f && bannerDuration > 0f) {
            val t = bannerTimer / bannerDuration
            when {
                t > 0.80f -> (1f - t) / 0.20f
                t < 0.25f -> t / 0.25f
                else -> 1f
            }.coerceIn(0f, 1f)
        } else {
            0f
        }
        val sector = currentSector()
        val bossLabel = when (boss?.type) {
            EnemyType.BOSS -> sector.bossName
            EnemyType.MINI_BOSS -> "MİNİ-BOSS"
            else -> null
        }
        return HudSnapshot(
            phase = phase,
            mode = mode,
            sectorIndex = sector.index,
            sectorName = sector.name,
            score = score,
            highScore = highScore,
            isNewRecord = isNewRecord,
            creditsEarnedRun = creditsEarnedRun,
            wave = wave,
            bestWave = bestWave,
            lives = player.lives,
            maxLives = player.maxLives,
            hasShield = player.hasShield,
            combo = combo,
            maxCombo = maxCombo,
            comboProgress = (comboTimer / GameConstants.COMBO_WINDOW).coerceIn(0f, 1f),
            empCharge = player.empCharge.coerceIn(0f, GameConstants.EMP_MAX),
            overdriveCharge = player.overdriveCharge.coerceIn(0f, GameConstants.OVERDRIVE_MAX),
            overdriveActive = player.overdriveTimer > 0f,
            overdriveProgress = (player.overdriveTimer / GameConstants.OVERDRIVE_DURATION).coerceIn(0f, 1f),
            tripleShotProgress = (player.tripleShotTimer / GameConstants.TRIPLE_DURATION).coerceIn(0f, 1f),
            rapidFireProgress = (player.rapidFireTimer / GameConstants.RAPID_DURATION).coerceIn(0f, 1f),
            scoreBoostProgress = (player.scoreBoostTimer / GameConstants.SCORE_BOOST_DURATION).coerceIn(0f, 1f),
            destroyedCount = destroyedCount,
            bossName = bossLabel,
            bossPhase = boss?.bossPhase ?: 1,
            bossHpProgress = boss?.let { (it.hp.toFloat() / it.maxHp.toFloat()).coerceIn(0f, 1f) },
            bannerText = bannerText,
            bannerSubtext = bannerSubtext,
            bannerAlpha = bannerAlpha,
            waveProgress = if (waveKillsTarget > 0) (waveKills.toFloat() / waveKillsTarget.toFloat()).coerceIn(0f, 1f) else 0f,
            timeRemaining = if (mode == GameMode.TIME_ATTACK) modeTimeRemaining else null
        )
    }

    // --- Player, Weapons, Missiles, Drones ---

    private fun updatePlayer(dt: Float) {
        val prevX = player.x
        val followRate = 1f - exp(-18f * dt)
        player.x += (player.targetX - player.x) * followRate
        player.y += (player.targetY - player.y) * followRate
        player.x = player.x.coerceIn(48f, GameConstants.WORLD_W - 48f)
        player.y = player.y.coerceIn(minPlayerY(), maxPlayerY())

        player.vx = if (dt > 0.0001f) (player.x - prevX) / dt else 0f
        val targetTilt = (player.vx / 1400f).coerceIn(-1f, 1f)
        player.tilt += (targetTilt - player.tilt) * min(1f, dt * 14f)
        player.thrusterPhase += dt * (26f + if (player.rapidFireTimer > 0f || player.overdriveTimer > 0f) 12f else 0f)

        // Subtle thruster exhaust particles
        if (atmosRng.nextFloat() < 0.55f && particles.size < 290) {
            particles.add(
                Particle(
                    x = player.x + (atmosRng.nextFloat() - 0.5f) * 14f,
                    y = player.y + 34f,
                    vx = (atmosRng.nextFloat() - 0.5f) * 45f,
                    vy = 160f + atmosRng.nextFloat() * 110f,
                    size = 4f + atmosRng.nextFloat() * 4f,
                    colorArgb = if (player.overdriveTimer > 0f) GameConstants.COLOR_AMBER else loadout.ship.accentColorArgb,
                    life = 0.22f,
                    maxLife = 0.22f,
                    drag = 0.92f
                )
            )
        }

        if (player.invulnerableTimer > 0f) player.invulnerableTimer = max(0f, player.invulnerableTimer - dt)
        if (player.muzzleFlashTimer > 0f) player.muzzleFlashTimer = max(0f, player.muzzleFlashTimer - dt)

        // REJENERASYON: wounded ships slowly patch themselves up
        val regenLvl = loadout.level(UpgradeType.REGEN)
        val regenInterval = 110f - regenLvl * 20f
        if (regenLvl > 0 && player.lives > 0 && player.lives < player.maxLives) {
            player.regenTimer -= dt
            if (player.regenTimer <= 0f) {
                player.regenTimer = regenInterval
                player.lives += 1
                addFloatingText(player.x, player.y - 118f, "+1 CAN", GameConstants.COLOR_EMERALD, 1.3f)
                spawnBurst(player.x, player.y, GameConstants.COLOR_EMERALD, 14, 280f)
                emit(GameEvent.POWER_UP)
            }
        } else {
            player.regenTimer = regenInterval
        }

        if (player.tripleShotTimer > 0f) player.tripleShotTimer = max(0f, player.tripleShotTimer - dt)
        if (player.rapidFireTimer > 0f) player.rapidFireTimer = max(0f, player.rapidFireTimer - dt)
        if (player.scoreBoostTimer > 0f) player.scoreBoostTimer = max(0f, player.scoreBoostTimer - dt)
        if (player.overdriveTimer > 0f) player.overdriveTimer = max(0f, player.overdriveTimer - dt)

        // Auto-fire primary weapon
        player.fireCooldown -= dt
        if (player.fireCooldown <= 0f) {
            val fireRateUpgrade = 1f + loadout.level(UpgradeType.FIRE_RATE) * 0.11f
            val totalRate = loadout.ship.baseFireRateMult * fireRateUpgrade * loadout.weapon.fireRateMult *
                (if (player.rapidFireTimer > 0f) 1.55f else 1f) *
                (if (player.overdriveTimer > 0f) 1.38f else 1f)
            player.fireCooldown = (0.175f / totalRate).coerceAtLeast(0.062f)
            firePlayerWeapon()
        }

        // Homing missiles (upgradeable)
        val missileLevel = loadout.level(UpgradeType.MISSILES)
        if (missileLevel > 0) {
            player.missileCooldown -= dt
            if (player.missileCooldown <= 0f && enemies.isNotEmpty()) {
                val baseInterval = (3.4f - missileLevel * 0.45f).coerceAtLeast(1.35f)
                player.missileCooldown = if (player.overdriveTimer > 0f) baseInterval * 0.65f else baseInterval
                fireHomingMissiles(missileLevel)
            }
        }

        // Orbital drones (upgradeable)
        val drones = droneCount()
        if (drones > 0) {
            player.droneFireCooldown -= dt
            if (player.droneFireCooldown <= 0f && enemies.isNotEmpty()) {
                player.droneFireCooldown = if (player.overdriveTimer > 0f) 0.34f else 0.56f
                val dmg = max(1, (1 + loadout.level(UpgradeType.WEAPON) / 2))
                for ((dx, dy) in dronePositions()) {
                    bullets.add(
                        Bullet(dx, dy - 14f, 0f, -1300f, 6.5f, dmg, true, GameConstants.COLOR_VIOLET)
                    )
                }
            }
        }
    }

    private fun firePlayerWeapon() {
        val bulletSpeed = -1420f
        val muzzleY = player.y - 38f
        val weaponLvl = loadout.level(UpgradeType.WEAPON)
        val weapon = loadout.weapon
        val dmg = max(1, ((1 + weaponLvl * 0.55f) * loadout.ship.baseDamageMult * weapon.damageMult).toInt())
        val radius = 8f + weaponLvl * 0.7f
        val mainColor = when {
            player.overdriveTimer > 0f -> GameConstants.COLOR_AMBER
            weapon != WeaponId.PLASMA -> weapon.colorArgb
            weaponLvl >= 4 -> GameConstants.COLOR_MAGENTA
            player.rapidFireTimer > 0f -> GameConstants.COLOR_AMBER
            else -> loadout.ship.primaryColorArgb
        }

        when {
            player.tripleShotTimer > 0f -> {
                // Temporary TRIPLE power-up always overrides the equipped weapon's pattern.
                bullets.add(Bullet(player.x, muzzleY, 0f, bulletSpeed, radius + 1.5f, dmg, true, mainColor))
                bullets.add(Bullet(player.x - 20f, muzzleY + 10f, -220f, bulletSpeed * 0.96f, radius, dmg, true, GameConstants.COLOR_VIOLET))
                bullets.add(Bullet(player.x + 20f, muzzleY + 10f, 220f, bulletSpeed * 0.96f, radius, dmg, true, GameConstants.COLOR_VIOLET))
                if (weaponLvl >= 3) {
                    bullets.add(Bullet(player.x - 32f, muzzleY + 16f, -380f, bulletSpeed * 0.92f, radius - 1f, dmg, true, GameConstants.COLOR_CYAN))
                    bullets.add(Bullet(player.x + 32f, muzzleY + 16f, 380f, bulletSpeed * 0.92f, radius - 1f, dmg, true, GameConstants.COLOR_CYAN))
                }
            }

            weapon == WeaponId.SCATTER -> {
                // Wide 5-way fan — lower per-bullet damage, excellent vs. groups of weak enemies.
                val fanDmg = max(1, (dmg * 0.9f).toInt())
                val angles = floatArrayOf(-34f, -17f, 0f, 17f, 34f)
                for (deg in angles) {
                    val rad = deg * (PI.toFloat() / 180f)
                    val vx = sin(rad) * 900f
                    val vy = bulletSpeed * cos(rad)
                    bullets.add(Bullet(player.x, muzzleY, vx, vy, radius * 0.88f, fanDmg, true, mainColor))
                }
            }

            weapon == WeaponId.RAILGUN -> {
                // Slow-firing heavy bolt that pierces through multiple enemies in a line.
                val pierce = 1 + weaponLvl / 2
                bullets.add(
                    Bullet(player.x, muzzleY - 6f, 0f, bulletSpeed * 0.9f, radius * 1.9f, dmg, true, mainColor, pierce = pierce)
                )
            }

            loadout.ship == ShipId.TITAN -> {
                // Heavy twin cannons — fat slow bolts; a third center barrel at high PLAZMA GÜCÜ
                bullets.add(Bullet(player.x - 22f, muzzleY + 4f, 0f, bulletSpeed * 0.95f, radius * 1.45f, dmg, true, mainColor))
                bullets.add(Bullet(player.x + 22f, muzzleY + 4f, 0f, bulletSpeed * 0.95f, radius * 1.45f, dmg, true, mainColor))
                if (weaponLvl >= 3) {
                    bullets.add(Bullet(player.x, muzzleY - 4f, 0f, bulletSpeed * 1.05f, radius * 1.2f, dmg, true, GameConstants.COLOR_WHITE))
                }
            }

            loadout.ship == ShipId.VALKYRIE && weaponLvl >= 2 -> {
                bullets.add(Bullet(player.x - 16f, muzzleY + 4f, -45f, bulletSpeed * 1.08f, radius, dmg, true, mainColor))
                bullets.add(Bullet(player.x, muzzleY - 6f, 0f, bulletSpeed * 1.12f, radius + 1f, dmg, true, GameConstants.COLOR_WHITE))
                bullets.add(Bullet(player.x + 16f, muzzleY + 4f, 45f, bulletSpeed * 1.08f, radius, dmg, true, mainColor))
            }

            else -> {
                bullets.add(Bullet(player.x - 13f, muzzleY + 6f, 0f, bulletSpeed, radius, dmg, true, mainColor))
                bullets.add(Bullet(player.x + 13f, muzzleY + 6f, 0f, bulletSpeed, radius, dmg, true, mainColor))
            }
        }
        player.muzzleFlashTimer = 0.07f
        emit(GameEvent.LASER_SHOT)
    }

    private fun fireHomingMissiles(level: Int) {
        val count = if (level >= 3) 2 else 1
        val dmg = 3 + level * 2
        for (i in 0 until count) {
            val side = if (count == 1) (if (playRng.nextBoolean()) -1f else 1f) else (if (i == 0) -1f else 1f)
            val startAngle = (-PI / 2.0 + side * 0.45).toFloat()
            missiles.add(
                HomingMissile(
                    x = player.x + side * 28f,
                    y = player.y - 10f,
                    vx = cos(startAngle) * 520f,
                    vy = sin(startAngle) * 520f,
                    angle = startAngle,
                    damage = dmg
                )
            )
        }
        emit(GameEvent.MISSILE_LAUNCH)
    }

    private fun updateMissiles(dt: Float) {
        val it = missiles.iterator()
        while (it.hasNext()) {
            val m = it.next()
            m.life -= dt
            if (m.life <= 0f) {
                it.remove()
                continue
            }

            // Pick target
            var target = enemies.firstOrNull { it.id == m.targetId }
            if (target == null) {
                target = enemies.minByOrNull { hypot(it.x - m.x, it.y - m.y) }
                m.targetId = target?.id ?: -1L
            }

            val speed = 820f
            if (target != null) {
                val desiredAngle = atan2(target.y - m.y, target.x - m.x)
                var diff = desiredAngle - m.angle
                while (diff > PI) diff -= (2.0 * PI).toFloat()
                while (diff < -PI) diff += (2.0 * PI).toFloat()
                val turnRate = 6.5f * dt
                m.angle += diff.coerceIn(-turnRate, turnRate)
            }
            m.vx = cos(m.angle) * speed
            m.vy = sin(m.angle) * speed
            m.x += m.vx * dt
            m.y += m.vy * dt

            m.trail.add(TrailPoint(m.x, m.y))
            if (m.trail.size > 10) m.trail.removeAt(0)

            // Check hit
            var hit = false
            for (i in enemies.indices) {
                val e = enemies[i]
                if (hypot(m.x - e.x, m.y - e.y) < e.radius + 18f) {
                    hit = true
                    spawnBurst(m.x, m.y, GameConstants.COLOR_RED, 10, 260f)
                    damageEnemy(e, rollCriticalDamage(m.damage, e.x, e.y), isEmp = false)
                    break
                }
            }
            if (hit || m.y < -120f || m.y > worldH + 120f || m.x < -120f || m.x > GameConstants.WORLD_W + 120f) {
                it.remove()
            }
        }
    }

    // --- Spawning & Waves ---

    private fun comboWindow(): Float =
        GameConstants.COMBO_WINDOW * (dailyModifiers?.comboWindowMult ?: 1f)

    private fun enemyFireInterval(base: Float): Float =
        base / (dailyModifiers?.enemyFireMult ?: 1f)

    private fun updateCombo(dt: Float) {
        if (combo > 1) {
            comboTimer -= dt
            if (comboTimer <= 0f) {
                combo = 1
                comboTimer = 0f
            }
        }
    }

    private fun updateSpawner(dt: Float) {
        if (bossActive) return

        if (mode == GameMode.BOSS_RUSH) {
            if (enemies.none { it.type == EnemyType.BOSS }) {
                spawnBoss()
            }
            return
        }

        // Boss on wave 5, 10, 15... (SECTOR & DAILY only — ENDLESS stays boss-free)
        if (mode != GameMode.ENDLESS && wave % 5 == 0 && enemies.none { it.type == EnemyType.BOSS }) {
            spawnBoss()
            return
        }

        // Mini-Boss at wave 3, 8, 13... in Sector mode
        if (mode == GameMode.SECTOR && wave % 5 == 3 && !miniBossSpawnedThisWave && waveKills >= waveKillsTarget / 2) {
            spawnMiniBoss()
            return
        }

        spawnTimer -= dt
        if (spawnTimer <= 0f) {
            spawnWaveEntity()
            val baseInterval = (0.94f - wave * 0.05f).coerceAtLeast(0.28f)
            spawnTimer = baseInterval * (0.76f + playRng.nextFloat() * 0.44f)
        }
    }

    private fun enemyCap(): Int = 10 + min(wave / 2, 8)

    private fun spawnWaveEntity() {
        // Soft cap keeps late waves challenging but readable instead of a wall of bullets.
        if (enemies.size >= enemyCap()) return

        val margin = 78f
        val x = margin + playRng.nextFloat() * (GameConstants.WORLD_W - margin * 2f)
        val speedScale = (1f + min(wave - 1, 16) * 0.058f) * (dailyModifiers?.enemySpeedMult ?: 1f)

        // Weighted pool: rarer specialists unlock as waves progress.
        val pool = ArrayList<Pair<Float, EnemyType>>(12)
        pool.add(1.0f to EnemyType.SCOUT)
        pool.add(0.9f to EnemyType.ASTEROID)
        if (wave >= 2) {
            pool.add(1.15f to EnemyType.INTERCEPTOR)
            pool.add(0.85f to EnemyType.CHASER)
            pool.add(0.55f to EnemyType.SPLITTER)
        }
        if (wave >= 3) {
            pool.add(0.55f to EnemyType.TANK)
            pool.add(0.45f to EnemyType.SNIPER)
        }
        if (wave >= 4) pool.add(0.6f to EnemyType.WEAVER)
        if (wave >= 4) pool.add(0.45f to EnemyType.BOMBER)
        if (wave >= 5) pool.add(0.3f to EnemyType.MINELAYER)
        if (wave >= 5) pool.add(0.35f to EnemyType.SHIELDER)

        val totalWeight = pool.sumOf { it.first.toDouble() }.toFloat()
        var roll = playRng.nextFloat() * totalWeight
        var picked = EnemyType.SCOUT
        for ((weight, type) in pool) {
            roll -= weight
            if (roll <= 0f) {
                picked = type
                break
            }
        }

        val enemy = when (picked) {
            EnemyType.SNIPER -> {
                val hp = 3 + wave / 3
                Enemy(
                    id = nextEnemyId++,
                    type = EnemyType.SNIPER,
                    x = x,
                    y = -65f,
                    vx = 0f,
                    vy = 140f * speedScale,
                    baseX = x,
                    radius = 38f,
                    hp = hp,
                    maxHp = hp,
                    scoreValue = 280,
                    creditValue = 16,
                    laserTimer = 2.0f + playRng.nextFloat() * 1.2f
                )
            }
            EnemyType.SPLITTER -> {
                val hp = 3 + wave / 4
                Enemy(
                    id = nextEnemyId++,
                    type = EnemyType.SPLITTER,
                    x = x,
                    y = -60f,
                    vx = (playRng.nextFloat() - 0.5f) * 80f,
                    vy = 185f * speedScale,
                    baseX = x,
                    radius = 40f,
                    hp = hp,
                    maxHp = hp,
                    scoreValue = 220,
                    creditValue = 12,
                    rotationSpeed = 70f
                )
            }
            EnemyType.CHASER -> {
                val hp = 2 + wave / 5
                Enemy(
                    id = nextEnemyId++,
                    type = EnemyType.CHASER,
                    x = x,
                    y = -50f,
                    vx = 0f,
                    vy = 290f * speedScale,
                    baseX = x,
                    radius = 28f,
                    hp = hp,
                    maxHp = hp,
                    scoreValue = 180,
                    creditValue = 10
                )
            }
            EnemyType.TANK -> {
                val hp = 5 + wave / 2
                Enemy(
                    id = nextEnemyId++,
                    type = EnemyType.TANK,
                    x = x,
                    y = -75f,
                    vx = (playRng.nextFloat() - 0.5f) * 45f,
                    vy = 135f * speedScale,
                    baseX = x,
                    radius = 52f,
                    hp = hp,
                    maxHp = hp,
                    scoreValue = 300,
                    creditValue = 18,
                    fireTimer = enemyFireInterval(1.4f + playRng.nextFloat() * 0.8f)
                )
            }
            EnemyType.WEAVER -> {
                // Fast sine-weaving dart that fires aimed 3-way spreads.
                val hp = 3 + wave / 4
                Enemy(
                    id = nextEnemyId++,
                    type = EnemyType.WEAVER,
                    x = x,
                    y = -58f,
                    vx = 0f,
                    vy = 210f * speedScale,
                    baseX = x,
                    radius = 32f,
                    hp = hp,
                    maxHp = hp,
                    scoreValue = 250,
                    creditValue = 12,
                    fireTimer = enemyFireInterval(1.6f + playRng.nextFloat() * 0.8f),
                    phaseOffset = playRng.nextFloat() * (PI.toFloat() * 2f)
                )
            }
            EnemyType.MINELAYER -> {
                // Slow carrier that seeds proximity mines across the lane.
                val hp = 6 + wave / 3
                Enemy(
                    id = nextEnemyId++,
                    type = EnemyType.MINELAYER,
                    x = x,
                    y = -70f,
                    vx = if (playRng.nextBoolean()) 95f else -95f,
                    vy = 120f * speedScale,
                    baseX = x,
                    radius = 46f,
                    hp = hp,
                    maxHp = hp,
                    scoreValue = 340,
                    creditValue = 20,
                    fireTimer = 2.2f + playRng.nextFloat() * 1.0f
                )
            }
            EnemyType.BOMBER -> {
                // Bomber: slow drifter that lobs heavy, slow-falling bombs
                val hp = 4 + wave / 3
                Enemy(
                    id = nextEnemyId++,
                    type = EnemyType.BOMBER,
                    x = x,
                    y = -70f,
                    vx = (playRng.nextFloat() - 0.5f) * 55f,
                    vy = 118f * speedScale,
                    baseX = x,
                    radius = 46f,
                    hp = hp,
                    maxHp = hp,
                    scoreValue = 260,
                    creditValue = 15,
                    fireTimer = enemyFireInterval(1.6f + playRng.nextFloat() * 0.9f)
                )
            }
            EnemyType.SHIELDER -> {
                // Shielder: toggles a periodic damage-blocking shield
                val hp = 3 + wave / 4
                Enemy(
                    id = nextEnemyId++,
                    type = EnemyType.SHIELDER,
                    x = x,
                    y = -58f,
                    vx = (playRng.nextFloat() - 0.5f) * 70f,
                    vy = 150f * speedScale,
                    baseX = x,
                    radius = 36f,
                    hp = hp,
                    maxHp = hp,
                    scoreValue = 240,
                    creditValue = 14,
                    fireTimer = enemyFireInterval(1.4f + playRng.nextFloat() * 0.8f),
                    shielded = true,
                    shieldTimer = 2.2f + playRng.nextFloat() * 0.6f
                )
            }
            EnemyType.INTERCEPTOR -> {
                val hp = 2 + (wave / 5)
                Enemy(
                    id = nextEnemyId++,
                    type = EnemyType.INTERCEPTOR,
                    x = x,
                    y = -55f,
                    vx = 0f,
                    vy = 235f * speedScale,
                    baseX = x,
                    radius = 36f,
                    hp = hp,
                    maxHp = hp,
                    scoreValue = 170,
                    creditValue = 9,
                    fireTimer = enemyFireInterval(1.2f + playRng.nextFloat() * 1.1f),
                    phaseOffset = playRng.nextFloat() * (PI.toFloat() * 2f)
                )
            }
            EnemyType.ASTEROID -> {
                val size = 34f + playRng.nextFloat() * 16f
                val hp = if (size > 44f) 3 else 2
                Enemy(
                    id = nextEnemyId++,
                    type = EnemyType.ASTEROID,
                    x = x,
                    y = -65f,
                    vx = (playRng.nextFloat() - 0.5f) * 90f,
                    vy = (195f + playRng.nextFloat() * 90f) * speedScale,
                    baseX = x,
                    radius = size,
                    hp = hp,
                    maxHp = hp,
                    scoreValue = 110,
                    creditValue = 6,
                    rotation = playRng.nextFloat() * 360f,
                    rotationSpeed = (playRng.nextFloat() - 0.5f) * 180f
                )
            }
            else -> {
                Enemy(
                    id = nextEnemyId++,
                    type = EnemyType.SCOUT,
                    x = x,
                    y = -48f,
                    vx = (playRng.nextFloat() - 0.5f) * 60f,
                    vy = (285f + playRng.nextFloat() * 65f) * speedScale,
                    baseX = x,
                    radius = 30f,
                    hp = 1,
                    maxHp = 1,
                    scoreValue = 100,
                    creditValue = 6,
                    fireTimer = enemyFireInterval(1.5f + playRng.nextFloat() * 1.4f)
                )
            }
        }
        enemies.add(enemy)
    }

    private fun spawnMiniBoss() {
        miniBossSpawnedThisWave = true
        bossActive = true
        val hp = 26 + wave * 6
        enemies.add(
            Enemy(
                id = nextEnemyId++,
                type = EnemyType.MINI_BOSS,
                x = GameConstants.WORLD_W / 2f,
                y = -110f,
                vx = 200f,
                vy = 180f,
                baseX = GameConstants.WORLD_W / 2f,
                radius = 66f,
                hp = hp,
                maxHp = hp,
                scoreValue = 950 + wave * 120,
                creditValue = 65,
                fireTimer = 1.2f,
                laserTimer = 3.6f
            )
        )
        showBanner("MİNİ-BOSS", "HAZIRLAN!", 1.9f)
        emit(GameEvent.BOSS_ALERT)
    }

    private fun spawnBoss() {
        bossActive = true
        val sector = currentSector()
        val rushScale = if (mode == GameMode.BOSS_RUSH) 1.25f else 1.0f
        val bossHp = ((42 + wave * 14) * rushScale).toInt()
        enemies.add(
            Enemy(
                id = nextEnemyId++,
                type = EnemyType.BOSS,
                x = GameConstants.WORLD_W / 2f,
                y = -140f,
                vx = 185f,
                vy = 160f,
                baseX = GameConstants.WORLD_W / 2f,
                radius = 96f,
                hp = bossHp,
                maxHp = bossHp,
                scoreValue = 2200 + wave * 350,
                creditValue = if (mode == GameMode.BOSS_RUSH) 160 else 120,
                fireTimer = 1.25f,
                laserTimer = 3.8f,
                bossPhase = 1
            )
        )
        showBanner(sector.bossName, "SEKTÖR ${sector.index} BOSS", 2.2f)
        emit(GameEvent.BOSS_ALERT)
    }

    // --- Entity Updates ---

    private fun updateBullets(playerDt: Float, enemyDt: Float) {
        val it = bullets.iterator()
        while (it.hasNext()) {
            val b = it.next()
            val dt = if (b.fromPlayer) playerDt else enemyDt
            b.x += b.vx * dt
            b.y += b.vy * dt
            b.life -= dt
            if (b.life <= 0f || b.y < -80f || b.y > worldH + 80f || b.x < -80f || b.x > GameConstants.WORLD_W + 80f) {
                it.remove()
            }
        }
    }

    private fun updateLaserBeams(dt: Float) {
        val it = laserBeams.iterator()
        while (it.hasNext()) {
            val beam = it.next()
            val owner = enemies.firstOrNull { e -> e.id == beam.ownerId }
            if (owner != null) {
                beam.x = owner.x
                beam.yStart = owner.y + owner.radius * 0.65f
            } else {
                it.remove()
                continue
            }

            if (beam.warningTimer > 0f) {
                beam.warningTimer = max(0f, beam.warningTimer - dt)
            } else {
                beam.activeTimer -= dt
                // Collision with player while beam is firing
                if (player.y > beam.yStart && abs(player.x - beam.x) < (beam.width * 0.5f + player.radius * 0.52f)) {
                    handlePlayerHit()
                }
                if (beam.activeTimer <= 0f) {
                    it.remove()
                }
            }
        }
    }

    private fun updateEnemies(dt: Float) {
        // Mines seeded this frame are buffered and appended after the loop to keep
        // the enemies iterator valid (no CME from add-during-iteration).
        val spawnedMines = ArrayList<Enemy>(4)
        val it = enemies.iterator()
        while (it.hasNext()) {
            val e = it.next()
            e.age += dt
            if (e.hitFlashTimer > 0f) e.hitFlashTimer = max(0f, e.hitFlashTimer - dt)

            when (e.type) {
                EnemyType.SCOUT -> {
                    e.x += e.vx * dt
                    e.y += e.vy * dt
                    if (e.x < 44f || e.x > GameConstants.WORLD_W - 44f) e.vx = -e.vx
                    if (wave >= 2) {
                        e.fireTimer -= dt
                        if (e.fireTimer <= 0f && e.y > 100f && e.y < worldH * 0.55f) {
                            e.fireTimer = enemyFireInterval((2.8f - wave * 0.08f).coerceAtLeast(1.4f))
                            fireAimedEnemyBullet(e.x, e.y + 24f, 440f + wave * 12f, GameConstants.COLOR_MAGENTA)
                        }
                    }
                }
                EnemyType.WEAVER -> {
                    e.y += e.vy * dt
                    e.x = (e.baseX + sin(e.age * 2.6f + e.phaseOffset) * 200f)
                        .coerceIn(48f, GameConstants.WORLD_W - 48f)
                    e.rotation = sin(e.age * 2.6f + e.phaseOffset) * 38f
                    e.fireTimer -= dt
                    if (e.fireTimer <= 0f && e.y > 100f && e.y < worldH * 0.62f) {
                        e.fireTimer = enemyFireInterval(2.3f)
                        val baseAngle = atan2(player.y - e.y, player.x - e.x)
                        for (offset in floatArrayOf(-0.30f, 0f, 0.30f)) {
                            val a = baseAngle + offset
                            bullets.add(
                                Bullet(
                                    x = e.x,
                                    y = e.y + 26f,
                                    vx = cos(a) * 440f,
                                    vy = sin(a) * 440f,
                                    radius = 10f,
                                    damage = 1,
                                    fromPlayer = false,
                                    colorArgb = GameConstants.COLOR_ORANGE
                                )
                            )
                        }
                    }
                }
                EnemyType.MINELAYER -> {
                    val hoverY = 190f + (e.id % 3) * 80f
                    if (e.y < hoverY) {
                        e.y += e.vy * dt
                    } else {
                        e.x += e.vx * dt
                        if (e.x < 95f) { e.x = 95f; e.vx = abs(e.vx) }
                        else if (e.x > GameConstants.WORLD_W - 95f) { e.x = GameConstants.WORLD_W - 95f; e.vx = -abs(e.vx) }
                        e.fireTimer -= dt
                        if (e.fireTimer <= 0f) {
                            e.fireTimer = enemyFireInterval(2.6f + playRng.nextFloat() * 0.8f)
                            spawnedMines.add(
                                Enemy(
                                    id = nextEnemyId++,
                                    type = EnemyType.MINE,
                                    x = e.x,
                                    y = e.y + 42f,
                                    vx = 0f,
                                    vy = 175f,
                                    baseX = e.x,
                                    radius = 26f,
                                    hp = 1,
                                    maxHp = 1,
                                    scoreValue = 90,
                                    creditValue = 5
                                )
                            )
                            spawnBurst(e.x, e.y + 30f, GameConstants.COLOR_ORANGE, 6, 150f)
                        }
                    }
                }
                EnemyType.MINE -> {
                    // Decelerate, hover, arm, then detonate when the player strays close.
                    e.vy = max(0f, e.vy - 170f * dt)
                    e.y += e.vy * dt
                    if (e.age > 0.9f) {
                        e.rotation += dt * 300f
                        if (hypot(player.x - e.x, player.y - e.y) < 150f) {
                            detonateMine(e)
                            it.remove()
                            continue
                        }
                    }
                }
                EnemyType.BOMBER -> {
                    e.x += e.vx * dt
                    e.y += e.vy * dt
                    if (e.x < 60f || e.x > GameConstants.WORLD_W - 60f) e.vx = -e.vx
                    e.fireTimer -= dt
                    if (e.fireTimer <= 0f && e.y > 70f && e.y < worldH * 0.5f) {
                        e.fireTimer = enemyFireInterval(2.5f + playRng.nextFloat() * 0.7f)
                        // Lobs a slow, heavy bomb arced toward the player's last known position.
                        val lead = (player.x - e.x).coerceIn(-90f, 90f) * 2.6f
                        bullets.add(
                            Bullet(e.x, e.y + 36f, lead, 225f + wave * 6f, 20f, 2, false, GameConstants.COLOR_ORANGE, life = 5.5f)
                        )
                    }
                }
                EnemyType.SHIELDER -> {
                    e.x += e.vx * dt
                    e.y += e.vy * dt
                    if (e.x < 56f || e.x > GameConstants.WORLD_W - 56f) e.vx = -e.vx
                    e.shieldTimer -= dt
                    if (e.shieldTimer <= 0f) {
                        e.shielded = !e.shielded
                        e.shieldTimer = if (e.shielded) 2.6f else 1.6f
                    }
                    e.fireTimer -= dt
                    if (!e.shielded && e.fireTimer <= 0f && e.y > 80f && e.y < worldH * 0.55f) {
                        e.fireTimer = enemyFireInterval(1.9f)
                        fireAimedEnemyBullet(e.x, e.y + 28f, 400f + wave * 10f, GameConstants.COLOR_TEAL)
                    }
                }
                EnemyType.CHASER -> {
                    val dx = player.x - e.x
                    val dy = max(80f, player.y - e.y)
                    val desiredVx = (dx / max(120f, hypot(dx, dy))) * 340f
                    e.vx += (desiredVx - e.vx) * min(1f, dt * 4.5f)
                    e.x += e.vx * dt
                    e.y += e.vy * dt
                    e.rotation = atan2(e.vy, e.vx) * 57.2958f - 90f
                }
                EnemyType.SNIPER -> {
                    val targetY = 260f + (e.id % 3) * 70f
                    if (e.y < targetY) {
                        e.y += e.vy * dt
                    } else {
                        // Track player horizontally slowly
                        val drift = (player.x - e.x).coerceIn(-120f, 120f)
                        e.x = (e.x + drift * dt * 0.9f).coerceIn(72f, GameConstants.WORLD_W - 72f)
                        e.laserTimer -= dt
                        if (e.laserTimer <= 0f && laserBeams.none { b -> b.ownerId == e.id }) {
                            e.laserTimer = 4.2f
                            laserBeams.add(
                                LaserBeam(
                                    ownerId = e.id,
                                    x = e.x,
                                    yStart = e.y + e.radius * 0.7f,
                                    width = 28f,
                                    warningTimer = 1.05f,
                                    warningDuration = 1.05f,
                                    activeTimer = 0.45f,
                                    colorArgb = GameConstants.COLOR_RED
                                )
                            )
                            emit(GameEvent.LASER_CHARGE)
                        }
                    }
                }
                EnemyType.SPLITTER -> {
                    e.x += e.vx * dt
                    e.y += e.vy * dt
                    e.rotation += e.rotationSpeed * dt
                    if (e.x < 54f || e.x > GameConstants.WORLD_W - 54f) e.vx = -e.vx
                }
                EnemyType.INTERCEPTOR -> {
                    e.y += e.vy * dt
                    e.x = (e.baseX + sin(e.age * 3.1f + e.phaseOffset) * 145f)
                        .coerceIn(48f, GameConstants.WORLD_W - 48f)
                    e.fireTimer -= dt
                    if (e.fireTimer <= 0f && e.y > 90f && e.y < worldH * 0.62f) {
                        e.fireTimer = enemyFireInterval(1.8f)
                        bullets.add(Bullet(e.x, e.y + 30f, 0f, 520f + wave * 16f, 11f, 1, false, GameConstants.COLOR_VIOLET))
                    }
                }
                EnemyType.TANK -> {
                    e.x += e.vx * dt
                    e.y += e.vy * dt
                    if (e.x < 68f || e.x > GameConstants.WORLD_W - 68f) e.vx = -e.vx
                    e.fireTimer -= dt
                    if (e.fireTimer <= 0f && e.y > 80f && e.y < worldH * 0.52f) {
                        e.fireTimer = enemyFireInterval(1.95f)
                        val spd = 420f + wave * 10f
                        bullets.add(Bullet(e.x, e.y + 42f, 0f, spd, 12f, 1, false, GameConstants.COLOR_AMBER))
                        bullets.add(Bullet(e.x - 16f, e.y + 38f, -160f, spd * 0.92f, 11f, 1, false, GameConstants.COLOR_AMBER))
                        bullets.add(Bullet(e.x + 16f, e.y + 38f, 160f, spd * 0.92f, 11f, 1, false, GameConstants.COLOR_AMBER))
                    }
                }
                EnemyType.ASTEROID -> {
                    e.x += e.vx * dt
                    e.y += e.vy * dt
                    e.rotation += e.rotationSpeed * dt
                    if (e.x < 42f || e.x > GameConstants.WORLD_W - 42f) e.vx = -e.vx
                }
                EnemyType.MINI_BOSS -> {
                    val targetY = 300f
                    if (e.y < targetY) {
                        e.y += e.vy * dt
                    } else {
                        e.x += e.vx * dt
                        if (e.x < 120f) { e.x = 120f; e.vx = abs(e.vx) }
                        else if (e.x > GameConstants.WORLD_W - 120f) { e.x = GameConstants.WORLD_W - 120f; e.vx = -abs(e.vx) }
                    }
                    e.rotation += dt * 75f
                    e.fireTimer -= dt
                    if (e.fireTimer <= 0f && e.y >= targetY - 40f) {
                        e.fireTimer = enemyFireInterval(0.95f)
                        val spd = 410f
                        for (i in -2..2) {
                            bullets.add(Bullet(e.x + i * 16f, e.y + 40f, i * 105f, spd, 11f, 1, false, GameConstants.COLOR_VIOLET))
                        }
                    }
                }
                EnemyType.BOSS -> {
                    val targetY = 310f
                    if (e.y < targetY) {
                        e.y += e.vy * dt
                    } else {
                        val speedBoost = if (e.bossPhase >= 2) 1.28f else 1.0f
                        e.x += e.vx * speedBoost * dt
                        if (e.x < 135f) { e.x = 135f; e.vx = abs(e.vx) }
                        else if (e.x > GameConstants.WORLD_W - 135f) { e.x = GameConstants.WORLD_W - 135f; e.vx = -abs(e.vx) }
                        e.y = targetY + sin(e.age * (1.4f + e.bossPhase * 0.35f)) * 30f
                    }
                    e.rotation += dt * (52f + e.bossPhase * 28f)
                    e.patternTimer += dt

                    // Phase 2 transition at 50% HP
                    if (e.bossPhase == 1 && e.hp <= e.maxHp * 0.5f) {
                        e.bossPhase = 2
                        shakeIntensity = max(shakeIntensity, 24f)
                        ambientFlash = 0.38f
                        shockwaves.add(Shockwave(e.x, e.y, 40f, 380f, 0.5f, 0.5f, GameConstants.COLOR_AMBER, 14f))
                        addFloatingText(e.x, e.y - 60f, "FAZ 2: ÖFKE!", GameConstants.COLOR_AMBER, 1.35f)
                        emit(GameEvent.BOSS_PHASE)
                    }

                    // Boss telegraph laser in phase 2 (or occasionally phase 1)
                    e.laserTimer -= dt
                    if (e.laserTimer <= 0f && e.y >= targetY - 40f) {
                        e.laserTimer = if (e.bossPhase >= 2) 3.8f else 5.8f
                        laserBeams.add(
                            LaserBeam(
                                ownerId = e.id,
                                x = e.x,
                                yStart = e.y + e.radius * 0.72f,
                                width = if (e.bossPhase >= 2) 48f else 36f,
                                warningTimer = 1.0f,
                                warningDuration = 1.0f,
                                activeTimer = 0.65f,
                                colorArgb = if (e.bossPhase >= 2) GameConstants.COLOR_AMBER else GameConstants.COLOR_RED
                            )
                        )
                        emit(GameEvent.LASER_CHARGE)
                    }

                    e.fireTimer -= dt
                    if (e.fireTimer <= 0f && e.y >= targetY - 40f) {
                        val enraged = e.bossPhase >= 2
                        e.fireTimer = enemyFireInterval(if (enraged) 0.72f else 1.02f)
                        val modeIdx = (e.patternTimer.toInt() % 3)
                        if (modeIdx == 0) {
                            val count = if (enraged) 12 else 8
                            val angleStep = (PI * 2.0 / count).toFloat()
                            val startAngle = e.age * 0.9f
                            for (i in 0 until count) {
                                val a = startAngle + i * angleStep
                                bullets.add(
                                    Bullet(
                                        x = e.x + cos(a) * 44f,
                                        y = e.y + sin(a) * 44f,
                                        vx = cos(a) * (if (enraged) 370f else 330f),
                                        vy = sin(a) * (if (enraged) 370f else 330f),
                                        radius = 12f,
                                        damage = 1,
                                        fromPlayer = false,
                                        colorArgb = GameConstants.COLOR_MAGENTA
                                    )
                                )
                            }
                        } else if (modeIdx == 1) {
                            fireAimedEnemyBullet(e.x - 42f, e.y + 48f, 490f, GameConstants.COLOR_AMBER)
                            fireAimedEnemyBullet(e.x + 42f, e.y + 48f, 490f, GameConstants.COLOR_AMBER)
                            if (enraged) {
                                fireAimedEnemyBullet(e.x, e.y + 56f, 540f, GameConstants.COLOR_RED)
                            }
                        } else {
                            // Spiral curtain
                            for (k in -2..2) {
                                bullets.add(
                                    Bullet(
                                        x = e.x + k * 24f,
                                        y = e.y + 52f,
                                        vx = k * 90f,
                                        vy = 390f,
                                        radius = 11f,
                                        damage = 1,
                                        fromPlayer = false,
                                        colorArgb = GameConstants.COLOR_VIOLET
                                    )
                                )
                            }
                        }
                    }
                }
            }

            if (e.type != EnemyType.BOSS && e.type != EnemyType.MINI_BOSS && e.y > worldH + 110f) {
                it.remove()
            }
        }
        if (spawnedMines.isNotEmpty()) {
            enemies.addAll(spawnedMines)
        }
    }

    /**
     * Proximity detonation for armed mines: radial bullet starburst.
     * Called from updateEnemies right before the mine is removed via its iterator.
     */
    private fun detonateMine(e: Enemy) {
        val count = 8
        val angleStep = (PI * 2.0 / count).toFloat()
        for (i in 0 until count) {
            val a = i * angleStep + 0.35f
            bullets.add(
                Bullet(
                    x = e.x + cos(a) * 18f,
                    y = e.y + sin(a) * 18f,
                    vx = cos(a) * 360f,
                    vy = sin(a) * 360f,
                    radius = 10f,
                    damage = 1,
                    fromPlayer = false,
                    colorArgb = GameConstants.COLOR_RED
                )
            )
        }
        spawnBurst(e.x, e.y, GameConstants.COLOR_ORANGE, 16, 300f)
        spawnBurst(e.x, e.y, GameConstants.COLOR_RED, 8, 220f)
        shockwaves.add(Shockwave(e.x, e.y, 12f, 190f, 0.32f, 0.32f, GameConstants.COLOR_RED, 8f))
        shakeIntensity = max(shakeIntensity, 8f)
        emit(GameEvent.ENEMY_EXPLODE)
    }

    private fun fireAimedEnemyBullet(sx: Float, sy: Float, speed: Float, color: Long) {
        val dx = player.x - sx
        val dy = player.y - sy
        val dist = max(1f, hypot(dx, dy))
        bullets.add(
            Bullet(sx, sy, (dx / dist) * speed, (dy / dist) * speed, 11f, 1, false, color)
        )
    }

    private fun updatePowerUps(dt: Float) {
        val it = powerUps.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.age += dt
            p.y += p.vy * dt
            if (p.y > worldH + 90f) it.remove()
        }
    }

    private fun updateCreditOrbs(dt: Float) {
        val magnetRadius = 155f + loadout.level(UpgradeType.MAGNET) * 85f
        val it = creditOrbs.iterator()
        while (it.hasNext()) {
            val c = it.next()
            c.age += dt
            val dx = player.x - c.x
            val dy = player.y - c.y
            val dist = hypot(dx, dy)
            if (dist < magnetRadius || c.magnetized) {
                c.magnetized = true
                val pullSpeed = 980f
                val d = max(1f, dist)
                c.vx = (dx / d) * pullSpeed
                c.vy = (dy / d) * pullSpeed
            } else {
                c.vx *= 0.94f
                c.vy = min(220f, c.vy + 220f * dt)
            }
            c.x += c.vx * dt
            c.y += c.vy * dt

            if (dist < player.radius + 26f) {
                creditsEarnedRun += c.value
                addScore(c.value * 4)
                emit(GameEvent.CREDIT_PICKUP)
                it.remove()
            } else if (c.y > worldH + 100f || c.age > 12f) {
                it.remove()
            }
        }
    }

    // --- Collisions & Damage ---

    private fun checkCollisions() {
        // Player bullets vs enemies
        val bIt = bullets.iterator()
        while (bIt.hasNext()) {
            val b = bIt.next()
            if (!b.fromPlayer) continue
            var removeBullet = false
            for (i in enemies.indices) {
                val e = enemies[i]
                if (e.id == b.lastHitId) continue // already damaged this enemy; keep flying
                if (hypot(b.x - e.x, b.y - e.y) < b.radius + e.radius) {
                    spawnBurst(b.x, b.y, b.colorArgb, 5, 260f)
                    damageEnemy(e, rollCriticalDamage(b.damage, e.x, e.y), isEmp = false)
                    if (b.pierce > 0) {
                        // Railgun bolts punch through — keep flying with one less pierce charge.
                        b.pierce -= 1
                        b.lastHitId = e.id
                    } else {
                        removeBullet = true
                    }
                    break
                }
            }
            if (removeBullet) bIt.remove()
        }

        // Enemy bullets vs player
        val ebIt = bullets.iterator()
        while (ebIt.hasNext()) {
            val b = ebIt.next()
            if (b.fromPlayer) continue
            if (hypot(b.x - player.x, b.y - player.y) < b.radius + player.radius * 0.66f) {
                ebIt.remove()
                handlePlayerHit()
            }
        }

        // Enemies vs player
        val eCopy = ArrayList(enemies)
        for (e in eCopy) {
            if (!enemies.contains(e)) continue
            if (hypot(e.x - player.x, e.y - player.y) < e.radius * 0.80f + player.radius * 0.66f) {
                handlePlayerHit()
                if (e.type != EnemyType.BOSS && e.type != EnemyType.MINI_BOSS) {
                    damageEnemy(e, 14, isEmp = false)
                }
            }
        }

        // Power-ups vs player
        val pIt = powerUps.iterator()
        while (pIt.hasNext()) {
            val p = pIt.next()
            if (hypot(p.x - player.x, p.y - player.y) < p.radius + player.radius + 16f) {
                applyPowerUp(p.type, p.x, p.y)
                pIt.remove()
            }
        }
    }

    private fun damageEnemy(enemy: Enemy, amount: Int, isEmp: Boolean) {
        if (!enemies.contains(enemy)) return

        // Shielder enemies are briefly invulnerable to ordinary damage while shielded —
        // EMP blasts bypass the shield entirely.
        if (!isEmp && enemy.type == EnemyType.SHIELDER && enemy.shielded) {
            enemy.hitFlashTimer = 0.08f
            spawnBurst(enemy.x, enemy.y, GameConstants.COLOR_TEAL, 4, 150f)
            return
        }

        enemy.hp -= amount
        enemy.hitFlashTimer = 0.08f
        if (enemy.hp > 0) {
            if (!isEmp) emit(GameEvent.ENEMY_HIT)
            return
        }

        enemies.remove(enemy)
        laserBeams.removeAll { it.ownerId == enemy.id }
        destroyedCount++

        comboTimer = comboWindow()
        if (destroyedCount > 1) {
            combo = min(GameConstants.MAX_COMBO, combo + 1)
            if (combo > maxCombo) maxCombo = combo
            if (combo == 6 || combo == 9 || combo == GameConstants.MAX_COMBO) {
                addFloatingText(player.x, player.y - 148f, "KOMBO x$combo!", GameConstants.COLOR_AMBER, 1.3f)
            }
        }

        val earned = enemy.scoreValue * combo
        addScore(earned)

        // Drop credit orbs
        val orbCount = when (enemy.type) {
            EnemyType.BOSS -> 10
            EnemyType.MINI_BOSS -> 6
            EnemyType.TANK, EnemyType.SNIPER, EnemyType.MINELAYER -> 3
            EnemyType.BOMBER, EnemyType.SHIELDER -> 2
            else -> if (playRng.nextFloat() < 0.72f) 1 else 0
        }
        // KREDİ USTASI boosts every dropped orb value
        val creditBonus = 1f + loadout.level(UpgradeType.CREDIT) * 0.15f
        val perOrb = ((enemy.creditValue / max(1, orbCount)) *
            (dailyModifiers?.creditMult ?: 1) * creditBonus).toInt().coerceAtLeast(1)
        repeat(orbCount) {
            val ang = playRng.nextFloat() * (PI.toFloat() * 2f)
            val spd = 80f + playRng.nextFloat() * 140f
            creditOrbs.add(
                CreditOrb(
                    x = enemy.x,
                    y = enemy.y,
                    vx = cos(ang) * spd,
                    vy = sin(ang) * spd - 60f,
                    value = perOrb
                )
            )
        }

        // Charge EMP & Overdrive (ENERGY_CORE upgrade speeds both up)
        if (!isEmp) {
            val energyCoreMult = 1f + loadout.level(UpgradeType.ENERGY_CORE) * 0.12f
            val empGain = energyCoreMult * when (enemy.type) {
                EnemyType.BOSS -> 45f
                EnemyType.MINI_BOSS -> 28f
                EnemyType.TANK, EnemyType.SNIPER -> 13f
                else -> 6f
            }
            val wasEmpReady = player.empCharge >= GameConstants.EMP_MAX
            player.empCharge = min(GameConstants.EMP_MAX, player.empCharge + empGain)
            if (!wasEmpReady && player.empCharge >= GameConstants.EMP_MAX) {
                addFloatingText(player.x, player.y - 72f, "EMP HAZIR!", GameConstants.COLOR_CYAN, 1.15f)
            }

            if (player.overdriveTimer <= 0f) {
                val odGain = energyCoreMult * when (enemy.type) {
                    EnemyType.BOSS -> 40f
                    EnemyType.MINI_BOSS -> 24f
                    EnemyType.TANK, EnemyType.SNIPER -> 11f
                    else -> 5f
                }
                val wasOdReady = player.overdriveCharge >= GameConstants.OVERDRIVE_MAX
                player.overdriveCharge = min(GameConstants.OVERDRIVE_MAX, player.overdriveCharge + odGain)
                if (!wasOdReady && player.overdriveCharge >= GameConstants.OVERDRIVE_MAX) {
                    addFloatingText(player.x, player.y - 102f, "OVERDRIVE HAZIR!", GameConstants.COLOR_AMBER, 1.12f)
                }
            }
        }

        // Splitter splits into 2 fast scouts!
        if (enemy.type == EnemyType.SPLITTER) {
            for (side in listOf(-1f, 1f)) {
                enemies.add(
                    Enemy(
                        id = nextEnemyId++,
                        type = EnemyType.SCOUT,
                        x = (enemy.x + side * 34f).coerceIn(48f, GameConstants.WORLD_W - 48f),
                        y = enemy.y,
                        vx = side * 140f,
                        vy = 290f,
                        baseX = enemy.x,
                        radius = 24f,
                        hp = 1,
                        maxHp = 1,
                        scoreValue = 70,
                        creditValue = 4
                    )
                )
            }
        }

        val color = enemyColor(enemy.type)
        if (enemy.type == EnemyType.BOSS) {
            bossActive = false
            bossKillsThisRun++
            shakeIntensity = max(shakeIntensity, 36f)
            hitstopTimer = 0.08f
            ambientFlash = 0.55f
            spawnBurst(enemy.x, enemy.y, GameConstants.COLOR_MAGENTA, 56, 560f)
            spawnBurst(enemy.x, enemy.y, GameConstants.COLOR_AMBER, 38, 460f)
            spawnDebris(enemy.x, enemy.y, GameConstants.COLOR_MAGENTA, 26, 30f)
            shockwaves.add(Shockwave(enemy.x, enemy.y, 40f, 540f, 0.7f, 0.7f, GameConstants.COLOR_MAGENTA, 20f))
            addFloatingText(enemy.x, enemy.y, "+$earned", GameConstants.COLOR_AMBER, 1.6f)
            emit(GameEvent.BOSS_EXPLODE)

            spawnPowerUp(enemy.x - 50f, enemy.y, PowerUpType.REPAIR)
            spawnPowerUp(enemy.x + 50f, enemy.y, PowerUpType.TRIPLE)
            advanceWave()
        } else if (enemy.type == EnemyType.MINI_BOSS) {
            bossActive = false
            shakeIntensity = max(shakeIntensity, 24f)
            hitstopTimer = 0.05f
            spawnBurst(enemy.x, enemy.y, GameConstants.COLOR_VIOLET, 34, 420f)
            spawnDebris(enemy.x, enemy.y, GameConstants.COLOR_VIOLET, 14, 22f)
            shockwaves.add(Shockwave(enemy.x, enemy.y, 32f, 340f, 0.45f, 0.45f, GameConstants.COLOR_VIOLET, 12f))
            addFloatingText(enemy.x, enemy.y, "+$earned", GameConstants.COLOR_VIOLET, 1.35f)
            emit(GameEvent.ENEMY_EXPLODE)
            spawnPowerUp(enemy.x, enemy.y, PowerUpType.OVERDRIVE)
            waveKills += 4
            if (waveKills >= waveKillsTarget) advanceWave()
        } else {
            val burstCount = if (enemy.type == EnemyType.TANK || enemy.type == EnemyType.SNIPER) 24 else 14
            spawnBurst(enemy.x, enemy.y, color, burstCount, if (enemy.type == EnemyType.TANK) 390f else 290f)
            val heavyShip = enemy.type == EnemyType.TANK || enemy.type == EnemyType.SNIPER ||
                enemy.type == EnemyType.MINELAYER || enemy.type == EnemyType.BOMBER || enemy.type == EnemyType.SHIELDER
            spawnDebris(enemy.x, enemy.y, color, if (heavyShip) 10 else 6, enemy.radius * 0.34f)
            shockwaves.add(
                Shockwave(enemy.x, enemy.y, enemy.radius * 0.4f, enemy.radius * 2.4f, 0.28f, 0.28f, color, 6f)
            )
            shakeIntensity = max(shakeIntensity, if (enemy.type == EnemyType.TANK) 12f else 5.5f)
            val label = if (combo >= 3) "+$earned x$combo" else "+$earned"
            addFloatingText(
                enemy.x, enemy.y, label,
                if (combo >= 6) GameConstants.COLOR_AMBER else GameConstants.COLOR_WHITE,
                if (combo >= 6) 1.15f else 0.9f
            )
            emit(GameEvent.ENEMY_EXPLODE)

            val dropChance = when (enemy.type) {
                EnemyType.TANK, EnemyType.SNIPER, EnemyType.MINELAYER -> 0.40f
                EnemyType.BOMBER, EnemyType.SHIELDER -> 0.22f
                EnemyType.WEAVER -> 0.12f
                EnemyType.MINE -> 0f
                else -> 0.13f
            }
            if (playRng.nextFloat() < dropChance) {
                spawnRandomPowerUp(enemy.x, enemy.y)
            }

            waveKills++
            if (waveKills >= waveKillsTarget && !bossActive) {
                advanceWave()
            }
        }
    }

    internal fun advanceWave() {
        wave++
        waveKills = 0
        miniBossSpawnedThisWave = false
        waveKillsTarget = computeWaveTarget(wave)
        if (wave > bestWave) bestWave = wave

        if (mode == GameMode.BOSS_RUSH) {
            spawnBoss()
        } else if (wave % 5 != 0 || mode == GameMode.ENDLESS) {
            val sector = currentSector()
            showBanner("DALGA $wave", sector.name, 1.65f)
            emit(GameEvent.WAVE_START)
        }
    }

    private fun computeWaveTarget(w: Int): Int = 8 + w * 3

    private fun handlePlayerHit() {
        if (player.invulnerableTimer > 0f) return

        if (player.hasShield) {
            player.hasShield = false
            player.invulnerableTimer = 1.15f
            shakeIntensity = max(shakeIntensity, 16f)
            shockwaves.add(Shockwave(player.x, player.y, 30f, 210f, 0.36f, 0.36f, GameConstants.COLOR_EMERALD, 10f))
            spawnBurst(player.x, player.y, GameConstants.COLOR_EMERALD, 18, 320f)
            addFloatingText(player.x, player.y - 60f, "KALKAN KIRILDI", GameConstants.COLOR_EMERALD, 1.0f)
            emit(GameEvent.SHIELD_BREAK)
            return
        }

        player.lives -= 1
        combo = 1
        comboTimer = 0f
        player.invulnerableTimer = 1.85f
        shakeIntensity = max(shakeIntensity, 26f)
        hitstopTimer = 0.05f
        ambientFlash = 0.30f
        hitVignetteAlpha = 0.85f
        spawnBurst(player.x, player.y, GameConstants.COLOR_RED, 24, 360f)
        emit(GameEvent.PLAYER_HIT)

        if (player.lives <= 0) {
            endGameOver()
        }
    }

    /** Ends the run with the death explosion — shared by life exhaustion and Time Attack timeout. */
    private fun endGameOver() {
        player.lives = 0
        phase = GamePhase.GAME_OVER
        bannerText = null
        bannerSubtext = null
        bannerTimer = 0f
        player.overdriveTimer = 0f
        spawnBurst(player.x, player.y, GameConstants.COLOR_CYAN, 40, 500f)
        spawnBurst(player.x, player.y, GameConstants.COLOR_MAGENTA, 40, 440f)
        shockwaves.add(Shockwave(player.x, player.y, 20f, 460f, 0.65f, 0.65f, GameConstants.COLOR_RED, 18f))
        emit(GameEvent.GAME_OVER)
    }

    private fun spawnRandomPowerUp(x: Float, y: Float) {
        val roll = playRng.nextFloat()
        val type = when {
            roll < 0.18f -> PowerUpType.TRIPLE
            roll < 0.34f -> PowerUpType.RAPID
            roll < 0.50f -> PowerUpType.SHIELD
            roll < 0.62f -> PowerUpType.EMP_BOOST
            roll < 0.74f -> PowerUpType.OVERDRIVE
            roll < 0.88f -> PowerUpType.SCORE2X
            roll < 0.94f -> PowerUpType.MAGNET_PULSE
            else -> PowerUpType.REPAIR
        }
        spawnPowerUp(x, y, type)
    }

    private fun spawnPowerUp(x: Float, y: Float, type: PowerUpType) {
        powerUps.add(PowerUp(x.coerceIn(58f, GameConstants.WORLD_W - 58f), y, 185f, type = type))
    }

    private fun applyPowerUp(type: PowerUpType, x: Float, y: Float) {
        val (label, color) = when (type) {
            PowerUpType.TRIPLE -> {
                player.tripleShotTimer = GameConstants.TRIPLE_DURATION
                "ÜÇLÜ ATEŞ!" to GameConstants.COLOR_CYAN
            }
            PowerUpType.RAPID -> {
                player.rapidFireTimer = GameConstants.RAPID_DURATION
                "HIZLI ATEŞ!" to GameConstants.COLOR_AMBER
            }
            PowerUpType.SHIELD -> {
                player.hasShield = true
                "KALKAN!" to GameConstants.COLOR_EMERALD
            }
            PowerUpType.REPAIR -> {
                if (player.lives < player.maxLives) {
                    player.lives += 1
                    "+1 CAN!" to GameConstants.COLOR_MAGENTA
                } else {
                    creditsEarnedRun += 25
                    addScore(500)
                    "+500 BONUS!" to GameConstants.COLOR_MAGENTA
                }
            }
            PowerUpType.EMP_BOOST -> {
                player.empCharge = min(GameConstants.EMP_MAX, player.empCharge + 40f)
                "EMP +40%" to GameConstants.COLOR_VIOLET
            }
            PowerUpType.OVERDRIVE -> {
                activateOverdrive()
                "OVERDRIVE!" to GameConstants.COLOR_AMBER
            }
            PowerUpType.SCORE2X -> {
                player.scoreBoostTimer = GameConstants.SCORE_BOOST_DURATION
                "ÇİFT PUAN x2!" to GameConstants.COLOR_WHITE
            }
            PowerUpType.MAGNET_PULSE -> {
                creditOrbs.forEach { it.magnetized = true }
                spawnBurst(player.x, player.y, GameConstants.COLOR_ORANGE, 18, 320f)
                "MIKNATIS DARBESİ!" to GameConstants.COLOR_ORANGE
            }
        }
        addScore(120)
        spawnBurst(x, y, color, 16, 250f)
        addFloatingText(x, y - 24f, label, color, 1.12f)
        emit(GameEvent.POWER_UP)
    }

    private fun addScore(points: Int) {
        val multiplier = (dailyModifiers?.scoreMult ?: 1f) * (if (player.scoreBoostTimer > 0f) 2f else 1f)
        score += (points * multiplier).toInt()
        if (score > highScore) {
            highScore = score
            isNewRecord = true
        }
    }

    private fun showBanner(text: String, subtext: String?, duration: Float) {
        bannerText = text
        bannerSubtext = subtext
        bannerDuration = duration
        bannerTimer = duration
    }

    private fun emit(event: GameEvent) {
        if (pendingEvents.size < 40) pendingEvents.add(event)
    }

    private fun enemyColor(type: EnemyType): Long = when (type) {
        EnemyType.SCOUT -> GameConstants.COLOR_MAGENTA
        EnemyType.INTERCEPTOR -> GameConstants.COLOR_VIOLET
        EnemyType.TANK -> GameConstants.COLOR_AMBER
        EnemyType.ASTEROID -> GameConstants.COLOR_SLATE
        EnemyType.CHASER -> GameConstants.COLOR_RED
        EnemyType.SNIPER -> GameConstants.COLOR_CYAN
        EnemyType.SPLITTER -> GameConstants.COLOR_EMERALD
        EnemyType.WEAVER -> GameConstants.COLOR_ORANGE
        EnemyType.MINELAYER -> GameConstants.COLOR_AMBER
        EnemyType.MINE -> GameConstants.COLOR_RED
        EnemyType.BOMBER -> GameConstants.COLOR_ORANGE
        EnemyType.SHIELDER -> GameConstants.COLOR_TEAL
        EnemyType.MINI_BOSS -> GameConstants.COLOR_VIOLET
        EnemyType.BOSS -> GameConstants.COLOR_RED
    }

    private fun spawnBurst(x: Float, y: Float, color: Long, count: Int, maxSpeed: Float) {
        if (particles.size > 290) return
        for (i in 0 until count) {
            val angle = atmosRng.nextFloat() * (PI.toFloat() * 2f)
            val spd = (0.25f + atmosRng.nextFloat() * 0.75f) * maxSpeed
            val life = 0.28f + atmosRng.nextFloat() * 0.36f
            particles.add(
                Particle(x, y, cos(angle) * spd, sin(angle) * spd, 4f + atmosRng.nextFloat() * 8.5f, color, life, life)
            )
        }
    }

    /** KRİTİK SİSTEM: rolls a 2x critical hit for player weapons (playRng — gameplay-affecting). */
    private fun rollCriticalDamage(baseDamage: Int, targetX: Float, targetY: Float): Int {
        val chance = 0.04f * loadout.level(UpgradeType.CRITICAL)
        if (chance > 0f && playRng.nextFloat() < chance) {
            addFloatingText(targetX, targetY - 42f, "KRİTİK!", GameConstants.COLOR_RED, 1.1f)
            spawnBurst(targetX, targetY, GameConstants.COLOR_RED, 6, 320f)
            return baseDamage * 2
        }
        return baseDamage
    }

    /** Flings glowing hull shards from a destroyed ship — pure visual juice (atmosRng only). */
    private fun spawnDebris(x: Float, y: Float, colorArgb: Long, count: Int, sizeBase: Float) {
        if (debris.size > 90) return
        repeat(count) {
            val ang = atmosRng.nextFloat() * (PI.toFloat() * 2f)
            val spd = 130f + atmosRng.nextFloat() * 340f
            val life = 0.55f + atmosRng.nextFloat() * 0.6f
            debris.add(
                Debris(
                    x = x,
                    y = y,
                    vx = cos(ang) * spd,
                    vy = sin(ang) * spd - 50f,
                    rotation = atmosRng.nextFloat() * 360f,
                    rotationSpeed = (atmosRng.nextFloat() - 0.5f) * 760f,
                    size = sizeBase * (0.55f + atmosRng.nextFloat() * 0.75f),
                    colorArgb = if (atmosRng.nextFloat() < 0.35f) GameConstants.COLOR_WHITE else colorArgb,
                    life = life,
                    maxLife = life
                )
            )
        }
    }

    private fun addFloatingText(x: Float, y: Float, text: String, color: Long, scale: Float) {
        if (floatingTexts.size > 22) floatingTexts.removeAt(0)
        floatingTexts.add(
            FloatingText(x.coerceIn(115f, GameConstants.WORLD_W - 115f), y, -125f, text, color, 0.85f, 0.85f, scale)
        )
    }

    // --- Atmosphere ---

    private fun populateAtmosphere() {
        stars.clear()
        val palette = longArrayOf(0xFFFFFFFFL, 0xFF00F0FFL, 0xFFA855F7L, 0xFFFF2E93L, 0xFFFACC15L)
        repeat(82) { idx ->
            val layer = idx % 3
            val speed = when (layer) {
                0 -> 65f + atmosRng.nextFloat() * 55f
                1 -> 165f + atmosRng.nextFloat() * 90f
                else -> 340f + atmosRng.nextFloat() * 140f
            }
            val size = when (layer) {
                0 -> 1.8f + atmosRng.nextFloat() * 1.4f
                1 -> 2.8f + atmosRng.nextFloat() * 1.6f
                else -> 3.8f + atmosRng.nextFloat() * 1.8f
            }
            val alpha = when (layer) {
                0 -> 0.28f + atmosRng.nextFloat() * 0.22f
                1 -> 0.50f + atmosRng.nextFloat() * 0.22f
                else -> 0.72f + atmosRng.nextFloat() * 0.25f
            }
            val color = if (atmosRng.nextFloat() < 0.68f) palette[0] else palette[1 + atmosRng.nextInt(4)]
            stars.add(Star(atmosRng.nextFloat() * GameConstants.WORLD_W, atmosRng.nextFloat() * worldH, speed, size, alpha, color))
        }

        nebulas.clear()
        repeat(6) { idx ->
            nebulas.add(
                NebulaCloud(
                    x = atmosRng.nextFloat() * GameConstants.WORLD_W,
                    y = atmosRng.nextFloat() * worldH,
                    radius = 240f + atmosRng.nextFloat() * 240f,
                    speed = 32f + atmosRng.nextFloat() * 34f,
                    isPrimary = idx % 2 == 0,
                    alpha = 0.28f + atmosRng.nextFloat() * 0.20f
                )
            )
        }

        speedLines.clear()
        repeat(18) {
            speedLines.add(
                SpeedLine(
                    x = atmosRng.nextFloat() * GameConstants.WORLD_W,
                    y = atmosRng.nextFloat() * worldH,
                    length = 90f + atmosRng.nextFloat() * 140f,
                    speed = 950f + atmosRng.nextFloat() * 650f,
                    alpha = 0.14f + atmosRng.nextFloat() * 0.22f
                )
            )
        }
    }

    private fun updateAtmosphere(dt: Float, multiplier: Float, overdrive: Boolean) {
        for (s in stars) {
            s.y += s.speed * multiplier * dt
            if (s.y > worldH + 20f) { s.y = -20f; s.x = atmosRng.nextFloat() * GameConstants.WORLD_W }
        }
        for (n in nebulas) {
            n.y += n.speed * multiplier * dt
            if (n.y > worldH + n.radius) { n.y = -n.radius; n.x = atmosRng.nextFloat() * GameConstants.WORLD_W }
        }
        val lineMult = if (overdrive) 1.85f else multiplier
        for (sl in speedLines) {
            sl.y += sl.speed * lineMult * dt
            if (sl.y > worldH + sl.length) {
                sl.y = -sl.length
                sl.x = atmosRng.nextFloat() * GameConstants.WORLD_W
            }
        }

        // Occasional background comets streaking across the star field
        if (comets.size < 3 && atmosRng.nextFloat() < 0.005f) {
            val fromLeft = atmosRng.nextBoolean()
            val dir = if (fromLeft) 1f else -1f
            val life = 1.6f + atmosRng.nextFloat() * 1.4f
            comets.add(
                Comet(
                    x = if (fromLeft) -70f else GameConstants.WORLD_W + 70f,
                    y = atmosRng.nextFloat() * worldH * 0.55f,
                    vx = dir * (430f + atmosRng.nextFloat() * 280f),
                    vy = 150f + atmosRng.nextFloat() * 170f,
                    life = life,
                    maxLife = life,
                    colorArgb = GameConstants.COLOR_WHITE
                )
            )
        }
        val cometIt = comets.iterator()
        while (cometIt.hasNext()) {
            val c = cometIt.next()
            c.x += c.vx * dt
            c.y += c.vy * dt
            c.life -= dt
            if (c.life <= 0f) cometIt.remove()
        }
    }

    private fun updateParticles(dt: Float) {
        val it = particles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.x += p.vx * dt
            p.y += p.vy * dt
            val damping = Math.pow(p.drag.toDouble(), (dt * 60f).toDouble()).toFloat()
            p.vx *= damping
            p.vy *= damping
            p.life -= dt
            if (p.life <= 0f) it.remove()
        }

        // Spinning hull debris slows down and sinks, fading out
        val dIt = debris.iterator()
        while (dIt.hasNext()) {
            val d = dIt.next()
            d.x += d.vx * dt
            d.y += d.vy * dt
            val damping = Math.pow(d.drag.toDouble(), (dt * 60f).toDouble()).toFloat()
            d.vx *= damping
            d.vy *= damping
            d.vy += 65f * dt
            d.rotation += d.rotationSpeed * dt
            d.life -= dt
            if (d.life <= 0f) dIt.remove()
        }
    }

    private fun updateShockwaves(dt: Float) {
        val it = shockwaves.iterator()
        while (it.hasNext()) {
            val s = it.next()
            s.life -= dt
            val progress = 1f - (s.life / s.maxLife).coerceIn(0f, 1f)
            val eased = 1f - (1f - progress) * (1f - progress)
            s.radius = eased * s.maxRadius
            if (s.life <= 0f) it.remove()
        }
    }

    private fun updateFloatingTexts(dt: Float) {
        val it = floatingTexts.iterator()
        while (it.hasNext()) {
            val f = it.next()
            f.y += f.vy * dt
            f.life -= dt
            if (f.life <= 0f) it.remove()
        }
    }

    private fun updateShake(dt: Float) {
        if (shakeIntensity > 0.2f) {
            shakeX = (atmosRng.nextFloat() - 0.5f) * 2f * shakeIntensity
            shakeY = (atmosRng.nextFloat() - 0.5f) * 2f * shakeIntensity
            shakeIntensity *= Math.pow(0.04, dt.toDouble()).toFloat()
        } else {
            shakeIntensity = 0f
            shakeX = 0f
            shakeY = 0f
        }
    }

    private fun resetPlayerPosition() {
        player.x = GameConstants.WORLD_W / 2f
        player.y = worldH * 0.78f
        player.targetX = player.x
        player.targetY = player.y
    }

    private fun minPlayerY(): Float = worldH * 0.20f
    private fun maxPlayerY(): Float = worldH - 135f
}
