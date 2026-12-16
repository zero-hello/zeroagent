package me.rerere.ai.core

import me.rerere.ai.provider.Model
import me.rerere.ai.provider.ModelAbility
import me.rerere.ai.provider.ModelType
import me.rerere.ai.provider.ProviderSetting
import me.rerere.ai.util.HttpException
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Prefer advertised capabilities; a local thinking switch is not a cloud effort scale. */
object ReasoningCapabilities {
    private val learned = ConcurrentHashMap<String, List<String>>()
    private val mutableRevision = MutableStateFlow(0)
    val revision = mutableRevision.asStateFlow()
    private fun key(model: Model, provider: ProviderSetting) = "${provider.id}/${model.modelId}"

    /** Learn only from a real parameter-validation error; never send paid probe requests. */
    fun learnFromError(model: Model, provider: ProviderSetting, error: Throwable): Boolean {
        if (error is java.util.concurrent.CancellationException) return false
        val http = generateSequence(error) { it.cause }.take(8).filterIsInstance<HttpException>()
            .firstOrNull { it.statusCode == 400 } ?: return false
        val text = http.message.orEmpty().lowercase()
        if (!Regex("reasoning[._\\s]+effort|thinking[._\\s]*level").containsMatchIn(text)) return false
        val section = Regex("(?:supported|allowed) (?:values|levels)(?: are)?[:\\s]+([^\\n]+)")
            .find(text)?.groupValues?.get(1)?.substringBefore('.') ?: return false
        val tokens = section.split(Regex("[^a-z]+"))
        val efforts = ReasoningLevel.entries.filter { it != ReasoningLevel.AUTO && it.effort in tokens }.map { it.effort }
        if (efforts.isEmpty() || learned.put(key(model, provider), efforts) == efforts) return false
        mutableRevision.update { it + 1 }
        return true
    }
    data class Options(val levels: List<ReasoningLevel>, val detected: Boolean)
    fun forModel(model: Model?, provider: ProviderSetting? = null): Options {
        if (model == null) return Options(listOf(ReasoningLevel.AUTO), false)
        val correction = provider?.let { learned[key(model, it)] }
        model.generation.enabledReasoningLevels?.let { chosen ->
            return Options(ReasoningLevel.entries.filter { it == ReasoningLevel.AUTO ||
                (it in chosen && (correction == null || it.effort in correction)) }, true)
        }
        if (model.catalogReasoningDisabled) return Options(listOf(ReasoningLevel.AUTO), true)
        val efforts = correction ?: model.supportedReasoningEfforts
        if (efforts.isNotEmpty()) {
            val advertised = efforts.mapNotNull { value ->
                if (value.lowercase() in setOf("off", "disabled")) ReasoningLevel.OFF
                else ReasoningLevel.entries.firstOrNull { it.effort == value.lowercase() }
            }.toSet()
            return Options(ReasoningLevel.entries.filter { it == ReasoningLevel.AUTO || it in advertised }, true)
        }
        // These official Moonshot models expose an on/off switch, not an effort scale.
        if (provider is ProviderSetting.OpenAI && provider.baseUrl.toHttpUrlOrNull()?.host == "api.moonshot.cn" &&
            model.modelId in setOf("kimi-k2.5", "kimi-k2.6")) {
            return Options(listOf(ReasoningLevel.OFF, ReasoningLevel.AUTO), true)
        }
        val local = provider is ProviderSetting.LiteRtLocal || provider is ProviderSetting.LlamaCppLocal ||
            model.modelId.endsWith(".gguf", true) || model.modelId.endsWith(".litertlm", true)
        if (local) {
            val mandatory = model.modelId.contains("deepseek-r1", true)
            return Options(if (mandatory) listOf(ReasoningLevel.AUTO) else listOf(ReasoningLevel.OFF, ReasoningLevel.AUTO), true)
        }
        if (model.supportedParameters.isNotEmpty() && ModelAbility.REASONING !in model.abilities &&
            model.supportedParameters.none { it in setOf("reasoning", "reasoning_effort", "include_reasoning", "thinking") }) {
            return Options(listOf(ReasoningLevel.OFF), true)
        }
        if (model.type == ModelType.CHAT) {
            val family = familyLevels(model.modelId)
            if (family.isNotEmpty()) return Options(ReasoningLevel.entries.filter {
                it == ReasoningLevel.AUTO || it.effort in family
            }, true)
        }
        // A reasoning capability alone does not advertise configurable effort values.
        return Options(listOf(ReasoningLevel.AUTO), false)
    }
    /** User settings override advertised values. AUTO never becomes a fabricated effort on the wire. */
    fun selectable(model: Model?, provider: ProviderSetting? = null): List<ReasoningLevel> {
        if (model == null || model.type != ModelType.CHAT) return emptyList()
        val levels = forModel(model, provider).levels.filterNot { it == ReasoningLevel.AUTO }
        return levels.takeUnless { it == listOf(ReasoningLevel.OFF) && model.generation.enabledReasoningLevels == null &&
            model.supportedReasoningEfforts.isEmpty() && ModelAbility.REASONING !in model.abilities }.orEmpty()
    }

    fun canSend(model: Model): Boolean = when {
        model.generation.enabledReasoningLevels != null -> model.generation.enabledReasoningLevels.isNotEmpty()
        model.catalogReasoningDisabled -> false
        else -> ModelAbility.REASONING in model.abilities || selectable(model).isNotEmpty()
    }

    private val gpt = Regex("""^gpt-[56](?:[.-]|$)""")
    private val oSeries = Regex("""^o[134](?:-|$)""")
    internal fun familyLevels(raw: String): List<String> {
        val id = raw.lowercase().substringAfterLast('/').substringBefore(':')
        if (listOf("image", "audio", "realtime", "embedding", "transcribe", "tts", "non-thinking", "-chat").any { it in id }) return emptyList()
        return when {
            gpt.containsMatchIn(id) -> when {
                id.startsWith("gpt-5.1") -> listOf("none", "low", "medium", "high")
                id == "gpt-5" || id.startsWith("gpt-5-") -> listOf("minimal", "low", "medium", "high")
                "-pro" in id -> listOf("medium", "high", "xhigh")
                else -> listOf("none", "low", "medium", "high", "xhigh")
            }
            oSeries.containsMatchIn(id) && !id.startsWith("o1-mini") && !id.startsWith("o1-preview") -> listOf("low", "medium", "high")
            id.startsWith("gemini-3") -> when {
                "flash" in id -> listOf("minimal", "low", "medium", "high")
                "3.1" in id -> listOf("low", "medium", "high")
                else -> listOf("low", "high")
            }
            id.startsWith("gemini-2.5") || id.startsWith("gemini-") && "thinking" in id ->
                (if ("pro" in id) emptyList() else listOf("none")) + listOf("low", "medium", "high", "xhigh")
            id.startsWith("claude-") && ("thinking" in id || "opus-4" in id || "sonnet-4" in id) -> {
                val newerOpus = Regex("opus-4[.-][789]").containsMatchIn(id)
                listOf("none", "low", "medium", "high") +
                    (if (newerOpus) listOf("xhigh") else emptyList()) +
                    (if (newerOpus || "opus-4-6" in id || "opus-4.6" in id) listOf("max") else emptyList())
            }
            id.startsWith("deepseek-v4") -> listOf("none", "low", "high", "max")
            id.startsWith("deepseek-r1") -> listOf("low", "medium", "high")
            id.startsWith("qwen") && "thinking" in id -> listOf("low", "medium", "high", "xhigh")
            else -> emptyList()
        }
    }

    fun effective(model: Model?, provider: ProviderSetting?, requested: ReasoningLevel): ReasoningLevel {
        val options = forModel(model, provider).levels
        return requested.takeIf { it in options } ?: ReasoningLevel.AUTO.takeIf { it in options } ?: options.first()
    }
}
