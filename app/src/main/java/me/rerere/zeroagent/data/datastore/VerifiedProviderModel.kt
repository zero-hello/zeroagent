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
    val formModels = submitted.models.map { if (it.modelId == model.modelId) model else it }
    val withModel = if (formModels.none { it.id == model.id }) formModels + model else formModels
    val enabled = submitted.copyProvider(enabled = true, models = withModel)
    return copy(
        providers = if (providers.any { it.id == enabled.id }) {
            providers.map { if (it.id == enabled.id) enabled else it }
        } else providers + enabled,
        chatModelId = model.id,
        verifiedProviderModels = verifiedProviderModels + (enabled.id to VerifiedProviderModel(model.id, latencyMs)),
    )
}
