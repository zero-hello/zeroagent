package me.rerere.zeroagent.service

import me.rerere.ai.core.MessageRole
import me.rerere.ai.ui.AgentTaskCheckpoint
import me.rerere.ai.ui.ToolApprovalState
import me.rerere.ai.ui.UIMessagePart
import me.rerere.zeroagent.data.ai.tools.ToolApprovalPolicy
import me.rerere.zeroagent.data.ai.tools.archiveSpokenProposal
import me.rerere.ai.ui.restoreAfterProcessDeath
import me.rerere.zeroagent.data.model.Conversation
import kotlin.uuid.Uuid

internal fun Conversation.restoreAgentTasks(): Conversation = copy(
    messageNodes = messageNodes.mapNotNull { node ->
        if (node.messages.isEmpty()) return@mapNotNull null
        node.copy(selectIndex = node.selectIndex.takeIf { it in node.messages.indices } ?: 0, messages = node.messages.map { stored ->
            val message = stored.archiveSpokenProposal()
            val checkpoint = message.agentTaskCheckpoint
            val restored = checkpoint?.restoreAfterProcessDeath()
            // Approval was collected by a previous process. It must never be replayed.
            val stale = message.parts.any { it is UIMessagePart.Tool && it.isStaleApproval() }
            if (!stale && checkpoint == restored) message else message.copy(
                agentTaskCheckpoint = restored,
                parts = if (!stale) message.parts else message.parts.map { part ->
                    if (part is UIMessagePart.Tool && part.isStaleApproval()) part.copy(
                        approvalState = ToolApprovalState.Denied("先前的確認已失效，請重新提出需求。"),
                        output = listOf(UIMessagePart.Text("""{"status":"interrupted","reason":"prior session ended, verify outcome before retry"}""")),
                    ) else part
                },
            )
        })
    },
)

private fun UIMessagePart.Tool.isStaleApproval() = !isExecuted &&
    toolName != ToolApprovalPolicy.ASK_USER_TOOL_NAME && (isPending || approvalState == ToolApprovalState.Approved)

internal fun Conversation.withAgentTaskCheckpoint(
    anchor: Uuid,
    transform: (AgentTaskCheckpoint?) -> AgentTaskCheckpoint,
): Conversation {
    val index = messageNodes.indexOfLast { it.messages.getOrNull(it.selectIndex)?.id == anchor }
    if (index < 0) return this
    val node = messageNodes[index]
    val user = node.messages[node.selectIndex]
    if (user.role != MessageRole.USER) return this
    val updated = transform(user.agentTaskCheckpoint)
    if (updated == user.agentTaskCheckpoint) return this
    val messages = node.messages.toMutableList().apply { set(node.selectIndex, user.copy(agentTaskCheckpoint = updated)) }
    return copy(messageNodes = messageNodes.toMutableList().apply { set(index, node.copy(messages = messages)) })
}

/** Never attach a delayed response to another branch, or replace a user's newer history. */
internal fun Conversation.withSuggestionsFor(anchor: Uuid, suggestions: List<String>): Conversation =
    if (messageNodes.lastOrNull()?.currentMessage?.id != anchor || chatSuggestions == suggestions) this
    else copy(chatSuggestions = suggestions)
