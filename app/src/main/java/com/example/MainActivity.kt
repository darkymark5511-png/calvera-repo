package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.firebase.FirebaseRepository
import com.example.game.GameEngine
import com.example.ui.CalveraApp
import com.example.ui.theme.CalveraTheme

class MainActivity : ComponentActivity() {
    private lateinit var engine: GameEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())

        val firebaseRepo = runCatching { FirebaseRepository(applicationContext) }.getOrNull()
        engine = GameEngine(filesDir, firebaseRepo)
        setContent {
            CalveraTheme {
                CalveraApp(
                    engine = engine,
                    onQuitApp = { finish() }
                )
            }
        }
    }

    override fun onPause() {
        super.onPause()
        if (::engine.isInitialized) {
            engine.onAppPaused()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::engine.isInitialized) {
            engine.shutdown()
        }
    }
}
