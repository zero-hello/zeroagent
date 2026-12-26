package me.rerere.zeroagent.ui.pages.history
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults


import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import me.rerere.zeroagent.data.model.Conversation
import me.rerere.zeroagent.ui.mochi.ActionDialog

@Composable
internal fun ConversationTrashDialog(
    conversations: List<Conversation>,
    locked: (Conversation) -> Boolean,
    loadDetails: suspend (Conversation) -> Conversation?,
    restore: suspend (Conversation) -> Boolean,
    purge: suspend (Conversation) -> Boolean,
    onClose: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<Conversation?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    fun act(action: suspend () -> Unit) {
        busy = true
        error = null
        scope.launch {
            try { action() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { error = "無法完成操作，請稍後再試。" }
            finally { busy = false }
        }
    }
    ActionDialog(
        onDismissRequest = { if (!busy) onClose() },
        title = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_chat_trash)) },
        text = {
            Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) {
                if (conversations.isEmpty()) Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_trash_is_empty))
                if (error != null) Text(error.orEmpty())
                conversations.forEach { chat ->
                    Text(if (locked(chat)) "已上鎖的聊天室" else chat.title.ifBlank { "未命名聊天室" })
                    FlowRow {
                        MochiButton(
                            enabled = !busy,
                            onClick = { act { check(restore(chat)) } },
                            style = MochiButtonStyle.Tonal,
                            minHeight = MochiButtonDefaults.IconSizeSmall,
                            contentPadding = MochiButtonDefaults.BarContentPadding,
                        ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_restore_80)) }
                        MochiButton(
                            enabled = !busy && !locked(chat),
                            onClick = {
                            act { pending = checkNotNull(loadDetails(chat)) }
                        },
                            style = MochiButtonStyle.Tonal,
                            minHeight = MochiButtonDefaults.IconSizeSmall,
                            contentPadding = MochiButtonDefaults.BarContentPadding,
                        ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_delete_permanently)) }
                    }
                }
            }
        },
        confirmButton = { MochiButton(
            enabled = !busy,
            onClick = onClose,
            style = MochiButtonStyle.Tonal,
            minHeight = MochiButtonDefaults.IconSizeSmall,
            contentPadding = MochiButtonDefaults.BarContentPadding,
        ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_close)) } },
    )
    pending?.let { chat ->
        ActionDialog(
            onDismissRequest = { if (!busy) pending = null },
            title = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_permanently_delete_this_chat)) },
            text = {
                val files = chat.files.distinct().count { it.scheme == "file" }
                Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_this_will_permanently_delete_this_conversation_and, files))
            },
            confirmButton = { MochiButton(
                enabled = !busy,
                onClick = {
                pending = null
                act { check(purge(chat)) }
            },
                style = MochiButtonStyle.Tonal,
                minHeight = MochiButtonDefaults.IconSizeSmall,
                contentPadding = MochiButtonDefaults.BarContentPadding,
            ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_delete_permanently)) } },
            dismissButton = { MochiButton(
                enabled = !busy,
                onClick = { pending = null },
                style = MochiButtonStyle.Tonal,
                minHeight = MochiButtonDefaults.IconSizeSmall,
                contentPadding = MochiButtonDefaults.BarContentPadding,
            ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_cancel)) } },
        )
    }
}