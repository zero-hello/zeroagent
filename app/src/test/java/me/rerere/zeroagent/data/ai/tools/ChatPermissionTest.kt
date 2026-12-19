package me.rerere.zeroagent.data.ai.tools

import kotlinx.coroutines.runBlocking
import me.rerere.ai.core.MessageRole
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.ToolApprovalState
import me.rerere.ai.ui.UIMessagePart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.uuid.Uuid

class ChatPermissionTest {
    private fun tool(name: String = "launch_app", account: String = "com.example.first") =
        UIMessagePart.Tool("original", name, """{"package_name":"$account"}""")

    @Test
    fun spokenProposalBecomesPlainHistoryWithoutHidingRealToolResults() {
        val pending = tool().copy(approvalState = ToolApprovalState.Pending)
        val question = checkNotNull(chatApprovalQuestion(listOf(pending)))
        val result = tool("read_file").copy(output = listOf(UIMessagePart.Text("error")))
        val interactive = tool("ask_user").copy(approvalState = ToolApprovalState.Pending)
        val message = UIMessage(role = MessageRole.ASSISTANT, parts = listOf(result, pending, interactive, question))
        assertEquals(listOf(result, interactive, question), message.archiveSpokenProposal().parts)
        val unrelated = message.copy(parts = listOf(pending))
        assertEquals(unrelated, unrelated.archiveSpokenProposal())
    }

    @Test
    fun deletionAlwaysNeedsSpokenConsent() = runBlocking {
        val id = Uuid.random()
        val gate = ConversationToolApproval(id, { true }, { false }, { false }, { error("unexpected review") })
        for (name in listOf("update_agent_profile", "save_agent_memory")) {
            assertEquals(ToolApprovalState.Auto, gate.resolve(tool(name)).approvalState)
        }
        assertEquals(ToolApprovalState.Pending, gate.resolve(tool("delete_agent_memory")).approvalState)
        assertEquals(ToolApprovalState.Pending, gate.resolve(tool("create_agent_automation")).approvalState)
    }

    @Test
    fun exactConfirmationIsOneShotAndNeverRecoveredFromMetadata() = runBlocking {
        val id = Uuid.random()
        val agent = Uuid.random()
        val consent = SpokenConsent(id)
        val gate = ConversationToolApproval(id, { true }, { false }, { false }, { error("unexpected review") })
        val pending = gate.resolve(tool("delete_file").copy(input = """{"path":"/sandbox/test.txt"}"""))
        val question = checkNotNull(chatApprovalQuestion(listOf(pending)))
        assertTrue("/sandbox/test.txt" in question.text)
        val message = UIMessage(role = MessageRole.ASSISTANT, parts = listOf(pending, question))
        val yes = listOf(UIMessagePart.Text("可以！"))
        consent.offer(message, agent)
        val proposal = checkNotNull(consent.take())
        val approved = checkNotNull(proposal.confirm(message, agent, yes))
        assertNull(consent.take())
        assertNull(proposal.confirm(message, agent, yes))
        assertFalse(approved.matches(Uuid.random(), agent, approved.tool))
        assertFalse(approved.matches(id, Uuid.random(), approved.tool))
        assertFalse(approved.matches(id, agent, approved.tool.copy(input = "{}")))
        assertFalse(approved.matches(id, agent, approved.tool, setOf(approved.tool.toolName)))
        assertTrue(gate.recheck(approved.tool).approvalState is ToolApprovalState.Denied)
        val live = ConversationToolApproval(id, { true }, { false }, { false }, { error("unexpected review") },
            confirmedCall = { chat, call, claim -> approved.matches(chat, agent, call, claim = claim) })
        assertEquals(ToolApprovalState.Approved, live.resolve(approved.tool).approvalState)
        assertEquals(ToolApprovalState.Approved, live.recheck(approved.tool).approvalState)
        assertTrue(live.recheck(approved.tool).approvalState is ToolApprovalState.Denied)
        consent.offer(message, agent)
        assertNull(consent.take()?.confirm(message, agent, listOf(UIMessagePart.Text("不要"))))
        consent.offer(message, agent)
        assertNull(consent.take()?.confirm(message.copy(id = Uuid.random()), agent, yes))
        consent.offer(message, agent)
        assertNull(consent.take()?.confirm(message, agent, yes + UIMessagePart.Text("其他資料")))
        assertNull(chatApprovalQuestion(listOf(pending.copy(toolName = "ask_user"))))
    }

    @Test
    fun `explicit consent phrases are accepted and negative or quoted examples are not`() {
        listOf("好", "可以！", "行", "沒問題", "確認執行")
            .forEach { assertTrue(isChatApprovalReply(it)) }
        listOf("不好", "不可以", "可以不要嗎", "『可以』", "他說可以", "可以先不要", "")
            .forEach { assertFalse(isChatApprovalReply(it)) }
    }

    @Test
    fun `external permission cannot be acquired in a headless conversation`() = runBlocking {
        val gate = ConversationToolApproval(null, { false }, { true }, { true }, { error("unexpected review") },
        )
        assertTrue(gate.resolve(tool()).approvalState is ToolApprovalState.Denied)
    }
}
