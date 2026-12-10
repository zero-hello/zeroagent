package me.rerere.zeroagent.data.provider

import kotlin.random.Random
import kotlin.time.TimeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import me.rerere.ai.core.ReasoningLevel
import me.rerere.ai.provider.Modality
import me.rerere.ai.provider.Model
import me.rerere.ai.provider.ModelType
import me.rerere.ai.provider.ProviderManager
import me.rerere.ai.provider.ProviderSetting
import me.rerere.ai.provider.TextGenerationParams
import me.rerere.ai.registry.ModelRegistry
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessagePart
import me.rerere.ai.util.HttpException

/** Verifies the unsaved form without changing active settings. */
internal class ProviderReplyVerifier(
    private val listModels: suspend (ProviderSetting) -> List<Model>,
    private val requestReply: suspend (ProviderSetting, Model) -> String,
    private val random: Random = Random.Default,
) {
    constructor(manager: ProviderManager) : this(
        listModels = { form -> manager.getProviderByType(form).listModels(form) },
        requestReply = { form, model ->
            val probeModel = if (form is ProviderSetting.Google) {
                model.copy(abilities = model.abilities + ModelRegistry.MODEL_ABILITIES.getData(model.modelId))
            } else model
            val response = manager.getProviderByType(form).generateText(
                providerSetting = form,
                messages = listOf(UIMessage.user("請只回覆 OK")),
                params = TextGenerationParams(
                    model = probeModel.copy(tools = emptySet()),
                    maxTokens = 16,
                    reasoningLevel = ReasoningLevel.OFF,
                    textToolCallParsing = false,
                    customHeaders = model.customHeaders,
                ),
            )
            response.message.parts.filterIsInstance<UIMessagePart.Text>().joinToString("") { it.text }
        },
    )

    sealed interface Result {
        data class Verified(val model: Model, val latencyMs: Long) : Result
        data class Failed(val attempts: List<Attempt>, val discovery: Diagnostic? = null) : Result
    }

    data class Diagnostic(val httpStatus: Int?, val reason: String)
    data class Attempt(val modelId: String, val diagnostic: Diagnostic)
    data class Progress(val modelId: String, val index: Int, val total: Int, val previous: Attempt?)

    suspend fun refresh(form: ProviderSetting): List<Model> = withTimeoutOrNull(15_000) {
        listModels(form)
    } ?: throw IllegalStateException("Model list request timed out")

    suspend fun verify(
        form: ProviderSetting,
        explicit: Model? = null,
        onProgress: (Progress) -> Unit = {},
    ): Result {
        var discovery: Diagnostic? = null
        val configured = form.models.associateBy(Model::modelId)
        val gemini = form is ProviderSetting.Google
        val qualified = if (explicit != null) listOf(explicit) else {
            val remote = try {
                refresh(form)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                discovery = diagnose(form, null, error)
                emptyList()
            }
            if (gemini) remote.filter(::isGeminiTextModel)
            else remote.filter(::canReply).ifEmpty { form.models.filter(::canReply) }.ifEmpty { recommendedChatModels(form) }
        }.distinctBy(Model::modelId)
        val pool = qualified.associateBy(Model::modelId)
        val ordered = when {
            explicit != null -> qualified
            gemini -> qualified.shuffled(random).sortedWith(geminiPriority)
            else -> qualified.shuffled(random)
        }
        val remaining = ArrayDeque(ordered)
        val limit = minOf(ordered.size, MAX_ATTEMPTS)
        val failures = mutableListOf<Attempt>()
        val attempted = mutableSetOf<String>()
        repeat(limit) { index ->
            val candidate = remaining.removeFirst()
            attempted.add(candidate.modelId)
            val model = if (explicit != null) candidate else configured[candidate.modelId]?.takeIf(::canReply) ?: candidate
            val safeModelId = sanitize(form, model, model.modelId)
            onProgress(Progress(safeModelId, index + 1, limit, failures.lastOrNull()))
            val started = TimeSource.Monotonic.markNow()
            val failure = try {
                when (withTimeoutOrNull(15_000) { requestReply(form, model).trim() }) {
                    "OK" -> return Result.Verified(model, started.elapsedNow().inWholeMilliseconds)
                    null -> Diagnostic(null, "Model reply request timed out")
                    else -> Diagnostic(null, "The model did not reply with exactly OK")
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                val diagnostic = diagnose(form, model, error)
                if (gemini && explicit == null && diagnostic.httpStatus == 404) {
                    val id = geminiReplacement.find(diagnostic.reason)?.groupValues?.get(1)
                    val replacement = id?.let(pool::get)
                    if (replacement != null && replacement.modelId !in attempted && remaining.remove(replacement)) {
                        remaining.addFirst(replacement)
                    }
                }
                diagnostic
            }
            failures += Attempt(safeModelId, failure)
        }
        return Result.Failed(failures.toList(), discovery)
    }

    fun diagnose(form: ProviderSetting, model: Model?, error: Exception): Diagnostic {
        val typed = generateSequence<Throwable>(error) { it.cause }.filterIsInstance<HttpException>().firstOrNull()
        val reason = typed?.message ?: error.message ?: error.javaClass.simpleName
        val status = typed?.statusCode ?: transportPrefix.find(reason)?.groupValues?.get(1)?.toIntOrNull()
        return Diagnostic(status, sanitize(form, model, reason))
    }

    private fun sanitize(form: ProviderSetting, model: Model?, message: String): String {
        val key = when (form) {
            is ProviderSetting.OpenAI -> form.apiKey
            is ProviderSetting.Claude -> form.apiKey
            is ProviderSetting.Google -> form.apiKey
            else -> ""
        }
        val headers = form.customHeaders + model?.customHeaders.orEmpty()
        val secretValues = buildList {
            add(key)
            addAll(key.lines())
            addAll(headers.map { it.value })
            if (form is ProviderSetting.Google) add(form.privateKey)
        }.map(String::trim).filter(String::isNotEmpty).distinct().sortedByDescending(String::length)
        return secretValues.fold(message) { text, secret -> text.replace(secret, "[redacted]") }
            .replace(querySecret, "$1[redacted]")
            .replace(bearerSecret, "$1[redacted]")
            .replace(controlCharacters, " ")
            .take(800)
    }

    companion object {
        private const val MAX_ATTEMPTS = 3
        private val geminiId = Regex("^gemini-([0-9]+)(?:\\.([0-9]+))?-[a-z0-9][a-z0-9.-]*$", RegexOption.IGNORE_CASE)
        private val geminiAliases = setOf("gemini-flash-latest", "gemini-flash-lite-latest", "gemini-pro-latest")
        private val geminiExcluded = listOf(
            "lyria", "nano-banana", "veo", "imagen", "embedding", "aqa", "tts", "audio", "image", "live",
            "robotics", "computer-use", "antigravity", "learnlm", "gemma", "deprecated", "legacy",
        )
        private val geminiReplacement = Regex(
            "(?:use|switch to|try|replace (?:it )?with)\\s+[`'\"]?models/([a-z0-9][a-z0-9.-]*[a-z0-9])",
            RegexOption.IGNORE_CASE,
        )
        private fun isGeminiTextModel(model: Model): Boolean {
            val id = model.modelId.lowercase()
            return canReply(model) && (geminiId.matches(id) || id in geminiAliases) &&
                !id.startsWith("gemini-2.5-") && id != "gemini-4-argon" && geminiExcluded.none(id::contains)
        }

        private val geminiPriority = compareByDescending<Model> {
            val id = it.modelId.lowercase()
            "preview" !in id && "experimental" !in id && !id.endsWith("-exp")
        }.thenByDescending {
            val id = it.modelId.lowercase()
            when {
                "flash-lite" in id -> 2
                "flash" in id -> 1
                else -> 0
            }
        }.thenByDescending {
            geminiId.matchEntire(it.modelId)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        }.thenByDescending {
            geminiId.matchEntire(it.modelId)?.groupValues?.get(2)?.toIntOrNull() ?: 0
        }

        private val excludedModel = Regex("(?:^|[^a-z0-9])(?:embed(?:ding|dings)?|tts|whisper|dall[-_.]?e|imagen|moderation|transcrib(?:e|er)|transcription|rerank|realtime|audio|image)(?:$|[^a-z0-9])", RegexOption.IGNORE_CASE)
        private val transportPrefix = Regex("^(?:Failed to get (?:models|response): |HTTP |[A-Za-z]+ HTTP )([45][0-9]{2})\\b")
        private val querySecret = Regex("([?&](?:key|api[_-]?key|access_token|refresh_token)=)[^\\s&]+", RegexOption.IGNORE_CASE)
        private val bearerSecret = Regex("(Bearer\\s+)[A-Za-z0-9._~+/=-]+", RegexOption.IGNORE_CASE)
        private val controlCharacters = Regex("[\\r\\n\\p{Cc}]")

        private fun recommendedChatModels(form: ProviderSetting): List<Model> {
            val ids = when (form) {
                is ProviderSetting.Google -> emptyList()
                is ProviderSetting.Claude -> if (form.baseUrl.contains("api.anthropic.com")) listOf("claude-haiku-4-5") else emptyList()
                is ProviderSetting.OpenAI -> when (runCatching { java.net.URI(form.baseUrl).host }.getOrNull()) {
                    "api.openai.com" -> listOf("gpt-4.1-mini", "gpt-4o-mini")
                    "api.deepseek.com" -> listOf("deepseek-chat")
                    "api.x.ai" -> listOf("grok-3-mini")
                    "api.cohere.com", "api.cohere.ai" -> listOf("command-a-03-2025", "command-r-08-2024")
                    "openrouter.ai" -> listOf("openai/gpt-4.1-mini")
                    else -> emptyList()
                }
                else -> emptyList()
            }
            return ids.map { Model(modelId = it, displayName = it) }
        }

        fun canReply(model: Model): Boolean = model.modelId.isNotBlank() &&
            model.type == ModelType.CHAT && Modality.TEXT in model.inputModalities &&
            Modality.TEXT in model.outputModalities && !excludedModel.containsMatchIn(model.modelId)
    }
}
