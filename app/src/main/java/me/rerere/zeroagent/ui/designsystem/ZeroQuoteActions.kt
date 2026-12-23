package me.rerere.zeroagent.ui.designsystem

import androidx.compose.runtime.staticCompositionLocalOf

internal data class ZeroAskDraft(val quote: String?, val question: String)

/** One-use handoff. The intent only carries a token, never the selected text. */
internal object ZeroAskHandoff {
    const val EXTRA = "zero_ask_handoff"
    private var pending: Triple<String, String, ZeroAskDraft>? = null

    fun offer(chatId: String, draft: ZeroAskDraft): String {
        val token = java.util.UUID.randomUUID().toString()
        pending = Triple(token, chatId, draft)
        return token
    }

    fun take(token: String?, chatId: String): ZeroAskDraft? {
        val current = pending ?: return null
        if (current.first != token || current.second != chatId) return null
        pending = null
        return current.third
    }
}

internal val LocalSelectedTextAsk = staticCompositionLocalOf<((String) -> Unit)?> { null }

internal fun quotedChatText(text: String): String = text.lineSequence().joinToString("\n") { "> $it" }
