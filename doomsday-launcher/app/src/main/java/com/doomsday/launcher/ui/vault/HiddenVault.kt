package com.doomsday.launcher.ui.vault

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.os.SystemClock
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.doomsday.launcher.LauncherViewModel
import com.doomsday.launcher.core.Extras
import com.doomsday.launcher.ui.Doom
import com.doomsday.launcher.ui.panels.Chip
import com.doomsday.launcher.ui.panels.Line
import com.doomsday.launcher.ui.panels.Page
import com.doomsday.launcher.ui.panels.Plain
import com.doomsday.launcher.ui.panels.Slab
import com.doomsday.launcher.data.AppEntry

/** Wrong tries are counted for the whole process, so closing the page does not reset them. */
private var wrong = 0
private var lockedUntil = 0L

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

private fun askBiometric(context: Context, cancel: CancellationSignal, onOk: () -> Unit) {
    val activity = context.activity() ?: return
    runCatching {
        if (Build.VERSION.SDK_INT >= 29) {
            @Suppress("DEPRECATION")
            val able = activity.getSystemService(BiometricManager::class.java).canAuthenticate()
            if (able != BiometricManager.BIOMETRIC_SUCCESS) return
        }
        BiometricPrompt.Builder(activity)
            .setTitle("Hidden Chamber")
            .setNegativeButton("Use PIN", activity.mainExecutor) { _, _ -> }
            .build()
            .authenticate(cancel, activity.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) = onOk()
            })
    }
}

@Composable
fun HiddenVault(viewModel: LauncherViewModel, onLaunch: (AppEntry) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf("") }
    var first by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var adding by remember { mutableStateOf(false) }
    val cancel = remember { CancellationSignal() }
    DisposableEffect(Unit) { onDispose { cancel.cancel() } }
    LaunchedEffect(Unit) { if (Extras.hasPin) askBiometric(context, cancel) { open = true } }

    fun submit() {
        if (!Extras.hasPin) {
            when {
                pin.length < 4 -> message = "Use at least 4 digits"
                first.isEmpty() -> { first = pin; message = "Type it again" }
                first == pin -> { Extras.setPin(pin); open = true; message = "" }
                else -> { first = ""; message = "Those did not match" }
            }
        } else if (SystemClock.elapsedRealtime() < lockedUntil) {
            message = "Too many tries. Wait a moment."
        } else if (Extras.checkPin(pin)) {
            wrong = 0
            open = true
        } else {
            wrong++
            if (wrong >= 5) { lockedUntil = SystemClock.elapsedRealtime() + 30_000; wrong = 0 }
            message = "Wrong PIN"
        }
        pin = ""
    }

    Page("Hidden Chamber", onClose) {
        if (!open) {
            item {
                Slab(if (Extras.hasPin) "ENTER PIN" else "CREATE A PIN") {
                    Plain("•".repeat(pin.length).ifEmpty { "----" }, size = 30, color = Doom.Emerald)
                    if (message.isNotEmpty()) Plain(message, color = Doom.Steel, size = 12)
                    listOf("123", "456", "789").forEach { row ->
                        Row { row.forEach { digit -> Chip("  $digit  ") { if (pin.length < 8) pin += digit } } }
                    }
                    Row {
                        Chip("Erase") { pin = pin.dropLast(1) }
                        Chip("  0  ") { if (pin.length < 8) pin += "0" }
                        Chip("Enter", onClick = ::submit)
                    }
                    if (Extras.hasPin) Line("Use fingerprint or face", "") { askBiometric(context, cancel) { open = true } }
                }
            }
        } else {
            val inside = viewModel.apps.filter { it.key in Extras.vault }
            item {
                Slab("PRIVATE APPS") {
                    Plain("Hidden in this launcher only. Android settings still lists them.", color = Doom.Steel, size = 12)
                    Chip(if (adding) "Done" else "Add apps") { adding = !adding }
                }
            }
            if (!adding) {
                items(inside, key = { it.key }) { app ->
                    Slab("APP") {
                        Line(app.label, "Open") { onLaunch(app) }
                        Chip("Take out") {
                            Extras.vault = Extras.vault - app.key
                            viewModel.prefs.setHidden(app.key, false)
                        }
                    }
                }
            } else {
                items(viewModel.apps.filter { it.key !in viewModel.prefs.hidden }, key = { it.key }) { app ->
                    Slab("ADD") {
                        Line(app.label, "Hide here") {
                            Extras.vault = Extras.vault + app.key
                            viewModel.prefs.setHidden(app.key, true)
                        }
                    }
                }
            }
        }
    }
}
