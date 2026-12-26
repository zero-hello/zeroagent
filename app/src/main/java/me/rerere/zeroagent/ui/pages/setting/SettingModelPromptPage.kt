package me.rerere.zeroagent.ui.pages.setting
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults



import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import me.rerere.zeroagent.ui.mochi.ContentSheet as ModalBottomSheet
import me.rerere.zeroagent.ui.mochi.PreferenceField as OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import me.rerere.ai.core.ReasoningLevel
import me.rerere.zeroagent.ui.mochi.ZeroIcons
import me.rerere.zeroagent.data.datastore.findModelById
import me.rerere.zeroagent.R
import me.rerere.zeroagent.data.datastore.withoutFactoryPrompt
import me.rerere.zeroagent.data.ai.prompts.DEFAULT_COMPRESS_PROMPT
import me.rerere.zeroagent.data.ai.prompts.DEFAULT_OCR_PROMPT
import me.rerere.zeroagent.data.ai.prompts.DEFAULT_SUGGESTION_PROMPT
import me.rerere.zeroagent.data.ai.prompts.DEFAULT_TITLE_PROMPT
import me.rerere.zeroagent.data.ai.prompts.DEFAULT_TRANSLATION_PROMPT
import me.rerere.zeroagent.data.datastore.Settings
import me.rerere.zeroagent.ui.components.ai.ReasoningButton
import me.rerere.zeroagent.ui.components.ui.CardGroup
import me.rerere.zeroagent.utils.plus

@Composable
internal fun PromptSettingsPage(settings: Settings, vm: SettingVM, contentPadding: PaddingValues) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding + PaddingValues(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            PromptSettingItem(
                title = stringResource(R.string.setting_model_page_prompt_translation),
                promptValue = settings.translatePrompt,
                onPromptChange = { vm.updateSettings { current -> current.copy(translatePrompt = it) } },
                defaultPrompt = DEFAULT_TRANSLATION_PROMPT,
                reasoningLevel = ReasoningLevel.fromBudgetTokens(settings.translateThinkingBudget),
                reasoningModel = settings.findModelById(settings.translateModeId),
                onUpdateReasoningLevel = { vm.updateSettings { current -> current.copy(translateThinkingBudget = it.budgetTokens) } },
            )
        }
        item {
            PromptSettingItem(
                title = stringResource(R.string.setting_model_page_prompt_title),
                promptValue = settings.titlePrompt,
                onPromptChange = { vm.updateSettings { current -> current.copy(titlePrompt = it) } },
                defaultPrompt = DEFAULT_TITLE_PROMPT,
            )
        }
        item {
            PromptSettingItem(
                title = stringResource(R.string.setting_model_page_prompt_suggestion),
                promptValue = settings.suggestionPrompt,
                onPromptChange = { vm.updateSettings { current -> current.copy(suggestionPrompt = it) } },
                defaultPrompt = DEFAULT_SUGGESTION_PROMPT,
            )
        }
        item {
            PromptSettingItem(
                title = stringResource(R.string.setting_model_page_prompt_ocr),
                promptValue = settings.ocrPrompt,
                onPromptChange = { vm.updateSettings { current -> current.copy(ocrPrompt = it) } },
                defaultPrompt = DEFAULT_OCR_PROMPT,
            )
        }
        item {
            PromptSettingItem(
                title = stringResource(R.string.setting_model_page_prompt_compress),
                promptValue = settings.compressPrompt,
                onPromptChange = { vm.updateSettings { current -> current.copy(compressPrompt = it) } },
                defaultPrompt = DEFAULT_COMPRESS_PROMPT,
            )
        }
    }
}

@Composable
private fun PromptSettingItem(
    title: String,
    promptValue: String,
    onPromptChange: (String) -> Unit,
    defaultPrompt: String,
    reasoningLevel: ReasoningLevel? = null,
    reasoningModel: me.rerere.ai.provider.Model? = null,
    onUpdateReasoningLevel: ((ReasoningLevel) -> Unit)? = null,
) {
    var showEditor by remember { mutableStateOf(false) }

    CardGroup(title = { Text(title) }) {
        item(
            onClick = { showEditor = true },
            headlineContent = { Text(stringResource(R.string.setting_model_page_prompt)) },
            trailingContent = {
                Icon(
                    ZeroIcons.Next,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            },
        )
        if (reasoningLevel != null && onUpdateReasoningLevel != null) {
            item(
                headlineContent = { Text(stringResource(R.string.assistant_page_thinking_budget)) },
                trailingContent = {
                    ReasoningButton(
                        model = reasoningModel,
                        reasoningLevel = reasoningLevel,
                        onUpdateReasoningLevel = onUpdateReasoningLevel,
                    )
                },
            )
        }
    }

    if (showEditor) {
        val initial = remember(promptValue, defaultPrompt) { promptValue.withoutFactoryPrompt(defaultPrompt) }
        var editor by remember { mutableStateOf(TextFieldValue(initial)) }
        var submitted by remember { mutableStateOf(initial) }
        val persist by rememberUpdatedState(onPromptChange)

        fun saveDraft() {
            if (editor.composition != null || editor.text == submitted) return
            submitted = editor.text
            persist(editor.text)
        }

        LaunchedEffect(editor.text, editor.composition) {
            if (editor.composition == null && editor.text != submitted) {
                delay(220)
                saveDraft()
            }
        }
        DisposableEffect(Unit) { onDispose { saveDraft() } }

        ModalBottomSheet(
            onDismissRequest = { showEditor = false },
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 16.dp)
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                )
                OutlinedTextField(
                    value = editor,
                    placeholder = { Text(stringResource(R.string.extra_prompt_placeholder)) },
                    onValueChange = { editor = it },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 15,
                )
                MochiButton(
                    onClick = {
                    editor = TextFieldValue("")
                    saveDraft()
                },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) {
                    Text(stringResource(R.string.setting_model_page_reset_to_default))
                }
            }
        }
    }
}
