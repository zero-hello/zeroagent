package me.rerere.zeroagent.ui.pages.chat
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults


import me.rerere.zeroagent.ui.motion.MotionVisibility as AnimatedVisibility


import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import me.rerere.zeroagent.ui.mochi.PreferenceField as OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.rerere.zeroagent.ui.mochi.ZeroIcons
import me.rerere.zeroagent.R
import me.rerere.zeroagent.data.datastore.withoutFactoryPrompt

@Composable
fun ConversationSystemPromptButton(
    customSystemPrompt: String?,
    onSystemPromptChange: (String?) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val extraPrompt = androidx.compose.runtime.remember(customSystemPrompt) {
        customSystemPrompt.orEmpty().withoutFactoryPrompt()
    }
    var editText by rememberSaveable(extraPrompt) { mutableStateOf(extraPrompt) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MochiButton(
            onClick = { expanded = !expanded },
            style = MochiButtonStyle.Tonal,
            minHeight = MochiButtonDefaults.IconSizeSmall,
            contentPadding = MochiButtonDefaults.BarContentPadding,
        ) {
            Icon(
                imageVector = ZeroIcons.Settings,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.size(4.dp))
            Text(
                text = if (extraPrompt.isNotBlank()) {
                    stringResource(R.string.chat_page_conversation_system_prompt) + " ✎"
                } else {
                    stringResource(R.string.chat_page_conversation_system_prompt)
                },
                style = MaterialTheme.typography.labelSmall,
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = editText,
                    placeholder = { Text(stringResource(R.string.extra_prompt_placeholder)) },
                    onValueChange = { editText = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.chat_page_conversation_system_prompt_hint)) },
                    minLines = 3,
                    maxLines = 8,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.align(Alignment.End),
                ) {
                    if (extraPrompt.isNotBlank()) {
                        MochiButton(
                            onClick = {
                                editText = ""
                                onSystemPromptChange(null)
                            },
                            style = MochiButtonStyle.Tonal,
                            minHeight = MochiButtonDefaults.IconSizeSmall,
                            contentPadding = MochiButtonDefaults.BarContentPadding,
                        ) {
                            Text(stringResource(R.string.chat_page_conversation_system_prompt_clear))
                        }
                    }
                    MochiButton(
                        onClick = {
                            onSystemPromptChange(editText.ifBlank { null })
                            expanded = false
                        },
                        style = MochiButtonStyle.Tonal,
                        minHeight = MochiButtonDefaults.IconSizeSmall,
                        contentPadding = MochiButtonDefaults.BarContentPadding,
                    ) {
                        Text(stringResource(R.string.chat_page_conversation_system_prompt_save))
                    }
                }
            }
        }
    }
}
