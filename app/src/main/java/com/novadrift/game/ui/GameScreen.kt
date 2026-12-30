package com.novadrift.game.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novadrift.game.audio.MusicEngine
import com.novadrift.game.audio.SoundEngine
import com.novadrift.game.data.GamePreferences
import com.novadrift.game.engine.AchievementContext
import com.novadrift.game.engine.AchievementId
import com.novadrift.game.engine.Achievements
import com.novadrift.game.engine.DailyChallenge
import com.novadrift.game.engine.DailyModifiers
import com.novadrift.game.engine.GameConstants
import com.novadrift.game.engine.GameEngine
import com.novadrift.game.engine.GameEvent
import com.novadrift.game.engine.GameMode
import com.novadrift.game.engine.GamePhase
import com.novadrift.game.engine.HudSnapshot
import com.novadrift.game.engine.ShipId
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun GameScreen(
    engine: GameEngine,
    prefs: GamePreferences,
    soundEngine: SoundEngine,
    musicEngine: MusicEngine
) {
    val context = LocalContext.current
    val vibrator = remember { getVibrator(context) }

    var frameTick by remember { mutableLongStateOf(0L) }
    var hud by remember { mutableStateOf(engine.getHudSnapshot()) }
    var credits by remember { mutableIntStateOf(prefs.credits) }
    var selectedMode by remember { mutableStateOf(prefs.selectedMode) }
    var loadout by remember { mutableStateOf(prefs.loadLoadout()) }
    var musicEnabled by remember { mutableStateOf(prefs.musicEnabled) }
    var soundEnabled by remember { mutableStateOf(prefs.soundEnabled) }
    var vibrationEnabled by remember { mutableStateOf(prefs.vibrationEnabled) }
    var viewportSize by remember { mutableStateOf(IntSize(1080, 1920)) }
    var runCreditsBanked by remember { mutableStateOf(false) }

    // Daily challenge & career/achievement state
    val todayEpochDay = remember { java.time.LocalDate.now().toEpochDay() }
    val dailyModifiers = remember(todayEpochDay) { DailyChallenge.forEpochDay(todayEpochDay) }
    var dailyBest by remember(todayEpochDay) { mutableIntStateOf(prefs.dailyBest(todayEpochDay)) }
    var showCareer by remember { mutableStateOf(false) }
    var careerStats by remember { mutableStateOf(loadCareerStats(prefs)) }
    var achievementToast by remember { mutableStateOf<AchievementId?>(null) }
    var lastShownToast by remember { mutableStateOf<AchievementId?>(null) }

    LaunchedEffect(achievementToast) {
        if (achievementToast != null) {
            lastShownToast = achievementToast
            delay(2400L)
            achievementToast = null
        }
    }

    LaunchedEffect(soundEnabled) { soundEngine.enabled = soundEnabled }
    LaunchedEffect(musicEnabled) { musicEngine.enabled = musicEnabled }
    LaunchedEffect(loadout) { engine.applyLoadout(loadout) }

    fun bankRunCreditsIfNeeded() {
        if (!runCreditsBanked && engine.creditsEarnedRun > 0) {
            prefs.addCredits(engine.creditsEarnedRun)
            credits = prefs.credits
            runCreditsBanked = true
        }
    }

    fun launchGame() {
        runCreditsBanked = false
        prefs.selectedMode = selectedMode
        if (selectedMode == GameMode.DAILY) {
            engine.startNewGame(
                selectedMode,
                loadout,
                seed = todayEpochDay,
                dailyModifiers = DailyChallenge.forEpochDay(todayEpochDay)
            )
        } else {
            engine.startNewGame(selectedMode, loadout)
        }
    }

    fun evaluateAchievements() {
        val runActive = engine.phase == GamePhase.PLAYING
        val ctx = AchievementContext(
            runActive = runActive,
            wave = engine.wave,
            score = engine.score,
            maxCombo = engine.maxCombo,
            runSeconds = engine.runTime,
            destroyedCount = engine.destroyedCount,
            bossKillsThisRun = engine.bossKillsThisRun,
            careerBossKills = prefs.careerBossKills,
            careerCreditsEarned = prefs.careerCreditsEarned + if (runActive) engine.creditsEarnedRun else 0,
            unlockedShips = ShipId.entries.count { prefs.isShipUnlocked(it) },
            totalShips = ShipId.entries.size
        )
        val newly = Achievements.evaluate(ctx, prefs.unlockedAchievements())
        if (newly.isNotEmpty()) {
            newly.forEach { prefs.unlockAchievement(it) }
            careerStats = loadCareerStats(prefs)
            soundEngine.play(GameEvent.ACHIEVEMENT_UNLOCKED)
            achievementToast = newly.last()
        }
    }

    fun bankCareerStats() {
        prefs.careerKills += engine.destroyedCount
        prefs.careerBossKills += engine.bossKillsThisRun
        prefs.careerRuns += 1
        prefs.careerPlaySeconds += engine.runTime.toLong()
        prefs.careerCreditsEarned += engine.creditsEarnedRun
        prefs.bestCombo = engine.maxCombo
        if (engine.mode == GameMode.DAILY) {
            prefs.setDailyBest(todayEpochDay, engine.score)
            dailyBest = prefs.dailyBest(todayEpochDay)
        }
        careerStats = loadCareerStats(prefs)
    }

    DisposableEffect(Unit) {
        onDispose {
            bankRunCreditsIfNeeded()
            prefs.highScore = engine.highScore
            prefs.bestWave = engine.bestWave
        }
    }

    LaunchedEffect(Unit) {
        var lastNanos = 0L
        var frameCounter = 0
        while (true) {
            withFrameNanos { frameNanos ->
                val dt = if (lastNanos == 0L) 1f / 60f else ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNanos = frameNanos

                engine.step(dt)

                musicEngine.bossMode = engine.phase == GamePhase.PLAYING && engine.isBossActive()
                musicEngine.overdriveMode = engine.phase == GamePhase.PLAYING && engine.player.overdriveTimer > 0f
                musicEngine.paused = engine.phase == GamePhase.PAUSED

                val events = engine.drainEvents()
                if (events.isNotEmpty()) {
                    for (ev in events) {
                        soundEngine.play(ev)
                        if (vibrationEnabled) triggerHaptic(vibrator, ev)
                        if (ev == GameEvent.GAME_OVER) {
                            bankRunCreditsIfNeeded()
                            prefs.highScore = engine.highScore
                            prefs.bestWave = engine.bestWave
                            bankCareerStats()
                            evaluateAchievements()
                        } else if (ev == GameEvent.BOSS_EXPLODE || ev == GameEvent.WAVE_START) {
                            prefs.highScore = engine.highScore
                            prefs.bestWave = engine.bestWave
                        }
                    }
                }

                // Live achievement checks twice a second while flying.
                frameCounter++
                if (engine.phase == GamePhase.PLAYING && frameCounter % 30 == 0) {
                    evaluateAchievements()
                }

                frameTick = frameNanos
                hud = engine.getHudSnapshot()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NeonColors.SpaceDeep)
            .onSizeChanged { newSize ->
                viewportSize = newSize
                if (newSize.width > 0) {
                    val worldH = GameConstants.WORLD_W * (newSize.height.toFloat() / newSize.width.toFloat())
                    engine.setWorldHeight(worldH)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    if (viewportSize.width > 0 && engine.phase == GamePhase.PLAYING) {
                        val scale = GameConstants.WORLD_W / viewportSize.width.toFloat()
                        engine.movePlayerBy(dragAmount.x * scale * 1.15f, dragAmount.y * scale * 1.15f)
                    }
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        if (engine.phase == GamePhase.PLAYING) {
                            engine.triggerEmp()
                        }
                    }
                )
            }
    ) {
        GameCanvas(engine = engine, frameTick = frameTick, modifier = Modifier.fillMaxSize())

        if (hud.phase == GamePhase.PLAYING || hud.phase == GamePhase.PAUSED) {
            GameHud(
                hud = hud,
                onPauseClick = { if (engine.phase == GamePhase.PLAYING) engine.pause() },
                onEmpClick = { engine.triggerEmp() },
                onOverdriveClick = { engine.triggerOverdrive() },
                modifier = Modifier.fillMaxSize().systemBarsPadding()
            )
        }

        // Wave / Boss announcement banner
        if (hud.phase == GamePhase.PLAYING && hud.bannerText != null && hud.bannerAlpha > 0.02f) {
            val isBoss = hud.bannerSubtext?.contains("BOSS") == true || hud.bannerText!!.contains("BOSS")
            val accent = if (isBoss) NeonColors.Red else NeonColors.Cyan
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 180.dp)
                    .alpha(hud.bannerAlpha),
                contentAlignment = Alignment.Center
            ) {
                SciFiPanel(accent = accent, cutSize = 14.dp) {
                    Column(
                        modifier = Modifier.padding(horizontal = 32.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        GlowText(hud.bannerText!!, accent, 24.sp, letterSpacing = 3.5.sp, blurRadius = 18f)
                        if (!hud.bannerSubtext.isNullOrBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = hud.bannerSubtext!!,
                                color = NeonColors.White.copy(alpha = 0.88f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 2.5.sp
                            )
                        }
                    }
                }
            }
        }

        // Main Menu
        AnimatedVisibility(visible = hud.phase == GamePhase.MENU && !showCareer, enter = fadeIn(), exit = fadeOut()) {
            MenuOverlay(
                highScore = hud.highScore,
                bestWave = hud.bestWave,
                credits = credits,
                selectedMode = selectedMode,
                selectedShip = loadout.ship,
                dailyModifiers = if (selectedMode == GameMode.DAILY) dailyModifiers else null,
                dailyBest = dailyBest,
                musicEnabled = musicEnabled,
                soundEnabled = soundEnabled,
                vibrationEnabled = vibrationEnabled,
                onSelectMode = {
                    selectedMode = it
                    prefs.selectedMode = it
                },
                onPlay = { launchGame() },
                onOpenHangar = {
                    credits = prefs.credits
                    engine.openHangar()
                },
                onOpenCareer = {
                    careerStats = loadCareerStats(prefs)
                    showCareer = true
                },
                onToggleMusic = {
                    musicEnabled = !musicEnabled
                    prefs.musicEnabled = musicEnabled
                },
                onToggleSound = {
                    soundEnabled = !soundEnabled
                    prefs.soundEnabled = soundEnabled
                },
                onToggleVibration = {
                    vibrationEnabled = !vibrationEnabled
                    prefs.vibrationEnabled = vibrationEnabled
                }
            )
        }

        // Hangar Overlay
        AnimatedVisibility(visible = hud.phase == GamePhase.HANGAR, enter = fadeIn(), exit = fadeOut()) {
            HangarOverlay(
                credits = credits,
                loadout = loadout,
                isShipUnlocked = { prefs.isShipUnlocked(it) },
                onSelectShip = { ship ->
                    prefs.selectedShip = ship
                    loadout = prefs.loadLoadout()
                    soundEngine.play(GameEvent.CREDIT_PICKUP)
                },
                onBuyShip = { ship ->
                    if (credits >= ship.unlockCost) {
                        prefs.credits -= ship.unlockCost
                        prefs.unlockShip(ship)
                        prefs.selectedShip = ship
                        credits = prefs.credits
                        loadout = prefs.loadLoadout()
                        soundEngine.play(GameEvent.POWER_UP)
                    }
                },
                isWeaponUnlocked = { prefs.isWeaponUnlocked(it) },
                onSelectWeapon = { weapon ->
                    prefs.selectedWeapon = weapon
                    loadout = prefs.loadLoadout()
                    soundEngine.play(GameEvent.CREDIT_PICKUP)
                },
                onBuyWeapon = { weapon ->
                    if (credits >= weapon.unlockCost) {
                        prefs.credits -= weapon.unlockCost
                        prefs.unlockWeapon(weapon)
                        prefs.selectedWeapon = weapon
                        credits = prefs.credits
                        loadout = prefs.loadLoadout()
                        soundEngine.play(GameEvent.POWER_UP)
                    }
                },
                onUpgrade = { type ->
                    val lvl = loadout.level(type)
                    val cost = type.costForNextLevel(lvl)
                    if (lvl < type.maxLevel && credits >= cost) {
                        prefs.credits -= cost
                        prefs.setUpgradeLevel(type, lvl + 1)
                        credits = prefs.credits
                        loadout = prefs.loadLoadout()
                        soundEngine.play(GameEvent.POWER_UP)
                    }
                },
                onClose = { engine.closeHangar() },
                onPlay = { launchGame() }
            )
        }

        // Pause Overlay
        AnimatedVisibility(visible = hud.phase == GamePhase.PAUSED, enter = fadeIn(), exit = fadeOut()) {
            PauseOverlay(
                musicEnabled = musicEnabled,
                soundEnabled = soundEnabled,
                vibrationEnabled = vibrationEnabled,
                onResume = { engine.resume() },
                onRestart = {
                    bankRunCreditsIfNeeded()
                    launchGame()
                },
                onMenu = {
                    bankRunCreditsIfNeeded()
                    engine.returnToMenu()
                },
                onToggleMusic = {
                    musicEnabled = !musicEnabled
                    prefs.musicEnabled = musicEnabled
                },
                onToggleSound = {
                    soundEnabled = !soundEnabled
                    prefs.soundEnabled = soundEnabled
                },
                onToggleVibration = {
                    vibrationEnabled = !vibrationEnabled
                    prefs.vibrationEnabled = vibrationEnabled
                }
            )
        }

        // Game Over Overlay
        AnimatedVisibility(visible = hud.phase == GamePhase.GAME_OVER, enter = fadeIn(), exit = fadeOut()) {
            GameOverOverlay(
                hud = hud,
                totalCredits = credits,
                dailyBestText = if (hud.mode == GameMode.DAILY) "GÜNLÜK REKOR: $dailyBest" else null,
                onRetry = { launchGame() },
                onHangar = {
                    credits = prefs.credits
                    engine.openHangar()
                },
                onMenu = { engine.returnToMenu() }
            )
        }

        // Achievement unlock toast (mid-run or at game over)
        AnimatedVisibility(
            visible = achievementToast != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            lastShownToast?.let { AchievementToast(it) }
        }

        // Career & achievements screen
        if (showCareer) {
            CareerOverlay(
                stats = careerStats,
                onClose = { showCareer = false }
            )
        }
    }
}

@Composable
private fun GameHud(
    hud: HudSnapshot,
    onPauseClick: () -> Unit,
    onEmpClick: () -> Unit,
    onOverdriveClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
        // Top HUD
        Column(modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                // Score glass badge
                SciFiPanel(accent = NeonColors.Cyan, cutSize = 10.dp) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                        GlowText(
                            text = hud.score.toString().padStart(6, '0'),
                            color = NeonColors.White,
                            fontSize = 21.sp,
                            letterSpacing = 1.5.sp,
                            blurRadius = 10f
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "◆ +${hud.creditsEarnedRun}",
                                color = NeonColors.Amber,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace
                            )
                            if (hud.combo > 1) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(NeonColors.Amber.copy(alpha = 0.25f))
                                        .border(0.8.dp, NeonColors.Amber, RoundedCornerShape(4.dp))
                                        .padding(horizontal = 5.dp, vertical = 0.5.dp)
                                ) {
                                    Text(
                                        text = "x${hud.combo}",
                                        color = NeonColors.Amber,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                        }
                        if (hud.combo > 1) {
                            Spacer(Modifier.height(3.dp))
                            Box(Modifier.width(96.dp).height(2.5.dp).clip(RoundedCornerShape(2.dp)).background(Color(0x44FFFFFF))) {
                                Box(Modifier.fillMaxWidth(hud.comboProgress).height(2.5.dp).background(NeonColors.Amber))
                            }
                        }
                    }
                }

                // Right status cluster + Pause button
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SciFiPanel(accent = NeonColors.Magenta, cutSize = 10.dp) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = when (hud.mode) {
                                    GameMode.BOSS_RUSH -> "BOSS #${hud.wave}"
                                    GameMode.TIME_ATTACK -> "⏱ D${hud.wave}"
                                    else -> "D${hud.wave} • ${hud.sectorName}"
                                },
                                color = NeonColors.Magenta,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 0.8.sp
                            )
                            Spacer(Modifier.height(4.dp))
                            SegmentedBar(
                                value = hud.lives,
                                max = hud.maxLives,
                                activeColor = if (hud.hasShield) NeonColors.Emerald else NeonColors.Cyan,
                                modifier = Modifier.width(88.dp),
                                segmentHeight = 7.dp
                            )
                            if (hud.bossHpProgress == null && hud.mode != GameMode.BOSS_RUSH) {
                                Spacer(Modifier.height(4.dp))
                                Box(Modifier.width(88.dp).height(2.5.dp).clip(RoundedCornerShape(2.dp)).background(Color(0x33FFFFFF))) {
                                    Box(Modifier.fillMaxWidth(hud.waveProgress).height(2.5.dp).background(NeonColors.Cyan))
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CutCornerShape(8.dp))
                            .background(NeonColors.SurfaceGlass)
                            .border(1.2.dp, NeonColors.Cyan.copy(alpha = 0.72f), CutCornerShape(8.dp))
                            .clickable(onClick = onPauseClick),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(Modifier.width(4.dp).height(14.dp).clip(RoundedCornerShape(1.dp)).background(NeonColors.Cyan))
                            Box(Modifier.width(4.dp).height(14.dp).clip(RoundedCornerShape(1.dp)).background(NeonColors.Cyan))
                        }
                    }
                }
            }

            // Boss HP bar
            if (hud.bossHpProgress != null) {
                Spacer(Modifier.height(10.dp))
                val bossColor = if (hud.bossPhase >= 2) NeonColors.Amber else NeonColors.Red
                SciFiPanel(accent = bossColor, cutSize = 10.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            GlowText(
                                text = "${hud.bossName ?: "BOSS"}" + if (hud.bossPhase >= 2) " • FAZ 2" else "",
                                color = bossColor,
                                fontSize = 11.sp,
                                letterSpacing = 1.6.sp,
                                blurRadius = 10f
                            )
                            Text(
                                text = "${(hud.bossHpProgress * 100).roundToInt()}%",
                                color = NeonColors.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Box(
                            Modifier.fillMaxWidth().height(8.dp).clip(CutCornerShape(3.dp)).background(Color(0x661F0612))
                        ) {
                            Box(
                                Modifier.fillMaxWidth(hud.bossHpProgress).height(8.dp).background(
                                    Brush.horizontalGradient(listOf(NeonColors.Red, NeonColors.Magenta, NeonColors.Amber))
                                )
                            )
                        }
                    }
                }
            }

            if (hud.timeRemaining != null) {
                Spacer(Modifier.height(10.dp))
                val urgent = hud.timeRemaining < 20f
                val timeColor = if (urgent) NeonColors.Red else NeonColors.Teal
                SciFiPanel(accent = timeColor, cutSize = 10.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        GlowText(
                            text = "⏱ KALAN SÜRE",
                            color = timeColor,
                            fontSize = 11.sp,
                            letterSpacing = 1.6.sp,
                            blurRadius = 10f
                        )
                        Text(
                            text = "%d:%02d".format(hud.timeRemaining.toInt() / 60, hud.timeRemaining.toInt() % 60),
                            color = if (urgent) timeColor else NeonColors.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }

        // Bottom active power-up timers
        Column(
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (hud.overdriveActive) PowerUpBar("SLOW-MO OVERDRIVE", hud.overdriveProgress, NeonColors.Amber)
            if (hud.tripleShotProgress > 0f) PowerUpBar("ÜÇLÜ ATEŞ", hud.tripleShotProgress, NeonColors.Cyan)
            if (hud.rapidFireProgress > 0f) PowerUpBar("HIZLI ATEŞ", hud.rapidFireProgress, NeonColors.Magenta)
            if (hud.scoreBoostProgress > 0f) PowerUpBar("ÇİFT PUAN x2", hud.scoreBoostProgress, NeonColors.White)
        }

        val odReady = hud.overdriveCharge >= GameConstants.OVERDRIVE_MAX && !hud.overdriveActive
        CircularAbilityButton(
            title = "SLOW",
            subtitle = if (hud.overdriveActive) "AKTİF" else if (odReady) "HAZIR" else "${hud.overdriveCharge.roundToInt()}%",
            progress = if (hud.overdriveActive) hud.overdriveProgress else hud.overdriveCharge / GameConstants.OVERDRIVE_MAX,
            ready = odReady || hud.overdriveActive,
            activeColor = NeonColors.Amber,
            onClick = onOverdriveClick,
            modifier = Modifier.align(Alignment.BottomStart).padding(bottom = 4.dp)
        )

        val empReady = hud.empCharge >= GameConstants.EMP_MAX
        CircularAbilityButton(
            title = "EMP",
            subtitle = if (empReady) "HAZIR" else "${hud.empCharge.roundToInt()}%",
            progress = hud.empCharge / GameConstants.EMP_MAX,
            ready = empReady,
            activeColor = NeonColors.Cyan,
            onClick = onEmpClick,
            modifier = Modifier.align(Alignment.BottomEnd).padding(bottom = 4.dp)
        )
    }
}

@Composable
private fun CircularAbilityButton(
    title: String,
    subtitle: String,
    progress: Float,
    ready: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    listOf(
                        if (ready) activeColor.copy(alpha = 0.28f) else Color(0xBB0D132E),
                        Color(0xE606091A)
                    )
                )
            )
            .clickable(enabled = ready, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
            val stroke = if (ready) 6.dp.toPx() else 4.dp.toPx()
            drawArc(Color(0x30FFFFFF), 0f, 360f, false, Offset(stroke / 2f, stroke / 2f), Size(size.width - stroke, size.height - stroke), style = Stroke(stroke))
            drawArc(if (ready) activeColor else NeonColors.Violet, -90f, progress.coerceIn(0f, 1f) * 360f, false, Offset(stroke / 2f, stroke / 2f), Size(size.width - stroke, size.height - stroke), style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, color = if (ready) NeonColors.White else NeonColors.SlateLight, fontSize = 11.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
            Text(subtitle, color = if (ready) activeColor else NeonColors.Violet, fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        }
    }
}

@Composable
private fun PowerUpBar(label: String, progress: Float, color: Color) {
    SciFiPanel(accent = color, cutSize = 6.dp, modifier = Modifier.width(136.dp)) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
            Text(label, color = color, fontSize = 9.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
            Spacer(Modifier.height(2.dp))
            Box(Modifier.fillMaxWidth().height(3.5.dp).clip(RoundedCornerShape(2.dp)).background(Color(0x33FFFFFF))) {
                Box(Modifier.fillMaxWidth(progress).height(3.5.dp).background(color))
            }
        }
    }
}

@Composable
private fun MenuOverlay(
    highScore: Int,
    bestWave: Int,
    credits: Int,
    selectedMode: GameMode,
    selectedShip: ShipId,
    dailyModifiers: DailyModifiers?,
    dailyBest: Int,
    musicEnabled: Boolean,
    soundEnabled: Boolean,
    vibrationEnabled: Boolean,
    onSelectMode: (GameMode) -> Unit,
    onPlay: () -> Unit,
    onOpenHangar: () -> Unit,
    onOpenCareer: () -> Unit,
    onToggleMusic: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleVibration: () -> Unit
) {
    val hoverAnim = rememberInfiniteTransition(label = "heroHover")
    val hoverPhase by hoverAnim.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Restart),
        label = "hoverPhase"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0x66040511), Color(0x18040511), Color(0xB8040511))
                )
            )
            .systemBarsPadding()
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(NeonColors.Cyan.copy(alpha = 0.14f))
                        .border(1.dp, NeonColors.Cyan.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "v3.1 • ARCADE",
                        color = NeonColors.Cyan,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.5.sp
                    )
                }

                SciFiPanel(accent = NeonColors.Amber, cutSize = 8.dp) {
                    Text(
                        text = "◆ $credits",
                        color = NeonColors.Amber,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            // Center hero title & animated ship showcase
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                GlowText(
                    text = "NOVA",
                    color = NeonColors.Cyan,
                    fontSize = 54.sp,
                    letterSpacing = 12.sp,
                    blurRadius = 28f
                )
                GlowText(
                    text = "DRIFT",
                    color = NeonColors.Magenta,
                    fontSize = 54.sp,
                    letterSpacing = 12.sp,
                    blurRadius = 28f
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .width(190.dp)
                        .height(2.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, NeonColors.Cyan, NeonColors.Magenta, Color.Transparent)
                            )
                        )
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${selectedShip.displayName}  •  ${selectedShip.tag.uppercase()}",
                    color = Color(selectedShip.primaryColorArgb),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 2.sp
                )

                // Live animated hero ship card
                Box(
                    modifier = Modifier
                        .size(152.dp)
                        .padding(top = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val bobY = sin(hoverPhase) * 10f
                        val tilt = sin(hoverPhase * 0.5f) * 8f
                        val flame = 32f + sin(hoverPhase * 7f) * 10f
                        val shipAccent = Color(selectedShip.primaryColorArgb)

                        // Tech radar ring underneath ship
                        drawCircle(
                            color = shipAccent.copy(alpha = 0.22f),
                            radius = size.minDimension * 0.44f,
                            center = Offset(size.width / 2f, size.height / 2f),
                            style = Stroke(1.8f)
                        )
                        withTransform({
                            translate(size.width / 2f, size.height / 2f + bobY)
                            rotate(tilt, Offset.Zero)
                            scale(1.02f, 1.02f, Offset.Zero)
                        }) {
                            drawShipModel(selectedShip, flameLength = flame)
                        }
                    }
                }
            }

            // Bottom action dock
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Mode selector + Stats inside sleek glass panel
                SciFiPanel(
                    accent = NeonColors.Cyan,
                    cutSize = 14.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Two-row mode grid (2 + 3) keeps Turkish labels on one line
                        for (modeRow in listOf(GameMode.entries.take(2), GameMode.entries.drop(2))) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                modeRow.forEach { m ->
                                    val active = m == selectedMode
                                    val col = when (m) {
                                        GameMode.SECTOR -> NeonColors.Cyan
                                        GameMode.ENDLESS -> NeonColors.Violet
                                        GameMode.BOSS_RUSH -> NeonColors.Red
                                        GameMode.TIME_ATTACK -> NeonColors.Teal
                                        GameMode.DAILY -> NeonColors.Emerald
                                    }
                                    val tabShape = CutCornerShape(6.dp)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(tabShape)
                                            .background(if (active) col.copy(alpha = 0.26f) else Color(0x550A0E24))
                                            .border(if (active) 1.5.dp else 0.8.dp, if (active) col else Color(0x33FFFFFF), tabShape)
                                            .clickable { onSelectMode(m) }
                                            .padding(vertical = 9.dp, horizontal = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = m.label,
                                            color = if (active) NeonColors.White else NeonColors.SlateLight,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Black,
                                            fontFamily = FontFamily.Monospace,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                        }
                        Text(
                            text = selectedMode.desc,
                            color = NeonColors.SlateLight,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        if (selectedMode == GameMode.DAILY && dailyModifiers != null) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = dailyModifiers.labels.joinToString(" • "),
                                color = NeonColors.Emerald,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "BUGÜNÜN REKORU: $dailyBest",
                                color = NeonColors.Amber,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.92f)
                                .height(1.dp)
                                .background(Color(0x28FFFFFF))
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            StatBadge("EN İYİ SKOR", highScore.toString(), NeonColors.Cyan)
                            StatBadge("EN İYİ DALGA", bestWave.toString(), NeonColors.Magenta)
                            StatBadge("KREDİ", "◆ $credits", NeonColors.Amber)
                        }
                    }
                }

                SciFiPrimaryButton(
                    label = "OYNA",
                    accent = NeonColors.Cyan,
                    secondary = NeonColors.Magenta,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onPlay
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SciFiSecondaryButton(
                        label = "HANGAR",
                        accent = NeonColors.Amber,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenHangar
                    )
                    SciFiSecondaryButton(
                        label = "KARİYER",
                        accent = NeonColors.Violet,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenCareer
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SciFiTogglePill("MÜZİK", musicEnabled, onToggleMusic)
                    SciFiTogglePill("SFX", soundEnabled, onToggleSound)
                    SciFiTogglePill("TİTREŞİM", vibrationEnabled, onToggleVibration)
                }
            }
        }
    }
}

@Composable
private fun PauseOverlay(
    musicEnabled: Boolean,
    soundEnabled: Boolean,
    vibrationEnabled: Boolean,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onMenu: () -> Unit,
    onToggleMusic: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleVibration: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xB8040511)).padding(26.dp),
        contentAlignment = Alignment.Center
    ) {
        SciFiPanel(accent = NeonColors.Cyan, cutSize = 18.dp, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                GlowText("DURAKLATILDI", NeonColors.Cyan, 24.sp, letterSpacing = 3.5.sp, blurRadius = 18f)
                Spacer(Modifier.height(22.dp))
                SciFiPrimaryButton("DEVAM ET", NeonColors.Cyan, NeonColors.Emerald, Modifier.fillMaxWidth(), 52.dp, onResume)
                Spacer(Modifier.height(10.dp))
                SciFiSecondaryButton("YENİDEN BAŞLA", NeonColors.Magenta, Modifier.fillMaxWidth(), onClick = onRestart)
                Spacer(Modifier.height(10.dp))
                SciFiSecondaryButton("ANA MENÜ", NeonColors.SlateLight, Modifier.fillMaxWidth(), onClick = onMenu)
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SciFiTogglePill("MÜZİK", musicEnabled, onToggleMusic)
                    SciFiTogglePill("SFX", soundEnabled, onToggleSound)
                    SciFiTogglePill("TİTR", vibrationEnabled, onToggleVibration)
                }
            }
        }
    }
}

@Composable
private fun GameOverOverlay(
    hud: HudSnapshot,
    totalCredits: Int,
    dailyBestText: String?,
    onRetry: () -> Unit,
    onHangar: () -> Unit,
    onMenu: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xC2040511)).padding(22.dp),
        contentAlignment = Alignment.Center
    ) {
        SciFiPanel(accent = NeonColors.Magenta, cutSize = 18.dp, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (hud.isNewRecord) {
                    Box(
                        modifier = Modifier
                            .clip(CutCornerShape(6.dp))
                            .background(NeonColors.Amber.copy(alpha = 0.24f))
                            .border(1.2.dp, NeonColors.Amber, CutCornerShape(6.dp))
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                    ) {
                        Text("★ YENİ REKOR ★", color = NeonColors.Amber, fontSize = 12.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, letterSpacing = 2.sp)
                    }
                    Spacer(Modifier.height(10.dp))
                }

                GlowText("OYUN BİTTİ", NeonColors.Red, 28.sp, letterSpacing = 3.5.sp, blurRadius = 20f)
                Spacer(Modifier.height(8.dp))
                GlowText(hud.score.toString(), NeonColors.White, 46.sp, letterSpacing = 2.sp, blurRadius = 14f)
                Text(
                    text = "KAZANILAN: ◆ +${hud.creditsEarnedRun}  •  TOPLAM: ◆ $totalCredits",
                    color = NeonColors.Amber,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                if (dailyBestText != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "★ $dailyBestText",
                        color = NeonColors.Emerald,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.5.sp
                    )
                }

                Spacer(Modifier.height(18.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    StatBadge("DALGA", hud.wave.toString(), NeonColors.Magenta)
                    StatBadge("HEDEF", hud.destroyedCount.toString(), NeonColors.Cyan)
                    StatBadge("MAX KOMBO", "x${hud.maxCombo}", NeonColors.Amber)
                }

                Spacer(Modifier.height(22.dp))
                SciFiPrimaryButton("TEKRAR OYNA", NeonColors.Cyan, NeonColors.Magenta, Modifier.fillMaxWidth(), 54.dp, onRetry)
                Spacer(Modifier.height(10.dp))
                SciFiSecondaryButton("HANGAR'DA GELİŞTİR", NeonColors.Amber, Modifier.fillMaxWidth(), onClick = onHangar)
                Spacer(Modifier.height(10.dp))
                SciFiSecondaryButton("ANA MENÜ", NeonColors.SlateLight, Modifier.fillMaxWidth(), onClick = onMenu)
            }
        }
    }
}

private fun getVibrator(context: Context): Vibrator? {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
}

private fun triggerHaptic(vibrator: Vibrator?, event: GameEvent) {
    if (vibrator == null || !vibrator.hasVibrator()) return
    val (ms, amp) = when (event) {
        GameEvent.ENEMY_EXPLODE -> 18L to 80
        GameEvent.BOSS_EXPLODE -> 105L to 235
        GameEvent.BOSS_PHASE -> 65L to 190
        GameEvent.PLAYER_HIT -> 85L to 215
        GameEvent.SHIELD_BREAK -> 45L to 150
        GameEvent.POWER_UP -> 22L to 110
        GameEvent.EMP_BLAST -> 115L to 245
        GameEvent.OVERDRIVE_START -> 75L to 180
        GameEvent.GAME_OVER -> 145L to 205
        else -> return
    }
    runCatching { vibrator.vibrate(VibrationEffect.createOneShot(ms, amp)) }
}
