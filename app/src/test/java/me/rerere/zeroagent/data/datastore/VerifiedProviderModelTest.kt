package me.rerere.zeroagent.data.datastore

import me.rerere.ai.provider.Model
import me.rerere.ai.provider.ProviderSetting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VerifiedProviderModelTest {
    @Test fun `successful verification enables the submitted provider and selects the model together`() {
        val stale = ProviderSetting.OpenAI(enabled = false)
        val fresh = stale.copy(apiKey = "fixture-key")
        val selected = Model(modelId = "fixture-chat")
        val before = Settings(providers = listOf(stale))
        assertNull(before.verifiedChatModel(stale))
        val after = before.saveVerifiedProvider(fresh, selected, 55)
        val active = after.providers.single() as ProviderSetting.OpenAI
        assertTrue(active.enabled)
        assertEquals("fixture-key", active.apiKey)
        assertEquals(selected.id, after.chatModelId)
        assertEquals(selected, after.verifiedChatModel(active))
        assertEquals(55L, after.verifiedProviderModels[active.id]?.latencyMs)
        assertNull(after.verifiedChatModel(active.copy(enabled = false)))
    }
}
