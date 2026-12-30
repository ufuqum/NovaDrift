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
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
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
import com.novadrift.game.engine.WeaponId

@Composable
fun HangarOverlay(
    credits: Int,
    loadout: PlayerLoadout,
    isShipUnlocked: (ShipId) -> Boolean,
    onSelectShip: (ShipId) -> Unit,
    onBuyShip: (ShipId) -> Unit,
    isWeaponUnlocked: (WeaponId) -> Boolean,
    onSelectWeapon: (WeaponId) -> Unit,
    onBuyWeapon: (WeaponId) -> Unit,
    onUpgrade: (UpgradeType) -> Unit,
    onClose: () -> Unit,
    onPlay: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xE0060518), Color(0xEC040614), Color(0xF5070316))
                )
            )
            .systemBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SciFiSecondaryButton(
                    label = "← GERİ",
                    accent = NeonColors.Cyan,
                    height = 38.dp,
                    modifier = Modifier.width(96.dp),
                    onClick = onClose
                )

                GlowText(
                    text = "HANGAR",
                    color = NeonColors.White,
                    fontSize = 20.sp,
                    letterSpacing = 4.sp,
                    blurRadius = 16f
                )

                SciFiPanel(
                    accent = NeonColors.Amber,
                    cutSize = 8.dp
                ) {
                    Text(
                        text = "◆ $credits",
                        color = NeonColors.Amber,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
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
                // Hero preview panel for selected ship
                val activeShip = loadout.ship
                val shipAccent = Color(activeShip.primaryColorArgb)
                SciFiPanel(
                    accent = shipAccent,
                    cutSize = 16.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.size(92.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        listOf(shipAccent.copy(alpha = 0.25f), Color.Transparent)
                                    )
                                )
                                withTransform({
                                    translate(size.width / 2f, size.height / 2f + 4f)
                                    scale(0.76f, 0.76f, Offset.Zero)
                                }) {
                                    drawShipModel(activeShip, flameLength = 30f)
                                }
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            GlowText(
                                text = activeShip.displayName,
                                color = shipAccent,
                                fontSize = 18.sp,
                                letterSpacing = 2.sp,
                                blurRadius = 12f
                            )
                            Text(
                                text = activeShip.tag,
                                color = NeonColors.SlateLight,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(Modifier.height(8.dp))
                            ShipStatRow("ZIRH", activeShip.baseLives, 5, NeonColors.Emerald)
                            Spacer(Modifier.height(4.dp))
                            ShipStatRow("HASAR", (activeShip.baseDamageMult * 3.5f).toInt().coerceIn(1, 5), 5, NeonColors.Magenta)
                            Spacer(Modifier.height(4.dp))
                            ShipStatRow("HIZ", (activeShip.baseSpeedMult * 3.6f).toInt().coerceIn(1, 5), 5, NeonColors.Cyan)
                            Spacer(Modifier.height(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val wpn = loadout.weapon
                                Canvas(modifier = Modifier.size(22.dp)) {
                                    withTransform({
                                        translate(size.width / 2f, size.height / 2f)
                                        scale(0.55f, 0.55f, Offset.Zero)
                                    }) {
                                        drawWeaponIcon(wpn, Color(wpn.colorArgb))
                                    }
                                }
                                Text(
                                    text = wpn.displayName,
                                    color = Color(wpn.colorArgb),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "GEMİ FİLOSU",
                    color = NeonColors.Cyan.copy(alpha = 0.9f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 2.5.sp
                )

                // Fleet grid auto-flows into rows of 3 as the roster grows
                ShipId.entries.chunked(3).forEach { rowShips ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowShips.forEach { ship ->
                            val unlocked = isShipUnlocked(ship)
                            val selected = loadout.ship == ship
                            val primary = Color(ship.primaryColorArgb)
                            val canBuy = credits >= ship.unlockCost
                            val shape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp, topEnd = 3.dp, bottomStart = 3.dp)

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(shape)
                                    .background(
                                        if (selected) primary.copy(alpha = 0.16f) else Color(0xBB0A0F26)
                                    )
                                    .border(
                                        width = if (selected) 1.8.dp else 1.dp,
                                        color = if (selected) primary else Color(0x38FFFFFF),
                                        shape = shape
                                    )
                                    .clickable {
                                        if (unlocked) onSelectShip(ship)
                                        else if (canBuy) onBuyShip(ship)
                                    }
                                    .padding(vertical = 10.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Canvas(modifier = Modifier.size(56.dp)) {
                                    withTransform({
                                        translate(size.width / 2f, size.height / 2f)
                                        scale(0.48f, 0.48f, Offset.Zero)
                                    }) {
                                        drawShipModel(ship, flameLength = 22f)
                                    }
                                }
                                Text(
                                    text = ship.displayName,
                                    color = primary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = FontFamily.Monospace
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(
                                            when {
                                                selected -> primary.copy(alpha = 0.28f)
                                                unlocked -> Color(0x28FFFFFF)
                                                canBuy -> NeonColors.Amber.copy(alpha = 0.25f)
                                                else -> Color(0x1EFFFFFF)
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
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "SİLAH CEPHANELİĞİ",
                    color = NeonColors.Teal.copy(alpha = 0.9f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 2.5.sp
                )

                Text(
                    text = "Kalıcı ana silah — her koşuda seninle (koşu içi güçlendirmelerden farklı)",
                    color = NeonColors.SlateDim,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WeaponId.entries.forEach { weapon ->
                        val unlocked = isWeaponUnlocked(weapon)
                        val selected = loadout.weapon == weapon
                        val primary = Color(weapon.colorArgb)
                        val canBuy = credits >= weapon.unlockCost
                        val shape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp, topEnd = 3.dp, bottomStart = 3.dp)

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(shape)
                                .background(
                                    if (selected) primary.copy(alpha = 0.16f) else Color(0xBB0A0F26)
                                )
                                .border(
                                    width = if (selected) 1.8.dp else 1.dp,
                                    color = if (selected) primary else Color(0x38FFFFFF),
                                    shape = shape
                                )
                                .clickable {
                                    if (unlocked) onSelectWeapon(weapon)
                                    else if (canBuy) onBuyWeapon(weapon)
                                }
                                .padding(vertical = 10.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Canvas(modifier = Modifier.size(56.dp)) {
                                withTransform({
                                    translate(size.width / 2f, size.height / 2f)
                                    scale(1.05f, 1.05f, Offset.Zero)
                                }) {
                                    drawWeaponIcon(weapon, primary)
                                }
                            }
                            Text(
                                text = weapon.displayName,
                                color = primary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = weapon.tag,
                                color = NeonColors.SlateLight.copy(alpha = 0.85f),
                                fontSize = 8.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.padding(horizontal = 2.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        when {
                                            selected -> primary.copy(alpha = 0.28f)
                                            unlocked -> Color(0x28FFFFFF)
                                            canBuy -> NeonColors.Amber.copy(alpha = 0.25f)
                                            else -> Color(0x1EFFFFFF)
                                        }
                                    )
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = when {
                                        selected -> "AKTİF"
                                        unlocked -> "KUŞAN"
                                        else -> "◆ ${weapon.unlockCost}"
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

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "SİSTEM YÜKSELTMELERİ",
                    color = NeonColors.Magenta.copy(alpha = 0.9f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 2.5.sp
                )

                UpgradeType.entries.forEach { type ->
                    val level = loadout.level(type)
                    val maxed = level >= type.maxLevel
                    val cost = type.costForNextLevel(level)
                    val affordable = !maxed && credits >= cost
                    val color = Color(type.colorArgb)

                    SciFiPanel(
                        accent = color,
                        cutSize = 12.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = type.displayName,
                                        color = color,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Black,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Text(
                                        text = "SV $level/${type.maxLevel}",
                                        color = NeonColors.SlateLight,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                                Text(
                                    text = type.shortDesc,
                                    color = NeonColors.SlateLight.copy(alpha = 0.85f),
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                SegmentedBar(
                                    value = level,
                                    max = type.maxLevel,
                                    activeColor = color,
                                    modifier = Modifier.fillMaxWidth(0.92f),
                                    segmentHeight = 6.dp
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            val btnShape = CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp, topEnd = 2.dp, bottomStart = 2.dp)
                            Box(
                                modifier = Modifier
                                    .width(74.dp)
                                    .clip(btnShape)
                                    .background(
                                        when {
                                            maxed -> NeonColors.Emerald.copy(alpha = 0.22f)
                                            affordable -> NeonColors.Amber.copy(alpha = 0.26f)
                                            else -> Color(0x1EFFFFFF)
                                        }
                                    )
                                    .border(
                                        width = 1.2.dp,
                                        color = when {
                                            maxed -> NeonColors.Emerald
                                            affordable -> NeonColors.Amber
                                            else -> Color(0x38FFFFFF)
                                        },
                                        shape = btnShape
                                    )
                                    .clickable(enabled = affordable) { onUpgrade(type) }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (maxed) "MAX" else "◆ $cost",
                                    color = when {
                                        maxed -> NeonColors.Emerald
                                        affordable -> NeonColors.Amber
                                        else -> NeonColors.SlateLight
                                    },
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            Spacer(modifier = Modifier.height(10.dp))

            SciFiPrimaryButton(
                label = "UÇUŞA GEÇ",
                accent = NeonColors.Cyan,
                secondary = NeonColors.Magenta,
                modifier = Modifier.fillMaxWidth(),
                height = 54.dp,
                onClick = onPlay
            )
        }
    }
}

@Composable
private fun ShipStatRow(label: String, value: Int, max: Int, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            color = NeonColors.SlateLight,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.width(44.dp)
        )
        SegmentedBar(
            value = value,
            max = max,
            activeColor = color,
            modifier = Modifier.weight(1f),
            segmentHeight = 5.dp
        )
    }
}
