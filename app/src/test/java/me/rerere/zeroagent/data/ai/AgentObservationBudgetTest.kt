package me.rerere.zeroagent.data.ai

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import me.rerere.ai.core.MessageRole
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessagePart
import me.rerere.zeroagent.data.ai.transformers.compactBrowserObservations
import org.junit.Assert.*
import org.junit.Test

class AgentObservationBudgetTest {
    private fun observation(step: Int, page: String = "/product"): UIMessagePart.Tool = UIMessagePart.Tool(
        toolCallId = "step-$step", toolName = "browser_observe", input = "{}",
        output = listOf(UIMessagePart.Text(
            """{"url":"https://example.test$page","title":"Product","summary":"Item $page","elements":[{"element_id":"$step-1","text":"Details"}]}"""
        )),
    )

    @Test
    fun `same DOM ignores fresh element handles but keeps newest DOM and original call IDs`() {
        val initial = UIMessage(role = MessageRole.ASSISTANT, parts = listOf(observation(1), observation(2)))
        val compacted = compactBrowserObservations(listOf(initial), 32_768).single()
        assertEquals(initial.getTools().last(), compacted.getTools().last())
        val older = compacted.getTools().first()
        assertEquals("step-1", older.toolCallId)
        val result = Json.parseToJsonElement((older.output.single() as UIMessagePart.Text).text).jsonObject
        assertEquals("\"step-2\"", result["unchanged_from_newer_observation"].toString())
        assertFalse(result.containsKey("elements"))
        assertTrue((initial.getTools().first().output.single() as UIMessagePart.Text).text.contains("element_id"))
    }

    @Test
    fun `twenty distinct browser steps preserve sequence and keep only four full observations`() {
        val initial = UIMessage(role = MessageRole.ASSISTANT, parts = (1..20).map { observation(it, "/product/$it") })
        val compacted = compactBrowserObservations(listOf(initial), 65_536).single()
        assertEquals(initial.getTools().map { it.toolCallId }, compacted.getTools().map { it.toolCallId })
        assertEquals(initial.getTools().takeLast(4), compacted.getTools().takeLast(4))
        assertEquals(4, compacted.getTools().count { (it.output.single() as UIMessagePart.Text).text.contains("element_id") })
        assertTrue((compacted.getTools().first().output.single() as UIMessagePart.Text).text.contains("/product/1"))
    }
    @Test
    fun `large latest DOM and one hundred steps remain bounded without dropping call IDs`() {
        val all = (1..100).map { step ->
            val elements = (1..60).joinToString(",") { index ->
                """{"element_id":"$step-$index","text":"${"商品詳細規格".repeat(16)}"}"""
            }
            observation(step).copy(output = listOf(UIMessagePart.Text(
                """{"url":"https://example.test/item/$step","summary":"${"購物商品".repeat(550)}","elements":[$elements]}"""
            )))
        }
        val message = UIMessage(role = MessageRole.ASSISTANT, parts = all)
        val compacted = compactBrowserObservations(listOf(message), 8_192).single().getTools()
        val output = compacted.map { (it.output.single() as UIMessagePart.Text).text }
        assertEquals(all.map { it.toolCallId }, compacted.map { it.toolCallId })
        assertTrue(ContextCompactionPlanner.estimateTokens(output.last()) <= 1_024)
        assertTrue(output.last().contains("100-1"))
        assertTrue(output.last().contains("elements_truncated"))
        assertTrue(output.first().contains("observation_archived"))
        assertTrue(output.sumOf(ContextCompactionPlanner::estimateTokens) < 4_000)
    }

    @Test
    fun `identical images do not consume the two most recent distinct screenshot slots`() {
        fun snapshot(step: Int, hash: String) = UIMessagePart.Tool(
            toolCallId = "image-$step", toolName = "browser_screenshot", input = "{}",
            output = listOf(UIMessagePart.Image("file:///fixture-$step.png"), UIMessagePart.Text("""{"frame_sha256":"$hash"}""")),
        )
        val initial = UIMessage(role = MessageRole.ASSISTANT, parts = listOf(
            snapshot(1, "first"), snapshot(2, "second"), snapshot(3, "second"),
        ))
        val compacted = compactBrowserObservations(listOf(initial), 32_768).single().getTools()
        assertEquals(listOf(true, false, true), compacted.map { tool -> tool.output.any { it is UIMessagePart.Image } })
        assertTrue(initial.getTools().all { tool -> tool.output.any { it is UIMessagePart.Image } })
    }
}
