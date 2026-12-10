package me.rerere.zeroagent.data.ai.tools.local

import java.time.Instant
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.uuid.Uuid
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import me.rerere.ai.core.InputSchema
import me.rerere.ai.core.Tool
import me.rerere.ai.ui.UIMessagePart
import me.rerere.zeroagent.data.datastore.SettingsStore
import me.rerere.zeroagent.data.model.Avatar
import me.rerere.zeroagent.data.db.entity.ScheduledJobEntity
import me.rerere.zeroagent.data.repository.MemoryRepository
import me.rerere.zeroagent.data.repository.ScheduledJobRepository
import me.rerere.zeroagent.service.CronJobScheduler

internal fun agentProfileTools(
    id: Uuid,
    settings: SettingsStore,
    memories: MemoryRepository,
    jobs: ScheduledJobRepository,
    scheduler: CronJobScheduler,
): List<Tool> = listOf(
    agentTool("update_agent_profile", "Update your own name, instructions, or character avatar only at the user's request. " +
        "avatar_character is the zero-based character number, 0 to 23.",
        mapOf("name" to "string", "instructions" to "string", "avatar_character" to "integer"), emptyList()) { input ->
        val name = input.string("name")?.trim()
        val instructions = input.string("instructions")
        val character = (input["avatar_character"] as? JsonPrimitive)?.intOrNull
        require("avatar_character" !in input || (character != null && character in 0..23)) { "Avatar character must be an integer from 0 to 23." }
        require(name != null || instructions != null || character != null) { "Provide a name, instructions, or avatar character." }
        require(name == null || (name.isNotBlank() && name.length <= 80)) { "Name must contain 1–80 characters." }
        require(instructions == null || instructions.length <= 12_000) { "Instructions exceed 12,000 characters." }
        settings.update { current ->
            require(current.assistants.any { it.id == id && it.isChatAgent }) { "Agent no longer exists." }
            current.copy(assistants = current.assistants.map { agent ->
                if (agent.id == id) agent.copy(
                    name = name ?: agent.name,
                    systemPrompt = instructions ?: agent.systemPrompt,
                    avatar = character?.let { Avatar.Character(it) } ?: agent.avatar,
                ) else agent
            })
        }
        buildJsonObject { name?.let { put("name", it) }; put("updated", true) }
    },
    agentTool("save_agent_memory", "Save a durable fact or user preference to your private memory.",
        mapOf("content" to "string")) { input ->
        val content = input.string("content")?.trim().orEmpty()
        require(content.isNotBlank() && content.length <= 4000) { "Memory must contain 1–4,000 characters." }
        val memory = memories.addMemory(id.toString(), content)
        buildJsonObject { put("id", memory.id) }
    },
    agentTool("delete_agent_memory", "Delete one of your own private memories by its ID.",
        mapOf("id" to "integer")) { input ->
        val memoryId = (input["id"] as? JsonPrimitive)?.intOrNull
        require(memoryId != null && memories.deleteOwnedMemory(id.toString(), memoryId)) { "Memory not found." }
        buildJsonObject { put("deleted", true) }
    },
    agentTool("create_agent_automation", "Schedule your own background prompt at the user's request. " +
        "schedule_type and time_or_interval: daily HH:mm, weekly MON HH:mm, interval 2h, once ISO-8601 instant.",
        mapOf("title" to "string", "schedule_type" to "string", "time_or_interval" to "string", "prompt" to "string")) { input ->
        val job = createAgentScheduledJob(id, input.string("title").orEmpty(), input.string("schedule_type").orEmpty(),
            input.string("time_or_interval").orEmpty(), input.string("prompt").orEmpty())
        jobs.upsert(job)
        scheduler.schedule(job)
        buildJsonObject { put("id", job.id); put("scheduled", true) }
    },
    agentTool("toggle_agent_automation", "Enable or pause one of your own background automations at the user's request.",
        mapOf("id" to "string", "enabled" to "boolean")) { input ->
        val job = jobs.getById(input.string("id").orEmpty())?.takeIf { it.assistantId == id.toString() }
        require(job != null) { "Automation not found." }
        val enabled = (input["enabled"] as? JsonPrimitive)?.booleanOrNull
        require(enabled != null) { "Provide enabled as true or false." }
        val updated = job.copy(enabled = enabled, nextRunAtMs = null)
        require(!enabled || CronJobScheduler.nextRunMs(updated, System.currentTimeMillis()) != null) {
            "This automation has no future run. Create a new schedule."
        }
        jobs.update(updated)
        if (enabled) scheduler.schedule(updated) else scheduler.cancel(job.id)
        buildJsonObject { put("enabled", enabled) }
    },
    agentTool("delete_agent_automation", "Delete one of your own background automations at the user's request.",
        mapOf("id" to "string")) { input ->
        val job = jobs.getById(input.string("id").orEmpty())?.takeIf { it.assistantId == id.toString() }
        require(job != null) { "Automation not found." }
        jobs.deleteById(job.id)
        scheduler.cancelIncludingManual(job.id)
        buildJsonObject { put("deleted", true) }
    },
)

private fun JsonObject.string(name: String): String? = (get(name) as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull

private fun agentTool(
    name: String,
    description: String,
    types: Map<String, String>,
    required: List<String> = types.keys.toList(),
    execute: suspend (JsonObject) -> JsonObject,
): Tool = Tool(name, description, parameters = {
    InputSchema.Obj(buildJsonObject {
        types.forEach { (key, value) -> put(key, buildJsonObject { put("type", value) }) }
    }, required)
}, execute = { input: JsonElement ->
    val result = try {
        require(input is JsonObject) { "Expected an object." }
        execute(input)
    } catch (failure: IllegalArgumentException) {
        buildJsonObject { put("error", "invalid_input"); put("detail", failure.message.orEmpty()) }
    }
    listOf(UIMessagePart.Text(result.toString()))
})

internal fun createAgentScheduledJob(
    id: Uuid,
    title: String,
    type: String,
    timing: String,
    prompt: String,
    now: Long = System.currentTimeMillis(),
): ScheduledJobEntity {
    require(title.isNotBlank() && title.length <= 80) { "Title must contain 1–80 characters." }
    require(prompt.isNotBlank() && prompt.length <= 4000) { "Prompt must contain 1–4,000 characters." }
    var once: Long? = null
    var cron: String? = null
    var intervalHours: Int? = null
    fun fitClock(time: String): LocalTime = runCatching {
        require(time.matches(Regex("[0-2]\\d:[0-5]\\d")))
        LocalTime.parse(time, DateTimeFormatter.ISO_LOCAL_TIME)
    }.getOrElse { throw IllegalArgumentException("Enter a time in HH:mm format.") }
    when (type) {
        "daily" -> fitClock(timing).let { cron = "${it.minute} ${it.hour} * * *" }
        "weekly" -> {
            val (day, time) = timing.split(' ', limit = 2).takeIf { it.size == 2 }
                ?: throw IllegalArgumentException("Use a weekday and time, such as MON 08:30.")
            val weekday = day.uppercase(Locale.ROOT)
            require(weekday in setOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")) { "Use MON through SUN." }
            fitClock(time).let { cron = "${it.minute} ${it.hour} * * $weekday" }
        }
        "interval" -> {
            intervalHours = timing.trim().removeSuffix("h").toIntOrNull()
            require(intervalHours != null && intervalHours in 1..720) { "Enter 1–720 hours, such as 2h." }
        }
        "once" -> {
            once = runCatching { Instant.parse(timing).toEpochMilli() }.getOrNull()
            require(once != null && once > now) { "Enter a future ISO-8601 date and time with an offset." }
        }
        else -> throw IllegalArgumentException("Choose daily, weekly, interval or once.")
    }
    return ScheduledJobEntity(
        id = Uuid.random().toString(), name = title.trim(), assistantId = id.toString(),
        scheduleType = if (once != null) "once" else if (intervalHours != null) "agent_interval" else "cron",
        atUnixMs = once, cronExpression = cron, intervalSeconds = intervalHours?.times(3600), prompt = prompt.trim(),
        createdAtMs = now,
    )
}
