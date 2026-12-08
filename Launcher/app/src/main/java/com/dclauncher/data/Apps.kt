package com.dclauncher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.MediaStore
import android.provider.Telephony
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.Collator
import java.text.Normalizer

enum class Category(val label: String) {
    ALL("Alle"),
    SOCIAL("Kommunikation & Social"),
    MEDIA("Medien"),
    TOOLS("Tools & Produktivität"),
    GAMES("Spiele"),
    SHOPPING("Shopping & Finanzen"),
    OTHER("Andere"),
    HIDDEN("Versteckt"),
    ;

    companion object {
        /** Kategorien, die ein Nutzer einer App zuweisen kann. */
        val assignable = listOf(SOCIAL, MEDIA, TOOLS, GAMES, SHOPPING, OTHER)
    }
}

/** Liefert das Icon einer App (austauschbar, damit die Oberfläche auch ohne echte Apps getestet werden kann). */
interface IconSource {
    fun icon(density: Int): Drawable
    fun badgedIcon(density: Int): Drawable
}

class LauncherIconSource(private val info: LauncherActivityInfo) : IconSource {
    override fun icon(density: Int): Drawable = info.getIcon(density)
    override fun badgedIcon(density: Int): Drawable = info.getBadgedIcon(density)
}

class AppEntry(
    val key: String,
    val label: String,
    val component: ComponentName,
    val user: UserHandle,
    val iconSource: IconSource,
    val autoCategory: Category,
    val firstInstall: Long,
) {
    val packageName: String get() = component.packageName
    val isWorkProfile: Boolean get() = user != Process.myUserHandle()
    val searchKey: String = normalize(label)

    override fun equals(other: Any?) = other is AppEntry && other.key == key && other.label == label
    override fun hashCode() = key.hashCode()
}

fun normalize(s: String): String =
    Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

class AppRepository(private val context: Context, private val scope: CoroutineScope) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)
    private val _apps = MutableStateFlow<List<AppEntry>>(emptyList())
    val apps: StateFlow<List<AppEntry>> = _apps.asStateFlow()
    private var byKey: Map<String, AppEntry> = emptyMap()
    private var refreshJob: Job? = null
    var onPackageChanged: ((String) -> Unit)? = null

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) = changed(packageName)
        override fun onPackageAdded(packageName: String, user: UserHandle) = changed(packageName)
        override fun onPackageChanged(packageName: String, user: UserHandle) = changed(packageName)
        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) =
            packageNames.forEach { changed(it) }
        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) =
            packageNames.forEach { changed(it) }
    }

    init {
        runCatching { launcherApps.registerCallback(callback, Handler(Looper.getMainLooper())) }
        refresh()
    }

    private fun changed(pkg: String) {
        onPackageChanged?.invoke(pkg)
        refresh()
    }

    fun get(key: String?): AppEntry? = key?.let { byKey[it] }

    fun refresh() {
        refreshJob?.cancel()
        refreshJob = scope.launch(Dispatchers.IO) {
            val collator = Collator.getInstance()
            val list = mutableListOf<AppEntry>()
            val profiles = runCatching { launcherApps.profiles }.getOrDefault(emptyList())
            for (user in profiles) {
                val serial = userManager.getSerialNumberForUser(user)
                val main = user == Process.myUserHandle()
                for (info in launcherApps.getActivityList(null, user)) {
                    val cn = info.componentName
                    if (cn.packageName == context.packageName) continue
                    val key = cn.flattenToShortString() + if (main) "" else "#$serial"
                    list += AppEntry(
                        key = key,
                        label = info.label?.toString()?.trim().orEmpty().ifEmpty { cn.packageName },
                        component = cn,
                        user = user,
                        iconSource = LauncherIconSource(info),
                        autoCategory = classify(info.applicationInfo, cn.packageName),
                        firstInstall = info.firstInstallTime,
                    )
                }
            }
            list.sortWith { a, b -> collator.compare(a.label, b.label) }
            if (!isActive) return@launch
            byKey = list.associateBy { it.key }
            _apps.value = list
        }
    }

    /** Nur für Tests/Vorschau: ersetzt die App-Liste. */
    internal fun replaceAll(list: List<AppEntry>) {
        refreshJob?.cancel()
        byKey = list.associateBy { it.key }
        _apps.value = list
    }

    fun launch(app: AppEntry, bounds: Rect?, options: Bundle?) {
        launcherApps.startMainActivity(app.component, app.user, bounds, options)
    }

    fun openAppInfo(app: AppEntry) {
        launcherApps.startAppDetailsActivity(app.component, app.user, null, null)
    }

    fun uninstallIntent(app: AppEntry): Intent =
        Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.packageName, null))
            .putExtra(Intent.EXTRA_USER, app.user)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Findet die Launcher-App, die zu einem System-Intent gehört (z. B. Standard-Telefon-App). */
    fun resolve(intent: Intent): AppEntry? {
        val pm = context.packageManager
        val ri = pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) ?: return null
        val pkg = ri.activityInfo?.packageName ?: return null
        if (pkg == "android") return null // Auswahl-Dialog
        return _apps.value.firstOrNull { it.packageName == pkg && !it.isWorkProfile }
    }

    fun byPackage(pkg: String): AppEntry? = _apps.value.firstOrNull { it.packageName == pkg && !it.isWorkProfile }

    fun defaultDock(maxItems: Int): List<String> {
        val candidates = listOfNotNull(
            resolve(Intent(Intent.ACTION_DIAL)),
            Telephony.Sms.getDefaultSmsPackage(context)?.let { byPackage(it) },
            resolve(Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com"))),
            resolve(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)),
            resolve(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_GALLERY)),
            byPackage("com.android.vending"),
        )
        return candidates.map { it.key }.distinct().take(maxItems)
    }

    fun defaultHome(exclude: Collection<String>, count: Int): List<String> {
        val preferred = listOfNotNull(
            resolve(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_GALLERY)),
            resolve(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR)),
            resolve(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_EMAIL)),
            resolve(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MAPS)),
            resolve(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC)),
            resolve(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR)),
            byPackage("com.samsung.android.app.notes"),
            byPackage("com.google.android.youtube"),
            byPackage("com.android.vending"),
            byPackage("com.sec.android.app.clockpackage") ?: byPackage("com.google.android.deskclock"),
            byPackage("com.android.settings"),
            byPackage("com.sec.android.app.myfiles"),
        ).map { it.key }
        val rest = _apps.value.filter { !it.isWorkProfile }.map { it.key }
        return (preferred + rest).distinct().filter { it !in exclude }.take(count)
    }

    companion object {
        private val SOCIAL = listOf(
            "whatsapp", "telegram", "signal", "messag", "mms", "sms", "dialer", "phone", "contacts", "mail",
            "android.gm", "outlook", "instagram", "facebook", "twitter", "snapchat", "tiktok", "musically",
            "discord", "threema", "teams", "zoom", "skype", "linkedin", "reddit", "pinterest", "bereal",
            "viber", "wechat", "line.android", "slack", "mastodon", "bluesky", "katana", "orca",
        )
        private val MEDIA = listOf(
            "music", "spotify", "video", "youtube", "netflix", "player", "camera", "gallery", "photo", "podcast",
            "radio", "twitch", "primevideo", "amazon.avod", "disney", "audible", "soundcloud", "deezer", "tidal",
            "vlc", "plex", "joyn", "zdf", "ardmediathek", "tvnow", "rtl", "dazn", "crunchyroll", "audiobook",
            "snapseed", "lightroom", "capcut", "recorder", "voice",
        )
        private val SHOPPING = listOf(
            "shop", "amazon.mshop", "ebay", "zalando", "temu", "aliexpress", "kleinanzeigen", "lidl", "otto",
            "paypal", "bank", "sparkasse", "comdirect", "n26", "revolut", "trade", "wallet", "pay", "ing.",
            "dkb", "volksbank", "vinted", "shein", "mediamarkt", "saturn", "rewe", "aldi", "kaufland", "idealo",
            "lieferando", "ubereats", "wolt",
        )
        private val GAMES = listOf("game", "games", "supercell", "king.", "rovio", "playrix", "gameloft", "mojang", "roblox")
        private val TOOLS = listOf(
            "calc", "clock", "calendar", "notes", "keep", "files", "myfiles", "settings", "docs", "drive",
            "sheets", "slides", "office", "authenticator", "vpn", "translate", "maps", "navi", "weather",
            "scanner", "tasks", "todo", "onenote", "dropbox", "notion", "obsidian", "chrome", "browser",
            "firefox", "brave", "opera", "sbrowser", "assistant", "googlequicksearchbox", "smartthings",
            "wearable", "health", "fitness", "vending", "store", "bixby", "samsung.android.app",
        )

        fun classify(ai: ApplicationInfo, pkg: String): Category {
            val p = pkg.lowercase()
            when (ai.category) {
                ApplicationInfo.CATEGORY_GAME -> return Category.GAMES
                ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO,
                ApplicationInfo.CATEGORY_IMAGE, ApplicationInfo.CATEGORY_NEWS -> return Category.MEDIA
                ApplicationInfo.CATEGORY_SOCIAL -> return Category.SOCIAL
                ApplicationInfo.CATEGORY_MAPS, ApplicationInfo.CATEGORY_PRODUCTIVITY,
                ApplicationInfo.CATEGORY_ACCESSIBILITY -> return Category.TOOLS
            }
            if ((ai.flags and ApplicationInfo.FLAG_IS_GAME) != 0) return Category.GAMES
            return when {
                SOCIAL.any { p.contains(it) } -> Category.SOCIAL
                SHOPPING.any { p.contains(it) } -> Category.SHOPPING
                GAMES.any { p.contains(it) } -> Category.GAMES
                MEDIA.any { p.contains(it) } -> Category.MEDIA
                TOOLS.any { p.contains(it) } -> Category.TOOLS
                (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0 -> Category.TOOLS
                else -> Category.OTHER
            }
        }

        /** Bewertet, wie gut ein App-Name zur Suchanfrage passt (0 = gar nicht). */
        fun matchScore(app: AppEntry, query: String): Int {
            val q = normalize(query.trim())
            if (q.isEmpty()) return 0
            val name = app.searchKey
            if (name == q) return 100
            if (name.startsWith(q)) return 80
            val words = name.split(' ', '-', '.', '_').filter { it.isNotEmpty() }
            if (words.any { it.startsWith(q) }) return 60
            if (name.contains(q)) return 40
            val initials = words.joinToString("") { it.take(1) }
            if (q.length >= 2 && initials.startsWith(q)) return 30
            // Buchstaben in Reihenfolge (z. B. "wapp" → WhatsApp)
            var i = 0
            for (c in name) if (i < q.length && c == q[i]) i++
            return if (i == q.length && q.length >= 3) 10 else 0
        }
    }
}
