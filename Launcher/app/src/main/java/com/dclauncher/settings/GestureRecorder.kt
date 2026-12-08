package com.dclauncher.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dclauncher.gestures.TimedPoint

/** Zeichenfläche für eine Geste in einem Zug – mit Stift oder Finger. */
@Composable
fun GestureRecorder(height: Dp, hint: String, onStroke: (List<TimedPoint>) -> Unit) {
    val points = remember { mutableStateListOf<TimedPoint>() }
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(22.dp))
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    points.clear()
                    points += TimedPoint(down.position, down.uptimeMillis)
                    while (true) {
                        val e = awaitPointerEvent()
                        val c = e.changes.firstOrNull { it.id == down.id } ?: break
                        c.historical.forEach { points += TimedPoint(it.position, it.uptimeMillis) }
                        points += TimedPoint(c.position, c.uptimeMillis)
                        c.consume()
                        if (!c.pressed) break
                    }
                    onStroke(points.toList())
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (points.isEmpty()) Text(hint, color = SubText, fontSize = 14.sp)
        Canvas(Modifier.fillMaxSize()) {
            if (points.size < 2) return@Canvas
            val p = Path().apply {
                moveTo(points[0].position.x, points[0].position.y)
                for (i in 1 until points.size) lineTo(points[i].position.x, points[i].position.y)
            }
            drawPath(p, Color.White, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawCircle(Color(0xFF9FB0FF), 7.dp.toPx(), center = Offset(points[0].position.x, points[0].position.y))
        }
    }
}
