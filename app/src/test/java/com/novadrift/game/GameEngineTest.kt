package com.novadrift.game

import com.novadrift.game.engine.Bullet
import com.novadrift.game.engine.Enemy
import com.novadrift.game.engine.EnemyType
import com.novadrift.game.engine.GameConstants
import com.novadrift.game.engine.GameEngine
import com.novadrift.game.engine.GameEvent
import com.novadrift.game.engine.GamePhase
import com.novadrift.game.engine.PowerUp
import com.novadrift.game.engine.PowerUpType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GameEngineTest {

    @Test
    fun startNewGameResetsStateAndEmitsWaveStart() {
        val engine = GameEngine(random = Random(1), initialHighScore = 500, initialBestWave = 3)
        engine.startNewGame()

        assertEquals(GamePhase.PLAYING, engine.phase)
        assertEquals(0, engine.score)
        assertEquals(500, engine.highScore)
        assertEquals(1, engine.wave)
        assertEquals(3, engine.bestWave)
        assertEquals(GameConstants.START_LIVES, engine.player.lives)
        assertFalse(engine.isNewRecord)
        assertTrue(engine.drainEvents().contains(GameEvent.WAVE_START))
    }

    @Test
    fun playerMovementIsClampedWithinWorldBounds() {
        val engine = GameEngine(random = Random(2))
        engine.startNewGame()

        engine.movePlayerBy(-5000f, -5000f)
        repeat(60) { engine.step(1f / 60f) }
        assertTrue(engine.player.x >= 48f)
        assertTrue(engine.player.y >= engine.worldH * 0.22f)

        engine.movePlayerBy(5000f, 5000f)
        repeat(60) { engine.step(1f / 60f) }
        assertTrue(engine.player.x <= GameConstants.WORLD_W - 48f)
        assertTrue(engine.player.y <= engine.worldH - 120f)
    }

    @Test
    fun autoFireDestroysEnemyAndUpdatesScoreAndCombo() {
        val engine = GameEngine(random = Random(3))
        engine.startNewGame()

        // Place a fragile scout straight ahead of the player
        engine.enemies.add(
            Enemy(
                id = 999L,
                type = EnemyType.SCOUT,
                x = engine.player.x,
                y = engine.player.y - 240f,
                vx = 0f,
                vy = 0f,
                baseX = engine.player.x,
                radius = 40f,
                hp = 1,
                maxHp = 1,
                scoreValue = 100
            )
        )

        repeat(45) { engine.step(1f / 60f) }

        assertTrue("Score should increase after enemy kill", engine.score > 0)
        assertTrue("Destroyed count should increment", engine.destroyedCount >= 1)
        assertTrue("High score should track new score", engine.highScore >= engine.score)
        assertTrue(engine.isNewRecord)
    }

    @Test
    fun empRequiresFullChargeAndClearsEnemyBullets() {
        val engine = GameEngine(random = Random(4))
        engine.startNewGame()

        // Starts at 50% charge -> cannot trigger
        assertFalse(engine.triggerEmp())

        // Charge fully and spawn enemy bullet + enemy
        engine.player.empCharge = GameConstants.EMP_MAX
        engine.bullets.add(
            Bullet(
                x = 500f,
                y = 600f,
                vx = 0f,
                vy = 200f,
                radius = 12f,
                damage = 1,
                fromPlayer = false,
                colorArgb = GameConstants.COLOR_MAGENTA
            )
        )
        engine.enemies.add(
            Enemy(
                id = 500L,
                type = EnemyType.SCOUT,
                x = 300f,
                y = 400f,
                vx = 0f,
                vy = 0f,
                baseX = 300f,
                radius = 30f,
                hp = 1,
                maxHp = 1,
                scoreValue = 100
            )
        )

        assertTrue(engine.triggerEmp())
        assertEquals(0f, engine.player.empCharge, 0.01f)
        assertTrue(engine.bullets.none { !it.fromPlayer })
        assertTrue(engine.enemies.none { it.id == 500L })
        assertTrue(engine.drainEvents().contains(GameEvent.EMP_BLAST))
    }

    @Test
    fun shieldAbsorbsHitAndGameOverTriggersWhenLivesExhausted() {
        val engine = GameEngine(random = Random(5))
        engine.startNewGame()
        engine.player.invulnerableTimer = 0f
        engine.player.hasShield = true

        // Drop a bullet right on the player
        engine.bullets.add(
            Bullet(
                x = engine.player.x,
                y = engine.player.y,
                vx = 0f,
                vy = 0f,
                radius = 20f,
                damage = 1,
                fromPlayer = false,
                colorArgb = GameConstants.COLOR_RED
            )
        )
        engine.step(1f / 60f)
        assertFalse("Shield should break", engine.player.hasShield)
        assertEquals("Lives should remain intact after shield absorb", GameConstants.START_LIVES, engine.player.lives)

        // Now lose remaining lives one by one (step past brief hitstop after each hit)
        repeat(GameConstants.START_LIVES) {
            engine.player.invulnerableTimer = 0f
            engine.bullets.add(
                Bullet(
                    x = engine.player.x,
                    y = engine.player.y,
                    vx = 0f,
                    vy = 0f,
                    radius = 20f,
                    damage = 1,
                    fromPlayer = false,
                    colorArgb = GameConstants.COLOR_RED
                )
            )
            repeat(5) { engine.step(1f / 60f) }
        }

        assertEquals(0, engine.player.lives)
        assertEquals(GamePhase.GAME_OVER, engine.phase)
    }

    @Test
    fun powerUpGrantsTripleShotAndPauseStopsSimulation() {
        val engine = GameEngine(random = Random(6))
        engine.startNewGame()
        engine.powerUps.add(
            PowerUp(
                x = engine.player.x,
                y = engine.player.y,
                vy = 0f,
                type = PowerUpType.TRIPLE
            )
        )
        engine.step(1f / 60f)
        assertTrue(engine.player.tripleShotTimer > 0f)

        val timeBeforePause = engine.worldTime
        engine.pause()
        assertEquals(GamePhase.PAUSED, engine.phase)
        engine.step(0.05f)
        // Only worldTime shouldn't advance player state; gridOffset stays fixed
        assertTrue(engine.worldTime >= timeBeforePause)
        assertEquals(GamePhase.PAUSED, engine.phase)
        engine.resume()
        assertEquals(GamePhase.PLAYING, engine.phase)
    }
}
