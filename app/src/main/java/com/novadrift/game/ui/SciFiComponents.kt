package com.novadrift.game.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Chamfered glass panel with top highlight edge and neon border glow.
 */
@Composable
fun SciFiPanel(
    modifier: Modifier = Modifier,
    accent: Color = NeonColors.Cyan,
    cutSize: Dp = 14.dp,
    fillBrush: Brush = Brush.verticalGradient(
        listOf(Color(0xE6101638), Color(0xEB070A1C))
    ),
    content: @Composable () -> Unit
) {
    val shape = CutCornerShape(topStart = cutSize, bottomEnd = cutSize, topEnd = 4.dp, bottomStart = 4.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(fillBrush)
            .border(
                width = 1.25.dp,
                brush = Brush.linearGradient(
                    listOf(accent.copy(alpha = 0.85f), accent.copy(alpha = 0.18f), accent.copy(alpha = 0.65f))
                ),
                shape = shape
            )
            .drawBehind {
                // Top specular accent line
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = 0.35f), accent.copy(alpha = 0.7f), Color.Transparent)
                    ),
                    start = Offset(size.width * 0.08f, 1.5f),
                    end = Offset(size.width * 0.92f, 1.5f),
                    strokeWidth = 2f
                )
            }
    ) {
        content()
    }
}

/**
 * Glowing primary CTA button with animated light shimmer sweep and chamfered sci-fi frame.
 */
@Composable
fun SciFiPrimaryButton(
    label: String,
    accent: Color = NeonColors.Cyan,
    secondary: Color = NeonColors.Magenta,
    modifier: Modifier = Modifier,
    height: Dp = 58.dp,
    onClick: () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "ctaShimmer")
    val shimmerX by transition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerX"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val shape = CutCornerShape(topStart = 16.dp, bottomEnd = 16.dp, topEnd = 4.dp, bottomStart = 4.dp)
    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    listOf(
                        accent.copy(alpha = 0.42f * pulse),
                        Color(0xCC121A40),
                        secondary.copy(alpha = 0.38f * pulse)
                    )
                )
            )
            .border(
                width = 2.dp,
                brush = Brush.horizontalGradient(listOf(accent, Color.White.copy(alpha = 0.85f), secondary)),
                shape = shape
            )
            .drawBehind {
                val sx = size.width * shimmerX
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.22f),
                            Color.Transparent
                        ),
                        start = Offset(sx - 90f, 0f),
                        end = Offset(sx + 90f, size.height)
                    )
                )
                // Corner tech ticks
                drawLine(Color.White.copy(alpha = 0.85f), Offset(0f, size.height - 14f), Offset(0f, size.height), 4f)
                drawLine(accent, Offset(size.width - 18f, 0f), Offset(size.width, 0f), 4f)
            }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = NeonColors.White,
                fontSize = 19.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 4.sp,
                shadow = Shadow(color = accent.copy(alpha = 0.9f), offset = Offset.Zero, blurRadius = 18f)
            )
        )
    }
}

@Composable
fun SciFiSecondaryButton(
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    height: Dp = 46.dp,
    onClick: () -> Unit
) {
    val shape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp, topEnd = 3.dp, bottomStart = 3.dp)
    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    listOf(accent.copy(alpha = 0.14f), Color(0xBB090D24), accent.copy(alpha = 0.08f))
                )
            )
            .border(1.25.dp, accent.copy(alpha = 0.72f), shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = accent,
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 2.sp,
                shadow = Shadow(color = accent.copy(alpha = 0.55f), offset = Offset.Zero, blurRadius = 10f)
            )
        )
    }
}

@Composable
fun GlowText(
    text: String,
    color: Color,
    fontSize: TextUnit,
    letterSpacing: TextUnit = 2.sp,
    blurRadius: Float = 20f,
    fontWeight: FontWeight = FontWeight.Black,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        modifier = modifier,
        style = TextStyle(
            color = color,
            fontSize = fontSize,
            fontWeight = fontWeight,
            fontFamily = FontFamily.Monospace,
            letterSpacing = letterSpacing,
            shadow = Shadow(
                color = color.copy(alpha = 0.85f),
                offset = Offset.Zero,
                blurRadius = blurRadius
            )
        )
    )
}

@Composable
fun SciFiTogglePill(
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val col = if (active) NeonColors.Emerald else NeonColors.SlateDim
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(if (active) col.copy(alpha = 0.18f) else Color(0x880A0F24))
            .border(1.dp, col.copy(alpha = if (active) 0.85f else 0.45f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .width(6.dp)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(if (active) NeonColors.Emerald else NeonColors.SlateDim)
        )
        Text(
            text = label,
            color = if (active) NeonColors.White else NeonColors.SlateLight,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 0.8.sp
        )
    }
}

@Composable
fun SegmentedBar(
    value: Int,
    max: Int,
    activeColor: Color,
    modifier: Modifier = Modifier,
    segmentHeight: Dp = 7.dp
) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        for (i in 0 until max) {
            val filled = i < value
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(segmentHeight)
                    .clip(CutCornerShape(2.dp))
                    .background(
                        if (filled) {
                            Brush.horizontalGradient(listOf(activeColor, Color.White.copy(alpha = 0.85f)))
                        } else {
                            Brush.horizontalGradient(listOf(Color(0x2AFFFFFF), Color(0x18FFFFFF)))
                        }
                    )
                    .border(
                        width = 0.6.dp,
                        color = if (filled) activeColor else Color(0x33FFFFFF),
                        shape = CutCornerShape(2.dp)
                    )
            )
        }
    }
}

@Composable
fun StatBadge(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        GlowText(text = value, color = color, fontSize = 21.sp, letterSpacing = 1.sp, blurRadius = 12f)
        Spacer(Modifier.height(1.dp))
        Text(
            text = label,
            color = NeonColors.SlateLight,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 1.4.sp
        )
    }
}
