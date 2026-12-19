package me.rerere.zeroagent.data.ai.tools

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import me.rerere.ai.ui.UIMessagePart

/** Limits automatic execution to local computations and explicitly additive or scoped memory calls. */
internal fun isSimpleConversationTool(tool: UIMessagePart.Tool): Boolean {
    if (ToolApprovalDefaults.isHardFloor(tool.toolName)) return false
    val args = runCatching { Json.parseToJsonElement(tool.input) as? JsonObject }.getOrNull() ?: return false
    if (tool.toolName in pureIds) return true
    fun text(key: String): String? = (args[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
    fun hasShortContent(): Boolean = text("content")?.let { it.isNotBlank() && it.length <= 4_096 } == true
    return when (tool.toolName) {
        "memory_index", "memory_read", "search_tools", "tool_open", "invoke_tool", "send_message",
        "get_time_info", "get_battery_status", "get_audio_info", "get_volume", "get_brightness",
        "get_android_platform", "get_device_memory", "get_network_health", "get_power_and_thermal_status",
        "get_display_configuration", "get_storage_info", "web_search", "world_bank_query" -> true
        "memory_tool" -> args.keys == setOf("action", "content") && text("action") == "create" && hasShortContent()
        "memory_write" -> args.keys.all { it in setOf("file", "content", "mode") } &&
            ("mode" !in args || text("mode") == "append") && hasShortContent() &&
            text("file")?.let { file ->
                ColdMemoryRules.isValidWriteName(file) && file.trim().let { name ->
                    !name.startsWith('.') && !name.startsWith("app-", ignoreCase = true) &&
                        !name.equals("AGENTS.md", ignoreCase = true) && !name.equals("CLAUDE.md", ignoreCase = true)
                }
            } == true
        else -> false
    }
}
