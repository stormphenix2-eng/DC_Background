package com.dclauncher.gestures

import android.content.Context
import android.gesture.Gesture
import android.gesture.GestureLibraries
import android.gesture.GestureLibrary
import android.gesture.GesturePoint
import android.gesture.GestureStroke
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import java.io.File

data class TimedPoint(val position: Offset, val time: Long)

/** Speichert selbst gezeichnete Gesten (ein Zug, mit Stift oder Finger) und erkennt sie wieder. */
class DrawnGestureStore(context: Context) {
    private val file = File(context.filesDir, "gestures.bin")
    private var library: GestureLibrary = open()

    private fun open(): GestureLibrary = GestureLibraries.fromFile(file).apply { load() }

    private fun toGesture(points: List<TimedPoint>): Gesture? {
        if (points.size < 4) return null
        val list = ArrayList<GesturePoint>(points.size)
        points.forEach { list += GesturePoint(it.position.x, it.position.y, it.time) }
        return Gesture().apply { addStroke(GestureStroke(list)) }
    }

    /** Liefert die id der erkannten Geste oder null. */
    fun recognize(points: List<TimedPoint>, knownIds: Set<String>): String? {
        if (library.gestureEntries.isEmpty()) return null
        val g = toGesture(points) ?: return null
        return library.recognize(g)
            .firstOrNull { it.name in knownIds && it.score >= MIN_SCORE }
            ?.name
    }

    /** Probiert die Erkennung und gibt den besten Treffer samt Wert zurück (für den Test im Editor). */
    fun bestMatch(points: List<TimedPoint>): Pair<String, Double>? {
        if (library.gestureEntries.isEmpty()) return null
        val g = toGesture(points) ?: return null
        return library.recognize(g).firstOrNull()?.let { it.name to it.score }
    }

    fun addSample(id: String, points: List<TimedPoint>): Boolean {
        val g = toGesture(points) ?: return false
        library.addGesture(id, g)
        return library.save()
    }

    fun remove(id: String) {
        library.removeEntry(id)
        library.save()
    }

    fun sampleCount(id: String): Int = library.getGestures(id)?.size ?: 0

    fun thumbnail(id: String, size: Int, color: Int): Bitmap? =
        library.getGestures(id)?.firstOrNull()?.toBitmap(size, size, size / 10, color)

    fun exportBytes(): ByteArray? = if (file.exists()) file.readBytes() else null

    fun importBytes(bytes: ByteArray) {
        file.writeBytes(bytes)
        library = open()
    }

    companion object {
        const val MIN_SCORE = 2.0
    }
}
