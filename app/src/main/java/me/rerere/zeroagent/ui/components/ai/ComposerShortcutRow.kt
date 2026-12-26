package me.rerere.zeroagent.ui.components.ai
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults

import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.rerere.zeroagent.R
import me.rerere.zeroagent.data.chat.ChatSlashCommand
import me.rerere.zeroagent.ui.hooks.ChatInputState

@Composable
internal fun ComposerShortcutRow(state: ChatInputState, hasWorkspace: Boolean, onFocus: () -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val text = state.textContent.text
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        MochiButton(
            onClick = { expanded = !expanded },
            modifier = Modifier.semantics { this.selected = expanded },
            style = if (expanded) MochiButtonStyle.Filled else MochiButtonStyle.Tonal,
            minHeight = MochiButtonDefaults.IconSizeSmall,
            contentPadding = MochiButtonDefaults.BarContentPadding,
        ) { Text(stringResource(R.string.chat_composer_shortcuts)) }
        if (expanded) {
            for (command in listOf(ChatSlashCommand.PLAN, ChatSlashCommand.GOAL, ChatSlashCommand.COMPACT, ChatSlashCommand.HELP)) {
                MochiChip(
                    enabled = text.isBlank(),
                    onClick = {
                        state.setMessageText("/${command.command} ")
                        onFocus()
                    },
                    label = "/${command.command}",
                    selected = false,
                )
            }
            if (hasWorkspace) {
                MochiChip(
                    onClick = {
                        val draft = state.textContent.text
                        if (draft.lastOrNull() != '@') {
                            state.appendText(if (draft.isEmpty() || draft.last().isWhitespace()) "@" else " @")
                        }
                        onFocus()
                    },
                    label = stringResource(R.string.chat_composer_workspace),
                    selected = false,
                )
            }
        }
    }
}