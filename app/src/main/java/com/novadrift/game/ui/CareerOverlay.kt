package com.novadrift.game.ui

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novadrift.game.data.GamePreferences
import com.novadrift.game.engine.AchievementId
import com.novadrift.game.engine.ShipId

/** Career stats snapshot loaded from prefs; rebuilt on banking moments. */
data class CareerStats(
    val totalKills: Int = 0,
    val totalBossKills: Int = 0,
    val totalRuns: Int = 0,
    val totalPlaySeconds: Long = 0L,
    val totalCreditsEarned: Int = 0,
    val bestCombo: Int = 1,
    val unlockedAchievements: Set<AchievementId> = emptySet(),
    val unlockedShips: Int = 0,
    val totalShips: Int = ShipId.entries.size
)

fun loadCareerStats(prefs: GamePreferences): CareerStats = CareerStats(
    totalKills = prefs.careerKills,
    totalBossKills = prefs.careerBossKills,
    totalRuns = prefs.careerRuns,
    totalPlaySeconds = prefs.careerPlaySeconds,
    totalCreditsEarned = prefs.careerCreditsEarned,
    bestCombo = prefs.bestCombo,
    unlockedAchievements = prefs.unlockedAchievements(),
    unlockedShips = ShipId.entries.count { prefs.isShipUnlocked(it) }
)

@Composable
fun CareerOverlay(
    stats: CareerStats,
    onClose: () -> Unit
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
                    text = "KARİYER",
                    color = NeonColors.White,
                    fontSize = 20.sp,
                    letterSpacing = 4.sp,
                    blurRadius = 16f
                )

                SciFiPanel(accent = NeonColors.Emerald, cutSize = 8.dp) {
                    Text(
                        text = "${stats.unlockedAchievements.size}/${AchievementId.entries.size}",
                        color = NeonColors.Emerald,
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
                // Career stat grid
                SciFiPanel(accent = NeonColors.Violet, cutSize = 14.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "SİCİL KAYDI",
                            color = NeonColors.Violet.copy(alpha = 0.9f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 2.5.sp
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            StatBadge("TOPLAM İMHA", stats.totalKills.toString(), NeonColors.Cyan)
                            StatBadge("BOSS İMHA", stats.totalBossKills.toString(), NeonColors.Red)
                            StatBadge("GÖREV", stats.totalRuns.toString(), NeonColors.Magenta)
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            StatBadge("UÇUŞ SÜRESİ", formatSeconds(stats.totalPlaySeconds), NeonColors.Amber)
                            StatBadge("EN İYİ KOMBO", "x${stats.bestCombo}", NeonColors.Orange)
                            StatBadge("KAZANILAN ◆", stats.totalCreditsEarned.toString(), NeonColors.Emerald)
                        }
                    }
                }

                Text(
                    text = "BAŞARIMLAR",
                    color = NeonColors.Amber.copy(alpha = 0.9f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 2.5.sp
                )

                AchievementId.entries.forEach { achievement ->
                    val unlocked = achievement in stats.unlockedAchievements
                    val color = Color(achievement.colorArgb)
                    val shape = CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp, topEnd = 3.dp, bottomStart = 3.dp)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(
                                if (unlocked) color.copy(alpha = 0.14f) else Color(0x660A0F26)
                            )
                            .border(
                                width = if (unlocked) 1.5.dp else 0.8.dp,
                                color = if (unlocked) color else Color(0x30FFFFFF),
                                shape = shape
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    if (unlocked) color.copy(alpha = 0.22f) else Color(0x14000000)
                                )
                                .border(
                                    width = if (unlocked) 1.6.dp else 0.8.dp,
                                    color = if (unlocked) color else Color(0x28FFFFFF),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (unlocked) achievement.glyph else "🔒",
                                color = if (unlocked) NeonColors.White else NeonColors.SlateDim,
                                fontSize = if (unlocked) 15.sp else 13.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = achievement.displayName,
                                color = if (unlocked) NeonColors.White else NeonColors.SlateLight,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 1.sp
                            )
                            Text(
                                text = achievement.description,
                                color = if (unlocked) color.copy(alpha = 0.85f) else NeonColors.SlateDim,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        if (unlocked) {
                            Text(
                                text = "✓",
                                color = color,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

/** In-game toast shown for a few seconds when an achievement unlocks mid-run. */
@Composable
fun AchievementToast(achievement: AchievementId?) {
    val visible = achievement != null
    if (achievement == null) return
    val color = Color(achievement.colorArgb)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 86.dp)
            .alpha(if (visible) 1f else 0f),
        contentAlignment = Alignment.TopCenter
    ) {
        SciFiPanel(accent = NeonColors.Amber, cutSize = 12.dp) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(NeonColors.Amber.copy(alpha = 0.2f))
                        .border(1.4.dp, NeonColors.Amber, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = achievement.glyph,
                        color = NeonColors.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center
                    )
                }
                Column {
                    Text(
                        text = "★ BAŞARIM AÇILDI",
                        color = NeonColors.Amber,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 2.sp
                    )
                    Text(
                        text = achievement.displayName,
                        color = NeonColors.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.5.sp
                    )
                }
            }
        }
    }
}

private fun formatSeconds(totalSeconds: Long): String {
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    return if (h > 0) "${h}s ${m}d" else "${m}d ${totalSeconds % 60}sn"
}
