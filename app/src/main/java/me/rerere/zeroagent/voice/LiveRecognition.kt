package me.rerere.zeroagent.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.speech.*
import java.util.Locale
import kotlinx.coroutines.*

/** One recognizer per listen cycle. No callbacks may mutate a newer session. */
internal class LiveRecognition(private val context: Context, private val scope: CoroutineScope,
    private val onText: (String) -> Unit, private val onLevel: (Float) -> Unit,
    private val onSubmit: (String) -> Unit, private val onFailure: (String) -> Unit) {
    private var live: SpeechRecognizer? = null
    private var timer: Job? = null
    private var guard: Job? = null
    private fun now() = SystemClock.elapsedRealtime()
    fun stop() {
        guard?.cancel(); guard = null
        timer?.cancel(); timer = null
        val engine = live
        live = null
        runCatching { engine?.cancel() }
        engine?.destroy()
        onLevel(0f)
    }
    fun start(options: VoiceOptions, language: Locale) {
        stop()
        if (!context.canRecord()) { onFailure("請先在語音助理設定允許麥克風"); return }
        val engine = runCatching { systemRecognizer(context) }.getOrNull()
        if (engine == null) { onFailure("未找到系統語音辨識服務，可點按輸入文字"); return }
        live = engine
        val vad = VoiceEndpoint(options.silenceMs)
        var transcript = ""
        var ended = false
        var rmsFloor = 1f
        fun fail(message: String) { if (live === engine) { stop(); onFailure(message) } }
        fun schedule() {
            if (timer?.isActive == true || transcript.isBlank()) return
            timer = scope.launch {
                while (live === engine) {
                    val remaining = vad.remaining(now())
                    if (remaining > 0) { delay(remaining); continue }
                    if (vad.claim(now(), transcript)) {
                        timer = null
                        stop()
                        onSubmit(transcript)
                    }
                    break
                }
            }
        }
        fun result(bundle: Bundle?, final: Boolean) {
            if (live !== engine) return
            val text = bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
            if (text.isNotEmpty()) {
                if (!final && !ended) vad.partial(now(), text) else vad.end(now())
                transcript = text
                onText(text)
            }
            if (final) {
                ended = true
                if (transcript.isEmpty()) { fail("沒有聽清楚，請再試一次"); return }
            }
            schedule()
        }
        engine.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() { if (live === engine) vad.speech(now()) }
            override fun onRmsChanged(rmsdB: Float) {
                if (live !== engine || ended || !rmsdB.isFinite()) return
                rmsFloor = minOf(rmsFloor * .98f + rmsdB * .02f, rmsdB).coerceIn(-4f, 6f)
                onLevel(((rmsdB - rmsFloor) / 10f).coerceIn(0f, 1f))
                if (rmsdB > rmsFloor + 3f) vad.speech(now())
            }
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() { if (live === engine) { ended = true; vad.end(now()); schedule() } }
            override fun onError(error: Int) {
                if (live !== engine) return
                if (transcript.isNotBlank() && error in listOf(SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT)) schedule()
                else fail("辨識中斷，點麥克風重試或輸入文字")
            }
            override fun onResults(results: Bundle?) = result(results, true)
            override fun onPartialResults(partialResults: Bundle?) = result(partialResults, false)
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.toLanguageTag())
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, options.silenceMs.toLong())
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, options.silenceMs.toLong())
        guard = scope.launch { delay(60000); fail("收音已暫停，點麥克風繼續") }
        runCatching { engine.startListening(intent) }.onFailure { fail("語音辨識無法啟動") }
    }
}
