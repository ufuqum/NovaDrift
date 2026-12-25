package com.novadrift.game.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import com.novadrift.game.engine.Bullet
import com.novadrift.game.engine.Enemy
import com.novadrift.game.engine.EnemyType
import com.novadrift.game.engine.GameConstants
import com.novadrift.game.engine.GameEngine
import com.novadrift.game.engine.GamePhase
import com.novadrift.game.engine.PowerUp
import com.novadrift.game.engine.PowerUpType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun GameCanvas(
    engine: GameEngine,
    frameTick: Long,
    modifier: Modifier = Modifier
) {
    val textPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }
    val glowPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        @Suppress("UNUSED_EXPRESSION")
        frameTick

        val worldW = GameConstants.WORLD_W
        val worldH = if (size.width > 0f) {
            (worldW * (size.height / size.width)).coerceIn(1350f, 2400f)
        } else {
            GameConstants.DEFAULT_WORLD_H
        }
        val scaleX = size.width / worldW
        val scaleY = size.height / worldH
        val sector = engine.currentSector()

        // Dynamic sector background gradient
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(sector.bgTopArgb), NeonColors.SpaceDeep, Color(sector.bgBottomArgb))
            )
        )

        withTransform({
            translate(left = engine.shakeX * scaleX, top = engine.shakeY * scaleY)
            scale(scaleX = scaleX, scaleY = scaleY, pivot = Offset.Zero)
        }) {
            drawNebulas(engine, Color(sector.nebulaAArgb), Color(sector.nebulaBArgb))
            drawNeonGrid(worldW, worldH, engine.gridOffset, Color(sector.gridColorArgb))
            drawStars(engine)
            drawSpeedLines(engine)
            drawShockwaves(engine)
            drawLaserBeams(engine, worldH)
            drawCreditOrbs(engine)
            drawPowerUps(engine, textPaint)
            drawMissiles(engine)
            drawBullets(engine)
            drawEnemies(engine)
            if (engine.player.lives > 0 || engine.phase != GamePhase.GAME_OVER) {
                drawDrones(engine)
                drawPlayer(engine)
            }
            drawParticles(engine)
            drawFloatingTexts(engine, textPaint, glowPaint)
        }

        // Overdrive slow-mo golden/violet edge tint
        if (engine.player.overdriveTimer > 0f) {
            val odAlpha = (engine.player.overdriveTimer / GameConstants.OVERDRIVE_DURATION).coerceIn(0f, 1f)
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, Color(0x55FACC15).copy(alpha = 0.24f * odAlpha)),
                    center = Offset(size.width / 2f, size.height / 2f),
                    radius = size.height * 0.72f
                )
            )
        }

        // Damage red vignette
        if (engine.hitVignetteAlpha > 0.01f) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, Color(0xFFFF204E).copy(alpha = engine.hitVignetteAlpha * 0.55f)),
                    center = Offset(size.width / 2f, size.height / 2f),
                    radius = size.height * 0.65f
                )
            )
        }

        // Screen flash
        val flash = engine.flashAlpha
        if (flash > 0.01f) {
            drawRect(color = NeonColors.Cyan.copy(alpha = (flash * 0.34f).coerceIn(0f, 0.34f)))
        }
    }
}

private fun DrawScope.drawNebulas(engine: GameEngine, colorA: Color, colorB: Color) {
    for (n in engine.nebulas) {
        val base = if (n.isPrimary) colorA else colorB
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(base.copy(alpha = base.alpha * n.alpha * 1.4f), Color.Transparent),
                center = Offset(n.x, n.y),
                radius = n.radius
            ),
            radius = n.radius,
            center = Offset(n.x, n.y)
        )
    }
}

private fun DrawScope.drawNeonGrid(worldW: Float, worldH: Float, offset: Float, lineColor: Color) {
    val cols = 6
    val colStep = worldW / cols
    for (i in 0..cols) {
        val x = i * colStep
        drawLine(lineColor, Offset(x, 0f), Offset(x, worldH), strokeWidth = 2f)
    }
    val step = 120f
    var y = offset - step
    while (y < worldH + step) {
        val fade = (y / worldH).coerceIn(0.18f, 1f)
        drawLine(lineColor.copy(alpha = lineColor.alpha * fade), Offset(0f, y), Offset(worldW, y), strokeWidth = 2f)
        y += step
    }
}

private fun DrawScope.drawStars(engine: GameEngine) {
    for (s in engine.stars) {
        val c = Color(s.colorArgb).copy(alpha = s.alpha)
        if (s.size > 3.2f) {
            drawCircle(c.copy(alpha = s.alpha * 0.25f), s.size * 2.8f, Offset(s.x, s.y))
        }
        drawCircle(c, s.size, Offset(s.x, s.y))
    }
}

private fun DrawScope.drawSpeedLines(engine: GameEngine) {
    val activeOverdrive = engine.player.overdriveTimer > 0f
    val col = if (activeOverdrive) NeonColors.Amber else NeonColors.Cyan
    for (sl in engine.speedLines) {
        val a = if (activeOverdrive) sl.alpha * 1.7f else sl.alpha * 0.65f
        drawLine(
            color = col.copy(alpha = a.coerceIn(0f, 0.5f)),
            start = Offset(sl.x, sl.y),
            end = Offset(sl.x, sl.y + sl.length * (if (activeOverdrive) 1.6f else 1f)),
            strokeWidth = if (activeOverdrive) 3.5f else 2f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawShockwaves(engine: GameEngine) {
    for (sw in engine.shockwaves) {
        val t = (sw.life / sw.maxLife).coerceIn(0f, 1f)
        val col = Color(sw.colorArgb)
        drawCircle(col.copy(alpha = t * 0.35f), sw.radius, Offset(sw.x, sw.y), style = Stroke(sw.strokeWidth * t * 2.1f))
        drawCircle(col.copy(alpha = t * 0.92f), sw.radius, Offset(sw.x, sw.y), style = Stroke((sw.strokeWidth * t).coerceAtLeast(1.5f)))
    }
}

private fun DrawScope.drawLaserBeams(engine: GameEngine, worldH: Float) {
    for (beam in engine.laserBeams) {
        val col = Color(beam.colorArgb)
        if (beam.warningTimer > 0f) {
            val pulse = 0.45f + 0.55f * abs(sin(engine.worldTime * 22f))
            drawLine(
                color = col.copy(alpha = 0.72f * pulse),
                start = Offset(beam.x, beam.yStart),
                end = Offset(beam.x, worldH),
                strokeWidth = 4f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(22f, 18f), -engine.worldTime * 180f)
            )
            // Warning target node at emitter
            drawCircle(col.copy(alpha = 0.4f * pulse), 20f + pulse * 10f, Offset(beam.x, beam.yStart))
        } else {
            // Blinding active plasma beam
            drawLine(col.copy(alpha = 0.32f), Offset(beam.x, beam.yStart), Offset(beam.x, worldH), beam.width * 2.0f, StrokeCap.Round)
            drawLine(col, Offset(beam.x, beam.yStart), Offset(beam.x, worldH), beam.width, StrokeCap.Round)
            drawLine(Color.White, Offset(beam.x, beam.yStart), Offset(beam.x, worldH), beam.width * 0.42f, StrokeCap.Round)
        }
    }
}

private fun DrawScope.drawCreditOrbs(engine: GameEngine) {
    for (c in engine.creditOrbs) {
        val pulse = 1f + sin(c.age * 10f) * 0.14f
        val r = 13f * pulse
        drawCircle(NeonColors.Amber.copy(alpha = 0.28f), r * 1.9f, Offset(c.x, c.y))
        withTransform({
            translate(c.x, c.y)
            rotate(c.age * 150f, Offset.Zero)
        }) {
            val diamond = Path().apply {
                moveTo(0f, -r)
                lineTo(r * 0.78f, 0f)
                lineTo(0f, r)
                lineTo(-r * 0.78f, 0f)
                close()
            }
            drawPath(diamond, NeonColors.Amber)
            drawPath(diamond, Color.White, style = Stroke(2f))
        }
    }
}

private fun DrawScope.drawMissiles(engine: GameEngine) {
    for (m in engine.missiles) {
        // Glowing smoke trail
        for (i in 1 until m.trail.size) {
            val t = i.toFloat() / m.trail.size
            drawLine(
                color = NeonColors.Red.copy(alpha = t * 0.65f),
                start = Offset(m.trail[i - 1].x, m.trail[i - 1].y),
                end = Offset(m.trail[i].x, m.trail[i].y),
                strokeWidth = 4f + t * 8f,
                cap = StrokeCap.Round
            )
        }
        withTransform({
            translate(m.x, m.y)
            rotate(m.angle * 57.2958f + 90f, Offset.Zero)
        }) {
            val body = Path().apply {
                moveTo(0f, -18f)
                lineTo(9f, 10f)
                lineTo(0f, 6f)
                lineTo(-9f, 10f)
                close()
            }
            drawPath(body, NeonColors.Amber.copy(alpha = 0.4f), style = Stroke(8f))
            drawPath(body, Color.White)
            drawPath(body, NeonColors.Red, style = Stroke(2.5f))
        }
    }
}

private fun DrawScope.drawDrones(engine: GameEngine) {
    for ((dx, dy) in engine.dronePositions()) {
        drawCircle(NeonColors.Violet.copy(alpha = 0.25f), 26f, Offset(dx, dy))
        withTransform({
            translate(dx, dy)
            rotate(engine.worldTime * 120f, Offset.Zero)
        }) {
            val ring = Path().apply {
                for (i in 0 until 4) {
                    val a = i * (PI / 2.0)
                    val px = (cos(a) * 16f).toFloat()
                    val py = (sin(a) * 16f).toFloat()
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            drawPath(ring, Color(0xFF170B33))
            drawPath(ring, NeonColors.Violet, style = Stroke(3.2f))
        }
        drawCircle(Color.White, 5f, Offset(dx, dy))
    }
}

private fun DrawScope.drawPlayer(engine: GameEngine) {
    val p = engine.player
    if (p.invulnerableTimer > 0f && ((engine.worldTime * 16f).toInt() % 2 == 0)) return

    val primaryOverride = when {
        p.overdriveTimer > 0f -> NeonColors.Amber
        p.rapidFireTimer > 0f -> NeonColors.Amber
        else -> null
    }
    val flameLen = 34f + sin(p.thrusterPhase) * 14f
    val bankScaleX = 1f - abs(p.tilt) * 0.20f

    withTransform({
        translate(left = p.x, top = p.y)
        rotate(degrees = p.tilt * 14f, pivot = Offset.Zero)
        scale(scaleX = bankScaleX, scaleY = 1f, pivot = Offset.Zero)
    }) {
        drawShipModel(engine.loadout.ship, primaryOverride = primaryOverride, flameLength = flameLen)
    }

    if (p.hasShield) {
        val pulse = 1f + sin(engine.worldTime * 8f) * 0.06f
        val r = 66f * pulse
        drawCircle(NeonColors.Emerald.copy(alpha = 0.14f), r, Offset(p.x, p.y))
        drawCircle(NeonColors.Emerald.copy(alpha = 0.85f), r, Offset(p.x, p.y), style = Stroke(4f))
        withTransform({ rotate(engine.worldTime * 95f, Offset(p.x, p.y)) }) {
            drawArc(Color.White.copy(alpha = 0.72f), 0f, 65f, false, Offset(p.x - r - 6f, p.y - r - 6f), Size((r + 6f) * 2f, (r + 6f) * 2f), style = Stroke(3.5f, cap = StrokeCap.Round))
            drawArc(Color.White.copy(alpha = 0.72f), 180f, 65f, false, Offset(p.x - r - 6f, p.y - r - 6f), Size((r + 6f) * 2f, (r + 6f) * 2f), style = Stroke(3.5f, cap = StrokeCap.Round))
        }
    }
}

private fun DrawScope.drawBullets(engine: GameEngine) {
    for (b in engine.bullets) drawBullet(b)
}

private fun DrawScope.drawBullet(b: Bullet) {
    val c = Color(b.colorArgb)
    if (b.fromPlayer) {
        val len = 34f
        drawLine(c.copy(alpha = 0.34f), Offset(b.x, b.y + len * 0.65f), Offset(b.x - b.vx * 0.015f, b.y - len * 0.65f), b.radius * 2.6f, StrokeCap.Round)
        drawLine(c, Offset(b.x, b.y + len * 0.5f), Offset(b.x - b.vx * 0.012f, b.y - len * 0.5f), b.radius * 1.15f, StrokeCap.Round)
        drawLine(Color.White, Offset(b.x, b.y + len * 0.25f), Offset(b.x, b.y - len * 0.35f), b.radius * 0.5f, StrokeCap.Round)
    } else {
        drawCircle(c.copy(alpha = 0.32f), b.radius * 2.1f, Offset(b.x, b.y))
        drawCircle(c, b.radius, Offset(b.x, b.y))
        drawCircle(Color.White, b.radius * 0.48f, Offset(b.x, b.y))
    }
}

private fun DrawScope.drawEnemies(engine: GameEngine) {
    for (e in engine.enemies) {
        when (e.type) {
            EnemyType.SCOUT -> drawScout(e)
            EnemyType.CHASER -> drawChaser(e)
            EnemyType.SNIPER -> drawSniper(e)
            EnemyType.SPLITTER -> drawSplitter(e)
            EnemyType.INTERCEPTOR -> drawInterceptor(e)
            EnemyType.TANK -> drawTank(e)
            EnemyType.ASTEROID -> drawAsteroid(e)
            EnemyType.MINI_BOSS -> drawMiniBoss(e, engine.worldTime)
            EnemyType.BOSS -> drawBoss(e, engine.worldTime)
        }
    }
}

private fun DrawScope.drawScout(e: Enemy) {
    val c = if (e.hitFlashTimer > 0f) Color.White else NeonColors.Magenta
    withTransform({ translate(e.x, e.y) }) {
        val path = Path().apply {
            moveTo(0f, e.radius + 6f)
            lineTo(e.radius, -e.radius * 0.7f)
            lineTo(0f, -e.radius * 0.25f)
            lineTo(-e.radius, -e.radius * 0.7f)
            close()
        }
        drawPath(path, c.copy(alpha = 0.3f), style = Stroke(12f))
        drawPath(path, Color(0xFF21071C))
        drawPath(path, c, style = Stroke(4f))
        drawCircle(Color.White, 6f, Offset.Zero)
    }
}

private fun DrawScope.drawChaser(e: Enemy) {
    val c = if (e.hitFlashTimer > 0f) Color.White else NeonColors.Red
    withTransform({
        translate(e.x, e.y)
        rotate(e.rotation, Offset.Zero)
    }) {
        val path = Path().apply {
            moveTo(0f, e.radius + 10f)
            lineTo(e.radius * 0.75f, -e.radius)
            lineTo(0f, -e.radius * 0.55f)
            lineTo(-e.radius * 0.75f, -e.radius)
            close()
        }
        drawPath(path, c.copy(alpha = 0.34f), style = Stroke(11f))
        drawPath(path, Color(0xFF2A050C))
        drawPath(path, c, style = Stroke(4f))
        drawCircle(NeonColors.Amber, 6f, Offset(0f, 4f))
    }
}

private fun DrawScope.drawSniper(e: Enemy) {
    val c = if (e.hitFlashTimer > 0f) Color.White else NeonColors.Cyan
    withTransform({ translate(e.x, e.y) }) {
        val path = Path().apply {
            moveTo(0f, e.radius + 12f)
            lineTo(e.radius * 0.45f, 0f)
            lineTo(e.radius * 1.15f, -e.radius * 0.45f)
            lineTo(e.radius * 0.35f, -e.radius * 0.9f)
            lineTo(-e.radius * 0.35f, -e.radius * 0.9f)
            lineTo(-e.radius * 1.15f, -e.radius * 0.45f)
            lineTo(-e.radius * 0.45f, 0f)
            close()
        }
        drawPath(path, c.copy(alpha = 0.32f), style = Stroke(12f))
        drawPath(path, Color(0xFF061E26))
        drawPath(path, c, style = Stroke(4f))
        drawCircle(NeonColors.Red, 8f, Offset(0f, e.radius * 0.35f))
    }
}

private fun DrawScope.drawSplitter(e: Enemy) {
    val c = if (e.hitFlashTimer > 0f) Color.White else NeonColors.Emerald
    withTransform({
        translate(e.x, e.y)
        rotate(e.rotation, Offset.Zero)
    }) {
        val path = Path().apply {
            for (i in 0 until 4) {
                val a = i * (PI / 2.0)
                val px = (cos(a) * e.radius).toFloat()
                val py = (sin(a) * e.radius).toFloat()
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }
        drawPath(path, c.copy(alpha = 0.3f), style = Stroke(12f))
        drawPath(path, Color(0xFF062115))
        drawPath(path, c, style = Stroke(4.2f))
        drawCircle(Color.White, 7f, Offset(-9f, 0f))
        drawCircle(Color.White, 7f, Offset(9f, 0f))
    }
}

private fun DrawScope.drawInterceptor(e: Enemy) {
    val c = if (e.hitFlashTimer > 0f) Color.White else NeonColors.Violet
    withTransform({ translate(e.x, e.y) }) {
        val path = Path().apply {
            moveTo(0f, e.radius + 10f)
            lineTo(e.radius * 1.15f, -e.radius * 0.4f)
            lineTo(e.radius * 0.55f, -e.radius * 0.9f)
            lineTo(0f, -e.radius * 0.4f)
            lineTo(-e.radius * 0.55f, -e.radius * 0.9f)
            lineTo(-e.radius * 1.15f, -e.radius * 0.4f)
            close()
        }
        drawPath(path, c.copy(alpha = 0.32f), style = Stroke(12f))
        drawPath(path, Color(0xFF170B33))
        drawPath(path, c, style = Stroke(4f))
        drawCircle(NeonColors.Cyan, 7f, Offset(0f, 4f))
    }
}

private fun DrawScope.drawTank(e: Enemy) {
    val c = if (e.hitFlashTimer > 0f) Color.White else NeonColors.Amber
    withTransform({ translate(e.x, e.y) }) {
        val path = Path().apply {
            for (i in 0 until 6) {
                val angle = (i * 60.0 + 30.0) * PI / 180.0
                val px = (cos(angle) * e.radius).toFloat()
                val py = (sin(angle) * e.radius).toFloat()
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }
        drawPath(path, c.copy(alpha = 0.28f), style = Stroke(14f))
        drawPath(path, Color(0xFF231804))
        drawPath(path, c, style = Stroke(5f))
        drawCircle(c.copy(alpha = 0.4f), e.radius * 0.45f, Offset.Zero)
        drawCircle(Color.White, 10f, Offset.Zero)

        if (e.hp < e.maxHp) {
            val barW = e.radius * 1.6f
            val pct = (e.hp.toFloat() / e.maxHp.toFloat()).coerceIn(0f, 1f)
            drawRect(Color(0x99000000), Offset(-barW / 2f, -e.radius - 18f), Size(barW, 8f))
            drawRect(c, Offset(-barW / 2f, -e.radius - 18f), Size(barW * pct, 8f))
        }
    }
}

private fun DrawScope.drawAsteroid(e: Enemy) {
    val c = if (e.hitFlashTimer > 0f) Color.White else Color(0xFF7DD3FC)
    withTransform({
        translate(e.x, e.y)
        rotate(e.rotation, Offset.Zero)
    }) {
        val path = Path().apply {
            val spikes = 7
            for (i in 0 until spikes) {
                val angle = i * (2.0 * PI / spikes)
                val jitter = if (i % 2 == 0) 1.0f else 0.78f
                val px = (cos(angle) * e.radius * jitter).toFloat()
                val py = (sin(angle) * e.radius * jitter).toFloat()
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }
        drawPath(path, c.copy(alpha = 0.24f), style = Stroke(10f))
        drawPath(path, Color(0xFF0E1B2E))
        drawPath(path, c, style = Stroke(3.6f))
        drawLine(c.copy(alpha = 0.45f), Offset(-e.radius * 0.4f, -e.radius * 0.2f), Offset(e.radius * 0.3f, e.radius * 0.3f), 2.5f)
    }
}

private fun DrawScope.drawMiniBoss(e: Enemy, worldTime: Float) {
    val c = if (e.hitFlashTimer > 0f) Color.White else NeonColors.Violet
    val pulse = 1f + sin(worldTime * 8f) * 0.08f
    withTransform({ translate(e.x, e.y) }) {
        drawCircle(Brush.radialGradient(listOf(c.copy(alpha = 0.35f), Color.Transparent), Offset.Zero, e.radius * 1.7f), e.radius * 1.7f, Offset.Zero)
        withTransform({ rotate(e.rotation, Offset.Zero) }) {
            for (i in 0 until 3) {
                withTransform({ rotate(i * 120f, Offset.Zero) }) {
                    val wing = Path().apply {
                        moveTo(-18f, -e.radius * 0.72f)
                        lineTo(0f, -e.radius * 1.15f)
                        lineTo(18f, -e.radius * 0.72f)
                        close()
                    }
                    drawPath(wing, Color(0xFF1A0933))
                    drawPath(wing, NeonColors.Cyan, style = Stroke(4f))
                }
            }
        }
        val hex = Path().apply {
            for (i in 0 until 6) {
                val a = i * 60.0 * PI / 180.0
                val px = (cos(a) * e.radius * 0.82f).toFloat()
                val py = (sin(a) * e.radius * 0.82f).toFloat()
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }
        drawPath(hex, c.copy(alpha = 0.3f), style = Stroke(14f))
        drawPath(hex, Color(0xFF140729))
        drawPath(hex, c, style = Stroke(5.5f))
        drawCircle(NeonColors.Cyan.copy(alpha = 0.55f), 26f * pulse, Offset.Zero)
        drawCircle(Color.White, 13f * pulse, Offset.Zero)
    }
}

private fun DrawScope.drawBoss(e: Enemy, worldTime: Float) {
    val enraged = e.bossPhase >= 2
    val c = when {
        e.hitFlashTimer > 0f -> Color.White
        enraged -> NeonColors.Amber
        else -> NeonColors.Red
    }
    val pulse = 1f + sin(worldTime * (if (enraged) 12f else 7f)) * 0.1f

    withTransform({ translate(e.x, e.y) }) {
        // Massive reactor halo
        drawCircle(
            brush = Brush.radialGradient(listOf(c.copy(alpha = 0.42f), Color.Transparent), Offset.Zero, e.radius * 2.0f),
            radius = e.radius * 2.0f,
            center = Offset.Zero
        )
        // Outer spinning blades
        withTransform({ rotate(e.rotation, Offset.Zero) }) {
            val fins = if (enraged) 6 else 4
            val step = 360f / fins
            for (i in 0 until fins) {
                withTransform({ rotate(i * step, Offset.Zero) }) {
                    val fin = Path().apply {
                        moveTo(-22f, -e.radius * 0.78f)
                        lineTo(0f, -e.radius * 1.24f)
                        lineTo(22f, -e.radius * 0.78f)
                        close()
                    }
                    drawPath(fin, Color(0xFF280614))
                    drawPath(fin, if (enraged) NeonColors.Red else NeonColors.Magenta, style = Stroke(4.5f))
                }
            }
        }
        // Main armored octagon
        val body = Path().apply {
            for (i in 0 until 8) {
                val angle = (i * 45.0) * PI / 180.0
                val r = e.radius * 0.88f
                val px = (cos(angle) * r).toFloat()
                val py = (sin(angle) * r).toFloat()
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }
        drawPath(body, c.copy(alpha = 0.34f), style = Stroke(18f))
        drawPath(body, Color(0xFF1F0612))
        drawPath(body, c, style = Stroke(6.5f))
        // Glowing core weak point
        drawCircle((if (enraged) NeonColors.Red else NeonColors.Amber).copy(alpha = 0.55f), 40f * pulse, Offset.Zero)
        drawCircle(Color.White, 20f * pulse, Offset.Zero)
    }
}

private fun DrawScope.drawPowerUps(engine: GameEngine, paint: Paint) {
    for (p in engine.powerUps) drawPowerUp(p, paint)
}

private fun DrawScope.drawPowerUp(p: PowerUp, paint: Paint) {
    val (color, symbol) = when (p.type) {
        PowerUpType.TRIPLE -> NeonColors.Cyan to "3X"
        PowerUpType.RAPID -> NeonColors.Amber to "R+"
        PowerUpType.SHIELD -> NeonColors.Emerald to "S"
        PowerUpType.REPAIR -> NeonColors.Magenta to "+"
        PowerUpType.EMP_BOOST -> NeonColors.Violet to "E"
        PowerUpType.OVERDRIVE -> NeonColors.Amber to "OD"
    }
    val bob = sin(p.age * 6f) * 4f
    val y = p.y + bob
    val pulse = 1f + sin(p.age * 8f) * 0.08f
    val r = p.radius * pulse

    drawCircle(color.copy(alpha = 0.28f), r * 1.65f, Offset(p.x, y))
    withTransform({
        translate(p.x, y)
        rotate(sin(p.age * 3f) * 14f, Offset.Zero)
    }) {
        val diamond = Path().apply {
            moveTo(0f, -r); lineTo(r, 0f); lineTo(0f, r); lineTo(-r, 0f); close()
        }
        drawPath(diamond, Color(0xFF0A0D22))
        drawPath(diamond, color, style = Stroke(4.5f))
    }
    paint.textSize = 23f
    paint.color = android.graphics.Color.WHITE
    drawContext.canvas.nativeCanvas.drawText(symbol, p.x, y + 8f, paint)
}

private fun DrawScope.drawParticles(engine: GameEngine) {
    for (pt in engine.particles) {
        val t = (pt.life / pt.maxLife).coerceIn(0f, 1f)
        drawCircle(Color(pt.colorArgb).copy(alpha = t * 0.92f), (pt.size * t).coerceAtLeast(1.2f), Offset(pt.x, pt.y))
    }
}

private fun DrawScope.drawFloatingTexts(engine: GameEngine, textPaint: Paint, glowPaint: Paint) {
    for (ft in engine.floatingTexts) {
        val t = (ft.life / ft.maxLife).coerceIn(0f, 1f)
        val alpha = (t * 255).toInt().coerceIn(0, 255)
        val sizePx = 30f * ft.scale
        glowPaint.textSize = sizePx
        glowPaint.color = android.graphics.Color.argb((alpha * 0.65f).toInt(), 0, 0, 0)
        glowPaint.strokeWidth = 6f
        glowPaint.style = Paint.Style.STROKE
        drawContext.canvas.nativeCanvas.drawText(ft.text, ft.x, ft.y, glowPaint)

        textPaint.textSize = sizePx
        val base = ft.colorArgb.toInt()
        textPaint.color = android.graphics.Color.argb(
            alpha,
            android.graphics.Color.red(base),
            android.graphics.Color.green(base),
            android.graphics.Color.blue(base)
        )
        drawContext.canvas.nativeCanvas.drawText(ft.text, ft.x, ft.y, textPaint)
    }
}
