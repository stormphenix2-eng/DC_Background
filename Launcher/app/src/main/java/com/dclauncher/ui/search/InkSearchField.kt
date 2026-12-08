package com.dclauncher.ui.search

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dclauncher.ink.InkModelState
import com.dclauncher.ink.InkPoint
import com.dclauncher.launcherApp
import com.dclauncher.ui.LIcons
import com.dclauncher.ui.LText
import com.dclauncher.ui.glass
import kotlinx.coroutines.delay

private fun isPen(type: PointerType) = type == PointerType.Stylus || type == PointerType.Eraser

/**
 * Suchfeld, das mit dem S Pen zur Schreibfläche wird (Handschrift → Text).
 * Mit dem Finger antippen öffnet die Tastatur. Geschrieben werden kann nur innerhalb des Feldes.
 */
@Composable
fun InkSearchField(
    query: TextFieldValue,
    onQueryChange: (TextFieldValue) -> Unit,
    inkMode: Boolean,
    onInkModeChange: (Boolean) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Apps, Kontakte und Web durchsuchen",
    inkHeight: Dp = 170.dp,
    requestKeyboard: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    val ink = LocalContext.current.launcherApp.ink
    val modelState by ink.state.collectAsStateWithLifecycle()
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var lastPointerWasPen by remember { mutableStateOf(false) }
    val currentQuery by rememberUpdatedState(query)

    // Handschrift-Zustand
    val strokes = remember { mutableStateListOf<List<InkPoint>>() }
    val current = remember { mutableStateListOf<Offset>() }
    var drawing by remember { mutableStateOf(false) }
    var version by remember { mutableIntStateOf(0) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    fun showKeyboard() {
        onInkModeChange(false)
        focusRequester.requestFocus()
        keyboard?.show()
    }

    LaunchedEffect(inkMode) {
        if (inkMode) {
            focusManager.clearFocus()
            keyboard?.hide()
            if (modelState == InkModelState.FAILED) ink.retry()
        }
    }
    LaunchedEffect(Unit) {
        if (requestKeyboard && !inkMode) {
            delay(120)
            focusRequester.requestFocus()
            keyboard?.show()
        }
    }
    // Erkennung kurz nach dem letzten Strich
    LaunchedEffect(version, drawing) {
        if (drawing || strokes.isEmpty()) return@LaunchedEffect
        delay(650)
        val text = ink.recognize(strokes.toList(), canvasSize.width.toFloat(), canvasSize.height.toFloat(), currentQuery.text)
        strokes.clear()
        if (!text.isNullOrEmpty()) {
            val next = currentQuery.text + text
            onQueryChange(TextFieldValue(next, TextRange(next.length)))
        }
    }

    Column(
        modifier
            .glass(RoundedCornerShape(if (inkMode) 30.dp else 28.dp))
            .animateContentSize(tween(220))
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent(PointerEventPass.Initial)
                        e.changes.firstOrNull()?.let { lastPointerWasPen = isPen(it.type) }
                    }
                }
            },
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(start = 18.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(if (inkMode) LIcons.Pen else LIcons.Search, null, tint = Color.White, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.text.isEmpty()) {
                    Text(
                        if (inkMode) "Mit dem Stift schreiben" else placeholder,
                        style = LText.body.copy(color = Color.White.copy(alpha = 0.6f)), maxLines = 1, overflow = LText.overflow,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 18.sp),
                    cursorBrush = SolidColor(Color.White),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onFocusChanged {
                            if (it.isFocused) {
                                if (lastPointerWasPen) {
                                    focusManager.clearFocus(); keyboard?.hide(); onInkModeChange(true)
                                } else if (inkMode) onInkModeChange(false)
                            }
                        },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                if (inkMode) {
                    SmallIcon(LIcons.Space) {
                        val n = currentQuery.text + " "; onQueryChange(TextFieldValue(n, TextRange(n.length)))
                    }
                    SmallIcon(LIcons.Backspace) {
                        val n = currentQuery.text.dropLast(1); onQueryChange(TextFieldValue(n, TextRange(n.length)))
                    }
                    SmallIcon(LIcons.Keyboard) { showKeyboard() }
                } else {
                    if (query.text.isNotEmpty()) SmallIcon(LIcons.Close) { onQueryChange(TextFieldValue("")) }
                    SmallIcon(LIcons.Pen) { onInkModeChange(true) }
                    trailing?.invoke()
                }
            }
        }
        if (inkMode) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(inkHeight - 56.dp)
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color.White.copy(alpha = 0.06f))
                    .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(22.dp))
                    .onSizeChanged { canvasSize = it }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            if (!isPen(down.type)) {
                                // Finger: Tastatur öffnen statt schreiben
                                val up = waitForUpOrCancellation()
                                if (up != null) { up.consume(); showKeyboard() }
                                return@awaitEachGesture
                            }
                            down.consume()
                            drawing = true
                            val pts = mutableListOf(InkPoint(down.position.x, down.position.y, down.uptimeMillis))
                            current.clear(); current.add(down.position)
                            while (true) {
                                val e = awaitPointerEvent()
                                val c = e.changes.firstOrNull { it.id == down.id } ?: break
                                c.historical.forEach { h ->
                                    pts += InkPoint(h.position.x, h.position.y, h.uptimeMillis); current.add(h.position)
                                }
                                pts += InkPoint(c.position.x, c.position.y, c.uptimeMillis); current.add(c.position)
                                c.consume()
                                if (!c.pressed) break
                            }
                            strokes.add(pts)
                            current.clear()
                            drawing = false
                            version++
                        }
                    },
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    fun draw(points: List<Offset>, alpha: Float) {
                        if (points.isEmpty()) return
                        val p = Path().apply {
                            moveTo(points[0].x, points[0].y)
                            if (points.size == 1) lineTo(points[0].x + 0.1f, points[0].y)
                            for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
                        }
                        drawPath(p, Color.White.copy(alpha = alpha), style = style)
                    }
                    strokes.forEach { s -> draw(s.map { Offset(it.x, it.y) }, 0.95f) }
                    draw(current.toList(), 0.95f)
                }
                if (strokes.isEmpty() && current.isEmpty()) {
                    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(LIcons.Pen, null, tint = Color.White.copy(alpha = 0.55f), modifier = Modifier.size(22.dp))
                        Spacer(Modifier.height(6.dp))
                        Text(
                            if (modelState == InkModelState.READY) "Mit dem S Pen hier schreiben · Finger tippen = Tastatur"
                            else modelState.label,
                            style = LText.small.copy(fontSize = 12.sp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
    }
}
