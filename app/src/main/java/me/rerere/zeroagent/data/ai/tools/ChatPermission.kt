package me.rerere.zeroagent.data.ai.tools

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import me.rerere.ai.ui.UIMessagePart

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

internal fun isChatApprovalReply(text: String): Boolean {
    val reply = text.trim().trimEnd('。', '！', '!', '.', '，', ',').trim().lowercase()
    return reply in setOf("好", "好的", "好啊", "可以", "行", "沒問題", "沒问题", "同意", "可以啊", "好，請幫我", "確認", "確認執行", "請執行", "請繼續", "好，執行", "可以執行", "確定", "同意執行", "執行", "yes", "yes please", "go ahead", "sure", "ok", "okay")
}

internal fun needsSpokenConsent(tool: UIMessagePart.Tool): Boolean =
    tool.isPending && !tool.isExecuted && tool.executionStartedAt == null &&
        tool.toolName != ToolApprovalPolicy.ASK_USER_TOOL_NAME

internal fun chatApprovalQuestion(tools: List<UIMessagePart.Tool>): UIMessagePart.Text? {
    val tool = tools.firstOrNull(::needsSpokenConsent) ?: return null
    val action = when (tool.toolName) {
        "launch_app", "launch_activity" -> "開啟外部 App"
        "set_chat_theme" -> "更改這個聊天室的主題"
        "clipboard_tool" -> "存取裝置剪貼簿"
        "delete_file", "batch_delete" -> "刪除檔案，這可能無法復原"
        "delete_agent_memory" -> "刪除這則記憶"
        "send_sms", "send_sms_intent" -> "傳送簡訊，可能產生費用"
        "send_email_intent" -> "開啟郵件草稿"
        "create_directory" -> "建立資料夾"
        "create_contact" -> "新增聯絡人"
        "create_calendar_event" -> "新增行事曆事件"
        "write_text_file", "write_binary_file" -> "寫入檔案，可能覆蓋原內容"
        "copy_file", "batch_copy" -> "複製檔案"
        "move_file", "batch_move" -> "移動檔案"
        "run_root_command" -> "以 Root 權限執行指令，可能改變系統狀態"
        "shizuku_exec" -> "透過 Shizuku 執行系統指令"
        "termux_run_command", "termux_session_start" -> "在 Termux 執行指令"
        "ssh_exec", "ssh_exec_saved" -> "在遠端主機執行 SSH 指令"
        else -> "使用「${tool.toolName}」操作"
    }
    val input = runCatching { Json.parseToJsonElement(tool.input) as? JsonObject }.getOrNull()
    val fields = listOf("package_name", "app_name", "package", "app", "path", "paths", "file", "filename", "source",
        "destination", "target", "phone", "phone_number", "number", "to", "host", "title", "name", "theme", "command", "cmd")
    val detail = fields.mapNotNull { key ->
        val value = (input?.get(key) as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        if (Regex("(?i)password|token|secret|api[_-]?key|bearer|authorization|sk-|://[^/]+@").containsMatchIn(value)) {
            return@mapNotNull "[已隱藏敏感內容]"
        }
        value.replace(Regex("[\\p{Cc}\\p{Cf}]"), " ").let { if (it.length > 300) it.take(300) + "…" else it }
    }.joinToString(" → ").let { if (it.isBlank()) "" else "（$it）" }
    return UIMessagePart.Text("\n\n我準備$action$detail。可以執行這一次嗎？請回覆「可以」或「不要」。")
}

internal fun isOwnAgentProfileTool(name: String) = name in setOf("update_agent_profile", "save_agent_memory")
