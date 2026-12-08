package com.dclauncher.wallpaper

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import kotlin.math.max
import kotlin.math.roundToInt

data class WallpaperAsset(val source: String, val credit: String)

/** Scharfes Bild plus zwei vorberechnete Unschärfe-Stufen (leicht für das App-Raster, stark für Glas). */
class WallpaperSet(val sharp: ImageBitmap, val soft: ImageBitmap, val glass: ImageBitmap)

class WallpaperStore(private val context: Context) {

    val assets: List<WallpaperAsset> = listOf(
        "vincent-guth-62v7ntlkgl8.jpg" to "Vincent Guth",
        "john-towner-jgoerugd-y4.jpg" to "John Towner",
        "boliviainteligente-37wxvlfw3to.jpg" to "BoliviaInteligente",
        "milad-fakurian-u8jn2rzyips.jpg" to "Milad Fakurian",
        "sebastian-svenson-d2w--1ljioq.jpg" to "Sebastian Svenson",
        "jr-korpa-9xngoipxceo.jpg" to "Jr Korpa",
        "bhautik-patel-xsq5-czowso.jpg" to "Bhautik Patel",
        "dcbackground.jpg" to "DC Background",
        "john-towner-89pfnhkg8he.jpg" to "John Towner",
        "dan-otis-oyfht4x5isg.jpg" to "Dan Otis",
        "derrick-cooper-l505cpnmids.jpg" to "Derrick Cooper",
        "breno-machado-in9-n0jwgz0.jpg" to "Breno Machado",
        "paul-pastourmatzis-kt3wlrl-bsg.jpg" to "Paul Pastourmatzis",
        "richard-horvath--nwaetf6qo0.jpg" to "Richard Horvath",
        "tianshu-liu-aqz3uajs-m4.jpg" to "Tianshu Liu",
        "traf-uktd6uiqblq.jpg" to "Traf",
        "osman-rana-n61ur6rt-f8.jpg" to "Osman Rana",
    ).map { (file, credit) -> WallpaperAsset("asset:wallpapers/$file", "Foto: $credit / Unsplash") }

    fun defaultSource(isTablet: Boolean): String =
        if (isTablet) "asset:wallpapers/john-towner-jgoerugd-y4.jpg" else "asset:wallpapers/vincent-guth-62v7ntlkgl8.jpg"

    private var cacheKey: String? = null
    private var cached: WallpaperSet? = null

    private fun open(source: String): InputStream = when {
        source.startsWith("asset:") -> context.assets.open(source.removePrefix("asset:"))
        source.startsWith("file:") -> File(source.removePrefix("file:")).inputStream()
        else -> error("Unbekannte Quelle $source")
    }

    suspend fun load(source: String, width: Int, height: Int): WallpaperSet? = withContext(Dispatchers.Default) {
        if (width <= 0 || height <= 0) return@withContext null
        val key = "$source|$width|$height"
        if (key == cacheKey) return@withContext cached
        runCatching {
            val sharp = decodeCropped(source, width, height)
            val soft = blurred(sharp, factor = 4, radius = 3, saturation = 1.1f, brightness = 0.92f)
            val glass = blurred(sharp, factor = 8, radius = 5, saturation = 1.5f, brightness = 1.06f)
            WallpaperSet(sharp.asImageBitmap(), soft.asImageBitmap(), glass.asImageBitmap())
        }.getOrNull().also {
            cacheKey = key; cached = it
        }
    }

    /** Lädt das Bild, schneidet es mittig auf das Seitenverhältnis des Bildschirms zu und skaliert es. */
    private fun decodeCropped(source: String, width: Int, height: Int): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open(source).use { BitmapFactory.decodeStream(it, null, bounds) }
        val iw = bounds.outWidth; val ih = bounds.outHeight
        val target = width.toFloat() / height
        val cropW: Int; val cropH: Int
        if (iw.toFloat() / ih > target) { cropH = ih; cropW = (ih * target).roundToInt() } else { cropW = iw; cropH = (iw / target).roundToInt() }
        var sample = 1
        while (cropW / (sample * 2) >= width && cropH / (sample * 2) >= height) sample *= 2
        val full = open(source).use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: error("Bild konnte nicht gelesen werden")
        val cw = (cropW / sample).coerceAtMost(full.width)
        val ch = (cropH / sample).coerceAtMost(full.height)
        val left = (full.width - cw) / 2; val top = (full.height - ch) / 2
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(full, Rect(left, top, left + cw, top + ch), Rect(0, 0, width, height), Paint(Paint.FILTER_BITMAP_FLAG))
        full.recycle()
        return out
    }

    private fun blurred(src: Bitmap, factor: Int, radius: Int, saturation: Float, brightness: Float): Bitmap {
        val w = max(1, src.width / factor); val h = max(1, src.height / factor)
        val small = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cm = ColorMatrix().apply {
            setSaturation(saturation)
            postConcat(ColorMatrix().apply { setScale(brightness, brightness, brightness, 1f) })
        }
        val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = ColorMatrixColorFilter(cm) }
        Canvas(small).drawBitmap(src, Rect(0, 0, src.width, src.height), Rect(0, 0, w, h), paint)
        return boxBlur(small, radius)
    }

    suspend fun thumbnail(source: String, maxSize: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            open(source).use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSize) sample *= 2
            open(source).use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            }?.asImageBitmap()
        }.getOrNull()
    }

    /** Kopiert ein vom Nutzer gewähltes Foto in den App-Speicher. */
    suspend fun importCustom(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            context.filesDir.listFiles { f -> f.name.startsWith("wallpaper_custom_") }?.forEach { it.delete() }
            val file = File(context.filesDir, "wallpaper_custom_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(uri)!!.use { input -> file.outputStream().use { input.copyTo(it) } }
            "file:" + file.absolutePath
        }.getOrNull()
    }

    suspend fun applyToSystem(source: String, home: Boolean, lock: Boolean): Boolean = withContext(Dispatchers.IO) {
        if (!home && !lock) return@withContext true
        runCatching {
            var flags = 0
            if (home) flags = flags or WallpaperManager.FLAG_SYSTEM
            if (lock) flags = flags or WallpaperManager.FLAG_LOCK
            open(source).use { WallpaperManager.getInstance(context).setStream(it, null, true, flags) }
            true
        }.getOrDefault(false)
    }

    companion object {
        /** Schneller dreifacher Box-Blur (nähert einen Gauß-Blur an). */
        fun boxBlur(bmp: Bitmap, radius: Int, passes: Int = 3): Bitmap {
            val w = bmp.width; val h = bmp.height
            val a = IntArray(w * h); val b = IntArray(w * h)
            bmp.getPixels(a, 0, w, 0, 0, w, h)
            repeat(passes) {
                pass(a, b, w, h, radius, horizontal = true)
                pass(b, a, w, h, radius, horizontal = false)
            }
            return Bitmap.createBitmap(a, w, h, Bitmap.Config.ARGB_8888)
        }

        private fun pass(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
            val len = if (horizontal) w else h
            val lines = if (horizontal) h else w
            val stride = if (horizontal) 1 else w
            val div = 2 * r + 1
            for (line in 0 until lines) {
                val base = if (horizontal) line * w else line
                var sa = 0; var sr = 0; var sg = 0; var sb = 0
                for (i in -r..r) {
                    val p = src[base + i.coerceIn(0, len - 1) * stride]
                    sa += p ushr 24; sr += (p shr 16) and 0xFF; sg += (p shr 8) and 0xFF; sb += p and 0xFF
                }
                for (i in 0 until len) {
                    dst[base + i * stride] = ((sa / div) shl 24) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
                    val pOut = src[base + (i - r).coerceIn(0, len - 1) * stride]
                    val pIn = src[base + (i + r + 1).coerceIn(0, len - 1) * stride]
                    sa += (pIn ushr 24) - (pOut ushr 24)
                    sr += ((pIn shr 16) and 0xFF) - ((pOut shr 16) and 0xFF)
                    sg += ((pIn shr 8) and 0xFF) - ((pOut shr 8) and 0xFF)
                    sb += (pIn and 0xFF) - (pOut and 0xFF)
                }
            }
        }
    }
}
