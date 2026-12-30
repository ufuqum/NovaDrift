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

        // Deep cosmic sector gradient
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(sector.bgTopArgb),
                    NeonColors.SpaceDeep,
                    Color(sector.bgBottomArgb)
                )
            )
        )

        withTransform({
            translate(left = engine.shakeX * scaleX, top = engine.shakeY * scaleY)
            scale(scaleX = scaleX, scaleY = scaleY, pivot = Offset.Zero)
        }) {
            // Layer 1: Distant nebulas & ringed planet
            drawNebulas(engine, Color(sector.nebulaAArgb), Color(sector.nebulaBArgb))
            drawDistantPlanet(worldW, worldH, engine.worldTime, Color(sector.nebulaAArgb), Color(sector.nebulaBArgb))

            // Layer 2: Perspective space grid & starfield
            drawPerspectiveGrid(worldW, worldH, engine.gridOffset, Color(sector.gridColorArgb))
            drawStars(engine)
            drawComets(engine)
            drawSpeedLines(engine)

            // Layer 3: Combat VFX & entities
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
            drawDebris(engine)
            drawFloatingTexts(engine, textPaint, glowPaint)
        }

        // Overdrive slow-mo golden rim vignette
        if (engine.player.overdriveTimer > 0f) {
            val odAlpha = (engine.player.overdriveTimer / GameConstants.OVERDRIVE_DURATION).coerceIn(0f, 1f)
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, Color(0x66FACC15).copy(alpha = 0.28f * odAlpha)),
                    center = Offset(size.width / 2f, size.height / 2f),
                    radius = size.height * 0.72f
                )
            )
        }

        // Damage red vignette
        if (engine.hitVignetteAlpha > 0.01f) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, Color(0xFFFF204E).copy(alpha = engine.hitVignetteAlpha * 0.58f)),
                    center = Offset(size.width / 2f, size.height / 2f),
                    radius = size.height * 0.65f
                )
            )
        }

        // Critical lives warning: pulsing red rim when on the last life
        if (engine.phase == GamePhase.PLAYING && engine.player.lives == 1 && !engine.player.hasShield) {
            val pulse = 0.5f + 0.5f * sin(engine.worldTime * 3.2f)
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0xFFFF204E).copy(alpha = 0.10f + 0.13f * pulse)
                    ),
                    center = Offset(size.width / 2f, size.height / 2f),
                    radius = size.height * 0.62f
                )
            )
        }

        // Crisp subtle edge vignette for depth
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, Color(0x8802030A)),
                center = Offset(size.width / 2f, size.height * 0.45f),
                radius = size.height * 0.85f
            )
        )

        // Faint CRT scanlines for retro-arcade mood
        val scanColor = Color(0x12000000)
        var scanY = 0f
        while (scanY < size.height) {
            drawRect(color = scanColor, topLeft = Offset(0f, scanY), size = Size(size.width, 2.5f))
            scanY += 9f
        }

        val flash = engine.flashAlpha
        if (flash > 0.01f) {
            drawRect(color = NeonColors.Cyan.copy(alpha = (flash * 0.34f).coerceIn(0f, 0.34f)))
        }
    }
}

private fun DrawScope.drawDistantPlanet(
    worldW: Float,
    worldH: Float,
    worldTime: Float,
    accentA: Color,
    accentB: Color
) {
    val cx = worldW * 0.78f
    val cy = worldH * 0.21f + sin(worldTime * 0.14f) * 14f
    val r = 175f

    // Back ring half
    withTransform({
        translate(cx, cy)
        rotate(-22f, Offset.Zero)
    }) {
        drawArc(
            color = accentB.copy(alpha = 0.24f),
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(-r * 1.95f, -r * 0.38f),
            size = Size(r * 3.9f, r * 0.76f),
            style = Stroke(width = 22f)
        )
    }

    // Atmospheric outer halo
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(accentB.copy(alpha = 0.26f), accentA.copy(alpha = 0.08f), Color.Transparent),
            center = Offset(cx, cy),
            radius = r * 1.65f
        ),
        radius = r * 1.65f,
        center = Offset(cx, cy)
    )

    // Planet body with crescent lighting
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF282056),
                Color(0xFF0E0B28),
                Color(0xFF04030F)
            ),
            center = Offset(cx - r * 0.38f, cy - r * 0.36f),
            radius = r * 1.4f
        ),
        radius = r,
        center = Offset(cx, cy)
    )

    // Rim highlight arc
    drawArc(
        color = accentB.copy(alpha = 0.55f),
        startAngle = 195f,
        sweepAngle = 115f,
        useCenter = false,
        topLeft = Offset(cx - r, cy - r),
        size = Size(r * 2f, r * 2f),
        style = Stroke(width = 4.5f, cap = StrokeCap.Round)
    )

    // Front ring half
    withTransform({
        translate(cx, cy)
        rotate(-22f, Offset.Zero)
    }) {
        drawArc(
            color = accentB.copy(alpha = 0.38f),
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(-r * 1.95f, -r * 0.38f),
            size = Size(r * 3.9f, r * 0.76f),
            style = Stroke(width = 22f)
        )
        drawArc(
            color = Color.White.copy(alpha = 0.25f),
            startAngle = 12f,
            sweepAngle = 156f,
            useCenter = false,
            topLeft = Offset(-r * 1.82f, -r * 0.33f),
            size = Size(r * 3.64f, r * 0.66f),
            style = Stroke(width = 3f)
        )
    }
}

private fun DrawScope.drawNebulas(engine: GameEngine, colorA: Color, colorB: Color) {
    for (n in engine.nebulas) {
        val base = if (n.isPrimary) colorA else colorB
        // Slow cosmic breathing so the sky never feels frozen
        val breathe = 0.82f + 0.18f * sin(engine.worldTime * 0.45f + n.x * 0.012f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(base.copy(alpha = base.alpha * n.alpha * 1.55f * breathe), Color.Transparent),
                center = Offset(n.x, n.y),
                radius = n.radius
            ),
            radius = n.radius,
            center = Offset(n.x, n.y)
        )
    }
}

private fun DrawScope.drawPerspectiveGrid(worldW: Float, worldH: Float, offset: Float, lineColor: Color) {
    val vanishX = worldW / 2f
    val vanishY = -worldH * 0.28f

    // Radial perspective lanes
    val lanes = 8
    for (i in 0..lanes) {
        val t = i.toFloat() / lanes
        val bottomX = -worldW * 0.35f + t * worldW * 1.7f
        val laneAlpha = (0.35f + 0.65f * (1f - abs(t - 0.5f) * 2f)).coerceIn(0.2f, 1f)
        drawLine(
            color = lineColor.copy(alpha = lineColor.alpha * laneAlpha * 0.85f),
            start = Offset(vanishX, 0f),
            end = Offset(bottomX, worldH),
            strokeWidth = 2f
        )
    }

    // Scrolling horizontal depth bars
    val step = 120f
    var y = offset - step
    while (y < worldH + step) {
        val depth = (y / worldH).coerceIn(0f, 1f)
        val curvedY = y * (0.68f + 0.32f * depth)
        drawLine(
            color = lineColor.copy(alpha = lineColor.alpha * (0.15f + 0.85f * depth)),
            start = Offset(0f, curvedY),
            end = Offset(worldW, curvedY),
            strokeWidth = 1.4f + depth * 1.4f
        )
        y += step
    }
}

private fun DrawScope.drawStars(engine: GameEngine) {
    for (s in engine.stars) {
        val twinkle = 0.72f + 0.28f * sin(engine.worldTime * 4.5f + s.x * 0.1f)
        val c = Color(s.colorArgb).copy(alpha = (s.alpha * twinkle).coerceIn(0f, 1f))
        if (s.size > 3.1f) {
            drawCircle(c.copy(alpha = c.alpha * 0.26f), s.size * 3.0f, Offset(s.x, s.y))
            // Subtle cross star flare
            val arm = s.size * 3.2f
            drawLine(c.copy(alpha = c.alpha * 0.55f), Offset(s.x - arm, s.y), Offset(s.x + arm, s.y), 1.4f)
            drawLine(c.copy(alpha = c.alpha * 0.55f), Offset(s.x, s.y - arm), Offset(s.x, s.y + arm), 1.4f)
        }
        drawCircle(c, s.size, Offset(s.x, s.y))
    }
}

private fun DrawScope.drawComets(engine: GameEngine) {
    for (c in engine.comets) {
        val t = (c.life / c.maxLife).coerceIn(0f, 1f)
        // Ease in, ease out over the streak's lifetime
        val fade = sin((1f - t) * PI.toFloat()).coerceIn(0f, 1f)
        val col = Color(c.colorArgb)
        val tailX = c.x - c.vx * 0.32f
        val tailY = c.y - c.vy * 0.32f
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(col.copy(alpha = 0.60f * fade), Color.Transparent),
                start = Offset(c.x, c.y),
                end = Offset(tailX, tailY)
            ),
            start = Offset(c.x, c.y),
            end = Offset(tailX, tailY),
            strokeWidth = 3.4f,
            cap = StrokeCap.Round
        )
        drawCircle(col.copy(alpha = 0.30f * fade), 8f, Offset(c.x, c.y))
        drawCircle(col.copy(alpha = 0.92f * fade), 3.4f, Offset(c.x, c.y))
    }
}

private fun DrawScope.drawSpeedLines(engine: GameEngine) {
    val activeOverdrive = engine.player.overdriveTimer > 0f
    val col = if (activeOverdrive) NeonColors.Amber else NeonColors.Cyan
    for (sl in engine.speedLines) {
        val a = if (activeOverdrive) sl.alpha * 1.8f else sl.alpha * 0.6f
        drawLine(
            color = col.copy(alpha = a.coerceIn(0f, 0.52f)),
            start = Offset(sl.x, sl.y),
            end = Offset(sl.x, sl.y + sl.length * (if (activeOverdrive) 1.7f else 1f)),
            strokeWidth = if (activeOverdrive) 3.8f else 2f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawDebris(engine: GameEngine) {
    for (d in engine.debris) {
        val t = (d.life / d.maxLife).coerceIn(0f, 1f)
        val col = Color(d.colorArgb).copy(alpha = 0.30f + 0.70f * t)
        withTransform({
            translate(d.x, d.y)
            rotate(d.rotation, Offset.Zero)
        }) {
            val shard = Path().apply {
                moveTo(-d.size, -d.size * 0.4f)
                lineTo(d.size * 0.92f, -d.size * 0.22f)
                lineTo(d.size * 0.34f, d.size * 0.95f)
                close()
            }
            drawPath(shard, Color(0xFF2A3350).copy(alpha = t))
            drawPath(shard, col, style = Stroke(2.3f, cap = StrokeCap.Round))
        }
    }
}

private fun DrawScope.drawShockwaves(engine: GameEngine) {
    for (sw in engine.shockwaves) {
        val t = (sw.life / sw.maxLife).coerceIn(0f, 1f)
        val col = Color(sw.colorArgb)
        drawCircle(col.copy(alpha = t * 0.34f), sw.radius, Offset(sw.x, sw.y), style = Stroke(sw.strokeWidth * t * 2.2f))
        drawCircle(col.copy(alpha = t * 0.92f), sw.radius, Offset(sw.x, sw.y), style = Stroke((sw.strokeWidth * t).coerceAtLeast(1.5f)))
        drawCircle(Color.White.copy(alpha = t * 0.55f), sw.radius * 0.94f, Offset(sw.x, sw.y), style = Stroke((sw.strokeWidth * t * 0.35f).coerceAtLeast(1f)))
    }
}

private fun DrawScope.drawLaserBeams(engine: GameEngine, worldH: Float) {
    for (beam in engine.laserBeams) {
        val col = Color(beam.colorArgb)
        if (beam.warningTimer > 0f) {
            val pulse = 0.45f + 0.55f * abs(sin(engine.worldTime * 24f))
            drawLine(
                color = col.copy(alpha = 0.78f * pulse),
                start = Offset(beam.x, beam.yStart),
                end = Offset(beam.x, worldH),
                strokeWidth = 4.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(24f, 16f), -engine.worldTime * 220f)
            )
            drawCircle(col.copy(alpha = 0.45f * pulse), 22f + pulse * 12f, Offset(beam.x, beam.yStart))
            drawCircle(Color.White.copy(alpha = 0.9f * pulse), 9f, Offset(beam.x, beam.yStart))
        } else {
            drawLine(col.copy(alpha = 0.32f), Offset(beam.x, beam.yStart), Offset(beam.x, worldH), beam.width * 2.3f, StrokeCap.Round)
            drawLine(col, Offset(beam.x, beam.yStart), Offset(beam.x, worldH), beam.width, StrokeCap.Round)
            drawLine(Color.White, Offset(beam.x, beam.yStart), Offset(beam.x, worldH), beam.width * 0.45f, StrokeCap.Round)
            drawCircle(Color.White, beam.width * 0.75f, Offset(beam.x, beam.yStart))
        }
    }
}

private fun DrawScope.drawCreditOrbs(engine: GameEngine) {
    for (c in engine.creditOrbs) {
        val pulse = 1f + sin(c.age * 10f) * 0.14f
        val r = 13f * pulse
        drawCircle(NeonColors.Amber.copy(alpha = 0.32f), r * 2.0f, Offset(c.x, c.y))
        withTransform({
            translate(c.x, c.y)
            rotate(c.age * 165f, Offset.Zero)
        }) {
            val diamond = Path().apply {
                moveTo(0f, -r); lineTo(r * 0.76f, 0f); lineTo(0f, r); lineTo(-r * 0.76f, 0f); close()
            }
            drawPath(diamond, Brush.verticalGradient(listOf(Color.White, NeonColors.Amber, NeonColors.Orange)))
            drawPath(diamond, Color.White, style = Stroke(1.8f))
        }
    }
}

private fun DrawScope.drawMissiles(engine: GameEngine) {
    for (m in engine.missiles) {
        for (i in 1 until m.trail.size) {
            val t = i.toFloat() / m.trail.size
            drawLine(
                color = NeonColors.Orange.copy(alpha = t * 0.75f),
                start = Offset(m.trail[i - 1].x, m.trail[i - 1].y),
                end = Offset(m.trail[i].x, m.trail[i].y),
                strokeWidth = 3f + t * 9f,
                cap = StrokeCap.Round
            )
        }
        withTransform({
            translate(m.x, m.y)
            rotate(m.angle * 57.2958f + 90f, Offset.Zero)
        }) {
            val body = Path().apply {
                moveTo(0f, -20f); lineTo(10f, 10f); lineTo(0f, 5f); lineTo(-10f, 10f); close()
            }
            drawPath(body, NeonColors.Amber.copy(alpha = 0.45f), style = Stroke(8f))
            drawPath(body, Brush.verticalGradient(listOf(Color.White, NeonColors.Red)))
            drawPath(body, NeonColors.Amber, style = Stroke(2.2f))
        }
    }
}

private fun DrawScope.drawDrones(engine: GameEngine) {
    for ((dx, dy) in engine.dronePositions()) {
        drawCircle(NeonColors.Violet.copy(alpha = 0.30f), 28f, Offset(dx, dy))
        withTransform({
            translate(dx, dy)
            rotate(engine.worldTime * 135f, Offset.Zero)
        }) {
            val ring = Path().apply {
                for (i in 0 until 4) {
                    val a = i * (PI / 2.0)
                    val px = (cos(a) * 18f).toFloat()
                    val py = (sin(a) * 18f).toFloat()
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            drawPath(ring, Brush.radialGradient(listOf(Color(0xFF3B1A7A), Color(0xFF14072A))))
            drawPath(ring, NeonColors.Violet, style = Stroke(3.4f))
        }
        drawCircle(NeonColors.Cyan, 7f, Offset(dx, dy))
        drawCircle(Color.White, 3.8f, Offset(dx, dy))
    }
}

private fun DrawScope.drawPlayer(engine: GameEngine) {
    val p = engine.player
    if (p.invulnerableTimer > 0f && ((engine.worldTime * 16f).toInt() % 2 == 0)) return

    val primaryOverride = if (p.overdriveTimer > 0f || p.rapidFireTimer > 0f) NeonColors.Amber else null
    val flameLen = 36f + sin(p.thrusterPhase) * 14f
    val bankScaleX = 1f - abs(p.tilt) * 0.20f

    withTransform({
        translate(left = p.x, top = p.y)
        rotate(degrees = p.tilt * 14f, pivot = Offset.Zero)
        scale(scaleX = bankScaleX, scaleY = 1f, pivot = Offset.Zero)
    }) {
        drawShipModel(engine.loadout.ship, primaryOverride = primaryOverride, flameLength = flameLen)
    }

    // Muzzle flash at the nose — quick white-hot pop on every volley
    if (p.muzzleFlashTimer > 0f) {
        val mf = (p.muzzleFlashTimer / 0.07f).coerceIn(0f, 1f)
        val mx = p.x
        val my = p.y - 54f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.80f * mf), Color.Transparent),
                center = Offset(mx, my),
                radius = 30f * mf + 6f
            ),
            radius = 30f * mf + 6f,
            center = Offset(mx, my)
        )
        drawLine(Color.White.copy(alpha = 0.9f * mf), Offset(mx - 13f, my), Offset(mx + 13f, my), 2.6f, StrokeCap.Round)
        drawLine(Color.White.copy(alpha = 0.9f * mf), Offset(mx, my - 13f), Offset(mx, my + 13f), 2.6f, StrokeCap.Round)
    }

    if (p.hasShield) {
        val pulse = 1f + sin(engine.worldTime * 8f) * 0.06f
        val r = 68f * pulse
        drawCircle(
            brush = Brush.radialGradient(listOf(Color.Transparent, NeonColors.Emerald.copy(alpha = 0.24f))),
            radius = r,
            center = Offset(p.x, p.y)
        )
        drawCircle(NeonColors.Emerald.copy(alpha = 0.85f), r, Offset(p.x, p.y), style = Stroke(3.8f))
        withTransform({ rotate(engine.worldTime * 100f, Offset(p.x, p.y)) }) {
            for (deg in floatArrayOf(0f, 120f, 240f)) {
                drawArc(
                    color = Color.White.copy(alpha = 0.78f),
                    startAngle = deg,
                    sweepAngle = 48f,
                    useCenter = false,
                    topLeft = Offset(p.x - r - 6f, p.y - r - 6f),
                    size = Size((r + 6f) * 2f, (r + 6f) * 2f),
                    style = Stroke(3.5f, cap = StrokeCap.Round)
                )
            }
        }
    }
}

private fun DrawScope.drawBullets(engine: GameEngine) {
    val worldTime = engine.worldTime
    for (b in engine.bullets) drawBullet(b, worldTime)
}

private fun DrawScope.drawBullet(b: Bullet, worldTime: Float) {
    val c = Color(b.colorArgb)
    if (b.fromPlayer) {
        if (b.radius > 13f) {
            // Railgun lance — heavy crackling bolt
            val len = 74f
            val flicker = 0.85f + 0.15f * sin(worldTime * 46f + b.y * 0.13f)
            drawLine(c.copy(alpha = 0.20f * flicker), Offset(b.x, b.y + len), Offset(b.x, b.y - len), b.radius * 3.4f, StrokeCap.Round)
            drawLine(c.copy(alpha = 0.95f * flicker), Offset(b.x, b.y + len * 0.8f), Offset(b.x, b.y - len * 0.8f), b.radius * 1.7f, StrokeCap.Round)
            drawLine(Color.White, Offset(b.x, b.y + len * 0.55f), Offset(b.x, b.y - len * 0.62f), b.radius * 0.8f, StrokeCap.Round)
            // Perpendicular energy crackle
            val crack = b.radius * 0.9f
            drawLine(c.copy(alpha = 0.7f * flicker), Offset(b.x - crack, b.y - len * 0.35f), Offset(b.x + crack * 0.3f, b.y - len * 0.15f), 2.2f, StrokeCap.Round)
            drawLine(c.copy(alpha = 0.7f * flicker), Offset(b.x + crack, b.y + len * 0.25f), Offset(b.x - crack * 0.3f, b.y + len * 0.45f), 2.2f, StrokeCap.Round)
        } else {
            // Plasma bolt — streaked capsule with a white-hot core
            val len = 38f
            drawLine(c.copy(alpha = 0.30f), Offset(b.x, b.y + len * 0.65f), Offset(b.x - b.vx * 0.015f, b.y - len * 0.65f), b.radius * 2.8f, StrokeCap.Round)
            drawLine(c, Offset(b.x, b.y + len * 0.5f), Offset(b.x - b.vx * 0.012f, b.y - len * 0.5f), b.radius * 1.2f, StrokeCap.Round)
            drawLine(Color.White, Offset(b.x, b.y + len * 0.25f), Offset(b.x, b.y - len * 0.38f), b.radius * 0.52f, StrokeCap.Round)
        }
    } else {
        drawCircle(c.copy(alpha = 0.34f), b.radius * 2.25f, Offset(b.x, b.y))
        drawCircle(c, b.radius, Offset(b.x, b.y))
        drawCircle(Color.White, b.radius * 0.5f, Offset(b.x, b.y))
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
            EnemyType.WEAVER -> drawWeaver(e)
            EnemyType.MINELAYER -> drawMinelayer(e, engine.worldTime)
            EnemyType.MINE -> drawMine(e, engine.worldTime)
            EnemyType.BOMBER -> drawBomber(e, engine.worldTime)
            EnemyType.SHIELDER -> drawShielder(e, engine.worldTime)
            EnemyType.MINI_BOSS -> drawMiniBoss(e, engine.worldTime)
            EnemyType.BOSS -> drawBoss(e, engine.worldTime)
        }
    }
}

private fun DrawScope.drawScout(e: Enemy) {
    val c = if (e.hitFlashTimer > 0f) Color.White else NeonColors.Magenta
    withTransform({ translate(e.x, e.y) }) {
        // Rear engine glow
        drawCircle(c.copy(alpha = 0.45f), 14f, Offset(0f, -e.radius * 0.55f))
        val path = Path().apply {
            moveTo(0f, e.radius + 8f)
            lineTo(e.radius * 1.05f, -e.radius * 0.65f)
            lineTo(e.radius * 0.35f, -e.radius * 0.35f)
            lineTo(0f, -e.radius * 0.72f)
            lineTo(-e.radius * 0.35f, -e.radius * 0.35f)
            lineTo(-e.radius * 1.05f, -e.radius * 0.65f)
            close()
        }
        drawPath(path, c.copy(alpha = 0.28f), style = Stroke(12f))
        drawPath(path, Brush.verticalGradient(listOf(Color(0xFF4A0C36), Color(0xFF1A0515))))
        drawPath(path, c, style = Stroke(3.6f))
        drawCircle(Color.White, 5.5f, Offset(0f, 3f))
    }
}

private fun DrawScope.drawChaser(e: Enemy) {
    val c = if (e.hitFlashTimer > 0f) Color.White else NeonColors.Red
    withTransform({
        translate(e.x, e.y)
        rotate(e.rotation, Offset.Zero)
    }) {
        val path = Path().apply {
            moveTo(0f, e.radius + 12f)
            lineTo(e.radius * 0.85f, -e.radius)
            lineTo(0f, -e.radius * 0.45f)
            lineTo(-e.radius * 0.85f, -e.radius)
            close()
        }
        drawPath(path, c.copy(alpha = 0.34f), style = Stroke(11f))
        drawPath(path, Brush.verticalGradient(listOf(Color(0xFF5A0A1A), Color(0xFF1F0409))))
        drawPath(path, c, style = Stroke(3.8f))
        drawCircle(NeonColors.Amber, 6.5f, Offset(0f, 5f))
    }
}

private fun DrawScope.drawSniper(e: Enemy) {
    val c = if (e.hitFlashTimer > 0f) Color.White else NeonColors.Cyan
    withTransform({ translate(e.x, e.y) }) {
        val path = Path().apply {
            moveTo(0f, e.radius + 14f)
            lineTo(e.radius * 0.45f, 0f)
            lineTo(e.radius * 1.2f, -e.radius * 0.45f)
            lineTo(e.radius * 0.35f, -e.radius * 0.92f)
            lineTo(-e.radius * 0.35f, -e.radius * 0.92f)
            lineTo(-e.radius * 1.2f, -e.radius * 0.45f)
            lineTo(-e.radius * 0.45f, 0f)
            close()
        }
        drawPath(path, c.copy(alpha = 0.32f), style = Stroke(12f))
        drawPath(path, Brush.verticalGradient(listOf(Color(0xFF0D3E4D), Color(0xFF051820))))
        drawPath(path, c, style = Stroke(3.8f))
        drawCircle(NeonColors.Red.copy(alpha = 0.55f), 12f, Offset(0f, e.radius * 0.38f))
        drawCircle(Color.White, 5f, Offset(0f, e.radius * 0.38f))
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
        drawPath(path, Brush.radialGradient(listOf(Color(0xFF145235), Color(0xFF061E13))))
        drawPath(path, c, style = Stroke(4.0f))
        drawCircle(Color.White, 6.5f, Offset(-10f, 0f))
        drawCircle(Color.White, 6.5f, Offset(10f, 0f))
    }
}

private fun DrawScope.drawInterceptor(e: Enemy) {
    val c = if (e.hitFlashTimer > 0f) Color.White else NeonColors.Violet
    withTransform({ translate(e.x, e.y) }) {
        val path = Path().apply {
            moveTo(0f, e.radius + 12f)
            lineTo(e.radius * 1.18f, -e.radius * 0.4f)
            lineTo(e.radius * 0.55f, -e.radius * 0.92f)
            lineTo(0f, -e.radius * 0.4f)
            lineTo(-e.radius * 0.55f, -e.radius * 0.92f)
            lineTo(-e.radius * 1.18f, -e.radius * 0.4f)
            close()
        }
        drawPath(path, c.copy(alpha = 0.32f), style = Stroke(12f))
        drawPath(path, Brush.verticalGradient(listOf(Color(0xFF311666), Color(0xFF120729))))
        drawPath(path, c, style = Stroke(3.8f))
        drawCircle(NeonColors.Cyan, 7.5f, Offset(0f, 4f))
        drawCircle(Color.White, 3.5f, Offset(0f, 4f))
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
        drawPath(path, Brush.radialGradient(listOf(Color(0xFF4F3409), Color(0xFF1C1203))))
        drawPath(path, c, style = Stroke(4.8f))
        // Inner armored turret ring
        drawCircle(Color(0xFF1E293B), e.radius * 0.48f, Offset.Zero)
        drawCircle(c, e.radius * 0.48f, Offset.Zero, style = Stroke(2.6f))
        drawCircle(Color.White, 9f, Offset.Zero)

        if (e.hp < e.maxHp) {
            val barW = e.radius * 1.65f
            val pct = (e.hp.toFloat() / e.maxHp.toFloat()).coerceIn(0f, 1f)
            drawRect(Color(0x99000000), Offset(-barW / 2f, -e.radius - 20f), Size(barW, 8f))
            drawRect(Brush.horizontalGradient(listOf(NeonColors.Orange, c)), Offset(-barW / 2f, -e.radius - 20f), Size(barW * pct, 8f))
        }
    }
}

private fun DrawScope.drawWeaver(e: Enemy) {
    val c = if (e.hitFlashTimer > 0f) Color.White else NeonColors.Orange
    withTransform({
        translate(e.x, e.y)
        rotate(e.rotation, Offset.Zero)
    }) {
        // Tri-blade weaving dart
        val dart = Path().apply {
            moveTo(0f, e.radius + 12f)
            quadraticBezierTo(e.radius * 0.9f, e.radius * 0.2f, e.radius * 1.25f, -e.radius * 0.72f)
            lineTo(e.radius * 0.28f, -e.radius * 0.30f)
            lineTo(0f, -e.radius * 0.85f)
            lineTo(-e.radius * 0.28f, -e.radius * 0.30f)
            lineTo(-e.radius * 1.25f, -e.radius * 0.72f)
            quadraticBezierTo(-e.radius * 0.9f, e.radius * 0.2f, 0f, e.radius + 12f)
            close()
        }
        drawPath(dart, c.copy(alpha = 0.32f), style = Stroke(11f))
        drawPath(dart, Brush.verticalGradient(listOf(Color(0xFF5A2E0B), Color(0xFF1F0F04))))
        drawPath(dart, c, style = Stroke(3.8f))
        // Central eye tracks rotation
        drawCircle(NeonColors.Red.copy(alpha = 0.75f), 8.5f, Offset.Zero)
        drawCircle(Color.White, 4f, Offset.Zero)
    }
}

private fun DrawScope.drawMinelayer(e: Enemy, worldTime: Float) {
    val c = if (e.hitFlashTimer > 0f) Color.White else NeonColors.Amber
    withTransform({ translate(e.x, e.y) }) {
        // Wide hexagonal carrier hull
        val hull = Path().apply {
            for (i in 0 until 6) {
                val a = (i * 60.0 + 30.0) * PI / 180.0
                val px = (cos(a) * e.radius).toFloat()
                val py = (sin(a) * e.radius * 0.82f).toFloat()
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }
        drawPath(hull, c.copy(alpha = 0.30f), style = Stroke(14f))
        drawPath(hull, Brush.radialGradient(listOf(Color(0xFF4F3409), Color(0xFF1A1203))))
        drawPath(hull, c, style = Stroke(4.6f))

        // Hazard chevrons on the back
        withTransform({ rotate(0f, Offset.Zero) }) {
            for (i in -1..1) {
                drawLine(
                    color = NeonColors.Orange.copy(alpha = 0.8f),
                    start = Offset(i * 16f - 8f, -e.radius * 0.34f),
                    end = Offset(i * 16f, e.radius * 0.30f),
                    strokeWidth = 4f,
                    cap = StrokeCap.Round
                )
            }
        }

        // Mine bay: pulsing release hatch under the hull
        val bayPulse = 0.6f + 0.4f * abs(sin(worldTime * 5f))
        drawCircle(Color(0xFF10131F), e.radius * 0.42f, Offset(0f, e.radius * 0.42f))
        drawCircle(NeonColors.Red.copy(alpha = bayPulse), 9f, Offset(0f, e.radius * 0.42f))
        drawCircle(Color.White, 4f, Offset(0f, e.radius * 0.42f))

        if (e.hp < e.maxHp) {
            val barW = e.radius * 1.7f
            val pct = (e.hp.toFloat() / e.maxHp.toFloat()).coerceIn(0f, 1f)
            drawRect(Color(0x99000000), Offset(-barW / 2f, -e.radius - 20f), Size(barW, 8f))
            drawRect(Brush.horizontalGradient(listOf(NeonColors.Orange, c)), Offset(-barW / 2f, -e.radius - 20f), Size(barW * pct, 8f))
        }
    }
}

private fun DrawScope.drawBomber(e: Enemy, worldTime: Float) {
    val c = if (e.hitFlashTimer > 0f) Color.White else NeonColors.Orange
    withTransform({ translate(e.x, e.y) }) {
        // Squat bomb-laden hull — wide, slow and threatening
        val hull = Path().apply {
            moveTo(0f, -e.radius * 0.72f)
            quadraticBezierTo(e.radius * 0.95f, -e.radius * 0.55f, e.radius * 0.88f, e.radius * 0.10f)
            quadraticBezierTo(e.radius * 0.72f, e.radius * 0.80f, 0f, e.radius * 0.86f)
            quadraticBezierTo(-e.radius * 0.72f, e.radius * 0.80f, -e.radius * 0.88f, e.radius * 0.10f)
            quadraticBezierTo(-e.radius * 0.95f, -e.radius * 0.55f, 0f, -e.radius * 0.72f)
            close()
        }
        drawPath(hull, c.copy(alpha = 0.30f), style = Stroke(14f))
        drawPath(hull, Brush.radialGradient(listOf(Color(0xFF4A2508), Color(0xFF160B02))))
        drawPath(hull, c, style = Stroke(4.6f))

        // Bomb bay hatch with blinking payload lights
        val blink = if (sin(worldTime * 6f) > 0f) 0.95f else 0.25f
        drawRect(Color(0xFF10131F), Offset(-e.radius * 0.5f, e.radius * 0.18f), Size(e.radius, e.radius * 0.34f))
        drawCircle(NeonColors.Red.copy(alpha = blink), 7f, Offset(-e.radius * 0.26f, e.radius * 0.35f))
        drawCircle(NeonColors.Red.copy(alpha = blink), 7f, Offset(0f, e.radius * 0.35f))
        drawCircle(NeonColors.Red.copy(alpha = blink), 7f, Offset(e.radius * 0.26f, e.radius * 0.35f))

        // Twin stubby engine pods up top
        drawLine(NeonColors.Amber, Offset(-e.radius * 0.45f, -e.radius * 0.50f), Offset(-e.radius * 0.45f, -e.radius * 0.78f), 5f, StrokeCap.Round)
        drawLine(NeonColors.Amber, Offset(e.radius * 0.45f, -e.radius * 0.50f), Offset(e.radius * 0.45f, -e.radius * 0.78f), 5f, StrokeCap.Round)

        if (e.hp < e.maxHp) {
            val barW = e.radius * 1.7f
            val pct = (e.hp.toFloat() / e.maxHp.toFloat()).coerceIn(0f, 1f)
            drawRect(Color(0x99000000), Offset(-barW / 2f, -e.radius - 20f), Size(barW, 8f))
            drawRect(Brush.horizontalGradient(listOf(NeonColors.Orange, c)), Offset(-barW / 2f, -e.radius - 20f), Size(barW * pct, 8f))
        }
    }
}

private fun DrawScope.drawShielder(e: Enemy, worldTime: Float) {
    val c = if (e.hitFlashTimer > 0f) Color.White else NeonColors.Teal
    withTransform({ translate(e.x, e.y) }) {
        // Pentagon support craft
        val hull = Path().apply {
            for (i in 0 until 5) {
                val a = (i * 72.0 - 90.0) * PI / 180.0
                val px = (cos(a) * e.radius).toFloat()
                val py = (sin(a) * e.radius).toFloat()
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }
        drawPath(hull, c.copy(alpha = 0.30f), style = Stroke(14f))
        drawPath(hull, Brush.radialGradient(listOf(Color(0xFF0B3A34), Color(0xFF04140F))))
        drawPath(hull, c, style = Stroke(4.6f))

        // Pulsing core lens
        drawCircle(Color(0xFF10131F), e.radius * 0.34f, Offset.Zero)
        drawCircle(c.copy(alpha = 0.6f + 0.4f * abs(sin(worldTime * 3f))), e.radius * 0.2f, Offset.Zero)

        // Rotating dashed shield ring while the shield is up
        if (e.shielded) {
            drawCircle(
                color = c.copy(alpha = 0.75f),
                radius = e.radius * 1.45f,
                center = Offset.Zero,
                style = Stroke(
                    width = 5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f), worldTime * 160f)
                )
            )
            drawCircle(c.copy(alpha = 0.10f), e.radius * 1.45f, Offset.Zero)
        }

        if (e.hp < e.maxHp) {
            val barW = e.radius * 1.7f
            val pct = (e.hp.toFloat() / e.maxHp.toFloat()).coerceIn(0f, 1f)
            drawRect(Color(0x99000000), Offset(-barW / 2f, -e.radius - 26f), Size(barW, 8f))
            drawRect(Brush.horizontalGradient(listOf(NeonColors.Teal, c)), Offset(-barW / 2f, -e.radius - 26f), Size(barW * pct, 8f))
        }
    }
}

private fun DrawScope.drawMine(e: Enemy, worldTime: Float) {
    val armed = e.age > 0.9f
    val c = if (e.hitFlashTimer > 0f) Color.White else NeonColors.Red
    val blinkPeriod = if (armed) 4.5f else 2.2f
    val blink = abs(sin(worldTime * blinkPeriod)).coerceIn(0f, 1f)

    withTransform({
        translate(e.x, e.y)
        rotate(e.rotation, Offset.Zero)
    }) {
        // Spiked sphere
        val spikes = 8
        val spike = Path().apply {
            for (i in 0 until spikes) {
                val a = i * (2.0 * PI / spikes)
                val px = (cos(a) * e.radius).toFloat()
                val py = (sin(a) * e.radius).toFloat()
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }
        drawCircle(Color(0xFF14161F).copy(alpha = 0.9f), e.radius * 0.92f, Offset.Zero)
        drawPath(spike, Color(0xFF2A2E3C), style = Stroke(3.4f))
        drawPath(spike, Color(0xFF3C4254), style = Stroke(1.6f))
        // Blinking proximity core
        drawCircle(c.copy(alpha = 0.35f * blink), e.radius * 1.35f, Offset.Zero)
        drawCircle(c.copy(alpha = 0.55f + 0.45f * blink), e.radius * 0.42f, Offset.Zero)
        drawCircle(Color.White, e.radius * 0.18f, Offset.Zero)
    }

    // Arming warning ring
    if (armed) {
        val warnAlpha = 0.22f + 0.22f * abs(sin(worldTime * 6f))
        drawCircle(c.copy(alpha = warnAlpha), 150f, Offset(e.x, e.y), style = Stroke(2.2f))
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
        drawPath(path, c.copy(alpha = 0.22f), style = Stroke(10f))
        drawPath(path, Brush.radialGradient(listOf(Color(0xFF23395B), Color(0xFF0B1424))))
        drawPath(path, c, style = Stroke(3.4f))
        drawCircle(Color(0x44000000), e.radius * 0.24f, Offset(-e.radius * 0.2f, -e.radius * 0.15f))
        drawCircle(Color(0x44000000), e.radius * 0.16f, Offset(e.radius * 0.28f, e.radius * 0.2f))
    }
}

private fun DrawScope.drawMiniBoss(e: Enemy, worldTime: Float) {
    val c = if (e.hitFlashTimer > 0f) Color.White else NeonColors.Violet
    val pulse = 1f + sin(worldTime * 8f) * 0.08f
    withTransform({ translate(e.x, e.y) }) {
        drawCircle(Brush.radialGradient(listOf(c.copy(alpha = 0.36f), Color.Transparent), Offset.Zero, e.radius * 1.85f), e.radius * 1.85f, Offset.Zero)
        withTransform({ rotate(e.rotation, Offset.Zero) }) {
            for (i in 0 until 3) {
                withTransform({ rotate(i * 120f, Offset.Zero) }) {
                    val wing = Path().apply {
                        moveTo(-18f, -e.radius * 0.72f); lineTo(0f, -e.radius * 1.18f); lineTo(18f, -e.radius * 0.72f); close()
                    }
                    drawPath(wing, Brush.verticalGradient(listOf(Color(0xFF3E1978), Color(0xFF140729))))
                    drawPath(wing, NeonColors.Cyan, style = Stroke(3.8f))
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
        drawPath(hex, Brush.radialGradient(listOf(Color(0xFF321263), Color(0xFF120624))))
        drawPath(hex, c, style = Stroke(5.2f))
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
        // Massive reactor aura
        drawCircle(
            brush = Brush.radialGradient(listOf(c.copy(alpha = 0.45f), NeonColors.Magenta.copy(alpha = 0.16f), Color.Transparent), Offset.Zero, e.radius * 2.2f),
            radius = e.radius * 2.2f,
            center = Offset.Zero
        )
        // Outer spinning armor ring segments
        withTransform({ rotate(-e.rotation * 0.65f, Offset.Zero) }) {
            val sr = e.radius * 1.28f
            for (deg in floatArrayOf(0f, 90f, 180f, 270f)) {
                drawArc(
                    color = c.copy(alpha = 0.55f),
                    startAngle = deg + 12f,
                    sweepAngle = 66f,
                    useCenter = false,
                    topLeft = Offset(-sr, -sr),
                    size = Size(sr * 2f, sr * 2f),
                    style = Stroke(5.5f, cap = StrokeCap.Round)
                )
            }
        }
        // Spinning blades
        withTransform({ rotate(e.rotation, Offset.Zero) }) {
            val fins = if (enraged) 6 else 4
            val step = 360f / fins
            for (i in 0 until fins) {
                withTransform({ rotate(i * step, Offset.Zero) }) {
                    val fin = Path().apply {
                        moveTo(-22f, -e.radius * 0.78f); lineTo(0f, -e.radius * 1.26f); lineTo(22f, -e.radius * 0.78f); close()
                    }
                    drawPath(fin, Brush.verticalGradient(listOf(Color(0xFF520B26), Color(0xFF1F050E))))
                    drawPath(fin, if (enraged) NeonColors.Red else NeonColors.Magenta, style = Stroke(4.2f))
                }
            }
        }
        // Armored octagon hull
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
        drawPath(body, Brush.radialGradient(listOf(Color(0xFF420A20), Color(0xFF14030A))))
        drawPath(body, c, style = Stroke(6.2f))
        // Reactor core weak point
        drawCircle((if (enraged) NeonColors.Red else NeonColors.Amber).copy(alpha = 0.6f), 40f * pulse, Offset.Zero)
        drawCircle(Color.White, 20f * pulse, Offset.Zero)
    }
}

private fun DrawScope.drawPowerUps(engine: GameEngine, paint: Paint) {
    for (p in engine.powerUps) drawPowerUp(p, engine.worldTime, paint)
}

private fun DrawScope.drawPowerUp(p: PowerUp, worldTime: Float, paint: Paint) {
    val (color, symbol) = when (p.type) {
        PowerUpType.TRIPLE -> NeonColors.Cyan to "3X"
        PowerUpType.RAPID -> NeonColors.Amber to "R+"
        PowerUpType.SHIELD -> NeonColors.Emerald to "S"
        PowerUpType.REPAIR -> NeonColors.Magenta to "+"
        PowerUpType.EMP_BOOST -> NeonColors.Violet to "E"
        PowerUpType.OVERDRIVE -> NeonColors.Amber to "OD"
        PowerUpType.SCORE2X -> NeonColors.White to "2X"
        PowerUpType.MAGNET_PULSE -> NeonColors.Orange to "◆"
    }
    val bob = sin(p.age * 6f) * 4f
    val y = p.y + bob
    val pulse = 1f + sin(p.age * 8f) * 0.08f
    val r = p.radius * pulse

    // Soft bloom aura
    drawCircle(color.copy(alpha = 0.30f), r * 1.8f, Offset(p.x, y))

    // Orbiting holo ring ticks
    withTransform({
        translate(p.x, y)
        rotate(worldTime * 110f, Offset.Zero)
    }) {
        val rr = r * 1.24f
        drawArc(color.copy(alpha = 0.8f), 0f, 100f, false, Offset(-rr, -rr), Size(rr * 2f, rr * 2f), style = Stroke(2.6f, cap = StrokeCap.Round))
        drawArc(color.copy(alpha = 0.8f), 180f, 100f, false, Offset(-rr, -rr), Size(rr * 2f, rr * 2f), style = Stroke(2.6f, cap = StrokeCap.Round))
    }

    // Hex capsule body
    withTransform({ translate(p.x, y) }) {
        val hex = Path().apply {
            for (i in 0 until 6) {
                val a = (i * 60.0 + 30.0) * PI / 180.0
                val px = (cos(a) * r).toFloat()
                val py = (sin(a) * r).toFloat()
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }
        drawPath(hex, Brush.radialGradient(listOf(color.copy(alpha = 0.4f), Color(0xFF070A1E))))
        drawPath(hex, color, style = Stroke(3.6f))
    }

    paint.textSize = 22f
    paint.color = android.graphics.Color.WHITE
    drawContext.canvas.nativeCanvas.drawText(symbol, p.x, y + 8f, paint)
}

private fun DrawScope.drawParticles(engine: GameEngine) {
    for (pt in engine.particles) {
        val t = (pt.life / pt.maxLife).coerceIn(0f, 1f)
        drawCircle(Color(pt.colorArgb).copy(alpha = t * 0.94f), (pt.size * t).coerceAtLeast(1.2f), Offset(pt.x, pt.y))
        if (t > 0.55f) {
            drawCircle(Color.White.copy(alpha = (t - 0.55f) * 1.4f), (pt.size * t * 0.42f).coerceAtLeast(1f), Offset(pt.x, pt.y))
        }
    }
}

private fun DrawScope.drawFloatingTexts(engine: GameEngine, textPaint: Paint, glowPaint: Paint) {
    for (ft in engine.floatingTexts) {
        val t = (ft.life / ft.maxLife).coerceIn(0f, 1f)
        val alpha = (t * 255).toInt().coerceIn(0, 255)
        val sizePx = 30f * ft.scale
        glowPaint.textSize = sizePx
        glowPaint.color = android.graphics.Color.argb((alpha * 0.72f).toInt(), 0, 0, 0)
        glowPaint.strokeWidth = 7f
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
