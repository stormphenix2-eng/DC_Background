package com.dclauncher.data

import org.json.JSONArray
import org.json.JSONObject

enum class IconStyle(val label: String) {
    GLASS_MONO("Glas · Einfarbig"),
    GLASS_COLOR("Glas · Farbig"),
    ORIGINAL("Original-Icons"),
}

enum class WallpaperMode(val label: String) {
    LAUNCHER("Launcher-Hintergrund (echter Glas-Effekt)"),
    SYSTEM("System-Hintergrund"),
}

enum class GestureType(val label: String, val symbol: String) {
    SWIPE_UP("Wischen nach oben", "↑"),
    SWIPE_DOWN("Wischen nach unten", "↓"),
    SWIPE_LEFT("Wischen nach links", "←"),
    SWIPE_RIGHT("Wischen nach rechts", "→"),
    DOUBLE_TAP("Doppeltippen", "⇊"),
    LONG_PRESS("Lange drücken", "●"),
    TWO_FINGER_UP("Zwei Finger nach oben", "⇈"),
    TWO_FINGER_DOWN("Zwei Finger nach unten", "⇊"),
    PINCH_IN("Zusammenziehen", "⤡"),
    PINCH_OUT("Auseinanderziehen", "⤢"),
}

/** Ein App-Icon auf dem Startbildschirm. Position als Anteil (0..1) der Bildschirmbreite/-höhe. */
data class HomeItem(
    val key: String,
    val fx: Float,
    val fy: Float,
    /** Aktion beim Wischen nach oben auf dem Icon (z. B. eine alternative App). */
    val swipeAction: String? = null,
)

/** Eine selbst gezeichnete Geste: id = Name im Gesten-Speicher. */
data class DrawnGesture(val id: String, val action: String)

const val LAYOUT_PORTRAIT = "portrait"
const val LAYOUT_LANDSCAPE = "landscape"

data class Settings(
    val layouts: Map<String, List<HomeItem>> = emptyMap(),
    val layoutsInitialized: Set<String> = emptySet(),
    val dock: List<String> = emptyList(),
    val dockInitialized: Boolean = false,
    val hidden: Set<String> = emptySet(),
    val categoryOverrides: Map<String, Category> = emptyMap(),
    val gestures: Map<GestureType, String> = defaultGestures(),
    val drawn: List<DrawnGesture> = emptyList(),
    val iconStyle: IconStyle = IconStyle.GLASS_MONO,
    val iconPack: String = "",
    val iconSizeDp: Int = 58,
    val showLabels: Boolean = true,
    val gridStepDp: Int = 8,
    val snapToGrid: Boolean = true,
    val drawerColumnsPhone: Int = 4,
    val drawerColumnsTablet: Int = 0,
    val wallpaperMode: WallpaperMode = WallpaperMode.LAUNCHER,
    val wallpaper: String = "",
    val drawerBlur: Boolean = true,
    val lockHidden: Boolean = true,
    val inkLanguage: String = "de-DE",
    val showClock: Boolean = true,
    val showCalendar: Boolean = true,
    val showWeather: Boolean = true,
    val weatherCity: String = "",
    val weatherLat: Double = Double.NaN,
    val weatherLon: Double = Double.NaN,
    val searchContacts: Boolean = false,
) {
    fun layout(key: String): List<HomeItem> = layouts[key].orEmpty()

    fun toJson(): JSONObject = JSONObject().apply {
        put("layouts", JSONObject().apply {
            layouts.forEach { (k, items) ->
                put(k, JSONArray().apply {
                    items.forEach { item ->
                        put(JSONObject().apply {
                            put("key", item.key); put("fx", item.fx.toDouble()); put("fy", item.fy.toDouble())
                            item.swipeAction?.let { put("swipe", it) }
                        })
                    }
                })
            }
        })
        put("layoutsInitialized", JSONArray(layoutsInitialized.toList()))
        put("dock", JSONArray(dock))
        put("dockInitialized", dockInitialized)
        put("hidden", JSONArray(hidden.toList()))
        put("categoryOverrides", JSONObject().apply { categoryOverrides.forEach { (k, v) -> put(k, v.name) } })
        put("gestures", JSONObject().apply { gestures.forEach { (k, v) -> put(k.name, v) } })
        put("drawn", JSONArray().apply { drawn.forEach { put(JSONObject().put("id", it.id).put("action", it.action)) } })
        put("iconStyle", iconStyle.name)
        put("iconPack", iconPack)
        put("iconSizeDp", iconSizeDp)
        put("showLabels", showLabels)
        put("gridStepDp", gridStepDp)
        put("snapToGrid", snapToGrid)
        put("drawerColumnsPhone", drawerColumnsPhone)
        put("drawerColumnsTablet", drawerColumnsTablet)
        put("wallpaperMode", wallpaperMode.name)
        put("wallpaper", wallpaper)
        put("drawerBlur", drawerBlur)
        put("lockHidden", lockHidden)
        put("inkLanguage", inkLanguage)
        put("showClock", showClock)
        put("showCalendar", showCalendar)
        put("showWeather", showWeather)
        put("weatherCity", weatherCity)
        if (!weatherLat.isNaN()) put("weatherLat", weatherLat)
        if (!weatherLon.isNaN()) put("weatherLon", weatherLon)
        put("searchContacts", searchContacts)
    }

    companion object {
        fun defaultGestures(): Map<GestureType, String> = mapOf(
            GestureType.SWIPE_UP to Actions.DRAWER,
            GestureType.SWIPE_DOWN to Actions.SEARCH,
            GestureType.SWIPE_LEFT to Actions.NONE,
            GestureType.SWIPE_RIGHT to Actions.NONE,
            GestureType.DOUBLE_TAP to Actions.LOCK,
            GestureType.LONG_PRESS to Actions.EDIT,
            GestureType.TWO_FINGER_UP to Actions.RECENTS,
            GestureType.TWO_FINGER_DOWN to Actions.QUICK_SETTINGS,
            GestureType.PINCH_IN to Actions.SETTINGS,
            GestureType.PINCH_OUT to Actions.NONE,
        )

        fun fromJson(o: JSONObject): Settings {
            val d = Settings()
            fun <T> arr(name: String, f: (JSONArray, Int) -> T): List<T> {
                val a = o.optJSONArray(name) ?: return emptyList()
                return (0 until a.length()).map { f(a, it) }
            }
            val layouts = mutableMapOf<String, List<HomeItem>>()
            o.optJSONObject("layouts")?.let { lo ->
                lo.keys().forEach { k ->
                    val a = lo.optJSONArray(k) ?: return@forEach
                    layouts[k] = (0 until a.length()).mapNotNull { i ->
                        val it = a.optJSONObject(i) ?: return@mapNotNull null
                        HomeItem(
                            key = it.optString("key"),
                            fx = it.optDouble("fx", 0.0).toFloat(),
                            fy = it.optDouble("fy", 0.0).toFloat(),
                            swipeAction = if (it.has("swipe")) it.optString("swipe") else null,
                        )
                    }
                }
            }
            val overrides = mutableMapOf<String, Category>()
            o.optJSONObject("categoryOverrides")?.let { co ->
                co.keys().forEach { k -> runCatching { overrides[k] = Category.valueOf(co.getString(k)) } }
            }
            val gestures = d.gestures.toMutableMap()
            o.optJSONObject("gestures")?.let { go ->
                go.keys().forEach { k -> runCatching { gestures[GestureType.valueOf(k)] = go.getString(k) } }
            }
            return Settings(
                layouts = layouts,
                layoutsInitialized = arr("layoutsInitialized") { a, i -> a.getString(i) }.toSet(),
                dock = arr("dock") { a, i -> a.getString(i) },
                dockInitialized = o.optBoolean("dockInitialized", false),
                hidden = arr("hidden") { a, i -> a.getString(i) }.toSet(),
                categoryOverrides = overrides,
                gestures = gestures,
                drawn = arr("drawn") { a, i ->
                    val g = a.getJSONObject(i); DrawnGesture(g.getString("id"), g.getString("action"))
                },
                iconStyle = runCatching { IconStyle.valueOf(o.optString("iconStyle")) }.getOrDefault(d.iconStyle),
                iconPack = o.optString("iconPack", d.iconPack),
                iconSizeDp = o.optInt("iconSizeDp", d.iconSizeDp),
                showLabels = o.optBoolean("showLabels", d.showLabels),
                gridStepDp = o.optInt("gridStepDp", d.gridStepDp),
                snapToGrid = o.optBoolean("snapToGrid", d.snapToGrid),
                drawerColumnsPhone = o.optInt("drawerColumnsPhone", d.drawerColumnsPhone),
                drawerColumnsTablet = o.optInt("drawerColumnsTablet", d.drawerColumnsTablet),
                wallpaperMode = runCatching { WallpaperMode.valueOf(o.optString("wallpaperMode")) }.getOrDefault(d.wallpaperMode),
                wallpaper = o.optString("wallpaper", d.wallpaper),
                drawerBlur = o.optBoolean("drawerBlur", d.drawerBlur),
                lockHidden = o.optBoolean("lockHidden", d.lockHidden),
                inkLanguage = o.optString("inkLanguage", d.inkLanguage),
                showClock = o.optBoolean("showClock", d.showClock),
                showCalendar = o.optBoolean("showCalendar", d.showCalendar),
                showWeather = o.optBoolean("showWeather", d.showWeather),
                weatherCity = o.optString("weatherCity", d.weatherCity),
                weatherLat = o.optDouble("weatherLat", Double.NaN),
                weatherLon = o.optDouble("weatherLon", Double.NaN),
                searchContacts = o.optBoolean("searchContacts", d.searchContacts),
            )
        }
    }
}
