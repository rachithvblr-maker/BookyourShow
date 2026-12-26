package com.doomsday.launcher.data

const val RING_LIMIT = 12
const val DOCK_LIMIT = 5
private const val DEFAULT_RING = 8

fun dockApps(apps: List<AppEntry>, prefs: LauncherPrefs): List<AppEntry> {
    val visible = apps.filter { it.key !in prefs.hidden }
    val saved = prefs.dock
    if (saved != null) {
        val byKey = visible.associateBy { it.key }
        return saved.mapNotNull { byKey[it] }.take(DOCK_LIMIT)
    }
    val chosen = listOf(Glyph.PHONE, Glyph.MESSAGES, Glyph.CAMERA, Glyph.BROWSER, Glyph.MUSIC)
        .mapNotNull { glyph -> visible.firstOrNull { it.glyph == glyph } }
    return (chosen + visible.filter { it.glyph == Glyph.SETTINGS } + visible).distinct().take(DOCK_LIMIT)
}

fun ringApps(apps: List<AppEntry>, prefs: LauncherPrefs): List<AppEntry> {
    val visible = apps.filter { it.key !in prefs.hidden }
    val byKey = visible.associateBy { it.key }
    val saved = prefs.ring
    if (saved != null) return saved.mapNotNull { byKey[it] }.take(RING_LIMIT)
    val dock = dockApps(apps, prefs)
    val pinned = prefs.pinned.mapNotNull { byKey[it] }.take(RING_LIMIT)
    val filler = visible.filter { it !in dock && it !in pinned }
        .take((DEFAULT_RING - pinned.size).coerceAtLeast(0))
    return pinned + filler
}
