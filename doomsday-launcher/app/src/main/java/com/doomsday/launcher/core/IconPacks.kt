package com.doomsday.launcher.core

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

/** Reads ADW and Nova style icon packs: an appfilter.xml naming a drawable per app. */
object IconPacks {
    private val ACTIONS = listOf("org.adw.launcher.THEMES", "com.novalauncher.THEME")
    private var loaded = ""
    private var map: Map<String, String> = emptyMap()

    fun installed(context: Context): List<Pair<String, String>> {
        val pm = context.packageManager
        return ACTIONS.flatMap { pm.queryIntentActivities(Intent(it), 0) }
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .distinctBy { it.first }
    }

    @Synchronized
    fun icon(context: Context, pack: String, component: ComponentName): Drawable? = runCatching {
        val resources = context.packageManager.getResourcesForApplication(pack)
        if (loaded != pack) {
            map = parse(context, pack)
            loaded = pack
        }
        val name = map["ComponentInfo{${component.packageName}/${component.className}}"] ?: return null
        @Suppress("DiscouragedApi")
        val id = resources.getIdentifier(name, "drawable", pack)
        if (id == 0) null else resources.getDrawable(id, null)
    }.getOrNull()

    private fun parse(context: Context, pack: String): Map<String, String> = runCatching {
        val resources = context.packageManager.getResourcesForApplication(pack)
        @Suppress("DiscouragedApi")
        val id = resources.getIdentifier("appfilter", "xml", pack)
        val parser: XmlPullParser = if (id != 0) resources.getXml(id) else {
            XmlPullParserFactory.newInstance().newPullParser().apply {
                setInput(resources.assets.open("appfilter.xml"), "UTF-8")
            }
        }
        val result = HashMap<String, String>()
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType != XmlPullParser.START_TAG || parser.name != "item") continue
            val component = parser.getAttributeValue(null, "component") ?: continue
            val drawable = parser.getAttributeValue(null, "drawable") ?: continue
            result[component] = drawable
        }
        result
    }.getOrDefault(emptyMap())
}
