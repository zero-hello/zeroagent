package me.rerere.zeroagent.service

import kotlinx.serialization.json.Json
import me.rerere.ai.core.MessageRole
import me.rerere.ai.ui.AgentTaskCheckpoint
import me.rerere.ai.ui.AgentTaskPhase
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessagePart
import me.rerere.zeroagent.data.model.Conversation
import org.junit.Assert.*
import org.junit.Test
import kotlin.uuid.Uuid

class AgentTaskLifecycleTest {
    @Test
    fun `executing task restores as interrupted without changing its identity`() {
        val user = UIMessage(role = MessageRole.USER, parts = listOf(UIMessagePart.Text("Read the page")))
        val checkpoint = AgentTaskCheckpoint(phase = AgentTaskPhase.EXECUTING, actionId = "click-1")
        val conversation = Conversation.ofId(Uuid.random(), Uuid.random()).updateCurrentMessages(listOf(user))
            .withAgentTaskCheckpoint(user.id) { checkpoint }
        val stored = Json.decodeFromString<Conversation>(Json.encodeToString(conversation))
        assertEquals(checkpoint, stored.currentMessages.single().agentTaskCheckpoint)
        assertEquals(
            checkpoint.copy(phase = AgentTaskPhase.INTERRUPTED_RECOVERABLE, failureCode = "interrupted_unknown_outcome"),
            stored.restoreAgentTasks().currentMessages.single().agentTaskCheckpoint,
        )
    }
}
