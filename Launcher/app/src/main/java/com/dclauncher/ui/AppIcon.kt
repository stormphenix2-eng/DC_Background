package com.dclauncher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dclauncher.data.AppEntry
import com.dclauncher.data.Settings
import com.dclauncher.icons.LoadedIcon
import com.dclauncher.launcherApp

@Composable
fun AppIcon(app: AppEntry, settings: Settings, size: Dp, modifier: Modifier = Modifier) {
    val loader = LocalContext.current.launcherApp.icons
    val px = with(LocalDensity.current) { size.roundToPx() }
    val icon by produceState<LoadedIcon?>(
        initialValue = loader.peek(app, settings.iconStyle, settings.iconPack, px),
        app.key, app.label, settings.iconStyle, settings.iconPack, px,
    ) {
        value = loader.load(app, settings.iconStyle, settings.iconPack, px)
    }
    val shape = RoundedCornerShape(size * 0.3f)
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        val i = icon
        when {
            i == null -> Box(Modifier.fillMaxSize().glass(shape))
            i.framed -> Box(Modifier.fillMaxSize().glass(shape)) {
                Image(i.bitmap, contentDescription = app.label, modifier = Modifier.fillMaxSize())
            }
            else -> Image(i.bitmap, contentDescription = app.label, modifier = Modifier.fillMaxSize())
        }
    }
}

/** Icon mit Beschriftung darunter. */
@Composable
fun LabeledAppIcon(app: AppEntry, settings: Settings, iconSize: Dp, modifier: Modifier = Modifier, showLabel: Boolean = settings.showLabels) {
    Column(modifier.width(iconSize + 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        AppIcon(app, settings, iconSize)
        if (showLabel) {
            Spacer(Modifier.height(6.dp))
            Text(app.label, style = LText.label, maxLines = 1, overflow = LText.overflow)
        }
    }
}
