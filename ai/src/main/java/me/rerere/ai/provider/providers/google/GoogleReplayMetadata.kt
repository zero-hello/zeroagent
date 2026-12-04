package me.rerere.ai.provider.providers.google

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import me.rerere.ai.ui.UIMessagePart
import me.rerere.ai.util.HttpException
import me.rerere.ai.util.json
import me.rerere.ai.util.parseErrorDetail

/** The locally generated response ID distinguishes consecutive tool rounds in one chat bubble. */
internal fun UIMessagePart.withGoogleResponseId(responseId: String): UIMessagePart {
    val metadata = JsonObject(metadata.orEmpty() + ("googleResponseId" to JsonPrimitive(responseId)))
    return when (this) {
        is UIMessagePart.Text -> copy(metadata = metadata)
        is UIMessagePart.Reasoning -> copy(metadata = metadata)
        is UIMessagePart.Tool -> copy(metadata = metadata)
        is UIMessagePart.ServerTool -> copy(metadata = metadata)
        is UIMessagePart.Image -> copy(metadata = metadata)
        else -> this
    }
}

internal fun UIMessagePart.hasGoogleThoughtSignature(): Boolean =
    (metadata?.get("thoughtSignature") as? JsonPrimitive)?.isString == true

internal fun googleHttpFailure(status: Int, body: String?): HttpException {
    val remote = body?.let {
        runCatching { json.parseToJsonElement(it).parseErrorDetail(statusCode = status) }.getOrNull()
    }
    if (status == 400 && remote?.message.orEmpty().contains("thought[ _]?signature".toRegex(RegexOption.IGNORE_CASE))) {
        return HttpException(
            message = "Gemini could not read the previous tool turn's thought signature.",
            statusCode = status,
            errorCode = "INVALID_THOUGHT_SIGNATURE",
        )
    }
    return remote ?: HttpException("Gemini HTTP $status", statusCode = status)
}
