package me.rerere.zeroagent.data.provider

import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import me.rerere.ai.provider.Model
import me.rerere.ai.provider.ModelType
import me.rerere.ai.provider.ProviderSetting
import me.rerere.ai.util.HttpException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderReplyVerifierTest {
    private val first = Model(modelId = "chat-alpha")
    private val second = Model(modelId = "chat-beta")
    private val third = Model(modelId = "chat-gamma")
    private val form = ProviderSetting.OpenAI(apiKey = "fixture-secret-key", models = listOf(first, second, third))

    @Test fun `explicit model bypasses discovery and accepts only an exact reply`() = runTest {
        val verifier = ProviderReplyVerifier(
            listModels = { error("explicit model must bypass discovery") },
            requestReply = { submitted, model ->
                assertEquals(form, submitted)
                assertEquals(second, model)
                "OK, I am ready"
            },
        )
        val failed = verifier.verify(form, explicit = second) as ProviderReplyVerifier.Result.Failed
        assertEquals(listOf(second.modelId), failed.attempts.map { it.modelId })
        assertTrue(failed.attempts.single().diagnostic.reason.contains("exactly OK"))
    }

    @Test fun `successful reply stops sequential testing at the first second or third candidate`() = runTest {
        for (passingAttempt in 1..3) {
            val tried = mutableListOf<String>()
            val reported = mutableListOf<ProviderReplyVerifier.Progress>()
            val verifier = ProviderReplyVerifier(
                listModels = { listOf(first, second, third, first.copy(), Model(modelId = "whisper-1")) },
                requestReply = { _, model ->
                    tried += model.modelId
                    if (tried.size == passingAttempt) "  OK\n" else throw HttpException("No access", 403)
                },
                random = Random(4),
            )
            val result = verifier.verify(form, onProgress = { reported += it }) as ProviderReplyVerifier.Result.Verified
            assertEquals(passingAttempt, tried.size)
            assertEquals(passingAttempt, tried.toSet().size)
            assertEquals(tried.last(), result.model.modelId)
            assertEquals(tried, reported.map { it.modelId })
            assertEquals(if (passingAttempt == 1) null else 403, reported.last().previous?.diagnostic?.httpStatus)
            assertFalse("whisper-1" in tried)
        }
    }

    @Test fun `all failures preserve transport status and redact the submitted key`() = runTest {
        val verifier = ProviderReplyVerifier(
            listModels = { throw HttpException("Listing failed", 429) },
            requestReply = { _, _ -> throw HttpException("Access denied: ${form.apiKey}", 403) },
            random = Random(7),
        )
        val failed = verifier.verify(form) as ProviderReplyVerifier.Result.Failed
        assertEquals(3, failed.attempts.size)
        assertEquals(429, failed.discovery?.httpStatus)
        assertTrue(failed.attempts.all { it.diagnostic.httpStatus == 403 })
        assertTrue(failed.attempts.all { it.diagnostic.reason == "Access denied: [redacted]" })
    }

    @Test fun `fewer chat candidates and cancellation are preserved`() = runTest {
        var invoked = 0
        val verifier = ProviderReplyVerifier(
            listModels = { listOf(first, first.copy(), Model(modelId = "encoder", type = ModelType.EMBEDDING)) },
            requestReply = { _, _ -> invoked++; "" },
        )
        val failed = verifier.verify(form) as ProviderReplyVerifier.Result.Failed
        assertEquals(1, invoked)
        assertEquals(first.modelId, failed.attempts.single().modelId)
        val cancelled = ProviderReplyVerifier(listModels = { throw CancellationException() }, requestReply = { _, _ -> "OK" })
        val cancellation = runCatching { cancelled.verify(form) }.exceptionOrNull()
        assertTrue(cancellation is CancellationException)
    }
    @Test fun `Gemini auto selection filters retired models and prioritizes current lightweight text models`() = runTest {
        val ids = listOf("lyria-3.5", "nano-banana-pro-preview", "antigravity-preview-1", "gemini-2.5-flash",
            "gemini-2.5-flash-lite", "gemini-4-argon", "gemini-4-live", "gemini-4-flash-image",
            "gemini-4-embedding", "gemini-4-computer-use", "gemini-3-flash", "gemini-3.5-flash-lite",
            "gemini-3.5-flash", "gemini-4-carbon", "gemini-5-flash-preview")
        val tried = mutableListOf<String>()
        val verifier = ProviderReplyVerifier(
            listModels = { ids.map { Model(modelId = it) } },
            requestReply = { _, model -> tried += model.modelId; throw HttpException("Quota exceeded", 429) },
            random = Random(4),
        )
        val result = verifier.verify(ProviderSetting.Google()) as ProviderReplyVerifier.Result.Failed
        assertEquals(listOf("gemini-3.5-flash-lite", "gemini-3.5-flash", "gemini-3-flash"), tried)
        assertEquals(listOf(429, 429, 429), result.attempts.map { it.diagnostic.httpStatus })
    }

    @Test fun `Gemini prioritizes a qualified 404 replacement without increasing the request budget`() = runTest {
        val ids = listOf("gemini-3.5-flash-lite", "gemini-3.5-flash", "gemini-3-flash", "gemini-4-carbon", "gemini-4-image")
        val tried = mutableListOf<String>()
        val verifier = ProviderReplyVerifier(
            listModels = { ids.map { Model(modelId = it) } },
            requestReply = { _, model ->
                tried += model.modelId
                when (tried.size) {
                    1 -> throw HttpException("Please update your code to use models/gemini-4-carbon.", 404)
                    2 -> throw HttpException("Please update your code to use models/gemini-4-image.", 404)
                    else -> "OK"
                }
            },
        )
        val result = verifier.verify(ProviderSetting.Google()) as ProviderReplyVerifier.Result.Verified
        assertEquals(listOf("gemini-3.5-flash-lite", "gemini-4-carbon", "gemini-3.5-flash"), tried)
        assertEquals(tried.last(), result.model.modelId)
    }

    @Test fun `Gemini discovery failure does not try guessed IDs`() = runTest {
        val configured = ProviderSetting.Google(models = listOf(Model(modelId = "gemini-2.5-flash")))
        val verifier = ProviderReplyVerifier(
            listModels = { throw HttpException("Catalog unavailable", 403) },
            requestReply = { _, _ -> error("No candidate should be tested") },
        )
        val failure = verifier.verify(configured) as ProviderReplyVerifier.Result.Failed
        assertTrue(failure.attempts.isEmpty())
        assertEquals(403, failure.discovery?.httpStatus)
    }

}
