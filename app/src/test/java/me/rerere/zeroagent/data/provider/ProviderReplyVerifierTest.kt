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
}
