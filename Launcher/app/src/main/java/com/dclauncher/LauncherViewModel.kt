package com.dclauncher

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dclauncher.data.CalendarEvent
import com.dclauncher.data.CalendarSource
import com.dclauncher.data.Category
import com.dclauncher.data.HomeItem
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

enum class Overlay { NONE, DRAWER, SEARCH }

class LauncherViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application.launcherApp
    val store = app.settings
    val settings = app.settings.state
    val apps = app.apps.apps
    val weather = app.weather.state

    val overlay = MutableStateFlow(Overlay.NONE)
    val searchStartsInk = MutableStateFlow(false)
    val editMode = MutableStateFlow(false)
    val selectedEdit = MutableStateFlow<String?>(null)
    val events = MutableStateFlow<List<CalendarEvent>>(emptyList())
    val hiddenUnlocked = MutableStateFlow(false)
    /** Zeitpunkt (uptime) des letzten Stift-Hover-Ereignisses. */
    val stylusHover = MutableStateFlow(0L)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    fun message(text: String) { _messages.tryEmit(text) }

    fun openDrawer() {
        editMode.value = false
        overlay.value = Overlay.DRAWER
    }

    fun openSearch(ink: Boolean) {
        editMode.value = false
        searchStartsInk.value = ink
        overlay.value = Overlay.SEARCH
    }

    fun closeOverlays() {
        overlay.value = Overlay.NONE
        hiddenUnlocked.value = false
    }

    fun enterEdit(select: String? = null) {
        overlay.value = Overlay.NONE
        selectedEdit.value = select
        editMode.value = true
    }

    fun exitEdit() {
        editMode.value = false
        selectedEdit.value = null
    }

    /** Home-Taste: schließt alles Offene. */
    fun onHomePressed() {
        closeOverlays()
        exitEdit()
    }

    fun refreshInfo() {
        viewModelScope.launch {
            val s = settings.value
            events.value = if (s.showCalendar) CalendarSource.upcoming(getApplication()) else emptyList()
            app.weather.refresh(s)
        }
    }

    // ----------------------------------------------------------------- Startbildschirm & Dock

    private fun updateLayout(layout: String, f: (List<HomeItem>) -> List<HomeItem>) = store.update { s ->
        s.copy(layouts = s.layouts + (layout to f(s.layout(layout))))
    }

    fun initLayout(layout: String, items: List<HomeItem>) = store.update { s ->
        if (layout in s.layoutsInitialized) s
        else s.copy(layouts = s.layouts + (layout to items), layoutsInitialized = s.layoutsInitialized + layout)
    }

    fun initDock(keys: List<String>) = store.update { s ->
        if (s.dockInitialized) s else s.copy(dock = keys, dockInitialized = true)
    }

    fun moveItem(layout: String, key: String, fx: Float, fy: Float) = updateLayout(layout) { items ->
        items.map { if (it.key == key) it.copy(fx = fx, fy = fy) else it }
    }

    fun addToHome(layout: String, key: String, fx: Float, fy: Float) {
        updateLayout(layout) { items -> items.filterNot { it.key == key } + HomeItem(key, fx, fy) }
        message("Zum Startbildschirm hinzugefügt")
    }

    fun removeFromHome(layout: String, key: String) {
        updateLayout(layout) { items -> items.filterNot { it.key == key } }
        if (selectedEdit.value == key) selectedEdit.value = null
    }

    fun setSwipeAction(layout: String, key: String, action: String?) = updateLayout(layout) { items ->
        items.map { if (it.key == key) it.copy(swipeAction = action) else it }
    }

    fun addToDock(key: String, max: Int) {
        val s = settings.value
        when {
            key in s.dock -> message("Ist schon im Dock")
            s.dock.size >= max -> message("Das Dock ist voll (max. $max)")
            else -> { store.update { it.copy(dock = it.dock + key, dockInitialized = true) }; message("Zum Dock hinzugefügt") }
        }
    }

    fun removeFromDock(key: String) = store.update { it.copy(dock = it.dock - key, dockInitialized = true) }

    fun setHidden(key: String, hidden: Boolean) = store.update {
        it.copy(hidden = if (hidden) it.hidden + key else it.hidden - key)
    }

    fun setCategory(key: String, category: Category?) = store.update {
        it.copy(categoryOverrides = if (category == null) it.categoryOverrides - key else it.categoryOverrides + (key to category))
    }
}
