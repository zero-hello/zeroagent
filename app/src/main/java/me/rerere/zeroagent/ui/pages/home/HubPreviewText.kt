package me.rerere.zeroagent.ui.pages.home

// Presentation only. Keep inline code, identifiers and the message stored in the conversation intact.
private val blockPrefix = Regex("""(?m)^\s*(?:#{1,6}\s+|>\s*|[-+*]\s+|\d+\.\s+)""")
private val formatting = Regex("""`([^`]+)`|!?(?:\[([^]]+)])\([^)]+\)|(?<![a-zA-Z0-9])(_{1,2})(?=\S)(.+?)\3(?![a-zA-Z0-9])|(\*{1,3}|~~)(?=\S)(.+?)\5""")
private val space = Regex("""\s+""")

internal fun hubPreviewText(message: String): String {
    val plain = formatting.replace(message.replace(blockPrefix, "")) { match ->
        val groups = match.groups
        groups[1]?.value ?: groups[2]?.value ?: groups[4]?.value ?: groups[6]!!.value
    }
    return plain.replace(space, " ").trim()
}
