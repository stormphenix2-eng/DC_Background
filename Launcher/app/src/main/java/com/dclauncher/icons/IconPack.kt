package com.dclauncher.icons

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.drawable.Drawable
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

/**
 * Liest ADW/Nova-kompatible Icon-Packs (appfilter.xml). So funktionieren auch Packs,
 * die mit Icon Pack Studio exportiert wurden.
 */
class IconPack(context: Context, val packageName: String) {
    private val res: Resources = context.packageManager.getResourcesForApplication(packageName)
    private val byComponent = HashMap<String, String>()
    private val byPackage = HashMap<String, String>()

    init {
        runCatching { parse(context) }
    }

    val size: Int get() = byComponent.size

    @SuppressLint("DiscouragedApi")
    private fun parse(context: Context) {
        val xmlId = res.getIdentifier("appfilter", "xml", packageName)
        val parser: XmlPullParser = if (xmlId != 0) {
            res.getXml(xmlId)
        } else {
            val stream = context.createPackageContext(packageName, 0).assets.open("appfilter.xml")
            XmlPullParserFactory.newInstance().newPullParser().apply { setInput(stream, "UTF-8") }
        }
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "item") {
                val comp = parser.getAttributeValue(null, "component")
                val drawable = parser.getAttributeValue(null, "drawable")
                if (comp != null && !drawable.isNullOrEmpty()) {
                    normalize(comp)?.let { (pkg, full) ->
                        byComponent.putIfAbsent(full, drawable)
                        byPackage.putIfAbsent(pkg, drawable)
                    }
                }
            }
            event = parser.next()
        }
    }

    private fun normalize(raw: String): Pair<String, String>? {
        val inner = raw.removePrefix("ComponentInfo{").removeSuffix("}")
        val slash = inner.indexOf('/')
        if (slash <= 0) return null
        val pkg = inner.substring(0, slash)
        var cls = inner.substring(slash + 1)
        if (cls.startsWith(".")) cls = pkg + cls
        return pkg to "$pkg/$cls"
    }

    @SuppressLint("DiscouragedApi")
    fun drawableFor(component: ComponentName, density: Int): Drawable? {
        val name = byComponent["${component.packageName}/${component.className}"]
            ?: byPackage[component.packageName] ?: return null
        val id = res.getIdentifier(name, "drawable", packageName)
        if (id == 0) return null
        return runCatching { res.getDrawableForDensity(id, density, null) }.getOrNull()
    }

    companion object {
        private val ACTIONS = listOf(
            "org.adw.launcher.THEMES", "com.novalauncher.THEME", "com.gau.go.launcherex.theme",
            "com.dlto.atom.launcher.THEME",
        )

        /** Installierte Icon-Packs: Paketname → Anzeigename. */
        fun installed(context: Context): List<Pair<String, String>> {
            val pm = context.packageManager
            val found = LinkedHashMap<String, String>()
            val intents = ACTIONS.map { Intent(it) } +
                Intent(Intent.ACTION_MAIN).addCategory("com.anddoes.launcher.THEME")
            for (intent in intents) {
                for (ri in pm.queryIntentActivities(intent, PackageManager.GET_META_DATA)) {
                    val pkg = ri.activityInfo.packageName
                    if (pkg !in found) found[pkg] = ri.loadLabel(pm).toString()
                }
            }
            return found.entries.map { it.key to it.value }.sortedBy { it.second.lowercase() }
        }
    }
}
