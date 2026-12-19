package me.rerere.zeroagent.data.datastore

import me.rerere.zeroagent.data.ai.prompts.DEFAULT_COMPRESS_PROMPT
import me.rerere.zeroagent.data.ai.prompts.DEFAULT_OCR_PROMPT
import me.rerere.zeroagent.data.ai.prompts.DEFAULT_SUGGESTION_PROMPT
import me.rerere.zeroagent.data.ai.prompts.DEFAULT_TITLE_PROMPT
import me.rerere.zeroagent.data.ai.prompts.DEFAULT_TRANSLATION_PROMPT

// Migration fingerprint only. Never bind this text to an editor or a provider setting.
internal val LEGACY_ASSISTANT_PROMPT = """
            You are a helpful assistant, called {{char}}, based on model {{model_name}}.

            ## Info
            - Date: {{cur_date}}
            - Locale: {{locale}}
            - Timezone: {{timezone}}
            - Device Info: {{device_info}}
            - System Version: {{system_version}}
            - User Nickname: {{user}}

            ## Hint
            - If the user does not specify a language, reply in the user's primary language.
            - Remember to use Markdown syntax for formatting, and use latex for mathematical expressions.
        """.trimIndent()

internal fun String.withoutFactoryPrompt(default: String = LEGACY_ASSISTANT_PROMPT): String {
    if (isBlank()) return ""
    fun normalized(value: String) = value.lineSequence().map { it.trim() }.filter { it.isNotBlank() }.joinToString("\n")
    return if (this == default || normalized(this) == normalized(default)) "" else this
}

internal fun Settings.userPromptsOnly(): Settings {
    if (init) return this
    return copy(
        assistants = assistants.map { agent ->
            val prompt = agent.systemPrompt.withoutFactoryPrompt()
            if (prompt == agent.systemPrompt) agent else agent.copy(systemPrompt = prompt)
        },
        providers = providers.map { provider ->
            if (provider.models.none { it.generation.systemPrompt.isNotEmpty() }) return@map provider
            provider.copyProvider(models = provider.models.map { model ->
                val prompt = model.generation.systemPrompt.withoutFactoryPrompt()
                if (prompt == model.generation.systemPrompt) model else model.copy(generation = model.generation.copy(systemPrompt = prompt))
            })
        },
        searchServices = searchServices.map { options ->
            if (options !is me.rerere.search.SearchServiceOptions.GrokOptions || options.systemPrompt.isBlank()) options
            else options.copy(systemPrompt = options.systemPrompt.withoutFactoryPrompt(
                "You are a helpful search assistant. Search the web to find accurate and up-to-date information for the user's query. Provide a comprehensive answer with citations.",
            ))
        },
        titlePrompt = titlePrompt.withoutFactoryPrompt(DEFAULT_TITLE_PROMPT),
        translatePrompt = translatePrompt.withoutFactoryPrompt(DEFAULT_TRANSLATION_PROMPT),
        suggestionPrompt = suggestionPrompt.withoutFactoryPrompt(DEFAULT_SUGGESTION_PROMPT),
        ocrPrompt = ocrPrompt.withoutFactoryPrompt(DEFAULT_OCR_PROMPT),
        compressPrompt = compressPrompt.withoutFactoryPrompt(DEFAULT_COMPRESS_PROMPT),
    )
}
