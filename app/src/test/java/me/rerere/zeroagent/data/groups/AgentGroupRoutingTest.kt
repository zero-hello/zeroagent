package me.rerere.zeroagent.data.groups

import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessagePart
import me.rerere.zeroagent.data.model.Conversation
import me.rerere.zeroagent.data.model.toMessageNode
import me.rerere.zeroagent.ui.pages.chat.sharedChatFiles
import me.rerere.zeroagent.utils.JsonInstant
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.uuid.Uuid

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class, sdk = [35])
class AgentGroupRoutingTest {
    @Test fun modesPreserveMemberOrderAndLegacyRooms() {
        val a = GroupSpeaker(Uuid.random(), "甲")
        val b = GroupSpeaker(Uuid.random(), "乙")
        val members = listOf(a, b, a)
        assertEquals(listOf(a, b, a), AgentGroupRouting.plan(GroupMode.DISPATCH, "@乙", members))
        assertEquals(listOf(a, b), AgentGroupRouting.plan(GroupMode.CONSULT, "@乙", members))
        assertEquals(listOf(b), AgentGroupRouting.plan(GroupMode.RELAY, "@乙", members))
        val legacy = JsonInstant.decodeFromString<AgentGroup>("""{"name":"群組","memberIds":["${a.id}","${b.id}"]}""")
        assertEquals(GroupMode.RELAY, legacy.mode)
        for (mode in GroupMode.entries) {
            val room = legacy.copy(mode = mode)
            assertEquals(room, JsonInstant.decodeFromString<AgentGroup>(JsonInstant.encodeToString(room)))
        }
    }

    @Test fun `an explicit or directly named member replies alone`() {
        val first = GroupSpeaker(Uuid.random(), "6767")
        val second = GroupSpeaker(Uuid.random(), "小白")
        val members = listOf(first, second)
        assertEquals(listOf(first), AgentGroupRouting.selectSpeakers("@6767 幫我查信", members))
        assertEquals(listOf(first), AgentGroupRouting.selectSpeakers("6767你去看一下信箱", members))
        assertEquals(listOf(second), AgentGroupRouting.selectSpeakers("小白幫我確認", members))
    }

    @Test fun `open collaboration prefers relevant members and caps relay`() {
        val members = (1..7).map { GroupSpeaker(Uuid.random(), "隊友$it", if (it == 7) "管理行事曆" else "") }
        val selected = AgentGroupRouting.selectSpeakers("你們分工排一下行事曆", members)
        assertEquals(4, selected.size)
        assertEquals(members.last(), selected.first())
        assertEquals(4, AgentGroupRouting.selectSpeakers("大家早安", members).size)
    }

    @Test fun `author and shared files survive conversation JSON round trip`() {
        val author = Uuid.random()
        val image = UIMessagePart.Image("file:///uploads/team.png")
        val pdf = UIMessagePart.Document("file:///uploads/report.pdf", "報告.pdf", "application/pdf")
        val user = UIMessage.user("").copy(parts = listOf(image, pdf))
        val reply = UIMessage.assistant("完成").copy(authorAgentId = author, authorAgentName = "小白", parts = listOf(image))
        val conversation = Conversation(assistantId = Uuid.random(), messageNodes = listOf(user.toMessageNode(), reply.toMessageNode()))
        val restored = JsonInstant.decodeFromString<Conversation>(JsonInstant.encodeToString(conversation))
        assertEquals(author, restored.currentMessages.last().authorAgentId)
        assertEquals(listOf(pdf.url, image.url), restored.sharedChatFiles().map { it.url })
    }
}
