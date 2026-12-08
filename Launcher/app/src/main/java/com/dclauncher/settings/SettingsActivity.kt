package com.dclauncher.settings

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AColor
import android.os.Build
import android.os.Bundle
import android.provider.Settings as AndroidSettings
import android.util.Base64
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.dclauncher.LauncherApp
import com.dclauncher.data.Actions
import com.dclauncher.data.AppEntry
import com.dclauncher.data.CalendarSource
import com.dclauncher.data.ContactsSource
import com.dclauncher.data.DrawnGesture
import com.dclauncher.data.GestureType
import com.dclauncher.data.IconStyle
import com.dclauncher.data.Settings
import com.dclauncher.data.WallpaperMode
import com.dclauncher.gestures.TimedPoint
import com.dclauncher.icons.IconPack
import com.dclauncher.ink.InkModelState
import com.dclauncher.launcherApp
import com.dclauncher.system.SystemActions
import com.dclauncher.ui.Accent
import com.dclauncher.ui.ActionPickerDialog
import com.dclauncher.ui.AppIcon
import com.dclauncher.ui.LIcons
import com.dclauncher.ui.LauncherTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

class SettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AColor.TRANSPARENT),
        )
        val start = intent.getStringExtra(EXTRA_PAGE)
        setContent { LauncherTheme { SettingsApp(start) { finish() } } }
    }

    companion object {
        const val EXTRA_PAGE = "page"
    }
}

private fun toast(ctx: Context, text: String) = Toast.makeText(ctx, text, Toast.LENGTH_SHORT).show()

private fun isDefaultLauncher(ctx: Context): Boolean {
    if (Build.VERSION.SDK_INT >= 29) {
        val rm = ctx.getSystemService(RoleManager::class.java)
        if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME)) return rm.isRoleHeld(RoleManager.ROLE_HOME)
    }
    val ri = ctx.packageManager.resolveActivity(
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY,
    )
    return ri?.activityInfo?.packageName == ctx.packageName
}

@Composable
private fun SettingsApp(startPage: String?, onClose: () -> Unit) {
    var page by rememberSaveable { mutableStateOf(startPage ?: "main") }
    val back: () -> Unit = { if (page == "main" || page == startPage) onClose() else page = "main" }
    BackHandler(onBack = back)
    when (page) {
        "wallpaper" -> WallpaperPage(back)
        "design" -> DesignPage(back)
        "gestures" -> GesturesPage(back)
        "drawn" -> DrawnPage(back)
        "widget" -> WidgetPage(back)
        "search" -> SearchPage(back)
        "hidden" -> HiddenPage(back)
        "backup" -> BackupPage(back)
        "info" -> InfoPage(back)
        else -> MainPage(onClose) { page = it }
    }
}

@Composable
private fun rememberSettings(): Pair<Settings, LauncherApp> {
    val app = LocalContext.current.launcherApp
    val s by app.settings.state.collectAsStateWithLifecycle()
    return s to app
}

/** Liefert true, solange die Activity sichtbar ist – zum Neuprüfen von Status nach Rückkehr. */
@Composable
private fun rememberResumeTick(): Int {
    var tick by remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) { owner.repeatOnLifecycle(Lifecycle.State.RESUMED) { tick++ } }
    return tick
}

// ======================================================================================== Hauptseite

@Composable
private fun MainPage(onClose: () -> Unit, open: (String) -> Unit) {
    val ctx = LocalContext.current
    val tick = rememberResumeTick()
    val isDefault = remember(tick) { isDefaultLauncher(ctx) }
    val a11y = remember(tick) { SystemActions.accessibilityEnabled }
    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {}

    SettingsPage("DC Launcher", onBack = onClose) {
        if (!isDefault) {
            Column(
                Modifier.fillMaxWidth().background(Accent.copy(alpha = 0.16f), RoundedCornerShape(22.dp)).padding(18.dp),
            ) {
                Text("Noch nicht als Startbildschirm aktiv", color = Color.White, fontSize = 17.sp)
                Spacer(Modifier.height(4.dp))
                Text("Lege DC Launcher als Standard-Startbildschirm fest, damit die Home-Taste ihn öffnet.", color = SubText, fontSize = 13.sp)
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        val rm = if (Build.VERSION.SDK_INT >= 29) ctx.getSystemService(RoleManager::class.java) else null
                        if (rm != null && Build.VERSION.SDK_INT >= 29 && rm.isRoleAvailable(RoleManager.ROLE_HOME)) {
                            roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_HOME))
                        } else {
                            ctx.startActivity(Intent(AndroidSettings.ACTION_HOME_SETTINGS))
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF0E1020)),
                ) { Text("Als Startbildschirm festlegen") }
            }
        }
        Section("Aussehen") {
            SettingRow("Hintergrund", "Bilder aus deiner Sammlung oder eigenes Foto", LIcons.Image) { open("wallpaper") }
            SettingRow("Icons & Design", "Glas-Stil, Icon-Pack, Größe, Raster", LIcons.Grid) { open("design") }
            SettingRow("Uhr, Wetter & Kalender", null, LIcons.Clock) { open("widget") }
        }
        Section("Bedienung") {
            SettingRow("Gesten", "Wischen, Doppeltippen, zwei Finger …", LIcons.Hand) { open("gestures") }
            SettingRow("Eigene Gesten zeichnen", "Z. B. ein „W“ zeichnen öffnet eine App", LIcons.Pen) { open("drawn") }
            SettingRow("Suche & Handschrift", "S-Pen-Sprache, Kontakte", LIcons.Search) { open("search") }
            SettingRow("Versteckte Apps", null, LIcons.EyeOff) { open("hidden") }
            SettingRow(
                "Bedienungshilfe für Gesten",
                if (a11y) "Aktiv – Sperren & letzte Apps funktionieren" else "Aus – nötig für „Bildschirm sperren“ und „Letzte Apps“",
                LIcons.Lock,
            ) { SystemActions.openAccessibilitySettings(ctx) }
        }
        Section("Sonstiges") {
            SettingRow("Sicherung & Übertragung", "Einstellungen vom Handy aufs Tablet übertragen", LIcons.Check) { open("backup") }
            SettingRow("Info", null, LIcons.Info) { open("info") }
        }
    }
}

// ======================================================================================== Hintergrund

@Composable
private fun WallpaperPage(back: () -> Unit) {
    val (s, app) = rememberSettings()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val isTablet = LocalConfiguration.current.smallestScreenWidthDp >= 600
    var alsoHome by remember { mutableStateOf(true) }
    var alsoLock by remember { mutableStateOf(false) }
    val current = s.wallpaper.ifEmpty { app.wallpapers.defaultSource(isTablet) }

    fun choose(source: String) {
        app.settings.update { it.copy(wallpaper = source) }
        scope.launch {
            if (alsoHome || alsoLock) {
                val ok = app.wallpapers.applyToSystem(source, alsoHome, alsoLock)
                if (!ok) toast(ctx, "System-Hintergrund konnte nicht gesetzt werden")
            }
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val src = app.wallpapers.importCustom(uri)
            if (src != null) choose(src) else toast(ctx, "Foto konnte nicht geladen werden")
        }
    }

    SettingsPage("Hintergrund", back) {
        Section("Darstellung") {
            WallpaperMode.entries.forEach { m ->
                RadioRow(
                    m.label,
                    if (m == WallpaperMode.LAUNCHER) "Der Launcher zeichnet das Bild selbst – nur so ist echter Milchglas-Effekt möglich."
                    else "Nutzt den Hintergrund aus den Android-Einstellungen (Glas ohne Unschärfe).",
                    selected = s.wallpaperMode == m,
                ) { app.settings.update { it.copy(wallpaperMode = m) } }
            }
        }
        if (s.wallpaperMode == WallpaperMode.LAUNCHER) {
            Section("Beim Auswählen auch setzen als …") {
                SwitchRow("System-Hintergrund (Startbildschirm)", "Sorgt für passende Übergänge beim Öffnen von Apps", checked = alsoHome) { alsoHome = it }
                SwitchRow("Sperrbildschirm", checked = alsoLock) { alsoLock = it }
            }
            OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.fillMaxWidth()) {
                Icon(LIcons.Image, null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Eigenes Foto wählen", color = Color.White)
            }
            Hint("Deine Sammlung (DC_Background):")
            app.wallpapers.assets.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { asset ->
                        val thumb by produceState<ImageBitmap?>(null, asset.source) { value = app.wallpapers.thumbnail(asset.source, 420) }
                        Column(Modifier.weight(1f)) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(0.62f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color.White.copy(alpha = 0.06f))
                                    .then(if (asset.source == current) Modifier.border(3.dp, Accent, RoundedCornerShape(18.dp)) else Modifier)
                                    .clickable { choose(asset.source) },
                            ) {
                                thumb?.let { Image(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().aspectRatio(0.62f)) }
                            }
                            Text(asset.credit.removePrefix("Foto: ").removeSuffix(" / Unsplash"), color = SubText, fontSize = 11.sp, maxLines = 1)
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Hint("Fotos: Unsplash-Lizenz (frei nutzbar).")
        }
    }
}

// ======================================================================================== Design

@Composable
private fun DesignPage(back: () -> Unit) {
    val (s, app) = rememberSettings()
    val ctx = LocalContext.current
    val packs = remember { IconPack.installed(ctx) }
    SettingsPage("Icons & Design", back) {
        Section("Icon-Stil") {
            IconStyle.entries.forEach { st ->
                RadioRow(
                    st.label,
                    when (st) {
                        IconStyle.GLASS_MONO -> "Minimalistisch, einfarbig weiß auf Glas (wie im Entwurf)"
                        IconStyle.GLASS_COLOR -> "Farbiges Logo auf Glas-Kachel"
                        IconStyle.ORIGINAL -> "Icons so, wie die Apps sie liefern"
                    },
                    selected = s.iconStyle == st,
                ) { app.settings.update { it.copy(iconStyle = st) } }
            }
        }
        Section("Icon-Pack") {
            RadioRow("Kein Icon-Pack", selected = s.iconPack.isEmpty()) {
                app.icons.clear(); app.settings.update { it.copy(iconPack = "") }
            }
            packs.forEach { (pkg, label) ->
                RadioRow(label, pkg, selected = s.iconPack == pkg) {
                    app.icons.clear(); app.settings.update { it.copy(iconPack = pkg) }
                }
            }
        }
        Hint(
            "Icon Pack Studio: Erstelle dort dein Pack – Icon Pack Studio bzw. das exportierte Pack erscheint hier automatisch. " +
                "Apps ohne Icon im Pack nutzen den gewählten Icon-Stil.",
        )
        Section("Größen & Raster") {
            SliderRow("Icon-Größe", s.iconSizeDp, 40..84, 2, { "$it dp" }) { v -> app.settings.update { it.copy(iconSizeDp = v) } }
            SwitchRow("App-Namen anzeigen", checked = s.showLabels) { v -> app.settings.update { it.copy(showLabels = v) } }
            SliderRow("Feinraster Startbildschirm", s.gridStepDp, 2..32, 2, { "$it dp" }) { v -> app.settings.update { it.copy(gridStepDp = v) } }
            SwitchRow("Am Raster einrasten", "Aus = pixelgenau frei verschieben", checked = s.snapToGrid) { v -> app.settings.update { it.copy(snapToGrid = v) } }
        }
        Section("App-Raster") {
            SliderRow("Spalten Handy", s.drawerColumnsPhone, 3..6) { v -> app.settings.update { it.copy(drawerColumnsPhone = v) } }
            SliderRow("Spalten Tablet", s.drawerColumnsTablet, 0..10, format = { if (it == 0) "automatisch" else "$it" }) { v ->
                app.settings.update { it.copy(drawerColumnsTablet = v) }
            }
            SwitchRow("Hintergrund leicht weichzeichnen", checked = s.drawerBlur) { v -> app.settings.update { it.copy(drawerBlur = v) } }
        }
    }
}

// ======================================================================================== Gesten

@Composable
private fun GesturesPage(back: () -> Unit) {
    val (s, app) = rememberSettings()
    val apps by app.apps.apps.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<GestureType?>(null) }
    val labelOf: (String) -> String? = { k -> apps.firstOrNull { it.key == k }?.label }
    SettingsPage("Gesten", back) {
        Hint("Alle Gesten funktionieren mit dem Finger und mit dem S Pen.")
        Section {
            GestureType.entries.forEach { g ->
                SettingRow("${g.symbol}  ${g.label}", Actions.label(s.gestures[g], labelOf)) { editing = g }
            }
        }
        Hint("Tipp: Lange auf ein App-Icon drücken → „Wisch-Aktion“: Wischen nach oben auf dem Icon öffnet dann z. B. eine andere App.")
        if (!SystemActions.accessibilityEnabled) {
            Hint("„Bildschirm sperren“ und „Letzte Apps“ brauchen die Bedienungshilfe „DC Launcher – Gesten“.")
        }
    }
    editing?.let { g ->
        ActionPickerDialog(g.label, s.gestures[g], apps, s, onDismiss = { editing = null }) { action ->
            app.settings.update { it.copy(gestures = it.gestures + (g to action)) }
            editing = null
        }
    }
}

@Composable
private fun DrawnPage(back: () -> Unit) {
    val (s, app) = rememberSettings()
    val apps by app.apps.apps.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var version by remember { mutableIntStateOf(0) }
    var recording by remember { mutableStateOf<String?>(null) } // "new" oder id
    var pending by remember { mutableStateOf<List<TimedPoint>?>(null) }
    var pickFor by remember { mutableStateOf<String?>(null) }
    var testResult by remember { mutableStateOf<String?>(null) }
    val labelOf: (String) -> String? = { k -> apps.firstOrNull { it.key == k }?.label }

    SettingsPage("Eigene Gesten", back) {
        Hint("Zeichne auf dem Startbildschirm ein Symbol in einem Zug (Stift oder Finger), um eine Aktion auszulösen. Mehrere Beispiele pro Geste verbessern die Erkennung.")
        if (s.drawn.isNotEmpty()) {
            Section("Deine Gesten") {
                s.drawn.forEach { g ->
                    val thumb = remember(g.id, version) {
                        app.gestures.thumbnail(g.id, 120, AColor.WHITE)?.asImageBitmap()
                    }
                    val samples = remember(g.id, version) { app.gestures.sampleCount(g.id) }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(56.dp).background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                            thumb?.let { Image(it, null, Modifier.size(48.dp)) }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f).clickable { pickFor = g.id }) {
                            Text(Actions.label(g.action, labelOf), color = Color.White, fontSize = 15.sp)
                            Text("$samples Beispiel(e) · antippen zum Ändern", color = SubText, fontSize = 12.sp)
                        }
                        SmallAction(LIcons.Plus) { recording = g.id; pending = null }
                        SmallAction(LIcons.Trash) {
                            app.gestures.remove(g.id)
                            app.settings.update { st -> st.copy(drawn = st.drawn.filterNot { it.id == g.id }) }
                            version++
                        }
                    }
                }
            }
        }
        if (recording == null) {
            Button(
                onClick = { recording = "new"; pending = null },
                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF0E1020)),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("+ Neue Geste zeichnen") }
        } else {
            Section(if (recording == "new") "Neue Geste" else "Weiteres Beispiel") {
                Column(Modifier.padding(14.dp)) {
                    GestureRecorder(260.dp, "Hier in einem Zug zeichnen") { pending = it }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = { recording = null; pending = null }) { Text("Abbrechen", color = Color.White) }
                        Button(
                            enabled = (pending?.size ?: 0) > 4,
                            onClick = {
                                val pts = pending ?: return@Button
                                if (recording == "new") pickFor = "new"
                                else {
                                    app.gestures.addSample(recording!!, pts)
                                    recording = null; pending = null; version++
                                    toast(ctx, "Beispiel gespeichert")
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF0E1020)),
                        ) { Text(if (recording == "new") "Weiter: Aktion wählen" else "Speichern") }
                    }
                }
            }
        }
        if (s.drawn.isNotEmpty()) {
            Section("Testen") {
                Column(Modifier.padding(14.dp)) {
                    GestureRecorder(200.dp, "Zum Testen hier zeichnen") { pts ->
                        val best = app.gestures.bestMatch(pts)
                        val g = best?.let { b -> s.drawn.firstOrNull { it.id == b.first } }
                        testResult = when {
                            g == null || best.second < com.dclauncher.gestures.DrawnGestureStore.MIN_SCORE ->
                                "Nicht erkannt" + (best?.let { " (bester Wert %.1f)".format(it.second) } ?: "")
                            else -> "Erkannt: ${Actions.label(g.action, labelOf)} (Wert %.1f)".format(best.second)
                        }
                    }
                    testResult?.let { Text(it, color = Color.White, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp)) }
                }
            }
        }
    }

    pickFor?.let { target ->
        ActionPickerDialog(
            "Aktion für die Geste",
            if (target == "new") null else s.drawn.firstOrNull { it.id == target }?.action,
            apps, s, onDismiss = { pickFor = null },
        ) { action ->
            if (target == "new") {
                val pts = pending
                if (pts != null) {
                    val id = "g" + System.currentTimeMillis()
                    if (app.gestures.addSample(id, pts)) {
                        app.settings.update { it.copy(drawn = it.drawn + DrawnGesture(id, action)) }
                        toast(ctx, "Geste gespeichert – füge am besten noch 1–2 Beispiele hinzu")
                    }
                }
                recording = null; pending = null; version++
            } else {
                app.settings.update { st -> st.copy(drawn = st.drawn.map { if (it.id == target) it.copy(action = action) else it }) }
            }
            pickFor = null
        }
    }
}

@Composable
private fun SmallAction(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Box(Modifier.size(42.dp).clip(RoundedCornerShape(50)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
    }
}

// ======================================================================================== Widget

@Composable
private fun WidgetPage(back: () -> Unit) {
    val (s, app) = rememberSettings()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val tick = rememberResumeTick()
    var city by remember { mutableStateOf(s.weatherCity) }
    var busy by remember { mutableStateOf(false) }
    val calendarGranted = remember(tick) { CalendarSource.hasPermission(ctx) }
    val calPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        app.settings.update { it.copy(showCalendar = ok) }
        if (!ok) toast(ctx, "Ohne Berechtigung können keine Termine angezeigt werden")
    }

    SettingsPage("Uhr, Wetter & Kalender", back) {
        Section {
            SwitchRow("Uhr-Widget anzeigen", checked = s.showClock) { v -> app.settings.update { it.copy(showClock = v) } }
            SwitchRow(
                "Nächste Termine anzeigen", if (s.showCalendar && !calendarGranted) "Berechtigung fehlt – antippen" else null,
                checked = s.showCalendar && calendarGranted,
            ) { v -> if (v && !calendarGranted) calPerm.launch(Manifest.permission.READ_CALENDAR) else app.settings.update { it.copy(showCalendar = v) } }
            SwitchRow("Wetter anzeigen", "Daten: Open-Meteo (kostenlos, ohne Konto)", checked = s.showWeather) { v ->
                app.settings.update { it.copy(showWeather = v) }
            }
        }
        if (s.showWeather) {
            Section("Ort für das Wetter") {
                Column(Modifier.padding(14.dp)) {
                    OutlinedTextField(
                        value = city, onValueChange = { city = it }, singleLine = true,
                        label = { Text("Stadt, z. B. Berlin") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        enabled = !busy && city.isNotBlank(),
                        onClick = {
                            busy = true
                            scope.launch {
                                val r = app.weather.geocode(city)
                                if (r != null) {
                                    app.settings.update { it.copy(weatherCity = r.first, weatherLat = r.second, weatherLon = r.third) }
                                    city = r.first
                                    app.weather.refresh(app.settings.value, force = true)
                                    toast(ctx, "Wetter für ${r.first} eingerichtet")
                                } else toast(ctx, "Ort nicht gefunden (Internet?)")
                                busy = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF0E1020)),
                    ) { Text(if (busy) "Suche …" else "Übernehmen") }
                    if (s.weatherCity.isNotEmpty()) Text("Aktuell: ${s.weatherCity}", color = SubText, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                }
            }
        }
    }
}

// ======================================================================================== Suche

@Composable
private fun SearchPage(back: () -> Unit) {
    val (s, app) = rememberSettings()
    val ctx = LocalContext.current
    val tick = rememberResumeTick()
    val modelState by app.ink.state.collectAsStateWithLifecycle()
    val contactsGranted = remember(tick) { ContactsSource.hasPermission(ctx) }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        app.settings.update { it.copy(searchContacts = ok) }
    }
    val languages = listOf("de-DE" to "Deutsch", "en-US" to "Englisch", "fr-FR" to "Französisch", "es-ES" to "Spanisch", "it-IT" to "Italienisch", "tr-TR" to "Türkisch")
    SettingsPage("Suche & Handschrift", back) {
        Hint("Auf dem Startbildschirm nach unten wischen öffnet die Suche. Mit dem S Pen wird das Feld zur Schreibfläche, mit dem Finger öffnet sich die Tastatur.")
        Section("Handschrift-Sprache") {
            languages.forEach { (tag, name) ->
                RadioRow(name, selected = s.inkLanguage == tag) { app.settings.update { it.copy(inkLanguage = tag) } }
            }
        }
        Section("Sprachpaket") {
            SettingRow(modelState.label, "Wird einmalig aus dem Internet geladen, danach offline", LIcons.Pen, onClick = if (modelState == InkModelState.FAILED) ({ app.ink.retry() }) else null)
        }
        Section("Suchergebnisse") {
            SwitchRow("Kontakte durchsuchen", checked = s.searchContacts && contactsGranted) { v ->
                if (v && !contactsGranted) perm.launch(Manifest.permission.READ_CONTACTS) else app.settings.update { it.copy(searchContacts = v) }
            }
        }
    }
}

// ======================================================================================== Versteckte Apps

@Composable
private fun HiddenPage(back: () -> Unit) {
    val (s, app) = rememberSettings()
    val apps by app.apps.apps.collectAsStateWithLifecycle()
    SettingsPage("Versteckte Apps", back) {
        Section {
            SwitchRow("Mit Fingerabdruck/PIN schützen", "Die Kategorie mit dem Schloss im App-Raster", LIcons.Lock, checked = s.lockHidden) { v ->
                app.settings.update { it.copy(lockHidden = v) }
            }
        }
        Section("Apps") {
            apps.forEach { a -> HiddenRow(a, s, a.key in s.hidden) { h -> app.settings.update { it.copy(hidden = if (h) it.hidden + a.key else it.hidden - a.key) } } }
        }
    }
}

@Composable
private fun HiddenRow(app: AppEntry, s: Settings, hidden: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!hidden) }.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        AppIcon(app, s, 36.dp)
        Spacer(Modifier.width(14.dp))
        Text(app.label, color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Icon(if (hidden) LIcons.EyeOff else LIcons.Eye, null, tint = if (hidden) Accent else SubText, modifier = Modifier.size(22.dp))
    }
}

// ======================================================================================== Sicherung

@Composable
private fun BackupPage(back: () -> Unit) {
    val (_, app) = rememberSettings()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val json = JSONObject().put("version", 1).put("settings", app.settings.exportJson())
                    app.gestures.exportBytes()?.let { json.put("gestures", Base64.encodeToString(it, Base64.NO_WRAP)) }
                    ctx.contentResolver.openOutputStream(uri)!!.use { it.write(json.toString(2).toByteArray()) }
                }.isSuccess
            }
            toast(ctx, if (ok) "Sicherung gespeichert" else "Speichern fehlgeschlagen")
        }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val json = withContext(Dispatchers.IO) {
                runCatching { JSONObject(ctx.contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() }) }.getOrNull()
            }
            if (json == null || !json.has("settings")) { toast(ctx, "Keine gültige Sicherung"); return@launch }
            json.optString("gestures").takeIf { it.isNotEmpty() }?.let { app.gestures.importBytes(Base64.decode(it, Base64.NO_WRAP)) }
            app.settings.importJson(json.getJSONObject("settings"))
            app.icons.clear()
            toast(ctx, "Sicherung wiederhergestellt")
        }
    }
    SettingsPage("Sicherung", back) {
        Hint("Speichert alle Einstellungen, das Startbildschirm-Layout (Handy und Tablet getrennt), Dock, Gesten und gezeichnete Gesten in einer Datei. Diese kannst du auf dem anderen Gerät wiederherstellen.")
        Section {
            SettingRow("Sicherung erstellen", "Als .json-Datei speichern", LIcons.ChevronDown) { export.launch("dc-launcher-sicherung.json") }
            SettingRow("Sicherung wiederherstellen", "Datei auswählen", LIcons.ChevronUp) { import.launch(arrayOf("application/json", "text/plain", "*/*")) }
        }
    }
}

// ======================================================================================== Info

@Composable
private fun InfoPage(back: () -> Unit) {
    val ctx = LocalContext.current
    val app = ctx.launcherApp
    val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "" }
    SettingsPage("Info", back) {
        Section {
            SettingRow("DC Launcher", "Version $version")
            SettingRow("Handschrift", "Google ML Kit Digital Ink Recognition")
            SettingRow("Wetter", "Open-Meteo.com (CC BY 4.0)")
        }
        Section("Hintergrundbilder (Unsplash)") {
            app.wallpapers.assets.map { it.credit }.distinct().forEach { SettingRow(it) }
        }
    }
}
