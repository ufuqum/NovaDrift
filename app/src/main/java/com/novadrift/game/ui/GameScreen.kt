package com.novadrift.game.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.AnimatedVisibility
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
import com.novadrift.game.engine.GameConstants
import com.novadrift.game.engine.GameEngine
import com.novadrift.game.engine.GameEvent
import com.novadrift.game.engine.GameMode
import com.novadrift.game.engine.GamePhase
import com.novadrift.game.engine.HudSnapshot
import com.novadrift.game.engine.PlayerLoadout
import com.novadrift.game.engine.ShipId
import com.novadrift.game.engine.UpgradeType
import kotlin.math.roundToInt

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
        engine.startNewGame(selectedMode, loadout)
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
        while (true) {
            withFrameNanos { frameNanos ->
                val dt = if (lastNanos == 0L) 1f / 60f else ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNanos = frameNanos

                engine.step(dt)

                // Drive dynamic synthwave intensity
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
                        } else if (ev == GameEvent.BOSS_EXPLODE || ev == GameEvent.WAVE_START) {
                            prefs.highScore = engine.highScore
                            prefs.bestWave = engine.bestWave
                        }
                    }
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
                    .padding(top = 186.dp)
                    .alpha(hud.bannerAlpha),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(accent.copy(alpha = 0.16f))
                        .border(1.5.dp, accent.copy(alpha = 0.88f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 30.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = hud.bannerText!!,
                        color = accent,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 3.sp
                    )
                    if (!hud.bannerSubtext.isNullOrBlank()) {
                        Text(
                            text = hud.bannerSubtext!!,
                            color = NeonColors.White.copy(alpha = 0.85f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 2.sp
                        )
                    }
                }
            }
        }

        // Main Menu
        AnimatedVisibility(visible = hud.phase == GamePhase.MENU, enter = fadeIn(), exit = fadeOut()) {
            MenuOverlay(
                highScore = hud.highScore,
                bestWave = hud.bestWave,
                credits = credits,
                selectedMode = selectedMode,
                selectedShip = loadout.ship,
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
                onRetry = { launchGame() },
                onHangar = {
                    credits = prefs.credits
                    engine.openHangar()
                },
                onMenu = { engine.returnToMenu() }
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
    Box(modifier = modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
        // Top HUD
        Column(modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column {
                    Text(
                        text = hud.score.toString().padStart(6, '0'),
                        color = NeonColors.White,
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.5.sp
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "◆ +${hud.creditsEarnedRun}",
                            color = NeonColors.Amber,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace
                        )
                        if (hud.combo > 1) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(NeonColors.Amber.copy(alpha = 0.22f))
                                    .border(1.dp, NeonColors.Amber, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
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
                        Spacer(modifier = Modifier.height(3.dp))
                        Box(
                            modifier = Modifier
                                .width(104.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color(0x44FFFFFF))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(hud.comboProgress)
                                    .height(3.dp)
                                    .background(NeonColors.Amber)
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = if (hud.mode == GameMode.BOSS_RUSH) "BOSS #${hud.wave}" else "D${hud.wave} • ${hud.sectorName}",
                            color = NeonColors.Magenta,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            for (i in 0 until hud.maxLives) {
                                val filled = i < hud.lives
                                Box(
                                    modifier = Modifier
                                        .width(14.dp)
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(
                                            when {
                                                filled && hud.hasShield -> NeonColors.Emerald
                                                filled -> NeonColors.Cyan
                                                else -> Color(0x33FFFFFF)
                                            }
                                        )
                                        .border(
                                            0.8.dp,
                                            if (filled) Color.White.copy(alpha = 0.65f) else Color(0x44FFFFFF),
                                            RoundedCornerShape(2.dp)
                                        )
                                )
                            }
                        }
                        if (hud.bossHpProgress == null && hud.mode != GameMode.BOSS_RUSH) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .width(92.dp)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color(0x33FFFFFF))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(hud.waveProgress)
                                        .height(3.dp)
                                        .background(NeonColors.Cyan)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(NeonColors.SurfaceGlass)
                            .border(1.2.dp, NeonColors.Cyan.copy(alpha = 0.6f), CircleShape)
                            .clickable(onClick = onPauseClick),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(Modifier.width(4.dp).height(13.dp).clip(RoundedCornerShape(2.dp)).background(NeonColors.Cyan))
                            Box(Modifier.width(4.dp).height(13.dp).clip(RoundedCornerShape(2.dp)).background(NeonColors.Cyan))
                        }
                    }
                }
            }

            // Boss HP bar
            if (hud.bossHpProgress != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = "${hud.bossName ?: "BOSS"}" + if (hud.bossPhase >= 2) " • FAZ 2" else "",
                            color = if (hud.bossPhase >= 2) NeonColors.Amber else NeonColors.Red,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.4.sp
                        )
                        Text(
                            text = "${(hud.bossHpProgress * 100).roundToInt()}%",
                            color = NeonColors.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0x661F0612))
                            .border(1.dp, (if (hud.bossPhase >= 2) NeonColors.Amber else NeonColors.Red).copy(alpha = 0.78f), RoundedCornerShape(4.dp))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(hud.bossHpProgress)
                                .height(8.dp)
                                .background(Brush.horizontalGradient(listOf(NeonColors.Red, NeonColors.Magenta, NeonColors.Amber)))
                        )
                    }
                }
            }
        }

        // Bottom active power-up timers centered
        Column(
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (hud.overdriveActive) {
                PowerUpBar("SLOW-MO OVERDRIVE", hud.overdriveProgress, NeonColors.Amber)
            }
            if (hud.tripleShotProgress > 0f) {
                PowerUpBar("ÜÇLÜ ATEŞ", hud.tripleShotProgress, NeonColors.Cyan)
            }
            if (hud.rapidFireProgress > 0f) {
                PowerUpBar("HIZLI ATEŞ", hud.rapidFireProgress, NeonColors.Magenta)
            }
        }

        // Bottom-left circular Overdrive Slow-Mo button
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

        // Bottom-right circular EMP Pulse button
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
            .size(68.dp)
            .clip(CircleShape)
            .background(if (ready) activeColor.copy(alpha = 0.22f) else NeonColors.SurfaceGlass)
            .clickable(enabled = ready, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
            val stroke = if (ready) 5.5.dp.toPx() else 4.dp.toPx()
            drawArc(Color(0x33FFFFFF), 0f, 360f, false, Offset(stroke / 2f, stroke / 2f), Size(size.width - stroke, size.height - stroke), style = Stroke(stroke))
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
    Column(
        modifier = Modifier
            .width(128.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(NeonColors.SurfaceGlass)
            .border(1.dp, color.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(label, color = color, fontSize = 9.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
        Spacer(Modifier.height(2.dp))
        Box(Modifier.fillMaxWidth().height(3.5.dp).clip(RoundedCornerShape(2.dp)).background(Color(0x33FFFFFF))) {
            Box(Modifier.fillMaxWidth(progress).height(3.5.dp).background(color))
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
    musicEnabled: Boolean,
    soundEnabled: Boolean,
    vibrationEnabled: Boolean,
    onSelectMode: (GameMode) -> Unit,
    onPlay: () -> Unit,
    onOpenHangar: () -> Unit,
    onToggleMusic: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleVibration: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0x88060714), Color(0x44060714), Color(0xAA060714))))
            .systemBarsPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            // Top credits chip
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(NeonColors.Amber.copy(alpha = 0.16f))
                        .border(1.2.dp, NeonColors.Amber.copy(alpha = 0.8f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("◆ $credits", color = NeonColors.Amber, fontSize = 13.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                }
            }

            Spacer(Modifier.height(10.dp))

            Text("NOVA", color = NeonColors.Cyan, fontSize = 50.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, letterSpacing = 10.sp)
            Text("DRIFT", color = NeonColors.Magenta, fontSize = 50.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, letterSpacing = 10.sp)
            Text("v2.0 • ${selectedShip.displayName}", color = Color(selectedShip.primaryColorArgb), fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, letterSpacing = 3.sp)

            Spacer(Modifier.height(22.dp))

            // Mode selector pills
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GameMode.entries.forEach { m ->
                    val active = m == selectedMode
                    val col = when (m) {
                        GameMode.SECTOR -> NeonColors.Cyan
                        GameMode.ENDLESS -> NeonColors.Violet
                        GameMode.BOSS_RUSH -> NeonColors.Red
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) col.copy(alpha = 0.24f) else NeonColors.SurfaceGlass)
                            .border(if (active) 1.8.dp else 1.dp, if (active) col else Color(0x44FFFFFF), RoundedCornerShape(12.dp))
                            .clickable { onSelectMode(m) }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(m.label, color = if (active) NeonColors.White else NeonColors.SlateLight, fontSize = 10.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(selectedMode.desc, color = NeonColors.SlateLight, fontSize = 11.sp, fontFamily = FontFamily.Monospace)

            Spacer(Modifier.height(18.dp))

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(NeonColors.SurfaceGlass)
                    .border(1.2.dp, NeonColors.Cyan.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(32.dp)
            ) {
                StatChip("EN İYİ SKOR", highScore.toString(), NeonColors.Cyan)
                StatChip("EN İYİ DALGA", bestWave.toString(), NeonColors.Magenta)
            }

            Spacer(Modifier.height(24.dp))

            NeonPrimaryButton("OYNA", NeonColors.Cyan, onClick = onPlay)
            Spacer(Modifier.height(12.dp))
            NeonSecondaryButton("HANGAR & YÜKSELTMELER", NeonColors.Amber, onClick = onOpenHangar)

            Spacer(Modifier.height(18.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TogglePill(if (musicEnabled) "MÜZİK: AÇIK" else "MÜZİK: KAPALI", musicEnabled, onToggleMusic)
                TogglePill(if (soundEnabled) "SFX: AÇIK" else "SFX: KAPALI", soundEnabled, onToggleSound)
                TogglePill(if (vibrationEnabled) "TİTR: AÇIK" else "TİTR: KAPALI", vibrationEnabled, onToggleVibration)
            }

            Spacer(Modifier.height(16.dp))
            Text(
                text = "Kaydır: Yönlendir • Çift dokun: EMP\nKredi topla & Hangar'da gemi güçlendir",
                color = NeonColors.SlateLight.copy(alpha = 0.8f),
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                textAlign = TextAlign.Center,
                lineHeight = 17.sp
            )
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
    Box(modifier = Modifier.fillMaxSize().background(Color(0xB0060714)).padding(26.dp), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(NeonColors.SurfaceGlass)
                .border(1.5.dp, NeonColors.Cyan.copy(alpha = 0.65f), RoundedCornerShape(22.dp))
                .padding(horizontal = 22.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("DURAKLATILDI", color = NeonColors.Cyan, fontSize = 26.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, letterSpacing = 3.sp)
            Spacer(Modifier.height(22.dp))
            NeonPrimaryButton("DEVAM ET", NeonColors.Cyan, onClick = onResume)
            Spacer(Modifier.height(10.dp))
            NeonSecondaryButton("YENİDEN BAŞLA", NeonColors.Magenta, onClick = onRestart)
            Spacer(Modifier.height(10.dp))
            NeonSecondaryButton("ANA MENÜ", NeonColors.SlateLight, onClick = onMenu)
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TogglePill(if (musicEnabled) "MÜZİK" else "MÜZİK X", musicEnabled, onToggleMusic)
                TogglePill(if (soundEnabled) "SFX" else "SFX X", soundEnabled, onToggleSound)
                TogglePill(if (vibrationEnabled) "TİTR" else "TİTR X", vibrationEnabled, onToggleVibration)
            }
        }
    }
}

@Composable
private fun GameOverOverlay(
    hud: HudSnapshot,
    totalCredits: Int,
    onRetry: () -> Unit,
    onHangar: () -> Unit,
    onMenu: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize().background(Color(0xBA060714)).padding(22.dp), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(NeonColors.SurfaceGlass)
                .border(1.5.dp, NeonColors.Magenta.copy(alpha = 0.72f), RoundedCornerShape(22.dp))
                .padding(horizontal = 22.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (hud.isNewRecord) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(NeonColors.Amber.copy(alpha = 0.22f))
                        .border(1.2.dp, NeonColors.Amber, RoundedCornerShape(10.dp))
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    Text("YENİ REKOR!", color = NeonColors.Amber, fontSize = 13.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, letterSpacing = 2.sp)
                }
                Spacer(Modifier.height(10.dp))
            }

            Text("OYUN BİTTİ", color = NeonColors.Red, fontSize = 28.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, letterSpacing = 3.sp)
            Spacer(Modifier.height(8.dp))
            Text(hud.score.toString(), color = NeonColors.White, fontSize = 44.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
            Text("KAZANILAN: ◆ +${hud.creditsEarnedRun}  •  TOPLAM: ◆ $totalCredits", color = NeonColors.Amber, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)

            Spacer(Modifier.height(18.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                StatChip("DALGA", hud.wave.toString(), NeonColors.Magenta)
                StatChip("HEDEF", hud.destroyedCount.toString(), NeonColors.Cyan)
                StatChip("MAX KOMBO", "x${hud.maxCombo}", NeonColors.Amber)
            }

            Spacer(Modifier.height(22.dp))
            NeonPrimaryButton("TEKRAR OYNA", NeonColors.Cyan, onClick = onRetry)
            Spacer(Modifier.height(10.dp))
            NeonSecondaryButton("HANGAR'DA GELİŞTİR", NeonColors.Amber, onClick = onHangar)
            Spacer(Modifier.height(10.dp))
            NeonSecondaryButton("ANA MENÜ", NeonColors.SlateLight, onClick = onMenu)
        }
    }
}

@Composable
private fun StatChip(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = color, fontSize = 21.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
        Text(label, color = NeonColors.SlateLight, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun NeonPrimaryButton(label: String, accent: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth(0.88f)
            .height(54.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.34f), NeonColors.Magenta.copy(alpha = 0.28f))))
            .border(2.dp, accent, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = NeonColors.White, fontSize = 18.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, letterSpacing = 3.sp)
    }
}

@Composable
private fun NeonSecondaryButton(label: String, accent: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth(0.88f)
            .height(46.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x440D1028))
            .border(1.3.dp, accent.copy(alpha = 0.78f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = accent, fontSize = 13.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, letterSpacing = 1.6.sp)
    }
}

@Composable
private fun TogglePill(label: String, active: Boolean, onClick: () -> Unit) {
    val col = if (active) NeonColors.Emerald else NeonColors.SlateLight
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(col.copy(alpha = 0.14f))
            .border(1.dp, col.copy(alpha = 0.75f), RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(label, color = col, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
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
