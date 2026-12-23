package me.rerere.zeroagent.service

import kotlin.uuid.Uuid
import me.rerere.ai.core.MessageRole
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessagePart
import me.rerere.ai.ui.isEmptyUIMessage
import me.rerere.zeroagent.data.model.Conversation
import me.rerere.zeroagent.data.model.MessageNode

/** One request. This transient row never enters the model context or storage. */
internal class AgentReply(val user: Uuid, speaker: Uuid?, name: String?, model: Uuid) {
    val waiting = MessageNode(messages = listOf(UIMessage(
        role = MessageRole.ASSISTANT, parts = emptyList(), modelId = model,
        authorAgentId = speaker, authorAgentName = name, isSynthetic = true,
    )))
}

internal fun Conversation.withWaitingReply(turn: AgentReply?): Conversation {
    if (turn == null) return this
    val tail = messageNodes.lastOrNull()?.currentMessage ?: return this
    if (tail.role == MessageRole.ASSISTANT && tail.parts.isEmptyUIMessage() &&
        messageNodes.getOrNull(messageNodes.lastIndex - 1)?.currentMessage?.id == turn.user) {
        return copy(messageNodes = messageNodes.dropLast(1) + turn.waiting)
    }
    if (tail.id != turn.user || tail.role != MessageRole.USER) return this
    return copy(messageNodes = messageNodes + turn.waiting)
}

internal fun UIMessage.hasReplyToken(): Boolean = role == MessageRole.ASSISTANT && !isSynthetic &&
    parts.any { part -> when (part) {
        is UIMessagePart.Text -> part.text.isNotBlank()
        is UIMessagePart.Reasoning -> part.reasoning.isNotBlank()
        else -> false
    } }

/** Each request owns its acceptance and first visible token, including retries. */
internal class ReplyReceipt(private val user: Uuid?, private val onAccepted: (Uuid) -> Unit) {
    private val accepted = java.util.concurrent.atomic.AtomicBoolean(false)
    private var message: Uuid? = null

    fun accept() {
        if (user != null && accepted.compareAndSet(false, true)) onAccepted(user)
    }

    fun applyTo(reply: UIMessage, original: UIMessage? = null): UIMessage {
        if (user == null || !accepted.get() || reply.role != MessageRole.ASSISTANT || reply.isSynthetic) return reply
        if (reply.hasReplyToken() && (original == null || reply.parts.any { part ->
            when (part) {
                is UIMessagePart.Text -> part.text.isNotBlank() && original.parts.none { it is UIMessagePart.Text && it.text == part.text }
                is UIMessagePart.Reasoning -> part.reasoning.isNotBlank() && original.parts.none { it is UIMessagePart.Reasoning && it.reasoning == part.reasoning }
                else -> false
            }
        })) message = reply.id
        return if (message == reply.id && reply.receivedUserId == null) reply.copy(receivedUserId = user) else reply
    }
}

internal fun List<MessageNode>.readUserId(): Uuid? {
    val index = indexOfLast { it.currentMessage.role == MessageRole.USER && !it.currentMessage.isSynthetic }
    if (index < 0) return null
    val user = this[index].currentMessage.id
    for (i in index + 1..lastIndex) {
        val reply = this[i].currentMessage
        if (reply.role == MessageRole.ASSISTANT && reply.receivedUserId == user) return user
    }
    return null
}

internal fun replyItemKey(previous: UIMessage?, message: UIMessage, nodeId: Uuid): String =
    if (previous?.role == MessageRole.USER && message.role == MessageRole.ASSISTANT) "reply:" + previous.id
    else nodeId.toString()
