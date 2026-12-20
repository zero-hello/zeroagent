package me.rerere.zeroagent.voice

import android.content.Context
import androidx.compose.runtime.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import me.rerere.ai.core.MessageRole
import me.rerere.zeroagent.service.ChatService
import me.rerere.zeroagent.utils.zeroAgentLocalizedContext
import kotlin.uuid.Uuid

/** One in-memory owner per visible session. Ordinary chat storage, policies and model selection stay in ChatService. */
internal class VoiceTurn(private val context: Context, private val chat: ChatService) : AutoCloseable {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val options get() = VoiceSettings.get(context).options.value
    private val language = context.zeroAgentLocalizedContext().resources.configuration.locales[0]
    private val id = Uuid.random()
    private var started = false
    private var muted = false
    private var sent = 0
    private var lastResponse = ""
    private var request: Job? = null
    private var startListening: Job? = null
    var draft by mutableStateOf("")
    var answer by mutableStateOf("")
        private set
    var hint by mutableStateOf("")
        private set
    var busy by mutableStateOf(false)
        private set
    var listening by mutableStateOf(false)
        private set
    var speaking by mutableStateOf(false)
        private set
    val level = mutableFloatStateOf(0f)
    private val speech = SystemSpeech(context, language) { playing, info -> speaking = playing; if (info != null) hint = info }
    private val recognizer = LiveRecognition(context, scope, { draft = it }, { level.floatValue = it },
        { send(it) }, { hint = it; listening = false })
    init { chat.addConversationReference(id) }
    fun listen() {
        if (busy) return
        edit()
        mute()
        draft = ""
        hint = ""
        listening = true
        startListening = scope.launch {
            VoiceGate.released.first { it }
            delay(160)
            recognizer.start(options, language)
        }
    }
    fun edit() {
        startListening?.cancel()
        listening = false
        recognizer.stop()
    }
    fun mute() { muted = true; speech.stop() }
    private fun publish(text: String, final: Boolean) {
        if (text.isEmpty()) return
        if (!text.startsWith(lastResponse) && sent > 0 && !text.startsWith(lastResponse.take(sent))) {
            speech.stop()
            sent = text.length
        }
        answer = text
        lastResponse = text
        if (muted) return
        while (sent < text.length) {
            val end = sentenceEnd(text, sent, final)
            if (end <= sent) break
            speech.speak(text.substring(sent, end), options)
            sent = end
        }
    }
    fun send(value: String = draft) {
        val question = value.trim()
        if (question.isEmpty() || busy) return
        edit()
        speech.stop()
        muted = false
        busy = true
        draft = ""
        sent = 0
        lastResponse = ""
        answer = ""
        hint = "正在思考…"
        request = scope.launch {
            try {
                if (!started) { chat.initializeConversation(id); started = true }
                val flow = chat.getConversationFlow(id)
                val before = flow.value.currentMessages.mapTo(hashSetOf()) { it.id }
                val result = chat.sendVoiceMessage(id, question)
                val stream = launch {
                    flow.map { conversation ->
                        conversation.currentMessages.filter { it.id !in before && it.role == MessageRole.ASSISTANT }
                            .joinToString("\n") { it.toText() }
                    }.distinctUntilChanged().collect { if (it.isNotBlank()) { hint = ""; publish(it, false) } }
                }
                val text = try { result.await() } finally { stream.cancel() }
                if (!text.isNullOrBlank()) { hint = ""; publish(text, true) } else hint = "目前沒有回覆，請檢查預設模型"
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { hint = "無法完成對話，請檢查預設模型與連線" }
            finally { busy = false }
        }
    }
    override fun close() {
        val running = busy
        scope.cancel()
        recognizer.stop()
        speech.close()
        if (running) chat.stopVoiceTurn(id)
        chat.removeConversationReference(id)
    }
}
