package me.rerere.zeroagent.data.datastore

import me.rerere.ai.provider.Model
import me.rerere.ai.provider.ProviderSetting
import me.rerere.zeroagent.data.provider.ProviderDraft
import me.rerere.zeroagent.data.provider.ProviderReplyVerifier
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VerifiedProviderModelTest {
    @Test fun `successful verification enables the submitted provider and selects the model together`() {
        val stale = ProviderSetting.OpenAI(enabled = false)
        val selected = Model(modelId = "fixture-chat")
        val fresh = stale.copy(apiKey = "fixture-key", models = listOf(selected))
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

    @Test fun `random verification cannot add or activate a model`() {
        val provider = ProviderSetting.OpenAI(enabled = false, apiKey = "fixture-key")
        val before = Settings(providers = listOf(provider))
        val randomModel = Model(modelId = "catalog-only")
        assertEquals(before, before.saveVerifiedProvider(provider, randomModel, 43))
    }
    @Test fun `saving a disabled draft preserves edits without requiring a reply`() {
        val original = ProviderSetting.Google(enabled = false)
        val settings = Settings(providers = listOf(original))
        val draft = ProviderDraft(original).edit(original.copy(name = " Gemini ", apiKey = "new-key"))
        val saved = settings.saveProviderDraft(draft).providers.single() as ProviderSetting.Google
        assertEquals("Gemini", saved.name)
        assertEquals("new-key", saved.apiKey)
        assertFalse(saved.enabled)
    }

    @Test fun `enable checks are provisional until save and never add suggested models`() {
        val original = ProviderSetting.Google(enabled = false)
        val settings = Settings(providers = listOf(original))
        val probe = Model(modelId = "gemini-fixture")
        val verified = ProviderDraft(original).checked(ProviderReplyVerifier.Result.Verified(probe, 34))
        assertFalse(settings.providers.single().enabled)
        assertTrue(verified.provider.enabled)
        val saved = settings.saveProviderDraft(verified)
        assertTrue(saved.providers.single().enabled)
        assertTrue(saved.providers.single().models.isEmpty())
        assertNull(saved.verifiedChatModel(saved.providers.single()))

        val picked = Model(modelId = probe.modelId)
        val edited = verified.edit(verified.provider.addModel(picked))
        val configured = settings.saveProviderDraft(edited)
        assertEquals(listOf(picked), configured.providers.single().models)
        assertEquals(picked, configured.verifiedChatModel(configured.providers.single()))
    }

    @Test fun `editing credentials or a failed check turns off enablement`() {
        val original = ProviderSetting.Google(enabled = false, apiKey = "old")
        val verifierResult = ProviderReplyVerifier.Result.Verified(Model(modelId = "test-chat"), 34)
        val enabled = ProviderDraft(original).checked(verifierResult)
        val harmlessEdit = enabled.edit(enabled.provider.copyProvider(name = "My Gemini"))
        assertTrue(harmlessEdit.provider.enabled)
        assertEquals(verifierResult, harmlessEdit.reply)

        val newKey = enabled.edit((enabled.provider as ProviderSetting.Google).copy(apiKey = "new"))
        assertFalse(newKey.provider.enabled)
        assertNull(newKey.reply)
        val failed = ProviderReplyVerifier.Result.Failed(emptyList())
        assertFalse(newKey.checked(failed).provider.enabled)
        assertEquals(failed, newKey.checked(failed).reply)
    }

}
