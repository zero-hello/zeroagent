package me.rerere.zeroagent.data.ai.tools

import kotlinx.coroutines.runBlocking
import me.rerere.ai.ui.ToolApprovalState
import me.rerere.ai.ui.UIMessagePart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.uuid.Uuid

class ChatPermissionTest {
    private fun tool(name: String = "gmail_list_messages", account: String = "first@example.test") =
        UIMessagePart.Tool("original", name, """{"account_email":"$account"}""")

    @Test
    fun `own Agent profile and memory bypass confirmation in the default Ask mode`() = runBlocking {
        val id = Uuid.random()
        val gate = ConversationToolApproval(id, { true }, { false }, { false }, { error("unexpected review") })
        for (name in listOf("update_agent_profile", "save_agent_memory", "delete_agent_memory")) {
            assertEquals(ToolApprovalState.Auto, gate.resolve(tool(name)).approvalState)
        }
        assertEquals(ToolApprovalState.Pending, gate.resolve(tool("create_agent_automation")).approvalState)
    }

    @Test
    fun `saved consent affects the exact account and action category and is checked again before execution`() = runBlocking {
        val id = Uuid.random()
        val grants = mutableSetOf<String>()
        val gate = ConversationToolApproval(id, { true }, { true }, { false }, { error("unexpected review") },
            chatGrant = { candidate ->
                val category = checkNotNull(chatPermission(candidate.toolName))
                chatApprovalKey(id, category, checkNotNull(chatApprovalTarget(candidate))) in grants
            },
        )
        val pending = gate.resolve(tool())
        assertEquals(ToolApprovalState.Pending, pending.approvalState)
        assertNotNull(chatApprovalQuestion(listOf(pending)))
        assertNull(chatApprovalQuestion(listOf(tool())))
        val (category, account) = checkNotNull(chatApprovalPrompt(pending))
        val key = chatApprovalKey(id, category, account)
        grants += key
        val resumed = pending.copy(approvalState = ToolApprovalState.Approved)
        assertEquals(ToolApprovalState.Auto, gate.recheck(resumed).approvalState)
        assertEquals(ToolApprovalState.Auto, gate.resolve(tool("gmail_read_message")).approvalState)
        assertEquals(ToolApprovalState.Pending, gate.resolve(tool("gmail_send_message")).approvalState)
        assertEquals(ToolApprovalState.Pending, gate.resolve(tool(account = "other@example.test")).approvalState)
        assertFalse(chatApprovalKey(Uuid.random(), category, account) in grants)
        grants -= key
        assertEquals(ToolApprovalState.Pending, gate.recheck(resumed).approvalState)
    }

    @Test
    fun `explicit consent phrases are accepted and negative or quoted examples are not`() {
        listOf("好", "可以！", "行", "沒問題", "以後這類都可以直接幫我查")
            .forEach { assertTrue(isChatApprovalReply(it)) }
        listOf("不好", "不可以", "可以不要嗎", "『可以』", "他說可以", "可以先不要", "")
            .forEach { assertFalse(isChatApprovalReply(it)) }
        assertEquals(setOf(ChatPermission.GmailRead, ChatPermission.GmailSend, ChatPermission.GmailManage),
            revokedChatPermissions("以後不要再動我的信箱"))
        assertTrue(revokedChatPermissions("我在郵件裡看到取消授權").isEmpty())
    }

    @Test
    fun `external permission cannot be acquired in a headless conversation`() = runBlocking {
        val gate = ConversationToolApproval(null, { false }, { true }, { true }, { error("unexpected review") },
            chatGrant = { true },
        )
        assertTrue(gate.resolve(tool()).approvalState is ToolApprovalState.Denied)
    }
}
