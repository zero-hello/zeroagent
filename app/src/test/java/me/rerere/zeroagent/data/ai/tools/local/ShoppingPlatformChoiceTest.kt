package me.rerere.zeroagent.data.ai.tools.local

import me.rerere.ai.ui.ToolApprovalState
import me.rerere.ai.ui.UIMessagePart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShoppingPlatformChoiceTest {
    private val discovery = UIMessagePart.Tool(
        toolCallId = "scan", toolName = SHOPPING_DISCOVERY_TOOL, input = "{}", executionStartedAt = 1,
        output = listOf(UIMessagePart.Text("""{"apps":[
            {"label":"蝦皮購物","package":"com.shopee.tw","has_launcher":true},
            {"label":"假的蝦皮購物","package":"invalid.example","has_launcher":true},
            {"label":"momo","package":"com.momo.mobile.shopping","has_launcher":false}
        ]}""")),
    )
    private val browser = UIMessagePart.Tool("browser", "open_url", "{}")
    private val shopee = UIMessagePart.Tool("shopee", "launch_app", """{"package_name":"com.shopee.tw"}""")
    private val momo = UIMessagePart.Tool("momo", "launch_app", """{"package_name":"com.momo.mobile.shopping"}""")
    private val choice = shoppingChoiceTool("call_choice", shoppingApps(listOf(discovery)), "去哪找？", "瀏覽器")

    @Test fun `only supported installed launcher entries from an executed scan become choices`() {
        assertEquals(listOf(ShoppingApp("蝦皮購物", "com.shopee.tw")), shoppingApps(listOf(discovery)))
        assertTrue(shoppingApps(listOf(discovery.copy(executionStartedAt = null))).isEmpty())
        assertTrue(shoppingApps(listOf(discovery.copy(toolName = "other"))).isEmpty())
        assertTrue(choice.input.contains("瀏覽器"))
        assertTrue(choice.isPending)
        assertTrue(choice.isShoppingPlatformChoice())
    }

    @Test fun `a pending choice blocks both browser and app launches even after tool approvals`() {
        assertNotNull(shoppingPlatformIssue(listOf(discovery), shopee))
        assertNotNull(shoppingPlatformIssue(listOf(discovery, choice), browser))
        assertNotNull(shoppingPlatformIssue(listOf(discovery, choice), shopee.copy(approvalState = ToolApprovalState.Approved)))
    }

    @Test fun `only the actual selected app or browser can open`() {
        assertNull(shoppingPlatformIssue(listOf(discovery, answer("蝦皮購物")), shopee))
        assertNotNull(shoppingPlatformIssue(listOf(discovery, answer("蝦皮購物")), momo))
        assertNotNull(shoppingPlatformIssue(listOf(discovery, answer("蝦皮購物")), browser))
        assertNull(shoppingPlatformIssue(listOf(discovery, answer("瀏覽器")), browser))
        assertNotNull(shoppingPlatformIssue(listOf(discovery, answer("瀏覽器")), shopee))
        assertNotNull(shoppingPlatformIssue(listOf(discovery, answer("unlisted")), shopee))
    }

    @Test fun `no discovered platform leaves browser fallback available`() {
        val empty = discovery.copy(output = listOf(UIMessagePart.Text("""{"apps":[]}""")))
        assertNull(shoppingPlatformIssue(listOf(empty), browser))
    }

    private fun answer(value: String) = choice.copy(
        approvalState = ToolApprovalState.Answered("""{"answers":{"shopping_platform":"$value"}}"""),
    )
}
