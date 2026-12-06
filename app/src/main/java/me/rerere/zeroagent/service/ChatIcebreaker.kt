package me.rerere.zeroagent.service

internal fun buildIcebreakerPrompt(agentName: String, persona: String, nickname: String, locale: String, localHour: Int): String =
    """
    Write one brief, natural first message for a chat room. In the person's language ($locale), greet them by their nickname if given and ask what they would like help with. Use plain text, no heading, no list, and no tools. Return only the message the person should see.

    Agent name: ${agentName.take(100)}
    Agent persona: ${persona.take(2_000)}
    User nickname: ${nickname.take(100)}
    Local hour (24-hour clock): $localHour
    """.trimIndent()
