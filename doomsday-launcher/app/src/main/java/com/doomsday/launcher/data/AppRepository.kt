package com.doomsday.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import com.doomsday.launcher.core.Extras
import com.doomsday.launcher.core.IconPacks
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
    val glyph: Glyph?,
    /** Changes when the icon pack or a custom look changes, so the icon is drawn again. */
    val style: String = ""
) {
    val key: String = component.flattenToString()
}

/** [monochrome] bitmaps are alpha masks that are painted silver when drawn. */
@Immutable
data class IconBitmap(val image: ImageBitmap, val monochrome: Boolean, val custom: Boolean = false)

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
        val overrides = Extras.overrides()
        val pack = Extras.iconPack
        pm.queryIntentActivities(query, 0)
            .filter { it.activityInfo.packageName != context.packageName }
            .map { info ->
                val pkg = info.activityInfo.packageName
                val glyph = glyphs[pkg]?.takeIf { used.add(it) }
                val component = ComponentName(pkg, info.activityInfo.name)
                val own = overrides[component.flattenToString()]
                val restyled = pack.isNotEmpty() || own?.glyph?.isNotEmpty() == true || (own?.tint ?: 0) != 0
                AppEntry(
                    label = own?.label?.takeIf { it.isNotEmpty() } ?: info.loadLabel(pm).toString(),
                    component = component,
                    glyph = if (restyled) null else glyph,
                    style = "$pack|${own?.glyph}|${own?.tint}"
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

    private fun cacheKey(app: AppEntry, tinted: Boolean) = "${app.key}|$tinted|${app.style}"

    suspend fun loadIcon(app: AppEntry, tinted: Boolean): IconBitmap? = withContext(Dispatchers.IO) {
        cached(app, tinted) ?: runCatching { render(app, tinted) }.getOrNull()
            ?.also { cache.put(cacheKey(app, tinted), it) }
    }

    private fun render(app: AppEntry, tinted: Boolean): IconBitmap {
        val own = Extras.overrides()[app.key]
        val packed = Extras.iconPack.takeIf { it.isNotEmpty() }?.let { IconPacks.icon(context, it, app.component) }
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        if (own != null && own.glyph.isNotEmpty()) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = sizePx * 0.66f
                textAlign = Paint.Align.CENTER
                color = if (own.tint != 0) own.tint else android.graphics.Color.WHITE
            }
            canvas.drawText(own.glyph, sizePx / 2f, sizePx / 2f - (paint.ascent() + paint.descent()) / 2f, paint)
            return IconBitmap(bitmap.asImageBitmap(), monochrome = false, custom = true)
        }
        val icon = packed ?: pm.getActivityIcon(app.component).mutate()
        if (own != null && own.tint != 0) {
            icon.colorFilter = PorterDuffColorFilter(own.tint, PorterDuff.Mode.MULTIPLY)
        }
        val custom = packed != null || (own?.tint ?: 0) != 0
        if (!custom && tinted && Build.VERSION.SDK_INT >= 33 && icon is AdaptiveIconDrawable) {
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
        return IconBitmap(bitmap.asImageBitmap(), monochrome = false, custom = custom)
    }

    fun evictAll() = cache.evictAll()
}
