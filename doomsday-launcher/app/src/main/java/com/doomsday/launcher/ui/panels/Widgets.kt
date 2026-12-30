package com.doomsday.launcher.ui.panels

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.doomsday.launcher.ui.Doom
import com.doomsday.launcher.ui.Text
import com.doomsday.launcher.ui.glass

/** Text the person typed, or numbers: never turned into hieroglyphs. */
@Composable
fun Plain(text: String, modifier: Modifier = Modifier, color: Color = Doom.Titanium, size: Int = 14, lines: Int = 8) {
    androidx.compose.material3.Text(text, modifier, color = color, fontSize = size.sp, maxLines = lines)
}

/** A full screen page of lazily built cards. */
@Composable
fun Page(title: String, onClose: () -> Unit, content: LazyListScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Doom.Obsidian)
            .clickable(remember { MutableInteractionSource() }, indication = null) {}
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, color = Doom.Emerald, fontSize = 18.sp, letterSpacing = 3.sp)
            Chip("Close", onClick = onClose)
        }
        LazyColumn(Modifier.fillMaxSize(), content = content)
    }
}

/** A carved stone or smoked titanium slab, depending on the realm. */
@Composable
fun Slab(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .glass(RoundedCornerShape(20.dp), Doom.GlassSolid)
            .padding(16.dp)
    ) {
        Text(title, color = Doom.Emerald, fontSize = 11.sp, letterSpacing = 3.sp)
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
fun Chip(label: String, selected: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier
            .padding(3.dp)
            .glass(CircleShape, if (selected) Doom.DeepEmerald else Doom.Glass)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        Text(label, color = Doom.Titanium, fontSize = 12.sp)
    }
}

@Composable
fun Line(label: String, detail: String = "", onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 11.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, Modifier.weight(1f), color = Doom.Titanium, fontSize = 14.sp)
        if (detail.isNotEmpty()) Text(detail, color = Doom.Emerald, fontSize = 12.sp)
    }
}

@Composable
fun Gauge(label: String, value: Float, detail: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Doom.Titanium, fontSize = 13.sp)
        Plain(detail, color = Doom.Steel, size = 12)
    }
    Canvas(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 10.dp).height(7.dp)) {
        val round = CornerRadius(size.height / 2f)
        drawRoundRect(Doom.Steel.copy(alpha = 0.3f), cornerRadius = round)
        drawRoundRect(Doom.Emerald, size = Size(size.width * value.coerceIn(0f, 1f), size.height), cornerRadius = round)
    }
}

@Composable
fun Field(value: String, hint: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.glass(RoundedCornerShape(14.dp), Doom.Obsidian).padding(horizontal = 14.dp, vertical = 12.dp)) {
        if (value.isEmpty()) Plain(hint, color = Doom.Steel)
        BasicTextField(
            value, onChange,
            textStyle = TextStyle(color = Doom.Titanium, fontSize = 14.sp),
            cursorBrush = SolidColor(Doom.Emerald),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun Dial(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Doom.Titanium, fontSize = 13.sp)
        Plain(if (range.endInclusive > 10f) value.toInt().toString() else "%.2f".format(value), color = Doom.Emerald, size = 12)
    }
    Slider(
        value = value.coerceIn(range.start, range.endInclusive),
        onValueChange = onChange,
        valueRange = range,
        colors = SliderDefaults.colors(thumbColor = Doom.Emerald, activeTrackColor = Doom.DeepEmerald)
    )
}
