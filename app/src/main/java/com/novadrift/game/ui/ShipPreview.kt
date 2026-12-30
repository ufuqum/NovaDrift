package com.novadrift.game.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.novadrift.game.engine.ShipId
import com.novadrift.game.engine.WeaponId
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Draws a richly layered, metallic-neon silhouette for each playable ship centered at (0, 0).
 */
fun DrawScope.drawShipModel(
    ship: ShipId,
    primaryOverride: Color? = null,
    flameLength: Float = 34f
) {
    val primary = primaryOverride ?: Color(ship.primaryColorArgb)
    val accent = Color(ship.accentColorArgb)

    // Wide ambient ship bloom
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(primary.copy(alpha = 0.30f), accent.copy(alpha = 0.10f), Color.Transparent),
            center = Offset(0f, 6f),
            radius = 96f
        ),
        radius = 96f,
        center = Offset(0f, 6f)
    )

    when (ship) {
        ShipId.NOVA_X -> {
            // Twin side nozzles + central afterburner
            drawEngineNozzle(-18f, 24f, 7f, accent)
            drawEngineNozzle(18f, 24f, 7f, accent)
            drawPlasmaThruster(-18f, 27f, 7.5f, flameLength * 0.88f, primary, accent)
            drawPlasmaThruster(18f, 27f, 7.5f, flameLength * 0.88f, primary, accent)
            drawPlasmaThruster(0f, 28f, 12f, flameLength * 1.25f, primary, accent)

            // Outer swept wings (dark titanium armor gradient)
            val wings = Path().apply {
                moveTo(0f, -52f)
                lineTo(14f, -18f)
                lineTo(52f, 18f)
                lineTo(44f, 34f)
                lineTo(24f, 26f)
                lineTo(16f, 34f)
                lineTo(0f, 24f)
                lineTo(-16f, 34f)
                lineTo(-24f, 26f)
                lineTo(-44f, 34f)
                lineTo(-52f, 18f)
                lineTo(-14f, -18f)
                close()
            }
            drawPath(wings, primary.copy(alpha = 0.28f), style = Stroke(14f))
            drawPath(
                wings,
                Brush.linearGradient(
                    listOf(Color(0xFF1E294D), Color(0xFF0A1026), Color(0xFF182244)),
                    start = Offset(-46f, -40f),
                    end = Offset(46f, 34f)
                )
            )
            // Wing weapon pods
            drawWeaponPod(-36f, 8f, primary)
            drawWeaponPod(36f, 8f, primary)

            // Armor plating overlay (upper bevel)
            val fuselage = Path().apply {
                moveTo(0f, -52f)
                lineTo(13f, -8f)
                lineTo(18f, 26f)
                lineTo(0f, 30f)
                lineTo(-18f, 26f)
                lineTo(-13f, -8f)
                close()
            }
            drawPath(
                fuselage,
                Brush.verticalGradient(listOf(Color(0xFF33477A), Color(0xFF101938), Color(0xFF0B1126)))
            )
            // Glowing panel seams
            drawLine(accent.copy(alpha = 0.9f), Offset(-44f, 20f), Offset(-14f, -4f), 3f, StrokeCap.Round)
            drawLine(accent.copy(alpha = 0.9f), Offset(44f, 20f), Offset(14f, -4f), 3f, StrokeCap.Round)
            drawLine(primary.copy(alpha = 0.55f), Offset(-10f, 2f), Offset(-14f, 22f), 2f, StrokeCap.Round)
            drawLine(primary.copy(alpha = 0.55f), Offset(10f, 2f), Offset(14f, 22f), 2f, StrokeCap.Round)

            // Outer neon rim
            drawPath(wings, primary, style = Stroke(3.6f))
            // Nose tip spark
            drawCircle(Color.White, 4.5f, Offset(0f, -50f))
            drawCircle(primary.copy(alpha = 0.7f), 9f, Offset(0f, -50f))
            // Glossy canopy cockpit
            drawCanopy(0f, -10f, 9f, 18f, primary)
        }

        ShipId.VALKYRIE -> {
            // Quad speedster exhausts
            drawEngineNozzle(-17f, 28f, 8f, accent)
            drawEngineNozzle(17f, 28f, 8f, accent)
            drawPlasmaThruster(-17f, 30f, 9.5f, flameLength * 1.4f, primary, accent)
            drawPlasmaThruster(17f, 30f, 9.5f, flameLength * 1.4f, primary, accent)

            val hull = Path().apply {
                moveTo(0f, -58f)
                lineTo(10f, -20f)
                lineTo(54f, 6f)
                lineTo(44f, 36f)
                lineTo(28f, 20f)
                lineTo(22f, 35f)
                lineTo(0f, 20f)
                lineTo(-22f, 35f)
                lineTo(-28f, 20f)
                lineTo(-44f, 36f)
                lineTo(-54f, 6f)
                lineTo(-10f, -20f)
                close()
            }
            drawPath(hull, primary.copy(alpha = 0.30f), style = Stroke(14f))
            drawPath(
                hull,
                Brush.linearGradient(
                    listOf(Color(0xFF422710), Color(0xFF1A0E07), Color(0xFF331D0B)),
                    start = Offset(-46f, -52f),
                    end = Offset(46f, 34f)
                )
            )
            // Forward racing fins
            val innerBlade = Path().apply {
                moveTo(0f, -58f)
                lineTo(13f, 2f)
                lineTo(36f, 14f)
                lineTo(12f, 22f)
                lineTo(0f, 14f)
                lineTo(-12f, 22f)
                lineTo(-36f, 14f)
                lineTo(-13f, 2f)
                close()
            }
            drawPath(
                innerBlade,
                Brush.verticalGradient(listOf(Color(0xFF6B4214), Color(0xFF281608)))
            )
            drawWeaponPod(-44f, 4f, accent)
            drawWeaponPod(44f, 4f, accent)
            drawLine(accent, Offset(-48f, 10f), Offset(-10f, -24f), 3.4f, StrokeCap.Round)
            drawLine(accent, Offset(48f, 10f), Offset(10f, -24f), 3.4f, StrokeCap.Round)
            drawPath(hull, primary, style = Stroke(3.6f))
            drawCircle(Color.White, 4.5f, Offset(0f, -56f))
            drawCanopy(0f, -14f, 8f, 20f, primary)
        }

        ShipId.VIPER -> {
            // Twin thin exhausts + a long viper tail flame
            drawEngineNozzle(-8f, 26f, 4.5f, accent)
            drawEngineNozzle(8f, 26f, 4.5f, accent)
            drawPlasmaThruster(-8f, 28f, 5.5f, flameLength * 1.15f, primary, accent)
            drawPlasmaThruster(8f, 28f, 5.5f, flameLength * 1.15f, primary, accent)

            // Serpentine S-curve hull — the snake that strikes
            val body = Path().apply {
                moveTo(0f, -62f)
                quadraticBezierTo(10f, -40f, -4f, -18f)
                quadraticBezierTo(-16f, 2f, 8f, 14f)
                quadraticBezierTo(20f, 24f, 0f, 34f)
                quadraticBezierTo(-18f, 26f, -12f, 8f)
                quadraticBezierTo(-6f, -8f, -8f, -24f)
                quadraticBezierTo(-10f, -40f, 0f, -62f)
                close()
            }
            drawPath(body, primary.copy(alpha = 0.28f), style = Stroke(12f))
            drawPath(
                body,
                Brush.verticalGradient(listOf(Color(0xFF123B2A), Color(0xFF07140D), Color(0xFF0E2A1E)))
            )
            drawPath(body, primary, style = Stroke(3.2f))

            // Scythe strike wings
            for (side in listOf(-1f, 1f)) {
                val scythe = Path().apply {
                    moveTo(side * 6f, -20f)
                    quadraticBezierTo(side * 30f, -14f, side * 44f, 12f)
                    quadraticBezierTo(side * 28f, 8f, side * 12f, 14f)
                    close()
                }
                drawPath(scythe, accent.copy(alpha = 0.32f), style = Stroke(7f))
                drawPath(scythe, Color(0xFF0D2B22))
                drawPath(scythe, accent, style = Stroke(2.4f))
            }

            // Fanged nose spikes
            drawLine(Color.White, Offset(-4f, -44f), Offset(-9f, -62f), 3f, StrokeCap.Round)
            drawLine(Color.White, Offset(4f, -44f), Offset(9f, -62f), 3f, StrokeCap.Round)
            drawCircle(Color.White, 4f, Offset(0f, -58f))
            drawCircle(accent.copy(alpha = 0.7f), 8f, Offset(0f, -58f))
            drawCanopy(0f, -18f, 6f, 14f, accent)
        }

        ShipId.AEGIS -> {
            // Heavy dual cruiser engines
            drawEngineNozzle(-22f, 30f, 10f, accent)
            drawEngineNozzle(22f, 30f, 10f, accent)
            drawPlasmaThruster(-22f, 32f, 12f, flameLength * 1.05f, primary, accent)
            drawPlasmaThruster(22f, 32f, 12f, flameLength * 1.05f, primary, accent)

            val outer = Path().apply {
                moveTo(0f, -44f)
                lineTo(24f, -28f)
                lineTo(52f, -6f)
                lineTo(48f, 28f)
                lineTo(26f, 38f)
                lineTo(0f, 30f)
                lineTo(-26f, 38f)
                lineTo(-48f, 28f)
                lineTo(-52f, -6f)
                lineTo(-24f, -28f)
                close()
            }
            drawPath(outer, primary.copy(alpha = 0.28f), style = Stroke(16f))
            drawPath(
                outer,
                Brush.verticalGradient(listOf(Color(0xFF1A4336), Color(0xFF071A14), Color(0xFF103126)))
            )
            // Side armored sponsons
            val plateL = Path().apply {
                moveTo(-22f, -26f); lineTo(-46f, -4f); lineTo(-43f, 24f); lineTo(-22f, 30f); close()
            }
            val plateR = Path().apply {
                moveTo(22f, -26f); lineTo(46f, -4f); lineTo(43f, 24f); lineTo(22f, 30f); close()
            }
            drawPath(plateL, Color(0xFF0D2B22))
            drawPath(plateR, Color(0xFF0D2B22))
            drawPath(plateL, primary.copy(alpha = 0.55f), style = Stroke(2f))
            drawPath(plateR, primary.copy(alpha = 0.55f), style = Stroke(2f))

            // Glowing reactor core line
            drawLine(accent, Offset(-34f, -12f), Offset(-34f, 22f), 4f, StrokeCap.Round)
            drawLine(accent, Offset(34f, -12f), Offset(34f, 22f), 4f, StrokeCap.Round)
            drawWeaponPod(-42f, -6f, accent)
            drawWeaponPod(42f, -6f, accent)

            drawPath(outer, primary, style = Stroke(4.4f))
            drawCircle(accent.copy(alpha = 0.5f), 11f, Offset(0f, -40f))
            drawCircle(Color.White, 4.5f, Offset(0f, -40f))
            drawCanopy(0f, -8f, 12f, 16f, accent)
        }

        ShipId.PHANTOM -> {
            // Triple dagger exhausts — a glass-cannon interceptor
            drawEngineNozzle(-9f, 26f, 5.5f, accent)
            drawEngineNozzle(9f, 26f, 5.5f, accent)
            drawPlasmaThruster(-9f, 28f, 6.5f, flameLength * 1.1f, primary, accent)
            drawPlasmaThruster(9f, 28f, 6.5f, flameLength * 1.1f, primary, accent)
            drawPlasmaThruster(0f, 30f, 9f, flameLength * 1.5f, primary, accent)

            // Slim dagger hull
            val dagger = Path().apply {
                moveTo(0f, -60f)
                lineTo(7f, -24f)
                lineTo(10f, 20f)
                lineTo(0f, 32f)
                lineTo(-10f, 20f)
                lineTo(-7f, -24f)
                close()
            }
            drawPath(dagger, primary.copy(alpha = 0.30f), style = Stroke(12f))
            drawPath(
                dagger,
                Brush.linearGradient(
                    listOf(Color(0xFF2E1A4A), Color(0xFF120A22), Color(0xFF241438)),
                    start = Offset(-12f, -56f),
                    end = Offset(12f, 30f)
                )
            )

            // Phase fins — translucent vanes that shimmer like a cloaking ghost
            for (side in listOf(-1f, 1f)) {
                val fin = Path().apply {
                    moveTo(side * 8f, -16f)
                    quadraticBezierTo(side * 34f, -8f, side * 48f, 26f)
                    quadraticBezierTo(side * 30f, 20f, side * 12f, 24f)
                    close()
                }
                drawPath(fin, primary.copy(alpha = 0.20f), style = Stroke(8f))
                drawPath(fin, accent.copy(alpha = 0.28f))
                drawPath(fin, accent, style = Stroke(2f))
            }

            // Violet energy spine
            drawLine(accent, Offset(0f, -30f), Offset(0f, 24f), 3.2f, StrokeCap.Round)
            drawWeaponPod(-6f, -2f, primary)
            drawWeaponPod(6f, -2f, primary)
            drawPath(dagger, primary, style = Stroke(3.2f))
            // Ghost nose
            drawCircle(Color.White, 4.5f, Offset(0f, -58f))
            drawCircle(accent.copy(alpha = 0.7f), 9f, Offset(0f, -58f))
            drawCanopy(0f, -14f, 6.5f, 15f, accent)
        }

        ShipId.SERAPH -> {
            // Triple plasma core exhaust
            drawPlasmaThruster(-9f, 26f, 5.5f, flameLength * 1.05f, primary, accent)
            drawPlasmaThruster(0f, 30f, 8f, flameLength * 1.4f, primary, accent)
            drawPlasmaThruster(9f, 26f, 5.5f, flameLength * 1.05f, primary, accent)

            // Feathered angel wings (3 layered plumes per side)
            for (layer in 0 until 3) {
                val spread = 26f + layer * 17f
                val rise = -6f - layer * 15f
                val fall = 20f + layer * 9f
                val featherL = Path().apply {
                    moveTo(4f, rise + 14f)
                    quadraticBezierTo(-spread * 0.55f, rise + 2f, -spread, rise + fall)
                    quadraticBezierTo(-spread * 0.42f, rise + fall + 14f, -4f, rise + 22f)
                    close()
                }
                val featherR = Path().apply {
                    moveTo(-4f, rise + 14f)
                    quadraticBezierTo(spread * 0.55f, rise + 2f, spread, rise + fall)
                    quadraticBezierTo(spread * 0.42f, rise + fall + 14f, 4f, rise + 22f)
                    close()
                }
                val glowAlpha = 0.85f - layer * 0.22f
                drawPath(featherL, primary.copy(alpha = glowAlpha * 0.30f), style = Stroke(10f))
                drawPath(featherR, primary.copy(alpha = glowAlpha * 0.30f), style = Stroke(10f))
                drawPath(
                    featherL,
                    Brush.verticalGradient(
                        listOf(Color(0xFF5C4A15), Color(0xFF241A06)),
                        startY = rise, endY = rise + fall + 14f
                    )
                )
                drawPath(
                    featherR,
                    Brush.verticalGradient(
                        listOf(Color(0xFF5C4A15), Color(0xFF241A06)),
                        startY = rise, endY = rise + fall + 14f
                    )
                )
                drawPath(featherL, primary.copy(alpha = glowAlpha), style = Stroke(2.6f))
                drawPath(featherR, primary.copy(alpha = glowAlpha), style = Stroke(2.6f))
            }

            // Slender radiant spire fuselage
            val spire = Path().apply {
                moveTo(0f, -56f)
                lineTo(9f, -14f)
                lineTo(11f, 24f)
                lineTo(0f, 32f)
                lineTo(-11f, 24f)
                lineTo(-9f, -14f)
                close()
            }
            drawPath(spire, primary.copy(alpha = 0.34f), style = Stroke(12f))
            drawPath(
                spire,
                Brush.verticalGradient(listOf(Color(0xFF6B5518), Color(0xFF241B07), Color(0xFF40300C)))
            )
            drawPath(spire, primary, style = Stroke(3.4f))
            // Energy seams down the hull
            drawLine(accent.copy(alpha = 0.9f), Offset(-6f, -4f), Offset(-8f, 22f), 2.4f, StrokeCap.Round)
            drawLine(accent.copy(alpha = 0.9f), Offset(6f, -4f), Offset(8f, 22f), 2.4f, StrokeCap.Round)

            // Seraph halo above the nose
            drawCircle(primary.copy(alpha = 0.65f), 13f, Offset(0f, -60f), style = Stroke(3.2f))
            drawCircle(Color.White.copy(alpha = 0.95f), 5f, Offset(0f, -60f))
            // Nose spark
            drawCircle(Color.White, 4.5f, Offset(0f, -54f))
            drawCanopy(0f, -12f, 7.5f, 17f, primary)
        }

        ShipId.TITAN -> {
            // Quad heavy cruiser exhausts
            drawEngineNozzle(-24f, 32f, 9f, accent)
            drawEngineNozzle(-8f, 34f, 7f, accent)
            drawEngineNozzle(8f, 34f, 7f, accent)
            drawEngineNozzle(24f, 32f, 9f, accent)
            drawPlasmaThruster(-24f, 34f, 11f, flameLength * 0.95f, primary, accent)
            drawPlasmaThruster(24f, 34f, 11f, flameLength * 0.95f, primary, accent)

            // Massive angular dreadnought hull
            val hull = Path().apply {
                moveTo(0f, -50f)
                lineTo(18f, -38f)
                lineTo(30f, -6f)
                lineTo(58f, 8f)
                lineTo(56f, 34f)
                lineTo(30f, 28f)
                lineTo(22f, 40f)
                lineTo(0f, 34f)
                lineTo(-22f, 40f)
                lineTo(-30f, 28f)
                lineTo(-56f, 34f)
                lineTo(-58f, 8f)
                lineTo(-30f, -6f)
                lineTo(-18f, -38f)
                close()
            }
            drawPath(hull, primary.copy(alpha = 0.28f), style = Stroke(16f))
            drawPath(
                hull,
                Brush.linearGradient(
                    listOf(Color(0xFF4A2408), Color(0xFF1A0C04), Color(0xFF331906)),
                    start = Offset(-52f, -44f),
                    end = Offset(52f, 38f)
                )
            )
            drawPath(hull, primary, style = Stroke(4.6f))

            // Layered armor plates
            val plateMid = Path().apply {
                moveTo(0f, -36f)
                lineTo(14f, -26f)
                lineTo(22f, 12f)
                lineTo(0f, 24f)
                lineTo(-22f, 12f)
                lineTo(-14f, -26f)
                close()
            }
            drawPath(plateMid, Brush.verticalGradient(listOf(Color(0xFF6B3010), Color(0xFF261105))))
            drawPath(plateMid, accent.copy(alpha = 0.55f), style = Stroke(2.2f))

            // Twin heavy cannon barrels on the wings
            for (side in listOf(-1f, 1f)) {
                drawRect(
                    color = Color(0xFF2E1809),
                    topLeft = Offset(side * 44f - 6f, -18f),
                    size = Size(12f, 30f)
                )
                drawLine(accent, Offset(side * 44f, -20f), Offset(side * 44f, -2f), 4f, StrokeCap.Round)
                drawCircle(Color.White, 3f, Offset(side * 44f, -20f))
            }

            // Reactor furnace core — the heart of the Titan
            val furnacePulse = 0.7f + 0.3f * abs(sin(flameLength))
            drawCircle(Color(0xFF160A02), 13f, Offset(0f, -2f))
            drawCircle(primary.copy(alpha = 0.85f * furnacePulse), 8f, Offset(0f, -2f))
            drawCircle(Color.White, 4f, Offset(0f, -2f))
            // Hull heat seams
            drawLine(accent.copy(alpha = 0.9f), Offset(-28f, 0f), Offset(-14f, 10f), 3.4f, StrokeCap.Round)
            drawLine(accent.copy(alpha = 0.9f), Offset(28f, 0f), Offset(14f, 10f), 3.4f, StrokeCap.Round)
            drawCircle(Color.White, 4.5f, Offset(0f, -46f))
            drawCanopy(0f, -18f, 9f, 14f, accent)
        }
    }
}

/**
 * Draws a compact icon for a permanent primary weapon centered at (0, 0) — used by the
 * Hangar weapon armory cards.
 */
fun DrawScope.drawWeaponIcon(weapon: WeaponId, color: Color) {
    when (weapon) {
        WeaponId.PLASMA -> {
            // Twin parallel bolts
            drawLine(color, Offset(-7f, -20f), Offset(-7f, 20f), 6f, StrokeCap.Round)
            drawLine(color, Offset(7f, -20f), Offset(7f, 20f), 6f, StrokeCap.Round)
            drawCircle(Color.White, 3f, Offset(-7f, -20f))
            drawCircle(Color.White, 3f, Offset(7f, -20f))
        }
        WeaponId.SCATTER -> {
            // Five-bolt fan spreading upward
            for (a in listOf(-34f, -17f, 0f, 17f, 34f)) {
                val rad = a * (PI.toFloat() / 180f)
                val dx = sin(rad)
                val dy = -cos(rad)
                drawLine(color, Offset(dx * 8f, dy * 8f), Offset(dx * 26f, dy * 26f), 5f, StrokeCap.Round)
            }
            drawCircle(color, 7f, Offset(0f, 0f))
            drawCircle(Color.White, 3f, Offset(0f, 0f))
        }
        WeaponId.RAILGUN -> {
            // Single thick piercing bolt with charge rails
            drawLine(Color.White, Offset(0f, -26f), Offset(0f, 26f), 7f, StrokeCap.Round)
            drawLine(color, Offset(-8f, -20f), Offset(-8f, 20f), 3f, StrokeCap.Round)
            drawLine(color, Offset(8f, -20f), Offset(8f, 20f), 3f, StrokeCap.Round)
            drawCircle(Color.White, 4f, Offset(0f, -26f))
        }
    }
}

private fun DrawScope.drawWeaponPod(x: Float, y: Float, glow: Color) {    drawRect(
        color = Color(0xFF1E293B),
        topLeft = Offset(x - 4f, y - 16f),
        size = Size(8f, 22f)
    )
    drawLine(glow, Offset(x, y - 18f), Offset(x, y - 8f), 3.4f, StrokeCap.Round)
    drawCircle(Color.White, 2.5f, Offset(x, y - 18f))
}

private fun DrawScope.drawEngineNozzle(x: Float, y: Float, halfW: Float, accent: Color) {
    drawRect(
        color = Color(0xFF0F172A),
        topLeft = Offset(x - halfW, y - 4f),
        size = Size(halfW * 2f, 8f)
    )
    drawLine(accent.copy(alpha = 0.8f), Offset(x - halfW, y + 3f), Offset(x + halfW, y + 3f), 2f)
}

private fun DrawScope.drawPlasmaThruster(
    x: Float,
    y: Float,
    halfW: Float,
    len: Float,
    primary: Color,
    accent: Color
) {
    val outer = Path().apply {
        moveTo(x - halfW, y)
        lineTo(x, y + len)
        lineTo(x + halfW, y)
        close()
    }
    drawPath(
        outer,
        Brush.verticalGradient(
            listOf(accent.copy(alpha = 0.92f), primary.copy(alpha = 0.65f), Color.Transparent),
            startY = y,
            endY = y + len
        )
    )
    val core = Path().apply {
        moveTo(x - halfW * 0.48f, y)
        lineTo(x, y + len * 0.62f)
        lineTo(x + halfW * 0.48f, y)
        close()
    }
    drawPath(core, Color.White.copy(alpha = 0.95f))
}

private fun DrawScope.drawCanopy(cx: Float, cy: Float, halfW: Float, halfH: Float, rim: Color) {
    val glass = Path().apply {
        moveTo(cx, cy - halfH)
        lineTo(cx + halfW, cy + 2f)
        lineTo(cx + halfW * 0.55f, cy + halfH * 0.6f)
        lineTo(cx - halfW * 0.55f, cy + halfH * 0.6f)
        lineTo(cx - halfW, cy + 2f)
        close()
    }
    drawPath(
        glass,
        Brush.verticalGradient(
            listOf(Color.White, rim.copy(alpha = 0.88f), Color(0xFF0A1432)),
            startY = cy - halfH,
            endY = cy + halfH
        )
    )
    drawPath(glass, Color.White.copy(alpha = 0.9f), style = Stroke(1.8f))
    // Specular glint streak
    drawLine(
        color = Color.White.copy(alpha = 0.9f),
        start = Offset(cx - halfW * 0.35f, cy - halfH * 0.55f),
        end = Offset(cx - halfW * 0.1f, cy + halfH * 0.1f),
        strokeWidth = 2.2f,
        cap = StrokeCap.Round
    )
}
