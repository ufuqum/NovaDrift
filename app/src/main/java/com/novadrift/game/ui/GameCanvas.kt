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
        // Read frameTick so Compose redraws on every animation frame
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

        // Background gradient
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF0A0620),
                    NeonColors.SpaceDeep,
                    Color(0xFF050819)
                )
            )
        )

        // Subtle nebula glow spots
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x28A855F7), Color.Transparent),
                center = Offset(size.width * 0.22f, size.height * 0.26f),
                radius = size.width * 0.62f
            ),
            center = Offset(size.width * 0.22f, size.height * 0.26f),
            radius = size.width * 0.62f
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x2200F0FF), Color.Transparent),
                center = Offset(size.width * 0.80f, size.height * 0.72f),
                radius = size.width * 0.58f
            ),
            center = Offset(size.width * 0.80f, size.height * 0.72f),
            radius = size.width * 0.58f
        )

        withTransform({
            translate(left = engine.shakeX * scaleX, top = engine.shakeY * scaleY)
            scale(scaleX = scaleX, scaleY = scaleY, pivot = Offset.Zero)
        }) {
            drawNeonGrid(worldW, worldH, engine.gridOffset)
            drawStars(engine)
            drawShockwaves(engine)
            drawPowerUps(engine, textPaint)
            drawBullets(engine)
            drawEnemies(engine)
            if (engine.player.lives > 0 || engine.phase != com.novadrift.game.engine.GamePhase.GAME_OVER) {
                drawPlayer(engine)
            }
            drawParticles(engine)
            drawFloatingTexts(engine, textPaint, glowPaint)
        }

        // Screen flash for EMP / boss kill / impact
        val flash = engine.flashAlpha
        if (flash > 0.01f) {
            drawRect(color = NeonColors.Cyan.copy(alpha = (flash * 0.35f).coerceIn(0f, 0.35f)))
        }
    }
}

private fun DrawScope.drawNeonGrid(worldW: Float, worldH: Float, offset: Float) {
    val lineColor = Color(0x1600F0FF)
    val accentLine = Color(0x12A855F7)

    // Vertical cyber grid lines
    val cols = 6
    val colStep = worldW / cols
    for (i in 0..cols) {
        val x = i * colStep
        drawLine(
            color = if (i % 2 == 0) lineColor else accentLine,
            start = Offset(x, 0f),
            end = Offset(x, worldH),
            strokeWidth = 2f
        )
    }

    // Horizontal scrolling lines
    val step = 120f
    var y = offset - step
    while (y < worldH + step) {
        val fade = (y / worldH).coerceIn(0.15f, 1f)
        drawLine(
            color = Color(0x1D00F0FF).copy(alpha = 0.08f * fade),
            start = Offset(0f, y),
            end = Offset(worldW, y),
            strokeWidth = 2f
        )
        y += step
    }
}

private fun DrawScope.drawStars(engine: GameEngine) {
    for (s in engine.stars) {
        val c = Color(s.colorArgb).copy(alpha = s.alpha)
        if (s.size > 3.2f) {
            drawCircle(
                color = c.copy(alpha = s.alpha * 0.25f),
                radius = s.size * 2.8f,
                center = Offset(s.x, s.y)
            )
        }
        drawCircle(
            color = c,
            radius = s.size,
            center = Offset(s.x, s.y)
        )
    }
}

private fun DrawScope.drawShockwaves(engine: GameEngine) {
    for (sw in engine.shockwaves) {
        val t = (sw.life / sw.maxLife).coerceIn(0f, 1f)
        val col = Color(sw.colorArgb)
        drawCircle(
            color = col.copy(alpha = t * 0.35f),
            radius = sw.radius,
            center = Offset(sw.x, sw.y),
            style = Stroke(width = sw.strokeWidth * t * 2.1f)
        )
        drawCircle(
            color = col.copy(alpha = t * 0.9f),
            radius = sw.radius,
            center = Offset(sw.x, sw.y),
            style = Stroke(width = (sw.strokeWidth * t).coerceAtLeast(1.5f))
        )
    }
}

private fun DrawScope.drawPlayer(engine: GameEngine) {
    val p = engine.player
    // Blink briefly while invulnerable
    if (p.invulnerableTimer > 0f && ((engine.worldTime * 16f).toInt() % 2 == 0)) {
        return
    }

    val primaryColor = if (p.rapidFireTimer > 0f) NeonColors.Amber else NeonColors.Cyan
    val flameLen = 34f + sin(p.thrusterPhase) * 14f
    val bankScaleX = 1f - abs(p.tilt) * 0.20f

    withTransform({
        translate(left = p.x, top = p.y)
        rotate(degrees = p.tilt * 14f, pivot = Offset.Zero)
        scale(scaleX = bankScaleX, scaleY = 1f, pivot = Offset.Zero)
    }) {
        // Outer ambient halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primaryColor.copy(alpha = 0.26f), Color.Transparent),
                center = Offset.Zero,
                radius = 78f
            ),
            radius = 78f,
            center = Offset.Zero
        )

        // Thruster flames
        val flamePath = Path().apply {
            moveTo(-16f, 24f)
            lineTo(0f, 28f + flameLen * 1.15f)
            lineTo(16f, 24f)
            close()
        }
        drawPath(flamePath, color = NeonColors.Magenta.copy(alpha = 0.85f))

        val innerFlame = Path().apply {
            moveTo(-9f, 22f)
            lineTo(0f, 24f + flameLen * 0.72f)
            lineTo(9f, 22f)
            close()
        }
        drawPath(innerFlame, color = Color.White.copy(alpha = 0.92f))

        // Side wingtips glow
        val shipPath = Path().apply {
            moveTo(0f, -46f)
            lineTo(16f, -10f)
            lineTo(44f, 22f)
            lineTo(36f, 32f)
            lineTo(14f, 20f)
            lineTo(0f, 30f)
            lineTo(-14f, 20f)
            lineTo(-36f, 32f)
            lineTo(-44f, 22f)
            lineTo(-16f, -10f)
            close()
        }

        // Glow stroke
        drawPath(shipPath, color = primaryColor.copy(alpha = 0.35f), style = Stroke(width = 14f))
        // Ship fill
        drawPath(shipPath, color = Color(0xFF0A122E))
        // Bright neon rim
        drawPath(shipPath, color = primaryColor, style = Stroke(width = 4.2f))

        // Inner wing accents
        drawLine(
            color = NeonColors.Magenta,
            start = Offset(-36f, 23f),
            end = Offset(-16f, -1f),
            strokeWidth = 3f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = NeonColors.Magenta,
            start = Offset(36f, 23f),
            end = Offset(16f, -1f),
            strokeWidth = 3f,
            cap = StrokeCap.Round
        )

        // Cockpit core
        val cockpit = Path().apply {
            moveTo(0f, -24f)
            lineTo(9f, 2f)
            lineTo(0f, 12f)
            lineTo(-9f, 2f)
            close()
        }
        drawPath(cockpit, color = Color.White)
        drawPath(cockpit, color = primaryColor, style = Stroke(width = 2.5f))
    }

    // Active Shield bubble
    if (p.hasShield) {
        val pulse = 1f + sin(engine.worldTime * 8f) * 0.06f
        val r = 64f * pulse
        drawCircle(
            color = NeonColors.Emerald.copy(alpha = 0.14f),
            radius = r,
            center = Offset(p.x, p.y)
        )
        drawCircle(
            color = NeonColors.Emerald.copy(alpha = 0.85f),
            radius = r,
            center = Offset(p.x, p.y),
            style = Stroke(width = 4f)
        )
        // Rotating arcs
        withTransform({
            rotate(degrees = engine.worldTime * 90f, pivot = Offset(p.x, p.y))
        }) {
            drawArc(
                color = Color.White.copy(alpha = 0.7f),
                startAngle = 0f,
                sweepAngle = 60f,
                useCenter = false,
                topLeft = Offset(p.x - r - 6f, p.y - r - 6f),
                size = Size((r + 6f) * 2f, (r + 6f) * 2f),
                style = Stroke(width = 3.5f, cap = StrokeCap.Round)
            )
            drawArc(
                color = Color.White.copy(alpha = 0.7f),
                startAngle = 180f,
                sweepAngle = 60f,
                useCenter = false,
                topLeft = Offset(p.x - r - 6f, p.y - r - 6f),
                size = Size((r + 6f) * 2f, (r + 6f) * 2f),
                style = Stroke(width = 3.5f, cap = StrokeCap.Round)
            )
        }
    }
}

private fun DrawScope.drawBullets(engine: GameEngine) {
    for (b in engine.bullets) {
        drawBullet(b)
    }
}

private fun DrawScope.drawBullet(b: Bullet) {
    val c = Color(b.colorArgb)
    if (b.fromPlayer) {
        // Elongated neon plasma bolt
        val len = 30f
        drawLine(
            color = c.copy(alpha = 0.35f),
            start = Offset(b.x, b.y + len * 0.6f),
            end = Offset(b.x - b.vx * 0.015f, b.y - len * 0.6f),
            strokeWidth = b.radius * 2.5f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = c,
            start = Offset(b.x, b.y + len * 0.5f),
            end = Offset(b.x - b.vx * 0.012f, b.y - len * 0.5f),
            strokeWidth = b.radius * 1.1f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color.White,
            start = Offset(b.x, b.y + len * 0.25f),
            end = Offset(b.x, b.y - len * 0.35f),
            strokeWidth = b.radius * 0.5f,
            cap = StrokeCap.Round
        )
    } else {
        // Glowing enemy plasma orb
        drawCircle(
            color = c.copy(alpha = 0.32f),
            radius = b.radius * 2.1f,
            center = Offset(b.x, b.y)
        )
        drawCircle(
            color = c,
            radius = b.radius,
            center = Offset(b.x, b.y)
        )
        drawCircle(
            color = Color.White,
            radius = b.radius * 0.48f,
            center = Offset(b.x, b.y)
        )
    }
}

private fun DrawScope.drawEnemies(engine: GameEngine) {
    for (e in engine.enemies) {
        when (e.type) {
            EnemyType.SCOUT -> drawScout(e)
            EnemyType.INTERCEPTOR -> drawInterceptor(e)
            EnemyType.TANK -> drawTank(e)
            EnemyType.ASTEROID -> drawAsteroid(e)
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
        drawCircle(Color.White, radius = 6f, center = Offset(0f, 0f))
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
        drawCircle(NeonColors.Cyan, radius = 7f, center = Offset(0f, 4f))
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
        drawCircle(c.copy(alpha = 0.4f), radius = e.radius * 0.45f, center = Offset.Zero)
        drawCircle(Color.White, radius = 10f, center = Offset.Zero)

        // Compact HP bar above tank when damaged
        if (e.hp < e.maxHp) {
            val barW = e.radius * 1.6f
            val pct = (e.hp.toFloat() / e.maxHp.toFloat()).coerceIn(0f, 1f)
            drawRect(
                color = Color(0x99000000),
                topLeft = Offset(-barW / 2f, -e.radius - 18f),
                size = Size(barW, 8f)
            )
            drawRect(
                color = c,
                topLeft = Offset(-barW / 2f, -e.radius - 18f),
                size = Size(barW * pct, 8f)
            )
        }
    }
}

private fun DrawScope.drawAsteroid(e: Enemy) {
    val c = if (e.hitFlashTimer > 0f) Color.White else Color(0xFF7DD3FC)
    withTransform({
        translate(e.x, e.y)
        rotate(e.rotation, pivot = Offset.Zero)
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

private fun DrawScope.drawBoss(e: Enemy, worldTime: Float) {
    val c = if (e.hitFlashTimer > 0f) Color.White else NeonColors.Red
    val pulse = 1f + sin(worldTime * 7f) * 0.08f
    withTransform({
        translate(e.x, e.y)
    }) {
        // Massive reactor halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c.copy(alpha = 0.38f), Color.Transparent),
                center = Offset.Zero,
                radius = e.radius * 1.9f
            ),
            radius = e.radius * 1.9f,
            center = Offset.Zero
        )

        // Orbiting armor fins
        withTransform({ rotate(e.rotation, Offset.Zero) }) {
            for (i in 0 until 4) {
                withTransform({ rotate(i * 90f, Offset.Zero) }) {
                    val fin = Path().apply {
                        moveTo(-22f, -e.radius * 0.78f)
                        lineTo(0f, -e.radius * 1.18f)
                        lineTo(22f, -e.radius * 0.78f)
                        close()
                    }
                    drawPath(fin, Color(0xFF280614))
                    drawPath(fin, NeonColors.Magenta, style = Stroke(4.5f))
                }
            }
        }

        // Main armored octagon
        val body = Path().apply {
            for (i in 0 until 8) {
                val angle = (i * 45.0) * PI / 180.0
                val r = e.radius * 0.86f
                val px = (cos(angle) * r).toFloat()
                val py = (sin(angle) * r).toFloat()
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }
        drawPath(body, c.copy(alpha = 0.32f), style = Stroke(18f))
        drawPath(body, Color(0xFF1F0612))
        drawPath(body, c, style = Stroke(6f))

        // Inner pulsing core
        drawCircle(
            color = NeonColors.Amber.copy(alpha = 0.5f),
            radius = 36f * pulse,
            center = Offset.Zero
        )
        drawCircle(
            color = Color.White,
            radius = 18f * pulse,
            center = Offset.Zero
        )
    }
}

private fun DrawScope.drawPowerUps(engine: GameEngine, paint: Paint) {
    for (p in engine.powerUps) {
        drawPowerUp(p, paint)
    }
}

private fun DrawScope.drawPowerUp(p: PowerUp, paint: Paint) {
    val (color, symbol) = when (p.type) {
        PowerUpType.TRIPLE -> NeonColors.Cyan to "3X"
        PowerUpType.RAPID -> NeonColors.Amber to "R+"
        PowerUpType.SHIELD -> NeonColors.Emerald to "S"
        PowerUpType.REPAIR -> NeonColors.Magenta to "+"
        PowerUpType.EMP_BOOST -> NeonColors.Violet to "E"
    }
    val bob = sin(p.age * 6f) * 4f
    val y = p.y + bob
    val pulse = 1f + sin(p.age * 8f) * 0.08f
    val r = p.radius * pulse

    // Glow aura
    drawCircle(
        color = color.copy(alpha = 0.25f),
        radius = r * 1.65f,
        center = Offset(p.x, y)
    )

    withTransform({
        translate(p.x, y)
        rotate(sin(p.age * 3f) * 14f, Offset.Zero)
    }) {
        val diamond = Path().apply {
            moveTo(0f, -r)
            lineTo(r, 0f)
            lineTo(0f, r)
            lineTo(-r, 0f)
            close()
        }
        drawPath(diamond, Color(0xFF0A0D22))
        drawPath(diamond, color, style = Stroke(4.5f))
    }

    paint.textSize = 24f
    paint.color = android.graphics.Color.WHITE
    drawContext.canvas.nativeCanvas.drawText(symbol, p.x, y + 8.5f, paint)
}

private fun DrawScope.drawParticles(engine: GameEngine) {
    for (pt in engine.particles) {
        val t = (pt.life / pt.maxLife).coerceIn(0f, 1f)
        val c = Color(pt.colorArgb)
        drawCircle(
            color = c.copy(alpha = t * 0.9f),
            radius = (pt.size * t).coerceAtLeast(1.2f),
            center = Offset(pt.x, pt.y)
        )
    }
}

private fun DrawScope.drawFloatingTexts(
    engine: GameEngine,
    textPaint: Paint,
    glowPaint: Paint
) {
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
