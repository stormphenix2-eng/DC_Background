package com.dclauncher.ui.search

import android.content.Intent
import android.os.SystemClock
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dclauncher.LauncherHost
import com.dclauncher.LauncherViewModel
import com.dclauncher.data.AppEntry
import com.dclauncher.data.AppRepository
import com.dclauncher.data.ContactHit
import com.dclauncher.data.ContactsSource
import com.dclauncher.data.Settings
import com.dclauncher.ui.AppIcon
import com.dclauncher.ui.LIcons
import com.dclauncher.ui.LText
import com.dclauncher.ui.glass

fun searchApps(apps: List<AppEntry>, settings: Settings, query: String, max: Int = Int.MAX_VALUE): List<AppEntry> =
    apps.asSequence()
        .filter { it.key !in settings.hidden }
        .map { it to AppRepository.matchScore(it, query) }
        .filter { it.second > 0 }
        .sortedByDescending { it.second }
        .map { it.first }
        .take(max)
        .toList()

@Composable
fun SearchOverlay(vm: LauncherViewModel, host: LauncherHost, settings: Settings, apps: List<AppEntry>) {
    val ctx = LocalContext.current
    val startInk by vm.searchStartsInk.collectAsStateWithLifecycle()
    val hover by vm.stylusHover.collectAsStateWithLifecycle()
    val openedAt = remember { SystemClock.uptimeMillis() }
    var query by remember { mutableStateOf(TextFieldValue("")) }
    var inkMode by remember { mutableStateOf(startInk) }
    var contacts by remember { mutableStateOf(emptyList<ContactHit>()) }
    var contentBounds by remember { mutableStateOf(Rect.Zero) }
    val results = remember(query.text, apps, settings.hidden) { searchApps(apps, settings, query.text, 6) }

    // Stift in der Nähe (Hover) → Schreibmodus
    LaunchedEffect(hover) { if (hover > openedAt) inkMode = true }
    LaunchedEffect(query.text, settings.searchContacts) {
        contacts = if (settings.searchContacts) ContactsSource.search(ctx, query.text) else emptyList()
    }

    fun submit() {
        val q = query.text.trim()
        if (q.isEmpty()) return
        results.firstOrNull()?.let { host.launch(it, null) } ?: host.webSearch(q)
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent(PointerEventPass.Initial)
                        if (e.changes.any { it.type == PointerType.Stylus || it.type == PointerType.Eraser }) inkMode = true
                    }
                }
            }
            .pointerInput(Unit) {
                // Finger-Tipp neben das Feld schließt die Suche (Stift-Tipps nicht, damit man nicht versehentlich schließt)
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val up = waitForUpOrCancellation()
                    if (up != null && down.type == PointerType.Touch && !contentBounds.contains(up.position)) vm.closeOverlays()
                }
            }
            .statusBarsPadding()
            .imePadding(),
    ) {
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .padding(top = maxHeight * 0.16f)
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .onGloballyPositioned { contentBounds = it.boundsInRoot() },
        ) {
            InkSearchField(
                query = query,
                onQueryChange = { query = it },
                inkMode = inkMode,
                onInkModeChange = { inkMode = it },
                onSubmit = { submit() },
                inkHeight = 220.dp,
                requestKeyboard = !startInk,
            )
            Spacer(Modifier.height(14.dp))
            val q = query.text.trim()
            if (q.isNotEmpty()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .glass(RoundedCornerShape(26.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 8.dp),
                ) {
                    results.forEach { app ->
                        ResultRow(text = app.label, leading = { AppIcon(app, settings, 36.dp) }) { host.launch(app, null) }
                    }
                    contacts.forEach { c ->
                        ResultRow(text = c.name, icon = LIcons.Users) { host.start(Intent(Intent.ACTION_VIEW, c.uri)) }
                    }
                    ResultRow(text = "Im Web suchen: „$q“", icon = LIcons.Globe) { host.webSearch(q) }
                    ResultRow(text = "Im Play Store suchen", icon = LIcons.Store) { host.storeSearch(q) }
                }
            } else {
                Text(
                    if (inkMode) "Schreibe mit dem S Pen in das Feld – der Text erscheint oben."
                    else "Tippe außerhalb, um die Suche zu schließen.",
                    style = LText.small, modifier = Modifier.padding(horizontal = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun ResultRow(text: String, icon: ImageVector? = null, leading: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
            when {
                leading != null -> leading()
                icon != null -> Box(Modifier.size(36.dp).glass(RoundedCornerShape(11.dp)), contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
        }
        Spacer(Modifier.width(14.dp))
        Text(text, style = LText.body, maxLines = 1, overflow = LText.overflow)
    }
}
