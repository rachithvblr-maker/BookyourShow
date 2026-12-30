package com.doomsday.launcher.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.format.DateUtils
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.doomsday.launcher.peek.PeekStore

/** Notifications read from the home screen, without opening their apps. */
@Composable
fun PeekPanel(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var allowed by remember { mutableStateOf(PeekStore.allowed(context)) }
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 420f)) }
    // Check again on return from the permission screen.
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { allowed = PeekStore.allowed(context) }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xC0000000))
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
    ) {
        Column(
            Modifier
                .statusBarsPadding()
                .padding(12.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    translationY = (enter.value - 1f) * 320.dp.toPx()
                    alpha = enter.value.coerceIn(0f, 1f)
                }
                .glass(RoundedCornerShape(26.dp), Doom.GlassSolid)
                .clickable(remember { MutableInteractionSource() }, indication = null) {}
                .padding(14.dp)
        ) {
            Text("Sneak Peek", color = Doom.Emerald, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            if (!allowed) {
                Text(
                    "Allow notification access to use this",
                    color = Doom.Titanium,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(vertical = 10.dp)
                )
                PeekButton("Allow access") {
                    context.safeStart(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }
                Text(
                    "Greyed out? Open App info, tap the top menu, allow restricted settings",
                    color = Doom.Steel,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(vertical = 10.dp)
                )
                PeekButton("App info") {
                    context.safeStart(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)
                        )
                    )
                }
            } else if (PeekStore.items.isEmpty()) {
                Text("Nothing new", color = Doom.Steel, fontSize = 14.sp, modifier = Modifier.padding(vertical = 18.dp))
            } else {
                LazyColumn(
                    Modifier.padding(top = 8.dp).weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(PeekStore.items, key = { it.key }) { peek ->
                        Column(
                            Modifier.fillMaxWidth().glass(RoundedCornerShape(16.dp), Doom.Obsidian).padding(12.dp)
                        ) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    peek.app,
                                    color = Doom.Emerald,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f)
                                )
                                // Message words are left readable in both realms.
                                androidx.compose.material3.Text(
                                    DateUtils.formatDateTime(context, peek.time, DateUtils.FORMAT_SHOW_TIME),
                                    color = Doom.Steel,
                                    fontSize = 11.sp
                                )
                            }
                            androidx.compose.material3.Text(
                                peek.title, color = Doom.Titanium, fontSize = 14.sp,
                                fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis
                            )
                            androidx.compose.material3.Text(
                                peek.text, color = Doom.Titanium, fontSize = 13.sp,
                                maxLines = 5, overflow = TextOverflow.Ellipsis
                            )
                            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (peek.open != null) {
                                    PeekButton("Open") {
                                        runCatching { peek.open.send() }
                                        onDismiss()
                                    }
                                }
                                if (peek.clearable) PeekButton("Dismiss") { PeekStore.dismiss(peek.key) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PeekButton(label: String, onClick: () -> Unit) {
    Text(
        label,
        color = Doom.Titanium,
        fontSize = 12.sp,
        modifier = Modifier.glass(CircleShape).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp)
    )
}
