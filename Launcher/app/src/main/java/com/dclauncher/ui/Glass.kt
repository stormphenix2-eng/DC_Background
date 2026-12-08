package com.dclauncher.ui

import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max
import kotlin.math.roundToInt

/** Das stark weichgezeichnete Hintergrundbild, aus dem Glas-Flächen ihren Hintergrund lesen. */
class Backdrop(val image: ImageBitmap, val rootSize: IntSize)

val LocalBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/**
 * Glas-Effekt im Stil von Apple: weichgezeichneter, kräftigerer Hintergrund (wenn der Launcher
 * das Hintergrundbild selbst zeichnet), helle Tönung, Lichtkante oben und feiner heller Rand.
 */
@Composable
fun Modifier.glass(shape: Shape, strength: Float = 1f, selected: Boolean = false): Modifier {
    val backdrop = LocalBackdrop.current
    var pos by remember { mutableStateOf(Offset.Zero) }
    val base = if (backdrop != null) this.onGloballyPositioned { pos = it.positionInRoot() } else this
    return base
        .clip(shape)
        .drawBehind {
            if (backdrop != null) {
                val img = backdrop.image
                val sx = img.width / backdrop.rootSize.width.toFloat()
                val sy = img.height / backdrop.rootSize.height.toFloat()
                val x = (pos.x * sx).roundToInt().coerceIn(0, img.width - 1)
                val y = (pos.y * sy).roundToInt().coerceIn(0, img.height - 1)
                val w = max(1, (size.width * sx).roundToInt()).coerceAtMost(img.width - x)
                val h = max(1, (size.height * sy).roundToInt()).coerceAtMost(img.height - y)
                drawImage(
                    img, srcOffset = IntOffset(x, y), srcSize = IntSize(w, h),
                    dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                    filterQuality = FilterQuality.Low,
                )
            }
            val tint = if (selected) 0.92f else 1f
            drawRect(
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = (if (selected) 0.85f else 0.20f) * strength * tint),
                        Color.White.copy(alpha = (if (selected) 0.78f else 0.06f) * strength),
                        Color.White.copy(alpha = (if (selected) 0.82f else 0.11f) * strength),
                    ),
                    start = Offset.Zero, end = Offset(size.width, size.height),
                ),
            )
            if (backdrop == null) drawRect(Color.Black.copy(alpha = 0.10f * strength))
            drawRect(
                Brush.radialGradient(
                    listOf(Color.White.copy(alpha = 0.30f * strength), Color.Transparent),
                    center = Offset(size.width * 0.3f, -size.height * 0.15f),
                    radius = max(size.width, size.height) * 0.95f,
                ),
            )
        }
        .border(
            1.dp,
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.62f * strength),
                    Color.White.copy(alpha = 0.10f * strength),
                    Color.White.copy(alpha = 0.26f * strength),
                ),
            ),
            shape,
        )
}

object LText {
    private val shadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 1.5f), 6f)
    val label = TextStyle(color = Color.White, fontSize = 12.sp, textAlign = TextAlign.Center, shadow = shadow)
    val body = TextStyle(color = Color.White, fontSize = 15.sp, shadow = shadow)
    val bodyStrong = body.copy(fontWeight = FontWeight.SemiBold)
    val small = TextStyle(color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp, shadow = shadow)
    val title = TextStyle(color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, shadow = shadow)
    val clock = TextStyle(color = Color.White, fontSize = 84.sp, fontWeight = FontWeight.ExtraLight, letterSpacing = (-2).sp, shadow = shadow)
    val overflow = TextOverflow.Ellipsis
}
