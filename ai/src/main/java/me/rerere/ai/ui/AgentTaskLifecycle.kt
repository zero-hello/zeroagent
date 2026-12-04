package me.rerere.ai.ui

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import me.rerere.ai.util.HttpException

const val REJECTED_GEMINI_HISTORY = "provider_tool_history_rejected"
private const val UNKNOWN_TOOL_OUTCOME = "interrupted_unknown_outcome"
private val observationTools = setOf("browser_observe", "browser_get_state", "read_window_tree", "get_screen")
private val machineCode = Regex("[a-z][a-z0-9_]{0,63}")

val AgentTaskPhase.isTerminal: Boolean
    get() = this == AgentTaskPhase.COMPLETED || this == AgentTaskPhase.CANCELLED || this == AgentTaskPhase.FAILED

/** Commit completed siblings before selecting the action that currently owns the task. */
fun AgentTaskCheckpoint.updateFromTools(tools: List<UIMessagePart.Tool>, mode: String): AgentTaskCheckpoint {
    if (phase.isTerminal) return this
    if (tools.isEmpty()) return this
    val outcomes = tools.filter { it.isExecuted }.fold(this) { checkpoint, tool ->
        val failure = tool.checkpointFailure()
        val succeeded = failure == null && tool.executionStartedAt != null
        checkpoint.copy(
            phase = AgentTaskPhase.PLANNING,
            actionId = tool.toolCallId,
            lastCompletedActionId = if (succeeded) tool.toolCallId else checkpoint.lastCompletedActionId,
            observationId = if (succeeded && tool.toolName in observationTools) tool.toolCallId else checkpoint.observationId,
            failureCode = failure,
        )
    }
    val current = tools.firstOrNull { it.isInterruptedAttempt } ?: tools.firstOrNull { it.isPending }
    if (current == null) return outcomes.copy(accessMode = mode)
    val nextPhase = when {
        current.isPending && current.toolName == "ask_user" -> AgentTaskPhase.WAITING_USER
        current.isPending -> AgentTaskPhase.WAITING_PERMISSION
        phase == AgentTaskPhase.USER_TAKEOVER -> phase
        current.toolName in observationTools -> AgentTaskPhase.OBSERVING
        else -> AgentTaskPhase.EXECUTING
    }
    return outcomes.copy(phase = nextPhase, actionId = current.toolCallId, accessMode = mode)
}

private fun UIMessagePart.Tool.checkpointFailure(): String? {
    val denied = approvalState as? ToolApprovalState.Denied
    if (denied != null) {
        return if (denied.reason.startsWith("$UNKNOWN_TOOL_OUTCOME:")) UNKNOWN_TOOL_OUTCOME else "tool_denied"
    }
    for (part in output) {
        val text = (part as? UIMessagePart.Text)?.text ?: continue
        if (text.length > 65_536 || !text.trimStart().startsWith('{') || !text.contains("\"error\"")) continue
        val envelope = runCatching { Json.parseToJsonElement(text) as? JsonObject }.getOrNull() ?: continue
        val error = envelope["error"] ?: continue
        val code = (error as? JsonPrimitive)?.contentOrNull
        if (code != null && machineCode.matches(code)) return code
        return "tool_failed"
    }
    return null
}

fun isRejectedGeminiToolHistory(error: Throwable): Boolean = generateSequence(error) { it.cause }
    .take(8)
    .filterIsInstance<HttpException>()
    .any { it.statusCode == 400 && it.errorCode == "INVALID_THOUGHT_SIGNATURE" }

fun AgentTaskCheckpoint.finish(cause: Throwable?): AgentTaskCheckpoint = when {
    phase.isTerminal -> this
    cause is CancellationException -> copy(
        phase = AgentTaskPhase.INTERRUPTED_RECOVERABLE,
        failureCode = if (phase == AgentTaskPhase.EXECUTING) UNKNOWN_TOOL_OUTCOME else "generation_interrupted",
    )
    cause != null -> copy(
        phase = AgentTaskPhase.INTERRUPTED_RECOVERABLE,
        failureCode = when {
            isRejectedGeminiToolHistory(cause) -> REJECTED_GEMINI_HISTORY
            cause is HttpException -> cause.statusCode?.let { "provider_http_$it" } ?: "provider_request_failed"
            else -> "generation_interrupted"
        },
    )
    phase == AgentTaskPhase.WAITING_USER || phase == AgentTaskPhase.WAITING_PERMISSION -> this
    phase == AgentTaskPhase.EXECUTING -> copy(phase = AgentTaskPhase.INTERRUPTED_RECOVERABLE, failureCode = UNKNOWN_TOOL_OUTCOME)
    phase == AgentTaskPhase.USER_TAKEOVER || phase == AgentTaskPhase.OBSERVING ->
        copy(phase = AgentTaskPhase.INTERRUPTED_RECOVERABLE, failureCode = "generation_interrupted")
    failureCode != null -> copy(phase = AgentTaskPhase.FAILED)
    else -> copy(phase = AgentTaskPhase.COMPLETED)
}

fun AgentTaskCheckpoint.restoreAfterProcessDeath(): AgentTaskCheckpoint = when (phase) {
    AgentTaskPhase.EXECUTING -> copy(phase = AgentTaskPhase.INTERRUPTED_RECOVERABLE, failureCode = UNKNOWN_TOOL_OUTCOME)
    AgentTaskPhase.PLANNING, AgentTaskPhase.OBSERVING, AgentTaskPhase.USER_TAKEOVER ->
        copy(phase = AgentTaskPhase.INTERRUPTED_RECOVERABLE, failureCode = "process_interrupted")
    else -> this
}
