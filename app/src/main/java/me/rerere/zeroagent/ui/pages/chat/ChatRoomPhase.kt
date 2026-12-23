package me.rerere.zeroagent.ui.pages.chat

import me.rerere.ai.ui.UIMessagePart
import me.rerere.zeroagent.data.chat.ChatProgressTool

internal enum class ChatRoomPhase { IDLE, SENDING, WORKING, REPLYING }

internal fun chatRoomPhase(loading: Boolean, latestParts: List<UIMessagePart>, assistantMessage: Boolean): ChatRoomPhase {
    if (!loading) return ChatRoomPhase.IDLE
    if (!assistantMessage) return ChatRoomPhase.SENDING
    val working = latestParts.any {
        it is UIMessagePart.Tool && it.toolName != ChatProgressTool.NAME &&
            it.executionStartedAt != null && !it.isExecuted && !it.isPending
    }
    return if (working) ChatRoomPhase.WORKING else ChatRoomPhase.REPLYING
}
