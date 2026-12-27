package com.doomsday.launcher

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import com.doomsday.launcher.boot.BootActivity
import com.doomsday.launcher.boot.IntroAudio
import com.doomsday.launcher.data.PerformanceMode
import com.doomsday.launcher.ui.DoomsdayTheme
import com.doomsday.launcher.ui.LauncherRoot

class MainActivity : ComponentActivity() {
    private val viewModel: LauncherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        val booting = BootActivity.playAfterRestart(this)
        if (!booting && savedInstanceState == null) IntroAudio.playOnStart(this)
        setContent {
            DoomsdayTheme {
                LaunchedEffect(viewModel.prefs.mode) { applyRefreshRate(viewModel.prefs.mode) }
                LauncherRoot(viewModel)
            }
        }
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
