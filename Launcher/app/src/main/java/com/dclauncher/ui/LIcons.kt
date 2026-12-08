package com.dclauncher.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import com.dclauncher.data.Category
import com.dclauncher.data.WeatherKind

/** Minimalistische Linien-Symbole (24er Raster), weiß – werden über `tint` eingefärbt. */
object LIcons {
    private fun c(cx: Float, cy: Float, r: Float) =
        "M${cx - r},$cy a$r,$r 0 1,0 ${2 * r},0 a$r,$r 0 1,0 ${-2 * r},0"

    private fun rr(x: Float, y: Float, w: Float, h: Float, r: Float) =
        "M${x + r},$y h${w - 2 * r} a$r,$r 0 0 1 $r,$r v${h - 2 * r} a$r,$r 0 0 1 -$r,$r " +
            "h${-(w - 2 * r)} a$r,$r 0 0 1 -$r,-$r v${-(h - 2 * r)} a$r,$r 0 0 1 $r,-$r z"

    private fun icon(name: String, vararg paths: String, width: Float = 1.7f): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach {
                addPath(
                    pathData = addPathNodes(it),
                    fill = null,
                    stroke = SolidColor(Color.White),
                    strokeLineWidth = width,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    val Grid by lazy {
        icon("grid", rr(4f, 4f, 6.5f, 6.5f, 1.6f), rr(13.5f, 4f, 6.5f, 6.5f, 1.6f), rr(4f, 13.5f, 6.5f, 6.5f, 1.6f), rr(13.5f, 13.5f, 6.5f, 6.5f, 1.6f))
    }
    val Users by lazy { icon("users", c(9f, 8f, 3.5f), "M2.5,20a6.5,6.5 0 0 1 13,0", "M16,4.5a3.5,3.5 0 0 1 0,7", "M18,14a6,6 0 0 1 3.5,6") }
    val Play by lazy { icon("play", rr(3f, 5f, 18f, 14f, 3f), "M10,9l5,3l-5,3z") }
    val Tool by lazy {
        icon("tool", "M14.7,6.3a1,1 0 0 0 0,1.4l1.6,1.6a1,1 0 0 0 1.4,0l3.8,-3.8a6,6 0 0 1 -7.9,7.9l-6.9,6.9a2.1,2.1 0 0 1 -3,-3l6.9,-6.9a6,6 0 0 1 7.9,-7.9z")
    }
    val Game by lazy { icon("game", rr(2f, 7f, 20f, 11f, 5f), "M7,11v3", "M5.5,12.5h3", "M15,12h0.01", "M18,13h0.01", width = 1.8f) }
    val Bag by lazy { icon("bag", "M5,8h14l-1,13h-12z", "M9,8a3,3 0 0 1 6,0") }
    val Dots by lazy { icon("dots", c(5f, 12f, 1.2f), c(12f, 12f, 1.2f), c(19f, 12f, 1.2f)) }
    val Lock by lazy { icon("lock", rr(5f, 11f, 14f, 10f, 2f), "M8,11v-4a4,4 0 0 1 8,0v4") }
    val Search by lazy { icon("search", c(11f, 11f, 7f), "M21,21l-5,-5") }
    val Pen by lazy { icon("pen", "M4,20l4,-1l11,-11l-3,-3l-11,11z", "M14,7l3,3") }
    val Gear by lazy {
        icon("gear", c(12f, 12f, 3f), "M12,2v3", "M12,19v3", "M2,12h3", "M19,12h3", "M4.9,4.9l2.1,2.1", "M17,17l2.1,2.1", "M4.9,19.1l2.1,-2.1", "M17,7l2.1,-2.1")
    }
    val Keyboard by lazy {
        icon("keyboard", rr(2f, 6f, 20f, 12f, 2f), "M6,10h0.01", "M10,10h0.01", "M14,10h0.01", "M18,10h0.01", "M7,14h10", width = 1.7f)
    }
    val Backspace by lazy { icon("backspace", "M21,5h-12l-6,7l6,7h12a1,1 0 0 0 1,-1v-12a1,1 0 0 0 -1,-1z", "M12,9l6,6", "M18,9l-6,6") }
    val Space by lazy { icon("space", "M4,11v4h16v-4") }
    val Close by lazy { icon("close", "M6,6l12,12", "M18,6l-12,12") }
    val Plus by lazy { icon("plus", "M12,5v14", "M5,12h14") }
    val Minus by lazy { icon("minus", "M5,12h14") }
    val Trash by lazy { icon("trash", "M4,7h16", "M10,11v6", "M14,11v6", "M5,7l1,13h12l1,-13", "M9,7v-3h6v3") }
    val Info by lazy { icon("info", c(12f, 12f, 9f), "M12,16v-5", "M12,8h0.01") }
    val Check by lazy { icon("check", "M5,12l5,5l9,-10") }
    val Globe by lazy { icon("globe", c(12f, 12f, 9f), "M3,12h18", "M12,3a14,14 0 0 1 0,18", "M12,3a14,14 0 0 0 0,18") }
    val Store by lazy { icon("store", "M5,8h14l-1,13h-12z", "M9,8a3,3 0 0 1 6,0") }
    val Calendar by lazy { icon("calendar", rr(3f, 5f, 18f, 16f, 2f), "M3,10h18", "M8,3v4", "M16,3v4") }
    val Clock by lazy { icon("clock", c(12f, 12f, 9f), "M12,7v5l3,2") }
    val Home by lazy { icon("home", "M3,11l9,-7l9,7", "M5,10v10h14v-10") }
    val Move by lazy { icon("move", "M12,3v18", "M3,12h18", "M9,6l3,-3l3,3", "M9,18l3,3l3,-3", "M6,9l-3,3l3,3", "M18,9l3,3l-3,3") }
    val Image by lazy { icon("image", rr(3f, 4f, 18f, 16f, 3f), c(9f, 10f, 1.6f), "M21,16l-5,-5l-9,9") }
    val Hand by lazy { icon("hand", "M7,11v-5a1.5,1.5 0 0 1 3,0v5", "M10,10v-6a1.5,1.5 0 0 1 3,0v6", "M13,10v-4.5a1.5,1.5 0 0 1 3,0v6.5", "M16,9a1.5,1.5 0 0 1 3,0v4a8,8 0 0 1 -8,8h-1a6,6 0 0 1 -5,-3l-2.5,-4.5a1.5,1.5 0 0 1 2.6,-1.5l1.9,3") }
    val Torch by lazy { icon("torch", "M8,2h8v4l-2,4v12h-4v-12l-2,-4z", "M8,6h8") }
    val Eye by lazy { icon("eye", "M2,12s4,-7 10,-7s10,7 10,7s-4,7 -10,7s-10,-7 -10,-7z", c(12f, 12f, 3f)) }
    val EyeOff by lazy { icon("eyeoff", "M3,3l18,18", "M10.6,5.1a10,10 0 0 1 1.4,-0.1c6,0 10,7 10,7a17,17 0 0 1 -2.6,3.4", "M6.6,6.6c-2.9,1.9 -4.6,5.4 -4.6,5.4s4,7 10,7a9.7,9.7 0 0 0 5.4,-1.6", "M9.9,9.9a3,3 0 0 0 4.2,4.2") }
    val ChevronUp by lazy { icon("cu", "M6,15l6,-6l6,6") }
    val ChevronDown by lazy { icon("cd", "M6,9l6,6l6,-6") }
    val ChevronLeft by lazy { icon("cl", "M15,6l-6,6l6,6") }
    val ChevronRight by lazy { icon("cr", "M9,6l6,6l-6,6") }
    val Magnet by lazy { icon("magnet", "M6,4v8a6,6 0 0 0 12,0v-8", "M6,8h4", "M14,8h4", "M10,4v8a2,2 0 0 0 4,0v-8") }
    val Sun by lazy { icon("sun", c(12f, 12f, 4f), "M12,2v2", "M12,20v2", "M2,12h2", "M20,12h2", "M4.9,4.9l1.4,1.4", "M17.7,17.7l1.4,1.4", "M4.9,19.1l1.4,-1.4", "M17.7,6.3l1.4,-1.4") }
    val Cloud by lazy { icon("cloud", "M7,18a4,4 0 0 1 0,-8a6,6 0 0 1 11.5,1.5a3.3,3.3 0 0 1 -0.5,6.5z") }
    val CloudSun by lazy { icon("cloudsun", "M8,6a4,4 0 0 1 7,1", "M5,4l1,1", "M8,2v1", "M8,20a3.5,3.5 0 0 1 0,-7a5,5 0 0 1 9.6,1.3a3,3 0 0 1 -0.6,5.7z") }
    val Rain by lazy { icon("rain", "M7,15a4,4 0 0 1 0,-8a6,6 0 0 1 11.5,1.5a3.3,3.3 0 0 1 -0.5,6.5z", "M8,18l-1,3", "M12,18l-1,3", "M16,18l-1,3") }
    val Snow by lazy { icon("snow", "M7,15a4,4 0 0 1 0,-8a6,6 0 0 1 11.5,1.5a3.3,3.3 0 0 1 -0.5,6.5z", "M8,19h0.01", "M12,20h0.01", "M16,19h0.01", width = 2f) }
    val Storm by lazy { icon("storm", "M7,15a4,4 0 0 1 0,-8a6,6 0 0 1 11.5,1.5a3.3,3.3 0 0 1 -0.5,6.5z", "M12,14l-2,4h4l-2,4") }
    val Fog by lazy { icon("fog", "M4,10h16", "M6,14h12", "M4,18h16") }

    fun forCategory(c: Category): ImageVector = when (c) {
        Category.ALL -> Grid
        Category.SOCIAL -> Users
        Category.MEDIA -> Play
        Category.TOOLS -> Tool
        Category.GAMES -> Game
        Category.SHOPPING -> Bag
        Category.OTHER -> Dots
        Category.HIDDEN -> Lock
    }

    fun forWeather(k: WeatherKind): ImageVector = when (k) {
        WeatherKind.CLEAR -> Sun
        WeatherKind.PARTLY -> CloudSun
        WeatherKind.CLOUDY -> Cloud
        WeatherKind.FOG -> Fog
        WeatherKind.RAIN -> Rain
        WeatherKind.SNOW -> Snow
        WeatherKind.STORM -> Storm
    }
}
