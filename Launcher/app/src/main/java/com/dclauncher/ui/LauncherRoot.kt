package com.dclauncher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dclauncher.LauncherHost
import com.dclauncher.LauncherViewModel
import com.dclauncher.Overlay
import com.dclauncher.data.WallpaperMode
import com.dclauncher.launcherApp
import com.dclauncher.ui.drawer.AppDrawer
import com.dclauncher.ui.home.HomeScreen
import com.dclauncher.ui.search.SearchOverlay
import com.dclauncher.wallpaper.WallpaperSet

val Accent = Color(0xFF9FB0FF)

@Composable
fun LauncherTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Accent,
            onPrimary = Color(0xFF0E1020),
            secondary = Color(0xFFB9C3FF),
            surface = Color(0xFF1A1D33),
            surfaceContainer = Color(0xFF1E2138),
            surfaceContainerHigh = Color(0xFF242842),
            background = Color(0xFF0E1020),
        ),
        content = content,
    )
}

@Composable
fun LauncherRoot(vm: LauncherViewModel, host: LauncherHost) {
    val app = LocalContext.current.launcherApp
    val settings by vm.settings.collectAsStateWithLifecycle()
    val apps by vm.apps.collectAsStateWithLifecycle()
    val overlay by vm.overlay.collectAsStateWithLifecycle()
    val edit by vm.editMode.collectAsStateWithLifecycle()
    val isTablet = LocalConfiguration.current.smallestScreenWidthDp >= 600

    BackHandler(enabled = true) { vm.onHomePressed() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val source = settings.wallpaper.ifEmpty { app.wallpapers.defaultSource(isTablet) }
        val launcherMode = settings.wallpaperMode == WallpaperMode.LAUNCHER
        val wall by produceState<WallpaperSet?>(null, launcherMode, source, w, h) {
            value = if (launcherMode) app.wallpapers.load(source, w, h) else null
        }
        val open = overlay != Overlay.NONE
        val t by animateFloatAsState(if (open) 1f else 0f, tween(260), label = "overlay")

        // Hintergrund: scharf auf dem Startbildschirm, leicht weichgezeichnet im App-Raster und in der Suche
        wall?.let { ws ->
            Image(ws.sharp, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
            val blurBg = overlay == Overlay.SEARCH || settings.drawerBlur
            if (t > 0f && blurBg) {
                Image(ws.soft, null, Modifier.fillMaxSize().graphicsLayer { alpha = t }, contentScale = ContentScale.FillBounds)
            }
        }
        Box(
            Modifier.fillMaxSize().background(
                Color.Black.copy(alpha = (if (wall != null) 0.12f else 0.40f) * t + if (edit) 0.18f else 0f),
            ),
        )

        val backdrop = remember(wall, w, h) { wall?.let { Backdrop(it.glass, IntSize(w, h)) } }
        CompositionLocalProvider(LocalBackdrop provides backdrop) {
            HomeScreen(
                vm = vm, host = host, settings = settings, apps = apps, isTablet = isTablet,
                enabled = !open,
                modifier = Modifier.graphicsLayer { alpha = 1f - t },
            )
            AnimatedVisibility(
                visible = overlay == Overlay.DRAWER,
                enter = fadeIn(tween(200)) + slideInVertically(tween(280)) { it / 7 },
                exit = fadeOut(tween(160)) + slideOutVertically(tween(220)) { it / 7 },
            ) {
                AppDrawer(vm, host, settings, apps, isTablet)
            }
            AnimatedVisibility(
                visible = overlay == Overlay.SEARCH,
                enter = fadeIn(tween(180)) + scaleIn(tween(220), initialScale = 0.96f),
                exit = fadeOut(tween(150)) + scaleOut(tween(150), targetScale = 0.96f),
            ) {
                SearchOverlay(vm, host, settings, apps)
            }
        }
    }
}
