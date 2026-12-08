package com.dclauncher.ink

import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.vision.digitalink.DigitalInkRecognition
import com.google.mlkit.vision.digitalink.DigitalInkRecognitionModel
import com.google.mlkit.vision.digitalink.DigitalInkRecognitionModelIdentifier
import com.google.mlkit.vision.digitalink.DigitalInkRecognizer
import com.google.mlkit.vision.digitalink.DigitalInkRecognizerOptions
import com.google.mlkit.vision.digitalink.Ink
import com.google.mlkit.vision.digitalink.RecognitionContext
import com.google.mlkit.vision.digitalink.WritingArea
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

data class InkPoint(val x: Float, val y: Float, val t: Long)

enum class InkModelState(val label: String) {
    IDLE("Handschrift bereit, sobald das Sprachpaket geladen ist"),
    DOWNLOADING("Handschrift-Sprachpaket wird geladen …"),
    READY("Handschrift bereit"),
    FAILED("Sprachpaket konnte nicht geladen werden (Internet?)"),
}

/** Handschrift-Erkennung über ML Kit Digital Ink (läuft nach dem Download offline). */
class InkRecognizer {
    private val _state = MutableStateFlow(InkModelState.IDLE)
    val state: StateFlow<InkModelState> = _state.asStateFlow()
    private var language: String? = null
    private var model: DigitalInkRecognitionModel? = null
    private var recognizer: DigitalInkRecognizer? = null

    fun prepare(languageTag: String) {
        if (language == languageTag && (_state.value == InkModelState.READY || _state.value == InkModelState.DOWNLOADING)) return
        language = languageTag
        recognizer?.close(); recognizer = null
        val id = runCatching { DigitalInkRecognitionModelIdentifier.fromLanguageTag(languageTag) }.getOrNull()
            ?: runCatching { DigitalInkRecognitionModelIdentifier.fromLanguageTag("de-DE") }.getOrNull()
        if (id == null) { _state.value = InkModelState.FAILED; return }
        val m = DigitalInkRecognitionModel.builder(id).build()
        model = m
        val manager = RemoteModelManager.getInstance()
        _state.value = InkModelState.DOWNLOADING
        manager.isModelDownloaded(m).addOnSuccessListener { downloaded ->
            if (downloaded) ready(m)
            else manager.download(m, DownloadConditions.Builder().build())
                .addOnSuccessListener { ready(m) }
                .addOnFailureListener { _state.value = InkModelState.FAILED }
        }.addOnFailureListener { _state.value = InkModelState.FAILED }
    }

    private fun ready(m: DigitalInkRecognitionModel) {
        if (model !== m) return
        recognizer = DigitalInkRecognition.getClient(DigitalInkRecognizerOptions.builder(m).build())
        _state.value = InkModelState.READY
    }

    fun retry() {
        val l = language ?: return
        language = null
        prepare(l)
    }

    suspend fun recognize(strokes: List<List<InkPoint>>, width: Float, height: Float, preContext: String): String? {
        val r = recognizer ?: return null
        if (strokes.isEmpty()) return null
        val ink = Ink.builder().apply {
            strokes.filter { it.isNotEmpty() }.forEach { stroke ->
                val sb = Ink.Stroke.builder()
                stroke.forEach { sb.addPoint(Ink.Point.create(it.x, it.y, it.t)) }
                addStroke(sb.build())
            }
        }.build()
        val ctx = RecognitionContext.builder()
            .setPreContext(preContext.takeLast(20))
            .setWritingArea(WritingArea(width, height))
            .build()
        return r.recognize(ink, ctx).await()?.candidates?.firstOrNull()?.text
    }
}

private suspend fun <T> Task<T>.await(): T? = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resume(null) }
    addOnCanceledListener { cont.resume(null) }
}
