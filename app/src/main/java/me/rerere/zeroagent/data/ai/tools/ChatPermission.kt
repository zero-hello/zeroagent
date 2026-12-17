package me.rerere.zeroagent.data.ai.tools

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import me.rerere.ai.ui.UIMessagePart
import kotlin.uuid.Uuid

internal const val CHAT_APPROVAL_METADATA = "zeroagent.chat_approval"

internal enum class ChatPermission(val question: String) {
    ExternalApp("可以讓我開啟這個外部 App 嗎？"),
}

internal fun chatPermission(tool: String): ChatPermission? = when (tool) {
    "launch_app", "launch_activity" -> ChatPermission.ExternalApp
    else -> null
}

internal fun chatApprovalTarget(tool: UIMessagePart.Tool): String? {
    val input = runCatching { Json.parseToJsonElement(tool.input) as? JsonObject }.getOrNull() ?: return null
    fun text(key: String) = (input[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull?.trim()?.takeIf { it.isNotBlank() }
    return if (chatPermission(tool.toolName) == ChatPermission.ExternalApp) {
        text("package_name") ?: text("app_name") ?: text("package") ?: text("app")
    } else null
}

internal fun chatApprovalKey(agentId: Uuid, permission: ChatPermission, target: String) = "$agentId|${permission.name}|$target"

internal fun isChatApprovalReply(text: String): Boolean {
    val reply = text.trim().trimEnd('。', '！', '!', '.', '，', ',').trim().lowercase()
    return reply in setOf("好", "好的", "好啊", "可以", "行", "沒問題", "沒问题", "同意", "可以啊", "好，請幫我", "以後這類都可以直接幫我查", "yes", "yes please", "go ahead", "sure", "ok", "okay")
}

internal fun revokedChatPermissions(text: String): Set<ChatPermission> {
    val reply = text.trim().lowercase()
    if (!reply.startsWith("以後不要") && !reply.startsWith("撤銷") && !reply.startsWith("取消授權") &&
        !reply.startsWith("stop accessing") && !reply.startsWith("revoke")) return emptySet()
    return ChatPermission.entries.filterTo(mutableSetOf()) { permission ->
        when (permission) {
            ChatPermission.ExternalApp -> listOf("外部", "應用程式", "app").any { it in reply }
        }
    }
}

internal fun chatApprovalPrompt(tool: UIMessagePart.Tool): Pair<ChatPermission, String>? {
    if (!tool.isPending || tool.executionStartedAt != null) return null
    val permission = chatPermission(tool.toolName) ?: return null
    if (tool.metadata?.get(CHAT_APPROVAL_METADATA) != JsonPrimitive(permission.name)) return null
    return permission to (chatApprovalTarget(tool) ?: return null)
}

internal fun chatApprovalQuestion(tools: List<UIMessagePart.Tool>): UIMessagePart.Text? {
    val (permission, target) = tools.firstNotNullOfOrNull(::chatApprovalPrompt) ?: return null
    return UIMessagePart.Text("\n\n${permission.question}（$target）你可以直接回覆「可以」。之後這類操作我會記住你的同意。")
}

internal fun isOwnAgentProfileTool(name: String) = name in setOf("update_agent_profile", "save_agent_memory", "delete_agent_memory")
