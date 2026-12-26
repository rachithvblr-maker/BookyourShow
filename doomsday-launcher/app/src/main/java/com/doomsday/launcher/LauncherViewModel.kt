package com.doomsday.launcher

import android.app.Application
import android.content.pm.LauncherApps
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.doomsday.launcher.data.AppEntry
import com.doomsday.launcher.data.AppRepository
import com.doomsday.launcher.data.LauncherPrefs
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class LauncherViewModel(application: Application) : AndroidViewModel(application) {
    val repository = AppRepository(application)
    val prefs = LauncherPrefs(application)

    var apps by mutableStateOf<List<AppEntry>>(emptyList())
        private set

    /** Bumped whenever the Home button is pressed while the launcher is showing. */
    var homeSignal by mutableIntStateOf(0)
        private set

    private var loading: Job? = null
    private val launcherApps = application.getSystemService(LauncherApps::class.java)

    private val packageCallback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) = refresh()
        override fun onPackageAdded(packageName: String, user: UserHandle) = refresh()
        override fun onPackageChanged(packageName: String, user: UserHandle) = refresh()
        override fun onPackagesAvailable(names: Array<out String>, user: UserHandle, replacing: Boolean) = refresh()
        override fun onPackagesUnavailable(names: Array<out String>, user: UserHandle, replacing: Boolean) = refresh()
    }

    init {
        launcherApps.registerCallback(packageCallback, Handler(Looper.getMainLooper()))
        refresh()
    }

    fun refresh() {
        loading?.cancel()
        loading = viewModelScope.launch {
            repository.evictAll()
            apps = repository.loadApps()
        }
    }

    fun onHomePressed() {
        homeSignal++
    }

    override fun onCleared() {
        launcherApps.unregisterCallback(packageCallback)
    }
}
