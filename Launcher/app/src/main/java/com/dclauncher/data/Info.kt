package com.dclauncher.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CalendarContract
import android.provider.ContactsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

// ---------------------------------------------------------------- Wetter (Open-Meteo, ohne API-Schlüssel)

enum class WeatherKind { CLEAR, PARTLY, CLOUDY, FOG, RAIN, SNOW, STORM }

data class Weather(val tempC: Int, val kind: WeatherKind, val description: String, val city: String, val fetchedAt: Long)

class WeatherRepository {
    private val _state = MutableStateFlow<Weather?>(null)
    val state: StateFlow<Weather?> = _state.asStateFlow()

    suspend fun geocode(name: String): Triple<String, Double, Double>? = withContext(Dispatchers.IO) {
        runCatching {
            val q = URLEncoder.encode(name.trim(), "UTF-8")
            val json = JSONObject(get("https://geocoding-api.open-meteo.com/v1/search?name=$q&count=1&language=de&format=json"))
            val r = json.optJSONArray("results")?.optJSONObject(0) ?: return@runCatching null
            Triple(r.getString("name"), r.getDouble("latitude"), r.getDouble("longitude"))
        }.getOrNull()
    }

    suspend fun refresh(settings: Settings, force: Boolean = false) {
        if (!settings.showWeather || settings.weatherLat.isNaN()) {
            _state.value = null; return
        }
        val current = _state.value
        if (!force && current != null && current.city == settings.weatherCity &&
            System.currentTimeMillis() - current.fetchedAt < 30 * 60_000
        ) return
        val w = withContext(Dispatchers.IO) {
            runCatching {
                val url = "https://api.open-meteo.com/v1/forecast?latitude=${settings.weatherLat}" +
                    "&longitude=${settings.weatherLon}&current=temperature_2m,weather_code&timezone=auto"
                val c = JSONObject(get(url)).getJSONObject("current")
                val code = c.getInt("weather_code")
                val (kind, text) = describe(code)
                Weather(Math.round(c.getDouble("temperature_2m")).toInt(), kind, text, settings.weatherCity, System.currentTimeMillis())
            }.getOrNull()
        }
        if (w != null) _state.value = w
    }

    private fun get(url: String): String {
        val con = URL(url).openConnection() as HttpURLConnection
        con.connectTimeout = 8000; con.readTimeout = 8000
        con.setRequestProperty("User-Agent", "DCLauncher/1.0")
        return con.inputStream.bufferedReader().use { it.readText() }.also { con.disconnect() }
    }

    private fun describe(code: Int): Pair<WeatherKind, String> = when (code) {
        0 -> WeatherKind.CLEAR to "klar"
        1, 2 -> WeatherKind.PARTLY to "heiter"
        3 -> WeatherKind.CLOUDY to "bewölkt"
        45, 48 -> WeatherKind.FOG to "Nebel"
        in 51..67, in 80..82 -> WeatherKind.RAIN to "Regen"
        in 71..77, 85, 86 -> WeatherKind.SNOW to "Schnee"
        in 95..99 -> WeatherKind.STORM to "Gewitter"
        else -> WeatherKind.CLOUDY to "bewölkt"
    }
}

// ---------------------------------------------------------------- Kalender

data class CalendarEvent(val id: Long, val title: String, val begin: Long, val end: Long, val allDay: Boolean)

object CalendarSource {
    fun hasPermission(ctx: Context) =
        ctx.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    suspend fun upcoming(ctx: Context, max: Int = 3): List<CalendarEvent> = withContext(Dispatchers.IO) {
        if (!hasPermission(ctx)) return@withContext emptyList()
        runCatching {
            val now = System.currentTimeMillis()
            val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
            ContentUris.appendId(builder, now - 12 * 3600_000L)
            ContentUris.appendId(builder, now + 3 * 24 * 3600_000L)
            val projection = arrayOf(
                CalendarContract.Instances.EVENT_ID, CalendarContract.Instances.TITLE,
                CalendarContract.Instances.BEGIN, CalendarContract.Instances.END, CalendarContract.Instances.ALL_DAY,
            )
            val list = mutableListOf<CalendarEvent>()
            ctx.contentResolver.query(
                builder.build(), projection, "${CalendarContract.Instances.VISIBLE} = 1", null,
                "${CalendarContract.Instances.BEGIN} ASC",
            )?.use { c ->
                while (c.moveToNext() && list.size < max) {
                    val end = c.getLong(3)
                    if (end <= now) continue
                    list += CalendarEvent(c.getLong(0), c.getString(1) ?: "(ohne Titel)", c.getLong(2), end, c.getInt(4) == 1)
                }
            }
            list
        }.getOrDefault(emptyList())
    }

    fun openIntent(e: CalendarEvent?): Intent =
        if (e != null) Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, e.id))
        else Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR)
}

// ---------------------------------------------------------------- Kontakte (für die Suche)

data class ContactHit(val name: String, val uri: Uri)

object ContactsSource {
    fun hasPermission(ctx: Context) =
        ctx.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    suspend fun search(ctx: Context, query: String, max: Int = 3): List<ContactHit> = withContext(Dispatchers.IO) {
        if (query.isBlank() || !hasPermission(ctx)) return@withContext emptyList()
        runCatching {
            val uri = Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_FILTER_URI, Uri.encode(query.trim()))
            val list = mutableListOf<ContactHit>()
            ctx.contentResolver.query(
                uri,
                arrayOf(ContactsContract.Contacts._ID, ContactsContract.Contacts.LOOKUP_KEY, ContactsContract.Contacts.DISPLAY_NAME_PRIMARY),
                null, null, null,
            )?.use { c ->
                while (c.moveToNext() && list.size < max) {
                    list += ContactHit(c.getString(2) ?: continue, ContactsContract.Contacts.getLookupUri(c.getLong(0), c.getString(1)))
                }
            }
            list
        }.getOrDefault(emptyList())
    }
}
