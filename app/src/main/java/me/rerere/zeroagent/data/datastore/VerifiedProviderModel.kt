package me.rerere.zeroagent.data.datastore

import kotlin.uuid.Uuid
import kotlinx.serialization.Serializable
import me.rerere.ai.provider.Model
import me.rerere.ai.provider.ModelType
import me.rerere.ai.provider.ProviderSetting
import me.rerere.zeroagent.data.provider.ProviderDraft
import me.rerere.zeroagent.data.provider.ProviderReplyVerifier
import me.rerere.zeroagent.data.provider.hasSameConnection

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

/** A probe never adds a model. Tie a verification receipt to a user-selected model with the tested route. */
internal fun Settings.saveProviderDraft(draft: ProviderDraft): Settings {
    val form = draft.provider.copyProvider(name = draft.provider.name.trim())
    val previous = providers.firstOrNull { it.id == form.id } ?: return this
    val reply = draft.reply as? ProviderReplyVerifier.Result.Verified
    val tested = if (form.enabled && reply != null) form.models.firstOrNull {
        it.sameTestRoute(reply.model)
    } else null
    if (tested != null && reply != null) return saveVerifiedProvider(form, tested, reply.latencyMs)

    val oldReceipt = verifiedProviderModels[form.id]
    val oldModel = previous.models.firstOrNull { it.id == oldReceipt?.modelId }
    val keepReceipt = form.enabled && previous.enabled && previous.hasSameConnection(form) &&
        oldModel != null && form.models.any { it.id == oldModel.id && it.sameTestRoute(oldModel) }
    val removedCurrentModel = previous.models.any { it.id == chatModelId } && form.models.none { it.id == chatModelId }
    return copy(
        providers = providers.map { if (it.id == form.id) form else it },
        chatModelId = if (removedCurrentModel) Uuid.NIL else chatModelId,
        verifiedProviderModels = if (keepReceipt) verifiedProviderModels else verifiedProviderModels - form.id,
    )
}

private fun Model.sameTestRoute(other: Model): Boolean = modelId == other.modelId &&
    type == ModelType.CHAT && other.type == ModelType.CHAT && providerOverwrite == other.providerOverwrite &&
    customHeaders == other.customHeaders
