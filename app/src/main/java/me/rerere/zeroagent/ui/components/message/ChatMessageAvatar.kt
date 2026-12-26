package me.rerere.zeroagent.ui.components.message

import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Modifier
import me.rerere.ai.ui.UIMessage
import me.rerere.zeroagent.data.model.Assistant
import me.rerere.zeroagent.data.model.Avatar
import me.rerere.zeroagent.ui.components.ui.AgentAvatarContent

@Composable
internal fun ConversationParticipantAvatar(name: String, avatar: Avatar, modifier: Modifier = Modifier) {
    AgentAvatarContent(name, avatar, modifier.semantics { if (name.isNotBlank()) contentDescription = name })
}

internal fun UIMessage.conversationParticipant(assistants: List<Assistant>, roomAgent: Assistant?): Assistant? =
    if (authorAgentId == null) roomAgent else assistants.firstOrNull { it.id == authorAgentId }
