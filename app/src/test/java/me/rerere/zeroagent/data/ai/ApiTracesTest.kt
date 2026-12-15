package me.rerere.zeroagent.data.ai

import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.*
import org.junit.Test

class ApiTracesTest {
    @Test fun recordsOnlyOptedInMetadataAndPreservesStream() {
        val body = "data: {\"usage\":{\"prompt_tokens\":12,\"completion_tokens\":4,\"total_tokens\":16}}\n\ndata: [DONE]\n\n"
        val client = OkHttpClient.Builder().addInterceptor(AIRequestInterceptor()).build()
        MockWebServer().use { server ->
            server.start()
            try {
                for (enabled in listOf(false, true)) {
                    ApiTraces.enabled = enabled
                    server.enqueue(MockResponse.Builder().addHeader("Content-Type", "text/event-stream").body(body).build())
                    val request = Request.Builder().url(server.url("/private-path/chat/completions?key=private-key"))
                        .header("Authorization", "Bearer private-header").build()
                    client.newCall(request).execute().use { assertEquals(body, it.body.string()) }
                    assertEquals(enabled, ApiTraces.rows.value.isNotEmpty())
                }
                val trace = ApiTraces.rows.value.single()
                assertFalse(trace.toString().contains("private"))
                assertEquals("200", trace.status)
                assertEquals("16 (↑12 ↓4)", trace.tokens)
            } finally {
                ApiTraces.enabled = false
                ApiTraces.clear()
            }
        }
    }
}
