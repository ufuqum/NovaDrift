package com.novadrift.game

import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.novadrift.game.audio.SoundEngine
import com.novadrift.game.data.GamePreferences
import com.novadrift.game.engine.GameEngine
import com.novadrift.game.ui.GameScreen

class MainActivity : ComponentActivity() {

    private lateinit var prefs: GamePreferences
    private lateinit var soundEngine: SoundEngine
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
        gameEngine = GameEngine(
            initialHighScore = prefs.highScore,
            initialBestWave = prefs.bestWave
        )

        setContent {
            GameScreen(
                engine = gameEngine,
                prefs = prefs,
                soundEngine = soundEngine
            )
        }
    }

    override fun onPause() {
        super.onPause()
        gameEngine.pause()
        prefs.highScore = gameEngine.highScore
        prefs.bestWave = gameEngine.bestWave
    }

    override fun onDestroy() {
        soundEngine.release()
        super.onDestroy()
    }
}
