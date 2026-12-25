package com.novadrift.game

import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.novadrift.game.audio.MusicEngine
import com.novadrift.game.audio.SoundEngine
import com.novadrift.game.data.GamePreferences
import com.novadrift.game.engine.GameEngine
import com.novadrift.game.ui.GameScreen

class MainActivity : ComponentActivity() {

    private lateinit var prefs: GamePreferences
    private lateinit var soundEngine: SoundEngine
    private lateinit var musicEngine: MusicEngine
    private lateinit var gameEngine: GameEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        prefs = GamePreferences(applicationContext)
        soundEngine = SoundEngine(applicationContext).apply {
            enabled = prefs.soundEnabled
        }
        musicEngine = MusicEngine().apply {
            enabled = prefs.musicEnabled
            start()
        }
        gameEngine = GameEngine(
            initialHighScore = prefs.highScore,
            initialBestWave = prefs.bestWave
        ).apply {
            mode = prefs.selectedMode
            applyLoadout(prefs.loadLoadout())
        }

        setContent {
            GameScreen(
                engine = gameEngine,
                prefs = prefs,
                soundEngine = soundEngine,
                musicEngine = musicEngine
            )
        }
    }

    override fun onResume() {
        super.onResume()
        musicEngine.paused = false
    }

    override fun onPause() {
        super.onPause()
        gameEngine.pause()
        musicEngine.paused = true
        prefs.highScore = gameEngine.highScore
        prefs.bestWave = gameEngine.bestWave
    }

    override fun onDestroy() {
        musicEngine.stop()
        soundEngine.release()
        super.onDestroy()
    }
}
