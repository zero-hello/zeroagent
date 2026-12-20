package me.rerere.zeroagent.voice

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.provider.Settings
import android.speech.*

/** Do not send a user utterance to an arbitrary discovery result or recurse into this bridge. */
@Suppress("DEPRECATION")
internal fun systemRecognizer(c: Context): SpeechRecognizer? {
    val preferred = Settings.Secure.getString(c.contentResolver, "voice_recognition_service")
        ?.let(ComponentName::unflattenFromString)
    val engines = c.packageManager.queryIntentServices(Intent(RecognitionService.SERVICE_INTERFACE), 0)
        .map { it.serviceInfo }.filter { it.exported && it.packageName != c.packageName }
    val target = engines.firstOrNull { ComponentName(it.packageName, it.name) == preferred }
        ?: engines.firstOrNull { it.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0 }
    return when {
        target != null -> SpeechRecognizer.createSpeechRecognizer(c, ComponentName(target.packageName, target.name))
        SpeechRecognizer.isOnDeviceRecognitionAvailable(c) -> SpeechRecognizer.createOnDeviceSpeechRecognizer(c)
        else -> null
    }
}

class ZeroRecognitionService : RecognitionService() {
    private var engine: SpeechRecognizer? = null
    override fun onStartListening(intent: Intent, listener: Callback) {
        close()
        val next = runCatching { systemRecognizer(this) }.getOrNull()
        if (next == null) { runCatching { listener.error(SpeechRecognizer.ERROR_CLIENT) }; return }
        engine = next
        next.setRecognitionListener(object : RecognitionListener {
            private fun forward(done: Boolean = false, block: Callback.() -> Unit) {
                if (engine !== next) return
                if (runCatching { listener.block() }.isFailure || done) close()
            }
            override fun onReadyForSpeech(params: Bundle?) = forward { readyForSpeech(params ?: Bundle()) }
            override fun onBeginningOfSpeech() = forward { beginningOfSpeech() }
            override fun onRmsChanged(rmsdB: Float) = forward { rmsChanged(rmsdB) }
            override fun onBufferReceived(buffer: ByteArray?) = forward { bufferReceived(buffer ?: byteArrayOf()) }
            override fun onEndOfSpeech() = forward { endOfSpeech() }
            override fun onError(error: Int) = forward(true) { error(error) }
            override fun onResults(results: Bundle?) = forward(true) { results(results ?: Bundle()) }
            override fun onPartialResults(partialResults: Bundle?) = forward { partialResults(partialResults ?: Bundle()) }
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        // Only relay recognition parameters. External intents cannot supply file descriptors or PendingIntents.
        val request = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        intent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE)?.let { request.putExtra(RecognizerIntent.EXTRA_LANGUAGE, it) }
        runCatching { next.startListening(request) }.onFailure { close(); runCatching { listener.error(SpeechRecognizer.ERROR_CLIENT) } }
    }
    override fun onStopListening(listener: Callback) { engine?.stopListening() }
    override fun onCancel(listener: Callback) = close()
    private fun close() { val old = engine; engine = null; old?.destroy() }
    override fun onDestroy() { close(); super.onDestroy() }
}
