package me.rerere.zeroagent.data.ai.tools

import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.uuid.Uuid
import me.rerere.ai.core.MessageRole
import me.rerere.ai.ui.ToolApprovalState
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessagePart

/** A spoken proposal never executed. Archive the question, not a failed or replayable call. */
internal fun UIMessage.archiveSpokenProposal(): UIMessage {
    if (role != MessageRole.ASSISTANT) return this
    val question = chatApprovalQuestion(getTools()) ?: return this
    if (question !in parts) return this
    return copy(parts = parts.filterNot { it is UIMessagePart.Tool && needsSpokenConsent(it) })
}

/** Ephemeral evidence. Neither a persisted approval nor text emitted by the model is a grant. */
internal class SpokenConsent(private val conversation: Uuid) {
    private val offered = AtomicReference<Proposal?>(null)

    fun offer(message: UIMessage, agent: Uuid, mustAsk: Set<String> = emptySet()) {
        if (message.role != MessageRole.ASSISTANT || HeadlessConversations.isHeadless(conversation)) return
        val tools = message.getTools()
        val question = chatApprovalQuestion(tools) ?: return
        if (question !in message.parts) return
        val tool = tools.firstOrNull(::needsSpokenConsent) ?: return
        offered.set(Proposal(conversation, agent, message.id, message.authorAgentId, question, tool,
            ConversationAccess.snapshot(conversation), tool.toolName in mustAsk))
    }

    fun take(): Proposal? = offered.getAndSet(null)
    fun clear() = offered.set(null)

    class Proposal(
        private val conversation: Uuid,
        private val agent: Uuid,
        private val messageId: Uuid,
        private val author: Uuid?,
        private val question: UIMessagePart.Text,
        private val pending: UIMessagePart.Tool,
        private val access: ConversationAccessSnapshot,
        private val alwaysAsk: Boolean,
    ) {
        private val used = AtomicBoolean()

        fun confirm(last: UIMessage, speaker: Uuid, content: List<UIMessagePart>): Confirmation? {
            if (!used.compareAndSet(false, true)) return null
            val text = (content.singleOrNull() as? UIMessagePart.Text)?.text ?: return null
            if (last.id != messageId || question !in last.parts || pending !in last.parts || last.role != MessageRole.ASSISTANT ||
                last.authorAgentId != author || speaker != agent || !isChatApprovalReply(text) ||
                ConversationAccess.snapshot(conversation) != access || HeadlessConversations.isHeadless(conversation)
            ) return null
            return Confirmation(conversation, agent, access, alwaysAsk, pending.copy(
                toolCallId = "call_${Uuid.random().toString().replace("-", "")}",
                approvalState = ToolApprovalState.Approved,
            ))
        }
    }

    class Confirmation(
        private val conversation: Uuid,
        private val agent: Uuid,
        private val access: ConversationAccessSnapshot,
        private val alwaysAsk: Boolean,
        val tool: UIMessagePart.Tool,
    ) {
        private val claimed = AtomicBoolean()

        // Resolution only previews eligibility. Claim exactly once at the executor's final check,
        // even if two independent generation paths received the same continuation.
        fun matches(
            chat: Uuid,
            speaker: Uuid,
            candidate: UIMessagePart.Tool,
            mustAsk: Set<String> = emptySet(),
            claim: Boolean = false,
        ): Boolean = chat == conversation && speaker == agent && !HeadlessConversations.isHeadless(chat) &&
            candidate == tool && (candidate.toolName in mustAsk) == alwaysAsk && ConversationAccess.snapshot(chat) == access &&
            (if (claim) claimed.compareAndSet(false, true) else !claimed.get())
    }
}
