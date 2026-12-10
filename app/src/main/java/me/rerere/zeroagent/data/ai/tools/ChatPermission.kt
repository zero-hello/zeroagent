package me.rerere.zeroagent.data.ai.tools

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import me.rerere.ai.ui.UIMessagePart
import kotlin.uuid.Uuid

internal const val CHAT_APPROVAL_METADATA = "zeroagent.chat_approval"

internal enum class ChatPermission(val question: String) {
    GmailRead("可以讓我查詢這個 Gmail 帳戶的郵件嗎？"),
    GmailSend("可以讓我從這個 Gmail 帳戶寄送郵件嗎？"),
    GmailManage("可以讓我整理這個 Gmail 帳戶的郵件嗎？"),
    CalendarRead("可以讓我查看這個 Google Calendar 的行程嗎？"),
    CalendarWrite("可以讓我在這個 Google Calendar 建立或修改行程嗎？"),
    CalendarDelete("可以讓我在這個 Google Calendar 刪除行程嗎？"),
    ExternalApp("可以讓我開啟這個外部 App 嗎？"),
}

internal fun chatPermission(tool: String): ChatPermission? = when (tool) {
    "gmail_search_messages", "gmail_read_message", "gmail_list_messages" -> ChatPermission.GmailRead
    "gmail_send_message" -> ChatPermission.GmailSend
    "gmail_trash_message" -> ChatPermission.GmailManage
    "calendar_list_events" -> ChatPermission.CalendarRead
    "calendar_create_event", "calendar_update_event" -> ChatPermission.CalendarWrite
    "calendar_delete_event" -> ChatPermission.CalendarDelete
    "launch_app", "launch_activity" -> ChatPermission.ExternalApp
    else -> null
}

internal fun chatApprovalTarget(tool: UIMessagePart.Tool): String? {
    val input = runCatching { Json.parseToJsonElement(tool.input) as? JsonObject }.getOrNull() ?: return null
    fun text(key: String) = (input[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull?.trim()?.takeIf { it.isNotBlank() }
    return if (chatPermission(tool.toolName) == ChatPermission.ExternalApp) {
        text("package_name") ?: text("app_name") ?: text("package") ?: text("app")
    } else text("account_email")?.lowercase()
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
            ChatPermission.GmailRead, ChatPermission.GmailSend, ChatPermission.GmailManage ->
                listOf("信箱", "郵件", "gmail", "email").any { it in reply }
            ChatPermission.CalendarRead, ChatPermission.CalendarWrite, ChatPermission.CalendarDelete ->
                listOf("行程", "行事曆", "日曆", "calendar").any { it in reply }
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
