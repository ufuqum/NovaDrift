package com.novadrift.game.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.novadrift.game.engine.ShipId

/**
 * Draws the distinct neon silhouette of any playable ship centered at (0, 0).
 */
fun DrawScope.drawShipModel(
    ship: ShipId,
    primaryOverride: Color? = null,
    flameLength: Float = 32f
) {
    val primary = primaryOverride ?: Color(ship.primaryColorArgb)
    val accent = Color(ship.accentColorArgb)

    // Ambient halo
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(primary.copy(alpha = 0.28f), Color.Transparent),
            center = Offset.Zero,
            radius = 84f
        ),
        radius = 84f,
        center = Offset.Zero
    )

    when (ship) {
        ShipId.NOVA_X -> {
            // Twin-wing balanced interceptor
            drawThruster(0f, 24f, 16f, flameLength * 1.15f, accent)
            val hull = Path().apply {
                moveTo(0f, -48f)
                lineTo(16f, -10f)
                lineTo(46f, 22f)
                lineTo(36f, 34f)
                lineTo(14f, 20f)
                lineTo(0f, 30f)
                lineTo(-14f, 20f)
                lineTo(-36f, 34f)
                lineTo(-46f, 22f)
                lineTo(-16f, -10f)
                close()
            }
            drawPath(hull, primary.copy(alpha = 0.34f), style = Stroke(14f))
            drawPath(hull, Color(0xFF0A122E))
            drawPath(hull, primary, style = Stroke(4.2f))
            drawLine(accent, Offset(-36f, 23f), Offset(-16f, -1f), 3.2f, StrokeCap.Round)
            drawLine(accent, Offset(36f, 23f), Offset(16f, -1f), 3.2f, StrokeCap.Round)
            drawCockpit(0f, -8f, 9f, 16f, primary)
        }

        ShipId.VALKYRIE -> {
            // Sleek swept-forward high-speed delta craft
            drawThruster(-15f, 28f, 11f, flameLength * 1.25f, accent)
            drawThruster(15f, 28f, 11f, flameLength * 1.25f, accent)
            val hull = Path().apply {
                moveTo(0f, -54f)
                lineTo(12f, -14f)
                lineTo(48f, 10f)
                lineTo(40f, 34f)
                lineTo(24f, 22f)
                lineTo(16f, 34f)
                lineTo(0f, 22f)
                lineTo(-16f, 34f)
                lineTo(-24f, 22f)
                lineTo(-40f, 34f)
                lineTo(-48f, 10f)
                lineTo(-12f, -14f)
                close()
            }
            drawPath(hull, primary.copy(alpha = 0.36f), style = Stroke(14f))
            drawPath(hull, Color(0xFF1F1206))
            drawPath(hull, primary, style = Stroke(4.2f))
            drawLine(accent, Offset(-42f, 12f), Offset(-10f, -18f), 3.2f, StrokeCap.Round)
            drawLine(accent, Offset(42f, 12f), Offset(10f, -18f), 3.2f, StrokeCap.Round)
            drawCockpit(0f, -12f, 8f, 18f, primary)
        }

        ShipId.AEGIS -> {
            // Heavy armored hexagonal cruiser
            drawThruster(-20f, 30f, 13f, flameLength * 0.95f, accent)
            drawThruster(20f, 30f, 13f, flameLength * 0.95f, accent)
            val hull = Path().apply {
                moveTo(0f, -42f)
                lineTo(22f, -26f)
                lineTo(48f, -4f)
                lineTo(46f, 28f)
                lineTo(24f, 36f)
                lineTo(0f, 28f)
                lineTo(-24f, 36f)
                lineTo(-46f, 28f)
                lineTo(-48f, -4f)
                lineTo(-22f, -26f)
                close()
            }
            drawPath(hull, primary.copy(alpha = 0.34f), style = Stroke(16f))
            drawPath(hull, Color(0xFF061E14))
            drawPath(hull, primary, style = Stroke(5.0f))
            drawLine(accent, Offset(-34f, -12f), Offset(-34f, 24f), 3.5f, StrokeCap.Round)
            drawLine(accent, Offset(34f, -12f), Offset(34f, 24f), 3.5f, StrokeCap.Round)
            drawCockpit(0f, -6f, 12f, 15f, primary)
        }
    }
}

private fun DrawScope.drawThruster(x: Float, y: Float, halfW: Float, len: Float, color: Color) {
    val outer = Path().apply {
        moveTo(x - halfW, y)
        lineTo(x, y + len)
        lineTo(x + halfW, y)
        close()
    }
    drawPath(outer, color.copy(alpha = 0.85f))
    val inner = Path().apply {
        moveTo(x - halfW * 0.55f, y)
        lineTo(x, y + len * 0.65f)
        lineTo(x + halfW * 0.55f, y)
        close()
    }
    drawPath(inner, Color.White.copy(alpha = 0.92f))
}

private fun DrawScope.drawCockpit(cx: Float, cy: Float, halfW: Float, halfH: Float, rim: Color) {
    val cockpit = Path().apply {
        moveTo(cx, cy - halfH)
        lineTo(cx + halfW, cy)
        lineTo(cx, cy + halfH * 0.65f)
        lineTo(cx - halfW, cy)
        close()
    }
    drawPath(cockpit, Color.White)
    drawPath(cockpit, rim, style = Stroke(2.5f))
}
