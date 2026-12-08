package com.dclauncher.gestures

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.dclauncher.data.GestureType
import kotlin.math.abs
import kotlin.math.max

sealed interface HomeGesture {
    val stylus: Boolean

    data class Simple(val type: GestureType, override val stylus: Boolean) : HomeGesture
    data class Drawn(val points: List<TimedPoint>, override val stylus: Boolean) : HomeGesture
    data class ItemSwipeUp(val hitId: String, override val stylus: Boolean) : HomeGesture
}

/** Merkt sich, wo interaktive Elemente (Icons, Dock, Uhr …) liegen. */
class HitRegistry {
    val rects = HashMap<String, Rect>()
    fun hit(p: Offset): String? = rects.entries.firstOrNull { it.value.contains(p) }?.key
}

/**
 * Erkennt alle Startbildschirm-Gesten – mit Finger und S Pen gleichermaßen:
 * Wischen (4 Richtungen), Doppeltippen, langes Drücken, zwei Finger hoch/runter,
 * Zusammen-/Auseinanderziehen und frei gezeichnete Gesten (ein Zug).
 */
@Composable
fun Modifier.homeGestures(
    enabled: Boolean,
    hits: HitRegistry,
    onTrail: (List<Offset>?) -> Unit,
    onGesture: (HomeGesture) -> Unit,
): Modifier {
    if (!enabled) return this
    val gesture by rememberUpdatedState(onGesture)
    val trail by rememberUpdatedState(onTrail)
    return pointerInput(Unit) {
        val slop = viewConfiguration.touchSlop
        val longPress = viewConfiguration.longPressTimeoutMillis
        val doubleTap = viewConfiguration.doubleTapTimeoutMillis + 60
        val minSwipe = 44.dp.toPx()
        val minDraw = 90.dp.toPx()
        val tapRadius = 60.dp.toPx()
        var lastTapTime = 0L
        var lastTapPos = Offset.Zero

        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val stylus = down.type == PointerType.Stylus || down.type == PointerType.Eraser
            val hitId = hits.hit(down.position)
            val points = arrayListOf(TimedPoint(down.position, down.uptimeMillis))
            var lastTime = down.uptimeMillis
            var moved = false
            var multi = false
            var pathLen = 0f
            var showTrail = false
            var twoStartCentroid = Offset.Zero
            var twoStartDist = 0f
            var twoCentroid = Offset.Zero
            var twoDist = 0f

            while (true) {
                val canLongPress = !moved && !multi && hitId == null
                val event: PointerEvent? = if (canLongPress) {
                    withTimeoutOrNull(max(1L, longPress - (lastTime - down.uptimeMillis))) { awaitPointerEvent() }
                } else {
                    awaitPointerEvent()
                }
                if (event == null) {
                    gesture(HomeGesture.Simple(GestureType.LONG_PRESS, stylus))
                    do {
                        val e = awaitPointerEvent()
                        e.changes.forEach { it.consume() }
                    } while (e.changes.any { it.pressed })
                    return@awaitEachGesture
                }
                val pressed = event.changes.filter { it.pressed }
                if (pressed.size >= 2) {
                    val a = pressed[0].position
                    val b = pressed[1].position
                    if (!multi) {
                        multi = true
                        if (showTrail) trail(null)
                        showTrail = false
                        twoStartCentroid = (a + b) / 2f
                        twoStartDist = (a - b).getDistance()
                    }
                    twoCentroid = (a + b) / 2f
                    twoDist = (a - b).getDistance()
                    event.changes.forEach { it.consume() }
                } else if (!multi) {
                    val c = event.changes.firstOrNull { it.id == down.id }
                    if (c != null && c.pressed) {
                        pathLen += (c.position - points.last().position).getDistance()
                        points += TimedPoint(c.position, c.uptimeMillis)
                        lastTime = c.uptimeMillis
                        if (!moved && (c.position - down.position).getDistance() > slop) moved = true
                        if (moved) {
                            c.consume()
                            val chord = (c.position - down.position).getDistance()
                            if (!showTrail && pathLen > minDraw * 0.6f && chord / pathLen < 0.85f) showTrail = true
                            if (showTrail) trail(points.map { it.position })
                        }
                    }
                }
                if (event.changes.none { it.pressed }) break
            }
            if (showTrail) trail(null)

            if (multi) {
                val ratio = if (twoStartDist > 0f) twoDist / twoStartDist else 1f
                val dy = twoCentroid.y - twoStartCentroid.y
                val type = when {
                    ratio < 0.7f -> GestureType.PINCH_IN
                    ratio > 1.4f -> GestureType.PINCH_OUT
                    dy < -minSwipe -> GestureType.TWO_FINGER_UP
                    dy > minSwipe -> GestureType.TWO_FINGER_DOWN
                    else -> null
                }
                type?.let { gesture(HomeGesture.Simple(it, stylus)) }
                return@awaitEachGesture
            }

            val end = points.last().position
            if (!moved) {
                if (hitId == null) {
                    if (lastTime - lastTapTime < doubleTap && (end - lastTapPos).getDistance() < tapRadius) {
                        lastTapTime = 0L
                        gesture(HomeGesture.Simple(GestureType.DOUBLE_TAP, stylus))
                    } else {
                        lastTapTime = lastTime
                        lastTapPos = end
                    }
                }
                return@awaitEachGesture
            }

            val d = end - down.position
            val chord = d.getDistance()
            val straight = pathLen > 0f && chord / pathLen > 0.82f
            if (straight && chord > minSwipe) {
                val type = if (abs(d.x) > abs(d.y)) {
                    if (d.x > 0) GestureType.SWIPE_RIGHT else GestureType.SWIPE_LEFT
                } else {
                    if (d.y > 0) GestureType.SWIPE_DOWN else GestureType.SWIPE_UP
                }
                if (type == GestureType.SWIPE_UP && hitId != null) gesture(HomeGesture.ItemSwipeUp(hitId, stylus))
                else gesture(HomeGesture.Simple(type, stylus))
            } else if (pathLen > minDraw) {
                gesture(HomeGesture.Drawn(points.toList(), stylus))
            }
        }
    }
}
