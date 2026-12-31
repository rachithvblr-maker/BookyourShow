package com.doomsday.launcher

import com.doomsday.launcher.ui.PortalArt
import com.doomsday.launcher.charging.MoonScenes
import com.doomsday.launcher.charging.MoonStyle
import com.doomsday.launcher.ui.HieroglyphTimeFormatter
import com.doomsday.launcher.ui.ThemeMode
import java.util.concurrent.TimeUnit
import org.robolectric.shadows.ShadowLooper
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import com.doomsday.launcher.ui.glyphTypeface
import com.doomsday.launcher.ui.HieroglyphMapper
import com.doomsday.launcher.ui.ThemeState
import com.doomsday.launcher.wallpaper.MoonScene
import com.doomsday.launcher.charging.MoonCharge
import com.doomsday.launcher.boot.IntroView
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.doomsday.launcher.charging.ChargeArt
import com.doomsday.launcher.charging.ChargeStyle
import com.doomsday.launcher.wallpaper.IncursionScene
import com.doomsday.launcher.wallpaper.Wallpaper
import com.doomsday.launcher.wallpaper.Worlds
import com.doomsday.launcher.core.Extras
import com.doomsday.launcher.ui.Centerpiece
import com.doomsday.launcher.ui.RealmClock
import org.robolectric.Shadows.shadowOf
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

private const val W = 360
private const val H = 740
private const val COLUMNS = 5

/** Draws every wallpaper and charging style into contact sheets. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class PreviewTest {
    private fun sheet(name: String, labels: List<String>, draw: (Int, Canvas) -> Unit) {
        val rows = (labels.size + COLUMNS - 1) / COLUMNS
        val out = Bitmap.createBitmap(W * COLUMNS, (H + 40) * rows, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.DKGRAY)
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 26f
            textAlign = Paint.Align.CENTER
        }
        labels.forEachIndexed { i, label ->
            val tile = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
            draw(i, Canvas(tile))
            val x = (i % COLUMNS) * W.toFloat()
            val y = (i / COLUMNS) * (H + 40f)
            canvas.drawBitmap(tile, x, y, null)
            canvas.drawText(label, x + W / 2f, y + H + 29f, text)
        }
        val folder = File("build/previews").apply { mkdirs() }
        File(folder, "$name.png").outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Before
    fun synchronous() {
        IncursionScene.background = false
    }

    @Test
    fun wallpapers() {
        val all = Wallpaper.entries
        sheet("wallpapers", all.map { it.label }) { i, canvas ->
            val scene = all[i].create()
            scene.build(W.toFloat(), H.toFloat(), 1f)
            scene.render(canvas, 4.82f, 1f, 68)
        }
    }

    @Test
    fun collision() {
        val moments = listOf(3600f, 600f, 90f, 5f, -0.8f, -1.3f, -2.6f, -5f, -10f, -40f)
        sheet("collision", moments.map { "T ${-it}s" }) { i, canvas ->
            val scene = IncursionScene(Worlds.entries[0], { moments[i] })
            scene.build(W.toFloat(), H.toFloat(), 1f)
            scene.render(canvas, 4.82f, 1f, 68)
        }
    }

    /** Each story at five moments, to check the whole loop. */
    @Test
    fun stories() {
        val all = ChargeStyle.entries.filter { it.isStory }
        val moments = listOf(1.2f, 3.3f, 6.9f, 8.3f, 10.5f)
        all.chunked(5).forEachIndexed { page, group ->
            sheet("stories${page + 1}", group.flatMap { s -> moments.map { "${s.label} ${it}s" } }) { i, canvas ->
                val art = ChargeArt(group[i / 5])
                art.build(W.toFloat(), H.toFloat(), 1f)
                art.draw(canvas, moments[i % 5], 68)
            }
        }
    }

    @Test
    fun charging() {
        val all = ChargeStyle.entries.filter { it != ChargeStyle.REACTOR }
        sheet("charging", all.map { it.label }) { i, canvas ->
            val art = ChargeArt(all[i])
            art.build(W.toFloat(), H.toFloat(), 1f)
            art.draw(canvas, 3.3f, 68)
        }
    }

    /** The Moon realm: wallpaper, charging fill levels, intro moments and the bundled glyphs. */
    @Test
    fun moon() {
        val context = RuntimeEnvironment.getApplication()
        ThemeState.load(context)
        val labels = listOf("wallpaper", "charge 20", "charge 85") +
            listOf(0.1f, 0.35f, 0.6f, 0.775f, 0.85f).map { "intro $it" } + listOf("glyphs")
        val points = listOf(0.1f, 0.35f, 0.6f, 0.775f, 0.85f)
        sheet("moon", labels) { i, canvas ->
            when (i) {
                0 -> MoonScene().also { it.build(W.toFloat(), H.toFloat(), 1f) }.render(canvas, 4.8f, 1f, 68)
                1, 2 -> MoonCharge().also { it.build(W.toFloat(), H.toFloat(), 1f) }.draw(canvas, 3.3f, if (i == 1) 20 else 85)
                8 -> {
                    canvas.drawColor(Color.BLACK)
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.WHITE
                        textSize = 34f
                        typeface = glyphTypeface(context)
                    }
                    listOf("Messages", "Phone", "Camera", "Browser", "Music", "Settings", "Switch Realm", "WhatsApp", "YouTube", "Play Store 45%",
                        HieroglyphTimeFormatter.time(10, 6), HieroglyphTimeFormatter.time(23, 59),
                        HieroglyphTimeFormatter.date(29, 12))
                        .forEachIndexed { row, word -> canvas.drawText(HieroglyphMapper.translate(word), 30f, 50f + row * 48f, paint) }
                }
                else -> {
                    val view = IntroView(context) { points[i - 3] }
                    view.layout(0, 0, W, H)
                    view.draw(canvas)
                }
            }
        }
    }

    /** Starts the real home screen in both realms, so a crash on launch shows up here. */
    @Test
    @Config(sdk = [34], qualifiers = "w360dp-h780dp-xhdpi")
    fun moonOrbit() = wheel(ThemeMode.MOON_KNIGHT, Centerpiece.ORBITAL_RING)

    @Test
    @Config(sdk = [34], qualifiers = "w360dp-h780dp-xhdpi")
    fun moonHelix() = wheel(ThemeMode.MOON_KNIGHT, Centerpiece.HELIX_ARC)

    @Test
    @Config(sdk = [34], qualifiers = "w360dp-h780dp-xhdpi")
    fun moonRadar() = wheel(ThemeMode.MOON_KNIGHT, Centerpiece.ECLIPSE_RADAR)

    @Test
    @Config(sdk = [34], qualifiers = "w360dp-h780dp-xhdpi")
    fun doomOrbit() = wheel(ThemeMode.DOOMSDAY, Centerpiece.ORBITAL_RING)

    @Test
    @Config(sdk = [34], qualifiers = "w360dp-h780dp-xhdpi")
    fun doomHelix() = wheel(ThemeMode.DOOMSDAY, Centerpiece.HELIX_ARC)

    @Test
    @Config(sdk = [34], qualifiers = "w360dp-h780dp-xhdpi")
    fun doomRadar() = wheel(ThemeMode.DOOMSDAY, Centerpiece.ECLIPSE_RADAR)

    private fun wheel(realm: ThemeMode, piece: Centerpiece) {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("doomsday", 0).edit().putBoolean("boot", false).commit()
        // Stand-in apps, so the wheel has something on it.
        val packages = shadowOf(context.packageManager)
        listOf("Maps", "Photos", "Music", "Mail", "Clock", "Files", "Chat", "Video", "Notes", "Store").forEach { name ->
            val component = android.content.ComponentName("com.demo." + name.lowercase(), "com.demo.$name")
            packages.addActivityIfNotPresent(component)
            packages.addIntentFilterForActivity(
                component,
                android.content.IntentFilter(android.content.Intent.ACTION_MAIN).apply {
                    addCategory(android.content.Intent.CATEGORY_LAUNCHER)
                }
            )
        }
        // Daytime, so the evening curfew does not refuse the Doomsday realm.
        RealmClock.hour = { 12 }
        // One screen per test, as only a fresh environment redraws when the apps arrive.
        ThemeState.commit(context, realm)
        Extras.load(context)
        Extras.onboarded = true
        Extras.centerpiece = piece.name
            val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
            // The app list loads off the main thread.
            val model = androidx.lifecycle.ViewModelProvider(controller.get())[LauncherViewModel::class.java]
            var waits = 0
            while (model.apps.isEmpty() && waits++ < 500) {
                androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
                ShadowLooper.idleMainLooper(20, TimeUnit.MILLISECONDS)
                Thread.sleep(20)
            }
            assertEquals(false, model.apps.isEmpty())
            repeat(80) {
                androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
                ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
                Thread.sleep(10)
            }
            val view = controller.get().window.decorView
        val shot = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(shot))
        controller.pause().stop().destroy()
        val folder = File("build/previews").apply { mkdirs() }
        val name = "wheel-" + realm.name.lowercase() + "-" + piece.name.lowercase()
        File(folder, "$name.png").outputStream().use { shot.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Every Egyptian charging show, and the app doorway in both realms. */
    @Test
    fun egypt() {
        glyphTypeface(RuntimeEnvironment.getApplication())
        val styles = MoonStyle.entries.filter { it != MoonStyle.KHEPRI }
        sheet("egypt", styles.flatMap { listOf("${it.label} 15", "${it.label} 90") }) { i, canvas ->
            val scenes = MoonScenes().also { it.build(W.toFloat(), H.toFloat(), 1f) }
            scenes.draw(styles[i / 2], canvas, 3.3f, if (i % 2 == 0) 15 else 90)
        }
        val moments = listOf(0.2f, 0.45f, 0.55f, 0.75f, 0.9f)
        sheet("portal", listOf(true, false).flatMap { moon -> moments.map { "$moon $it" } }) { i, canvas ->
            PortalArt().draw(canvas, W.toFloat(), H.toFloat(), 1f, moments[i % 5], i < 5)
        }
    }

    @Test
    fun curfew() {
        assertEquals(
            listOf(true, true, false, false, true, true),
            listOf(0, 7, 8, 17, 18, 23).map { RealmClock.locks(it) }
        )
        val context = RuntimeEnvironment.getApplication()
        RealmClock.hour = { 12 }
        ThemeState.commit(context, ThemeMode.DOOMSDAY)
        assertEquals(ThemeMode.DOOMSDAY, ThemeState.mode)
        RealmClock.hour = { 18 }
        ThemeState.enforce(context)
        assertEquals(ThemeMode.MOON_KNIGHT, ThemeState.mode)
        ThemeState.commit(context, ThemeMode.DOOMSDAY)
        ThemeState.switchRealm()
        assertEquals(ThemeMode.MOON_KNIGHT, ThemeState.mode)
        assertEquals(null, ThemeState.pending)
        RealmClock.hour = { 8 }
        ThemeState.enforce(context)
        ThemeState.commit(context, ThemeMode.DOOMSDAY)
        assertEquals(ThemeMode.DOOMSDAY, ThemeState.mode)
    }

    @Test
    fun assistant() {
        val context = RuntimeEnvironment.getApplication()
        val tried = mutableListOf<String?>()
        val second = com.doomsday.launcher.core.Assistant.open(context) {
            tried += it.action
            if (tried.size == 1) throw SecurityException()
        }
        assertEquals(true, second)
        assertEquals(listOf<String?>("android.intent.action.VOICE_COMMAND", "android.intent.action.ASSIST"), tried)
        val none = com.doomsday.launcher.core.Assistant.open(context) { throw android.content.ActivityNotFoundException() }
        assertEquals(false, none)
    }
}
