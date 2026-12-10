package me.rerere.zeroagent.data.provider

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import me.rerere.ai.provider.OpenAIProtocol
import me.rerere.ai.provider.ProviderManager
import me.rerere.ai.provider.ProviderSetting
import okhttp3.OkHttpClient
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class, sdk = [35])
class ProviderWireVerificationTest {
    @Test fun allProviderFormatsVerifyOverHttp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val verifier = ProviderReplyVerifier(ProviderManager(OkHttpClient(), context))
        val compatible = listOf("openai", "deepseek", "xai", "openrouter.ai", "custom")
        for (name in listOf("gemini", "anthropic", "cohere") + compatible) {
            MockWebServer().use { server ->
                server.start()
                val base = server.url("/$name/v1").toString()
                val form = when (name) {
                    "gemini" -> ProviderSetting.Google(apiKey = "fixture-key", baseUrl = base)
                    "anthropic" -> ProviderSetting.Claude(apiKey = "fixture-key", baseUrl = base)
                    "cohere" -> ProviderSetting.OpenAI(apiKey = "fixture-key", baseUrl = server.url("/").toString(), protocol = OpenAIProtocol.COHERE_V2)
                    else -> ProviderSetting.OpenAI(apiKey = "fixture-key", baseUrl = base)
                }
                val modelId = if (name == "gemini") "gemini-3.5-flash" else "chat-fixture"
                val models = when (name) {
                    "gemini" -> """{"models":[{"name":"models/legacy"},{"name":"models/$modelId","supportedGenerationMethods":["generateContent"]}]}"""
                    "cohere" -> """{"models":[{"name":"chat-fixture"}]}"""
                    else -> """{"data":[{"id":"chat-fixture"}]}"""
                }
                val reply = when (name) {
                    "gemini" -> """{"candidates":[{"content":{"role":"model","parts":[{"text":"OK"}]},"finishReason":"STOP"}]}"""
                    "anthropic" -> """{"id":"test","model":"chat-fixture","content":[{"type":"text","text":"OK"}],"stop_reason":"end_turn"}"""
                    "cohere" -> """{"id":"test","message":{"role":"assistant","content":[{"type":"text","text":"OK"}]},"finish_reason":"COMPLETE"}"""
                    else -> """{"id":"test","model":"chat-fixture","choices":[{"index":0,"message":{"role":"assistant","content":"OK"},"finish_reason":"stop"}]}"""
                }
                server.enqueue(MockResponse.Builder().body(models).build())
                server.enqueue(MockResponse.Builder().body(reply).build())
                val result = verifier.verify(form)
                assertTrue("$name: $result", result is ProviderReplyVerifier.Result.Verified)
                assertEquals(modelId, (result as ProviderReplyVerifier.Result.Verified).model.modelId)
                val discovery = requireNotNull(server.takeRequest(3, java.util.concurrent.TimeUnit.SECONDS))
                val chat = requireNotNull(server.takeRequest(3, java.util.concurrent.TimeUnit.SECONDS))
                assertEquals("GET", discovery.method)
                assertTrue("$name: ${discovery.url.encodedPath}", discovery.url.encodedPath.orEmpty().contains("/models"))
                assertEquals("POST", chat.method)
                val expectedPath = when (name) {
                    "gemini" -> "/models/$modelId:generateContent"
                    "anthropic" -> "/messages"
                    "cohere" -> "/v2/chat"
                    else -> "/chat/completions"
                }
                assertTrue("$name: ${chat.url.encodedPath}", chat.url.encodedPath.orEmpty().endsWith(expectedPath))
                val header = when (name) {
                    "gemini" -> "x-goog-api-key"
                    "anthropic" -> "x-api-key"
                    else -> "Authorization"
                }
                assertTrue(chat.headers[header].orEmpty().endsWith("fixture-key"))
                val body = chat.body?.utf8().orEmpty()
                assertTrue(body.contains("請只回覆 OK"))
                assertTrue(body.contains("16"))
                server.enqueue(MockResponse.Builder().code(429).body("""{"error":{"message":"fixture quota"}}""").build())
                val failure = verifier.verify(form, result.model) as ProviderReplyVerifier.Result.Failed
                assertEquals(name, 429, failure.attempts.single().diagnostic.httpStatus)
            }
        }
    }
}
