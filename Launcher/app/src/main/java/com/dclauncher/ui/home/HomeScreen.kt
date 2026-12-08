package com.dclauncher.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dclauncher.LauncherHost
import com.dclauncher.LauncherViewModel
import com.dclauncher.data.Actions
import com.dclauncher.data.AppEntry
import com.dclauncher.data.CalendarSource
import com.dclauncher.data.GestureType
import com.dclauncher.data.HomeItem
import com.dclauncher.data.LAYOUT_LANDSCAPE
import com.dclauncher.data.LAYOUT_PORTRAIT
import com.dclauncher.data.Settings
import com.dclauncher.gestures.HitRegistry
import com.dclauncher.gestures.HomeGesture
import com.dclauncher.gestures.homeGestures
import com.dclauncher.launcherApp
import com.dclauncher.ui.ActionPickerDialog
import com.dclauncher.ui.AppPickerDialog
import com.dclauncher.ui.GlassButton
import com.dclauncher.ui.GlassIconButton
import com.dclauncher.ui.GlassMenu
import com.dclauncher.ui.LIcons
import com.dclauncher.ui.LText
import com.dclauncher.ui.LabeledAppIcon
import com.dclauncher.ui.AppIcon
import com.dclauncher.ui.MenuEntry
import com.dclauncher.ui.glass
import com.dclauncher.ui.toAndroid
import kotlin.math.roundToInt

private fun Modifier.hit(hits: HitRegistry, id: String) = onGloballyPositioned { hits.rects[id] = it.boundsInRoot() }

/** Start-Anordnung beim ersten Start (wird danach frei verschiebbar). */
private fun defaultPositions(
    keys: List<String>, wDp: Float, hDp: Float, itemWDp: Float, itemHDp: Float, tablet: Boolean, landscape: Boolean,
): List<HomeItem> {
    val cols: Int; val x0: Float; val x1: Float; val y0: Float
    when {
        tablet && landscape -> { cols = 7; x0 = wDp * 0.31f; x1 = wDp * 0.98f; y0 = hDp * 0.13f }
        tablet -> { cols = 6; x0 = wDp * 0.05f; x1 = wDp * 0.95f; y0 = hDp * 0.36f }
        else -> { cols = 4; x0 = wDp * 0.03f; x1 = wDp * 0.97f; y0 = hDp * 0.36f }
    }
    val cellW = (x1 - x0) / cols
    val rowH = itemHDp + 26f
    return keys.mapIndexed { i, key ->
        val col = i % cols; val row = i / cols
        val x = x0 + col * cellW + (cellW - itemWDp) / 2f
        val y = y0 + row * rowH
        HomeItem(key, x / wDp, y / hDp)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    vm: LauncherViewModel,
    host: LauncherHost,
    settings: Settings,
    apps: List<AppEntry>,
    isTablet: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val la = ctx.launcherApp
    val density = LocalDensity.current
    val edit by vm.editMode.collectAsStateWithLifecycle()
    val selected by vm.selectedEdit.collectAsStateWithLifecycle()
    val weather by vm.weather.collectAsStateWithLifecycle()
    val events by vm.events.collectAsStateWithLifecycle()
    val byKey = remember(apps) { apps.associateBy { it.key } }
    val hits = remember { HitRegistry() }
    var trail by remember { mutableStateOf<List<Offset>?>(null) }
    var swipePickerFor by remember { mutableStateOf<String?>(null) }
    var addPicker by remember { mutableStateOf(false) }
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BoxWithConstraints(modifier.fillMaxSize()) {
        val landscape = maxWidth > maxHeight
        val layoutKey = if (landscape) LAYOUT_LANDSCAPE else LAYOUT_PORTRAIT
        val wPx = constraints.maxWidth.toFloat()
        val hPx = constraints.maxHeight.toFloat()
        val iconSize = settings.iconSizeDp.dp
        val itemW = iconSize + 22.dp
        val itemH = iconSize + if (settings.showLabels) 26.dp else 4.dp
        val itemWPx = with(density) { itemW.toPx() }
        val itemHPx = with(density) { itemH.toPx() }
        val maxDock = if (isTablet) 8 else 5
        val cardLayout = isTablet && landscape
        val layout = settings.layout(layoutKey)

        LaunchedEffect(apps.isNotEmpty(), layoutKey) {
            if (apps.isEmpty()) return@LaunchedEffect
            if (!vm.settings.value.dockInitialized) vm.initDock(la.apps.defaultDock(maxDock))
            if (layoutKey !in vm.settings.value.layoutsInitialized) {
                val count = when { isTablet && landscape -> 14; isTablet -> 12; else -> 8 }
                val keys = la.apps.defaultHome(vm.settings.value.dock + vm.settings.value.hidden, count)
                vm.initLayout(
                    layoutKey,
                    defaultPositions(keys, maxWidth.value, maxHeight.value, itemW.value, itemH.value, isTablet, landscape),
                )
            }
        }

        fun commit(key: String, px: Offset) {
            val step = with(density) { settings.gridStepDp.dp.toPx() }
            var x = px.x
            var y = px.y
            if (settings.snapToGrid) {
                x = (x / step).roundToInt() * step
                y = (y / step).roundToInt() * step
            }
            x = x.coerceIn(0f, (wPx - itemWPx).coerceAtLeast(0f))
            y = y.coerceIn(0f, (hPx - itemHPx).coerceAtLeast(0f))
            vm.moveItem(layoutKey, key, x / wPx, y / hPx)
        }

        fun nudge(key: String, dx: Int, dy: Int) {
            val item = layout.firstOrNull { it.key == key } ?: return
            val step = with(density) { (if (settings.snapToGrid) settings.gridStepDp.dp else 1.dp).toPx() }
            commit(key, Offset(item.fx * wPx + dx * step, item.fy * hPx + dy * step))
        }

        val onGesture: (HomeGesture) -> Unit = { g ->
            val s = vm.settings.value
            when (g) {
                is HomeGesture.Simple -> host.perform(s.gestures[g.type] ?: Actions.NONE, null, g.stylus)
                is HomeGesture.ItemSwipeUp -> {
                    val action = if (g.hitId.startsWith("item:")) {
                        s.layout(layoutKey).firstOrNull { it.key == g.hitId.removePrefix("item:") }?.swipeAction
                    } else null
                    if (action != null && action != Actions.NONE) host.perform(action, hits.rects[g.hitId]?.toAndroid(), g.stylus)
                    else host.perform(s.gestures[GestureType.SWIPE_UP] ?: Actions.NONE, null, g.stylus)
                }
                is HomeGesture.Drawn -> {
                    val ids = s.drawn.map { it.id }.toSet()
                    val id = la.gestures.recognize(g.points, ids)
                    if (id != null) host.perform(s.drawn.first { it.id == id }.action, null, g.stylus)
                    else if (ids.isNotEmpty()) vm.message("Geste nicht erkannt")
                }
            }
        }

        Box(
            Modifier
                .fillMaxSize()
                .homeGestures(enabled && !edit, hits, onTrail = { trail = it }, onGesture = onGesture),
        ) {
            if (edit) EditGrid(settings.gridStepDp.dp, if (isTablet) 110.dp + navBottom else 120.dp + navBottom)

            if (settings.showClock) {
                val onEvent: (com.dclauncher.data.CalendarEvent?) -> Unit = { e ->
                    if (CalendarSource.hasPermission(ctx)) host.start(CalendarSource.openIntent(e)) else host.openSettings("widget")
                }
                if (cardLayout) {
                    ClockCard(
                        weather, events, settings.showWeather,
                        onClock = { host.openClock() }, onEvent = onEvent, onWeather = { host.openSettings("widget") },
                        modifier = Modifier
                            .padding(start = 36.dp, top = statusTop + 40.dp)
                            .width(340.dp),
                    )
                } else {
                    ClockTop(
                        weather, events, settings.showWeather,
                        onClock = { host.openClock() }, onEvent = onEvent, onWeather = { host.openSettings("widget") },
                        modifier = Modifier
                            .padding(top = statusTop + 36.dp)
                            .widthIn(max = 560.dp)
                            .align(Alignment.TopCenter),
                    )
                }
            }

            // Frei positionierte App-Icons
            layout.forEach { item ->
                val app = byKey[item.key]
                if (app != null) key(item.key) {
                    HomeItemView(
                        app = app, item = item, settings = settings, edit = edit, selected = selected == item.key,
                        basePx = Offset(item.fx * wPx, item.fy * hPx), iconSize = iconSize, hits = hits,
                        onLaunch = { host.launch(app, it.toAndroid()) },
                        onSelect = { vm.selectedEdit.value = item.key },
                        onDragEnd = { commit(item.key, it) },
                        menu = listOf(
                            MenuEntry(LIcons.Move, "Verschieben") { vm.enterEdit(item.key) },
                            MenuEntry(LIcons.Hand, "Wisch-Aktion …") { swipePickerFor = item.key },
                            MenuEntry(LIcons.Plus, "Zum Dock") { vm.addToDock(item.key, maxDock) },
                            MenuEntry(LIcons.Trash, "Vom Startbildschirm entfernen") { vm.removeFromHome(layoutKey, item.key) },
                            MenuEntry(LIcons.Info, "App-Info") { host.appInfo(app) },
                            MenuEntry(LIcons.Close, "Deinstallieren") { host.uninstall(app) },
                        ),
                    )
                }
            }

            if (!edit) {
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Dock(
                        keys = settings.dock, byKey = byKey, settings = settings, iconSize = iconSize, hits = hits,
                        fill = !isTablet,
                        onLaunch = { app, r -> host.launch(app, r.toAndroid()) },
                        menuFor = { app ->
                            listOf(
                                MenuEntry(LIcons.Minus, "Aus dem Dock entfernen") { vm.removeFromDock(app.key) },
                                MenuEntry(LIcons.Info, "App-Info") { host.appInfo(app) },
                            )
                        },
                    )
                    Spacer(Modifier.height(12.dp))
                    SearchPill(Modifier.hit(hits, "search")) { stylus -> vm.openSearch(stylus) }
                }
            } else {
                val sel = layout.firstOrNull { it.key == selected }
                EditPanel(
                    settings = settings,
                    selectedApp = sel?.let { byKey[it.key] },
                    xDp = sel?.let { with(density) { (it.fx * wPx).toDp().value.roundToInt() } },
                    yDp = sel?.let { with(density) { (it.fy * hPx).toDp().value.roundToInt() } },
                    onNudge = { dx, dy -> sel?.let { nudge(it.key, dx, dy) } },
                    onGridStep = { v -> vm.store.update { it.copy(gridStepDp = v) } },
                    onIconSize = { v -> vm.store.update { it.copy(iconSizeDp = v) } },
                    onSnap = { v -> vm.store.update { it.copy(snapToGrid = v) } },
                    onSwipeAction = { sel?.let { swipePickerFor = it.key } },
                    onRemove = { sel?.let { vm.removeFromHome(layoutKey, it.key) } },
                    onAdd = { addPicker = true },
                    onSettings = { host.openSettings() },
                    onDone = { vm.exitEdit() },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .widthIn(max = 620.dp),
                )
            }

            trail?.let { GestureTrail(it) }
        }

        swipePickerFor?.let { key ->
            val current = layout.firstOrNull { it.key == key }?.swipeAction
            ActionPickerDialog(
                title = "Wischen nach oben auf „${byKey[key]?.label ?: ""}“",
                current = current, apps = apps, settings = settings,
                onDismiss = { swipePickerFor = null },
            ) { action ->
                vm.setSwipeAction(layoutKey, key, action.takeIf { it != Actions.NONE })
                swipePickerFor = null
            }
        }
        if (addPicker) {
            AppPickerDialog("App zum Startbildschirm", apps, settings, onDismiss = { addPicker = false }) { app ->
                val x = (wPx - itemWPx) / 2f
                val y = hPx * 0.45f
                vm.addToHome(layoutKey, app.key, x / wPx, y / hPx)
                vm.enterEdit(app.key)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeItemView(
    app: AppEntry,
    item: HomeItem,
    settings: Settings,
    edit: Boolean,
    selected: Boolean,
    basePx: Offset,
    iconSize: Dp,
    hits: HitRegistry,
    onLaunch: (Rect) -> Unit,
    onSelect: () -> Unit,
    onDragEnd: (Offset) -> Unit,
    menu: List<MenuEntry>,
) {
    var drag by remember { mutableStateOf(Offset.Zero) }
    var menuOpen by remember { mutableStateOf(false) }
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val id = "item:" + item.key
    val base by rememberUpdatedState(basePx)
    val dragEnd by rememberUpdatedState(onDragEnd)
    val select by rememberUpdatedState(onSelect)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.9f else 1f, label = "press")
    DisposableEffect(id) { onDispose { hits.rects.remove(id) } }

    val gestureModifier = if (edit) {
        Modifier
            .pointerInput(item.key) {
                detectDragGestures(
                    onDragStart = { select() },
                    onDragEnd = { dragEnd(base + drag); drag = Offset.Zero },
                    onDragCancel = { drag = Offset.Zero },
                ) { change, amount ->
                    change.consume()
                    drag += amount
                }
            }
            .clickable(interactionSource = interaction, indication = null) { select() }
    } else {
        Modifier.combinedClickable(
            interactionSource = interaction, indication = null,
            onClick = { onLaunch(bounds) },
            onLongClick = { menuOpen = true },
        )
    }

    Box(
        Modifier
            .offset { IntOffset((basePx.x + drag.x).roundToInt(), (basePx.y + drag.y).roundToInt()) }
            .onGloballyPositioned { bounds = it.boundsInRoot(); hits.rects[id] = bounds }
            .then(gestureModifier),
    ) {
        LabeledAppIcon(
            app, settings, iconSize,
            modifier = Modifier
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .then(if (edit && selected) Modifier.border(2.dp, Color.White, RoundedCornerShape(18.dp)).padding(4.dp) else Modifier),
        )
        GlassMenu(menuOpen, { menuOpen = false }, menu)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Dock(
    keys: List<String>,
    byKey: Map<String, AppEntry>,
    settings: Settings,
    iconSize: Dp,
    hits: HitRegistry,
    fill: Boolean,
    onLaunch: (AppEntry, Rect) -> Unit,
    menuFor: (AppEntry) -> List<MenuEntry>,
) {
    val dockApps = keys.mapNotNull { byKey[it] }
    if (dockApps.isEmpty()) return
    Row(
        Modifier
            .then(if (fill) Modifier.padding(horizontal = 14.dp).fillMaxWidth() else Modifier)
            .hit(hits, "dock")
            .glass(RoundedCornerShape(36.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp),
        horizontalArrangement = if (fill) Arrangement.SpaceEvenly else Arrangement.spacedBy(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        dockApps.forEach { app ->
            key(app.key) {
                var menu by remember { mutableStateOf(false) }
                var bounds by remember { mutableStateOf(Rect.Zero) }
                val interaction = remember { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                val scale by animateFloatAsState(if (pressed) 0.9f else 1f, label = "press")
                val id = "dock:" + app.key
                DisposableEffect(id) { onDispose { hits.rects.remove(id) } }
                Box(
                    Modifier
                        .onGloballyPositioned { bounds = it.boundsInRoot(); hits.rects[id] = bounds }
                        .combinedClickable(
                            interactionSource = interaction, indication = null,
                            onClick = { onLaunch(app, bounds) }, onLongClick = { menu = true },
                        ),
                ) {
                    AppIcon(app, settings, iconSize, Modifier.graphicsLayer { scaleX = scale; scaleY = scale })
                    GlassMenu(menu, { menu = false }, menuFor(app))
                }
            }
        }
    }
}

@Composable
private fun SearchPill(modifier: Modifier, onOpen: (stylus: Boolean) -> Unit) {
    Row(
        modifier
            .glass(RoundedCornerShape(50))
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val up = waitForUpOrCancellation()
                    if (up != null) {
                        up.consume()
                        onOpen(down.type == PointerType.Stylus || down.type == PointerType.Eraser)
                    }
                }
            }
            .padding(horizontal = 22.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(LIcons.Search, null, tint = Color.White, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text("Suche", style = LText.small.copy(color = Color.White))
    }
}

@Composable
private fun EditGrid(step: Dp, bottomReserve: Dp) {
    Canvas(Modifier.fillMaxSize()) {
        val s = step.toPx()
        if (s < 2f) return@Canvas
        val major = s * (32f / step.value).coerceAtLeast(1f).roundToInt()
        var x = 0f
        while (x < size.width) {
            val isMajor = (x / major - (x / major).roundToInt()).let { kotlin.math.abs(it) < 0.01f }
            drawLine(Color.White.copy(alpha = if (isMajor) 0.22f else 0.08f), Offset(x, 0f), Offset(x, size.height), 1f)
            x += s
        }
        var y = 0f
        while (y < size.height) {
            val isMajor = (y / major - (y / major).roundToInt()).let { kotlin.math.abs(it) < 0.01f }
            drawLine(Color.White.copy(alpha = if (isMajor) 0.22f else 0.08f), Offset(0f, y), Offset(size.width, y), 1f)
            y += s
        }
        // Bereich des Dock/Bearbeiten-Panels andeuten
        val r = bottomReserve.toPx()
        drawRect(Color.Black.copy(alpha = 0.12f), Offset(0f, size.height - r), androidx.compose.ui.geometry.Size(size.width, r))
    }
}

@Composable
private fun GestureTrail(points: List<Offset>) {
    Canvas(Modifier.fillMaxSize()) {
        if (points.size < 2) return@Canvas
        val path = Path().apply {
            moveTo(points[0].x, points[0].y)
            for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
        }
        drawPath(path, Color.White.copy(alpha = 0.25f), style = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(path, Color.White.copy(alpha = 0.9f), style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun EditPanel(
    settings: Settings,
    selectedApp: AppEntry?,
    xDp: Int?,
    yDp: Int?,
    onNudge: (Int, Int) -> Unit,
    onGridStep: (Int) -> Unit,
    onIconSize: (Int) -> Unit,
    onSnap: (Boolean) -> Unit,
    onSwipeAction: () -> Unit,
    onRemove: () -> Unit,
    onAdd: () -> Unit,
    onSettings: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sliderColors = SliderDefaults.colors(
        thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color.White.copy(alpha = 0.25f),
        activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent,
    )
    Column(
        modifier
            .fillMaxWidth()
            .glass(RoundedCornerShape(28.dp))
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                selectedApp?.label ?: "Icon antippen, um es fein zu verschieben",
                style = LText.body.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1, overflow = LText.overflow, modifier = Modifier.weight(1f),
            )
            if (xDp != null && yDp != null) Text("X $xDp · Y $yDp dp", style = LText.small)
        }
        if (selectedApp != null) {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassIconButton(LIcons.ChevronLeft, size = 40) { onNudge(-1, 0) }
                GlassIconButton(LIcons.ChevronUp, size = 40) { onNudge(0, -1) }
                GlassIconButton(LIcons.ChevronDown, size = 40) { onNudge(0, 1) }
                GlassIconButton(LIcons.ChevronRight, size = 40) { onNudge(1, 0) }
                Spacer(Modifier.weight(1f))
                GlassIconButton(LIcons.Hand, size = 40, onClick = onSwipeAction)
                GlassIconButton(LIcons.Trash, size = 40, onClick = onRemove)
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Raster ${settings.gridStepDp} dp", style = LText.small, modifier = Modifier.width(110.dp))
            Slider(
                value = settings.gridStepDp.toFloat(), onValueChange = { onGridStep(it.roundToInt()) },
                valueRange = 2f..32f, steps = 14, colors = sliderColors, modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            GlassIconButton(LIcons.Magnet, size = 40, selected = settings.snapToGrid) { onSnap(!settings.snapToGrid) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Icons ${settings.iconSizeDp} dp", style = LText.small, modifier = Modifier.width(110.dp))
            Slider(
                value = settings.iconSizeDp.toFloat(), onValueChange = { onIconSize(it.roundToInt()) },
                valueRange = 40f..84f, steps = 21, colors = sliderColors, modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            GlassButton("App", LIcons.Plus, onClick = onAdd)
            GlassButton("Einstellungen", LIcons.Gear, onClick = onSettings)
            Spacer(Modifier.weight(1f))
            GlassButton("Fertig", LIcons.Check, onClick = onDone)
        }
        Text(
            "Tipp: Ziehen verschiebt frei, die Pfeile um einen Rasterschritt (Magnet aus = 1 dp).",
            style = LText.small.copy(fontSize = 11.sp), modifier = Modifier.padding(top = 8.dp),
        )
    }
}
