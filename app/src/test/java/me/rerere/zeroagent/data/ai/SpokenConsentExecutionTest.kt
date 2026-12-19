package me.rerere.zeroagent.data.ai

import android.os.SystemClock
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import me.rerere.ai.core.MessageRole
import me.rerere.ai.ui.ToolApprovalState
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessagePart
import me.rerere.zeroagent.data.ai.tools.ConversationToolApproval
import me.rerere.zeroagent.data.ai.tools.SpokenConsent
import me.rerere.zeroagent.data.ai.tools.chatApprovalQuestion
import me.rerere.zeroagent.data.chat.ChatExtras
import me.rerere.zeroagent.data.model.Assistant
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.uuid.Uuid

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class, sdk = [35])
class SpokenConsentExecutionTest {
    @Test
    fun yesExecutesExactlyTheProposedToolOnceAndOnlyInTheOriginatingConversation() = runBlocking {
        val chat = Uuid.random()
        val other = Uuid.random()
        val assistant = Assistant()
        val consent = SpokenConsent(chat)
        val input = """{"theme":"default"}"""
        val request = UIMessagePart.Tool("proposal", "set_chat_theme", input)
        fun gate(id: Uuid, confirmation: SpokenConsent.Confirmation? = null) = ConversationToolApproval(
            conversationId = id,
            needsApproval = { false }, isToolAutoApproved = { true },
            canReview = { false }, review = { error("Unexpected review") },
            confirmedCall = { actualChat, candidate, claim ->
                confirmation?.matches(actualChat, assistant.id, candidate, claim = claim) == true
            },
        )
        val pending = gate(chat).resolve(request)
        assertEquals(ToolApprovalState.Pending, pending.approvalState)
        val question = checkNotNull(chatApprovalQuestion(listOf(pending)))
        val offer = UIMessage(role = MessageRole.ASSISTANT, parts = listOf(pending, question))
        val reply = UIMessage(role = MessageRole.USER, parts = listOf(UIMessagePart.Text("yes")))
        consent.offer(offer, assistant.id)
        assertNull(SpokenConsent(other).take())
        val confirmation = checkNotNull(consent.take()?.confirm(offer, assistant.id, reply.parts))
        val call = confirmation.tool
        assertNotEquals(request.toolCallId, call.toolCallId)
        assertEquals(request.toolName, call.toolName)
        assertEquals(input, call.input)
        assertTrue(gate(other, confirmation).recheck(call).approvalState is ToolApprovalState.Denied)
        val invoked = mutableListOf<String>()
        val executor = GenerationToolExecutor({ error("Unexpected spill") }, Json, object : GenerationPlatformEffects {
            override fun onTurnStart() = Unit
            override fun onTurnComplete(owner: Any) = Unit
            override fun onToolExecution(name: String, owner: Any, onPause: () -> Unit) = Unit
        })
        val context = RuntimeEnvironment.getApplication()
        ChatExtras.setTheme(context, chat, "ocean")
        ChatExtras.setTheme(context, other, "spring")
        val realTool = ChatExtras.themeTool(context, chat)
        val tool = realTool.copy(execute = { args ->
            invoked += args.toString()
            realTool.execute(args)
        })
        val approval = gate(chat, confirmation)
        val continuation = UIMessage(role = MessageRole.ASSISTANT, parts = listOf(call))
        val batch = executor.execute(
            resolvedTools = listOf(approval.resolve(call)), initialMessages = listOf(offer, reply, continuation),
            toolsInternal = listOf(tool), approval = approval, assistant = assistant, conversationId = chat,
            turnStartMs = SystemClock.elapsedRealtime(), initialLoopGuardTripCount = 0, runControl = AgentRunControl(),
            onToolStarted = { assertNotNull(it.last().getTools().single().executionStartedAt) },
        )
        assertEquals(listOf(input), invoked)
        assertEquals("default", ChatExtras.theme(context, chat))
        assertEquals("spring", ChatExtras.theme(context, other))
        assertEquals(listOf(UIMessagePart.Text("Chat theme updated to default")), batch.executedTools.single().output)
        assertTrue(gate(chat, confirmation).recheck(call).approvalState is ToolApprovalState.Denied)
    }
}
