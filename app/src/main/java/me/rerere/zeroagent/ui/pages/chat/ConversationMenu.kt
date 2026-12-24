package me.rerere.zeroagent.ui.pages.chat

import me.rerere.zeroagent.ui.designsystem.ZeroTheme

import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCanvasBackdrop

import io.github.neoruaa.glasmio.ui.GlasmioMenuItem

import io.github.neoruaa.glasmio.ui.GlasmioMenu

import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import me.rerere.zeroagent.ui.components.ui.ZeroAgentAlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.rerere.ai.core.MessageRole
import me.rerere.zeroagent.data.lab.LabPreferences
import me.rerere.zeroagent.ui.pages.lab.ConversationNotesWorkspace
import androidx.compose.ui.res.stringResource
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.components.ui.ChatPrivacy
import me.rerere.zeroagent.ui.components.ui.rememberPrivacyLock
import me.rerere.zeroagent.data.model.Conversation

@Composable
internal fun ConversationMenu(
    conversation: Conversation,
    preview: Boolean,
    onPreview: () -> Unit,
    onTemporary: (() -> Unit)?,
    onClearDraft: () -> Unit,
    trigger: @Composable (onClick: () -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val locked = rememberPrivacyLock(conversation.id)
    var open by remember(conversation.id) { mutableStateOf(false) }
    var confirmClearDraft by remember(conversation.id) { mutableStateOf(false) }
    val handoff by remember(context) { LabPreferences.flow(context, "handoff", "false") }
        .collectAsStateWithLifecycle(LabPreferences.get(context, "handoff", "false"))
    val todo by remember(context) { LabPreferences.flow(context, "todo_capture", "false") }
        .collectAsStateWithLifecycle(LabPreferences.get(context, "todo_capture", "false"))
    var notes by remember(conversation.id) { mutableStateOf<String?>(null) }
    val notesMode = notes
    if (!locked && notesMode != null && (if (notesMode == "handoff") handoff else todo) == "true") {
        val captureTodo = notesMode == "todo"
        ZeroAgentAlertDialog(
            onDismissRequest = { notes = null },
            title = { Text(if (captureTodo) "整理這個對話的待辦" else "接續這個對話") },
            text = {
                Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ConversationNotesWorkspace(captureTodo, conversation.id, onHandoff = { notes = null })
                }
            },
            confirmButton = { GlasmioButton(size = GlasmioButtonSize.Small, onClick = { notes = null }) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_close)) } },
        )
    }
    if (confirmClearDraft) {
        ZeroAgentAlertDialog(
            onDismissRequest = { confirmClearDraft = false },
            title = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_clear_this_chat_draft)) },
            text = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_unsent_text_and_attachments_will_be_removed)) },
            confirmButton = {
                GlasmioButton(size = GlasmioButtonSize.Small, onClick = { confirmClearDraft = false; onClearDraft() }) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_clear_draft)) }
            },
            dismissButton = {
                GlasmioButton(size = GlasmioButtonSize.Small, onClick = { confirmClearDraft = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
    Box {
        val canSummarize = !locked && handoff == "true" && conversation.currentMessages.size >= 8
        val canListTasks = !locked && todo == "true" && conversation.currentMessages.any { it.role == MessageRole.USER }
        GlasmioMenu(
            expanded = open, onExpandedChange = { open = it },
            itemCount = 3 + (if (onTemporary != null) 1 else 0) + (if (canSummarize) 1 else 0) + (if (canListTasks) 1 else 0),
            backdrop = rememberCanvasBackdrop(ZeroTheme.colors.surfaceElevated),
            keepAnchorVisible = true, morphFromAnchor = false, exportChildBackdrop = false,
            anchor = { toggle ->
                trigger { toggle() }
            },
        ) { _, _ ->
            GlasmioMenuItem(
                title = if (preview) "返回對話" else "瀏覽訊息",
                onClick = { open = false; onPreview() },
            )
            if (onTemporary != null) {
                GlasmioMenuItem(
                    title = stringResource(R.string.temporary_chat),
                    onClick = { open = false; onTemporary() },
                )
            }
            if (canSummarize) {
                GlasmioMenuItem(
                    title = androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_summarize_this_chat_for_handoff),
                    onClick = { open = false; notes = "handoff" },
                )
            }
            if (canListTasks) {
                val last = conversation.currentMessages.lastOrNull { it.role == MessageRole.USER }?.toText().orEmpty()
                val likelyTask = listOf("待辦", "提醒我", "約在", "截止", "記得", "明天要").any(last::contains)
                GlasmioMenuItem(
                    title = if (likelyTask) "看看可能的待辦" else "整理聊天待辦",
                    onClick = { open = false; notes = "todo" },
                )
            }
            GlasmioMenuItem(
                title = androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_clear_this_chat_draft_31),
                onClick = { open = false; confirmClearDraft = true },
            )
            GlasmioMenuItem(
                title = if (locked) "取消對話鎖定" else "鎖定這個對話",
                onClick = {
                    open = false
                    ChatPrivacy.setChatLock(context, conversation.id, !locked)
                },
                enabled = locked || ChatPrivacy.canLock(context),
            )
        }
    }
}
