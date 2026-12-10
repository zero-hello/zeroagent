package me.rerere.zeroagent.data.provider

import me.rerere.ai.provider.Model
import me.rerere.ai.provider.ProviderSetting

/** Editing and verifying are local to the form. Only the Save action persists the draft. */
internal data class ProviderDraft(
    val provider: ProviderSetting,
    val reply: ProviderReplyVerifier.Result? = null,
) {
    fun edit(edited: ProviderSetting): ProviderDraft = when {
        !provider.hasSameConnection(edited) -> ProviderDraft(edited.copyProvider(enabled = false))
        !edited.enabled -> ProviderDraft(edited)
        else -> copy(provider = edited)
    }

    fun checked(result: ProviderReplyVerifier.Result): ProviderDraft = ProviderDraft(
        provider.copyProvider(enabled = result is ProviderReplyVerifier.Result.Verified),
        result,
    )

    fun selectedModel(explicit: Model?): Model? =
        provider.models.firstOrNull { it.id == explicit?.id && ProviderReplyVerifier.canReply(it) }
            ?: provider.models.firstOrNull(ProviderReplyVerifier::canReply)
}

internal fun ProviderSetting.hasSameConnection(other: ProviderSetting): Boolean {
    if (customHeaders != other.customHeaders) return false
    return when (this) {
        is ProviderSetting.OpenAI -> other is ProviderSetting.OpenAI && apiKey == other.apiKey &&
            baseUrl == other.baseUrl && protocol == other.protocol && chatCompletionsPath == other.chatCompletionsPath &&
            useResponseApi == other.useResponseApi && responsesPath == other.responsesPath
        is ProviderSetting.Google -> other is ProviderSetting.Google && apiKey == other.apiKey &&
            baseUrl == other.baseUrl && vertexAI == other.vertexAI && useServiceAccount == other.useServiceAccount &&
            privateKey == other.privateKey && serviceAccountEmail == other.serviceAccountEmail &&
            projectId == other.projectId && location == other.location
        is ProviderSetting.Claude -> other is ProviderSetting.Claude && apiKey == other.apiKey && baseUrl == other.baseUrl
        else -> this::class == other::class
    }
}
