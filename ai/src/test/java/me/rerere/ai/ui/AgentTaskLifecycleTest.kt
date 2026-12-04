package me.rerere.ai.ui

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import me.rerere.ai.util.HttpException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentTaskLifecycleTest {
    private fun tool(id: String, name: String = "browser_click", outcome: String? = null) = UIMessagePart.Tool(
        toolCallId = id,
        toolName = name,
        input = "{}",
        output = outcome?.let { listOf(UIMessagePart.Text(it)) }.orEmpty(),
        executionStartedAt = 10L,
    )

    @Test
    fun `failed observation preserves last successful action and observation`() {
        val snapshot = AgentTaskCheckpoint().updateFromTools(
            listOf(tool("a", "browser_observe", """{"title":"Browser"}""")), "ASK",
        )
        val failed = snapshot.updateFromTools(
            listOf(tool("b", "browser_observe", """{"error":"browser_page_timeout","detail":"private value"}""")), "ASK",
        )
        assertEquals("a", failed.observationId)
        assertEquals("a", failed.lastCompletedActionId)
        assertEquals("b", failed.actionId)
        assertEquals("browser_page_timeout", failed.failureCode)
        assertEquals(AgentTaskPhase.FAILED, failed.finish(null).phase)
        assertFalse(Json.encodeToString(failed).contains("private value"))
    }

    @Test
    fun `completed sibling is saved before the next action starts and survives process death`() {
        val done = tool("a", outcome = "done")
        val current = tool("b")
        val task = AgentTaskCheckpoint().updateFromTools(listOf(done, current), "FULL")
        assertEquals("a", task.lastCompletedActionId)
        assertEquals("b", task.actionId)
        assertEquals(AgentTaskPhase.EXECUTING, task.phase)
        val saved = Json.decodeFromString<AgentTaskCheckpoint>(Json.encodeToString(task))
        val restored = saved.restoreAfterProcessDeath()
        assertEquals(task.taskId, restored.taskId)
        assertEquals(AgentTaskPhase.INTERRUPTED_RECOVERABLE, restored.phase)
        assertEquals("interrupted_unknown_outcome", restored.failureCode)
        assertEquals(restored, task.finish(CancellationException()))
    }

    @Test
    fun `pending approval and user question survive clean stream completion`() {
        val call = tool("call").copy(executionStartedAt = null, approvalState = ToolApprovalState.Pending)
        val approval = AgentTaskCheckpoint().updateFromTools(listOf(call), "ASK")
        val question = approval.updateFromTools(listOf(call.copy(toolName = "ask_user")), "ASK")
        assertEquals(AgentTaskPhase.WAITING_PERMISSION, approval.phase)
        assertEquals(AgentTaskPhase.WAITING_USER, question.phase)
        assertEquals(approval, approval.finish(null))
        assertEquals(question, question.restoreAfterProcessDeath())
    }

    @Test
    fun `rejected signature leaves a recoverable task without inventing a completed action`() {
        val rejection = HttpException("Missing thought signature", statusCode = 400, errorCode = "INVALID_THOUGHT_SIGNATURE")
        val failure = IllegalStateException("Provider rejected history", rejection)
        val task = AgentTaskCheckpoint(phase = AgentTaskPhase.OBSERVING, actionId = "observe-1").finish(failure)
        assertTrue(isRejectedGeminiToolHistory(failure))
        assertEquals(REJECTED_GEMINI_HISTORY, task.failureCode)
        assertEquals(AgentTaskPhase.INTERRUPTED_RECOVERABLE, task.phase)
        assertEquals("observe-1", task.actionId)
        assertNull(task.lastCompletedActionId)
    }
}
