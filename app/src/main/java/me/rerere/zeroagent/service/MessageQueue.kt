package me.rerere.zeroagent.service

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import me.rerere.ai.ui.UIMessagePart
import me.rerere.ai.ui.isEmptyInputMessage
import me.rerere.zeroagent.data.ai.InterruptedAgentSurface
import me.rerere.zeroagent.data.model.Conversation
import me.rerere.zeroagent.data.model.localFileUrls
import kotlin.uuid.Uuid

data class QueuedMessage(
    val id: Uuid = Uuid.random(),
    val parts: List<UIMessagePart>,
    val answer: Boolean = true,
    val isEditing: Boolean = false,
    val failedToSend: Boolean = false,
    // Optional in-memory observer; null result means the queued message was withdrawn.
    val reply: CompletableDeferred<String?>? = null,
    val interruptedSurface: InterruptedAgentSurface? = null,
    val localChatInput: Boolean = false,
    val reviewedChatCallId: String? = null,
)

data class MessageQueueState(
    val messages: List<QueuedMessage> = emptyList(),
    val paused: Boolean = false,
)

internal fun unreferencedQueuedAttachmentUrls(
    previous: QueuedMessage,
    conversations: List<Conversation>,
    pendingMessages: List<QueuedMessage>,
): Set<String> {
    val retainedParts = conversations.flatMap { conversation ->
        conversation.messageNodes.flatMap { node -> node.messages.flatMap { it.parts } }
    } + pendingMessages.flatMap { it.parts }
    return previous.parts.localFileUrls() - retainedParts.localFileUrls()
}

/** Pending input is kept outside conversation history until dispatched. */
class MessageQueuePausedException : IllegalStateException()

class MessageQueue {
    private val mutableState = MutableStateFlow(MessageQueueState())
    val state = mutableState.asStateFlow()

    @Synchronized
    fun enqueue(
        parts: List<UIMessagePart>,
        answer: Boolean = true,
        reply: CompletableDeferred<String?>? = null,
        messageId: Uuid = Uuid.random(),
        prioritize: Boolean = false,
        interruptedSurface: InterruptedAgentSurface? = null,
        localChatInput: Boolean = false,
        reviewedChatCallId: String? = null,
    ) {
        if (parts.isEmptyInputMessage()) {
            reply?.complete(null)
            return
        }
        val current = state.value
        val message = QueuedMessage(
            id = messageId,
            parts = parts.toList(),
            answer = answer,
            reply = reply,
            interruptedSurface = interruptedSurface,
            localChatInput = localChatInput,
            reviewedChatCallId = reviewedChatCallId,
        )
        val messages = if (prioritize) listOf(message) + current.messages else current.messages + message
        mutableState.value = current.copy(messages = messages)
    }

    @Synchronized
    fun takeNext(): QueuedMessage? {
        val current = state.value
        if (current.paused) return null
        val next = current.messages.firstOrNull()?.takeUnless { it.isEditing } ?: return null
        mutableState.value = current.copy(messages = current.messages.drop(1))
        return next
    }

    @Synchronized
    internal fun restoreUnsent(messages: List<QueuedMessage>) {
        if (messages.isEmpty()) return
        val current = state.value
        val restored = messages.map { it.copy(isEditing = false, failedToSend = true, reply = null) }
        mutableState.value = current.copy(messages = (restored + current.messages).distinctBy { it.id }, paused = true)
    }

    /** Only restore an item whose user message did not reach durable history. */
    @Synchronized
    internal fun recoverFailedSend(message: QueuedMessage) {
        val current = state.value
        if (current.messages.any { it.id == message.id }) return
        mutableState.value = current.copy(
            messages = listOf(message.copy(isEditing = false, failedToSend = true, reply = null)) + current.messages,
            paused = true,
        )
    }

    @Synchronized
    fun remove(id: Uuid): QueuedMessage? {
        val removed = state.value.messages.find { it.id == id } ?: return null
        mutableState.value =
            state.value.copy(messages = state.value.messages.filterNot { it.id == id })
        removed.reply?.complete(null)
        return removed
    }

    @Synchronized
    fun beginEdit(id: Uuid): QueuedMessage? {
        val message = state.value.messages.find { it.id == id && !it.isEditing } ?: return null
        mutableState.value = state.value.copy(
            messages = state.value.messages.map { if (it.id == id) it.copy(isEditing = true) else it },
        )
        return message
    }

    @Synchronized
    fun finishEdit(id: Uuid, parts: List<UIMessagePart>? = null): QueuedMessage? {
        if (parts != null && parts.isEmptyInputMessage()) return null
        val previous = state.value.messages.find { it.id == id } ?: return null
        mutableState.value = state.value.copy(
            messages = state.value.messages.map {
                if (it.id == id) it.copy(
                    parts = parts?.toList() ?: it.parts,
                    isEditing = false
                ) else it
            },
        )
        // 取消编辑只释放占位，不能清理原附件。
        return previous.takeIf { parts != null }
    }

    @Synchronized
    fun pause() {
        mutableState.value = state.value.copy(paused = true)
        state.value.messages.forEach { it.reply?.completeExceptionally(MessageQueuePausedException()) }
    }

    fun failReplyWaiters(message: String) {
        state.value.messages.forEach {
            it.reply?.completeExceptionally(IllegalStateException(message))
        }
    }

    @Synchronized
    fun resume() {
        mutableState.value = state.value.copy(paused = false)
    }
}
