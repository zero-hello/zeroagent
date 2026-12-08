package me.rerere.zeroagent.data.datastore

import kotlin.uuid.Uuid
import kotlinx.serialization.Serializable
import me.rerere.ai.provider.Model
import me.rerere.ai.provider.ModelType
import me.rerere.ai.provider.ProviderSetting

@Serializable
data class VerifiedProviderModel(val modelId: Uuid, val latencyMs: Long)

internal fun Settings.verifiedChatModel(provider: ProviderSetting): Model? {
    if (!provider.enabled) return null
    val verified = verifiedProviderModels[provider.id] ?: return null
    return provider.models.firstOrNull { it.id == verified.modelId && it.type == ModelType.CHAT }
}

internal fun Settings.saveVerifiedProvider(
    submitted: ProviderSetting,
    model: Model,
    latencyMs: Long,
): Settings {
    val selected = submitted.models.firstOrNull {
        it.id == model.id && it.modelId == model.modelId && it.type == ModelType.CHAT
    } ?: return this
    val enabled = submitted.copyProvider(enabled = true)
    return copy(
        providers = if (providers.any { it.id == enabled.id }) {
            providers.map { if (it.id == enabled.id) enabled else it }
        } else providers + enabled,
        chatModelId = selected.id,
        verifiedProviderModels = verifiedProviderModels + (enabled.id to VerifiedProviderModel(selected.id, latencyMs)),
    )
}
