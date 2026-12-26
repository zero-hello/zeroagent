package me.rerere.zeroagent.ui.pages.chat
import ui.feice.mochi.basic.MochiCheckbox
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults
import me.rerere.zeroagent.ui.mochi.RichListRow


import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import me.rerere.ai.provider.Model
import me.rerere.ai.provider.ModelType
import me.rerere.ai.provider.ProviderSetting
import me.rerere.ai.util.HttpException
import me.rerere.zeroagent.data.datastore.Settings
import me.rerere.zeroagent.data.datastore.findProvider
import me.rerere.zeroagent.ui.mochi.ActionDialog
import java.io.IOException

internal data class FallbackModel(val model: Model, val provider: ProviderSetting)

internal fun fallbackCandidates(current: Model, settings: Settings): List<FallbackModel> = settings.providers
    .filter { it.enabled }
    .flatMap { provider ->
        provider.models.filter { it.id != current.id && it.type == ModelType.CHAT && it.modelId.isNotBlank() }
            .mapNotNull { model -> model.findProvider(settings.providers)?.takeIf { it.enabled }?.let { FallbackModel(model, it) } }
    }.distinctBy { it.model.id }

internal fun canSuggestFallback(error: Throwable): Boolean = generateSequence(error) { it.cause }.take(8).any {
    when (it) {
        is HttpException -> it.statusCode == 429 || it.statusCode in 500..599
        is IOException -> true
        else -> false
    }
}

@Composable
internal fun FallbackSettings(model: Model, settings: Settings, onUpdate: (Set<String>) -> Unit) {
    var open by remember { mutableStateOf(false) }
    MochiButton(
        onClick = { open = true },
        style = MochiButtonStyle.Tonal,
        minHeight = MochiButtonDefaults.IconSizeSmall,
        contentPadding = MochiButtonDefaults.BarContentPadding,
    ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_select_backup_models, model.generation.fallbackModelIds.size)) }
    if (!open) return
    val candidates = remember(model, settings.providers) { fallbackCandidates(model, settings) }
    var selected by remember(model.id) { mutableStateOf(model.generation.fallbackModelIds) }
    ActionDialog(
        onDismissRequest = { open = false },
        title = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_select_a_backup_model)) },
        text = {
            Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) {
                Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_zeroagent_will_show_your_choices_if_the))
                if (candidates.isEmpty()) Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_no_other_chat_models_are_enabled))
                candidates.forEach { item ->
                    val id = item.model.id.toString()
                    RichListRow(
                        titleContent = { Text(item.model.displayName.ifBlank { item.model.modelId }) },
                        subtitleContent = { Text(item.provider.name) },
                        trailing = { MochiCheckbox(checked = id in selected, onCheckedChange = {
                            selected = if (it) selected + id else selected - id
                        }) },
                    )
                }
            }
        },
        confirmButton = { MochiButton(
            onClick = { onUpdate(selected.intersect(candidates.map { it.model.id.toString() }.toSet())); open = false },
            style = MochiButtonStyle.Tonal,
            minHeight = MochiButtonDefaults.IconSizeSmall,
            contentPadding = MochiButtonDefaults.BarContentPadding,
        ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_save)) } },
        dismissButton = { MochiButton(
            onClick = { open = false },
            style = MochiButtonStyle.Tonal,
            minHeight = MochiButtonDefaults.IconSizeSmall,
            contentPadding = MochiButtonDefaults.BarContentPadding,
        ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_cancel)) } },
    )
}

@Composable
internal fun FallbackModelButton(current: Model, settings: Settings, hasAttachments: Boolean, onSwitch: (Model, Boolean) -> Unit) {
    val candidates = remember(current, settings.providers) {
                fallbackCandidates(current, settings).sortedByDescending { it.model.id.toString() in current.generation.fallbackModelIds }
    }
    if (candidates.isEmpty()) return
    var open by remember(current.id) { mutableStateOf(false) }
    var selection by remember(current.id) { mutableStateOf<FallbackModel?>(null) }
    MochiButton(
        onClick = { open = true },
        style = MochiButtonStyle.Tonal,
        minHeight = MochiButtonDefaults.IconSizeSmall,
        contentPadding = MochiButtonDefaults.BarContentPadding,
    ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_select_backup_models_37)) }
    if (open) ActionDialog(
        onDismissRequest = { open = false },
        title = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_switch_backup_model)) },
        text = {
            Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) {
                candidates.forEach { item ->
                    MochiButton(
                        onClick = { open = false; selection = item },
                        style = MochiButtonStyle.Tonal,
                        minHeight = MochiButtonDefaults.IconSizeSmall,
                        contentPadding = MochiButtonDefaults.BarContentPadding,
                    ) {
                        Text("${item.model.displayName.ifBlank { item.model.modelId }} · ${item.provider.name}")
                    }
                }
            }
        },
        confirmButton = { MochiButton(
            onClick = { open = false },
            style = MochiButtonStyle.Tonal,
            minHeight = MochiButtonDefaults.IconSizeSmall,
            contentPadding = MochiButtonDefaults.BarContentPadding,
        ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_cancel)) } },
    )
    selection?.let { item ->
        ActionDialog(
            onDismissRequest = { selection = null },
            title = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_switch_to, item.provider.name)) },
            text = {
                val data = if (hasAttachments) "對話、適用的背景資料和附件" else "對話和適用的背景資料"
                Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_when_you_continue_will_be_sent_to, data, item.provider.name))
            },
            confirmButton = { MochiButton(
                onClick = { selection = null; onSwitch(item.model, true) },
                style = MochiButtonStyle.Tonal,
                minHeight = MochiButtonDefaults.IconSizeSmall,
                contentPadding = MochiButtonDefaults.BarContentPadding,
            ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_switch_and_continue)) } },
            dismissButton = {
                androidx.compose.foundation.layout.Row {
                    MochiButton(
                        onClick = { selection = null },
                        style = MochiButtonStyle.Tonal,
                        minHeight = MochiButtonDefaults.IconSizeSmall,
                        contentPadding = MochiButtonDefaults.BarContentPadding,
                    ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_cancel)) }
                    MochiButton(
                        onClick = { selection = null; onSwitch(item.model, false) },
                        style = MochiButtonStyle.Tonal,
                        minHeight = MochiButtonDefaults.IconSizeSmall,
                        contentPadding = MochiButtonDefaults.BarContentPadding,
                    ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_switch_only)) }
                }
            },
        )
    }
}