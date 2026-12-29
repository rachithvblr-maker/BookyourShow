package com.doomsday.launcher.wallpaper

import android.app.WallpaperManager
import android.content.Context
import android.content.Intent
import com.doomsday.launcher.incursion.IncursionActivity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import com.doomsday.launcher.ui.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.doomsday.launcher.ui.openLiveWallpaperPicker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Emerald get() = com.doomsday.launcher.ui.Doom.Emerald
private val Silver get() = com.doomsday.launcher.ui.Doom.Titanium

/** Choose a wallpaper for the home screen and another for the lock screen. */
class WallpaperPickerActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { Picker() }
    }

    @Composable
    private fun Picker() {
        val store = remember { getSharedPreferences("doomsday", Context.MODE_PRIVATE) }
        val scope = rememberCoroutineScope()
        var lockTab by remember { mutableStateOf(false) }
        var home by remember { mutableStateOf(homeChoice(this)) }
        var lock by remember { mutableStateOf(lockChoice(this@WallpaperPickerActivity)) }
        val scenes = Wallpaper.entries.map { it.id to it.label }
        val options = if (lockTab) scenes else listOf(WALL_LAUNCHER to "Launcher eclipse") + scenes

        Column(Modifier.fillMaxSize().background(Color(0xFF040605)).systemBarsPadding().padding(16.dp)) {
            BasicText("WALLPAPERS", style = TextStyle(Silver, 20.sp, letterSpacing = 4.sp))
            Row(
                Modifier.fillMaxWidth().padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Pill("HOME SCREEN", !lockTab, Modifier.weight(1f)) { lockTab = false }
                Pill("LOCK SCREEN", lockTab, Modifier.weight(1f)) { lockTab = true }
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(options, key = { "$lockTab ${it.first}" }) { (id, label) ->
                    val chosen = id == if (lockTab) lock else home
                    Column(
                        Modifier.clickable {
                            if (lockTab) {
                                lock = id
                                store.edit().putString(wallKey("wallLock"), id).apply()
                                scope.launch {
                                    val message = applyToLock(this@WallpaperPickerActivity, id)
                                    Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                home = id
                                store.edit().putString(wallKey("wallHome"), id).apply()
                            }
                        },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Thumbnail(id, chosen)
                        BasicText(
                            label,
                            style = TextStyle(if (chosen) Emerald else Silver, 13.sp),
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
            }
            BasicText(
                if (lockTab) "Tap a picture to set it on the lock screen only." else "Tap a picture to set it on the home screen only.",
                style = TextStyle(Silver, 12.sp),
                modifier = Modifier.padding(top = 10.dp)
            )
            if (lockTab) {
                Pill("USE A STILL PICTURE INSTEAD", false, Modifier.fillMaxWidth().padding(top = 10.dp)) {
                    scope.launch {
                        val done = applyLockScreen(this@WallpaperPickerActivity, lock)
                        val message = if (done) "Lock screen set" else "This phone blocked the lock screen change"
                        Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show()
                    }
                }
            }
            Pill("ANIMATE (LIVE WALLPAPER)", true, Modifier.fillMaxWidth().padding(top = 10.dp)) {
                openLiveWallpaperPicker()
            }
            Pill("SET COLLISION TIME", false, Modifier.fillMaxWidth().padding(top = 10.dp)) {
                startActivity(Intent(this@WallpaperPickerActivity, IncursionActivity::class.java))
            }
        }
    }

    /** With our live wallpaper on, it draws the lock choice itself; otherwise set a still picture. */
    private suspend fun applyToLock(context: Context, id: String): String {
        val manager = WallpaperManager.getInstance(context)
        val live = manager.wallpaperInfo?.component?.className == DoomsdayWallpaperService::class.java.name
        if (live) {
            // Remove any separate still picture so the live one shows on the lock screen again.
            runCatching {
                if (manager.getWallpaperId(WallpaperManager.FLAG_LOCK) > 0) manager.clear(WallpaperManager.FLAG_LOCK)
            }
            return "Lock screen set"
        }
        return if (applyLockScreen(context, id)) "Lock screen set" else "This phone blocked the lock screen change"
    }

    @Composable
    private fun Pill(text: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
        Box(
            modifier
                .border(1.dp, Emerald)
                .background(if (on) Emerald.copy(alpha = 0.18f) else Color.Transparent)
                .clickable(onClick = onClick)
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            BasicText(text, style = TextStyle(Silver, 13.sp, textAlign = TextAlign.Center))
        }
    }

    @Composable
    private fun Thumbnail(id: String, chosen: Boolean) {
        val image by produceState<ImageBitmap?>(null, id) {
            value = withContext(Dispatchers.Default) { renderThumbnail(id) }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(0.56f)
                .background(Color.Black)
                .border(if (chosen) 2.dp else 1.dp, if (chosen) Emerald else Silver.copy(alpha = 0.25f)),
            contentAlignment = Alignment.Center
        ) {
            val shown = image
            if (shown != null) {
                Image(shown, null, Modifier.fillMaxSize().padding(2.dp), contentScale = ContentScale.Crop)
            } else if (id == WALL_LAUNCHER) {
                BasicText("◎", style = TextStyle(Emerald, 48.sp))
            }
        }
    }

    private fun renderThumbnail(id: String): ImageBitmap? {
        if (id == WALL_LAUNCHER) return null
        val width = 360
        val height = 640
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val scene = Wallpaper.of(id).create()
        val density = resources.displayMetrics.density * width / resources.displayMetrics.widthPixels
        scene.build(width.toFloat(), height.toFloat(), density)
        // A moment when the rings are open and the lightning is striking.
        if (scene is IncursionScene) Thread.sleep(3000)
        scene.render(Canvas(bitmap), 4.82f, 1f, 100)
        return bitmap.asImageBitmap()
    }
}
