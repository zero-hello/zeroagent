package me.rerere.zeroagent.service

import kotlinx.serialization.json.Json
import me.rerere.ai.core.MessageRole
import me.rerere.ai.ui.AgentTaskCheckpoint
import me.rerere.ai.ui.AgentTaskPhase
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessagePart
import me.rerere.ai.ui.ToolApprovalState
import me.rerere.zeroagent.data.model.MessageNode
import me.rerere.zeroagent.data.model.Conversation
import org.junit.Assert.*
import org.junit.Test
import kotlin.uuid.Uuid

class AgentTaskLifecycleTest {
    @Test fun aLateSuggestionCannotReplaceOrAnnotateTheNextTurn() {
        val reply = UIMessage.assistant("第一輪")
        val first = Conversation.ofId(Uuid.random()).updateCurrentMessages(listOf(reply))
        val live = first.updateCurrentMessages(listOf(reply, UIMessage.user("插話")))
        val suggestions = listOf("下一題")
        assertSame(live, live.withSuggestionsFor(reply.id, suggestions))
        assertEquals(suggestions, first.withSuggestionsFor(reply.id, suggestions).chatSuggestions)
    }

    @Test fun restoredHistoryRepairsBadSelectionAndRejectsStaleApprovalWithoutLosingText() {
        val pending = UIMessagePart.Tool("one", "delete_file", "{}", approvalState = ToolApprovalState.Pending)
        val approved = pending.copy(toolCallId = "two", approvalState = ToolApprovalState.Approved)
        val question = pending.copy(toolName = "ask_user", toolCallId = "three")
        val done = approved.copy(toolCallId = "four", output = listOf(UIMessagePart.Text("ok")))
        val text = UIMessagePart.Text("已有回覆")
        val message = UIMessage(role = MessageRole.ASSISTANT, parts = listOf(text, pending, approved, question, done))
        val recovered = Conversation.ofId(Uuid.random(), messages = listOf(
            MessageNode(messages = emptyList()), MessageNode(messages = listOf(message), selectIndex = 9),
        )).restoreAgentTasks()
        val current = recovered.currentMessages.single()
        assertEquals(text, current.parts.first())
        assertTrue(current.getTools().take(2).all { it.isExecuted && it.approvalState is ToolApprovalState.Denied })
        assertEquals(listOf(question, done), current.getTools().drop(2))
        assertEquals(recovered, recovered.restoreAgentTasks())
    }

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
