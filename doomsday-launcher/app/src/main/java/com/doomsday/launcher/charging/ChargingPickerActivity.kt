package com.doomsday.launcher.charging

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val Emerald get() = com.doomsday.launcher.ui.Doom.Emerald
private val Silver get() = com.doomsday.launcher.ui.Doom.Titanium

/** Choose the charging animation. */
class ChargingPickerActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { Picker() }
    }

    @Composable
    private fun Picker() {
        val store = remember { getSharedPreferences("doomsday", Context.MODE_PRIVATE) }
        if (com.doomsday.launcher.ui.ThemeState.moon) {
            MoonPicker()
            return
        }
        var chosen by remember { mutableStateOf(ChargeStyle.of(store.getString("chargeStyle", null))) }

        Column(Modifier.fillMaxSize().background(Color(0xFF040605)).systemBarsPadding().padding(16.dp)) {
            BasicText("CHARGING ANIMATIONS", style = TextStyle(Silver, 18.sp, letterSpacing = 3.sp))
            var tone by remember { mutableStateOf(ChargeSound.chosen(this@ChargingPickerActivity)) }
            BasicText("Sound: tap to hear and choose", style = TextStyle(Silver, 12.sp), modifier = Modifier.padding(top = 12.dp))
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChargeTone.entries.forEach { option ->
                    val on = option == tone
                    BasicText(
                        option.label,
                        style = TextStyle(if (on) Emerald else Silver, 13.sp),
                        modifier = Modifier
                            .border(1.dp, if (on) Emerald else Silver.copy(alpha = 0.25f))
                            .clickable {
                                tone = option
                                store.edit().putString("chargeTone", option.id).apply()
                                ChargeSound.play(this@ChargingPickerActivity, option)
                            }
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                    )
                }
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.weight(1f).padding(top = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(ChargeStyle.entries, key = { it.id }) { style ->
                    val on = style == chosen
                    Column(
                        Modifier.clickable {
                            chosen = style
                            store.edit().putString("chargeStyle", style.id).apply()
                        },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val image by produceState<ImageBitmap?>(null, style) {
                            value = withContext(Dispatchers.Default) { thumbnail(style) }
                        }
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .aspectRatio(0.62f)
                                .background(Color.Black)
                                .border(if (on) 2.dp else 1.dp, if (on) Emerald else Silver.copy(alpha = 0.25f)),
                            contentAlignment = Alignment.Center
                        ) {
                            image?.let {
                                Image(it, null, Modifier.fillMaxSize().padding(2.dp), contentScale = ContentScale.Crop)
                            }
                        }
                        BasicText(
                            style.label,
                            style = TextStyle(if (on) Emerald else Silver, 13.sp),
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .border(1.dp, Emerald)
                    .background(Emerald.copy(alpha = 0.18f))
                    .clickable {
                        startActivity(
                            Intent(this@ChargingPickerActivity, ChargingActivity::class.java)
                        )
                    }
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                BasicText("PREVIEW ON FULL SCREEN", style = TextStyle(Silver, 13.sp))
            }
        }
    }

    @Composable
    private fun MoonPicker() {
        val store = remember { getSharedPreferences("doomsday", Context.MODE_PRIVATE) }
        var chosen by remember { mutableStateOf(MoonStyle.of(store.getString("moonStyle", null))) }
        Column(Modifier.fillMaxSize().background(Color(0xFF0B0D12)).systemBarsPadding().padding(16.dp)) {
            BasicText("CHARGING ANIMATIONS", style = TextStyle(Silver, 18.sp, letterSpacing = 3.sp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.weight(1f).padding(top = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(MoonStyle.entries, key = { it.id }) { style ->
                    val on = style == chosen
                    Column(
                        Modifier.clickable {
                            chosen = style
                            store.edit().putString("moonStyle", style.id).apply()
                        },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val image by produceState<ImageBitmap?>(null, style) {
                            value = withContext(Dispatchers.Default) { moonThumbnail(style) }
                        }
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .aspectRatio(0.62f)
                                .border(if (on) 2.dp else 1.dp, if (on) Emerald else Silver.copy(alpha = 0.25f))
                        ) {
                            image?.let {
                                Image(it, null, Modifier.fillMaxSize().padding(2.dp), contentScale = ContentScale.Crop)
                            }
                        }
                        BasicText(
                            style.label,
                            style = TextStyle(if (on) Emerald else Silver, 13.sp),
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .border(1.dp, Emerald)
                    .clickable { startActivity(Intent(this@ChargingPickerActivity, ChargingActivity::class.java)) }
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                BasicText("PREVIEW ON FULL SCREEN", style = TextStyle(Silver, 13.sp))
            }
        }
    }

    private fun moonThumbnail(style: MoonStyle): ImageBitmap {
        val width = 360
        val height = 580
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val density = resources.displayMetrics.density * width / resources.displayMetrics.widthPixels
        if (style == MoonStyle.KHEPRI) {
            MoonCharge().also { it.build(width.toFloat(), height.toFloat(), density) }.draw(Canvas(bitmap), 3.3f, 68)
        } else {
            MoonScenes().also { it.build(width.toFloat(), height.toFloat(), density) }.draw(style, Canvas(bitmap), 3.3f, 68)
        }
        return bitmap.asImageBitmap()
    }

    private fun thumbnail(style: ChargeStyle): ImageBitmap {
        val width = 360
        val height = 580
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val density = resources.displayMetrics.density * width / resources.displayMetrics.widthPixels
        if (style == ChargeStyle.REACTOR) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE
                color = style.tint
                strokeWidth = 5f
            }
            canvas.drawColor(android.graphics.Color.BLACK)
            for (i in 0 until 4) {
                paint.alpha = 255 - i * 55
                canvas.drawCircle(width / 2f, height * 0.44f, 60f + i * 26f, paint)
            }
        } else {
            val art = ChargeArt(style)
            art.build(width.toFloat(), height.toFloat(), density)
            art.draw(canvas, 3.3f, 68)
        }
        return bitmap.asImageBitmap()
    }
}
