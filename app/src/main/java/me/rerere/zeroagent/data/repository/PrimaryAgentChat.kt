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
    deferEmptyInsert: Boolean = false,
): Conversation = primaryAgentChatLock.withLock {
    val profile = store.settingsFlowRaw.first().assistants.firstOrNull { it.id == agentId }
        ?: error("Agent no longer exists")
    val existing = profile.primaryConversationId?.let { getConversationSummary(it) }
        ?.takeIf { it.assistantId == agentId }
    if (existing != null) return@withLock existing

    val previous = observePrimaryConversation(agentId, preferredId = null).first()
    // A stale binding can point at a trashed conversation or one saved under a different Agent.
    // Never replace it or attempt a second INSERT using that primary key.
    val requested = profile.primaryConversationId ?: agentId
    val conversation = previous ?: Conversation.ofId(
        if (existsConversationById(requested)) Uuid.random() else requested, agentId,
        newConversation = deferEmptyInsert,
    )
    if (previous == null && !deferEmptyInsert) {
        // A fresh row has no message nodes to index. The first message updates FTS when it is saved.
        insertConversation(conversation, updateSearchIndex = false)
    }
    store.update { current ->
        current.copy(assistants = current.assistants.map { agent ->
            if (agent.id == agentId) agent.copy(primaryConversationId = conversation.id) else agent
        })
    }
    conversation
}
