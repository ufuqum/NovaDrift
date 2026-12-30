package com.novadrift.game

import com.novadrift.game.engine.AchievementContext
import com.novadrift.game.engine.AchievementId
import com.novadrift.game.engine.Achievements
import com.novadrift.game.engine.Bullet
import com.novadrift.game.engine.CreditOrb
import com.novadrift.game.engine.DailyChallenge
import com.novadrift.game.engine.DailyModifiers
import com.novadrift.game.engine.Enemy
import com.novadrift.game.engine.EnemyType
import com.novadrift.game.engine.GameConstants
import com.novadrift.game.engine.GameEngine
import com.novadrift.game.engine.GameEvent
import com.novadrift.game.engine.GameMode
import com.novadrift.game.engine.GamePhase
import com.novadrift.game.engine.PlayerLoadout
import com.novadrift.game.engine.PowerUp
import com.novadrift.game.engine.PowerUpType
import com.novadrift.game.engine.ShipId
import com.novadrift.game.engine.UpgradeType
import com.novadrift.game.engine.WeaponId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GameEngineTest {

    @Test
    fun startNewGameAppliesLoadoutAndEmitsWaveStart() {
        val loadout = PlayerLoadout(
            ship = ShipId.AEGIS,
            upgradeLevels = mapOf(UpgradeType.HULL to 2, UpgradeType.DRONES to 2)
        )
        val engine = GameEngine(random = Random(1), initialHighScore = 500, initialBestWave = 3)
        engine.startNewGame(GameMode.SECTOR, loadout)

        assertEquals(GamePhase.PLAYING, engine.phase)
        assertEquals(GameMode.SECTOR, engine.mode)
        assertEquals(0, engine.score)
        assertEquals(500, engine.highScore)
        assertTrue("AEGIS starts with shield", engine.player.hasShield)
        assertEquals(7, engine.player.maxLives) // 5 base + 2 hull
        assertEquals(2, engine.droneCount())
        assertTrue(engine.drainEvents().contains(GameEvent.WAVE_START))
    }

    @Test
    fun bossRushImmediatelySpawnsBoss() {
        val engine = GameEngine(random = Random(2))
        engine.startNewGame(GameMode.BOSS_RUSH)
        assertTrue(engine.enemies.any { it.type == EnemyType.BOSS })
        assertTrue(engine.drainEvents().contains(GameEvent.BOSS_ALERT))
    }

    @Test
    fun splitterEnemySplitsIntoTwoScoutsWhenDestroyed() {
        val engine = GameEngine(random = Random(3))
        engine.startNewGame(GameMode.SECTOR)
        engine.enemies.add(
            Enemy(
                id = 777L,
                type = EnemyType.SPLITTER,
                x = engine.player.x,
                y = engine.player.y - 200f,
                vx = 0f,
                vy = 0f,
                baseX = engine.player.x,
                radius = 40f,
                hp = 1,
                maxHp = 1,
                scoreValue = 200
            )
        )

        for (step in 0 until 30) {
            engine.step(1f / 60f)
            if (engine.enemies.none { it.id == 777L }) break
        }

        assertTrue("Splitter should be destroyed", engine.enemies.none { it.id == 777L })
        assertTrue("Splitter should spawn child scouts", engine.enemies.count { it.type == EnemyType.SCOUT } >= 2)
    }

    @Test
    fun creditMagnetPullsOrbAndIncreasesCreditsEarned() {
        val engine = GameEngine(random = Random(4))
        engine.startNewGame(GameMode.SECTOR, PlayerLoadout(upgradeLevels = mapOf(UpgradeType.MAGNET to 4)))
        engine.creditOrbs.add(
            CreditOrb(
                x = engine.player.x + 180f,
                y = engine.player.y - 40f,
                vx = 0f,
                vy = 0f,
                value = 15
            )
        )

        repeat(35) { engine.step(1f / 60f) }

        assertTrue("Credits should be collected", engine.creditsEarnedRun >= 15)
        assertTrue(engine.creditOrbs.isEmpty())
    }

    @Test
    fun empRequiresFullChargeAndClearsEnemyBulletsAndBeams() {
        val engine = GameEngine(random = Random(5))
        engine.startNewGame()
        assertFalse(engine.triggerEmp())

        engine.player.empCharge = GameConstants.EMP_MAX
        engine.bullets.add(
            Bullet(500f, 600f, 0f, 200f, 12f, 1, false, GameConstants.COLOR_MAGENTA)
        )
        assertTrue(engine.triggerEmp())
        assertEquals(0f, engine.player.empCharge, 0.01f)
        assertTrue(engine.bullets.none { !it.fromPlayer })
        assertTrue(engine.drainEvents().contains(GameEvent.EMP_BLAST))
    }

    @Test
    fun overdriveSlowMoActivatesWhenCharged() {
        val engine = GameEngine(random = Random(6))
        engine.startNewGame()
        assertFalse(engine.triggerOverdrive())

        engine.player.overdriveCharge = GameConstants.OVERDRIVE_MAX
        assertTrue(engine.triggerOverdrive())
        assertTrue(engine.player.overdriveTimer > 0f)
        assertTrue(engine.drainEvents().contains(GameEvent.OVERDRIVE_START))
    }

    @Test
    fun shieldAbsorbsHitAndGameOverTriggersWhenLivesExhausted() {
        val engine = GameEngine(random = Random(7))
        engine.startNewGame(GameMode.SECTOR, PlayerLoadout(ShipId.NOVA_X))
        engine.player.invulnerableTimer = 0f
        engine.player.hasShield = true

        engine.bullets.add(Bullet(engine.player.x, engine.player.y, 0f, 0f, 20f, 1, false, GameConstants.COLOR_RED))
        engine.step(1f / 60f)
        assertFalse(engine.player.hasShield)
        assertEquals(GameConstants.START_LIVES, engine.player.lives)

        repeat(GameConstants.START_LIVES) {
            engine.player.invulnerableTimer = 0f
            engine.bullets.add(Bullet(engine.player.x, engine.player.y, 0f, 0f, 20f, 1, false, GameConstants.COLOR_RED))
            repeat(5) { engine.step(1f / 60f) }
        }

        assertEquals(0, engine.player.lives)
        assertEquals(GamePhase.GAME_OVER, engine.phase)
    }

    @Test
    fun powerUpGrantsTripleShotAndHomingMissilesFire() {
        val engine = GameEngine(random = Random(8))
        engine.startNewGame(GameMode.SECTOR, PlayerLoadout(upgradeLevels = mapOf(UpgradeType.MISSILES to 3)))
        engine.powerUps.add(PowerUp(engine.player.x, engine.player.y, 0f, type = PowerUpType.TRIPLE))
        engine.enemies.add(
            Enemy(901L, EnemyType.TANK, 500f, 300f, 0f, 0f, 500f, 52f, 20, 20, 300)
        )

        repeat(130) { engine.step(1f / 60f) }

        assertTrue(engine.player.tripleShotTimer > 0f)
        assertTrue("Missiles should have launched or damaged the tank", engine.missiles.isNotEmpty() || engine.enemies.firstOrNull { it.id == 901L }?.hp ?: 0 < 20)
    }

    // --- v3.1 features ---

    @Test
    fun seraphGlassCannonLoadoutAppliesStats() {
        val engine = GameEngine(random = Random(9))
        engine.startNewGame(GameMode.SECTOR, PlayerLoadout(ship = ShipId.SERAPH))
        assertEquals(2, engine.player.maxLives)
        assertEquals(2, engine.player.lives)
        assertTrue("SERAPH has no starting shield", !engine.player.hasShield)
    }

    @Test
    fun dailySeedProducesIdenticalRuns() {
        val loadout = PlayerLoadout(ship = ShipId.NOVA_X)
        val a = GameEngine(random = Random(1))
        val b = GameEngine(random = Random(2))
        a.startNewGame(GameMode.DAILY, loadout, seed = 77L, dailyModifiers = DailyChallenge.forEpochDay(77L))
        b.startNewGame(GameMode.DAILY, loadout, seed = 77L, dailyModifiers = DailyChallenge.forEpochDay(77L))

        repeat(400) { i ->
            a.step(1f / 60f)
            b.step(1f / 60f)
            if (i % 100 == 0) {
                assertEquals("scores diverged at frame $i", a.score, b.score)
                assertEquals("enemy counts diverged at frame $i", a.enemies.size, b.enemies.size)
            }
        }
        assertEquals(a.score, b.score)
        assertEquals(a.enemies.size, b.enemies.size)
    }

    @Test
    fun dailyModifiersAreDeterministicAndHaveThreeLabels() {
        val m1 = DailyChallenge.forEpochDay(20_000L)
        val m2 = DailyChallenge.forEpochDay(20_000L)
        assertEquals(m1, m2)
        assertEquals(3, m1.labels.size)
        assertEquals(3, m1.labels.toSet().size)
        // A different day picks a different set (labels from the same pool of 6)
        assertTrue(DailyChallenge.forEpochDay(19_999L).labels.size == 3)
    }

    @Test
    fun armedMineDetonatesNearPlayerIntoRadialBullets() {
        val engine = GameEngine(random = Random(10))
        engine.startNewGame(GameMode.SECTOR)
        val mine = Enemy(
            id = 555L,
            type = EnemyType.MINE,
            x = engine.player.x,
            y = engine.player.y - 120f,
            vx = 0f,
            vy = 0f,
            baseX = engine.player.x,
            radius = 26f,
            hp = 1,
            maxHp = 1,
            scoreValue = 90
        )
        mine.age = 1.5f // armed
        engine.enemies.add(mine)

        val enemyBulletsBefore = engine.bullets.count { !it.fromPlayer }
        engine.step(1f / 60f)

        assertTrue("Mine should detonate", engine.enemies.none { it.id == 555L })
        assertTrue(
            "Detonation should spray bullets",
            engine.bullets.count { !it.fromPlayer } >= enemyBulletsBefore + 6
        )
    }

    @Test
    fun weaverFiresAimedSpread() {
        val engine = GameEngine(random = Random(11))
        engine.startNewGame(GameMode.SECTOR)
        val weaver = Enemy(
            id = 556L,
            type = EnemyType.WEAVER,
            x = engine.player.x,
            y = engine.player.y - 300f,
            vx = 0f,
            vy = 0f,
            baseX = engine.player.x,
            radius = 32f,
            hp = 3,
            maxHp = 3,
            scoreValue = 250,
            fireTimer = 0.1f
        )
        engine.enemies.add(weaver)

        repeat(30) { engine.step(1f / 60f) }

        assertTrue(
            "Weaver should fire orange spread bullets",
            engine.bullets.any { !it.fromPlayer && it.colorArgb == GameConstants.COLOR_ORANGE }
        )
    }

    @Test
    fun scoreDoublerPowerUpDoublesScoreGain() {
        val engine = GameEngine(random = Random(12))
        engine.startNewGame(GameMode.SECTOR)
        engine.enemies.clear() // keep the run quiet for a clean score check
        engine.powerUps.add(PowerUp(engine.player.x, engine.player.y, 0f, type = PowerUpType.SCORE2X))

        engine.step(1f / 60f)

        assertTrue("Boost timer should be active", engine.player.scoreBoostTimer > 0f)
        assertEquals("Pickup bonus should be doubled to 240", 240, engine.score)
    }

    @Test
    fun magnetPulseCollectsDistantOrbs() {
        val engine = GameEngine(random = Random(13))
        engine.startNewGame(GameMode.SECTOR)
        engine.enemies.clear()
        // Orb far beyond default magnet radius (155f), value 30
        engine.creditOrbs.add(
            CreditOrb(x = engine.player.x + 420f, y = engine.player.y, vx = 0f, vy = 0f, value = 30)
        )
        engine.powerUps.add(PowerUp(engine.player.x, engine.player.y, 0f, type = PowerUpType.MAGNET_PULSE))

        repeat(45) { engine.step(1f / 60f) }

        assertTrue("Distant orb should be magnetized & collected", engine.creditOrbs.isEmpty())
        assertTrue(engine.creditsEarnedRun >= 30)
    }

    @Test
    fun endlessModeSpawnsNoBosses() {
        val engine = GameEngine(random = Random(14))
        engine.startNewGame(GameMode.ENDLESS)
        repeat(4) { engine.advanceWave() } // wave 5
        assertEquals(5, engine.wave)

        repeat(420) { engine.step(1f / 60f) }

        assertTrue(
            "ENDLESS should stay boss-free",
            engine.enemies.none { it.type == EnemyType.BOSS || it.type == EnemyType.MINI_BOSS }
        )
    }

    @Test
    fun bossKillsAreCountedThisRun() {
        val engine = GameEngine(random = Random(15))
        engine.startNewGame(GameMode.BOSS_RUSH)
        assertTrue(engine.enemies.any { it.type == EnemyType.BOSS })

        // Hammer the boss with repeated fully-charged EMP blasts until it dies.
        repeat(8) {
            engine.player.empCharge = GameConstants.EMP_MAX
            engine.triggerEmp()
        }

        assertEquals(1, engine.bossKillsThisRun)
    }

    @Test
    fun achievementEvaluatorUnlocksExpectedSetAndFiltersExisting() {
        val ctx = AchievementContext(
            runActive = true,
            wave = 10,
            score = 60_000,
            maxCombo = 12,
            runSeconds = 400f,
            destroyedCount = 5,
            bossKillsThisRun = 0,
            careerBossKills = 10,
            careerCreditsEarned = 20_000,
            unlockedShips = 5,
            totalShips = 5
        )
        val newly = Achievements.evaluate(ctx, emptySet())
        assertEquals(AchievementId.entries.size, newly.size)

        val stillLocked = Achievements.evaluate(ctx, newly.toSet())
        assertTrue(stillLocked.isEmpty())
    }

    // --- v3.1 merge: permanent weapons, Time Attack, new enemies, PHANTOM ---

    @Test
    fun phantomGlassCannonLoadoutAppliesStats() {
        val engine = GameEngine(random = Random(16))
        engine.startNewGame(GameMode.SECTOR, PlayerLoadout(ship = ShipId.PHANTOM))
        assertEquals(2, engine.player.maxLives)
        assertEquals(2, engine.player.lives)
        assertFalse("PHANTOM has no starting shield", engine.player.hasShield)
    }

    @Test
    fun scatterWeaponFiresFiveBulletFan() {
        val engine = GameEngine(random = Random(17))
        engine.startNewGame(GameMode.SECTOR, PlayerLoadout(ship = ShipId.NOVA_X, weapon = WeaponId.SCATTER))
        engine.enemies.clear()
        engine.bullets.clear()

        repeat(12) { engine.step(1f / 60f) } // first volley after the initial cooldown

        val fan = engine.bullets.filter { it.fromPlayer }
        assertEquals("Scatter fires a 5-bolt fan", 5, fan.size)
        assertTrue("Fan bolts should spread horizontally", fan.map { it.vx }.distinct().size >= 3)
    }

    @Test
    fun railgunBoltPiercesThroughEnemyInsteadOfBeingConsumed() {
        val engine = GameEngine(random = Random(18))
        engine.startNewGame(GameMode.SECTOR, PlayerLoadout(ship = ShipId.NOVA_X, weapon = WeaponId.RAILGUN))
        engine.enemies.clear()
        engine.bullets.clear()

        val x = engine.player.x
        val target = Enemy(
            id = 601L,
            type = EnemyType.SCOUT,
            x = x,
            y = engine.player.y - 420f,
            vx = 0f,
            vy = 0f,
            baseX = x,
            radius = 30f,
            hp = 1,
            maxHp = 1,
            scoreValue = 100
        )
        engine.enemies.add(target)

        repeat(12) { engine.step(1f / 60f) }
        assertEquals("Railgun fires a single bolt", 1, engine.bullets.count { it.fromPlayer })
        val bolt = engine.bullets.first { it.fromPlayer }
        assertTrue("Bolt starts with pierce charges", bolt.pierce >= 1)

        // The bolt survives its first hit and keeps flying (registers lastHitId, not consumed)
        var survivedHit = false
        repeat(90) {
            engine.step(1f / 60f)
            if (engine.bullets.any { it.fromPlayer && it.lastHitId == 601L }) survivedHit = true
        }
        assertTrue("Target should be destroyed by the bolt", engine.enemies.none { it.id == 601L })
        assertTrue("Railgun bolt should pierce through its first target", survivedHit)
    }

    @Test
    fun shielderBlocksOrdinaryDamageWhileShieldIsUp() {
        val engine = GameEngine(random = Random(19))
        engine.startNewGame(GameMode.SECTOR)
        val shielder = Enemy(
            id = 603L,
            type = EnemyType.SHIELDER,
            x = engine.player.x,
            y = engine.player.y - 260f,
            vx = 0f,
            vy = 0f,
            baseX = engine.player.x,
            radius = 36f,
            hp = 3,
            maxHp = 3,
            scoreValue = 240,
            shielded = true,
            shieldTimer = 2.5f
        )
        engine.enemies.add(shielder)

        // Twin lasers hammer it for 0.75s — the shield absorbs everything
        repeat(45) { engine.step(1f / 60f) }
        assertTrue(
            "Shielder should absorb ordinary damage while shielded",
            engine.enemies.any { it.id == 603L && it.hp == 3 }
        )

        // EMP blasts bypass the shield entirely
        engine.player.empCharge = GameConstants.EMP_MAX
        engine.triggerEmp()
        assertTrue(
            "EMP should destroy the shielder through its shield",
            engine.enemies.none { it.id == 603L }
        )
    }

    @Test
    fun timeAttackModeExposesCountdownInHudThatTicksDown() {
        val engine = GameEngine(random = Random(20))
        engine.startNewGame(GameMode.SECTOR)
        assertNull("No countdown outside Time Attack", engine.getHudSnapshot().timeRemaining)

        engine.startNewGame(GameMode.TIME_ATTACK)
        assertEquals(GameConstants.TIME_ATTACK_DURATION, engine.modeTimeRemaining, 0.01f)
        val before = engine.getHudSnapshot().timeRemaining
        assertNotNull(before)

        repeat(60) { engine.step(1f / 60f) }
        val after = engine.getHudSnapshot().timeRemaining
        assertNotNull(after)
        assertTrue("Countdown should tick down", after!! < before!!)
    }

    @Test
    fun timeAttackRunEndsInGameOverWhenTimeExpires() {
        val engine = GameEngine(random = Random(21))
        engine.startNewGame(GameMode.TIME_ATTACK)
        assertEquals(GamePhase.PLAYING, engine.phase)

        // step() clamps dt to 0.05s, so 150s needs 3000 steps. Keep the field
        // clear so the timeout — not combat — is what ends the run.
        repeat(3200) {
            if (engine.phase == GamePhase.PLAYING) {
                engine.step(0.05f)
                engine.enemies.clear()
                engine.bullets.removeAll { !it.fromPlayer }
            }
        }

        assertEquals(GamePhase.GAME_OVER, engine.phase)
        assertEquals(0f, engine.modeTimeRemaining, 0.001f)
    }

    @Test
    fun energyCoreUpgradeSpeedsUpOverdriveCharge() {
        val plain = GameEngine(random = Random(22))
        plain.startNewGame(GameMode.SECTOR)
        val boosted = GameEngine(random = Random(22))
        boosted.startNewGame(GameMode.SECTOR, PlayerLoadout(upgradeLevels = mapOf(UpgradeType.ENERGY_CORE to 5)))

        // Charge is banked on kills — same 3 stationary scouts in the twin-laser line
        for (engine in listOf(plain, boosted)) {
            engine.enemies.clear()
            engine.bullets.clear()
            repeat(3) { i ->
                engine.enemies.add(
                    Enemy(
                        id = 700L + i,
                        type = EnemyType.SCOUT,
                        x = engine.player.x,
                        y = engine.player.y - 380f - i * 90f,
                        vx = 0f,
                        vy = 0f,
                        baseX = engine.player.x,
                        radius = 30f,
                        hp = 1,
                        maxHp = 1,
                        scoreValue = 100
                    )
                )
            }
        }

        repeat(40) {
            plain.step(1f / 60f)
            boosted.step(1f / 60f)
            // Strip random wave spawns & enemy bullets so both runs stay identical
            plain.enemies.removeAll { it.id < 700L }
            boosted.enemies.removeAll { it.id < 700L }
            plain.bullets.removeAll { !it.fromPlayer }
            boosted.bullets.removeAll { !it.fromPlayer }
        }

        assertTrue("Scouts should have been destroyed", plain.enemies.none { it.id >= 700L })
        assertTrue(
            "ENERJİ ÇEKİRDEĞİ should charge Overdrive faster",
            boosted.player.overdriveCharge > plain.player.overdriveCharge
        )
    }

    @Test
    fun enemyKillSpawnsRotatingDebrisThatDecays() {
        val engine = GameEngine(random = Random(23))
        engine.startNewGame(GameMode.SECTOR)
        engine.enemies.clear()
        engine.bullets.clear()
        engine.enemies.add(
            Enemy(
                id = 710L,
                type = EnemyType.SCOUT,
                x = engine.player.x,
                y = engine.player.y - 380f,
                vx = 0f,
                vy = 0f,
                baseX = engine.player.x,
                radius = 30f,
                hp = 1,
                maxHp = 1,
                scoreValue = 100
            )
        )

        repeat(40) {
            engine.step(1f / 60f)
            engine.enemies.removeAll { it.id < 700L }
            engine.bullets.removeAll { !it.fromPlayer }
        }

        assertTrue("Kill should leave spinning debris shards", engine.debris.isNotEmpty())
        assertTrue("Debris should rotate as it flies", engine.debris.all { it.rotationSpeed != 0f })

        // Hull shards burn out within ~1.2s
        repeat(90) { engine.step(1f / 60f) }
        assertTrue("Debris should decay completely", engine.debris.isEmpty())
    }

    // --- v3.1 expansion: new ships & upgrade systems ---

    @Test
    fun viperAndTitanLoadoutsApplyStats() {
        val viper = GameEngine(random = Random(24))
        viper.startNewGame(GameMode.SECTOR, PlayerLoadout(ship = ShipId.VIPER))
        assertEquals(3, viper.player.maxLives)
        assertFalse("VIPER has no starting shield", viper.player.hasShield)

        val titan = GameEngine(random = Random(24))
        titan.startNewGame(GameMode.SECTOR, PlayerLoadout(ship = ShipId.TITAN))
        assertEquals(4, titan.player.maxLives)
        assertFalse("TITAN has no starting shield", titan.player.hasShield)
    }

    @Test
    fun criticalSystemAtMaxLevelDoublesSomeHits() {
        val engine = GameEngine(random = Random(25))
        engine.startNewGame(
            GameMode.SECTOR,
            PlayerLoadout(ship = ShipId.NOVA_X, upgradeLevels = mapOf(UpgradeType.CRITICAL to 5))
        )

        // Park a huge-hp target in the twin-laser line and hammer it
        engine.enemies.add(
            Enemy(
                id = 720L,
                type = EnemyType.TANK,
                x = engine.player.x,
                y = engine.player.y - 380f,
                vx = 0f,
                vy = 0f,
                baseX = engine.player.x,
                radius = 60f,
                hp = 500,
                maxHp = 500,
                scoreValue = 200
            )
        )

        var sawCritText = false
        repeat(400) {
            engine.step(1f / 60f)
            engine.enemies.removeAll { it.id < 700L } // strip wave spawns
            engine.bullets.removeAll { !it.fromPlayer }
            if (engine.floatingTexts.any { it.text.contains("KRİTİK") }) sawCritText = true
        }
        val damageDealt = 500 - (engine.enemies.firstOrNull { it.id == 720L }?.hp ?: 500)
        assertTrue("Twin lasers should have landed many hits", damageDealt >= 30)
        assertTrue("Critical hits should have landed ($damageDealt damage dealt)", sawCritText)
    }

    @Test
    fun regenUpgradeRestoresLostLivesOverTime() {
        val engine = GameEngine(random = Random(26))
        engine.startNewGame(GameMode.SECTOR, PlayerLoadout(upgradeLevels = mapOf(UpgradeType.REGEN to 4)))
        assertEquals(3, engine.player.maxLives)
        engine.player.lives = 2 // take a hit
        engine.enemies.clear()
        engine.bullets.clear()

        // Level 4 regen: interval = 110 - 80 = 30s → 600 steps at dt=0.05
        repeat(660) {
            engine.step(0.05f)
            engine.enemies.clear()
            engine.bullets.removeAll { !it.fromPlayer }
        }

        assertEquals("Regen should restore the lost life", 3, engine.player.lives)
        // At full health the timer holds — no overheal
        repeat(100) { engine.step(0.05f) }
        assertEquals("Regen must not overheal", 3, engine.player.lives)
    }

    @Test
    fun empReactorUpgradeBoostsEmpDamage() {
        val plain = GameEngine(random = Random(27))
        plain.startNewGame(GameMode.BOSS_RUSH)
        val boosted = GameEngine(random = Random(27))
        boosted.startNewGame(
            GameMode.BOSS_RUSH,
            PlayerLoadout(upgradeLevels = mapOf(UpgradeType.EMP_REACTOR to 4))
        )

        val plainBoss = plain.enemies.first { it.type == EnemyType.BOSS }
        val boostedBoss = boosted.enemies.first { it.type == EnemyType.BOSS }
        val hpBefore = plainBoss.hp

        plain.player.empCharge = GameConstants.EMP_MAX
        plain.triggerEmp()
        boosted.player.empCharge = GameConstants.EMP_MAX
        boosted.triggerEmp()

        val plainDmg = hpBefore - plainBoss.hp
        val boostedDmg = hpBefore - boostedBoss.hp
        assertEquals("Reactor should add exactly +20 EMP damage at level 4", plainDmg + 20, boostedDmg)
    }

    @Test
    fun creditMasterUpgradeBoostsOrbValues() {
        val plain = GameEngine(random = Random(28))
        plain.startNewGame(GameMode.SECTOR)
        val master = GameEngine(random = Random(28))
        master.startNewGame(GameMode.SECTOR, PlayerLoadout(upgradeLevels = mapOf(UpgradeType.CREDIT to 5)))

        val enemy = Enemy(
            id = 730L, type = EnemyType.TANK, x = 200f, y = 400f, vx = 0f, vy = 0f,
            baseX = 200f, radius = 50f, hp = 1, maxHp = 1, scoreValue = 100, creditValue = 30
        )
        plain.enemies.add(enemy.copy())
        master.enemies.add(enemy.copy())

        // Kill both the same way: EMP blast bypasses crit rolls & shield checks
        plain.player.empCharge = GameConstants.EMP_MAX
        plain.triggerEmp()
        master.player.empCharge = GameConstants.EMP_MAX
        master.triggerEmp()

        val plainTotal = plain.creditOrbs.sumOf { it.value }
        val masterTotal = master.creditOrbs.sumOf { it.value }
        assertTrue(
            "KREDİ USTASI orbs should be worth more ($masterTotal vs $plainTotal)",
            masterTotal > plainTotal
        )
    }
}
