package me.rerere.zeroagent.data.repository

import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import me.rerere.zeroagent.data.datastore.SettingsStore
import me.rerere.zeroagent.data.model.Conversation

private val primaryAgentChatLock = Mutex()

/** Bind a single conversation while preserving the most recent real chat from earlier versions. */
internal suspend fun ConversationRepository.ensurePrimaryAgentChat(
    store: SettingsStore,
    agentId: Uuid,
): Conversation = primaryAgentChatLock.withLock {
    val profile = store.settingsFlow.first().assistants.firstOrNull { it.id == agentId }
        ?: error("Agent no longer exists")
    val existing = profile.primaryConversationId?.let { getConversationSummary(it) }
        ?.takeIf { it.assistantId == agentId }
    if (existing != null) return@withLock existing

    val previous = observePrimaryConversation(agentId, preferredId = null).first()
    val conversation = previous ?: Conversation.ofId(profile.primaryConversationId ?: agentId, agentId)
    if (previous == null) insertConversation(conversation)
    store.update { current ->
        current.copy(assistants = current.assistants.map { agent ->
            if (agent.id == agentId) agent.copy(primaryConversationId = conversation.id) else agent
        })
    }
    conversation
}
