package me.rerere.zeroagent.ui.pages.gettingstarted

import kotlin.uuid.Uuid
import me.rerere.ai.provider.Model
import me.rerere.ai.provider.ModelType
import me.rerere.ai.provider.ProviderSetting
import me.rerere.locallm.LocalRuntime
import me.rerere.zeroagent.data.datastore.DEFAULT_ASSISTANT_ID
import me.rerere.zeroagent.data.datastore.DEFAULT_ASSISTANTS
import me.rerere.zeroagent.data.datastore.Settings

const val GETTING_STARTED_SEEN_KEY = "getting_started_seen"
const val ONBOARDING_COMPLETED_KEY = "onboarding_completed"
internal const val ONBOARDING_STEP_KEY = "onboarding_step"

internal enum class OnboardingStep(val uiIndex: Int) {
    Welcome(0), Name(1), Permissions(2), Model(3), Ready(3);

    fun previous(): OnboardingStep = when (this) {
        Welcome, Name -> Welcome
        Permissions -> Name
        Model -> Permissions
        Ready -> Ready
    }

    fun next(nickname: String): OnboardingStep = when (this) {
        Welcome -> Name
        Name -> if (nickname.isBlank()) Name else Permissions
        Permissions -> Model
        Model, Ready -> this
    }
}

internal fun restoreOnboardingStep(savedStep: String?): OnboardingStep? =
    when (savedStep) {
        "Providers" -> OnboardingStep.Model
        else -> OnboardingStep.entries.firstOrNull { it.name == savedStep }
    }

internal fun shouldShowOnboarding(
    initializing: Boolean,
    completed: Boolean,
    legacySeen: Boolean,
    configured: Boolean,
    savedStep: OnboardingStep? = null,
): Boolean = !initializing && !completed && !legacySeen && (savedStep != null || !configured)

internal data class OnboardingModel(val providerName: String, val model: Model, val provider: ProviderSetting? = null)

fun Settings.hasConfiguredModel(): Boolean = providers.any { provider ->
    provider.enabled && provider.models.any { it.type == ModelType.CHAT }
}

internal fun ProviderSetting.onboardingRuntime(): LocalRuntime? = when (this) {
    is ProviderSetting.LiteRtLocal -> LocalRuntime.LiteRT
    is ProviderSetting.LlamaCppLocal -> LocalRuntime.LlamaCpp
    else -> null
}

private fun ProviderSetting.isAvailableForOnboarding(supportsAICore: Boolean): Boolean = enabled && when (this) {
    is ProviderSetting.OpenAI -> baseUrl.isNotBlank() && (!builtIn || apiKey.isNotBlank() || customHeaders.isNotEmpty())
    is ProviderSetting.Claude -> baseUrl.isNotBlank() && (!builtIn || apiKey.isNotBlank() || customHeaders.isNotEmpty())
    is ProviderSetting.Google -> baseUrl.isNotBlank() && (
        !builtIn || apiKey.isNotBlank() || customHeaders.isNotEmpty() ||
            (vertexAI && useServiceAccount && privateKey.isNotBlank() && serviceAccountEmail.isNotBlank())
        )
    is ProviderSetting.AICore -> supportsAICore
    else -> true
}

internal fun Settings.onboardingModels(
    installed: Map<LocalRuntime, Set<String>>,
    supportsAICore: Boolean = false,
): List<OnboardingModel> =
    providers.filter { it.isAvailableForOnboarding(supportsAICore) }.flatMap { provider ->
        val runtime = provider.onboardingRuntime()
        provider.models.filter { model ->
            model.type == ModelType.CHAT && model.modelId.isNotBlank() &&
                (runtime == null || model.modelId in installed[runtime].orEmpty())
        }.map { OnboardingModel(provider.name, it, provider) }
    }.distinctBy { it.model.id }

internal fun completeOnboarding(
    settings: Settings,
    nickname: String,
    selectedId: Uuid?,
    installed: Map<LocalRuntime, Set<String>>,
    supportsAICore: Boolean = false,
    validatedProvider: ProviderSetting? = null,
    firstOnboarding: Boolean = false,
): Settings? {
    val cleanName = nickname.trim()
    if (cleanName.isEmpty()) return null
    val selection = settings.onboardingModels(installed, supportsAICore).firstOrNull { it.model.id == selectedId } ?: return null
    val provider = checkNotNull(selection.provider)
    if (provider.onboardingRuntime() == null && provider != validatedProvider) return null
    val assistants = settings.assistants.ifEmpty { DEFAULT_ASSISTANTS }

    return settings.copy(
        displaySetting = settings.displaySetting.copy(userNickname = cleanName),
        chatModelId = selection.model.id,
        assistants = if (firstOnboarding) assistants.map { assistant ->
            if (assistant.id == DEFAULT_ASSISTANT_ID) assistant.copy(icebreakerPending = true) else assistant
        } else assistants,
        assistantId = if (settings.assistants.isEmpty()) DEFAULT_ASSISTANT_ID else settings.assistantId,
    )
}
