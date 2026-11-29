package me.rerere.zeroagent.data.ai.tools.local

import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserReadingGuidanceTest {
    @Test fun `web reading and link requests prefer the internal browser`() {
        listOf("幫我看看網頁", "幫我比價", "https://example.org").forEach { request ->
            assertTrue(browserReadingGuidance(request).contains("prefer browser_open"))
        }
    }

    @Test fun `a web address quoted for another purpose does not demand execution`() {
        assertTrue(browserReadingGuidance("Explain this example URL: https://example.org").contains("quoted a link"))
    }
}
