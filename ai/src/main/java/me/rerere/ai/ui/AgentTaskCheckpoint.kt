package me.rerere.ai.ui

import kotlinx.serialization.Serializable
import kotlin.uuid.Uuid

@Serializable
data class AgentTaskCheckpoint(
    val taskId: Uuid = Uuid.random(),
    val phase: AgentTaskPhase = AgentTaskPhase.PLANNING,
    val actionId: String? = null,
    val observationId: String? = null,
    val lastCompletedActionId: String? = null,
    val accessMode: String? = null,
    val failureCode: String? = null,
)

@Serializable
enum class AgentTaskPhase {
    PLANNING,
    WAITING_PERMISSION,
    EXECUTING,
    OBSERVING,
    WAITING_USER,
    USER_TAKEOVER,
    INTERRUPTED_RECOVERABLE,
    COMPLETED,
    CANCELLED,
    FAILED,
}
