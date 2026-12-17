package me.rerere.zeroagent.data.datastore

import kotlin.uuid.Uuid
import me.rerere.zeroagent.data.model.Assistant
import me.rerere.zeroagent.data.model.Avatar
import me.rerere.zeroagent.service.FIRST_PRIMARY_NAMING_PROMPT
import me.rerere.zeroagent.service.buildIcebreakerPrompt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InitialAgentProfileTest {
    @Test fun `first onboarding promotes the built-in profile once`() {
        val initial = Settings(assistants = emptyList()).prepareInitialAgent()
        val primary = initial.assistants.single(Assistant::isChatAgent)
        assertEquals(initial.primaryChatAgentId, primary.id)
        assertEquals(DEFAULT_ASSISTANT_ID, primary.id)
        assertEquals("ZeroAgent", primary.name)
        assertTrue(primary.avatar == Avatar.Dummy)
        assertTrue(primary.icebreakerPending)
        assertTrue(primary.systemPrompt.contains(FIRST_PRIMARY_NAMING_PROMPT))
        assertEquals(initial, initial.prepareInitialAgent())
    }

    @Test fun `returning profiles preserve name and persistent thread`() {
        val thread = Uuid.random()
        val original = DEFAULT_ASSISTANTS.first().copy(name = "小零", primaryConversationId = thread)
        val updated = Settings(assistants = listOf(original)).prepareInitialAgent().assistants.single()
        assertEquals(thread, updated.primaryConversationId)
        assertEquals("小零", updated.name)
        assertFalse(updated.icebreakerPending)
    }

    @Test fun `first greeting invites naming and keeps the decision with the model`() {
        val request = buildIcebreakerPrompt("ZeroAgent", "gentle", "Zero", "zh-TW", 18, firstPrimary = true)
        assertTrue(!request.contains("Gmail") && !request.contains("Google Calendar"))
        assertTrue(request.contains("ask what name"))
        assertTrue(FIRST_PRIMARY_NAMING_PROMPT.contains("update_agent_profile"))
        assertTrue(FIRST_PRIMARY_NAMING_PROMPT.contains("keep your current name"))
    }
}
