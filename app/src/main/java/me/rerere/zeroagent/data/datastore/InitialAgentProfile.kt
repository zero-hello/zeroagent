package me.rerere.zeroagent.data.datastore

import me.rerere.zeroagent.data.model.Avatar
import me.rerere.zeroagent.service.FIRST_PRIMARY_NAMING_PROMPT

/** Promotes the built-in starter profile without creating another profile or conversation. */
internal fun Settings.prepareInitialAgent(): Settings {
    val profiles = assistants.ifEmpty { DEFAULT_ASSISTANTS }
    val existingPrimary = profiles.firstOrNull { it.id == primaryChatAgentId && it.isChatAgent }
    if (existingPrimary != null) return this
    val storedDefault = profiles.firstOrNull { it.id == DEFAULT_ASSISTANT_ID }
    val starter = storedDefault ?: DEFAULT_ASSISTANTS.first { it.id == DEFAULT_ASSISTANT_ID }
    val promoted = starter.copy(
        name = starter.name.ifBlank { "ZeroAgent" },
        avatar = if (starter.avatar == Avatar.Dummy) Avatar.Character(0) else starter.avatar,
        systemPrompt = listOf(starter.systemPrompt, FIRST_PRIMARY_NAMING_PROMPT).filter(String::isNotBlank)
            .distinct().joinToString("\n\n"),
        isChatAgent = true,
        icebreakerPending = starter.primaryConversationId == null,
    )
    return copy(
        primaryChatAgentId = promoted.id,
        assistantId = promoted.id,
        assistants = if (storedDefault == null) profiles + promoted else profiles.map {
            if (it.id == promoted.id) promoted else it
        },
    )
}
