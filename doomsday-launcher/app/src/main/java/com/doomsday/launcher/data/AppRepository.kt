package com.doomsday.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Telephony
import android.util.LruCache
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class Glyph { PHONE, MESSAGES, CAMERA, BROWSER, SETTINGS, MUSIC }

@Immutable
data class AppEntry(
    val label: String,
    val component: ComponentName,
    val glyph: Glyph?
) {
    val key: String = component.flattenToString()
}

/** [monochrome] bitmaps are alpha masks that are painted silver when drawn. */
@Immutable
data class IconBitmap(val image: ImageBitmap, val monochrome: Boolean)

class AppRepository(private val context: Context) {
    private val pm: PackageManager = context.packageManager
    private val sizePx = (56 * context.resources.displayMetrics.density).toInt()

    private val cache = object : LruCache<String, IconBitmap>(
        (Runtime.getRuntime().maxMemory() / 1024 / 8).toInt()
    ) {
        override fun sizeOf(key: String, value: IconBitmap): Int =
            value.image.width * value.image.height * 4 / 1024
    }

    suspend fun loadApps(): List<AppEntry> = withContext(Dispatchers.IO) {
        val glyphs = defaultGlyphPackages()
        val used = HashSet<Glyph>()
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        pm.queryIntentActivities(query, 0)
            .filter { it.activityInfo.packageName != context.packageName }
            .map { info ->
                val pkg = info.activityInfo.packageName
                val glyph = glyphs[pkg]?.takeIf { used.add(it) }
                AppEntry(
                    label = info.loadLabel(pm).toString(),
                    component = ComponentName(pkg, info.activityInfo.name),
                    glyph = glyph
                )
            }
            .sortedBy { it.label.lowercase() }
    }

    private fun defaultGlyphPackages(): Map<String, Glyph> {
        val result = HashMap<String, Glyph>()
        fun add(packageName: String?, glyph: Glyph) {
            if (packageName != null && packageName != "android") result.putIfAbsent(packageName, glyph)
        }
        fun resolve(intent: Intent): String? =
            pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName

        add(resolve(Intent(Intent.ACTION_DIAL)), Glyph.PHONE)
        add(runCatching { Telephony.Sms.getDefaultSmsPackage(context) }.getOrNull(), Glyph.MESSAGES)
        add(resolve(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)), Glyph.CAMERA)
        add(resolve(Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com"))), Glyph.BROWSER)
        add("com.android.settings", Glyph.SETTINGS)
        listOf(
            "com.sec.android.app.music",
            "com.google.android.apps.youtube.music",
            "com.spotify.music",
            "com.miui.player"
        ).firstOrNull { pm.getLaunchIntentForPackage(it) != null }?.let { add(it, Glyph.MUSIC) }
        return result
    }

    fun cached(app: AppEntry, tinted: Boolean): IconBitmap? = cache.get(cacheKey(app, tinted))

    private fun cacheKey(app: AppEntry, tinted: Boolean) = "${app.key}|$tinted"

    suspend fun loadIcon(app: AppEntry, tinted: Boolean): IconBitmap? = withContext(Dispatchers.IO) {
        cached(app, tinted) ?: runCatching { render(app, tinted) }.getOrNull()
            ?.also { cache.put(cacheKey(app, tinted), it) }
    }

    private fun render(app: AppEntry, tinted: Boolean): IconBitmap {
        val icon = pm.getActivityIcon(app.component)
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        if (tinted && Build.VERSION.SDK_INT >= 33 && icon is AdaptiveIconDrawable) {
            val mono = icon.monochrome
            if (mono != null) {
                // Adaptive layers are 108 units wide with only the middle 72 visible.
                val bleed = sizePx / 4
                mono.setBounds(-bleed, -bleed, sizePx + bleed, sizePx + bleed)
                mono.draw(canvas)
                return IconBitmap(bitmap.asImageBitmap(), monochrome = true)
            }
        }
        icon.setBounds(0, 0, sizePx, sizePx)
        icon.draw(canvas)
        return IconBitmap(bitmap.asImageBitmap(), monochrome = false)
    }

    fun evictAll() = cache.evictAll()
}
