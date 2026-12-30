package com.doomsday.launcher.ui.panels

import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.doomsday.launcher.core.Extras
import com.doomsday.launcher.core.Habit
import com.doomsday.launcher.core.MathEval
import com.doomsday.launcher.core.Note
import com.doomsday.launcher.core.Units
import com.doomsday.launcher.core.day
import com.doomsday.launcher.core.sensors.Haptics
import com.doomsday.launcher.ui.Doom

/** Vault of notes and rituals: scribbles, daily habits, and pocket sums. */
@Composable
fun NotesPanel(onClose: () -> Unit) {
    var draft by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<Long?>(null) }
    var habitName by remember { mutableStateOf("") }
    val notes = Extras.notes.sortedWith(compareByDescending<Note> { it.pinned }.thenByDescending { it.id })

    fun save() {
        val text = draft.trim()
        if (text.isEmpty()) return
        val id = editing
        Extras.notes = if (id == null) Extras.notes + Note(System.currentTimeMillis(), text, false)
        else Extras.notes.map { if (it.id == id) it.copy(text = text) else it }
        draft = ""
        editing = null
    }

    Page("Notes and Rituals", onClose) {
        item {
            Slab(if (editing == null) "QUICK SCRIBE" else "EDITING") {
                Field(draft, "Write something", { draft = it }, Modifier.fillMaxWidth())
                Row(Modifier.padding(top = 8.dp)) { Chip("Save", onClick = ::save) }
            }
        }
        items(notes, key = { it.id }) { note ->
            Slab(if (note.pinned) "PINNED" else "NOTE") {
                Plain(note.text)
                Row(Modifier.padding(top = 8.dp)) {
                    Chip(if (note.pinned) "Unpin" else "Pin") {
                        Extras.notes = Extras.notes.map { if (it.id == note.id) it.copy(pinned = !it.pinned) else it }
                    }
                    Chip("Edit") { editing = note.id; draft = note.text }
                    Chip("Delete") {
                        Extras.notes = Extras.notes.filter { it.id != note.id }
                        if (editing == note.id) { editing = null; draft = "" }
                    }
                }
            }
        }
        item {
            Slab("DAILY RITUALS") {
                Extras.habits.forEachIndexed { index, habit -> HabitRow(index, habit) }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Field(habitName, "New ritual", { habitName = it }, Modifier.weight(1f))
                    Chip("Add") {
                        if (habitName.isNotBlank()) {
                            Extras.habits = Extras.habits + Habit(habitName.trim(), "", 0)
                            habitName = ""
                        }
                    }
                }
            }
        }
        item { Calculator() }
        item { Converter() }
    }
}

@Composable
private fun HabitRow(index: Int, habit: Habit) {
    val context = LocalContext.current
    val done = habit.last == day()
    // A missed day breaks the streak.
    val streak = if (done || habit.last == day(-1)) habit.streak else 0
    fun replace(value: Habit?) {
        Extras.habits = Extras.habits.mapIndexedNotNull { i, old -> if (i == index) value else old }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Chip(if (done) "Done" else "Do", done) {
            if (done) {
                replace(habit.copy(last = if (habit.streak > 1) day(-1) else "", streak = (habit.streak - 1).coerceAtLeast(0)))
            } else {
                replace(habit.copy(last = day(), streak = streak + 1))
                Haptics.buzz(context, 40, 180)
                runCatching {
                    val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 60)
                    tone.startTone(ToneGenerator.TONE_PROP_ACK, 180)
                    Handler(Looper.getMainLooper()).postDelayed({ tone.release() }, 400)
                }
            }
        }
        Plain("${habit.name}  ·  $streak day streak", Modifier.weight(1f).padding(horizontal = 6.dp), size = 13, lines = 2)
        Chip("×") { replace(null) }
    }
}

@Composable
private fun Calculator() {
    var sum by remember { mutableStateOf("") }
    Slab("CALCULATOR") {
        Field(sum, "24*7, (8+2)/4, 2^10", { sum = it }, Modifier.fillMaxWidth())
        val result = MathEval.eval(sum)
        Plain(
            result?.let { "= " + MathEval.show(it) } ?: " ",
            Modifier.padding(top = 8.dp), color = Doom.Emerald, size = 22, lines = 1
        )
    }
}

@Composable
private fun Converter() {
    var group by remember { mutableStateOf("Length") }
    var from by remember { mutableStateOf(0) }
    var to by remember { mutableStateOf(1) }
    var amount by remember { mutableStateOf("1") }
    val units = Units.groups.getValue(group)
    Slab("UNIT CONVERTER") {
        Row { Units.groups.keys.forEach { name -> Chip(name, name == group) { group = name; from = 0; to = 1 } } }
        Field(amount, "Amount", { amount = it }, Modifier.fillMaxWidth().padding(vertical = 6.dp))
        Row {
            Chip("From " + units[from].first) { from = (from + 1) % units.size }
            Chip("To " + units[to].first) { to = (to + 1) % units.size }
        }
        val value = amount.toDoubleOrNull()
        Plain(
            value?.let { MathEval.show(Units.convert(group, it, from, to)) + " " + units[to].first } ?: " ",
            Modifier.padding(top = 8.dp), color = Doom.Emerald, size = 20, lines = 1
        )
    }
}
