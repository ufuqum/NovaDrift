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
import com.novadrift.game.audio.SoundEngine
import com.novadrift.game.data.GamePreferences
import com.novadrift.game.engine.GameConstants
import com.novadrift.game.engine.GameEngine
import com.novadrift.game.engine.GameEvent
import com.novadrift.game.engine.GamePhase
import com.novadrift.game.engine.HudSnapshot
import kotlin.math.roundToInt

@Composable
fun GameScreen(
    engine: GameEngine,
    prefs: GamePreferences,
    soundEngine: SoundEngine
) {
    val context = LocalContext.current
    val vibrator = remember { getVibrator(context) }

    var frameTick by remember { mutableLongStateOf(0L) }
    var hud by remember { mutableStateOf(engine.getHudSnapshot()) }
    var soundEnabled by remember { mutableStateOf(prefs.soundEnabled) }
    var vibrationEnabled by remember { mutableStateOf(prefs.vibrationEnabled) }
    var viewportSize by remember { mutableStateOf(IntSize(1080, 1920)) }

    // Sync audio setting
    LaunchedEffect(soundEnabled) {
        soundEngine.enabled = soundEnabled
    }

    DisposableEffect(Unit) {
        onDispose {
            prefs.highScore = engine.highScore
            prefs.bestWave = engine.bestWave
        }
    }

    // Core 60/120Hz frame loop
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                val dt = if (lastNanos == 0L) {
                    1f / 60f
                } else {
                    ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                }
                lastNanos = frameNanos

                engine.step(dt)

                val events = engine.drainEvents()
                if (events.isNotEmpty()) {
                    for (ev in events) {
                        soundEngine.play(ev)
                        if (vibrationEnabled) {
                            triggerHaptic(vibrator, ev)
                        }
                        if (ev == GameEvent.GAME_OVER || ev == GameEvent.BOSS_EXPLODE || ev == GameEvent.WAVE_START) {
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
        // Full-screen neon canvas renderer
        GameCanvas(
            engine = engine,
            frameTick = frameTick,
            modifier = Modifier.fillMaxSize()
        )

        // Active Gameplay HUD
        if (hud.phase == GamePhase.PLAYING || hud.phase == GamePhase.PAUSED) {
            GameHud(
                hud = hud,
                onPauseClick = {
                    if (engine.phase == GamePhase.PLAYING) engine.pause()
                },
                onEmpClick = {
                    engine.triggerEmp()
                },
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
            )
        }

        // Wave / Boss announcement banner
        if (hud.phase == GamePhase.PLAYING && hud.bannerText != null && hud.bannerAlpha > 0.02f) {
            val isBoss = hud.bannerText!!.contains("BOSS")
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 190.dp)
                    .alpha(hud.bannerAlpha),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            (if (isBoss) NeonColors.Red else NeonColors.Cyan).copy(alpha = 0.16f)
                        )
                        .border(
                            width = 1.5.dp,
                            color = (if (isBoss) NeonColors.Red else NeonColors.Cyan).copy(alpha = 0.85f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .padding(horizontal = 28.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = hud.bannerText!!,
                        color = if (isBoss) NeonColors.Red else NeonColors.Cyan,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 3.sp
                    )
                }
            }
        }

        // Main Menu Overlay
        AnimatedVisibility(
            visible = hud.phase == GamePhase.MENU,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            MenuOverlay(
                highScore = hud.highScore,
                bestWave = hud.bestWave,
                soundEnabled = soundEnabled,
                vibrationEnabled = vibrationEnabled,
                onPlay = { engine.startNewGame() },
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

        // Pause Overlay
        AnimatedVisibility(
            visible = hud.phase == GamePhase.PAUSED,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            PauseOverlay(
                soundEnabled = soundEnabled,
                vibrationEnabled = vibrationEnabled,
                onResume = { engine.resume() },
                onRestart = { engine.startNewGame() },
                onMenu = { engine.returnToMenu() },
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
        AnimatedVisibility(
            visible = hud.phase == GamePhase.GAME_OVER,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            GameOverOverlay(
                hud = hud,
                onRetry = { engine.startNewGame() },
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
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        // Top HUD row
        Column(modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                // Score & combo
                Column {
                    Text(
                        text = hud.score.toString().padStart(6, '0'),
                        color = NeonColors.White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.5.sp
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "EN İYİ ${hud.highScore}",
                            color = NeonColors.Cyan.copy(alpha = 0.8f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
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
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                    if (hud.combo > 1) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .width(108.dp)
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

                // Wave badge + Pause button
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "DALGA ${hud.wave}",
                            color = NeonColors.Magenta,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(5.dp))
                        // Hull bars
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (i in 0 until hud.maxLives) {
                                val filled = i < hud.lives
                                Box(
                                    modifier = Modifier
                                        .width(18.dp)
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(
                                            when {
                                                filled && hud.hasShield -> NeonColors.Emerald
                                                filled -> NeonColors.Cyan
                                                else -> Color(0x33FFFFFF)
                                            }
                                        )
                                        .border(
                                            width = 1.dp,
                                            color = if (filled) Color.White.copy(alpha = 0.65f) else Color(0x44FFFFFF),
                                            shape = RoundedCornerShape(3.dp)
                                        )
                                )
                            }
                        }
                    }

                    // Pause button
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(NeonColors.SurfaceGlass)
                            .border(1.2.dp, NeonColors.Cyan.copy(alpha = 0.6f), CircleShape)
                            .clickable(onClick = onPauseClick),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(NeonColors.Cyan)
                            )
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(NeonColors.Cyan)
                            )
                        }
                    }
                }
            }

            // Boss HP bar
            if (hud.bossHpProgress != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "BOSS ÇEKİRDEĞİ",
                            color = NeonColors.Red,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.5.sp
                        )
                        Text(
                            text = "${(hud.bossHpProgress * 100).roundToInt()}%",
                            color = NeonColors.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0x661F0612))
                            .border(1.dp, NeonColors.Red.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(hud.bossHpProgress)
                                .height(8.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(NeonColors.Red, NeonColors.Magenta, NeonColors.Amber)
                                    )
                                )
                        )
                    }
                }
            }
        }

        // Bottom-left active power-up timers
        Column(
            modifier = Modifier.align(Alignment.BottomStart).padding(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (hud.tripleShotProgress > 0f) {
                PowerUpBar("ÜÇLÜ ATEŞ", hud.tripleShotProgress, NeonColors.Cyan)
            }
            if (hud.rapidFireProgress > 0f) {
                PowerUpBar("HIZLI ATEŞ", hud.rapidFireProgress, NeonColors.Amber)
            }
            if (hud.hasShield) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(NeonColors.Emerald.copy(alpha = 0.2f))
                        .border(1.dp, NeonColors.Emerald, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "KALKAN AKTİF",
                        color = NeonColors.Emerald,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        // Bottom-right circular EMP Pulse gauge button
        val empReady = hud.empCharge >= GameConstants.EMP_MAX
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = 6.dp)
                .size(72.dp)
                .clip(CircleShape)
                .background(
                    if (empReady) NeonColors.Cyan.copy(alpha = 0.24f) else NeonColors.SurfaceGlass
                )
                .clickable(enabled = empReady, onClick = onEmpClick),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                val stroke = if (empReady) 6.dp.toPx() else 4.5.dp.toPx()
                drawArc(
                    color = Color(0x33FFFFFF),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(stroke / 2f, stroke / 2f),
                    size = Size(size.width - stroke, size.height - stroke),
                    style = Stroke(width = stroke)
                )
                drawArc(
                    color = if (empReady) NeonColors.Cyan else NeonColors.Violet,
                    startAngle = -90f,
                    sweepAngle = (hud.empCharge / GameConstants.EMP_MAX) * 360f,
                    useCenter = false,
                    topLeft = Offset(stroke / 2f, stroke / 2f),
                    size = Size(size.width - stroke, size.height - stroke),
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "EMP",
                    color = if (empReady) NeonColors.White else NeonColors.SlateLight,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = if (empReady) "HAZIR" else "${hud.empCharge.roundToInt()}%",
                    color = if (empReady) NeonColors.Cyan else NeonColors.Violet,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

@Composable
private fun PowerUpBar(label: String, progress: Float, color: Color) {
    Column(
        modifier = Modifier
            .width(126.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(NeonColors.SurfaceGlass)
            .border(1.dp, color.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace
        )
        Spacer(modifier = Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color(0x33FFFFFF))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .height(4.dp)
                    .background(color)
            )
        }
    }
}

@Composable
private fun MenuOverlay(
    highScore: Int,
    bestWave: Int,
    soundEnabled: Boolean,
    vibrationEnabled: Boolean,
    onPlay: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleVibration: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0x77060714), Color(0x44060714), Color(0x99060714))
                )
            )
            .systemBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "NOVA",
                color = NeonColors.Cyan,
                fontSize = 54.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 10.sp
            )
            Text(
                text = "DRIFT",
                color = NeonColors.Magenta,
                fontSize = 54.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 10.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "NEON UZAY REFLEKS ARCADE",
                color = NeonColors.White.copy(alpha = 0.72f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 3.sp
            )

            Spacer(modifier = Modifier.height(34.dp))

            // Best stats card
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(NeonColors.SurfaceGlass)
                    .border(1.2.dp, NeonColors.Cyan.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 26.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(32.dp)
            ) {
                StatChip("EN İYİ SKOR", highScore.toString(), NeonColors.Cyan)
                StatChip("EN İYİ DALGA", bestWave.toString(), NeonColors.Magenta)
            }

            Spacer(modifier = Modifier.height(38.dp))

            NeonPrimaryButton(
                label = "OYNA",
                accent = NeonColors.Cyan,
                onClick = onPlay
            )

            Spacer(modifier = Modifier.height(20.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TogglePill(
                    label = if (soundEnabled) "SES: AÇIK" else "SES: KAPALI",
                    active = soundEnabled,
                    onClick = onToggleSound
                )
                TogglePill(
                    label = if (vibrationEnabled) "TİTREŞİM: AÇIK" else "TİTREŞİM: KAPALI",
                    active = vibrationEnabled,
                    onClick = onToggleVibration
                )
            }

            Spacer(modifier = Modifier.height(28.dp))
            Text(
                text = "Parmağını kaydırarak yönlendir\nOtomatik ateş • Çift dokun: EMP",
                color = NeonColors.SlateLight.copy(alpha = 0.85f),
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                textAlign = TextAlign.Center,
                lineHeight = 19.sp
            )
        }
    }
}

@Composable
private fun PauseOverlay(
    soundEnabled: Boolean,
    vibrationEnabled: Boolean,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onMenu: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleVibration: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xAA060714))
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(NeonColors.SurfaceGlass)
                .border(1.5.dp, NeonColors.Cyan.copy(alpha = 0.65f), RoundedCornerShape(22.dp))
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "DURAKLATILDI",
                color = NeonColors.Cyan,
                fontSize = 26.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 3.sp
            )
            Spacer(modifier = Modifier.height(24.dp))
            NeonPrimaryButton("DEVAM ET", NeonColors.Cyan, onClick = onResume)
            Spacer(modifier = Modifier.height(12.dp))
            NeonSecondaryButton("YENİDEN BAŞLA", NeonColors.Magenta, onClick = onRestart)
            Spacer(modifier = Modifier.height(12.dp))
            NeonSecondaryButton("ANA MENÜ", NeonColors.SlateLight, onClick = onMenu)

            Spacer(modifier = Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TogglePill(if (soundEnabled) "SES: AÇIK" else "SES: KAPALI", soundEnabled, onToggleSound)
                TogglePill(if (vibrationEnabled) "TİTREŞİM: AÇIK" else "TİTREŞİM: KAPALI", vibrationEnabled, onToggleVibration)
            }
        }
    }
}

@Composable
private fun GameOverOverlay(
    hud: HudSnapshot,
    onRetry: () -> Unit,
    onMenu: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB8060714))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(NeonColors.SurfaceGlass)
                .border(1.5.dp, NeonColors.Magenta.copy(alpha = 0.72f), RoundedCornerShape(22.dp))
                .padding(horizontal = 24.dp, vertical = 28.dp),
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
                    Text(
                        text = "YENİ REKOR!",
                        color = NeonColors.Amber,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 2.sp
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            Text(
                text = "OYUN BİTTİ",
                color = NeonColors.Red,
                fontSize = 30.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 3.sp
            )

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = hud.score.toString(),
                color = NeonColors.White,
                fontSize = 46.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = "EN İYİ: ${hud.highScore}",
                color = NeonColors.Cyan,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )

            Spacer(modifier = Modifier.height(22.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StatChip("DALGA", hud.wave.toString(), NeonColors.Magenta)
                StatChip("HEDEF", hud.destroyedCount.toString(), NeonColors.Cyan)
                StatChip("MAX KOMBO", "x${hud.maxCombo}", NeonColors.Amber)
            }

            Spacer(modifier = Modifier.height(28.dp))
            NeonPrimaryButton("TEKRAR OYNA", NeonColors.Cyan, onClick = onRetry)
            Spacer(modifier = Modifier.height(12.dp))
            NeonSecondaryButton("ANA MENÜ", NeonColors.SlateLight, onClick = onMenu)
        }
    }
}

@Composable
private fun StatChip(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            color = color,
            fontSize = 22.sp,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace
        )
        Text(
            text = label,
            color = NeonColors.SlateLight,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 1.sp
        )
    }
}

@Composable
private fun NeonPrimaryButton(
    label: String,
    accent: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth(0.84f)
            .height(56.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(accent.copy(alpha = 0.34f), NeonColors.Magenta.copy(alpha = 0.28f))
                )
            )
            .border(2.dp, accent, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = NeonColors.White,
            fontSize = 19.sp,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 3.sp
        )
    }
}

@Composable
private fun NeonSecondaryButton(
    label: String,
    accent: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth(0.84f)
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x440D1028))
            .border(1.3.dp, accent.copy(alpha = 0.72f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = accent,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 2.sp
        )
    }
}

@Composable
private fun TogglePill(
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val col = if (active) NeonColors.Emerald else NeonColors.SlateLight
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(col.copy(alpha = 0.14f))
            .border(1.dp, col.copy(alpha = 0.75f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            color = col,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}

private fun getVibrator(context: Context): Vibrator? {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val mgr = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        mgr?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
}

private fun triggerHaptic(vibrator: Vibrator?, event: GameEvent) {
    if (vibrator == null || !vibrator.hasVibrator()) return
    val (ms, amp) = when (event) {
        GameEvent.ENEMY_EXPLODE -> 18L to 80
        GameEvent.BOSS_EXPLODE -> 95L to 220
        GameEvent.PLAYER_HIT -> 85L to 210
        GameEvent.SHIELD_BREAK -> 45L to 150
        GameEvent.POWER_UP -> 22L to 110
        GameEvent.EMP_BLAST -> 110L to 240
        GameEvent.GAME_OVER -> 140L to 200
        else -> return
    }
    runCatching {
        vibrator.vibrate(VibrationEffect.createOneShot(ms, amp))
    }
}
