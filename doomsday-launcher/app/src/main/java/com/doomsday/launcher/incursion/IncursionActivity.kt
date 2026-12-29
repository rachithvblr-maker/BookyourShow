package com.doomsday.launcher.incursion

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import com.doomsday.launcher.ui.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar
import java.util.Date

private val Emerald get() = com.doomsday.launcher.ui.Doom.Emerald
private val Silver get() = com.doomsday.launcher.ui.Doom.Titanium

/** Set when the two worlds collide. */
class IncursionActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        IncursionClock.load(this)
        setContent { Screen() }
    }

    private fun describe(at: Long): String {
        if (at <= System.currentTimeMillis()) return "No collision set"
        val date = Date(at)
        return "Collision: ${DateFormat.getTimeFormat(this).format(date)}, ${DateFormat.format("EEE d MMM", date)}"
    }

    @Composable
    private fun Screen() {
        var at by remember { mutableStateOf(IncursionClock.target) }
        var daily by remember { mutableStateOf(IncursionClock.daily) }
        var place by remember { mutableStateOf(IncursionClock.store(this).getString("incursionPlace", "") ?: "") }

        fun apply(time: Long) {
            at = time
            IncursionClock.set(this, time, daily)
            if (time > 0L && !IncursionAlarm.schedule(this, time)) {
                Toast.makeText(this, "Allow alarms for this app in Settings", Toast.LENGTH_LONG).show()
            }
        }

        Column(
            Modifier.fillMaxSize().background(Color(0xFF040605)).systemBarsPadding()
                .verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            BasicText("INCURSION TIMER", style = TextStyle(Silver, 20.sp, letterSpacing = 4.sp))
            BasicText(describe(at), style = TextStyle(Emerald, 22.sp))
            BasicText(
                "The worlds collide at this time only. A full-screen alert starts 2 minutes before, on your alarm volume.",
                style = TextStyle(Silver, 13.sp)
            )
            Action("PICK THE TIME") {
                val now = Calendar.getInstance()
                TimePickerDialog(
                    this@IncursionActivity, android.R.style.Theme_DeviceDefault_Dialog_Alert,
                    { _, hour, minute ->
                        val chosen = Calendar.getInstance().apply {
                            set(Calendar.HOUR_OF_DAY, hour)
                            set(Calendar.MINUTE, minute)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                            // A time already gone today means tomorrow.
                            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_MONTH, 1)
                        }
                        apply(chosen.timeInMillis)
                    },
                    now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE),
                    DateFormat.is24HourFormat(this@IncursionActivity)
                ).show()
            }
            Action(if (daily) "REPEAT EVERY DAY: ON" else "REPEAT EVERY DAY: OFF") {
                daily = !daily
                if (at > 0L) apply(at)
            }
            BasicText("Collision point, shown in the alert", style = TextStyle(Silver, 13.sp))
            Box(Modifier.fillMaxWidth().border(1.dp, Silver.copy(alpha = 0.3f)).padding(12.dp)) {
                if (place.isEmpty()) BasicText("Earth", style = TextStyle(Silver.copy(alpha = 0.4f), 16.sp))
                BasicTextField(
                    place,
                    {
                        place = it.take(30)
                        IncursionClock.store(this@IncursionActivity).edit().putString("incursionPlace", place).apply()
                    },
                    textStyle = TextStyle(Silver, 16.sp),
                    cursorBrush = SolidColor(Emerald),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Action("TEST THE ALERT (20 SECONDS)") {
                startActivity(
                    Intent(this@IncursionActivity, IncursionAlertActivity::class.java)
                        .putExtra(EXTRA_TARGET, System.currentTimeMillis() + 20_000L)
                )
            }
            Action("ALLOW ALERT OVER OTHER APPS") {
                startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.fromParts("package", packageName, null))
                )
            }
            Action("CANCEL COLLISION") {
                IncursionAlarm.cancel(this@IncursionActivity)
                apply(0L)
            }
        }
    }

    @Composable
    private fun Action(text: String, onClick: () -> Unit) {
        Box(
            Modifier.fillMaxWidth().border(1.dp, Emerald).clickable(onClick = onClick).padding(vertical = 13.dp),
            contentAlignment = Alignment.Center
        ) {
            BasicText(text, style = TextStyle(Silver, 13.sp))
        }
    }
}
