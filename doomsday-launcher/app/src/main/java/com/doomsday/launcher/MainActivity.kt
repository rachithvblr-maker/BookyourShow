package com.doomsday.launcher

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.doomsday.launcher.audio.RealmSoundEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.LaunchedEffect
import com.doomsday.launcher.boot.IntroManager
import com.doomsday.launcher.ui.RealmBlade
import com.doomsday.launcher.ui.ThemeState
import androidx.compose.runtime.key
import com.doomsday.launcher.data.PerformanceMode
import com.doomsday.launcher.ui.DoomsdayTheme
import com.doomsday.launcher.ui.LauncherRoot

class MainActivity : ComponentActivity() {
    private val viewModel: LauncherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        if (savedInstanceState == null) IntroManager.playIfDue(this)
        // Watches the clock while the launcher is on screen, so 6 pm arrives on time.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    ThemeState.enforce(this@MainActivity, animate = true)
                    delay(60_000L - System.currentTimeMillis() % 60_000L + 100L)
                }
            }
        }
        setContent {
            DoomsdayTheme {
                LaunchedEffect(viewModel.prefs.mode) { applyRefreshRate(viewModel.prefs.mode) }
                // Rebuilt per realm, so nothing keeps the other realm's colours.
                key(ThemeState.mode) { LauncherRoot(viewModel) }
                RealmBlade()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        ThemeState.enforce(this)
    }

    override fun onStop() {
        RealmSoundEngine.stopCue()
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        viewModel.prefs.reloadWallpaper()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && hasWindowFocus()) viewModel.onHomePressed()
    }

    @Suppress("DEPRECATION")
    private fun applyRefreshRate(mode: PerformanceMode) {
        val screen = (if (Build.VERSION.SDK_INT >= 30) display else windowManager.defaultDisplay) ?: return
        val highest = screen.supportedModes.maxOf { it.refreshRate }
        val attributes = window.attributes
        attributes.preferredRefreshRate = when (mode) {
            PerformanceMode.ULTRA_120HZ -> highest
            PerformanceMode.BALANCED, PerformanceMode.BATTERY_SAVER -> 60f
        }
        window.attributes = attributes
    }
}
