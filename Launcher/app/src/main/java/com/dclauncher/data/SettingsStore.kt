package com.dclauncher.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

/** Speichert alle Launcher-Einstellungen als JSON in den SharedPreferences. */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("launcher", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(load())
    val state: StateFlow<Settings> = _state.asStateFlow()
    val value: Settings get() = _state.value

    private fun load(): Settings = prefs.getString(KEY, null)
        ?.let { runCatching { Settings.fromJson(JSONObject(it)) }.getOrNull() }
        ?: Settings()

    @Synchronized
    fun update(transform: (Settings) -> Settings) {
        val next = transform(_state.value)
        if (next == _state.value) return
        _state.value = next
        prefs.edit().putString(KEY, next.toJson().toString()).apply()
    }

    fun exportJson(): JSONObject = _state.value.toJson()

    fun importJson(json: JSONObject) {
        val s = Settings.fromJson(json)
        _state.value = s
        prefs.edit().putString(KEY, s.toJson().toString()).apply()
    }

    private companion object {
        const val KEY = "settings"
    }
}
