package com.dclauncher.icons

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.dclauncher.data.AppEntry
import com.dclauncher.data.IconStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Ein geladenes Icon. [framed] = auf eine Glas-Kachel zeichnen (Glyphe), sonst unverändert anzeigen. */
class LoadedIcon(val bitmap: ImageBitmap, val framed: Boolean)

class IconLoader(private val context: Context) {
    private val cache = object : LruCache<String, LoadedIcon>(
        (Runtime.getRuntime().maxMemory() / 1024 / 8).toInt(),
    ) {
        override fun sizeOf(key: String, value: LoadedIcon) = value.bitmap.width * value.bitmap.height * 4 / 1024
    }
    private var pack: IconPack? = null

    private fun cacheKey(app: AppEntry, style: IconStyle, pack: String, size: Int) = "${app.key}|$style|$pack|$size"

    fun peek(app: AppEntry, style: IconStyle, pack: String, size: Int): LoadedIcon? =
        cache.get(cacheKey(app, style, pack, size))

    suspend fun load(app: AppEntry, style: IconStyle, packPkg: String, size: Int): LoadedIcon =
        withContext(Dispatchers.Default) {
            val key = cacheKey(app, style, packPkg, size)
            cache.get(key) ?: runCatching { render(app, style, packPkg, size) }
                .getOrElse { LoadedIcon(Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).asImageBitmap(), true) }
                .also { cache.put(key, it) }
        }

    fun invalidate(pkg: String) {
        cache.snapshot().keys.filter { it.contains(pkg) }.forEach { cache.remove(it) }
    }

    fun clear() {
        cache.evictAll()
        pack = null
    }

    @Synchronized
    private fun packFor(pkg: String): IconPack? {
        if (pack?.packageName != pkg) pack = runCatching { IconPack(context, pkg) }.getOrNull()
        return pack
    }

    private fun render(app: AppEntry, style: IconStyle, packPkg: String, size: Int): LoadedIcon {
        val density = context.resources.displayMetrics.densityDpi
        if (packPkg.isNotEmpty()) {
            packFor(packPkg)?.drawableFor(app.component, density)?.let {
                return LoadedIcon(drawFull(it, size).asImageBitmap(), framed = false)
            }
        }
        return when (style) {
            IconStyle.ORIGINAL -> LoadedIcon(drawFull(app.iconSource.badgedIcon(density), size).asImageBitmap(), false)
            IconStyle.GLASS_MONO -> LoadedIcon(monoGlyph(app.iconSource.icon(density), size).asImageBitmap(), true)
            IconStyle.GLASS_COLOR -> LoadedIcon(colorGlyph(app.iconSource.icon(density), size).asImageBitmap(), true)
        }
    }

    // ------------------------------------------------------------------------------------ Rendering

    private fun newBitmap(size: Int) = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)

    private fun drawFull(d: Drawable, size: Int): Bitmap {
        val bmp = newBitmap(size)
        d.setBounds(0, 0, size, size)
        d.draw(Canvas(bmp))
        return bmp
    }

    /** Zeichnet eine 108-Einheiten-Ebene eines adaptiven Icons so, dass der sichtbare Bereich [scale] der Kachel füllt. */
    private fun drawLayer(canvas: Canvas, layer: Drawable, size: Int, scale: Float) {
        val l = (size * 1.5f * scale).roundToInt()
        val off = (size - l) / 2
        layer.setBounds(off, off, off + l, off + l)
        layer.draw(canvas)
    }

    private fun averageColor(d: Drawable?): Int? {
        if (d == null) return null
        if (d is ColorDrawable) return d.color
        val bmp = newBitmap(12)
        d.setBounds(0, 0, 12, 12)
        d.draw(Canvas(bmp))
        var r = 0L; var g = 0L; var b = 0L; var n = 0
        val px = IntArray(144); bmp.getPixels(px, 0, 12, 0, 0, 12, 12)
        for (p in px) if (Color.alpha(p) > 128) { r += Color.red(p); g += Color.green(p); b += Color.blue(p); n++ }
        return if (n == 0) null else Color.rgb((r / n).toInt(), (g / n).toInt(), (b / n).toInt())
    }

    private fun coverage(bmp: Bitmap): Float {
        val px = IntArray(bmp.width * bmp.height)
        bmp.getPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height)
        return px.count { Color.alpha(it) > 200 } / px.size.toFloat()
    }

    /** Ringfarbe eines klassischen Icons (null = transparenter Rand). */
    private fun ringColor(bmp: Bitmap): Int? {
        val s = bmp.width; val c = s / 2f; val r = s * 0.40f
        var n = 0; var opaque = 0; var rr = 0L; var gg = 0L; var bb = 0L
        for (i in 0 until 48) {
            val a = Math.PI * 2 * i / 48
            val x = (c + r * Math.cos(a)).toInt().coerceIn(0, s - 1)
            val y = (c + r * Math.sin(a)).toInt().coerceIn(0, s - 1)
            val p = bmp.getPixel(x, y); n++
            if (Color.alpha(p) > 200) { opaque++; rr += Color.red(p); gg += Color.green(p); bb += Color.blue(p) }
        }
        return if (opaque < n * 0.6) null else Color.rgb((rr / opaque).toInt(), (gg / opaque).toInt(), (bb / opaque).toInt())
    }

    /** Wandelt ein farbiges Bild in eine weiße Glyphe um. */
    private fun whiten(src: Bitmap, ref: Int?): Bitmap {
        val w = src.width; val h = src.height
        val px = IntArray(w * h)
        src.getPixels(px, 0, w, 0, 0, w, h)
        val rr = ref?.let { Color.red(it) } ?: 0
        val rg = ref?.let { Color.green(it) } ?: 0
        val rb = ref?.let { Color.blue(it) } ?: 0
        var visible = 0
        for (i in px.indices) {
            val p = px[i]
            val a = p ushr 24
            if (a == 0) continue
            val r = (p shr 16) and 0xFF; val g = (p shr 8) and 0xFF; val b = p and 0xFF
            val na = if (ref == null) {
                val lum = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
                a * (0.55f + 0.45f * lum)
            } else {
                val dr = r - rr; val dg = g - rg; val db = b - rb
                val dist = sqrt((dr * dr + dg * dg + db * db).toFloat())
                a * ((dist - 22f) / 80f).coerceIn(0f, 1f)
            }
            val ai = na.toInt().coerceIn(0, 255)
            if (ai > 100) visible++
            px[i] = (ai shl 24) or 0xFFFFFF
        }
        if (ref != null && visible < px.size * 0.015f) return whiten(src, null)
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun monoGlyph(d: Drawable, size: Int): Bitmap {
        if (Build.VERSION.SDK_INT >= 33 && d is AdaptiveIconDrawable) {
            d.monochrome?.let { m ->
                val mono = m.mutate()
                mono.colorFilter = PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
                val bmp = newBitmap(size)
                drawLayer(Canvas(bmp), mono, size, GLYPH_SCALE)
                return bmp
            }
        }
        if (d is AdaptiveIconDrawable) {
            val fgBmp = newBitmap(size)
            d.foreground?.let { drawLayer(Canvas(fgBmp), it, size, GLYPH_SCALE) }
            val bgColor = averageColor(d.background)
            return if (coverage(fgBmp) < 0.55f) {
                whiten(fgBmp, bgColor)
            } else {
                val full = newBitmap(size)
                val c = Canvas(full)
                d.background?.let { drawLayer(c, it, size, GLYPH_SCALE) }
                d.foreground?.let { drawLayer(c, it, size, GLYPH_SCALE) }
                whiten(full, bgColor)
            }
        }
        val legacy = newBitmap(size)
        val inset = (size * (1 - LEGACY_SCALE) / 2).roundToInt()
        d.setBounds(inset, inset, size - inset, size - inset)
        d.draw(Canvas(legacy))
        return whiten(legacy, ringColor(legacy))
    }

    private fun colorGlyph(d: Drawable, size: Int): Bitmap {
        val bmp = newBitmap(size)
        val c = Canvas(bmp)
        if (d is AdaptiveIconDrawable) {
            val fgBmp = newBitmap(size)
            d.foreground?.let { drawLayer(Canvas(fgBmp), it, size, GLYPH_SCALE) }
            if (coverage(fgBmp) < 0.55f) return fgBmp
            // Vollflächige Icons: rund ausschneiden und verkleinern
            val path = Path().apply { addCircle(size / 2f, size / 2f, size * 0.36f, Path.Direction.CW) }
            c.clipPath(path)
            d.background?.let { drawLayer(c, it, size, 0.75f) }
            d.foreground?.let { drawLayer(c, it, size, 0.75f) }
            return bmp
        }
        val inset = (size * (1 - LEGACY_SCALE) / 2).roundToInt()
        d.setBounds(inset, inset, size - inset, size - inset)
        d.draw(c)
        return bmp
    }

    private companion object {
        const val GLYPH_SCALE = 0.84f
        const val LEGACY_SCALE = 0.66f
    }
}
