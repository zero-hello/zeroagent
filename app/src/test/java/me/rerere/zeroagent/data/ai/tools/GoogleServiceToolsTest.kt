package me.rerere.zeroagent.data.ai.tools

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import me.rerere.ai.ui.UIMessagePart
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class GoogleServiceToolsTest {
    @Test
    fun `each service can enter and leave the live surface independently`() {
        val configured = mutableSetOf<String>()
        val tools = GoogleServiceTools(configured::contains, { "test-token" })
        val services = listOf("gmail", "drive", "calendar", "tasks", "contacts", "docs_sheets", "youtube")
        assertTrue(tools.active().isEmpty())
        for (service in services) {
            configured += service
            val available = tools.active()
            assertTrue(available.isNotEmpty())
            assertTrue(available.all { it.name.startsWith("google_${service}_") })
            configured -= service
            assertTrue(tools.active().isEmpty())
        }
        configured.addAll(services)
        assertEquals(GoogleServiceTools.names, tools.active().map { it.name }.toSet())
    }

    @Test
    fun `switching off a service during authentication aborts before HTTP`() = runTest {
        val calls = AtomicInteger()
        val client = OkHttpClient.Builder().addInterceptor { calls.incrementAndGet(); error("Unexpected HTTP") }.build()
        var enabled = true
        val tools = GoogleServiceTools({ enabled && it == "gmail" }, {
            enabled = false
            "test-token"
        }, client)
        val search = tools.active().single { it.name == "google_gmail_search" }
        val result = search.execute(buildJsonObject { put("query", "synthetic") }).single() as UIMessagePart.Text
        assertTrue(result.text.contains("google_service_disabled"))
        assertEquals(0, calls.get())
    }

    @Test
    fun `changing accounts invalidates an older request`() = runTest {
        var identity = "first synthetic account"
        val tools = GoogleServiceTools({ it == "gmail" }, { error("Must not get token for a stale account") }, accountIdentity = { identity })
        val search = tools.active().single { it.name == "google_gmail_search" }
        identity = "second synthetic account"
        val result = search.execute(buildJsonObject { put("query", "synthetic") }).single() as UIMessagePart.Text
        assertTrue(result.text.contains("google_service_disabled"))
    }

    @Test
    fun `writes request approval through the same conversation access policy`() {
        val tools = GoogleServiceTools({ true }, { null }).active()
        val writes = tools.filter { it.needsApproval(buildJsonObject {}) }.mapTo(mutableSetOf()) { it.name }
        assertEquals(GoogleServiceTools.writeNames, writes)
        assertTrue(writes.containsAll(listOf("google_gmail_send", "google_drive_trash", "google_calendar_delete_event", "google_docs_sheets_update_cells")))
        assertTrue("google_gmail_search" !in writes)
        for (tool in writes) {
            fun approved(mode: ConversationAccessMode, blacklist: Set<String> = emptySet()) = ToolApprovalPolicy.shouldAutoApprove(
                toolName = tool, blacklist = blacklist, yolo = false, headless = false,
                allowedForChat = false, accessMode = mode,
            )
            assertFalse(approved(ConversationAccessMode.ASK))
            assertFalse(approved(ConversationAccessMode.ASSISTED))
            assertTrue(approved(ConversationAccessMode.FULL))
            assertFalse(approved(ConversationAccessMode.FULL, setOf(tool)))
        }
    }
}
