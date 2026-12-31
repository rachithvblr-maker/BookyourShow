package com.doomsday.launcher.ui

import android.view.HapticFeedbackConstants
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import android.app.WallpaperManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.doomsday.launcher.boot.BootActivity
import com.doomsday.launcher.charging.ChargingActivity
import com.doomsday.launcher.incursion.IncursionActivity
import com.doomsday.launcher.charging.ChargingPickerActivity
import com.doomsday.launcher.hotspot.EXTRA_RECEIVING
import com.doomsday.launcher.hotspot.HotspotActivity
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import com.doomsday.launcher.core.Extras
import com.doomsday.launcher.core.gestures.GestureAction
import com.doomsday.launcher.ui.panels.Dial
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import android.widget.Toast
import com.doomsday.launcher.wallpaper.WallpaperPickerActivity
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.doomsday.launcher.LauncherViewModel
import com.doomsday.launcher.data.PerformanceMode
import com.doomsday.launcher.wallpaper.DoomsdayWallpaperService

/** Dimmed scrim with a frosted panel that springs up from the bottom. */
@Composable
private fun GlassSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 420f)) }
    val silent = remember { MutableInteractionSource() }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xB3000000))
            .clickable(silent, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            Modifier
                .navigationBarsPadding()
                .padding(14.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    translationY = (1f - enter.value) * 220.dp.toPx()
                    alpha = enter.value.coerceIn(0f, 1f)
                }
                .glass(RoundedCornerShape(28.dp), Doom.GlassSolid)
                // Swallows taps so they do not reach the scrim.
                .clickable(remember { MutableInteractionSource() }, indication = null) {}
                .padding(vertical = 12.dp),
            content = content
        )
    }
}

@Composable
private fun MenuRow(label: String, detail: String? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 15.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = Doom.Titanium, fontSize = 16.sp)
        if (detail != null) Text(detail, color = Doom.Emerald, fontSize = 13.sp)
    }
}

fun Context.openLiveWallpaperPicker() {
    safeStart(
        Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(
            WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
            ComponentName(this, DoomsdayWallpaperService::class.java)
        )
    )
}

fun Context.safeStart(intent: Intent) {
    try {
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        android.widget.Toast.makeText(this, "Not available on this device", android.widget.Toast.LENGTH_SHORT).show()
    } catch (_: SecurityException) {
        android.widget.Toast.makeText(this, "Android blocked this action", android.widget.Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Doom.Titanium, fontSize = 15.sp)
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = Doom.DeepEmerald,
                checkedThumbColor = Doom.Titanium,
                uncheckedTrackColor = Doom.Obsidian
            )
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        color = Doom.Emerald,
        fontSize = 11.sp,
        letterSpacing = 3.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 24.dp, top = 14.dp, bottom = 8.dp)
    )
}

@Composable
fun SettingsSheet(
    viewModel: LauncherViewModel,
    onEditApps: () -> Unit,
    onStudio: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val prefs = viewModel.prefs
    val view = LocalView.current
    var seals by remember { mutableIntStateOf(0) }
    GlassSheet(onDismiss) {
        Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState())) {
            // Holding this for two seconds swaps hieroglyphs and readable letters.
            Text(
                "Settings",
                color = Doom.Titanium,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown()
                            val lifted = withTimeoutOrNull(2000L) {
                                waitForUpOrCancellation()
                                true
                            }
                            if (lifted == null) {
                                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                ThemeState.toggleLatin(context)
                            }
                        }
                    }
                    .padding(horizontal = 24.dp, vertical = 10.dp)
            )
            MenuRow("Customization Studio", "Gestures, orbits, backup", onStudio)
            SectionTitle("REALM")
            if (ThemeState.locked) MenuRow("Moon Knight until 8 AM") {}
            else MenuRow("Switch Realm") { ThemeState.switchRealm() }
            SectionTitle("SOUND")
            ToggleRow("Doomsday Audio", Extras.doomAudio) { Extras.doomAudio = it }
            ToggleRow("Moon Knight Audio", Extras.moonAudio) { Extras.moonAudio = it }
            ToggleRow("Wheel Clicks", Extras.wheelClicks) { Extras.wheelClicks = it }
            ToggleRow("Doomsday reactor cue", Extras.doomCue) { Extras.doomCue = it }
            Column(Modifier.padding(horizontal = 24.dp)) {
                Dial("Doomsday volume", Extras.doomVolume, 0f..1f) { Extras.doomVolume = it }
                Dial("Moon Knight volume", Extras.moonVolume, 0f..1f) { Extras.moonVolume = it }
                Dial("Click volume", Extras.clickVolume, 0f..1f) { Extras.clickVolume = it }
            }
            SectionTitle("WHEEL")
            Centerpiece.entries.forEach { piece ->
                MenuRow(piece.label, if (Centerpiece.current == piece) "On" else null) { Extras.centerpiece = piece.name }
            }
            ToggleRow("Shake to shuffle", Extras.shake) { Extras.shake = it }
            MenuRow("Swipe down from the top", GestureAction.of(Extras.swipeDown).label) {
                val all = GestureAction.entries
                Extras.swipeDown = all[(all.indexOf(GestureAction.of(Extras.swipeDown)) + 1) % all.size].name
            }
            SectionTitle("PERFORMANCE")
            Row(Modifier.padding(horizontal = 18.dp)) {
                PerformanceMode.entries.forEach { mode ->
                    val selected = prefs.mode == mode
                    Text(
                        mode.label,
                        color = if (selected) Doom.Obsidian else Doom.Titanium,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp)
                            .glass(CircleShape, if (selected) Doom.Emerald else Doom.Obsidian)
                            .clickable { prefs.updateMode(mode) }
                            .padding(vertical = 11.dp)
                    )
                }
            }
            SectionTitle("APPEARANCE")
            ToggleRow("Titanium tint on all icons", prefs.tintIcons) { prefs.updateTintAll(it) }
            ToggleRow("DOOMSDAY emblem", prefs.showEmblem) { prefs.updateEmblem(it) }
            ToggleRow("Tilt the eclipse with the phone", prefs.tilt) { prefs.updateTilt(it) }
            ToggleRow("Dark sphere inside the app ring", prefs.sphere) { prefs.updateSphere(it) }
            SectionTitle("INCURSION")
            MenuRow("Set collision time and alert") {
                context.safeStart(Intent(context, IncursionActivity::class.java))
            }
            SectionTitle("CHARGING")
            // The picker offers only the styles of the realm in use.
            MenuRow("Choose charging animation") {
                context.safeStart(Intent(context, ChargingPickerActivity::class.java))
            }
            ToggleRow(
                if (ThemeState.moon) "Egyptian charging animation" else "Doomsday charging animation",
                ThemeState.chargingOn
            ) { ThemeState.setCharging(context, it) }
            ToggleRow("Charging sound", prefs.chargeSound) { prefs.updateChargeSound(it) }
            MenuRow("Preview it") { context.safeStart(Intent(context, ChargingActivity::class.java)) }
            MenuRow(
                "Show over lock screen and apps",
                if (Settings.canDrawOverlays(context)) "Allowed" else "Allow"
            ) {
                context.safeStart(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.fromParts("package", context.packageName, null)
                    )
                )
            }
            MenuRow("Use as screen saver") { context.safeStart(Intent(Settings.ACTION_DREAM_SETTINGS)) }
            SectionTitle("HOTSPOT")
            ToggleRow("Broadcast animation", prefs.hotspot) { prefs.updateHotspot(it) }
            MenuRow("Preview broadcast") { context.safeStart(Intent(context, HotspotActivity::class.java)) }
            SectionTitle("WI-FI")
            ToggleRow("Receiving animation", prefs.wifi) { prefs.updateWifi(it) }
            MenuRow("Preview receiving") {
                context.safeStart(Intent(context, HotspotActivity::class.java).putExtra(EXTRA_RECEIVING, true))
            }
            SectionTitle("START-UP")
            ToggleRow("Intro sound", prefs.intro) { prefs.updateIntro(it) }
            ToggleRow("Intro after restart", prefs.boot) { prefs.updateBoot(it) }
            MenuRow("Replay intro") { context.safeStart(Intent(context, BootActivity::class.java)) }
            SectionTitle("SYSTEM")
            MenuRow("Add or remove home apps", onClick = onEditApps)
            MenuRow("Wallpapers for home and lock screen") {
                context.safeStart(Intent(context, WallpaperPickerActivity::class.java))
            }
            MenuRow("Set live wallpaper", "On Samsung choose Home and lock screens") {
                context.openLiveWallpaperPicker()
            }
            MenuRow("Set as default home app") {
                context.safeStart(Intent(Settings.ACTION_HOME_SETTINGS))
            }
            val hidden = viewModel.apps.filter { it.key in prefs.hidden && it.key !in Extras.vault }
            if (hidden.isNotEmpty()) {
                SectionTitle("HIDDEN APPS")
                hidden.forEach { app ->
                    MenuRow(app.label, "Unhide") { prefs.setHidden(app.key, false) }
                }
            }
            // Seven taps on the version opens the secrets lab.
            val version = remember {
                runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
            }
            MenuRow("Version ${version.orEmpty()}", if (Extras.labUnlocked) "Lab open" else null) {
                if (!Extras.labUnlocked && ++seals >= 7) {
                    Extras.labUnlocked = true
                    Toast.makeText(context, "The seal breaks. The lab is in the Studio.", Toast.LENGTH_LONG).show()
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
