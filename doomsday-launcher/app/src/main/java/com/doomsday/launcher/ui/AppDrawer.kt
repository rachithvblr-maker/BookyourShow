package com.doomsday.launcher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.doomsday.launcher.LauncherViewModel
import com.doomsday.launcher.data.AppEntry
import kotlinx.coroutines.launch

/**
 * Lets a downward pull at the top of the grid drag the sheet closed.
 * [drag] moves the sheet by a pixel delta and [settle] finishes the gesture.
 */
private class SheetScroll(
    private val progress: Animatable<Float, *>,
    private val drag: (Float) -> Unit,
    private val settle: (Float) -> Unit,
    private val stretch: (Float) -> Unit,
    private val release: (Float) -> Unit
) : NestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || available.y >= 0f || progress.value >= 1f) return Offset.Zero
        drag(available.y)
        return Offset(0f, available.y)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || available.y == 0f) return Offset.Zero
        if (available.y > 0f) drag(available.y) else stretch(available.y)
        return Offset(0f, available.y)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (progress.value >= 1f) return Velocity.Zero
        settle(available.y)
        return available
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        release(available.y)
        return available
    }
}

@Composable
fun AppDrawer(
    viewModel: LauncherViewModel,
    progress: Animatable<Float, *>,
    open: State<Boolean>,
    drag: (Float) -> Unit,
    settle: (Float) -> Unit,
    onLaunch: (AppEntry, Rect, Offset) -> Unit,
    onMenu: (AppEntry, Offset) -> Unit,
    onSettings: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val appsState = rememberUpdatedState(viewModel.apps)
    val results by remember {
        derivedStateOf {
            val needle = query.trim()
            val visible = appsState.value.filter { it.key !in viewModel.prefs.hidden }
            if (needle.isEmpty()) visible
            else visible.filter { it.label.contains(needle, ignoreCase = true) }
                .sortedBy { !it.label.startsWith(needle, ignoreCase = true) }
        }
    }
    val grid = rememberLazyGridState()
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val overscroll = remember { Animatable(0f) }
    val connection = remember(progress) {
        SheetScroll(
            progress,
            drag,
            settle,
            stretch = { delta -> scope.launch { overscroll.snapTo((overscroll.value + delta * 0.35f).coerceAtLeast(-260f)) } },
            release = { velocity ->
                scope.launch {
                    overscroll.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = 300f), velocity * 0.15f)
                }
            }
        )
    }

    LaunchedEffect(open.value) {
        if (!open.value) {
            query = ""
            focus.clearFocus()
            grid.scrollToItem(0)
        }
    }
    LaunchedEffect(query) { grid.scrollToItem(0) }

    Column(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = (1f - progress.value) * size.height
            }
            .statusBarsPadding()
            .padding(top = 8.dp)
            .glass(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
            .draggable(
                orientation = Orientation.Vertical,
                state = rememberDraggableState { drag(it) },
                onDragStopped = { velocity -> settle(velocity) }
            )
            .nestedScroll(connection)
            .navigationBarsPadding()
            .imePadding()
    ) {
        Box(
            Modifier
                .padding(top = 10.dp)
                .size(width = 40.dp, height = 4.dp)
                .glass(CircleShape, Doom.Steel)
                .align(Alignment.CenterHorizontally)
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .weight(1f)
                    .height(50.dp)
                    .glass(CircleShape, Doom.Obsidian)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) Text("Search the Multiverse Index", color = Doom.Steel, fontSize = 15.sp)
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(color = Doom.Titanium, fontSize = 15.sp),
                    cursorBrush = SolidColor(Doom.Emerald),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = {
                        results.firstOrNull()?.let { onLaunch(it, Rect.Zero, Offset.Zero) }
                    }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier.size(50.dp).glass(CircleShape).clickable(onClickLabel = "Settings") { onSettings() },
                contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.size(22.dp)) {
                    val stroke = Stroke(1.6.dp.toPx())
                    drawCircle(Doom.Titanium, size.width * 0.40f, style = stroke)
                    drawCircle(Doom.Emerald, size.width * 0.14f, style = stroke)
                }
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            state = grid,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            modifier = Modifier.fillMaxSize().graphicsLayer { translationY = overscroll.value }
        ) {
            itemsIndexed(results, key = { _, app -> app.key }) { index, app ->
                AppCard(
                    app = app,
                    tinted = viewModel.prefs.isTinted(app.key),
                    repository = viewModel.repository,
                    onLaunch = onLaunch,
                    onMenu = onMenu,
                    // Staggered entrance driven entirely by the sheet position.
                    modifier = Modifier.graphicsLayer {
                        val delay = index.coerceAtMost(23) * 0.014f
                        val local = ((progress.value - 0.25f - delay) / 0.4f).coerceIn(0f, 1f)
                        alpha = local
                        scaleX = 0.55f + 0.45f * local
                        scaleY = 0.55f + 0.45f * local
                        rotationX = (1f - local) * 55f
                        rotationY = (1f - local) * (if (index % 2 == 0) -35f else 35f)
                        cameraDistance = 10f * density
                        translationY = (1f - local) * 70.dp.toPx()
                    }
                )
            }
        }
    }
}
