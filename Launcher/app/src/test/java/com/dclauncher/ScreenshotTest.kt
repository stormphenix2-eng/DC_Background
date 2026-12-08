package com.dclauncher

import android.content.ComponentName
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.os.Process
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.dclauncher.data.AppEntry
import com.dclauncher.data.Category
import com.dclauncher.data.IconSource
import com.github.takahirom.roborazzi.captureRoboImage
import com.dclauncher.ui.LauncherRoot
import com.dclauncher.ui.LauncherTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Zeichnet ein 24er-Linien-Symbol in die Mitte einer adaptiven Icon-Ebene. */
private class GlyphDrawable(pathData: String, private val color: Int) : Drawable() {
    private val path = PathParser().parsePathString(pathData).toPath().asAndroidPath()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        val scale = b.width() * 46f / 108f / 24f
        canvas.save()
        canvas.translate(b.left + (b.width() - 24 * scale) / 2f, b.top + (b.height() - 24 * scale) / 2f)
        canvas.scale(scale, scale)
        paint.color = color
        paint.strokeWidth = 2.1f
        canvas.drawPath(path, paint)
        canvas.restore()
    }

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter }
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

private fun c(cx: Float, cy: Float, r: Float) = "M${cx - r},$cy a$r,$r 0 1,0 ${2 * r},0 a$r,$r 0 1,0 ${-2 * r},0"
private fun rr(x: Float, y: Float, w: Float, h: Float, r: Float) =
    "M${x + r},$y h${w - 2 * r} a$r,$r 0 0 1 $r,$r v${h - 2 * r} a$r,$r 0 0 1 -$r,$r h${-(w - 2 * r)} a$r,$r 0 0 1 -$r,-$r v${-(h - 2 * r)} a$r,$r 0 0 1 $r,-$r z"

private data class Fake(val label: String, val color: Long, val cat: Category, val path: String, val mono: Boolean = true)

private val fakes = listOf(
    Fake("Telefon", 0xFF2ECC71, Category.SOCIAL, "M5,4h4l2,5l-2.5,1.5a11,11 0 0 0 5,5l1.5,-2.5l5,2v4a2,2 0 0 1 -2,2a16,16 0 0 1 -15,-15a2,2 0 0 1 2,-2"),
    Fake("Nachrichten", 0xFF3498DB, Category.SOCIAL, "M21,12a8,8 0 0 1 -11.6,7.1l-5.4,0.9l1,-4.6a8,8 0 1 1 16,-3.4z"),
    Fake("Kamera", 0xFF555555, Category.MEDIA, "M4,8h3l2,-3h6l2,3h3v11h-16z " + c(12f, 13f, 3.5f)),
    Fake("Galerie", 0xFFE67E22, Category.MEDIA, rr(3f, 4f, 18f, 16f, 3f) + " " + c(9f, 10f, 1.6f) + " M21,16l-5,-5l-9,9", mono = false),
    Fake("Browser", 0xFF4285F4, Category.TOOLS, c(12f, 12f, 9f) + " M3,12h18 M12,3a14,14 0 0 1 0,18 M12,3a14,14 0 0 0 0,18"),
    Fake("Mail", 0xFFE74C3C, Category.SOCIAL, rr(3f, 5f, 18f, 14f, 2f) + " M3,7l9,6l9,-6", mono = false),
    Fake("Kalender", 0xFF1ABC9C, Category.TOOLS, rr(3f, 5f, 18f, 16f, 2f) + " M3,10h18 M8,3v4 M16,3v4"),
    Fake("Notizen", 0xFFF1C40F, Category.TOOLS, "M5,3h10l4,4v14h-14z M9,11h6 M9,15h6", mono = false),
    Fake("Musik", 0xFF9B59B6, Category.MEDIA, "M9,18v-13l11,-2v13 " + c(6.5f, 18f, 2.5f) + " " + c(17.5f, 16f, 2.5f)),
    Fake("YouTube", 0xFFC0392B, Category.MEDIA, rr(3f, 5f, 18f, 14f, 3f) + " M10,9l5,3l-5,3z"),
    Fake("Karten", 0xFF27AE60, Category.TOOLS, "M9,4l-6,2v14l6,-2l6,2l6,-2v-14l-6,2z M9,4v14 M15,6v14"),
    Fake("Wetter", 0xFF2980B9, Category.TOOLS, "M7,18a4,4 0 0 1 0,-8a6,6 0 0 1 11.5,1.5a3.3,3.3 0 0 1 -0.5,6.5z", mono = false),
    Fake("Rechner", 0xFF7F8C8D, Category.TOOLS, rr(5f, 3f, 14f, 18f, 2f) + " M8,7h8 M8,12h0.01 M12,12h0.01 M16,12h0.01 M8,16h0.01 M12,16h0.01 M16,16h0.01"),
    Fake("Uhr", 0xFF34495E, Category.TOOLS, c(12f, 12f, 9f) + " M12,7v5l3,2"),
    Fake("Eigene Dateien", 0xFFD35400, Category.TOOLS, "M3,6h6l2,2h10v11h-18z"),
    Fake("Play Store", 0xFF16A085, Category.TOOLS, "M5,8h14l-1,13h-12z M9,8a3,3 0 0 1 6,0"),
    Fake("WhatsApp", 0xFF25A35A, Category.SOCIAL, "M21,3l-18,8l7,3l3,7z M21,3l-11,11"),
    Fake("Instagram", 0xFFC13584, Category.SOCIAL, rr(3f, 3f, 18f, 18f, 5f) + " " + c(12f, 12f, 4f) + " M17.5,6.5h0.01"),
    Fake("Spotify", 0xFF1DB954, Category.MEDIA, c(12f, 12f, 9f) + " M7,10c3,-1 7,-1 10,1 M7.5,13c2.5,-0.8 6,-0.6 8.5,0.8 M8,16c2,-0.6 4.5,-0.5 6.5,0.6", mono = false),
    Fake("Spiele", 0xFF8E44AD, Category.GAMES, rr(2f, 7f, 20f, 11f, 5f) + " M7,11v3 M5.5,12.5h3 M15,12h0.01 M18,13h0.01"),
    Fake("Banking", 0xFF2C3E50, Category.SHOPPING, "M3,10l9,-6l9,6 M5,10v8 M10,10v8 M14,10v8 M19,10v8 M3,20h18"),
    Fake("Fitness", 0xFFE84393, Category.TOOLS, "M12,20s-8,-5 -8,-11a4.5,4.5 0 0 1 8,-2.8a4.5,4.5 0 0 1 8,2.8c0,6 -8,11 -8,11z"),
    Fake("Podcasts", 0xFF6C5CE7, Category.MEDIA, rr(9f, 3f, 6f, 11f, 3f) + " M5,11a7,7 0 0 0 14,0 M12,18v3"),
    Fake("Amazon Shopping", 0xFFFD7E14, Category.SHOPPING, "M3,4h2l2,11h11l2,-8h-14 " + c(9f, 19f, 1.5f) + " " + c(17f, 19f, 1.5f)),
    Fake("Einstellungen", 0xFF636E72, Category.TOOLS, c(12f, 12f, 3f) + " M12,2v3 M12,19v3 M2,12h3 M19,12h3 M4.9,4.9l2.1,2.1 M17,17l2.1,2.1 M4.9,19.1l2.1,-2.1 M17,7l2.1,-2.1"),
    Fake("Samsung Notes", 0xFFF39C12, Category.TOOLS, "M4,20l4,-1l11,-11l-3,-3l-11,11z M14,7l3,3"),
)

private fun fakeApps(): List<AppEntry> = fakes.mapIndexed { i, f ->
    val bg = ColorDrawable(f.color.toInt())
    val source = object : IconSource {
        override fun icon(density: Int): Drawable =
            if (f.mono) AdaptiveIconDrawable(bg, GlyphDrawable(f.path, android.graphics.Color.WHITE), GlyphDrawable(f.path, android.graphics.Color.WHITE))
            else AdaptiveIconDrawable(bg, GlyphDrawable(f.path, android.graphics.Color.WHITE))
        override fun badgedIcon(density: Int): Drawable = icon(density)
    }
    AppEntry(
        key = "com.example.app$i/.Main", label = f.label,
        component = ComponentName("com.example.app$i", "com.example.app$i.Main"),
        user = Process.myUserHandle(), iconSource = source, autoCategory = f.cat, firstInstall = 0L,
    )
}.sortedBy { it.label.lowercase() }

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class ScreenshotBase {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    protected val app: LauncherApp get() = ApplicationProvider.getApplicationContext()

    protected fun shoot(name: String, prepare: (LauncherViewModel) -> Unit = {}, after: () -> Unit = {}) {
        val apps = fakeApps()
        app.apps.replaceAll(apps)
        val key = { label: String -> apps.first { it.label == label }.key }
        app.settings.update {
            it.copy(
                dock = listOf(key("Telefon"), key("Nachrichten"), key("Browser"), key("Kamera")),
                dockInitialized = true,
                hidden = setOf(key("Banking")),
                lockHidden = false,
            )
        }
        val vm = LauncherViewModel(app)
        compose.setContent { LauncherTheme { LauncherRoot(vm, NoopHost) } }
        settle()
        prepare(vm)
        settle()
        after()
        settle()
        compose.onRoot().captureRoboImage("../screenshots/$name.png")
    }

    private fun settle() {
        repeat(6) {
            Thread.sleep(400)
            compose.mainClock.advanceTimeBy(500)
            compose.waitForIdle()
        }
    }
}

object NoopHost : LauncherHost {
    override fun perform(action: String, bounds: android.graphics.Rect?, stylus: Boolean) = Unit
    override fun launch(app: AppEntry, bounds: android.graphics.Rect?) = Unit
    override fun openSettings(page: String?) = Unit
    override fun appInfo(app: AppEntry) = Unit
    override fun uninstall(app: AppEntry) = Unit
    override fun start(intent: android.content.Intent) = Unit
    override fun webSearch(query: String) = Unit
    override fun storeSearch(query: String) = Unit
    override fun unlockHidden(onSuccess: () -> Unit) = onSuccess()
    override fun openClock() = Unit
}

@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class PhoneScreenshots : ScreenshotBase() {
    @Test fun home() = shoot("phone_1_home")
    @Test fun drawer() = shoot("phone_2_drawer", { it.openDrawer() })
    @Test fun searchInk() = shoot("phone_3_search_pen", { it.openSearch(ink = true) })
    @Test fun searchKeyboard() = shoot("phone_4_search_text", { it.openSearch(ink = false) }) {
        compose.onNode(hasSetTextAction()).performTextInput("Ka")
    }
    @Test fun edit() = shoot("phone_5_edit", { vm -> vm.enterEdit(vm.settings.value.layout("portrait").getOrNull(2)?.key) })
}

@Config(sdk = [35], qualifiers = "w1280dp-h800dp-xhdpi")
class TabletScreenshots : ScreenshotBase() {
    @Test fun home() = shoot("tablet_1_home")
    @Test fun drawer() = shoot("tablet_2_drawer", { it.openDrawer() })
    @Test fun searchInk() = shoot("tablet_3_search_pen", { it.openSearch(ink = true) })
}
