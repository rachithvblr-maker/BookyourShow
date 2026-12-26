package com.doomsday.launcher.ui

import android.view.HapticFeedbackConstants
import android.widget.Toast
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.doomsday.launcher.LauncherViewModel
import com.doomsday.launcher.data.DOCK_LIMIT
import com.doomsday.launcher.data.RING_LIMIT
import com.doomsday.launcher.data.dockApps
import com.doomsday.launcher.data.ringApps

/** Full-screen chooser for what sits on the ring and in the dock. */
@Composable
fun HomeEditor(viewModel: LauncherViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val prefs = viewModel.prefs
    var onDock by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }

    val ringKeys = ringApps(viewModel.apps, prefs).map { it.key }
    val dockKeys = dockApps(viewModel.apps, prefs).map { it.key }
    val current = if (onDock) dockKeys else ringKeys
    val limit = if (onDock) DOCK_LIMIT else RING_LIMIT

    // Chosen apps lead the list. The order is fixed per tab so rows do not jump while tapping.
    val ordered = remember(onDock, viewModel.apps) {
        val start = current
        viewModel.apps.filter { it.key !in prefs.hidden }.sortedBy { it.key !in start }
    }
    val shown = ordered.filter { it.label.contains(query.trim(), ignoreCase = true) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xF5040605))
            .clickable(remember { MutableInteractionSource() }, indication = null) {}
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 16.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "HOME APPS",
                color = Doom.Emerald,
                fontSize = 15.sp,
                letterSpacing = 4.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Text(
                "Done",
                color = Doom.Obsidian,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .glass(CircleShape, Doom.Emerald)
                    .clickable(onClick = onDismiss)
                    .padding(horizontal = 20.dp, vertical = 9.dp)
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(false, true).forEach { dockTab ->
                val selected = onDock == dockTab
                val label = if (dockTab) "Dock  ${dockKeys.size}/$DOCK_LIMIT" else "Orbit ring  ${ringKeys.size}/$RING_LIMIT"
                Text(
                    label,
                    color = if (selected) Doom.Obsidian else Doom.Titanium,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .glass(CircleShape, if (selected) Doom.Titanium else Doom.Obsidian)
                        .clickable { onDock = dockTab }
                        .padding(vertical = 11.dp)
                )
            }
        }
        Box(
            Modifier
                .padding(vertical = 12.dp)
                .fillMaxWidth()
                .glass(CircleShape, Doom.Obsidian)
                .padding(horizontal = 20.dp, vertical = 13.dp)
        ) {
            if (query.isEmpty()) Text("Search apps", color = Doom.Steel, fontSize = 15.sp)
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = TextStyle(color = Doom.Titanium, fontSize = 15.sp),
                cursorBrush = SolidColor(Doom.Emerald),
                modifier = Modifier.fillMaxWidth()
            )
        }
        LazyColumn(Modifier.weight(1f)) {
            items(shown, key = { it.key }) { app ->
                val added = app.key in current
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (!added && current.size >= limit) {
                                Toast.makeText(context, "Full. Remove an app first.", Toast.LENGTH_SHORT).show()
                            } else {
                                view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                val next = if (added) current - app.key else current + app.key
                                if (onDock) prefs.saveDock(next) else prefs.saveRing(next)
                            }
                        }
                        .padding(vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppIcon(app, prefs.isTinted(app.key), viewModel.repository, Modifier.size(46.dp))
                    Spacer(Modifier.width(14.dp))
                    Text(
                        app.label,
                        color = Doom.Titanium,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        if (added) "REMOVE" else "ADD",
                        color = if (added) Doom.Titanium else Doom.Obsidian,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .glass(CircleShape, if (added) Doom.Obsidian else Doom.Emerald)
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}
