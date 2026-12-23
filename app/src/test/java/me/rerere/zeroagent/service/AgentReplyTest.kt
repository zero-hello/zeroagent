package me.rerere.zeroagent.service

import kotlin.uuid.Uuid
import kotlinx.serialization.json.Json
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessagePart
import me.rerere.zeroagent.data.model.Conversation
import me.rerere.zeroagent.data.model.MessageNode
import org.junit.Assert.*
import org.junit.Test

class AgentReplyTest {
    private val user = UIMessage.user("問題")
    private val room = Conversation(assistantId = Uuid.random(), messageNodes = listOf(node(user)))
    private val accepted = mutableListOf<Uuid>()
    private val receipt = ReplyReceipt(user.id) { accepted.add(it) }
    private fun node(m: UIMessage) = MessageNode(messages = listOf(m))
    private fun read(m: UIMessage) = (room.messageNodes + node(m)).readUserId()

    @Test fun sendingAndUnrelatedRequestsDoNotEnterReply() {
        assertSame(room, room.withWaitingReply(null))
        assertNull(room.messageNodes.readUserId())
        assertNull(read(receipt.applyTo(UIMessage.assistant("old"))))
        ReplyReceipt(null) { accepted.add(it) }.accept()
        assertTrue(accepted.isEmpty())
    }

    @Test fun retryKeepsOneAgentAndOneKey() {
        receipt.accept()
        receipt.accept()
        assertEquals(listOf(user.id), accepted)
        val turn = AgentReply(user.id, room.assistantId, "Zero", Uuid.random())
        val pending = room.withWaitingReply(turn).messageNodes.last()
        assertEquals(room.assistantId, pending.currentMessage.authorAgentId)
        assertTrue(pending.currentMessage.isSynthetic)
        assertNull(read(pending.currentMessage))
        val response = node(receipt.applyTo(UIMessage.assistant("A")))
        assertEquals(replyItemKey(user, pending.currentMessage, pending.id), replyItemKey(user, response.currentMessage, response.id))
        val final = room.copy(messageNodes = room.messageNodes + response)
        assertSame(final, final.withWaitingReply(turn))
        assertEquals(1, room.messageNodes.size)
    }

    @Test fun toolEventsAndWhitespaceCannotMarkRead() {
        receipt.accept()
        val empty = UIMessage.assistant(" \n ")
        assertNull(read(receipt.applyTo(empty)))
        assertNull(read(receipt.applyTo(empty.copy(parts = listOf(UIMessagePart.Reasoning(" "))))))
        assertNull(read(receipt.applyTo(empty.copy(parts = listOf(UIMessagePart.Tool("key", "clock", "{}"))))))
        assertNull(read(receipt.applyTo(empty.copy(isSynthetic = true, parts = listOf(UIMessagePart.Text("x"))))))
    }

    @Test fun firstTextSurvivesStreamingAndPersistence() {
        receipt.accept()
        val first = UIMessage.assistant("好")
        assertEquals(user.id, read(receipt.applyTo(first)))
        val final = receipt.applyTo(first.copy(parts = listOf(UIMessagePart.Text("好的"))))
        val wire = Json.encodeToString(UIMessage.serializer(), final)
        assertEquals(user.id, read(Json.decodeFromString(UIMessage.serializer(), wire)))
        assertNull(read(UIMessage.assistant("legacy")))
    }

    @Test fun firstReasoningTokenIsEnough() {
        receipt.accept()
        val thinking = UIMessage.assistant("").copy(parts = listOf(UIMessagePart.Reasoning("推")))
        assertEquals(user.id, read(receipt.applyTo(thinking)))
    }

    @Test fun failedOrCancelledBeforeTokenRemainsUnread() {
        val waiting = AgentReply(user.id, null, null, Uuid.random())
        for (stop in listOf(java.io.IOException(), java.net.SocketTimeoutException(), java.util.concurrent.CancellationException())) {
            var active: AgentReply? = null
            val gate = ReplyReceipt(user.id) { active = waiting }
            try {
                gate.accept()
                assertEquals(2, room.withWaitingReply(active).messageNodes.size)
                throw stop
            } catch (e: Exception) {
                assertSame(stop, e)
            } finally { active = null }
            assertSame(room, room.withWaitingReply(active))
            assertNull(read(gate.applyTo(UIMessage.assistant(""))))
        }
    }

    @Test fun interruptedTurnCannotClaimTheNextUserOrReplayOldTokens() {
        receipt.accept()
        val old = UIMessage.assistant("previous")
        assertNull(read(receipt.applyTo(old, old)))
        val toolOnly = old.copy(parts = old.parts + UIMessagePart.Tool("job", "time", "{}"))
        assertNull(read(receipt.applyTo(toolOnly, old)))
        val late = receipt.applyTo(old)
        val next = room.copy(messageNodes = room.messageNodes + node(UIMessage.user("插話")))
        assertNull((next.messageNodes + node(late)).readUserId())
        assertSame(next, next.withWaitingReply(AgentReply(user.id, null, null, Uuid.random())))
    }
}
