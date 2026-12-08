package com.dclauncher

import android.app.Application
import android.content.Context
import com.dclauncher.data.AppRepository
import com.dclauncher.data.SettingsStore
import com.dclauncher.data.WeatherRepository
import com.dclauncher.gestures.DrawnGestureStore
import com.dclauncher.icons.IconLoader
import com.dclauncher.ink.InkRecognizer
import com.dclauncher.wallpaper.WallpaperStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class LauncherApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    lateinit var settings: SettingsStore private set
    lateinit var apps: AppRepository private set
    lateinit var icons: IconLoader private set
    lateinit var wallpapers: WallpaperStore private set
    lateinit var gestures: DrawnGestureStore private set
    val ink = InkRecognizer()
    val weather = WeatherRepository()

    override fun onCreate() {
        super.onCreate()
        settings = SettingsStore(this)
        icons = IconLoader(this)
        wallpapers = WallpaperStore(this)
        gestures = DrawnGestureStore(this)
        apps = AppRepository(this, scope)
        apps.onPackageChanged = { icons.invalidate(it) }
    }
}

val Context.launcherApp: LauncherApp get() = applicationContext as LauncherApp
