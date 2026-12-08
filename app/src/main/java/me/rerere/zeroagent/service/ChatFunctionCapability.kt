package me.rerere.zeroagent.service

import me.rerere.ai.provider.Model
import me.rerere.ai.util.HttpException

private val solModel = Regex("(?:[^/]+/)?gpt-6\\.2-sol(?:-\\d{4}-\\d{2}-\\d{2})?", RegexOption.IGNORE_CASE)

internal fun Model.supportsCompatibleFunctionCalls(): Boolean =
    supportedParameters.any { it.equals("tools", ignoreCase = true) || it.equals("functions", ignoreCase = true) } ||
        solModel.matches(modelId)

internal fun Throwable?.rejectsFunctionTools(): Boolean {
    val failure = generateSequence(this) { it.cause }.filterIsInstance<HttpException>().firstOrNull() ?: return false
    if (failure.statusCode != 400 && failure.statusCode != 422) return false
    val message = failure.message.orEmpty().lowercase()
    val mentionsTools = "tools" in message || "function calling" in message || "tool use" in message
    return mentionsTools && ("not supported" in message || "does not support" in message || "unsupported" in message ||
        "unknown parameter" in message || "unrecognized" in message)
}
