package me.rerere.zeroagent.service

import me.rerere.ai.provider.Model
import me.rerere.ai.util.HttpException
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatFunctionCapabilityTest {
    @Test fun declaredAndKnownModelCapabilitiesEnableFunctionTools() {
        assertTrue(Model(modelId = "vendor/gpt-6.2-sol").supportsCompatibleFunctionCalls())
        assertTrue(Model(modelId = "custom", supportedParameters = listOf("tools")).supportsCompatibleFunctionCalls())
        assertFalse(Model(modelId = "custom").supportsCompatibleFunctionCalls())
    }

    @Test fun onlyExplicitToolRejectionPermitsTextRetry() {
        assertTrue(HttpException("Function calling is not supported", 400).rejectsFunctionTools())
        assertFalse(HttpException("Invalid API key", 401).rejectsFunctionTools())
        assertFalse(HttpException("Invalid tools schema", 400).rejectsFunctionTools())
        assertFalse(HttpException("Tools upstream unavailable", 503).rejectsFunctionTools())
    }
}
