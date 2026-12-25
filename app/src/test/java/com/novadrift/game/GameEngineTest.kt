package com.novadrift.game

import com.novadrift.game.engine.Bullet
import com.novadrift.game.engine.CreditOrb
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
}
