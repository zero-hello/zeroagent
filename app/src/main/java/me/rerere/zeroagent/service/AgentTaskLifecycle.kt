package me.rerere.zeroagent.service

import me.rerere.ai.core.MessageRole
import me.rerere.ai.ui.AgentTaskCheckpoint
import me.rerere.ai.ui.restoreAfterProcessDeath
import me.rerere.zeroagent.data.model.Conversation
import kotlin.uuid.Uuid

internal fun Conversation.restoreAgentTasks(): Conversation = copy(
    messageNodes = messageNodes.map { node ->
        node.copy(messages = node.messages.map { message ->
            val checkpoint = message.agentTaskCheckpoint
            val restored = checkpoint?.restoreAfterProcessDeath()
            if (checkpoint == restored) message else message.copy(agentTaskCheckpoint = restored)
        })
    },
)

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
