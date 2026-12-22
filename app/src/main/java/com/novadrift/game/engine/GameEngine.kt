package com.novadrift.game.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure Kotlin arcade shooter simulation running on a normalized coordinate space
 * (width = [GameConstants.WORLD_W], height = dynamic aspect ratio).
 */
class GameEngine(
    private val random: Random = Random.Default,
    initialHighScore: Int = 0,
    initialBestWave: Int = 1
) {
    var worldH: Float = GameConstants.DEFAULT_WORLD_H
        private set

    var phase: GamePhase = GamePhase.MENU
        private set

    val player = Player()
    val stars = ArrayList<Star>(80)
    val bullets = ArrayList<Bullet>(160)
    val enemies = ArrayList<Enemy>(48)
    val powerUps = ArrayList<PowerUp>(16)
    val particles = ArrayList<Particle>(260)
    val shockwaves = ArrayList<Shockwave>(16)
    val floatingTexts = ArrayList<FloatingText>(24)

    var score: Int = 0
        private set
    var highScore: Int = initialHighScore
        private set
    var isNewRecord: Boolean = false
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

    var bannerText: String? = null
        private set
    var bannerTimer: Float = 0f
        private set
    private var bannerDuration: Float = 1.6f

    private var hitstopTimer: Float = 0f
    private var spawnTimer: Float = 0.6f
    private var waveKillsTarget: Int = 10
    private var waveKills: Int = 0
    private var bossActive: Boolean = false
    private var nextEnemyId: Long = 1L
    private var ambientFlash: Float = 0f
    var flashAlpha: Float
        get() = ambientFlash
        private set(value) { ambientFlash = value }

    private val pendingEvents = ArrayList<GameEvent>(16)

    init {
        populateStars()
        resetPlayerPosition()
    }

    fun setWorldHeight(height: Float) {
        val clamped = height.coerceIn(1350f, 2400f)
        if (abs(clamped - worldH) > 1f) {
            worldH = clamped
            if (phase == GamePhase.MENU) {
                resetPlayerPosition()
            } else {
                player.y = player.y.coerceIn(minPlayerY(), maxPlayerY())
                player.targetY = player.targetY.coerceIn(minPlayerY(), maxPlayerY())
            }
            populateStars()
        }
    }

    fun startNewGame() {
        bullets.clear()
        enemies.clear()
        powerUps.clear()
        particles.clear()
        shockwaves.clear()
        floatingTexts.clear()
        pendingEvents.clear()

        score = 0
        isNewRecord = false
        wave = 1
        combo = 1
        maxCombo = 1
        comboTimer = 0f
        destroyedCount = 0
        waveKills = 0
        waveKillsTarget = computeWaveTarget(1)
        bossActive = false
        spawnTimer = 0.65f
        shakeIntensity = 0f
        shakeX = 0f
        shakeY = 0f
        hitstopTimer = 0f
        ambientFlash = 0f

        player.lives = GameConstants.START_LIVES
        player.hasShield = false
        player.invulnerableTimer = 1.2f
        player.fireCooldown = 0.1f
        player.tripleShotTimer = 0f
        player.rapidFireTimer = 0f
        player.empCharge = 50f
        player.vx = 0f
        player.tilt = 0f
        resetPlayerPosition()

        phase = GamePhase.PLAYING
        showBanner("DALGA 1", 1.5f)
        emit(GameEvent.WAVE_START)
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
        enemies.clear()
        powerUps.clear()
        particles.clear()
        shockwaves.clear()
        floatingTexts.clear()
        bannerText = null
        bannerTimer = 0f
        bossActive = false
        ambientFlash = 0f
        shakeIntensity = 0f
        shakeX = 0f
        shakeY = 0f
        resetPlayerPosition()
        phase = GamePhase.MENU
    }

    fun updateHighScore(savedHighScore: Int, savedBestWave: Int) {
        highScore = max(highScore, savedHighScore)
        bestWave = max(bestWave, savedBestWave)
    }

    fun movePlayerBy(dx: Float, dy: Float) {
        if (phase != GamePhase.PLAYING) return
        player.targetX = (player.targetX + dx).coerceIn(48f, GameConstants.WORLD_W - 48f)
        player.targetY = (player.targetY + dy).coerceIn(minPlayerY(), maxPlayerY())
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
        shakeIntensity = max(shakeIntensity, 26f)
        ambientFlash = 0.45f
        shockwaves.add(
            Shockwave(
                x = player.x,
                y = player.y,
                radius = 30f,
                maxRadius = hypot(GameConstants.WORLD_W, worldH) * 0.85f,
                life = 0.58f,
                maxLife = 0.58f,
                colorArgb = GameConstants.COLOR_CYAN,
                strokeWidth = 20f
            )
        )
        shockwaves.add(
            Shockwave(
                x = player.x,
                y = player.y,
                radius = 10f,
                maxRadius = 620f,
                life = 0.42f,
                maxLife = 0.42f,
                colorArgb = GameConstants.COLOR_VIOLET,
                strokeWidth = 10f
            )
        )

        // Convert every enemy bullet into bonus sparks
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
            addScore(clearedBullets * 15)
        }

        // Damage all enemies on screen
        val copy = ArrayList(enemies)
        for (enemy in copy) {
            val dmg = if (enemy.type == EnemyType.BOSS) 12 else 10
            damageEnemy(enemy, dmg, isEmp = true)
        }

        addFloatingText(player.x, player.y - 80f, "EMP PATLAMASI!", GameConstants.COLOR_CYAN, 1.35f)
        emit(GameEvent.EMP_BLAST)
        return true
    }

    fun drainEvents(): List<GameEvent> {
        if (pendingEvents.isEmpty()) return emptyList()
        val out = ArrayList(pendingEvents)
        pendingEvents.clear()
        return out
    }

    fun step(rawDt: Float) {
        val dt = rawDt.coerceIn(0f, 0.05f)
        worldTime += dt

        // Background always feels alive (even on menu/game over)
        val scrollMultiplier = when (phase) {
            GamePhase.PLAYING -> 1f + min(wave - 1, 10) * 0.08f
            GamePhase.PAUSED -> 0f
            GamePhase.MENU -> 0.55f
            GamePhase.GAME_OVER -> 0.25f
        }
        updateStars(dt, scrollMultiplier)
        gridOffset = (gridOffset + dt * 210f * scrollMultiplier) % 120f

        if (phase == GamePhase.PAUSED) return

        updateShake(dt)
        if (ambientFlash > 0f) {
            ambientFlash = max(0f, ambientFlash - dt * 1.4f)
        }
        updateParticles(dt)
        updateShockwaves(dt)
        updateFloatingTexts(dt)

        if (phase == GamePhase.MENU) {
            // Gentle idle hover
            player.thrusterPhase += dt * 22f
            player.x = GameConstants.WORLD_W / 2f + sin(worldTime * 1.1f) * 140f
            player.y = worldH * 0.72f + cos(worldTime * 1.7f) * 26f
            player.tilt = (cos(worldTime * 1.1f) * 0.45f).coerceIn(-1f, 1f)
            return
        }

        if (phase == GamePhase.GAME_OVER) {
            return
        }

        // Brief impact hitstop keeps explosions punchy
        if (hitstopTimer > 0f) {
            hitstopTimer = max(0f, hitstopTimer - dt)
            return
        }

        if (bannerTimer > 0f) {
            bannerTimer = max(0f, bannerTimer - dt)
            if (bannerTimer <= 0f) bannerText = null
        }

        updatePlayer(dt)
        updateCombo(dt)
        updateSpawner(dt)
        updateBullets(dt)
        updateEnemies(dt)
        updatePowerUps(dt)
        checkCollisions()
    }

    fun getHudSnapshot(): HudSnapshot {
        val boss = enemies.firstOrNull { it.type == EnemyType.BOSS }
        val bannerAlpha = if (bannerTimer > 0f && bannerDuration > 0f) {
            val t = bannerTimer / bannerDuration
            when {
                t > 0.8f -> (1f - t) / 0.2f
                t < 0.25f -> t / 0.25f
                else -> 1f
            }.coerceIn(0f, 1f)
        } else {
            0f
        }
        return HudSnapshot(
            phase = phase,
            score = score,
            highScore = highScore,
            isNewRecord = isNewRecord,
            wave = wave,
            bestWave = bestWave,
            lives = player.lives,
            maxLives = player.maxLives,
            hasShield = player.hasShield,
            combo = combo,
            maxCombo = maxCombo,
            comboProgress = (comboTimer / GameConstants.COMBO_WINDOW).coerceIn(0f, 1f),
            empCharge = player.empCharge.coerceIn(0f, GameConstants.EMP_MAX),
            tripleShotProgress = (player.tripleShotTimer / GameConstants.TRIPLE_DURATION).coerceIn(0f, 1f),
            rapidFireProgress = (player.rapidFireTimer / GameConstants.RAPID_DURATION).coerceIn(0f, 1f),
            destroyedCount = destroyedCount,
            bossHpProgress = boss?.let { (it.hp.toFloat() / it.maxHp.toFloat()).coerceIn(0f, 1f) },
            bannerText = bannerText,
            bannerAlpha = bannerAlpha
        )
    }

    // --- Internal helpers ---

    private fun updatePlayer(dt: Float) {
        val prevX = player.x
        val followRate = 1f - kotlin.math.exp(-18f * dt)
        player.x += (player.targetX - player.x) * followRate
        player.y += (player.targetY - player.y) * followRate
        player.x = player.x.coerceIn(48f, GameConstants.WORLD_W - 48f)
        player.y = player.y.coerceIn(minPlayerY(), maxPlayerY())

        player.vx = if (dt > 0.0001f) (player.x - prevX) / dt else 0f
        val targetTilt = (player.vx / 1400f).coerceIn(-1f, 1f)
        player.tilt += (targetTilt - player.tilt) * min(1f, dt * 14f)
        player.thrusterPhase += dt * (24f + if (player.rapidFireTimer > 0f) 10f else 0f)

        if (player.invulnerableTimer > 0f) {
            player.invulnerableTimer = max(0f, player.invulnerableTimer - dt)
        }
        if (player.tripleShotTimer > 0f) {
            player.tripleShotTimer = max(0f, player.tripleShotTimer - dt)
        }
        if (player.rapidFireTimer > 0f) {
            player.rapidFireTimer = max(0f, player.rapidFireTimer - dt)
        }

        // Auto-fire lasers
        player.fireCooldown -= dt
        if (player.fireCooldown <= 0f) {
            val baseInterval = 0.165f
            player.fireCooldown = if (player.rapidFireTimer > 0f) baseInterval * 0.56f else baseInterval
            firePlayerWeapon()
        }
    }

    private fun firePlayerWeapon() {
        val bulletSpeed = -1380f
        val muzzleY = player.y - 38f
        if (player.tripleShotTimer > 0f) {
            bullets.add(
                Bullet(player.x, muzzleY, 0f, bulletSpeed, 10f, 1, true, GameConstants.COLOR_CYAN)
            )
            bullets.add(
                Bullet(player.x - 20f, muzzleY + 10f, -210f, bulletSpeed * 0.96f, 9f, 1, true, GameConstants.COLOR_VIOLET)
            )
            bullets.add(
                Bullet(player.x + 20f, muzzleY + 10f, 210f, bulletSpeed * 0.96f, 9f, 1, true, GameConstants.COLOR_VIOLET)
            )
        } else if (player.rapidFireTimer > 0f) {
            bullets.add(
                Bullet(player.x - 14f, muzzleY + 4f, 0f, bulletSpeed * 1.12f, 9f, 1, true, GameConstants.COLOR_AMBER)
            )
            bullets.add(
                Bullet(player.x + 14f, muzzleY + 4f, 0f, bulletSpeed * 1.12f, 9f, 1, true, GameConstants.COLOR_AMBER)
            )
        } else {
            bullets.add(
                Bullet(player.x - 13f, muzzleY + 6f, 0f, bulletSpeed, 8f, 1, true, GameConstants.COLOR_CYAN)
            )
            bullets.add(
                Bullet(player.x + 13f, muzzleY + 6f, 0f, bulletSpeed, 8f, 1, true, GameConstants.COLOR_CYAN)
            )
        }
        emit(GameEvent.LASER_SHOT)
    }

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

        // Check if it's boss wave
        if (wave % 5 == 0 && enemies.none { it.type == EnemyType.BOSS }) {
            spawnBoss()
            return
        }

        spawnTimer -= dt
        if (spawnTimer <= 0f) {
            spawnWaveEntity()
            val baseInterval = (0.98f - wave * 0.055f).coerceAtLeast(0.32f)
            spawnTimer = baseInterval * (0.78f + random.nextFloat() * 0.44f)
        }
    }

    private fun spawnWaveEntity() {
        val margin = 78f
        val x = margin + random.nextFloat() * (GameConstants.WORLD_W - margin * 2f)
        val roll = random.nextFloat()
        val speedScale = 1f + min(wave - 1, 14) * 0.055f

        val enemy = when {
            wave >= 3 && roll < 0.17f -> {
                val hp = 4 + wave / 2
                Enemy(
                    id = nextEnemyId++,
                    type = EnemyType.TANK,
                    x = x,
                    y = -75f,
                    vx = (random.nextFloat() - 0.5f) * 40f,
                    vy = 135f * speedScale,
                    baseX = x,
                    radius = 52f,
                    hp = hp,
                    maxHp = hp,
                    scoreValue = 260,
                    fireTimer = 1.4f + random.nextFloat() * 0.8f
                )
            }
            wave >= 2 && roll < 0.43f -> {
                val hp = 2 + (wave / 6)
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
                    scoreValue = 160,
                    fireTimer = 1.2f + random.nextFloat() * 1.1f,
                    phaseOffset = random.nextFloat() * (PI.toFloat() * 2f)
                )
            }
            roll < 0.62f -> {
                val size = 34f + random.nextFloat() * 16f
                val hp = if (size > 44f) 3 else 2
                Enemy(
                    id = nextEnemyId++,
                    type = EnemyType.ASTEROID,
                    x = x,
                    y = -65f,
                    vx = (random.nextFloat() - 0.5f) * 90f,
                    vy = (190f + random.nextFloat() * 90f) * speedScale,
                    baseX = x,
                    radius = size,
                    hp = hp,
                    maxHp = hp,
                    scoreValue = 110,
                    rotation = random.nextFloat() * 360f,
                    rotationSpeed = (random.nextFloat() - 0.5f) * 180f
                )
            }
            else -> {
                Enemy(
                    id = nextEnemyId++,
                    type = EnemyType.SCOUT,
                    x = x,
                    y = -48f,
                    vx = (random.nextFloat() - 0.5f) * 55f,
                    vy = (280f + random.nextFloat() * 65f) * speedScale,
                    baseX = x,
                    radius = 30f,
                    hp = 1,
                    maxHp = 1,
                    scoreValue = 100,
                    fireTimer = 1.5f + random.nextFloat() * 1.5f
                )
            }
        }
        enemies.add(enemy)
    }

    private fun spawnBoss() {
        bossActive = true
        val bossHp = 28 + wave * 8
        enemies.add(
            Enemy(
                id = nextEnemyId++,
                type = EnemyType.BOSS,
                x = GameConstants.WORLD_W / 2f,
                y = -130f,
                vx = 185f,
                vy = 160f,
                baseX = GameConstants.WORLD_W / 2f,
                radius = 88f,
                hp = bossHp,
                maxHp = bossHp,
                scoreValue = 1500 + wave * 250,
                fireTimer = 1.4f
            )
        )
        showBanner("BOSS GELİYOR!", 2.0f)
        emit(GameEvent.BOSS_ALERT)
    }

    private fun updateBullets(dt: Float) {
        val it = bullets.iterator()
        while (it.hasNext()) {
            val b = it.next()
            b.x += b.vx * dt
            b.y += b.vy * dt
            b.life -= dt
            if (b.life <= 0f || b.y < -80f || b.y > worldH + 80f || b.x < -80f || b.x > GameConstants.WORLD_W + 80f) {
                it.remove()
            }
        }
    }

    private fun updateEnemies(dt: Float) {
        val it = enemies.iterator()
        while (it.hasNext()) {
            val e = it.next()
            e.age += dt
            if (e.hitFlashTimer > 0f) {
                e.hitFlashTimer = max(0f, e.hitFlashTimer - dt)
            }

            when (e.type) {
                EnemyType.SCOUT -> {
                    e.x += e.vx * dt
                    e.y += e.vy * dt
                    if (e.x < 44f || e.x > GameConstants.WORLD_W - 44f) e.vx = -e.vx
                    if (wave >= 2) {
                        e.fireTimer -= dt
                        if (e.fireTimer <= 0f && e.y > 100f && e.y < worldH * 0.55f) {
                            e.fireTimer = (2.8f - wave * 0.08f).coerceAtLeast(1.4f)
                            fireAimedEnemyBullet(e.x, e.y + 24f, 440f + wave * 12f, GameConstants.COLOR_MAGENTA)
                        }
                    }
                }
                EnemyType.INTERCEPTOR -> {
                    e.y += e.vy * dt
                    e.x = (e.baseX + sin(e.age * 3.1f + e.phaseOffset) * 140f)
                        .coerceIn(48f, GameConstants.WORLD_W - 48f)
                    e.fireTimer -= dt
                    if (e.fireTimer <= 0f && e.y > 90f && e.y < worldH * 0.62f) {
                        e.fireTimer = 1.85f
                        bullets.add(
                            Bullet(e.x, e.y + 30f, 0f, 520f + wave * 16f, 11f, 1, false, GameConstants.COLOR_VIOLET)
                        )
                    }
                }
                EnemyType.TANK -> {
                    e.x += e.vx * dt
                    e.y += e.vy * dt
                    if (e.x < 68f || e.x > GameConstants.WORLD_W - 68f) e.vx = -e.vx
                    e.fireTimer -= dt
                    if (e.fireTimer <= 0f && e.y > 80f && e.y < worldH * 0.52f) {
                        e.fireTimer = 2.0f
                        val spd = 420f + wave * 10f
                        bullets.add(Bullet(e.x, e.y + 42f, 0f, spd, 12f, 1, false, GameConstants.COLOR_AMBER))
                        bullets.add(Bullet(e.x - 16f, e.y + 38f, -155f, spd * 0.92f, 11f, 1, false, GameConstants.COLOR_AMBER))
                        bullets.add(Bullet(e.x + 16f, e.y + 38f, 155f, spd * 0.92f, 11f, 1, false, GameConstants.COLOR_AMBER))
                    }
                }
                EnemyType.ASTEROID -> {
                    e.x += e.vx * dt
                    e.y += e.vy * dt
                    e.rotation += e.rotationSpeed * dt
                    if (e.x < 42f || e.x > GameConstants.WORLD_W - 42f) e.vx = -e.vx
                }
                EnemyType.BOSS -> {
                    val targetY = 300f
                    if (e.y < targetY) {
                        e.y += e.vy * dt
                    } else {
                        e.x += e.vx * dt
                        if (e.x < 130f) {
                            e.x = 130f
                            e.vx = abs(e.vx)
                        } else if (e.x > GameConstants.WORLD_W - 130f) {
                            e.x = GameConstants.WORLD_W - 130f
                            e.vx = -abs(e.vx)
                        }
                        e.y = targetY + sin(e.age * 1.4f) * 28f
                    }
                    e.rotation += dt * 52f
                    e.patternTimer += dt
                    e.fireTimer -= dt
                    if (e.fireTimer <= 0f && e.y >= targetY - 40f) {
                        val enraged = e.hp < e.maxHp * 0.45f
                        e.fireTimer = if (enraged) 0.78f else 1.05f
                        if ((e.patternTimer.toInt() % 3) == 0) {
                            // Radial neon ring
                            val count = if (enraged) 10 else 8
                            val angleStep = (PI * 2.0 / count).toFloat()
                            val startAngle = e.age * 0.8f
                            for (i in 0 until count) {
                                val a = startAngle + i * angleStep
                                bullets.add(
                                    Bullet(
                                        x = e.x + cos(a) * 40f,
                                        y = e.y + sin(a) * 40f,
                                        vx = cos(a) * 340f,
                                        vy = sin(a) * 340f,
                                        radius = 12f,
                                        damage = 1,
                                        fromPlayer = false,
                                        colorArgb = GameConstants.COLOR_MAGENTA
                                    )
                                )
                            }
                        } else {
                            // Aimed twin volley
                            fireAimedEnemyBullet(e.x - 36f, e.y + 48f, 470f, GameConstants.COLOR_AMBER)
                            fireAimedEnemyBullet(e.x + 36f, e.y + 48f, 470f, GameConstants.COLOR_AMBER)
                        }
                    }
                }
            }

            if (e.type != EnemyType.BOSS && e.y > worldH + 110f) {
                it.remove()
            }
        }
    }

    private fun fireAimedEnemyBullet(sx: Float, sy: Float, speed: Float, color: Long) {
        val dx = player.x - sx
        val dy = player.y - sy
        val dist = max(1f, hypot(dx, dy))
        bullets.add(
            Bullet(
                x = sx,
                y = sy,
                vx = (dx / dist) * speed,
                vy = (dy / dist) * speed,
                radius = 11f,
                damage = 1,
                fromPlayer = false,
                colorArgb = color
            )
        )
    }

    private fun updatePowerUps(dt: Float) {
        val it = powerUps.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.age += dt
            p.y += p.vy * dt
            if (p.y > worldH + 90f) {
                it.remove()
            }
        }
    }

    private fun checkCollisions() {
        // 1. Player bullets vs enemies
        val bIt = bullets.iterator()
        while (bIt.hasNext()) {
            val b = bIt.next()
            if (!b.fromPlayer) continue
            var hit = false
            for (i in enemies.indices) {
                val e = enemies[i]
                val dist = hypot(b.x - e.x, b.y - e.y)
                if (dist < b.radius + e.radius) {
                    hit = true
                    spawnBurst(b.x, b.y, b.colorArgb, 3, 180f)
                    damageEnemy(e, b.damage, isEmp = false)
                    break
                }
            }
            if (hit) bIt.remove()
        }

        // 2. Enemy bullets vs player
        val ebIt = bullets.iterator()
        while (ebIt.hasNext()) {
            val b = ebIt.next()
            if (b.fromPlayer) continue
            val dist = hypot(b.x - player.x, b.y - player.y)
            if (dist < b.radius + player.radius * 0.68f) {
                ebIt.remove()
                handlePlayerHit()
            }
        }

        // 3. Enemies vs player
        val eCopy = ArrayList(enemies)
        for (e in eCopy) {
            if (!enemies.contains(e)) continue
            val dist = hypot(e.x - player.x, e.y - player.y)
            if (dist < e.radius * 0.82f + player.radius * 0.68f) {
                handlePlayerHit()
                if (e.type != EnemyType.BOSS) {
                    damageEnemy(e, 10, isEmp = false)
                }
            }
        }

        // 4. Power-ups vs player
        val pIt = powerUps.iterator()
        while (pIt.hasNext()) {
            val p = pIt.next()
            val dist = hypot(p.x - player.x, p.y - player.y)
            if (dist < p.radius + player.radius + 14f) {
                applyPowerUp(p.type, p.x, p.y)
                pIt.remove()
            }
        }
    }

    private fun damageEnemy(enemy: Enemy, amount: Int, isEmp: Boolean) {
        if (!enemies.contains(enemy)) return
        enemy.hp -= amount
        enemy.hitFlashTimer = 0.08f
        if (enemy.hp > 0) {
            if (!isEmp) emit(GameEvent.ENEMY_HIT)
            return
        }

        enemies.remove(enemy)
        destroyedCount++

        comboTimer = GameConstants.COMBO_WINDOW
        if (destroyedCount > 1) {
            combo = min(GameConstants.MAX_COMBO, combo + 1)
            if (combo > maxCombo) maxCombo = combo
        }

        val earned = enemy.scoreValue * combo
        addScore(earned)

        val empGain = when (enemy.type) {
            EnemyType.BOSS -> 45f
            EnemyType.TANK -> 14f
            EnemyType.INTERCEPTOR -> 9f
            else -> 6f
        }
        val wasEmpReady = player.empCharge >= GameConstants.EMP_MAX
        if (!isEmp) {
            player.empCharge = min(GameConstants.EMP_MAX, player.empCharge + empGain)
            if (!wasEmpReady && player.empCharge >= GameConstants.EMP_MAX) {
                addFloatingText(player.x, player.y - 72f, "EMP HAZIR!", GameConstants.COLOR_CYAN, 1.15f)
            }
        }

        val color = enemyColor(enemy.type)
        if (enemy.type == EnemyType.BOSS) {
            bossActive = false
            shakeIntensity = max(shakeIntensity, 32f)
            hitstopTimer = 0.07f
            ambientFlash = 0.5f
            spawnBurst(enemy.x, enemy.y, GameConstants.COLOR_MAGENTA, 48, 520f)
            spawnBurst(enemy.x, enemy.y, GameConstants.COLOR_AMBER, 32, 420f)
            shockwaves.add(
                Shockwave(enemy.x, enemy.y, 40f, 480f, 0.65f, 0.65f, GameConstants.COLOR_MAGENTA, 18f)
            )
            addFloatingText(enemy.x, enemy.y, "+$earned", GameConstants.COLOR_AMBER, 1.55f)
            emit(GameEvent.BOSS_EXPLODE)

            // Reward boss kill with 2 pickups
            spawnPowerUp(enemy.x - 45f, enemy.y, PowerUpType.REPAIR)
            spawnPowerUp(enemy.x + 45f, enemy.y, PowerUpType.TRIPLE)
            advanceWave()
        } else {
            val burstCount = if (enemy.type == EnemyType.TANK) 22 else 13
            spawnBurst(enemy.x, enemy.y, color, burstCount, if (enemy.type == EnemyType.TANK) 380f else 280f)
            shockwaves.add(
                Shockwave(
                    x = enemy.x,
                    y = enemy.y,
                    radius = enemy.radius * 0.4f,
                    maxRadius = enemy.radius * 2.3f,
                    life = 0.28f,
                    maxLife = 0.28f,
                    colorArgb = color,
                    strokeWidth = 6f
                )
            )
            shakeIntensity = max(shakeIntensity, if (enemy.type == EnemyType.TANK) 12f else 5.5f)
            val label = if (combo >= 3) "+$earned x$combo" else "+$earned"
            addFloatingText(enemy.x, enemy.y, label, if (combo >= 5) GameConstants.COLOR_AMBER else GameConstants.COLOR_WHITE, if (combo >= 5) 1.1f else 0.9f)
            emit(GameEvent.ENEMY_EXPLODE)

            val dropChance = if (enemy.type == EnemyType.TANK) 0.36f else 0.12f
            if (random.nextFloat() < dropChance) {
                spawnRandomPowerUp(enemy.x, enemy.y)
            }

            waveKills++
            if (waveKills >= waveKillsTarget && !bossActive) {
                advanceWave()
            }
        }
    }

    private fun advanceWave() {
        wave++
        waveKills = 0
        waveKillsTarget = computeWaveTarget(wave)
        if (wave > bestWave) bestWave = wave
        if (wave % 5 != 0) {
            showBanner("DALGA $wave", 1.55f)
            emit(GameEvent.WAVE_START)
        }
    }

    private fun computeWaveTarget(w: Int): Int = 8 + w * 3

    private fun handlePlayerHit() {
        if (player.invulnerableTimer > 0f) return

        if (player.hasShield) {
            player.hasShield = false
            player.invulnerableTimer = 1.1f
            shakeIntensity = max(shakeIntensity, 16f)
            shockwaves.add(
                Shockwave(player.x, player.y, 30f, 200f, 0.36f, 0.36f, GameConstants.COLOR_EMERALD, 10f)
            )
            spawnBurst(player.x, player.y, GameConstants.COLOR_EMERALD, 18, 320f)
            addFloatingText(player.x, player.y - 60f, "KALKAN KIRILDI", GameConstants.COLOR_EMERALD, 1.0f)
            emit(GameEvent.SHIELD_BREAK)
            return
        }

        player.lives -= 1
        combo = 1
        comboTimer = 0f
        player.invulnerableTimer = 1.85f
        shakeIntensity = max(shakeIntensity, 24f)
        hitstopTimer = 0.05f
        ambientFlash = 0.35f
        spawnBurst(player.x, player.y, GameConstants.COLOR_RED, 22, 340f)
        emit(GameEvent.PLAYER_HIT)

        if (player.lives <= 0) {
            player.lives = 0
            phase = GamePhase.GAME_OVER
            bannerText = null
            bannerTimer = 0f
            spawnBurst(player.x, player.y, GameConstants.COLOR_CYAN, 36, 480f)
            spawnBurst(player.x, player.y, GameConstants.COLOR_MAGENTA, 36, 420f)
            shockwaves.add(
                Shockwave(player.x, player.y, 20f, 440f, 0.6f, 0.6f, GameConstants.COLOR_RED, 16f)
            )
            emit(GameEvent.GAME_OVER)
        }
    }

    private fun spawnRandomPowerUp(x: Float, y: Float) {
        val roll = random.nextFloat()
        val type = when {
            roll < 0.28f -> PowerUpType.TRIPLE
            roll < 0.54f -> PowerUpType.RAPID
            roll < 0.74f -> PowerUpType.SHIELD
            roll < 0.89f -> PowerUpType.EMP_BOOST
            else -> PowerUpType.REPAIR
        }
        spawnPowerUp(x, y, type)
    }

    private fun spawnPowerUp(x: Float, y: Float, type: PowerUpType) {
        powerUps.add(
            PowerUp(
                x = x.coerceIn(58f, GameConstants.WORLD_W - 58f),
                y = y,
                vy = 185f,
                type = type
            )
        )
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
                    addScore(500)
                    "+500 BONUS!" to GameConstants.COLOR_MAGENTA
                }
            }
            PowerUpType.EMP_BOOST -> {
                val wasReady = player.empCharge >= GameConstants.EMP_MAX
                player.empCharge = min(GameConstants.EMP_MAX, player.empCharge + 35f)
                if (!wasReady && player.empCharge >= GameConstants.EMP_MAX) {
                    "EMP HAZIR!" to GameConstants.COLOR_VIOLET
                } else {
                    "EMP +35%" to GameConstants.COLOR_VIOLET
                }
            }
        }
        addScore(120)
        spawnBurst(x, y, color, 14, 240f)
        addFloatingText(x, y - 24f, label, color, 1.08f)
        emit(GameEvent.POWER_UP)
    }

    private fun addScore(points: Int) {
        score += points
        if (score > highScore) {
            highScore = score
            isNewRecord = true
        }
    }

    private fun showBanner(text: String, duration: Float) {
        bannerText = text
        bannerDuration = duration
        bannerTimer = duration
    }

    private fun emit(event: GameEvent) {
        if (pendingEvents.size < 32) {
            pendingEvents.add(event)
        }
    }

    private fun enemyColor(type: EnemyType): Long = when (type) {
        EnemyType.SCOUT -> GameConstants.COLOR_MAGENTA
        EnemyType.INTERCEPTOR -> GameConstants.COLOR_VIOLET
        EnemyType.TANK -> GameConstants.COLOR_AMBER
        EnemyType.ASTEROID -> GameConstants.COLOR_SLATE
        EnemyType.BOSS -> GameConstants.COLOR_RED
    }

    private fun spawnBurst(x: Float, y: Float, color: Long, count: Int, maxSpeed: Float) {
        if (particles.size > 240) return
        for (i in 0 until count) {
            val angle = random.nextFloat() * (PI.toFloat() * 2f)
            val spd = (0.25f + random.nextFloat() * 0.75f) * maxSpeed
            val life = 0.28f + random.nextFloat() * 0.34f
            particles.add(
                Particle(
                    x = x,
                    y = y,
                    vx = cos(angle) * spd,
                    vy = sin(angle) * spd,
                    size = 4f + random.nextFloat() * 8f,
                    colorArgb = color,
                    life = life,
                    maxLife = life
                )
            )
        }
    }

    private fun addFloatingText(x: Float, y: Float, text: String, color: Long, scale: Float) {
        if (floatingTexts.size > 18) floatingTexts.removeAt(0)
        floatingTexts.add(
            FloatingText(
                x = x.coerceIn(110f, GameConstants.WORLD_W - 110f),
                y = y,
                vy = -120f,
                text = text,
                colorArgb = color,
                life = 0.85f,
                maxLife = 0.85f,
                scale = scale
            )
        )
    }

    private fun populateStars() {
        stars.clear()
        val palette = longArrayOf(0xFFFFFFFFL, 0xFF00F0FFL, 0xFFA855F7L, 0xFFFF2E93L)
        repeat(72) { idx ->
            val layer = idx % 3
            val speed = when (layer) {
                0 -> 65f + random.nextFloat() * 55f
                1 -> 160f + random.nextFloat() * 90f
                else -> 320f + random.nextFloat() * 140f
            }
            val size = when (layer) {
                0 -> 1.8f + random.nextFloat() * 1.4f
                1 -> 2.8f + random.nextFloat() * 1.6f
                else -> 3.6f + random.nextFloat() * 1.8f
            }
            val alpha = when (layer) {
                0 -> 0.28f + random.nextFloat() * 0.22f
                1 -> 0.50f + random.nextFloat() * 0.22f
                else -> 0.72f + random.nextFloat() * 0.25f
            }
            val color = if (random.nextFloat() < 0.72f) palette[0] else palette[1 + random.nextInt(3)]
            stars.add(
                Star(
                    x = random.nextFloat() * GameConstants.WORLD_W,
                    y = random.nextFloat() * worldH,
                    speed = speed,
                    size = size,
                    alpha = alpha,
                    colorArgb = color
                )
            )
        }
    }

    private fun updateStars(dt: Float, multiplier: Float) {
        for (s in stars) {
            s.y += s.speed * multiplier * dt
            if (s.y > worldH + 20f) {
                s.y = -20f
                s.x = random.nextFloat() * GameConstants.WORLD_W
            }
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
            shakeX = (random.nextFloat() - 0.5f) * 2f * shakeIntensity
            shakeY = (random.nextFloat() - 0.5f) * 2f * shakeIntensity
            shakeIntensity *= Math.pow(0.04, dt.toDouble()).toFloat()
        } else {
            shakeIntensity = 0f
            shakeX = 0f
            shakeY = 0f
        }
    }

    private fun resetPlayerPosition() {
        player.x = GameConstants.WORLD_W / 2f
        player.y = worldH * 0.80f
        player.targetX = player.x
        player.targetY = player.y
    }

    private fun minPlayerY(): Float = worldH * 0.22f
    private fun maxPlayerY(): Float = worldH - 120f
}
