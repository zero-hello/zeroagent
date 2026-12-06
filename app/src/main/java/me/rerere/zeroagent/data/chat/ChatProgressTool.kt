package me.rerere.zeroagent.data.chat

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import me.rerere.ai.core.InputSchema
import me.rerere.ai.core.Tool
import me.rerere.ai.ui.UIMessagePart

internal object ChatProgressTool {
    const val NAME = "send_message"
    private const val MAX_LENGTH = 280
    private const val OPEN = "chat-progress: "

    val tool = Tool(
        name = NAME,
        description = "Show a short progress update to the user in this conversation. Use before a long tool task or to report a meaningful milestone. This does not finish the turn or send a message to an external recipient.",
        parameters = {
            InputSchema.Obj(
                properties = buildJsonObject {
                    put("content", buildJsonObject {
                        put("type", "string")
                        put("description", "One brief update in the user's language")
                        put("maxLength", MAX_LENGTH)
                    })
                },
                required = listOf("content"),
            )
        },
        execute = { input ->
            val content = (input as? JsonObject)?.get("content")?.let { it as? JsonPrimitive }
                ?.takeIf { it.isString }?.contentOrNull?.trim()
            if (content.isNullOrEmpty() || content.length > MAX_LENGTH) {
                listOf(UIMessagePart.Text("Provide a nonempty content string of at most $MAX_LENGTH characters."))
            } else {
                listOf(UIMessagePart.Text(OPEN + content))
            }
        },
    )

    fun displayText(part: UIMessagePart.Tool): String? {
        if (part.toolName != NAME) return null
        val result = (part.output.singleOrNull() as? UIMessagePart.Text)?.text ?: return null
        return result.takeIf { it.startsWith(OPEN) }?.removePrefix(OPEN)?.takeIf { it.isNotBlank() }
    }
}
