package com.dclauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.dclauncher.data.Actions
import com.dclauncher.data.AppEntry
import com.dclauncher.data.AppRepository
import com.dclauncher.data.Settings
import kotlin.math.roundToInt

fun Rect.toAndroid() = android.graphics.Rect(left.roundToInt(), top.roundToInt(), right.roundToInt(), bottom.roundToInt())

val DialogBg = Color(0xFF1A1D33)
val DialogShape = RoundedCornerShape(28.dp)

fun actionIcon(action: String): ImageVector = when (action) {
    Actions.DRAWER -> LIcons.Grid
    Actions.SEARCH -> LIcons.Search
    Actions.NOTIFICATIONS -> LIcons.ChevronDown
    Actions.QUICK_SETTINGS -> LIcons.Gear
    Actions.LOCK -> LIcons.Lock
    Actions.RECENTS -> LIcons.Dots
    Actions.TORCH -> LIcons.Torch
    Actions.EDIT -> LIcons.Move
    Actions.SETTINGS -> LIcons.Gear
    else -> LIcons.Close
}

@Composable
fun DialogFrame(title: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        CompositionLocalProvider(LocalBackdrop provides null) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 620.dp)
                    .background(DialogBg, DialogShape)
                    .border(1.dp, Color.White.copy(alpha = 0.12f), DialogShape)
                    .padding(vertical = 18.dp),
            ) {
                Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 22.dp))
                Spacer(Modifier.size(10.dp))
                content()
            }
        }
    }
}

@Composable
fun PickerRow(icon: ImageVector?, text: String, selected: Boolean = false, leading: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .background(if (selected) Color.White.copy(alpha = 0.10f) else Color.Transparent)
            .padding(horizontal = 22.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            leading != null -> leading()
            icon != null -> Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(16.dp))
        Text(text, color = Color.White, fontSize = 16.sp, modifier = Modifier.weight(1f))
        if (selected) Icon(LIcons.Check, null, tint = Accent, modifier = Modifier.size(20.dp))
    }
}

@Composable
fun ActionPickerDialog(
    title: String,
    current: String?,
    apps: List<AppEntry>,
    settings: Settings,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    var pickApp by remember { mutableStateOf(false) }
    if (pickApp) {
        AppPickerDialog("App auswählen", apps, settings, onDismiss = { pickApp = false }) { onPick(Actions.app(it.key)) }
        return
    }
    DialogFrame(title, onDismiss) {
        LazyColumn {
            item {
                val appKey = current?.let { Actions.appKey(it) }
                PickerRow(LIcons.Grid, if (appKey != null) "App: " + Actions.label(current) { k -> apps.firstOrNull { it.key == k }?.label } + " ändern …" else "App öffnen …", selected = appKey != null) {
                    pickApp = true
                }
            }
            items(Actions.builtIns) { a ->
                PickerRow(actionIcon(a), Actions.label(a) { null }, selected = a == (current ?: Actions.NONE)) { onPick(a) }
            }
        }
    }
}

@Composable
fun AppPickerDialog(title: String, apps: List<AppEntry>, settings: Settings, onDismiss: () -> Unit, onPick: (AppEntry) -> Unit) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, apps) {
        if (query.isBlank()) apps
        else apps.map { it to AppRepository.matchScore(it, query) }.filter { it.second > 0 }.sortedByDescending { it.second }.map { it.first }
    }
    DialogFrame(title, onDismiss) {
        Row(
            Modifier
                .padding(horizontal = 18.dp)
                .fillMaxWidth()
                .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(LIcons.Search, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Text("Suchen", color = Color.White.copy(alpha = 0.5f), fontSize = 16.sp)
                BasicTextField(
                    query, { query = it }, singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
                    cursorBrush = SolidColor(Color.White), modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        Spacer(Modifier.size(8.dp))
        LazyColumn {
            items(filtered, key = { it.key }) { app ->
                PickerRow(null, app.label, leading = { AppIcon(app, settings, 34.dp) }) { onPick(app); onDismiss() }
            }
        }
    }
}

data class MenuEntry(val icon: ImageVector, val text: String, val onClick: () -> Unit)

@Composable
fun GlassMenu(expanded: Boolean, onDismiss: () -> Unit, entries: List<MenuEntry>) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        containerColor = DialogBg.copy(alpha = 0.96f),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.15f)),
    ) {
        entries.forEach { e ->
            DropdownMenuItem(
                text = { Text(e.text, color = Color.White) },
                leadingIcon = { Icon(e.icon, null, tint = Color.White, modifier = Modifier.size(20.dp)) },
                onClick = { onDismiss(); e.onClick() },
            )
        }
    }
}

@Composable
fun GlassIconButton(icon: ImageVector, modifier: Modifier = Modifier, size: Int = 44, selected: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier
            .size(size.dp)
            .glass(RoundedCornerShape(50), selected = selected)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = if (selected) Color(0xFF111322) else Color.White, modifier = Modifier.size((size * 0.48f).dp))
    }
}

@Composable
fun GlassButton(text: String, icon: ImageVector? = null, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .glass(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}
