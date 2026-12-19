package me.rerere.zeroagent.service

import me.rerere.ai.provider.Model
import me.rerere.ai.provider.ModelGenerationSettings
import me.rerere.ai.provider.ProviderSetting
import me.rerere.zeroagent.data.ai.tools.LocalToolOption
import me.rerere.zeroagent.data.datastore.Settings
import me.rerere.zeroagent.data.datastore.assistantForChatModel
import me.rerere.zeroagent.data.datastore.assistantForModel
import me.rerere.zeroagent.data.datastore.withModelProfiles
import me.rerere.zeroagent.data.model.Assistant
import me.rerere.zeroagent.data.model.Conversation
import org.junit.Assert.*
import org.junit.Test
import kotlin.uuid.Uuid

class ChatServiceModelSelectionTest {
    @Test fun ordinaryChatsFollowTheGlobalModelInsteadOfTheLegacyAssistantModel() {
        val legacyModel = Model(modelId = "legacy")
        val selected = Model(modelId = "selected")
        val legacyAssistant = Assistant(chatModelId = legacyModel.id)
        val settings = Settings(chatModelId = selected.id, assistantId = legacyAssistant.id,
            assistants = listOf(legacyAssistant), providers = listOf(ProviderSetting.OpenAI(models = listOf(legacyModel, selected))))
        val conversation = Conversation(assistantId = legacyAssistant.id, messageNodes = emptyList())
        assertEquals(selected, resolveConversationChatModel(settings, conversation))
        assertEquals(legacyModel, resolveConversationChatModel(settings.copy(chatModelId = legacyModel.id), conversation))
    }

    @Test fun chatAgentsUseTheirOwnModelUnlessTheConversationOverridesIt() {
        val global = Model(modelId = "global")
        val dedicated = Model(modelId = "dedicated")
        val agent = Assistant(name = "Scout", isChatAgent = true, chatModelId = dedicated.id)
        val settings = Settings(chatModelId = global.id, assistants = listOf(agent),
            providers = listOf(ProviderSetting.OpenAI(models = listOf(global, dedicated))))
        val conversation = Conversation(assistantId = agent.id, messageNodes = emptyList())

        assertEquals(dedicated, resolveConversationChatModel(settings, conversation))
        assertEquals(global, resolveConversationChatModel(settings, conversation.copy(chatModelId = global.id)))
        assertEquals(global, resolveConversationChatModel(settings.copy(assistants = listOf(agent.copy(chatModelId = null))), conversation))
    }

    @Test fun normalizationPreservesAgentsAndTheSharedModelKeepsTheirPromptsSeparate() {
        val legacy = Assistant(localTools = listOf(LocalToolOption.TimeInfo))
        val shared = Model(modelId = "shared", generation = ModelGenerationSettings(systemPrompt = "Shared rules"))
        val first = Assistant(name = "Scout", systemPrompt = "Research carefully", agentIdentity = "Researcher",
            isChatAgent = true, chatModelId = shared.id, icebreakerPending = true)
        val second = Assistant(name = "Editor", systemPrompt = "Improve clarity", isChatAgent = true,
            chatModelId = shared.id, localTools = listOf(LocalToolOption.DeviceDiagnostics),
            enableMemory = true, useGlobalMemory = false)
        val settings = Settings(init = false, chatModelId = shared.id, assistantId = first.id,
            assistants = listOf(legacy, first, second),
            providers = listOf(ProviderSetting.OpenAI(models = listOf(shared))))
        val saved = settings.withModelProfiles()
        val reloaded = saved.copy(assistants = saved.assistants.map { it.copy(icebreakerPending = false) }).withModelProfiles()
        val model = reloaded.providers.single().models.single()

        assertEquals(first, saved.assistants.first { it.id == first.id })
        assertEquals(second, reloaded.assistants.first { it.id == second.id })
        assertEquals(first.copy(icebreakerPending = false), reloaded.assistants.first { it.id == first.id })
        assertEquals(legacy.id.toString(), model.behaviorProfileId)
        assertEquals("Shared rules", reloaded.assistantForModel(model).systemPrompt)
        val firstProfile = reloaded.assistantForChatModel(model, first.id)
        val secondProfile = reloaded.assistantForChatModel(model, second.id)
        assertEquals("Scout", firstProfile.name)
        assertEquals("Researcher", firstProfile.agentIdentity)
        assertEquals("Shared rules\n\nResearch carefully", firstProfile.systemPrompt)
        assertEquals("Shared rules\n\nImprove clarity", secondProfile.systemPrompt)
        // Sharing a provider model must not share a memory owner or grant another profile's tools.
        assertEquals(first.id, firstProfile.id)
        assertEquals(second.id, secondProfile.id)
        assertEquals(first.localTools, firstProfile.localTools)
        assertEquals(listOf(LocalToolOption.DeviceDiagnostics), secondProfile.localTools)
        assertTrue(secondProfile.enableMemory)
        assertFalse(secondProfile.useGlobalMemory)
        assertEquals(legacy.localTools, reloaded.assistantForModel(model).localTools)
    }

    @Test fun explicitConversationOverrideIsPreservedForSubAgents() {
        val global = Model(modelId = "global")
        val child = Model(modelId = "child")
        val settings = Settings(chatModelId = global.id,
            providers = listOf(ProviderSetting.OpenAI(models = listOf(global, child))))
        val conversation = Conversation(assistantId = Uuid.random(), chatModelId = child.id, messageNodes = emptyList())
        assertEquals(child, resolveConversationChatModel(settings, conversation))
    }

    @Test fun staleExplicitOverrideDoesNotSilentlyUseAnotherProvider() {
        val global = Model(modelId = "global")
        val settings = Settings(chatModelId = global.id, providers = listOf(ProviderSetting.OpenAI(models = listOf(global))))
        val conversation = Conversation(assistantId = Uuid.random(), chatModelId = Uuid.random(), messageNodes = emptyList())
        assertNull(resolveConversationChatModel(settings, conversation))
    }

    @Test fun selectedModelSuppliesItsToolAndMemoryProfileWithoutRewritingConversationIds() {
        val legacy = Assistant(localTools = listOf(LocalToolOption.TimeInfo))
        val workspace = Uuid.random()
        val profile = Assistant(localTools = listOf(LocalToolOption.Files), workspaceId = workspace,
            coldMemoryEnabled = true, coldMemoryDir = "/workspace/memory")
        val selected = Model(modelId = "selected", behaviorProfileId = profile.id.toString())
        val settings = Settings(chatModelId = selected.id, assistantId = legacy.id, assistants = listOf(legacy, profile),
            providers = listOf(ProviderSetting.OpenAI(models = listOf(selected))))
        val conversation = Conversation(assistantId = legacy.id, messageNodes = emptyList())
        val model = resolveConversationChatModel(settings, conversation)!!
        val projected = settings.assistantForModel(model)
        assertEquals(listOf(LocalToolOption.Files), projected.localTools)
        assertEquals(workspace, projected.workspaceId)
        assertTrue(projected.coldMemoryEnabled)
        assertEquals("/workspace/memory", projected.coldMemoryDir)
        assertEquals("ZeroAgent", projected.name)
        assertEquals(legacy.id, conversation.assistantId)
        assertNull(conversation.chatModelId)
    }
}
