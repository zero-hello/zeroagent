package me.rerere.zeroagent.ui.pages.gettingstarted

import me.rerere.ai.provider.Model
import me.rerere.ai.provider.ModelType
import me.rerere.ai.provider.ProviderSetting
import me.rerere.locallm.LocalRuntime
import me.rerere.zeroagent.data.datastore.DEFAULT_ASSISTANT_ID
import me.rerere.zeroagent.data.datastore.Settings
import me.rerere.zeroagent.data.model.Avatar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GettingStartedTest {
    private val chat = Model(modelId = "chat-model", type = ModelType.CHAT)
    private val embedding = Model(modelId = "embedding-model", type = ModelType.EMBEDDING)
    private val provider = ProviderSetting.OpenAI(apiKey = "fixture", models = listOf(chat, embedding))
    private val settings = Settings(providers = listOf(provider), assistants = emptyList())

    @Test
    fun fixedContactPortraitDoesNotGenerateOrOverwriteAccountData() {
        fun completed(input: Settings) = requireNotNull(completeOnboarding(
            input, " Zero ", chat.id, emptyMap(), validatedProvider = provider, firstOnboarding = true,
        )).displaySetting
        assertEquals(Avatar.Dummy, completed(settings).userAvatar)
        val existing = settings.displaySetting.copy(userAvatar = Avatar.Emoji("✦"))
        val restored = completed(settings.copy(displaySetting = existing))
        assertEquals(existing.userAvatar, restored.userAvatar)
        assertEquals("Zero", restored.userNickname)
    }

    @Test
    fun `flow starts at welcome and requires a name before selecting a model`() {
        val name = OnboardingStep.Welcome.next("")
        assertEquals(OnboardingStep.Name, name)
        assertEquals(OnboardingStep.Name, name.next("  "))
        assertEquals(OnboardingStep.Permissions, name.next("Zero"))
        assertEquals(OnboardingStep.Model, OnboardingStep.Permissions.next("Zero"))
        assertEquals(OnboardingStep.Permissions, OnboardingStep.Model.previous())
        assertEquals(OnboardingStep.Ready, OnboardingStep.Ready.previous())
    }

    @Test
    fun `completion requires an explicit available chat model and saves the trimmed name`() {
        assertNull(completeOnboarding(settings, "Zero", null, emptyMap()))
        assertNull(completeOnboarding(settings, "   ", chat.id, emptyMap()))
        assertNull(completeOnboarding(settings, "Zero", embedding.id, emptyMap()))
        assertNull(completeOnboarding(settings, "Zero", chat.id, emptyMap()))
        val completed = completeOnboarding(settings, " Zero ", chat.id, emptyMap(), validatedProvider = provider)
        assertNotNull(completed)
        requireNotNull(completed)
        assertEquals("Zero", completed.displaySetting.userNickname)
        assertEquals(chat.id, completed.chatModelId)
        assertTrue(completed.assistants.any { it.id == completed.assistantId })
    }

    @Test
    fun `cloud validation is invalidated when the saved connection changes`() {
        val changed = settings.copy(providers = listOf(provider.copy(apiKey = "new fixture")))
        assertNull(completeOnboarding(changed, "Zero", chat.id, emptyMap(), validatedProvider = provider))
    }

    @Test
    fun `first completion prepares the existing default agent to greet`() {
        val seeded = Settings(providers = listOf(provider))
        val first = requireNotNull(completeOnboarding(
            seeded, "Zero", chat.id, emptyMap(), validatedProvider = provider, firstOnboarding = true,
        ))
        val returning = requireNotNull(completeOnboarding(seeded, "Zero", chat.id, emptyMap(), validatedProvider = provider))
        assertEquals(seeded.assistants.map { it.id }, first.assistants.map { it.id })
        assertTrue(first.assistants.single { it.id == DEFAULT_ASSISTANT_ID }.icebreakerPending)
        assertFalse(returning.assistants.single { it.id == DEFAULT_ASSISTANT_ID }.icebreakerPending)
    }

    @Test
    fun `completion declines disabled removed or uninstalled models`() {
        val disabled = settings.copy(providers = listOf(provider.copy(enabled = false)))
        assertNull(completeOnboarding(disabled, "Zero", chat.id, emptyMap(), validatedProvider = provider))
        val removed = settings.copy(providers = listOf(provider.copy(models = emptyList())))
        assertNull(completeOnboarding(removed, "Zero", chat.id, emptyMap(), validatedProvider = provider))
        val local = settings.copy(providers = listOf(ProviderSetting.LlamaCppLocal(enabled = true, models = listOf(chat))))
        assertNull(completeOnboarding(local, "Zero", chat.id, emptyMap()))
        assertNotNull(completeOnboarding(local, "Zero", chat.id, mapOf(LocalRuntime.LlamaCpp to setOf(chat.modelId))))
    }

    @Test
    fun `cold start resumes model selection after a provider was configured`() {
        val reopenedStep = restoreOnboardingStep(OnboardingStep.Model.name)
        assertEquals(OnboardingStep.Model, reopenedStep)
        assertTrue(shouldShowOnboarding(false, false, false, configured = true, savedStep = reopenedStep))
    }

    @Test
    fun `cold start restores the ready animation but respects completed and legacy installs`() {
        val reopenedStep = restoreOnboardingStep(OnboardingStep.Ready.name)
        assertEquals(OnboardingStep.Ready, reopenedStep)
        assertTrue(shouldShowOnboarding(false, false, false, configured = true, savedStep = reopenedStep))
        assertFalse(shouldShowOnboarding(false, true, false, configured = true, savedStep = reopenedStep))
        assertFalse(shouldShowOnboarding(false, false, true, configured = true, savedStep = reopenedStep))
        assertNull(restoreOnboardingStep("unknown"))
    }

    @Test
    fun `existing users and initializing sessions do not receive the first run flow`() {
        assertTrue(shouldShowOnboarding(initializing = false, completed = false, legacySeen = false, configured = false))
        assertFalse(shouldShowOnboarding(initializing = true, completed = false, legacySeen = false, configured = false))
        assertFalse(shouldShowOnboarding(initializing = false, completed = true, legacySeen = false, configured = false))
        assertFalse(shouldShowOnboarding(initializing = false, completed = false, legacySeen = true, configured = false))
        assertFalse(shouldShowOnboarding(initializing = false, completed = false, legacySeen = false, configured = true))
    }
}
