package me.rerere.zeroagent.ui.components.message

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Modifier
import me.rerere.ai.ui.UIMessage
import me.rerere.zeroagent.data.model.Assistant
import me.rerere.zeroagent.data.model.Avatar
import me.rerere.zeroagent.ui.components.ui.ZeroFlowAvatar

@Composable
internal fun ConversationParticipantAvatar(name: String, avatar: Avatar, modifier: Modifier = Modifier) {
    if (avatar == Avatar.Dummy && name.isNotBlank()) {
        Surface(modifier.semantics { contentDescription = name }, shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer) {
            Box(contentAlignment = Alignment.Center) {
                Text(name.trim().first().uppercase(), style = MaterialTheme.typography.labelMedium)
            }
        }
    } else {
        ZeroFlowAvatar(name, avatar, modifier.semantics { if (name.isNotBlank()) contentDescription = name })
    }
}

internal fun UIMessage.conversationParticipant(assistants: List<Assistant>, roomAgent: Assistant?): Assistant? =
    if (authorAgentId == null) roomAgent else assistants.firstOrNull { it.id == authorAgentId }
