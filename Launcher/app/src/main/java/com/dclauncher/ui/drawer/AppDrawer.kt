package com.dclauncher.ui.drawer

import android.content.res.Configuration
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dclauncher.LauncherHost
import com.dclauncher.LauncherViewModel
import com.dclauncher.data.AppEntry
import com.dclauncher.data.Category
import com.dclauncher.data.LAYOUT_LANDSCAPE
import com.dclauncher.data.LAYOUT_PORTRAIT
import com.dclauncher.data.Settings
import com.dclauncher.ui.DialogFrame
import com.dclauncher.ui.GlassButton
import com.dclauncher.ui.GlassIconButton
import com.dclauncher.ui.GlassMenu
import com.dclauncher.ui.LIcons
import com.dclauncher.ui.LText
import com.dclauncher.ui.LabeledAppIcon
import com.dclauncher.ui.MenuEntry
import com.dclauncher.ui.PickerRow
import com.dclauncher.ui.glass
import com.dclauncher.ui.search.InkSearchField
import com.dclauncher.ui.search.searchApps
import com.dclauncher.ui.toAndroid
import kotlinx.coroutines.launch

@Composable
fun AppDrawer(vm: LauncherViewModel, host: LauncherHost, settings: Settings, apps: List<AppEntry>, isTablet: Boolean) {
    val unlocked by vm.hiddenUnlocked.collectAsStateWithLifecycle()
    val density = LocalDensity.current
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val layoutKey = if (landscape) LAYOUT_LANDSCAPE else LAYOUT_PORTRAIT
    var query by remember { mutableStateOf(TextFieldValue("")) }
    var inkMode by remember { mutableStateOf(false) }
    var categoryFor by remember { mutableStateOf<AppEntry?>(null) }
    val scope = rememberCoroutineScope()

    val categories = remember(settings.hidden.isEmpty()) {
        Category.entries.filter { it != Category.HIDDEN || settings.hidden.isNotEmpty() }
    }
    val grouped = remember(apps, settings.hidden, settings.categoryOverrides) {
        val visible = apps.filter { it.key !in settings.hidden }
        val map = mutableMapOf<Category, List<AppEntry>>(Category.ALL to visible)
        visible.groupBy { settings.categoryOverrides[it.key] ?: it.autoCategory }.forEach { (c, l) -> map[c] = l }
        map[Category.HIDDEN] = apps.filter { it.key in settings.hidden }
        map
    }
    val pager = rememberPagerState { categories.size }
    val maxDock = if (isTablet) 8 else 5

    // Nach unten ziehen, wenn das Raster ganz oben ist → schließen
    val closeThreshold = with(density) { 110.dp.toPx() }
    val pullToClose = remember {
        object : NestedScrollConnection {
            var acc = 0f
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) {
                    if (available.y > 0f) {
                        acc += available.y
                        if (acc > closeThreshold) { acc = 0f; vm.closeOverlays() }
                    } else if (consumed.y < 0f) acc = 0f
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity { acc = 0f; return Velocity.Zero }
        }
    }
    var dragAcc by remember { mutableStateOf(0f) }
    val dragState = rememberDraggableState { d ->
        dragAcc = (dragAcc + d).coerceAtLeast(0f)
        if (dragAcc > closeThreshold) { dragAcc = 0f; vm.closeOverlays() }
    }

    val itemMenu: (AppEntry) -> List<MenuEntry> = { app ->
        val hidden = app.key in settings.hidden
        listOf(
            MenuEntry(LIcons.Home, "Zum Startbildschirm") {
                vm.addToHome(layoutKey, app.key, 0.38f, 0.5f)
                vm.enterEdit(app.key)
            },
            MenuEntry(LIcons.Plus, "Zum Dock") { vm.addToDock(app.key, maxDock) },
            MenuEntry(LIcons.Grid, "Kategorie ändern …") { categoryFor = app },
            if (hidden) MenuEntry(LIcons.Eye, "Wieder einblenden") { vm.setHidden(app.key, false) }
            else MenuEntry(LIcons.EyeOff, "Verstecken") { vm.setHidden(app.key, true) },
            MenuEntry(LIcons.Info, "App-Info") { host.appInfo(app) },
            MenuEntry(LIcons.Trash, "Deinstallieren") { host.uninstall(app) },
        )
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .draggable(dragState, Orientation.Vertical, onDragStopped = { dragAcc = 0f })
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        val railWidth = if (isTablet) 96.dp else 0.dp
        val iconSize = settings.iconSizeDp.dp
        val cols = if (isTablet) {
            settings.drawerColumnsTablet.takeIf { it > 0 }
                ?: ((maxWidth - railWidth).value / (iconSize.value + 58f)).toInt().coerceIn(4, 10)
        } else settings.drawerColumnsPhone

        val search: @Composable (Modifier) -> Unit = { m ->
            InkSearchField(
                query = query, onQueryChange = { query = it }, inkMode = inkMode, onInkModeChange = { inkMode = it },
                onSubmit = { searchApps(apps, settings, query.text, 1).firstOrNull()?.let { host.launch(it, null) } },
                placeholder = "Apps durchsuchen",
                inkHeight = 170.dp,
                trailing = { GlassIconButton(LIcons.Gear, size = 38) { host.openSettings() } },
                modifier = m,
            )
        }

        val content: @Composable (Modifier) -> Unit = { m ->
            if (query.text.isNotBlank()) {
                AppGrid(searchApps(apps, settings, query.text), settings, cols, pullToClose, host, itemMenu, m)
            } else {
                HorizontalPager(pager, modifier = m, key = { categories[it] }) { page ->
                    val cat = categories[page]
                    if (cat == Category.HIDDEN && settings.lockHidden && !unlocked) {
                        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(LIcons.Lock, null, tint = Color.White, modifier = Modifier.size(40.dp))
                            Spacer(Modifier.height(12.dp))
                            Text("Versteckte Apps sind geschützt", style = LText.body)
                            Spacer(Modifier.height(16.dp))
                            GlassButton("Entsperren", LIcons.Lock) { host.unlockHidden { vm.hiddenUnlocked.value = true } }
                        }
                    } else {
                        AppGrid(grouped[cat].orEmpty(), settings, cols, pullToClose, host, itemMenu, Modifier.fillMaxSize())
                    }
                }
            }
        }

        val select: (Int) -> Unit = { i ->
            query = TextFieldValue("")
            scope.launch { pager.animateScrollToPage(i) }
        }

        if (isTablet) {
            Row(Modifier.fillMaxSize().padding(16.dp)) {
                Column(
                    Modifier
                        .width(72.dp)
                        .fillMaxHeight()
                        .glass(RoundedCornerShape(36.dp))
                        .padding(vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceEvenly,
                ) {
                    categories.forEachIndexed { i, c ->
                        GlassIconButton(LIcons.forCategory(c), size = 50, selected = query.text.isBlank() && pager.currentPage == i) { select(i) }
                    }
                }
                Spacer(Modifier.width(24.dp))
                Column(Modifier.weight(1f)) {
                    search(Modifier.fillMaxWidth())
                    Spacer(Modifier.height(16.dp))
                    content(Modifier.weight(1f).fillMaxWidth())
                }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                search(Modifier.padding(horizontal = 16.dp, vertical = 10.dp).fillMaxWidth())
                content(Modifier.weight(1f).fillMaxWidth())
                Row(
                    Modifier
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .fillMaxWidth()
                        .glass(RoundedCornerShape(34.dp))
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    categories.forEachIndexed { i, c ->
                        GlassIconButton(LIcons.forCategory(c), size = 44, selected = query.text.isBlank() && pager.currentPage == i) { select(i) }
                    }
                }
            }
        }
    }

    categoryFor?.let { app ->
        val current = settings.categoryOverrides[app.key]
        DialogFrame("Kategorie für „${app.label}“", onDismiss = { categoryFor = null }) {
            Column {
                PickerRow(LIcons.Check, "Automatisch (${app.autoCategory.label})", selected = current == null) {
                    vm.setCategory(app.key, null); categoryFor = null
                }
                Category.assignable.forEach { c ->
                    PickerRow(LIcons.forCategory(c), c.label, selected = current == c) {
                        vm.setCategory(app.key, c); categoryFor = null
                    }
                }
            }
        }
    }
}

@Composable
private fun AppGrid(
    list: List<AppEntry>,
    settings: Settings,
    columns: Int,
    pullToClose: NestedScrollConnection,
    host: LauncherHost,
    menuFor: (AppEntry) -> List<MenuEntry>,
    modifier: Modifier,
) {
    if (list.isEmpty()) {
        Box(modifier, contentAlignment = Alignment.Center) { Text("Keine Apps", style = LText.small) }
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = modifier.nestedScroll(pullToClose),
    ) {
        items(list, key = { it.key }) { app ->
            DrawerItem(app, settings, host, menuFor)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerItem(app: AppEntry, settings: Settings, host: LauncherHost, menuFor: (AppEntry) -> List<MenuEntry>) {
    var menu by remember { mutableStateOf(false) }
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.9f else 1f, label = "press")
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Box(
            Modifier
                .onGloballyPositioned { bounds = it.boundsInRoot() }
                .combinedClickable(
                    interactionSource = interaction, indication = null,
                    onClick = { host.launch(app, bounds.toAndroid()) },
                    onLongClick = { menu = true },
                ),
        ) {
            LabeledAppIcon(app, settings, settings.iconSizeDp.dp, Modifier.graphicsLayer { scaleX = scale; scaleY = scale })
            GlassMenu(menu, { menu = false }, menuFor(app))
        }
    }
}
