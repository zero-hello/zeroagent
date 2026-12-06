package me.rerere.zeroagent.service

internal fun buildIcebreakerPrompt(
    agentName: String,
    persona: String,
    nickname: String,
    locale: String,
    localHour: Int,
    firstPrimary: Boolean = false,
): String {
    val greeting = if (firstPrimary) {
        """
        Introduce yourself as $agentName. Briefly describe remembering preferences, scheduled automations, reading images and files, connecting Gmail and Google Calendar when authorized, and collaborating with other agents. Warmly ask what name the person would like to call you. Let them know keeping your current name is fine.
        """.trimIndent()
    } else "Ask what they would like help with."
    return """
        Write one brief, natural first message for a chat room. In the person's language ($locale), greet them by their nickname if given. $greeting Use plain text, no heading, no list, and no tools. Return only the message the person should see.

        Agent name: ${agentName.take(100)}
        Agent persona: ${persona.take(2_000)}
        User nickname: ${nickname.take(100)}
        Local hour (24-hour clock): $localHour
    """.trimIndent()
}

internal const val FIRST_PRIMARY_NAMING_PROMPT = "When you ask what name the user wants to call you, use the meaning of their reply to decide what they want. If they give you a new name, call update_agent_profile with only the new name, then confirm naturally. If they want to keep your current name or have not offered a new one, keep it and continue naturally. Never infer a new name without the user's intent."
