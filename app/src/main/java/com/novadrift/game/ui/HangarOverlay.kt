package com.novadrift.game.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novadrift.game.engine.PlayerLoadout
import com.novadrift.game.engine.ShipId
import com.novadrift.game.engine.UpgradeType

@Composable
fun HangarOverlay(
    credits: Int,
    loadout: PlayerLoadout,
    isShipUnlocked: (ShipId) -> Boolean,
    onSelectShip: (ShipId) -> Unit,
    onBuyShip: (ShipId) -> Unit,
    onUpgrade: (UpgradeType) -> Unit,
    onClose: () -> Unit,
    onPlay: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xE807051A), Color(0xEC060714), Color(0xF2080418))
                )
            )
            .systemBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(NeonColors.SurfaceGlass)
                        .border(1.2.dp, NeonColors.Cyan.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                        .clickable(onClick = onClose)
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = "← GERİ",
                        color = NeonColors.Cyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Text(
                    text = "HANGAR",
                    color = NeonColors.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 3.sp
                )

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(NeonColors.Amber.copy(alpha = 0.16f))
                        .border(1.2.dp, NeonColors.Amber.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "◆ $credits",
                        color = NeonColors.Amber,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Ship selection section
                Text(
                    text = "GEMİ SEÇİMİ",
                    color = NeonColors.Cyan.copy(alpha = 0.9f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 2.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ShipId.entries.forEach { ship ->
                        val unlocked = isShipUnlocked(ship)
                        val selected = loadout.ship == ship
                        val primary = Color(ship.primaryColorArgb)
                        val canBuy = credits >= ship.unlockCost

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (selected) primary.copy(alpha = 0.16f) else NeonColors.SurfaceGlass
                                )
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) primary else Color(0x44FFFFFF),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    if (unlocked) onSelectShip(ship)
                                    else if (canBuy) onBuyShip(ship)
                                }
                                .padding(vertical = 10.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Canvas(modifier = Modifier.size(64.dp)) {
                                withTransform({
                                    translate(size.width / 2f, size.height / 2f)
                                    scale(0.56f, 0.56f, androidx.compose.ui.geometry.Offset.Zero)
                                }) {
                                    drawShipModel(ship, flameLength = 24f)
                                }
                            }
                            Text(
                                text = ship.displayName,
                                color = primary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = "CAN ${ship.baseLives} • x${ship.baseDamageMult}",
                                color = NeonColors.SlateLight,
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(
                                        when {
                                            selected -> primary.copy(alpha = 0.28f)
                                            unlocked -> Color(0x28FFFFFF)
                                            canBuy -> NeonColors.Amber.copy(alpha = 0.25f)
                                            else -> Color(0x22FFFFFF)
                                        }
                                    )
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = when {
                                        selected -> "SEÇİLİ"
                                        unlocked -> "SEÇ"
                                        else -> "◆ ${ship.unlockCost}"
                                    },
                                    color = when {
                                        selected -> NeonColors.White
                                        unlocked -> NeonColors.White.copy(alpha = 0.85f)
                                        canBuy -> NeonColors.Amber
                                        else -> NeonColors.SlateLight
                                    },
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "KALICI YÜKSELTMELER",
                    color = NeonColors.Magenta.copy(alpha = 0.9f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 2.sp
                )

                UpgradeType.entries.forEach { type ->
                    val level = loadout.level(type)
                    val maxed = level >= type.maxLevel
                    val cost = type.costForNextLevel(level)
                    val affordable = !maxed && credits >= cost
                    val color = Color(type.colorArgb)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(NeonColors.SurfaceGlass)
                            .border(1.2.dp, color.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = type.displayName,
                                color = color,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = type.shortDesc,
                                color = NeonColors.SlateLight,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                for (i in 0 until type.maxLevel) {
                                    Box(
                                        modifier = Modifier
                                            .width(20.dp)
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(if (i < level) color else Color(0x33FFFFFF))
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    when {
                                        maxed -> NeonColors.Emerald.copy(alpha = 0.2f)
                                        affordable -> NeonColors.Amber.copy(alpha = 0.24f)
                                        else -> Color(0x22FFFFFF)
                                    }
                                )
                                .border(
                                    width = 1.2.dp,
                                    color = when {
                                        maxed -> NeonColors.Emerald
                                        affordable -> NeonColors.Amber
                                        else -> Color(0x44FFFFFF)
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable(enabled = affordable) { onUpgrade(type) }
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (maxed) "MAX" else "◆ $cost",
                                color = when {
                                    maxed -> NeonColors.Emerald
                                    affordable -> NeonColors.Amber
                                    else -> NeonColors.SlateLight
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
            }

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(NeonColors.Cyan.copy(alpha = 0.36f), NeonColors.Magenta.copy(alpha = 0.32f))
                        )
                    )
                    .border(2.dp, NeonColors.Cyan, RoundedCornerShape(16.dp))
                    .clickable(onClick = onPlay),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "UÇUŞA GEÇ",
                    color = NeonColors.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 3.sp
                )
            }
        }
    }
}
