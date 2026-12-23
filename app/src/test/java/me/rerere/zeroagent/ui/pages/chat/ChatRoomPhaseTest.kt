package me.rerere.zeroagent.ui.pages.chat

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import me.rerere.ai.ui.UIMessagePart
import me.rerere.zeroagent.data.chat.ChatProgressTool
import me.rerere.zeroagent.ui.components.message.MessagePartBlock
import me.rerere.zeroagent.service.buildIcebreakerPrompt
import me.rerere.zeroagent.ui.components.message.groupMessageParts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChatRoomPhaseTest {
    @Test fun greetingUsesTheProfilesLanguageAndLocalTime() {
        val prompt = buildIcebreakerPrompt("研究助理", "用一小段話", "Zero", "zh-TW", 16)
        listOf("研究助理", "用一小段話", "Zero", "zh-TW", "16").forEach {
            org.junit.Assert.assertTrue(prompt.contains(it))
        }
    }
    @Test fun workAndReplyFollowExecution() {
        val tool = UIMessagePart.Tool("call-read", "web_fetch", "{}", executionStartedAt = 1)
        assertEquals(ChatRoomPhase.IDLE, chatRoomPhase(false, listOf(tool), true))
        assertEquals(ChatRoomPhase.SENDING, chatRoomPhase(true, emptyList(), false))
        assertEquals(ChatRoomPhase.REPLYING, chatRoomPhase(true, emptyList(), true))
        assertEquals(ChatRoomPhase.WORKING, chatRoomPhase(true, listOf(tool), true))
        assertEquals(ChatRoomPhase.REPLYING, chatRoomPhase(true, listOf(tool.copy(output = listOf(UIMessagePart.Text("done")))), true))
    }

    @Test fun successfulProgressRendersInOrderAsChatContent() = runBlocking {
        val input = buildJsonObject { put("content", "找到兩個結果，正在比較。") }
        val update = UIMessagePart.Tool("call-progress", ChatProgressTool.NAME, input.toString(), ChatProgressTool.tool.execute(input))
        val work = UIMessagePart.Tool("call-read", "web_fetch", "{}", executionStartedAt = 1)
        val blocks = listOf(update, work).groupMessageParts()
        assertEquals(UIMessagePart.Text("找到兩個結果，正在比較。"), (blocks.first() as MessagePartBlock.ContentBlock).part)
        assertEquals(ChatRoomPhase.WORKING, chatRoomPhase(true, listOf(update, work), true))
    }

    @Test fun invalidOrUnexecutedProgressDoesNotCreateAnUpdate() = runBlocking {
        val input = buildJsonObject { put("content", 42) }
        val tool = UIMessagePart.Tool("call-progress", ChatProgressTool.NAME, input.toString())
        assertNull(ChatProgressTool.displayText(tool))
        assertNull(ChatProgressTool.displayText(tool.copy(output = ChatProgressTool.tool.execute(input))))
    }
}
