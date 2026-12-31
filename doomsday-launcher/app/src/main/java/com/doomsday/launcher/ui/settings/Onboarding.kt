package com.doomsday.launcher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.doomsday.launcher.ui.Doom
import com.doomsday.launcher.ui.panels.Chip
import com.doomsday.launcher.ui.panels.Plain

private val STEPS = listOf(
    "Spin the ring" to "Drag on the ring to spin it, or shake the phone to shuffle. Double tap the core to change its shape. Swipe left or right away from the ring for the side pages, and down from the top for notifications.",
    "Two realms" to "Press and hold empty space to switch, from 8 AM to 6 PM. Moon Knight holds the night. Triple tap empty space for something bigger.",
    "Make it yours" to "Press and hold empty space for apps, settings and the Live Wallpaper."
)

/** Three short steps for someone new, with a way out at every one. */
@Composable
fun Onboarding(onDone: () -> Unit) {
    var step by remember { mutableStateOf(0) }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xF2000000))
            .clickable(remember { MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center
    ) {
        Column(Modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Plain("${step + 1} / ${STEPS.size}", color = Doom.Steel)
            Spacer(Modifier.height(16.dp))
            Plain(STEPS[step].first, color = Doom.Emerald, size = 28)
            Spacer(Modifier.height(16.dp))
            Plain(STEPS[step].second, size = 16)
            Spacer(Modifier.height(36.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Chip("Skip", onClick = onDone)
                Chip(if (step == STEPS.lastIndex) "Begin" else "Next") {
                    if (step == STEPS.lastIndex) onDone() else step++
                }
            }
        }
    }
}
