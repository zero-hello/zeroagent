package me.rerere.zeroagent.voice

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import java.util.Locale

internal object SmartSystemTtsVoiceSelector {
    private val man = Regex("(^|[^a-z])(male|man|masculine|m[0-9]*)([^a-z]|$)")
    private val woman = Regex("(^|[^a-z])(female|woman|feminine|f[0-9]*)([^a-z]|$)")
    fun gender(name: String): Boolean? = name.lowercase(Locale.ROOT).let {
        when { woman.containsMatchIn(it) || "女" in it -> false
            man.containsMatchIn(it) || "男" in it -> true
            else -> null }
    }
    fun choose(voices: Set<Voice>, locale: Locale, male: Boolean): Voice? {
        val options = voices.filter { it.locale.language == locale.language && it.quality >= Voice.QUALITY_HIGH &&
            TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty() }
        val candidates = options.filter { gender(it.name) == male }.ifEmpty {
            options.filter { gender(it.name) == null }
        }
        val ranked = candidates.sortedWith(compareByDescending<Voice> { it.locale.country == locale.country }
            .thenByDescending { it.quality }
            .thenByDescending { it.name.contains("neural", true) || it.name.contains("natural", true) || it.name.contains("premium", true) }
            .thenBy { it.isNetworkConnectionRequired }.thenBy { it.latency }.thenBy { it.name })
        val best = ranked.firstOrNull() ?: return null
        return if (male && gender(best.name) == null) ranked.drop(1).firstOrNull { it.locale == best.locale && it.quality == best.quality } ?: best else best
    }
}

/** One ordered utterance queue per window. The generation counter rejects late Binder events. */
internal class SystemSpeech(context: Context, private val language: Locale,
    private val status: (Boolean, String?) -> Unit) : AutoCloseable {
    private val main = Handler(Looper.getMainLooper())
    private var ready: Boolean? = null
    private var closed = false
    private var generation = 0
    private var serial = 0
    private var lastId = ""
    private var selected: VoiceOptions? = null
    private val pending = ArrayDeque<Pair<String, VoiceOptions>>()
    private val engine = TextToSpeech(context.applicationContext) { result -> main.post { initialized(result) } }
    private fun initialized(result: Int) {
        if (closed) return
        ready = result == TextToSpeech.SUCCESS
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = Unit
            override fun onDone(id: String?) = ended(id, null)
            override fun onError(id: String?) = ended(id, "無法朗讀，請檢查系統語音設定")
            private fun ended(id: String?, error: String?) {
                main.post { if (!closed && id == lastId) status(false, error) }
            }
        })
        while (pending.isNotEmpty()) { val (text, o) = pending.removeFirst(); speak(text, o) }
    }
    fun speak(text: String, options: VoiceOptions) {
        if (closed || text.isBlank()) return
        if (ready == null) { pending.addLast(text to options); status(true, null); return }
        if (ready != true) { status(false, "系統未提供可用的文字朗讀服務"); return }
        if (selected != options) {
            val voice = runCatching { SmartSystemTtsVoiceSelector.choose(engine.voices.orEmpty(), language, options.male) }.getOrNull()
            if (voice == null || engine.setVoice(voice) != TextToSpeech.SUCCESS) {
                status(false, "此語系尚無可用的高品質系統語音，請先安裝語音包")
                return
            }
            val unknown = SmartSystemTtsVoiceSelector.gender(voice.name) == null
            engine.setPitch(if (unknown) (if (options.male) .93f else 1.05f) else 1f)
            engine.setSpeechRate(options.rate)
            selected = options
        }
        lastId = generation.toString() + "-" + serial++
        if (engine.speak(text, TextToSpeech.QUEUE_ADD, null, lastId) == TextToSpeech.SUCCESS) status(true, null)
        else status(false, "系統語音無法朗讀")
    }
    fun stop() {
        generation++
        lastId = ""
        pending.clear()
        engine.stop()
        status(false, null)
    }
    override fun close() { if (!closed) { closed = true; stop(); engine.shutdown(); main.removeCallbacksAndMessages(null) } }
}
