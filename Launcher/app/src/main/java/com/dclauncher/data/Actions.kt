package com.dclauncher.data

/** Aktionen, die Gesten, Wisch-Aktionen auf Icons oder gezeichnete Gesten auslösen können. */
object Actions {
    const val NONE = "none"
    const val DRAWER = "drawer"
    const val SEARCH = "search"
    const val NOTIFICATIONS = "notifications"
    const val QUICK_SETTINGS = "quick_settings"
    const val LOCK = "lock"
    const val RECENTS = "recents"
    const val TORCH = "torch"
    const val EDIT = "edit"
    const val SETTINGS = "settings"

    private const val APP_PREFIX = "app:"

    val builtIns = listOf(
        NONE, DRAWER, SEARCH, NOTIFICATIONS, QUICK_SETTINGS, LOCK, RECENTS, TORCH, EDIT, SETTINGS,
    )

    fun app(key: String) = APP_PREFIX + key
    fun appKey(action: String): String? = if (action.startsWith(APP_PREFIX)) action.removePrefix(APP_PREFIX) else null

    /** Aktionen, die die Bedienungshilfe benötigen (Fallback oder ausschließlich). */
    fun needsAccessibility(action: String) = action == LOCK || action == RECENTS

    fun label(action: String?, appLabel: (String) -> String?): String = when (action) {
        null, NONE -> "Keine Aktion"
        DRAWER -> "App-Raster öffnen"
        SEARCH -> "Suche (Stift/Tastatur)"
        NOTIFICATIONS -> "Benachrichtigungen"
        QUICK_SETTINGS -> "Schnelleinstellungen"
        LOCK -> "Bildschirm sperren"
        RECENTS -> "Letzte Apps"
        TORCH -> "Taschenlampe an/aus"
        EDIT -> "Startbildschirm bearbeiten"
        SETTINGS -> "Launcher-Einstellungen"
        else -> appKey(action)?.let { appLabel(it) ?: "App (nicht installiert)" } ?: action
    }
}
