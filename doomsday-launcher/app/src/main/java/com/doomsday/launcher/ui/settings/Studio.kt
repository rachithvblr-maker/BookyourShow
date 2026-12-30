package com.doomsday.launcher.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.doomsday.launcher.LauncherViewModel
import com.doomsday.launcher.core.Extras
import com.doomsday.launcher.core.IconPacks
import com.doomsday.launcher.core.Override
import com.doomsday.launcher.core.Ring
import com.doomsday.launcher.core.gestures.GestureAction
import com.doomsday.launcher.data.RING_LIMIT
import com.doomsday.launcher.ui.Doom
import com.doomsday.launcher.ui.panels.Chip
import com.doomsday.launcher.ui.panels.Dial
import com.doomsday.launcher.ui.panels.Field
import com.doomsday.launcher.ui.panels.Line
import com.doomsday.launcher.ui.panels.Page
import com.doomsday.launcher.ui.panels.Plain
import com.doomsday.launcher.ui.panels.Slab
import com.doomsday.launcher.ui.safeStart

val QUICK_ACTIONS = listOf(
    "FLASHLIGHT" to "Flashlight", "CAMERA" to "Camera", "ASSISTANT" to "Voice assistant", "ROULETTE" to "App roulette"
)
private val TINTS = listOf(0L to "None", 0x2200E676L to "Emerald", 0x223355FFL to "Lapis", 0x22FF3355L to "Carnelian")
private val COLOURS = listOf(0 to "Keep", 0xFFFF8A80.toInt() to "Red", 0xFF80D8FF.toInt() to "Blue", 0xFFFFE082.toInt() to "Gold")

private enum class Picking { NONE, QUICK_APP, FOCUS, OVERRIDE, RING }

/** The Customization Studio: feel, gestures, looks, orbits, focus and backups. */
@Composable
fun Studio(
    viewModel: LauncherViewModel,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onTour: () -> Unit,
    onVault: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var picking by remember { mutableStateOf(Picking.NONE) }
    var editKey by remember { mutableStateOf("") }
    var ringName by remember { mutableStateOf("") }
    var ringEditing by remember { mutableStateOf(0) }
    val apps = viewModel.apps.filter { it.key !in viewModel.prefs.hidden }

    fun gestureRow(current: String): String {
        val all = GestureAction.entries
        return all[(all.indexOf(GestureAction.of(current)) + 1) % all.size].name
    }

    if (picking != Picking.NONE) {
        Page("Choose apps", { picking = Picking.NONE; editKey = "" }) {
            if (picking == Picking.OVERRIDE && editKey.isNotEmpty()) {
                item { OverrideEditor(viewModel, editKey) { editKey = "" } }
            } else {
                items(apps, key = { it.key }) { app ->
                    val chosen = when (picking) {
                        Picking.QUICK_APP -> Extras.quickApp == app.key
                        Picking.FOCUS -> app.key in Extras.focusApps
                        Picking.RING -> app.key in Extras.rings.getOrNull(ringEditing)?.apps.orEmpty()
                        else -> false
                    }
                    Slab(if (chosen) "CHOSEN" else "APP") {
                        Line(app.label, "") {
                            when (picking) {
                                Picking.QUICK_APP -> { Extras.quickApp = app.key; picking = Picking.NONE }
                                Picking.FOCUS -> Extras.focusApps =
                                    if (chosen) Extras.focusApps - app.key else Extras.focusApps + app.key
                                Picking.RING -> Extras.rings = Extras.rings.mapIndexed { i, ring ->
                                    if (i != ringEditing) ring
                                    else ring.copy(
                                        apps = if (chosen) ring.apps - app.key else (ring.apps + app.key).take(RING_LIMIT)
                                    )
                                }
                                Picking.OVERRIDE -> editKey = app.key
                                Picking.NONE -> Unit
                            }
                        }
                    }
                }
            }
        }
        return
    }

    Page("Customization Studio", onClose) {
        item {
            Slab("LAYOUT AND PHYSICS") {
                Dial("Orbit tilt", Extras.ringTilt, 0.4f..1.6f) { Extras.ringTilt = it }
                Dial("Spin friction", Extras.friction, 0.4f..2.5f) { Extras.friction = it }
                Dial("Icon pod size", Extras.podSize, 54f..96f) { Extras.podSize = it }
                Dial("Particles", Extras.particles, 0f..140f) { Extras.particles = it }
                Dial("Gyroscope parallax", Extras.parallax, 0f..2f) { Extras.parallax = it }
            }
        }
        item {
            Slab("GESTURES  ·  TAP TO CHANGE") {
                Line("Double tap", GestureAction.of(Extras.doubleTap).label) { Extras.doubleTap = gestureRow(Extras.doubleTap) }
                Line("Swipe down", GestureAction.of(Extras.swipeDown).label) { Extras.swipeDown = gestureRow(Extras.swipeDown) }
                Line("Swipe up", GestureAction.of(Extras.swipeUp).label) { Extras.swipeUp = gestureRow(Extras.swipeUp) }
                Line("Two finger pinch", GestureAction.of(Extras.pinch).label) { Extras.pinch = gestureRow(Extras.pinch) }
                Line("Two finger rotate", GestureAction.of(Extras.rotate).label) { Extras.rotate = gestureRow(Extras.rotate) }
                Line("Quick app", apps.firstOrNull { it.key == Extras.quickApp }?.label ?: "Choose") {
                    picking = Picking.QUICK_APP
                }
                val action = QUICK_ACTIONS.indexOfFirst { it.first == Extras.quickAction }.coerceAtLeast(0)
                Line("Hold the core, then release", QUICK_ACTIONS[action].second) {
                    Extras.quickAction = QUICK_ACTIONS[(action + 1) % QUICK_ACTIONS.size].first
                }
            }
        }
        item {
            Slab("LOOKS") {
                Line("Notification glow on apps", if (Extras.badges) "On" else "Off") { Extras.badges = !Extras.badges }
                Line("Notification access", "Open") {
                    context.safeStart(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }
                val packs = remember { listOf("" to "Built in") + IconPacks.installed(context) }
                val pack = packs.indexOfFirst { it.first == Extras.iconPack }.coerceAtLeast(0)
                Line("Icon pack", packs[pack].second) {
                    Extras.iconPack = packs[(pack + 1) % packs.size].first
                    viewModel.refresh()
                }
                Line("Rename or restyle one app", "Choose") { picking = Picking.OVERRIDE }
            }
        }
        item {
            Slab("ORBITS  ·  SWIPE UP OR DOWN ON THE CORE") {
                Plain("The first orbit is your home ring. Add more here.", color = Doom.Steel, size = 12)
                Extras.rings.forEachIndexed { index, ring ->
                    Line(ring.name, "${ring.apps.size} apps  ·  edit") { ringEditing = index; picking = Picking.RING }
                    Chip("Delete " + ring.name) {
                        Extras.ringIndex = 0
                        Extras.rings = Extras.rings.filterIndexed { i, _ -> i != index }
                    }
                }
                Field(ringName, "Name, for example Gaming", { ringName = it }, Modifier.fillMaxWidth().padding(vertical = 6.dp))
                Chip("Add orbit") {
                    if (ringName.isNotBlank() && Extras.rings.size < 5) {
                        Extras.rings = Extras.rings + Ring(ringName.trim(), emptyList())
                        ringName = ""
                    }
                }
            }
        }
        item {
            Slab("FOCUS MODE") {
                val left = (Extras.focusUntil - System.currentTimeMillis()) / 60_000
                Line("Apps to dim and block", "${Extras.focusApps.size} chosen") { picking = Picking.FOCUS }
                if (Extras.focusUntil > System.currentTimeMillis()) {
                    Line("Focusing: $left minutes left", "End") { Extras.focusUntil = 0 }
                } else {
                    Row {
                        listOf(25, 50, 90).forEach { minutes ->
                            Chip("$minutes min") { Extras.focusUntil = System.currentTimeMillis() + minutes * 60_000L }
                        }
                    }
                }
            }
        }
        item {
            Slab("PRIVACY, BACKUP AND HELP") {
                Line("Hidden Chamber", "Open", onVault)
                Line("Export backup (.json)", "Save", onExport)
                Line("Restore backup", "Choose file", onImport)
                Line("Show the tour again", "", onTour)
            }
        }
        if (Extras.labUnlocked) item {
            Slab("DEVELOPER AND SECRETS LAB") {
                Dial("Particle density", Extras.particleBoost, 1f..3f) { Extras.particleBoost = it }
                Dial("Ring and animation speed", Extras.ringSpeed, 0.25f..3f) { Extras.ringSpeed = it }
                Line("Wireframe mode", if (Extras.wireframe) "On" else "Off") { Extras.wireframe = !Extras.wireframe }
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    TINTS.forEach { (value, name) -> Chip(name, Extras.tint == value) { Extras.tint = value } }
                }
            }
        }
    }
}

@Composable
private fun OverrideEditor(viewModel: LauncherViewModel, key: String, onDone: () -> Unit) {
    val current = remember(key) { Extras.overrides()[key] }
    var label by remember(key) { mutableStateOf(current?.label.orEmpty()) }
    var glyph by remember(key) { mutableStateOf(current?.glyph.orEmpty()) }
    var tint by remember(key) { mutableStateOf(current?.tint ?: 0) }
    Slab("CUSTOM LOOK") {
        Field(label, "New name", { label = it }, Modifier.fillMaxWidth())
        Field(glyph, "One emoji or symbol as the icon", { glyph = it.take(4) }, Modifier.fillMaxWidth().padding(vertical = 6.dp))
        Row { COLOURS.forEach { (value, name) -> Chip(name, tint == value) { tint = value } } }
        Row {
            Chip("Save") {
                val empty = label.isBlank() && glyph.isBlank() && tint == 0
                Extras.setOverride(key, if (empty) null else Override(label.trim(), glyph.trim(), tint))
                viewModel.refresh()
                onDone()
            }
            Chip("Reset") {
                Extras.setOverride(key, null)
                viewModel.refresh()
                onDone()
            }
        }
    }
}
