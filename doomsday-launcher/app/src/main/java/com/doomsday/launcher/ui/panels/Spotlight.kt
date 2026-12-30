package com.doomsday.launcher.ui.panels

import android.app.SearchManager
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.LaunchedEffect
import com.doomsday.launcher.core.Extras
import com.doomsday.launcher.core.MathEval
import com.doomsday.launcher.data.AppEntry
import com.doomsday.launcher.ui.Doom
import com.doomsday.launcher.ui.safeStart

/** One box for apps, sums, the web, contacts and notes. */
@Composable
fun Spotlight(apps: List<AppEntry>, onLaunch: (AppEntry) -> Unit, onNotes: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val needle = query.trim()
    val found = if (needle.isEmpty()) emptyList()
    else apps.filter { it.label.contains(needle, true) }.sortedBy { !it.label.startsWith(needle, true) }.take(8)
    val notes = if (needle.length < 2) emptyList() else Extras.notes.filter { it.text.contains(needle, true) }.take(5)
    val sum = MathEval.eval(needle)

    Page("Search", onClose) {
        item {
            Field(
                query, "Apps, sums, the web, notes", { query = it },
                Modifier.fillMaxWidth().padding(horizontal = 14.dp).focusRequester(focus)
            )
        }
        if (sum != null) item { Slab("ANSWER") { Plain("= " + MathEval.show(sum), color = Doom.Emerald, size = 24) } }
        items(found, key = { it.key }) { app -> Slab("APP") { Line(app.label, "Open") { onLaunch(app) } } }
        items(notes, key = { "note" + it.id }) { note -> Slab("NOTE") { Line(note.text.take(80), "Open", onNotes) } }
        if (needle.isNotEmpty()) item {
            Slab("BEYOND") {
                Line("Search the web", "Go") {
                    val web = Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, needle)
                    if (web.resolveActivity(context.packageManager) != null) context.safeStart(web)
                    else context.safeStart(
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(needle)))
                    )
                }
                Line("Open contacts", "Go") {
                    context.safeStart(Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI))
                }
            }
        }
    }
}
